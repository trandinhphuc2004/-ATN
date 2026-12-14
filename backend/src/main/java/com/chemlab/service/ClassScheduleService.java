package com.chemlab.service;

import com.chemlab.dto.ClassRoomDto;
import com.chemlab.dto.ClassScheduleDto;
import com.chemlab.dto.ClassScheduleRequest;
import com.chemlab.entity.ClassRoom;
import com.chemlab.entity.ClassSchedule;
import com.chemlab.entity.Lesson;
import com.chemlab.entity.User;
import com.chemlab.repository.ClassRoomRepository;
import com.chemlab.repository.ClassScheduleRepository;
import com.chemlab.repository.LessonRepository;
import com.chemlab.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;

/**
 * Thoi khoa bieu hang tuan cua lop.
 *  - Quan tri vien quan ly thoi khoa bieu cua moi lop; giao vien chi quan ly lop minh duoc phan cong;
 *    hoc sinh chi xem thoi khoa bieu cua lop minh (ClassAccessService).
 *  - Gio ket thuc phai sau gio bat dau; cac tiet cung lop cung ngay khong duoc chong gio.
 *  - Bai hoc gan vao tiet phai da duyet va da gan cho lop; giao vien phai duoc phan cong vao lop.
 */
@Service
public class ClassScheduleService {

    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");

    /** Thu Hai truoc, Chu Nhat sau cung; trong ngay xep theo gio bat dau. */
    private static final Comparator<ClassSchedule> WEEK_ORDER = Comparator
            .comparing(ClassSchedule::getDayOfWeek)
            .thenComparing(ClassSchedule::getStartTime)
            .thenComparing(ClassSchedule::getId);

    private final ClassScheduleRepository scheduleRepository;
    private final ClassRoomRepository classRoomRepository;
    private final LessonRepository lessonRepository;
    private final UserRepository userRepository;
    private final ClassAccessService classAccessService;

    public ClassScheduleService(ClassScheduleRepository scheduleRepository,
                                ClassRoomRepository classRoomRepository,
                                LessonRepository lessonRepository,
                                UserRepository userRepository,
                                ClassAccessService classAccessService) {
        this.scheduleRepository = scheduleRepository;
        this.classRoomRepository = classRoomRepository;
        this.lessonRepository = lessonRepository;
        this.userRepository = userRepository;
        this.classAccessService = classAccessService;
    }

    @Transactional(readOnly = true)
    public List<ClassScheduleDto> getClassSchedule(String email, Long classId) {
        User user = classAccessService.requireUser(email);
        findClass(classId);
        classAccessService.checkCanViewSchedule(user, classId);
        return toDtos(scheduleRepository.findByClassRoom_Id(classId), user);
    }

    /**
     * Thoi khoa bieu cua nguoi dang dang nhap:
     * hoc sinh -> lop cua minh; giao vien -> tat ca tiet cua cac lop duoc phan cong;
     * quan tri vien -> tat ca cac lop.
     */
    @Transactional(readOnly = true)
    public List<ClassScheduleDto> getMySchedule(String email) {
        User user = classAccessService.requireUser(email);
        List<ClassSchedule> slots = switch (user.getRole()) {
            case STUDENT -> user.getClassRoom() == null
                    ? List.of()
                    : scheduleRepository.findByClassRoom_Id(user.getClassRoom().getId());
            case TEACHER -> scheduleRepository.findByClassRoom_IdIn(
                    classRoomRepository.findByTeachers_IdOrderByNameAsc(user.getId()).stream()
                            .map(ClassRoom::getId).toList());
            case ADMIN -> scheduleRepository.findAll();
            default -> throw new org.springframework.security.access.AccessDeniedException(
                    "Vai tro cua ban khong xem duoc thoi khoa bieu");
        };
        return toDtos(slots, user);
    }

    /** Lua chon cho form: bai hoc da duyet da gan cho lop va giao vien duoc phan cong vao lop. */
    @Transactional(readOnly = true)
    public ClassScheduleDto.Options getOptions(String email, Long classId) {
        ClassRoom classRoom = findClass(classId);
        classAccessService.checkCanManageSchedule(classAccessService.requireUser(email), classId);
        return ClassScheduleDto.Options.builder()
                .classId(classRoom.getId())
                .className(classRoom.getName())
                .lessons(lessonRepository.findApprovedByClassId(classId).stream()
                        .map(ClassRoomDto.LessonItem::of).toList())
                .teachers(classRoom.getTeachers().stream()
                        .sorted(Comparator.comparing(User::getName))
                        .map(ClassRoomDto.Member::of).toList())
                .build();
    }

    @Transactional
    public ClassScheduleDto createSlot(String email, Long classId, ClassScheduleRequest request) {
        ClassRoom classRoom = findClass(classId);
        classAccessService.checkCanManageSchedule(classAccessService.requireUser(email), classId);
        ClassSchedule slot = new ClassSchedule();
        slot.setClassRoom(classRoom);
        apply(slot, classRoom, request);
        return ClassScheduleDto.of(scheduleRepository.save(slot), false);
    }

    @Transactional
    public ClassScheduleDto updateSlot(String email, Long classId, Long slotId, ClassScheduleRequest request) {
        ClassRoom classRoom = findClass(classId);
        classAccessService.checkCanManageSchedule(classAccessService.requireUser(email), classId);
        ClassSchedule slot = findSlot(classId, slotId);
        apply(slot, classRoom, request);
        return ClassScheduleDto.of(scheduleRepository.save(slot), false);
    }

