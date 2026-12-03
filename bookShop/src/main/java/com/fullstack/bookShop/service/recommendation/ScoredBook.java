package com.fullstack.bookShop.service.recommendation;

import com.fullstack.bookShop.util.enums.RecommendationReason;

public record ScoredBook(
        Long bookId,
        double score,
        RecommendationReason reason
) {
}
