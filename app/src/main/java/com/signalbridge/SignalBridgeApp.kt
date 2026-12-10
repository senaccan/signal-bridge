package com.signalbridge

import android.app.Application
import com.signalbridge.kit.work.ExpiryCheckWorker
import com.signalbridge.core.di.AppContainer
import com.signalbridge.p2p.NearbyPermissions
import com.signalbridge.p2p.P2pHub

/**
 * Uygulama açılırken ilk çalışan sınıf.
 *  1. AppContainer'a Context verir.
 *  2. P2P izinleri daha önce verildiyse P2P'yi hemen başlatır; böylece kullanıcı hangi sekmede olursa olsun
 *     gelen yardım çağrıları alınır ve bildirim gösterilir. İzinler hiç verilmediyse P2P sekmesindeki
 *     "İzinleri ver" düğmesinden sonra başlar (P2pHub.start iki kez çağrılsa da bir kez başlatır).
 *
 * AndroidManifest.xml içindeki <application> etiketinde: android:name=".SignalBridgeApp"
 */
class SignalBridgeApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppContainer.init(this)
        ExpiryCheckWorker.schedule(this)

        if (NearbyPermissions.allGranted(this)) {
            P2pHub.start(this)
        }
    }
}
