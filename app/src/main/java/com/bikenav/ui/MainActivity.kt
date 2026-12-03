package com.bikenav.ui

import android.Manifest
import android.app.Dialog
import android.content.res.ColorStateList
import android.graphics.drawable.ColorDrawable
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.IBinder
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.bikenav.BikeNavApplication
import com.bikenav.R
import com.bikenav.core.RidePhase
import com.bikenav.core.RideState
import com.bikenav.databinding.ActivityMainBinding
import com.bikenav.databinding.DialogOfflineRegionsBinding
import com.bikenav.databinding.DialogPairingBinding
import com.bikenav.databinding.DialogSearchBinding
import com.bikenav.navigation.CameraCommand
import com.bikenav.navigation.NavigationService
import com.bikenav.remote.PairingQrFactory
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

class MainActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMainBinding
    private val graph by lazy { (application as BikeNavApplication).graph }
    private var navigationService: NavigationService? = null
    private var mapCoordinator: MapCoordinator? = null
    private var stateJob: Job? = null
    private var offlineJob: Job? = null
    private var remoteJob: Job? = null
    private var bound = false
    private var activityStarted = false
    private var latestState = RideState()
    private var remoteConnected = false
    private var searchDialog: Dialog? = null
    private var searchBinding: DialogSearchBinding? = null
    private var offlineDialog: Dialog? = null
    private var pairingDialog: Dialog? = null
    private var pairingBinding: DialogPairingBinding? = null
    private val handler = Handler(Looper.getMainLooper())
    private var searchRunnable: Runnable? = null

    private val searchAdapter = SearchResultsAdapter { destination ->
        val controller = navigationService?.controller ?: return@SearchResultsAdapter
        if (latestState.recents.any { it.id == destination.id }) {
            controller.selectSavedDestination(destination.id)
        } else {
            controller.selectSearchResult(destination.id)
        }
        searchDialog?.dismiss()
    }
    private val offlineAdapter = OfflineRegionsAdapter(
        onCancel = { navigationService?.offlineRegions?.cancel(it) },
        onDelete = { navigationService?.offlineRegions?.delete(it) },
    )

    private val permissionLauncher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (hasLocationPermission()) {
            binding.permissionOverlay.isVisible = false
            startAndBindNavigationService()
        } else {
            binding.permissionOverlay.isVisible = true
            Toast.makeText(this, "Location permission is required for navigation.", Toast.LENGTH_LONG).show()
        }
    }

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            val service = (binder as NavigationService.LocalBinder).service
            navigationService = service
            mapCoordinator = MapCoordinator(this@MainActivity, binding, graph, service.controller).also {
                it.start(lifecycleScope)
                if (activityStarted) it.onStart()
            }
            setControlsEnabled(true)
            observeService(service)
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            navigationService = null
            setControlsEnabled(false)
            stateJob?.cancel()
            offlineJob?.cancel()
            remoteJob?.cancel()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setControlsEnabled(false)
        binding.grantPermissionButton.setOnClickListener { requestLocationPermissions() }
        binding.searchButton.setOnClickListener { showSearch() }
        binding.statusIndicator.setOnClickListener { showConnectionDetails() }
        binding.zoomInButton.setOnClickListener { sendCamera(CameraCommand.ZOOM_IN) }
        binding.zoomOutButton.setOnClickListener { sendCamera(CameraCommand.ZOOM_OUT) }
        binding.recenterButton.setOnClickListener { sendCamera(CameraCommand.RECENTER) }
        binding.overviewButton.setOnClickListener { sendCamera(CameraCommand.OVERVIEW) }
        binding.muteButton.setOnClickListener { navigationService?.controller?.setMuted(!latestState.muted) }
        binding.startButton.setOnClickListener { navigationService?.controller?.startNavigation() }
        binding.stopButton.setOnClickListener { confirmStop() }

        lifecycleScope.launch {
            graph.settingsStore.settings.collect { settings ->
                if (settings.keepAwake) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
        if (hasLocationPermission()) startAndBindNavigationService()
        else binding.permissionOverlay.isVisible = true
    }

    private fun observeService(service: NavigationService) {
        stateJob?.cancel()
        stateJob = lifecycleScope.launch {
            service.controller.state.collect { state ->
                latestState = state
                renderState()
            }
        }
        offlineJob?.cancel()
        offlineJob = lifecycleScope.launch {
            service.offlineRegions.regions.collect { offlineAdapter.submitList(it) }
        }
        remoteJob?.cancel()
        remoteJob = lifecycleScope.launch {
            launch {
                service.remoteServer.clientConnected.collect {
                    remoteConnected = it
                    renderStatus()
                    pairingBinding?.remoteStatus?.text = if (it) "iPhone connected" else "Waiting for iPhone"
                }
            }
            launch {
                service.remoteServer.pairingUrl.collect { url ->
                    val view = pairingBinding ?: return@collect
                    view.pairingUrl.text = url ?: "Remote disabled"
                    view.qrCode.setImageBitmap(url?.let { PairingQrFactory.qrCode(it) })
                    view.toggleRemote.text = if (url == null) "Enable remote" else "Disable remote"
                }
            }
        }
    }

    private fun renderState() {
        val speed = latestState.speedMetersPerSecond
        binding.speedText.text = speed?.let { (it * 3.6).roundToInt().toString() } ?: "--"
        binding.maneuverView.isVisible = latestState.phase == RidePhase.NAVIGATING
        binding.tripProgressView.isVisible = latestState.phase == RidePhase.NAVIGATING
        binding.routeInfoText.isVisible = latestState.phase != RidePhase.NAVIGATING
        binding.routeInfoText.text = when (latestState.phase) {
            RidePhase.IDLE -> latestState.destination?.name ?: "Choose a destination or use the iPhone remote"
            RidePhase.ROUTE_LOADING -> "Building route to ${latestState.destination?.name.orEmpty()}…"
            RidePhase.ROUTE_PREVIEW -> routeSummary()
            RidePhase.NAVIGATING -> ""
            RidePhase.ERROR -> latestState.message
        }
        binding.startButton.isEnabled = latestState.phase == RidePhase.ROUTE_PREVIEW
        binding.startButton.isVisible = true
        binding.stopButton.isVisible = true
        binding.stopButton.isEnabled = latestState.phase != RidePhase.IDLE
        binding.searchButton.text = latestState.destination?.name ?: "Where to?"
        binding.searchButton.isVisible = latestState.phase != RidePhase.NAVIGATING
        binding.searchButton.isEnabled = speed == null || speed < MOVING_SPEED_LIMIT
        binding.muteButton.text = if (latestState.muted) "Unmute" else "Mute"
        val message = when {
            speed != null && speed >= MOVING_SPEED_LIMIT -> "Moving. Park to change destination on the Realme."
            !latestState.online && latestState.message == "GPS connected" ->
                "Offline. Blank map areas need downloaded tiles. Open the status chip for offline maps."
            latestState.message.isNotEmpty() -> latestState.message
            else -> ""
        }
        binding.messageText.text = message
        binding.messageText.isVisible = message.isNotEmpty()
        binding.warningText.text = latestState.warning
        binding.warningText.isVisible = latestState.warning.isNotEmpty()
        searchBinding?.let { view ->
            val query = view.searchInput.text?.toString().orEmpty()
            searchAdapter.submitList(if (query.isBlank()) latestState.recents else latestState.searchResults)
            view.searchHint.text = if (latestState.online) {
                if (latestState.searching) "Searching Mapbox…" else "Online place search. Saved destinations appear when search is empty."
            } else {
                "Offline. Saved destinations only. Downloaded navigation coverage is required for new routes."
            }
        }
        renderStatus()
    }

    private fun renderStatus() {
        val connectivity = if (latestState.online) "Online" else "Offline"
        val gps = if (latestState.locationAvailable) "GPS" else "No GPS"
        val remote = if (remoteConnected) "iPhone" else "No iPhone"
        binding.statusText.text = "$connectivity · $gps · $remote"
        binding.statusIndicator.contentDescription =
            "Connection details: $connectivity, ${if (latestState.locationAvailable) "GPS ready" else "waiting for GPS"}, ${if (remoteConnected) "iPhone linked" else "iPhone not linked"}"
        val dotColor = when {
            latestState.online && latestState.locationAvailable -> R.color.connected
            latestState.online || latestState.locationAvailable -> R.color.warning
            else -> R.color.error
        }
        binding.statusDot.backgroundTintList =
            ColorStateList.valueOf(ContextCompat.getColor(this, dotColor))
    }

    private fun showConnectionDetails() {
        val connectivity = if (latestState.online) "Online" else "Offline"
        val gps = if (latestState.locationAvailable) "GPS ready" else "Waiting for GPS"
        val remote = if (remoteConnected) "iPhone linked" else "iPhone not linked"
        MaterialAlertDialogBuilder(this)
            .setTitle("Connection")
            .setMessage("$connectivity\n$gps\n$remote")
            .setItems(arrayOf("Offline maps", "iPhone remote")) { _, which ->
                when (which) {
                    0 -> showOfflineRegions()
                    1 -> showPairing()
                }
            }
            .setNegativeButton("Close", null)
            .show()
    }

    private fun routeSummary(): String {
        val distance = formatDistance(latestState.routeDistanceMeters)
        val duration = formatDuration(latestState.routeDurationSeconds)
        val origin = when {
            latestState.routeOrigin.contains("ONBOARD", ignoreCase = true) -> "On-device route"
            latestState.routeOrigin.isNotEmpty() -> "Online route"
            else -> "Route ready"
        }
        return "$distance  |  $duration  |  $origin"
    }

    private fun showSearch() {
        val service = navigationService ?: return
        val view = DialogSearchBinding.inflate(layoutInflater)
        searchBinding = view
        view.searchResults.layoutManager = LinearLayoutManager(this)
        view.searchResults.adapter = searchAdapter
        view.avoidHighways.isChecked = latestState.avoidHighways
        view.avoidTolls.isChecked = latestState.avoidTolls
        view.avoidHighways.setOnCheckedChangeListener { _, checked -> service.controller.setAvoidHighways(checked) }
        view.avoidTolls.setOnCheckedChangeListener { _, checked -> service.controller.setAvoidTolls(checked) }
        view.searchInput.setOnEditorActionListener { _, action, _ ->
            if (action == EditorInfo.IME_ACTION_SEARCH) {
                service.controller.search(view.searchInput.text.toString())
                true
            } else false
        }
        view.searchInput.doAfterTextChanged { text ->
            searchRunnable?.let(handler::removeCallbacks)
            val runnable = Runnable { service.controller.search(text?.toString().orEmpty()) }
            searchRunnable = runnable
            handler.postDelayed(runnable, 350)
        }
        val dialog = fullScreenDialog()
        dialog.setContentView(view.root)
        dialog.setOnDismissListener {
            searchRunnable?.let(handler::removeCallbacks)
            searchBinding = null
            searchDialog = null
        }
        searchDialog = dialog
        dialog.show()
        service.controller.search("")
        renderState()
    }

    private fun showOfflineRegions() {
        val service = navigationService ?: return
        val view = DialogOfflineRegionsBinding.inflate(layoutInflater)
        view.offlineRegions.layoutManager = LinearLayoutManager(this)
        view.offlineRegions.adapter = offlineAdapter
        view.downloadRegion.setOnClickListener {
            val bounds = mapCoordinator?.visibleBounds()
            if (bounds == null) Toast.makeText(this, "Map is still loading.", Toast.LENGTH_SHORT).show()
            else service.offlineRegions.downloadVisibleRegion(view.regionName.text.toString(), bounds)
        }
        val dialog = fullScreenDialog()
        dialog.setContentView(view.root)
        dialog.setOnDismissListener { offlineDialog = null }
        offlineDialog = dialog
        dialog.show()
        service.offlineRegions.refresh()
    }

    private fun showPairing() {
        val service = navigationService ?: return
        val view = DialogPairingBinding.inflate(layoutInflater)
        pairingBinding = view
        view.remoteStatus.text = if (remoteConnected) "iPhone connected" else "Waiting for iPhone"
        view.pairingUrl.text = service.remoteServer.pairingUrl.value ?: "Remote disabled"
        view.toggleRemote.text = if (service.remoteServer.pairingUrl.value == null) "Enable remote" else "Disable remote"
        view.qrCode.setImageBitmap(service.remoteServer.pairingUrl.value?.let { PairingQrFactory.qrCode(it) })
        view.toggleRemote.setOnClickListener {
            runCatching {
                if (service.remoteServer.pairingUrl.value == null) service.remoteServer.startRemote()
                else service.remoteServer.stopRemote()
            }.onFailure { Toast.makeText(this, it.message ?: "Could not change remote state", Toast.LENGTH_LONG).show() }
        }
        val dialog = fullScreenDialog()
        dialog.setContentView(view.root)
        dialog.setOnDismissListener {
            pairingBinding = null
            pairingDialog = null
        }
        pairingDialog = dialog
        dialog.show()
    }

    private fun fullScreenDialog(): Dialog = Dialog(this).apply {
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        window?.setBackgroundDrawable(ColorDrawable(ContextCompat.getColor(this@MainActivity, R.color.surface)))
        window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
    }

    private fun confirmStop() {
        MaterialAlertDialogBuilder(this)
            .setTitle("Stop navigation?")
            .setMessage("This clears the current route and voice guidance.")
            .setNegativeButton("Keep route", null)
            .setPositiveButton("Stop navigation") { _, _ -> navigationService?.controller?.stopNavigation() }
            .show()
    }

    private fun startAndBindNavigationService() {
        if (bound) return
        val intent = Intent(this, NavigationService::class.java)
        ContextCompat.startForegroundService(this, intent)
        bound = bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
    }

    private fun requestLocationPermissions() {
        val permissions = buildList {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
        }
        permissionLauncher.launch(permissions.toTypedArray())
    }

    private fun hasLocationPermission(): Boolean = ContextCompat.checkSelfPermission(
        this,
        Manifest.permission.ACCESS_FINE_LOCATION,
    ) == PackageManager.PERMISSION_GRANTED

    private fun sendCamera(command: CameraCommand) {
        navigationService?.controller?.sendCameraCommand(command)
    }

    private fun setControlsEnabled(enabled: Boolean) {
        listOf(
            binding.searchButton, binding.zoomInButton,
            binding.zoomOutButton, binding.recenterButton, binding.overviewButton, binding.muteButton,
            binding.stopButton,
        ).forEach { it.isEnabled = enabled }
        binding.statusIndicator.isEnabled = enabled
        binding.statusIndicator.alpha = if (enabled) 1f else 0.65f
        binding.startButton.isEnabled = enabled && latestState.phase == RidePhase.ROUTE_PREVIEW
        binding.stopButton.isEnabled = enabled && latestState.phase != RidePhase.IDLE
    }

    override fun onStart() {
        super.onStart()
        activityStarted = true
        mapCoordinator?.onStart()
    }

    override fun onStop() {
        mapCoordinator?.onStop()
        activityStarted = false
        super.onStop()
    }

    override fun onLowMemory() {
        super.onLowMemory()
        mapCoordinator?.onLowMemory()
    }

    override fun onDestroy() {
        searchDialog?.dismiss()
        offlineDialog?.dismiss()
        pairingDialog?.dismiss()
        stateJob?.cancel()
        offlineJob?.cancel()
        remoteJob?.cancel()
        mapCoordinator?.onDestroy()
        if (bound) {
            unbindService(serviceConnection)
            bound = false
        }
        super.onDestroy()
    }

    private fun formatDistance(meters: Double?): String {
        if (meters == null) return "Distance unavailable"
        if (meters < 1000) return "${meters.roundToInt()} m"
        return String.format(Locale.getDefault(), if (meters < 10_000) "%.1f km" else "%.0f km", meters / 1000)
    }

    private fun formatDuration(seconds: Double?): String {
        if (seconds == null) return "Time unavailable"
        val minutes = (seconds / 60).roundToInt()
        return if (minutes < 60) "$minutes min" else "${minutes / 60} hr ${minutes % 60} min"
    }

    private companion object {
        const val MOVING_SPEED_LIMIT = 2.8
    }
}
