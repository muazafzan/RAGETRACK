package com.ragetrack.app.ui.screens

import android.graphics.Bitmap
import android.graphics.Paint
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptor
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.JointType
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.android.gms.maps.model.MapStyleOptions
import com.google.android.gms.maps.model.RoundCap
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.rememberCameraPositionState
import com.ragetrack.app.data.CornerMarker
import com.ragetrack.app.ui.theme.*
import com.ragetrack.app.viewmodel.MainViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

@Composable
fun SummaryScreen(
    viewModel: MainViewModel,
    onBackClick: () -> Unit,
    onViewLeaderboard: (trackPlaceId: String, trackName: String) -> Unit
) {
    val ride by viewModel.lastCompletedRide.collectAsState()

    RtScreen {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(16.dp)
                .verticalScroll(rememberScrollState())
        ) {
            RtHeader(
                title = "RIDE SUMMARY",
                actionLabel = "DONE",
                onAction = {
                    viewModel.clearLastRide()
                    onBackClick()
                }
            )

            Spacer(modifier = Modifier.height(16.dp))

            ride?.let { session ->
                val dateStr = SimpleDateFormat(
                    "dd MMM yyyy, HH:mm", Locale.getDefault()
                ).format(Date(session.startTime)).uppercase()
                Text(
                    text = dateStr,
                    fontSize = 13.sp,
                    fontFamily = RtMono,
                    letterSpacing = 1.sp,
                    color = RtMuted
                )

                if (session.trackName.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = RtRedBright,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = session.trackName,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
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
                        color = RtRedBright,
                        fraction = session.maxLeanLeft / 60f,
                        alignEnd = false,
                        arrow = "←"
                    )
                    LeanCard(
                        modifier = Modifier.weight(1f),
                        label = "MAX RIGHT",
                        value = "${session.maxLeanRight.toInt()}°",
                        color = RtRedBright,
                        fraction = session.maxLeanRight / 60f,
                        alignEnd = true,
                        arrow = "→"
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Stats
                SummaryStatRow("Duration", formatDuration(session.durationSeconds))
                SummaryStatRow("Distance", "${"%.1f".format(session.distanceMeters / 1000)} km")
                SummaryStatRow("Avg Speed", "${"%.1f".format(session.avgSpeedKmh)} km/h")
                SummaryStatRow("Max Speed", "${"%.1f".format(session.maxSpeedKmh)} km/h")
                SummaryStatRow("Corners", "${session.cornerCount}", valueColor = RtRedBright)

                // Share + view leaderboard — only when a track was selected
                if (session.trackPlaceId.isNotBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    RtCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Share to leaderboard",
                                    color = RagetrackWhite,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "Show this ride on the track leaderboard",
                                    color = RtMuted,
                                    fontSize = 12.sp
                                )
                            }
                            Switch(
                                checked = session.isSharedToLeaderboard,
                                onCheckedChange = { checked ->
                                    viewModel.toggleRideShare(session.id, checked)
                                },
                                colors = rtSwitchColors()
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedButton(
                        onClick = { onViewLeaderboard(session.trackPlaceId, session.trackName) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        border = BorderStroke(1.dp, RtRedBright),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = RtRedBright),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(
                            "VIEW LEADERBOARD",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            letterSpacing = 2.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Map card: full route + numbered corner pins + start/finish badges
                RtCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(RtRedBright)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "TRACK LAYOUT & GPS",
                                fontSize = 12.sp,
                                fontFamily = RtMono,
                                letterSpacing = 1.sp,
                                color = RagetrackWhite
                            )
                        }
                        Text(
                            text = "${session.cornerMarkers.size} corner markers",
                            fontSize = 11.sp,
                            fontFamily = RtMono,
                            color = RtMuted,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFF0A0A0D))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }

                    RideRouteMap(
                        routePoints = session.routePoints,
                        corners = session.cornerMarkers,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 10.dp, end = 10.dp, bottom = 10.dp)
                            .height(270.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
            } ?: run {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 80.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No ride data available",
                        color = RtMuted
                    )
                }
            }
        }
    }
}

