package com.ragetrack.app.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.ragetrack.app.ui.theme.*
import com.ragetrack.app.viewmodel.MainViewModel
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

// ---------------------------------------------------------------
// CORNERING SAFETY LIMITS (degrees of lean). Change these to tune.
//   below UPRIGHT_MAX        -> UPRIGHT  (straight line)
//   UPRIGHT_MAX .. SAFE_MAX  -> SAFE     (good cornering)
//   SAFE_MAX .. CAUTION_MAX  -> CAUTION  (approaching the limit)
//   above CAUTION_MAX        -> DANGER   (too deep, ease off)
// ---------------------------------------------------------------
private const val UPRIGHT_MAX = 10f
private const val SAFE_MAX = 30f
private const val CAUTION_MAX = 40f

// How many degrees the lean must drop below a limit before the status goes back down.
// This stops the status from flickering when the angle wobbles around a limit.
private const val STATUS_HOLD_MARGIN = 3f

private data class CornerStatus(
    val label: String,
    val message: String,
    val color: Color
)

// 0 = upright, 1 = safe, 2 = caution, 3 = danger
private fun nextCornerLevel(current: Int, lean: Float): Int {
    val enter = floatArrayOf(0f, UPRIGHT_MAX, SAFE_MAX, CAUTION_MAX)
    var raw = 0
    for (i in enter.indices) {
        if (lean >= enter[i]) raw = i
    }
    return when {
        raw >= current -> raw                                  // going up: react immediately
        lean < enter[current] - STATUS_HOLD_MARGIN -> raw      // going down: only once clearly below
        else -> current                                        // otherwise hold
    }
}

private fun cornerStatusFor(level: Int): CornerStatus = when (level) {
    1 -> CornerStatus("SAFE", "Good cornering", RtGreen)
    2 -> CornerStatus("CAUTION", "Approaching the limit", RagetrackOrange)
    3 -> CornerStatus("DANGER", "Lean too deep, ease off", RtRedBright)
    else -> CornerStatus("UPRIGHT", "Straight line", RtMuted)
}

