package com.tntask.modules.meeting.dto;

import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Request DTO nhập hoặc nộp biên bản thoại / transcript sau cuộc họp (SRS Mục 3.8.2, FR-MEET-05).
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubmitTranscriptRequest {

    @NotBlank(message = "Nội dung biên bản cuộc họp không được để trống")
    @Size(max = 100000, message = "Biên bản tối đa 100000 ký tự")
    private String content;
}
