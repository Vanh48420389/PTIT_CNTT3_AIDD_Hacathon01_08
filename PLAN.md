# Kế hoạch triển khai TutorHub (`PLAN.md`)

Kế hoạch chia thành **3 bước tuần tự** tương ứng với **4.1**, **4.2** và **4.3** trong `SPEC.md`. Mỗi bước bao gồm đầy đủ phần **Backend + DB + Frontend**, đi kèm kịch bản kiểm chứng (`curl` API + kiểm tra UI + build/test) trước khi tạo commit độc lập.

> **Lưu ý chung trước khi kiểm chứng:**
> - Backend chạy tại `http://localhost:8080` (khởi chạy từ `tutorhub-sessions/backend/`).
> - Frontend chạy tại `http://localhost:5173` (khởi chạy từ `tutorhub-sessions/frontend/`).
> - Nếu cần dữ liệu sạch để khớp đúng các con số mẫu bên dưới, dừng Backend, nạp lại `tutorhub-sessions/database/init.sql` vào MySQL, sau đó khởi động lại Backend (với `TUTORHUB_TODAY=2026-12-23`).

---

## Bước 1 (4.1) — Sắp xếp danh sách, Lọc kết hợp `studentId` + `status` & Xác nhận buổi

### 1.1. Database
- Không cần thay đổi schema bảng MySQL (sử dụng trực tiếp bảng `sessions` và `students` hiện có; không sửa `database/init.sql`).

### 1.2. Backend (`tutorhub-sessions/backend/`)
1. **`GlobalExceptionHandler.java`:**
   - Bổ sung `@ExceptionHandler(MethodArgumentTypeMismatchException.class)` và `@ExceptionHandler(MissingServletRequestParameterException.class)` để mọi lỗi sai kiểu/thiếu tham số query hoặc path variable đều trả về `400 Bad Request` với JSON `{ "error": "..." }`.
2. **`TutoringSessionRepository.java`:**
   - Thay `findAllByOrderBySessionDateDescStartTimeDescIdDesc()` bằng `findAllByOrderBySessionDateDescStartTimeAscIdAsc()` (sắp xếp `session_date DESC`, `start_time ASC`, `id ASC`).
3. **`SessionService.java`:**
   - Cập nhật `listSessions(String statusFilter, Long studentId)`:
     - Validate `statusFilter` (nếu có -> phải thuộc `SessionStatus`, sai -> `400`).
     - Validate `studentId` (nếu có -> phải `> 0`, ngược lại -> `400`).
     - Lọc kết hợp theo `status` và `studentId` trên danh sách đã sắp xếp đúng thứ tự.
   - Bổ sung `confirmSession(Long sessionId)`:
     - Không tìm thấy buổi -> `404 Session not found`.
     - Trạng thái khác `PENDING` -> `409 Only PENDING sessions can be confirmed`.
     - Cập nhật `status = CONFIRMED` và lưu.
4. **`SessionController.java`:**
   - Cập nhật `GET /api/sessions` nhận thêm `@RequestParam(required = false) Long studentId`.
   - Thêm endpoint `POST /api/sessions/{id}/confirm` trả về `200 OK` `{ "session": ... }`.

### 1.3. Frontend (`tutorhub-sessions/frontend/`)
1. **`src/api/sessionsApi.js`:**
   - Cập nhật `fetchSessions({ status = "", studentId = "" } = {})` truyền cả `status` và `studentId` vào `URLSearchParams`.
   - Thêm hàm `confirmSession(id)` gọi `POST /api/sessions/${id}/confirm`.
2. **`src/App.jsx` & `src/styles.css`:**
   - Cập nhật state `filters` thành `{ status: "", studentId: "" }`.
   - Thêm `<select>` lọc **Học viên** ("Tất cả học viên" + danh sách `students`) cạnh bộ lọc **Trạng thái**.
   - Thêm cột **Thao tác** trong bảng danh sách buổi học; hiển thị nút **"Xác nhận"** cho các dòng `status === "PENDING"`, xử lý gọi `confirmSession`, hiển thị banner kết quả và gọi `refreshList()`.

### 1.4. Kiểm chứng trước khi commit Bước 1

