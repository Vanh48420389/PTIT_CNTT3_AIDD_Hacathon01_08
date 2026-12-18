# PHIẾU NỘP BÀI – HACKATHON 01

- **Mã đề:** 08
- **Họ và tên:** Đoàn Việt Anh
- **Lớp:** CNTT3
- **Link repository GitHub:** https://github.com/Vanh48420389/PTIT_CNTT3_AIDD_Hacathon01_08
- **Hệ điều hành:** Windows
- **Phiên bản Java, Node.js:** Java 23.0.1 (build 23.0.1+11-39; Gradle toolchain Java 17.0.21.1), Node.js v24.11.1

---

## 1. Tài liệu chuẩn bị trước khi giao việc cho agent (mục 4.5)

Ghi đường dẫn các tệp quy ước dự án, đặc tả và kế hoạch trong repository (giảng viên chấm trực tiếp trên các tệp này). Ghi rõ tệp và mục chứa quyết định của bạn về trường hợp buổi học bị rút ngắn do gia sư (mục 4.3):

```text
- Quy ước dự án: CONVENTIONS.md
- Đặc tả nghiệp vụ chi tiết: SPEC.md
- Kế hoạch thực hiện (3 bước kèm kiểm chứng): PLAN.md
- Quyết định xử lý trường hợp buổi học bị rút ngắn do gia sư (mục 4.3):
  Tệp SPEC.md — Mục "## 5. Quy tắc tự quyết — Rút ngắn buổi học do gia sư"
  (cùng đặc tả chi tiết API và công thức tính toán tại Mục "## 3. Tính năng 4.3" -> "### 3.1. API Hoàn thành buổi học").
```

---

## 2. Bằng chứng chạy thật – mục 4.1 (Thứ tự danh sách, lọc theo học viên, xác nhận buổi)

Ghi đầu vào và kết quả chạy thật: ca thành công và ca lỗi (VD: thứ tự các buổi ngày `2026-12-23`, lọc học viên 3, `studentId` sai, học viên không tồn tại, xác nhận buổi đã qua, xác nhận buổi không tồn tại).

```shell
# 1. Kiểm tra thứ tự sắp xếp ngày 2026-12-23 (ngày giảm -> giờ bắt đầu tăng -> id tăng)
(Invoke-RestMethod "http://localhost:8080/api/sessions").sessions | Where-Object { $_.sessionDate -eq "2026-12-23" } | Select-Object id, sessionDate, startTime, endTime, status | ConvertTo-Json -Compress

# 2. Lọc theo học viên 3 và lọc kết hợp học viên 3 + trạng thái PENDING
curl.exe -s -w "`nHTTP %{http_code}`n" "http://localhost:8080/api/sessions?studentId=3"
curl.exe -s -w "`nHTTP %{http_code}`n" "http://localhost:8080/api/sessions?studentId=3&status=PENDING"

# 3. studentId sai định dạng / không nguyên dương (400) và học viên không tồn tại (404)
curl.exe -s -w "`nHTTP %{http_code}`n" "http://localhost:8080/api/sessions?studentId=abc"
curl.exe -s -w "`nHTTP %{http_code}`n" "http://localhost:8080/api/sessions?studentId=0"
curl.exe -s -w "`nHTTP %{http_code}`n" "http://localhost:8080/api/sessions?studentId=999"

# 4. Xác nhận buổi thành công (#2 ngày hôm nay 2026-12-23, PENDING -> CONFIRMED)
curl.exe -s -w "`nHTTP %{http_code}`n" -X POST "http://localhost:8080/api/sessions/2/confirm"

# 5. Xác nhận buổi đã qua (#19 ngày 2026-12-20 -> 409), buổi đã huỷ (#9 CANCELLED -> 409), không tồn tại (#999 -> 404)
curl.exe -s -w "`nHTTP %{http_code}`n" -X POST "http://localhost:8080/api/sessions/19/confirm"
curl.exe -s -w "`nHTTP %{http_code}`n" -X POST "http://localhost:8080/api/sessions/9/confirm"
curl.exe -s -w "`nHTTP %{http_code}`n" -X POST "http://localhost:8080/api/sessions/999/confirm"
```

