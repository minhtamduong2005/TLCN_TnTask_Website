import React, { useState } from 'react';
import { Link } from 'react-router-dom';
import { authApi } from '@/features/auth/api/authApi';

export const LandingPage: React.FC = () => {
  const [isMenuOpen, setIsMenuOpen] = useState(false);
  const isAuthenticated = authApi.isAuthenticated();
  const currentUser = authApi.getStoredUser();

  return (
    <div className="min-h-screen bg-background text-on-surface font-sans selection:bg-secondary-container selection:text-on-secondary-fixed-variant flex flex-col relative overflow-x-hidden">
      {/* Ambient Warm Glows (Layer 3: Ambient Motion) */}
      <div
        aria-hidden="true"
        className="pointer-events-none fixed top-[-10%] left-1/2 -translate-x-1/2 w-[900px] h-[500px] bg-gradient-to-b from-secondary-container/25 via-primary-container/10 to-transparent rounded-full blur-3xl -z-10 opacity-70 animate-pulse-subtle"
      />
      <div
        aria-hidden="true"
        className="pointer-events-none fixed bottom-[-10%] right-[-5%] w-[600px] h-[400px] bg-gradient-to-t from-surface-container/50 to-transparent rounded-full blur-3xl -z-10"
      />

      {/* Navigation Header */}
      <header className="sticky top-0 z-40 w-full bg-background/80 backdrop-blur-md border-b border-outline-variant/30">
        <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 h-16 sm:h-20 flex items-center justify-between">
          {/* Brand Logo */}
          <Link
            to="/"
            className="flex items-center gap-2.5 text-primary hover:opacity-90 transition-opacity motion-press"
          >
            <div className="w-9 h-9 rounded-lg bg-surface-container flex items-center justify-center text-primary shadow-2xs border border-outline-variant/40">
              <span className="material-symbols-outlined text-[20px]">filter_vintage</span>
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
              Tính năng
            </a>
            <a href="#workflow" className="hover:text-primary transition-colors">
              Quy trình
            </a>
            <a href="#principles" className="hover:text-primary transition-colors">
              Triết lý
            </a>
            <Link to="/workspace" className="hover:text-primary transition-colors">
              Bản dùng thử
            </Link>
          </nav>

          {/* Right Action CTAs */}
          <div className="flex items-center gap-3">
            {isAuthenticated ? (
              <Link
                to="/workspace"
                className="flex items-center gap-2 px-4 py-2 rounded-full bg-primary text-on-primary hover:bg-primary-container font-label-md text-label-md transition-all motion-press shadow-sm"
              >
                <span>Vào Workspace</span>
                <span className="material-symbols-outlined text-[18px]">arrow_forward</span>
              </Link>
            ) : (
              <>
                <Link
                  to="/login"
                  className="px-3.5 py-1.5 text-on-surface-variant hover:text-on-surface hover:bg-surface-container rounded-lg font-label-md text-label-md transition-all motion-press"
                >
                  Đăng nhập
                </Link>
                <Link
                  to="/register"
                  className="flex items-center gap-1.5 px-4 py-2 rounded-full bg-primary text-on-primary hover:bg-primary-container font-label-md text-label-md transition-all motion-press shadow-2xs"
                >
                  <span>Bắt đầu miễn phí</span>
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
              Tính năng
            </a>
            <a
              href="#workflow"
              onClick={() => setIsMenuOpen(false)}
              className="block py-2 text-body-md text-on-surface hover:text-primary"
            >
              Quy trình
            </a>
            <a
              href="#principles"
              onClick={() => setIsMenuOpen(false)}
              className="block py-2 text-body-md text-on-surface hover:text-primary"
            >
              Triết lý
            </a>
            <Link
              to="/workspace"
              onClick={() => setIsMenuOpen(false)}
              className="block py-2 text-body-md text-primary font-medium"
            >
              Trải nghiệm Workspace ngay
            </Link>
          </div>
        )}
      </header>

      {/* Main Content */}
      <main className="flex-1 flex flex-col items-center">
        {/* HERO SECTION */}
        <section className="w-full max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 pt-12 sm:pt-20 pb-16 sm:pb-24 flex flex-col items-center text-center">
          {/* Top Ambient Pill Badge */}
          <div className="inline-flex items-center gap-2 px-3.5 py-1.5 rounded-full bg-surface-container border border-outline-variant/50 text-secondary font-label-sm text-label-sm mb-4 shadow-2xs animate-fade-in-up">
            <span className="material-symbols-outlined text-[16px] text-secondary">spa</span>
            <span>Nền tảng làm việc tĩnh lặng & quản lý dự án thế hệ mới</span>
          </div>

          {/* Hero Main Headline */}
          <h1
            style={{ fontFamily: '"Playfair Display", Georgia, serif' }}
            className="text-4xl sm:text-6xl lg:text-7xl font-bold tracking-normal text-primary max-w-4xl mb-8 animate-fade-in-up stagger-1"
          >
            <span className="block leading-[1.3] pb-3 sm:pb-4">
              Làm việc tĩnh lặng.
            </span>
            <span className="block leading-[0.5]">
              <span
                style={{ fontFamily: '"Playfair Display", Georgia, serif' }}
                className="text-secondary font-normal italic"
              >
                Kiến tạo kiệt tác
              </span>{' '}
              vượt trội.
            </span>
          </h1>

          {/* Subtitle */}
          <p className="font-sans text-body-lg sm:text-title-md text-on-surface-variant max-w-2xl leading-relaxed mb-10 animate-fade-in-up stagger-2">
            TnTask tái định nghĩa không gian làm việc với phong cách Warm Minimalist — giải phóng tâm trí khỏi sự hỗn loạn của thông báo, tập trung tối đa vào điều quan trọng nhất.
          </p>

          {/* Action Button Row */}
          <div className="flex flex-col sm:flex-row items-center gap-4 w-full sm:w-auto mb-14 animate-fade-in-up stagger-3">
            {isAuthenticated ? (
              <Link
                to="/workspace"
                className="w-full sm:w-auto flex items-center justify-center gap-2.5 px-8 py-3.5 rounded-full bg-primary text-on-primary hover:bg-primary-container font-label-lg text-label-lg transition-all motion-press shadow-md"
              >
                <span>Mở Workspace của bạn ({currentUser?.fullName})</span>
                <span className="material-symbols-outlined text-[20px]">arrow_forward</span>
              </Link>
            ) : (
              <>
                <Link
                  to="/register"
                  className="w-full sm:w-auto flex items-center justify-center gap-2.5 px-8 py-3.5 rounded-full bg-primary text-on-primary hover:bg-primary-container font-label-lg text-label-lg transition-all motion-press shadow-md"
                >
                  <span>Bắt đầu ngay — Hoàn toàn miễn phí</span>
                  <span className="material-symbols-outlined text-[20px]">arrow_forward</span>
                </Link>
                <Link
                  to="/workspace"
                  className="w-full sm:w-auto flex items-center justify-center gap-2 px-6 py-3.5 rounded-full bg-surface-container-low hover:bg-surface-container border border-outline-variant/60 text-on-surface font-label-lg text-label-lg transition-all motion-press"
                >
                  <span className="material-symbols-outlined text-[20px] text-secondary">visibility</span>
                  <span>Xem bản demo</span>
                </Link>
              </>
            )}
          </div>

          {/* Social Proof Stats */}
          <div className="flex flex-wrap items-center justify-center gap-6 sm:gap-10 text-on-surface-variant font-label-md text-label-md pt-4 border-t border-outline-variant/30 w-full max-w-xl animate-fade-in-up stagger-4">
            <div className="flex items-center gap-2">
              <span className="text-primary font-bold text-headline-sm">100%</span>
              <span>Độc lập & Không quảng cáo</span>
            </div>
            <div className="hidden sm:block w-1.5 h-1.5 rounded-full bg-outline-variant" />
            <div className="flex items-center gap-2">
              <span className="text-primary font-bold text-headline-sm">4.9/5</span>
              <span>Trải nghiệm Zen Workspace</span>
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
                      Đang xử lý
                    </span>
                    <span className="material-symbols-outlined text-outline text-[16px]">more_horiz</span>
                  </div>
                  <h4 className="font-body-md font-medium text-on-surface mb-1">
                    Thiết kế luồng xác thực bảo mật
                  </h4>
                  <p className="font-label-sm text-outline mb-3">
                    Bảo đảm an toàn với JWT và cookie HttpOnly
                  </p>
                  <div className="flex items-center justify-between text-label-sm text-on-surface-variant pt-2 border-t border-outline-variant/20">
                    <span className="flex items-center gap-1">
                      <span className="material-symbols-outlined text-[14px]">calendar_today</span>
                      Hôm nay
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
                      Ưu tiên cao
                    </span>
                    <span className="material-symbols-outlined text-outline text-[16px]">more_horiz</span>
                  </div>
                  <h4 className="font-body-md font-medium text-on-surface mb-1">
                    Áp dụng Motion Design Skill
                  </h4>
                  <p className="font-label-sm text-outline mb-3">
                    Đường cong easing signature và nhịp stagger
                  </p>
                  <div className="flex items-center justify-between text-label-sm text-on-surface-variant pt-2 border-t border-outline-variant/20">
                    <span className="flex items-center gap-1">
                      <span className="material-symbols-outlined text-[14px]">schedule</span>
                      2 ngày nữa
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
                      Hoàn thành
                    </span>
                    <span className="material-symbols-outlined text-outline text-[16px]">check_circle</span>
                  </div>
                  <h4 className="font-body-md font-medium text-on-surface mb-1">
                    Kết nối PostgreSQL Docker
                  </h4>
                  <p className="font-label-sm text-outline mb-3">
                    Khởi tạo dữ liệu người dùng thật tại port 5433
                  </p>
                  <div className="flex items-center justify-between text-label-sm text-on-surface-variant pt-2 border-t border-outline-variant/20">
                    <span className="text-secondary font-medium text-[11px]">Đã xác thực</span>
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
                  <span>Khám phá toàn bộ không gian làm việc thực tế</span>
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
                Được may đo cho hiệu suất cao
              </span>
              <h2
                style={{ fontFamily: '"Playfair Display", Georgia, serif' }}
                className="text-3xl sm:text-5xl font-bold text-primary tracking-normal leading-[1.4] sm:leading-[1.35] mt-2 mb-4"
              >
                Mọi thứ bạn cần, không dư thừa một chi tiết
              </h2>
              <p className="text-body-md text-on-surface-variant leading-relaxed">
                Tập hợp những công cụ thiết yếu nhất cho lập trình viên và người sáng tạo, được tối ưu hóa cho sự tập trung tuyệt đối.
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
                  Kanban & Quản lý Tác vụ
                </h3>
                <p className="text-body-sm text-on-surface-variant leading-relaxed mb-4">
                  Phân loại công việc theo trạng thái, mức độ ưu tiên và nhãn gắn một cách trực quan, mượt mà không chút độ trễ.
                </p>
                <div className="flex items-center gap-1.5 text-label-sm text-secondary font-medium">
                  <span>Trực quan hóa luồng công việc</span>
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
                  Ghi chú & Thảo luận tức thì
                </h3>
                <p className="text-body-sm text-on-surface-variant leading-relaxed mb-4">
                  Lưu trữ ý tưởng, tài liệu kiến trúc kỹ thuật và thảo luận với đồng đội ngay trong cùng một không gian thống nhất.
                </p>
                <div className="flex items-center gap-1.5 text-label-sm text-secondary font-medium">
                  <span>Ghi chép không gián đoạn</span>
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
                  Chuyển động & Cảm xúc Tinh tế
                </h3>
                <p className="text-body-sm text-on-surface-variant leading-relaxed mb-4">
                  Từng phản hồi xúc giác, đường cong chuyển động đều tuân thủ chuẩn Motion Design, tạo cảm giác êm ái cho đôi mắt suốt ngày dài.
                </p>
                <div className="flex items-center gap-1.5 text-label-sm text-secondary font-medium">
                  <span>Phong cách Warm Minimalist</span>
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
                Triết lý thiết kế
              </span>
              <h2
                style={{ fontFamily: '"Playfair Display", Georgia, serif' }}
                className="text-3xl sm:text-4xl font-bold text-primary tracking-normal leading-[1.4] sm:leading-[1.35] mt-2 mb-4"
              >
                Sự tĩnh lặng tạo nên chiều sâu của sản phẩm
              </h2>
              <p className="text-body-md text-on-surface-variant leading-relaxed mb-6">
                Chúng tôi tin rằng phần mềm quản lý công việc không nên là nguồn cơn của sự căng thẳng. TnTask được xây dựng để trở thành nơi chốn tĩnh tại, giúp bạn hoàn thành công việc một cách tự nhiên và mạch lạc nhất.
              </p>
              <div className="flex flex-col sm:flex-row gap-4">
                <Link
                  to="/register"
                  className="inline-flex items-center justify-center gap-2 px-6 py-3 rounded-full bg-primary text-on-primary hover:bg-primary-container font-label-md text-label-md transition-all motion-press"
                >
                  <span>Tham gia cùng chúng tôi</span>
                  <span className="material-symbols-outlined text-[18px]">east</span>
                </Link>
              </div>
            </div>

            <div className="w-full lg:w-96 flex flex-col gap-4">
              <div className="p-4 rounded-xl bg-surface-container-lowest border border-outline-variant/30 flex items-center gap-4">
                <span className="material-symbols-outlined text-primary text-[28px]">speed</span>
                <div>
                  <h4 className="font-body-md font-medium text-on-surface">Tốc độ tức thì</h4>
                  <p className="font-label-sm text-outline">Không chờ tải trang hay gián đoạn</p>
                </div>
              </div>
              <div className="p-4 rounded-xl bg-surface-container-lowest border border-outline-variant/30 flex items-center gap-4">
                <span className="material-symbols-outlined text-primary text-[28px]">security</span>
                <div>
                  <h4 className="font-body-md font-medium text-on-surface">Bảo mật chuẩn mực</h4>
                  <p className="font-label-sm text-outline">Dữ liệu lưu trữ mã hóa an toàn</p>
                </div>
              </div>
              <div className="p-4 rounded-xl bg-surface-container-lowest border border-outline-variant/30 flex items-center gap-4">
                <span className="material-symbols-outlined text-primary text-[28px]">dark_mode</span>
                <div>
                  <h4 className="font-body-md font-medium text-on-surface">Tông màu dịu mắt</h4>
                  <p className="font-label-sm text-outline">Màu nâu đất ấm và tối giản</p>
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
                Bắt đầu hành trình làm việc tập trung
              </h2>
              <p className="text-body-md text-surface-container-high/90 max-w-lg mb-8 leading-relaxed">
                Tạo tài khoản miễn phí trong 30 giây và cảm nhận sự khác biệt từ không gian làm việc tĩnh lặng.
              </p>
              <div className="flex flex-col sm:flex-row gap-4">
                <Link
                  to="/register"
                  className="px-8 py-3.5 rounded-full bg-surface text-primary hover:bg-surface-container-lowest font-label-lg text-label-lg transition-all motion-press shadow-md font-semibold"
                >
                  Tạo tài khoản ngay
                </Link>
                <Link
                  to="/login"
                  className="px-8 py-3.5 rounded-full bg-primary-container text-on-primary hover:bg-surface/10 border border-outline-variant/40 font-label-lg text-label-lg transition-all motion-press"
                >
                  Đã có tài khoản? Đăng nhập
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
              <span className="material-symbols-outlined text-[16px]">filter_vintage</span>
            </div>
            <span
              style={{ fontFamily: '"Playfair Display", Georgia, serif' }}
              className="font-bold text-primary tracking-normal"
            >
              TnTask Inc.
            </span>
            <span className="text-outline text-label-sm">© 2025 Mindful Task Architecture.</span>
          </div>

          <div className="flex items-center gap-6 text-label-md text-on-surface-variant">
            <Link to="/workspace" className="hover:text-primary transition-colors">
              Workspace
            </Link>
            <Link to="/login" className="hover:text-primary transition-colors">
              Đăng nhập
            </Link>
            <Link to="/register" className="hover:text-primary transition-colors">
              Đăng ký
            </Link>
          </div>
        </div>
      </footer>
    </div>
  );
};
