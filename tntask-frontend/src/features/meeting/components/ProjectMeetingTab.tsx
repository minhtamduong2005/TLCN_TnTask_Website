import React, { useState, useEffect } from 'react';
import { useTranslation } from 'react-i18next';
import { getMeetingPipelineLabel, getMeetingStatusLabel, meetingPipelineToneClass } from '@/shared/utils/meetingLabel';
import { getDateLocale } from '@/shared/utils/dateLocale';
import { authApi } from '@/features/auth/api/authApi';
import { useSubscription } from '@/shared/hooks/useWebSocket';
import { ProjectMember } from '@/features/project/types';
import { meetingApi } from '../api/meetingApi';
import { MeetingItem, MeetingJoinInfo } from '../types/meeting.types';
import { CreateMeetingModal } from './CreateMeetingModal';
import { MeetingRoomModal } from './MeetingRoomModal';
import { MeetingDetailModal } from './MeetingDetailModal';
import { UiMessage, extractErrorText, formatUiMessage, uiError, uiKey } from '@/shared/utils/uiMessage';
import { useConfirmDialog } from '@/shared/components/ConfirmModal';

interface ProjectMeetingTabProps {
  projectId: string;
  projectName: string;
  workspaceId: string;
  isPM: boolean;
  members: ProjectMember[];
}

