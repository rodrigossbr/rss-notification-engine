# GEMINI.md — RSS Notification Engine Web (Flutter)

Follow all project rules, architecture conventions, MCP server workflows, and verification commands defined in [`AGENTS.md`](./AGENTS.md).

## Quick Reminders for Gemini Agents

1. Prefer **Dart and Flutter MCP Server** tools (`dart mcp-server`) for analyzer diagnostics, symbol resolution, test execution, and formatting whenever connected.
2. Always import `package:material_ui/material_ui.dart` (never `package:flutter/material.dart`) and keep web interop Wasm-compatible via `package:web/web.dart` + conditional stub imports.
3. Validate changes with `flutter analyze`, `flutter test --dart-define-from-file=config/env.test.json`, and `flutter build web --release --dart-define-from-file=config/env.github.json --base-href "/rss-notification-engine/"`.