**A. Kiểm tra build & unit test:**
```bash
# Backend
cd tutorhub-sessions/backend && ./gradlew test

# Frontend
cd tutorhub-sessions/frontend && npm run build
```

**B. Kiểm tra API bằng `curl` (trên dữ liệu gốc `init.sql`):**
```bash
# 1. Kiểm tra thứ tự sắp xếp (ngày 2026-12-23 phải theo thứ tự ID: #1 [09:00] -> #3 [09:00] -> #2 [18:00])
curl -s http://localhost:8080/api/sessions

# 2. Lọc kết hợp studentId=1 & status=CONFIRMED (kỳ vọng trả về buổi #5 [12-26] và #1 [12-23])
curl -s "http://localhost:8080/api/sessions?studentId=1&status=CONFIRMED"

# 3. Edge case 400: studentId / status không hợp lệ
curl -i "http://localhost:8080/api/sessions?studentId=abc"
curl -i "http://localhost:8080/api/sessions?studentId=0"
curl -i "http://localhost:8080/api/sessions?status=INVALID"

# 4. Xác nhận buổi #2 (PENDING -> CONFIRMED, kỳ vọng 200)
curl -i -X POST http://localhost:8080/api/sessions/2/confirm

# 5. Edge case 409: xác nhận lại buổi #2 hoặc buổi #1 đã CONFIRMED / #9 CANCELLED / #11 COMPLETED
curl -i -X POST http://localhost:8080/api/sessions/2/confirm
curl -i -X POST http://localhost:8080/api/sessions/9/confirm

# 6. Edge case 404: không tồn tại buổi #999
curl -i -X POST http://localhost:8080/api/sessions/999/confirm
```

**C. Kiểm tra UI (`http://localhost:5173`):**
- Kiểm tra danh sách hiển thị ngày giảm dần; trong ngày `2026-12-23` thứ tự là `#1` (09:00) -> `#3` (09:00) -> `#2` (18:00).
- Chọn học viên "Nguyen Gia Huy" kết hợp trạng thái "Đã xác nhận" -> chỉ hiển thị `#5` và `#1`.
- Bấm nút **"Xác nhận"** ở một buổi `Chờ xác nhận` (VD `#3`) -> chuyển sang `Đã xác nhận`, nút biến mất, banner xanh hiển thị.
- Kiểm tra form **Đặt buổi học** gốc vẫn hoạt động bình thường.

**D. Commit Bước 1:**
- Kiểm tra `git status` không có `.env`, `build/`, `.gradle/`, `node_modules/`.
- Commit: `feat: implement session sorting, combined filters, and session confirmation`

---

## Bước 2 (4.2) — Thêm giờ buổi học & Lưu lịch sử vào MySQL

### 2.1. Database
- Tạo Entity `SessionExtension` ánh xạ bảng mới `session_extensions` (`id`, `session_id`, `extension_order`, `extra_hours`, `previous_end_time`, `new_end_time`, `fee`, `created_date`, `created_at` với khóa ngoại tới `sessions(id)`).
- Hibernate (`spring.jpa.hibernate.ddl-auto=update`) tự động tạo bảng `session_extensions` khi khởi động Backend (không sửa `database/init.sql`).

### 2.2. Backend (`tutorhub-sessions/backend/`)
1. **`model/SessionExtension.java`:**
   - Khai báo Entity `session_extensions`, định dạng JSON `HH:mm` cho `previousEndTime`/`newEndTime`, trường `sessionId` dễ đọc cho client (tránh vòng lặp serialization).
2. **`repository/SessionExtensionRepository.java`:**
   - Thêm `findBySessionIdOrderByExtensionOrderAscIdAsc(Long sessionId)`.
3. **`dto/ExtendSessionRequest.java`:**
   - Chứa trường `Integer extraHours`.
