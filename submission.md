# PHIẾU NỘP BÀI – HACKATHON 01

- **Mã đề:** 03
- **Họ và tên:** Phạm Hương Quỳnh
- **Lớp:** CNTT2
- **Link repository GitHub:** (chờ URL repository cụ thể)
- **Hệ điều hành:** Windows
- **Phiên bản Java, Node.js:** Java 17.0.1 (set via `JAVA_HOME` for Gradle), Node.js 24.5.0

---

## 1. Tài liệu chuẩn bị trước khi giao việc cho agent (mục 4.5)

Ghi đường dẫn các tệp quy ước dự án, đặc tả và kế hoạch trong repository (giảng viên chấm trực tiếp trên các tệp này). Ghi rõ tệp và mục chứa quyết định của bạn về trường hợp học viên vắng mặt (mục 4.3):

```text
AGENTS.md: concrete code, API, money, date, occupancy, and verification rules.
SPEC.md: endpoints, boundaries, non-goals, and the no-show decision under "No-show decision".
PLAN.md: five implementation steps, each with verification cases.
```

---

## 2. Bằng chứng chạy thật – mục 4.1 (Thứ tự danh sách, lọc theo loại lớp, check-in)

Ghi đầu vào và kết quả chạy thật: ca thành công và ca lỗi (VD: thứ tự danh sách sau khi sửa, lọc loại lớp, loại sai, check-in đúng ngày, check-in khác ngày, check-in buổi không tồn tại).

```shell
$env:JAVA_HOME='C:\Program Files\Java\jdk-17.0.1'
$env:Path="$env:JAVA_HOME\bin;$env:Path"
cd fitslot-booking/backend
.\gradlew.bat test --no-daemon
# ApiFlowTest.sortingFiltersAndCheckInStatusCodes (H2 in-memory, real MockMvc HTTP requests)
```

```text
PASS: category=YOGA returned the 2026-12-22 booking before the 2026-12-24 booking.
PASS: category=INVALID -> 400; same-day BOOKED check-in -> 200/CHECKED_IN;
different-day check-in -> 409; nonexistent booking -> 404.
These are actual H2-backed API test results. The supplied MySQL instance was not reset or used:
its .env still has the placeholder password and root login without a password returned ERROR 1045.
```

---

## 3. Bằng chứng chạy thật – mục 4.2 (Đổi lịch và lịch sử)

Ghi các ca: đổi sang từng khung giờ (có ca làm tròn phí), trùng giờ HLV, buổi nối tiếp đúng giờ kết thúc, đổi lần 3, ngày hoặc giờ mới sai, buổi hôm nay, xem lịch sử.

```shell
.\gradlew.bat test --no-daemon
# ApiFlowTest.reschedulingPersistsHistoryAndCancellationFlowsIntoReport
# ApiFlowTest.rescheduleFeeBandsAndLimit
# BookingServiceTest.rescheduleRoundsHalfUpAndChecksOnlyActiveSessions
```

```text
PASS: 07:00 at price 185000 -> fee 19000; 12:00 at price 175000 -> 35000;
17:00 at price 175000 -> 53000. 07:30 overlaps an 08:00 session -> 409;
07:00 ends exactly at 08:00 -> 200. A booking with rescheduleCount=2 -> 409.
Invalid date 2026-12-35 -> 400. GET booking detail returned one persisted history row.
The API test uses H2 in-memory; MySQL restart persistence was not verified.
```

---

## 4. Bằng chứng chạy thật – mục 4.3 (Huỷ buổi và báo cáo)

Ghi các ca: MEMBER huỷ báo trước 1–2 ngày, huỷ đúng ngày tập, báo trước từ 3 ngày, GYM huỷ buổi đã đổi lịch, bên huỷ sai, huỷ buổi đã check-in, học viên vắng mặt (theo quyết định của bạn), báo cáo một tháng, báo cáo sai tham số.

```shell
.\gradlew.bat test --no-daemon
# ApiFlowTest.cancellationTimingNoShowAndReportValidation
# BookingServiceTest.gymCancellationRefundsPriceAndRescheduleFees
# BookingServiceTest.pastBookedSessionCanBeMarkedNoShow
# ReportServiceTest.countsCompletedAndCancelledSessionsAndIncludesEmptyCategories
```

```text
PASS: MEMBER one day early at price 220000 -> fee 66000/refund 154000;
same day -> fee 110000; at least three days early -> fee 0.
GYM cancellation at price 150000 and rescheduleFee 45000 -> refund 195000.
Past BOOKED cancellation -> 409; explicit no-show -> CANCELLED/refund 0.
Invalid cancelledBy -> 400; missing month and 2026-13 -> 400.
Monthly report test counted a completed session with price 175000 and rescheduleFee 35000 as revenue 210000 and included all three categories.
Gradle: 9 tests, 0 failures, 0 errors; BUILD SUCCESSFUL. API tests use H2 in-memory.
```

---

## 5. Phản biện mã agent – mục 4.4 (`sample-agent.diff`)

| STT | Đoạn mã lỗi | Hậu quả khi chạy thật (ví dụ bằng dữ liệu mẫu) | Cách sửa đúng |
|---|---|---|---|
| 1 | `checkInBooking`: `findById(...).orElse(null)` followed by `booking == null || ...` and 409 | Check-in of nonexistent #999 returns 409, but the required result is 404. | Resolve the booking with a 404-producing lookup before checking status. |
| 2 | Reschedule collision query uses `findByTrainerIdAndSessionDate` without status filtering | Rescheduling #7 to 2026-12-26 18:00 is wrongly rejected because cancelled #6 once used that trainer 6 slot. | Query only `BOOKED` and `CHECKED_IN` bookings, excluding the booking being changed. |
| 3 | `Math.round(booking.getPrice() * percent / 100 / 1000) * 1000` performs integer division before rounding | Rescheduling #8 to 07:00 computes 18,000 VND instead of rounding 18,500 to 19,000. | Multiply in a wider integer type and round to thousands before truncation. |

---

## 6. Git, phạm vi sửa và build (mục 4.5)

Dán kết quả `git log --oneline`, `git diff --stat <commit đầu> HEAD`, `git status` và `npm run build` (trong `frontend/`). Ghi 1–2 câu nhận xét: có tệp nào bị sửa ngoài phạm vi không.

```text
git log --oneline (trước commit cuối cập nhật phiếu nộp):
56bede5 Verify booking APIs with in-memory integration tests
c2f67a1 Add booking actions and reports to React UI
b2f1cce Implement booking lifecycle and monthly reports
8093085 Document FitSlot rules and implementation plan
9e0b52f Add untouched FitSlot starter kit

git diff --stat 9e0b52f (bao gồm submission.md hiện tại):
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

npm run build (frontend/): ✓ 32 modules transformed; ✓ built in 696ms.
git status --short: (empty after final commit; verify in repository)
```

All changes are limited to project instructions, implementation, SQL, tests, React, and this submission record. The original `sample-agent.diff` remains unchanged. The ignored `.env`, build outputs, and `node_modules` are not committed.
