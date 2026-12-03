package com.fullstack.bookShop.util.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum RecommendationReason {
    SAME_CATEGORY("recommendation.reason.same-category"),
    SAME_AUTHOR("recommendation.reason.same-author"),
    BOUGHT_TOGETHER("recommendation.reason.bought-together"),
    POPULAR("recommendation.reason.popular");

    private final String messageKey;
}
