package com.pyanrubbel.smarthub

import android.Manifest
import android.app.Activity
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.app.PendingIntent
import android.content.pm.PackageManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.Build
import android.os.BatteryManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.location.LocationManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.pyanrubbel.smarthub.ui.theme.SmartHubTheme
import com.pyanrubbel.smarthub.ui.theme.SmartHubSuccess
import com.pyanrubbel.smarthub.ui.theme.SmartHubSuccessContainer
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class DiscoveredSmartHub(
    val name: String,
    val device: BluetoothDevice
)

private data class DiscoveredWifiNetwork(
    val ssid: String,
    val secured: Boolean
)

private fun Context.findActivity(): Activity? {
    var currentContext: Context = this
    while (currentContext is ContextWrapper) {
        if (currentContext is Activity) return currentContext
        currentContext = currentContext.baseContext
    }
    return currentContext as? Activity
}

private enum class HubSection(val label: String, val icon: SmartHubIcon) {
    STATUS("Home", SmartHubIcon.Home),
    NAVIGATION("Navigation", SmartHubIcon.Navigation),
    MEDIA("Spotify", SmartHubIcon.Music)
}

private enum class ConnectionPanel {
    BLUETOOTH,
    WIFI
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SmartHubTheme {
                SmartHubHub(modifier = Modifier.fillMaxSize())
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SmartHubHub(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val sections = HubSection.values()
    var selectedSectionIndex by rememberSaveable { mutableIntStateOf(0) }
    var showDiagnostics by rememberSaveable { mutableStateOf(false) }
    var showConnectionSetup by rememberSaveable { mutableStateOf(false) }
    var connectionPanel by rememberSaveable { mutableStateOf(ConnectionPanel.BLUETOOTH) }
    var autoScanBle by remember { mutableStateOf(false) }
    var autoScanWifi by remember { mutableStateOf(false) }
    var overflowMenuExpanded by remember { mutableStateOf(false) }
    val locationState by PhoneLocationTracker.state.collectAsState()
    val bleState by SmartHubBleClient.state.collectAsState()
    val scope = rememberCoroutineScope()
    var isDashboardRefreshing by remember { mutableStateOf(false) }
    var dashboardWeatherLocation by remember { mutableStateOf<PhoneLocationFix?>(null) }
    var dashboardRefreshError by remember { mutableStateOf("") }

    LaunchedEffect(bleState.isConnected) {
        if (bleState.isConnected) {
            PhoneLocationTracker.syncLatestToEsp32()
        }
    }

    fun startDashboardRefresh() {
        if (isDashboardRefreshing) return
        isDashboardRefreshing = true
        dashboardRefreshError = ""
        scope.launch {
            try {
                dashboardWeatherLocation = PhoneLocationTracker.refresh(context)
            } catch (error: IOException) {
                dashboardRefreshError = error.message ?: "Could not update location"
                isDashboardRefreshing = false
            } catch (_: SecurityException) {
                dashboardRefreshError = "Location permission is required"
                isDashboardRefreshing = false
            }
        }
    }

    val dashboardLocationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        ) {
            startDashboardRefresh()
        } else {
            dashboardRefreshError = "Location permission is required to refresh"
        }
    }

