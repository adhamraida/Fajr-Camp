package com.example.data.repository

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.example.R
import com.example.data.excel.ExcelParser
import com.example.data.excel.SeedOrBackupProject
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.firebase.unwrapFirestoreError
import com.example.data.logic.CampLogic
import com.example.data.model.AppUser
import com.example.data.model.AuditLog
import com.example.data.model.CampModuleConfig
import com.example.data.model.Family
import com.example.data.model.Project
import com.example.data.model.ProjectEntry
import com.example.data.model.RecipientType
import com.example.data.model.UserRole
import com.google.android.gms.tasks.Task
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

data class SyncSnapshot<T>(
    val items: List<T>,
    val fromCache: Boolean,
    val hasPendingWrites: Boolean
)

data class WriteOutcome<out T>(
    val data: T,
    val queuedOffline: Boolean = false
)

class AidRepository(private val context: Context) {

    private val _deferredWriteErrors = MutableSharedFlow<String>(extraBufferCapacity = 12)
    val deferredWriteErrors: SharedFlow<String> = _deferredWriteErrors.asSharedFlow()

    private fun hasInternetConnection(): Boolean = try {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    } catch (_: Exception) {
        false
    }

    private fun isNetworkValidated(): Boolean = try {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    } catch (_: Exception) {
        false
    }

    private fun defaultWriteTimeoutMs(): Long = if (isNetworkValidated()) 1800L else 700L

    /**
     * Firestore persists writes to its local disk cache immediately and triggers snapshot listeners
     * right away, but the returned Task only resolves after server acknowledgement.
     * Returns `true` if the write was queued locally without waiting for the server.
     */
    private suspend fun awaitWrite(
        task: Task<Void>,
        path: String,
        op: OperationType,
        timeoutMs: Long = defaultWriteTimeoutMs()
    ): Boolean {
        val returnedToCaller = AtomicBoolean(false)
        task.addOnFailureListener { err ->
            handleFirestoreError(err, op, path)
            if (returnedToCaller.get()) {
                val msg = unwrapFirestoreError(err).localizedMessage ?: "تعذرت المزامنة مع الخادم"
                _deferredWriteErrors.tryEmit("فشل رفع تعديل محفوظ محلياً: $msg")
            }
        }
        if (!hasInternetConnection()) {
            returnedToCaller.set(true)
            return true
        }
        val completed = try {
            withTimeoutOrNull(timeoutMs) {
                task.await()
                true
            } ?: false
        } catch (e: CancellationException) {
            returnedToCaller.set(true)
            throw e
        } catch (err: Exception) {
            throw err
        }
        if (!completed) {
            returnedToCaller.set(true)
        }
        return !completed
    }

    private val db: FirebaseFirestore by lazy {
        FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
    }

    private fun usersCol() = db.collection("users")
    private fun familiesCol() = db.collection("families")
    private fun projectsCol() = db.collection("projects")
    private fun entriesCol() = db.collection("project_entries")
    private fun settingsCol() = db.collection("app_settings")
    private fun auditCol() = db.collection("audit")

    private fun sanitizeCustomFields(raw: Map<String, String>): Map<String, String> =
        raw.entries
            .mapNotNull { (k, v) ->
                val ck = k.trim().take(100)
                val cv = v.trim().take(300)
                if (ck.isBlank() || cv.isBlank()) null else ck to cv
            }
            .take(50)
            .toMap()

