# Quy ước dự án TutorHub (`CONVENTIONS.md`)

Tài liệu này định nghĩa các quy ước kỹ thuật bắt buộc, có thể kiểm chứng trực tiếp trong quá trình phát triển dự án `tutorhub-sessions`.

---

## 1. Kiến trúc & Công nghệ (Tech Stack)

- **Backend:** Java 17 + Spring Boot 3.3.5 (`spring-boot-starter-web`, `spring-boot-starter-data-jpa`) + Gradle Wrapper (`gradlew` / `gradlew.bat`), chạy trên cổng **`8080`**.
  - Thư mục: `tutorhub-sessions/backend/`
  - Cấu hình đọc từ `tutorhub-sessions/.env` thông qua `spring.config.import=optional:file:../.env[.properties]` trong `application.properties` (luôn chạy Backend từ thư mục `tutorhub-sessions/backend/`).
- **Cơ sở dữ liệu:** MySQL 8 (`tutorhub_db`), kết nối qua `com.mysql:mysql-connector-j`.
  - Hibernate sử dụng `spring.jpa.hibernate.ddl-auto=update`: các bảng mới (như lịch sử thêm giờ) được khai báo bằng JPA Entity để Hibernate tự tạo/cập nhật mà **không sửa** `database/init.sql`.
- **Frontend:** React 18 + Vite 5, chạy trên cổng **`5173`** với proxy `/api` -> `http://localhost:8080` (cấu hình trong `tutorhub-sessions/frontend/vite.config.js`).
  - Thư mục: `tutorhub-sessions/frontend/`
  - CORS ở Backend (`CorsConfig.java`) cho phép origin `http://localhost:5173` với các method `GET, POST, PUT, DELETE, OPTIONS` trên `/api/**`. Sử dụng `GET`/`POST`/`PUT` cho các endpoint mới (hoặc cập nhật `CorsConfig` nếu bổ sung `PATCH`).

---

## 2. Quy ước đặt tên (Naming Conventions)

Mọi tệp, lớp, biến, hàm, tham số API, bảng và cột mới phải dùng **tiếng Anh có nghĩa**, nhất quán với codebase hiện có:

| Thành phần | Quy ước | Ví dụ đúng |
|---|---|---|
| Package Java | `lowercase` theo lớp trách nhiệm | `com.tutorhub.controller`, `service`, `repository`, `model`, `dto`, `exception`, `config` |
| Class / Enum Java | `PascalCase` | `SessionExtension`, `ExtendSessionRequest`, `CompleteSessionRequest`, `ReportSummaryResponse` |
| Method / Biến / Field JSON | `camelCase` | `extraHours`, `actualHours`, `pointsUsed`, `extensionFee`, `cancellationRate` |
| File & Component React | `PascalCase` cho component, `camelCase` cho module tiện ích/API | `sessionsApi.js`, `ReportPanel.jsx`, `CompleteSessionModal.jsx` |
| Bảng & Cột MySQL | `snake_case`, tên bảng số nhiều | `session_extensions`, `session_id`, `extra_hours`, `previous_end_time`, `created_date` |
| Endpoint REST | `kebab-case` / danh từ số nhiều dưới `/api` | `/api/sessions/{id}/confirm`, `/api/sessions/{id}/extend`, `/api/sessions/{id}/complete`, `/api/reports/summary` |

---

## 3. Quy ước ngày hệ thống (`TODAY`)

- Luôn lấy ngày hiện tại từ biến môi trường **`TUTORHUB_TODAY`** (mặc định **`2026-12-23`**), thông qua thuộc tính `tutorhub.today=${TUTORHUB_TODAY:2026-12-23}` và hàm `SessionService.getToday()`.
- **Tuyệt đối không** dùng `LocalDate.now()`, `new Date()` (ở logic nghiệp vụ Frontend/Backend) hoặc hardcode ngày cố định như `"2026-12-23"` trong mã nghiệp vụ.
- **Tuyệt đối không** hardcode dữ liệu mẫu (ID gia sư, ID học viên, danh sách buổi học, doanh thu...) vào mã nguồn; mọi dữ liệu phải đọc/ghi từ MySQL qua JPA Repository và API.
- Khi cần kiểm tra ngày hệ thống từ Frontend, đọc trường `today` từ `GET /api/health`.

---

## 4. Định dạng API & Xử lý lỗi chuẩn

- **Phản hồi lỗi thống nhất:** Mọi lỗi từ Backend đều trả về JSON đúng một cấu trúc:
  ```json
  { "error": "Thông báo lỗi rõ ràng, dễ hiểu" }
  ```
  thông qua `ApiException` + `ApiErrorResponse` + `GlobalExceptionHandler`.
