---
name: flutter-web-dev
description: Procedural workflow for building, theming, testing, and verifying features in rss-notification-engine-web (Flutter 3.50 Web + Material 3 + Wasm-safe interop + multi-environment dart-define configs).
---

# Flutter Web Development Workflow (`rss-notification-engine-web`)

Use this skill when adding or modifying UI screens, API integrations, environment profiles, or tests in `rss-notification-engine-web`.

## 1. Before Editing
- Check `AGENTS.md` for architecture, naming, and security guardrails (`providersReadOnly`, `allowConnectionOverride`, `showSwaggerLink`, `showApiStatusBadge`).
- If the Dart & Flutter MCP Server is available, use it to inspect symbols and current analyzer diagnostics.

## 2. Implementation Checklist
1. **Imports:** Always use `import 'package:material_ui/material_ui.dart';`. Never import `package:flutter/material.dart`.
2. **Browser APIs:** Place any browser-only code behind a conditional import (`*_stub.dart` + `if (dart.library.js_interop) '*_web.dart'`) using `package:web/web.dart` so VM tests and Wasm builds succeed.
3. **Environment Flags:** When adding a compile-time flag to `lib/core/config/app_config.dart`, update **all six** files in `config/env.{local,dev,hml,prod,github,test}.json`.
4. **Theming & Contrast:** Verify colors work in both **Dark** (default) and **Light** modes using `Theme.of(context).brightness` and `Theme.of(context).colorScheme`.
5. **Overflow Protection:** Wrap `Row` labels in `Expanded`/`Flexible` with `TextOverflow.ellipsis`, use `Wrap` for responsive action bars, and set `isExpanded: true` on `DropdownButtonFormField`.
6. **Dialogs:** Form dialogs must set `barrierDismissible: false` and include top scroll padding so Material floating labels are never clipped.

## 3. Testing & Verification
Run all three checks and ensure zero warnings or failures:

```bash
flutter analyze
flutter test --dart-define-from-file=config/env.test.json
flutter build web --release --dart-define-from-file=config/env.github.json --base-href "/rss-notification-engine/"
```

- When mocking JSON responses with accented Portuguese text in `test/`, always use `http.Response.bytes(utf8.encode(jsonEncode(...)), status, headers: {'content-type': 'application/json; charset=utf-8'})`.
