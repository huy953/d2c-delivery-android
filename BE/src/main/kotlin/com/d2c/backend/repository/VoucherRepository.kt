package com.d2c.backend.repository

import com.d2c.backend.entity.VoucherEntity
import org.springframework.data.jpa.repository.JpaRepository

interface VoucherRepository : JpaRepository<VoucherEntity, String>

