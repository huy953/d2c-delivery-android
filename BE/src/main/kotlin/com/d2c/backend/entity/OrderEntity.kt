package com.d2c.backend.entity

import jakarta.persistence.*
import java.time.LocalDateTime

@Entity
@Table(name = "orders") // Dùng "orders" vì "order" là từ khóa SQL
class OrderEntity(
    @Id
    @Column(length = 30)
    val orderId: String, // Dạng "CF-101" (không có dấu #)

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    val user: UserEntity,

    @Column(nullable = false, length = 100)
    var customerName: String,

    @Column(nullable = false, length = 20)
    var customerPhone: String,

    @Column(nullable = false, length = 255)
    var deliveryAddress: String,

    @Column(nullable = false)
    val createdAt: LocalDateTime = LocalDateTime.now(),

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    var status: OrderStatus = OrderStatus.NEW,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    var shippingStatus: ShippingStatus = ShippingStatus.PENDING,

    @Column(nullable = false)
    var subTotal: Int,

    @Column(nullable = false)
    var discountAmount: Int = 0,

    @Column(nullable = false)
    var shippingFee: Int = 0,

    @Column(nullable = false)
    var totalPrice: Int,

    @Column(length = 50)
    var voucherCode: String? = null,

    @Column(length = 255)
    var cancelReason: String? = null,

    @Column(length = 100)
    var driverName: String? = null,

    @Column(length = 20)
    var driverPhone: String? = null,

    @Column(length = 30)
    var driverPlate: String? = null,

    @Column(length = 100)
    var externalShippingId: String? = null,

    @Column(length = 100)
    var quotationId: String? = null,

    var quotationExpiresAt: LocalDateTime? = null,

    @OneToMany(
        mappedBy = "order",
        cascade = [CascadeType.ALL],
        orphanRemoval = true,
        fetch = FetchType.LAZY
    )
    val items: MutableList<OrderItemEntity> = mutableListOf()
)

