import { TFunction } from 'i18next';

/**
 * Returns localized label for task status based on i18n
 * @param status - Task status string (e.g. 'TODO', 'IN_PROGRESS', 'REVIEW', 'DONE', 'BLOCKED')
 * @param t - i18next TFunction
 */
export const getTaskStatusLabel = (status: string, t: TFunction): string => {
  if (!status) return '';
  return t(`task.status.${status.toLowerCase()}`, { defaultValue: status });
};

/**
 * Returns localized label for task priority based on i18n
 * @param priority - Task priority string (e.g. 'LOW', 'MEDIUM', 'HIGH', 'URGENT')
 * @param t - i18next TFunction
 */
export const getTaskPriorityLabel = (priority: string, t: TFunction): string => {
  if (!priority) return '';
  return t(`task.priority.${priority.toLowerCase()}`, { defaultValue: priority });
};
