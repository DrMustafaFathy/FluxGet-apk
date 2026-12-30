export type NavView = 'browser' | 'downloads' | 'grabber' | 'library' | 'settings';

export type SearchEngineKey = 'google' | 'duckduckgo' | 'brave' | 'ecosia';

export interface SearchEngineDef {
  key: SearchEngineKey;
  label: string;
  homeUrl: string;
  queryPrefix: string;
}

export const SEARCH_ENGINES: SearchEngineDef[] = [
  { key: 'google', label: 'Google', homeUrl: 'https://www.google.com', queryPrefix: 'https://www.google.com/search?q=' },
  { key: 'duckduckgo', label: 'DuckDuckGo', homeUrl: 'https://duckduckgo.com', queryPrefix: 'https://duckduckgo.com/?q=' },
  { key: 'brave', label: 'Brave', homeUrl: 'https://search.brave.com', queryPrefix: 'https://search.brave.com/search?q=' },
  { key: 'ecosia', label: 'Ecosia', homeUrl: 'https://www.ecosia.org', queryPrefix: 'https://www.ecosia.org/search?q=' },
];

export type BrowseMode = 'reader' | 'embed';

export interface BrowserTab {
  id: string;
  title: string;
  url: string;
  incognito: boolean;
  mode: BrowseMode;
  history: string[];
  historyIndex: number;
}

export type DownloadCategory = 'Videos' | 'Audio' | 'Images' | 'Documents' | 'Archives' | 'Apps' | 'Others';
export type DownloadStatus = 'active' | 'paused' | 'completed' | 'error';

export interface DownloadItem {
  id: string;
  filename: string;
  url: string;
  category: DownloadCategory;
  status: DownloadStatus;
  progress: number;
  totalBytes: number;
  downloadedBytes: number;
  speedBps: number;
  addedAt: number;
}

export interface GrabbedItem {
  url: string;
  filename: string;
  extension: string;
  category: string;
  sourcePage: string;
}

export interface ReaderArticle {
  url: string;
  title: string;
  siteName: string;
  byline: string;
  excerpt: string;
  wordCount: number;
  readingMinutes: number;
  blocks: Array<{ kind: 'heading' | 'paragraph' | 'quote'; text: string }>;
}

export interface QuickTile {
  id: string;
  title: string;
  url: string;
}

export interface BookmarkItem {
  id: string;
  title: string;
  url: string;
  folder: string;
  createdAt: number;
}

export interface HistoryEntry {
  id: string;
  title: string;
  url: string;
  visitedAt: number;
}

export interface UserScriptItem {
  id: string;
  name: string;
  version: string;
  match: string;
  enabled: boolean;
  code: string;
}

export interface BrowserProfile {
  id: string;
  name: string;
  color: string;
}

export interface BlockerCategoryState {
  id: string;
  label: string;
  description: string;
  enabled: boolean;
  sampleDomains: string[];
}

export type AccentKey =
  | 'default'
  | 'indigo'
  | 'teal'
  | 'azure'
  | 'emerald'
  | 'amber'
  | 'crimson'
  | 'slate'
  | 'violet'
  | 'coral'
  | 'forest'
  | 'cyan';
