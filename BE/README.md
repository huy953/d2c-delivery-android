# ⚙️ Coffee Shop App — Backend (Kotlin + Spring Boot 3)

Backend cho đồ án **Nền tảng đặt món & điều phối giao hàng tự động (D2C F&B)**, phục vụ ứng dụng Android tại `../android` với 2 vai trò `USER` (Khách hàng) và `BARISTA` (Quán).

---

## 🛠️ Tech Stack

| Thành phần | Công nghệ | Ghi chú |
| :--- | :--- | :--- |
| **Ngôn ngữ** | Kotlin | Package `com.d2c.backend`, Java 17 target |
| **Framework** | Spring Boot 3.x | Web, Data JPA, Validation, Security |
| **Build Tool** | Gradle Kotlin DSL | Wrapper `./gradlew` có sẵn trong `BE/` |
| **Database** | H2 Database (File mode) | Lưu tại `./data/d2c`, bật H2 Console tại `/h2-console` |
| **Auth** | Spring Security + JWT (`jjwt`) | Phân quyền `USER` và `BARISTA` |
| **API Docs** | Springdoc OpenAPI | Swagger UI tại `/swagger-ui.html` |

---

## 📁 Kiến trúc thư mục

```text
BE/
├── build.gradle.kts
├── settings.gradle.kts
└── src/main/
    ├── kotlin/com/d2c/backend/
    │   ├── config/          # Security, CORS, OpenAPI
    │   ├── controller/      # REST Controllers
    │   ├── dto/             # Request / Response DTO (khớp JSON với FE)
    │   ├── entity/          # JPA Entities (tách riêng khỏi DTO)
    │   ├── exception/       # @RestControllerAdvice chuẩn hóa JSON lỗi
    │   ├── repository/      # Spring Data JPA Repositories
    │   └── service/         # Business logic
    └── resources/
        └── application.properties
```

---

## 📦 Quy ước Data Contract

- Tên field JSON dùng `camelCase` khớp 100% với data class trong `android/app/src/main/java/com/example/drinkapp/model/`.
- Tiền tệ dùng kiểu `Int` (đơn vị VND).
- Giữ nguyên tên Enum:
  - `OrderStatus`: `NEW`, `PREPARING`, `READY`, `CANCELLED`
  - `ShippingStatus`: `PENDING`, `SEARCHING`, `DELIVERING`, `DELIVERED`
  - `DiscountType`: `PERCENT`, `FIXED_AMOUNT`
- Mã đơn hàng dạng `"CF-104"` (không có dấu `#` để tránh hỏng URL).
- Format lỗi thống nhất qua `@RestControllerAdvice`:
  ```json
  {
    "error": "MÃ_LỖI",
    "message": "Mô tả tiếng Việt"
  }
  ```

---

## 🔌 Danh sách REST API

| Nhóm | Method & Endpoint | Mô tả |
| :--- | :--- | :--- |
| **Health** | `GET /health` | Kiểm tra server (`{"status": "ok"}`) |
| **Auth** | `POST /auth/register` | Đăng ký tài khoản Khách hàng |
| | `POST /auth/login` | Đăng nhập, trả `access_token` và `role` (`USER` / `BARISTA`) |
| **Store** | `GET /store/status` | Lấy trạng thái quán (`OPEN`, `BUSY_15`, `BUSY_30`, `BUSY_60`, `CLOSED`) |
| | `PUT /store/status` | *(Barista)* Cập nhật trạng thái quán |
| **Menu** | `GET /menu` | Lấy danh sách món (lọc `category`, tìm kiếm `q`) |
| | `POST /menu`, `PUT /menu/{id}`, `DELETE /menu/{id}` | *(Barista)* Thêm, sửa, bật/tắt hết hàng, xóa món |
| **Voucher** | `GET /vouchers` | Lấy danh sách voucher khả dụng |
| | `POST /vouchers/validate` | Kiểm tra mã giảm giá theo `subTotal` (chỉ trừ tiền món) |
| | `POST /vouchers` | *(Barista)* Tạo voucher mới |
| **Orders** | `POST /orders` | *(User)* Tạo đơn hàng mới & trừ lượt voucher |
| | `GET /orders` | Lấy danh sách đơn *(Barista xem tất cả, User xem đơn của mình)* |
| | `GET /orders/{orderId}` | Chi tiết & trạng thái đơn *(FE polling 3–5s/lần)* |
| | `PATCH /orders/{orderId}/status` | *(Barista)* Đổi trạng thái đơn hoặc hủy kèm `cancelReason` |
| | `POST /orders/{orderId}/rating` | *(User)* Đánh giá đơn hàng (1–5 sao) |
| **Shipper** | `POST /orders/{orderId}/call-shipper` | *(Barista)* Gọi Shipper (AhaMove/Lalamove hoặc giả lập) |
| | `POST /webhooks/shipper` | Nhận webhook cập nhật tài xế |

