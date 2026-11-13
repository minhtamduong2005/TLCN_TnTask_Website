package com.tntask.modules.project.service;

import com.tntask.common.exception.AppException;
import com.tntask.modules.project.entity.Project;
import com.tntask.modules.project.entity.ProjectMember;
import com.tntask.modules.project.entity.ProjectMemberStatus;
import com.tntask.modules.project.entity.ProjectRole;
import com.tntask.modules.project.entity.ProjectStatus;
import com.tntask.modules.workspace.entity.Workspace;
import com.tntask.modules.project.repository.ProjectMemberRepository;
import com.tntask.modules.project.repository.ProjectRepository;
import com.tntask.modules.workspace.entity.WorkspaceRole;
import com.tntask.modules.workspace.service.WorkspaceSecurityService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import com.tntask.modules.project.repository.ProjectWriteState;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * ProjectSecurityService — kiểm soát quyền truy cập theo ranh giới Project (SRS 3.3, BR-ACL-02, BR-ACL-04, BR-ACL-05).
 */
@Service
@RequiredArgsConstructor
public class ProjectSecurityService {

    private static final String DEFAULT_SUSPENSION_REASON = "Vi phạm quy định";

    private final ProjectMemberRepository projectMemberRepository;
    private final WorkspaceSecurityService workspaceSecurityService;
    private final ProjectRepository projectRepository;

    /**
     * BR-WS-04 / FR-PRJ-06: Lấy Project theo id, chặn khi project hoặc workspace chứa nó đã bị xóa.
     * Mọi đường tra project (kể cả từ id con: sprint, task, message, meeting...) phải đi qua hàm này.
     * Chỉ tra cứu, không kiểm tra thành viên.
     */
    public Project getAccessibleProject(UUID projectId) {
        return projectRepository.findAccessibleById(projectId)
                .orElseThrow(() -> new AppException("Không tìm thấy Dự án hoặc dự án đã bị xóa", HttpStatus.NOT_FOUND));
    }

    /**
     * #8 / #60: Chặn thao tác ghi khi Workspace bị Quản trị viên hệ thống tạm đình chỉ (createProject).
     * Ủy quyền cho WorkspaceSecurityService, đọc trạng thái có khóa hàng.
     */
    public void requireWorkspaceNotSuspended(Workspace workspace) {
        workspaceSecurityService.requireNotSuspended(workspace.getId());
    }

    /**
     * #8 / #62: Chặn thao tác ghi khi Project hoặc Workspace chứa nó bị tạm đình chỉ.
     * Dùng cho thao tác vẫn được phép trên dự án đã lưu trữ (removeMember, kết thúc họp...).
     * Đọc trạng thái mới nhất từ DB và khóa FOR SHARE dòng project + workspace đến hết giao dịch.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void requireNotSuspended(Project project) {
        checkSuspension(lockState(project, false));
    }

    /** #62: như requireNotSuspended, khóa FOR UPDATE dòng project — cho thao tác sửa chính dòng project (archive/unarchive/delete). */
    @Transactional(propagation = Propagation.MANDATORY)
    public void requireNotSuspendedForUpdate(Project project) {
        checkSuspension(lockState(project, true));
    }

    /**
     * #8 / BR-PRJ-04 / #62: Mọi thao tác ghi trên Project — chặn khi bị tạm đình chỉ hoặc đã lưu trữ (Archived).
     * Tạm đình chỉ = chỉ đọc: thao tác đọc không gọi hàm này. Đọc trạng thái có khóa hàng (FOR SHARE).
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void requireWritable(Project project) {
        checkWritable(lockState(project, false));
    }

    /** #62: như requireWritable, khóa FOR UPDATE dòng project — cho thao tác sửa chính dòng project (updateProject). */
    @Transactional(propagation = Propagation.MANDATORY)
    public void requireWritableForUpdate(Project project) {
        checkWritable(lockState(project, true));
    }

    /**
     * #62: kiểm tra nhanh trên entity, không khóa — chỉ để fail-fast trước việc tốn thời gian (gọi Gemini).
     * Vẫn phải gọi requireWritable trước khi ghi.
     */
    public void precheckWritable(Project project) {
        Workspace ws = project.getWorkspace();
        checkWritable(new EntityWriteState(project.getStatus() != null ? project.getStatus().name() : null,
                project.isSuspended(), project.getSuspensionReason(),
                ws != null && ws.isSuspended(), ws != null ? ws.getSuspensionReason() : null));
    }

    private record EntityWriteState(String getStatus, Boolean getProjectSuspended, String getProjectSuspensionReason,
                                    Boolean getWorkspaceSuspended, String getWorkspaceSuspensionReason)
            implements ProjectWriteState {}

    private ProjectWriteState lockState(Project project, boolean forUpdate) {
        return (forUpdate ? projectRepository.lockWriteStateForUpdate(project.getId())
                : projectRepository.lockWriteState(project.getId()))
                .orElseThrow(() -> new AppException("Không tìm thấy Dự án hoặc dự án đã bị xóa", HttpStatus.NOT_FOUND));
    }

