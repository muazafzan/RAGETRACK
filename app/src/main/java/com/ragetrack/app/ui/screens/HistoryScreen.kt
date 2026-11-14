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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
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

    RtScreen {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(16.dp)
        ) {
            RtHeader(
                title = "RIDE HISTORY",
                actionLabel = "BACK",
                onAction = onBackClick
            )

            Spacer(modifier = Modifier.height(16.dp))

            if (rideHistory.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No rides recorded yet.\nStart your first ride!",
                        color = RtMuted,
                        fontSize = 16.sp
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp)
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

    RtCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawRect(
                        color = RtRedDeep,
                        size = Size(4.dp.toPx(), size.height)
                    )
                }
                .padding(start = 20.dp, end = 16.dp, top = 16.dp, bottom = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = dateStr,
                        fontSize = 13.sp,
                        fontFamily = RtMono,
                        color = RtMuted
                    )
                    if (ride.trackName.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = ride.trackName,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = RtRedBright
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${"%.1f".format(ride.distanceMeters / 1000)} km  •  " +
                                "${formatDuration(ride.durationSeconds)}  •  " +
                                "${ride.cornerCount} corners",
                        fontSize = 12.sp,
                        fontFamily = RtMono,
                        color = RtMuted
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFF0A0A0D))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = "MAX LEAN",
                        fontSize = 10.sp,
                        fontFamily = RtMono,
                        color = RtMuted
                    )
                    Row {
                        Text(
                            text = "${ride.maxLeanLeft.toInt()}°",
                            fontSize = 14.sp,
                            fontFamily = RtMono,
                            fontWeight = FontWeight.Bold,
                            color = RtRedBright
                        )
                        Text(
                            text = " L",
                            fontSize = 14.sp,
                            fontFamily = RtMono,
                            fontWeight = FontWeight.Bold,
                            color = RagetrackWhite
                        )
                    }
                    Row {
                        Text(
                            text = "${ride.maxLeanRight.toInt()}°",
                            fontSize = 14.sp,
                            fontFamily = RtMono,
                            fontWeight = FontWeight.Bold,
                            color = RagetrackWhite
                        )
                        Text(
                            text = " R",
                            fontSize = 14.sp,
                            fontFamily = RtMono,
                            fontWeight = FontWeight.Bold,
                            color = RagetrackWhite
                        )
                    }
                }
            }

            // Share toggle — only shown if this ride has a track attached
            if (ride.trackPlaceId.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(RtBorder)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Share to leaderboard",
                        fontSize = 14.sp,
                        color = RagetrackWhite
                    )
                    Switch(
                        checked = ride.isSharedToLeaderboard,
                        onCheckedChange = onShareToggle,
                        colors = rtSwitchColors()
                    )
                }
            }
        }
    }
}