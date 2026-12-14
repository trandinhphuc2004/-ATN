package com.chemlab.service;

import com.chemlab.dto.CreateLessonRequest;
import com.chemlab.entity.ClassRoom;
import com.chemlab.entity.ClassSchedule;
import com.chemlab.entity.Lesson;
import com.chemlab.entity.Molecule;
import com.chemlab.entity.User;
import com.chemlab.repository.ClassRoomRepository;
import com.chemlab.repository.ClassScheduleRepository;
import com.chemlab.repository.LessonProgressRepository;
import com.chemlab.repository.LessonRepository;
import com.chemlab.repository.MoleculeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Bai hoc va quy trinh kiem duyet:
 *   tao moi / sua  -> PENDING (ghi nhan nguoi soan, thoi diem gui duyet, xoa ket qua duyet cu)
 *   PENDING        -> APPROVED (duyet)  hoac  REJECTED (tu choi, bat buoc ly do)
 *   REJECTED / APPROVED -> PENDING khi giao vien sua lai bai.
 * Hoc sinh chi thay bai hoc APPROVED da gan cho lop cua minh.
 */
@Service
public class LessonService {

    private final LessonRepository lessonRepository;
    private final MoleculeRepository moleculeRepository;
    private final LessonProgressRepository lessonProgressRepository;
    private final ClassRoomRepository classRoomRepository;
    private final ClassScheduleRepository classScheduleRepository;
    private final ClassAccessService classAccessService;

    public LessonService(LessonRepository lessonRepository,
                         MoleculeRepository moleculeRepository,
                         LessonProgressRepository lessonProgressRepository,
                         ClassRoomRepository classRoomRepository,
                         ClassScheduleRepository classScheduleRepository,
                         ClassAccessService classAccessService) {
        this.lessonRepository = lessonRepository;
        this.moleculeRepository = moleculeRepository;
        this.lessonProgressRepository = lessonProgressRepository;
        this.classRoomRepository = classRoomRepository;
        this.classScheduleRepository = classScheduleRepository;
        this.classAccessService = classAccessService;
    }

    /**
     * Bai hoc nguoi dung duoc thay: hoc sinh chi thay bai hoc DA DUYET da gan cho lop cua minh;
     * giao vien, quan tri vien va kiem duyet vien thay toan bo kho bai hoc kem trang thai.
     */
    public List<Lesson> getVisibleLessons(User user) {
        if (user.getRole() != User.Role.STUDENT) {
            return lessonRepository.findAll();
        }
        ClassRoom classRoom = user.getClassRoom();
        return classRoom == null ? List.of() : lessonRepository.findApprovedByClassId(classRoom.getId());
    }

    public List<Lesson> getAllLessons(String userEmail) {
        return getVisibleLessons(classAccessService.requireUser(userEmail));
    }

    public List<Lesson> searchLessonsByTitle(String userEmail, String title) {
        String keyword = title.toLowerCase();
        return filterVisible(userEmail, l -> l.getTitle().toLowerCase().contains(keyword));
    }

    public Lesson getLessonById(String userEmail, Long id) {
        Lesson lesson = findLesson(id);
        classAccessService.checkCanAccessLesson(classAccessService.requireUser(userEmail), id);
        return lesson;
    }

    public List<Lesson> getLessonsByTopic(String userEmail, String topic) {
        return filterVisible(userEmail, l -> topic.equals(l.getTopic()));
    }

    public List<Lesson> getLessonsByDifficulty(String userEmail, String difficulty) {
        return filterVisible(userEmail, l -> difficulty.equals(l.getDifficulty()));
    }

    private List<Lesson> filterVisible(String userEmail, Predicate<Lesson> condition) {
        return getAllLessons(userEmail).stream().filter(condition).toList();
    }

    /**
     * Tao bai hoc (ca bai soan tay va bai do AI soan roi bam "Luu"): luon o trang thai
     * cho duyet, hoc sinh chua thay cho den khi kiem duyet vien duyet.
     */
    @Transactional
    public Lesson createLesson(String userEmail, CreateLessonRequest request) {
        User author = classAccessService.requireUser(userEmail);
        Molecule molecule = null;
        if (request.getMoleculeId() != null) {
            molecule = moleculeRepository.findById(request.getMoleculeId()).orElse(null);
        }
        Lesson lesson = Lesson.builder()
                .title(request.getTitle())
                .content(request.getContent())
                .topic(request.getTopic())
                .difficulty(request.getDifficulty())
                .molecule(molecule)
                .status(Lesson.Status.PENDING)
                .createdBy(author)
                .submittedAt(LocalDateTime.now())
                .build();
        return lessonRepository.save(lesson);
    }

    /** Sua bai hoc: noi dung da thay doi nen phai duyet lai, ket qua duyet cu bi xoa. */
    @Transactional
    public Lesson updateLesson(Long id, CreateLessonRequest request) {
        Lesson lesson = findLesson(id);
        if (request.getTitle() != null) lesson.setTitle(request.getTitle());
        if (request.getContent() != null) lesson.setContent(request.getContent());
        if (request.getTopic() != null) lesson.setTopic(request.getTopic());
        if (request.getDifficulty() != null) lesson.setDifficulty(request.getDifficulty());
        if (request.getMoleculeId() != null) {
            Molecule molecule = moleculeRepository.findById(request.getMoleculeId()).orElse(null);
            lesson.setMolecule(molecule);
        }
        lesson.setStatus(Lesson.Status.PENDING);
        lesson.setSubmittedAt(LocalDateTime.now());
        lesson.setReviewedBy(null);
        lesson.setReviewedAt(null);
        lesson.setReviewNote(null);
        return lessonRepository.save(lesson);
    }

