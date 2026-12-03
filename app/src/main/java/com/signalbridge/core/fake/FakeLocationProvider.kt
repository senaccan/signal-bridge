package com.signalbridge.core.fake

import com.signalbridge.core.contracts.GeoPoint
import com.signalbridge.core.contracts.LocationProvider

/** Her zaman Erzurum merkezini döndüren sahte konum sağlayıcı. */
class FakeLocationProvider : LocationProvider {

    override suspend fun lastKnown(): GeoPoint =
        GeoPoint(latitude = 39.9043, longitude = 41.2679, accuracyMeters = 50f)
}
