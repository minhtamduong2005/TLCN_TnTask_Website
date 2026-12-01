import { useCallback, useEffect, useRef, useState } from 'react';
import { meetingApi } from '../api/meetingApi';

/**
 * Ghi âm micro của chính người dùng trong phòng họp để tạo biên bản tự động (FR-MEET-05, phiên R3).
 *
 * - Stream micro riêng (Jitsi vẫn dùng micro của nó), một file cho mỗi lần vào phòng.
 * - Tắt micro trong Jitsi = `track.enabled = false` (ghi im lặng, không `pause()`), để dòng thời gian
 *   của file khớp giờ thật và mốc `[mm:ss]` của biên bản không bị lệch.
 * - Mỗi lần `start` là một phiên riêng; `stopAndUpload` / `discard` tách phiên hiện tại ra ngay (đồng bộ),
 *   nên phiên cũ upload xong muộn cũng không đụng tới phiên mới, và gọi lần hai là không làm gì.
 */

export type RecorderStatus = 'idle' | 'starting' | 'recording' | 'unsupported' | 'denied';

const MIME_CANDIDATES = ['audio/webm;codecs=opus', 'audio/ogg;codecs=opus', 'audio/mp4'];
const AUDIO_BITS_PER_SECOND = 24000;
/** Chờ sự kiện `stop` của MediaRecorder tối đa chừng này rồi gộp các mảnh đã có */
const STOP_TIMEOUT_MS = 3000;

interface RecordingSession {
  meetingId: string;
  cancelled: boolean;
  stream: MediaStream | null;
  recorder: MediaRecorder | null;
  chunks: Blob[];
  mimeType: string;
  startedAt: number;
  muted: boolean;
}

const pickMimeType = (): string | null => {
  if (typeof window === 'undefined' || typeof window.MediaRecorder === 'undefined') return null;
  if (!navigator.mediaDevices?.getUserMedia) return null;
  return MIME_CANDIDATES.find((m) => MediaRecorder.isTypeSupported(m)) ?? null;
};

const releaseStream = (s: RecordingSession) => {
  s.stream?.getTracks().forEach((track) => track.stop());
  s.stream = null;
};

/** Dừng recorder (nếu đang chạy), trả về file đã gộp hoặc null nếu không có dữ liệu */
const finishRecording = (s: RecordingSession): Promise<Blob | null> =>
  new Promise((resolve) => {
    let done = false;
    const build = () => {
      if (done) return;
      done = true;
      const type = s.recorder?.mimeType || s.mimeType;
      const blob = s.chunks.length > 0 ? new Blob(s.chunks, { type }) : null;
      resolve(blob && blob.size > 0 ? blob : null);
    };
    const recorder = s.recorder;
    if (!recorder || recorder.state === 'inactive') {
      build();
      return;
    }
    recorder.addEventListener('stop', build, { once: true });
    setTimeout(build, STOP_TIMEOUT_MS);
    try {
      recorder.stop();
    } catch {
      build();
    }
  });

const isNetworkError = (err: unknown) => !(err as { response?: unknown } | null)?.response;

export const useMeetingRecorder = () => {
  const sessionRef = useRef<RecordingSession | null>(null);
  const [status, setStatus] = useState<RecorderStatus>('idle');
  const [muted, setMutedState] = useState(true);

  /**
   * Bắt đầu ghi. `muted` = trạng thái micro hiện tại trong Jitsi (chưa vào phòng thì truyền true:
   * chưa ghi gì cho tới khi Jitsi báo trạng thái thật).
   */
  const start = useCallback(async (meetingId: string, options?: { muted?: boolean }) => {
    if (sessionRef.current) return; // đang có phiên: không tạo recorder thứ hai
    const mimeType = pickMimeType();
    if (!mimeType) {
      setStatus('unsupported');
      return;
    }
    const session: RecordingSession = {
      meetingId,
      cancelled: false,
      stream: null,
      recorder: null,
      chunks: [],
      mimeType,
      startedAt: 0,
      muted: options?.muted ?? true,
    };
    sessionRef.current = session;
    setStatus('starting');
    setMutedState(session.muted);

    let stream: MediaStream;
    try {
      stream = await navigator.mediaDevices.getUserMedia({
        audio: { echoCancellation: true, noiseSuppression: true },
      });
    } catch (err) {
      console.warn('[MeetingRecorder] getUserMedia failed', err);
      if (sessionRef.current === session) {
        sessionRef.current = null;
        setStatus('denied');
      }
      return;
    }

    // Phòng đã đóng trong lúc chờ quyền micro: trả micro ngay, không ghi
    if (session.cancelled) {
      stream.getTracks().forEach((track) => track.stop());
      return;
    }
    session.stream = stream;
    stream.getAudioTracks().forEach((track) => {
      track.enabled = !session.muted;
    });

    try {
      const recorder = new MediaRecorder(stream, { mimeType, audioBitsPerSecond: AUDIO_BITS_PER_SECOND });
      recorder.addEventListener('dataavailable', (e) => {
        if (e.data && e.data.size > 0) session.chunks.push(e.data);
      });
      session.recorder = recorder;
      recorder.start(1000);
      session.startedAt = Date.now();
      setStatus('recording');
    } catch (err) {
      console.warn('[MeetingRecorder] MediaRecorder failed', err);
      releaseStream(session);
      if (sessionRef.current === session) {
        sessionRef.current = null;
        setStatus('unsupported');
      }
    }
  }, []);

  /** Theo trạng thái micro của Jitsi: tắt micro thì ghi im lặng */
  const setMuted = useCallback((value: boolean) => {
    const session = sessionRef.current;
    if (!session) return;
    session.muted = value;
    session.stream?.getAudioTracks().forEach((track) => {
      track.enabled = !value;
    });
    setMutedState(value);
  }, []);

  /** Bỏ phiên hiện tại, không upload (phòng không có External API thì không ghi) */
  const discard = useCallback(() => {
    const session = sessionRef.current;
    sessionRef.current = null;
    setStatus('idle');
    if (!session) return;
    session.cancelled = true;
    try {
      if (session.recorder && session.recorder.state !== 'inactive') session.recorder.stop();
    } catch {
      // ignore
    }
    session.chunks = [];
    releaseStream(session);
  }, []);

  /**
   * Dừng ghi, trả micro và upload file (thử lại 1 lần khi lỗi mạng). Không bao giờ ném lỗi;
   * trả true khi đã upload được. Không có phiên nào thì trả false ngay.
   */
  const stopAndUpload = useCallback(async (): Promise<boolean> => {
    const session = sessionRef.current;
    sessionRef.current = null;
    setStatus('idle');
    if (!session) return false;
    session.cancelled = true;

    const blob = await finishRecording(session);
    releaseStream(session);
    if (!blob || session.startedAt === 0) return false;

    const durationMs = Math.max(0, Date.now() - session.startedAt);
    for (let attempt = 0; attempt < 2; attempt++) {
      try {
        await meetingApi.uploadAudio(session.meetingId, blob, session.startedAt, durationMs);
        return true;
      } catch (err) {
        if (attempt === 0 && isNetworkError(err)) continue;
        console.warn('[MeetingRecorder] upload failed', err);
        return false;
      }
    }
    return false;
  }, []);

  // Unmount khi đang ghi (rời trang): vẫn gửi phần đã ghi, và luôn tắt micro
  useEffect(
    () => () => {
      if (sessionRef.current) void stopAndUpload();
    },
    [stopAndUpload]
  );

  return { status, muted, start, setMuted, stopAndUpload, discard };
};
