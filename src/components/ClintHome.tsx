import React, { useState } from 'react';
import {
  Bookmark,
  Download,
  EyeOff,
  Globe,
  Magnet,
  Plus,
  Search,
  Shield,
  ShieldCheck,
  X,
} from 'lucide-react';
import type { AppView, BuiltInSearchEngineKey, HomeSiteTile } from '../types';
import { getDisplayHost, SEARCH_ENGINES } from '../utils/browser';
import { ClintLogo } from './ClintLogo';

interface ClintHomeProps {
  isIncognito: boolean;
  searchEngine: BuiltInSearchEngineKey;
  onChangeSearchEngine: (engine: BuiltInSearchEngineKey) => void;
  onNavigate: (input: string) => void;
  tiles: HomeSiteTile[];
  onAddTile: (title: string, url: string) => void;
  onRemoveTile: (id: string) => void;
  onOpenView: (view: AppView) => void;
  enabledBlockerCount: number;
  activeDownloadsCount: number;
  bookmarksCount: number;
  quiverGuardEnabled: boolean;
}

export function ClintHome({
  isIncognito,
  searchEngine,
  onChangeSearchEngine,
  onNavigate,
  tiles,
  onAddTile,
  onRemoveTile,
  onOpenView,
  enabledBlockerCount,
  activeDownloadsCount,
  bookmarksCount,
  quiverGuardEnabled,
}: ClintHomeProps) {
  const [query, setQuery] = useState('');
  const [showAddTile, setShowAddTile] = useState(false);
  const [tileTitle, setTileTitle] = useState('');
  const [tileUrl, setTileUrl] = useState('');

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (!query.trim()) return;
    onNavigate(query.trim());
  };

  const handleCreateTile = (e: React.FormEvent) => {
    e.preventDefault();
    const rawUrl = tileUrl.trim();
    if (!rawUrl) return;
    const url = /^https?:\/\//i.test(rawUrl) ? rawUrl : `https://${rawUrl}`;
    const title = tileTitle.trim() || getDisplayHost(url);
    onAddTile(title, url);
    setTileTitle('');
    setTileUrl('');
    setShowAddTile(false);
  };

  return (
    <div className="h-full overflow-y-auto">
      <div className="mx-auto flex max-w-3xl flex-col items-center px-4 py-10 sm:py-16">
        <div className="mb-6 flex flex-col items-center gap-3 text-center">
          <ClintLogo size={54} />
          <div className="flex items-center gap-2">
            <h1 className="text-2xl font-bold tracking-tight sm:text-3xl">
              {isIncognito ? 'Incognito Tab' : 'Clint Browser'}
            </h1>
            {isIncognito && <EyeOff size={20} className="cb-text-muted" />}
          </div>
          <p className="max-w-md text-sm cb-text-muted">
            {isIncognito
              ? 'Pages opened in this tab are not recorded in your browsing history.'
              : 'Customizable Layered Internet Navigation Tool — fast tabs, shields, downloads, and reader view.'}
          </p>
        </div>

        <form onSubmit={handleSubmit} className="mb-4 flex w-full max-w-xl items-center gap-2 rounded-2xl cb-input px-4 py-3 shadow-sm">
          <Search size={18} className="shrink-0 cb-text-muted" />
          <input
            type="text"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            placeholder={`Search with ${SEARCH_ENGINES[searchEngine].label} or enter URL`}
            className="w-full min-w-0 bg-transparent text-sm outline-none sm:text-base"
          />
          <button
            type="submit"
            className="shrink-0 rounded-xl px-3.5 py-1.5 text-xs font-semibold cb-btn-primary"
          >
            Go
          </button>
        </form>

        <div className="mb-10 flex flex-wrap items-center justify-center gap-1.5">
          {(Object.keys(SEARCH_ENGINES) as BuiltInSearchEngineKey[]).map((key) => {
            const active = key === searchEngine;
            return (
              <button
                key={key}
                type="button"
                onClick={() => onChangeSearchEngine(key)}
                className="rounded-xl border px-3 py-1 text-xs font-medium transition"
                style={{
                  borderColor: active ? 'var(--cb-primary)' : 'var(--cb-border)',
                  backgroundColor: active ? 'var(--cb-primary-soft)' : 'transparent',
                  color: active ? 'var(--cb-primary)' : 'var(--cb-text-muted)',
                }}
              >
                {SEARCH_ENGINES[key].label}
              </button>
            );
          })}
        </div>

        <div className="mb-10 w-full">
          <div className="mb-3 flex items-center justify-between">
            <h2 className="text-xs font-semibold uppercase tracking-wider cb-text-muted">
              Quick Access
            </h2>
            <button
              type="button"
              onClick={() => setShowAddTile((v) => !v)}
              className="inline-flex items-center gap-1 rounded-lg px-2 py-1 text-xs font-medium cb-btn-ghost"
              style={{ color: 'var(--cb-primary)' }}
            >
              <Plus size={14} />
              Add tile
            </button>
          </div>

          {showAddTile && (
            <form
              onSubmit={handleCreateTile}
              className="mb-4 grid gap-2 rounded-2xl cb-card p-3 sm:grid-cols-[1fr_1.4fr_auto]"
            >
              <input
                type="text"
                value={tileTitle}
                onChange={(e) => setTileTitle(e.target.value)}
                placeholder="Label (optional)"
                className="rounded-xl cb-input px-3 py-2 text-xs outline-none"
              />
              <input
                type="text"
                value={tileUrl}
                onChange={(e) => setTileUrl(e.target.value)}
                placeholder="https://example.com"
                required
                className="rounded-xl cb-input px-3 py-2 text-xs outline-none"
              />
              <button
                type="submit"
                className="rounded-xl px-4 py-2 text-xs font-semibold cb-btn-primary"
              >
                Save
              </button>
            </form>
          )}

          <div className="grid grid-cols-2 gap-3 sm:grid-cols-3 md:grid-cols-6">
            {tiles.map((tile) => {
              const host = getDisplayHost(tile.url);
              const initial = (tile.title || host).slice(0, 1).toUpperCase();
              return (
                <div
                  key={tile.id}
                  className="group relative flex flex-col items-center rounded-2xl cb-card p-3 text-center transition hover:shadow-sm"
                >
                  <button
                    type="button"
                    onClick={() => onRemoveTile(tile.id)}
                    className="absolute top-1.5 right-1.5 rounded-md p-0.5 opacity-0 cb-text-muted hover:text-red-500 group-hover:opacity-100"
                    title="Remove shortcut"
                  >
                    <X size={12} />
                  </button>
                  <button
                    type="button"
                    onClick={() => onNavigate(tile.url)}
                    className="flex w-full flex-col items-center gap-2"
                  >
                    <span
                      className="flex h-10 w-10 items-center justify-center rounded-xl text-sm font-bold"
                      style={{
                        backgroundColor: 'var(--cb-primary-soft)',
                        color: 'var(--cb-primary)',
                      }}
                    >
                      {initial || <Globe size={16} />}
                    </span>
                    <span className="w-full truncate text-xs font-medium">{tile.title}</span>
                    <span className="w-full truncate text-[10px] cb-text-muted">{host}</span>
                  </button>
                </div>
              );
            })}
          </div>
        </div>

        <div className="grid w-full gap-3 sm:grid-cols-2 lg:grid-cols-4">
          <button
            type="button"
            onClick={() => onOpenView('blocker')}
            className="flex flex-col items-start gap-2 rounded-2xl cb-card p-4 text-left transition hover:shadow-sm"
          >
            {quiverGuardEnabled ? (
              <ShieldCheck size={20} style={{ color: 'var(--cb-primary)' }} />
            ) : (
              <Shield size={20} className="cb-text-muted" />
            )}
            <div className="text-sm font-semibold">Quiver Guard</div>
            <div className="text-xs cb-text-muted">
              {quiverGuardEnabled ? 'Active' : 'Paused'} · {enabledBlockerCount} rules
            </div>
          </button>

          <button
            type="button"
            onClick={() => onOpenView('grabber')}
            className="flex flex-col items-start gap-2 rounded-2xl cb-card p-4 text-left transition hover:shadow-sm"
          >
            <Magnet size={20} style={{ color: 'var(--cb-primary)' }} />
            <div className="text-sm font-semibold">Page Grabber</div>
            <div className="text-xs cb-text-muted">Scan pages for media & files</div>
          </button>

          <button
            type="button"
            onClick={() => onOpenView('downloads')}
            className="flex flex-col items-start gap-2 rounded-2xl cb-card p-4 text-left transition hover:shadow-sm"
          >
            <Download size={20} style={{ color: 'var(--cb-primary)' }} />
            <div className="text-sm font-semibold">Downloads</div>
            <div className="text-xs cb-text-muted">{activeDownloadsCount} active in queue</div>
          </button>

          <button
            type="button"
            onClick={() => onOpenView('bookmarks')}
            className="flex flex-col items-start gap-2 rounded-2xl cb-card p-4 text-left transition hover:shadow-sm"
          >
            <Bookmark size={20} style={{ color: 'var(--cb-primary)' }} />
            <div className="text-sm font-semibold">Bookmarks</div>
            <div className="text-xs cb-text-muted">{bookmarksCount} saved links</div>
          </button>
        </div>
      </div>
    </div>
  );
}
