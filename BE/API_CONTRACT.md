# 📡 D2C F&B Backend — API Contract cho Android Frontend

Tài liệu hợp đồng API giữa **Android (Kotlin + Jetpack Compose)** và **Backend (Spring Boot 3)**.

---

## 🌐 Kết nối & Tài khoản Test

- **`BASE_URL` cho Android Emulator:** `http://10.0.2.2:8000/`
- **`BASE_URL` cho điện thoại thật (cùng Wi-Fi):** `http://<IP-LAN-máy-chính>:8000/`
- **Swagger UI:** `http://localhost:8000/swagger-ui.html`

| Vai trò | Username | Password | Ghi chú |
| :--- | :--- | :--- | :--- |
| **BARISTA** | `barista` | `123456` | Quản lý menu, trạng thái quán, duyệt đơn, gọi shipper |
| **USER** | `khach` | `123456` | Đặt món, xem đơn, hủy đơn, đánh giá, đặt lại |

- **Header xác thực:** Mọi API yêu cầu đăng nhập cần gửi:
  ```
  Authorization: Bearer <accessToken>
  ```

---

## ❌ Format lỗi thống nhất

Tất cả lỗi (400, 401, 403, 404, 409, 500) đều trả JSON:
```json
{
  "error": "MÃ_LỖI",
  "message": "Mô tả lỗi bằng tiếng Việt để hiển thị lên UI"
}
```

| HTTP | Mã lỗi (`error`) | Ý nghĩa |
| :--- | :--- | :--- |
| 400 | `VALIDATION_ERROR` | Thiếu trường bắt buộc hoặc sai định dạng |
| 400 | `INVALID_JSON` | JSON sai cú pháp hoặc sai tên Enum |
| 400 | `STORE_UNAVAILABLE` | Quán đang bận hoặc đã đóng cửa |
| 400 | `FOOD_UNAVAILABLE` / `SIZE_REQUIRED` / `INVALID_OPTION` | Món hết hàng / thiếu size / tùy chọn sai |
| 400 | `VOUCHER_EXPIRED` / `VOUCHER_MIN_SUBTOTAL` | Mã giảm giá hết hạn hoặc chưa đủ đơn tối thiểu |
| 400 | `INVALID_TRANSITION` / `CANCEL_REASON_REQUIRED` | Chuyển trạng thái đơn sai hoặc thiếu lý do hủy |
| 400 | `INVALID_SHIPPING_STATE` | Chưa đủ điều kiện gọi Shipper (`READY` + `PENDING`) |
| 400 | `ORDER_NOT_DELIVERED` | Chưa giao thành công nên chưa thể đánh giá |
| 401 | `UNAUTHORIZED` / `INVALID_CREDENTIALS` | Chưa đăng nhập, token hết hạn hoặc sai mật khẩu |
| 403 | `FORBIDDEN` | Không đúng quyền (`BARISTA`) hoặc xem/sửa đơn người khác |
| 404 | `FOOD_NOT_FOUND` / `VOUCHER_NOT_FOUND` / `ORDER_NOT_FOUND` | Không tìm thấy tài nguyên |
| 409 | `USERNAME_EXISTS` / `VOUCHER_EXISTS` / `VOUCHER_EXHAUSTED` / `ALREADY_RATED` | Trùng dữ liệu / hết lượt voucher / đã đánh giá |

---

## 1. Health & Auth

### `GET /health` *(Public)*
Response `200`:
```json
{"status": "ok"}
```

### `POST /auth/register` *(Public)*
Request:
```json
{
  "username": "minhanh",
  "password": "123456",
  "fullName": "Minh Anh",
  "phone": "0901234567",
  "address": "123 Lê Lợi, Q1"
}
```
Response `201`:
```json
{
  "accessToken": "eyJhbGciOiJIUzM4NCJ9...",
  "role": "USER",
  "fullName": "Minh Anh",
  "phone": "0901234567",
  "address": "123 Lê Lợi, Q1"
}
```

### `POST /auth/login` *(Public)*
Request:
```json
{"username": "khach", "password": "123456"}
```
Response `200`: giống `POST /auth/register` (`role` là `"USER"` hoặc `"BARISTA"`).

---

## 2. Trạng thái quán (Store)

### `GET /store/status` *(Public)*
Response `200`:
```json
{
  "status": "OPEN",
  "label": "Đang mở cửa",
  "busyUntil": null
}
```
`status`: `OPEN`, `BUSY_15`, `BUSY_30`, `BUSY_60`, `CLOSED`.

### `PUT /store/status` *(BARISTA)*
Request:
```json
{"status": "BUSY_15"}
```
Response `200`: giống `GET /store/status`.

---

## 3. Thực đơn (Menu)

### `GET /menu?category=&q=` *(Public; Khách chỉ thấy `isAvailable=true`, Barista thấy tất cả)*
Response `200`:
```json
[
  {
    "id": "1",
    "category": "Cà phê",
    "name": "Cappuccino Nóng",
    "description": "Cà phê Espresso đậm vị pha cùng sữa tươi đánh bọt dày mịn.",
    "basePrice": 45000,
    "sizes": [
      {"id": "s1", "name": "Size S (Nhỏ)", "extraPrice": 0},
      {"id": "s2", "name": "Size M (Vừa)", "extraPrice": 6000}
    ],
    "toppings": [
      {"id": "t1", "name": "Thêm 1 Shot Espresso", "extraPrice": 10000}
    ],
    "isAvailable": true,
    "imageUrl": null
  }
]
```

