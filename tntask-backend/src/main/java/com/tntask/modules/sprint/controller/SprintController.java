package com.tntask.modules.sprint.controller;

import com.tntask.common.base.BaseResponse;
import com.tntask.common.security.UserPrincipal;
import com.tntask.modules.sprint.dto.CompleteSprintRequest;
import com.tntask.modules.sprint.dto.CreateSprintRequest;
import com.tntask.modules.sprint.dto.QuickCreateTaskRequest;
import com.tntask.modules.sprint.dto.SprintDetailResponse;
import com.tntask.modules.sprint.dto.SprintProgressResponse;
import com.tntask.modules.sprint.dto.SprintSummaryResponse;
import com.tntask.modules.sprint.dto.SprintTaskResponse;
import com.tntask.modules.sprint.dto.UpdateSprintRequest;
import com.tntask.modules.sprint.entity.SprintStatus;
import com.tntask.modules.sprint.service.SprintService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@Tag(name = "Sprint", description = "Các API phân hệ quản lý Sprint (SRS Mục 3.4, FR-SPR-01 -> FR-SPR-08)")
public class SprintController {

    private final SprintService sprintService;

    // =========================================================================
    // SPRINT CRUD & LIFECYCLE
    // =========================================================================

    @PostMapping("/projects/{projectId}/sprints")
    @Operation(summary = "Tạo Sprint mới (FR-SPR-01)", description = "Chỉ Project Manager hoặc Workspace Owner được tạo")
    public ResponseEntity<BaseResponse<SprintDetailResponse>> createSprint(
            @PathVariable UUID projectId,
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Valid @RequestBody CreateSprintRequest request
    ) {
        SprintDetailResponse response = sprintService.createSprint(projectId, currentUser.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.ok("Tạo Sprint thành công", response));
    }

    @GetMapping("/projects/{projectId}/sprints")
    @Operation(summary = "Xem danh sách Sprint của Project (FR-SPR-02)", description = "Lọc theo trạng thái tùy chọn (PLANNED, ACTIVE, COMPLETED)")
    public ResponseEntity<BaseResponse<List<SprintSummaryResponse>>> getProjectSprints(
            @PathVariable UUID projectId,
            @RequestParam(required = false) SprintStatus status,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        List<SprintSummaryResponse> response = sprintService.getProjectSprints(projectId, currentUser.getId(), status);
        return ResponseEntity.ok(BaseResponse.ok("Lấy danh sách Sprint thành công", response));
    }

    @GetMapping("/sprints/{sprintId}")
    @Operation(summary = "Xem chi tiết Sprint (FR-SPR-03)", description = "Bao gồm mục tiêu, ngày tháng, danh sách Task và thống kê trạng thái")
    public ResponseEntity<BaseResponse<SprintDetailResponse>> getSprintDetail(
            @PathVariable UUID sprintId,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        SprintDetailResponse response = sprintService.getSprintDetail(sprintId, currentUser.getId());
        return ResponseEntity.ok(BaseResponse.ok("Lấy chi tiết Sprint thành công", response));
    }

    @PutMapping("/sprints/{sprintId}")
    @Operation(summary = "Cập nhật thông tin Sprint (FR-SPR-04)", description = "Chỉnh sửa tên, mục tiêu, ngày bắt đầu và kết thúc")
    public ResponseEntity<BaseResponse<SprintSummaryResponse>> updateSprint(
            @PathVariable UUID sprintId,
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Valid @RequestBody UpdateSprintRequest request
    ) {
        SprintSummaryResponse response = sprintService.updateSprint(sprintId, currentUser.getId(), request);
        return ResponseEntity.ok(BaseResponse.ok("Cập nhật Sprint thành công", response));
    }

    @PatchMapping("/sprints/{sprintId}/start")
    @Operation(summary = "Bắt đầu Sprint (FR-SPR-05)", description = "Chuyển từ PLANNED sang ACTIVE (duy nhất 1 Sprint Active tại 1 thời điểm)")
    public ResponseEntity<BaseResponse<SprintSummaryResponse>> startSprint(
            @PathVariable UUID sprintId,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        SprintSummaryResponse response = sprintService.startSprint(sprintId, currentUser.getId());
        return ResponseEntity.ok(BaseResponse.ok("Bắt đầu Sprint thành công", response));
    }

