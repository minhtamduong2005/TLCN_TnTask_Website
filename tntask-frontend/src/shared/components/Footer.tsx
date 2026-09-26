import React from 'react';
import { Link } from 'react-router-dom';

export const Footer: React.FC = () => {
  return (
    <footer className="w-full max-w-[1080px] mx-auto px-gutter-sm lg:px-gutter-lg pb-space-lg pt-space-md flex flex-col sm:flex-row items-center justify-between gap-space-sm text-on-surface-variant text-label-md">
      <div className="flex items-center gap-space-xs">
        <span>© 2025 TnTask Inc.</span>
        <span>Mindful task architecture.</span>
      </div>
      <div className="flex items-center gap-space-md">
        <Link to="/privacy" className="hover:text-on-surface transition-colors">
          Privacy
        </Link>
        <span className="text-outline-variant">·</span>
        <Link to="/terms" className="hover:text-on-surface transition-colors">
          Terms
        </Link>
        <span className="text-outline-variant">·</span>
        <Link to="/security" className="hover:text-on-surface transition-colors">
          Security
        </Link>
      </div>
    </footer>
  );
};
