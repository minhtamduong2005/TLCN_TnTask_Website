import React, { useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { ProjectSummary } from '@/features/project/types';
import { SprintSummary } from '@/features/sprint/types';
import { TaskItem } from '@/features/task/types';
import { AiMeetingSuggestion } from '@/features/meeting/types/meeting.types';
import { sprintApi } from '@/features/sprint/api/sprintApi';
import { taskApi } from '@/features/task/api/taskApi';
import { NEXT_QUICK_STATUS } from '@/shared/utils/taskStatusTransitions';
import { meetingApi } from '@/features/meeting/api/meetingApi';
import { SprintPulseWidget } from './SprintPulseWidget';
import { MyFocusTasksWidget } from './MyFocusTasksWidget';
import { AiSignalsRadarWidget } from './AiSignalsRadarWidget';
import { ActiveProjectsStrip } from './ActiveProjectsStrip';
import { extractErrorText } from '@/shared/utils/uiMessage';

interface BentoPulseDashboardProps {
  workspaceId: string;
  projects: ProjectSummary[];
  selectedProjectId: string | null;
  currentUserId?: string;
  onSelectProject: (projectId: string) => void;
  onNavigateTab: (nav: 'overview' | 'projects' | 'tasks' | 'board' | 'notes-and-chat' | 'meetings') => void;
  onOpenCreateTask: () => void;
  onOpenCreateProject: () => void;
}

export const BentoPulseDashboard: React.FC<BentoPulseDashboardProps> = ({
  workspaceId,
  projects,
  selectedProjectId,
  currentUserId,
  onSelectProject,
  onNavigateTab,
  onOpenCreateTask,
  onOpenCreateProject,
}) => {
  const { t } = useTranslation(['workspace', 'common', 'meeting', 'task']);
  const [activeSprint, setActiveSprint] = useState<SprintSummary | null>(null);
  const [projectTasks, setProjectTasks] = useState<TaskItem[]>([]);
  const [suggestions, setSuggestions] = useState<AiMeetingSuggestion[]>([]);

  // Target project to pull active metrics from
  const targetProject =
    projects.find((p) => p.id === selectedProjectId) || (projects.length > 0 ? projects[0] : null);

  useEffect(() => {
    let isMounted = true;
    const loadDashboardData = async () => {
      try {
        if (!targetProject) {
          if (isMounted) {
            setActiveSprint(null);
            setProjectTasks([]);
            setSuggestions([]);
          }
          return;
        }

        const [sprints, tasks] = await Promise.all([
          sprintApi.getProjectSprints(targetProject.id).catch(() => []),
          taskApi.getProjectTasks(targetProject.id).catch(() => []),
        ]);

        if (!isMounted) return;

        const active = sprints.find((s) => s.status === 'ACTIVE') || null;
        setActiveSprint(active);
        setProjectTasks(tasks || []);

        // #53: gợi ý AI của cuộc họp gần nhất có biên bản thuộc project đang chọn
        // (danh sách đã sắp scheduledTime giảm dần), không lấy theo cả workspace
        setSuggestions([]);
        try {
          const meetings = await meetingApi.getProjectMeetings(targetProject.id);
          // Phiên R4: bỏ qua biên bản đang tạo / lỗi / không có dữ liệu (chưa có gợi ý nào)
          const latestWithTranscript = meetings.find(
            (m) => m.hasTranscript && (!m.transcriptStatus || m.transcriptStatus === 'COMPLETED')
          );
          if (latestWithTranscript) {
            const aiItems = await meetingApi.getSuggestions(latestWithTranscript.id);
            if (isMounted) setSuggestions(aiItems || []);
          }
        } catch (err) {
          console.warn('Không tải được gợi ý AI của project:', err);
        }
      } catch (err) {
        console.error('Error loading bento dashboard metrics:', err);
      }
    };

    loadDashboardData();
    return () => {
      isMounted = false;
    };
  }, [workspaceId, targetProject]);

  const handleQuickToggleStatus = async (task: TaskItem) => {
    try {
      const nextStatus = NEXT_QUICK_STATUS[task.status];
      await taskApi.updateTaskStatus(task.id, { status: nextStatus });
      setProjectTasks((prev) =>
        prev.map((t) => (t.id === task.id ? { ...t, status: nextStatus } : t))
      );
    } catch (err) {
      console.error('Failed to toggle status:', err);
      alert(extractErrorText(err) ?? t('task:errors.statusChangeFailed', 'Không thể đổi trạng thái công việc'));
    }
  };

  const handleConvertSuggestion = async (suggestionId: string) => {
    try {
      await meetingApi.convertSuggestionToTask(suggestionId);
      setSuggestions((prev) =>
        prev.map((s) => (s.id === suggestionId ? { ...s, status: 'ACCEPTED' as const } : s))
      );
      // Reload tasks
      if (targetProject) {
        const updatedTasks = await taskApi.getProjectTasks(targetProject.id);
        setProjectTasks(updatedTasks);
      }
    } catch (err) {
      alert(
        extractErrorText(err) ??
          t('workspace:bento.aiSignals.convertError', 'Không thể chuyển đổi đề xuất thành task')
      );
    }
  };

  return (
    <div className="space-y-4 animate-fade-in">
      {/* Bento Grid Row 1: Asymmetric 4 : 5 : 3 Ratio */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-4 items-stretch">
        {/* Widget 1: Sprint Pulse (4 Cols) */}
        <div className="lg:col-span-4 min-h-[300px]">
          <SprintPulseWidget
            activeSprint={activeSprint}
            tasks={projectTasks}
            projectName={targetProject?.name}
            onGoToSprints={() => {
              if (targetProject) onSelectProject(targetProject.id);
              onNavigateTab('projects');
            }}
            onGoToBoard={() => {
              if (targetProject) onSelectProject(targetProject.id);
              onNavigateTab('board');
            }}
          />
        </div>

        {/* Widget 2: My Focus Tasks (5 Cols) */}
        <div className="lg:col-span-5 min-h-[300px]">
          <MyFocusTasksWidget
            tasks={projectTasks}
            currentUserId={currentUserId}
            onSelectTask={() => {
              onNavigateTab('tasks');
            }}
            onQuickToggleStatus={handleQuickToggleStatus}
            onGoToTasks={() => onNavigateTab('tasks')}
            onCreateTask={onOpenCreateTask}
          />
        </div>

        {/* Widget 3: AI Signals Radar (3 Cols) */}
        <div className="lg:col-span-3 min-h-[300px]">
          <AiSignalsRadarWidget
            suggestions={suggestions}
            onConvertSuggestion={handleConvertSuggestion}
            onGoToMeetings={() => onNavigateTab('meetings')}
          />
        </div>
      </div>

      {/* Bento Grid Row 2: Active Projects Strip (Full Width) */}
      <div>
        <ActiveProjectsStrip
          projects={projects}
          onSelectProject={(id) => {
            onSelectProject(id);
            onNavigateTab('projects');
          }}
          onCreateProject={onOpenCreateProject}
        />
      </div>
    </div>
  );
};
