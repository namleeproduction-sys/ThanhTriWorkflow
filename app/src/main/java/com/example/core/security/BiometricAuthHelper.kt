package com.example.core.security

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

enum class BiometricAvailability {
    AVAILABLE,
    NONE_ENROLLED,
    UNAVAILABLE
}

data class BiometricInspection(
    val availability: BiometricAvailability,
    val statusLabel: String
)

object BiometricAuthHelper {

    private const val ALLOWED_AUTHENTICATORS =
        BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.BIOMETRIC_WEAK

    fun inspectAvailability(context: Context): BiometricInspection {
        val manager = BiometricManager.from(context)
        return when (manager.canAuthenticate(ALLOWED_AUTHENTICATORS)) {
            BiometricManager.BIOMETRIC_SUCCESS -> BiometricInspection(
                availability = BiometricAvailability.AVAILABLE,
                statusLabel = "Cảm biến vân tay sẵn sàng bảo vệ tài khoản"
            )
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> BiometricInspection(
                availability = BiometricAvailability.NONE_ENROLLED,
                statusLabel = "Thiết bị chưa đăng ký vân tay trong Cài đặt hệ thống"
            )
            else -> BiometricInspection(
                availability = BiometricAvailability.UNAVAILABLE,
                statusLabel = "Thiết bị hiện không hỗ trợ cảm biến sinh trắc học"
            )
        }
    }

    fun authenticateWithFingerprint(
        activity: FragmentActivity,
        title: String = "Xác thực vân tay",
        subtitle: String = "Chạm cảm biến vân tay để mở khóa Thanh Tri Workflow",
        negativeButtonText: String = "Hủy",
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val inspection = inspectAvailability(activity)
        if (inspection.availability != BiometricAvailability.AVAILABLE) {
            onError(inspection.statusLabel)
            return
        }

        val executor = ContextCompat.getMainExecutor(activity)
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                onSuccess()
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                super.onAuthenticationError(errorCode, errString)
                if (errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                    errorCode == BiometricPrompt.ERROR_USER_CANCELED
                ) {
                    onError("Đã hủy xác thực vân tay. Nhấn để thử lại.")
                } else {
                    onError(errString.toString())
                }
            }

            override fun onAuthenticationFailed() {
                super.onAuthenticationFailed()
                onError("Vân tay chưa khớp, vui lòng thử lại.")
            }
        }

        val prompt = BiometricPrompt(activity, executor, callback)
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setAllowedAuthenticators(ALLOWED_AUTHENTICATORS)
            .setNegativeButtonText(negativeButtonText)
            .build()

        prompt.authenticate(promptInfo)
    }
}
