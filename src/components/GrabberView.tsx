import { FormEvent, useEffect, useMemo, useState } from 'react';
import { Download, Grid, List, Magnet, Search } from 'lucide-react';
import type { GrabbedItem } from '../types';

interface GrabberViewProps {
  initialUrl: string;
  onQueueBatch: (items: GrabbedItem[]) => void;
}

const FILE_CATEGORIES = [
  'All',
  'Videos',
  'Subtitles',
  'Audio',
  'Images',
  'Documents',
  'Compressed',
  'Programs',
  'Torrents',
  'Other',
];

export function GrabberView({ initialUrl, onQueueBatch }: GrabberViewProps) {
  const [url, setUrl] = useState(initialUrl || 'https://example.com');
  const [depth, setDepth] = useState<1 | 2>(1);
  const [scanning, setScanning] = useState(false);
  const [error, setError] = useState('');
  const [items, setItems] = useState<GrabbedItem[]>([]);
  const [pagesScanned, setPagesScanned] = useState(0);
  const [category, setCategory] = useState('All');
  const [extFilter, setExtFilter] = useState('');
  const [search, setSearch] = useState('');
  const [layout, setLayout] = useState<'list' | 'grid'>('list');
  const [selected, setSelected] = useState<Set<string>>(new Set());

  useEffect(() => {
    if (initialUrl) setUrl(initialUrl);
  }, [initialUrl]);

  const handleScan = async (e: FormEvent) => {
    e.preventDefault();
    const target = url.trim();
    if (!target) return;
    const normalized = /^https?:\/\//i.test(target) ? target : `https://${target}`;
    setUrl(normalized);
    setScanning(true);
    setError('');
    setSelected(new Set());
    try {
      const res = await fetch(`/api/grab?url=${encodeURIComponent(normalized)}&depth=${depth}`);
      const data = await res.json();
      if (!res.ok) throw new Error(data.error || 'Scan failed');
      setItems(data.items || []);
      setPagesScanned(data.pagesScanned || 1);
    } catch (err) {
      setItems([]);
      setError(err instanceof Error ? err.message : 'Unable to scan URL.');
    } finally {
      setScanning(false);
    }
  };

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    const exts = extFilter
      .split(',')
      .map((s) => s.trim().replace(/^\./, '').toLowerCase())
      .filter(Boolean);
    return items.filter((item) => {
      if (category !== 'All' && item.category !== category) return false;
      if (exts.length > 0 && !exts.includes(item.extension.toLowerCase())) return false;
      if (q && !item.filename.toLowerCase().includes(q) && !item.url.toLowerCase().includes(q)) return false;
      return true;
    });
  }, [items, category, extFilter, search]);

  const toggleItem = (itemUrl: string) => {
    setSelected((prev) => {
      const next = new Set(prev);
      if (next.has(itemUrl)) next.delete(itemUrl);
      else next.add(itemUrl);
      return next;
    });
  };

  const toggleAllFiltered = () => {
    if (filtered.length > 0 && filtered.every((i) => selected.has(i.url))) {
      setSelected(new Set());
    } else {
      setSelected(new Set(filtered.map((i) => i.url)));
    }
  };

  const handleQueueSelected = () => {
    const chosen = items.filter((i) => selected.has(i.url));
    if (chosen.length === 0) return;
    onQueueBatch(chosen);
    setSelected(new Set());
  };

  return (
    <div className="max-w-5xl mx-auto px-6 py-8">
      <div className="mb-6">
        <h1 className="text-2xl font-bold tracking-tight text-slate-900 dark:text-slate-100">
          Grabber
        </h1>
        <p className="mt-1 text-sm text-slate-500 dark:text-slate-400">
          Scan any public webpage for downloadable videos, images, audio, documents, and archives.
        </p>
      </div>

      <form
        onSubmit={handleScan}
        className="rounded-xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-[#171922] p-4 flex flex-wrap items-center gap-3 mb-6"
      >
        <input
          type="text"
          value={url}
          onChange={(e) => setUrl(e.target.value)}
          placeholder="https://example.com"
          className="flex-1 min-w-[220px] px-3.5 py-2 text-sm rounded-lg border border-slate-200 dark:border-slate-700 bg-slate-50 dark:bg-slate-900 text-slate-900 dark:text-slate-100"
        />
        <select
          value={depth}
          onChange={(e) => setDepth(Number(e.target.value) as 1 | 2)}
          aria-label="Scan depth"
          className="px-3 py-2 text-xs font-medium rounded-lg border border-slate-200 dark:border-slate-700 bg-slate-50 dark:bg-slate-900 text-slate-700 dark:text-slate-200"
        >
          <option value={1}>Depth 1</option>
          <option value={2}>Depth 2</option>
        </select>
        <button
          type="submit"
          disabled={scanning}
          className="px-4 py-2 text-xs font-semibold text-white rounded-lg disabled:opacity-60 whitespace-nowrap"
          style={{ backgroundColor: 'var(--fg-primary)' }}
        >
          {scanning ? 'Scanning...' : 'Scan page'}
        </button>
      </form>

      {error && (
        <div className="mb-5 p-3.5 rounded-lg border border-rose-200 dark:border-rose-900 bg-rose-50 dark:bg-rose-950/40 text-sm text-rose-700 dark:text-rose-300">
          {error}
        </div>
      )}

      {items.length > 0 && (
        <>
          <div className="flex flex-wrap items-center justify-between gap-3 mb-4">
            <div className="flex items-center gap-1 p-1 rounded-lg bg-slate-100 dark:bg-slate-800/80 overflow-x-auto max-w-full">
              {FILE_CATEGORIES.map((cat) => (
                <button
                  key={cat}
                  type="button"
                  onClick={() => setCategory(cat)}
                  className={`px-2.5 py-1.5 text-xs font-medium rounded-md whitespace-nowrap transition-colors ${
                    category === cat
                      ? 'bg-white dark:bg-slate-900 text-slate-900 dark:text-slate-100 shadow-xs'
                      : 'text-slate-600 dark:text-slate-400'
                  }`}
                >
                  {cat}
                </button>
              ))}
            </div>

            <div className="flex items-center gap-2">
              <input
                type="text"
                value={extFilter}
                onChange={(e) => setExtFilter(e.target.value)}
                placeholder="Ext: pdf, jpg"
                className="px-2.5 py-1.5 text-xs rounded-lg border border-slate-200 dark:border-slate-700 bg-white dark:bg-[#171922] text-slate-900 dark:text-slate-100 w-28"
              />
              <div className="relative">
                <Search className="w-3.5 h-3.5 absolute left-2.5 top-1/2 -translate-y-1/2 text-slate-400" />
                <input
                  type="text"
                  value={search}
                  onChange={(e) => setSearch(e.target.value)}
                  placeholder="Search files"
                  className="pl-8 pr-2.5 py-1.5 text-xs rounded-lg border border-slate-200 dark:border-slate-700 bg-white dark:bg-[#171922] text-slate-900 dark:text-slate-100 w-36"
                />
              </div>
              <div className="flex items-center p-0.5 rounded-lg border border-slate-200 dark:border-slate-700 bg-white dark:bg-[#171922]">
                <button
                  type="button"
                  onClick={() => setLayout('list')}
                  className={`p-1.5 rounded ${layout === 'list' ? 'bg-slate-100 dark:bg-slate-800' : ''}`}
                  title="List view"
                >
                  <List className="w-3.5 h-3.5" />
                </button>
                <button
                  type="button"
                  onClick={() => setLayout('grid')}
                  className={`p-1.5 rounded ${layout === 'grid' ? 'bg-slate-100 dark:bg-slate-800' : ''}`}
                  title="Grid view"
                >
                  <Grid className="w-3.5 h-3.5" />
                </button>
              </div>
            </div>
          </div>

          <div className="flex flex-wrap items-center justify-between gap-2 mb-3 text-xs text-slate-500 dark:text-slate-400">
            <div className="flex items-center gap-3">
              <button
                type="button"
                onClick={toggleAllFiltered}
                className="font-medium hover:underline text-slate-700 dark:text-slate-200"
              >
                {filtered.length > 0 && filtered.every((i) => selected.has(i.url))
                  ? 'Clear selection'
                  : 'Select all'}
              </button>
              <span className="tabular-nums">
                {filtered.length} shown · {pagesScanned} page{pagesScanned === 1 ? '' : 's'} scanned
              </span>
            </div>

            {selected.size > 0 && (
              <button
                type="button"
                onClick={handleQueueSelected}
                className="flex items-center gap-1.5 px-3 py-1.5 text-xs font-semibold text-white rounded-lg"
                style={{ backgroundColor: 'var(--fg-primary)' }}
              >
                <Download className="w-3.5 h-3.5" />
                Send {selected.size} to Downloads
              </button>
            )}
          </div>
        </>
      )}

      {items.length === 0 && !scanning ? (
        <div className="rounded-xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-[#171922] p-12 text-center">
          <Magnet className="w-8 h-8 mx-auto text-slate-400 mb-3" />
          <h2 className="text-sm font-semibold text-slate-900 dark:text-slate-100">
            Ready to scan a page
          </h2>
          <p className="mt-1 text-xs text-slate-500 dark:text-slate-400">
            Enter a public webpage URL above to discover downloadable media and files.
          </p>
        </div>
      ) : layout === 'grid' ? (
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3">
          {filtered.map((item) => {
            const checked = selected.has(item.url);
            return (
              <div
                key={item.url}
                onClick={() => toggleItem(item.url)}
                className={`p-3.5 rounded-xl border cursor-pointer transition-colors ${
                  checked
                    ? 'border-indigo-500 bg-indigo-50/40 dark:bg-indigo-950/20'
                    : 'border-slate-200 dark:border-slate-800 bg-white dark:bg-[#171922]'
                }`}
              >
                <div className="flex items-start justify-between gap-2">
                  <div className="text-sm font-semibold text-slate-900 dark:text-slate-100 truncate">
                    {item.filename}
                  </div>
                  <input
                    type="checkbox"
                    checked={checked}
                    onChange={() => {}}
                    aria-label={`Select ${item.filename}`}
                    className="mt-0.5"
                  />
                </div>
                <div className="mt-1 text-xs text-slate-500 dark:text-slate-400">
                  {item.category} · {item.extension.toUpperCase()}
                </div>
                <div className="mt-2 text-xs text-slate-400 truncate">{item.url}</div>
              </div>
            );
          })}
        </div>
      ) : filtered.length > 0 ? (
        <div className="rounded-xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-[#171922] divide-y divide-slate-200 dark:divide-slate-800">
          {filtered.map((item) => {
            const checked = selected.has(item.url);
            return (
              <div
                key={item.url}
                onClick={() => toggleItem(item.url)}
                className="px-4 py-3 flex items-center gap-3 cursor-pointer hover:bg-slate-50 dark:hover:bg-slate-800/40"
              >
                <input
                  type="checkbox"
                  checked={checked}
                  onChange={() => {}}
                  aria-label={`Select ${item.filename}`}
                />
                <div className="flex-1 min-w-0">
                  <div className="text-sm font-medium text-slate-900 dark:text-slate-100 truncate">
                    {item.filename}
                  </div>
                  <div className="text-xs text-slate-500 dark:text-slate-400 truncate">
                    {item.category} · {item.extension.toUpperCase()} · {item.url}
                  </div>
                </div>
                <button
                  type="button"
                  onClick={(e) => {
                    e.stopPropagation();
                    onQueueBatch([item]);
                  }}
                  className="px-2.5 py-1.5 text-xs font-medium rounded-lg border border-slate-200 dark:border-slate-700 text-slate-700 dark:text-slate-200 hover:bg-slate-100 dark:hover:bg-slate-800 whitespace-nowrap"
                >
                  Queue
                </button>
              </div>
            );
          })}
        </div>
      ) : null}
    </div>
  );
}
