package com.tntask.modules.task.repository;

import com.tntask.common.base.IdCountProjection;
import com.tntask.modules.task.dto.TaskStatusCountProjection;
import com.tntask.modules.dashboard.dto.MemberTaskStatsProjection;
import com.tntask.modules.dashboard.dto.SprintTaskStatsProjection;
import com.tntask.modules.task.entity.Task;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Collection;
import java.util.UUID;

/**
 * TaskRepository — hỗ trợ query theo phạm vi Workspace, Project, Sprint, Assignee và Dashboard.
 */
@Repository
public interface TaskRepository extends JpaRepository<Task, UUID> {

    /**
     * BR-WS-03: Đánh dấu needs_reassignment = TRUE cho tất cả Task trong Workspace
     * mà user đang là Assignee, sau khi user bị loại khỏi Workspace.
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

    /** #47: số task chưa xóa thuộc project và workspace chưa xóa (tổng quan admin). */
    @Query("SELECT COUNT(t) FROM Task t, Project p WHERE p.id = t.projectId AND t.deletedAt IS NULL AND p.deletedAt IS NULL AND p.workspace.deletedAt IS NULL")
    long countVisible();

    /** #47: số task chưa xóa của nhiều project (danh sách admin). */
    @Query("SELECT t.projectId AS id, COUNT(t) AS count FROM Task t WHERE t.projectId IN :projectIds AND t.deletedAt IS NULL GROUP BY t.projectId")
    List<IdCountProjection> countNotDeletedGroupedByProjectIdIn(@Param("projectIds") Collection<UUID> projectIds);

    long countByProjectIdAndStatusAndDeletedAtIsNull(UUID projectId, String status);

    /** #15: số task chưa xóa theo (project, trạng thái) cho nhiều project. */
    @Query("""
        SELECT t.projectId AS groupId, t.status AS status, COUNT(t) AS count
        FROM Task t WHERE t.projectId IN :projectIds AND t.deletedAt IS NULL
        GROUP BY t.projectId, t.status
    """)
    List<TaskStatusCountProjection> countByStatusGroupedByProjectIdIn(@Param("projectIds") Collection<UUID> projectIds);

    /** #15: số task quá hạn theo project, cùng điều kiện countOverdueTasksByProjectId. */
    @Query("""
        SELECT t.projectId AS id, COUNT(t) AS count FROM Task t
        WHERE t.projectId IN :projectIds AND t.deletedAt IS NULL AND t.status != 'DONE'
          AND t.deadline IS NOT NULL AND t.deadline < :currentDate
        GROUP BY t.projectId
    """)
    List<IdCountProjection> countOverdueGroupedByProjectIdIn(
            @Param("projectIds") Collection<UUID> projectIds,
            @Param("currentDate") LocalDate currentDate
    );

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

