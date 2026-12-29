<div align="center">
  <img src="./docs/logo.png" alt="RSS Notification Engine" width="240" />
  <h1>RSS Notification Engine</h1>
  <p><strong>Hub full-stack assíncrono de notificações multi-canal e multi-provedor (E-mail, Push, WhatsApp e SMS) com filas RabbitMQ/DLQ, provedores no MongoDB criptografados em AES-256-GCM, webhooks de retorno e painel Flutter Web</strong></p>

  <p><a href="./README.md">Read in English</a></p>

  [![Versão](https://img.shields.io/badge/Vers%C3%A3o-0.1.4-blue?style=flat-square)](./rss-notification-engine-api/pom.xml)
  [![Demo Online](https://img.shields.io/badge/Demo%20Online-GitHub%20Pages-0284c7?style=flat-square&logo=githubpages)](https://rodrigossbr.github.io/rss-notification-engine/?lang=pt)
  [![Swagger API](https://img.shields.io/badge/Swagger%20API-Cloud%20Run-85EA2D?style=flat-square&logo=swagger&logoColor=black)](https://rss-notification-engine-api-1000213971451.us-central1.run.app/swagger-ui.html)
  [![Java](https://img.shields.io/badge/Java-26-orange?style=flat-square&logo=openjdk)](https://openjdk.org/)
  [![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.0.4-brightgreen?style=flat-square&logo=springboot)](https://spring.io/projects/spring-boot)
  [![Flutter](https://img.shields.io/badge/Flutter-3.50%20Web-02569B?style=flat-square&logo=flutter)](https://flutter.dev/)
  [![Dart](https://img.shields.io/badge/Dart-3.14-0175C2?style=flat-square&logo=dart)](https://dart.dev/)
  [![RabbitMQ](https://img.shields.io/badge/RabbitMQ-4-FF6600?style=flat-square&logo=rabbitmq&logoColor=white)](https://www.rabbitmq.com/)
  [![MongoDB](https://img.shields.io/badge/MongoDB-8-47A248?style=flat-square&logo=mongodb&logoColor=white)](https://www.mongodb.com/)
  [![Licença](https://img.shields.io/badge/Licen%C3%A7a-MIT-yellow.svg?style=flat-square)](LICENSE)
</div>

---

> [!WARNING]
> **Projeto em desenvolvimento ativo (WIP):** este repositório ainda está em fase de desenvolvimento e validação. Embora a API backend (`rss-notification-engine-api`) e o painel Flutter Web (`rss-notification-engine-web`) possuam testes automatizados, alterações com quebra de compatibilidade podem ocorrer antes da versão `1.0.0`.

O **RSS Notification Engine** é um monorepo full-stack projetado para centralizar o envio assíncrono de notificações em **E-mail**, **Push**, **WhatsApp** e **SMS**, com filas **RabbitMQ**, retries com backoff exponencial, **Dead Letter Queues (DLQ)** com replay manual, **gestão de provedores 100% no MongoDB** com **criptografia AES-256-GCM em repouso**, **recebimento de webhooks de status** (`DELIVERED`, `READ`, `BOUNCED`, `FAILED`) e **painel administrativo em Flutter Web**.

> [!TIP]
> **Demo Online:** teste o painel em **[rodrigossbr.github.io/rss-notification-engine](https://rodrigossbr.github.io/rss-notification-engine/?lang=pt)** e explore os endpoints no **[Swagger UI (Google Cloud Run)](https://rss-notification-engine-api-1000213971451.us-central1.run.app/swagger-ui.html)**.
> *(A API da demo escala para zero no Google Cloud Run quando ociosa, então a primeira requisição pode levar alguns segundos para acordar.)*

---

## Visão Geral da Arquitetura

```mermaid
flowchart LR
    User["Navegador"] --> Web["rss-notification-engine-web\nFlutter Web (Material 3)\nGitHub Pages / Local"]
    Web -- "/v1/*" --> Api["rss-notification-engine-api\nSpring Boot 4 + Java 26\n(Hexagonal :8080)"]
    Api --> Mongo[("MongoDB 8\nProvedores (AES-256-GCM)\ne Logs de Entrega")]
    Api <--> Rabbit["RabbitMQ 4\nPrincipal / Retry (TTL) / DLQ"]
    Api -- "Prioridade + Fallback" --> Providers["Provedores\nSMTP, Resend, ntfy, FCM,\nMeta WhatsApp, Evolution,\nTwilio, Webhook, Mock"]
    Providers -- "GET/POST /v1/webhooks/{code}" --> Api
```

---

## Estrutura do Monorepo

| Módulo | Responsabilidade | Principais Recursos | Documentação |
| :--- | :--- | :--- | :--- |
| [`rss-notification-engine-api`](./rss-notification-engine-api) | API REST + Workers Assíncronos | Arquitetura Hexagonal, pipeline RabbitMQ (main/retry/DLQ), 9 estratégias de provedor, criptografia AES-256-GCM no MongoDB, webhooks de retorno (`/v1/webhooks/{code}`), idempotência, OpenAPI/Swagger | [README da API](./rss-notification-engine-api/README.pt-br.md) |
| [`rss-notification-engine-web`](./rss-notification-engine-web) | Painel Web (SPA) | Flutter Web + Material 3 (`material_ui`), tema escuro padrão / claro, métricas em tempo real, envio unificado com `InputChip` (único/lote), anexos multi-arquivo, CRUD de provedores guiado por catálogo com URL de webhook copiável, logs + replay, 6 ambientes JSON | [README do Web](./rss-notification-engine-web/README.pt-br.md) |
| [`docker-compose.yml`](./docker-compose.yml) | Orquestração Local | Sobe `mongodb`, `rabbitmq`, `mailpit`, `ntfy` e `api` com healthchecks e volumes persistentes | — |

```text
rss-notification-engine/
├── README.md
├── README.pt-br.md
├── LICENSE
├── docker-compose.yml              # Stack local completa (MongoDB 8, RabbitMQ 4, Mailpit, ntfy e API)
├── .env.example                    # Modelo de variáveis de ambiente
├── docs/logo.png                   # Logotipo da identidade visual
├── .github/workflows/              # CI, deploy Cloud Run (API) e deploy GitHub Pages (tag v*.*.*)
├── rss-notification-engine-api/    # Backend Spring Boot 4 / Java 26 (Arquitetura Hexagonal)
└── rss-notification-engine-web/    # Frontend Flutter Web 3.50 / Dart 3.14
```

---

## Stack & Tecnologias

| Camada | Tecnologias | Versões |
| :--- | :--- | :--- |
| **Backend** | Java, Spring Boot, Virtual Threads, Spring AMQP (RabbitMQ), Spring Data MongoDB, Bean Validation, Springdoc OpenAPI, Actuator | Java 26 / Spring Boot 4.0.4 |
| **Frontend** | Flutter Web, Dart, Material 3 (`material_ui`), `http`, `intl`, `shared_preferences`, ambientes nativos `--dart-define-from-file` | Flutter 3.50 / Dart 3.14 |
| **Segurança & Mensageria** | Criptografia AES-256-GCM em repouso (`NOTIFICATION_CRYPTO_KEY`), verificação HMAC-SHA256 / Svix / HMAC-SHA1 para webhooks, `Idempotency-Key`, `X-API-Key` opcional | RabbitMQ 4 / MongoDB 8 |
| **Qualidade & Testes** | JUnit 5, Mockito, MockMvc, JaCoCo 0.8.15, Checkstyle estrito (API) • `flutter analyze` + `flutter test --coverage` + relatório HTML (Web) | 48 testes API (98,4% linhas) • 23 testes Web (91,5% linhas) |
| **Infra & Nuvem** | Docker Multi-stage, Docker Compose, Spring Boot Docker Compose (`local`), Google Cloud Run, MongoDB Atlas M0, CloudAMQP, GitHub Pages | Pronto p/ Free Tier |

---

## Canais e Provedores Suportados

Todas as configurações de provedores são armazenadas **100% no MongoDB** (`provider_configs`) e gerenciadas dinamicamente via API REST, com **criptografia AES-256-GCM em repouso**, mascaramento automático nas respostas, ordenação por prioridade e **fallback automático** em caso de falha.

| Canal | Provedores Implementados | Webhook de Retorno | Opções Gratuitas / Self-Hosted |
| :--- | :--- | :---: | :--- |
| **EMAIL** | `SMTP`, `RESEND`, `WEBHOOK`, `MOCK` | ✅ (`RESEND`, `WEBHOOK`) | **Mailpit** (Docker `:8025`), **Resend** (3.000/mês grátis), Gmail / Brevo / SMTP próprio |
| **PUSH** | `NTFY`, `FCM`, `WEBHOOK`, `MOCK` | ✅ (`WEBHOOK`) | **ntfy** (open-source no Docker `:8090` ou `ntfy.sh`), **FCM HTTP v1** (grátis ilimitado) |
| **WHATSAPP** | `META_WHATSAPP`, `EVOLUTION_API`, `WEBHOOK`, `MOCK` | ✅ (`META_WHATSAPP`, `EVOLUTION_API`, `WEBHOOK`) | **Meta Cloud API** (sandbox grátis e conversas de serviço gratuitas), **Evolution API** (open-source self-hosted) |
| **SMS** | `TWILIO`, `WEBHOOK`, `MOCK` | ✅ (`TWILIO`, `WEBHOOK`) | **Twilio** (crédito trial), **Webhook** (Android SMS Gateway / n8n), **Mock** |

> [!NOTE]
> **Responsabilidade focada:** este serviço concentra-se exclusivamente em entrega assíncrona, roteamento, retries, DLQ, webhooks e auditoria. As notificações recebem o conteúdo pronto (`subject` + `body`) — a renderização de templates pode ser feita pelo chamador ou pelo `rss-doc-generator`.

---

## Como Executar

### Opção 1 — Stack Completa com Docker Compose

```bash
docker compose up --build
```

Serviços locais disponíveis:
- **API & Swagger UI:** `http://localhost:8080/swagger-ui.html`
- **RabbitMQ Management:** `http://localhost:15672` (`rss_user` / `rss_pass`)
- **Mailpit (Caixa de entrada de e-mails):** `http://localhost:8025`
- **ntfy (Push Notification local em tempo real):** `http://localhost:8090`
- **MongoDB 8:** `localhost:27017`

### Opção 2 — Desenvolvimento Local (IDE + Flutter Web)

1. **Backend API (profile `local`):** rode `RssNotificationEngineApplication` com `-Dspring.profiles.active=local`. O Spring Boot Docker Compose sobe automaticamente `rss-notification-engine-api/infra/docker-compose.yml` (`mongodb`, `rabbitmq`, `mailpit`, `ntfy`), faz o seed inicial de provedores locais se o banco estiver vazio e abre o Swagger UI no navegador.
2. **Painel Flutter Web:**
   ```bash
   cd rss-notification-engine-web
   flutter pub get
   flutter run -d chrome --dart-define-from-file=config/env.local.json
   ```

<div align="center">
  <hr>
  <p>Desenvolvido com 💻 e ☕ por <strong>Rodrigo S. Santos</strong></p>
  <img src="https://img.shields.io/badge/Local-Imbé%2C%20RS-blue?style=flat-square&logo=googlemaps&logoColor=white" alt="Local">
  <a href="mailto:rodrigoss.br%40gmail.com" target="_blank">
    <img src="https://img.shields.io/badge/Email-rodrigoss.br%40gmail.com-green?style=flat-square&logo=gmail&logoColor=white" alt="Email">
  </a>
  <a href="./LICENSE">
    <img src="https://img.shields.io/badge/Licen%C3%A7a-MIT-yellow?style=flat-square&logo=opensourceinitiative&logoColor=white" alt="Licença: MIT">
  </a>
  <p>© 2026 Todos os direitos reservados.</p>
</div>
