package com.fullstack.bookShop.service;

import com.fullstack.bookShop.model.Book;

import java.time.Instant;
import java.util.List;

public interface BookSalesStatsService {

    record BookSalesStat(Book book, long soldCount) {
    }

    List<BookSalesStat> getTopSellingBooks(int limit, Instant fromDate);
}
