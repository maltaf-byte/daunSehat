package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.local.DaunSehatDao
import com.example.data.local.LocalGardenBlockEntity
import com.example.data.local.LocalScanEntity
import com.example.data.model.AnalysisMode
import com.example.data.model.BackupSnapshot
import com.example.data.model.BlockHealthStatus
import com.example.data.model.DiagnosisOutput
import com.example.data.model.ForumPost
import com.example.data.model.ForumReply
import com.example.data.model.GardenBlock
import com.example.data.model.ScanRecord
import com.example.data.model.SeverityLevel
import com.example.data.model.UserProfile
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private const val TAG = "DaunSehatRepository"

class DaunSehatRepository(
    private val db: FirebaseFirestore,
    private val dao: DaunSehatDao,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context, dao: DaunSehatDao) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        dao = dao
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Pengguna wajib masuk dengan Google sebelum mengakses Firestore.")
    }

    suspend fun ensureUserProfile(
        displayName: String,
        locationName: String,
        latitude: Double,
        longitude: Double,
        offlineModeEnabled: Boolean
    ): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            val existing = ref.get().await()
            if (!existing.exists()) {
                val safeName = displayName.trim().ifEmpty { "Petani DaunSehat" }.take(80)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "locationName" to locationName.take(120),
                    "latitude" to latitude,
                    "longitude" to longitude,
                    "preferredCrop" to "Cabai Merah",
                    "offlineModeEnabled" to offlineModeEnabled,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateUserLocationAndOfflinePref(
        locationName: String,
        latitude: Double,
        longitude: Double,
        offlineModeEnabled: Boolean
    ): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            ref.update(
                mapOf(
                    "locationName" to locationName.trim().take(120),
                    "latitude" to latitude,
                    "longitude" to longitude,
                    "offlineModeEnabled" to offlineModeEnabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Akses profil lintas pengguna ditolak." }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    snap.toObject(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleFlowStreamError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    // --- Garden Blocks ---

    fun observeGardenBlocks(userId: String): Flow<List<GardenBlock>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Akses blok kebun lintas pengguna ditolak." }
        val path = "users/$uid/gardenBlocks"
        emitAll(
            db.collection("users").document(uid).collection("gardenBlocks")
                .snapshots()
                .map { snap ->
                    val list = snap.toObjects(
                        GardenBlock::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                    dao.upsertBlocks(list.map { it.toLocalEntity() })
                    list
                }
                .catch { error ->
                    handleFlowStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeLocalBlocks(userId: String): Flow<List<GardenBlock>> =
        dao.observeBlocks(userId).map { entities ->
            entities.map { entity ->
                GardenBlock(
                    id = entity.id,
                    userId = entity.userId,
                    name = entity.name,
                    cropName = entity.cropName,
                    areaHa = entity.areaHa,
                    locationName = entity.locationName,
                    notes = entity.notes,
                    healthStatus = entity.healthStatus,
                    scanCount = entity.scanCount.toLong(),
                    createdAt = Timestamp(entity.createdAtMillis / 1000, 0),
                    updatedAt = Timestamp(entity.createdAtMillis / 1000, 0)
                )
            }
        }

    suspend fun addGardenBlock(
        name: String,
        cropName: String,
        areaHa: Double,
        locationName: String,
        notes: String
    ): Result<String> {
        var docPath = "users/unknown/gardenBlocks"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(80)
            require(cleanName.isNotEmpty()) { "Nama blok kebun wajib diisi." }
            val cleanCrop = cropName.trim().take(60).ifEmpty { "Cabai Merah" }
            val validArea = areaHa.coerceIn(0.01, 10000.0)
            val cleanLoc = locationName.trim().take(120).ifEmpty { "Padang, Sumatera Barat" }
            val cleanNotes = notes.trim().take(500)

            val docRef = db.collection("users").document(uid).collection("gardenBlocks").document()
            docPath = docRef.path

            // Save locally first so offline block creation is instant
            dao.upsertBlock(
                LocalGardenBlockEntity(
                    id = docRef.id,
                    userId = uid,
                    name = cleanName,
                    cropName = cleanCrop,
                    areaHa = validArea,
                    locationName = cleanLoc,
                    notes = cleanNotes,
                    healthStatus = BlockHealthStatus.SEHAT.name,
                    scanCount = 0,
                    createdAtMillis = System.currentTimeMillis()
                )
            )

            val payload = mapOf(
                "userId" to uid,
                "name" to cleanName,
                "cropName" to cleanCrop,
                "areaHa" to validArea,
                "locationName" to cleanLoc,
                "notes" to cleanNotes,
                "healthStatus" to BlockHealthStatus.SEHAT.name,
                "scanCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteGardenBlock(blockId: String): Result<Unit> {
        var docPath = "users/unknown/gardenBlocks/$blockId"
        return try {
            val uid = requireUserId()
            require(blockId.isNotBlank()) { "ID blok tidak valid." }
            val ref = db.collection("users").document(uid).collection("gardenBlocks").document(blockId)
            docPath = ref.path
            dao.deleteBlockById(blockId)
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Scan History & Offline Sync ---

    fun observeScanHistory(userId: String): Flow<List<ScanRecord>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Akses riwayat lintas pengguna ditolak." }
        val path = "users/$uid/scanHistory"
        emitAll(
            db.collection("users").document(uid).collection("scanHistory")
                .snapshots()
                .map { snap ->
                    val list = snap.toObjects(
                        ScanRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                    dao.upsertScans(list.map { it.toLocalEntity(pendingSync = false) })
                    list
                }
                .catch { error ->
                    handleFlowStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeLocalScans(userId: String): Flow<List<ScanRecord>> =
        dao.observeScans(userId).map { entities ->
            entities.map { entity ->
                ScanRecord(
                    id = entity.id,
                    userId = entity.userId,
                    blockId = entity.blockId,
                    blockName = entity.blockName,
                    cropName = entity.cropName,
                    diseaseName = entity.diseaseName,
                    pathogenType = entity.pathogenType,
                    confidencePercent = entity.confidencePercent.toLong(),
                    severity = entity.severity,
                    summary = entity.summary,
                    organicTreatment = entity.organicTreatment,
                    chemicalTreatment = entity.chemicalTreatment,
                    preventionTips = entity.preventionTips,
                    alternatives = entity.alternativesJoined
                        .split("||")
                        .filter { it.isNotBlank() }
                        .take(5),
                    analysisMode = entity.analysisMode,
                    locationName = entity.locationName,
                    latitude = entity.latitude,
                    longitude = entity.longitude,
                    thumbnailBase64 = entity.thumbnailBase64,
                    createdAt = Timestamp(entity.createdAtMillis / 1000, 0),
                    updatedAt = Timestamp(entity.createdAtMillis / 1000, 0)
                )
            }
        }

    suspend fun saveScanDiagnosis(
        diagnosis: DiagnosisOutput,
        blockId: String?,
        blockName: String,
        locationName: String,
        latitude: Double,
        longitude: Double,
        isOnline: Boolean
    ): Result<String> {
        var docPath = "users/unknown/scanHistory"
        return try {
            val uid = requireUserId()
            val scanRef = db.collection("users").document(uid).collection("scanHistory").document()
            docPath = scanRef.path
            val safeThumb = diagnosis.thumbnailBase64?.take(115000)
            val safeAlternatives = diagnosis.alternatives.take(5)
            val safeBlockName = blockName.trim().ifEmpty { "Kebun Utama" }.take(80)
            val safeLoc = locationName.trim().ifEmpty { "Padang, Sumatera Barat" }.take(120)

            // Always persist in Room immediately (guarantees zero data loss offline)
            dao.upsertScan(
                LocalScanEntity(
                    id = scanRef.id,
                    userId = uid,
                    blockId = blockId,
                    blockName = safeBlockName,
                    cropName = diagnosis.cropName.take(60),
                    diseaseName = diagnosis.diseaseName.take(100),
                    pathogenType = diagnosis.pathogenType.name,
                    confidencePercent = diagnosis.confidencePercent.coerceIn(0, 100),
                    severity = diagnosis.severity.name,
                    summary = diagnosis.summary.take(1200),
                    organicTreatment = diagnosis.organicTreatment.take(1200),
                    chemicalTreatment = diagnosis.chemicalTreatment.take(1200),
                    preventionTips = diagnosis.preventionTips.take(1200),
                    alternativesJoined = safeAlternatives.joinToString("||"),
                    analysisMode = diagnosis.analysisMode.name,
                    locationName = safeLoc,
                    latitude = latitude,
                    longitude = longitude,
                    thumbnailBase64 = safeThumb,
                    createdAtMillis = System.currentTimeMillis(),
                    pendingSync = !isOnline
                )
            )

            if (!isOnline) {
                return Result.success(scanRef.id)
            }

            val payload = mapOf<String, Any?>(
                "userId" to uid,
                "blockId" to blockId?.takeIf { it.isNotBlank() },
                "blockName" to safeBlockName,
                "cropName" to diagnosis.cropName.take(60),
                "diseaseName" to diagnosis.diseaseName.take(100),
                "pathogenType" to diagnosis.pathogenType.name,
                "confidencePercent" to diagnosis.confidencePercent.toLong().coerceIn(0L, 100L),
                "severity" to diagnosis.severity.name,
                "summary" to diagnosis.summary.take(1200),
                "organicTreatment" to diagnosis.organicTreatment.take(1200),
                "chemicalTreatment" to diagnosis.chemicalTreatment.take(1200),
                "preventionTips" to diagnosis.preventionTips.take(1200),
                "alternatives" to safeAlternatives,
                "analysisMode" to diagnosis.analysisMode.name,
                "locationName" to safeLoc,
                "latitude" to latitude,
                "longitude" to longitude,
                "thumbnailBase64" to safeThumb,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            scanRef.set(payload).await()

            if (!blockId.isNullOrBlank()) {
                val blockRef = db.collection("users").document(uid)
                    .collection("gardenBlocks").document(blockId)
                val newHealth = when (diagnosis.severity) {
                    SeverityLevel.SEHAT -> BlockHealthStatus.SEHAT.name
                    SeverityLevel.RENDAH, SeverityLevel.SEDANG -> BlockHealthStatus.WASPADA.name
                    SeverityLevel.TINGGI -> BlockHealthStatus.TERINFEKSI.name
                }
                blockRef.update(
                    mapOf(
                        "scanCount" to FieldValue.increment(1L),
                        "healthStatus" to newHealth,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            dao.upsertScan(
                LocalScanEntity(
                    id = scanRef.id,
                    userId = uid,
                    blockId = blockId,
                    blockName = safeBlockName,
                    cropName = diagnosis.cropName.take(60),
                    diseaseName = diagnosis.diseaseName.take(100),
                    pathogenType = diagnosis.pathogenType.name,
                    confidencePercent = diagnosis.confidencePercent.coerceIn(0, 100),
                    severity = diagnosis.severity.name,
                    summary = diagnosis.summary.take(1200),
                    organicTreatment = diagnosis.organicTreatment.take(1200),
                    chemicalTreatment = diagnosis.chemicalTreatment.take(1200),
                    preventionTips = diagnosis.preventionTips.take(1200),
                    alternativesJoined = safeAlternatives.joinToString("||"),
                    analysisMode = diagnosis.analysisMode.name,
                    locationName = safeLoc,
                    latitude = latitude,
                    longitude = longitude,
                    thumbnailBase64 = safeThumb,
                    createdAtMillis = System.currentTimeMillis(),
                    pendingSync = false
                )
            )
            Result.success(scanRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncPendingOfflineScans(): Result<Int> {
        return try {
            val uid = requireUserId()
            val pending = dao.getPendingSyncScans(uid)
            var synced = 0
            for (entity in pending) {
                val scanRef = db.collection("users").document(uid)
                    .collection("scanHistory").document(entity.id)
                val payload = mapOf<String, Any?>(
                    "userId" to uid,
                    "blockId" to entity.blockId?.takeIf { it.isNotBlank() },
                    "blockName" to entity.blockName,
                    "cropName" to entity.cropName,
                    "diseaseName" to entity.diseaseName,
                    "pathogenType" to entity.pathogenType,
                    "confidencePercent" to entity.confidencePercent.toLong(),
                    "severity" to entity.severity,
                    "summary" to entity.summary,
                    "organicTreatment" to entity.organicTreatment,
                    "chemicalTreatment" to entity.chemicalTreatment,
                    "preventionTips" to entity.preventionTips,
                    "alternatives" to entity.alternativesJoined.split("||").filter { it.isNotBlank() }.take(5),
                    "analysisMode" to entity.analysisMode,
                    "locationName" to entity.locationName,
                    "latitude" to entity.latitude,
                    "longitude" to entity.longitude,
                    "thumbnailBase64" to entity.thumbnailBase64,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                scanRef.set(payload).await()
                dao.upsertScan(entity.copy(pendingSync = false))
                synced++
            }
            Result.success(synced)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/syncPendingOfflineScans")
            Result.failure(e)
        }
    }

    suspend fun deleteScanRecord(scanId: String): Result<Unit> {
        var docPath = "users/unknown/scanHistory/$scanId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("scanHistory").document(scanId)
            docPath = ref.path
            dao.deleteScanById(scanId)
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Backup & Reset Gateway ---

    suspend fun createCloudBackup(
        locationName: String,
        blocks: List<GardenBlock>,
        scans: List<ScanRecord>
    ): Result<String> {
        var docPath = "users/unknown/backups"
        return try {
            val uid = requireUserId()
            val backupRef = db.collection("users").document(uid).collection("backups").document()
            docPath = backupRef.path

            val summaryJson = JSONObject().apply {
                put("app", "DaunSehat")
                put("backupId", backupRef.id)
                put("locationName", locationName)
                put("blockCount", blocks.size)
                put("scanCount", scans.size)
                put("crops", JSONArray(blocks.map { it.cropName }.distinct()))
            }.toString()

            val payload = mapOf(
                "userId" to uid,
                "blockCount" to blocks.size.toLong(),
                "scanCount" to scans.size.toLong(),
                "locationName" to locationName.take(120),
                "payloadSummary" to summaryJson.take(2000),
                "createdAt" to FieldValue.serverTimestamp()
            )
            backupRef.set(payload).await()
            Result.success(summaryJson)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    fun observeBackups(userId: String): Flow<List<BackupSnapshot>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Akses backup lintas pengguna ditolak." }
        val path = "users/$uid/backups"
        emitAll(
            db.collection("users").document(uid).collection("backups")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        BackupSnapshot::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    handleFlowStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun resetAllFarmData(): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid"
            val scansSnap = db.collection("users").document(uid).collection("scanHistory").get().await()
            val blocksSnap = db.collection("users").document(uid).collection("gardenBlocks").get().await()

            val allRefs = scansSnap.documents.map { it.reference } + blocksSnap.documents.map { it.reference }
            allRefs.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it) }
                batch.commit().await()
            }
            dao.deleteAllScansForUser(uid)
            dao.deleteAllBlocksForUser(uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Forum Konsultasi Ahli ---

    fun observeForumPosts(): Flow<List<ForumPost>> = flow {
        val uid = requireUserId()
        val path = "forumPosts"
        emitAll(
            db.collection("forumPosts")
                .whereEqualTo("visibility", "PUBLIC")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        ForumPost::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    handleFlowStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeForumReplies(postId: String): Flow<List<ForumReply>> = flow {
        val uid = requireUserId()
        val path = "forumPosts/$postId/replies"
        emitAll(
            db.collection("forumPosts").document(postId).collection("replies")
                .whereEqualTo("visibility", "PUBLIC")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        ForumReply::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    handleFlowStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun createForumPost(
        authorName: String,
        cropName: String,
        title: String,
        question: String,
        diseaseGuess: String,
        locationName: String
    ): Result<String> {
        var docPath = "forumPosts"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(140)
            val cleanQuestion = question.trim().take(1500)
            require(cleanTitle.length >= 3) { "Judul konsultasi minimal 3 karakter." }
            require(cleanQuestion.length >= 5) { "Pertanyaan minimal 5 karakter." }

            val postRef = db.collection("forumPosts").document()
            docPath = postRef.path
            val payload = mapOf<String, Any?>(
                "authorId" to uid,
                "authorName" to authorName.trim().ifEmpty { "Petani DaunSehat" }.take(80),
                "visibility" to "PUBLIC",
                "cropName" to cropName.trim().ifEmpty { "Umum" }.take(60),
                "title" to cleanTitle,
                "question" to cleanQuestion,
                "diseaseGuess" to diseaseGuess.trim().take(100).takeIf { it.isNotEmpty() },
                "locationName" to locationName.trim().ifEmpty { "Padang, Sumatera Barat" }.take(120),
                "status" to "OPEN",
                "replyCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            postRef.set(payload).await()
            Result.success(postRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addForumReply(
        postId: String,
        authorName: String,
        isExpertRole: Boolean,
        body: String
    ): Result<Unit> {
        var docPath = "forumPosts/$postId/replies"
        return try {
            val uid = requireUserId()
            val cleanBody = body.trim().take(1200)
            require(cleanBody.length >= 2) { "Balasan minimal 2 karakter." }

            val postRef = db.collection("forumPosts").document(postId)
            val replyRef = postRef.collection("replies").document()
            docPath = replyRef.path

            val batch = db.batch()
            batch.set(
                replyRef,
                mapOf(
                    "postId" to postId,
                    "authorId" to uid,
                    "authorName" to authorName.trim().ifEmpty { "Kontributor" }.take(80),
                    "authorRole" to if (isExpertRole) "PAKAR_AGRONOMI" else "PETANI",
                    "visibility" to "PUBLIC",
                    "body" to cleanBody,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                postRef,
                mapOf(
                    "replyCount" to FieldValue.increment(1L),
                    "status" to "ANSWERED",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteForumPost(postId: String): Result<Unit> {
        var docPath = "forumPosts/$postId"
        return try {
            requireUserId()
            val ref = db.collection("forumPosts").document(postId)
            docPath = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private fun handleFlowStreamError(
        error: Throwable,
        op: OperationType,
        path: String,
        uid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }

    private fun ScanRecord.toLocalEntity(pendingSync: Boolean): LocalScanEntity =
        LocalScanEntity(
            id = id.ifBlank { UUID.randomUUID().toString() },
            userId = userId,
            blockId = blockId,
            blockName = blockName,
            cropName = cropName,
            diseaseName = diseaseName,
            pathogenType = pathogenType,
            confidencePercent = confidencePercent.toInt(),
            severity = severity,
            summary = summary,
            organicTreatment = organicTreatment,
            chemicalTreatment = chemicalTreatment,
            preventionTips = preventionTips,
            alternativesJoined = alternatives.joinToString("||"),
            analysisMode = analysisMode,
            locationName = locationName,
            latitude = latitude,
            longitude = longitude,
            thumbnailBase64 = thumbnailBase64,
            createdAtMillis = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
            pendingSync = pendingSync
        )

    private fun GardenBlock.toLocalEntity(): LocalGardenBlockEntity =
        LocalGardenBlockEntity(
            id = id.ifBlank { UUID.randomUUID().toString() },
            userId = userId,
            name = name,
            cropName = cropName,
            areaHa = areaHa,
            locationName = locationName,
            notes = notes,
            healthStatus = healthStatus,
            scanCount = scanCount.toInt(),
            createdAtMillis = createdAt?.toDate()?.time ?: System.currentTimeMillis()
        )
}
