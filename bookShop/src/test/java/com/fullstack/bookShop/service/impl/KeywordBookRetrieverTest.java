package com.fullstack.bookShop.service.impl;

import com.fullstack.bookShop.dto.request.BookSearchRequest;
import com.fullstack.bookShop.dto.response.BookResponse;
import com.fullstack.bookShop.dto.response.chatbot.RetrievedBook;
import com.fullstack.bookShop.dto.response.cursor.CursorPageResponse;
import com.fullstack.bookShop.service.interfaces.BookSearchService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class KeywordBookRetrieverTest {

    @Mock
    private BookSearchService bookSearchService;

    @InjectMocks
    private KeywordBookRetriever keywordBookRetriever;

    @Test
    void retrieve_mapsBookSearchServiceResults() {
        BookResponse sample = new BookResponse();
        sample.setId(1L);
        sample.setName("Dac Nhan Tam");
        sample.setAuthor("Dale Carnegie");
        sample.setCategory("Self-Help");
        sample.setPrice(86000.0);
        sample.setQuantity(20);
        sample.setAverageStars(4.9);

        CursorPageResponse<BookResponse> page = CursorPageResponse.of(List.of(sample), null);
        when(bookSearchService.search(any(BookSearchRequest.class))).thenReturn(page);

        List<RetrievedBook> results = keywordBookRetriever.retrieve("dac nhan tam", 5, 0.5);

        assertThat(results).hasSize(1);
        assertThat(results.get(0).getBookId()).isEqualTo(1L);
        assertThat(results.get(0).getName()).isEqualTo("Dac Nhan Tam");
        assertThat(results.get(0).getPrice()).isEqualTo(86000L);
    }
}
