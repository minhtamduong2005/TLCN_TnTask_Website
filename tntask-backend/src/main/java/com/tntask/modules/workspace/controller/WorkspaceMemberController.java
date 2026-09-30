package com.tntask.modules.workspace.controller;

import com.tntask.common.base.BaseResponse;
import com.tntask.common.security.UserPrincipal;
import com.tntask.modules.workspace.dto.ChangeRoleRequest;
import com.tntask.modules.workspace.dto.WorkspaceMemberResponse;
import com.tntask.modules.workspace.entity.WorkspaceRole;
import com.tntask.modules.workspace.service.WorkspaceMemberService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/workspaces/{workspaceId}")
@RequiredArgsConstructor
@Tag(name = "Workspace Members", description = "Các API quản lý thành viên Không gian làm việc")
public class WorkspaceMemberController {

    private final WorkspaceMemberService workspaceMemberService;

    @GetMapping("/members")
    @Operation(summary = "Quản lý danh sách thành viên (FR-WS-08)", description = "Lấy danh sách thành viên với bộ lọc tìm kiếm và phân trang")
    public ResponseEntity<BaseResponse<Page<WorkspaceMemberResponse>>> getMembers(
            @PathVariable UUID workspaceId,
            @AuthenticationPrincipal UserPrincipal currentUser,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) WorkspaceRole role
    ) {
        Page<WorkspaceMemberResponse> response = workspaceMemberService.getMembers(
                workspaceId, currentUser.getId(), page, size, keyword, role
        );
        return ResponseEntity.ok(BaseResponse.ok("Lấy danh sách thành viên thành công", response));
    }

    @PatchMapping("/members/{memberId}/role")
    @Operation(summary = "Thay đổi vai trò thành viên (FR-WS-09)", description = "Thay đổi vai trò thành viên (Chỉ OWNER; không thể tự hạ quyền nếu là Owner duy nhất)")
    public ResponseEntity<BaseResponse<WorkspaceMemberResponse>> changeRole(
            @PathVariable UUID workspaceId,
            @PathVariable UUID memberId,
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Valid @RequestBody ChangeRoleRequest request
    ) {
        WorkspaceMemberResponse response = workspaceMemberService.changeMemberRole(
                workspaceId, currentUser.getId(), memberId, request.role()
        );
        return ResponseEntity.ok(BaseResponse.ok("Cập nhật vai trò thành viên thành công", response));
    }

    @DeleteMapping("/members/{memberId}")
    @Operation(summary = "Loại bỏ thành viên khỏi Workspace (FR-WS-10)", description = "Loại bỏ một thành viên khỏi Workspace (Chuyển sang trạng thái REMOVED)")
    public ResponseEntity<BaseResponse<Void>> removeMember(
            @PathVariable UUID workspaceId,
            @PathVariable UUID memberId,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        workspaceMemberService.removeMember(workspaceId, currentUser.getId(), memberId);
        return ResponseEntity.ok(BaseResponse.ok("Đã loại bỏ thành viên khỏi Không gian làm việc", null));
    }

    @PostMapping("/leave")
    @Operation(summary = "Rời khỏi Workspace (FR-WS-11)", description = "Thành viên tự nguyện rời khỏi Workspace (Yêu cầu chuyển giao quyền nếu là Owner duy nhất)")
    public ResponseEntity<BaseResponse<Void>> leaveWorkspace(
            @PathVariable UUID workspaceId,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        workspaceMemberService.leaveWorkspace(workspaceId, currentUser.getId());
        return ResponseEntity.ok(BaseResponse.ok("Đã rời khỏi Không gian làm việc thành công", null));
    }
}
