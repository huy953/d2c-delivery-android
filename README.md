# ☕ D2C F&B Platform — Coffee Shop App

> Đồ án cuối kỳ môn **Phát triển ứng dụng di động** (HK1 / 2026–2027)  
> Nền tảng đặt món và điều phối giao hàng tự động (D2C) dành riêng cho ngành F&B với 2 vai trò song song: **Khách hàng (User)** và **Quầy Pha Chế (Barista)**.

---

## 🧭 Kiến trúc tổng quan

```mermaid
flowchart LR
    U["📱 User App\n(Jetpack Compose)"] <-- "REST API (JSON)\nPolling" --> BE["⚙️ Python Backend (BE_demo)\n(FastAPI)"]
    B["☕ Barista App\n(Jetpack Compose)"] <-- "REST API (JSON)\nPolling" --> BE
    BE <--> DB[("🗄️ SQLite\n(WAL Mode)")]
    BE <-- "Quotation, Order & Webhook\n(Lalamove v3 Sandbox / Mock)" --> SH["🛵 Lalamove v3 API\n(Sandbox + ngrok)"]
```

---

## 📁 Cấu trúc Monorepo

```text
Final/
├── android/            # 📱 Frontend — Ứng dụng Android (Kotlin, Jetpack Compose, MVVM + Retrofit)
│   └── README.md       #    Hướng dẫn chi tiết Frontend
├── BE_demo/            # ⚙️ Backend chính đang chạy — Python FastAPI + SQLite + Lalamove Sandbox
│   ├── run-be-demo.bat #    Script chạy 1 chạm (chọn 1: không ngrok | 2: có ngrok Webhook)
│   └── README.md       #    Hướng dẫn cài đặt, API & cấu hình Lalamove/ngrok
├── BE/                 # 📦 Backend tham khảo (Kotlin + Spring Boot 3 + H2)
│   ├── API_CONTRACT.md #    Hợp đồng API chuẩn giữa FE và BE
│   └── README.md
├── .gitignore          # 🙈 Bỏ qua file tạm (Python, SQLite, .env, IDE)
└── README.md           # 📄 Tài liệu tổng quan dự án (file này)
```

---

## 🛠️ Công nghệ sử dụng

| Thành phần | Công nghệ | Ghi chú | Tài liệu |
| :--- | :--- | :--- | :--- |
| **Frontend (Mobile)** | Kotlin, Jetpack Compose (Material 3), MVVM, Retrofit | Đã nối API đầy đủ với Backend | [android/README.md](android/README.md) |
| **Backend (`BE_demo/`)** | Python 3.12, FastAPI, SQLAlchemy, PyJWT | Swagger UI tại `http://localhost:8000/docs` | [BE_demo/README.md](BE_demo/README.md) |
| **Database** | SQLite (`be_demo.db`, WAL mode) | Tự tạo bảng & nạp dữ liệu mẫu khi khởi động | [BE_demo/README.md](BE_demo/README.md) |
| **Giao hàng (3rd-Party)** | Lalamove v3 Sandbox API (`HMAC-SHA256`) | Hỗ trợ cả Mock nội bộ & Webhook thật qua `ngrok` | [BE_demo/README.md](BE_demo/README.md) |

---

## 🚀 Hướng dẫn chạy nhanh toàn hệ thống

### Bước 1: Khởi động Backend (`BE_demo/`)
1. Nhấp đúp **[BE_demo/run-be-demo.bat](BE_demo/run-be-demo.bat)**.
2. Chọn chế độ:
   * **`1`** (Enter): Chạy thường không cần `ngrok` *(tự giả lập tài xế sau 3 giây, vẫn đẩy đơn lên Lalamove Sandbox nếu có key)*.
   * **`2`**: Tự động mở `ngrok http 8000` và in sẵn **Webhook URL** (`https://.../webhooks/shipper`) để dán vào Lalamove Partner Portal.
3. Kiểm tra Swagger UI tại: `http://localhost:8000/docs`.

### Bước 2: Chạy Frontend (`android/`)
1. Mở **Android Studio** → **File → Open** → chọn đúng thư mục **`Final/android`** *(không mở thư mục `Final/` bên ngoài)*.
2. Đợi Gradle Sync xong (`BASE_URL` mặc định đã trỏ sẵn `http://10.0.2.2:8000/` cho Android Emulator).
3. Chọn Emulator → bấm **Run (▶)**.

---

## 🔑 Tài khoản Demo có sẵn

| Vai trò | Username | Password | Ghi chú |
| :--- | :--- | :--- | :--- |
| **Khách hàng (User)** | `khach` | `123456` | Hoặc đăng ký tài khoản mới ngay trên app |
| **Quầy Pha Chế (Barista)** | `barista` | `123456` | Quản lý trạng thái/lịch quán, menu, voucher, duyệt đơn, hoàn tiền & gọi Shipper |
