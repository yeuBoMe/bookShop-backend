package com.fullstack.bookShop.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fullstack.bookShop.dto.request.AiBookSearchRequest;
import com.fullstack.bookShop.dto.response.AiBookSearchResponse;
import com.fullstack.bookShop.dto.response.AiBookSearchResponse.ExtractedSearchFilters;
import com.fullstack.bookShop.dto.response.BookRecommendationResponse;
import com.fullstack.bookShop.dto.response.BookResponse;
import com.fullstack.bookShop.dto.response.chatbot.RetrievedBook;
import com.fullstack.bookShop.mapper.BookMapper;
import com.fullstack.bookShop.model.Book;
import com.fullstack.bookShop.repository.BookRepository;
import com.fullstack.bookShop.service.RecommendationService;
import com.fullstack.bookShop.service.interfaces.AiBookSearchService;
import com.fullstack.bookShop.service.interfaces.BookRetriever;
import com.fullstack.bookShop.specification.BookSpecification;
import com.fullstack.bookShop.util.constant.action.ActionConstant;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.vectorstore.filter.Filter;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
public class AiBookSearchServiceImpl implements AiBookSearchService {

    private static final int DEFAULT_LIMIT = 10;

    private static final int DEFAULT_SIMILAR_LIMIT = 5;

    private final ChatClient chatClient;

    private final BookRetriever bookRetriever;

    private final BookRepository bookRepository;

    private final BookMapper bookMapper;

    private final RecommendationService recommendationService;

    private final ObjectMapper objectMapper;

    @Value("${bookshop.chatbot.similarity-threshold:0.45}")
    private double similarityThreshold;

    public AiBookSearchServiceImpl(
            ChatClient.Builder chatClientBuilder,
            BookRetriever bookRetriever,
            BookRepository bookRepository,
            BookMapper bookMapper,
            RecommendationService recommendationService,
            ObjectMapper objectMapper
    ) {
        this.chatClient = chatClientBuilder.build();
        this.bookRetriever = bookRetriever;
        this.bookRepository = bookRepository;
        this.bookMapper = bookMapper;
        this.recommendationService = recommendationService;
        this.objectMapper = objectMapper;
    }

    @Override
    public AiBookSearchResponse search(AiBookSearchRequest request) {
        int limit = request.getLimit() != null
                ? request.getLimit()
                : DEFAULT_LIMIT;

        ExtractedSearchFilters extracted = extractFiltersFromQuery(request.getQuery());
        ExtractedSearchFilters merged = mergeWithExplicitOverrides(extracted, request);

        String effectiveQuery = (merged.getSemanticQuery() != null && !merged.getSemanticQuery().isBlank())
                ? merged.getSemanticQuery()
                : request.getQuery();

        Filter.Expression filterExpression = buildFilterExpression(merged);

        List<RetrievedBook> retrieved = bookRetriever.retrieve(
                effectiveQuery,
                limit,
                similarityThreshold,
                filterExpression
        );
        boolean usedUnfilteredFallback = false;
        if (retrieved == null || retrieved.isEmpty()) {
            // Fallback: VectorStore metadata (e.g., averageStars, quantity, price) may be stale.
            // Retrieve by vector similarity without metadata filter and filter against fresh DB entities.
            retrieved = bookRetriever.retrieve(effectiveQuery, limit * 2, similarityThreshold, null);
            usedUnfilteredFallback = true;
        }

        List<BookResponse> books = new ArrayList<>();
        if (retrieved != null && !retrieved.isEmpty()) {
            List<Long> ids = retrieved.stream()
                    .map(RetrievedBook::getBookId)
                    .filter(Objects::nonNull)
                    .distinct()
                    .toList();

            Map<Long, Book> freshMap = bookRepository.findAllById(ids)
                    .stream()
                    .collect(Collectors.toMap(Book::getId, Function.identity()));

            for (Long id : ids) {
                Book book = freshMap.get(id);
                if (book != null && (!usedUnfilteredFallback || matchesFilters(book, merged))) {
                    books.add(bookMapper.toResponse(book, ActionConstant.BOOK_GET));
                    if (books.size() >= limit) {
                        break;
                    }
                }
            }
        }

        if (books.isEmpty()) {
            // Final DB fallback when VectorStore is empty or similarity threshold returns nothing
            Specification<Book> spec = BookSpecification.hasKeyword(effectiveQuery)
                    .and(BookSpecification.hasCategoryName(merged.getCategory()))
                    .and(BookSpecification.priceFrom(merged.getMinPrice() != null ? merged.getMinPrice().doubleValue() : null))
                    .and(BookSpecification.priceTo(merged.getMaxPrice() != null ? merged.getMaxPrice().doubleValue() : null))
                    .and(BookSpecification.hasMinAverageRating(merged.getMinStars()));

            List<Book> dbBooks = bookRepository.findAll(spec, PageRequest.of(0, limit * 2)).getContent();
            for (Book book : dbBooks) {
                if (matchesFilters(book, merged)) {
                    books.add(bookMapper.toResponse(book, ActionConstant.BOOK_GET));
                    if (books.size() >= limit) {
                        break;
                    }
                }
            }
        }

        List<BookRecommendationResponse> similarBooks = Collections.emptyList();
        if (!books.isEmpty()) {
            try {
                similarBooks = recommendationService.getSimilarBooks(books.get(0).getId(), DEFAULT_SIMILAR_LIMIT);
            } catch (Exception e) {
                log.warn("Failed to fetch similar books for bookId={}: {}", books.get(0).getId(), e.getMessage());
            }
        }

        return AiBookSearchResponse.builder()
                .books(books)
                .detectedFilters(merged)
                .similarBooks(similarBooks != null ? similarBooks : Collections.emptyList())
                .build();
    }

