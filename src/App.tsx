import React, { useCallback, useEffect, useMemo, useState } from 'react';
import {
  ArrowLeft,
  ArrowRight,
  Bookmark,
  Clock,
  Download,
  EyeOff,
  FileCode2,
  Home,
  Layers,
  Magnet,
  Moon,
  Plus,
  RotateCw,
  Settings,
  Shield,
  ShieldAlert,
  ShieldCheck,
  Star,
  Sun,
  X,
} from 'lucide-react';
import { BlockerView } from './components/BlockerView';
import { BookmarksView } from './components/BookmarksView';
import { BrowserViewport } from './components/BrowserViewport';
import { ClintHome } from './components/ClintHome';
import { ClintLogo } from './components/ClintLogo';
import { DownloadsView } from './components/DownloadsView';
import { GrabberView } from './components/GrabberView';
import { HistoryView } from './components/HistoryView';
import { SettingsView } from './components/SettingsView';
import { TabDrawer } from './components/TabDrawer';
import { UserScriptsView } from './components/UserScriptsView';
import {
  DEFAULT_BLOCKER_CATEGORIES,
  DEFAULT_BOOKMARK_FOLDERS,
  DEFAULT_BOOKMARKS,
  DEFAULT_HOME_TILES,
  DEFAULT_PROFILES,
  DEFAULT_USER_SCRIPTS,
} from './store/defaults';
import { applyClintTheme, type SurfaceIntensity, type ThemeMode } from './theme/palettes';
import type {
  AppView,
  BlockerCategoryId,
  BookmarkFolder,
  BookmarkItem,
  BrowserProfile,
  BrowserTab,
  BuiltInSearchEngineKey,
  DownloadItem,
  GrabbedFile,
  HistoryItem,
  HomeSiteTile,
  TabRenderMode,
  UserScriptItem,
  WebsiteBlockerCategory,
} from './types';
import {
  checkBlockedUrl,
  classifyDownloadCategory,
  createId,
  getDisplayHost,
  getFilenameFromUrl,
  resolveNavigationInput,
} from './utils/browser';

const STORAGE_KEY = 'clint_browser_web_state_v1';

interface PersistedState {
  themeMode: ThemeMode;
  accentKey: string;
  surfaceIntensity: SurfaceIntensity;
  searchEngine: BuiltInSearchEngineKey;
  profiles: BrowserProfile[];
  activeProfileId: string;
  homeTiles: HomeSiteTile[];
  bookmarks: BookmarkItem[];
  folders: BookmarkFolder[];
  history: HistoryItem[];
  downloads: DownloadItem[];
  speedLimitKbps: number;
  quiverGuardEnabled: boolean;
  blockerCategories: WebsiteBlockerCategory[];
  customBlockedDomains: string[];
  userScripts: UserScriptItem[];
}

function loadPersisted(): PersistedState {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (raw) {
      const parsed = JSON.parse(raw) as Partial<PersistedState>;
      return {
        themeMode: parsed.themeMode === 'dark' ? 'dark' : 'light',
        accentKey: typeof parsed.accentKey === 'string' ? parsed.accentKey : 'purple',
        surfaceIntensity: parsed.surfaceIntensity ?? 'soft_tint',
        searchEngine: parsed.searchEngine ?? 'duckduckgo',
        profiles: Array.isArray(parsed.profiles) && parsed.profiles.length ? parsed.profiles : DEFAULT_PROFILES,
        activeProfileId: parsed.activeProfileId || 'default',
        homeTiles: Array.isArray(parsed.homeTiles) ? parsed.homeTiles : DEFAULT_HOME_TILES,
        bookmarks: Array.isArray(parsed.bookmarks) ? parsed.bookmarks : DEFAULT_BOOKMARKS,
        folders: Array.isArray(parsed.folders) ? parsed.folders : DEFAULT_BOOKMARK_FOLDERS,
        history: Array.isArray(parsed.history) ? parsed.history : [],
        downloads: Array.isArray(parsed.downloads) ? parsed.downloads : [],
        speedLimitKbps: typeof parsed.speedLimitKbps === 'number' ? parsed.speedLimitKbps : 0,
        quiverGuardEnabled: typeof parsed.quiverGuardEnabled === 'boolean' ? parsed.quiverGuardEnabled : true,
        blockerCategories:
          Array.isArray(parsed.blockerCategories) && parsed.blockerCategories.length
            ? parsed.blockerCategories
            : DEFAULT_BLOCKER_CATEGORIES,
        customBlockedDomains: Array.isArray(parsed.customBlockedDomains) ? parsed.customBlockedDomains : [],
        userScripts: Array.isArray(parsed.userScripts) ? parsed.userScripts : DEFAULT_USER_SCRIPTS,
      };
    }
  } catch {
    // ignore storage errors
  }
  return {
    themeMode: 'dark',
    accentKey: 'purple',
    surfaceIntensity: 'soft_tint',
    searchEngine: 'duckduckgo',
    profiles: DEFAULT_PROFILES,
    activeProfileId: 'default',
    homeTiles: DEFAULT_HOME_TILES,
    bookmarks: DEFAULT_BOOKMARKS,
    folders: DEFAULT_BOOKMARK_FOLDERS,
    history: [],
    downloads: [],
    speedLimitKbps: 0,
    quiverGuardEnabled: true,
    blockerCategories: DEFAULT_BLOCKER_CATEGORIES,
    customBlockedDomains: [],
    userScripts: DEFAULT_USER_SCRIPTS,
  };
}

