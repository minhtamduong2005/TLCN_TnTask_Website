import axios from 'axios';
import React, { useEffect, useRef, useState, useCallback } from 'react';
import { useTranslation } from 'react-i18next';
import { MeetingItem, MeetingJoinInfo } from '../types/meeting.types';
import { meetingApi } from '../api/meetingApi';
import { wsManager } from '@/shared/lib/websocket-client';
import { useConfirmDialog } from '@/shared/components/ConfirmModal';
import { useMeetingRecorder } from '../hooks/useMeetingRecorder';
import { extractErrorText } from '@/shared/utils/uiMessage';

interface MeetingRoomModalProps {
  isOpen: boolean;
  meeting: MeetingItem | null;
  /** Kết quả POST /meetings/{id}/join: domain, tên phòng, JWT JaaS (#36) */
  joinInfo: MeetingJoinInfo | null;
  currentUserName: string;
  currentUserEmail?: string;
  isOrganizerOrPM: boolean;
  onClose: () => void;
  onMeetingEnded?: (endedMeeting: MeetingItem) => void;
}

/** Phần API Jitsi mà modal này dùng (external_api.js không có kiểu đi kèm). */
interface JitsiApi {
  addEventListeners: (listeners: Record<string, (event: never) => void>) => void;
  executeCommand: (command: string, ...args: unknown[]) => void;
  isAudioMuted: () => Promise<boolean> | boolean;
  dispose: () => void;
}

declare global {
  interface Window {
    JitsiMeetExternalAPI?: new (domain: string, options: Record<string, unknown>) => JitsiApi;
  }
}

