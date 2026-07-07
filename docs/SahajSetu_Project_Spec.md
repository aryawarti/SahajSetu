# SahajSetu — Project Specification & Build Brief

> **SahajSetu** (सहज सेतु — "the easy bridge") · an AI CitizenOS for government services
> *Tagline: the easy bridge between you and the government.*

> **Purpose of this document:** This is the complete source-of-truth specification for the SahajSetu project. It is written to be handed to an AI build agent (Claude Cowork) or a developer so they understand exactly what is being built, why, in what order, and with what constraints. Read the whole thing before writing any code. Nothing here is decorative — every service, technology, and boundary exists for a stated reason. ("CitizenOS" is used as the category descriptor for the platform.)

---

## 1. One-line summary

SahajSetu is an AI-powered assistance layer over Indian government services — the easy bridge between citizens and government. A citizen describes their problem in plain language ("I lost my PAN", "my father died", "I want a scholarship"), and the platform figures out which government process applies, whether they are eligible, exactly what documents they need, helps them produce a correctly completed application, and tracks it to completion — for any government service, through a **config-driven engine** rather than one-off hardcoded integrations.

It is **not** a chatbot. The conversational assistant is one module among many; the value is a set of orchestrated services (eligibility, document intelligence, checklist, form-fill, vault, tracking) working over a citizen's real profile and a corpus of official rules.

---

## 2. The problem

Government services in India are:
- **Scattered** across dozens of central, state, and municipal portals.
- **Written in dense bureaucratic language** most citizens can't decode.
- **Governed by eligibility rules** that are hard to map to one's own situation.

As a result: eligible people miss schemes they qualify for; applications get rejected over a wrong document or format; citizens waste days — or pay middlemen (CSC/Jan Seva Kendra operators) — just to figure out *what to do*.

There is no single place that looks at *your* situation and tells you, in plain language, what you're eligible for, what you need, and how to complete it correctly.

**The core insight:** A citizen doesn't think "I need the Revenue Department website." They think "I need a caste certificate." The platform's central job is the translation layer: **Citizen Intent → Government Process.**

---

## 3. Why this problem is worth solving (and why no API "solves" it already)

The absence of clean government APIs for scheme rules, eligibility, and processes is **not a blocker — it is the reason the product has value.** If this data were available via APIs, citizens wouldn't be confused and CSC operators wouldn't have jobs. The value SahajSetu adds is *assembling and reasoning over* information that no single API provides.

Government portals (DigiLocker, UMANG, MyScheme, CPGRAMS) are **catalogues and storage** — they tell you a scheme exists and hold your documents. SahajSetu is the **intelligence and last-mile layer** — personalized eligibility reasoning, document-gap detection, and guided completion.

---

## 4. Target users

**Primary (MVP):** Individual citizens who need to complete a government process and don't know how — students seeking scholarships, families needing certificates, people replacing lost documents.

**Conceptual scaling users (roadmap, not MVP):**
- CSC / Jan Seva Kendra operators (the "digital operator" B2B angle).
- Government departments (who benefit from higher scheme uptake, fewer rejected applications, reduced helpdesk load).

**Positioning for a future government pitch:** SahajSetu is an *assistance and preparation layer on top of* existing portals — it increases correct scheme uptake, reduces rejected/incomplete applications, and reaches citizens in plain language, **without replacing, scraping, or bypassing any official system.**

---

## 5. Non-negotiable design principles

These principles shape every architectural decision. Do not violate them.

### 5.1 Config-driven engine (the most important principle)
The system is **one engine that runs N configurations**, not N hardcoded service integrations. A "government service" (a scholarship, an income certificate, a PAN reprint) is a **data object** — eligibility rules, required documents, process steps, form schema, and a document corpus reference — **not code**. The engine reads rules as data and behaves identically for service #1 or service #3,000.

**Consequence:** Adding a new government service must be a configuration + corpus task, never an engine code change. There must be **no** `if (service == "PM-KISAN")` logic anywhere in the engine.

### 5.2 Engine vs. data separation
- **Engine (code):** eligibility evaluator, document pipeline, checklist generator, form-fill, tracking, RAG assistant. Built once. ~90% of engineering effort. This is what makes the project a portfolio/interview showcase.
- **Data (config + corpus):** the actual services modeled from official sources. A bounded, curated dataset. ~10 real services for the MVP; the rest are roadmap.

