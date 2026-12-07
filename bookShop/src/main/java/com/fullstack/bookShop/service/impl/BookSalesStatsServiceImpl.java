package com.fullstack.bookShop.service.impl;

import com.fullstack.bookShop.model.Book;
import com.fullstack.bookShop.repository.BookRepository;
import com.fullstack.bookShop.repository.OrderDetailRepository;
import com.fullstack.bookShop.service.BookSalesStatsService;
import com.fullstack.bookShop.util.enums.StatusEnum;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class BookSalesStatsServiceImpl implements BookSalesStatsService {

    private final OrderDetailRepository orderDetailRepository;
    private final BookRepository bookRepository;

    @Override
    @Transactional(readOnly = true)
    public List<BookSalesStat> getTopSellingBooks(int limit, Instant fromDate) {
        int safeLimit = Math.max(1, Math.min(limit, 20));
        PageRequest pageRequest = PageRequest.of(0, safeLimit);

        List<OrderDetailRepository.BookScoreProjection> projections = fromDate != null
                ? orderDetailRepository.findPopularBooksSince(StatusEnum.CANCEL, fromDate, pageRequest)
                : orderDetailRepository.findPopularBooks(StatusEnum.CANCEL, pageRequest);

        if (projections.isEmpty()) {
            return Collections.emptyList();
        }

        List<Long> bookIds = projections.stream()
                .map(OrderDetailRepository.BookScoreProjection::getBookId)
                .toList();

        Map<Long, Book> bookMap = bookRepository.findAllWithCategoryByIdIn(bookIds)
                .stream()
                .collect(Collectors.toMap(Book::getId, Function.identity()));

        List<BookSalesStat> result = new ArrayList<>();
        for (var p : projections) {
            Book book = bookMap.get(p.getBookId());
            if (book != null) {
                long sold = p.getTotalCount() != null ? p.getTotalCount() : 0L;
                result.add(new BookSalesStat(book, sold));
            }
        }
        return result;
    }
}
