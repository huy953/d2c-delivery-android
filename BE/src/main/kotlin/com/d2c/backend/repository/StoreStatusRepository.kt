package com.d2c.backend.repository

import com.d2c.backend.entity.StoreStatusEntity
import org.springframework.data.jpa.repository.JpaRepository

interface StoreStatusRepository : JpaRepository<StoreStatusEntity, Long>

