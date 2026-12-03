package com.bikenav.core

import android.content.Context
import com.bikenav.search.DestinationSearchRepository
import com.bikenav.storage.SavedDestinationStore
import com.bikenav.storage.SettingsStore
import com.mapbox.common.MapboxOptions
import com.mapbox.common.TileStore
import com.mapbox.common.TileStoreOptions
import com.mapbox.bindgen.Value
import com.mapbox.maps.MapboxMapsOptions
import com.mapbox.navigation.base.options.NavigationOptions
import com.mapbox.navigation.base.options.RoutingTilesOptions
import com.mapbox.navigation.core.MapboxNavigation
import com.mapbox.navigation.core.MapboxNavigationProvider
import com.mapbox.navigation.ui.maps.location.NavigationLocationProvider
import java.io.File

class AppGraph(context: Context, accessToken: String) {
    private val appContext = context.applicationContext
    val tileStore: TileStore
    val navigation: MapboxNavigation
    val locationProvider = NavigationLocationProvider()
    val settingsStore = SettingsStore(appContext)
    val savedDestinationStore = SavedDestinationStore(appContext)
    val searchRepository: DestinationSearchRepository

    init {
        require(accessToken.startsWith("pk.")) {
            "Add a public Mapbox token (pk…) to local.properties before running BikeNav."
        }
        MapboxOptions.accessToken = accessToken
        val mapboxDirectory = File(appContext.filesDir, "mapbox").apply { mkdirs() }
        TileStore.setRootPath(File(mapboxDirectory, "tile_store").absolutePath)
        tileStore = TileStore.create()
        tileStore.setOption(
            TileStoreOptions.DISK_QUOTA,
            Value.valueOf(MAX_TILE_STORE_BYTES),
        )
        MapboxMapsOptions.tileStore = tileStore

        val routingTilesOptions = RoutingTilesOptions.Builder()
            .tileStore(tileStore)
            .tilesProfile(ROUTING_PROFILE)
            .filePath(File(mapboxDirectory, "navigation").absolutePath)
            .build()
        navigation = MapboxNavigationProvider.create(
            NavigationOptions.Builder(appContext)
                .routingTilesOptions(routingTilesOptions)
                .build(),
        )
        searchRepository = DestinationSearchRepository(savedDestinationStore)
    }

    companion object {
        const val ROUTING_PROFILE = "driving-traffic"
        const val MAX_TILE_STORE_BYTES = 2L * 1024L * 1024L * 1024L
    }
}
