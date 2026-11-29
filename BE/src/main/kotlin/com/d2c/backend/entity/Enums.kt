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
    CANCELLED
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

