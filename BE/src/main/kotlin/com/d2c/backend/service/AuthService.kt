package com.d2c.backend.service

import com.d2c.backend.dto.AuthResponse
import com.d2c.backend.dto.LoginRequest
import com.d2c.backend.dto.RegisterRequest
import com.d2c.backend.entity.UserEntity
import com.d2c.backend.entity.UserRole
import com.d2c.backend.exception.AppException
import com.d2c.backend.repository.UserRepository
import org.springframework.http.HttpStatus
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class AuthService(
    private val userRepository: UserRepository,
    private val passwordEncoder: PasswordEncoder,
    private val jwtService: JwtService
) {

    @Transactional
    fun register(request: RegisterRequest): AuthResponse {
        val cleanUsername = request.username.trim()
        if (userRepository.existsByUsername(cleanUsername)) {
            throw AppException(
                status = HttpStatus.CONFLICT,
                errorCode = "USERNAME_EXISTS",
                message = "Tên đăng nhập đã tồn tại"
            )
        }

        val user = UserEntity(
            username = cleanUsername,
            passwordHash = passwordEncoder.encode(request.password),
            fullName = request.fullName.trim(),
            phone = request.phone.trim(),
            address = request.address.trim(),
            role = UserRole.USER // Đăng ký công khai luôn tạo vai trò Khách hàng (USER)
        )
        val saved = userRepository.save(user)
        return toAuthResponse(saved)
    }

    fun login(request: LoginRequest): AuthResponse {
        val user = userRepository.findByUsername(request.username.trim())
            ?: throw AppException(
                status = HttpStatus.UNAUTHORIZED,
                errorCode = "INVALID_CREDENTIALS",
                message = "Sai tên đăng nhập hoặc mật khẩu"
            )

        if (!passwordEncoder.matches(request.password, user.passwordHash)) {
            throw AppException(
                status = HttpStatus.UNAUTHORIZED,
                errorCode = "INVALID_CREDENTIALS",
                message = "Sai tên đăng nhập hoặc mật khẩu"
            )
        }

        return toAuthResponse(user)
    }

    private fun toAuthResponse(user: UserEntity): AuthResponse = AuthResponse(
        accessToken = jwtService.generateToken(user),
        role = user.role,
        fullName = user.fullName,
        phone = user.phone,
        address = user.address
    )
}

