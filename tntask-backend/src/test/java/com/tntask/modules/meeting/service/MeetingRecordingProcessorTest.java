package com.tntask.modules.meeting.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tntask.common.exception.AppException;
import com.tntask.modules.activitylog.entity.ActivityAction;
import com.tntask.modules.activitylog.service.ActivityLogService;
import com.tntask.modules.ai.client.GeminiAiClient;
import com.tntask.modules.ai.extraction.service.AiExtractionService;
import com.tntask.modules.auth.entity.User;
import com.tntask.modules.meeting.entity.Meeting;
import com.tntask.modules.meeting.entity.MeetingAudio;
import com.tntask.modules.meeting.entity.MeetingParticipant;
import com.tntask.modules.meeting.entity.MeetingStatus;
import com.tntask.modules.meeting.entity.MeetingTranscript;
import com.tntask.modules.meeting.entity.TranscriptAiStatus;
import com.tntask.modules.meeting.entity.TranscriptSource;
import com.tntask.modules.meeting.entity.TranscriptStatus;
import com.tntask.modules.meeting.repository.MeetingAudioRepository;
import com.tntask.modules.meeting.repository.MeetingParticipantRepository;
import com.tntask.modules.meeting.repository.MeetingRepository;
import com.tntask.modules.meeting.repository.MeetingTranscriptRepository;
import com.tntask.modules.meeting.storage.MeetingAudioProperties;
import com.tntask.modules.meeting.storage.MeetingAudioStorage;
import com.tntask.modules.project.entity.Project;
import com.tntask.modules.project.entity.ProjectRole;
import com.tntask.modules.project.service.ProjectSecurityService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.http.HttpStatus;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Executor;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class MeetingRecordingProcessorTest {

    @Mock private MeetingRepository meetingRepository;
    @Mock private MeetingTranscriptRepository transcriptRepository;
    @Mock private MeetingAudioRepository audioRepository;
    @Mock private MeetingParticipantRepository participantRepository;
    @Mock private MeetingAudioStorage storage;
    @Mock private GeminiAiClient geminiAiClient;
    @Mock private AiExtractionService aiExtractionService;
    @Mock private ProjectSecurityService projectSecurityService;
    @Mock private ActivityLogService activityLogService;
    @Mock private SimpMessagingTemplate messagingTemplate;
    @Mock private TransactionTemplate transactionTemplate;
    @Mock private TaskScheduler taskScheduler;

    private MeetingAudioProperties properties;
    private Executor executor;
    private MeetingRecordingProcessor processor;

    private Project project;
    private Meeting meeting;
    private MeetingTranscript transcript;
    private User organizer;
    private Instant meetingStart;

    @BeforeEach
    void setUp() {
        properties = new MeetingAudioProperties();
        executor = Runnable::run; // chạy đồng bộ trong test
        when(transactionTemplate.execute(any())).thenAnswer(inv -> {
            TransactionCallback<?> cb = inv.getArgument(0);
            return cb.doInTransaction(null);
        });
        processor = newProcessor(executor);

        project = new Project();
        project.setId(UUID.randomUUID());
        organizer = user("Trần Tâm");
        meetingStart = Instant.parse("2026-11-26T08:00:00Z");
        meeting = Meeting.builder().project(project).organizer(organizer).title("Họp sprint")
                .status(MeetingStatus.ENDED).startedAt(meetingStart).build();
        meeting.setId(UUID.randomUUID());
        transcript = MeetingTranscript.builder().meeting(meeting).content("")
                .processingStatus(TranscriptStatus.PROCESSING).source(TranscriptSource.AUDIO)
                .aiStatus(TranscriptAiStatus.NONE).build();
        transcript.setId(UUID.randomUUID());

        when(meetingRepository.findById(meeting.getId())).thenReturn(Optional.of(meeting));
        when(transcriptRepository.findByMeetingId(meeting.getId())).thenReturn(Optional.of(transcript));
        when(transcriptRepository.claimTranscription(eq(transcript.getId()), any())).thenReturn(1);
        when(transcriptRepository.finishTranscription(eq(transcript.getId()), any(), any(), any(), any())).thenAnswer(inv -> {
            // Mô phỏng UPDATE: bước 1 xong thì transcript đổi trạng thái (để bước AI nhận được việc)
            transcript.setContent(inv.getArgument(2));
            transcript.setProcessingStatus(inv.getArgument(3));
            return 1;
        });
        when(transcriptRepository.claimAi(eq(transcript.getId()), any())).thenReturn(1);
        when(transcriptRepository.finishAi(eq(transcript.getId()), any(), any(), any())).thenReturn(1);
        when(geminiAiClient.isConfigured()).thenReturn(true);
        when(storage.read(anyString())).thenReturn(new byte[]{1, 2, 3});
        when(projectSecurityService.getCurrentUserRole(project, organizer.getId())).thenReturn(ProjectRole.PROJECT_MEMBER);
    }

    private MeetingRecordingProcessor newProcessor(Executor exec) {
        return new MeetingRecordingProcessor(meetingRepository, transcriptRepository, audioRepository, participantRepository,
                storage, properties, geminiAiClient, aiExtractionService, projectSecurityService, activityLogService,
                messagingTemplate, transactionTemplate, taskScheduler, exec, new ObjectMapper());
    }

    private static User user(String name) {
        User u = new User();
        u.setId(UUID.randomUUID());
        u.setFullName(name);
        u.setEmail(UUID.randomUUID() + "@tntask.dev");
        return u;
    }

    private MeetingAudio audio(User u, Instant startedAt) {
        return MeetingAudio.builder().meeting(meeting).user(u).filePath(meeting.getId() + "/" + UUID.randomUUID() + ".webm")
                .mimeType("audio/webm").sizeBytes(1000).recordingStartedAt(startedAt).durationMs(60_000).build();
    }

    private String captureContent(TranscriptStatus status) {
        ArgumentCaptor<String> content = ArgumentCaptor.forClass(String.class);
        verify(transcriptRepository).finishTranscription(eq(transcript.getId()), any(), content.capture(), eq(status), any());
        return content.getValue();
    }

    @SuppressWarnings("unchecked")
    private List<String> sentEventTypes() {
        ArgumentCaptor<Object> payload = ArgumentCaptor.forClass(Object.class);
        verify(messagingTemplate, atLeast(0)).convertAndSend(anyString(), payload.capture());
        return payload.getAllValues().stream().map(p -> (String) ((Map<String, Object>) p).get("eventType")).toList();
    }

    @Test
    @DisplayName("R2.4: không có file ghi âm nào → NO_DATA, không gọi Gemini, có sự kiện WS")
    void noAudio_NoData() {
        when(audioRepository.findByMeetingIdWithUser(meeting.getId())).thenReturn(List.of());

        processor.runTranscription(meeting.getId());

        assertEquals("", captureContent(TranscriptStatus.NO_DATA));
        verifyNoInteractions(geminiAiClient);
        verify(aiExtractionService, never()).extractSignalsFromMeeting(any(), any());
        assertEquals(List.of("MEETING_TRANSCRIPT_READY"), sentEventTypes());
    }

    @Test
    @DisplayName("R2.4: Gemini trả null → FAILED kèm lý do, giữ file để chạy lại, không chạy AI")
    void geminiNull_Failed() {
        when(audioRepository.findByMeetingIdWithUser(meeting.getId())).thenReturn(List.of(audio(organizer, meetingStart)));
        when(geminiAiClient.transcribeAudio(anyList(), anyString())).thenReturn(null);

        processor.runTranscription(meeting.getId());

        ArgumentCaptor<String> error = ArgumentCaptor.forClass(String.class);
        verify(transcriptRepository).finishTranscription(eq(transcript.getId()), any(), eq(""), eq(TranscriptStatus.FAILED), error.capture());
        assertNotNull(error.getValue());
        verify(audioRepository, never()).deleteByMeetingId(any());
        verify(storage, never()).deleteMeetingDir(any());
        verify(aiExtractionService, never()).extractSignalsFromMeeting(any(), any());
        assertEquals(List.of("MEETING_TRANSCRIPT_FAILED"), sentEventTypes());
    }

    @Test
    @DisplayName("R2.4: chưa có GEMINI_API_KEY → FAILED với thông báo rõ ràng")
    void noApiKey_Failed() {
        when(audioRepository.findByMeetingIdWithUser(meeting.getId())).thenReturn(List.of(audio(organizer, meetingStart)));
        when(geminiAiClient.isConfigured()).thenReturn(false);

        processor.runTranscription(meeting.getId());

        verify(transcriptRepository).finishTranscription(eq(transcript.getId()), any(), eq(""), eq(TranscriptStatus.FAILED),
                contains("GEMINI_API_KEY"));
        verify(geminiAiClient, never()).transcribeAudio(anyList(), anyString());
    }

    @Test
    @SuppressWarnings("unchecked")
    @DisplayName("R2.2: 2 file lệch giờ bắt đầu → ghép đúng thứ tự, mốc [mm:ss] tuyệt đối, tên người nói theo file; rồi chạy AI")
    void twoFiles_MergedByAbsoluteTime_ThenAi() {
        User an = user("Lê An");
        when(audioRepository.findByMeetingIdWithUser(meeting.getId())).thenReturn(List.of(
                audio(organizer, meetingStart),                 // File 1: Tâm, bắt đầu 00:00
                audio(an, meetingStart.plusSeconds(30))));      // File 2: An, bắt đầu 00:30
        when(geminiAiClient.transcribeAudio(anyList(), anyString())).thenReturn("""
                ```json
                [{"fileIndex": 1, "startSec": 40, "text": "Tâm làm API đăng nhập, hạn thứ Sáu"},
                 {"fileIndex": 2, "startSec": 5, "text": "Mình review giao diện"},
                 {"fileIndex": 1, "startSec": 10.4, "text": "Bắt đầu họp"},
                 {"fileIndex": 9, "startSec": 1, "text": "file không tồn tại"}]
                ```""");

        processor.runTranscription(meeting.getId());

        assertEquals("""
                [00:10] Trần Tâm: Bắt đầu họp
                [00:35] Lê An: Mình review giao diện
                [00:40] Trần Tâm: Tâm làm API đăng nhập, hạn thứ Sáu""", captureContent(TranscriptStatus.COMPLETED));

        ArgumentCaptor<List<GeminiAiClient.AudioInput>> inputs = ArgumentCaptor.forClass(List.class);
        verify(geminiAiClient).transcribeAudio(inputs.capture(), anyString());
        assertTrue(inputs.getValue().get(1).label().contains("Lê An"));
        assertTrue(inputs.getValue().get(1).label().contains("00:30"));

        verify(activityLogService).log(eq(organizer.getId()), eq(project.getId()), eq(ActivityAction.MEETING_TRANSCRIPT_SUBMITTED),
                eq("MEETING"), eq(meeting.getId()), any(), contains("tự động từ ghi âm"));
        // R2.4 bước 5: xoá file sau khi COMPLETED
        verify(audioRepository).deleteByMeetingId(meeting.getId());
        verify(storage).deleteMeetingDir(meeting.getId());
        // Bước AI với organizer còn trong dự án
        verify(aiExtractionService).extractSignalsFromMeeting(meeting.getId(), organizer.getId());
        verify(transcriptRepository).finishAi(eq(transcript.getId()), any(), eq(TranscriptAiStatus.DONE), isNull());
        assertEquals(List.of("MEETING_TRANSCRIPT_READY", "MEETING_AI_READY"), sentEventTypes());
    }

    @Test
    @DisplayName("R2.4: keep-files = true thì không xoá file sau khi COMPLETED")
    void keepFiles_NotDeleted() {
        properties.setKeepFiles(true);
        when(audioRepository.findByMeetingIdWithUser(meeting.getId())).thenReturn(List.of(audio(organizer, meetingStart)));
        when(geminiAiClient.transcribeAudio(anyList(), anyString()))
                .thenReturn("[{\"fileIndex\":1,\"startSec\":1,\"text\":\"Xin chào\"}]");

        processor.runTranscription(meeting.getId());

        captureContent(TranscriptStatus.COMPLETED);
        verify(audioRepository, never()).deleteByMeetingId(any());
        verify(storage, never()).deleteMeetingDir(any());
    }

    @Test
    @DisplayName("R2.2: JSON hỏng → FAILED")
    void brokenJson_Failed() {
        when(audioRepository.findByMeetingIdWithUser(meeting.getId())).thenReturn(List.of(audio(organizer, meetingStart)));
        when(geminiAiClient.transcribeAudio(anyList(), anyString())).thenReturn("[{\"fileIndex\": 1, ");

        processor.runTranscription(meeting.getId());

        verify(transcriptRepository).finishTranscription(eq(transcript.getId()), any(), eq(""), eq(TranscriptStatus.FAILED),
                contains("không đọc được"));
    }

    @Test
    @DisplayName("R2.4: Gemini trả mảng rỗng (chỉ im lặng) → NO_DATA và xoá file")
    void emptySegments_NoData() {
        when(audioRepository.findByMeetingIdWithUser(meeting.getId())).thenReturn(List.of(audio(organizer, meetingStart)));
        when(geminiAiClient.transcribeAudio(anyList(), anyString())).thenReturn("[]");

        processor.runTranscription(meeting.getId());

        captureContent(TranscriptStatus.NO_DATA);
        verify(audioRepository).deleteByMeetingId(meeting.getId());
        verify(aiExtractionService, never()).extractSignalsFromMeeting(any(), any());
    }

    @Test
    @DisplayName("R2.4: tổng dung lượng vượt giới hạn inline của Gemini → FAILED, không đọc file, không cắt")
    void tooLarge_Failed() {
        MeetingAudio big = audio(organizer, meetingStart);
        big.setSizeBytes(GeminiAiClient.MAX_INLINE_AUDIO_BYTES + 1);
        when(audioRepository.findByMeetingIdWithUser(meeting.getId())).thenReturn(List.of(big));

        processor.runTranscription(meeting.getId());

        verify(transcriptRepository).finishTranscription(eq(transcript.getId()), any(), eq(""), eq(TranscriptStatus.FAILED),
                contains("vượt giới hạn"));
        verify(storage, never()).read(anyString());
    }

    @Test
    @DisplayName("R2.3: lần chạy thứ hai không nhận được việc (UPDATE có điều kiện trả 0) → không gọi Gemini, không ghi gì")
    void claimLost_NothingRuns() {
        when(transcriptRepository.claimTranscription(eq(transcript.getId()), any())).thenReturn(0);

        processor.runTranscription(meeting.getId());

        verifyNoInteractions(geminiAiClient, aiExtractionService);
        verify(transcriptRepository, never()).finishTranscription(any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("R2.3: job đã được nhận (processingStartedAt có vé) → lần kích hoạt sau bỏ qua")
    void alreadyClaimed_Skipped() {
        transcript.setProcessingStartedAt(Instant.now());

        processor.runTranscription(meeting.getId());

        verify(transcriptRepository, never()).claimTranscription(any(), any());
        verifyNoInteractions(geminiAiClient);
    }

    @Test
    @DisplayName("R2.7: biên bản được nộp tay trong lúc chờ Gemini → vé không còn khớp, kết quả của job bị bỏ, không chạy AI")
    void manualSubmitDuringJob_ResultDiscarded() {
        when(audioRepository.findByMeetingIdWithUser(meeting.getId())).thenReturn(List.of(audio(organizer, meetingStart)));
        when(geminiAiClient.transcribeAudio(anyList(), anyString()))
                .thenReturn("[{\"fileIndex\":1,\"startSec\":1,\"text\":\"Xin chào\"}]");
        when(transcriptRepository.finishTranscription(eq(transcript.getId()), any(), any(), any(), any())).thenReturn(0);

        processor.runTranscription(meeting.getId());

        verify(activityLogService, never()).log(any(), any(), any(), any(), any(), any(), any());
        verify(audioRepository, never()).deleteByMeetingId(any());
        verifyNoInteractions(aiExtractionService, messagingTemplate);
    }

    @Test
    @DisplayName("R2.4: AI lỗi → transcript vẫn COMPLETED, ai_status FAILED kèm lý do")
    void aiFails_TranscriptStillCompleted() {
        when(audioRepository.findByMeetingIdWithUser(meeting.getId())).thenReturn(List.of(audio(organizer, meetingStart)));
        when(geminiAiClient.transcribeAudio(anyList(), anyString()))
                .thenReturn("[{\"fileIndex\":1,\"startSec\":1,\"text\":\"Tâm làm API đăng nhập\"}]");
        when(aiExtractionService.extractSignalsFromMeeting(any(), any()))
                .thenThrow(new AppException("Dự án đã lưu trữ", HttpStatus.BAD_REQUEST));

        processor.runTranscription(meeting.getId());

        captureContent(TranscriptStatus.COMPLETED);
        verify(transcriptRepository).finishAi(eq(transcript.getId()), any(), eq(TranscriptAiStatus.FAILED), contains("Dự án đã lưu trữ"));
        verify(transcriptRepository, never()).finishAi(any(), any(), eq(TranscriptAiStatus.DONE), any());
    }

    @Test
    @DisplayName("R2.4: organizer đã bị loại khỏi dự án → bước AI chạy với một Trưởng dự án")
    void organizerRemoved_UsesManager() {
        transcript.setProcessingStatus(TranscriptStatus.COMPLETED);
        UUID pmId = UUID.randomUUID();
        when(projectSecurityService.getCurrentUserRole(project, organizer.getId())).thenReturn(null);
        when(projectSecurityService.getManagerUserIds(project)).thenReturn(Set.of(pmId));

        processor.runAi(meeting.getId(), null, null);

        verify(aiExtractionService).extractSignalsFromMeeting(meeting.getId(), pmId);
    }

    @Test
    @DisplayName("R2.4: không còn ai có quyền → ai_status FAILED, không gọi AI")
    void noActor_AiFailed() {
        transcript.setProcessingStatus(TranscriptStatus.COMPLETED);
        when(projectSecurityService.getCurrentUserRole(project, organizer.getId())).thenReturn(null);
        when(projectSecurityService.getManagerUserIds(project)).thenReturn(Set.of());

        processor.runAi(meeting.getId(), null, null);

        verifyNoInteractions(aiExtractionService);
        verify(transcriptRepository).finishAi(eq(transcript.getId()), any(), eq(TranscriptAiStatus.FAILED), anyString());
    }

    @Test
    @DisplayName("R2.5: chạy lại AI do người bấm (còn quyền) làm actor")
    void runAi_PreferredActor() {
        transcript.setProcessingStatus(TranscriptStatus.COMPLETED);
        UUID clicker = UUID.randomUUID();
        when(projectSecurityService.getCurrentUserRole(project, clicker)).thenReturn(ProjectRole.PROJECT_MANAGER);

        processor.runAi(meeting.getId(), clicker, null);

        verify(aiExtractionService).extractSignalsFromMeeting(meeting.getId(), clicker);
    }

    @Test
    @DisplayName("R2.3: bước AI đang chạy (claimAi trả 0) → không chạy lần hai")
    void aiClaimLost_NotRunTwice() {
        transcript.setProcessingStatus(TranscriptStatus.COMPLETED);
        when(transcriptRepository.claimAi(eq(transcript.getId()), any())).thenReturn(0);

        processor.runAi(meeting.getId(), null, null);

        verifyNoInteractions(aiExtractionService);
    }

    @Test
    @DisplayName("R2.3: mọi người đã vào phòng đều gửi file → chạy ngay; còn thiếu → chờ hẹn giờ")
    void onAudioUploaded_RunsOnlyWhenEveryoneUploaded() {
        User an = user("Lê An");
        MeetingParticipant p1 = MeetingParticipant.builder().meeting(meeting).user(organizer).joinedAt(meetingStart).build();
        MeetingParticipant p2 = MeetingParticipant.builder().meeting(meeting).user(an).joinedAt(meetingStart).build();
        MeetingParticipant neverJoined = MeetingParticipant.builder().meeting(meeting).user(user("Vắng")).build();
        when(participantRepository.findByMeetingIdWithUser(meeting.getId())).thenReturn(List.of(p1, p2, neverJoined));
        when(audioRepository.findByMeetingIdWithUser(meeting.getId())).thenReturn(List.of());

        List<Runnable> submitted = new ArrayList<>();
        MeetingRecordingProcessor queued = newProcessor(submitted::add);

        when(audioRepository.findDistinctUserIdsByMeetingId(meeting.getId())).thenReturn(List.of(organizer.getId()));
        queued.onAudioUploaded(meeting.getId());
        assertTrue(submitted.isEmpty());

        when(audioRepository.findDistinctUserIdsByMeetingId(meeting.getId())).thenReturn(List.of(organizer.getId(), an.getId()));
        queued.onAudioUploaded(meeting.getId());
        assertEquals(1, submitted.size());
    }

    @Test
    @DisplayName("R2.3: cuộc họp chưa kết thúc → upload không kích hoạt job")
    void onAudioUploaded_Ongoing_NoRun() {
        meeting.setStatus(MeetingStatus.ONGOING);
        List<Runnable> submitted = new ArrayList<>();

        newProcessor(submitted::add).onAudioUploaded(meeting.getId());

        assertTrue(submitted.isEmpty());
    }

    @Test
    @DisplayName("R2.4: hàng đợi đầy → đánh FAILED để người dùng bấm \"Phân tích lại\"")
    void queueFull_Failed() {
        when(audioRepository.findByMeetingIdWithUser(meeting.getId())).thenReturn(List.of());
        MeetingRecordingProcessor full = newProcessor(r -> {
            throw new TaskRejectedException("đầy");
        });

        full.submitTranscription(meeting.getId());

        verify(transcriptRepository).finishTranscription(eq(transcript.getId()), any(), eq(""), eq(TranscriptStatus.FAILED),
                contains("bận"));
    }

    @Test
    @DisplayName("R2.3: kết thúc cuộc họp → hẹn job sau wait-seconds")
    void scheduleTranscription_UsesWaitSeconds() {
        properties.setWaitSeconds(20);
        Instant before = Instant.now();

        processor.scheduleTranscription(meeting.getId());

        ArgumentCaptor<Instant> at = ArgumentCaptor.forClass(Instant.class);
        verify(taskScheduler).schedule(any(Runnable.class), at.capture());
        assertFalse(at.getValue().isBefore(before.plusSeconds(20)));
    }

    @Test
    @DisplayName("R2.2: câu giống nhau ở hai file trong vòng 3 giây là tiếng vọng → chỉ giữ một")
    void formatTranscript_DropsEcho() {
        List<MeetingRecordingProcessor.AudioMeta> audios = List.of(
                new MeetingRecordingProcessor.AudioMeta("Tâm", "a", "audio/webm", 1, meetingStart),
                new MeetingRecordingProcessor.AudioMeta("An", "b", "audio/webm", 1, meetingStart.plusSeconds(1)));
        String out = MeetingRecordingProcessor.formatTranscript(List.of(
                new MeetingRecordingProcessor.Segment(1, 5, "Chốt deadline thứ Sáu."),
                new MeetingRecordingProcessor.Segment(2, 5, "chốt deadline thứ sáu"),
                new MeetingRecordingProcessor.Segment(2, 70, "Chốt deadline thứ Sáu")), audios, meetingStart);

        assertEquals("[00:05] Tâm: Chốt deadline thứ Sáu.\n[01:11] An: Chốt deadline thứ Sáu", out);
    }

    @Test
    @DisplayName("R2.2: file bắt đầu trước giờ bắt đầu cuộc họp → mốc âm về 00:00; tên có dấu ':' được làm sạch")
    void formatTranscript_NegativeOffsetAndSpeakerSanitized() {
        List<MeetingRecordingProcessor.AudioMeta> audios = List.of(
                new MeetingRecordingProcessor.AudioMeta("PM: Tâm", "a", "audio/webm", 1, meetingStart.minusSeconds(10)));
        String out = MeetingRecordingProcessor.formatTranscript(List.of(
                new MeetingRecordingProcessor.Segment(1, 2, "Chào mọi người")), audios, meetingStart);

        assertEquals("[00:00] PM Tâm: Chào mọi người", out);
    }

    @Test
    @DisplayName("R2.2: đọc JSON bọc trong object, startSec dạng chuỗi mm:ss")
    void parseSegments_ObjectWrapperAndClockString() {
        List<MeetingRecordingProcessor.Segment> segs = processor.parseSegments(
                "{\"segments\": [{\"fileIndex\": 1, \"startSec\": \"01:05\", \"text\": \"  Xin   chào \"}]}", 1);

        assertEquals(1, segs.size());
        assertEquals(65.0, segs.get(0).startSec());
        assertEquals("Xin chào", segs.get(0).text());
    }

    @Test
    @DisplayName("R2.5: việc AI đã nhận sẵn (vé khớp) → chạy, không nhận lại; vé không khớp (đã nộp tay) → bỏ")
    void runAi_PresetToken() {
        transcript.setProcessingStatus(TranscriptStatus.COMPLETED);
        transcript.setAiStatus(TranscriptAiStatus.RUNNING);
        Instant token = MeetingRecordingProcessor.newToken();
        transcript.setProcessingStartedAt(token);

        processor.runAi(meeting.getId(), null, token);
        verify(transcriptRepository, never()).claimAi(any(), any());
        verify(aiExtractionService).extractSignalsFromMeeting(meeting.getId(), organizer.getId());
        verify(transcriptRepository).finishAi(transcript.getId(), token, TranscriptAiStatus.DONE, null);

        processor.runAi(meeting.getId(), null, token.plusMillis(1));
        verify(aiExtractionService, times(1)).extractSignalsFromMeeting(any(), any());
    }

    @Test
    @DisplayName("R2.3: mọi người đã gửi file trước khi kết thúc → chạy ngay, không hẹn 20 s")
    void scheduleTranscription_EveryoneUploaded_RunsNow() {
        MeetingParticipant p1 = MeetingParticipant.builder().meeting(meeting).user(organizer).joinedAt(meetingStart).build();
        when(participantRepository.findByMeetingIdWithUser(meeting.getId())).thenReturn(List.of(p1));
        when(audioRepository.findDistinctUserIdsByMeetingId(meeting.getId())).thenReturn(List.of(organizer.getId()));
        List<Runnable> submitted = new ArrayList<>();

        newProcessor(submitted::add).scheduleTranscription(meeting.getId());

        assertEquals(1, submitted.size());
        verifyNoInteractions(taskScheduler);
    }
}
