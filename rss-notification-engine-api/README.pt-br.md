<div align="center">
  <img src="../docs/logo.png" alt="RSS Notification Engine" width="220" />
  <h1>RSS Notification Engine — API</h1>
  <p><strong>API REST assíncrona em Java 26 + Spring Boot 4 (Arquitetura Hexagonal) com RabbitMQ (retry/DLQ), provedores 100% no MongoDB criptografados em AES-256-GCM, fallback automático e webhooks verificados</strong></p>

  <p><a href="./README.md">Read in English</a></p>

  [![Versão](https://img.shields.io/badge/Vers%C3%A3o-0.1.4-blue?style=flat-square)](./pom.xml)
  [![Demo Online](https://img.shields.io/badge/Demo%20Online-GitHub%20Pages-0284c7?style=flat-square&logo=githubpages)](https://rodrigossbr.github.io/rss-notification-engine/)
  [![Swagger API](https://img.shields.io/badge/Swagger%20API-Cloud%20Run-85EA2D?style=flat-square&logo=swagger&logoColor=black)](https://rss-notification-engine-api-1000213971451.us-central1.run.app/swagger-ui.html)
  [![Java](https://img.shields.io/badge/Java-26-orange?style=flat-square&logo=openjdk)](https://openjdk.org/)
  [![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.0.4-brightgreen?style=flat-square&logo=springboot)](https://spring.io/projects/spring-boot)
  [![RabbitMQ](https://img.shields.io/badge/RabbitMQ-4-FF6600?style=flat-square&logo=rabbitmq&logoColor=white)](https://www.rabbitmq.com/)
  [![MongoDB](https://img.shields.io/badge/MongoDB-8-47A248?style=flat-square&logo=mongodb&logoColor=white)](https://www.mongodb.com/)
  [![Licença](https://img.shields.io/badge/Licen%C3%A7a-MIT-yellow.svg?style=flat-square)](../LICENSE)
</div>

---

> [!WARNING]
> **Projeto em desenvolvimento ativo (WIP):** esta API ainda está em fase de desenvolvimento e validação e pode sofrer alterações antes da versão `1.0.0`.

> [!TIP]
> **API & Demo Online:** explore a documentação interativa em **[Swagger UI (Google Cloud Run)](https://rss-notification-engine-api-1000213971451.us-central1.run.app/swagger-ui.html)** ou utilize o painel web em **[rodrigossbr.github.io/rss-notification-engine](https://rodrigossbr.github.io/rss-notification-engine/)**.
> *(Hospedada no Google Cloud Run com scale-to-zero; a primeira requisição após ociosidade pode levar alguns segundos para acordar.)*

## Stack & Tecnologias

| Categoria | Tecnologia | Versão | Finalidade |
| :--- | :--- | :--- | :--- |
| **Linguagem** | Java (OpenJDK / Temurin) | `26` | Runtime com Virtual Threads habilitadas |
| **Framework** | Spring Boot | `4.0.4` | Web, AMQP, Data MongoDB, Mail, Validation, Actuator e Docker Compose |
| **Mensageria** | RabbitMQ (Spring AMQP) | `4` | Exchange principal, filas de retry com TTL exponencial e Dead Letter Queues |
| **Banco de Dados** | MongoDB | `8` | `provider_configs` (UUID + segredos AES-256-GCM) e `notification_logs` |
| **Documentação** | Springdoc OpenAPI 3 | `3.3.0` | Swagger UI (`/swagger-ui.html`) e especificação `/v3/api-docs` |
| **Qualidade & Testes** | JUnit 5, Mockito, MockMvc, JaCoCo, Checkstyle | `0.8.15` / `3.6.0` | 48 testes unitários, relatórios HTML e Checkstyle estrito |

## Endpoints

### 1. Notificações (`/v1/notifications`)
- `POST /v1/notifications` — enfileira uma notificação (`202 Accepted`; aceita header `Idempotency-Key` e anexos Base64 em `EMAIL`, `WHATSAPP` e `PUSH` via `ntfy`/`Webhook`)
- `POST /v1/notifications/multipart` — enfileira notificação com upload direto de arquivos binários via `multipart/form-data` (`files`; até 5 arquivos, máx. 5 MB/arquivo e 8 MB no total)
- `POST /v1/notifications/batch` — enfileira até 100 notificações em lote (`202 Accepted`)
- `GET /v1/notifications` — busca paginada (`PagedModel`) com filtros (`channel`, `status`, `destination`, `sendId`, `providerCode`, `from`, `to`)
- `GET /v1/notifications/{id}` — detalha o log completo, tentativas de entrega e eventos de webhook
- `GET /v1/notifications/send/{sendId}` — lista todas as notificações de um mesmo lote `sendId`
- `POST /v1/notifications/{id}/replay` — reenfileira uma notificação `FAILED`, `DLQ` ou `BOUNCED` (com `overrideProviderCode` opcional)
- `GET /v1/notifications/stats` — métricas agregadas por status, canal, provedor e últimas 24h

Exemplo de payload (`POST /v1/notifications`):
```json
{
  "destination": "usuario@exemplo.com",
  "channel": "EMAIL",
  "providerCode": "smtp-mailpit",
  "content": {
    "subject": "Bem-vindo!",
    "body": "<h2>Olá!</h2><p>Sua conta foi ativada.</p>",
    "html": true
  },
  "maxAttempts": 3
}
```

### 2. Provedores (`/v1/providers`)
- `GET /v1/providers/catalog` — canais e 9 tipos de provedores (`SMTP`, `RESEND`, `NTFY`, `FCM`, `META_WHATSAPP`, `EVOLUTION_API`, `TWILIO`, `WEBHOOK`, `MOCK`) com campos obrigatórios, opcionais, secretos e flag `webhookSupported`
- `GET /v1/providers` — lista provedores salvos no MongoDB (segredos mascarados `****1234`, filtro opcional `?channel=...`)
- `GET /v1/providers/{code}` — busca provedor pelo código único
- `POST /v1/providers` — cadastra provedor (criptografa segredos em AES-256-GCM)
- `PUT /v1/providers/{code}` — atualiza provedor (preserva segredos criptografados quando enviados mascarados ou em branco)
- `PATCH /v1/providers/{code}/status` — habilita ou desabilita provedor
- `DELETE /v1/providers/{code}` — remove provedor do MongoDB
- `POST /v1/providers/{code}/test` — dispara teste síncrono direto pelo provedor

### 3. Webhooks de Retorno (`/v1/webhooks/{providerCode}`)
Isentos do filtro `X-API-Key` para que cada provedor externo autentique com sua própria assinatura/token:
- `GET /v1/webhooks/{providerCode}` — validação de desafio (ex.: Meta WhatsApp `hub.mode=subscribe`, `hub.verify_token`, `hub.challenge`)
- `POST /v1/webhooks/{providerCode}` — recebimento verificado de **Meta WhatsApp** (`X-Hub-Signature-256`), **Resend** (Svix HMAC-SHA256), **Twilio** (`X-Twilio-Signature` HMAC-SHA1 + `StatusCallback`), **Evolution API** e **Webhook** genérico; atualiza o status (`DELIVERED`, `READ`, `BOUNCED`, `FAILED`) sem regressão e registra o histórico em `webhookEvents`

## Profiles Disponíveis

- `local` (padrão): sobe `infra/docker-compose.yml` (`mongodb`, `rabbitmq`, `mailpit`, `ntfy`) automaticamente via Spring Boot Docker Compose, habilita Swagger + abertura automática no navegador + seed inicial em banco vazio, logs DEBUG.
- `dev`: aponta para os serviços do `docker-compose.yml` com seed inicial habilitado.
- `hml`: exige `MONGODB_URI`, `RABBITMQ_URI` (ou `RABBITMQ_*`) e `NOTIFICATION_CRYPTO_KEY`; desabilita seed e ativa `X-API-Key` por padrão.
- `test`: desabilita auto-startup dos listeners RabbitMQ e seed automático para testes automatizados.
- `prod`: exige `MONGODB_URI`, `RABBITMQ_URI` (ou `RABBITMQ_*`) e `NOTIFICATION_CRYPTO_KEY`; Swagger e seed desabilitados por padrão, pronto para Cloud Run (`infra/cloud-run-service.yaml`).
- `github`: perfil complementar da demonstração pública no GitHub Pages + Cloud Run (`SPRING_PROFILES_ACTIVE=prod,github`); bloqueia criação/edição/remoção de provedores (`403 Forbidden`), oculta totalmente chaves e configurações nas respostas da API, desabilita `X-API-Key`, habilita Swagger UI e garante automaticamente o provedor `sms-mock` caso não exista provedor SMS.

## Executando Testes e Relatórios

```bash
# Rodar Checkstyle + testes unitários + relatórios Surefire HTML e JaCoCo + empacotamento
./mvnw verify

# Rodar testes e abrir os relatórios HTML automaticamente no navegador
./mvnw test -Popen-reports
```

Relatórios gerados em:
- Surefire HTML: `target/reports/surefire-report.html`
- JaCoCo Coverage: `target/site/jacoco/index.html`

<div align="center">
  <hr>
  <p>Desenvolvido com 💻 e ☕ por <strong>Rodrigo S. Santos</strong></p>
  <img src="https://img.shields.io/badge/Local-Imbé%2C%20RS-blue?style=flat-square&logo=googlemaps&logoColor=white" alt="Local">
  <a href="mailto:rodrigoss.br%40gmail.com" target="_blank">
    <img src="https://img.shields.io/badge/Email-rodrigoss.br%40gmail.com-green?style=flat-square&logo=gmail&logoColor=white" alt="Email">
  </a>
  <a href="../LICENSE">
    <img src="https://img.shields.io/badge/Licen%C3%A7a-MIT-yellow?style=flat-square&logo=opensourceinitiative&logoColor=white" alt="Licença: MIT">
  </a>
  <p>© 2026 Todos os direitos reservados.</p>
</div>
