# RSS Notification Engine API

[Read in English](./README.md)

> [!WARNING]
> **Projeto em desenvolvimento ativo (WIP):** esta API ainda está em fase de desenvolvimento e validação. Apesar de contar com testes unitários, ainda não foi testada de ponta a ponta em ambiente real/produção e pode sofrer alterações sem aviso prévio.

Backend assíncrono multi-canal e multi-provedor em **Java 26 + Spring Boot 4.0.4**.

## Principais Recursos

- **Arquitetura Hexagonal enxuta**: domínio, validadores (`Validator<T>`), portas de saída e casos de uso desacoplados dos adaptadores de entrada/saída.
- **Pipeline RabbitMQ completo**:
  - Exchange principal `notification.exchange` com 4 filas dedicadas (`q.notifications.email`, `q.notifications.sms`, `q.notifications.whatsapp`, `q.notifications.push`).
  - Retry com backoff exponencial via `notification.retry.exchange` e filas `*.retry` com TTL por mensagem.
  - Dead Letter Exchange `notification.dlx` e filas `*.dlq` + endpoint de **replay** (`POST /v1/notifications/{id}/replay`).
- **Multi-provedor híbrido (YAML + MongoDB)**:
  - 9 estratégias prontas: `SMTP`, `RESEND`, `NTFY`, `FCM`, `META_WHATSAPP`, `EVOLUTION_API`, `TWILIO`, `WEBHOOK`, `MOCK`.
  - Fallback automático ordenado por `priority`, seleção explícita por requisição (`providerCode`), mascaramento automático de credenciais e endpoint de teste direto (`POST /v1/providers/{code}/test`).
- **Templates FreeMarker**: proteção contra SSTI (`ALLOWS_NOTHING_RESOLVER`), escape HTML automático, extração de variáveis e endpoints de preview (salvo e inline).
- **Observabilidade & Segurança**: `Idempotency-Key`, `X-Request-Id` no MDC/header, `ProblemDetail` (RFC 7807), paginação via `PagedModel`, estatísticas agregadas (`/v1/notifications/stats`), Actuator e filtro opcional de API Key (`X-API-Key`).

## Profiles Disponíveis

- `local` (padrão): MongoDB/RabbitMQ/Mailpit/ntfy em `localhost`, Swagger habilitado, logs DEBUG.
- `dev`: aponta para nomes de serviços do `docker-compose.yml`.
- `hml`: exige `MONGODB_URI`/`RABBITMQ_*` e ativa `X-API-Key` por padrão.
- `test`: desabilita auto-startup dos listeners RabbitMQ para testes automatizados.
- `prod`: Swagger desabilitado por padrão, `X-API-Key` habilitado, logs otimizados.

## Executando Testes e Relatórios

```bash
# Rodar Checkstyle + testes + gerar relatórios Surefire HTML e JaCoCo
./mvnw test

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
