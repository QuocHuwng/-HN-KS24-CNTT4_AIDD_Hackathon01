# PHIẾU NỘP BÀI – HACKATHON 01

- **Mã đề:** 13
- **Họ và tên:** QuocHuwng
- **Lớp:** HN-KS24-CNTT4
- **Link repository GitHub:** https://github.com/QuocHuwng/-HN-KS24-CNTT4_AIDD_Hackathon01
- **Hệ điều hành:** Windows
- **Phiên bản Java, Node.js:** Java 21.0.10 LTS, Node.js v22.18.0

---

## 1. Tài liệu chuẩn bị trước khi giao việc cho agent (mục 4.5)

Ghi đường dẫn các tệp quy ước dự án, đặc tả và kế hoạch trong repository (giảng viên chấm trực tiếp trên các tệp này). Ghi rõ tệp và mục chứa quyết định của bạn về trường hợp gia hạn khi khu đã hết chỗ (mục 4.3):

```text
- Quy ước dự án: docs/CONVENTIONS.md
- Đặc tả nghiệp vụ & trường hợp biên & phạm vi không làm: docs/SPEC.md
- Quyết định tự chọn (gia hạn khi khu đã hết chỗ - mục 4.3): docs/SPEC.md -> mục "3. Self-Decided Business Rule (Section 4.3): Extending When Zone Is Full"
- Kế hoạch triển khai theo từng bước có cách kiểm: docs/PLAN.md
```

---

## 2. Bằng chứng chạy thật – mục 4.1 (Tìm tên khách, lọc loại khu, check-in)

Ghi đầu vào và kết quả chạy thật: ca thành công và ca lỗi (VD: tìm `bui`, tìm có dấu cách ở đầu, loại khu sai, check-in chưa tới ngày, check-in đơn không tồn tại).

```shell
curl.exe -s "http://localhost:8080/api/bookings?q=bui"
curl.exe -s "http://localhost:8080/api/bookings?q=%20%20Ly%20"
curl.exe -s "http://localhost:8080/api/bookings?zoneType=QUIET&status=ACTIVE"
curl.exe -s -w " HTTP:%{http_code}" "http://localhost:8080/api/bookings?zoneType=VIP"
curl.exe -s -w " HTTP:%{http_code}" -X POST http://localhost:8080/api/bookings/1/checkin
curl.exe -s -w " HTTP:%{http_code}" -X POST http://localhost:8080/api/bookings/4/checkin
curl.exe -s -w " HTTP:%{http_code}" -X POST http://localhost:8080/api/bookings/999/checkin
```

```text
--- q=bui ---
{"bookings":[{"id":8,"zone":{"id":3,"name":"Quiet Room 1","zoneType":"QUIET",...},"customerName":"Bui Thanh Mai","status":"ACTIVE",...},{"id":22,"zone":{"id":2,"name":"Open Hall B","zoneType":"OPEN",...},"customerName":"Bui Thanh Mai","status":"COMPLETED",...}]}

--- q='  Ly ' ---
{"bookings":[{"id":11,"zone":{"id":4,"name":"Quiet Room 2","zoneType":"QUIET",...},"customerName":"Ly Hoang Yen","status":"RESERVED",...},{"id":12,"zone":{"id":4,"name":"Quiet Room 2","zoneType":"QUIET",...},"customerName":"Ly Hoang Yen","status":"CANCELLED",...}]}

--- zoneType=QUIET&status=ACTIVE ---
{"bookings":[{"id":6,"zone":{"id":4,"name":"Quiet Room 2","zoneType":"QUIET",...},"customerName":"Hoang Duc Anh","status":"ACTIVE",...},{"id":8,"zone":{"id":3,"name":"Quiet Room 1","zoneType":"QUIET",...},"customerName":"Bui Thanh Mai","status":"ACTIVE",...}]}

--- zoneType=VIP (400) ---
{"error":"Invalid zoneType filter"} HTTP:400

--- checkin #1 (200) ---
{"booking":{"id":1,"zone":{"id":1,"name":"Open Hall A","zoneType":"OPEN","seatCount":4,"dailyRate":120000,"deposit":300000},"customerName":"Nguyen Minh Anh","startDate":"2026-12-15","endDate":"2026-12-19","bookingFee":600000,"deposit":300000,"status":"ACTIVE",...}} HTTP:200

--- checkin #4 (409) ---
{"error":"Check-in is only allowed during the booking period"} HTTP:409

--- checkin #999 (404) ---
{"error":"Booking not found"} HTTP:404
```

