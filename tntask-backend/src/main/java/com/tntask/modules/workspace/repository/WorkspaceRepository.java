package com.tntask.modules.workspace.repository;

import com.tntask.modules.workspace.entity.Workspace;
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
public interface WorkspaceRepository extends JpaRepository<Workspace, UUID> {

    /** #60: trạng thái tạm khóa mới nhất, khóa FOR SHARE dòng workspace đến hết giao dịch. */
    @Query(nativeQuery = true, value = """
        SELECT w.suspended_at IS NOT NULL AS "suspended", w.suspension_reason AS "suspensionReason"
        FROM workspace w WHERE w.id = :id AND w.deleted_at IS NULL
        FOR SHARE
    """)
    Optional<WorkspaceSuspensionState> lockSuspensionState(@Param("id") UUID id);

    /** #60: như lockSuspensionState nhưng FOR UPDATE — cho thao tác sửa chính dòng workspace. */
    @Query(nativeQuery = true, value = """
        SELECT w.suspended_at IS NOT NULL AS "suspended", w.suspension_reason AS "suspensionReason"
        FROM workspace w WHERE w.id = :id AND w.deleted_at IS NULL
        FOR UPDATE
    """)
    Optional<WorkspaceSuspensionState> lockSuspensionStateForUpdate(@Param("id") UUID id);


    Optional<Workspace> findByIdAndDeletedAtIsNull(UUID id);

    boolean existsByIdAndDeletedAtIsNull(UUID id);

    long countByDeletedAtIsNull();

    @Query("""
        SELECT w FROM Workspace w
        JOIN WorkspaceMember wm ON wm.workspace.id = w.id
        WHERE wm.user.id = :userId
          AND wm.status = com.tntask.modules.workspace.entity.MemberStatus.ACTIVE
          AND w.deletedAt IS NULL
        ORDER BY w.createdAt DESC
    """)
    List<Workspace> findAllActiveByUserId(@Param("userId") UUID userId);

    @Query(value = "SELECT COUNT(*) FROM project WHERE workspace_id = :workspaceId AND deleted_at IS NULL", nativeQuery = true)
    long countProjectsByWorkspaceId(@Param("workspaceId") UUID workspaceId);

    @Query("""
        SELECT w FROM Workspace w
        WHERE w.deletedAt IS NULL
          AND (CAST(:keyword AS string) IS NULL OR LOWER(w.name) LIKE LOWER(CONCAT('%', CAST(:keyword AS string), '%')) OR LOWER(COALESCE(w.description, '')) LIKE
          LOWER(CONCAT('%', CAST(:keyword AS string), '%')))
          AND (:suspended IS NULL OR (:suspended = true AND w.suspendedAt IS NOT NULL) OR (:suspended = false AND w.suspendedAt IS NULL))
        ORDER BY w.createdAt DESC
    """)
    Page<Workspace> searchWorkspacesForAdmin(
            @Param("keyword") String keyword,
            @Param("suspended") Boolean suspended,
            Pageable pageable
    );
}