4. **`service/SessionService.java`:**
   - Bổ sung hằng số `MAX_EXTENSION_COUNT = 2`, `EVENING_SURCHARGE_START = LocalTime.of(18, 0)`.
   - Viết `@Transactional extendSession(Long sessionId, ExtendSessionRequest request)`:
     - Validate `extraHours` thuộc `{1, 2}` (`400`).
     - Tìm `session` (`404`).
     - Kiểm tra `status` thuộc `{PENDING, CONFIRMED}` (`409`).
     - Kiểm tra `extensionCount < 2` (`409`).
     - Kiểm tra giờ kết thúc mới `<= 21:00` (`409`).
     - Kiểm tra tổng giờ tuần (T2–CN, bỏ qua `CANCELLED`) + `extraHours <= student.weeklyHourLimit` (`409`).
     - Tính phí từng giờ: `< 18:00` -> `100%` (`hourlyRate`), `>= 18:00` -> `150%` (`(hourlyRate * 3) / 2`).
     - Cập nhật `session.hours`, `session.extensionCount`, `session.extensionFee` (giữ nguyên `session.price`) và lưu bản ghi `SessionExtension` vào `session_extensions`.
   - Viết `listSessionExtensions(Long sessionId)` kiểm tra buổi tồn tại (`404`) rồi trả danh sách lịch sử thêm giờ.
5. **`controller/SessionController.java`:**
   - Thêm `POST /api/sessions/{id}/extend` trả về `200 OK` `{ "session": ..., "extension": ... }`.
   - Thêm `GET /api/sessions/{id}/extensions` trả về `200 OK` `{ "extensions": [...] }`.

### 2.3. Frontend (`tutorhub-sessions/frontend/`)
1. **`src/api/sessionsApi.js`:**
   - Thêm `extendSession(id, extraHours)` và `fetchSessionExtensions(id)`.
2. **`src/App.jsx` & `src/styles.css`:**
   - Hiển thị nút **"Thêm giờ"** cho các dòng `PENDING` / `CONFIRMED` có `extensionCount < 2`.
   - Tạo form/modal Thêm giờ cho phép chọn `+1 giờ` hoặc `+2 giờ`, tính trước giờ kết thúc mới & phí dự kiến theo khung trước/sau 18:00, gửi `POST /api/sessions/{id}/extend`, hiển thị banner lỗi/thành công và làm mới danh sách.
   - Hiển thị thông tin số lần/phí thêm giờ và nút **"Lịch sử"** (gọi `GET /api/sessions/{id}/extensions`) để xem chi tiết các lần thêm giờ đã lưu trong MySQL.

### 2.4. Kiểm chứng trước khi commit Bước 2

**A. Kiểm tra build, unit test & bảng MySQL:**
```bash
# Backend test
cd tutorhub-sessions/backend && ./gradlew test

# Frontend build
cd tutorhub-sessions/frontend && npm run build

# Xác nhận bảng session_extensions đã được tạo trong MySQL
mysql -u root -p tutorhub_db -e "SHOW TABLES LIKE 'session_extensions'; DESCRIBE session_extensions;"
```

**B. Kiểm tra API bằng `curl` (trên dữ liệu gốc `init.sql`):**
```bash
# 1. Happy path tách khung giờ qua 18:00: buổi #8 (15:00-17:00, tutor #3 rate 180k, student #4 limit 10, đang có 4h/tuần)
# Thêm 2 giờ (17:00-18:00 = 180k, 18:00-19:00 = 270k => fee = 450000, hours = 4, endTime = 19:00)
curl -i -X POST http://localhost:8080/api/sessions/8/extend \
  -H "Content-Type: application/json" -d "{\"extraHours\": 2}"

# 2. Kiểm tra lịch sử thêm giờ đã lưu trong MySQL qua API và trực tiếp DB
curl -s http://localhost:8080/api/sessions/8/extensions
mysql -u root -p tutorhub_db -e "SELECT id, session_id, extension_order, extra_hours, previous_end_time, new_end_time, fee, created_date FROM session_extensions;"

# 3. Edge case 400: extraHours không hợp lệ
curl -i -X POST http://localhost:8080/api/sessions/8/extend \
  -H "Content-Type: application/json" -d "{\"extraHours\": 3}"
curl -i -X POST http://localhost:8080/api/sessions/8/extend \
  -H "Content-Type: application/json" -d "{\"extraHours\": 0}"

# 4. Edge case 404: session không tồn tại
curl -i -X POST http://localhost:8080/api/sessions/999/extend \
  -H "Content-Type: application/json" -d "{\"extraHours\": 1}"

# 5. Edge case 409: vượt tối đa 2 lần (buổi #7 đã có extensionCount = 2)
curl -i -X POST http://localhost:8080/api/sessions/7/extend \
  -H "Content-Type: application/json" -d "{\"extraHours\": 1}"

# 6. Edge case 409: vượt giờ đóng cửa 21:00 (buổi #20 đang 20:00-21:00)
curl -i -X POST http://localhost:8080/api/sessions/20/extend \
  -H "Content-Type: application/json" -d "{\"extraHours\": 1}"

# 7. Edge case 409: vượt hạn mức tuần weeklyHourLimit (student #1 đã đủ 6/6h tuần 21-27/12, bỏ qua #9 CANCELLED)
curl -i -X POST http://localhost:8080/api/sessions/1/extend \
  -H "Content-Type: application/json" -d "{\"extraHours\": 1}"

# 8. Edge case 409: buổi đã COMPLETED (#11) hoặc CANCELLED (#9)
curl -i -X POST http://localhost:8080/api/sessions/11/extend \
  -H "Content-Type: application/json" -d "{\"extraHours\": 1}"
curl -i -X POST http://localhost:8080/api/sessions/9/extend \
  -H "Content-Type: application/json" -d "{\"extraHours\": 1}"
```

