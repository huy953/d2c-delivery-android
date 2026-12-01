package com.d2c.backend.service

import com.d2c.backend.entity.OrderEntity
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Service
import java.util.UUID
import kotlin.math.*

@Service
@Profile("mock")
class MockShippingProvider(
    private val mockShippingSimulator: MockShippingSimulator,
    @Value("\${store.lat:10.7289}") private val storeLat: Double = 10.7289,
    @Value("\${store.lng:106.7190}") private val storeLng: Double = 106.7190
) : ShippingProvider {

    override fun quote(
        pickupAddress: String,
        dropoffAddress: String,
        dropoffLat: Double?,
        dropoffLng: Double?
    ): ShippingQuote {
        val distanceKm: Double
        val fee: Int

        if (dropoffLat != null && dropoffLng != null) {
            // Có tọa độ thật: dùng Haversine nhân hệ số đường đi 1.3, làm tròn 1 chữ số thập phân
            val straightKm = haversineKm(storeLat, storeLng, dropoffLat, dropoffLng)
            distanceKm = maxOf(0.5, round(straightKm * 1.3 * 10.0) / 10.0)
            // Làm tròn lên bội số 1000 của (km * 5000), tối thiểu 15.000đ
            val roundedFee = ceil((distanceKm * 5000.0) / 1000.0).toInt() * 1000
            fee = maxOf(15000, roundedFee)
        } else {
            // Không có tọa độ: giữ cách tính giả lập ổn định 1–10 km từ hash địa chỉ
            val normalized = "${pickupAddress.trim().lowercase()}|${dropoffAddress.trim().lowercase()}"
            val intKm = (abs(normalized.hashCode()) % 10) + 1
            distanceKm = intKm.toDouble()
            fee = maxOf(15000, intKm * 5000)
        }

        return ShippingQuote(
            fee = fee,
            distanceKm = distanceKm,
            provider = "MockAhaMove",
            quotationId = "MOCK-Q-${UUID.randomUUID().toString().substring(0, 8)}"
        )
    }

    override fun createDelivery(order: OrderEntity, quotationId: String?): String {
        val externalShippingId = "MOCK-SHIP-${order.orderId}-${System.currentTimeMillis()}"
        mockShippingSimulator.simulateDeliveryProgress(externalShippingId)
        return externalShippingId
    }

    companion object {
        private const val EARTH_RADIUS_KM = 6371.0

        /**
         * Tính khoảng cách đường chim bay (km) giữa 2 tọa độ theo công thức Haversine.
         */
        fun haversineKm(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
            val dLat = Math.toRadians(lat2 - lat1)
            val dLng = Math.toRadians(lng2 - lng1)
            val a = sin(dLat / 2).pow(2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLng / 2).pow(2)
            val c = 2 * atan2(sqrt(a), sqrt(1 - a))
            return EARTH_RADIUS_KM * c
        }
    }
}