    fun refreshDashboard() {
        if (isDashboardRefreshing || locationState.isRefreshing) return
        val hasLocationPermission =
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED
        if (hasLocationPermission) {
            startDashboardRefresh()
        } else {
            dashboardLocationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                    Manifest.permission.ACCESS_FINE_LOCATION
                )
            )
        }
    }

    LaunchedEffect(context) {
        SmartHubBleClient.restoreRememberedBleDevice(context)
        try {
            SmartHubBleClient.restoreLocalWifiSession(context)
        } catch (error: IOException) {
            SmartHubDiagnostics.record("Wi-Fi", "Could not restore saved local session")
        }
        try {
            PhoneLocationTracker.restore(context)
        } catch (error: IOException) {
            SmartHubDiagnostics.record("Lokasi", "Could not restore saved location")
        }
    }

    DisposableEffect(context) {
        val owner = context.findActivity() as? LifecycleOwner
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    RelayClient.start(context)
                    val hasFineLocation = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.ACCESS_FINE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED
                    val hasCoarseLocation = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED
                    if (hasFineLocation || hasCoarseLocation) {
                        PhoneLocationTracker.startForegroundUpdates(context)
                    }
                }

                Lifecycle.Event.ON_RESUME -> {
                    SmartHubBleClient.restoreRememberedBleDevice(context)
                }

                Lifecycle.Event.ON_STOP -> {
                    RelayClient.stop()
                    PhoneLocationTracker.stopForegroundUpdates()
                }
                else -> Unit
            }
        }
        owner?.lifecycle?.addObserver(observer)
        onDispose {
            owner?.lifecycle?.removeObserver(observer)
            PhoneLocationTracker.stopForegroundUpdates()
            RelayClient.stop()
        }
    }

    DisposableEffect(Unit) {
        onDispose { SmartHubBleClient.release() }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                    actionIconContentColor = MaterialTheme.colorScheme.onBackground
                ),
                title = {
                    if (showDiagnostics) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "TOOLS",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Text("Diagnostics", style = MaterialTheme.typography.titleLarge)
                        }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SmartHubLogo(Modifier.size(34.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(
                                    "SMARTHUB",
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1
                                )
                                Text(
                                    sections[selectedSectionIndex].label.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                },
                actions = {
                    if (showDiagnostics) {
                        TextButton(onClick = { showDiagnostics = false }) {
                            Text("Done")
                        }
                    } else {
                        PhoneStatusIndicators(modifier = Modifier.padding(end = 2.dp))
                        IconButton(
                            onClick = { overflowMenuExpanded = true },
                            modifier = Modifier.semantics {
                                contentDescription = "More options"
                            }
                        ) {
                            Text("⋮", style = MaterialTheme.typography.headlineSmall)
                        }
                        DropdownMenu(
                            expanded = overflowMenuExpanded,
                            onDismissRequest = { overflowMenuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Refresh weather & location") },
                                onClick = {
                                    overflowMenuExpanded = false
                                    refreshDashboard()
                                },
                                enabled = !isDashboardRefreshing && !locationState.isRefreshing
                            )
                            DropdownMenuItem(
                                text = { Text("Diagnostics & tools") },
                                onClick = {
                                    overflowMenuExpanded = false
                                    showDiagnostics = true
                                }
                            )
                        }
                    }
                }
            )
        },
        bottomBar = {
            if (!showDiagnostics) {
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp
                    ) {
                        sections.forEachIndexed { index, section ->
                            val selected = selectedSectionIndex == index
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectedSectionIndex = index },
                                modifier = Modifier.testTag(
                                    "tab-${section.name.lowercase(Locale.ROOT)}"
                                ),
                                icon = {
                                    SmartHubGlyph(
                                        icon = section.icon,
                                        tint = if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(24.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        section.label.uppercase(),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (selected) {
                                                FontWeight.Black
                                            } else {
                                                FontWeight.Medium
                                            }
                                        ),
                                        maxLines = 1
                                    )
                                },
                                colors = androidx.compose.material3.NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = Color.Transparent,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            HubPageLayer(
                visible = !showDiagnostics && selectedSectionIndex == 0,
                isRefreshing = isDashboardRefreshing || locationState.isRefreshing,
                onRefresh = ::refreshDashboard
            ) {
                StatusScreen(
                    isVisible = !showDiagnostics && selectedSectionIndex == 0,
                    refreshError = dashboardRefreshError,
                    refreshLocation = dashboardWeatherLocation,
                    isExternalRefreshPending = isDashboardRefreshing,
                    onWeatherRefreshComplete = {
                        dashboardWeatherLocation = null
                        isDashboardRefreshing = false
                    },
                    onBleClick = {
                        connectionPanel = ConnectionPanel.BLUETOOTH
                        autoScanBle = true
                        autoScanWifi = false
                        showConnectionSetup = true
                    },
                    onWifiClick = {
                        connectionPanel = ConnectionPanel.WIFI
                        autoScanWifi = true
                        autoScanBle = false
                        showConnectionSetup = true
                    }
                )
            }
            HubPageLayer(visible = !showDiagnostics && selectedSectionIndex == 1) {
                NavigationScreen(
                    isVisible = !showDiagnostics && selectedSectionIndex == 1,
                    onCurrentLocation = { location ->
                        dashboardRefreshError = ""
                        dashboardWeatherLocation = location
                    }
                )
            }
            HubPageLayer(visible = !showDiagnostics && selectedSectionIndex == 2) {
                MediaScreen()
            }
            HubPageLayer(visible = showDiagnostics) {
                DiagnosticsScreen()
            }
        }

        if (showConnectionSetup && !showDiagnostics) {
            AlertDialog(
                onDismissRequest = { showConnectionSetup = false },
                title = {
                    Text(
                        if (connectionPanel == ConnectionPanel.BLUETOOTH) {
                            "Bluetooth"
                        } else {
                            "Wi-Fi"
                        }
                    )
                },
                text = {
                    Column(
                        modifier = Modifier
                            .heightIn(max = 560.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        when (connectionPanel) {
                            ConnectionPanel.BLUETOOTH -> BleDiscoveryCard(
                                autoScan = autoScanBle,
                                onAutoScanHandled = { autoScanBle = false }
                            )
                            ConnectionPanel.WIFI -> LocalWifiCard(
                                autoScan = autoScanWifi,
                                onAutoScanHandled = { autoScanWifi = false }
                            )
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showConnectionSetup = false }) {
                        Text("Done")
                    }
                }
            )
        }
    }

}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HubPageLayer(
    visible: Boolean,
    isRefreshing: Boolean = false,
    onRefresh: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val focusManager = LocalFocusManager.current
    LaunchedEffect(visible) {
        if (!visible) focusManager.clearFocus(force = true)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .focusProperties { canFocus = visible }
            .graphicsLayer { alpha = if (visible) 1f else 0f }
            .zIndex(if (visible) 1f else 0f)
            .then(if (visible) Modifier else Modifier.clearAndSetSemantics {})
    ) {
        val pageContent: @Composable () -> Unit = {
            Column(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 24.dp)
                    .align(Alignment.Center),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                content()
            }
        }
        if (onRefresh != null) {
            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize()
            ) {
                pageContent()
            }
        } else {
            pageContent()
        }
    }
}

