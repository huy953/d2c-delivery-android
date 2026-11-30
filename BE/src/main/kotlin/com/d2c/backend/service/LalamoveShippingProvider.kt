package com.d2c.backend.service

import com.d2c.backend.entity.OrderEntity
import com.d2c.backend.exception.AppException
import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Profile
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.client.SimpleClientHttpRequestFactory
import org.springframework.stereotype.Service
import org.springframework.web.client.RestClient
import java.nio.charset.StandardCharsets
import java.time.Duration
import java.time.LocalDateTime
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

private data class CachedQuotation(
    val quotationId: String,
    val pickupStopId: String,
    val dropoffStopId: String,
    val expiresAt: LocalDateTime
)

@Service
@Profile("lalamove")
class LalamoveShippingProvider(
    private val objectMapper: ObjectMapper,
    @Value("\${lalamove.base-url}") private val baseUrl: String,
    @Value("\${lalamove.market}") private val market: String,
    @Value("\${lalamove.api-key}") private val apiKey: String,
    @Value("\${lalamove.api-secret}") private val apiSecret: String,
    @Value("\${store.address}") private val storeAddress: String,
    @Value("\${store.phone}") private val storePhone: String,
    @Value("\${store.lat}") private val storeLat: Double,
    @Value("\${store.lng}") private val storeLng: Double
) : ShippingProvider {

    private val logger = LoggerFactory.getLogger(LalamoveShippingProvider::class.java)
    private val quotationCache = ConcurrentHashMap<String, CachedQuotation>()

    private val restClient: RestClient by lazy {
        val factory = SimpleClientHttpRequestFactory().apply {
            setConnectTimeout(Duration.ofSeconds(10))
            setReadTimeout(Duration.ofSeconds(10))
        }
        RestClient.builder()
            .baseUrl(baseUrl)
            .requestFactory(factory)
            .build()
    }

    override fun quote(
        pickupAddress: String,
        dropoffAddress: String,
        dropoffLat: Double?,
        dropoffLng: Double?
    ): ShippingQuote {
        val (targetLat, targetLng) = resolveDropoffCoordinates(dropoffAddress, dropoffLat, dropoffLng)
        val payload = mapOf(
            "data" to mapOf(
                "serviceType" to "MOTORCYCLE",
                "language" to "vi_VN",
                "stops" to listOf(
                    mapOf(
                        "coordinates" to mapOf("lat" to storeLat.toString(), "lng" to storeLng.toString()),
                        "address" to pickupAddress
                    ),
                    mapOf(
                        "coordinates" to mapOf("lat" to targetLat.toString(), "lng" to targetLng.toString()),
                        "address" to dropoffAddress
                    )
                )
            )
        )

        val responseJson = executeSignedPost("/v3/quotations", payload)
        val data = responseJson.path("data")
        val quotationId = data.path("quotationId").asText()
        val totalStr = data.path("priceBreakdown").path("total").asText("15000")
        val fee = totalStr.toDoubleOrNull()?.toInt() ?: 15000
        val distanceMeters = data.path("distance").path("value").asInt(1000)
        val distanceKm = maxOf(0.1, Math.round((distanceMeters / 1000.0) * 10.0) / 10.0)

        val stops = data.path("stops")
        if (stops.isArray && stops.size() >= 2) {
            val pickupStopId = stops[0].path("stopId").asText()
            val dropoffStopId = stops[1].path("stopId").asText()
            quotationCache[quotationId] = CachedQuotation(
                quotationId = quotationId,
                pickupStopId = pickupStopId,
                dropoffStopId = dropoffStopId,
                expiresAt = LocalDateTime.now().plusMinutes(5)
            )
        }

        return ShippingQuote(
            fee = fee,
            distanceKm = distanceKm,
            provider = "Lalamove",
            quotationId = quotationId
        )
    }

    override fun createDelivery(order: OrderEntity, quotationId: String?): String {
        val now = LocalDateTime.now()
        var cached = quotationId?.let { quotationCache[it] }?.takeIf { it.expiresAt.isAfter(now) }

        // Nếu quotationId không có hoặc đã hết hạn sau 5 phút thì tự động báo giá lại
        if (cached == null) {
            val freshQuote = quote(storeAddress, order.deliveryAddress, null, null)
            cached = freshQuote.quotationId?.let { quotationCache[it] }
                ?: throw AppException(
                    status = HttpStatus.BAD_GATEWAY,
                    errorCode = "SHIPPING_PROVIDER_ERROR",
                    message = "Không thể lấy quotationId hợp lệ từ Lalamove"
                )
        }

        val payload = mapOf(
            "data" to mapOf(
                "quotationId" to cached.quotationId,
                "sender" to mapOf(
                    "stopId" to cached.pickupStopId,
                    "name" to "Coffee Shop",
                    "phone" to normalizeVnPhone(storePhone)
                ),
                "recipients" to listOf(
                    mapOf(
                        "stopId" to cached.dropoffStopId,
                        "name" to order.customerName,
                        "phone" to normalizeVnPhone(order.customerPhone),
                        "remarks" to "Đơn ${order.orderId}"
                    )
                ),
                "isPODEnabled" to false
            )
        )

        val responseJson = executeSignedPost("/v3/orders", payload)
        val externalOrderId = responseJson.path("data").path("orderId").asText()
        if (externalOrderId.isBlank()) {
            throw AppException(
                status = HttpStatus.BAD_GATEWAY,
                errorCode = "SHIPPING_PROVIDER_ERROR",
                message = "Lalamove không trả về mã đơn vận chuyển"
            )
        }
        return externalOrderId
    }

    private fun executeSignedPost(path: String, payload: Any): JsonNode {
        if (apiKey.isBlank() || apiSecret.isBlank()) {
            throw AppException(
                status = HttpStatus.BAD_GATEWAY,
                errorCode = "SHIPPING_PROVIDER_ERROR",
                message = "Chưa cấu hình biến môi trường LALAMOVE_API_KEY hoặc LALAMOVE_API_SECRET"
            )
        }

        val bodyJson = objectMapper.writeValueAsString(payload)
        val timestamp = System.currentTimeMillis().toString()
        val signature = signRequest(timestamp, "POST", path, bodyJson)
        val authHeader = "hmac $apiKey:$timestamp:$signature"

        return try {
            val rawResponse = restClient.post()
                .uri(path)
                .header("Authorization", authHeader)
                .header("Market", market)
                .header("Request-ID", UUID.randomUUID().toString())
                .contentType(MediaType.APPLICATION_JSON)
                .body(bodyJson)
                .retrieve()
                .body(String::class.java)
                ?: throw RuntimeException("Empty response body")

            objectMapper.readTree(rawResponse)
        } catch (ex: AppException) {
            throw ex
        } catch (ex: Exception) {
            logger.error("Lỗi gọi Lalamove {}: {}", path, ex.message)
            throw AppException(
                status = HttpStatus.BAD_GATEWAY,
                errorCode = "SHIPPING_PROVIDER_ERROR",
                message = "Lỗi kết nối đối tác giao hàng Lalamove, vui lòng thử lại sau"
            )
        }
    }

    /**
     * Ký request theo chuẩn Lalamove API v3:
     * rawSignature = "{timestamp}\r\n{METHOD}\r\n{path}\r\n\r\n{body}" -> HMAC-SHA256 lowercase hex.
     */
    private fun signRequest(timestamp: String, method: String, path: String, body: String): String {
        val rawSignature = "$timestamp\r\n$method\r\n$path\r\n\r\n$body"
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(apiSecret.toByteArray(StandardCharsets.UTF_8), "HmacSHA256"))
        val digest = mac.doFinal(rawSignature.toByteArray(StandardCharsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    /**
     * Bảng tọa độ mẫu cho các quận test ở TP.HCM khi FE chưa gửi lat/lng từ Google Maps.
     * Nếu không có lat/lng và không khớp bảng mẫu thì báo lỗi LOCATION_NOT_FOUND rõ ràng.
     */
    private fun resolveDropoffCoordinates(
        address: String,
        lat: Double?,
        lng: Double?
    ): Pair<Double, Double> {
        if (lat != null && lng != null) return lat to lng
        val lower = address.lowercase()
        return when {
            lower.contains("quận 1") || lower.contains("q1") || lower.contains("q.1") -> 10.7756 to 106.7019
            lower.contains("quận 3") || lower.contains("q3") || lower.contains("q.3") -> 10.7844 to 106.6844
            lower.contains("quận 7") || lower.contains("q7") || lower.contains("q.7") -> 10.7340 to 106.7218
            else -> throw AppException(
                status = HttpStatus.BAD_REQUEST,
                errorCode = "LOCATION_NOT_FOUND",
                message = "Không xác định được vị trí giao hàng"
            )
        }
    }

    private fun normalizeVnPhone(phone: String): String {
        val digits = phone.trim().replace(" ", "").replace(".", "")
        return when {
            digits.startsWith("+") -> digits
            digits.startsWith("0") -> "+84" + digits.substring(1)
            else -> "+84$digits"
        }
    }
}

