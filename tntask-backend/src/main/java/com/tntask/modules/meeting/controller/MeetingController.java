package com.tntask.modules.meeting.controller;

import com.tntask.common.base.BaseResponse;
import com.tntask.common.security.UserPrincipal;
import com.tntask.modules.meeting.dto.CreateMeetingRequest;
import com.tntask.modules.meeting.dto.MeetingDetailResponse;
import com.tntask.modules.meeting.dto.MeetingJoinResponse;
import com.tntask.modules.meeting.dto.MeetingParticipantDto;
import com.tntask.modules.meeting.dto.MeetingResponse;
import com.tntask.modules.meeting.dto.MeetingTranscriptDto;
import com.tntask.modules.meeting.dto.SubmitTranscriptRequest;
import com.tntask.modules.meeting.dto.UpdateMeetingRequest;
import com.tntask.modules.meeting.entity.MeetingStatus;
import com.tntask.modules.meeting.dto.MeetingAudioUploadResponse;
import com.tntask.modules.meeting.service.MeetingAudioService;
import com.tntask.modules.meeting.service.MeetingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * Controller cung cấp REST API Quản lý Cuộc họp trực tuyến (SRS Mục 3.8, FR-MEET-01 -> FR-MEET-06).
 */
@RestController
@RequiredArgsConstructor
@Tag(name = "Meeting Management", description = "Các API lên lịch, tham gia, kết thúc và quản lý biên bản cuộc họp trực tuyến")
public class MeetingController {

    private final MeetingService meetingService;
    private final MeetingAudioService meetingAudioService;

