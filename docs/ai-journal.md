# AI Working Journal

Each entry records what I asked, what the AI produced, what I decided (accepted, challenged or overrode), why, and how I checked it. Entries 1-20 were written during the sprint (26-27 Nov 2026). Entries 21-22 were added after the reviewer's feedback (1 Dec 2026). Where I accepted something without questioning it, the entry says so.

---

## Entry 1: Understanding the brief (2026-11-26)
- **Prompt:** Pasted the brief: "explain what is the ask here and what needs to be done for this. I have java, spring-boot, angular experience over 7 years."
- **AI output:** A breakdown of the product (claimants, claims staff, managers), the deliverables, what the panel assesses, and a suggested plan: modular monolith, state machine, role-based auth, workload and exposure endpoints, Kafka for events.
- **Decision:** Accepted the decomposition and the backend-first priority, because the brief says a strong backend with a partial frontend beats a rushed attempt at both.
- **Why:** It fits my Java/Spring Boot background and the brief's own guidance. I did not challenge the proposed domain model at this point.

## Entry 2: Kafka decision (2026-11-26)
- **Prompt:** "I don't know kafka", then "What if I don't want to include kafka can't I do this".
- **AI output:** A plain-language Kafka summary and two options: (A) no Kafka, with domain events behind a `ClaimEventPublisher` interface, or (B) a small Kafka slice. It recommended Option A first, with a prepared answer for "why not Kafka?".
- **Decision:** I built without Kafka. The brief says I decide what uses REST and what uses Kafka, and with one service and one database there was no independent consumer. The `ClaimEventPublisher` interface was not implemented in the code, so the decision is documented but not demonstrated. The architecture doc says this plainly.
- **Why:** I had no Kafka experience and limited time, and I would rather explain a reasoned omission than present AI-scaffolded Kafka I cannot defend.
- **Follow-up:** Learn topic, partition, key, consumer group, at-least-once delivery and the outbox pattern for the walkthrough.

## Entry 3: Environment (2026-11-26)
- **Prompt:** "Let's say I don't have personal laptop that I can do all these in how can suggest a alternative to the recruiter?"
- **AI output:** Options (cloud dev environment, loaner laptop, extra time), a draft email to the recruiter, and a warning against using an employer's laptop for policy and IP reasons.
- **Decision:** Used GitHub Codespaces and did not use an employer machine.
- **Checked by:** Ran `java -version`, `node -v`, `docker -v`, `mvn -v` and `docker compose version` in the Codespace (Java 25, Node 24, Docker 29, Maven 3.10, Compose v5) instead of assuming what was installed.

## Entry 4: Database choice (2026-11-26)
- **Prompt:** "i don't know postgrace i only used mssql is that ok don't i get why postgrace?", then "explain what is the drawback of using MSSQL what do you mean by heavier container?"
- **AI output:** Recommended PostgreSQL, then compared it with SQL Server: about 2 GB minimum RAM and a 1.5 GB image for SQL Server, slower startup (which slows Testcontainers), an EULA step, and mostly minor SQL syntax differences.
- **Decision:** Challenged the default instead of accepting it, then chose Postgres.
- **Why:** It is lighter in a small Codespace and keeps container startup fast, and JPA plus Flyway hide most syntax differences. I can explain the trade-off honestly: I come from SQL Server.

## Entry 5: Project scaffold (2026-11-26)
- **Prompt:** Asked for the next steps after the toolchain check.
- **AI output:** A Spring Initializr command (web, JPA, validation, security, Postgres, Flyway, actuator, Testcontainers) and a Postgres `docker-compose.yml`.
- **Decision:** Accepted. I committed the scaffold and the compose file.
- **Checked by:** Postgres started with `docker compose up -d` (see Entry 7 for the first failure) and the application started.

## Entry 6: Datasource config, Flyway and ddl-auto (2026-11-26)
- **Prompt:** "i am using .properties file than .yaml so check my config and explain what is ddl-auto: validate and what is FlyWay?"
- **AI output:** The equivalent `.properties` settings and explanations. Flyway applies versioned SQL migrations and records them in `flyway_schema_history`. `ddl-auto=validate` makes Hibernate only check that entities match the schema.
- **Decision:** Kept my own `application.properties` instead of the AI's YAML. Accepted Flyway as the source of truth for the schema, with `validate` so entity/schema drift fails at startup.
- **Why:** Hibernate's `update` mode changes tables silently and cannot be reviewed. I asked for the explanation before accepting the setting, so I can defend it.
- **Schema (V1):** `claims` and `claim_status_history`, a `version` column for optimistic locking, `NUMERIC(14,2)` for money, `market` and `currency` fields for the six markets, and indexes on status, officer and claimant.

