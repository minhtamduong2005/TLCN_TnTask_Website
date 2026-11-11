package com.tntask.modules.activitylog.repository;

import com.tntask.modules.activitylog.entity.ActivityAction;
import com.tntask.modules.activitylog.entity.ActivityLog;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * #56: Điều kiện lọc nhật ký project. Chỉ thêm predicate cho tham số khác null,
 * thay cho JPQL ":param IS NULL OR ..." làm PostgreSQL không suy được kiểu tham số (SQLState 42P18).
 */
public final class ActivityLogSpecifications {

    private ActivityLogSpecifications() {
    }

    public static Specification<ActivityLog> projectLogs(UUID projectId, ActivityAction action, UUID userId,
                                                         String resourceType, Instant fromTime, Instant toTime) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("projectId"), projectId));
            if (action != null) {
                predicates.add(cb.equal(root.get("action"), action));
            }
            if (userId != null) {
                predicates.add(cb.equal(root.get("user").get("id"), userId));
            }
            if (resourceType != null) {
                predicates.add(cb.equal(root.get("resourceType"), resourceType));
            }
            if (fromTime != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("timestamp"), fromTime));
            }
            if (toTime != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("timestamp"), toTime));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }
}
