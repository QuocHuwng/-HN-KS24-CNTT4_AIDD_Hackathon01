# Project Conventions — DeskHub Booking

## 1. Tech Stack & Runtime Rules
- **Backend:** Java 17+, Spring Boot 3, Spring Data JPA, MySQL 8 (`port 8080`). Run via `./gradlew bootRun` (or `.\gradlew.bat bootRun` on Windows) inside `deskhub-booking/backend/`.
- **Frontend:** React 18 + Vite (`port 5173`). Build check: `npm run build` inside `deskhub-booking/frontend/`.
- **System Date:** Always read `TODAY` from `BookingService.getToday()` (`DESKHUB_TODAY` in `.env`, default `2026-12-15`). Never use `LocalDate.now()`.

## 2. Naming & Code Structure
- All new files, classes, methods, variables, database tables, and columns must use clear, meaningful English names.
- Follow existing layered architecture in `com.deskhub`:
  - `controller/`: HTTP routing, request/response mapping only (no business logic).
  - `service/`: Business validation, state transitions, fee calculations, `@Transactional` boundaries.
  - `repository/`: Spring Data JPA interfaces.
  - `model/`: JPA entities (`extension_logs` table mapped by `ExtensionLog`).
  - `dto/`: Request/response DTOs with strict JSON type validation where required.
- Never mutate `Zone` master data (`dailyRate`, `deposit`, `seatCount`) during booking operations.

## 3. API & Error Handling Contract
- Error responses must use `ApiException(HttpStatus, message)` so `GlobalExceptionHandler` returns `{ "error": "..." }`:
  - `400 Bad Request`: invalid/missing parameters, wrong JSON types, invalid `YYYY-MM` or `extraDays` out of `[1, 10]`, missing/non-boolean `cardReturned`.
  - `404 Not Found`: booking or zone ID does not exist.
  - `409 Conflict`: invalid booking status transition, outside date window, extension limit exceeded, 20-day customer cap exceeded, or zone capacity full.
- All monetary values are integer VND (`int`), rounded to the nearest dong.

## 4. Database & Git Hygiene
- `init.sql` drops and recreates `deskhub_db`; therefore, any new table (`extension_logs`) must be auto-created by Hibernate (`ddl-auto=update`) on backend startup.
- Never commit `.env`, `backend/build/`, `backend/.gradle/`, `frontend/node_modules/`, or `frontend/dist/`.
- Commit incrementally per milestone after verifying with real API/UI checks.
