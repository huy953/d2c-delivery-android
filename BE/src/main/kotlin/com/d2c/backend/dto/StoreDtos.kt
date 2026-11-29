package com.d2c.backend.dto

import java.time.LocalDateTime

enum class StoreStatusCode(val label: String, val busyMinutes: Int?) {
    OPEN("Đang mở cửa", null),
    BUSY_15("Quán bận 15 phút", 15),
    BUSY_30("Quán bận 30 phút", 30),
    BUSY_60("Quán bận 1 tiếng", 60),
    CLOSED("Đã đóng cửa", null)
}

data class StoreStatusResponse(
    val status: StoreStatusCode,
    val label: String,
    val busyUntil: LocalDateTime?
)

data class UpdateStoreStatusRequest(
    val status: StoreStatusCode
)

