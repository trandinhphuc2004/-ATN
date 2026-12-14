package com.chemlab.repository;

import com.chemlab.entity.ClassSchedule;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.DayOfWeek;
import java.util.Collection;
import java.util.List;

public interface ClassScheduleRepository extends JpaRepository<ClassSchedule, Long> {

    List<ClassSchedule> findByClassRoom_Id(Long classId);

    List<ClassSchedule> findByClassRoom_IdIn(Collection<Long> classIds);

    /** Cac tiet cung lop, cung ngay: dung de kiem tra chong gio. */
    List<ClassSchedule> findByClassRoom_IdAndDayOfWeek(Long classId, DayOfWeek dayOfWeek);

    /** Dung de go lien ket truoc khi xoa bai hoc / tai khoan giao vien. */
    List<ClassSchedule> findByLesson_Id(Long lessonId);

    List<ClassSchedule> findByTeacher_Id(Long teacherId);

    void deleteByClassRoom_Id(Long classId);
}
