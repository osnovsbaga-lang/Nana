package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class GameRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Требуется вход через Google для доступа к данным игры.")
    }

    private fun sanitizeName(raw: String?, fallback: String = "Пилот"): String {
        val cleaned = raw.orEmpty().trim().take(30)
        return cleaned.ifBlank { fallback }
    }

    fun observePlayerProfile(userId: String): Flow<PlayerProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Пользователь изменён; отказ в чтении чужого профиля." }
        val docRef = db.collection("players").document(uid)
        val path = docRef.path
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        PlayerProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeRecentRuns(userId: String): Flow<List<GameRun>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Пользователь изменён; отказ в чтении чужих запусков." }
        val path = "players/$uid/runs"
        emitAll(
            db.collection("players").document(uid).collection("runs")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        GameRun::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                        .take(15)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeLeaderboard(): Flow<List<LeaderboardEntry>> = flow {
        val uid = requireUserId()
        val path = "leaderboard"
        emitAll(
            db.collection("leaderboard")
                .whereEqualTo("publicVisible", true)
                .limit(50)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LeaderboardEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                        .sortedWith(
                            compareByDescending<LeaderboardEntry> { it.bestScore }
                                .thenByDescending { it.bestWave }
                        )
                        .take(25)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureProfileExists(userId: String, rawDisplayName: String?): Result<Unit> {
        var docPath = "players/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Пользователь изменён; отказ в создании профиля." }
            val playerRef = db.collection("players").document(uid)
            docPath = playerRef.path
            val snapshot = playerRef.get().await()
            if (!snapshot.exists()) {
                val safeName = sanitizeName(rawDisplayName)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "bestScore" to 0L,
                    "bestWave" to 1L,
                    "totalRuns" to 0L,
                    "stardustBalance" to 0L,
                    "selectedSkinId" to ShipSkinCatalog.Spark.id,
                    "unlockedSkins" to listOf(ShipSkinCatalog.Spark.id),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                playerRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordRun(
        userId: String,
        score: Int,
        wave: Int,
        maxCombo: Int,
        stardustEarned: Int,
        skinId: String
    ): Result<Unit> {
        var currentPath = "players/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Пользователь изменён; отказ в записи результата." }
            val safeScore = score.coerceIn(0, 1_000_000_000).toLong()
            val safeWave = wave.coerceIn(1, 10_000).toLong()
            val safeCombo = maxCombo.coerceIn(1, 1_000).toLong()
            val safeStardust = stardustEarned.coerceIn(0, 10_000_000).toLong()
            val safeSkinId = if (skinId in ShipSkinCatalog.validIds) skinId else ShipSkinCatalog.Spark.id

            val playerRef = db.collection("players").document(uid)
            currentPath = playerRef.path
            val playerSnap = playerRef.get().await()

            val fallbackName = sanitizeName(auth.currentUser?.displayName, "Пилот")
            val existingBestScore = playerSnap.getLong("bestScore") ?: 0L
            val existingBestWave = playerSnap.getLong("bestWave") ?: 1L
            val existingRuns = playerSnap.getLong("totalRuns") ?: 0L
            val existingBalance = playerSnap.getLong("stardustBalance") ?: 0L
            val existingName = sanitizeName(playerSnap.getString("displayName"), fallbackName)

            val newBestScore = maxOf(existingBestScore, safeScore)
            val newBestWave = maxOf(existingBestWave, safeWave)
            val newBalance = (existingBalance + safeStardust).coerceAtMost(100_000_000L)

            if (!playerSnap.exists()) {
                val createPayload = mapOf(
                    "userId" to uid,
                    "displayName" to existingName,
                    "bestScore" to newBestScore,
                    "bestWave" to newBestWave,
                    "totalRuns" to 1L,
                    "stardustBalance" to newBalance,
                    "selectedSkinId" to ShipSkinCatalog.Spark.id,
                    "unlockedSkins" to listOf(ShipSkinCatalog.Spark.id),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                playerRef.set(createPayload).await()
            } else {
                playerRef.update(
                    mapOf(
                        "bestScore" to newBestScore,
                        "bestWave" to newBestWave,
                        "totalRuns" to (existingRuns + 1L).coerceAtMost(1_000_000L),
                        "stardustBalance" to newBalance,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val runRef = playerRef.collection("runs").document()
            currentPath = runRef.path
            runRef.set(
                mapOf(
                    "userId" to uid,
                    "score" to safeScore,
                    "wave" to safeWave,
                    "maxCombo" to safeCombo,
                    "stardustEarned" to safeStardust,
                    "skinId" to safeSkinId,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val lbRef = db.collection("leaderboard").document(uid)
            currentPath = lbRef.path
            val lbSnap = lbRef.get().await()
            val lbName = sanitizeName(existingName, "Пилот")
            if (!lbSnap.exists()) {
                lbRef.set(
                    mapOf(
                        "userId" to uid,
                        "pilotName" to lbName,
                        "bestScore" to newBestScore,
                        "bestWave" to newBestWave,
                        "skinId" to safeSkinId,
                        "publicVisible" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                lbRef.update(
                    mapOf(
                        "pilotName" to lbName,
                        "bestScore" to newBestScore,
                        "bestWave" to newBestWave,
                        "skinId" to safeSkinId,
                        "publicVisible" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }

    suspend fun unlockAndEquipSkin(userId: String, skinId: String, cost: Int): Result<Unit> {
        var currentPath = "players/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Пользователь изменён; отказ в покупке корабля." }
            require(skinId in ShipSkinCatalog.validIds) { "Неизвестная модель корабля." }
            require(cost >= 0) { "Стоимость не может быть отрицательной." }

            val playerRef = db.collection("players").document(uid)
            currentPath = playerRef.path
            val snap = playerRef.get().await()
            val currentBalance = snap.getLong("stardustBalance") ?: 0L
            val currentUnlocked = (snap.get("unlockedSkins") as? List<*>)
                ?.filterIsInstance<String>()
                ?.filter { it in ShipSkinCatalog.validIds }
                ?.distinct()
                ?.ifEmpty { listOf(ShipSkinCatalog.Spark.id) }
                ?: listOf(ShipSkinCatalog.Spark.id)

            if (skinId in currentUnlocked) {
                return equipSkin(uid, skinId)
            }
            require(currentBalance >= cost) { "Недостаточно звёздной пыли." }

            val updatedUnlocked = (currentUnlocked + skinId).distinct().take(10)
            val updatedBalance = (currentBalance - cost).coerceAtLeast(0L)

            playerRef.update(
                mapOf(
                    "stardustBalance" to updatedBalance,
                    "unlockedSkins" to updatedUnlocked,
                    "selectedSkinId" to skinId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val lbRef = db.collection("leaderboard").document(uid)
            val lbSnap = lbRef.get().await()
            if (lbSnap.exists()) {
                currentPath = lbRef.path
                lbRef.update(
                    mapOf(
                        "pilotName" to sanitizeName(snap.getString("displayName"), "Пилот"),
                        "bestScore" to (snap.getLong("bestScore") ?: 0L),
                        "bestWave" to (snap.getLong("bestWave") ?: 1L),
                        "skinId" to skinId,
                        "publicVisible" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, currentPath)
            Result.failure(e)
        }
    }

    suspend fun equipSkin(userId: String, skinId: String): Result<Unit> {
        var currentPath = "players/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Пользователь изменён; отказ в смене корабля." }
            require(skinId in ShipSkinCatalog.validIds) { "Неизвестная модель корабля." }

            val playerRef = db.collection("players").document(uid)
            currentPath = playerRef.path
            val snap = playerRef.get().await()
            val unlocked = (snap.get("unlockedSkins") as? List<*>)
                ?.filterIsInstance<String>()
                ?: listOf(ShipSkinCatalog.Spark.id)
            require(skinId in unlocked) { "Этот корабль ещё не разблокирован." }

            playerRef.update(
                mapOf(
                    "selectedSkinId" to skinId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val lbRef = db.collection("leaderboard").document(uid)
            val lbSnap = lbRef.get().await()
            if (lbSnap.exists()) {
                currentPath = lbRef.path
                lbRef.update(
                    mapOf(
                        "pilotName" to sanitizeName(snap.getString("displayName"), "Пилот"),
                        "bestScore" to (snap.getLong("bestScore") ?: 0L),
                        "bestWave" to (snap.getLong("bestWave") ?: 1L),
                        "skinId" to skinId,
                        "publicVisible" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, currentPath)
            Result.failure(e)
        }
    }

    suspend fun updateDisplayName(userId: String, newName: String): Result<Unit> {
        var currentPath = "players/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Пользователь изменён; отказ в смене позывного." }
            val trimmed = newName.trim()
            require(trimmed.length in 1..30) { "Позывной должен содержать от 1 до 30 символов." }

            val playerRef = db.collection("players").document(uid)
            currentPath = playerRef.path
            val snap = playerRef.get().await()
            playerRef.update(
                mapOf(
                    "displayName" to trimmed,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val lbRef = db.collection("leaderboard").document(uid)
            val lbSnap = lbRef.get().await()
            if (lbSnap.exists()) {
                currentPath = lbRef.path
                lbRef.update(
                    mapOf(
                        "pilotName" to trimmed,
                        "bestScore" to (snap.getLong("bestScore") ?: 0L),
                        "bestWave" to (snap.getLong("bestWave") ?: 1L),
                        "skinId" to (snap.getString("selectedSkinId") ?: ShipSkinCatalog.Spark.id),
                        "publicVisible" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, currentPath)
            Result.failure(e)
        }
    }
}
