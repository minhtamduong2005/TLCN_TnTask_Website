import React, { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { FileAttachment, FileAttachmentPayload } from '../types/chat.types';

interface FileAttachmentPreviewProps {
  attachment: FileAttachment | FileAttachmentPayload;
  removable?: boolean;
  onRemove?: () => void;
}

export const FileAttachmentPreview: React.FC<FileAttachmentPreviewProps> = ({
  attachment,
  removable = false,
  onRemove,
}) => {
  const { t } = useTranslation(['chat', 'common']);
  const [isLightboxOpen, setIsLightboxOpen] = useState(false);

  const isImage =
    attachment.fileType?.startsWith('image/') ||
    /\.(jpg|jpeg|png|gif|webp|svg)$/i.test(attachment.fileName);

  const formatFileSize = (bytes?: number | null) => {
    if (!bytes) return '';
    if (bytes < 1024) return bytes + ' B';
    if (bytes < 1024 * 1024) return (bytes / 1024).toFixed(1) + ' KB';
    return (bytes / (1024 * 1024)).toFixed(1) + ' MB';
  };

  const getAuthToken = () => {
    return (
      localStorage.getItem('tntask_access_token') ||
      sessionStorage.getItem('tntask_access_token') ||
      ''
    );
  };

  // Tạo URL tải xuống hoặc xem trực tiếp an toàn qua backend TNTASK (hoặc URL blob nếu đang staging)
  const getFileEndpoint = (inline: boolean) => {
    const url = attachment.fileUrl;
    if (url.startsWith('blob:')) {
      return url;
    }
    // Nếu có id tệp tin (tệp đã được gửi trong tin nhắn) -> stream qua backend TNTASK
    // Giúp giải quyết triệt để 100% lỗi ACL 401 trên Cloudinary và trả đúng định dạng file
    if ('id' in attachment && attachment.id) {
      const token = getAuthToken();
      const tokenParam = token ? `&token=${encodeURIComponent(token)}` : '';
      return `/api/v1/chat/attachments/${attachment.id}/download?inline=${inline}${tokenParam}`;
    }
    // Với Cloudinary: nếu không có id thì dùng cờ fl_attachment
    if (!inline && url.includes('/upload/') && !url.includes('/fl_attachment/')) {
      return url.replace('/upload/', '/upload/fl_attachment/');
    }
    return url;
  };

  const handleView = (e: React.MouseEvent) => {
    if (isImage) {
      e.preventDefault();
      setIsLightboxOpen(true);
      return;
    }

    // Nếu đang staging local blob thì để trình duyệt mở trực tiếp blob URL
    if (attachment.fileUrl.startsWith('blob:')) {
      return;
    }

    e.preventDefault();
    const viewUrl = getFileEndpoint(true);
    window.open(viewUrl, '_blank', 'noopener,noreferrer');
  };

  const handleDownload = (e: React.MouseEvent) => {
    e.preventDefault();
    e.stopPropagation();

    const downloadUrl = getFileEndpoint(false);
    const a = document.createElement('a');
    a.href = downloadUrl;
    a.download = attachment.fileName;
    a.target = '_blank';
    a.rel = 'noopener noreferrer';
    document.body.appendChild(a);
    a.click();
    document.body.removeChild(a);
  };

  return (
    <>
      <div className="relative group inline-flex items-center gap-2 p-2 rounded-xl bg-surface-container-high/60 border border-outline-variant/40 hover:bg-surface-container-high transition-colors max-w-xs text-left">
        {/* Thumbnail hình ảnh hoặc Icon loại tệp */}
        {isImage ? (
          <div
            onClick={() => setIsLightboxOpen(true)}
            className="w-12 h-12 rounded-lg overflow-hidden bg-surface-container shrink-0 cursor-pointer relative"
            title={t('chat:attachment.zoomTooltip', 'Nhấn để phóng to xem ảnh')}
          >
            <img
              src={attachment.fileUrl}
              alt={attachment.fileName}
              className="w-full h-full object-cover group-hover:scale-105 transition-transform duration-200"
            />
            <div className="absolute inset-0 bg-black/10 opacity-0 group-hover:opacity-100 flex items-center justify-center transition-opacity">
              <span className="material-symbols-outlined text-white text-[18px]">zoom_in</span>
            </div>
          </div>
        ) : (
          <a
            href={getFileEndpoint(true)}
            onClick={handleView}
            target="_blank"
            rel="noopener noreferrer"
            className="w-10 h-10 rounded-lg bg-primary-container/10 text-primary flex items-center justify-center shrink-0 hover:bg-primary-container/20 transition-colors"
            title={t('chat:attachment.viewTooltip', {
              fileName: attachment.fileName,
              defaultValue: `Nhấn để mở xem "${attachment.fileName}"`,
            })}
          >
            <span className="material-symbols-outlined text-[20px]">
              {attachment.fileName.endsWith('.pdf')
                ? 'picture_as_pdf'
                : attachment.fileName.endsWith('.zip') || attachment.fileName.endsWith('.rar')
                ? 'folder_zip'
                : 'description'}
            </span>
          </a>
        )}

        {/* Tên tệp và dung lượng (Bấm vào để MỞ XEM tệp) */}
        <div className="flex-1 min-w-0 pr-1">
          <a
            href={getFileEndpoint(true)}
            onClick={handleView}
            target="_blank"
            rel="noopener noreferrer"
            className="text-xs font-medium text-on-surface hover:text-primary transition-colors line-clamp-1 break-all cursor-pointer"
            title={t('chat:attachment.viewTooltip', {
              fileName: attachment.fileName,
              defaultValue: `Nhấn để mở xem "${attachment.fileName}"`,
            })}
          >
            {attachment.fileName}
          </a>
          <span className="text-[10px] text-outline block mt-0.5">
            {formatFileSize(attachment.fileSize)}
          </span>
        </div>

        {/* Nút tải về file gốc (Download) */}
        {!removable && (
          <button
            type="button"
            onClick={handleDownload}
            className="w-7 h-7 rounded-lg text-outline hover:text-primary hover:bg-surface-container transition-colors flex items-center justify-center shrink-0"
            title={t('chat:attachment.downloadTooltip', {
              fileName: attachment.fileName,
              defaultValue: `Tải về: ${attachment.fileName}`,
            })}
          >
            <span className="material-symbols-outlined text-[18px]">download</span>
          </button>
        )}

        {/* Nút gỡ tệp khi đang chuẩn bị gửi (X) */}
        {removable && onRemove && (
          <button
            type="button"
            onClick={onRemove}
            className="w-6 h-6 rounded-full bg-surface-container-highest text-on-surface-variant hover:bg-error-container hover:text-error flex items-center justify-center transition-colors shrink-0"
            title="Gỡ tệp"
          >
            <span className="material-symbols-outlined text-[14px]">close</span>
          </button>
        )}
      </div>

      {/* Lightbox Modal xem ảnh toàn màn hình */}
      {isLightboxOpen && (
        <div
          className="fixed inset-0 z-50 bg-black/80 backdrop-blur-sm flex items-center justify-center p-4 animate-in fade-in duration-200"
          onClick={() => setIsLightboxOpen(false)}
        >
          <div className="relative max-w-4xl max-h-[90vh] flex flex-col items-center">
            <button
              type="button"
              onClick={() => setIsLightboxOpen(false)}
              className="absolute -top-10 right-0 text-white hover:text-primary transition-colors flex items-center gap-1 text-sm font-medium"
            >
              <span className="material-symbols-outlined text-[20px]">close</span> Đóng
            </button>
            <img
              src={attachment.fileUrl}
              alt={attachment.fileName}
              className="max-w-full max-h-[80vh] object-contain rounded-xl shadow-2xl"
              onClick={(e) => e.stopPropagation()}
            />
            <div className="flex items-center justify-between w-full mt-3 px-2">
              <p className="text-white/80 text-xs truncate max-w-md">
                {attachment.fileName} ({formatFileSize(attachment.fileSize)})
              </p>
              <button
                type="button"
                onClick={handleDownload}
                className="px-3 py-1 rounded-lg bg-white/20 hover:bg-white/30 text-white text-xs flex items-center gap-1.5 transition-colors"
                title="Tải ảnh về máy"
              >
                <span className="material-symbols-outlined text-[16px]">download</span>
                <span>Tải ảnh gốc</span>
              </button>
            </div>
          </div>
        </div>
      )}
    </>
  );
};