@SuppressLint("MissingPermission")
@Composable
fun LiveRideScreen(
    viewModel: MainViewModel,
    onRideCompleted: () -> Unit,
    onHistoryClick: () -> Unit,
    onLeaderboardClick: (trackPlaceId: String, trackName: String) -> Unit
) {
    val context = LocalContext.current
    val isConnected by viewModel.isConnected.collectAsState()
    val sensorData by viewModel.sensorData.collectAsState()
    val isRecording by viewModel.isRecording.collectAsState()
    val currentSpeed by viewModel.currentSpeed.collectAsState()
    val cornerCount by viewModel.cornerCount.collectAsState()
    val selectedTrackName by viewModel.selectedTrackName.collectAsState()
    val calibrationOffset by viewModel.calibrationOffset.collectAsState()
    val calibrated = calibrationOffset != 0f

    // Cornering safety status (updates with every lean reading)
    val lean = sensorData.leanAngleDisplay
    var cornerLevel by remember { mutableIntStateOf(0) }
    LaunchedEffect(lean) {
        cornerLevel = nextCornerLevel(cornerLevel, lean)
    }
    val status = if (!isConnected) {
        CornerStatus("NO SIGNAL", "Connect the device", RtMuted)
    } else {
        cornerStatusFor(cornerLevel)
    }
    val showStatusColor = isConnected && cornerLevel >= 1

    val fusedLocationClient = remember {
        LocationServices.getFusedLocationProviderClient(context)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions.values.all { it }) {
            viewModel.startBleScan()
        }
    }

    val locationCallback = remember {
        object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.lastLocation?.let { viewModel.onLocationUpdate(it) }
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.loadTracks()
        val permissions = arrayOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_CONNECT
        )
        val allGranted = permissions.all {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }
        if (allGranted) {
            viewModel.startBleScan()
            val locationRequest = LocationRequest.Builder(
                Priority.PRIORITY_HIGH_ACCURACY, 1000L
            ).build()
            fusedLocationClient.requestLocationUpdates(
                locationRequest, locationCallback, null
            )
        } else {
            permissionLauncher.launch(permissions)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            fusedLocationClient.removeLocationUpdates(locationCallback)
        }
    }

    val lastCompletedRide by viewModel.lastCompletedRide.collectAsState()
    LaunchedEffect(lastCompletedRide) {
        if (lastCompletedRide != null) {
            onRideCompleted()
        }
    }

    var showTrackSearch by remember { mutableStateOf(false) }
    var showLeaderboardPicker by remember { mutableStateOf(false) }
    var showCalibrateDialog by remember { mutableStateOf(false) }

    // Device on / off banner: shows for about 2 seconds whenever the connection changes
    var wasConnected by remember { mutableStateOf(false) }
    var showConnectionBanner by remember { mutableStateOf(false) }
    var bannerConnected by remember { mutableStateOf(false) }

    LaunchedEffect(isConnected) {
        if (isConnected != wasConnected) {
            wasConnected = isConnected
            bannerConnected = isConnected
            showConnectionBanner = true
            delay(2200)
            showConnectionBanner = false
        }
    }

    RtScreen {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(16.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row {
                    Text(
                        text = "RAGE",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Black,
                        fontStyle = FontStyle.Italic,
                        color = RagetrackWhite
                    )
                    Text(
                        text = "TRACK",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Black,
                        fontStyle = FontStyle.Italic,
                        color = RtRedBright
                    )
                }
                Row {
                    TextButton(
                        onClick = { showLeaderboardPicker = true },
                        contentPadding = PaddingValues(horizontal = 6.dp)
                    ) {
                        Text(
                            "LEADERBOARDS",
                            color = RtMuted,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    TextButton(
                        onClick = onHistoryClick,
                        contentPadding = PaddingValues(horizontal = 6.dp)
                    ) {
                        Text(
                            "HISTORY",
                            color = RtMuted,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Status chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatusChip(
                    modifier = Modifier.weight(1f),
                    label = "BLE",
                    value = if (isConnected) "OK" else "WAIT",
                    color = if (isConnected) RtGreen else RtMuted
                )
                StatusChip(
                    modifier = Modifier.weight(1f),
                    label = "BAT",
                    value = "${sensorData.batteryPercent}%",
                    color = RagetrackWhite
                )
                StatusChip(
                    modifier = Modifier.weight(1f),
                    label = "REC",
                    value = if (isRecording) "ON" else "OFF",
                    color = if (isRecording) RagetrackOrange else RtMuted
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Calibration row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (calibrated) RtGreen else RtMuted)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (calibrated) "CALIBRATED" else "NOT CALIBRATED",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (calibrated) RtGreen else RtMuted
                    )
                    if (calibrated) {
                        Text(
                            text = "  (OFFSET ${"%.1f".format(calibrationOffset)}°)",
                            fontSize = 11.sp,
                            color = RtMuted
                        )
                    }
                }
                Row {
                    if (calibrated) {
                        TextButton(
                            onClick = { viewModel.resetCalibration() },
                            enabled = !isRecording,
                            contentPadding = PaddingValues(horizontal = 8.dp)
                        ) {
                            Text("RESET", color = RtMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    TextButton(
                        onClick = { showCalibrateDialog = true },
                        enabled = isConnected && !isRecording,
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Text("CALIBRATE", color = RtRedBright, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Track selector
            RtCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !isRecording) { showTrackSearch = true }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val iconShape = RoundedCornerShape(8.dp)
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(iconShape)
                            .background(Color(0xFF2A1010))
                            .border(1.dp, RtRedDark, iconShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = RtRedBright,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "CIRCUIT",
                            fontSize = 10.sp,
                            letterSpacing = 1.sp,
                            color = RtMuted
                        )
                        Text(
                            text = if (selectedTrackName.isBlank()) "Tap to select track" else selectedTrackName,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (selectedTrackName.isBlank()) RtMuted else RagetrackWhite
                        )
                    }
                    Text(text = "›", fontSize = 24.sp, color = RtMuted)
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Lean angle gauge
            RtCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(RtRedBright)
                        )
                        Text(
                            text = "  LEAN ANGLE  ",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 2.sp,
                            color = RtMuted
                        )
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(RtRedBright)
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Box(modifier = Modifier.fillMaxWidth()) {
                        LeanGauge(
                            leanSigned = sensorData.leanAngleSigned,
                            arcColor = if (showStatusColor) status.color else RtRedDeep,
                            dotColor = if (showStatusColor) status.color else RtRedBright,
                            modifier = Modifier
                                .fillMaxWidth(0.85f)
                                .aspectRatio(2f)
                                .align(Alignment.TopCenter)
                        )
                        Text(
                            text = "${sensorData.leanAngleDisplay.toInt()}°",
                            fontSize = 52.sp,
                            fontWeight = FontWeight.Black,
                            color = if (isConnected && cornerLevel >= 2) status.color else RagetrackWhite,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 6.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("◄ 60° L", fontSize = 10.sp, color = RtMuted)
                        Text("60° R ►", fontSize = 10.sp, color = RtMuted)
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Cornering safety indicator
            val directionText = when {
                !isConnected -> ""
                sensorData.leanAngleSigned > 1f -> "LEFT"
                sensorData.leanAngleSigned < -1f -> "RIGHT"
                else -> ""
            }
            CornerStatusCard(
                status = status,
                pulsing = isConnected && cornerLevel == 3,
                direction = directionText,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Speed and corners
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatCard(
                    modifier = Modifier.weight(1f),
                    label = "SPEED",
                    value = "${currentSpeed.toInt()}",
                    unit = "km/h"
                )
                StatCard(
                    modifier = Modifier.weight(1f),
                    label = "CORNERS",
                    value = "$cornerCount"
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            // Start / Stop button
            RtPrimaryButton(
                text = if (isRecording) "■  STOP RIDE" else "▶  START RIDE",
                onClick = {
                    if (isRecording) {
                        viewModel.stopRecording()
                    } else {
                        viewModel.startRecording()
                    }
                },
                enabled = isConnected,
                startColor = if (isRecording) Color(0xFFFF9800) else RtRedDeep,
                endColor = if (isRecording) Color(0xFFE65100) else RtRedDark,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
            )

            if (!isConnected) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Connect to ESP32 to start a ride",
                    color = RtMuted,
                    fontSize = 12.sp,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
        }

        // Device on / off banner (taps pass through it to the screen underneath)
        AnimatedVisibility(
            visible = showConnectionBanner,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 64.dp),
            enter = fadeIn() + slideInVertically { -it / 2 },
            exit = fadeOut() + slideOutVertically { -it / 2 }
        ) {
            ConnectionBanner(connected = bannerConnected)
        }

        if (showTrackSearch) {
            TrackSearchDialog(
                viewModel = viewModel,
                onDismiss = { showTrackSearch = false },
                onTrackSelected = { id, name ->
                    viewModel.setSelectedTrack(id, name)
                    showTrackSearch = false
                }
            )
        }

        if (showLeaderboardPicker) {
            TrackSearchDialog(
                viewModel = viewModel,
                onDismiss = { showLeaderboardPicker = false },
                onTrackSelected = { id, name ->
                    showLeaderboardPicker = false
                    onLeaderboardClick(id, name)
                }
            )
        }

        if (showCalibrateDialog) {
            AlertDialog(
                onDismissRequest = { showCalibrateDialog = false },
                containerColor = RtSurface,
                title = { Text("Calibrate", color = RagetrackWhite) },
                text = {
                    Text(
                        text = "Keep the bike upright and still, then tap CALIBRATE. " +
                                "The current angle will become your 0°.",
                        color = RtMuted,
                        fontSize = 14.sp
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        viewModel.calibrate()
                        showCalibrateDialog = false
                    }) {
                        Text("CALIBRATE", color = RtRedBright)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showCalibrateDialog = false }) {
                        Text("Cancel", color = RtMuted)
                    }
                }
            )
        }
    }
}

// Colour-coded cornering status: UPRIGHT / SAFE / CAUTION / DANGER (DANGER pulses)
@Composable
private fun CornerStatusCard(
    status: CornerStatus,
    pulsing: Boolean,
    direction: String,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "dangerPulse")
    val pulse by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.45f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 450, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dangerPulseValue"
    )
    val shape = RoundedCornerShape(14.dp)

    Row(
        modifier = modifier
            .alpha(if (pulsing) pulse else 1f)
            .clip(shape)
            .background(status.color.copy(alpha = 0.12f))
            .border(1.dp, status.color.copy(alpha = 0.6f), shape)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "CORNERING",
                fontSize = 10.sp,
                letterSpacing = 1.sp,
                color = RtMuted
            )
            Text(
                text = status.label,
                fontSize = 22.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.sp,
                color = status.color
            )
            Text(
                text = status.message,
                fontSize = 12.sp,
                color = status.color.copy(alpha = 0.85f)
            )
        }
        if (direction.isNotEmpty()) {
            val pillShape = RoundedCornerShape(50)
            Box(
                modifier = Modifier
                    .clip(pillShape)
                    .background(status.color.copy(alpha = 0.18f))
                    .border(1.dp, status.color.copy(alpha = 0.5f), pillShape)
                    .padding(horizontal = 14.dp, vertical = 4.dp)
            ) {
                Text(
                    text = direction,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = status.color
                )
            }
        }
    }
}

// Pill-shaped banner with a pulsing ring: green for DEVICE ON, red for DEVICE OFF
@Composable
fun ConnectionBanner(connected: Boolean) {
    val color = if (connected) RtGreen else RtRedBright
    val transition = rememberInfiniteTransition(label = "connectionPulse")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "connectionPulseValue"
    )
    val shape = RoundedCornerShape(50)

    Row(
        modifier = Modifier
            .clip(shape)
            .background(RtSurface)
            .border(1.dp, color, shape)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(30.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .scale(0.4f + pulse * 0.6f)
                    .alpha(1f - pulse)
                    .border(2.dp, color, CircleShape)
            )
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(color)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(
                text = if (connected) "DEVICE ON" else "DEVICE OFF",
                fontSize = 14.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 2.sp,
                color = color
            )
            Text(
                text = if (connected) "Sensor connected" else "Sensor disconnected",
                fontSize = 11.sp,
                color = RtMuted
            )
        }
    }
}

