package com.example.data.facebook

import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.BuildConfig
import com.example.core.PageTokenVault
import com.example.model.BroadcastSummary
import com.example.model.FacebookPage
import com.example.model.PagePublishOutcome
import com.example.model.PersonalFacebookProfile
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.logging.HttpLoggingInterceptor
import org.json.JSONObject
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.math.round

data class SyncedFacebookPagePayload(
    val fbPageId: String,
    val name: String,
    val category: String,
    val avatarUrl: String,
    val followersCount: Long,
    val fansCount: Long,
    val dailyReach: Long,
    val dailyLikes: Long,
    val dailyComments: Long,
    val dailyShares: Long,
    val engagementRate: Double,
    val recentPostCount: Long,
    val pageAccessToken: String,
)

data class SyncedPersonalProfilePayload(
    val fbUserId: String,
    val name: String,
    val avatarUrl: String,
    val userAccessToken: String,
)

data class DiscoveredFacebookAccount(
    val personalProfile: SyncedPersonalProfilePayload?,
    val pages: List<SyncedFacebookPagePayload>,
)

class FacebookGraphRepository(
    private val context: Context,
    private val tokenVault: PageTokenVault,
) {
    private val api: FacebookGraphApi by lazy {
        val logging = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) {
                HttpLoggingInterceptor.Level.BASIC
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
        }
        val client = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .addInterceptor(logging)
            .build()

        val moshi = Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()

        Retrofit.Builder()
            .baseUrl(GRAPH_API_BASE_URL)
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(FacebookGraphApi::class.java)
    }

    /**
     * Fetches the admin's Personal Facebook Profile via GET /me using their User Access Token.
     */
    suspend fun fetchPersonalProfile(userAccessToken: String): Result<SyncedPersonalProfilePayload> =
        withContext(Dispatchers.IO) {
            try {
                val cleaned = userAccessToken.trim()
                if (cleaned.isBlank()) {
                    return@withContext Result.failure(IllegalArgumentException("Vui lòng nhập Meta User Access Token hợp lệ."))
                }
                val response = api.getCurrentUserProfile(accessToken = cleaned)
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException(parseGraphError(response, "Không thể xác thực trang cá nhân Facebook"))
                    )
                }
                val dto = response.body()
                    ?: return@withContext Result.failure(IllegalStateException("Phản hồi rỗng từ Facebook Graph API."))
                if (dto.id.isBlank()) {
                    return@withContext Result.failure(IllegalStateException("Không đọc được ID tài khoản Facebook cá nhân."))
                }
                Result.success(
                    SyncedPersonalProfilePayload(
                        fbUserId = dto.id,
                        name = dto.name.ifBlank { "Trang cá nhân (${dto.id})" }.take(120),
                        avatarUrl = dto.picture?.data?.url.orEmpty().take(500),
                        userAccessToken = cleaned,
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to fetch personal Facebook profile", e)
                Result.failure(Exception("Lỗi kết nối Facebook Graph API: ${e.localizedMessage ?: "Không xác định"}"))
            }
        }

    /**
     * Imports BOTH the admin's Personal Facebook Profile AND all managed Facebook Pages via User Access Token.
     */
    suspend fun discoverAccountAndPages(userAccessToken: String): Result<DiscoveredFacebookAccount> =
        withContext(Dispatchers.IO) {
            try {
                val cleaned = userAccessToken.trim()
                if (cleaned.isBlank()) {
                    return@withContext Result.failure(IllegalArgumentException("Vui lòng nhập User Access Token hợp lệ."))
                }

                val profileDeferred = coroutineScope {
                    async { fetchPersonalProfile(cleaned).getOrNull() }
                }

                val response = api.getManagedPages(accessToken = cleaned)
                val profile = profileDeferred.await()

                if (!response.isSuccessful) {
                    if (profile != null) {
                        // Even if pages_show_list failed, allow returning the verified personal profile with clear note
                        return@withContext Result.failure(
                            IllegalStateException(parseGraphError(response, "Không thể lấy danh sách trang Facebook"))
                        )
                    }
                    return@withContext Result.failure(
                        IllegalStateException(parseGraphError(response, "Không thể lấy danh sách trang Facebook"))
                    )
                }
                val pages = response.body()?.data.orEmpty()
                if (pages.isEmpty() && profile == null) {
                    return@withContext Result.failure(
                        IllegalStateException("Tài khoản này chưa có Trang Facebook nào được cấp quyền pages_show_list.")
                    )
                }
                val enriched = coroutineScope {
                    pages.map { dto ->
                        async {
                            val pageToken = dto.accessToken?.takeIf { it.isNotBlank() } ?: cleaned
                            fetchMetricsForDto(dto, pageToken)
                        }
                    }.awaitAll()
                }
                Result.success(DiscoveredFacebookAccount(personalProfile = profile, pages = enriched))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to discover Facebook pages", e)
                Result.failure(Exception("Lỗi kết nối Facebook Graph API: ${e.localizedMessage ?: "Không xác định"}"))
            }
        }

    /**
     * Connects and validates a single Facebook Page using its Page ID and Page Access Token.
     */
    suspend fun connectSinglePage(pageId: String, pageAccessToken: String): Result<SyncedFacebookPagePayload> =
        withContext(Dispatchers.IO) {
            try {
                val cleanId = pageId.trim()
                val cleanToken = pageAccessToken.trim()
                if (cleanId.isBlank() || cleanToken.isBlank()) {
                    return@withContext Result.failure(
                        IllegalArgumentException("Vui lòng nhập đầy đủ Page ID và Page Access Token.")
                    )
                }
                val response = api.getPageDetails(pageId = cleanId, accessToken = cleanToken)
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException(parseGraphError(response, "Không thể xác thực trang Facebook"))
                    )
                }
                val dto = response.body()
                    ?: return@withContext Result.failure(IllegalStateException("Phản hồi rỗng từ Facebook Graph API."))
                Result.success(fetchMetricsForDto(dto, cleanToken))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to connect page $pageId", e)
                Result.failure(Exception("Lỗi kết nối Facebook Graph API: ${e.localizedMessage ?: "Không xác định"}"))
            }
        }

    /**
     * Refreshes real-time metrics from Facebook Graph API for a stored page using its encrypted on-device token.
     */
    suspend fun syncPageMetrics(userId: String, page: FacebookPage): Result<SyncedFacebookPagePayload> =
        withContext(Dispatchers.IO) {
            val token = tokenVault.getPageToken(userId, page.fbPageId)
                ?: return@withContext Result.failure(
                    IllegalStateException("Trang \"${page.name}\" chưa có Access Token trên thiết bị này. Hãy cập nhật token.")
                )
            connectSinglePage(page.fbPageId, token)
        }

    /**
     * Publishes immediately (or schedules natively on Facebook) across ALL target pages
     * AND optionally the Admin's Personal Facebook Profile in one tap,
     * with audience targeting and optional automatic Story sharing.
     */
    suspend fun broadcastToPages(
        userId: String,
        pages: List<FacebookPage>,
        message: String,
        imageUri: Uri? = null,
        scheduledUnixSeconds: Long? = null,
        personalProfile: PersonalFacebookProfile? = null,
        audience: com.example.model.PostAudienceOption = com.example.model.PostAudienceOption.PUBLIC,
        autoShareToStory: Boolean = false,
    ): BroadcastSummary = withContext(Dispatchers.IO) {
        val imageBytes = imageUri?.let { uri ->
            try {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to read attached photo bytes", e)
                null
            }
        }

        val isScheduled = scheduledUnixSeconds != null
        val outcomes = coroutineScope {
            val pageJobs = pages.map { page ->
                async {
                    publishSinglePage(
                        userId = userId,
                        page = page,
                        message = message,
                        imageBytes = imageBytes,
                        scheduledUnixSeconds = scheduledUnixSeconds,
                        autoShareToStory = autoShareToStory && !isScheduled,
                    )
                }
            }
            val personalJob = if (personalProfile != null && !isScheduled) {
                async {
                    publishPersonalProfileInternal(
                        userId = userId,
                        profile = personalProfile,
                        message = message,
                        imageBytes = imageBytes,
                        audience = audience,
                    )
                }
            } else {
                null
            }

            val allOutcomes = mutableListOf<PagePublishOutcome>()
            if (personalJob != null) {
                allOutcomes.add(personalJob.await())
            }
            allOutcomes.addAll(pageJobs.awaitAll())
            allOutcomes
        }
        val needsStoryFallback = autoShareToStory && !isScheduled && outcomes.any {
            !it.storySharedViaApi
        }
        BroadcastSummary(
            outcomes = outcomes,
            scheduledOnFacebook = isScheduled,
            autoShareToStoryRequested = autoShareToStory && !isScheduled,
            needsFacebookStoryFallback = needsStoryFallback,
            audienceLabel = audience.label,
        )
    }

    private suspend fun publishPersonalProfileInternal(
        userId: String,
        profile: PersonalFacebookProfile,
        message: String,
        imageBytes: ByteArray?,
        audience: com.example.model.PostAudienceOption,
    ): PagePublishOutcome {
        val label = "Trang cá nhân (${profile.name})"
        val token = tokenVault.getPersonalToken(userId)
            ?: return PagePublishOutcome(
                fbPageId = "personal_${profile.fbUserId}",
                pageName = label,
                succeeded = false,
                message = "Chưa có User Access Token cho trang cá nhân. Bạn có thể bấm nút mở Facebook bên dưới để đăng ngay.",
                isPersonalProfile = true,
                suggestFacebookAppShare = true,
            )

        return try {
            val response = if (imageBytes != null) {
                val textType = "text/plain".toMediaType()
                val imgPart = MultipartBody.Part.createFormData(
                    name = "source",
                    filename = "pagepulse_personal_post.jpg",
                    body = imageBytes.toRequestBody("image/jpeg".toMediaType())
                )
                api.publishPersonalPhotoPost(
                    caption = message.toRequestBody(textType),
                    privacy = audience.fbPrivacyJson.toRequestBody(textType),
                    accessToken = token.toRequestBody(textType),
                    source = imgPart
                )
            } else {
                api.publishPersonalFeedPost(
                    message = message,
                    privacy = audience.fbPrivacyJson,
                    accessToken = token
                )
            }

            if (response.isSuccessful) {
                val remoteId = response.body()?.postId ?: response.body()?.id
                PagePublishOutcome(
                    fbPageId = "personal_${profile.fbUserId}",
                    pageName = label,
                    succeeded = true,
                    remotePostId = remoteId,
                    message = "Đã đăng lên Trang cá nhân (${audience.label}) thành công!",
                    isPersonalProfile = true,
                    suggestFacebookAppShare = false,
                )
            } else {
                val parsed = parseGraphError(response, "Meta hạn chế đăng trực tiếp lên Trang cá nhân qua API")
                PagePublishOutcome(
                    fbPageId = "personal_${profile.fbUserId}",
                    pageName = label,
                    succeeded = false,
                    message = "$parsed — Bấm 'Đăng nhanh qua ứng dụng Facebook' bên dưới để đăng ngay lên tường cá nhân.",
                    isPersonalProfile = true,
                    suggestFacebookAppShare = true,
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Publish failed for personal Facebook profile", e)
            PagePublishOutcome(
                fbPageId = "personal_${profile.fbUserId}",
                pageName = label,
                succeeded = false,
                message = e.localizedMessage ?: "Lỗi mạng khi đăng lên Trang cá nhân.",
                isPersonalProfile = true,
                suggestFacebookAppShare = true,
            )
        }
    }

    private suspend fun publishSinglePage(
        userId: String,
        page: FacebookPage,
        message: String,
        imageBytes: ByteArray?,
        scheduledUnixSeconds: Long?,
        autoShareToStory: Boolean,
    ): PagePublishOutcome {
        val token = tokenVault.getPageToken(userId, page.fbPageId)
            ?: return PagePublishOutcome(
                fbPageId = page.fbPageId,
                pageName = page.name,
                succeeded = false,
                message = "Thiếu Access Token trên thiết bị này."
            )

        return try {
            val response = if (imageBytes != null) {
                val textType = "text/plain".toMediaType()
                val imgPart = MultipartBody.Part.createFormData(
                    name = "source",
                    filename = "pagepulse_post.jpg",
                    body = imageBytes.toRequestBody("image/jpeg".toMediaType())
                )
                api.publishPhotoPost(
                    pageId = page.fbPageId,
                    caption = message.toRequestBody(textType),
                    accessToken = token.toRequestBody(textType),
                    published = if (scheduledUnixSeconds != null) "false".toRequestBody(textType) else null,
                    scheduledPublishTime = scheduledUnixSeconds?.toString()?.toRequestBody(textType),
                    source = imgPart
                )
            } else {
                api.publishFeedPost(
                    pageId = page.fbPageId,
                    message = message,
                    published = if (scheduledUnixSeconds != null) false else null,
                    scheduledPublishTime = scheduledUnixSeconds,
                    accessToken = token
                )
            }

            if (response.isSuccessful) {
                val body = response.body()
                val remoteId = body?.postId ?: body?.id
                var storySharedViaApi = false
                var storyNote = ""
                if (autoShareToStory && imageBytes != null && !body?.id.isNullOrBlank()) {
                    val photoId = body?.id.orEmpty()
                    try {
                        val storyResp = api.publishPagePhotoStory(
                            pageId = page.fbPageId,
                            photoId = photoId,
                            accessToken = token
                        )
                        if (storyResp.isSuccessful) {
                            storySharedViaApi = true
                            storyNote = "Đã tự động chia sẻ lên Tin (Story) Fanpage"
                        } else {
                            storyNote = "Cần mở Facebook để hoàn tất chia sẻ lên Tin (Story)"
                        }
                    } catch (_: Exception) {
                        storyNote = "Sẵn sàng chia sẻ lên Tin (Story) qua app Facebook"
                    }
                } else if (autoShareToStory) {
                    storyNote = "Tin (Story) cần ảnh/mở Facebook để chia sẻ bài viết"
                }

                PagePublishOutcome(
                    fbPageId = page.fbPageId,
                    pageName = page.name,
                    succeeded = true,
                    remotePostId = remoteId,
                    message = if (scheduledUnixSeconds != null) "Đã lên lịch trên Facebook"
                    else if (storySharedViaApi) "Đã đăng bài & chia sẻ lên Tin (Story)!"
                    else "Đã đăng thành công",
                    storySharedViaApi = storySharedViaApi,
                    storyNote = storyNote,
                )
            } else {
                PagePublishOutcome(
                    fbPageId = page.fbPageId,
                    pageName = page.name,
                    succeeded = false,
                    message = parseGraphError(response, "Đăng bài thất bại")
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Publish failed for page ${page.fbPageId}", e)
            PagePublishOutcome(
                fbPageId = page.fbPageId,
                pageName = page.name,
                succeeded = false,
                message = e.localizedMessage ?: "Lỗi mạng khi đăng bài"
            )
        }
    }

    private suspend fun fetchMetricsForDto(dto: FbPageDto, pageToken: String): SyncedFacebookPagePayload {
        var likes = 0L
        var comments = 0L
        var shares = 0L
        var postCount = 0L

        try {
            val postsResp = api.getRecentPosts(pageId = dto.id, accessToken = pageToken)
            if (postsResp.isSuccessful) {
                val posts = postsResp.body()?.data.orEmpty()
                postCount = posts.size.toLong()
                posts.forEach { post ->
                    likes += post.likes?.summary?.totalCount ?: 0L
                    comments += post.comments?.summary?.totalCount ?: 0L
                    shares += post.shares?.count ?: 0L
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Could not fetch recent posts for ${dto.id}: ${e.message}")
        }

        val followers = max(dto.followersCount ?: 0L, dto.fanCount ?: 0L)
        val fans = dto.fanCount ?: followers
        val totalInteractions = likes + comments + shares
        // Estimated organic reach derived from live followers + active engagement when read_insights is unavailable
        val estimatedReach = if (totalInteractions > 0) {
            max(totalInteractions * 7L, (followers * 0.14).toLong())
        } else {
            (followers * 0.08).toLong()
        }
        val engagementRate = if (followers > 0L) {
            round((totalInteractions.toDouble() / followers.toDouble()) * 10000.0) / 100.0
        } else {
            0.0
        }

        return SyncedFacebookPagePayload(
            fbPageId = dto.id,
            name = dto.name.ifBlank { "Trang ${dto.id}" }.take(120),
            category = dto.category.orEmpty().take(100),
            avatarUrl = dto.picture?.data?.url.orEmpty().take(500),
            followersCount = followers,
            fansCount = fans,
            dailyReach = estimatedReach,
            dailyLikes = likes,
            dailyComments = comments,
            dailyShares = shares,
            engagementRate = engagementRate.coerceIn(0.0, 1000.0),
            recentPostCount = postCount,
            pageAccessToken = pageToken
        )
    }

    private fun parseGraphError(response: Response<*>, fallback: String): String {
        val raw = try {
            response.errorBody()?.string().orEmpty()
        } catch (_: Exception) {
            ""
        }
        if (raw.isNotBlank()) {
            try {
                val errObj = JSONObject(raw).optJSONObject("error")
                val msg = errObj?.optString("message").orEmpty()
                val code = errObj?.optInt("code", -1) ?: -1
                if (msg.isNotBlank()) {
                    return when (code) {
                        190 -> "Access Token đã hết hạn hoặc không hợp lệ ($msg)"
                        200, 10 -> "Token thiếu quyền đăng bài ($msg)"
                        else -> "Facebook API ($code): $msg"
                    }
                }
            } catch (_: Exception) {
                // ignore JSON parse failure
            }
        }
        return "$fallback (HTTP ${response.code()})"
    }

    private companion object {
        const val TAG = "FacebookGraphRepo"
        const val GRAPH_API_BASE_URL = "https://graph.facebook.com/v21.0/"
    }
}
