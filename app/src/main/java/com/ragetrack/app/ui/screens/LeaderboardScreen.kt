package com.ragetrack.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ragetrack.app.ui.theme.*
import com.ragetrack.app.viewmodel.MainViewModel

@Composable
fun LeaderboardScreen(
    viewModel: MainViewModel,
    trackPlaceId: String,
    trackName: String,
    onBackClick: () -> Unit,
    onRideClick: (rideId: String) -> Unit = {}
) {
    val leaderboard by viewModel.leaderboard.collectAsState()

    LaunchedEffect(trackPlaceId) {
        viewModel.loadLeaderboard(trackPlaceId)
    }

    RtScreen {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(16.dp)
        ) {
            RtHeader(
                title = "LEADERBOARD",
                actionLabel = "BACK",
                onAction = onBackClick
            )

            Spacer(modifier = Modifier.height(14.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.LocationOn,
                    contentDescription = null,
                    tint = RtRedBright,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = trackName.uppercase(),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    color = RagetrackWhite
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            if (leaderboard.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No shared rides yet for this track.\nBe the first to set a time!",
                        color = RtMuted,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                val bestTime = leaderboard.first().durationSeconds
                Text(
                    text = "TAP A RIDER TO VIEW THEIR RIDE",
                    fontSize = 11.sp,
                    fontFamily = RtMono,
                    letterSpacing = 1.sp,
                    color = RtMuted
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    itemsIndexed(leaderboard) { index, ride ->
                        LeaderboardRow(
                            rank = index + 1,
                            racerName = ride.racerName,
                            durationSeconds = ride.durationSeconds,
                            gapSeconds = ride.durationSeconds - bestTime,
                            onClick = { onRideClick(ride.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LeaderboardRow(
    rank: Int,
    racerName: String,
    durationSeconds: Long,
    gapSeconds: Long,
    onClick: () -> Unit = {}
) {
    val name = racerName.ifBlank { "Unknown Racer" }
    val medal: Color? = when (rank) {
        1 -> RtGold
        2 -> RtSilver
        3 -> RtBronze
        else -> null
    }

    if (medal != null) {
        // Podium rows (top 3)
        val shape = RoundedCornerShape(14.dp)
        RtCard(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .clickable(onClick = onClick),
            shape = shape,
            borderColor = medal.copy(alpha = 0.6f)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        drawRect(
                            color = medal,
                            size = Size(6.dp.toPx(), size.height)
                        )
                    }
                    .padding(start = 20.dp, end = 16.dp, top = 16.dp, bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "#$rank",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Black,
                        fontStyle = FontStyle.Italic,
                        color = medal,
                        modifier = Modifier.width(48.dp)
                    )
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = name.uppercase(),
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = RagetrackWhite
                            )
                            if (rank == 1) {
                                Text(text = "  ★", fontSize = 16.sp, color = RtGold)
                            }
                        }
                        Text(
                            text = if (rank == 1) "Pole Position" else "+${gapSeconds}s",
                            fontSize = 12.sp,
                            fontFamily = RtMono,
                            color = RtMuted
                        )
                    }
                }
                Text(
                    text = formatDuration(durationSeconds),
                    fontSize = 22.sp,
                    fontFamily = RtMono,
                    fontWeight = FontWeight.Bold,
                    color = RtRedBright
                )
            }
        }
    } else {
        // Regular rows
        RtCard(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onClick),
            shape = RoundedCornerShape(12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "#$rank",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Black,
                        fontStyle = FontStyle.Italic,
                        color = RtMuted,
                        modifier = Modifier.width(48.dp)
                    )
                    Text(
                        text = name,
                        fontSize = 16.sp,
                        color = Color(0xFFD0D0D0)
                    )
                }
                Text(
                    text = formatDuration(durationSeconds),
                    fontSize = 16.sp,
                    fontFamily = RtMono,
                    fontWeight = FontWeight.Bold,
                    color = RtRedBright
                )
            }
        }
    }
}