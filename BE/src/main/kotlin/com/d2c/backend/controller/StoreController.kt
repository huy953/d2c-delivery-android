package com.d2c.backend.controller

import com.d2c.backend.dto.StoreStatusResponse
import com.d2c.backend.dto.UpdateStoreStatusRequest
import com.d2c.backend.service.StoreService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/store")
@Tag(name = "Store", description = "Quản lý trạng thái hoạt động của quán")
class StoreController(
    private val storeService: StoreService
) {

    @GetMapping("/status")
    @Operation(summary = "Lấy trạng thái hiện tại của quán")
    fun getStoreStatus(): StoreStatusResponse {
        return storeService.getStatus()
    }

    @PutMapping("/status")
    @Operation(summary = "(Barista) Cập nhật trạng thái quán (OPEN, BUSY_15, BUSY_30, BUSY_60, CLOSED)")
    fun updateStoreStatus(@RequestBody request: UpdateStoreStatusRequest): StoreStatusResponse {
        return storeService.updateStatus(request.status)
    }
}

