package com.undoschool.booking.repository;

import com.undoschool.booking.model.Session;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

@Repository
public interface SessionRepository extends JpaRepository<Session, Long> {

    List<Session> findByOfferingIdOrderByStartTimeAsc(Long offeringId);

    /**
     * Find sessions belonging to a set of offering IDs that overlap
     * with the given time range. Used for conflict detection.
     *
     * Two intervals [a,b] and [c,d] overlap when a < d AND c < b.
     */
    @Query("""
            SELECT s FROM Session s
            WHERE s.offering.id IN :offeringIds
              AND s.startTime < :endTime
              AND s.endTime   > :startTime
            """)
    List<Session> findOverlapping(
            @Param("offeringIds") List<Long> offeringIds,
            @Param("startTime") Instant startTime,
            @Param("endTime") Instant endTime
    );

    /**
     * Returns session IDs of the target offering that overlap with
     * any session already booked by the parent (via confirmed bookings).
     *
     * Used before creating a new booking to detect conflicts.
     */
    @Query("""
            SELECT s FROM Session s
            WHERE s.offering.id = :targetOfferingId
              AND EXISTS (
                  SELECT 1 FROM Session existing
                  WHERE existing.offering.id IN (
                      SELECT b.offering.id FROM Booking b
                      WHERE b.parent.id = :parentId
                        AND b.status = 'CONFIRMED'
                  )
                  AND existing.startTime < s.endTime
                  AND existing.endTime   > s.startTime
              )
            """)
    List<Session> findConflictingSessionsForParent(
            @Param("parentId") Long parentId,
            @Param("targetOfferingId") Long targetOfferingId
    );
}
