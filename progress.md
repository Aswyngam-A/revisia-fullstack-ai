# RévisIA — Progress

The project was built milestone by milestone, each split into small steps: plan → build → verify by running it → review → fix → commit (see `CLAUDE.md`). Statuses: `TODO` · `IN PROGRESS` · `DONE`

| # | Milestone | Status | Technical notes |
|---|---|---|---|
| M00 | Setup & repo skeleton | DONE | Maven multi-module with Spring Boot / Cloud / AI BOMs, shared `proto` module, PostgreSQL in Docker (one database per service), Angular + Material skeleton |
| M01 | Technical services | DONE | Config server (native, `config-repo/`), Eureka, Spring Cloud Gateway with `lb://` routes and CORS |
| M02 | user-service | DONE | Login with BCrypt, JWT issued here and checked at the gateway, roles TEACHER / STUDENT, Datafaker seed (3 teachers, 40 students) |
| M03 | course-service | DONE | Multipart PDF upload, PDFBox text extraction + page-1 cover image, gRPC `GetCourseText` |
| M04 | ai-service | DONE | Spring AI on an OpenAI-compatible client (Gemini, Groq profile), gRPC `GenerateQuiz` + server-streaming `ExplainAnswer`, output validation with one retry, `stub` profile |
| M05 | quiz-service | DONE | GraphQL review / edit / publish, `@Async` generation GENERATING → DRAFT, SSE notification, gRPC `GetAnswerKey` |
| M06 | attempt-service | DONE | REST submission with server-side grading, gRPC stream → SSE explanation, GraphQL dashboard, seeded attempts |
| M07 | Angular: foundation + teacher screens | DONE | Login, JWT interceptor, role guards, new quiz, review / publish, dashboard |
| M08 | Angular: student screens + web components | DONE | Quiz list, take quiz, result; `rv-pdf-dropzone`, `rv-question-card`, `rv-score`, `rv-streaming-text` (Shadow DOM, `@angular/elements`); streaming via `fetch` + `ReadableStream` |
| M09 | Integration | DONE | Fresh clone + empty database run end to end, architecture diagram, secrets scan |
| M10 | Demo data | DONE | Pre-generated backup quiz in the seed |
| M11 | UI/UX pass | DONE | Material 3 theme, loading / empty / error states, responsive at 375 px and desktop |
| M12 | One-command start | DONE | `start.sh` / `stop.sh`: ordered startup with port checks, logs in `.run/` |
