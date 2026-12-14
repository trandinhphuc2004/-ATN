package com.chemlab.repository;

import com.chemlab.entity.Lesson;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface LessonRepository extends JpaRepository<Lesson, Long> {
    List<Lesson> findByTopic(String topic);
    List<Lesson> findByDifficulty(String difficulty);
    List<Lesson> findByTitleContainingIgnoreCase(String title);

    /** Bai hoc da duoc quan tri vien gan vao lop. */
    @Query("SELECT l FROM ClassRoom c JOIN c.lessons l WHERE c.id = :classId ORDER BY l.id")
    List<Lesson> findByClassId(@Param("classId") Long classId);

    /**
     * Bai hoc da gan vao lop VA da duoc duyet (status NULL la du lieu cu, coi nhu da duyet).
     * Bai hoc bi sua lai sau khi gan vao lop se quay ve PENDING va bi an khoi hoc sinh.
     */
    @Query("SELECT l FROM ClassRoom c JOIN c.lessons l WHERE c.id = :classId "
         + "AND (l.status IS NULL OR l.status = com.chemlab.entity.Lesson$Status.APPROVED) ORDER BY l.id")
    List<Lesson> findApprovedByClassId(@Param("classId") Long classId);

    /** Dung de go lien ket nguoi soan / nguoi duyet truoc khi xoa tai khoan. */
    List<Lesson> findByCreatedBy_IdOrReviewedBy_Id(Long createdById, Long reviewedById);
}
