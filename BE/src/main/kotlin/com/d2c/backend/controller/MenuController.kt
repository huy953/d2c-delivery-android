package com.d2c.backend.controller

import com.d2c.backend.dto.AvailabilityRequest
import com.d2c.backend.dto.FoodItemResponse
import com.d2c.backend.dto.FoodItemUpsertRequest
import com.d2c.backend.service.MenuService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.*

@RestController
@RequestMapping("/menu")
@Tag(name = "Menu", description = "Quản lý thực đơn đồ uống & bánh")
class MenuController(
    private val menuService: MenuService
) {

    @GetMapping
    @Operation(summary = "Lấy danh sách món (lọc theo category và từ khóa q)")
    fun getMenu(
        @RequestParam(required = false) category: String?,
        @RequestParam(required = false) q: String?
    ): List<FoodItemResponse> {
        return menuService.getMenu(category, q)
    }

    @GetMapping("/categories")
    @Operation(summary = "Lấy danh sách danh mục món")
    fun getCategories(): List<String> {
        return menuService.getCategories()
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "(Barista) Thêm món mới")
    fun createMenuItem(@Valid @RequestBody request: FoodItemUpsertRequest): FoodItemResponse {
        return menuService.createMenuItem(request)
    }

    @PutMapping("/{id}")
    @Operation(summary = "(Barista) Cập nhật thông tin và size/topping của món")
    fun updateMenuItem(
        @PathVariable id: String,
        @Valid @RequestBody request: FoodItemUpsertRequest
    ): FoodItemResponse {
        return menuService.updateMenuItem(id, request)
    }

    @PatchMapping("/{id}/availability")
    @Operation(summary = "(Barista) Bật/tắt trạng thái còn hàng của món")
    fun updateAvailability(
        @PathVariable id: String,
        @RequestBody request: AvailabilityRequest
    ): FoodItemResponse {
        return menuService.updateAvailability(id, request.isAvailable)
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "(Barista) Xóa món khỏi thực đơn")
    fun deleteMenuItem(@PathVariable id: String) {
        menuService.deleteMenuItem(id)
    }
}

