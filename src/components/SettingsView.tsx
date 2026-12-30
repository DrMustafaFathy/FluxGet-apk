import React, { useState } from 'react';
import { Moon, Palette, Plus, Settings, Sun, Trash2, Users } from 'lucide-react';
import {
  ACCENT_PALETTES,
  SURFACE_INTENSITY_OPTIONS,
  type SurfaceIntensity,
  type ThemeMode,
} from '../theme/palettes';
import type { BrowserProfile, BuiltInSearchEngineKey } from '../types';
import { SEARCH_ENGINES } from '../utils/browser';

interface SettingsViewProps {
  themeMode: ThemeMode;
  onChangeThemeMode: (mode: ThemeMode) => void;
  accentKey: string;
  onChangeAccentKey: (key: string) => void;
  surfaceIntensity: SurfaceIntensity;
  onChangeSurfaceIntensity: (intensity: SurfaceIntensity) => void;
  searchEngine: BuiltInSearchEngineKey;
  onChangeSearchEngine: (engine: BuiltInSearchEngineKey) => void;
  profiles: BrowserProfile[];
  activeProfileId: string;
  onSelectProfile: (id: string) => void;
  onCreateProfile: (name: string, color: string) => void;
  onDeleteProfile: (id: string) => void;
  onClearAllData: () => void;
}

const PROFILE_COLORS = ['#7053B5', '#1D6FBE', '#1E8C86', '#1E9C5E', '#B5527F', '#B5821E', '#C3123A'];

