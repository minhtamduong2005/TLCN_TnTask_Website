package com.tntask.modules.project.repository;

import com.tntask.modules.project.entity.ProjectMember;
import com.tntask.modules.project.entity.ProjectMemberStatus;
import com.tntask.modules.project.entity.ProjectRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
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

    long countByProjectIdAndStatus(UUID projectId, ProjectMemberStatus status);

    long countByProjectIdAndRoleAndStatus(UUID projectId, ProjectRole role, ProjectMemberStatus status);

    boolean existsByProjectIdAndUserIdAndStatus(UUID projectId, UUID userId, ProjectMemberStatus status);

    long countByUserIdAndStatus(UUID userId, ProjectMemberStatus status);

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
}
