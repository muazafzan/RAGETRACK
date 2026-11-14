package com.ragetrack.app.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ragetrack.app.data.RideSession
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

            Spacer(modifier = Modifier.height(8.dp))

            if (ride == null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Ride not found", color = RagetrackLightGray)
                }
            } else {
                DetailContent(ride = ride, viewModel = viewModel, onDeleted = onBackClick)
            }
        }
    }
}

@Composable
private fun DetailContent(
    ride: RideSession,
    viewModel: MainViewModel,
    onDeleted: () -> Unit
) {
    val context = LocalContext.current
    var showDeleteDialog by remember { mutableStateOf(false) }
    var isDeleting by remember { mutableStateOf(false) }

    val dateStr = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())
        .format(Date(ride.startTime))

    // Track name + date
    if (ride.trackName.isNotBlank()) {
        Text(
            text = ride.trackName,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = RagetrackWhite
        )
        Spacer(modifier = Modifier.height(2.dp))
    }
    Text(text = dateStr, fontSize = 13.sp, color = RagetrackLightGray)

    Spacer(modifier = Modifier.height(16.dp))

    // Lean angles
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        DetailLeanBox(Modifier.weight(1f), "MAX LEFT", ride.maxLeanLeft)
        DetailLeanBox(Modifier.weight(1f), "MAX RIGHT", ride.maxLeanRight)
    }

    Spacer(modifier = Modifier.height(12.dp))

    // Stats
    DetailRow("Duration", detailDuration(ride.durationSeconds))
    DetailRow("Distance", "${"%.1f".format(ride.distanceMeters / 1000)} km")
    DetailRow("Avg Speed", "${"%.1f".format(ride.avgSpeedKmh)} km/h")
    DetailRow("Max Speed", "${"%.1f".format(ride.maxSpeedKmh)} km/h")
    DetailRow("Corners", "${ride.cornerCount}")

    // Share toggle (only if a track was chosen)
    if (ride.trackPlaceId.isNotBlank()) {
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(RagetrackDarkGray)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Share to leaderboard", color = RagetrackWhite, fontSize = 14.sp)
            Switch(
                checked = ride.isSharedToLeaderboard,
                onCheckedChange = { viewModel.toggleRideShare(ride.id, it) }
            )
        }
    }

    Spacer(modifier = Modifier.height(20.dp))

    // ---------- MAP: full route + start/finish + corner pins ----------
    Text(
        text = "ROUTE MAP",
        fontSize = 12.sp,
        color = RagetrackLightGray,
        letterSpacing = 2.sp
    )
    Spacer(modifier = Modifier.height(8.dp))

    RideRouteMap(
        routePoints = ride.routePoints,
        corners = ride.cornerMarkers,
        modifier = Modifier
            .fillMaxWidth()
            .height(280.dp)
    )

    Spacer(modifier = Modifier.height(16.dp))

    // Corner list
    if (ride.cornerMarkers.isNotEmpty()) {
        Text(
            text = "CORNER MARKERS",
            fontSize = 12.sp,
            color = RagetrackLightGray,
            letterSpacing = 2.sp
        )
        Spacer(modifier = Modifier.height(8.dp))
        ride.cornerMarkers.forEachIndexed { index, marker ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(RagetrackDarkGray)
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Corner ${index + 1}", color = RagetrackWhite, fontSize = 13.sp)
                Text(
                    "${marker.leanAngle.toInt()}°",
                    color = RagetracRed,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(24.dp))

    // ---------- DELETE ----------
    OutlinedButton(
        onClick = { showDeleteDialog = true },
        enabled = !isDeleting,
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, RagetracRed),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = RagetracRed)
    ) {
        Text(
            text = if (isDeleting) "DELETING..." else "DELETE RIDE",
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )
    }

    Spacer(modifier = Modifier.height(32.dp))

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            containerColor = RagetrackDarkGray,
            title = {
                Text("Delete this ride?", color = RagetrackWhite, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    text = if (ride.isSharedToLeaderboard)
                        "This ride will be permanently deleted and removed from the leaderboard. This can't be undone."
                    else
                        "This ride will be permanently deleted. This can't be undone.",
                    color = RagetrackLightGray
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteDialog = false
                    isDeleting = true
                    viewModel.deleteRide(ride.id) { success ->
                        isDeleting = false
                        if (success) {
                            onDeleted()
                        } else {
                            Toast.makeText(
                                context,
                                "Couldn't delete the ride. Check your internet and try again.",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                }) {
                    Text("DELETE", color = RagetracRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("CANCEL", color = RagetrackLightGray)
                }
            }
        )
    }
}

@Composable
private fun DetailLeanBox(modifier: Modifier, label: String, value: Float) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(RagetrackDarkGray)
            .padding(14.dp)
    ) {
        Text(label, fontSize = 11.sp, color = RagetrackLightGray, letterSpacing = 2.sp)
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            "${value.toInt()}°",
            fontSize = 30.sp,
            fontWeight = FontWeight.Black,
            color = RagetracRed
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = RagetrackLightGray, fontSize = 14.sp)
        Text(value, color = RagetrackWhite, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

private fun detailDuration(totalSeconds: Long): String {
    val h = totalSeconds / 3600
    val m = (totalSeconds % 3600) / 60
    val s = totalSeconds % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}