package com.signalbridge.p2p

import com.signalbridge.core.contracts.EmergencyMessage
import com.signalbridge.core.contracts.EmergencyStatus
import com.signalbridge.core.contracts.GeoPoint
import org.json.JSONObject

/**
 * EmergencyMessage <-> JSON dönüşümü.
 * Android'in kendi org.json kütüphanesi kullanıldı: ek Gradle eklentisi gerekmez.
 */
object EmergencyMessageJson {

    fun encode(message: EmergencyMessage): String = JSONObject().apply {
        put("id", message.id)
        put("sender", message.senderName)
        put("status", message.status.name)
        put("medical", message.medicalSummary ?: JSONObject.NULL)
        message.location?.let {
            put("lat", it.latitude)
            put("lng", it.longitude)
        }
        put("ts", message.timestampMillis)
    }.toString()

    /** Bozuk JSON gelirse istisna (exception) fırlatır; çağıran taraf yakalamalı. */
    fun decode(json: String): EmergencyMessage {
        val o = JSONObject(json)
        return EmergencyMessage(
            id = o.getString("id"),
            senderName = o.getString("sender"),
            status = EmergencyStatus.valueOf(o.getString("status")),
            medicalSummary = if (o.isNull("medical")) null else o.getString("medical"),
            location = if (o.has("lat") && o.has("lng")) GeoPoint(o.getDouble("lat"), o.getDouble("lng")) else null,
            timestampMillis = o.getLong("ts")
        )
    }
}
