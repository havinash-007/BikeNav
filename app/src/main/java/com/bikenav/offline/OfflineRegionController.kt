package com.bikenav.offline

import android.content.Context
import com.bikenav.core.AppGraph
import com.bikenav.core.OfflineRegionInfo
import com.mapbox.common.Cancelable
import com.mapbox.common.TileRegionLoadOptions
import com.mapbox.bindgen.Value
import com.mapbox.geojson.Point
import com.mapbox.geojson.Polygon
import com.mapbox.maps.CoordinateBounds
import com.mapbox.maps.GlyphsRasterizationMode
import com.mapbox.maps.OfflineManager
import com.mapbox.maps.StylePackLoadOptions
import com.mapbox.maps.TilesetDescriptorOptions
import com.mapbox.navigation.ui.maps.NavigationStyles
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class OfflineRegionController(
    private val context: Context,
    private val graph: AppGraph,
) {
    private val offlineManager = OfflineManager()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var downloadJob: Job? = null
    private var activeCancelable: Cancelable? = null
    private val _regions = MutableStateFlow<List<OfflineRegionInfo>>(emptyList())
    val regions: StateFlow<List<OfflineRegionInfo>> = _regions.asStateFlow()

    fun refresh() {
        graph.tileStore.getAllTileRegions { expected ->
            scope.launch {
                expected.onValue { tileRegions ->
                    val current = _regions.value.associateBy { it.id }
                    _regions.value = tileRegions.map { region ->
                        current[region.id] ?: OfflineRegionInfo(
                            id = region.id,
                            name = region.id.removePrefix("bikenav-").replace('-', ' '),
                            progress = if (region.completedResourceCount >= region.requiredResourceCount) 100 else 0,
                            complete = region.completedResourceCount >= region.requiredResourceCount,
                        )
                    }
                }.onError {
                    _regions.update { regions ->
                        regions.map { region -> region.copy(message = "Could not refresh offline regions") }
                    }
                }
            }
        }
    }

    fun downloadVisibleRegion(name: String, bounds: CoordinateBounds) {
        if (downloadJob?.isActive == true) return
        val validation = OfflineRegionPlan.validationError(bounds)
        if (validation != null) {
            _regions.update { listOf(OfflineRegionInfo("validation", "Download unavailable", message = validation)) + it }
            return
        }
        val cleanName = name.trim().ifEmpty { "Riding area" }.take(60)
        val id = "bikenav-${cleanName.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')}-${System.currentTimeMillis()}"
        _regions.update {
            listOf(OfflineRegionInfo(id, cleanName, downloading = true, message = "Preparing download…")) +
                it.filterNot { region -> region.id == "validation" }
        }
        downloadJob = scope.launch {
            try {
                loadStylePack(NavigationStyles.NAVIGATION_DAY_STYLE)
                updateProgress(id, 5, "Day style ready. Downloading night style…")
                loadStylePack(NavigationStyles.NAVIGATION_NIGHT_STYLE)
                updateProgress(id, 10, "Styles ready. Downloading map and navigation tiles…")
                loadTileRegion(id, cleanName, bounds)
                _regions.update { regions ->
                    regions.map { region ->
                        if (region.id == id) region.copy(progress = 100, downloading = false, complete = true, message = "Ready offline") else region
                    }
                }
            } catch (error: Exception) {
                _regions.update { regions ->
                    regions.map { region ->
                        if (region.id == id) region.copy(downloading = false, message = error.message ?: "Download failed") else region
                    }
                }
            } finally {
                activeCancelable = null
                refresh()
            }
        }
    }

    fun cancel(id: String) {
        activeCancelable?.cancel()
        downloadJob?.cancel()
        _regions.update { regions ->
            regions.map { region -> if (region.id == id) region.copy(downloading = false, message = "Download cancelled") else region }
        }
    }

    fun delete(id: String) {
        if (id.startsWith("bikenav-")) graph.tileStore.removeTileRegion(id)
        _regions.update { regions -> regions.filterNot { it.id == id } }
        refresh()
    }

    private suspend fun loadStylePack(styleUri: String) = suspendCancellableCoroutine<Unit> { continuation ->
        val options = StylePackLoadOptions.Builder()
            .glyphsRasterizationMode(GlyphsRasterizationMode.IDEOGRAPHS_RASTERIZED_LOCALLY)
            .acceptExpired(false)
            .build()
        val cancelable = offlineManager.loadStylePack(styleUri, options, { }) { expected ->
            expected.onValue { if (continuation.isActive) continuation.resume(Unit) }
                .onError { if (continuation.isActive) continuation.resumeWithException(Exception("Style download failed: ${it.message}")) }
        }
        activeCancelable = cancelable
        continuation.invokeOnCancellation { cancelable.cancel() }
    }

    private suspend fun loadTileRegion(id: String, name: String, bounds: CoordinateBounds) =
        suspendCancellableCoroutine<Unit> { continuation ->
            val pixelRatio = context.resources.displayMetrics.density
            val dayDescriptor = offlineManager.createTilesetDescriptor(
                TilesetDescriptorOptions.Builder()
                    .styleURI(NavigationStyles.NAVIGATION_DAY_STYLE)
                    .pixelRatio(pixelRatio)
                    .minZoom(OfflineRegionPlan.MIN_ZOOM.toByte())
                    .maxZoom(OfflineRegionPlan.MAX_ZOOM.toByte())
                    .build(),
            )
            val nightDescriptor = offlineManager.createTilesetDescriptor(
                TilesetDescriptorOptions.Builder()
                    .styleURI(NavigationStyles.NAVIGATION_NIGHT_STYLE)
                    .pixelRatio(pixelRatio)
                    .minZoom(OfflineRegionPlan.MIN_ZOOM.toByte())
                    .maxZoom(OfflineRegionPlan.MAX_ZOOM.toByte())
                    .build(),
            )
            val navigationDescriptor = graph.navigation.tilesetDescriptorFactory.getLatest()
            val geometry = Polygon.fromLngLats(
                listOf(
                    listOf(
                        Point.fromLngLat(bounds.southwest.longitude(), bounds.southwest.latitude()),
                        Point.fromLngLat(bounds.northeast.longitude(), bounds.southwest.latitude()),
                        Point.fromLngLat(bounds.northeast.longitude(), bounds.northeast.latitude()),
                        Point.fromLngLat(bounds.southwest.longitude(), bounds.northeast.latitude()),
                        Point.fromLngLat(bounds.southwest.longitude(), bounds.southwest.latitude()),
                    ),
                ),
            )
            val options = TileRegionLoadOptions.Builder()
                .geometry(geometry)
                .descriptors(listOf(dayDescriptor, nightDescriptor, navigationDescriptor))
                .metadata(Value.valueOf(hashMapOf("name" to Value.valueOf(name))))
                .acceptExpired(false)
                .build()
            val cancelable = graph.tileStore.loadTileRegion(
                id,
                options,
                { progress ->
                    val fraction = if (progress.requiredResourceCount > 0) {
                        progress.completedResourceCount.toDouble() / progress.requiredResourceCount
                    } else {
                        0.0
                    }
                    updateProgress(id, 10 + (fraction * 89).toInt(), "Downloading map and navigation tiles…")
                },
                { expected ->
                    expected.onValue { if (continuation.isActive) continuation.resume(Unit) }
                        .onError { if (continuation.isActive) continuation.resumeWithException(Exception("Offline region failed: ${it.message}")) }
                },
            )
            activeCancelable = cancelable
            continuation.invokeOnCancellation { cancelable.cancel() }
        }

    private fun updateProgress(id: String, progress: Int, message: String) {
        _regions.update { regions ->
            regions.map { region ->
                if (region.id == id) region.copy(progress = progress.coerceIn(0, 99), message = message) else region
            }
        }
    }

    fun shutdown() {
        activeCancelable?.cancel()
        scope.cancel()
    }
}
