package com.fullstack.bookShop.service.impl;

import com.fullstack.bookShop.dto.request.BookSearchRequest;
import com.fullstack.bookShop.dto.response.BookResponse;
import com.fullstack.bookShop.dto.response.chatbot.RetrievedBook;
import com.fullstack.bookShop.dto.response.cursor.CursorPageResponse;
import com.fullstack.bookShop.service.interfaces.BookRetriever;
import com.fullstack.bookShop.service.interfaces.BookSearchService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;

@Service
@RequiredArgsConstructor
@ConditionalOnProperty(
        name = "bookshop.chatbot.retriever",
        havingValue = "keyword"
)
public class KeywordBookRetriever implements BookRetriever {

    private final BookSearchService bookSearchService;

    @Override
    public List<RetrievedBook> retrieve(String query, int topK, double similarityThreshold) {
        if (query == null || query.isBlank()) {
            return Collections.emptyList();
        }
        BookSearchRequest req = new BookSearchRequest();
        req.setKeyword(query.trim());
        req.setSize(topK);

        CursorPageResponse<BookResponse> page = bookSearchService.search(req);
        if (page == null || page.items() == null || page.items().isEmpty()) {
            return Collections.emptyList();
        }

        return page.items().stream()
                .map(b -> RetrievedBook.builder()
                        .bookId(b.getId())
                        .name(b.getName())
                        .author(b.getAuthor())
                        .category(b.getCategory())
                        .introduceText(b.getIntroduceText())
                        .description(b.getDescription())
                        .reader(b.getReader())
                        .price(b.getPrice() != null ? b.getPrice().longValue() : null)
                        .quantity(b.getQuantity())
                        .averageStars(b.getAverageStars())
                        .build()
                )
                .toList();
    }
}
