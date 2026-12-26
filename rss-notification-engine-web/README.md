<div align="center">
  <img src="../docs/logo.png" alt="RSS Notification Engine" width="220" />
  <h1>RSS Notification Engine Web</h1>
  <p><a href="./README.pt-br.md">Leia em Português (PT-BR)</a></p>
</div>

> [!WARNING]
> **Active development (WIP):** this Flutter Web dashboard is still under active development and validation, and breaking changes may occur without prior notice.

Modern **Flutter Web** dashboard for **RSS Notification Engine**, providing real-time delivery stats, single and batch multi-channel sending, dynamic MongoDB provider management (with AES-256-GCM encrypted secrets), synchronous provider testing, and paginated delivery logs with DLQ replay.

## Features

- **Dark Mode by default + Light Mode toggle** (persisted in browser storage).
- **Dashboard & Stats**: live metrics (`GET /v1/notifications/stats`) broken down by channel, status, and provider.
- **Send Notifications**: single (`POST /v1/notifications`) and batch (`POST /v1/notifications/batch`) dispatch across `EMAIL`, `PUSH`, `WHATSAPP`, and `SMS`, with optional provider override, `Idempotency-Key`, HTML toggle, and custom metadata.
- **Providers (100% MongoDB)**: catalog-driven CRUD (`GET /v1/providers/catalog`, `/v1/providers`), enable/disable toggle, priority ordering, masked secret preservation, copyable inbound Webhook URL (`/v1/webhooks/{code}`), and synchronous test dialog (`POST /v1/providers/{code}/test`).
- **Logs & Replay**: paginated search with filters (`channel`, `status`, `destination`, `sendId`), delivery attempts and inbound webhook events timelines (`DELIVERED`, `READ`, `BOUNCED`), and one-click replay (`POST /v1/notifications/{id}/replay`).
- **Connection Settings**: runtime override for API Base URL and optional `X-API-Key` header with `/actuator/health` check.

## Environment Configuration (`config/env.<env>.json`)

Mirroring the backend Spring profiles, the web app provides 5 environment files loaded natively via `--dart-define-from-file`:

- `config/env.local.json` — local development (`http://localhost:8080`, shows `LOCAL` badge)
- `config/env.dev.json` — Docker/dev environment (`DEV` badge)
- `config/env.hml.json` — staging/homologation (`HML` badge)
- `config/env.prod.json` — production (`PROD`, hides environment badge)
- `config/env.test.json` — automated tests (`TEST` badge)

## Running Locally

Prerequisites: **Flutter SDK (stable)** with Web enabled (`flutter config --enable-web`) and `rss-notification-engine-api` running on `http://localhost:8080`.

```bash
flutter pub get
flutter run -d chrome --dart-define-from-file=config/env.local.json
```

## Testing & Production Web Build (GitHub Pages)

```bash
# Static analysis & unit/widget tests
flutter analyze
flutter test --dart-define-from-file=config/env.test.json

# Production build targeting GitHub Pages (any --dart-define overrides the JSON file)
flutter build web --release \
  --dart-define-from-file=config/env.prod.json \
  --base-href "/rss-notification-engine/" \
  --dart-define=API_BASE_URL=https://your-api-url.run.app \
  --dart-define=APP_VERSION=0.1.0
```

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
