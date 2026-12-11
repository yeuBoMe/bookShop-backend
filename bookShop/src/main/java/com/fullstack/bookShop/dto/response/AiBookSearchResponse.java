package com.fullstack.bookShop.dto.response;

import lombok.*;

import java.util.Collections;
import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiBookSearchResponse {

    @Builder.Default
    private List<BookResponse> books = Collections.emptyList();

    private ExtractedSearchFilters detectedFilters;

    @Builder.Default
    private List<BookRecommendationResponse> similarBooks = Collections.emptyList();

    @Getter
    @Setter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ExtractedSearchFilters {

        private String semanticQuery;

        private String category;

        private String author;

        private Long minPrice;

        private Long maxPrice;

        private Double minStars;
    }
}
