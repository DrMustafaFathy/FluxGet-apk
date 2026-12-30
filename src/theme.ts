import type { AccentKey, BlockerCategoryState } from './types';

export interface PaletteDef {
  key: AccentKey;
  label: string;
  lightPrimary: string;
  lightBg: string;
  lightSurface: string;
  lightBar: string;
  darkPrimary: string;
  darkBg: string;
  darkSurface: string;
  darkBar: string;
}

// Derived directly from android_repo/app/src/main/java/com/fluxget/manager/ui/theme/AccentPalettes.kt
export const FLUXGET_PALETTES: PaletteDef[] = [
  { key: 'default', label: 'Indigo Default', lightPrimary: '#4F46E5', lightBg: '#F4F5F9', lightSurface: '#FFFFFF', lightBar: '#E9EBF2', darkPrimary: '#6366F1', darkBg: '#0E0F14', darkSurface: '#171922', darkBar: '#222533' },
  { key: 'indigo', label: 'Indigo', lightPrimary: '#5361B5', lightBg: '#EEF0FF', lightSurface: '#FFFFFF', lightBar: '#D7DCF5', darkPrimary: '#7E8FDB', darkBg: '#101018', darkSurface: '#181A27', darkBar: '#292E52' },
  { key: 'azure', label: 'Azure', lightPrimary: '#1D6FBE', lightBg: '#EAF3FC', lightSurface: '#FFFFFF', lightBar: '#C6DEF5', darkPrimary: '#5AA8F0', darkBg: '#0B1520', darkSurface: '#12212F', darkBar: '#1A2D3E' },
  { key: 'cyan', label: 'Cyan', lightPrimary: '#1D82AC', lightBg: '#E8F9FF', lightSurface: '#FFFFFF', lightBar: '#CCE9F5', darkPrimary: '#6FCFEF', darkBg: '#0E1E24', darkSurface: '#162E36', darkBar: '#1D3C46' },
  { key: 'teal', label: 'Teal', lightPrimary: '#1E8C86', lightBg: '#EAFBF9', lightSurface: '#FFFFFF', lightBar: '#D0EDE9', darkPrimary: '#5EC6C0', darkBg: '#0F1F1E', darkSurface: '#16302E', darkBar: '#1D3E3B' },
  { key: 'emerald', label: 'Emerald', lightPrimary: '#138A5E', lightBg: '#E5FBF1', lightSurface: '#FFFFFF', lightBar: '#BFEBD3', darkPrimary: '#3FCA8B', darkBg: '#0C1F17', darkSurface: '#132E22', darkBar: '#1A3D2C' },
  { key: 'forest', label: 'Forest', lightPrimary: '#3D6E4A', lightBg: '#EAF3EC', lightSurface: '#FFFFFF', lightBar: '#CCE0D2', darkPrimary: '#6FA37E', darkBg: '#121B15', darkSurface: '#1B2A1F', darkBar: '#233829' },
  { key: 'amber', label: 'Amber', lightPrimary: '#B5821E', lightBg: '#FFF6E6', lightSurface: '#FFFFFF', lightBar: '#F5E3BE', darkPrimary: '#E0AC5E', darkBg: '#161210', darkSurface: '#231D14', darkBar: '#46371D' },
  { key: 'coral', label: 'Coral', lightPrimary: '#B5501E', lightBg: '#FFF1EA', lightSurface: '#FFFFFF', lightBar: '#F5D6C6', darkPrimary: '#E08A6F', darkBg: '#161110', darkSurface: '#231A15', darkBar: '#46291D' },
  { key: 'crimson', label: 'Crimson', lightPrimary: '#B01E30', lightBg: '#FFEBEC', lightSurface: '#FFFFFF', lightBar: '#F5CCCE', darkPrimary: '#DB6F7E', darkBg: '#170D0C', darkSurface: '#231313', darkBar: '#461D1D' },
  { key: 'violet', label: 'Violet', lightPrimary: '#7A3FC4', lightBg: '#F7EFFC', lightSurface: '#FFFFFF', lightBar: '#E2CDF2', darkPrimary: '#A87BE0', darkBg: '#120D17', darkSurface: '#1B1521', darkBar: '#2E1E3D' },
  { key: 'slate', label: 'Slate', lightPrimary: '#5C6875', lightBg: '#F2F3F5', lightSurface: '#FFFFFF', lightBar: '#DCDFE3', darkPrimary: '#9AA5B1', darkBg: '#121315', darkSurface: '#1A1C1F', darkBar: '#2A2E33' },
];