    @PostMapping(value = "/meetings/{meetingId}/audio", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Gửi file ghi âm micro của mình (FR-MEET-05, BR-MEET-02)",
            description = "Mỗi lần vào phòng một file (webm/ogg/mp4, tối đa 15 MB, 30 phút); dùng để tạo biên bản tự động")
    public ResponseEntity<BaseResponse<MeetingAudioUploadResponse>> uploadAudio(
            @PathVariable UUID meetingId,
            @AuthenticationPrincipal UserPrincipal currentUser,
            @RequestPart("file") MultipartFile file,
            @RequestParam Long recordingStartedAt,
            @RequestParam Long durationMs
    ) {
        MeetingAudioUploadResponse response = meetingAudioService.uploadAudio(
                meetingId, file, recordingStartedAt, durationMs, currentUser.getId());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.ok("Đã nhận file ghi âm", response));
    }

    @PostMapping("/projects/{projectId}/meetings")
    @Operation(summary = "Tạo và lên lịch cuộc họp mới trong Dự án (FR-MEET-01)", description = "Lên lịch cuộc họp, tự sinh đường dẫn JaaS và gửi thông báo mời thành viên")
    public ResponseEntity<BaseResponse<MeetingResponse>> createMeeting(
            @PathVariable UUID projectId,
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Valid @RequestBody CreateMeetingRequest request
    ) {
        MeetingResponse response = meetingService.createMeeting(projectId, request, currentUser.getId());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.ok("Tạo cuộc họp thành công", response));
    }

    @GetMapping("/projects/{projectId}/meetings")
    @Operation(summary = "Lấy danh sách cuộc họp theo Dự án (FR-MEET-06)", description = "Xem lịch sử cuộc họp trong dự án, hỗ trợ lọc theo trạng thái SCHEDULED, ONGOING, ENDED, CANCELLED")
    public ResponseEntity<BaseResponse<List<MeetingResponse>>> getProjectMeetings(
            @PathVariable UUID projectId,
            @AuthenticationPrincipal UserPrincipal currentUser,
            @RequestParam(required = false) MeetingStatus status
    ) {
        List<MeetingResponse> response = meetingService.getProjectMeetings(projectId, status, currentUser.getId());
        return ResponseEntity.ok(BaseResponse.ok(response));
    }

    @GetMapping("/workspaces/{workspaceId}/meetings")
    @Operation(summary = "Lấy danh sách cuộc họp theo Không gian làm việc", description = "Tổng hợp toàn bộ cuộc họp sắp tới và gần đây trong Workspace")
    public ResponseEntity<BaseResponse<List<MeetingResponse>>> getWorkspaceMeetings(
            @PathVariable UUID workspaceId,
            @AuthenticationPrincipal UserPrincipal currentUser,
            @RequestParam(required = false) MeetingStatus status
    ) {
        List<MeetingResponse> response = meetingService.getWorkspaceMeetings(workspaceId, status, currentUser.getId());
        return ResponseEntity.ok(BaseResponse.ok(response));
    }

    @GetMapping("/meetings/{meetingId}")
    @Operation(summary = "Xem thông tin chi tiết cuộc họp", description = "Lấy thông tin phòng họp, danh sách người tham dự và trạng thái biên bản transcript")
    public ResponseEntity<BaseResponse<MeetingDetailResponse>> getMeetingDetail(
            @PathVariable UUID meetingId,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        MeetingDetailResponse response = meetingService.getMeetingDetail(meetingId, currentUser.getId());
        return ResponseEntity.ok(BaseResponse.ok(response));
    }

    @PutMapping("/meetings/{meetingId}")
    @Operation(summary = "Cập nhật thông tin cuộc họp", description = "Chỉnh sửa tiêu đề, thời gian lên lịch hoặc mời thêm thành viên (chỉ Organizer hoặc PM)")
    public ResponseEntity<BaseResponse<MeetingResponse>> updateMeeting(
            @PathVariable UUID meetingId,
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Valid @RequestBody UpdateMeetingRequest request
    ) {
        MeetingResponse response = meetingService.updateMeeting(meetingId, request, currentUser.getId());
        return ResponseEntity.ok(BaseResponse.ok("Cập nhật cuộc họp thành công", response));
    }

    @DeleteMapping("/meetings/{meetingId}")
    @Operation(summary = "Hủy cuộc họp", description = "Hủy bỏ cuộc họp đã lên lịch")
    public ResponseEntity<BaseResponse<Void>> cancelMeeting(
            @PathVariable UUID meetingId,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        meetingService.cancelMeeting(meetingId, currentUser.getId());
        return ResponseEntity.ok(BaseResponse.ok("Hủy cuộc họp thành công", null));
    }

    @PostMapping("/meetings/{meetingId}/join")
    @Operation(summary = "Tham gia cuộc họp (FR-MEET-02)", description = "Cập nhật trạng thái người tham gia và chuyển cuộc họp sang ONGOING")
    public ResponseEntity<BaseResponse<MeetingJoinResponse>> joinMeeting(
            @PathVariable UUID meetingId,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        MeetingJoinResponse response = meetingService.joinMeeting(meetingId, currentUser.getId());
        return ResponseEntity.ok(BaseResponse.ok("Tham gia phòng họp thành công", response));
    }

    @PostMapping("/meetings/{meetingId}/leave")
    @Operation(summary = "Rời phòng họp (FR-MEET-04)", description = "Ghi nhận thời điểm rời phòng (leftAt) của người tham gia")
    public ResponseEntity<BaseResponse<MeetingParticipantDto>> leaveMeeting(
            @PathVariable UUID meetingId,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        MeetingParticipantDto response = meetingService.leaveMeeting(meetingId, currentUser.getId());
        return ResponseEntity.ok(BaseResponse.ok("Đã rời phòng họp", response));
    }

    @DeleteMapping("/meetings/{meetingId}/participants/{userId}")
    @Operation(summary = "Gỡ người được mời (#41)", description = "Người tổ chức hoặc Trưởng dự án gỡ một người khỏi danh sách mời khi cuộc họp chưa bắt đầu")
    public ResponseEntity<BaseResponse<Void>> removeParticipant(
            @PathVariable UUID meetingId,
            @PathVariable UUID userId,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        meetingService.removeParticipant(meetingId, userId, currentUser.getId());
        return ResponseEntity.ok(BaseResponse.ok("Đã gỡ người khỏi danh sách mời", null));
    }

    @PostMapping("/meetings/{meetingId}/end")
    @Operation(summary = "Kết thúc cuộc họp (FR-MEET-04)", description = "Chuyển trạng thái cuộc họp sang ENDED và ghi nhận thời gian kết thúc thực tế")
    public ResponseEntity<BaseResponse<MeetingResponse>> endMeeting(
            @PathVariable UUID meetingId,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        MeetingResponse response = meetingService.endMeeting(meetingId, currentUser.getId());
        return ResponseEntity.ok(BaseResponse.ok("Đã kết thúc cuộc họp", response));
    }

    @PostMapping("/meetings/{meetingId}/transcript")
    @Operation(summary = "Nộp biên bản thoại Transcript (FR-MEET-05)", description = "Lưu trữ nội dung trao đổi dạng [mm:ss] sau khi cuộc họp kết thúc")
    public ResponseEntity<BaseResponse<MeetingTranscriptDto>> submitTranscript(
            @PathVariable UUID meetingId,
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Valid @RequestBody SubmitTranscriptRequest request
    ) {
        MeetingTranscriptDto response = meetingService.submitTranscript(meetingId, request, currentUser.getId());
        return ResponseEntity.ok(BaseResponse.ok("Đã cập nhật biên bản cuộc họp", response));
    }

    @GetMapping("/meetings/{meetingId}/transcript")
    @Operation(summary = "Xem biên bản thoại Transcript của cuộc họp", description = "Lấy nội dung biên bản trao đổi kèm mốc thời gian")
    public ResponseEntity<BaseResponse<MeetingTranscriptDto>> getTranscript(
            @PathVariable UUID meetingId,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        MeetingTranscriptDto response = meetingService.getTranscript(meetingId, currentUser.getId());
        return ResponseEntity.ok(BaseResponse.ok(response));
    }

    @PostMapping("/meetings/{meetingId}/transcript/reprocess")
    @Operation(summary = "Phân tích lại biên bản (FR-AI-06)",
            description = "Biên bản ghi âm lỗi: chạy lại chép lời; biên bản đã có (AI lỗi hoặc sửa tay): chạy lại phân tích AI. Chạy nền, kết quả báo qua WebSocket")
    public ResponseEntity<BaseResponse<MeetingTranscriptDto>> reprocessTranscript(
            @PathVariable UUID meetingId,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        MeetingTranscriptDto response = meetingService.reprocessTranscript(meetingId, currentUser.getId());
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(BaseResponse.ok("Đã đưa biên bản vào hàng chờ phân tích", response));
    }
}
