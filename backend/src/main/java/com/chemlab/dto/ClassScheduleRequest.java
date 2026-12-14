package com.chemlab.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.DayOfWeek;
import java.time.LocalTime;

/**
 * Them / sua mot tiet trong thoi khoa bieu cua lop.
 * Gio nhan dang "HH:mm" hoac "HH:mm:ss" (vd. "07:00"); thu nhan MONDAY ... SUNDAY.
 */
@Data
public class ClassScheduleRequest {

    @NotNull(message = "Vui long chon thu trong tuan")
    private DayOfWeek dayOfWeek;

    @NotNull(message = "Vui long nhap gio bat dau")
    private LocalTime startTime;

    @NotNull(message = "Vui long nhap gio ket thuc")
    private LocalTime endTime;

    @NotBlank(message = "Tieu de tiet hoc khong duoc de trong")
    @Size(max = 255, message = "Tieu de tiet hoc toi da 255 ky tu")
    private String title;

    /** Bai hoc cua tiet (khong bat buoc): phai da duyet va da gan cho lop. */
    private Long lessonId;

    /** Giao vien dung lop (khong bat buoc): phai duoc phan cong vao lop. */
    private Long teacherId;

    @Size(max = 50, message = "Ten phong hoc toi da 50 ky tu")
    private String room;

    private String note;
}
