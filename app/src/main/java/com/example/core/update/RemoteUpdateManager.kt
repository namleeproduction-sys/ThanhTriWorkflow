package com.example.core.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import com.example.BuildConfig
import com.example.data.firestore.PagePulseRepository
import com.example.model.RemoteAppRelease
import com.example.model.RemoteUpdatePhase
import com.example.model.RemoteUpdateSource
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

data class RemoteUpdateCheckResult(
    val phase: RemoteUpdatePhase,
    val source: RemoteUpdateSource,
    val availableVersionCode: Long = 0L,
    val availableVersionName: String = "",
    val releaseNotes: String = "",
    val downloadUrl: String = "",
    val mandatory: Boolean = false,
    val playUpdateInfo: AppUpdateInfo? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
)

object RemoteUpdateManager {
    private const val TAG = "RemoteUpdateManager"

    private val httpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    fun createPlayUpdateManager(context: Context): AppUpdateManager =
        AppUpdateManagerFactory.create(context.applicationContext)

    suspend fun checkForUpdates(
        context: Context,
        repository: PagePulseRepository,
        customFeedUrl: String,
        githubRepoSlug: String = "",
    ): RemoteUpdateCheckResult {
        val currentCode = BuildConfig.VERSION_CODE.toLong()
        val currentName = BuildConfig.VERSION_NAME

        // Channel 1: Official Google Play In-App Updates (automatic when installed via Google Play)
        val playInfo = fetchPlayAppUpdateInfo(context)
        if (playInfo != null) {
            if (playInfo.installStatus() == InstallStatus.DOWNLOADED) {
                return RemoteUpdateCheckResult(
                    phase = RemoteUpdatePhase.DOWNLOADED_READY_TO_INSTALL,
                    source = RemoteUpdateSource.PLAY_STORE,
                    availableVersionCode = playInfo.availableVersionCode().toLong(),
                    availableVersionName = "Bản #${playInfo.availableVersionCode()}",
                    releaseNotes = "Bản cập nhật mới đã được tải sẵn về máy.",
                    mandatory = false,
                    playUpdateInfo = playInfo,
                    statusMessage = "Bản cập nhật đã tải xong! Nhấn để khởi động lại và cài đặt ngay.",
                )
            }
            if (playInfo.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE ||
                playInfo.updateAvailability() == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS
            ) {
                val availableCode = playInfo.availableVersionCode().toLong()
                return RemoteUpdateCheckResult(
                    phase = RemoteUpdatePhase.UPDATE_AVAILABLE,
                    source = RemoteUpdateSource.PLAY_STORE,
                    availableVersionCode = availableCode,
                    availableVersionName = "Bản #$availableCode",
                    releaseNotes = "Phiên bản mới đã sẵn sàng trên hệ thống cập nhật trực tuyến.",
                    mandatory = playInfo.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE) &&
                        !playInfo.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE),
                    playUpdateInfo = playInfo,
                    statusMessage = "Tìm thấy bản cập nhật mới (#$availableCode) có thể tải thẳng qua mạng.",
                )
            }
        }

        // Channel 2A: Zero-Play GitHub Releases Auto-Build (triggered automatically on Push to GitHub)
        val normalizedSlug = normalizeGitHubRepoSlug(githubRepoSlug)
        if (!normalizedSlug.isNullOrBlank()) {
            val ghRelease = fetchGitHubLatestRelease(normalizedSlug)
            if (ghRelease != null &&
                isRemoteReleaseNewer(ghRelease, currentCode, currentName) &&
                isValidHttpsUrl(ghRelease.downloadUrl)
            ) {
                val verLabel = ghRelease.versionName.ifBlank { "#${ghRelease.versionCode}" }
                return RemoteUpdateCheckResult(
                    phase = RemoteUpdatePhase.UPDATE_AVAILABLE,
                    source = RemoteUpdateSource.GITHUB_RELEASES,
                    availableVersionCode = ghRelease.versionCode,
                    availableVersionName = verLabel,
                    releaseNotes = ghRelease.releaseNotes.ifBlank {
                        "Bản dựng APK mới vừa được biên dịch tự động trên GitHub. Chạm để tải và cài đè giữ nguyên dữ liệu."
                    },
                    downloadUrl = ghRelease.downloadUrl.trim(),
                    mandatory = ghRelease.mandatory,
                    statusMessage = "Phát hiện bản dựng mới ($verLabel) từ GitHub Auto-OTA!",
                )
            }
        }

        // Channel 2B: Optional custom HTTPS JSON feed if configured by admin
        val cleanCustomUrl = customFeedUrl.trim()
        if (cleanCustomUrl.isNotBlank()) {
            val feedRelease = fetchHttpsReleaseManifest(cleanCustomUrl)
            if (feedRelease != null &&
                isRemoteReleaseNewer(feedRelease, currentCode, currentName) &&
                isValidHttpsUrl(feedRelease.downloadUrl)
            ) {
                return RemoteUpdateCheckResult(
                    phase = RemoteUpdatePhase.UPDATE_AVAILABLE,
                    source = RemoteUpdateSource.CLOUD_RELEASE,
                    availableVersionCode = feedRelease.versionCode,
                    availableVersionName = feedRelease.versionName.ifBlank { "v${feedRelease.versionCode}" },
                    releaseNotes = feedRelease.releaseNotes.ifBlank {
                        "Bản cập nhật mới giúp tối ưu hiệu năng và sửa lỗi."
                    },
                    downloadUrl = feedRelease.downloadUrl.trim(),
                    mandatory = feedRelease.mandatory,
                    statusMessage = "Có phiên bản mới ${feedRelease.versionName.ifBlank { "#${feedRelease.versionCode}" }} sẵn sàng cập nhật từ xa!",
                )
            }
        }

        // Channel 2C: Built-in Firestore Cloud Release Channel (zero setup required)
        val cloudRelease = try {
            repository.fetchLatestRemoteRelease().getOrNull()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Cloud release check skipped: ${e.message}")
            null
        }

        if (cloudRelease != null &&
            isRemoteReleaseNewer(cloudRelease, currentCode, currentName) &&
            isValidHttpsUrl(cloudRelease.downloadUrl)
        ) {
            return RemoteUpdateCheckResult(
                phase = RemoteUpdatePhase.UPDATE_AVAILABLE,
                source = RemoteUpdateSource.CLOUD_RELEASE,
                availableVersionCode = cloudRelease.versionCode,
                availableVersionName = cloudRelease.versionName.ifBlank { "v${cloudRelease.versionCode}" },
                releaseNotes = cloudRelease.releaseNotes.ifBlank {
                    "Bản cập nhật mới giúp cải thiện tốc độ và độ ổn định."
                },
                downloadUrl = cloudRelease.downloadUrl.trim(),
                mandatory = cloudRelease.mandatory,
                statusMessage = "Có phiên bản mới ${cloudRelease.versionName.ifBlank { "#${cloudRelease.versionCode}" }} sẵn sàng cập nhật từ xa!",
            )
        }

        return RemoteUpdateCheckResult(
            phase = RemoteUpdatePhase.UP_TO_DATE,
            source = RemoteUpdateSource.NONE,
            statusMessage = "Bạn đang dùng phiên bản mới nhất (v$currentName • Build $currentCode).",
        )
    }

    fun isRemoteReleaseNewer(
        release: RemoteAppRelease,
        currentCode: Long = BuildConfig.VERSION_CODE.toLong(),
        currentName: String = BuildConfig.VERSION_NAME,
    ): Boolean {
        if (release.versionCode > currentCode) return true
        val remoteClean = release.versionName.trim().removePrefix("v").removePrefix("V")
        val currentClean = currentName.trim().removePrefix("v").removePrefix("V")
        return release.versionCode == 0L && remoteClean.isNotBlank() && remoteClean != currentClean
    }

    fun normalizeGitHubRepoSlug(input: String): String? {
        val raw = input.trim()
            .removeSuffix(".git")
            .removeSuffix("/")
        if (raw.isBlank()) return null
        val slugCandidate = if (raw.contains("github.com", ignoreCase = true)) {
            val uri = runCatching { Uri.parse(if (raw.startsWith("http")) raw else "https://$raw") }.getOrNull()
            val segments = uri?.pathSegments.orEmpty().filter { it.isNotBlank() }
            if (segments.size >= 2) "${segments[0]}/${segments[1]}" else ""
        } else {
            raw.removePrefix("@")
        }
        val parts = slugCandidate.split("/").filter { it.isNotBlank() }
        if (parts.size != 2) return null
        val validSegment = Regex("^[A-Za-z0-9_.-]+$")
        return if (validSegment.matches(parts[0]) && validSegment.matches(parts[1])) {
            "${parts[0]}/${parts[1]}"
        } else {
            null
        }
    }

    suspend fun fetchPlayAppUpdateInfo(context: Context): AppUpdateInfo? =
        suspendCancellableCoroutine { cont ->
            try {
                val manager = createPlayUpdateManager(context)
                manager.appUpdateInfo
                    .addOnSuccessListener { info ->
                        if (cont.isActive) cont.resume(info)
                    }
                    .addOnFailureListener { err ->
                        // Expected on sideloaded / emulator builds outside Google Play Store
                        Log.d(TAG, "Play In-App Update check unavailable on this install: ${err.message}")
                        if (cont.isActive) cont.resume(null)
                    }
            } catch (e: Exception) {
                Log.d(TAG, "Play In-App Update check skipped: ${e.message}")
                if (cont.isActive) cont.resume(null)
            }
        }

    fun startPlayInAppUpdate(
        manager: AppUpdateManager,
        info: AppUpdateInfo,
        launcher: ActivityResultLauncher<IntentSenderRequest>,
        preferImmediate: Boolean = false,
    ): Boolean {
        val updateType = when {
            preferImmediate && info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE) -> AppUpdateType.IMMEDIATE
            info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE) -> AppUpdateType.FLEXIBLE
            info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE) -> AppUpdateType.IMMEDIATE
            else -> return false
        }
        return try {
            manager.startUpdateFlowForResult(
                info,
                launcher,
                AppUpdateOptions.newBuilder(updateType).build()
            )
        } catch (e: Exception) {
            Log.w(TAG, "Could not launch Play update flow", e)
            false
        }
    }

    fun openExternalUpdateUrl(context: Context, url: String): Result<String> {
        val clean = url.trim()
        if (!isValidHttpsUrl(clean)) {
            return Result.failure(IllegalArgumentException("Liên kết cập nhật phải dùng giao thức HTTPS an toàn."))
        }
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(clean)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            Result.success("Đang mở liên kết tải tệp cài đặt APK mới. Sau khi tải xong, hãy mở tệp APK để cập nhật giữ nguyên dữ liệu!")
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Không thể mở trình duyệt để tải bản cập nhật: ${e.localizedMessage}"))
        }
    }

    fun isValidHttpsUrl(url: String): Boolean {
        val parsed = runCatching { Uri.parse(url.trim()) }.getOrNull() ?: return false
        return parsed.scheme.equals("https", ignoreCase = true) && !parsed.host.isNullOrBlank()
    }

    private suspend fun fetchGitHubLatestRelease(repoSlug: String): RemoteAppRelease? =
        withContext(Dispatchers.IO) {
            val apiUrl = "https://api.github.com/repos/$repoSlug/releases/latest"
            try {
                val request = Request.Builder()
                    .url(apiUrl)
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "PagePulse-Android/${BuildConfig.VERSION_NAME}")
                    .get()
                    .build()

                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext null
                    val raw = response.body?.string().orEmpty()
                    if (raw.isBlank()) return@withContext null
                    val json = JSONObject(raw)
                    val assets = json.optJSONArray("assets")

                    var manifestAssetUrl = ""
                    var apkAssetUrl = ""
                    if (assets != null) {
                        for (i in 0 until assets.length()) {
                            val asset = assets.optJSONObject(i) ?: continue
                            val name = asset.optString("name", "")
                            val dl = asset.optString("browser_download_url", "")
                            if (name.equals("release.json", ignoreCase = true) && isValidHttpsUrl(dl)) {
                                manifestAssetUrl = dl
                            } else if (name.endsWith(".apk", ignoreCase = true) && isValidHttpsUrl(dl)) {
                                apkAssetUrl = dl
                            }
                        }
                    }

                    // Prefer exact versionCode/versionName from generated release.json asset when present
                    if (manifestAssetUrl.isNotBlank()) {
                        val parsedManifest = fetchHttpsReleaseManifest(manifestAssetUrl)
                        if (parsedManifest != null) {
                            return@withContext parsedManifest.copy(id = "github_release_json")
                        }
                    }

                    val tagName = json.optString("tag_name", "").trim()
                    val htmlUrl = json.optString("html_url", "").trim()
                    val notes = json.optString("body", "").trim()
                    val parsedCode = extractNumericBuildFromTag(tagName)
                    val chosenDownload = apkAssetUrl.ifBlank { htmlUrl }
                    if (!isValidHttpsUrl(chosenDownload)) return@withContext null

                    RemoteAppRelease(
                        id = "github_release_api",
                        versionCode = parsedCode,
                        versionName = tagName.ifBlank { if (parsedCode > 0) "Build $parsedCode" else "" },
                        releaseNotes = notes.take(400),
                        downloadUrl = chosenDownload,
                        mandatory = false,
                        publishedAt = System.currentTimeMillis(),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "GitHub Releases latest check failed: ${e.message}")
                null
            }
        }

    private fun extractNumericBuildFromTag(tagName: String): Long {
        val lastNumber = Regex("(\\d+)$").find(tagName.trim())?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
        // Matches `.github/workflows/auto-ota-release.yml` convention: v1.0.<run_number> -> versionCode = 10 + run_number
        return if (tagName.contains(".") && lastNumber > 0L) 10L + lastNumber else lastNumber
    }

    private suspend fun fetchHttpsReleaseManifest(feedUrl: String): RemoteAppRelease? =
        withContext(Dispatchers.IO) {
            if (!isValidHttpsUrl(feedUrl)) return@withContext null
            try {
                val request = Request.Builder()
                    .url(feedUrl)
                    .header("User-Agent", "PagePulse-Android/${BuildConfig.VERSION_NAME}")
                    .get()
                    .build()
                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@withContext null
                    val raw = response.body?.string().orEmpty()
                    if (raw.isBlank()) return@withContext null
                    val json = JSONObject(raw)
                    val versionCode = json.optLong("versionCode", 0L)
                    val versionName = json.optString("versionName", "")
                    val releaseNotes = json.optString("releaseNotes", "")
                    val downloadUrl = json.optString("downloadUrl", "")
                    val mandatory = json.optBoolean("mandatory", false)
                    val publishedAt = json.optLong("publishedAt", 0L)
                    if (versionCode <= 0L || downloadUrl.isBlank()) null
                    else RemoteAppRelease(
                        id = "custom_feed",
                        versionCode = versionCode,
                        versionName = versionName,
                        releaseNotes = releaseNotes,
                        downloadUrl = downloadUrl,
                        mandatory = mandatory,
                        publishedAt = publishedAt,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Custom HTTPS release manifest check failed: ${e.message}")
                null
            }
        }
}