    suspend fun ensureUserDocument(user: FirebaseUser): Result<AppUser> = runCatching {
        val docRef = usersCol().document(user.uid)
        val snap = if (hasInternetConnection()) {
            try {
                withTimeoutOrNull(3000L) { docRef.get().await() }
                    ?: docRef.get(Source.CACHE).await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                runCatching { docRef.get(Source.CACHE).await() }.getOrElse { throw e }
            }
        } else {
            docRef.get(Source.CACHE).await()
        }
        val email = user.email.orEmpty().trim()
        val isMaster = user.isEmailVerified && email.equals(CampLogic.MASTER_ADMIN_EMAIL, ignoreCase = true)

        if (!snap.exists()) {
            val initialRole = if (isMaster) UserRole.ADMIN.code else UserRole.PENDING.code
            val payload = hashMapOf<String, Any>(
                "uid" to user.uid,
                "email" to email.take(180),
                "displayName" to (user.displayName ?: email.substringBefore('@')).take(120),
                "photoUrl" to (user.photoUrl?.toString().orEmpty()).take(500),
                "role" to initialRole,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            awaitWrite(docRef.set(payload), "users/${user.uid}", OperationType.CREATE)
            AppUser(
                docId = user.uid,
                uid = user.uid,
                email = email,
                displayName = user.displayName ?: email.substringBefore('@'),
                photoUrl = user.photoUrl?.toString().orEmpty(),
                role = initialRole
            )
        } else {
            val existing = snap.toObject(AppUser::class.java) ?: AppUser(docId = user.uid, uid = user.uid)
            // If master admin signed in with verified email but doc was somehow non-admin, promote cleanly
            if (isMaster && existing.role != UserRole.ADMIN.code) {
                awaitWrite(
                    docRef.update(
                        mapOf(
                            "role" to UserRole.ADMIN.code,
                            "displayName" to (user.displayName ?: existing.displayName).take(120),
                            "photoUrl" to (user.photoUrl?.toString() ?: existing.photoUrl).take(500),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ),
                    "users/${user.uid}",
                    OperationType.UPDATE
                )
                existing.copy(role = UserRole.ADMIN.code)
            } else {
                existing
            }
        }
    }.fold(
        onSuccess = { Result.success(it) },
        onFailure = { err ->
            handleFirestoreError(err, OperationType.WRITE, "users/${user.uid}")
            Result.failure(unwrapFirestoreError(err))
        }
    )

    fun observeCurrentUser(uid: String): Flow<AppUser?> = callbackFlow {
        val reg = usersCol().document(uid)
            .addSnapshotListener(MetadataChanges.INCLUDE) { snap, err ->
                if (err != null) {
                    handleFirestoreError(err, OperationType.GET, "users/$uid")
                    close(err)
                    return@addSnapshotListener
                }
                if (snap != null && snap.exists()) {
                    trySend(snap.toObject(AppUser::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
                } else if (snap != null && !snap.metadata.isFromCache) {
                    trySend(null)
                }
            }
        awaitClose { reg.remove() }
    }

    fun observeAllUsers(): Flow<List<AppUser>> = callbackFlow {
        val reg = usersCol()
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    handleFirestoreError(err, OperationType.LIST, "users")
                    close(err)
                    return@addSnapshotListener
                }
                val list = snap?.documents.orEmpty().mapNotNull { doc ->
                    doc.toObject(AppUser::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }.sortedWith(
                    compareBy<AppUser> {
                        when (it.userRole) {
                            UserRole.PENDING -> 0
                            UserRole.DISTRIBUTOR -> 1
                            UserRole.VIEWER -> 2
                            UserRole.ADMIN -> 3
                        }
                    }.thenBy { it.email }
                )
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeFamilies(): Flow<SyncSnapshot<Family>> = callbackFlow {
        val reg = familiesCol()
            .addSnapshotListener(MetadataChanges.INCLUDE) { snap, err ->
                if (err != null) {
                    handleFirestoreError(err, OperationType.LIST, "families")
                    close(err)
                    return@addSnapshotListener
                }
                if (snap != null) {
                    val items = snap.documents.mapNotNull { doc ->
                        doc.toObject(Family::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }.sortedBy { it.n }
                    trySend(
                        SyncSnapshot(
                            items = items,
                            fromCache = snap.metadata.isFromCache,
                            hasPendingWrites = snap.metadata.hasPendingWrites()
                        )
                    )
                }
            }
        awaitClose { reg.remove() }
    }

    fun observeProjects(): Flow<SyncSnapshot<Project>> = callbackFlow {
        val reg = projectsCol()
            .addSnapshotListener(MetadataChanges.INCLUDE) { snap, err ->
                if (err != null) {
                    handleFirestoreError(err, OperationType.LIST, "projects")
                    close(err)
                    return@addSnapshotListener
                }
                if (snap != null) {
                    val items = snap.documents.mapNotNull { doc ->
                        doc.toObject(Project::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }.sortedByDescending { it.date }
                    trySend(
                        SyncSnapshot(
                            items = items,
                            fromCache = snap.metadata.isFromCache,
                            hasPendingWrites = snap.metadata.hasPendingWrites()
                        )
                    )
                }
            }
        awaitClose { reg.remove() }
    }

    fun observeProjectEntries(): Flow<SyncSnapshot<ProjectEntry>> = callbackFlow {
        val reg = entriesCol()
            .addSnapshotListener(MetadataChanges.INCLUDE) { snap, err ->
                if (err != null) {
                    handleFirestoreError(err, OperationType.LIST, "project_entries")
                    close(err)
                    return@addSnapshotListener
                }
                if (snap != null) {
                    val items = snap.documents.mapNotNull { doc ->
                        doc.toObject(ProjectEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    }.sortedBy { it.familyN }
                    trySend(
                        SyncSnapshot(
                            items = items,
                            fromCache = snap.metadata.isFromCache,
                            hasPendingWrites = snap.metadata.hasPendingWrites()
                        )
                    )
                }
            }
        awaitClose { reg.remove() }
    }

    fun observeAuditLogs(): Flow<List<AuditLog>> = callbackFlow {
        val reg = auditCol()
            .orderBy("at", Query.Direction.DESCENDING)
            .limit(150)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    handleFirestoreError(err, OperationType.LIST, "audit")
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents.orEmpty().mapNotNull { doc ->
                    doc.toObject(AuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun updateUserRole(
        targetUser: AppUser,
        newRole: UserRole,
        actorUid: String,
        actorEmail: String
    ): Result<WriteOutcome<Unit>> = runCatching {
        val queued = awaitWrite(
            usersCol().document(targetUser.docId).update(
                mapOf(
                    "role" to newRole.code,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ),
            "users/${targetUser.docId}",
            OperationType.UPDATE
        )
        writeAuditLog(actorUid, actorEmail, "تغيير صلاحية", "${targetUser.email} -> ${newRole.labelAr}")
        WriteOutcome(Unit, queued)
    }.fold(
        onSuccess = { Result.success(it) },
        onFailure = { err ->
            handleFirestoreError(err, OperationType.UPDATE, "users/${targetUser.docId}")
            Result.failure(unwrapFirestoreError(err))
        }
    )

    suspend fun saveFamily(
        family: Family,
        isNew: Boolean,
        actorUid: String,
        actorEmail: String
    ): Result<WriteOutcome<Unit>> = runCatching {
        val docId = family.docId.ifBlank { family.n.toString() }
        val docRef = familiesCol().document(docId)
        val kidsList = family.kids.take(30).map { k ->
            mapOf(
                "name" to k.name.trim().take(140),
                "id" to CampLogic.digitsOnly(k.id).take(40),
                "dob" to k.dob.trim().take(20),
                "sex" to if (k.sex == "انثى") "انثى" else "ذكر"
            )
        }
        val mVal = family.m.coerceIn(0, 100)
        val fVal = family.f.coerceIn(0, 100)
        val sizeVal = (mVal + fVal).takeIf { it > 0 } ?: family.size.coerceIn(0, 200)
        val baseMap = hashMapOf<String, Any>(
            "n" to family.n.coerceIn(1, 1_000_000),
            "name" to family.name.trim().take(140),
            "id" to CampLogic.digitsOnly(family.id).take(40),
            "dob" to family.dob.trim().take(20),
            "sex" to if (family.sex == "انثى") "انثى" else "ذكر",
            "status" to family.status.trim().take(50),
            "wname" to family.wname.trim().take(140),
            "wid" to CampLogic.digitsOnly(family.wid).take(40),
            "wdob" to family.wdob.trim().take(20),
            "m" to mVal,
            "f" to fVal,
            "size" to sizeVal,
            "kids" to kidsList,
            "cat" to family.cat.trim().take(200),
            "note" to family.note.trim().take(1000),
            "tel" to CampLogic.digitsOnly(family.tel).take(30),
            "tel2" to CampLogic.digitsOnly(family.tel2).take(30),
            "updatedBy" to actorEmail.take(180),
            "schemaVersion" to family.schemaVersion.coerceIn(2, 1000),
            "customFields" to sanitizeCustomFields(family.customFields),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        val queued = if (isNew) {
            baseMap["createdAt"] = FieldValue.serverTimestamp()
            val q = awaitWrite(docRef.set(baseMap), "families/$docId", OperationType.CREATE)
            writeAuditLog(actorUid, actorEmail, "إضافة أسرة", family.name)
            q
        } else {
            val q = awaitWrite(docRef.update(baseMap), "families/$docId", OperationType.UPDATE)
            writeAuditLog(actorUid, actorEmail, "تعديل أسرة", family.name)
            q
        }
        WriteOutcome(Unit, queued)
    }.fold(
        onSuccess = { Result.success(it) },
        onFailure = { err ->
            handleFirestoreError(err, OperationType.WRITE, "families/${family.n}")
            Result.failure(unwrapFirestoreError(err))
        }
    )

    suspend fun deleteFamily(
        family: Family,
        actorUid: String,
        actorEmail: String
    ): Result<WriteOutcome<Unit>> = runCatching {
        val docId = family.docId.ifBlank { family.n.toString() }
        val queued = awaitWrite(familiesCol().document(docId).delete(), "families/$docId", OperationType.DELETE)
        writeAuditLog(actorUid, actorEmail, "حذف أسرة", family.name)
        WriteOutcome(Unit, queued)
    }.fold(
        onSuccess = { Result.success(it) },
        onFailure = { err ->
            handleFirestoreError(err, OperationType.DELETE, "families/${family.n}")
            Result.failure(unwrapFirestoreError(err))
        }
    )

    suspend fun applyFamilyReorderPlan(
        plan: com.example.data.model.FamilyReorderPlan,
        actorUid: String,
        actorEmail: String,
        auditTarget: String
    ): Result<WriteOutcome<Unit>> {
        if (plan.isEmpty) return Result.success(WriteOutcome(Unit, false))
        return try {
            val cleanEmail = actorEmail.take(180)
            val ops = mutableListOf<(com.google.firebase.firestore.WriteBatch) -> Unit>()
            plan.familyChanges.forEach { change ->
                ops.add { batch ->
                    batch.update(
                        familiesCol().document(change.docId),
                        mapOf(
                            "n" to change.newN.coerceIn(1, 1_000_000),
                            "updatedBy" to cleanEmail,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            plan.entryChanges.forEach { entryChange ->
                ops.add { batch ->
                    batch.update(
                        entriesCol().document(entryChange.entryDocId),
                        mapOf(
                            "familyN" to entryChange.newFamilyN.coerceIn(1, 1_000_000),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            val queued = commitInChunks(ops, "families_reorder", OperationType.UPDATE)
            writeAuditLog(
                actorUid,
                actorEmail,
                "تعديل ترتيب الأسر (${plan.familyChanges.size})",
                auditTarget
            )
            Result.success(WriteOutcome(Unit, queued))
        } catch (e: CancellationException) {
            throw e
        } catch (err: Exception) {
            handleFirestoreError(err, OperationType.UPDATE, "families_reorder")
            Result.failure(unwrapFirestoreError(err))
        }
    }

    suspend fun saveProject(
        project: Project,
        isNew: Boolean,
        actorUid: String,
        actorEmail: String
    ): Result<WriteOutcome<String>> = runCatching {
        val docId = project.docId.ifBlank { "p_${UUID.randomUUID().toString().replace("-", "").take(12)}" }
        val docRef = projectsCol().document(docId)
        val payload = hashMapOf<String, Any>(
            "name" to project.name.trim().take(140),
            "date" to project.date.trim().take(20),
            "type" to project.type.trim().take(80),
            "k" to project.k.coerceIn(0, 100000),
            "roundNumber" to project.roundNumber.coerceIn(1, 10000),
            "cycleName" to project.cycleName.trim().ifBlank { "الدورة ${project.roundNumber}" }.take(120),
            "note" to project.note.trim().take(1000),
            "tg" to project.tg.take(30),
            "mode" to if (project.mode == "only") "only" else "prio",
            "totalBeneficiaries" to project.totalBeneficiaries.coerceIn(0, 100000),
            "deliveredCount" to project.deliveredCount.coerceIn(0, 100000),
            "schemaVersion" to project.schemaVersion.coerceIn(2, 1000),
            "customFields" to sanitizeCustomFields(project.customFields),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        val queued = if (isNew) {
            payload["createdAt"] = FieldValue.serverTimestamp()
            val q = awaitWrite(docRef.set(payload), "projects/$docId", OperationType.CREATE)
            writeAuditLog(actorUid, actorEmail, "إضافة مشروع", project.name)
            q
        } else {
            val q = awaitWrite(docRef.update(payload), "projects/$docId", OperationType.UPDATE)
            writeAuditLog(actorUid, actorEmail, "تعديل مشروع", project.name)
            q
        }
        WriteOutcome(docId, queued)
    }.fold(
        onSuccess = { Result.success(it) },
        onFailure = { err ->
            handleFirestoreError(err, OperationType.WRITE, "projects/${project.docId}")
            Result.failure(unwrapFirestoreError(err))
        }
    )

    suspend fun deleteProject(
        project: Project,
        projectEntries: List<ProjectEntry>,
        actorUid: String,
        actorEmail: String
    ): Result<WriteOutcome<Unit>> = runCatching {
        val ops = mutableListOf<(com.google.firebase.firestore.WriteBatch) -> Unit>()
        projectEntries.forEach { entry ->
            ops.add { batch -> batch.delete(entriesCol().document(entry.docId)) }
        }
        ops.add { batch -> batch.delete(projectsCol().document(project.docId)) }
        val queued = commitInChunks(ops, "projects/${project.docId}", OperationType.DELETE)
        writeAuditLog(actorUid, actorEmail, "حذف مشروع", project.name)
        WriteOutcome(Unit, queued)
    }.fold(
        onSuccess = { Result.success(it) },
        onFailure = { err ->
            handleFirestoreError(err, OperationType.DELETE, "projects/${project.docId}")
            Result.failure(unwrapFirestoreError(err))
        }
    )

    suspend fun addBeneficiariesToProject(
        project: Project,
        familiesToAdd: List<Family>,
        existingEntries: List<ProjectEntry>,
        actorUid: String,
        actorEmail: String
    ): Result<WriteOutcome<Int>> = runCatching {
        val existingNs = existingEntries.map { it.familyN }.toSet()
        val uniqueNew = familiesToAdd.filter { it.n !in existingNs }.distinctBy { it.n }
        if (uniqueNew.isEmpty()) return@runCatching WriteOutcome(0, false)

        val today = CampLogic.todayIso()
        val ops = mutableListOf<(com.google.firebase.firestore.WriteBatch) -> Unit>()
        uniqueNew.forEach { fam ->
            val famDocId = fam.docId.ifBlank { fam.n.toString() }
            val entryId = "${project.docId}_${fam.n}_${UUID.randomUUID().toString().take(4)}"
                .replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            val map = hashMapOf<String, Any>(
                "projectId" to project.docId,
                "familyDocId" to famDocId,
                "familyN" to fam.n,
                "familyName" to fam.name.trim().take(140),
                "familyNationalId" to CampLogic.digitsOnly(fam.id).take(40),
                "familySize" to fam.effectiveSize.coerceIn(0, 200),
                "got" to false,
                "gotAt" to "",
                "recipientType" to "",
                "proxyName" to "",
                "proxyNationalId" to "",
                "proxyRelation" to "",
                "aidItem" to project.type.ifBlank { "مساعدة" }.take(120),
                "quantity" to 1,
                "unit" to "طرد",
                "notes" to "",
                "addedAt" to today,
                "schemaVersion" to 2,
                "customFields" to emptyMap<String, String>(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ops.add { batch -> batch.set(entriesCol().document(entryId), map) }
        }
        val newTotal = existingEntries.size + uniqueNew.size
        val delivered = existingEntries.count { it.got }
        ops.add { batch ->
            batch.update(
                projectsCol().document(project.docId),
                mapOf(
                    "totalBeneficiaries" to newTotal,
                    "deliveredCount" to delivered,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        val queued = commitInChunks(ops, "project_entries", OperationType.WRITE)
        writeAuditLog(actorUid, actorEmail, "إضافة مستفيدين (${uniqueNew.size})", project.name)
        WriteOutcome(uniqueNew.size, queued)
    }.fold(
        onSuccess = { Result.success(it) },
        onFailure = { err ->
            handleFirestoreError(err, OperationType.WRITE, "project_entries")
            Result.failure(unwrapFirestoreError(err))
        }
    )

    suspend fun removeBeneficiaryFromProject(
        project: Project,
        entry: ProjectEntry,
        currentProjectEntries: List<ProjectEntry>,
        actorUid: String,
        actorEmail: String
    ): Result<WriteOutcome<Unit>> = runCatching {
        val remaining = currentProjectEntries.filter { it.docId != entry.docId }
        val batch = db.batch()
        batch.delete(entriesCol().document(entry.docId))
        batch.update(
            projectsCol().document(project.docId),
            mapOf(
                "totalBeneficiaries" to remaining.size,
                "deliveredCount" to remaining.count { it.got },
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        val queued = awaitWrite(batch.commit(), "project_entries/${entry.docId}", OperationType.DELETE)
        writeAuditLog(actorUid, actorEmail, "إزالة مستفيد", "${entry.familyName} - ${project.name}")
        WriteOutcome(Unit, queued)
    }.fold(
        onSuccess = { Result.success(it) },
        onFailure = { err ->
            handleFirestoreError(err, OperationType.DELETE, "project_entries/${entry.docId}")
            Result.failure(unwrapFirestoreError(err))
        }
    )

    private suspend fun commitDeliveryBatch(
        entryRef: DocumentReference,
        projRef: DocumentReference,
        entry: ProjectEntry,
        got: Boolean,
        currentProjectEntries: List<ProjectEntry>,
        entryUpdate: Map<String, Any?>
    ): Boolean {
        val delta = when {
            !entry.got && got -> 1L
            entry.got && !got && currentProjectEntries.any { it.got } -> -1L
            else -> 0L
        }
        val batch = db.batch()
        batch.update(entryRef, entryUpdate)
        if (delta != 0L) {
            batch.update(
                projRef,
                mapOf(
                    "deliveredCount" to FieldValue.increment(delta),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        return awaitWrite(batch.commit(), entryRef.path, OperationType.UPDATE)
    }

    suspend fun recordDelivery(
        project: Project,
        entry: ProjectEntry,
        currentProjectEntries: List<ProjectEntry>,
        got: Boolean,
        recipientType: RecipientType,
        proxyName: String,
        proxyNationalId: String,
        proxyRelation: String,
        aidItem: String,
        quantity: Int,
        unit: String,
        notes: String,
        actorUid: String,
        actorEmail: String,
        actorName: String,
        preventDuplicateOverwrite: Boolean = false
    ): Result<WriteOutcome<Unit>> {
        return try {
            val cleanProxyName = if (got && recipientType == RecipientType.PROXY) proxyName.trim().take(120) else ""
            if (got && recipientType == RecipientType.PROXY && cleanProxyName.isBlank()) {
                throw IllegalArgumentException("يرجى إدخال اسم المستلم بالإنابة")
            }
            val gotAt = if (got) CampLogic.todayIso() else ""
            val cleanActorName = actorName.trim().ifBlank { actorEmail.substringBefore('@') }.take(120)
            val entryUpdate = hashMapOf<String, Any?>(
                "got" to got,
                "gotAt" to gotAt,
                "recipientType" to if (got) recipientType.code else "",
                "proxyName" to cleanProxyName,
                "proxyNationalId" to if (got && recipientType == RecipientType.PROXY) CampLogic.digitsOnly(proxyNationalId).take(40) else "",
                "proxyRelation" to if (got && recipientType == RecipientType.PROXY) proxyRelation.trim().take(60) else "",
                "aidItem" to aidItem.trim().ifBlank { project.type.ifBlank { "مساعدة" } }.take(120),
                "quantity" to quantity.coerceIn(1, 10000),
                "unit" to unit.trim().ifBlank { "طرد" }.take(40),
                "notes" to notes.trim().take(500),
                "deliveredTimestamp" to if (got) FieldValue.serverTimestamp() else null,
                "deliveredByUid" to if (got) actorUid.take(128) else "",
                "deliveredByEmail" to if (got) actorEmail.trim().take(180) else "",
                "deliveredByName" to if (got) cleanActorName else "",
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val entryRef = entriesCol().document(entry.docId)
            val projRef = projectsCol().document(project.docId)

            val queuedOffline = if (!isNetworkValidated()) {
                // Skip runTransaction when offline or on an unvalidated network to avoid long hangs
                commitDeliveryBatch(entryRef, projRef, entry, got, currentProjectEntries, entryUpdate)
            } else {
                try {
                    db.runTransaction { tx ->
                        val entrySnap = tx.get(entryRef)
                        if (!entrySnap.exists()) {
                            throw IllegalStateException("لم يعد هذا المستفيد موجوداً في المشروع")
                        }
                        val projSnap = tx.get(projRef)
                        val prevGot = entrySnap.getBoolean("got") == true
                        if (preventDuplicateOverwrite && got && prevGot) {
                            val prevBy = entrySnap.getString("deliveredByName").orEmpty()
                                .ifBlank { entrySnap.getString("deliveredByEmail").orEmpty() }
                            throw IllegalStateException(
                                if (prevBy.isNotBlank()) "تم تسليم هذه الأسرة مسبقاً بواسطة $prevBy"
                                else "تم تسليم هذه الأسرة مسبقاً من مستخدم آخر"
                            )
                        }
                        val delta = when {
                            !prevGot && got -> 1L
                            prevGot && !got -> -1L
                            else -> 0L
                        }
                        tx.update(entryRef, entryUpdate)
                        if (projSnap.exists() && delta != 0L) {
                            val currentDelivered = projSnap.getLong("deliveredCount") ?: 0L
                            val nextDelivered = (currentDelivered + delta).coerceIn(0L, 100_000L)
                            tx.update(
                                projRef,
                                mapOf(
                                    "deliveredCount" to nextDelivered,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                        null
                    }.await()
                    false
                } catch (txErr: FirebaseFirestoreException) {
                    if (txErr.code != FirebaseFirestoreException.Code.UNAVAILABLE) {
                        throw txErr
                    }
                    commitDeliveryBatch(entryRef, projRef, entry, got, currentProjectEntries, entryUpdate)
                }
            }

            val label = when {
                !got -> "إلغاء تسليم"
                recipientType == RecipientType.PROXY -> "تسليم بالإنابة ($cleanProxyName)"
                else -> "تسليم للمستفيد نفسه"
            }
            writeAuditLog(actorUid, actorEmail, label, "${entry.familyName} · ${project.name}")
            Result.success(WriteOutcome(Unit, queuedOffline))
        } catch (e: CancellationException) {
            throw e
        } catch (err: Exception) {
            handleFirestoreError(err, OperationType.UPDATE, "project_entries/${entry.docId}")
            Result.failure(unwrapFirestoreError(err))
        }
    }

    suspend fun markAllDeliveredSelf(
        project: Project,
        currentProjectEntries: List<ProjectEntry>,
        actorUid: String,
        actorEmail: String
    ): Result<WriteOutcome<Unit>> = runCatching {
        val pending = currentProjectEntries.filter { !it.got }
        if (pending.isEmpty()) return@runCatching WriteOutcome(Unit, false)
        val today = CampLogic.todayIso()
        val ops = mutableListOf<(com.google.firebase.firestore.WriteBatch) -> Unit>()
        pending.forEach { entry ->
            ops.add { batch ->
                batch.update(
                    entriesCol().document(entry.docId),
                    mapOf(
                        "got" to true,
                        "gotAt" to today,
                        "recipientType" to RecipientType.SELF.code,
                        "proxyName" to "",
                        "proxyNationalId" to "",
                        "proxyRelation" to "",
                        "deliveredTimestamp" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
        }
        ops.add { batch ->
            batch.update(
                projectsCol().document(project.docId),
                mapOf(
                    "totalBeneficiaries" to currentProjectEntries.size,
                    "deliveredCount" to currentProjectEntries.size,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
        val queued = commitInChunks(ops, "project_entries", OperationType.UPDATE)
        writeAuditLog(actorUid, actorEmail, "تسليم الكل (بنفسه)", "${project.name} (${pending.size})")
        WriteOutcome(Unit, queued)
    }.fold(
        onSuccess = { Result.success(it) },
        onFailure = { err ->
            handleFirestoreError(err, OperationType.UPDATE, "project_entries")
            Result.failure(unwrapFirestoreError(err))
        }
    )

    suspend fun uploadInitialSeed(
        actorUid: String,
        actorEmail: String
    ): Result<Pair<Int, Int>> = runCatching {
        val parsed = ExcelParser.parseSeedAsset(context)
        uploadCampData(
            families = parsed.families,
            projects = parsed.projects.orEmpty(),
            replaceExisting = false,
            actorUid = actorUid,
            actorEmail = actorEmail,
            auditAction = "رفع بيانات المخيم الأولية"
        )
        parsed.families.size to (parsed.projects?.size ?: 0)
    }.fold(
        onSuccess = { Result.success(it) },
        onFailure = { err ->
            handleFirestoreError(err, OperationType.WRITE, "seed_upload")
            Result.failure(unwrapFirestoreError(err))
        }
    )

    suspend fun replaceCampDataFromImport(
        families: List<Family>,
        projects: List<SeedOrBackupProject>?,
        actorUid: String,
        actorEmail: String
    ): Result<Unit> = runCatching {
        uploadCampData(
            families = families,
            projects = projects.orEmpty(),
            replaceExisting = true,
            actorUid = actorUid,
            actorEmail = actorEmail,
            auditAction = "استيراد نسخة بيانات (${families.size} أسرة)"
        )
    }.fold(
        onSuccess = { Result.success(Unit) },
        onFailure = { err ->
            handleFirestoreError(err, OperationType.WRITE, "camp_import")
            Result.failure(unwrapFirestoreError(err))
        }
    )

    private suspend fun uploadCampData(
        families: List<Family>,
        projects: List<SeedOrBackupProject>,
        replaceExisting: Boolean,
        actorUid: String,
        actorEmail: String,
        auditAction: String
    ) {
        val ops = mutableListOf<(com.google.firebase.firestore.WriteBatch) -> Unit>()

        if (replaceExisting) {
            if (!hasInternetConnection()) {
                throw IllegalStateException("استبدال بيانات المخيم بالكامل يتطلب اتصالاً بالإنترنت")
            }
            val existingFamIds = familiesCol().get().await().documents.map { it.id }
            val keepFam = families.map { it.docId.ifBlank { it.n.toString() } }.toSet()
            existingFamIds.filter { it !in keepFam }.forEach { id ->
                ops.add { batch -> batch.delete(familiesCol().document(id)) }
            }
            if (projects.isNotEmpty()) {
                val existingEntryIds = entriesCol().get().await().documents.map { it.id }
                val keepEntry = projects.flatMap { p -> p.entries.map { it.docId } }.toSet()
                existingEntryIds.filter { it !in keepEntry }.forEach { id ->
                    ops.add { batch -> batch.delete(entriesCol().document(id)) }
                }
                val existingProjIds = projectsCol().get().await().documents.map { it.id }
                val keepProj = projects.map { it.project.docId }.toSet()
                existingProjIds.filter { it !in keepProj }.forEach { id ->
                    ops.add { batch -> batch.delete(projectsCol().document(id)) }
                }
            }
        }

        families.forEach { fam ->
            val docId = fam.docId.ifBlank { fam.n.toString() }
            val kidsList = fam.kids.take(30).map { k ->
                mapOf(
                    "name" to k.name.trim().take(140),
                    "id" to CampLogic.digitsOnly(k.id).take(40),
                    "dob" to k.dob.trim().take(20),
                    "sex" to if (k.sex == "انثى") "انثى" else "ذكر"
                )
            }
            val famMap = hashMapOf<String, Any>(
                "n" to fam.n.coerceIn(1, 1_000_000),
                "name" to fam.name.trim().take(140),
                "id" to CampLogic.digitsOnly(fam.id).take(40),
                "dob" to fam.dob.trim().take(20),
                "sex" to if (fam.sex == "انثى") "انثى" else "ذكر",
                "status" to fam.status.trim().take(50),
                "wname" to fam.wname.trim().take(140),
                "wid" to CampLogic.digitsOnly(fam.wid).take(40),
                "wdob" to fam.wdob.trim().take(20),
                "m" to fam.m.coerceIn(0, 100),
                "f" to fam.f.coerceIn(0, 100),
                "size" to fam.effectiveSize.coerceIn(0, 200),
                "kids" to kidsList,
                "cat" to fam.cat.trim().take(200),
                "note" to fam.note.trim().take(1000),
                "tel" to CampLogic.digitsOnly(fam.tel).take(30),
                "tel2" to CampLogic.digitsOnly(fam.tel2).take(30),
                "updatedBy" to actorEmail.take(180),
                "schemaVersion" to fam.schemaVersion.coerceIn(2, 1000),
                "customFields" to sanitizeCustomFields(fam.customFields),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ops.add { batch ->
                if (replaceExisting) {
                    batch.set(familiesCol().document(docId), famMap)
                } else {
                    batch.set(familiesCol().document(docId), famMap, SetOptions.merge())
                }
            }
        }

        projects.forEach { (proj, entries) ->
            val projMap = hashMapOf<String, Any>(
                "name" to proj.name.trim().take(140),
                "date" to proj.date.trim().take(20),
                "type" to proj.type.trim().take(80),
                "k" to proj.k.coerceIn(0, 100000),
                "roundNumber" to proj.roundNumber.coerceIn(1, 10000),
                "cycleName" to proj.cycleName.trim().take(120),
                "note" to proj.note.trim().take(1000),
                "tg" to proj.tg.take(30),
                "mode" to if (proj.mode == "only") "only" else "prio",
                "totalBeneficiaries" to entries.size,
                "deliveredCount" to entries.count { it.got },
                "schemaVersion" to proj.schemaVersion.coerceIn(2, 1000),
                "customFields" to sanitizeCustomFields(proj.customFields),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ops.add { batch ->
                if (replaceExisting) {
                    batch.set(projectsCol().document(proj.docId), projMap)
                } else {
                    batch.set(projectsCol().document(proj.docId), projMap, SetOptions.merge())
                }
            }

            entries.forEach { e ->
                val eMap = hashMapOf<String, Any>(
                    "projectId" to proj.docId,
                    "familyDocId" to e.familyDocId.ifBlank { e.familyN.toString() },
                    "familyN" to e.familyN.coerceIn(1, 1_000_000),
                    "familyName" to e.familyName.trim().take(140),
                    "familyNationalId" to CampLogic.digitsOnly(e.familyNationalId).take(40),
                    "familySize" to e.familySize.coerceIn(0, 200),
                    "got" to e.got,
                    "gotAt" to e.gotAt.take(30),
                    "recipientType" to e.recipientType,
                    "proxyName" to e.proxyName.take(120),
                    "proxyNationalId" to e.proxyNationalId.take(40),
                    "proxyRelation" to e.proxyRelation.take(60),
                    "aidItem" to e.aidItem.ifBlank { "مساعدة" }.take(120),
                    "quantity" to e.quantity.coerceIn(1, 10000),
                    "unit" to e.unit.ifBlank { "طرد" }.take(40),
                    "notes" to e.notes.take(500),
                    "addedAt" to e.addedAt.take(30),
                    "schemaVersion" to e.schemaVersion.coerceIn(2, 1000),
                    "customFields" to sanitizeCustomFields(e.customFields),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (e.got) {
                    eMap["deliveredTimestamp"] = FieldValue.serverTimestamp()
                }
                ops.add { batch ->
                    if (replaceExisting) {
                        batch.set(entriesCol().document(e.docId), eMap)
                    } else {
                        batch.set(entriesCol().document(e.docId), eMap, SetOptions.merge())
                    }
                }
            }
        }

        commitInChunks(ops)
        writeAuditLog(actorUid, actorEmail, auditAction, "${families.size} أسرة و ${projects.size} مشروع")
    }

    fun observeCampConfig(): Flow<CampModuleConfig> = callbackFlow {
        val reg = settingsCol().document("camp_modules")
            .addSnapshotListener(MetadataChanges.INCLUDE) { snap, err ->
                if (err != null) {
                    handleFirestoreError(err, OperationType.GET, "app_settings/camp_modules")
                    trySend(CampModuleConfig())
                    return@addSnapshotListener
                }
                val cfg = if (snap != null && snap.exists()) {
                    snap.toObject(CampModuleConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: CampModuleConfig()
                } else {
                    CampModuleConfig()
                }
                trySend(cfg)
            }
        awaitClose { reg.remove() }
    }

    suspend fun saveCampConfig(config: CampModuleConfig): Result<WriteOutcome<Unit>> = runCatching {
        val payload = hashMapOf<String, Any>(
            "schemaVersion" to config.schemaVersion.coerceIn(2, 1000),
            "customFamilyKeys" to config.customFamilyKeys.map { it.trim().take(100) }.filter { it.isNotEmpty() }.distinct().take(40),
            "extraProjectTypes" to config.extraProjectTypes.map { it.trim().take(80) }.filter { it.isNotEmpty() }.distinct().take(40),
            "extraStatuses" to config.extraStatuses.map { it.trim().take(50) }.filter { it.isNotEmpty() }.distinct().take(40),
            "settings" to sanitizeCustomFields(config.settings),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        val queued = awaitWrite(
            settingsCol().document("camp_modules").set(payload, SetOptions.merge()),
            "app_settings/camp_modules",
            OperationType.WRITE
        )
        WriteOutcome(Unit, queued)
    }.fold(
        onSuccess = { Result.success(it) },
        onFailure = { err ->
            handleFirestoreError(err, OperationType.WRITE, "app_settings/camp_modules")
            Result.failure(unwrapFirestoreError(err))
        }
    )

    private suspend fun commitInChunks(
        ops: List<(com.google.firebase.firestore.WriteBatch) -> Unit>,
        path: String = "batch_write",
        op: OperationType = OperationType.WRITE
    ): Boolean {
        if (ops.isEmpty()) return false
        var anyQueued = false
        for (start in ops.indices step 350) {
            val end = minOf(start + 350, ops.size)
            val batch = db.batch()
            for (i in start until end) {
                ops[i](batch)
            }
            if (awaitWrite(batch.commit(), path, op)) {
                anyQueued = true
            }
        }
        return anyQueued
    }

    private fun writeAuditLog(uid: String, email: String, action: String, target: String) {
        if (uid.isBlank()) return
        val payload = hashMapOf<String, Any>(
            "uid" to uid,
            "email" to email.take(180),
            "action" to action.take(120),
            "target" to target.take(200),
            "at" to FieldValue.serverTimestamp()
        )
        auditCol().add(payload).addOnFailureListener { e ->
            Log.w("AidRepository", "Failed to write audit log: ${e.message}")
        }
    }
}
