package com.tntask.modules.chat.controller;

import com.tntask.common.base.BaseResponse;
import com.tntask.common.security.UserPrincipal;
import com.tntask.common.util.SafeFileTypes;
import com.tntask.modules.chat.dto.ChatHistoryResponse;
import com.tntask.modules.chat.dto.ChatMessageResponse;
import com.tntask.modules.chat.dto.FileAttachmentResponse;
import com.tntask.modules.chat.dto.SendMessageRequest;
import com.tntask.modules.chat.entity.FileAttachment;
import com.tntask.modules.chat.service.ChatService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequiredArgsConstructor
@Tag(name = "Chat & Collaboration", description = "Các API trao đổi tin nhắn, thảo luận công việc và đính kèm tệp (SRS Mục 3.7, FR-CHAT-01 -> FR-CHAT-06)")
public class ChatController {

    private final ChatService chatService;

    @PostMapping("/projects/{projectId}/messages")
    @Operation(summary = "Gửi tin nhắn trong kênh Dự án (FR-CHAT-01, FR-CHAT-03)", description = "Gửi tin nhắn văn bản, hỗ trợ reply thread và tệp đính kèm qua REST API")
    public ResponseEntity<BaseResponse<ChatMessageResponse>> sendMessage(
            @PathVariable UUID projectId,
            @AuthenticationPrincipal UserPrincipal currentUser,
            @Valid @RequestBody SendMessageRequest request
    ) {
        request.setProjectId(projectId);
        ChatMessageResponse response = chatService.sendMessage(currentUser.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.ok("Gửi tin nhắn thành công", response));
    }

    @GetMapping("/projects/{projectId}/messages")
    @Operation(summary = "Lấy lịch sử tin nhắn kênh Dự án (FR-CHAT-06)", description = "Hỗ trợ cursor pagination theo sentAt để cuộn tải lịch sử chat mượt mà")
    public ResponseEntity<BaseResponse<ChatHistoryResponse>> getProjectMessages(
            @PathVariable UUID projectId,
            @AuthenticationPrincipal UserPrincipal currentUser,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant before,
            @RequestParam(defaultValue = "30") int size
    ) {
        ChatHistoryResponse response = chatService.getProjectMessages(projectId, currentUser.getId(), before, size);
        return ResponseEntity.ok(BaseResponse.ok(response));
    }

    @GetMapping("/tasks/{taskId}/messages")
    @Operation(summary = "Lấy lịch sử thảo luận trong Task (FR-CHAT-02)", description = "Lấy danh sách trao đổi, bình luận gắn liền với Task cụ thể")
    public ResponseEntity<BaseResponse<ChatHistoryResponse>> getTaskMessages(
            @PathVariable UUID taskId,
            @AuthenticationPrincipal UserPrincipal currentUser,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant before,
            @RequestParam(defaultValue = "30") int size
    ) {
        ChatHistoryResponse response = chatService.getTaskMessages(taskId, currentUser.getId(), before, size);
        return ResponseEntity.ok(BaseResponse.ok(response));
    }

    @GetMapping("/messages/{messageId}/thread")
    @Operation(summary = "Lấy các câu trả lời trong Thread (FR-CHAT-03)", description = "Lấy toàn bộ chuỗi thảo luận con của một tin nhắn gốc")
    public ResponseEntity<BaseResponse<List<ChatMessageResponse>>> getThreadReplies(
            @PathVariable UUID messageId,
            @AuthenticationPrincipal UserPrincipal currentUser
    ) {
        List<ChatMessageResponse> replies = chatService.getThreadReplies(messageId, currentUser.getId());
        return ResponseEntity.ok(BaseResponse.ok(replies));
    }

    @GetMapping("/projects/{projectId}/messages/search")
    @Operation(summary = "Tìm kiếm tin nhắn trong Dự án", description = "Tìm kiếm theo từ khóa nội dung tin nhắn trong phạm vi Dự án")
    public ResponseEntity<BaseResponse<List<ChatMessageResponse>>> searchMessages(
            @PathVariable UUID projectId,
            @AuthenticationPrincipal UserPrincipal currentUser,
            @RequestParam String keyword,
            @RequestParam(required = false) UUID taskId,
            @RequestParam(defaultValue = "20") int limit
    ) {
        List<ChatMessageResponse> results = chatService.searchMessages(projectId, currentUser.getId(), keyword, taskId, limit);
        return ResponseEntity.ok(BaseResponse.ok(results));
    }

    @PostMapping(value = "/projects/{projectId}/attachments", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Tải lên tệp đính kèm tin nhắn (FR-CHAT-05)", description = "Hỗ trợ đính kèm ảnh, tài liệu lên máy chủ trước khi gửi tin nhắn")
    public ResponseEntity<BaseResponse<FileAttachmentResponse>> uploadAttachment(
            @PathVariable UUID projectId,
            @AuthenticationPrincipal UserPrincipal currentUser,
            @RequestParam("file") MultipartFile file
    ) {
        FileAttachmentResponse response = chatService.uploadChatAttachment(projectId, currentUser.getId(), file);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(BaseResponse.ok("Tải tệp lên thành công", response));
    }

    @GetMapping("/chat/attachments/{attachmentId}/download")
    @Operation(summary = "Tải về hoặc xem tệp đính kèm an toàn", description = "Stream trực tiếp dữ liệu tệp đính kèm, vượt qua hạn chế ACL của Cloudinary và xác thực thành viên dự án")
    public ResponseEntity<byte[]> downloadAttachment(
            @PathVariable UUID attachmentId,
            @AuthenticationPrincipal UserPrincipal currentUser,
            @RequestParam(defaultValue = "false") boolean inline
    ) {
        FileAttachment attachment = chatService.getAttachment(attachmentId, currentUser.getId());
        byte[] data = chatService.downloadAttachment(attachmentId, currentUser.getId());

        String rawFileName = attachment.getFileName() != null ? attachment.getFileName() : "attachment";
        String encodedFileName = URLEncoder.encode(rawFileName, StandardCharsets.UTF_8).replace("+", "%20");
        // #114: Content-Type và quyền xem inline do server quyết định theo đuôi tệp trong danh sách trắng,
        // không tin fileType do client tự khai; loại khác (HTML, SVG...) luôn tải về dưới dạng octet-stream.
        MediaType inlineType = SafeFileTypes.inlineMediaType(rawFileName).orElse(null);
        boolean serveInline = inline && inlineType != null;
        MediaType mediaType = inlineType != null ? inlineType : MediaType.APPLICATION_OCTET_STREAM;
        String dispositionType = serveInline ? "inline" : "attachment";
        String fallbackFileName = rawFileName.replaceAll("[^a-zA-Z0-9._-]", "_");
        String contentDisposition = dispositionType + "; filename=\"" + fallbackFileName + "\"; filename*=UTF-8''" + encodedFileName;

        // Xem inline chỉ cho loại không chứa script; chặn script thêm một lớp (CSP sandbox làm hỏng trình xem PDF của Chrome)
        String csp = serveInline ? "script-src 'none'" : "sandbox; default-src 'none'";
        return ResponseEntity.ok()
                .contentType(mediaType)
                .contentLength(data.length)
                .header("X-Content-Type-Options", "nosniff")
                .header("Content-Security-Policy", csp)
                .header(HttpHeaders.CONTENT_DISPOSITION, contentDisposition)
                .body(data);
    }
}
