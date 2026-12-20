import React, { useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { dashboardApi } from '../api/dashboardApi';
import { AiDashboardInsights } from '../types';
import { extractErrorText } from '@/shared/utils/uiMessage';

interface AiInsightsSectionProps {
  projectId: string;
  selectedSprintId?: string;
}

export const AiInsightsSection: React.FC<AiInsightsSectionProps> = ({
  projectId,
  selectedSprintId,
}) => {
  const { t, i18n } = useTranslation(['project', 'common']);
  // Bản phân tích AI được tạo và lưu riêng theo ngôn ngữ giao diện (vi | en)
  const aiLang = i18n.language?.toLowerCase().startsWith('en') ? 'en' : 'vi';
  const [insights, setInsights] = useState<AiDashboardInsights | null>(null);
  const [isFetchingSaved, setIsFetchingSaved] = useState(true);
  const [isLoading, setIsLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [copied, setCopied] = useState(false);

  useEffect(() => {
    let isMounted = true;
    setIsFetchingSaved(true);
    setError(null);

    dashboardApi
      .getLatestAiInsights(projectId, selectedSprintId, aiLang)
      .then((saved) => {
        if (isMounted) setInsights(saved);
      })
      .catch((err) => {
        console.error('[AiInsights] Failed to load latest saved insight:', err);
      })
      .finally(() => {
        if (isMounted) setIsFetchingSaved(false);
      });

    return () => {
      isMounted = false;
    };
  }, [projectId, selectedSprintId, aiLang]);

  const handleGenerate = async () => {
    setIsLoading(true);
    setError(null);
    try {
      const data = await dashboardApi.getAiInsights(projectId, selectedSprintId, aiLang);
      setInsights(data);
    } catch (err) {
      console.error('[AiInsights] Failed to generate:', err);
      setError(
        extractErrorText(err) ??
          t('project:aiInsights.error', 'Không thể tạo bản phân tích AI lúc này.')
      );
    } finally {
      setIsLoading(false);
    }
  };

  const handleCopy = () => {
    if (!insights) return;
    const bullets = (items: string[]) => items.map((item) => `- ${item}`).join('\n');
    const text =
      `${t('project:aiInsights.copyHeader', '=== BÁO CÁO ĐÁNH GIÁ TIẾN ĐỘ AI (TNTASK) ===')}\n` +
      `${t('project:aiInsights.copyStatus', 'Trạng thái')}: ${insights.evaluationTone}\n` +
      `${t('project:aiInsights.copyOverview', 'Tổng quan')}: ${insights.summary}\n\n` +
      `${t('project:aiInsights.strengthsTitle', 'Điểm tích cực')}:\n${bullets(insights.strengths)}\n\n` +
      `${t('project:aiInsights.risksTitle', 'Rủi ro & Điểm nghẽn')}:\n${bullets(insights.risks)}\n\n` +
      `${t('project:aiInsights.recsTitle', 'Khuyến nghị hành động')}:\n${bullets(insights.recommendations)}\n`;

    navigator.clipboard.writeText(text);
    setCopied(true);
    setTimeout(() => setCopied(false), 2000);
  };

  const getToneBadge = (tone: string) => {
    switch (tone) {
      case 'ON_TRACK':
        return (
          <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-bold bg-emerald-500/10 text-emerald-600 dark:text-emerald-400 border border-emerald-500/30">
            <span className="w-2 h-2 rounded-full bg-emerald-500" />
            <span>{t('project:aiInsights.toneOnTrack', 'Đúng tiến độ (On Track)')}</span>
          </span>
        );
      case 'AT_RISK':
        return (
          <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-bold bg-amber-500/10 text-amber-600 dark:text-amber-400 border border-amber-500/30">
            <span className="w-2 h-2 rounded-full bg-amber-500 animate-pulse" />
            <span>{t('project:aiInsights.toneAtRisk', 'Cần chú ý (At Risk)')}</span>
          </span>
        );
      case 'CRITICAL':
      default:
        return (
          <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-bold bg-rose-500/10 text-rose-600 dark:text-rose-400 border border-rose-500/30">
            <span className="w-2 h-2 rounded-full bg-rose-500 animate-pulse" />
            <span>{t('project:aiInsights.toneCritical', 'Nguy cơ trễ hạn (Critical)')}</span>
          </span>
        );
    }
  };

  return (
    <div className="p-6 sm:p-7 rounded-3xl bg-gradient-to-br from-surface to-surface-container-lowest border border-outline-variant/40 shadow-xs relative overflow-hidden">
      {/* Decorative background glow */}
      <div className="absolute top-0 right-0 w-80 h-80 bg-primary/5 rounded-full blur-3xl pointer-events-none -mr-20 -mt-20" />

      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 pb-5 border-b border-outline-variant/20 relative z-10">
        <div className="flex items-start sm:items-center gap-3.5">
          <div className="w-12 h-12 rounded-2xl bg-gradient-to-tr from-primary/20 via-indigo-500/20 to-purple-500/20 text-primary flex items-center justify-center shrink-0 border border-primary/20 shadow-xs">
            <span className="material-symbols-outlined text-[26px]">auto_awesome</span>
          </div>
          <div>
            <div className="flex items-center gap-2">
              <h3 className="text-base sm:text-lg font-bold text-on-surface">
                {t('project:aiInsights.title', 'AI Nhận xét & Đánh giá Tiến độ')}
              </h3>
              <span className="px-2 py-0.5 rounded-md text-[10px] font-bold bg-primary/10 text-primary uppercase tracking-wider">
                AI Copilot
              </span>
            </div>
            <p className="text-xs text-on-surface-variant">
              {t(
                'project:aiInsights.subtitle',
                'Tổng hợp và diễn giải tự nhiên các chỉ số định lượng của dự án (SRS FR-AI-25)'
              )}
            </p>
          </div>
        </div>

        <div className="flex items-center gap-2 self-start sm:self-auto">
          {insights && (
            <button
              type="button"
              onClick={handleCopy}
              className="px-3 py-1.5 rounded-xl border border-outline-variant/40 hover:bg-surface-container text-on-surface-variant hover:text-on-surface text-xs font-semibold flex items-center gap-1.5 transition-colors motion-press"
            >
              <span className="material-symbols-outlined text-[15px]">
                {copied ? 'done' : 'content_copy'}
              </span>
              <span>{copied ? t('common:copied', 'Đã chép') : t('common:copy', 'Sao chép')}</span>
            </button>
          )}

          <button
            type="button"
            onClick={handleGenerate}
            disabled={isLoading || isFetchingSaved}
            className="px-4 py-2 rounded-xl bg-primary hover:bg-primary/90 text-on-primary text-xs font-semibold flex items-center gap-2 shadow-xs transition-colors motion-press disabled:opacity-50"
          >
            <span className={`material-symbols-outlined text-[16px] ${isLoading ? 'animate-spin' : ''}`}>
              {isLoading ? 'progress_activity' : 'psychology'}
            </span>
            <span>
              {isLoading
                ? t('project:aiInsights.analyzing', 'Đang phân tích...')
                : insights
                ? t('project:aiInsights.regenerate', 'Phân tích lại')
                : t('project:aiInsights.generate', 'Phân tích tiến độ bằng AI')}
            </span>
          </button>
        </div>
      </div>

      {/* Body content */}
      <div className="pt-5 relative z-10">
        {error && (
          <div className="p-4 rounded-2xl bg-error-container/20 border border-error/30 text-error text-xs flex items-center gap-2.5 mb-4">
            <span className="material-symbols-outlined text-[18px]">error</span>
            <span>{error}</span>
          </div>
        )}

        {isLoading ? (
          <div className="py-10 flex flex-col items-center justify-center gap-3 text-center">
            <div className="w-12 h-12 rounded-full border-3 border-primary/20 border-t-primary animate-spin" />
            <p className="text-xs font-medium text-on-surface">
              {t('project:aiInsights.loadingTitle', 'Trợ lý AI đang tổng hợp số liệu và phân tích nhịp độ...')}
            </p>
            <p className="text-[11px] text-on-surface-variant max-w-sm">
              {t(
                'project:aiInsights.loadingDesc',
                'Đang đối soát số lượng Task To Do, In Progress, Review, Done, Blocked và tình trạng trễ hạn.'
              )}
            </p>
          </div>
        ) : isFetchingSaved ? (
          <div className="py-6 flex items-center justify-center gap-2 text-xs text-on-surface-variant">
            <span className="material-symbols-outlined text-[18px] animate-spin text-primary">
              progress_activity
            </span>
            <span>{t('project:aiInsights.loadingSaved', 'Đang tải bản phân tích gần nhất...')}</span>
          </div>
        ) : insights ? (
          <div className="space-y-5 animate-fade-in">
            {/* Tone & Summary banner */}
            <div className="p-4.5 rounded-2xl bg-surface-container-low border border-outline-variant/30 flex flex-col sm:flex-row sm:items-center justify-between gap-4">
              <div className="flex-1 space-y-1">
                <div className="flex flex-wrap items-center gap-x-3 gap-y-1">
                  <span className="text-[10px] font-bold text-on-surface-variant uppercase tracking-wider">
                    {t('project:aiInsights.summaryLabel', 'Đánh giá tổng quan')}
                  </span>
                  {insights.generatedAt && (
                    <span className="text-[11px] text-on-surface-variant inline-flex items-center gap-1">
                      <span className="material-symbols-outlined text-[13px]">schedule</span>
                      <span>
                        {t('project:aiInsights.generatedAt', {
                          time: new Date(insights.generatedAt).toLocaleString(),
                          defaultValue: `Cập nhật lúc ${new Date(insights.generatedAt).toLocaleString()}`,
                        })}
                      </span>
                    </span>
                  )}
                </div>
                <p className="text-xs sm:text-sm text-on-surface font-medium leading-relaxed">
                  {insights.summary}
                </p>
              </div>
              <div className="shrink-0 self-start sm:self-center">
                {getToneBadge(insights.evaluationTone)}
              </div>
            </div>

            {/* 3 Columns for Strengths, Risks, Recommendations */}
            <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
              {/* Strengths */}
              <div className="p-4 rounded-2xl bg-emerald-500/5 border border-emerald-500/20 flex flex-col gap-2.5">
                <div className="flex items-center gap-2 text-emerald-600 dark:text-emerald-400 font-bold text-xs">
                  <span className="material-symbols-outlined text-[18px]">check_circle</span>
                  <span>{t('project:aiInsights.strengthsTitle', 'Điểm tích cực')}</span>
                </div>
                <ul className="space-y-1.5 flex-1">
                  {insights.strengths.map((s, idx) => (
                    <li key={idx} className="text-xs text-on-surface/90 flex items-start gap-1.5">
                      <span className="text-emerald-500 font-bold">•</span>
                      <span>{s}</span>
                    </li>
                  ))}
                </ul>
              </div>

              {/* Risks & Blockers */}
              <div className="p-4 rounded-2xl bg-amber-500/5 border border-amber-500/20 flex flex-col gap-2.5">
                <div className="flex items-center gap-2 text-amber-600 dark:text-amber-400 font-bold text-xs">
                  <span className="material-symbols-outlined text-[18px]">warning</span>
                  <span>{t('project:aiInsights.risksTitle', 'Rủi ro & Điểm nghẽn')}</span>
                </div>
                <ul className="space-y-1.5 flex-1">
                  {insights.risks.map((r, idx) => (
                    <li key={idx} className="text-xs text-on-surface/90 flex items-start gap-1.5">
                      <span className="text-amber-500 font-bold">•</span>
                      <span>{r}</span>
                    </li>
                  ))}
                </ul>
              </div>

              {/* Recommendations */}
              <div className="p-4 rounded-2xl bg-indigo-500/5 border border-indigo-500/20 flex flex-col gap-2.5">
                <div className="flex items-center gap-2 text-indigo-600 dark:text-indigo-400 font-bold text-xs">
                  <span className="material-symbols-outlined text-[18px]">tips_and_updates</span>
                  <span>{t('project:aiInsights.recsTitle', 'Khuyến nghị hành động')}</span>
                </div>
                <ul className="space-y-1.5 flex-1">
                  {insights.recommendations.map((rec, idx) => (
                    <li key={idx} className="text-xs text-on-surface/90 flex items-start gap-1.5">
                      <span className="text-indigo-500 font-bold">•</span>
                      <span>{rec}</span>
                    </li>
                  ))}
                </ul>
              </div>
            </div>
          </div>
        ) : (
          <div className="py-6 px-4 rounded-2xl bg-surface-container-lowest border border-dashed border-outline-variant/40 flex flex-col sm:flex-row items-center justify-between gap-4 text-center sm:text-left">
            <div className="flex items-center gap-3">
              <span className="material-symbols-outlined text-[32px] text-primary/70">
                insights
              </span>
              <div>
                <h4 className="text-xs font-bold text-on-surface">
                  {t('project:aiInsights.emptyTitle', 'Chưa có phân tích tiến độ nào cho phạm vi này')}
                </h4>
                <p className="text-[11px] text-on-surface-variant">
                  {t(
                    'project:aiInsights.emptyDesc',
                    'Nhấn nút bên cạnh để Trợ lý AI đọc số liệu và tổng hợp báo cáo nhận xét khách quan.'
                  )}
                </p>
              </div>
            </div>
            <button
              type="button"
              onClick={handleGenerate}
              className="px-4 py-2 rounded-xl bg-primary/10 hover:bg-primary/20 text-primary text-xs font-semibold flex items-center gap-1.5 transition-colors motion-press shrink-0"
            >
              <span className="material-symbols-outlined text-[15px]">play_arrow</span>
              <span>{t('project:aiInsights.startAnalyze', 'Bắt đầu phân tích')}</span>
            </button>
          </div>
        )}
      </div>
    </div>
  );
};
