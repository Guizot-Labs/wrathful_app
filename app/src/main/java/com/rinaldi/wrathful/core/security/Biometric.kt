package com.rinaldi.wrathful.core.security

import android.content.Context
import androidx.activity.compose.LocalActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

/**
 * Biometrik ATAU kunci layar perangkat (PIN/pola/sandi) — pengguna tanpa sidik jari tetap bisa
 * memakai kunci app, dan selalu ada jalan masuk kalau sensor gagal.
 */
const val APP_LOCK_AUTHENTICATORS = BIOMETRIC_WEAK or DEVICE_CREDENTIAL

fun canUseAppLock(context: Context): Boolean =
    BiometricManager.from(context).canAuthenticate(APP_LOCK_AUTHENTICATORS) == BiometricManager.BIOMETRIC_SUCCESS

/** Hasil autentikasi. Dibatalkan pengguna dibedakan dari gagal supaya UI tidak menampilkan error palsu. */
enum class AuthResult { Success, Cancelled, Error }

/**
 * Mengembalikan fungsi untuk menampilkan prompt. Butuh FragmentActivity (MainActivity).
 */
@Composable
fun rememberAuthenticator(): (title: String, subtitle: String?, onResult: (AuthResult) -> Unit) -> Unit {
    val activity = LocalActivity.current as? FragmentActivity
    return remember(activity) {
        { title, subtitle, onResult ->
            if (activity == null) {
                onResult(AuthResult.Error)
            } else {
                val prompt = BiometricPrompt(
                    activity,
                    ContextCompat.getMainExecutor(activity),
                    object : BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onResult(AuthResult.Success)
                        override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                            val cancelled = errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                                errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                                errorCode == BiometricPrompt.ERROR_CANCELED
                            onResult(if (cancelled) AuthResult.Cancelled else AuthResult.Error)
                        }
                        // onAuthenticationFailed = satu percobaan gagal; prompt tetap terbuka, jadi diabaikan.
                    },
                )
                val info = BiometricPrompt.PromptInfo.Builder()
                    .setTitle(title)
                    .apply { if (subtitle != null) setSubtitle(subtitle) }
                    .setAllowedAuthenticators(APP_LOCK_AUTHENTICATORS)
                    .build()
                prompt.authenticate(info)
            }
        }
    }
}
