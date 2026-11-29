package com.d2c.backend.entity

import jakarta.persistence.*

@Entity
@Table(name = "order_items")
class OrderItemEntity(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id", nullable = false)
    val order: OrderEntity,

    @Column(nullable = false, length = 50)
    val foodItemId: String,

    // Snapshot tên và đơn giá tại thời điểm đặt hàng để nếu quán đổi giá/tên món sau này vẫn không làm sai lệch đơn cũ
    @Column(nullable = false, length = 150)
    val drinkName: String,

    @Column(nullable = false)
    val unitPrice: Int,

    @Column(nullable = false)
    val quantity: Int,

    @Column(nullable = false, length = 255)
    val sizeAndToppings: String,

    @Column(nullable = false, length = 255)
    val note: String = ""
)

