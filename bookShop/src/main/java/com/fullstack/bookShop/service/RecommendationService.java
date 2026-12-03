package com.fullstack.bookShop.service;

import com.fullstack.bookShop.dto.response.BookRecommendationResponse;

import java.util.List;

public interface RecommendationService {

    List<BookRecommendationResponse> getRecommendationsForUser(Integer limit);

    List<BookRecommendationResponse> getSimilarBooks(Long bookId, Integer limit);

    void evictUserCache(String userEmail);
}
