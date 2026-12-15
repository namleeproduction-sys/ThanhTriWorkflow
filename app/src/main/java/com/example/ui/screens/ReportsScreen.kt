package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EnhancedEncryption
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.core.ReportExportFormat
import com.example.core.ReportExporter
import com.example.data.ai.AiThinkingLevel
import com.example.data.ai.ThanhTriAiModel
import com.example.model.AppUpdateUiState
import com.example.model.DailyReport
import com.example.model.FacebookPage
import com.example.model.RemoteUpdatePhase
import com.example.model.UserProfile
import com.example.ui.components.AutoFitText
import com.example.ui.components.LiquidGlassBanner
import com.example.ui.components.LiquidGlassButton
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidGlassIconOrb
import com.example.ui.components.LiquidGlassInsetWell
import com.example.ui.components.LiquidGlassTonalButton
import com.example.ui.components.LocalAdaptiveLayout
import com.example.ui.components.StatusPill
import com.example.ui.components.ThanhTriAiModelSelector
import com.example.ui.components.formatCompactNumber
import com.example.ui.components.formatDateTime
import com.example.ui.components.liquidGlassFilterChipBorder
import com.example.ui.components.liquidGlassFilterChipColors
import com.example.ui.components.liquidGlassSwitchColors
import com.example.ui.components.liquidGlassTextFieldColors
import com.example.ui.security.SecurityCenterState
import com.example.ui.theme.CobaltBright
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.CyanBright
import com.example.ui.theme.CyanIce
import com.example.ui.theme.EmeraldContainerDark
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GlassSpecularWhite
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.RoseError
import com.example.ui.theme.VioletIridescent
import com.example.ui.viewmodel.DataUiState
import com.example.ui.viewmodel.OperationFeedback
import kotlinx.coroutines.launch

