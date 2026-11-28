---
description: Add a REST endpoint the ShipSafe way (controller, service, DTO, validation, tests, Swagger)
argument-hint: <METHOD /v1/path> <short purpose>
---
Add this endpoint: $ARGUMENTS

Follow the spring-service-conventions skill. Steps:
1. Say which service and feature package it belongs to, and the request / response JSON. Wait for my OK if the contract is new.
2. DTOs as Java records with validation annotations.
3. Controller is thin; logic goes in the service. Check the caller's role and tenant (org) in the service.
4. Errors use the shared error format (`ApiError`) with the right status (400, 401, 403, 404, 409, 429).
5. Add OpenAPI annotations so it shows well in Swagger.
6. Tests: one happy path, one validation failure, one permission failure.
7. Run the tests and show a sample `curl` call.
