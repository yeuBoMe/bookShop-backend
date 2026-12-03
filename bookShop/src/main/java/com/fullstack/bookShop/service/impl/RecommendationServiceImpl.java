package com.fullstack.bookShop.service.impl;

import com.fullstack.bookShop.config.RecommendationProperties;
import com.fullstack.bookShop.dto.response.BookRecommendationResponse;
import com.fullstack.bookShop.mapper.BookMapper;
import com.fullstack.bookShop.model.Book;
import com.fullstack.bookShop.model.User;
import com.fullstack.bookShop.repository.BookRepository;
import com.fullstack.bookShop.repository.OrderDetailRepository;
import com.fullstack.bookShop.repository.UserRepository;
import com.fullstack.bookShop.service.RecommendationService;
import com.fullstack.bookShop.service.recommendation.RecommendationContext;
import com.fullstack.bookShop.service.recommendation.RecommendationStrategy;
import com.fullstack.bookShop.service.recommendation.ScoredBook;
import com.fullstack.bookShop.util.cache.TtlCache;
import com.fullstack.bookShop.util.constant.CacheKeyConstant;
import com.fullstack.bookShop.util.enums.RecommendationReason;
import com.fullstack.bookShop.util.enums.StatusEnum;
import com.fullstack.bookShop.util.message.MessageTranslator;
import com.fullstack.bookShop.util.security.SecurityUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class RecommendationServiceImpl implements RecommendationService {

    private final List<RecommendationStrategy> strategies;
    private final BookRepository bookRepository;
    private final OrderDetailRepository orderDetailRepository;
    private final UserRepository userRepository;
    private final BookMapper bookMapper;
    private final TtlCache ttlCache;
    private final MessageTranslator messageTranslator;
    private final RecommendationProperties properties;

    @Override
    @Transactional(readOnly = true)
    public List<BookRecommendationResponse> getRecommendationsForUser(Integer limit) {
        int resolvedLimit = resolveLimit(limit);
        String email = SecurityUtil.getCurrentUserLoginEmail()
                .filter(e -> !"anonymousUser".equalsIgnoreCase(e))
                .orElse(null);
        String lang = LocaleContextHolder.getLocale().getLanguage();
        String cacheKey = CacheKeyConstant.RECOMMENDATION_FOR_YOU
                + (email != null ? email : "anonymous") + ":" + resolvedLimit + ":" + lang;

        return ttlCache.getOrLoad(cacheKey, properties.getCacheTtlSeconds(), () -> {
            Long userId = null;
            Set<Long> purchasedIds = Collections.emptySet();
            if (email != null) {
                userId = userRepository.findByEmail(email).map(User::getId).orElse(null);
                purchasedIds = orderDetailRepository.findPurchasedBookIdsByUserEmail(email, StatusEnum.CANCEL);
            }
            RecommendationContext context = new RecommendationContext(email, userId, null, purchasedIds);
            return executeAndMap(context, resolvedLimit);
        });
    }

    @Override
    @Transactional(readOnly = true)
    public List<BookRecommendationResponse> getSimilarBooks(Long bookId, Integer limit) {
        int resolvedLimit = resolveLimit(limit);
        String lang = LocaleContextHolder.getLocale().getLanguage();
        String cacheKey = CacheKeyConstant.RECOMMENDATION_SIMILAR + bookId + ":" + resolvedLimit + ":" + lang;

        return ttlCache.getOrLoad(cacheKey, properties.getCacheTtlSeconds(), () -> {
            RecommendationContext context = new RecommendationContext(null, null, bookId, Set.of(bookId));
            return executeAndMap(context, resolvedLimit);
        });
    }

    @Override
    public void evictUserCache(String userEmail) {
        if (userEmail != null && !userEmail.isBlank()) {
            ttlCache.evictByPrefix(CacheKeyConstant.RECOMMENDATION_FOR_YOU + userEmail + ":");
        }
    }

    private List<BookRecommendationResponse> executeAndMap(RecommendationContext context, int limit) {
        Map<Long, Double> totalScores = new HashMap<>();
        Map<Long, Double> bestContribution = new HashMap<>();
        Map<Long, RecommendationReason> bestReason = new HashMap<>();

        int candidateLimit = Math.min(limit * 2, properties.getMaxLimit() * 2);
        for (RecommendationStrategy strategy : strategies) {
            double weight = strategy.getWeight();
            if (weight <= 0) {
                continue;
            }
            List<ScoredBook> candidates = strategy.recommend(context, candidateLimit);
            for (ScoredBook scored : candidates) {
                if (context.excludedBookIds().contains(scored.bookId())) {
                    continue;
                }
                double contribution = weight * scored.score();
                totalScores.merge(scored.bookId(), contribution, Double::sum);
                if (contribution > bestContribution.getOrDefault(scored.bookId(), -1.0)) {
                    bestContribution.put(scored.bookId(), contribution);
                    bestReason.put(scored.bookId(), scored.reason());
                }
            }
        }

        if (totalScores.isEmpty()) {
            return Collections.emptyList();
        }

        List<Long> rankedIds = totalScores.entrySet().stream()
                .sorted(Map.Entry.<Long, Double>comparingByValue().reversed())
                .limit(limit * 2L)
                .map(Map.Entry::getKey)
                .toList();

        Map<Long, Book> bookMap = bookRepository.findAllWithCategoryByIdIn(rankedIds).stream()
                .collect(Collectors.toMap(Book::getId, Function.identity()));

        List<BookRecommendationResponse> results = new ArrayList<>();
        for (Long id : rankedIds) {
            Book book = bookMap.get(id);
            if (book == null || book.getQuantity() == null || book.getQuantity() <= 0) {
                continue;
            }
            RecommendationReason reason = bestReason.getOrDefault(id, RecommendationReason.POPULAR);
            double roundedScore = Math.round(totalScores.get(id) * 1000.0) / 1000.0;
            String categoryName = book.getCategory() != null ? book.getCategory().getName() : null;
            results.add(BookRecommendationResponse.builder()
                    .book(bookMapper.toResponse(book, categoryName))
                    .reasonCode(reason)
                    .reason(messageTranslator.toLocale(reason.getMessageKey()))
                    .score(roundedScore)
                    .build());
            if (results.size() >= limit) {
                break;
            }
        }
        return results;
    }

    private int resolveLimit(Integer limit) {
        if (limit == null || limit <= 0) {
            return properties.getDefaultLimit();
        }
        return Math.min(limit, properties.getMaxLimit());
    }
}