---

## 3. Bằng chứng chạy thật – mục 4.2 (Gia hạn và lịch sử)

Ghi các ca: thêm 1–5 ngày, thêm từ 6 ngày, vượt hạn mức 20 ngày của khách, khách có đơn đã huỷ, gia hạn lần 4, số ngày thêm sai, đơn quá hạn, xem lịch sử.

```shell
curl.exe -s -w " HTTP:%{http_code}" -X POST http://localhost:8080/api/bookings/1/extend -H "Content-Type: application/json" -d '{\"extraDays\":5}'
curl.exe -s -w " HTTP:%{http_code}" -X POST http://localhost:8080/api/bookings/1/extend -H "Content-Type: application/json" -d '{\"extraDays\":1}'
curl.exe -s -w " HTTP:%{http_code}" -X POST http://localhost:8080/api/bookings/10/extend -H "Content-Type: application/json" -d '{\"extraDays\":8}'
curl.exe -s -w " HTTP:%{http_code}" -X POST http://localhost:8080/api/bookings/11/extend -H "Content-Type: application/json" -d '{\"extraDays\":8}'
curl.exe -s -w " HTTP:%{http_code}" -X POST http://localhost:8080/api/bookings/9/extend -H "Content-Type: application/json" -d '{\"extraDays\":1}'
curl.exe -s -w " HTTP:%{http_code}" -X POST http://localhost:8080/api/bookings/5/extend -H "Content-Type: application/json" -d '{\"extraDays\":1}'
curl.exe -s -w " HTTP:%{http_code}" -X POST http://localhost:8080/api/bookings/8/extend -H "Content-Type: application/json" -d '{\"extraDays\":2.5}'
curl.exe -s -w " HTTP:%{http_code}" http://localhost:8080/api/bookings/10
```

```text
--- #1 +5 days (200, đúng 20 ngày vẫn được) ---
{"fee":600000,"history":[{"id":1,"bookingId":1,"oldEndDate":"2026-12-19","newEndDate":"2026-12-24","extraDays":5,"fee":600000,"createdAt":"2026-12-15"}],"booking":{"id":1,...,"endDate":"2026-12-24","extensionCount":1,"extensionFee":600000}} HTTP:200

--- #1 +1 day (409, vượt hạn mức 20 ngày) ---
{"error":"Customer would hold more than 20 days of bookings"} HTTP:409

--- #10 +8 days (200, phí 5*100000 + 3*70000 = 710000, dailyRate khu vẫn giữ 100000) ---
{"fee":710000,"history":[{"id":2,"bookingId":10,"oldEndDate":"2026-12-20","newEndDate":"2026-12-28","extraDays":8,"fee":710000,"createdAt":"2026-12-15"}],"booking":{"id":10,"zone":{"id":2,"name":"Open Hall B","dailyRate":100000,...},"endDate":"2026-12-28","extensionCount":1,"extensionFee":710000}} HTTP:200

--- #11 +8 days (200, đơn #12 CANCELLED không tính vào hạn mức) ---
{"fee":1278000,"history":[{"id":3,"bookingId":11,"oldEndDate":"2026-12-19","newEndDate":"2026-12-27","extraDays":8,"fee":1278000,"createdAt":"2026-12-15"}],"booking":{"id":11,...,"endDate":"2026-12-27","extensionCount":1,"extensionFee":1278000}} HTTP:200

--- #9 +1 day (409, lần thứ 4) ---
{"error":"Maximum extension limit (3) reached"} HTTP:409

--- #5 +1 day (409, đơn đã quá hạn) ---
{"error":"Booking is overdue; check it out instead of extending"} HTTP:409

--- #8 +2.5 (400, số ngày thêm sai) ---
{"error":"extraDays must be a whole number from 1 to 10"} HTTP:400
```

---

## 4. Bằng chứng chạy thật – mục 4.3 (Trả chỗ và báo cáo)

Ghi các ca: quá hạn 1–3 ngày, quá hạn từ 4 ngày (chạm trần 3 ngày), mất thẻ, thiếu `cardReturned`, trả chỗ đơn chưa check-in, gia hạn khi khu đã hết chỗ (theo quyết định của bạn), báo cáo một tháng, báo cáo sai tham số.

