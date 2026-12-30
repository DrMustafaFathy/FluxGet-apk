import type {
  BookmarkFolder,
  BookmarkItem,
  BrowserProfile,
  HomeSiteTile,
  UserScriptItem,
  WebsiteBlockerCategory,
} from '../types';

export const DEFAULT_PROFILES: BrowserProfile[] = [
  { id: 'default', name: 'Personal', color: '#7053B5' },
  { id: 'work', name: 'Work', color: '#1D6FBE' },
];

export const DEFAULT_HOME_TILES: HomeSiteTile[] = [
  { id: 'tile-wiki', title: 'Wikipedia', url: 'https://en.wikipedia.org' },
  { id: 'tile-gh', title: 'GitHub', url: 'https://github.com' },
  { id: 'tile-mdn', title: 'MDN Docs', url: 'https://developer.mozilla.org' },
  { id: 'tile-hn', title: 'Hacker News', url: 'https://news.ycombinator.com' },
  { id: 'tile-archive', title: 'Internet Archive', url: 'https://archive.org' },
  { id: 'tile-ddg', title: 'DuckDuckGo', url: 'https://duckduckgo.com' },
];

export const DEFAULT_BOOKMARK_FOLDERS: BookmarkFolder[] = [
  { id: 'folder-dev', name: 'Developer' },
  { id: 'folder-reading', name: 'Reading' },
];

export const DEFAULT_BOOKMARKS: BookmarkItem[] = [
  {
    id: 'bm-1',
    title: 'MDN Web Docs',
    url: 'https://developer.mozilla.org',
    addedAt: Date.now() - 86400000 * 5,
    folderId: 'folder-dev',
  },
  {
    id: 'bm-2',
    title: 'GitHub',
    url: 'https://github.com',
    addedAt: Date.now() - 86400000 * 3,
    folderId: 'folder-dev',
  },
  {
    id: 'bm-3',
    title: 'Wikipedia',
    url: 'https://en.wikipedia.org',
    addedAt: Date.now() - 86400000 * 2,
    folderId: 'folder-reading',
  },
  {
    id: 'bm-4',
    title: 'Internet Archive',
    url: 'https://archive.org',
    addedAt: Date.now() - 86400000,
    folderId: 'folder-reading',
  },
];

export const DEFAULT_BLOCKER_CATEGORIES: WebsiteBlockerCategory[] = [
  {
    id: 'malware',
    label: 'Malware & Phishing',
    description: 'Blocks known malicious hosts, drive-by downloads, and phishing domains.',
    isEnabled: true,
    sampleDomains: ['malware-test.example', 'phishing-check.example', 'badssl-drop.example'],
  },
  {
    id: 'scam',
    label: 'Scams & Fraud',
    description: 'Filters fake giveaways, crypto drainers, and deceptive support portals.',
    isEnabled: true,
    sampleDomains: ['free-giveaway-scam.example', 'fake-support.example'],
  },
  {
    id: 'gambling',
    label: 'Gambling',
    description: 'Restricts online betting, casino, and lottery sites.',
    isEnabled: false,
    sampleDomains: ['bet365.com', 'draftkings.com', 'pokerstars.com'],
  },
  {
    id: 'piracy',
    label: 'Piracy',
    description: 'Blocks unlicensed streaming and warez distribution mirrors.',
    isEnabled: false,
    sampleDomains: ['pirate-mirror.example', 'warez-index.example'],
  },
  {
    id: 'porn',
    label: 'Adult Content',
    description: 'Blocks explicit adult media domains for safer browsing.',
    isEnabled: false,
    sampleDomains: ['adult-site.example'],
  },
  {
    id: 'social',
    label: 'Social Media',
    description: 'Reduces distractions by blocking major social feeds.',
    isEnabled: false,
    sampleDomains: ['facebook.com', 'instagram.com', 'tiktok.com', 'x.com'],
  },
];

export const DEFAULT_USER_SCRIPTS: UserScriptItem[] = [
  {
    id: 'us-dark-reader',
    name: 'Soft Reading Contrast',
    version: '1.0.0',
    description: 'Applies gentle typography spacing and line-height adjustments in Reader View.',
    matches: ['https://*/*'],
    grants: ['none'],
    enabled: true,
    updatedAt: Date.now() - 86400000 * 4,
    code: `// ==UserScript==
// @name         Soft Reading Contrast
// @version      1.0.0
// @description  Applies gentle typography spacing and line-height adjustments.
// @match        https://*/*
// @grant        none
// ==/UserScript==

document.documentElement.style.setProperty('line-height', '1.65');
`,
  },
  {
    id: 'us-strip-utm',
    name: 'Strip Tracking Params',
    version: '1.1.0',
    description: 'Removes common utm_* query parameters from outbound links.',
    matches: ['*://*/*'],
    grants: ['none'],
    enabled: true,
    updatedAt: Date.now() - 86400000 * 2,
    code: `// ==UserScript==
// @name         Strip Tracking Params
// @version      1.1.0
// @description  Removes common utm_* query parameters from outbound links.
// @match        *://*/*
// @grant        none
// ==/UserScript==

const params = ['utm_source', 'utm_medium', 'utm_campaign', 'fbclid'];
params.forEach((p) => console.debug('Filtering', p));
`,
  },
];
