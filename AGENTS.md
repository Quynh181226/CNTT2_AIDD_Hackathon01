# FitSlot project rules

- Keep Java 17 and Spring Boot 3 code in `fitslot-booking/backend`, React code in `frontend`, and SQL in `database`.
- Use `FITSLOT_TODAY` as the business date. Never substitute the host clock.
- Keep money as integer VND. Round each percentage charge to the nearest 1,000 VND, with 500 rounding up.
- Return JSON errors as `{ "error": "..." }` with 400 for invalid input, 404 for missing records, and 409 for business rule conflicts.
- A trainer is occupied only by `BOOKED` and `CHECKED_IN` sessions. Treat session intervals as half open.
- Preserve the original booking API and schema. Add English names for new endpoints, classes, tables, columns, and functions.
- Do not commit `.env`, `build`, `.gradle`, `node_modules`, or `dist`.
- Verify each feature with successful and failing API calls when Java 17 and MySQL are available. Run `npm run build` for frontend changes.
