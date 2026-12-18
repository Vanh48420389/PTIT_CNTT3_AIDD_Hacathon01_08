# Đặc tả nghiệp vụ hệ thống TutorHub (`SPEC.md`)

Tài liệu đặc tả chi tiết các API, lược đồ cơ sở dữ liệu bổ sung, luồng nghiệp vụ và toàn bộ trường hợp biên cho hệ thống quản lý buổi học gia sư `tutorhub-sessions`.

---

## 0. Hiện trạng hệ thống (Baseline)

Hệ thống hiện có các thành phần gốc (giữ nguyên và không làm hỏng):

- **Bảng MySQL (`database/init.sql`):** `tutors`, `students`, `sessions`.
- **API hiện có:**
  - `GET /api/health` -> `{ "ok": true, "today": "YYYY-MM-DD" }` (đọc từ `TUTORHUB_TODAY`, mặc định `2026-12-23`).
  - `GET /api/tutors` -> `{ "tutors": [...] }` (sắp xếp theo `id ASC`).
  - `GET /api/students` -> `{ "students": [...] }` (sắp xếp theo `id ASC`).
  - `GET /api/sessions?status=...` -> `{ "sessions": [...] }` (hiện đang sắp xếp sai: `sessionDate DESC, startTime DESC, id DESC`, chưa hỗ trợ lọc `studentId`).
  - `POST /api/sessions` -> tạo buổi học mới ở trạng thái `PENDING` (`201 Created`, `{ "session": {...} }`).
- **Quy ước chung:**
  - `TODAY` luôn lấy từ `SessionService.getToday()` (`TUTORHUB_TODAY`, mặc định `2026-12-23`).
  - Mọi lỗi trả JSON `{ "error": "..." }` với HTTP `400` / `404` / `409`.
  - Tiền là số nguyên VND; điểm thưởng là số nguyên (`1 điểm = 1.000 VND`).

---

## 1. Tính năng 4.1 — Sắp xếp danh sách, Lọc kết hợp & Xác nhận buổi học

### 1.1. Sửa thứ tự danh sách & Lọc theo `studentId` kết hợp `status`

- **Endpoint:** `GET /api/sessions`
- **Query parameters (đều tùy chọn):**
  - `status`: một trong `PENDING`, `CONFIRMED`, `COMPLETED`, `CANCELLED` (nếu rỗng hoặc không truyền thì không lọc theo trạng thái).
  - `studentId`: số nguyên dương (`Long > 0`) đại diện cho ID học viên (nếu rỗng hoặc không truyền thì không lọc theo học viên).
- **Quy tắc sắp xếp bắt buộc:**
  1. `session_date DESC` (ngày học giảm dần — ngày mới nhất lên trước)
  2. `start_time ASC` (cùng ngày thì giờ bắt đầu tăng dần — buổi sáng trước buổi tối)
  3. `id ASC` (cùng ngày và cùng giờ bắt đầu thì ID tăng dần)
  - Thay phương thức repository `findAllByOrderBySessionDateDescStartTimeDescIdDesc()` bằng `findAllByOrderBySessionDateDescStartTimeAscIdAsc()`.
- **Quy tắc lọc kết hợp:**
  - Chỉ truyền `status`: lọc các buổi có `session.status == status`.
  - Chỉ truyền `studentId`: lọc các buổi có `session.student.id == studentId`.
  - Truyền cả `studentId` và `status`: áp dụng đồng thời cả hai điều kiện (`AND`).
  - Không truyền tham số nào: trả toàn bộ danh sách buổi học theo đúng thứ tự sắp xếp mới.
- **Response (`200 OK`):**
  ```json
  {
    "sessions": [
      {
        "id": 1,
        "tutor": { "id": 1, "name": "Nguyen Thanh Tam", "subject": "MATH", "hourlyRate": 200000 },
        "student": { "id": 1, "name": "Nguyen Gia Huy", "weeklyHourLimit": 6, "points": 120 },
        "sessionDate": "2026-12-23",
        "startTime": "09:00",
        "endTime": "11:00",
        "hours": 2,
        "price": 400000,
        "status": "CONFIRMED",
        "extensionCount": 0,
        "extensionFee": 0,
        "pointsUsed": 0,
        "paidAmount": 0,
        "pointsEarned": 0,
        "completedDate": null
      }
    ]
  }
  ```

