# AGENTS.md — RSS Notification Engine API (Java 26 + Spring Boot 4)

Persistent rules and engineering guardrails for AI coding agents working on `rss-notification-engine-api`, combining Hexagonal Architecture with Spring AI agentic workflow best practices (strict type-safe contracts, progressive-disclosure skills, least-privilege guardrails, and mandatory build/test verification loops).

## 1. Tech Stack & Runtime

- **Language:** Java `26` (Virtual Threads enabled: `spring.threads.virtual.enabled: true`)
- **Framework:** Spring Boot `4.0.4` (Web MVC, AMQP/RabbitMQ, Data MongoDB, JavaMail, Validation, Actuator, Docker Compose)
- **Database:** MongoDB `8` with standard UUID representation (`spring.mongodb.representation.uuid: standard`)
- **OpenAPI / Tooling:** Springdoc OpenAPI 3 (`3.3.0`) — keep `@Operation` and `@Schema` descriptions accurate and self-contained so both humans and AI/MCP API clients understand every endpoint and field.
- **Quality Gates:** Checkstyle (`config/checkstyle/checkstyle.xml`, fails build on error), JUnit 5 + Mockito + MockMvc, JaCoCo (`0.8.15`).

## 2. Hexagonal Architecture & Package Boundaries

```text
src/main/java/br/com/rss/notificationengine/
  core/
    domain/        # Pure immutable Java records & builders (no Spring/Mongo annotations)
    domain/enums/  # NotificationChannel, NotificationStatus, ProviderType (capabilities catalog)
    exception/     # Domain & HTTP-mapped exceptions (Business, NotFound, Duplicate, ReadOnly, Delivery, WebhookAuth)
    ports/out/     # Outbound port interfaces (repositories, broker, crypto, provider & webhook strategies)
    usecase/       # Application services orchestrating domain logic & ports
    validation/    # SendNotificationValidator, ProviderConfigValidator
  adapters/
    in/rest/       # Controllers, request/response records, GlobalExceptionHandler (RFC 7807), filters
    in/rabbitmq/   # RabbitMQ queue consumers
    out/mongodb/   # Mongo documents, Spring Data repositories, persistence adapters
    out/providers/ # Strategy adapters (SMTP, Resend, Meta WhatsApp, Evolution API, ntfy, FCM, Twilio, Webhook, Mock)
    out/rabbitmq/  # Broker publisher & queue message records
    out/security/  # AesGcmSecretCryptoAdapter
    out/webhooks/  # Signature verification & provider-specific inbound webhook parsers
  config/          # Spring configuration, NotificationProperties, seed runners, OpenAPI, CORS, RestClient
```

**Strict architectural rules:**
- `core/` must **never** depend on `adapters/` (except Spring `@Service`/`@Component` DI wiring via ports).
- Use Java `record`s for DTOs and immutable domain value objects; use `@Builder(toBuilder = true)` when copy-on-update is needed.
- Return RFC 7807 `ProblemDetail` for all API errors via `GlobalExceptionHandler` (use Spring 7 status constants like `HttpStatus.UNPROCESSABLE_CONTENT` and `HttpStatus.CONTENT_TOO_LARGE`).

## 3. Coding Style & Checkstyle (Mandatory)

`./mvnw verify` enforces `config/checkstyle/checkstyle.xml` with `failsOnError=true`:
- **UTF-8**, **4-space indentation**, **no tabs**.
- **Max line length: 125 characters** (except `package`, `import`, `http://`, `https://`).
- **No star imports (`*`), no unused imports, no redundant imports.**
- Always use braces `{}` on `if`/`for`/`while`, proper modifier order, `L` (uppercase) for long literals, simplified boolean expressions/returns.
- In Spring Boot 4, do **not** assume `RestClient.Builder` is auto-configured when instantiating custom clients — use `RestClient.builder()` directly (see `RestClientConfig`).

## 4. Security, Profiles & Agentic Guardrails

- **Secrets:** All provider secret settings (`ProviderType.secretSettings`) must be encrypted at rest via `SecretCryptoPort` (`AES-256-GCM`) and masked in REST responses via `ManageProviderUseCase.maskSecrets(...)`. Never log decrypted credentials.
- **GitHub Demo Read-Only Profile (`application-github.yaml`, active as `prod,github`):**
  - `notification.providers.read-only: true` blocks provider mutations with `403 Forbidden` (`ProviderReadOnlyException`) and makes `maskSecrets(...)` return `Map.of()` so zero keys/settings leak.
  - `notification.providers.ensure-sms-mock: true` guarantees `sms-mock` exists on startup when no SMS provider is configured.
- **Attachments:** Enforced by `SendNotificationValidator` (max 5 files, 5 MB/file, 8 MB total raw size to stay safely below MongoDB's 16 MB BSON limit). Keep `NotificationLogResponse` lightweight (return `AttachmentSummary` metadata, never Base64 blobs).
- **Webhooks (`/v1/webhooks/{providerCode}`):** Exempt from `X-API-Key`, authenticated strictly via provider-specific cryptographic signature/token verification (`WebhookSignatureVerifier`). Never allow status regression (e.g. `READ` → `DELIVERED`).
- **Spring AI / Future Agentic Integrations:** If adding LLM or Spring AI agent features (`ChatClient`, `@Tool`, MCP tools), prefer deterministic workflows over unconstrained loops, use typed Java `record` inputs/outputs, enforce timeouts/retry bounds, and isolate AI calls behind an outbound port in `core/ports/out/`.

## 5. Evaluator-Optimizer Verification Loop

After every Java change, **always** run the full verification gate before reporting completion:

```bash
# Linux / macOS
./mvnw verify --no-transfer-progress

# Windows PowerShell (ensure JDK 26 is active in JAVA_HOME)
.\mvnw.cmd verify --no-transfer-progress
```

Generated reports:
- Surefire HTML: `target/reports/surefire-report.html`
- JaCoCo Coverage: `target/site/jacoco/index.html`

Never commit or declare success if Checkstyle has > 0 violations or any unit test fails.
