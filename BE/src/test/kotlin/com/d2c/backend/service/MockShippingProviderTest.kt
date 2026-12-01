package com.d2c.backend.service

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.mockito.Mockito

class MockShippingProviderTest {

    private val simulator = Mockito.mock(MockShippingSimulator::class.java)
    // Tọa độ Chợ Bến Thành (Quận 1) làm điểm quán
    private val provider = MockShippingProvider(simulator, storeLat = 10.7725, storeLng = 106.6980)

    @Test
    fun `haversine tu Ben Thanh den Landmark 81 khoang 3 den 6 km va phi lam tron boi so 1000`() {
        // Landmark 81 (Bình Thạnh)
        val quote = provider.quote(
            pickupAddress = "Chợ Bến Thành, Q1",
            dropoffAddress = "Landmark 81, Bình Thạnh",
            dropoffLat = 10.7950,
            dropoffLng = 106.7218
        )

        assertTrue(quote.distanceKm in 3.0..6.0, "Khoảng cách thực tế là ${quote.distanceKm} km")
        assertTrue(quote.fee >= 15000)
        assertEquals(0, quote.fee % 1000)
    }

    @Test
    fun `khong co toa do thi giu cach tinh cu theo hash dia chi`() {
        val quote = provider.quote(
            pickupAddress = "Crescent Mall, 101 Tôn Dật Tiên, Tân Phú, Quận 7, TP.HCM",
            dropoffAddress = "789 Nguyễn Đình Chiểu, Q3",
            dropoffLat = null,
            dropoffLng = null
        )

        assertTrue(quote.distanceKm in 1.0..10.0)
        assertEquals(maxOf(15000, quote.distanceKm.toInt() * 5000), quote.fee)
    }
}

