export type AppView =
  | 'browser'
  | 'grabber'
  | 'downloads'
  | 'bookmarks'
  | 'history'
  | 'blocker'
  | 'scripts'
  | 'settings';

export type BuiltInSearchEngineKey = 'duckduckgo' | 'brave' | 'ecosia' | 'google';

export type TabRenderMode = 'reader' | 'embed';

export type DownloadCategory =
  | 'Videos'
  | 'Images'
  | 'Audio'
  | 'Documents'
  | 'Archives'
  | 'Apps'
  | 'Others';

export type DownloadStatus = 'QUEUED' | 'DOWNLOADING' | 'PAUSED' | 'COMPLETE' | 'FAILED';

export type GrabberFileType =
  | 'video'
  | 'subtitle'
  | 'audio'
  | 'image'
  | 'document'
  | 'compressed'
  | 'program'
  | 'torrent'
  | 'other';

export type BlockerCategoryId =
  | 'gambling'
  | 'malware'
  | 'piracy'
  | 'porn'
  | 'scam'
  | 'social';

export interface BrowserProfile {
  id: string;
  name: string;
  color: string;
}

export interface BrowserTab {
  id: string;
  title: string;
  url: string;
  isIncognito: boolean;
  isPinned: boolean;
  profileId: string;
  history: string[];
  historyIndex: number;
  renderMode: TabRenderMode;
  lastActiveAt: number;
}

export interface HomeSiteTile {
  id: string;
  title: string;
  url: string;
}

export interface BookmarkFolder {
  id: string;
  name: string;
}

export interface BookmarkItem {
  id: string;
  title: string;
  url: string;
  addedAt: number;
  folderId: string | null;
}

export interface HistoryItem {
  id: string;
  url: string;
  title: string;
  visitedAt: number;
  profileId: string;
}

export interface DownloadItem {
  id: string;
  filename: string;
  url: string;
  category: DownloadCategory;
  status: DownloadStatus;
  sizeBytes: number | null;
  progress: number;
  createdAt: number;
  sourcePage?: string;
}

export interface GrabbedFile {
  url: string;
  filename: string;
  extension: string;
  type: GrabberFileType;
  sourcePage: string;
  sizeBytes: number | null;
}

export interface WebsiteBlockerCategory {
  id: BlockerCategoryId;
  label: string;
  description: string;
  isEnabled: boolean;
  sampleDomains: string[];
}

export interface BlockedUrlInfo {
  blocked: boolean;
  reason: string;
  domain: string;
}

export interface UserScriptItem {
  id: string;
  name: string;
  version: string;
  description: string;
  matches: string[];
  grants: string[];
  code: string;
  enabled: boolean;
  updatedAt: number;
}
