# RSS Notification Engine

[Read in English](./README.md)

> [!WARNING]
> **Projeto em desenvolvimento ativo (WIP):** este repositório ainda está em fase de desenvolvimento e validação. Embora a API backend (`rss-notification-engine-api`) possua testes unitários automatizados, o fluxo completo ainda não passou por testes end-to-end em ambiente real/produção, o frontend Flutter Web (`rss-notification-engine-web`) ainda será adicionado e o projeto pode sofrer alterações sem aviso prévio.

Motor centralizado e assíncrono de envio de notificações **multi-canal** (E-mail, SMS, WhatsApp e Push) e **multi-provedor**, desenvolvido com **Java 26**, **Spring Boot 4**, **Virtual Threads**, **RabbitMQ** e **MongoDB**.

## Estrutura do Monorepo

```text
rss-notification-engine/
├── rss-notification-engine-api/   # Backend API (Java 26 + Spring Boot 4 + RabbitMQ + MongoDB)
├── rss-notification-engine-web/   # Frontend Web (planejado - Flutter Web)
├── docker-compose.yml             # Stack local completa (MongoDB 8, RabbitMQ 4, Mailpit, ntfy e API)
└── .env.example                   # Modelo de variáveis de ambiente
```

## Canais e Provedores Suportados

A gestão de provedores é **híbrida** (configuração padrão via YAML/variáveis de ambiente + gestão dinâmica via API/MongoDB, com segredos mascarados), suportando escolha por requisição e **fallback automático por prioridade**:

| Canal | Provedores Implementados | Opções Gratuitas / Self-Hosted |
|---|---|---|
| **EMAIL** | `SMTP`, `RESEND`, `WEBHOOK`, `MOCK` | **Mailpit** (Docker SMTP + Web UI `:8025`), **SMTP** próprio/Gmail/Brevo, **Resend** (3.000/mês grátis) |
| **PUSH** | `NTFY`, `FCM`, `WEBHOOK`, `MOCK` | **ntfy** (100% open-source no Docker `:8090` ou `ntfy.sh`), **FCM HTTP v1** (grátis ilimitado) |
| **WHATSAPP** | `META_WHATSAPP`, `EVOLUTION_API`, `WEBHOOK`, `MOCK` | **Meta WhatsApp Cloud API** (sandbox grátis), **Evolution API** (open-source self-hosted) |
| **SMS** | `TWILIO`, `WEBHOOK`, `MOCK` | **Twilio** (trial com crédito inicial), **Webhook** e **Mock** |

## Subindo tudo com Docker Compose

```bash
docker compose up --build
```

Serviços disponíveis localmente:
- **API & Swagger UI:** `http://localhost:8080/swagger-ui.html`
- **RabbitMQ Management:** `http://localhost:15672` (`rss_user` / `rss_pass`)
- **Mailpit (Caixa de entrada local de e-mails):** `http://localhost:8025`
- **ntfy (Push Notification local em tempo real):** `http://localhost:8090`
- **MongoDB 8:** `localhost:27017`

Para detalhes técnicos, endpoints, profiles e relatórios de testes da API, consulte [rss-notification-engine-api/README.pt-br.md](./rss-notification-engine-api/README.pt-br.md).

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
