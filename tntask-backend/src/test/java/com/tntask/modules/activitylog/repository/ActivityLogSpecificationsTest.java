package com.tntask.modules.activitylog.repository;

import com.tntask.modules.activitylog.entity.ActivityAction;
import com.tntask.modules.activitylog.entity.ActivityLog;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Root;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Answers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ActivityLogSpecificationsTest {

    @Mock(answer = Answers.RETURNS_DEEP_STUBS)
    private Root<ActivityLog> root;

    @Mock
    private CriteriaQuery<?> query;

    @Mock
    private CriteriaBuilder cb;

    private final UUID projectId = UUID.randomUUID();

    @Test
    @DisplayName("#56: không có bộ lọc thì chỉ lọc theo projectId (không bind tham số null)")
    void projectLogs_OnlyProject_WhenFiltersNull() {
        ActivityLogSpecifications.projectLogs(projectId, null, null, null, null, null)
                .toPredicate(root, query, cb);

        verify(cb, times(1)).equal(any(), eq(projectId));
        verify(cb, never()).equal(any(), (Object) isNull());
        verify(cb, never()).greaterThanOrEqualTo(any(Path.class), any(Instant.class));
        verify(cb, never()).lessThanOrEqualTo(any(Path.class), any(Instant.class));
    }

    @Test
    @DisplayName("#56: mỗi bộ lọc khác null thêm đúng một điều kiện")
    void projectLogs_AllFilters_AddsEachPredicate() {
        UUID userId = UUID.randomUUID();
        Instant from = Instant.parse("2026-01-01T00:00:00Z");
        Instant to = Instant.parse("2026-02-01T00:00:00Z");

        ActivityLogSpecifications.projectLogs(projectId, ActivityAction.TASK_CREATED, userId, "TASK", from, to)
                .toPredicate(root, query, cb);

        verify(cb).equal(any(), eq(projectId));
        verify(cb).equal(any(), eq(ActivityAction.TASK_CREATED));
        verify(cb).equal(any(), eq(userId));
        verify(cb).equal(any(), eq("TASK"));
        verify(cb, times(4)).equal(any(), any(Object.class));
        verify(cb).greaterThanOrEqualTo(any(Path.class), eq(from));
        verify(cb).lessThanOrEqualTo(any(Path.class), eq(to));
    }
}
