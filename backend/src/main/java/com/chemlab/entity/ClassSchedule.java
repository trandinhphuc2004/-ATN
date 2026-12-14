package com.chemlab.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * Mot tiet hoc trong thoi khoa bieu hang tuan cua lop.
 * Quy tac (kiem tra trong ClassScheduleService):
 *  - Gio ket thuc phai sau gio bat dau.
 *  - Cac tiet cua cung mot lop trong cung mot ngay khong duoc chong gio nhau.
 *  - Bai hoc (neu co) phai da duoc duyet va da gan cho lop.
 *  - Giao vien (neu co) phai la giao vien duoc phan cong vao lop.
 * Entity khong tra thang ra JSON (dung ClassScheduleDto) nen cac lien ket de LAZY.
 */
@Entity
@Table(name = "class_schedules")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@Builder
public class ClassSchedule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "class_id", nullable = false)
    private ClassRoom classRoom;

    /** Thu trong tuan, luu dang chuoi: MONDAY ... SUNDAY. */
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "day_of_week", nullable = false, length = 10)
    private DayOfWeek dayOfWeek;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;

    /** VD: "Hoa hoc - Tiet 1". */
    @Column(nullable = false)
    private String title;

    /** Bai hoc cua tiet (khong bat buoc). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "lesson_id")
    private Lesson lesson;

    /** Giao vien dung lop (khong bat buoc). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "teacher_id")
    private User teacher;

    /** Phong hoc, VD: P.201, Phong thi nghiem 1. */
    @Column(length = 50)
    private String room;

    @Column(columnDefinition = "TEXT")
    private String note;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }
}