```text
=== 4.1.1 ORDER 2026-12-23 ===
[{"id":1,"sessionDate":"2026-12-23","startTime":"09:00","endTime":"11:00","status":"CONFIRMED"},{"id":3,"sessionDate":"2026-12-23","startTime":"09:00","endTime":"10:00","status":"PENDING"},{"id":2,"sessionDate":"2026-12-23","startTime":"18:00","endTime":"20:00","status":"PENDING"}]

=== 4.1.2 FILTER studentId=3 ===
{"sessions":[{"id":7,"tutor":{"id":1,"name":"Nguyen Thanh Tam","subject":"MATH","hourlyRate":200000},"student":{"id":3,"name":"Le Bao Anh","weeklyHourLimit":6,"points":0},"sessionDate":"2026-12-28","startTime":"10:00","hours":3,"price":200000,"status":"PENDING","extensionCount":2,"extensionFee":400000,"pointsUsed":0,"paidAmount":0,"pointsEarned":0,"completedDate":null,"endTime":"13:00"},{"id":3,"tutor":{"id":5,"name":"Vu Duc Minh","subject":"CODING","hourlyRate":250000},"student":{"id":3,"name":"Le Bao Anh","weeklyHourLimit":6,"points":0},"sessionDate":"2026-12-23","startTime":"09:00","hours":1,"price":250000,"status":"PENDING","extensionCount":0,"extensionFee":0,"pointsUsed":0,"paidAmount":0,"pointsEarned":0,"completedDate":null,"endTime":"10:00"},{"id":11,"tutor":{"id":4,"name":"Ta Minh Quan","subject":"ENGLISH","hourlyRate":150000},"student":{"id":3,"name":"Le Bao Anh","weeklyHourLimit":6,"points":0},"sessionDate":"2026-12-21","startTime":"16:00","hours":2,"price":300000,"status":"COMPLETED","extensionCount":0,"extensionFee":0,"pointsUsed":0,"paidAmount":300000,"pointsEarned":30,"completedDate":"2026-12-21","endTime":"18:00"},{"id":19,"tutor":{"id":3,"name":"Le Hoang Phuc","subject":"ENGLISH","hourlyRate":180000},"student":{"id":3,"name":"Le Bao Anh","weeklyHourLimit":6,"points":0},"sessionDate":"2026-12-20","startTime":"18:00","hours":1,"price":180000,"status":"PENDING","extensionCount":0,"extensionFee":0,"pointsUsed":0,"paidAmount":0,"pointsEarned":0,"completedDate":null,"endTime":"19:00"},{"id":15,"tutor":{"id":2,"name":"Tran Bao Ngoc","subject":"MATH","hourlyRate":160000},"student":{"id":3,"name":"Le Bao Anh","weeklyHourLimit":6,"points":0},"sessionDate":"2026-12-16","startTime":"14:00","hours":2,"price":320000,"status":"COMPLETED","extensionCount":0,"extensionFee":0,"pointsUsed":0,"paidAmount":320000,"pointsEarned":32,"completedDate":"2026-12-16","endTime":"16:00"}]}
HTTP 200

=== 4.1.3 FILTER studentId=3&status=PENDING ===
{"sessions":[{"id":7,"tutor":{"id":1,"name":"Nguyen Thanh Tam","subject":"MATH","hourlyRate":200000},"student":{"id":3,"name":"Le Bao Anh","weeklyHourLimit":6,"points":0},"sessionDate":"2026-12-28","startTime":"10:00","hours":3,"price":200000,"status":"PENDING","extensionCount":2,"extensionFee":400000,"pointsUsed":0,"paidAmount":0,"pointsEarned":0,"completedDate":null,"endTime":"13:00"},{"id":3,"tutor":{"id":5,"name":"Vu Duc Minh","subject":"CODING","hourlyRate":250000},"student":{"id":3,"name":"Le Bao Anh","weeklyHourLimit":6,"points":0},"sessionDate":"2026-12-23","startTime":"09:00","hours":1,"price":250000,"status":"PENDING","extensionCount":0,"extensionFee":0,"pointsUsed":0,"paidAmount":0,"pointsEarned":0,"completedDate":null,"endTime":"10:00"},{"id":19,"tutor":{"id":3,"name":"Le Hoang Phuc","subject":"ENGLISH","hourlyRate":180000},"student":{"id":3,"name":"Le Bao Anh","weeklyHourLimit":6,"points":0},"sessionDate":"2026-12-20","startTime":"18:00","hours":1,"price":180000,"status":"PENDING","extensionCount":0,"extensionFee":0,"pointsUsed":0,"paidAmount":0,"pointsEarned":0,"completedDate":null,"endTime":"19:00"}]}
HTTP 200

=== 4.1.4 BAD studentId=abc ===
{"error":"studentId must be a positive integer"}
HTTP 400

=== 4.1.5 BAD studentId=0 ===
{"error":"studentId must be a positive integer"}
HTTP 400

=== 4.1.6 NOT FOUND studentId=999 ===
{"error":"Student not found"}
HTTP 404

=== 4.1.7 CONFIRM #2 (TODAY PENDING -> CONFIRMED) ===
{"session":{"id":2,"tutor":{"id":3,"name":"Le Hoang Phuc","subject":"ENGLISH","hourlyRate":180000},"student":{"id":2,"name":"Tran Minh Chau","weeklyHourLimit":8,"points":40},"sessionDate":"2026-12-23","startTime":"18:00","hours":2,"price":360000,"status":"CONFIRMED","extensionCount":0,"extensionFee":0,"pointsUsed":0,"paidAmount":0,"pointsEarned":0,"completedDate":null,"endTime":"20:00"}}
HTTP 200

=== 4.1.8 CONFIRM #19 (PAST PENDING -> 409) ===
{"error":"Cannot confirm a session in the past"}
HTTP 409

=== 4.1.9 CONFIRM #9 (CANCELLED -> 409) ===
{"error":"Only PENDING sessions can be confirmed"}
HTTP 409

=== 4.1.10 CONFIRM #999 (NOT FOUND -> 404) ===
{"error":"Session not found"}
HTTP 404
```

