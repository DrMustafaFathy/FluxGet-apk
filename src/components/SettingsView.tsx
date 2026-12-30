import { FormEvent, useState } from 'react';
import { Moon, Plus, Shield, Sun, Trash2, Users } from 'lucide-react';
import type {
  AccentKey,
  BlockerCategoryState,
  BrowserProfile,
  UserScriptItem,
} from '../types';
import { FLUXGET_PALETTES } from '../theme';

interface SettingsViewProps {
  darkMode: boolean;
  accent: AccentKey;
  blockerCategories: BlockerCategoryState[];
  customBlockedDomains: string[];
  scripts: UserScriptItem[];
  profiles: BrowserProfile[];
  activeProfileId: string;
  onToggleDarkMode: () => void;
  onSelectAccent: (key: AccentKey) => void;
  onToggleBlockerCategory: (id: string) => void;
  onAddBlockedDomain: (domain: string) => void;
  onRemoveBlockedDomain: (domain: string) => void;
  onAddScript: (script: Omit<UserScriptItem, 'id'>) => void;
  onToggleScript: (id: string) => void;
  onRemoveScript: (id: string) => void;
  onAddProfile: (name: string) => void;
  onSelectProfile: (id: string) => void;
  onRemoveProfile: (id: string) => void;
}

function parseScriptHeader(code: string) {
  const name = code.match(/@name\s+(.+)/)?.[1]?.trim() || 'Untitled Script';
  const version = code.match(/@version\s+(.+)/)?.[1]?.trim() || '1.0';
  const match = code.match(/@match\s+(.+)/)?.[1]?.trim() || '*://*/*';
  return { name, version, match };
}

