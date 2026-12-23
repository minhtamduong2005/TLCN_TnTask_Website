package com.tntask.modules.chat.service;

import com.tntask.common.base.IdCountProjection;
import com.tntask.common.exception.AppException;
import com.tntask.common.tx.AfterCommit;
import com.tntask.modules.auth.entity.User;
import com.tntask.modules.auth.repository.UserRepository;
import com.tntask.modules.auth.service.CloudinaryService;
import com.tntask.modules.chat.dto.ChatHistoryResponse;
import com.tntask.modules.chat.dto.ChatMentionResponse;
import com.tntask.modules.chat.dto.ChatMessageResponse;
import com.tntask.modules.chat.dto.ChatSenderResponse;
import com.tntask.modules.chat.dto.FileAttachmentRequest;
import com.tntask.modules.chat.dto.FileAttachmentResponse;
import com.tntask.modules.chat.dto.SendMessageRequest;
import com.tntask.modules.chat.entity.ChatMention;
import com.tntask.modules.chat.entity.ChatMentionId;
import com.tntask.modules.chat.entity.ChatMessage;
import com.tntask.modules.chat.entity.FileAttachment;
import com.tntask.modules.chat.repository.ChatMentionRepository;
import com.tntask.modules.chat.repository.ChatMessageRepository;
import com.tntask.modules.chat.repository.FileAttachmentRepository;
import com.tntask.modules.project.entity.Project;
import com.tntask.modules.project.service.ProjectSecurityService;
import com.tntask.modules.notification.service.NotificationService;
import com.tntask.modules.task.entity.Task;
import com.tntask.modules.task.repository.TaskRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.http.HttpStatus;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class ChatServiceImpl implements ChatService {

    private final ChatMessageRepository chatMessageRepository;
    private final ChatMentionRepository chatMentionRepository;
    private final FileAttachmentRepository fileAttachmentRepository;
    private final ProjectSecurityService projectSecurityService;
    private final TaskRepository taskRepository;
    private final UserRepository userRepository;
    private final SimpMessagingTemplate messagingTemplate;
    private final CloudinaryService cloudinaryService;
    private final NotificationService notificationService;

    @Override
    @Transactional
    public ChatMessageResponse sendMessage(UUID senderId, SendMessageRequest request) {
        if (request.getProjectId() == null) {
            throw new AppException("ID Dự án là bắt buộc khi gửi tin nhắn", HttpStatus.BAD_REQUEST);
        }

        Project project = projectSecurityService.getAccessibleProject(request.getProjectId());

        projectSecurityService.requireProjectMember(project, senderId);
        // #8: dự án/workspace bị tạm đình chỉ hoặc đã lưu trữ thì không gửi tin nhắn
        projectSecurityService.requireWritable(project);

        User sender = userRepository.findById(senderId)
                .orElseThrow(() -> new AppException("Không tìm thấy người gửi", HttpStatus.NOT_FOUND));

        Task task = null;
        ChatMessage parentMessage = null;
        if (request.getParentMessageId() != null) {
            parentMessage = chatMessageRepository.findById(request.getParentMessageId())
                    .orElseThrow(() -> new AppException("Không tìm thấy tin nhắn gốc để trả lời", HttpStatus.NOT_FOUND));
            if (!parentMessage.getProject().getId().equals(project.getId())) {
                throw new AppException("Tin nhắn gốc không thuộc Dự án này", HttpStatus.BAD_REQUEST);
            }
            // FR-CHAT-03 (#33): thread chỉ một cấp, không trả lời vào một phản hồi
            if (parentMessage.getParentMessage() != null) {
                throw new AppException("Chỉ có thể trả lời tin nhắn gốc, không trả lời một phản hồi", HttpStatus.BAD_REQUEST);
            }
            // Phản hồi luôn cùng công việc với tin nhắn gốc (#33)
            UUID parentTaskId = parentMessage.getTask() != null ? parentMessage.getTask().getId() : null;
            if (request.getTaskId() != null && !request.getTaskId().equals(parentTaskId)) {
                throw new AppException("Phản hồi phải cùng công việc với tin nhắn gốc", HttpStatus.BAD_REQUEST);
            }
            task = parentMessage.getTask();
            // #70: không gắn phản hồi vào công việc đã xóa mềm
            if (task != null && task.getDeletedAt() != null) {
                throw new AppException("Công việc của tin nhắn gốc đã bị xóa", HttpStatus.BAD_REQUEST);
            }
        } else if (request.getTaskId() != null) {
            task = taskRepository.findByIdAndDeletedAtIsNull(request.getTaskId())
                    .orElseThrow(() -> new AppException("Không tìm thấy Task", HttpStatus.NOT_FOUND));
            if (!task.getProjectId().equals(project.getId())) {
                throw new AppException("Task không thuộc Dự án này", HttpStatus.BAD_REQUEST);
            }
        }

        boolean hasContent = StringUtils.hasText(request.getContent());
        boolean hasAttachments = request.getAttachments() != null && !request.getAttachments().isEmpty();
        if (!hasContent && !hasAttachments) {
            throw new AppException("Nội dung tin nhắn hoặc tệp đính kèm không được để trống", HttpStatus.BAD_REQUEST);
        }

        // fileUrl do client gửi lên: chỉ nhận tệp trong uploadDir hoặc Cloudinary của hệ thống (#25)
        if (hasAttachments) {
            for (FileAttachmentRequest attReq : request.getAttachments()) {
                if (attReq == null || !cloudinaryService.isTrustedFileUrl(attReq.getFileUrl())) {
                    throw new AppException("Tệp đính kèm không hợp lệ", HttpStatus.BAD_REQUEST);
                }
            }
        }

        String finalContent = hasContent ? request.getContent().trim() : "";

        ChatMessage message = ChatMessage.builder()
                .project(project)
                .task(task)
                .sender(sender)
                .parentMessage(parentMessage)
                .content(finalContent)
                .sentAt(Instant.now())
                .build();

        final ChatMessage savedMessage = chatMessageRepository.save(message);

        // Lưu @mentions nếu có
        List<ChatMentionResponse> mentionResponses = new ArrayList<>();
        if (request.getMentionedUserIds() != null && !request.getMentionedUserIds().isEmpty()) {
            // BR-CHAT-01 (#30): chỉ mention thành viên ACTIVE của dự án (Workspace Owner được tính); id khác bỏ qua, id trùng chỉ tính một lần
            for (UUID mentionedUserId : new java.util.LinkedHashSet<>(request.getMentionedUserIds())) {
                if (mentionedUserId == null || projectSecurityService.getCurrentUserRole(project, mentionedUserId) == null) {
                    continue;
                }
                userRepository.findById(mentionedUserId).ifPresent(mentionedUser -> {
                    ChatMention mention = ChatMention.builder()
                            .id(new ChatMentionId(savedMessage.getId(), mentionedUserId))
                            .chatMessage(savedMessage)
                            .user(mentionedUser)
                            .build();
                    chatMentionRepository.save(mention);

                    mentionResponses.add(ChatMentionResponse.builder()
                            .userId(mentionedUser.getId())
                            .fullName(mentionedUser.getFullName())
                            .email(mentionedUser.getEmail())
                            .build());

                    if (!mentionedUserId.equals(senderId)) {
                        notificationService.createNotification(
                                mentionedUserId,
                                "CHAT_MENTION",
                                sender.getFullName() + " đã nhắc đến bạn trong dự án " + project.getName(),
                                savedMessage.getContent(),
                                "CHAT_MESSAGE",
                                savedMessage.getId()
                        );
                    }
                });
            }
        }

        // Lưu FileAttachments nếu có
        List<FileAttachmentResponse> attachmentResponses = new ArrayList<>();
        if (request.getAttachments() != null && !request.getAttachments().isEmpty()) {
            for (FileAttachmentRequest attReq : request.getAttachments()) {
                FileAttachment attachment = FileAttachment.builder()
                        .chatMessage(savedMessage)
                        .fileName(attReq.getFileName())
                        .fileUrl(attReq.getFileUrl())
                        .fileType(attReq.getFileType())
                        .fileSize(attReq.getFileSize())
                        .build();
                attachment = fileAttachmentRepository.save(attachment);
                attachmentResponses.add(mapToFileAttachmentResponse(attachment));
            }
        }

        ChatMessageResponse response = mapToChatMessageResponse(savedMessage, mentionResponses, attachmentResponses, 0);
        response.setClientMessageId(request.getClientMessageId());

        // Broadcast realtime qua WebSocket
        broadcastMessage(response);

        return response;
    }

    @Override
    @Transactional(readOnly = true)
    public ChatHistoryResponse getProjectMessages(UUID projectId, UUID currentUserId, Instant before, int size) {
        Project project = projectSecurityService.getAccessibleProject(projectId);

        projectSecurityService.requireProjectMember(project, currentUserId);

        int pageSize = Math.max(1, Math.min(size, 100));
        Pageable pageable = PageRequest.of(0, pageSize);

        Slice<ChatMessage> slice = before == null
                ? chatMessageRepository.findByProjectIdAndTaskIdIsNullAndParentMessageIsNullOrderBySentAtDesc(projectId, pageable)
                : chatMessageRepository.findByProjectIdAndTaskIdIsNullAndParentMessageIsNullAndSentAtBeforeOrderBySentAtDesc(projectId, before, pageable);

        List<ChatMessageResponse> responses = mapToChatMessageResponses(slice.getContent());

        Instant nextCursor = null;
        if (!responses.isEmpty() && slice.hasNext()) {
            nextCursor = responses.get(responses.size() - 1).getSentAt();
        }

        return ChatHistoryResponse.builder()
                .messages(responses)
                .hasMore(slice.hasNext())
                .nextCursor(nextCursor)
                .totalReturned(responses.size())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public ChatHistoryResponse getTaskMessages(UUID taskId, UUID currentUserId, Instant before, int size) {
        Task task = taskRepository.findByIdAndDeletedAtIsNull(taskId)
                .orElseThrow(() -> new AppException("Không tìm thấy Task", HttpStatus.NOT_FOUND));

        Project project = projectSecurityService.getAccessibleProject(task.getProjectId());

        projectSecurityService.requireProjectMember(project, currentUserId);

        int pageSize = Math.max(1, Math.min(size, 100));
        Pageable pageable = PageRequest.of(0, pageSize);

        Slice<ChatMessage> slice = before == null
                ? chatMessageRepository.findByTaskIdAndParentMessageIsNullOrderBySentAtDesc(taskId, pageable)
                : chatMessageRepository.findByTaskIdAndParentMessageIsNullAndSentAtBeforeOrderBySentAtDesc(taskId, before, pageable);

        List<ChatMessageResponse> responses = mapToChatMessageResponses(slice.getContent());

        Instant nextCursor = null;
        if (!responses.isEmpty() && slice.hasNext()) {
            nextCursor = responses.get(responses.size() - 1).getSentAt();
        }

        return ChatHistoryResponse.builder()
                .messages(responses)
                .hasMore(slice.hasNext())
                .nextCursor(nextCursor)
                .totalReturned(responses.size())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ChatMessageResponse> getThreadReplies(UUID parentMessageId, UUID currentUserId) {
        ChatMessage parentMessage = chatMessageRepository.findById(parentMessageId)
                .orElseThrow(() -> new AppException("Không tìm thấy tin nhắn gốc", HttpStatus.NOT_FOUND));

        Project project = projectSecurityService.getAccessibleProject(parentMessage.getProject().getId());
        projectSecurityService.requireProjectMember(project, currentUserId);

        List<ChatMessage> replies = chatMessageRepository.findByParentMessageIdOrderBySentAtAsc(parentMessageId);
        return mapToChatMessageResponses(replies);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ChatMessageResponse> searchMessages(UUID projectId, UUID currentUserId, String keyword, UUID taskId, int limit) {
        Project project = projectSecurityService.getAccessibleProject(projectId);

        projectSecurityService.requireProjectMember(project, currentUserId);

        // #33: không có taskId -> chỉ tin kênh dự án; có taskId -> chỉ tin của công việc đó
        if (taskId != null) {
            Task task = taskRepository.findByIdAndDeletedAtIsNull(taskId)
                    .orElseThrow(() -> new AppException("Không tìm thấy Task", HttpStatus.NOT_FOUND));
            if (!task.getProjectId().equals(project.getId())) {
                throw new AppException("Task không thuộc Dự án này", HttpStatus.BAD_REQUEST);
            }
        }

        int maxLimit = Math.max(1, Math.min(limit, 50));
        String pattern = escapeLike(keyword.trim());
        Slice<ChatMessage> slice = taskId == null
                ? chatMessageRepository.searchChannelMessages(projectId, pattern, PageRequest.of(0, maxLimit))
                : chatMessageRepository.searchTaskMessages(projectId, taskId, pattern, PageRequest.of(0, maxLimit));

        return mapToChatMessageResponses(slice.getContent());
    }

    /** Escape ký tự đặc biệt của LIKE; ký tự escape là '!', khớp ESCAPE '!' trong query (#33). */
    static String escapeLike(String s) {
        return s.replace("!", "!!").replace("%", "!%").replace("_", "!_");
    }

    @Override
    @Transactional
    public FileAttachmentResponse uploadChatAttachment(UUID projectId, UUID userId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new AppException("Vui lòng chọn tệp để tải lên", HttpStatus.BAD_REQUEST);
        }

        // Giới hạn 25MB cho tệp đính kèm
        if (file.getSize() > 25 * 1024 * 1024) {
            throw new AppException("Kích thước tệp không được vượt quá 25MB", HttpStatus.BAD_REQUEST);
        }

        Project project = projectSecurityService.getAccessibleProject(projectId);

        projectSecurityService.requireProjectMember(project, userId);
        projectSecurityService.requireWritable(project);

        String originalFilename = StringUtils.cleanPath(
                file.getOriginalFilename() != null ? file.getOriginalFilename() : "attachment"
        );
        String fileUrl = cloudinaryService.uploadFile(file, "tntask/chat/" + projectId);

        return FileAttachmentResponse.builder()
                .fileName(originalFilename)
                .fileUrl(fileUrl)
                .fileType(file.getContentType())
                .fileSize(file.getSize())
                .uploadedAt(Instant.now())
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public FileAttachment getAttachment(UUID attachmentId, UUID currentUserId) {
        FileAttachment attachment = fileAttachmentRepository.findById(attachmentId)
                .orElseThrow(() -> new AppException("Không tìm thấy tệp đính kèm", HttpStatus.NOT_FOUND));

        // FR-PRJ-06 / BR-WS-04: luôn xác định được project còn truy cập được, nếu không thì coi như tệp không tồn tại
        UUID projectId = null;
        if (attachment.getChatMessage() != null) {
            projectId = attachment.getChatMessage().getProject().getId();
        } else if (attachment.getTask() != null && attachment.getTask().getDeletedAt() == null) {
            projectId = attachment.getTask().getProjectId();
        }
        if (projectId == null) {
            throw new AppException("Không tìm thấy tệp đính kèm", HttpStatus.NOT_FOUND);
        }

        Project project = projectSecurityService.getAccessibleProject(projectId);
        projectSecurityService.requireProjectMember(project, currentUserId);

        return attachment;
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] downloadAttachment(UUID attachmentId, UUID currentUserId) {
        FileAttachment attachment = getAttachment(attachmentId, currentUserId);
        return cloudinaryService.downloadFile(attachment.getFileUrl());
    }

    private void broadcastMessage(ChatMessageResponse response) {
        // #113: chỉ phát sau khi giao dịch commit; rollback thì không phát gì
        AfterCommit.run(() -> {
            try {
                // Kênh Project
                messagingTemplate.convertAndSend("/topic/project/" + response.getProjectId(), response);

                // Kênh Task (nếu có)
                if (response.getTaskId() != null) {
                    messagingTemplate.convertAndSend("/topic/task/" + response.getTaskId(), response);
                }

                // Kênh Thread Reply (nếu có)
                if (response.getParentMessageId() != null) {
                    messagingTemplate.convertAndSend(
                            "/topic/message/" + response.getParentMessageId() + "/replies", response
                    );
                }
            } catch (Exception e) {
                log.error("Lỗi khi phát sự kiện WebSocket chat: {}", e.getMessage(), e);
            }
        });
    }

    @SuppressWarnings("unused")
    private ChatMessageResponse mapToChatMessageResponse(ChatMessage message) {
        return mapToChatMessageResponses(List.of(message)).get(0);
    }

    /**
     * #34: dựng cả trang tin nhắn với 3 truy vấn lô (số reply, mention kèm user, tệp đính kèm),
     * không truy vấn theo từng tin. Người gửi đã được nạp sẵn bằng @EntityGraph ở repository.
     */
    private List<ChatMessageResponse> mapToChatMessageResponses(List<ChatMessage> messages) {
        if (messages.isEmpty()) {
            return List.of();
        }
        List<UUID> ids = messages.stream().map(ChatMessage::getId).toList();

        Map<UUID, Long> replyCounts = new HashMap<>();
        for (IdCountProjection c : chatMessageRepository.countRepliesGroupedByParentIdIn(ids)) {
            replyCounts.put(c.getId(), c.getCount());
        }
        Map<UUID, List<ChatMentionResponse>> mentions = new HashMap<>();
        for (ChatMention m : chatMentionRepository.findByChatMessageIdInWithUser(ids)) {
            mentions.computeIfAbsent(m.getChatMessage().getId(), k -> new ArrayList<>()).add(ChatMentionResponse.builder()
                    .userId(m.getUser().getId())
                    .fullName(m.getUser().getFullName())
                    .email(m.getUser().getEmail())
                    .build());
        }
        Map<UUID, List<FileAttachmentResponse>> attachments = new HashMap<>();
        for (FileAttachment a : fileAttachmentRepository.findByChatMessageIdIn(ids)) {
            attachments.computeIfAbsent(a.getChatMessage().getId(), k -> new ArrayList<>()).add(mapToFileAttachmentResponse(a));
        }

        return messages.stream().map(m -> mapToChatMessageResponse(
                m,
                mentions.getOrDefault(m.getId(), List.of()),
                attachments.getOrDefault(m.getId(), List.of()),
                replyCounts.getOrDefault(m.getId(), 0L)
        )).toList();
    }

    private ChatMessageResponse mapToChatMessageResponse(
            ChatMessage message,
            List<ChatMentionResponse> mentions,
            List<FileAttachmentResponse> attachments,
            long replyCount
    ) {
        User sender = message.getSender();
        ChatSenderResponse senderResponse = ChatSenderResponse.builder()
                .id(sender.getId())
                .fullName(sender.getFullName())
                .email(sender.getEmail())
                .avatarUrl(sender.getAvatarUrl())
                .build();

        return ChatMessageResponse.builder()
                .id(message.getId())
                .projectId(message.getProject().getId())
                .taskId(message.getTask() != null ? message.getTask().getId() : null)
                .sender(senderResponse)
                .parentMessageId(message.getParentMessage() != null ? message.getParentMessage().getId() : null)
                .content(message.getContent())
                .sentAt(message.getSentAt() != null ? message.getSentAt() : Instant.now())
                .mentions(mentions)
                .attachments(attachments)
                .replyCount(replyCount)
                .build();
    }

    private FileAttachmentResponse mapToFileAttachmentResponse(FileAttachment att) {
        return FileAttachmentResponse.builder()
                .id(att.getId())
                .fileName(att.getFileName())
                .fileUrl(att.getFileUrl())
                .fileType(att.getFileType())
                .fileSize(att.getFileSize())
                .uploadedAt(att.getUploadedAt())
                .build();
    }
}
