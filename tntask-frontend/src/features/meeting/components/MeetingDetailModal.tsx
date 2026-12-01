import React, { useState, useEffect, useRef } from 'react';
import { Trans, useTranslation } from 'react-i18next';
import { meetingApi } from '../api/meetingApi';
import { authApi } from '@/features/auth/api/authApi';
import { MeetingDetail, AiMeetingSuggestion } from '../types/meeting.types';
import { buildDemoTranscript } from '../constants/demoTranscript';
import {
  getMeetingSignalTypeLabel,
  getMeetingStatusLabel,
  getTranscriptAiStatusLabel,
  getTranscriptStatusLabel,
} from '@/shared/utils/meetingLabel';
import { useSubscription } from '@/shared/hooks/useWebSocket';
import { getTaskPriorityLabel } from '@/shared/utils/taskStatusLabel';
import { getDateLocale } from '@/shared/utils/dateLocale';
import { UiMessage, formatUiMessage, uiError, uiKey } from '@/shared/utils/uiMessage';
import { EditAiSuggestionModal, EditAiSuggestionSubmitData } from '@/shared/components/EditAiSuggestionModal';

// #28: DECISION và RISK chỉ để ghi nhận, không chuyển thành task (khớp CONVERTIBLE_TYPES ở backend)
const CONVERTIBLE_TYPES = ['ACTION_ITEM', 'REQUIREMENT', 'BLOCKER', 'DEPENDENCY'];

interface MeetingDetailModalProps {
  isOpen: boolean;
  meetingId: string;
  onClose: () => void;
  onJoinRoom?: (detail: MeetingDetail) => void;
  onMeetingUpdated?: () => void;
  /** #41: người xem là Trưởng dự án (được gỡ người mời như người tổ chức) */
  canManageInvitees?: boolean;
}