private const val DARK_MAP_STYLE = """
[
 {"elementType":"geometry","stylers":[{"color":"#12131a"}]},
 {"elementType":"labels.icon","stylers":[{"visibility":"off"}]},
 {"elementType":"labels.text.fill","stylers":[{"color":"#7d8290"}]},
 {"elementType":"labels.text.stroke","stylers":[{"color":"#12131a"}]},
 {"featureType":"administrative","elementType":"geometry","stylers":[{"color":"#2a2c36"}]},
 {"featureType":"poi","stylers":[{"visibility":"off"}]},
 {"featureType":"transit","stylers":[{"visibility":"off"}]},
 {"featureType":"landscape","elementType":"geometry","stylers":[{"color":"#14151d"}]},
 {"featureType":"road","elementType":"geometry","stylers":[{"color":"#262836"}]},
 {"featureType":"road","elementType":"geometry.stroke","stylers":[{"color":"#12131a"}]},
 {"featureType":"road.highway","elementType":"geometry","stylers":[{"color":"#33364a"}]},
 {"featureType":"water","elementType":"geometry","stylers":[{"color":"#090a0f"}]}
]
"""

private enum class PinKind { START, FINISH, CORNER }

private class RouteIcons(
    val start: BitmapDescriptor,
    val finish: BitmapDescriptor,
    val corners: List<BitmapDescriptor>
)

/**
 * Premium round badge marker with a soft shadow and a small pointer tail.
 * START = emerald badge with a play arrow, FINISH = gold-ringed checkered badge,
 * CORNER = red badge with the corner number.
 */
private fun buildPinBitmap(density: Float, sizeDp: Float, kind: PinKind, label: String = ""): Bitmap {
    val d = sizeDp * density
    val pad = 6f * density
    val tail = d * 0.26f
    val w = (d + pad * 2).toInt()
    val h = (pad + d + tail).toInt() + 1
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = android.graphics.Canvas(bmp)
    val cx = w / 2f
    val cy = pad + d / 2f
    val r = d / 2f
    val ring = if (kind == PinKind.CORNER) 2f * density else 3f * density
    val p = Paint(Paint.ANTI_ALIAS_FLAG)

    // ring colours
    val ringTop: Int
    val ringBottom: Int
    if (kind == PinKind.FINISH) {
        ringTop = 0xFFF7E2A0.toInt(); ringBottom = 0xFFB8902F.toInt()
    } else {
        ringTop = 0xFFFFFFFF.toInt(); ringBottom = 0xFFD9DCE3.toInt()
    }

    // pointer tail (same colour as ring so it blends in)
    val tailPath = android.graphics.Path().apply {
        moveTo(cx - d * 0.17f, cy + r * 0.80f)
        lineTo(cx + d * 0.17f, cy + r * 0.80f)
        lineTo(cx, pad + d + tail)
        close()
    }

    // shadow + ring + tail
    p.style = Paint.Style.FILL
    p.shader = android.graphics.LinearGradient(0f, pad, 0f, pad + d + tail, ringTop, ringBottom, android.graphics.Shader.TileMode.CLAMP)
    p.setShadowLayer(4f * density, 0f, 2f * density, 0x99000000.toInt())
    c.drawCircle(cx, cy, r, p)
    c.drawPath(tailPath, p)
    p.clearShadowLayer()
    p.shader = null

    // inner disc
    val ir = r - ring
    val clip = android.graphics.Path().apply { addCircle(cx, cy, ir, android.graphics.Path.Direction.CW) }

    when (kind) {
        PinKind.START -> {
            p.shader = android.graphics.LinearGradient(0f, cy - ir, 0f, cy + ir, 0xFF3DE08A.toInt(), 0xFF0B8F46.toInt(), android.graphics.Shader.TileMode.CLAMP)
            c.drawCircle(cx, cy, ir, p)
            p.shader = null
            // play arrow
            p.color = 0xFFFFFFFF.toInt()
            val t = android.graphics.Path().apply {
                moveTo(cx - ir * 0.28f, cy - ir * 0.46f)
                lineTo(cx + ir * 0.52f, cy)
                lineTo(cx - ir * 0.28f, cy + ir * 0.46f)
                close()
            }
            c.drawPath(t, p)
        }
        PinKind.FINISH -> {
            c.save()
            c.clipPath(clip)
            val n = 6
            val cell = (ir * 2f) / n
            val left = cx - ir
            val top = cy - ir
            for (row in 0 until n) {
                for (col in 0 until n) {
                    p.color = if ((row + col) % 2 == 0) 0xFF0D0D10.toInt() else 0xFFF5F5F7.toInt()
                    c.drawRect(left + col * cell, top + row * cell, left + (col + 1) * cell, top + (row + 1) * cell, p)
                }
            }
            c.restore()
            // thin inner dark rim for contrast with the gold ring
            p.style = Paint.Style.STROKE
            p.strokeWidth = 1f * density
            p.color = 0xFF0D0D10.toInt()
            c.drawCircle(cx, cy, ir, p)
            p.style = Paint.Style.FILL
        }
        PinKind.CORNER -> {
            p.shader = android.graphics.LinearGradient(0f, cy - ir, 0f, cy + ir, 0xFFFF6A5E.toInt(), 0xFFC4201A.toInt(), android.graphics.Shader.TileMode.CLAMP)
            c.drawCircle(cx, cy, ir, p)
            p.shader = null
            p.color = 0xFFFFFFFF.toInt()
            p.textAlign = Paint.Align.CENTER
            p.typeface = android.graphics.Typeface.DEFAULT_BOLD
            p.textSize = d * (if (label.length > 1) 0.46f else 0.56f)
            val fm = p.fontMetrics
            c.drawText(label, cx, cy - (fm.ascent + fm.descent) / 2f, p)
        }
    }
    return bmp
}

