package com.bikenav.remote

import android.content.Context
import com.bikenav.navigation.NavigationController
import fi.iki.elonen.NanoHTTPD
import fi.iki.elonen.NanoHTTPD.IHTTPSession
import fi.iki.elonen.NanoHTTPD.Method
import fi.iki.elonen.NanoHTTPD.Response
import fi.iki.elonen.NanoHTTPD.Response.Status
import fi.iki.elonen.NanoWSD
import fi.iki.elonen.NanoWSD.WebSocket
import fi.iki.elonen.NanoWSD.WebSocketFrame
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.IOException

const val REMOTE_PORT = 8765

class RemoteServer(
    private val context: Context,
    private val navigation: NavigationController,
) : NanoWSD("0.0.0.0", REMOTE_PORT) {
    private val sessions = RemoteSessionManager()
    private val commandHandler = RemoteCommandHandler(navigation)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var controller: BikeNavWebSocket? = null

    private val _pairingUrl = MutableStateFlow<String?>(null)
    val pairingUrl: StateFlow<String?> = _pairingUrl.asStateFlow()
    private val _clientConnected = MutableStateFlow(false)
    val clientConnected: StateFlow<Boolean> = _clientConnected.asStateFlow()

    init {
        scope.launch {
            navigation.state.collect { state ->
                val text = stateMessage(state)
                runCatching { controller?.send(text) }
            }
        }
    }

    fun startRemote() {
        val token = sessions.rotatePairingToken()
        val url = PairingQrFactory.pairingUrl(token)
        if (url == null) {
            sessions.revokeAll()
            throw IllegalStateException("Connect both phones to a private hotspot, then try again.")
        }
        _pairingUrl.value = url
        start(NanoHTTPD.SOCKET_READ_TIMEOUT, false)
    }

    fun stopRemote() {
        runCatching { controller?.close(WebSocketFrame.CloseCode.NormalClosure, "Remote disabled", false) }
        controller = null
        _clientConnected.value = false
        sessions.revokeAll()
        stop()
        _pairingUrl.value = null
    }

    override fun serve(session: IHTTPSession): Response {
        if (session.uri == "/health") {
            return jsonResponse("{\"status\":\"ok\",\"protocol\":$REMOTE_PROTOCOL_VERSION}")
        }
        if (session.uri == "/pair" && session.method == Method.POST) return pair(session)
        if (session.uri == "/ws") {
            val token = session.parameters["session"]?.firstOrNull()
            if (!sessions.isValidSession(token)) {
                return jsonResponse("{\"error\":\"Unauthorized\"}", Status.UNAUTHORIZED)
            }
            return super.serve(session)
        }
        if (session.method != Method.GET && session.method != Method.HEAD) {
            return jsonResponse("{\"error\":\"Not found\"}", Status.NOT_FOUND)
        }
        return staticAsset(session.uri)
    }

    override fun openWebSocket(handshake: IHTTPSession): WebSocket {
        val socket = BikeNavWebSocket(handshake)
        runCatching { controller?.close(WebSocketFrame.CloseCode.NormalClosure, "Controller replaced", false) }
        controller = socket
        return socket
    }

    private fun pair(session: IHTTPSession): Response {
        return try {
            val files = HashMap<String, String>()
            session.parseBody(files)
            val body = files["postData"].orEmpty()
            if (body.length > 2048) return jsonResponse("{\"error\":\"Invalid pairing request\"}", Status.BAD_REQUEST)
            val request = remoteJson.decodeFromString(PairRequest.serializer(), body)
            val token = sessions.pair(request.pairingToken)
                ?: return jsonResponse("{\"error\":\"Pairing code expired or invalid\"}", Status.UNAUTHORIZED)
            val response = PairResponse(token, "/ws?session=$token")
            jsonResponse(remoteJson.encodeToString(PairResponse.serializer(), response))
        } catch (_: Exception) {
            jsonResponse("{\"error\":\"Invalid pairing request\"}", Status.BAD_REQUEST)
        }
    }

    private fun staticAsset(uri: String): Response {
        val path = if (uri == "/" || uri == "/remote" || uri == "/remote/") "/index.html" else uri
        if (!ASSET_PATH.matches(path) || path.contains("..")) {
            return jsonResponse("{\"error\":\"Not found\"}", Status.NOT_FOUND)
        }
        val assetName = "remote$path"
        val stream = runCatching { context.assets.open(assetName) }.getOrElse {
            return jsonResponse("{\"error\":\"Remote assets not built\"}", Status.NOT_FOUND)
        }
        val response = newChunkedResponse(Status.OK, mimeType(path), stream)
        response.addHeader("X-Content-Type-Options", "nosniff")
        response.addHeader("Referrer-Policy", "no-referrer")
        response.addHeader("Cache-Control", if (path == "/index.html") "no-store" else "public, max-age=3600")
        response.addHeader(
            "Content-Security-Policy",
            "default-src 'self'; connect-src 'self' ws:; img-src 'self' data:; style-src 'self' 'unsafe-inline'; script-src 'self'; base-uri 'none'; frame-ancestors 'none'",
        )
        return response
    }

    private fun jsonResponse(body: String, status: Status = Status.OK): Response =
        newFixedLengthResponse(status, "application/json; charset=utf-8", body).apply {
            addHeader("Cache-Control", "no-store")
            addHeader("X-Content-Type-Options", "nosniff")
        }

    private fun mimeType(path: String): String = when (path.substringAfterLast('.', "")) {
        "html" -> "text/html; charset=utf-8"
        "js" -> "text/javascript; charset=utf-8"
        "css" -> "text/css; charset=utf-8"
        "json", "webmanifest" -> "application/manifest+json"
        "svg" -> "image/svg+xml"
        "png" -> "image/png"
        "woff2" -> "font/woff2"
        else -> "application/octet-stream"
    }

    private inner class BikeNavWebSocket(handshake: IHTTPSession) : WebSocket(handshake) {
        override fun onOpen() {
            _clientConnected.value = true
            runCatching { send(stateMessage(navigation.state.value)) }
        }

        override fun onClose(code: WebSocketFrame.CloseCode?, reason: String?, initiatedByRemote: Boolean) {
            if (controller === this) {
                controller = null
                _clientConnected.value = false
            }
        }

        override fun onMessage(message: WebSocketFrame) {
            val text = message.textPayload ?: return
            if (text.toByteArray(Charsets.UTF_8).size > MAX_REMOTE_MESSAGE_BYTES) {
                runCatching { send(errorMessage(null, "MESSAGE_TOO_LARGE", "Message is too large.")) }
                return
            }
            val response = commandHandler.handle(text)
            runCatching { send(response) }
        }

        override fun onPong(pong: WebSocketFrame?) = Unit

        override fun onException(exception: IOException?) {
            if (controller === this) {
                controller = null
                _clientConnected.value = false
            }
        }
    }

    fun shutdown() {
        if (_pairingUrl.value != null) stopRemote()
        scope.cancel()
    }

    private companion object {
        val ASSET_PATH = Regex("^/(?:index\\.html|manifest\\.webmanifest|[^/]+\\.(?:png|svg|ico)|assets/[A-Za-z0-9._-]+)$")
    }
}
