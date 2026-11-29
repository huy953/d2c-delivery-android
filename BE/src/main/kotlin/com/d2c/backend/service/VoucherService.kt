package com.d2c.backend.service

import com.d2c.backend.dto.CreateVoucherRequest
import com.d2c.backend.dto.VoucherResponse
import com.d2c.backend.dto.VoucherValidateResponse
import com.d2c.backend.entity.DiscountType
import com.d2c.backend.entity.VoucherEntity
import com.d2c.backend.exception.AppException
import com.d2c.backend.repository.VoucherRepository
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Service
class VoucherService(
    private val voucherRepository: VoucherRepository
) {
    companion object {
        private val FE_DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")
    }

    @Transactional(readOnly = true)
    fun getAvailableVouchers(): List<VoucherResponse> {
        return voucherRepository.findAvailableVouchers(LocalDate.now())
            .map { toResponse(it) }
    }

    @Transactional
    fun createVoucher(request: CreateVoucherRequest): VoucherResponse {
        val code = request.code.trim().uppercase()
        if (voucherRepository.existsById(code)) {
            throw AppException(
                status = HttpStatus.CONFLICT,
                errorCode = "VOUCHER_EXISTS",
                message = "Mã giảm giá $code đã tồn tại"
            )
        }

        val entity = VoucherEntity(
            code = code,
            description = request.description.trim(),
            discountType = request.discountType,
            discountValue = request.discountValue,
            minSubTotal = request.minSubTotal,
            maxDiscount = request.maxDiscount,
            maxUsage = request.maxUsage,
            usedCount = 0,
            expiryDate = request.expiryDate
        )
        return toResponse(voucherRepository.save(entity))
    }

    @Transactional(readOnly = true)
    fun validateVoucher(code: String, subTotal: Int): VoucherValidateResponse {
        return try {
            val discount = calculateDiscountOrThrow(code, subTotal)
            VoucherValidateResponse(
                valid = true,
                discountAmount = discount,
                message = "Áp dụng mã giảm giá thành công"
            )
        } catch (ex: AppException) {
            VoucherValidateResponse(
                valid = false,
                discountAmount = 0,
                message = ex.message
            )
        }
    }

    /**
     * Kiểm tra toàn bộ điều kiện voucher và tính số tiền được giảm trên tiền món (subTotal).
     * Nếu không hợp lệ sẽ ném AppException để tầng đặt đơn từ chối ngay.
     */
    @Transactional(readOnly = true)
    fun calculateDiscountOrThrow(code: String, subTotal: Int): Int {
        val normalizedCode = code.trim().uppercase()
        val voucher = voucherRepository.findById(normalizedCode).orElseThrow {
            AppException(
                status = HttpStatus.NOT_FOUND,
                errorCode = "VOUCHER_NOT_FOUND",
                message = "Không tìm thấy mã giảm giá $normalizedCode"
            )
        }

        if (voucher.expiryDate.isBefore(LocalDate.now())) {
            throw AppException(
                status = HttpStatus.BAD_REQUEST,
                errorCode = "VOUCHER_EXPIRED",
                message = "Mã giảm giá $normalizedCode đã hết hạn"
            )
        }

        if (voucher.usedCount >= voucher.maxUsage) {
            throw AppException(
                status = HttpStatus.CONFLICT,
                errorCode = "VOUCHER_EXHAUSTED",
                message = "Mã giảm giá $normalizedCode đã hết lượt sử dụng"
            )
        }

        if (subTotal < voucher.minSubTotal) {
            throw AppException(
                status = HttpStatus.BAD_REQUEST,
                errorCode = "VOUCHER_MIN_SUBTOTAL",
                message = "Đơn hàng cần tối thiểu ${voucher.minSubTotal}đ tiền món để dùng mã $normalizedCode"
            )
        }

        val rawDiscount = when (voucher.discountType) {
            DiscountType.PERCENT -> {
                val percentDiscount = subTotal * voucher.discountValue / 100
                if (voucher.maxDiscount > 0) minOf(percentDiscount, voucher.maxDiscount) else percentDiscount
            }
            DiscountType.FIXED_AMOUNT -> voucher.discountValue
        }

        // Giảm giá chỉ trừ vào tiền món, không bao giờ vượt quá subTotal
        return minOf(rawDiscount, subTotal).coerceAtLeast(0)
    }

    /**
     * Trừ 1 lượt voucher bằng câu UPDATE có điều kiện để an toàn khi nhiều người đặt cùng lúc.
     */
    @Transactional
    fun consumeVoucherOrThrow(code: String) {
        val normalizedCode = code.trim().uppercase()
        val updatedRows = voucherRepository.consumeVoucherAtomically(normalizedCode)
        if (updatedRows == 0) {
            throw AppException(
                status = HttpStatus.CONFLICT,
                errorCode = "VOUCHER_EXHAUSTED",
                message = "Mã giảm giá $normalizedCode đã hết lượt sử dụng hoặc đã hết hạn"
            )
        }
    }

    @Transactional
    fun refundVoucherIfPresent(code: String?) {
        val normalizedCode = code?.trim()?.takeIf { it.isNotEmpty() }?.uppercase() ?: return
        voucherRepository.refundVoucherAtomically(normalizedCode)
    }

    private fun toResponse(entity: VoucherEntity): VoucherResponse = VoucherResponse(
        code = entity.code,
        description = entity.description,
        discountType = entity.discountType,
        discountValue = entity.discountValue,
        minSubTotal = entity.minSubTotal,
        maxDiscount = entity.maxDiscount,
        remainingUsage = (entity.maxUsage - entity.usedCount).coerceAtLeast(0),
        expiryDate = entity.expiryDate.format(FE_DATE_FORMATTER)
    )
}

