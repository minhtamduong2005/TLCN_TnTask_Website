import React, { useState, useEffect } from 'react';
import { useTranslation } from 'react-i18next';
import { getMeetingPipelineLabel, getMeetingStatusLabel, meetingPipelineToneClass } from '@/shared/utils/meetingLabel';
import { getDateLocale } from '@/shared/utils/dateLocale';
import { projectApi } from '@/features/project/api/projectApi';
import { ProjectSummary } from '@/features/project/types';
import { authApi } from '@/features/auth/api/authApi';
import { meetingApi } from '../api/meetingApi';
import { MeetingItem, MeetingJoinInfo } from '../types/meeting.types';
import { CreateMeetingModal } from './CreateMeetingModal';
import { MeetingRoomModal } from './MeetingRoomModal';
import { MeetingDetailModal } from './MeetingDetailModal';
import { UiMessage, extractErrorText, formatUiMessage, uiError, uiKey } from '@/shared/utils/uiMessage';
import { useConfirmDialog } from '@/shared/components/ConfirmModal';

interface WorkspaceMeetingHubProps {
  workspaceId: string;
  currentUserId?: string;
  onSelectProject?: (projectId: string) => void;
}

export const WorkspaceMeetingHub: React.FC<WorkspaceMeetingHubProps> = ({
  workspaceId,
  currentUserId,
  onSelectProject,
}) => {
  const currentUser = authApi.getStoredUser();
  const userId = currentUserId || currentUser?.id;

  const [meetings, setMeetings] = useState<MeetingItem[]>([]);
  const [projects, setProjects] = useState<ProjectSummary[]>([]);
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState<UiMessage | null>(null);

  // Filters & Tabs
  const [activeTab, setActiveTab] = useState<'upcoming' | 'ongoing' | 'past'>('upcoming');
  const [selectedProjectId, setSelectedProjectId] = useState<string>('ALL');
  const [searchQuery, setSearchQuery] = useState('');

  // Modals state
  const [isCreateModalOpen, setIsCreateModalOpen] = useState(false);
  const { t, i18n } = useTranslation(['meeting', 'common']);
  const { confirm, ConfirmDialog } = useConfirmDialog();
  const [activeRoomMeeting, setActiveRoomMeeting] = useState<MeetingItem | null>(null);
  const [activeJoinInfo, setActiveJoinInfo] = useState<MeetingJoinInfo | null>(null);
  const [selectedDetailMeetingId, setSelectedDetailMeetingId] = useState<string | null>(null);
  const [successMessage, setSuccessMessage] = useState<UiMessage | null>(null);

  const fetchWorkspaceData = async () => {
    if (!workspaceId) return;
    try {
      setIsLoading(true);
      setError(null);

      const [meetingList, projectList] = await Promise.all([
        meetingApi.getWorkspaceMeetings(workspaceId),
        projectApi.getWorkspaceProjects(workspaceId, 'ACTIVE'),
      ]);

      setMeetings(meetingList);
      setProjects(projectList);
    } catch (err) {
      setError(uiError(err, 'meeting:list.errors.load', 'Không thể tải danh sách cuộc họp'));
    } finally {
      setIsLoading(false);
    }
  };

  useEffect(() => {
    fetchWorkspaceData();
  // eslint-disable-next-line react-hooks/exhaustive-deps -- hàm nạp tạo lại mỗi lần render; chỉ chạy lại khi các giá trị trong mảng đổi
  }, [workspaceId]);

  // Lọc cuộc họp theo tab, project và từ khóa tìm kiếm
  const filteredMeetings = meetings.filter((m) => {
    // 1. Filter theo tab
    if (activeTab === 'ongoing') {
      if (m.status !== 'ONGOING') return false;
    } else if (activeTab === 'upcoming') {
      if (m.status !== 'SCHEDULED') return false;
    } else if (activeTab === 'past') {
      if (m.status !== 'ENDED' && m.status !== 'CANCELLED') return false;
    }

    // 2. Filter theo project
    if (selectedProjectId !== 'ALL' && m.projectId !== selectedProjectId) {
      return false;
    }

    // 3. Filter theo từ khóa
    if (searchQuery.trim()) {
      const q = searchQuery.toLowerCase();
      const matchTitle = m.title.toLowerCase().includes(q);
      const matchProject = m.projectName.toLowerCase().includes(q);
      const matchOrganizer = m.organizerName.toLowerCase().includes(q);
      if (!matchTitle && !matchProject && !matchOrganizer) return false;
    }

    return true;
  });

  const ongoingCount = meetings.filter((m) => m.status === 'ONGOING').length;
  const upcomingCount = meetings.filter((m) => m.status === 'SCHEDULED').length;

  const handleJoinMeeting = async (meeting: MeetingItem) => {
    try {
      const joinInfo = await meetingApi.joinMeeting(meeting.id);
      setActiveJoinInfo(joinInfo);
      setActiveRoomMeeting(meeting);
      fetchWorkspaceData();
    } catch (err) {
      alert(extractErrorText(err) ?? t('meeting:room.joinFailed', 'Không thể tham gia cuộc họp'));
    }
  };

  const handleCancelMeeting = async (meetingId: string) => {
    const ok = await confirm({
      title: t('meeting:confirm.cancelTitle', 'Hủy cuộc họp'),
      description: t('meeting:confirm.cancel', 'Bạn có chắc chắn muốn hủy cuộc họp này không?'),
      type: 'danger',
      confirmLabel: t('meeting:actions.cancelMeeting', 'Hủy cuộc họp'),
    });
    if (!ok) return;
    try {
      await meetingApi.cancelMeeting(meetingId);
      fetchWorkspaceData();
    } catch (err) {
      alert(extractErrorText(err) ?? t('meeting:list.errors.cancelFailed', 'Không thể hủy cuộc họp'));
    }
  };

  return (
    <div className="flex flex-col gap-6 w-full animate-fade-in pb-12">
      {/* Top Header Card */}
      <div className="p-6 sm:p-7 rounded-3xl bg-surface border border-outline-variant/40 shadow-xs flex flex-col md:flex-row md:items-center justify-between gap-5">
        <div className="flex items-start gap-4">
          <div className="w-13 h-13 rounded-2xl bg-gradient-to-tr from-primary/20 to-indigo-500/20 text-primary flex items-center justify-center shrink-0 border border-primary/20 shadow-xs">
            <span className="material-symbols-outlined text-[32px]">video_chat</span>
          </div>
          <div>
            <div className="flex items-center gap-2.5">
              <h1 className="text-xl sm:text-2xl font-bold tracking-tight text-on-surface">
                {t('meeting:list.hubTitle', 'Quản lý Cuộc họp & Biên bản AI')}
              </h1>
              {ongoingCount > 0 && (
                <span className="inline-flex items-center gap-1.5 px-2.5 py-0.5 rounded-full text-[11px] font-bold bg-rose-500/10 text-rose-600 dark:text-rose-400 border border-rose-500/30">
                  <span className="w-2 h-2 rounded-full bg-rose-500 animate-pulse" />
                  <span>{t('meeting:list.ongoingCount', '{{count}} phòng đang họp', { count: ongoingCount })}</span>
                </span>
              )}
            </div>
            <p className="text-xs sm:text-sm text-on-surface-variant mt-1 leading-relaxed">
              {t(
                'meeting:list.hubSubtitle',
                'Họp trực tuyến nhúng JaaS/Jitsi Meet, kết nối Audio/Video và tự động trích xuất biên bản công việc với Trợ lý AI.'
              )}
            </p>
          </div>
        </div>

        <button
          type="button"
          onClick={() => setIsCreateModalOpen(true)}
          className="px-5 py-2.5 rounded-2xl bg-primary hover:bg-primary/90 text-on-primary text-xs font-semibold shadow-sm transition-all flex items-center gap-2 shrink-0 self-start md:self-auto motion-press"
        >
          <span className="material-symbols-outlined text-[18px]">add</span>
          <span>{t('meeting:list.scheduleNew', 'Lên lịch cuộc họp mới')}</span>
        </button>
      </div>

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

      {error && (
        <div className="p-4 rounded-2xl bg-error/10 border border-error/30 text-error text-xs flex items-center gap-2">
          <span className="material-symbols-outlined text-[18px]">error</span>
          <span>{formatUiMessage(t, error)}</span>
        </div>
      )}

      {/* Filter and Tab Navigation Bar */}
      <div className="flex flex-col sm:flex-row items-stretch sm:items-center justify-between gap-3 p-3 rounded-2xl bg-surface-container-low border border-outline-variant/30">
        {/* Tabs */}
        <div className="flex items-center gap-1.5 overflow-x-auto">
          <button
            type="button"
            onClick={() => setActiveTab('upcoming')}
            className={`px-3.5 py-1.5 rounded-xl text-xs font-semibold transition-all flex items-center gap-1.5 shrink-0 ${activeTab === 'upcoming'
                ? 'bg-surface text-primary shadow-xs border border-outline-variant/30'
                : 'text-on-surface-variant hover:text-on-surface'
              }`}
          >
            <span className="material-symbols-outlined text-[16px]">event</span>
            <span>{t('meeting:list.tabUpcoming', 'Sắp tới')}</span>
            <span className="px-1.5 py-0.2 rounded-full text-[10px] bg-surface-container-high text-on-surface-variant font-bold">
              {upcomingCount}
            </span>
          </button>

          <button
            type="button"
            onClick={() => setActiveTab('ongoing')}
            className={`px-3.5 py-1.5 rounded-xl text-xs font-semibold transition-all flex items-center gap-1.5 shrink-0 ${activeTab === 'ongoing'
                ? 'bg-surface text-rose-600 dark:text-rose-400 shadow-xs border border-outline-variant/30'
                : 'text-on-surface-variant hover:text-on-surface'
              }`}
          >
            <span className="material-symbols-outlined text-[16px] text-rose-500">sensors</span>
            <span>{t('meeting:list.tabOngoing', 'Đang diễn ra')}</span>
            {ongoingCount > 0 && (
              <span className="px-1.5 py-0.2 rounded-full text-[10px] bg-rose-500/20 text-rose-600 font-bold">
                {ongoingCount}
              </span>
            )}
          </button>

          <button
            type="button"
            onClick={() => setActiveTab('past')}
            className={`px-3.5 py-1.5 rounded-xl text-xs font-semibold transition-all flex items-center gap-1.5 shrink-0 ${activeTab === 'past'
                ? 'bg-surface text-primary shadow-xs border border-outline-variant/30'
                : 'text-on-surface-variant hover:text-on-surface'
              }`}
          >
            <span className="material-symbols-outlined text-[16px]">history</span>
            <span>{t('meeting:list.tabHistory', 'Lịch sử & Biên bản')}</span>

          </button>
        </div>

        {/* Filters: Search & Project */}
        <div className="flex items-center gap-2">
          {/* Project Dropdown */}
          <select
            value={selectedProjectId}
            onChange={(e) => setSelectedProjectId(e.target.value)}
            className="px-3 py-1.5 rounded-xl border border-outline-variant bg-surface text-on-surface text-xs font-medium focus:ring-2 focus:ring-primary/40 shrink-0"
          >
            <option value="ALL">{t('meeting:list.allProjects', 'Tất cả dự án')}</option>
            {projects.map((p) => (
              <option key={p.id} value={p.id}>
                {p.name}
              </option>
            ))}
          </select>

          {/* Search Input */}
          <div className="relative flex-1 sm:w-56">
            <span className="material-symbols-outlined text-[16px] text-outline absolute left-3 top-1/2 -translate-y-1/2 pointer-events-none">
              search
            </span>
            <input
              type="text"
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              placeholder={t('meeting:list.searchHub', 'Tìm kiếm cuộc họp...')}
              className="w-full pl-8 pr-3 py-1.5 rounded-xl border border-outline-variant bg-surface text-on-surface text-xs focus:ring-2 focus:ring-primary/40"
            />
          </div>
        </div>
      </div>

      {/* Meetings Grid / List */}
      {isLoading ? (
        <div className="py-20 flex flex-col items-center justify-center gap-3 text-on-surface-variant">
          <span className="material-symbols-outlined text-[40px] animate-spin text-primary">progress_activity</span>
          <p className="text-xs font-medium">{t('meeting:list.loading', 'Đang tải danh sách cuộc họp...')}</p>
        </div>
      ) : filteredMeetings.length === 0 ? (
        <div className="py-20 px-4 rounded-3xl border border-dashed border-outline-variant/50 flex flex-col items-center justify-center text-center gap-3 bg-surface/50">
          <div className="w-16 h-16 rounded-full bg-surface-container flex items-center justify-center text-outline">
            <span className="material-symbols-outlined text-[36px]">event_busy</span>
          </div>
          <div>
            <h3 className="text-sm font-bold text-on-surface">{t('meeting:list.empty', 'Không có cuộc họp nào')}</h3>
            <p className="text-xs text-on-surface-variant mt-1 max-w-sm">
              {activeTab === 'ongoing'
                ? t('meeting:list.emptyOngoing', 'Hiện tại không có phòng họp nào đang diễn ra.')
                : activeTab === 'upcoming'
                  ? t('meeting:list.emptyUpcoming', 'Bạn chưa có cuộc họp nào được lên lịch sắp tới.')
                  : t('meeting:list.emptyHistory', 'Chưa có lịch sử cuộc họp đã kết thúc.')}
            </p>
          </div>
          {activeTab !== 'past' && (
            <button
              type="button"
              onClick={() => setIsCreateModalOpen(true)}
              className="mt-2 px-4 py-2 rounded-xl bg-primary text-on-primary text-xs font-semibold shadow-xs motion-press flex items-center gap-1.5"
            >
              <span className="material-symbols-outlined text-[16px]">add</span>
              <span>{t('meeting:list.scheduleNow', 'Lên lịch cuộc họp ngay')}</span>
            </button>
          )}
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
                className={`p-5 rounded-3xl border transition-all flex flex-col justify-between gap-4 ${isOngoing
                    ? 'bg-rose-500/5 border-rose-500/40 shadow-xs'
                    : 'bg-surface border-outline-variant/40 hover:border-primary/40 shadow-2xs'
                  }`}
              >
                <div>
                  {/* Top Badges */}
                  <div className="flex items-center justify-between gap-2 mb-3">
                    <span
                      onClick={() => onSelectProject?.(m.projectId)}
                      className={`text-[11px] font-semibold text-primary px-2.5 py-0.5 rounded-full bg-primary/10 border border-primary/20 truncate max-w-[150px] ${onSelectProject ? 'cursor-pointer hover:bg-primary/20 transition-colors' : ''
                        }`}
                    >
                      {m.projectName}
                    </span>

                    <span
                      className={`text-[10px] font-bold px-2.5 py-0.5 rounded-full uppercase tracking-wider ${isOngoing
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
                  </div>

                  {/* Title */}
                  <h3 className="text-sm font-bold text-on-surface line-clamp-2 leading-snug">{m.title}</h3>

                  {/* Info details */}
                  <div className="flex flex-col gap-1.5 mt-3 text-xs text-on-surface-variant">
                    <div className="flex items-center gap-2">
                      <span className="material-symbols-outlined text-[16px] text-outline">schedule</span>
                      <span>{new Date(m.scheduledTime).toLocaleString(getDateLocale(i18n.language))}</span>
                    </div>

                    <div className="flex items-center gap-2">
                      <span className="material-symbols-outlined text-[16px] text-outline">person</span>
                      <span>
                        {t('meeting:list.organizer', 'Người tạo:')}{' '}
                        <span className="font-medium text-on-surface">{m.organizerName}</span>
                      </span>
                    </div>

                    {(() => {
                      // Phiên R4: trạng thái biên bản / AI (dữ liệu cũ không có transcriptStatus thì giữ nhãn cũ)
                      const pipeline = getMeetingPipelineLabel(m, t);
                      if (!pipeline && !m.hasTranscript) return null;
                      return (
                        <div
                          className={`flex items-center gap-2 font-medium ${
                            pipeline ? meetingPipelineToneClass(pipeline.tone) : 'text-emerald-600 dark:text-emerald-400'
                          }`}
                        >
                          <span
                            className={`material-symbols-outlined text-[16px] ${
                              pipeline?.tone === 'progress' ? 'animate-spin' : ''
                            }`}
                          >
                            {pipeline?.tone === 'progress' ? 'progress_activity' : 'auto_awesome'}
                          </span>
                          <span>{pipeline ? pipeline.text : t('meeting:list.hasTranscript', 'Đã có biên bản thoại (Transcript)')}</span>
                        </div>
                      );
                    })()}
                  </div>
                </div>

                {/* Bottom Actions */}
                <div className="flex items-center justify-between pt-3 border-t border-outline-variant/20 gap-2">
                  <button
                    type="button"
                    onClick={() => setSelectedDetailMeetingId(m.id)}
                    className="text-xs font-semibold text-primary hover:underline flex items-center gap-1"
                  >
                    <span>{t('meeting:list.detail', 'Chi tiết & Biên bản')}</span>
                    <span className="material-symbols-outlined text-[14px]">arrow_forward</span>
                  </button>

                  <div className="flex items-center gap-1.5">
                    {/* Cancel for scheduled */}
                    {isScheduled && m.organizerId === currentUser?.id && (
                      <button
                        type="button"
                        onClick={() => handleCancelMeeting(m.id)}
                        title={t('meeting:list.cancel', 'Hủy cuộc họp')}
                        className="p-1.5 rounded-xl hover:bg-error/10 text-outline hover:text-error transition-colors"
                      >
                        <span className="material-symbols-outlined text-[18px]">delete</span>
                      </button>
                    )}

                    {/* Join Button */}
                    {(isOngoing || isScheduled) && (
                      <button
                        type="button"
                        onClick={() => handleJoinMeeting(m)}
                        className={`px-3.5 py-1.5 rounded-xl text-xs font-semibold flex items-center gap-1.5 shadow-xs transition-colors motion-press ${isOngoing
                            ? 'bg-rose-600 hover:bg-rose-700 text-white'
                            : 'bg-primary hover:bg-primary/90 text-on-primary'
                          }`}
                      >
                        <span className="material-symbols-outlined text-[16px]">video_call</span>
                        <span>
                          {isOngoing
                            ? t('meeting:list.enterNow', 'Vào phòng ngay')
                            : m.organizerId === userId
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
        onClose={() => setIsCreateModalOpen(false)}
        onMeetingCreated={(_newMeeting) => {
          fetchWorkspaceData();
          setActiveTab('upcoming');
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
        isOrganizerOrPM={activeRoomMeeting?.organizerId === userId}
        onClose={() => {
          setActiveRoomMeeting(null);
          setActiveJoinInfo(null);
        }}
        onMeetingEnded={() => {
          fetchWorkspaceData();
        }}
      />

      {selectedDetailMeetingId && (
        <MeetingDetailModal
          isOpen={true}
          meetingId={selectedDetailMeetingId}
          onClose={() => setSelectedDetailMeetingId(null)}
          onJoinRoom={(detail) => {
            handleJoinMeeting(detail);
          }}
          onMeetingUpdated={() => {
            fetchWorkspaceData();
          }}
        />
      )}

      <ConfirmDialog />
    </div>
  );
};
