package com.d2c.backend.config

import io.swagger.v3.oas.models.OpenAPI
import io.swagger.v3.oas.models.info.Info
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class OpenApiConfig {

    @Bean
    fun customOpenAPI(): OpenAPI {
        return OpenAPI()
            .info(
                Info()
                    .title("D2C F&B Coffee Shop API")
                    .version("1.0.0")
                    .description("Backend API cho nền tảng đặt món & điều phối giao hàng tự động (USER & BARISTA)")
            )
    }
}

