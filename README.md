# ☕ D2C F&B Platform — Coffee Shop App

> Đồ án cuối kỳ môn **Phát triển ứng dụng di động** (HK1 / 2026–2027)  
> Nền tảng đặt món và điều phối giao hàng tự động (D2C) dành riêng cho ngành F&B với 2 vai trò song song: **Khách hàng (User)** và **Quầy Pha Chế (Barista)**.

---

## 🧭 Kiến trúc tổng quan

![Sơ đồ kiến trúc phân tầng hệ thống D2C F&B Platform](docs/architecture_diagram.png)

---

## 📁 Cấu trúc Monorepo

```text
Final/
├── android/                # 📱 Frontend — Ứng dụng Android (Kotlin, Jetpack Compose, MVVM + Retrofit)
│   ├── app/
│   ├── gradle/
│   ├── build.gradle.kts
│   ├── settings.gradle.kts
│   └── README.md           #    Hướng dẫn chi tiết Frontend
├── BE/                     # ⚙️ Backend — Python FastAPI + SQLite + Lalamove v3 Sandbox
│   ├── app/                #    main.py, models.py, schemas.py, shipping.py, security.py, seed.py, database.py
│   ├── .env.example        #    Mẫu biến môi trường (Lalamove key, Store tọa độ, JWT)
│   ├── requirements.txt    #    Thư viện Python
│   ├── run-be-demo.bat     #    Script chạy 1 chạm (1: không ngrok | 2: có ngrok Webhook)
│   └── README.md           #    Hướng dẫn cài đặt, API & cấu hình Lalamove/ngrok
├── docs/                   # 🖼️ Tài liệu & sơ đồ kiến trúc hệ thống
│   └── architecture_diagram.png
├── .gitignore              # 🙈 Bỏ qua file tạm (Python, SQLite, .env, IDE)
└── README.md               # 📄 Tài liệu tổng quan dự án (file này)
```

---

## 🛠️ Công nghệ sử dụng

| Thành phần | Công nghệ | Ghi chú | Tài liệu |
| :--- | :--- | :--- | :--- |
| **Frontend (Mobile)** | Kotlin, Jetpack Compose (Material 3), MVVM, Retrofit | Đã nối API đầy đủ với Backend | [android/README.md](android/README.md) |
| **Backend (`BE/`)** | Python 3.12, FastAPI, SQLAlchemy, PyJWT | Swagger UI tại `http://localhost:8000/docs` | [BE/README.md](BE/README.md) |
| **Database** | SQLite (`be_demo.db`, WAL mode) | Tự tạo bảng & nạp dữ liệu mẫu khi khởi động | [BE/README.md](BE/README.md) |
| **Giao hàng (3rd-Party)** | Lalamove v3 Sandbox API (`HMAC-SHA256`) | Hỗ trợ cả Mock nội bộ & Webhook thật qua `ngrok` | [BE/README.md](BE/README.md) |

---

## 🚀 Hướng dẫn cài đặt & chạy nhanh toàn hệ thống

### Yêu cầu môi trường
* **Python 3.10+** (cho Backend `BE/`)
* **Android Studio** (cho Frontend `android/`)
* **Tùy chọn — `ngrok`** (chỉ cần khi muốn test nhận Webhook thật từ Lalamove về máy local)

### Bước 1: Cấu hình Lalamove Sandbox (tùy chọn) & Khởi động Backend (`BE/`)
1. *(Tùy chọn)* Nếu muốn test gọi **Lalamove Sandbox thật** (thay vì chạy Mock mặc định):
   * Lấy `API Key` (`pk_test_...`) & `API Secret` (`sk_test_...`) tại `https://partnerportal.lalamove.com/` (chế độ **SANDBOX** → **API KEYS**).
   * Copy [BE/.env.example](BE/.env.example) thành `BE/.env` và điền `SHIPPING_MODE=lalamove`, `LALAMOVE_API_KEY`, `LALAMOVE_API_SECRET` *(xem chi tiết tại [BE/README.md](BE/README.md))*.
