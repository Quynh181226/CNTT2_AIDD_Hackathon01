# PHIẾU NỘP BÀI – HACKATHON 01

- **Mã đề** 03
- **Họ và tên** Phạm Hương Quỳnh
- **Lớp** CNTT2
- **GitHub** [Quynh181226/CNTT2_AIDD_Hackathon01](https://github.com/Quynh181226/CNTT2_AIDD_Hackathon01)
- **Môi trường** Windows, Java 17.0.1, Node.js 24.5.0, MySQL 8.0.43

## 1. Tài liệu chuẩn bị

- [AGENTS.md](AGENTS.md) quy định cách xử lý ngày, tiền, giờ trùng, mã lỗi và kiểm thử.
- [SPEC.md](SPEC.md) mô tả API, trường hợp biên và phạm vi. Mục **No-show decision** quy định lễ tân bấm **Vắng mặt** cho buổi đã qua ngày nhưng vẫn còn `BOOKED`. Hệ thống ghi `CANCELLED` do `MEMBER`, thu đủ giá buổi và hoàn 0 đồng vì HLV đã giữ khung giờ đó.
- [PLAN.md](PLAN.md) chia công việc theo từng bước kèm cách kiểm tra.

## 2. Thứ tự danh sách, bộ lọc và check-in

Đã nạp 6 HLV và 22 buổi từ `database/init.sql` của commit `9e0b52f` vào MySQL riêng ở cổng 33817. CSDL ban đầu chỉ có `trainers` và `bookings`. Hibernate tạo bảng `reschedule_logs` khi khởi động. Ngày hệ thống là 2026-12-22.

Đã gọi 51 yêu cầu HTTP qua Vite ở `http://127.0.0.1:5173/api` tới Spring Boot ở cổng 8080 và kiểm tra mã phản hồi. Các bảng dưới ghi lại đầu vào và kết quả chính. Báo cáo ban đầu được lấy trước mọi thao tác thay đổi dữ liệu.

| Yêu cầu | HTTP | Kết quả |
|---|---:|---|
| GET /bookings | 200 | Thứ tự ID 18, 17, 16, 22, 20, 13, 15, 14, 11, 1, 3, 12, 4, 10, 2, 8, 5, 6, 9, 7, 19, 21 |
| GET /bookings?category=YOGA&status=BOOKED | 200 | 1, 8, 9, 21 |
| GET /bookings?category=RUN | 400 | `Invalid category filter` |
| POST /bookings/1/check-in | 200 | CHECKED_IN. Gọi lại trả 409 |
| POST /bookings/2/check-in | 409 | Buổi ngày 24/12, khác ngày hệ thống |
| POST /bookings/999/check-in | 404 | `Booking not found` |

## 3. Đổi lịch và lịch sử

Gọi `POST /bookings/{id}/reschedule` với hai trường `newDate` và `newStartTime`. Đơn vị phí là đồng.

| ID | Ngày mới | Giờ mới | HTTP | Kết quả |
|---:|---|---|---:|---|
| 3 | 2026-12-23 | 08:00 | 409 | Buổi hiện tại diễn ra hôm nay |
| 1 / 999 | 2026-12-23 | 08:00 | 409 / 404 | Đã check-in / không tồn tại |
| 5 | 2026-12-22, 2026-12-32, 2027-01-03 | 08:00 | 400 | Hôm nay, ngày không tồn tại, vượt hạn 7 ngày |
| 5 | 2026-12-23 | 10:15 / 21:00 | 400 | Sai phút / buổi 90 phút kết thúc sau 22:00 |
| 5 | 2026-12-26 | 17:00 | 400 | Trùng lịch hiện tại của chính buổi này |
| 5 | 2026-12-23 | 10:00 | 409 | HLV 4 còn dạy buổi #4 đến 10:30 |
| 5 | 2026-12-23 | 10:30 | 200 | Nối tiếp buổi #4, phí 22.000 |
| 8 | 2026-12-26 | 07:00 | 200 | 18.500 làm tròn thành 19.000 |
| 8 | 2026-12-26 | 12:00 | 200 | Phí 37.000, tổng 56.000 |
| 8 | 2026-12-26 | 16:30 | 409 | Đổi lần thứ ba |
| 7 | 2026-12-26 | 18:00 | 200 | Phí 53.000. Buổi #6 đã huỷ nên giờ này còn trống |
| 19 | 2026-12-29 | 16:30 | 200 | Phí 50.000 |
| 21 | 2026-12-30 | 17:00 | 200 | Phí 56.000 |

Sau khi huỷ #8 rồi khởi động lại backend, `GET /bookings/8` và giao diện **Chi tiết** vẫn trả đủ hai lần đổi. Đã đối chiếu với MySQL bằng lệnh sau.

```sql
SELECT old_date, old_start_time, new_date, new_start_time, fee, created_at
FROM reschedule_logs WHERE booking_id = 8 ORDER BY id;
```

```text
2026-12-25  19:00  2026-12-26  07:00  19000  2026-12-22
2026-12-26  07:00  2026-12-26  12:00  37000  2026-12-22
```

## 4. Huỷ buổi, vắng mặt và báo cáo

Gọi `POST /bookings/{id}/cancel` với trường `cancelledBy`. Các lần huỷ thành công đều ghi ngày 2026-12-22.

| ID | Bên huỷ / thao tác | HTTP | Phí phạt (đồng) | Hoàn (đồng) |
|---:|---|---:|---:|---:|
| 4 | MEMBER trước 1 ngày | 200 | 66.000 | 154.000 |
| 2 | MEMBER trước 2 ngày | 200 | 75.000 | 175.000 |
| 3 | MEMBER đúng ngày | 200 | 150.000 | 150.000 |
| 8 | MEMBER trước 4 ngày, giữ lại 56.000 phí đổi | 200 | 0 | 185.000 |
| 9 | GYM hoàn cả 45.000 phí đổi | 200 | 0 | 195.000 |
| 14 | POST /bookings/14/no-show | 200 | 250.000 | 0 |

- #4 với `OTHER` hoặc thiếu bên huỷ đều trả 400. Huỷ #1 đã check-in trả 409, #999 trả 404.
- Sau khi huỷ #3, check-in và đổi sang 26/12 lúc 10:00 đều trả 409.
- Huỷ thông thường #14 trả 409. Ghi vắng mặt chuyển sang `CANCELLED`. Gọi lại hoặc ghi vắng cho #5 chưa đến ngày tập đều trả 409.
- Đặt buổi mới với HLV 4 ngày 23/12 lúc 11:00 trả 409 vì trùng #5. Đặt lúc 12:00 trả 201, tạo #23.

Kết quả `GET /reports/monthly?month=YYYY-MM` trên dữ liệu gốc. Mỗi ô ghi số buổi đã tập / số buổi huỷ / doanh thu VND.

| Tháng | YOGA | BOXING | FITNESS |
|---|---|---|---|
| 2026-11 | 1 / 0 / 150.000 | 1 / 0 / 220.000 | 0 / 1 / 150.000 |
| 2026-12 | 1 / 1 / 230.000 | 0 / 0 / 0 | 3 / 2 / 810.000 |
| 2027-02 | 0 / 0 / 0 | 0 / 0 / 0 | 0 / 0 / 0 |

Thiếu `month`, nhập `2026-13` hoặc `2026-2` đều trả 400. Sau chuỗi thao tác API, doanh thu tháng 12 lần lượt là 471.000, 391.000 và 960.000 đồng.

**Kiểm tra trình duyệt.** Đã sửa lỗi 403 khi gửi POST từ `127.0.0.1:5173`. Đổi #21 lần hai sang 16:30, tổng phí đạt 93.000 đồng. Chọn phòng tập huỷ, giao diện hiện hoàn 278.000 đồng. Đặt và check-in #24, tải lại trang, lọc Yoga và Đã đến tập thấy #18, #13, #1, #24. Báo cáo tháng 12 cập nhật doanh thu Yoga thành 656.000 đồng.

## 5. Phản biện mã agent – mục 4.4 (`sample-agent.diff`)

| STT | Đoạn mã lỗi | Hậu quả trên dữ liệu mẫu | Cách sửa |
|---|---|---|---|
| 1 | `checkInBooking` dùng `findById(...).orElse(null)` rồi gộp trường hợp null vào lỗi trạng thái. | Check-in #999 trả 409 dù không tồn tại. | Tìm bằng `findBooking` để trả 404 trước khi kiểm tra trạng thái và ngày. |
| 2 | `findByTrainerIdAndSessionDate` lấy cả buổi đã huỷ. | Đổi #7 sang 26/12 lúc 18:00 bị chặn vì #6 đã huỷ của HLV 6. | Chỉ xét BOOKED và CHECKED_IN của cùng HLV cùng ngày, loại chính buổi đang đổi. |
| 3 | `Math.round(booking.getPrice() * percent / 100 / 1000) * 1000` chia số nguyên trước khi làm tròn. | Đổi #8 sang 07:00 tính 18.000 thay vì 19.000 đồng. | Nhân bằng `long`, cộng nửa đơn vị trước phép chia nguyên với công thức `((price * (long) percent + 50000) / 100000) * 1000`. |

## 6. Git, phạm vi sửa và build

Kết quả tại mốc `8af952a`, trước lần kiểm tra bằng MySQL và trình duyệt.

```text
git log --oneline
8af952a Record verified results and agent diff review
56bede5 Verify booking APIs with in-memory integration tests
c2f67a1 Add booking actions and reports to React UI
b2f1cce Implement booking lifecycle and monthly reports
8093085 Document FitSlot rules and implementation plan
9e0b52f Add untouched FitSlot starter kit

git diff --stat 9e0b52f HEAD
 AGENTS.md                                          |  10 ++
 PLAN.md                                            |   7 +
 SPEC.md                                            |  17 +++
 fitslot-booking/backend/build.gradle               |   1 +
 .../com/fitslot/controller/BookingController.java  |  37 ++++-
 .../com/fitslot/controller/ReportController.java   |  21 +++
 .../java/com/fitslot/dto/CancelBookingRequest.java |   8 +
 .../com/fitslot/dto/RescheduleBookingRequest.java  |  12 ++
 .../main/java/com/fitslot/model/RescheduleLog.java |  61 ++++++++
 .../com/fitslot/repository/BookingRepository.java  |   3 +-
 .../repository/RescheduleLogRepository.java        |   9 ++
 .../java/com/fitslot/service/BookingService.java   | 158 +++++++++++++++++++-
 .../java/com/fitslot/service/ReportService.java    |  51 +++++++
 .../src/test/java/com/fitslot/ApiFlowTest.java     | 166 +++++++++++++++++++++
 .../com/fitslot/service/BookingServiceTest.java    |  96 ++++++++++++
 .../com/fitslot/service/ReportServiceTest.java     |  43 ++++++
 fitslot-booking/database/init.sql                  |  12 ++
 fitslot-booking/frontend/src/App.jsx               |  87 ++++++++++-
 fitslot-booking/frontend/src/api/bookingsApi.js    |  36 ++++-
 fitslot-booking/frontend/src/styles.css            |  14 +-
 submission.md                                      |  93 ++++++++++--
 21 files changed, 916 insertions(+), 26 deletions(-)

git status --short
```

Ở mốc trên, `git status --short` không in dòng nào. Đợt kiểm tra tiếp theo sửa cấu hình CORS, kiểm thử API, biểu mẫu React và phiếu nộp. Mọi thay đổi thuộc phạm vi bài. `sample-agent.diff` vẫn nguyên bản, Git bỏ qua `.env` và các thư mục build.

```text
backend> .\gradlew.bat test bootJar --no-daemon --offline
BUILD SUCCESSFUL in 18s
6 actionable tasks: 5 executed, 1 up-to-date

frontend> npm run build
> fitslot-frontend@1.0.0 build
> vite build

vite v5.4.21 building for production...
transforming...
✓ 32 modules transformed.
rendering chunks...
computing gzip size...
dist/index.html                   0.41 kB │ gzip:  0.28 kB
dist/assets/index-COMrOdrR.css    1.43 kB │ gzip:  0.67 kB
dist/assets/index-DkgWQc7z.js   151.10 kB │ gzip: 48.55 kB
✓ built in 639ms
```

Gradle chạy 4 kiểm thử API với H2, 4 kiểm thử BookingService và 1 kiểm thử ReportService. Cả 9 đều đạt. Các kết quả tại mục 2–4 dùng MySQL 8.0.43.
