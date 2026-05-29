package com.undoschool.booking.repository;

import com.undoschool.booking.model.Booking;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BookingRepository extends JpaRepository<Booking, Long> {

    @Query("""
            SELECT b FROM Booking b
            JOIN FETCH b.offering o
            JOIN FETCH o.course
            JOIN FETCH o.teacher
            WHERE b.parent.id = :parentId
            ORDER BY b.bookedAt DESC
            """)
    List<Booking> findByParentId(@Param("parentId") Long parentId);

    Optional<Booking> findByParentIdAndOfferingId(Long parentId, Long offeringId);

    boolean existsByParentIdAndOfferingIdAndStatus(Long parentId, Long offeringId, Booking.Status status);

    /**
     * Retrieve offering IDs currently confirmed by this parent.
     * Used as part of concurrency-safe conflict detection.
     */
    @Query("""
            SELECT b.offering.id FROM Booking b
            WHERE b.parent.id = :parentId
              AND b.status = 'CONFIRMED'
            """)
    List<Long> findConfirmedOfferingIdsByParentId(@Param("parentId") Long parentId);
}
