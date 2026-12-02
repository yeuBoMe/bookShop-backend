package com.fullstack.bookShop.service.impl;

import com.fullstack.bookShop.model.Book;
import com.fullstack.bookShop.repository.BookRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class BookIndexingService {

    private final ObjectProvider<VectorStore> vectorStoreProvider;

    private final BookRepository bookRepository;

    @Value("${bookshop.import.chunk-size:100}")
    private int chunkSize;

    public int reindexAll() {
        VectorStore vectorStore = vectorStoreProvider.getIfAvailable();
        if (vectorStore == null) {
            log.warn("VectorStore is not available; skipping reindexAll");
            return 0;
        }

        int page = 0;
        int totalIndexed = 0;
        Page<Book> bookPage;
        do {
            bookPage = bookRepository.findAll(PageRequest.of(page, chunkSize));
            if (!bookPage.isEmpty()) {
                List<Document> docs = bookPage.getContent()
                        .stream()
                        .map(this::toDocument)
                        .toList();

                vectorStore.add(docs);
                totalIndexed += docs.size();
            }
            page++;
        } while (bookPage.hasNext());

        log.info("Reindexed {} books into vector store", totalIndexed);
        return totalIndexed;
    }

    public void indexBook(Book book) {
        if (book == null || book.getId() == null) return;
        try {
            VectorStore vectorStore = vectorStoreProvider.getIfAvailable();
            if (vectorStore == null) return;
            vectorStore.add(List.of(toDocument(book)));
        } catch (Exception e) {
            log.warn("Failed to index bookId={}: {}", book.getId(), e.getMessage());
        }
    }

    public void indexBooks(List<Book> books) {
        if (books == null || books.isEmpty()) return;
        try {
            VectorStore vectorStore = vectorStoreProvider.getIfAvailable();
            if (vectorStore == null) return;

            List<Document> docs = books.stream()
                    .filter(b -> b != null && b.getId() != null)
                    .map(this::toDocument)
                    .toList();

            if (!docs.isEmpty()) {
                vectorStore.add(docs);
            }
        } catch (Exception e) {
            log.warn("Failed to index batch of {} books: {}", books.size(), e.getMessage());
        }
    }

    public void deleteBook(Long bookId) {
        if (bookId == null) return;
        try {
            VectorStore vectorStore = vectorStoreProvider.getIfAvailable();
            if (vectorStore == null) return;
            vectorStore.delete(List.of(documentId(bookId)));
        } catch (Exception e) {
            log.warn("Failed to delete bookId={} from vector store: {}", bookId, e.getMessage());
        }
    }

    private Document toDocument(Book book) {
        String categoryName = book.getCategory() != null
                ? book.getCategory().getName()
                : "";
        Long categoryId = book.getCategory() != null
                ? book.getCategory().getId()
                : null;

        String content = """
                Name: %s
                Author: %s
                Category: %s
                Introduce: %s
                Description: %s
                Reader: %s
                """.formatted(
                nullToEmpty(book.getName()),
                nullToEmpty(book.getAuthor()),
                nullToEmpty(categoryName),
                nullToEmpty(book.getIntroduceText()),
                nullToEmpty(book.getDescription()),
                nullToEmpty(book.getReader())
        );

        Map<String, Object> metadata = new HashMap<>();
        metadata.put("bookId", book.getId());
        if (categoryId != null) metadata.put("categoryId", categoryId);
        if (book.getPrice() != null) metadata.put("price", book.getPrice().longValue());
        if (book.getQuantity() != null) metadata.put("quantity", book.getQuantity());
        if (book.getAverageStars() != null) metadata.put("averageStars", book.getAverageStars());
        metadata.put("name", nullToEmpty(book.getName()));
        metadata.put("author", nullToEmpty(book.getAuthor()));
        metadata.put("category", nullToEmpty(categoryName));

        return new Document(documentId(book.getId()), content, metadata);
    }

    private String documentId(Long bookId) {
        return UUID.nameUUIDFromBytes(("book-" + bookId)
                .getBytes(StandardCharsets.UTF_8))
                .toString();
    }

    private String nullToEmpty(String s) {
        return s != null ? s : "";
    }
}
