package com.signalbridge.sos.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrightnessLow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * SOS sırasında pil tasarrufu için ekran parlaklığını minimuma indirir (%1) ve
 * Mors / düdük döngüsünün kesilmemesi için ekranı uyanık tutar.
 * Devre dışı bırakıldığında veya ekrandan çıkıldığında eski parlaklığı geri yükler.
 */
@Composable
fun ScreenDimmerEffect(dimEnabled: Boolean) {
    val activity = LocalContext.current.findActivity()

    DisposableEffect(activity, dimEnabled) {
        if (activity != null && dimEnabled) {
            val window = activity.window
            val previousBrightness = window.attributes.screenBrightness

            window.attributes = window.attributes.apply {
                screenBrightness = 0.01f
            }
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

            onDispose {
                window.attributes = window.attributes.apply {
                    screenBrightness = previousBrightness
                }
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        } else {
            onDispose {}
        }
    }
}

/**
 * Enkaz altında pil tüketimini en aza indiren tam siyah OLED / düşük parlaklık katmanı.
 */
@Composable
fun EnkazDimOverlay(
    isMorseRunning: Boolean,
    isWhistleRunning: Boolean,
    morseStatusText: String,
    onWakeScreen: () -> Unit,
    onStopAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                indication = null,
                interactionSource = interactionSource,
                onClick = {}
            )
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.BrightnessLow,
                contentDescription = null,
                tint = Color(0xFF8A8A8A),
                modifier = Modifier.size(44.dp)
            )
            Text(
                text = "Enkaz / Pil Tasarrufu Modu",
                style = MaterialTheme.typography.titleLarge,
                color = Color(0xFFBDBDBD),
                textAlign = TextAlign.Center
            )
            Text(
                text = "Ekran parlaklığı %1 seviyesine düşürüldü ve sinyallerin kesilmemesi için cihaz uyanık tutuluyor.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFF8E8E8E),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = buildString {
                    append(
                        if (isMorseRunning) "Mors Flaş: Aktif ($morseStatusText)"
                        else "Mors Flaş: Kapalı"
                    )
                    append("\n")
                    append(
                        if (isWhistleRunning) "Enkaz Düdüğü: Aktif (3.4 – 3.8 kHz)"
                        else "Enkaz Düdüğü: Kapalı"
                    )
                },
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFF9E9E9E),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedButton(
                onClick = onWakeScreen,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Ekranı Aydınlat",
                    color = Color(0xFFBDBDBD)
                )
            }

            Button(
                onClick = onStopAll,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF93000A),
                    contentColor = Color(0xFFFFDAD6)
                )
            ) {
                Text("Tüm Sinyalleri Durdur")
            }
        }
    }
}
