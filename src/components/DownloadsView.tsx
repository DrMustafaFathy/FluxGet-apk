import React, { useMemo, useState } from 'react';
import {
  CheckCircle2,
  Download,
  ExternalLink,
  Pause,
  Play,
  Plus,
  Trash2,
} from 'lucide-react';
import type { DownloadCategory, DownloadItem } from '../types';
import { formatBytes, formatRelativeTime, getDisplayHost } from '../utils/browser';

interface DownloadsViewProps {
  downloads: DownloadItem[];
  speedLimitKbps: number;
  onChangeSpeedLimit: (kbps: number) => void;
  onAddManualDownload: (url: string) => void;
  onTogglePause: (id: string) => void;
  onRemoveDownload: (id: string) => void;
  onClearCompleted: () => void;
}

const CATEGORIES: ('All' | DownloadCategory)[] = [
  'All',
  'Videos',
  'Images',
  'Audio',
  'Documents',
  'Archives',
  'Apps',
  'Others',
];

const SPEED_OPTIONS = [
  { label: 'Unlimited', value: 0 },
  { label: '512 KB/s', value: 512 },
  { label: '2 MB/s', value: 2048 },
  { label: '5 MB/s', value: 5120 },
  { label: '10 MB/s', value: 10240 },
];

export function DownloadsView({
  downloads,
  speedLimitKbps,
  onChangeSpeedLimit,
  onAddManualDownload,
  onTogglePause,
  onRemoveDownload,
  onClearCompleted,
}: DownloadsViewProps) {
  const [selectedCategory, setSelectedCategory] = useState<'All' | DownloadCategory>('All');
  const [manualUrl, setManualUrl] = useState('');

  const filtered = useMemo(() => {
    if (selectedCategory === 'All') return downloads;
    return downloads.filter((d) => d.category === selectedCategory);
  }, [downloads, selectedCategory]);

  const completedCount = downloads.filter((d) => d.status === 'COMPLETE').length;

  const handleAdd = (e: React.FormEvent) => {
    e.preventDefault();
    const raw = manualUrl.trim();
    if (!raw) return;
    const url = /^https?:\/\//i.test(raw) ? raw : `https://${raw}`;
    onAddManualDownload(url);
    setManualUrl('');
  };

  return (
    <div className="h-full overflow-y-auto p-4 sm:p-6">
      <div className="mx-auto max-w-4xl space-y-5">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-2">
            <Download size={20} style={{ color: 'var(--cb-primary)' }} />
            <h1 className="text-xl font-bold">Downloads</h1>
            <span className="text-xs cb-text-muted">({downloads.length})</span>
          </div>
          <div className="flex items-center gap-2">
            <select
              value={speedLimitKbps}
              onChange={(e) => onChangeSpeedLimit(Number(e.target.value))}
              className="rounded-xl cb-input px-3 py-1.5 text-xs outline-none"
              aria-label="Speed limit"
            >
              {SPEED_OPTIONS.map((opt) => (
                <option key={opt.value} value={opt.value}>
                  Speed: {opt.label}
                </option>
              ))}
            </select>
            {completedCount > 0 && (
              <button
                type="button"
                onClick={onClearCompleted}
                className="rounded-xl border cb-border px-3 py-1.5 text-xs font-medium cb-btn-ghost"
              >
                Clear completed
              </button>
            )}
          </div>
        </div>

        <form onSubmit={handleAdd} className="flex flex-wrap gap-2 rounded-2xl cb-card p-3 sm:flex-nowrap">
          <input
            type="text"
            value={manualUrl}
            onChange={(e) => setManualUrl(e.target.value)}
            placeholder="Paste direct download URL (https://...)"
            className="min-w-0 flex-1 rounded-xl cb-input px-3 py-2 text-xs outline-none"
            required
          />
          <button
            type="submit"
            className="inline-flex items-center gap-1 rounded-xl px-4 py-2 text-xs font-semibold cb-btn-primary"
          >
            <Plus size={14} />
            Queue Link
          </button>
        </form>

        <div className="flex flex-wrap gap-1.5">
          {CATEGORIES.map((cat) => {
            const active = selectedCategory === cat;
            return (
              <button
                key={cat}
                type="button"
                onClick={() => setSelectedCategory(cat)}
                className="rounded-xl border px-3 py-1 text-xs font-medium"
                style={{
                  borderColor: active ? 'var(--cb-primary)' : 'var(--cb-border)',
                  backgroundColor: active ? 'var(--cb-primary-soft)' : 'transparent',
                  color: active ? 'var(--cb-primary)' : 'var(--cb-text-muted)',
                }}
              >
                {cat}
              </button>
            );
          })}
        </div>

        <div className="space-y-2">
          {filtered.length === 0 ? (
            <div className="rounded-2xl border border-dashed cb-border p-8 text-center text-sm cb-text-muted">
              No downloads in this category. Add a URL above or send files from Page Grabber.
            </div>
          ) : (
            filtered.map((item) => (
              <div key={item.id} className="rounded-2xl cb-card p-3.5">
                <div className="flex items-start justify-between gap-3">
                  <div className="min-w-0 flex-1">
                    <div className="flex items-center gap-2">
                      {item.status === 'COMPLETE' && (
                        <CheckCircle2 size={15} style={{ color: 'var(--cb-success)' }} />
                      )}
                      <span className="truncate text-sm font-semibold">{item.filename}</span>
                    </div>
                    <div className="mt-0.5 text-xs cb-text-muted">
                      {item.category} · {item.status} · {formatBytes(item.sizeBytes)} ·{' '}
                      {getDisplayHost(item.url)} · {formatRelativeTime(item.createdAt)}
                    </div>
                  </div>
                  <div className="flex shrink-0 items-center gap-1">
                    {item.status !== 'COMPLETE' && (
                      <button
                        type="button"
                        onClick={() => onTogglePause(item.id)}
                        className="rounded-lg p-1.5 cb-text-muted cb-btn-ghost"
                        title={item.status === 'PAUSED' ? 'Resume' : 'Pause'}
                      >
                        {item.status === 'PAUSED' ? <Play size={14} /> : <Pause size={14} />}
                      </button>
                    )}
                    <a
                      href={item.url}
                      target="_blank"
                      rel="noopener noreferrer"
                      className="rounded-lg p-1.5 cb-text-muted cb-btn-ghost"
                      title="Open direct link"
                    >
                      <ExternalLink size={14} />
                    </a>
                    <button
                      type="button"
                      onClick={() => onRemoveDownload(item.id)}
                      className="rounded-lg p-1.5 cb-text-muted hover:text-red-500"
                      title="Remove"
                    >
                      <Trash2 size={14} />
                    </button>
                  </div>
                </div>
                <div
                  className="mt-2.5 h-1.5 w-full overflow-hidden rounded-full"
                  style={{ backgroundColor: 'var(--cb-address-bar)' }}
                >
                  <div
                    className="h-full rounded-full transition-all"
                    style={{
                      width: `${item.progress}%`,
                      backgroundColor:
                        item.status === 'COMPLETE'
                          ? 'var(--cb-success)'
                          : item.status === 'PAUSED'
                            ? 'var(--cb-warning)'
                            : 'var(--cb-primary)',
                    }}
                  />
                </div>
              </div>
            ))
          )}
        </div>
      </div>
    </div>
  );
}
