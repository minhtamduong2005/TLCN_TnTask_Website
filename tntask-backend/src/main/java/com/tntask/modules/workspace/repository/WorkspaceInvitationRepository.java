package com.tntask.modules.workspace.repository;

import com.tntask.modules.workspace.entity.InvitationStatus;
import com.tntask.modules.workspace.entity.WorkspaceInvitation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface WorkspaceInvitationRepository extends JpaRepository<WorkspaceInvitation, UUID> {

    Optional<WorkspaceInvitation> findByToken(String token);

    Optional<WorkspaceInvitation> findByWorkspaceIdAndEmailAndStatus(UUID workspaceId, String email, InvitationStatus status);

    boolean existsByWorkspaceIdAndEmailAndStatus(UUID workspaceId, String email, InvitationStatus status);

    @Query("""
        SELECT wi FROM WorkspaceInvitation wi
        JOIN FETCH wi.workspace w
        JOIN FETCH wi.invitedBy u
        WHERE LOWER(wi.email) = LOWER(:email)
          AND wi.status = :status
          AND wi.expiresAt > CURRENT_TIMESTAMP
          AND w.deletedAt IS NULL
        ORDER BY wi.createdAt DESC
    """)
    List<WorkspaceInvitation> findActiveInvitationsByEmail(
        @Param("email") String email,
        @Param("status") InvitationStatus status
    );

    @Query("""
        SELECT wi FROM WorkspaceInvitation wi
        JOIN FETCH wi.invitedBy u
        WHERE wi.workspace.id = :workspaceId
          AND wi.status = :status
        ORDER BY wi.createdAt DESC
    """)
    List<WorkspaceInvitation> findByWorkspaceIdAndStatus(
        @Param("workspaceId") UUID workspaceId,
        @Param("status") InvitationStatus status
    );
}