---

## 3. Bằng chứng chạy thật – mục 4.2 (Thêm giờ và lịch sử)

Ghi các ca: giờ thêm trước 18:00, giờ thêm vắt qua mốc 18:00, buổi dài hơn 3 giờ sau khi thêm, kết thúc đúng 21:00, kết thúc sau 21:00, vượt hạn mức giờ/tuần, thêm giờ lần 3, số giờ thêm sai, buổi đã qua, xem lịch sử.

```shell
# 1. Giờ thêm trước 18:00 (100%): buổi #3 (09:00-10:00, tutor rate 250k) thêm +1h -> 10:00-11:00, fee=250000
curl.exe -s -w "`nHTTP %{http_code}`n" -X POST "http://localhost:8080/api/sessions/3/extend" -H "Content-Type: application/json" -d '{\"extraHours\":1}'

# 2. Giờ thêm vắt qua mốc 18:00 (100% + 150%) & buổi dài hơn 3 giờ sau khi thêm (hours=4): buổi #8 (15:00-17:00, tutor rate 180k) thêm +2h
curl.exe -s -w "`nHTTP %{http_code}`n" -X POST "http://localhost:8080/api/sessions/8/extend" -H "Content-Type: application/json" -d '{\"extraHours\":2}'

# 3. Kết thúc đúng 21:00 (150%, đồng thời chạm đúng hạn mức tuần 8/8h): buổi #6 (19:00-20:00, tutor rate 220k) thêm +1h
curl.exe -s -w "`nHTTP %{http_code}`n" -X POST "http://localhost:8080/api/sessions/6/extend" -H "Content-Type: application/json" -d '{\"extraHours\":1}'

# 4. Kết thúc sau 21:00 (#20 đang 20:00-21:00 -> 409)
curl.exe -s -w "`nHTTP %{http_code}`n" -X POST "http://localhost:8080/api/sessions/20/extend" -H "Content-Type: application/json" -d '{\"extraHours\":1}'

# 5. Vượt hạn mức giờ/tuần (#1 của student #1 đã đủ 6/6h tuần 21-27/12, bỏ qua #9 CANCELLED -> 409)
curl.exe -s -w "`nHTTP %{http_code}`n" -X POST "http://localhost:8080/api/sessions/1/extend" -H "Content-Type: application/json" -d '{\"extraHours\":1}'

# 6. Thêm giờ lần 3 (#7 đã có extensionCount=2 -> 409)
curl.exe -s -w "`nHTTP %{http_code}`n" -X POST "http://localhost:8080/api/sessions/7/extend" -H "Content-Type: application/json" -d '{\"extraHours\":1}'

# 7. Số giờ thêm sai (#8 với extraHours=3 và 1.5 -> 400)
curl.exe -s -w "`nHTTP %{http_code}`n" -X POST "http://localhost:8080/api/sessions/8/extend" -H "Content-Type: application/json" -d '{\"extraHours\":3}'
curl.exe -s -w "`nHTTP %{http_code}`n" -X POST "http://localhost:8080/api/sessions/8/extend" -H "Content-Type: application/json" -d '{\"extraHours\":1.5}'

# 8. Buổi đã qua (#10 ngày 2026-12-22 < 2026-12-23 -> 409)
curl.exe -s -w "`nHTTP %{http_code}`n" -X POST "http://localhost:8080/api/sessions/10/extend" -H "Content-Type: application/json" -d '{\"extraHours\":1}'

# 9. Xem lịch sử thêm giờ lưu trong MySQL (bảng session_extensions)
curl.exe -s -w "`nHTTP %{http_code}`n" "http://localhost:8080/api/sessions/8/extensions"
```

