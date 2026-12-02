package com.example.drinkapp.network

import com.example.drinkapp.model.*

// --- Auth ---
data class LoginRequestDto(
    val username: String,
    val password: String
)

data class RegisterRequestDto(
    val username: String,
    val password: String,
    val fullName: String,
    val phone: String = "",
    val address: String = ""
)

data class AuthResponseDto(
    val accessToken: String,
    val role: String,
    val fullName: String,
    val phone: String,
    val address: String
)

// --- Store ---
data class StoreStatusResponseDto(
    val status: String,
    val label: String,
    val busyUntil: String? = null,
    val openingTime: String = "07:00",
    val closingTime: String = "22:00",
    val holidays: List<String> = emptyList()
)

data class UpdateStoreStatusRequestDto(
    val status: String,
    val openingTime: String? = null,
    val closingTime: String? = null,
    val holidays: List<String>? = null
)

// --- Menu ---
data class FoodOptionDto(
    val id: String,
    val name: String,
    val extraPrice: Int = 0
)

data class FoodItemDto(
    val id: String,
    val category: String,
    val name: String,
    val description: String = "",
    val basePrice: Int,
    val sizes: List<FoodOptionDto> = emptyList(),
    val toppings: List<FoodOptionDto> = emptyList(),
    val isAvailable: Boolean = true,
    val imageUrl: String? = null
) {
    fun toModel(): DrinkItem = DrinkItem(
        id = id,
        category = category,
        name = name,
        description = description,
        basePrice = basePrice,
        sizes = sizes.map { FoodOption(it.id, it.name, it.extraPrice) },
        toppings = toppings.map { FoodOption(it.id, it.name, it.extraPrice) }
    )
}

data class FoodItemUpsertRequestDto(
    val category: String,
    val name: String,
    val description: String = "",
    val basePrice: Int,
    val sizes: List<FoodOptionDto> = emptyList(),
    val toppings: List<FoodOptionDto> = emptyList(),
    val isAvailable: Boolean = true,
    val imageUrl: String? = null
)

// --- Voucher ---
data class VoucherDto(
    val code: String,
    val description: String,
    val discountType: String,
    val discountValue: Int,
    val minSubTotal: Int = 0,
    val maxDiscount: Int = 0,
    val remainingUsage: Int = 50,
    val expiryDate: String = "31/12/2026"
) {
    fun toModel(): Voucher = Voucher(
        code = code,
        description = description,
        discountType = if (discountType == "PERCENT") DiscountType.PERCENT else DiscountType.FIXED_AMOUNT,
        discountValue = discountValue,
        minSubTotal = minSubTotal,
        maxDiscount = maxDiscount,
        remainingUsage = remainingUsage,
        expiryDate = expiryDate
    )
}

data class CreateVoucherRequestDto(
    val code: String,
    val description: String,
    val discountType: String,
    val discountValue: Int,
    val minSubTotal: Int = 0,
    val maxDiscount: Int = 0,
    val maxUsage: Int = 50,
    val expiryDate: String = "31/12/2026"
)

data class VoucherValidateRequestDto(
    val code: String,
    val subTotal: Int
)

data class VoucherValidateResponseDto(
    val valid: Boolean,
    val discountAmount: Int,
    val message: String
)

// --- Shipping ---
data class ShippingQuoteRequestDto(
    val deliveryAddress: String,
    val lat: Double? = null,
    val lng: Double? = null
)

data class ShippingQuoteResponseDto(
    val fee: Int,
    val distanceKm: Double,
    val provider: String
)

// --- Orders ---
data class CreateOrderItemRequestDto(
    val foodId: String,
    val sizeId: String? = null,
    val toppingIds: List<String> = emptyList(),
    val quantity: Int = 1,
    val note: String = ""
)

data class CreateOrderRequestDto(
    val customerName: String,
    val customerPhone: String = "",
    val deliveryAddress: String,
    val lat: Double? = null,
    val lng: Double? = null,
    val voucherCode: String? = null,
    val paymentMethod: String = "COD",
    val items: List<CreateOrderItemRequestDto>
)

data class UpdateOrderStatusRequestDto(
    val status: String,
    val cancelReason: String? = null
)

data class CancelOrderRequestDto(
    val reason: String
)

data class RatingRequestDto(
    val stars: Int,
    val comment: String? = null
)

data class OrderRatingDto(
    val stars: Int,
    val comment: String? = null,
    val createdAt: String
)

data class OrderItemDetailDto(
    val drinkName: String,
    val quantity: Int,
    val sizeAndToppings: String,
    val note: String = ""
)

data class OrderResponseDto(
    val orderId: String,
    val customerName: String,
    val customerPhone: String,
    val deliveryAddress: String,
    val orderTime: String,
    val status: String,
    val items: List<OrderItemDetailDto>,
    val totalPrice: Int,
    val cancelReason: String? = null,
    val shippingStatus: String = "PENDING",
    val driverName: String? = null,
    val driverPhone: String? = null,
    val driverPlate: String? = null,
    val subTotal: Int = 0,
    val discountAmount: Int = 0,
    val shippingFee: Int = 0,
    val paymentMethod: String = "COD",
    val refundStatus: String = "NONE",
    val rating: OrderRatingDto? = null
) {
    fun toModel(): BaristaOrder = BaristaOrder(
        orderId = orderId,
        customerName = customerName,
        customerPhone = customerPhone,
        deliveryAddress = deliveryAddress,
        orderTime = orderTime,
        status = runCatching { OrderStatus.valueOf(status) }.getOrDefault(OrderStatus.NEW),
        items = items.map {
            OrderItemDetail(
                drinkName = it.drinkName,
                quantity = it.quantity,
                sizeAndToppings = it.sizeAndToppings,
                note = it.note
            )
        },
        totalPrice = totalPrice,
        cancelReason = cancelReason,
        shippingStatus = runCatching { ShippingStatus.valueOf(shippingStatus) }.getOrDefault(ShippingStatus.PENDING),
        paymentMethod = paymentMethod,
        refundStatus = runCatching { RefundStatus.valueOf(refundStatus) }.getOrDefault(RefundStatus.NONE),
        driverName = driverName,
        driverPhone = driverPhone,
        driverPlate = driverPlate,
        ratingStars = rating?.stars,
        ratingComment = rating?.comment
    )
}

data class ReorderItemDto(
    val foodId: String,
    val drinkName: String,
    val sizeId: String? = null,
    val toppingIds: List<String> = emptyList(),
    val quantity: Int,
    val note: String,
    val currentUnitPrice: Int
)

data class UnavailableReorderItemDto(
    val foodId: String,
    val drinkName: String,
    val reason: String
)

data class ReorderResponseDto(
    val items: List<ReorderItemDto>,
    val unavailable: List<UnavailableReorderItemDto>
)
