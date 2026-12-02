# 🐍 Coffee Shop App — Backend (`BE/`)

Backend chính của đồ án **Coffee Shop App**, viết bằng **Python (FastAPI) + SQLite + Lalamove v3 Sandbox**, tương thích 100% với ứng dụng Android tại `../android` (cổng `8000`).

---

## 🛠️ Tech Stack
* **Web Framework:** FastAPI + Uvicorn (`http://localhost:8000/docs`)
* **Database:** SQLite (`be_demo.db`) + SQLAlchemy (bật sẵn `PRAGMA journal_mode=WAL` và `foreign_keys=ON`)
* **Auth:** JWT (`PyJWT`) + PBKDF2-HMAC-SHA256 (`USER` / `BARISTA`)
* **Shipper Integration:** Lalamove v3 Sandbox API (`HMAC-SHA256`) + `httpx` + Webhook qua `ngrok`

---

## 📦 1. Yêu cầu cài đặt (khi pull code về máy mới)
1. **Python 3.10+** *(đã tích hợp `pip` và `venv`; kiểm tra bằng `python --version`)*.
2. **Tùy chọn — `ngrok`** *(chỉ cần cài nếu muốn test nhận Webhook thật từ Lalamove về máy local)*:
   * Tải tại `https://ngrok.com/` (hoặc cài qua `winget install ngrok.ngrok` trên Windows) và chạy `ngrok config add-authtoken <TOKEN>` 1 lần.

---

## 🛵 2. Hướng dẫn cấu hình Lalamove Sandbox (Tùy chọn)

> **Lưu ý:** Nếu bạn **không cần test Lalamove thật**, có thể bỏ qua bước này — hệ thống tự động chạy chế độ **Mock** khi chưa có file `.env`.

Để kết nối với **Lalamove v3 Sandbox**:
1. Đăng ký/đăng nhập **Lalamove Partner Portal**: `https://partnerportal.lalamove.com/` (chọn thị trường **Vietnam**, ở bước xác minh doanh nghiệp có thể bấm **Skip**).
2. Chuyển sang chế độ **SANDBOX** (góc trên bên phải), vào mục **API KEYS** để lấy `API Key` (`pk_test_...`) và `API Secret` (`sk_test_...`).
   * *(Mẹo: Vào mục **PAYMENT** trong Sandbox để kiểm tra/nạp tiền ảo miễn phí nếu đơn báo thiếu số dư).*
3. Trong thư mục `BE/`, copy file **[.env.example](.env.example)** thành một file mới tên là **`.env`** (`BE/.env`), rồi điền key của bạn vào:
   ```env
   SHIPPING_MODE=lalamove
   LALAMOVE_API_KEY=pk_test_cua_ban
   LALAMOVE_API_SECRET=sk_test_cua_ban
   ```
   *(File `.env` đã nằm trong `.gitignore` nên sẽ không bị đẩy lên Git).*

---

## 🚀 3. Cách chạy Server (`run-be-demo.bat`)

Nhấp đúp **[run-be-demo.bat](run-be-demo.bat)** *(lần đầu sẽ tự tạo `.venv`, cài thư viện trong `requirements.txt`, khởi tạo SQLite `be_demo.db` và nạp dữ liệu mẫu)*, sau đó chọn 1 trong 2 chế độ:

| Chế độ | Khi nào dùng? | Cách hoạt động |
| :--- | :--- | :--- |
| **`1` — Không dùng `ngrok`** *(Enter — mặc định)* | Demo nhanh / bảo vệ đồ án | Đẩy đơn lên Lalamove Sandbox (nếu đã cấu hình `.env`) và tự giả lập tài xế sau 3s → giao thành công sau 10s. |
| **`2` — Dùng `ngrok` + Webhook thật** | Test/chứng minh Webhook thật từ Lalamove | Tự mở cửa sổ `ngrok http 8000` và in sẵn link `https://.../webhooks/shipper`. Copy link này dán vào **Lalamove Partner Portal (SANDBOX) → API KEYS → Webhooks** rồi bấm **Save** trước khi gọi Shipper. |

Kiểm tra Swagger UI tại: `http://localhost:8000/docs`.

---

## 🔑 4. Dữ liệu mẫu tự động nạp (`app/seed.py`)
* **Tài khoản:** `barista` / `123456` (`BARISTA`) và `khach` / `123456` (`USER`).
* **Thực đơn:** 7 món (Cà phê & Bánh ngọt) kèm Size/Topping.
* **Voucher:** `COFFEE10` (10%, tối đa 20k, đơn từ 80k), `GIAM15K`, `KHAO20K`.

---

## 🔌 5. Nhóm API chính
* **Auth:** `POST /auth/register`, `POST /auth/login`
* **Store:** `GET /store/status`, `PUT /store/status` *(hỗ trợ `OPEN`, `BUSY_15`, `BUSY_30`, `BUSY_60`, `BUSY_1_DAY`, `CLOSED`, `openingTime`, `closingTime`, `holidays`)*
* **Menu:** `GET /menu` *(Khách chỉ thấy món `isAvailable=true`, Barista thấy tất cả)*, `GET /menu/categories`, `POST /menu`, `PUT /menu/{id}`, `PATCH /menu/{id}/availability`, `DELETE /menu/{id}`
* **Voucher:** `GET /vouchers`, `POST /vouchers/validate`, `POST /vouchers`
* **Shipping & Webhook:** `POST /shipping/quote`, `GET /webhooks/shipper`, `POST /webhooks/shipper`
* **Orders:** `POST /orders` *(kiểm tra trạng thái quán, ngày nghỉ lễ & khung giờ hoạt động)*, `GET /orders`, `GET /orders/{id}`, `PATCH /orders/{id}/status` *(tự reset hoàn tiền khi khôi phục đơn hủy)*, `POST /orders/{id}/cancel`, `POST /orders/{id}/confirm-refund`, `POST /orders/{id}/call-shipper`, `POST /orders/{id}/rating`, `GET /orders/{id}/reorder`
