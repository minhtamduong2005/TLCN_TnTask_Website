import React, { useEffect, useState } from 'react';
import { useTranslation } from 'react-i18next';

export interface MentionMember {
  id: string;
  fullName: string;
  email?: string;
  avatarUrl?: string | null;
}

interface MentionPopoverProps {
  members: MentionMember[];
  filter: string;
  onSelect: (member: MentionMember) => void;
  onClose: () => void;
}

export const MentionPopover: React.FC<MentionPopoverProps> = ({
  members,
  filter,
  onSelect,
  onClose,
}) => {
  const { t } = useTranslation(['chat', 'common']);
  const [selectedIndex, setSelectedIndex] = useState(0);

  const filteredMembers = members.filter((m) => {
    const q = filter.toLowerCase().trim();
    return (
      m.fullName.toLowerCase().includes(q) ||
      (m.email && m.email.toLowerCase().includes(q))
    );
  }).slice(0, 8); // Giới hạn 8 người gợi ý

  useEffect(() => {
    setSelectedIndex(0);
  }, [filter]);

  useEffect(() => {
    const handleKeyDown = (e: KeyboardEvent) => {
      if (filteredMembers.length === 0) return;

      if (e.key === 'ArrowDown') {
        e.preventDefault();
        setSelectedIndex((prev) => (prev + 1) % filteredMembers.length);
      } else if (e.key === 'ArrowUp') {
        e.preventDefault();
        setSelectedIndex((prev) =>
          prev === 0 ? filteredMembers.length - 1 : prev - 1
        );
      } else if (e.key === 'Enter') {
        e.preventDefault();
        if (filteredMembers[selectedIndex]) {
          onSelect(filteredMembers[selectedIndex]);
        }
      } else if (e.key === 'Escape') {
        e.preventDefault();
        onClose();
      }
    };

    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [filteredMembers, selectedIndex, onSelect, onClose]);

  if (filteredMembers.length === 0) {
    return null;
  }

  return (
    <div className="absolute bottom-full left-0 mb-2 w-72 max-h-56 overflow-y-auto bg-surface-container-lowest border border-outline-variant/60 rounded-xl shadow-xl z-30 p-1 divide-y divide-outline-variant/20 animate-in fade-in duration-150">
      <div className="px-3 py-1.5 text-[11px] font-semibold text-outline tracking-wider uppercase">
        {t('chat:mention.header', 'Gợi ý thành viên (@)')}
      </div>
      <div className="py-1">
        {filteredMembers.map((member, idx) => {
          const isSelected = idx === selectedIndex;
          return (
            <button
              key={member.id}
              type="button"
              onClick={() => onSelect(member)}
              onMouseEnter={() => setSelectedIndex(idx)}
              className={`w-full flex items-center gap-2.5 px-3 py-2 rounded-lg text-left transition-colors ${
                isSelected
                  ? 'bg-primary/10 text-primary font-medium'
                  : 'text-on-surface hover:bg-surface-container'
              }`}
            >
              <div className="w-7 h-7 rounded-full bg-primary-container/20 text-primary font-bold text-xs flex items-center justify-center shrink-0 overflow-hidden">
                {member.avatarUrl ? (
                  <img
                    src={member.avatarUrl}
                    alt={member.fullName}
                    className="w-full h-full object-cover"
                  />
                ) : (
                  member.fullName.charAt(0).toUpperCase()
                )}
              </div>
              <div className="flex-1 min-w-0">
                <p className="text-xs font-semibold truncate leading-none">
                  {member.fullName}
                </p>
                <p className="text-[10px] text-outline truncate mt-0.5">
                  {member.email}
                </p>
              </div>
            </button>
          );
        })}
      </div>
    </div>
  );
};
