package com.d2c.backend.controller

import com.d2c.backend.dto.HealthResponse
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@Tag(name = "Health", description = "Kiểm tra trạng thái hoạt động của server")
class HealthController {

    @GetMapping("/health")
    @Operation(summary = "Kiểm tra server đang chạy")
    fun health(): HealthResponse = HealthResponse(status = "ok")
}

