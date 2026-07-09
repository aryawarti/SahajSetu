# SahajSetu — Build Roadmap & Status

> Companion to `SahajSetu_Project_Spec.md` (§15). Tracks what is DONE, what comes NEXT,
> and the exact order of work. Update this file as phases complete.

---

## Phase 1 — Working spine ✅ BUILT (verify locally)

| Piece | Status | Where |
|---|---|---|
| Identity & Profile service (JWT, BCrypt, profile w/ source+confidence+verified) | ✅ | `backend/identity-service` |
| Eligibility service — config-driven rule engine, deterministic verdicts | ✅ | `backend/eligibility-service` |
| Checklist generator + form pre-fill (Phase 1 home; moves to Application svc in P2) | ✅ | `backend/eligibility-service/journey` |
| Document service — MinIO vault + async OCR lane (Tesseract) + confidence | ✅ | `backend/document-service` |
| AI Orchestrator — Spring AI (ChatClient→Ollama, VectorStore→pgvector) + retrieval-confidence gating | ✅ | `backend/ai-orchestrator` |
| 2 real services modeled as config + corpus (proves zero-code onboarding) | ✅ | `service-configs/`, `corpus/` |
| Angular SPA — login, dashboard, schemes, apply journey, vault, assistant | ✅ | `frontend/` |
| i18n en+hi at UI edge + AI edge, LanguageResolver, locale-agnostic core | ✅ | throughout |
| Docker Compose (Postgres+pgvector, Redis, MinIO, Ollama, 4 services, SPA) | ✅ | `docker-compose.yml` |
| Unit tests for the rule engine | ✅ | `eligibility-service/src/test` |

**Remaining Phase 1 exit tasks (human):** run it end-to-end, walk the demo journey,
and be able to whiteboard every component from memory (spec §19).

---

## Phase 2 — Distributed depth (IN PROGRESS)

| Step | Status |
|---|---|
| 1. Kafka event backbone — `document.processed` emitted by document-service; identity consumes it (idempotent via processed_events dedup) | ✅ BUILT |
| 2. Application Service (:8085) — lifecycle PREPARING→…→COMPLETED, timeline, live checklist, blocked-by via `issuesDocumentType`, deadlines, auto-promote on document events | ✅ BUILT |
| 3. Notification Service (:8086) — consumes status/deadline/document events into a bilingual feed | ✅ BUILT |
| 4. Intent classification — `/ai/intent` (Spring AI structured output), catalog fetched live from eligibility; wired to the Home search bar | ✅ BUILT |
| 5. UI revamp — CitizenOS dark shell, Home (intent bar, quick actions, in-progress, needs-attention), Track page with stepper + timeline | ✅ BUILT |
| 6. API Gateway (Spring Cloud Gateway :8080) — single entry, JWT at the edge, one URL in `api.ts` | ⬜ NEXT |
| 7. Config Server + Eureka discovery | ⬜ |
| 8. DigiLocker verified lane — full consent→fetch→verified-fields flow against a built-in **sandbox simulator** (production API is gated to registered orgs; real adapter = one class swap in `DigiLockerService.fetchFromIssuer`) | ✅ SIMULATED |
| 8b. Voice input (Web Speech API, hi-IN/en-IN) on Home intent bar + assistant; chatbot UI upgrade (welcome, suggestions, typing indicator) | ✅ BUILT |
| 9. Full proof set (~8–10 services) via config + corpus only | ⬜ |
| 10. Cache hardening — `profile.updated` / `service.config.changed` events evict Redis instead of TTL | ⬜ |
| 11. Cross-document mismatch detection ("Ramesh K" vs "Ramesh Kumar") surfaced as a fix suggestion | ⬜ |

Design notes for the built steps:
- Eligibility keeps its read-only checklist/form endpoints (pre-application preview);
  application-service owns the LIVE checklist + state once an application exists.
- Dead-letter topics & retry tuning are deliberately deferred to the gateway/ops step.

---

## Phase 3 — Scale, ops, polish

1. **CI/CD:** GitHub Actions — build + test each service on push, build/push Docker images.
2. **Kubernetes:** manifests/Helm for all services; managed Postgres/Redis/Kafka in cloud;
   S3 instead of MinIO; secrets via K8s secrets.
3. **Observability:** Prometheus + Grafana (actuator/prometheus is one dependency away),
   centralized logs (Loki), tracing (OpenTelemetry → Zipkin/Tempo).
4. **Search at scale:** HNSW index on pgvector (or move to Qdrant), optional Elasticsearch.
5. **Grievance & appeals module** (fast-follow feature): RTI/complaint drafting, appeal helper.
6. **Catalogue stubs** for the remaining ~25 domains — config-only entries that show the
   scaling story on the Schemes page.

---

## Standing rules (never violate — spec §5)

- No `if (serviceId == ...)` in the engine, ever.
- LLM never decides eligibility; it only phrases explanations, grounded via RAG.
- Assistant declines what retrieval can't ground (confidence gating).
- Stop at the submit button (assist-only, never auto-submit).
- Language only at UI/AI edges; core stays locale-agnostic.
- OCR values below 0.8 confidence require citizen confirmation before use.
