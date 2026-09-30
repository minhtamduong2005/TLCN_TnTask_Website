package com.tntask.modules.workspace.controller;

import com.tntask.common.base.BaseResponse;
import com.tntask.common.security.UserPrincipal;
import com.tntask.modules.workspace.dto.CreateWorkspaceRequest;
import com.tntask.modules.workspace.dto.UpdateWorkspaceRequest;
import com.tntask.modules.workspace.dto.WorkspaceDetailResponse;
import com.tntask.modules.workspace.dto.WorkspaceSummaryResponse;
import com.tntask.modules.workspace.service.WorkspaceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/workspaces")
@RequiredArgsConstructor
@Tag(name = "Workspace", description = "Các API quản lý Không gian làm việc (Phân hệ 3.2)")
public class WorkspaceController {

    private final WorkspaceService workspaceService;

    @PostMapping
    @Operation(summary = "Tạo Workspace mới (FR-WS-01)", description = "Người dùng tạo Workspace mới; người tạo tự động nhận vai trò OWNER")
    public ResponseEntity<BaseResponse<WorkspaceDetailResponse>> createWorkspace(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Valid @RequestBody CreateWorkspaceRequest request
    ) {
        WorkspaceDetailResponse response = workspaceService.createWorkspace(currentUser.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.ok("Tạo Không gian làm việc thành công", response));
    }

    @GetMapping
    @Operation(summary = "Lấy danh sách Workspace của tôi (FR-WS-02)", description = "Trả về toàn bộ Workspace mà người dùng đang tham gia")
    public ResponseEntity<BaseResponse<List<WorkspaceSummaryResponse>>> getUserWorkspaces(
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        List<WorkspaceSummaryResponse> response = workspaceService.getUserWorkspaces(currentUser.getId());
        return ResponseEntity.ok(BaseResponse.ok("Lấy danh sách Không gian làm việc thành công", response));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Xem chi tiết Workspace (FR-WS-03)", description = "Xem thông tin chi tiết một Không gian làm việc cụ thể")
    public ResponseEntity<BaseResponse<WorkspaceDetailResponse>> getWorkspaceDetail(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable UUID id
    ) {
        WorkspaceDetailResponse response = workspaceService.getWorkspaceDetail(id, currentUser.getId());
        return ResponseEntity.ok(BaseResponse.ok("Lấy chi tiết Không gian làm việc thành công", response));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Cập nhật thông tin Workspace (FR-WS-04)", description = "Chỉnh sửa tên, mô tả, ảnh đại diện (Chỉ OWNER hoặc PM)")
    public ResponseEntity<BaseResponse<WorkspaceDetailResponse>> updateWorkspace(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable UUID id,
            @Valid @RequestBody UpdateWorkspaceRequest request
    ) {
        WorkspaceDetailResponse response = workspaceService.updateWorkspace(id, currentUser.getId(), request);
        return ResponseEntity.ok(BaseResponse.ok("Cập nhật Không gian làm việc thành công", response));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Xóa Workspace (FR-WS-05)", description = "Xóa mềm Workspace (Chỉ duy nhất OWNER)")
    public ResponseEntity<BaseResponse<Void>> deleteWorkspace(
            @AuthenticationPrincipal UserPrincipal currentUser,
            @PathVariable UUID id
    ) {
        workspaceService.deleteWorkspace(id, currentUser.getId());
        return ResponseEntity.ok(BaseResponse.ok("Đã xóa Không gian làm việc thành công", null));
    }
}
