package com.ragetrack.app.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(RagetrackBlack)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "RAGETRACK",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Black,
                    color = RagetracRed
                )
                Row {
                    TextButton(onClick = { showLeaderboardPicker = true }) {
                        Text("LEADERBOARDS", color = RagetrackLightGray, fontSize = 12.sp)
                    }
                    TextButton(onClick = onHistoryClick) {
                        Text("HISTORY", color = RagetrackLightGray, fontSize = 12.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                StatusChip(
                    label = "BLE",
                    value = if (isConnected) "OK" else "WAIT",
                    color = if (isConnected) RagetrackGreen else RagetrackLightGray
                )
                StatusChip(
                    label = "BAT",
                    value = "${sensorData.batteryPercent}%",
                    color = RagetrackWhite
                )
                StatusChip(
                    label = "REC",
                    value = if (isRecording) "ON" else "OFF",
                    color = if (isRecording) RagetrackOrange else RagetrackLightGray
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Calibration row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (calibrationOffset == 0f) "Not calibrated"
                    else "Calibrated (offset ${"%.1f".format(calibrationOffset)}°)",
                    fontSize = 12.sp,
                    color = if (calibrationOffset == 0f) RagetrackLightGray else RagetrackGreen
                )
                Row {
                    if (calibrationOffset != 0f) {
                        TextButton(
                            onClick = { viewModel.resetCalibration() },
                            enabled = !isRecording
                        ) {
                            Text("RESET", color = RagetrackLightGray, fontSize = 12.sp)
                        }
                    }
                    TextButton(
                        onClick = { showCalibrateDialog = true },
                        enabled = isConnected && !isRecording
                    ) {
                        Text("CALIBRATE", color = RagetracRed, fontSize = 12.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !isRecording) { showTrackSearch = true },
                colors = CardDefaults.cardColors(containerColor = RagetrackDarkGray),
                shape = RoundedCornerShape(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Default.LocationOn, contentDescription = null, tint = RagetracRed)
                    Text(
                        text = if (selectedTrackName.isBlank()) "Tap to select track" else selectedTrackName,
                        color = if (selectedTrackName.isBlank()) RagetrackLightGray else RagetrackWhite,
                        fontSize = 14.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp),
                colors = CardDefaults.cardColors(containerColor = RagetrackDarkGray),
                shape = RoundedCornerShape(16.dp)
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "LEAN ANGLE",
                            fontSize = 12.sp,
                            color = RagetrackLightGray,
                            letterSpacing = 2.sp
                        )
                        Text(
                            text = "${sensorData.leanAngleDisplay.toInt()}°",
                            fontSize = 80.sp,
                            fontWeight = FontWeight.Black,
                            color = if (sensorData.leanAngleDisplay > 30f)
                                RagetracRed else RagetrackWhite
                        )
                        Text(
                            text = when {
                                sensorData.leanAngleSigned > 1f  -> "LEFT"
                                sensorData.leanAngleSigned < -1f -> "RIGHT"
                                else -> "UPRIGHT"
                            },
                            fontSize = 14.sp,
                            color = RagetrackLightGray
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatCard(
                    modifier = Modifier.weight(1f),
                    label = "SPEED",
                    value = "${currentSpeed.toInt()} km/h"
                )
                StatCard(
                    modifier = Modifier.weight(1f),
                    label = "CORNERS",
                    value = "$cornerCount"
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            Button(
                onClick = {
                    if (isRecording) {
                        viewModel.stopRecording()
                    } else {
                        viewModel.startRecording()
                    }
                },
                enabled = isConnected,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isRecording) RagetrackOrange else RagetracRed,
                    disabledContainerColor = RagetrackGray
                ),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = if (isRecording) "STOP RIDE" else "START RIDE",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black
                )
            }

            if (!isConnected) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Connect to ESP32 to start a ride",
                    color = RagetrackLightGray,
                    fontSize = 12.sp
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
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
                containerColor = RagetrackDarkGray,
                title = { Text("Calibrate", color = RagetrackWhite) },
                text = {
                    Text(
                        text = "Keep the bike upright and still, then tap CALIBRATE. " +
                                "The current angle will become your 0°.",
                        color = RagetrackLightGray,
                        fontSize = 14.sp
                    )
                },
                confirmButton = {
                    TextButton(onClick = {
                        viewModel.calibrate()
                        showCalibrateDialog = false
                    }) {
                        Text("CALIBRATE", color = RagetracRed)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showCalibrateDialog = false }) {
                        Text("Cancel", color = RagetrackLightGray)
                    }
                }
            )
        }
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
        containerColor = RagetrackDarkGray,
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
                        label = { Text("Search track name", color = RagetrackLightGray) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = RagetracRed,
                            unfocusedBorderColor = RagetrackGray,
                            focusedTextColor = RagetrackWhite,
                            unfocusedTextColor = RagetrackWhite,
                            cursorColor = RagetracRed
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
                                    color = RagetrackLightGray,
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
                    Text("Back", color = RagetracRed)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = RagetrackLightGray)
            }
        }
    )
}

@Composable
fun StatusChip(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Card(
        colors = CardDefaults.cardColors(containerColor = RagetrackDarkGray),
        shape = RoundedCornerShape(8.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = label, fontSize = 10.sp, color = RagetrackLightGray)
            Text(text = value, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = color)
        }
    }
}

@Composable
fun StatCard(modifier: Modifier = Modifier, label: String, value: String) {
    Card(
        modifier = modifier.height(80.dp),
        colors = CardDefaults.cardColors(containerColor = RagetrackDarkGray),
        shape = RoundedCornerShape(12.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(text = label, fontSize = 10.sp, color = RagetrackLightGray)
                Text(
                    text = value,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = RagetrackWhite
                )
            }
        }
    }
}