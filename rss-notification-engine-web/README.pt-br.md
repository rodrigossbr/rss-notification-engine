<div align="center">
  <img src="../docs/logo.png" alt="RSS Notification Engine" width="220" />
  <h1>RSS Notification Engine Web</h1>
  <p><a href="./README.md">Read in English</a></p>
</div>

> [!WARNING]
> **Projeto em desenvolvimento ativo (WIP):** este painel Flutter Web ainda está em fase de desenvolvimento e validação, podendo sofrer alterações sem aviso prévio.

Painel web em **Flutter Web** para o **RSS Notification Engine**, com métricas em tempo real, envio único e em lote multi-canal, gestão completa de provedores no MongoDB (segredos criptografados em AES-256-GCM), teste síncrono de credenciais e histórico paginado com replay de DLQ.

## Funcionalidades

- **Tema escuro como padrão + alternância para tema claro** (persistido no navegador).
- **Dashboard & Estatísticas**: indicadores em tempo real (`GET /v1/notifications/stats`) segmentados por canal, status e provedor.
- **Enviar Notificações**: envio único (`POST /v1/notifications`) e em lote (`POST /v1/notifications/batch`) para `EMAIL`, `PUSH`, `WHATSAPP` e `SMS`, com provedor opcional, `Idempotency-Key`, modo HTML e metadados extras.
- **Provedores (100% MongoDB)**: CRUD orientado pelo catálogo dinâmico (`GET /v1/providers/catalog`, `/v1/providers`), ativação/desativação, prioridade de fallback, preservação de segredos mascarados, URL pronta do Webhook de retorno (`/v1/webhooks/{code}`) com cópia rápida e modal de teste síncrono (`POST /v1/providers/{code}/test`).
- **Histórico & Replay**: busca paginada com filtros (`channel`, `status`, `destination`, `sendId`), linha do tempo das tentativas de entrega e dos eventos de webhook (`DELIVERED`, `READ`, `BOUNCED`) e botão de **Replay** (`POST /v1/notifications/{id}/replay`).
- **Configurações de Conexão**: ajuste em tempo real da URL da API e chave opcional `X-API-Key` com teste em `/actuator/health`.

## Configuração de Ambientes (`config/env.<env>.json`)

Espelhando os 5 profiles do backend Spring, o front disponibiliza 5 arquivos carregados nativamente via `--dart-define-from-file`:

- `config/env.local.json` — desenvolvimento local (`http://localhost:8080`, exibe badge `LOCAL`)
- `config/env.dev.json` — ambiente de desenvolvimento/Docker (badge `DEV`)
- `config/env.hml.json` — homologação (badge `HML`)
- `config/env.prod.json` — produção (oculta badge de ambiente)
- `config/env.test.json` — testes automatizados (badge `TEST`)

## Executando Localmente

Pré-requisitos: **Flutter SDK (stable)** com suporte Web (`flutter config --enable-web`) e a API `rss-notification-engine-api` rodando em `http://localhost:8080`.

```bash
flutter pub get
flutter run -d chrome --dart-define-from-file=config/env.local.json
```

## Testes e Build para Produção (GitHub Pages)

```bash
# Análise estática e testes unitários/widget
flutter analyze
flutter test --dart-define-from-file=config/env.test.json

# Build de produção para o GitHub Pages (qualquer --dart-define sobrescreve o arquivo JSON)
flutter build web --release \
  --dart-define-from-file=config/env.prod.json \
  --base-href "/rss-notification-engine/" \
  --dart-define=API_BASE_URL=https://sua-api.run.app \
  --dart-define=APP_VERSION=0.1.0
```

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
