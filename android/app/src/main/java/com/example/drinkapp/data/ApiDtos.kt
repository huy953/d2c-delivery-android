package com.example.drinkapp.data

import com.example.drinkapp.model.BaristaOrder
import com.example.drinkapp.model.DiscountType
import com.example.drinkapp.model.FoodItem
import com.example.drinkapp.model.FoodOption
import com.example.drinkapp.model.OrderItemDetail
import com.example.drinkapp.model.OrderStatus
import com.example.drinkapp.model.ShippingStatus

// --- Auth ---
data class RegisterRequest(
    val username: String,
    val password: String,
    val fullName: String,
    val phone: String = "",
    val address: String = ""
)

data class LoginRequest(
    val username: String,
    val password: String
)

data class AuthResponse(
    val accessToken: String,
    val role: String, // "USER" hoặc "BARISTA"
    val fullName: String,
    val phone: String,
    val address: String
)

// --- Store ---
data class StoreStatusResponse(
    val status: String, // OPEN, BUSY_15, BUSY_30, BUSY_60, CLOSED
    val label: String,
    val busyUntil: String?
)

data class UpdateStoreStatusRequest(
    val status: String
)

// --- Menu ---
data class FoodOptionDto(
    val id: String,
    val name: String,
    val extraPrice: Int
) {
    fun toModel(): FoodOption = FoodOption(id = id, name = name, extraPrice = extraPrice)
}

data class FoodItemDto(
    val id: String,
    val category: String,
    val name: String,
    val description: String,
    val basePrice: Int,
    val sizes: List<FoodOptionDto>? = emptyList(),
    val toppings: List<FoodOptionDto>? = emptyList(),
    val isAvailable: Boolean = true,
    val imageUrl: String? = null
) {
    fun toModel(): FoodItem = FoodItem(
        id = id,
        category = category,
        name = name,
        description = description,
        basePrice = basePrice,
        sizes = sizes.orEmpty().map { it.toModel() },
        toppings = toppings.orEmpty().map { it.toModel() },
        isAvailable = isAvailable,
        imageUrl = imageUrl
    )
}

data class FoodItemUpsertRequest(
    val category: String,
    val name: String,
    val description: String = "",
    val basePrice: Int,
    val sizes: List<FoodOptionDto> = emptyList(),
    val toppings: List<FoodOptionDto> = emptyList(),
    val isAvailable: Boolean = true,
    val imageUrl: String? = null
)

data class AvailabilityRequest(
    val isAvailable: Boolean
)

// --- Voucher ---
data class CreateVoucherRequest(
    val code: String,
    val description: String,
    val discountType: DiscountType,
    val discountValue: Int,
    val minSubTotal: Int = 0,
    val maxDiscount: Int = 0,
    val maxUsage: Int = 50,
    val expiryDate: String // "dd/MM/yyyy"
)

data class VoucherValidateRequest(
    val code: String,
    val subTotal: Int
)

data class VoucherValidateResponse(
    val valid: Boolean,
    val discountAmount: Int,
    val message: String
)

// --- Shipping ---
data class ShippingQuoteRequest(
    val deliveryAddress: String,
    val lat: Double? = null,
    val lng: Double? = null
)

data class ShippingQuoteResponse(
    val fee: Int,
    val distanceKm: Double,
    val provider: String
)

// --- Orders ---
data class CreateOrderItemRequest(
    val foodId: String,
    val sizeId: String? = null,
    val toppingIds: List<String> = emptyList(),
    val quantity: Int = 1,
    val note: String = ""
)

data class CreateOrderRequest(
    val customerName: String,
    val customerPhone: String,
    val deliveryAddress: String,
    val lat: Double? = null,
    val lng: Double? = null,
    val voucherCode: String? = null,
    val items: List<CreateOrderItemRequest>
)

data class UpdateOrderStatusRequest(
    val status: OrderStatus,
    val cancelReason: String? = null
)

data class CancelOrderRequest(
    val reason: String
)

data class RatingRequest(
    val stars: Int,
    val comment: String? = null
)

data class OrderRatingDto(
    val stars: Int,
    val comment: String?,
    val createdAt: String
)

data class OrderResponse(
    val orderId: String,
    val customerName: String,
    val customerPhone: String?,
    val deliveryAddress: String?,
    val orderTime: String, // Chuỗi ISO-8601 từ BE
    val status: OrderStatus,
    val items: List<OrderItemDetail>?,
    val totalPrice: Int,
    val cancelReason: String? = null,
    val shippingStatus: ShippingStatus = ShippingStatus.PENDING,
    val driverName: String? = null,
    val driverPhone: String? = null,
    val driverPlate: String? = null,
    val subTotal: Int = 0,
    val discountAmount: Int = 0,
    val shippingFee: Int = 0,
    val rating: OrderRatingDto? = null,
    val externalShippingId: String? = null
) {
    fun toBaristaOrder(): BaristaOrder = BaristaOrder(
        orderId = orderId,
        customerName = customerName,
        customerPhone = customerPhone.orEmpty(),
        deliveryAddress = deliveryAddress.orEmpty(),
        orderTime = orderTime,
        status = status,
        items = items.orEmpty(),
        totalPrice = totalPrice,
        cancelReason = cancelReason,
        shippingStatus = shippingStatus,
        driverName = driverName,
        driverPhone = driverPhone,
        driverPlate = driverPlate,
        ratingStars = rating?.stars,
        externalShippingId = externalShippingId
    )
}

data class ReorderItemDto(
    val foodId: String,
    val drinkName: String,
    val sizeId: String?,
    val toppingIds: List<String>?,
    val quantity: Int,
    val note: String?,
    val currentUnitPrice: Int
)

data class UnavailableReorderItemDto(
    val foodId: String,
    val drinkName: String,
    val reason: String
)

data class ReorderResponse(
    val items: List<ReorderItemDto>?,
    val unavailable: List<UnavailableReorderItemDto>?
)

data class ApiErrorResponse(
    val error: String?,
    val message: String?
)

