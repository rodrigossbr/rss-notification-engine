# AGENTS.md — RSS Notification Engine Web (Flutter)

This file defines persistent AI coding-assistant rules and repository conventions for `rss-notification-engine-web`, aligned with the official Flutter AI guidelines (`https://docs.flutter.dev/ai/get-started`).

## 1. Tech Stack & Runtime

- **Flutter SDK:** `3.50+` (Web target, Wasm dry-run compatible)
- **Dart SDK:** `3.14+`
- **UI Package:** `package:material_ui/material_ui.dart` (Material Design 3) — **never** import deprecated `package:flutter/material.dart`.
- **Web Interop:** `package:web/web.dart` + `dart:js_interop` via conditional imports (`*_stub.dart` / `*_web.dart`) so unit/widget tests run cleanly on Dart VM and builds remain Wasm-compatible. **Never** use legacy `dart:html` or `dart:js`.
- **Backend API:** `rss-notification-engine-api` (Java 26 + Spring Boot 4 + RabbitMQ + MongoDB).

## 2. Dart & Flutter MCP Server Workflow

When the **Dart and Flutter MCP Server** (`dart mcp-server`) is connected:
- Prefer MCP tools for live analyzer diagnostics, symbol lookup, pub.dev documentation, `dart fix`, `dart format`, and running tests before falling back to shell commands.
- Trigger stateful hot reload/restart when iterating on a running Flutter session.
- Always resolve all analyzer warnings and lints before finishing a task.

## 3. Repository Architecture

```text
config/                     # Environment JSON profiles (--dart-define-from-file)
  env.local.json            # Local dev (http://localhost:8080, Swagger ON)
  env.dev.json              # Dev environment
  env.hml.json              # Staging environment
  env.prod.json             # Production (Swagger OFF, Env badge OFF)
  env.github.json           # Public GitHub Pages demo (read-only providers, hidden keys, no API status badge)
  env.test.json             # Automated test defaults
lib/
  app.dart                  # Root MaterialApp, navigation shell & theme wiring
  main.dart                 # Bootstrap & SharedPreferences settings load
  core/
    api/                    # HTTP client + RFC 7807 ProblemDetail ApiException
    config/                 # AppConfig & AppEnvironment (compile-time dart-defines)
    models/                 # Immutable Dart models & API enums
    state/                  # ChangeNotifier controllers (AppSettingsController)
    theme/                  # AppBrand & AppTheme (Dark default + Light theme)
    utils/                  # Conditional web helpers (file picker, external URL launcher)
  features/
    home/                   # KPI dashboard & architecture overview
    send/                   # Unified InputChip recipients + multi-file attachments
    providers/              # Catalog-driven provider CRUD, test dialog & read-only demo lock
    logs/                   # Paginated search, detail dialog, webhook timeline & DLQ replay
    settings/               # Runtime API URL & X-API-Key modal (when allowed by env)
  shared/
    widgets/                # AppShell, StatusBadge, ChannelBadge, FeedbackBanner, EmptyStateView
test/                       # Unit & widget tests (MockClient with UTF-8 responses)
```

## 4. Coding & UI Guidelines

- **Immutability & Performance:** Prefer `const` constructors, `final` fields, and small focused widgets. Avoid rebuilding large subtrees unnecessarily.
- **Colors & Theming:**
  - Dark theme is the default; **every** screen, badge, banner, and dialog must maintain high contrast in **both** Dark and Light themes.
  - Use `Theme.of(context).colorScheme` and `color.withValues(alpha: ...)` (never deprecated `withOpacity`).
- **Layout Safety (No `RenderFlex` Overflows):**
  - Wrap flexible `Row` text children in `Expanded` / `Flexible` with `overflow: TextOverflow.ellipsis`.
  - Set `isExpanded: true` on `DropdownButtonFormField` and `TextOverflow.ellipsis` on dropdown items.
  - Use `barrierDismissible: false` on dialogs containing forms and add top padding inside scrollable dialog bodies so floating labels never clip.
- **Security & Demo Mode Guardrails:**
  - Respect `AppConfig.providersReadOnly`, `AppConfig.allowConnectionOverride`, `AppConfig.showSwaggerLink`, and `AppConfig.showApiStatusBadge`.
  - Never hardcode API keys, credentials, or secrets in Dart code or JSON configs.

## 5. Testing & Verification

Run these checks after code changes:

```bash
flutter analyze
flutter test --dart-define-from-file=config/env.test.json
flutter build web --release --dart-define-from-file=config/env.github.json --base-href "/rss-notification-engine/"
```

- In `MockClient` tests returning Portuguese/accented JSON, always return `http.Response.bytes(utf8.encode(jsonEncode(...)), status, headers: {'content-type': 'application/json; charset=utf-8'})` to avoid Latin-1 encoding corruption.
- Keep widget tests deterministic by injecting overrides (e.g., `checkHealthOnStart: false`, `filePickerOverride`) and setting explicit desktop/mobile viewport sizes via `tester.view.physicalSize`.