### 1.2. Xác nhận buổi học (`PENDING` -> `CONFIRMED`)

- **Endpoint:** `POST /api/sessions/{id}/confirm`
- **Request body:** Không cần body (nếu client gửi `{}` vẫn chấp nhận).
- **Luồng nghiệp vụ:**
  1. Tìm buổi học theo `id`. Không tồn tại -> `404`.
  2. Kiểm tra `session.status == SessionStatus.PENDING`. Nếu khác `PENDING` (`CONFIRMED`, `COMPLETED`, `CANCELLED`) -> `409`.
  3. Kiểm tra `session.sessionDate >= TODAY` (`!session.sessionDate.isBefore(getToday())`). Nếu `sessionDate < TODAY` -> `409` (buổi ngày hôm nay `sessionDate == TODAY` vẫn xác nhận được).
  4. Cập nhật `session.status = SessionStatus.CONFIRMED` và lưu vào MySQL.
- **Response (`200 OK`):**
  ```json
  {
    "session": { "...": "đối tượng TutoringSession sau khi cập nhật status = CONFIRMED" }
  }
  ```

### 1.3. Các trường hợp biên 4.1 (`400` / `404` / `409`)

| API | Tình huống | HTTP | Phản hồi `{ "error": "..." }` |
|---|---|---:|---|
| `GET /api/sessions` | `status` không thuộc `{PENDING, CONFIRMED, COMPLETED, CANCELLED}` (VD: `status=UNKNOWN`) | `400` | `Invalid status filter` |
| `GET /api/sessions` | `studentId` không phải số nguyên dương (VD: `studentId=abc`, `studentId=0`, `studentId=-1`) | `400` | `studentId must be a positive integer` |
| `GET /api/sessions` | `studentId` là số nguyên dương nhưng không tồn tại học viên trong DB | `404` | `Student not found` |
| `POST /api/sessions/{id}/confirm` | `id` không phải số nguyên hợp lệ (VD: `/api/sessions/abc/confirm`) | `400` | `Invalid id` |
| `POST /api/sessions/{id}/confirm` | Không tìm thấy buổi học với `id` | `404` | `Session not found` |
| `POST /api/sessions/{id}/confirm` | Buổi học đang ở trạng thái `CONFIRMED`, `COMPLETED` hoặc `CANCELLED` | `409` | `Only PENDING sessions can be confirmed` |
| `POST /api/sessions/{id}/confirm` | Buổi học `PENDING` nhưng có `sessionDate < TODAY` | `409` | `Cannot confirm a session in the past` |

### 1.4. Giao diện Frontend 4.1

- Bổ sung bộ lọc **Học viên** (`<select>` gồm "Tất cả học viên" + danh sách `students`) đặt cạnh bộ lọc **Trạng thái** và gọi lại `GET /api/sessions` khi một trong hai bộ lọc thay đổi.
- Bổ sung cột **Thao tác** trong bảng danh sách buổi học; hiển thị nút **"Xác nhận"** cho các dòng có `status === "PENDING"`, sau khi xác nhận thành công thì hiện thông báo (banner xanh) và làm mới danh sách (giữ nguyên bộ lọc hiện tại).

---

## 2. Tính năng 4.2 — Thêm giờ buổi học & Lưu lịch sử vào MySQL

### 2.1. Schema bảng lịch sử thêm giờ mới (`session_extensions`)

Tạo JPA Entity `com.tutorhub.model.SessionExtension` ánh xạ tới bảng `session_extensions`. Nhờ `spring.jpa.hibernate.ddl-auto=update`, Hibernate tự động tạo bảng khi Backend khởi động mà **không sửa** `database/init.sql`.

```sql
CREATE TABLE session_extensions (
  id BIGINT AUTO_INCREMENT PRIMARY KEY,
  session_id BIGINT NOT NULL,
  old_end_time TIME NOT NULL,
  new_end_time TIME NOT NULL,
  extra_hours INT NOT NULL,
  fee INT NOT NULL,
  created_date DATE NOT NULL,
  CONSTRAINT fk_session_extensions_session
    FOREIGN KEY (session_id) REFERENCES sessions(id)
);
```

