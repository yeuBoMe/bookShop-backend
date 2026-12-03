package com.fullstack.bookShop.service.recommendation.impl;

import com.fullstack.bookShop.config.RecommendationProperties;
import com.fullstack.bookShop.model.Book;
import com.fullstack.bookShop.repository.BookRepository;
import com.fullstack.bookShop.repository.OrderDetailRepository;
import com.fullstack.bookShop.repository.RatingRepository;
import com.fullstack.bookShop.repository.UserBookViewRepository;
import com.fullstack.bookShop.service.recommendation.RecommendationContext;
import com.fullstack.bookShop.service.recommendation.RecommendationStrategy;
import com.fullstack.bookShop.service.recommendation.ScoredBook;
import com.fullstack.bookShop.util.enums.RecommendationReason;
import com.fullstack.bookShop.util.enums.StatusEnum;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.*;

@Component
@RequiredArgsConstructor
public class ContentBasedRecommendationStrategy implements RecommendationStrategy {

    private final BookRepository bookRepository;
    private final OrderDetailRepository orderDetailRepository;
    private final RatingRepository ratingRepository;
    private final UserBookViewRepository userBookViewRepository;
    private final RecommendationProperties properties;

    @Override
    public String getName() {
        return "content-based";
    }

    @Override
    public double getWeight() {
        return properties.getWeights().getContentBased();
    }

    @Override
    public List<ScoredBook> recommend(RecommendationContext context, int limit) {
        if (context.isSimilarMode()) {
            return recommendSimilar(context.targetBookId(), context.excludedBookIds(), limit);
        }
        if (!context.isAuthenticated()) {
            return Collections.emptyList();
        }
        return recommendForUser(context, limit);
    }

    private List<ScoredBook> recommendSimilar(Long targetBookId, Set<Long> excludedIds, int limit) {
        Book target = bookRepository.findById(targetBookId).orElse(null);
        if (target == null) {
            return Collections.emptyList();
        }
        Long categoryId = target.getCategory() != null ? target.getCategory().getId() : null;
        String author = target.getAuthor();

        List<Book> candidates = bookRepository.findSimilarCandidates(
                categoryId, author, targetBookId, PageRequest.of(0, limit * 2)
        );

        List<ScoredBook> results = new ArrayList<>();
        for (Book b : candidates) {
            if (excludedIds.contains(b.getId())) {
                continue;
            }
            boolean sameAuthor = author != null && b.getAuthor() != null
                    && author.equalsIgnoreCase(b.getAuthor());
            boolean sameCategory = categoryId != null && b.getCategory() != null
                    && categoryId.equals(b.getCategory().getId());

            double score = (sameAuthor ? 1.2 : 0.0) + (sameCategory ? 1.0 : 0.0) + qualityBoost(b);
            RecommendationReason reason = sameAuthor
                    ? RecommendationReason.SAME_AUTHOR
                    : RecommendationReason.SAME_CATEGORY;
            results.add(new ScoredBook(b.getId(), score, reason));
        }

        return normalizeAndLimit(results, limit);
    }

    private List<ScoredBook> recommendForUser(RecommendationContext context, int limit) {
        Map<Long, Double> categoryAffinity = new HashMap<>();
        Map<String, Double> authorAffinity = new HashMap<>();
        Instant now = Instant.now();

        List<OrderDetailRepository.PurchaseHistoryProjection> purchases =
                orderDetailRepository.findPurchaseHistoryByUserEmail(context.userEmail(), StatusEnum.CANCEL);
        for (var p : purchases) {
            double weight = properties.getContent().getPurchaseWeight() * timeDecay(p.getCreatedAt(), now);
            addAffinity(categoryAffinity, authorAffinity, p.getCategoryId(), p.getAuthor(), weight);
        }

        if (context.userId() != null) {
            List<RatingRepository.RatingHistoryProjection> ratings =
                    ratingRepository.findHighRatedHistoryByUserId(context.userId(), 4);
            for (var r : ratings) {
                double weight = properties.getContent().getRatingWeight() * timeDecay(r.getCreatedAt(), now);
                addAffinity(categoryAffinity, authorAffinity, r.getCategoryId(), r.getAuthor(), weight);
            }

            List<UserBookViewRepository.ViewHistoryProjection> views =
                    userBookViewRepository.findRecentViewsByUserId(context.userId(), PageRequest.of(0, 50));
            for (var v : views) {
                double weight = properties.getContent().getViewWeight() * timeDecay(v.getViewedAt(), now);
                addAffinity(categoryAffinity, authorAffinity, v.getCategoryId(), v.getAuthor(), weight);
            }
        }

        if (categoryAffinity.isEmpty() && authorAffinity.isEmpty()) {
            return Collections.emptyList();
        }

        Set<Long> catIds = categoryAffinity.isEmpty() ? Set.of(-1L) : categoryAffinity.keySet();
        Set<String> authors = authorAffinity.isEmpty() ? Set.of("__none__") : authorAffinity.keySet();
        Set<Long> excluded = context.excludedBookIds().isEmpty() ? Set.of(-1L) : context.excludedBookIds();

        List<Book> candidates = bookRepository.findContentCandidates(
                catIds, authors, excluded, PageRequest.of(0, limit * 3)
        );

        List<ScoredBook> results = new ArrayList<>();
        for (Book b : candidates) {
            double catScore = b.getCategory() != null
                    ? categoryAffinity.getOrDefault(b.getCategory().getId(), 0.0)
                    : 0.0;
            double authScore = b.getAuthor() != null
                    ? authorAffinity.getOrDefault(b.getAuthor().toLowerCase(), 0.0)
                    : 0.0;

            double total = catScore + authScore + qualityBoost(b);
            RecommendationReason reason = authScore > catScore
                    ? RecommendationReason.SAME_AUTHOR
                    : RecommendationReason.SAME_CATEGORY;
            results.add(new ScoredBook(b.getId(), total, reason));
        }

        return normalizeAndLimit(results, limit);
    }

    private void addAffinity(
            Map<Long, Double> categoryAffinity,
            Map<String, Double> authorAffinity,
            Long categoryId,
            String author,
            double weight
    ) {
        if (categoryId != null) {
            categoryAffinity.merge(categoryId, weight, Double::sum);
        }
        if (author != null && !author.isBlank()) {
            authorAffinity.merge(author.toLowerCase(), weight, Double::sum);
        }
    }

    private double timeDecay(Instant eventTime, Instant now) {
        if (eventTime == null) {
            return 1.0;
        }
        double days = Math.max(0.0, Duration.between(eventTime, now).toHours() / 24.0);
        double halfLife = Math.max(1.0, properties.getContent().getDecayHalfLifeDays());
        return Math.exp(-Math.log(2.0) * days / halfLife);
    }

    private double qualityBoost(Book book) {
        int minCount = properties.getContent().getMinRatingCount();
        if (book.getRatingCount() == null || book.getRatingCount() < minCount || book.getAverageStars() == null) {
            return 0.0;
        }
        return (book.getAverageStars() / 5.0) * 0.5;
    }

    private List<ScoredBook> normalizeAndLimit(List<ScoredBook> items, int limit) {
        if (items.isEmpty()) {
            return items;
        }
        double max = items.stream().mapToDouble(ScoredBook::score).max().orElse(1.0);
        double divisor = max > 0 ? max : 1.0;
        return items.stream()
                .map(s -> new ScoredBook(s.bookId(), s.score() / divisor, s.reason()))
                .sorted(Comparator.comparingDouble(ScoredBook::score).reversed())
                .limit(limit)
                .toList();
    }
}
