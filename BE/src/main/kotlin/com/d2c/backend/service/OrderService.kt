package com.d2c.backend.service

import com.d2c.backend.dto.*
import com.d2c.backend.entity.*
import com.d2c.backend.exception.AppException
import com.d2c.backend.repository.FoodItemRepository
import com.d2c.backend.repository.OrderRepository
import com.d2c.backend.repository.RatingRepository
import com.d2c.backend.repository.UserRepository
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.HttpStatus
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

@Service
class OrderService(
    private val orderRepository: OrderRepository,
    private val foodItemRepository: FoodItemRepository,
    private val userRepository: UserRepository,
    private val ratingRepository: RatingRepository,
    private val storeService: StoreService,
    private val pricingService: PricingService,
    private val voucherService: VoucherService,
    private val shippingProvider: ShippingProvider,
    @Value("\${store.address}") private val storeAddress: String
) {
    private val logger = LoggerFactory.getLogger(OrderService::class.java)

    @Transactional
    fun createOrder(request: CreateOrderRequest): OrderResponse {
        // 1. Kiểm tra quán có đang mở cửa nhận đơn không
        if (!storeService.canAcceptOrder()) {
            throw AppException(
                status = HttpStatus.BAD_REQUEST,
                errorCode = "STORE_UNAVAILABLE",
                message = "Quán hiện đang bận hoặc đã đóng cửa, chưa thể nhận đơn mới"
            )
        }

        val currentUser = getCurrentUser()

        // 2. Server tự tính phí ship và tính tiền đơn hàng dựa trên DB (không tin giá/phí ship FE gửi)
        val shippingQuote = shippingProvider.quote(
            pickupAddress = storeAddress,
            dropoffAddress = request.deliveryAddress,
            dropoffLat = request.lat,
            dropoffLng = request.lng
        )
        val itemInputs = request.items.map {
            OrderItemInput(
                foodId = it.foodId,
                sizeId = it.sizeId,
                toppingIds = it.toppingIds,
                quantity = it.quantity,
                note = it.note
            )
        }
        val pricing = pricingService.calculate(itemInputs, request.voucherCode, shippingQuote.fee)

        // 3. Nếu có voucher thì trừ lượt nguyên tử (atomic)
        if (pricing.voucherCode != null) {
            voucherService.consumeVoucherOrThrow(pricing.voucherCode)
        }

        // 4. Sinh mã đơn dạng CF-xxx tăng dần (không có dấu #)
        val orderId = generateNextOrderId()
        val order = OrderEntity(
            orderId = orderId,
            user = currentUser,
            customerName = request.customerName.trim(),
            customerPhone = request.customerPhone.trim(),
            deliveryAddress = request.deliveryAddress.trim(),
            subTotal = pricing.subTotal,
            discountAmount = pricing.discountAmount,
            shippingFee = pricing.shippingFee,
            totalPrice = pricing.totalPrice,
            voucherCode = pricing.voucherCode,
            quotationId = shippingQuote.quotationId,
            quotationExpiresAt = shippingQuote.quotationId?.let { LocalDateTime.now().plusMinutes(5) }
        )

        // 5. Lưu từng dòng riêng biệt kèm snapshot tên & đơn giá lúc đặt (không gộp dòng khác tùy chọn)
        pricing.items.forEach { calc ->
            order.items.add(
                OrderItemEntity(
                    order = order,
                    foodItemId = calc.foodItemId,
                    sizeId = calc.sizeId,
                    toppingIds = calc.toppingIds.joinToString(","),
                    drinkName = calc.drinkName,
                    unitPrice = calc.unitPrice,
                    quantity = calc.quantity,
                    sizeAndToppings = calc.sizeAndToppings,
                    note = calc.note
                )
            )
        }

        val saved = orderRepository.save(order)
        return toResponse(saved)
    }

    @Transactional(readOnly = true)
    fun getOrders(statusFilter: OrderStatus?): List<OrderResponse> {
        val orders = if (isCurrentUserBarista()) {
            orderRepository.findAllByOrderByCreatedAtDesc()
        } else {
            val currentUser = getCurrentUser()
            orderRepository.findByUserIdOrderByCreatedAtDesc(currentUser.id!!)
        }

        return orders
            .asSequence()
            .filter { statusFilter == null || it.status == statusFilter }
            .map { toResponse(it) }
            .toList()
    }

    @Transactional(readOnly = true)
    fun getOrderDetail(orderId: String): OrderResponse {
        val order = findOrderOrThrow(orderId)
        enforceOrderReadAccess(order)
        return toResponse(order)
    }

    @Transactional
    fun updateStatusByBarista(orderId: String, request: UpdateOrderStatusRequest): OrderResponse {
        val order = findOrderOrThrow(orderId)

        if (!order.status.canTransitionTo(request.status)) {
            throw AppException(
                status = HttpStatus.BAD_REQUEST,
                errorCode = "INVALID_TRANSITION",
                message = "Không thể chuyển trạng thái đơn từ ${order.status} sang ${request.status}"
            )
        }

        if (request.status == OrderStatus.CANCELLED) {
            val reason = request.cancelReason?.trim()?.takeIf { it.isNotEmpty() }
                ?: throw AppException(
                    status = HttpStatus.BAD_REQUEST,
                    errorCode = "CANCEL_REASON_REQUIRED",
                    message = "Vui lòng nhập lý do hủy đơn"
                )
            cancelAndRefund(order, reason)
        } else {
            order.status = request.status
        }

        return toResponse(orderRepository.save(order))
    }

    @Transactional
    fun cancelByCustomer(orderId: String, reason: String): OrderResponse {
        val order = findOrderOrThrow(orderId)
        val currentUser = getCurrentUser()

        if (order.user.id != currentUser.id) {
            throw AppException(
                status = HttpStatus.FORBIDDEN,
                errorCode = "FORBIDDEN",
                message = "Bạn không có quyền hủy đơn hàng của người khác"
            )
        }

        // Khách hàng chỉ được tự hủy khi đơn vẫn ở trạng thái NEW
        if (order.status != OrderStatus.NEW) {
            throw AppException(
                status = HttpStatus.BAD_REQUEST,
                errorCode = "INVALID_TRANSITION",
                message = "Chỉ có thể hủy đơn khi quán chưa bắt đầu pha chế (trạng thái NEW)"
            )
        }

        val cleanReason = reason.trim()
        if (cleanReason.isEmpty()) {
            throw AppException(
                status = HttpStatus.BAD_REQUEST,
                errorCode = "CANCEL_REASON_REQUIRED",
                message = "Vui lòng nhập lý do hủy đơn"
            )
        }

        cancelAndRefund(order, "Khách hủy: $cleanReason")
        return toResponse(orderRepository.save(order))
    }

    @Transactional
    fun callShipper(orderId: String): OrderResponse {
        val order = findOrderOrThrow(orderId)

        if (order.status != OrderStatus.READY || order.shippingStatus != ShippingStatus.PENDING) {
            throw AppException(
                status = HttpStatus.BAD_REQUEST,
                errorCode = "INVALID_SHIPPING_STATE",
                message = "Chỉ có thể gọi Shipper khi đơn đã hoàn tất (READY) và chưa gọi Shipper (PENDING)"
            )
        }

        val externalId = shippingProvider.createDelivery(order, order.quotationId)
        order.externalShippingId = externalId
        order.shippingStatus = ShippingStatus.SEARCHING
        return toResponse(orderRepository.save(order))
    }

    @Transactional
    fun rateOrder(orderId: String, request: RatingRequest): OrderResponse {
        val order = findOrderOrThrow(orderId)
        val currentUser = getCurrentUser()

        if (order.user.id != currentUser.id) {
            throw AppException(
                status = HttpStatus.FORBIDDEN,
                errorCode = "FORBIDDEN",
                message = "Bạn chỉ có thể đánh giá đơn hàng của chính mình"
            )
        }

        if (order.shippingStatus != ShippingStatus.DELIVERED) {
            throw AppException(
                status = HttpStatus.BAD_REQUEST,
                errorCode = "ORDER_NOT_DELIVERED",
                message = "Chỉ có thể đánh giá sau khi đơn hàng đã giao thành công"
            )
        }

        if (ratingRepository.existsByOrderOrderId(order.orderId)) {
            throw AppException(
                status = HttpStatus.CONFLICT,
                errorCode = "ALREADY_RATED",
                message = "Đơn hàng này đã được đánh giá rồi"
            )
        }

        ratingRepository.save(
            RatingEntity(
                order = order,
                stars = request.stars,
                comment = request.comment?.trim()?.takeIf { it.isNotEmpty() }
            )
        )
        return toResponse(order)
    }

    @Transactional(readOnly = true)
    fun reorder(orderId: String): ReorderResponse {
        val order = findOrderOrThrow(orderId)
        enforceOrderReadAccess(order)

        val availableItems = mutableListOf<ReorderItemDto>()
        val unavailableItems = mutableListOf<UnavailableReorderItemDto>()

        order.items.forEach { oldItem ->
            val food = foodItemRepository.findById(oldItem.foodItemId).orElse(null)
            if (food == null || !food.isAvailable) {
                unavailableItems.add(
                    UnavailableReorderItemDto(
                        foodId = oldItem.foodItemId,
                        drinkName = oldItem.drinkName,
                        reason = if (food == null) "Món không còn trong thực đơn" else "Món hiện đã ngừng bán"
                    )
                )
                return@forEach
            }

            val currentSizes = food.options.filter { it.optionType == OptionType.SIZE }
            val matchedSize = oldItem.sizeId?.let { sId -> currentSizes.find { it.code == sId } }
                ?: currentSizes.firstOrNull()

            val requestedToppingIds = oldItem.toppingIds.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            val currentToppings = food.options.filter {
                it.optionType == OptionType.TOPPING && it.code in requestedToppingIds
            }

            // Tính lại đơn giá theo bảng giá HIỆN TẠI của quán
            val currentUnitPrice = food.basePrice +
                (matchedSize?.extraPrice ?: 0) +
                currentToppings.sumOf { it.extraPrice }

            availableItems.add(
                ReorderItemDto(
                    foodId = food.id,
                    drinkName = food.name,
                    sizeId = matchedSize?.code,
                    toppingIds = currentToppings.map { it.code },
                    quantity = oldItem.quantity,
                    note = oldItem.note,
                    currentUnitPrice = currentUnitPrice
                )
            )
        }

        return ReorderResponse(items = availableItems, unavailable = unavailableItems)
    }

    private fun cancelAndRefund(order: OrderEntity, fullReason: String) {
        order.status = OrderStatus.CANCELLED
        order.cancelReason = fullReason
        voucherService.refundVoucherIfPresent(order.voucherCode)
        logger.info("Đã hoàn tiền (giả lập) cho đơn {}", order.orderId)
    }

    private fun generateNextOrderId(): String {
        val maxNum = orderRepository.findAll()
            .mapNotNull { it.orderId.removePrefix("CF-").toIntOrNull() }
            .maxOrNull() ?: 100
        return "CF-${maxNum + 1}"
    }

    private fun findOrderOrThrow(orderId: String): OrderEntity {
        return orderRepository.findById(orderId.trim()).orElseThrow {
            AppException(
                status = HttpStatus.NOT_FOUND,
                errorCode = "ORDER_NOT_FOUND",
                message = "Không tìm thấy đơn hàng $orderId"
            )
        }
    }

    private fun enforceOrderReadAccess(order: OrderEntity) {
        if (isCurrentUserBarista()) return
        val currentUser = getCurrentUser()
        if (order.user.id != currentUser.id) {
            throw AppException(
                status = HttpStatus.FORBIDDEN,
                errorCode = "FORBIDDEN",
                message = "Bạn không có quyền xem đơn hàng này"
            )
        }
    }

    private fun getCurrentUser(): UserEntity {
        val username = SecurityContextHolder.getContext().authentication?.name
            ?: throw AppException(
                status = HttpStatus.UNAUTHORIZED,
                errorCode = "UNAUTHORIZED",
                message = "Vui lòng đăng nhập"
            )
        return userRepository.findByUsername(username)
            ?: throw AppException(
                status = HttpStatus.UNAUTHORIZED,
                errorCode = "UNAUTHORIZED",
                message = "Tài khoản không tồn tại"
            )
    }

    private fun isCurrentUserBarista(): Boolean {
        val auth = SecurityContextHolder.getContext().authentication ?: return false
        return auth.authorities.any { it.authority == "ROLE_BARISTA" }
    }

    fun toResponse(entity: OrderEntity): OrderResponse {
        val rating = ratingRepository.findByOrderOrderId(entity.orderId)?.let {
            OrderRatingResponse(
                stars = it.stars,
                comment = it.comment,
                createdAt = DateTimeFormatter.ISO_LOCAL_DATE_TIME.format(it.createdAt)
            )
        }

        return OrderResponse(
            orderId = entity.orderId,
            customerName = entity.customerName,
            customerPhone = entity.customerPhone,
            deliveryAddress = entity.deliveryAddress,
            orderTime = DateTimeFormatter.ISO_LOCAL_DATE_TIME.format(entity.createdAt),
            status = entity.status,
            items = entity.items.map {
                OrderItemDetailResponse(
                    drinkName = it.drinkName,
                    quantity = it.quantity,
                    sizeAndToppings = it.sizeAndToppings,
                    note = it.note
                )
            },
            totalPrice = entity.totalPrice,
            cancelReason = entity.cancelReason,
            shippingStatus = entity.shippingStatus,
            driverName = entity.driverName,
            driverPhone = entity.driverPhone,
            driverPlate = entity.driverPlate,
            subTotal = entity.subTotal,
            discountAmount = entity.discountAmount,
            shippingFee = entity.shippingFee,
            rating = rating,
            externalShippingId = entity.externalShippingId
        )
    }
}