```text
=== 4.2.1 BEFORE 18:00 (#3 +1h -> 10:00-11:00, fee=250000) ===
{"session":{"id":3,"tutor":{"id":5,"name":"Vu Duc Minh","subject":"CODING","hourlyRate":250000},"student":{"id":3,"name":"Le Bao Anh","weeklyHourLimit":6,"points":0},"sessionDate":"2026-12-23","startTime":"09:00","hours":2,"price":250000,"status":"PENDING","extensionCount":1,"extensionFee":250000,"pointsUsed":0,"paidAmount":0,"pointsEarned":0,"completedDate":null,"endTime":"11:00"},"fee":250000,"history":[{"id":1,"sessionId":3,"oldEndTime":"10:00","newEndTime":"11:00","extraHours":1,"fee":250000,"createdDate":"2026-12-23"}]}
HTTP 200

=== 4.2.2 CROSS 18:00 & >3 HOURS (#8 +2h -> 17:00-19:00, hours=4, fee=450000) ===
{"session":{"id":8,"tutor":{"id":3,"name":"Le Hoang Phuc","subject":"ENGLISH","hourlyRate":180000},"student":{"id":4,"name":"Pham Quoc Khanh","weeklyHourLimit":10,"points":300},"sessionDate":"2026-12-27","startTime":"15:00","hours":4,"price":360000,"status":"CONFIRMED","extensionCount":1,"extensionFee":450000,"pointsUsed":0,"paidAmount":0,"pointsEarned":0,"completedDate":null,"endTime":"19:00"},"fee":450000,"history":[{"id":2,"sessionId":8,"oldEndTime":"17:00","newEndTime":"19:00","extraHours":2,"fee":450000,"createdDate":"2026-12-23"}]}
HTTP 200

=== 4.2.3 EXACT 21:00 (#6 +1h -> 20:00-21:00, fee=330000) ===
{"session":{"id":6,"tutor":{"id":6,"name":"Do Khanh Linh","subject":"CODING","hourlyRate":220000},"student":{"id":2,"name":"Tran Minh Chau","weeklyHourLimit":8,"points":40},"sessionDate":"2026-12-24","startTime":"19:00","hours":2,"price":220000,"status":"CONFIRMED","extensionCount":1,"extensionFee":330000,"pointsUsed":0,"paidAmount":0,"pointsEarned":0,"completedDate":null,"endTime":"21:00"},"fee":330000,"history":[{"id":3,"sessionId":6,"oldEndTime":"20:00","newEndTime":"21:00","extraHours":1,"fee":330000,"createdDate":"2026-12-23"}]}
HTTP 200

=== 4.2.4 AFTER 21:00 (#20 +1h -> 409) ===
{"error":"Extended session cannot end after 21:00"}
HTTP 409

=== 4.2.5 EXCEED WEEKLY LIMIT (#1 +1h -> 409) ===
{"error":"Student weekly hour limit exceeded"}
HTTP 409

=== 4.2.6 3RD EXTENSION (#7 +1h -> 409) ===
{"error":"Session has reached the maximum of 2 extensions"}
HTTP 409

=== 4.2.7 INVALID extraHours=3 (#8 -> 400) ===
{"error":"extraHours must be integer 1 or 2"}
HTTP 400

=== 4.2.8 INVALID extraHours=1.5 (#8 -> 400) ===
{"error":"extraHours must be integer 1 or 2"}
HTTP 400

=== 4.2.9 PAST SESSION (#10 +1h -> 409) ===
{"error":"Cannot extend a session in the past"}
HTTP 409

=== 4.2.10 VIEW HISTORY (#8 extensions from MySQL) ===
{"history":[{"id":2,"sessionId":8,"oldEndTime":"17:00","newEndTime":"19:00","extraHours":2,"fee":450000,"createdDate":"2026-12-23"}]}
HTTP 200
```

---

## 4. Bằng chứng chạy thật – mục 4.3 (Hoàn thành buổi, điểm thưởng và báo cáo)

Ghi các ca: hoàn thành không dùng điểm, dùng điểm, dùng đúng mức tối đa, dùng quá 30%, dùng quá số điểm đang có, số điểm sai, buổi chưa tới ngày, buổi rút ngắn do gia sư (theo quyết định của bạn), báo cáo một khoảng ngày, báo cáo sai tham số.

