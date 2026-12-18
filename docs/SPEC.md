# Specification — DeskHub Booking (Exam 13)

## 1. Scope & Non-Goals
### In Scope
1. **4.1 Search, ZoneType Filter & Check-in:**
   - Fix customer name search `q`: trim leading/trailing spaces, case-insensitive substring match; empty/whitespace-only returns all; combines with `status` and `zoneType`.
   - Add `zoneType` filter (`OPEN`, `QUIET`, `PRIVATE`; invalid value returns `400`), combinable with `status` and `q`.
   - Check-in (`POST /api/bookings/{id}/checkin`): `RESERVED` -> `ACTIVE` only when `startDate <= TODAY <= endDate`.
   - UI: `zoneType` dropdown filter and `Check-in` button for `RESERVED` bookings.
2. **4.2 Booking Extension & History:**
   - `POST /api/bookings/{id}/extend` with `{ "extraDays": <integer 1..10> }`.
   - Allowed only for `RESERVED` or `ACTIVE` bookings with `endDate >= TODAY` and `extensionCount < 3`.
   - Customer 20-day cap: sum of `(endDate - startDate + 1)` across all `RESERVED` and `ACTIVE` bookings of the same exact `customerName` (using `newEndDate` for the target booking, excluding `CANCELLED` and `COMPLETED`) must be `<= 20`.
   - Fee: days 1..5 at `100%` of `zone.dailyRate`, days 6..10 at `70%` of `zone.dailyRate` (rounded to integer VND), without modifying `zone.dailyRate`.
   - Persist extension record to MySQL (`extension_logs`) and return `{ booking, fee, history }`.
   - `GET /api/bookings/{id}` returns `{ booking, history }` for viewing persisted history.
   - UI: Extend action and persisted Extension History viewer.
3. **4.3 Checkout, Deposit Settlement & Monthly Report:**
   - `POST /api/bookings/{id}/checkout` with `{ "cardReturned": <boolean> }`.
   - Allowed only for `ACTIVE` bookings.
   - `overdueDays = max(0, TODAY - endDate)`, capped at 3 days for `overstayFee = min(3, overdueDays) * zone.dailyRate`.
   - `cardFee = cardReturned ? 0 : 200000`.
   - `T = overstayFee + cardFee`; if `deposit >= T`, `refundAmount = deposit - T, extraCharge = 0`; else `extraCharge = T - deposit, refundAmount = 0`.
   - Set `status = COMPLETED`, `checkoutDate = TODAY`.
   - Monthly report `GET /api/reports/monthly?month=YYYY-MM` (invalid/missing -> `400`): aggregates `COMPLETED` bookings by `checkoutDate` month across all 3 `ZoneType` groups (`OPEN`, `QUIET`, `PRIVATE`) with `bookingCount`, `revenue`, `totalBookings`, `totalRevenue`, where `revenue = bookingFee + extensionFee + overstayFee + cardFee`.
   - UI: Checkout action (with card returned/lost option) and Monthly Report panel.

### Out of Scope (Non-Goals)
- Modifying existing `init.sql` schema or seed data.
- Changing `DESKHUB_TODAY` (`2026-12-15`).
- Adding authentication, user accounts, or modifying `createBooking` 14-day initial booking limit.
- Modifying `sample-agent.diff`.

## 2. Edge Cases
- `q="   "` -> treated as empty (no name filter).
- `zoneType=""` -> no zoneType filter; `zoneType="VIP"` -> `400`.
- `extraDays` as `"3"`, `2.5`, `0`, `11`, `null`, or missing -> `400`.
- `extend` when `endDate == TODAY` -> allowed; `endDate < TODAY` -> `409`.
- `extend` when `extensionCount == 3` -> `409`.
- `extend` when customer total held days `== 20` -> allowed; `21` -> `409`.
- `checkout` when `cardReturned` is missing, `null`, `"true"`, `"abc"`, or `1` -> `400`.
- `checkout` early (`TODAY < endDate`) -> `overdueDays = 0`, no refund of booking fee.
- `COMPLETED` or `CANCELLED` bookings cannot be checked in, extended, or checked out (`409`).
- `month` in report: `"2026-13"`, `"2026-1"`, `""`, or missing -> `400`.

## 3. Self-Decided Business Rule (Section 4.3): Extending When Zone Is Full
- **Question:** When extending a `RESERVED` or `ACTIVE` booking, what should happen if one or more newly added days (`oldEndDate + 1` through `newEndDate`) already have all seats of that zone occupied by other `RESERVED` or `ACTIVE` bookings? (Example: Booking #3 at Private Booth 1, `seatCount = 1`, `endDate = 2026-12-16`, extending by 2 days adds `2026-12-17` and `2026-12-18`, where `2026-12-18` is already held by Booking #4.)
- **Decision:** **Reject the extension with HTTP `409 Conflict`**. Do not allow extending into any day where the zone has no free seat (`usedSeats >= zone.seatCount`). Seat allocation and fees remain unchanged.
- **Reason:** Each zone has a fixed physical `seatCount`. Allowing an extension when all seats are already held would overbook the zone and conflict with existing confirmed reservations (e.g., Booking #4). Enforcing the same capacity invariant across both `createBooking` and `extendBooking` keeps seat availability consistent and predictable.
- **Test Case:** Extending Booking #3 (`Private Booth 1`, `endDate = 2026-12-16`) by `extraDays = 2` returns `409 Conflict` because #4 already occupies the only seat on `2026-12-18`. Extending #3 by `extraDays = 1` (to `2026-12-17`, which has 0 holding bookings) succeeds.
