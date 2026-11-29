package com.d2c.backend.controller

import com.d2c.backend.dto.CancelOrderRequest
import com.d2c.backend.dto.CreateOrderRequest
import com.d2c.backend.dto.OrderResponse
import com.d2c.backend.dto.RatingRequest
import com.d2c.backend.dto.ReorderResponse
import com.d2c.backend.dto.UpdateOrderStatusRequest
import com.d2c.backend.entity.OrderStatus
import com.d2c.backend.service.OrderService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/orders")
@Tag(name = "Orders", description = "Đặt đơn và quản lý trạng thái đơn hàng")
class OrderController(
    private val orderService: OrderService
) {

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "(User) Tạo đơn hàng mới")
    fun createOrder(@Valid @RequestBody request: CreateOrderRequest): OrderResponse {
        return orderService.createOrder(request)
    }

    @GetMapping
    @Operation(summary = "Lấy danh sách đơn (Barista xem tất cả, User xem đơn của mình)")
    fun getOrders(@RequestParam(required = false) status: OrderStatus?): List<OrderResponse> {
        return orderService.getOrders(status)
    }

    @GetMapping("/{orderId}")
    @Operation(summary = "Lấy chi tiết đơn hàng (dùng cho FE polling 3-5s)")
    fun getOrderDetail(@PathVariable orderId: String): OrderResponse {
        return orderService.getOrderDetail(orderId)
    }

    @PatchMapping("/{orderId}/status")
    @Operation(summary = "(Barista) Cập nhật trạng thái đơn hoặc hủy đơn kèm lý do")
    fun updateOrderStatus(
        @PathVariable orderId: String,
        @RequestBody request: UpdateOrderStatusRequest
    ): OrderResponse {
        return orderService.updateStatusByBarista(orderId, request)
    }

    @PostMapping("/{orderId}/cancel")
    @Operation(summary = "(User) Tự hủy đơn khi đơn vẫn ở trạng thái NEW")
    fun cancelOrder(
        @PathVariable orderId: String,
        @Valid @RequestBody request: CancelOrderRequest
    ): OrderResponse {
        return orderService.cancelByCustomer(orderId, request.reason)
    }

    @PostMapping("/{orderId}/call-shipper")
    @Operation(summary = "(Barista) Gọi Shipper khi đơn đã READY và chưa gọi tài xế")
    fun callShipper(@PathVariable orderId: String): OrderResponse {
        return orderService.callShipper(orderId)
    }

    @PostMapping("/{orderId}/rating")
    @Operation(summary = "(User) Đánh giá đơn hàng 1-5 sao sau khi giao thành công")
    fun rateOrder(
        @PathVariable orderId: String,
        @Valid @RequestBody request: RatingRequest
    ): OrderResponse {
        return orderService.rateOrder(orderId, request)
    }

    @GetMapping("/{orderId}/reorder")
    @Operation(summary = "Lấy lại danh sách món của đơn cũ kèm giá hiện tại để đặt lại")
    fun reorder(@PathVariable orderId: String): ReorderResponse {
        return orderService.reorder(orderId)
    }
}