## Entry 7: Postgres not running (2026-11-26)
- **Prompt:** Pasted the startup error "Connection to localhost:5432 refused".
- **Problem:** The app failed to start because nothing was listening on port 5432.
- **Diagnosis:** `docker ps -a` listed no containers, so Postgres had never been started. The application config was fine.
- **Fix:** Ran `docker compose up -d` from the repo root, where `docker-compose.yml` lives.
- **Lesson:** Containers stop when the Codespace stops, so the README startup steps begin with `docker compose up -d`.

## Entry 8: Spring Security default lock-out (2026-11-26)
- **Prompt:** "the app is running successfully but it is asking for sign in".
- **Problem:** The app started but showed a login page for every URL.
- **Cause:** Spring Security locks everything by default. My temporary open `SecurityConfig` was not applied because its `package` line did not match its folder, so component scanning never picked it up.
- **Fix:** Corrected the package declaration and restarted. The login page disappeared.
- **Lesson:** Spring Boot only scans the main class's package and its sub-packages. The open config was explicitly temporary until JWT (Entry 16).

## Entry 9: First successful startup (2026-11-26)
- **Prompt:** "got it package line is the issue but now i am seeing WhiteLable Error page on server is that expected?"
- **AI output:** Explained that the Whitelabel 404 at `/` is expected, because no controller was mapped to that path yet.
- **Result:** The app connects to Postgres and Flyway applies V1.
- **Checked by:** `/actuator/health` returned UP and the V1 tables were present in Postgres.

## Entry 10: First vertical slice (2026-11-26)
- **Prompt:** "I am done with the check thank you let's start building code".
- **AI output:** The `ClaimStatus` enum with allowed transitions, a `Claim` entity (`@Version`, `BigDecimal` money, market and currency), `ClaimStatusHistory`, repositories, request/response records, `ClaimService`, `ClaimController`, a `@RestControllerAdvice` returning RFC 7807 `ProblemDetail`, and a first unit test.
- **Decision:** Accepted the design: status changes only through `Claim.changeStatus()`, DTOs instead of entities in the API, and submit writing the claim and its first history row in one transaction.
- **What I did not question:** the transition table itself, including that `REJECTED` is only reachable from `ASSESSED`. See Entry 21.
- **Known shortcut at the time:** `claimantId` came from the request body until JWT replaced it.

## Entry 11: Package name mismatch (2026-11-26)
- **Prompt:** Shared a screenshot of the editor (while asking how to close the Codespace) that showed the project's package names.
- **Problem:** The AI's code assumed the package `com.chubb.claims.claimsservice`, but my generated project uses `com.chubb.claims.claims_service`. VS Code wrote the `package` lines to match the folders, so imports and packages disagreed.
- **How it surfaced:** The screenshot showed the mismatch between a `package` line and an import.
- **Fix:** Bulk-replaced the package name with `sed` and recompiled.
- **Lesson:** The AI cannot see my project layout, so generated package names and file paths need checking against the real structure. This was an AI error found through verification.

## Entry 12: First tests and git slips (2026-11-26)
- **Prompt:** Shared a screenshot with "i am getting this error for this test command", and later "give me a git commit message i have added files from step 7 and did testcases ran successfully".
- **Tests:** `ClaimStatusTest` covers the happy path, skipped stages, terminal states and the entity rejecting an illegal transition. All 4 tests passed.
- **Slip 1:** Ran `./mvnw test` from the repo root, where there is no Maven wrapper. Fixed by running it from `claims-service`.
- **Slip 2:** Ran `git commit` without `git add`, so the new files stayed untracked. Fixed by staging first.

## Entry 13: End-to-end verification of submit and get (2026-11-26)
- **Prompt:** "first how can do the check for entry 13".
- **Checked by (curl):** `POST /api/claims` returned 201 with status `SUBMITTED` and a generated claim number. `GET /api/claims/{id}` returned the claim, an unknown id returned 404 with a clear message, invalid input returned 400 with field-level errors, and `claim_status_history` held the first row (`null` to `SUBMITTED`).

