package com.ragetrack.app.ui.screens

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ragetrack.app.data.RideSession
import com.ragetrack.app.ui.theme.*
import com.ragetrack.app.viewmodel.MainViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Read-only ride detail opened from the leaderboard.
 * Shows the same info as the rider's own Ride Detail (stats, lean, route map,
 * corner pins) but WITHOUT the share switch or delete button.
 */
@Composable
fun LeaderboardRideDetailScreen(
    viewModel: MainViewModel,
    rideId: String,
    onBackClick: () -> Unit
) {
    val leaderboard by viewModel.leaderboard.collectAsState()
    val index = leaderboard.indexOfFirst { it.id == rideId }
    val ride = leaderboard.getOrNull(index)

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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = ride?.let { "${it.racerName.ifBlank { "Unknown Racer" }.uppercase()}'S RIDE" }
                        ?: "RIDE DETAIL",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Black,
                    color = RagetracRed,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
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
                val bestTime = leaderboard.first().durationSeconds
                LbDetailContent(
                    ride = ride,
                    rank = index + 1,
                    gapSeconds = ride.durationSeconds - bestTime
                )
            }
        }
    }
}

@Composable
private fun LbDetailContent(
    ride: RideSession,
    rank: Int,
    gapSeconds: Long
) {
    val medal: Color = when (rank) {
        1 -> RtGold
        2 -> RtSilver
        3 -> RtBronze
        else -> RagetrackLightGray
    }
    val racer = ride.racerName.ifBlank { "Unknown Racer" }
    val dateStr = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())
        .format(Date(ride.startTime))

    // Rider banner: rank, name, gap, time
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(RagetrackDarkGray)
            .padding(16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "#$rank",
                fontSize = 26.sp,
                fontWeight = FontWeight.Black,
                fontStyle = FontStyle.Italic,
                color = medal,
                modifier = Modifier.width(56.dp)
            )
            Column {
                Text(
                    text = racer.uppercase() + if (rank == 1) "  ★" else "",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = RagetrackWhite
                )
                Text(
                    text = if (rank == 1) "Pole Position" else "+${gapSeconds}s",
                    fontSize = 12.sp,
                    fontFamily = RtMono,
                    color = RtMuted
                )
            }
        }
        Text(
            text = formatDuration(ride.durationSeconds),
            fontSize = 22.sp,
            fontFamily = RtMono,
            fontWeight = FontWeight.Bold,
            color = RtRedBright
        )
    }

    Spacer(modifier = Modifier.height(14.dp))

    // Track + date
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
        LbLeanBox(Modifier.weight(1f), "MAX LEFT", ride.maxLeanLeft)
        LbLeanBox(Modifier.weight(1f), "MAX RIGHT", ride.maxLeanRight)
    }

    Spacer(modifier = Modifier.height(12.dp))

    // Stats
    LbStatRow("Duration", formatDuration(ride.durationSeconds))
    LbStatRow("Distance", "${"%.1f".format(ride.distanceMeters / 1000)} km")
    LbStatRow("Avg Speed", "${"%.1f".format(ride.avgSpeedKmh)} km/h")
    LbStatRow("Max Speed", "${"%.1f".format(ride.maxSpeedKmh)} km/h")
    LbStatRow("Corners", "${ride.cornerCount}")

    Spacer(modifier = Modifier.height(20.dp))

    // Map: full route + start/finish + numbered corner pins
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

    Spacer(modifier = Modifier.height(32.dp))
}

@Composable
private fun LbLeanBox(modifier: Modifier, label: String, value: Float) {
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
private fun LbStatRow(label: String, value: String) {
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