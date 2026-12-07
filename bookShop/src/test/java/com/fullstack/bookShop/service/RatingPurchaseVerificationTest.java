package com.fullstack.bookShop.service;

import com.fullstack.bookShop.dto.response.RatingEligibilityResponse;
import com.fullstack.bookShop.mapper.RatingMapper;
import com.fullstack.bookShop.model.Book;
import com.fullstack.bookShop.model.Rating;
import com.fullstack.bookShop.model.User;
import com.fullstack.bookShop.repository.OrderDetailRepository;
import com.fullstack.bookShop.repository.RatingRepository;
import com.fullstack.bookShop.service.impl.BookRatingSummaryUpdater;
import com.fullstack.bookShop.service.impl.RatingServiceImpl;
import com.fullstack.bookShop.service.interfaces.BookService;
import com.fullstack.bookShop.service.interfaces.UserService;
import com.fullstack.bookShop.util.enums.StatusEnum;
import com.fullstack.bookShop.util.message.MessageTranslator;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RatingPurchaseVerificationTest {

    @Mock
    private MessageTranslator messageTranslator;
    @Mock
    private UserService userService;
    @Mock
    private BookService bookService;
    @Mock
    private RecommendationService recommendationService;
    @Mock
    private OrderDetailRepository orderDetailRepository;
    @Mock
    private RatingMapper ratingMapper;
    @Mock
    private RatingRepository ratingRepository;
    @Mock
    private BookRatingSummaryUpdater bookRatingSummaryUpdater;

    private RatingServiceImpl ratingService;
    private User currentUser;
    private Book targetBook;

    @BeforeEach
    void setUp() {
        ratingService = new RatingServiceImpl(
                messageTranslator,
                userService,
                bookService,
                recommendationService,
                orderDetailRepository,
                ratingMapper,
                ratingRepository,
                bookRatingSummaryUpdater
        );

        currentUser = new User();
        currentUser.setId(10L);
        currentUser.setEmail("buyer@test.com");

        targetBook = new Book();
        targetBook.setId(100L);
        targetBook.setName("Clean Code");

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken("buyer@test.com", null, List.of())
        );
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void createRating_withoutCompletedPurchase_throwsAccessDenied() {
        Rating req = buildRequest(999L, 100L);
        when(userService.getUserByEmail("buyer@test.com")).thenReturn(currentUser);
        when(bookService.getBookById(100L)).thenReturn(targetBook);
        when(orderDetailRepository.existsCompletedPurchaseByUserEmailAndBookId(
                "buyer@test.com", 100L, StatusEnum.SUCCESS)).thenReturn(false);
        when(messageTranslator.toLocale("rating.purchase.required"))
                .thenReturn("Purchase required");

        assertThatThrownBy(() -> ratingService.createRating(req))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessage("Purchase required");

        verify(ratingRepository, never()).save(any());
    }

    @Test
    void createRating_withCompletedPurchase_overridesSpoofedUserAndSaves() {
        Rating req = buildRequest(999L, 100L);
        when(userService.getUserByEmail("buyer@test.com")).thenReturn(currentUser);
        when(bookService.getBookById(100L)).thenReturn(targetBook);
        when(orderDetailRepository.existsCompletedPurchaseByUserEmailAndBookId(
                "buyer@test.com", 100L, StatusEnum.SUCCESS)).thenReturn(true);
        when(ratingRepository.existsByUserIdAndBookId(10L, 100L)).thenReturn(false);
        when(ratingRepository.save(any(Rating.class))).thenAnswer(inv -> inv.getArgument(0));

        Rating saved = ratingService.createRating(req);

        assertThat(saved.getUser().getId()).isEqualTo(10L);
        assertThat(saved.getBook().getId()).isEqualTo(100L);
        verify(bookRatingSummaryUpdater).refresh(List.of(100L));
    }

    @Test
    void checkEligibility_returnsCorrectStates() {
        when(userService.getUserByEmail("buyer@test.com")).thenReturn(currentUser);
        when(orderDetailRepository.existsCompletedPurchaseByUserEmailAndBookId(
                "buyer@test.com", 100L, StatusEnum.SUCCESS)).thenReturn(false, true, true);
        when(ratingRepository.existsByUserIdAndBookId(10L, 100L)).thenReturn(false, false, true);
        when(messageTranslator.toLocale("rating.purchase.required")).thenReturn("Not eligible");
        when(messageTranslator.toLocale("rating.eligibility.allowed")).thenReturn("Allowed");
        when(messageTranslator.toLocale("rating.eligibility.already-reviewed")).thenReturn("Already reviewed");

        RatingEligibilityResponse notBought = ratingService.checkEligibility(100L);
        assertThat(notBought.isEligible()).isFalse();
        assertThat(notBought.isHasReviewed()).isFalse();

        RatingEligibilityResponse canReview = ratingService.checkEligibility(100L);
        assertThat(canReview.isEligible()).isTrue();
        assertThat(canReview.isHasReviewed()).isFalse();

        RatingEligibilityResponse alreadyReviewed = ratingService.checkEligibility(100L);
        assertThat(alreadyReviewed.isEligible()).isTrue();
        assertThat(alreadyReviewed.isHasReviewed()).isTrue();
    }

    private Rating buildRequest(Long spoofedUserId, Long bookId) {
        User spoofed = new User();
        spoofed.setId(spoofedUserId);
        Book b = new Book();
        b.setId(bookId);

        Rating r = new Rating();
        r.setStars(5);
        r.setComment("Great book!");
        r.setUser(spoofed);
        r.setBook(b);
        return r;
    }
}
