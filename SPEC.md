# FitSlot feature specification

Business date is `FITSLOT_TODAY` (2026-12-22 in the supplied data). Sessions run from 06:00 through 22:00, start on an hour or half hour, and occupy `[start, end)`. Only `BOOKED` and `CHECKED_IN` occupy a trainer. Price is captured at booking creation. Percentage fees are rounded once per charge to the nearest 1,000 VND, with 500 rounding up.

## APIs and edge cases

- `GET /api/bookings?status=&category=` sorts by session date, start time, then ID. Both filters can be combined. Unknown nonempty values return 400.
- `POST /api/bookings/{id}/check-in` changes `BOOKED` to `CHECKED_IN` only on its session date. Missing ID returns 404; any other state or date returns 409.
- `POST /api/bookings/{id}/reschedule` accepts `newDate` (`YYYY-MM-DD`) and `newStartTime` (`HH:mm`). Only future `BOOKED` sessions can change, at most twice. The new date must be after today and no later than seven days after the current session date. The new time must fit operating hours. Identical date and time return 400. Overlap with another active booking of the trainer returns 409; an adjacent session is allowed. The fee is 10% before 12:00, 20% from 12:00 through 16:59, and 30% from 17:00 onward. One history row records each successful change and is returned with the booking and current fee.
- `GET /api/bookings/{id}` returns booking and persistent reschedule history, oldest first.
- `POST /api/bookings/{id}/cancel` accepts `cancelledBy: MEMBER|GYM`. Only `BOOKED` sessions today or later can be cancelled here. For MEMBER, the cancellation fee is 0% at least three days ahead, 30% one or two days ahead, and 50% on the session date; refund is price minus fee. For GYM, fee is zero and refund is price plus accumulated reschedule fees. Missing or invalid actor returns 400, missing booking 404, invalid state/date 409.
- **No-show decision.** Question: what happens to a past `BOOKED` session without check-in? Decision: staff explicitly marks it through `POST /api/bookings/{id}/no-show`; it becomes `CANCELLED` by `MEMBER`, with a 100% cancellation fee and zero refund. This records the missed reservation without counting it as attended, and does not silently change old data. Only past `BOOKED` sessions qualify. Example: sample #14 on 2026-12-22 becomes `CANCELLED`, `cancelFee=250000`, `refundAmount=0`.
- `GET /api/reports/monthly?month=YYYY-MM` returns all three categories. Counts use session date in the requested month. Revenue sums `price + rescheduleFee - refundAmount` for `CHECKED_IN` and `CANCELLED` only. Missing, malformed, or impossible month returns 400.

## Scope

No authentication, payments, automated no-show sweep, timezone conversion, trainer changes, or changes to the supplied sample rows. Existing booking creation and status filtering stay supported.
