

## Chatbot RAG (pgvector + Spring AI)

### Biến môi trường mới
- `SPRING_AI_OPENAI_EMBEDDING_API_KEY`: API key cho embedding (mặc định dùng `SPRING_AI_OPENAI_API_KEY`).
- `SPRING_AI_OPENAI_EMBEDDING_BASE_URL`: Base URL cho embedding (mặc định dùng `SPRING_AI_OPENAI_CHAT_BASE_URL`).
- `SPRING_AI_OPENAI_EMBEDDING_PATH`: Đường dẫn embeddings (mặc định `/v1beta/openai/embeddings`).
- `SPRING_AI_OPENAI_EMBEDDING_MODEL`: Model embedding (mặc định `text-embedding-004`).
- `SPRING_AI_PGVECTOR_DIMENSIONS`: Số chiều vector (768 cho Gemini `text-embedding-004`, 1536 cho OpenAI `text-embedding-3-small`).
- `CHATBOT_RETRIEVER`: `vector` (mặc định, dùng pgvector) hoặc `keyword` (dự phòng dùng `BookSearchService`).
- `CHATBOT_TOP_K`, `CHATBOT_SIMILARITY_THRESHOLD`, `CHATBOT_MAX_HISTORY`, `CHATBOT_MAX_MESSAGE_LENGTH`, `CHATBOT_RATE_LIMIT_REQUESTS`, `CHATBOT_RATE_LIMIT_WINDOW_SECONDS`.

### Migration & Reindex lần đầu
1. Chạy script `src/main/resources/db/migration/V7__pgvector_book_embeddings.sql` trên PostgreSQL (đã đổi image sang `pgvector/pgvector:pg16` trong `docker-compose.yml`).
2. Gọi endpoint admin `POST /api/v1/admin/chatbot/reindex` để index toàn bộ sách theo lô (`bookshop.import.chunk-size`).

### Lưu ý chi phí & độ trễ
- Mỗi lần user hỏi sẽ tốn 1 request embedding + 1 request chat completion (chỉ gửi top-k sách thay vì toàn bộ DB).
- Nếu provider không hỗ trợ embeddings hoặc cần giảm chi phí, đặt `CHATBOT_RETRIEVER=keyword`.
