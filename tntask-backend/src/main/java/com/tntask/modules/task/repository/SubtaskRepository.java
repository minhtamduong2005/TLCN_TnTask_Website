package com.tntask.modules.task.repository;

import com.tntask.modules.task.entity.Subtask;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Collection;
import com.tntask.modules.task.dto.SubtaskCountProjection;
import java.util.UUID;

@Repository
public interface SubtaskRepository extends JpaRepository<Subtask, UUID> {

    @Query("SELECT s FROM Subtask s LEFT JOIN FETCH s.assignee WHERE s.task.id = :taskId ORDER BY s.createdAt ASC")
    List<Subtask> findByTaskIdWithAssignee(@Param("taskId") UUID taskId);

    /** #24: số subtask tổng và DONE của nhiều task. */
    @Query("""
        SELECT s.task.id AS taskId, COUNT(s) AS total,
               SUM(CASE WHEN s.status = 'DONE' THEN 1 ELSE 0 END) AS done
        FROM Subtask s WHERE s.task.id IN :taskIds GROUP BY s.task.id
    """)
    List<SubtaskCountProjection> countTotalAndDoneByTaskIdIn(@Param("taskIds") Collection<UUID> taskIds);

    List<Subtask> findByTaskIdOrderByCreatedAtAsc(UUID taskId);

    long countByTaskId(UUID taskId);

    long countByTaskIdAndStatus(UUID taskId, String status);

    @Modifying
    @Query("DELETE FROM Subtask s WHERE s.task.id = :taskId")
    void deleteByTaskId(@Param("taskId") UUID taskId);

    @Modifying
    @Query(nativeQuery = true, value = """
        UPDATE subtask
        SET assignee_id = NULL,
            updated_at = NOW()
        WHERE assignee_id = :userId
          AND status != 'DONE'
          AND task_id IN (
              SELECT t.id
              FROM task t
              WHERE t.project_id = :projectId
                AND t.deleted_at IS NULL
          )
    """)
    int unassignUncompletedByUserIdAndProjectId(@Param("userId") UUID userId, @Param("projectId") UUID projectId);

    @Modifying
    @Query(nativeQuery = true, value = """
        UPDATE subtask
        SET assignee_id = NULL,
            updated_at = NOW()
        WHERE assignee_id = :userId
          AND status != 'DONE'
          AND task_id IN (
              SELECT t.id
              FROM task t
              JOIN project p ON t.project_id = p.id
              WHERE p.workspace_id = :workspaceId
                AND p.deleted_at IS NULL
                AND t.deleted_at IS NULL
          )
    """)
    int unassignUncompletedByUserIdAndWorkspaceId(@Param("userId") UUID userId, @Param("workspaceId") UUID workspaceId);
}
