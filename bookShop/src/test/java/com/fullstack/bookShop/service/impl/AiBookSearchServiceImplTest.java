package com.fullstack.bookShop.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fullstack.bookShop.dto.request.AiBookSearchRequest;
import com.fullstack.bookShop.dto.response.AiBookSearchResponse;
import com.fullstack.bookShop.dto.response.BookRecommendationResponse;
import com.fullstack.bookShop.dto.response.BookResponse;
import com.fullstack.bookShop.dto.response.chatbot.RetrievedBook;
import com.fullstack.bookShop.mapper.BookMapper;
import com.fullstack.bookShop.model.Book;
import com.fullstack.bookShop.repository.BookRepository;
import com.fullstack.bookShop.service.RecommendationService;
import com.fullstack.bookShop.service.interfaces.BookRetriever;
import com.fullstack.bookShop.util.constant.action.ActionConstant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Answers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.vectorstore.filter.Filter;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AiBookSearchServiceImplTest {

    @Mock
    private ChatClient.Builder chatClientBuilder;

    @Mock(answer = Answers.RETURNS_DEEP_STUBS)
    private ChatClient chatClient;

    @Mock
    private BookRetriever bookRetriever;

    @Mock
    private BookRepository bookRepository;

    @Mock
    private BookMapper bookMapper;

    @Mock
    private RecommendationService recommendationService;

    private AiBookSearchServiceImpl service;

    @BeforeEach
    void setUp() {
        when(chatClientBuilder.build()).thenReturn(chatClient);
        service = new AiBookSearchServiceImpl(
                chatClientBuilder,
                bookRetriever,
                bookRepository,
                bookMapper,
                recommendationService,
                new ObjectMapper()
        );
        ReflectionTestUtils.setField(service, "similarityThreshold", 0.45);
    }

    @Test
    void search_extractsFiltersAppliesOverridesAndReturnsSimilarBooks() {
        when(chatClient.prompt().user(any(String.class)).call().content())
                .thenReturn("""
                        ```json
                        {
                          "semanticQuery": "lập trình",
                          "category": "Công nghệ",
                          "author": null,
                          "minPrice": null,
                          "maxPrice": 200000,
                          "minStars": 4.0
                        }
                        ```
                        """);

        RetrievedBook retrieved = RetrievedBook.builder()
                .bookId(10L)
                .name("Clean Code")
                .build();
        when(bookRetriever.retrieve(eq("lập trình"), eq(10), eq(0.45), any(Filter.Expression.class)))
                .thenReturn(List.of(retrieved));

        Book book = new Book();
        book.setId(10L);
        book.setName("Clean Code");
        book.setPrice(180000.0);
        when(bookRepository.findAllById(List.of(10L))).thenReturn(List.of(book));

        BookResponse bookResponse = BookResponse.builder().id(10L).name("Clean Code").build();
        when(bookMapper.toResponse(book, ActionConstant.BOOK_GET)).thenReturn(bookResponse);

        BookRecommendationResponse sim = BookRecommendationResponse.builder()
                .book(BookResponse.builder().id(11L).name("Refactoring").build())
                .build();
        when(recommendationService.getSimilarBooks(10L, 5)).thenReturn(List.of(sim));

        AiBookSearchRequest request = AiBookSearchRequest.builder()
                .query("tìm sách lập trình giá dưới 200k đánh giá từ 4 sao")
                .maxPrice(190000L) // explicit override
                .build();

        AiBookSearchResponse response = service.search(request);

        assertThat(response.getBooks()).hasSize(1);
        assertThat(response.getBooks().get(0).getId()).isEqualTo(10L);
        assertThat(response.getDetectedFilters().getSemanticQuery()).isEqualTo("lập trình");
        assertThat(response.getDetectedFilters().getCategory()).isEqualTo("Công nghệ");
        assertThat(response.getDetectedFilters().getMaxPrice()).isEqualTo(190000L);
        assertThat(response.getDetectedFilters().getMinStars()).isEqualTo(4.0);
        assertThat(response.getSimilarBooks()).hasSize(1);
    }

    @Test
    void search_fallsBackGracefullyWhenLlmReturnsInvalidJson() {
        when(chatClient.prompt().user(any(String.class)).call().content())
                .thenReturn("not valid json");
        when(bookRetriever.retrieve(eq("sách hay"), eq(10), eq(0.45), any(Filter.Expression.class)))
                .thenReturn(List.of());
        when(bookRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenReturn(Page.empty());

        AiBookSearchResponse response = service.search(AiBookSearchRequest.builder().query("sách hay").build());

        assertThat(response.getBooks()).isEmpty();
        assertThat(response.getDetectedFilters().getSemanticQuery()).isEqualTo("sách hay");
    }
}
