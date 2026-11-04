package com.tntask.modules.activitylog.repository;

import com.tntask.modules.activitylog.entity.ActivityAction;
import com.tntask.modules.activitylog.entity.ActivityLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Repository
public interface ActivityLogRepository extends JpaRepository<ActivityLog, UUID> {

    @Query(
            value = "SELECT a FROM ActivityLog a JOIN FETCH a.user u WHERE a.projectId = :projectId " +
                    "AND (:action IS NULL OR a.action = :action) " +
                    "AND (:userId IS NULL OR a.user.id = :userId) " +
                    "AND (:resourceType IS NULL OR a.resourceType = :resourceType) " +
                    "AND (:fromTime IS NULL OR a.timestamp >= :fromTime) " +
                    "AND (:toTime IS NULL OR a.timestamp <= :toTime)",
            countQuery = "SELECT count(a) FROM ActivityLog a WHERE a.projectId = :projectId " +
                    "AND (:action IS NULL OR a.action = :action) " +
                    "AND (:userId IS NULL OR a.user.id = :userId) " +
                    "AND (:resourceType IS NULL OR a.resourceType = :resourceType) " +
                    "AND (:fromTime IS NULL OR a.timestamp >= :fromTime) " +
                    "AND (:toTime IS NULL OR a.timestamp <= :toTime)"
    )
    Page<ActivityLog> findProjectLogs(
            @Param("projectId") UUID projectId,
            @Param("action") ActivityAction action,
            @Param("userId") UUID userId,
            @Param("resourceType") String resourceType,
            @Param("fromTime") Instant fromTime,
            @Param("toTime") Instant toTime,
            Pageable pageable
    );

    @Query("SELECT a FROM ActivityLog a JOIN FETCH a.user u WHERE a.projectId = :projectId " +
           "AND a.resourceId = :resourceId ORDER BY a.timestamp DESC")
    List<ActivityLog> findByProjectIdAndResourceIdOrderByTimestampDesc(
            @Param("projectId") UUID projectId,
            @Param("resourceId") UUID resourceId
    );
}

