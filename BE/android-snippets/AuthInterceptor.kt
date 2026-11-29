package com.example.drinkapp.network

import okhttp3.Interceptor
import okhttp3.Response

/**
 * Interceptor tự động gắn header "Authorization: Bearer <token>" vào mọi request nếu đã đăng nhập.
 * Copy vào package network của app Android.
 */
class AuthInterceptor(
    private val tokenProvider: () -> String?
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val token = tokenProvider()?.takeIf { it.isNotBlank() }

        val request = if (token != null) {
            original.newBuilder()
                .header("Authorization", "Bearer $token")
                .build()
        } else {
            original
        }
        return chain.proceed(request)
    }
}

