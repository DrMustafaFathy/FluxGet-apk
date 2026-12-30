import React, { useEffect, useMemo, useState } from 'react';
import {
  CheckSquare,
  Download,
  Grid,
  List,
  Loader2,
  Magnet,
  Search,
  Square,
} from 'lucide-react';
import type { GrabbedFile, GrabberFileType } from '../types';
import { formatBytes } from '../utils/browser';

interface GrabberViewProps {
  initialUrl: string;
  onSendToDownloads: (files: GrabbedFile[], startPaused: boolean) => void;
}

const TYPE_FILTERS: ('all' | GrabberFileType)[] = [
  'all',
  'video',
  'subtitle',
  'audio',
  'image',
  'document',
  'compressed',
  'program',
  'torrent',
  'other',
];

export function GrabberView({ initialUrl, onSendToDownloads }: GrabberViewProps) {
  const [urlInput, setUrlInput] = useState(initialUrl);
  const [depth, setDepth] = useState<1 | 2>(1);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [files, setFiles] = useState<GrabbedFile[]>([]);
  const [pagesScanned, setPagesScanned] = useState(0);
  const [selectedUrls, setSelectedUrls] = useState<Set<string>>(new Set());
  const [typeFilter, setTypeFilter] = useState<'all' | GrabberFileType>('all');
  const [extFilter, setExtFilter] = useState('');
  const [search, setSearch] = useState('');
  const [layout, setLayout] = useState<'list' | 'grid'>('list');

  useEffect(() => {
    if (initialUrl) setUrlInput(initialUrl);
  }, [initialUrl]);

  const handleScan = async (e: React.FormEvent) => {
    e.preventDefault();
    const raw = urlInput.trim();
    if (!raw) return;
    const normalized = /^https?:\/\//i.test(raw) ? raw : `https://${raw}`;
    setLoading(true);
    setError('');
    setSelectedUrls(new Set());
    try {
      const res = await fetch(
        `/api/grab?url=${encodeURIComponent(normalized)}&depth=${depth}`,
      );
      const json = await res.json();
      if (!res.ok) throw new Error(json?.error || `HTTP ${res.status}`);
      setFiles(Array.isArray(json.files) ? json.files : []);
      setPagesScanned(Number(json.pagesScanned || 1));
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Unable to scan page');
      setFiles([]);
      setPagesScanned(0);
    } finally {
      setLoading(false);
    }
  };

  const filtered = useMemo(() => {
    const ext = extFilter.trim().toLowerCase().replace(/^\./, '');
    const q = search.trim().toLowerCase();
    return files.filter((f) => {
      if (typeFilter !== 'all' && f.type !== typeFilter) return false;
      if (ext && f.extension.toLowerCase() !== ext) return false;
      if (q && !f.filename.toLowerCase().includes(q) && !f.url.toLowerCase().includes(q)) {
        return false;
      }
      return true;
    });
  }, [files, typeFilter, extFilter, search]);

  const toggleSelect = (url: string) => {
    setSelectedUrls((prev) => {
      const next = new Set(prev);
      if (next.has(url)) next.delete(url);
      else next.add(url);
      return next;
    });
  };

  const toggleSelectAll = () => {
    if (selectedUrls.size === filtered.length && filtered.length > 0) {
      setSelectedUrls(new Set());
    } else {
      setSelectedUrls(new Set(filtered.map((f) => f.url)));
    }
  };

  const selectedFiles = files.filter((f) => selectedUrls.has(f.url));

  return (
    <div className="h-full overflow-y-auto p-4 sm:p-6">
      <div className="mx-auto max-w-5xl space-y-5">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-2">
            <Magnet size={20} style={{ color: 'var(--cb-primary)' }} />
            <h1 className="text-xl font-bold">Page Grabber</h1>
          </div>
          {pagesScanned > 0 && (
            <span className="text-xs cb-text-muted">
              Scanned {pagesScanned} page{pagesScanned === 1 ? '' : 's'} · Found {files.length} files
            </span>
          )}
        </div>

        <form onSubmit={handleScan} className="grid gap-2 rounded-2xl cb-card p-3 sm:grid-cols-[1fr_120px_auto]">
          <input
            type="text"
            value={urlInput}
            onChange={(e) => setUrlInput(e.target.value)}
            placeholder="https://example.com/gallery"
            required
            className="rounded-xl cb-input px-3 py-2 text-xs outline-none"
          />
          <select
            value={depth}
            onChange={(e) => setDepth(Number(e.target.value) === 2 ? 2 : 1)}
            className="rounded-xl cb-input px-3 py-2 text-xs outline-none"
            aria-label="Scan depth"
          >
            <option value={1}>Depth: 1</option>
            <option value={2}>Depth: 2</option>
          </select>
          <button
            type="submit"
            disabled={loading}
            className="inline-flex items-center justify-center gap-1.5 rounded-xl px-4 py-2 text-xs font-semibold cb-btn-primary"
          >
            {loading && <Loader2 size={14} className="animate-spin" />}
            Scan Page
          </button>
        </form>

        {error && (
          <div
            className="rounded-2xl border p-3 text-xs"
            style={{ borderColor: 'var(--cb-danger)', color: 'var(--cb-danger)' }}
          >
            {error}
          </div>
        )}

        <div className="flex flex-wrap items-center gap-1.5">
          {TYPE_FILTERS.map((t) => {
            const active = typeFilter === t;
            return (
              <button
                key={t}
                type="button"
                onClick={() => setTypeFilter(t)}
                className="rounded-xl border px-2.5 py-1 text-xs font-medium capitalize"
                style={{
                  borderColor: active ? 'var(--cb-primary)' : 'var(--cb-border)',
                  backgroundColor: active ? 'var(--cb-primary-soft)' : 'transparent',
                  color: active ? 'var(--cb-primary)' : 'var(--cb-text-muted)',
                }}
              >
                {t}
              </button>
            );
          })}
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <div className="flex min-w-[180px] flex-1 items-center gap-2 rounded-xl cb-input px-3 py-2">
            <Search size={14} className="cb-text-muted" />
            <input
              type="text"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
              placeholder="Filter filenames"
              className="w-full bg-transparent text-xs outline-none"
            />
          </div>
          <input
            type="text"
            value={extFilter}
            onChange={(e) => setExtFilter(e.target.value)}
            placeholder="Ext (e.g. mp4)"
            className="w-28 rounded-xl cb-input px-3 py-2 text-xs outline-none"
          />
          <div className="flex items-center rounded-xl border cb-border p-0.5">
            <button
              type="button"
              onClick={() => setLayout('list')}
              className="rounded-lg p-1.5"
              style={layout === 'list' ? { backgroundColor: 'var(--cb-primary-soft)', color: 'var(--cb-primary)' } : undefined}
              title="List view"
            >
              <List size={14} />
            </button>
            <button
              type="button"
              onClick={() => setLayout('grid')}
              className="rounded-lg p-1.5"
              style={layout === 'grid' ? { backgroundColor: 'var(--cb-primary-soft)', color: 'var(--cb-primary)' } : undefined}
              title="Grid view"
            >
              <Grid size={14} />
            </button>
          </div>
        </div>

        {filtered.length > 0 && (
          <div className="flex flex-wrap items-center justify-between gap-2 rounded-2xl cb-card p-3">
            <button
              type="button"
              onClick={toggleSelectAll}
              className="inline-flex items-center gap-1.5 text-xs font-medium"
            >
              {selectedUrls.size === filtered.length ? (
                <CheckSquare size={15} style={{ color: 'var(--cb-primary)' }} />
              ) : (
                <Square size={15} className="cb-text-muted" />
              )}
              Select all ({selectedUrls.size}/{filtered.length})
            </button>
            <div className="flex items-center gap-2">
              <button
                type="button"
                disabled={selectedFiles.length === 0}
                onClick={() => onSendToDownloads(selectedFiles, true)}
                className="rounded-xl border cb-border px-3 py-1.5 text-xs font-medium cb-btn-ghost disabled:opacity-40"
              >
                Add Paused
              </button>
              <button
                type="button"
                disabled={selectedFiles.length === 0}
                onClick={() => onSendToDownloads(selectedFiles, false)}
                className="inline-flex items-center gap-1 rounded-xl px-3 py-1.5 text-xs font-semibold cb-btn-primary"
              >
                <Download size={13} />
                Download Selected
              </button>
            </div>
          </div>
        )}

        {filtered.length === 0 ? (
          <div className="rounded-2xl border border-dashed cb-border p-10 text-center text-sm cb-text-muted">
            {loading
              ? 'Scanning page for downloadable links and media...'
              : 'Enter a public page URL above and click Scan Page to discover media, archives, and documents.'}
          </div>
        ) : (
          <div className={layout === 'grid' ? 'grid gap-3 sm:grid-cols-2 lg:grid-cols-3' : 'space-y-2'}>
            {filtered.map((file) => {
              const checked = selectedUrls.has(file.url);
              return (
                <button
                  key={file.url}
                  type="button"
                  onClick={() => toggleSelect(file.url)}
                  className="flex w-full items-start gap-3 rounded-2xl border p-3 text-left transition"
                  style={{
                    backgroundColor: checked ? 'var(--cb-primary-soft)' : 'var(--cb-card)',
                    borderColor: checked ? 'var(--cb-primary)' : 'var(--cb-border)',
                  }}
                >
                  {checked ? (
                    <CheckSquare size={16} className="mt-0.5 shrink-0" style={{ color: 'var(--cb-primary)' }} />
                  ) : (
                    <Square size={16} className="mt-0.5 shrink-0 cb-text-muted" />
                  )}
                  <div className="min-w-0 flex-1">
                    <div className="truncate text-xs font-semibold">{file.filename}</div>
                    <div className="mt-0.5 text-[11px] cb-text-muted capitalize">
                      {file.type} · .{file.extension} · {formatBytes(file.sizeBytes)}
                    </div>
                  </div>
                </button>
              );
            })}
          </div>
        )}
      </div>
    </div>
  );
}
