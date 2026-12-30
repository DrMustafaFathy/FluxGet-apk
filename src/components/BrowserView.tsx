import { FormEvent, useEffect, useState } from 'react';
import {
  ArrowLeft,
  ArrowRight,
  Bookmark,
  BookOpen,
  Download,
  EyeOff,
  Globe,
  Home,
  Magnet,
  Plus,
  RotateCw,
  Search,
  ShieldAlert,
  Trash2,
  X,
} from 'lucide-react';
import type {
  BookmarkItem,
  BrowserTab,
  QuickTile,
  ReaderArticle,
  SearchEngineKey,
} from '../types';
import { SEARCH_ENGINES } from '../types';
import { getHost } from '../theme';
import { FluxGetLogo } from './FluxGetLogo';

interface BrowserViewProps {
  tabs: BrowserTab[];
  activeTabId: string;
  searchEngine: SearchEngineKey;
  quickTiles: QuickTile[];
  bookmarks: BookmarkItem[];
  onSelectTab: (id: string) => void;
  onNewTab: (incognito?: boolean) => void;
  onCloseTab: (id: string) => void;
  onNavigate: (tabId: string, rawInput: string) => void;
  onBack: (tabId: string) => void;
  onForward: (tabId: string) => void;
  onModeChange: (tabId: string, mode: 'reader' | 'embed') => void;
  onSearchEngineChange: (engine: SearchEngineKey) => void;
  onAddQuickTile: (title: string, url: string) => void;
  onRemoveQuickTile: (id: string) => void;
  onToggleBookmark: (title: string, url: string) => void;
  onSendToGrabber: (url: string) => void;
  onOpenDownload: (url: string) => void;
  getBlockReason: (url: string) => string | null;
}

