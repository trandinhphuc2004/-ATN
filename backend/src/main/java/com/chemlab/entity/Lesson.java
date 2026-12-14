package com.chemlab.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

@Entity
@Table(name = "lessons")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@Builder
public class Lesson {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String content;

    @Column(nullable = false)
    private String topic;

    @Column(nullable = false)
    private String difficulty; // EASY, MEDIUM, HARD

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "molecule_id")
    private Molecule molecule;

    // ===== Quy trinh kiem duyet bai hoc =====
    // Bai hoc moi tao / vua sua o trang thai PENDING; chi kiem duyet vien (CHECKER) hoac
    // quan tri vien duyet thi moi thanh APPROVED va hoc sinh moi thay duoc.
    // Cot de NULL duoc: CSDL cu (truoc khi co tinh nang kiem duyet) them cot nay voi gia tri
    // NULL, getStatus() coi NULL la APPROVED de bai hoc cu van hien binh thuong.

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(length = 20)
    private Status status;

    /** Nguoi soan bai hoc (giao vien / quan tri vien). @JsonIgnore de khong lo mat khau bam. */
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "created_by")
    @JsonIgnore
    private User createdBy;

    /** Nguoi duyet / tu choi gan nhat. */
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "reviewed_by")
    @JsonIgnore
    private User reviewedBy;

    /** Ly do tu choi (bat buoc khi tu choi). */
    @Column(name = "review_note", columnDefinition = "TEXT")
    private String reviewNote;

    /** Thoi diem gui duyet (tao moi hoac sua lan gan nhat). */
    @Column(name = "submitted_at")
    private LocalDateTime submittedAt;

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    public enum Status {
        PENDING, APPROVED, REJECTED
    }

    /** NULL (du lieu cu) duoc coi la da duyet. */
    public Status getStatus() {
        return status == null ? Status.APPROVED : status;
    }

    @JsonIgnore
    public boolean isApproved() {
        return getStatus() == Status.APPROVED;
    }

    // Chi tra ra id + ten nguoi soan / nguoi duyet trong JSON thay vi ca doi tuong User.

    @JsonProperty("createdById")
    public Long getCreatedById() {
        return createdBy == null ? null : createdBy.getId();
    }

    @JsonProperty("createdByName")
    public String getCreatedByName() {
        return createdBy == null ? null : createdBy.getName();
    }

    @JsonProperty("reviewedByName")
    public String getReviewedByName() {
        return reviewedBy == null ? null : reviewedBy.getName();
    }

    @PrePersist
    protected void onCreate() {
        // Ma moi quen dat trang thai thi mac dinh cho duyet, khong tu dong cong khai.
        if (this.status == null) this.status = Status.PENDING;
        if (this.submittedAt == null) this.submittedAt = LocalDateTime.now();
    }
}
