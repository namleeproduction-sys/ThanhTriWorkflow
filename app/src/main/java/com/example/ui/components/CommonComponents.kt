package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ai.ThanhTriAiModel
import com.example.model.FacebookPage
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.CyanBright
import com.example.ui.theme.CyanIce
import com.example.ui.theme.GlassSpecularWhite
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.VioletIridescent
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun formatCompactNumber(value: Long): String {
    return when {
        value >= 1_000_000L -> String.format(Locale.US, "%.1fM", value / 1_000_000.0)
        value >= 10_000L -> String.format(Locale.US, "%.1fK", value / 1_000.0)
        value >= 1_000L -> String.format(Locale.US, "%.1fK", value / 1_000.0)
        else -> value.toString()
    }
}

fun formatDateTime(millis: Long): String {
    if (millis <= 0L) return "Chưa đặt lịch"
    val fmt = SimpleDateFormat("HH:mm • dd/MM/yyyy", Locale("vi", "VN"))
    return fmt.format(Date(millis))
}

fun formatTimeOnly(millis: Long): String {
    if (millis <= 0L) return "--:--"
    val fmt = SimpleDateFormat("HH:mm", Locale.US)
    return fmt.format(Date(millis))
}

/**
 * 3D Liquid Glass translucent badge pill with specular hairline rim.
 */
@Composable
fun StatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    val shape = remember { RoundedCornerShape(999.dp) }
    val sheenBrush = remember {
        Brush.verticalGradient(
            colors = listOf(
                GlassSpecularWhite.copy(alpha = 0.22f),
                Color.Transparent
            )
        )
    }
    val rimBrush = remember(contentColor) {
        Brush.linearGradient(
            colors = listOf(
                GlassSpecularWhite.copy(alpha = 0.55f),
                contentColor.copy(alpha = 0.45f),
                GlassSpecularWhite.copy(alpha = 0.12f)
            )
        )
    }
    Box(
        modifier = modifier
            .clip(shape)
            .background(containerColor)
            .background(sheenBrush)
            .border(width = 0.9.dp, brush = rimBrush, shape = shape)
            .padding(horizontal = 9.dp, vertical = 4.dp)
    ) {
        AutoFitText(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = contentColor,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            minFontSize = 9.sp,
        )
    }
}

/**
 * 3D Liquid Glass AI Model & Thinking Depth Selector for Thanh Trì AI.
 * Displays ThanhTri Intelligent, ThanhTri AI Pro, and ThanhTri AI Master
 * along with Low / Medium / High thinking level controls.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThanhTriAiModelSelector(
    selectedModel: ThanhTriAiModel,
    onSelectModel: (ThanhTriAiModel) -> Unit,
    selectedThinkingLevel: com.example.data.ai.AiThinkingLevel = com.example.data.ai.AiThinkingLevel.LOW,
    onSelectThinkingLevel: ((com.example.data.ai.AiThinkingLevel) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            AutoFitText(
                text = "Mô hình Thanh Trì AI",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                minFontSize = 10.5.sp,
                modifier = Modifier.weight(1f, fill = false)
            )
            Spacer(modifier = Modifier.width(8.dp))
            StatusPill(
                text = "${selectedModel.badge} • Tư duy ${selectedThinkingLevel.label}",
                containerColor = CyanBright.copy(alpha = 0.24f),
                contentColor = CyanIce
            )
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            ThanhTriAiModel.entries.forEach { model ->
                val isSelected = model == selectedModel
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelectModel(model) },
                    leadingIcon = if (isSelected) {
                        {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    } else null,
                    label = {
                        AutoFitText(
                            text = model.displayName,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            minFontSize = 10.sp
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = liquidGlassFilterChipColors(),
                    border = liquidGlassFilterChipBorder(isSelected),
                    modifier = Modifier.testTag("ai_model_chip_${model.id}")
                )
            }
        }

        if (onSelectThinkingLevel != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AutoFitText(
                    text = "Cấp độ tư duy",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    minFontSize = 10.sp
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    com.example.data.ai.AiThinkingLevel.entries.forEach { level ->
                        val active = level == selectedThinkingLevel
                        FilterChip(
                            selected = active,
                            onClick = { onSelectThinkingLevel(level) },
                            label = {
                                AutoFitText(
                                    text = level.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    minFontSize = 10.sp
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = liquidGlassFilterChipColors(),
                            border = liquidGlassFilterChipBorder(active),
                            modifier = Modifier.testTag("ai_thinking_chip_${level.id}")
                        )
                    }
                }
            }
        }

        LiquidGlassInsetWell(
            cornerRadius = 14.dp,
            accentColor = CyanBright,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "${selectedModel.displayName}: ${selectedModel.description}" +
                    if (onSelectThinkingLevel != null) {
                        "\n• Mức tư duy ${selectedThinkingLevel.label}: ${selectedThinkingLevel.description}."
                    } else "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * 3D Sculpted Liquid Crystal Bar Chart with recessed glass tracks, refractive vertical
 * gradients, specular glass shine stripes, and luminous top meniscus caps.
 */