### 5.3 Adapter pattern for external data sources
All external data sources sit behind a common interface (e.g. `DocumentSource`, `ServiceDataProvider`). The engine talks only to the interface. Today: `DigiLockerAdapter`, `ManualUploadAdapter`, `MySchemeConfigProvider`. Tomorrow, a real government API becomes `GovApiAdapter implements ServiceDataProvider` — **one new class, engine untouched.** This is the property that makes the system integrable and future-proof.

### 5.4 Assist, never auto-submit
The platform **stops at the submit button.** It does not impersonate, scrape, or auto-submit to government portals (no public APIs, plus ToS/legal risk). It prepares the citizen so they arrive at the government's own system fully prepared and correct. This is both a legal safeguard and a trust feature.

### 5.5 Grounded AI, deterministic decisions
- **Eligibility decisions are deterministic** (rule evaluation), so they are correct and auditable. An LLM must never *decide* whether someone qualifies for welfare.
- **AI does the language work:** intent classification, plain-language explanation of verdicts, checklist/form drafting, conversational Q&A — all **grounded via RAG** in the official corpus, never free-hallucinated.

### 5.6 Confirm-before-trust for extracted data
Document extraction (OCR) produces confidence scores. Low-confidence fields are surfaced to the citizen for confirmation before they feed eligibility or forms. A wrong OCR'd income figure must never silently deny someone a scheme.

### 5.7 Depth over breadth
Build the engine deep and complete on a small proof set of services. The broad multi-domain vision is a **roadmap and an architecture talking point**, never a backlog to fully build. A finished project strong on a few domains beats a half-built one that touches everything.

### 5.8 Internationalization (i18n) as a decoupled, cross-cutting concern
Language is a **presentation-edge concern, never entangled with business logic.** Core services (eligibility, rules, workflow, tracking) are **locale-agnostic** — they compute verdicts and state without ever seeing a language. Language is applied only at two edges: UI rendering and AI-output generation. This guarantees that adding a language, changing the default, or switching to region-based auto-detection **never touches core logic.** See §11.5 for the mechanism.

---

## 6. Scope

### 6.1 Domains (the full vision — the catalogue, mostly roadmap)
The platform conceptually covers citizen↔government interaction across domains including: Identity & Personal Documents, Certificates, Welfare Schemes, Income Tax, Business & MSME, Property & Land, Transport, Police & Legal, Health, Education, Employment, Pension, Banking, Utilities, Rural Development, Agriculture, Women & Child Welfare, Senior Citizens, Disability, RTI & Grievances, Voting, Immigration, Housing, Municipal Services, Emergency Services.

**These are the coverage map (config), not the build.** They demonstrate ambition and the config-driven scaling story. Only the proof set below is deeply built.

### 6.2 Proof set (what is actually built and populated first)
Model **~8–10 real services** end-to-end, chosen to stress different shapes of the engine:
- **Certificates** — e.g. Income Certificate, Caste Certificate (simple eligibility, document-heavy).
- **Welfare schemes** — e.g. Post-Matric Scholarship, PM-KISAN, a pension scheme (complex eligibility, real matching logic, deadline-driven).
- **Identity** — e.g. PAN reprint, Passport (process-guidance heavy).
- **One cross-cutting intent bundle** — e.g. "my father died" → a multi-step process bundle (proves intent→process orchestration).

Each modeled as: `eligibility rules + required documents + process steps + form schema + corpus reference`.

### 6.3 Explicit non-goals
- No auto-submission to any government portal.
- No private/commercial financial products (loans marketplace, insurance comparison). The platform answers "how do I access what the *government* offers me," not "what's the best *private* product." The intent classifier must gracefully recognize and decline out-of-scope requests.
- No live scraping of 30+ portals as a runtime dependency. Corpus is curated from official sources as a controlled, occasional build.
- Not building all 25 domains. Catalogue stubs + roadmap only.

---

## 7. Feature modules (citizen-facing capabilities)

