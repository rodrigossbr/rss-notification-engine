# AGENTS.md — rss-notification-engine

Monorepo:
- `rss-notification-engine-api/` — Java 26 + Spring Boot 4 hexagonal backend (RabbitMQ, MongoDB, AES-256-GCM encrypted providers, multi-channel attachments & verified webhooks). Follow `rss-notification-engine-api/AGENTS.md` and validate with `./mvnw verify`.
- `rss-notification-engine-web/` — Flutter 3.50 Web + Material 3 (`material_ui`) frontend. Follow `rss-notification-engine-web/AGENTS.md` and validate with `flutter analyze`, `flutter test --dart-define-from-file=config/env.test.json`, and `flutter build web --release --dart-define-from-file=config/env.github.json --base-href "/rss-notification-engine/"`.
