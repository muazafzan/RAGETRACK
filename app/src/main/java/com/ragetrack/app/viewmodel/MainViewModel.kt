package com.ragetrack.app.viewmodel

import android.app.Application
import android.location.Location
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.ragetrack.app.ble.BleManager
import com.ragetrack.app.ble.SensorData
import com.ragetrack.app.data.CornerMarker
import com.ragetrack.app.data.FirebaseRepository
import com.ragetrack.app.data.GpsPoint
import com.ragetrack.app.data.RideSession
import com.ragetrack.app.data.Track
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.ceil

class MainViewModel(application: Application) : AndroidViewModel(application) {

    val bleManager = BleManager(application)
    val isConnected: StateFlow<Boolean> = bleManager.isConnected
    val sensorData: StateFlow<SensorData> = bleManager.sensorData
    val calibrationOffset: StateFlow<Float> = bleManager.calibrationOffset

    private val repository = FirebaseRepository()

    private val _isLoggedIn = MutableStateFlow(repository.isLoggedIn())
    val isLoggedIn: StateFlow<Boolean> = _isLoggedIn

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording

    private val _recordingDuration = MutableStateFlow(0L)
    val recordingDuration: StateFlow<Long> = _recordingDuration

    private val _currentSpeed = MutableStateFlow(0f)
    val currentSpeed: StateFlow<Float> = _currentSpeed

    private val _currentLocation = MutableStateFlow<Location?>(null)
    val currentLocation: StateFlow<Location?> = _currentLocation

    private val _maxLeanLeft = MutableStateFlow(0f)
    val maxLeanLeft: StateFlow<Float> = _maxLeanLeft

    private val _maxLeanRight = MutableStateFlow(0f)
    val maxLeanRight: StateFlow<Float> = _maxLeanRight

    private val _cornerCount = MutableStateFlow(0)
    val cornerCount: StateFlow<Int> = _cornerCount

    private val _rideHistory = MutableStateFlow<List<RideSession>>(emptyList())
    val rideHistory: StateFlow<List<RideSession>> = _rideHistory

    private val _lastCompletedRide = MutableStateFlow<RideSession?>(null)
    val lastCompletedRide: StateFlow<RideSession?> = _lastCompletedRide

    private val _selectedTrackPlaceId = MutableStateFlow("")
    val selectedTrackPlaceId: StateFlow<String> = _selectedTrackPlaceId

    private val _selectedTrackName = MutableStateFlow("")
    val selectedTrackName: StateFlow<String> = _selectedTrackName

    private val _leaderboard = MutableStateFlow<List<RideSession>>(emptyList())
    val leaderboard: StateFlow<List<RideSession>> = _leaderboard

    private val _allTracks = MutableStateFlow<List<Track>>(emptyList())
    val allTracks: StateFlow<List<Track>> = _allTracks

    private var sessionStartTime = 0L
    private var lastLocation: Location? = null
    private var totalDistance = 0.0
    private var speedSamples = mutableListOf<Float>()
    private var gpsPoints = mutableListOf<GpsPoint>()
    private var cornerMarkers = mutableListOf<CornerMarker>()

    // ---- Corner detection settings ----
    // A corner STARTS when lean goes above ENTER, and ENDS when it drops below EXIT.
    // Lower numbers = more sensitive (records smaller corners).
    private val cornerEnterThreshold = 15.0f
    private val cornerExitThreshold = 10.0f

    private var inCorner = false
    private var cornerStartTime = 0L
    private var cornerGpsPoints = mutableListOf<GpsPoint>()
    private var peakCornerLean = 0.0f

    init {
        // Check lean on EVERY sensor reading (about 5 times per second),
        // instead of waiting for the slower GPS update.
        viewModelScope.launch {
            sensorData.collect { data ->
                if (_isRecording.value) {
                    onLeanSample(data.leanAngleSigned)
                }
            }
        }
    }

    fun login(email: String, password: String) {
        viewModelScope.launch {
            _authError.value = null
            val result = repository.login(email, password)
            if (result.isSuccess) {
                _isLoggedIn.value = true
            } else {
                _authError.value = result.exceptionOrNull()?.message ?: "Login failed"
            }
        }
    }

