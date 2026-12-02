package com.fullstack.bookShop.dto.response.chatbot;

import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RetrievedBook {

    private Long bookId;

    private String name;

    private String author;

    private String category;

    private String introduceText;

    private String description;

    private String reader;

    private Long price;

    private Integer quantity;

    private Double averageStars;
}
