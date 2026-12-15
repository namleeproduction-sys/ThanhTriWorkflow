package com.example.worker

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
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
import com.example.MainActivity
import com.example.R
import com.example.core.PageTokenVault
import com.example.core.update.RemoteUpdateManager
import com.example.data.firestore.PagePulseRepository
import com.example.model.RemoteUpdatePhase
import java.util.concurrent.TimeUnit

class AppUpdateCheckWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val tokenVault = PageTokenVault(applicationContext)
        if (!tokenVault.isAutoUpdateEnabled()) {
            return Result.success()
        }

        return try {
            val repository = PagePulseRepository(applicationContext)
            val result = RemoteUpdateManager.checkForUpdates(
                context = applicationContext,
                repository = repository,
                customFeedUrl = tokenVault.getCustomUpdateFeedUrl(),
                githubRepoSlug = tokenVault.getGitHubRepoSlug(),
            )
            tokenVault.setLastUpdateCheckMillis(System.currentTimeMillis())

            val hasUpdate = result.phase == RemoteUpdatePhase.UPDATE_AVAILABLE ||
                result.phase == RemoteUpdatePhase.DOWNLOADED_READY_TO_INSTALL
            val availableCode = result.availableVersionCode

            if (hasUpdate && availableCode > tokenVault.getLastNotifiedRemoteVersionCode()) {
                tokenVault.setLastNotifiedRemoteVersionCode(availableCode)
                postUpdateAvailableNotification(
                    context = applicationContext,
                    versionLabel = result.availableVersionName.ifBlank { "#$availableCode" },
                    readyToInstall = result.phase == RemoteUpdatePhase.DOWNLOADED_READY_TO_INSTALL,
                )
            }
            Result.success()
        } catch (e: Exception) {
            Log.w(TAG, "Background remote update check deferred", e)
            Result.retry()
        }
    }

    companion object {
        private const val TAG = "AppUpdateCheckWorker"
        private const val UNIQUE_WORK_NAME = "pagepulse_remote_auto_update_check"
        private const val CHANNEL_ID = "pagepulse_remote_updates"
        private const val NOTIFICATION_ID = 4098

        fun schedule(context: Context, enabled: Boolean, wifiOnly: Boolean) {
            val wm = WorkManager.getInstance(context.applicationContext)
            if (!enabled) {
                wm.cancelUniqueWork(UNIQUE_WORK_NAME)
                return
            }

            val constraints = Constraints.Builder()
                .setRequiredNetworkType(
                    if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED
                )
                .build()

            val request = PeriodicWorkRequestBuilder<AppUpdateCheckWorker>(12, TimeUnit.HOURS)
                .setConstraints(constraints)
                .build()

            wm.enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }

        fun postUpdateAvailableNotification(
            context: Context,
            versionLabel: String,
            readyToInstall: Boolean,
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
                    "Cập nhật ứng dụng từ xa",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Thông báo tự động khi có phiên bản Thanh Tri Workflow mới để cập nhật không cần USB."
                }
                manager.createNotificationChannel(channel)
            }

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                NOTIFICATION_ID,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val title = if (readyToInstall) {
                "Thanh Tri Workflow $versionLabel đã sẵn sàng cài đặt"
            } else {
                "Thanh Tri Workflow có bản cập nhật mới ($versionLabel)"
            }
            val body = if (readyToInstall) {
                "Chạm để mở ứng dụng và hoàn tất cập nhật chỉ với 1 bấm."
            } else {
                "Chạm để cập nhật từ xa tự động qua mạng mà không cần cắm cáp USB."
            }

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(pendingIntent)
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
