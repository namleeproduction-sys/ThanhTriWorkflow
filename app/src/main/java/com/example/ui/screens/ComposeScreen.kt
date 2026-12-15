package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.core.FacebookPersonalShareHelper
import com.example.data.ai.AiThinkingLevel
import com.example.data.ai.ThanhTriAiModel
import com.example.model.BroadcastSummary
import com.example.model.FacebookPage
import com.example.model.PersonalFacebookProfile
import com.example.model.PostAudienceOption
import com.example.model.PostRecord
import com.example.model.PostStatus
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
import com.example.ui.components.VoiceMicIconButton
import com.example.ui.components.formatDateTime
import com.example.ui.components.liquidGlassFilterChipBorder
import com.example.ui.components.liquidGlassFilterChipColors
import com.example.ui.components.liquidGlassSwitchColors
import com.example.ui.components.liquidGlassTextFieldColors
import com.example.ui.theme.CobaltBright
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.CyanBright
import com.example.ui.theme.CyanIce
import com.example.ui.theme.EmeraldContainerDark
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GlassSpecularWhite
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.VioletIridescent
import com.example.ui.viewmodel.ComposerUiState
import com.example.ui.viewmodel.DataUiState
import com.example.ui.viewmodel.WeeklyPlannerUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private enum class WorkflowSection {
    ONE_TAP,
    WEEKLY_SCHEDULE,
}

