package com.d2c.backend.entity

import jakarta.persistence.*
import java.time.LocalDateTime

@Entity
@Table(name = "store_status")
class StoreStatusEntity(
    // Luôn dùng 1 dòng duy nhất có id = 1
    @Id
    val id: Long = 1L,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    var status: StoreState = StoreState.OPEN,

    var busyUntil: LocalDateTime? = null,

    // Lưu số phút bận (15, 30, 60) để trả đúng mã BUSY_15 / BUSY_30 / BUSY_60 cho FE
    var busyMinutes: Int? = null
)