    fun register(email: String, password: String, displayName: String) {
        viewModelScope.launch {
            _authError.value = null
            val result = repository.register(email, password, displayName)
            if (result.isSuccess) {
                _isLoggedIn.value = true
            } else {
                _authError.value = result.exceptionOrNull()?.message ?: "Registration failed"
            }
        }
    }

    fun logout() {
        repository.logout()
        _isLoggedIn.value = false
    }

    fun startBleScan() = bleManager.startScan()
    fun stopBleScan() = bleManager.stopScan()
    fun disconnectBle() = bleManager.disconnect()

    // Take the current lean angle as the new zero. Blocked during a ride so a ride's angles stay consistent.
    fun calibrate() {
        if (_isRecording.value) return
        bleManager.calibrate()
    }

    fun resetCalibration() {
        if (_isRecording.value) return
        bleManager.resetCalibration()
    }

    fun setSelectedTrack(placeId: String, name: String) {
        _selectedTrackPlaceId.value = placeId
        _selectedTrackName.value = name
    }

    fun loadTracks() {
        viewModelScope.launch {
            repository.seedDefaultTracksIfEmpty()
            val result = repository.getAllTracks()
            if (result.isSuccess) {
                _allTracks.value = result.getOrNull() ?: emptyList()
            }
        }
    }

    fun startRecording() {
        if (!isConnected.value) return
        _isRecording.value = true
        sessionStartTime = System.currentTimeMillis()
        totalDistance = 0.0
        lastLocation = null
        speedSamples.clear()
        gpsPoints.clear()
        cornerMarkers.clear()
        cornerGpsPoints.clear()
        _maxLeanLeft.value = 0f
        _maxLeanRight.value = 0f
        _cornerCount.value = 0
        inCorner = false
        peakCornerLean = 0.0f
        bleManager.sendCommand("START_RECORDING")
    }

    fun stopRecording() {
        if (!_isRecording.value) return
        // If a corner is still in progress when the ride stops, save it too
        if (inCorner) closeCorner()
        _isRecording.value = false
        bleManager.sendCommand("STOP_RECORDING")
        finalizeSession()
    }

    fun clearLastRide() {
        _lastCompletedRide.value = null
    }

    // GPS updates: speed, distance and route only
    fun onLocationUpdate(location: Location) {
        _currentLocation.value = location
        _currentSpeed.value = location.speed * 3.6f

        if (_isRecording.value) {
            lastLocation?.let { last ->
                totalDistance += last.distanceTo(location).toDouble()
            }
            lastLocation = location
            speedSamples.add(location.speed * 3.6f)

            gpsPoints.add(
                GpsPoint(
                    latitude  = location.latitude,
                    longitude = location.longitude,
                    timestamp = System.currentTimeMillis()
                )
            )
        }
    }

    // Called for every lean reading while recording
    private fun onLeanSample(lean: Float) {
        // Max lean tracking
        if (lean > 0 && lean > _maxLeanLeft.value) {
            _maxLeanLeft.value = lean
        }
        if (lean < 0 && Math.abs(lean) > _maxLeanRight.value) {
            _maxLeanRight.value = Math.abs(lean)
        }

        val leanAngle = Math.abs(lean)

        if (!inCorner && leanAngle >= cornerEnterThreshold) {
            // Corner starts
            inCorner = true
            cornerStartTime = System.currentTimeMillis()
            cornerGpsPoints.clear()
            peakCornerLean = leanAngle
            addCornerPoint()

        } else if (inCorner && leanAngle >= cornerExitThreshold) {
            // Still in the corner
            if (leanAngle > peakCornerLean) peakCornerLean = leanAngle
            addCornerPoint()

        } else if (inCorner && leanAngle < cornerExitThreshold) {
            // Corner ended
            closeCorner()
        }
    }

    // Remember where the bike is during this corner (latest known GPS position)
    private fun addCornerPoint() {
        val loc = _currentLocation.value ?: return
        cornerGpsPoints.add(
            GpsPoint(
                latitude  = loc.latitude,
                longitude = loc.longitude,
                timestamp = System.currentTimeMillis()
            )
        )
    }