    private void checkSuspension(ProjectWriteState state) {
        if (Boolean.TRUE.equals(state.getProjectSuspended())) {
            throw new AppException(
                    "Dự án này đang bị Quản trị viên hệ thống tạm đình chỉ: " +
                    (state.getProjectSuspensionReason() != null ? state.getProjectSuspensionReason() : DEFAULT_SUSPENSION_REASON),
                    HttpStatus.FORBIDDEN
            );
        }
        if (Boolean.TRUE.equals(state.getWorkspaceSuspended())) {
            throw new AppException(
                    "Không gian làm việc chứa dự án này đang bị Quản trị viên hệ thống tạm đình chỉ: " +
                    (state.getWorkspaceSuspensionReason() != null ? state.getWorkspaceSuspensionReason() : DEFAULT_SUSPENSION_REASON),
                    HttpStatus.FORBIDDEN
            );
        }
    }

    private void checkWritable(ProjectWriteState state) {
        checkSuspension(state);
        if (ProjectStatus.ARCHIVED.name().equals(state.getStatus())) {
            throw new AppException("Không thể thao tác trên Dự án đã lưu trữ (Archived)", HttpStatus.BAD_REQUEST);
        }
    }

    /**
     * Kiểm tra người dùng có phải là Chủ sở hữu (OWNER) của Workspace chứa Project hay không (BR-ACL-04).
     */
    /**
     * #58: tập user có quyền trong project theo getCurrentUserRole != null:
     * thành viên ACTIVE của project ∪ OWNER ACTIVE của workspace (BR-ACL-04). Dùng khi xét nhiều user một lúc.
     */
    public Set<UUID> getUserIdsWithProjectAccess(Project project) {
        Set<UUID> ids = new HashSet<>(projectMemberRepository.findActiveUserIdsByProjectId(project.getId()));
        ids.addAll(workspaceSecurityService.getActiveOwnerIds(project.getWorkspace().getId()));
        return ids;
    }

    /**
     * #45: người quản lý của project = thành viên ACTIVE vai trò PROJECT_MANAGER ∪ OWNER ACTIVE của workspace.
     */
    public Set<UUID> getManagerUserIds(Project project) {
        Set<UUID> ids = new HashSet<>(projectMemberRepository.findActiveUserIdsByProjectIdAndRole(project.getId(), ProjectRole.PROJECT_MANAGER));
        ids.addAll(workspaceSecurityService.getActiveOwnerIds(project.getWorkspace().getId()));
        return ids;
    }

    public boolean isWorkspaceOwner(Project project, UUID userId) {
        return workspaceSecurityService.getRole(project.getWorkspace().getId(), userId) == WorkspaceRole.OWNER;
    }

    /**
     * Kiểm tra người dùng có quyền quản lý trong Workspace hay không (OWNER hoặc PROJECT_MANAGER cấp Workspace).
     */
    public boolean canCreateProjectInWorkspace(UUID workspaceId, UUID userId) {
        WorkspaceRole role = workspaceSecurityService.getRole(workspaceId, userId);
        return role == WorkspaceRole.OWNER || role == WorkspaceRole.PROJECT_MANAGER;
    }

    /**
     * Lấy vai trò hiệu lực của người dùng trong Project.
     * Nếu là Workspace Owner -> có toàn quyền tương đương PROJECT_MANAGER (BR-ACL-04).
     * Nếu là thành viên Project -> lấy vai trò từ ProjectMember (BR-PRJ-01).
     */
    public ProjectRole getCurrentUserRole(Project project, UUID userId) {
        if (isWorkspaceOwner(project, userId)) {
            return ProjectRole.PROJECT_MANAGER;
        }

        return projectMemberRepository.findByProjectIdAndUserIdAndStatus(project.getId(), userId, ProjectMemberStatus.ACTIVE)
                .map(ProjectMember::getRole)
                .orElse(null);
    }

    /**
     * BR-ACL-05: Yêu cầu người dùng phải là thành viên hợp lệ của Project hoặc là Workspace Owner.
     */
    public void requireProjectMember(Project project, UUID userId) {
        if (isWorkspaceOwner(project, userId)) {
            return;
        }

        boolean isMember = projectMemberRepository.existsByProjectIdAndUserIdAndStatus(
                project.getId(), userId, ProjectMemberStatus.ACTIVE
        );

        if (!isMember) {
            throw new AppException("Bạn không có quyền truy cập vào Dự án này", HttpStatus.FORBIDDEN);
        }
    }

    /**
     * Yêu cầu quyền Quản lý dự án (PROJECT_MANAGER hoặc Workspace OWNER) (SRS 3.3.4).
     */
    public void requireProjectManager(Project project, UUID userId) {
        if (isWorkspaceOwner(project, userId)) {
            return;
        }

        Optional<ProjectMember> memberOpt = projectMemberRepository.findByProjectIdAndUserIdAndStatus(
                project.getId(), userId, ProjectMemberStatus.ACTIVE
        );

        if (memberOpt.isEmpty() || memberOpt.get().getRole() != ProjectRole.PROJECT_MANAGER) {
            throw new AppException("Chỉ Trưởng dự án hoặc Chủ sở hữu Workspace mới có quyền thực hiện thao tác này", HttpStatus.FORBIDDEN);
        }
    }
}