- `old_end_time`: giờ kết thúc trước khi thêm (`start_time + hours_truoc_do`).
- `new_end_time`: giờ kết thúc sau khi thêm (`old_end_time + extra_hours`).
- `extra_hours`: số giờ thêm trong lần này (`1` hoặc `2`).
- `fee`: phí thêm giờ riêng của lần này (số nguyên VND).
- `created_date`: ngày hệ thống `TODAY` (`SessionService.getToday()`) lúc thực hiện thêm giờ.

### 2.2. API Thêm giờ

- **Endpoint:** `POST /api/sessions/{id}/extend`
- **Request body:**
  ```json
  {
    "extraHours": 1
  }
  ```
- **Luồng nghiệp vụ (`@Transactional`):**
  1. Kiểm tra `request != null` và `extraHours` phải là số nguyên thuộc `{1, 2}`. Nếu thiếu, `null`, không phải số nguyên (VD: `1.5`, `"1"`, `true`), hoặc giá trị khác (`0`, `-1`, `3`, ...) -> `400`.
  2. Tìm `session` theo `id`. Không tồn tại -> `404`.
  3. Kiểm tra trạng thái: chỉ cho phép thêm giờ khi `session.status` là `PENDING` hoặc `CONFIRMED`. Nếu là `COMPLETED` hoặc `CANCELLED` -> `409`.
  4. Kiểm tra ngày học: phải thỏa `session.sessionDate >= TODAY`. Nếu `session.sessionDate < TODAY` -> `409` (buổi ngày hôm nay `sessionDate == TODAY` vẫn được thêm giờ).
  5. Kiểm tra số lần thêm giờ: `session.extensionCount < 2` (tối đa **2 lần** cho mỗi buổi). Nếu `extensionCount >= 2` -> `409`. (Giới hạn 1–3 giờ của đặt buổi ban đầu **không** áp dụng khi thêm giờ; buổi sau thêm giờ có thể > 3 giờ.)
  6. Kiểm tra giờ đóng cửa **`21:00`**:
     - `oldEndTime = session.startTime.plusHours(session.hours)`
     - `oldEndHour = session.startTime.getHour() + session.hours`
     - Nếu `oldEndHour + extraHours > 21` -> `409` (đúng `21:00` vẫn hợp lệ).
  7. Kiểm tra hạn mức giờ tuần `weeklyHourLimit` của học viên:
     - Tuần tính từ **Thứ 2 đến Chủ Nhật** chứa `session.sessionDate` (`weekStart = previousOrSame(MONDAY)`, `weekEnd = weekStart + 6 ngày`).
     - Tính tổng `hours` của tất cả buổi học của `session.student` trong `[weekStart, weekEnd]` có `status != CANCELLED` (bao gồm cả số giờ hiện tại của chính `session` này).
     - Nếu `weeklyBookedHours + extraHours > student.weeklyHourLimit` -> `409` (bằng `weeklyHourLimit` vẫn hợp lệ).
  8. Tính phí thêm giờ theo **từng khung 1 giờ**:
     - Với `i = 0 .. extraHours - 1`:
       - `slotStartHour = oldEndHour + i`
       - Nếu `slotStartHour < 18`: `slotFee = tutor.hourlyRate` (100%).
       - Nếu `slotStartHour >= 18`: `slotFee = (tutor.hourlyRate * 3) / 2` (150%).
       - Cộng dồn `fee += slotFee`.
     - **Ví dụ tách khung giờ qua mốc 18:00:** buổi học đang kết thúc lúc `17:00`, gia sư có `hourlyRate = 180.000 VND`, thêm `2` giờ (`17:00–19:00`):
       - Giờ 1 (`17:00–18:00`, bắt đầu `< 18:00`): `180.000` (100%).
       - Giờ 2 (`18:00–19:00`, bắt đầu `>= 18:00`): `270.000` (150%).
       - Tổng `fee = 450.000 VND`.
  9. Cập nhật `sessions`:
     - `session.hours = session.hours + extraHours` (giữ nguyên `session.price` là tiền đặt gốc).
     - `session.extensionCount = session.extensionCount + 1`.
     - `session.extensionFee = session.extensionFee + fee`.
  10. Lưu bản ghi mới vào `session_extensions` với `oldEndTime`, `newEndTime = oldEndTime.plusHours(extraHours)`, `extraHours`, `fee`, `createdDate = getToday()`.
