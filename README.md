<div align="center">
  <img src="./docs/logo.png" alt="RSS Notification Engine" width="240" />
  <h1>RSS Notification Engine</h1>
  <p><a href="./README.pt-br.md">Leia em Português (PT-BR)</a></p>
</div>

> [!WARNING]
> **Active development (WIP):** this repository is still under active development and validation. Although both the backend API (`rss-notification-engine-api`) and Flutter Web dashboard (`rss-notification-engine-web`) include automated tests, the full end-to-end flow has not yet been validated in a production environment and breaking changes may occur without prior notice.

Asynchronous, multi-channel and multi-provider notification hub built with **Java 26**, **Spring Boot 4**, **Virtual Threads**, **RabbitMQ**, **MongoDB**, and **Flutter Web**.

## Monorepo Structure

```text
rss-notification-engine/
├── rss-notification-engine-api/   # Backend API (Java 26 + Spring Boot 4 + RabbitMQ + MongoDB)
├── rss-notification-engine-web/   # Frontend Web App (Flutter Web)
├── docker-compose.yml             # Full local stack (MongoDB 8, RabbitMQ 4, Mailpit, ntfy, API)
└── .env.example                   # Environment variables template
```

## Supported Channels & Providers

All provider configurations are stored **100% in MongoDB** and managed dynamically via REST API, with **AES-256-GCM encryption at rest** (`NOTIFICATION_CRYPTO_KEY`) for secret credentials, masked values in API responses, priority ordering, and **automatic fallback** on failure. In `local`/`dev` profiles, an optional startup seed populates ready-to-use local providers (`smtp-mailpit`, `ntfy-local`, `whatsapp-mock`, `sms-mock`) when the collection is empty.

| Channel | Built-in Providers | Free / Self-Hosted Option |
|---|---|---|
| **EMAIL** | `SMTP`, `RESEND`, `WEBHOOK`, `MOCK` | **Mailpit** (Docker SMTP + Web UI `:8025`) / **Resend** (3,000/mo free) / any SMTP |
| **PUSH** | `NTFY`, `FCM`, `WEBHOOK`, `MOCK` | **ntfy** (Docker self-hosted `:8090` or `ntfy.sh`) / **FCM v1** (free unlimited) |
| **WHATSAPP** | `META_WHATSAPP`, `EVOLUTION_API`, `WEBHOOK`, `MOCK` | **Meta Cloud API** (free sandbox) / **Evolution API** (open-source self-hosted) |
| **SMS** | `TWILIO`, `WEBHOOK`, `MOCK` | **Twilio** (trial credits) / **Webhook** / **Mock** |

> [!NOTE]
> **Focused responsibility:** this service focuses exclusively on multi-channel asynchronous delivery, routing, retries, DLQ, and audit logs. Notifications accept ready-to-send content (`subject` + `body`) — template rendering can be handled upstream by your caller or by `rss-doc-generator`.

## Quick Start with Docker Compose

```bash
docker compose up --build
```

Services available locally:
- **API & Swagger UI:** `http://localhost:8080/swagger-ui.html`
- **RabbitMQ Management UI:** `http://localhost:15672` (`rss_user` / `rss_pass`)
- **Mailpit Web UI (Email inbox):** `http://localhost:8025`
- **ntfy Web UI (Push topics):** `http://localhost:8090`
- **MongoDB:** `localhost:27017`

For detailed API endpoints, architecture, profiles, and test reports, see [rss-notification-engine-api/README.md](./rss-notification-engine-api/README.md).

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
