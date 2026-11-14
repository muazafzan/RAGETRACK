package com.ragetrack.app.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await

class FirebaseRepository {

    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()

    fun getCurrentUserId(): String? = auth.currentUser?.uid

    fun isLoggedIn(): Boolean = auth.currentUser != null

    fun getCurrentDisplayName(): String {
        val user = auth.currentUser
        val name = user?.displayName
        if (!name.isNullOrBlank()) return name
        val email = user?.email ?: return "Unknown Racer"
        return email.substringBefore("@")
    }

    suspend fun login(email: String, password: String): Result<Unit> {
        return try {
            auth.signInWithEmailAndPassword(email, password).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun register(email: String, password: String, displayName: String): Result<Unit> {
        return try {
            auth.createUserWithEmailAndPassword(email, password).await()
            val profileUpdate = UserProfileChangeRequest.Builder()
                .setDisplayName(displayName)
                .build()
            auth.currentUser?.updateProfile(profileUpdate)?.await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun logout() {
        auth.signOut()
    }

    suspend fun saveRide(ride: RideSession): Result<Unit> {
        val userId = getCurrentUserId() ?: return Result.failure(Exception("Not logged in"))
        return try {
            val rideMap = mapOf(
                "id"                     to ride.id,
                "userId"                 to userId,
                "startTime"              to ride.startTime,
                "endTime"                to ride.endTime,
                "durationSeconds"        to ride.durationSeconds,
                "distanceMeters"         to ride.distanceMeters,
                "avgSpeedKmh"            to ride.avgSpeedKmh,
                "maxSpeedKmh"            to ride.maxSpeedKmh,
                "maxLeanLeft"            to ride.maxLeanLeft,
                "maxLeanRight"           to ride.maxLeanRight,
                "cornerCount"            to ride.cornerCount,
                "cornerMarkers"          to ride.cornerMarkers.map { corner ->
                    mapOf(
                        "latitude"   to corner.latitude,
                        "longitude"  to corner.longitude,
                        "leanAngle"  to corner.leanAngle,
                        "timestamp"  to corner.timestamp
                    )
                },
                "trackPlaceId"           to ride.trackPlaceId,
                "trackName"              to ride.trackName,
                "racerName"              to ride.racerName,
                "isSharedToLeaderboard"  to ride.isSharedToLeaderboard,
                "routePoints"            to ride.routePoints
            )
            db.collection("users")
                .document(userId)
                .collection("rides")
                .document(ride.id)
                .set(rideMap)
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // Converts one Firestore ride document into a full RideSession
    // (stats + corner markers + full route) — used by history AND leaderboard.
    private fun docToRide(doc: DocumentSnapshot, fallbackUserId: String): RideSession {
        val cornersRaw = doc.get("cornerMarkers") as? List<*> ?: emptyList<Any>()
        val corners = cornersRaw.mapNotNull { item ->
            val c = item as? Map<*, *> ?: return@mapNotNull null
            CornerMarker(
                latitude   = (c["latitude"]  as? Number)?.toDouble() ?: 0.0,
                longitude  = (c["longitude"] as? Number)?.toDouble() ?: 0.0,
                leanAngle  = (c["leanAngle"] as? Number)?.toFloat() ?: 0f,
                timestamp  = (c["timestamp"] as? Number)?.toLong() ?: 0L
            )
        }
        val routeRaw = doc.get("routePoints") as? List<*> ?: emptyList<Any>()
        val route = routeRaw.mapNotNull { (it as? Number)?.toDouble() }
        return RideSession(
            id                     = doc.getString("id") ?: "",
            userId                 = doc.getString("userId") ?: fallbackUserId,
            startTime              = doc.getLong("startTime") ?: 0L,
            endTime                = doc.getLong("endTime") ?: 0L,
            durationSeconds        = doc.getLong("durationSeconds") ?: 0L,
            distanceMeters         = doc.getDouble("distanceMeters") ?: 0.0,
            avgSpeedKmh            = (doc.getDouble("avgSpeedKmh") ?: 0.0).toFloat(),
            maxSpeedKmh            = (doc.getDouble("maxSpeedKmh") ?: 0.0).toFloat(),
            maxLeanLeft            = (doc.getDouble("maxLeanLeft") ?: 0.0).toFloat(),
            maxLeanRight           = (doc.getDouble("maxLeanRight") ?: 0.0).toFloat(),
            cornerCount            = (doc.getLong("cornerCount") ?: 0L).toInt(),
            cornerMarkers          = corners,
            trackPlaceId           = doc.getString("trackPlaceId") ?: "",
            trackName              = doc.getString("trackName") ?: "",
            racerName              = doc.getString("racerName") ?: "",
            isSharedToLeaderboard  = doc.getBoolean("isSharedToLeaderboard") ?: false,
            routePoints            = route
        )
    }

    suspend fun getRides(): Result<List<RideSession>> {
        val userId = getCurrentUserId() ?: return Result.failure(Exception("Not logged in"))
        return try {
            val snapshot = db.collection("users")
                .document(userId)
                .collection("rides")
                .orderBy("startTime", Query.Direction.DESCENDING)
                .get()
                .await()

            val rides = snapshot.documents.mapNotNull { doc ->
                try {
                    docToRide(doc, userId)
                } catch (e: Exception) {
                    null
                }
            }
            Result.success(rides)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateRideSharedStatus(rideId: String, isShared: Boolean): Result<Unit> {
        val userId = getCurrentUserId() ?: return Result.failure(Exception("Not logged in"))
        return try {
            db.collection("users")
                .document(userId)
                .collection("rides")
                .document(rideId)
                .update("isSharedToLeaderboard", isShared)
                .await()
            android.util.Log.d("RAGETRACK_DEBUG", "Share toggle SUCCESS for ride $rideId -> $isShared")
            Result.success(Unit)
        } catch (e: Exception) {
            android.util.Log.e("RAGETRACK_DEBUG", "Share toggle FAILED: ${e.message}", e)
            Result.failure(e)
        }
    }

    // Permanently deletes one ride (also removes it from the leaderboard)
    suspend fun deleteRide(rideId: String): Result<Unit> {
        val userId = getCurrentUserId() ?: return Result.failure(Exception("Not logged in"))
        return try {
            db.collection("users")
                .document(userId)
                .collection("rides")
                .document(rideId)
                .delete()
                .await()
            android.util.Log.d("RAGETRACK_DEBUG", "Delete SUCCESS for ride $rideId")
            Result.success(Unit)
        } catch (e: Exception) {
            android.util.Log.e("RAGETRACK_DEBUG", "Delete FAILED: ${e.message}", e)
            Result.failure(e)
        }
    }

    // Leaderboard now loads the FULL ride (route, corners, speeds, lean)
    // so tapping a rider can show the complete ride detail.
    suspend fun getLeaderboard(trackPlaceId: String): Result<List<RideSession>> {
        return try {
            val snapshot = db.collectionGroup("rides")
                .whereEqualTo("trackPlaceId", trackPlaceId)
                .whereEqualTo("isSharedToLeaderboard", true)
                .orderBy("durationSeconds", Query.Direction.ASCENDING)
                .limit(50)
                .get()
                .await()

            android.util.Log.d("RAGETRACK_DEBUG", "Leaderboard query for $trackPlaceId returned ${snapshot.size()} docs")

            val rides = snapshot.documents.mapNotNull { doc ->
                try {
                    docToRide(doc, "")
                } catch (e: Exception) {
                    null
                }
            }
            Result.success(rides)
        } catch (e: Exception) {
            android.util.Log.e("RAGETRACK_DEBUG", "Leaderboard query FAILED: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun getAllTracks(): Result<List<Track>> {
        return try {
            val snapshot = db.collection("tracks").get().await()
            val tracks = snapshot.documents.map { doc ->
                Track(
                    id = doc.id,
                    name = doc.getString("name") ?: "",
                    state = doc.getString("state") ?: ""
                )
            }
            Result.success(tracks)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun seedDefaultTracksIfEmpty() {
        try {
            val snapshot = db.collection("tracks").get().await()
            if (snapshot.isEmpty) {
                val defaultTracks = listOf(
                    "Selangor" to "Sepang International Circuit",
                    "Selangor" to "Sepang North Circuit",
                    "Selangor" to "Sepang South Circuit",
                    "Selangor" to "Sepang Kart Circuit",
                    "Selangor" to "Horizon Beranang Circuit",
                    "Selangor" to "Kuala Selangor Racing Circuit",
                    "Selangor" to "Speedway PLUS Circuit",
                    "Selangor" to "LYL International Karting Circuit",
                    "Selangor" to "City Karting",
                    "Selangor" to "APDCREW Circuit",
                    "Selangor" to "Aylezo Speedway",
                    "Selangor" to "RUD International Circuit",
                    "Selangor" to "K1 Karting",
                    "Selangor" to "Shah Alam Circuit",
                    "Johor" to "Pasir Gudang Circuit / Johor Circuit",
                    "Johor" to "Tangkak Racing Circuit",
                    "Johor" to "Medini Iskandar Circuit",
                    "Johor" to "PG Karting Circuit",
                    "Johor" to "Medini Motocross Track",
                    "Melaka" to "Melaka International Motorsport Circuit (MIMC)",
                    "Melaka" to "Jasin Racing Circuit",
                    "Negeri Sembilan" to "Dataran Seri Jempol Circuit",
                    "Negeri Sembilan" to "Jempol Racing Circuit",
                    "Negeri Sembilan" to "Seremban Karting Circuit",
                    "Pahang" to "Temerloh Racing Circuit",
                    "Pahang" to "Jengka Motorsport Circuit",
                    "Perak" to "Dato' Sagor Circuit",
                    "Perak" to "Gopeng Motor Speedway",
                    "Perak" to "Teluk Intan Circuit",
                    "Perak" to "Taiping Racing Circuit",
                    "Penang" to "Batu Kawan Circuit",
                    "Penang" to "Stadium Negeri Pulau Pinang Circuit",
                    "Kedah" to "Morac Adventure Track",
                    "Kedah" to "UUM Kart Circuit",
                    "Perlis" to "UniMAP Racing Circuit",
                    "Terengganu" to "Litar Permotoran Terengganu",
                    "Terengganu" to "Gong Badak Circuit",
                    "Kelantan" to "Kelantan Motorsports Circuit",
                    "Sabah" to "Kota Kinabalu Motorsports Circuit",
                    "Sabah" to "Sabah Motocross Circuit",
                    "Sarawak" to "Permyjaya Race Track",
                    "Sarawak" to "Petra Jaya Motorsports Circuit",
                    "Sarawak" to "Miri Motorsports Circuit",
                    "Kuala Lumpur" to "Kuala Lumpur Street Circuit",
                    "Putrajaya" to "Putrajaya Street Circuit",
                    "Labuan" to "Labuan Motorsports Circuit"
                )
                defaultTracks.forEach { (state, trackName) ->
                    db.collection("tracks").add(
                        mapOf("name" to trackName, "state" to state)
                    ).await()
                }
            }
        } catch (e: Exception) {
            // Silently ignore — worst case, track list stays empty and user can add manually
        }
    }
}