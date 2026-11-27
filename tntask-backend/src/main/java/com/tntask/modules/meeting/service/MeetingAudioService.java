package com.tntask.modules.meeting.service;

import com.tntask.common.exception.AppException;
import com.tntask.common.tx.AfterCommit;
import com.tntask.modules.meeting.dto.MeetingAudioUploadResponse;
import com.tntask.modules.meeting.entity.Meeting;
import com.tntask.modules.meeting.entity.MeetingAudio;
import com.tntask.modules.meeting.entity.MeetingParticipant;
import com.tntask.modules.meeting.entity.MeetingStatus;
import com.tntask.modules.meeting.entity.MeetingTranscript;
import com.tntask.modules.meeting.entity.TranscriptSource;
import com.tntask.modules.meeting.entity.TranscriptStatus;
import com.tntask.modules.meeting.repository.MeetingAudioRepository;
import com.tntask.modules.meeting.repository.MeetingParticipantRepository;
import com.tntask.modules.meeting.repository.MeetingRepository;
import com.tntask.modules.meeting.repository.MeetingTranscriptRepository;
import com.tntask.modules.meeting.storage.MeetingAudioProperties;
import com.tntask.modules.meeting.storage.MeetingAudioStorage;
import com.tntask.modules.project.service.ProjectSecurityService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Nhận file ghi âm micro của từng người trong phòng họp (FR-MEET-05, BR-MEET-02).
 * File lưu ngoài uploads/ (không phục vụ công khai) và chỉ dùng để tạo biên bản tự động.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MeetingAudioService {

    /** MIME cơ sở được nhận → đuôi file. audio/mp4 là định dạng Safari ghi. */
    private static final Map<String, String> ALLOWED_MIME = Map.of(
            "audio/webm", "webm",
            "audio/ogg", "ogg",
            "audio/mp4", "m4a"
    );

    private final MeetingRepository meetingRepository;
    private final MeetingParticipantRepository meetingParticipantRepository;
    private final MeetingTranscriptRepository meetingTranscriptRepository;
    private final MeetingAudioRepository meetingAudioRepository;
    private final ProjectSecurityService projectSecurityService;
    private final MeetingAudioStorage storage;
    private final MeetingAudioProperties properties;
    private final MeetingRecordingProcessor recordingProcessor;

    @Transactional
    public MeetingAudioUploadResponse uploadAudio(UUID meetingId, MultipartFile file, Long recordingStartedAt,
                                                  Long durationMs, UUID currentUserId) {
        if (!properties.isEnabled()) {
            throw new AppException("Tính năng ghi âm cuộc họp đang tắt", HttpStatus.BAD_REQUEST);
        }

        Meeting meeting = meetingRepository.findById(meetingId)
                .orElseThrow(() -> new AppException("Không tìm thấy cuộc họp", HttpStatus.NOT_FOUND));
        projectSecurityService.getAccessibleProject(meeting.getProject().getId());
        projectSecurityService.requireProjectMember(meeting.getProject(), currentUserId);

        // Chỉ người đã thực sự vào phòng mới có ghi âm
        MeetingParticipant participant = meetingParticipantRepository.findByMeetingIdAndUserId(meetingId, currentUserId)
                .filter(p -> p.getJoinedAt() != null)
                .orElseThrow(() -> new AppException("Bạn chưa vào phòng họp này", HttpStatus.FORBIDDEN));
        projectSecurityService.requireWritable(meeting.getProject());

        requireAcceptingAudio(meeting);

        if (meetingAudioRepository.countByMeetingIdAndUserId(meetingId, currentUserId) >= properties.getMaxFilesPerUser()) {
            throw new AppException("Bạn đã gửi quá số lần ghi âm cho cuộc họp này", HttpStatus.BAD_REQUEST);
        }

        String mimeType = normalizeMime(file == null ? null : file.getContentType());
        String extension = validateFile(file, mimeType);
        validateMetadata(recordingStartedAt, durationMs);

        String relativePath;
        try (InputStream in = file.getInputStream()) {
            relativePath = storage.save(meetingId, extension, in);
        } catch (IOException | UncheckedIOException e) {
            log.error("Lưu ghi âm cuộc họp {} lỗi: {}", meetingId, e.getMessage(), e);
            throw new AppException("Không lưu được file ghi âm", HttpStatus.INTERNAL_SERVER_ERROR);
        }
        deleteFileOnRollback(relativePath);

        MeetingAudio audio = meetingAudioRepository.save(MeetingAudio.builder()
                .meeting(meeting)
                .user(participant.getUser())
                .filePath(relativePath)
                .mimeType(mimeType)
                .sizeBytes(file.getSize())
                .recordingStartedAt(Instant.ofEpochMilli(recordingStartedAt))
                .durationMs(durationMs)
                .build());

        long receivedCount = meetingAudioRepository.countByMeetingId(meetingId);
        // Hook "đủ file chưa" (job thật ở phiên R2), chạy sau commit để job thấy file vừa lưu
        AfterCommit.run(() -> recordingProcessor.onAudioUploaded(meetingId));

        return MeetingAudioUploadResponse.builder()
                .id(audio.getId())
                .receivedCount(receivedCount)
                .build();
    }

    /**
     * Nhận khi đang ONGOING, hoặc ENDED mà biên bản tự động chưa qua bước tạo từ ghi âm
     * (PROCESSING, hoặc FAILED để chạy lại có thêm file).
     */
    private void requireAcceptingAudio(Meeting meeting) {
        MeetingStatus status = meeting.getStatus();
        if (status == MeetingStatus.ONGOING) {
            return;
        }
        if (status != MeetingStatus.ENDED) {
            throw new AppException("Cuộc họp chưa bắt đầu hoặc đã bị hủy, không nhận ghi âm", HttpStatus.BAD_REQUEST);
        }
        MeetingTranscript transcript = meetingTranscriptRepository.findByMeetingId(meeting.getId()).orElse(null);
        boolean stillProcessing = transcript != null
                && transcript.getSource() == TranscriptSource.AUDIO
                && (transcript.getProcessingStatus() == TranscriptStatus.PROCESSING
                    || transcript.getProcessingStatus() == TranscriptStatus.FAILED);
        if (!stillProcessing) {
            throw new AppException("Biên bản đã được tạo, không nhận thêm ghi âm", HttpStatus.CONFLICT);
        }
    }

    private String validateFile(MultipartFile file, String mimeType) {
        if (file == null || file.isEmpty()) {
            throw new AppException("File ghi âm rỗng", HttpStatus.BAD_REQUEST);
        }
        String extension = ALLOWED_MIME.get(mimeType);
        if (extension == null) {
            throw new AppException("Định dạng ghi âm không được hỗ trợ (chỉ nhận webm, ogg, mp4)", HttpStatus.BAD_REQUEST);
        }
        if (file.getSize() > properties.getMaxBytes()) {
            throw new AppException("File ghi âm vượt quá " + (properties.getMaxBytes() / (1024 * 1024)) + " MB",
                    HttpStatus.BAD_REQUEST);
        }
        if (!hasExpectedSignature(file, mimeType)) {
            throw new AppException("Nội dung file không khớp định dạng ghi âm", HttpStatus.BAD_REQUEST);
        }
        return extension;
    }

    private void validateMetadata(Long recordingStartedAt, Long durationMs) {
        if (recordingStartedAt == null || recordingStartedAt <= 0) {
            throw new AppException("Thiếu thời điểm bắt đầu ghi âm", HttpStatus.BAD_REQUEST);
        }
        if (durationMs == null || durationMs < 0) {
            throw new AppException("Thời lượng ghi âm không hợp lệ", HttpStatus.BAD_REQUEST);
        }
        if (durationMs > properties.getMaxDurationMs()) {
            throw new AppException("Ghi âm dài quá " + (properties.getMaxDurationMs() / 60000) + " phút",
                    HttpStatus.BAD_REQUEST);
        }
    }

    /** "audio/webm;codecs=opus" → "audio/webm". */
    static String normalizeMime(String contentType) {
        if (contentType == null) {
            return "";
        }
        int semi = contentType.indexOf(';');
        String base = semi >= 0 ? contentType.substring(0, semi) : contentType;
        return base.trim().toLowerCase(Locale.ROOT);
    }

    /** Kiểm tra vài byte đầu: WebM (EBML 1A45DFA3), Ogg ("OggS"), MP4 ("ftyp" ở byte 4). */
    private static boolean hasExpectedSignature(MultipartFile file, String mimeType) {
        byte[] head = new byte[12];
        int n;
        try (InputStream in = file.getInputStream()) {
            n = in.readNBytes(head, 0, head.length);
        } catch (IOException e) {
            return false;
        }
        return switch (mimeType) {
            case "audio/webm" -> n >= 4 && (head[0] & 0xFF) == 0x1A && (head[1] & 0xFF) == 0x45
                    && (head[2] & 0xFF) == 0xDF && (head[3] & 0xFF) == 0xA3;
            case "audio/ogg" -> n >= 4 && head[0] == 'O' && head[1] == 'g' && head[2] == 'g' && head[3] == 'S';
            case "audio/mp4" -> n >= 8 && head[4] == 'f' && head[5] == 't' && head[6] == 'y' && head[7] == 'p';
            default -> false;
        };
    }

    /** Giao dịch rollback (ví dụ lỗi lưu DB) thì xoá file vừa ghi, không để lại file mồ côi. */
    private void deleteFileOnRollback(String relativePath) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_COMMITTED) {
                    storage.delete(relativePath);
                }
            }
        });
    }
}
