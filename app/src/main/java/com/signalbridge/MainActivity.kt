package com.signalbridge

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.signalbridge.medical.notification.MedicalNotificationManager
import com.signalbridge.ui.navigation.SignalBridgeRoot
import com.signalbridge.ui.theme.SignalBridgeTheme

class MainActivity : ComponentActivity() {
    private var openQrTrigger by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent?.getBooleanExtra(MedicalNotificationManager.EXTRA_OPEN_QR_CARD, false) == true) {
            openQrTrigger++
        }
        enableEdgeToEdge()
        setContent {
            SignalBridgeTheme {
                SignalBridgeRoot(openQrTrigger = openQrTrigger)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(MedicalNotificationManager.EXTRA_OPEN_QR_CARD, false)) {
            openQrTrigger++
        }
    }
}