The platform delivers these nine capabilities. Each is a distinct feature (and mostly a distinct microservice). The AI assistant is **one** of them, not the whole product.

1. **AI Assistant** — plain-language Q&A grounded in official docs (RAG), plus the ability to *launch* a guided journey. Floats across every page, context-aware per page. The front door, not the product. Answers what the corpus can ground; honestly declines what it can't (see §7.5).
2. **Intent → Process translation** — free text ("my father died") mapped to the correct government process bundle, or recognized as out-of-scope. The signature GenAI feature.
3. **Scheme/Service Discovery** — surfaces services the citizen qualifies for, ranked by profile fit.
4. **Eligibility Engine** — deterministic rule evaluation against the citizen profile, with plain-language "why" for eligible / needs-check / not-eligible verdicts.
5. **Document Intelligence** — OCR + extraction from uploads; DigiLocker fetch for verified docs; validation (expiry, name mismatch, format). Two lanes (DigiLocker + manual upload).
6. **Checklist Generator** — per-service document checklist personalized to what the citizen already has vs. needs.
7. **Form-Fill Assistant** — pre-fills application forms from the citizen profile; citizen reviews and submits (assist-only).
8. **Secure Vault + Profile** — encrypted document store; a structured profile auto-built from uploaded/fetched documents, reused across every service ("enter once, reuse everywhere").
9. **Application Tracking + Notifications** — status timeline, cross-application blocking, deadline/renewal reminders (event-driven).

*Fast-follow:* **Grievance & Appeals** — draft RTI/complaints, appeal rejected applications.

### 7.5 Interaction model — two modes, one experience

There are two distinct *kinds* of interaction, and they are different systems under the hood. Build them as two backend capabilities; surface them as one coherent experience.

**Mode 1 — Q&A (stateless, informational).** The citizen asks a question, gets a grounded answer, done. No state, no journey. Powered by RAG over the curated corpus. Example: "What documents does the scholarship need?"

**Mode 2 — Guided (stateful, transactional).** The citizen is walked through a process: discover → eligibility → checklist → upload → form → track. This has **state** (current step, what's done, what's pending) and spans multiple screens over time. It is a workflow, not a chat turn. Owned by the Application Service.

**Backend:** model these separately — a stateless Q&A/RAG path (via the AI Orchestrator) and a stateful guided-journey path (via the Application Service). They genuinely are different systems.

**Frontend (the UX decision):** do **not** build "two chat sections." Instead:
- **One floating assistant** = primarily Q&A, but it can *launch* a guided journey ("I'll help you apply — let's start" → routes into the Apply flow). Available on every page, so a citizen can ask a question mid-journey ("what does this field mean?") while on a form.
- **Structured pages** (Apply, Track, Vault) = carry the multi-step stateful workflows visually (steps, checklists, forms, progress). A document-upload + checklist + form-fill journey is better as a structured page than a chat scroll.

Rationale: chat is strongest for questions and kicking things off; pages are strongest for multi-step stateful work. Use each where it is strong. This mirrors how a real Jan Seva Kendra operator behaves — answer the question, then "chalo, let's do it."

### 7.6 General conversation & retrieval-confidence gating (safety-critical)

The assistant must answer confidently what it can ground, and **honestly decline what it cannot** — it must never free-hallucinate in this high-stakes domain.

- **In-corpus questions (grounded):** answerable from the curated proof-set corpus (documents needed, eligibility, timelines, differences between services). RAG retrieves, LLM phrases. Confident, safe.
- **Out-of-corpus questions (no data):** open-ended government/legal questions with no curated grounding (e.g. property disputes, tax on ancestral land, eviction law). The assistant must **not** answer these from the LLM's own knowledge — it would hallucinate wrong rules/sections, which is dangerous and destroys trust.

**Mechanism — retrieval-confidence gating:** if retrieval returns nothing relevant above a similarity threshold, the assistant does **not** let the LLM free-answer. It falls back to a scoped, honest response: "I can help with [services I know]; for this you'll want [a lawyer / the official grievance channel / the department helpdesk]." This is the same boundary discipline as declining out-of-scope intents (e.g. private loans).

As the corpus grows (more services curated), the grounded circle expands and fewer questions fall out of scope — the assistant becomes more capable with **no code change**. Config-driven principle applied to conversation.

