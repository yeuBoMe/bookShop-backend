package com.fullstack.bookShop.dto.response.chatbot;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.Collections;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ChatbotResponse {
    private String botMessage;

    private String intent;

    private List<ChatbotBookSummary> books = Collections.emptyList();

    public ChatbotResponse(String botMessage) {
        this.botMessage = botMessage;
        this.books = Collections.emptyList();
    }

    public ChatbotResponse(String botMessage, List<ChatbotBookSummary> books) {
        this.botMessage = botMessage;
        this.books = books;
    }

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ChatbotBookSummary {

        private Long id;

        private String name;

        private String author;

        private Long price;

        private Integer quantity;

        private String image;

        private Double averageStars;

        private Long soldCount;
    }
}
