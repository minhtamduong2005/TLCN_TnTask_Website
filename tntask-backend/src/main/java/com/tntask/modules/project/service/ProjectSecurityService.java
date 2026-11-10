package com.tntask.modules.project.service;

import com.tntask.common.exception.AppException;
import com.tntask.modules.project.entity.Project;
import com.tntask.modules.project.entity.ProjectMember;
import com.tntask.modules.project.entity.ProjectMemberStatus;
import com.tntask.modules.project.entity.ProjectRole;
import com.tntask.modules.project.repository.ProjectMemberRepository;
import com.tntask.modules.project.repository.ProjectRepository;
import com.tntask.modules.workspace.entity.WorkspaceRole;
import com.tntask.modules.workspace.service.WorkspaceSecurityService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.UUID;

/**
 * ProjectSecurityService — kiểm soát quyền truy cập theo ranh giới Project (SRS 3.3, BR-ACL-02, BR-ACL-04, BR-ACL-05).
 */
@Service
@RequiredArgsConstructor
public class ProjectSecurityService {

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
     * Kiểm tra người dùng có phải là Chủ sở hữu (OWNER) của Workspace chứa Project hay không (BR-ACL-04).
     */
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