*This gating is a feature, not a limitation, and a strong interview point: "I gate on retrieval confidence to prevent ungrounded hallucination in a high-stakes domain."*

---

## 8. User stories

Written as `As a [role], I want [capability], so that [outcome].` Grouped by module. Acceptance criteria included where it clarifies behavior.

### 8.1 Onboarding & Profile
- As a citizen, I want to sign up and log in securely, so that my documents and applications are private to me.
  - *AC:* JWT-based auth; passwords hashed (BCrypt); one citizen can never access another's data (tenant isolation).
- As a citizen, I want to upload all my documents once, so that the system builds my profile and I never re-enter the same details.
  - *AC:* Upload triggers OCR + extraction; extracted fields (name, DOB, address, income, IDs) populate a structured profile; low-confidence fields flagged for my confirmation.
- As a citizen, I want to optionally fetch verified documents from DigiLocker, so that my identity/documents are authenticated from source without manual upload.
  - *AC:* OAuth2 consent flow; fetched structured data (name/DOB/address) auto-populates profile; no password ever handled by SahajSetu.
- As a citizen, I want to use the entire app in my own language, so that I can understand government processes without knowing English.
  - *AC:* UI labels, content, and AI answers all render in the selected language; switching language never changes any eligibility verdict or workflow state; adding a language requires no core-logic change.
- As a platform maintainer, I want language selection driven by a single resolver (user choice today, region-based auto-detection later), so that changing the language strategy never touches business logic.

### 8.2 Intent & Discovery
- As a citizen, I want to describe my problem in plain language, so that I don't need to know which department or website to use.
  - *AC:* Intent classifier maps free text to a service or process bundle; out-of-scope intents (e.g. private loan) are recognized and gracefully declined with guidance.
- As a citizen, I want to see which schemes and services I'm eligible for based on my profile, so that I stop missing benefits I didn't know existed.
  - *AC:* Discovery returns a ranked list with eligible / needs-check / not-eligible status.

### 8.3 Eligibility
- As a citizen, I want to know whether I'm eligible for a specific service and *why*, so that I can trust and act on the verdict.
  - *AC:* Deterministic rule evaluation over profile; plain-language explanation for every verdict including *why not* for ineligible services.

### 8.4 Documents & Vault
- As a citizen, I want the system to tell me exactly which documents a service needs and which I'm missing, so that my application isn't rejected for a missing document.
- As a citizen, I want the system to catch problems in my documents (expired, name mismatch), so that I fix them before applying.
  - *AC:* Cross-document field comparison detects mismatches (e.g. "Ramesh K" vs "Ramesh Kumar"); expiry detection flags stale documents.
- As a citizen, I want my documents stored securely and reused across applications, so that I upload each once.

### 8.5 Application & Forms
- As a citizen, I want the application form pre-filled from my profile, so that I only review rather than fill from scratch.
- As a citizen, I want to be guided step-by-step to the correct submission point (which office / official portal, online or offline), so that I know exactly where to go.
  - *AC:* The system prepares the completed form + checklist and directs to the official submission point; it does not auto-submit.

### 8.6 Tracking & Notifications
- As a citizen, I want to track the status of all my applications in one place, so that I know what's pending.
- As a citizen, I want reminders for deadlines and renewals, so that I don't miss them.
- As a citizen, I want to see when one application is blocked by another (e.g. scholarship needs an income certificate first), so that I know what to do next.
  - *AC:* Cross-application dependency surfaced; notifications fired via event-driven pipeline.

### 8.7 Assistant & Grievance
- As a citizen, I want to ask questions on any page and get answers grounded in official rules, so that I understand bureaucratic language.
  - *AC:* Q&A is stateless RAG over the corpus; answers are grounded, not free-generated.
- As a citizen, I want the assistant to start a guided application when I'm ready, so that I move from asking to doing without switching tools.
  - *AC:* Assistant can launch a guided journey that routes into the Apply flow (stateful workflow owned by the Application Service).
- As a citizen, I want the assistant to tell me honestly when something is outside what it can help with, so that I'm never misled by a confident wrong answer.
  - *AC:* Retrieval-confidence gating — if nothing relevant is retrieved above threshold, the assistant declines and points to the right official channel/human instead of hallucinating.
