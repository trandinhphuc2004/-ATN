package com.chemlab.dto;

import com.chemlab.entity.ClassSchedule;
import com.chemlab.entity.Lesson;
import com.chemlab.entity.User;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;

/** Mot tiet trong thoi khoa bieu, tra ve cho frontend (khong tra thang entity). */
@Data @Builder
@NoArgsConstructor @AllArgsConstructor
public class ClassScheduleDto {
    private Long id;
    private Long classId;
    private String className;
    private DayOfWeek dayOfWeek;

    @JsonFormat(pattern = "HH:mm")
    private LocalTime startTime;

    @JsonFormat(pattern = "HH:mm")
    private LocalTime endTime;

    private String title;
    private Long lessonId;
    private String lessonTitle;
    private Long teacherId;
    private String teacherName;
    private String room;
    private String note;

    /**
     * @param hideUnapprovedLesson true voi hoc sinh: bai hoc da gan vao tiet nhung bi sua lai
     *                             (dang cho duyet lai) thi khong hien lien ket bai hoc.
     */
    public static ClassScheduleDto of(ClassSchedule s, boolean hideUnapprovedLesson) {
        Lesson lesson = s.getLesson();
        if (lesson != null && hideUnapprovedLesson && !lesson.isApproved()) {
            lesson = null;
        }
        User teacher = s.getTeacher();
        return ClassScheduleDto.builder()
                .id(s.getId())
                .classId(s.getClassRoom().getId())
                .className(s.getClassRoom().getName())
                .dayOfWeek(s.getDayOfWeek())
                .startTime(s.getStartTime())
                .endTime(s.getEndTime())
                .title(s.getTitle())
                .lessonId(lesson == null ? null : lesson.getId())
                .lessonTitle(lesson == null ? null : lesson.getTitle())
                .teacherId(teacher == null ? null : teacher.getId())
                .teacherName(teacher == null ? null : teacher.getName())
                .room(s.getRoom())
                .note(s.getNote())
                .build();
    }

    /** Lua chon cho form them tiet: bai hoc da duyet cua lop va giao vien cua lop. */
    @Data @Builder
    @NoArgsConstructor @AllArgsConstructor
    public static class Options {
        private Long classId;
        private String className;
        private List<ClassRoomDto.LessonItem> lessons;
        private List<ClassRoomDto.Member> teachers;
    }
}
