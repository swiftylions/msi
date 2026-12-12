# MSI (مدرسه موسیقی ایران)

Online marketplace for music and audio courses. Explain in Persian; identifiers in English.

## Stack
Java 25, Spring Boot 4.2, PostgreSQL, Spring Data JPA, Flyway, React, TypeScript, Tailwind CSS 4.
Modular monolith. No Redis, Kubernetes or microservices without proven need.

## Rules
- Modules (`ir.msi.<module>`) never query each other's tables; one schema per module, no cross-module foreign keys.
- Controllers handle HTTP and input validation only; logic in application/domain; persistence behind repositories.
- IDs are UUIDv7. File paths are built from IDs, never from phone, username or an uploaded file name.
- Every schema change is a new Flyway migration. Never edit an applied one.
- Money is BIGINT Rial (`_rial` suffix); UI shows Toman. Percentages in basis points. No FLOAT/DOUBLE.
- Never hard-code a price, percentage, VAT or commission.
- All authorization is enforced in the backend; fail closed.
- Frontend is feature-based (`src/features/<name>`); brand colors come from tokens in `src/index.css`.
- Do not change architecture or business policy without the owner's approval.

Quality items and when each is due: `docs/mvp-checklist.md`. Prefer the simplest thing that ships.

## Commands
- `docker compose up -d`
- `cd backend && mvn spring-boot:run` / `mvn verify`
- `cd frontend && npm ci && npm run dev` / `npm test` / `npm run build`
