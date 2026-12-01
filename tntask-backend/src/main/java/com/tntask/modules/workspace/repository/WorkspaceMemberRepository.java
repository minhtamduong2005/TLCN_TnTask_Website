package com.tntask.modules.workspace.repository;

import com.tntask.common.base.IdCountProjection;
import com.tntask.modules.workspace.entity.MemberStatus;
import com.tntask.modules.workspace.entity.WorkspaceMember;
import com.tntask.modules.workspace.entity.WorkspaceRole;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.Collection;
import java.util.UUID;

@Repository
public interface WorkspaceMemberRepository extends JpaRepository<WorkspaceMember, UUID> {

    Optional<WorkspaceMember> findByWorkspaceIdAndUserId(UUID workspaceId, UUID userId);

    Optional<WorkspaceMember> findByWorkspaceIdAndUserIdAndStatus(UUID workspaceId, UUID userId, MemberStatus status);

    List<WorkspaceMember> findByWorkspaceIdAndStatus(UUID workspaceId, MemberStatus status);

    long countByWorkspaceIdAndStatus(UUID workspaceId, MemberStatus status);

    long countByWorkspaceIdAndRoleAndStatus(UUID workspaceId, WorkspaceRole role, MemberStatus status);

    Optional<WorkspaceMember> findFirstByWorkspaceIdAndRoleAndStatus(UUID workspaceId, WorkspaceRole role, MemberStatus status);

    /** #58: user id của mọi OWNER ACTIVE trong workspace. */
    @Query("SELECT wm.user.id FROM WorkspaceMember wm WHERE wm.workspace.id = :workspaceId AND wm.role = com.tntask.modules.workspace.entity.WorkspaceRole.OWNER AND " +
            "wm.status = com.tntask.modules.workspace.entity.MemberStatus.ACTIVE")
    Set<UUID> findActiveOwnerIdsByWorkspaceId(@Param("workspaceId") UUID workspaceId);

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

    long countByUserIdAndStatus(UUID userId, MemberStatus status);

    /** #47: số workspace ACTIVE của nhiều user (danh sách admin). */
    @Query("SELECT wm.user.id AS id, COUNT(wm) AS count FROM WorkspaceMember wm WHERE wm.user.id IN :userIds AND wm.status = " +
            "com.tntask.modules.workspace.entity.MemberStatus.ACTIVE AND wm.workspace.deletedAt IS NULL GROUP BY wm.user.id")
    List<IdCountProjection> countActiveGroupedByUserIdIn(@Param("userIds") Collection<UUID> userIds);

    /** #47: số thành viên ACTIVE của nhiều workspace (danh sách admin). */
    @Query("SELECT wm.workspace.id AS id, COUNT(wm) AS count FROM WorkspaceMember wm WHERE wm.workspace.id IN :workspaceIds AND wm.status = " +
            "com.tntask.modules.workspace.entity.MemberStatus.ACTIVE GROUP BY wm.workspace.id")
    List<IdCountProjection> countActiveGroupedByWorkspaceIdIn(@Param("workspaceIds") Collection<UUID> workspaceIds);

    /** #47: thành viên (kèm user) theo vai trò và trạng thái của nhiều workspace. */
    @Query("SELECT wm FROM WorkspaceMember wm JOIN FETCH wm.user WHERE wm.workspace.id IN :workspaceIds AND wm.role = :role AND wm.status = :status")
    List<WorkspaceMember> findByWorkspaceIdInAndRoleAndStatusWithUser(
            @Param("workspaceIds") Collection<UUID> workspaceIds,
            @Param("role") WorkspaceRole role,
            @Param("status") MemberStatus status
    );

    @Query("""
        SELECT wm FROM WorkspaceMember wm
        JOIN FETCH wm.workspace w
        WHERE wm.user.id = :userId
          AND w.deletedAt IS NULL
        ORDER BY wm.createdAt DESC
    """)
    List<WorkspaceMember> findAllByUserIdWithWorkspace(@Param("userId") UUID userId);

    @Query("""
        SELECT wm.workspace.id FROM WorkspaceMember wm
        WHERE wm.workspace.id IN (
            SELECT wm2.workspace.id FROM WorkspaceMember wm2
            WHERE wm2.user.id = :userId 
              AND wm2.role = com.tntask.modules.workspace.entity.WorkspaceRole.OWNER 
              AND wm2.status = com.tntask.modules.workspace.entity.MemberStatus.ACTIVE
        )
        AND wm.role = com.tntask.modules.workspace.entity.WorkspaceRole.OWNER
        AND wm.status = com.tntask.modules.workspace.entity.MemberStatus.ACTIVE
        AND wm.workspace.deletedAt IS NULL
        GROUP BY wm.workspace.id
        HAVING COUNT(wm.id) = 1
    """)
    List<UUID> findWorkspaceIdsWhereUserIsSoleOwner(@Param("userId") UUID userId);

    /** #47: xóa mọi dòng workspace_member của user (kể cả workspace đã xóa mềm) khi admin xóa tài khoản. */
    @Modifying(flushAutomatically = true)
    @Query("DELETE FROM WorkspaceMember wm WHERE wm.user.id = :userId")
    int deleteAllByUserId(@Param("userId") UUID userId);
}