export function BrowserView({
  tabs,
  activeTabId,
  searchEngine,
  quickTiles,
  bookmarks,
  onSelectTab,
  onNewTab,
  onCloseTab,
  onNavigate,
  onBack,
  onForward,
  onModeChange,
  onSearchEngineChange,
  onAddQuickTile,
  onRemoveQuickTile,
  onToggleBookmark,
  onSendToGrabber,
  onOpenDownload,
  getBlockReason,
}: BrowserViewProps) {
  const activeTab = tabs.find((t) => t.id === activeTabId) || tabs[0];
  const [address, setAddress] = useState(activeTab?.url || '');
  const [homeQuery, setHomeQuery] = useState('');
  const [article, setArticle] = useState<ReaderArticle | null>(null);
  const [loadingReader, setLoadingReader] = useState(false);
  const [readerError, setReaderError] = useState('');
  const [reloadTick, setReloadTick] = useState(0);
  const [showTileForm, setShowTileForm] = useState(false);
  const [tileTitle, setTileTitle] = useState('');
  const [tileUrl, setTileUrl] = useState('');

  useEffect(() => {
    setAddress(activeTab?.url || '');
  }, [activeTab?.id, activeTab?.url]);

  const blockReason = activeTab?.url ? getBlockReason(activeTab.url) : null;
  const isBookmarked = Boolean(
    activeTab?.url && bookmarks.some((b) => b.url === activeTab.url)
  );

  useEffect(() => {
    if (!activeTab?.url || activeTab.mode !== 'reader' || blockReason) {
      setArticle(null);
      setReaderError('');
      setLoadingReader(false);
      return;
    }

    let cancelled = false;
    setLoadingReader(true);
    setReaderError('');

    fetch(`/api/reader?url=${encodeURIComponent(activeTab.url)}`)
      .then(async (res) => {
        const data = await res.json();
        if (!res.ok) throw new Error(data.error || 'Failed to load page');
        return data as ReaderArticle;
      })
      .then((data) => {
        if (!cancelled) {
          setArticle(data);
          setLoadingReader(false);
        }
      })
      .catch((err) => {
        if (!cancelled) {
          setArticle(null);
          setReaderError(err instanceof Error ? err.message : 'Unable to render page.');
          setLoadingReader(false);
        }
      });

    return () => {
      cancelled = true;
    };
  }, [activeTab?.url, activeTab?.mode, blockReason, reloadTick]);

  const handleAddressSubmit = (e: FormEvent) => {
    e.preventDefault();
    if (!activeTab) return;
    onNavigate(activeTab.id, address.trim());
  };

  const handleHomeSearch = (e: FormEvent) => {
    e.preventDefault();
    if (!activeTab || !homeQuery.trim()) return;
    onNavigate(activeTab.id, homeQuery.trim());
    setHomeQuery('');
  };

  const handleTileSubmit = (e: FormEvent) => {
    e.preventDefault();
    if (!tileTitle.trim() || !tileUrl.trim()) return;
    const normalized = /^https?:\/\//i.test(tileUrl.trim())
      ? tileUrl.trim()
      : `https://${tileUrl.trim()}`;
    onAddQuickTile(tileTitle.trim(), normalized);
    setTileTitle('');
    setTileUrl('');
    setShowTileForm(false);
  };

  if (!activeTab) return null;

  return (
    <div className="flex flex-col h-full min-h-0">
      {/* Tab strip */}
      <div
        className="flex items-center gap-1.5 px-4 pt-2 border-b border-slate-200 dark:border-slate-800 overflow-x-auto"
        style={{ backgroundColor: 'var(--fg-bar)' }}
      >
        {tabs.map((tab) => {
          const isActive = tab.id === activeTab.id;
          return (
            <div
              key={tab.id}
              onClick={() => onSelectTab(tab.id)}
              role="tab"
              aria-selected={isActive}
              tabIndex={0}
              onKeyDown={(e) => {
                if (e.key === 'Enter' || e.key === ' ') onSelectTab(tab.id);
              }}
              className={`group flex items-center gap-2 max-w-[220px] min-w-[120px] px-3 py-2 text-xs font-medium rounded-t-lg cursor-pointer transition-colors border border-b-0 ${
                isActive
                  ? 'bg-white dark:bg-[#171922] text-slate-900 dark:text-slate-100 border-slate-200 dark:border-slate-800'
                  : 'bg-transparent text-slate-600 dark:text-slate-400 border-transparent hover:bg-black/5 dark:hover:bg-white/5'
              }`}
            >
              {tab.incognito ? (
                <EyeOff className="w-3.5 h-3.5 shrink-0 text-violet-500" />
              ) : (
                <Globe className="w-3.5 h-3.5 shrink-0 opacity-70" />
              )}
              <span className="truncate flex-1">{tab.title || 'New Tab'}</span>
              {tabs.length > 1 && (
                <button
                  type="button"
                  aria-label="Close tab"
                  onClick={(e) => {
                    e.stopPropagation();
                    onCloseTab(tab.id);
                  }}
                  className="p-0.5 rounded hover:bg-slate-200 dark:hover:bg-slate-700 text-slate-500 hover:text-slate-900 dark:hover:text-slate-100"
                >
                  <X className="w-3 h-3" />
                </button>
              )}
            </div>
          );
        })}

        <div className="flex items-center gap-1 ml-1 pb-1 shrink-0">
          <button
            type="button"
            onClick={() => onNewTab(false)}
            className="p-1.5 rounded-md text-slate-600 dark:text-slate-300 hover:bg-black/10 dark:hover:bg-white/10 transition-colors"
            title="New Tab"
          >
            <Plus className="w-4 h-4" />
          </button>
          <button
            type="button"
            onClick={() => onNewTab(true)}
            className="p-1.5 rounded-md text-slate-600 dark:text-slate-300 hover:bg-black/10 dark:hover:bg-white/10 transition-colors"
            title="New Incognito Tab"
          >
            <EyeOff className="w-4 h-4" />
          </button>
        </div>
      </div>

      {/* Omnibox toolbar */}
      <div
        className="flex flex-wrap items-center gap-2 px-4 py-2.5 border-b border-slate-200 dark:border-slate-800"
        style={{ backgroundColor: 'var(--fg-surface)' }}
      >
        <div className="flex items-center gap-1 shrink-0">
          <button
            type="button"
            onClick={() => onBack(activeTab.id)}
            disabled={activeTab.historyIndex <= 0}
            className="p-2 rounded-lg text-slate-600 dark:text-slate-300 hover:bg-slate-100 dark:hover:bg-slate-800 disabled:opacity-35"
            title="Back"
          >
            <ArrowLeft className="w-4 h-4" />
          </button>
          <button
            type="button"
            onClick={() => onForward(activeTab.id)}
            disabled={activeTab.historyIndex >= activeTab.history.length - 1}
            className="p-2 rounded-lg text-slate-600 dark:text-slate-300 hover:bg-slate-100 dark:hover:bg-slate-800 disabled:opacity-35"
            title="Forward"
          >
            <ArrowRight className="w-4 h-4" />
          </button>
          <button
            type="button"
            onClick={() => setReloadTick((n) => n + 1)}
            disabled={!activeTab.url}
            className="p-2 rounded-lg text-slate-600 dark:text-slate-300 hover:bg-slate-100 dark:hover:bg-slate-800 disabled:opacity-35"
            title="Reload"
          >
            <RotateCw className="w-4 h-4" />
          </button>
          <button
            type="button"
            onClick={() => onNavigate(activeTab.id, '')}
            className="p-2 rounded-lg text-slate-600 dark:text-slate-300 hover:bg-slate-100 dark:hover:bg-slate-800"
            title="FluxGet Home"
          >
            <Home className="w-4 h-4" />
          </button>
        </div>

        <form onSubmit={handleAddressSubmit} className="flex-1 min-w-[200px] flex items-center">
          <div className="relative flex-1">
            <Search className="w-3.5 h-3.5 absolute left-3 top-1/2 -translate-y-1/2 text-slate-400" />
            <input
              type="text"
              value={address}
              onChange={(e) => setAddress(e.target.value)}
              placeholder={`Search with ${SEARCH_ENGINES.find((e) => e.key === searchEngine)?.label} or enter URL`}
              className="w-full pl-9 pr-3 py-2 text-sm rounded-lg border border-slate-200 dark:border-slate-700 bg-slate-50 dark:bg-slate-900/70 text-slate-900 dark:text-slate-100 placeholder:text-slate-400 focus:outline-none focus:ring-2 focus:ring-indigo-500/40"
            />
          </div>
        </form>

        <div className="flex items-center gap-1.5 shrink-0">
          <select
            value={searchEngine}
            onChange={(e) => onSearchEngineChange(e.target.value as SearchEngineKey)}
            aria-label="Search engine"
            className="px-2.5 py-2 text-xs font-medium rounded-lg border border-slate-200 dark:border-slate-700 bg-slate-50 dark:bg-slate-900 text-slate-700 dark:text-slate-200"
          >
            {SEARCH_ENGINES.map((engine) => (
              <option key={engine.key} value={engine.key}>
                {engine.label}
              </option>
            ))}
          </select>

          <div className="flex items-center p-0.5 rounded-lg bg-slate-100 dark:bg-slate-800 border border-slate-200 dark:border-slate-700">
            <button
              type="button"
              onClick={() => onModeChange(activeTab.id, 'reader')}
              className={`flex items-center gap-1.5 px-2.5 py-1.5 text-xs font-medium rounded-md whitespace-nowrap transition-colors ${
                activeTab.mode === 'reader'
                  ? 'bg-white dark:bg-slate-900 text-slate-900 dark:text-slate-100 shadow-xs'
                  : 'text-slate-600 dark:text-slate-400'
              }`}
            >
              <BookOpen className="w-3.5 h-3.5" />
              Reader
            </button>
            <button
              type="button"
              onClick={() => onModeChange(activeTab.id, 'embed')}
              className={`flex items-center gap-1.5 px-2.5 py-1.5 text-xs font-medium rounded-md whitespace-nowrap transition-colors ${
                activeTab.mode === 'embed'
                  ? 'bg-white dark:bg-slate-900 text-slate-900 dark:text-slate-100 shadow-xs'
                  : 'text-slate-600 dark:text-slate-400'
              }`}
            >
              <Globe className="w-3.5 h-3.5" />
              Embed
            </button>
          </div>

          {activeTab.url && (
            <>
              <button
                type="button"
                onClick={() => onToggleBookmark(activeTab.title || getHost(activeTab.url), activeTab.url)}
                className={`p-2 rounded-lg border border-slate-200 dark:border-slate-700 hover:bg-slate-100 dark:hover:bg-slate-800 ${
                  isBookmarked ? 'text-indigo-600 dark:text-indigo-400' : 'text-slate-600 dark:text-slate-300'
                }`}
                title={isBookmarked ? 'Remove bookmark' : 'Add bookmark'}
              >
                <Bookmark className="w-4 h-4" fill={isBookmarked ? 'currentColor' : 'none'} />
              </button>
              <button
                type="button"
                onClick={() => onSendToGrabber(activeTab.url)}
                className="p-2 rounded-lg border border-slate-200 dark:border-slate-700 text-slate-600 dark:text-slate-300 hover:bg-slate-100 dark:hover:bg-slate-800"
                title="Scan page with Grabber"
              >
                <Magnet className="w-4 h-4" />
              </button>
              <button
                type="button"
                onClick={() => onOpenDownload(activeTab.url)}
                className="p-2 rounded-lg border border-slate-200 dark:border-slate-700 text-slate-600 dark:text-slate-300 hover:bg-slate-100 dark:hover:bg-slate-800"
                title="Queue URL in Downloads"
              >
                <Download className="w-4 h-4" />
              </button>
            </>
          )}
        </div>
      </div>

      {/* Main viewport */}
      <div className="flex-1 overflow-y-auto min-h-0">
        {!activeTab.url ? (
          <div className="max-w-3xl mx-auto px-6 py-16">
            <div className="flex flex-col items-center text-center mb-10">
              <div className="w-16 h-16 rounded-2xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-[#171922] flex items-center justify-center mb-5">
                <FluxGetLogo size={42} />
              </div>
              <h1 className="text-3xl font-bold tracking-tight text-slate-900 dark:text-slate-100">
                {activeTab.incognito ? 'Private session' : 'FluxGet'}
              </h1>
              <p className="mt-2 text-sm text-slate-500 dark:text-slate-400">
                {activeTab.incognito
                  ? 'Pages visited in this tab are skipped from browsing history.'
                  : 'Lightweight web browser with Reader View, page Grabber, and download queue.'}
              </p>

              <form onSubmit={handleHomeSearch} className="mt-7 w-full max-w-xl flex gap-2">
                <input
                  type="text"
                  value={homeQuery}
                  onChange={(e) => setHomeQuery(e.target.value)}
                  placeholder="Enter a URL or search query"
                  className="flex-1 px-4 py-3 text-sm rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-[#171922] text-slate-900 dark:text-slate-100 placeholder:text-slate-400 focus:outline-none focus:ring-2 focus:ring-indigo-500/40"
                />
                <button
                  type="submit"
                  className="px-5 py-3 text-sm font-semibold text-white rounded-xl transition-opacity hover:opacity-90 whitespace-nowrap shrink-0"
                  style={{ backgroundColor: 'var(--fg-primary)' }}
                >
                  Go
                </button>
              </form>
            </div>

            <div className="flex items-center justify-between mb-3">
              <h2 className="text-sm font-semibold text-slate-800 dark:text-slate-200">
                Quick Access
              </h2>
              <button
                type="button"
                onClick={() => setShowTileForm((v) => !v)}
                className="text-xs font-medium text-slate-600 dark:text-slate-300 hover:underline"
              >
                {showTileForm ? 'Cancel' : 'Add shortcut'}
              </button>
            </div>

            {showTileForm && (
              <form
                onSubmit={handleTileSubmit}
                className="mb-4 p-4 rounded-xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-[#171922] flex flex-wrap gap-2"
              >
                <input
                  type="text"
                  value={tileTitle}
                  onChange={(e) => setTileTitle(e.target.value)}
                  placeholder="Name"
                  className="flex-1 min-w-[140px] px-3 py-2 text-sm rounded-lg border border-slate-200 dark:border-slate-700 bg-slate-50 dark:bg-slate-900 text-slate-900 dark:text-slate-100"
                />
                <input
                  type="text"
                  value={tileUrl}
                  onChange={(e) => setTileUrl(e.target.value)}
                  placeholder="https://example.com"
                  className="flex-[2] min-w-[200px] px-3 py-2 text-sm rounded-lg border border-slate-200 dark:border-slate-700 bg-slate-50 dark:bg-slate-900 text-slate-900 dark:text-slate-100"
                />
                <button
                  type="submit"
                  className="px-4 py-2 text-sm font-medium text-white rounded-lg"
                  style={{ backgroundColor: 'var(--fg-primary)' }}
                >
                  Save
                </button>
              </form>
            )}

            <div className="grid grid-cols-2 sm:grid-cols-3 md:grid-cols-4 gap-3">
              {quickTiles.map((tile) => (
                <div
                  key={tile.id}
                  className="group relative rounded-xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-[#171922] p-4 hover:border-slate-300 dark:hover:border-slate-700 transition-colors"
                >
                  <button
                    type="button"
                    onClick={() => onNavigate(activeTab.id, tile.url)}
                    className="w-full text-left"
                  >
                    <div className="w-9 h-9 rounded-lg bg-slate-100 dark:bg-slate-800 flex items-center justify-center text-sm font-bold text-slate-700 dark:text-slate-200 mb-3">
                      {tile.title.slice(0, 1).toUpperCase()}
                    </div>
                    <div className="text-sm font-semibold text-slate-900 dark:text-slate-100 truncate">
                      {tile.title}
                    </div>
                    <div className="text-xs text-slate-500 dark:text-slate-400 truncate mt-0.5">
                      {getHost(tile.url)}
                    </div>
                  </button>
                  <button
                    type="button"
                    aria-label={`Remove ${tile.title}`}
                    onClick={() => onRemoveQuickTile(tile.id)}
                    className="absolute top-2.5 right-2.5 p-1 rounded opacity-0 group-hover:opacity-100 text-slate-400 hover:text-rose-600 transition-opacity"
                  >
                    <Trash2 className="w-3.5 h-3.5" />
                  </button>
                </div>
              ))}
            </div>
          </div>
        ) : blockReason ? (
          <div className="max-w-lg mx-auto px-6 py-24 text-center">
            <div className="w-14 h-14 mx-auto rounded-2xl bg-rose-50 dark:bg-rose-950/50 border border-rose-200 dark:border-rose-900 flex items-center justify-center text-rose-600 dark:text-rose-400 mb-5">
              <ShieldAlert className="w-7 h-7" />
            </div>
            <h2 className="text-xl font-bold text-slate-900 dark:text-slate-100">
              Site blocked by Website Blocker
            </h2>
            <p className="mt-2 text-sm text-slate-600 dark:text-slate-400">
              {getHost(activeTab.url)} matched rule: {blockReason}.
            </p>
            <button
              type="button"
              onClick={() => onNavigate(activeTab.id, '')}
              className="mt-6 px-4 py-2 text-sm font-medium text-white rounded-lg"
              style={{ backgroundColor: 'var(--fg-primary)' }}
            >
              Return Home
            </button>
          </div>
        ) : activeTab.mode === 'embed' ? (
          <div className="flex flex-col h-full min-h-[520px]">
            <div className="px-4 py-2 text-xs text-slate-500 dark:text-slate-400 border-b border-slate-200 dark:border-slate-800 bg-slate-50 dark:bg-slate-900/40 flex items-center justify-between gap-4">
              <span className="truncate">
                Some sites restrict framing. Switch to Reader mode if this panel stays blank.
              </span>
              <button
                type="button"
                onClick={() => onModeChange(activeTab.id, 'reader')}
                className="font-medium whitespace-nowrap hover:underline"
                style={{ color: 'var(--fg-primary)' }}
              >
                Open Reader View
              </button>
            </div>
            <iframe
              key={`${activeTab.url}-${reloadTick}`}
              src={activeTab.url}
              title={activeTab.title || activeTab.url}
              className="flex-1 w-full bg-white border-0"
              sandbox="allow-scripts allow-same-origin allow-forms"
            />
          </div>
        ) : (
          <div className="max-w-3xl mx-auto px-6 py-10">
            {loadingReader ? (
              <div className="space-y-4 animate-pulse">
                <div className="h-4 w-32 bg-slate-200 dark:bg-slate-800 rounded" />
                <div className="h-9 w-3/4 bg-slate-200 dark:bg-slate-800 rounded" />
                <div className="h-4 w-full bg-slate-200 dark:bg-slate-800 rounded" />
                <div className="h-4 w-11/12 bg-slate-200 dark:bg-slate-800 rounded" />
                <div className="h-4 w-4/5 bg-slate-200 dark:bg-slate-800 rounded" />
              </div>
            ) : readerError ? (
              <div className="p-6 rounded-xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-[#171922]">
                <h2 className="text-lg font-semibold text-slate-900 dark:text-slate-100">
                  Could not load Reader View
                </h2>
                <p className="mt-1.5 text-sm text-slate-600 dark:text-slate-400">{readerError}</p>
                <div className="mt-5 flex gap-2">
                  <button
                    type="button"
                    onClick={() => setReloadTick((n) => n + 1)}
                    className="px-4 py-2 text-sm font-medium text-white rounded-lg"
                    style={{ backgroundColor: 'var(--fg-primary)' }}
                  >
                    Retry
                  </button>
                  <button
                    type="button"
                    onClick={() => onModeChange(activeTab.id, 'embed')}
                    className="px-4 py-2 text-sm font-medium rounded-lg border border-slate-200 dark:border-slate-700 text-slate-700 dark:text-slate-200"
                  >
                    Try Embed Mode
                  </button>
                </div>
              </div>
            ) : article ? (
              <article className="rounded-xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-[#171922] p-8 md:p-10">
                <div className="flex flex-wrap items-center gap-2 text-xs text-slate-500 dark:text-slate-400 mb-4">
                  <span>{article.siteName}</span>
                  {article.byline && (
                    <>
                      <span aria-hidden="true">·</span>
                      <span>{article.byline}</span>
                    </>
                  )}
                  <span aria-hidden="true">·</span>
                  <span className="tabular-nums">{article.readingMinutes} min read</span>
                  <span aria-hidden="true">·</span>
                  <span className="tabular-nums">{article.wordCount} words</span>
                </div>
                <h1 className="text-3xl font-bold tracking-tight text-slate-900 dark:text-slate-100 mb-6">
                  {article.title}
                </h1>
                <div className="space-y-4 text-[15px] leading-7 text-slate-700 dark:text-slate-300">
                  {article.blocks.map((block, idx) =>
                    block.kind === 'heading' ? (
                      <h2
                        key={idx}
                        className="text-xl font-semibold text-slate-900 dark:text-slate-100 pt-4"
                      >
                        {block.text}
                      </h2>
                    ) : block.kind === 'quote' ? (
                      <blockquote
                        key={idx}
                        className="py-2 px-4 rounded-lg bg-slate-50 dark:bg-slate-900/60 border border-slate-200 dark:border-slate-800 italic text-slate-600 dark:text-slate-300"
                      >
                        {block.text}
                      </blockquote>
                    ) : (
                      <p key={idx}>{block.text}</p>
                    )
                  )}
                </div>
              </article>
            ) : null}
          </div>
        )}
      </div>
    </div>
  );
}
