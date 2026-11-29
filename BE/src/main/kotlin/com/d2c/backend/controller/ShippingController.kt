package com.d2c.backend.controller

import com.d2c.backend.dto.ShippingQuoteRequest
import com.d2c.backend.dto.ShippingQuoteResponse
import com.d2c.backend.dto.ShippingWebhookEvent
import com.d2c.backend.dto.WebhookAckResponse
import com.d2c.backend.entity.ShippingStatus
import com.d2c.backend.service.ShippingEventService
import com.d2c.backend.service.ShippingProvider
import com.fasterxml.jackson.databind.JsonNode
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.beans.factory.annotation.Value
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController

@RestController
@Tag(name = "Shipping & Webhook", description = "Ước tính phí giao hàng và nhận webhook từ đối tác vận chuyển")
class ShippingController(
    private val shippingProvider: ShippingProvider,
    private val shippingEventService: ShippingEventService,
    @Value("\${store.address}") private val storeAddress: String
) {

    @PostMapping("/shipping/quote")
    @Operation(summary = "Ước tính phí giao hàng từ địa chỉ quán tới địa chỉ khách")
    fun quoteShipping(@Valid @RequestBody request: ShippingQuoteRequest): ShippingQuoteResponse {
        val quote = shippingProvider.quote(
            pickupAddress = storeAddress,
            dropoffAddress = request.deliveryAddress,
            dropoffLat = request.lat,
            dropoffLng = request.lng
        )
        return ShippingQuoteResponse(
            fee = quote.fee,
            distanceKm = quote.distanceKm,
            provider = quote.provider
        )
    }

    @PostMapping("/webhooks/shipper")
    @Operation(summary = "Nhận webhook cập nhật tài xế/trạng thái giao hàng (idempotent theo eventId)")
    fun handleShipperWebhook(@Valid @RequestBody event: ShippingWebhookEvent): WebhookAckResponse {
        val applied = shippingEventService.handle(event)
        val msg = if (applied) "Đã cập nhật trạng thái giao hàng" else "Sự kiện đã được xử lý trước đó hoặc bỏ qua"
        return WebhookAckResponse(status = "ok", message = msg)
    }

    /**
     * Nhận webhook chuẩn Lalamove v3, map trạng thái sang ShippingStatus nội bộ rồi gọi ShippingEventService.handle.
     */
    @PostMapping("/webhooks/lalamove")
    @Operation(summary = "Nhận webhook từ Lalamove API v3")
    fun handleLalamoveWebhook(@RequestBody payload: JsonNode): WebhookAckResponse {
        val data = payload.path("data")
        val externalOrderId = data.path("orderId").asText("")
        val lalamoveStatus = data.path("status").asText("").uppercase()
        val updatedAt = data.path("updatedAt").asText(System.currentTimeMillis().toString())

        val mappedStatus = when (lalamoveStatus) {
            "ASSIGNING_DRIVER" -> ShippingStatus.SEARCHING
            "ON_GOING", "PICKED_UP" -> ShippingStatus.DELIVERING
            "COMPLETED" -> ShippingStatus.DELIVERED
            else -> null
        }

        if (externalOrderId.isBlank() || mappedStatus == null) {
            return WebhookAckResponse(status = "ok", message = "Bỏ qua sự kiện không cần xử lý ($lalamoveStatus)")
        }

        val driverNode = data.path("driver")
        val event = ShippingWebhookEvent(
            eventId = "LALAMOVE_${externalOrderId}_${lalamoveStatus}_$updatedAt",
            externalShippingId = externalOrderId,
            status = mappedStatus,
            driverName = driverNode.path("name").asText("").ifBlank { null },
            driverPhone = driverNode.path("phone").asText("").ifBlank { null },
            driverPlate = driverNode.path("plateNumber").asText("").ifBlank { null }
        )
        val applied = shippingEventService.handle(event)
        val msg = if (applied) "Đã xử lý webhook Lalamove ($lalamoveStatus)" else "Sự kiện trùng hoặc bỏ qua"
        return WebhookAckResponse(status = "ok", message = msg)
    }
}

