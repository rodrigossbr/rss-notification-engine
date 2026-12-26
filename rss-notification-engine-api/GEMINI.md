# GEMINI.md — RSS Notification Engine API

Follow all architecture, Checkstyle, security, and verification guidelines defined in [`AGENTS.md`](./AGENTS.md).

## Quick Reminders for Gemini Agents

1. Respect Hexagonal Architecture boundaries (`core/` depends only on domain & ports; external integrations belong in `adapters/out/`).
2. Respect `config/checkstyle/checkstyle.xml` (max 125 chars per line, 4 spaces, no wildcard/unused imports).
3. Keep `github` profile read-only locks, AES-256-GCM secret masking, webhook signature checks, and attachment size limits intact.
4. Always verify changes with `./mvnw verify --no-transfer-progress` (or `.\mvnw.cmd verify --no-transfer-progress` on Windows with JDK 26).
