package com.tntask.modules.activitylog.repository;

import com.tntask.modules.activitylog.entity.ActivityLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ActivityLogRepository extends JpaRepository<ActivityLog, UUID>, JpaSpecificationExecutor<ActivityLog> {

    /**
     * #56: lọc nhật ký project bằng {@link ActivityLogSpecifications#projectLogs}; nạp sẵn user
     * (thay JOIN FETCH, count query không bị fetch).
     */
    @Override
    @EntityGraph(attributePaths = "user")
    Page<ActivityLog> findAll(Specification<ActivityLog> spec, Pageable pageable);

    @Query("SELECT a FROM ActivityLog a JOIN FETCH a.user u WHERE a.projectId = :projectId " +
           "AND a.resourceId = :resourceId ORDER BY a.timestamp DESC")
    List<ActivityLog> findByProjectIdAndResourceIdOrderByTimestampDesc(
            @Param("projectId") UUID projectId,
            @Param("resourceId") UUID resourceId
    );
}
