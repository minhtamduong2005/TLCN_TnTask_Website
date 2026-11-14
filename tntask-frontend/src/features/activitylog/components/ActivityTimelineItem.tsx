import React from 'react';
import { useTranslation } from 'react-i18next';
import {
  CheckCircle2,
  Clock,
  Edit3,
  Flag,
  Layers,
  Play,
  PlusCircle,
  Sparkles,
  Trash2,
  UserCheck,
  UserMinus,
  UserPlus,
  Archive,
  ArchiveRestore,
  FileText,
  FolderPlus,
  Video,
  VideoOff,
} from 'lucide-react';
import { ActivityAction, ActivityLogItem } from '../types';
import { getActivityActionLabel } from '@/shared/utils/activityActionLabel';
import { formatRelativeTime } from '@/shared/utils/relativeTime';
import { getDateLocale } from '@/shared/utils/dateLocale';

interface ActivityTimelineItemProps {
  item: ActivityLogItem;
  compact?: boolean;
}

export const ActivityTimelineItem: React.FC<ActivityTimelineItemProps> = ({
  item,
  compact = false,
}) => {
  const { t, i18n } = useTranslation(['activitylog', 'common']);
  const getActionConfig = (action: ActivityAction) => {
    switch (action) {
      case 'TASK_CREATED':
        return {
          icon: <PlusCircle className="w-4 h-4 text-emerald-600 dark:text-emerald-400" />,
          bgColor: 'bg-emerald-50 dark:bg-emerald-950/40 border-emerald-200 dark:border-emerald-800/40',
          textColor: 'text-emerald-700 dark:text-emerald-300',
        };
      case 'TASK_UPDATED':
        return {
          icon: <Edit3 className="w-4 h-4 text-blue-600 dark:text-blue-400" />,
          bgColor: 'bg-blue-50 dark:bg-blue-950/40 border-blue-200 dark:border-blue-800/40',
          textColor: 'text-blue-700 dark:text-blue-300',
        };
      case 'TASK_STATUS_CHANGED':
        return {
          icon: <CheckCircle2 className="w-4 h-4 text-amber-600 dark:text-amber-400" />,
          bgColor: 'bg-amber-50 dark:bg-amber-950/40 border-amber-200 dark:border-amber-800/40',
          textColor: 'text-amber-700 dark:text-amber-300',
        };
      case 'TASK_ASSIGNED':
      case 'TASK_UNASSIGNED':
        return {
          icon: <UserCheck className="w-4 h-4 text-cyan-600 dark:text-cyan-400" />,
          bgColor: 'bg-cyan-50 dark:bg-cyan-950/40 border-cyan-200 dark:border-cyan-800/40',
          textColor: 'text-cyan-700 dark:text-cyan-300',
        };
      case 'TASK_DELETED':
        return {
          icon: <Trash2 className="w-4 h-4 text-rose-600 dark:text-rose-400" />,
          bgColor: 'bg-rose-50 dark:bg-rose-950/40 border-rose-200 dark:border-rose-800/40',
          textColor: 'text-rose-700 dark:text-rose-300',
        };
      case 'SUBTASK_CREATED':
      case 'SUBTASK_STATUS_CHANGED':
      case 'SUBTASK_DELETED':
        return {
          icon: <Layers className="w-4 h-4 text-indigo-600 dark:text-indigo-400" />,
          bgColor: 'bg-indigo-50 dark:bg-indigo-950/40 border-indigo-200 dark:border-indigo-800/40',
          textColor: 'text-indigo-700 dark:text-indigo-300',
        };
      case 'SPRINT_CREATED':
        return {
          icon: <Flag className="w-4 h-4 text-purple-600 dark:text-purple-400" />,
          bgColor: 'bg-purple-50 dark:bg-purple-950/40 border-purple-200 dark:border-purple-800/40',
          textColor: 'text-purple-700 dark:text-purple-300',
        };
      case 'SPRINT_STARTED':
        return {
          icon: <Play className="w-4 h-4 text-green-600 dark:text-green-400" />,
          bgColor: 'bg-green-50 dark:bg-green-950/40 border-green-200 dark:border-green-800/40',
          textColor: 'text-green-700 dark:text-green-300',
        };
      case 'SPRINT_COMPLETED':
        return {
          icon: <CheckCircle2 className="w-4 h-4 text-emerald-600 dark:text-emerald-400" />,
          bgColor: 'bg-emerald-50 dark:bg-emerald-950/40 border-emerald-200 dark:border-emerald-800/40',
          textColor: 'text-emerald-700 dark:text-emerald-300',
        };
      case 'SPRINT_DELETED':
        return {
          icon: <Trash2 className="w-4 h-4 text-rose-600 dark:text-rose-400" />,
          bgColor: 'bg-rose-50 dark:bg-rose-950/40 border-rose-200 dark:border-rose-800/40',
          textColor: 'text-rose-700 dark:text-rose-300',
        };
      case 'MEMBER_ADDED':
        return {
          icon: <UserPlus className="w-4 h-4 text-teal-600 dark:text-teal-400" />,
          bgColor: 'bg-teal-50 dark:bg-teal-950/40 border-teal-200 dark:border-teal-800/40',
          textColor: 'text-teal-700 dark:text-teal-300',
        };
      case 'MEMBER_ROLE_CHANGED':
        return {
          icon: <UserCheck className="w-4 h-4 text-orange-600 dark:text-orange-400" />,
          bgColor: 'bg-orange-50 dark:bg-orange-950/40 border-orange-200 dark:border-orange-800/40',
          textColor: 'text-orange-700 dark:text-orange-300',
        };
      case 'MEMBER_REMOVED':
        return {
          icon: <UserMinus className="w-4 h-4 text-red-600 dark:text-red-400" />,
          bgColor: 'bg-red-50 dark:bg-red-950/40 border-red-200 dark:border-red-800/40',
          textColor: 'text-red-700 dark:text-red-300',
        };
      case 'AI_PROPOSAL_CONFIRMED':
        return {
          icon: <Sparkles className="w-4 h-4 text-fuchsia-600 dark:text-fuchsia-400" />,
          bgColor: 'bg-fuchsia-50 dark:bg-fuchsia-950/40 border-fuchsia-200 dark:border-fuchsia-800/40',
          textColor: 'text-fuchsia-700 dark:text-fuchsia-300',
        };
      case 'SPRINT_UPDATED':
        return {
          icon: <Edit3 className="w-4 h-4 text-sky-600 dark:text-sky-400" />,
          bgColor: 'bg-sky-50 dark:bg-sky-950/40 border-sky-200 dark:border-sky-800/40',
          textColor: 'text-sky-700 dark:text-sky-300',
        };
      case 'AI_PROPOSAL_REJECTED':
        return {
          icon: <Sparkles className="w-4 h-4 text-slate-600 dark:text-slate-400" />,
          bgColor: 'bg-slate-50 dark:bg-slate-950/40 border-slate-200 dark:border-slate-800/40',
          textColor: 'text-slate-700 dark:text-slate-300',
        };
      case 'PROJECT_CREATED':
        return {
          icon: <FolderPlus className="w-4 h-4 text-emerald-600 dark:text-emerald-400" />,
          bgColor: 'bg-emerald-50 dark:bg-emerald-950/40 border-emerald-200 dark:border-emerald-800/40',
          textColor: 'text-emerald-700 dark:text-emerald-300',
        };
      case 'PROJECT_UPDATED':
        return {
          icon: <Edit3 className="w-4 h-4 text-sky-600 dark:text-sky-400" />,
          bgColor: 'bg-sky-50 dark:bg-sky-950/40 border-sky-200 dark:border-sky-800/40',
          textColor: 'text-sky-700 dark:text-sky-300',
        };
      case 'PROJECT_ARCHIVED':
        return {
          icon: <Archive className="w-4 h-4 text-amber-600 dark:text-amber-400" />,
          bgColor: 'bg-amber-50 dark:bg-amber-950/40 border-amber-200 dark:border-amber-800/40',
          textColor: 'text-amber-700 dark:text-amber-300',
        };
      case 'PROJECT_UNARCHIVED':
        return {
          icon: <ArchiveRestore className="w-4 h-4 text-emerald-600 dark:text-emerald-400" />,
          bgColor: 'bg-emerald-50 dark:bg-emerald-950/40 border-emerald-200 dark:border-emerald-800/40',
          textColor: 'text-emerald-700 dark:text-emerald-300',
        };
      case 'PROJECT_DELETED':
        return {
          icon: <Trash2 className="w-4 h-4 text-red-600 dark:text-red-400" />,
          bgColor: 'bg-red-50 dark:bg-red-950/40 border-red-200 dark:border-red-800/40',
          textColor: 'text-red-700 dark:text-red-300',
        };
      case 'MEETING_CREATED':
        return {
          icon: <Video className="w-4 h-4 text-indigo-600 dark:text-indigo-400" />,
          bgColor: 'bg-indigo-50 dark:bg-indigo-950/40 border-indigo-200 dark:border-indigo-800/40',
          textColor: 'text-indigo-700 dark:text-indigo-300',
        };
      case 'MEETING_UPDATED':
        return {
          icon: <Edit3 className="w-4 h-4 text-indigo-600 dark:text-indigo-400" />,
          bgColor: 'bg-indigo-50 dark:bg-indigo-950/40 border-indigo-200 dark:border-indigo-800/40',
          textColor: 'text-indigo-700 dark:text-indigo-300',
        };
      case 'MEETING_STARTED':
        return {
          icon: <Play className="w-4 h-4 text-indigo-600 dark:text-indigo-400" />,
          bgColor: 'bg-indigo-50 dark:bg-indigo-950/40 border-indigo-200 dark:border-indigo-800/40',
          textColor: 'text-indigo-700 dark:text-indigo-300',
        };
      case 'MEETING_CANCELLED':
        return {
          icon: <VideoOff className="w-4 h-4 text-slate-600 dark:text-slate-400" />,
          bgColor: 'bg-slate-50 dark:bg-slate-950/40 border-slate-200 dark:border-slate-800/40',
          textColor: 'text-slate-700 dark:text-slate-300',
        };
      case 'MEETING_ENDED':
        return {
          icon: <VideoOff className="w-4 h-4 text-indigo-600 dark:text-indigo-400" />,
          bgColor: 'bg-indigo-50 dark:bg-indigo-950/40 border-indigo-200 dark:border-indigo-800/40',
          textColor: 'text-indigo-700 dark:text-indigo-300',
        };
      case 'MEETING_TRANSCRIPT_SUBMITTED':
        return {
          icon: <FileText className="w-4 h-4 text-indigo-600 dark:text-indigo-400" />,
          bgColor: 'bg-indigo-50 dark:bg-indigo-950/40 border-indigo-200 dark:border-indigo-800/40',
          textColor: 'text-indigo-700 dark:text-indigo-300',
        };
      default:
        return {
          icon: <Clock className="w-4 h-4 text-outline" />,
          bgColor: 'bg-surface-container-high border-outline-variant/30',
          textColor: 'text-on-surface-variant',
        };
    }
  };

  const formatTimestamp = (dateStr: string) =>
    formatRelativeTime(dateStr, t, getDateLocale(i18n.language), {
      hour: '2-digit',
      minute: '2-digit',
      day: '2-digit',
      month: '2-digit',
      year: 'numeric',
    });

  const config = getActionConfig(item.action);
  const badgeText = getActivityActionLabel(item.action, t);

  return (
    <div className={`relative flex gap-3 text-left ${compact ? 'py-2.5' : 'py-3.5'} group transition-all`}>
      {/* Icon badge */}
      <div className="relative z-10 flex-shrink-0">
        <div
          className={`w-8 h-8 rounded-full flex items-center justify-center border shadow-xs transition-transform group-hover:scale-105 ${config.bgColor}`}
        >
          {config.icon}
        </div>
      </div>

      {/* Content */}
      <div className="flex-1 min-w-0">
        <div className="flex flex-wrap items-center gap-1.5 text-xs">
          <span className="font-semibold text-on-surface">
            {item.userName || t('activitylog:timeline.unknownUser', 'Thành viên')}
          </span>
          <span className={`px-2 py-0.5 rounded-full font-medium border text-[11px] ${config.bgColor} ${config.textColor}`}>
            {badgeText}
          </span>
          <span className="text-outline text-[11px] ml-auto whitespace-nowrap">
            {formatTimestamp(item.timestamp)}
          </span>
        </div>

        <p className="mt-1 text-xs text-on-surface-variant break-words leading-relaxed">
          {item.description}
        </p>

        {item.resourceName && !item.description.includes(item.resourceName) && (
          <div className="mt-1 text-[11px] font-medium text-primary">
            {t('activitylog:timeline.target', 'Đối tượng: {{name}}', { name: item.resourceName })}
          </div>
        )}
      </div>
    </div>
  );
};
