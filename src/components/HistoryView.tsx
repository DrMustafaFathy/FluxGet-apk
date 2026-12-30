import React, { useMemo, useState } from 'react';
import { Clock, ExternalLink, Search, Trash2 } from 'lucide-react';
import type { HistoryItem } from '../types';
import { formatRelativeTime, getDisplayHost } from '../utils/browser';

interface HistoryViewProps {
  history: HistoryItem[];
  onOpenUrl: (url: string, inNewTab?: boolean) => void;
  onDeleteItem: (id: string) => void;
  onClearAll: () => void;
}

export function HistoryView({
  history,
  onOpenUrl,
  onDeleteItem,
  onClearAll,
}: HistoryViewProps) {
  const [query, setQuery] = useState('');

  const filtered = useMemo(() => {
    const q = query.trim().toLowerCase();
    if (!q) return history;
    return history.filter(
      (h) => h.title.toLowerCase().includes(q) || h.url.toLowerCase().includes(q),
    );
  }, [history, query]);

  return (
    <div className="h-full overflow-y-auto p-4 sm:p-6">
      <div className="mx-auto max-w-4xl space-y-5">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-2">
            <Clock size={20} style={{ color: 'var(--cb-primary)' }} />
            <h1 className="text-xl font-bold">History</h1>
            <span className="text-xs cb-text-muted">({history.length})</span>
          </div>
          {history.length > 0 && (
            <button
              type="button"
              onClick={onClearAll}
              className="inline-flex items-center gap-1.5 rounded-xl border cb-border px-3 py-1.5 text-xs font-medium cb-btn-ghost"
              style={{ color: 'var(--cb-danger)' }}
            >
              <Trash2 size={14} />
              Clear all
            </button>
          )}
        </div>

        <div className="flex items-center gap-2 rounded-xl cb-input px-3 py-2">
          <Search size={14} className="cb-text-muted" />
          <input
            type="text"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            placeholder="Search browsing history"
            className="w-full bg-transparent text-xs outline-none"
          />
        </div>

        <div className="space-y-2">
          {filtered.length === 0 ? (
            <div className="rounded-2xl border border-dashed cb-border p-8 text-center text-sm cb-text-muted">
              {history.length === 0
                ? 'No browsing history recorded yet. Incognito tabs are never saved here.'
                : 'No history items match your search.'}
            </div>
          ) : (
            filtered.map((item) => (
              <div key={item.id} className="flex items-center gap-3 rounded-2xl cb-card p-3">
                <button
                  type="button"
                  onClick={() => onOpenUrl(item.url)}
                  className="min-w-0 flex-1 text-left"
                >
                  <div className="truncate text-sm font-semibold">{item.title}</div>
                  <div className="truncate text-xs cb-text-muted">
                    {getDisplayHost(item.url)} · {formatRelativeTime(item.visitedAt)}
                  </div>
                </button>
                <button
                  type="button"
                  onClick={() => onOpenUrl(item.url, true)}
                  className="rounded-lg p-1.5 cb-text-muted cb-btn-ghost"
                  title="Open in new tab"
                >
                  <ExternalLink size={14} />
                </button>
                <button
                  type="button"
                  onClick={() => onDeleteItem(item.id)}
                  className="rounded-lg p-1.5 cb-text-muted hover:text-red-500"
                  title="Remove from history"
                >
                  <Trash2 size={14} />
                </button>
              </div>
            ))
          )}
        </div>
      </div>
    </div>
  );
}
