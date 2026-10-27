import React, { useState, useEffect } from 'react';
import { projectApi } from '@/features/project/api/projectApi';
import { ProjectSummary, ProjectDetail } from '@/features/project/types';
import { meetingApi } from '../api/meetingApi';
import { MeetingItem } from '../types/meeting.types';

interface CreateMeetingModalProps {
  isOpen: boolean;
  workspaceId: string;
  projectId?: string;
  onClose: () => void;
  onMeetingCreated: (meeting: MeetingItem) => void;
}

export const CreateMeetingModal: React.FC<CreateMeetingModalProps> = ({
  isOpen,
  workspaceId,
  projectId: preSelectedProjectId,
  onClose,
  onMeetingCreated,
}) => {

  const [projects, setProjects] = useState<ProjectSummary[]>([]);
  const [selectedProjectId, setSelectedProjectId] = useState<string>(preSelectedProjectId || '');
  const [projectDetail, setProjectDetail] = useState<ProjectDetail | null>(null);

  const [title, setTitle] = useState('');
  const [scheduledDateTime, setScheduledDateTime] = useState('');
  const [selectedUserIds, setSelectedUserIds] = useState<string[]>([]);
  const [customRoomName, setCustomRoomName] = useState('');

  const [isLoadingProjects, setIsLoadingProjects] = useState(false);
  const [isLoadingMembers, setIsLoadingMembers] = useState(false);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  // Khởi tạo thời gian họp mặc định: hiện tại + 15 phút
  useEffect(() => {
    if (isOpen) {
      const defaultDate = new Date(Date.now() + 15 * 60 * 1000);
      // Format to YYYY-MM-DDTHH:mm for datetime-local input
      const localIso = new Date(defaultDate.getTime() - defaultDate.getTimezoneOffset() * 60000)
        .toISOString()
        .slice(0, 16);
      setScheduledDateTime(localIso);
      setTitle('');
      setCustomRoomName('');
      setError(null);
    }
  }, [isOpen]);

  // Load danh sách Project trong Workspace
  useEffect(() => {
    if (!isOpen || !workspaceId) return;

    setIsLoadingProjects(true);
    projectApi
      .getWorkspaceProjects(workspaceId, 'ACTIVE')
      .then((data) => {
        setProjects(data);
        if (preSelectedProjectId) {
          setSelectedProjectId(preSelectedProjectId);
        } else if (data.length > 0 && !selectedProjectId) {
          setSelectedProjectId(data[0].id);
        }
      })
      .catch((err) => {
        setError(err?.message || 'Không thể tải danh sách dự án');
      })
      .finally(() => {
        setIsLoadingProjects(false);
      });
  }, [isOpen, workspaceId, preSelectedProjectId]);

  // Load thông tin chi tiết Project để lấy danh sách thành viên
  useEffect(() => {
    if (!selectedProjectId) {
      setProjectDetail(null);
      return;
    }

    setIsLoadingMembers(true);
    projectApi
      .getProjectDetail(selectedProjectId)
      .then((data) => {
        setProjectDetail(data);
        // Mặc định chọn tất cả thành viên trong dự án
        setSelectedUserIds(data.members.map((m) => m.userId));
      })
      .catch((err) => {
        console.warn('Lỗi tải thành viên dự án:', err);
      })
      .finally(() => {
        setIsLoadingMembers(false);
      });
  }, [selectedProjectId]);

  if (!isOpen) return null;

  const toggleUserSelection = (userId: string) => {
    setSelectedUserIds((prev) =>
      prev.includes(userId) ? prev.filter((id) => id !== userId) : [...prev, userId]
    );
  };

  const handleSelectAllMembers = () => {
    if (!projectDetail) return;
    if (selectedUserIds.length === projectDetail.members.length) {
      setSelectedUserIds([]);
    } else {
      setSelectedUserIds(projectDetail.members.map((m) => m.userId));
    }
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!title.trim()) {
      setError('Vui lòng nhập tiêu đề cuộc họp');
      return;
    }
    if (!selectedProjectId) {
      setError('Vui lòng chọn dự án cho cuộc họp');
      return;
    }
    if (!scheduledDateTime) {
      setError('Vui lòng chọn thời gian bắt đầu cuộc họp');
      return;
    }

    try {
      setIsSubmitting(true);
      setError(null);

      const scheduledTimeIso = new Date(scheduledDateTime).toISOString();
      const newMeeting = await meetingApi.createMeeting(selectedProjectId, {
        title: title.trim(),
        scheduledTime: scheduledTimeIso,
        invitedUserIds: selectedUserIds,
        customRoomName: customRoomName.trim() || undefined,
      });

      onMeetingCreated(newMeeting);
      onClose();
    } catch (err: any) {
      setError(err?.response?.data?.message || err?.message || 'Không thể tạo cuộc họp');
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/60 backdrop-blur-xs p-4 animate-fade-in overflow-y-auto">
      <div className="relative w-full max-w-xl bg-surface border border-outline-variant/40 rounded-3xl shadow-2xl p-6 sm:p-7 flex flex-col gap-5 my-8">
        {/* Header */}
        <div className="flex items-center justify-between pb-3 border-b border-outline-variant/30">
          <div className="flex items-center gap-3">
            <div className="w-10 h-10 rounded-2xl bg-primary/10 text-primary flex items-center justify-center">
              <span className="material-symbols-outlined text-[24px]">video_call</span>
            </div>
            <div>
              <h2 className="text-base font-bold text-on-surface">Lên lịch cuộc họp mới</h2>
              <p className="text-xs text-on-surface-variant">Tạo phòng họp trực tuyến và gửi lời mời đến thành viên</p>
            </div>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="p-1.5 rounded-full hover:bg-surface-container-high text-on-surface-variant hover:text-on-surface transition-colors"
          >
            <span className="material-symbols-outlined text-[20px]">close</span>
          </button>
        </div>

        {error && (
          <div className="p-3.5 rounded-2xl bg-error/10 border border-error/30 text-error text-xs flex items-center gap-2">
            <span className="material-symbols-outlined text-[18px]">error</span>
            <span>{error}</span>
          </div>
        )}

        <form onSubmit={handleSubmit} className="flex flex-col gap-4">
          {/* Select Project */}
          <div className="flex flex-col gap-1.5">
            <label className="text-xs font-semibold text-on-surface">
              Dự án áp dụng <span className="text-error">*</span>
            </label>
            <select
              value={selectedProjectId}
              onChange={(e) => setSelectedProjectId(e.target.value)}
              disabled={isLoadingProjects || !!preSelectedProjectId}
              className="w-full px-3.5 py-2.5 rounded-xl border border-outline-variant bg-surface text-on-surface text-xs font-medium focus:ring-2 focus:ring-primary/40"
            >
              {projects.map((p) => (
                <option key={p.id} value={p.id}>
                  {p.name}
                </option>
              ))}
            </select>
          </div>

          {/* Meeting Title */}
          <div className="flex flex-col gap-1.5">
            <label className="text-xs font-semibold text-on-surface">
              Tiêu đề cuộc họp <span className="text-error">*</span>
            </label>
            <input
              type="text"
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              placeholder="VD: Daily Scrum, Sprint Planning, Họp kỹ thuật kiến trúc..."
              className="w-full px-3.5 py-2.5 rounded-xl border border-outline-variant bg-surface text-on-surface text-xs focus:ring-2 focus:ring-primary/40"
              required
            />
          </div>

          {/* Scheduled Date Time */}
          <div className="flex flex-col gap-1.5">
            <label className="text-xs font-semibold text-on-surface">
              Thời gian bắt đầu <span className="text-error">*</span>
            </label>
            <input
              type="datetime-local"
              value={scheduledDateTime}
              onChange={(e) => setScheduledDateTime(e.target.value)}
              className="w-full px-3.5 py-2.5 rounded-xl border border-outline-variant bg-surface text-on-surface text-xs focus:ring-2 focus:ring-primary/40"
              required
            />
          </div>

          {/* Invited Members Selection */}
          <div className="flex flex-col gap-1.5">
            <div className="flex items-center justify-between">
              <label className="text-xs font-semibold text-on-surface">
                Mời thành viên ({selectedUserIds.length} đã chọn)
              </label>
              {projectDetail && (
                <button
                  type="button"
                  onClick={handleSelectAllMembers}
                  className="text-[11px] text-primary hover:underline font-medium"
                >
                  {selectedUserIds.length === projectDetail.members.length ? 'Bỏ chọn tất cả' : 'Chọn tất cả'}
                </button>
              )}
            </div>

            {isLoadingMembers ? (
              <p className="text-xs text-on-surface-variant italic py-2">Đang tải danh sách thành viên...</p>
            ) : projectDetail && projectDetail.members.length > 0 ? (
              <div className="max-h-40 overflow-y-auto border border-outline-variant/30 rounded-2xl p-2 bg-surface-container-lowest grid grid-cols-1 sm:grid-cols-2 gap-2">
                {projectDetail.members.map((m) => {
                  const isSelected = selectedUserIds.includes(m.userId);
                  return (
                    <div
                      key={m.userId}
                      onClick={() => toggleUserSelection(m.userId)}
                      className={`p-2 rounded-xl border flex items-center gap-2.5 cursor-pointer transition-all ${
                        isSelected
                          ? 'border-primary/50 bg-primary/10 text-on-surface'
                          : 'border-outline-variant/30 bg-surface hover:bg-surface-container text-on-surface-variant'
                      }`}
                    >
                      <input
                        type="checkbox"
                        checked={isSelected}
                        onChange={() => {}} // handled by parent onClick
                        className="rounded text-primary focus:ring-primary pointer-events-none"
                      />
                      <div className="w-6 h-6 rounded-full bg-primary/20 text-primary text-[10px] font-bold flex items-center justify-center shrink-0">
                        {m.avatarUrl ? (
                          <img src={m.avatarUrl} alt={m.fullName} className="w-full h-full rounded-full object-cover" />
                        ) : (
                          m.fullName.charAt(0).toUpperCase()
                        )}
                      </div>
                      <span className="text-xs truncate font-medium">{m.fullName}</span>
                    </div>
                  );
                })}
              </div>
            ) : (
              <p className="text-xs text-on-surface-variant italic py-1">Dự án chưa có thành viên nào khác.</p>
            )}
          </div>

          {/* Action Buttons */}
          <div className="flex items-center justify-end gap-3 pt-4 border-t border-outline-variant/30 mt-2">
            <button
              type="button"
              onClick={onClose}
              disabled={isSubmitting}
              className="px-4 py-2 rounded-xl border border-outline-variant hover:bg-surface-container text-on-surface text-xs font-semibold transition-colors"
            >
              Hủy
            </button>
            <button
              type="submit"
              disabled={isSubmitting}
              className="px-5 py-2 rounded-xl bg-primary hover:bg-primary/90 text-on-primary text-xs font-semibold shadow-sm transition-colors flex items-center gap-1.5 disabled:opacity-50 motion-press"
            >
              <span className="material-symbols-outlined text-[16px]">add_circle</span>
              <span>{isSubmitting ? 'Đang tạo...' : 'Tạo cuộc họp'}</span>
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};