    // ===== Kiem duyet (chi CHECKER va ADMIN, chan trong SecurityConfig) =====

    /**
     * Danh sach bai hoc theo trang thai cho man hinh kiem duyet.
     * PENDING: bai gui duyet som nhat len truoc (hang doi); APPROVED / REJECTED: bai vua duyet len truoc.
     * status = null hoac "ALL": tat ca bai hoc.
     */
    @Transactional(readOnly = true)
    public List<Lesson> getLessonsForReview(String status) {
        Lesson.Status filter = parseStatus(status);
        Comparator<Lesson> bySubmitted = Comparator.comparing(Lesson::getSubmittedAt,
                Comparator.nullsFirst(Comparator.<LocalDateTime>naturalOrder()));
        Comparator<Lesson> byReviewedDesc = Comparator.comparing(Lesson::getReviewedAt,
                Comparator.nullsLast(Comparator.<LocalDateTime>reverseOrder()));
        return lessonRepository.findAll().stream()
                .filter(l -> filter == null || l.getStatus() == filter)
                .sorted(filter == Lesson.Status.PENDING ? bySubmitted : byReviewedDesc.thenComparing(Lesson::getId))
                .toList();
    }

    /** So bai hoc theo tung trang thai (hien so tren cac tab cua man hinh kiem duyet). */
    @Transactional(readOnly = true)
    public Map<Lesson.Status, Long> countByStatus() {
        Map<Lesson.Status, Long> counts = new EnumMap<>(Lesson.Status.class);
        Arrays.stream(Lesson.Status.values()).forEach(s -> counts.put(s, 0L));
        lessonRepository.findAll().forEach(l -> counts.merge(l.getStatus(), 1L, Long::sum));
        return counts;
    }

    @Transactional
    public Lesson approveLesson(String reviewerEmail, Long id) {
        Lesson lesson = requirePending(findLesson(id), "duyet");
        lesson.setStatus(Lesson.Status.APPROVED);
        lesson.setReviewedBy(classAccessService.requireUser(reviewerEmail));
        lesson.setReviewedAt(LocalDateTime.now());
        lesson.setReviewNote(null);
        return lessonRepository.save(lesson);
    }

    @Transactional
    public Lesson rejectLesson(String reviewerEmail, Long id, String note) {
        if (note == null || note.isBlank()) {
            throw new IllegalArgumentException("Vui long nhap ly do tu choi bai hoc");
        }
        Lesson lesson = requirePending(findLesson(id), "tu choi");
        lesson.setStatus(Lesson.Status.REJECTED);
        lesson.setReviewedBy(classAccessService.requireUser(reviewerEmail));
        lesson.setReviewedAt(LocalDateTime.now());
        lesson.setReviewNote(note.trim());
        return lessonRepository.save(lesson);
    }

    private Lesson requirePending(Lesson lesson, String action) {
        if (lesson.getStatus() != Lesson.Status.PENDING) {
            throw new IllegalStateException("Chi " + action + " duoc bai hoc dang cho duyet. Bai hoc nay dang o trang thai "
                    + statusLabel(lesson.getStatus()));
        }
        return lesson;
    }

    private static String statusLabel(Lesson.Status status) {
        return switch (status) {
            case PENDING -> "cho duyet";
            case APPROVED -> "da duyet";
            case REJECTED -> "bi tu choi";
        };
    }

    private static Lesson.Status parseStatus(String status) {
        if (status == null || status.isBlank() || status.equalsIgnoreCase("ALL")) return null;
        try {
            return Lesson.Status.valueOf(status.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Trang thai khong hop le: " + status
                    + " (chi nhan PENDING, APPROVED, REJECTED hoac ALL)");
        }
    }

    /**
     * Xoa bai hoc. Phai xoa tien do hoc tro den bai nay, go bai khoi cac lop va khoi cac tiet
     * trong thoi khoa bieu truoc, neu khong khoa ngoai lesson_progress.lesson_id /
     * class_lessons.lesson_id / class_schedules.lesson_id se chan lenh xoa.
     */
    @Transactional
    public void deleteLesson(Long id) {
        if (!lessonRepository.existsById(id)) {
            throw new RuntimeException("Lesson not found");
        }
        for (ClassRoom classRoom : classRoomRepository.findByLessons_Id(id)) {
            classRoom.getLessons().removeIf(l -> l.getId().equals(id));
        }
        // Tiet hoc van giu trong thoi khoa bieu, chi bo lien ket bai hoc.
        for (ClassSchedule slot : classScheduleRepository.findByLesson_Id(id)) {
            slot.setLesson(null);
        }
        lessonProgressRepository.deleteByLessonId(id);
        lessonRepository.deleteById(id);
    }

    private Lesson findLesson(Long id) {
        return lessonRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Lesson not found"));
    }
}