```shell
# 1. Báo cáo khoảng ngày (2026-12-12..2026-12-21 và ca làm tròn half-up 2026-12-15..2026-12-21)
curl.exe -s -w "`nHTTP %{http_code}`n" "http://localhost:8080/api/reports/sessions?from=2026-12-12&to=2026-12-21"
curl.exe -s -w "`nHTTP %{http_code}`n" "http://localhost:8080/api/reports/sessions?from=2026-12-15&to=2026-12-21"

# 2. Báo cáo sai tham số (from > to và ngày không hợp lệ -> 400)
curl.exe -s -w "`nHTTP %{http_code}`n" "http://localhost:8080/api/reports/sessions?from=2026-12-25&to=2026-12-20"
curl.exe -s -w "`nHTTP %{http_code}`n" "http://localhost:8080/api/reports/sessions?from=2026-02-30&to=2026-12-23"

# 3. Buổi chưa tới ngày (#5 ngày 2026-12-26 > 2026-12-23 -> 409)
curl.exe -s -w "`nHTTP %{http_code}`n" -X POST "http://localhost:8080/api/sessions/5/complete" -H "Content-Type: application/json" -d '{\"pointsUsed\":0}'

# 4. Số điểm sai (#1 với pointsUsed=-5 và 1.5 -> 400)
curl.exe -s -w "`nHTTP %{http_code}`n" -X POST "http://localhost:8080/api/sessions/1/complete" -H "Content-Type: application/json" -d '{\"pointsUsed\":-5}'
curl.exe -s -w "`nHTTP %{http_code}`n" -X POST "http://localhost:8080/api/sessions/1/complete" -H "Content-Type: application/json" -d '{\"pointsUsed\":1.5}'

# 5. Dùng quá 30% (#1 tổng 400k -> trần 120 điểm, thử 121 -> 409) & dùng quá điểm đang có (#10 student #2 có 40 điểm, thử 50 -> 409)
curl.exe -s -w "`nHTTP %{http_code}`n" -X POST "http://localhost:8080/api/sessions/1/complete" -H "Content-Type: application/json" -d '{\"pointsUsed\":121}'
curl.exe -s -w "`nHTTP %{http_code}`n" -X POST "http://localhost:8080/api/sessions/10/complete" -H "Content-Type: application/json" -d '{\"pointsUsed\":50}'

# 6. Hoàn thành không dùng điểm (#3 sau khi confirm: price=250k + extensionFee=250k = 500k, pointsUsed=0)
curl.exe -s -w "`nHTTP %{http_code}`n" -X POST "http://localhost:8080/api/sessions/3/confirm"
curl.exe -s -w "`nHTTP %{http_code}`n" -X POST "http://localhost:8080/api/sessions/3/complete" -H "Content-Type: application/json" -d '{}'

# 7. Hoàn thành dùng đúng mức tối đa 30% (#1 tổng 400k, student #1 có 120 điểm, dùng 120 điểm)
curl.exe -s -w "`nHTTP %{http_code}`n" -X POST "http://localhost:8080/api/sessions/1/complete" -H "Content-Type: application/json" -d '{\"pointsUsed\":120}'

# 8. Hoàn thành buổi rút ngắn do gia sư theo quy tắc tự quyết (#2 đặt 2h rate 180k, actualHours=1 -> total=180k, dùng 20 điểm)
curl.exe -s -w "`nHTTP %{http_code}`n" -X POST "http://localhost:8080/api/sessions/2/complete" -H "Content-Type: application/json" -d '{\"actualHours\":1,\"pointsUsed\":20}'

# 9. Hoàn thành dùng điểm (#10 tổng 500k, student #2 còn 36 điểm -> dùng 20 điểm -> paidAmount=480k, +48 điểm -> 64 điểm)
curl.exe -s -w "`nHTTP %{http_code}`n" -X POST "http://localhost:8080/api/sessions/10/complete" -H "Content-Type: application/json" -d '{\"pointsUsed\":20}'

# 10. Báo cáo cập nhật sau khi hoàn thành 4 buổi ngày 2026-12-22..2026-12-23
curl.exe -s -w "`nHTTP %{http_code}`n" "http://localhost:8080/api/reports/sessions?from=2026-12-22&to=2026-12-23"

# 11. Các ca lỗi biên bổ sung: không tồn tại (#999 -> 404), sai trạng thái (#4 PENDING -> 409), và chặn confirm/extend sau COMPLETED (#1 -> 409)
curl.exe -s -w "`nHTTP %{http_code}`n" -X POST "http://localhost:8080/api/sessions/999/complete" -H "Content-Type: application/json" -d '{\"pointsUsed\":0}'
curl.exe -s -w "`nHTTP %{http_code}`n" -X POST "http://localhost:8080/api/sessions/4/complete" -H "Content-Type: application/json" -d '{\"pointsUsed\":0}'
curl.exe -s -w "`nHTTP %{http_code}`n" -X POST "http://localhost:8080/api/sessions/1/confirm"
curl.exe -s -w "`nHTTP %{http_code}`n" -X POST "http://localhost:8080/api/sessions/1/extend" -H "Content-Type: application/json" -d '{\"extraHours\":1}'
```

