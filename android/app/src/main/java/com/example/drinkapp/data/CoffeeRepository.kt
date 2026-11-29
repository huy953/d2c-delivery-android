package com.example.drinkapp.data

import android.content.Context
import com.example.drinkapp.model.DiscountType
import com.example.drinkapp.model.OrderStatus
import com.example.drinkapp.model.Voucher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import java.io.IOException

class ApiException(
    val errorCode: String,
    override val message: String,
    val httpStatus: Int
) : Exception(message)

/**
 * Tầng Repository gọi ApiService, mọi hàm đều trả Result<T>,
 * tự động bắt lỗi mạng và đọc message tiếng Việt từ JSON lỗi {"error","message"} của BE.
 */
class CoffeeRepository(
    val tokenStore: TokenStore,
    private val apiService: ApiService = RetrofitClient.createApiService(tokenStore)
) {
    constructor(context: Context) : this(TokenStore(context))

    suspend fun health(): Result<Map<String, String>> = safeApiCall {
        apiService.health()
    }

    // --- Auth ---
    suspend fun register(
        username: String,
        password: String,
        fullName: String,
        phone: String = "",
        address: String = ""
    ): Result<AuthResponse> = safeApiCall {
        val resp = apiService.register(
            RegisterRequest(
                username = username,
                password = password,
                fullName = fullName,
                phone = phone,
                address = address
            )
        )
        tokenStore.saveSession(resp)
        resp
    }

    suspend fun login(username: String, password: String): Result<AuthResponse> = safeApiCall {
        val resp = apiService.login(LoginRequest(username = username, password = password))
        tokenStore.saveSession(resp)
        resp
    }

    fun logout() {
        tokenStore.clear()
    }

    // --- Store ---
    suspend fun getStoreStatus(): Result<StoreStatusResponse> = safeApiCall {
        apiService.getStoreStatus()
    }

    suspend fun updateStoreStatus(status: String): Result<StoreStatusResponse> = safeApiCall {
        apiService.updateStoreStatus(UpdateStoreStatusRequest(status = status))
    }

    // --- Menu ---
    suspend fun getMenu(category: String? = null, q: String? = null): Result<List<FoodItemDto>> = safeApiCall {
        apiService.getMenu(category = category, q = q)
    }

    suspend fun getCategories(): Result<List<String>> = safeApiCall {
        apiService.getCategories()
    }

    suspend fun createMenuItem(request: FoodItemUpsertRequest): Result<FoodItemDto> = safeApiCall {
        apiService.createMenuItem(request)
    }

    suspend fun updateMenuItem(id: String, request: FoodItemUpsertRequest): Result<FoodItemDto> = safeApiCall {
        apiService.updateMenuItem(id = id, request = request)
    }

    suspend fun updateAvailability(id: String, isAvailable: Boolean): Result<FoodItemDto> = safeApiCall {
        apiService.updateAvailability(id = id, request = AvailabilityRequest(isAvailable = isAvailable))
    }

    suspend fun deleteMenuItem(id: String): Result<Unit> = safeApiCall {
        val response = apiService.deleteMenuItem(id)
        if (!response.isSuccessful) {
            throw HttpException(response)
        }
    }

    // --- Voucher ---
    suspend fun getVouchers(): Result<List<Voucher>> = safeApiCall {
        apiService.getVouchers()
    }

    suspend fun validateVoucher(code: String, subTotal: Int): Result<VoucherValidateResponse> = safeApiCall {
        apiService.validateVoucher(VoucherValidateRequest(code = code, subTotal = subTotal))
    }

    suspend fun createVoucher(
        code: String,
        description: String,
        discountType: DiscountType,
        discountValue: Int,
        minSubTotal: Int,
        maxDiscount: Int,
        maxUsage: Int,
        expiryDate: String = "31/12/2026"
    ): Result<Voucher> = safeApiCall {
        apiService.createVoucher(
            CreateVoucherRequest(
                code = code,
                description = description,
                discountType = discountType,
                discountValue = discountValue,
                minSubTotal = minSubTotal,
                maxDiscount = maxDiscount,
                maxUsage = maxUsage,
                expiryDate = expiryDate
            )
        )
    }

    // --- Shipping ---
    suspend fun quoteShipping(
        deliveryAddress: String,
        lat: Double? = null,
        lng: Double? = null
    ): Result<ShippingQuoteResponse> = safeApiCall {
        apiService.quoteShipping(
            ShippingQuoteRequest(
                deliveryAddress = deliveryAddress,
                lat = lat,
                lng = lng
            )
        )
    }

    // --- Orders ---
    suspend fun createOrder(request: CreateOrderRequest): Result<OrderResponse> = safeApiCall {
        apiService.createOrder(request)
    }

    suspend fun getOrders(status: OrderStatus? = null): Result<List<OrderResponse>> = safeApiCall {
        apiService.getOrders(status = status?.name)
    }

    suspend fun getOrderDetail(orderId: String): Result<OrderResponse> = safeApiCall {
        apiService.getOrderDetail(orderId)
    }

    suspend fun updateOrderStatus(
        orderId: String,
        status: OrderStatus,
        cancelReason: String? = null
    ): Result<OrderResponse> = safeApiCall {
        apiService.updateOrderStatus(
            orderId = orderId,
            request = UpdateOrderStatusRequest(status = status, cancelReason = cancelReason)
        )
    }

    suspend fun cancelOrder(orderId: String, reason: String): Result<OrderResponse> = safeApiCall {
        apiService.cancelOrder(orderId = orderId, request = CancelOrderRequest(reason = reason))
    }

    suspend fun callShipper(orderId: String): Result<OrderResponse> = safeApiCall {
        apiService.callShipper(orderId)
    }

    suspend fun rateOrder(orderId: String, stars: Int, comment: String? = null): Result<OrderResponse> = safeApiCall {
        apiService.rateOrder(
            orderId = orderId,
            request = RatingRequest(stars = stars, comment = comment)
        )
    }

    suspend fun reorder(orderId: String): Result<ReorderResponse> = safeApiCall {
        apiService.reorder(orderId)
    }

    private suspend fun <T> safeApiCall(block: suspend () -> T): Result<T> = withContext(Dispatchers.IO) {
        try {
            Result.success(block())
        } catch (ex: HttpException) {
            val statusCode = ex.code()
            val errorRaw = try {
                ex.response()?.errorBody()?.string()
            } catch (_: Exception) {
                null
            }
            val parsedError = if (!errorRaw.isNullOrBlank()) {
                try {
                    RetrofitClient.gson.fromJson(errorRaw, ApiErrorResponse::class.java)
                } catch (_: Exception) {
                    null
                }
            } else {
                null
            }
            val code = parsedError?.error?.takeIf { it.isNotBlank() } ?: "HTTP_$statusCode"
            val msg = parsedError?.message?.takeIf { it.isNotBlank() } ?: "Lỗi từ máy chủ (HTTP $statusCode)"
            Result.failure(ApiException(errorCode = code, message = msg, httpStatus = statusCode))
        } catch (ex: IOException) {
            Result.failure(
                ApiException(
                    errorCode = "NETWORK_ERROR",
                    message = "Không thể kết nối tới máy chủ. Vui lòng kiểm tra kết nối mạng.",
                    httpStatus = 0
                )
            )
        } catch (ex: Exception) {
            Result.failure(
                ApiException(
                    errorCode = "UNKNOWN_ERROR",
                    message = ex.message ?: "Đã xảy ra lỗi không xác định",
                    httpStatus = -1
                )
            )
        }
    }
}

