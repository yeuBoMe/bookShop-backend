-- V7: Enable pgvector extension and create vector_store table for BookShop RAG chatbot.
-- Run manually against the PostgreSQL database (this project does not use Flyway).
-- Adjust vector(1536) if using an embedding model with different dimensions (e.g. 768 for Gemini text-embedding-004).

CREATE EXTENSION IF NOT EXISTS vector;
CREATE EXTENSION IF NOT EXISTS hstore;
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

CREATE TABLE IF NOT EXISTS vector_store (
    id uuid DEFAULT uuid_generate_v4() PRIMARY KEY,
    content text,
    metadata json,
    embedding vector(768)
);

CREATE INDEX IF NOT EXISTS vector_store_embedding_idx
    ON vector_store USING hnsw (embedding vector_cosine_ops);
