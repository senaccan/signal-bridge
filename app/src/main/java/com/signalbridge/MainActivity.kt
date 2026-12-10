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
import com.signalbridge.p2p.P2pHub
import com.signalbridge.p2p.P2pListenService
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

    override fun onStart() {
        super.onStart()
        // C: Uygulama ekranda -> sürekli keşif. Arka planda dinleme hizmeti yalnızca uygulama
        // ekrandayken başlatılabilir (Android 12+), bu yüzden burada başlatılır.
        P2pHub.setAppVisible(true)
        P2pListenService.start(this)
    }

    override fun onStop() {
        super.onStop()
        P2pHub.setAppVisible(false)      // C: Arka plan -> yalnızca yayın, az pil
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(MedicalNotificationManager.EXTRA_OPEN_QR_CARD, false)) {
            openQrTrigger++
        }
    }
}
