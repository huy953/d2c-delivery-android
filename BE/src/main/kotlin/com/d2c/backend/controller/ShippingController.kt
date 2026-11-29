package com.d2c.backend.controller

import com.d2c.backend.dto.ShippingQuoteRequest
import com.d2c.backend.dto.ShippingQuoteResponse
import com.d2c.backend.dto.ShippingWebhookEvent
import com.d2c.backend.dto.WebhookAckResponse
import com.d2c.backend.service.ShippingEventService
import com.d2c.backend.service.ShippingProvider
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
        val quote = shippingProvider.quote(storeAddress, request.deliveryAddress)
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
}