function createTab(profileId: string, isIncognito = false, url = ''): BrowserTab {
  return {
    id: createId(),
    title: isIncognito ? 'Incognito Tab' : url ? getDisplayHost(url) : 'New Tab',
    url,
    isIncognito,
    isPinned: false,
    profileId,
    history: [url],
    historyIndex: 0,
    renderMode: 'reader',
    lastActiveAt: Date.now(),
  };
}

const NAV_ITEMS: { view: AppView; label: string; icon: React.ReactNode }[] = [
  { view: 'browser', label: 'Browser', icon: <Home size={16} /> },
  { view: 'grabber', label: 'Grabber', icon: <Magnet size={16} /> },
  { view: 'downloads', label: 'Downloads', icon: <Download size={16} /> },
  { view: 'bookmarks', label: 'Bookmarks', icon: <Bookmark size={16} /> },
  { view: 'history', label: 'History', icon: <Clock size={16} /> },
  { view: 'blocker', label: 'Shields', icon: <Shield size={16} /> },
  { view: 'scripts', label: 'Scripts', icon: <FileCode2 size={16} /> },
  { view: 'settings', label: 'Settings', icon: <Settings size={16} /> },
];

export default function App() {
  const initial = useMemo(() => loadPersisted(), []);

  const [themeMode, setThemeMode] = useState<ThemeMode>(initial.themeMode);
  const [accentKey, setAccentKey] = useState<string>(initial.accentKey);
  const [surfaceIntensity, setSurfaceIntensity] = useState<SurfaceIntensity>(initial.surfaceIntensity);
  const [searchEngine, setSearchEngine] = useState<BuiltInSearchEngineKey>(initial.searchEngine);
  const [profiles, setProfiles] = useState<BrowserProfile[]>(initial.profiles);
  const [activeProfileId, setActiveProfileId] = useState<string>(initial.activeProfileId);
  const [homeTiles, setHomeTiles] = useState<HomeSiteTile[]>(initial.homeTiles);
  const [bookmarks, setBookmarks] = useState<BookmarkItem[]>(initial.bookmarks);
  const [folders, setFolders] = useState<BookmarkFolder[]>(initial.folders);
  const [history, setHistory] = useState<HistoryItem[]>(initial.history);
  const [downloads, setDownloads] = useState<DownloadItem[]>(initial.downloads);
  const [speedLimitKbps, setSpeedLimitKbps] = useState<number>(initial.speedLimitKbps);
  const [quiverGuardEnabled, setQuiverGuardEnabled] = useState<boolean>(initial.quiverGuardEnabled);
  const [blockerCategories, setBlockerCategories] = useState<WebsiteBlockerCategory[]>(initial.blockerCategories);
  const [customBlockedDomains, setCustomBlockedDomains] = useState<string[]>(initial.customBlockedDomains);
  const [userScripts, setUserScripts] = useState<UserScriptItem[]>(initial.userScripts);

  const [tabs, setTabs] = useState<BrowserTab[]>(() => [createTab(initial.activeProfileId)]);
  const [activeTabId, setActiveTabId] = useState<string>(() => '');
  const [activeView, setActiveView] = useState<AppView>('browser');
  const [addressInput, setAddressInput] = useState('');
  const [tabDrawerOpen, setTabDrawerOpen] = useState(false);
  const [reloadToken, setReloadToken] = useState(0);
  const [grabberInitialUrl, setGrabberInitialUrl] = useState('');
  const [tempAllowedDomains, setTempAllowedDomains] = useState<Set<string>>(new Set());

  const activeTab = useMemo(
    () => tabs.find((t) => t.id === activeTabId) ?? tabs[0],
    [tabs, activeTabId],
  );

  useEffect(() => {
    if (!activeTabId && tabs[0]) {
      setActiveTabId(tabs[0].id);
    }
  }, [activeTabId, tabs]);

  useEffect(() => {
    setAddressInput(activeTab?.url || '');
  }, [activeTab?.id, activeTab?.url]);

  useEffect(() => {
    applyClintTheme(accentKey, themeMode, surfaceIntensity);
  }, [accentKey, themeMode, surfaceIntensity]);

  useEffect(() => {
    const state: PersistedState = {
      themeMode,
      accentKey,
      surfaceIntensity,
      searchEngine,
      profiles,
      activeProfileId,
      homeTiles,
      bookmarks,
      folders,
      history,
      downloads,
      speedLimitKbps,
      quiverGuardEnabled,
      blockerCategories,
      customBlockedDomains,
      userScripts,
    };
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(state));
    } catch {
      // ignore quota issues
    }
  }, [
    themeMode,
    accentKey,
    surfaceIntensity,
    searchEngine,
    profiles,
    activeProfileId,
    homeTiles,
    bookmarks,
    folders,
    history,
    downloads,
    speedLimitKbps,
    quiverGuardEnabled,
    blockerCategories,
    customBlockedDomains,
    userScripts,
  ]);

  const navigateActiveTab = useCallback(
    (rawInput: string, targetTabId?: string) => {
      const resolved = resolveNavigationInput(rawInput, searchEngine);
      const id = targetTabId ?? activeTab?.id;
      if (!id) return;

      setTabs((prev) =>
        prev.map((tab) => {
          if (tab.id !== id) return tab;
          const nextHistory = tab.history.slice(0, tab.historyIndex + 1);
          nextHistory.push(resolved);
          const nextTitle = resolved ? getDisplayHost(resolved) : tab.isIncognito ? 'Incognito Tab' : 'New Tab';
          if (resolved && !tab.isIncognito) {
            setHistory((h) => [
              {
                id: createId(),
                url: resolved,
                title: nextTitle,
                visitedAt: Date.now(),
                profileId: tab.profileId,
              },
              ...h.filter((entry) => entry.url !== resolved).slice(0, 199),
            ]);
          }
          return {
            ...tab,
            url: resolved,
            title: nextTitle,
            history: nextHistory,
            historyIndex: nextHistory.length - 1,
            lastActiveAt: Date.now(),
          };
        }),
      );
      setActiveView('browser');
    },
    [activeTab?.id, searchEngine],
  );

  const openUrl = useCallback(
    (url: string, inNewTab = false) => {
      if (inNewTab) {
        const created = createTab(activeProfileId, false, url);
        setTabs((prev) => [...prev, created]);
        setActiveTabId(created.id);
        setActiveView('browser');
        setHistory((h) => [
          {
            id: createId(),
            url,
            title: getDisplayHost(url),
            visitedAt: Date.now(),
            profileId: activeProfileId,
          },
          ...h.filter((entry) => entry.url !== url).slice(0, 199),
        ]);
      } else {
        navigateActiveTab(url);
      }
    },
    [activeProfileId, navigateActiveTab],
  );

  const handleNewTab = (isIncognito = false) => {
    const tab = createTab(activeProfileId, isIncognito);
    setTabs((prev) => [...prev, tab]);
    setActiveTabId(tab.id);
    setActiveView('browser');
  };

  const handleCloseTab = (id: string) => {
    setTabs((prev) => {
      if (prev.length === 1) {
        const fresh = createTab(activeProfileId);
        setActiveTabId(fresh.id);
        return [fresh];
      }
      const next = prev.filter((t) => t.id !== id);
      if (activeTabId === id) {
        setActiveTabId(next[next.length - 1].id);
      }
      return next;
    });
  };

  const handleBack = () => {
    if (!activeTab || activeTab.historyIndex <= 0) return;
    const nextIdx = activeTab.historyIndex - 1;
    const nextUrl = activeTab.history[nextIdx];
    setTabs((prev) =>
      prev.map((t) =>
        t.id === activeTab.id
          ? {
              ...t,
              historyIndex: nextIdx,
              url: nextUrl,
              title: nextUrl ? getDisplayHost(nextUrl) : 'New Tab',
            }
          : t,
      ),
    );
    setActiveView('browser');
  };

  const handleForward = () => {
    if (!activeTab || activeTab.historyIndex >= activeTab.history.length - 1) return;
    const nextIdx = activeTab.historyIndex + 1;
    const nextUrl = activeTab.history[nextIdx];
    setTabs((prev) =>
      prev.map((t) =>
        t.id === activeTab.id
          ? {
              ...t,
              historyIndex: nextIdx,
              url: nextUrl,
              title: nextUrl ? getDisplayHost(nextUrl) : 'New Tab',
            }
          : t,
      ),
    );
    setActiveView('browser');
  };

  const handleAddressSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    navigateActiveTab(addressInput);
  };

  const isCurrentBookmarked = useMemo(
    () => Boolean(activeTab?.url && bookmarks.some((b) => b.url === activeTab.url)),
    [activeTab?.url, bookmarks],
  );

  const toggleCurrentBookmark = () => {
    if (!activeTab?.url) return;
    if (isCurrentBookmarked) {
      setBookmarks((prev) => prev.filter((b) => b.url !== activeTab.url));
    } else {
      setBookmarks((prev) => [
        {
          id: createId(),
          title: activeTab.title || getDisplayHost(activeTab.url),
          url: activeTab.url,
          addedAt: Date.now(),
          folderId: null,
        },
        ...prev,
      ]);
    }
  };

  const blockedInfo = useMemo(() => {
    if (!activeTab?.url) return { blocked: false, reason: '', domain: '' };
    const info = checkBlockedUrl(activeTab.url, blockerCategories, customBlockedDomains);
    if (info.blocked && tempAllowedDomains.has(info.domain)) {
      return { blocked: false, reason: '', domain: info.domain };
    }
    return info;
  }, [activeTab?.url, blockerCategories, customBlockedDomains, tempAllowedDomains]);

  const handleSendToDownloads = (files: GrabbedFile[], startPaused: boolean) => {
    const newItems: DownloadItem[] = files.map((f) => ({
      id: createId(),
      filename: f.filename || getFilenameFromUrl(f.url),
      url: f.url,
      category: classifyDownloadCategory(f.url),
      status: startPaused ? 'PAUSED' : 'COMPLETE',
      sizeBytes: f.sizeBytes,
      progress: startPaused ? 0 : 100,
      createdAt: Date.now(),
      sourcePage: f.sourcePage,
    }));
    setDownloads((prev) => [...newItems, ...prev]);
    setActiveView('downloads');
  };

  const handleAddManualDownload = (url: string) => {
    setDownloads((prev) => [
      {
        id: createId(),
        filename: getFilenameFromUrl(url),
        url,
        category: classifyDownloadCategory(url),
        status: 'QUEUED',
        sizeBytes: null,
        progress: 0,
        createdAt: Date.now(),
      },
      ...prev,
    ]);
  };

  const handleClearAllData = () => {
    localStorage.removeItem(STORAGE_KEY);
    setBookmarks(DEFAULT_BOOKMARKS);
    setFolders(DEFAULT_BOOKMARK_FOLDERS);
    setHistory([]);
    setDownloads([]);
    setHomeTiles(DEFAULT_HOME_TILES);
    setBlockerCategories(DEFAULT_BLOCKER_CATEGORIES);
    setCustomBlockedDomains([]);
    setUserScripts(DEFAULT_USER_SCRIPTS);
    setProfiles(DEFAULT_PROFILES);
    setActiveProfileId('default');
    setTempAllowedDomains(new Set());
  };

  const activeProfile = profiles.find((p) => p.id === activeProfileId) ?? profiles[0];
  const enabledBlockerCount = blockerCategories.filter((c) => c.isEnabled).length + customBlockedDomains.length;
  const activeDownloadsCount = downloads.filter((d) => d.status === 'QUEUED' || d.status === 'DOWNLOADING').length;

  return (
    <div className="flex h-screen flex-col overflow-hidden" style={{ backgroundColor: 'var(--cb-background)' }}>
      {/* Top Tab Strip */}
      <header
        className="flex shrink-0 items-center gap-2 border-b cb-border px-2 pt-2 pb-1.5 sm:px-3"
        style={{ backgroundColor: 'var(--cb-surface)' }}
      >
        <button
          type="button"
          onClick={() => setActiveView('browser')}
          className="flex shrink-0 items-center gap-1.5 rounded-xl px-2 py-1 cb-btn-ghost"
          title="Clint Browser"
        >
          <ClintLogo size={22} />
          <span className="hidden text-xs font-bold tracking-tight sm:inline">Clint</span>
        </button>

        <div className="flex min-w-0 flex-1 items-center gap-1 overflow-x-auto pb-0.5">
          {tabs.map((tab) => {
            const active = activeView === 'browser' && tab.id === activeTab?.id;
            const profile = profiles.find((p) => p.id === tab.profileId);
            return (
              <div
                key={tab.id}
                className={`group flex max-w-[180px] shrink-0 items-center gap-1.5 rounded-xl px-2.5 py-1.5 text-xs transition ${
                  active ? 'shadow-sm' : 'opacity-75 hover:opacity-100'
                }`}
                style={{
                  backgroundColor: active ? 'var(--cb-card)' : 'transparent',
                  border: active ? '1px solid var(--cb-border)' : '1px solid transparent',
                }}
              >
                <button
                  type="button"
                  onClick={() => {
                    setActiveTabId(tab.id);
                    setActiveView('browser');
                  }}
                  className="flex min-w-0 flex-1 items-center gap-1.5 text-left"
                >
                  {tab.isIncognito ? (
                    <EyeOff size={12} className="shrink-0 cb-text-muted" />
                  ) : (
                    <span
                      className="h-2 w-2 shrink-0 rounded-full"
                      style={{ backgroundColor: profile?.color || 'var(--cb-primary)' }}
                    />
                  )}
                  <span className="truncate font-medium">{tab.title || 'New Tab'}</span>
                </button>
                <button
                  type="button"
                  onClick={() => handleCloseTab(tab.id)}
                  className="rounded p-0.5 cb-text-muted hover:text-red-500"
                  aria-label="Close tab"
                >
                  <X size={11} />
                </button>
              </div>
            );
          })}
          <button
            type="button"
            onClick={() => handleNewTab(false)}
            title="New Tab"
            className="shrink-0 rounded-xl p-1.5 cb-text-muted cb-btn-ghost"
          >
            <Plus size={15} />
          </button>
        </div>

        <div className="flex shrink-0 items-center gap-1">
          <button
            type="button"
            onClick={() => setActiveView('settings')}
            className="hidden items-center gap-1.5 rounded-xl px-2 py-1 text-xs font-medium cb-btn-ghost sm:inline-flex"
            title="Switch profile"
          >
            <span
              className="h-2.5 w-2.5 rounded-full"
              style={{ backgroundColor: activeProfile?.color || 'var(--cb-primary)' }}
            />
            <span>{activeProfile?.name}</span>
          </button>
          <button
            type="button"
            onClick={() => setThemeMode((m) => (m === 'dark' ? 'light' : 'dark'))}
            className="rounded-xl p-1.5 cb-text-muted cb-btn-ghost"
            title="Toggle Light / Dark theme"
          >
            {themeMode === 'dark' ? <Sun size={15} /> : <Moon size={15} />}
          </button>
        </div>
      </header>

      {/* Address Bar Toolbar */}
      <div
        className="flex shrink-0 items-center gap-1.5 border-b cb-border px-2 py-2 sm:gap-2 sm:px-3"
        style={{ backgroundColor: 'var(--cb-card)' }}
      >
        <div className="flex items-center gap-0.5">
          <button
            type="button"
            onClick={handleBack}
            disabled={!activeTab || activeTab.historyIndex <= 0}
            className="rounded-xl p-2 cb-btn-ghost disabled:opacity-35"
            title="Back"
          >
            <ArrowLeft size={16} />
          </button>
          <button
            type="button"
            onClick={handleForward}
            disabled={!activeTab || activeTab.historyIndex >= activeTab.history.length - 1}
            className="rounded-xl p-2 cb-btn-ghost disabled:opacity-35"
            title="Forward"
          >
            <ArrowRight size={16} />
          </button>
          <button
            type="button"
            onClick={() => {
              setReloadToken((n) => n + 1);
              setActiveView('browser');
            }}
            className="rounded-xl p-2 cb-btn-ghost"
            title="Reload"
          >
            <RotateCw size={15} />
          </button>
          <button
            type="button"
            onClick={() => navigateActiveTab('')}
            className="rounded-xl p-2 cb-btn-ghost"
            title="Home"
          >
            <Home size={16} />
          </button>
        </div>

        <form onSubmit={handleAddressSubmit} className="flex min-w-0 flex-1 items-center gap-2 rounded-2xl cb-input px-3 py-1.5">
          <button
            type="button"
            onClick={() => setActiveView('blocker')}
            title="Quiver Guard & Website Blocker"
            className="shrink-0"
            style={{
              color: blockedInfo.blocked
                ? 'var(--cb-danger)'
                : quiverGuardEnabled
                  ? 'var(--cb-primary)'
                  : 'var(--cb-text-muted)',
            }}
          >
            {blockedInfo.blocked ? (
              <ShieldAlert size={15} />
            ) : quiverGuardEnabled ? (
              <ShieldCheck size={15} />
            ) : (
              <Shield size={15} />
            )}
          </button>
          <input
            type="text"
            value={addressInput}
            onChange={(e) => setAddressInput(e.target.value)}
            placeholder="Search or enter website address"
            className="w-full min-w-0 bg-transparent text-sm outline-none"
          />
          {activeTab?.url && (
            <button
              type="button"
              onClick={toggleCurrentBookmark}
              title={isCurrentBookmarked ? 'Remove bookmark' : 'Bookmark this page'}
              className="shrink-0"
              style={{ color: isCurrentBookmarked ? 'var(--cb-primary)' : 'var(--cb-text-muted)' }}
            >
              <Star size={15} fill={isCurrentBookmarked ? 'currentColor' : 'none'} />
            </button>
          )}
        </form>

        <div className="flex items-center gap-1">
          <button
            type="button"
            onClick={() => setTabDrawerOpen(true)}
            className="inline-flex h-8 min-w-[32px] items-center justify-center rounded-xl border cb-border px-2 text-xs font-bold cb-btn-ghost"
            title="Open tabs"
          >
            <Layers size={13} className="mr-1" />
            {tabs.length}
          </button>
          <button
            type="button"
            onClick={() => handleNewTab(true)}
            className="hidden rounded-xl p-2 cb-text-muted cb-btn-ghost sm:inline-flex"
            title="New Incognito Tab"
          >
            <EyeOff size={15} />
          </button>
        </div>
      </div>

      {/* Main Content Area */}
      <div className="flex min-h-0 flex-1 overflow-hidden">
        {/* Desktop Side Rail */}
        <nav
          className="hidden w-16 shrink-0 flex-col items-center gap-1 border-r cb-border py-3 md:flex"
          style={{ backgroundColor: 'var(--cb-card-subtle)' }}
        >
          {NAV_ITEMS.map((item) => {
            const active = activeView === item.view;
            return (
              <button
                key={item.view}
                type="button"
                onClick={() => {
                  if (item.view === 'grabber' && activeTab?.url) {
                    setGrabberInitialUrl(activeTab.url);
                  }
                  setActiveView(item.view);
                }}
                className={`flex w-13 flex-col items-center gap-0.5 rounded-xl py-2 text-[10px] font-medium transition ${
                  active ? '' : 'cb-text-muted cb-btn-ghost'
                }`}
                style={
                  active
                    ? { backgroundColor: 'var(--cb-surface)', color: 'var(--cb-primary)' }
                    : undefined
                }
                title={item.label}
              >
                {item.icon}
                <span>{item.label}</span>
              </button>
            );
          })}
        </nav>

        <main className="min-w-0 flex-1 overflow-hidden">
          {activeView === 'browser' && activeTab && (
            activeTab.url ? (
              <BrowserViewport
                tab={activeTab}
                blockedInfo={blockedInfo}
                reloadToken={reloadToken}
                onChangeRenderMode={(mode: TabRenderMode) =>
                  setTabs((prev) =>
                    prev.map((t) => (t.id === activeTab.id ? { ...t, renderMode: mode } : t)),
                  )
                }
                onNavigate={(url) => navigateActiveTab(url)}
                onTitleUpdate={(title) =>
                  setTabs((prev) =>
                    prev.map((t) => (t.id === activeTab.id ? { ...t, title } : t)),
                  )
                }
                onOpenGrabber={(url) => {
                  setGrabberInitialUrl(url);
                  setActiveView('grabber');
                }}
                onAllowDomainTemporarily={(domain) =>
                  setTempAllowedDomains((prev) => new Set(prev).add(domain))
                }
              />
            ) : (
              <ClintHome
                isIncognito={activeTab.isIncognito}
                searchEngine={searchEngine}
                onChangeSearchEngine={setSearchEngine}
                onNavigate={(input) => navigateActiveTab(input)}
                tiles={homeTiles}
                onAddTile={(title, url) =>
                  setHomeTiles((prev) => [...prev, { id: createId(), title, url }])
                }
                onRemoveTile={(id) =>
                  setHomeTiles((prev) => prev.filter((t) => t.id !== id))
                }
                onOpenView={(view) => setActiveView(view)}
                enabledBlockerCount={enabledBlockerCount}
                activeDownloadsCount={activeDownloadsCount}
                bookmarksCount={bookmarks.length}
                quiverGuardEnabled={quiverGuardEnabled}
              />
            )
          )}

          {activeView === 'bookmarks' && (
            <BookmarksView
              bookmarks={bookmarks}
              folders={folders}
              onAddBookmark={(title, url, folderId) =>
                setBookmarks((prev) => [
                  { id: createId(), title, url, addedAt: Date.now(), folderId },
                  ...prev,
                ])
              }
              onDeleteBookmark={(id) =>
                setBookmarks((prev) => prev.filter((b) => b.id !== id))
              }
              onAddFolder={(name) =>
                setFolders((prev) => [...prev, { id: createId(), name }])
              }
              onDeleteFolder={(id) => {
                setFolders((prev) => prev.filter((f) => f.id !== id));
                setBookmarks((prev) =>
                  prev.map((b) => (b.folderId === id ? { ...b, folderId: null } : b)),
                );
              }}
              onOpenUrl={openUrl}
            />
          )}

          {activeView === 'history' && (
            <HistoryView
              history={history}
              onOpenUrl={openUrl}
              onDeleteItem={(id) => setHistory((prev) => prev.filter((h) => h.id !== id))}
              onClearAll={() => setHistory([])}
            />
          )}

          {activeView === 'downloads' && (
            <DownloadsView
              downloads={downloads}
              speedLimitKbps={speedLimitKbps}
              onChangeSpeedLimit={setSpeedLimitKbps}
              onAddManualDownload={handleAddManualDownload}
              onTogglePause={(id) =>
                setDownloads((prev) =>
                  prev.map((d) =>
                    d.id === id
                      ? { ...d, status: d.status === 'PAUSED' ? 'QUEUED' : 'PAUSED' }
                      : d,
                  ),
                )
              }
              onRemoveDownload={(id) =>
                setDownloads((prev) => prev.filter((d) => d.id !== id))
              }
              onClearCompleted={() =>
                setDownloads((prev) => prev.filter((d) => d.status !== 'COMPLETE'))
              }
            />
          )}

          {activeView === 'grabber' && (
            <GrabberView
              initialUrl={grabberInitialUrl || activeTab?.url || ''}
              onSendToDownloads={handleSendToDownloads}
            />
          )}

          {activeView === 'blocker' && (
            <BlockerView
              quiverGuardEnabled={quiverGuardEnabled}
              onToggleQuiverGuard={() => setQuiverGuardEnabled((v) => !v)}
              categories={blockerCategories}
              onToggleCategory={(id: BlockerCategoryId) =>
                setBlockerCategories((prev) =>
                  prev.map((c) => (c.id === id ? { ...c, isEnabled: !c.isEnabled } : c)),
                )
              }
              customBlockedDomains={customBlockedDomains}
              onAddCustomDomain={(domain) =>
                setCustomBlockedDomains((prev) =>
                  prev.includes(domain) ? prev : [...prev, domain],
                )
              }
              onRemoveCustomDomain={(domain) =>
                setCustomBlockedDomains((prev) => prev.filter((d) => d !== domain))
              }
            />
          )}

          {activeView === 'scripts' && (
            <UserScriptsView
              scripts={userScripts}
              onSaveScript={(script, existingId) => {
                if (existingId) {
                  setUserScripts((prev) =>
                    prev.map((s) =>
                      s.id === existingId ? { ...s, ...script, updatedAt: Date.now() } : s,
                    ),
                  );
                } else {
                  setUserScripts((prev) => [
                    { ...script, id: createId(), updatedAt: Date.now() },
                    ...prev,
                  ]);
                }
              }}
              onToggleScript={(id) =>
                setUserScripts((prev) =>
                  prev.map((s) => (s.id === id ? { ...s, enabled: !s.enabled } : s)),
                )
              }
              onDeleteScript={(id) =>
                setUserScripts((prev) => prev.filter((s) => s.id !== id))
              }
            />
          )}

          {activeView === 'settings' && (
            <SettingsView
              themeMode={themeMode}
              onChangeThemeMode={setThemeMode}
              accentKey={accentKey}
              onChangeAccentKey={setAccentKey}
              surfaceIntensity={surfaceIntensity}
              onChangeSurfaceIntensity={setSurfaceIntensity}
              searchEngine={searchEngine}
              onChangeSearchEngine={setSearchEngine}
              profiles={profiles}
              activeProfileId={activeProfileId}
              onSelectProfile={setActiveProfileId}
              onCreateProfile={(name, color) => {
                const p: BrowserProfile = { id: createId(), name, color };
                setProfiles((prev) => [...prev, p]);
                setActiveProfileId(p.id);
              }}
              onDeleteProfile={(id) => {
                if (profiles.length <= 1) return;
                setProfiles((prev) => {
                  const next = prev.filter((p) => p.id !== id);
                  if (activeProfileId === id) setActiveProfileId(next[0].id);
                  return next;
                });
              }}
              onClearAllData={handleClearAllData}
            />
          )}
        </main>
      </div>

      {/* Mobile Bottom Navigation */}
      <nav
        className="flex shrink-0 items-center justify-around border-t cb-border px-1 py-1.5 md:hidden"
        style={{ backgroundColor: 'var(--cb-card)' }}
      >
        {NAV_ITEMS.slice(0, 6).map((item) => {
          const active = activeView === item.view;
          return (
            <button
              key={item.view}
              type="button"
              onClick={() => setActiveView(item.view)}
              className="flex flex-col items-center gap-0.5 rounded-xl px-2 py-1 text-[10px] font-medium"
              style={{ color: active ? 'var(--cb-primary)' : 'var(--cb-text-muted)' }}
            >
              {item.icon}
              <span>{item.label}</span>
            </button>
          );
        })}
        <button
          type="button"
          onClick={() => setActiveView('settings')}
          className="flex flex-col items-center gap-0.5 rounded-xl px-2 py-1 text-[10px] font-medium"
          style={{ color: activeView === 'settings' ? 'var(--cb-primary)' : 'var(--cb-text-muted)' }}
        >
          <Settings size={16} />
          <span>More</span>
        </button>
      </nav>

      <TabDrawer
        open={tabDrawerOpen}
        onClose={() => setTabDrawerOpen(false)}
        tabs={tabs}
        activeTabId={activeTab?.id ?? ''}
        profiles={profiles}
        onSelectTab={(id) => {
          setActiveTabId(id);
          setActiveView('browser');
        }}
        onCloseTab={handleCloseTab}
        onTogglePin={(id) =>
          setTabs((prev) =>
            prev.map((t) => (t.id === id ? { ...t, isPinned: !t.isPinned } : t)),
          )
        }
        onNewTab={handleNewTab}
      />
    </div>
  );
}
