package com.d2c.backend.entity

import jakarta.persistence.*
import java.time.LocalDate

@Entity
@Table(name = "vouchers")
class VoucherEntity(
    @Id
    @Column(length = 50)
    val code: String,

    @Column(nullable = false, length = 255)
    var description: String,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    var discountType: DiscountType,

    @Column(nullable = false)
    var discountValue: Int,

    @Column(nullable = false)
    var minSubTotal: Int = 0,

    @Column(nullable = false)
    var maxDiscount: Int = 0,

    @Column(nullable = false)
    var maxUsage: Int = 50,

    @Column(nullable = false)
    var usedCount: Int = 0,

    @Column(nullable = false)
    var expiryDate: LocalDate
)

