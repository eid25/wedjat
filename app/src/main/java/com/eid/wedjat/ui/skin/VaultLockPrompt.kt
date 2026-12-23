package com.eid.wedjat.ui.skin

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.CancellationSignal
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eid.wedjat.ui.BrowserActions
import com.eid.wedjat.ui.theme.Almarai

/**
 * The screen between the browser and the vault: the vault stays shut until the
 * phone recognises a fingerprint. The prompt is shown from here because a
 * BiometricPrompt needs the running activity, not the application context.
 */
@Composable
internal fun VaultLockPrompt(
    actions: BrowserActions,
    palette: WedjatColors,
) {
    val context = LocalContext.current
    var problem by remember { mutableStateOf<String?>(null) }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.ground)
            .statusBarsPadding()
            .padding(28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "الخزنة مقفولة",
                color = palette.ink,
                fontFamily = Almarai,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 26.sp,
            )
            Text(
                text = "كلمات المرور محتاجة بصمة الإصبع عشان تتفتح.",
                color = palette.secondary,
                fontFamily = Almarai,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
            )
            problem?.let {
                Text(
                    text = it,
                    color = palette.secondary,
                    fontFamily = Almarai,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                )
            }
            PromptButton("افتح ببصمة", palette, filled = true) {
                problem = null
                val activity = context.findActivity()
                if (activity == null) {
                    problem = "مش قادر أوصل لشاشة البصمة"
                    return@PromptButton
                }
                askForFingerprint(
                    activity = activity,
                    onSuccess = { actions.unlockVault() },
                    onFail = { problem = it },
                )
            }
            PromptButton("إلغاء", palette, filled = false) { actions.cancelVaultUnlock() }
        }
    }
}

@Composable
private fun PromptButton(
    label: String,
    palette: WedjatColors,
    filled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(46.dp)
            .clip(RoundedCornerShape(23.dp))
            .background(if (filled) palette.ink else palette.fill)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (filled) palette.ground else palette.ink,
            fontFamily = Almarai,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
        )
    }
}

private fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

private fun askForFingerprint(
    activity: Activity,
    onSuccess: () -> Unit,
    onFail: (String) -> Unit,
) {
    runCatching {
        val executor = activity.mainExecutor
        val prompt = BiometricPrompt.Builder(activity)
            .setTitle("فتح الخزنة")
            .setSubtitle("البصمة أو رمز الجهاز")
            .setAllowedAuthenticators(
                // A phone with no fingerprint enrolled still gets in with its PIN.
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL,
            )
            // BiometricPrompt refuses a negative button when the device credential
            // is allowed; cancelling still comes back through onAuthenticationError.
            .build()
        prompt.authenticate(
            CancellationSignal(),
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    onFail(errString.toString())
                }

                override fun onAuthenticationFailed() {
                    onFail("البصمة مش متطابقة")
                }
            },
        )
    }.onFailure { onFail(it.message ?: "البصمة مش متاحة") }
}
