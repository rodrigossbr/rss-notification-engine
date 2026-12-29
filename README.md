<div align="center">
  <img src="./docs/logo.png" alt="RSS Notification Engine" width="240" />
  <h1>RSS Notification Engine</h1>
  <p><strong>Full-stack asynchronous multi-channel and multi-provider notification hub (Email, Push, WhatsApp, and SMS) with RabbitMQ retries/DLQ, AES-256-GCM encrypted MongoDB providers, inbound webhooks, and a Flutter Web dashboard</strong></p>

  <p><a href="./README.pt-br.md">Leia em Português (PT-BR)</a></p>

  [![Version](https://img.shields.io/badge/Version-0.1.4-blue?style=flat-square)](./rss-notification-engine-api/pom.xml)
  [![Live Demo](https://img.shields.io/badge/Live%20Demo-GitHub%20Pages-0284c7?style=flat-square&logo=githubpages)](https://rodrigossbr.github.io/rss-notification-engine/?lang=en)
  [![Swagger API](https://img.shields.io/badge/Swagger%20API-Cloud%20Run-85EA2D?style=flat-square&logo=swagger&logoColor=black)](https://rss-notification-engine-api-1000213971451.us-central1.run.app/swagger-ui.html)
  [![Java](https://img.shields.io/badge/Java-26-orange?style=flat-square&logo=openjdk)](https://openjdk.org/)
  [![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.0.4-brightgreen?style=flat-square&logo=springboot)](https://spring.io/projects/spring-boot)
  [![Flutter](https://img.shields.io/badge/Flutter-3.50%20Web-02569B?style=flat-square&logo=flutter)](https://flutter.dev/)
  [![Dart](https://img.shields.io/badge/Dart-3.14-0175C2?style=flat-square&logo=dart)](https://dart.dev/)
  [![RabbitMQ](https://img.shields.io/badge/RabbitMQ-4-FF6600?style=flat-square&logo=rabbitmq&logoColor=white)](https://www.rabbitmq.com/)
  [![MongoDB](https://img.shields.io/badge/MongoDB-8-47A248?style=flat-square&logo=mongodb&logoColor=white)](https://www.mongodb.com/)
  [![License](https://img.shields.io/badge/License-MIT-yellow.svg?style=flat-square)](LICENSE)
</div>

---

> [!WARNING]
> **Active development (WIP):** this repository is still under active development and validation. Although both the backend API (`rss-notification-engine-api`) and Flutter Web dashboard (`rss-notification-engine-web`) include automated tests, breaking changes may occur before `v1.0.0`.

**RSS Notification Engine** is a full-stack monorepo designed to centralize asynchronous notification delivery across **Email**, **Push**, **WhatsApp**, and **SMS** with **RabbitMQ** queues, exponential-backoff retries, **Dead Letter Queues (DLQ)** with manual replay, **100% MongoDB-persisted multi-provider routing** with **AES-256-GCM encryption at rest**, **inbound delivery webhooks** (`DELIVERED`, `READ`, `BOUNCED`, `FAILED`), and a **Flutter Web** management dashboard.

> [!TIP]
> **Live Demo:** try the web dashboard at **[rodrigossbr.github.io/rss-notification-engine](https://rodrigossbr.github.io/rss-notification-engine/?lang=en)** and inspect the interactive REST API at **[Swagger UI (Google Cloud Run)](https://rss-notification-engine-api-1000213971451.us-central1.run.app/swagger-ui.html)**.
> *(The demo backend scales to zero on Google Cloud Run when idle, so the first request may take a few seconds to wake up.)*

---

## Architecture Overview

```mermaid
flowchart LR
    User["Browser"] --> Web["rss-notification-engine-web\nFlutter Web (Material 3)\nGitHub Pages / Local"]
    Web -- "/v1/*" --> Api["rss-notification-engine-api\nSpring Boot 4 + Java 26\n(Hexagonal :8080)"]
    Api --> Mongo[("MongoDB 8\nProviders (AES-256-GCM)\n& Notification Logs")]
    Api <--> Rabbit["RabbitMQ 4\nMain / Retry (TTL) / DLQ"]
    Api -- "Priority + Fallback" --> Providers["Providers\nSMTP, Resend, ntfy, FCM,\nMeta WhatsApp, Evolution,\nTwilio, Webhook, Mock"]
    Providers -- "GET/POST /v1/webhooks/{code}" --> Api
```

---

## Monorepo Structure

| Module | Responsibility | Key Features | Documentation |
| :--- | :--- | :--- | :--- |
| [`rss-notification-engine-api`](./rss-notification-engine-api) | REST API + Async Workers | Hexagonal Architecture, RabbitMQ main/retry/DLQ pipeline, 9 provider strategies, AES-256-GCM secret encryption in MongoDB, inbound webhooks (`/v1/webhooks/{code}`), idempotency, OpenAPI/Swagger | [API README](./rss-notification-engine-api/README.md) |
| [`rss-notification-engine-web`](./rss-notification-engine-web) | Web Dashboard (SPA) | Flutter Web + Material 3 (`material_ui`), dark (default) / light theme, live KPI stats, unified `InputChip` single/batch dispatch, multi-file attachments, catalog-driven provider CRUD with copyable webhook URLs, logs & replay timeline, 6 environment JSON profiles | [Web README](./rss-notification-engine-web/README.md) |
| [`docker-compose.yml`](./docker-compose.yml) | Full-Stack Local Stack | Runs `mongodb`, `rabbitmq`, `mailpit`, `ntfy`, and `api` with healthchecks and persistent volumes | — |

```text
rss-notification-engine/
├── README.md
├── README.pt-br.md
├── LICENSE
├── docker-compose.yml              # Full local stack (MongoDB 8, RabbitMQ 4, Mailpit, ntfy, API)
├── .env.example                    # Environment variables template
├── docs/logo.png                   # Brand identity logo
├── .github/workflows/              # CI, Cloud Run API deploy, and GitHub Pages deploy (tag v*.*.*)
├── rss-notification-engine-api/    # Spring Boot 4 / Java 26 Backend (Hexagonal Architecture)
└── rss-notification-engine-web/    # Flutter Web 3.50 / Dart 3.14 Dashboard
```

---

## Tech Stack

| Layer | Technologies | Versions |
| :--- | :--- | :--- |
| **Backend** | Java, Spring Boot, Virtual Threads, Spring AMQP (RabbitMQ), Spring Data MongoDB, Bean Validation, Springdoc OpenAPI, Actuator | Java 26 / Spring Boot 4.0.4 |
| **Frontend** | Flutter Web, Dart, Material 3 (`material_ui`), `http`, `intl`, `shared_preferences`, native `--dart-define-from-file` environments | Flutter 3.50 / Dart 3.14 |
| **Security & Messaging** | AES-256-GCM secret encryption at rest (`NOTIFICATION_CRYPTO_KEY`), HMAC-SHA256 / Svix / HMAC-SHA1 webhook signature verification, `Idempotency-Key`, optional `X-API-Key` | RabbitMQ 4 / MongoDB 8 |
| **Quality & Testing** | JUnit 5, Mockito, MockMvc, JaCoCo 0.8.15, Checkstyle strict (API) • `flutter analyze` + `flutter test --coverage` + HTML report (Web) | 48 API tests (98.4% lines) • 23 Web tests (91.5% lines) |
| **Infra & Cloud** | Docker Multi-stage, Docker Compose, Spring Boot Docker Compose (`local`), Google Cloud Run, MongoDB Atlas M0, CloudAMQP, GitHub Pages | Free Tier Ready |

---

## Supported Channels & Providers

All provider configurations are stored **100% in MongoDB** (`provider_configs`) and managed dynamically via REST API, with **AES-256-GCM encryption at rest**, masked API responses, priority ordering, and **automatic fallback** on failure.

| Channel | Built-in Providers | Inbound Webhook | Free / Self-Hosted Highlights |
| :--- | :--- | :---: | :--- |
| **EMAIL** | `SMTP`, `RESEND`, `WEBHOOK`, `MOCK` | ✅ (`RESEND`, `WEBHOOK`) | **Mailpit** (Docker `:8025`), **Resend** (3,000/mo free), Gmail / Brevo / any SMTP |
| **PUSH** | `NTFY`, `FCM`, `WEBHOOK`, `MOCK` | ✅ (`WEBHOOK`) | **ntfy** (open-source Docker `:8090` or `ntfy.sh`), **FCM HTTP v1** (free unlimited) |
| **WHATSAPP** | `META_WHATSAPP`, `EVOLUTION_API`, `WEBHOOK`, `MOCK` | ✅ (`META_WHATSAPP`, `EVOLUTION_API`, `WEBHOOK`) | **Meta Cloud API** (free sandbox & service conversations), **Evolution API** (open-source self-hosted) |
| **SMS** | `TWILIO`, `WEBHOOK`, `MOCK` | ✅ (`TWILIO`, `WEBHOOK`) | **Twilio** (trial credits), **Webhook** (Android SMS Gateway / n8n), **Mock** |

> [!NOTE]
> **Focused responsibility:** this service focuses exclusively on asynchronous delivery, routing, retries, DLQ, webhooks, and audit logs. Notifications carry ready-to-deliver content (`subject` + `body`) — template rendering can be handled upstream by your caller or by `rss-doc-generator`.

---

## Getting Started

### Option 1 — Full Local Stack with Docker Compose

```bash
docker compose up --build
```

Local services:
- **API & Swagger UI:** `http://localhost:8080/swagger-ui.html`
- **RabbitMQ Management UI:** `http://localhost:15672` (`rss_user` / `rss_pass`)
- **Mailpit Web UI (Email inbox):** `http://localhost:8025`
- **ntfy Web UI (Push topics):** `http://localhost:8090`
- **MongoDB 8:** `localhost:27017`

### Option 2 — Local Development (IDE + Flutter Web)

1. **Backend API (`local` profile):** run `RssNotificationEngineApplication` with `-Dspring.profiles.active=local`. Spring Boot Docker Compose automatically starts `rss-notification-engine-api/infra/docker-compose.yml` (`mongodb`, `rabbitmq`, `mailpit`, `ntfy`), seeds default local providers on an empty database, and opens Swagger UI in your browser.
2. **Flutter Web Dashboard:**
   ```bash
   cd rss-notification-engine-web
   flutter pub get
   flutter run -d chrome --dart-define-from-file=config/env.local.json
   ```

<div align="center">
  <hr>
  <p>Developed with 💻 and ☕ by <strong>Rodrigo S. Santos</strong></p>
  <img src="https://img.shields.io/badge/Location-Imbé%2C%20RS-blue?style=flat-square&logo=googlemaps&logoColor=white" alt="Location">
  <a href="mailto:rodrigoss.br%40gmail.com" target="_blank">
    <img src="https://img.shields.io/badge/Email-rodrigoss.br%40gmail.com-green?style=flat-square&logo=gmail&logoColor=white" alt="Email">
  </a>
  <a href="./LICENSE">
    <img src="https://img.shields.io/badge/License-MIT-yellow?style=flat-square&logo=opensourceinitiative&logoColor=white" alt="License: MIT">
  </a>
  <p>© 2026 All rights reserved.</p>
</div>
