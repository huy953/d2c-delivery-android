package com.d2c.backend.dto

import com.d2c.backend.entity.OrderStatus
import com.d2c.backend.entity.ShippingStatus
import jakarta.validation.Valid
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotEmpty

data class CreateOrderItemRequest(
    @field:NotBlank(message = "Mã món không được để trống")
    val foodId: String,

    val sizeId: String? = null,
    val toppingIds: List<String> = emptyList(),

    @field:Min(1, message = "Số lượng phải >= 1")
    val quantity: Int = 1,

    val note: String = ""
)

data class CreateOrderRequest(
    @field:NotBlank(message = "Tên khách hàng không được để trống")
    val customerName: String,

    @field:NotBlank(message = "Số điện thoại không được để trống")
    val customerPhone: String,

    @field:NotBlank(message = "Địa chỉ giao hàng không được để trống")
    val deliveryAddress: String,

    val lat: Double? = null,
    val lng: Double? = null,

    val voucherCode: String? = null,

    @field:NotEmpty(message = "Đơn hàng phải có ít nhất 1 món")
    @field:Valid
    val items: List<CreateOrderItemRequest>
)

data class UpdateOrderStatusRequest(
    val status: OrderStatus,
    val cancelReason: String? = null
)

data class CancelOrderRequest(
    @field:NotBlank(message = "Vui lòng nhập lý do hủy đơn")
    val reason: String
)

data class OrderItemDetailResponse(
    val drinkName: String,
    val quantity: Int,
    val sizeAndToppings: String,
    val note: String
)

data class OrderRatingResponse(
    val stars: Int,
    val comment: String?,
    val createdAt: String
)

data class RatingRequest(
    @field:Min(1, message = "Số sao đánh giá phải từ 1 đến 5")
    @field:Max(5, message = "Số sao đánh giá phải từ 1 đến 5")
    val stars: Int,

    val comment: String? = null
)

data class ReorderItemDto(
    val foodId: String,
    val drinkName: String,
    val sizeId: String?,
    val toppingIds: List<String>,
    val quantity: Int,
    val note: String,
    val currentUnitPrice: Int
)

data class UnavailableReorderItemDto(
    val foodId: String,
    val drinkName: String,
    val reason: String
)

data class ReorderResponse(
    val items: List<ReorderItemDto>,
    val unavailable: List<UnavailableReorderItemDto>
)

/**
 * Khớp 100% với BaristaOrder bên Android FE + bổ sung thông tin tiền & đánh giá.
 */
data class OrderResponse(
    val orderId: String,
    val customerName: String,
    val customerPhone: String,
    val deliveryAddress: String,
    val orderTime: String, // ISO-8601
    val status: OrderStatus,
    val items: List<OrderItemDetailResponse>,
    val totalPrice: Int,
    val cancelReason: String?,
    val shippingStatus: ShippingStatus,
    val driverName: String?,
    val driverPhone: String?,
    val driverPlate: String?,
    val subTotal: Int,
    val discountAmount: Int,
    val shippingFee: Int,
    val rating: OrderRatingResponse?,
    val externalShippingId: String? = null
)

