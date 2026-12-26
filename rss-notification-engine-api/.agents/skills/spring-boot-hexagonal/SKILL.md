---
name: spring-boot-hexagonal
description: Step-by-step procedural workflow for adding providers, webhooks, REST endpoints, or profiles to rss-notification-engine-api (Java 26 + Spring Boot 4 + Hexagonal Architecture + Checkstyle + JUnit 5).
---

# Spring Boot 4 Hexagonal Development Skill (`rss-notification-engine-api`)

Use this skill when implementing features, providers, webhooks, or fixes in `rss-notification-engine-api`.

## 1. Adding a New Notification Provider Adapter
1. Register the enum constant in `core/domain/enums/ProviderType.java` with exact `supportedChannels`, `selfHostedCapable`, `webhookSupported`, `attachmentsSupported`, `requiredSettings`, `optionalSettings`, and `secretSettings`.
2. Implement `NotificationProviderStrategy` in `adapters/out/providers/` using `RestClient` (or protocol client), classifying HTTP `5xx` / `429` / network errors as `retryable = true` and `4xx` as `retryable = false` in `ProviderDeliveryException`.
3. If the provider supports attachments, use `AttachmentMediaHelper` for MIME resolution and media classification; if not, fail fast with `retryable = false` when attachments are present so fallback chains can try another provider.
4. Add unit tests using `MockRestServiceServer` in `src/test/.../adapters/out/providers/NotificationProvidersTest.java`.

## 2. Adding a New Inbound Webhook Parser
1. Implement `InboundWebhookParserStrategy` in `adapters/out/webhooks/`.
2. Verify cryptographic signatures/tokens via `WebhookSignatureVerifier` (constant-time HMAC comparison) and throw `WebhookAuthenticationException` (`401`) on mismatch.
3. Map provider events to `NotificationStatus` (`DELIVERED`, `READ`, `BOUNCED`, `FAILED`) without allowing status regression.
4. Add unit tests in `InboundWebhooksTest.java`.

## 3. Adding or Modifying REST Endpoints
1. Keep controllers thin in `adapters/in/rest/controllers/`; delegate business rules to `core/usecase/`.
2. Use Java `record` DTOs with Jakarta Validation (`@Valid`, `@NotBlank`, `@NotNull`) and clear Springdoc `@Operation` / `@Schema` docs.
3. Map new domain exceptions to RFC 7807 `ProblemDetail` in `GlobalExceptionHandler.java`.
4. Add MockMvc coverage in `RestControllersTest.java`.

## 4. Verification Gate (Mandatory)
Run full Maven verification (Checkstyle + compile + unit tests + JaCoCo + package):

```bash
# Windows PowerShell (JDK 26)
$env:JAVA_HOME = 'C:\Users\db\.jdks\openjdk-26'
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
.\mvnw.cmd verify --no-transfer-progress
```

Confirm `0 Checkstyle violations`, all tests green, and `BUILD SUCCESS`.