- **Response (`200 OK`):**
  ```json
  {
    "session": { "...": "TutoringSession đã cập nhật hours, endTime, extensionCount, extensionFee" },
    "fee": 450000,
    "history": [
      {
        "id": 1,
        "sessionId": 8,
        "oldEndTime": "17:00",
        "newEndTime": "19:00",
        "extraHours": 2,
        "fee": 450000,
        "createdDate": "2026-12-23"
      }
    ]
  }
  ```

### 2.3. API Xem lịch sử thêm giờ của một buổi học

- **Endpoint:** `GET /api/sessions/{id}/extensions`
- **Luồng nghiệp vụ:**
  1. Kiểm tra `session` theo `id`. Không tồn tại -> `404`.
  2. Lấy toàn bộ bản ghi trong `session_extensions` có `session_id = id`, sắp xếp theo `id ASC`.
- **Response (`200 OK`):**
  ```json
  {
    "history": [
      {
        "id": 1,
        "sessionId": 8,
        "oldEndTime": "17:00",
        "newEndTime": "19:00",
        "extraHours": 2,
        "fee": 450000,
        "createdDate": "2026-12-23"
      }
    ]
  }
  ```

### 2.4. Các trường hợp biên 4.2 (`400` / `404` / `409`)

| API | Tình huống | HTTP | Phản hồi `{ "error": "..." }` |
|---|---|---:|---|
| `POST /api/sessions/{id}/extend` | Body sai JSON hoặc rỗng / thiếu `extraHours` | `400` | `extraHours must be 1 or 2` / `Invalid JSON payload` |
| `POST /api/sessions/{id}/extend` | `extraHours` không thuộc `{1, 2}` (VD: `0`, `-1`, `3`) | `400` | `extraHours must be 1 or 2` |
| `POST /api/sessions/{id}/extend` | `id` không phải số nguyên hợp lệ | `400` | `Invalid session id` |
| `POST /api/sessions/{id}/extend` | Không tìm thấy buổi học | `404` | `Session not found` |
| `GET /api/sessions/{id}/extensions` | Không tìm thấy buổi học | `404` | `Session not found` |
| `POST /api/sessions/{id}/extend` | Buổi học đang ở `COMPLETED` hoặc `CANCELLED` | `409` | `Only PENDING or CONFIRMED sessions can be extended` |
| `POST /api/sessions/{id}/extend` | Buổi học có ngày trong quá khứ (`sessionDate < TODAY`) | `409` | `Cannot extend a session in the past` |
| `POST /api/sessions/{id}/extend` | Buổi học đã thêm giờ đủ 2 lần (`extensionCount >= 2`) | `409` | `Session has reached the maximum of 2 extensions` |
| `POST /api/sessions/{id}/extend` | Giờ kết thúc sau khi thêm vượt quá `21:00` (VD: kết thúc `20:00` thêm `2h` -> `22:00`, hoặc kết thúc `21:00` thêm `1h` -> `22:00`) | `409` | `Extended session cannot end after 21:00` |
| `POST /api/sessions/{id}/extend` | Tổng số giờ trong tuần T2–CN (bỏ qua `CANCELLED`) + `extraHours` > `student.weeklyHourLimit` | `409` | `Student weekly hour limit exceeded` |

### 2.5. Giao diện Frontend 4.2

- Trên các dòng buổi học có `status` là `PENDING` hoặc `CONFIRMED` và `extensionCount < 2`: hiển thị nút **"Thêm giờ"** (mở form/modal chọn `+1 giờ` hoặc `+2 giờ`, hiển thị giờ kết thúc mới dự kiến và phí thêm giờ dự kiến trước khi xác nhận).
- Hiển thị thông tin số lần thêm giờ / phí thêm giờ trên bảng và cho phép xem **lịch sử thêm giờ** (gọi `GET /api/sessions/{id}/extensions`) của buổi học.

