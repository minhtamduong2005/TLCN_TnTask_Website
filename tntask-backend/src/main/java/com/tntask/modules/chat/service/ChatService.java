package com.tntask.modules.chat.service;

import com.tntask.modules.chat.dto.ChatHistoryResponse;
import com.tntask.modules.chat.dto.ChatMessageResponse;
import com.tntask.modules.chat.dto.FileAttachmentResponse;
import com.tntask.modules.chat.dto.SendMessageRequest;
import com.tntask.modules.chat.entity.FileAttachment;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * ChatService — nghiệp vụ trao đổi tin nhắn, thảo luận task và thread replies (SRS 3.7, FR-CHAT-01 -> FR-CHAT-06).
 */
public interface ChatService {

    /**
     * Gửi tin nhắn mới (qua WebSocket hoặc REST API).
     * Tự động lưu trữ ChatMessage, bóc tách ChatMention, lưu FileAttachment và broadcast tới các topic tương ứng.
     */
    ChatMessageResponse sendMessage(UUID senderId, SendMessageRequest request);

    /**
     * Lấy lịch sử tin nhắn kênh chung của Dự án (hỗ trợ cursor-based pagination theo sentAt).
     */
    ChatHistoryResponse getProjectMessages(UUID projectId, UUID currentUserId, Instant before, int size);

    /**
     * Lấy lịch sử thảo luận trong một Task (hỗ trợ cursor-based pagination).
     */
    ChatHistoryResponse getTaskMessages(UUID taskId, UUID currentUserId, Instant before, int size);

    /**
     * Lấy toàn bộ các tin nhắn trả lời trong một Thread.
     */
    List<ChatMessageResponse> getThreadReplies(UUID parentMessageId, UUID currentUserId);

    /**
     * Tìm kiếm tin nhắn theo từ khóa trong Dự án.
     */
    List<ChatMessageResponse> searchMessages(UUID projectId, UUID currentUserId, String keyword, UUID taskId, int limit);

    /**
     * Tải lên tệp đính kèm phục vụ tin nhắn chat.
     */
    FileAttachmentResponse uploadChatAttachment(UUID projectId, UUID userId, MultipartFile file);

    /**
     * Lấy thực thể FileAttachment có kiểm tra quyền truy cập dự án của người dùng.
     */
    FileAttachment getAttachment(UUID attachmentId, UUID currentUserId);

    /**
     * Tải nội dung tệp đính kèm (byte[]) để streaming về client an toàn.
     */
    byte[] downloadAttachment(UUID attachmentId, UUID currentUserId);
}
