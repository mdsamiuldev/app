package com.example.data.firebase

import android.content.Context
import androidx.annotation.Keep
import com.example.R
import com.example.processing.BackgroundTone
import com.example.processing.CropPreset
import com.example.processing.EditAdjustments
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

@Keep
@IgnoreExtraProperties
data class CloudStudioPreset(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val brightness: Double = 0.0,
    val contrast: Double = 1.0,
    val saturation: Double = 1.0,
    val warmth: Double = 0.0,
    val sharpness: Double = 0.15,
    val cropPresetName: String = CropPreset.PASSPORT_35X45.name,
    val backgroundToneName: String = BackgroundTone.ORIGINAL.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toAdjustments(): EditAdjustments = EditAdjustments(
        brightness = brightness.toFloat().coerceIn(-0.45f, 0.45f),
        contrast = contrast.toFloat().coerceIn(0.6f, 1.6f),
        saturation = saturation.toFloat().coerceIn(0.2f, 1.8f),
        warmth = warmth.toFloat().coerceIn(-0.35f, 0.35f),
        sharpness = sharpness.toFloat().coerceIn(0.0f, 1.0f),
        cropPreset = CropPreset.entries.firstOrNull { it.name == cropPresetName }
            ?: CropPreset.PASSPORT_35X45,
        backgroundTone = BackgroundTone.entries.firstOrNull { it.name == backgroundToneName }
            ?: BackgroundTone.ORIGINAL
    )
}

class FirestoreStudioRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUserId: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        if (expectedUserId != null) {
            check(uid == expectedUserId) { "Signed-in user changed; refusing cross-user access." }
        }
        return uid
    }

    fun observePresets(userId: String): Flow<List<CloudStudioPreset>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/presets"
        emitAll(
            db.collection("users").document(uid).collection("presets")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudStudioPreset::class.java,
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
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfileAndStarterPresets(
        userId: String,
        displayName: String,
        languageCode: String
    ): Result<Unit> {
        val safeLang = if (languageCode == "en") "en" else "bn"
        val safeName = displayName.trim().ifBlank { "Studio Owner" }.take(80)
        var currentPath = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val userDoc = db.collection("users").document(uid)
            currentPath = userDoc.path
            val snapshot = userDoc.get().await()
            if (!snapshot.exists()) {
                val profilePayload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "preferredLanguage" to safeLang,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                userDoc.set(profilePayload).await()
            }

            val presetsCol = userDoc.collection("presets")
            currentPath = presetsCol.path
            val existingPresets = presetsCol.limit(1).get().await()
            if (existingPresets.isEmpty) {
                val starters = listOf(
                    "starter_passport_blue" to mapOf(
                        "userId" to uid,
                        "name" to "Passport Blue Studio",
                        "brightness" to 0.08,
                        "contrast" to 1.10,
                        "saturation" to 1.05,
                        "warmth" to 0.04,
                        "sharpness" to 0.30,
                        "cropPresetName" to CropPreset.PASSPORT_35X45.name,
                        "backgroundToneName" to BackgroundTone.PASSPORT_BLUE.name,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    "starter_bright_white" to mapOf(
                        "userId" to uid,
                        "name" to "Bright White Visa",
                        "brightness" to 0.12,
                        "contrast" to 1.08,
                        "saturation" to 1.0,
                        "warmth" to 0.02,
                        "sharpness" to 0.25,
                        "cropPresetName" to CropPreset.PASSPORT_2X2.name,
                        "backgroundToneName" to BackgroundTone.STUDIO_WHITE.name,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    "starter_nid_crisp" to mapOf(
                        "userId" to uid,
                        "name" to "NID Crisp Scan",
                        "brightness" to 0.06,
                        "contrast" to 1.28,
                        "saturation" to 0.95,
                        "warmth" to 0.0,
                        "sharpness" to 0.65,
                        "cropPresetName" to CropPreset.NID_CARD.name,
                        "backgroundToneName" to BackgroundTone.ORIGINAL.name,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                val batch = db.batch()
                starters.forEach { (docId, payload) ->
                    batch.set(presetsCol.document(docId), payload)
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }

    suspend fun savePreset(
        userId: String,
        name: String,
        adjustments: EditAdjustments
    ): Result<Unit> {
        var docPath = "users/$userId/presets"
        return try {
            val uid = requireUserId(userId)
            val cleanName = name.trim().take(60)
            require(cleanName.isNotEmpty()) { "Preset name cannot be empty" }

            val docRef = db.collection("users").document(uid).collection("presets").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "name" to cleanName,
                "brightness" to adjustments.brightness.toDouble().coerceIn(-0.5, 0.5),
                "contrast" to adjustments.contrast.toDouble().coerceIn(0.5, 2.0),
                "saturation" to adjustments.saturation.toDouble().coerceIn(0.0, 2.5),
                "warmth" to adjustments.warmth.toDouble().coerceIn(-0.5, 0.5),
                "sharpness" to adjustments.sharpness.toDouble().coerceIn(0.0, 1.0),
                "cropPresetName" to adjustments.cropPreset.name,
                "backgroundToneName" to adjustments.backgroundTone.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deletePreset(userId: String, presetId: String): Result<Unit> {
        var docPath = "users/$userId/presets/$presetId"
        return try {
            val uid = requireUserId(userId)
            require(presetId.isNotBlank()) { "Preset ID cannot be blank" }
            val docRef = db.collection("users").document(uid).collection("presets").document(presetId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updatePreferredLanguage(
        userId: String,
        displayName: String,
        languageCode: String
    ): Result<Unit> {
        var docPath = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val safeLang = if (languageCode == "en") "en" else "bn"
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.update(
                    mapOf(
                        "preferredLanguage" to safeLang,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to displayName.trim().ifBlank { "Studio Owner" }.take(80),
                        "preferredLanguage" to safeLang,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }
}