/**
 * Unified "Thanh Tri Workflow" screen combining:
 * 1) 1-Tap Multi-Channel Composer & Thanh Trì AI Writer (with Voice Input, Audience Picker & Auto Story Sharing)
 * 2) Full 7-Day Automated Weekly Content Planner & Schedule Queue
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ComposeScreen(
    pagesState: DataUiState<List<FacebookPage>>,
    personalProfile: PersonalFacebookProfile?,
    composerState: ComposerUiState,
    postsState: DataUiState<List<PostRecord>>,
    weeklyState: WeeklyPlannerUiState,
    selectedAiModel: ThanhTriAiModel,
    selectedThinkingLevel: AiThinkingLevel,
    onSelectAiModel: (ThanhTriAiModel) -> Unit,
    onSelectThinkingLevel: (AiThinkingLevel) -> Unit,
    onTogglePage: (FacebookPage) -> Unit,
    onTogglePersonalProfile: () -> Unit,
    onSelectAllPages: (Boolean) -> Unit,
    onPromptChange: (String) -> Unit,
    onAudienceChange: (PostAudienceOption) -> Unit,
    onAutoShareToStoryChange: (Boolean) -> Unit,
    onTitleChange: (String) -> Unit,
    onContentChange: (String) -> Unit,
    onHashtagsChange: (String) -> Unit,
    onGenerateWithAi: (Bitmap?) -> Unit,
    onBroadcastOneTap: (Uri?) -> Unit,
    onGoalChange: (String) -> Unit,
    onNicheChange: (String) -> Unit,
    onPostsCountChange: (Int) -> Unit,
    onGenerateWeeklyPlan: () -> Unit,
    onSyncPostToFacebook: (PostRecord, Boolean) -> Unit,
    onDeletePost: (String) -> Unit,
    onOpenConnectSheet: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val adaptive = LocalAdaptiveLayout.current
    val pages = (pagesState as? DataUiState.Success)?.data.orEmpty()
    val allPosts = (postsState as? DataUiState.Success)?.data.orEmpty()
    val scheduledPosts = remember(allPosts) {
        allPosts.sortedBy {
            if (it.postStatus == PostStatus.PUBLISHED) Long.MAX_VALUE else it.scheduledTimeMillis
        }
    }

    val selectedPages = pages.filter { it.selectedForBroadcast }
    val allSelected = pages.isNotEmpty() && selectedPages.size == pages.size
    val personalConnected = personalProfile?.isConnected == true
    val personalSelected = personalConnected && personalProfile?.selectedForBroadcast == true
    val totalSelectedCount = selectedPages.size + if (personalSelected) 1 else 0
    val totalChannelsCount = pages.size + if (personalConnected) 1 else 0

    var activeSection by rememberSaveable { mutableStateOf(WorkflowSection.ONE_TAP) }
    var attachedImageUri by remember { mutableStateOf<Uri?>(null) }
    var personalShareFeedback by remember { mutableStateOf<String?>(null) }
    var voiceFeedback by remember { mutableStateOf<String?>(null) }
    var isDecodingImage by remember { mutableStateOf(false) }
    var handledStorySummaryRef by remember { mutableStateOf<BroadcastSummary?>(null) }

    val fullCaption = remember(composerState.content, composerState.hashtags) {
        if (composerState.hashtags.isBlank()) composerState.content.trim()
        else "${composerState.content.trim()}\n\n${composerState.hashtags.trim()}"
    }

    // Automatically trigger Facebook Story composer handoff when post succeeds and Story fallback is needed
    LaunchedEffect(composerState.lastBroadcastSummary) {
        val summary = composerState.lastBroadcastSummary ?: return@LaunchedEffect
        if (summary !== handledStorySummaryRef) {
            handledStorySummaryRef = summary
            if (summary.autoShareToStoryRequested && summary.needsFacebookStoryFallback && summary.successCount > 0 && fullCaption.isNotBlank()) {
                personalShareFeedback = FacebookPersonalShareHelper.shareToFacebookStory(
                    context = context,
                    fullCaption = fullCaption,
                    imageUri = attachedImageUri
                )
            }
        }
    }

    // Zero-permission Android Photo Picker (Google Play policy compliant)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            attachedImageUri = uri
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        contentPadding = PaddingValues(horizontal = adaptive.horizontalPadding, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(adaptive.itemSpacing)
    ) {
        item(key = "workflow_header") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                AutoFitText(
                    text = "Thanh Tri Workflow",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    minFontSize = 18.sp
                )
                Text(
                    text = "Tạo nội dung bằng giọng nói & Thanh Trì AI, đăng 1 chạm kèm chia sẻ lên Tin (Story), và tự động lập lịch cả tuần.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Workflow Sub-View Switcher: Đăng 1 chạm | Lịch tuần
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val isOneTap = activeSection == WorkflowSection.ONE_TAP
                    LiquidGlassTonalButton(
                        onClick = { activeSection = WorkflowSection.ONE_TAP },
                        tint = if (isOneTap) CyanBright else Color(0xFF475569),
                        height = 44.dp,
                        cornerRadius = 16.dp,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("workflow_tab_one_tap")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Bolt,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        AutoFitText(
                            text = "Đăng 1 chạm",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (isOneTap) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            minFontSize = 10.5.sp
                        )
                    }

                    val isWeekly = activeSection == WorkflowSection.WEEKLY_SCHEDULE
                    LiquidGlassTonalButton(
                        onClick = { activeSection = WorkflowSection.WEEKLY_SCHEDULE },
                        tint = if (isWeekly) VioletIridescent else Color(0xFF475569),
                        height = 44.dp,
                        cornerRadius = 16.dp,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("workflow_tab_weekly")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CalendarMonth,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        AutoFitText(
                            text = "Lịch tuần (${scheduledPosts.size})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (isWeekly) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            minFontSize = 10.5.sp
                        )
                    }
                }
            }
        }

        if (!voiceFeedback.isNullOrBlank()) {
            item(key = "voice_feedback_banner") {
                LiquidGlassBanner(isError = true) {
                    Text(
                        text = voiceFeedback.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }
        }

        // Target Channels (Personal Profile + Pages) Selector Bar
        item(key = "workflow_channels") {
            LiquidGlassCard(
                cornerRadius = 22.dp,
                accentColor = CobaltBright,
                depthThickness = 3.5.dp,
                contentPadding = PaddingValues(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AutoFitText(
                            text = "Kênh nhận bài ($totalSelectedCount/$totalChannelsCount)",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            minFontSize = 12.sp,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (pages.isNotEmpty()) {
                            TextButton(
                                onClick = { onSelectAllPages(!allSelected) },
                                modifier = Modifier.testTag("select_all_pages_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.SelectAll,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                AutoFitText(
                                    text = if (allSelected) "Bỏ chọn trang" else "Chọn hết trang",
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    minFontSize = 10.sp
                                )
                            }
                        }
                    }

                    if (pages.isEmpty() && !personalConnected) {
                        LiquidGlassTonalButton(
                            onClick = onOpenConnectSheet,
                            tint = CyanBright,
                            height = 46.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            AutoFitText(
                                text = "Kết nối Trang cá nhân & Fanpage để đăng đồng loạt",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                minFontSize = 10.5.sp
                            )
                        }
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (personalConnected && personalProfile != null) {
                                item(key = "personal_${personalProfile.fbUserId}") {
                                    FilterChip(
                                        selected = personalProfile.selectedForBroadcast,
                                        onClick = onTogglePersonalProfile,
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Filled.Person,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        label = { Text("Trang cá nhân: ${personalProfile.name}") },
                                        shape = RoundedCornerShape(14.dp),
                                        colors = liquidGlassFilterChipColors(),
                                        border = liquidGlassFilterChipBorder(personalProfile.selectedForBroadcast),
                                        modifier = Modifier.testTag("personal_profile_chip")
                                    )
                                }
                            } else {
                                item(key = "connect_personal_chip") {
                                    FilterChip(
                                        selected = false,
                                        onClick = onOpenConnectSheet,
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Filled.Person,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        label = { Text("+ Kết nối Trang cá nhân") },
                                        shape = RoundedCornerShape(14.dp),
                                        colors = liquidGlassFilterChipColors(),
                                        border = liquidGlassFilterChipBorder(false),
                                        modifier = Modifier.testTag("compose_connect_personal_chip")
                                    )
                                }
                            }

                            items(pages, key = { it.id }) { page ->
                                FilterChip(
                                    selected = page.selectedForBroadcast,
                                    onClick = { onTogglePage(page) },
                                    label = { Text(page.name) },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = liquidGlassFilterChipColors(),
                                    border = liquidGlassFilterChipBorder(page.selectedForBroadcast)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (activeSection == WorkflowSection.ONE_TAP) {
            // 1. Thanh Trì AI Writer Card (Voice Input + Model & Thinking Depth — No Tone/CTA options)
            item(key = "ai_writer_card") {
                LiquidGlassCard(
                    cornerRadius = 26.dp,
                    accentColor = CyanBright,
                    elevated = true,
                    depthThickness = 4.dp,
                    contentPadding = PaddingValues(adaptive.cardPadding),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            LiquidGlassIconOrb(size = 38.dp, accentColor = CyanBright) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            AutoFitText(
                                text = "Thanh Trì AI tự viết bài Facebook",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                minFontSize = 12.sp
                            )
                        }

                        ThanhTriAiModelSelector(
                            selectedModel = selectedAiModel,
                            onSelectModel = onSelectAiModel,
                            selectedThinkingLevel = selectedThinkingLevel,
                            onSelectThinkingLevel = onSelectThinkingLevel,
                        )

                        OutlinedTextField(
                            value = composerState.topicPrompt,
                            onValueChange = onPromptChange,
                            label = { Text("Yêu cầu nội dung cho Thanh Trì AI") },
                            placeholder = {
                                Text("Nhập hoặc bấm micro để nói yêu cầu bài viết...")
                            },
                            trailingIcon = {
                                VoiceMicIconButton(
                                    promptHint = "Nói yêu cầu chủ đề bài viết Facebook...",
                                    onTextRecognized = { spoken ->
                                        voiceFeedback = null
                                        val next = if (composerState.topicPrompt.isBlank()) spoken
                                        else "${composerState.topicPrompt.trimEnd()} $spoken"
                                        onPromptChange(next)
                                    },
                                    onVoiceError = { voiceFeedback = it },
                                    modifier = Modifier.testTag("voice_input_prompt_button")
                                )
                            },
                            minLines = 2,
                            maxLines = 4,
                            shape = RoundedCornerShape(16.dp),
                            colors = liquidGlassTextFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_prompt_input")
                        )

                        if (!composerState.aiError.isNullOrBlank()) {
                            LiquidGlassBanner(isError = true) {
                                Text(
                                    text = composerState.aiError,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                )
                            }
                        }

                        LiquidGlassTonalButton(
                            onClick = {
                                val uri = attachedImageUri
                                if (uri == null) {
                                    onGenerateWithAi(null)
                                } else {
                                    scope.launch {
                                        isDecodingImage = true
                                        val bitmap = withContext(Dispatchers.IO) {
                                            decodeSampledBitmap(context, uri, maxDim = 1280)
                                        }
                                        isDecodingImage = false
                                        onGenerateWithAi(bitmap)
                                    }
                                }
                            },
                            enabled = !composerState.isGeneratingAi && !isDecodingImage,
                            tint = CyanBright,
                            height = 50.dp,
                            cornerRadius = 18.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("generate_ai_post_button")
                        ) {
                            if (composerState.isGeneratingAi || isDecodingImage) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                AutoFitText(
                                    text = if (isDecodingImage) "Đang xử lý ảnh đính kèm..."
                                    else "Thanh Trì AI (${selectedAiModel.displayName}) đang sáng tạo...",
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    minFontSize = 10.sp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                AutoFitText(
                                    text = if (attachedImageUri != null) "Thanh Trì AI đọc ảnh & tự viết bài"
                                    else "Thanh Trì AI tự viết bài ngay",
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

            // 2. Post Editor ("Nội dung bài đăng") + Audience Selector + Auto Story Share + Voice Input
            item(key = "post_editor_card") {
                LiquidGlassCard(
                    cornerRadius = 24.dp,
                    accentColor = VioletIridescent,
                    depthThickness = 3.5.dp,
                    contentPadding = PaddingValues(adaptive.cardPadding),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        AutoFitText(
                            text = "Nội dung bài đăng",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            minFontSize = 13.sp
                        )

                        OutlinedTextField(
                            value = composerState.title,
                            onValueChange = onTitleChange,
                            label = { Text("Tiêu đề quản lý (nội bộ)") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = liquidGlassTextFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("post_title_input")
                        )

                        OutlinedTextField(
                            value = composerState.content,
                            onValueChange = onContentChange,
                            label = { Text("Nội dung hiển thị trên Facebook") },
                            placeholder = { Text("Nhập hoặc bấm micro để đọc nội dung bài đăng...") },
                            trailingIcon = {
                                VoiceMicIconButton(
                                    promptHint = "Nói nội dung bài đăng Facebook...",
                                    onTextRecognized = { spoken ->
                                        voiceFeedback = null
                                        val next = if (composerState.content.isBlank()) spoken
                                        else "${composerState.content.trimEnd()} $spoken"
                                        onContentChange(next)
                                    },
                                    onVoiceError = { voiceFeedback = it },
                                    modifier = Modifier.testTag("voice_input_content_button")
                                )
                            },
                            minLines = 5,
                            maxLines = 12,
                            shape = RoundedCornerShape(16.dp),
                            colors = liquidGlassTextFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("post_content_input")
                        )

                        OutlinedTextField(
                            value = composerState.hashtags,
                            onValueChange = onHashtagsChange,
                            label = { Text("Hashtags") },
                            placeholder = { Text("#thuonghieu #khuyenmai #facebook") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = liquidGlassTextFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("post_hashtags_input")
                        )

                        // Audience Selector ("Đối tượng xem bài viết")
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            AutoFitText(
                                text = "Đối tượng xem bài viết",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                minFontSize = 10.5.sp
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                PostAudienceOption.entries.forEach { option ->
                                    val selected = composerState.selectedAudience == option
                                    val icon = when (option) {
                                        PostAudienceOption.PUBLIC -> Icons.Filled.Public
                                        PostAudienceOption.FRIENDS -> Icons.Filled.Group
                                        PostAudienceOption.FRIENDS_OF_FRIENDS -> Icons.Filled.Groups
                                        PostAudienceOption.ONLY_ME -> Icons.Filled.Lock
                                    }
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onAudienceChange(option) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = icon,
                                                contentDescription = null,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        },
                                        label = {
                                            AutoFitText(
                                                text = option.label,
                                                style = MaterialTheme.typography.labelMedium,
                                                maxLines = 1,
                                                minFontSize = 10.sp
                                            )
                                        },
                                        shape = RoundedCornerShape(13.dp),
                                        colors = liquidGlassFilterChipColors(),
                                        border = liquidGlassFilterChipBorder(selected),
                                        modifier = Modifier.testTag("audience_chip_${option.id}")
                                    )
                                }
                            }
                            Text(
                                text = composerState.selectedAudience.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        // Auto Share to Story Toggle ("Tự động chia sẻ lên Tin (Story) khi đăng bài")
                        LiquidGlassInsetWell(
                            cornerRadius = 16.dp,
                            accentColor = CyanBright,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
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
                                    Icon(
                                        imageVector = Icons.Filled.AutoStories,
                                        contentDescription = null,
                                        tint = CyanIce,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        AutoFitText(
                                            text = "Tự động chia sẻ lên Tin (Story)",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            minFontSize = 11.sp
                                        )
                                        Text(
                                            text = "Đồng thời phát hành lên Tin Fanpage & mở chia sẻ Tin khi đăng bài",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Switch(
                                    checked = composerState.autoShareToStory,
                                    onCheckedChange = onAutoShareToStoryChange,
                                    colors = liquidGlassSwitchColors(),
                                    modifier = Modifier.testTag("auto_share_story_switch")
                                )
                            }
                        }

                        // Photo Picker attachment
                        if (attachedImageUri != null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(186.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .border(
                                        width = 1.2.dp,
                                        brush = Brush.linearGradient(
                                            listOf(GlassSpecularWhite.copy(alpha = 0.65f), CyanBright)
                                        ),
                                        shape = RoundedCornerShape(18.dp)
                                    )
                            ) {
                                AsyncImage(
                                    model = attachedImageUri,
                                    contentDescription = "Ảnh đính kèm bài đăng",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(8.dp)
                                ) {
                                    LiquidGlassIconOrb(
                                        size = 38.dp,
                                        accentColor = Color.White,
                                        onClick = { attachedImageUri = null }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = "Gỡ ảnh đính kèm",
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }

                        LiquidGlassTonalButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            tint = VioletIridescent,
                            height = 48.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pick_post_photo_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AddPhotoAlternate,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            AutoFitText(
                                text = if (attachedImageUri != null) "Đổi ảnh đính kèm" else "Đính kèm ảnh (Photo Picker)",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                minFontSize = 10.5.sp
                            )
                        }
                    }
                }
            }

            // Publish Errors & Results
            if (!composerState.publishError.isNullOrBlank()) {
                item(key = "publish_error_banner") {
                    LiquidGlassBanner(isError = true) {
                        Text(
                            text = composerState.publishError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }

            composerState.lastBroadcastSummary?.let { summary ->
                item(key = "broadcast_summary_card") {
                    LiquidGlassCard(
                        cornerRadius = 22.dp,
                        accentColor = if (summary.failedCount == 0) EmeraldSuccess else CyanBright,
                        depthThickness = 3.dp,
                        contentPadding = PaddingValues(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            AutoFitText(
                                text = "Phát sóng (${summary.audienceLabel}): ${summary.successCount}/${summary.outcomes.size} kênh thành công",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (summary.failedCount == 0) Color(0xFFD1FAE5) else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                minFontSize = 11.5.sp
                            )
                            summary.outcomes.forEach { outcome ->
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (outcome.succeeded) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
                                            contentDescription = null,
                                            tint = if (outcome.succeeded) EmeraldSuccess else MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "${outcome.pageName}: ${outcome.message}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (summary.failedCount == 0) Color(0xFFA7F3D0) else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (outcome.storyNote.isNotBlank()) {
                                        Text(
                                            text = "   • Tin (Story): ${outcome.storyNote}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CyanIce
                                        )
                                    }
                                }
                            }

                            if (summary.autoShareToStoryRequested && fullCaption.isNotBlank()) {
                                LiquidGlassTonalButton(
                                    onClick = {
                                        personalShareFeedback = FacebookPersonalShareHelper.shareToFacebookStory(
                                            context = context,
                                            fullCaption = fullCaption,
                                            imageUri = attachedImageUri
                                        )
                                    },
                                    tint = CyanBright,
                                    height = 44.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("share_facebook_story_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AutoStories,
                                        contentDescription = null,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    AutoFitText(
                                        text = "Mở & Chia sẻ lên Tin (Story) Facebook",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        minFontSize = 10.sp
                                    )
                                }
                            }

                            if (summary.needsFacebookAppFallback && fullCaption.isNotBlank()) {
                                LiquidGlassTonalButton(
                                    onClick = {
                                        personalShareFeedback = FacebookPersonalShareHelper.shareToPersonalFacebook(
                                            context = context,
                                            fullCaption = fullCaption,
                                            imageUri = attachedImageUri
                                        )
                                    },
                                    tint = VioletIridescent,
                                    height = 44.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("fallback_share_personal_facebook_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Share,
                                        contentDescription = null,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    AutoFitText(
                                        text = "Mở app Facebook đăng lên Trang cá nhân ngay",
                                        style = MaterialTheme.typography.labelLarge,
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

            if (!personalShareFeedback.isNullOrBlank()) {
                item(key = "personal_share_feedback") {
                    LiquidGlassBanner(isError = false) {
                        Text(
                            text = personalShareFeedback.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFD1FAE5)
                        )
                    }
                }
            }

            // Primary Glossy 3D Broadcast CTA + Direct Personal Share
            item(key = "broadcast_cta") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LiquidGlassButton(
                        onClick = { onBroadcastOneTap(attachedImageUri) },
                        enabled = !composerState.isPublishing && composerState.content.isNotBlank() && totalSelectedCount > 0,
                        startColor = CyanBright,
                        endColor = CobaltPrimary,
                        height = 58.dp,
                        cornerRadius = 20.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("one_tap_broadcast_button")
                    ) {
                        if (composerState.isPublishing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = Color.White,
                                strokeWidth = 2.5.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            AutoFitText(
                                text = "Đang đăng đồng loạt $totalSelectedCount kênh...",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                minFontSize = 10.5.sp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Bolt,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            AutoFitText(
                                text = when {
                                    totalSelectedCount <= 0 -> "Chọn ít nhất 1 kênh để đăng bài"
                                    composerState.autoShareToStory -> "Đăng $totalSelectedCount kênh & Chia sẻ Tin (1 chạm)"
                                    else -> "Đăng ngay lên $totalSelectedCount kênh (1 chạm)"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                minFontSize = 10.5.sp
                            )
                        }
                    }

                    if (composerState.content.isNotBlank()) {
                        LiquidGlassTonalButton(
                            onClick = {
                                personalShareFeedback = FacebookPersonalShareHelper.shareToPersonalFacebook(
                                    context = context,
                                    fullCaption = fullCaption,
                                    imageUri = attachedImageUri
                                )
                            },
                            tint = VioletIridescent,
                            height = 48.dp,
                            cornerRadius = 18.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("share_personal_facebook_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Person,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            AutoFitText(
                                text = "Đăng nhanh lên Trang cá nhân qua app Facebook",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                minFontSize = 10.5.sp
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        } else {
            // ---- WEEKLY AUTO-SCHEDULER SECTION (Merged from Lịch tuần) ----
            item(key = "weekly_planner_card") {
                LiquidGlassCard(
                    cornerRadius = 26.dp,
                    accentColor = CobaltBright,
                    elevated = true,
                    depthThickness = 4.dp,
                    contentPadding = PaddingValues(adaptive.cardPadding),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            LiquidGlassIconOrb(size = 38.dp, accentColor = CobaltBright) {
                                Icon(
                                    imageVector = Icons.Filled.CalendarMonth,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            AutoFitText(
                                text = "Thanh Trì AI tự lên lịch 7 ngày",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                minFontSize = 12.sp
                            )
                        }

                        ThanhTriAiModelSelector(
                            selectedModel = selectedAiModel,
                            onSelectModel = onSelectAiModel,
                            selectedThinkingLevel = selectedThinkingLevel,
                            onSelectThinkingLevel = onSelectThinkingLevel,
                        )

                        OutlinedTextField(
                            value = weeklyState.campaignGoal,
                            onValueChange = onGoalChange,
                            label = { Text("Mục tiêu chiến dịch tuần này") },
                            placeholder = { Text("VD: Tăng đơn hàng cuối tuần và tăng bình luận tự nhiên") },
                            trailingIcon = {
                                VoiceMicIconButton(
                                    promptHint = "Nói mục tiêu chiến dịch tuần này...",
                                    onTextRecognized = { spoken ->
                                        voiceFeedback = null
                                        val next = if (weeklyState.campaignGoal.isBlank()) spoken
                                        else "${weeklyState.campaignGoal.trimEnd()} $spoken"
                                        onGoalChange(next)
                                    },
                                    onVoiceError = { voiceFeedback = it },
                                    modifier = Modifier.testTag("voice_input_weekly_goal_button")
                                )
                            },
                            minLines = 2,
                            maxLines = 3,
                            shape = RoundedCornerShape(16.dp),
                            colors = liquidGlassTextFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("weekly_goal_input")
                        )

                        OutlinedTextField(
                            value = weeklyState.brandNiche,
                            onValueChange = onNicheChange,
                            label = { Text("Ngành hàng / Sản phẩm trọng tâm") },
                            placeholder = { Text("VD: Thời trang công sở, F&B, Công nghệ, Spa...") },
                            trailingIcon = {
                                VoiceMicIconButton(
                                    promptHint = "Nói ngành hàng hoặc sản phẩm...",
                                    onTextRecognized = { spoken ->
                                        voiceFeedback = null
                                        val next = if (weeklyState.brandNiche.isBlank()) spoken
                                        else "${weeklyState.brandNiche.trimEnd()} $spoken"
                                        onNicheChange(next)
                                    },
                                    onVoiceError = { voiceFeedback = it },
                                    modifier = Modifier.testTag("voice_input_weekly_niche_button")
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = liquidGlassTextFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("weekly_niche_input")
                        )

                        LiquidGlassInsetWell(
                            cornerRadius = 18.dp,
                            accentColor = CyanBright,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AutoFitText(
                                        text = "Tần suất bài đăng trong tuần",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        minFontSize = 10.5.sp
                                    )
                                    Text(
                                        text = "${weeklyState.postsPerWeek} bài / tuần",
                                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                                        color = CyanBright,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Slider(
                                    value = weeklyState.postsPerWeek.toFloat(),
                                    onValueChange = { onPostsCountChange(it.roundToInt()) },
                                    valueRange = 3f..7f,
                                    steps = 3,
                                    colors = SliderDefaults.colors(
                                        thumbColor = Color.White,
                                        activeTrackColor = CyanBright,
                                        inactiveTrackColor = Color(0x44FFFFFF)
                                    ),
                                    modifier = Modifier.testTag("weekly_count_slider")
                                )
                            }
                        }

                        if (!weeklyState.error.isNullOrBlank()) {
                            LiquidGlassBanner(isError = true) {
                                Text(
                                    text = weeklyState.error,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                )
                            }
                        }

                        if (!weeklyState.statusMessage.isNullOrBlank()) {
                            LiquidGlassBanner(isError = false) {
                                Text(
                                    text = weeklyState.statusMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFD1FAE5),
                                )
                            }
                        }

                        LiquidGlassButton(
                            onClick = onGenerateWeeklyPlan,
                            enabled = !weeklyState.isGenerating,
                            startColor = CyanBright,
                            endColor = CobaltPrimary,
                            height = 54.dp,
                            cornerRadius = 18.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("generate_weekly_schedule_button")
                        ) {
                            if (weeklyState.isGenerating) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                AutoFitText(
                                    text = "Thanh Trì AI (${selectedAiModel.displayName}) đang lập lịch ${weeklyState.postsPerWeek} bài...",
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    minFontSize = 10.sp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.CalendarMonth,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                AutoFitText(
                                    text = "Tự động viết & lên lịch cả tuần",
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

            item(key = "weekly_queue_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AutoFitText(
                        text = "Lịch đăng & Nhật ký phát sóng",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        minFontSize = 13.5.sp,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    StatusPill(
                        text = "${scheduledPosts.size} bài",
                        containerColor = CyanBright.copy(alpha = 0.24f),
                        contentColor = Color(0xFFE0F7FF)
                    )
                }
            }

            when (postsState) {
                is DataUiState.Loading -> {
                    item(key = "weekly_loading") {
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
                    item(key = "weekly_error") {
                        LiquidGlassBanner(isError = true) {
                            Text(
                                text = postsState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                    }
                }

                is DataUiState.Success -> {
                    if (scheduledPosts.isEmpty()) {
                        item(key = "weekly_empty") {
                            LiquidGlassCard(
                                cornerRadius = 24.dp,
                                accentColor = CyanBright,
                                depthThickness = 3.5.dp,
                                contentPadding = PaddingValues(22.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    LiquidGlassIconOrb(size = 56.dp, accentColor = CyanBright) {
                                        Icon(
                                            imageVector = Icons.Filled.Schedule,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                    AutoFitText(
                                        text = "Chưa có bài đăng nào trong lịch tuần",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        minFontSize = 12.sp
                                    )
                                    Text(
                                        text = "Nhập hoặc nói mục tiêu ở trên để Thanh Trì AI tự động sáng tạo và xếp lịch cho 7 ngày tới.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        items(scheduledPosts, key = { it.id }, contentType = { "scheduled_post" }) { post ->
                            WorkflowScheduledPostCard(
                                post = post,
                                isBusy = weeklyState.busyPostId == post.id,
                                onScheduleOnFacebook = { onSyncPostToFacebook(post, false) },
                                onPublishNow = { onSyncPostToFacebook(post, true) },
                                onDelete = { onDeletePost(post.id) }
                            )
                        }
                    }
                }
            }

            item(key = "weekly_bottom_spacer") { Spacer(modifier = Modifier.height(14.dp)) }
        }
    }
}

@Composable
private fun WorkflowScheduledPostCard(
    post: PostRecord,
    isBusy: Boolean,
    onScheduleOnFacebook: () -> Unit,
    onPublishNow: () -> Unit,
    onDelete: () -> Unit,
) {
    val (statusLabel, badgeBg, badgeFg) = when (post.postStatus) {
        PostStatus.PUBLISHED -> Triple("Đã đăng", EmeraldContainerDark.copy(alpha = 0.85f), EmeraldSuccess)
        PostStatus.SCHEDULED -> Triple(
            "Đã lên lịch",
            CobaltPrimary.copy(alpha = 0.35f),
            Color(0xFFE0F2FE)
        )
        PostStatus.PARTIAL -> Triple(
            "Đăng một phần",
            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f),
            MaterialTheme.colorScheme.onTertiaryContainer
        )
        PostStatus.FAILED -> Triple(
            "Lỗi đăng bài",
            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f),
            MaterialTheme.colorScheme.onErrorContainer
        )
        PostStatus.DRAFT -> Triple(
            "Bản nháp",
            Color(0x55FFFFFF),
            Color.White
        )
    }

    LiquidGlassCard(
        cornerRadius = 22.dp,
        accentColor = if (post.postStatus == PostStatus.PUBLISHED) EmeraldSuccess else CyanBright,
        depthThickness = 3.5.dp,
        contentPadding = PaddingValues(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                    StatusPill(
                        text = post.dayLabel.ifBlank { "Lịch đăng" },
                        containerColor = CyanBright.copy(alpha = 0.26f),
                        contentColor = Color(0xFFE0F7FF)
                    )
                    StatusPill(
                        text = statusLabel,
                        containerColor = badgeBg,
                        contentColor = badgeFg
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Xóa bài đăng",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Text(
                text = post.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = formatDateTime(post.scheduledTimeMillis),
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                color = CyanBright
            )

            LiquidGlassInsetWell(
                cornerRadius = 16.dp,
                accentColor = CobaltBright,
                contentPadding = PaddingValues(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = post.content,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 5,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (post.hashtags.isNotBlank()) {
                        Text(
                            text = post.hashtags,
                            style = MaterialTheme.typography.labelMedium,
                            color = CyanBright,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (post.publishNote.isNotBlank()) {
                Text(
                    text = post.publishNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (post.postStatus != PostStatus.PUBLISHED) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LiquidGlassTonalButton(
                        onClick = onScheduleOnFacebook,
                        enabled = !isBusy,
                        tint = CyanBright,
                        height = 46.dp,
                        modifier = Modifier.weight(1f)
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.CloudUpload,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            AutoFitText(
                                text = "Đẩy lịch FB",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                minFontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    LiquidGlassTonalButton(
                        onClick = onPublishNow,
                        enabled = !isBusy,
                        tint = VioletIridescent,
                        height = 46.dp,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Bolt,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        AutoFitText(
                            text = "Đăng ngay",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            minFontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

private fun decodeSampledBitmap(context: android.content.Context, uri: Uri, maxDim: Int): Bitmap? {
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        var sample = 1
        val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
        while (maxSide / (sample * 2) >= maxDim) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, opts)
        }
    } catch (_: Exception) {
        null
    }
}
