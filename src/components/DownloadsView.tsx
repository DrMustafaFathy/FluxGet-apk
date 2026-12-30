import { useMemo, useState } from 'react';
import {
  Download,
  ExternalLink,
  Pause,
  Play,
  Plus,
  RotateCcw,
  Search,
  Trash2,
} from 'lucide-react';
import type { DownloadCategory, DownloadItem, DownloadStatus } from '../types';
import { formatBytes } from '../theme';

interface DownloadsViewProps {
  items: DownloadItem[];
  speedLimitMbps: number;
  onSpeedLimitChange: (limit: number) => void;
  onTogglePause: (id: string) => void;
  onRetry: (id: string) => void;
  onRemove: (id: string) => void;
  onClearCompleted: () => void;
  onOpenAddModal: () => void;
}

const CATEGORIES: Array<'All' | DownloadCategory> = [
  'All',
  'Videos',
  'Audio',
  'Images',
  'Documents',
  'Archives',
  'Apps',
  'Others',
];

const STATUSES: Array<'all' | DownloadStatus> = ['all', 'active', 'paused', 'completed'];

export function DownloadsView({
  items,
  speedLimitMbps,
  onSpeedLimitChange,
  onTogglePause,
  onRetry,
  onRemove,
  onClearCompleted,
  onOpenAddModal,
}: DownloadsViewProps) {
  const [category, setCategory] = useState<'All' | DownloadCategory>('All');
  const [status, setStatus] = useState<'all' | DownloadStatus>('all');
  const [query, setQuery] = useState('');

  const filtered = useMemo(() => {
    const q = query.trim().toLowerCase();
    return items.filter((item) => {
      if (category !== 'All' && item.category !== category) return false;
      if (status !== 'all' && item.status !== status) return false;
      if (q && !item.filename.toLowerCase().includes(q) && !item.url.toLowerCase().includes(q)) return false;
      return true;
    });
  }, [items, category, status, query]);

  const activeCount = items.filter((i) => i.status === 'active').length;
  const completedCount = items.filter((i) => i.status === 'completed').length;
  const totalSpeed = items
    .filter((i) => i.status === 'active')
    .reduce((sum, i) => sum + i.speedBps, 0);

  return (
    <div className="max-w-5xl mx-auto px-6 py-8">
      <div className="flex flex-wrap items-end justify-between gap-4 mb-6">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900 dark:text-slate-100">
            Downloads
          </h1>
          <div className="flex items-center gap-2 text-xs text-slate-500 dark:text-slate-400 mt-1 tabular-nums">
            <span>{items.length} total</span>
            <span aria-hidden="true">·</span>
            <span>{activeCount} active</span>
            <span aria-hidden="true">·</span>
            <span>{completedCount} completed</span>
            {activeCount > 0 && (
              <>
                <span aria-hidden="true">·</span>
                <span>{formatBytes(totalSpeed)}/s</span>
              </>
            )}
          </div>
        </div>

        <div className="flex items-center gap-2">
          <select
            value={speedLimitMbps}
            onChange={(e) => onSpeedLimitChange(Number(e.target.value))}
            aria-label="Speed limit"
            className="px-3 py-2 text-xs font-medium rounded-lg border border-slate-200 dark:border-slate-700 bg-white dark:bg-[#171922] text-slate-700 dark:text-slate-200"
          >
            <option value={0}>Unlimited speed</option>
            <option value={2}>Limit 2 MB/s</option>
            <option value={5}>Limit 5 MB/s</option>
            <option value={10}>Limit 10 MB/s</option>
          </select>
          {completedCount > 0 && (
            <button
              type="button"
              onClick={onClearCompleted}
              className="px-3 py-2 text-xs font-medium rounded-lg border border-slate-200 dark:border-slate-700 text-slate-700 dark:text-slate-200 hover:bg-slate-100 dark:hover:bg-slate-800 whitespace-nowrap"
            >
              Clear completed
            </button>
          )}
          <button
            type="button"
            onClick={onOpenAddModal}
            className="flex items-center gap-1.5 px-3.5 py-2 text-xs font-semibold text-white rounded-lg whitespace-nowrap"
            style={{ backgroundColor: 'var(--fg-primary)' }}
          >
            <Plus className="w-3.5 h-3.5" />
            Add link
          </button>
        </div>
      </div>

      {/* Filters */}
      <div className="flex flex-wrap items-center justify-between gap-3 mb-5">
        <div className="flex items-center gap-1 p-1 rounded-lg bg-slate-100 dark:bg-slate-800/80 overflow-x-auto max-w-full">
          {CATEGORIES.map((cat) => (
            <button
              key={cat}
              type="button"
              onClick={() => setCategory(cat)}
              className={`px-2.5 py-1.5 text-xs font-medium rounded-md whitespace-nowrap transition-colors ${
                category === cat
                  ? 'bg-white dark:bg-slate-900 text-slate-900 dark:text-slate-100 shadow-xs'
                  : 'text-slate-600 dark:text-slate-400 hover:text-slate-900 dark:hover:text-slate-100'
              }`}
            >
              {cat}
            </button>
          ))}
        </div>

        <div className="flex items-center gap-2">
          <div className="flex items-center gap-1 p-1 rounded-lg bg-slate-100 dark:bg-slate-800/80">
            {STATUSES.map((st) => (
              <button
                key={st}
                type="button"
                onClick={() => setStatus(st)}
                className={`px-2.5 py-1.5 text-xs font-medium rounded-md capitalize whitespace-nowrap transition-colors ${
                  status === st
                    ? 'bg-white dark:bg-slate-900 text-slate-900 dark:text-slate-100 shadow-xs'
                    : 'text-slate-600 dark:text-slate-400'
                }`}
              >
                {st}
              </button>
            ))}
          </div>

          <div className="relative">
            <Search className="w-3.5 h-3.5 absolute left-2.5 top-1/2 -translate-y-1/2 text-slate-400" />
            <input
              type="text"
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              placeholder="Filter queue"
              className="pl-8 pr-3 py-1.5 text-xs rounded-lg border border-slate-200 dark:border-slate-700 bg-white dark:bg-[#171922] text-slate-900 dark:text-slate-100 w-44"
            />
          </div>
        </div>
      </div>

      {filtered.length === 0 ? (
        <div className="rounded-xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-[#171922] p-12 text-center">
          <Download className="w-8 h-8 mx-auto text-slate-400 mb-3" />
          <h2 className="text-sm font-semibold text-slate-900 dark:text-slate-100">
            No downloads match your view
          </h2>
          <p className="mt-1 text-xs text-slate-500 dark:text-slate-400">
            Add a direct link manually or send files from the Grabber scanner.
          </p>
          <button
            type="button"
            onClick={onOpenAddModal}
            className="mt-4 px-4 py-2 text-xs font-semibold text-white rounded-lg"
            style={{ backgroundColor: 'var(--fg-primary)' }}
          >
            Add Download
          </button>
        </div>
      ) : (
        <div className="rounded-xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-[#171922] divide-y divide-slate-200 dark:divide-slate-800">
          {filtered.map((item) => {
            const pct = Math.min(100, Math.max(0, Math.round(item.progress)));
            return (
              <div key={item.id} className="p-4 flex flex-col sm:flex-row sm:items-center gap-4">
                <div className="flex-1 min-w-0">
                  <div className="flex items-center justify-between gap-2">
                    <div className="text-sm font-semibold text-slate-900 dark:text-slate-100 truncate">
                      {item.filename}
                    </div>
                    <span className="text-xs font-medium text-slate-500 dark:text-slate-400 capitalize tabular-nums whitespace-nowrap">
                      {item.status === 'active' ? `${pct}%` : item.status}
                    </span>
                  </div>
                  <div className="mt-1 flex flex-wrap items-center gap-2 text-xs text-slate-500 dark:text-slate-400 tabular-nums">
                    <span>{item.category}</span>
                    <span aria-hidden="true">·</span>
                    <span>
                      {formatBytes(item.downloadedBytes)} / {formatBytes(item.totalBytes)}
                    </span>
                    {item.status === 'active' && (
                      <>
                        <span aria-hidden="true">·</span>
                        <span>{formatBytes(item.speedBps)}/s</span>
                      </>
                    )}
                  </div>
                  <div className="mt-2.5 h-1.5 w-full rounded-full bg-slate-100 dark:bg-slate-800 overflow-hidden">
                    <div
                      className="h-full rounded-full transition-all duration-200"
                      style={{
                        width: `${pct}%`,
                        backgroundColor:
                          item.status === 'completed'
                            ? '#16a34a'
                            : item.status === 'error'
                            ? '#dc2626'
                            : 'var(--fg-primary)',
                      }}
                    />
                  </div>
                </div>

                <div className="flex items-center gap-1.5 shrink-0">
                  {item.status === 'active' || item.status === 'paused' ? (
                    <button
                      type="button"
                      onClick={() => onTogglePause(item.id)}
                      className="p-2 rounded-lg border border-slate-200 dark:border-slate-700 text-slate-700 dark:text-slate-200 hover:bg-slate-100 dark:hover:bg-slate-800"
                      title={item.status === 'active' ? 'Pause' : 'Resume'}
                    >
                      {item.status === 'active' ? <Pause className="w-4 h-4" /> : <Play className="w-4 h-4" />}
                    </button>
                  ) : item.status === 'error' ? (
                    <button
                      type="button"
                      onClick={() => onRetry(item.id)}
                      className="p-2 rounded-lg border border-slate-200 dark:border-slate-700 text-slate-700 dark:text-slate-200 hover:bg-slate-100 dark:hover:bg-slate-800"
                      title="Retry"
                    >
                      <RotateCcw className="w-4 h-4" />
                    </button>
                  ) : null}

                  <a
                    href={`/api/proxy-download?url=${encodeURIComponent(item.url)}`}
                    className="p-2 rounded-lg border border-slate-200 dark:border-slate-700 text-slate-700 dark:text-slate-200 hover:bg-slate-100 dark:hover:bg-slate-800"
                    title="Download through proxy"
                  >
                    <ExternalLink className="w-4 h-4" />
                  </a>

                  <button
                    type="button"
                    onClick={() => onRemove(item.id)}
                    className="p-2 rounded-lg border border-slate-200 dark:border-slate-700 text-slate-500 hover:text-rose-600 hover:bg-rose-50 dark:hover:bg-rose-950/30"
                    title="Remove"
                  >
                    <Trash2 className="w-4 h-4" />
                  </button>
                </div>
              </div>
            );
          })}
        </div>
      )}
    </div>
  );
}
