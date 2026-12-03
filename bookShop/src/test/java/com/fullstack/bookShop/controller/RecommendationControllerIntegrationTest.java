package com.fullstack.bookShop.controller;

import com.fullstack.bookShop.model.Book;
import com.fullstack.bookShop.model.Category;
import com.fullstack.bookShop.repository.BookRepository;
import com.fullstack.bookShop.repository.CategoryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
        "spring.ai.model.chat=none",
        "spring.ai.model.embedding=none"
})
@Transactional
class RecommendationControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private org.springframework.ai.chat.client.ChatClient.Builder chatClientBuilder;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private BookRepository bookRepository;

    private Book targetBook;

    @BeforeEach
    void setUp() {
        Category cat = new Category();
        cat.setName("Science");
        cat = categoryRepository.save(cat);

        targetBook = createBook("Physics 101", "Author A", cat, 10, 4.5, 5);
        createBook("Physics 102", "Author A", cat, 8, 4.8, 10);
        createBook("Chemistry 101", "Author B", cat, 5, 4.2, 3);
    }

    @Test
    void forYou_anonymousUser_returnsOkWithPopularFallback() throws Exception {
        mockMvc.perform(get("/api/v1/recommendations/for-you").param("limit", "4"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data.length()").value(3));
    }

    @Test
    void similarBooks_publicEndpoint_returnsSimilarBooks() throws Exception {
        mockMvc.perform(get("/api/v1/books/{id}/similar", targetBook.getId()).param("limit", "4"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data.length()").value(2));
    }

    private Book createBook(String name, String author, Category cat, int qty, double stars, int ratingCount) {
        Book b = new Book();
        b.setName(name);
        b.setAuthor(author);
        b.setCategory(cat);
        b.setPrice(100000.0);
        b.setQuantity(qty);
        b.setAverageStars(stars);
        b.setRatingCount(ratingCount);
        b.setIntroduceText("Intro");
        b.setDescription("Desc");
        b.setReader("General");
        return bookRepository.save(b);
    }
}
