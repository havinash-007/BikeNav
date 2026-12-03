package com.bikenav.navigation

import android.annotation.SuppressLint
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import com.bikenav.core.AppGraph
import com.bikenav.core.Destination
import com.bikenav.core.NavigationStateReducer
import com.bikenav.core.RidePhase
import com.bikenav.core.RideState
import com.bikenav.core.RiderSettings
import com.mapbox.api.directions.v5.models.RouteOptions
import com.mapbox.common.location.Location
import com.mapbox.geojson.Point
import com.mapbox.navigation.base.route.NavigationRoute
import com.mapbox.navigation.base.route.NavigationRouterCallback
import com.mapbox.navigation.base.route.RouterFailure
import com.mapbox.navigation.base.trip.model.RouteProgress
import com.mapbox.navigation.base.trip.model.RouteProgressState
import com.mapbox.navigation.core.directions.session.RoutesObserver
import com.mapbox.navigation.core.trip.session.LocationMatcherResult
import com.mapbox.navigation.core.trip.session.LocationObserver
import com.mapbox.navigation.core.trip.session.RouteProgressObserver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class NavigationController(
    private val context: Context,
    private val graph: AppGraph,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val navigation = graph.navigation
    private var settings = RiderSettings()
    private var started = false
    private var routeRequestId: Long? = null

    private val _state = MutableStateFlow(RideState())
    val state: StateFlow<RideState> = _state.asStateFlow()
    private val _previewRoutes = MutableStateFlow<List<NavigationRoute>>(emptyList())
    val previewRoutes: StateFlow<List<NavigationRoute>> = _previewRoutes.asStateFlow()
    private val _activeRoutes = MutableStateFlow<List<NavigationRoute>>(emptyList())
    val activeRoutes: StateFlow<List<NavigationRoute>> = _activeRoutes.asStateFlow()
    private val _routeProgress = MutableStateFlow<RouteProgress?>(null)
    val routeProgress: StateFlow<RouteProgress?> = _routeProgress.asStateFlow()
    private val _cameraCommands = MutableSharedFlow<CameraCommand>(extraBufferCapacity = 1)
    val cameraCommands: SharedFlow<CameraCommand> = _cameraCommands.asSharedFlow()

    private val connectivityManager = context.getSystemService(ConnectivityManager::class.java)
    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) = updateOnline()
        override fun onLost(network: Network) = updateOnline()
        override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) = updateOnline()
    }

    private val locationObserver = object : LocationObserver {
        override fun onNewRawLocation(rawLocation: Location) = Unit

        override fun onNewLocationMatcherResult(result: LocationMatcherResult) {
            val location = result.enhancedLocation
            graph.locationProvider.changePosition(location, result.keyPoints)
            _state.update {
                it.copy(
                    locationAvailable = true,
                    speedMetersPerSecond = location.speed?.takeIf { it.isFinite() && it >= 0.0 },
                    message = if (it.locationAvailable) it.message else "GPS connected",
                ).next()
            }
        }
    }

    private val routesObserver = RoutesObserver { result ->
        _activeRoutes.value = result.navigationRoutes
        if (result.navigationRoutes.isNotEmpty() && _state.value.phase == RidePhase.NAVIGATING) {
            val route = result.navigationRoutes.first()
            _state.update {
                it.copy(
                    routeOrigin = route.origin,
                    warning = exclusionWarning(),
                ).next()
            }
        }
    }

    private val routeProgressObserver = RouteProgressObserver { progress ->
        _routeProgress.value = progress
        val durationSeconds = progress.durationRemaining
        _state.update {
            it.copy(
                nextInstruction = progress.bannerInstructions?.primary()?.text().orEmpty(),
                nextDistanceMeters = progress.currentLegProgress?.currentStepProgress?.distanceRemaining?.toDouble(),
                distanceRemainingMeters = progress.distanceRemaining.toDouble(),
                durationRemainingSeconds = durationSeconds,
                etaEpochMillis = System.currentTimeMillis() + (durationSeconds * 1000).toLong(),
                message = if (progress.currentState == RouteProgressState.COMPLETE) {
                    "Arrived at destination"
                } else {
                    it.message
                },
            ).next()
        }
    }

    @SuppressLint("MissingPermission")
    fun start() {
        if (started) return
        started = true
        scope.launch {
            graph.savedDestinationStore.load()
            graph.settingsStore.settings.collect { value ->
                settings = value
                _state.update {
                    it.copy(
                        muted = value.muted,
                        avoidHighways = value.avoidHighways,
                        avoidTolls = value.avoidTolls,
                    ).next()
                }
            }
        }
        scope.launch {
            graph.savedDestinationStore.destinations.collect { recents ->
                _state.update { it.copy(recents = recents).next() }
            }
        }
        runCatching { connectivityManager.registerDefaultNetworkCallback(networkCallback) }
        updateOnline()
        navigation.registerLocationObserver(locationObserver)
        navigation.registerRoutesObserver(routesObserver)
        navigation.registerRouteProgressObserver(routeProgressObserver)
        navigation.startTripSession()
    }

    fun stop() {
        if (!started) return
        started = false
        runCatching { connectivityManager.unregisterNetworkCallback(networkCallback) }
        navigation.unregisterLocationObserver(locationObserver)
        navigation.unregisterRoutesObserver(routesObserver)
        navigation.unregisterRouteProgressObserver(routeProgressObserver)
        navigation.stopTripSession()
        scope.cancel()
    }

    fun search(query: String) {
        scope.launch {
            val cleanQuery = query.trim().take(256)
            if (cleanQuery.isEmpty()) {
                _state.update { it.copy(searchResults = graph.savedDestinationStore.search("")).next() }
                return@launch
            }
            if (!_state.value.online) {
                _state.update {
                    it.copy(
                        searchResults = graph.searchRepository.searchSaved(cleanQuery),
                        searching = false,
                        message = "Saved destinations only. Connect the Realme to the internet for place search.",
                    ).next()
                }
                return@launch
            }
            _state.update { it.copy(searching = true, message = "Searching…").next() }
            val origin = currentPoint()
            graph.searchRepository.search(cleanQuery, origin).fold(
                onSuccess = { results ->
                    _state.update {
                        it.copy(
                            searching = false,
                            searchResults = results,
                            message = if (results.isEmpty()) "No places found. Try a different search." else "",
                        ).next()
                    }
                },
                onFailure = {
                    _state.update { state ->
                        state.copy(
                            searching = false,
                            searchResults = graph.searchRepository.searchSaved(cleanQuery),
                            message = "Online search failed. Showing saved destinations only.",
                        ).next()
                    }
                },
            )
        }
    }

    fun selectSearchResult(id: String) {
        scope.launch {
            _state.update { it.copy(message = "Resolving destination…").next() }
            graph.searchRepository.selectSearchResult(id).fold(
                onSuccess = { destination -> selectDestination(destination) },
                onFailure = { error -> showError(error.message ?: "Could not select destination") },
            )
        }
    }

    fun selectSavedDestination(id: String) {
        scope.launch {
            val destination = graph.searchRepository.selectSavedDestination(id)
            if (destination == null) showError("Saved destination not found") else selectDestination(destination)
        }
    }

    fun selectDestination(destination: Destination) {
        scope.launch { graph.savedDestinationStore.save(destination) }
        val originLocation = graph.locationProvider.lastLocation
        if (originLocation == null) {
            showError("Waiting for GPS. Move to an open area and try again.")
            return
        }
        navigation.setNavigationRoutes(emptyList())
        _activeRoutes.value = emptyList()
        _routeProgress.value = null
        _previewRoutes.value = emptyList()
        _state.update { NavigationStateReducer.routeLoading(it, destination) }
        val origin = Point.fromLngLat(originLocation.longitude, originLocation.latitude)
        val target = Point.fromLngLat(destination.longitude, destination.latitude)
        cancelRouteRequest()
        routeRequestId = navigation.requestRoutes(
            RouteRequestFactory.create(
                context = context,
                origin = origin,
                destination = target,
                settings = settings,
                bearingDegrees = originLocation.bearing,
                originZLevel = navigation.getZLevel(),
            ),
            routeCallback,
        )
    }

    private val routeCallback = object : NavigationRouterCallback {
        override fun onRoutesReady(routes: List<NavigationRoute>, routerOrigin: String) {
            routeRequestId = null
            if (routes.isEmpty()) {
                showError("No route found for this destination")
                return
            }
            _previewRoutes.value = routes
            val route = routes.first()
            _state.update {
                NavigationStateReducer.preview(
                    state = it,
                    distanceMeters = route.directionsRoute.distance(),
                    durationSeconds = route.directionsRoute.duration(),
                    origin = routerOrigin,
                    warning = exclusionWarning(),
                )
            }
        }

        override fun onFailure(reasons: List<RouterFailure>, routeOptions: RouteOptions) {
            routeRequestId = null
            showError("Route unavailable. Check internet or downloaded region coverage.")
        }

        override fun onCanceled(routeOptions: RouteOptions, routerOrigin: String) {
            routeRequestId = null
        }
    }

    fun startNavigation() {
        val routes = _previewRoutes.value
        if (routes.isEmpty()) {
            showError("Choose a destination and wait for the route preview")
            return
        }
        navigation.setNavigationRoutes(routes)
        _activeRoutes.value = routes
        _state.update { NavigationStateReducer.navigating(it) }
        sendCameraCommand(CameraCommand.OVERVIEW)
    }

    fun stopNavigation() {
        navigation.setNavigationRoutes(emptyList())
        cancelRouteRequest()
        _previewRoutes.value = emptyList()
        _activeRoutes.value = emptyList()
        _routeProgress.value = null
        _state.update { NavigationStateReducer.stopped(it) }
    }

    fun setMuted(muted: Boolean) = scope.launch { graph.settingsStore.setMuted(muted) }
    fun setAvoidHighways(avoid: Boolean) = scope.launch { graph.settingsStore.setAvoidHighways(avoid) }
    fun setAvoidTolls(avoid: Boolean) = scope.launch { graph.settingsStore.setAvoidTolls(avoid) }
    fun sendCameraCommand(command: CameraCommand) { _cameraCommands.tryEmit(command) }

    fun currentPoint(): Point? = graph.locationProvider.lastLocation?.let {
        Point.fromLngLat(it.longitude, it.latitude)
    }

    private fun cancelRouteRequest() {
        val requestId = routeRequestId ?: return
        routeRequestId = null
        navigation.cancelRouteRequest(requestId)
    }

    private fun exclusionWarning(): String {
        return if (settings.avoidHighways || settings.avoidTolls) {
            "Avoid preferences are best effort. Review this route for roads you asked to avoid before riding."
        } else {
            ""
        }
    }

    private fun updateOnline() {
        val capabilities = connectivityManager.getNetworkCapabilities(connectivityManager.activeNetwork)
        val online = capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        _state.update { it.copy(online = online).next() }
    }

    private fun showError(message: String) {
        _state.update { NavigationStateReducer.error(it, message) }
    }
}

enum class CameraCommand { RECENTER, OVERVIEW, ZOOM_IN, ZOOM_OUT }
