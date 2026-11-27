package com.tntask.modules.meeting.service;

import com.tntask.common.exception.AppException;
import com.tntask.modules.auth.entity.User;
import com.tntask.modules.meeting.dto.MeetingAudioUploadResponse;
import com.tntask.modules.meeting.entity.Meeting;
import com.tntask.modules.meeting.entity.MeetingAudio;
import com.tntask.modules.meeting.entity.MeetingParticipant;
import com.tntask.modules.meeting.entity.MeetingStatus;
import com.tntask.modules.meeting.entity.MeetingTranscript;
import com.tntask.modules.meeting.entity.ParticipantStatus;
import com.tntask.modules.meeting.entity.TranscriptSource;
import com.tntask.modules.meeting.entity.TranscriptStatus;
import com.tntask.modules.meeting.repository.MeetingAudioRepository;
import com.tntask.modules.meeting.repository.MeetingParticipantRepository;
import com.tntask.modules.meeting.repository.MeetingRepository;
import com.tntask.modules.meeting.repository.MeetingTranscriptRepository;
import com.tntask.modules.meeting.storage.MeetingAudioProperties;
import com.tntask.modules.meeting.storage.MeetingAudioStorage;
import com.tntask.modules.project.entity.Project;
import com.tntask.modules.project.service.ProjectSecurityService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MeetingAudioServiceTest {

    private static final byte[] WEBM = {0x1A, 0x45, (byte) 0xDF, (byte) 0xA3, 0x01, 0x02, 0x03, 0x04};

    @Mock private MeetingRepository meetingRepository;
    @Mock private MeetingParticipantRepository meetingParticipantRepository;
    @Mock private MeetingTranscriptRepository meetingTranscriptRepository;
    @Mock private MeetingAudioRepository meetingAudioRepository;
    @Mock private ProjectSecurityService projectSecurityService;
    @Mock private MeetingRecordingProcessor recordingProcessor;

    @TempDir Path tempDir;

    private MeetingAudioService service;
    private MeetingAudioProperties properties;
    private Project project;
    private Meeting meeting;
    private User user;
    private UUID meetingId;
    private UUID userId;

    @BeforeEach
    void setUp() {
        properties = new MeetingAudioProperties();
        properties.setDir(tempDir.toString());
        service = new MeetingAudioService(meetingRepository, meetingParticipantRepository, meetingTranscriptRepository,
                meetingAudioRepository, projectSecurityService, new MeetingAudioStorage(properties), properties,
                recordingProcessor);

        project = new Project();
        project.setId(UUID.randomUUID());
        meetingId = UUID.randomUUID();
        meeting = Meeting.builder().project(project).title("Họp").status(MeetingStatus.ONGOING).build();
        meeting.setId(meetingId);
        userId = UUID.randomUUID();
        user = new User();
        user.setId(userId);

        lenient().when(meetingRepository.findById(meetingId)).thenReturn(Optional.of(meeting));
        lenient().when(meetingParticipantRepository.findByMeetingIdAndUserId(meetingId, userId))
                .thenReturn(Optional.of(joinedParticipant()));
        lenient().when(meetingAudioRepository.save(any(MeetingAudio.class))).thenAnswer(inv -> {
            MeetingAudio a = inv.getArgument(0);
            a.setId(UUID.randomUUID());
            return a;
        });
        lenient().when(meetingAudioRepository.countByMeetingId(meetingId)).thenReturn(2L);
    }

    private MeetingParticipant joinedParticipant() {
        return MeetingParticipant.builder().meeting(meeting).user(user)
                .status(ParticipantStatus.JOINED).joinedAt(Instant.now().minusSeconds(60)).build();
    }

    private static MockMultipartFile file(String contentType, byte[] content) {
        return new MockMultipartFile("file", "client-name.webm", contentType, content);
    }

    private MeetingAudioUploadResponse upload(MockMultipartFile f) {
        return service.uploadAudio(meetingId, f, System.currentTimeMillis(), 60_000L, userId);
    }

    private AppException uploadFails(MockMultipartFile f) {
        return assertThrows(AppException.class, () -> upload(f));
    }

    @Test
    @DisplayName("Upload đúng: lưu file tên do server sinh trong thư mục cuộc họp, gọi hook sau commit")
    void upload_success() throws Exception {
        MeetingAudioUploadResponse res = upload(file("audio/webm;codecs=opus", WEBM));

        assertNotNull(res.getId());
        assertEquals(2L, res.getReceivedCount());

        ArgumentCaptor<MeetingAudio> captor = ArgumentCaptor.forClass(MeetingAudio.class);
        verify(meetingAudioRepository).save(captor.capture());
        MeetingAudio saved = captor.getValue();
        assertEquals("audio/webm", saved.getMimeType());
        assertEquals(WEBM.length, saved.getSizeBytes());
        assertEquals(60_000L, saved.getDurationMs());
        assertSame(user, saved.getUser());
        assertTrue(saved.getFilePath().startsWith(meetingId + "/"));
        assertTrue(saved.getFilePath().endsWith(".webm"));
        assertFalse(saved.getFilePath().contains("client-name"));

        Path stored = tempDir.resolve(saved.getFilePath());
        assertArrayEquals(WEBM, Files.readAllBytes(stored));
        verify(projectSecurityService).requireWritable(project);
        verify(recordingProcessor).onAudioUploaded(meetingId);
    }

    @Test
    @DisplayName("Upload khi ENDED và biên bản tự động còn PROCESSING: nhận")
    void upload_endedWhileProcessing_accepted() {
        meeting.setStatus(MeetingStatus.ENDED);
        when(meetingTranscriptRepository.findByMeetingId(meetingId)).thenReturn(Optional.of(MeetingTranscript.builder()
                .meeting(meeting).content("").source(TranscriptSource.AUDIO)
                .processingStatus(TranscriptStatus.PROCESSING).build()));

        assertNotNull(upload(file("audio/webm", WEBM)).getId());
    }

    @Test
    @DisplayName("Không có dòng participant → 403, không lưu gì")
    void upload_notParticipant_forbidden() {
        when(meetingParticipantRepository.findByMeetingIdAndUserId(meetingId, userId)).thenReturn(Optional.empty());

        assertEquals(HttpStatus.FORBIDDEN, uploadFails(file("audio/webm", WEBM)).getStatus());
        verify(meetingAudioRepository, never()).save(any());
    }

    @Test
    @DisplayName("Được mời nhưng chưa từng vào phòng (joinedAt null) → 403")
    void upload_neverJoined_forbidden() {
        MeetingParticipant invited = MeetingParticipant.builder().meeting(meeting).user(user)
                .status(ParticipantStatus.INVITED).build();
        when(meetingParticipantRepository.findByMeetingIdAndUserId(meetingId, userId)).thenReturn(Optional.of(invited));

        assertEquals(HttpStatus.FORBIDDEN, uploadFails(file("audio/webm", WEBM)).getStatus());
    }

    @Test
    @DisplayName("Không còn là thành viên dự án → lỗi từ requireProjectMember, không lưu")
    void upload_notProjectMember_rejected() {
        doThrow(new AppException("Bạn không phải thành viên dự án", HttpStatus.FORBIDDEN))
                .when(projectSecurityService).requireProjectMember(project, userId);

        assertEquals(HttpStatus.FORBIDDEN, uploadFails(file("audio/webm", WEBM)).getStatus());
        verify(meetingAudioRepository, never()).save(any());
    }

    @Test
    @DisplayName("Cuộc họp không tồn tại → 404")
    void upload_meetingNotFound() {
        when(meetingRepository.findById(meetingId)).thenReturn(Optional.empty());

        assertEquals(HttpStatus.NOT_FOUND, uploadFails(file("audio/webm", WEBM)).getStatus());
    }

    @Test
    @DisplayName("Cuộc họp SCHEDULED → 400")
    void upload_scheduled_badRequest() {
        meeting.setStatus(MeetingStatus.SCHEDULED);
        assertEquals(HttpStatus.BAD_REQUEST, uploadFails(file("audio/webm", WEBM)).getStatus());
    }

    @Test
    @DisplayName("Cuộc họp CANCELLED → 400")
    void upload_cancelled_badRequest() {
        meeting.setStatus(MeetingStatus.CANCELLED);
        assertEquals(HttpStatus.BAD_REQUEST, uploadFails(file("audio/webm", WEBM)).getStatus());
    }

    @Test
    @DisplayName("Biên bản đã COMPLETED → 409")
    void upload_transcriptCompleted_conflict() {
        meeting.setStatus(MeetingStatus.ENDED);
        when(meetingTranscriptRepository.findByMeetingId(meetingId)).thenReturn(Optional.of(MeetingTranscript.builder()
                .meeting(meeting).content("x").source(TranscriptSource.AUDIO)
                .processingStatus(TranscriptStatus.COMPLETED).build()));

        AppException ex = uploadFails(file("audio/webm", WEBM));
        assertEquals(HttpStatus.CONFLICT, ex.getStatus());
        assertEquals("Biên bản đã được tạo, không nhận thêm ghi âm", ex.getMessage());
    }

    @Test
    @DisplayName("Biên bản NO_DATA hoặc nhập tay → 409; ENDED chưa có biên bản → 409")
    void upload_endedOtherCases_conflict() {
        meeting.setStatus(MeetingStatus.ENDED);
        when(meetingTranscriptRepository.findByMeetingId(meetingId))
                .thenReturn(Optional.of(MeetingTranscript.builder().meeting(meeting).content("")
                        .source(TranscriptSource.AUDIO).processingStatus(TranscriptStatus.NO_DATA).build()))
                .thenReturn(Optional.of(MeetingTranscript.builder().meeting(meeting).content("x")
                        .source(TranscriptSource.MANUAL).processingStatus(TranscriptStatus.PROCESSING).build()))
                .thenReturn(Optional.empty());

        assertEquals(HttpStatus.CONFLICT, uploadFails(file("audio/webm", WEBM)).getStatus());
        assertEquals(HttpStatus.CONFLICT, uploadFails(file("audio/webm", WEBM)).getStatus());
        assertEquals(HttpStatus.CONFLICT, uploadFails(file("audio/webm", WEBM)).getStatus());
    }

    @Test
    @DisplayName("MIME không được hỗ trợ → 400")
    void upload_wrongMime_badRequest() {
        assertEquals(HttpStatus.BAD_REQUEST, uploadFails(file("video/webm", WEBM)).getStatus());
        assertEquals(HttpStatus.BAD_REQUEST, uploadFails(file("application/octet-stream", WEBM)).getStatus());
        verify(meetingAudioRepository, never()).save(any());
    }

    @Test
    @DisplayName("MIME đúng nhưng nội dung không phải webm → 400")
    void upload_wrongSignature_badRequest() {
        assertEquals(HttpStatus.BAD_REQUEST, uploadFails(file("audio/webm", "not audio".getBytes())).getStatus());
    }

    @Test
    @DisplayName("Ogg và mp4 (Safari) có chữ ký đúng → nhận, đúng đuôi file")
    void upload_oggAndMp4_accepted() {
        upload(file("audio/ogg;codecs=opus", "OggS\0\0\0\0".getBytes()));
        upload(file("audio/mp4", new byte[]{0, 0, 0, 0x18, 'f', 't', 'y', 'p', 'M', '4', 'A', ' '}));

        ArgumentCaptor<MeetingAudio> captor = ArgumentCaptor.forClass(MeetingAudio.class);
        verify(meetingAudioRepository, times(2)).save(captor.capture());
        assertTrue(captor.getAllValues().get(0).getFilePath().endsWith(".ogg"));
        assertTrue(captor.getAllValues().get(1).getFilePath().endsWith(".m4a"));
    }

    @Test
    @DisplayName("File quá lớn → 400")
    void upload_tooLarge_badRequest() {
        properties.setMaxBytes(4);
        assertEquals(HttpStatus.BAD_REQUEST, uploadFails(file("audio/webm", WEBM)).getStatus());
    }

    @Test
    @DisplayName("File rỗng → 400")
    void upload_empty_badRequest() {
        assertEquals(HttpStatus.BAD_REQUEST, uploadFails(file("audio/webm", new byte[0])).getStatus());
    }

    @Test
    @DisplayName("Thời lượng quá 30 phút hoặc thiếu mốc bắt đầu → 400")
    void upload_badMetadata_badRequest() {
        MockMultipartFile f = file("audio/webm", WEBM);
        AppException tooLong = assertThrows(AppException.class,
                () -> service.uploadAudio(meetingId, f, System.currentTimeMillis(), 31 * 60_000L, userId));
        assertEquals(HttpStatus.BAD_REQUEST, tooLong.getStatus());
        AppException noStart = assertThrows(AppException.class,
                () -> service.uploadAudio(meetingId, f, null, 1000L, userId));
        assertEquals(HttpStatus.BAD_REQUEST, noStart.getStatus());
    }

    @Test
    @DisplayName("Gửi quá số file cho phép của một người → 400")
    void upload_tooManyFiles_badRequest() {
        when(meetingAudioRepository.countByMeetingIdAndUserId(meetingId, userId)).thenReturn(10L);
        assertEquals(HttpStatus.BAD_REQUEST, uploadFails(file("audio/webm", WEBM)).getStatus());
    }

    @Test
    @DisplayName("Tính năng tắt → 400")
    void upload_disabled_badRequest() {
        properties.setEnabled(false);
        assertEquals(HttpStatus.BAD_REQUEST, uploadFails(file("audio/webm", WEBM)).getStatus());
        verifyNoInteractions(meetingRepository);
    }

    @Test
    @DisplayName("Dự án tạm khóa/lưu trữ → lỗi từ requireWritable, không lưu")
    void upload_notWritable_rejected() {
        doThrow(new AppException("Dự án đang bị tạm khóa", HttpStatus.FORBIDDEN))
                .when(projectSecurityService).requireWritable(project);

        assertEquals(HttpStatus.FORBIDDEN, uploadFails(file("audio/webm", WEBM)).getStatus());
        verify(meetingAudioRepository, never()).save(any());
    }

    @Test
    @DisplayName("normalizeMime bỏ tham số codecs và chữ hoa")
    void normalizeMime() {
        assertEquals("audio/webm", MeetingAudioService.normalizeMime("Audio/WebM; codecs=opus"));
        assertEquals("", MeetingAudioService.normalizeMime(null));
    }
}
