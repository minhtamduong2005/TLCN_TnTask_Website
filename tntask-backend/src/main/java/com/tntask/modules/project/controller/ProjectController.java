package com.tntask.modules.project.controller;

import com.tntask.common.base.BaseResponse;
import com.tntask.common.security.UserPrincipal;
import com.tntask.modules.project.dto.AddProjectMemberRequest;
import com.tntask.modules.project.dto.CreateProjectRequest;
import com.tntask.modules.project.dto.ProjectDetailResponse;
import com.tntask.modules.project.dto.ProjectMemberResponse;
import com.tntask.modules.project.dto.ProjectSummaryResponse;
import com.tntask.modules.project.dto.UpdateProjectMemberRoleRequest;
import com.tntask.modules.project.dto.UpdateProjectRequest;
import com.tntask.modules.project.entity.ProjectStatus;
import com.tntask.modules.project.service.ProjectService;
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
@Tag(name = "Project", description = "Các API phân hệ quản lý Dự án (SRS Mục 3.3, FR-PRJ-01 -> FR-PRJ-10)")
public class ProjectController {

    private final ProjectService projectService;

    // =========================================================================
    // WORKSPACE-SCOPED PROJECT ENDPOINTS
    // =========================================================================

    @PostMapping("/workspaces/{workspaceId}/projects")
    @Operation(summary = "Tạo Project mới trong Workspace (FR-PRJ-01)", description = "Người tạo tự động nhận vai trò PROJECT_MANAGER của dự án này")
    public ResponseEntity<BaseResponse<ProjectDetailResponse>> createProject(
            @PathVariable UUID workspaceId,
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Valid @RequestBody CreateProjectRequest request
    ) {
        ProjectDetailResponse response = projectService.createProject(workspaceId, currentUser.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.ok("Tạo Dự án thành công", response));
    }

    @GetMapping("/workspaces/{workspaceId}/projects")
    @Operation(summary = "Xem danh sách Project trong Workspace (FR-PRJ-02)", description = "Trả về danh sách dự án mà người dùng có quyền xem (hoặc tất cả nếu là Workspace Owner)")
    public ResponseEntity<BaseResponse<List<ProjectSummaryResponse>>> getWorkspaceProjects(
            @PathVariable UUID workspaceId,
            @AuthenticationPrincipal UserPrincipal currentUser,
            @RequestParam(required = false) ProjectStatus status
    ) {
        List<ProjectSummaryResponse> response = projectService.getWorkspaceProjects(workspaceId, currentUser.getId(), status);
        return ResponseEntity.ok(BaseResponse.ok("Lấy danh sách Dự án thành công", response));
    }

    // =========================================================================
    // PROJECT-SCOPED ENDPOINTS
    // =========================================================================

    @GetMapping("/projects/{id}")
    @Operation(summary = "Xem chi tiết Project (FR-PRJ-03, FR-PRJ-10)", description = "Lấy chi tiết dự án bao gồm thống kê công việc và danh sách thành viên")
    public ResponseEntity<BaseResponse<ProjectDetailResponse>> getProjectDetail(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        ProjectDetailResponse response = projectService.getProjectDetail(id, currentUser.getId());
        return ResponseEntity.ok(BaseResponse.ok("Lấy chi tiết Dự án thành công", response));
    }

    @PutMapping("/projects/{id}")
    @Operation(summary = "Cập nhật thông tin Project (FR-PRJ-04)", description = "Chỉnh sửa tên, mô tả, ngày bắt đầu/kết thúc, trạng thái")
    public ResponseEntity<BaseResponse<ProjectDetailResponse>> updateProject(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Valid @RequestBody UpdateProjectRequest request
    ) {
        ProjectDetailResponse response = projectService.updateProject(id, currentUser.getId(), request);
        return ResponseEntity.ok(BaseResponse.ok("Cập nhật Dự án thành công", response));
    }

