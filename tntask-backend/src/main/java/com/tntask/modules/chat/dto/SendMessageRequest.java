package com.tntask.modules.chat.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;
import java.util.UUID;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SendMessageRequest {

    private UUID projectId;

    private UUID taskId;

    private UUID parentMessageId;

    private String content;

    private List<UUID> mentionedUserIds;

    private List<FileAttachmentRequest> attachments;
}
