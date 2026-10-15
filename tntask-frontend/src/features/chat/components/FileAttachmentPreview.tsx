import React, { useState } from 'react';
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

  return (
    <>
      <div className="relative group inline-flex items-center gap-2 p-2 rounded-xl bg-surface-container-high/60 border border-outline-variant/40 hover:bg-surface-container-high transition-colors max-w-xs text-left">
        {isImage ? (
          <div
            onClick={() => setIsLightboxOpen(true)}
            className="w-12 h-12 rounded-lg overflow-hidden bg-surface-container shrink-0 cursor-pointer relative"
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
          <div className="w-10 h-10 rounded-lg bg-primary-container/10 text-primary flex items-center justify-center shrink-0">
            <span className="material-symbols-outlined text-[20px]">
              {attachment.fileName.endsWith('.pdf')
                ? 'picture_as_pdf'
                : attachment.fileName.endsWith('.zip') || attachment.fileName.endsWith('.rar')
                ? 'folder_zip'
                : 'description'}
            </span>
          </div>
        )}

        <div className="flex-1 min-w-0 pr-1">
          <a
            href={attachment.fileUrl}
            target="_blank"
            rel="noopener noreferrer"
            className="text-xs font-medium text-on-surface hover:text-primary transition-colors line-clamp-1 break-all"
            title={attachment.fileName}
          >
            {attachment.fileName}
          </a>
          <span className="text-[10px] text-outline block mt-0.5">
            {formatFileSize(attachment.fileSize)}
          </span>
        </div>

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

      {/* Lightbox Modal xem ảnh */}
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
              className="max-w-full max-h-[85vh] object-contain rounded-xl shadow-2xl"
              onClick={(e) => e.stopPropagation()}
            />
            <p className="text-white/80 text-xs mt-2 text-center max-w-xl truncate">
              {attachment.fileName} ({formatFileSize(attachment.fileSize)})
            </p>
          </div>
        </div>
      )}
    </>
  );
};
