package com.fullstack.bookShop.dto.response;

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
public class RatingEligibilityResponse {
    private boolean eligible;
    private boolean hasReviewed;
    private String message;
}