2. Nhấp đúp **[BE/run-be-demo.bat](BE/run-be-demo.bat)** *(tự tạo `.venv`, cài thư viện và nạp dữ liệu mẫu vào SQLite)*.
3. Chọn chế độ chạy:
   * **`1`** *(Enter — khuyên dùng khi demo nhanh)*: Chạy thường không cần `ngrok` *(tự giả lập tài xế sau 3 giây, giao xong sau 10 giây; vẫn đẩy đơn lên Lalamove Sandbox nếu đã cấu hình `.env`)*.
   * **`2`**: Tự động mở `ngrok http 8000` và in sẵn **Webhook URL** (`https://.../webhooks/shipper`) để dán vào **Lalamove Partner Portal (SANDBOX) → API KEYS → Webhooks** trước khi bấm Save.
4. Kiểm tra Swagger UI tại: `http://localhost:8000/docs`.

### Bước 2: Chạy Frontend (`android/`)
1. Mở **Android Studio** → **File → Open** → chọn đúng thư mục **`Final/android`** *(không mở thư mục `Final/` bên ngoài)*.
2. Đợi Gradle Sync xong (`BASE_URL` trong [RetrofitClient.kt](android/app/src/main/java/com/example/drinkapp/network/RetrofitClient.kt) đã đặt sẵn `"http://10.0.2.2:8000/"` cho Android Emulator; nếu chạy điện thoại thật cùng Wi-Fi thì đổi `10.0.2.2` sang IP LAN của máy chạy BE).
3. Chọn **Emulator** → bấm **Run (▶)**.

---

## 🔑 Tài khoản & Dữ liệu Demo có sẵn

| Vai trò | Username | Password | Ghi chú |
| :--- | :--- | :--- | :--- |
| **Khách hàng (User)** | `khach` | `123456` | Hoặc đăng ký tài khoản mới ngay trên app |
| **Quầy Pha Chế (Barista)** | `barista` | `123456` | Quản lý trạng thái/lịch quán, menu, voucher, duyệt đơn, hoàn tiền & gọi Shipper |

* **Mã Voucher mẫu:** `COFFEE10` *(giảm 10% tối đa 20k cho đơn từ 80k)*, `GIAM15K`, `KHAO20K`.

---

## 🧪 Các kịch bản Test & Demo

### Kịch bản 1: Tùy biến món & Tách dòng giỏ hàng
1. Đăng nhập tài khoản **`khach` / `123456`**.
2. Chọn **Cappuccino Nóng** → `Size M`, topping `Sốt Caramel`, ghi chú `"Ít đường"` → Thêm vào giỏ.
3. Chọn lại **Cappuccino Nóng** → `Size L`, topping `Kem sữa béo`, ghi chú `"Không đá"` → Thêm vào giỏ.
4. **Kết quả:** Giỏ hàng hiển thị thành **2 dòng riêng biệt**, không gộp chung số lượng.

### Kịch bản 2: Báo giá Ship & Áp dụng Voucher
1. Vào màn hình **Thanh toán**, nhập địa chỉ tại TP.HCM *(VD: `789 Nguyễn Đình Chiểu, Quận 3, TP.HCM`)* → kiểm tra phí ship tự động cập nhật.
2. Áp dụng mã **`COFFEE10`** → kiểm tra số tiền giảm chỉ trừ trên **tiền món**, không trừ vào phí ship.
3. Chọn thanh toán (**COD** hoặc **Chuyển khoản / Quét mã QR**) → bấm **Đặt hàng**.

### Kịch bản 3: Barista duyệt đơn & Gọi Shipper Lalamove
1. Đăng nhập tài khoản **`barista` / `123456`** *(nên mở trên Emulator thứ 2 để thấy đồng bộ real-time)*.
2. Mở đơn mới: kiểm tra ghi chú đặc biệt được tô đậm/nổi bật.
3. Bấm **Xác nhận nhận đơn** (`NEW` → `PREPARING`) → bấm **Hoàn tất** (`PREPARING` → `READY`) → bấm **Gọi Shipper**.
4. **Kết quả:**
   * *Chế độ 1 (không ngrok):* Sau ~3s tự hiện tài xế, sau ~10s tự chuyển `DELIVERED`.
   * *Chế độ 2 (có ngrok):* Đơn xuất hiện trên Lalamove Partner Portal (`RECORDS`), thông tin tài xế (`TestDriver ...`) và trạng thái giao hàng đồng bộ qua Webhook về app.

