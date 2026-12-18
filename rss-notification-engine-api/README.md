# RSS Notification Engine API

[Leia em Português (PT-BR)](./README.pt-br.md)

> [!WARNING]
> **Active development (WIP):** this API is still under active development and validation. Although it includes automated unit tests, it has not yet been tested end-to-end in a production environment and may change without prior notice.

Asynchronous multi-channel and multi-provider notification backend built with **Java 26 + Spring Boot 4.0.4**.

## Key Features

- **Clean Hexagonal Architecture**: domain models, validators (`Validator<T>`), output ports, and use cases decoupled from inbound/outbound adapters.
- **Full RabbitMQ Pipeline**:
  - Main exchange `notification.exchange` with 4 dedicated queues (`q.notifications.email`, `q.notifications.sms`, `q.notifications.whatsapp`, `q.notifications.push`).
  - Exponential backoff retry via `notification.retry.exchange` and `*.retry` queues with per-message TTL.
  - Dead Letter Exchange `notification.dlx` and `*.dlq` queues + **replay** endpoint (`POST /v1/notifications/{id}/replay`).
- **Hybrid Multi-Provider Management (YAML + MongoDB)**:
  - 9 built-in provider strategies: `SMTP`, `RESEND`, `NTFY`, `FCM`, `META_WHATSAPP`, `EVOLUTION_API`, `TWILIO`, `WEBHOOK`, `MOCK`.
  - Automatic fallback ordered by `priority`, explicit per-request provider override (`providerCode`), automatic secret masking, and direct test endpoint (`POST /v1/providers/{code}/test`).
- **FreeMarker Templates**: SSTI protection (`ALLOWS_NOTHING_RESOLVER`), HTML auto-escaping, automatic variable extraction, and saved/inline preview endpoints.
- **Observability & Security**: `Idempotency-Key`, `X-Request-Id` in MDC/response header, RFC 7807 `ProblemDetail`, Spring Data `PagedModel` pagination, aggregated stats (`/v1/notifications/stats`), Actuator health checks, and optional API Key authentication (`X-API-Key`).

## Available Profiles

- `local` (default): connects to MongoDB/RabbitMQ/Mailpit/ntfy on `localhost`, Swagger enabled, DEBUG logs.
- `dev`: targets service hostnames from `docker-compose.yml`.
- `hml`: requires `MONGODB_URI`/`RABBITMQ_*` and enables `X-API-Key` by default.
- `test`: disables RabbitMQ listener auto-startup for automated testing.
- `prod`: Swagger disabled by default, `X-API-Key` enabled, production-tuned logging.

## Running Tests & Reports

```bash
# Run Checkstyle + tests + generate Surefire HTML and JaCoCo reports
./mvnw test

# Run tests and automatically open HTML reports in your default browser
./mvnw test -Popen-reports
```

Generated reports:
- Surefire HTML: `target/reports/surefire-report.html`
- JaCoCo Coverage: `target/site/jacoco/index.html`

<div align="center">
  <hr>
  <p>Developed with 💻 and ☕ by <strong>Rodrigo S. Santos</strong></p>
  <img src="https://img.shields.io/badge/Location-Imbé%2C%20RS-blue?style=flat-square&logo=googlemaps&logoColor=white" alt="Location">
  <a href="mailto:rodrigoss.br%40gmail.com" target="_blank">
    <img src="https://img.shields.io/badge/Email-rodrigoss.br%40gmail.com-green?style=flat-square&logo=gmail&logoColor=white" alt="Email">
  </a>
  <a href="../LICENSE">
    <img src="https://img.shields.io/badge/License-MIT-yellow?style=flat-square&logo=opensourceinitiative&logoColor=white" alt="License: MIT">
  </a>
  <p>© 2026 All rights reserved.</p>
</div>
