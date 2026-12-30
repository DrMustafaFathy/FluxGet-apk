import React, { useState } from 'react';
import { FileCode2, Plus, Save, Trash2 } from 'lucide-react';
import type { UserScriptItem } from '../types';
import { parseUserScriptMeta } from '../utils/browser';

interface UserScriptsViewProps {
  scripts: UserScriptItem[];
  onSaveScript: (
    script: Omit<UserScriptItem, 'id' | 'updatedAt'>,
    existingId?: string,
  ) => void;
  onToggleScript: (id: string) => void;
  onDeleteScript: (id: string) => void;
}

const SCRIPT_TEMPLATE = `// ==UserScript==
// @name         New User Script
// @version      1.0.0
// @description  Describe what this script does.
// @match        https://*/*
// @grant        none
// ==/UserScript==

console.log('Clint Browser script loaded');
`;

export function UserScriptsView({
  scripts,
  onSaveScript,
  onToggleScript,
  onDeleteScript,
}: UserScriptsViewProps) {
  const [editingId, setEditingId] = useState<string | null>(null);
  const [code, setCode] = useState(SCRIPT_TEMPLATE);

  const startNew = () => {
    setEditingId(null);
    setCode(SCRIPT_TEMPLATE);
  };

  const startEdit = (script: UserScriptItem) => {
    setEditingId(script.id);
    setCode(script.code);
  };

  const handleSave = (e: React.FormEvent) => {
    e.preventDefault();
    const meta = parseUserScriptMeta(code);
    const existing = editingId ? scripts.find((s) => s.id === editingId) : undefined;
    onSaveScript(
      {
        name: meta.name,
        version: meta.version,
        description: meta.description,
        matches: meta.matches,
        grants: meta.grants,
        code,
        enabled: existing ? existing.enabled : true,
      },
      editingId ?? undefined,
    );
    if (!editingId) setCode(SCRIPT_TEMPLATE);
  };

  return (
    <div className="h-full overflow-y-auto p-4 sm:p-6">
      <div className="mx-auto max-w-5xl space-y-5">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-2">
            <FileCode2 size={20} style={{ color: 'var(--cb-primary)' }} />
            <h1 className="text-xl font-bold">User Scripts</h1>
            <span className="text-xs cb-text-muted">({scripts.length})</span>
          </div>
          <button
            type="button"
            onClick={startNew}
            className="inline-flex items-center gap-1 rounded-xl border cb-border px-3 py-1.5 text-xs font-medium cb-btn-ghost"
          >
            <Plus size={14} />
            New Script
          </button>
        </div>

        <div className="grid gap-5 lg:grid-cols-[320px_1fr]">
          <div className="space-y-2">
            {scripts.length === 0 ? (
              <div className="rounded-2xl border border-dashed cb-border p-6 text-center text-xs cb-text-muted">
                No scripts installed.
              </div>
            ) : (
              scripts.map((s) => {
                const selected = editingId === s.id;
                return (
                  <div
                    key={s.id}
                    className="rounded-2xl border p-3 transition"
                    style={{
                      backgroundColor: selected ? 'var(--cb-primary-soft)' : 'var(--cb-card)',
                      borderColor: selected ? 'var(--cb-primary)' : 'var(--cb-border)',
                    }}
                  >
                    <div className="flex items-start justify-between gap-2">
                      <button
                        type="button"
                        onClick={() => startEdit(s)}
                        className="min-w-0 flex-1 text-left"
                      >
                        <div className="truncate text-sm font-semibold">{s.name}</div>
                        <div className="text-[11px] cb-text-muted">
                          v{s.version} · {s.matches.join(', ')}
                        </div>
                      </button>
                      <button
                        type="button"
                        onClick={() => onToggleScript(s.id)}
                        className="rounded-lg border px-2 py-0.5 text-[11px] font-medium"
                        style={{
                          borderColor: s.enabled ? 'var(--cb-primary)' : 'var(--cb-border)',
                          color: s.enabled ? 'var(--cb-primary)' : 'var(--cb-text-muted)',
                        }}
                      >
                        {s.enabled ? 'On' : 'Off'}
                      </button>
                    </div>
                    {s.description && (
                      <p className="mt-1.5 text-xs cb-text-muted">{s.description}</p>
                    )}
                    <div className="mt-2 flex justify-end">
                      <button
                        type="button"
                        onClick={() => {
                          onDeleteScript(s.id);
                          if (editingId === s.id) startNew();
                        }}
                        className="inline-flex items-center gap-1 rounded-lg px-2 py-1 text-[11px] cb-text-muted hover:text-red-500"
                      >
                        <Trash2 size={12} />
                        Delete
                      </button>
                    </div>
                  </div>
                );
              })
            )}
          </div>

          <form onSubmit={handleSave} className="flex flex-col gap-3 rounded-2xl cb-card p-4">
            <div className="flex items-center justify-between">
              <h2 className="text-sm font-semibold">
                {editingId ? 'Edit Script' : 'Create Script'}
              </h2>
              <button
                type="submit"
                className="inline-flex items-center gap-1.5 rounded-xl px-4 py-1.5 text-xs font-semibold cb-btn-primary"
              >
                <Save size={13} />
                Save Script
              </button>
            </div>
            <textarea
              value={code}
              onChange={(e) => setCode(e.target.value)}
              rows={16}
              spellCheck={false}
              className="w-full resize-y rounded-xl cb-input p-3 font-mono text-xs leading-relaxed outline-none"
            />
          </form>
        </div>
      </div>
    </div>
  );
}
