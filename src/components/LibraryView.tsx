import { FormEvent, useMemo, useState } from 'react';
import { Bookmark, Clock, Download, ExternalLink, Plus, Search, Trash2 } from 'lucide-react';
import type { BookmarkItem, HistoryEntry } from '../types';
import { getHost } from '../theme';

interface LibraryViewProps {
  bookmarks: BookmarkItem[];
  history: HistoryEntry[];
  onOpenUrl: (url: string) => void;
  onAddBookmark: (title: string, url: string, folder: string) => void;
  onRemoveBookmark: (id: string) => void;
  onClearHistory: () => void;
  onRemoveHistoryItem: (id: string) => void;
}

export function LibraryView({
  bookmarks,
  history,
  onOpenUrl,
  onAddBookmark,
  onRemoveBookmark,
  onClearHistory,
  onRemoveHistoryItem,
}: LibraryViewProps) {
  const [section, setSection] = useState<'bookmarks' | 'history'>('bookmarks');
  const [query, setQuery] = useState('');
  const [folderFilter, setFolderFilter] = useState('All');
  const [title, setTitle] = useState('');
  const [url, setUrl] = useState('');
  const [folder, setFolder] = useState('General');

  const folders = useMemo(() => {
    const unique = Array.from(new Set(bookmarks.map((b) => b.folder || 'General')));
    return ['All', ...unique];
  }, [bookmarks]);

  const filteredBookmarks = useMemo(() => {
    const q = query.trim().toLowerCase();
    return bookmarks.filter((b) => {
      if (folderFilter !== 'All' && (b.folder || 'General') !== folderFilter) return false;
      if (q && !b.title.toLowerCase().includes(q) && !b.url.toLowerCase().includes(q)) return false;
      return true;
    });
  }, [bookmarks, folderFilter, query]);

  const filteredHistory = useMemo(() => {
    const q = query.trim().toLowerCase();
    return history.filter(
      (h) => !q || h.title.toLowerCase().includes(q) || h.url.toLowerCase().includes(q)
    );
  }, [history, query]);

  const handleAdd = (e: FormEvent) => {
    e.preventDefault();
    if (!title.trim() || !url.trim()) return;
    const normalized = /^https?:\/\//i.test(url.trim()) ? url.trim() : `https://${url.trim()}`;
    onAddBookmark(title.trim(), normalized, folder.trim() || 'General');
    setTitle('');
    setUrl('');
  };

  const handleExportHtml = () => {
    const lines = [
      '<!DOCTYPE NETSCAPE-Bookmark-file-1>',
      '<META HTTP-EQUIV="Content-Type" CONTENT="text/html; charset=UTF-8">',
      '<TITLE>FluxGet Bookmarks</TITLE>',
      '<H1>Bookmarks</H1>',
      '<DL><p>',
      ...bookmarks.map(
        (b) =>
          `  <DT><A HREF="${b.url.replace(/"/g, '&quot;')}">${b.title.replace(/</g, '&lt;')}</A>`
      ),
      '</DL><p>',
    ];
    const blob = new Blob([lines.join('\n')], { type: 'text/html' });
    const a = document.createElement('a');
    a.href = URL.createObjectURL(blob);
    a.download = 'fluxget-bookmarks.html';
    a.click();
    URL.revokeObjectURL(a.href);
  };

  return (
    <div className="max-w-5xl mx-auto px-6 py-8">
      <div className="flex flex-wrap items-end justify-between gap-4 mb-6">
        <div>
          <h1 className="text-2xl font-bold tracking-tight text-slate-900 dark:text-slate-100">
            Library
          </h1>
          <p className="mt-1 text-sm text-slate-500 dark:text-slate-400">
            Manage saved bookmarks and browsing history. Incognito tabs are never recorded.
          </p>
        </div>

        <div className="flex items-center gap-1 p-1 rounded-lg bg-slate-100 dark:bg-slate-800/80">
          <button
            type="button"
            onClick={() => setSection('bookmarks')}
            className={`flex items-center gap-1.5 px-3 py-1.5 text-xs font-medium rounded-md ${
              section === 'bookmarks'
                ? 'bg-white dark:bg-slate-900 text-slate-900 dark:text-slate-100 shadow-xs'
                : 'text-slate-600 dark:text-slate-400'
            }`}
          >
            <Bookmark className="w-3.5 h-3.5" />
            Bookmarks ({bookmarks.length})
          </button>
          <button
            type="button"
            onClick={() => setSection('history')}
            className={`flex items-center gap-1.5 px-3 py-1.5 text-xs font-medium rounded-md ${
              section === 'history'
                ? 'bg-white dark:bg-slate-900 text-slate-900 dark:text-slate-100 shadow-xs'
                : 'text-slate-600 dark:text-slate-400'
            }`}
          >
            <Clock className="w-3.5 h-3.5" />
            History ({history.length})
          </button>
        </div>
      </div>

      <div className="flex flex-wrap items-center justify-between gap-3 mb-5">
        <div className="relative flex-1 min-w-[200px] max-w-sm">
          <Search className="w-3.5 h-3.5 absolute left-3 top-1/2 -translate-y-1/2 text-slate-400" />
          <input
            type="text"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            placeholder={`Search ${section}`}
            className="w-full pl-9 pr-3 py-2 text-xs rounded-lg border border-slate-200 dark:border-slate-700 bg-white dark:bg-[#171922] text-slate-900 dark:text-slate-100"
          />
        </div>

        {section === 'bookmarks' ? (
          <div className="flex items-center gap-2">
            <select
              value={folderFilter}
              onChange={(e) => setFolderFilter(e.target.value)}
              aria-label="Bookmark folder filter"
              className="px-3 py-2 text-xs font-medium rounded-lg border border-slate-200 dark:border-slate-700 bg-white dark:bg-[#171922] text-slate-700 dark:text-slate-200"
            >
              {folders.map((f) => (
                <option key={f} value={f}>
                  {f}
                </option>
              ))}
            </select>
            <button
              type="button"
              onClick={handleExportHtml}
              className="flex items-center gap-1.5 px-3 py-2 text-xs font-medium rounded-lg border border-slate-200 dark:border-slate-700 text-slate-700 dark:text-slate-200 hover:bg-slate-100 dark:hover:bg-slate-800 whitespace-nowrap"
            >
              <Download className="w-3.5 h-3.5" />
              Export HTML
            </button>
          </div>
        ) : (
          history.length > 0 && (
            <button
              type="button"
              onClick={onClearHistory}
              className="px-3 py-2 text-xs font-medium rounded-lg border border-slate-200 dark:border-slate-700 text-rose-600 dark:text-rose-400 hover:bg-rose-50 dark:hover:bg-rose-950/30"
            >
              Clear history
            </button>
          )
        )}
      </div>

      {section === 'bookmarks' ? (
        <>
          <form
            onSubmit={handleAdd}
            className="mb-5 p-4 rounded-xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-[#171922] flex flex-wrap gap-2"
          >
            <input
              type="text"
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              placeholder="Title"
              className="flex-1 min-w-[140px] px-3 py-2 text-xs rounded-lg border border-slate-200 dark:border-slate-700 bg-slate-50 dark:bg-slate-900 text-slate-900 dark:text-slate-100"
            />
            <input
              type="text"
              value={url}
              onChange={(e) => setUrl(e.target.value)}
              placeholder="https://example.com"
              className="flex-[2] min-w-[200px] px-3 py-2 text-xs rounded-lg border border-slate-200 dark:border-slate-700 bg-slate-50 dark:bg-slate-900 text-slate-900 dark:text-slate-100"
            />
            <input
              type="text"
              value={folder}
              onChange={(e) => setFolder(e.target.value)}
              placeholder="Folder"
              className="w-32 px-3 py-2 text-xs rounded-lg border border-slate-200 dark:border-slate-700 bg-slate-50 dark:bg-slate-900 text-slate-900 dark:text-slate-100"
            />
            <button
              type="submit"
              className="flex items-center gap-1 px-3.5 py-2 text-xs font-semibold text-white rounded-lg"
              style={{ backgroundColor: 'var(--fg-primary)' }}
            >
              <Plus className="w-3.5 h-3.5" />
              Add
            </button>
          </form>

          <div className="rounded-xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-[#171922] divide-y divide-slate-200 dark:divide-slate-800">
            {filteredBookmarks.length === 0 ? (
              <div className="p-10 text-center text-sm text-slate-500 dark:text-slate-400">
                No bookmarks saved yet.
              </div>
            ) : (
              filteredBookmarks.map((b) => (
                <div key={b.id} className="px-4 py-3 flex items-center justify-between gap-3">
                  <div className="min-w-0 flex-1">
                    <button
                      type="button"
                      onClick={() => onOpenUrl(b.url)}
                      className="text-sm font-semibold text-slate-900 dark:text-slate-100 hover:underline truncate block text-left"
                    >
                      {b.title}
                    </button>
                    <div className="text-xs text-slate-500 dark:text-slate-400 truncate mt-0.5">
                      {b.folder} · {getHost(b.url)}
                    </div>
                  </div>
                  <div className="flex items-center gap-1 shrink-0">
                    <button
                      type="button"
                      onClick={() => onOpenUrl(b.url)}
                      className="p-2 rounded-lg text-slate-500 hover:bg-slate-100 dark:hover:bg-slate-800"
                      title="Open in browser"
                    >
                      <ExternalLink className="w-4 h-4" />
                    </button>
                    <button
                      type="button"
                      onClick={() => onRemoveBookmark(b.id)}
                      className="p-2 rounded-lg text-slate-500 hover:text-rose-600 hover:bg-rose-50 dark:hover:bg-rose-950/30"
                      title="Delete bookmark"
                    >
                      <Trash2 className="w-4 h-4" />
                    </button>
                  </div>
                </div>
              ))
            )}
          </div>
        </>
      ) : (
        <div className="rounded-xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-[#171922] divide-y divide-slate-200 dark:divide-slate-800">
          {filteredHistory.length === 0 ? (
            <div className="p-10 text-center text-sm text-slate-500 dark:text-slate-400">
              No browsing history recorded.
            </div>
          ) : (
            filteredHistory.map((h) => (
              <div key={h.id} className="px-4 py-3 flex items-center justify-between gap-3">
                <div className="min-w-0 flex-1">
                  <button
                    type="button"
                    onClick={() => onOpenUrl(h.url)}
                    className="text-sm font-medium text-slate-900 dark:text-slate-100 hover:underline truncate block text-left"
                  >
                    {h.title}
                  </button>
                  <div className="text-xs text-slate-500 dark:text-slate-400 truncate mt-0.5 tabular-nums">
                    {getHost(h.url)} · {new Date(h.visitedAt).toLocaleString()}
                  </div>
                </div>
                <button
                  type="button"
                  onClick={() => onRemoveHistoryItem(h.id)}
                  className="p-2 rounded-lg text-slate-500 hover:text-rose-600"
                  title="Delete entry"
                >
                  <Trash2 className="w-4 h-4" />
                </button>
              </div>
            ))
          )}
        </div>
      )}
    </div>
  );
}
