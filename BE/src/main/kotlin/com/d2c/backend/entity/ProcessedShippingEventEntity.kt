package com.d2c.backend.entity

import jakarta.persistence.*
import java.time.LocalDateTime

/**
 * Lưu eventId webhook đã xử lý để đảm bảo tính idempotent (nhận trùng sẽ bỏ qua).
 */
@Entity
@Table(name = "processed_shipping_events")
class ProcessedShippingEventEntity(
    @Id
    @Column(length = 100)
    val eventId: String,

    @Column(nullable = false, length = 100)
    val externalShippingId: String,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    val shippingStatus: ShippingStatus,

    @Column(nullable = false)
    val processedAt: LocalDateTime = LocalDateTime.now()
)

