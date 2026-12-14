package com.chemlab.controller;

import com.chemlab.dto.ClassScheduleDto;
import com.chemlab.dto.ClassScheduleRequest;
import com.chemlab.service.ClassScheduleService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Thoi khoa bieu cua lop.
 * SecurityConfig: GET cho ADMIN / TEACHER / STUDENT; POST / PUT / DELETE chi ADMIN / TEACHER.
 * Kiem tra theo lop (giao vien duoc phan cong, hoc sinh cua lop) nam trong ClassAccessService.
 */
@RestController
public class ClassScheduleController {

    private final ClassScheduleService scheduleService;

    public ClassScheduleController(ClassScheduleService scheduleService) {
        this.scheduleService = scheduleService;
    }

    @GetMapping("/api/classes/{classId}/schedule")
    public ResponseEntity<List<ClassScheduleDto>> getClassSchedule(@PathVariable Long classId,
                                                                   Authentication authentication) {
        return ResponseEntity.ok(scheduleService.getClassSchedule(authentication.getName(), classId));
    }

    /** Bai hoc da duyet cua lop va giao vien cua lop, dung cho form them / sua tiet. */
    @GetMapping("/api/classes/{classId}/schedule/options")
    public ResponseEntity<ClassScheduleDto.Options> getOptions(@PathVariable Long classId,
                                                               Authentication authentication) {
        return ResponseEntity.ok(scheduleService.getOptions(authentication.getName(), classId));
    }

    @PostMapping("/api/classes/{classId}/schedule")
    public ResponseEntity<ClassScheduleDto> createSlot(@PathVariable Long classId,
                                                       @Valid @RequestBody ClassScheduleRequest request,
                                                       Authentication authentication) {
        return ResponseEntity.ok(scheduleService.createSlot(authentication.getName(), classId, request));
    }

    @PutMapping("/api/classes/{classId}/schedule/{id}")
    public ResponseEntity<ClassScheduleDto> updateSlot(@PathVariable Long classId,
                                                       @PathVariable Long id,
                                                       @Valid @RequestBody ClassScheduleRequest request,
                                                       Authentication authentication) {
        return ResponseEntity.ok(scheduleService.updateSlot(authentication.getName(), classId, id, request));
    }

    @DeleteMapping("/api/classes/{classId}/schedule/{id}")
    public ResponseEntity<Map<String, String>> deleteSlot(@PathVariable Long classId,
                                                          @PathVariable Long id,
                                                          Authentication authentication) {
        scheduleService.deleteSlot(authentication.getName(), classId, id);
        return ResponseEntity.ok(Map.of("message", "Da xoa tiet hoc"));
    }

    /** Hoc sinh: lop cua minh; giao vien: cac lop duoc phan cong; quan tri vien: moi lop. */
    @GetMapping("/api/schedule/my")
    public ResponseEntity<List<ClassScheduleDto>> getMySchedule(Authentication authentication) {
        return ResponseEntity.ok(scheduleService.getMySchedule(authentication.getName()));
    }
}
