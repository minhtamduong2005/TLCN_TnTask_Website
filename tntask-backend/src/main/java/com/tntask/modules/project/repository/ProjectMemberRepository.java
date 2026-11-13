package com.tntask.modules.project.repository;

import com.tntask.common.base.IdCountProjection;
import com.tntask.modules.project.entity.ProjectMember;
import com.tntask.modules.project.entity.ProjectMemberStatus;
import com.tntask.modules.project.entity.ProjectRole;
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
public interface ProjectMemberRepository extends JpaRepository<ProjectMember, UUID> {

    Optional<ProjectMember> findByProjectIdAndUserId(UUID projectId, UUID userId);

    Optional<ProjectMember> findByProjectIdAndUserIdAndStatus(UUID projectId, UUID userId, ProjectMemberStatus status);

    @Query("""
        SELECT pm FROM ProjectMember pm
        JOIN FETCH pm.user u
        WHERE pm.project.id = :projectId
          AND pm.status = :status
        ORDER BY pm.createdAt ASC
    """)
    List<ProjectMember> findByProjectIdAndStatusWithUser(
            @Param("projectId") UUID projectId,
            @Param("status") ProjectMemberStatus status
    );

    /** #24: user id của mọi thành viên ACTIVE trong project (lọc assignee theo lô). */
    @Query("SELECT pm.user.id FROM ProjectMember pm WHERE pm.project.id = :projectId AND pm.status = com.tntask.modules.project.entity.ProjectMemberStatus.ACTIVE")
    Set<UUID> findActiveUserIdsByProjectId(@Param("projectId") UUID projectId);

    /** #15: số thành viên ACTIVE theo project. */
    @Query("SELECT pm.project.id AS id, COUNT(pm) AS count FROM ProjectMember pm WHERE pm.project.id IN :projectIds AND pm.status = com.tntask.modules.project.entity.ProjectMemberStatus.ACTIVE GROUP BY pm.project.id")
    List<IdCountProjection> countActiveGroupedByProjectIdIn(@Param("projectIds") Collection<UUID> projectIds);

    /** #15: dòng thành viên của một user trong nhiều project (vai trò trong danh sách project). */
    @Query("SELECT pm FROM ProjectMember pm WHERE pm.user.id = :userId AND pm.project.id IN :projectIds AND pm.status = :status")
    List<ProjectMember> findByUserIdAndProjectIdInAndStatus(
            @Param("userId") UUID userId,
            @Param("projectIds") Collection<UUID> projectIds,
            @Param("status") ProjectMemberStatus status
    );

    long countByProjectIdAndStatus(UUID projectId, ProjectMemberStatus status);

    long countByProjectIdAndRoleAndStatus(UUID projectId, ProjectRole role, ProjectMemberStatus status);

    boolean existsByProjectIdAndUserIdAndStatus(UUID projectId, UUID userId, ProjectMemberStatus status);

    long countByUserIdAndStatus(UUID userId, ProjectMemberStatus status);

    /** #47: số project ACTIVE của nhiều user (danh sách admin). */
    @Query("SELECT pm.user.id AS id, COUNT(pm) AS count FROM ProjectMember pm WHERE pm.user.id IN :userIds AND pm.status = com.tntask.modules.project.entity.ProjectMemberStatus.ACTIVE AND pm.project.deletedAt IS NULL AND pm.project.workspace.deletedAt IS NULL GROUP BY pm.user.id")
    List<IdCountProjection> countActiveGroupedByUserIdIn(@Param("userIds") Collection<UUID> userIds);

    /** #47: project (và workspace) chưa xóa mà user là PROJECT_MANAGER ACTIVE duy nhất. */
    @Query("""
        SELECT pm.project.id FROM ProjectMember pm
        WHERE pm.project.id IN (
            SELECT pm2.project.id FROM ProjectMember pm2
            WHERE pm2.user.id = :userId
              AND pm2.role = com.tntask.modules.project.entity.ProjectRole.PROJECT_MANAGER
              AND pm2.status = com.tntask.modules.project.entity.ProjectMemberStatus.ACTIVE
        )
        AND pm.role = com.tntask.modules.project.entity.ProjectRole.PROJECT_MANAGER
        AND pm.status = com.tntask.modules.project.entity.ProjectMemberStatus.ACTIVE
        AND pm.project.deletedAt IS NULL
        AND pm.project.workspace.deletedAt IS NULL
        GROUP BY pm.project.id
        HAVING COUNT(pm.id) = 1
    """)
    List<UUID> findProjectIdsWhereUserIsSoleManager(@Param("userId") UUID userId);

    /** #47: xóa mọi dòng project_member của user (kể cả project đã xóa mềm) khi admin xóa tài khoản. */
    @Modifying(flushAutomatically = true)
    @Query("DELETE FROM ProjectMember pm WHERE pm.user.id = :userId")
    int deleteAllByUserId(@Param("userId") UUID userId);

    @Query("""
        SELECT pm FROM ProjectMember pm
        JOIN FETCH pm.project p
        JOIN FETCH p.workspace w
        WHERE pm.user.id = :userId
          AND p.deletedAt IS NULL
          AND w.deletedAt IS NULL
        ORDER BY pm.createdAt DESC
    """)
    List<ProjectMember> findAllByUserIdWithProject(@Param("userId") UUID userId);

    /**
     * BR-WS-03 (#2): Thành viên bị loại hoặc rời workspace thì mọi dòng project_member ACTIVE
     * của họ trong các project thuộc workspace đó (kể cả project đã xóa mềm) chuyển sang REMOVED.
     */
    @Modifying
    @Query("""
        UPDATE ProjectMember pm
        SET pm.status = com.tntask.modules.project.entity.ProjectMemberStatus.REMOVED,
            pm.updatedAt = CURRENT_TIMESTAMP
        WHERE pm.user.id = :userId
          AND pm.status = com.tntask.modules.project.entity.ProjectMemberStatus.ACTIVE
          AND pm.project.id IN (SELECT p.id FROM Project p WHERE p.workspace.id = :workspaceId)
    """)
    int removeAllActiveByUserIdAndWorkspaceId(@Param("userId") UUID userId, @Param("workspaceId") UUID workspaceId);

    /** #45: user id của thành viên ACTIVE có vai trò cho trước. */
    @Query("SELECT pm.user.id FROM ProjectMember pm WHERE pm.project.id = :projectId AND pm.role = :role AND pm.status = com.tntask.modules.project.entity.ProjectMemberStatus.ACTIVE")
    Set<UUID> findActiveUserIdsByProjectIdAndRole(@Param("projectId") UUID projectId, @Param("role") com.tntask.modules.project.entity.ProjectRole role);
}
