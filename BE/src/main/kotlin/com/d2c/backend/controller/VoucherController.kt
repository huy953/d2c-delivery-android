package com.d2c.backend.controller

import com.d2c.backend.dto.CreateVoucherRequest
import com.d2c.backend.dto.VoucherResponse
import com.d2c.backend.dto.VoucherValidateRequest
import com.d2c.backend.dto.VoucherValidateResponse
import com.d2c.backend.service.VoucherService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/vouchers")
@Tag(name = "Voucher", description = "Quản lý và kiểm tra mã giảm giá")
class VoucherController(
    private val voucherService: VoucherService
) {

    @GetMapping
    @Operation(summary = "Lấy danh sách voucher còn hạn và còn lượt sử dụng")
    fun getAvailableVouchers(): List<VoucherResponse> {
        return voucherService.getAvailableVouchers()
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "(Barista) Tạo mã giảm giá mới")
    fun createVoucher(@Valid @RequestBody request: CreateVoucherRequest): VoucherResponse {
        return voucherService.createVoucher(request)
    }

    @PostMapping("/validate")
    @Operation(summary = "Kiểm tra mã giảm giá theo tiền món (subTotal)")
    fun validateVoucher(@Valid @RequestBody request: VoucherValidateRequest): VoucherValidateResponse {
        return voucherService.validateVoucher(request.code, request.subTotal)
    }
}

