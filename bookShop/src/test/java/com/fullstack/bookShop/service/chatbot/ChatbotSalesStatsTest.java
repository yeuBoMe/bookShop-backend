package com.fullstack.bookShop.service.chatbot;

import com.fullstack.bookShop.dto.request.ChatbotRequest;
import com.fullstack.bookShop.dto.response.chatbot.ChatbotResponse;
import com.fullstack.bookShop.model.Book;
import com.fullstack.bookShop.repository.BookRepository;
import com.fullstack.bookShop.service.BookSalesStatsService;
import com.fullstack.bookShop.service.impl.ChatbotServiceImpl;
import com.fullstack.bookShop.service.interfaces.BookRetriever;
import com.fullstack.bookShop.util.cache.TtlCache;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Answers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ChatbotSalesStatsTest {

    @Mock(answer = Answers.RETURNS_DEEP_STUBS)
    private ChatClient.Builder chatClientBuilder;
    @Mock(answer = Answers.RETURNS_DEEP_STUBS)
    private ChatClient chatClient;
    @Mock
    private BookRetriever bookRetriever;
    @Mock
    private BookRepository bookRepository;
    @Mock
    private TtlCache ttlCache;
    @Mock
    private BookSalesStatsService bookSalesStatsService;

    private ChatbotIntentDetector intentDetector;
    private ChatbotServiceImpl chatbotService;

    @BeforeEach
    void setUp() {
        intentDetector = new ChatbotIntentDetector();
        when(chatClientBuilder.build()).thenReturn(chatClient);
        chatbotService = new ChatbotServiceImpl(
                chatClientBuilder,
                bookRetriever,
                bookRepository,
                ttlCache,
                intentDetector,
                bookSalesStatsService,
                org.mockito.Mockito.mock(com.fullstack.bookShop.service.RecommendationService.class)
        );
        ReflectionTestUtils.setField(chatbotService, "topK", 5);
        ReflectionTestUtils.setField(chatbotService, "similarityThreshold", 0.5);
        ReflectionTestUtils.setField(chatbotService, "maxHistory", 6);
        ReflectionTestUtils.setField(chatbotService, "maxMessageLength", 500);
        ReflectionTestUtils.setField(chatbotService, "rateLimitRequests", 20);
        ReflectionTestUtils.setField(chatbotService, "rateLimitWindowSeconds", 60L);
        ReflectionTestUtils.setField(chatbotService, "persona", "You are BookShop AI.");
        org.mockito.Mockito.lenient().when(ttlCache.getOrLoad(any(), any(Long.class), any()))
                .thenReturn(new java.util.concurrent.atomic.AtomicInteger(0));
    }

    @Test
    void intentDetector_detectsBestSellingTopNAndTimeRange() {
        var r1 = intentDetector.detect("Sách nào bán chạy nhất hiện nay?");
        assertThat(r1.intent()).isEqualTo(ChatbotIntent.BEST_SELLING_BOOKS);
        assertThat(r1.limit()).isEqualTo(5);
        assertThat(r1.fromDate()).isNull();

        var r2 = intentDetector.detect("Top 3 cuốn sách được mua nhiều nhất là gì?");
        assertThat(r2.intent()).isEqualTo(ChatbotIntent.BEST_SELLING_BOOKS);
        assertThat(r2.limit()).isEqualTo(3);

        var r3 = intentDetector.detect("Trong tháng này, sách nào bán chạy nhất?");
        assertThat(r3.intent()).isEqualTo(ChatbotIntent.BEST_SELLING_BOOKS);
        assertThat(r3.fromDate()).isNotNull();

        var r4 = intentDetector.detect("Thống kê số lượng bán của sách");
        assertThat(r4.intent()).isEqualTo(ChatbotIntent.BOOK_STATISTICS);

        var r5 = intentDetector.detect("Tìm sách lập trình Java cho người mới");
        assertThat(r5.intent()).isEqualTo(ChatbotIntent.GENERAL_BOOK_SEARCH);
    }

    @Test
    void chatbot_bestSellingQuery_usesSqlStatsAndReturnsSoldCount() {
        Book book = new Book();
        book.setId(1L);
        book.setName("Clean Code");
        book.setAuthor("Robert C. Martin");
        book.setPrice(250000.0);
        book.setQuantity(10);
        book.setAverageStars(4.9);
        book.setImages(List.of("clean-code.jpg"));

        when(bookSalesStatsService.getTopSellingBooks(eq(5), any()))
                .thenReturn(List.of(new BookSalesStatsService.BookSalesStat(book, 42L)));
        when(chatClient.prompt(any(Prompt.class)).call().content())
                .thenReturn("Cuốn sách bán chạy nhất là Clean Code với 42 cuốn đã bán.");

        ChatbotRequest req = new ChatbotRequest();
        req.setMessage("Sách nào bán chạy nhất hiện nay?");

        ChatbotResponse res = chatbotService.chatbot(req);

        assertThat(res.getIntent()).isEqualTo("BEST_SELLING_BOOKS");
        assertThat(res.getBooks()).hasSize(1);
        assertThat(res.getBooks().get(0).getSoldCount()).isEqualTo(42L);
        verify(bookRetriever, never()).retrieve(any(), anyInt(), any(Double.class));
    }

    @Test
    void chatbot_noValidOrders_returnsEmptyMessageWithoutCallingLlm() {
        when(bookSalesStatsService.getTopSellingBooks(eq(5), any()))
                .thenReturn(Collections.emptyList());

        ChatbotRequest req = new ChatbotRequest();
        req.setMessage("Sách nào bán chạy nhất?");

        ChatbotResponse res = chatbotService.chatbot(req);

        assertThat(res.getIntent()).isEqualTo("BEST_SELLING_BOOKS");
        assertThat(res.getBooks()).isEmpty();
        assertThat(res.getBotMessage()).contains("chưa có dữ liệu");
        verify(chatClient, never()).prompt(any(Prompt.class));
    }

    @Test
    void chatbot_sqlFailure_returnsSafeErrorWithoutFabricating() {
        when(bookSalesStatsService.getTopSellingBooks(eq(5), any()))
                .thenThrow(new DataAccessResourceFailureException("DB down"));

        ChatbotRequest req = new ChatbotRequest();
        req.setMessage("Top 5 sách bán chạy nhất");

        ChatbotResponse res = chatbotService.chatbot(req);

        assertThat(res.getIntent()).isEqualTo("BEST_SELLING_BOOKS");
        assertThat(res.getBooks()).isEmpty();
        assertThat(res.getBotMessage()).contains("không thể truy vấn");
        verify(chatClient, never()).prompt(any(Prompt.class));
    }
}
