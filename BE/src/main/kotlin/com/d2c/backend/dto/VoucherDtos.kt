package com.d2c.backend.dto

import com.d2c.backend.entity.DiscountType
import com.fasterxml.jackson.annotation.JsonFormat
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank
import java.time.LocalDate

data class VoucherResponse(
    val code: String,
    val description: String,
    val discountType: DiscountType,
    val discountValue: Int,
    val minSubTotal: Int,
    val maxDiscount: Int,
    val remainingUsage: Int,
    val expiryDate: String // Định dạng dd/MM/yyyy khớp với VoucherModel.kt bên FE
)

data class CreateVoucherRequest(
    @field:NotBlank(message = "Mã voucher không được để trống")
    val code: String,

    @field:NotBlank(message = "Mô tả voucher không được để trống")
    val description: String,

    val discountType: DiscountType,

    @field:Min(1, message = "Giá trị giảm phải > 0")
    val discountValue: Int,

    @field:Min(0, message = "Đơn tối thiểu phải >= 0")
    val minSubTotal: Int = 0,

    @field:Min(0, message = "Giảm tối đa phải >= 0")
    val maxDiscount: Int = 0,

    @field:Min(1, message = "Số lượt sử dụng phải >= 1")
    val maxUsage: Int = 50,

    @JsonFormat(pattern = "dd/MM/yyyy")
    val expiryDate: LocalDate
)

data class VoucherValidateRequest(
    @field:NotBlank(message = "Mã voucher không được để trống")
    val code: String,

    @field:Min(0, message = "Tạm tính phải >= 0")
    val subTotal: Int
)

data class VoucherValidateResponse(
    val valid: Boolean,
    val discountAmount: Int,
    val message: String
)

