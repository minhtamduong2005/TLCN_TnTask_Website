package com.tntask.modules.chat.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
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

    @Size(max = 5000, message = "Tin nhắn tối đa 5000 ký tự")
    private String content;

    @Size(max = 50, message = "Tối đa 50 người được nhắc")
    private List<UUID> mentionedUserIds;

    @Size(max = 20, message = "Tối đa 20 tệp đính kèm")
    private List<@Valid FileAttachmentRequest> attachments;

    // #32: id tạm do client sinh, server chép lại vào response để ghép tin lạc quan
    @Size(max = 100, message = "Mã tin nhắn tạm tối đa 100 ký tự")
    private String clientMessageId;
}
