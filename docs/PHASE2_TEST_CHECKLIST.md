# Phase 2 — Acceptance Test Checklist

Prerequisite: the Phase 1 checklist passes. Run `docker compose up -d --build`
(new containers: kafka, application-service :8085, notification-service :8086).

## A. Everything starts

- [ ] `docker ps` shows 12 containers (9 old + kafka + application + notification)
- [ ] http://localhost:8085/actuator/health and :8086/... → `{"status":"UP"}`
- [ ] `docker logs sahajsetu-application` shows `Loaded 2 service config(s)`

## B. Event backbone (Kafka replaces the REST push)

- [ ] Upload a document in My Documents (e.g. the income-proof specimen)
- [ ] `docker logs sahajsetu-document` shows `Published document.processed`
- [ ] `docker logs sahajsetu-identity` shows `Merged N extracted field(s) ... (event <id>)`
- [ ] Profile on Home updated — same behavior as before, now via the event bus
- [ ] Track page → Notifications shows "Your document 'income_proof' was processed…"
- [ ] Idempotency: `docker restart sahajsetu-identity` → logs show `Skipping already-processed event` (not duplicate merges)

## C. Application lifecycle + blocked-by (the mockup features)

- [ ] Schemes → Post-Matric Scholarship → Start application → application appears on Track as **Preparing**
- [ ] Its checklist shows income_certificate missing with a **blocked banner: "needs Income Certificate"** and a "Get it first →" link (driven by `issuesDocumentType` config, not code)
- [ ] Follow the link → start Income Certificate application too
- [ ] Upload the missing docs for Income Certificate (aadhaar, income_proof, residence_proof, photo — sample .txt files are fine, declare the right type)
- [ ] Within seconds of the LAST upload, Income Certificate **auto-promotes to "Ready to submit"** on Track — no refresh-loop, that's the document.processed event re-checking the checklist
- [ ] Notifications show the status change
- [ ] Click "I submitted it at the official portal" → status Submitted → "Department accepted it" → Under review → "It was issued" → Completed; the stepper and Timeline reflect every step
- [ ] Home → "In progress" widget lists your applications with live statuses

## D. Deadlines

- [ ] Scholarship config has deadline 2026-08-31; if within 7 days of it (or temporarily edit the JSON to a near date + `docker restart sahajsetu-application`), about a minute after startup a **deadline reminder** notification appears
- [ ] Reminder does NOT duplicate on further restarts the same day (deterministic event id)

## E. Intent bar (Home)

- [ ] Type "I need a scholarship for my studies" → reply confirms understanding → auto-routes to the scholarship Apply page
- [ ] Type "मुझे आय प्रमाण पत्र चाहिए" → routes to Income Certificate
- [ ] Type "What documents do I need for an income certificate?" → classified as QUESTION → assistant opens with a grounded answer
- [ ] Type "I want a personal loan" → OUT_OF_SCOPE, polite decline naming where to go instead
- [ ] Add a third service config + corpus, restart eligibility + ai → the intent bar can route to it (catalog refresh ≤5 min or restart) — **no code change**

## F. UI revamp sanity

- [ ] Dark CitizenOS shell: left sidebar (Home/Schemes/My Documents/Track), saffron accents
- [ ] Schemes shows profile chips ("Rajasthan · ₹180000 · OBC · Student")
- [ ] Apply page shows the journey stepper and checklist counter ("3 of 4 ready")
- [ ] Everything still works in Hindi (notifications arrive bilingual)

## G. DigiLocker verified lane (simulator)

- [ ] My Documents shows the DigiLocker card → Connect → consent modal lists 4 documents
- [ ] Allow & fetch → documents appear instantly with the green "DigiLocker ✓" badge (no OCR, no PROCESSING state)
- [ ] Home profile: fetched fields (name, dob, address, state, category…) show source DIGILOCKER · 100% · ✓ — verified WITHOUT citizen confirmation (issuer trust)
- [ ] Trust precedence: a later manual upload does NOT overwrite a DigiLocker-verified field (DIGILOCKER > DOCUMENT > MANUAL)
- [ ] Fetching caste_certificate + marksheet advances the scholarship checklist / can unblock it (events flow through the same pipeline as uploads)

## H. Voice + chatbot

- [ ] Chrome/Edge: mic button on Home intent bar — speak "मुझे छात्रवृत्ति चाहिए" (in Hindi mode) → routed to the scholarship
- [ ] Mic on the assistant works in both languages; mic pulses red while listening
- [ ] Assistant shows welcome message + 3 suggested questions; clicking one asks it
- [ ] Typing indicator (animated dots) while the model thinks; friendly error if the AI engine is down
- [ ] Language toggle now reloads the app — scheme names, checklists, reasons, notifications ALL switch language consistently

## I. Interview whiteboard additions

Explain without looking:
- [ ] Why at-least-once delivery forces idempotent consumers, and the two dedup styles used (ledger table in identity; unique eventId column in notification; naturally-idempotent recheck in application)
- [ ] Why the citizen reports SUBMITTED manually (assist-only — we never touch the government portal)
- [ ] How blocked-by is data, not code (`issuesDocumentType` in config)
- [ ] What Spring AI's structured output does in `/ai/intent` and why the serviceId is still validated against the catalog afterwards