- **Phân loại mã HTTP bắt buộc:**
  - **`400 Bad Request`:** Dữ liệu đầu vào sai định dạng, thiếu trường bắt buộc, giá trị ngoài miền hợp lệ (`hours`, `extraHours`, `actualHours`, `pointsUsed < 0`, `status` không hợp lệ, `studentId` không phải số nguyên dương, ngày `from`/`to` sai định dạng `YYYY-MM-DD` hoặc `from > to`, JSON sai cú pháp).
    - Bổ sung handler cho `MethodArgumentTypeMismatchException` và `MissingServletRequestParameterException` trong `GlobalExceptionHandler` để luôn trả đúng `{ "error": "..." }` với mã `400`.
  - **`404 Not Found`:** Không tìm thấy tài nguyên theo ID (`session`, `tutor`, `student`).
  - **`409 Conflict`:** Vi phạm trạng thái hiện tại hoặc quy tắc nghiệp vụ (xác nhận buổi không ở `PENDING`, thêm giờ cho buổi `COMPLETED`/`CANCELLED`, vượt quá 2 lần thêm giờ, giờ kết thúc sau `21:00`, vượt hạn mức tuần `weeklyHourLimit`, hoàn thành buổi chưa `CONFIRMED` hoặc `sessionDate > TODAY`, dùng điểm vượt điểm hiện có hoặc vượt trần 30% tổng tiền).
- **Tính toàn vẹn giao dịch:** Các thao tác ghi nhiều bảng (thêm giờ: cập nhật `sessions` + chèn `session_extensions`; hoàn thành buổi: cập nhật `sessions` + cập nhật điểm `students`) phải được đánh dấu `@Transactional`.

---

## 5. Đơn vị tiền tệ, điểm thưởng & tính toán số học

- **Tiền tệ (VND):** Lưu và tính toán bằng **số nguyên** (`int` / `INT`), đơn vị VND (VD: `200000` = 200.000 VND). Không dùng `float`/`double` cho các phép tính tiền.
- **Điểm thưởng:** Lưu và tính toán bằng **số nguyên không âm** (`int` / `INT`).
  - Quy đổi cố định: **`1 điểm = 1.000 VND`**.
  - Trần sử dụng điểm (tối đa 30% tổng tiền): tính bằng số học nguyên `maxPoints = (int) ((totalAmount * 30L) / 100_000L)` (tương đương `floor(totalAmount * 0.30 / 1000)`).
  - Điểm tích lũy sau khi hoàn thành: `pointsEarned = paidAmount / 10_000` (chia nguyên xuống, tương đương `floor(paidAmount / 10000)`).
- **Phụ phí giờ cao điểm (từ `18:00`):** Tính theo từng khung 1 giờ bằng số học nguyên:
  - Giờ bắt đầu trước `18:00`: `hourlyRate` (100%).
  - Giờ bắt đầu từ `18:00` trở đi: `(hourlyRate * 3) / 2` (150%; mọi `hourlyRate` trong hệ thống đều là bội số chẵn của 1.000 VND nên chia hết chính xác).
- **Tỷ lệ huỷ trong báo cáo:** Làm tròn số nguyên theo quy tắc half-up (`>= 0.5` làm tròn lên). Nếu tổng số buổi `COMPLETED + CANCELLED == 0` thì trả về `0`.

---

## 6. Bảo vệ tệp gốc & Quy tắc Git

- **Không sửa** tệp `sample-agent.diff` ở thư mục gốc repo.
- **Không sửa** tệp `tutorhub-sessions/database/init.sql` gốc (dùng để reset DB chuẩn khi chấm/kiểm thử).
- **Không commit** các tệp/thư mục nhạy cảm hoặc sinh ra khi build:
  - `.env` (kể cả `tutorhub-sessions/.env`)
  - `backend/build/`
  - `backend/.gradle/`
  - `frontend/node_modules/`
  - `frontend/dist/`
- Luôn kiểm tra `git status` trước khi commit để đảm bảo không lọt tệp bị cấm.

---

## 7. Tiêu chuẩn kiểm chứng trước mỗi commit

1. **Backend biên dịch & chạy test sạch:** chạy `./gradlew test` (hoặc `gradlew.bat test` trên Windows) trong `tutorhub-sessions/backend/` đạt mã thoát `0`.
2. **Frontend build không lỗi:** chạy `npm run build` trong `tutorhub-sessions/frontend/` thành công không lỗi biên dịch.
3. **Không phá vỡ tính năng cũ (Regression check):** các chức năng sẵn có (`GET /api/health`, `GET /api/tutors`, `GET /api/students`, `GET /api/sessions`, `POST /api/sessions` và form đặt buổi học trên UI) vẫn hoạt động đúng sau mỗi thay đổi.
4. **Kiểm chứng thực tế:** chạy các lệnh `curl` API (gồm cả happy path lẫn edge case `400`/`404`/`409`) và kiểm tra trực tiếp trên giao diện trình duyệt (`http://localhost:5173`) trước khi commit từng bước.