**C. Kiểm tra UI (`http://localhost:5173`):**
- Bấm **"Thêm giờ"** trên buổi `#8`, chọn `+2 giờ` -> hiển thị giờ mới `15:00 – 19:00` và phí thêm `450.000 VND`; xác nhận thành công, tiền buổi học cập nhật `810.000 VND` (`360.000 + 450.000`).
- Bấm **"Lịch sử"** trên buổi `#8` -> hiển thị bản ghi lần 1 (`17:00 -> 19:00`, `+2 giờ`, `450.000 VND`).
- Thử thêm giờ trên buổi `#20` hoặc buổi của học viên đã chạm hạn mức tuần -> hiển thị banner lỗi màu đỏ rõ ràng.

**D. Commit Bước 2:**
- Kiểm tra `git status` sạch, không chứa `.env` hay thư mục build.
- Commit: `feat: implement session extension with evening surcharge and MySQL history`

---

## Bước 3 (4.3) — Hoàn thành buổi học (kèm điểm thưởng & rút ngắn `actualHours`) & Báo cáo

### 3.1. Database
- Sử dụng trực tiếp các cột sẵn có trên bảng `sessions` (`points_used`, `paid_amount`, `points_earned`, `completed_date`, `hours`, `price`, `extension_fee`, `status`) và `students` (`points`); không sửa `database/init.sql`.

### 3.2. Backend (`tutorhub-sessions/backend/`)
1. **`dto/CompleteSessionRequest.java`:**
   - Trường `Integer pointsUsed` (tùy chọn, mặc định `0`) và `Integer actualHours` (tùy chọn, mặc định bằng `session.hours` theo Quy tắc tự quyết).
2. **`dto/ReportSummaryResponse.java`:**
   - Các trường: `from`, `to`, `completedCount`, `cancelledCount`, `cancellationRate`, `revenue`.
3. **`repository/TutoringSessionRepository.java`:**
   - Thêm `findBySessionDateBetween(LocalDate from, LocalDate to)` phục vụ báo cáo.
4. **`service/SessionService.java`:**
   - Viết `@Transactional completeSession(Long sessionId, CompleteSessionRequest request)`:
     - Validate `pointsUsed >= 0` (`400`).
     - Tìm `session` (`404`).
     - Kiểm tra `status == CONFIRMED` (`409`).
     - Kiểm tra `!sessionDate.isAfter(getToday())` (`409`).
     - Validate `actualHours` (nếu có -> `1 <= actualHours <= session.hours`, sai -> `400`).
     - Tính `totalAmount`: bình thường `price + extensionFee`; nếu `actualHours < session.hours` thì tính lại `actualHours * tutor.hourlyRate` và cập nhật `hours = actualHours`, `price = totalAmount`, `extensionFee = 0`.
     - Kiểm tra `pointsUsed <= (int)((totalAmount * 30L) / 100_000L)` (`409`) và `pointsUsed <= student.getPoints()` (`409`).
     - Tính `paidAmount = totalAmount - pointsUsed * 1000`, `pointsEarned = paidAmount / 10_000`.
     - Cập nhật `student.points = student.points - pointsUsed + pointsEarned`, `session.status = COMPLETED`, `session.pointsUsed`, `session.paidAmount`, `session.pointsEarned`, `session.completedDate = getToday()`.
   - Viết `getReportSummary(String rawFrom, String rawTo)`:
     - Parse chặt `from`, `to` bằng `parseStrictDate` (`400` nếu thiếu hoặc sai định dạng/lịch); kiểm tra `from <= to` (`400`).
     - Lọc các buổi có `sessionDate` trong `[from, to]`, chỉ đếm `COMPLETED` và `CANCELLED`.
     - Tính `cancellationRate = total == 0 ? 0 : (cancelledCount * 200 + total) / (2 * total)` (làm tròn nguyên half-up) và `revenue = sum(paidAmount)` của các buổi `COMPLETED`.
