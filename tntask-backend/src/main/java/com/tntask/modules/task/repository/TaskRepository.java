package com.tntask.modules.task.repository;

import com.tntask.modules.task.entity.Task;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.UUID;

/**
 * TaskRepository — hỗ trợ query theo phạm vi Workspace và Assignee.
 * Được sử dụng bởi WorkspaceMemberService để thực thi BR-WS-03.
 */
@Repository
public interface TaskRepository extends JpaRepository<Task, UUID> {

    /**
     * BR-WS-03: Đánh dấu needs_reassignment = TRUE cho tất cả Task trong Workspace
     * mà user đang là Assignee, sau khi user bị loại khỏi Workspace.
     *
     * Logic:
     *   - Tìm tất cả task thuộc các Project trong Workspace (task.project_id IN projects của workspace)
     *   - Task đó có user là Assignee (tồn tại trong task_assignee)
     *   - Task chưa bị xóa (deleted_at IS NULL)
     *   - Task chưa Done (không đánh dấu task đã hoàn thành)
     */
    @Modifying
    @Query(nativeQuery = true, value = """
        UPDATE task
        SET needs_reassignment = TRUE,
            updated_at = NOW()
        WHERE deleted_at IS NULL
          AND status != 'DONE'
          AND id IN (
              SELECT ta.task_id
              FROM task_assignee ta
              WHERE ta.user_id = :userId
          )
          AND project_id IN (
              SELECT p.id
              FROM project p
              WHERE p.workspace_id = :workspaceId
                AND p.deleted_at IS NULL
          )
    """)
    int markNeedsReassignmentByUserInWorkspace(
            @Param("userId") UUID userId,
            @Param("workspaceId") UUID workspaceId
    );

    /**
     * BR-PRJ-03: Đánh dấu needs_reassignment = TRUE cho tất cả Task trong Project
     * mà user đang là Assignee, sau khi user bị loại khỏi Project.
     */
    @Modifying
    @Query(nativeQuery = true, value = """
        UPDATE task
        SET needs_reassignment = TRUE,
            updated_at = NOW()
        WHERE deleted_at IS NULL
          AND status != 'DONE'
          AND project_id = :projectId
          AND id IN (
              SELECT ta.task_id
              FROM task_assignee ta
              WHERE ta.user_id = :userId
          )
    """)
    int markNeedsReassignmentByUserInProject(
            @Param("userId") UUID userId,
            @Param("projectId") UUID projectId
    );

    /**
     * Thống kê tổng số Task còn hiệu lực trong Project (FR-PRJ-10).
     */
    long countByProjectIdAndDeletedAtIsNull(UUID projectId);

    /**
     * Thống kê số lượng Task theo trạng thái trong Project (FR-PRJ-10).
     */
    long countByProjectIdAndStatusAndDeletedAtIsNull(UUID projectId, String status);
}
