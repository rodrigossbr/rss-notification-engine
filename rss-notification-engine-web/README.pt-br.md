<div align="center">
  <img src="../docs/logo.png" alt="RSS Notification Engine" width="220" />
  <h1>RSS Notification Engine — Web</h1>
  <p><strong>Painel Flutter Web + Material 3 para métricas em tempo real, envio multi-canal único e em lote, gestão de provedores no MongoDB, URLs de webhook e histórico paginado com replay de DLQ</strong></p>

  <p><a href="./README.md">Read in English</a></p>

  [![Versão](https://img.shields.io/badge/Vers%C3%A3o-0.1.4-blue?style=flat-square)](./pubspec.yaml)
  [![Demo Online](https://img.shields.io/badge/Demo%20Online-GitHub%20Pages-0284c7?style=flat-square&logo=githubpages)](https://rodrigossbr.github.io/rss-notification-engine/?lang=pt)
  [![Swagger API](https://img.shields.io/badge/Swagger%20API-Cloud%20Run-85EA2D?style=flat-square&logo=swagger&logoColor=black)](https://rss-notification-engine-api-1000213971451.us-central1.run.app/swagger-ui.html)
  [![Flutter](https://img.shields.io/badge/Flutter-3.50%20Web-02569B?style=flat-square&logo=flutter)](https://flutter.dev/)
  [![Dart](https://img.shields.io/badge/Dart-3.14-0175C2?style=flat-square&logo=dart)](https://dart.dev/)
  [![Material 3](https://img.shields.io/badge/Material%203-material__ui-0D9488?style=flat-square&logo=materialdesign)](https://m3.material.io/)
  [![Licença](https://img.shields.io/badge/Licen%C3%A7a-MIT-yellow.svg?style=flat-square)](../LICENSE)
</div>

---

> [!WARNING]
> **Projeto em desenvolvimento ativo (WIP):** este painel Flutter Web ainda está em fase de desenvolvimento e validação e pode sofrer alterações antes da versão `1.0.0`.

Frontend oficial do **RSS Notification Engine**, integrado a todos os endpoints REST da [`rss-notification-engine-api`](../rss-notification-engine-api/README.pt-br.md).

> [!TIP]
> **Demo Online:** acesse a interface publicada em **[rodrigossbr.github.io/rss-notification-engine](https://rodrigossbr.github.io/rss-notification-engine/?lang=pt)** (conectada à API de demonstração no Google Cloud Run; a primeira requisição após ociosidade pode levar alguns segundos para acordar).

---

## Stack & Tecnologias

| Camada / Finalidade | Tecnologia | Versão |
| :--- | :--- | :--- |
| **Framework** | Flutter Web (`material_ui` Material Design 3) | 3.50 |
| **Linguagem** | Dart | 3.14 |
| **Cliente HTTP** | `http` com decodificação UTF-8 e parser RFC 7807 `ProblemDetail` | 1.7 |
| **Formatação & Persistência** | `intl` (datas/números PT-BR) + `shared_preferences` (tema, URL da API, `X-API-Key`) | 0.20 / 2.5 |
| **Configuração de Ambientes** | Profiles JSON nativos via `--dart-define-from-file` (`local`, `dev`, `hml`, `prod`, `github`, `test`) | — |
| **Qualidade & Testes** | `flutter analyze` (`flutter_lints`) + `flutter test` (unitários e widget) | 23 testes |

---

## Funcionalidades

- **Identidade Visual & Tema (Escuro padrão / Claro):**
  - Paleta Material 3 derivada do gradiente oficial do logo (Azul Cobalto → Ciano Oceano → Verde Esmeralda), iniciando em modo escuro com alternância instantânea e persistência no navegador.
- **Dashboard & Visão Geral:**
  - Hero com logotipo oficial, cards de KPIs em tempo real (`Total`, `Entregues 24h`, `Falhas/DLQ 24h`, `Provedores Ativos`) e barras de distribuição por canal, status e provedor (`GET /v1/notifications/stats`).
- **Enviar Notificações (Único & Lote):**
  - Seleção de canal (`EMAIL`, `PUSH`, `WHATSAPP`, `SMS`), escolha de provedor específico ou fallback automático por prioridade, `Idempotency-Key`, modo HTML, **upload de múltiplos arquivos anexos** (até 5 arquivos / 5 MB por arquivo / 8 MB total para SMTP, Resend, Meta WhatsApp, Evolution API, ntfy e Webhook), metadados chave/valor, preenchimento automático de exemplo e envio em lote (até 100 destinatários).
- **Provedores (100% MongoDB):**
  - CRUD orientado pelo catálogo dinâmico (`GET /v1/providers/catalog`, `/v1/providers`) exibindo campos obrigatórios, opcionais e segredos criptografados em AES-256-GCM.
  - **URL pronta do Webhook de retorno** (`/v1/webhooks/{code}`) com cópia rápida para os provedores suportados (`RESEND`, `META_WHATSAPP`, `EVOLUTION_API`, `TWILIO`, `WEBHOOK`).
  - Toggle habilitar/desabilitar e modal de teste síncrono (`POST /v1/providers/{code}/test`).
- **Histórico & Replay:**
  - Busca paginada com filtros (`channel`, `status`, `destination`, `sendId`), badges coloridos por status (`QUEUED`, `SENT`, `DELIVERED`, `READ`, `BOUNCED`, `FAILED`, `DLQ`), linha do tempo das tentativas de entrega e dos eventos de webhook, e botão de **Replay** com override opcional de provedor.
- **Configurações de Conexão:**
  - Modal em tempo real para alterar a URL Base da API e `X-API-Key` opcional com teste direto em `/actuator/health`.

---

## Configuração de Ambientes (`config/env.<env>.json`)

Espelhando os profiles do backend Spring, o front disponibiliza 6 arquivos carregados nativamente via `--dart-define-from-file`:

| Ambiente | Arquivo | URL Padrão da API | Badge no Rodapé | Observações |
| :--- | :--- | :--- | :---: | :--- |
| `local` | [`config/env.local.json`](./config/env.local.json) | `http://localhost:8080` | `LOCAL` | Acesso completo |
| `dev` | [`config/env.dev.json`](./config/env.dev.json) | `http://localhost:8080` | `DEV` | Acesso completo |
| `hml` | [`config/env.hml.json`](./config/env.hml.json) | URL de Homologação | `HML` | Acesso completo |
| `prod` | [`config/env.prod.json`](./config/env.prod.json) | URL de Produção (Cloud Run) | Oculto | Acesso completo |
| `github` | [`config/env.github.json`](./config/env.github.json) | URL Demo (Cloud Run) | `GITHUB DEMO` | Provedores somente leitura, chaves ocultas, URL fixa e aviso de SMS Mock |
| `test` | [`config/env.test.json`](./config/env.test.json) | `http://localhost:8080` | `TEST` | Testes automatizados |

---

## Como Executar

Pré-requisitos: **Flutter SDK (stable)** com suporte Web (`flutter config --enable-web`) e a [`rss-notification-engine-api`](../rss-notification-engine-api/README.pt-br.md) rodando em `http://localhost:8080`.

```bash
flutter pub get
flutter run -d chrome --dart-define-from-file=config/env.local.json
```

## Testes e Build para Produção (GitHub Pages)

```bash
# Análise estática, testes com cobertura LCOV e relatório HTML
flutter analyze
flutter test --coverage --dart-define-from-file=config/env.test.json
dart run tool/generate_coverage_report.dart --open

# Build de demonstração para o GitHub Pages (provedores bloqueados e chaves ocultas)
flutter build web --release \
  --dart-define-from-file=config/env.github.json \
  --base-href "/rss-notification-engine/" \
  --dart-define=APP_VERSION=0.1.4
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
