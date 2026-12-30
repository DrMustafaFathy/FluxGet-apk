import React, { useState } from 'react';
import { Plus, Shield, ShieldCheck, Trash2 } from 'lucide-react';
import type { BlockerCategoryId, WebsiteBlockerCategory } from '../types';

interface BlockerViewProps {
  quiverGuardEnabled: boolean;
  onToggleQuiverGuard: () => void;
  categories: WebsiteBlockerCategory[];
  onToggleCategory: (id: BlockerCategoryId) => void;
  customBlockedDomains: string[];
  onAddCustomDomain: (domain: string) => void;
  onRemoveCustomDomain: (domain: string) => void;
}

export function BlockerView({
  quiverGuardEnabled,
  onToggleQuiverGuard,
  categories,
  onToggleCategory,
  customBlockedDomains,
  onAddCustomDomain,
  onRemoveCustomDomain,
}: BlockerViewProps) {
  const [domainInput, setDomainInput] = useState('');

  const handleAdd = (e: React.FormEvent) => {
    e.preventDefault();
    const clean = domainInput
      .trim()
      .toLowerCase()
      .replace(/^https?:\/\//, '')
      .split('/')[0]
      .replace(/^www\./, '');
    if (!clean) return;
    onAddCustomDomain(clean);
    setDomainInput('');
  };

  return (
    <div className="h-full overflow-y-auto p-4 sm:p-6">
      <div className="mx-auto max-w-4xl space-y-6">
        <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl cb-card p-4">
          <div className="flex items-center gap-3">
            <div
              className="flex h-11 w-11 items-center justify-center rounded-2xl"
              style={{
                backgroundColor: quiverGuardEnabled
                  ? 'var(--cb-primary-soft)'
                  : 'var(--cb-address-bar)',
                color: quiverGuardEnabled ? 'var(--cb-primary)' : 'var(--cb-text-muted)',
              }}
            >
              {quiverGuardEnabled ? <ShieldCheck size={22} /> : <Shield size={22} />}
            </div>
            <div>
              <h1 className="text-lg font-bold">Quiver Guard & Website Blocker</h1>
              <p className="text-xs cb-text-muted">
                {quiverGuardEnabled
                  ? 'Protection is active across all tabs.'
                  : 'Shields are paused. Enable to enforce block categories.'}
              </p>
            </div>
          </div>
          <button
            type="button"
            onClick={onToggleQuiverGuard}
            className="rounded-xl px-4 py-2 text-xs font-semibold transition"
            style={
              quiverGuardEnabled
                ? { backgroundColor: 'var(--cb-primary)', color: '#fff' }
                : { border: '1px solid var(--cb-border)', color: 'var(--cb-text)' }
            }
          >
            {quiverGuardEnabled ? 'Enabled' : 'Paused'}
          </button>
        </div>

        <section className="space-y-3">
          <h2 className="text-xs font-semibold uppercase tracking-wider cb-text-muted">
            Block Categories
          </h2>
          <div className="grid gap-3 sm:grid-cols-2">
            {categories.map((cat) => (
              <div
                key={cat.id}
                className="flex items-start justify-between gap-3 rounded-2xl cb-card p-4"
              >
                <div className="min-w-0">
                  <div className="text-sm font-semibold">{cat.label}</div>
                  <p className="mt-1 text-xs cb-text-muted">{cat.description}</p>
                </div>
                <button
                  type="button"
                  onClick={() => onToggleCategory(cat.id)}
                  className="shrink-0 rounded-xl border px-3 py-1.5 text-xs font-medium transition"
                  style={{
                    borderColor: cat.isEnabled ? 'var(--cb-primary)' : 'var(--cb-border)',
                    backgroundColor: cat.isEnabled ? 'var(--cb-primary-soft)' : 'transparent',
                    color: cat.isEnabled ? 'var(--cb-primary)' : 'var(--cb-text-muted)',
                  }}
                >
                  {cat.isEnabled ? 'On' : 'Off'}
                </button>
              </div>
            ))}
          </div>
        </section>

        <section className="space-y-3">
          <h2 className="text-xs font-semibold uppercase tracking-wider cb-text-muted">
            Custom Blocked Domains ({customBlockedDomains.length})
          </h2>
          <form onSubmit={handleAdd} className="flex gap-2">
            <input
              type="text"
              value={domainInput}
              onChange={(e) => setDomainInput(e.target.value)}
              placeholder="ads.example.com"
              className="min-w-0 flex-1 rounded-xl cb-input px-3 py-2 text-xs outline-none"
            />
            <button
              type="submit"
              className="inline-flex items-center gap-1 rounded-xl px-4 py-2 text-xs font-semibold cb-btn-primary"
            >
              <Plus size={14} />
              Block
            </button>
          </form>

          {customBlockedDomains.length === 0 ? (
            <div className="rounded-2xl border border-dashed cb-border p-6 text-center text-xs cb-text-muted">
              No custom domains blocked yet.
            </div>
          ) : (
            <div className="space-y-1.5">
              {customBlockedDomains.map((domain) => (
                <div
                  key={domain}
                  className="flex items-center justify-between rounded-xl cb-card px-3 py-2.5"
                >
                  <span className="font-mono text-xs">{domain}</span>
                  <button
                    type="button"
                    onClick={() => onRemoveCustomDomain(domain)}
                    className="rounded-lg p-1 cb-text-muted hover:text-red-500"
                    title="Remove rule"
                  >
                    <Trash2 size={14} />
                  </button>
                </div>
              ))}
            </div>
          )}
        </section>
      </div>
    </div>
  );
}
