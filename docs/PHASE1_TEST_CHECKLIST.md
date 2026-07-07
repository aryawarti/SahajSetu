# Phase 1 — Acceptance Test Checklist

Work through these in order and tick each box. When all pass, Phase 1 is done
(maps to spec §19 "Definition of done") and Phase 2 can start.

## A. Everything starts

- [ ] `docker compose up --build` finishes with no build errors
- [ ] `docker ps` shows 9 containers up: postgres, redis, minio, ollama, identity, eligibility, document, ai, frontend
- [ ] Models pulled once: `docker exec sahajsetu-ollama ollama pull llama3.2` and `... pull nomic-embed-text`, then `docker restart sahajsetu-ai`
- [ ] `docker logs sahajsetu-ai` shows: `Ingested corpus 'income-certificate' (N chunks)` and same for `post-matric-scholarship`
- [ ] `docker logs sahajsetu-eligibility` shows: `Loaded 2 government service config(s)`
- [ ] Health checks answer: http://localhost:8081/actuator/health, 8082, 8083, 8084 → `{"status":"UP"}`

## B. Auth & tenant isolation

- [ ] Register a new account at http://localhost:4200 → lands on dashboard
- [ ] Log out, log back in with the same credentials → works
- [ ] Wrong password → "Invalid email or password" (not a blank error)
- [ ] Register a SECOND account (different email) → its dashboard/vault is empty
      (proves citizen A's data is invisible to citizen B)

## C. Document lane (upload → OCR → profile)

- [ ] Vault: upload `infra/sample-documents/income-proof-specimen.txt` as type `income_proof`
- [ ] Status shows PROCESSING, flips to PROCESSED within a few seconds
- [ ] Home: profile now shows name, fatherName, dob, address, state, annualIncome, category — extracted automatically
- [ ] `annualIncome` row is orange (needsConfirmation — its confidence 0.75 is below the 0.8 trust threshold by design)
- [ ] Click Confirm on it (fix the value if OCR mangled it) → row turns normal, source shows 100% ✓
- [ ] MinIO console (http://localhost:9001, sahajsetu / sahajsetu-secret): bucket `sahajsetu-documents` contains the file under your citizen-id folder

## D. Eligibility engine (the core)

- [ ] Schemes page: Income Certificate shows **Eligible** (state + income are known)
- [ ] Post-Matric Scholarship: if profile has no `isStudent` → **More info needed** (NEEDS_INFO, not NOT_ELIGIBLE — the distinction matters)
- [ ] Home → add field `isStudent` = `true` → Schemes → scholarship becomes **Eligible** (income 1,80,000 < 2,50,000, category OBC)
- [ ] Change `annualIncome` to `300000` (confirm it) → scholarship flips to **Not eligible**, and the "Why?" panel shows exactly which rule FAILED with your actual value
      (wait ~60s or restart eligibility container if you see a stale verdict — Redis TTL cache)
- [ ] Set income back to `180000`

## E. Guided journey (checklist + form)

- [ ] Start application for Income Certificate
- [ ] AI explanation paragraph appears under the verdict, in plain language (first LLM call can take 30–60s on CPU)
- [ ] Checklist: `income_proof` = ✓ have; aadhaar, residence_proof, photo = ✗ missing
- [ ] Form: name/dob/address/state/income pre-filled with green "from your profile" tags; `purpose` empty (it has no profile mapping)
- [ ] Process steps + submission point shown, with the "we never submit for you" note

## F. Assistant (RAG + gating)

- [ ] Ask: "What documents do I need for an income certificate?" → grounded answer listing documents, green "grounded in official rules" note
- [ ] Ask: "How long is the income certificate valid?" → grounded answer (validity is in the corpus)
- [ ] Ask something OUT of corpus: "How do I get a driving licence?" → honest decline pointing to official channels, orange "no guessing" note — **this refusal is a feature; if it answers confidently, gating is broken**

## G. i18n

- [ ] Click हिंदी in the navbar → UI labels, scheme names, rule reasons, checklist items all switch to Hindi
- [ ] Eligibility verdicts are IDENTICAL in both languages (language never changes decisions)
- [ ] Ask the assistant a question while in Hindi → answer comes back in Hindi

## H. The config-driven proof (spec §19's key exit criterion)

- [ ] Copy `service-configs/income-certificate.json` → `caste-certificate.json`; change serviceId to `caste-certificate`, names/labels, corpusRef to `caste-certificate`
- [ ] Copy `corpus/income-certificate.md` → `caste-certificate.md`, roughly adapt the text
- [ ] `docker restart sahajsetu-eligibility sahajsetu-ai`
- [ ] The new service appears on Schemes with working verdict, checklist, form — **zero code changed**

## I. Engine unit tests

- [ ] `cd backend\eligibility-service` → `mvn test` → all RuleEvaluatorTest tests green
      (needs local JDK 17 + Maven; skip if not installed — Docker build already compiled it)

## J. Whiteboard test (interview readiness — spec §19)

Without looking at code, you can explain:
- [ ] The request path of one eligibility check (browser → eligibility → profile → rules → AI explain → back)
- [ ] Why eligibility is deterministic and what the LLM is/isn't allowed to do
- [ ] What happens on document upload, step by step, and why it's async
- [ ] What retrieval-confidence gating is and why it exists
- [ ] Why adding service #3 required no code (and where the litmus test is)
- [ ] How language is kept out of core logic (resolver + two edges)