export function SettingsView({
  darkMode,
  accent,
  blockerCategories,
  customBlockedDomains,
  scripts,
  profiles,
  activeProfileId,
  onToggleDarkMode,
  onSelectAccent,
  onToggleBlockerCategory,
  onAddBlockedDomain,
  onRemoveBlockedDomain,
  onAddScript,
  onToggleScript,
  onRemoveScript,
  onAddProfile,
  onSelectProfile,
  onRemoveProfile,
}: SettingsViewProps) {
  const [domainInput, setDomainInput] = useState('');
  const [profileName, setProfileName] = useState('');
  const [scriptCode, setScriptCode] = useState(
    `// ==UserScript==\n// @name Clean Page\n// @version 1.0\n// @match *://*/*\n// ==/UserScript==\n\nconsole.log('FluxGet user script loaded');`
  );

  const handleAddDomain = (e: FormEvent) => {
    e.preventDefault();
    const cleaned = domainInput.trim().toLowerCase().replace(/^https?:\/\//, '').replace(/^www\./, '').split('/')[0];
    if (!cleaned) return;
    onAddBlockedDomain(cleaned);
    setDomainInput('');
  };

  const handleSaveScript = (e: FormEvent) => {
    e.preventDefault();
    if (!scriptCode.trim()) return;
    const meta = parseScriptHeader(scriptCode);
    onAddScript({ ...meta, enabled: true, code: scriptCode });
  };

  const handleCreateProfile = (e: FormEvent) => {
    e.preventDefault();
    if (!profileName.trim()) return;
    onAddProfile(profileName.trim());
    setProfileName('');
  };

  return (
    <div className="max-w-5xl mx-auto px-6 py-8 space-y-8">
      <div>
        <h1 className="text-2xl font-bold tracking-tight text-slate-900 dark:text-slate-100">
          Settings
        </h1>
        <p className="mt-1 text-sm text-slate-500 dark:text-slate-400">
          Appearance palettes, Website Blocker rules, user scripts, and browser profiles.
        </p>
      </div>

      {/* Appearance */}
      <section className="rounded-xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-[#171922] p-6">
        <div className="flex items-center justify-between gap-4 mb-5">
          <div>
            <h2 className="text-base font-semibold text-slate-900 dark:text-slate-100">
              Appearance
            </h2>
            <p className="text-xs text-slate-500 dark:text-slate-400 mt-0.5">
              Color themes synced from FluxGet Android AccentPalettes.
            </p>
          </div>
          <button
            type="button"
            onClick={onToggleDarkMode}
            className="flex items-center gap-2 px-3.5 py-2 text-xs font-medium rounded-lg border border-slate-200 dark:border-slate-700 text-slate-700 dark:text-slate-200 hover:bg-slate-100 dark:hover:bg-slate-800"
          >
            {darkMode ? <Sun className="w-4 h-4" /> : <Moon className="w-4 h-4" />}
            {darkMode ? 'Light mode' : 'Dark mode'}
          </button>
        </div>

        <div className="grid grid-cols-2 sm:grid-cols-3 md:grid-cols-4 gap-2.5">
          {FLUXGET_PALETTES.map((p) => {
            const swatch = darkMode ? p.darkPrimary : p.lightPrimary;
            const active = accent === p.key;
            return (
              <button
                key={p.key}
                type="button"
                onClick={() => onSelectAccent(p.key)}
                className={`flex items-center gap-2.5 px-3 py-2.5 rounded-lg border text-left transition-colors ${
                  active
                    ? 'border-slate-900 dark:border-slate-100 bg-slate-50 dark:bg-slate-800'
                    : 'border-slate-200 dark:border-slate-800 hover:border-slate-300 dark:hover:border-slate-700'
                }`}
              >
                <span
                  className="w-4 h-4 rounded-full shrink-0"
                  style={{ backgroundColor: swatch }}
                />
                <span className="text-xs font-medium text-slate-800 dark:text-slate-200 truncate">
                  {p.label}
                </span>
              </button>
            );
          })}
        </div>
      </section>

      {/* Website Blocker */}
      <section className="rounded-xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-[#171922] p-6">
        <div className="flex items-center gap-2 mb-1">
          <Shield className="w-4 h-4" style={{ color: 'var(--fg-primary)' }} />
          <h2 className="text-base font-semibold text-slate-900 dark:text-slate-100">
            Website Blocker
          </h2>
        </div>
        <p className="text-xs text-slate-500 dark:text-slate-400 mb-5">
          Category filter lists enforced on browser navigation.
        </p>

        <div className="grid grid-cols-1 md:grid-cols-2 gap-3 mb-6">
          {blockerCategories.map((cat) => (
            <label
              key={cat.id}
              className="flex items-start justify-between gap-3 p-3.5 rounded-lg border border-slate-200 dark:border-slate-800 cursor-pointer"
            >
              <div>
                <div className="text-sm font-medium text-slate-900 dark:text-slate-100">
                  {cat.label}
                </div>
                <div className="text-xs text-slate-500 dark:text-slate-400 mt-0.5">
                  {cat.description}
                </div>
              </div>
              <input
                type="checkbox"
                checked={cat.enabled}
                onChange={() => onToggleBlockerCategory(cat.id)}
                className="mt-1 h-4 w-4 accent-indigo-600"
              />
            </label>
          ))}
        </div>

        <form onSubmit={handleAddDomain} className="flex gap-2 mb-3">
          <input
            type="text"
            value={domainInput}
            onChange={(e) => setDomainInput(e.target.value)}
            placeholder="Block domain (e.g. ads.example.com)"
            className="flex-1 px-3 py-2 text-xs rounded-lg border border-slate-200 dark:border-slate-700 bg-slate-50 dark:bg-slate-900 text-slate-900 dark:text-slate-100"
          />
          <button
            type="submit"
            className="px-3.5 py-2 text-xs font-semibold text-white rounded-lg whitespace-nowrap"
            style={{ backgroundColor: 'var(--fg-primary)' }}
          >
            Add rule
          </button>
        </form>

        {customBlockedDomains.length > 0 && (
          <div className="divide-y divide-slate-200 dark:divide-slate-800 rounded-lg border border-slate-200 dark:border-slate-800">
            {customBlockedDomains.map((domain) => (
              <div key={domain} className="px-3.5 py-2 flex items-center justify-between text-xs">
                <span className="font-mono text-slate-800 dark:text-slate-200">{domain}</span>
                <button
                  type="button"
                  onClick={() => onRemoveBlockedDomain(domain)}
                  className="text-slate-400 hover:text-rose-600 p-1"
                  aria-label={`Remove ${domain}`}
                >
                  <Trash2 className="w-3.5 h-3.5" />
                </button>
              </div>
            ))}
          </div>
        )}
      </section>

      {/* Profiles */}
      <section className="rounded-xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-[#171922] p-6">
        <div className="flex items-center gap-2 mb-1">
          <Users className="w-4 h-4" style={{ color: 'var(--fg-primary)' }} />
          <h2 className="text-base font-semibold text-slate-900 dark:text-slate-100">
            Profiles
          </h2>
        </div>
        <p className="text-xs text-slate-500 dark:text-slate-400 mb-4">
          Switch between separate browsing contexts.
        </p>

        <div className="flex flex-wrap gap-2 mb-4">
          {profiles.map((p) => (
            <div
              key={p.id}
              className={`flex items-center gap-2 px-3 py-2 rounded-lg border text-xs font-medium ${
                p.id === activeProfileId
                  ? 'border-slate-900 dark:border-slate-100 bg-slate-50 dark:bg-slate-800'
                  : 'border-slate-200 dark:border-slate-700'
              }`}
            >
              <button type="button" onClick={() => onSelectProfile(p.id)} className="flex items-center gap-2">
                <span className="w-2.5 h-2.5 rounded-full" style={{ backgroundColor: p.color }} />
                <span>{p.name}</span>
              </button>
              {profiles.length > 1 && (
                <button
                  type="button"
                  onClick={() => onRemoveProfile(p.id)}
                  className="text-slate-400 hover:text-rose-600 ml-1"
                  aria-label={`Delete ${p.name}`}
                >
                  <Trash2 className="w-3 h-3" />
                </button>
              )}
            </div>
          ))}
        </div>

        <form onSubmit={handleCreateProfile} className="flex gap-2">
          <input
            type="text"
            value={profileName}
            onChange={(e) => setProfileName(e.target.value)}
            placeholder="New profile name"
            className="flex-1 max-w-xs px-3 py-2 text-xs rounded-lg border border-slate-200 dark:border-slate-700 bg-slate-50 dark:bg-slate-900 text-slate-900 dark:text-slate-100"
          />
          <button
            type="submit"
            className="flex items-center gap-1 px-3.5 py-2 text-xs font-semibold text-white rounded-lg"
            style={{ backgroundColor: 'var(--fg-primary)' }}
          >
            <Plus className="w-3.5 h-3.5" />
            Create
          </button>
        </form>
      </section>

      {/* User Scripts */}
      <section className="rounded-xl border border-slate-200 dark:border-slate-800 bg-white dark:bg-[#171922] p-6">
        <h2 className="text-base font-semibold text-slate-900 dark:text-slate-100">
          User Scripts
        </h2>
        <p className="text-xs text-slate-500 dark:text-slate-400 mt-0.5 mb-4">
          Store Tampermonkey-style metadata scripts (`@name`, `@version`, `@match`).
        </p>

        <form onSubmit={handleSaveScript} className="space-y-3 mb-5">
          <textarea
            value={scriptCode}
            onChange={(e) => setScriptCode(e.target.value)}
            rows={5}
            className="w-full p-3 text-xs font-mono rounded-lg border border-slate-200 dark:border-slate-700 bg-slate-50 dark:bg-slate-900 text-slate-900 dark:text-slate-100"
          />
          <button
            type="submit"
            className="px-4 py-2 text-xs font-semibold text-white rounded-lg"
            style={{ backgroundColor: 'var(--fg-primary)' }}
          >
            Save script
          </button>
        </form>

        {scripts.length > 0 && (
          <div className="divide-y divide-slate-200 dark:divide-slate-800 rounded-lg border border-slate-200 dark:border-slate-800">
            {scripts.map((s) => (
              <div key={s.id} className="px-4 py-3 flex items-center justify-between gap-3">
                <div className="min-w-0">
                  <div className="text-sm font-medium text-slate-900 dark:text-slate-100">
                    {s.name}
                  </div>
                  <div className="text-xs text-slate-500 dark:text-slate-400 font-mono truncate">
                    v{s.version} · {s.match}
                  </div>
                </div>
                <div className="flex items-center gap-3 shrink-0">
                  <input
                    type="checkbox"
                    checked={s.enabled}
                    onChange={() => onToggleScript(s.id)}
                    aria-label={`Toggle ${s.name}`}
                    className="h-4 w-4 accent-indigo-600"
                  />
                  <button
                    type="button"
                    onClick={() => onRemoveScript(s.id)}
                    className="text-slate-400 hover:text-rose-600 p-1"
                    aria-label={`Remove ${s.name}`}
                  >
                    <Trash2 className="w-4 h-4" />
                  </button>
                </div>
              </div>
            ))}
          </div>
        )}
      </section>
    </div>
  );
}
