package com.fullstack.bookShop.repository;

import com.fullstack.bookShop.model.OrderDetail;
import com.fullstack.bookShop.util.enums.StatusEnum;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Set;

@Repository
public interface OrderDetailRepository extends JpaRepository<OrderDetail,Long>, JpaSpecificationExecutor<OrderDetail> {

    // Nap dong hang cua ca trang don trong 1 cau, kem book de lay ten va gia
    @EntityGraph(attributePaths = "book")
    List<OrderDetail> findAllByOrderIdIn(Collection<Long> orderIds);

    // delete orderDetails by order id
    void deleteByOrderId(Long orderId);

    boolean existsByBookId(Long bookId);

    // delete by book
    void deleteByBookId(Long bookId);

    interface PurchaseHistoryProjection {
        Long getBookId();
        Long getCategoryId();
        String getAuthor();
        Instant getCreatedAt();
    }

    interface BookScoreProjection {
        Long getBookId();
        Long getTotalCount();
    }

    @Query("""
        SELECT DISTINCT od.book.id
        FROM OrderDetail od
        JOIN od.order o
        WHERE o.createdBy = :email
          AND o.status <> :cancelStatus
    """)
    Set<Long> findPurchasedBookIdsByUserEmail(
            @Param("email") String email,
            @Param("cancelStatus") StatusEnum cancelStatus
    );

    @Query("""
        SELECT
            od.book.id AS bookId,
            od.book.category.id AS categoryId,
            od.book.author AS author,
            o.createdAt AS createdAt
        FROM OrderDetail od
        JOIN od.order o
        WHERE o.createdBy = :email
          AND o.status <> :cancelStatus
    """)
    List<PurchaseHistoryProjection> findPurchaseHistoryByUserEmail(
            @Param("email") String email,
            @Param("cancelStatus") StatusEnum cancelStatus
    );

    @Query("""
        SELECT
            od2.book.id AS bookId,
            COUNT(DISTINCT od1.order.id) AS totalCount
        FROM OrderDetail od1
        JOIN OrderDetail od2 ON od1.order.id = od2.order.id
        JOIN od1.order o
        WHERE od1.book.id = :bookId
          AND od2.book.id <> :bookId
          AND od2.book.quantity > 0
          AND o.status <> :cancelStatus
        GROUP BY od2.book.id
        ORDER BY COUNT(DISTINCT od1.order.id) DESC, MAX(od2.book.averageStars) DESC
    """)
    List<BookScoreProjection> findCoPurchasedBooksForBook(
            @Param("bookId") Long bookId,
            @Param("cancelStatus") StatusEnum cancelStatus,
            Pageable pageable
    );

    @Query("""
        SELECT
            od2.book.id AS bookId,
            COUNT(DISTINCT od1.order.id) AS totalCount
        FROM OrderDetail od1
        JOIN OrderDetail od2 ON od1.order.id = od2.order.id
        JOIN od1.order o
        WHERE od1.book.id IN :purchasedBookIds
          AND od2.book.id NOT IN :purchasedBookIds
          AND od2.book.quantity > 0
          AND o.status <> :cancelStatus
        GROUP BY od2.book.id
        ORDER BY COUNT(DISTINCT od1.order.id) DESC, MAX(od2.book.averageStars) DESC
    """)
    List<BookScoreProjection> findCoPurchasedBooksForUser(
            @Param("purchasedBookIds") Set<Long> purchasedBookIds,
            @Param("cancelStatus") StatusEnum cancelStatus,
            Pageable pageable
    );

    @Query("""
        SELECT
            od.book.id AS bookId,
            SUM(od.quantity) AS totalCount
        FROM OrderDetail od
        JOIN od.order o
        WHERE o.status <> :cancelStatus
          AND od.book.quantity > 0
        GROUP BY od.book.id
        ORDER BY SUM(od.quantity) DESC, MAX(od.book.averageStars) DESC
    """)
    List<BookScoreProjection> findPopularBooks(
            @Param("cancelStatus") StatusEnum cancelStatus,
            Pageable pageable
    );

    @Query("""
        SELECT
            od.book.id AS bookId,
            SUM(od.quantity) AS totalCount
        FROM OrderDetail od
        JOIN od.order o
        WHERE o.status <> :cancelStatus
          AND o.createdAt >= :fromDate
          AND od.book.quantity > 0
        GROUP BY od.book.id
        ORDER BY SUM(od.quantity) DESC, MAX(od.book.averageStars) DESC
    """)
    List<BookScoreProjection> findPopularBooksSince(
            @Param("cancelStatus") StatusEnum cancelStatus,
            @Param("fromDate") Instant fromDate,
            Pageable pageable
    );

    @Query("""
        SELECT COUNT(od) > 0
        FROM OrderDetail od
        JOIN od.order o
        WHERE o.createdBy = :email
          AND od.book.id = :bookId
          AND o.status = :successStatus
    """)
    boolean existsCompletedPurchaseByUserEmailAndBookId(
            @Param("email") String email,
            @Param("bookId") Long bookId,
            @Param("successStatus") StatusEnum successStatus
    );
}
