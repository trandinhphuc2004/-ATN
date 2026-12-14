package com.chemlab.controller;

import com.chemlab.dto.CreateLessonRequest;
import com.chemlab.dto.ReviewLessonRequest;
import com.chemlab.entity.Lesson;
import com.chemlab.service.LessonService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/lessons")
public class LessonController {

    private final LessonService lessonService;

    public LessonController(LessonService lessonService) {
        this.lessonService = lessonService;
    }

    // Hoc sinh chi nhan bai hoc DA DUYET da gan cho lop cua minh (xem LessonService.getVisibleLessons)
    @GetMapping
    public ResponseEntity<List<Lesson>> getAllLessons(@RequestParam(required = false) String title,
                                                      Authentication authentication) {
        if (title != null && !title.isEmpty()) {
            return ResponseEntity.ok(lessonService.searchLessonsByTitle(authentication.getName(), title));
        }
        return ResponseEntity.ok(lessonService.getAllLessons(authentication.getName()));
    }

    // ===== Kiem duyet bai hoc: chi CHECKER va ADMIN (SecurityConfig) =====
    // Khai bao truoc "/{id}" cho de doc; Spring uu tien duong dan co dinh "/review" hon "/{id}".

    /** Danh sach bai hoc theo trang thai: PENDING (mac dinh), APPROVED, REJECTED hoac ALL. */
    @GetMapping("/review")
    public ResponseEntity<List<Lesson>> getLessonsForReview(
            @RequestParam(required = false, defaultValue = "PENDING") String status) {
        return ResponseEntity.ok(lessonService.getLessonsForReview(status));
    }

    /** So bai hoc theo tung trang thai: { PENDING: n, APPROVED: n, REJECTED: n }. */
    @GetMapping("/review/counts")
    public ResponseEntity<Map<Lesson.Status, Long>> getReviewCounts() {
        return ResponseEntity.ok(lessonService.countByStatus());
    }

    @PutMapping("/{id}/approve")
    public ResponseEntity<Lesson> approveLesson(@PathVariable Long id, Authentication authentication) {
        return ResponseEntity.ok(lessonService.approveLesson(authentication.getName(), id));
    }

    /** Tu choi bai hoc, body { "note": "ly do" } - ly do la bat buoc. */
    @PutMapping("/{id}/reject")
    public ResponseEntity<Lesson> rejectLesson(@PathVariable Long id,
                                               @RequestBody(required = false) ReviewLessonRequest request,
                                               Authentication authentication) {
        String note = request == null ? null : request.getNote();
        return ResponseEntity.ok(lessonService.rejectLesson(authentication.getName(), id, note));
    }

    @GetMapping("/{id}")
    public ResponseEntity<Lesson> getLessonById(@PathVariable Long id, Authentication authentication) {
        return ResponseEntity.ok(lessonService.getLessonById(authentication.getName(), id));
    }

    @GetMapping("/topic/{topic}")
    public ResponseEntity<List<Lesson>> getLessonsByTopic(@PathVariable String topic,
                                                          Authentication authentication) {
        return ResponseEntity.ok(lessonService.getLessonsByTopic(authentication.getName(), topic));
    }

    @GetMapping("/difficulty/{difficulty}")
    public ResponseEntity<List<Lesson>> getLessonsByDifficulty(@PathVariable String difficulty,
                                                               Authentication authentication) {
        return ResponseEntity.ok(lessonService.getLessonsByDifficulty(authentication.getName(), difficulty));
    }

    // Tao moi / sua: bai hoc chuyen ve trang thai cho duyet (PENDING)
    @PostMapping
    public ResponseEntity<Lesson> createLesson(@Valid @RequestBody CreateLessonRequest request,
                                               Authentication authentication) {
        return ResponseEntity.ok(lessonService.createLesson(authentication.getName(), request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<Lesson> updateLesson(@PathVariable Long id,
                                               @RequestBody CreateLessonRequest request) {
        return ResponseEntity.ok(lessonService.updateLesson(id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, String>> deleteLesson(@PathVariable Long id) {
        lessonService.deleteLesson(id);
        return ResponseEntity.ok(Map.of("message", "Lesson deleted successfully"));
    }
}