```text
=== 4.3.1 REPORT 2026-12-12..2026-12-21 ===
{"from":"2026-12-12","to":"2026-12-21","completedCount":6,"cancelledCount":2,"cancellationRate":25,"revenue":2470000}
HTTP 200

=== 4.3.2 REPORT 2026-12-15..2026-12-21 (ROUND HALF-UP 2/7=29%) ===
{"from":"2026-12-15","to":"2026-12-21","completedCount":5,"cancelledCount":2,"cancellationRate":29,"revenue":2030000}
HTTP 200

=== 4.3.3 REPORT BAD PARAMS (from > to -> 400) ===
{"error":"from must be on or before to"}
HTTP 400

=== 4.3.4 REPORT BAD DATE (2026-02-30 -> 400) ===
{"error":"from is not a valid calendar date"}
HTTP 400

=== 4.3.5 COMPLETE FUTURE SESSION (#5 -> 409) ===
{"error":"Cannot complete a session scheduled after today"}
HTTP 409

=== 4.3.6 INVALID pointsUsed=-5 (#1 -> 400) ===
{"error":"pointsUsed must be a non-negative integer"}
HTTP 400

=== 4.3.7 INVALID pointsUsed=1.5 (#1 -> 400) ===
{"error":"pointsUsed must be a non-negative integer"}
HTTP 400

=== 4.3.8 EXCEED 30% CAP (#1 pointsUsed=121 -> 409) ===
{"error":"pointsUsed exceeds 30% of the total session amount"}
HTTP 409

=== 4.3.9 EXCEED STUDENT POINTS (#10 pointsUsed=50 > 40 -> 409) ===
{"error":"Student does not have enough points"}
HTTP 409

=== 4.3.10 COMPLETE NO POINTS (#3 confirm then complete {}) ===
{"session":{"id":3,"tutor":{"id":5,"name":"Vu Duc Minh","subject":"CODING","hourlyRate":250000},"student":{"id":3,"name":"Le Bao Anh","weeklyHourLimit":6,"points":0},"sessionDate":"2026-12-23","startTime":"09:00","hours":2,"price":250000,"status":"CONFIRMED","extensionCount":1,"extensionFee":250000,"pointsUsed":0,"paidAmount":0,"pointsEarned":0,"completedDate":null,"endTime":"11:00"}}
HTTP 200
{"session":{"id":3,"tutor":{"id":5,"name":"Vu Duc Minh","subject":"CODING","hourlyRate":250000},"student":{"id":3,"name":"Le Bao Anh","weeklyHourLimit":6,"points":50},"sessionDate":"2026-12-23","startTime":"09:00","hours":2,"price":250000,"status":"COMPLETED","extensionCount":1,"extensionFee":250000,"pointsUsed":0,"paidAmount":500000,"pointsEarned":50,"completedDate":"2026-12-23","endTime":"11:00"},"studentPoints":50}
HTTP 200

=== 4.3.11 COMPLETE MAX 30% POINTS (#1 pointsUsed=120) ===
{"session":{"id":1,"tutor":{"id":1,"name":"Nguyen Thanh Tam","subject":"MATH","hourlyRate":200000},"student":{"id":1,"name":"Nguyen Gia Huy","weeklyHourLimit":6,"points":28},"sessionDate":"2026-12-23","startTime":"09:00","hours":2,"price":400000,"status":"COMPLETED","extensionCount":0,"extensionFee":0,"pointsUsed":120,"paidAmount":280000,"pointsEarned":28,"completedDate":"2026-12-23","endTime":"11:00"},"studentPoints":28}
HTTP 200

=== 4.3.12 SHORTENED BY TUTOR (#2 actualHours=1, pointsUsed=20) ===
{"session":{"id":2,"tutor":{"id":3,"name":"Le Hoang Phuc","subject":"ENGLISH","hourlyRate":180000},"student":{"id":2,"name":"Tran Minh Chau","weeklyHourLimit":8,"points":36},"sessionDate":"2026-12-23","startTime":"18:00","hours":1,"price":180000,"status":"COMPLETED","extensionCount":0,"extensionFee":0,"pointsUsed":20,"paidAmount":160000,"pointsEarned":16,"completedDate":"2026-12-23","endTime":"19:00"},"studentPoints":36}
HTTP 200

=== 4.3.13 COMPLETE WITH POINTS (#10 pointsUsed=20) ===
{"session":{"id":10,"tutor":{"id":5,"name":"Vu Duc Minh","subject":"CODING","hourlyRate":250000},"student":{"id":2,"name":"Tran Minh Chau","weeklyHourLimit":8,"points":64},"sessionDate":"2026-12-22","startTime":"18:00","hours":2,"price":500000,"status":"COMPLETED","extensionCount":0,"extensionFee":0,"pointsUsed":20,"paidAmount":480000,"pointsEarned":48,"completedDate":"2026-12-23","endTime":"20:00"},"studentPoints":64}
HTTP 200

=== 4.3.14 REPORT AFTER COMPLETIONS (2026-12-22..2026-12-23) ===
{"from":"2026-12-22","to":"2026-12-23","completedCount":4,"cancelledCount":0,"cancellationRate":0,"revenue":1420000}
HTTP 200

=== 4.3.15 COMPLETE NOT FOUND (#999 -> 404) ===
{"error":"Session not found"}
HTTP 404

=== 4.3.16 COMPLETE WRONG STATUS (#4 PENDING -> 409) ===
{"error":"Only CONFIRMED sessions can be completed"}
HTTP 409

=== 4.3.17 CONFIRM AFTER COMPLETED (#1 -> 409) ===
{"error":"Only PENDING sessions can be confirmed"}
HTTP 409

=== 4.3.18 EXTEND AFTER COMPLETED (#1 -> 409) ===
{"error":"Only PENDING or CONFIRMED sessions can be extended"}
HTTP 409
```

