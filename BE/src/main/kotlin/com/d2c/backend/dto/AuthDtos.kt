package com.d2c.backend.dto

import com.d2c.backend.entity.UserRole
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class RegisterRequest(
    @field:NotBlank(message = "Tên đăng nhập không được để trống")
    @field:Size(min = 3, max = 50, message = "Tên đăng nhập phải từ 3 đến 50 ký tự")
    val username: String,

    @field:NotBlank(message = "Mật khẩu không được để trống")
    @field:Size(min = 6, message = "Mật khẩu phải có ít nhất 6 ký tự")
    val password: String,

    @field:NotBlank(message = "Họ tên không được để trống")
    val fullName: String,

    val phone: String = "",
    val address: String = ""
)

data class LoginRequest(
    @field:NotBlank(message = "Tên đăng nhập không được để trống")
    val username: String,

    @field:NotBlank(message = "Mật khẩu không được để trống")
    val password: String
)

data class AuthResponse(
    val accessToken: String,
    val role: UserRole,
    val fullName: String,
    val phone: String,
    val address: String
)

