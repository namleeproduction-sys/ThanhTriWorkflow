package com.example.ui.security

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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.example.core.security.BiometricAuthHelper
import com.example.core.security.BiometricAvailability
import com.example.core.security.HardwareSecurityLevel
import com.example.core.security.TotpAuthenticator
import com.example.ui.auth.findActivity
import com.example.ui.components.LiquidGlassBanner
import com.example.ui.components.LiquidGlassButton
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidGlassIconOrb
import com.example.ui.components.LiquidGlassTonalButton
import com.example.ui.components.StatusPill
import com.example.ui.components.liquidGlassTextFieldColors
import com.example.ui.theme.CobaltPrimary
import com.example.ui.theme.CyanBright
import com.example.ui.theme.EmeraldContainerDark
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.VioletIridescent
import kotlinx.coroutines.delay

@Composable
fun BiometricGateScreen(
    userEmail: String,
    hardwareLevel: HardwareSecurityLevel,
    onAuthenticated: () -> Unit,
    onSignOutClick: () -> Unit,
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() as? FragmentActivity }
    val inspection = remember(context) { BiometricAuthHelper.inspectAvailability(context) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun triggerFingerprintPrompt() {
        val host = activity
        if (host == null) {
            onAuthenticated()
            return
        }
        errorMessage = null
        BiometricAuthHelper.authenticateWithFingerprint(
            activity = host,
            title = "Xác thực vân tay đăng nhập",
            subtitle = "Quét vân tay để mở khóa Thanh Tri Workflow (${userEmail.ifBlank { "Tài khoản" }})",
            negativeButtonText = "Hủy",
            onSuccess = onAuthenticated,
            onError = { msg -> errorMessage = msg }
        )
    }

    // Auto-launch fingerprint prompt when available; pass gracefully if device has no enrolled biometrics
    LaunchedEffect(inspection.availability) {
        if (inspection.availability == BiometricAvailability.AVAILABLE && activity != null) {
            triggerFingerprintPrompt()
        } else {
            onAuthenticated()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Spacer(modifier = Modifier.height(24.dp))

            LiquidGlassIconOrb(
                size = 88.dp,
                accentColor = CyanBright
            ) {
                Icon(
                    imageVector = Icons.Filled.Fingerprint,
                    contentDescription = "Xác thực vân tay",
                    tint = Color.White,
                    modifier = Modifier.size(44.dp)
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Xác thực vân tay",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = userEmail.ifBlank { "Tài khoản Thanh Tri Workflow được bảo vệ" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            StatusPill(
                text = hardwareLevel.labelVi,
                containerColor = EmeraldContainerDark.copy(alpha = 0.85f),
                contentColor = EmeraldSuccess
            )

            LiquidGlassCard(
                cornerRadius = 26.dp,
                accentColor = CyanBright,
                elevated = true,
                depthThickness = 4.dp,
                contentPadding = PaddingValues(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text(
                        text = "Chạm cảm biến vân tay của thiết bị để hoàn tất đăng nhập an toàn vào không gian quản trị.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (!errorMessage.isNullOrBlank()) {
                        LiquidGlassBanner(isError = true) {
                            Text(
                                text = errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                        }
                    }

                    LiquidGlassButton(
                        onClick = { triggerFingerprintPrompt() },
                        startColor = CyanBright,
                        endColor = CobaltPrimary,
                        height = 54.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("fingerprint_unlock_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Fingerprint,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Quét vân tay để đăng nhập",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            LiquidGlassTonalButton(
                onClick = onSignOutClick,
                tint = VioletIridescent,
                height = 48.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("biometric_gate_sign_out_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Logout,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Đăng xuất tài khoản")
            }
        }
    }
}

@Composable
fun TwoFactorGateScreen(
    userEmail: String,
    hardwareLevel: HardwareSecurityLevel,
    errorMessage: String?,
    lockoutSeconds: Long,
    onVerifyCode: (code: String, isRecoveryMode: Boolean) -> Unit,
    onSignOutClick: () -> Unit,
) {
    var codeInput by remember { mutableStateOf("") }
    var useRecoveryMode by remember { mutableStateOf(false) }
    var remainingSeconds by remember { mutableIntStateOf(TotpAuthenticator.remainingSecondsInPeriod()) }

    LaunchedEffect(Unit) {
        while (true) {
            remainingSeconds = TotpAuthenticator.remainingSecondsInPeriod()
            delay(500L)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 520.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Spacer(modifier = Modifier.height(10.dp))

            LiquidGlassIconOrb(
                size = 82.dp,
                accentColor = EmeraldSuccess
            ) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = "Khóa bảo mật 2 lớp",
                    tint = Color.White,
                    modifier = Modifier.size(38.dp)
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Xác thực 2 lớp (Google Authenticator)",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = userEmail.ifBlank { "Tài khoản Thanh Tri Workflow được bảo vệ" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            StatusPill(
                text = hardwareLevel.labelVi,
                containerColor = EmeraldContainerDark.copy(alpha = 0.85f),
                contentColor = EmeraldSuccess
            )

            LiquidGlassCard(
                cornerRadius = 26.dp,
                accentColor = CyanBright,
                elevated = true,
                depthThickness = 4.dp,
                contentPadding = PaddingValues(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    if (!useRecoveryMode) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Nhập mã 6 số từ Google Authenticator",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${remainingSeconds}s",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = if (remainingSeconds <= 5) MaterialTheme.colorScheme.error else CyanBright,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        LinearProgressIndicator(
                            progress = { remainingSeconds / TotpAuthenticator.PERIOD_SECONDS.toFloat() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = if (remainingSeconds <= 5) MaterialTheme.colorScheme.error else CyanBright,
                            trackColor = Color(0x55FFFFFF),
                        )

                        OutlinedTextField(
                            value = codeInput,
                            onValueChange = { raw ->
                                val digits = raw.filter { it.isDigit() }.take(6)
                                codeInput = digits
                                if (digits.length == 6 && lockoutSeconds <= 0L) {
                                    onVerifyCode(digits, false)
                                }
                            },
                            label = { Text("Mã xác thực 6 chữ số") },
                            placeholder = { Text("000000") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = liquidGlassTextFieldColors(),
                            textStyle = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = MonoFontFamily,
                                textAlign = TextAlign.Center,
                                fontWeight = FontWeight.Bold
                            ),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("gate_totp_input")
                        )
                    } else {
                        Text(
                            text = "Nhập mã khôi phục dự phòng (dùng 1 lần)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        OutlinedTextField(
                            value = codeInput,
                            onValueChange = { codeInput = it.uppercase().take(12) },
                            label = { Text("Mã khôi phục (VD: ABCD-EFGH)") },
                            placeholder = { Text("XXXX-XXXX") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = liquidGlassTextFieldColors(),
                            textStyle = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = MonoFontFamily,
                                textAlign = TextAlign.Center
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("gate_recovery_input")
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
                        onClick = { onVerifyCode(codeInput, useRecoveryMode) },
                        enabled = lockoutSeconds <= 0L && (
                            (!useRecoveryMode && codeInput.length == 6) ||
                                (useRecoveryMode && codeInput.replace("-", "").length >= 8)
                            ),
                        startColor = CyanBright,
                        endColor = CobaltPrimary,
                        height = 54.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("verify_2fa_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VerifiedUser,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (lockoutSeconds > 0L) "Tạm khóa (${lockoutSeconds}s)" else "Xác thực & Mở khóa",
                            fontWeight = FontWeight.Bold
                        )
                    }

                    TextButton(
                        onClick = {
                            useRecoveryMode = !useRecoveryMode
                            codeInput = ""
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("toggle_recovery_mode_button")
                    ) {
                        Icon(
                            imageVector = if (useRecoveryMode) Icons.Filled.Shield else Icons.Filled.Key,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (useRecoveryMode) "Quay lại nhập mã Google Authenticator"
                            else "Mất điện thoại? Dùng mã khôi phục dự phòng"
                        )
                    }
                }
            }

            LiquidGlassTonalButton(
                onClick = onSignOutClick,
                tint = VioletIridescent,
                height = 48.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("gate_sign_out_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Logout,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Đăng xuất tài khoản")
            }
        }
    }
}