### `GET /menu/categories` *(Public)*
Response `200`: `["Cà phê", "Bánh ngọt"]`

### `POST /menu` *(BARISTA)*, `PUT /menu/{id}` *(BARISTA)*
Request:
```json
{
  "category": "Trà",
  "name": "Trà Đào Cam Sả",
  "description": "Thanh mát",
  "basePrice": 40000,
  "sizes": [{"id": "s1", "name": "Size M", "extraPrice": 0}],
  "toppings": [{"id": "t1", "name": "Đào miếng", "extraPrice": 8000}],
  "isAvailable": true,
  "imageUrl": null
}
```

### `PATCH /menu/{id}/availability` *(BARISTA)*
Request: `{"isAvailable": false}`

### `DELETE /menu/{id}` *(BARISTA)* → `204 No Content`

---

## 4. Mã giảm giá (Voucher)

### `GET /vouchers` *(Authenticated)*
Response `200`:
```json
[
  {
    "code": "COFFEE10",
    "description": "Giảm 10% tối đa 20.000đ tiền món cho đơn từ 80.000đ",
    "discountType": "PERCENT",
    "discountValue": 10,
    "minSubTotal": 80000,
    "maxDiscount": 20000,
    "remainingUsage": 50,
    "expiryDate": "31/12/2026"
  }
]
```

### `POST /vouchers/validate` *(Authenticated)*
Request: `{"code": "COFFEE10", "subTotal": 100000}`
Response `200`:
```json
{
  "valid": true,
  "discountAmount": 10000,
  "message": "Áp dụng mã giảm giá thành công"
}
```

### `POST /vouchers` *(BARISTA)*
Request:
```json
{
  "code": "HE2026",
  "description": "Giảm 15k",
  "discountType": "FIXED_AMOUNT",
  "discountValue": 15000,
  "minSubTotal": 70000,
  "maxDiscount": 0,
  "maxUsage": 100,
  "expiryDate": "31/12/2026"
}
```

---

## 5. Vận chuyển (Shipping)

### `POST /shipping/quote` *(Authenticated)*
Request:
```json
{"deliveryAddress": "789 Nguyễn Đình Chiểu, Q3"}
```
Response `200`:
```json
{
  "fee": 25000,
  "distanceKm": 5,
  "provider": "MockAhaMove"
}
```

---

## 6. Đơn hàng (Orders)

### `POST /orders` *(USER)*
> Server tự tính tiền món, giảm giá voucher và phí giao hàng từ địa chỉ giao.

Request:
```json
{
  "customerName": "Minh Anh",
  "customerPhone": "0901234567",
  "deliveryAddress": "789 Nguyễn Đình Chiểu, Q3",
  "voucherCode": "COFFEE10",
  "items": [
    {
      "foodId": "1",
      "sizeId": "s2",
      "toppingIds": ["t1"],
      "quantity": 2,
      "note": "Ít đá"
    }
  ]
}
```
Response `201`:
```json
{
  "orderId": "CF-101",
  "customerName": "Minh Anh",
  "customerPhone": "0901234567",
  "deliveryAddress": "789 Nguyễn Đình Chiểu, Q3",
  "orderTime": "2026-11-29T19:38:05.123",
  "status": "NEW",
  "items": [
    {
      "drinkName": "Cappuccino Nóng",
      "quantity": 2,
      "sizeAndToppings": "Size M (Vừa) • Thêm 1 Shot Espresso",
      "note": "Ít đá"
    }
  ],
  "totalPrice": 134800,
  "cancelReason": null,
  "shippingStatus": "PENDING",
  "driverName": null,
  "driverPhone": null,
  "driverPlate": null,
  "subTotal": 122000,
  "discountAmount": 12200,
  "shippingFee": 25000,
  "rating": null
}
```

### `GET /orders?status=` *(Authenticated)*
- `BARISTA`: xem toàn bộ đơn (mới nhất trước), lọc theo `status` nếu có.
- `USER`: chỉ xem đơn của mình.

### `GET /orders/{orderId}` *(Authenticated — dùng polling mỗi 3–5 giây)*
- `USER` chỉ xem được đơn của mình (`403` nếu không).

### `PATCH /orders/{orderId}/status` *(BARISTA)*
Request:
```json
{"status": "PREPARING", "cancelReason": null}
```
(Nếu `status = "CANCELLED"` thì `cancelReason` bắt buộc).

### `POST /orders/{orderId}/cancel` *(USER — chỉ khi đơn còn `NEW`)*
Request:
```json
{"reason": "Đặt nhầm món"}
```

### `POST /orders/{orderId}/call-shipper` *(BARISTA — chỉ khi `status=READY` và `shippingStatus=PENDING`)*
Response `200`: `OrderResponse` với `shippingStatus = "SEARCHING"`.

### `POST /orders/{orderId}/rating` *(USER — chỉ chủ đơn, khi `shippingStatus=DELIVERED`, tối đa 1 lần)*
Request:
```json
{"stars": 5, "comment": "Cà phê rất ngon, giao nhanh!"}
```

### `GET /orders/{orderId}/reorder` *(Authenticated)*
Response `200`:
```json
{
  "items": [
    {
      "foodId": "1",
      "drinkName": "Cappuccino Nóng",
      "sizeId": "s2",
      "toppingIds": ["t1"],
      "quantity": 2,
      "note": "Ít đá",
      "currentUnitPrice": 61000
    }
  ],
  "unavailable": [
    {
      "foodId": "9",
      "drinkName": "Món đã ngừng bán",
      "reason": "Món hiện đã ngừng bán"
    }
  ]
}
```

