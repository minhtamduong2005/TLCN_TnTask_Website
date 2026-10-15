import React, { useRef, useState } from 'react';
import { chatApi } from '../api/chatApi';
import { FileAttachmentPayload } from '../types/chat.types';
import { FileAttachmentPreview } from './FileAttachmentPreview';
import { MentionMember, MentionPopover } from './MentionPopover';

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
  placeholder = 'Nhập tin nhắn... (Gõ @ để nhắc tên, Shift+Enter để xuống dòng)',
  disabled = false,
}) => {
  const [content, setContent] = useState('');
  const [stagedAttachments, setStagedAttachments] = useState<FileAttachmentPayload[]>([]);
  const [mentionedUserIds, setMentionedUserIds] = useState<string[]>([]);
  const [isUploading, setIsUploading] = useState(false);
  const [isSending, setIsSending] = useState(false);

  // Mention Popover state
  const [isMentionOpen, setIsMentionOpen] = useState(false);
  const [mentionFilter, setMentionFilter] = useState('');
  const [mentionCursorPos, setMentionCursorPos] = useState<number | null>(null);

  const textareaRef = useRef<HTMLTextAreaElement>(null);
  const fileInputRef = useRef<HTMLInputElement>(null);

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

  const handleFileUpload = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const files = e.target.files;
    if (!files || files.length === 0) return;

    setIsUploading(true);
    try {
      for (let i = 0; i < files.length; i++) {
        const file = files[i];
        const res = await chatApi.uploadAttachment(projectId, file);
        setStagedAttachments((prev) => [
          ...prev,
          {
            fileName: res.fileName,
            fileUrl: res.fileUrl,
            fileType: res.fileType || undefined,
            fileSize: res.fileSize || undefined,
          },
        ]);
      }
    } catch (err: any) {
      alert(err?.message || 'Lỗi khi tải tệp lên');
    } finally {
      setIsUploading(false);
      if (fileInputRef.current) {
        fileInputRef.current.value = '';
      }
    }
  };

  const handleRemoveAttachment = (index: number) => {
    setStagedAttachments((prev) => prev.filter((_, i) => i !== index));
  };

  const handleSend = async () => {
    if (disabled || isSending || isUploading) return;
    if (!content.trim() && stagedAttachments.length === 0) return;

    setIsSending(true);
    try {
      await onSendMessage(content, {
        mentionedUserIds,
        attachments: stagedAttachments,
      });

      setContent('');
      setStagedAttachments([]);
      setMentionedUserIds([]);
      if (textareaRef.current) {
        textareaRef.current.style.height = 'auto';
        textareaRef.current.focus();
      }
    } finally {
      setIsSending(false);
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

      {/* Danh sách tệp đính kèm chuẩn bị gửi */}
      {stagedAttachments.length > 0 && (
        <div className="flex flex-wrap gap-2 pt-1">
          {stagedAttachments.map((att, idx) => (
            <FileAttachmentPreview
              key={idx}
              attachment={att}
              removable
              onRemove={() => handleRemoveAttachment(idx)}
            />
          ))}
        </div>
      )}

      <div className="flex items-end gap-2">
        {/* Nút đính kèm tệp */}
        <input
          type="file"
          ref={fileInputRef}
          onChange={handleFileUpload}
          className="hidden"
          multiple
        />
        <button
          type="button"
          onClick={() => fileInputRef.current?.click()}
          disabled={disabled || isUploading}
          className="w-9 h-9 rounded-xl flex items-center justify-center text-outline hover:text-on-surface hover:bg-surface-container transition-colors disabled:opacity-40 shrink-0"
          title="Đính kèm tệp hoặc ảnh"
        >
          {isUploading ? (
            <span className="material-symbols-outlined text-[20px] animate-spin text-primary">
              progress_activity
            </span>
          ) : (
            <span className="material-symbols-outlined text-[20px]">attach_file</span>
          )}
        </button>

        {/* Khung nhập văn bản đa dòng */}
        <div className="flex-1 min-w-0 bg-surface-container-lowest rounded-xl border border-outline-variant/60 focus-within:border-primary focus-within:ring-1 focus-within:ring-primary/20 transition-all p-1.5 flex items-center">
          <textarea
            ref={textareaRef}
            rows={1}
            value={content}
            onChange={handleInput}
            onKeyDown={handleKeyDown}
            placeholder={placeholder}
            disabled={disabled}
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
            isUploading ||
            (!content.trim() && stagedAttachments.length === 0)
          }
          className="w-9 h-9 rounded-xl bg-primary text-on-primary hover:bg-primary/90 flex items-center justify-center transition-colors shadow-sm disabled:opacity-40 disabled:cursor-not-allowed shrink-0 motion-press"
          title="Gửi tin nhắn (Enter)"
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