## Entry 14: Officer workflow (2026-11-26)
- **Prompt:** "checks done let's move forward", then pasted a compile error: "while running server we see this errors".
- **AI output:** Pick-up, assess, approve, reject, settle and information-request endpoints, a `V2` migration for `claim_info_requests`, and an assigned-officer check (403 for any other officer).
- **Decision:** Accepted explicit action endpoints instead of one generic "set status" call, so each action has its own validation and permission.
- **Compile error:** `InfoRequestNotFoundException` sat in the `domain` folder but declared the `service` package. I corrected the package line to match the folder.
- **Surprise 409:** My first pick-up returned 409 because the `$ID` shell variable still pointed to a claim I had already taken through the full lifecycle (SETTLED, version 6). The API was right and my test setup was wrong. I now create a fresh claim for each test run.
- **Checked by:** officer-1 picked up a claim (200); a second pick-up was rejected with 409 "already assigned"; officer-2 assessing officer-1's claim got 403; the history table showed the seven expected rows in order with the correct actors (claimant versus officer).
- **Not tested:** a truly simultaneous pick-up by two officers. The conflict I observed was the sequential case. See Entries 20 and 21.

## Entry 15: Claim queue and dashboards (2026-11-26)
- **Prompt:** Pasted the audit-trail query output for the full-lifecycle claim. The AI then proposed the next backend items (queue, workload, exposure), which answer the brief's questions about officer workload and liability exposure.
- **AI output:** A filterable, paged queue (JPA Specifications), a workload endpoint per officer, and an exposure endpoint.
- **Decision:** Accepted the AI's definitions: exposure is the reserve if the claim is assessed, otherwise the claimed amount; open means not `REJECTED` or `SETTLED`; amounts are grouped by market and currency and never summed across currencies; aggregates run in SQL via JPQL projections. I did not propose or challenge these definitions at the time. See Entry 21.
- **Checked by:** Seeded claims in several markets and compared the output. SG exposure was 8000.50 over 4 open claims, which matches 2500.50 + 2000 + 2500 (a reserve, not the 3000 claimed) + 1000. HK and TH appeared as separate currency lines, and the settled claim was excluded.

## Entry 16: JWT authentication and roles (2026-11-27)
- **Prompt:** "i have used arround 3 hours so let's do 2, 3, 5 for now" (README/OpenAPI, JWT, Angular).
- **AI output:** HS256 tokens issued by `/api/auth/login`, Spring Security as a resource server, URL rules by role plus ownership checks in the service layer, identity taken from the token instead of the request body, and 404 for another claimant's claim. Users are a hardcoded demo directory.
- **Decision:** Accepted, knowing the shortcuts: hardcoded users with a shared password, a shared HMAC secret with a development default, no refresh or revocation.
- **Checked by (curl):** no token returned 401; claimant pick-up, officer submit and officer exposure each returned 403; manager exposure returned 200; another claimant got 404 and the owner got 200; `/mine` returned only the claimant's own claims; officer-1 picked up a claim with a real token.
- **Not checked:** the concurrent pick-up demo with real tokens.
- **Problem I hit:** a missing-import question when adding `/mine`, resolved by adding the Spring Security imports.

## Entry 17: OpenAPI and README (2026-11-27)
- **Prompt:** "why am i seeing this is the url wrong?" (a screenshot of Swagger refusing to connect).
- **AI output:** The springdoc dependency (a version guessed for Spring Boot 4.2) and a README with the architecture decisions, shortcuts and next steps.
- **Problem:** Swagger showed "localhost refused to connect" because I opened `localhost:8080` in my own browser, while the app runs in the Codespace. Using the forwarded port URL fixed it.
- **Decision:** Accepted the README draft. I left one placeholder in it (the Angular line) and did not fill it in before submitting. The reviewer found it.

## Entry 18: Minimal Angular frontend (2026-11-27)
- **Prompt:** "let's do option: A a minimal Angular app", then "i am only seeing one port in ports tab 5432" and "why am i seeing some errors in angular application yet the app is running fine".
- **AI output:** Standalone components with signals, a functional HTTP interceptor and role guards, role-based routes in one app, and a dev-server proxy to avoid CORS.
- **Decision:** Accepted, with shortcuts: `window.prompt` for small inputs, hand-written API types instead of a client generated from OpenAPI, the token in `sessionStorage`, and no frontend tests.
- **Problems:** The Ports tab listed only 5432 until I forwarded 4200 manually. The Problems panel showed seven "cannot find module" errors that were stale editor diagnostics, because the app was building and running.
- **Checked by:** Angular served on port 4200 and loaded in the browser.

