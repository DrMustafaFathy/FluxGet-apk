import React, { useMemo, useState } from 'react';
import {
  Bookmark,
  Download,
  ExternalLink,
  FolderPlus,
  Plus,
  Search,
  Trash2,
} from 'lucide-react';
import type { BookmarkFolder, BookmarkItem } from '../types';
import { getDisplayHost } from '../utils/browser';

interface BookmarksViewProps {
  bookmarks: BookmarkItem[];
  folders: BookmarkFolder[];
  onAddBookmark: (title: string, url: string, folderId: string | null) => void;
  onDeleteBookmark: (id: string) => void;
  onAddFolder: (name: string) => void;
  onDeleteFolder: (id: string) => void;
  onOpenUrl: (url: string, inNewTab?: boolean) => void;
}

export function BookmarksView({
  bookmarks,
  folders,
  onAddBookmark,
  onDeleteBookmark,
  onAddFolder,
  onDeleteFolder,
  onOpenUrl,
}: BookmarksViewProps) {
  const [selectedFolder, setSelectedFolder] = useState<string>('all');
  const [query, setQuery] = useState('');
  const [newTitle, setNewTitle] = useState('');
  const [newUrl, setNewUrl] = useState('');
  const [newFolderId, setNewFolderId] = useState<string>('');
  const [folderName, setFolderName] = useState('');

  const filtered = useMemo(() => {
    const q = query.trim().toLowerCase();
    return bookmarks.filter((b) => {
      if (selectedFolder === 'unfiled' && b.folderId !== null) return false;
      if (selectedFolder !== 'all' && selectedFolder !== 'unfiled' && b.folderId !== selectedFolder) {
        return false;
      }
      if (!q) return true;
      return b.title.toLowerCase().includes(q) || b.url.toLowerCase().includes(q);
    });
  }, [bookmarks, selectedFolder, query]);

  const handleAdd = (e: React.FormEvent) => {
    e.preventDefault();
    const raw = newUrl.trim();
    if (!raw) return;
    const url = /^https?:\/\//i.test(raw) ? raw : `https://${raw}`;
    onAddBookmark(newTitle.trim() || getDisplayHost(url), url, newFolderId || null);
    setNewTitle('');
    setNewUrl('');
  };

  const handleCreateFolder = (e: React.FormEvent) => {
    e.preventDefault();
    if (!folderName.trim()) return;
    onAddFolder(folderName.trim());
    setFolderName('');
  };

  const handleExportHtml = () => {
    const escape = (s: string) =>
      s.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
    const lines = [
      '<!DOCTYPE NETSCAPE-Bookmark-file-1>',
      '<META HTTP-EQUIV="Content-Type" CONTENT="text/html; charset=UTF-8">',
      '<TITLE>Bookmarks</TITLE>',
      '<H1>Clint Browser Bookmarks</H1>',
      '<DL><p>',
      ...bookmarks.map(
        (b) =>
          `  <DT><A HREF="${escape(b.url)}" ADD_DATE="${Math.floor(b.addedAt / 1000)}">${escape(b.title)}</A>`,
      ),
      '</DL><p>',
    ];
    const blob = new Blob([lines.join('\n')], { type: 'text/html;charset=utf-8' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = 'clint-bookmarks.html';
    a.click();
    URL.revokeObjectURL(url);
  };

  return (
    <div className="h-full overflow-y-auto p-4 sm:p-6">
      <div className="mx-auto max-w-4xl space-y-5">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-2">
            <Bookmark size={20} style={{ color: 'var(--cb-primary)' }} />
            <h1 className="text-xl font-bold">Bookmarks</h1>
            <span className="text-xs cb-text-muted">({bookmarks.length})</span>
          </div>
          <button
            type="button"
            onClick={handleExportHtml}
            className="inline-flex items-center gap-1.5 rounded-xl border cb-border px-3 py-1.5 text-xs font-medium cb-btn-ghost"
          >
            <Download size={14} />
            Export HTML
          </button>
        </div>

        <form onSubmit={handleAdd} className="grid gap-2 rounded-2xl cb-card p-3 sm:grid-cols-[1fr_1.3fr_140px_auto]">
          <input
            type="text"
            value={newTitle}
            onChange={(e) => setNewTitle(e.target.value)}
            placeholder="Title"
            className="rounded-xl cb-input px-3 py-2 text-xs outline-none"
          />
          <input
            type="text"
            value={newUrl}
            onChange={(e) => setNewUrl(e.target.value)}
            placeholder="https://example.com"
            required
            className="rounded-xl cb-input px-3 py-2 text-xs outline-none"
          />
          <select
            value={newFolderId}
            onChange={(e) => setNewFolderId(e.target.value)}
            className="rounded-xl cb-input px-3 py-2 text-xs outline-none"
          >
            <option value="">No folder</option>
            {folders.map((f) => (
              <option key={f.id} value={f.id}>
                {f.name}
              </option>
            ))}
          </select>
          <button
            type="submit"
            className="inline-flex items-center justify-center gap-1 rounded-xl px-4 py-2 text-xs font-semibold cb-btn-primary"
          >
            <Plus size={14} />
            Add
          </button>
        </form>

        <div className="flex flex-wrap items-center gap-2">
          <div className="flex flex-1 min-w-[200px] items-center gap-2 rounded-xl cb-input px-3 py-2">
            <Search size={14} className="cb-text-muted" />
            <input
              type="text"
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              placeholder="Filter bookmarks"
              className="w-full bg-transparent text-xs outline-none"
            />
          </div>

          <form onSubmit={handleCreateFolder} className="flex items-center gap-1.5">
            <input
              type="text"
              value={folderName}
              onChange={(e) => setFolderName(e.target.value)}
              placeholder="New folder"
              className="w-36 rounded-xl cb-input px-3 py-2 text-xs outline-none"
            />
            <button
              type="submit"
              className="rounded-xl border cb-border p-2 cb-btn-ghost"
              title="Add folder"
            >
              <FolderPlus size={15} />
            </button>
          </form>
        </div>

        <div className="flex flex-wrap items-center gap-1.5">
          {[
            { id: 'all', label: 'All' },
            { id: 'unfiled', label: 'Unfiled' },
            ...folders.map((f) => ({ id: f.id, label: f.name })),
          ].map((item) => {
            const active = selectedFolder === item.id;
            const isCustom = item.id !== 'all' && item.id !== 'unfiled';
            return (
              <div key={item.id} className="inline-flex items-center gap-1">
                <button
                  type="button"
                  onClick={() => setSelectedFolder(item.id)}
                  className="rounded-xl border px-3 py-1 text-xs font-medium"
                  style={{
                    borderColor: active ? 'var(--cb-primary)' : 'var(--cb-border)',
                    backgroundColor: active ? 'var(--cb-primary-soft)' : 'transparent',
                    color: active ? 'var(--cb-primary)' : 'var(--cb-text-muted)',
                  }}
                >
                  {item.label}
                </button>
                {isCustom && (
                  <button
                    type="button"
                    onClick={() => {
                      onDeleteFolder(item.id);
                      if (selectedFolder === item.id) setSelectedFolder('all');
                    }}
                    className="rounded p-0.5 cb-text-muted hover:text-red-500"
                    title="Delete folder"
                  >
                    <Trash2 size={11} />
                  </button>
                )}
              </div>
            );
          })}
        </div>

        <div className="space-y-2">
          {filtered.length === 0 ? (
            <div className="rounded-2xl border border-dashed cb-border p-8 text-center text-sm cb-text-muted">
              No bookmarks match this view.
            </div>
          ) : (
            filtered.map((b) => {
              const folder = folders.find((f) => f.id === b.folderId);
              return (
                <div key={b.id} className="flex items-center gap-3 rounded-2xl cb-card p-3">
                  <button
                    type="button"
                    onClick={() => onOpenUrl(b.url)}
                    className="min-w-0 flex-1 text-left"
                  >
                    <div className="truncate text-sm font-semibold">{b.title}</div>
                    <div className="truncate text-xs cb-text-muted">
                      {getDisplayHost(b.url)}
                      {folder ? ` · ${folder.name}` : ''}
                    </div>
                  </button>
                  <button
                    type="button"
                    onClick={() => onOpenUrl(b.url, true)}
                    className="rounded-lg p-1.5 cb-text-muted cb-btn-ghost"
                    title="Open in new tab"
                  >
                    <ExternalLink size={14} />
                  </button>
                  <button
                    type="button"
                    onClick={() => onDeleteBookmark(b.id)}
                    className="rounded-lg p-1.5 cb-text-muted hover:text-red-500"
                    title="Delete bookmark"
                  >
                    <Trash2 size={14} />
                  </button>
                </div>
              );
            })
          )}
        </div>
      </div>
    </div>
  );
}