export const DEFAULT_BLOCKER_CATEGORIES: BlockerCategoryState[] = [
  { id: 'gambling', label: 'Gambling', description: 'Blocks betting and casino domains', enabled: false, sampleDomains: ['bet365.com', 'draftkings.com', 'pokerstars.com'] },
  { id: 'malware', label: 'Malware & Threat Intel', description: 'Blocks known phishing and malware hosts', enabled: true, sampleDomains: ['malware-test.invalid', 'phishing-demo.invalid'] },
  { id: 'piracy', label: 'Anti-Piracy', description: 'Blocks unlicensed mirror sites', enabled: false, sampleDomains: ['piracy-example.invalid'] },
  { id: 'porn', label: 'Adult Content', description: 'Blocks NSFW domains', enabled: false, sampleDomains: ['nsfw-example.invalid'] },
  { id: 'scam', label: 'Scam & Fake Shops', description: 'Blocks fraudulent storefronts', enabled: true, sampleDomains: ['scam-demo.invalid'] },
  { id: 'social', label: 'Social Media', description: 'Blocks major social feeds for focus', enabled: false, sampleDomains: ['tiktok.com', 'instagram.com', 'facebook.com'] },
];

export function formatBytes(bytes: number): string {
  if (!Number.isFinite(bytes) || bytes <= 0) return '0 B';
  const units = ['B', 'KB', 'MB', 'GB', 'TB'];
  const exp = Math.min(units.length - 1, Math.floor(Math.log(bytes) / Math.log(1024)));
  const val = bytes / Math.pow(1024, exp);
  return `${val >= 100 || exp === 0 ? val.toFixed(0) : val.toFixed(1)} ${units[exp]}`;
}

export function inferCategoryFromUrl(url: string): 'Videos' | 'Audio' | 'Images' | 'Documents' | 'Archives' | 'Apps' | 'Others' {
  const clean = url.split('?')[0].split('#')[0].toLowerCase();
  const ext = clean.includes('.') ? clean.slice(clean.lastIndexOf('.') + 1) : '';
  if (['mp4', 'webm', 'mkv', 'mov', 'avi', 'm3u8', 'mpd', 'm4v'].includes(ext)) return 'Videos';
  if (['mp3', 'wav', 'flac', 'aac', 'ogg', 'm4a', 'opus'].includes(ext)) return 'Audio';
  if (['jpg', 'jpeg', 'png', 'webp', 'gif', 'svg', 'avif'].includes(ext)) return 'Images';
  if (['pdf', 'doc', 'docx', 'xls', 'xlsx', 'ppt', 'pptx', 'txt', 'md', 'csv', 'epub'].includes(ext)) return 'Documents';
  if (['zip', 'rar', '7z', 'tar', 'gz', 'bz2'].includes(ext)) return 'Archives';
  if (['apk', 'exe', 'msi', 'dmg', 'deb', 'appimage', 'iso'].includes(ext)) return 'Apps';
  return 'Others';
}

export function extractFilename(url: string): string {
  try {
    const parsed = new URL(url);
    const last = parsed.pathname.split('/').filter(Boolean).pop();
    if (last) return decodeURIComponent(last);
    return `${parsed.hostname}.html`;
  } catch {
    return 'download';
  }
}

export function getHost(url: string): string {
  try {
    return new URL(url).hostname.replace(/^www\./, '').toLowerCase();
  } catch {
    return '';
  }
}
