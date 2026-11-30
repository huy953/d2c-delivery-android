package com.example.drinkapp.data

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.coroutines.resume

/**
 * Chuyển đổi địa chỉ khách nhập thành tọa độ (lat, lng) trên Dispatchers.IO.
 * Hỗ trợ cả Android 13+ (GeocodeListener) và Android cũ hơn.
 */
object LocationGeocoder {

    suspend fun geocodeAddress(context: Context, rawAddress: String): Pair<Double, Double>? {
        val trimmed = rawAddress.trim()
        if (trimmed.isEmpty()) return null

        val query = appendCityIfMissing(trimmed)
        return withContext(Dispatchers.IO) {
            try {
                if (!Geocoder.isPresent()) return@withContext null
                val geocoder = Geocoder(context, Locale("vi", "VN"))
                val results = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    geocodeTiramisu(geocoder, query)
                } else {
                    @Suppress("DEPRECATION")
                    geocoder.getFromLocationName(query, 5)
                }
                val best = results?.firstOrNull { addr ->
                    addr.adminArea?.contains("Hồ Chí Minh", ignoreCase = true) == true ||
                        addr.locality?.contains("Hồ Chí Minh", ignoreCase = true) == true
                } ?: results?.firstOrNull()

                best?.let { it.latitude to it.longitude }
            } catch (_: Exception) {
                null
            }
        }
    }

    private suspend fun geocodeTiramisu(geocoder: Geocoder, query: String): List<Address>? =
        suspendCancellableCoroutine { cont ->
            geocoder.getFromLocationName(query, 5, object : Geocoder.GeocodeListener {
                override fun onGeocode(addresses: MutableList<Address>) {
                    if (cont.isActive) cont.resume(addresses)
                }

                override fun onError(errorMessage: String?) {
                    if (cont.isActive) cont.resume(null)
                }
            })
        }

    private fun appendCityIfMissing(address: String): String {
        val lower = address.lowercase()
        val hasCity = lower.contains("hồ chí minh") ||
            lower.contains("ho chi minh") ||
            lower.contains("tp.hcm") ||
            lower.contains("tphcm") ||
            lower.contains("hcm")
        return if (hasCity) address else "$address, TP. Hồ Chí Minh, Việt Nam"
    }
}

