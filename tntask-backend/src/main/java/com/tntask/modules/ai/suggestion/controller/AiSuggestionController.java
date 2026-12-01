package com.tntask.modules.ai.suggestion.controller;

import jakarta.validation.Valid;
import com.tntask.common.base.BaseResponse;
import com.tntask.common.security.UserPrincipal;
import com.tntask.modules.ai.extraction.service.AiExtractionService;
import com.tntask.modules.ai.suggestion.dto.AiSuggestionResponse;
import com.tntask.modules.ai.suggestion.dto.ConvertSuggestionRequest;
import com.tntask.modules.task.dto.TaskDetailResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@Tag(name = "AI Copilot & Extraction", description = "Các API trích xuất công việc tự động từ Chat / Họp và chuyển đổi thành Task (SRS Mục 3.9, FR-CHAT-06)")
public class AiSuggestionController {

    private final AiExtractionService aiExtractionService;

    @PostMapping("/chat/messages/{messageId}/extract-tasks")
    @Operation(summary = "Trích xuất công việc từ tin nhắn Chat bằng AI", description = "Phân tích ngữ cảnh tin nhắn và tạo các bản ghi AiSuggestion loại ACTION_ITEM")
    public ResponseEntity<BaseResponse<List<AiSuggestionResponse>>> extractTasksFromMessage(
            @PathVariable UUID messageId,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        List<AiSuggestionResponse> responses = aiExtractionService.extractActionItemsFromMessage(
                messageId, currentUser.getId()
        );
        return ResponseEntity.ok(BaseResponse.ok(responses));
    }

    @GetMapping("/chat/messages/{messageId}/suggestions")
    @Operation(summary = "Lấy danh sách các gợi ý AI đã trích xuất từ tin nhắn")
    public ResponseEntity<BaseResponse<List<AiSuggestionResponse>>> getSuggestionsForMessage(
            @PathVariable UUID messageId,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        List<AiSuggestionResponse> responses = aiExtractionService.getSuggestionsForMessage(
                messageId, currentUser.getId()
        );
        return ResponseEntity.ok(BaseResponse.ok(responses));
    }

    @PostMapping("/ai-suggestions/{id}/convert-to-task")
    @Operation(summary = "Phê duyệt gợi ý AI và tạo Task mới trong Dự án (FR-AI-17, FR-AI-18)", description = "Chuyển trạng thái sang ACCEPTED, hỗ trợ chỉnh sửa (Edit & " +
            "Accept) và ghi nhận liên kết truy vết ai_trace_link")
    public ResponseEntity<BaseResponse<TaskDetailResponse>> convertToTask(
            @PathVariable UUID id,
            @Valid @RequestBody(required = false) ConvertSuggestionRequest request,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        TaskDetailResponse taskDetail = aiExtractionService.convertSuggestionToTask(
                id, currentUser.getId(), request
        );
        return ResponseEntity.ok(BaseResponse.ok(taskDetail));
    }

    @PatchMapping("/ai-suggestions/{id}/reject")
    @Operation(summary = "Từ chối gợi ý AI")
    public ResponseEntity<BaseResponse<AiSuggestionResponse>> rejectSuggestion(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        AiSuggestionResponse response = aiExtractionService.rejectSuggestion(
                id, currentUser.getId()
        );
        return ResponseEntity.ok(BaseResponse.ok(response));
    }

    @PatchMapping("/ai-suggestions/{id}/restore")
    @Operation(summary = "Khôi phục đề xuất AI đã bị từ chối/bỏ qua về trạng thái chờ duyệt (PENDING)")
    public ResponseEntity<BaseResponse<AiSuggestionResponse>> restoreSuggestion(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        AiSuggestionResponse response = aiExtractionService.restoreSuggestion(
                id, currentUser.getId()
        );
        return ResponseEntity.ok(BaseResponse.ok("Khôi phục đề xuất thành công", response));
    }

    @PostMapping({"/meetings/{meetingId}/extract-signals", "/meetings/{meetingId}/ai-extract"})
    @Operation(summary = "Kích hoạt Meeting Intelligence trích xuất 6 nhóm tín hiệu từ Transcript (SRS Mục 3.9.3, FR-AI-06 -> FR-AI-09)",
            description = "Phân tích biên bản cuộc họp và trích xuất Action Item,Decision, Requirement, Blocker, Dependency, Risk kèm mốc thời gian")
    public ResponseEntity<BaseResponse<List<AiSuggestionResponse>>> extractSignalsFromMeeting(
            @PathVariable UUID meetingId,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        List<AiSuggestionResponse> responses = aiExtractionService.extractSignalsFromMeeting(
                meetingId, currentUser.getId()
        );
        return ResponseEntity.ok(BaseResponse.ok("Trích xuất tín hiệu cuộc họp thành công", responses));
    }

    @GetMapping({"/meetings/{meetingId}/suggestions", "/meetings/{meetingId}/ai-suggestions"})
    @Operation(summary = "Lấy danh sách các đề xuất AI đã trích xuất từ cuộc họp (FR-AI-10)")
    public ResponseEntity<BaseResponse<List<AiSuggestionResponse>>> getSuggestionsForMeeting(
            @PathVariable UUID meetingId,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        List<AiSuggestionResponse> responses = aiExtractionService.getSuggestionsForMeeting(
                meetingId, currentUser.getId()
        );
        return ResponseEntity.ok(BaseResponse.ok(responses));
    }
}
