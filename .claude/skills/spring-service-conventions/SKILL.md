---
name: spring-service-conventions
description: How to write Spring Boot code in the ShipSafe repo - package layout, DTOs, errors, security, tenant isolation, audit, transactions and tests. Use whenever creating or changing Java code in services/ or libs/.
---
# Spring service conventions (ShipSafe)

## Package layout (package by feature)
```
dev.shipsafe.<service>/
  <feature>/            e.g. flag/
    FlagController.java     thin: parse, validate, call service, return DTO
    FlagService.java        business logic, role + tenant checks, transactions
    FlagRepository.java     Spring Data interface
    Flag.java               JPA entity (no public setters for important fields)
    dto/                    Java records: CreateFlagRequest, FlagDto ...
  common/               ApiError, GlobalExceptionHandler, TenantContext, BaseEntity, config
```

## Rules
- **DTOs are records** with Jakarta validation (`@NotBlank`, `@Size`, `@Pattern`). Never return entities from controllers.
- **Controllers are thin.** No logic beyond validation and mapping.
- **Security in the service layer:** every write checks the caller's role for the org (`OWNER`, `ADMIN`, `DEVELOPER`, `VIEWER`). Viewer never writes.
- **Tenant isolation:** every query is limited to the caller's `org_id` (Hibernate filter enabled from `TenantContext`). Add a test that another org's data cannot be read.
- **Transactions:** `@Transactional` on service methods that write. Config save + audit row + outbox row happen in ONE transaction.
- **Optimistic locking:** `FlagConfig` has `@Version`. Update endpoints take `If-Match: <version>` and return 409 on mismatch.
- **Audit:** annotate write methods with `@Audited(action = "...")`; the aspect stores before / after JSON.
- **Errors:** throw domain exceptions (`NotFoundException`, `ConflictException`, `ForbiddenException`); `GlobalExceptionHandler` maps them to `ApiError { code, message, traceId }` with the right status.
- **Config:** `application.yml` + profiles `local`, `prod`. Secrets only from environment variables. Feature switches for measurement live under `shipsafe.perf.*` (for example `shipsafe.perf.config-cache-enabled`).
- **Migrations:** Flyway files `V<n>__<what>.sql`. Never edit an applied migration; add a new one.
- **Logging:** SLF4J, one line per important event, include ids, never log secrets or OTPs. Trace ID comes from the gateway header.
- **API docs:** springdoc annotations on controllers; Swagger UI at `/swagger-ui.html`.
- **Actuator:** expose `health`, `info`, `prometheus` only.

## Patterns we use (name them in code comments only where it helps)
Strategy (`RolloutStrategy`, `NotificationConnector`), Factory (`ConnectorFactory`), Composite (`Condition`, `AllOf`, `AnyOf`),
State (experiment status), Transactional outbox, Observer via Kafka.

## Tests
- Unit tests with JUnit 5 + Mockito for services and the evaluator.
- Test names describe behaviour: `viewerCannotUpdateFlag`, `returns409WhenVersionIsStale`.
- The evaluator library has large-sample tests (1 million users) for bucketing stability and even split.
