package com.fullstack.bookShop.service.recommendation.impl;

import com.fullstack.bookShop.config.RecommendationProperties;
import com.fullstack.bookShop.repository.OrderDetailRepository;
import com.fullstack.bookShop.service.recommendation.RecommendationContext;
import com.fullstack.bookShop.service.recommendation.RecommendationStrategy;
import com.fullstack.bookShop.service.recommendation.ScoredBook;
import com.fullstack.bookShop.util.enums.RecommendationReason;
import com.fullstack.bookShop.util.enums.StatusEnum;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;

@Component
@RequiredArgsConstructor
public class CoPurchaseRecommendationStrategy implements RecommendationStrategy {

    private final OrderDetailRepository orderDetailRepository;
    private final RecommendationProperties properties;

    @Override
    public String getName() {
        return "co-purchase";
    }

    @Override
    public double getWeight() {
        return properties.getWeights().getCoPurchase();
    }

    @Override
    public List<ScoredBook> recommend(RecommendationContext context, int limit) {
        List<OrderDetailRepository.BookScoreProjection> projections;
        if (context.isSimilarMode()) {
            projections = orderDetailRepository.findCoPurchasedBooksForBook(
                    context.targetBookId(), StatusEnum.CANCEL, PageRequest.of(0, limit)
            );
        } else if (context.isAuthenticated() && !context.excludedBookIds().isEmpty()) {
            projections = orderDetailRepository.findCoPurchasedBooksForUser(
                    context.excludedBookIds(), StatusEnum.CANCEL, PageRequest.of(0, limit)
            );
        } else {
            return Collections.emptyList();
        }

        if (projections.isEmpty()) {
            return Collections.emptyList();
        }

        double maxCount = projections.stream()
                .mapToLong(OrderDetailRepository.BookScoreProjection::getTotalCount)
                .max()
                .orElse(1L);
        double divisor = maxCount > 0 ? maxCount : 1.0;

        return projections.stream()
                .filter(p -> !context.excludedBookIds().contains(p.getBookId()))
                .map(p -> new ScoredBook(
                        p.getBookId(),
                        p.getTotalCount() / divisor,
                        RecommendationReason.BOUGHT_TOGETHER
                ))
                .limit(limit)
                .toList();
    }
}
