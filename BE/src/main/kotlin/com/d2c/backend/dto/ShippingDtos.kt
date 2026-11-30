package com.d2c.backend.dto

import com.d2c.backend.entity.ShippingStatus
import jakarta.validation.constraints.NotBlank

data class ShippingQuoteRequest(
    @field:NotBlank(message = "Địa chỉ giao hàng không được để trống")
    val deliveryAddress: String,
    val lat: Double? = null,
    val lng: Double? = null
)

data class ShippingQuoteResponse(
    val fee: Int,
    val distanceKm: Double,
    val provider: String
)

data class ShippingWebhookEvent(
    @field:NotBlank(message = "eventId không được để trống")
    val eventId: String,

    @field:NotBlank(message = "externalShippingId không được để trống")
    val externalShippingId: String,

    val status: ShippingStatus,
    val driverName: String? = null,
    val driverPhone: String? = null,
    val driverPlate: String? = null
)

data class WebhookAckResponse(
    val status: String,
    val message: String
)

