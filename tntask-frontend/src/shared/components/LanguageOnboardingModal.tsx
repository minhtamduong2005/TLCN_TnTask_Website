import React, { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { AutumnLeafLogo } from './AutumnLeafLogo';

export const LanguageOnboardingModal: React.FC = () => {
  const { i18n, t } = useTranslation('common');
  const [visible, setVisible] = useState<boolean>(() => {
    return !localStorage.getItem('tntask_language');
  });

  const handleSelect = (lng: 'vi' | 'en') => {
    i18n.changeLanguage(lng);
    localStorage.setItem('tntask_language', lng);
    setVisible(false);
  };

  if (!visible) return null;

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center p-4 bg-black/60 backdrop-blur-sm animate-fade-in">
      <div className="w-full max-w-md bg-surface text-on-surface rounded-2xl border border-outline-variant/30 shadow-2xl p-6 md:p-8 flex flex-col items-center text-center relative overflow-hidden">
        {/* Subtle decorative aura */}
        <div
          aria-hidden="true"
          className="absolute -top-16 -right-16 w-36 h-36 rounded-full bg-primary/20 blur-2xl pointer-events-none"
        />
        <div
          aria-hidden="true"
          className="absolute -bottom-16 -left-16 w-36 h-36 rounded-full bg-secondary/20 blur-2xl pointer-events-none"
        />

        <div className="w-14 h-14 rounded-2xl bg-primary/10 flex items-center justify-center mb-4 text-primary shadow-sm">
          <AutumnLeafLogo className="w-8 h-8" />
        </div>

        <h3 className="text-xl font-bold tracking-tight text-on-surface mb-2">
          {t('language.selectTitle', 'Chọn ngôn ngữ của bạn / Choose your language')}
        </h3>

        <p className="text-sm text-on-surface-variant mb-6 max-w-sm">
          {t(
            'language.selectDescription',
            'Vui lòng chọn ngôn ngữ hiển thị ưa thích để trải nghiệm TnTask tốt nhất.'
          )}
        </p>

        <div className="w-full grid grid-cols-2 gap-3 mb-4">
          <button
            type="button"
            onClick={() => handleSelect('vi')}
            className={`flex flex-col items-center justify-center gap-2 p-4 rounded-xl border transition-all ${
              i18n.language.startsWith('vi')
                ? 'border-primary bg-primary/10 text-primary font-semibold shadow-sm'
                : 'border-outline-variant/50 hover:border-primary/50 hover:bg-surface-variant/30 text-on-surface'
            }`}
          >
            <span className="text-2xl" role="img" aria-label="Vietnam">
              🇻🇳
            </span>
            <span className="text-sm">Tiếng Việt</span>
          </button>

          <button
            type="button"
            onClick={() => handleSelect('en')}
            className={`flex flex-col items-center justify-center gap-2 p-4 rounded-xl border transition-all ${
              i18n.language.startsWith('en')
                ? 'border-primary bg-primary/10 text-primary font-semibold shadow-sm'
                : 'border-outline-variant/50 hover:border-primary/50 hover:bg-surface-variant/30 text-on-surface'
            }`}
          >
            <span className="text-2xl" role="img" aria-label="English">
              🇬🇧
            </span>
            <span className="text-sm">English</span>
          </button>
        </div>

        <button
          type="button"
          onClick={() => handleSelect((i18n.language.startsWith('en') ? 'en' : 'vi'))}
          className="w-full py-2.5 px-4 rounded-xl bg-primary text-on-primary font-medium text-sm hover:opacity-90 active:scale-[0.98] transition-all shadow-sm"
        >
          {t('language.continue', 'Tiếp tục / Continue')}
        </button>
      </div>
    </div>
  );
};
