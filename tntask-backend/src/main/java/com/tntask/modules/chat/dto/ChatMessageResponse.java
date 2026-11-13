package com.tntask.modules.chat.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ChatMessageResponse {
    private UUID id;
    private UUID projectId;
    private UUID taskId;
    private ChatSenderResponse sender;
    private UUID parentMessageId;
    private String content;
    private Instant sentAt;
    private List<ChatMentionResponse> mentions;
    private List<FileAttachmentResponse> attachments;
    private long replyCount;
    // #32: chép lại từ SendMessageRequest; null với tin tải từ lịch sử
    private String clientMessageId;
}
