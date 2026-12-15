package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String = "",
    val autoReportEnabled: Boolean = true,
    val reportHour: Int = 21,
    val reportMinute: Int = 0,
    val twoFactorEnabled: Boolean = false,
    val screenShieldEnabled: Boolean = true,
    val autoLockEnabled: Boolean = true,
    val recoveryCodeCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FacebookPage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fbPageId: String = "",
    val name: String = "",
    val category: String = "",
    val avatarUrl: String = "",
    val followersCount: Long = 0L,
    val fansCount: Long = 0L,
    val dailyReach: Long = 0L,
    val dailyLikes: Long = 0L,
    val dailyComments: Long = 0L,
    val dailyShares: Long = 0L,
    val engagementRate: Double = 0.0,
    val recentPostCount: Long = 0L,
    val selectedForBroadcast: Boolean = true,
    val lastSyncedAt: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val totalInteractions: Long
        get() = dailyLikes + dailyComments + dailyShares
}

enum class PostStatus {
    DRAFT,
    SCHEDULED,
    PUBLISHED,
    PARTIAL,
    FAILED;

    companion object {
        fun fromRaw(raw: String): PostStatus =
            entries.firstOrNull { it.name == raw } ?: DRAFT
    }
}

@Keep
@IgnoreExtraProperties
data class PostRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val content: String = "",
    val hashtags: String = "",
    val status: String = PostStatus.DRAFT.name,
    val scheduledTimeMillis: Long = 0L,
    val dayLabel: String = "",
    val targetPageIds: List<String> = emptyList(),
    val targetPageNames: List<String> = emptyList(),
    val publishedCount: Long = 0L,
    val failedCount: Long = 0L,
    val aiGenerated: Boolean = false,
    val tone: String = "",
    val publishNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val postStatus: PostStatus
        get() = PostStatus.fromRaw(status)

    val fullCaption: String
        get() = if (hashtags.isBlank()) content else "$content\n\n$hashtags"
}

enum class ReportTrigger {
    AUTO,
    MANUAL;

    companion object {
        fun fromRaw(raw: String): ReportTrigger =
            entries.firstOrNull { it.name == raw } ?: MANUAL
    }
}

