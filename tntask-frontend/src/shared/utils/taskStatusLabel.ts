import { TFunction } from 'i18next';

/**
 * Returns localized label for task status based on i18n
 * @param status - Task status string (e.g. 'TODO', 'IN_PROGRESS', 'REVIEW', 'DONE', 'BLOCKED')
 * @param t - i18next TFunction
 */
export const getTaskStatusLabel = (status: string, t: TFunction): string => {
  if (!status) return '';
  const key = status.toLowerCase().replace(/[\s-]+/g, '_');
  return t(`task:status.${key}`, { defaultValue: status });
};

/**
 * Returns localized label for task priority based on i18n
 * @param priority - Task priority string (e.g. 'LOW', 'MEDIUM', 'HIGH', 'URGENT')
 * @param t - i18next TFunction
 */
export const getTaskPriorityLabel = (priority: string, t: TFunction): string => {
  if (!priority) return '';
  const key = priority.toLowerCase().replace(/[\s-]+/g, '_');
  return t(`task:priority.${key}`, { defaultValue: priority });
};

/**
 * Returns localized label for workspace role based on i18n
 * @param role - Workspace role string (e.g. 'OWNER', 'PROJECT_MANAGER', 'PROJECT_MEMBER')
 * @param t - i18next TFunction
 */
export const getWorkspaceRoleLabel = (role: string, t: TFunction): string => {
  if (!role) return '';
  return t(`workspace:switcher.role.${role}`, { defaultValue: role });
};

/**
 * Returns localized label for member status based on i18n
 * @param status - Member status string (e.g. 'ACTIVE', 'REMOVED')
 * @param t - i18next TFunction
 */
export const getMemberStatusLabel = (status: string, t: TFunction): string => {
  if (!status) return '';
  return t(`workspace:status.${status}`, { defaultValue: status });
};

/**
 * Returns localized label for workspace invitation status based on i18n
 * @param status - Invitation status string (e.g. 'PENDING', 'ACCEPTED', 'REJECTED', 'EXPIRED')
 * @param t - i18next TFunction
 */
export const getInvitationStatusLabel = (status: string, t: TFunction): string => {
  if (!status) return '';
  return t(`workspace:invitationStatus.${status}`, { defaultValue: status });
};