---

## 3. Tính năng 4.3 — Hoàn thành buổi học (kèm điểm thưởng & rút ngắn buổi) & Báo cáo

### 3.1. API Hoàn thành buổi học

- **Endpoint:** `POST /api/sessions/{id}/complete`
- **Request body:**
  ```json
  {
    "pointsUsed": 50,
    "actualHours": 2
  }
  ```
  - `pointsUsed` (tùy chọn, mặc định `0`): số nguyên `>= 0`, số điểm học viên muốn dùng (`1 điểm = 1.000 VND`).
  - `actualHours` (tùy chọn, mặc định bằng `session.hours`): số nguyên từ `1` đến `session.hours` — áp dụng theo **Quy tắc tự quyết** ở Mục 5 khi gia sư dạy ít hơn số giờ đã đặt.
- **Luồng nghiệp vụ (`@Transactional`):**
  1. Kiểm tra đầu vào:
     - `pointsUsed`: nếu `null`/không truyền -> `0`. Nếu `< 0` -> `400`.
     - Tìm `session` theo `id`. Không tồn tại -> `404`.
     - Kiểm tra trạng thái: chỉ hoàn thành được khi `session.status == SessionStatus.CONFIRMED`. Nếu là `PENDING`, `COMPLETED` hoặc `CANCELLED` -> `409`.
     - Kiểm tra ngày học: phải thỏa `session.sessionDate <= TODAY` (`!session.sessionDate.isAfter(getToday())`). Nếu `session.sessionDate > TODAY` -> `409`.
     - `actualHours`: nếu `null`/không truyền -> `session.hours`. Nếu `< 1` hoặc `> session.hours` -> `400`.
  2. Tính tổng tiền buổi học (`totalAmount`):
     - **Trường hợp bình thường (`actualHours == session.hours`):**
       - `totalAmount = session.price + session.extensionFee`
     - **Trường hợp rút ngắn do gia sư (`actualHours < session.hours`):**
       - `totalAmount = actualHours * session.tutor.hourlyRate`
       - Cập nhật `session.hours = actualHours`, `session.price = totalAmount`, `session.extensionFee = 0` (không tính `extensionFee` vì buổi học bị rút ngắn dưới tổng giờ đã đặt).
  3. Kiểm tra giới hạn điểm sử dụng:
     - Trần 30% tổng tiền: `maxPointsAllowed = (int) ((totalAmount * 30L) / 100_000L)` (tương đương `floor(totalAmount * 0.30 / 1000)`).
     - Nếu `pointsUsed > maxPointsAllowed` -> `409`.
     - Nếu `pointsUsed > student.points` -> `409`.
  4. Tính thanh toán và điểm thưởng:
     - `paidAmount = totalAmount - pointsUsed * 1000` (với trường hợp bình thường: `price + extensionFee - pointsUsed * 1000`).
     - `pointsEarned = paidAmount / 10_000` (chia nguyên xuống, tương đương `floor(paidAmount / 10000)`).
  5. Cập nhật dữ liệu và lưu MySQL:
     - `student.points = student.points - pointsUsed + pointsEarned`
     - `session.status = SessionStatus.COMPLETED`
     - `session.pointsUsed = pointsUsed`
     - `session.paidAmount = paidAmount`
     - `session.pointsEarned = pointsEarned`
     - `session.completedDate = getToday()`
- **Response (`200 OK`):**
  ```json
  {
    "session": { "...": "TutoringSession đã cập nhật status = COMPLETED, paidAmount, pointsUsed, pointsEarned, completedDate, student.points mới" },
    "studentPoints": 85
  }
  ```

### 3.2. API Báo cáo tổng hợp theo khoảng thời gian

- **Endpoint:** `GET /api/reports/sessions?from=YYYY-MM-DD&to=YYYY-MM-DD` (hỗ trợ thêm alias `/api/reports/summary`)
- **Query parameters (bắt buộc):**
  - `from`: ngày bắt đầu theo định dạng `YYYY-MM-DD` (hợp lệ theo lịch).
  - `to`: ngày kết thúc theo định dạng `YYYY-MM-DD` (hợp lệ theo lịch), phải thỏa `from <= to`.
