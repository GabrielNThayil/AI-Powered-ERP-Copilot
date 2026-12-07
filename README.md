# AI-Powered ERP Copilot

[![build](https://github.com/GabrielNThayil/AI-Powered-ERP-Copilot/actions/workflows/build.yml/badge.svg)](https://github.com/GabrielNThayil/AI-Powered-ERP-Copilot/actions/workflows/build.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE)

An ERP backend for employees, departments, leave and expenses, with a natural-language copilot that answers
business questions from live data.

Java 21 · Spring Boot 3.2 · Spring Security (JWT) · Spring Data JPA · PostgreSQL · Flyway · MapStruct ·
Caffeine cache · Gemini API · JUnit 5 / Mockito · Docker

## Features

- **Auth and roles:** register, log in and refresh with JWTs. Three roles: `ADMIN`, `MANAGER`, `EMPLOYEE`,
  enforced with `@PreAuthorize`.
- **Employees and departments:** CRUD, department managers and budgets, filtering, sorting and paging.
- **Leave and expenses:** employees submit requests for themselves; managers and admins approve or reject;
  employees can cancel their own pending leave.
- **Audit log:** create, update and delete actions are recorded with who did them and when (admin-only API).
- **Dashboard:** headcount per department, pending and approved counts, monthly expense trends, department
  expense breakdown, new joiners this month.
- **AI copilot:** common questions ("Which department spent the most this month?", "How many pending leave
  requests are there?") are answered directly with database queries. Any other question is sent to Gemini
  together with a snapshot of current company figures, so the answer is based on this company's data.
  Without a Gemini key, the copilot still answers the built-in questions.

## API

Base path `/api/v1`. Interactive docs at `/swagger-ui.html` when the app is running.

| Area | Endpoints |
|---|---|
| Auth | `POST /auth/register`, `/auth/login`, `/auth/refresh` |
| Employees | `GET/POST /employees`, `GET/PUT/DELETE /employees/{id}`, `GET /employees/employee-id/{code}`, `GET /employees/department/{id}` |
| Departments | `GET/POST /departments`, `GET/PUT/DELETE /departments/{id}`, `GET /departments/name/{name}`, `GET /departments/{id}/employees` |
| Leave | `GET/POST /leave-requests`, `GET /leave-requests/{id}`, `/employee/{id}`, `/status/{status}`, `/date-range`, `PUT /{id}/approve`, `PUT /{id}/reject`, `DELETE /{id}/cancel` |
| Expenses | `GET/POST /expenses`, `GET /expenses/{id}`, `/employee/{id}`, `/status/{status}`, `/date-range`, `PUT /{id}/approve`, `PUT /{id}/reject` |
| Dashboard | `GET /dashboard/summary`, `/employees-per-department`, `/monthly-expense-trends`, `/department-expense-breakdown`, ... |
| Audit log | `GET /audit-logs`, `GET /audit-logs/{id}` (admin) |
| Copilot | `POST /copilot/query`, `GET /copilot/suggestions` |

Errors come back as JSON: `400` for validation and business-rule errors, `404` for missing records.

## Running it

**With Docker** (PostgreSQL + API):

```bash
export JWT_SECRET=$(openssl rand -hex 32)
export GEMINI_API_KEY=...            # optional, enables the Gemini fallback
docker compose up --build
```

The API starts on `http://localhost:8080`. Flyway creates the schema and loads seed data on first start.

**Without Docker:** Java 21, Maven and a PostgreSQL database named `erp_copilot`:

```bash
export DATABASE_URL=jdbc:postgresql://localhost:5432/erp_copilot DATABASE_USERNAME=postgres DATABASE_PASSWORD=postgres
export JWT_SECRET=... GEMINI_API_KEY=...
mvn spring-boot:run
```

Configuration lives in `src/main/resources/application.properties`; every secret is read from an
environment variable (`JWT_SECRET`, `DATABASE_PASSWORD`, `GEMINI_API_KEY`, `GEMINI_MODEL`).

## Tests

```bash
mvn verify
```

64 tests: service logic with Mockito (using the real MapStruct mappers), repository queries on an
in-memory H2 database, the employee REST controller through MockMvc with the real security configuration,
and one test that boots the whole application to catch wiring problems. CI runs them on every push.

## Project layout

```
src/main/java/com/example/erp/
  controller/   REST controllers (one package per area)
  service/      business logic, GeminiClient
  repository/   Spring Data JPA repositories and JPQL queries
  entity/       JPA entities
  dto/          request/response objects
  mapper/       MapStruct mappers
  security/     JWT filter, token util, user details, SecurityConfig
  exception/    AppException, ResourceNotFoundException, global handler
  config/       cache and HTTP client configuration
src/main/resources/db/migration/   Flyway schema and seed data
docs/          architecture, system design, API spec, database design, ERD
```

## Known limitations

- List endpoints filter in memory before paging. That is fine at this scale; large tables should move
  the filters into the database (JPA Specifications).
- Managers can approve requests from any department; scoping them to their own department is not built yet.

## License

MIT, see [LICENSE](LICENSE).