---

## 🚀 Hướng dẫn chạy & kiểm tra

1. **Biến môi trường** (không ghi secret vào code):
   ```powershell
   $env:JWT_SECRET="your-256-bit-secret-key-here"
   ```
2. **Chạy ở chế độ Mock (mặc định):**
   ```powershell
   cd BE
   .\gradlew.bat bootRun
   ```
3. **Chạy ở chế độ Lalamove Sandbox (`@Profile("lalamove")`):**
   ```powershell
   $env:LALAMOVE_API_KEY="pk_test_..."
   $env:LALAMOVE_API_SECRET="sk_test_..."
   .\gradlew.bat bootRun --args="--spring.profiles.active=lalamove"
   ```
   - **Tọa độ giao hàng (`lat`/`lng`):** Nếu FE chưa gửi `lat`/`lng`, BE tạm dùng bảng tọa độ mẫu TP.HCM (Quận 1, Quận 3, Quận 7) để demo. **Bản thật cần FE gửi tọa độ `lat`/`lng` lấy từ Google Maps.**
   - **Nhận Webhook Lalamove ở local bằng `ngrok`:**
     1. Chạy `ngrok http 8000` để lấy URL HTTPS công khai (VD: `https://abc123.ngrok-free.app`).
     2. Vào **Lalamove Partner Portal** → tab **Developers** → mục **Webhook** → chọn **Version 3** và dán URL `https://abc123.ngrok-free.app/webhooks/lalamove`.
4. **Truy cập kiểm tra:**
   - Health check: `http://localhost:8000/health`
   - Swagger UI: `http://localhost:8000/swagger-ui.html`
   - H2 Console: `http://localhost:8000/h2-console` (JDBC URL: `jdbc:h2:file:./data/d2c`, User: `sa`, Password để trống)
   - Android Emulator: `http://10.0.2.2:8000`

---

## 🖱️ Chạy nhanh bằng file `.bat`

- Nhấp đúp [run-be.bat](run-be.bat) để chạy server ở chế độ **Mock** (mặc định).
- Nhấp đúp [run-be-lalamove.bat](run-be-lalamove.bat) để chạy server với **Lalamove Sandbox** (yêu cầu đã thiết lập `LALAMOVE_API_KEY` và `LALAMOVE_API_SECRET` qua `setx`).
- **Nếu máy khác cài JDK ở đường dẫn khác:** mở file `.bat` bằng Notepad và sửa lại dòng `set "JAVA_HOME=..."` cho đúng thư mục JDK 17/21 trên máy đó.
- **Tạo shortcut ra Desktop:** chuột phải vào `run-be.bat` (hoặc `run-be-lalamove.bat`) → **Send to** → **Desktop (create shortcut)**.
- Bạn vẫn có thể chạy trực tiếp bằng lệnh terminal trong thư mục `BE/`: `.\gradlew.bat bootRun`.
