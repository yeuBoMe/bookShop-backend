package com.fullstack.bookShop.dto.response;

import com.fullstack.bookShop.util.enums.RecommendationReason;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Builder
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class BookRecommendationResponse {
    private BookResponse book;
    private RecommendationReason reasonCode;
    private String reason;
    private Double score;
}