- As a citizen (fast-follow), I want help drafting an RTI or appealing a rejection, so that I have recourse when things go wrong.

### 8.8 Platform / operator (architecture-level stories)
- As a platform maintainer, I want to onboard a new government service by adding config + a corpus, so that no engine code changes are required.
- As a platform maintainer, I want to add a new external data source (e.g. a future government API) by writing one adapter, so that the engine is untouched.

---

## 9. Architecture overview

Four tiers: **Frontend → API Gateway → Microservices → AI layer + data stores.**

### 9.1 Tier 1 — Frontend (Angular SPA)
- Routes: `/` (dashboard), `/schemes` (discovery + eligibility), `/apply/:serviceId` (guided journey), `/vault` (documents + profile), `/track` (status), `/grievance` (fast-follow). Assistant is a persistent floating, context-aware widget on all routes.
- Holds no business logic; renders data, captures input; talks only to the gateway via REST.
- Stack: Angular, TypeScript, RxJS (async/status polling), a UI kit (Angular Material or Tailwind).

### 9.2 Tier 2 — Edge
- **API Gateway** (Spring Cloud Gateway): single entry point; routing; JWT validation; rate limiting; hides internal topology.
- **Config Server** (Spring Cloud Config): centralized configuration for all services.
- **Service Discovery** (Eureka or equivalent): services resolve each other by name, not hardcoded IPs.

### 9.3 Tier 3 — Microservices (bounded contexts)
Each owns one responsibility and its own data (one logical DB per service). Communicate via REST (sync) and Kafka (async events).

- **Identity & Profile Service** — auth (JWT), OAuth2 for DigiLocker, owns the citizen profile (structured data derived from documents). Source of "who is this citizen and what do we know."
- **Eligibility Service** — the config-driven rules engine. Given profile + service config, computes eligible/not/needs-info deterministically. Requests plain-language explanation from the AI orchestrator.
- **Document Service** — (a) vault (object storage in MinIO/S3, metadata in Postgres); (b) document intelligence: OCR + extraction (manual lane) and DigiLocker fetch (verified lane). Emits `document.processed` events.
- **Application Service** — application lifecycle: checklist generation, form pre-fill, status tracking, deadlines/renewals. Long-lived stateful entities; emits `application.status.changed` events.
- **Notification Service** — pure event consumer; sends reminders on status changes and approaching deadlines.
- **AI Orchestrator Service** — bridge to the AI layer for intent classification, eligibility explanation, checklist/form drafting, and **stateless assistant Q&A**. Calls RAG + LLM. Owns **retrieval-confidence gating** (declines ungrounded questions rather than hallucinating). Note: the *stateful* guided journey (Mode 2, §7.5) is owned by the Application Service, not here. (Candidate for a Python service if going polyglot; all others Java/Spring.)

### 9.4 Tier 4 — AI layer + data stores
- **RAG + LLM** — retrieve relevant official rules from the vector DB, feed to LLM with citizen context, produce grounded output.
- **Vector Database** (pgvector / Qdrant / Weaviate) — embedded rules corpus; semantic search over schemes.
- **PostgreSQL** — source of truth for structured data (profiles, applications, service configs); one logical DB per service.
- **Redis** — caches hot lookups (scheme rules, computed eligibility), rate-limit counters, token/session cache.
- **Object storage (MinIO/S3)** — the document vault (files); DB holds references/metadata.
- **DigiLocker** (external) — verified government documents via OAuth2 consent.

---

## 10. Key flows

### 10.1 Eligibility request (synchronous)
1. Citizen asks from Angular → API Gateway (validates JWT, routes).
2. Gateway → Eligibility Service.
3. Eligibility Service → Profile Service (service-to-service REST) to get the profile.
4. Eligibility Service checks Redis for cached service rules; on miss, loads config (and corpus reference).
5. Runs deterministic rules against the profile.
6. Requests a plain-language explanation from the AI Orchestrator (RAG + LLM, grounded in corpus).
7. Returns explained eligible-list + reasons to the citizen.

