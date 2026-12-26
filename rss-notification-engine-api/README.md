<div align="center">
  <img src="../docs/logo.png" alt="RSS Notification Engine" width="220" />
  <h1>RSS Notification Engine — API</h1>
  <p><strong>Hexagonal Java 26 + Spring Boot 4 asynchronous notification API with RabbitMQ retries/DLQ, 100% MongoDB-persisted AES-256-GCM encrypted providers, automatic fallback, and verified inbound delivery webhooks</strong></p>

  <p><a href="./README.pt-br.md">Leia em Português (PT-BR)</a></p>

  [![Version](https://img.shields.io/badge/Version-0.1.2-blue?style=flat-square)](./pom.xml)
  [![Live Demo](https://img.shields.io/badge/Live%20Demo-GitHub%20Pages-0284c7?style=flat-square&logo=githubpages)](https://rodrigossbr.github.io/rss-notification-engine/)
  [![Swagger API](https://img.shields.io/badge/Swagger%20API-Cloud%20Run-85EA2D?style=flat-square&logo=swagger&logoColor=black)](https://rss-notification-engine-api-1000213971451.us-central1.run.app/swagger-ui.html)
  [![Java](https://img.shields.io/badge/Java-26-orange?style=flat-square&logo=openjdk)](https://openjdk.org/)
  [![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.0.4-brightgreen?style=flat-square&logo=springboot)](https://spring.io/projects/spring-boot)
  [![RabbitMQ](https://img.shields.io/badge/RabbitMQ-4-FF6600?style=flat-square&logo=rabbitmq&logoColor=white)](https://www.rabbitmq.com/)
  [![MongoDB](https://img.shields.io/badge/MongoDB-8-47A248?style=flat-square&logo=mongodb&logoColor=white)](https://www.mongodb.com/)
  [![License](https://img.shields.io/badge/License-MIT-yellow.svg?style=flat-square)](../LICENSE)
</div>

---

> [!WARNING]
> **Active development (WIP):** this API is still under active development and validation and may change before `v1.0.0`.

> [!TIP]
> **Live API & Demo:** explore the interactive OpenAPI docs at **[Swagger UI (Google Cloud Run)](https://rss-notification-engine-api-1000213971451.us-central1.run.app/swagger-ui.html)** or use the web dashboard at **[rodrigossbr.github.io/rss-notification-engine](https://rodrigossbr.github.io/rss-notification-engine/)**.
> *(Hosted on Google Cloud Run with scale-to-zero; the first request after idle periods may take a few seconds to wake up.)*

## Tech Stack

| Category | Technology | Version | Purpose |
| :--- | :--- | :--- | :--- |
| **Language** | Java (OpenJDK / Temurin) | `26` | Runtime with Virtual Threads enabled |
| **Framework** | Spring Boot | `4.0.4` | Web, AMQP, Data MongoDB, Mail, Validation, Actuator, Docker Compose |
| **Messaging** | RabbitMQ (Spring AMQP) | `4` | Main topic exchange, TTL exponential retry queues, and Dead Letter Queues |
| **Database** | MongoDB | `8` | `provider_configs` (UUID + AES-256-GCM secrets) and `notification_logs` |
| **Documentation** | Springdoc OpenAPI 3 | `3.3.0` | Swagger UI (`/swagger-ui.html`) and `/v3/api-docs` |
| **Quality & Testing** | JUnit 5, Mockito, MockMvc, JaCoCo, Checkstyle | `0.8.15` / `3.6.0` | Automated unit tests (47 tests), HTML reports, strict Checkstyle |

## Endpoints

### 1. Notifications (`/v1/notifications`)
- `POST /v1/notifications` — enqueue a single notification (`202 Accepted`; supports `Idempotency-Key` header and Base64 `attachments` on `EMAIL`, `WHATSAPP`, and `PUSH` via `ntfy`/`Webhook`)
- `POST /v1/notifications/multipart` — enqueue a notification with direct `multipart/form-data` binary file uploads (`files`; up to 5 files, 5 MB/file, 8 MB total)
- `POST /v1/notifications/batch` — enqueue up to 100 notifications in a single request (`202 Accepted`)
- `GET /v1/notifications` — paginated search (`PagedModel`) with filters (`channel`, `status`, `destination`, `sendId`, `providerCode`, `from`, `to`)
- `GET /v1/notifications/{id}` — inspect full notification log, delivery attempts, and inbound webhook events
- `GET /v1/notifications/send/{sendId}` — list all notifications sharing a `sendId` batch UUID
- `POST /v1/notifications/{id}/replay` — requeue a `FAILED`, `DLQ`, or `BOUNCED` notification (with optional `overrideProviderCode`)
- `GET /v1/notifications/stats` — aggregated counts by status, channel, provider, and last 24h metrics

Example payload (`POST /v1/notifications`):
```json
{
  "destination": "user@example.com",
  "channel": "EMAIL",
  "providerCode": "smtp-mailpit",
  "content": {
    "subject": "Welcome!",
    "body": "<h2>Hello!</h2><p>Your account is ready.</p>",
    "html": true
  },
  "maxAttempts": 3
}
```

### 2. Providers (`/v1/providers`)
- `GET /v1/providers/catalog` — channels and 9 provider types (`SMTP`, `RESEND`, `NTFY`, `FCM`, `META_WHATSAPP`, `EVOLUTION_API`, `TWILIO`, `WEBHOOK`, `MOCK`) with required, optional, secret, and `webhookSupported` metadata
- `GET /v1/providers` — list providers stored in MongoDB (secrets masked as `****1234`, optional `?channel=...`)
- `GET /v1/providers/{code}` — get provider by unique code
- `POST /v1/providers` — create provider (encrypts secret settings with AES-256-GCM)
- `PUT /v1/providers/{code}` — update provider (preserves existing encrypted secrets when blank or masked)
- `PATCH /v1/providers/{code}/status` — enable or disable provider
- `DELETE /v1/providers/{code}` — delete provider
- `POST /v1/providers/{code}/test` — run a synchronous connectivity test directly against the provider

### 3. Inbound Delivery Webhooks (`/v1/webhooks/{providerCode}`)
Exempt from `X-API-Key` so external providers can authenticate with their own cryptographic signatures/tokens:
- `GET /v1/webhooks/{providerCode}` — verification handshake (e.g. Meta WhatsApp `hub.mode=subscribe`, `hub.verify_token`, `hub.challenge`)
- `POST /v1/webhooks/{providerCode}` — verified callback receiver for **Meta WhatsApp** (`X-Hub-Signature-256`), **Resend** (Svix HMAC-SHA256), **Twilio** (`X-Twilio-Signature` HMAC-SHA1 + `StatusCallback`), **Evolution API**, and generic **Webhook** providers; updates log status (`DELIVERED`, `READ`, `BOUNCED`, `FAILED`) without regression and appends to `webhookEvents`

## Available Profiles

- `local` (default): starts `infra/docker-compose.yml` (`mongodb`, `rabbitmq`, `mailpit`, `ntfy`) automatically via Spring Boot Docker Compose, enables Swagger + browser auto-launch + empty-DB local provider seed, DEBUG logs.
- `dev`: targets `docker-compose.yml` service hostnames with empty-DB local provider seed enabled.
- `hml`: requires `MONGODB_URI`, `RABBITMQ_URI` (or `RABBITMQ_*`), and `NOTIFICATION_CRYPTO_KEY`; disables auto-seed and enables `X-API-Key` by default.
- `test`: disables RabbitMQ listener auto-startup and auto-seed for automated testing.
- `prod`: requires `MONGODB_URI`, `RABBITMQ_URI` (or `RABBITMQ_*`), and `NOTIFICATION_CRYPTO_KEY`; Swagger and auto-seed disabled by default, Cloud Run ready (`infra/cloud-run-service.yaml`).
- `github`: overlay profile for the public GitHub Pages + Cloud Run demo (`SPRING_PROFILES_ACTIVE=prod,github`); locks provider mutations (`403 Forbidden`), hides all provider keys/settings from API responses, disables `X-API-Key`, enables Swagger UI, and ensures the `sms-mock` provider exists when no SMS provider is configured.

## Running Tests & Reports

```bash
# Run Checkstyle + unit tests + JaCoCo & Surefire HTML reports + package
./mvnw verify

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
