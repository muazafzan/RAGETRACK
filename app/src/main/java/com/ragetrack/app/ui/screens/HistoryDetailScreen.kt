package com.ragetrack.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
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

@Composable
fun HistoryDetailScreen(
    viewModel: MainViewModel,
    rideId: String,
    onBackClick: () -> Unit
) {
    val rideHistory by viewModel.rideHistory.collectAsState()
    val ride = rideHistory.find { it.id == rideId }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(RagetrackBlack)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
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
                    text = "RIDE DETAIL",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Black,
                    color = RagetracRed
                )
                TextButton(onClick = onBackClick) {
                    Text("BACK", color = RagetrackLightGray)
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

                // Track name, if one was attached to this ride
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

                // Stats
                SummaryStatRow("Duration", formatDuration(session.durationSeconds))
                SummaryStatRow("Distance", "${"%.1f".format(session.distanceMeters / 1000)} km")
                SummaryStatRow("Avg Speed", "${"%.1f".format(session.avgSpeedKmh)} km/h")
                SummaryStatRow("Max Speed", "${"%.1f".format(session.maxSpeedKmh)} km/h")
                SummaryStatRow("Corners", "${session.cornerCount}")

                // Share to leaderboard toggle — only shown if this ride has a track attached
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
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Map placeholder
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp),
                    colors = CardDefaults.cardColors(containerColor = RagetrackDarkGray),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "MAP\n(${session.cornerCount} corner markers)",
                            color = RagetrackLightGray,
                            fontSize = 14.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Corner markers list
                if (session.cornerMarkers.isNotEmpty()) {
                    Text(
                        text = "CORNER MARKERS",
                        fontSize = 12.sp,
                        color = RagetrackLightGray,
                        letterSpacing = 2.sp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    session.cornerMarkers.forEachIndexed { index, marker ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = RagetrackDarkGray
                            ),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Corner ${index + 1}",
                                    color = RagetrackWhite,
                                    fontSize = 13.sp
                                )
                                Text(
                                    text = "${marker.leanAngle.toInt()}°",
                                    color = RagetracRed,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            } ?: run {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Ride not found",
                        color = RagetrackLightGray
                    )
                }
            }
        }
    }
}