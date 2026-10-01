import React, { useState } from 'react';
import { Link } from 'react-router-dom';
import { useTranslation } from 'react-i18next';
import { authApi } from '@/features/auth/api/authApi';
import { AutumnLeafLogo } from '@/shared/components/AutumnLeafLogo';
import { LanguageSwitcher } from '@/shared/components/LanguageSwitcher';

export const LandingPage: React.FC = () => {
  const { t } = useTranslation(['landing', 'common']);
  const [isMenuOpen, setIsMenuOpen] = useState(false);
  const isAuthenticated = authApi.isAuthenticated();
  const currentUser = authApi.getStoredUser();

  return (
    <div className="min-h-screen bg-background text-on-surface font-sans selection:bg-secondary-container selection:text-on-secondary-fixed-variant flex flex-col relative overflow-x-hidden">
      {/* Ambient Organic Breathing Auras (Zen Motion Layers) */}
      <div className="pointer-events-none fixed inset-0 z-0 overflow-hidden">
        {/* 1. Top Center Golden Terracotta Aura */}
        <div
          aria-hidden="true"
          style={{
            background: 'radial-gradient(ellipse 60% 60% at 50% 35%, rgba(240, 125, 75, 0.6) 0%, rgba(248, 170, 115, 0.38) 45%, rgba(255, 215, 185, 0.15) 70%, transparent 85%)',
          }}
          className="absolute -top-[160px] left-1/2 w-[1100px] h-[700px] rounded-full blur-2xl animate-ambient-top"
        />
        {/* 2. Middle-Left Morning Sun Aura */}
        <div
          aria-hidden="true"
          style={{
            background: 'radial-gradient(circle at 45% 45%, rgba(235, 115, 65, 0.48) 0%, rgba(246, 175, 125, 0.3) 50%, transparent 75%)',
          }}
          className="absolute top-[30%] -left-[160px] w-[700px] h-[700px] rounded-full blur-2xl animate-ambient-mid"
        />
        {/* 3. Bottom-Right Warm Clay Aura */}
        <div
          aria-hidden="true"
          style={{
            background: 'radial-gradient(circle at 55% 55%, rgba(225, 130, 80, 0.52) 0%, rgba(248, 190, 145, 0.3) 50%, transparent 80%)',
          }}
          className="absolute -bottom-[100px] -right-[100px] w-[800px] h-[650px] rounded-full blur-2xl animate-ambient-bottom"
        />
      </div>

      {/* Falling Autumn Leaves (Zen Autumn Atmosphere - Top Right Corner) */}
      <div
        aria-hidden="true"
        className="pointer-events-none fixed top-0 right-0 w-[450px] h-[650px] z-30 overflow-hidden"
      >
        {/* SVG Gradient Definitions for Botanical Autumn Leaves */}
        <svg className="absolute w-0 h-0 pointer-events-none" aria-hidden="true">
          <defs>
            {/* 1. Scarlet Maple Gradient */}
            <linearGradient id="mapleRedGrad" x1="0%" y1="0%" x2="100%" y2="100%">
              <stop offset="0%" stopColor="#c0392b" />
              <stop offset="45%" stopColor="#e67e22" />
              <stop offset="100%" stopColor="#f39c12" />
            </linearGradient>
            {/* 2. Golden Amber Ginkgo Gradient */}
            <linearGradient id="ginkgoGoldGrad" x1="0%" y1="0%" x2="100%" y2="100%">
              <stop offset="0%" stopColor="#f1c40f" />
              <stop offset="65%" stopColor="#e67e22" />
              <stop offset="100%" stopColor="#d35400" />
            </linearGradient>
            {/* 3. Russet Oak Gradient */}
            <linearGradient id="oakRussetGrad" x1="0%" y1="0%" x2="0%" y2="100%">
              <stop offset="0%" stopColor="#e67e22" />
              <stop offset="55%" stopColor="#ba4a00" />
              <stop offset="100%" stopColor="#7e340d" />
            </linearGradient>
          </defs>
        </svg>

        {/* Leaf 1: Red Japanese Maple Leaf (Lá Phong Đỏ Momiji) */}
        <div
          style={{ animationDelay: '0s' }}
          className="absolute -top-10 right-20 animate-leaf-1"
        >
          <svg className="w-8 h-8 drop-shadow-md" viewBox="0 0 100 100">
            <path
              d="M50 8 C52 18, 56 22, 64 16 C63 25, 71 27, 82 23 C76 31, 85 36, 94 37 C84 43, 85 52, 90 60 C78 57, 75 64, 76 75 C67 67, 63 71, 62 82 C56 74, 53 74, 51 86 L49 86 C47 74, 44 74, 38 82 C37 71, 33 67, 24 75 C25 64, 22 57, 10 60 C15 52, 16 43, 6 37 C15 36, 24 31, 18 23 C29 27, 37 25, 36 16 C44 22, 48 18, 50 8 Z"
              fill="url(#mapleRedGrad)"
            />
            <path d="M50 85 Q49 94 43 98" stroke="#7e2a1d" strokeWidth="3" strokeLinecap="round" fill="none" />
            <path d="M50 84 L50 25 M50 65 L72 38 M50 65 L28 38 M50 75 L70 60 M50 75 L30 60" stroke="#fef08a" strokeWidth="1.2" strokeOpacity="0.6" strokeLinecap="round" fill="none" />
          </svg>
        </div>

        {/* Leaf 2: Golden Ginkgo Fan Leaf (Lá Ngân Hạnh Vàng) */}
        <div
          style={{ animationDelay: '3.4s' }}
          className="absolute -top-8 right-44 animate-leaf-2"
        >
          <svg className="w-7 h-7 drop-shadow-md" viewBox="0 0 100 100">
            <path
              d="M48 65 C48 65, 20 50, 15 28 C28 20, 42 22, 48 30 C54 22, 68 20, 81 28 C76 50, 48 65, 48 65 Z"
              fill="url(#ginkgoGoldGrad)"
            />
            <path d="M48 65 Q46 80 38 92" stroke="#b45309" strokeWidth="2.5" strokeLinecap="round" fill="none" />
            <path d="M48 65 L24 26 M48 65 L36 23 M48 65 L48 31 M48 65 L60 23 M48 65 L72 26" stroke="#fef3c7" strokeWidth="1" strokeOpacity="0.7" strokeLinecap="round" fill="none" />
          </svg>
        </div>

        {/* Leaf 3: Golden Russet Oak Leaf (Lá Sồi Mùa Thu) */}
        <div
          style={{ animationDelay: '6.8s' }}
          className="absolute -top-10 right-28 animate-leaf-3"
        >
          <svg className="w-8 h-8 drop-shadow-md" viewBox="0 0 100 100">
            <path
              d="M50 10 C56 16, 68 14, 70 24 C64 28, 76 34, 75 44 C67 46, 74 54, 71 64 C64 65, 66 74, 58 78 C54 80, 52 85, 50 85 C48 85, 46 80, 42 78 C34 74, 36 65, 29 64 C26 54, 33 46, 25 44 C24 34, 36 28, 30 24 C32 14, 44 16, 50 10 Z"
              fill="url(#oakRussetGrad)"
            />
            <path d="M50 85 Q49 92 46 96" stroke="#451a03" strokeWidth="2.5" strokeLinecap="round" fill="none" />
            <path d="M50 84 L50 20 M50 40 L65 32 M50 40 L35 32 M50 55 L65 48 M50 55 L35 48 M50 70 L62 65 M50 70 L38 65" stroke="#fde68a" strokeWidth="1" strokeOpacity="0.6" strokeLinecap="round" fill="none" />
          </svg>
        </div>

        {/* Leaf 4: Mini Japanese Maple (Lá Phong Nhỏ) */}
        <div
          style={{ animationDelay: '1.9s' }}
          className="absolute -top-6 right-64 animate-leaf-1"
        >
          <svg className="w-6 h-6 drop-shadow-sm" viewBox="0 0 100 100">
            <path
              d="M50 8 C52 18, 56 22, 64 16 C63 25, 71 27, 82 23 C76 31, 85 36, 94 37 C84 43, 85 52, 90 60 C78 57, 75 64, 76 75 C67 67, 63 71, 62 82 C56 74, 53 74, 51 86 L49 86 C47 74, 44 74, 38 82 C37 71, 33 67, 24 75 C25 64, 22 57, 10 60 C15 52, 16 43, 6 37 C15 36, 24 31, 18 23 C29 27, 37 25, 36 16 C44 22, 48 18, 50 8 Z"
              fill="url(#mapleRedGrad)"
            />
            <path d="M50 85 Q49 94 43 98" stroke="#7e2a1d" strokeWidth="3" strokeLinecap="round" fill="none" />
            <path d="M50 84 L50 25 M50 65 L72 38 M50 65 L28 38" stroke="#fef08a" strokeWidth="1.2" strokeOpacity="0.6" strokeLinecap="round" fill="none" />
          </svg>
        </div>

        {/* Leaf 5: Mini Ginkgo Fan (Lá Ngân Hạnh Nhỏ) */}
        <div
          style={{ animationDelay: '8.6s' }}
          className="absolute -top-6 right-80 animate-leaf-2"
        >
          <svg className="w-5 h-5 drop-shadow-sm" viewBox="0 0 100 100">
            <path
              d="M48 65 C48 65, 20 50, 15 28 C28 20, 42 22, 48 30 C54 22, 68 20, 81 28 C76 50, 48 65, 48 65 Z"
              fill="url(#ginkgoGoldGrad)"
            />
            <path d="M48 65 Q46 80 38 92" stroke="#b45309" strokeWidth="2.5" strokeLinecap="round" fill="none" />
          </svg>
        </div>
      </div>

      {/* Navigation Header */}
      <header className="sticky top-0 z-40 w-full bg-background/80 backdrop-blur-md border-b border-outline-variant/30">
        <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 h-16 sm:h-20 flex items-center justify-between">
          {/* Brand Logo */}
          <Link
            to="/"
            className="flex items-center gap-2.5 text-primary hover:opacity-90 transition-opacity motion-press"
          >
            <div className="w-9 h-9 rounded-lg bg-surface-container flex items-center justify-center text-primary shadow-2xs border border-outline-variant/40">
              <AutumnLeafLogo className="w-5 h-5 drop-shadow-xs" />
            </div>
            <div className="flex flex-col">
              <span
                style={{ fontFamily: '"Playfair Display", Georgia, serif' }}
                className="text-xl sm:text-2xl font-bold tracking-normal text-primary leading-normal"
              >
                TnTask
              </span>
              <span className="text-[10px] uppercase tracking-widest text-secondary font-medium mt-0.5">
                Workspace
              </span>
            </div>
          </Link>

          {/* Center Navigation Links (Desktop) */}
          <nav className="hidden md:flex items-center gap-8 font-label-md text-label-md text-on-surface-variant">
            <a href="#features" className="hover:text-primary transition-colors">
              {t('landing:nav.features')}
            </a>
            <a href="#workflow" className="hover:text-primary transition-colors">
              {t('landing:nav.workflow')}
            </a>
            <a href="#principles" className="hover:text-primary transition-colors">
              {t('landing:nav.principles')}
            </a>
            <Link to="/workspace" className="hover:text-primary transition-colors">
              {t('landing:nav.demo')}
            </Link>
          </nav>

          {/* Right Action CTAs */}
          <div className="flex items-center gap-2 sm:gap-3">
            <LanguageSwitcher showLabel={false} />

            {isAuthenticated ? (
              <Link
                to="/workspace"
                className="flex items-center gap-2 px-4 py-2 rounded-full bg-primary text-on-primary hover:bg-primary-container font-label-md text-label-md transition-all motion-press shadow-sm"
              >
                <span>{t('landing:nav.goToWorkspace')}</span>
                <span className="material-symbols-outlined text-[18px]">arrow_forward</span>
              </Link>
            ) : (
              <>
                <Link
                  to="/login"
                  className="px-3.5 py-1.5 text-on-surface-variant hover:text-on-surface hover:bg-surface-container rounded-lg font-label-md text-label-md transition-all motion-press"
                >
                  {t('landing:nav.signIn')}
                </Link>
                <Link
                  to="/register"
                  className="flex items-center gap-1.5 px-4 py-2 rounded-full bg-primary text-on-primary hover:bg-primary-container font-label-md text-label-md transition-all motion-press shadow-2xs"
                >
                  <span>{t('landing:nav.getStarted')}</span>
                  <span className="material-symbols-outlined text-[16px]">arrow_forward</span>
                </Link>
              </>
            )}

            {/* Mobile Menu Toggle */}
            <button
              type="button"
              onClick={() => setIsMenuOpen(!isMenuOpen)}
              className="md:hidden p-2 rounded-lg text-on-surface-variant hover:bg-surface-container"
              aria-label="Toggle navigation menu"
            >
              <span className="material-symbols-outlined text-[22px]">
                {isMenuOpen ? 'close' : 'menu'}
              </span>
            </button>
          </div>
        </div>

        {/* Mobile Navigation Dropdown */}
        {isMenuOpen && (
          <div className="md:hidden bg-surface-container-lowest border-b border-outline-variant/40 px-4 py-4 space-y-3 animate-fade-in-down">
            <a
              href="#features"
              onClick={() => setIsMenuOpen(false)}
              className="block py-2 text-body-md text-on-surface hover:text-primary"
            >
              {t('landing:nav.features')}
            </a>
            <a
              href="#workflow"
              onClick={() => setIsMenuOpen(false)}
              className="block py-2 text-body-md text-on-surface hover:text-primary"
            >
              {t('landing:nav.workflow')}
            </a>
            <a
              href="#principles"
              onClick={() => setIsMenuOpen(false)}
              className="block py-2 text-body-md text-on-surface hover:text-primary"
            >
              {t('landing:nav.principles')}
            </a>
            <Link
              to="/workspace"
              onClick={() => setIsMenuOpen(false)}
              className="block py-2 text-body-md text-primary font-medium"
            >
              {t('landing:nav.tryWorkspaceNow')}
            </Link>
            <div className="pt-2 border-t border-outline-variant/30 flex items-center justify-between">
              <span className="text-body-sm text-outline">Ngôn ngữ / Language:</span>
              <LanguageSwitcher showLabel={true} />
            </div>
          </div>
        )}
      </header>

      {/* Main Content */}
      <main className="flex-1 flex flex-col items-center relative z-10">
        {/* HERO SECTION */}
        <section className="w-full max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 pt-12 sm:pt-20 pb-16 sm:pb-24 flex flex-col items-center text-center">
          {/* Top Ambient Pill Badge */}
          <div className="inline-flex items-center gap-2 px-3.5 py-1.5 rounded-full bg-surface-container border border-outline-variant/50 text-secondary font-label-sm text-label-sm mb-4 shadow-2xs animate-fade-in-up">
            <span className="material-symbols-outlined text-[16px] text-secondary">spa</span>
            <span>{t('landing:hero.badge')}</span>
          </div>

          {/* Hero Main Headline */}
          <h1
            style={{ fontFamily: '"Playfair Display", Georgia, serif' }}
            className="text-4xl sm:text-6xl lg:text-7xl font-bold tracking-normal text-primary max-w-4xl mb-8 animate-fade-in-up stagger-1"
          >
            <span className="block leading-[1.3] pb-3 sm:pb-4">
              {t('landing:hero.titleLine1')}
            </span>
            <span className="block leading-[0.5]">
              <span
                style={{ fontFamily: '"Playfair Display", Georgia, serif' }}
                className="text-secondary font-normal italic"
              >
                {t('landing:hero.titleLine2Italic')}
              </span>{' '}
              {t('landing:hero.titleLine2Normal')}
            </span>
          </h1>

          {/* Subtitle */}
          <p className="font-sans text-body-lg sm:text-title-md text-on-surface-variant max-w-2xl leading-relaxed mb-10 animate-fade-in-up stagger-2">
            {t('landing:hero.subtitle')}
          </p>

          {/* Action Button Row */}
          <div className="flex flex-col sm:flex-row items-center gap-4 w-full sm:w-auto mb-14 animate-fade-in-up stagger-3">
            {isAuthenticated ? (
              <Link
                to="/workspace"
                className="w-full sm:w-auto flex items-center justify-center gap-2.5 px-8 py-3.5 rounded-full bg-primary text-on-primary hover:bg-primary-container font-label-lg text-label-lg transition-all motion-press shadow-md"
              >
                <span>{t('landing:hero.ctaAuth', { name: currentUser?.fullName || '' })}</span>
                <span className="material-symbols-outlined text-[20px]">arrow_forward</span>
              </Link>
            ) : (
              <>
                <Link
                  to="/register"
                  className="w-full sm:w-auto flex items-center justify-center gap-2.5 px-8 py-3.5 rounded-full bg-primary text-on-primary hover:bg-primary-container font-label-lg text-label-lg transition-all motion-press shadow-md"
                >
                  <span>{t('landing:hero.ctaFree')}</span>
                  <span className="material-symbols-outlined text-[20px]">arrow_forward</span>
                </Link>
                <Link
                  to="/workspace"
                  className="w-full sm:w-auto flex items-center justify-center gap-2 px-6 py-3.5 rounded-full bg-surface-container-low hover:bg-surface-container border border-outline-variant/60 text-on-surface font-label-lg text-label-lg transition-all motion-press"
                >
                  <span className="material-symbols-outlined text-[20px] text-secondary">visibility</span>
                  <span>{t('landing:hero.ctaDemo')}</span>
                </Link>
              </>
            )}
          </div>

          {/* Social Proof Stats */}
          <div className="flex flex-wrap items-center justify-center gap-6 sm:gap-10 text-on-surface-variant font-label-md text-label-md pt-4 border-t border-outline-variant/30 w-full max-w-xl animate-fade-in-up stagger-4">
            <div className="flex items-center gap-2">
              <span className="text-primary font-bold text-headline-sm">100%</span>
              <span>{t('landing:hero.statIndependent')}</span>
            </div>
            <div className="hidden sm:block w-1.5 h-1.5 rounded-full bg-outline-variant" />
            <div className="flex items-center gap-2">
              <span className="text-primary font-bold text-headline-sm">4.9/5</span>
              <span>{t('landing:hero.statExperience')}</span>
            </div>
          </div>

          {/* HERO WORKSPACE PREVIEW MOCKUP */}
          <div className="w-full mt-12 sm:mt-16 relative">
            <div className="relative rounded-2xl overflow-hidden shadow-2xl border border-outline-variant/60 bg-surface-container-lowest p-2 sm:p-4 max-w-5xl mx-auto group motion-card">
              {/* Fake Window Bar */}
              <div className="flex items-center justify-between px-3 py-2 border-b border-outline-variant/30 bg-surface-container-low rounded-t-xl mb-3">
                <div className="flex items-center gap-1.5">
                  <div className="w-3 h-3 rounded-full bg-error/70" />
                  <div className="w-3 h-3 rounded-full bg-amber-400/70" />
                  <div className="w-3 h-3 rounded-full bg-green-500/70" />
                </div>
                <div className="flex items-center gap-2 px-3 py-1 rounded bg-surface text-outline font-label-sm text-[11px] border border-outline-variant/30">
                  <span className="material-symbols-outlined text-[13px]">lock</span>
                  <span>tntask.dev/workspace/acme-project</span>
                </div>
                <div className="w-12" />
              </div>

              {/* Mockup Workspace Screen */}
              <div className="bg-background rounded-lg p-4 sm:p-6 text-left grid grid-cols-1 md:grid-cols-3 gap-4">
                {/* Mock Card 1 */}
                <div className="p-4 rounded-xl bg-surface-container-lowest border border-outline-variant/40 shadow-xs">
                  <div className="flex items-center justify-between mb-3">
                    <span className="px-2 py-0.5 rounded text-[11px] font-medium bg-secondary-container text-on-secondary-container">
                      {t('landing:mockup.inProgress')}
                    </span>
                    <span className="material-symbols-outlined text-outline text-[16px]">more_horiz</span>
                  </div>
                  <h4 className="font-body-md font-medium text-on-surface mb-1">
                    {t('landing:mockup.card1Title')}
                  </h4>
                  <p className="font-label-sm text-outline mb-3">
                    {t('landing:mockup.card1Desc')}
                  </p>
                  <div className="flex items-center justify-between text-label-sm text-on-surface-variant pt-2 border-t border-outline-variant/20">
                    <span className="flex items-center gap-1">
                      <span className="material-symbols-outlined text-[14px]">calendar_today</span>
                      {t('landing:mockup.today')}
                    </span>
                    <span className="w-6 h-6 rounded-full bg-primary text-on-primary flex items-center justify-center text-[10px] font-bold">
                      TN
                    </span>
                  </div>
                </div>

                {/* Mock Card 2 */}
                <div className="p-4 rounded-xl bg-surface-container-lowest border border-outline-variant/40 shadow-xs">
                  <div className="flex items-center justify-between mb-3">
                    <span className="px-2 py-0.5 rounded text-[11px] font-medium bg-surface-container text-primary">
                      {t('landing:mockup.highPriority')}
                    </span>
                    <span className="material-symbols-outlined text-outline text-[16px]">more_horiz</span>
                  </div>
                  <h4 className="font-body-md font-medium text-on-surface mb-1">
                    {t('landing:mockup.card2Title')}
                  </h4>
                  <p className="font-label-sm text-outline mb-3">
                    {t('landing:mockup.card2Desc')}
                  </p>
                  <div className="flex items-center justify-between text-label-sm text-on-surface-variant pt-2 border-t border-outline-variant/20">
                    <span className="flex items-center gap-1">
                      <span className="material-symbols-outlined text-[14px]">schedule</span>
                      {t('landing:mockup.twoDaysLater')}
                    </span>
                    <span className="w-6 h-6 rounded-full bg-secondary text-on-secondary flex items-center justify-center text-[10px] font-bold">
                      UI
                    </span>
                  </div>
                </div>

                {/* Mock Card 3 */}
                <div className="p-4 rounded-xl bg-surface-container-lowest border border-outline-variant/40 shadow-xs">
                  <div className="flex items-center justify-between mb-3">
                    <span className="px-2 py-0.5 rounded text-[11px] font-medium bg-green-100 text-green-800">
                      {t('landing:mockup.completed')}
                    </span>
                    <span className="material-symbols-outlined text-outline text-[16px]">check_circle</span>
                  </div>
                  <h4 className="font-body-md font-medium text-on-surface mb-1">
                    {t('landing:mockup.card3Title')}
                  </h4>
                  <p className="font-label-sm text-outline mb-3">
                    {t('landing:mockup.card3Desc')}
                  </p>
                  <div className="flex items-center justify-between text-label-sm text-on-surface-variant pt-2 border-t border-outline-variant/20">
                    <span className="text-secondary font-medium text-[11px]">{t('landing:mockup.verified')}</span>
                    <span className="w-6 h-6 rounded-full bg-surface-variant text-primary flex items-center justify-center text-[10px] font-bold">
                      DB
                    </span>
                  </div>
                </div>
              </div>

              {/* Bottom Interactive Invitation */}
              <div className="mt-3 text-center py-2 bg-surface-container-low/50 rounded-b-lg">
                <Link
                  to="/workspace"
                  className="inline-flex items-center gap-1 text-label-md text-primary font-medium hover:underline underline-offset-4"
                >
                  <span>{t('landing:mockup.exploreFull')}</span>
                  <span className="material-symbols-outlined text-[16px]">arrow_forward</span>
                </Link>
              </div>
            </div>
          </div>
        </section>

        {/* FEATURES SECTION */}
        <section id="features" className="w-full bg-surface py-20 border-y border-outline-variant/30">
          <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
            <div className="text-center max-w-3xl mx-auto mb-16">
              <span className="text-label-sm text-secondary uppercase tracking-widest font-semibold">
                {t('landing:features.badge')}
              </span>
              <h2
                style={{ fontFamily: '"Playfair Display", Georgia, serif' }}
                className="text-3xl sm:text-5xl font-bold text-primary tracking-normal leading-[1.4] sm:leading-[1.35] mt-2 mb-4"
              >
                {t('landing:features.title')}
              </h2>
              <p className="text-body-md text-on-surface-variant leading-relaxed">
                {t('landing:features.subtitle')}
              </p>
            </div>

            <div className="grid grid-cols-1 md:grid-cols-3 gap-8">
              {/* Feature 1 */}
              <div className="p-8 rounded-2xl bg-surface-container-lowest border border-outline-variant/40 shadow-xs hover:shadow-md transition-all motion-card">
                <div className="w-12 h-12 rounded-xl bg-surface-container flex items-center justify-center text-primary mb-6">
                  <span className="material-symbols-outlined text-[26px]">view_kanban</span>
                </div>
                <h3
                  style={{ fontFamily: '"Playfair Display", Georgia, serif' }}
                  className="text-xl font-bold text-primary mb-3 leading-snug tracking-normal"
                >
                  {t('landing:features.feature1Title')}
                </h3>
                <p className="text-body-sm text-on-surface-variant leading-relaxed mb-4">
                  {t('landing:features.feature1Desc')}
                </p>
                <div className="flex items-center gap-1.5 text-label-sm text-secondary font-medium">
                  <span>{t('landing:features.feature1Cta')}</span>
                  <span className="material-symbols-outlined text-[16px]">arrow_right_alt</span>
                </div>
              </div>

              {/* Feature 2 */}
              <div className="p-8 rounded-2xl bg-surface-container-lowest border border-outline-variant/40 shadow-xs hover:shadow-md transition-all motion-card">
                <div className="w-12 h-12 rounded-xl bg-surface-container flex items-center justify-center text-primary mb-6">
                  <span className="material-symbols-outlined text-[26px]">edit_note</span>
                </div>
                <h3
                  style={{ fontFamily: '"Playfair Display", Georgia, serif' }}
                  className="text-xl font-bold text-primary mb-3 leading-snug tracking-normal"
                >
                  {t('landing:features.feature2Title')}
                </h3>
                <p className="text-body-sm text-on-surface-variant leading-relaxed mb-4">
                  {t('landing:features.feature2Desc')}
                </p>
                <div className="flex items-center gap-1.5 text-label-sm text-secondary font-medium">
                  <span>{t('landing:features.feature2Cta')}</span>
                  <span className="material-symbols-outlined text-[16px]">arrow_right_alt</span>
                </div>
              </div>

              {/* Feature 3 */}
              <div className="p-8 rounded-2xl bg-surface-container-lowest border border-outline-variant/40 shadow-xs hover:shadow-md transition-all motion-card">
                <div className="w-12 h-12 rounded-xl bg-surface-container flex items-center justify-center text-primary mb-6">
                  <span className="material-symbols-outlined text-[26px]">motion_photos_on</span>
                </div>
                <h3
                  style={{ fontFamily: '"Playfair Display", Georgia, serif' }}
                  className="text-xl font-bold text-primary mb-3 leading-snug tracking-normal"
                >
                  {t('landing:features.feature3Title')}
                </h3>
                <p className="text-body-sm text-on-surface-variant leading-relaxed mb-4">
                  {t('landing:features.feature3Desc')}
                </p>
                <div className="flex items-center gap-1.5 text-label-sm text-secondary font-medium">
                  <span>{t('landing:features.feature3Cta')}</span>
                  <span className="material-symbols-outlined text-[16px]">arrow_right_alt</span>
                </div>
              </div>
            </div>
          </div>
        </section>

        {/* PHILOSOPHY SECTION */}
        <section id="principles" className="w-full max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-20">
          <div className="bg-surface-container-low rounded-3xl p-8 sm:p-14 border border-outline-variant/50 flex flex-col lg:flex-row items-center justify-between gap-10">
            <div className="max-w-xl text-left">
              <span className="text-label-sm text-secondary uppercase tracking-widest font-semibold">
                {t('landing:principles.badge')}
              </span>
              <h2
                style={{ fontFamily: '"Playfair Display", Georgia, serif' }}
                className="text-3xl sm:text-4xl font-bold text-primary tracking-normal leading-[1.4] sm:leading-[1.35] mt-2 mb-4"
              >
                {t('landing:principles.title')}
              </h2>
              <p className="text-body-md text-on-surface-variant leading-relaxed mb-6">
                {t('landing:principles.desc')}
              </p>
              <div className="flex flex-col sm:flex-row gap-4">
                <Link
                  to="/register"
                  className="inline-flex items-center justify-center gap-2 px-6 py-3 rounded-full bg-primary text-on-primary hover:bg-primary-container font-label-md text-label-md transition-all motion-press"
                >
                  <span>{t('landing:principles.ctaJoin')}</span>
                  <span className="material-symbols-outlined text-[18px]">east</span>
                </Link>
              </div>
            </div>

            <div className="w-full lg:w-96 flex flex-col gap-4">
              <div className="p-4 rounded-xl bg-surface-container-lowest border border-outline-variant/30 flex items-center gap-4">
                <span className="material-symbols-outlined text-primary text-[28px]">speed</span>
                <div>
                  <h4 className="font-body-md font-medium text-on-surface">{t('landing:principles.card1Title')}</h4>
                  <p className="font-label-sm text-outline">{t('landing:principles.card1Desc')}</p>
                </div>
              </div>
              <div className="p-4 rounded-xl bg-surface-container-lowest border border-outline-variant/30 flex items-center gap-4">
                <span className="material-symbols-outlined text-primary text-[28px]">security</span>
                <div>
                  <h4 className="font-body-md font-medium text-on-surface">{t('landing:principles.card2Title')}</h4>
                  <p className="font-label-sm text-outline">{t('landing:principles.card2Desc')}</p>
                </div>
              </div>
              <div className="p-4 rounded-xl bg-surface-container-lowest border border-outline-variant/30 flex items-center gap-4">
                <span className="material-symbols-outlined text-primary text-[28px]">dark_mode</span>
                <div>
                  <h4 className="font-body-md font-medium text-on-surface">{t('landing:principles.card3Title')}</h4>
                  <p className="font-label-sm text-outline">{t('landing:principles.card3Desc')}</p>
                </div>
              </div>
            </div>
          </div>
        </section>

        {/* CTA BANNER */}
        <section className="w-full max-w-5xl mx-auto px-4 sm:px-6 lg:px-8 py-16 text-center">
          <div className="bg-primary text-on-primary rounded-3xl p-10 sm:p-14 relative overflow-hidden shadow-xl">
            {/* Ambient Background Glow inside CTA */}
            <div className="absolute top-0 right-0 w-80 h-80 bg-secondary/20 rounded-full blur-3xl pointer-events-none" />
            <div className="relative z-10 flex flex-col items-center">
              <h2
                style={{ fontFamily: '"Playfair Display", Georgia, serif' }}
                className="text-3xl sm:text-5xl font-bold tracking-normal leading-[1.4] sm:leading-[1.35] mb-4"
              >
                {t('landing:ctaBanner.title')}
              </h2>
              <p className="text-body-md text-surface-container-high/90 max-w-lg mb-8 leading-relaxed">
                {t('landing:ctaBanner.subtitle')}
              </p>
              <div className="flex flex-col sm:flex-row gap-4">
                <Link
                  to="/register"
                  className="px-8 py-3.5 rounded-full bg-surface text-primary hover:bg-surface-container-lowest font-label-lg text-label-lg transition-all motion-press shadow-md font-semibold"
                >
                  {t('landing:ctaBanner.createAccount')}
                </Link>
                <Link
                  to="/login"
                  className="px-8 py-3.5 rounded-full bg-primary-container text-on-primary hover:bg-surface/10 border border-outline-variant/40 font-label-lg text-label-lg transition-all motion-press"
                >
                  {t('landing:ctaBanner.hasAccount')}
                </Link>
              </div>
            </div>
          </div>
        </section>
      </main>

      {/* Footer */}
      <footer className="w-full bg-surface-container-low border-t border-outline-variant/40 py-12">
        <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 flex flex-col sm:flex-row items-center justify-between gap-6">
          <div className="flex items-center gap-3">
            <div className="w-7 h-7 rounded bg-surface-container flex items-center justify-center text-primary">
              <AutumnLeafLogo className="w-4 h-4" />
            </div>
            <span
              style={{ fontFamily: '"Playfair Display", Georgia, serif' }}
              className="font-bold text-primary tracking-normal"
            >
              TnTask Inc.
            </span>
            <span className="text-outline text-label-sm">{t('landing:footer.tagline')}</span>
          </div>

          <div className="flex items-center gap-6 text-label-md text-on-surface-variant">
            <Link to="/workspace" className="hover:text-primary transition-colors">
              {t('landing:footer.workspace')}
            </Link>
            <Link to="/login" className="hover:text-primary transition-colors">
              {t('landing:footer.signIn')}
            </Link>
            <Link to="/register" className="hover:text-primary transition-colors">
              {t('landing:footer.register')}
            </Link>
          </div>
        </div>
      </footer>
    </div>
  );
};

