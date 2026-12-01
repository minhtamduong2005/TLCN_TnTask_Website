import React, { useEffect, useState, useMemo } from 'react';
import { useTranslation } from 'react-i18next';
import { taskApi } from '../api/taskApi';
import { sprintApi } from '@/features/sprint/api/sprintApi';
import { SprintSummary } from '@/features/sprint/types';
import {
  TaskItem,
  TaskPriority,
  TaskStatus,
  isTaskOverdue,
} from '../types';
import { useTaskWebSocket } from '../hooks/useTaskWebSocket';
import { applyTaskEvent, TaskListFilters } from '../utils/taskEventReducer';
import { CreateTaskModal } from './CreateTaskModal';
import { TaskDetailModal } from './TaskDetailModal';
import { AssigneeFilterDropdown } from './AssigneeFilterDropdown';
import { meetingApi } from '@/features/meeting/api/meetingApi';
import { MeetingItem, MeetingJoinInfo } from '@/features/meeting/types/meeting.types';
import { MeetingDetailModal } from '@/features/meeting/components/MeetingDetailModal';
import { MeetingRoomModal } from '@/features/meeting/components/MeetingRoomModal';
import { getMeetingStatusLabel } from '@/shared/utils/meetingLabel';
import { getDateLocale } from '@/shared/utils/dateLocale';
import { authApi } from '@/features/auth/api/authApi';
import { useSubscription } from '@/shared/hooks/useWebSocket';
import { extractErrorText } from '@/shared/utils/uiMessage';

export interface ProjectMember {
  id: string;
  userId?: string;
  fullName: string;
  email: string;
  avatarUrl?: string | null;
  role: string;
}

interface TaskCalendarViewProps {
  projectId: string;
  isPM: boolean;
  isArchived: boolean;
  members: ProjectMember[];
  currentUserId?: string;
}

type CalendarViewMode = 'month' | 'week';

interface CalendarDay {
  date: Date;
  dateKey: string; // YYYY-MM-DD
  dayNumber: number;
  isCurrentMonth: boolean;
  isToday: boolean;
  isPast: boolean;
}

const formatDateKey = (d: Date): string => {
  const y = d.getFullYear();
  const m = String(d.getMonth() + 1).padStart(2, '0');
  const day = String(d.getDate()).padStart(2, '0');
  return `${y}-${m}-${day}`;
};

