# Contributing

## Workflow
1. Pick or open an **issue** that describes the change.
2. Create a **branch** from `main`: `feature/<short-name>`, `fix/<short-name>` or `docs/<short-name>`.
3. Make **small commits**, one idea each, with a clear message:
   - `feat: …` new behaviour · `fix: …` bug fix · `test: …` tests · `docs: …` documentation · `refactor: …` no behaviour change · `ci: …` build
4. Push the branch and open a **pull request**. CI must be green.
5. A **teammate reviews** and approves; then merge.

## Before you push
```bash
mvn verify                                  # Java tests, layer rules, coverage gate
cd web-tests && npm install && npm test     # website tests
```

## Code rules
- Respect the layers (`domain` ← `service` ← `infra` / `ui` / `web`); `ArchitectureTest` checks them.
- A new pattern needs a test, a row in `docs/PATTERN_REGISTER.md` and, if it is a design decision, an ADR in `docs/adr/`.
- A new API endpoint needs a test in `ApiServerTest` and a line in `docs/API.md`.
- Formatting follows `.editorconfig` (4 spaces for Java, 2 for web files).
