-- Runs once when the Postgres container is first created.
-- One logical database per service: services never share tables,
-- they talk via REST (Phase 1) / Kafka events (Phase 2).

CREATE DATABASE sahajsetu_identity;
CREATE DATABASE sahajsetu_eligibility;
CREATE DATABASE sahajsetu_document;
CREATE DATABASE sahajsetu_ai;
CREATE DATABASE sahajsetu_application;
CREATE DATABASE sahajsetu_notification;

-- The AI database needs pgvector for corpus embeddings (RAG).
\connect sahajsetu_ai
CREATE EXTENSION IF NOT EXISTS vector;