export const TaskCalendarView: React.FC<TaskCalendarViewProps> = ({
  projectId,
  isPM,
  isArchived,
  members,
  currentUserId,
}) => {
  const { t, i18n } = useTranslation(['task', 'common', 'sprint', 'meeting']);
  const isEn = i18n.language.startsWith('en');
  const currentUser = authApi.getStoredUser();

  // Calendar navigation state
  const [anchorDate, setAnchorDate] = useState<Date>(new Date());
  const [viewMode, setViewMode] = useState<CalendarViewMode>('month');

  // Tasks, Sprints, and Meetings
  const [tasks, setTasks] = useState<TaskItem[]>([]);
  const [sprints, setSprints] = useState<SprintSummary[]>([]);
  const [meetings, setMeetings] = useState<MeetingItem[]>([]);
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  // Filters
  const [displayFilter, setDisplayFilter] = useState<'ALL' | 'TASKS' | 'MEETINGS'>('ALL');
  const [selectedSprintFilter, setSelectedSprintFilter] = useState<string>('ALL');
  const [selectedStatus, setSelectedStatus] = useState<TaskStatus | ''>('');
  const [selectedPriority, setSelectedPriority] = useState<TaskPriority | ''>('');
  const [selectedAssigneeId, setSelectedAssigneeId] = useState<string>('');
  const [searchQuery, setSearchQuery] = useState('');

  // Modals & Panels
  const [selectedTaskId, setSelectedTaskId] = useState<string | null>(null);
  const [createTaskDate, setCreateTaskDate] = useState<string | null>(null); // Pre-filled deadline
  const [dayTasksModalDate, setDayTasksModalDate] = useState<string | null>(null);
  const [showUndatedPanel, setShowUndatedPanel] = useState(false);

  // Meeting Modals
  const [selectedMeetingId, setSelectedMeetingId] = useState<string | null>(null);
  const [activeRoomMeeting, setActiveRoomMeeting] = useState<MeetingItem | null>(null);
  const [activeJoinInfo, setActiveJoinInfo] = useState<MeetingJoinInfo | null>(null);

  const fetchCalendarData = async () => {
    setIsLoading(true);
    setError(null);
    try {
      const [sprintList, taskList, meetingList] = await Promise.all([
        sprintApi.getProjectSprints(projectId),
        taskApi.getProjectTasks(projectId, {
          sprintId:
            selectedSprintFilter !== 'ALL' && selectedSprintFilter !== 'BACKLOG'
              ? selectedSprintFilter
              : undefined,
          isBacklog: selectedSprintFilter === 'BACKLOG' ? true : undefined,
          status: selectedStatus || undefined,
          priority: selectedPriority || undefined,
          assigneeId: selectedAssigneeId || undefined,
          search: searchQuery.trim() || undefined,
        }),
        meetingApi.getProjectMeetings(projectId).catch(() => []),
      ]);
      setSprints(sprintList);
      setTasks(taskList);
      setMeetings(meetingList);
    } catch (err) {
      setError(
        extractErrorText(err) ??
          t('common:errorOccurred', 'Không thể tải dữ liệu lịch công việc')
      );
    } finally {
      setIsLoading(false);
    }
  };

  useEffect(() => {
    if (projectId) {
      fetchCalendarData();
    }
  // eslint-disable-next-line react-hooks/exhaustive-deps -- hàm nạp tạo lại mỗi lần render; chỉ chạy lại khi các giá trị trong mảng đổi
  }, [projectId, selectedSprintFilter, selectedStatus, selectedPriority, selectedAssigneeId, searchQuery]);

  // Subscribe to project meeting topic for real-time calendar updates
  useSubscription(projectId ? `/topic/project/${projectId}/meetings` : null, () => {
    meetingApi.getProjectMeetings(projectId).then(setMeetings).catch(() => {});
  });

  const openRoom = async (meeting: MeetingItem) => {
    try {
      const joinInfo = await meetingApi.joinMeeting(meeting.id);
      setActiveJoinInfo(joinInfo);
      setActiveRoomMeeting(meeting);
      fetchCalendarData();
    } catch (err) {
      alert(extractErrorText(err) ?? t('meeting:room.joinFailed', 'Không thể tham gia cuộc họp'));
    }
  };

  // Real-time synchronization via WebSocket
  useTaskWebSocket(projectId, (event) => {
    if (!event || event.projectId !== projectId) return;

    const filters: TaskListFilters = {
      sprint: selectedSprintFilter,
      status: selectedStatus || undefined,
      priority: selectedPriority || undefined,
      assigneeId: selectedAssigneeId || undefined,
      search: searchQuery,
    };

    if (applyTaskEvent([], event, filters) === null) {
      fetchCalendarData();
    } else {
      setTasks((prev) => applyTaskEvent(prev, event, filters) ?? prev);
    }
  });

  // Format meeting time (e.g. 09:30)
  const formatMeetingTime = (isoString: string) => {
    try {
      const d = new Date(isoString);
      return d.toLocaleTimeString(getDateLocale(i18n.language), {
        hour: '2-digit',
        minute: '2-digit',
      });
    } catch {
      return '';
    }
  };

  // Group meetings by dateKey
  const meetingsByDate = useMemo(() => {
    const map = new Map<string, MeetingItem[]>();
    meetings.forEach((m) => {
      if (m.status === 'CANCELLED') return;
      if (searchQuery.trim() && !m.title.toLowerCase().includes(searchQuery.toLowerCase())) {
        return;
      }
      const d = new Date(m.scheduledTime);
      const key = formatDateKey(d);
      const existing = map.get(key) || [];
      existing.push(m);
      map.set(key, existing);
    });
    map.forEach((list) => {
      list.sort((a, b) => new Date(a.scheduledTime).getTime() - new Date(b.scheduledTime).getTime());
    });
    return map;
  }, [meetings, searchQuery]);

  // Today key
  const todayKey = useMemo(() => formatDateKey(new Date()), []);

  // Map tasks by deadline dateKey
  const { tasksByDate, undatedTasks } = useMemo(() => {
    const map = new Map<string, TaskItem[]>();
    const undated: TaskItem[] = [];

    tasks.forEach((task) => {
      if (task.deadline) {
        // deadline format from API: "YYYY-MM-DD"
        const key = task.deadline.slice(0, 10);
        const existing = map.get(key) || [];
        existing.push(task);
        map.set(key, existing);
      } else {
        undated.push(task);
      }
    });

    return { tasksByDate: map, undatedTasks: undated };
  }, [tasks]);

  // Generate Month Days
  const monthDays = useMemo<CalendarDay[]>(() => {
    const year = anchorDate.getFullYear();
    const month = anchorDate.getMonth();

    const firstDay = new Date(year, month, 1);
    // 0 = Sun, 1 = Mon, ..., 6 = Sat -> Mon-based: (getDay() + 6) % 7
    const startDayIndex = (firstDay.getDay() + 6) % 7;
    const daysInMonth = new Date(year, month + 1, 0).getDate();
    const daysInPrevMonth = new Date(year, month, 0).getDate();

    const result: CalendarDay[] = [];

    // Prev month days
    for (let i = startDayIndex - 1; i >= 0; i--) {
      const d = new Date(year, month - 1, daysInPrevMonth - i);
      const key = formatDateKey(d);
      result.push({
        date: d,
        dateKey: key,
        dayNumber: d.getDate(),
        isCurrentMonth: false,
        isToday: key === todayKey,
        isPast: key < todayKey,
      });
    }

    // Current month days
    for (let day = 1; day <= daysInMonth; day++) {
      const d = new Date(year, month, day);
      const key = formatDateKey(d);
      result.push({
        date: d,
        dateKey: key,
        dayNumber: day,
        isCurrentMonth: true,
        isToday: key === todayKey,
        isPast: key < todayKey,
      });
    }

    // Next month days to fill grid (multiple of 7: 35 or 42)
    const totalCells = result.length <= 35 ? 35 : 42;
    const remaining = totalCells - result.length;
    for (let day = 1; day <= remaining; day++) {
      const d = new Date(year, month + 1, day);
      const key = formatDateKey(d);
      result.push({
        date: d,
        dateKey: key,
        dayNumber: day,
        isCurrentMonth: false,
        isToday: key === todayKey,
        isPast: key < todayKey,
      });
    }

    return result;
  }, [anchorDate, todayKey]);

  // Generate Week Days
  const weekDays = useMemo<CalendarDay[]>(() => {
    const dayOfWeek = (anchorDate.getDay() + 6) % 7;
    const monday = new Date(anchorDate);
    monday.setDate(anchorDate.getDate() - dayOfWeek);

    const result: CalendarDay[] = [];
    for (let i = 0; i < 7; i++) {
      const d = new Date(monday);
      d.setDate(monday.getDate() + i);
      const key = formatDateKey(d);
      result.push({
        date: d,
        dateKey: key,
        dayNumber: d.getDate(),
        isCurrentMonth: d.getMonth() === anchorDate.getMonth(),
        isToday: key === todayKey,
        isPast: key < todayKey,
      });
    }
    return result;
  }, [anchorDate, todayKey]);

  // Navigation handlers
  const handlePrev = () => {
    setAnchorDate((prev) => {
      const next = new Date(prev);
      if (viewMode === 'month') {
        next.setMonth(next.getMonth() - 1);
      } else {
        next.setDate(next.getDate() - 7);
      }
      return next;
    });
  };

  const handleNext = () => {
    setAnchorDate((prev) => {
      const next = new Date(prev);
      if (viewMode === 'month') {
        next.setMonth(next.getMonth() + 1);
      } else {
        next.setDate(next.getDate() + 7);
      }
      return next;
    });
  };

  const handleToday = () => {
    setAnchorDate(new Date());
  };

  // Header Title
  const headerTitle = useMemo(() => {
    const year = anchorDate.getFullYear();
    const month = anchorDate.getMonth();

    if (viewMode === 'month') {
      return isEn
        ? new Intl.DateTimeFormat('en-US', { month: 'long', year: 'numeric' }).format(anchorDate)
        : `Tháng ${month + 1}, ${year}`;
    } else {
      // Week range
      const first = weekDays[0];
      const last = weekDays[6];
      if (!first || !last) return '';
      const fDay = first.date.getDate();
      const fMon = first.date.getMonth() + 1;
      const lDay = last.date.getDate();
      const lMon = last.date.getMonth() + 1;
      return isEn
        ? `${first.date.toLocaleString('en-US', { month: 'short' })} ${fDay} - ${last.date.toLocaleString('en-US', { month: 'short' })} ${lDay}, ${year}`
        : `${fDay}/${fMon} - ${lDay}/${lMon}/${year}`;
    }
  }, [anchorDate, viewMode, isEn, weekDays]);

  const weekdayHeaders = useMemo(() => {
    return [
      { key: 'mon', label: t('task:calendar.weekDays.mon', 'Thứ 2') },
      { key: 'tue', label: t('task:calendar.weekDays.tue', 'Thứ 3') },
      { key: 'wed', label: t('task:calendar.weekDays.wed', 'Thứ 4') },
      { key: 'thu', label: t('task:calendar.weekDays.thu', 'Thứ 5') },
      { key: 'fri', label: t('task:calendar.weekDays.fri', 'Thứ 6') },
      { key: 'sat', label: t('task:calendar.weekDays.sat', 'Thứ 7') },
      { key: 'sun', label: t('task:calendar.weekDays.sun', 'Chủ nhật') },
    ];
  }, [t]);

  // Color mapper for task chip
  const getTaskVisual = (task: TaskItem) => {
    const overdue = isTaskOverdue(task);
    if (task.status === 'DONE') {
      return {
        bg: 'bg-emerald-500/10 hover:bg-emerald-500/20 text-emerald-700 dark:text-emerald-300 border-emerald-500/30',
        badge: 'bg-emerald-500',
        icon: 'check_circle',
      };
    }
    if (overdue) {
      return {
        bg: 'bg-rose-500/10 hover:bg-rose-500/20 text-rose-700 dark:text-rose-300 border-rose-500/40',
        badge: 'bg-rose-500',
        icon: 'warning',
      };
    }
    if (task.status === 'BLOCKED') {
      return {
        bg: 'bg-rose-500/10 hover:bg-rose-500/20 text-rose-700 dark:text-rose-300 border-rose-500/30',
        badge: 'bg-rose-600',
        icon: 'block',
      };
    }
    if (task.status === 'REVIEW') {
      return {
        bg: 'bg-amber-500/10 hover:bg-amber-500/20 text-amber-700 dark:text-amber-300 border-amber-500/30',
        badge: 'bg-amber-500',
        icon: 'rate_review',
      };
    }
    if (task.status === 'IN_PROGRESS') {
      return {
        bg: 'bg-blue-500/10 hover:bg-blue-500/20 text-blue-700 dark:text-blue-300 border-blue-500/30',
        badge: 'bg-blue-500',
        icon: 'timelapse',
      };
    }
    return {
      bg: 'bg-surface-container hover:bg-surface-container-high text-on-surface border-outline-variant/60',
      badge: 'bg-slate-400',
      icon: 'radio_button_unchecked',
    };
  };

  const memberOptions = members.map((m) => ({
    id: m.userId || m.id,
    userId: m.userId || m.id,
    fullName: m.fullName,
    email: m.email,
    avatarUrl: m.avatarUrl,
  }));

  const sprintOptions = sprints.map((s) => ({
    id: s.id,
    name: s.name,
    status: s.status,
  }));

  const activeFiltersCount =
    (searchQuery ? 1 : 0) +
    (displayFilter !== 'ALL' ? 1 : 0) +
    (selectedSprintFilter !== 'ALL' ? 1 : 0) +
    (selectedStatus ? 1 : 0) +
    (selectedPriority ? 1 : 0) +
    (selectedAssigneeId ? 1 : 0);

  const activeMeetingsCount = meetings.filter((m) => m.status !== 'CANCELLED').length;

  return (
    <div className="flex flex-col gap-5 animate-fade-in w-full pb-10">
      {/* Top Controls Bar: View Switcher, Date Controls, Project Actions */}
      <div className="p-4 rounded-2xl border border-outline-variant/40 bg-surface flex flex-col md:flex-row md:items-center justify-between gap-4 shadow-sm">
        {/* Left: View Mode Toggle & Title */}
        <div className="flex items-center gap-3">
          <div className="w-10 h-10 rounded-xl bg-primary/10 text-primary flex items-center justify-center shrink-0">
            <span className="material-symbols-outlined text-[24px]">calendar_month</span>
          </div>
          <div>
            <h2 className="text-base font-bold text-on-surface tracking-tight">
              {t('task:calendar.title', 'Lịch biểu công việc')}
            </h2>
            <p className="text-[11px] text-outline">
              {t('task:calendar.subtitle', 'Theo dõi hạn chót và phân bổ công việc theo dòng thời gian')}
            </p>
          </div>
        </div>

        {/* Center: Month/Week Navigation & "Today" button */}
        <div className="flex items-center justify-center gap-2">
          <button
            type="button"
            onClick={handleToday}
            className="px-3 py-1.5 rounded-xl border border-outline-variant/60 bg-surface hover:bg-surface-container text-xs font-semibold text-on-surface transition-colors shadow-2xs motion-press"
          >
            {t('task:calendar.today', 'Hôm nay')}
          </button>

          <div className="flex items-center gap-1 bg-surface-container-low/60 rounded-xl p-0.5 border border-outline-variant/40">
            <button
              type="button"
              onClick={handlePrev}
              title={viewMode === 'month' ? t('task:calendar.prevMonth') : t('task:calendar.prevWeek')}
              className="w-8 h-8 rounded-lg flex items-center justify-center text-outline hover:text-on-surface hover:bg-surface transition-colors cursor-pointer"
            >
              <span className="material-symbols-outlined text-[18px]">chevron_left</span>
            </button>

            <span className="px-3 text-xs font-bold text-on-surface min-w-[140px] text-center select-none">
              {headerTitle}
            </span>

            <button
              type="button"
              onClick={handleNext}
              title={viewMode === 'month' ? t('task:calendar.nextMonth') : t('task:calendar.nextWeek')}
              className="w-8 h-8 rounded-lg flex items-center justify-center text-outline hover:text-on-surface hover:bg-surface transition-colors cursor-pointer"
            >
              <span className="material-symbols-outlined text-[18px]">chevron_right</span>
            </button>
          </div>
        </div>

        {/* Right: Mode Switcher (Month/Week), Display Filter, Undated Tasks trigger, Refresh, Add Task */}
        <div className="flex items-center gap-2 self-start md:self-auto flex-wrap">
          {/* Display Filter Toggle Pill (All / Tasks / Meetings) */}
          <div className="inline-flex rounded-xl bg-surface-container-low p-1 border border-outline-variant/40 text-xs font-medium">
            <button
              type="button"
              onClick={() => setDisplayFilter('ALL')}
              className={`px-2.5 py-1 rounded-lg transition-all ${
                displayFilter === 'ALL'
                  ? 'bg-surface text-primary shadow-xs font-semibold'
                  : 'text-outline hover:text-on-surface'
              }`}
            >
              {t('task:calendar.filterTypeAll', 'Tất cả')}
            </button>
            <button
              type="button"
              onClick={() => setDisplayFilter('TASKS')}
              className={`px-2.5 py-1 rounded-lg transition-all ${
                displayFilter === 'TASKS'
                  ? 'bg-surface text-primary shadow-xs font-semibold'
                  : 'text-outline hover:text-on-surface'
              }`}
            >
              {t('task:calendar.filterTypeTasks', { count: tasks.length })}
            </button>
            <button
              type="button"
              onClick={() => setDisplayFilter('MEETINGS')}
              className={`px-2.5 py-1 rounded-lg transition-all flex items-center gap-1 ${
                displayFilter === 'MEETINGS'
                  ? 'bg-surface text-indigo-600 dark:text-indigo-400 shadow-xs font-semibold'
                  : 'text-outline hover:text-on-surface'
              }`}
            >
              <span className="material-symbols-outlined text-[14px]">videocam</span>
              <span>{t('task:calendar.filterTypeMeetings', { count: activeMeetingsCount })}</span>
            </button>
          </div>

          {/* Month / Week Toggle Pill */}
          <div className="inline-flex rounded-xl bg-surface-container-low p-1 border border-outline-variant/40 text-xs font-medium">
            <button
              type="button"
              onClick={() => setViewMode('month')}
              className={`px-3 py-1 rounded-lg transition-all ${
                viewMode === 'month'
                  ? 'bg-surface text-primary shadow-xs font-semibold'
                  : 'text-outline hover:text-on-surface'
              }`}
            >
              {t('task:calendar.monthView', 'Tháng')}
            </button>
            <button
              type="button"
              onClick={() => setViewMode('week')}
              className={`px-3 py-1 rounded-lg transition-all ${
                viewMode === 'week'
                  ? 'bg-surface text-primary shadow-xs font-semibold'
                  : 'text-outline hover:text-on-surface'
              }`}
            >
              {t('task:calendar.weekView', 'Tuần')}
            </button>
          </div>

          {/* Undated Tasks Toggle Button */}
          <button
            type="button"
            onClick={() => setShowUndatedPanel((prev) => !prev)}
            className={`px-3 py-1.5 rounded-xl border text-xs font-medium transition-all flex items-center gap-1.5 motion-press ${
              showUndatedPanel
                ? 'border-primary bg-primary/10 text-primary'
                : 'border-outline-variant/60 bg-surface-container-low text-on-surface hover:bg-surface-container'
            }`}
            title={t('task:calendar.undatedTasks', 'Chưa có hạn chót')}
          >
            <span className="material-symbols-outlined text-[16px]">event_busy</span>
            <span className="hidden sm:inline">{t('task:calendar.undatedTasks', 'Chưa có hạn')}</span>
            <span className="px-1.5 py-0.2 rounded-full text-[10px] bg-surface-container-high text-on-surface font-semibold">
              {undatedTasks.length}
            </span>
          </button>

          <button
            type="button"
            onClick={fetchCalendarData}
            title={t('task:kanban.refreshTooltip', 'Làm mới dữ liệu')}
            className="p-2 rounded-xl border border-outline-variant hover:bg-surface-container text-on-surface transition-colors motion-press"
          >
            <span className="material-symbols-outlined text-[18px]">refresh</span>
          </button>

          {!isArchived && (
            <button
              type="button"
              onClick={() => setCreateTaskDate(todayKey)}
              className="px-3.5 py-1.5 rounded-xl bg-primary text-on-primary font-medium text-xs hover:bg-primary/90 transition-colors flex items-center gap-1.5 shadow-sm motion-press"
            >
              <span className="material-symbols-outlined text-[16px]">add</span>
              <span>{t('task:actions.newTask', 'Tạo công việc')}</span>
            </button>
          )}
        </div>
      </div>

      {/* Filter Toolbar */}
      <div className="p-3.5 rounded-2xl border border-outline-variant/40 bg-surface-container-low/30 space-y-2.5">
        <div className="grid grid-cols-1 sm:grid-cols-2 md:grid-cols-3 lg:grid-cols-5 gap-2.5">
          {/* Search */}
          <div className="relative">
            <span className="material-symbols-outlined text-[16px] text-outline absolute left-3 top-1/2 -translate-y-1/2 pointer-events-none">
              search
            </span>
            <input
              type="text"
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              placeholder={t('task:filters.searchPlaceholder', 'Tìm kiếm...')}
              className="w-full pl-8 pr-7 py-1.5 rounded-xl border border-outline-variant bg-surface text-on-surface text-xs focus:ring-2 focus:ring-primary/40 h-[34px]"
            />
            {searchQuery && (
              <button
                type="button"
                onClick={() => setSearchQuery('')}
                className="absolute right-2 top-1/2 -translate-y-1/2 text-outline hover:text-on-surface p-0.5 cursor-pointer"
              >
                <span className="material-symbols-outlined text-[14px]">close</span>
              </button>
            )}
          </div>

          {/* Sprint Filter */}
          <div>
            <select
              value={selectedSprintFilter}
              onChange={(e) => setSelectedSprintFilter(e.target.value)}
              className="w-full px-2.5 py-1.5 rounded-xl border border-outline-variant bg-surface text-on-surface text-xs font-medium h-[34px] cursor-pointer"
            >
              <option value="ALL">{t('task:filters.allSprints', 'Tất cả Sprint')}</option>
              <option value="BACKLOG">{t('task:filters.backlogOnly', 'Backlog (Chưa vào Sprint)')}</option>
              {sprints.map((s) => (
                <option key={s.id} value={s.id}>
                  {s.name} ({s.status})
                </option>
              ))}
            </select>
          </div>

          {/* Status Filter */}
          <div>
            <select
              value={selectedStatus}
              onChange={(e) => setSelectedStatus(e.target.value as TaskStatus | '')}
              className="w-full px-2.5 py-1.5 rounded-xl border border-outline-variant bg-surface text-on-surface text-xs font-medium h-[34px] cursor-pointer"
            >
              <option value="">{t('task:filters.allStatuses', 'Tất cả trạng thái')}</option>
              <option value="TODO">{t('task:status.todo', 'Cần làm')}</option>
              <option value="IN_PROGRESS">{t('task:status.in_progress', 'Đang làm')}</option>
              <option value="REVIEW">{t('task:status.review', 'Đang duyệt')}</option>
              <option value="DONE">{t('task:status.done', 'Hoàn thành')}</option>
              <option value="BLOCKED">{t('task:status.blocked', 'Bị chặn')}</option>
            </select>
          </div>

          {/* Priority Filter */}
          <div>
            <select
              value={selectedPriority}
              onChange={(e) => setSelectedPriority(e.target.value as TaskPriority | '')}
              className="w-full px-2.5 py-1.5 rounded-xl border border-outline-variant bg-surface text-on-surface text-xs font-medium h-[34px] cursor-pointer"
            >
              <option value="">{t('task:filters.allPriorities', 'Tất cả mức độ')}</option>
              <option value="LOW">{t('task:priority.low', 'Thấp')}</option>
              <option value="MEDIUM">{t('task:priority.medium', 'Trung bình')}</option>
              <option value="HIGH">{t('task:priority.high', 'Cao')}</option>
              <option value="URGENT">{t('task:priority.urgent', 'Khẩn cấp')}</option>
            </select>
          </div>

          {/* Assignee Filter Dropdown */}
          <div>
            <AssigneeFilterDropdown
              members={members}
              selectedAssigneeId={selectedAssigneeId}
              onChange={setSelectedAssigneeId}
            />
          </div>
        </div>

        {/* Active Filters Reset Bar */}
        {activeFiltersCount > 0 && (
          <div className="flex items-center justify-between pt-1 border-t border-outline-variant/20 text-[11px] text-outline">
            <span className="flex items-center gap-1.5 font-medium">
              <span className="w-1.5 h-1.5 rounded-full bg-primary" />
              <span>
                {t('task:filters.activeFilters', 'Bộ lọc đang áp dụng')} ({activeFiltersCount})
              </span>
            </span>
            <button
              type="button"
              onClick={() => {
                setSearchQuery('');
                setDisplayFilter('ALL');
                setSelectedSprintFilter('ALL');
                setSelectedStatus('');
                setSelectedPriority('');
                setSelectedAssigneeId('');
              }}
              className="inline-flex items-center gap-1 text-primary hover:underline font-semibold cursor-pointer"
            >
              <span className="material-symbols-outlined text-[14px]">filter_alt_off</span>
              <span>{t('task:filters.resetFilters', 'Xóa bộ lọc')}</span>
            </button>
          </div>
        )}
      </div>

      {/* Status & Priority Color Legend Bar */}
      <div className="flex items-center justify-between gap-4 px-3 py-2 rounded-xl bg-surface-container-low/40 border border-outline-variant/30 text-[11px] text-on-surface-variant flex-wrap">
        <div className="flex items-center gap-3 flex-wrap">
          <span className="font-semibold text-outline uppercase tracking-wider text-[10px]">
            {t('task:fields.status', 'Trạng thái')}:
          </span>
          <div className="flex items-center gap-1.5">
            <span className="w-2.5 h-2.5 rounded-full bg-emerald-500" />
            <span>{t('task:calendar.legend.done', 'Hoàn thành')}</span>
          </div>
          <div className="flex items-center gap-1.5">
            <span className="w-2.5 h-2.5 rounded-full bg-rose-500" />
            <span>{t('task:calendar.legend.overdue', 'Quá hạn')}</span>
          </div>
          <div className="flex items-center gap-1.5">
            <span className="w-2.5 h-2.5 rounded-full bg-blue-500" />
            <span>{t('task:calendar.legend.in_progress', 'Đang làm')}</span>
          </div>
          <div className="flex items-center gap-1.5">
            <span className="w-2.5 h-2.5 rounded-full bg-amber-500" />
            <span>{t('task:calendar.legend.review', 'Đang duyệt')}</span>
          </div>
          <div className="flex items-center gap-1.5">
            <span className="w-2.5 h-2.5 rounded-full bg-slate-400" />
            <span>{t('task:calendar.legend.todo', 'Cần làm')}</span>
          </div>
          <div className="flex items-center gap-1.5">
            <span className="w-2.5 h-2.5 rounded-full bg-rose-700" />
            <span>{t('task:calendar.legend.blocked', 'Bị chặn')}</span>
          </div>
          <div className="flex items-center gap-1.5 pl-2 border-l border-outline-variant/40 text-indigo-600 dark:text-indigo-400 font-semibold">
            <span className="material-symbols-outlined text-[15px]">videocam</span>
            <span>{t('task:calendar.legend.meeting', 'Cuộc họp')}</span>
          </div>
        </div>

        <div className="flex items-center gap-2 text-outline">
          <span className="material-symbols-outlined text-[14px]">touch_app</span>
          <span>{t('task:kanban.openBoard', 'Nhấp vào task để xem chi tiết / chỉnh sửa')}</span>
        </div>
      </div>

      {/* Undated Tasks Collapsible Panel */}
      {showUndatedPanel && (
        <div className="p-4 rounded-2xl border border-primary/30 bg-primary/5 animate-fade-in space-y-3">
          <div className="flex items-center justify-between">
            <div className="flex items-center gap-2">
              <span className="material-symbols-outlined text-[20px] text-primary">event_busy</span>
              <h3 className="text-xs font-bold text-on-surface uppercase tracking-wider">
                {t('task:calendar.undatedTasks', 'Công việc chưa có hạn chót')} ({undatedTasks.length})
              </h3>
            </div>
            <button
              type="button"
              onClick={() => setShowUndatedPanel(false)}
              className="text-outline hover:text-on-surface p-1 cursor-pointer"
            >
              <span className="material-symbols-outlined text-[16px]">close</span>
            </button>
          </div>

          {undatedTasks.length === 0 ? (
            <p className="text-xs text-outline italic">
              {t('task:calendar.noTasksOnDate', 'Tất cả công việc đã được thiết lập hạn chót.')}
            </p>
          ) : (
            <div className="grid grid-cols-1 sm:grid-cols-2 md:grid-cols-3 lg:grid-cols-4 gap-2.5">
              {undatedTasks.map((task) => {
                const visual = getTaskVisual(task);
                return (
                  <div
                    key={task.id}
                    onClick={() => setSelectedTaskId(task.id)}
                    className="p-3 rounded-xl border border-outline-variant/40 bg-surface hover:border-primary/50 transition-all cursor-pointer shadow-2xs group flex flex-col justify-between gap-2"
                  >
                    <div className="flex items-start justify-between gap-1.5">
                      <div className="flex items-center gap-1.5 min-w-0">
                        <span className={`w-2 h-2 rounded-full shrink-0 ${visual.badge}`} />
                        <span className="text-xs font-semibold text-on-surface line-clamp-2 group-hover:text-primary transition-colors">
                          {task.title}
                        </span>
                      </div>
                      <span
                        className={`text-[10px] font-semibold px-1.5 py-0.2 rounded shrink-0 ${
                          task.priority === 'URGENT'
                            ? 'bg-rose-500/10 text-rose-700'
                            : task.priority === 'HIGH'
                            ? 'bg-amber-500/10 text-amber-700'
                            : task.priority === 'MEDIUM'
                            ? 'bg-blue-500/10 text-blue-700'
                            : 'bg-emerald-500/10 text-emerald-700'
                        }`}
                      >
                        {t(`task:priority.${task.priority.toLowerCase()}`)}
                      </span>
                    </div>
                    <div className="flex items-center justify-between text-[11px] text-outline pt-1 border-t border-outline-variant/20">
                      <span className="text-[10px] font-medium text-outline">
                        {t(`task:status.${task.status.toLowerCase()}`)}
                      </span>
                      <span className="text-[10px] text-primary font-medium hover:underline">
                        + {t('task:fields.deadline', 'Đặt hạn')}
                      </span>
                    </div>
                  </div>
                );
              })}
            </div>
          )}
        </div>
      )}

      {/* Loading & Error States */}
      {isLoading ? (
        <div className="py-24 flex flex-col items-center justify-center gap-3 text-on-surface-variant">
          <span className="material-symbols-outlined text-[36px] animate-spin text-primary">
            progress_activity
          </span>
          <span className="text-xs font-medium">
            {t('common:loading', 'Đang tải dữ liệu lịch biểu công việc...')}
          </span>
        </div>
      ) : error ? (
        <div className="py-16 text-center text-error space-y-2">
          <span className="material-symbols-outlined text-[36px]">error</span>
          <p className="text-xs font-medium">{error}</p>
        </div>
      ) : viewMode === 'month' ? (
        /* ================== MONTH VIEW GRID ================== */
        <div className="rounded-2xl border border-outline-variant/40 bg-surface overflow-hidden shadow-sm">
          {/* Weekday Header Columns */}
          <div className="grid grid-cols-7 border-b border-outline-variant/40 bg-surface-container-low/50">
            {weekdayHeaders.map((header, idx) => (
              <div
                key={header.key}
                className={`py-2.5 px-2 text-center text-xs font-bold uppercase tracking-wider ${
                  idx === 5 || idx === 6
                    ? 'text-outline bg-surface-container-low/80'
                    : 'text-on-surface-variant'
                }`}
              >
                {header.label}
              </div>
            ))}
          </div>

          {/* Month Day Cells Grid (7 cols x 5/6 rows) */}
          <div className="grid grid-cols-7 auto-rows-fr divide-x divide-y divide-outline-variant/30">
            {monthDays.map((day) => {
              const dayTasks = displayFilter !== 'MEETINGS' ? (tasksByDate.get(day.dateKey) || []) : [];
              const dayMeetings = displayFilter !== 'TASKS' ? (meetingsByDate.get(day.dateKey) || []) : [];
              const totalItemsCount = dayMeetings.length + dayTasks.length;

              const visibleMeetings = dayMeetings.slice(0, 2);
              const remainingSlots = Math.max(1, 3 - visibleMeetings.length);
              const visibleTasks = dayTasks.slice(0, remainingSlots);
              const overflowCount = totalItemsCount - (visibleMeetings.length + visibleTasks.length);

              return (
                <div
                  key={day.dateKey}
                  className={`min-h-[110px] sm:min-h-[125px] p-2 flex flex-col justify-between transition-colors relative group ${
                    !day.isCurrentMonth
                      ? 'bg-surface-container-lowest/40 opacity-45'
                      : day.isToday
                      ? 'bg-primary/5 ring-1 ring-inset ring-primary/40'
                      : 'hover:bg-surface-container-lowest/60'
                  }`}
                >
                  {/* Day Cell Header: Date Number, Today Badge, Quick Add */}
                  <div className="flex items-center justify-between gap-1 mb-1.5">
                    <span
                      className={`text-xs font-semibold ${
                        day.isToday
                          ? 'w-6 h-6 rounded-full bg-primary text-on-primary flex items-center justify-center shadow-xs'
                          : day.isCurrentMonth
                          ? 'text-on-surface'
                          : 'text-outline'
                      }`}
                    >
                      {day.dayNumber}
                    </span>

                    {/* Quick "+" button on hover for creating a task on this date */}
                    {!isArchived && (
                      <button
                        type="button"
                        onClick={() => setCreateTaskDate(day.dateKey)}
                        title={t('task:calendar.quickAddOnDate', { date: day.dateKey })}
                        className="opacity-0 group-hover:opacity-100 transition-opacity p-0.5 rounded text-outline hover:text-primary hover:bg-primary/10 cursor-pointer"
                      >
                        <span className="material-symbols-outlined text-[16px]">add</span>
                      </button>
                    )}
                  </div>

                  {/* Items Chips List (Meetings + Tasks) */}
                  <div className="flex-1 flex flex-col gap-1 overflow-hidden">
                    {/* Meetings Chips */}
                    {visibleMeetings.map((meeting) => {
                      const timeStr = formatMeetingTime(meeting.scheduledTime);
                      const isOngoing = meeting.status === 'ONGOING';
                      return (
                        <div
                          key={`meet-${meeting.id}`}
                          onClick={(e) => {
                            e.stopPropagation();
                            setSelectedMeetingId(meeting.id);
                          }}
                          title={`${meeting.title} (${timeStr})`}
                          className={`px-1.5 py-0.5 rounded-lg border text-[11px] font-medium transition-all cursor-pointer truncate flex items-center gap-1 shadow-2xs ${
                            isOngoing
                              ? 'bg-rose-500/15 border-rose-500/40 text-rose-700 dark:text-rose-300 hover:bg-rose-500/25'
                              : 'bg-indigo-500/10 border-indigo-500/30 text-indigo-700 dark:text-indigo-300 hover:bg-indigo-500/20'
                          }`}
                        >
                          <span className="material-symbols-outlined text-[13px] text-indigo-600 dark:text-indigo-400 shrink-0">
                            videocam
                          </span>
                          <span className="text-[10px] font-bold text-indigo-700 dark:text-indigo-300 shrink-0">
                            {timeStr}
                          </span>
                          <span className="truncate flex-1 font-semibold text-on-surface">
                            {meeting.title}
                          </span>
                          {isOngoing && (
                            <span className="w-1.5 h-1.5 rounded-full bg-rose-500 animate-pulse shrink-0" />
                          )}
                        </div>
                      );
                    })}

                    {/* Task Chips */}
                    {visibleTasks.map((task) => {
                      const visual = getTaskVisual(task);
                      return (
                        <div
                          key={task.id}
                          onClick={() => setSelectedTaskId(task.id)}
                          title={`${task.title} (${t(`task:status.${task.status.toLowerCase()}`)})`}
                          className={`px-1.5 py-0.5 rounded-lg border text-[11px] font-medium transition-all cursor-pointer truncate flex items-center gap-1.5 shadow-2xs ${visual.bg}`}
                        >
                          <span
                            className={`w-2 h-2 rounded-full shrink-0 ${visual.badge}`}
                            title={t(`task:status.${task.status.toLowerCase()}`)}
                          />
                          <span className="truncate flex-1 text-on-surface">{task.title}</span>
                          {task.priority === 'URGENT' && (
                            <span
                              className="material-symbols-outlined text-[12px] text-rose-600 font-bold shrink-0"
                              title={t('task:priority.urgent', 'Khẩn cấp')}
                            >
                              priority_high
                            </span>
                          )}
                          {task.priority === 'HIGH' && (
                            <span
                              className="material-symbols-outlined text-[12px] text-amber-600 font-bold shrink-0"
                              title={t('task:priority.high', 'Cao')}
                            >
                              arrow_upward
                            </span>
                          )}
                          {task.assignees && task.assignees.length > 0 && (
                            <span
                              className="shrink-0 w-4 h-4 rounded-full bg-primary/10 text-primary text-[9px] font-bold flex items-center justify-center"
                              title={task.assignees[0].fullName}
                            >
                              {task.assignees[0].fullName.slice(0, 1).toUpperCase()}
                            </span>
                          )}
                        </div>
                      );
                    })}
                  </div>

                  {/* Overflow badge "+X mục khác" */}
                  {overflowCount > 0 && (
                    <button
                      type="button"
                      onClick={() => setDayTasksModalDate(day.dateKey)}
                      className="mt-1 text-[10px] font-semibold text-primary hover:underline text-left cursor-pointer"
                    >
                      {t('task:calendar.moreEvents', { count: overflowCount, defaultValue: `+${overflowCount} mục khác` })}
                    </button>
                  )}
                </div>
              );
            })}
          </div>
        </div>
      ) : (
        /* ================== WEEK VIEW GRID ================== */
        <div className="rounded-2xl border border-outline-variant/40 bg-surface overflow-hidden shadow-sm">
          {/* Week Columns Grid (7 columns) */}
          <div className="grid grid-cols-1 md:grid-cols-7 divide-y md:divide-y-0 md:divide-x divide-outline-variant/30 min-h-[460px]">
            {weekDays.map((day, idx) => {
              const dayTasks = displayFilter !== 'MEETINGS' ? (tasksByDate.get(day.dateKey) || []) : [];
              const dayMeetings = displayFilter !== 'TASKS' ? (meetingsByDate.get(day.dateKey) || []) : [];
              const totalItems = dayMeetings.length + dayTasks.length;

              return (
                <div
                  key={day.dateKey}
                  className={`flex flex-col p-3 transition-colors ${
                    day.isToday ? 'bg-primary/5 ring-1 ring-inset ring-primary/40' : 'bg-surface'
                  }`}
                >
                  {/* Column Header */}
                  <div className="pb-2.5 mb-2.5 border-b border-outline-variant/30 flex items-center justify-between">
                    <div>
                      <span className="text-[11px] font-semibold uppercase tracking-wider text-outline block">
                        {weekdayHeaders[idx].label}
                      </span>
                      <span
                        className={`text-sm font-bold ${
                          day.isToday ? 'text-primary' : 'text-on-surface'
                        }`}
                      >
                        {day.date.getDate()} / {day.date.getMonth() + 1}
                      </span>
                    </div>

                    <div className="flex items-center gap-1">
                      <span className="text-[10px] font-bold px-1.5 py-0.5 rounded-full bg-surface-container text-outline">
                        {totalItems}
                      </span>
                      {!isArchived && (
                        <button
                          type="button"
                          onClick={() => setCreateTaskDate(day.dateKey)}
                          title={t('task:calendar.quickAddOnDate', { date: day.dateKey })}
                          className="p-1 rounded text-outline hover:text-primary hover:bg-primary/10 cursor-pointer"
                        >
                          <span className="material-symbols-outlined text-[16px]">add</span>
                        </button>
                      )}
                    </div>
                  </div>

                  {/* Cards Column */}
                  <div className="flex-1 flex flex-col gap-2 overflow-y-auto max-h-[600px] pr-0.5">
                    {totalItems === 0 ? (
                      <div className="flex-1 flex items-center justify-center p-4 text-center text-outline/60 text-[11px] border border-dashed border-outline-variant/30 rounded-xl my-2">
                        {t('task:calendar.noEventsOnDate', 'Không có công việc hay cuộc họp nào trong ngày này')}
                      </div>
                    ) : (
                      <>
                        {/* Meetings */}
                        {dayMeetings.map((meeting) => {
                          const timeStr = formatMeetingTime(meeting.scheduledTime);
                          const isOngoing = meeting.status === 'ONGOING';
                          return (
                            <div
                              key={`meet-${meeting.id}`}
                              onClick={() => setSelectedMeetingId(meeting.id)}
                              className={`p-2.5 rounded-xl border transition-all cursor-pointer shadow-2xs hover:shadow-sm motion-card ${
                                isOngoing
                                  ? 'bg-rose-500/10 border-rose-500/40 hover:bg-rose-500/15'
                                  : 'bg-indigo-500/10 border-indigo-500/30 hover:bg-indigo-500/15'
                              }`}
                            >
                              <div className="flex items-center justify-between gap-1 mb-1">
                                <span className="inline-flex items-center gap-1 text-[10px] font-bold text-indigo-600 dark:text-indigo-400">
                                  <span className="material-symbols-outlined text-[14px]">videocam</span>
                                  <span>{timeStr}</span>
                                </span>
                                <span
                                  className={`text-[9px] font-bold px-1.5 py-0.5 rounded-full ${
                                    isOngoing
                                      ? 'bg-rose-500 text-white animate-pulse'
                                      : meeting.status === 'SCHEDULED'
                                      ? 'bg-indigo-500/20 text-indigo-700 dark:text-indigo-300'
                                      : 'bg-surface-container text-outline'
                                  }`}
                                >
                                  {getMeetingStatusLabel(meeting.status, t)}
                                </span>
                              </div>
                              <h4 className="text-xs font-bold text-on-surface line-clamp-2 mb-1.5">
                                {meeting.title}
                              </h4>
                              <div className="flex items-center justify-between text-[10px] text-outline pt-1 border-t border-outline-variant/20">
                                <span className="truncate max-w-[100px]">{meeting.organizerName}</span>
                                <span className="text-[10px] text-indigo-600 dark:text-indigo-400 font-semibold flex items-center gap-0.5">
                                  <span className="material-symbols-outlined text-[12px]">open_in_new</span>
                                  {isOngoing ? t('meeting:list.enterNow', 'Vào phòng ngay') : t('meeting:list.detailShort', 'Biên bản & AI')}
                                </span>
                              </div>
                            </div>
                          );
                        })}

                        {/* Tasks */}
                        {dayTasks.map((task) => {
                          const visual = getTaskVisual(task);
                          return (
                            <div
                              key={task.id}
                              onClick={() => setSelectedTaskId(task.id)}
                              className={`p-2.5 rounded-xl border transition-all cursor-pointer shadow-2xs hover:shadow-sm motion-card ${visual.bg}`}
                            >
                              {/* Priority & Status indicator */}
                              <div className="flex items-center justify-between gap-1 mb-1.5">
                                <span className="inline-flex items-center gap-1.5 text-[10px] font-semibold">
                                  <span className={`w-2 h-2 rounded-full ${visual.badge}`} />
                                  <span>{t(`task:status.${task.status.toLowerCase()}`)}</span>
                                </span>
                                <span
                                  className={`text-[10px] font-semibold px-1.5 py-0.5 rounded ${
                                    task.priority === 'URGENT'
                                      ? 'bg-rose-500/10 text-rose-700 dark:text-rose-300'
                                      : task.priority === 'HIGH'
                                      ? 'bg-amber-500/10 text-amber-700 dark:text-amber-300'
                                      : task.priority === 'MEDIUM'
                                      ? 'bg-blue-500/10 text-blue-700 dark:text-blue-300'
                                      : 'bg-emerald-500/10 text-emerald-700 dark:text-emerald-300'
                                  }`}
                                >
                                  {t(`task:priority.${task.priority.toLowerCase()}`)}
                                </span>
                              </div>

                              {/* Task Title */}
                              <h4 className="text-xs font-semibold text-on-surface line-clamp-2 mb-2">
                                {task.title}
                              </h4>

                              {/* Assignee & Sprint info */}
                              <div className="flex items-center justify-between text-[10px] text-outline pt-1 border-t border-outline-variant/20">
                                <span className="truncate max-w-[80px]">
                                  {task.sprintName || 'Backlog'}
                                </span>
                                {task.assignees && task.assignees.length > 0 && (
                                  <div className="flex -space-x-1 overflow-hidden">
                                    {task.assignees.slice(0, 2).map((a) => (
                                      <div
                                        key={a.userId}
                                        className="w-4 h-4 rounded-full bg-primary/20 text-primary text-[8px] font-bold flex items-center justify-center ring-1 ring-surface"
                                        title={a.fullName}
                                      >
                                        {a.fullName.slice(0, 1).toUpperCase()}
                                      </div>
                                    ))}
                                  </div>
                                )}
                              </div>
                            </div>
                          );
                        })}
                      </>
                    )}
                  </div>
                </div>
              );
            })}
          </div>
        </div>
      )}

      {/* Day Tasks & Meetings Modal (when clicking "+X mục khác" in Month View) */}
      {dayTasksModalDate && (
        <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-inverse-surface/40 backdrop-blur-xs animate-fade-in">
          <div className="w-full max-w-lg bg-surface rounded-2xl shadow-xl border border-outline-variant/40 overflow-hidden flex flex-col max-h-[80vh]">
            <div className="flex items-center justify-between px-5 py-3.5 border-b border-outline-variant/30 bg-surface-container-low">
              <div className="flex items-center gap-2">
                <span className="material-symbols-outlined text-primary text-[20px]">
                  event_available
                </span>
                <h3 className="text-sm font-bold text-on-surface">
                  {t('task:calendar.viewEventsForDate', { date: dayTasksModalDate, defaultValue: `Lịch trình ngày ${dayTasksModalDate}` })}
                </h3>
              </div>
              <button
                type="button"
                onClick={() => setDayTasksModalDate(null)}
                className="text-outline hover:text-on-surface p-1 cursor-pointer"
              >
                <span className="material-symbols-outlined text-[18px]">close</span>
              </button>
            </div>

            <div className="p-4 overflow-y-auto space-y-4">
              {/* Section 1: Meetings */}
              {((displayFilter !== 'TASKS' ? meetingsByDate.get(dayTasksModalDate) : []) || []).length > 0 && (
                <div className="space-y-2">
                  <div className="flex items-center gap-1.5 text-xs font-bold text-indigo-600 dark:text-indigo-400 uppercase tracking-wider">
                    <span className="material-symbols-outlined text-[16px]">videocam</span>
                    <span>{t('task:calendar.meetingsSection', 'Cuộc họp trong ngày')}</span>
                  </div>
                  <div className="space-y-2">
                    {(meetingsByDate.get(dayTasksModalDate) || []).map((meeting) => {
                      const timeStr = formatMeetingTime(meeting.scheduledTime);
                      const isOngoing = meeting.status === 'ONGOING';
                      return (
                        <div
                          key={`modal-meet-${meeting.id}`}
                          onClick={() => {
                            setDayTasksModalDate(null);
                            setSelectedMeetingId(meeting.id);
                          }}
                          className={`p-3 rounded-xl border cursor-pointer hover:shadow-sm transition-all ${
                            isOngoing
                              ? 'bg-rose-500/10 border-rose-500/40 hover:bg-rose-500/15'
                              : 'bg-indigo-500/10 border-indigo-500/30 hover:bg-indigo-500/15'
                          }`}
                        >
                          <div className="flex items-center justify-between gap-2 mb-1">
                            <div className="flex items-center gap-1.5 min-w-0">
                              <span className="material-symbols-outlined text-[16px] text-indigo-600 dark:text-indigo-400">videocam</span>
                              <span className="text-xs font-bold text-on-surface truncate">{meeting.title}</span>
                            </div>
                            <span className="text-[10px] font-bold text-indigo-600 dark:text-indigo-400 shrink-0">
                              {timeStr}
                            </span>
                          </div>
                          <div className="flex items-center justify-between text-[11px] text-outline">
                            <span>{meeting.organizerName}</span>
                            <span className="text-indigo-600 font-semibold">
                              {getMeetingStatusLabel(meeting.status, t)}
                            </span>
                          </div>
                        </div>
                      );
                    })}
                  </div>
                </div>
              )}

              {/* Section 2: Tasks */}
              {((displayFilter !== 'MEETINGS' ? tasksByDate.get(dayTasksModalDate) : []) || []).length > 0 && (
                <div className="space-y-2">
                  <div className="flex items-center gap-1.5 text-xs font-bold text-outline uppercase tracking-wider">
                    <span className="material-symbols-outlined text-[16px]">task_alt</span>
                    <span>{t('task:calendar.tasksSection', 'Công việc có hạn chót')}</span>
                  </div>
                  <div className="space-y-2">
                    {(tasksByDate.get(dayTasksModalDate) || []).map((task) => {
                      const visual = getTaskVisual(task);
                      return (
                        <div
                          key={task.id}
                          onClick={() => {
                            setDayTasksModalDate(null);
                            setSelectedTaskId(task.id);
                          }}
                          className={`p-3 rounded-xl border cursor-pointer hover:shadow-sm transition-all ${visual.bg}`}
                        >
                          <div className="flex items-center justify-between gap-2 mb-1">
                            <div className="flex items-center gap-1.5 min-w-0">
                              <span className={`w-2 h-2 rounded-full shrink-0 ${visual.badge}`} />
                              <span className="text-xs font-bold text-on-surface truncate">{task.title}</span>
                            </div>
                            <span
                              className={`text-[10px] font-semibold px-1.5 py-0.5 rounded shrink-0 ${
                                task.priority === 'URGENT'
                                  ? 'bg-rose-500/10 text-rose-700'
                                  : task.priority === 'HIGH'
                                  ? 'bg-amber-500/10 text-amber-700'
                                  : task.priority === 'MEDIUM'
                                  ? 'bg-blue-500/10 text-blue-700'
                                  : 'bg-emerald-500/10 text-emerald-700'
                              }`}
                            >
                              {t(`task:priority.${task.priority.toLowerCase()}`)}
                            </span>
                          </div>
                          <div className="flex items-center justify-between text-[11px] text-outline">
                            <span>{t(`task:status.${task.status.toLowerCase()}`)}</span>
                            <span>
                              {task.assignees?.map((a) => a.fullName).join(', ') ||
                                t('task:fields.noAssignee', 'Chưa phân công')}
                            </span>
                          </div>
                        </div>
                      );
                    })}
                  </div>
                </div>
              )}
            </div>

            <div className="px-5 py-3 border-t border-outline-variant/30 bg-surface-container-low flex justify-between items-center">
              {!isArchived && (
                <button
                  type="button"
                  onClick={() => {
                    const date = dayTasksModalDate;
                    setDayTasksModalDate(null);
                    setCreateTaskDate(date);
                  }}
                  className="px-3 py-1.5 rounded-xl bg-primary text-on-primary text-xs font-medium hover:bg-primary/90 transition-colors inline-flex items-center gap-1 shadow-2xs"
                >
                  <span className="material-symbols-outlined text-[14px]">add</span>
                  <span>{t('task:actions.newTask', 'Tạo công việc')}</span>
                </button>
              )}
              <button
                type="button"
                onClick={() => setDayTasksModalDate(null)}
                className="px-4 py-1.5 rounded-xl border border-outline-variant bg-surface hover:bg-surface-container text-xs font-semibold text-on-surface transition-colors ml-auto"
              >
                {t('common:actions.close', 'Đóng')}
              </button>
            </div>
          </div>
        </div>
      )}

      {/* Create Task Modal */}
      {createTaskDate && (
        <CreateTaskModal
          isOpen={Boolean(createTaskDate)}
          onClose={() => setCreateTaskDate(null)}
          projectId={projectId}
          sprints={sprintOptions}
          members={memberOptions}
          isPM={isPM}
          currentUserId={currentUserId || ''}
          defaultDeadline={createTaskDate}
          onTaskCreated={() => {
            fetchCalendarData();
            setCreateTaskDate(null);
          }}
        />
      )}

      {/* Task Detail Modal */}
      {selectedTaskId && (
        <TaskDetailModal
          taskId={selectedTaskId}
          isOpen={Boolean(selectedTaskId)}
          onClose={() => setSelectedTaskId(null)}
          isPM={isPM}
          currentUserId={currentUserId || ''}
          isArchived={isArchived}
          sprints={sprintOptions}
          members={memberOptions}
          allProjectTasks={tasks}
          onTaskUpdated={fetchCalendarData}
          onTaskDeleted={() => {
            fetchCalendarData();
            setSelectedTaskId(null);
          }}
        />
      )}

      {/* Meeting Detail Modal */}
      {selectedMeetingId && (
        <MeetingDetailModal
          isOpen={Boolean(selectedMeetingId)}
          meetingId={selectedMeetingId}
          canManageInvitees={isPM}
          onClose={() => setSelectedMeetingId(null)}
          onJoinRoom={(detail) => {
            openRoom(detail);
          }}
          onMeetingUpdated={fetchCalendarData}
        />
      )}

      {/* Meeting Room Modal (Jitsi / JaaS video) */}
      <MeetingRoomModal
        isOpen={Boolean(activeRoomMeeting)}
        meeting={activeRoomMeeting}
        joinInfo={activeJoinInfo}
        currentUserName={currentUser?.fullName || 'TnTask Member'}
        currentUserEmail={currentUser?.email}
        isOrganizerOrPM={activeRoomMeeting?.organizerId === currentUser?.id || isPM}
        onClose={() => {
          setActiveRoomMeeting(null);
          setActiveJoinInfo(null);
        }}
        onMeetingEnded={fetchCalendarData}
      />
    </div>
  );
};
