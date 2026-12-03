package com.fullstack.bookShop.service.recommendation;

import java.util.Collections;
import java.util.Set;

public record RecommendationContext(
        String userEmail,
        Long userId,
        Long targetBookId,
        Set<Long> excludedBookIds
) {
    public RecommendationContext {
        excludedBookIds = excludedBookIds == null ? Collections.emptySet() : Set.copyOf(excludedBookIds);
    }

    public boolean isAuthenticated() {
        return userEmail != null && !userEmail.isBlank();
    }

    public boolean isSimilarMode() {
        return targetBookId != null;
    }
}
