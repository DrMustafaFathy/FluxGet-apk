import React from 'react';
import { EyeOff, Pin, Plus, X } from 'lucide-react';
import type { BrowserProfile, BrowserTab } from '../types';
import { getDisplayHost } from '../utils/browser';

interface TabDrawerProps {
  open: boolean;
  onClose: () => void;
  tabs: BrowserTab[];
  activeTabId: string;
  profiles: BrowserProfile[];
  onSelectTab: (id: string) => void;
  onCloseTab: (id: string) => void;
  onTogglePin: (id: string) => void;
  onNewTab: (isIncognito: boolean) => void;
}

export function TabDrawer({
  open,
  onClose,
  tabs,
  activeTabId,
  profiles,
  onSelectTab,
  onCloseTab,
  onTogglePin,
  onNewTab,
}: TabDrawerProps) {
  if (!open) return null;

  const normalTabs = tabs.filter((t) => !t.isIncognito);
  const incognitoTabs = tabs.filter((t) => t.isIncognito);

  const renderSection = (title: string, items: BrowserTab[], isIncognito: boolean) => (
    <div className="space-y-2">
      <div className="flex items-center justify-between">
        <span className="flex items-center gap-1.5 text-xs font-semibold uppercase tracking-wider cb-text-muted">
          {isIncognito && <EyeOff size={13} />}
          {title} ({items.length})
        </span>
        <button
          type="button"
          onClick={() => {
            onNewTab(isIncognito);
            onClose();
          }}
          className="inline-flex items-center gap-1 rounded-lg px-2 py-1 text-xs font-medium cb-btn-ghost"
          style={{ color: 'var(--cb-primary)' }}
        >
          <Plus size={13} />
          New
        </button>
      </div>

      {items.length === 0 ? (
        <div className="rounded-xl border border-dashed cb-border px-3 py-4 text-center text-xs cb-text-muted">
          No {isIncognito ? 'incognito' : 'normal'} tabs open
        </div>
      ) : (
        <div className="space-y-1.5">
          {items
            .slice()
            .sort((a, b) => Number(b.isPinned) - Number(a.isPinned))
            .map((tab) => {
              const active = tab.id === activeTabId;
              const profile = profiles.find((p) => p.id === tab.profileId);
              return (
                <div
                  key={tab.id}
                  className="flex items-center gap-2 rounded-xl border p-2.5 transition"
                  style={{
                    borderColor: active ? 'var(--cb-primary)' : 'var(--cb-border)',
                    backgroundColor: active ? 'var(--cb-primary-soft)' : 'var(--cb-card)',
                  }}
                >
                  <button
                    type="button"
                    onClick={() => {
                      onSelectTab(tab.id);
                      onClose();
                    }}
                    className="flex min-w-0 flex-1 items-center gap-2 text-left"
                  >
                    <span
                      className="h-2.5 w-2.5 shrink-0 rounded-full"
                      style={{ backgroundColor: profile?.color || 'var(--cb-primary)' }}
                    />
                    <div className="min-w-0 flex-1">
                      <div className="truncate text-xs font-semibold">
                        {tab.title || 'New Tab'}
                      </div>
                      <div className="truncate text-[11px] cb-text-muted">
                        {tab.url ? getDisplayHost(tab.url) : 'Start Page'}
                      </div>
                    </div>
                  </button>
                  <button
                    type="button"
                    onClick={() => onTogglePin(tab.id)}
                    title={tab.isPinned ? 'Unpin tab' : 'Pin tab'}
                    className="rounded-lg p-1.5 cb-btn-ghost"
                    style={{ color: tab.isPinned ? 'var(--cb-primary)' : 'var(--cb-text-muted)' }}
                  >
                    <Pin size={13} />
                  </button>
                  <button
                    type="button"
                    onClick={() => onCloseTab(tab.id)}
                    title="Close tab"
                    className="rounded-lg p-1.5 cb-text-muted hover:text-red-500"
                  >
                    <X size={13} />
                  </button>
                </div>
              );
            })}
        </div>
      )}
    </div>
  );

  return (
    <div className="fixed inset-0 z-50 flex justify-end bg-black/45" onClick={onClose}>
      <div
        className="flex h-full w-full max-w-sm flex-col border-l cb-border shadow-xl"
        style={{ backgroundColor: 'var(--cb-surface)' }}
        onClick={(e) => e.stopPropagation()}
      >
        <div className="flex items-center justify-between border-b cb-border px-4 py-3">
          <h2 className="text-sm font-bold">Tabs ({tabs.length})</h2>
          <button
            type="button"
            onClick={onClose}
            className="rounded-lg p-1.5 cb-text-muted cb-btn-ghost"
            aria-label="Close tab drawer"
          >
            <X size={16} />
          </button>
        </div>

        <div className="flex-1 space-y-6 overflow-y-auto p-4">
          {renderSection('Normal', normalTabs, false)}
          {renderSection('Incognito', incognitoTabs, true)}
        </div>
      </div>
    </div>
  );
}