### 10.2 Document upload (asynchronous)
1. Citizen uploads a file → Document Service stores it in object storage, writes metadata to Postgres.
2. Document Service kicks off async OCR + extraction (background worker); responds immediately with "processing."
3. On completion, emits `document.processed` (Kafka).
4. Profile Service consumes it → updates the profile (low-confidence fields flagged for citizen confirmation).
5. Application Service may consume it → re-evaluates any blocked checklist.
6. Notification Service may notify the citizen that processing is done.

### 10.3 DigiLocker fetch
1. Citizen chooses "fetch from DigiLocker" → Identity Service initiates OAuth2 consent request; citizen authenticates/consents on DigiLocker's own page.
2. Redirect back → Identity/Document Service fetches verified documents + structured data.
3. Structured fields populate the profile (high trust, no OCR needed).

---

## 11. Distributed-systems / HLD concerns (must be designed, not hand-waved)

- **Sync vs async:** immediate-answer operations (eligibility) are synchronous REST; slow operations (OCR, ingestion, notifications) are asynchronous via Kafka.
- **Event-driven backbone (Kafka):** producers emit domain events (`document.processed`, `application.status.changed`); consumers react without the producer knowing who listens (decoupling → extensibility).
- **Retries & idempotency:** external calls (DigiLocker, OCR) are retried; event handlers must be idempotent so redelivery never double-creates applications or double-charges. Use idempotency keys / dedup.
- **Caching strategy (Redis):** cache hot, slow-changing data (service rules, computed eligibility). Define cache invalidation when a service's config changes.
- **File storage:** files in object storage; DB stores references + metadata only.
- **Search & scale:** matching a profile against many services is a search/ranking problem (vector similarity + structured filters). At large scale, shard the vector store and consider Elasticsearch for full-text.
- **Observability:** centralized logging (ELK/Loki), metrics (Prometheus + Grafana), distributed tracing (OpenTelemetry/Zipkin) to follow one request across services.

### 11.5 Multi-language architecture (i18n) — decoupled by design

Goal: the entire application can be presented in multiple languages so common people understand it, and the language mechanism can evolve (e.g. auto-switch by region) **without touching core logic.** There are three kinds of text, each with its own strategy:

1. **UI labels** (buttons, menus, headings, error messages) — static strings. Strategy: **translation resource files**, one per language (e.g. `en.json`, `hi.json`, `ta.json`), keyed (`t('button.apply')`). Adding a language = adding a file, no code change. Angular i18n / `ngx-translate` on the frontend.
2. **Content** (scheme names, document names, process step text, RAG corpus) — Strategy: **store multilingually** (translated fields per language, e.g. `name_en`/`name_hi`, or a parallel corpus per language). This is *data*, not logic. The rule expressions themselves (`income < 250000`) stay language-blind; only their labels are translated.
3. **AI output** (eligibility explanations, assistant answers) — Strategy: **LLM generates directly in the target language.** The AI Orchestrator receives the active language and instructs the model to respond in it. RAG retrieves grounding; the LLM phrases the answer in the requested language on the fly.

**Language Resolver (the single point of control):** one component decides the active language per request. Everything else *asks* the resolver rather than hardcoding. Today it reads the user's explicit choice; to add region-based auto-detection later, **change only the resolver** (e.g. region = Tamil Nadu → default Tamil) — the whole app follows, because every edge already consults it. The active language is passed as context (e.g. a header/locale in the request) to services that render text or call the AI; it is **never** an input to eligibility/rules/workflow.

**Hard rule:** core services are locale-agnostic. Language enters only at the UI-render edge and the AI-output edge. This is what makes i18n updatable without affecting business logic.

**MVP scope:** English + Hindi for UI and content; the assistant (AI output) may answer in additional languages on the fly via the LLM. More content-languages are a roadmap item (content translation is a curation cost that scales with services × languages).

---

## 12. Non-functional requirements

- **Security & privacy (first-class — this holds Aadhaar/PAN/income/bank data):**
  - Encryption at rest and in transit (files *and* extracted profile fields).
  - Strict access control + tenant isolation (Spring Security) — a citizen can never access another's vault.
  - Audit logging of every document access.
  - Data minimization + consent; compliance posture aligned to India's DPDP Act; citizen can delete their data.
