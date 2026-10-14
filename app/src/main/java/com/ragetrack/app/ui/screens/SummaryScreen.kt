package com.ragetrack.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ragetrack.app.ui.theme.*
import com.ragetrack.app.viewmodel.MainViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.rememberCameraPositionState

@Composable
fun SummaryScreen(
    viewModel: MainViewModel,
    onBackClick: () -> Unit,
    onViewLeaderboard: (trackPlaceId: String, trackName: String) -> Unit
) {
    val ride by viewModel.lastCompletedRide.collectAsState()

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
                .verticalScroll(rememberScrollState())
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "RIDE SUMMARY",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Black,
                    color = RagetracRed
                )
                TextButton(onClick = {
                    viewModel.clearLastRide()
                    onBackClick()
                }) {
                    Text("DONE", color = RagetrackLightGray)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            ride?.let { session ->
                // Date
                val dateStr = SimpleDateFormat(
                    "dd MMM yyyy, HH:mm", Locale.getDefault()
                ).format(Date(session.startTime))
                Text(
                    text = dateStr,
                    fontSize = 13.sp,
                    color = RagetrackLightGray
                )

                // Track name, if one was selected for this ride
                if (session.trackName.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = RagetracRed,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = session.trackName,
                            fontSize = 13.sp,
                            color = RagetrackWhite
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Lean angles
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    LeanCard(
                        modifier = Modifier.weight(1f),
                        label = "MAX LEFT",
                        value = "${session.maxLeanLeft.toInt()}°",
                        color = RagetracRed
                    )
                    LeanCard(
                        modifier = Modifier.weight(1f),
                        label = "MAX RIGHT",
                        value = "${session.maxLeanRight.toInt()}°",
                        color = RagetracRed
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Stats grid
                SummaryStatRow("Duration", formatDuration(session.durationSeconds))
                SummaryStatRow("Distance", "${"%.1f".format(session.distanceMeters / 1000)} km")
                SummaryStatRow("Avg Speed", "${"%.1f".format(session.avgSpeedKmh)} km/h")
                SummaryStatRow("Max Speed", "${"%.1f".format(session.maxSpeedKmh)} km/h")
                SummaryStatRow("Corners", "${session.cornerCount}")

                // Share to leaderboard toggle — only makes sense if a track was selected
                if (session.trackPlaceId.isNotBlank()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = RagetrackDarkGray),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Share to leaderboard",
                                color = RagetrackWhite,
                                fontSize = 14.sp
                            )
                            Switch(
                                checked = session.isSharedToLeaderboard,
                                onCheckedChange = { checked ->
                                    viewModel.toggleRideShare(session.id, checked)
                                },
                                colors = SwitchDefaults.colors(
                                    checkedTrackColor = RagetracRed,
                                    checkedThumbColor = RagetrackWhite
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedButton(
                        onClick = { onViewLeaderboard(session.trackPlaceId, session.trackName) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = RagetracRed
                        ),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("VIEW LEADERBOARD", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Real Google Maps with corner markers
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    val cornerMarkers = session.cornerMarkers
                    val cameraPositionState = rememberCameraPositionState {
                        if (cornerMarkers.isNotEmpty()) {
                            position = CameraPosition.fromLatLngZoom(
                                LatLng(
                                    cornerMarkers.first().latitude,
                                    cornerMarkers.first().longitude
                                ),
                                14f
                            )
                        }
                    }
                    GoogleMap(
                        modifier = Modifier.fillMaxSize(),
                        cameraPositionState = cameraPositionState
                    ) {
                        cornerMarkers.forEach { marker ->
                            Marker(
                                state = MarkerState(
                                    position = LatLng(marker.latitude, marker.longitude)
                                ),
                                title = "${marker.leanAngle.toInt()}°"
                            )
                        }
                    }
                }
            } ?: run {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No ride data available",
                        color = RagetrackLightGray
                    )
                }
            }
        }
    }
}

@Composable
fun LeanCard(
    modifier: Modifier = Modifier,
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = RagetrackDarkGray),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = label, fontSize = 11.sp, color = RagetrackLightGray)
            Text(
                text = value,
                fontSize = 36.sp,
                fontWeight = FontWeight.Black,
                color = color
            )
        }
    }
}

@Composable
fun SummaryStatRow(label: String, value: String) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        colors = CardDefaults.cardColors(containerColor = RagetrackDarkGray),
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, color = RagetrackLightGray, fontSize = 14.sp)
            Text(
                text = value,
                color = RagetrackWhite,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

fun formatDuration(seconds: Long): String {
    val h = TimeUnit.SECONDS.toHours(seconds)
    val m = TimeUnit.SECONDS.toMinutes(seconds) % 60
    val s = seconds % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s)
    else "%d:%02d".format(m, s)
}