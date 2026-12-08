package com.example.data

import android.content.Context
import com.example.R
import com.example.model.LevelRecord
import com.example.model.UserProgress
import com.example.ui.theme.LabThemeStyle
import com.example.ui.theme.TubeSkinStyle
import com.google.firebase.Firebase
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

class TubeMixerRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUserId: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        check(uid == expectedUserId) { "Signed-in user changed; refusing cross-user access." }
        return uid
    }

    suspend fun ensureUserProgressInitialized(userId: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "coins" to 0L,
                    "stars" to 0L,
                    "unlockedLevel" to 1L,
                    "levelsCompletedCount" to 0L,
                    "noUndoWins" to 0L,
                    "dailyChallengesCompleted" to 0L,
                    "lastDailyDate" to "",
                    "soundEnabled" to true,
                    "musicEnabled" to true,
                    "vibrateEnabled" to true,
                    "theme" to LabThemeStyle.CLASSIC_LAB.id,
                    "tubeSkin" to TubeSkinStyle.GLASS.id,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeUserProgress(userId: String): Flow<UserProgress> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        UserProgress::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ) ?: UserProgress(userId = uid)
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

    fun observeLevelRecords(userId: String): Flow<Map<Int, LevelRecord>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/levelRecords"
        emitAll(
            db.collection("users").document(uid).collection("levelRecords")
                .snapshots()
                .map { querySnapshot ->
                    querySnapshot.toObjects(
                        LevelRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).associateBy { it.levelNumber }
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

    suspend fun updateSettings(
        userId: String,
        soundEnabled: Boolean,
        musicEnabled: Boolean,
        vibrateEnabled: Boolean,
        theme: LabThemeStyle,
        tubeSkin: TubeSkinStyle,
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val docRef = db.collection("users").document(uid)
            docRef.update(
                mapOf(
                    "soundEnabled" to soundEnabled,
                    "musicEnabled" to musicEnabled,
                    "vibrateEnabled" to vibrateEnabled,
                    "theme" to theme.id,
                    "tubeSkin" to tubeSkin.id,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordLevelCompletion(
        userId: String,
        levelNumber: Int,
        starsEarned: Int,
        moves: Int,
        isDailyChallenge: Boolean,
        todayDate: String,
        usedUndo: Boolean,
    ): Result<Int> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val clampedLevel = levelNumber.coerceIn(1, 100)
            val clampedStars = starsEarned.coerceIn(1, 3)
            val clampedMoves = moves.coerceIn(1, 10000)

            val userDocRef = db.collection("users").document(uid)
            val levelDocRef = userDocRef.collection("levelRecords").document(clampedLevel.toString())

            val coinsReward = db.runTransaction { transaction ->
                val userSnap = transaction.get(userDocRef)
                val existingCoins = (userSnap.getLong("coins") ?: 0L).coerceAtLeast(0L)
                val existingStars = (userSnap.getLong("stars") ?: 0L).coerceIn(0L, 300L)
                val existingUnlocked = (userSnap.getLong("unlockedLevel") ?: 1L).coerceIn(1L, 100L)
                val existingCompletedCount = (userSnap.getLong("levelsCompletedCount") ?: 0L).coerceIn(0L, 100L)
                val existingNoUndo = (userSnap.getLong("noUndoWins") ?: 0L).coerceAtLeast(0L)
                val existingDailyCount = (userSnap.getLong("dailyChallengesCompleted") ?: 0L).coerceAtLeast(0L)
                val existingLastDaily = userSnap.getString("lastDailyDate") ?: ""

                if (isDailyChallenge) {
                    val alreadyCompletedToday = existingLastDaily == todayDate && todayDate.isNotBlank()
                    val reward = if (alreadyCompletedToday) 50 else 150
                    val newCoins = (existingCoins + reward).coerceAtMost(100_000_000L)
                    val newDailyCount = if (alreadyCompletedToday) existingDailyCount else (existingDailyCount + 1L).coerceAtMost(100_000L)
                    val newNoUndo = if (!usedUndo) (existingNoUndo + 1L).coerceAtMost(100_000L) else existingNoUndo
                    val safeDate = todayDate.take(20)

                    transaction.update(
                        userDocRef,
                        mapOf(
                            "coins" to newCoins,
                            "noUndoWins" to newNoUndo,
                            "dailyChallengesCompleted" to newDailyCount,
                            "lastDailyDate" to safeDate,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                    reward
                } else {
                    val levelSnap = transaction.get(levelDocRef)
                    val isFirstClear = !levelSnap.exists()
                    val prevStars = (levelSnap.getLong("stars") ?: 0L).toInt().coerceIn(0, 3)
                    val prevBestMoves = (levelSnap.getLong("bestMoves") ?: Long.MAX_VALUE).toInt()

                    val starDelta = (clampedStars - prevStars).coerceAtLeast(0)
                    val newTotalStars = (existingStars + starDelta).coerceIn(0L, 300L)
                    val newBestStars = maxOf(prevStars, clampedStars)
                    val newBestMoves = minOf(prevBestMoves, clampedMoves)
                    val reward = if (isFirstClear) 100 else 25
                    val newCoins = (existingCoins + reward).coerceAtMost(100_000_000L)
                    val newUnlocked = maxOf(existingUnlocked, (clampedLevel + 1).coerceAtMost(100).toLong())
                    val newCompletedCount = if (isFirstClear) {
                        (existingCompletedCount + 1L).coerceAtMost(100L)
                    } else {
                        existingCompletedCount
                    }
                    val newNoUndo = if (!usedUndo) (existingNoUndo + 1L).coerceAtMost(100_000L) else existingNoUndo

                    if (isFirstClear) {
                        transaction.set(
                            levelDocRef,
                            mapOf(
                                "levelNumber" to clampedLevel,
                                "stars" to newBestStars,
                                "bestMoves" to newBestMoves,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        )
                    } else {
                        transaction.update(
                            levelDocRef,
                            mapOf(
                                "stars" to newBestStars,
                                "bestMoves" to newBestMoves,
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        )
                    }

                    transaction.update(
                        userDocRef,
                        mapOf(
                            "coins" to newCoins,
                            "stars" to newTotalStars,
                            "unlockedLevel" to newUnlocked,
                            "levelsCompletedCount" to newCompletedCount,
                            "noUndoWins" to newNoUndo,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                    reward
                }
            }.await()

            Result.success(coinsReward)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}
