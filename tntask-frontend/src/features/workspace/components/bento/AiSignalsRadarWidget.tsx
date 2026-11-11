import React from 'react';
import { useTranslation } from 'react-i18next';
import { AiMeetingSuggestion, SignalType } from '@/features/meeting/types/meeting.types';

// #28: DECISION và RISK chỉ để ghi nhận, không chuyển thành task
const CONVERTIBLE_TYPES = ['ACTION_ITEM', 'REQUIREMENT', 'BLOCKER', 'DEPENDENCY'];

interface AiSignalsRadarWidgetProps {
  suggestions: AiMeetingSuggestion[];
  onConvertSuggestion?: (suggestionId: string) => void;
  onGoToMeetings: () => void;
}

export const AiSignalsRadarWidget: React.FC<AiSignalsRadarWidgetProps> = ({
  suggestions,
  onConvertSuggestion,
  onGoToMeetings,
}) => {
  const { t } = useTranslation(['workspace', 'common', 'meeting']);
  const recentItems = suggestions.slice(0, 3);

  const getSignalBadge = (type: SignalType) => {
    switch (type) {
      case 'ACTION_ITEM':
        return {
          label: t('workspace:bento.aiSignals.actionItem', 'Hành động'),
          bg: 'bg-emerald-500/10 text-emerald-700 border-emerald-500/20',
          icon: 'bolt',
        };
      case 'DECISION':
        return {
          label: t('workspace:bento.aiSignals.decision', 'Quyết định'),
          bg: 'bg-blue-500/10 text-blue-700 border-blue-500/20',
          icon: 'verified',
        };
      case 'RISK':
      case 'BLOCKER':
        return {
          label: t('workspace:bento.aiSignals.risk', 'Rủi ro'),
          bg: 'bg-rose-500/10 text-rose-700 border-rose-500/20',
          icon: 'crisis_alert',
        };
      case 'REQUIREMENT':
        return {
          label: t('workspace:bento.aiSignals.requirement', 'Yêu cầu'),
          bg: 'bg-amber-500/10 text-amber-700 border-amber-500/20',
          icon: 'assignment',
        };
      default:
        return {
          label: t('workspace:bento.aiSignals.note', 'Ghi chú'),
          bg: 'bg-surface-container text-outline border-outline-variant/30',
          icon: 'note',
        };
    }
  };

  return (
    <div className="bento-card p-5 flex flex-col justify-between h-full group">
      {/* Header */}
      <div>
        <div className="flex items-center justify-between mb-3">
          <div className="flex items-center gap-2">
            <span className="material-symbols-outlined text-[18px] text-amber-600">
              psychology
            </span>
            <span className="text-xs font-mono font-semibold tracking-wider text-outline uppercase">
              {t('workspace:bento.aiSignals.tag', 'AI Meeting Signals')}
            </span>
          </div>
          <span className="text-[10px] px-1.5 py-0.5 rounded font-mono font-semibold bg-amber-500/10 text-amber-700">
            {t('workspace:bento.aiSignals.groupsCount', '6 Nhóm Tín Hiệu')}
          </span>
        </div>

        <h3 className="text-lg font-bold text-on-surface tracking-tight">
          {t('workspace:bento.aiSignals.title', 'Trí tuệ Cuộc họp')}
        </h3>
        <p className="text-xs text-outline mt-0.5 leading-relaxed">
          {t('workspace:bento.aiSignals.subtitle', 'Tín hiệu và đề xuất hành động trích xuất từ biên bản thoại')}
        </p>
      </div>

      {/* Signal Items */}
      <div className="my-3 space-y-2 flex-1">
        {recentItems.length === 0 ? (
          <div className="h-full min-h-[140px] flex flex-col items-center justify-center p-4 rounded-xl bg-surface-container-low/40 border border-outline-variant/20 text-center">
            <span className="material-symbols-outlined text-[28px] text-amber-600/70 mb-1">
              speech_to_text
            </span>
            <p className="text-xs font-medium text-on-surface">
              {t('workspace:bento.aiSignals.emptyTitle', 'Chưa có tín hiệu họp gần đây')}
            </p>
            <p className="text-[11px] text-outline mt-0.5">
              {t('workspace:bento.aiSignals.emptyDesc', 'Tạo phòng họp hoặc nhập biên bản thoại để AI tự động trích xuất tín hiệu.')}
            </p>
          </div>
        ) : (
          recentItems.map((item) => {
            const badge = getSignalBadge(item.type);
            const isAccepted = item.status === 'ACCEPTED';
            return (
              <div
                key={item.id}
                className="p-2.5 rounded-xl bg-surface-container-low/50 hover:bg-surface-container border border-outline-variant/20 flex flex-col gap-1.5 transition-all"
              >
                <div className="flex items-center justify-between gap-2">
                  <span
                    className={`inline-flex items-center gap-1 px-1.5 py-0.5 rounded text-[10px] font-semibold border ${badge.bg}`}
                  >
                    <span className="material-symbols-outlined text-[12px]">{badge.icon}</span>
                    <span>{badge.label}</span>
                  </span>

                  {isAccepted ? (
                    <span className="text-[10px] text-emerald-600 font-medium flex items-center gap-0.5">
                      <span className="material-symbols-outlined text-[12px]">check_circle</span>
                      {t('workspace:bento.aiSignals.converted', 'Đã tạo task')}
                    </span>
                  ) : item.status !== 'PENDING' || !CONVERTIBLE_TYPES.includes(item.type) ? null : !item.canReview ? (
                    <span className="text-[10px] text-outline italic">
                      {t('workspace:bento.aiSignals.awaitingManagerReview', 'Chờ PM duyệt')}
                    </span>
                  ) : onConvertSuggestion ? (
                    <button
                      type="button"
                      onClick={() => onConvertSuggestion(item.id)}
                      className="text-[10px] font-semibold text-primary hover:underline flex items-center gap-0.5 cursor-pointer motion-press"
                    >
                      <span className="material-symbols-outlined text-[12px]">add</span>
                      {t('workspace:bento.aiSignals.convertCta', 'Tạo Task')}
                    </button>
                  ) : null}
                </div>

                <p className="text-xs text-on-surface line-clamp-2 leading-relaxed">
                  {item.title || item.description}
                </p>
              </div>
            );
          })
        )}
      </div>

      {/* Footer link */}
      <div className="pt-3 border-t border-outline-variant/20 flex items-center justify-between text-xs">
        <span className="text-outline font-mono">
          {suggestions.length} {t('common:tasks', 'tín hiệu')}
        </span>
        <button
          type="button"
          onClick={onGoToMeetings}
          className="text-primary font-medium hover:underline inline-flex items-center gap-1 cursor-pointer motion-press"
        >
          <span>{t('workspace:bento.aiSignals.viewMeetings', 'Xem chi tiết biên bản họp')}</span>
          <span className="material-symbols-outlined text-[14px]">east</span>
        </button>
      </div>
    </div>
  );
};
