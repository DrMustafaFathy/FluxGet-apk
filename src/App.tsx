import { FormEvent, useEffect, useState } from 'react';
import { Plus, X } from 'lucide-react';
import type {
  AccentKey,
  BlockerCategoryState,
  BookmarkItem,
  BrowserProfile,
  BrowserTab,
  DownloadItem,
  GrabbedItem,
  HistoryEntry,
  NavView,
  QuickTile,
  SearchEngineKey,
  UserScriptItem,
} from './types';
import { SEARCH_ENGINES } from './types';
import {
  DEFAULT_BLOCKER_CATEGORIES,
  FLUXGET_PALETTES,
  extractFilename,
  getHost,
  inferCategoryFromUrl,
} from './theme';
import { FluxGetLogo } from './components/FluxGetLogo';
import { BrowserView } from './components/BrowserView';
import { DownloadsView } from './components/DownloadsView';
import { GrabberView } from './components/GrabberView';
import { LibraryView } from './components/LibraryView';
import { SettingsView } from './components/SettingsView';

const STORAGE_KEY = 'fluxget_web_state_v1';

interface PersistedState {
  darkMode: boolean;
  accent: AccentKey;
  searchEngine: SearchEngineKey;
  quickTiles: QuickTile[];
  bookmarks: BookmarkItem[];
  history: HistoryEntry[];
  downloads: DownloadItem[];
  blockerCategories: BlockerCategoryState[];
  customBlockedDomains: string[];
  scripts: UserScriptItem[];
  profiles: BrowserProfile[];
  activeProfileId: string;
}

const DEFAULT_STATE: PersistedState = {
  darkMode: false,
  accent: 'default',
  searchEngine: 'duckduckgo',
  quickTiles: [
    { id: 't1', title: 'Wikipedia', url: 'https://en.wikipedia.org/wiki/Main_Page' },
    { id: 't2', title: 'MDN Docs', url: 'https://developer.mozilla.org/en-US/' },
    { id: 't3', title: 'GitHub', url: 'https://github.com/DrMustafaFathy/FluxGet-apk' },
    { id: 't4', title: 'Example', url: 'https://example.com' },
  ],
  bookmarks: [
    {
      id: 'b1',
      title: 'FluxGet Repository',
      url: 'https://github.com/DrMustafaFathy/FluxGet-apk',
      folder: 'Projects',
      createdAt: Date.now() - 86_400_000,
    },
    {
      id: 'b2',
      title: 'MDN Web Docs',
      url: 'https://developer.mozilla.org/en-US/',
      folder: 'Reference',
      createdAt: Date.now() - 43_200_000,
    },
  ],
  history: [],
  downloads: [],
  blockerCategories: DEFAULT_BLOCKER_CATEGORIES,
  customBlockedDomains: [],
  scripts: [],
  profiles: [{ id: 'p1', name: 'Personal', color: '#4F46E5' }],
  activeProfileId: 'p1',
};

function loadState(): PersistedState {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (!raw) return DEFAULT_STATE;
    const parsed = JSON.parse(raw) as Partial<PersistedState>;
    return { ...DEFAULT_STATE, ...parsed };
  } catch {
    return DEFAULT_STATE;
  }
}

function makeTab(incognito = false, url = ''): BrowserTab {
  return {
    id: crypto.randomUUID(),
    title: url ? getHost(url) || url : incognito ? 'Private Tab' : 'New Tab',
    url,
    incognito,
    mode: 'reader',
    history: [url],
    historyIndex: 0,
  };
}

