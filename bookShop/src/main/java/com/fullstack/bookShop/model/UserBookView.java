package com.fullstack.bookShop.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(
        name = "user_book_view",
        indexes = {
                @Index(name = "idx_user_book_view_user_viewed", columnList = "user_id, viewed_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class UserBookView {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "user_book_views_id_seq")
    @SequenceGenerator(name = "user_book_views_id_seq", sequenceName = "user_book_views_id_seq", allocationSize = 50)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "book_id", nullable = false)
    private Book book;

    @Column(name = "viewed_at", nullable = false)
    private Instant viewedAt;
}
