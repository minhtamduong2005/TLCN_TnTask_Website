import React, { useState } from 'react';
import { useTranslation } from 'react-i18next';
import { getTaskPriorityLabel } from '@/shared/utils/taskStatusLabel';
import { AiSuggestion, ChatMessage } from '../types/chat.types';
import { FileAttachmentPreview } from './FileAttachmentPreview';
import { chatApi } from '../api/chatApi';
import { EditAiSuggestionModal, EditAiSuggestionSubmitData } from '@/shared/components/EditAiSuggestionModal';
import { extractErrorText } from '@/shared/utils/uiMessage';



interface MessageItemProps {

  message: ChatMessage;

  isSelf?: boolean;

  onOpenThread?: (message: ChatMessage) => void;

}



export const MessageItem: React.FC<MessageItemProps> = ({

  message,

  isSelf = false,

  onOpenThread,

}) => {
  const { t } = useTranslation(['chat', 'common', 'task']);

  const [isExtracting, setIsExtracting] = useState(false);

  const [suggestions, setSuggestions] = useState<AiSuggestion[]>([]);
  const [convertingId, setConvertingId] = useState<string | null>(null);
  const [editingSuggestion, setEditingSuggestion] = useState<AiSuggestion | null>(null);
  const [actionError, setActionError] = useState<{ id: string; message: string } | null>(null);



  const handleExtractTasks = async () => {

    setIsExtracting(true);

    try {

      const data = await chatApi.extractTasksFromMessage(message.id);

      setSuggestions(data);

      if (data.length === 0) {

        alert('AI không phát hiện công việc (Action Item) nào cần làm trong tin nhắn này.');

      }

    } catch (err) {

      console.error('Lỗi trích xuất AI:', err);

      alert(extractErrorText(err) ?? 'Lỗi khi trích xuất công việc bằng AI');

    } finally {

      setIsExtracting(false);

    }

  };



  // #69: lỗi convert/reject hiện cho người dùng, rồi tải lại gợi ý để trạng thái và nút khớp server
  // (ví dụ 409 khi người khác vừa xử lý; api-client không giữ mã HTTP nên mọi lỗi đều tải lại)
  const handleSuggestionActionError = (suggestionId: string, err: unknown, fallback: string) => {
    setActionError({ id: suggestionId, message: extractErrorText(err) ?? fallback });
    chatApi
      .getSuggestionsForMessage(message.id)
      .then(setSuggestions)
      .catch(() => {});
  };

  const handleConvertToTask = async (suggestionId: string) => {
    setConvertingId(suggestionId);
    setActionError(null);
    try {
      await chatApi.convertSuggestionToTask(suggestionId);
      setSuggestions((prev) =>
        prev.map((s) => (s.id === suggestionId ? { ...s, status: 'ACCEPTED' } : s))
      );
    } catch (err) {
      handleSuggestionActionError(
        suggestionId,
        err,
        t('chat:ai.errors.convert', 'Không tạo được công việc từ gợi ý')
      );
    } finally {
      setConvertingId(null);
    }
  };

  const handleEditAndConvert = async (data: EditAiSuggestionSubmitData) => {
    if (!editingSuggestion) return;
    setConvertingId(editingSuggestion.id);
    setActionError(null);
    try {
      await chatApi.convertSuggestionToTask(editingSuggestion.id, data);
      setSuggestions((prev) =>
        prev.map((s) => (s.id === editingSuggestion.id ? { ...s, status: 'ACCEPTED', title: data.title } : s))
      );
    } catch (err) {
      handleSuggestionActionError(
        editingSuggestion.id,
        err,
        t('chat:ai.errors.convert', 'Không tạo được công việc từ gợi ý')
      );
      throw err;
    } finally {
      setConvertingId(null);
    }
  };

  const [restoringId, setRestoringId] = useState<string | null>(null);

  const handleRejectSuggestion = async (suggestionId: string) => {
    setActionError(null);
    try {
      await chatApi.rejectSuggestion(suggestionId);
      setSuggestions((prev) =>
        prev.map((s) => (s.id === suggestionId ? { ...s, status: 'REJECTED' } : s))
      );
    } catch (err) {
      handleSuggestionActionError(
        suggestionId,
        err,
        t('chat:ai.errors.reject', 'Không bỏ qua được gợi ý')
      );
    }
  };

  const handleRestoreSuggestion = async (suggestionId: string) => {
    setRestoringId(suggestionId);
    setActionError(null);
    try {
      await chatApi.restoreSuggestion(suggestionId);
      setSuggestions((prev) =>
        prev.map((s) => (s.id === suggestionId ? { ...s, status: 'PENDING' } : s))
      );
    } catch (err) {
      handleSuggestionActionError(
        suggestionId,
        err,
        t('chat:ai.errors.restore', 'Không khôi phục được gợi ý')
      );
    } finally {
      setRestoringId(null);
    }
  };



  const formatTime = (isoString: string) => {

    try {

      let d = new Date(isoString);

      if (isNaN(d.getTime()) || d.getTime() < 946684800000) {

        d = new Date();

      }

      const now = new Date();

      const isToday = d.toDateString() === now.toDateString();



      const hours = d.getHours().toString().padStart(2, '0');

      const minutes = d.getMinutes().toString().padStart(2, '0');



      if (isToday) {

        return `${hours}:${minutes}`;

      }

      return `${d.getDate()}/${d.getMonth() + 1} ${hours}:${minutes}`;

    } catch {

      return '';

    }

  };



  // Làm nổi bật cú pháp @tên thành viên trong nội dung

  const renderFormattedContent = (content: string) => {

    const parts = content.split(/(@[^\s]+)/g);

    return parts.map((part, index) => {

      if (part.startsWith('@')) {

        return (

          <span

            key={index}

            className="inline-block px-1.5 py-0.2 rounded-md bg-primary/10 text-primary font-semibold text-xs mx-0.5"

          >

            {part}

          </span>

        );

      }

      return part;

    });

  };



  return (

    <div

      className={`group flex items-start gap-3 p-2 rounded-xl transition-colors hover:bg-surface-container-low/80 ${

        isSelf ? 'bg-primary/5' : ''

      }`}

    >

      {/* Avatar người gửi */}

      <div className="w-8 h-8 rounded-full bg-primary-container/20 text-primary font-bold text-xs flex items-center justify-center shrink-0 overflow-hidden shadow-2xs">

        {message.sender.avatarUrl ? (

          <img

            src={message.sender.avatarUrl}

            alt={message.sender.fullName}

            className="w-full h-full object-cover"

          />

        ) : (

          message.sender.fullName.charAt(0).toUpperCase()

        )}

      </div>



      {/* Nội dung tin nhắn */}

      <div className="flex-1 min-w-0">

        <div className="flex items-center gap-2 flex-wrap mb-1">

          <span className="text-xs font-semibold text-on-surface">

            {message.sender.fullName}

          </span>

          {isSelf && (

            <span className="text-[10px] font-medium px-1.5 py-0.2 rounded bg-surface-container-high text-on-surface-variant">

              Bạn

            </span>

          )}

          <span className="text-[10px] text-outline">

            {formatTime(message.sentAt)}

          </span>



          {message.isPending && (

            <span className="inline-flex items-center gap-1 text-[10px] text-outline">

              <span className="material-symbols-outlined text-[12px] animate-spin">

                progress_activity

              </span>

              Đang gửi...

            </span>

          )}



          {message.isFailed && (

            <span className="inline-flex items-center gap-1 text-[10px] text-error font-medium">

              <span className="material-symbols-outlined text-[14px]">error</span>

              Gửi thất bại

            </span>

          )}

        </div>



        {/* Nội dung text */}

        <div className="text-xs text-on-surface leading-relaxed break-words whitespace-pre-wrap">

          {renderFormattedContent(message.content)}

        </div>



        {/* Danh sách tệp đính kèm */}

        {message.attachments && message.attachments.length > 0 && (

          <div className="flex flex-wrap gap-2 mt-2">

            {message.attachments.map((att) => (

              <FileAttachmentPreview key={att.id} attachment={att} />

            ))}

          </div>

        )}



        {/* Luồng trả lời (Thread) & Nút hành động */}

        <div className="flex items-center gap-3 mt-2">

          {message.replyCount > 0 && onOpenThread && (

            <button

              type="button"

              onClick={() => onOpenThread(message)}

              className="inline-flex items-center gap-1.5 text-[11px] font-medium text-primary hover:underline transition-colors py-0.5"

            >

              <span className="material-symbols-outlined text-[14px]">forum</span>

              <span>{message.replyCount} phản hồi</span>

            </button>

          )}



          {onOpenThread && (

            <button

              type="button"

              onClick={() => onOpenThread(message)}

              className="opacity-60 group-hover:opacity-100 text-[11px] text-outline hover:text-primary hover:bg-surface-container px-2 py-0.5 rounded-lg inline-flex items-center gap-1 transition-all"

              title="Trả lời trong luồng"

            >

              <span className="material-symbols-outlined text-[14px]">reply</span>

              <span>Trả lời</span>

            </button>

          )}



          {/* Nút trích xuất AI */}

          <button

            type="button"

            onClick={handleExtractTasks}

            disabled={isExtracting}

            className="opacity-0 group-hover:opacity-100 text-[11px] text-primary hover:text-primary-container inline-flex items-center gap-1 transition-opacity py-0.5 font-medium ml-1"

            title="Trích xuất công việc bằng AI"

          >

            {isExtracting ? (

              <span className="material-symbols-outlined text-[14px] animate-spin">

                progress_activity

              </span>

            ) : (

              <span className="material-symbols-outlined text-[14px]">auto_awesome</span>

            )}

            <span>Trích xuất AI</span>

          </button>

        </div>



        {/* Khối hiển thị gợi ý AI trích xuất */}

        {suggestions.length > 0 && (

          <div className="mt-2.5 p-3 rounded-xl bg-primary/5 border border-primary/20 space-y-2 animate-fade-in">

            <div className="flex items-center justify-between">

              <div className="flex items-center gap-1.5 text-primary text-xs font-semibold">

                <span className="material-symbols-outlined text-[16px]">auto_awesome</span>

                <span>{t('chat:ai.detectedCount', { count: suggestions.length, defaultValue: 'Gợi ý công việc AI phát hiện ({{count}})' })}</span>

              </div>

              <button

                type="button"

                onClick={() => setSuggestions([])}

                className="text-outline hover:text-on-surface"

              >

                <span className="material-symbols-outlined text-[14px]">close</span>

              </button>

            </div>



            <div className="space-y-2 pt-1">

              {suggestions.map((s) => (

                <div

                  key={s.id}

                  className="p-2.5 rounded-lg bg-surface border border-outline-variant/30 flex flex-col sm:flex-row sm:items-center justify-between gap-2 shadow-2xs"

                >

                  <div className="space-y-1">

                    <div className="flex items-center gap-2">

                      <span className="text-xs font-semibold text-on-surface">{s.title}</span>

                      {s.suggestedPriority && (

                        <span

                          className={`text-[10px] px-1.5 py-0.2 rounded font-medium ${

                            s.suggestedPriority === 'URGENT'

                              ? 'bg-rose-500/10 text-rose-600'

                              : s.suggestedPriority === 'HIGH'

                              ? 'bg-amber-500/10 text-amber-600'

                              : 'bg-primary/10 text-primary'

                          }`}

                        >

                          {getTaskPriorityLabel(s.suggestedPriority, t)}

                        </span>

                      )}

                    </div>

                    <div className="flex flex-wrap items-center gap-2 pt-0.5">
                      {s.suggestedAssignee ? (
                        <span
                          className="inline-flex items-center gap-1 text-[10px] px-2 py-0.5 rounded-full bg-blue-500/10 text-blue-700 dark:text-blue-300 font-semibold border border-blue-500/20 max-w-full"
                          title={t('chat:ai.assigneeTooltip', { name: s.suggestedAssignee, defaultValue: 'Người nhận: {{name}}' })}
                        >
                          <span className="material-symbols-outlined text-[12px] shrink-0">person</span>
                          <span className="truncate">{t('chat:ai.assignedTo', { name: s.suggestedAssignee, defaultValue: 'Giao cho: {{name}}' })}</span>
                        </span>
                      ) : (
                        <span className="inline-flex items-center gap-1 text-[10px] px-2 py-0.5 rounded-full bg-surface-container text-on-surface-variant border border-outline-variant/30">
                          <span className="material-symbols-outlined text-[12px]">person_off</span>
                          <span>{t('chat:ai.noAssignee', 'Chưa chỉ định người nhận')}</span>
                        </span>
                      )}

                      {s.suggestedDeadline && (
                        <span className="inline-flex items-center gap-1 text-[10px] px-2 py-0.5 rounded-full bg-purple-500/10 text-purple-700 dark:text-purple-300 font-semibold border border-purple-500/20">
                          <span className="material-symbols-outlined text-[12px]">calendar_today</span>
                          <span>{t('chat:ai.deadlineChip', { value: s.suggestedDeadline, defaultValue: 'Hạn chót: {{value}}' })}</span>
                        </span>
                      )}
                    </div>

                  </div>



                  <div className="flex flex-col sm:items-end gap-1 shrink-0">
                  <div className="flex items-center gap-1.5">

                    {s.status === 'ACCEPTED' ? (

                      <span className="inline-flex items-center gap-1 text-[11px] font-semibold text-emerald-600">

                        <span className="material-symbols-outlined text-[14px]">check_circle</span>

                        {t('chat:ai.created', 'Đã tạo Task')}

                      </span>

                    ) : s.status === 'REJECTED' ? (
                      <div className="flex items-center gap-1.5">
                        <span className="text-[11px] text-outline italic">{t('chat:ai.dismissed', 'Đã bỏ qua')}</span>
                        {s.canReview && (
                          <button
                            type="button"
                            onClick={() => handleRestoreSuggestion(s.id)}
                            disabled={restoringId === s.id}
                            className="text-[11px] text-primary hover:underline font-semibold inline-flex items-center gap-0.5 ml-1 transition-colors motion-press cursor-pointer"
                            title={t('chat:ai.restoreTooltip', 'Khôi phục lại đề xuất này để tạo Task')}
                          >
                            <span className="material-symbols-outlined text-[13px]">
                              {restoringId === s.id ? 'progress_activity' : 'undo'}
                            </span>
                            <span>{t('chat:ai.restore', 'Khôi phục')}</span>
                          </button>
                        )}
                      </div>
                    ) : s.status !== 'PENDING' ? (
                      // #69: EDITED (hoặc trạng thái khác) đã xử lý, không còn nút thao tác
                      <span className="text-[11px] text-outline italic">{t('chat:ai.processed', 'Đã xử lý')}</span>
                    ) : !s.canReview ? (
                      <span className="text-[11px] text-outline italic">
                        {t('chat:ai.awaitingManagerReview', 'Chờ Trưởng dự án duyệt')}
                      </span>
                    ) : (

                      <>

                        <button

                          type="button"

                          onClick={() => handleConvertToTask(s.id)}

                          disabled={convertingId === s.id}

                          className="px-2.5 py-1 rounded-lg bg-primary hover:bg-primary-container text-on-primary font-medium text-[11px] flex items-center gap-1 transition-all motion-press disabled:opacity-50"

                        >

                          {convertingId === s.id ? (

                            <span className="material-symbols-outlined text-[12px] animate-spin">

                              progress_activity

                            </span>

                          ) : (

                            <span className="material-symbols-outlined text-[14px]">add_task</span>

                          )}

                          <span>{t('chat:ai.createTask', 'Tạo Task')}</span>

                        </button>

                        <button
                          type="button"
                          onClick={() => setEditingSuggestion(s)}
                          disabled={convertingId === s.id}
                          className="px-2 py-1 rounded-lg bg-surface-container-high hover:bg-surface-container-highest text-on-surface font-medium text-[11px] flex items-center gap-1 transition-all motion-press disabled:opacity-50"
                          title={t('chat:ai.editAndAccept', 'Chỉnh sửa trước khi tạo Task')}
                        >
                          <span className="material-symbols-outlined text-[13px]">edit</span>
                          <span>{t('chat:ai.edit', 'Sửa')}</span>
                        </button>

                        <button

                          type="button"

                          onClick={() => handleRejectSuggestion(s.id)}

                          className="px-2 py-1 rounded-lg hover:bg-surface-container-high text-outline hover:text-on-surface text-[11px] transition-colors"

                        >

                          {t('chat:ai.dismiss', 'Bỏ qua')}

                        </button>

                      </>

                    )}

                  </div>
                  {actionError?.id === s.id && (
                    <span role="alert" className="text-[11px] text-error max-w-xs sm:text-right">
                      {actionError.message}
                    </span>
                  )}
                  </div>

                </div>

              ))}

            </div>

          </div>

        )}

      </div>

      {editingSuggestion && (
        <EditAiSuggestionModal
          isOpen={!!editingSuggestion}
          onClose={() => setEditingSuggestion(null)}
          suggestion={{
            id: editingSuggestion.id,
            title: editingSuggestion.title,
            description: editingSuggestion.description,
            suggestedPriority: editingSuggestion.suggestedPriority,
            suggestedDeadline: editingSuggestion.suggestedDeadline,
            suggestedAssignee: editingSuggestion.suggestedAssignee,
            sourceReference: editingSuggestion.sourceReference,
          }}
          projectId={message.projectId}
          onSubmit={handleEditAndConvert}
          isSubmitting={convertingId === editingSuggestion.id}
        />
      )}
    </div>

  );

};

