package com.d2c.backend.service

import com.d2c.backend.dto.FoodItemResponse
import com.d2c.backend.dto.FoodItemUpsertRequest
import com.d2c.backend.dto.FoodOptionDto
import com.d2c.backend.entity.FoodItemEntity
import com.d2c.backend.entity.FoodOptionEntity
import com.d2c.backend.entity.OptionType
import com.d2c.backend.exception.AppException
import com.d2c.backend.repository.FoodItemRepository
import org.springframework.http.HttpStatus
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Service
class MenuService(
    private val foodItemRepository: FoodItemRepository
) {

    @Transactional(readOnly = true)
    fun getMenu(category: String?, q: String?): List<FoodItemResponse> {
        val isBarista = isCurrentUserBarista()
        val cleanCategory = category?.trim()?.takeIf { it.isNotEmpty() }
        val cleanQuery = q?.trim()?.takeIf { it.isNotEmpty() }

        return foodItemRepository.findAll()
            .asSequence()
            // Khách hàng chỉ thấy món còn bán (isAvailable=true); Barista thấy toàn bộ
            .filter { isBarista || it.isAvailable }
            .filter { cleanCategory == null || it.category.equals(cleanCategory, ignoreCase = true) }
            .filter {
                cleanQuery == null ||
                    it.name.contains(cleanQuery, ignoreCase = true) ||
                    it.description.contains(cleanQuery, ignoreCase = true)
            }
            .map { toResponse(it) }
            .toList()
    }

    @Transactional(readOnly = true)
    fun getCategories(): List<String> {
        val isBarista = isCurrentUserBarista()
        return foodItemRepository.findAll()
            .asSequence()
            .filter { isBarista || it.isAvailable }
            .map { it.category }
            .distinct()
            .toList()
    }

    @Transactional
    fun createMenuItem(request: FoodItemUpsertRequest): FoodItemResponse {
        val newId = UUID.randomUUID().toString().substring(0, 8)
        val item = FoodItemEntity(
            id = newId,
            category = request.category.trim(),
            name = request.name.trim(),
            description = request.description.trim(),
            basePrice = request.basePrice,
            imageUrl = request.imageUrl?.trim()?.takeIf { it.isNotEmpty() },
            isAvailable = request.isAvailable
        )
        applyOptions(item, request)
        return toResponse(foodItemRepository.save(item))
    }

    @Transactional
    fun updateMenuItem(id: String, request: FoodItemUpsertRequest): FoodItemResponse {
        val item = findByIdOrThrow(id)
        item.category = request.category.trim()
        item.name = request.name.trim()
        item.description = request.description.trim()
        item.basePrice = request.basePrice
        item.imageUrl = request.imageUrl?.trim()?.takeIf { it.isNotEmpty() }
        item.isAvailable = request.isAvailable

        // Xóa option cũ (orphanRemoval=true) rồi gán danh sách mới
        item.options.clear()
        applyOptions(item, request)
        return toResponse(foodItemRepository.save(item))
    }

    @Transactional
    fun updateAvailability(id: String, isAvailable: Boolean): FoodItemResponse {
        val item = findByIdOrThrow(id)
        item.isAvailable = isAvailable
        return toResponse(foodItemRepository.save(item))
    }

    @Transactional
    fun deleteMenuItem(id: String) {
        val item = findByIdOrThrow(id)
        foodItemRepository.delete(item)
    }

    private fun findByIdOrThrow(id: String): FoodItemEntity {
        return foodItemRepository.findById(id).orElseThrow {
            AppException(
                status = HttpStatus.NOT_FOUND,
                errorCode = "FOOD_NOT_FOUND",
                message = "Không tìm thấy món có mã $id"
            )
        }
    }

    private fun applyOptions(item: FoodItemEntity, request: FoodItemUpsertRequest) {
        request.sizes.forEach { size ->
            item.addOption(
                FoodOptionEntity(
                    foodItem = item,
                    optionType = OptionType.SIZE,
                    code = size.id.trim(),
                    name = size.name.trim(),
                    extraPrice = size.extraPrice
                )
            )
        }
        request.toppings.forEach { topping ->
            item.addOption(
                FoodOptionEntity(
                    foodItem = item,
                    optionType = OptionType.TOPPING,
                    code = topping.id.trim(),
                    name = topping.name.trim(),
                    extraPrice = topping.extraPrice
                )
            )
        }
    }

    private fun toResponse(entity: FoodItemEntity): FoodItemResponse {
        val sizes = entity.options
            .filter { it.optionType == OptionType.SIZE }
            .map { FoodOptionDto(id = it.code, name = it.name, extraPrice = it.extraPrice) }
        val toppings = entity.options
            .filter { it.optionType == OptionType.TOPPING }
            .map { FoodOptionDto(id = it.code, name = it.name, extraPrice = it.extraPrice) }

        return FoodItemResponse(
            id = entity.id,
            category = entity.category,
            name = entity.name,
            description = entity.description,
            basePrice = entity.basePrice,
            sizes = sizes,
            toppings = toppings,
            isAvailable = entity.isAvailable,
            imageUrl = entity.imageUrl
        )
    }

    private fun isCurrentUserBarista(): Boolean {
        val auth = SecurityContextHolder.getContext().authentication ?: return false
        return auth.authorities.any { it.authority == "ROLE_BARISTA" }
    }
}

