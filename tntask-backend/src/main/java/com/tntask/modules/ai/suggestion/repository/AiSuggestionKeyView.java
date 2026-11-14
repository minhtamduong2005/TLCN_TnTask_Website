package com.tntask.modules.ai.suggestion.repository;

/**
 * #68/#78: khóa (type, title) của gợi ý, đọc bằng projection để không nạp entity vào persistence context.
 */
public interface AiSuggestionKeyView {
    String getType();

    String getTitle();
}
