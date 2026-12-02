package com.fullstack.bookShop.controller.chatbot;

import com.fullstack.bookShop.service.impl.BookIndexingService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/admin/chatbot")
@RequiredArgsConstructor
public class AdminChatbotController {

    private final BookIndexingService bookIndexingService;

    @PostMapping("/reindex")
    public ResponseEntity<Map<String, Object>> reindex() {
        int indexed = bookIndexingService.reindexAll();
        return ResponseEntity.ok(Map.of(
                "status", "ok",
                "indexedCount", indexed
        ));
    }
}
