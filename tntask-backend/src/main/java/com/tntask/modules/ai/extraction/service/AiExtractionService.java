package com.tntask.modules.ai.extraction.service;

import com.tntask.modules.ai.suggestion.dto.AiSuggestionResponse;
import com.tntask.modules.ai.suggestion.dto.ConvertSuggestionRequest;
import com.tntask.modules.task.dto.TaskDetailResponse;

import java.util.List;
import java.util.UUID;

public interface AiExtractionService {

    List<AiSuggestionResponse> extractActionItemsFromMessage(UUID messageId, UUID currentUserId);

    List<AiSuggestionResponse> getSuggestionsForMessage(UUID messageId, UUID currentUserId);

    TaskDetailResponse convertSuggestionToTask(UUID suggestionId, UUID currentUserId);

    TaskDetailResponse convertSuggestionToTask(UUID suggestionId, UUID currentUserId, ConvertSuggestionRequest request);

    AiSuggestionResponse rejectSuggestion(UUID suggestionId, UUID currentUserId);

    AiSuggestionResponse restoreSuggestion(UUID suggestionId, UUID currentUserId);

    List<AiSuggestionResponse> extractSignalsFromMeeting(UUID meetingId, UUID currentUserId);

    List<AiSuggestionResponse> getSuggestionsForMeeting(UUID meetingId, UUID currentUserId);
}
