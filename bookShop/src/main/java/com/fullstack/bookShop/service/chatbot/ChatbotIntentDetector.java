package com.fullstack.bookShop.service.chatbot;

import org.springframework.stereotype.Component;

import java.text.Normalizer;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class ChatbotIntentDetector {

    private static final int DEFAULT_TOP_LIMIT = 5;
    private static final int MAX_TOP_LIMIT = 10;
    private static final Pattern TOP_N_PATTERN = Pattern.compile("\\btop\\s*(\\d{1,2})\\b");

    public record IntentResult(ChatbotIntent intent, int limit, Instant fromDate) {
    }

    public IntentResult detect(String message) {
        if (message == null || message.isBlank()) {
            return new IntentResult(ChatbotIntent.GENERAL_CHAT, DEFAULT_TOP_LIMIT, null);
        }

        String normalized = normalize(message);
        int limit = extractLimit(normalized);
        Instant fromDate = extractFromDate(normalized);

        if (isStatisticsQuery(normalized)) {
            return new IntentResult(ChatbotIntent.BOOK_STATISTICS, limit, fromDate);
        }
        if (isBestSellingQuery(normalized)) {
            return new IntentResult(ChatbotIntent.BEST_SELLING_BOOKS, limit, fromDate);
        }

        return new IntentResult(ChatbotIntent.GENERAL_BOOK_SEARCH, DEFAULT_TOP_LIMIT, null);
    }

    private boolean isBestSellingQuery(String normalized) {
        return normalized.contains("ban chay")
                || normalized.contains("mua nhieu")
                || normalized.contains("bestseller")
                || normalized.contains("best seller")
                || normalized.contains("most bought")
                || normalized.contains("most popular")
                || (normalized.contains("top ") && (normalized.contains("sach") || normalized.contains("book")))
                || normalized.contains("duoc mua")
                || normalized.contains("pho bien nhat");
    }

    private boolean isStatisticsQuery(String normalized) {
        return normalized.contains("thong ke")
                || normalized.contains("so luong ban")
                || normalized.contains("tong so luong")
                || normalized.contains("ban duoc bao nhieu")
                || normalized.contains("doanh so")
                || (normalized.contains("sap xep") && normalized.contains("ban"));
    }

    private int extractLimit(String normalized) {
        Matcher matcher = TOP_N_PATTERN.matcher(normalized);
        if (matcher.find()) {
            try {
                int n = Integer.parseInt(matcher.group(1));
                if (n >= 1) {
                    return Math.min(n, MAX_TOP_LIMIT);
                }
            } catch (NumberFormatException ignored) {
            }
        }
        return DEFAULT_TOP_LIMIT;
    }

    private Instant extractFromDate(String normalized) {
        ZoneId zone = ZoneId.systemDefault();
        LocalDate today = LocalDate.now(zone);
        if (normalized.contains("hom nay") || normalized.contains("today")) {
            return today.atStartOfDay(zone).toInstant();
        }
        if (normalized.contains("tuan nay") || normalized.contains("this week")) {
            return Instant.now().minus(7, ChronoUnit.DAYS);
        }
        if (normalized.contains("thang nay") || normalized.contains("this month")) {
            return today.withDayOfMonth(1).atStartOfDay(zone).toInstant();
        }
        if (normalized.contains("nam nay") || normalized.contains("this year")) {
            return today.withDayOfYear(1).atStartOfDay(zone).toInstant();
        }
        return null;
    }

    private String normalize(String input) {
        String lower = input.toLowerCase().trim();
        String decomposed = Normalizer.normalize(lower, Normalizer.Form.NFD);
        return decomposed.replaceAll("\\p{InCombiningDiacriticalMarks}+", "")
                .replace('đ', 'd');
    }
}
