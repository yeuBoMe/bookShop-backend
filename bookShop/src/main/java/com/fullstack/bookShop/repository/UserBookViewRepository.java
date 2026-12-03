package com.fullstack.bookShop.repository;

import com.fullstack.bookShop.model.UserBookView;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

@Repository
public interface UserBookViewRepository extends JpaRepository<UserBookView, Long> {

    interface ViewHistoryProjection {
        Long getBookId();
        Long getCategoryId();
        String getAuthor();
        Instant getViewedAt();
    }

    @Query("""
        SELECT
            v.book.id AS bookId,
            v.book.category.id AS categoryId,
            v.book.author AS author,
            v.viewedAt AS viewedAt
        FROM UserBookView v
        WHERE v.user.id = :userId
        ORDER BY v.viewedAt DESC
    """)
    List<ViewHistoryProjection> findRecentViewsByUserId(@Param("userId") Long userId, Pageable pageable);
}
