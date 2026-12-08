# RévisIA

> © 2026 Amel Maouchi. All rights reserved (see [LICENSE](LICENSE)).

A teacher uploads a PDF course, an AI drafts a quiz in the background, and the teacher reviews, edits and publishes it. Students take the quiz, are graded on the server, and can stream an AI explanation of the questions they missed. The teacher sees the results on a dashboard.

![Architecture](docs/architecture.png)

## Tech stack
- **Frontend:** Angular 22 (standalone components), Angular Material, 4 Web Components built with `@angular/elements`
- **Backend:** Java 21, Spring Boot 4.2, Maven multi-module
- **Microservices:** Spring Cloud Config, Eureka, Spring Cloud Gateway; `user`, `course`, `quiz`, `attempt` and `ai` services, one PostgreSQL database each
- **APIs:** REST, GraphQL (Spring for GraphQL), gRPC (including server streaming), Server-Sent Events
- **AI:** Spring AI with Google Gemini (Groq as backup)
- **Security:** JWT, role-based access (teacher / student)
- **Data:** PostgreSQL 16, Flyway, Spring Data JPA, Datafaker seed data, Apache PDFBox

## Run it
Prerequisites: JDK 21, Maven, Node 22.22+ with npm, Docker.

```bash
./start.sh        # builds, starts PostgreSQL + all services + the Angular app, loads test data
./stop.sh         # stops everything
```
Then open http://localhost:4200. `start.sh` creates `.env` from `.env.example`. Add a `GEMINI_API_KEY` (or `GROQ_API_KEY` with `--ai=groq`) for the real AI; without a key it runs with a stub AI.

Test accounts, password `password123`: `teacher1@revisia.dz`, `student1@revisia.dz` (up to `student40`).

## License
Copyright 2026 Amel Maouchi. All rights reserved. Not open source: the code may not be copied, modified, distributed, or used without written permission. Third-party libraries keep their own licenses (see [NOTICE](NOTICE)).
