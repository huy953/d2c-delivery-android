package com.d2c.backend.exception

import org.springframework.http.HttpStatus

class AppException(
    val status: HttpStatus,
    val errorCode: String,
    override val message: String
) : RuntimeException(message)