export const MeetingDetailModal: React.FC<MeetingDetailModalProps> = ({
  isOpen,
  meetingId,
  onClose,
  onJoinRoom,
  onMeetingUpdated,
  canManageInvitees = false,
}) => {
  const { t, i18n } = useTranslation(['meeting', 'common', 'task']);
  const dateLocale = getDateLocale(i18n.language);
  const currentUserId = authApi.getStoredUser()?.id;
  const [removingUserId, setRemovingUserId] = useState<string | null>(null);

  const [detail, setDetail] = useState<MeetingDetail | null>(null);
  const [activeTab, setActiveTab] = useState<'overview' | 'transcript' | 'ai'>('overview');
  const [suggestions, setSuggestions] = useState<AiMeetingSuggestion[]>([]);
  const [signalFilter, setSignalFilter] = useState<'ALL' | 'ACTION_ITEM' | 'DECISION' | 'RISK_BLOCKER' | 'REQUIREMENT'>('ALL');

  const [isLoading, setIsLoading] = useState(true);
  const [isReprocessing, setIsReprocessing] = useState(false);
  const [isSavingTranscript, setIsSavingTranscript] = useState(false);
  const [convertingSuggestionId, setConvertingSuggestionId] = useState<string | null>(null);
  const [restoringSuggestionId, setRestoringSuggestionId] = useState<string | null>(null);
  const [editingSuggestion, setEditingSuggestion] = useState<AiMeetingSuggestion | null>(null);

  const [transcriptContent, setTranscriptContent] = useState('');
  const [successMsg, setSuccessMsg] = useState<UiMessage | null>(null);
  const [errorMsg, setErrorMsg] = useState<UiMessage | null>(null);
  // Người dùng đang gõ biên bản: tải lại nền (WS / polling) không được ghi đè ô nhập
  const transcriptDirtyRef = useRef(false);
  // Phản hồi của cuộc họp đã đóng / đã đổi không được ghi vào state
  const activeMeetingIdRef = useRef<string | null>(null);
  activeMeetingIdRef.current = isOpen ? meetingId : null;

  // Phiên R4: trạng thái job nền (ghi âm → biên bản → AI)
  const transcript = detail?.transcript ?? null;
  const transcriptStatus = transcript?.processingStatus ?? detail?.transcriptStatus ?? null;
  const transcriptSource = transcript?.source ?? detail?.transcriptSource ?? null;
  const aiStatus = transcript?.aiStatus ?? detail?.aiStatus ?? null;
  const isWaiting = transcriptStatus === 'PROCESSING' || aiStatus === 'RUNNING';
  // Chỉ biên bản đã xong mới dùng được cho AI
  const hasTranscript = transcriptStatus === 'COMPLETED';
  // Backend tính quyền (organizer còn trong dự án / PM / OWNER); WorkspaceMeetingHub không biết vai trò dự án
  const canManage =
    detail?.canManage ?? (canManageInvitees || (!!detail && detail.organizerId === currentUserId));
  // Khớp điều kiện của POST /transcript/reprocess: ghi âm lỗi → tạo lại; biên bản xong (ghi âm hay nhập tay,
  // AI đã chạy hay chưa) → trích xuất lại, gợi ý đã duyệt/từ chối được giữ
  const canReprocess =
    canManage &&
    !!transcript &&
    !isWaiting &&
    (transcriptStatus === 'FAILED' ? transcriptSource === 'AUDIO' : transcriptStatus === 'COMPLETED');
  // Biên bản đang gõ chưa lưu (hoặc chưa có biên bản): một nút lưu rồi phân tích luôn
  const hasUnsavedTranscript =
    !!transcriptContent.trim() && (!transcript || transcriptDirtyRef.current);
  const canSaveAndAnalyze = canManage && !isWaiting && detail?.status === 'ENDED' && hasUnsavedTranscript;
  const pipelineError = transcript?.errorMessage || t('meeting:pipeline.failedFallback', 'Đã xảy ra lỗi khi xử lý.');

  const handleInsertSampleTranscript = () => {
    // Tự động lấy tên thành viên thực tế của cuộc họp/dự án để AI nhận diện và tự gán đúng thành viên
    const host = detail?.organizerName || 'PM';
    const member1 = detail?.participants?.find(p => p.fullName && p.fullName !== host)?.fullName || 'Minh';
    const member2 = detail?.participants?.find(p => p.fullName && p.fullName !== host && p.fullName !== member1)?.fullName || 'Nam';

    const sample = buildDemoTranscript(host, member1, member2);
    transcriptDirtyRef.current = true;
    setTranscriptContent(sample);
  };

  // #41: gỡ người khỏi danh sách mời
  const handleRemoveParticipant = async (userId: string) => {
    if (!detail) return;
    try {
      setRemovingUserId(userId);
      setErrorMsg(null);
      await meetingApi.removeParticipant(detail.id, userId);
      setSuccessMsg(uiKey('meeting:participants.removed', 'Đã gỡ người khỏi danh sách mời'));
      await fetchMeetingData(detail.id);
      onMeetingUpdated?.();
    } catch (err) {
      setErrorMsg(uiError(err, 'meeting:participants.removeFailed', 'Không gỡ được người khỏi danh sách mời'));
    } finally {
      setRemovingUserId(null);
    }
  };

  /** `silent`: tải lại nền (WS, polling) — không hiện vòng xoay, không xoá banner, không ghi đè biên bản đang gõ */
  const fetchMeetingData = async (targetMeetingId = meetingId, options?: { silent?: boolean }) => {
    if (!targetMeetingId) return;
    const silent = options?.silent ?? false;
    const stillActive = () => activeMeetingIdRef.current === targetMeetingId;
    try {
      if (!silent) {
        setIsLoading(true);
        setErrorMsg(null);
      }
      const data = await meetingApi.getMeetingDetail(targetMeetingId);
      if (!stillActive()) return;
      setDetail(data);
      if (!silent || !transcriptDirtyRef.current) {
        transcriptDirtyRef.current = false;
        setTranscriptContent(data.transcript?.content || '');
      }

      // Tải danh sách gợi ý AI nếu có transcript
      if (data.transcript || data.hasTranscript) {
        try {
          const aiItems = await meetingApi.getSuggestions(targetMeetingId);
          if (stillActive()) setSuggestions(aiItems || []);
        } catch {
          if (stillActive() && !silent) setSuggestions([]);
        }
      } else {
        setSuggestions([]);
      }
    } catch (err) {
      if (!silent && stillActive()) {
        setErrorMsg(uiError(err, 'meeting:detail.errors.load', 'Không thể tải thông tin cuộc họp'));
      }
    } finally {
      if (!silent && stillActive()) setIsLoading(false);
    }
  };

  // R4.3: job nền xong (biên bản / AI) hoặc cuộc họp đổi trạng thái → tải lại chi tiết
  useSubscription(isOpen && detail?.projectId ? `/topic/project/${detail.projectId}/meetings` : null, (data: { meetingId?: string } | null) => {
    if (data?.meetingId === meetingId) fetchMeetingData(meetingId, { silent: true });
  });

  // R4.3: polling dự phòng 5 s khi đang chờ job nền (mất sự kiện WS), dừng khi hết trạng thái chờ
  useEffect(() => {
    if (!isOpen || !meetingId || !isWaiting) return;
    const timer = setInterval(() => fetchMeetingData(meetingId, { silent: true }), 5000);
    return () => clearInterval(timer);
    // fetchMeetingData chỉ đọc tham số, ref và setter
    // eslint-disable-next-line react-hooks/exhaustive-deps -- hàm nạp tạo lại mỗi lần render; chỉ chạy lại khi các giá trị trong mảng đổi
  }, [isOpen, meetingId, isWaiting]);

  // Reset toàn bộ state khi meetingId thay đổi hoặc khi đóng mở modal
  useEffect(() => {
    if (isOpen && meetingId) {
      setDetail(null);
      setTranscriptContent('');
      setSuggestions([]);
      setErrorMsg(null);
      setSuccessMsg(null);
      setActiveTab('overview');
      transcriptDirtyRef.current = false;
      fetchMeetingData(meetingId);
    } else if (!isOpen) {
      setDetail(null);
      setTranscriptContent('');
      setSuggestions([]);
      setErrorMsg(null);
      setSuccessMsg(null);
      setActiveTab('overview');
      transcriptDirtyRef.current = false;
    }
  // eslint-disable-next-line react-hooks/exhaustive-deps -- hàm nạp tạo lại mỗi lần render; chỉ chạy lại khi các giá trị trong mảng đổi
  }, [isOpen, meetingId]);

  if (!isOpen) return null;

  /** `analyze`: lưu xong gọi luôn "Phân tích lại" (biên bản tay không tự chạy AI, R4.4) */
  const handleSaveTranscript = async (analyze = false) => {
    if (!transcriptContent.trim()) {
      setErrorMsg(uiKey('meeting:transcript.required', 'Vui lòng nhập nội dung biên bản thoại'));
      return;
    }
    let saved = false;
    try {
      setIsSavingTranscript(true);
      setErrorMsg(null);
      await meetingApi.submitTranscript(meetingId, { content: transcriptContent.trim() });
      saved = true;
      transcriptDirtyRef.current = false;
      if (analyze) {
        await meetingApi.reprocessTranscript(meetingId);
        setSuccessMsg(
          uiKey(
            'meeting:pipeline.savedAndAnalyzing',
            'Đã lưu biên bản, AI đang phân tích. Kết quả sẽ tự hiện ở tab Trợ lý AI.'
          )
        );
      } else {
        setSuccessMsg(
          canManage
            ? uiKey('meeting:pipeline.savedManual', 'Đã lưu biên bản. Bấm "Phân tích lại" để AI tạo gợi ý.')
            : uiKey('meeting:transcript.saved', 'Đã lưu biên bản thoại thành công!')
        );
      }
      onMeetingUpdated?.();
    } catch (err) {
      setErrorMsg(
        saved
          ? uiError(err, 'meeting:pipeline.reprocessFailed', 'Không thể phân tích lại')
          : uiError(err, 'meeting:transcript.saveFailed', 'Không thể lưu biên bản')
      );
    } finally {
      setIsSavingTranscript(false);
      if (saved) fetchMeetingData(meetingId, { silent: true });
    }
  };

  // R4.1: không còn tự trích xuất khi mở tab AI (job nền đã chạy AI; mở tab lúc job chạy sẽ trích xuất hai lần, #78).
  // "Phân tích lại" chỉ dùng khi lỗi hoặc khi biên bản được nhập/sửa tay.
  const handleReprocess = async () => {
    try {
      setIsReprocessing(true);
      setErrorMsg(null);
      await meetingApi.reprocessTranscript(meetingId);
      setSuccessMsg(uiKey('meeting:pipeline.reprocessStarted', 'Đã bắt đầu phân tích lại, kết quả sẽ tự hiện khi xong.'));
      await fetchMeetingData(meetingId, { silent: true });
      onMeetingUpdated?.();
    } catch (err) {
      setErrorMsg(uiError(err, 'meeting:pipeline.reprocessFailed', 'Không thể phân tích lại'));
      fetchMeetingData(meetingId, { silent: true });
    } finally {
      setIsReprocessing(false);
    }
  };

  const renderReprocessButton = () =>
    canReprocess ? (
      <button
        type="button"
        onClick={handleReprocess}
        disabled={isReprocessing}
        className="px-3.5 py-1.5 rounded-xl bg-gradient-to-r from-primary to-indigo-600 hover:opacity-90 text-on-primary text-xs font-semibold flex items-center gap-1.5 shadow-sm motion-press disabled:opacity-50"
      >
        <span className={`material-symbols-outlined text-[16px] ${isReprocessing ? 'animate-spin' : ''}`}>
          {isReprocessing ? 'progress_activity' : 'psychology'}
        </span>
        <span>
          {isReprocessing
            ? t('meeting:pipeline.reprocessing', 'Đang gửi yêu cầu...')
            : t('meeting:pipeline.reprocess', 'Phân tích lại')}
        </span>
      </button>
    ) : null;

  const renderPipelinePanel = (
    tone: 'progress' | 'error' | 'empty',
    title: string,
    body?: string
  ) => (
    <div
      className={`p-6 rounded-2xl border flex flex-col items-center justify-center gap-2 text-center ${
        tone === 'progress'
          ? 'border-primary/20 bg-primary/5'
          : tone === 'error'
            ? 'border-error/30 bg-error/5'
            : 'border-dashed border-outline-variant text-on-surface-variant'
      }`}
    >
      <span
        className={`material-symbols-outlined text-[30px] ${
          tone === 'progress' ? 'text-primary animate-spin' : tone === 'error' ? 'text-error' : 'text-outline'
        }`}
      >
        {tone === 'progress' ? 'progress_activity' : tone === 'error' ? 'error' : 'mic_off'}
      </span>
      <p className={`text-xs font-semibold ${tone === 'error' ? 'text-error' : 'text-on-surface'}`}>{title}</p>
      {body && <p className="text-[11px] text-on-surface-variant max-w-md leading-relaxed">{body}</p>}
    </div>
  );

  // #69: sau lỗi convert/reject (ví dụ người khác vừa xử lý) tải lại gợi ý để trạng thái và nút khớp server
  const reloadSuggestions = () => {
    meetingApi
      .getSuggestions(meetingId)
      .then((items) => setSuggestions(items || []))
      .catch(() => {});
  };

  const handleConvertToTask = async (suggestion: AiMeetingSuggestion) => {
    try {
      setConvertingSuggestionId(suggestion.id);
      await meetingApi.convertSuggestionToTask(suggestion.id);
      setSuccessMsg(
        uiKey('meeting:ai.convertedNamed', 'Đã chuyển đổi gợi ý "{{title}}" thành Task chính thức trên Kanban!', {
          title: suggestion.title,
        })
      );
      // Update local state
      setSuggestions((prev) =>
        prev.map((s) => (s.id === suggestion.id ? { ...s, status: 'ACCEPTED' } : s))
      );
      onMeetingUpdated?.();
    } catch (err) {
      setErrorMsg(uiError(err, 'meeting:ai.errors.convert', 'Lỗi khi chuyển thành công việc'));
      reloadSuggestions();
    } finally {
      setConvertingSuggestionId(null);
    }
  };

  const handleEditAndConvert = async (data: EditAiSuggestionSubmitData) => {
    if (!editingSuggestion) return;
    try {
      setConvertingSuggestionId(editingSuggestion.id);
      await meetingApi.convertSuggestionToTask(editingSuggestion.id, data);
      setSuccessMsg(
        uiKey('meeting:ai.convertedNamed', 'Đã chuyển đổi gợi ý "{{title}}" thành Task chính thức trên Kanban!', {
          title: data.title,
        })
      );
      setSuggestions((prev) =>
        prev.map((s) => (s.id === editingSuggestion.id ? { ...s, status: 'ACCEPTED', title: data.title } : s))
      );
      onMeetingUpdated?.();
    } catch (err) {
      setErrorMsg(uiError(err, 'meeting:ai.errors.convert', 'Lỗi khi chuyển thành công việc'));
      reloadSuggestions();
      throw err;
    } finally {
      setConvertingSuggestionId(null);
      setEditingSuggestion(null);
    }
  };

  const handleRejectSuggestion = async (suggestionId: string) => {
    try {
      await meetingApi.rejectSuggestion(suggestionId);
      setSuggestions((prev) =>
        prev.map((s) => (s.id === suggestionId ? { ...s, status: 'REJECTED' } : s))
      );
    } catch (err) {
      setErrorMsg(uiError(err, 'meeting:ai.errors.reject', 'Lỗi khi từ chối gợi ý'));
      reloadSuggestions();
    }
  };

  const handleRestoreSuggestion = async (suggestionId: string) => {
    setRestoringSuggestionId(suggestionId);
    try {
      await meetingApi.restoreSuggestion(suggestionId);
      setSuggestions((prev) =>
        prev.map((s) => (s.id === suggestionId ? { ...s, status: 'PENDING' } : s))
      );
    } catch (err) {
      setErrorMsg(uiError(err, 'meeting:ai.errors.restore', 'Lỗi khi khôi phục gợi ý'));
      reloadSuggestions();
    } finally {
      setRestoringSuggestionId(null);
    }
  };

  const getSignalBadge = (type: string) => {
    switch (type) {
      case 'ACTION_ITEM':
        return {
          bg: 'bg-blue-500/10 text-blue-600 dark:text-blue-400 border-blue-500/30',
          icon: 'task_alt',
        };
      case 'DECISION':
        return {
          bg: 'bg-emerald-500/10 text-emerald-600 dark:text-emerald-400 border-emerald-500/30',
          icon: 'verified',
        };
      case 'BLOCKER':
        return {
          bg: 'bg-rose-500/10 text-rose-600 dark:text-rose-400 border-rose-500/30',
          icon: 'block',
        };
      case 'RISK':
        return {
          bg: 'bg-amber-500/10 text-amber-600 dark:text-amber-400 border-amber-500/30',
          icon: 'warning',
        };
      case 'DEPENDENCY':
        return {
          bg: 'bg-purple-500/10 text-purple-600 dark:text-purple-400 border-purple-500/30',
          icon: 'hub',
        };
      case 'REQUIREMENT':
        return {
          bg: 'bg-indigo-500/10 text-indigo-600 dark:text-indigo-400 border-indigo-500/30',
          icon: 'assignment',
        };
      default:
        return {
          bg: 'bg-surface-container text-on-surface border-outline-variant/30',
          icon: 'info',
        };
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/60 backdrop-blur-xs p-4 animate-fade-in overflow-y-auto">
      <div className="relative w-full max-w-3xl bg-surface border border-outline-variant/40 rounded-3xl shadow-2xl p-6 sm:p-7 flex flex-col gap-5 my-8 max-h-[90vh]">
        {/* Header */}
        <div className="flex items-center justify-between pb-3 border-b border-outline-variant/30 shrink-0">
          <div className="flex items-center gap-3">
            <div className="w-10 h-10 rounded-2xl bg-primary/10 text-primary flex items-center justify-center">
              <span className="material-symbols-outlined text-[24px]">groups</span>
            </div>
            <div>
              <h2 className="text-base font-bold text-on-surface truncate max-w-lg">
                {detail?.title || t('meeting:detail.fallbackTitle', 'Chi tiết cuộc họp')}
              </h2>
              <p className="text-xs text-on-surface-variant">
                {t('meeting:detail.project', 'Dự án:')}{' '}
                <span className="font-semibold text-primary">{detail?.projectName}</span> •{' '}
                {t('meeting:list.createdBy', 'Tạo bởi {{name}}', { name: detail?.organizerName })}
              </p>
            </div>
          </div>

          <div className="flex items-center gap-2">
            {detail && detail.status !== 'CANCELLED' && detail.status !== 'ENDED' && (
              <button
                type="button"
                onClick={() => {
                  onJoinRoom?.(detail);
                  onClose();
                }}
                className="px-3.5 py-1.5 rounded-xl bg-primary hover:bg-primary/90 text-on-primary text-xs font-semibold flex items-center gap-1.5 shadow-sm motion-press"
              >
                <span className="material-symbols-outlined text-[16px]">video_call</span>
                <span>{t('meeting:joinMeeting', 'Vào phòng họp')}</span>
              </button>
            )}
            <button
              type="button"
              onClick={onClose}
              className="p-1.5 rounded-full hover:bg-surface-container-high text-on-surface-variant hover:text-on-surface transition-colors"
            >
              <span className="material-symbols-outlined text-[20px]">close</span>
            </button>
          </div>
        </div>

        {/* Notifications */}
        {errorMsg && (
          <div className="p-3.5 rounded-2xl bg-error/10 border border-error/30 text-error text-xs flex items-center justify-between">
            <div className="flex items-center gap-2">
              <span className="material-symbols-outlined text-[18px]">error</span>
              <span>{formatUiMessage(t, errorMsg)}</span>
            </div>
            <button type="button" onClick={() => setErrorMsg(null)} className="hover:opacity-75">
              <span className="material-symbols-outlined text-[16px]">close</span>
            </button>
          </div>
        )}

        {successMsg && (
          <div className="p-3.5 rounded-2xl bg-emerald-500/10 border border-emerald-500/30 text-emerald-700 dark:text-emerald-300 text-xs flex items-center justify-between">
            <div className="flex items-center gap-2">
              <span className="material-symbols-outlined text-[18px]">check_circle</span>
              <span>{formatUiMessage(t, successMsg)}</span>
            </div>
            <button type="button" onClick={() => setSuccessMsg(null)} className="hover:opacity-75">
              <span className="material-symbols-outlined text-[16px]">close</span>
            </button>
          </div>
        )}

        {/* Tab Headers */}
        <div className="flex items-center gap-2 border-b border-outline-variant/30 text-xs shrink-0">
          <button
            type="button"
            onClick={() => setActiveTab('overview')}
            className={`px-4 py-2 font-semibold border-b-2 transition-colors flex items-center gap-1.5 ${
              activeTab === 'overview'
                ? 'border-primary text-primary'
                : 'border-transparent text-on-surface-variant hover:text-on-surface'
            }`}
          >
            <span className="material-symbols-outlined text-[16px]">info</span>
            <span>{t('meeting:detail.tabOverview', 'Tổng quan & Thành viên')}</span>
          </button>

          <button
            type="button"
            onClick={() => setActiveTab('transcript')}
            className={`px-4 py-2 font-semibold border-b-2 transition-colors flex items-center gap-1.5 ${
              activeTab === 'transcript'
                ? 'border-primary text-primary'
                : 'border-transparent text-on-surface-variant hover:text-on-surface'
            }`}
          >
            <span className="material-symbols-outlined text-[16px]">transcribe</span>
            <span>{t('meeting:detail.tabTranscript', 'Biên bản đàm thoại (Transcript)')}</span>
            {hasTranscript && (
              <span className="w-2 h-2 rounded-full bg-emerald-500" />
            )}
          </button>

          <button
            type="button"
            onClick={() => setActiveTab('ai')}
            className={`px-4 py-2 font-semibold border-b-2 transition-colors flex items-center gap-1.5 ${
              activeTab === 'ai'
                ? 'border-primary text-primary'
                : 'border-transparent text-on-surface-variant hover:text-on-surface'
            }`}
          >
            <span className="material-symbols-outlined text-[16px]">auto_awesome</span>
            <span>{t('meeting:detail.tabAi', 'Biên bản AI (Meeting Intelligence)')}</span>
            {suggestions.length > 0 && (
              <span className="px-1.5 py-0.2 rounded-full text-[10px] bg-primary/20 text-primary font-bold">
                {suggestions.length}
              </span>
            )}
          </button>
        </div>

        {/* Tab Content Body */}
        <div className="flex-1 overflow-y-auto pr-1">
          {isLoading ? (
            <div className="py-12 flex flex-col items-center justify-center gap-2 text-on-surface-variant">
              <span className="material-symbols-outlined text-[32px] animate-spin text-primary">progress_activity</span>
              <p className="text-xs">{t('meeting:detail.loading', 'Đang tải thông tin cuộc họp...')}</p>
            </div>
          ) : detail ? (
            <>
              {/* TAB 1: OVERVIEW */}
              {activeTab === 'overview' && (
                <div className="flex flex-col gap-5 animate-fade-in">
                  <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
                    <div className="p-3.5 rounded-2xl bg-surface-container-low border border-outline-variant/30 flex flex-col gap-1">
                      <span className="text-[11px] text-on-surface-variant font-medium">{t('meeting:detail.status', 'Trạng thái')}</span>
                      <span className="text-xs font-bold uppercase tracking-wider text-primary">
                        {getMeetingStatusLabel(detail.status, t)}
                      </span>
                    </div>

                    <div className="p-3.5 rounded-2xl bg-surface-container-low border border-outline-variant/30 flex flex-col gap-1">
                      <span className="text-[11px] text-on-surface-variant font-medium">{t('meeting:detail.scheduledAt', 'Thời gian lên lịch')}</span>
                      <span className="text-xs font-semibold text-on-surface">
                        {new Date(detail.scheduledTime).toLocaleString(dateLocale)}
                      </span>
                    </div>

                    <div className="p-3.5 rounded-2xl bg-surface-container-low border border-outline-variant/30 flex flex-col gap-1">
                      <span className="text-[11px] text-on-surface-variant font-medium">{t('meeting:detail.startedAt', 'Bắt đầu thực tế')}</span>
                      <span className="text-xs font-semibold text-on-surface">
                        {detail.startedAt
                          ? new Date(detail.startedAt).toLocaleTimeString(dateLocale)
                          : t('meeting:detail.notStarted', 'Chưa bắt đầu')}
                      </span>
                    </div>

                    <div className="p-3.5 rounded-2xl bg-surface-container-low border border-outline-variant/30 flex flex-col gap-1">
                      <span className="text-[11px] text-on-surface-variant font-medium">{t('meeting:detail.endedAt', 'Kết thúc thực tế')}</span>
                      <span className="text-xs font-semibold text-on-surface">
                        {detail.endedAt
                          ? new Date(detail.endedAt).toLocaleTimeString(dateLocale)
                          : t('meeting:detail.notEnded', 'Chưa kết thúc')}
                      </span>
                    </div>
                  </div>

                  {/* Participants List */}
                  <div className="flex flex-col gap-2">
                    <h3 className="text-xs font-bold text-on-surface">
                      {t('meeting:detail.participants', 'Thành viên tham gia ({{count}})', {
                        count: detail.participants.length,
                      })}
                    </h3>
                    <div className="grid grid-cols-1 sm:grid-cols-2 gap-2.5">
                      {detail.participants.map((p) => (
                        <div
                          key={p.userId}
                          className="p-3 rounded-2xl border border-outline-variant/30 bg-surface-container-lowest flex items-center justify-between"
                        >
                          <div className="flex items-center gap-2.5">
                            <div className="w-8 h-8 rounded-full bg-primary/20 text-primary text-xs font-bold flex items-center justify-center">
                              {p.avatarUrl ? (
                                <img src={p.avatarUrl} alt={p.fullName} className="w-full h-full rounded-full object-cover" />
                              ) : (
                                p.fullName.charAt(0).toUpperCase()
                              )}
                            </div>
                            <div>
                              <p className="text-xs font-bold text-on-surface">{p.fullName}</p>
                              <span className="text-[10px] text-on-surface-variant">{p.email}</span>
                            </div>
                          </div>

                          <div className="flex items-center gap-1.5">
                          {detail.status === 'SCHEDULED' &&
                            p.userId !== detail.organizerId &&
                            (canManageInvitees || detail.organizerId === currentUserId) && (
                              <button
                                type="button"
                                disabled={removingUserId === p.userId}
                                onClick={() => handleRemoveParticipant(p.userId)}
                                title={t('meeting:participants.remove', 'Gỡ khỏi danh sách mời')}
                                aria-label={t('meeting:participants.remove', 'Gỡ khỏi danh sách mời')}
                                className="w-6 h-6 rounded-full flex items-center justify-center text-on-surface-variant hover:text-red-600 hover:bg-red-500/10 disabled:opacity-40"
                              >
                                <span className="material-symbols-outlined text-[16px]">person_remove</span>
                              </button>
                            )}
                          <span
                            className={`text-[10px] font-semibold px-2 py-0.5 rounded-full ${
                              p.status === 'JOINED'
                                ? 'bg-emerald-500/10 text-emerald-600 dark:text-emerald-400 border border-emerald-500/30'
                                : 'bg-surface-container text-on-surface-variant'
                            }`}
                          >
                            {p.status}
                          </span>
                          </div>
                        </div>
                      ))}
                    </div>
                  </div>
                </div>
              )}

              {/* TAB 2: TRANSCRIPT */}
              {activeTab === 'transcript' && (
                <div className="flex flex-col gap-4 animate-fade-in">
                  <div className="flex items-center justify-between">
                    <div>
                      <h3 className="text-xs font-bold text-on-surface">
                        {t('meeting:transcript.title', 'Biên bản thoại cuộc họp (Transcript)')}
                      </h3>
                      <p className="text-[11px] text-on-surface-variant">
                        {t('meeting:transcript.hint', 'Nhập hoặc cập nhật nội dung đàm thoại có mốc thời gian dạng')}{' '}
                        <span className="font-mono text-primary">
                          {t('meeting:transcript.format', '[mm:ss] Người nói: nội dung')}
                        </span>
                      </p>
                    </div>

                    <div className="flex items-center gap-2">
                      {canSaveAndAnalyze ? (
                        <button
                          type="button"
                          onClick={() => handleSaveTranscript(true)}
                          disabled={isSavingTranscript}
                          className="px-3.5 py-1.5 rounded-xl bg-gradient-to-r from-primary to-indigo-600 hover:opacity-90 text-on-primary text-xs font-semibold flex items-center gap-1.5 shadow-sm motion-press disabled:opacity-50"
                        >
                          <span className={`material-symbols-outlined text-[16px] ${isSavingTranscript ? 'animate-spin' : ''}`}>
                            {isSavingTranscript ? 'progress_activity' : 'psychology'}
                          </span>
                          <span>{t('meeting:pipeline.saveAndAnalyze', 'Lưu & phân tích')}</span>
                        </button>
                      ) : (
                        renderReprocessButton()
                      )}
                      <button
                        type="button"
                        onClick={handleInsertSampleTranscript}
                        className="px-3 py-1.5 rounded-xl bg-surface-container-high hover:bg-surface-container-highest text-on-surface text-xs font-medium flex items-center gap-1.5 transition-colors motion-press border border-outline-variant/30"
                      >
                        <span className="material-symbols-outlined text-[16px] text-primary">auto_fix_high</span>
                        <span>{t('meeting:transcript.demo', 'Mẫu thoại demo')}</span>
                      </button>

                      <button
                        type="button"
                        onClick={() => handleSaveTranscript()}
                        disabled={isSavingTranscript}
                        className="px-3.5 py-1.5 rounded-xl bg-primary hover:bg-primary/90 text-on-primary text-xs font-semibold flex items-center gap-1.5 shadow-sm motion-press disabled:opacity-50"
                      >
                        <span className="material-symbols-outlined text-[16px]">save</span>
                        <span>
                          {isSavingTranscript
                            ? t('meeting:transcript.saving', 'Đang lưu...')
                            : t('meeting:transcript.save', 'Lưu biên bản')}
                        </span>
                      </button>
                    </div>
                  </div>

                  {/* R4.2: trạng thái biên bản tạo từ ghi âm */}
                  {transcriptStatus === 'PROCESSING' &&
                    renderPipelinePanel(
                      'progress',
                      t('meeting:pipeline.transcript.processing', 'Đang tạo biên bản từ ghi âm…'),
                      t(
                        'meeting:pipeline.processingHint',
                        'Biên bản sẽ tự hiện ở đây khi xử lý xong, thường dưới một phút. Bạn vẫn có thể nhập biên bản tay.'
                      )
                    )}
                  {transcriptStatus === 'NO_DATA' &&
                    renderPipelinePanel(
                      'empty',
                      t('meeting:pipeline.transcript.no_data', 'Không có dữ liệu phân tích'),
                      t(
                        'meeting:pipeline.noDataHint',
                        'Cuộc họp không có ghi âm nào để tạo biên bản. Hãy nhập hoặc dán biên bản vào ô bên dưới.'
                      )
                    )}
                  {transcriptStatus === 'FAILED' &&
                    renderPipelinePanel(
                      'error',
                      t('meeting:pipeline.transcript.failed', 'Tạo biên bản thất bại'),
                      pipelineError
                    )}
                  {transcriptStatus === 'COMPLETED' && transcriptSource === 'AUDIO' && (
                    <div className="self-start inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full text-[11px] font-medium bg-primary/10 text-primary border border-primary/20">
                      <span className="material-symbols-outlined text-[14px]">graphic_eq</span>
                      <span>{t('meeting:pipeline.autoSource', 'Tạo tự động từ ghi âm')}</span>
                    </div>
                  )}

                  <textarea
                    rows={12}
                    value={transcriptContent}
                    onChange={(e) => {
                      transcriptDirtyRef.current = true;
                      setTranscriptContent(e.target.value);
                    }}
                    placeholder={t(
                      'meeting:transcript.placeholder',
                      '[00:05] PM: Bắt đầu cuộc họp sprint planning\n[02:15] Nam: Chúng ta thống nhất dùng mô hình Modular Monolith (DECISION)\n[05:40] Minh: Tôi sẽ hoàn thành API Meeting trước thứ Sáu (ACTION_ITEM)'
                    )}
                    className="w-full p-4 rounded-2xl border border-outline-variant bg-surface text-on-surface font-mono text-xs leading-relaxed focus:ring-2 focus:ring-primary/40 focus:outline-hidden"
                  />
                </div>
              )}

              {/* TAB 3: MEETING INTELLIGENCE (AI) */}
              {activeTab === 'ai' && (
                <div className="flex flex-col gap-4 animate-fade-in">
                  <div className="flex items-center justify-between">
                    <div>
                      <h3 className="text-xs font-bold text-on-surface flex items-center gap-1.5">
                        <span className="material-symbols-outlined text-primary text-[18px]">auto_awesome</span>
                        <span>{t('meeting:ai.panelTitle', 'Trợ lý AI phân tích cuộc họp (Meeting Intelligence)')}</span>
                      </h3>
                      <p className="text-[11px] text-on-surface-variant">
                        {t(
                          'meeting:ai.panelHint',
                          'Tự động nhận diện 6 nhóm tín hiệu nghiệp vụ (Action Item, Quyết định, Điểm nghẽn, Rủi ro...) kèm mốc thời gian'
                        )}
                      </p>
                    </div>

                    {renderReprocessButton()}
                  </div>

                  {/* R4.2: bước AI chạy lại thất bại nhưng vẫn còn gợi ý cũ → báo lỗi phía trên danh sách */}
                  {aiStatus === 'FAILED' && suggestions.length > 0 && (
                    <div className="p-3 rounded-2xl bg-error/10 border border-error/30 text-error text-xs flex items-center gap-2">
                      <span className="material-symbols-outlined text-[18px]">error</span>
                      <span>
                        {getTranscriptAiStatusLabel('FAILED', t)}: {pipelineError}
                      </span>
                    </div>
                  )}

                  {transcriptStatus === 'PROCESSING' ? (
                    renderPipelinePanel(
                      'progress',
                      getTranscriptStatusLabel('PROCESSING', t),
                      t('meeting:pipeline.waitingHint', 'AI sẽ tự phân tích ngay khi biên bản tạo xong.')
                    )
                  ) : transcriptStatus === 'NO_DATA' ? (
                    renderPipelinePanel(
                      'empty',
                      getTranscriptStatusLabel('NO_DATA', t),
                      t(
                        'meeting:pipeline.noDataAiHint',
                        'Hãy nhập biên bản ở tab Biên bản đàm thoại, lưu lại rồi bấm "Phân tích lại".'
                      )
                    )
                  ) : transcriptStatus === 'FAILED' ? (
                    renderPipelinePanel('error', getTranscriptStatusLabel('FAILED', t), pipelineError)
                  ) : aiStatus === 'RUNNING' ? (
                    <div className="p-10 rounded-2xl border border-primary/20 bg-primary/5 flex flex-col items-center justify-center gap-3 text-center animate-pulse">
                      <div className="w-12 h-12 rounded-2xl bg-primary/10 text-primary flex items-center justify-center">
                        <span className="material-symbols-outlined text-[30px] animate-spin">progress_activity</span>
                      </div>
                      <div className="flex flex-col gap-1 max-w-md">
                        <h4 className="text-sm font-bold text-on-surface">
                          {t('meeting:ai.analyzingTitle', 'Gemini AI đang tự động phân tích biên bản thoại...')}
                        </h4>
                        <p className="text-xs text-on-surface-variant leading-relaxed">
                          {t(
                            'meeting:ai.analyzingBody',
                            'Đang bóc tách 6 nhóm tín hiệu nghiệp vụ: Việc cần làm (Action Items), Quyết định (Decisions), Điểm nghẽn (Blockers), Rủi ro (Risks), Phụ thuộc (Dependencies), và Yêu cầu mới (Requirements).'
                          )}
                        </p>
                      </div>
                    </div>
                  ) : !hasTranscript ? (
                    <div className="p-8 rounded-2xl border border-dashed border-outline-variant flex flex-col items-center justify-center gap-2 text-center text-on-surface-variant">
                      <span className="material-symbols-outlined text-[36px] text-outline">description</span>
                      <p className="text-xs font-semibold">
                        {t('meeting:ai.noTranscript', 'Chưa có dữ liệu biên bản thoại (Transcript)')}
                      </p>
                      <p className="text-[11px] max-w-sm">
                        <Trans
                          i18nKey="meeting:ai.noTranscriptHint"
                          defaults="Hãy chuyển qua tab <b>Biên bản đàm thoại</b> để nhập nội dung cuộc họp trước khi chạy trợ lý AI phân tích."
                          components={{ b: <b /> }}
                        />
                      </p>
                    </div>
                  ) : suggestions.length === 0 && aiStatus === 'FAILED' ? (
                    renderPipelinePanel('error', getTranscriptAiStatusLabel('FAILED', t), pipelineError)
                  ) : suggestions.length === 0 && aiStatus === 'NONE' ? (
                    renderPipelinePanel(
                      'empty',
                      getTranscriptAiStatusLabel('NONE', t),
                      canManage
                        ? t('meeting:pipeline.aiNotRunHint', 'Bấm "Phân tích lại" để AI tạo gợi ý từ biên bản này.')
                        : t(
                            'meeting:pipeline.aiNotRunHintViewer',
                            'Người tổ chức hoặc Trưởng dự án có thể chạy phân tích AI cho biên bản này.'
                          )
                    )
                  ) : suggestions.length === 0 ? (
                    <div className="p-8 rounded-2xl border border-dashed border-outline-variant flex flex-col items-center justify-center gap-2 text-center text-on-surface-variant">
                      <span className="material-symbols-outlined text-[36px] text-primary">auto_awesome</span>
                      <p className="text-xs font-semibold">
                        {t('meeting:ai.noSignals', 'Chưa phát hiện việc cần làm hoặc quyết định nào')}
                      </p>
                      <p className="text-[11px] max-w-sm">
                        <Trans
                          i18nKey="meeting:ai.noSignalsHint"
                          defaults='Biên bản thoại hiện tại không chứa công việc hoặc quyết định rõ ràng. Bạn có thể bấm nút <b>"Phân tích lại AI"</b> phía trên để chạy lại.'
                          components={{ b: <b /> }}
                        />
                      </p>
                    </div>
                  ) : (
                    <div className="flex flex-col gap-3">
                      {/* Signal Filter Chips */}
                      <div className="flex items-center gap-1.5 p-1 rounded-2xl bg-surface-container border border-outline-variant/20 overflow-x-auto">
                        {[
                          { id: 'ALL', label: t('meeting:ai.filterAll', 'Tất cả'), count: suggestions.length },
                          { id: 'ACTION_ITEM', label: t('meeting:ai.filterActionItem', 'Việc cần làm'), count: suggestions.filter((s) => s.type === 'ACTION_ITEM').length },
                          { id: 'DECISION', label: t('meeting:ai.filterDecision', 'Quyết định'), count: suggestions.filter((s) => s.type === 'DECISION').length },
                          { id: 'RISK_BLOCKER', label: t('meeting:ai.filterRiskBlocker', 'Rủi ro & Điểm nghẽn'), count: suggestions.filter((s) => s.type === 'BLOCKER' || s.type === 'RISK' || s.type === 'DEPENDENCY').length },
                          { id: 'REQUIREMENT', label: t('meeting:ai.filterRequirement', 'Yêu cầu mới'), count: suggestions.filter((s) => s.type === 'REQUIREMENT').length },
                        ].map((chip) => (
                          <button
                            key={chip.id}
                            type="button"
                            onClick={() => setSignalFilter(chip.id as typeof signalFilter)}
                            className={`px-2.5 py-1 rounded-xl text-xs font-semibold flex items-center gap-1.5 transition-all whitespace-nowrap ${
                              signalFilter === chip.id
                                ? 'bg-surface text-primary shadow-xs font-bold'
                                : 'text-on-surface-variant hover:text-on-surface'
                            }`}
                          >
                            <span>{chip.label}</span>
                            <span className="text-[10px] px-1.5 py-0.2 rounded-full bg-surface-container-high">
                              {chip.count}
                            </span>
                          </button>
                        ))}
                      </div>

                      {suggestions
                        .filter((s) => {
                          if (signalFilter === 'ALL') return true;
                          if (signalFilter === 'ACTION_ITEM') return s.type === 'ACTION_ITEM';
                          if (signalFilter === 'DECISION') return s.type === 'DECISION';
                          if (signalFilter === 'RISK_BLOCKER') return s.type === 'BLOCKER' || s.type === 'RISK' || s.type === 'DEPENDENCY';
                          if (signalFilter === 'REQUIREMENT') return s.type === 'REQUIREMENT';
                          return true;
                        })
                        .map((item) => {
                        const badge = getSignalBadge(item.type);
                        const isAccepted = item.status === 'ACCEPTED';
                        const isRejected = item.status === 'REJECTED';
                        // #69: chỉ gợi ý PENDING còn thao tác được; EDITED hiển thị như đã xử lý
                        const isPending = item.status === 'PENDING';
                        const isOtherProcessed = !isPending && !isAccepted && !isRejected;

                        return (
                          <div
                            key={item.id}
                            className={`p-4 rounded-2xl border transition-all flex flex-col gap-3 ${
                              isAccepted
                                ? 'bg-emerald-500/5 border-emerald-500/30'
                                : isRejected || isOtherProcessed
                                ? 'bg-surface-container-lowest/50 border-outline-variant/20 opacity-60'
                                : 'bg-surface border-outline-variant/40 hover:border-primary/40 shadow-xs'
                            }`}
                          >
                            <div className="flex items-start justify-between gap-3">
                              <div className="flex flex-wrap items-center gap-2">
                                <span className={`inline-flex items-center gap-1 px-2.5 py-0.5 rounded-full text-[10px] font-bold border ${badge.bg}`}>
                                  <span className="material-symbols-outlined text-[12px]">{badge.icon}</span>
                                  <span>{getMeetingSignalTypeLabel(item.type, t)}</span>
                                </span>

                                <span className="font-mono text-[10px] px-2 py-0.5 rounded-full bg-surface-container text-on-surface font-semibold border border-outline-variant/30">
                                  {item.sourceReference}
                                </span>

                                {item.suggestedPriority && (
                                  <span className="text-[10px] px-2 py-0.5 rounded-full bg-amber-500/10 text-amber-700 dark:text-amber-300 font-semibold border border-amber-500/30">
                                    {t('meeting:ai.priority', 'Ưu tiên: {{value}}', {
                                      value: getTaskPriorityLabel(item.suggestedPriority, t),
                                    })}
                                  </span>
                                )}

                                {item.suggestedAssignee ? (
                                  <span
                                    className="inline-flex items-center gap-1 text-[10px] px-2.5 py-0.5 rounded-full bg-blue-500/10 text-blue-700 dark:text-blue-300 font-semibold border border-blue-500/30 max-w-full"
                                    title={t('meeting:ai.assignee', 'Người phụ trách: {{name}}', { name: item.suggestedAssignee })}
                                  >
                                    <span className="material-symbols-outlined text-[12px] shrink-0">person</span>
                                    <span className="truncate">
                                      {t('meeting:ai.assignedTo', 'Giao cho: {{name}}', { name: item.suggestedAssignee })}
                                    </span>
                                  </span>
                                ) : (
                                  <span className="inline-flex items-center gap-1 text-[10px] px-2 py-0.5 rounded-full bg-surface-container text-on-surface-variant border border-outline-variant/30">
                                    <span className="material-symbols-outlined text-[12px]">person_off</span>
                                    <span>{t('meeting:ai.noAssignee', 'Chưa chỉ định người nhận')}</span>
                                  </span>
                                )}

                                {item.suggestedDeadline && (
                                  <span className="inline-flex items-center gap-1 text-[10px] px-2.5 py-0.5 rounded-full bg-purple-500/10 text-purple-700 dark:text-purple-300 font-semibold border border-purple-500/30">
                                    <span className="material-symbols-outlined text-[12px]">calendar_today</span>
                                    <span>{t('meeting:ai.deadline', 'Hạn chót: {{value}}', { value: item.suggestedDeadline })}</span>
                                  </span>
                                )}
                              </div>

                              <span className="text-[10px] font-bold uppercase tracking-wider text-on-surface-variant">
                                {item.status}
                              </span>
                            </div>

                            <div>
                              <h4 className="text-xs font-bold text-on-surface">{item.title}</h4>
                              <p className="text-xs text-on-surface-variant mt-1 leading-relaxed whitespace-pre-wrap">
                                {item.description}
                              </p>
                            </div>

                            {isRejected && (
                              <div className="pt-2 border-t border-outline-variant/20 flex items-center justify-between text-xs text-outline italic">
                                <span>{t('meeting:ai.dismissed', 'Đã bỏ qua')}</span>
                                {item.canReview && (
                                  <button
                                    type="button"
                                    onClick={() => handleRestoreSuggestion(item.id)}
                                    disabled={restoringSuggestionId === item.id}
                                    className="not-italic text-primary hover:underline font-semibold inline-flex items-center gap-1 transition-colors motion-press cursor-pointer"
                                    title={t('meeting:ai.restoreTooltip', 'Khôi phục lại đề xuất này để tạo Task')}
                                  >
                                    <span className="material-symbols-outlined text-[14px]">
                                      {restoringSuggestionId === item.id ? 'progress_activity' : 'undo'}
                                    </span>
                                    <span>{t('meeting:ai.restore', 'Khôi phục')}</span>
                                  </button>
                                )}
                              </div>
                            )}

                            {isOtherProcessed && (
                              <div className="pt-2 border-t border-outline-variant/20 text-xs text-outline italic">
                                {t('meeting:ai.processed', 'Đã xử lý')}
                              </div>
                            )}

                            {isPending && !item.canReview && (
                              <div className="pt-2 border-t border-outline-variant/20 text-xs text-outline italic">
                                {t('meeting:ai.awaitingManagerReview', 'Chờ Trưởng dự án duyệt')}
                              </div>
                            )}

                            {/* Actions for ACTION_ITEM */}
                            {isPending && item.canReview && (
                              <div className="flex items-center justify-end gap-2 pt-2 border-t border-outline-variant/20">
                                <button
                                  type="button"
                                  onClick={() => handleRejectSuggestion(item.id)}
                                  className="px-3 py-1 rounded-xl text-on-surface-variant hover:bg-surface-container text-xs font-medium transition-colors"
                                >
                                  {t('meeting:ai.reject', 'Bỏ qua')}
                                </button>

                                {CONVERTIBLE_TYPES.includes(item.type) ? (
                                  <>
                                    <button
                                      type="button"
                                      onClick={() => setEditingSuggestion(item)}
                                      disabled={convertingSuggestionId === item.id}
                                      className="px-3 py-1.5 rounded-xl bg-surface-container hover:bg-surface-container-high text-on-surface text-xs font-semibold flex items-center gap-1.5 transition-colors motion-press disabled:opacity-50"
                                      title={t('meeting:ai.editAndCreate', 'Chỉnh sửa trước khi tạo Task')}
                                    >
                                      <span className="material-symbols-outlined text-[14px]">edit</span>
                                      <span>{t('meeting:ai.edit', 'Sửa')}</span>
                                    </button>

                                    <button
                                      type="button"
                                      onClick={() => handleConvertToTask(item)}
                                      disabled={convertingSuggestionId === item.id}
                                      className="px-3.5 py-1.5 rounded-xl bg-primary hover:bg-primary/90 text-on-primary text-xs font-semibold flex items-center gap-1.5 shadow-xs transition-colors motion-press disabled:opacity-50"
                                    >
                                      <span className="material-symbols-outlined text-[14px]">
                                        {convertingSuggestionId === item.id ? 'progress_activity' : 'add_task'}
                                      </span>
                                      <span>
                                        {convertingSuggestionId === item.id
                                          ? t('meeting:ai.creating', 'Đang tạo...')
                                          : t('meeting:ai.createTask', 'Tạo Task trên Kanban')}
                                      </span>
                                    </button>
                                  </>
                                ) : (
                                  <span className="text-xs text-outline italic">
                                    {t('meeting:ai.recordOnly', 'Chỉ ghi nhận, không tạo task')}
                                  </span>
                                )}
                              </div>
                            )}

                            {isRejected && (
                              <div className="pt-2 border-t border-outline-variant/20 text-xs text-outline italic">
                                {t('meeting:ai.dismissed', 'Đã bỏ qua gợi ý này')}
                              </div>
                            )}

                            {isAccepted && (
                              <div className="flex items-center gap-1.5 text-xs text-emerald-600 dark:text-emerald-400 font-semibold">
                                <span className="material-symbols-outlined text-[16px]">check_circle</span>
                                <span>{t('meeting:ai.converted', 'Đã chuyển đổi thành công việc chính thức trên Kanban')}</span>
                              </div>
                            )}
                          </div>
                        );
                      })}
                    </div>
                  )}
                </div>
              )}
            </>
          ) : null}
        </div>
      </div>

      {editingSuggestion && detail && (
        <EditAiSuggestionModal
          isOpen={!!editingSuggestion}
          onClose={() => setEditingSuggestion(null)}
          suggestion={{
            id: editingSuggestion.id,
            title: editingSuggestion.title,
            description: editingSuggestion.description,
            suggestedPriority: editingSuggestion.suggestedPriority,
            suggestedDeadline: editingSuggestion.suggestedDeadline,
            suggestedAssignee: editingSuggestion.suggestedAssignee,
            sourceReference: editingSuggestion.sourceReference,
          }}
          projectId={detail.projectId}
          onSubmit={handleEditAndConvert}
          isSubmitting={convertingSuggestionId === editingSuggestion.id}
        />
      )}
    </div>
  );
};
