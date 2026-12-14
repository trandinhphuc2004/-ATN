package com.chemlab.dto;

import lombok.Data;

/**
 * Noi dung kiem duyet bai hoc. Khi tu choi (PUT /api/lessons/{id}/reject) truong note
 * la ly do tu choi va bat buoc; kiem tra trong LessonService de tra loi tieng Viet ro rang.
 */
@Data
public class ReviewLessonRequest {
    private String note;
}
