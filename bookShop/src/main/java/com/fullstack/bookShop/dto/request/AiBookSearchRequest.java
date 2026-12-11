package com.fullstack.bookShop.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiBookSearchRequest {

    @NotBlank(message = "Search query must not be blank")
    private String query;

    private String category;

    private String author;

    @Min(value = 0, message = "minPrice must be >= 0")
    private Long minPrice;

    @Min(value = 0, message = "maxPrice must be >= 0")
    private Long maxPrice;

    @Min(value = 0, message = "minStars must be >= 0")
    @Max(value = 5, message = "minStars must be <= 5")
    private Double minStars;

    @Min(value = 1, message = "limit must be >= 1")
    @Max(value = 30, message = "limit must be <= 30")
    private Integer limit;
}
