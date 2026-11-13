package com.tntask.modules.workspace.service;

import com.tntask.common.exception.AppException;
import com.tntask.common.exception.ResourceNotFoundException;
import com.tntask.modules.auth.entity.User;
import com.tntask.modules.auth.repository.UserRepository;
import com.tntask.modules.auth.service.EmailService;
import com.tntask.modules.workspace.dto.InviteMemberRequest;
import com.tntask.modules.workspace.dto.WorkspaceDetailResponse;
import com.tntask.modules.workspace.dto.WorkspaceInvitationResponse;
import com.tntask.modules.workspace.entity.InvitationStatus;
import com.tntask.modules.workspace.entity.MemberStatus;
import com.tntask.modules.workspace.entity.Workspace;
import com.tntask.modules.workspace.entity.WorkspaceInvitation;
import com.tntask.modules.workspace.entity.WorkspaceMember;
import com.tntask.modules.workspace.entity.WorkspaceRole;
import com.tntask.modules.workspace.repository.WorkspaceInvitationRepository;
import com.tntask.modules.workspace.repository.WorkspaceMemberRepository;
import com.tntask.modules.workspace.repository.WorkspaceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class WorkspaceInvitationService {

    private final WorkspaceInvitationRepository workspaceInvitationRepository;
    private final WorkspaceRepository workspaceRepository;
    private final WorkspaceMemberRepository workspaceMemberRepository;
    private final UserRepository userRepository;
    private final WorkspaceSecurityService workspaceSecurityService;
    private final EmailService emailService;
    private final com.tntask.modules.notification.service.NotificationService notificationService;

    /**
     * FR-WS-06: Mời thành viên vào Workspace qua email (Trạng thái PENDING).
     */
    @Transactional
    public WorkspaceInvitationResponse inviteMember(UUID workspaceId, UUID inviterId, InviteMemberRequest request) {
        WorkspaceMember inviterMember = workspaceSecurityService.requireOwnerOrManager(workspaceId, inviterId);
        // #60: workspace bị tạm đình chỉ không mời thêm thành viên
        workspaceSecurityService.requireNotSuspended(workspaceId);
        Workspace workspace = inviterMember.getWorkspace();
        String targetEmail = request.email().trim().toLowerCase();

        if (request.role() == WorkspaceRole.OWNER) {
            throw new AppException("Không thể mời trực tiếp với vai trò Chủ sở hữu");
        }

        // Kiểm tra xem email này đã là thành viên ACTIVE trong workspace chưa
        Optional<User> existingUser = userRepository.findByEmail(targetEmail);
        if (existingUser.isPresent()) {
            boolean isMember = workspaceMemberRepository.existsByWorkspaceIdAndUserIdAndStatus(
                    workspaceId, existingUser.get().getId(), MemberStatus.ACTIVE
            );
            if (isMember) {
                throw new AppException("Người dùng với email này đã là thành viên của Không gian làm việc");
            }
        }

        // Kiểm tra xem đã có lời mời PENDING hay chưa
        Optional<WorkspaceInvitation> pendingOpt = workspaceInvitationRepository
                .findByWorkspaceIdAndEmailAndStatus(workspaceId, targetEmail, InvitationStatus.PENDING);

        WorkspaceInvitation invitation;
        if (pendingOpt.isPresent()) {
            invitation = pendingOpt.get();
            invitation.setRole(request.role());
            invitation.setExpiresAt(Instant.now().plus(7, ChronoUnit.DAYS));
            invitation.setToken(UUID.randomUUID().toString());
        } else {
            invitation = WorkspaceInvitation.builder()
                    .workspace(workspace)
                    .email(targetEmail)
                    .role(request.role())
                    .status(InvitationStatus.PENDING)
                    .token(UUID.randomUUID().toString())
                    .invitedBy(inviterMember.getUser())
                    .expiresAt(Instant.now().plus(7, ChronoUnit.DAYS))
                    .build();
        }

        invitation = workspaceInvitationRepository.save(invitation);

        // #45: email đã có tài khoản thì báo trong ứng dụng
        if (existingUser.isPresent()) {
            try {
                String inviter = inviterMember.getUser() != null ? inviterMember.getUser().getFullName() : "Một thành viên";
                notificationService.createNotification(existingUser.get().getId(), "WORKSPACE_INVITATION",
                        "Lời mời tham gia Không gian làm việc",
                        inviter + " đã mời bạn tham gia Không gian làm việc \"" + workspace.getName() + "\"",
                        "WORKSPACE_INVITATION", invitation.getId());
            } catch (Exception e) {
                log.warn("[WorkspaceInvitation] Không gửi được thông báo lời mời: {}", e.getMessage());
            }
        }

        // Gửi email lời mời tham gia Workspace
        try {
            String inviterName = (inviterMember.getUser() != null && inviterMember.getUser().getFullName() != null)
                    ? inviterMember.getUser().getFullName()
                    : "Một thành viên";
            emailService.sendWorkspaceInvitationEmail(
                    targetEmail,
                    inviterName,
                    workspace.getName(),
                    invitation.getRole(),
                    invitation.getToken()
            );
        } catch (Exception e) {
            log.error("[WorkspaceInvitation] Không thể gửi email lời mời đến {}: {}", targetEmail, e.getMessage());
        }

        return toInvitationResponse(invitation);
    }

    /**
     * Lấy danh sách các lời mời đang gửi trong Workspace (dành cho Owner/PM).
     */
    @Transactional(readOnly = true)
    public List<WorkspaceInvitationResponse> getWorkspacePendingInvitations(UUID workspaceId, UUID userId) {
        workspaceSecurityService.requireOwnerOrManager(workspaceId, userId);
        return workspaceInvitationRepository.findByWorkspaceIdAndStatus(workspaceId, InvitationStatus.PENDING)
                .stream()
                .map(this::toInvitationResponse)
                .toList();
    }

    /**
     * FR-WS-07: Xem danh sách các lời mời gửi đến tài khoản của tôi.
     */
    @Transactional(readOnly = true)
    public List<WorkspaceInvitationResponse> getMyPendingInvitations(UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng"));

        return workspaceInvitationRepository.findActiveInvitationsByEmail(user.getEmail(), InvitationStatus.PENDING)
                .stream()
                .map(this::toInvitationResponse)
                .toList();
    }

    /**
     * FR-WS-07: Chấp nhận lời mời tham gia Workspace.
     */
    @Transactional
    public WorkspaceDetailResponse acceptInvitation(String token, UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng"));

        WorkspaceInvitation invitation = workspaceInvitationRepository.findByToken(token)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy lời mời hoặc mã xác thực không hợp lệ"));

        if (invitation.getStatus() != InvitationStatus.PENDING) {
            throw new AppException("Lời mời này đã được xử lý trước đó");
        }

        if (invitation.isExpired()) {
            invitation.setStatus(InvitationStatus.EXPIRED);
            workspaceInvitationRepository.save(invitation);
            throw new AppException("Lời mời này đã hết hạn hiệu lực");
        }

        if (!invitation.getEmail().equalsIgnoreCase(user.getEmail())) {
            throw new AppException("Lời mời này không thuộc về tài khoản email của bạn");
        }

        Workspace workspace = workspaceRepository.findByIdAndDeletedAtIsNull(invitation.getWorkspace().getId())
                .orElseThrow(() -> new AppException("Không gian làm việc này không còn tồn tại"));
        // #60: không vào được workspace đang bị tạm đình chỉ (từ chối lời mời thì vẫn được)
        workspaceSecurityService.requireNotSuspended(workspace.getId());

        // Thêm hoặc kích hoạt lại thành viên
        Optional<WorkspaceMember> existingMemberOpt = workspaceMemberRepository
                .findByWorkspaceIdAndUserId(workspace.getId(), user.getId());

        WorkspaceMember member;
        if (existingMemberOpt.isPresent()) {
            member = existingMemberOpt.get();
            member.setStatus(MemberStatus.ACTIVE);
            member.setRole(invitation.getRole());
        } else {
            member = WorkspaceMember.builder()
                    .workspace(workspace)
                    .user(user)
                    .role(invitation.getRole())
                    .status(MemberStatus.ACTIVE)
                    .build();
        }
        workspaceMemberRepository.save(member);

        invitation.setStatus(InvitationStatus.ACCEPTED);
        workspaceInvitationRepository.save(invitation);

        long memberCount = workspaceMemberRepository.countByWorkspaceIdAndStatus(workspace.getId(), MemberStatus.ACTIVE);
        long projectCount = workspaceRepository.countProjectsByWorkspaceId(workspace.getId());

        return new WorkspaceDetailResponse(
                workspace.getId(),
                workspace.getName(),
                workspace.getDescription(),
                workspace.getAvatarUrl(),
                member.getRole(),
                memberCount,
                projectCount,
                workspace.getCreatedAt(),
                workspace.getUpdatedAt()
        );
    }

    /**
     * FR-WS-07: Từ chối lời mời tham gia Workspace.
     */
    @Transactional
    public void rejectInvitation(String token, UUID userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy người dùng"));

        WorkspaceInvitation invitation = workspaceInvitationRepository.findByToken(token)
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy lời mời"));

        if (invitation.getStatus() != InvitationStatus.PENDING) {
            throw new AppException("Lời mời này đã được xử lý trước đó");
        }

        if (!invitation.getEmail().equalsIgnoreCase(user.getEmail())) {
            throw new AppException("Lời mời này không thuộc về tài khoản email của bạn");
        }

        invitation.setStatus(InvitationStatus.REJECTED);
        workspaceInvitationRepository.save(invitation);
    }

    private WorkspaceInvitationResponse toInvitationResponse(WorkspaceInvitation invitation) {
        return new WorkspaceInvitationResponse(
                invitation.getId(),
                invitation.getWorkspace().getId(),
                invitation.getWorkspace().getName(),
                invitation.getWorkspace().getAvatarUrl(),
                invitation.getEmail(),
                invitation.getRole(),
                invitation.getStatus(),
                invitation.getToken(),
                invitation.getInvitedBy().getFullName(),
                invitation.getExpiresAt(),
                invitation.getCreatedAt()
        );
    }
}
