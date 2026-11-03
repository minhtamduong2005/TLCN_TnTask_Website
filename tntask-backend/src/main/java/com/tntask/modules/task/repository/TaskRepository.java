package com.tntask.modules.task.repository;

import com.tntask.modules.task.entity.Task;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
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

    Optional<Task> findByIdAndDeletedAtIsNull(UUID id);

    List<Task> findByProjectIdAndDeletedAtIsNullOrderByCreatedAtDesc(UUID projectId);

    long countByProjectIdAndDeletedAtIsNull(UUID projectId);

    long countByProjectIdAndStatusAndDeletedAtIsNull(UUID projectId, String status);

    /**
     * FR-SPR-03: Lấy danh sách Task thuộc Sprint.
     */
    List<Task> findBySprintIdAndDeletedAtIsNullOrderByCreatedAtDesc(UUID sprintId);

    /**
     * Lấy danh sách Task trong Backlog (chưa gán vào Sprint nào).
     */
    List<Task> findByProjectIdAndSprintIdIsNullAndDeletedAtIsNullOrderByCreatedAtDesc(UUID projectId);

    /**
     * FR-SPR-08: Thống kê số lượng Task trong Sprint.
     */
    long countBySprintIdAndDeletedAtIsNull(UUID sprintId);

    /**
     * FR-SPR-08: Thống kê số lượng Task theo trạng thái trong Sprint.
     */
    long countBySprintIdAndStatusAndDeletedAtIsNull(UUID sprintId, String status);

    /**
     * FR-SPR-06: Chuyển các Task chưa hoàn thành sang Sprint tiếp theo.
     */
    @Modifying
    @Query("UPDATE Task t SET t.sprintId = :targetSprintId, t.updatedAt = CURRENT_TIMESTAMP WHERE t.sprintId = :sourceSprintId AND t.status != 'DONE' AND t.deletedAt IS NULL")
    int moveIncompleteTasksToSprint(
            @Param("sourceSprintId") UUID sourceSprintId,
            @Param("targetSprintId") UUID targetSprintId
    );

    /**
     * FR-SPR-06: Chuyển các Task chưa hoàn thành về Backlog.
     */
    @Modifying
    @Query("UPDATE Task t SET t.sprintId = NULL, t.updatedAt = CURRENT_TIMESTAMP WHERE t.sprintId = :sourceSprintId AND t.status != 'DONE' AND t.deletedAt IS NULL")
    int moveIncompleteTasksToBacklog(@Param("sourceSprintId") UUID sourceSprintId);

    /**
     * FR-SPR-07: Chuyển tất cả Task thuộc Sprint bị xóa về Backlog.
     */
    @Modifying
    @Query("UPDATE Task t SET t.sprintId = NULL, t.updatedAt = CURRENT_TIMESTAMP WHERE t.sprintId = :sprintId AND t.deletedAt IS NULL")
    int moveAllTasksToBacklog(@Param("sprintId") UUID sprintId);

    /**
     * Gán Task vào Sprint.
     */
    @Modifying
    @Query("UPDATE Task t SET t.sprintId = :sprintId, t.updatedAt = CURRENT_TIMESTAMP WHERE t.id = :taskId AND t.deletedAt IS NULL")
    int assignTaskToSprint(@Param("taskId") UUID taskId, @Param("sprintId") UUID sprintId);

    /**
     * Đưa Task ra khỏi Sprint về Backlog.
     */
    @Modifying
    @Query("UPDATE Task t SET t.sprintId = NULL, t.updatedAt = CURRENT_TIMESTAMP WHERE t.id = :taskId AND t.deletedAt IS NULL")
    int removeTaskFromSprint(@Param("taskId") UUID taskId);

    /**
     * FR-NOTI-01: Tìm các Task chưa hoàn thành có hạn chót trong khoảng startDate đến endDate.
     */
    @Query("SELECT t FROM Task t WHERE t.deletedAt IS NULL AND t.status != 'DONE' AND t.deadline IS NOT NULL AND t.deadline >= :startDate AND t.deadline <= :endDate")
    List<Task> findTasksApproachingDeadline(
            @Param("startDate") java.time.LocalDate startDate,
            @Param("endDate") java.time.LocalDate endDate
    );
}