    /** #15: số task chưa xóa theo (sprint, trạng thái) cho nhiều sprint. */
    @Query("""
        SELECT t.sprintId AS groupId, t.status AS status, COUNT(t) AS count
        FROM Task t WHERE t.sprintId IN :sprintIds AND t.deletedAt IS NULL
        GROUP BY t.sprintId, t.status
    """)
    List<TaskStatusCountProjection> countByStatusGroupedBySprintIdIn(@Param("sprintIds") Collection<UUID> sprintIds);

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
     * FR-NOTI-01: Tìm các Task chưa hoàn thành có hạn chót trong khoảng startDate đến endDate.
     * #19: bỏ task của project/workspace đã xóa, project đã lưu trữ hoặc đang bị tạm khóa.
     */
    @Query("""
        SELECT t FROM Task t
        WHERE t.deletedAt IS NULL AND t.status != 'DONE'
          AND t.deadline IS NOT NULL AND t.deadline >= :startDate AND t.deadline <= :endDate
          AND EXISTS (
              SELECT 1 FROM Project p JOIN p.workspace w
              WHERE p.id = t.projectId
                AND p.deletedAt IS NULL AND w.deletedAt IS NULL
                AND p.status = com.tntask.modules.project.entity.ProjectStatus.ACTIVE
                AND p.suspendedAt IS NULL AND w.suspendedAt IS NULL
          )
    """)
    List<Task> findTasksApproachingDeadline(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    /**
     * FR-DASH-01: Đếm số lượng Task quá hạn trong toàn bộ Project (chưa DONE, có deadline < currentDate).
     */
    @Query("SELECT COUNT(t) FROM Task t WHERE t.projectId = :projectId AND t.deletedAt IS NULL AND t.status != 'DONE' AND t.deadline IS NOT NULL AND t.deadline < :currentDate")
    long countOverdueTasksByProjectId(
            @Param("projectId") UUID projectId,
            @Param("currentDate") LocalDate currentDate
    );

    /**
     * FR-DASH-01, FR-DASH-04: Đếm số lượng Task quá hạn trong một Sprint cụ thể.
     */
    @Query("SELECT COUNT(t) FROM Task t WHERE t.sprintId = :sprintId AND t.deletedAt IS NULL AND t.status != 'DONE' AND t.deadline IS NOT NULL AND t.deadline < :currentDate")
    long countOverdueTasksBySprintId(
            @Param("sprintId") UUID sprintId,
            @Param("currentDate") LocalDate currentDate
    );

    /**
     * FR-DASH-02: Thống kê số lượng Task theo từng trạng thái cho từng thành viên trong Project.
     */
    @Query(nativeQuery = true, value = """
        SELECT 
            ta.user_id AS userId,
            COUNT(t.id) AS total,
            COUNT(CASE WHEN t.status = 'TODO' THEN 1 END) AS todo,
            COUNT(CASE WHEN t.status = 'IN_PROGRESS' THEN 1 END) AS inProgress,
            COUNT(CASE WHEN t.status = 'REVIEW' THEN 1 END) AS review,
            COUNT(CASE WHEN t.status = 'DONE' THEN 1 END) AS done,
            COUNT(CASE WHEN t.status = 'BLOCKED' THEN 1 END) AS blocked,
            COUNT(CASE WHEN t.status != 'DONE' AND t.deadline IS NOT NULL AND t.deadline < :currentDate THEN 1 END) AS overdue
        FROM task_assignee ta
        JOIN task t ON ta.task_id = t.id
        WHERE t.project_id = :projectId
          AND t.deleted_at IS NULL
        GROUP BY ta.user_id
    """)
    List<MemberTaskStatsProjection> getMemberTaskStatsByProjectId(
            @Param("projectId") UUID projectId,
            @Param("currentDate") LocalDate currentDate
    );

    /**
     * FR-DASH-02: Thống kê Task cho một thành viên cụ thể trong Project (dùng khi Project Member xem của chính mình).
     */
    @Query(nativeQuery = true, value = """
        SELECT 
            ta.user_id AS userId,
            COUNT(t.id) AS total,
            COUNT(CASE WHEN t.status = 'TODO' THEN 1 END) AS todo,
            COUNT(CASE WHEN t.status = 'IN_PROGRESS' THEN 1 END) AS inProgress,
            COUNT(CASE WHEN t.status = 'REVIEW' THEN 1 END) AS review,
            COUNT(CASE WHEN t.status = 'DONE' THEN 1 END) AS done,
            COUNT(CASE WHEN t.status = 'BLOCKED' THEN 1 END) AS blocked,
            COUNT(CASE WHEN t.status != 'DONE' AND t.deadline IS NOT NULL AND t.deadline < :currentDate THEN 1 END) AS overdue
        FROM task_assignee ta
        JOIN task t ON ta.task_id = t.id
        WHERE t.project_id = :projectId
          AND ta.user_id = :userId
          AND t.deleted_at IS NULL
        GROUP BY ta.user_id
    """)
    Optional<MemberTaskStatsProjection> getMemberTaskStatsByProjectIdAndUserId(
            @Param("projectId") UUID projectId,
            @Param("userId") UUID userId,
            @Param("currentDate") LocalDate currentDate
    );

    /**
     * FR-DASH-03: Thống kê tổng hợp Task theo từng Sprint trong Project phục vụ so sánh Sprint.
     */
    @Query(nativeQuery = true, value = """
        SELECT 
            t.sprint_id AS sprintId,
            COUNT(t.id) AS total,
            COUNT(CASE WHEN t.status = 'TODO' THEN 1 END) AS todo,
            COUNT(CASE WHEN t.status = 'IN_PROGRESS' THEN 1 END) AS inProgress,
            COUNT(CASE WHEN t.status = 'REVIEW' THEN 1 END) AS review,
            COUNT(CASE WHEN t.status = 'DONE' THEN 1 END) AS done,
            COUNT(CASE WHEN t.status = 'BLOCKED' THEN 1 END) AS blocked,
            COUNT(CASE WHEN t.status != 'DONE' AND t.deadline IS NOT NULL AND t.deadline < :currentDate THEN 1 END) AS overdue
        FROM task t
        WHERE t.project_id = :projectId
          AND t.sprint_id IS NOT NULL
          AND t.deleted_at IS NULL
        GROUP BY t.sprint_id
    """)
    List<SprintTaskStatsProjection> getSprintTaskStatsByProjectId(
            @Param("projectId") UUID projectId,
            @Param("currentDate") LocalDate currentDate
    );

    /** #45: task chưa xong đã quá hạn (deadline < today), cùng bộ lọc project/workspace như findTasksApproachingDeadline. */
    @Query("""
        SELECT t FROM Task t
        WHERE t.deletedAt IS NULL AND t.status != 'DONE'
          AND t.deadline IS NOT NULL AND t.deadline < :today
          AND EXISTS (
              SELECT 1 FROM Project p JOIN p.workspace w
              WHERE p.id = t.projectId
                AND p.deletedAt IS NULL AND w.deletedAt IS NULL
                AND p.status = com.tntask.modules.project.entity.ProjectStatus.ACTIVE
                AND p.suspendedAt IS NULL AND w.suspendedAt IS NULL
          )
    """)
    List<Task> findOverdueTasks(@Param("today") LocalDate today);
}
