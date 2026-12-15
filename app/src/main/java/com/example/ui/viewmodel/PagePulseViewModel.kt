package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.core.PageTokenVault
import com.example.core.security.SecurityVault
import com.example.core.security.TotpAuthenticator
import com.example.core.security.TwoFactorVerifyResult
import com.example.core.update.RemoteUpdateManager
import com.example.data.ai.AiThinkingLevel
import com.example.data.ai.GeminiContentService
import com.example.data.ai.ThanhTriAiModel
import com.example.data.facebook.FacebookGraphRepository
import com.example.data.firestore.PagePulseRepository
import com.example.model.AppUpdateUiState
import com.example.model.BroadcastSummary
import com.example.model.DailyReport
import com.example.model.FacebookPage
import com.example.model.LiveCloudConfig
import com.example.model.PersonalFacebookProfile
import com.example.model.PostAudienceOption
import com.example.model.PostRecord
import com.example.model.PostStatus
import com.example.model.RemoteUpdatePhase
import com.example.model.RemoteUpdateSource
import com.example.model.ReportTrigger
import com.example.model.UserProfile
import com.example.ui.security.SecurityCenterState
import com.example.worker.AppUpdateCheckWorker
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.install.model.InstallStatus
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

sealed interface DataUiState<out T> {
    data object Loading : DataUiState<Nothing>
    data class Success<T>(val data: T) : DataUiState<T>
    data class Error(val message: String) : DataUiState<Nothing>
}

data class OperationFeedback(
    val isLoading: Boolean = false,
    val message: String? = null,
    val error: String? = null,
)

data class ComposerUiState(
    val title: String = "",
    val content: String = "",
    val hashtags: String = "",
    val topicPrompt: String = "",
    val selectedAudience: PostAudienceOption = PostAudienceOption.PUBLIC,
    val autoShareToStory: Boolean = true,
    val isGeneratingAi: Boolean = false,
    val aiError: String? = null,
    val aiGenerated: Boolean = false,
    val isPublishing: Boolean = false,
    val lastBroadcastSummary: BroadcastSummary? = null,
    val publishError: String? = null,
)

data class WeeklyPlannerUiState(
    val campaignGoal: String = "",
    val brandNiche: String = "",
    val postsPerWeek: Int = 7,
    val isGenerating: Boolean = false,
    val error: String? = null,
    val statusMessage: String? = null,
    val busyPostId: String? = null,
)

