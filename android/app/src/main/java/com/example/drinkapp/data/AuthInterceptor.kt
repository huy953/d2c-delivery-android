package com.example.drinkapp.data

import okhttp3.Interceptor
import okhttp3.Response

/**
 * Interceptor tự động đính kèm header "Authorization: Bearer <token>" từ TokenStore.
 */
class AuthInterceptor(
    private val tokenStore: TokenStore
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val token = tokenStore.getToken()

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

