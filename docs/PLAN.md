# Implementation Plan — DeskHub Booking

## Step 1: Docs & Agent Diff Critique
- Write `docs/CONVENTIONS.md`, `docs/SPEC.md`, `docs/PLAN.md`.
- Inspect `sample-agent.diff` and document the 3 business-logic bugs in `submission.md` Section 5.
- **Verification:** Review spec against all rubric items; commit docs.

## Step 2: 4.1 Search Fix, ZoneType Filter & Check-in
- **Backend:**
  - Update `BookingService.listBookings(status, zoneType, q)` to trim & case-insensitive match `q`, validate/filter `zoneType` (`400` on invalid).
  - Add `BookingService.checkInBooking(id)` and `POST /api/bookings/{id}/checkin`.
- **Frontend:**
  - Add `zoneType` dropdown filter and `Check-in` button for `RESERVED` rows.
- **Verification:** Start backend & frontend, test `q=" bui "`, `q="  Ly"`, `zoneType=QUIET&status=ACTIVE`, `zoneType=INVALID` (400), check-in #1 (200), #4 (409), #21 (409), #999 (404). Commit Step 2.

## Step 3: 4.2 Booking Extension & History
- **Backend & MySQL:**
  - Create `ExtensionLog` entity (`extension_logs` table) and `ExtensionLogRepository`.
  - Create `ExtendBookingRequest` using `JsonNode` for strict integer validation.
  - Implement `BookingService.extendBooking(id, extraDays)` and `GET /api/bookings/{id}` (with history).
  - Enforce status, `endDate >= TODAY`, max 3 extensions, 20-day customer cap (excluding `CANCELLED`/`COMPLETED` and not double-counting current booking), zone capacity check on added days (`409`), and 1-5 / 6-10 fee calculation without mutating `Zone.dailyRate`.
- **Frontend:**
  - Add `Gia hạn` action and `Lịch sử` viewer per booking, backed by MySQL.
- **Verification:** Test #10 +8 days (710,000, zone rate unchanged), #1 +5 days (200) vs +6 days (409), #11 +8 days (200, #12 cancelled ignored), #9 extend (409, 3rd limit), #5 extend (409, overdue), #3 +2 days (409, zone full on 12-18), invalid `extraDays` (400), reload page and verify history persists. Commit Step 3.

## Step 4: 4.3 Checkout, Deposit Settlement & Monthly Report
- **Backend:**
  - Create `CheckoutBookingRequest` using `JsonNode` for strict boolean `cardReturned` validation.
  - Implement `BookingService.checkoutBooking(id, cardReturned)` (`POST /api/bookings/{id}/checkout`).
  - Create `ReportController` (`GET /api/reports/monthly?month=YYYY-MM`) and `BookingService.getMonthlyReport(month)`.
- **Frontend:**
  - Add `Trả chỗ` action with card returned/lost selection for `ACTIVE` bookings.
  - Add Monthly Report card with `YYYY-MM` input and breakdown table (`OPEN`, `QUIET`, `PRIVATE`, `Tổng`).
- **Verification:** Test #5 checkout cardReturned=true (refund 100k), #6 checkout cardReturned=false (extraCharge 240k, capped 3 days), #8 checkout cardReturned=false (cardFee 200k, refund 200k), missing/invalid `cardReturned` (400), #1 checkout (409), report `2026-11` (4 bookings, 4,190,000), invalid month `2026-13` (400), `npm run build`. Commit Step 4.

## Step 5: Final Verification & Submission
- Reset DB with `init.sql`, run full end-to-end verification, record real inputs/outputs in `submission.md`, run `git diff --stat`, verify clean `git status`, commit `submission.md`, and push to GitHub.