export const ProjectMeetingTab: React.FC<ProjectMeetingTabProps> = ({
  projectId,
  projectName,
  workspaceId,
  isPM,
  members,
}) => {
  const currentUser = authApi.getStoredUser();

  const [meetings, setMeetings] = useState<MeetingItem[]>([]);
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState<UiMessage | null>(null);

  // Filters
  const [activeFilter, setActiveFilter] = useState<'ALL' | 'ONGOING' | 'SCHEDULED' | 'ENDED'>('ALL');
  const [searchQuery, setSearchQuery] = useState('');

  // Modals state
  const [isCreateModalOpen, setIsCreateModalOpen] = useState(false);
  const { t, i18n } = useTranslation(['meeting', 'common']);
  const [activeRoomMeeting, setActiveRoomMeeting] = useState<MeetingItem | null>(null);
  const [activeJoinInfo, setActiveJoinInfo] = useState<MeetingJoinInfo | null>(null);
  const [selectedDetailMeetingId, setSelectedDetailMeetingId] = useState<string | null>(null);
  const [successMessage, setSuccessMessage] = useState<UiMessage | null>(null);
  const { confirm, ConfirmDialog } = useConfirmDialog();

  const fetchMeetings = async () => {
    if (!projectId) return;
    try {
      setIsLoading(true);
      setError(null);
      const data = await meetingApi.getProjectMeetings(projectId);
      setMeetings(data);
    } catch (err) {
      setError(uiError(err, 'meeting:list.errors.loadProject', 'Không thể tải danh sách cuộc họp dự án'));
    } finally {
      setIsLoading(false);
    }
  };

  // Tải lại nền (sự kiện WS, polling): không hiện vòng xoay, lỗi thì giữ danh sách cũ
  const refreshMeetingsSilently = async () => {
    if (!projectId) return;
    try {
      setMeetings(await meetingApi.getProjectMeetings(projectId));
    } catch (err) {
      console.warn('[Meeting] background refresh failed', err);
    }
  };

  useEffect(() => {
    fetchMeetings();
  // eslint-disable-next-line react-hooks/exhaustive-deps -- hàm nạp tạo lại mỗi lần render; chỉ chạy lại khi các giá trị trong mảng đổi
  }, [projectId]);

  // #41: cuộc họp được tạo/sửa/bắt đầu/hủy/kết thúc ở phiên khác → tải lại danh sách.
  // Phiên R4: kể cả MEETING_TRANSCRIPT_READY / MEETING_TRANSCRIPT_FAILED / MEETING_AI_READY của job nền.
  useSubscription(projectId ? `/topic/project/${projectId}/meetings` : null, () => {
    refreshMeetingsSilently();
  });

  // R4.3: polling dự phòng 5 s khi có cuộc họp đang tạo biên bản / đang phân tích AI
  const hasWaitingMeeting = meetings.some((m) => m.transcriptStatus === 'PROCESSING' || m.aiStatus === 'RUNNING');
  useEffect(() => {
    if (!hasWaitingMeeting) return;
    const timer = setInterval(refreshMeetingsSilently, 5000);
    return () => clearInterval(timer);
    // eslint-disable-next-line react-hooks/exhaustive-deps -- hàm nạp tạo lại mỗi lần render; chỉ chạy lại khi các giá trị trong mảng đổi
  }, [hasWaitingMeeting, projectId]);

  // Lọc cuộc họp
  const filteredMeetings = meetings.filter((m) => {
    // Filter theo tab
    if (activeFilter !== 'ALL' && m.status !== activeFilter) {
      return false;
    }
    // Filter theo search
    if (searchQuery.trim() && !m.title.toLowerCase().includes(searchQuery.toLowerCase())) {
      return false;
    }
    return true;
  });

  // #39: mọi đường mở phòng đều gọi join trước (ghi nhận tham gia, chuyển ONGOING, lấy JWT JaaS)
  const openRoom = async (meeting: MeetingItem) => {
    try {
      const joinInfo = await meetingApi.joinMeeting(meeting.id);
      setActiveJoinInfo(joinInfo);
      setActiveRoomMeeting(meeting);
      fetchMeetings();
    } catch (err) {
      alert(extractErrorText(err) ?? t('meeting:room.joinFailed', 'Không thể tham gia cuộc họp'));
    }
  };

  const handleStartInstantMeeting = async () => {
    try {
      const now = new Date();
      const title = t('meeting:quick.title', 'Họp nhanh: {{projectName}} - {{time}}', {
        projectName,
        time: now.toLocaleTimeString(getDateLocale(i18n.language), { hour: '2-digit', minute: '2-digit' }),
      });
      const allMemberUserIds = members.map((m) => m.userId);

      const created = await meetingApi.createMeeting(projectId, {
        title,
        scheduledTime: now.toISOString(),
        invitedUserIds: allMemberUserIds,
      });

      openRoom(created);
    } catch (err) {
      alert(extractErrorText(err) ?? t('meeting:list.errors.instantFailed', 'Không thể tạo cuộc họp nhanh'));
    }
  };

  const handleDeleteMeeting = async (meetingId: string, title: string) => {
    const ok = await confirm({
      title: t('meeting:list.cancel', 'Hủy cuộc họp'),
      description: t('meeting:confirm.cancelNamed', 'Bạn có chắc chắn muốn hủy cuộc họp "{{title}}"?', { title }),
      type: 'danger',
      confirmLabel: t('common:actions.delete', 'Hủy cuộc họp'),
    });
    if (!ok) return;

    try {
      await meetingApi.cancelMeeting(meetingId);
      fetchMeetings();
    } catch (err) {
      alert(extractErrorText(err) ?? t('meeting:list.errors.cancelFailed', 'Không thể hủy cuộc họp'));
    }
  };

  return (
    <div className="flex flex-col gap-6 animate-fade-in">
      {/* Top Header Card */}
      <div className="p-6 rounded-3xl bg-surface border border-outline-variant/30 flex flex-col md:flex-row md:items-center justify-between gap-4 shadow-xs">
        <div className="flex items-start gap-4">
          <div className="w-12 h-12 rounded-2xl bg-indigo-500/10 text-indigo-600 dark:text-indigo-400 flex items-center justify-center shrink-0">
            <span className="material-symbols-outlined text-[28px]">video_chat</span>
          </div>
          <div>
            <h2 className="text-lg font-bold text-on-surface">
              {t('meeting:list.projectTitle', 'Cuộc họp dự án & Biên bản AI')}
            </h2>
            <p className="text-xs text-on-surface-variant mt-0.5">
              {t(
                'meeting:list.projectSubtitle',
                'Họp trực tuyến âm thanh/hình ảnh chuẩn HD (Jitsi), tự động trích xuất Action Items, Quyết định và tạo Task vào Kanban.'
              )}
            </p>
          </div>
        </div>

        <div className="flex items-center gap-2.5 flex-wrap self-start md:self-auto">
          <button
            type="button"
            onClick={handleStartInstantMeeting}
            className="px-4 py-2 rounded-2xl bg-surface-container-high hover:bg-surface-container-highest text-on-surface font-semibold text-xs flex items-center gap-2 border border-outline-variant/40 transition-colors shadow-2xs motion-press"
          >
            <span className="material-symbols-outlined text-[18px] text-rose-500">bolt</span>
            <span>{t('meeting:instantMeeting', 'Họp nhanh tức thì')}</span>
          </button>

          <button
            type="button"
            onClick={() => setIsCreateModalOpen(true)}
            className="px-4 py-2 rounded-2xl bg-primary hover:bg-primary/90 text-on-primary font-semibold text-xs flex items-center gap-2 shadow-xs transition-colors motion-press"
          >
            <span className="material-symbols-outlined text-[18px]">add</span>
            <span>{t('meeting:createMeeting', 'Lên lịch cuộc họp')}</span>
          </button>
        </div>
      </div>

      {/* Filter & Search Bar */}
      <div className="flex flex-col sm:flex-row items-stretch sm:items-center justify-between gap-3">
        {/* Status Filter Buttons */}
        <div className="flex items-center gap-1.5 p-1 rounded-2xl bg-surface-container border border-outline-variant/20 overflow-x-auto">
          {[
            { id: 'ALL', label: t('meeting:tabs.all', 'Tất cả'), count: meetings.length },
            { id: 'ONGOING', label: t('meeting:tabs.ongoing', 'Đang họp'), count: meetings.filter((m) => m.status === 'ONGOING').length },
            { id: 'SCHEDULED', label: t('meeting:tabs.scheduled', 'Sắp diễn ra'), count: meetings.filter((m) => m.status === 'SCHEDULED').length },
            { id: 'ENDED', label: t('meeting:tabs.ended', 'Đã kết thúc'), count: meetings.filter((m) => m.status === 'ENDED').length },
          ].map((tab) => (
            <button
              key={tab.id}
              type="button"
              onClick={() => setActiveFilter(tab.id as typeof activeFilter)}
              className={`px-3 py-1.5 rounded-xl text-xs font-semibold flex items-center gap-1.5 transition-all whitespace-nowrap ${
                activeFilter === tab.id
                  ? 'bg-surface text-primary shadow-xs font-bold'
                  : 'text-on-surface-variant hover:text-on-surface'
              }`}
            >
              <span>{tab.label}</span>
              <span
                className={`text-[10px] px-1.5 py-0.2 rounded-full ${
                  activeFilter === tab.id ? 'bg-primary/10 text-primary' : 'bg-surface-container-high'
                }`}
              >
                {tab.count}
              </span>
            </button>
          ))}
        </div>

        {/* Search */}
        <div className="relative min-w-[240px]">
          <span className="material-symbols-outlined absolute left-3 top-1/2 -translate-y-1/2 text-[18px] text-on-surface-variant">
            search
          </span>
          <input
            type="text"
            placeholder={t('meeting:list.search', 'Tìm theo tên cuộc họp...')}
            value={searchQuery}
            onChange={(e) => setSearchQuery(e.target.value)}
            className="w-full pl-9 pr-3 py-1.5 rounded-2xl bg-surface border border-outline-variant/30 text-xs text-on-surface placeholder:text-on-surface-variant/60 focus:outline-none focus:border-primary transition-colors"
          />
        </div>
      </div>

      {/* Success banner */}
      {successMessage && (
        <div className="p-4 rounded-2xl bg-emerald-500/10 border border-emerald-500/20 text-emerald-600 dark:text-emerald-400 text-xs flex items-center justify-between animate-fade-in">
          <div className="flex items-center gap-2">
            <span className="material-symbols-outlined text-[18px]">check_circle</span>
            <span>{formatUiMessage(t, successMessage)}</span>
          </div>
          <button
            type="button"
            onClick={() => setSuccessMessage(null)}
            className="p-1 hover:bg-emerald-500/10 rounded-lg transition-colors"
          >
            <span className="material-symbols-outlined text-[16px]">close</span>
          </button>
        </div>
      )}

      {/* Error state */}
      {error && (
        <div className="p-4 rounded-2xl bg-error/10 border border-error/20 text-error text-xs flex items-center justify-between">
          <div className="flex items-center gap-2">
            <span className="material-symbols-outlined text-[18px]">error</span>
            <span>{formatUiMessage(t, error)}</span>
          </div>
          <button type="button" onClick={fetchMeetings} className="underline font-semibold hover:opacity-80">
            {t('meeting:list.retry', 'Thử lại')}
          </button>
        </div>
      )}

      {/* Loading state */}
      {isLoading ? (
        <div className="py-16 flex flex-col items-center justify-center gap-3 text-on-surface-variant">
          <span className="material-symbols-outlined text-[32px] animate-spin text-primary">progress_activity</span>
          <p className="text-xs">{t('meeting:list.loading', 'Đang tải danh sách cuộc họp...')}</p>
        </div>
      ) : filteredMeetings.length === 0 ? (
        <div className="py-16 px-4 rounded-3xl border border-dashed border-outline-variant/50 flex flex-col items-center justify-center text-center gap-3 bg-surface/50">
          <div className="w-14 h-14 rounded-full bg-surface-container-high flex items-center justify-center text-on-surface-variant">
            <span className="material-symbols-outlined text-[32px]">videocam_off</span>
          </div>
          <div>
            <h3 className="text-sm font-semibold text-on-surface">{t('meeting:list.empty', 'Không có cuộc họp nào')}</h3>
            <p className="text-xs text-on-surface-variant mt-1 max-w-sm">
              {searchQuery || activeFilter !== 'ALL'
                ? t('meeting:list.emptyFiltered', 'Không tìm thấy cuộc họp nào phù hợp với bộ lọc hiện tại.')
                : t(
                    'meeting:list.emptyProject',
                    'Dự án chưa có cuộc họp nào được lên lịch. Hãy tạo cuộc họp mới để thảo luận cùng nhóm!'
                  )}
            </p>
          </div>
          <button
            type="button"
            onClick={() => setIsCreateModalOpen(true)}
            className="mt-2 px-4 py-2 rounded-2xl bg-primary text-on-primary text-xs font-semibold flex items-center gap-2 hover:bg-primary/90 transition-colors motion-press"
          >
            <span className="material-symbols-outlined text-[18px]">add</span>
            <span>{t('meeting:list.scheduleNow', 'Lên lịch cuộc họp ngay')}</span>
          </button>
        </div>
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-4">
          {filteredMeetings.map((m) => {
            const isOngoing = m.status === 'ONGOING';
            const isScheduled = m.status === 'SCHEDULED';
            const isEnded = m.status === 'ENDED';

            return (
              <div
                key={m.id}
                className={`p-5 rounded-3xl border transition-all flex flex-col justify-between gap-4 ${
                  isOngoing
                    ? 'bg-rose-500/5 border-rose-500/40 shadow-xs'
                    : 'bg-surface border-outline-variant/40 hover:border-primary/40 shadow-2xs'
                }`}
              >
                <div>
                  {/* Status badge */}
                  <div className="flex items-center justify-between gap-2 mb-3">
                    <span
                      className={`text-[10px] font-bold px-2.5 py-0.5 rounded-full uppercase tracking-wider ${
                        isOngoing
                          ? 'bg-rose-500/15 text-rose-600 dark:text-rose-400 border border-rose-500/30 animate-pulse'
                          : isScheduled
                          ? 'bg-blue-500/10 text-blue-600 dark:text-blue-400 border border-blue-500/30'
                          : isEnded
                          ? 'bg-surface-container text-on-surface-variant'
                          : 'bg-amber-500/10 text-amber-700 dark:text-amber-300'
                      }`}
                    >
                      {getMeetingStatusLabel(m.status, t)}
                    </span>

                    {m.participantCount !== undefined && (
                      <span className="text-xs text-on-surface-variant flex items-center gap-1">
                        <span className="material-symbols-outlined text-[15px]">group</span>
                        <span>{m.participantCount}</span>
                      </span>
                    )}
                  </div>

                  {/* Title */}
                  <h3 className="text-sm font-bold text-on-surface line-clamp-2 leading-snug">{m.title}</h3>

                  {/* Time Info */}
                  <div className="mt-3 flex flex-col gap-1 text-xs text-on-surface-variant">
                    <div className="flex items-center gap-1.5">
                      <span className="material-symbols-outlined text-[16px] text-primary">calendar_today</span>
                      <span>
                        {m.scheduledTime
                          ? new Date(m.scheduledTime).toLocaleString(getDateLocale(i18n.language), {
                              dateStyle: 'medium',
                              timeStyle: 'short',
                            })
                          : t('meeting:list.instant', 'Họp tức thì')}
                      </span>
                    </div>

                    <div className="flex items-center gap-1.5 text-[11px]">
                      <span className="material-symbols-outlined text-[16px]">account_circle</span>
                      <span>{t('meeting:list.createdBy', 'Tạo bởi {{name}}', { name: m.organizerName })}</span>
                    </div>

                    {(() => {
                      // Phiên R4: trạng thái biên bản / AI của job nền
                      const pipeline = getMeetingPipelineLabel(m, t);
                      if (!pipeline) return null;
                      return (
                        <div className={`flex items-center gap-1.5 text-[11px] font-medium ${meetingPipelineToneClass(pipeline.tone)}`}>
                          <span
                            className={`material-symbols-outlined text-[16px] ${
                              pipeline.tone === 'progress' ? 'animate-spin' : ''
                            }`}
                          >
                            {pipeline.tone === 'progress' ? 'progress_activity' : 'auto_awesome'}
                          </span>
                          <span>{pipeline.text}</span>
                        </div>
                      );
                    })()}
                  </div>
                </div>

                {/* Footer Buttons */}
                <div className="pt-3 border-t border-outline-variant/20 flex items-center justify-between gap-2">
                  <button
                    type="button"
                    onClick={() => setSelectedDetailMeetingId(m.id)}
                    className="px-3 py-1.5 rounded-xl bg-surface-container-high hover:bg-surface-container-highest text-on-surface text-xs font-semibold flex items-center gap-1.5 transition-colors motion-press"
                  >
                    <span className="material-symbols-outlined text-[16px]">auto_awesome</span>
                    <span>{t('meeting:list.detailShort', 'Biên bản & AI')}</span>
                  </button>

                  <div className="flex items-center gap-1.5">
                    {(isPM || m.organizerId === currentUser?.id) && (
                      <button
                        type="button"
                        onClick={() => handleDeleteMeeting(m.id, m.title)}
                        title={t('meeting:list.cancelDelete', 'Hủy/Xóa cuộc họp')}
                        className="p-1.5 rounded-xl hover:bg-error/10 text-outline hover:text-error transition-colors"
                      >
                        <span className="material-symbols-outlined text-[18px]">delete</span>
                      </button>
                    )}

                    {(isOngoing || isScheduled) && (
                      <button
                        type="button"
                        onClick={() => openRoom(m)}
                        className={`px-3.5 py-1.5 rounded-xl text-xs font-semibold flex items-center gap-1.5 shadow-xs transition-colors motion-press ${
                          isOngoing
                            ? 'bg-rose-600 hover:bg-rose-700 text-white'
                            : 'bg-primary hover:bg-primary/90 text-on-primary'
                        }`}
                      >
                        <span className="material-symbols-outlined text-[16px]">video_call</span>
                        <span>
                          {isOngoing
                            ? t('meeting:list.enterNow', 'Vào phòng ngay')
                            : isPM || m.organizerId === currentUser?.id
                              ? t('meeting:list.openRoom', 'Mở phòng')
                              : t('meeting:list.joinRoom', 'Tham gia phòng')}
                        </span>
                      </button>
                    )}
                  </div>
                </div>
              </div>
            );
          })}
        </div>
      )}

      {/* Modals */}
      <CreateMeetingModal
        isOpen={isCreateModalOpen}
        workspaceId={workspaceId}
        projectId={projectId}
        onClose={() => setIsCreateModalOpen(false)}
        onMeetingCreated={(_newMeeting) => {
          fetchMeetings();
          setActiveFilter('SCHEDULED');
          setSuccessMessage(
            uiKey(
              'meeting:create.successScheduled',
              'Đã lên lịch cuộc họp thành công! Lời mời đã được gửi đến các thành viên.'
            )
          );
        }}
      />

      <MeetingRoomModal
        isOpen={!!activeRoomMeeting}
        meeting={activeRoomMeeting}
        joinInfo={activeJoinInfo}
        currentUserName={currentUser?.fullName || 'TnTask Member'}
        currentUserEmail={currentUser?.email}
        isOrganizerOrPM={activeRoomMeeting?.organizerId === currentUser?.id || isPM}
        onClose={() => {
          setActiveRoomMeeting(null);
          setActiveJoinInfo(null);
        }}
        onMeetingEnded={() => {
          fetchMeetings();
        }}
      />

      {selectedDetailMeetingId && (
        <MeetingDetailModal
          isOpen={true}
          meetingId={selectedDetailMeetingId}
          canManageInvitees={isPM}
          onClose={() => setSelectedDetailMeetingId(null)}
          onJoinRoom={(detail) => {
            openRoom(detail);
          }}
          onMeetingUpdated={() => {
            fetchMeetings();
          }}
        />
      )}

      {/* Confirmation Dialog */}
      <ConfirmDialog />
    </div>
  );
};