5. **`controller/SessionController.java` & `controller/ReportController.java`:**
   - Thêm `POST /api/sessions/{id}/complete` trong `SessionController`.
   - Tạo `ReportController` với `GET /api/reports/summary?from=YYYY-MM-DD&to=YYYY-MM-DD`.

### 3.3. Frontend (`tutorhub-sessions/frontend/`)
1. **`src/api/sessionsApi.js`:**
   - Thêm `completeSession(id, payload)` và `fetchReportSummary({ from, to })`.
2. **`src/App.jsx` & `src/styles.css`:**
   - Trên các dòng `CONFIRMED` có `sessionDate <= today`, hiển thị nút **"Hoàn thành"**.
   - Tạo modal/form **Hoàn thành buổi** gồm:
     - Ô nhập `actualHours` (mặc định bằng `session.hours`, chọn từ `1` đến `session.hours`, hiển thị cảnh báo tính lại giá nếu rút ngắn).
     - Ô nhập `pointsUsed` (mặc định `0`, hiển thị điểm hiện có của học viên, trần 30%, tổng tiền, thực trả `paidAmount` và điểm thưởng `pointsEarned` dự kiến theo thời gian thực).
     - Sau khi hoàn thành thành công, gọi lại cả `fetchSessions` lẫn `fetchStudents` (để cập nhật số điểm mới của học viên trên giao diện).
   - Tạo thẻ **Báo cáo doanh thu & tỷ lệ huỷ** với hai ô chọn ngày `from`, `to` và nút **Xem báo cáo**, hiển thị 4 chỉ số: Số buổi hoàn thành, Số buổi huỷ, Tỷ lệ huỷ (`%`), Tổng doanh thu (`VND`).

### 3.4. Kiểm chứng trước khi commit Bước 3

**A. Kiểm tra build & unit test:**
```bash
# Backend test
cd tutorhub-sessions/backend && ./gradlew test

# Frontend build
cd tutorhub-sessions/frontend && npm run build
```

