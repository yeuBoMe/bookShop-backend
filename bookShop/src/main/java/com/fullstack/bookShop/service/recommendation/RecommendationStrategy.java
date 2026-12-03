package com.fullstack.bookShop.service.recommendation;

import java.util.List;

/**
 * Pluggable recommendation strategy interface.
 * New strategies (e.g. SemanticSimilarityStrategy) can be added as Spring beans
 * without modifying RecommendationServiceImpl.
 */
public interface RecommendationStrategy {

    String getName();

    double getWeight();

    List<ScoredBook> recommend(RecommendationContext context, int limit);
}