```shell
curl.exe -s -w " HTTP:%{http_code}" -X POST http://localhost:8080/api/bookings/3/extend -H "Content-Type: application/json" -d '{\"extraDays\":2}'
curl.exe -s -w " HTTP:%{http_code}" -X POST http://localhost:8080/api/bookings/5/checkout -H "Content-Type: application/json" -d '{\"cardReturned\":true}'
curl.exe -s -w " HTTP:%{http_code}" -X POST http://localhost:8080/api/bookings/6/checkout -H "Content-Type: application/json" -d '{\"cardReturned\":false}'
curl.exe -s -w " HTTP:%{http_code}" -X POST http://localhost:8080/api/bookings/8/checkout -H "Content-Type: application/json" -d '{\"cardReturned\":false}'
curl.exe -s -w " HTTP:%{http_code}" -X POST http://localhost:8080/api/bookings/10/checkout -H "Content-Type: application/json" -d '{}'
curl.exe -s -w " HTTP:%{http_code}" -X POST http://localhost:8080/api/bookings/4/checkout -H "Content-Type: application/json" -d '{\"cardReturned\":true}'
curl.exe -s -w " HTTP:%{http_code}" "http://localhost:8080/api/reports/monthly?month=2026-11"
curl.exe -s -w " HTTP:%{http_code}" "http://localhost:8080/api/reports/monthly?month=2026-13"
```

```text
--- #3 +2 days (409, quy tắc tự quyết: từ chối gia hạn khi khu hết chỗ ngày 2026-12-18 do #4 giữ chỗ) ---
{"error":"The zone has no free seat on at least one added day"} HTTP:409

--- #5 checkout cardReturned=true (quá hạn 1 ngày: overstayFee=100000, cardFee=0, refundAmount=100000) ---
{"booking":{"id":5,"status":"COMPLETED","overstayFee":100000,"cardFee":0,"refundAmount":100000,"extraCharge":0,"checkoutDate":"2026-12-15",...}} HTTP:200

--- #6 checkout cardReturned=false (quá hạn 5 ngày chạm trần 3 ngày: overstayFee=540000, cardFee=200000, extraCharge=240000) ---
{"booking":{"id":6,"status":"COMPLETED","overstayFee":540000,"cardFee":200000,"refundAmount":0,"extraCharge":240000,"checkoutDate":"2026-12-15",...}} HTTP:200

--- #8 checkout cardReturned=false (đúng hạn, mất thẻ: overstayFee=0, cardFee=200000, refundAmount=200000) ---
{"booking":{"id":8,"status":"COMPLETED","overstayFee":0,"cardFee":200000,"refundAmount":200000,"extraCharge":0,"checkoutDate":"2026-12-15",...}} HTTP:200

--- #10 checkout thiếu cardReturned (400) ---
{"error":"cardReturned must be a boolean (true or false)"} HTTP:400

--- #4 checkout đơn RESERVED chưa check-in (409) ---
{"error":"Only ACTIVE bookings can be checked out"} HTTP:409

--- Báo cáo tháng 2026-11 (200) ---
{"totalBookings":4,"groups":[{"revenue":1340000,"bookingCount":2,"zoneType":"OPEN"},{"revenue":750000,"bookingCount":1,"zoneType":"QUIET"},{"revenue":2100000,"bookingCount":1,"zoneType":"PRIVATE"}],"totalRevenue":4190000,"month":"2026-11"} HTTP:200

--- Báo cáo sai tham số month=2026-13 (400) ---
{"error":"month is not a valid calendar month"} HTTP:400
```

---

## 5. Phản biện mã agent – mục 4.4 (`sample-agent.diff`)

