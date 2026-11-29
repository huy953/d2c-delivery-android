package com.d2c.backend.service

import com.d2c.backend.entity.OrderEntity
import org.springframework.context.annotation.Profile
import org.springframework.stereotype.Service
import java.util.UUID
import kotlin.math.abs

@Service
@Profile("mock")
class MockShippingProvider(
    private val mockShippingSimulator: MockShippingSimulator
) : ShippingProvider {

    override fun quote(
        pickupAddress: String,
        dropoffAddress: String,
        dropoffLat: Double?,
        dropoffLng: Double?
    ): ShippingQuote {
        // Tính khoảng cách ổn định 1–10 km từ hash của địa chỉ giao
        val normalized = "${pickupAddress.trim().lowercase()}|${dropoffAddress.trim().lowercase()}"
        val distanceKm = (abs(normalized.hashCode()) % 10) + 1
        val fee = maxOf(15000, distanceKm * 5000)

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
}

