package com.fullstack.bookShop.service.impl;

import com.fullstack.bookShop.model.Book;
import com.fullstack.bookShop.model.User;
import com.fullstack.bookShop.model.UserBookView;
import com.fullstack.bookShop.repository.BookRepository;
import com.fullstack.bookShop.repository.UserBookViewRepository;
import com.fullstack.bookShop.repository.UserRepository;
import com.fullstack.bookShop.service.RecommendationService;
import com.fullstack.bookShop.service.UserBookViewService;
import com.fullstack.bookShop.util.security.SecurityUtil;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
@RequiredArgsConstructor
public class UserBookViewServiceImpl implements UserBookViewService {

    private static final Logger LOGGER = LoggerFactory.getLogger(UserBookViewServiceImpl.class);

    private final UserBookViewRepository userBookViewRepository;
    private final UserRepository userRepository;
    private final BookRepository bookRepository;
    private final RecommendationService recommendationService;

    @Override
    @Transactional
    public void recordView(Long bookId) {
        try {
            String email = SecurityUtil.getCurrentUserLoginEmail()
                    .filter(e -> !"anonymousUser".equalsIgnoreCase(e))
                    .orElse(null);
            if (email == null || bookId == null) {
                return;
            }
            User user = userRepository.findByEmail(email).orElse(null);
            Book book = bookRepository.findById(bookId).orElse(null);
            if (user == null || book == null) {
                return;
            }
            UserBookView view = new UserBookView();
            view.setUser(user);
            view.setBook(book);
            view.setViewedAt(Instant.now());
            userBookViewRepository.save(view);
            recommendationService.evictUserCache(email);
        } catch (Exception ex) {
            LOGGER.warn("Failed to record book view for bookId={}: {}", bookId, ex.getMessage());
        }
    }
}
