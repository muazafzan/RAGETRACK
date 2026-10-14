package com.ragetrack.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
fun HistoryScreen(
    viewModel: MainViewModel,
    onRideClick: (String) -> Unit,
    onBackClick: () -> Unit
) {
    val rideHistory by viewModel.rideHistory.collectAsState()

    // Load history when screen opens
    LaunchedEffect(Unit) {
        viewModel.loadRideHistory()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(RagetrackBlack)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "RIDE HISTORY",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Black,
                    color = RagetracRed
                )
                TextButton(onClick = onBackClick) {
                    Text("BACK", color = RagetrackLightGray)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (rideHistory.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No rides recorded yet.\nStart your first ride!",
                        color = RagetrackLightGray,
                        fontSize = 16.sp
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(rideHistory) { ride ->
                        RideHistoryCard(
                            ride = ride,
                            onClick = { onRideClick(ride.id) },
                            onShareToggle = { isShared ->
                                viewModel.toggleRideShare(ride.id, isShared)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RideHistoryCard(
    ride: RideSession,
    onClick: () -> Unit,
    onShareToggle: (Boolean) -> Unit
) {
    val dateStr = SimpleDateFormat(
        "dd MMM yyyy, HH:mm", Locale.getDefault()
    ).format(Date(ride.startTime))

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = RagetrackDarkGray),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = dateStr,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = RagetrackWhite
                    )
                    if (ride.trackName.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = ride.trackName,
                            fontSize = 12.sp,
                            color = RagetracRed
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${"%.1f".format(ride.distanceMeters / 1000)} km  •  " +
                                "${formatDuration(ride.durationSeconds)}  •  " +
                                "${ride.cornerCount} corners",
                        fontSize = 12.sp,
                        color = RagetrackLightGray
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${ride.maxLeanLeft.toInt()}°L",
                        fontSize = 13.sp,
                        color = RagetracRed,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${ride.maxLeanRight.toInt()}°R",
                        fontSize = 13.sp,
                        color = RagetracRed,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Share toggle — only shown if this ride has a track attached
            if (ride.trackPlaceId.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Share to leaderboard",
                        fontSize = 12.sp,
                        color = RagetrackLightGray
                    )
                    Switch(
                        checked = ride.isSharedToLeaderboard,
                        onCheckedChange = onShareToggle,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = RagetracRed,
                            checkedThumbColor = RagetrackWhite
                        )
                    )
                }
            }
        }
    }
}