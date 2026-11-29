package com.d2c.backend

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.runApplication
import org.springframework.scheduling.annotation.EnableAsync

@SpringBootApplication
@EnableAsync
class D2cBackendApplication

fun main(args: Array<String>) {
    runApplication<D2cBackendApplication>(*args)
}