@Keep
@IgnoreExtraProperties
data class DailyReport(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dateKey: String = "",
    val totalPages: Long = 0L,
    val totalFollowers: Long = 0L,
    val totalReach: Long = 0L,
    val totalInteractions: Long = 0L,
    val avgEngagementRate: Double = 0.0,
    val topPageName: String = "",
    val aiSummary: String = "",
    val aiRecommendations: List<String> = emptyList(),
    val triggeredBy: String = ReportTrigger.MANUAL.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

data class WeeklySchedulePlanItem(
    val dayIndex: Int,
    val dayLabel: String,
    val timeHour: Int,
    val timeMinute: Int,
    val title: String,
    val content: String,
    val hashtags: String,
    val bestReason: String,
)

data class DailyReportAiResult(
    val summary: String,
    val recommendations: List<String>,
)

data class PersonalFacebookProfile(
    val fbUserId: String = "",
    val name: String = "",
    val avatarUrl: String = "",
    val selectedForBroadcast: Boolean = true,
    val hasToken: Boolean = false,
) {
    val isConnected: Boolean get() = fbUserId.isNotBlank() && hasToken
}

enum class PostAudienceOption(
    val id: String,
    val label: String,
    val fbPrivacyJson: String,
    val description: String,
) {
    PUBLIC(
        id = "public",
        label = "Công khai",
        fbPrivacyJson = "{\"value\":\"EVERYONE\"}",
        description = "Mọi người đều có thể xem bài viết",
    ),
    FRIENDS(
        id = "friends",
        label = "Bạn bè",
        fbPrivacyJson = "{\"value\":\"ALL_FRIENDS\"}",
        description = "Bạn bè trên Trang cá nhân; Fanpage mặc định Công khai",
    ),
    FRIENDS_OF_FRIENDS(
        id = "friends_of_friends",
        label = "Bạn của bạn bè",
        fbPrivacyJson = "{\"value\":\"FRIENDS_OF_FRIENDS\"}",
        description = "Mở rộng tới bạn của bạn bè trên Trang cá nhân",
    ),
    ONLY_ME(
        id = "only_me",
        label = "Chỉ mình tôi",
        fbPrivacyJson = "{\"value\":\"SELF\"}",
        description = "Lưu riêng tư trên Trang cá nhân để kiểm tra trước",
    );
}

data class PagePublishOutcome(
    val fbPageId: String,
    val pageName: String,
    val succeeded: Boolean,
    val remotePostId: String? = null,
    val message: String = "",
    val isPersonalProfile: Boolean = false,
    val suggestFacebookAppShare: Boolean = false,
    val storySharedViaApi: Boolean = false,
    val storyNote: String = "",
)

data class BroadcastSummary(
    val outcomes: List<PagePublishOutcome>,
    val scheduledOnFacebook: Boolean = false,
    val autoShareToStoryRequested: Boolean = false,
    val needsFacebookStoryFallback: Boolean = false,
    val audienceLabel: String = PostAudienceOption.PUBLIC.label,
) {
    val successCount: Int get() = outcomes.count { it.succeeded }
    val failedCount: Int get() = outcomes.count { !it.succeeded }
    val storyApiCount: Int get() = outcomes.count { it.storySharedViaApi }
    val needsFacebookAppFallback: Boolean get() = outcomes.any { it.suggestFacebookAppShare }
}

@Keep
@IgnoreExtraProperties
data class RemoteAppRelease(
    @DocumentId val id: String = "",
    val versionCode: Long = 0L,
    val versionName: String = "",
    val releaseNotes: String = "",
    val downloadUrl: String = "",
    val mandatory: Boolean = false,
    val publishedAt: Long = 0L,
)

@Keep
@IgnoreExtraProperties
data class LiveCloudConfig(
    @DocumentId val id: String = "",
    val bannerActive: Boolean = false,
    val bannerTitle: String = "",
    val bannerMessage: String = "",
    val githubRepoSlug: String = "",
    val aiPromptHint: String = "",
    val updatedAtMillis: Long = 0L,
)

enum class RemoteUpdateSource {
    NONE,
    PLAY_STORE,
    GITHUB_RELEASES,
    CLOUD_RELEASE,
}

enum class RemoteUpdatePhase {
    IDLE,
    CHECKING,
    UP_TO_DATE,
    UPDATE_AVAILABLE,
    DOWNLOADING,
    DOWNLOADED_READY_TO_INSTALL,
    ERROR,
}

data class AppUpdateUiState(
    val autoUpdateEnabled: Boolean = true,
    val wifiOnlyEnabled: Boolean = false,
    val githubRepoSlug: String = "",
    val customFeedUrl: String = "",
    val liveConfig: LiveCloudConfig = LiveCloudConfig(),
    val currentVersionCode: Int = 1,
    val currentVersionName: String = "1.0",
    val phase: RemoteUpdatePhase = RemoteUpdatePhase.IDLE,
    val source: RemoteUpdateSource = RemoteUpdateSource.NONE,
    val availableVersionCode: Long = 0L,
    val availableVersionName: String = "",
    val releaseNotes: String = "",
    val downloadUrl: String = "",
    val mandatory: Boolean = false,
    val downloadProgress: Float = 0f,
    val lastCheckedAtMillis: Long = 0L,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
) {
    val hasActionableUpdate: Boolean
        get() = phase == RemoteUpdatePhase.UPDATE_AVAILABLE ||
            phase == RemoteUpdatePhase.DOWNLOADING ||
            phase == RemoteUpdatePhase.DOWNLOADED_READY_TO_INSTALL
}
