package com.tntask.modules.workspace.repository;

import com.tntask.modules.workspace.entity.Workspace;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface WorkspaceRepository extends JpaRepository<Workspace, UUID> {

    Optional<Workspace> findByIdAndDeletedAtIsNull(UUID id);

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
}
