package com.tntask.modules.task.repository;

import com.tntask.modules.task.entity.TaskDependency;
import com.tntask.modules.task.entity.TaskDependencyId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Collection;
import com.tntask.common.base.IdCountProjection;
import java.util.UUID;

@Repository
public interface TaskDependencyRepository extends JpaRepository<TaskDependency, TaskDependencyId> {

    @Query("SELECT td FROM TaskDependency td JOIN FETCH td.dependsOnTask WHERE td.task.id = :taskId")
    List<TaskDependency> findByTaskIdWithDependsOnTask(@Param("taskId") UUID taskId);

    /** #24: số task mà mỗi task phụ thuộc vào. */
    @Query("SELECT td.task.id AS id, COUNT(td) AS count FROM TaskDependency td WHERE td.task.id IN :taskIds GROUP BY td.task.id")
    List<IdCountProjection> countByTaskIdIn(@Param("taskIds") Collection<UUID> taskIds);

    @Query("SELECT td FROM TaskDependency td JOIN FETCH td.task WHERE td.dependsOnTask.id = :dependsOnTaskId")
    List<TaskDependency> findByDependsOnTaskIdWithTask(@Param("dependsOnTaskId") UUID dependsOnTaskId);

    @Query("SELECT CASE WHEN COUNT(td) > 0 THEN true ELSE false END FROM TaskDependency td WHERE td.task.id = :taskId AND td.dependsOnTask.id = :dependsOnTaskId")
    boolean existsByTaskIdAndDependsOnTaskId(@Param("taskId") UUID taskId, @Param("dependsOnTaskId") UUID dependsOnTaskId);

    @Modifying
    @Query("DELETE FROM TaskDependency td WHERE td.task.id = :taskId AND td.dependsOnTask.id = :dependsOnTaskId")
    void deleteByTaskIdAndDependsOnTaskId(@Param("taskId") UUID taskId, @Param("dependsOnTaskId") UUID dependsOnTaskId);

    @Modifying
    @Query("DELETE FROM TaskDependency td WHERE td.task.id = :taskId OR td.dependsOnTask.id = :taskId")
    void deleteAllByTaskId(@Param("taskId") UUID taskId);

    /**
     * #20: id các task mà taskId phụ thuộc vào (cạnh đi ra), dùng cho DFS phát hiện vòng.
     */
    @Query("SELECT d.id.dependsOnTaskId FROM TaskDependency d WHERE d.id.taskId = :taskId")
    List<UUID> findDependsOnTaskIdsByTaskId(@Param("taskId") UUID taskId);
}