| STT | Đoạn mã lỗi | Hậu quả khi chạy thật (ví dụ bằng dữ liệu mẫu) | Cách sửa đúng |
|---|---|---|---|
| 1 | `BookingService.calculateExtensionFee` (dòng 215–218): `zone.setDailyRate((int) Math.round(zone.getDailyRate() * 0.7));` | Vì `extendBooking` có `@Transactional`, `zone` là JPA entity đang được quản lý nên lệnh `setDailyRate` ghi đè `daily_rate` của khu xuống 70% vĩnh viễn trong MySQL. VD: gia hạn đơn `#10` (Open Hall B, giá gốc `100.000`) thêm `8` ngày sẽ đổi `daily_rate` của Open Hall B thành `70.000`, làm sai toàn bộ đơn mới và gia hạn sau đó. | Không gọi `zone.setDailyRate(...)`; tính bằng biến cục bộ `int discountedRate = (int) Math.round(zone.getDailyRate() * 0.7);` rồi cộng `discountedRate * (extraDays - FULL_PRICE_EXTRA_DAYS)`. |
| 2 | `BookingService.heldDaysOfOtherBookings` (dòng 298): `bookingRepository.findByCustomerNameAndStatusNot(booking.getCustomerName(), BookingStatus.COMPLETED)` | Chỉ loại trừ `COMPLETED`, nên vẫn cộng cả đơn `CANCELLED` vào hạn mức 20 ngày của khách (sai quy tắc "Đơn CANCELLED, COMPLETED không cộng vào"). VD: khách `Ly Hoang Yen` có đơn `#11` (`RESERVED`, 4 ngày) và `#12` (`CANCELLED`, 12 ngày). Gia hạn `#11` thêm `8` ngày (tổng hợp lệ là `4 + 8 = 12 <= 20`) sẽ bị cộng thêm 12 ngày của `#12` và bị chặn `409` sai. | Chỉ lấy các đơn đang giữ chỗ (`RESERVED`, `ACTIVE`) bằng `bookingRepository.findByCustomerNameAndStatusIn(booking.getCustomerName(), ACTIVE_STATUSES)`. |
| 3 | `BookingService.heldDaysOfOtherBookings` + `extendBooking` (dòng 297–301, 321): không lọc bỏ chính đơn đang gia hạn trong `heldDaysOfOtherBookings(booking)` rồi lại cộng `lengthOf(booking.getStartDate(), newEndDate)` | Số ngày gốc của chính đơn đang gia hạn bị tính **hai lần** vào hạn mức 20 ngày. VD: khách `Nguyen Minh Anh` có `#1` (5 ngày) và `#7` (10 ngày). Gia hạn `#1` thêm `5` ngày (tổng đúng là `10 + 10 = 20 <= 20`) nhưng hàm tính thành `(5 + 10) + 10 = 25 > 20` và từ chối `409` oan. | Lọc bỏ chính đơn đang gia hạn trong `heldDaysOfOtherBookings`: `.filter(other -> !other.getId().equals(booking.getId()))`. |

---

## 6. Git, phạm vi sửa và build (mục 4.5)

Dán kết quả `git log --oneline`, `git diff --stat <commit đầu> HEAD`, `git status` và `npm run build` (trong `frontend/`). Ghi 1–2 câu nhận xét: có tệp nào bị sửa ngoài phạm vi không.

```text
$ git log --oneline
59b2e55 feat(4.3): add checkout, deposit settlement, and monthly report
a7d3c0c feat(4.2): add booking extension, fee calculation, and MySQL history
20c00eb feat(4.1): fix customer search, add zoneType filter and check-in
81a884e docs: add project conventions, specification, and implementation plan
5b55e41 chore: initial unmodified starter-kit

$ git diff --stat 5b55e41 HEAD
 .../com/deskhub/controller/BookingController.java  |  31 ++-
 .../com/deskhub/controller/ReportController.java   |  23 ++
 .../com/deskhub/dto/CheckoutBookingRequest.java    |  22 ++
 .../java/com/deskhub/dto/ExtendBookingRequest.java |  22 ++
 .../main/java/com/deskhub/model/ExtensionLog.java  |  51 ++++
 .../com/deskhub/repository/BookingRepository.java  |   2 +
 .../deskhub/repository/ExtensionLogRepository.java |   9 +
 .../java/com/deskhub/service/BookingService.java   | 203 +++++++++++++++-
 deskhub-booking/frontend/src/App.jsx               | 261 ++++++++++++++++++++-
 deskhub-booking/frontend/src/api/bookingsApi.js    |  41 +++-
 deskhub-booking/frontend/src/styles.css            |   2 +
 docs/CONVENTIONS.md                                |  28 +++
 docs/PLAN.md                                       |  37 +++
 docs/SPEC.md                                       |  50 ++++
 14 files changed, 770 insertions(+), 12 deletions(-)

$ git status
On branch master
nothing to commit, working tree clean

$ npm run build (in deskhub-booking/frontend/)
vite v5.4.21 building for production...
✓ 32 modules transformed.
dist/index.html                   0.42 kB │ gzip:  0.28 kB
dist/assets/index-CcrKH6NX.css    1.11 kB │ gzip:  0.53 kB
dist/assets/index-BRRnNcMY.js   151.87 kB │ gzip: 48.66 kB
✓ built in 733ms

Nhận xét phạm vi sửa: Không có tệp nào bị sửa ngoài phạm vi; toàn bộ thay đổi chỉ nằm trong backend/, frontend/, docs/ và submission.md. Không sửa sample-agent.diff, init.sql, và không commit .env, build/, .gradle/, node_modules/.
```
