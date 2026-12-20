package com.tntask.modules.dashboard.repository;

import com.tntask.modules.dashboard.entity.AiDashboardInsight;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface AiDashboardInsightRepository extends JpaRepository<AiDashboardInsight, UUID> {

    Optional<AiDashboardInsight> findByProjectIdAndSprintIdIsNullAndLanguage(UUID projectId, String language);

    Optional<AiDashboardInsight> findByProjectIdAndSprintIdAndLanguage(UUID projectId, UUID sprintId, String language);
}
