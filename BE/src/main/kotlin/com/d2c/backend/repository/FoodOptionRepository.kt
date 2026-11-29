package com.d2c.backend.repository

import com.d2c.backend.entity.FoodOptionEntity
import org.springframework.data.jpa.repository.JpaRepository

interface FoodOptionRepository : JpaRepository<FoodOptionEntity, Long>

