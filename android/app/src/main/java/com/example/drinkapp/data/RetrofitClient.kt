package com.example.drinkapp.data

import com.example.drinkapp.BuildConfig
import com.example.drinkapp.model.DiscountType
import com.example.drinkapp.model.OrderStatus
import com.example.drinkapp.model.ShippingStatus
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonDeserializer
import com.google.gson.JsonPrimitive
import com.google.gson.JsonSerializer
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object RetrofitClient {

    /**
     * Cấu hình Gson đọc/ghi chính xác các enum OrderStatus, ShippingStatus, DiscountType
     * từ chuỗi tên enum của BE ("NEW", "PREPARING", "PENDING", "PERCENT"...).
     */
    val gson: Gson = GsonBuilder()
        .registerEnumAdapter(OrderStatus.entries, OrderStatus.NEW)
        .registerEnumAdapter(ShippingStatus.entries, ShippingStatus.PENDING)
        .registerEnumAdapter(DiscountType.entries, DiscountType.FIXED_AMOUNT)
        .create()

    fun createApiService(tokenStore: TokenStore): ApiService {
        val logging = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) {
                HttpLoggingInterceptor.Level.BODY
            } else {
                HttpLoggingInterceptor.Level.NONE
            }
        }

        val okHttpClient = OkHttpClient.Builder()
            .addInterceptor(AuthInterceptor(tokenStore))
            .addInterceptor(logging)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()

        return Retrofit.Builder()
            .baseUrl(BuildConfig.BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(ApiService::class.java)
    }

    private inline fun <reified E : Enum<E>> GsonBuilder.registerEnumAdapter(
        entries: List<E>,
        fallback: E
    ): GsonBuilder {
        registerTypeAdapter(
            E::class.java,
            JsonDeserializer { json, _, _ ->
                val raw = json?.asString?.trim()
                entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: fallback
            }
        )
        registerTypeAdapter(
            E::class.java,
            JsonSerializer<E> { src, _, _ -> JsonPrimitive(src.name) }
        )
        return this
    }
}