### Kịch bản 4: Đánh giá sau mua & Đặt lại đơn cũ (Reorder)
1. Ở app Khách hàng, mở đơn đã **Giao thành công** (`DELIVERED`), chấm điểm **1–5 sao**.
2. Bấm **"Đặt lại đơn này"** → **Kết quả:** Giỏ hàng tự động thêm lại đúng món, đúng **Size, toàn bộ Topping, số lượng và ghi chú** của đơn cũ.

### Kịch bản 5: Khách hủy đơn mới, Barista từ chối & Hoàn tiền QR
1. **Khách hủy đơn:** Khách đặt 1 đơn mới (chọn **Chuyển khoản QR**) → vào lịch sử đơn khi trạng thái còn *Mới*, bấm **Hủy đơn** kèm lý do.
2. **Barista từ chối:** Khách đặt 1 đơn QR mới khác → Barista bấm **Từ chối**, chọn lý do *(VD: `Hết nguyên liệu`)*.
3. **Kết quả:** Đơn chuyển *Đã hủy*, tự động gắn **`Đang chờ hoàn tiền`**; phía Barista bấm xác nhận hoàn tiền để chuyển thành **`Đã hoàn tiền`** (và có thể khôi phục đơn về *Mới* nếu bấm nhầm).

### Kịch bản 6: Quản lý Trạng thái, Lịch quán, Menu & Voucher
1. Barista đổi trạng thái quán sang **Quán bận 15 phút / 1 ngày / Đã đóng cửa** (hoặc thêm ngày nghỉ lễ hôm nay) → sang app Khách kiểm tra banner cập nhật và **bị chặn không cho đặt đơn**.
2. Barista thêm 1 món mới, tắt trạng thái còn hàng của 1 món, tạo 1 Voucher mới → kiểm tra app Khách cập nhật đúng dữ liệu từ SQLite *(nhớ mở lại trạng thái **Đang mở cửa** sau khi test)*.

### Kịch bản 7: Đăng ký tài khoản mới & Kiểm tra lỗi Đăng nhập
1. Ở màn hình Đăng nhập, nhập sai mật khẩu hoặc bỏ trống ô nhập → kiểm tra dòng thông báo lỗi màu đỏ hiển thị đúng.
2. Bấm **Đăng ký**, tạo tài khoản khách hàng mới *(mật khẩu ≥ 4 ký tự)* → hệ thống tự lưu vào SQLite, cấp JWT Token và đăng nhập vào app.
3. Đăng xuất rồi đăng nhập lại bằng tài khoản vừa tạo để xác nhận dữ liệu được lưu bền vững.

### Kịch bản 8: Tìm kiếm, Lọc danh mục & Quản lý Món yêu thích
1. Ở màn hình Thực đơn, bấm lọc theo từng danh mục (*Cà phê*, *Bánh ngọt*...).
2. Mở màn hình Tìm kiếm, gõ từ khóa *(VD: `"Espresso"`, `"Tiramisu"`)* → kiểm tra kết quả lọc theo tên và mô tả.
3. Bấm biểu tượng **Trái tim** trên một vài món → mở tab **Yêu thích** kiểm tra danh sách đã lưu và bấm đặt món trực tiếp từ đây.

### Kịch bản 9: Kiểm tra điều kiện & Ngoại lệ của Voucher
1. Tại màn hình Thanh toán, thử nhập mã không tồn tại *(VD: `SAI123`)* → kiểm tra thông báo lỗi.
2. Chọn mã **`KHAO20K`** *(yêu cầu đơn từ `120.000đ`)* khi tiền món đang dưới `120.000đ` → kiểm tra hệ thống báo chưa đủ giá trị tối thiểu.
3. Tăng số lượng món lên ≥ `120.000đ` rồi áp dụng lại và đặt đơn → kiểm tra số lượt còn lại (`remainingUsage`) của Voucher giảm đi 1.

### Kịch bản 10: Chặn đặt hàng theo Khung giờ & Ngày nghỉ lễ
1. Bên **Barista**, vào cài đặt trạng thái quán → thêm **ngày hôm nay** (`dd/MM/yyyy`) vào danh sách **Ngày nghỉ lễ**, hoặc chỉnh khung giờ mở cửa không bao gồm giờ hiện tại.
2. Sang app **Khách hàng** thử bấm Đặt hàng → kiểm tra Server (`POST /orders`) chặn tạo đơn và trả về thông báo quán nghỉ lễ / ngoài giờ phục vụ.
