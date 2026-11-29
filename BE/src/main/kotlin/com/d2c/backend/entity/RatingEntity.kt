package com.d2c.backend.entity

import jakarta.persistence.*
import java.time.LocalDateTime

@Entity
@Table(name = "ratings")
class RatingEntity(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long? = null,

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "order_id", nullable = false, unique = true)
    val order: OrderEntity,

    @Column(nullable = false)
    var stars: Int, // 1..5

    @Column(length = 500)
    var comment: String? = null,

    @Column(nullable = false)
    val createdAt: LocalDateTime = LocalDateTime.now()
)

