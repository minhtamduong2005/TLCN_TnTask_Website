import React, { useEffect, useRef, useState } from 'react';
import { useTranslation } from 'react-i18next';
import {  } from '@/shared/utils/uiMessage';

interface GoogleSignInButtonProps {
  onSuccess: (idToken: string) => void;
  onError?: (error: string) => void;
  disabled?: boolean;
}

interface GoogleIdentity {
  accounts?: {
    id?: {
      initialize: (config: { client_id: string; callback: (response: { credential?: string }) => void; [key: string]: unknown }) => void;
      renderButton: (parent: HTMLElement, options: Record<string, unknown>) => void;
      prompt: () => void;
    };
  };
}

declare global {
  interface Window {
    google?: GoogleIdentity;
  }
}

export const GoogleSignInButton: React.FC<GoogleSignInButtonProps> = ({
  onSuccess,
  onError,
  disabled = false,
}) => {
  const { t } = useTranslation('auth');
  const buttonRef = useRef<HTMLDivElement>(null);
  const [isGsiLoaded, setIsGsiLoaded] = useState(false);
  const googleClientId = import.meta.env.VITE_GOOGLE_CLIENT_ID || '';

  useEffect(() => {
    let checkInterval: ReturnType<typeof setInterval> | undefined;

    const initGsi = () => {
      if (window.google?.accounts?.id && googleClientId) {
        try {
          window.google.accounts.id.initialize({
            client_id: googleClientId,
            callback: (response: { credential?: string }) => {
              if (response.credential) {
                onSuccess(response.credential);
              } else {
                onError?.(t('signIn.googleFailed', 'Không nhận được thông tin xác thực từ Google'));
              }
            },
          });

          if (buttonRef.current) {
            buttonRef.current.innerHTML = '';
            window.google.accounts.id.renderButton(buttonRef.current, {
              type: 'standard',
              theme: 'outline',
              size: 'large',
              width: 380,
              text: 'continue_with',
              shape: 'rectangular',
              logo_alignment: 'left',
            });
          }
          setIsGsiLoaded(true);
        } catch (err) {
          console.error('Lỗi khởi tạo Google Identity Services:', err);
        }
      }
    };

    if (window.google?.accounts?.id) {
      initGsi();
    } else {
      checkInterval = setInterval(() => {
        if (window.google?.accounts?.id) {
          clearInterval(checkInterval);
          initGsi();
        }
      }, 300);
    }

    return () => {
      if (checkInterval) clearInterval(checkInterval);
    };
  }, [googleClientId, onSuccess, onError, t]);

  const handleManualClick = () => {
    if (!googleClientId || googleClientId === 'YOUR_GOOGLE_CLIENT_ID') {
      onError?.('Vui lòng thêm VITE_GOOGLE_CLIENT_ID vào file .env ở frontend!');
      return;
    }
    if (window.google?.accounts?.id) {
      window.google.accounts.id.prompt();
    } else {
      onError?.(t('signIn.googleFailed', 'Google Identity Services đang được tải, vui lòng thử lại sau giây lát'));
    }
  };

  return (
    <div className="w-full flex flex-col items-center">
      {/* Official Google GIS Button Container */}
      <div
        ref={buttonRef}
        className={`w-full flex justify-center ${isGsiLoaded && googleClientId ? 'block' : 'hidden'}`}
      />

      {/* Fallback Custom Button when GSI not yet rendered or client-id missing */}
      {(!isGsiLoaded || !googleClientId) && (
        <button
          type="button"
          onClick={handleManualClick}
          disabled={disabled}
          className="w-full h-11 bg-surface hover:bg-surface-container text-on-surface text-label-md rounded border border-outline-variant/50 transition-all motion-press shadow-2xs flex items-center justify-center gap-space-md disabled:opacity-50"
        >
          <svg className="w-4 h-4 shrink-0" viewBox="0 0 24 24">
            <path
              d="M23.745 12.27c0-.7-.06-1.4-.19-2.07H12v4.51h6.6c-.29 1.52-1.14 2.8-2.4 3.65v3.05h3.88c2.27-2.09 3.66-5.17 3.66-9.14z"
              fill="#4285F4"
            />
            <path
              d="M12 24c3.24 0 5.95-1.08 7.93-2.91l-3.88-3.05c-1.08.72-2.45 1.16-4.05 1.16-3.12 0-5.77-2.1-6.72-4.93H1.25v3.15C3.26 21.36 7.33 24 12 24z"
              fill="#34A853"
            />
            <path
              d="M5.28 14.27c-.25-.72-.38-1.49-.38-2.27s.13-1.55.38-2.27V6.58H1.25C.45 8.16 0 9.98 0 12c0 2.02.45 3.84 1.25 5.42l4.03-3.15z"
              fill="#FBBC05"
            />
            <path
              d="M12 4.75c1.77 0 3.35.61 4.6 1.8l3.42-3.42C17.95 1.19 15.24 0 12 0 7.33 0 3.26 2.64 1.25 6.58l4.03 3.15c.95-2.83 3.6-4.98 6.72-4.98z"
              fill="#EA4335"
            />
          </svg>
          <span>{t('signIn.continueWithGoogle', 'Tiếp tục với Google')}</span>
        </button>
      )}
    </div>
  );
};
