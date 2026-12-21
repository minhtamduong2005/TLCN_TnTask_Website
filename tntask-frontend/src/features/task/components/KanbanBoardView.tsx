import { canTransition } from '@/shared/utils/taskStatusTransitions';
import { getTaskStatusLabel } from '@/shared/utils/taskStatusLabel';
import React, { useEffect, useState, useMemo, useRef } from 'react';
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
import { taskWarningLabel } from '@/shared/utils/taskWarningLabel';
import { CreateTaskModal } from './CreateTaskModal';
import { TaskDetailModal } from './TaskDetailModal';
import { AssigneeFilterDropdown } from './AssigneeFilterDropdown';
import { extractErrorText } from '@/shared/utils/uiMessage';

export interface ProjectMember {
  id: string;
  userId?: string;
  fullName: string;
  email: string;
  avatarUrl?: string | null;
  role: string;
}

interface KanbanBoardViewProps {
  projectId: string;
  isPM: boolean;
  isArchived: boolean;
  members: ProjectMember[];
  currentUserId?: string;
}

interface ColumnConfig {
  status: TaskStatus;
  icon: string;
  borderAccent: string;
  bgAccent: string;
  badgeColor: string;
  headerColor: string;
}

const KANBAN_COLUMNS: ColumnConfig[] = [
  {
    status: 'TODO',
    icon: 'radio_button_unchecked',
    borderAccent: 'border-outline-variant/60',
    bgAccent: 'bg-surface-container-low/40',
    badgeColor: 'bg-surface-container-high text-on-surface-variant',
    headerColor: 'text-on-surface',
  },
  {
    status: 'IN_PROGRESS',
    icon: 'timelapse',
    borderAccent: 'border-blue-500/40',
    bgAccent: 'bg-blue-500/5',
    badgeColor: 'bg-blue-500/10 text-blue-700 dark:text-blue-300',
    headerColor: 'text-blue-600 dark:text-blue-400',
  },
  {
    status: 'REVIEW',
    icon: 'rate_review',
    borderAccent: 'border-amber-500/40',
    bgAccent: 'bg-amber-500/5',
    badgeColor: 'bg-amber-500/10 text-amber-700 dark:text-amber-300',
    headerColor: 'text-amber-600 dark:text-amber-400',
  },
  {
    status: 'DONE',
    icon: 'check_circle',
    borderAccent: 'border-emerald-500/40',
    bgAccent: 'bg-emerald-500/5',
    badgeColor: 'bg-emerald-500/10 text-emerald-700 dark:text-emerald-300',
    headerColor: 'text-emerald-600 dark:text-emerald-400',
  },
  {
    status: 'BLOCKED',
    icon: 'block',
    borderAccent: 'border-rose-500/40',
    bgAccent: 'bg-rose-500/5',
    badgeColor: 'bg-rose-500/10 text-rose-700 dark:text-rose-300',
    headerColor: 'text-rose-600 dark:text-rose-400',
  },
];

