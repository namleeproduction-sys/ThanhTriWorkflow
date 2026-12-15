package com.example.worker

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.R
import com.example.core.PageTokenVault
import com.example.data.ai.GeminiContentService
import com.example.data.facebook.FacebookGraphRepository
import com.example.data.firestore.PagePulseRepository
import com.example.model.ReportTrigger
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

class DailyReportWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val currentUser = Firebase.auth.currentUser
        if (currentUser == null) {
            Log.d(TAG, "Skipping automated daily report: user not signed in.")
            return Result.success()
        }

        val uid = currentUser.uid
        return try {
            val firestoreRepo = PagePulseRepository(applicationContext)
            val tokenVault = PageTokenVault(applicationContext)
            val fbRepo = FacebookGraphRepository(applicationContext, tokenVault)
            val aiService = GeminiContentService()
            val selectedModel = tokenVault.getSelectedAiModel(uid)
            val thinkingLevel = tokenVault.getSelectedThinkingLevel(uid)

            val pagesResult = firestoreRepo.getPagesOnce(uid)
            val pages = pagesResult.getOrElse {
                Log.w(TAG, "Could not load pages for daily report: ${it.message}")
                return Result.retry()
            }

            if (pages.isEmpty()) {
                return Result.success()
            }

            // Refresh live metrics from Facebook Graph API where device tokens exist
            pages.forEach { page ->
                val syncResult = fbRepo.syncPageMetrics(uid, page)
                syncResult.onSuccess { synced ->
                    firestoreRepo.upsertFacebookPage(synced)
                }
            }

            val latestPages = firestoreRepo.getPagesOnce(uid).getOrDefault(pages)
            val dateKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            val totalFollowers = latestPages.sumOf { it.followersCount }
            val totalReach = latestPages.sumOf { it.dailyReach }
            val totalInteractions = latestPages.sumOf { it.totalInteractions }
            val avgRate = if (latestPages.isNotEmpty()) latestPages.map { it.engagementRate }.average() else 0.0
            val topPage = latestPages.maxByOrNull { it.totalInteractions }?.name.orEmpty()

            val aiReport = try {
                aiService.generateDailyReportAnalysis(dateKey, latestPages, selectedModel, thinkingLevel)
            } catch (e: Exception) {
                Log.w(TAG, "Thanh Trì AI background analysis failed; recording metric snapshot", e)
                com.example.model.DailyReportAiResult(
                    summary = "Báo cáo tự động ngày $dateKey: ${latestPages.size} trang đạt $totalInteractions tương tác và $totalReach lượt tiếp cận.",
                    recommendations = listOf("Mở Thanh Tri Workflow để chạy phân tích chi tiết bằng Thanh Trì AI.")
                )
            }

            firestoreRepo.upsertDailyReport(
                dateKey = dateKey,
                totalPages = latestPages.size,
                totalFollowers = totalFollowers,
                totalReach = totalReach,
                totalInteractions = totalInteractions,
                avgEngagementRate = avgRate,
                topPageName = topPage,
                aiSummary = aiReport.summary,
                aiRecommendations = aiReport.recommendations,
                triggeredBy = ReportTrigger.AUTO
            )

            postDailyReportNotification(
                context = applicationContext,
                dateKey = dateKey,
                totalInteractions = totalInteractions,
                topPageName = topPage
            )
            Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "Automated daily report worker failed", e)
            Result.retry()
        }
    }

    companion object {
        private const val TAG = "DailyReportWorker"
        private const val UNIQUE_WORK_NAME = "pagepulse_daily_engagement_report"
        private const val CHANNEL_ID = "pagepulse_daily_reports"
        private const val NOTIFICATION_ID = 4091

        fun schedule(context: Context, enabled: Boolean, hour: Int, minute: Int) {
            val wm = WorkManager.getInstance(context.applicationContext)
            if (!enabled) {
                wm.cancelUniqueWork(UNIQUE_WORK_NAME)
                return
            }

            val now = Calendar.getInstance()
            val target = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
                set(Calendar.MINUTE, minute.coerceIn(0, 59))
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (before(now)) {
                    add(Calendar.DAY_OF_YEAR, 1)
                }
            }
            val initialDelayMs = (target.timeInMillis - now.timeInMillis).coerceAtLeast(60_000L)

            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val request = PeriodicWorkRequestBuilder<DailyReportWorker>(24, TimeUnit.HOURS)
                .setInitialDelay(initialDelayMs, TimeUnit.MILLISECONDS)
                .setConstraints(constraints)
                .build()

            wm.enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }

        fun postDailyReportNotification(
            context: Context,
            dateKey: String,
            totalInteractions: Long,
            topPageName: String,
        ) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) return
            }

            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && manager != null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Báo cáo hiệu suất Facebook hàng ngày",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Thông báo tóm tắt tương tác các trang Facebook tự động mỗi ngày."
                }
                manager.createNotificationChannel(channel)
            }

            val body = if (topPageName.isNotBlank()) {
                "Ngày $dateKey: $totalInteractions tương tác. Trang nổi bật: $topPageName."
            } else {
                "Báo cáo tương tác ngày $dateKey đã sẵn sàng ($totalInteractions tương tác)."
            }

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("Báo cáo Thanh Tri Workflow hằng ngày")
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .build()

            try {
                NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
            } catch (e: SecurityException) {
                Log.w(TAG, "Notification permission missing", e)
            }
        }
    }
}
