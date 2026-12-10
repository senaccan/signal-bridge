package com.signalbridge.p2p

import android.content.Context
import androidx.core.content.edit

/** P2P ayarları. Tek ayar var: "Arka planda dinle" (varsayılan açık). */
object P2pSettings {

    private const val PREFS = "p2p_settings"
    private const val KEY_BACKGROUND_LISTEN = "background_listen"

    fun isBackgroundListenEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_BACKGROUND_LISTEN, true)

    /** Ayarı kaydeder ve hizmeti hemen açar ya da kapatır. */
    fun setBackgroundListenEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit { putBoolean(KEY_BACKGROUND_LISTEN, enabled) }
        if (enabled) P2pListenService.start(context) else P2pListenService.stop(context)
    }
}
