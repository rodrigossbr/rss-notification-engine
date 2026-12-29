<div align="center">
  <img src="../docs/logo.png" alt="RSS Notification Engine" width="220" />
  <h1>RSS Notification Engine — Web</h1>
  <p><strong>Flutter Web + Material 3 dashboard for real-time notification metrics, single &amp; batch multi-channel sending, MongoDB provider CRUD, inbound webhook URLs, and paginated delivery logs with DLQ replay</strong></p>

  <p><a href="./README.pt-br.md">Leia em Português (PT-BR)</a></p>

  [![Version](https://img.shields.io/badge/Version-0.1.4-blue?style=flat-square)](./pubspec.yaml)
  [![Live Demo](https://img.shields.io/badge/Live%20Demo-GitHub%20Pages-0284c7?style=flat-square&logo=githubpages)](https://rodrigossbr.github.io/rss-notification-engine/?lang=en)
  [![Swagger API](https://img.shields.io/badge/Swagger%20API-Cloud%20Run-85EA2D?style=flat-square&logo=swagger&logoColor=black)](https://rss-notification-engine-api-1000213971451.us-central1.run.app/swagger-ui.html)
  [![Flutter](https://img.shields.io/badge/Flutter-3.50%20Web-02569B?style=flat-square&logo=flutter)](https://flutter.dev/)
  [![Dart](https://img.shields.io/badge/Dart-3.14-0175C2?style=flat-square&logo=dart)](https://dart.dev/)
  [![Material 3](https://img.shields.io/badge/Material%203-material__ui-0D9488?style=flat-square&logo=materialdesign)](https://m3.material.io/)
  [![License](https://img.shields.io/badge/License-MIT-yellow.svg?style=flat-square)](../LICENSE)
</div>

---

> [!WARNING]
> **Active development (WIP):** this Flutter Web dashboard is still under active development and validation and may change before `v1.0.0`.

Official frontend for **RSS Notification Engine**, integrated with all REST endpoints of [`rss-notification-engine-api`](../rss-notification-engine-api/README.md).

> [!TIP]
> **Live Demo:** access the deployed web interface at **[rodrigossbr.github.io/rss-notification-engine](https://rodrigossbr.github.io/rss-notification-engine/?lang=en)** (connected to the Cloud Run demo API; the first request after idle periods may take a few seconds to wake up).

---

## Tech Stack

| Layer / Purpose | Technology | Version |
| :--- | :--- | :--- |
| **Framework** | Flutter Web (`material_ui` Material Design 3) | 3.50 |
| **Language** | Dart | 3.14 |
| **HTTP Client** | `http` with UTF-8 decoding & RFC 7807 `ProblemDetail` parsing | 1.7 |
| **Formatting & Persistence** | `intl` (PT-BR dates/numbers) + `shared_preferences` (theme, API URL, `X-API-Key`) | 0.20 / 2.5 |
| **Environment Config** | Native `--dart-define-from-file` JSON profiles (`local`, `dev`, `hml`, `prod`, `github`, `test`) | — |
| **Testing & Quality** | `flutter analyze` (`flutter_lints`) + `flutter test` (unit & widget tests) | 23 tests |

---

## Features

- **Brand Identity & Theme (Dark default / Light toggle):**
  - Material 3 palette derived from the official logo gradient (Royal Cobalt → Ocean Cyan → Emerald Teal), defaulting to dark mode with instant toggle and persistence in browser storage.
- **Dashboard & Overview:**
  - Branded hero overview, live KPI cards (`Total`, `Delivered 24h`, `Failed/DLQ 24h`, `Active Providers`), and breakdown progress bars by channel, status, and provider (`GET /v1/notifications/stats`).
- **Send Notifications (Single & Batch):**
  - Channel selector (`EMAIL`, `PUSH`, `WHATSAPP`, `SMS`), optional explicit provider override or automatic priority fallback, `Idempotency-Key`, HTML toggle, **multi-file attachments** (up to 5 files / 5 MB each / 8 MB total across SMTP, Resend, Meta WhatsApp, Evolution API, ntfy, and Webhook), dynamic key-value metadata, one-click sample filler, and batch mode (up to 100 recipients).
- **Providers (100% MongoDB):**
  - Dynamic catalog-driven CRUD (`GET /v1/providers/catalog`, `/v1/providers`) displaying required, optional, and AES-256-GCM encrypted secret fields.
  - One-click **copyable Inbound Webhook URL** (`/v1/webhooks/{code}`) for webhook-capable providers (`RESEND`, `META_WHATSAPP`, `EVOLUTION_API`, `TWILIO`, `WEBHOOK`).
  - Enable/disable toggle and synchronous test dispatch dialog (`POST /v1/providers/{code}/test`).
- **Logs & Replay:**
  - Paginated search with filters (`channel`, `status`, `destination`, `sendId`), color-coded status badges (`QUEUED`, `SENT`, `DELIVERED`, `READ`, `BOUNCED`, `FAILED`, `DLQ`), delivery attempts timeline, inbound webhook events timeline, and one-click **Replay** with optional provider override.
- **Connection Settings:**
  - Runtime modal to customize API Base URL and optional `X-API-Key` header with live `/actuator/health` check.

---

## Environment Configuration (`config/env.<env>.json`)

Mirroring the backend Spring profiles, the web app provides 6 environment files loaded natively via `--dart-define-from-file`:

| Profile | File | Default API URL | Footer Env Badge | Notes |
| :--- | :--- | :--- | :---: | :--- |
| `local` | [`config/env.local.json`](./config/env.local.json) | `http://localhost:8080` | `LOCAL` | Full access |
| `dev` | [`config/env.dev.json`](./config/env.dev.json) | `http://localhost:8080` | `DEV` | Full access |
| `hml` | [`config/env.hml.json`](./config/env.hml.json) | Staging URL | `HML` | Full access |
| `prod` | [`config/env.prod.json`](./config/env.prod.json) | Cloud Run Production URL | Hidden | Full access |
| `github` | [`config/env.github.json`](./config/env.github.json) | Cloud Run Demo URL | `GITHUB DEMO` | Read-only providers, hidden keys, fixed API URL, SMS Mock notice |
| `test` | [`config/env.test.json`](./config/env.test.json) | `http://localhost:8080` | `TEST` | Automated tests |

---

## Getting Started

Prerequisites: **Flutter SDK (stable)** with Web enabled (`flutter config --enable-web`) and [`rss-notification-engine-api`](../rss-notification-engine-api/README.md) running at `http://localhost:8080`.

```bash
flutter pub get
flutter run -d chrome --dart-define-from-file=config/env.local.json
```

## Testing & Production Web Build (GitHub Pages)

```bash
# Static analysis, unit/widget tests with LCOV coverage & HTML report
flutter analyze
flutter test --coverage --dart-define-from-file=config/env.test.json
dart run tool/generate_coverage_report.dart --open

# Public demo build targeting GitHub Pages (read-only providers & hidden keys)
flutter build web --release \
  --dart-define-from-file=config/env.github.json \
  --base-href "/rss-notification-engine/" \
  --dart-define=APP_VERSION=0.1.4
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