function resolveUserInputToUrl(raw: string, engineKey: SearchEngineKey): string {
  const trimmed = raw.trim();
  if (!trimmed) return '';
  if (/^https?:\/\//i.test(trimmed)) return trimmed;
  if (!trimmed.includes(' ') && trimmed.includes('.')) return `https://${trimmed}`;
  const engine = SEARCH_ENGINES.find((e) => e.key === engineKey) || SEARCH_ENGINES[0];
  return engine.queryPrefix + encodeURIComponent(trimmed);
}

const NAV_ITEMS: Array<{ key: NavView; label: string }> = [
  { key: 'browser', label: 'Browser' },
  { key: 'downloads', label: 'Downloads' },
  { key: 'grabber', label: 'Grabber' },
  { key: 'library', label: 'Library' },
  { key: 'settings', label: 'Settings' },
];

export default function App() {
  const [persisted, setPersisted] = useState<PersistedState>(loadState);
  const [view, setView] = useState<NavView>('browser');
  const [tabs, setTabs] = useState<BrowserTab[]>(() => [makeTab(false, '')]);
  const [activeTabId, setActiveTabId] = useState<string>(() => '');
  const [grabberUrl, setGrabberUrl] = useState('');
  const [speedLimitMbps, setSpeedLimitMbps] = useState(0);
  const [addDownloadOpen, setAddDownloadOpen] = useState(false);
  const [downloadUrlInput, setDownloadUrlInput] = useState('');

  useEffect(() => {
    if (!activeTabId && tabs[0]) setActiveTabId(tabs[0].id);
  }, [activeTabId, tabs]);

  useEffect(() => {
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(persisted));
    } catch {
      // Ignore storage quota issues
    }
  }, [persisted]);

  useEffect(() => {
    const root = document.documentElement;
    if (persisted.darkMode) root.classList.add('dark');
    else root.classList.remove('dark');

    const palette =
      FLUXGET_PALETTES.find((p) => p.key === persisted.accent) || FLUXGET_PALETTES[0];
    root.style.setProperty('--fg-primary', persisted.darkMode ? palette.darkPrimary : palette.lightPrimary);
    root.style.setProperty('--fg-bg', persisted.darkMode ? palette.darkBg : palette.lightBg);
    root.style.setProperty('--fg-surface', persisted.darkMode ? palette.darkSurface : palette.lightSurface);
    root.style.setProperty('--fg-bar', persisted.darkMode ? palette.darkBar : palette.lightBar);
  }, [persisted.darkMode, persisted.accent]);

  // Simulate progressive queue updates for active downloads in the web preview
  useEffect(() => {
    const hasActive = persisted.downloads.some((d) => d.status === 'active');
    if (!hasActive) return;
    const capBps = speedLimitMbps > 0 ? speedLimitMbps * 1024 * 1024 : 8 * 1024 * 1024;
    const timer = setInterval(() => {
      setPersisted((prev) => ({
        ...prev,
        downloads: prev.downloads.map((item) => {
          if (item.status !== 'active') return item;
          const step = Math.min(capBps, Math.max(512_000, item.totalBytes * 0.08));
          const nextBytes = Math.min(item.totalBytes, item.downloadedBytes + step);
          const nextProgress = (nextBytes / item.totalBytes) * 100;
          return {
            ...item,
            downloadedBytes: nextBytes,
            progress: nextProgress,
            speedBps: nextBytes >= item.totalBytes ? 0 : step,
            status: nextBytes >= item.totalBytes ? 'completed' : 'active',
          };
        }),
      }));
    }, 650);
    return () => clearInterval(timer);
  }, [persisted.downloads, speedLimitMbps]);

  const getBlockReason = (url: string): string | null => {
    const host = getHost(url);
    if (!host) return null;
    for (const rule of persisted.customBlockedDomains) {
      if (host === rule || host.endsWith(`.${rule}`)) return `Custom rule (${rule})`;
    }
    for (const cat of persisted.blockerCategories) {
      if (!cat.enabled) continue;
      for (const sample of cat.sampleDomains) {
        if (host === sample || host.endsWith(`.${sample}`)) return `${cat.label} filter`;
      }
    }
    return null;
  };

  const navigateTab = (tabId: string, rawInput: string) => {
    const resolved = rawInput.trim()
      ? resolveUserInputToUrl(rawInput, persisted.searchEngine)
      : '';
    setTabs((prev) =>
      prev.map((tab) => {
        if (tab.id !== tabId) return tab;
        const nextHistory = tab.history.slice(0, tab.historyIndex + 1);
        nextHistory.push(resolved);
        return {
          ...tab,
          url: resolved,
          title: resolved ? getHost(resolved) || resolved : tab.incognito ? 'Private Tab' : 'New Tab',
          history: nextHistory,
          historyIndex: nextHistory.length - 1,
        };
      })
    );
    const targetTab = tabs.find((t) => t.id === tabId);
    if (resolved && targetTab && !targetTab.incognito && !getBlockReason(resolved)) {
      setPersisted((prev) => ({
        ...prev,
        history: [
          { id: crypto.randomUUID(), title: getHost(resolved) || resolved, url: resolved, visitedAt: Date.now() },
          ...prev.history.slice(0, 199),
        ],
      }));
    }
  };

  const queueDownloadUrl = (rawUrl: string, customName?: string) => {
    const clean = rawUrl.trim();
    if (!clean) return;
    const normalized = /^https?:\/\//i.test(clean) ? clean : `https://${clean}`;
    const filename = customName || extractFilename(normalized);
    const category = inferCategoryFromUrl(filename || normalized);
    const totalBytes = 12 * 1024 * 1024 + (filename.length % 15) * 4 * 1024 * 1024;
    const entry: DownloadItem = {
      id: crypto.randomUUID(),
      filename,
      url: normalized,
      category,
      status: 'active',
      progress: 0,
      totalBytes,
      downloadedBytes: 0,
      speedBps: 0,
      addedAt: Date.now(),
    };
    setPersisted((prev) => ({ ...prev, downloads: [entry, ...prev.downloads] }));
    setView('downloads');
  };

  const handleBatchGrab = (items: GrabbedItem[]) => {
    const newEntries: DownloadItem[] = items.map((item) => {
      const totalBytes = 8 * 1024 * 1024 + (item.filename.length % 10) * 3 * 1024 * 1024;
      return {
        id: crypto.randomUUID(),
        filename: item.filename,
        url: item.url,
        category: inferCategoryFromUrl(item.filename),
        status: 'active',
        progress: 0,
        totalBytes,
        downloadedBytes: 0,
        speedBps: 0,
        addedAt: Date.now(),
      };
    });
    setPersisted((prev) => ({ ...prev, downloads: [...newEntries, ...prev.downloads] }));
    setView('downloads');
  };

  const handleAddDownloadSubmit = (e: FormEvent) => {
    e.preventDefault();
    if (!downloadUrlInput.trim()) return;
    queueDownloadUrl(downloadUrlInput.trim());
    setDownloadUrlInput('');
    setAddDownloadOpen(false);
  };

  return (
    <div className="flex flex-col h-screen overflow-hidden" style={{ backgroundColor: 'var(--fg-bg)' }}>
      {/* Top Bar Contract: Brand — Nav Links — Primary Action */}
      <header
        className="flex items-center justify-between gap-8 px-5 h-14 border-b border-slate-200 dark:border-slate-800 shrink-0"
        style={{ backgroundColor: 'var(--fg-surface)' }}
      >
        <button
          type="button"
          onClick={() => setView('browser')}
          className="flex items-center gap-2 text-lg font-bold tracking-tight text-slate-900 dark:text-slate-100 whitespace-nowrap shrink-0"
        >
          <FluxGetLogo size={24} />
          <span>FluxGet</span>
        </button>

        <nav className="flex items-center gap-5 overflow-x-auto">
          {NAV_ITEMS.map((item) => {
            const active = view === item.key;
            return (
              <button
                key={item.key}
                type="button"
                onClick={() => setView(item.key)}
                className={`text-sm font-medium whitespace-nowrap shrink-0 py-1 border-b-2 transition-colors ${
                  active
                    ? 'text-slate-900 dark:text-slate-100 border-current'
                    : 'text-slate-500 dark:text-slate-400 border-transparent hover:text-slate-900 dark:hover:text-slate-100'
                }`}
                style={active ? { borderBottomColor: 'var(--fg-primary)' } : undefined}
              >
                {item.label}
              </button>
            );
          })}
        </nav>

        <div className="flex items-center shrink-0">
          <button
            type="button"
            onClick={() => setAddDownloadOpen(true)}
            className="flex items-center gap-1.5 px-3.5 py-2 text-xs font-semibold text-white rounded-lg hover:opacity-90 transition-opacity whitespace-nowrap shrink-0"
            style={{ backgroundColor: 'var(--fg-primary)' }}
          >
            <Plus className="w-3.5 h-3.5" />
            Add Download
          </button>
        </div>
      </header>

      {/* Main Content */}
      <main className="flex-1 overflow-y-auto min-h-0">
        {view === 'browser' && (
          <BrowserView
            tabs={tabs}
            activeTabId={activeTabId}
            searchEngine={persisted.searchEngine}
            quickTiles={persisted.quickTiles}
            bookmarks={persisted.bookmarks}
            onSelectTab={setActiveTabId}
            onNewTab={(incognito = false) => {
              const t = makeTab(incognito, '');
              setTabs((prev) => [...prev, t]);
              setActiveTabId(t.id);
            }}
            onCloseTab={(id) => {
              setTabs((prev) => {
                if (prev.length <= 1) return prev;
                const next = prev.filter((t) => t.id !== id);
                if (activeTabId === id && next[0]) setActiveTabId(next[0].id);
                return next;
              });
            }}
            onNavigate={navigateTab}
            onBack={(id) =>
              setTabs((prev) =>
                prev.map((t) => {
                  if (t.id !== id || t.historyIndex <= 0) return t;
                  const idx = t.historyIndex - 1;
                  const url = t.history[idx];
                  return { ...t, historyIndex: idx, url, title: url ? getHost(url) : 'New Tab' };
                })
              )
            }
            onForward={(id) =>
              setTabs((prev) =>
                prev.map((t) => {
                  if (t.id !== id || t.historyIndex >= t.history.length - 1) return t;
                  const idx = t.historyIndex + 1;
                  const url = t.history[idx];
                  return { ...t, historyIndex: idx, url, title: url ? getHost(url) : 'New Tab' };
                })
              )
            }
            onModeChange={(id, mode) =>
              setTabs((prev) => prev.map((t) => (t.id === id ? { ...t, mode } : t)))
            }
            onSearchEngineChange={(searchEngine) =>
              setPersisted((prev) => ({ ...prev, searchEngine }))
            }
            onAddQuickTile={(title, url) =>
              setPersisted((prev) => ({
                ...prev,
                quickTiles: [...prev.quickTiles, { id: crypto.randomUUID(), title, url }],
              }))
            }
            onRemoveQuickTile={(id) =>
              setPersisted((prev) => ({
                ...prev,
                quickTiles: prev.quickTiles.filter((t) => t.id !== id),
              }))
            }
            onToggleBookmark={(title, url) =>
              setPersisted((prev) => {
                const exists = prev.bookmarks.some((b) => b.url === url);
                if (exists) {
                  return { ...prev, bookmarks: prev.bookmarks.filter((b) => b.url !== url) };
                }
                return {
                  ...prev,
                  bookmarks: [
                    { id: crypto.randomUUID(), title, url, folder: 'General', createdAt: Date.now() },
                    ...prev.bookmarks,
                  ],
                };
              })
            }
            onSendToGrabber={(url) => {
              setGrabberUrl(url);
              setView('grabber');
            }}
            onOpenDownload={(url) => {
              setDownloadUrlInput(url);
              setAddDownloadOpen(true);
            }}
            getBlockReason={getBlockReason}
          />
        )}

        {view === 'downloads' && (
          <DownloadsView
            items={persisted.downloads}
            speedLimitMbps={speedLimitMbps}
            onSpeedLimitChange={setSpeedLimitMbps}
            onTogglePause={(id) =>
              setPersisted((prev) => ({
                ...prev,
                downloads: prev.downloads.map((item) =>
                  item.id === id
                    ? { ...item, status: item.status === 'active' ? 'paused' : 'active', speedBps: 0 }
                    : item
                ),
              }))
            }
            onRetry={(id) =>
              setPersisted((prev) => ({
                ...prev,
                downloads: prev.downloads.map((item) =>
                  item.id === id ? { ...item, status: 'active', progress: 0, downloadedBytes: 0 } : item
                ),
              }))
            }
            onRemove={(id) =>
              setPersisted((prev) => ({
                ...prev,
                downloads: prev.downloads.filter((item) => item.id !== id),
              }))
            }
            onClearCompleted={() =>
              setPersisted((prev) => ({
                ...prev,
                downloads: prev.downloads.filter((item) => item.status !== 'completed'),
              }))
            }
            onOpenAddModal={() => setAddDownloadOpen(true)}
          />
        )}

        {view === 'grabber' && (
          <GrabberView initialUrl={grabberUrl} onQueueBatch={handleBatchGrab} />
        )}

        {view === 'library' && (
          <LibraryView
            bookmarks={persisted.bookmarks}
            history={persisted.history}
            onOpenUrl={(url) => {
              const id = activeTabId || tabs[0]?.id;
              if (id) {
                navigateTab(id, url);
                setView('browser');
              }
            }}
            onAddBookmark={(title, url, folder) =>
              setPersisted((prev) => ({
                ...prev,
                bookmarks: [
                  { id: crypto.randomUUID(), title, url, folder, createdAt: Date.now() },
                  ...prev.bookmarks,
                ],
              }))
            }
            onRemoveBookmark={(id) =>
              setPersisted((prev) => ({
                ...prev,
                bookmarks: prev.bookmarks.filter((b) => b.id !== id),
              }))
            }
            onClearHistory={() => setPersisted((prev) => ({ ...prev, history: [] }))}
            onRemoveHistoryItem={(id) =>
              setPersisted((prev) => ({
                ...prev,
                history: prev.history.filter((h) => h.id !== id),
              }))
            }
          />
        )}

        {view === 'settings' && (
          <SettingsView
            darkMode={persisted.darkMode}
            accent={persisted.accent}
            blockerCategories={persisted.blockerCategories}
            customBlockedDomains={persisted.customBlockedDomains}
            scripts={persisted.scripts}
            profiles={persisted.profiles}
            activeProfileId={persisted.activeProfileId}
            onToggleDarkMode={() => setPersisted((prev) => ({ ...prev, darkMode: !prev.darkMode }))}
            onSelectAccent={(accent) => setPersisted((prev) => ({ ...prev, accent }))}
            onToggleBlockerCategory={(id) =>
              setPersisted((prev) => ({
                ...prev,
                blockerCategories: prev.blockerCategories.map((c) =>
                  c.id === id ? { ...c, enabled: !c.enabled } : c
                ),
              }))
            }
            onAddBlockedDomain={(domain) =>
              setPersisted((prev) => ({
                ...prev,
                customBlockedDomains: prev.customBlockedDomains.includes(domain)
                  ? prev.customBlockedDomains
                  : [...prev.customBlockedDomains, domain],
              }))
            }
            onRemoveBlockedDomain={(domain) =>
              setPersisted((prev) => ({
                ...prev,
                customBlockedDomains: prev.customBlockedDomains.filter((d) => d !== domain),
              }))
            }
            onAddScript={(script) =>
              setPersisted((prev) => ({
                ...prev,
                scripts: [{ ...script, id: crypto.randomUUID() }, ...prev.scripts],
              }))
            }
            onToggleScript={(id) =>
              setPersisted((prev) => ({
                ...prev,
                scripts: prev.scripts.map((s) => (s.id === id ? { ...s, enabled: !s.enabled } : s)),
              }))
            }
            onRemoveScript={(id) =>
              setPersisted((prev) => ({
                ...prev,
                scripts: prev.scripts.filter((s) => s.id !== id),
              }))
            }
            onAddProfile={(name) =>
              setPersisted((prev) => {
                const colors = ['#4F46E5', '#0D9488', '#D97706', '#DC2626', '#7C3AED'];
                const next: BrowserProfile = {
                  id: crypto.randomUUID(),
                  name,
                  color: colors[prev.profiles.length % colors.length],
                };
                return { ...prev, profiles: [...prev.profiles, next], activeProfileId: next.id };
              })
            }
            onSelectProfile={(activeProfileId) => setPersisted((prev) => ({ ...prev, activeProfileId }))}
            onRemoveProfile={(id) =>
              setPersisted((prev) => {
                if (prev.profiles.length <= 1) return prev;
                const next = prev.profiles.filter((p) => p.id !== id);
                return {
                  ...prev,
                  profiles: next,
                  activeProfileId: prev.activeProfileId === id ? next[0].id : prev.activeProfileId,
                };
              })
            }
          />
        )}
      </main>

      {/* Add Download Modal */}
      {addDownloadOpen && (
        <div className="fixed inset-0 z-50 bg-black/45 flex items-center justify-center p-4">
          <form
            onSubmit={handleAddDownloadSubmit}
            className="w-full max-w-md rounded-xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-[#171922] p-6"
          >
            <div className="flex items-center justify-between mb-4">
              <h2 className="text-base font-semibold text-slate-900 dark:text-slate-100">
                Add Download
              </h2>
              <button
                type="button"
                onClick={() => setAddDownloadOpen(false)}
                className="p-1 rounded-lg text-slate-500 hover:bg-slate-100 dark:hover:bg-slate-800"
              >
                <X className="w-4 h-4" />
              </button>
            </div>
            <label className="block text-xs font-medium text-slate-600 dark:text-slate-400 mb-1.5">
              File URL
            </label>
            <input
              type="text"
              autoFocus
              value={downloadUrlInput}
              onChange={(e) => setDownloadUrlInput(e.target.value)}
              placeholder="https://example.com/archive.zip"
              className="w-full px-3 py-2.5 text-sm rounded-lg border border-slate-200 dark:border-slate-700 bg-slate-50 dark:bg-slate-900 text-slate-900 dark:text-slate-100"
            />
            <div className="mt-5 flex justify-end gap-2">
              <button
                type="button"
                onClick={() => setAddDownloadOpen(false)}
                className="px-4 py-2 text-xs font-medium rounded-lg border border-slate-200 dark:border-slate-700 text-slate-700 dark:text-slate-200"
              >
                Cancel
              </button>
              <button
                type="submit"
                className="px-4 py-2 text-xs font-semibold text-white rounded-lg"
                style={{ backgroundColor: 'var(--fg-primary)' }}
              >
                Start Download
              </button>
            </div>
          </form>
        </div>
      )}
    </div>
  );
}
