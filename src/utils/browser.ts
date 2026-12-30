import type {
  BlockedUrlInfo,
  BuiltInSearchEngineKey,
  DownloadCategory,
  WebsiteBlockerCategory,
} from '../types';

export const SEARCH_ENGINES: Record<
  BuiltInSearchEngineKey,
  { label: string; template: string; home: string }
> = {
  duckduckgo: {
    label: 'DuckDuckGo',
    template: 'https://duckduckgo.com/?q={q}',
    home: 'https://duckduckgo.com',
  },
  brave: {
    label: 'Brave Search',
    template: 'https://search.brave.com/search?q={q}',
    home: 'https://search.brave.com',
  },
  ecosia: {
    label: 'Ecosia',
    template: 'https://www.ecosia.org/search?q={q}',
    home: 'https://www.ecosia.org',
  },
  google: {
    label: 'Google',
    template: 'https://www.google.com/search?q={q}',
    home: 'https://www.google.com',
  },
};

export function createId(): string {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return crypto.randomUUID();
  }
  return `id-${Date.now()}-${Math.random().toString(36).slice(2, 9)}`;
}

export function resolveNavigationInput(
  rawInput: string,
  searchEngine: BuiltInSearchEngineKey,
): string {
  const trimmed = rawInput.trim();
  if (!trimmed) return '';

  if (/^https?:\/\//i.test(trimmed)) {
    return trimmed;
  }

  const looksLikeHost =
    !trimmed.includes(' ') &&
    (trimmed.includes('.') || trimmed.startsWith('localhost'));

  if (looksLikeHost) {
    return `https://${trimmed}`;
  }

  const template = SEARCH_ENGINES[searchEngine]?.template ?? SEARCH_ENGINES.duckduckgo.template;
  return template.replace('{q}', encodeURIComponent(trimmed));
}

export function getDisplayHost(rawUrl: string): string {
  try {
    return new URL(rawUrl).hostname.replace(/^www\./i, '');
  } catch {
    return rawUrl;
  }
}

export function getFilenameFromUrl(rawUrl: string): string {
  try {
    const u = new URL(rawUrl);
    const seg = decodeURIComponent(u.pathname.split('/').pop() || '').trim();
    return seg || u.hostname;
  } catch {
    return 'download';
  }
}

export function classifyDownloadCategory(rawUrl: string): DownloadCategory {
  const ext = (getFilenameFromUrl(rawUrl).split('.').pop() || '').toLowerCase();
  if (['mp4', 'mkv', 'webm', 'avi', 'mov', 'wmv', 'flv', 'm4v', 'ts', 'm3u8'].includes(ext)) {
    return 'Videos';
  }
  if (['jpg', 'jpeg', 'png', 'gif', 'webp', 'svg', 'bmp', 'avif', 'ico'].includes(ext)) {
    return 'Images';
  }
  if (['mp3', 'm4a', 'aac', 'wav', 'flac', 'ogg', 'opus', 'wma'].includes(ext)) {
    return 'Audio';
  }
  if (['pdf', 'doc', 'docx', 'xls', 'xlsx', 'ppt', 'pptx', 'txt', 'md', 'epub', 'csv'].includes(ext)) {
    return 'Documents';
  }
  if (['zip', 'rar', '7z', 'tar', 'gz', 'bz2', 'xz', 'iso', 'tgz'].includes(ext)) {
    return 'Archives';
  }
  if (['apk', 'apks', 'xapk', 'exe', 'msi', 'dmg', 'deb', 'rpm', 'appimage'].includes(ext)) {
    return 'Apps';
  }
  return 'Others';
}

function normalizeDomain(input: string): string {
  const cleaned = input.trim().toLowerCase().replace(/^https?:\/\//, '');
  return cleaned.split('/')[0].replace(/^www\./, '');
}

function hostMatchesRule(host: string, rule: string): boolean {
  const normalizedHost = host.toLowerCase().replace(/^www\./, '');
  const normalizedRule = normalizeDomain(rule);
  if (!normalizedRule) return false;
  return normalizedHost === normalizedRule || normalizedHost.endsWith(`.${normalizedRule}`);
}

export function checkBlockedUrl(
  rawUrl: string,
  categories: WebsiteBlockerCategory[],
  customBlockedDomains: string[],
): BlockedUrlInfo {
  const domain = getDisplayHost(rawUrl).toLowerCase();
  if (!domain) return { blocked: false, reason: '', domain: '' };

  for (const custom of customBlockedDomains) {
    if (hostMatchesRule(domain, custom)) {
      return { blocked: true, reason: `Custom block rule (${custom})`, domain };
    }
  }

  for (const cat of categories) {
    if (!cat.isEnabled) continue;
    for (const sample of cat.sampleDomains) {
      if (hostMatchesRule(domain, sample)) {
        return { blocked: true, reason: `Blocked by ${cat.label}`, domain };
      }
    }
  }

  return { blocked: false, reason: '', domain };
}

export function formatBytes(bytes: number | null): string {
  if (bytes == null || bytes < 0) return 'Unknown size';
  if (bytes < 1024) return `${bytes} B`;
  const units = ['KB', 'MB', 'GB', 'TB'];
  let val = bytes / 1024;
  let i = 0;
  while (val >= 1024 && i < units.length - 1) {
    val /= 1024;
    i++;
  }
  return `${val.toFixed(val >= 10 ? 0 : 1)} ${units[i]}`;
}

export function formatRelativeTime(timestamp: number): string {
  const diff = Math.max(0, Date.now() - timestamp);
  const mins = Math.floor(diff / 60000);
  if (mins < 1) return 'Just now';
  if (mins < 60) return `${mins}m ago`;
  const hrs = Math.floor(mins / 60);
  if (hrs < 24) return `${hrs}h ago`;
  const days = Math.floor(hrs / 24);
  if (days < 30) return `${days}d ago`;
  return new Date(timestamp).toLocaleDateString();
}

export function parseUserScriptMeta(code: string): {
  name: string;
  version: string;
  description: string;
  matches: string[];
  grants: string[];
} {
  const getOne = (tag: string, fallback: string) => {
    const m = code.match(new RegExp(`@${tag}\\s+([^\\r\\n]+)`, 'i'));
    return m ? m[1].trim() : fallback;
  };
  const getAll = (tag: string) => {
    const out: string[] = [];
    const re = new RegExp(`@${tag}\\s+([^\\r\\n]+)`, 'gi');
    let m: RegExpExecArray | null;
    while ((m = re.exec(code)) !== null) {
      out.push(m[1].trim());
    }
    return out;
  };
  const matches = getAll('match');
  const grants = getAll('grant');
  return {
    name: getOne('name', 'Untitled Script'),
    version: getOne('version', '1.0.0'),
    description: getOne('description', ''),
    matches: matches.length ? matches : ['*://*/*'],
    grants: grants.length ? grants : ['none'],
  };
}
