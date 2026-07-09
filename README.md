# SahajSetu — सहज सेतु

> **The easy bridge between you and the government.**
> An AI-powered assistance layer over Indian government services. A citizen describes their
> problem in plain language; SahajSetu figures out the right government process, checks
> eligibility, tells them exactly which documents they need, pre-fills the application form,
> and guides them to the official submission point. **Assist-only — it never auto-submits.**

Full specification: `docs/SahajSetu_Project_Spec.md` · Architecture: `docs/SahajSetu_Architecture.md`

---

## Repository layout

```
SahajSetu/
├── backend/
│   ├── identity-service/      # Auth (JWT) + citizen profile          → port 8081
│   ├── eligibility-service/   # Config-driven rules engine            → port 8082
│   ├── document-service/      # Vault (MinIO) + OCR extraction lane   → port 8083
│   ├── ai-orchestrator/       # Spring AI: RAG, intent, explanations  → port 8084
│   ├── application-service/   # Tracking, blocked-by, deadlines       → port 8085
│   └── notification-service/  # Event-driven notification feed        → port 8086
├── frontend/                  # Angular SPA (CitizenOS dark UI)       → port 4200
├── service-configs/           # Government services AS DATA (the core idea)
├── corpus/                    # Official rules text, embedded for RAG
├── infra/                     # DB init scripts, sample documents
└── docker-compose.yml         # Postgres+pgvector, Redis, MinIO, Ollama, services
```

## The one idea that matters (read this before the code)

**The engine is code; a government service is data.** Adding a new service (a scholarship,
a certificate, a PAN reprint) means dropping a JSON file into `service-configs/` and a rules
document into `corpus/` — **zero engine code change**. There is deliberately no
`if (serviceId == "...")` anywhere in the engine; that is the litmus test.

Second rule: **eligibility decisions are deterministic** (rule evaluation over the profile).
The LLM never decides who qualifies for welfare — it only *phrases the explanation*, grounded
via RAG in the official corpus. If retrieval finds nothing relevant above a similarity
threshold, the assistant honestly declines instead of hallucinating
(**retrieval-confidence gating**).

## Phase 1 scope (this build)

Per spec §15 — the working spine:

- **Identity & Profile Service** — register/login (JWT, BCrypt), profile built from
  extracted document fields, each field carrying `source / confidence / verified`.
- **Eligibility Service** — the generic rule evaluator + Redis caching. Also hosts the
  checklist generator and form pre-fill for Phase 1 (they are pure config-driven engine
  work; they migrate to the dedicated Application Service in Phase 2).
- **Document Service** — manual upload lane: file → MinIO, metadata → Postgres, async
  OCR + field extraction with confidence scores, then pushes extracted fields to the
  profile. (`DocumentSource` adapter interface is in place; `DigiLockerAdapter` is Phase 2.)
- **AI Orchestrator** — built on **Spring AI** (`ChatClient` → Ollama,
  `VectorStore` → pgvector): `/ai/ask` (gated Q&A) and `/ai/explain`
  (verdict → plain-language why). Swapping LLM provider or vector DB is config, not code.
- **One real modeled service** — Income Certificate (config + corpus), the template all
  other services follow.
- **Angular frontend** — login → dashboard → schemes → apply journey
  (eligibility → checklist → pre-filled form) → vault, with the floating assistant.

**Phase 2.5 (built):** **DigiLocker verified lane** — full consent→fetch flow against a
built-in sandbox simulator (production DigiLocker API access is gated to registered
organizations; swapping in the real API touches one adapter method). Fetched documents
arrive issuer-verified: no OCR, full confidence, top of the trust order. Plus **voice
input** (browser Web Speech API, Hindi + English) on the Home intent bar and the
assistant, an upgraded chatbot UI, and consistent full-app language switching.

**Phase 2 (built):** Kafka event backbone (`document.processed`,
`application.status.changed`, `application.deadline.approaching`) with idempotent
consumers; **Application Service** (status timeline, live checklist, config-driven
blocked-by, deadline reminders, auto-promotion when uploads complete a checklist);
**Notification Service** (bilingual event-driven feed); **intent classification**
(`/ai/intent`, Spring AI structured output) behind the Home search bar; CitizenOS-style
dark UI with Home/Track pages. Still ahead in Phase 2: API Gateway, Config Server +
Eureka, DigiLocker lane, full proof set — see `docs/ROADMAP.md`.

## Running locally

Prerequisites: Docker Desktop (that's it for the full stack), or JDK 17 + Maven + Node 20
for running services individually.

```bash
# 1. Start everything
docker compose up --build

# 2. First run only: pull the LLM + embedding models into the Ollama container
docker exec sahajsetu-ollama ollama pull llama3.2
docker exec sahajsetu-ollama ollama pull nomic-embed-text

# 3. Open the app
http://localhost:4200
```

Service configs in `service-configs/` and corpus files in `corpus/` are loaded automatically
on startup (eligibility-service and ai-orchestrator respectively).

### Demo walkthrough

1. Register a citizen, log in.
2. Vault → upload a sample income proof / Aadhaar specimen (see `infra/sample-documents/`).
   OCR runs async; extracted fields appear on your profile, low-confidence ones flagged.
3. Schemes → see Income Certificate with an eligible / needs-info / not-eligible verdict
   and a plain-language explanation of *why*.
4. Apply → personalized checklist (have vs. missing) → pre-filled form → review →
   directed to the official submission point. **We stop at the submit button.**
5. Ask the floating assistant a question the corpus can answer — grounded reply.
   Ask something out of corpus — it declines and points to the right channel.

## Proving the config-driven claim

Copy `service-configs/income-certificate.json`, change the rules/documents/form, drop a
corpus file, restart. The new service appears in discovery with working eligibility,
checklist, and form pre-fill — with no code change. This is the Phase 1 exit criterion.