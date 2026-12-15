package com.example.data.firestore

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.facebook.SyncedFacebookPagePayload
import com.example.model.DailyReport
import com.example.model.FacebookPage
import com.example.model.LiveCloudConfig
import com.example.model.PostRecord
import com.example.model.PostStatus
import com.example.model.RemoteAppRelease
import com.example.model.ReportTrigger
import com.example.model.UserProfile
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

class PagePulseRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUserId: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Vui lòng đăng nhập bằng Google để truy cập dữ liệu.")
        if (expectedUserId != null) {
            check(uid == expectedUserId) { "Phiên tài khoản đã thay đổi; từ chối ghi chéo tài khoản." }
        }
        return uid
    }

    // ---- USER PROFILE & DAILY REPORT SCHEDULE ----

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error -> handleStreamError(error, OperationType.GET, path, uid) }
        )
    }

    suspend fun ensureUserProfile(
        displayName: String,
        email: String?,
        photoUrl: String?,
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            val snapshot = ref.get().await()
            val cleanName = displayName.trim().ifBlank { "Quản trị viên" }.take(100)
            val cleanEmail = email?.trim()?.take(150)?.takeIf { it.isNotEmpty() }
            val cleanPhoto = photoUrl?.trim()?.take(500)?.takeIf { it.isNotEmpty() }

            if (!snapshot.exists()) {
                val createMap = mapOf(
                    "userId" to uid,
                    "displayName" to cleanName,
                    "email" to cleanEmail,
                    "photoUrl" to cleanPhoto,
                    "autoReportEnabled" to true,
                    "reportHour" to 21,
                    "reportMinute" to 0,
                    "twoFactorEnabled" to false,
                    "screenShieldEnabled" to true,
                    "autoLockEnabled" to true,
                    "recoveryCodeCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                ref.set(createMap).await()
            } else {
                val updateMap = mapOf(
                    "displayName" to cleanName,
                    "email" to cleanEmail,
                    "photoUrl" to cleanPhoto,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                ref.update(updateMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateSecuritySettings(
        twoFactorEnabled: Boolean,
        screenShieldEnabled: Boolean,
        autoLockEnabled: Boolean,
        recoveryCodeCount: Int,
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            ref.update(
                mapOf(
                    "twoFactorEnabled" to twoFactorEnabled,
                    "screenShieldEnabled" to screenShieldEnabled,
                    "autoLockEnabled" to autoLockEnabled,
                    "recoveryCodeCount" to recoveryCodeCount.coerceIn(0, 8).toLong(),
                    "updatedAt" to FieldValue.serverTimestamp(),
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

    suspend fun updateAutoReportSchedule(
        enabled: Boolean,
        hour: Int,
        minute: Int,
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid)
            docPath = ref.path
            ref.update(
                mapOf(
                    "autoReportEnabled" to enabled,
                    "reportHour" to hour.coerceIn(0, 23),
                    "reportMinute" to minute.coerceIn(0, 59),
                    "updatedAt" to FieldValue.serverTimestamp(),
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

    // ---- FACEBOOK PAGES ----

    fun observePages(userId: String): Flow<List<FacebookPage>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/pages"
        emitAll(
            db.collection("users").document(uid).collection("pages")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(FacebookPage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.followersCount }
                }
                .catch { error -> handleStreamError(error, OperationType.LIST, path, uid) }
        )
    }

    suspend fun getPagesOnce(userId: String): Result<List<FacebookPage>> {
        val path = "users/$userId/pages"
        return try {
            val uid = requireUserId(userId)
            val snap = db.collection("users").document(uid).collection("pages").get().await()
            val pages = snap.toObjects(FacebookPage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { it.followersCount }
            Result.success(pages)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun upsertFacebookPage(payload: SyncedFacebookPagePayload): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/pages/${payload.fbPageId}"
        return try {
            val uid = requireUserId()
            val safeDocId = sanitizeDocId(payload.fbPageId)
            val ref = db.collection("users").document(uid).collection("pages").document(safeDocId)
            docPath = ref.path
            val existingSnap = ref.get().await()
            val cleanAvatar = payload.avatarUrl.trim().take(500).takeIf { it.isNotEmpty() }
            val nowMs = System.currentTimeMillis()

            if (!existingSnap.exists()) {
                val createMap = mapOf(
                    "userId" to uid,
                    "fbPageId" to safeDocId,
                    "name" to payload.name.trim().ifBlank { "Trang $safeDocId" }.take(120),
                    "category" to payload.category.trim().take(100),
                    "avatarUrl" to cleanAvatar,
                    "followersCount" to payload.followersCount.coerceIn(0L, 1_000_000_000L),
                    "fansCount" to payload.fansCount.coerceIn(0L, 1_000_000_000L),
                    "dailyReach" to payload.dailyReach.coerceIn(0L, 1_000_000_000L),
                    "dailyLikes" to payload.dailyLikes.coerceIn(0L, 1_000_000_000L),
                    "dailyComments" to payload.dailyComments.coerceIn(0L, 1_000_000_000L),
                    "dailyShares" to payload.dailyShares.coerceIn(0L, 1_000_000_000L),
                    "engagementRate" to payload.engagementRate.coerceIn(0.0, 1000.0),
                    "recentPostCount" to payload.recentPostCount.coerceIn(0L, 10_000L),
                    "selectedForBroadcast" to true,
                    "lastSyncedAt" to nowMs,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                ref.set(createMap).await()
            } else {
                val updateMap = mapOf(
                    "name" to payload.name.trim().ifBlank { "Trang $safeDocId" }.take(120),
                    "category" to payload.category.trim().take(100),
                    "avatarUrl" to cleanAvatar,
                    "followersCount" to payload.followersCount.coerceIn(0L, 1_000_000_000L),
                    "fansCount" to payload.fansCount.coerceIn(0L, 1_000_000_000L),
                    "dailyReach" to payload.dailyReach.coerceIn(0L, 1_000_000_000L),
                    "dailyLikes" to payload.dailyLikes.coerceIn(0L, 1_000_000_000L),
                    "dailyComments" to payload.dailyComments.coerceIn(0L, 1_000_000_000L),
                    "dailyShares" to payload.dailyShares.coerceIn(0L, 1_000_000_000L),
                    "engagementRate" to payload.engagementRate.coerceIn(0.0, 1000.0),
                    "recentPostCount" to payload.recentPostCount.coerceIn(0L, 10_000L),
                    "lastSyncedAt" to nowMs,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                ref.update(updateMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun togglePageBroadcastSelection(pageDocId: String, selected: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/pages/$pageDocId"
        return try {
            val uid = requireUserId()
            require(pageDocId.isNotBlank()) { "Thiếu mã trang." }
            val ref = db.collection("users").document(uid).collection("pages").document(pageDocId)
            docPath = ref.path
            ref.update(
                mapOf(
                    "selectedForBroadcast" to selected,
                    "updatedAt" to FieldValue.serverTimestamp(),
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

    suspend fun deleteFacebookPage(pageDocId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/pages/$pageDocId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("pages").document(pageDocId)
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

    // ---- POSTS & WEEKLY SCHEDULE ----

    fun observePosts(userId: String): Flow<List<PostRecord>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/posts"
        emitAll(
            db.collection("users").document(uid).collection("posts")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(PostRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.scheduledTimeMillis.takeIf { ts -> ts > 0L } ?: (it.createdAt?.toDate()?.time ?: 0L) }
                }
                .catch { error -> handleStreamError(error, OperationType.LIST, path, uid) }
        )
    }

    suspend fun createPostRecord(
        title: String,
        content: String,
        hashtags: String,
        status: PostStatus,
        scheduledTimeMillis: Long,
        dayLabel: String,
        targetPageIds: List<String>,
        targetPageNames: List<String>,
        publishedCount: Int,
        failedCount: Int,
        aiGenerated: Boolean,
        tone: String,
        publishNote: String,
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/posts"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("posts").document()
            docPath = ref.path
            val payload = mapOf(
                "userId" to uid,
                "title" to title.trim().ifBlank { "Bài đăng Facebook" }.take(160),
                "content" to content.trim().ifBlank { "Nội dung bài đăng" }.take(10_000),
                "hashtags" to hashtags.trim().take(500),
                "status" to status.name,
                "scheduledTimeMillis" to scheduledTimeMillis.coerceAtLeast(0L),
                "dayLabel" to dayLabel.trim().take(40),
                "targetPageIds" to targetPageIds.take(50),
                "targetPageNames" to targetPageNames.take(50),
                "publishedCount" to publishedCount.coerceIn(0, 50).toLong(),
                "failedCount" to failedCount.coerceIn(0, 50).toLong(),
                "aiGenerated" to aiGenerated,
                "tone" to tone.trim().take(50),
                "publishNote" to publishNote.trim().take(500),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updatePostPublishResult(
        postId: String,
        status: PostStatus,
        scheduledTimeMillis: Long,
        publishedCount: Int,
        failedCount: Int,
        publishNote: String,
        targetPageIds: List<String>,
        targetPageNames: List<String>,
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/posts/$postId"
        return try {
            val uid = requireUserId()
            require(postId.isNotBlank()) { "Thiếu ID bài đăng." }
            val ref = db.collection("users").document(uid).collection("posts").document(postId)
            docPath = ref.path
            ref.update(
                mapOf(
                    "status" to status.name,
                    "scheduledTimeMillis" to scheduledTimeMillis.coerceAtLeast(0L),
                    "publishedCount" to publishedCount.coerceIn(0, 50).toLong(),
                    "failedCount" to failedCount.coerceIn(0, 50).toLong(),
                    "publishNote" to publishNote.trim().take(500),
                    "targetPageIds" to targetPageIds.take(50),
                    "targetPageNames" to targetPageNames.take(50),
                    "updatedAt" to FieldValue.serverTimestamp(),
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

    suspend fun deletePost(postId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/posts/$postId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("posts").document(postId)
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

    // ---- DAILY REPORTS ----

    fun observeReports(userId: String): Flow<List<DailyReport>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/reports"
        emitAll(
            db.collection("users").document(uid).collection("reports")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(DailyReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.dateKey }
                }
                .catch { error -> handleStreamError(error, OperationType.LIST, path, uid) }
        )
    }

    suspend fun upsertDailyReport(
        dateKey: String,
        totalPages: Int,
        totalFollowers: Long,
        totalReach: Long,
        totalInteractions: Long,
        avgEngagementRate: Double,
        topPageName: String,
        aiSummary: String,
        aiRecommendations: List<String>,
        triggeredBy: ReportTrigger,
    ): Result<Unit> {
        val reportId = sanitizeDocId("report_$dateKey")
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/reports/$reportId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("reports").document(reportId)
            docPath = ref.path
            val snap = ref.get().await()
            val cleanSummary = aiSummary.trim().ifBlank { "Đã hoàn tất tổng hợp dữ liệu ngày $dateKey." }.take(6000)
            val cleanRecs = aiRecommendations.map { it.trim() }.filter { it.isNotBlank() }.take(10)

            if (!snap.exists()) {
                val createMap = mapOf(
                    "userId" to uid,
                    "dateKey" to dateKey.trim().take(20),
                    "totalPages" to totalPages.coerceIn(0, 500).toLong(),
                    "totalFollowers" to totalFollowers.coerceIn(0L, 10_000_000_000L),
                    "totalReach" to totalReach.coerceIn(0L, 10_000_000_000L),
                    "totalInteractions" to totalInteractions.coerceIn(0L, 10_000_000_000L),
                    "avgEngagementRate" to avgEngagementRate.coerceIn(0.0, 1000.0),
                    "topPageName" to topPageName.trim().take(120),
                    "aiSummary" to cleanSummary,
                    "aiRecommendations" to cleanRecs,
                    "triggeredBy" to triggeredBy.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                ref.set(createMap).await()
            } else {
                val updateMap = mapOf(
                    "totalPages" to totalPages.coerceIn(0, 500).toLong(),
                    "totalFollowers" to totalFollowers.coerceIn(0L, 10_000_000_000L),
                    "totalReach" to totalReach.coerceIn(0L, 10_000_000_000L),
                    "totalInteractions" to totalInteractions.coerceIn(0L, 10_000_000_000L),
                    "avgEngagementRate" to avgEngagementRate.coerceIn(0.0, 1000.0),
                    "topPageName" to topPageName.trim().take(120),
                    "aiSummary" to cleanSummary,
                    "aiRecommendations" to cleanRecs,
                    "triggeredBy" to triggeredBy.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                ref.update(updateMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteReport(reportId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/reports/$reportId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("reports").document(reportId)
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

    // ---- REMOTE APP RELEASE & LIVE CLOUD CONFIG (READ-ONLY REAL-TIME) ----

    fun observeLatestRemoteRelease(): Flow<RemoteAppRelease?> = flow {
        if (auth.currentUser == null) {
            emit(null)
            return@flow
        }
        emitAll(
            db.collection("app_releases").document("android_latest")
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(RemoteAppRelease::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    if (error is CancellationException) throw error
                    emit(null)
                }
        )
    }

    fun observeLiveCloudConfig(): Flow<LiveCloudConfig?> = flow {
        if (auth.currentUser == null) {
            emit(null)
            return@flow
        }
        emitAll(
            db.collection("app_config").document("live_sync")
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(LiveCloudConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    if (error is CancellationException) throw error
                    emit(null)
                }
        )
    }

    suspend fun fetchLatestRemoteRelease(): Result<RemoteAppRelease?> {
        val docPath = "app_releases/android_latest"
        return try {
            if (auth.currentUser == null) return Result.success(null)
            val snapshot = db.collection("app_releases").document("android_latest").get().await()
            if (!snapshot.exists()) return Result.success(null)
            val release = snapshot.toObject(RemoteAppRelease::class.java)
            Result.success(release)
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ||
                e.code == FirebaseFirestoreException.Code.NOT_FOUND
            ) {
                Result.success(null)
            } else {
                handleFirestoreError(e, OperationType.GET, docPath)
                Result.failure(e)
            }
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docPath)
            Result.failure(e)
        }
    }

    private fun handleStreamError(
        error: Throwable,
        operationType: OperationType,
        path: String,
        uid: String,
    ): Nothing {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw error
    }

    private fun sanitizeDocId(raw: String): String {
        val filtered = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        return filtered.ifBlank { "doc_${System.currentTimeMillis()}" }.take(128)
    }
}
