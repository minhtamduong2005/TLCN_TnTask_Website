import React from 'react';

interface AutumnLeafLogoProps {
  className?: string;
  size?: number;
}

export const AutumnLeafLogo: React.FC<AutumnLeafLogoProps> = ({ className = 'w-6 h-6', size }) => {
  return (
    <svg
      viewBox="0 0 100 100"
      style={size ? { width: size, height: size } : undefined}
      className={`inline-block shrink-0 ${className}`}
      aria-label="TnTask Autumn Leaf Logo"
    >
      <defs>
        <linearGradient id="autumnLeafLogoGrad" x1="0%" y1="0%" x2="100%" y2="100%">
          <stop offset="0%" stopColor="#c0392b" />
          <stop offset="48%" stopColor="#e67e22" />
          <stop offset="100%" stopColor="#f39c12" />
        </linearGradient>
      </defs>
      {/* 5-Lobed Japanese Autumn Maple Leaf */}
      <path
        d="M50 8 C52 18, 56 22, 64 16 C63 25, 71 27, 82 23 C76 31, 85 36, 94 37 C84 43, 85 52, 90 60 C78 57, 75 64, 76 75 C67 67, 63 71, 62 82 C56 74, 53 74, 51 86 L49 86 C47 74, 44 74, 38 82 C37 71, 33 67, 24 75 C25 64, 22 57, 10 60 C15 52, 16 43, 6 37 C15 36, 24 31, 18 23 C29 27, 37 25, 36 16 C44 22, 48 18, 50 8 Z"
        fill="url(#autumnLeafLogoGrad)"
      />
      {/* Stem */}
      <path d="M50 85 Q49 94 43 98" stroke="#7e2a1d" strokeWidth="3.5" strokeLinecap="round" fill="none" />
      {/* Veins */}
      <path
        d="M50 84 L50 25 M50 65 L72 38 M50 65 L28 38 M50 75 L70 60 M50 75 L30 60"
        stroke="#fef08a"
        strokeWidth="1.5"
        strokeOpacity="0.7"
        strokeLinecap="round"
        fill="none"
      />
    </svg>
  );
};
