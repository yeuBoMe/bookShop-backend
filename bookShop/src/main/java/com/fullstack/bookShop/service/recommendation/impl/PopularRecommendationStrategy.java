package com.fullstack.bookShop.service.recommendation.impl;

import com.fullstack.bookShop.config.RecommendationProperties;
import com.fullstack.bookShop.model.Book;
import com.fullstack.bookShop.repository.BookRepository;
import com.fullstack.bookShop.repository.OrderDetailRepository;
import com.fullstack.bookShop.service.recommendation.RecommendationContext;
import com.fullstack.bookShop.service.recommendation.RecommendationStrategy;
import com.fullstack.bookShop.service.recommendation.ScoredBook;
import com.fullstack.bookShop.util.enums.RecommendationReason;
import com.fullstack.bookShop.util.enums.StatusEnum;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class PopularRecommendationStrategy implements RecommendationStrategy {

    private final OrderDetailRepository orderDetailRepository;
    private final BookRepository bookRepository;
    private final RecommendationProperties properties;

    @Override
    public String getName() {
        return "popular";
    }

    @Override
    public double getWeight() {
        return properties.getWeights().getPopular();
    }

    @Override
    public List<ScoredBook> recommend(RecommendationContext context, int limit) {
        List<OrderDetailRepository.BookScoreProjection> projections =
                orderDetailRepository.findPopularBooks(StatusEnum.CANCEL, PageRequest.of(0, limit * 2));

        if (!projections.isEmpty()) {
            double maxCount = projections.stream()
                    .mapToLong(OrderDetailRepository.BookScoreProjection::getTotalCount)
                    .max()
                    .orElse(1L);
            double divisor = maxCount > 0 ? maxCount : 1.0;

            List<ScoredBook> scored = projections.stream()
                    .filter(p -> !context.excludedBookIds().contains(p.getBookId()))
                    .map(p -> new ScoredBook(
                            p.getBookId(),
                            p.getTotalCount() / divisor,
                            RecommendationReason.POPULAR
                    ))
                    .limit(limit)
                    .toList();

            if (!scored.isEmpty()) {
                return scored;
            }
        }

        // Fallback when no orders exist yet: top-rated available books
        List<Book> topRated = bookRepository.findTopRatedAvailableBooks(PageRequest.of(0, limit * 2));
        return topRated.stream()
                .filter(b -> !context.excludedBookIds().contains(b.getId()))
                .limit(limit)
                .map(b -> new ScoredBook(
                        b.getId(),
                        b.getAverageStars() != null ? b.getAverageStars() / 5.0 : 0.5,
                        RecommendationReason.POPULAR
                ))
                .toList();
    }
}
