package com.chemlab.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.LocalDateTime;

@Entity
@Table(name = "users")
@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@Builder
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    // Luu dang VARCHAR thay vi kieu ENUM rieng cua MySQL (Hibernate 6 mac dinh tao ENUM):
    // them vai tro moi (vd. CHECKER) khong can sua lai dinh nghia cot. CSDL MySQL cu co cot
    // ENUM se duoc SchemaMigration doi sang VARCHAR khi khoi dong.
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private Role role;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(nullable = false)
    private Integer xp = 0;

    @Column(name = "user_level", nullable = false)
    private Integer level = 1;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "user_badges", joinColumns = @JoinColumn(name = "user_id"))
    @Column(name = "badge_name")
    private java.util.List<String> badges = new java.util.ArrayList<>();

    /** Lop cua hoc sinh (chi dung cho vai tro STUDENT, moi hoc sinh thuoc dung 1 lop). */
    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "class_id")
    @com.fasterxml.jackson.annotation.JsonIgnore
    private ClassRoom classRoom;

    /**
     * CHECKER (kiem duyet vien): chi duyet / tu choi bai hoc do giao vien soan,
     * khong duoc tao, sua, xoa bai hoc (tach biet nguoi soan va nguoi duyet).
     */
    public enum Role {
        STUDENT, TEACHER, ADMIN, CHECKER
    }

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        if (this.role == null) {
            this.role = Role.STUDENT;
        }
        if (this.xp == null) this.xp = 0;
        if (this.level == null) this.level = 1;
        if (this.badges == null) this.badges = new java.util.ArrayList<>();
    }
}
