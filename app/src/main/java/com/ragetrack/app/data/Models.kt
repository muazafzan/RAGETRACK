package com.ragetrack.app.data

// Represents a single GPS coordinate with timestamp
data class GpsPoint(
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val timestamp: Long = 0L
)

// Represents a corner event detected during a ride
data class CornerMarker(
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val leanAngle: Float = 0.0f,
    val timestamp: Long = 0L
)

// Represents a complete ride session
data class RideSession(
    val id: String = "",
    val userId: String = "",
    val startTime: Long = 0L,
    val endTime: Long = 0L,
    val durationSeconds: Long = 0L,
    val distanceMeters: Double = 0.0,
    val avgSpeedKmh: Float = 0.0f,
    val maxSpeedKmh: Float = 0.0f,
    val maxLeanLeft: Float = 0.0f,
    val maxLeanRight: Float = 0.0f,
    val cornerCount: Int = 0,
    val cornerMarkers: List<CornerMarker> = emptyList(),
    val trackPlaceId: String = "",
    val trackName: String = "",
    val racerName: String = "",
    val isSharedToLeaderboard: Boolean = false,
    // The ride's GPS route as a flat list: lat, lng, lat, lng, ...
    val routePoints: List<Double> = emptyList()
)

// Represents a track in our track list (seeded automatically, grouped by state)
data class Track(
    val id: String = "",
    val name: String = "",
    val state: String = ""
)