private val REPORT_HOUR_PRESETS = listOf(8, 12, 19, 21)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReportsScreen(
    userProfileState: DataUiState<UserProfile?>,
    pagesState: DataUiState<List<FacebookPage>>,
    reportsState: DataUiState<List<DailyReport>>,
    reportActionState: OperationFeedback,
    securityState: SecurityCenterState,
    appUpdateState: AppUpdateUiState,
    selectedAiModel: ThanhTriAiModel,
    selectedThinkingLevel: AiThinkingLevel,
    onSelectAiModel: (ThanhTriAiModel) -> Unit,
    onSelectThinkingLevel: (AiThinkingLevel) -> Unit,
    fallbackUserName: String,
    fallbackUserEmail: String,
    fallbackUserPhoto: String?,
    onGenerateDailyReportNow: () -> Unit,
    onUpdateAutoReportSchedule: (Boolean, Int, Int) -> Unit,
    onDeleteReport: (String) -> Unit,
    onCheckRemoteUpdate: () -> Unit,
    onPerformRemoteUpdate: () -> Unit,
    onToggleAutoUpdate: (Boolean) -> Unit,
    onToggleWifiOnlyUpdate: (Boolean) -> Unit,
    onSaveGitHubRepoSlug: (String) -> Unit,
    onSaveCustomUpdateFeedUrl: (String) -> Unit,
    onOpenSecurityCenter: () -> Unit,
    onSignOutClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val adaptive = LocalAdaptiveLayout.current

    val profile = (userProfileState as? DataUiState.Success)?.data
    val autoEnabled = profile?.autoReportEnabled ?: true
    val reportHour = profile?.reportHour ?: 21
    val reportMinute = profile?.reportMinute ?: 0
    val formattedScheduleTime = remember(reportHour, reportMinute) {
        "${reportHour.toString().padStart(2, '0')}:${reportMinute.toString().padStart(2, '0')}"
    }
    val reports = (reportsState as? DataUiState.Success)?.data.orEmpty()
    val pages = (pagesState as? DataUiState.Success)?.data.orEmpty()
    val effectiveEmail = profile?.email?.ifBlank { fallbackUserEmail } ?: fallbackUserEmail

    var showTimePickerDialog by remember { mutableStateOf(false) }
    var showAdvancedUpdateSource by remember { mutableStateOf(false) }
    var githubRepoDraft by remember(appUpdateState.githubRepoSlug) {
        mutableStateOf(appUpdateState.githubRepoSlug)
    }
    var customFeedDraft by remember(appUpdateState.customFeedUrl) {
        mutableStateOf(appUpdateState.customFeedUrl)
    }
    var pendingExportReports by remember { mutableStateOf<List<DailyReport>?>(null) }
    var activeExportFormat by remember { mutableStateOf<ReportExportFormat?>(null) }
    var isExporting by remember { mutableStateOf(false) }
    var exportFeedbackMessage by remember { mutableStateOf<String?>(null) }
    var exportErrorMessage by remember { mutableStateOf<String?>(null) }
    var lastExportedUri by remember { mutableStateOf<Uri?>(null) }
    var lastExportedMime by remember { mutableStateOf<String?>(null) }

    val handleExportResult: (Uri?, ReportExportFormat) -> Unit = { uri, format ->
        val targetReports = pendingExportReports.orEmpty()
        pendingExportReports = null
        activeExportFormat = null
        if (uri != null && targetReports.isNotEmpty()) {
            scope.launch {
                isExporting = true
                exportErrorMessage = null
                exportFeedbackMessage = null
                ReportExporter.exportToUri(
                    context = context,
                    uri = uri,
                    format = format,
                    reports = targetReports,
                    pages = pages,
                    accountEmail = effectiveEmail
                ).fold(
                    onSuccess = { msg ->
                        isExporting = false
                        exportFeedbackMessage = msg
                        lastExportedUri = uri
                        lastExportedMime = format.mimeType
                    },
                    onFailure = { err ->
                        isExporting = false
                        exportErrorMessage = err.localizedMessage ?: "Không thể lưu tệp báo cáo."
                    }
                )
            }
        }
    }

    // Zero-permission Android SAF CreateDocument launchers for each exact MIME type
    val excelLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(ReportExportFormat.EXCEL.mimeType)
    ) { uri -> handleExportResult(uri, ReportExportFormat.EXCEL) }

    val wordLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(ReportExportFormat.WORD.mimeType)
    ) { uri -> handleExportResult(uri, ReportExportFormat.WORD) }

    val pdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(ReportExportFormat.PDF.mimeType)
    ) { uri -> handleExportResult(uri, ReportExportFormat.PDF) }

    val htmlLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(ReportExportFormat.HTML.mimeType)
    ) { uri -> handleExportResult(uri, ReportExportFormat.HTML) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    fun launchExport(format: ReportExportFormat) {
        val targetReports = pendingExportReports.orEmpty()
        if (targetReports.isEmpty()) return
        activeExportFormat = format
        val suggestedName = ReportExporter.buildSuggestedFileName(targetReports, format)
        when (format) {
            ReportExportFormat.EXCEL -> excelLauncher.launch(suggestedName)
            ReportExportFormat.WORD -> wordLauncher.launch(suggestedName)
            ReportExportFormat.PDF -> pdfLauncher.launch(suggestedName)
            ReportExportFormat.HTML -> htmlLauncher.launch(suggestedName)
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = adaptive.horizontalPadding, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(adaptive.itemSpacing)
    ) {
        item(key = "reports_header") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                AutoFitText(
                    text = "Báo Cáo Tương Tác & Bảo Mật",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    minFontSize = 16.sp
                )
                Text(
                    text = "Tùy chỉnh giờ tự động báo cáo mỗi ngày, phân tích bằng Thanh Trì AI và tải xuống Excel, Word, PDF hoặc HTML.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Automated Daily Reporting 3D Liquid Glass Config Card
        item(key = "reports_config") {
            LiquidGlassCard(
                cornerRadius = 24.dp,
                accentColor = CyanBright,
                elevated = true,
                depthThickness = 3.5.dp,
                contentPadding = PaddingValues(adaptive.cardPadding),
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
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            LiquidGlassIconOrb(size = 38.dp, accentColor = CyanBright) {
                                Icon(
                                    imageVector = Icons.Filled.NotificationsActive,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                AutoFitText(
                                    text = "Tự động báo cáo hàng ngày",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    minFontSize = 12.sp
                                )
                                AutoFitText(
                                    text = if (autoEnabled) "Chạy nền mỗi ngày lúc $formattedScheduleTime"
                                    else "Đang tạm dừng báo cáo tự động",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (autoEnabled) CyanIce else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    minFontSize = 10.sp
                                )
                            }
                        }

                        Switch(
                            checked = autoEnabled,
                            onCheckedChange = { enabled ->
                                if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                                onUpdateAutoReportSchedule(enabled, reportHour, reportMinute)
                            },
                            colors = liquidGlassSwitchColors(),
                            modifier = Modifier.testTag("auto_report_switch")
                        )
                    }

                    // Custom Time Selector Row + Quick Presets
                    LiquidGlassInsetWell(
                        cornerRadius = 16.dp,
                        accentColor = CyanBright,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                        imageVector = Icons.Filled.AccessTime,
                                        contentDescription = null,
                                        tint = CyanIce,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    AutoFitText(
                                        text = "Giờ tự động chạy: $formattedScheduleTime",
                                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                                        color = Color.White,
                                        maxLines = 1,
                                        minFontSize = 11.sp
                                    )
                                }
                                LiquidGlassTonalButton(
                                    onClick = { showTimePickerDialog = true },
                                    tint = CyanBright,
                                    height = 38.dp,
                                    cornerRadius = 12.dp,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.testTag("custom_report_time_button")
                                ) {
                                    AutoFitText(
                                        text = "Tùy chỉnh giờ",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        minFontSize = 10.sp
                                    )
                                }
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                REPORT_HOUR_PRESETS.forEach { hour ->
                                    val selected = reportHour == hour && reportMinute == 0
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                            }
                                            onUpdateAutoReportSchedule(true, hour, 0)
                                        },
                                        label = {
                                            AutoFitText(
                                                text = "${hour.toString().padStart(2, '0')}:00",
                                                style = MaterialTheme.typography.labelMedium,
                                                maxLines = 1,
                                                minFontSize = 10.sp
                                            )
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = liquidGlassFilterChipColors(),
                                        border = liquidGlassFilterChipBorder(selected)
                                    )
                                }
                            }
                        }
                    }

                    ThanhTriAiModelSelector(
                        selectedModel = selectedAiModel,
                        onSelectModel = onSelectAiModel,
                        selectedThinkingLevel = selectedThinkingLevel,
                        onSelectThinkingLevel = onSelectThinkingLevel,
                    )

                    if (!reportActionState.error.isNullOrBlank()) {
                        LiquidGlassBanner(isError = true) {
                            Text(
                                text = reportActionState.error,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                    }

                    if (!reportActionState.message.isNullOrBlank()) {
                        LiquidGlassBanner(isError = false) {
                            Text(
                                text = reportActionState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFD1FAE5),
                            )
                        }
                    }

                    LiquidGlassButton(
                        onClick = onGenerateDailyReportNow,
                        enabled = !reportActionState.isLoading,
                        startColor = CyanBright,
                        endColor = CobaltPrimary,
                        height = 50.dp,
                        cornerRadius = 18.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("run_daily_report_now_button")
                    ) {
                        if (reportActionState.isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            AutoFitText(
                                text = "Thanh Trì AI (${selectedAiModel.displayName}) đang phân tích...",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                minFontSize = 10.sp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Insights,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            AutoFitText(
                                text = "Tạo báo cáo hiệu suất hôm nay ngay",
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

        // Export Feedback Banner
        if (!exportFeedbackMessage.isNullOrBlank() || !exportErrorMessage.isNullOrBlank()) {
            item(key = "export_feedback_banner") {
                val isErr = !exportErrorMessage.isNullOrBlank()
                LiquidGlassBanner(isError = isErr) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = exportErrorMessage ?: exportFeedbackMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isErr) MaterialTheme.colorScheme.onErrorContainer else Color(0xFFD1FAE5)
                        )
                        val savedUri = lastExportedUri
                        val savedMime = lastExportedMime
                        if (!isErr && savedUri != null && !savedMime.isNullOrBlank()) {
                            LiquidGlassTonalButton(
                                onClick = {
                                    try {
                                        val openIntent = Intent(Intent.ACTION_VIEW).apply {
                                            setDataAndType(savedUri, savedMime)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                        context.startActivity(Intent.createChooser(openIntent, "Mở tệp báo cáo"))
                                    } catch (_: Exception) {
                                        exportErrorMessage = "Không tìm thấy ứng dụng hỗ trợ mở định dạng này trên máy."
                                    }
                                },
                                tint = EmeraldSuccess,
                                height = 40.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("open_exported_report_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                AutoFitText(
                                    text = "Mở tệp báo cáo vừa tải",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    minFontSize = 10.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        // Daily Reports History Header + Bulk Export Button
        item(key = "reports_history_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AutoFitText(
                    text = "Lịch sử báo cáo (${reports.size})",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    minFontSize = 14.sp,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (reports.isNotEmpty()) {
                    Spacer(modifier = Modifier.width(8.dp))
                    LiquidGlassTonalButton(
                        onClick = { pendingExportReports = reports },
                        enabled = !isExporting,
                        tint = VioletIridescent,
                        height = 40.dp,
                        cornerRadius = 14.dp,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("export_all_reports_button")
                    ) {
                        if (isExporting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(15.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Download,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            AutoFitText(
                                text = "Tải file",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                minFontSize = 10.sp
                            )
                        }
                    }
                }
            }
        }

        when (reportsState) {
            is DataUiState.Loading -> {
                item(key = "reports_loading") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(color = CyanBright)
                    }
                }
            }

            is DataUiState.Error -> {
                item(key = "reports_error") {
                    LiquidGlassBanner(isError = true) {
                        Text(
                            text = reportsState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }

            is DataUiState.Success -> {
                if (reports.isEmpty()) {
                    item(key = "reports_empty") {
                        LiquidGlassCard(
                            cornerRadius = 24.dp,
                            accentColor = CyanBright,
                            depthThickness = 3.dp,
                            contentPadding = PaddingValues(20.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                LiquidGlassIconOrb(size = 52.dp, accentColor = CyanBright) {
                                    Icon(
                                        imageVector = Icons.Filled.AutoAwesome,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(25.dp)
                                    )
                                }
                                AutoFitText(
                                    text = "Chưa có báo cáo hàng ngày",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    minFontSize = 12.sp
                                )
                                Text(
                                    text = "Bấm nút ở trên sau khi kết nối Fanpage để Thanh Trì AI tổng hợp báo cáo đầu tiên và tải xuống Excel, Word, PDF hoặc HTML.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(reports, key = { it.id }, contentType = { "daily_report" }) { report ->
                        DailyReportCard(
                            report = report,
                            onExport = { pendingExportReports = listOf(report) },
                            onDelete = { onDeleteReport(report.id) }
                        )
                    }
                }
            }
        }

        // Remote Zero-USB Auto-Update (OTA) 3D Liquid Glass Card
        item(key = "remote_update_card") {
            Spacer(modifier = Modifier.height(4.dp))
            LiquidGlassCard(
                cornerRadius = 24.dp,
                accentColor = if (appUpdateState.hasActionableUpdate) EmeraldSuccess else CyanBright,
                elevated = true,
                depthThickness = 3.5.dp,
                contentPadding = PaddingValues(adaptive.cardPadding),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("remote_update_card")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            LiquidGlassIconOrb(
                                size = 38.dp,
                                accentColor = if (appUpdateState.hasActionableUpdate) EmeraldSuccess else CyanBright
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.SystemUpdate,
                                    contentDescription = "Cập nhật ứng dụng từ xa",
                                    tint = Color.White,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                AutoFitText(
                                    text = "Cập nhật không cần Google Play / USB",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    minFontSize = 11.sp
                                )
                                AutoFitText(
                                    text = "Bản hiện tại: v${appUpdateState.currentVersionName} (Build ${appUpdateState.currentVersionCode})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CyanIce,
                                    maxLines = 1,
                                    minFontSize = 10.sp
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        StatusPill(
                            text = if (appUpdateState.autoUpdateEnabled) "Tự động BẬT" else "Đang tắt",
                            containerColor = if (appUpdateState.autoUpdateEnabled) {
                                EmeraldContainerDark.copy(alpha = 0.85f)
                            } else {
                                MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f)
                            },
                            contentColor = if (appUpdateState.autoUpdateEnabled) {
                                EmeraldSuccess
                            } else {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            }
                        )
                    }

                    LiquidGlassInsetWell(
                        cornerRadius = 16.dp,
                        accentColor = CyanBright,
                        contentPadding = PaddingValues(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = when (appUpdateState.phase) {
                                    RemoteUpdatePhase.CHECKING -> "Đang kiểm tra bản cập nhật mới qua mạng..."
                                    RemoteUpdatePhase.DOWNLOADING -> "Đang tự động tải bản cập nhật (${(appUpdateState.downloadProgress * 100).toInt()}%)..."
                                    RemoteUpdatePhase.DOWNLOADED_READY_TO_INSTALL ->
                                        "Bản mới ${appUpdateState.availableVersionName} đã tải xong! Nhấn bên dưới để cài đặt."
                                    RemoteUpdatePhase.UPDATE_AVAILABLE ->
                                        "Có phiên bản mới ${appUpdateState.availableVersionName}: ${appUpdateState.releaseNotes.ifBlank { "Sẵn sàng cập nhật tự động qua mạng." }}"
                                    RemoteUpdatePhase.UP_TO_DATE ->
                                        "Đã đồng bộ • Bạn đang dùng bản mới nhất."
                                    RemoteUpdatePhase.ERROR ->
                                        appUpdateState.errorMessage ?: "Không thể kết nối máy chủ cập nhật lúc này."
                                    RemoteUpdatePhase.IDLE ->
                                        "Hệ thống tự kiểm tra bản mới qua Đám mây & GitHub Releases mà không cần Google Play."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White
                            )
                            Text(
                                text = if (appUpdateState.githubRepoSlug.isNotBlank()) {
                                    "Kênh GitHub Auto-OTA: ${appUpdateState.githubRepoSlug} (Đã liên kết)"
                                } else {
                                    "Kênh đồng bộ Đám mây trực tiếp đang hoạt động (dán link GitHub bên dưới để tự đóng gói APK mỗi khi Push)"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (appUpdateState.githubRepoSlug.isNotBlank()) EmeraldSuccess else CyanIce
                            )
                            if (appUpdateState.lastCheckedAtMillis > 0L) {
                                Text(
                                    text = "Kiểm tra gần nhất: ${formatDateTime(appUpdateState.lastCheckedAtMillis)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    if (!appUpdateState.statusMessage.isNullOrBlank() &&
                        appUpdateState.phase != RemoteUpdatePhase.CHECKING &&
                        appUpdateState.phase != RemoteUpdatePhase.UP_TO_DATE
                    ) {
                        LiquidGlassBanner(isError = false) {
                            Text(
                                text = appUpdateState.statusMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFD1FAE5)
                            )
                        }
                    }

                    if (!appUpdateState.errorMessage.isNullOrBlank() &&
                        appUpdateState.phase != RemoteUpdatePhase.ERROR
                    ) {
                        LiquidGlassBanner(isError = true) {
                            Text(
                                text = appUpdateState.errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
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
                    }

                    // Zero-Play 1-step GitHub Auto-OTA connection (paired with .github/workflows/auto-ota-release.yml)
                    LiquidGlassInsetWell(
                        cornerRadius = 16.dp,
                        accentColor = VioletIridescent,
                        contentPadding = PaddingValues(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            AutoFitText(
                                text = "Tự động đóng gói & đẩy sang điện thoại (Không cần Google Play)",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                                maxLines = 1,
                                minFontSize = 10.sp
                            )
                            Text(
                                text = "1. Chỉnh sửa ứng dụng tại đây và bấm Push to GitHub.\n" +
                                    "2. GitHub tự biên dịch file APK mới với cùng chữ ký bảo mật.\n" +
                                    "3. Điện thoại tự nhận thông báo & cập nhật 1 chạm giữ nguyên dữ liệu.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = githubRepoDraft,
                                onValueChange = { githubRepoDraft = it },
                                label = { Text("Link kho GitHub của bạn") },
                                placeholder = { Text("https://github.com/ten-ban/pagepulse") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = liquidGlassTextFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("github_repo_slug_input")
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (appUpdateState.githubRepoSlug.isNotBlank()) {
                                    LiquidGlassTonalButton(
                                        onClick = {
                                            githubRepoDraft = ""
                                            onSaveGitHubRepoSlug("")
                                        },
                                        tint = RoseError,
                                        height = 42.dp,
                                        modifier = Modifier.weight(0.85f)
                                    ) {
                                        AutoFitText(
                                            text = "Gỡ liên kết",
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                            minFontSize = 10.sp
                                        )
                                    }
                                }
                                LiquidGlassTonalButton(
                                    onClick = { onSaveGitHubRepoSlug(githubRepoDraft) },
                                    tint = EmeraldSuccess,
                                    height = 42.dp,
                                    modifier = Modifier
                                        .weight(1.3f)
                                        .testTag("save_github_repo_button")
                                ) {
                                    AutoFitText(
                                        text = "Kết nối tự động",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        minFontSize = 10.sp
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            AutoFitText(
                                text = "Tự động kiểm tra mỗi 12 giờ",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                minFontSize = 11.sp
                            )
                            Text(
                                text = "Tự kiểm tra ngầm khi mở ứng dụng và thông báo ngay khi có bản mới",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = appUpdateState.autoUpdateEnabled,
                            onCheckedChange = { enabled ->
                                if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                                onToggleAutoUpdate(enabled)
                            },
                            colors = liquidGlassSwitchColors(),
                            modifier = Modifier.testTag("auto_update_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Wifi,
                                contentDescription = null,
                                tint = CyanBright,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                AutoFitText(
                                    text = "Chỉ kiểm tra qua Wi-Fi",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    minFontSize = 11.sp
                                )
                                Text(
                                    text = "Tiết kiệm 4G/5G khi tải kiểm tra tự động chạy nền",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = appUpdateState.wifiOnlyEnabled,
                            onCheckedChange = onToggleWifiOnlyUpdate,
                            enabled = appUpdateState.autoUpdateEnabled,
                            colors = liquidGlassSwitchColors(),
                            modifier = Modifier.testTag("wifi_only_update_switch")
                        )
                    }

                    if (appUpdateState.phase == RemoteUpdatePhase.UPDATE_AVAILABLE ||
                        appUpdateState.phase == RemoteUpdatePhase.DOWNLOADED_READY_TO_INSTALL
                    ) {
                        LiquidGlassButton(
                            onClick = onPerformRemoteUpdate,
                            startColor = EmeraldSuccess,
                            endColor = Color(0xFF047857),
                            height = 50.dp,
                            cornerRadius = 18.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("perform_remote_update_button")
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
                                    "Cập nhật từ xa ngay (${appUpdateState.availableVersionName})"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                minFontSize = 10.5.sp
                            )
                        }
                    }

                    LiquidGlassTonalButton(
                        onClick = onCheckRemoteUpdate,
                        enabled = appUpdateState.phase != RemoteUpdatePhase.CHECKING &&
                            appUpdateState.phase != RemoteUpdatePhase.DOWNLOADING,
                        tint = CyanBright,
                        height = 44.dp,
                        cornerRadius = 16.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("check_remote_update_button")
                    ) {
                        if (appUpdateState.phase == RemoteUpdatePhase.CHECKING) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            AutoFitText(
                                text = "Đang kiểm tra bản mới...",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                minFontSize = 10.5.sp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            AutoFitText(
                                text = "Kiểm tra cập nhật ngay",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                minFontSize = 10.5.sp
                            )
                        }
                    }

                    TextButton(
                        onClick = { showAdvancedUpdateSource = !showAdvancedUpdateSource },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("toggle_advanced_update_source")
                    ) {
                        Text(
                            text = if (showAdvancedUpdateSource) {
                                "Ẩn nguồn JSON HTTPS nâng cao"
                            } else {
                                "Link JSON HTTPS tùy chỉnh (Tùy chọn)"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = CyanIce
                        )
                    }

                    if (showAdvancedUpdateSource) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Chỉ nhập link JSON HTTPS bên dưới nếu bạn dùng máy chủ phát hành riêng thay cho GitHub hoặc Kênh Đám Mây:",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = customFeedDraft,
                                onValueChange = { customFeedDraft = it },
                                label = { Text("URL JSON phát hành (https://...)") },
                                placeholder = { Text("https://example.com/pagepulse-release.json") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                colors = liquidGlassTextFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("custom_update_feed_input")
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                LiquidGlassTonalButton(
                                    onClick = {
                                        customFeedDraft = ""
                                        onSaveCustomUpdateFeedUrl("")
                                    },
                                    tint = VioletIridescent,
                                    height = 40.dp,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Mặc định", style = MaterialTheme.typography.labelMedium)
                                }
                                LiquidGlassTonalButton(
                                    onClick = { onSaveCustomUpdateFeedUrl(customFeedDraft) },
                                    tint = CyanBright,
                                    height = 40.dp,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("save_custom_update_feed_button")
                                ) {
                                    Text("Lưu & Kiểm tra", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Hardware Encryption & Google Authenticator 2FA 3D Liquid Glass Card
        item(key = "security_card") {
            Spacer(modifier = Modifier.height(4.dp))
            LiquidGlassCard(
                cornerRadius = 24.dp,
                accentColor = if (securityState.twoFactorEnabled) EmeraldSuccess else CobaltBright,
                elevated = true,
                depthThickness = 3.5.dp,
                contentPadding = PaddingValues(adaptive.cardPadding),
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
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            LiquidGlassIconOrb(size = 38.dp, accentColor = EmeraldSuccess) {
                                Icon(
                                    imageVector = Icons.Filled.EnhancedEncryption,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            AutoFitText(
                                text = "Mã hóa & Xác thực 2 lớp (2FA)",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                minFontSize = 11.5.sp,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        StatusPill(
                            text = if (securityState.twoFactorEnabled) "2FA Bật" else "Chưa bật",
                            containerColor = if (securityState.twoFactorEnabled) EmeraldContainerDark.copy(alpha = 0.85f)
                            else MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f),
                            contentColor = if (securityState.twoFactorEnabled) EmeraldSuccess
                            else MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }

                    Text(
                        text = "${securityState.hardwareLevel.labelVi} • " +
                            if (securityState.biometricEnabled) "Xác thực vân tay BẬT" else "Xác thực vân tay TẮT",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    LiquidGlassButton(
                        onClick = onOpenSecurityCenter,
                        startColor = if (securityState.twoFactorEnabled) EmeraldSuccess else CyanBright,
                        endColor = if (securityState.twoFactorEnabled) Color(0xFF047857) else CobaltPrimary,
                        height = 48.dp,
                        cornerRadius = 18.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reports_open_security_center_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Shield,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        AutoFitText(
                            text = if (securityState.twoFactorEnabled) "Quản lý Google Authenticator & Mã hóa"
                            else "Bật xác thực 2 lớp Google Authenticator",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            minFontSize = 10.5.sp
                        )
                    }
                }
            }
        }

        // Secure Account & Sign Out Section
        item(key = "account_card") {
            Spacer(modifier = Modifier.height(4.dp))
            LiquidGlassCard(
                cornerRadius = 24.dp,
                accentColor = VioletIridescent,
                depthThickness = 3.dp,
                contentPadding = PaddingValues(adaptive.cardPadding),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val photo = profile?.photoUrl?.takeIf { it.isNotBlank() } ?: fallbackUserPhoto
                        if (!photo.isNullOrBlank()) {
                            AsyncImage(
                                model = photo,
                                contentDescription = "Ảnh tài khoản",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .border(
                                        width = 1.4.dp,
                                        brush = Brush.linearGradient(
                                            listOf(GlassSpecularWhite.copy(alpha = 0.7f), VioletIridescent)
                                        ),
                                        shape = CircleShape
                                    )
                            )
                        } else {
                            LiquidGlassIconOrb(size = 48.dp, accentColor = CobaltBright) {
                                Icon(
                                    imageVector = Icons.Filled.Person,
                                    contentDescription = null,
                                    tint = Color.White
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            AutoFitText(
                                text = profile?.displayName?.ifBlank { fallbackUserName } ?: fallbackUserName,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                minFontSize = 12.sp
                            )
                            AutoFitText(
                                text = effectiveEmail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                minFontSize = 10.sp
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VerifiedUser,
                            contentDescription = null,
                            tint = EmeraldSuccess,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Bảo vệ đa lớp: Google Sign-In • Firestore phân tách UID • Token mã hóa AES-256 trên thiết bị.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    LiquidGlassTonalButton(
                        onClick = onSignOutClick,
                        tint = RoseError,
                        height = 46.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        AutoFitText(
                            text = "Đăng xuất an toàn",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            minFontSize = 11.sp
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    // Custom Daily Report Time Picker Dialog (Exact Hour + Minute)
    if (showTimePickerDialog) {
        val timePickerState = rememberTimePickerState(
            initialHour = reportHour,
            initialMinute = reportMinute,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showTimePickerDialog = false },
            containerColor = Color(0xF50B1631),
            title = {
                AutoFitText(
                    text = "Chọn giờ tự động báo cáo",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    maxLines = 1,
                    minFontSize = 14.sp
                )
            },
            text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TimePicker(
                        state = timePickerState,
                        colors = TimePickerDefaults.colors(
                            clockDialColor = Color(0xFF102044),
                            selectorColor = CyanBright,
                            containerColor = Color(0xFF0B1631),
                            timeSelectorSelectedContainerColor = CobaltPrimary,
                            timeSelectorUnselectedContainerColor = Color(0xFF13244A),
                            timeSelectorSelectedContentColor = Color.White,
                            timeSelectorUnselectedContentColor = Color(0xFFCBD5E1),
                            clockDialSelectedContentColor = Color(0xFF041433),
                            clockDialUnselectedContentColor = Color.White,
                        )
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        onUpdateAutoReportSchedule(true, timePickerState.hour, timePickerState.minute)
                        showTimePickerDialog = false
                    },
                    modifier = Modifier.testTag("confirm_custom_report_time_button")
                ) {
                    Text("Lưu lịch", color = CyanIce, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePickerDialog = false }) {
                    Text("Hủy", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }

    // Report Export Format Selection Dialog (Excel, Word, PDF, HTML)
    if (pendingExportReports != null && activeExportFormat == null) {
        val count = pendingExportReports?.size ?: 0
        AlertDialog(
            onDismissRequest = { pendingExportReports = null },
            containerColor = Color(0xF50B1631),
            title = {
                AutoFitText(
                    text = if (count == 1) "Tải xuống báo cáo ngày" else "Tải xuống $count báo cáo",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    maxLines = 1,
                    minFontSize = 14.sp
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Chọn định dạng tệp muốn tải về máy (hỗ trợ đầy đủ tiếng Việt & số liệu Fanpage):",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    ExportFormatOptionButton(
                        icon = Icons.Filled.TableChart,
                        tint = EmeraldSuccess,
                        title = "Excel (.xlsx)",
                        subtitle = "Bảng tính tổng hợp số liệu & chi tiết Fanpage",
                        testTagName = "export_format_xlsx",
                        onClick = { launchExport(ReportExportFormat.EXCEL) }
                    )
                    ExportFormatOptionButton(
                        icon = Icons.Filled.Description,
                        tint = CobaltBright,
                        title = "Word (.docx)",
                        subtitle = "Văn bản báo cáo hoàn chỉnh dễ chỉnh sửa",
                        testTagName = "export_format_docx",
                        onClick = { launchExport(ReportExportFormat.WORD) }
                    )
                    ExportFormatOptionButton(
                        icon = Icons.Filled.PictureAsPdf,
                        tint = RoseError,
                        title = "PDF (.pdf)",
                        subtitle = "Tài liệu trình bày chuyên nghiệp, in ấn ngay",
                        testTagName = "export_format_pdf",
                        onClick = { launchExport(ReportExportFormat.PDF) }
                    )
                    ExportFormatOptionButton(
                        icon = Icons.Filled.Code,
                        tint = VioletIridescent,
                        title = "HTML (.html)",
                        subtitle = "Trang web tương tác mở trực tiếp trên trình duyệt",
                        testTagName = "export_format_html",
                        onClick = { launchExport(ReportExportFormat.HTML) }
                    )
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { pendingExportReports = null }) {
                    Text("Đóng", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }
}

@Composable
private fun ExportFormatOptionButton(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    testTagName: String,
    onClick: () -> Unit,
) {
    LiquidGlassTonalButton(
        onClick = onClick,
        tint = tint,
        height = 54.dp,
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTagName)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            AutoFitText(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                minFontSize = 11.sp
            )
            AutoFitText(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                minFontSize = 9.5.sp
            )
        }
    }
}

@Composable
private fun DailyReportCard(
    report: DailyReport,
    onExport: () -> Unit,
    onDelete: () -> Unit,
) {
    val adaptive = LocalAdaptiveLayout.current
    LiquidGlassCard(
        cornerRadius = 22.dp,
        accentColor = CobaltBright,
        depthThickness = 3.dp,
        contentPadding = PaddingValues(adaptive.cardPadding),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    StatusPill(
                        text = report.dateKey,
                        containerColor = CobaltPrimary.copy(alpha = 0.34f),
                        contentColor = Color(0xFFE0F2FE)
                    )
                    StatusPill(
                        text = if (report.triggeredBy == "AUTO") "Tự động" else "Thủ công",
                        containerColor = CyanBright.copy(alpha = 0.24f),
                        contentColor = Color(0xFFE0F7FF)
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onExport,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("export_single_report_${report.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = "Tải báo cáo ngày ${report.dateKey}",
                            tint = CyanIce,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "Xóa báo cáo",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            LiquidGlassInsetWell(
                cornerRadius = 16.dp,
                accentColor = CyanBright,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    ReportStat("Trang", report.totalPages.toString(), Modifier.weight(1f))
                    ReportStat("Tiếp cận", formatCompactNumber(report.totalReach), Modifier.weight(1f))
                    ReportStat("Tương tác", formatCompactNumber(report.totalInteractions), Modifier.weight(1f))
                    ReportStat("Tỷ lệ TB", "${"%.2f".format(report.avgEngagementRate)}%", Modifier.weight(1f))
                }
            }

            if (report.topPageName.isNotBlank()) {
                AutoFitText(
                    text = "Trang dẫn đầu: ${report.topPageName}",
                    style = MaterialTheme.typography.labelLarge,
                    color = EmeraldSuccess,
                    maxLines = 1,
                    minFontSize = 10.5.sp
                )
            }

            Text(
                text = report.aiSummary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (report.aiRecommendations.isNotEmpty()) {
                LiquidGlassInsetWell(
                    cornerRadius = 16.dp,
                    accentColor = VioletIridescent,
                    contentPadding = PaddingValues(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        AutoFitText(
                            text = "Đề xuất tối ưu từ Thanh Trì AI:",
                            style = MaterialTheme.typography.labelLarge,
                            color = CyanBright,
                            maxLines = 1,
                            minFontSize = 11.sp
                        )
                        report.aiRecommendations.forEachIndexed { idx, rec ->
                            Text(
                                text = "${idx + 1}. $rec",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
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
            minFontSize = 10.sp
        )
        AutoFitText(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            minFontSize = 9.sp
        )
    }
}