export const MeetingRoomModal: React.FC<MeetingRoomModalProps> = ({
  isOpen,
  meeting,
  joinInfo,
  currentUserName,
  currentUserEmail,
  isOrganizerOrPM,
  onClose,
  onMeetingEnded,
}) => {
  const containerRef = useRef<HTMLDivElement>(null);
  const jitsiApiRef = useRef<JitsiApi | null>(null);
  const hasExitedRef = useRef(false);
  // onClose của component cha thường là arrow inline: giữ trong ref để cha render lại không khởi tạo lại phòng Jitsi
  const onCloseRef = useRef(onClose);
  onCloseRef.current = onClose;

  const [isEnding, setIsEnding] = useState(false);
  const [meetingDuration, setMeetingDuration] = useState(0);
  const { t } = useTranslation(['meeting', 'common']);
  const { confirm, ConfirmDialog } = useConfirmDialog();
  // external_api.js không tải được / khởi tạo lỗi. #76: phòng có JWT (JaaS) thì không dùng iframe (JWT sẽ nằm trên URL),
  // mà hiện khung lỗi + nút thử lại; iframe chỉ còn cho phòng công khai meet.jit.si.
  const [useIframeFallback, setUseIframeFallback] = useState(false);
  const [loadAttempt, setLoadAttempt] = useState(0);

  // Phiên R3: hỏi đồng ý ghi âm trước khi nhúng Jitsi; mỗi lần mở phòng hỏi lại
  const [recordConsent, setRecordConsent] = useState<'pending' | 'granted' | 'declined'>('pending');
  const recorder = useMeetingRecorder();
  // Các hàm của hook ổn định, nhưng giữ trong ref để cleanup / listener Jitsi luôn gọi đúng bản
  const recorderRef = useRef(recorder);
  recorderRef.current = recorder;
  // Trạng thái micro trong Jitsi; null = chưa vào hội nghị
  const jitsiMutedRef = useRef<boolean | null>(null);

  // Buộc người dùng rời khỏi phòng họp khi cuộc họp kết thúc
  const forceExitRoom = useCallback(
    (reason: string) => {
      if (hasExitedRef.current) return;
      hasExitedRef.current = true;
      // Dừng ghi và gửi file ngay, không chờ người dùng bấm OK của alert
      void recorderRef.current.stopAndUpload();

      if (jitsiApiRef.current) {
        try {
          jitsiApiRef.current.executeCommand('hangup');
        } catch {
          // ignore
        }
        try {
          jitsiApiRef.current.dispose();
        } catch {
          // ignore
        }
        jitsiApiRef.current = null;
      }

      alert(reason);

      if (meeting) {
        onMeetingEnded?.({ ...meeting, status: 'ENDED' });
      }
      onClose();
    },
    [meeting, onClose, onMeetingEnded]
  );

  // Reset flag khi modal mở
  useEffect(() => {
    if (isOpen) {
      hasExitedRef.current = false;
    } else {
      // #86: modal luôn được mount (cha chỉ đổi isOpen), nên khung lỗi tải script phải được gỡ khi đóng;
      // không đặt lại lúc mở vì initJitsi chạy đồng bộ có thể gặp container chưa render
      setUseIframeFallback(false);
      setRecordConsent('pending');
      jitsiMutedRef.current = null;
    }
  }, [isOpen]);

  // 1. Lắng nghe WebSocket: khi chủ phòng kết thúc họp, tất cả thành viên trong phòng lập tức bị out
  useEffect(() => {
    if (!isOpen || !meeting) return;

    const topic = `/topic/project/${meeting.projectId}/meetings`;
    const unsubscribe = wsManager.subscribe(topic, (raw) => {
      const data = raw as { eventType?: string; meetingId?: string; message?: string } | null;
      if (
        (data?.eventType === 'MEETING_ENDED' || data?.eventType === 'MEETING_CANCELLED') &&
        data?.meetingId === meeting.id
      ) {
        forceExitRoom(data.message || t('meeting:room.endedByHost', 'Cuộc họp đã được kết thúc bởi chủ phòng.'));
      }
    });

    return () => {
      unsubscribe();
    };
  }, [isOpen, meeting, forceExitRoom, t]);

  // 2. Heartbeat polling dự phòng: kiểm tra mỗi 3 giây
  useEffect(() => {
    if (!isOpen || !meeting) return;

    const interval = setInterval(async () => {
      try {
        const detail = await meetingApi.getMeetingDetail(meeting.id);
        if (detail.status === 'ENDED' || detail.status === 'CANCELLED') {
          forceExitRoom(t('meeting:room.endedRedirect', 'Cuộc họp đã kết thúc. Bạn đã được chuyển ra ngoài phòng họp.'));
        }
      } catch (err) {
        if (axios.isAxiosError(err) && err.response?.status === 404) {
          forceExitRoom(t('meeting:room.notFound', 'Cuộc họp không còn tồn tại.'));
        }
      }
    }, 3000);

    return () => clearInterval(interval);
  }, [isOpen, meeting, forceExitRoom, t]);

  // Timer đếm thời gian cuộc họp
  useEffect(() => {
    if (!isOpen || !meeting) {
      setMeetingDuration(0);
      return;
    }
    const timer = setInterval(() => {
      setMeetingDuration((prev) => prev + 1);
    }, 1000);
    return () => clearInterval(timer);
  }, [isOpen, meeting]);

  const formatDuration = (seconds: number) => {
    const mins = Math.floor(seconds / 60);
    const secs = seconds % 60;
    return `${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}`;
  };

  // Khởi tạo Jitsi Meet External API SDK
  useEffect(() => {
    if (!isOpen || !meeting || !joinInfo || recordConsent === 'pending') return;

    // #36: tên phòng, domain và JWT lấy từ API join thay vì cắt chuỗi roomUrl
    const roomName = joinInfo.roomName;
    // Listener của lần chạy cũ (đóng modal, Thử lại) không được khởi tạo Jitsi hay đổi state nữa
    let cancelled = false;

    // #86: script tải lỗi thì gỡ thẻ khỏi DOM, để lần mở sau tải lại từ đầu thay vì chờ `load` không bao giờ đến
    const handleScriptError = (script: HTMLElement) => {
      script.remove();
      if (cancelled) return;
      console.warn('[Meeting] Jitsi external_api.js blocked or offline, using iframe fallback');
      setUseIframeFallback(true);
    };

    const loadJitsiScript = () => {
      if (window.JitsiMeetExternalAPI) {
        initJitsi(roomName);
        return;
      }

      const existingScript = document.getElementById('jitsi-external-api');
      if (!existingScript) {
        const script = document.createElement('script');
        script.id = 'jitsi-external-api';
        script.src = joinInfo.externalApiUrl;
        script.async = true;
        script.onload = () => initJitsi(roomName);
        script.onerror = () => handleScriptError(script);
        document.body.appendChild(script);
      } else {
        // Thẻ của lần trước còn đang tải: chờ kết quả của nó
        existingScript.addEventListener('load', () => initJitsi(roomName), { once: true });
        existingScript.addEventListener('error', () => handleScriptError(existingScript), { once: true });
      }
    };

    const initJitsi = (room: string) => {
      if (cancelled) return;
      if (!containerRef.current || !window.JitsiMeetExternalAPI) {
        setUseIframeFallback(true);
        return;
      }

      // Xoá instance cũ nếu có
      if (jitsiApiRef.current) {
        try {
          jitsiApiRef.current.dispose();
        } catch {
          // ignore
        }
      }
      containerRef.current.innerHTML = '';

      try {
        const domain = joinInfo.domain;
        const options = {
          roomName: room,
          jwt: joinInfo.jwt ?? undefined,
          width: '100%',
          height: '100%',
          parentNode: containerRef.current,
          userInfo: {
            displayName: currentUserName || 'TnTask Member',
            email: currentUserEmail || '',
          },
          configOverwrite: {
            prejoinPageEnabled: false,
            startWithAudioMuted: false,
            startWithVideoMuted: false,
            disableDeepLinking: true,
            enableWelcomePage: false,
          },
          interfaceConfigOverwrite: {
            TOOLBAR_BUTTONS: [
              'microphone',
              'camera',
              'closedcaptions',
              'desktop',
              'fullscreen',
              'fodeviceselection',
              'hangup',
              'chat',
              'raisehand',
              'videoquality',
              'filmstrip',
              'tileview',
            ],
            SHOW_JITSI_WATERMARK: false,
          },
        };

        const api = new window.JitsiMeetExternalAPI(domain, options);
        jitsiApiRef.current = api;

        api.addEventListeners({
          readyToClose: () => {
            onCloseRef.current();
          },
          // R3.3: tắt micro trong Jitsi = không ghi (ghi im lặng để giữ dòng thời gian)
          audioMuteStatusChanged: (e: { muted: boolean }) => {
            if (cancelled) return;
            jitsiMutedRef.current = !!e?.muted;
            recorderRef.current.setMuted(!!e?.muted);
          },
          // Trước khi vào hội nghị track micro để tắt; vào rồi mới lấy trạng thái thật
          videoConferenceJoined: () => {
            if (cancelled) return;
            const sync = (value: boolean) => {
              if (cancelled) return;
              jitsiMutedRef.current = value;
              recorderRef.current.setMuted(value);
            };
            try {
              Promise.resolve(api.isAudioMuted())
                .then((value: unknown) => sync(!!value))
                .catch(() => sync(false));
            } catch {
              sync(false);
            }
          },
        });
      } catch (err) {
        console.error('[Meeting] Error initializing Jitsi External API:', err);
        setUseIframeFallback(true);
      }
    };

    loadJitsiScript();

    return () => {
      cancelled = true;
      if (jitsiApiRef.current) {
        try {
          jitsiApiRef.current.dispose();
        } catch {
          // ignore
        }
        jitsiApiRef.current = null;
      }
    };
  }, [isOpen, meeting, joinInfo, currentUserName, currentUserEmail, loadAttempt, recordConsent]);

  // R3.3: phòng công khai rơi về iframe (không có External API) thì không biết trạng thái micro: không ghi
  useEffect(() => {
    if (useIframeFallback && joinInfo && !joinInfo.jwt) recorderRef.current.discard();
  }, [useIframeFallback, joinInfo]);

  // #39: ghi nhận rời phòng khi modal đóng hoặc unmount (best-effort).
  // R3.4: dừng ghi và gửi file trước, rồi mới báo rời phòng (không có phiên ghi thì báo rời ngay)
  const meetingId = meeting?.id;
  useEffect(() => {
    if (!isOpen || !meetingId || !joinInfo) return;
    return () => {
      recorderRef.current
        .stopAndUpload()
        .finally(() =>
          meetingApi.leaveMeeting(meetingId).catch((err) => console.warn('[Meeting] leave failed', err))
        );
    };
  }, [isOpen, meetingId, joinInfo]);

  if (!isOpen || !meeting || !joinInfo) return null;

  const handleEndMeeting = async () => {
    const ok = await confirm({
      title: t('meeting:room.endMeetingTitle', 'Kết thúc cuộc họp'),
      description: t(
        'meeting:room.confirmEnd',
        'Bạn có chắc chắn muốn kết thúc cuộc họp này cho tất cả thành viên không? Mọi người trong phòng sẽ tự động rời khỏi phòng họp.'
      ),
      type: 'danger',
      confirmLabel: t('meeting:endMeeting', 'Kết thúc cuộc họp'),
    });
    if (!ok) {
      return;
    }
    try {
      setIsEnding(true);
      hasExitedRef.current = true;
      // R3.4: gửi file của người kết thúc xong rồi mới kết thúc, để file kịp vào job tạo biên bản
      await recorderRef.current.stopAndUpload();
      const ended = await meetingApi.endMeeting(meeting.id);
      if (jitsiApiRef.current) {
        try {
          jitsiApiRef.current.executeCommand('hangup');
        } catch {
          // ignore
        }
        try {
          jitsiApiRef.current.dispose();
        } catch {
          // ignore
        }
        jitsiApiRef.current = null;
      }
      onMeetingEnded?.(ended);
      onClose();
    } catch (err) {
      hasExitedRef.current = false;
      // Vẫn ở trong phòng: ghi tiếp sang một file mới
      if (recordConsent === 'granted') {
        void recorderRef.current.start(meeting.id, { muted: jitsiMutedRef.current ?? true });
      }
      alert(extractErrorText(err) ?? t('meeting:room.endFailed', 'Không thể kết thúc cuộc họp'));
    } finally {
      setIsEnding(false);
    }
  };

  const handleLeaveRoom = () => {
    if (jitsiApiRef.current) {
      try {
        jitsiApiRef.current.dispose();
      } catch {
        // ignore
      }
    }
    onClose();
  };

  // #76: không bao giờ đặt JWT lên URL; iframe chỉ dùng cho phòng không cần JWT
  const fallbackUrl = `${joinInfo.roomUrl}#userInfo.displayName="${encodeURIComponent(
    currentUserName || 'TnTask Member'
  )}"&config.prejoinPageEnabled=false&config.disableDeepLinking=true`;

  const handleConsent = (accept: boolean) => {
    setRecordConsent(accept ? 'granted' : 'declined');
    // Bắt đầu ngay trong sự kiện bấm (không trong effect, nên StrictMode không tạo hai recorder)
    if (accept) void recorder.start(meeting.id, { muted: true });
  };

  const recordingBadge = ((): { tone: 'on' | 'muted' | 'off' | 'warn'; text: string } | null => {
    if (recordConsent === 'pending') return null;
    if (recordConsent === 'declined') return { tone: 'off', text: t('meeting:recording.off', 'Không ghi âm') };
    switch (recorder.status) {
      case 'starting':
        return { tone: 'off', text: t('meeting:recording.starting', 'Đang bật ghi âm…') };
      case 'recording':
        return recorder.muted
          ? { tone: 'muted', text: t('meeting:recording.muted', 'Micro tắt, không ghi') }
          : { tone: 'on', text: t('meeting:recording.on', 'Đang ghi âm') };
      case 'unsupported':
        return { tone: 'warn', text: t('meeting:recording.unsupported', 'Không ghi âm được trên trình duyệt này') };
      case 'denied':
        return {
          tone: 'warn',
          text: t('meeting:recording.denied', 'Không có quyền dùng micro, cuộc họp không được ghi âm'),
        };
      default:
        return { tone: 'off', text: t('meeting:recording.off', 'Không ghi âm') };
    }
  })();

  const handleRetryLoad = () => {
    // Gỡ thẻ script lỗi để lần thử sau tải lại từ đầu
    document.getElementById('jitsi-external-api')?.remove();
    setUseIframeFallback(false);
    setLoadAttempt((n) => n + 1);
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/80 backdrop-blur-md animate-fade-in p-2 sm:p-4">
      <div className="relative w-full h-[95vh] max-w-7xl bg-surface border border-outline-variant/40 rounded-3xl shadow-2xl flex flex-col overflow-hidden">
        {/* Top Header Bar */}
        <div className="flex items-center justify-between px-6 py-3.5 bg-surface-container-low border-b border-outline-variant/30 shrink-0">
          <div className="flex items-center gap-3">
            {/* Live Indicator */}
            <div className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-semibold bg-rose-500/15 text-rose-600 dark:text-rose-400 border border-rose-500/30">
              <span className="w-2 h-2 rounded-full bg-rose-500 animate-pulse" />
              <span>{t('meeting:room.live', 'TRỰC TIẾP')}</span>
            </div>

            {recordingBadge && (
              <div
                className={`inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-medium border ${
                  recordingBadge.tone === 'on'
                    ? 'bg-rose-500/10 text-rose-600 dark:text-rose-400 border-rose-500/30'
                    : recordingBadge.tone === 'warn'
                      ? 'bg-amber-500/10 text-amber-700 dark:text-amber-400 border-amber-500/30'
                      : 'bg-surface-container-high text-on-surface-variant border-outline-variant/40'
                }`}
              >
                {recordingBadge.tone === 'on' ? (
                  <span className="w-2 h-2 rounded-full bg-rose-500 animate-pulse" />
                ) : (
                  <span className="material-symbols-outlined text-[14px]">
                    {recordingBadge.tone === 'warn' ? 'warning' : 'mic_off'}
                  </span>
                )}
                <span>{recordingBadge.text}</span>
              </div>
            )}

            <div>
              <h2 className="text-sm font-bold text-on-surface truncate max-w-md">{meeting.title}</h2>
              <div className="flex items-center gap-2 text-[11px] text-on-surface-variant">
                <span>{meeting.projectName}</span>
                <span>•</span>
                <span className="font-mono text-primary font-medium">{formatDuration(meetingDuration)}</span>
              </div>
            </div>
          </div>

          {/* Action buttons */}
          <div className="flex items-center gap-2">
            {isOrganizerOrPM && (
              <button
                type="button"
                onClick={handleEndMeeting}
                disabled={isEnding}
                className="px-3.5 py-1.5 rounded-xl bg-rose-600 hover:bg-rose-700 text-white text-xs font-semibold transition-colors flex items-center gap-1.5 shadow-sm motion-press disabled:opacity-50"
              >
                <span className="material-symbols-outlined text-[16px]">call_end</span>
                <span>{isEnding ? t('meeting:room.ending', 'Đang kết thúc...') : t('meeting:endMeeting', 'Kết thúc cuộc họp')}</span>
              </button>
            )}

            <button
              type="button"
              onClick={handleLeaveRoom}
              className="px-3.5 py-1.5 rounded-xl bg-surface-container-high hover:bg-surface-container-highest text-on-surface text-xs font-semibold transition-colors flex items-center gap-1.5 motion-press"
            >
              <span className="material-symbols-outlined text-[16px]">logout</span>
              <span>{t('meeting:leaveMeeting', 'Rời phòng')}</span>
            </button>
          </div>
        </div>

        {/* Video Conference Container */}
        <div className="flex-1 w-full h-full relative bg-black/95">
          {recordConsent === 'pending' ? (
            <div className="w-full h-full flex items-center justify-center p-6">
              <div className="max-w-md w-full rounded-2xl bg-surface border border-outline-variant/40 p-6 text-center shadow-xl">
                <span className="material-symbols-outlined text-[36px] text-primary">mic</span>
                <h3 className="mt-2 text-base font-bold text-on-surface">
                  {t('meeting:recording.consentTitle', 'Ghi âm cuộc họp')}
                </h3>
                <p className="mt-2 text-sm text-on-surface-variant">
                  {t(
                    'meeting:recording.consentBody',
                    'Cuộc họp này được ghi âm để tạo biên bản tự động. Chỉ micro của bạn được ghi, và khi bạn tắt micro trong phòng thì không ghi.'
                  )}
                </p>
                <div className="mt-5 flex flex-col sm:flex-row gap-2 justify-center">
                  <button
                    type="button"
                    onClick={() => handleConsent(true)}
                    className="px-4 py-2 rounded-xl bg-primary text-on-primary text-sm font-semibold motion-press"
                  >
                    {t('meeting:recording.accept', 'Đồng ý')}
                  </button>
                  <button
                    type="button"
                    onClick={() => handleConsent(false)}
                    className="px-4 py-2 rounded-xl bg-surface-container-high hover:bg-surface-container-highest text-on-surface text-sm font-semibold motion-press"
                  >
                    {t('meeting:recording.decline', 'Vào không ghi âm')}
                  </button>
                </div>
              </div>
            </div>
          ) : useIframeFallback && joinInfo.jwt ? (
            <div className="w-full h-full flex flex-col items-center justify-center gap-4 p-6 text-center">
              <span className="material-symbols-outlined text-[40px] text-white/70">wifi_off</span>
              <p className="max-w-md text-sm text-white/80">
                {t(
                  'meeting:room.loadFailed',
                  'Không tải được trình họp trực tuyến. Kiểm tra kết nối mạng hoặc trình chặn quảng cáo rồi thử lại.'
                )}
              </p>
              <button
                type="button"
                onClick={handleRetryLoad}
                className="px-4 py-2 rounded-xl bg-primary text-on-primary text-xs font-semibold motion-press"
              >
                {t('meeting:room.retry', 'Thử lại')}
              </button>
            </div>
          ) : useIframeFallback ? (
            <iframe
              src={fallbackUrl}
              allow="camera; microphone; fullscreen; display-capture; autoplay"
              className="w-full h-full border-0"
              title={meeting.title}
            />
          ) : (
            <div ref={containerRef} className="w-full h-full" />
          )}
        </div>
      </div>
      <ConfirmDialog />
    </div>
  );
};