    @Transactional
    public void deleteSlot(String email, Long classId, Long slotId) {
        findClass(classId);
        classAccessService.checkCanManageSchedule(classAccessService.requireUser(email), classId);
        scheduleRepository.delete(findSlot(classId, slotId));
    }

    /** Kiem tra du lieu roi gan vao tiet hoc (dung chung cho them moi va sua). */
    private void apply(ClassSchedule slot, ClassRoom classRoom, ClassScheduleRequest request) {
        LocalTime start = request.getStartTime();
        LocalTime end = request.getEndTime();
        if (!end.isAfter(start)) {
            throw new IllegalArgumentException("Gio ket thuc (" + end.format(HH_MM)
                    + ") phai sau gio bat dau (" + start.format(HH_MM) + ")");
        }
        checkNoOverlap(classRoom, slot.getId(), request.getDayOfWeek(), start, end);

        slot.setDayOfWeek(request.getDayOfWeek());
        slot.setStartTime(start);
        slot.setEndTime(end);
        slot.setTitle(request.getTitle().trim());
        slot.setLesson(resolveLesson(classRoom, request.getLessonId()));
        slot.setTeacher(resolveTeacher(classRoom, request.getTeacherId()));
        slot.setRoom(blankToNull(request.getRoom()));
        slot.setNote(blankToNull(request.getNote()));
    }

    /** Hai khoang [a1, a2) va [b1, b2) chong nhau khi a1 < b2 va b1 < a2 (tiet lien ke 07:45 - 07:45 khong tinh). */
    private void checkNoOverlap(ClassRoom classRoom, Long selfId, DayOfWeek day, LocalTime start, LocalTime end) {
        for (ClassSchedule other : scheduleRepository.findByClassRoom_IdAndDayOfWeek(classRoom.getId(), day)) {
            if (other.getId().equals(selfId)) continue;
            if (start.isBefore(other.getEndTime()) && other.getStartTime().isBefore(end)) {
                throw new IllegalArgumentException("Khung gio " + start.format(HH_MM) + " - " + end.format(HH_MM)
                        + " bi trung voi tiet \"" + other.getTitle() + "\" ("
                        + other.getStartTime().format(HH_MM) + " - " + other.getEndTime().format(HH_MM)
                        + ") cua lop " + classRoom.getName() + " vao " + dayLabel(day));
            }
        }
    }

    private Lesson resolveLesson(ClassRoom classRoom, Long lessonId) {
        if (lessonId == null) return null;
        Lesson lesson = lessonRepository.findById(lessonId)
                .orElseThrow(() -> new IllegalArgumentException("Bai hoc khong ton tai"));
        if (!lesson.isApproved()) {
            throw new IllegalArgumentException("Bai hoc \"" + lesson.getTitle()
                    + "\" chua duoc kiem duyet nen khong the xep vao thoi khoa bieu");
        }
        if (!classRoomRepository.existsByIdAndLessons_Id(classRoom.getId(), lessonId)) {
            throw new IllegalArgumentException("Bai hoc \"" + lesson.getTitle()
                    + "\" chua duoc gan cho lop " + classRoom.getName());
        }
        return lesson;
    }

    private User resolveTeacher(ClassRoom classRoom, Long teacherId) {
        if (teacherId == null) return null;
        User teacher = userRepository.findById(teacherId)
                .orElseThrow(() -> new IllegalArgumentException("Giao vien khong ton tai"));
        if (teacher.getRole() != User.Role.TEACHER) {
            throw new IllegalArgumentException("Tai khoan " + teacher.getEmail() + " khong phai giao vien");
        }
        if (!classRoomRepository.existsByIdAndTeachers_Id(classRoom.getId(), teacherId)) {
            throw new IllegalArgumentException("Giao vien " + teacher.getName()
                    + " khong duoc phan cong day lop " + classRoom.getName());
        }
        return teacher;
    }

    private List<ClassScheduleDto> toDtos(List<ClassSchedule> slots, User viewer) {
        boolean student = viewer.getRole() == User.Role.STUDENT;
        return slots.stream()
                .sorted(WEEK_ORDER)
                .map(s -> ClassScheduleDto.of(s, student))
                .toList();
    }

    private ClassRoom findClass(Long classId) {
        return classRoomRepository.findById(classId)
                .orElseThrow(() -> new RuntimeException("Class not found"));
    }

    private ClassSchedule findSlot(Long classId, Long slotId) {
        ClassSchedule slot = scheduleRepository.findById(slotId)
                .orElseThrow(() -> new RuntimeException("Khong tim thay tiet hoc"));
        if (!slot.getClassRoom().getId().equals(classId)) {
            throw new RuntimeException("Tiet hoc khong thuoc thoi khoa bieu cua lop nay");
        }
        return slot;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    static String dayLabel(DayOfWeek day) {
        return switch (day) {
            case MONDAY -> "Thu Hai";
            case TUESDAY -> "Thu Ba";
            case WEDNESDAY -> "Thu Tu";
            case THURSDAY -> "Thu Nam";
            case FRIDAY -> "Thu Sau";
            case SATURDAY -> "Thu Bay";
            case SUNDAY -> "Chu Nhat";
        };
    }
}
