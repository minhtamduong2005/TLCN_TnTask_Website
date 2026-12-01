import React, { useEffect, useRef, useState } from 'react';
import { useTranslation } from 'react-i18next';
import { chatApi } from '../api/chatApi';
import { FileAttachmentPayload } from '../types/chat.types';
import { FileAttachmentPreview } from './FileAttachmentPreview';
import { MentionMember, MentionPopover } from './MentionPopover';
import { extractErrorText } from '@/shared/utils/uiMessage';

interface StagedLocalFile {
  file: File;
  previewUrl: string;
}

interface ChatInputProps {
  projectId: string;
  members: MentionMember[];
  onSendMessage: (
    content: string,
    options?: {
      mentionedUserIds?: string[];
      attachments?: FileAttachmentPayload[];
    }
  ) => Promise<void> | void;
  placeholder?: string;
  disabled?: boolean;
}

export const ChatInput: React.FC<ChatInputProps> = ({
  projectId,
  members,
  onSendMessage,
  placeholder,
  disabled = false,
}) => {
  const { t } = useTranslation(['chat', 'common']);
  const defaultPlaceholder = t(
    'chat:input.defaultPlaceholder',
    'Nhập tin nhắn... (Gõ @ để nhắc tên, Shift+Enter để xuống dòng)'
  );
  const effectivePlaceholder = placeholder || defaultPlaceholder;
  const [content, setContent] = useState('');
  const [stagedFiles, setStagedFiles] = useState<StagedLocalFile[]>([]);
  const [mentionedUserIds, setMentionedUserIds] = useState<string[]>([]);
  const [isSending, setIsSending] = useState(false);
  const [uploadStatus, setUploadStatus] = useState<string | null>(null);

  // Mention Popover state
  const [isMentionOpen, setIsMentionOpen] = useState(false);
  const [mentionFilter, setMentionFilter] = useState('');
  const [mentionCursorPos, setMentionCursorPos] = useState<number | null>(null);

  const textareaRef = useRef<HTMLTextAreaElement>(null);
  const fileInputRef = useRef<HTMLInputElement>(null);

  // Giữ ref để thu hồi các blob URLs khi unmount
  const stagedFilesRef = useRef<StagedLocalFile[]>([]);
  stagedFilesRef.current = stagedFiles;

  useEffect(() => {
    return () => {
      stagedFilesRef.current.forEach((item) => {
        if (item.previewUrl) {
          URL.revokeObjectURL(item.previewUrl);
        }
      });
    };
  }, []);

  // Tự động điều chỉnh độ cao textarea
  const handleInput = (e: React.ChangeEvent<HTMLTextAreaElement>) => {
    const val = e.target.value;
    setContent(val);

    const textarea = textareaRef.current;
    if (textarea) {
      textarea.style.height = 'auto';
      textarea.style.height = Math.min(textarea.scrollHeight, 140) + 'px';
    }

    // Kiểm tra trigger @mention
    const cursor = e.target.selectionStart;
    const textBeforeCursor = val.slice(0, cursor);
    const lastAtPos = textBeforeCursor.lastIndexOf('@');

    if (lastAtPos !== -1 && (lastAtPos === 0 || /\s/.test(textBeforeCursor[lastAtPos - 1]))) {
      const query = textBeforeCursor.slice(lastAtPos + 1);
      if (!/\s/.test(query)) {
        setIsMentionOpen(true);
        setMentionFilter(query);
        setMentionCursorPos(lastAtPos);
        return;
      }
    }

    setIsMentionOpen(false);
  };

  const handleSelectMention = (member: MentionMember) => {
    if (mentionCursorPos === null) return;

    const before = content.slice(0, mentionCursorPos);
    const after = content.slice(textareaRef.current?.selectionStart || content.length);
    const mentionTag = `@${member.fullName} `;
    const newContent = before + mentionTag + after;

    setContent(newContent);
    setMentionedUserIds((prev) => Array.from(new Set([...prev, member.id])));
    setIsMentionOpen(false);

    setTimeout(() => {
      if (textareaRef.current) {
        textareaRef.current.focus();
        const nextPos = (before + mentionTag).length;
        textareaRef.current.setSelectionRange(nextPos, nextPos);
      }
    }, 50);
  };

  // Chọn tệp cục bộ (Local Staging) - KHÔNG upload lên Cloudinary ngay
  const handleFileSelect = (e: React.ChangeEvent<HTMLInputElement>) => {
    const files = e.target.files;
    if (!files || files.length === 0) return;

    const MAX_FILE_SIZE = 25 * 1024 * 1024; // 25MB
    const newStaged: StagedLocalFile[] = [];

    for (let i = 0; i < files.length; i++) {
      const file = files[i];
      if (file.size > MAX_FILE_SIZE) {
        alert(
          t('chat:input.fileTooLarge', {
            fileName: file.name,
            defaultValue: `Tệp "${file.name}" vượt quá kích thước tối đa 25MB.`,
          })
        );
        continue;
      }
      newStaged.push({
        file,
        previewUrl: URL.createObjectURL(file),
      });
    }

    setStagedFiles((prev) => [...prev, ...newStaged]);

    if (fileInputRef.current) {
      fileInputRef.current.value = '';
    }
  };

  // Bấm X: Thu hồi blob URL và loại bỏ khỏi state (0 bytes rác trên Cloudinary)
  const handleRemoveFile = (index: number) => {
    setStagedFiles((prev) => {
      const target = prev[index];
      if (target?.previewUrl) {
        URL.revokeObjectURL(target.previewUrl);
      }
      return prev.filter((_, i) => i !== index);
    });
  };

  // Bấm Gửi: Upload các tệp đã staged lên Cloudinary -> lấy URL -> gửi tin nhắn
  const handleSend = async () => {
    if (disabled || isSending) return;
    if (!content.trim() && stagedFiles.length === 0) return;

    setIsSending(true);
    setUploadStatus(
      stagedFiles.length > 0
        ? t('chat:input.preparingUpload', {
            count: stagedFiles.length,
            defaultValue: `Đang chuẩn bị tải lên ${stagedFiles.length} tệp...`,
          })
        : null
    );

    try {
      const uploadedAttachments: FileAttachmentPayload[] = [];

      for (let i = 0; i < stagedFiles.length; i++) {
        const item = stagedFiles[i];
        setUploadStatus(
          t('chat:input.uploadingProgress', {
            current: i + 1,
            total: stagedFiles.length,
            fileName: item.file.name,
            defaultValue: `Đang tải tệp ${i + 1}/${stagedFiles.length}: ${item.file.name}...`,
          })
        );
        const res = await chatApi.uploadAttachment(projectId, item.file);
        uploadedAttachments.push({
          fileName: res.fileName,
          fileUrl: res.fileUrl,
          fileType: res.fileType || undefined,
          fileSize: res.fileSize || undefined,
        });
      }

      setUploadStatus(t('chat:input.sendingMessage', 'Đang gửi tin nhắn...'));
      await onSendMessage(content, {
        mentionedUserIds: mentionedUserIds.length > 0 ? mentionedUserIds : undefined,
        attachments: uploadedAttachments.length > 0 ? uploadedAttachments : undefined,
      });

      // Dọn dẹp blob URLs sau khi gửi thành công
      stagedFiles.forEach((item) => {
        if (item.previewUrl) {
          URL.revokeObjectURL(item.previewUrl);
        }
      });

      setContent('');
      setStagedFiles([]);
      setMentionedUserIds([]);
      if (textareaRef.current) {
        textareaRef.current.style.height = 'auto';
        textareaRef.current.focus();
      }
    } catch (err) {
      alert(
        extractErrorText(err) ??
          t('chat:input.sendError', 'Lỗi khi tải tệp lên hoặc gửi tin nhắn')
      );
    } finally {
      setIsSending(false);
      setUploadStatus(null);
    }
  };

  const handleKeyDown = (e: React.KeyboardEvent<HTMLTextAreaElement>) => {
    if (isMentionOpen) {
      // Khi popover mention đang mở, nhường phím cho popover xử lý
      return;
    }

    if (e.key === 'Enter' && !e.shiftKey) {
      e.preventDefault();
      handleSend();
    }
  };

  return (
    <div className="relative border-t border-outline-variant/30 bg-surface-container-low/70 p-3 flex flex-col gap-2">
      {/* Popover @Mention */}
      {isMentionOpen && (
        <MentionPopover
          members={members}
          filter={mentionFilter}
          onSelect={handleSelectMention}
          onClose={() => setIsMentionOpen(false)}
        />
      )}

      {/* Danh sách tệp đính kèm cục bộ (Local Staged) chuẩn bị gửi */}
      {stagedFiles.length > 0 && (
        <div className="flex flex-wrap gap-2 pt-1">
          {stagedFiles.map((item, idx) => (
            <FileAttachmentPreview
              key={idx}
              attachment={{
                fileName: item.file.name,
                fileUrl: item.previewUrl,
                fileType: item.file.type || undefined,
                fileSize: item.file.size,
              }}
              removable
              onRemove={() => handleRemoveFile(idx)}
            />
          ))}
        </div>
      )}

      {/* Hiển thị tiến trình tải tệp nếu đang gửi */}
      {uploadStatus && (
        <div className="text-[11px] text-primary flex items-center gap-1.5 px-1 font-medium animate-pulse">
          <span className="material-symbols-outlined text-[14px] animate-spin">progress_activity</span>
          <span>{uploadStatus}</span>
        </div>
      )}

      <div className="flex items-end gap-2">
        {/* Nút đính kèm tệp */}
        <input
          type="file"
          ref={fileInputRef}
          onChange={handleFileSelect}
          className="hidden"
          multiple
          disabled={disabled || isSending}
        />
        <button
          type="button"
          onClick={() => fileInputRef.current?.click()}
          disabled={disabled || isSending}
          className="w-9 h-9 rounded-xl flex items-center justify-center text-outline hover:text-on-surface hover:bg-surface-container transition-colors disabled:opacity-40 shrink-0"
          title={t('chat:input.attachTooltip', 'Đính kèm tệp hoặc ảnh')}
        >
          <span className="material-symbols-outlined text-[20px]">attach_file</span>
        </button>

        {/* Khung nhập văn bản đa dòng */}
        <div className="flex-1 min-w-0 bg-surface-container-lowest rounded-xl border border-outline-variant/60 focus-within:border-primary focus-within:ring-1 focus-within:ring-primary/20 transition-all p-1.5 flex items-center">
          <textarea
            ref={textareaRef}
            rows={1}
            value={content}
            onChange={handleInput}
            onKeyDown={handleKeyDown}
            placeholder={effectivePlaceholder}
            disabled={disabled || isSending}
            className="w-full bg-transparent resize-none text-xs text-on-surface placeholder:text-outline/70 focus:outline-none px-2 py-1 max-h-36 leading-relaxed"
          />
        </div>

        {/* Nút gửi */}
        <button
          type="button"
          onClick={handleSend}
          disabled={
            disabled ||
            isSending ||
            (!content.trim() && stagedFiles.length === 0)
          }
          className="w-9 h-9 rounded-xl bg-primary text-on-primary hover:bg-primary/90 flex items-center justify-center transition-colors shadow-sm disabled:opacity-40 disabled:cursor-not-allowed shrink-0 motion-press"
          title={t('chat:input.sendTooltip', 'Gửi tin nhắn (Enter)')}
        >
          {isSending ? (
            <span className="material-symbols-outlined text-[18px] animate-spin">
              progress_activity
            </span>
          ) : (
            <span className="material-symbols-outlined text-[18px]">send</span>
          )}
        </button>
      </div>
    </div>
  );
};
