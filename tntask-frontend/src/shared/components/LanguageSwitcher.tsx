import React, { useState, useRef, useEffect } from 'react';
import { useTranslation } from 'react-i18next';

interface LanguageSwitcherProps {
  className?: string;
  showLabel?: boolean;
}

export const LanguageSwitcher: React.FC<LanguageSwitcherProps> = ({
  className = '',
  showLabel = true,
}) => {
  const { i18n } = useTranslation();
  const [isOpen, setIsOpen] = useState(false);
  const dropdownRef = useRef<HTMLDivElement>(null);

  const currentLang = i18n.language?.startsWith('en') ? 'en' : 'vi';

  const languages = [
    { code: 'vi', label: 'Tiếng Việt', flag: '🇻🇳', short: 'VI' },
    { code: 'en', label: 'English', flag: '🇬🇧', short: 'EN' },
  ] as const;

  const handleSelect = (code: 'vi' | 'en') => {
    i18n.changeLanguage(code);
    localStorage.setItem('tntask_language', code);
    setIsOpen(false);
  };

  useEffect(() => {
    const handleClickOutside = (event: MouseEvent) => {
      if (dropdownRef.current && !dropdownRef.current.contains(event.target as Node)) {
        setIsOpen(false);
      }
    };
    document.addEventListener('mousedown', handleClickOutside);
    return () => document.removeEventListener('mousedown', handleClickOutside);
  }, []);

  const activeOption = languages.find((l) => l.code === currentLang) || languages[0];

  return (
    <div className={`relative inline-block text-left ${className}`} ref={dropdownRef}>
      <button
        type="button"
        onClick={() => setIsOpen(!isOpen)}
        className="flex items-center gap-1.5 px-2.5 py-1.5 rounded-lg text-on-surface-variant hover:text-on-surface hover:bg-surface-variant/40 transition-colors text-label-md font-medium cursor-pointer"
        aria-haspopup="true"
        aria-expanded={isOpen}
      >
        <span className="material-symbols-outlined text-[18px]">language</span>
        <span className="text-xs">{activeOption.flag}</span>
        {showLabel && <span>{activeOption.short}</span>}
        <span className="material-symbols-outlined text-[14px] opacity-70">
          {isOpen ? 'expand_less' : 'expand_more'}
        </span>
      </button>

      {isOpen && (
        <div className="absolute right-0 mt-1 w-36 rounded-xl bg-surface border border-outline-variant/30 shadow-lg py-1 z-50 backdrop-blur-md animate-fade-in">
          {languages.map((lng) => (
            <button
              key={lng.code}
              type="button"
              onClick={() => handleSelect(lng.code)}
              className={`w-full text-left px-3 py-2 text-xs flex items-center justify-between transition-colors ${
                currentLang === lng.code
                  ? 'bg-primary/10 text-primary font-semibold'
                  : 'text-on-surface hover:bg-surface-variant/40'
              }`}
            >
              <div className="flex items-center gap-2">
                <span>{lng.flag}</span>
                <span>{lng.label}</span>
              </div>
              {currentLang === lng.code && (
                <span className="material-symbols-outlined text-[16px] text-primary">check</span>
              )}
            </button>
          ))}
        </div>
      )}
    </div>
  );
};