**B. Kiểm tra API bằng `curl` (trên dữ liệu gốc `init.sql`, `TUTORHUB_TODAY=2026-12-23`):**
```bash
# 1. Kiểm tra Báo cáo trước khi hoàn thành thêm buổi mới
# Khoảng 2026-12-12..2026-12-21: completedCount=6, cancelledCount=2, cancellationRate=25, revenue=2470000
curl -s "http://localhost:8080/api/reports/summary?from=2026-12-12&to=2026-12-21"

# Kiểm tra làm tròn half-up (>= 0.5 làm tròn lên): 2026-12-15..2026-12-21 -> 5 completed, 2 cancelled -> 2/7 = 28.57% => 29
curl -s "http://localhost:8080/api/reports/summary?from=2026-12-15&to=2026-12-21"

# Edge case 400 cho Báo cáo (from > to, sai định dạng, ngày không hợp lệ)
curl -i "http://localhost:8080/api/reports/summary?from=2026-12-25&to=2026-12-20"
curl -i "http://localhost:8080/api/reports/summary?from=2026-02-30&to=2026-12-23"

# 2. Edge case Hoàn thành buổi trước khi chạy happy path:
# 409: buổi tương lai (#5 ngày 2026-12-26 > 2026-12-23)
curl -i -X POST http://localhost:8080/api/sessions/5/complete \
  -H "Content-Type: application/json" -d "{\"pointsUsed\": 0}"

# 409: buổi chưa CONFIRMED (#3 đang PENDING)
curl -i -X POST http://localhost:8080/api/sessions/3/complete \
  -H "Content-Type: application/json" -d "{\"pointsUsed\": 0}"

# 409: vượt điểm hiện có của học viên (#10 của student #2 chỉ có 40 điểm, thử dùng 50 điểm)
curl -i -X POST http://localhost:8080/api/sessions/10/complete \
  -H "Content-Type: application/json" -d "{\"pointsUsed\": 50}"

# 409: vượt trần 30% sau khi rút ngắn (#1 actualHours=1 -> 200k -> trần 60 điểm, thử dùng 70 điểm)
curl -i -X POST http://localhost:8080/api/sessions/1/complete \
  -H "Content-Type: application/json" -d "{\"actualHours\": 1, \"pointsUsed\": 70}"

# 400: actualHours ngoài miền / pointsUsed âm
curl -i -X POST http://localhost:8080/api/sessions/1/complete \
  -H "Content-Type: application/json" -d "{\"actualHours\": 5, \"pointsUsed\": 0}"
curl -i -X POST http://localhost:8080/api/sessions/1/complete \
  -H "Content-Type: application/json" -d "{\"pointsUsed\": -1}"

# 404: không tìm thấy buổi
curl -i -X POST http://localhost:8080/api/sessions/999/complete \
  -H "Content-Type: application/json" -d "{\"pointsUsed\": 0}"

# 3. Happy path Hoàn thành chuẩn: buổi #10 (2026-12-22, CONFIRMED, price=500000, student #2 points=40)
# Kỳ vọng 200: paidAmount=460000, pointsEarned=46, completedDate="2026-12-23", student #2 points=46
curl -i -X POST http://localhost:8080/api/sessions/10/complete \
  -H "Content-Type: application/json" -d "{\"pointsUsed\": 40}"

# 4. Happy path Quy tắc tự quyết (Rút ngắn buổi học): buổi #1 (2026-12-23, CONFIRMED, 2h, rate=200k, student #1 points=120)
# Kỳ vọng 200: hours=1, endTime="10:00", price=200000, extensionFee=0, pointsUsed=50, paidAmount=150000, pointsEarned=15, student #1 points=85
curl -i -X POST http://localhost:8080/api/sessions/1/complete \
  -H "Content-Type: application/json" -d "{\"actualHours\": 1, \"pointsUsed\": 50}"

# 5. Xác nhận lại điểm học viên đã cập nhật trong DB & doanh thu mới trên Báo cáo
curl -s http://localhost:8080/api/students
curl -s "http://localhost:8080/api/reports/summary?from=2026-12-22&to=2026-12-23"
```

**C. Kiểm tra UI (`http://localhost:5173`):**
- Nút **"Hoàn thành"** chỉ xuất hiện cho buổi `Đã xác nhận` có ngày `<= 2026-12-23` (không xuất hiện ở buổi `#5` ngày `2026-12-26`).
- Mở modal Hoàn thành cho buổi `#1`, đổi `actualHours` từ `2` xuống `1` -> thấy tổng tiền tự cập nhật về `200.000 VND`, trần điểm tối đa giảm còn `60` điểm; nhập `50` điểm -> thực trả `150.000 VND`, thưởng `15` điểm -> bấm xác nhận -> trạng thái chuyển `Đã học xong`, tiền hiển thị `150.000 VND`.
- Ở khung **Báo cáo**, nhập `from = 2026-12-12`, `to = 2026-12-21` -> hiển thị đúng `6` hoàn thành, `2` huỷ, `25%` tỷ lệ huỷ, `2.470.000 VND` doanh thu.
- Thử nhập `from > to` -> hiển thị banner lỗi đỏ rõ ràng.
- Xác nhận toàn bộ tính năng cũ (đặt buổi, lọc kết hợp, xác nhận, thêm giờ + xem lịch sử) vẫn hoạt động trơn tru.

**D. Commit Bước 3:**
- Kiểm tra `git status` sạch, không lọt `.env`, `build/`, `.gradle/`, `node_modules/`, không sửa `init.sql` hay `sample-agent.diff`.
- Commit: `feat: implement session completion with reward points, shortened-session rule, and summary report`