@Composable
fun EngagementComparisonChart(
    pages: List<FacebookPage>,
    modifier: Modifier = Modifier,
) {
    val topPages = remember(pages) { pages.take(6) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        val maxVal = topPages.maxOfOrNull { maxOf(it.totalInteractions, it.dailyReach / 10L) }?.coerceAtLeast(1L) ?: 1L
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(144.dp)
        ) {
            val count = topPages.size
            if (count == 0) return@Canvas
            val spacing = 14.dp.toPx()
            val totalSpacing = spacing * (count - 1).coerceAtLeast(0)
            val barWidth = ((size.width - totalSpacing) / count).coerceIn(20.dp.toPx(), 54.dp.toPx())
            val startX = (size.width - (barWidth * count + totalSpacing)) / 2f
            val corner = CornerRadius(12.dp.toPx(), 12.dp.toPx())

            topPages.forEachIndexed { idx, page ->
                val x = startX + idx * (barWidth + spacing)
                val metric = maxOf(page.totalInteractions, page.dailyReach / 10L)
                val ratio = (metric.toFloat() / maxVal.toFloat()).coerceIn(0.10f, 1f)
                val barHeight = size.height * ratio
                val barTop = size.height - barHeight

                // Recessed frosted glass column track
                drawRoundRect(
                    color = Color(0x66060E21),
                    topLeft = Offset(x, 0f),
                    size = Size(barWidth, size.height),
                    cornerRadius = corner
                )
                drawRoundRect(
                    color = Color(0x28FFFFFF),
                    topLeft = Offset(x, 0f),
                    size = Size(barWidth, size.height),
                    cornerRadius = corner,
                    style = Stroke(width = 1.dp.toPx())
                )

                // 3D Liquid Crystal refractive column body
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(CyanIce, CyanBright, CobaltPrimary, VioletIridescent.copy(alpha = 0.85f)),
                        startY = barTop,
                        endY = size.height
                    ),
                    topLeft = Offset(x, barTop),
                    size = Size(barWidth, barHeight),
                    cornerRadius = corner
                )

                // Left vertical specular glass reflection stripe
                val glossWidth = (barWidth * 0.26f).coerceAtLeast(4.dp.toPx())
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            GlassSpecularWhite.copy(alpha = 0.52f),
                            GlassSpecularWhite.copy(alpha = 0.14f),
                            Color.Transparent
                        ),
                        startY = barTop + 3.dp.toPx(),
                        endY = size.height - 4.dp.toPx()
                    ),
                    topLeft = Offset(x + 3.dp.toPx(), barTop + 3.dp.toPx()),
                    size = Size(glossWidth, (barHeight - 7.dp.toPx()).coerceAtLeast(4.dp.toPx())),
                    cornerRadius = CornerRadius(glossWidth / 2f, glossWidth / 2f)
                )

                // Crisp iridescent rim border around the 3D glass bar
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            GlassSpecularWhite.copy(alpha = 0.78f),
                            CyanBright.copy(alpha = 0.45f),
                            VioletIridescent.copy(alpha = 0.35f)
                        ),
                        startY = barTop,
                        endY = size.height
                    ),
                    topLeft = Offset(x, barTop),
                    size = Size(barWidth, barHeight),
                    cornerRadius = corner,
                    style = Stroke(width = 1.1.dp.toPx())
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            topPages.forEach { page ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f)
                ) {
                    AutoFitText(
                        text = formatCompactNumber(page.totalInteractions),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        color = CyanIce,
                        maxLines = 1,
                        minFontSize = 9.sp
                    )
                    AutoFitText(
                        text = page.name,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        minFontSize = 9.5.sp,
                        modifier = Modifier.padding(horizontal = 2.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ConnectPageBottomSheet(
    isLoading: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onImportAllWithUserToken: (String) -> Unit,
    onConnectPersonalProfile: (String) -> Unit,
    onConnectSinglePage: (pageId: String, pageToken: String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    // 0 = Bulk User Token (Pages + Personal Profile), 1 = Single Page, 2 = Personal Profile only
    var selectedMode by remember { mutableIntStateOf(0) }
    var userToken by remember { mutableStateOf("") }
    var singlePageId by remember { mutableStateOf("") }
    var singlePageToken by remember { mutableStateOf("") }
    var maskToken by remember { mutableStateOf(true) }
    var showGuide by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xF00A142B),
        scrimColor = Color(0xB302050E),
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                LiquidGlassIconOrb(size = 44.dp, accentColor = CyanBright) {
                    Icon(
                        imageVector = if (selectedMode == 2) Icons.Filled.Person else Icons.Filled.Link,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column {
                    Text(
                        text = "Kết nối Facebook (Fanpage & Cá nhân)",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Kết nối trực tiếp Meta Graph API v21.0",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = selectedMode == 0,
                    onClick = { selectedMode = 0 },
                    label = { Text("Tất cả Trang + Cá nhân") },
                    shape = RoundedCornerShape(14.dp),
                    colors = liquidGlassFilterChipColors(),
                    border = liquidGlassFilterChipBorder(selectedMode == 0),
                    modifier = Modifier.testTag("connect_mode_bulk")
                )
                FilterChip(
                    selected = selectedMode == 2,
                    onClick = { selectedMode = 2 },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Person,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text("Trang cá nhân quản trị") },
                    shape = RoundedCornerShape(14.dp),
                    colors = liquidGlassFilterChipColors(),
                    border = liquidGlassFilterChipBorder(selectedMode == 2),
                    modifier = Modifier.testTag("connect_mode_personal")
                )
                FilterChip(
                    selected = selectedMode == 1,
                    onClick = { selectedMode = 1 },
                    label = { Text("1 Fanpage (Page Token)") },
                    shape = RoundedCornerShape(14.dp),
                    colors = liquidGlassFilterChipColors(),
                    border = liquidGlassFilterChipBorder(selectedMode == 1),
                    modifier = Modifier.testTag("connect_mode_single")
                )
            }

            if (selectedMode == 0 || selectedMode == 2) {
                OutlinedTextField(
                    value = userToken,
                    onValueChange = { userToken = it },
                    label = { Text("Meta User Access Token") },
                    placeholder = { Text("EAAGm0PX4ZCps...") },
                    supportingText = {
                        Text(
                            if (selectedMode == 0) {
                                "Tự động kết nối Trang cá nhân quản trị và toàn bộ Fanpage bạn quản lý kèm Token riêng."
                            } else {
                                "Xác thực Trang cá nhân Facebook đang quản trị các Fanpage để đăng bài đồng loạt."
                            }
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = liquidGlassTextFieldColors(),
                    visualTransformation = if (maskToken) PasswordVisualTransformation() else VisualTransformation.None,
                    trailingIcon = {
                        TextButton(onClick = { maskToken = !maskToken }) {
                            Text(if (maskToken) "Hiện" else "Ẩn")
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("user_token_input")
                )
            } else {
                OutlinedTextField(
                    value = singlePageId,
                    onValueChange = { singlePageId = it },
                    label = { Text("Facebook Page ID") },
                    placeholder = { Text("Ví dụ: 102938475610293") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = liquidGlassTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("single_page_id_input")
                )
                OutlinedTextField(
                    value = singlePageToken,
                    onValueChange = { singlePageToken = it },
                    label = { Text("Page Access Token") },
                    placeholder = { Text("EAAGm0PX4ZCps...") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = liquidGlassTextFieldColors(),
                    visualTransformation = if (maskToken) PasswordVisualTransformation() else VisualTransformation.None,
                    trailingIcon = {
                        TextButton(onClick = { maskToken = !maskToken }) {
                            Text(if (maskToken) "Hiện" else "Ẩn")
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("single_page_token_input")
                )
            }

            LiquidGlassCard(
                cornerRadius = 18.dp,
                accentColor = CyanBright,
                depthThickness = 2.5.dp,
                contentPadding = PaddingValues(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Key,
                                contentDescription = null,
                                tint = CyanBright,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Hướng dẫn lấy Token trong 30 giây",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        TextButton(onClick = { showGuide = !showGuide }) {
                            Icon(
                                imageVector = if (showGuide) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                contentDescription = "Mở hướng dẫn"
                            )
                        }
                    }
                    if (showGuide) {
                        Text(
                            text = "1. Truy cập developers.facebook.com/tools/explorer\n" +
                                "2. Chọn ứng dụng Meta của bạn và nhấn Generate Access Token\n" +
                                "3. Cấp quyền: public_profile, pages_show_list, pages_read_engagement, pages_manage_posts\n" +
                                "4. Dán token vào ô trên — Thanh Tri Workflow tự nhận diện Trang cá nhân quản trị + Fanpage và mã hóa AES-256 phần cứng.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Security,
                    contentDescription = null,
                    tint = CyanBright,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Token được mã hóa phần cứng trên thiết bị, không lưu dạng thô lên đám mây.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (!errorMessage.isNullOrBlank()) {
                LiquidGlassBanner(isError = true) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }

            LiquidGlassButton(
                onClick = {
                    when (selectedMode) {
                        0 -> onImportAllWithUserToken(userToken)
                        2 -> onConnectPersonalProfile(userToken)
                        else -> onConnectSinglePage(singlePageId, singlePageToken)
                    }
                },
                enabled = !isLoading && (
                    ((selectedMode == 0 || selectedMode == 2) && userToken.isNotBlank()) ||
                        (selectedMode == 1 && singlePageId.isNotBlank() && singlePageToken.isNotBlank())
                    ),
                startColor = CyanBright,
                endColor = CobaltPrimary,
                height = 54.dp,
                cornerRadius = 18.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("confirm_connect_page_button")
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Đang kết nối Meta Graph API...")
                } else {
                    Text(
                        text = when (selectedMode) {
                            0 -> "Quét Trang cá nhân & tất cả Fanpage"
                            2 -> "Kết nối Trang cá nhân quản trị"
                            else -> "Xác thực & Kết nối Fanpage"
                        },
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
