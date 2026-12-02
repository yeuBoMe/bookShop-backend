package com.fullstack.bookShop.dto.request;

import com.fullstack.bookShop.util.constant.ChatbotConstant;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ChatbotRequest {

    @NotBlank(message = ChatbotConstant.MESSAGE_REQUIRED)
    private String message;

    private List<ChatHistoryItem> history;

    public ChatbotRequest(String message) {
        this.message = message;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ChatHistoryItem {

        private String role; // "user" or "assistant"

        private String content;
    }
}
