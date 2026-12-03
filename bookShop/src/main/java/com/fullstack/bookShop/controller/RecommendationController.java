package com.fullstack.bookShop.controller;

import com.fullstack.bookShop.dto.response.BookRecommendationResponse;
import com.fullstack.bookShop.service.RecommendationService;
import com.fullstack.bookShop.service.UserBookViewService;
import com.fullstack.bookShop.util.annotation.ApiMessage;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class RecommendationController {

    private final RecommendationService recommendationService;
    private final UserBookViewService userBookViewService;

    @GetMapping("/recommendations/for-you")
    @ApiMessage("api.recommendation.for-you")
    public ResponseEntity<List<BookRecommendationResponse>> getRecommendationsForYou(
            @RequestParam(value = "limit", required = false) Integer limit
    ) {
        return ResponseEntity.ok(recommendationService.getRecommendationsForUser(limit));
    }

    @GetMapping("/books/{id}/similar")
    @ApiMessage("api.recommendation.similar")
    public ResponseEntity<List<BookRecommendationResponse>> getSimilarBooks(
            @PathVariable("id") Long bookId,
            @RequestParam(value = "limit", required = false) Integer limit
    ) {
        return ResponseEntity.ok(recommendationService.getSimilarBooks(bookId, limit));
    }

    @PostMapping("/recommendations/views/{bookId}")
    @ApiMessage("api.recommendation.record-view")
    public ResponseEntity<Void> recordBookView(@PathVariable("bookId") Long bookId) {
        userBookViewService.recordView(bookId);
        return ResponseEntity.ok().build();
    }
}
