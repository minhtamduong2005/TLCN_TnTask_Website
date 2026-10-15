package com.tntask.modules.ai.trace.repository;

import com.tntask.modules.ai.trace.entity.AiTraceLink;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface AiTraceLinkRepository extends JpaRepository<AiTraceLink, UUID> {

    List<AiTraceLink> findByTaskId(UUID taskId);

    List<AiTraceLink> findByAiSuggestionId(UUID aiSuggestionId);
}