/** Shared by SummaryScreen and HistoryDetailScreen. */
@Composable
fun RideRouteMap(
    routePoints: List<Double>,
    corners: List<CornerMarker>,
    modifier: Modifier = Modifier
) {
    val path = remember(routePoints) {
        val out = ArrayList<LatLng>()
        var i = 0
        while (i + 1 < routePoints.size) {
            out.add(LatLng(routePoints[i], routePoints[i + 1]))
            i += 2
        }
        out
    }

    if (path.isEmpty() && corners.isEmpty()) {
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF14151D)),
            contentAlignment = Alignment.Center
        ) {
            Text("No GPS data recorded for this ride", color = RtMuted, fontSize = 13.sp)
        }
        return
    }

    val density = LocalContext.current.resources.displayMetrics.density
    val cameraPositionState = rememberCameraPositionState()
    var mapLoaded by remember { mutableStateOf(false) }

    // Icons can only be created after the map SDK has initialised
    val icons: RouteIcons? = remember(mapLoaded, corners.size) {
        if (!mapLoaded) null
        else try {
            RouteIcons(
                start = BitmapDescriptorFactory.fromBitmap(buildPinBitmap(density, 44f, PinKind.START)),
                finish = BitmapDescriptorFactory.fromBitmap(buildPinBitmap(density, 44f, PinKind.FINISH)),
                corners = corners.indices.map {
                    BitmapDescriptorFactory.fromBitmap(
                        buildPinBitmap(density, 28f, PinKind.CORNER, (it + 1).toString())
                    )
                }
            )
        } catch (e: Exception) {
            null
        }
    }

    val mapProperties = remember {
        MapProperties(mapStyleOptions = MapStyleOptions(DARK_MAP_STYLE))
    }
    val uiSettings = remember {
        MapUiSettings(
            zoomControlsEnabled = false,
            mapToolbarEnabled = false,
            myLocationButtonEnabled = false
        )
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, RtBorder, RoundedCornerShape(16.dp))
    ) {
        GoogleMap(
            modifier = Modifier.fillMaxSize(),
            cameraPositionState = cameraPositionState,
            properties = mapProperties,
            uiSettings = uiSettings,
            onMapLoaded = {
                try {
                    val all = path + corners.map { LatLng(it.latitude, it.longitude) }
                    if (all.size == 1) {
                        cameraPositionState.move(CameraUpdateFactory.newLatLngZoom(all[0], 16f))
                    } else if (all.size > 1) {
                        val b = LatLngBounds.builder()
                        all.forEach { b.include(it) }
                        cameraPositionState.move(CameraUpdateFactory.newLatLngBounds(b.build(), 110))
                        if (cameraPositionState.position.zoom > 17f) {
                            cameraPositionState.move(CameraUpdateFactory.zoomTo(17f))
                        }
                    }
                } catch (e: Exception) {
                    // map too small or bounds invalid: keep default camera
                }
                mapLoaded = true
            }
        ) {
            // Route: soft glow -> white casing -> red core
            if (path.size >= 2) {
                Polyline(
                    points = path, color = Color(0x33FF3B30), width = 28f,
                    jointType = JointType.ROUND, startCap = RoundCap(), endCap = RoundCap(), zIndex = 0f
                )
                Polyline(
                    points = path, color = Color(0xF2FFFFFF), width = 14f,
                    jointType = JointType.ROUND, startCap = RoundCap(), endCap = RoundCap(), zIndex = 1f
                )
                Polyline(
                    points = path, color = Color(0xFFFF3B30), width = 8f,
                    jointType = JointType.ROUND, startCap = RoundCap(), endCap = RoundCap(), zIndex = 2f
                )
            }

            if (mapLoaded) {
                corners.forEachIndexed { index, m ->
                    val custom = icons?.corners?.getOrNull(index)
                    Marker(
                        state = MarkerState(position = LatLng(m.latitude, m.longitude)),
                        title = "Corner ${index + 1}",
                        snippet = "${m.leanAngle.toInt()}° lean",
                        icon = custom ?: BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED),
                        anchor = Offset(0.5f, 1f),
                        zIndex = 3f
                    )
                }

                if (path.size >= 2) {
                    Marker(
                        state = MarkerState(position = path.first()),
                        title = "Start",
                        icon = icons?.start ?: BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_GREEN),
                        anchor = Offset(0.5f, 1f),
                        zIndex = 4f
                    )
                    Marker(
                        state = MarkerState(position = path.last()),
                        title = "Finish",
                        icon = icons?.finish ?: BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_ORANGE),
                        anchor = Offset(0.5f, 1f),
                        zIndex = 5f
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
    color: Color,
    fraction: Float = 0f,
    alignEnd: Boolean = false,
    arrow: String = ""
) {
    RtCard(modifier = modifier) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = label, fontSize = 11.sp, letterSpacing = 1.sp, color = RtMuted)
                Text(text = arrow, fontSize = 14.sp, color = color)
            }
            Text(
                text = value,
                fontSize = 40.sp,
                fontWeight = FontWeight.Black,
                fontStyle = FontStyle.Italic,
                color = color
            )
            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(RtBorder)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction.coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .align(if (alignEnd) Alignment.CenterEnd else Alignment.CenterStart)
                        .clip(RoundedCornerShape(3.dp))
                        .background(color)
                )
            }
        }
    }
}

@Composable
fun SummaryStatRow(
    label: String,
    value: String,
    valueColor: Color = RagetrackWhite
) {
    RtCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = label, color = RtMuted, fontSize = 15.sp)
            Text(
                text = value,
                color = valueColor,
                fontSize = 16.sp,
                fontFamily = RtMono,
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