    @PatchMapping("/sprints/{sprintId}/complete")
    @Operation(summary = "Kết thúc Sprint (FR-SPR-06)", description = "Chuyển từ ACTIVE sang COMPLETED; các Task dở dang được chuyển về Backlog hoặc Sprint tiếp theo")
    public ResponseEntity<BaseResponse<SprintSummaryResponse>> completeSprint(
            @PathVariable UUID sprintId,
            @AuthenticationPrincipal UserPrincipal currentUser,
            @RequestBody(required = false) CompleteSprintRequest request
    ) {
        SprintSummaryResponse response = sprintService.completeSprint(sprintId, currentUser.getId(), request);
        return ResponseEntity.ok(BaseResponse.ok("Kết thúc Sprint thành công", response));
    }

    @DeleteMapping("/sprints/{sprintId}")
    @Operation(summary = "Xóa Sprint (FR-SPR-07)", description = "Toàn bộ Task thuộc Sprint bị xóa được đưa an toàn về Backlog")
    public ResponseEntity<BaseResponse<Void>> deleteSprint(
            @PathVariable UUID sprintId,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        sprintService.deleteSprint(sprintId, currentUser.getId());
        return ResponseEntity.ok(BaseResponse.ok("Xóa Sprint thành công", null));
    }

    @GetMapping("/sprints/{sprintId}/progress")
    @Operation(summary = "Theo dõi tiến độ Sprint thời gian thực (FR-SPR-08)", description = "Số task theo trạng thái, tỷ lệ hoàn thành %, số ngày còn lại")
    public ResponseEntity<BaseResponse<SprintProgressResponse>> getSprintProgress(
            @PathVariable UUID sprintId,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        SprintProgressResponse response = sprintService.getSprintProgress(sprintId, currentUser.getId());
        return ResponseEntity.ok(BaseResponse.ok("Lấy tiến độ Sprint thành công", response));
    }

    // =========================================================================
    // SPRINT & BACKLOG TASK ASSIGNMENT
    // =========================================================================

    @GetMapping("/projects/{projectId}/backlog")
    @Operation(summary = "Xem danh sách Task trong Backlog", description = "Các task chưa gán vào Sprint nào")
    public ResponseEntity<BaseResponse<List<SprintTaskResponse>>> getProjectBacklog(
            @PathVariable UUID projectId,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        List<SprintTaskResponse> response = sprintService.getProjectBacklog(projectId, currentUser.getId());
        return ResponseEntity.ok(BaseResponse.ok("Lấy danh sách Backlog thành công", response));
    }

    @PostMapping("/sprints/{sprintId}/tasks/{taskId}")
    @Operation(summary = "Gán Task vào Sprint", description = "Đưa một task từ Backlog hoặc Sprint khác vào Sprint này")
    public ResponseEntity<BaseResponse<Void>> assignTaskToSprint(
            @PathVariable UUID sprintId,
            @PathVariable UUID taskId,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        sprintService.assignTaskToSprint(sprintId, taskId, currentUser.getId());
        return ResponseEntity.ok(BaseResponse.ok("Đã gán Task vào Sprint thành công", null));
    }

    @DeleteMapping("/sprints/{sprintId}/tasks/{taskId}")
    @Operation(summary = "Đưa Task ra khỏi Sprint về Backlog", description = "Gỡ task khỏi Sprint và trả về Backlog")
    public ResponseEntity<BaseResponse<Void>> removeTaskFromSprint(
            @PathVariable UUID sprintId,
            @PathVariable UUID taskId,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        sprintService.removeTaskFromSprint(sprintId, taskId, currentUser.getId());
        return ResponseEntity.ok(BaseResponse.ok("Đã đưa Task về Backlog thành công", null));
    }

    @PostMapping("/projects/{projectId}/tasks/quick")
    @Operation(summary = "Tạo nhanh Task vào Sprint hoặc Backlog", description = "Hỗ trợ chuẩn bị dữ liệu cho Sprint và Backlog")
    public ResponseEntity<BaseResponse<SprintTaskResponse>> quickCreateTask(
            @PathVariable UUID projectId,
            @RequestParam(required = false) UUID sprintId,
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Valid @RequestBody QuickCreateTaskRequest request
    ) {
        SprintTaskResponse response = sprintService.quickCreateTask(projectId, sprintId, currentUser.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.ok("Tạo Task thành công", response));
    }
}
