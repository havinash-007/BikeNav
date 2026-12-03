package com.bikenav.navigation

import android.app.Service
import android.content.Intent
import android.os.Binder
import android.os.IBinder
import com.bikenav.BikeNavApplication
import com.bikenav.offline.OfflineRegionController
import com.bikenav.remote.RemoteServer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class NavigationService : Service() {
    private lateinit var graph: com.bikenav.core.AppGraph
    lateinit var controller: NavigationController
        private set
    lateinit var remoteServer: RemoteServer
        private set
    lateinit var offlineRegions: OfflineRegionController
        private set
    private lateinit var voice: VoiceController
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var voiceRegistered = false
    private var running = false

    override fun onCreate() {
        super.onCreate()
        graph = (application as BikeNavApplication).graph
        controller = NavigationController(this, graph)
        voice = VoiceController(this)
        remoteServer = RemoteServer(this, controller)
        offlineRegions = OfflineRegionController(this, graph)
        NotificationFactory.createChannel(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        startForeground(NotificationFactory.NOTIFICATION_ID, NotificationFactory.navigationNotification(this))
        if (running) return START_STICKY
        running = true
        controller.start()
        if (!voiceRegistered) {
            graph.navigation.registerVoiceInstructionsObserver(voice.observer)
            voiceRegistered = true
        }
        scope.launch {
            controller.state.collect { state ->
                voice.setMuted(state.muted)
            }
        }
        offlineRegions.refresh()
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder = LocalBinder()

    override fun onDestroy() {
        running = false
        remoteServer.shutdown()
        offlineRegions.shutdown()
        if (voiceRegistered) graph.navigation.unregisterVoiceInstructionsObserver(voice.observer)
        voice.shutdown()
        controller.stopNavigation()
        controller.stop()
        scope.cancel()
        super.onDestroy()
    }

    inner class LocalBinder : Binder() {
        val service: NavigationService get() = this@NavigationService
    }

    companion object {
        const val ACTION_STOP = "com.bikenav.action.STOP"
    }
}
