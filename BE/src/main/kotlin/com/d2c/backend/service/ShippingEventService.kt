package com.d2c.backend.service

import com.d2c.backend.dto.ShippingWebhookEvent
import com.d2c.backend.entity.ProcessedShippingEventEntity
import com.d2c.backend.exception.AppException
import com.d2c.backend.repository.OrderRepository
import com.d2c.backend.repository.ProcessedShippingEventRepository
import org.slf4j.LoggerFactory
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class ShippingEventService(
    private val orderRepository: OrderRepository,
    private val processedEventRepository: ProcessedShippingEventRepository
) {
    private val logger = LoggerFactory.getLogger(ShippingEventService::class.java)

    /**
     * Hàm xử lý sự kiện giao hàng dùng chung cho cả Webhook thật và MockShippingProvider.
     * - Đảm bảo idempotent qua eventId (nhận trùng sẽ bỏ qua).
     * - Không cho shippingStatus đi lùi (PENDING -> SEARCHING -> DELIVERING -> DELIVERED).
     */
    @Transactional
    fun handle(event: ShippingWebhookEvent): Boolean {
        if (processedEventRepository.existsById(event.eventId)) {
            logger.info("Bỏ qua webhook trùng eventId={}", event.eventId)
            return false
        }

        val order = orderRepository.findByExternalShippingId(event.externalShippingId)
            ?: throw AppException(
                status = HttpStatus.NOT_FOUND,
                errorCode = "SHIPPING_ORDER_NOT_FOUND",
                message = "Không tìm thấy đơn hàng cho mã vận chuyển ${event.externalShippingId}"
            )

        // Ngăn trạng thái đi lùi (dựa trên thứ tự enum: PENDING < SEARCHING < DELIVERING < DELIVERED)
        if (event.status.ordinal < order.shippingStatus.ordinal) {
            logger.warn(
                "Bỏ qua cập nhật trạng thái đi lùi cho đơn {}: {} -> {}",
                order.orderId,
                order.shippingStatus,
                event.status
            )
            processedEventRepository.save(
                ProcessedShippingEventEntity(
                    eventId = event.eventId,
                    externalShippingId = event.externalShippingId,
                    shippingStatus = order.shippingStatus
                )
            )
            return false
        }

        order.shippingStatus = event.status
        event.driverName?.takeIf { it.isNotBlank() }?.let { order.driverName = it }
        event.driverPhone?.takeIf { it.isNotBlank() }?.let { order.driverPhone = it }
        event.driverPlate?.takeIf { it.isNotBlank() }?.let { order.driverPlate = it }

        orderRepository.save(order)
        processedEventRepository.save(
            ProcessedShippingEventEntity(
                eventId = event.eventId,
                externalShippingId = event.externalShippingId,
                shippingStatus = event.status
            )
        )
        logger.info("Cập nhật giao hàng đơn {} -> {}", order.orderId, event.status)
        return true
    }
}

