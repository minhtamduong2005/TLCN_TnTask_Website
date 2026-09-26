import React from 'react';
import { Link } from 'react-router-dom';
import { AutumnLeafLogo } from './AutumnLeafLogo';

interface HeaderProps {
  showBackHome?: boolean;
}

export const Header: React.FC<HeaderProps> = ({ showBackHome = true }) => {
  return (
    <header className="w-full max-w-[1080px] mx-auto px-gutter-sm lg:px-gutter-lg pt-space-lg flex items-center justify-between">
      <Link
        to="/"
        className="flex items-center gap-space-xs text-primary font-medium text-headline-md tracking-tight hover:opacity-80 transition-opacity"
      >
        <AutumnLeafLogo className="w-5 h-5 drop-shadow-xs" />
        <span>TnTask</span>
      </Link>
      <div className="flex items-center gap-space-md">
        <div className="flex items-center gap-space-xs text-on-surface-variant font-medium text-label-md cursor-pointer hover:text-on-surface transition-colors">
          <span className="material-symbols-outlined text-[16px]">language</span>
          <span>VI</span>
        </div>
        {showBackHome && (
          <Link
            to="/"
            className="flex items-center gap-space-xs text-on-surface-variant font-medium text-label-md hover:text-on-surface transition-colors"
          >
            <span className="material-symbols-outlined text-[16px]">arrow_back</span>
            <span>Trang chủ</span>
          </Link>
        )}
      </div>
    </header>
  );
};