    ExtractedSearchFilters extractFiltersFromQuery(String query) {
        String promptText = """
                Extract structured book search filters from the user's natural language query.
                Return ONLY a valid JSON object with these fields (use null if not mentioned):
                {
                  "semanticQuery": "core topic or keywords for vector search (without price/rating constraints)",
                  "category": "book category name if explicitly mentioned, else null",
                  "author": "author name if explicitly mentioned, else null",
                  "minPrice": number in VND or null (e.g. 100k = 100000),
                  "maxPrice": number in VND or null (e.g. "duoi 200k" = 200000),
                  "minStars": number between 0 and 5 or null (e.g. "tu 4 sao" = 4.0)
                }
                User query: "%s"
                """.formatted(query.replace("\"", "\\\""));

        try {
            String raw = chatClient.prompt()
                    .user(promptText)
                    .call()
                    .content();

            if (raw != null && !raw.isBlank()) {
                String cleaned = stripJsonFences(raw);
                ExtractedSearchFilters parsed = objectMapper.readValue(cleaned, ExtractedSearchFilters.class);
                if (parsed.getSemanticQuery() == null || parsed.getSemanticQuery().isBlank()) {
                    parsed.setSemanticQuery(query);
                }
                return parsed;
            }
        } catch (Exception e) {
            log.warn("LLM filter extraction failed for query='{}', falling back to raw query: {}", query, e.getMessage());
        }

        return ExtractedSearchFilters.builder()
                .semanticQuery(query)
                .build();
    }

    private ExtractedSearchFilters mergeWithExplicitOverrides(
            ExtractedSearchFilters extracted,
            AiBookSearchRequest request
    ) {
        return ExtractedSearchFilters.builder()
                .semanticQuery(extracted.getSemanticQuery())
                .category(hasText(request.getCategory()) ? request.getCategory().trim() : extracted.getCategory())
                .author(hasText(request.getAuthor()) ? request.getAuthor().trim() : extracted.getAuthor())
                .minPrice(request.getMinPrice() != null ? request.getMinPrice() : extracted.getMinPrice())
                .maxPrice(request.getMaxPrice() != null ? request.getMaxPrice() : extracted.getMaxPrice())
                .minStars(request.getMinStars() != null ? request.getMinStars() : extracted.getMinStars())
                .build();
    }

    Filter.Expression buildFilterExpression(ExtractedSearchFilters filters) {
        FilterExpressionBuilder b = new FilterExpressionBuilder();
        FilterExpressionBuilder.Op expr = b.gt("quantity", 0);

        if (hasText(filters.getCategory())) {
            expr = b.and(expr, b.eq("category", filters.getCategory()));
        }
        if (hasText(filters.getAuthor())) {
            expr = b.and(expr, b.eq("author", filters.getAuthor()));
        }
        if (filters.getMinPrice() != null) {
            expr = b.and(expr, b.gte("price", filters.getMinPrice()));
        }
        if (filters.getMaxPrice() != null) {
            expr = b.and(expr, b.lte("price", filters.getMaxPrice()));
        }
        if (filters.getMinStars() != null) {
            expr = b.and(expr, b.gte("averageStars", filters.getMinStars()));
        }

        return expr.build();
    }

    private String stripJsonFences(String raw) {
        String trimmed = raw.trim();
        if (trimmed.startsWith("```")) {
            int firstNewline = trimmed.indexOf('\n');
            if (firstNewline > 0) {
                trimmed = trimmed.substring(firstNewline + 1);
            }
            if (trimmed.endsWith("```")) {
                trimmed = trimmed.substring(0, trimmed.length() - 3);
            }
        }
        return trimmed.trim();
    }

    private boolean hasText(String s) {
        return s != null && !s.isBlank();
    }

    private boolean matchesFilters(Book book, ExtractedSearchFilters filters) {
        if (book.getQuantity() == null || book.getQuantity() <= 0) {
            return false;
        }
        if (hasText(filters.getCategory())) {
            String bookCat = book.getCategory() != null ? book.getCategory().getName() : "";
            if (!bookCat.toLowerCase().contains(filters.getCategory().toLowerCase())) {
                return false;
            }
        }
        if (hasText(filters.getAuthor())) {
            String bookAuthor = book.getAuthor() != null ? book.getAuthor() : "";
            if (!bookAuthor.toLowerCase().contains(filters.getAuthor().toLowerCase())) {
                return false;
            }
        }
        if (filters.getMinPrice() != null && (book.getPrice() == null || book.getPrice().longValue() < filters.getMinPrice())) {
            return false;
        }
        if (filters.getMaxPrice() != null && (book.getPrice() == null || book.getPrice().longValue() > filters.getMaxPrice())) {
            return false;
        }
        if (filters.getMinStars() != null && (book.getAverageStars() == null || book.getAverageStars() < filters.getMinStars())) {
            return false;
        }
        return true;
    }
}