    // Finish the current corner and save its marker (at the middle of the corner)
    private fun closeCorner() {
        inCorner = false

        if (cornerGpsPoints.isNotEmpty()) {
            val midPoint = cornerGpsPoints[cornerGpsPoints.size / 2]
            val marker = CornerMarker(
                latitude  = midPoint.latitude,
                longitude = midPoint.longitude,
                leanAngle = peakCornerLean,
                timestamp = cornerStartTime
            )
            cornerMarkers.add(marker)
            _cornerCount.value = cornerMarkers.size
        }

        cornerGpsPoints.clear()
        peakCornerLean = 0.0f
    }

    // Turn the recorded GPS points into a compact flat list: lat, lng, lat, lng, ...
    // Very long rides are thinned out so the saved data stays small.
    private fun buildRoutePoints(): List<Double> {
        if (gpsPoints.isEmpty()) return emptyList()
        val maxPoints = 1500
        val step = if (gpsPoints.size > maxPoints) {
            ceil(gpsPoints.size / maxPoints.toDouble()).toInt()
        } else {
            1
        }
        val out = ArrayList<Double>()
        gpsPoints.forEachIndexed { index, p ->
            if (index % step == 0 || index == gpsPoints.lastIndex) {
                out.add(p.latitude)
                out.add(p.longitude)
            }
        }
        return out
    }

    private fun finalizeSession() {
        val endTime = System.currentTimeMillis()
        val durationSeconds = (endTime - sessionStartTime) / 1000L
        val avgSpeed = if (speedSamples.isNotEmpty()) speedSamples.average().toFloat() else 0f
        val maxSpeed = speedSamples.maxOrNull() ?: 0f

        val session = RideSession(
            id                     = UUID.randomUUID().toString(),
            userId                 = repository.getCurrentUserId() ?: "",
            startTime              = sessionStartTime,
            endTime                = endTime,
            durationSeconds        = durationSeconds,
            distanceMeters         = totalDistance,
            avgSpeedKmh            = avgSpeed,
            maxSpeedKmh            = maxSpeed,
            maxLeanLeft            = _maxLeanLeft.value,
            maxLeanRight           = _maxLeanRight.value,
            cornerCount            = cornerMarkers.size,
            cornerMarkers          = cornerMarkers.toList(),
            trackPlaceId           = _selectedTrackPlaceId.value,
            trackName              = _selectedTrackName.value,
            racerName              = repository.getCurrentDisplayName(),
            isSharedToLeaderboard  = false,
            routePoints            = buildRoutePoints()
        )

        _lastCompletedRide.value = session

        viewModelScope.launch {
            repository.saveRide(session)
            loadRideHistory()
        }

        _selectedTrackPlaceId.value = ""
        _selectedTrackName.value = ""
    }

    fun loadRideHistory() {
        viewModelScope.launch {
            val result = repository.getRides()
            if (result.isSuccess) {
                _rideHistory.value = result.getOrNull() ?: emptyList()
            }
        }
    }

    fun toggleRideShare(rideId: String, isShared: Boolean) {
        viewModelScope.launch {
            val result = repository.updateRideSharedStatus(rideId, isShared)
            if (result.isSuccess) {
                _rideHistory.value = _rideHistory.value.map { ride ->
                    if (ride.id == rideId) ride.copy(isSharedToLeaderboard = isShared) else ride
                }
                _lastCompletedRide.value = _lastCompletedRide.value?.let { ride ->
                    if (ride.id == rideId) ride.copy(isSharedToLeaderboard = isShared) else ride
                }
                // Un-sharing should also remove it from the leaderboard list on screen
                if (!isShared) {
                    _leaderboard.value = _leaderboard.value.filter { it.id != rideId }
                }
            }
        }
    }

    // Permanently deletes a ride. onFinished(true/false) tells the screen if it worked.
    fun deleteRide(rideId: String, onFinished: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val result = repository.deleteRide(rideId)
            if (result.isSuccess) {
                _rideHistory.value = _rideHistory.value.filter { it.id != rideId }
                // Also remove it from the leaderboard list currently held in the app
                _leaderboard.value = _leaderboard.value.filter { it.id != rideId }
                if (_lastCompletedRide.value?.id == rideId) {
                    _lastCompletedRide.value = null
                }
            }
            onFinished(result.isSuccess)
        }
    }

    fun loadLeaderboard(trackPlaceId: String) {
        viewModelScope.launch {
            val result = repository.getLeaderboard(trackPlaceId)
            if (result.isSuccess) {
                _leaderboard.value = result.getOrNull() ?: emptyList()
            }
        }
    }
}