---

## 5. Phản biện mã agent – mục 4.4 (`sample-agent.diff`)

| STT | Đoạn mã lỗi | Hậu quả khi chạy thật (ví dụ bằng dữ liệu mẫu) | Cách sửa đúng |
|---|---|---|---|
| 1 | `SessionService.java` (dòng 224 trong diff): `fee += hourlyRate * (ratePercentFor(hourStart) / 100);` | Phép chia số nguyên `150 / 100 = 1` làm mất hoàn toàn phụ phí 150% cho các giờ thêm từ `18:00` trở đi (tính sai thành 100%). **Ví dụ (`init.sql`):** Buổi `#8` (`2026-12-27`, `15:00–17:00`, gia sư `#3` giá `180.000 VND/giờ`), thêm `2` giờ (`17:00–19:00`): code tính sai **`360.000 VND`** (`180k + 180k`) thay vì đúng **`450.000 VND`** (`180k` + `270k`). | Nhân trước rồi mới chia nguyên: `fee += (int) (((long) hourlyRate * ratePercentFor(hourStart)) / 100L);` |
| 2 | `SessionService.java` (dòng 288–295 trong diff): `confirmSession` chỉ kiểm tra `session.getSessionDate().isBefore(getToday())`, thiếu kiểm tra `session.getStatus() != SessionStatus.PENDING`. | Cho phép xác nhận cả buổi đang `CANCELLED`, `CONFIRMED` hoặc `COMPLETED` miễn ngày `>= TODAY`, làm "hồi sinh" buổi đã huỷ và phá vỡ hạn mức tuần. **Ví dụ (`init.sql`):** Buổi `#9` (`2026-12-25`, đang **`CANCELLED`**, học viên `#1` đã đủ `6/6` giờ tuần 21–27/12): gọi `POST /api/sessions/9/confirm` trả sai **`200 OK`** và đổi sang `CONFIRMED` (đẩy học viên `#1` lên `8/6` giờ) thay vì đúng **`409 Conflict`**. | Bổ sung trước khi lưu: `if (session.getStatus() != SessionStatus.PENDING) { throw new ApiException(HttpStatus.CONFLICT, "Only PENDING sessions can be confirmed"); }` |
| 3 | `SessionService.java` (dòng 315 trong diff): `if (!newEndTime.isBefore(CLOSING_TIME))` (tương đương chặn `newEndTime >= 21:00`). | Chặn oan mọi buổi thêm giờ kết thúc **đúng `21:00`**, trái quy tắc mục 4.2 (đúng `21:00` hợp lệ, chỉ cấm sau `21:00`). **Ví dụ (`init.sql`):** Buổi `#6` (`2026-12-24`, `19:00–20:00`, `CONFIRMED`, học viên `#2` đang `7/8` giờ tuần), thêm `1` giờ (`20:00–21:00` đúng `21:00`): code trả sai **`409 Conflict`** thay vì đúng **`200 OK`** (`19:00–21:00`, `fee = 330.000 VND`). | Kiểm tra bằng tổng giờ nguyên (tránh cả lỗi quay vòng `LocalTime` qua `00:00`): `int currentEndHour = session.getStartTime().getHour() + session.getHours(); if (currentEndHour + extraHours > CLOSING_TIME.getHour()) { throw new ApiException(HttpStatus.CONFLICT, "The session must end by 21:00"); }` |

