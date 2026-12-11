package com.fullstack.bookShop.service.impl;

import com.fullstack.bookShop.dto.response.chatbot.RetrievedBook;
import com.fullstack.bookShop.service.interfaces.BookRetriever;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.Filter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(
        name = "bookshop.chatbot.retriever",
        havingValue = "vector",
        matchIfMissing = true
)
public class VectorBookRetriever implements BookRetriever {

    private final VectorStore vectorStore;

    @Override
    public List<RetrievedBook> retrieve(String query, int topK, double similarityThreshold) {
        return retrieve(query, topK, similarityThreshold, null);
    }

    @Override
    public List<RetrievedBook> retrieve(String query, int topK, double similarityThreshold, Filter.Expression filterExpression) {
        if (query == null || query.isBlank()) {
            return Collections.emptyList();
        }
        SearchRequest.Builder builder = SearchRequest.builder()
                .query(query)
                .topK(topK)
                .similarityThreshold(similarityThreshold);

        if (filterExpression != null) {
            builder.filterExpression(filterExpression);
        }

        List<Document> docs = vectorStore.similaritySearch(builder.build());
        if (docs == null || docs.isEmpty()) {
            return Collections.emptyList();
        }

        return docs.stream()
                .map(this::toRetrievedBook)
                .filter(b -> b.getBookId() != null)
                .toList();
    }

    private RetrievedBook toRetrievedBook(Document doc) {
        Map<String, Object> meta = doc.getMetadata();
        return RetrievedBook.builder()
                .bookId(toLong(meta.get("bookId")))
                .name(toString(meta.get("name")))
                .author(toString(meta.get("author")))
                .category(toString(meta.get("category")))
                .introduceText(doc.getText())
                .price(toLong(meta.get("price")))
                .quantity(toInt(meta.get("quantity")))
                .averageStars(toDouble(meta.get("averageStars")))
                .build();
    }

    private Long toLong(Object val) {
        if (val instanceof Number n) return n.longValue();
        if (val instanceof String s) {
            try { return Long.parseLong(s); } catch (NumberFormatException ignored) {}
        }
        return null;
    }

    private Integer toInt(Object val) {
        if (val instanceof Number n) return n.intValue();
        if (val instanceof String s) {
            try { return Integer.parseInt(s); } catch (NumberFormatException ignored) {}
        }
        return null;
    }

    private Double toDouble(Object val) {
        if (val instanceof Number n) return n.doubleValue();
        if (val instanceof String s) {
            try { return Double.parseDouble(s); } catch (NumberFormatException ignored) {}
        }
        return null;
    }

    private String toString(Object val) {
        return val != null ? val.toString() : null;
    }
}
