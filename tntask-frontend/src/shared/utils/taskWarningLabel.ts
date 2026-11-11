import { TFunction } from 'i18next';

interface TaskWarningSource {
  warningCode?: string | null;
  warningParams?: Record<string, string> | null;
  warningMessage?: string | null;
}

/**
 * #23: Dịch cảnh báo mềm khi đổi trạng thái task (BR-TASK-03, BR-TASK-04) theo warningCode.
 * Mã lạ hoặc không có mã thì dùng warningMessage của backend.
 */
export const taskWarningLabel = (t: TFunction, source: TaskWarningSource | null | undefined): string | null => {
  if (!source) return null;
  const params = source.warningParams || {};
  switch (source.warningCode) {
    case 'DEPENDENCIES_NOT_DONE':
      return t('task:warnings.dependenciesNotDone', {
        deps: params.deps || '',
        defaultValue: 'Lưu ý: công việc phụ thuộc [{{deps}}] chưa hoàn thành.',
      });
    case 'SUBTASKS_NOT_DONE':
      return t('task:warnings.subtasksNotDone', {
        count: Number(params.count || 0),
        defaultValue: 'Công việc này vẫn còn {{count}} việc con chưa hoàn thành.',
      });
    default:
      return source.warningMessage || null;
  }
};
