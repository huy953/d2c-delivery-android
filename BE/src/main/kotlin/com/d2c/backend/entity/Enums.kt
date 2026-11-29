package com.d2c.backend.entity

enum class UserRole {
    USER,
    BARISTA
}

enum class OptionType {
    SIZE,
    TOPPING
}

enum class DiscountType {
    PERCENT,
    FIXED_AMOUNT
}

enum class OrderStatus {
    NEW,
    PREPARING,
    READY,
    CANCELLED;

    /**
     * State machine chuyển trạng thái đơn hàng:
     * - NEW -> PREPARING hoặc CANCELLED
     * - PREPARING -> READY hoặc CANCELLED
     * - READY và CANCELLED là trạng thái cuối, không thể chuyển tiếp
     */
    fun canTransitionTo(next: OrderStatus): Boolean = when (this) {
        NEW -> next == PREPARING || next == CANCELLED
        PREPARING -> next == READY || next == CANCELLED
        READY, CANCELLED -> false
    }
}

enum class ShippingStatus {
    PENDING,
    SEARCHING,
    DELIVERING,
    DELIVERED
}

enum class StoreState {
    OPEN,
    BUSY,
    CLOSED
}

