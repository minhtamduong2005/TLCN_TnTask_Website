package com.tntask.modules.workspace.service;

import com.tntask.common.exception.AppException;
import com.tntask.common.exception.ResourceNotFoundException;
import com.tntask.config.WebSocketSessionRegistry;
import com.tntask.modules.project.repository.ProjectMemberRepository;
import com.tntask.modules.task.repository.SubtaskRepository;
import com.tntask.modules.task.repository.TaskAssigneeRepository;
import com.tntask.modules.task.repository.TaskRepository;
import com.tntask.modules.workspace.dto.WorkspaceMemberResponse;
import com.tntask.modules.workspace.entity.MemberStatus;
import com.tntask.modules.workspace.entity.WorkspaceMember;
import com.tntask.modules.workspace.entity.WorkspaceRole;
import com.tntask.modules.workspace.repository.WorkspaceMemberRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class WorkspaceMemberService {

    private final WorkspaceMemberRepository workspaceMemberRepository;
    private final WorkspaceSecurityService workspaceSecurityService;
    private final TaskRepository taskRepository;
    private final TaskAssigneeRepository taskAssigneeRepository;
    private final SubtaskRepository subtaskRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final WebSocketSessionRegistry webSocketSessionRegistry;
    private final com.tntask.modules.notification.service.NotificationService notificationService;

    /**
     * FR-WS-08: Quản lý danh sách thành viên Workspace.
     */
    @Transactional(readOnly = true)
    public Page<WorkspaceMemberResponse> getMembers(
            UUID workspaceId,
            UUID userId,
            int page,
            int size,
            String keyword,
            WorkspaceRole role
    ) {
        workspaceSecurityService.requireActiveMember(workspaceId, userId);
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100));
        String searchPattern = (keyword != null && !keyword.trim().isEmpty())
                ? "%" + keyword.trim().toLowerCase() + "%"
                : null;

        Page<WorkspaceMember> members = workspaceMemberRepository.findMembersWithFilter(
                workspaceId,
                MemberStatus.ACTIVE,
                role,
                searchPattern,
                pageable
        );

        return members.map(m -> new WorkspaceMemberResponse(
                m.getId(),
                m.getUser().getId(),
                m.getUser().getFullName(),
                m.getUser().getEmail(),
                m.getUser().getAvatarUrl(),
                m.getRole(),
                m.getStatus(),
                m.getCreatedAt()
        ));
    }

    /**
     * FR-WS-09: Thay đổi vai trò thành viên trong Workspace (Chỉ OWNER).
     */
    @Transactional
    public WorkspaceMemberResponse changeMemberRole(
            UUID workspaceId,
            UUID actorId,
            UUID memberId,
            WorkspaceRole newRole
    ) {
        workspaceSecurityService.requireOwner(workspaceId, actorId);
        // #60: workspace bị tạm đình chỉ là chỉ đọc
        workspaceSecurityService.requireNotSuspended(workspaceId);

        WorkspaceMember targetMember = workspaceMemberRepository.findById(memberId)
                .filter(m -> m.getWorkspace().getId().equals(workspaceId))
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thành viên trong Không gian làm việc"));

        // #52: Chỉ đổi vai trò của thành viên đang hoạt động
        if (targetMember.getStatus() != MemberStatus.ACTIVE) {
            throw new AppException("Không thể thay đổi vai trò của thành viên không còn hoạt động", HttpStatus.BAD_REQUEST);
        }

        // BR-WS-01: Không thể tự hạ quyền nếu là OWNER duy nhất
        if (targetMember.getRole() == WorkspaceRole.OWNER && newRole != WorkspaceRole.OWNER) {
            long ownerCount = workspaceMemberRepository.countByWorkspaceIdAndRoleAndStatus(
                    workspaceId, WorkspaceRole.OWNER, MemberStatus.ACTIVE
            );
            if (ownerCount <= 1) {
                throw new AppException("Không thể hạ quyền vì đây là Chủ sở hữu (Owner) duy nhất của Không gian làm việc");
            }
        }

        WorkspaceRole oldRole = targetMember.getRole();
        targetMember.setRole(newRole);
        targetMember = workspaceMemberRepository.save(targetMember);
        // #45: báo cho người bị đổi vai trò
        if (oldRole != newRole && !targetMember.getUser().getId().equals(actorId)) {
            try {
                notificationService.createNotification(targetMember.getUser().getId(), "WORKSPACE_ROLE_CHANGED",
                        "Vai trò trong Không gian làm việc đã thay đổi",
                        "Vai trò của bạn trong \"" + targetMember.getWorkspace().getName() + "\" đã được đổi thành " + newRole,
                        "WORKSPACE", workspaceId);
            } catch (Exception e) {
                log.warn("Không gửi được thông báo đổi vai trò workspace: {}", e.getMessage());
            }
        }

        return new WorkspaceMemberResponse(
                targetMember.getId(),
                targetMember.getUser().getId(),
                targetMember.getUser().getFullName(),
                targetMember.getUser().getEmail(),
                targetMember.getUser().getAvatarUrl(),
                targetMember.getRole(),
                targetMember.getStatus(),
                targetMember.getCreatedAt()
        );
    }

    /**
     * FR-WS-10: Loại bỏ thành viên khỏi Workspace (status REMOVED).
     */
    @Transactional
    public void removeMember(UUID workspaceId, UUID actorId, UUID memberId) {
        WorkspaceMember actor = workspaceSecurityService.requireOwnerOrManager(workspaceId, actorId);
        // #60: workspace bị tạm đình chỉ là chỉ đọc
        workspaceSecurityService.requireNotSuspended(workspaceId);

        WorkspaceMember targetMember = workspaceMemberRepository.findById(memberId)
                .filter(m -> m.getWorkspace().getId().equals(workspaceId))
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thành viên trong Không gian làm việc"));

        if (targetMember.getStatus() == MemberStatus.REMOVED) {
            return;
        }

        // BR-WS-01: Không thể xóa OWNER duy nhất
        if (targetMember.getRole() == WorkspaceRole.OWNER) {
            long ownerCount = workspaceMemberRepository.countByWorkspaceIdAndRoleAndStatus(
                    workspaceId, WorkspaceRole.OWNER, MemberStatus.ACTIVE
            );
            if (ownerCount <= 1) {
                throw new AppException("Không thể xóa Chủ sở hữu duy nhất của Không gian làm việc");
            }
        }

        // Project Manager chỉ được loại bỏ Member, không được xóa PM khác hoặc Owner
        if (actor.getRole() == WorkspaceRole.PROJECT_MANAGER) {
            if (targetMember.getRole() != WorkspaceRole.PROJECT_MEMBER) {
                throw new AppException("Trưởng dự án chỉ có quyền loại bỏ Thành viên thông thường", HttpStatus.FORBIDDEN);
            }
        }

        targetMember.setStatus(MemberStatus.REMOVED);
        workspaceMemberRepository.save(targetMember);
        // BR-WS-03 (#2): Mất quyền ở mọi project của workspace; mời lại cũng không khôi phục
        projectMemberRepository.removeAllActiveByUserIdAndWorkspaceId(targetMember.getUser().getId(), workspaceId);
        // #50: đóng phiên WebSocket đang nghe topic của workspace (chạy sau commit)
        webSocketSessionRegistry.closeUserWorkspaceSessions(targetMember.getUser().getId(), workspaceId);

        // BR-WS-03: Đánh dấu tất cả Task chưa hoàn thành của thành viên bị loại
        // là cần phân công lại (needs_reassignment = TRUE), đồng thời gỡ gán khỏi các Task và Subtask chưa xong
        UUID removedUserId = targetMember.getUser().getId();
        int markedCount = taskRepository.markNeedsReassignmentByUserInWorkspace(removedUserId, workspaceId);
        taskAssigneeRepository.deleteUncompletedByUserIdAndWorkspaceId(removedUserId, workspaceId);
        subtaskRepository.unassignUncompletedByUserIdAndWorkspaceId(removedUserId, workspaceId);
        if (markedCount > 0) {
            log.info("[BR-WS-03] Đã đánh dấu {} Task cần phân công lại và gỡ gán thành viên {} khỏi workspace {}",
                    markedCount, removedUserId, workspaceId);
        }
    }

    /**
     * FR-WS-11: Rời khỏi Workspace (BR-WS-02).
     */
    @Transactional
    public void leaveWorkspace(UUID workspaceId, UUID userId) {
        WorkspaceMember member = workspaceSecurityService.requireActiveMember(workspaceId, userId);
        // #60: workspace bị tạm đình chỉ là chỉ đọc
        workspaceSecurityService.requireNotSuspended(workspaceId);

        // BR-WS-02: Workspace Owner không thể tự rời nếu chưa chuyển quyền sở hữu
        if (member.getRole() == WorkspaceRole.OWNER) {
            long ownerCount = workspaceMemberRepository.countByWorkspaceIdAndRoleAndStatus(
                    workspaceId, WorkspaceRole.OWNER, MemberStatus.ACTIVE
            );
            if (ownerCount <= 1) {
                throw new AppException("Bạn là Chủ sở hữu duy nhất. Vui lòng chuyển giao quyền Chủ sở hữu cho thành viên khác trước khi rời.");
            }
        }

        member.setStatus(MemberStatus.REMOVED);
        workspaceMemberRepository.save(member);
        // BR-WS-03 (#2): Mất quyền ở mọi project của workspace; mời lại cũng không khôi phục
        projectMemberRepository.removeAllActiveByUserIdAndWorkspaceId(userId, workspaceId);
        // #50: đóng phiên WebSocket đang nghe topic của workspace (chạy sau commit)
        webSocketSessionRegistry.closeUserWorkspaceSessions(userId, workspaceId);

        // BR-WS-03: Đánh dấu Task cần phân công lại sau khi rời Workspace và gỡ gán
        int markedCount = taskRepository.markNeedsReassignmentByUserInWorkspace(userId, workspaceId);
        taskAssigneeRepository.deleteUncompletedByUserIdAndWorkspaceId(userId, workspaceId);
        subtaskRepository.unassignUncompletedByUserIdAndWorkspaceId(userId, workspaceId);
        if (markedCount > 0) {
            log.info("[BR-WS-03] Đã đánh dấu {} Task cần phân công lại và gỡ gán sau khi user {} rời workspace {}",
                    markedCount, userId, workspaceId);
        }
    }
}
