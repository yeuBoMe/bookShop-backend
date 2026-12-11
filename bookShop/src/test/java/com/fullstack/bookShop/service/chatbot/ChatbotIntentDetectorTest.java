package com.fullstack.bookShop.service.chatbot;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ChatbotIntentDetectorTest {

    private final ChatbotIntentDetector detector = new ChatbotIntentDetector();

    @Test
    void detect_personalizedRecommendation_vietnamese() {
        var result = detector.detect("Gợi ý sách cho tôi với");
        assertThat(result.intent()).isEqualTo(ChatbotIntent.PERSONALIZED_RECOMMENDATION);
    }

    @Test
    void detect_personalizedRecommendation_english() {
        var result = detector.detect("Can you recommend for me some books?");
        assertThat(result.intent()).isEqualTo(ChatbotIntent.PERSONALIZED_RECOMMENDATION);
    }

    @Test
    void detect_bestSelling_stillWorks() {
        var result = detector.detect("Top 5 sách bán chạy nhất");
        assertThat(result.intent()).isEqualTo(ChatbotIntent.BEST_SELLING_BOOKS);
        assertThat(result.limit()).isEqualTo(5);
    }

    @Test
    void detect_generalBookSearch_default() {
        var result = detector.detect("Tìm sách về lập trình Java");
        assertThat(result.intent()).isEqualTo(ChatbotIntent.GENERAL_BOOK_SEARCH);
    }
}
