package com.d2c.backend.service

import com.d2c.backend.entity.OrderEntity

data class ShippingQuote(
    val fee: Int,
    val distanceKm: Double,
    val provider: String,
    val quotationId: String? = null
)

/**
 * Interface trừu tượng cho đối tác giao hàng (AhaMove / Lalamove / Mock).
 * Giúp chuyển đổi giữa bản giả lập (@Profile("mock")) và bản thật mà không phải sửa OrderService.
 */
interface ShippingProvider {
    fun quote(
        pickupAddress: String,
        dropoffAddress: String,
        dropoffLat: Double? = null,
        dropoffLng: Double? = null
    ): ShippingQuote

    fun createDelivery(order: OrderEntity, quotationId: String? = null): String
}

