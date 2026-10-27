package com.tntask.modules.ai.suggestion.repository;

import com.tntask.modules.ai.suggestion.entity.AiSuggestion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface AiSuggestionRepository extends JpaRepository<AiSuggestion, UUID> {

    List<AiSuggestion> findByChatMessageIdOrderByCreatedAtDesc(UUID chatMessageId);

    List<AiSuggestion> findByMeetingTranscriptIdOrderByCreatedAtDesc(UUID meetingTranscriptId);

    long countByMeetingTranscriptId(UUID meetingTranscriptId);

    List<AiSuggestion> findByRelatedTaskIdOrderByCreatedAtDesc(UUID relatedTaskId);
}
