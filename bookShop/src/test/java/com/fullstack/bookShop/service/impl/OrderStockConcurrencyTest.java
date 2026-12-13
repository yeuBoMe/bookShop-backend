package com.fullstack.bookShop.service.impl;

import com.fullstack.bookShop.dto.response.OrderResponse;
import com.fullstack.bookShop.mapper.OrderMapper;
import com.fullstack.bookShop.model.Book;
import com.fullstack.bookShop.model.Order;
import com.fullstack.bookShop.model.OrderDetail;
import com.fullstack.bookShop.repository.OrderDetailRepository;
import com.fullstack.bookShop.repository.OrderRepository;
import com.fullstack.bookShop.service.RecommendationService;
import com.fullstack.bookShop.service.interfaces.BookService;
import com.fullstack.bookShop.service.interfaces.EmailService;
import com.fullstack.bookShop.util.enums.BookEnum;
import com.fullstack.bookShop.util.message.MessageTranslator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OrderStockConcurrencyTest {

    @Mock
    private RecommendationService recommendationService;
    @Mock
    private MessageTranslator messageTranslator;
    @Mock
    private OrderMapper orderMapper;
    @Mock
    private BookService bookService;
    @Mock
    private EmailService emailService;
    @Mock
    private OrderRepository orderRepository;
    @Mock
    private OrderDetailRepository orderDetailRepository;

    @InjectMocks
    private OrderServiceImpl orderService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(orderService, "freeShippingThreshold", 300000.0);
        ReflectionTestUtils.setField(orderService, "shippingFee", 30000.0);
    }

    @Test
    void createOrder_acquiresPessimisticLockAndDeductsStock() {
        Book book = new Book();
        book.setId(1L);
        book.setName("Clean Architecture");
        book.setPrice(100000.0);
        book.setQuantity(1);
        book.setSold("5");

        OrderDetail detail = new OrderDetail();
        detail.setBook(book);
        detail.setQuantity(1);

        Order request = new Order();
        request.setEmail("buyer@example.com");
        request.setName("Buyer");
        request.setDetail(List.of(detail));

        when(bookService.getAllBooksByIdsForUpdate(Set.of(1L))).thenReturn(List.of(book));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> {
            Order saved = inv.getArgument(0);
            saved.setId(10L);
            return saved;
        });
        when(orderMapper.toResponse(any(Order.class), any())).thenReturn(new OrderResponse());

        orderService.createOrder(request);

        verify(bookService).getAllBooksByIdsForUpdate(Set.of(1L));
        verify(bookService, never()).getAllBooksByIds(any());
        assertEquals(0, book.getQuantity());
        assertEquals("6", book.getSold());
    }

    @Test
    void createOrder_whenStockAlreadyZeroAfterLock_throwsAndDoesNotSaveOrder() {
        Book book = new Book();
        book.setId(1L);
        book.setName("Clean Architecture");
        book.setPrice(100000.0);
        book.setQuantity(0);

        OrderDetail detail = new OrderDetail();
        detail.setBook(book);
        detail.setQuantity(1);

        Order request = new Order();
        request.setDetail(List.of(detail));

        when(bookService.getAllBooksByIdsForUpdate(Set.of(1L))).thenReturn(List.of(book));
        when(messageTranslator.toLocale(BookEnum.QUANTITY_NOT_ENOUGH.getMessageKey(), "Clean Architecture", 0, 1))
                .thenReturn("Not enough stock");

        assertThrows(IllegalArgumentException.class, () -> orderService.createOrder(request));

        verify(bookService).getAllBooksByIdsForUpdate(Set.of(1L));
        verify(orderRepository, never()).save(any());
    }
}