## Entry 19: Architecture document (2026-11-27)
- **Prompt:** "let's create docs/architecture.md".
- **AI output:** A document with Mermaid diagrams for components, the data model, the state machine and the concurrent pick-up sequence, plus API roles, security, exposure definitions, REST versus events, trade-offs and next steps.
- **Decision:** Accepted and committed. The document states explicitly that Kafka and the outbox, and integration tests, are not built.

## Entry 20: Testing coverage (2026-11-27)
- **What exists:** four unit tests on the status enum and entity, the Initializr-generated `contextLoads` test (needs Docker), and manual curl verification of the flows above.
- **What does not exist:** tests for services, controllers, security rules, validation, dashboards, the concurrent pick-up race, and the frontend.
- **Why:** The AI's time plan put JWT, the README and Angular ahead of Testcontainers tests, and I agreed with that order. The concurrent pick-up claim is the headline design point and it has no test, which was the wrong call. See Entry 21.

## Entry 21: Post-submission review of AI decisions (2026-12-01)
- **Prompt:** Pasted the reviewer's feedback and asked for the next steps.
- **Reviewer feedback received:** journal placeholders and an untitled entry; outcomes recorded more than prompts; no testing entry; Kafka delegated to the AI; no event-driven code; rejection only after assessment; audit trail not readable; rejection reason not visible to the claimant; dashboard records defined in the service layer; `ClaimService` importing an `api` class; a package mismatch; repeated role strings and pagination mapping; a README placeholder; empty `pom.xml` tags; a default JWT secret; thin tests with the race untested.
- **State machine (accepted from the AI without challenge):** Rejecting only after assessment is too strict. A claim can be invalid early (a lapsed policy, a duplicate, suspected fraud) and should be rejectable from `UNDER_REVIEW`, and arguably from `SUBMITTED`. I will change the transition table and the tests.
- **Exposure rule (accepted from the AI without challenge):** Using the reserve when assessed and the claimed amount otherwise is a reasonable estimate of outstanding liability. Its weaknesses: it ignores partial payments and recoveries, and it cannot be totalled across currencies without an FX source.
- **Kafka:** The AI explained it and I chose not to build it. The interface I said would keep the door open does not exist in code.
- **Planned changes (not done at the time of writing):** a `V3` migration for a visible rejection reason; a history endpoint with the same ownership rules; a `ClaimEventPublisher` interface with a Spring implementation and a listener; Testcontainers tests for the concurrent pick-up race plus security, validation and dashboard tests; DTOs moved out of the service layer; a roles constants class and a shared pagination mapper; the README, `pom.xml` and JWT secret cleanup.

## Entry 22: Reject rule, visible decision reason and claim history (2026-12-01)
- **Prompt:** "work on the details mentioned in the mail" (the reviewer's feedback).
- **AI output:** `UNDER_REVIEW` and `ASSESSED` can now move to `REJECTED`; a `V3` migration adds `decision_reason`, which is returned in the claim response; `GET /api/claims/{id}/history` returns the audit trail with the same ownership rule as claim detail; a claimant timeline in Angular; two new unit tests.
- **Decision:** Accepted. The rejection rule was my own gap (Entry 21), so this closes it.
- **Problem:** `docker compose up -d` failed after a Codespace restart with "container with given ID already exists". `docker compose down` followed by `up -d` fixed it, and the data survived because it lives in a named volume.
- **Checked by (curl):** reject straight from `UNDER_REVIEW` returned `REJECTED` with the reason; the claimant saw the status and reason; the history returned three ordered entries; another claimant got 404.
- **Design question I can answer:** the timeline shows staff ids such as `officer-1` to claimants. A production system would probably show a role label ("Claims team") instead of an internal id.

## Entry 23: Testcontainers tests for optimistic locking and concurrent pick-up (2026-12-01)
- **Prompt:** "Done what's the next step" (after updating the architecture doc), then "Done all are working what's next?" after running the tests.
- **AI output:** Two integration tests against a real Postgres container: a deterministic test that loads two copies of the same claim at the same version and expects the second save to fail with an optimistic-lock error, and a 25-round stress test where two officers pick up the same claim at the same moment and each round must have exactly one winner.
- **Decision:** Accepted both. The deterministic test matters because a race test can pass by luck if the threads never overlap, while the version check is proven every time.
- **Checked by:** Ran `./mvnw test -Dtest=ClaimPickUpConcurrencyTest`; both tests passed. The concurrency gap the reviewer named in Entries 14, 20 and 21 is now covered by tests.