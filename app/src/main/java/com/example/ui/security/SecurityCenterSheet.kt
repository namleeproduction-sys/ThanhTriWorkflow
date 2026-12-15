package com.example.ui.security

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.EnhancedEncryption
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PhonelinkLock
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.security.BiometricAuthHelper
import com.example.core.security.BiometricAvailability
import com.example.core.security.HardwareSecurityLevel
import com.example.core.security.QrCodeGenerator
import com.example.core.security.TotpAuthenticator
import com.example.ui.components.LiquidGlassBanner
import com.example.ui.components.LiquidGlassButton
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidGlassIconOrb
import com.example.ui.components.LiquidGlassInsetWell
import com.example.ui.components.LiquidGlassTonalButton
import com.example.ui.components.StatusPill
import com.example.ui.components.liquidGlassSwitchColors
import com.example.ui.components.liquidGlassTextFieldColors
import com.example.ui.theme.CobaltBright
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.CyanBright
import com.example.ui.theme.EmeraldContainerDark
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.GlassSpecularWhite
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.RoseError
import com.example.ui.theme.VioletIridescent

data class SecurityCenterState(
    val hardwareLevel: HardwareSecurityLevel = HardwareSecurityLevel.KEYSTORE_STANDARD,
    val twoFactorEnabled: Boolean = false,
    val biometricEnabled: Boolean = true,
    val autoLockEnabled: Boolean = true,
    val remainingRecoveryCodes: Int = 0,
    val pendingSecret: String? = null,
    val pendingOtpUri: String? = null,
    val generatedRecoveryCodes: List<String> = emptyList(),
    val statusMessage: String? = null,
    val errorMessage: String? = null,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SecurityCenterSheet(
    state: SecurityCenterState,
    onDismiss: () -> Unit,
    onStartEnrollment: () -> Unit,
    onConfirmEnrollment: (sixDigitCode: String) -> Unit,
    onCancelEnrollment: () -> Unit,
    onAcknowledgeRecoveryCodes: () -> Unit,
    onDisableTwoFactor: (sixDigitCode: String) -> Unit,
    onToggleBiometricLock: (Boolean) -> Unit,
    onToggleAutoLock: (Boolean) -> Unit,
    onLockAppNow: () -> Unit,
) {
    val context = LocalContext.current
    val biometricInspection = remember(context) { BiometricAuthHelper.inspectAvailability(context) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var enrollmentCode by remember { mutableStateOf("") }
    var disableCode by remember { mutableStateOf("") }
    var showDisableForm by remember { mutableStateOf(false) }
    var copiedNotice by remember { mutableStateOf<String?>(null) }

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
                .padding(bottom = 28.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header with Glowing 3D Shield Orb
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                LiquidGlassIconOrb(size = 48.dp, accentColor = EmeraldSuccess) {
                    Icon(
                        imageVector = Icons.Filled.Shield,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Column {
                    Text(
                        text = "Trung tâm Mã hóa & Xác thực 2 lớp",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Bảo mật cấp phần cứng + Google Authenticator (TOTP)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Hardware Encryption Telemetry 3D Liquid Glass Card
            LiquidGlassCard(
                cornerRadius = 22.dp,
                accentColor = EmeraldSuccess,
                elevated = true,
                depthThickness = 3.5.dp,
                contentPadding = PaddingValues(14.dp),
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
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.EnhancedEncryption,
                                contentDescription = null,
                                tint = EmeraldSuccess,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Mã hóa cấp cao nhất đang bật",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        StatusPill(
                            text = "AES-256-GCM",
                            containerColor = EmeraldContainerDark.copy(alpha = 0.85f),
                            contentColor = EmeraldSuccess
                        )
                    }
                    Text(
                        text = state.hardwareLevel.labelVi,
                        style = MaterialTheme.typography.labelLarge,
                        color = CyanBright
                    )
                    Text(
                        text = "• ${state.hardwareLevel.detailVi}\n" +
                            "• Toàn bộ Token Fanpage & khóa 2FA được ràng buộc AAD theo từng UID, không lưu thô lên đám mây.\n" +
                            "• Bắt buộc kết nối HTTPS/TLS 100%, tắt sao lưu đám mây (allowBackup=false) cho kho khóa.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Feedback notices
            val notice = copiedNotice ?: state.statusMessage
            if (!notice.isNullOrBlank()) {
                LiquidGlassBanner(isError = false) {
                    Text(
                        text = notice,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFD1FAE5),
                    )
                }
            }

            if (!state.errorMessage.isNullOrBlank()) {
                LiquidGlassBanner(isError = true) {
                    Text(
                        text = state.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }

            // STEP 3: Newly generated backup recovery codes display
            if (state.generatedRecoveryCodes.isNotEmpty()) {
                LiquidGlassCard(
                    cornerRadius = 22.dp,
                    accentColor = VioletIridescent,
                    elevated = true,
                    depthThickness = 3.5.dp,
                    contentPadding = PaddingValues(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Key,
                                contentDescription = null,
                                tint = VioletIridescent
                            )
                            Text(
                                text = "Lưu lại 8 mã khôi phục dự phòng",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = "Mỗi mã chỉ dùng được 1 lần nếu bạn mất quyền truy cập Google Authenticator. Mã chỉ hiển thị duy nhất lần này và được băm SHA-256.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            state.generatedRecoveryCodes.chunked(2).forEach { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    pair.forEach { code ->
                                        LiquidGlassInsetWell(
                                            cornerRadius = 12.dp,
                                            accentColor = VioletIridescent,
                                            contentPadding = PaddingValues(vertical = 8.dp, horizontal = 6.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(
                                                text = code,
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    fontFamily = MonoFontFamily,
                                                    textAlign = TextAlign.Center
                                                ),
                                                color = Color.White,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LiquidGlassTonalButton(
                                onClick = {
                                    copyToClipboard(
                                        context,
                                        "Mã khôi phục Thanh Tri Workflow",
                                        state.generatedRecoveryCodes.joinToString("\n")
                                    )
                                    copiedNotice = "Đã sao chép toàn bộ 8 mã khôi phục!"
                                },
                                tint = VioletIridescent,
                                height = 46.dp,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Sao chép")
                            }
                            LiquidGlassButton(
                                onClick = onAcknowledgeRecoveryCodes,
                                startColor = EmeraldSuccess,
                                endColor = Color(0xFF047857),
                                height = 46.dp,
                                cornerRadius = 14.dp,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Tôi đã lưu an toàn", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Google Authenticator 2FA Section
            LiquidGlassCard(
                cornerRadius = 22.dp,
                accentColor = CobaltBright,
                depthThickness = 3.5.dp,
                contentPadding = PaddingValues(14.dp),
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
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.QrCode2,
                                contentDescription = null,
                                tint = CyanBright
                            )
                            Text(
                                text = "Google Authenticator (2FA)",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        StatusPill(
                            text = if (state.twoFactorEnabled) "Đang bật" else "Chưa bật",
                            containerColor = if (state.twoFactorEnabled) EmeraldContainerDark.copy(alpha = 0.85f)
                            else Color(0x44FFFFFF),
                            contentColor = if (state.twoFactorEnabled) EmeraldSuccess else Color.White
                        )
                    }

                    if (!state.twoFactorEnabled && state.pendingSecret == null) {
                        Text(
                            text = "Bảo vệ toàn bộ Fanpage và quyền đăng bài bằng mã OTP 6 số thay đổi mỗi 30 giây từ ứng dụng Google Authenticator.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LiquidGlassButton(
                            onClick = {
                                copiedNotice = null
                                enrollmentCode = ""
                                onStartEnrollment()
                            },
                            startColor = CyanBright,
                            endColor = CobaltPrimary,
                            height = 52.dp,
                            cornerRadius = 18.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("start_2fa_enrollment_button")
                        ) {
                            Icon(Icons.Filled.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Thiết lập Google Authenticator ngay", fontWeight = FontWeight.Bold)
                        }
                    } else if (!state.twoFactorEnabled && state.pendingSecret != null && state.pendingOtpUri != null) {
                        // Enrollment Wizard: QR Code + Secret Key + Deep Link + 6-digit verification
                        val qrBitmap = remember(state.pendingOtpUri) {
                            QrCodeGenerator.generateQrBitmap(state.pendingOtpUri, 512)
                        }
                        Text(
                            text = "Bước 1: Quét mã QR bằng ứng dụng Google Authenticator (hoặc nhấn Mở nhanh bên dưới):",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (qrBitmap != null) {
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = Color.White,
                                    modifier = Modifier
                                        .shadow(16.dp, RoundedCornerShape(20.dp), ambientColor = CyanBright)
                                        .border(
                                            width = 2.dp,
                                            brush = Brush.linearGradient(
                                                listOf(GlassSpecularWhite, CyanBright, VioletIridescent)
                                            ),
                                            shape = RoundedCornerShape(20.dp)
                                        )
                                ) {
                                    Image(
                                        bitmap = qrBitmap,
                                        contentDescription = "Mã QR cài đặt Google Authenticator",
                                        modifier = Modifier
                                            .size(210.dp)
                                            .padding(12.dp)
                                    )
                                }
                            }
                        }

                        // Formatted manual key with copy button inside recessed glass well
                        val formattedKey = remember(state.pendingSecret) {
                            TotpAuthenticator.formatSecretForDisplay(state.pendingSecret)
                        }
                        LiquidGlassInsetWell(
                            cornerRadius = 16.dp,
                            accentColor = CyanBright,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Khóa thiết lập thủ công (Base32)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = formattedKey,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                        color = CyanBright
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        copyToClipboard(context, "Khóa Google Authenticator", state.pendingSecret)
                                        copiedNotice = "Đã sao chép khóa bí mật Google Authenticator!"
                                    },
                                    modifier = Modifier.testTag("copy_totp_secret_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ContentCopy,
                                        contentDescription = "Sao chép khóa bí mật",
                                        tint = Color.White
                                    )
                                }
                            }
                        }

                        LiquidGlassTonalButton(
                            onClick = {
                                try {
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(state.pendingOtpUri))
                                    context.startActivity(intent)
                                } catch (_: Exception) {
                                    copyToClipboard(context, "Khóa Google Authenticator", state.pendingSecret)
                                    copiedNotice = "Không tìm thấy ứng dụng Authenticator. Đã sao chép khóa để bạn dán thủ công!"
                                }
                            },
                            tint = CyanBright,
                            height = 46.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("open_google_authenticator_button")
                        ) {
                            Icon(Icons.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Mở trực tiếp Google Authenticator")
                        }

                        Text(
                            text = "Bước 2: Nhập mã 6 số hiển thị trong Google Authenticator để kích hoạt:",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        OutlinedTextField(
                            value = enrollmentCode,
                            onValueChange = { enrollmentCode = it.filter { ch -> ch.isDigit() }.take(6) },
                            label = { Text("Mã xác nhận 6 số") },
                            placeholder = { Text("123456") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = liquidGlassTextFieldColors(),
                            textStyle = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = MonoFontFamily,
                                textAlign = TextAlign.Center
                            ),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("enroll_totp_code_input")
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LiquidGlassTonalButton(
                                onClick = {
                                    enrollmentCode = ""
                                    onCancelEnrollment()
                                },
                                tint = VioletIridescent,
                                height = 48.dp,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Hủy")
                            }
                            LiquidGlassButton(
                                onClick = { onConfirmEnrollment(enrollmentCode) },
                                enabled = enrollmentCode.length == 6,
                                startColor = EmeraldSuccess,
                                endColor = Color(0xFF047857),
                                height = 48.dp,
                                cornerRadius = 16.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("confirm_2fa_enrollment_button")
                            ) {
                                Text("Kích hoạt 2FA", fontWeight = FontWeight.Bold)
                            }
                        }
                    } else {
                        // Already enabled
                        Text(
                            text = "Tài khoản đang được bảo vệ bởi Google Authenticator (còn ${state.remainingRecoveryCodes}/8 mã khôi phục dự phòng).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LiquidGlassTonalButton(
                                onClick = onLockAppNow,
                                tint = CyanBright,
                                height = 46.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("lock_app_now_button")
                            ) {
                                Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Khóa ngay", fontWeight = FontWeight.SemiBold)
                            }
                            LiquidGlassTonalButton(
                                onClick = { showDisableForm = !showDisableForm },
                                tint = RoseError,
                                height = 46.dp,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Tắt 2FA")
                            }
                        }

                        if (showDisableForm) {
                            OutlinedTextField(
                                value = disableCode,
                                onValueChange = { disableCode = it.filter { ch -> ch.isDigit() }.take(6) },
                                label = { Text("Nhập mã 6 số Google Authenticator để tắt 2FA") },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                colors = liquidGlassTextFieldColors(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("disable_2fa_code_input")
                            )
                            LiquidGlassButton(
                                onClick = {
                                    onDisableTwoFactor(disableCode)
                                    disableCode = ""
                                    showDisableForm = false
                                },
                                enabled = disableCode.length == 6,
                                startColor = RoseError,
                                endColor = Color(0xFF9F1239),
                                height = 48.dp,
                                cornerRadius = 16.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Xác nhận tắt xác thực 2 lớp", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Fingerprint Login & Auto-Lock Toggles
            LiquidGlassCard(
                cornerRadius = 22.dp,
                accentColor = VioletIridescent,
                depthThickness = 3.dp,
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
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Fingerprint,
                                contentDescription = null,
                                tint = CyanBright
                            )
                            Column {
                                Text(
                                    text = "Xác thực vân tay khi đăng nhập",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = biometricInspection.statusLabel,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = state.biometricEnabled,
                            onCheckedChange = onToggleBiometricLock,
                            enabled = biometricInspection.availability == BiometricAvailability.AVAILABLE || state.biometricEnabled,
                            colors = liquidGlassSwitchColors(),
                            modifier = Modifier.testTag("biometric_lock_switch")
                        )
                    }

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
                                imageVector = Icons.Filled.PhonelinkLock,
                                contentDescription = null,
                                tint = CobaltBright
                            )
                            Column {
                                Text(
                                    text = "Tự động khóa khi ẩn ứng dụng",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Yêu cầu xác thực lại bằng vân tay hoặc 2FA khi quay về ứng dụng",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = state.autoLockEnabled,
                            onCheckedChange = onToggleAutoLock,
                            enabled = state.twoFactorEnabled || state.biometricEnabled,
                            colors = liquidGlassSwitchColors(),
                            modifier = Modifier.testTag("auto_lock_switch")
                        )
                    }
                }
            }
        }
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
}
