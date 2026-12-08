# CLAUDE.md — Working rules for RévisIA

Read this file at the start of every session and follow it. Milestones and their status are in `progress.md`.

## The feedback loop
Work milestone by milestone, in **small steps** (one testable piece at a time). Each step goes through this loop:

1. **Plan** — say what you'll build in this step, which files you'll touch and why. Keep it short.
2. **Build** — implement the smallest piece that can be tested. Simple, explicit code. No clever abstractions, no new library without agreement.
3. **Verify** — actually run it: build (`mvn -q -pl <module> -am verify` / `ng build`), start the service, call it (curl, GraphiQL, grpcurl, browser). Show the real output. Never claim something works without having run it.
4. **Review** — show what changed and the result, then wait for feedback before moving on.
5. **Fix** — apply the feedback, re-verify.
6. **Track** — update `progress.md` (status, date, short note).
7. **Commit** — one commit per step, clear message: `M05: async quiz generation with @Async + status GENERATING→DRAFT`.

A milestone is closed only when every acceptance criterion was demonstrated by running it and the change was approved.

## Code rules
- Respect the service boundaries: a service never reads another service's database. Cross-service calls go through gRPC (or REST via the gateway).
- **"The AI proposes, the teacher decides"** is a backend rule: students only ever receive `PUBLISHED` quizzes; questions are editable only in `DRAFT`. Enforce it in the service layer and cover it with a test.
- Same structure in every business service: `controller` / `graphql` / `grpc` → `service` → `repository` → `entity`, plus `dto`.
- Comment the non-obvious lines (why, not what). Short, in plain English.
- Configuration lives in `backend/config-repo/`, not hard-coded.
- Database changes go through Flyway migrations (`V1__…`, `V2__…`), never by hand.
- Unit tests for the core rules: published-only for students, grading, AI output validation.
- Build only what is asked; no extra features unless agreed.
- Don't leave TODOs or half-finished code at the end of a step.
- Secrets (`GEMINI_API_KEY`, `GROQ_API_KEY`, `JWT_SECRET`) come from environment variables / the git-ignored `.env`, never committed, never printed in logs.
- Don't burn the free AI quota: use the `stub` profile of ai-service while working on other services; call the real API only when testing AI features. Never call the LLM in unit tests.

## When something goes wrong
- If a build or run fails, show the error, explain the cause in one or two sentences, then fix it.
- If a technical decision turns out wrong (e.g., a version incompatibility), stop, lay out the options, and agree on one before continuing.
