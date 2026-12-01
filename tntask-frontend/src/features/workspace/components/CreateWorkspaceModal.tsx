import React, { useState } from 'react';
import { createPortal } from 'react-dom';
import { useTranslation } from 'react-i18next';
import { useWorkspace } from '../hooks/useWorkspace';
import { extractErrorText } from '@/shared/utils/uiMessage';

interface CreateWorkspaceModalProps {
  isOpen: boolean;
  onClose: () => void;
  onSuccess?: (workspaceId: string) => void;
}

export const CreateWorkspaceModal: React.FC<CreateWorkspaceModalProps> = ({
  isOpen,
  onClose,
  onSuccess,
}) => {
  const { t } = useTranslation(['workspace', 'common']);
  const { createWorkspace } = useWorkspace();

  const [name, setName] = useState('');
  const [description, setDescription] = useState('');
  const [avatarUrl, setAvatarUrl] = useState('');
  const [isLoading, setIsLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  if (!isOpen) return null;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!name.trim()) return;

    setIsLoading(true);
    setError(null);
    try {
      const created = await createWorkspace({
        name: name.trim(),
        description: description.trim() || undefined,
        avatarUrl: avatarUrl.trim() || undefined,
      });
      setName('');
      setDescription('');
      setAvatarUrl('');
      onSuccess?.(created.id);
      onClose();
    } catch (err) {
      setError(extractErrorText(err) ?? t('workspace:createModal.createError', 'Không thể tạo không gian làm việc'));
    } finally {
      setIsLoading(false);
    }
  };

  // Render ra body để không bị thanh bên (có transform/backdrop-filter) làm hẹp và lệch vị trí
  return createPortal(
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/60 backdrop-blur-sm animate-fade-in">
      <div className="w-full max-w-lg bg-surface text-on-surface rounded-2xl border border-outline-variant/30 shadow-2xl p-6 relative overflow-hidden">
        {/* Header */}
        <div className="flex items-center justify-between mb-4 pb-3 border-b border-outline-variant/30">
          <div className="flex items-center gap-3">
            <div className="w-10 h-10 rounded-xl bg-primary/10 text-primary flex items-center justify-center">
              <span className="material-symbols-outlined text-[22px]">domain</span>
            </div>
            <div>
              <h3 className="text-lg font-semibold text-on-surface">
                {t('workspace:createModal.title', 'Tạo Không gian làm việc mới')}
              </h3>
              <p className="text-xs text-on-surface-variant">
                {t('workspace:createModal.subtitle', 'Khởi tạo môi trường làm việc tập trung')}
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={onClose}
            className="p-1 rounded-lg hover:bg-surface-variant/40 text-on-surface-variant transition-colors"
          >
            <span className="material-symbols-outlined text-[20px]">close</span>
          </button>
        </div>

        {/* Form */}
        <form onSubmit={handleSubmit} className="flex flex-col gap-4">
          <div>
            <label className="block text-xs font-medium text-on-surface mb-1">
              {t('workspace:createModal.nameLabel', 'Tên Không gian làm việc')}{' '}
              <span className="text-primary">*</span>
            </label>
            <input
              type="text"
              required
              minLength={2}
              maxLength={255}
              value={name}
              onChange={(e) => setName(e.target.value)}
              placeholder={t('workspace:createModal.namePlaceholder', 'Ví dụ: TnTask Core Engineering')}
              className="w-full h-10 px-3 rounded-lg border border-outline-variant/60 bg-surface-container-lowest text-on-surface text-sm focus:outline-none focus:border-primary transition-colors"
            />
          </div>

          <div>
            <label className="block text-xs font-medium text-on-surface mb-1">
              {t('workspace:createModal.descriptionLabel', 'Mô tả')}
            </label>
            <textarea
              rows={3}
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              placeholder={t('workspace:createModal.descriptionPlaceholder', 'Mục tiêu và phạm vi làm việc của nhóm...')}
              className="w-full p-3 rounded-lg border border-outline-variant/60 bg-surface-container-lowest text-on-surface text-sm focus:outline-none focus:border-primary transition-colors resize-none"
            />
          </div>

          {error && (
            <div className="p-2.5 rounded-lg bg-error-container text-on-error-container text-xs flex items-center gap-2">
              <span className="material-symbols-outlined text-[16px]">error</span>
              <span>{error}</span>
            </div>
          )}

          <div className="flex items-center justify-end gap-2 pt-2">
            <button
              type="button"
              disabled={isLoading}
              onClick={onClose}
              className="px-4 py-2 text-xs font-medium text-on-surface-variant hover:bg-surface-variant/40 rounded-lg transition-colors"
            >
              {t('common:actions.cancel', 'Hủy')}
            </button>
            <button
              type="submit"
              disabled={isLoading || !name.trim()}
              className="px-5 py-2 text-xs font-medium bg-primary text-on-primary rounded-lg hover:opacity-90 active:scale-[0.98] transition-all shadow-sm flex items-center gap-1.5 disabled:opacity-50"
            >
              {isLoading && (
                <span className="material-symbols-outlined text-[16px] animate-spin">
                  progress_activity
                </span>
              )}
              <span>
                {isLoading
                  ? t('workspace:createModal.submitting', 'Đang khởi tạo...')
                  : t('workspace:createModal.submit', 'Tạo Không gian làm việc')}
              </span>
            </button>
          </div>
        </form>
      </div>
    </div>,
    document.body,
  );
};