// Semicircle gauge: shows the lean from -60° (right) to +60° (left)
@Composable
fun LeanGauge(
    leanSigned: Float,
    modifier: Modifier = Modifier,
    arcColor: Color = RtRedDeep,
    dotColor: Color = RtRedBright
) {
    val clamped = leanSigned.coerceIn(-60f, 60f)
    Canvas(modifier = modifier) {
        val strokeW = 14.dp.toPx()
        val diameter = size.width - strokeW
        val radius = diameter / 2f
        val topLeft = Offset(strokeW / 2f, strokeW / 2f)
        val arcSize = Size(diameter, diameter)

        // Background arc
        drawArc(
            color = RtTrack,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeW, cap = StrokeCap.Round)
        )

        // Positive lean (LEFT) sweeps counter-clockwise from the top
        val sweep = -clamped / 60f * 90f
        if (sweep != 0f) {
            drawArc(
                color = arcColor,
                startAngle = 270f,
                sweepAngle = sweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeW, cap = StrokeCap.Round)
            )
        }

        // Indicator dot
        val angleRad = Math.toRadians((270f + sweep).toDouble())
        val center = Offset(size.width / 2f, strokeW / 2f + radius)
        val dot = Offset(
            center.x + (radius * cos(angleRad)).toFloat(),
            center.y + (radius * sin(angleRad)).toFloat()
        )
        drawCircle(color = Color.White, radius = 9.dp.toPx(), center = dot)
        drawCircle(color = dotColor, radius = 5.dp.toPx(), center = dot)
    }
}

