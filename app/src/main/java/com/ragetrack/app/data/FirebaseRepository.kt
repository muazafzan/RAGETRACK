package com.ragetrack.app.data

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

class FirebaseRepository {

    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()

    // Get current logged-in user ID
    fun getCurrentUserId(): String? = auth.currentUser?.uid

    // Check if user is logged in
    fun isLoggedIn(): Boolean = auth.currentUser != null

    // Login with email and password
    suspend fun login(email: String, password: String): Result<Unit> {
        return try {
            auth.signInWithEmailAndPassword(email, password).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // Register new user with email and password
    suspend fun register(email: String, password: String): Result<Unit> {
        return try {
            auth.createUserWithEmailAndPassword(email, password).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // Sign out
    fun logout() {
        auth.signOut()
    }

    // Save a completed ride session to Firestore
    suspend fun saveRide(ride: RideSession): Result<Unit> {
        val userId = getCurrentUserId() ?: return Result.failure(Exception("Not logged in"))
        return try {
            val rideMap = mapOf(
                "id"               to ride.id,
                "userId"           to userId,
                "startTime"        to ride.startTime,
                "endTime"          to ride.endTime,
                "durationSeconds"  to ride.durationSeconds,
                "distanceMeters"   to ride.distanceMeters,
                "avgSpeedKmh"      to ride.avgSpeedKmh,
                "maxSpeedKmh"      to ride.maxSpeedKmh,
                "maxLeanLeft"      to ride.maxLeanLeft,
                "maxLeanRight"     to ride.maxLeanRight,
                "cornerCount"      to ride.cornerCount,
                "cornerMarkers"    to ride.cornerMarkers.map { corner ->
                    mapOf(
                        "latitude"   to corner.latitude,
                        "longitude"  to corner.longitude,
                        "leanAngle"  to corner.leanAngle,
                        "timestamp"  to corner.timestamp
                    )
                }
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

    // Load all rides for the current user from Firestore
    suspend fun getRides(): Result<List<RideSession>> {
        val userId = getCurrentUserId() ?: return Result.failure(Exception("Not logged in"))
        return try {
            val snapshot = db.collection("users")
                .document(userId)
                .collection("rides")
                .orderBy("startTime", com.google.firebase.firestore.Query.Direction.DESCENDING)
                .get()
                .await()

            val rides = snapshot.documents.mapNotNull { doc ->
                try {
                    val cornersRaw = doc.get("cornerMarkers") as? List<Map<String, Any>> ?: emptyList()
                    val corners = cornersRaw.map { c ->
                        CornerMarker(
                            latitude   = (c["latitude"]  as? Double) ?: 0.0,
                            longitude  = (c["longitude"] as? Double) ?: 0.0,
                            leanAngle  = ((c["leanAngle"] as? Double) ?: 0.0).toFloat(),
                            timestamp  = (c["timestamp"] as? Long) ?: 0L
                        )
                    }
                    RideSession(
                        id              = doc.getString("id") ?: "",
                        userId          = userId,
                        startTime       = doc.getLong("startTime") ?: 0L,
                        endTime         = doc.getLong("endTime") ?: 0L,
                        durationSeconds = doc.getLong("durationSeconds") ?: 0L,
                        distanceMeters  = doc.getDouble("distanceMeters") ?: 0.0,
                        avgSpeedKmh     = (doc.getDouble("avgSpeedKmh") ?: 0.0).toFloat(),
                        maxSpeedKmh     = (doc.getDouble("maxSpeedKmh") ?: 0.0).toFloat(),
                        maxLeanLeft     = (doc.getDouble("maxLeanLeft") ?: 0.0).toFloat(),
                        maxLeanRight    = (doc.getDouble("maxLeanRight") ?: 0.0).toFloat(),
                        cornerCount     = (doc.getLong("cornerCount") ?: 0L).toInt(),
                        cornerMarkers   = corners
                    )
                } catch (e: Exception) {
                    null
                }
            }
            Result.success(rides)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}