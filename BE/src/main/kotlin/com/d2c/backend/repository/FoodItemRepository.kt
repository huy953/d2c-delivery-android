package com.d2c.backend.repository

import com.d2c.backend.entity.FoodItemEntity
import org.springframework.data.jpa.repository.JpaRepository

interface FoodItemRepository : JpaRepository<FoodItemEntity, String> {
    fun findByCategoryIgnoreCase(category: String): List<FoodItemEntity>
}

