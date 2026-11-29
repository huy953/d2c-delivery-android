package com.d2c.backend.config

import com.d2c.backend.exception.ErrorResponse
import com.fasterxml.jackson.databind.ObjectMapper
import jakarta.servlet.http.HttpServletResponse
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpMethod
import org.springframework.http.MediaType
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter
import org.springframework.web.cors.CorsConfiguration
import org.springframework.web.cors.CorsConfigurationSource
import org.springframework.web.cors.UrlBasedCorsConfigurationSource

@Configuration
@EnableWebSecurity
class SecurityConfig(
    private val jwtFilter: JwtFilter,
    private val objectMapper: ObjectMapper
) {

    @Bean
    fun securityFilterChain(http: HttpSecurity): SecurityFilterChain {
        http
            // Tắt CSRF vì REST API dùng JWT stateless qua header Authorization
            .csrf { it.disable() }
            .cors { }
            .sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.STATELESS) }
            // Cho phép H2 Console hiển thị trong iframe cùng origin
            .headers { headers ->
                headers.frameOptions { it.sameOrigin() }
            }
            // Chuẩn hóa lỗi 401 và 403 theo format JSON chung {"error": "...", "message": "..."}
            .exceptionHandling { ex ->
                ex.authenticationEntryPoint { _, response, _ ->
                    writeErrorResponse(
                        response,
                        HttpServletResponse.SC_UNAUTHORIZED,
                        "UNAUTHORIZED",
                        "Vui lòng đăng nhập hoặc token không hợp lệ"
                    )
                }
                ex.accessDeniedHandler { _, response, _ ->
                    writeErrorResponse(
                        response,
                        HttpServletResponse.SC_FORBIDDEN,
                        "FORBIDDEN",
                        "Bạn không có quyền thực hiện thao tác này"
                    )
                }
            }
            .authorizeHttpRequests { auth ->
                auth
                    // Các endpoint công khai không cần token
                    .requestMatchers(
                        "/auth/**",
                        "/health",
                        "/swagger-ui/**",
                        "/swagger-ui.html",
                        "/v3/api-docs/**",
                        "/h2-console/**"
                    ).permitAll()
                    .requestMatchers(HttpMethod.GET, "/menu/**", "/store/status").permitAll()
                    .requestMatchers(HttpMethod.POST, "/webhooks/**").permitAll()

                    // Các endpoint chỉ dành cho BARISTA (theo BE/README.md)
                    .requestMatchers(HttpMethod.PUT, "/store/status").hasRole("BARISTA")
                    .requestMatchers(HttpMethod.POST, "/menu", "/vouchers").hasRole("BARISTA")
                    .requestMatchers(HttpMethod.PUT, "/menu/**").hasRole("BARISTA")
                    .requestMatchers(HttpMethod.PATCH, "/menu/**").hasRole("BARISTA")
                    .requestMatchers(HttpMethod.DELETE, "/menu/**").hasRole("BARISTA")
                    .requestMatchers(HttpMethod.PATCH, "/orders/*/status").hasRole("BARISTA")
                    .requestMatchers(HttpMethod.POST, "/orders/*/call-shipper").hasRole("BARISTA")

                    // Chỉ khách hàng (ROLE_USER) được đặt đơn và tự hủy đơn
                    .requestMatchers(HttpMethod.POST, "/orders", "/orders/*/cancel").hasRole("USER")

                    // Các API còn lại yêu cầu đã đăng nhập (USER hoặc BARISTA)
                    .anyRequest().authenticated()
            }
            // Chạy JwtFilter trước filter xác thực mặc định của Spring Security
            .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter::class.java)

        return http.build()
    }

    private fun writeErrorResponse(
        response: HttpServletResponse,
        status: Int,
        errorCode: String,
        message: String
    ) {
        response.status = status
        response.contentType = MediaType.APPLICATION_JSON_VALUE
        response.characterEncoding = "UTF-8"
        response.writer.write(objectMapper.writeValueAsString(ErrorResponse(errorCode, message)))
    }

    @Bean
    fun corsConfigurationSource(): CorsConfigurationSource {
        val config = CorsConfiguration().apply {
            allowedOriginPatterns = listOf("*")
            allowedMethods = listOf("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
            allowedHeaders = listOf("*")
        }
        val source = UrlBasedCorsConfigurationSource()
        source.registerCorsConfiguration("/**", config)
        return source
    }

    @Bean
    fun passwordEncoder(): PasswordEncoder = BCryptPasswordEncoder()
}
