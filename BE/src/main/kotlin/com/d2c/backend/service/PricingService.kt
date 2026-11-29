package com.d2c.backend.service

import com.d2c.backend.entity.OptionType
import com.d2c.backend.exception.AppException
import com.d2c.backend.repository.FoodItemRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

data class OrderItemInput(
    val foodId: String,
    val sizeId: String? = null,
    val toppingIds: List<String> = emptyList(),
    val quantity: Int = 1,
    val note: String = ""
)

data class CalculatedOrderItem(
    val foodItemId: String,
    val sizeId: String?,
    val toppingIds: List<String>,
    val drinkName: String,
    val unitPrice: Int,
    val quantity: Int,
    val sizeAndToppings: String,
    val note: String,
    val lineTotal: Int
)

data class PricingResult(
    val items: List<CalculatedOrderItem>,
    val subTotal: Int,
    val discountAmount: Int,
    val shippingFee: Int,
    val totalPrice: Int,
    val voucherCode: String?
)

@Service
class PricingService(
    private val foodItemRepository: FoodItemRepository,
    private val voucherService: VoucherService
) {

    /**
     * Tính toàn bộ tiền đơn hàng ở phía server dựa trên giá thực tế trong DB.
     * Công thức: totalPrice = (subTotal - discountAmount) + shippingFee.
     * Giảm giá chỉ trừ vào tiền món (subTotal), không bao giờ trừ vào phí ship.
     */
    @Transactional(readOnly = true)
    fun calculate(
        items: List<OrderItemInput>,
        voucherCode: String?,
        shippingFee: Int
    ): PricingResult {
        if (items.isEmpty()) {
            throw AppException(
                status = HttpStatus.BAD_REQUEST,
                errorCode = "EMPTY_ORDER",
                message = "Đơn hàng phải có ít nhất 1 món"
            )
        }
        if (shippingFee < 0) {
            throw AppException(
                status = HttpStatus.BAD_REQUEST,
                errorCode = "INVALID_SHIPPING_FEE",
                message = "Phí giao hàng không hợp lệ"
            )
        }

        val calculatedItems = items.map { input ->
            if (input.quantity <= 0) {
                throw AppException(
                    status = HttpStatus.BAD_REQUEST,
                    errorCode = "INVALID_QUANTITY",
                    message = "Số lượng món phải >= 1"
                )
            }

            val food = foodItemRepository.findById(input.foodId.trim()).orElseThrow {
                AppException(
                    status = HttpStatus.NOT_FOUND,
                    errorCode = "FOOD_NOT_FOUND",
                    message = "Không tìm thấy món có mã ${input.foodId}"
                )
            }

            if (!food.isAvailable) {
                throw AppException(
                    status = HttpStatus.BAD_REQUEST,
                    errorCode = "FOOD_UNAVAILABLE",
                    message = "Món ${food.name} hiện đã hết hàng"
                )
            }

            val availableSizes = food.options.filter { it.optionType == OptionType.SIZE }
            val cleanSizeId = input.sizeId?.trim()?.takeIf { it.isNotEmpty() }
            if (availableSizes.isNotEmpty() && cleanSizeId == null) {
                throw AppException(
                    status = HttpStatus.BAD_REQUEST,
                    errorCode = "SIZE_REQUIRED",
                    message = "Vui lòng chọn size cho món ${food.name}"
                )
            }

            val selectedSize = cleanSizeId?.let { sizeCode ->
                availableSizes.find { it.code == sizeCode }
                    ?: throw AppException(
                        status = HttpStatus.BAD_REQUEST,
                        errorCode = "INVALID_OPTION",
                        message = "Size '$sizeCode' không hợp lệ cho món ${food.name}"
                    )
            }

            val selectedToppings = input.toppingIds
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .map { toppingCode ->
                    food.options.find { it.optionType == OptionType.TOPPING && it.code == toppingCode }
                        ?: throw AppException(
                            status = HttpStatus.BAD_REQUEST,
                            errorCode = "INVALID_OPTION",
                            message = "Topping '$toppingCode' không hợp lệ cho món ${food.name}"
                        )
                }

            val unitPrice = food.basePrice +
                (selectedSize?.extraPrice ?: 0) +
                selectedToppings.sumOf { it.extraPrice }

            val summaryParts = buildList {
                selectedSize?.let { add(it.name) }
                if (selectedToppings.isNotEmpty()) {
                    add(selectedToppings.joinToString(", ") { it.name })
                }
            }
            val sizeAndToppings = summaryParts.joinToString(" • ").ifBlank { "Tiêu chuẩn" }

            CalculatedOrderItem(
                foodItemId = food.id,
                sizeId = selectedSize?.code,
                toppingIds = selectedToppings.map { it.code },
                drinkName = food.name,
                unitPrice = unitPrice,
                quantity = input.quantity,
                sizeAndToppings = sizeAndToppings,
                note = input.note.trim(),
                lineTotal = unitPrice * input.quantity
            )
        }

        val subTotal = calculatedItems.sumOf { it.lineTotal }
        val normalizedVoucherCode = voucherCode?.trim()?.takeIf { it.isNotEmpty() }?.uppercase()
        val discountAmount = if (normalizedVoucherCode != null) {
            voucherService.calculateDiscountOrThrow(normalizedVoucherCode, subTotal)
        } else {
            0
        }

        // Tiền món sau giảm không âm; phí ship luôn cộng tách biệt sau khi trừ giảm giá
        val totalPrice = (subTotal - discountAmount) + shippingFee

        return PricingResult(
            items = calculatedItems,
            subTotal = subTotal,
            discountAmount = discountAmount,
            shippingFee = shippingFee,
            totalPrice = totalPrice,
            voucherCode = normalizedVoucherCode
        )
    }
}

