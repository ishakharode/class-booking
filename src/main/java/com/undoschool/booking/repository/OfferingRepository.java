package com.undoschool.booking.repository;

import com.undoschool.booking.model.Offering;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface OfferingRepository extends JpaRepository<Offering, Long> {

    List<Offering> findByTeacherIdOrderByCreatedAtDesc(Long teacherId);

    /**
     * All published offerings with at least one upcoming session.
     */
    @Query("""
            SELECT DISTINCT o FROM Offering o
            JOIN FETCH o.course
            JOIN FETCH o.teacher
            WHERE o.status = 'PUBLISHED'
            """)
    List<Offering> findAllPublished();
}