---

## 6. Git, phạm vi sửa và build (mục 4.5)

Dán kết quả `git log --oneline`, `git diff --stat <commit đầu> HEAD`, `git status` và `npm run build` (trong `frontend/`). Ghi 1–2 câu nhận xét: có tệp nào bị sửa ngoài phạm vi không.

```text
=== git log --oneline ===
8a90fb2 feat(frontend): implement student filter, confirm, extend history, complete modal, and report UI
5294612 test(backend): add unit and controller tests for features 4.1, 4.2, and 4.3
40bb262 feat(backend): implement session filters, confirm, extend history, complete, and report APIs
defbbca docs: add CONVENTIONS, SPEC, and PLAN before implementation
3b0b0f0 chore: initial commit with unmodified starter-kit

=== git diff --stat 3b0b0f0 HEAD ===
 CONVENTIONS.md                                     |  93 +++++
 PLAN.md                                            | 310 +++++++++++++++
 SPEC.md                                            | 428 +++++++++++++++++++++
 .../com/tutorhub/controller/ReportController.java  |  25 ++
 .../com/tutorhub/controller/SessionController.java |  33 +-
 .../com/tutorhub/dto/CompleteSessionRequest.java   |  14 +
 .../com/tutorhub/dto/ExtendSessionRequest.java     |  10 +
 .../com/tutorhub/dto/ReportSummaryResponse.java    |  32 ++
 .../tutorhub/exception/GlobalExceptionHandler.java |  14 +
 .../java/com/tutorhub/model/SessionExtension.java  |  65 ++++
 .../repository/SessionExtensionRepository.java     |  12 +
 .../repository/TutoringSessionRepository.java      |   4 +-
 .../java/com/tutorhub/service/SessionService.java  | 242 +++++++++++-
 .../SessionAndReportControllerStep3Test.java       |  78 ++++
 .../controller/SessionControllerStep1Test.java     |  73 ++++
 .../controller/SessionControllerStep2Test.java     |  90 +++++
 .../tutorhub/service/SessionServiceStep1Test.java  | 160 ++++++++
 .../tutorhub/service/SessionServiceStep2Test.java  | 270 +++++++++++++
 .../tutorhub/service/SessionServiceStep3Test.java  | 290 ++++++++++++++
 tutorhub-sessions/frontend/src/App.jsx             | 425 +++++++++++++++++++-
 tutorhub-sessions/frontend/src/api/sessionsApi.js  |  43 ++-
 tutorhub-sessions/frontend/src/styles.css          |  14 +
 22 files changed, 2701 insertions(+), 24 deletions(-)

=== git status (trước commit cuối cho submission.md) ===
On branch master
Changes not staged for commit:
  (use "git add <file>..." to update what will be committed)
  (use "git restore <file>..." to discard changes in working directory)
	modified:   submission.md

no changes added to commit (use "git add" and/or "git commit -a")

=== npm run build (trong tutorhub-sessions/frontend) ===
> tutorhub-frontend@1.0.0 build
> vite build

vite v5.4.21 building for production...
transforming...
✓ 32 modules transformed.
rendering chunks...
computing gzip size...
dist/index.html                   0.42 kB │ gzip:  0.29 kB
dist/assets/index-DU-1TjZ9.css    1.88 kB │ gzip:  0.73 kB
dist/assets/index-Burd3gUm.js   156.57 kB │ gzip: 49.86 kB
✓ built in 752ms
```

**Nhận xét phạm vi sửa:** Toàn bộ 22 tệp trong `git diff --stat 3b0b0f0 HEAD` (cùng `submission.md` ở commit cuối) đều nằm đúng phạm vi đề bài (tài liệu chuẩn bị, mã nguồn Backend/Frontend và unit test cho mục 4.1–4.3). Không có tệp nào bị sửa ngoài phạm vi; các tệp gốc `sample-agent.diff` và `tutorhub-sessions/database/init.sql` được giữ nguyên 100%, và các tệp/thư mục bị cấm (`.env`, `backend/build/`, `backend/.gradle/`, `frontend/node_modules/`, `frontend/dist/`) đều không được commit.
