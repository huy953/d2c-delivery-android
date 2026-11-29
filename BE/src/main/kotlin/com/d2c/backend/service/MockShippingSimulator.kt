package com.d2c.backend.service

import com.d2c.backend.dto.ShippingWebhookEvent
import com.d2c.backend.entity.ShippingStatus
import org.slf4j.LoggerFactory
import org.springframework.context.annotation.Profile
import org.springframework.scheduling.annotation.Async
import org.springframework.stereotype.Component

/**
 * Tách thành bean riêng để @Async đi qua Spring Proxy và chạy ở background thread.
 */
@Component
@Profile("mock")
class MockShippingSimulator(
    private val shippingEventService: ShippingEventService
) {
    private val logger = LoggerFactory.getLogger(MockShippingSimulator::class.java)

    @Async
    fun simulateDeliveryProgress(externalShippingId: String) {
        try {
            // Sau 3 giây: có tài xế nhận đơn -> DELIVERING
            Thread.sleep(3_000)
            shippingEventService.handle(
                ShippingWebhookEvent(
                    eventId = "${externalShippingId}_DELIVERING",
                    externalShippingId = externalShippingId,
                    status = ShippingStatus.DELIVERING,
                    driverName = "Nguyễn Văn Hùng",
                    driverPhone = "0988776655",
                    driverPlate = "59-X3 888.99"
                )
            )

            // Sau tổng 15 giây (thêm 12 giây): giao thành công -> DELIVERED
            Thread.sleep(12_000)
            shippingEventService.handle(
                ShippingWebhookEvent(
                    eventId = "${externalShippingId}_DELIVERED",
                    externalShippingId = externalShippingId,
                    status = ShippingStatus.DELIVERED
                )
            )
        } catch (ex: InterruptedException) {
            Thread.currentThread().interrupt()
            logger.warn("Giả lập giao hàng bị gián đoạn cho {}", externalShippingId)
        } catch (ex: Exception) {
            logger.error("Lỗi khi giả lập giao hàng cho {}: {}", externalShippingId, ex.message)
        }
    }
}

