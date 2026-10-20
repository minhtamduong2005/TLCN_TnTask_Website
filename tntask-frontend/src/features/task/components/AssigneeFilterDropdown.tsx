import React, { useEffect, useRef, useState } from 'react';
import { useTranslation } from 'react-i18next';

export interface AssigneeFilterMember {
  id: string;
  fullName: string;
  email?: string;
  avatarUrl?: string | null;
  userId?: string;
}

interface AssigneeFilterDropdownProps {
  members: AssigneeFilterMember[];
  selectedAssigneeId: string;
  onChange: (assigneeId: string) => void;
  className?: string;
}

export const AssigneeFilterDropdown: React.FC<AssigneeFilterDropdownProps> = ({
  members,
  selectedAssigneeId,
  onChange,
  className = '',
}) => {
  const { t } = useTranslation(['task', 'common']);
  const [isOpen, setIsOpen] = useState(false);
  const [searchTerm, setSearchTerm] = useState('');
  const dropdownRef = useRef<HTMLDivElement>(null);
  const searchInputRef = useRef<HTMLInputElement>(null);

  // Find currently selected member
  const selectedMember = members.find(
    (m) => (m.userId || m.id) === selectedAssigneeId
  );

  // Close when clicking outside
  useEffect(() => {
    const handleClickOutside = (event: MouseEvent) => {
      if (
        dropdownRef.current &&
        !dropdownRef.current.contains(event.target as Node)
      ) {
        setIsOpen(false);
      }
    };

    if (isOpen) {
      document.addEventListener('mousedown', handleClickOutside);
    }
    return () => {
      document.removeEventListener('mousedown', handleClickOutside);
    };
  }, [isOpen]);

  // Focus search input when dropdown opens (if member count > 5)
  useEffect(() => {
    if (isOpen && members.length > 5) {
      setTimeout(() => {
        searchInputRef.current?.focus();
      }, 50);
    }
    if (!isOpen) {
      setSearchTerm('');
    }
  }, [isOpen, members.length]);

  // Handle escape key
  useEffect(() => {
    const handleKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape' && isOpen) {
        setIsOpen(false);
      }
    };
    window.addEventListener('keydown', handleKeyDown);
    return () => window.removeEventListener('keydown', handleKeyDown);
  }, [isOpen]);

  // Filter members by search input
  const filteredMembers = members.filter((m) => {
    if (!searchTerm.trim()) return true;
    const term = searchTerm.toLowerCase();
    return (
      m.fullName.toLowerCase().includes(term) ||
      (m.email && m.email.toLowerCase().includes(term))
    );
  });

  return (
    <div className={`relative ${className}`} ref={dropdownRef}>
      {/* Trigger Button */}
      <button
        type="button"
        onClick={() => setIsOpen((prev) => !prev)}
        className={`w-full flex items-center justify-between gap-2 px-2.5 py-1.5 rounded-xl border text-xs font-medium transition-all cursor-pointer bg-surface text-on-surface shadow-2xs ${
          isOpen
            ? 'border-primary ring-2 ring-primary/20'
            : selectedMember
            ? 'border-primary/60 bg-primary/5 text-primary'
            : 'border-outline-variant hover:border-primary/50'
        }`}
        aria-haspopup="listbox"
        aria-expanded={isOpen}
      >
        <div className="flex items-center gap-2 min-w-0 flex-1 text-left">
          {selectedMember ? (
            <>
              {/* Member Avatar */}
              <div className="w-5 h-5 rounded-full overflow-hidden shrink-0 flex items-center justify-center text-[10px] font-bold bg-primary/20 text-primary border border-primary/30">
                {selectedMember.avatarUrl ? (
                  <img
                    src={selectedMember.avatarUrl}
                    alt={selectedMember.fullName}
                    className="w-full h-full object-cover"
                    onError={(e) => {
                      (e.currentTarget as HTMLElement).style.display = 'none';
                    }}
                  />
                ) : (
                  <span>{selectedMember.fullName.charAt(0).toUpperCase()}</span>
                )}
              </div>
              <span className="truncate font-semibold text-on-surface">
                {selectedMember.fullName}
              </span>
            </>
          ) : (
            <>
              <div className="w-5 h-5 rounded-full bg-surface-container flex items-center justify-center text-outline shrink-0">
                <span className="material-symbols-outlined text-[14px]">group</span>
              </div>
              <span className="truncate text-on-surface-variant font-normal">
                {t('task:filters.allAssignees', 'Tất cả người thực hiện')}
              </span>
            </>
          )}
        </div>

        <div className="flex items-center gap-1 shrink-0">
          {selectedMember && (
            <span
              role="button"
              tabIndex={0}
              title={t('common:actions.clear', 'Bỏ chọn')}
              onClick={(e) => {
                e.stopPropagation();
                onChange('');
              }}
              onKeyDown={(e) => {
                if (e.key === 'Enter' || e.key === ' ') {
                  e.stopPropagation();
                  onChange('');
                }
              }}
              className="p-0.5 rounded-full hover:bg-surface-container text-outline hover:text-on-surface transition-colors cursor-pointer"
            >
              <span className="material-symbols-outlined text-[14px] block">close</span>
            </span>
          )}
          <span
            className={`material-symbols-outlined text-[18px] text-outline transition-transform duration-200 ${
              isOpen ? 'rotate-180 text-primary' : ''
            }`}
          >
            expand_more
          </span>
        </div>
      </button>

      {/* Dropdown Menu Popover */}
      {isOpen && (
        <div className="absolute z-50 mt-1 left-0 w-full min-w-[220px] max-w-[320px] rounded-xl border border-outline-variant/60 bg-surface shadow-xl py-1.5 animate-fade-in text-xs font-normal">
          {/* Search box if many members */}
          {members.length > 5 && (
            <div className="px-2.5 pb-2 pt-1 border-b border-outline-variant/20">
              <div className="relative">
                <span className="material-symbols-outlined text-[15px] text-outline absolute left-2.5 top-1/2 -translate-y-1/2">
                  search
                </span>
                <input
                  ref={searchInputRef}
                  type="text"
                  value={searchTerm}
                  onChange={(e) => setSearchTerm(e.target.value)}
                  placeholder={t('task:filters.searchMembers', 'Tìm thành viên...')}
                  className="w-full pl-8 pr-2.5 py-1 rounded-lg border border-outline-variant/60 bg-surface-container-lowest text-xs text-on-surface focus:outline-none focus:ring-1 focus:ring-primary focus:border-primary"
                />
                {searchTerm && (
                  <button
                    type="button"
                    onClick={() => setSearchTerm('')}
                    className="absolute right-2 top-1/2 -translate-y-1/2 text-outline hover:text-on-surface"
                  >
                    <span className="material-symbols-outlined text-[14px]">close</span>
                  </button>
                )}
              </div>
            </div>
          )}

          {/* Option: All Assignees */}
          <div className="p-1">
            <button
              type="button"
              onClick={() => {
                onChange('');
                setIsOpen(false);
              }}
              className={`w-full flex items-center justify-between gap-2.5 px-2.5 py-2 rounded-lg text-left transition-colors cursor-pointer ${
                !selectedAssigneeId
                  ? 'bg-primary/10 text-primary font-semibold'
                  : 'hover:bg-surface-container text-on-surface'
              }`}
            >
              <div className="flex items-center gap-2.5 min-w-0">
                <div
                  className={`w-6 h-6 rounded-full flex items-center justify-center shrink-0 ${
                    !selectedAssigneeId
                      ? 'bg-primary text-on-primary'
                      : 'bg-surface-container-high text-outline'
                  }`}
                >
                  <span className="material-symbols-outlined text-[15px]">group</span>
                </div>
                <span className="truncate">{t('task:filters.allAssignees', 'Tất cả người thực hiện')}</span>
              </div>
              {!selectedAssigneeId && (
                <span className="material-symbols-outlined text-[16px] text-primary shrink-0">
                  check
                </span>
              )}
            </button>
          </div>

          <div className="border-t border-outline-variant/20 my-1" />

          {/* Members list */}
          <div className="max-h-56 overflow-y-auto p-1 space-y-0.5">
            {filteredMembers.length === 0 ? (
              <div className="py-4 text-center text-outline text-[11px]">
                {t('common:empty.noResults', 'Không tìm thấy thành viên')}
              </div>
            ) : (
              filteredMembers.map((m) => {
                const memberUserId = m.userId || m.id;
                const isSelected = selectedAssigneeId === memberUserId;
                return (
                  <button
                    key={memberUserId}
                    type="button"
                    onClick={() => {
                      onChange(memberUserId);
                      setIsOpen(false);
                    }}
                    className={`w-full flex items-center justify-between gap-2.5 px-2.5 py-1.5 rounded-lg text-left transition-colors cursor-pointer ${
                      isSelected
                        ? 'bg-primary/10 text-primary font-semibold'
                        : 'hover:bg-surface-container text-on-surface'
                    }`}
                  >
                    <div className="flex items-center gap-2.5 min-w-0 flex-1">
                      {/* Avatar */}
                      <div className="w-6 h-6 rounded-full overflow-hidden shrink-0 flex items-center justify-center text-[10px] font-bold bg-primary/20 text-primary border border-primary/20">
                        {m.avatarUrl ? (
                          <img
                            src={m.avatarUrl}
                            alt={m.fullName}
                            className="w-full h-full object-cover"
                            onError={(e) => {
                              (e.currentTarget as HTMLElement).style.display = 'none';
                            }}
                          />
                        ) : (
                          <span>{m.fullName.charAt(0).toUpperCase()}</span>
                        )}
                      </div>

                      {/* Name & Email */}
                      <div className="min-w-0 flex-1">
                        <p className="truncate text-xs leading-tight font-medium">
                          {m.fullName}
                        </p>
                        {m.email && (
                          <p className="truncate text-[10px] text-outline leading-tight mt-0.5">
                            {m.email}
                          </p>
                        )}
                      </div>
                    </div>

                    {isSelected && (
                      <span className="material-symbols-outlined text-[16px] text-primary shrink-0 ml-1">
                        check
                      </span>
                    )}
                  </button>
                );
              })
            )}
          </div>
        </div>
      )}
    </div>
  );
};