- **Scalability:** stateless services behind the gateway, horizontally scalable; Kafka for load-absorbing async work.
- **Reliability:** retries, idempotency, graceful degradation when an external dependency (DigiLocker) is down.
- **Auditability of decisions:** eligibility verdicts are deterministic and explainable.

---

## 13. Data strategy (how the corpus and integrations are built)

Three tracks:

1. **Rules corpus (curated config).** For each proof-set service, source the official page/PDF (MyScheme.gov.in, scheme guideline documents, department pages), and model it into the config format: eligibility rules, required documents, process steps, form schema. An LLM may draft the structured config from the source page; a human verifies. This is a **bounded, one-time** curation of ~10 services — not endless scraping. Do the first one fully as a template; the rest follow it.
2. **DigiLocker (real API anchor).** Obtain sandbox/test access via API Setu or an aggregator (e.g. Setu/Sandbox). Implement the OAuth2 consent + document-fetch flow. Provides verified documents + structured identity data. This is the credibility anchor and partly replaces OCR for documents that live in DigiLocker.
3. **Sample documents (OCR lane testing).** Assemble public specimen documents / dummy-data samples to build and demo the OCR extraction path without handling real sensitive documents.

**Note:** DigiLocker provides documents/identity data only — **not** scheme rules, checklists, or forms. Those remain the curated corpus.

---

## 14. Technology stack (with usage intensity 0–10)

**Core (9–10, the spine):** Java (10), Spring Boot (10), PostgreSQL (10), REST (10), Microservices (10), config-driven design (10), Spring Security (9), JWT/OAuth2 (9), Spring Data JPA (9), Angular (9), TypeScript (9), Vector DB (9), RAG (10), LLM (9), embeddings (9), Docker (10), adapter/strategy pattern (9).

**Differentiators (7–8):** Kafka (8), Redis (8), MinIO/S3 (8), OCR (8), intent classification (8), prompt engineering/output parsing (8), API Gateway (8), async/background workers (8), caching strategy (8), CI/CD via GitHub Actions (8), Spring Cloud (gateway/config/discovery) (8), i18n / multi-language (8), Kubernetes (7), Prometheus+Grafana (7), centralized logging (7), cloud deployment (7), AI agents/agentic workflow (7), retries/idempotency (7), RxJS (7), LangChain/LlamaIndex if polyglot (7).

**Optional depth (5–6):** Elasticsearch (5), distributed tracing (6), rate limiting (6), MapStruct/validation (6), Angular Material/Tailwind (6).

**Rule:** Build the 9–10 spine deep and complete first, then layer 7–8 differentiators, then optional 5–6. Do not attempt 10/10 on all at once.

---

## 15. Phased roadmap (build order — do not build all at once)

### Phase 1 — Working spine (target first; ~6–8 weeks solo)
Goal: one complete citizen journey, end-to-end, fully understood.
- 3 services: **Identity & Profile**, **Eligibility**, **Document**.
- 1 real modeled service (e.g. Income Certificate or Post-Matric Scholarship).
- Basic RAG over that service's corpus; vector DB.
- DigiLocker sandbox integration (OAuth2) OR manual-upload + OCR lane (pick one to start).
- PostgreSQL, Redis (basic caching), object storage.
- Angular: dashboard + one journey (discover → eligibility → checklist → form → done).
- Docker Compose for local orchestration.
- Basic auth (JWT), basic logging.
**Exit criteria:** a citizen can log in, get an eligibility verdict with explanation for one real service, see a checklist, and produce a pre-filled form — all running locally in containers, and the builder can whiteboard every component from memory.

### Phase 2 — Distributed depth + more of the engine
- Add **Application** (full tracking) and **Notification** services.
- Introduce **Kafka** event backbone (`document.processed`, `application.status.changed`); async OCR pipeline; retries + idempotency.
- API Gateway + Config Server + Service Discovery.
- Both document lanes (DigiLocker + OCR).
- Expand to the full proof set (~10 services) via config.
- AI Orchestrator as a distinct service; intent classification.
- Redis caching strategy + invalidation.

