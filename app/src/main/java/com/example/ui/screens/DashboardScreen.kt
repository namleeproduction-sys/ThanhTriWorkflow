package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Facebook
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.model.AppUpdateUiState
import com.example.model.DailyReport
import com.example.model.FacebookPage
import com.example.model.PersonalFacebookProfile
import com.example.model.RemoteUpdatePhase
import com.example.ui.components.AutoFitText
import com.example.ui.components.EngagementComparisonChart
import com.example.ui.components.LiquidGlassBanner
import com.example.ui.components.LiquidGlassButton
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidGlassIconOrb
import com.example.ui.components.LiquidGlassInsetWell
import com.example.ui.components.LiquidGlassTonalButton
import com.example.ui.components.LocalAdaptiveLayout
import com.example.ui.components.StatusPill
import com.example.ui.components.formatCompactNumber
import com.example.ui.components.formatDateTime
import com.example.ui.theme.CobaltBright
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.CoralBright
import com.example.ui.theme.CyanBright
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GlassSpecularWhite
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.VioletIridescent
import com.example.ui.viewmodel.DataUiState
import com.example.ui.viewmodel.OperationFeedback

@Composable
fun DashboardScreen(
    pagesState: DataUiState<List<FacebookPage>>,
    reportsState: DataUiState<List<DailyReport>>,
    personalProfile: PersonalFacebookProfile?,
    pageActionState: OperationFeedback,
    storedPageTokenIds: Set<String>,
    twoFactorEnabled: Boolean,
    appUpdateState: AppUpdateUiState,
    onPerformRemoteUpdate: () -> Unit,
    onOpenConnectSheet: () -> Unit,
    onOpenSecurityCenter: () -> Unit,
    onSyncAllPages: () -> Unit,
    onTogglePageSelected: (FacebookPage) -> Unit,
    onTogglePersonalProfileSelected: () -> Unit,
    onRemovePersonalProfile: () -> Unit,
    onDeletePage: (FacebookPage) -> Unit,
    onQuickBroadcastClick: () -> Unit,
    onGenerateDailyReportClick: () -> Unit,
    onOpenReportsTab: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val adaptive = LocalAdaptiveLayout.current
    val pages = (pagesState as? DataUiState.Success)?.data.orEmpty()
    val latestReport = (reportsState as? DataUiState.Success)?.data?.firstOrNull()

    val totalFollowers = pages.sumOf { it.followersCount }
    val totalReach = pages.sumOf { it.dailyReach }
    val totalInteractions = pages.sumOf { it.totalInteractions }
    val avgEngagement = if (pages.isNotEmpty()) pages.map { it.engagementRate }.average() else 0.0
    val selectedPageCount = pages.count { it.selectedForBroadcast }
    val personalConnected = personalProfile?.isConnected == true
    val personalSelected = personalConnected && personalProfile?.selectedForBroadcast == true
    val totalSelectedChannels = selectedPageCount + if (personalSelected) 1 else 0

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = adaptive.horizontalPadding, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(adaptive.itemSpacing)
    ) {
        // Header Row with Floating 3D Glass Orbs
        item(key = "dash_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    AutoFitText(
                        text = "Thanh Tri Workflow",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        minFontSize = 17.sp
                    )
                    AutoFitText(
                        text = when {
                            pages.isEmpty() && !personalConnected -> "Chưa kết nối Fanpage hay Trang cá nhân"
                            personalConnected -> "${pages.size} trang + 1 trang cá nhân • $totalSelectedChannels kênh 1 chạm"
                            else -> "${pages.size} trang • $totalSelectedChannels kênh bật đăng 1 chạm"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        minFontSize = 10.sp
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LiquidGlassIconOrb(
                        size = 44.dp,
                        accentColor = if (twoFactorEnabled) EmeraldSuccess else CobaltBright,
                        onClick = onOpenSecurityCenter,
                        modifier = Modifier.testTag("open_security_center_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Shield,
                            contentDescription = "Mở trung tâm mã hóa và xác thực 2 lớp",
                            tint = if (twoFactorEnabled) EmeraldSuccess else Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    LiquidGlassIconOrb(
                        size = 44.dp,
                        accentColor = CyanBright,
                        onClick = onSyncAllPages,
                        enabled = !pageActionState.isLoading && pages.isNotEmpty(),
                        modifier = Modifier.testTag("sync_all_pages_button")
                    ) {
                        if (pageActionState.isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Đồng bộ dữ liệu Facebook Graph API",
                                tint = CyanBright,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    LiquidGlassTonalButton(
                        onClick = onOpenConnectSheet,
                        tint = CyanBright,
                        height = 44.dp,
                        cornerRadius = 22.dp,
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        modifier = Modifier.testTag("open_connect_page_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AddLink,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        AutoFitText(
                            text = "Kết nối",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            minFontSize = 10.sp
                        )
                    }
                }
            }
        }

        // Action Feedback Banner
        if (!pageActionState.message.isNullOrBlank() || !pageActionState.error.isNullOrBlank()) {
            item {
                val isError = !pageActionState.error.isNullOrBlank()
                LiquidGlassBanner(isError = isError) {
                    Text(
                        text = pageActionState.error ?: pageActionState.message.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isError) MaterialTheme.colorScheme.onErrorContainer else Color(0xFFD1FAE5),
                    )
                }
            }
        }

        // Real-time Cloud Announcement Banner (instant updates without APK reinstall)
        if (appUpdateState.liveConfig.bannerActive && appUpdateState.liveConfig.bannerMessage.isNotBlank()) {
            item(key = "dash_live_cloud_banner") {
                LiquidGlassCard(
                    cornerRadius = 22.dp,
                    accentColor = CyanBright,
                    elevated = false,
                    depthThickness = 3.dp,
                    contentPadding = PaddingValues(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dash_live_cloud_banner")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        LiquidGlassIconOrb(size = 36.dp, accentColor = CyanBright) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = "Thông báo từ đám mây",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            AutoFitText(
                                text = appUpdateState.liveConfig.bannerTitle.ifBlank { "Đồng bộ đám mây trực tiếp" },
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                                maxLines = 1,
                                minFontSize = 11.sp
                            )
                            Text(
                                text = appUpdateState.liveConfig.bannerMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Actionable Remote OTA Update Card (shown automatically when new update is detected)
        if (appUpdateState.hasActionableUpdate) {
            item(key = "dash_remote_update_banner") {
                LiquidGlassCard(
                    cornerRadius = 24.dp,
                    accentColor = EmeraldSuccess,
                    elevated = true,
                    depthThickness = 3.5.dp,
                    contentPadding = PaddingValues(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            LiquidGlassIconOrb(size = 40.dp, accentColor = EmeraldSuccess) {
                                Icon(
                                    imageVector = Icons.Filled.SystemUpdate,
                                    contentDescription = "Cập nhật từ xa",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                AutoFitText(
                                    text = if (appUpdateState.phase == RemoteUpdatePhase.DOWNLOADED_READY_TO_INSTALL) {
                                        "Bản cập nhật ${appUpdateState.availableVersionName} đã tải xong"
                                    } else {
                                        "Có bản cập nhật mới ${appUpdateState.availableVersionName}"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.White,
                                    maxLines = 1,
                                    minFontSize = 11.sp
                                )
                                Text(
                                    text = appUpdateState.releaseNotes.ifBlank {
                                        "Cập nhật tự động từ xa qua mạng, không cần cắm USB."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (appUpdateState.phase == RemoteUpdatePhase.DOWNLOADING) {
                            LinearProgressIndicator(
                                progress = { appUpdateState.downloadProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(CircleShape),
                                color = EmeraldSuccess,
                                trackColor = Color(0x44FFFFFF)
                            )
                        } else {
                            LiquidGlassButton(
                                onClick = onPerformRemoteUpdate,
                                startColor = EmeraldSuccess,
                                endColor = Color(0xFF047857),
                                height = 46.dp,
                                cornerRadius = 16.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("dash_remote_update_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.SystemUpdate,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                AutoFitText(
                                    text = if (appUpdateState.phase == RemoteUpdatePhase.DOWNLOADED_READY_TO_INSTALL) {
                                        "Khởi động lại & Cài đặt ngay"
                                    } else {
                                        "Cập nhật từ xa ngay"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    minFontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        // Elevated 3D Liquid Glass Executive Hero Metrics Card
        item {
            LiquidGlassCard(
                cornerRadius = 28.dp,
                accentColor = CyanBright,
                elevated = true,
                depthThickness = 4.5.dp,
                contentPadding = PaddingValues(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Hiệu suất tổng hợp hệ thống",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        StatusPill(
                            text = "Graph API v21",
                            containerColor = CobaltPrimary.copy(alpha = 0.30f),
                            contentColor = Color(0xFFE0F2FE)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricTile(
                            label = "Theo dõi",
                            value = formatCompactNumber(totalFollowers),
                            accent = CobaltBright,
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "Tiếp cận",
                            value = formatCompactNumber(totalReach),
                            accent = CyanBright,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricTile(
                            label = "Tương tác",
                            value = formatCompactNumber(totalInteractions),
                            accent = VioletIridescent,
                            modifier = Modifier.weight(1f)
                        )
                        MetricTile(
                            label = "Tỷ lệ TB",
                            value = "${"%.2f".format(avgEngagement)}%",
                            accent = EmeraldSuccess,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Glossy 3D Quick 1-Tap Broadcast CTA
                    LiquidGlassButton(
                        onClick = onQuickBroadcastClick,
                        startColor = CyanBright,
                        endColor = CobaltPrimary,
                        height = 52.dp,
                        cornerRadius = 18.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dashboard_quick_broadcast_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Bolt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        AutoFitText(
                            text = if (totalSelectedChannels > 0) "Mở Thanh Tri Workflow • Đăng $totalSelectedChannels kênh"
                            else "Mở Thanh Tri Workflow",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            minFontSize = 11.sp
                        )
                    }
                }
            }
        }

        // 3D Crystal Engagement Comparison Chart Card
        if (pages.isNotEmpty()) {
            item {
                LiquidGlassCard(
                    cornerRadius = 24.dp,
                    accentColor = VioletIridescent,
                    depthThickness = 3.5.dp,
                    contentPadding = PaddingValues(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "So sánh tương tác giữa các Trang",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        EngagementComparisonChart(pages = pages)
                    }
                }
            }
        }

        // Latest Automated Daily Report Card
        item {
            LiquidGlassCard(
                cornerRadius = 24.dp,
                accentColor = CyanBright,
                depthThickness = 3.5.dp,
                contentPadding = PaddingValues(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            LiquidGlassIconOrb(size = 36.dp, accentColor = CyanBright) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = "Báo cáo Thanh Trì AI hàng ngày",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (latestReport != null) {
                            StatusPill(
                                text = latestReport.dateKey,
                                containerColor = CyanBright.copy(alpha = 0.25f),
                                contentColor = Color(0xFFE0F7FF)
                            )
                        }
                    }

                    if (latestReport != null) {
                        LiquidGlassInsetWell(accentColor = CyanBright) {
                            Text(
                                text = latestReport.aiSummary,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else {
                        Text(
                            text = "Chưa có báo cáo nào. Kết nối Fanpage và nhấn tạo báo cáo để Thanh Trì AI phân tích hiệu suất tương tác hàng ngày.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        LiquidGlassTonalButton(
                            onClick = onGenerateDailyReportClick,
                            enabled = pages.isNotEmpty(),
                            tint = CyanBright,
                            height = 46.dp,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("dashboard_generate_report_button")
                        ) {
                            AutoFitText(
                                text = "Báo cáo hôm nay",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                minFontSize = 10.5.sp
                            )
                        }
                        LiquidGlassTonalButton(
                            onClick = onOpenReportsTab,
                            tint = VioletIridescent,
                            height = 46.dp,
                            modifier = Modifier.weight(1f)
                        ) {
                            AutoFitText(
                                text = "Xem lịch sử",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                minFontSize = 10.5.sp
                            )
                        }
                    }
                }
            }
        }

        // Personal Admin Facebook Profile Section
        item {
            PersonalAdminProfileCard(
                personalProfile = personalProfile,
                onToggleSelected = onTogglePersonalProfileSelected,
                onRemove = onRemovePersonalProfile,
                onConnectClick = onOpenConnectSheet,
            )
        }

        // Connected Pages Section
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Các trang Facebook đã kết nối",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                if (pages.isNotEmpty()) {
                    StatusPill(
                        text = "${pages.size} trang",
                        containerColor = CobaltPrimary.copy(alpha = 0.28f),
                        contentColor = Color(0xFFE0F2FE)
                    )
                }
            }
        }

        when (pagesState) {
            is DataUiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = CyanBright)
                    }
                }
            }

            is DataUiState.Error -> {
                item {
                    LiquidGlassBanner(isError = true) {
                        Text(
                            text = pagesState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }

            is DataUiState.Success -> {
                if (pages.isEmpty()) {
                    item {
                        EmptyPagesCard(onConnectClick = onOpenConnectSheet)
                    }
                } else {
                    items(pages, key = { it.id }, contentType = { "fb_page" }) { page ->
                        val hasToken = page.fbPageId in storedPageTokenIds
                        FacebookPageCard(
                            page = page,
                            hasDeviceToken = hasToken,
                            onToggleSelected = { onTogglePageSelected(page) },
                            onDelete = { onDeletePage(page) },
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun MetricTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    LiquidGlassInsetWell(
        cornerRadius = 18.dp,
        accentColor = accent,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        modifier = modifier
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
                AutoFitText(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    minFontSize = 9.5.sp
                )
            }
            AutoFitText(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = MonoFontFamily),
                color = Color.White,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                minFontSize = 14.sp
            )
        }
    }
}

@Composable
private fun FacebookPageCard(
    page: FacebookPage,
    hasDeviceToken: Boolean,
    onToggleSelected: () -> Unit,
    onDelete: () -> Unit,
) {
    LiquidGlassCard(
        cornerRadius = 22.dp,
        accentColor = if (page.selectedForBroadcast) CyanBright else CobaltBright,
        elevated = page.selectedForBroadcast,
        depthThickness = 3.5.dp,
        contentPadding = PaddingValues(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (page.avatarUrl.isNotBlank()) {
                    AsyncImage(
                        model = page.avatarUrl,
                        contentDescription = "Ảnh đại diện ${page.name}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .border(
                                width = 1.4.dp,
                                brush = Brush.linearGradient(
                                    listOf(GlassSpecularWhite.copy(alpha = 0.7f), CyanBright)
                                ),
                                shape = CircleShape
                            )
                    )
                } else {
                    LiquidGlassIconOrb(size = 48.dp, accentColor = CobaltBright) {
                        Icon(
                            imageVector = Icons.Filled.Facebook,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = page.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${page.category.ifBlank { "Fanpage" }} • ID: ${page.fbPageId}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Checkbox(
                    checked = page.selectedForBroadcast,
                    onCheckedChange = { onToggleSelected() },
                    colors = CheckboxDefaults.colors(
                        checkedColor = CyanBright,
                        uncheckedColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        checkmarkColor = Color(0xFF041433)
                    ),
                    modifier = Modifier.testTag("page_broadcast_checkbox_${page.fbPageId}")
                )
            }

            LiquidGlassInsetWell(
                cornerRadius = 16.dp,
                accentColor = if (page.selectedForBroadcast) CyanBright else CobaltBright,
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    MiniStat("Theo dõi", formatCompactNumber(page.followersCount), Modifier.weight(1f))
                    MiniStat("Tiếp cận", formatCompactNumber(page.dailyReach), Modifier.weight(1f))
                    MiniStat("Thích", formatCompactNumber(page.dailyLikes), Modifier.weight(1f))
                    MiniStat("Bình luận", formatCompactNumber(page.dailyComments), Modifier.weight(1f))
                    MiniStat("Chia sẻ", formatCompactNumber(page.dailyShares), Modifier.weight(1f))
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (hasDeviceToken) Icons.Filled.Lock else Icons.Filled.WarningAmber,
                        contentDescription = null,
                        tint = if (hasDeviceToken) EmeraldSuccess else CoralBright,
                        modifier = Modifier.size(15.dp)
                    )
                    AutoFitText(
                        text = if (hasDeviceToken) {
                            "Token AES-256 • Đồng bộ ${formatDateTime(page.lastSyncedAt)}"
                        } else {
                            "Cần nhập lại Token trên thiết bị này"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        minFontSize = 9.5.sp
                    )
                }

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Ngắt kết nối trang ${page.name}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.padding(horizontal = 2.dp)
    ) {
        AutoFitText(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
            color = Color.White,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            minFontSize = 9.5.sp
        )
        AutoFitText(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            minFontSize = 8.5.sp
        )
    }
}

@Composable
private fun EmptyPagesCard(onConnectClick: () -> Unit) {
    LiquidGlassCard(
        cornerRadius = 26.dp,
        accentColor = CobaltBright,
        elevated = true,
        depthThickness = 4.dp,
        contentPadding = PaddingValues(24.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            LiquidGlassIconOrb(size = 64.dp, accentColor = CobaltBright) {
                Icon(
                    imageVector = Icons.Filled.Facebook,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(34.dp)
                )
            }
            Text(
                text = "Kết nối hệ thống Fanpage của bạn",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Nhập Meta User Access Token để tự động quét tất cả trang bạn quản trị, xem chỉ số tương tác thật và đăng bài đồng loạt chỉ với 1 lần bấm.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LiquidGlassButton(
                onClick = onConnectClick,
                startColor = CyanBright,
                endColor = CobaltPrimary,
                height = 52.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("empty_connect_page_button")
            ) {
                Icon(imageVector = Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Kết nối Trang Facebook ngay", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun PersonalAdminProfileCard(
    personalProfile: PersonalFacebookProfile?,
    onToggleSelected: () -> Unit,
    onRemove: () -> Unit,
    onConnectClick: () -> Unit,
) {
    val isConnected = personalProfile?.isConnected == true
    LiquidGlassCard(
        cornerRadius = 24.dp,
        accentColor = if (isConnected && personalProfile?.selectedForBroadcast == true) VioletIridescent else CobaltBright,
        elevated = isConnected,
        depthThickness = 3.5.dp,
        contentPadding = PaddingValues(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        if (isConnected && personalProfile != null) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (personalProfile.avatarUrl.isNotBlank()) {
                        AsyncImage(
                            model = personalProfile.avatarUrl,
                            contentDescription = "Ảnh đại diện Trang cá nhân ${personalProfile.name}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .border(
                                    width = 1.5.dp,
                                    brush = Brush.linearGradient(
                                        listOf(GlassSpecularWhite.copy(alpha = 0.75f), VioletIridescent)
                                    ),
                                    shape = CircleShape
                                )
                        )
                    } else {
                        LiquidGlassIconOrb(size = 48.dp, accentColor = VioletIridescent) {
                            Icon(
                                imageVector = Icons.Filled.Person,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = personalProfile.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            StatusPill(
                                text = "Trang cá nhân",
                                containerColor = VioletIridescent.copy(alpha = 0.30f),
                                contentColor = Color(0xFFF3E8FF)
                            )
                        }
                        Text(
                            text = "Quản trị viên các Fanpage • ID: ${personalProfile.fbUserId}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Checkbox(
                        checked = personalProfile.selectedForBroadcast,
                        onCheckedChange = { onToggleSelected() },
                        colors = CheckboxDefaults.colors(
                            checkedColor = VioletIridescent,
                            uncheckedColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            checkmarkColor = Color.White
                        ),
                        modifier = Modifier.testTag("personal_profile_broadcast_checkbox")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = EmeraldSuccess,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (personalProfile.selectedForBroadcast) {
                                "Đã bật đăng bài đồng loạt cùng Fanpage • Token AES-256"
                            } else {
                                "Đang tạm tắt đăng đồng loạt • Token AES-256"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(
                        onClick = onRemove,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("remove_personal_profile_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "Ngắt kết nối Trang cá nhân",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                LiquidGlassIconOrb(size = 44.dp, accentColor = VioletIridescent) {
                    Icon(
                        imageVector = Icons.Filled.Person,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Trang cá nhân quản trị Fanpage",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Kết nối tài khoản Facebook cá nhân để đăng bài song song cùng hệ thống Fanpage.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                LiquidGlassTonalButton(
                    onClick = onConnectClick,
                    tint = VioletIridescent,
                    height = 42.dp,
                    cornerRadius = 16.dp,
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier.testTag("connect_personal_profile_button")
                ) {
                    Text("Kết nối", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