- **Luồng nghiệp vụ:**
  1. Validate `from` và `to` bằng `parseStrictDate(...)` (thiếu hoặc sai định dạng/ngày không tồn tại -> `400`).
  2. Nếu `from.isAfter(to)` -> `400`.
  3. Truy vấn tất cả buổi học có `session_date BETWEEN from AND to` (bao gồm cả hai đầu mút `from` và `to`).
     - *(Lý do lọc theo `session_date`: cả buổi `COMPLETED` lẫn `CANCELLED` đều có `session_date`, trong khi buổi `CANCELLED` có `completed_date = NULL`.)*
  4. **Chỉ đếm** các buổi có trạng thái `COMPLETED` và `CANCELLED` (bỏ qua hoàn toàn `PENDING` và `CONFIRMED`):
     - `completedCount`: số buổi `COMPLETED` trong khoảng `[from, to]`.
     - `cancelledCount`: số buổi `CANCELLED` trong khoảng `[from, to]`.
     - `totalCount = completedCount + cancelledCount`.
  5. Tính tỷ lệ huỷ (`cancellationRate`, đơn vị phần trăm, số nguyên):
     - Nếu `totalCount == 0` -> `cancellationRate = 0`.
     - Ngược lại, làm tròn số nguyên theo quy tắc half-up (`>= 0.5` làm tròn lên):
       `cancellationRate = (cancelledCount * 200 + totalCount) / (2 * totalCount)`
       *(VD: `2/7 = 28.57%` -> `29`; `1/8 = 12.5%` -> `13`; `1/3 = 33.33%` -> `33`.)*
  6. Tính doanh thu (`revenue`, số nguyên VND):
     - `revenue = tổng paidAmount của các buổi COMPLETED` trong khoảng `[from, to]` (`0` nếu không có buổi nào).
- **Response (`200 OK`):**
  ```json
  {
    "from": "2026-12-12",
    "to": "2026-12-21",
    "completedCount": 6,
    "cancelledCount": 2,
    "cancellationRate": 25,
    "revenue": 2470000
  }
  ```

### 3.3. Các trường hợp biên 4.3 (`400` / `404` / `409`)

| API | Tình huống | HTTP | Phản hồi `{ "error": "..." }` |
|---|---|---:|---|
| `POST /api/sessions/{id}/complete` | `id` không phải số nguyên hợp lệ | `400` | `Invalid session id` |
| `POST /api/sessions/{id}/complete` | `pointsUsed < 0` | `400` | `pointsUsed must be a non-negative integer` |
| `POST /api/sessions/{id}/complete` | `actualHours` được truyền nhưng `< 1` hoặc `> session.hours` | `400` | `actualHours must be between 1 and session hours` |
| `POST /api/sessions/{id}/complete` | JSON sai cú pháp | `400` | `Invalid JSON payload` |
| `POST /api/sessions/{id}/complete` | Không tìm thấy buổi học | `404` | `Session not found` |
| `POST /api/sessions/{id}/complete` | Buổi học không ở trạng thái `CONFIRMED` (`PENDING`, `COMPLETED`, `CANCELLED`) | `409` | `Only CONFIRMED sessions can be completed` |
| `POST /api/sessions/{id}/complete` | Ngày học ở tương lai (`sessionDate > TODAY`) | `409` | `Cannot complete a session scheduled after today` |
| `POST /api/sessions/{id}/complete` | `pointsUsed` vượt trần 30% của `totalAmount` | `409` | `pointsUsed exceeds 30% of the total session amount` |
| `POST /api/sessions/{id}/complete` | `pointsUsed` lớn hơn điểm hiện có của học viên (`student.points`) | `409` | `Student does not have enough points` |
| `GET /api/reports/sessions` | Thiếu `from` hoặc thiếu `to` | `400` | `from is required` / `to is required` |
| `GET /api/reports/sessions` | `from` hoặc `to` sai định dạng `YYYY-MM-DD` hoặc ngày không hợp lệ (VD: `2026-02-30`) | `400` | `from must be a valid YYYY-MM-DD date` / `... is not a valid calendar date` |
| `GET /api/reports/sessions` | `from > to` | `400` | `from must be on or before to` |
| `GET /api/reports/sessions` | Khoảng `[from, to]` không có buổi `COMPLETED`/`CANCELLED` nào | `200` | `completedCount: 0, cancelledCount: 0, cancellationRate: 0, revenue: 0` |