### Phase 3 — Scale, ops, polish
- Kubernetes deployment; cloud (AWS/GCP/Azure).
- CI/CD pipelines (GitHub Actions).
- Observability: Prometheus + Grafana, centralized logging, distributed tracing.
- Search/ranking at scale (vector sharding, optional Elasticsearch).
- Grievance & appeals module.
- Catalogue stubs for remaining domains (demonstrate config-driven scaling).

---

## 16. Data model (indicative — refine per service)

- **Citizen** — id, auth credentials (hashed), contact, created_at.
- **Profile** — citizen_id, structured fields (name, dob, address, gender, income, state, category, education…), each field with source (document/DigiLocker/manual) + confidence + verified flag. Versioned.
- **Document** — id, citizen_id, type, storage_ref (object store), source (upload/digilocker), extracted_fields (JSON), status, expiry, confidence.
- **ServiceConfig** — service_id, domain, eligibility_rules (JSON: field/op/value), required_documents (list), process_steps (list), form_schema (JSON), corpus_ref. **This is data, not code.**
- **Application** — id, citizen_id, service_id, status, checklist_state, form_data, blocked_by (nullable app_id), deadlines, created_at, history.
- **Notification** — id, citizen_id, type, payload, sent_at, channel.

Conflict handling: when two documents disagree (e.g. addresses), apply a source-precedence policy (DigiLocker > verified-upload > manual) and surface conflicts for citizen confirmation.

---

## 17. Boundaries, risks, and how they're handled

- **No API for scheme rules** → curated corpus of ~10 services (bounded task); this is the product's value, not a blocker.
- **Can't auto-submit** → assist-only design; prepare + direct to official submission point.
- **Scope creep across 25 domains** → build engine deep on proof set; rest is config/roadmap.
- **DigiLocker production access gated to orgs** → use sandbox/aggregator for the MVP; demonstrates real integration.
- **OCR accuracy** → confidence scores + confirm-before-trust UX; DigiLocker lane avoids OCR where possible.
- **Sensitive PII** → encryption, tenant isolation, audit logs, DPDP-aligned consent/deletion.
- **Solo-dev overreach** → phased roadmap; Phase 1 is the only firm commitment; later phases add to a working system, not prerequisites for it working.

---

## 18. Glossary

- **Engine** — the reusable code that processes any government service by reading its config.
- **Config / ServiceConfig** — the data object defining a government service (rules, documents, steps, form, corpus). Adding a service = adding config.
- **Corpus** — the embedded official-rules text stored in the vector DB, used by RAG for grounded answers.
- **Adapter** — a class implementing a data-source interface (DigiLocker, manual upload, future gov API), swappable without engine changes.
- **Proof set** — the ~10 real services modeled fully to prove the engine generalizes.
- **Assist-only** — the platform prepares applications but never submits them to government systems.
- **Intent → Process** — mapping a citizen's plain-language problem to the correct government process bundle.
- **Q&A mode (Mode 1)** — stateless, grounded question-answering over the corpus via RAG.
- **Guided mode (Mode 2)** — stateful, multi-step workflow (discover → eligibility → checklist → form → track) owned by the Application Service.
- **Retrieval-confidence gating** — refusing to answer when retrieval finds no relevant grounding above a threshold, instead of letting the LLM hallucinate; the assistant declines honestly and points to the right channel.
- **Language Resolver** — the single component that decides the active language per request (user choice today, region-based later); all text-rendering edges consult it, so the language strategy can change without touching core logic.
- **Locale-agnostic** — core services (eligibility, rules, workflow) never receive or depend on language; language applies only at the UI-render and AI-output edges.

---

## 19. Definition of done (for the MVP / Phase 1)

- A citizen can register, authenticate, and have an isolated, private account.
- A citizen can build a profile from at least one document lane (upload+OCR or DigiLocker).
- For at least one real, curated government service, the citizen receives a deterministic eligibility verdict **with a grounded plain-language explanation.**
- The citizen sees a personalized document checklist and a pre-filled form for that service.
- All services run as containers locally; configuration is externalized.
- Adding a second service to the demo requires **only** new config + corpus, proving the config-driven principle.
- The builder can explain and whiteboard every component and defend each technology choice (this is a success criterion for the interview/resume goal, not just the software).
