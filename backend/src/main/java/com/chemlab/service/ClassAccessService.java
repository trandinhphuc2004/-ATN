package com.chemlab.service;

import com.chemlab.entity.ClassRoom;
import com.chemlab.entity.Lesson;
import com.chemlab.entity.User;
import com.chemlab.repository.ClassRoomRepository;
import com.chemlab.repository.LessonRepository;
import com.chemlab.repository.UserRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

/**
 * Tap trung cac quy tac phan quyen theo lop:
 *  - Hoc sinh chi duoc hoc bai hoc DA DUYET va da gan vao lop cua minh,
 *    chi lam de thi da gan vao lop cua minh.
 *  - Giao vien chi xem duoc du lieu (diem, tien do, bai hoc) cua lop minh duoc phan cong.
 *  - Quan tri vien xem duoc moi lop.
 *  - Thoi khoa bieu: quan tri vien quan ly moi lop, giao vien quan ly lop minh duoc phan cong,
 *    hoc sinh chi xem thoi khoa bieu cua lop minh.
 */
@Service
public class ClassAccessService {

    private final UserRepository userRepository;
    private final ClassRoomRepository classRoomRepository;
    private final LessonRepository lessonRepository;

    public ClassAccessService(UserRepository userRepository, ClassRoomRepository classRoomRepository,
                              LessonRepository lessonRepository) {
        this.userRepository = userRepository;
        this.classRoomRepository = classRoomRepository;
        this.lessonRepository = lessonRepository;
    }

    public User requireUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));
    }

    public void checkCanViewClass(User user, Long classId) {
        if (user.getRole() == User.Role.ADMIN) return;
        if (user.getRole() == User.Role.TEACHER
                && classRoomRepository.existsByIdAndTeachers_Id(classId, user.getId())) return;
        throw new AccessDeniedException("Ban khong duoc phan cong vao lop nay nen khong xem duoc thong tin cua lop");
    }

    /** Hoc sinh: bai hoc phai da duoc duyet va da gan cho lop cua minh. Vai tro khac xem duoc moi bai. */
    public void checkCanAccessLesson(User user, Long lessonId) {
        if (user.getRole() != User.Role.STUDENT) return;
        ClassRoom classRoom = user.getClassRoom();
        if (classRoom == null || !classRoomRepository.existsByIdAndLessons_Id(classRoom.getId(), lessonId)) {
            throw new AccessDeniedException("Bai hoc nay chua duoc giao cho lop cua ban");
        }
        boolean approved = lessonRepository.findById(lessonId).map(Lesson::isApproved).orElse(false);
        if (!approved) {
            throw new AccessDeniedException("Bai hoc nay dang cho kiem duyet nen chua the xem");
        }
    }

    public void checkCanAccessExam(User user, Long examId) {
        if (user.getRole() != User.Role.STUDENT) return;
        ClassRoom classRoom = user.getClassRoom();
        if (classRoom == null || !classRoomRepository.existsByIdAndExams_Id(classRoom.getId(), examId)) {
            throw new AccessDeniedException("Bai kiem tra nay chua duoc giao cho lop cua ban");
        }
    }

    /** Xem thoi khoa bieu: quan tri vien, giao vien cua lop, hoc sinh cua lop. */
    public void checkCanViewSchedule(User user, Long classId) {
        switch (user.getRole()) {
            case ADMIN -> { return; }
            case TEACHER -> {
                if (classRoomRepository.existsByIdAndTeachers_Id(classId, user.getId())) return;
                throw new AccessDeniedException("Ban khong duoc phan cong vao lop nay nen khong xem duoc thoi khoa bieu cua lop");
            }
            case STUDENT -> {
                ClassRoom own = user.getClassRoom();
                if (own != null && own.getId().equals(classId)) return;
                throw new AccessDeniedException("Ban chi xem duoc thoi khoa bieu cua lop minh");
            }
            default -> throw new AccessDeniedException("Vai tro cua ban khong xem duoc thoi khoa bieu");
        }
    }

    /** Them / sua / xoa tiet hoc: quan tri vien (moi lop) hoac giao vien duoc phan cong vao lop. */
    public void checkCanManageSchedule(User user, Long classId) {
        if (user.getRole() == User.Role.ADMIN) return;
        if (user.getRole() == User.Role.TEACHER
                && classRoomRepository.existsByIdAndTeachers_Id(classId, user.getId())) return;
        throw new AccessDeniedException("Ban chi duoc quan ly thoi khoa bieu cua lop minh duoc phan cong");
    }
}