export const KanbanBoardView: React.FC<KanbanBoardViewProps> = ({
  projectId,
  isPM,
  isArchived,
  members,
  currentUserId,
}) => {
  const { t, i18n } = useTranslation(['task', 'common', 'sprint', 'project']);

  const [tasks, setTasks] = useState<TaskItem[]>([]);
  const [sprints, setSprints] = useState<SprintSummary[]>([]);
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  // Filters & Sorting (FR-KANBAN-04)
  const [selectedSprintFilter, setSelectedSprintFilter] = useState<string>('ALL'); // 'ALL' | 'BACKLOG' | sprintId
  const [selectedPriority, setSelectedPriority] = useState<TaskPriority | ''>('');
  const [selectedAssigneeId, setSelectedAssigneeId] = useState<string>('');
  const [searchQuery, setSearchQuery] = useState('');
  const [sortBy, setSortBy] = useState<'deadline' | 'priority' | 'default'>('default');

  // Collapsible columns (FR-KANBAN-05 / Modern Linear style)
  const [collapsedColumns, setCollapsedColumns] = useState<Record<TaskStatus, boolean>>({
    TODO: false,
    IN_PROGRESS: false,
    REVIEW: false,
    DONE: false,
    BLOCKED: false,
  });

  const toggleColumnCollapse = (status: TaskStatus) => {
    setCollapsedColumns((prev) => ({
      ...prev,
      [status]: !prev[status],
    }));
  };

  // Drag & Drop state (FR-KANBAN-02)
  const [draggingTaskId, setDraggingTaskId] = useState<string | null>(null);
  const [dragOverColumn, setDragOverColumn] = useState<TaskStatus | null>(null);

  // Notifications / Feedback toasts
  const [alertNotification, setAlertNotification] = useState<{
    type: 'success' | 'warning' | 'error';
    message: string;
  } | null>(null);

  // Modals (FR-KANBAN-06)
  const [isCreateModalOpen, setIsCreateModalOpen] = useState(false);
  const [selectedTaskId, setSelectedTaskId] = useState<string | null>(null);

  // Auto dismiss alert after 6 seconds
  useEffect(() => {
    if (alertNotification) {
      const timer = setTimeout(() => setAlertNotification(null), 6000);
      return () => clearTimeout(timer);
    }
  }, [alertNotification]);

  const fetchTasksAndSprints = async () => {
    setIsLoading(true);
    setError(null);
    try {
      const [sprintList, taskList] = await Promise.all([
        sprintApi.getProjectSprints(projectId),
        taskApi.getProjectTasks(projectId, {
          sprintId:
            selectedSprintFilter !== 'ALL' && selectedSprintFilter !== 'BACKLOG'
              ? selectedSprintFilter
              : undefined,
          isBacklog: selectedSprintFilter === 'BACKLOG' ? true : undefined,
          priority: selectedPriority || undefined,
          assigneeId: selectedAssigneeId || undefined,
          search: searchQuery.trim() || undefined,
        }),
      ]);
      setSprints(sprintList);
      setTasks(taskList);
    } catch (err) {
      setError(
        extractErrorText(err) ?? t('common:errorOccurred', 'Không thể tải dữ liệu bảng Kanban')
      );
    } finally {
      setIsLoading(false);
    }
  };

  useEffect(() => {
    if (projectId) {
      fetchTasksAndSprints();
    }
  // eslint-disable-next-line react-hooks/exhaustive-deps -- hàm nạp tạo lại mỗi lần render; chỉ chạy lại khi các giá trị trong mảng đổi
  }, [projectId, selectedSprintFilter, selectedPriority, selectedAssigneeId, searchQuery]);

  // FR-KANBAN-03: Đồng bộ thời gian thực qua WebSocket
  useTaskWebSocket(projectId, (event) => {
    if (!event || event.projectId !== projectId) return;

    // #23: áp bộ lọc đang chọn cho mọi sự kiện (task không còn khớp thì gỡ khỏi bảng)
    const filters: TaskListFilters = {
      sprint: selectedSprintFilter,
      priority: selectedPriority || undefined,
      assigneeId: selectedAssigneeId || undefined,
      search: searchQuery,
    };
    if (applyTaskEvent([], event, filters) === null) {
      fetchTasksAndSprints();
    } else {
      setTasks((prev) => applyTaskEvent(prev, event, filters) ?? prev);
    }

    if (event.eventType === 'STATUS_UPDATED') {
      // Nếu người khác di chuyển thẻ, hiển thị thông báo đồng bộ nhẹ nhàng
      if (event.updatedByUserId && event.updatedByUserId !== currentUserId) {
        const localizedStatus = t(`task:status.${(event.status || '').toLowerCase()}`, event.status || '');
        setAlertNotification({
          type: 'success',
          message: t('task:kanban.syncAlert', {
            title: event.task?.title || '',
            status: localizedStatus,
          }),
        });
      }
    }
  });

  // Check if current user can drag this specific task (FR-KANBAN-02 & Section 3.6.3 Permissions)
  const canDrag = (task: TaskItem): boolean => {
    if (isArchived) return false;
    // PM can drag anything
    if (isPM) return true;
    // Project Member can only drag tasks where they are assigned
    if (!currentUserId) return false;
    return task.assignees && task.assignees.some((a) => a.userId === currentUserId);
  };

  const handleDragStart = (e: React.DragEvent, task: TaskItem) => {
    if (!canDrag(task)) {
      e.preventDefault();
      return;
    }
    setDraggingTaskId(task.id);
    e.dataTransfer.effectAllowed = 'move';
    e.dataTransfer.setData('text/plain', task.id);
  };

  const handleDragEnd = () => {
    setDraggingTaskId(null);
    setDragOverColumn(null);
  };

  const handleDragOver = (e: React.DragEvent, columnStatus: TaskStatus) => {
    e.preventDefault();
    e.dataTransfer.dropEffect = 'move';
    if (dragOverColumn !== columnStatus) {
      setDragOverColumn(columnStatus);
    }
  };

  const handleDropOnColumn = async (targetStatus: TaskStatus) => {
    if (!draggingTaskId) return;
    const taskId = draggingTaskId;
    setDraggingTaskId(null);
    setDragOverColumn(null);

    const task = tasks.find((t) => t.id === taskId);
    if (!task) return;
    if (task.status === targetStatus) return;

    if (!canDrag(task)) {
      setAlertNotification({
        type: 'error',
        message: t(
          'task:kanban.dragDisabledError',
          'Bạn không có quyền chuyển trạng thái công việc này (chỉ Trưởng dự án hoặc người được phân công)'
        ),
      });
      return;
    }

    // #65: kiểm máy trạng thái trước, không đổi lạc quan rồi mới bật lại
    if (!canTransition(task.status, targetStatus)) {
      setAlertNotification({
        type: 'error',
        message: t('task:kanban.invalidTransitionError', {
          defaultValue: 'Không thể chuyển từ "{{from}}" sang "{{to}}" theo quy trình trạng thái',
          from: getTaskStatusLabel(task.status, t),
          to: getTaskStatusLabel(targetStatus, t),
        }),
      });
      return;
    }

    const previousStatus = task.status;

    // Cập nhật giao diện tức thì (Optimistic UI Update)
    setTasks((prev) =>
      prev.map((t) => (t.id === taskId ? { ...t, status: targetStatus } : t))
    );

    try {
      const updated = await taskApi.updateTaskStatus(taskId, { status: targetStatus });
      // Cảnh báo mềm (BR-TASK-04 hoặc BR-TASK-03) nếu có
      const warning = taskWarningLabel(t, updated);
      if (warning) {
        setAlertNotification({
          type: 'warning',
          message: warning,
        });
      }
    } catch (err) {
      // Rollback nếu thất bại
      setTasks((prev) =>
        prev.map((t) => (t.id === taskId ? { ...t, status: previousStatus } : t))
      );
      setAlertNotification({
        type: 'error',
        message:
          extractErrorText(err) ??
          t('common:errorOccurred', 'Không thể chuyển trạng thái công việc'),
      });
    }
  };

  // Group tasks by column & sort within each column (FR-KANBAN-01, FR-KANBAN-04)
  const columnsData = useMemo(() => {
    const priorityWeight: Record<TaskPriority, number> = {
      URGENT: 4,
      HIGH: 3,
      MEDIUM: 2,
      LOW: 1,
    };

    const grouped: Record<TaskStatus, TaskItem[]> = {
      TODO: [],
      IN_PROGRESS: [],
      REVIEW: [],
      DONE: [],
      BLOCKED: [],
    };

    tasks.forEach((task) => {
      const s = (task.status || 'TODO') as TaskStatus;
      if (grouped[s]) {
        grouped[s].push(task);
      } else {
        grouped.TODO.push(task);
      }
    });

    // Apply sorting
    if (sortBy === 'deadline') {
      Object.keys(grouped).forEach((statusKey) => {
        grouped[statusKey as TaskStatus].sort((a, b) => {
          if (!a.deadline) return 1;
          if (!b.deadline) return -1;
          return new Date(a.deadline).getTime() - new Date(b.deadline).getTime();
        });
      });
    } else if (sortBy === 'priority') {
      Object.keys(grouped).forEach((statusKey) => {
        grouped[statusKey as TaskStatus].sort((a, b) => {
          return (priorityWeight[b.priority] || 0) - (priorityWeight[a.priority] || 0);
        });
      });
    }

    return grouped;
  }, [tasks, sortBy]);

  const priorityBadges: Record<
    TaskPriority,
    { labelKey: string; fallback: string; color: string; icon: string }
  > = {
    LOW: {
      labelKey: 'task:priority.low',
      fallback: 'Thấp',
      color: 'bg-emerald-500/10 text-emerald-700 dark:text-emerald-300 border-emerald-500/20',
      icon: 'stat_minus_1',
    },
    MEDIUM: {
      labelKey: 'task:priority.medium',
      fallback: 'Trung bình',
      color: 'bg-blue-500/10 text-blue-700 dark:text-blue-300 border-blue-500/20',
      icon: 'stat_0',
    },
    HIGH: {
      labelKey: 'task:priority.high',
      fallback: 'Cao',
      color: 'bg-amber-500/10 text-amber-700 dark:text-amber-300 border-amber-500/20',
      icon: 'stat_1',
    },
    URGENT: {
      labelKey: 'task:priority.urgent',
      fallback: 'Khẩn cấp',
      color: 'bg-rose-500/10 text-rose-700 dark:text-rose-300 border-rose-500/20',
      icon: 'priority_high',
    },
  };

  const memberOptions = members.map((m) => ({
    id: m.userId || m.id,
    fullName: m.fullName,
    email: m.email,
    avatarUrl: m.avatarUrl,
  }));

  const sprintOptions = sprints.map((s) => ({
    id: s.id,
    name: s.name,
    status: s.status,
  }));

  const isVi = i18n.language?.startsWith('vi');

  // Kéo chuột trên nền bảng (không phải thẻ/nút) để cuộn ngang; lăn chuột dọc trên nền cũng cuộn ngang
  const boardRef = useRef<HTMLDivElement>(null);
  const handleBoardMouseDown = (e: React.MouseEvent<HTMLDivElement>) => {
    const el = boardRef.current;
    if (!el || e.button !== 0) return;
    const target = e.target as HTMLElement;
    if (target.closest('[draggable="true"], button, a, input, select, textarea')) return;
    const startX = e.clientX;
    const startLeft = el.scrollLeft;
    const prevCursor = el.style.cursor;
    el.style.cursor = 'grabbing';
    const onMove = (ev: MouseEvent) => {
      el.scrollLeft = startLeft - (ev.clientX - startX);
    };
    const onUp = () => {
      el.style.cursor = prevCursor;
      window.removeEventListener('mousemove', onMove);
      window.removeEventListener('mouseup', onUp);
    };
    window.addEventListener('mousemove', onMove);
    window.addEventListener('mouseup', onUp);
  };
  const handleBoardWheel = (e: React.WheelEvent<HTMLDivElement>) => {
    const el = boardRef.current;
    if (!el || el.scrollWidth <= el.clientWidth) return;
    if (e.shiftKey && Math.abs(e.deltaY) > Math.abs(e.deltaX)) {
      el.scrollLeft += e.deltaY;
    }
  };

  return (
    <div className="flex flex-col gap-5 animate-fade-in w-full min-w-0 max-w-full pb-8">
      {/* Toast Notification Banner */}
      {alertNotification && (
        <div
          className={`flex items-center justify-between p-3.5 rounded-xl border text-xs font-medium animate-fade-in transition-all shadow-sm ${
            alertNotification.type === 'error'
              ? 'bg-rose-500/10 border-rose-500/30 text-rose-700 dark:text-rose-300'
              : alertNotification.type === 'warning'
              ? 'bg-amber-500/10 border-amber-500/30 text-amber-700 dark:text-amber-300'
              : 'bg-emerald-500/10 border-emerald-500/30 text-emerald-700 dark:text-emerald-300'
          }`}
        >
          <div className="flex items-center gap-2">
            <span className="material-symbols-outlined text-[18px]">
              {alertNotification.type === 'error'
                ? 'error'
                : alertNotification.type === 'warning'
                ? 'warning'
                : 'check_circle'}
            </span>
            <span>{alertNotification.message}</span>
          </div>
          <button
            type="button"
            onClick={() => setAlertNotification(null)}
            className="hover:opacity-75 transition-opacity"
          >
            <span className="material-symbols-outlined text-[16px]">close</span>
          </button>
        </div>
      )}

      {/* Error Banner */}
      {error && (
        <div className="flex items-center justify-between p-3.5 rounded-xl border border-rose-500/30 bg-rose-500/10 text-rose-700 dark:text-rose-300 text-xs font-medium animate-fade-in shadow-sm">
          <div className="flex items-center gap-2">
            <span className="material-symbols-outlined text-[18px]">error</span>
            <span>{error}</span>
          </div>
          <button
            type="button"
            onClick={() => setError(null)}
            className="hover:opacity-75 transition-opacity"
          >
            <span className="material-symbols-outlined text-[16px]">close</span>
          </button>
        </div>
      )}

      {/* Action bar: Live Indicator & Project Actions */}
      <div className="flex items-center justify-between gap-4">
        <div className="flex items-center gap-2 shrink-0 ml-auto">
          <button
            type="button"
            onClick={fetchTasksAndSprints}
            disabled={isLoading}
            title={t('task:kanban.refreshTooltip', 'Làm mới dữ liệu')}
            className="p-2 rounded-xl border border-outline-variant hover:bg-surface-container text-on-surface transition-colors motion-press disabled:opacity-50"
          >
            <span className={`material-symbols-outlined text-[18px] ${isLoading ? 'animate-spin' : ''}`}>refresh</span>
          </button>

          {!isArchived && (
            <button
              type="button"
              onClick={() => setIsCreateModalOpen(true)}
              className="px-4 py-2 rounded-xl bg-primary text-on-primary font-medium text-xs hover:bg-primary/90 transition-colors flex items-center gap-1.5 shadow-sm motion-press"
            >
              <span className="material-symbols-outlined text-[16px]">add</span>
              <span>{t('task:actions.newTask', 'Tạo công việc')}</span>
            </button>
          )}
        </div>
      </div>

      {/* Toolbar Filter & Sort (FR-KANBAN-04) */}
      <div className="sticky top-14 z-20 backdrop-blur-md bg-surface/85 border border-outline-variant/60 shadow-xs p-3.5 rounded-2xl flex flex-wrap items-center gap-3">
        {/* Search */}
        <div className="relative min-w-[180px] flex-1 sm:max-w-xs">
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

        {/* Quick My Tasks Filter Toggle */}
        {currentUserId && (
          <button
            type="button"
            onClick={() => {
              if (selectedAssigneeId === currentUserId) {
                setSelectedAssigneeId('');
              } else {
                setSelectedAssigneeId(currentUserId);
              }
            }}
            className={`inline-flex items-center gap-1.5 px-3 py-1.5 rounded-xl text-xs font-semibold border transition-all motion-press ${
              selectedAssigneeId === currentUserId
                ? 'bg-primary text-on-primary border-primary shadow-2xs'
                : 'bg-surface border-outline-variant text-on-surface-variant hover:border-primary/40'
            }`}
          >
            <span className="material-symbols-outlined text-[15px]">person</span>
            <span>{t('task:filters.myTasks', 'Việc của tôi')}</span>
          </button>
        )}

        {/* Sprint filter */}
        <div className="min-w-[150px]">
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

        {/* Assignee filter (Dropdown with Avatar!) */}
        <div className="min-w-[180px]">
          <AssigneeFilterDropdown
            members={members}
            selectedAssigneeId={selectedAssigneeId}
            onChange={setSelectedAssigneeId}
          />
        </div>

        {/* Priority filter */}
        <div className="min-w-[130px]">
          <select
            value={selectedPriority}
            onChange={(e) => setSelectedPriority(e.target.value as TaskPriority | '')}
            className="w-full px-2.5 py-1.5 rounded-xl border border-outline-variant bg-surface text-on-surface text-xs font-medium"
          >
            <option value="">{t('task:filters.allPriorities', 'Tất cả mức độ')}</option>
            <option value="LOW">{t('task:priority.low', 'Thấp')}</option>
            <option value="MEDIUM">{t('task:priority.medium', 'Trung bình')}</option>
            <option value="HIGH">{t('task:priority.high', 'Cao')}</option>
            <option value="URGENT">{t('task:priority.urgent', 'Khẩn cấp')}</option>
          </select>
        </div>

        {/* Sort by within column */}
        <div className="flex items-center gap-1.5 ml-auto">
          <span className="text-xs text-outline font-medium hidden sm:inline">
            {t('task:kanban.sortBy', 'Sắp xếp:')}
          </span>
          <select
            value={sortBy}
            onChange={(e) => setSortBy(e.target.value as typeof sortBy)}
            className="px-2.5 py-1.5 rounded-xl border border-outline-variant bg-surface text-on-surface text-xs font-medium"
          >
            <option value="default">{t('task:kanban.sortDefault', 'Mặc định (mới nhất)')}</option>
            <option value="deadline">{t('task:kanban.sortDeadline', 'Hạn chót gần nhất')}</option>
            <option value="priority">{t('task:kanban.sortPriority', 'Mức ưu tiên cao nhất')}</option>
          </select>
        </div>
      </div>

      {/* Kanban Board Container (Flexible Columns with Collapse support) */}
      <div
        ref={boardRef}
        onMouseDown={handleBoardMouseDown}
        onWheel={handleBoardWheel}
        className="flex gap-3.5 items-start overflow-x-auto pb-6 w-full max-w-full min-w-0"
      >
        {KANBAN_COLUMNS.map((column) => {
          const columnTasks = columnsData[column.status] || [];
          const isOver = dragOverColumn === column.status;
          const statusKey = column.status.toLowerCase();
          const localizedColumnTitle = t(`task:status.${statusKey}`, column.status);
          const isCollapsed = collapsedColumns[column.status];

          if (isCollapsed) {
            return (
              <div
                key={column.status}
                onDragOver={(e) => handleDragOver(e, column.status)}
                onDrop={() => handleDropOnColumn(column.status)}
                onClick={() => toggleColumnCollapse(column.status)}
                title={t('task:kanban.expandColumn', 'Nhấp để mở rộng cột')}
                className={`w-12 shrink-0 flex flex-col items-center py-4 rounded-2xl border transition-all duration-200 cursor-pointer select-none min-h-[520px] bg-surface-container-lowest/60 hover:bg-surface-container-low hover:border-primary/50 group ${
                  isOver
                    ? 'border-primary ring-2 ring-primary/30 bg-primary/10'
                    : column.borderAccent
                }`}
              >
                <div className="flex flex-col items-center gap-2">
                  <span className={`material-symbols-outlined text-[18px] ${column.headerColor}`}>
                    {column.icon}
                  </span>
                  <span className={`text-[10px] font-bold px-1.5 py-0.5 rounded-full ${column.badgeColor}`}>
                    {columnTasks.length}
                  </span>
                </div>

                {/* Vertical rotated title */}
                <div className="my-auto flex items-center justify-center py-4">
                  <span className="text-[11px] font-bold uppercase tracking-wider text-on-surface-variant [writing-mode:vertical-rl] rotate-180 group-hover:text-primary transition-colors whitespace-nowrap">
                    {localizedColumnTitle}
                  </span>
                </div>

                <button
                  type="button"
                  onClick={(e) => {
                    e.stopPropagation();
                    toggleColumnCollapse(column.status);
                  }}
                  className="p-1 rounded-lg text-outline group-hover:text-primary hover:bg-surface-container transition-colors"
                  title={t('task:kanban.expandColumn', 'Mở rộng')}
                >
                  <span className="material-symbols-outlined text-[16px]">chevron_right</span>
                </button>
              </div>
            );
          }

          return (
            <div
              key={column.status}
              onDragOver={(e) => handleDragOver(e, column.status)}
              onDrop={() => handleDropOnColumn(column.status)}
              className={`flex-1 min-w-[280px] max-w-[380px] flex flex-col rounded-2xl border transition-all duration-200 min-h-[520px] max-h-[750px] bg-surface-container-lowest/50 ${
                isOver
                  ? 'border-primary ring-2 ring-primary/30 bg-primary/5 scale-[1.01]'
                  : `${column.borderAccent} hover:border-outline-variant`
              }`}
            >
              {/* Column Header (FR-KANBAN-01) */}
              <div className="p-3.5 border-b border-outline-variant/30 flex items-center justify-between shrink-0 bg-surface/40 backdrop-blur-xs rounded-t-2xl">
                <div className="flex items-center gap-2">
                  <span className={`material-symbols-outlined text-[18px] ${column.headerColor}`}>
                    {column.icon}
                  </span>
                  <span className="text-xs font-bold uppercase tracking-wider text-on-surface">
                    {localizedColumnTitle}
                  </span>
                </div>
                <div className="flex items-center gap-1.5">
                  <span
                    className={`text-[11px] font-bold px-2 py-0.5 rounded-full ${column.badgeColor}`}
                  >
                    {columnTasks.length}
                  </span>
                  <button
                    type="button"
                    onClick={() => toggleColumnCollapse(column.status)}
                    title={t('task:kanban.collapseColumn', 'Thu gọn cột')}
                    className="p-1 rounded-lg text-outline/60 hover:text-on-surface hover:bg-surface-container transition-colors cursor-pointer"
                  >
                    <span className="material-symbols-outlined text-[15px]">unfold_less</span>
                  </button>
                </div>
              </div>

              {/* Tasks Cards List */}
              <div className="p-2.5 flex-1 overflow-y-auto space-y-2.5 min-h-[100px]">
                {columnTasks.length === 0 ? (
                  <div className="h-32 flex flex-col items-center justify-center border-2 border-dashed border-outline-variant/30 rounded-xl text-outline/60 text-xs">
                    <span className="material-symbols-outlined text-[24px] mb-1 opacity-40">
                      drag_indicator
                    </span>
                    <span>{t('task:kanban.dropHere', 'Thả công việc vào đây')}</span>
                  </div>
                ) : (
                  columnTasks.map((task) => {
                    const draggable = canDrag(task);
                    const isDragging = draggingTaskId === task.id;

                    const priorityConfig = priorityBadges[task.priority];
                    const localizedPriority = t(
                      priorityConfig?.labelKey || 'task:priority.medium',
                      priorityConfig?.fallback || task.priority
                    );

                    return (
                      <div
                        key={task.id}
                        draggable={draggable}
                        onDragStart={(e) => handleDragStart(e, task)}
                        onDragEnd={handleDragEnd}
                        onClick={() => setSelectedTaskId(task.id)}
                        className={`group p-3.5 rounded-xl border bg-surface text-on-surface shadow-2xs hover:shadow-md transition-all duration-150 cursor-pointer relative select-none ${
                          isDragging
                            ? 'opacity-40 scale-95 border-dashed border-primary ring-2 ring-primary/20'
                            : 'border-outline-variant/50 hover:border-primary/50 hover:-translate-y-0.5'
                        } ${!draggable ? 'cursor-default' : ''}`}
                      >
                        {/* Top card bar: Badges (Priority, Reassign, Overdue) */}
                        <div className="flex items-center justify-between gap-1.5 mb-2">
                          <div className="flex flex-wrap items-center gap-1.5">
                            {/* Priority Badge */}
                            <span
                              className={`inline-flex items-center gap-0.5 px-2 py-0.5 rounded text-[10px] font-semibold border ${
                                priorityConfig?.color || 'bg-surface-container'
                              }`}
                            >
                              <span className="material-symbols-outlined text-[13px]">
                                {priorityConfig?.icon}
                              </span>
                              <span>{localizedPriority}</span>
                            </span>

                            {/* Overdue Badge */}
                            {isTaskOverdue(task) && (
                              <span className="inline-flex items-center gap-0.5 px-1.5 py-0.5 rounded text-[10px] font-bold bg-rose-500/10 text-rose-600 dark:text-rose-400 border border-rose-500/20">
                                <span className="material-symbols-outlined text-[12px]">schedule</span>
                                <span>{t('task:stats.overdue', 'Quá hạn')}</span>
                              </span>
                            )}

                            {/* Needs Reassignment Warning Badge */}
                            {task.needsReassignment && (
                              <span
                                title={t(
                                  'task:warnings.needsReassignment',
                                  'Người thực hiện cũ đã rời dự án: cần phân công lại'
                                )}
                                className="inline-flex items-center gap-0.5 px-1.5 py-0.5 rounded text-[10px] font-bold bg-rose-500/15 text-rose-700 dark:text-rose-300 border border-rose-500/30 animate-pulse"
                              >
                                <span className="material-symbols-outlined text-[12px]">person_off</span>
                                <span>{t('task:warnings.needsReassignmentBadge', 'Cần gán lại')}</span>
                              </span>
                            )}
                          </div>

                          {/* Drag handle icon */}
                          {draggable && (
                            <span
                              title={t('task:kanban.dragIndicatorTooltip', 'Kéo-thả để chuyển cột')}
                              className="material-symbols-outlined text-[16px] text-outline/40 group-hover:text-outline cursor-grab active:cursor-grabbing transition-colors"
                            >
                              drag_indicator
                            </span>
                          )}
                        </div>

                        {/* Title */}
                        <h4 className="text-xs font-semibold text-on-surface line-clamp-2 leading-relaxed mb-2 group-hover:text-primary transition-colors">
                          {task.title}
                        </h4>

                        {/* Labels / Sprint Info */}
                        <div className="flex flex-wrap items-center gap-1.5 mb-2.5">
                          {task.label && (
                            <span className="text-[10px] px-1.5 py-0.5 rounded bg-surface-container-high text-on-surface-variant font-medium">
                              #{task.label}
                            </span>
                          )}
                          {task.sprintName && (
                            <span className="text-[10px] px-1.5 py-0.5 rounded bg-secondary-container/30 text-secondary font-medium">
                              {task.sprintName}
                            </span>
                          )}
                        </div>

                        {/* Card Footer: Assignees, Subtasks progress, Dependency count */}
                        <div className="flex items-center justify-between pt-2 border-t border-outline-variant/30 text-[11px] text-outline">
                          {/* Assignees avatars */}
                          <div className="flex items-center -space-x-1.5 overflow-hidden max-w-[120px]">
                            {task.assignees && task.assignees.length > 0 ? (
                              task.assignees.slice(0, 3).map((a, i) => (
                                <div
                                  key={a.userId || i}
                                  title={a.fullName}
                                  className="w-5 h-5 rounded-full bg-primary/20 text-primary border border-surface flex items-center justify-center text-[9px] font-bold shrink-0"
                                >
                                  {a.avatarUrl ? (
                                    <img
                                      src={a.avatarUrl}
                                      alt={a.fullName}
                                      className="w-full h-full rounded-full object-cover"
                                    />
                                  ) : (
                                    a.fullName.charAt(0).toUpperCase()
                                  )}
                                </div>
                              ))
                            ) : (
                              <span className="text-[10px] text-outline/60 italic flex items-center gap-1">
                                <span className="material-symbols-outlined text-[13px]">person_outline</span>
                                {t('task:fields.noAssignee', 'Chưa có người nhận việc')}
                              </span>
                            )}
                            {task.assignees && task.assignees.length > 3 && (
                              <span className="w-5 h-5 rounded-full bg-surface-container-high text-on-surface-variant border border-surface flex items-center justify-center text-[9px] font-medium shrink-0">
                                +{task.assignees.length - 3}
                              </span>
                            )}
                          </div>

                          {/* Metrics: Subtasks, Dependencies, Deadline */}
                          <div className="flex items-center gap-2">
                            {task.totalSubtasks > 0 && (
                              <span
                                title={t('task:subtask.completedRatio', {
                                  done: task.doneSubtasks,
                                  total: task.totalSubtasks,
                                })}
                                className="flex items-center gap-0.5 text-[10px]"
                              >
                                <span className="material-symbols-outlined text-[13px]">
                                  check_box
                                </span>
                                <span>
                                  {task.doneSubtasks}/{task.totalSubtasks}
                                </span>
                              </span>
                            )}

                            {task.dependencyCount > 0 && (
                              <span
                                title={t('task:dependency.title', 'Ràng buộc phụ thuộc')}
                                className="flex items-center gap-0.5 text-[10px]"
                              >
                                <span className="material-symbols-outlined text-[13px]">
                                  link
                                </span>
                                <span>{task.dependencyCount}</span>
                              </span>
                            )}

                            {task.deadline && (
                              <span
                                title={`${t('task:fields.deadline', 'Hạn chót')}: ${task.deadline}`}
                                className={`flex items-center gap-0.5 text-[10px] ${
                                  isTaskOverdue(task)
                                    ? 'text-rose-600 dark:text-rose-400 font-bold'
                                    : ''
                                }`}
                              >
                                <span className="material-symbols-outlined text-[13px]">
                                  calendar_today
                                </span>
                                <span>
                                  {new Date(task.deadline).toLocaleDateString(
                                    isVi ? 'vi-VN' : 'en-US',
                                    {
                                      day: '2-digit',
                                      month: '2-digit',
                                    }
                                  )}
                                </span>
                              </span>
                            )}
                          </div>
                        </div>
                      </div>
                    );
                  })
                )}
              </div>
            </div>
          );
        })}
      </div>

      {/* Modals */}
      {isCreateModalOpen && (
        <CreateTaskModal
          isOpen={isCreateModalOpen}
          onClose={() => setIsCreateModalOpen(false)}
          projectId={projectId}
          sprints={sprintOptions}
          members={memberOptions}
          isPM={isPM}
          currentUserId={currentUserId || ''}
          defaultSprintId={
            selectedSprintFilter !== 'ALL' && selectedSprintFilter !== 'BACKLOG'
              ? selectedSprintFilter
              : null
          }
          onTaskCreated={(created) => {
            setIsCreateModalOpen(false);
            // Sự kiện WebSocket TASK_CREATED có thể đến trước phản hồi API: bỏ bản trùng id
            setTasks((prev) => [created, ...prev.filter((t) => t.id !== created.id)]);
            setAlertNotification({
              type: 'success',
              message: t('task:kanban.taskMovedSuccess', 'Tạo công việc mới thành công'),
            });
          }}
        />
      )}

      {selectedTaskId && (
        <TaskDetailModal
          taskId={selectedTaskId}
          isOpen={!!selectedTaskId}
          onClose={() => setSelectedTaskId(null)}
          displayMode="drawer"
          isPM={isPM}
          currentUserId={currentUserId || ''}
          isArchived={isArchived}
          sprints={sprintOptions}
          members={memberOptions}
          allProjectTasks={tasks}
          onTaskUpdated={() => {
            fetchTasksAndSprints();
          }}
          onTaskDeleted={() => {
            setSelectedTaskId(null);
            fetchTasksAndSprints();
          }}
        />
      )}
    </div>
  );
};
