package com.tntask.modules.workspace.controller;

import com.tntask.common.base.BaseResponse;
import com.tntask.common.security.UserPrincipal;
import com.tntask.modules.workspace.dto.InviteMemberRequest;
import com.tntask.modules.workspace.dto.WorkspaceDetailResponse;
import com.tntask.modules.workspace.dto.WorkspaceInvitationResponse;
import com.tntask.modules.workspace.service.WorkspaceInvitationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping
@RequiredArgsConstructor
@Tag(name = "Workspace Invitations", description = "Các API quản lý lời mời tham gia Không gian làm việc")
public class WorkspaceInvitationController {

    private final WorkspaceInvitationService workspaceInvitationService;

    @PostMapping("/workspaces/{workspaceId}/invitations")
    @Operation(summary = "Mời thành viên vào Workspace (FR-WS-06)", description = "Gửi lời mời tham gia qua Email với vai trò chỉ định (Chỉ OWNER hoặc PM)")
    public ResponseEntity<BaseResponse<WorkspaceInvitationResponse>> inviteMember(
            @PathVariable UUID workspaceId,
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Valid @RequestBody InviteMemberRequest request
    ) {
        WorkspaceInvitationResponse response = workspaceInvitationService.inviteMember(
                workspaceId, currentUser.getId(), request
        );
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.ok("Đã tạo và gửi lời mời thành công", response));
    }

    @GetMapping("/workspaces/{workspaceId}/invitations")
    @Operation(summary = "Xem danh sách lời mời đang chờ trong Workspace", description = "Dành cho OWNER hoặc PM xem các lời mời PENDING")
    public ResponseEntity<BaseResponse<List<WorkspaceInvitationResponse>>> getWorkspaceInvitations(
            @PathVariable UUID workspaceId,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        List<WorkspaceInvitationResponse> response = workspaceInvitationService.getWorkspacePendingInvitations(
                workspaceId, currentUser.getId()
        );
        return ResponseEntity.ok(BaseResponse.ok("Lấy danh sách lời mời thành công", response));
    }

    @GetMapping("/workspaces/invitations/me")
    @Operation(summary = "Xem danh sách lời mời gửi đến tài khoản của tôi (FR-WS-07)", description = "Người dùng xem các lời mời tham gia Workspace đang chờ phản hồi")
    public ResponseEntity<BaseResponse<List<WorkspaceInvitationResponse>>> getMyPendingInvitations(
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        List<WorkspaceInvitationResponse> response = workspaceInvitationService.getMyPendingInvitations(currentUser.getId());
        return ResponseEntity.ok(BaseResponse.ok("Lấy danh sách lời mời gửi đến bạn thành công", response));
    }

    @PostMapping("/workspaces/invitations/{token}/accept")
    @Operation(summary = "Chấp nhận lời mời tham gia Workspace (FR-WS-07)", description = "Chấp nhận lời mời để trở thành thành viên chính thức của Workspace")
    public ResponseEntity<BaseResponse<WorkspaceDetailResponse>> acceptInvitation(
            @PathVariable String token,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        WorkspaceDetailResponse response = workspaceInvitationService.acceptInvitation(token, currentUser.getId());
        return ResponseEntity.ok(BaseResponse.ok("Đã tham gia Không gian làm việc thành công", response));
    }

    @PostMapping("/workspaces/invitations/{token}/reject")
    @Operation(summary = "Từ chối lời mời tham gia Workspace (FR-WS-07)", description = "Từ chối lời mời tham gia Không gian làm việc")
    public ResponseEntity<BaseResponse<Void>> rejectInvitation(
            @PathVariable String token,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        workspaceInvitationService.rejectInvitation(token, currentUser.getId());
        return ResponseEntity.ok(BaseResponse.ok("Đã từ chối lời mời", null));
    }
}
