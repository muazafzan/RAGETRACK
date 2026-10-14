package com.ragetrack.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
    onBackClick: () -> Unit
) {
    val leaderboard by viewModel.leaderboard.collectAsState()

    LaunchedEffect(trackPlaceId) {
        viewModel.loadLeaderboard(trackPlaceId)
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
                    text = "LEADERBOARD",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Black,
                    color = RagetracRed
                )
                TextButton(onClick = onBackClick) {
                    Text("BACK", color = RagetrackLightGray)
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = trackName,
                fontSize = 14.sp,
                color = RagetrackWhite
            )

            Spacer(modifier = Modifier.height(20.dp))

            if (leaderboard.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No shared rides yet for this track.\nBe the first to set a time!",
                        color = RagetrackLightGray,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(leaderboard) { index, ride ->
                        LeaderboardRow(
                            rank = index + 1,
                            racerName = ride.racerName,
                            durationSeconds = ride.durationSeconds
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LeaderboardRow(rank: Int, racerName: String, durationSeconds: Long) {
    val rankColor = when (rank) {
        1 -> RagetracRed
        2 -> RagetrackWhite
        3 -> RagetrackOrange
        else -> RagetrackLightGray
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = RagetrackDarkGray),
        shape = RoundedCornerShape(10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "#$rank",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Black,
                    color = rankColor,
                    modifier = Modifier.width(36.dp)
                )
                Text(
                    text = racerName.ifBlank { "Unknown Racer" },
                    fontSize = 15.sp,
                    color = RagetrackWhite
                )
            }
            Text(
                text = formatDuration(durationSeconds),
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = RagetracRed
            )
        }
    }
}