### 3.4. Giao diện Frontend 4.3

- Trên các dòng buổi học có `status === "CONFIRMED"` và `sessionDate <= today`: hiển thị nút **"Hoàn thành"**.
- Khi bấm **"Hoàn thành"**, mở modal/form Hoàn thành buổi cho phép nhân viên nhập:
  - **Số giờ thực dạy (`actualHours`)**: mặc định bằng `session.hours`, giá trị nguyên từ `1` đến `session.hours` (kèm ghi chú nếu rút ngắn hơn số giờ đã đặt thì tiền tính lại theo `actualHours * hourlyRate` và không tính phí thêm giờ).
  - **Số điểm sử dụng (`pointsUsed`)**: mặc định `0`, hiển thị rõ điểm hiện có của học viên, mức điểm tối đa được dùng (`min(student.points, floor(totalAmount * 0.30 / 1000))`), số tiền phải thanh toán dự kiến và điểm thưởng nhận được dự kiến.
- Sau khi hoàn thành buổi học, làm mới cả danh sách buổi học lẫn danh sách học viên (để cập nhật số điểm mới của học viên) và cập nhật lại báo cáo nếu đang hiển thị.
- Bổ sung khối **Báo cáo theo khoảng thời gian** (nhập ngày `Từ ngày (from)` và `Đến ngày (to)`, nút **Xem báo cáo**): hiển thị rõ số buổi hoàn thành, số buổi huỷ, tỷ lệ huỷ (`%`) và tổng doanh thu (`VND`).

---

## 4. Phạm vi không làm (Out of Scope)

Những nội dung sau **không thuộc phạm vi** triển khai và sẽ không được thực hiện:

1. **Không làm chức năng đăng nhập / phân quyền** (authentication, authorization, JWT, tài khoản nhân viên/học viên/gia sư).
2. **Không sửa tệp `tutorhub-sessions/database/init.sql` gốc** (giữ nguyên dữ liệu mẫu và kịch bản reset DB).
3. **Không sửa tệp `sample-agent.diff`** ở thư mục gốc repository.
4. **Không làm chức năng huỷ buổi học (`CANCELLED`)** hoặc đổi trạng thái ngược lại từ `CONFIRMED`/`COMPLETED`/`CANCELLED`.
5. **Không làm chức năng sửa lịch buổi học đã đặt** (đổi gia sư, đổi học viên, đổi ngày học hoặc đổi giờ bắt đầu).
6. **Không làm CRUD quản lý Gia sư / Học viên** (thêm, sửa, xoá gia sư hoặc học viên; chỉ cập nhật tự động `students.points` khi hoàn thành buổi).
7. **Không tích hợp cổng thanh toán trực tuyến**, xuất báo cáo PDF/Excel hoặc gửi email/thông báo đẩy.

---

## 5. Quy tắc tự quyết — Rút ngắn buổi học do gia sư

### 5.1. Câu hỏi nghiệp vụ
Xử lý như thế nào khi buổi học đã được xác nhận (`CONFIRMED`) nhưng gia sư dạy thực tế ít hơn số giờ đã đặt (ví dụ: đặt 2 giờ nhưng gia sư chỉ dạy được 1 giờ)?

### 5.2. Quyết định thiết kế
- Cho phép nhân viên nhập trường tùy chọn **`actualHours`** (số giờ thực dạy) ngay trong modal/form **Hoàn thành buổi** (`POST /api/sessions/{id}/complete`):
  - Nếu bỏ trống hoặc `null`, hệ thống mặc định `actualHours = session.hours` (giữ nguyên toàn bộ công thức thanh toán chuẩn `price + extensionFee`).
  - Nếu có nhập, `actualHours` phải là số nguyên thỏa `1 <= actualHours <= session.hours` (sai miền trả `400 Bad Request`).