@Composable
fun TrackSearchDialog(
    viewModel: MainViewModel,
    onDismiss: () -> Unit,
    onTrackSelected: (id: String, name: String) -> Unit
) {
    val allTracks by viewModel.allTracks.collectAsState()
    var selectedState by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }

    val states = remember(allTracks) {
        allTracks.map { it.state }.distinct().sorted()
    }
    val tracksInState = remember(selectedState, allTracks, query) {
        allTracks.filter { it.state == selectedState }
            .filter { query.isBlank() || it.name.contains(query, ignoreCase = true) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = RtSurface,
        title = {
            Text(
                text = selectedState ?: "Select State",
                color = RagetrackWhite
            )
        },
        text = {
            Column {
                if (selectedState == null) {
                    LazyColumn(modifier = Modifier.heightIn(max = 350.dp)) {
                        items(states) { state ->
                            Text(
                                text = state,
                                color = RagetrackWhite,
                                fontSize = 14.sp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedState = state }
                                    .padding(vertical = 10.dp)
                            )
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = { Text("Search track name", color = RtMuted) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = RtRedBright,
                            unfocusedBorderColor = RtBorder,
                            focusedTextColor = RagetrackWhite,
                            unfocusedTextColor = RagetrackWhite,
                            cursorColor = RtRedBright
                        )
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyColumn(modifier = Modifier.heightIn(max = 300.dp)) {
                        items(tracksInState) { track ->
                            Text(
                                text = track.name,
                                color = RagetrackWhite,
                                fontSize = 14.sp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onTrackSelected(track.id, track.name) }
                                    .padding(vertical = 10.dp)
                            )
                        }
                        if (tracksInState.isEmpty()) {
                            item {
                                Text(
                                    text = "No tracks found",
                                    color = RtMuted,
                                    fontSize = 13.sp,
                                    modifier = Modifier.padding(vertical = 10.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (selectedState != null) {
                TextButton(onClick = { selectedState = null; query = "" }) {
                    Text("Back", color = RtRedBright)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = RtMuted)
            }
        }
    )
}

@Composable
fun StatusChip(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    RtCard(modifier = modifier, shape = RoundedCornerShape(12.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp)
        ) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(text = label, fontSize = 10.sp, letterSpacing = 1.sp, color = RtMuted)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = value,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                    color = color
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}

@Composable
fun StatCard(
    modifier: Modifier = Modifier,
    label: String,
    value: String,
    unit: String = ""
) {
    RtCard(modifier = modifier.height(84.dp)) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(text = label, fontSize = 10.sp, letterSpacing = 1.sp, color = RtMuted)
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = value,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = RtMono,
                        color = RagetrackWhite
                    )
                    if (unit.isNotBlank()) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = unit,
                            fontSize = 11.sp,
                            color = RtMuted,
                            modifier = Modifier.padding(bottom = 5.dp)
                        )
                    }
                }
            }
        }
    }
}