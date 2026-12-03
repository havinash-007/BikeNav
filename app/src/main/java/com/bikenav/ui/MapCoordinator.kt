package com.bikenav.ui

import android.content.res.ColorStateList
import android.view.View
import android.content.res.Configuration
import androidx.core.content.ContextCompat
import androidx.core.view.doOnLayout
import androidx.core.view.isVisible
import com.bikenav.R
import com.bikenav.core.AppGraph
import com.bikenav.core.ThemePreference
import com.bikenav.databinding.ActivityMainBinding
import com.bikenav.navigation.CameraCommand
import com.bikenav.navigation.NavigationController
import com.mapbox.common.location.Location
import com.mapbox.maps.CameraOptions
import com.mapbox.maps.CoordinateBounds
import com.mapbox.maps.EdgeInsets
import com.mapbox.maps.ImageHolder
import com.mapbox.maps.MapView
import com.mapbox.maps.dsl.cameraOptions
import com.mapbox.maps.plugin.LocationPuck2D
import com.mapbox.maps.plugin.Plugin
import com.mapbox.maps.plugin.animation.MapAnimationOptions
import com.mapbox.maps.plugin.animation.camera
import com.mapbox.maps.plugin.compass.CompassPlugin
import com.mapbox.maps.plugin.locationcomponent.location
import com.mapbox.maps.plugin.scalebar.ScaleBarPlugin
import com.mapbox.navigation.base.formatter.DistanceFormatterOptions
import com.mapbox.navigation.base.route.NavigationRoute
import com.mapbox.navigation.core.trip.session.LocationMatcherResult
import com.mapbox.navigation.core.trip.session.LocationObserver
import com.mapbox.navigation.tripdata.maneuver.api.MapboxManeuverApi
import com.mapbox.navigation.tripdata.progress.api.MapboxTripProgressApi
import com.mapbox.navigation.tripdata.progress.model.DistanceRemainingFormatter
import com.mapbox.navigation.tripdata.progress.model.EstimatedTimeOfArrivalFormatter
import com.mapbox.navigation.tripdata.progress.model.PercentDistanceTraveledFormatter
import com.mapbox.navigation.tripdata.progress.model.TimeRemainingFormatter
import com.mapbox.navigation.tripdata.progress.model.TripProgressUpdateFormatter
import com.mapbox.navigation.ui.components.tripprogress.model.TripProgressViewOptions
import com.mapbox.navigation.ui.maps.NavigationStyles
import com.mapbox.navigation.ui.maps.camera.NavigationCamera
import com.mapbox.navigation.ui.maps.camera.data.MapboxNavigationViewportDataSource
import com.mapbox.navigation.ui.maps.camera.lifecycle.NavigationBasicGesturesHandler
import com.mapbox.navigation.ui.maps.camera.transition.NavigationCameraTransitionOptions
import com.mapbox.navigation.ui.maps.route.arrow.api.MapboxRouteArrowApi
import com.mapbox.navigation.ui.maps.route.arrow.api.MapboxRouteArrowView
import com.mapbox.navigation.ui.maps.route.arrow.model.RouteArrowOptions
import com.mapbox.navigation.ui.maps.route.line.api.MapboxRouteLineApi
import com.mapbox.navigation.ui.maps.route.line.api.MapboxRouteLineView
import com.mapbox.navigation.ui.maps.route.line.model.MapboxRouteLineApiOptions
import com.mapbox.navigation.ui.maps.route.line.model.MapboxRouteLineViewOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class MapCoordinator(
    private val activity: MainActivity,
    private val binding: ActivityMainBinding,
    private val graph: AppGraph,
    private val controller: NavigationController,
) {
    private val mapView: MapView = binding.mapView
    private val mapboxMap = mapView.mapboxMap
    private val viewportDataSource = MapboxNavigationViewportDataSource(mapboxMap)
    private val navigationCamera = NavigationCamera(mapboxMap, mapView.camera, viewportDataSource)
    private val routeLineApi = MapboxRouteLineApi(MapboxRouteLineApiOptions.Builder().build())
    private val routeLineView = MapboxRouteLineView(
        MapboxRouteLineViewOptions.Builder(activity).routeLineBelowLayerId("road-label-navigation").build(),
    )
    private val routeArrowApi = MapboxRouteArrowApi()
    private val routeArrowView = MapboxRouteArrowView(RouteArrowOptions.Builder(activity).build())
    private val maneuverApi = MapboxManeuverApi(
        com.mapbox.navigation.core.formatter.MapboxDistanceFormatter(
            DistanceFormatterOptions.Builder(activity).build(),
        ),
    )
    private val tripProgressApi = MapboxTripProgressApi(
        TripProgressUpdateFormatter.Builder(activity)
            .distanceRemainingFormatter(DistanceRemainingFormatter(DistanceFormatterOptions.Builder(activity).build()))
            .timeRemainingFormatter(TimeRemainingFormatter(activity))
            .percentRouteTraveledFormatter(PercentDistanceTraveledFormatter())
            .estimatedTimeOfArrivalFormatter(EstimatedTimeOfArrivalFormatter(activity))
            .build(),
    )
    private var displayedRoutes = listOf<NavigationRoute>()
    private var styleReady = false
    private var currentStyle = ""
    private var firstLocation = true

    private val locationObserver = object : LocationObserver {
        override fun onNewRawLocation(rawLocation: Location) = Unit
        override fun onNewLocationMatcherResult(result: LocationMatcherResult) {
            viewportDataSource.onLocationChanged(result.enhancedLocation)
            viewportDataSource.evaluate()
            if (firstLocation) {
                firstLocation = false
                navigationCamera.requestNavigationCameraToFollowing(
                    NavigationCameraTransitionOptions.Builder().maxDuration(0).build(),
                )
            }
        }
    }

    fun start(scope: CoroutineScope) {
        mapView.getPlugin<ScaleBarPlugin>(Plugin.MAPBOX_SCALEBAR_PLUGIN_ID)?.enabled = false
        mapView.getPlugin<CompassPlugin>(Plugin.MAPBOX_COMPASS_PLUGIN_ID)?.enabled = false
        binding.maneuverView.upcomingManeuverRenderingEnabled = false
        val accent = ContextCompat.getColor(activity, R.color.accent)
        binding.tripProgressView.updateOptions(
            TripProgressViewOptions.Builder()
                .backgroundColor(R.color.surface)
                .timeRemainingTextAppearance(R.style.TripProgressPrimaryText)
                .distanceRemainingTextAppearance(R.style.TripProgressPrimaryText)
                .estimatedArrivalTimeTextAppearance(R.style.TripProgressSecondaryText)
                .distanceRemainingIconTint(ColorStateList.valueOf(accent))
                .estimatedArrivalTimeIconTint(ColorStateList.valueOf(accent))
                .build(),
        )
        mapView.doOnLayout { updateViewportPadding() }
        binding.maneuverView.doOnLayout { updateViewportPadding() }
        scope.launch {
            controller.state.map { it.phase }.distinctUntilChanged().collect {
                updateViewportPadding()
            }
        }
        mapView.camera.addCameraAnimationsLifecycleListener(NavigationBasicGesturesHandler(navigationCamera))
        mapView.location.apply {
            setLocationProvider(graph.locationProvider)
            locationPuck = LocationPuck2D(
                bearingImage = ImageHolder.from(com.mapbox.navigation.ui.components.R.drawable.mapbox_navigation_puck_icon),
            )
            puckBearingEnabled = true
            enabled = true
        }
        graph.navigation.registerLocationObserver(locationObserver)

        scope.launch {
            graph.settingsStore.settings.collect { settings ->
                val night = when (settings.theme) {
                    ThemePreference.DAY -> false
                    ThemePreference.NIGHT -> true
                    ThemePreference.AUTO -> activity.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
                }
                loadStyle(if (night) NavigationStyles.NAVIGATION_NIGHT_STYLE else NavigationStyles.NAVIGATION_DAY_STYLE)
            }
        }
        scope.launch {
            combine(controller.previewRoutes, controller.activeRoutes) { preview, active ->
                active.ifEmpty { preview }
            }.collect { routes ->
                displayedRoutes = routes
                renderRoutes()
                if (routes.isNotEmpty()) {
                    viewportDataSource.onRouteChanged(routes.first())
                    viewportDataSource.evaluate()
                } else {
                    viewportDataSource.clearRouteData()
                    viewportDataSource.evaluate()
                }
            }
        }
        scope.launch {
            controller.routeProgress.collect { progress ->
                if (progress == null) return@collect
                viewportDataSource.onRouteProgressChanged(progress)
                viewportDataSource.evaluate()
                val style = mapboxMap.style
                if (style != null) {
                    routeArrowView.renderManeuverUpdate(style, routeArrowApi.addUpcomingManeuverArrow(progress))
                }
                binding.maneuverView.renderManeuvers(maneuverApi.getManeuvers(progress))
                binding.maneuverView.updateSubManeuverViewVisibility(View.GONE)
                binding.tripProgressView.render(tripProgressApi.getTripProgress(progress))
            }
        }
        scope.launch {
            controller.cameraCommands.collect { command ->
                when (command) {
                    CameraCommand.RECENTER -> navigationCamera.requestNavigationCameraToFollowing()
                    CameraCommand.OVERVIEW -> navigationCamera.requestNavigationCameraToOverview()
                    CameraCommand.ZOOM_IN -> zoom(1.0)
                    CameraCommand.ZOOM_OUT -> zoom(-1.0)
                }
            }
        }
    }

    private fun updateViewportPadding() {
        val density = activity.resources.displayMetrics.density
        val side = 16.0 * density
        val top = 64.0 * density
        val bottom = 56.0 * density
        val landscapeManeuverInset = activity.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE &&
            binding.maneuverView.isVisible
        val left = if (landscapeManeuverInset) {
            minOf(320.0 * density, mapView.width * 0.52)
        } else {
            side
        }
        viewportDataSource.overviewPadding = EdgeInsets(top, left, bottom, side)
        viewportDataSource.followingPadding = EdgeInsets(top, left, bottom, side)
        viewportDataSource.evaluate()
    }

    private fun loadStyle(uri: String) {
        if (currentStyle == uri) return
        currentStyle = uri
        styleReady = false
        mapboxMap.loadStyle(uri) { style ->
            styleReady = true
            routeLineView.initializeLayers(style)
            renderRoutes()
        }
    }

    private fun renderRoutes() {
        val style = mapboxMap.style ?: return
        if (!styleReady) return
        if (displayedRoutes.isEmpty()) {
            routeLineApi.clearRouteLine { value -> routeLineView.renderClearRouteLineValue(style, value) }
            routeArrowView.render(style, routeArrowApi.clearArrows())
        } else {
            routeLineApi.setNavigationRoutes(displayedRoutes) { value ->
                routeLineView.renderRouteDrawData(style, value)
            }
        }
    }

    private fun zoom(delta: Double) {
        mapView.camera.easeTo(
            CameraOptions.Builder().zoom((mapboxMap.cameraState.zoom + delta).coerceIn(3.0, 20.0)).build(),
            MapAnimationOptions.Builder().duration(200).build(),
        )
    }

    fun visibleBounds(): CoordinateBounds = mapboxMap.coordinateBoundsForCamera(
        cameraOptions(mapboxMap.cameraState) {},
    )

    fun onStart() = mapView.onStart()
    fun onStop() = mapView.onStop()
    fun onLowMemory() = mapView.onLowMemory()

    fun onDestroy() {
        graph.navigation.unregisterLocationObserver(locationObserver)
        maneuverApi.cancel()
        routeLineApi.cancel()
        routeLineView.cancel()
        mapView.onDestroy()
    }
}
