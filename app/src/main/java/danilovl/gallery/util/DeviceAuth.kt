package danilovl.gallery.util

import android.app.Activity
import android.app.KeyguardManager
import android.content.Intent
import android.hardware.biometrics.BiometricManager.Authenticators
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/**
 * Confirms the device owner with the system screen lock: fingerprint/face or PIN, pattern, password.
 * Uses only platform APIs: BiometricPrompt on API 29+, the confirm-credential screen below that.
 */
class DeviceAuth internal constructor(
    private val activity: Activity,
    private val confirmCredential: (Intent, onSuccess: () -> Unit) -> Unit
) {
    private val keyguard = activity.getSystemService(KeyguardManager::class.java)

    /** False when the device has no screen lock: then there is nothing to verify the owner with. */
    val isAvailable: Boolean
        get() = keyguard.isDeviceSecure

    /**
     * Calls [onSuccess] once the owner is confirmed; does nothing if the prompt is cancelled.
     * Without a screen lock it succeeds right away, so the owner can never be locked out.
     */
    fun authenticate(title: String, onSuccess: () -> Unit) {
        if (!isAvailable) {
            onSuccess()
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val builder = BiometricPrompt.Builder(activity).setTitle(title)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                builder.setAllowedAuthenticators(Authenticators.BIOMETRIC_WEAK or Authenticators.DEVICE_CREDENTIAL)
            } else {
                @Suppress("DEPRECATION")
                builder.setDeviceCredentialAllowed(true)
            }
            builder.build().authenticate(
                CancellationSignal(),
                activity.mainExecutor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        onSuccess()
                    }
                }
            )
        } else {
            @Suppress("DEPRECATION")
            val intent = keyguard.createConfirmDeviceCredentialIntent(title, null)
            if (intent == null) onSuccess() else confirmCredential(intent, onSuccess)
        }
    }
}

@Composable
fun rememberDeviceAuth(): DeviceAuth {
    val activity = requireNotNull(LocalActivity.current) { "DeviceAuth needs an Activity" }
    var pending by remember { mutableStateOf<(() -> Unit)?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val onSuccess = pending
        pending = null
        if (result.resultCode == Activity.RESULT_OK) onSuccess?.invoke()
    }
    return remember(activity, launcher) {
        DeviceAuth(activity) { intent, onSuccess ->
            pending = onSuccess
            launcher.launch(intent)
        }
    }
}