@Composable
private fun StatusScreen(
    isVisible: Boolean,
    refreshError: String,
    refreshLocation: PhoneLocationFix?,
    isExternalRefreshPending: Boolean,
    onWeatherRefreshComplete: () -> Unit,
    onBleClick: () -> Unit,
    onWifiClick: () -> Unit
) {
    HubPageHeader(
        eyebrow = "Device status",
        title = "Your SmartHub",
        supportingText = "Phone, device, and local weather."
    )
    UnifiedStatusCard(
        isVisible = isVisible,
        refreshError = refreshError,
        refreshLocation = refreshLocation,
        isExternalRefreshPending = isExternalRefreshPending,
        onWeatherRefreshComplete = onWeatherRefreshComplete,
        onBleClick = onBleClick,
        onWifiClick = onWifiClick
    )
    HubCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        borderColor = MaterialTheme.colorScheme.outlineVariant
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                "UNAVAILABLE",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.tertiary
            )
            Text(
                "Vehicle Control",
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                "Controls remain disabled until the vehicle hardware and protocol are finalized.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                "Key, alarm, engine start, and immobilizer controls are disabled.",
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
private fun UnifiedStatusCard(
    isVisible: Boolean,
    refreshError: String,
    refreshLocation: PhoneLocationFix?,
    isExternalRefreshPending: Boolean,
    onWeatherRefreshComplete: () -> Unit,
    onBleClick: () -> Unit,
    onWifiClick: () -> Unit
) {
    val context = LocalContext.current
    val bleState by SmartHubBleClient.state.collectAsState()
    val relayState by RelayClient.state.collectAsState()
    var savedWifiName by remember { mutableStateOf("") }
    var wifiNow by remember { mutableStateOf(SystemClock.elapsedRealtime()) }
    var sensorNowMillis by remember { mutableStateOf(System.currentTimeMillis()) }

    LaunchedEffect(bleState.localWifiCheckAt, bleState.wifiReportAt) {
        wifiNow = SystemClock.elapsedRealtime()
        while (bleState.localWifiCheckAt != null || bleState.wifiReportAt != null) {
            delay(1_000)
            wifiNow = SystemClock.elapsedRealtime()
        }
    }

    LaunchedEffect(
        isVisible,
        bleState.latestParkingSensorObservation?.receivedAtMillis
    ) {
        if (!isVisible || bleState.latestParkingSensorObservation == null) {
            return@LaunchedEffect
        }
        while (true) {
            delay(60_000)
            sensorNowMillis = System.currentTimeMillis()
        }
    }

    LaunchedEffect(context, bleState.wifiStatus) {
        try {
            savedWifiName = withContext(Dispatchers.IO) {
                SecureAppStore(context).loadWifiCredentials()?.ssid.orEmpty()
            }
        } catch (_: IOException) {
            savedWifiName = ""
            SmartHubDiagnostics.record("Wi-Fi", "Could not read the saved network name")
        }
    }

    val wifiSummary = bleState.localWifiSummary(wifiNow, savedWifiName.isNotBlank())
    val wifiDisplayName = savedWifiName.ifBlank {
        if (wifiSummary.connected || bleState.wifiSessionReady) "ESP32 Wi-Fi" else "Choose Wi-Fi"
    }

    HubCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "CONNECTIONS",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Text(
                        if (bleState.isConnected) "SmartHub connected" else "Connect your ESP32",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (bleState.isConnected) {
                            SmartHubSuccess
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                }
                SmartHubGlyph(
                    icon = SmartHubIcon.Bluetooth,
                    tint = if (bleState.isConnected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(28.dp)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ConnectionSummary(
                    icon = SmartHubIcon.Bluetooth,
                    name = bleState.deviceName.ifBlank {
                        if (bleState.isConnected) "SmartHub ESP32" else "Connect ESP32"
                    },
                    status = when {
                        bleState.isConnected && bleState.autoReconnectSaveFailed ->
                            "Connected · reconnect not saved"
                        bleState.isConnected -> "Connected"
                        else -> bleState.status
                    },
                    connected = bleState.isConnected,
                    onClick = onBleClick,
                    modifier = Modifier.weight(1f)
                )
                ConnectionSummary(
                    icon = SmartHubIcon.Wifi,
                    name = wifiDisplayName,
                    status = wifiSummary.status,
                    connected = wifiSummary.connected,
                    onClick = onWifiClick,
                    modifier = Modifier.weight(1f)
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            ParkingSensorStatusBlock(
                bleConnected = bleState.isConnected,
                observation = bleState.latestParkingSensorObservation,
                nowMillis = sensorNowMillis
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            if (relayState.status != "Not configured") {
                Text(
                    if (relayState.connected) {
                        if (relayState.deviceOnline) {
                            "Cloud: relay reports ESP32 connected"
                        } else {
                            "Cloud: relay reports ESP32 disconnected"
                        }
                    } else relayState.status,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                relayState.lastPhoneLocation?.let { fix ->
                    Text(
                        "Last phone location received by ESP32: %.5f, %.5f (%s · measured %s)".format(
                            Locale.US, fix.latitude, fix.longitude,
                            fix.source,
                            SimpleDateFormat("dd MMM yyyy HH:mm", Locale.getDefault()).format(Date(fix.timestampMillis))
                        ),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            WeatherCard(
                showCard = false,
                compactSummary = true,
                refreshLocation = refreshLocation,
                isExternalRefreshPending = isExternalRefreshPending,
                onRefreshComplete = onWeatherRefreshComplete
            )
            if (refreshError.isNotBlank()) {
                Text(
                    refreshError,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@Composable
internal fun ParkingSensorStatusBlock(
    bleConnected: Boolean,
    observation: ParkingSensorObservation?,
    nowMillis: Long
) {
    val presentation = parkingSensorPresentation(bleConnected, observation, nowMillis)
    val statusColor = when {
        !bleConnected || observation == null -> MaterialTheme.colorScheme.onSurface
        observation.event is ParkingSensorEvent.VibrationSuspected ->
            MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.onSurface
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            "PARKING SENSORS",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.secondary
        )
        Text(
            presentation.title,
            style = MaterialTheme.typography.bodyLarge,
            color = statusColor
        )
        Text(
            presentation.detail,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ConnectionSummary(
    icon: SmartHubIcon,
    name: String,
    status: String,
    connected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    HubCard(
        onClick = onClick,
        modifier = modifier,
        containerColor = if (connected) SmartHubSuccessContainer
        else MaterialTheme.colorScheme.surfaceVariant,
        borderColor = if (connected) SmartHubSuccess
        else MaterialTheme.colorScheme.outline
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SmartHubGlyph(
                icon = icon,
                tint = if (connected) SmartHubSuccess
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    name,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    status,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (connected) SmartHubSuccess
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun NavigationScreen(
    isVisible: Boolean,
    onCurrentLocation: (PhoneLocationFix) -> Unit
) {
    HubPageHeader(
        eyebrow = "Route planning",
        title = "Navigation",
        supportingText = "Prepare a route snapshot for the ESP32."
    )
    NavigationWeatherCard()
    NavigationCards(
        isVisible = isVisible,
        onCurrentLocation = onCurrentLocation
    )
}

@Composable
private fun NavigationWeatherCard() {
    val weatherState by WeatherPresentationStore.state.collectAsState()
    var currentTimeMillis by remember { mutableStateOf(System.currentTimeMillis()) }

    LaunchedEffect(weatherState.updatedAtMillis) {
        if (weatherState.updatedAtMillis == null) return@LaunchedEffect
        while (true) {
            currentTimeMillis = System.currentTimeMillis()
            delay(60_000)
        }
    }

    HubCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        borderColor = MaterialTheme.colorScheme.outlineVariant
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SmartHubGlyph(
                icon = SmartHubIcon.Weather,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(28.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    "CURRENT WEATHER",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                val weather = weatherState.weather
                if (weather != null) {
                    Text(
                        "${weather.condition} · " +
                            "${"%.1f".format(Locale.getDefault(), weather.temperatureCelsius)} °C",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        "Rain chance ${weather.rainProbabilityPercent}%",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        weatherState.updatedAtMillis?.let {
                            "Open-Meteo · Updated ${formatRelativeLocationAge(it, currentTimeMillis)}"
                        } ?: "Open-Meteo · Update time unavailable",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (weatherState.status.isNotBlank() &&
                        weatherState.status != "Weather updated"
                    ) {
                        Text(
                            weatherState.status,
                            style = MaterialTheme.typography.bodySmall,
                            color = when {
                                weatherState.status.startsWith("Could not") ->
                                    MaterialTheme.colorScheme.error
                                weatherState.status.contains("too old", ignoreCase = true) ->
                                    MaterialTheme.colorScheme.tertiary
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                } else {
                    Text(
                        if (weatherState.status == "Weather not loaded") {
                            "Weather appears when phone location is available."
                        } else {
                            weatherState.status.ifBlank {
                                "Weather appears when phone location is available."
                            }
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = when {
                            weatherState.status.startsWith("Could not") ->
                                MaterialTheme.colorScheme.error
                            weatherState.status.contains("Updating", ignoreCase = true) ->
                                MaterialTheme.colorScheme.secondary
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun MediaScreen() {
    var showOtherNotifications by rememberSaveable { mutableStateOf(false) }
    HubPageHeader(
        eyebrow = "Media",
        title = "Spotify",
        supportingText = "Track details and controls available from your phone.",
        titleModifier = Modifier.testTag("spotify-screen-title")
    )
    SpotifyControlsCard()
    TextButton(onClick = { showOtherNotifications = !showOtherNotifications }) {
        Text(if (showOtherNotifications) "Hide other notifications" else "More notifications")
    }
    if (showOtherNotifications) {
        NotificationPreviewCard()
    }
}

@Composable
private fun DiagnosticsScreen() {
    HubPageHeader(
        eyebrow = "Tools",
        title = "Diagnostics",
        supportingText = "Connection details and local test actions."
    )
    DiagnosticsCard()
    val bleState by SmartHubBleClient.state.collectAsState()
    HubCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("BLE test", style = MaterialTheme.typography.titleMedium)
            Text("Sample messages test the communication link.")
            Button(
                onClick = { SmartHubBleClient.sendDemoMessages() },
                enabled = bleState.isConnected,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Send 3 sample messages")
            }
        }
    }
}

@Composable
private fun DiagnosticsCard() {
    val bleState by SmartHubBleClient.state.collectAsState()
    val events by SmartHubDiagnostics.events.collectAsState()
    val timeFormatter = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    HubCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                "CONNECTION",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary
            )
            DiagnosticsValue("Bluetooth", bleState.status)
            DiagnosticsValue("ESP32", bleState.espStatus)
            DiagnosticsValue(
                "MTU",
                if (bleState.isConnected) bleState.negotiatedMtu.toString() else "Not ready"
            )
            DiagnosticsValue("Transfer / ACK", bleState.transferStatus)

            val latestRoute = latestRouteDiagnostic(events)
            val latestWeather = events.lastOrNull { it.category == "Cuaca" }
            HorizontalDivider(
                modifier = Modifier.padding(vertical = 6.dp),
                color = MaterialTheme.colorScheme.outlineVariant
            )
            Text(
                "LATEST CHECKS",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary
            )
            DiagnosticsValue(
                "Route / location",
                latestRoute?.let {
                    "${diagnosticCategoryLabel(it.category)}: ${it.message}"
                } ?: "Not tested"
            )
            DiagnosticsValue("Weather", latestWeather?.message ?: "Not tested")

            if (events.isNotEmpty()) {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 6.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                Text(
                    "RECENT ACTIVITY",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                events.asReversed().take(6).forEach { event ->
                    val time = remember(event.timestampMillis) {
                        timeFormatter.format(Date(event.timestampMillis))
                    }
                    Text(
                        "$time · ${diagnosticCategoryLabel(event.category)}: ${event.message}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = { SmartHubDiagnostics.clear() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Clear diagnostics history")
                }
            } else {
                Text(
                    "No local tests recorded yet. Run a BLE or Wi-Fi test to add an entry.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                "History is stored temporarily in app memory. Addresses, coordinates, " +
                    "notification contents, and payloads are not logged.",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

@Composable
private fun DiagnosticsValue(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

private fun diagnosticCategoryLabel(category: String): String = when (category) {
    "BLE" -> "Bluetooth"
    "Cuaca" -> "Weather"
    "Lokasi" -> "Location"
    "Maps" -> "Google Maps"
    "OSM" -> "OpenStreetMap"
    "Wi-Fi" -> "Wi-Fi"
    else -> category
}

@Composable
private fun NotificationPreviewCard() {
    val context = LocalContext.current
    var hasAccess by remember {
        mutableStateOf(
            NotificationManagerCompat.getEnabledListenerPackages(context)
                .contains(context.packageName)
        )
    }
    val latestNotification by NotificationPreviewStore.latest.collectAsState()
    val bleState by SmartHubBleClient.state.collectAsState()
    val settingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        hasAccess = NotificationManagerCompat.getEnabledListenerPackages(context)
            .contains(context.packageName)
    }

    HubCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Notifications", style = MaterialTheme.typography.titleMedium)
            Text(
                if (hasAccess) "Notification access: enabled"
                else "Notification access: not granted"
            )
            Text(
                "This Android permission is broad; SmartHub only processes WhatsApp, Spotify, and call notifications."
            )
            Button(
                onClick = {
                    settingsLauncher.launch(
                        Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                    )
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (hasAccess) "Manage notification access" else "Open permission settings")
            }

            if (latestNotification == null) {
                Text("No WhatsApp or Spotify notifications received yet.")
            } else {
                Text(
                    "${latestNotification!!.source}: ${latestNotification!!.title}",
                    style = MaterialTheme.typography.titleSmall
                )
                if (latestNotification!!.body.isNotBlank()) {
                    Text(latestNotification!!.body)
                }
                if (latestNotification!!.source.startsWith("Panggilan")) {
                    Text("Answer or decline on your phone or headset; SmartHub only displays calls.")
                }
                Button(
                    onClick = {
                        SmartHubBleClient.sendNotification(
                            source = latestNotification!!.source,
                            title = latestNotification!!.title,
                            body = latestNotification!!.body
                        )
                    },
                    enabled = bleState.isConnected,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Send summary to ESP32")
                }
            }
        }
    }
}

@Composable
private fun SpotifyControlsCard() {
    val spotify by NotificationPreviewStore.latestSpotify.collectAsState()
    val bleState by SmartHubBleClient.state.collectAsState()
    var actionStatus by remember { mutableStateOf("") }
    val currentTrack = spotify

    HubCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(220.dp)
                    .align(Alignment.CenterHorizontally)
                    .clip(RoundedCornerShape(24.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                val artwork = currentTrack?.albumArt?.asImageBitmap()
                if (artwork != null) {
                    Image(
                        bitmap = artwork,
                        contentDescription = "Album artwork",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    SmartHubGlyph(
                        icon = SmartHubIcon.Music,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(56.dp)
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    if (currentTrack == null) "SPOTIFY" else "NOW PLAYING",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                Text(
                    currentTrack?.title ?: "Nothing playing",
                    style = MaterialTheme.typography.headlineMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    currentTrack?.body?.takeIf { it.isNotBlank() }
                        ?: "Start playback in Spotify to show album art and track details.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (currentTrack != null) {
                if (currentTrack.mediaActions.isEmpty()) {
                    Text("Spotify has not provided playback actions.")
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        currentTrack.mediaActions.forEach { mediaAction ->
                            OutlinedButton(
                                onClick = {
                                    actionStatus = try {
                                        mediaAction.pendingIntent.send()
                                        "${mediaAction.label} command sent"
                                    } catch (_: PendingIntent.CanceledException) {
                                        "Spotify control is no longer available"
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    mediaAction.label,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                Button(
                    onClick = {
                        SmartHubBleClient.sendMedia(currentTrack.title, currentTrack.body)
                    },
                    enabled = bleState.isConnected,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Send track to ESP32")
                }
                if (actionStatus.isNotBlank()) Text(actionStatus)
            }
        }
    }
}

@Composable
private fun LocalWifiCard(
    autoScan: Boolean = false,
    onAutoScanHandled: () -> Unit = {}
) {
    val context = LocalContext.current
    val bleState by SmartHubBleClient.state.collectAsState()
    val wifiManager = remember(context) { context.getSystemService(WifiManager::class.java) }
    val locationManager = remember(context) { context.getSystemService(LocationManager::class.java) }
    var ssid by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var apiStatus by remember { mutableStateOf("Not requested") }
    var scanStatus by remember { mutableStateOf("No scan started") }
    var isCheckingApi by remember { mutableStateOf(false) }
    var isScanningWifi by remember { mutableStateOf(false) }
    var credentialsSaved by remember { mutableStateOf(false) }
    var moreExpanded by rememberSaveable { mutableStateOf(false) }
    var relayUrl by remember { mutableStateOf("") }
    var relayToken by remember { mutableStateOf("") }
    var relaySettingsStatus by remember { mutableStateOf("") }
    val relayState by RelayClient.state.collectAsState()
    val discoveredNetworks = remember { mutableStateListOf<DiscoveredWifiNetwork>() }
    val scope = rememberCoroutineScope()

    val wifiScanReceiver = remember(wifiManager) {
        object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action != WifiManager.SCAN_RESULTS_AVAILABLE_ACTION) return
                isScanningWifi = false
                val updated = intent.getBooleanExtra(WifiManager.EXTRA_RESULTS_UPDATED, false)
                if (!updated) {
                    discoveredNetworks.clear()
                    scanStatus = "Scan failed or was limited by Android. Try again later."
                    return
                }

                try {
                    val networks = wifiManager.scanResults
                        .asSequence()
                        .filter { it.SSID.isNotBlank() && it.SSID != "<unknown ssid>" }
                        .distinctBy { it.SSID }
                        .map { result ->
                            val capabilities = result.capabilities.orEmpty()
                            DiscoveredWifiNetwork(
                                ssid = result.SSID,
                                secured = capabilities.contains("WPA", ignoreCase = true) ||
                                    capabilities.contains("RSN", ignoreCase = true)
                            )
                        }
                        .toList()
                    discoveredNetworks.clear()
                    discoveredNetworks.addAll(networks)
                    scanStatus = if (networks.isEmpty()) {
                        "No named networks found"
                    } else {
                        "${networks.size} networks found"
                    }
                } catch (_: SecurityException) {
                    discoveredNetworks.clear()
                    scanStatus = "Location and nearby Wi-Fi permissions are required"
                }
            }
        }
    }

    DisposableEffect(context, wifiScanReceiver) {
        ContextCompat.registerReceiver(
            context,
            wifiScanReceiver,
            IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        onDispose { context.unregisterReceiver(wifiScanReceiver) }
    }

    LaunchedEffect(context) {
        try {
            val credentials = withContext(Dispatchers.IO) {
                SecureAppStore(context).loadWifiCredentials()
            }
            if (credentials != null) {
                ssid = credentials.ssid
                password = credentials.password
                credentialsSaved = true
            }
        } catch (error: IOException) {
            apiStatus = "Could not read saved Wi-Fi credentials"
        }
        try {
            relayUrl = withContext(Dispatchers.IO) {
                SecureAppStore(context).loadRelayCredentials()?.url.orEmpty()
            }
        } catch (error: IOException) {
            relaySettingsStatus = "Could not read saved cloud settings"
        }
    }

    fun fetchReadOnlyStatus() {
        val session = SmartHubBleClient.currentLocalWifiSession()
        if (session == null) {
            apiStatus = "Secure BLE pairing has not provided a TLS session"
            return
        }
        isCheckingApi = true
        apiStatus = "Reading status from the local network..."
        scope.launch {
            var statusRead = false
            try {
                val status = withContext(Dispatchers.IO) {
                    fetchLocalWifiStatus(session)
                }
                statusRead = true
                SmartHubBleClient.recordLocalWifiCheck(session, reachable = true)
                val latest = PhoneLocationTracker.state.value.latest
                if (latest != null &&
                    isFreshPhoneLocation(latest.timestampMillis, System.currentTimeMillis())
                ) {
                    withContext(Dispatchers.IO) {
                        postLocalPhoneLocation(session, latest)
                    }
                    apiStatus = "$status · phone location sent to ESP32"
                } else if (latest == null) {
                    apiStatus = status
                } else {
                    apiStatus = "$status · phone location is too old or invalid to sync"
                }
            } catch (error: IOException) {
                if (!statusRead) {
                    SmartHubBleClient.recordLocalWifiCheck(session, reachable = false)
                }
                apiStatus = if (isLocalWifiPinMismatch(error)) {
                    "ESP32 identity could not be verified. Reconnect using secure BLE to refresh it; investigate if unexpected."
                } else if (statusRead) {
                    "Status read, but phone location sync failed: ${error.message ?: "connection failed"}"
                } else {
                    "Could not read local network status: ${error.message ?: "connection failed"}"
                }
            } catch (_: SecurityException) {
                apiStatus = "Local network permission is unavailable"
            } finally {
                session.clear()
                isCheckingApi = false
            }
        }
    }

    val localNetworkPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            fetchReadOnlyStatus()
        } else {
            apiStatus = "Local network permission was denied"
        }
    }

    fun startWifiScan() {
        if (!wifiManager.isWifiEnabled) {
            scanStatus = "Turn on phone Wi-Fi to search for networks"
            isScanningWifi = false
            return
        }
        if (!locationManager.isLocationEnabled) {
            scanStatus = "Turn on Location services to scan for Wi-Fi"
            isScanningWifi = false
            return
        }

        discoveredNetworks.clear()
        scanStatus = "Searching for nearby networks..."
        isScanningWifi = true
        val started = try {
            wifiManager.startScan()
        } catch (_: SecurityException) {
            scanStatus = "Wi-Fi or location permission has not been granted"
            isScanningWifi = false
            false
        }
        if (!started) {
            scanStatus = "Android rejected or limited the scan. Try again later."
            isScanningWifi = false
        }
    }

    val wifiScanPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results.values.all { it }) {
            startWifiScan()
        } else {
            scanStatus = "Location and nearby Wi-Fi permissions are required to scan"
            isScanningWifi = false
        }
    }

    fun requestWifiScan() {
        val permissions = buildList {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.NEARBY_WIFI_DEVICES)
            }
        }
        val missing = permissions.filter { permission ->
            ContextCompat.checkSelfPermission(context, permission) !=
                PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) {
            startWifiScan()
        } else {
            wifiScanPermissionLauncher.launch(missing.toTypedArray())
        }
    }

    LaunchedEffect(autoScan) {
        if (autoScan) {
            requestWifiScan()
            onAutoScanHandled()
        }
    }

    HubCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Connect ESP32 to Wi-Fi", style = MaterialTheme.typography.titleMedium)
            Text("ESP32: ${bleState.wifiStatus}")
            if (bleState.wifiSessionReady) {
                Button(
                    onClick = {
                        if (hasLocalNetworkPermission(context)) {
                            fetchReadOnlyStatus()
                        } else {
                            localNetworkPermissionLauncher.launch(
                                Manifest.permission.ACCESS_LOCAL_NETWORK
                            )
                        }
                    },
                    enabled = !isCheckingApi,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (isCheckingApi) "Checking..."
                        else "Check ESP32 & sync phone location"
                    )
                }
                Text("API status: $apiStatus", style = MaterialTheme.typography.bodySmall)
            }
            Text(
                "Scanning requires Wi-Fi, Location services, and Android permissions.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (credentialsSaved && ssid.isNotBlank()) {
                Text("Saved networks", style = MaterialTheme.typography.labelLarge)
                HubCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SmartHubGlyph(
                            icon = SmartHubIcon.Wifi,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(ssid, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "Credentials saved on this phone",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            Text("Available networks", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    scanStatus,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall
                )
                TextButton(
                    onClick = { requestWifiScan() },
                    enabled = !isScanningWifi
                ) {
                    Text(if (isScanningWifi) "Searching..." else "Refresh")
                }
            }
            discoveredNetworks.forEach { network ->
                HubCard(
                    onClick = {
                        val isSavedNetwork = credentialsSaved && network.ssid == ssid
                        ssid = network.ssid
                        if (!isSavedNetwork) password = ""
                    },
                    enabled = network.secured,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SmartHubGlyph(
                            icon = SmartHubIcon.Wifi,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                network.ssid,
                                style = MaterialTheme.typography.bodyLarge
                            )
                            Text(
                                if (network.secured) "Secured network"
                                else "Security type not supported",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            TextButton(onClick = { moreExpanded = !moreExpanded }) {
                Text(if (moreExpanded) "Less" else "More")
            }
            if (moreExpanded) {
                HorizontalDivider()
                Text("Cloud relay", style = MaterialTheme.typography.titleSmall)
                Text(relayState.status, style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = relayUrl,
                    onValueChange = { relayUrl = it },
                    label = { Text("Relay HTTPS URL") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = relayToken,
                    onValueChange = { relayToken = it },
                    label = { Text("App token") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    visualTransformation = PasswordVisualTransformation(),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Button(onClick = {
                    val credentials = RelayCredentials(relayUrl.trim(), relayToken)
                    if (!validRelayCredentials(credentials)) {
                        relaySettingsStatus = "Enter an HTTPS origin and a 32-128 character URL-safe token."
                    } else {
                        scope.launch {
                            try {
                                withContext(Dispatchers.IO) { SecureAppStore(context).saveRelayCredentials(credentials) }
                                relayToken = ""
                                relaySettingsStatus = "Cloud settings saved securely on this phone."
                                RelayClient.start(context)
                            } catch (error: IOException) {
                                relaySettingsStatus = "Could not save cloud settings."
                            } catch (error: IllegalStateException) {
                                relaySettingsStatus = "Could not save cloud settings."
                            }
                        }
                    }
                }, modifier = Modifier.fillMaxWidth()) { Text("Save cloud settings") }
                TextButton(onClick = {
                    scope.launch {
                        try {
                            withContext(Dispatchers.IO) { SecureAppStore(context).clearRelayCredentials() }
                            RelayClient.stop()
                            relayUrl = ""
                            relayToken = ""
                            relaySettingsStatus = "Cloud settings removed."
                        } catch (error: IOException) {
                            relaySettingsStatus = "Could not remove cloud settings."
                        } catch (error: IllegalStateException) {
                            relaySettingsStatus = "Could not remove cloud settings."
                        }
                    }
                }) { Text("Remove cloud settings") }
                Text(
                    "Only enter your own relay URL. Phone location stored by ESP32 is not live vehicle GPS. Cloud runs while this app is open.",
                    style = MaterialTheme.typography.bodySmall
                )
                if (relaySettingsStatus.isNotEmpty()) Text(relaySettingsStatus, style = MaterialTheme.typography.bodySmall)
                HorizontalDivider()
                OutlinedTextField(
                    value = ssid,
                    onValueChange = { ssid = it },
                    label = { Text("Network name (SSID)") },
                    singleLine = true,
                    enabled = bleState.isConnected,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Wi-Fi password") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    enabled = bleState.isConnected,
                    visualTransformation = PasswordVisualTransformation(),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        if (buildLocalWifiConfigPayload(ssid, password) == null) {
                            apiStatus = "Invalid Wi-Fi SSID or password"
                        } else {
                            try {
                                SecureAppStore(context).saveWifiCredentials(ssid, password)
                                credentialsSaved = true
                                if (SmartHubBleClient.configureLocalWifi(ssid, password)) {
                                    password = ""
                                    apiStatus = "Credentials saved on phone; sending to ESP32"
                                }
                            } catch (error: IOException) {
                                apiStatus = "Could not securely save Wi-Fi credentials"
                            }
                        }
                    },
                    enabled = bleState.isConnected && ssid.isNotEmpty() && password.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Connect ESP32")
                }
                Text(
                    "Android does not share saved Wi-Fi passwords with apps. Enter credentials here; " +
                        "the phone stores them encrypted and sends them over secure BLE. " +
                        "The ESP32 stores the network for automatic reconnect after reboot.",
                    style = MaterialTheme.typography.bodySmall
                )
                if (credentialsSaved) {
                    Text(
                        "These credentials are saved in encrypted storage on this phone.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

@Composable
private fun PhoneStatusIndicators(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val connectivityManager = remember(context) {
        context.getSystemService(ConnectivityManager::class.java)
    }
    val handler = remember { Handler(Looper.getMainLooper()) }
    val bleState by SmartHubBleClient.state.collectAsState()
    var batteryPercent by remember { mutableIntStateOf(-1) }
    var networkStatus by remember { mutableStateOf("Checking network...") }
    var networkIcon by remember { mutableStateOf(SmartHubIcon.Cellular) }
    var networkLabel by remember { mutableStateOf("Offline") }

    fun readNetworkStatus(): String {
        val activeNetwork = connectivityManager.activeNetwork
            ?: run {
                networkIcon = SmartHubIcon.Cellular
                networkLabel = "Offline"
                return "Offline"
            }
        val capabilities = connectivityManager.getNetworkCapabilities(activeNetwork)
            ?: run {
                networkIcon = SmartHubIcon.Cellular
                networkLabel = "Offline"
                return "Offline"
            }

        val transport = when {
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> {
                networkIcon = SmartHubIcon.Wifi
                networkLabel = "Wi-Fi"
                "Wi-Fi"
            }
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> {
                networkIcon = SmartHubIcon.Cellular
                networkLabel = "Mobile"
                "Mobile data"
            }
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> {
                networkIcon = SmartHubIcon.Wifi
                networkLabel = "Ethernet"
                "Ethernet"
            }
            else -> {
                networkIcon = SmartHubIcon.Cellular
                networkLabel = "Offline"
                "Other network"
            }
        }
        return if (capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) {
            "$transport • Internet available"
        } else {
            "$transport • Internet not verified"
        }
    }

    DisposableEffect(context) {
        val batteryReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action != Intent.ACTION_BATTERY_CHANGED) return
                val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
                if (level >= 0 && scale > 0) {
                    batteryPercent = (level * 100) / scale
                }
            }
        }
        val batteryFilter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        ContextCompat.registerReceiver(
            context,
            batteryReceiver,
            batteryFilter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        val networkCallback = object : ConnectivityManager.NetworkCallback() {
            private fun refreshStatus() {
                handler.post { networkStatus = readNetworkStatus() }
            }

            override fun onAvailable(network: Network) = refreshStatus()
            override fun onLost(network: Network) = refreshStatus()
            override fun onCapabilitiesChanged(
                network: Network,
                networkCapabilities: NetworkCapabilities
            ) = refreshStatus()
        }

        var networkCallbackRegistered = false
        connectivityManager.registerDefaultNetworkCallback(networkCallback)
        networkCallbackRegistered = true
        networkStatus = readNetworkStatus()

        onDispose {
            context.unregisterReceiver(batteryReceiver)
            if (networkCallbackRegistered) {
                connectivityManager.unregisterNetworkCallback(networkCallback)
            }
        }
    }

    LaunchedEffect(batteryPercent, networkStatus, bleState.isConnected) {
        if (bleState.isConnected && batteryPercent >= 0) {
            SmartHubBleClient.sendPhoneStatus(batteryPercent, networkStatus)
        }
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        SmartHubGlyph(
            networkIcon,
            if (networkLabel == "Offline") MaterialTheme.colorScheme.onSurfaceVariant
            else MaterialTheme.colorScheme.secondary,
            modifier = Modifier
                .size(18.dp)
                .semantics { contentDescription = networkStatus }
        )
        SmartHubGlyph(
            SmartHubIcon.Battery,
            MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
            batteryPercent = batteryPercent.takeIf { it >= 0 }
        )
        Text(
            if (batteryPercent >= 0) "$batteryPercent%" else "--%",
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1
        )
    }
}

@Composable
private fun BleDiscoveryCard(
    autoScan: Boolean = false,
    onAutoScanHandled: () -> Unit = {}
) {
    val context = LocalContext.current
    val activity = context.findActivity()
    val bluetoothManager = remember(context) {
        context.getSystemService(BluetoothManager::class.java)
    }
    val handler = remember { Handler(Looper.getMainLooper()) }
    val foundDevices = remember { mutableStateListOf<DiscoveredSmartHub>() }
    val seenBleAddresses = remember { mutableSetOf<String>() }
    val bleState by SmartHubBleClient.state.collectAsState()
    var status by remember { mutableStateOf("Not searching") }
    var isScanning by remember { mutableStateOf(false) }
    var scanResultCount by remember { mutableIntStateOf(0) }

    val scanCallback = remember {
        object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                val scanRecord = result.scanRecord
                val name = scanRecord?.deviceName
                    ?: runCatching { result.device.name }.getOrNull()
                val advertisesSmartHubService = scanRecord?.serviceUuids
                    ?.any { it.uuid == SmartHubBleProtocol.SERVICE_UUID } == true
                val hasSmartHubName = name?.startsWith("SmartHub", ignoreCase = true) == true
                val address = result.device.address

                handler.post {
                    if (seenBleAddresses.add(address)) scanResultCount++
                    if (!hasSmartHubName && !advertisesSmartHubService) return@post

                    if (foundDevices.none { it.device.address == address }) {
                        val displayName = name?.takeIf {
                            it.startsWith("SmartHub", ignoreCase = true)
                        } ?: "SmartHub-${address.takeLast(5)}"
                        foundDevices.add(DiscoveredSmartHub(displayName, result.device))
                    }
                    status = "ESP32 found; not connected"
                }
            }

            override fun onScanFailed(errorCode: Int) {
                handler.post {
                    status = "Scan failed (code $errorCode)"
                    isScanning = false
                }
            }
        }
    }

    fun connectToDevice(device: BluetoothDevice) {
        if (isScanning) {
            try {
                bluetoothManager.adapter?.bluetoothLeScanner?.stopScan(scanCallback)
            } catch (_: SecurityException) {
                status = "Bluetooth permission is unavailable to stop scanning"
            }
            isScanning = false
        }
        status = "Connecting to SmartHub..."
        SmartHubBleClient.connect(context, device)
    }

    fun startScan() {
        val adapter = bluetoothManager.adapter
        if (adapter == null) {
            status = "Bluetooth is unavailable on this phone"
            return
        }
        if (!adapter.isEnabled) {
            status = "Turn on Bluetooth and try again"
            return
        }

        val scanner = adapter.bluetoothLeScanner
        if (scanner == null) {
            status = "Bluetooth scanner is unavailable"
            return
        }

        foundDevices.clear()
        seenBleAddresses.clear()
        scanResultCount = 0
        status = "Searching for SmartHub devices for 10 seconds..."
        isScanning = true
        try {
            val settings = ScanSettings.Builder()
                .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                .build()
            scanner.startScan(null, settings, scanCallback)
        } catch (_: SecurityException) {
            status = "Bluetooth permission has not been granted"
            isScanning = false
        }
    }

    val permissions = arrayOf(
        Manifest.permission.BLUETOOTH_SCAN,
        Manifest.permission.BLUETOOTH_CONNECT
    )
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            SmartHubBleClient.restoreRememberedBleDevice(context)
        }
        if (results.values.all { it }) {
            startScan()
        } else {
            status = "Bluetooth permissions are required to find the ESP32"
        }
    }

    LaunchedEffect(autoScan) {
        if (autoScan) {
            val hasPermissions = permissions.all { permission ->
                ContextCompat.checkSelfPermission(context, permission) ==
                    PackageManager.PERMISSION_GRANTED
            }
            when {
                activity == null -> status = "Cannot request permissions from this screen"
                hasPermissions -> startScan()
                else -> permissionLauncher.launch(permissions)
            }
            onAutoScanHandled()
        }
    }

    LaunchedEffect(isScanning) {
        if (isScanning) {
            delay(10_000)
            try {
                bluetoothManager.adapter?.bluetoothLeScanner?.stopScan(scanCallback)
            } catch (_: SecurityException) {
                status = "Bluetooth permission is unavailable to stop scanning"
            }
            isScanning = false
            if (foundDevices.isEmpty() && status.startsWith("Searching")) {
                status = if (scanResultCount == 0) {
                    "No Bluetooth devices found. Make sure the ESP32 is powered on and Bluetooth is enabled."
                } else {
                    "$scanResultCount Bluetooth devices found, but none matched SmartHub. " +
                        "Make sure SmartHub_TFT_BLE firmware is running."
                }
            }
        }
    }

    DisposableEffect(bluetoothManager, scanCallback) {
        onDispose {
            if (isScanning) {
                try {
                    bluetoothManager.adapter?.bluetoothLeScanner?.stopScan(scanCallback)
                } catch (_: SecurityException) {
                    SmartHubDiagnostics.record(
                        "BLE",
                        "Bluetooth permission was lost while the connection panel was closing"
                    )
                }
            }
        }
    }

    HubCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                when {
                    bleState.isConnected && bleState.autoReconnectSaveFailed ->
                        bleState.status
                    bleState.isConnected -> {
                        "Connected to ${bleState.deviceName.ifBlank { "SmartHub ESP32" }}"
                    }
                    bleState.isConnecting -> bleState.status
                    isScanning -> status
                    status == "Not searching" -> bleState.status
                    else -> status
                }
            )
            Text(
                "Available SmartHub devices",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            foundDevices.forEach { discovered ->
                HubCard(
                    onClick = { connectToDevice(discovered.device) },
                    enabled = !bleState.isConnected && !bleState.isConnecting,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SmartHubGlyph(
                            icon = SmartHubIcon.Bluetooth,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(discovered.name, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                if (bleState.isConnected) "Connected"
                                else if (bleState.isConnecting) "Connecting..."
                                else "Tap to connect",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            if (foundDevices.isEmpty()) {
                Text(
                    if (isScanning) "Searching for nearby ESP32 devices..."
                    else status,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (bleState.isConnected || bleState.isReconnecting) {
                Button(
                    onClick = { SmartHubBleClient.disconnect() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (bleState.isReconnecting) "Cancel reconnect" else "Disconnect ESP32")
                }
            }
            if (!bleState.isConnected && !bleState.isConnecting) {
                TextButton(
                    onClick = {
                        val hasPermissions = permissions.all { permission ->
                            ContextCompat.checkSelfPermission(context, permission) ==
                                PackageManager.PERMISSION_GRANTED
                        }
                        when {
                            activity == null -> status = "Cannot request permissions from this screen"
                            hasPermissions -> startScan()
                            else -> permissionLauncher.launch(permissions)
                        }
                    },
                    enabled = !isScanning,
                ) {
                    Text(if (isScanning) "Searching..." else "Search again")
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun SmartHubPreview() {
    SmartHubTheme {
        SmartHubHub()
    }
}
