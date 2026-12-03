package com.fullstack.bookShop.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConfigurationProperties(prefix = "bookshop.recommendation")
@Getter
@Setter
public class RecommendationProperties {

    private int defaultLimit = 10;
    private int maxLimit = 30;
    private long cacheTtlSeconds = 300;
    private int minHistoryForPersonalization = 1;

    private Weights weights = new Weights();
    private Content content = new Content();

    @Getter
    @Setter
    public static class Weights {
        private double contentBased = 0.50;
        private double coPurchase = 0.35;
        private double popular = 0.15;
    }

    @Getter
    @Setter
    public static class Content {
        private double purchaseWeight = 3.0;
        private double ratingWeight = 1.5;
        private double viewWeight = 0.5;
        private double decayHalfLifeDays = 30.0;
        private int minRatingCount = 2;
    }
}