export function SettingsView({
  themeMode,
  onChangeThemeMode,
  accentKey,
  onChangeAccentKey,
  surfaceIntensity,
  onChangeSurfaceIntensity,
  searchEngine,
  onChangeSearchEngine,
  profiles,
  activeProfileId,
  onSelectProfile,
  onCreateProfile,
  onDeleteProfile,
  onClearAllData,
}: SettingsViewProps) {
  const [profileName, setProfileName] = useState('');
  const [profileColor, setProfileColor] = useState(PROFILE_COLORS[0]);
  const [confirmClear, setConfirmClear] = useState(false);

  const handleAddProfile = (e: React.FormEvent) => {
    e.preventDefault();
    if (!profileName.trim()) return;
    onCreateProfile(profileName.trim(), profileColor);
    setProfileName('');
  };

  return (
    <div className="h-full overflow-y-auto p-4 sm:p-6">
      <div className="mx-auto max-w-4xl space-y-6">
        <div className="flex items-center gap-2">
          <Settings size={20} style={{ color: 'var(--cb-primary)' }} />
          <h1 className="text-xl font-bold">Settings & Theme Studio</h1>
        </div>

        <section className="space-y-4 rounded-2xl cb-card p-5">
          <div className="flex items-center gap-2">
            <Palette size={16} style={{ color: 'var(--cb-primary)' }} />
            <h2 className="text-sm font-bold">Appearance</h2>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <button
              type="button"
              onClick={() => onChangeThemeMode('light')}
              className="inline-flex items-center gap-1.5 rounded-xl border px-3.5 py-2 text-xs font-medium"
              style={{
                borderColor: themeMode === 'light' ? 'var(--cb-primary)' : 'var(--cb-border)',
                backgroundColor: themeMode === 'light' ? 'var(--cb-primary-soft)' : 'transparent',
                color: themeMode === 'light' ? 'var(--cb-primary)' : 'var(--cb-text-muted)',
              }}
            >
              <Sun size={14} />
              Light Mode
            </button>
            <button
              type="button"
              onClick={() => onChangeThemeMode('dark')}
              className="inline-flex items-center gap-1.5 rounded-xl border px-3.5 py-2 text-xs font-medium"
              style={{
                borderColor: themeMode === 'dark' ? 'var(--cb-primary)' : 'var(--cb-border)',
                backgroundColor: themeMode === 'dark' ? 'var(--cb-primary-soft)' : 'transparent',
                color: themeMode === 'dark' ? 'var(--cb-primary)' : 'var(--cb-text-muted)',
              }}
            >
              <Moon size={14} />
              Dark Mode
            </button>
          </div>

          <div>
            <div className="mb-2 text-xs font-semibold cb-text-muted">Surface Intensity</div>
            <div className="flex flex-wrap gap-1.5">
              {SURFACE_INTENSITY_OPTIONS.map((opt) => {
                const active = opt.key === surfaceIntensity;
                return (
                  <button
                    key={opt.key}
                    type="button"
                    onClick={() => onChangeSurfaceIntensity(opt.key)}
                    className="rounded-xl border px-3 py-1.5 text-xs font-medium"
                    style={{
                      borderColor: active ? 'var(--cb-primary)' : 'var(--cb-border)',
                      backgroundColor: active ? 'var(--cb-primary-soft)' : 'transparent',
                      color: active ? 'var(--cb-primary)' : 'var(--cb-text-muted)',
                    }}
                  >
                    {opt.label}
                  </button>
                );
              })}
            </div>
          </div>

          <div>
            <div className="mb-2 text-xs font-semibold cb-text-muted">
              Accent Palette ({ACCENT_PALETTES.length})
            </div>
            <div className="grid grid-cols-3 gap-2 sm:grid-cols-6">
              {ACCENT_PALETTES.map((palette) => {
                const active = palette.key === accentKey;
                const swatch = themeMode === 'dark' ? palette.dark.primary : palette.light.primary;
                return (
                  <button
                    key={palette.key}
                    type="button"
                    onClick={() => onChangeAccentKey(palette.key)}
                    className="flex items-center gap-2 rounded-xl border px-2.5 py-2 text-left text-xs transition"
                    style={{
                      borderColor: active ? 'var(--cb-primary)' : 'var(--cb-border)',
                      backgroundColor: active ? 'var(--cb-primary-soft)' : 'transparent',
                    }}
                  >
                    <span
                      className="h-3.5 w-3.5 shrink-0 rounded-full"
                      style={{ backgroundColor: swatch }}
                    />
                    <span className="truncate font-medium">{palette.label}</span>
                  </button>
                );
              })}
            </div>
          </div>
        </section>

        <section className="space-y-3 rounded-2xl cb-card p-5">
          <h2 className="text-sm font-bold">Default Search Engine</h2>
          <div className="flex flex-wrap gap-2">
            {(Object.keys(SEARCH_ENGINES) as BuiltInSearchEngineKey[]).map((key) => {
              const active = searchEngine === key;
              return (
                <button
                  key={key}
                  type="button"
                  onClick={() => onChangeSearchEngine(key)}
                  className="rounded-xl border px-3.5 py-2 text-xs font-medium"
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
        </section>

        <section className="space-y-4 rounded-2xl cb-card p-5">
          <div className="flex items-center gap-2">
            <Users size={16} style={{ color: 'var(--cb-primary)' }} />
            <h2 className="text-sm font-bold">Profiles</h2>
          </div>

          <div className="space-y-2">
            {profiles.map((p) => {
              const active = p.id === activeProfileId;
              return (
                <div
                  key={p.id}
                  className="flex items-center justify-between rounded-xl border px-3 py-2.5"
                  style={{
                    borderColor: active ? 'var(--cb-primary)' : 'var(--cb-border)',
                    backgroundColor: active ? 'var(--cb-primary-soft)' : 'transparent',
                  }}
                >
                  <button
                    type="button"
                    onClick={() => onSelectProfile(p.id)}
                    className="flex flex-1 items-center gap-2 text-left text-xs font-semibold"
                  >
                    <span
                      className="h-3 w-3 rounded-full"
                      style={{ backgroundColor: p.color }}
                    />
                    <span>{p.name}</span>
                    {active && <span className="text-[11px] font-normal cb-text-muted">Active</span>}
                  </button>
                  {profiles.length > 1 && (
                    <button
                      type="button"
                      onClick={() => onDeleteProfile(p.id)}
                      className="rounded-lg p-1 cb-text-muted hover:text-red-500"
                      title="Delete profile"
                    >
                      <Trash2 size={14} />
                    </button>
                  )}
                </div>
              );
            })}
          </div>

          <form onSubmit={handleAddProfile} className="flex flex-wrap items-center gap-2">
            <input
              type="text"
              value={profileName}
              onChange={(e) => setProfileName(e.target.value)}
              placeholder="New profile name"
              className="min-w-[160px] flex-1 rounded-xl cb-input px-3 py-2 text-xs outline-none"
            />
            <div className="flex items-center gap-1">
              {PROFILE_COLORS.map((c) => (
                <button
                  key={c}
                  type="button"
                  onClick={() => setProfileColor(c)}
                  className="h-6 w-6 rounded-full border-2 transition"
                  style={{
                    backgroundColor: c,
                    borderColor: profileColor === c ? 'var(--cb-text)' : 'transparent',
                  }}
                  aria-label={`Select color ${c}`}
                />
              ))}
            </div>
            <button
              type="submit"
              className="inline-flex items-center gap-1 rounded-xl px-4 py-2 text-xs font-semibold cb-btn-primary"
            >
              <Plus size={14} />
              Create
            </button>
          </form>
        </section>

        <section className="flex flex-wrap items-center justify-between gap-3 rounded-2xl cb-card p-5">
          <div>
            <h2 className="text-sm font-bold">Reset Browser Data</h2>
            <p className="text-xs cb-text-muted">
              Clears history, downloads, bookmarks, custom rules, and resets defaults in localStorage.
            </p>
          </div>
          {confirmClear ? (
            <div className="flex items-center gap-2">
              <button
                type="button"
                onClick={() => setConfirmClear(false)}
                className="rounded-xl border cb-border px-3 py-1.5 text-xs font-medium cb-btn-ghost"
              >
                Cancel
              </button>
              <button
                type="button"
                onClick={() => {
                  onClearAllData();
                  setConfirmClear(false);
                }}
                className="rounded-xl px-3 py-1.5 text-xs font-semibold text-white"
                style={{ backgroundColor: 'var(--cb-danger)' }}
              >
                Confirm Reset
              </button>
            </div>
          ) : (
            <button
              type="button"
              onClick={() => setConfirmClear(true)}
              className="rounded-xl border cb-border px-3.5 py-2 text-xs font-medium cb-btn-ghost"
              style={{ color: 'var(--cb-danger)' }}
            >
              Clear All Data
            </button>
          )}
        </section>
      </div>
    </div>
  );
}