- Khi **`actualHours < session.hours`**:
  - Tổng tiền buổi học được tính lại dựa trên số giờ thực dạy: `totalAmount = actualHours * tutor.hourlyRate`.
  - **Không tính `extensionFee`** (`extensionFee` đặt lại về `0`) vì buổi học thực tế không dùng đến giờ thêm mà bị rút ngắn xuống dưới tổng số giờ đã đặt.
  - Cập nhật `session.hours = actualHours` (do đó `endTime` tự động phản ánh giờ kết thúc thực tế) và `session.price = totalAmount`.
  - Trần sử dụng điểm **30%** (`floor(totalAmount * 0.30 / 1000)`), số tiền phải trả (`paidAmount = totalAmount - pointsUsed * 1000`) và điểm tích lũy mới (`pointsEarned = floor(paidAmount / 10000)`) đều được tính trên **`totalAmount` mới** này.

### 5.3. Lý do
- Đảm bảo **công bằng cho học viên** khi lỗi cắt ngắn buổi học thuộc về phía gia sư: học viên chỉ trả tiền đúng cho số giờ thực học và không phải chịu phụ phí thêm giờ.
- Giữ quy trình vận hành đơn giản cho nhân viên trực quầy: xử lý ngay tại bước chốt hoàn thành buổi học mà không cần thêm luồng chỉnh sửa lịch hay hoàn tiền phức tạp, đồng thời không làm thay đổi cấu trúc bảng `sessions` gốc.

### 5.4. Ca kiểm cụ thể (Input & Expected Output)

**Bối cảnh dữ liệu đầu vào** (dựa trên buổi học `#1` trong `init.sql`, `TUTORHUB_TODAY = 2026-12-23`):
- Buổi học `#1`: Gia sư `#1` (`Nguyen Thanh Tam`, `hourlyRate = 200.000 VND/giờ`), Học viên `#1` (`Nguyen Gia Huy`, `points = 120`), `sessionDate = 2026-12-23`, `startTime = 09:00`, `hours = 2`, `price = 400.000`, `extensionFee = 0`, `status = CONFIRMED`.
- Gia sư chỉ dạy thực tế `1` giờ thay vì `2` giờ; học viên muốn dùng `50` điểm thưởng.

**Ca kiểm 1 — Rút ngắn buổi học hợp lệ (Happy Path):**
- **Input:**
  ```http
  POST /api/sessions/1/complete
  Content-Type: application/json

  {
    "actualHours": 1,
    "pointsUsed": 50
  }
  ```
- **Diễn giải tính toán:**
  - `actualHours = 1 < 2` -> `totalAmount = 1 * 200.000 = 200.000 VND`, `extensionFee = 0`.
  - Trần điểm tối đa = `floor(200.000 * 30% / 1.000) = 60` điểm. Vì `50 <= 60` và `50 <= 120` (điểm học viên) -> hợp lệ.
  - `paidAmount = 200.000 - 50 * 1.000 = 150.000 VND`.
  - `pointsEarned = floor(150.000 / 10.000) = 15` điểm.
  - Điểm mới của học viên `#1` = `120 - 50 + 15 = 85` điểm.
- **Expected Output (`200 OK`):**
  ```json
  {
    "session": {
      "id": 1,
      "sessionDate": "2026-12-23",
      "startTime": "09:00",
      "endTime": "10:00",
      "hours": 1,
      "price": 200000,
      "status": "COMPLETED",
      "extensionCount": 0,
      "extensionFee": 0,
      "pointsUsed": 50,
      "paidAmount": 150000,
      "pointsEarned": 15,
      "completedDate": "2026-12-23",
      "student": {
        "id": 1,
        "name": "Nguyen Gia Huy",
        "weeklyHourLimit": 6,
        "points": 85
      }
    }
  }
  ```

**Ca kiểm 2 — Kiểm chứng trần 30% theo tổng tiền mới (Edge Case `409`):**
- **Input:** Trên cùng buổi `#1` (chưa hoàn thành), gửi `{ "actualHours": 1, "pointsUsed": 70 }`.
- **Expected Output (`409 Conflict`):** `{ "error": "pointsUsed exceeds 30% of the total session amount" }` (vì 70 điểm vượt trần 60 điểm của `200.000 VND`, dù nhỏ hơn trần 120 điểm của `400.000 VND` cũ).
