package com.signalbridge

import android.app.Application
import com.signalbridge.core.di.AppContainer

/**
 * Uygulama açılırken ilk çalışan sınıf. AppContainer'a Context verir.
 * AndroidManifest.xml içindeki <application> etiketine şu eklenmeli:
 *     android:name=".SignalBridgeApp"
 */
class SignalBridgeApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppContainer.init(this)
    }
}
