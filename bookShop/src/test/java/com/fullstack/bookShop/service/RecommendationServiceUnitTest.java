package com.fullstack.bookShop.service;

import com.fullstack.bookShop.config.RecommendationProperties;
import com.fullstack.bookShop.dto.response.BookRecommendationResponse;
import com.fullstack.bookShop.dto.response.BookResponse;
import com.fullstack.bookShop.mapper.BookMapper;
import com.fullstack.bookShop.model.Book;
import com.fullstack.bookShop.model.Category;
import com.fullstack.bookShop.model.User;
import com.fullstack.bookShop.repository.BookRepository;
import com.fullstack.bookShop.repository.OrderDetailRepository;
import com.fullstack.bookShop.repository.UserRepository;
import com.fullstack.bookShop.service.impl.RecommendationServiceImpl;
import com.fullstack.bookShop.service.recommendation.RecommendationStrategy;
import com.fullstack.bookShop.service.recommendation.ScoredBook;
import com.fullstack.bookShop.util.cache.TtlCache;
import com.fullstack.bookShop.util.enums.RecommendationReason;
import com.fullstack.bookShop.util.enums.StatusEnum;
import com.fullstack.bookShop.util.message.MessageTranslator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RecommendationServiceUnitTest {

    @Mock
    private RecommendationStrategy contentStrategy;
    @Mock
    private RecommendationStrategy coPurchaseStrategy;
    @Mock
    private BookRepository bookRepository;
    @Mock
    private OrderDetailRepository orderDetailRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private BookMapper bookMapper;
    @Mock
    private TtlCache ttlCache;
    @Mock
    private MessageTranslator messageTranslator;

    private RecommendationProperties properties;
    private RecommendationServiceImpl service;

    @BeforeEach
    void setUp() {
        properties = new RecommendationProperties();
        properties.setDefaultLimit(5);
        properties.setMaxLimit(10);

        service = new RecommendationServiceImpl(
                List.of(contentStrategy, coPurchaseStrategy),
                bookRepository,
                orderDetailRepository,
                userRepository,
                bookMapper,
                ttlCache,
                messageTranslator,
                properties
        );

        when(ttlCache.getOrLoad(any(), any(Long.class), any())).thenAnswer(inv -> {
            java.util.function.Supplier<?> supplier = inv.getArgument(2);
            return supplier.get();
        });
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void forYou_combinesWeightedScores_excludesPurchasedAndZeroStock_andDeduplicates() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("user@test.com", null, List.of())
        );
        User user = new User();
        user.setId(1L);
        user.setEmail("user@test.com");

        when(userRepository.findByEmail("user@test.com")).thenReturn(Optional.of(user));
        when(orderDetailRepository.findPurchasedBookIdsByUserEmail("user@test.com", StatusEnum.CANCEL))
                .thenReturn(Set.of(10L));

        when(contentStrategy.getWeight()).thenReturn(0.6);
        when(coPurchaseStrategy.getWeight()).thenReturn(0.4);

        // Book 10 is purchased (should be excluded)
        // Book 20 is in both strategies (should be deduplicated & summed: 0.6*0.8 + 0.4*0.5 = 0.68)
        // Book 30 is out of stock (quantity = 0, should be excluded)
        // Book 40 is in coPurchase only (0.4*1.0 = 0.40)
        when(contentStrategy.recommend(any(), anyInt())).thenReturn(List.of(
                new ScoredBook(10L, 1.0, RecommendationReason.SAME_CATEGORY),
                new ScoredBook(20L, 0.8, RecommendationReason.SAME_AUTHOR),
                new ScoredBook(30L, 0.9, RecommendationReason.SAME_CATEGORY)
        ));
        when(coPurchaseStrategy.recommend(any(), anyInt())).thenReturn(List.of(
                new ScoredBook(20L, 0.5, RecommendationReason.BOUGHT_TOGETHER),
                new ScoredBook(40L, 1.0, RecommendationReason.BOUGHT_TOGETHER)
        ));

        Book b20 = book(20L, "Book 20", 5);
        Book b30 = book(30L, "Book 30", 0);
        Book b40 = book(40L, "Book 40", 3);
        when(bookRepository.findAllWithCategoryByIdIn(any())).thenReturn(List.of(b20, b30, b40));
        when(bookMapper.toResponse(b20, "Fiction")).thenReturn(BookResponse.builder().id(20L).name("Book 20").build());
        when(bookMapper.toResponse(b40, "Fiction")).thenReturn(BookResponse.builder().id(40L).name("Book 40").build());
        when(messageTranslator.toLocale(RecommendationReason.SAME_AUTHOR.getMessageKey())).thenReturn("Same author");
        when(messageTranslator.toLocale(RecommendationReason.BOUGHT_TOGETHER.getMessageKey())).thenReturn("Bought together");

        List<BookRecommendationResponse> result = service.getRecommendationsForUser(null);

        assertThat(result).hasSize(2);
        assertThat(result.get(0).getBook().getId()).isEqualTo(20L);
        assertThat(result.get(0).getScore()).isEqualTo(0.68);
        assertThat(result.get(0).getReasonCode()).isEqualTo(RecommendationReason.SAME_AUTHOR);
        assertThat(result.get(1).getBook().getId()).isEqualTo(40L);
        assertThat(result.get(1).getScore()).isEqualTo(0.4);
    }

    private Book book(Long id, String name, int quantity) {
        Category cat = new Category();
        cat.setId(1L);
        cat.setName("Fiction");

        Book b = new Book();
        b.setId(id);
        b.setName(name);
        b.setQuantity(quantity);
        b.setCategory(cat);
        return b;
    }
}
