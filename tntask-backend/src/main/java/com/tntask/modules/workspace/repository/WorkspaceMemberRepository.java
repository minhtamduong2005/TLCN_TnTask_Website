package com.tntask.modules.workspace.repository;

import com.tntask.modules.workspace.entity.MemberStatus;
import com.tntask.modules.workspace.entity.WorkspaceMember;
import com.tntask.modules.workspace.entity.WorkspaceRole;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface WorkspaceMemberRepository extends JpaRepository<WorkspaceMember, UUID> {

    Optional<WorkspaceMember> findByWorkspaceIdAndUserId(UUID workspaceId, UUID userId);

    Optional<WorkspaceMember> findByWorkspaceIdAndUserIdAndStatus(UUID workspaceId, UUID userId, MemberStatus status);

    List<WorkspaceMember> findByWorkspaceIdAndStatus(UUID workspaceId, MemberStatus status);

    long countByWorkspaceIdAndStatus(UUID workspaceId, MemberStatus status);

    long countByWorkspaceIdAndRoleAndStatus(UUID workspaceId, WorkspaceRole role, MemberStatus status);

    boolean existsByWorkspaceIdAndUserIdAndStatus(UUID workspaceId, UUID userId, MemberStatus status);

    @Query(
        value = """
            SELECT wm FROM WorkspaceMember wm
            JOIN FETCH wm.user u
            WHERE wm.workspace.id = :workspaceId
              AND wm.status = :status
              AND (:role IS NULL OR wm.role = :role)
              AND (
                CAST(:keyword AS string) IS NULL
                OR LOWER(u.fullName) LIKE CAST(:keyword AS string)
                OR LOWER(u.email) LIKE CAST(:keyword AS string)
              )
            ORDER BY
              CASE WHEN wm.role = com.tntask.modules.workspace.entity.WorkspaceRole.OWNER THEN 1
                   WHEN wm.role = com.tntask.modules.workspace.entity.WorkspaceRole.PROJECT_MANAGER THEN 2
                   ELSE 3 END,
              wm.createdAt ASC
        """,
        countQuery = """
            SELECT COUNT(wm) FROM WorkspaceMember wm
            WHERE wm.workspace.id = :workspaceId
              AND wm.status = :status
              AND (:role IS NULL OR wm.role = :role)
              AND (
                CAST(:keyword AS string) IS NULL
                OR LOWER(wm.user.fullName) LIKE CAST(:keyword AS string)
                OR LOWER(wm.user.email) LIKE CAST(:keyword AS string)
              )
        """
    )
    Page<WorkspaceMember> findMembersWithFilter(
        @Param("workspaceId") UUID workspaceId,
        @Param("status") MemberStatus status,
        @Param("role") WorkspaceRole role,
        @Param("keyword") String keyword,
        Pageable pageable
    );
}
