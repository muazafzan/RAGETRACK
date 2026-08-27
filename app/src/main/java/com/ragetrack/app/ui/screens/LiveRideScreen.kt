package com.ragetrack.app.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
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
    onHistoryClick: () -> Unit
) {
    val context = LocalContext.current
    val isConnected by viewModel.isConnected.collectAsState()
    val sensorData by viewModel.sensorData.collectAsState()
    val isRecording by viewModel.isRecording.collectAsState()
    val currentSpeed by viewModel.currentSpeed.collectAsState()
    val cornerCount by viewModel.cornerCount.collectAsState()

    // Location setup
    val fusedLocationClient = remember {
        LocationServices.getFusedLocationProviderClient(context)
    }

    // Permission launcher
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions.values.all { it }) {
            viewModel.startBleScan()
        }
    }

    // Location callback
    val locationCallback = remember {
        object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                result.lastLocation?.let { viewModel.onLocationUpdate(it) }
            }
        }
    }

    // Request permissions and start BLE scan on launch
    LaunchedEffect(Unit) {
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

    // Stop location updates when leaving screen
    DisposableEffect(Unit) {
        onDispose {
            fusedLocationClient.removeLocationUpdates(locationCallback)
        }
    }

    // Navigate to summary when recording stops
    val lastCompletedRide by viewModel.lastCompletedRide.collectAsState()
    LaunchedEffect(lastCompletedRide) {
        if (lastCompletedRide != null) {
            onRideCompleted()
        }
    }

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
            // Top bar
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
                TextButton(onClick = onHistoryClick) {
                    Text("HISTORY", color = RagetrackLightGray, fontSize = 12.sp)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Status row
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

            Spacer(modifier = Modifier.height(24.dp))

            // Big lean angle display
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

            // Speed and corners row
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

            // Start / Stop button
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
    }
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

