# Daymark

Privacy-first weather client. This repository is the ClojureScript + Maestro rewrite (version 3.0.0).

Phase 0 is the foundation only: project layout, strict content-security policy, the privacy invariant check, and the production web build. Locked decisions are in [docs/ADR-001-cljs-maestro-rewrite.md](docs/ADR-001-cljs-maestro-rewrite.md).

```bash
bb check:privacy
bb build:web
```