class PagePulseViewModel(
    private val appContext: Context,
    private val repository: PagePulseRepository,
    private val fbRepository: FacebookGraphRepository,
    private val tokenVault: PageTokenVault,
    private val securityVault: SecurityVault,
    private val aiService: GeminiContentService,
    private val currentUserId: String,
    private val currentUserEmail: String,
    private val scheduleDailyWorker: (Boolean, Int, Int) -> Unit,
    private val scheduleUpdateWorker: (Boolean, Boolean) -> Unit,
) : ViewModel() {

    val userProfile: StateFlow<DataUiState<UserProfile?>> = repository.observeUserProfile(currentUserId)
        .map<UserProfile?, DataUiState<UserProfile?>> { DataUiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreErrorOrRethrow(error)
            Log.w(TAG, "Error observing user profile", root)
            emit(DataUiState.Error(root.message ?: "Không thể tải hồ sơ người dùng."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), DataUiState.Loading)

    val pagesState: StateFlow<DataUiState<List<FacebookPage>>> = repository.observePages(currentUserId)
        .map<List<FacebookPage>, DataUiState<List<FacebookPage>>> { DataUiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreErrorOrRethrow(error)
            Log.w(TAG, "Error observing Facebook pages", root)
            emit(DataUiState.Error(root.message ?: "Không thể tải danh sách trang Facebook."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), DataUiState.Loading)

    val postsState: StateFlow<DataUiState<List<PostRecord>>> = repository.observePosts(currentUserId)
        .map<List<PostRecord>, DataUiState<List<PostRecord>>> { DataUiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreErrorOrRethrow(error)
            Log.w(TAG, "Error observing posts", root)
            emit(DataUiState.Error(root.message ?: "Không thể tải danh sách bài đăng."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), DataUiState.Loading)

    val reportsState: StateFlow<DataUiState<List<DailyReport>>> = repository.observeReports(currentUserId)
        .map<List<DailyReport>, DataUiState<List<DailyReport>>> { DataUiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreErrorOrRethrow(error)
            Log.w(TAG, "Error observing daily reports", root)
            emit(DataUiState.Error(root.message ?: "Không thể tải báo cáo hàng ngày."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), DataUiState.Loading)

    private val _selectedAiModel = MutableStateFlow(tokenVault.getSelectedAiModel(currentUserId))
    val selectedAiModel: StateFlow<ThanhTriAiModel> = _selectedAiModel.asStateFlow()

    private val _selectedThinkingLevel = MutableStateFlow(tokenVault.getSelectedThinkingLevel(currentUserId))
    val selectedThinkingLevel: StateFlow<AiThinkingLevel> = _selectedThinkingLevel.asStateFlow()

    private val _personalProfile = MutableStateFlow<PersonalFacebookProfile?>(null)
    val personalProfile: StateFlow<PersonalFacebookProfile?> = _personalProfile.asStateFlow()

    private val _storedPageTokenIds = MutableStateFlow(tokenVault.getStoredPageTokenIds(currentUserId))
    val storedPageTokenIds: StateFlow<Set<String>> = _storedPageTokenIds.asStateFlow()

    private val _pageActionState = MutableStateFlow(OperationFeedback())
    val pageActionState: StateFlow<OperationFeedback> = _pageActionState.asStateFlow()

    private val _composerState = MutableStateFlow(ComposerUiState())
    val composerState: StateFlow<ComposerUiState> = _composerState.asStateFlow()

    private val _weeklyState = MutableStateFlow(WeeklyPlannerUiState())
    val weeklyState: StateFlow<WeeklyPlannerUiState> = _weeklyState.asStateFlow()

    private val _reportActionState = MutableStateFlow(OperationFeedback())
    val reportActionState: StateFlow<OperationFeedback> = _reportActionState.asStateFlow()

    private val _tokenRefreshTick = MutableStateFlow(0)
    val tokenRefreshTick: StateFlow<Int> = _tokenRefreshTick.asStateFlow()

    private val initialBiometricEnabled = securityVault.isBiometricEnabled(currentUserId)
    private val _securityState = MutableStateFlow(
        SecurityCenterState(
            hardwareLevel = securityVault.hardwareSecurityLevel(),
            twoFactorEnabled = securityVault.isTwoFactorEnabledLocally(currentUserId),
            biometricEnabled = initialBiometricEnabled,
            autoLockEnabled = securityVault.isAutoLockEnabled(currentUserId),
            remainingRecoveryCodes = 0,
        )
    )
    val securityState: StateFlow<SecurityCenterState> = _securityState.asStateFlow()

    private val _biometricUnlocked = MutableStateFlow(!initialBiometricEnabled)
    val biometricUnlocked: StateFlow<Boolean> = _biometricUnlocked.asStateFlow()

    private val _twoFactorUnlocked = MutableStateFlow(!_securityState.value.twoFactorEnabled)
    val twoFactorUnlocked: StateFlow<Boolean> = _twoFactorUnlocked.asStateFlow()

    private val _gateError = MutableStateFlow<String?>(null)
    val gateError: StateFlow<String?> = _gateError.asStateFlow()

    private val _lockoutSeconds = MutableStateFlow(securityVault.getLockoutRemainingSeconds(currentUserId))
    val lockoutSeconds: StateFlow<Long> = _lockoutSeconds.asStateFlow()

    private val _appUpdateState = MutableStateFlow(
        AppUpdateUiState(
            autoUpdateEnabled = tokenVault.isAutoUpdateEnabled(),
            wifiOnlyEnabled = tokenVault.isWifiOnlyUpdate(),
            githubRepoSlug = tokenVault.getGitHubRepoSlug(),
            customFeedUrl = tokenVault.getCustomUpdateFeedUrl(),
            currentVersionCode = BuildConfig.VERSION_CODE,
            currentVersionName = BuildConfig.VERSION_NAME,
            lastCheckedAtMillis = tokenVault.getLastUpdateCheckMillis(),
        )
    )
    val appUpdateState: StateFlow<AppUpdateUiState> = _appUpdateState.asStateFlow()

    private var cachedPlayUpdateInfo: AppUpdateInfo? = null
    private var autoStartedPlaySession: Boolean = false

    init {
        loadEncryptedLocalState()
        bootstrapUserProfile()
        bootstrapRemoteAutoUpdater()
    }

    private fun loadEncryptedLocalState() {
        viewModelScope.launch(Dispatchers.IO) {
            val profile = tokenVault.getPersonalProfile(currentUserId)
            val recoveryCount = securityVault.remainingRecoveryCodeCount(currentUserId)
            val tokenIds = tokenVault.getStoredPageTokenIds(currentUserId)
            _personalProfile.value = profile
            _storedPageTokenIds.value = tokenIds
            _securityState.update { it.copy(remainingRecoveryCodes = recoveryCount) }
        }
    }

    private fun bootstrapUserProfile() {
        viewModelScope.launch {
            val user = Firebase.auth.currentUser ?: return@launch
            repository.ensureUserProfile(
                displayName = user.displayName ?: user.email?.substringBefore("@") ?: "Quản trị viên",
                email = user.email,
                photoUrl = user.photoUrl?.toString(),
            )
            // Schedule WorkManager only when schedule settings actually change
            userProfile
                .map { (it as? DataUiState.Success)?.data }
                .distinctUntilChangedBy { profile ->
                    if (profile == null) null
                    else Triple(profile.autoReportEnabled, profile.reportHour, profile.reportMinute)
                }
                .collect { profile ->
                    if (profile != null) {
                        scheduleDailyWorker(
                            profile.autoReportEnabled,
                            profile.reportHour,
                            profile.reportMinute
                        )
                    }
                }
        }
    }

    fun selectAiModel(model: ThanhTriAiModel) {
        tokenVault.saveSelectedAiModel(currentUserId, model)
        _selectedAiModel.value = model
    }

    fun selectAiThinkingLevel(level: AiThinkingLevel) {
        tokenVault.saveSelectedThinkingLevel(currentUserId, level)
        _selectedThinkingLevel.value = level
    }

    fun hasDeviceToken(fbPageId: String): Boolean = fbPageId in _storedPageTokenIds.value

    fun clearPageActionFeedback() {
        _pageActionState.value = OperationFeedback()
    }

    fun clearReportActionFeedback() {
        _reportActionState.value = OperationFeedback()
    }

    // ---- CONNECT & SYNC FACEBOOK PAGES + ADMIN PERSONAL PROFILE ----

    fun importPagesWithUserToken(userAccessToken: String, onCompleted: () -> Unit = {}) {
        viewModelScope.launch {
            _pageActionState.value = OperationFeedback(isLoading = true)
            val result = fbRepository.discoverAccountAndPages(userAccessToken)
            result.fold(
                onSuccess = { discovered ->
                    discovered.personalProfile?.let { prof ->
                        tokenVault.savePersonalProfile(
                            userId = currentUserId,
                            fbUserId = prof.fbUserId,
                            name = prof.name,
                            avatarUrl = prof.avatarUrl,
                            userAccessToken = prof.userAccessToken,
                            selectedForBroadcast = _personalProfile.value?.selectedForBroadcast ?: true,
                        )
                        _personalProfile.value = tokenVault.getPersonalProfile(currentUserId)
                    }

                    var saved = 0
                    var lastErr: String? = null
                    discovered.pages.forEach { payload ->
                        withContext(Dispatchers.IO) {
                            tokenVault.savePageToken(currentUserId, payload.fbPageId, payload.pageAccessToken)
                        }
                        repository.upsertFacebookPage(payload).fold(
                            onSuccess = { saved++ },
                            onFailure = { lastErr = it.localizedMessage }
                        )
                    }
                    _storedPageTokenIds.value = tokenVault.getStoredPageTokenIds(currentUserId)
                    _tokenRefreshTick.update { it + 1 }
                    if (saved > 0 || discovered.personalProfile != null) {
                        val personalNote = discovered.personalProfile?.let { " + Trang cá nhân \"${it.name}\"" }.orEmpty()
                        _pageActionState.value = OperationFeedback(
                            message = "Đã kết nối & mã hóa an toàn $saved Fanpage$personalNote!"
                        )
                        onCompleted()
                    } else {
                        _pageActionState.value = OperationFeedback(
                            error = lastErr ?: "Không thể lưu thông tin trang vào cơ sở dữ liệu."
                        )
                    }
                },
                onFailure = { err ->
                    _pageActionState.value = OperationFeedback(
                        error = err.localizedMessage ?: "Không thể kết nối Facebook Graph API."
                    )
                }
            )
        }
    }

    fun connectPersonalProfile(userAccessToken: String, onCompleted: () -> Unit = {}) {
        viewModelScope.launch {
            _pageActionState.value = OperationFeedback(isLoading = true)
            fbRepository.fetchPersonalProfile(userAccessToken).fold(
                onSuccess = { prof ->
                    tokenVault.savePersonalProfile(
                        userId = currentUserId,
                        fbUserId = prof.fbUserId,
                        name = prof.name,
                        avatarUrl = prof.avatarUrl,
                        userAccessToken = prof.userAccessToken,
                        selectedForBroadcast = true,
                    )
                    _personalProfile.value = tokenVault.getPersonalProfile(currentUserId)
                    _tokenRefreshTick.update { it + 1 }
                    _pageActionState.value = OperationFeedback(
                        message = "Đã kết nối Trang cá nhân quản trị \"${prof.name}\"!"
                    )
                    onCompleted()
                },
                onFailure = { err ->
                    _pageActionState.value = OperationFeedback(
                        error = err.localizedMessage ?: "Không thể xác thực Trang cá nhân Facebook."
                    )
                }
            )
        }
    }

    fun togglePersonalProfileForBroadcast() {
        val current = _personalProfile.value ?: return
        val next = !current.selectedForBroadcast
        tokenVault.setPersonalProfileSelectedForBroadcast(currentUserId, next)
        _personalProfile.value = tokenVault.getPersonalProfile(currentUserId)
    }

    fun removePersonalProfile() {
        val name = _personalProfile.value?.name ?: "Trang cá nhân"
        tokenVault.removePersonalProfile(currentUserId)
        _personalProfile.value = null
        _pageActionState.value = OperationFeedback(message = "Đã ngắt kết nối \"$name\".")
    }

    fun connectSinglePage(pageId: String, pageAccessToken: String, onCompleted: () -> Unit = {}) {
        viewModelScope.launch {
            _pageActionState.value = OperationFeedback(isLoading = true)
            val result = fbRepository.connectSinglePage(pageId, pageAccessToken)
            result.fold(
                onSuccess = { payload ->
                    withContext(Dispatchers.IO) {
                        tokenVault.savePageToken(currentUserId, payload.fbPageId, payload.pageAccessToken)
                    }
                    repository.upsertFacebookPage(payload).fold(
                        onSuccess = {
                            _storedPageTokenIds.value = tokenVault.getStoredPageTokenIds(currentUserId)
                            _tokenRefreshTick.update { it + 1 }
                            _pageActionState.value = OperationFeedback(
                                message = "Đã kết nối trang \"${payload.name}\" thành công!"
                            )
                            onCompleted()
                        },
                        onFailure = { err ->
                            _pageActionState.value = OperationFeedback(
                                error = err.localizedMessage ?: "Lỗi lưu trang lên Firestore."
                            )
                        }
                    )
                },
                onFailure = { err ->
                    _pageActionState.value = OperationFeedback(
                        error = err.localizedMessage ?: "Xác thực trang Facebook thất bại."
                    )
                }
            )
        }
    }

    fun syncAllPages() {
        val currentPages = (pagesState.value as? DataUiState.Success)?.data.orEmpty()
        if (currentPages.isEmpty()) {
            _pageActionState.value = OperationFeedback(error = "Bạn chưa kết nối trang Facebook nào.")
            return
        }
        viewModelScope.launch {
            _pageActionState.value = OperationFeedback(isLoading = true)
            var syncedCount = 0
            val errors = mutableListOf<String>()
            currentPages.forEach { page ->
                fbRepository.syncPageMetrics(currentUserId, page).fold(
                    onSuccess = { payload ->
                        repository.upsertFacebookPage(payload).onSuccess { syncedCount++ }
                    },
                    onFailure = { err ->
                        errors.add("${page.name}: ${err.localizedMessage ?: "Lỗi"}")
                    }
                )
            }
            _pageActionState.value = if (syncedCount > 0 && errors.isEmpty()) {
                OperationFeedback(message = "Đã đồng bộ dữ liệu thực tế cho $syncedCount trang Facebook.")
            } else if (syncedCount > 0) {
                OperationFeedback(
                    message = "Đã đồng bộ $syncedCount/${currentPages.size} trang. ${errors.firstOrNull().orEmpty()}"
                )
            } else {
                OperationFeedback(error = errors.firstOrNull() ?: "Đồng bộ trang thất bại.")
            }
        }
    }

    fun togglePageForBroadcast(page: FacebookPage) {
        viewModelScope.launch {
            repository.togglePageBroadcastSelection(page.id, !page.selectedForBroadcast)
        }
    }

    fun selectAllPagesForBroadcast(selected: Boolean) {
        val pages = (pagesState.value as? DataUiState.Success)?.data.orEmpty()
        val currentProfile = _personalProfile.value
        if (currentProfile != null && currentProfile.isConnected && currentProfile.selectedForBroadcast != selected) {
            tokenVault.setPersonalProfileSelectedForBroadcast(currentUserId, selected)
            _personalProfile.value = tokenVault.getPersonalProfile(currentUserId)
        }
        viewModelScope.launch {
            pages.forEach { page ->
                if (page.selectedForBroadcast != selected) {
                    repository.togglePageBroadcastSelection(page.id, selected)
                }
            }
        }
    }

    fun removePage(page: FacebookPage) {
        viewModelScope.launch {
            tokenVault.removePageToken(currentUserId, page.fbPageId)
            _storedPageTokenIds.value = tokenVault.getStoredPageTokenIds(currentUserId)
            _tokenRefreshTick.update { it + 1 }
            repository.deleteFacebookPage(page.id).fold(
                onSuccess = {
                    _pageActionState.value = OperationFeedback(message = "Đã ngắt kết nối trang \"${page.name}\".")
                },
                onFailure = { err ->
                    _pageActionState.value = OperationFeedback(error = err.localizedMessage ?: "Không thể xóa trang.")
                }
            )
        }
    }

    // ---- THANH TRI WORKFLOW: COMPOSER & 1-TAP BROADCAST + WEEKLY SCHEDULE ----

    fun updateComposerPrompt(prompt: String) = _composerState.update { it.copy(topicPrompt = prompt, aiError = null) }
    fun updateComposerAudience(audience: PostAudienceOption) = _composerState.update { it.copy(selectedAudience = audience) }
    fun updateAutoShareToStory(enabled: Boolean) = _composerState.update { it.copy(autoShareToStory = enabled) }
    fun updateComposerTitle(title: String) = _composerState.update { it.copy(title = title) }
    fun updateComposerContent(content: String) = _composerState.update { it.copy(content = content, publishError = null) }
    fun updateComposerHashtags(hashtags: String) = _composerState.update { it.copy(hashtags = hashtags) }

    fun generatePostWithAi(attachedBitmap: Bitmap? = null) {
        val state = _composerState.value
        val model = _selectedAiModel.value
        val thinkingLevel = _selectedThinkingLevel.value
        val prompt = state.topicPrompt.trim()
        if (prompt.isBlank() && attachedBitmap == null) {
            _composerState.update { it.copy(aiError = "Hãy nhập hoặc nói yêu cầu chủ đề hoặc chọn ảnh để Thanh Trì AI viết bài.") }
            return
        }
        val selectedChannels = buildList {
            val profile = _personalProfile.value
            if (profile != null && profile.isConnected && profile.selectedForBroadcast) {
                add("Trang cá nhân ${profile.name}")
            }
            val selectedPages = (pagesState.value as? DataUiState.Success)?.data
                ?.filter { it.selectedForBroadcast }
                ?.map { it.name }
                .orEmpty()
            addAll(selectedPages)
        }

        viewModelScope.launch {
            _composerState.update {
                it.copy(
                    isGeneratingAi = true,
                    aiError = null,
                    publishError = null,
                    lastBroadcastSummary = null,
                )
            }
            try {
                val effectivePrompt = prompt.ifBlank { "Viết bài đăng Facebook hấp dẫn dựa trên hình ảnh đính kèm" }
                var lastChunkEmitMs = 0L
                val finalOutput = aiService.generatePostStream(
                    topicPrompt = effectivePrompt,
                    targetPageNames = selectedChannels,
                    audience = state.selectedAudience,
                    selectedModel = model,
                    thinkingLevel = thinkingLevel,
                    attachedBitmap = attachedBitmap,
                    onChunk = { partial ->
                        val now = android.os.SystemClock.uptimeMillis()
                        if (now - lastChunkEmitMs >= 85L) {
                            lastChunkEmitMs = now
                            _composerState.update { it.copy(content = partial, aiGenerated = true) }
                        }
                    }
                )
                if (finalOutput.isBlank()) {
                    _composerState.update {
                        it.copy(isGeneratingAi = false, aiError = "Thanh Trì AI không trả về nội dung. Vui lòng thử lại.")
                    }
                } else {
                    val (bodyText, extractedTags) = splitContentAndHashtags(finalOutput)
                    val derivedTitle = state.title.ifBlank {
                        effectivePrompt.take(70)
                    }
                    _composerState.update {
                        it.copy(
                            isGeneratingAi = false,
                            title = derivedTitle,
                            content = bodyText,
                            hashtags = extractedTags,
                            aiGenerated = true,
                        )
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Thanh Trì AI post generation timed out", e)
                _composerState.update {
                    it.copy(isGeneratingAi = false, aiError = "Thanh Trì AI (${model.displayName}) phản hồi quá lâu. Vui lòng thử lại.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Thanh Trì AI post generation failed", e)
                _composerState.update {
                    it.copy(
                        isGeneratingAi = false,
                        aiError = e.localizedMessage ?: "Không thể gọi Thanh Trì AI. Kiểm tra mạng hoặc cấu hình hệ thống."
                    )
                }
            }
        }
    }

    fun broadcastOneTap(imageUri: Uri? = null) {
        val state = _composerState.value
        val fullCaption = if (state.hashtags.isBlank()) {
            state.content.trim()
        } else {
            "${state.content.trim()}\n\n${state.hashtags.trim()}"
        }
        if (fullCaption.isBlank()) {
            _composerState.update { it.copy(publishError = "Vui lòng nhập nội dung bài đăng trước khi đăng.") }
            return
        }
        val targetPages = (pagesState.value as? DataUiState.Success)?.data
            ?.filter { it.selectedForBroadcast }
            .orEmpty()
        val activePersonalProfile = _personalProfile.value?.takeIf { it.isConnected && it.selectedForBroadcast }

        if (targetPages.isEmpty() && activePersonalProfile == null) {
            _composerState.update {
                it.copy(publishError = "Hãy kết nối và chọn ít nhất 1 Fanpage hoặc Trang cá nhân quản trị để đăng đồng loạt.")
            }
            return
        }

        val totalTargets = targetPages.size + (if (activePersonalProfile != null) 1 else 0)

        viewModelScope.launch {
            _composerState.update { it.copy(isPublishing = true, publishError = null, lastBroadcastSummary = null) }
            val summary = fbRepository.broadcastToPages(
                userId = currentUserId,
                pages = targetPages,
                message = fullCaption,
                imageUri = imageUri,
                scheduledUnixSeconds = null,
                personalProfile = activePersonalProfile,
                audience = state.selectedAudience,
                autoShareToStory = state.autoShareToStory,
            )

            val postStatus = when {
                summary.successCount == totalTargets -> PostStatus.PUBLISHED
                summary.successCount > 0 -> PostStatus.PARTIAL
                else -> PostStatus.FAILED
            }

            val note = buildString {
                append("Đối tượng: ${state.selectedAudience.label}")
                if (state.autoShareToStory) append(" • Tự động Tin (Story)")
                append(" | ")
                append(summary.outcomes.joinToString(" | ") { o ->
                    "${o.pageName}: ${if (o.succeeded) "OK" else o.message}"
                })
            }.take(500)

            val targetIds = buildList {
                if (activePersonalProfile != null) add("personal_${activePersonalProfile.fbUserId}")
                addAll(targetPages.map { it.fbPageId })
            }
            val targetNames = buildList {
                if (activePersonalProfile != null) add("Trang cá nhân: ${activePersonalProfile.name}")
                addAll(targetPages.map { it.name })
            }

            repository.createPostRecord(
                title = state.title.ifBlank { state.content.trim().take(60) },
                content = state.content.trim(),
                hashtags = state.hashtags.trim(),
                status = postStatus,
                scheduledTimeMillis = System.currentTimeMillis(),
                dayLabel = if (activePersonalProfile != null && targetPages.isEmpty()) {
                    "Trang cá nhân"
                } else {
                    "Thanh Tri Workflow"
                },
                targetPageIds = targetIds,
                targetPageNames = targetNames,
                publishedCount = summary.successCount,
                failedCount = summary.failedCount,
                aiGenerated = state.aiGenerated,
                tone = state.selectedAudience.label,
                publishNote = note,
            )

            _composerState.update {
                it.copy(
                    isPublishing = false,
                    lastBroadcastSummary = summary,
                    publishError = if (summary.successCount == 0 && !summary.needsFacebookAppFallback) {
                        summary.outcomes.firstOrNull()?.message ?: "Đăng bài thất bại trên tất cả kênh."
                    } else null
                )
            }
        }
    }

    // ---- THANH TRÌ AI WEEKLY AUTO-SCHEDULER ----

    fun updateWeeklyGoal(goal: String) = _weeklyState.update { it.copy(campaignGoal = goal, error = null) }
    fun updateWeeklyNiche(niche: String) = _weeklyState.update { it.copy(brandNiche = niche, error = null) }
    fun updateWeeklyPostsCount(count: Int) = _weeklyState.update { it.copy(postsPerWeek = count.coerceIn(3, 7)) }
    fun clearWeeklyMessage() = _weeklyState.update { it.copy(statusMessage = null, error = null) }

    fun generateWeeklyScheduleWithAi() {
        val state = _weeklyState.value
        val model = _selectedAiModel.value
        val thinkingLevel = _selectedThinkingLevel.value
        if (state.campaignGoal.trim().isBlank()) {
            _weeklyState.update { it.copy(error = "Hãy nhập hoặc nói mục tiêu nội dung cho tuần này.") }
            return
        }
        val selectedPages = (pagesState.value as? DataUiState.Success)?.data
            ?.filter { it.selectedForBroadcast }
            .orEmpty()
        val allPages = (pagesState.value as? DataUiState.Success)?.data.orEmpty()
        val effectivePages = selectedPages.ifEmpty { allPages }
        val activePersonal = _personalProfile.value?.takeIf { it.isConnected && it.selectedForBroadcast }

        val channelNames = buildList {
            if (activePersonal != null) add("Trang cá nhân ${activePersonal.name}")
            addAll(effectivePages.map { it.name })
        }

        val upcomingDates = buildUpcomingSevenDays()

        viewModelScope.launch {
            _weeklyState.update { it.copy(isGenerating = true, error = null, statusMessage = null) }
            try {
                val planItems = aiService.generateWeeklySchedule(
                    campaignGoal = state.campaignGoal.trim(),
                    brandNiche = state.brandNiche.trim().ifBlank {
                        effectivePages.firstOrNull()?.category?.ifBlank { "Kinh doanh & Thương hiệu" }
                            ?: "Kinh doanh & Thương hiệu"
                    },
                    postsCount = state.postsPerWeek,
                    pageNames = channelNames,
                    upcomingDayLabels = upcomingDates.map { it.second },
                    selectedModel = model,
                    thinkingLevel = thinkingLevel,
                )

                var createdCount = 0
                planItems.forEach { item ->
                    val baseCal = upcomingDates.getOrElse(item.dayIndex) { upcomingDates.first() }.first.clone() as Calendar
                    baseCal.set(Calendar.HOUR_OF_DAY, item.timeHour)
                    baseCal.set(Calendar.MINUTE, item.timeMinute)
                    baseCal.set(Calendar.SECOND, 0)
                    baseCal.set(Calendar.MILLISECOND, 0)

                    repository.createPostRecord(
                        title = item.title,
                        content = item.content,
                        hashtags = item.hashtags,
                        status = PostStatus.SCHEDULED,
                        scheduledTimeMillis = baseCal.timeInMillis,
                        dayLabel = item.dayLabel,
                        targetPageIds = effectivePages.map { it.fbPageId },
                        targetPageNames = channelNames,
                        publishedCount = 0,
                        failedCount = 0,
                        aiGenerated = true,
                        tone = "Thanh Tri AI",
                        publishNote = "Gợi ý Thanh Trì AI (${model.displayName}): ${item.bestReason}".take(500),
                    ).onSuccess { createdCount++ }
                }

                _weeklyState.update {
                    it.copy(
                        isGenerating = false,
                        statusMessage = "Thanh Trì AI (${model.displayName}) đã tự viết và lên lịch $createdCount bài đăng cho cả tuần!"
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Weekly schedule generation timed out", e)
                _weeklyState.update {
                    it.copy(isGenerating = false, error = "Thanh Trì AI phản hồi quá lâu. Hãy thử lại.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Weekly schedule generation failed", e)
                _weeklyState.update {
                    it.copy(
                        isGenerating = false,
                        error = e.localizedMessage ?: "Không thể tạo lịch tuần bằng Thanh Trì AI."
                    )
                }
            }
        }
    }

    fun syncScheduledPostToFacebook(post: PostRecord, publishImmediately: Boolean = false) {
        val allPages = (pagesState.value as? DataUiState.Success)?.data.orEmpty()
        val targetPages = if (post.targetPageIds.isNotEmpty()) {
            allPages.filter { it.fbPageId in post.targetPageIds }.ifEmpty { allPages.filter { it.selectedForBroadcast } }
        } else {
            allPages.filter { it.selectedForBroadcast }.ifEmpty { allPages }
        }
        val activePersonal = if (publishImmediately) {
            _personalProfile.value?.takeIf { it.isConnected && it.selectedForBroadcast }
        } else {
            null
        }
        if (targetPages.isEmpty() && activePersonal == null) {
            _weeklyState.update { it.copy(error = "Chưa có Fanpage hoặc Trang cá nhân nào được kết nối để đẩy bài đăng.") }
            return
        }

        val totalTargets = targetPages.size + (if (activePersonal != null) 1 else 0)

        viewModelScope.launch {
            _weeklyState.update { it.copy(busyPostId = post.id, error = null, statusMessage = null) }
            val nowSec = System.currentTimeMillis() / 1000L
            val targetSec = post.scheduledTimeMillis / 1000L
            val scheduledUnix = if (!publishImmediately && targetSec >= nowSec + 660L) {
                targetSec
            } else {
                null
            }

            val summary = fbRepository.broadcastToPages(
                userId = currentUserId,
                pages = targetPages,
                message = post.fullCaption,
                imageUri = null,
                scheduledUnixSeconds = scheduledUnix,
                personalProfile = activePersonal,
            )

            val newStatus = when {
                summary.successCount == totalTargets && scheduledUnix == null -> PostStatus.PUBLISHED
                summary.successCount == totalTargets -> PostStatus.SCHEDULED
                summary.successCount > 0 -> PostStatus.PARTIAL
                else -> PostStatus.FAILED
            }

            val prefix = if (scheduledUnix != null) "Đã đồng bộ lịch Facebook" else "Đã đăng ngay"
            val note = "$prefix (${summary.successCount}/$totalTargets): " +
                summary.outcomes.joinToString(" | ") { "${it.pageName}: ${if (it.succeeded) "OK" else it.message}" }

            repository.updatePostPublishResult(
                postId = post.id,
                status = newStatus,
                scheduledTimeMillis = post.scheduledTimeMillis,
                publishedCount = summary.successCount,
                failedCount = summary.failedCount,
                publishNote = note.take(500),
                targetPageIds = buildList {
                    if (activePersonal != null) add("personal_${activePersonal.fbUserId}")
                    addAll(targetPages.map { it.fbPageId })
                },
                targetPageNames = buildList {
                    if (activePersonal != null) add("Trang cá nhân: ${activePersonal.name}")
                    addAll(targetPages.map { it.name })
                },
            )

            _weeklyState.update {
                it.copy(
                    busyPostId = null,
                    statusMessage = if (summary.successCount > 0) {
                        "$prefix thành công trên ${summary.successCount}/$totalTargets kênh!"
                    } else null,
                    error = if (summary.successCount == 0) {
                        summary.outcomes.firstOrNull()?.message ?: "Không thể gửi bài lên Facebook."
                    } else null
                )
            }
        }
    }

    fun deletePost(postId: String) {
        viewModelScope.launch {
            repository.deletePost(postId)
        }
    }

    // ---- DAILY AUTOMATED ENGAGEMENT REPORTS ----

    fun generateDailyReportNow(triggeredBy: ReportTrigger = ReportTrigger.MANUAL) {
        val currentPages = (pagesState.value as? DataUiState.Success)?.data.orEmpty()
        val model = _selectedAiModel.value
        if (currentPages.isEmpty()) {
            _reportActionState.value = OperationFeedback(
                error = "Hãy kết nối ít nhất 1 trang Facebook để tạo báo cáo hiệu suất hàng ngày."
            )
            return
        }

        viewModelScope.launch {
            _reportActionState.value = OperationFeedback(isLoading = true)
            try {
                // Step 1: Try refreshing live metrics from Graph API for every page with a device token
                currentPages.forEach { page ->
                    fbRepository.syncPageMetrics(currentUserId, page).onSuccess { synced ->
                        repository.upsertFacebookPage(synced)
                    }
                }
                val freshPages = repository.getPagesOnce(currentUserId).getOrDefault(currentPages)
                val dateKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                val totalFollowers = freshPages.sumOf { it.followersCount }
                val totalReach = freshPages.sumOf { it.dailyReach }
                val totalInteractions = freshPages.sumOf { it.totalInteractions }
                val avgRate = if (freshPages.isNotEmpty()) freshPages.map { it.engagementRate }.average() else 0.0
                val topPageName = freshPages.maxByOrNull { it.totalInteractions }?.name.orEmpty()

                // Step 2: Generate executive analysis & recommendations via Thanh Trì AI
                val aiResult = aiService.generateDailyReportAnalysis(
                    dateKey = dateKey,
                    pages = freshPages,
                    selectedModel = model,
                    thinkingLevel = _selectedThinkingLevel.value,
                )

                // Step 3: Persist in Firestore
                repository.upsertDailyReport(
                    dateKey = dateKey,
                    totalPages = freshPages.size,
                    totalFollowers = totalFollowers,
                    totalReach = totalReach,
                    totalInteractions = totalInteractions,
                    avgEngagementRate = avgRate,
                    topPageName = topPageName,
                    aiSummary = aiResult.summary,
                    aiRecommendations = aiResult.recommendations,
                    triggeredBy = triggeredBy
                ).fold(
                    onSuccess = {
                        _reportActionState.value = OperationFeedback(
                            message = "Đã tạo báo cáo hiệu suất ngày $dateKey với phân tích từ Thanh Trì AI (${model.displayName})!"
                        )
                    },
                    onFailure = { err ->
                        _reportActionState.value = OperationFeedback(
                            error = err.localizedMessage ?: "Không thể lưu báo cáo vào Firestore."
                        )
                    }
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Daily report Thanh Trì AI analysis timed out", e)
                _reportActionState.value = OperationFeedback(
                    error = "Thanh Trì AI phân tích quá lâu. Vui lòng thử lại."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to generate daily report", e)
                _reportActionState.value = OperationFeedback(
                    error = e.localizedMessage ?: "Không thể tạo báo cáo hôm nay."
                )
            }
        }
    }

    fun updateAutoReportSchedule(enabled: Boolean, hour: Int, minute: Int) {
        viewModelScope.launch {
            repository.updateAutoReportSchedule(enabled, hour, minute).fold(
                onSuccess = {
                    scheduleDailyWorker(enabled, hour, minute)
                    val hh = hour.toString().padStart(2, '0')
                    val mm = minute.toString().padStart(2, '0')
                    _reportActionState.value = OperationFeedback(
                        message = if (enabled) {
                            "Đã bật tự động báo cáo hiệu suất lúc $hh:$mm mỗi ngày."
                        } else {
                            "Đã tạm tắt báo cáo tự động hàng ngày."
                        }
                    )
                },
                onFailure = { err ->
                    _reportActionState.value = OperationFeedback(
                        error = err.localizedMessage ?: "Không thể cập nhật lịch báo cáo."
                    )
                }
            )
        }
    }

    fun deleteReport(reportId: String) {
        viewModelScope.launch {
            repository.deleteReport(reportId)
        }
    }

    // ---- HARDWARE ENCRYPTION & GOOGLE AUTHENTICATOR (2FA) ----

    fun clearSecurityNotices() {
        _securityState.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    fun startTwoFactorEnrollment() {
        val secret = TotpAuthenticator.generateBase32Secret()
        val label = currentUserEmail.ifBlank { currentUserId }
        val otpUri = TotpAuthenticator.buildOtpAuthUri(label, secret)
        _securityState.update {
            it.copy(
                pendingSecret = secret,
                pendingOtpUri = otpUri,
                generatedRecoveryCodes = emptyList(),
                statusMessage = null,
                errorMessage = null,
            )
        }
    }

    fun cancelTwoFactorEnrollment() {
        _securityState.update {
            it.copy(pendingSecret = null, pendingOtpUri = null, errorMessage = null)
        }
    }

    fun confirmTwoFactorEnrollment(sixDigitCode: String) {
        val pending = _securityState.value.pendingSecret ?: return
        val matchedStep = TotpAuthenticator.verifyCode(pending, sixDigitCode)
        if (matchedStep == null) {
            _securityState.update {
                it.copy(errorMessage = "Mã 6 số chưa khớp với Google Authenticator. Hãy kiểm tra đồng hồ thiết bị và thử lại.")
            }
            return
        }

        val recoveryCodes = TotpAuthenticator.generateRecoveryCodes(8)
        securityVault.enableTwoFactor(currentUserId, pending, recoveryCodes)
        _twoFactorUnlocked.value = true
        _gateError.value = null
        _securityState.update {
            it.copy(
                twoFactorEnabled = true,
                autoLockEnabled = securityVault.isAutoLockEnabled(currentUserId),
                remainingRecoveryCodes = recoveryCodes.size,
                pendingSecret = null,
                pendingOtpUri = null,
                generatedRecoveryCodes = recoveryCodes,
                statusMessage = "Đã kích hoạt xác thực 2 lớp Google Authenticator & mã hóa phần cứng!",
                errorMessage = null,
            )
        }
        syncSecurityStatusToFirestore()
    }

    fun acknowledgeRecoveryCodes() {
        _securityState.update { it.copy(generatedRecoveryCodes = emptyList()) }
    }

    fun disableTwoFactor(sixDigitCode: String) {
        val verifyResult = securityVault.verifyTotpOrRecovery(
            userId = currentUserId,
            rawInput = sixDigitCode,
            allowRecoveryCode = false
        )
        when (verifyResult) {
            is TwoFactorVerifyResult.Success -> {
                securityVault.disableTwoFactor(currentUserId)
                _twoFactorUnlocked.value = true
                _gateError.value = null
                _securityState.update {
                    it.copy(
                        twoFactorEnabled = false,
                        remainingRecoveryCodes = 0,
                        generatedRecoveryCodes = emptyList(),
                        statusMessage = "Đã tắt xác thực 2 lớp Google Authenticator.",
                        errorMessage = null,
                    )
                }
                syncSecurityStatusToFirestore()
            }
            is TwoFactorVerifyResult.LockedOut -> {
                _securityState.update {
                    it.copy(errorMessage = "Nhập sai quá nhiều lần. Vui lòng thử lại sau ${verifyResult.remainingSeconds} giây.")
                }
            }
            is TwoFactorVerifyResult.InvalidCode -> {
                _securityState.update {
                    it.copy(errorMessage = "Mã Google Authenticator không đúng (còn ${verifyResult.attemptsLeft} lần thử).")
                }
            }
            TwoFactorVerifyResult.NotConfigured -> {
                _securityState.update { it.copy(twoFactorEnabled = false, errorMessage = null) }
            }
        }
    }

    fun verifyTwoFactorGate(code: String, isRecoveryMode: Boolean) {
        val result = securityVault.verifyTotpOrRecovery(
            userId = currentUserId,
            rawInput = code,
            allowRecoveryCode = isRecoveryMode
        )
        when (result) {
            is TwoFactorVerifyResult.Success -> {
                _twoFactorUnlocked.value = true
                _gateError.value = null
                _lockoutSeconds.value = 0L
                _securityState.update {
                    it.copy(
                        remainingRecoveryCodes = result.remainingRecoveryCodes,
                        statusMessage = if (result.usedRecoveryCode) {
                            "Đã mở khóa bằng mã khôi phục (còn ${result.remainingRecoveryCodes}/8 mã)."
                        } else null
                    )
                }
                if (result.usedRecoveryCode) {
                    syncSecurityStatusToFirestore()
                }
            }
            is TwoFactorVerifyResult.InvalidCode -> {
                _gateError.value = if (isRecoveryMode) {
                    "Mã khôi phục không hợp lệ hoặc đã được sử dụng (còn ${result.attemptsLeft} lần thử)."
                } else {
                    "Mã 6 số Google Authenticator không đúng (còn ${result.attemptsLeft} lần thử)."
                }
            }
            is TwoFactorVerifyResult.LockedOut -> {
                _lockoutSeconds.value = result.remainingSeconds
                _gateError.value = "Tạm khóa xác thực để chống dò mã. Thử lại sau ${result.remainingSeconds} giây."
            }
            TwoFactorVerifyResult.NotConfigured -> {
                _twoFactorUnlocked.value = true
                _gateError.value = null
            }
        }
    }

    fun refreshLockoutCountdown() {
        _lockoutSeconds.value = securityVault.getLockoutRemainingSeconds(currentUserId)
    }

    fun markBiometricUnlocked() {
        _biometricUnlocked.value = true
    }

    fun lockAppNow() {
        if (securityVault.isBiometricEnabled(currentUserId)) {
            _biometricUnlocked.value = false
        }
        if (securityVault.isTwoFactorEnabledLocally(currentUserId)) {
            _gateError.value = null
            _lockoutSeconds.value = securityVault.getLockoutRemainingSeconds(currentUserId)
            _twoFactorUnlocked.value = false
        }
    }

    fun onAppMovedToBackground() {
        if (securityVault.isAutoLockEnabled(currentUserId)) {
            if (securityVault.isBiometricEnabled(currentUserId)) {
                _biometricUnlocked.value = false
            }
            if (securityVault.isTwoFactorEnabledLocally(currentUserId)) {
                _twoFactorUnlocked.value = false
            }
        }
    }

    fun toggleBiometricLock(enabled: Boolean) {
        securityVault.setBiometricEnabled(currentUserId, enabled)
        if (!enabled) {
            _biometricUnlocked.value = true
        }
        _securityState.update {
            it.copy(
                biometricEnabled = enabled,
                statusMessage = if (enabled) "Đã bật xác thực vân tay bắt buộc khi mở ứng dụng."
                else "Đã tắt khóa vân tay khi đăng nhập ứng dụng.",
                errorMessage = null
            )
        }
    }

    fun toggleAutoLock(enabled: Boolean) {
        securityVault.setAutoLockEnabled(currentUserId, enabled)
        _securityState.update {
            it.copy(
                autoLockEnabled = enabled,
                statusMessage = if (enabled) "Đã bật tự động khóa bảo mật khi ẩn ứng dụng."
                else "Đã tắt tự động khóa khi ẩn ứng dụng.",
                errorMessage = null
            )
        }
        syncSecurityStatusToFirestore()
    }

    private fun syncSecurityStatusToFirestore() {
        val st = _securityState.value
        viewModelScope.launch {
            repository.updateSecuritySettings(
                twoFactorEnabled = st.twoFactorEnabled,
                screenShieldEnabled = true,
                autoLockEnabled = st.autoLockEnabled,
                recoveryCodeCount = st.remainingRecoveryCodes
            )
        }
    }

    // ---- REMOTE AUTO-UPDATE (ZERO-USB OTA) ----

    private fun bootstrapRemoteAutoUpdater() {
        val st = _appUpdateState.value
        scheduleUpdateWorker(st.autoUpdateEnabled, st.wifiOnlyEnabled)
        if (st.autoUpdateEnabled) {
            checkRemoteUpdate(manual = false)
        }

        // Real-time cloud sync: live banners + shared GitHub repo slug without reinstalling APK
        viewModelScope.launch {
            repository.observeLiveCloudConfig().collect { config ->
                val resolvedConfig = config ?: LiveCloudConfig()
                val normalizedCloudSlug = RemoteUpdateManager.normalizeGitHubRepoSlug(resolvedConfig.githubRepoSlug)
                var shouldCheckGitHub = false
                _appUpdateState.update { current ->
                    val nextSlug = if (current.githubRepoSlug.isBlank() && !normalizedCloudSlug.isNullOrBlank()) {
                        tokenVault.setGitHubRepoSlug(normalizedCloudSlug)
                        shouldCheckGitHub = true
                        normalizedCloudSlug
                    } else {
                        current.githubRepoSlug
                    }
                    current.copy(
                        liveConfig = resolvedConfig,
                        githubRepoSlug = nextSlug,
                    )
                }
                if (shouldCheckGitHub && _appUpdateState.value.autoUpdateEnabled) {
                    checkRemoteUpdate(manual = false)
                }
            }
        }

        // Real-time Firestore OTA trigger: notifies immediately when a new build metadata doc is published
        viewModelScope.launch {
            repository.observeLatestRemoteRelease().collect { release ->
                if (release != null &&
                    RemoteUpdateManager.isRemoteReleaseNewer(release) &&
                    RemoteUpdateManager.isValidHttpsUrl(release.downloadUrl)
                ) {
                    val verLabel = release.versionName.ifBlank { "v${release.versionCode}" }
                    _appUpdateState.update {
                        it.copy(
                            phase = RemoteUpdatePhase.UPDATE_AVAILABLE,
                            source = RemoteUpdateSource.CLOUD_RELEASE,
                            availableVersionCode = release.versionCode,
                            availableVersionName = verLabel,
                            releaseNotes = release.releaseNotes.ifBlank {
                                "Có phiên bản mới sẵn sàng cập nhật trực tuyến."
                            },
                            downloadUrl = release.downloadUrl.trim(),
                            mandatory = release.mandatory,
                            statusMessage = "Phát hiện bản mới $verLabel theo thời gian thực!",
                        )
                    }
                    if (release.versionCode > tokenVault.getLastNotifiedRemoteVersionCode()) {
                        tokenVault.setLastNotifiedRemoteVersionCode(release.versionCode)
                        AppUpdateCheckWorker.postUpdateAvailableNotification(
                            context = appContext,
                            versionLabel = verLabel,
                            readyToInstall = false,
                        )
                    }
                }
            }
        }
    }

    fun checkRemoteUpdate(manual: Boolean = true) {
        val currentState = _appUpdateState.value
        val currentFeedUrl = currentState.customFeedUrl
        val currentRepoSlug = currentState.githubRepoSlug
        viewModelScope.launch {
            _appUpdateState.update {
                it.copy(
                    phase = RemoteUpdatePhase.CHECKING,
                    errorMessage = null,
                    statusMessage = if (manual) "Đang kiểm tra bản cập nhật từ xa..." else it.statusMessage
                )
            }
            try {
                val result = RemoteUpdateManager.checkForUpdates(
                    context = appContext,
                    repository = repository,
                    customFeedUrl = currentFeedUrl,
                    githubRepoSlug = currentRepoSlug,
                )
                val now = System.currentTimeMillis()
                tokenVault.setLastUpdateCheckMillis(now)
                cachedPlayUpdateInfo = result.playUpdateInfo
                _appUpdateState.update {
                    it.copy(
                        phase = result.phase,
                        source = result.source,
                        availableVersionCode = result.availableVersionCode,
                        availableVersionName = result.availableVersionName,
                        releaseNotes = result.releaseNotes,
                        downloadUrl = result.downloadUrl,
                        mandatory = result.mandatory,
                        lastCheckedAtMillis = now,
                        statusMessage = result.statusMessage,
                        errorMessage = result.errorMessage,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Remote update check failed", e)
                _appUpdateState.update {
                    it.copy(
                        phase = RemoteUpdatePhase.ERROR,
                        errorMessage = if (manual) {
                            e.localizedMessage ?: "Không thể kiểm tra cập nhật lúc này."
                        } else null
                    )
                }
            }
        }
    }

    fun setAutoUpdateEnabled(enabled: Boolean) {
        tokenVault.setAutoUpdateEnabled(enabled)
        val wifiOnly = _appUpdateState.value.wifiOnlyEnabled
        scheduleUpdateWorker(enabled, wifiOnly)
        _appUpdateState.update {
            it.copy(
                autoUpdateEnabled = enabled,
                statusMessage = if (enabled) {
                    "Đã bật tự động kiểm tra & cập nhật từ xa mỗi 12 giờ."
                } else {
                    "Đã tạm tắt kiểm tra cập nhật tự động."
                },
                errorMessage = null,
            )
        }
        if (enabled) {
            checkRemoteUpdate(manual = false)
        }
    }

    fun setWifiOnlyUpdateEnabled(wifiOnly: Boolean) {
        tokenVault.setWifiOnlyUpdate(wifiOnly)
        val enabled = _appUpdateState.value.autoUpdateEnabled
        scheduleUpdateWorker(enabled, wifiOnly)
        _appUpdateState.update {
            it.copy(
                wifiOnlyEnabled = wifiOnly,
                statusMessage = if (wifiOnly) {
                    "Chỉ kiểm tra cập nhật từ xa khi kết nối Wi-Fi."
                } else {
                    "Cho phép kiểm tra cập nhật qua cả Wi-Fi và dữ liệu di động."
                },
                errorMessage = null,
            )
        }
    }

    fun saveGitHubRepoSlug(rawInput: String) {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank()) {
            tokenVault.setGitHubRepoSlug("")
            _appUpdateState.update {
                it.copy(
                    githubRepoSlug = "",
                    errorMessage = null,
                    statusMessage = "Đã ngắt liên kết kho GitHub. Dùng kênh đám mây mặc định."
                )
            }
            checkRemoteUpdate(manual = true)
            return
        }
        val normalized = RemoteUpdateManager.normalizeGitHubRepoSlug(trimmed)
        if (normalized == null) {
            _appUpdateState.update {
                it.copy(errorMessage = "Hãy dán link GitHub dạng https://github.com/ten-ban/ten-repo hoặc ten-ban/ten-repo.")
            }
            return
        }
        tokenVault.setGitHubRepoSlug(normalized)
        _appUpdateState.update {
            it.copy(
                githubRepoSlug = normalized,
                errorMessage = null,
                statusMessage = "Đã kết nối tự động với GitHub ($normalized)! Đang kiểm tra bản mới..."
            )
        }
        checkRemoteUpdate(manual = true)
    }

    fun saveCustomUpdateFeedUrl(rawUrl: String) {
        val cleaned = rawUrl.trim()
        if (cleaned.isNotBlank() && !RemoteUpdateManager.isValidHttpsUrl(cleaned)) {
            _appUpdateState.update {
                it.copy(errorMessage = "Đường dẫn nguồn cập nhật phải bắt đầu bằng https:// hợp lệ.")
            }
            return
        }
        tokenVault.setCustomUpdateFeedUrl(cleaned)
        _appUpdateState.update {
            it.copy(
                customFeedUrl = cleaned,
                errorMessage = null,
                statusMessage = if (cleaned.isBlank()) {
                    "Đã khôi phục nguồn cập nhật đám mây mặc định."
                } else {
                    "Đã lưu nguồn cập nhật HTTPS và bắt đầu kiểm tra..."
                }
            )
        }
        checkRemoteUpdate(manual = true)
    }

    fun performRemoteUpdate(
        playUpdateManager: AppUpdateManager,
        playUpdateLauncher: ActivityResultLauncher<IntentSenderRequest>,
    ) {
        val st = _appUpdateState.value
        if (st.phase == RemoteUpdatePhase.DOWNLOADED_READY_TO_INSTALL) {
            playUpdateManager.completeUpdate()
            return
        }
        val playInfo = cachedPlayUpdateInfo
        if (st.source == RemoteUpdateSource.PLAY_STORE && playInfo != null) {
            val launched = RemoteUpdateManager.startPlayInAppUpdate(
                manager = playUpdateManager,
                info = playInfo,
                launcher = playUpdateLauncher,
                preferImmediate = st.mandatory,
            )
            if (!launched) {
                _appUpdateState.update {
                    it.copy(errorMessage = "Không thể khởi chạy trình cập nhật tự động. Vui lòng thử lại.")
                }
            }
            return
        }
        if (st.downloadUrl.isNotBlank()) {
            RemoteUpdateManager.openExternalUpdateUrl(appContext, st.downloadUrl).fold(
                onSuccess = { msg ->
                    _appUpdateState.update { it.copy(statusMessage = msg, errorMessage = null) }
                },
                onFailure = { err ->
                    _appUpdateState.update { it.copy(errorMessage = err.localizedMessage) }
                }
            )
        } else {
            checkRemoteUpdate(manual = true)
        }
    }

    fun maybeAutoStartFlexiblePlayUpdate(
        playUpdateManager: AppUpdateManager,
        playUpdateLauncher: ActivityResultLauncher<IntentSenderRequest>,
    ) {
        if (autoStartedPlaySession) return
        val st = _appUpdateState.value
        val playInfo = cachedPlayUpdateInfo ?: return
        if (st.autoUpdateEnabled &&
            st.source == RemoteUpdateSource.PLAY_STORE &&
            st.phase == RemoteUpdatePhase.UPDATE_AVAILABLE
        ) {
            autoStartedPlaySession = true
            RemoteUpdateManager.startPlayInAppUpdate(
                manager = playUpdateManager,
                info = playInfo,
                launcher = playUpdateLauncher,
                preferImmediate = false,
            )
        }
    }

    fun onPlayInstallStateChanged(status: Int, bytesDownloaded: Long, totalBytesToDownload: Long) {
        when (status) {
            InstallStatus.DOWNLOADING -> {
                val progress = if (totalBytesToDownload > 0L) {
                    (bytesDownloaded.toFloat() / totalBytesToDownload.toFloat()).coerceIn(0f, 1f)
                } else 0f
                _appUpdateState.update {
                    it.copy(
                        phase = RemoteUpdatePhase.DOWNLOADING,
                        source = RemoteUpdateSource.PLAY_STORE,
                        downloadProgress = progress,
                        statusMessage = "Đang tải bản cập nhật ngầm (${(progress * 100).toInt()}%)..."
                    )
                }
            }
            InstallStatus.DOWNLOADED -> {
                _appUpdateState.update {
                    it.copy(
                        phase = RemoteUpdatePhase.DOWNLOADED_READY_TO_INSTALL,
                        source = RemoteUpdateSource.PLAY_STORE,
                        downloadProgress = 1f,
                        statusMessage = "Bản cập nhật mới đã tải xong! Nhấn để khởi động lại và cài đặt."
                    )
                }
            }
            InstallStatus.FAILED -> {
                _appUpdateState.update {
                    it.copy(
                        phase = RemoteUpdatePhase.ERROR,
                        errorMessage = "Quá trình tải bản cập nhật bị gián đoạn. Vui lòng thử lại."
                    )
                }
            }
        }
    }

    fun onPlayUpdateFlowResult(resultCode: Int) {
        if (resultCode != android.app.Activity.RESULT_OK) {
            _appUpdateState.update {
                it.copy(
                    statusMessage = "Bạn có thể hoàn tất cập nhật bất kỳ lúc nào trong mục Báo cáo."
                )
            }
        }
    }

    private fun buildUpcomingSevenDays(): List<Pair<Calendar, String>> {
        val dayFmt = SimpleDateFormat("dd/MM", Locale.US)
        val result = mutableListOf<Pair<Calendar, String>>()
        for (offset in 1..7) {
            val cal = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, offset)
            }
            val dowName = when (cal.get(Calendar.DAY_OF_WEEK)) {
                Calendar.MONDAY -> "Thứ 2"
                Calendar.TUESDAY -> "Thứ 3"
                Calendar.WEDNESDAY -> "Thứ 4"
                Calendar.THURSDAY -> "Thứ 5"
                Calendar.FRIDAY -> "Thứ 6"
                Calendar.SATURDAY -> "Thứ 7"
                else -> "Chủ Nhật"
            }
            result.add(cal to "$dowName (${dayFmt.format(cal.time)})")
        }
        return result
    }

    private fun splitContentAndHashtags(raw: String): Pair<String, String> {
        val lines = raw.trim().lines()
        val lastLine = lines.lastOrNull()?.trim().orEmpty()
        return if (lastLine.startsWith("#")) {
            val body = lines.dropLast(1).joinToString("\n").trim()
            body.ifBlank { raw } to lastLine.take(500)
        } else {
            raw to ""
        }
    }

    private fun unwrapFirestoreErrorOrRethrow(error: Throwable): Throwable {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        return firestoreError ?: error
    }

    private companion object {
        const val TAG = "PagePulseVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
