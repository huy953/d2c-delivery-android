package com.d2c.backend.dto

import jakarta.validation.Valid
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotBlank

data class FoodOptionDto(
    @field:NotBlank(message = "Mã tùy chọn không được để trống")
    val id: String,

    @field:NotBlank(message = "Tên tùy chọn không được để trống")
    val name: String,

    @field:Min(0, message = "Phụ phí phải >= 0")
    val extraPrice: Int = 0
)

data class FoodItemResponse(
    val id: String,
    val category: String,
    val name: String,
    val description: String,
    val basePrice: Int,
    val sizes: List<FoodOptionDto>,
    val toppings: List<FoodOptionDto>,
    val isAvailable: Boolean,
    val imageUrl: String?
)

data class FoodItemUpsertRequest(
    @field:NotBlank(message = "Danh mục không được để trống")
    val category: String,

    @field:NotBlank(message = "Tên món không được để trống")
    val name: String,

    val description: String = "",

    @field:Min(0, message = "Giá gốc phải >= 0")
    val basePrice: Int,

    @field:Valid
    val sizes: List<FoodOptionDto> = emptyList(),

    @field:Valid
    val toppings: List<FoodOptionDto> = emptyList(),

    val isAvailable: Boolean = true,
    val imageUrl: String? = null
)

data class AvailabilityRequest(
    val isAvailable: Boolean
)

