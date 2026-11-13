package com.tntask.modules.project.repository;

import com.tntask.common.base.IdCountProjection;
import com.tntask.modules.project.entity.Project;
import com.tntask.modules.project.entity.ProjectStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.Collection;
import java.util.UUID;

@Repository
public interface ProjectRepository extends JpaRepository<Project, UUID> {

    Optional<Project> findByIdAndDeletedAtIsNull(UUID id);

    boolean existsByIdAndDeletedAtIsNull(UUID id);

    /**
     * BR-WS-04 / FR-PRJ-06: Tra Project còn truy cập được (project và workspace chứa nó đều chưa bị xóa).
     * JOIN FETCH workspace để kiểm tra được cả khi gọi ngoài transaction (WebSocket interceptor).
     */
    @Query("SELECT p FROM Project p JOIN FETCH p.workspace w WHERE p.id = :id AND p.deletedAt IS NULL AND w.deletedAt IS NULL")
    Optional<Project> findAccessibleById(@Param("id") UUID id);

    long countByDeletedAtIsNull();

    long countByStatusAndDeletedAtIsNull(ProjectStatus status);

    long countByWorkspaceIdAndDeletedAtIsNull(UUID workspaceId);

    /** #47: số project chưa xóa của nhiều workspace (danh sách admin). */
    @Query("SELECT p.workspace.id AS id, COUNT(p) AS count FROM Project p WHERE p.workspace.id IN :workspaceIds AND p.deletedAt IS NULL GROUP BY p.workspace.id")
    List<IdCountProjection> countNotDeletedGroupedByWorkspaceIdIn(@Param("workspaceIds") Collection<UUID> workspaceIds);

    List<Project> findByWorkspaceIdAndDeletedAtIsNullOrderByCreatedAtDesc(UUID workspaceId);

    /**
     * BR-ACL-04 & BR-ACL-05: Tìm danh sách Project mà người dùng có quyền truy cập trong Workspace.
     * Nếu isWorkspaceOwner = true -> xem được toàn bộ Project trong Workspace.
     * Ngược lại -> chỉ xem được Project mà user là ACTIVE member.
     */
    @Query("""
        SELECT DISTINCT p FROM Project p
        WHERE p.workspace.id = :workspaceId
          AND p.deletedAt IS NULL
          AND (
              :isWorkspaceOwner = true
              OR EXISTS (
                  SELECT 1 FROM ProjectMember pm
                  WHERE pm.project = p
                    AND pm.user.id = :userId
                    AND pm.status = com.tntask.modules.project.entity.ProjectMemberStatus.ACTIVE
              )
          )
        ORDER BY p.createdAt DESC
    """)
    List<Project> findAccessibleProjects(
            @Param("workspaceId") UUID workspaceId,
            @Param("userId") UUID userId,
            @Param("isWorkspaceOwner") boolean isWorkspaceOwner
    );

    /**
     * BR-ACL-04 & BR-ACL-05 & FR-PRJ-05: Lọc Project theo trạng thái (ACTIVE / ARCHIVED).
     */
    @Query("""
        SELECT DISTINCT p FROM Project p
        WHERE p.workspace.id = :workspaceId
          AND p.status = :status
          AND p.deletedAt IS NULL
          AND (
              :isWorkspaceOwner = true
              OR EXISTS (
                  SELECT 1 FROM ProjectMember pm
                  WHERE pm.project = p
                    AND pm.user.id = :userId
                    AND pm.status = com.tntask.modules.project.entity.ProjectMemberStatus.ACTIVE
              )
          )
        ORDER BY p.createdAt DESC
    """)
    List<Project> findAccessibleProjectsByStatus(
            @Param("workspaceId") UUID workspaceId,
            @Param("userId") UUID userId,
            @Param("status") ProjectStatus status,
            @Param("isWorkspaceOwner") boolean isWorkspaceOwner
    );

    @Query(value = """
        SELECT p FROM Project p
        JOIN FETCH p.workspace w
        WHERE p.deletedAt IS NULL
          AND (:workspaceId IS NULL OR w.id = :workspaceId)
          AND (CAST(:keyword AS string) IS NULL OR LOWER(p.name) LIKE LOWER(CONCAT('%', CAST(:keyword AS string), '%')) OR LOWER(COALESCE(p.description, '')) LIKE LOWER(CONCAT('%', CAST(:keyword AS string), '%')))
          AND (:suspended IS NULL OR (:suspended = true AND p.suspendedAt IS NOT NULL) OR (:suspended = false AND p.suspendedAt IS NULL))
        ORDER BY p.createdAt DESC
    """, countQuery = """
        SELECT count(p) FROM Project p
        WHERE p.deletedAt IS NULL
          AND (:workspaceId IS NULL OR p.workspace.id = :workspaceId)
          AND (CAST(:keyword AS string) IS NULL OR LOWER(p.name) LIKE LOWER(CONCAT('%', CAST(:keyword AS string), '%')) OR LOWER(COALESCE(p.description, '')) LIKE LOWER(CONCAT('%', CAST(:keyword AS string), '%')))
          AND (:suspended IS NULL OR (:suspended = true AND p.suspendedAt IS NOT NULL) OR (:suspended = false AND p.suspendedAt IS NULL))
    """)
    Page<Project> searchProjectsForAdmin(
            @Param("workspaceId") UUID workspaceId,
            @Param("keyword") String keyword,
            @Param("suspended") Boolean suspended,
            Pageable pageable
    );
}
