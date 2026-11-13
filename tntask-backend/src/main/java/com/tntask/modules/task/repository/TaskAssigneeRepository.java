package com.tntask.modules.task.repository;

import com.tntask.modules.task.entity.TaskAssignee;
import com.tntask.modules.task.entity.TaskAssigneeId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Collection;
import java.util.UUID;

@Repository
public interface TaskAssigneeRepository extends JpaRepository<TaskAssignee, TaskAssigneeId> {

    @Query("SELECT ta FROM TaskAssignee ta JOIN FETCH ta.user WHERE ta.task.id = :taskId")
    List<TaskAssignee> findByTaskIdWithUser(@Param("taskId") UUID taskId);

    /** #24: assignee của nhiều task trong một truy vấn. */
    @Query("SELECT ta FROM TaskAssignee ta JOIN FETCH ta.user WHERE ta.task.id IN :taskIds")
    List<TaskAssignee> findByTaskIdInWithUser(@Param("taskIds") Collection<UUID> taskIds);

    List<TaskAssignee> findByTaskId(UUID taskId);

    List<TaskAssignee> findByUserId(UUID userId);

    @Query("SELECT CASE WHEN COUNT(ta) > 0 THEN true ELSE false END FROM TaskAssignee ta WHERE ta.task.id = :taskId AND ta.user.id = :userId")
    boolean existsByTaskIdAndUserId(@Param("taskId") UUID taskId, @Param("userId") UUID userId);

    @Modifying
    @Query("DELETE FROM TaskAssignee ta WHERE ta.task.id = :taskId")
    void deleteByTaskId(@Param("taskId") UUID taskId);

    @Modifying
    @Query("DELETE FROM TaskAssignee ta WHERE ta.task.id = :taskId AND ta.user.id = :userId")
    void deleteByTaskIdAndUserId(@Param("taskId") UUID taskId, @Param("userId") UUID userId);

    @Modifying
    @Query(nativeQuery = true, value = """
        DELETE FROM task_assignee
        WHERE user_id = :userId
          AND task_id IN (
              SELECT t.id
              FROM task t
              WHERE t.project_id = :projectId
                AND t.deleted_at IS NULL
                AND t.status != 'DONE'
          )
    """)
    int deleteUncompletedByUserIdAndProjectId(@Param("userId") UUID userId, @Param("projectId") UUID projectId);

    @Modifying
    @Query(nativeQuery = true, value = """
        DELETE FROM task_assignee
        WHERE user_id = :userId
          AND task_id IN (
              SELECT t.id
              FROM task t
              JOIN project p ON t.project_id = p.id
              WHERE p.workspace_id = :workspaceId
                AND p.deleted_at IS NULL
                AND t.deleted_at IS NULL
                AND t.status != 'DONE'
          )
    """)
    int deleteUncompletedByUserIdAndWorkspaceId(@Param("userId") UUID userId, @Param("workspaceId") UUID workspaceId);
}
