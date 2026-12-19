# Spring Boot 1.5 -> 4.x Fleet Migration Guardrails

1. ALWAYS create a fresh Git branch (`migration/boot-4-jdk21`) or Git worktree before modifying any service.
2. ALWAYS run `scripts/run-openrewrite.sh` BEFORE manual code edits. Do not hand-edit `javax.*` -> `jakarta.*` or POM parent versions if OpenRewrite can do it.
3. NEVER run mutative `oc` commands (`apply`, `delete`, `patch`, `scale`) against `QA`, `UAT`, or `PROD` namespaces. Only `oc apply --dry-run=server` against `DEV` is permitted autonomously.
4. PRESERVE all REST JSON schemas, date formats, and HTTP status codes consumed by Angular & Angular Kendo UI clients.
5. VERIFY: Every migrated service MUST pass `mvn clean verify` on JDK 21, Testcontainers smoke tests, and OpenShift 4.22 manifest dry-run before marking complete.
