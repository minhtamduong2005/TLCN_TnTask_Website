package com.tntask.modules.meeting.dto;

import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Request DTO tạo và lên lịch cuộc họp mới trong Project (SRS Mục 3.8.2, FR-MEET-01).
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateMeetingRequest {

    @NotBlank(message = "Tiêu đề cuộc họp không được để trống")
    @Size(max = 255, message = "Tiêu đề tối đa 255 ký tự")
    private String title;

    @NotNull(message = "Thời gian họp không được để trống")
    private Instant scheduledTime;

    /**
     * Danh sách ID người dùng được mời tham gia (mặc định gợi ý toàn bộ thành viên Project).
     */
    @Size(max = 200, message = "Tối đa 200 người được mời")
    private List<UUID> invitedUserIds;
}