    @PatchMapping("/projects/{id}/archive")
    @Operation(summary = "Lưu trữ Project (FR-PRJ-05)", description = "Chuyển trạng thái dự án sang ARCHIVED")
    public ResponseEntity<BaseResponse<ProjectDetailResponse>> archiveProject(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        ProjectDetailResponse response = projectService.archiveProject(id, currentUser.getId());
        return ResponseEntity.ok(BaseResponse.ok("Lưu trữ Dự án thành công", response));
    }

    @PatchMapping("/projects/{id}/unarchive")
    @Operation(summary = "Khôi phục Project đã lưu trữ", description = "Chuyển trạng thái dự án trở lại ACTIVE")
    public ResponseEntity<BaseResponse<ProjectDetailResponse>> unarchiveProject(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        ProjectDetailResponse response = projectService.unarchiveProject(id, currentUser.getId());
        return ResponseEntity.ok(BaseResponse.ok("Khôi phục Dự án thành công", response));
    }

    @DeleteMapping("/projects/{id}")
    @Operation(summary = "Xóa Project (FR-PRJ-06)", description = "Xóa mềm dự án (Chỉ PM của dự án hoặc Workspace Owner)")
    public ResponseEntity<BaseResponse<Void>> deleteProject(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        projectService.deleteProject(id, currentUser.getId());
        return ResponseEntity.ok(BaseResponse.ok("Đã xóa Dự án thành công", null));
    }

    // =========================================================================
    // PROJECT MEMBERS ENDPOINTS
    // =========================================================================

    @GetMapping("/projects/{id}/members")
    @Operation(summary = "Xem danh sách thành viên Project (FR-PRJ-08)", description = "Lấy danh sách thành viên đang hoạt động trong dự án")
    public ResponseEntity<BaseResponse<List<ProjectMemberResponse>>> getProjectMembers(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        List<ProjectMemberResponse> response = projectService.getProjectMembers(id, currentUser.getId());
        return ResponseEntity.ok(BaseResponse.ok("Lấy danh sách thành viên thành công", response));
    }

    @PostMapping("/projects/{id}/members")
    @Operation(summary = "Thêm thành viên vào Project từ Workspace (FR-PRJ-07, BR-PRJ-02)", description = "Thêm người dùng thuộc Workspace vào dự án")
    public ResponseEntity<BaseResponse<ProjectMemberResponse>> addMember(
            @PathVariable UUID id,
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Valid @RequestBody AddProjectMemberRequest request
    ) {
        ProjectMemberResponse response = projectService.addMember(id, currentUser.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.ok("Thêm thành viên vào Dự án thành công", response));
    }

    @PatchMapping("/projects/{id}/members/{memberId}/role")
    @Operation(summary = "Thay đổi vai trò thành viên trong Project (FR-PRJ-08, BR-PRJ-01)", description = "Chuyển đổi giữa PROJECT_MANAGER và PROJECT_MEMBER")
    public ResponseEntity<BaseResponse<ProjectMemberResponse>> updateMemberRole(
            @PathVariable UUID id,
            @PathVariable UUID memberId,
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Valid @RequestBody UpdateProjectMemberRoleRequest request
    ) {
        ProjectMemberResponse response = projectService.updateMemberRole(id, currentUser.getId(), memberId, request);
        return ResponseEntity.ok(BaseResponse.ok("Cập nhật vai trò thành viên thành công", response));
    }

    @DeleteMapping("/projects/{id}/members/{memberId}")
    @Operation(summary = "Loại bỏ thành viên khỏi Project (FR-PRJ-09, BR-PRJ-03)", description = "Loại bỏ thành viên và đánh dấu needs_reassignment cho các task của họ")
    public ResponseEntity<BaseResponse<Void>> removeMember(
            @PathVariable UUID id,
            @PathVariable UUID memberId,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        projectService.removeMember(id, currentUser.getId(), memberId);
        return ResponseEntity.ok(BaseResponse.ok("Đã loại bỏ thành viên khỏi Dự án", null));
    }
}
