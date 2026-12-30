import React, { useEffect, useRef, useState } from 'react';
import {
  AlertTriangle,
  BookOpen,
  ExternalLink,
  Globe,
  Loader2,
  Magnet,
  ShieldAlert,
} from 'lucide-react';
import type { BlockedUrlInfo, BrowserTab, TabRenderMode } from '../types';
import { getDisplayHost } from '../utils/browser';

interface ReaderBlock {
  kind: 'h1' | 'h2' | 'h3' | 'p' | 'li';
  text: string;
}

interface ReaderLink {
  text: string;
  url: string;
}

interface ReaderPayload {
  url: string;
  title: string;
  description: string;
  blocks: ReaderBlock[];
  links: ReaderLink[];
}

interface BrowserViewportProps {
  tab: BrowserTab;
  blockedInfo: BlockedUrlInfo;
  reloadToken: number;
  onChangeRenderMode: (mode: TabRenderMode) => void;
  onNavigate: (url: string) => void;
  onTitleUpdate: (title: string) => void;
  onOpenGrabber: (url: string) => void;
  onAllowDomainTemporarily: (domain: string) => void;
}

export function BrowserViewport({
  tab,
  blockedInfo,
  reloadToken,
  onChangeRenderMode,
  onNavigate,
  onTitleUpdate,
  onOpenGrabber,
  onAllowDomainTemporarily,
}: BrowserViewportProps) {
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [readerData, setReaderData] = useState<ReaderPayload | null>(null);
  const onTitleUpdateRef = useRef(onTitleUpdate);
  onTitleUpdateRef.current = onTitleUpdate;

  useEffect(() => {
    if (!tab.url || blockedInfo.blocked || tab.renderMode !== 'reader') return;
    let cancelled = false;
    setLoading(true);
    setError('');

    fetch(`/api/reader?url=${encodeURIComponent(tab.url)}`)
      .then(async (res) => {
        const json = await res.json();
        if (!res.ok) {
          throw new Error(json?.error || `HTTP ${res.status}`);
        }
        return json as ReaderPayload;
      })
      .then((data) => {
        if (cancelled) return;
        setReaderData(data);
        if (data.title) {
          onTitleUpdateRef.current(data.title);
        }
      })
      .catch((err) => {
        if (cancelled) return;
        setError(err instanceof Error ? err.message : 'Unable to load page');
        setReaderData(null);
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });

    return () => {
      cancelled = true;
    };
  }, [tab.url, tab.renderMode, blockedInfo.blocked, reloadToken]);

  if (blockedInfo.blocked) {
    return (
      <div className="flex h-full items-center justify-center p-6">
        <div className="max-w-md rounded-2xl cb-card p-6 text-center shadow-sm">
          <div
            className="mx-auto mb-4 flex h-12 w-12 items-center justify-center rounded-2xl"
            style={{ backgroundColor: 'rgba(195, 18, 58, 0.14)', color: 'var(--cb-danger)' }}
          >
            <ShieldAlert size={24} />
          </div>
          <h2 className="mb-1 text-lg font-bold">Site Blocked by Shields</h2>
          <p className="mb-2 text-sm cb-text-muted">{blockedInfo.domain}</p>
          <p className="mb-5 text-xs cb-text-muted">{blockedInfo.reason}</p>
          <div className="flex flex-wrap justify-center gap-2">
            <button
              type="button"
              onClick={() => onNavigate('')}
              className="rounded-xl px-4 py-2 text-xs font-semibold cb-btn-primary"
            >
              Back to Home
            </button>
            <button
              type="button"
              onClick={() => onAllowDomainTemporarily(blockedInfo.domain)}
              className="rounded-xl border cb-border px-4 py-2 text-xs font-medium cb-btn-ghost"
            >
              Allow once
            </button>
          </div>
        </div>
      </div>
    );
  }

  return (
    <div className="flex h-full flex-col">
      <div
        className="flex shrink-0 flex-wrap items-center justify-between gap-2 border-b cb-border px-3 py-2"
        style={{ backgroundColor: 'var(--cb-card-subtle)' }}
      >
        <div className="flex items-center gap-1 rounded-xl border cb-border p-0.5">
          <button
            type="button"
            onClick={() => onChangeRenderMode('reader')}
            className="inline-flex items-center gap-1.5 rounded-lg px-2.5 py-1 text-xs font-medium transition"
            style={
              tab.renderMode === 'reader'
                ? { backgroundColor: 'var(--cb-primary)', color: '#fff' }
                : { color: 'var(--cb-text-muted)' }
            }
          >
            <BookOpen size={13} />
            Reader View
          </button>
          <button
            type="button"
            onClick={() => onChangeRenderMode('embed')}
            className="inline-flex items-center gap-1.5 rounded-lg px-2.5 py-1 text-xs font-medium transition"
            style={
              tab.renderMode === 'embed'
                ? { backgroundColor: 'var(--cb-primary)', color: '#fff' }
                : { color: 'var(--cb-text-muted)' }
            }
          >
            <Globe size={13} />
            Web Embed
          </button>
        </div>

        <div className="flex items-center gap-2">
          <button
            type="button"
            onClick={() => onOpenGrabber(tab.url)}
            className="inline-flex items-center gap-1.5 rounded-xl border cb-border px-2.5 py-1 text-xs font-medium cb-btn-ghost"
          >
            <Magnet size={13} />
            Grab Page
          </button>
          <a
            href={tab.url}
            target="_blank"
            rel="noopener noreferrer"
            className="inline-flex items-center gap-1 rounded-xl border cb-border px-2.5 py-1 text-xs font-medium cb-btn-ghost"
          >
            <ExternalLink size={13} />
            Open
          </a>
        </div>
      </div>

      {tab.renderMode === 'embed' ? (
        <div className="relative min-h-0 flex-1 bg-white">
          <iframe
            key={`${tab.url}-${reloadToken}`}
            src={tab.url}
            title={tab.title || getDisplayHost(tab.url)}
            sandbox="allow-scripts allow-forms allow-popups allow-same-origin"
            className="h-full w-full border-0"
          />
        </div>
      ) : (
        <div className="min-h-0 flex-1 overflow-y-auto px-4 py-6 sm:px-8">
          <div className="mx-auto max-w-2xl">
            {loading && (
              <div className="flex items-center justify-center gap-2 py-20 text-sm cb-text-muted">
                <Loader2 size={18} className="animate-spin" />
                Loading Reader View for {getDisplayHost(tab.url)}...
              </div>
            )}

            {!loading && error && (
              <div className="rounded-2xl cb-card p-6 text-center">
                <AlertTriangle size={24} className="mx-auto mb-2" style={{ color: 'var(--cb-warning)' }} />
                <h3 className="mb-1 text-sm font-semibold">Reader View unavailable</h3>
                <p className="mb-4 text-xs cb-text-muted">{error}</p>
                <div className="flex flex-wrap justify-center gap-2">
                  <button
                    type="button"
                    onClick={() => onChangeRenderMode('embed')}
                    className="rounded-xl px-4 py-2 text-xs font-semibold cb-btn-primary"
                  >
                    Try Web Embed
                  </button>
                  <a
                    href={tab.url}
                    target="_blank"
                    rel="noopener noreferrer"
                    className="rounded-xl border cb-border px-4 py-2 text-xs font-medium cb-btn-ghost"
                  >
                    Open Externally
                  </a>
                </div>
              </div>
            )}

            {!loading && !error && readerData && (
              <article className="space-y-4">
                <header className="border-b cb-border pb-4">
                  <div className="mb-1 text-xs font-medium cb-text-muted">
                    {getDisplayHost(readerData.url)}
                  </div>
                  <h1 className="text-2xl font-bold leading-snug tracking-tight">
                    {readerData.title}
                  </h1>
                  {readerData.description && (
                    <p className="mt-2 text-sm cb-text-muted">{readerData.description}</p>
                  )}
                </header>

                {readerData.blocks.length === 0 ? (
                  <p className="text-sm cb-text-muted">
                    No readable article text was extracted. Switch to Web Embed or Open externally.
                  </p>
                ) : (
                  <div className="space-y-3 leading-relaxed">
                    {readerData.blocks.map((block, idx) => {
                      if (block.kind === 'h1') {
                        return (
                          <h2 key={idx} className="pt-3 text-xl font-bold">
                            {block.text}
                          </h2>
                        );
                      }
                      if (block.kind === 'h2') {
                        return (
                          <h3 key={idx} className="pt-2 text-lg font-semibold">
                            {block.text}
                          </h3>
                        );
                      }
                      if (block.kind === 'h3') {
                        return (
                          <h4 key={idx} className="pt-1 text-base font-semibold">
                            {block.text}
                          </h4>
                        );
                      }
                      if (block.kind === 'li') {
                        return (
                          <p key={idx} className="pl-4 text-sm">
                            • {block.text}
                          </p>
                        );
                      }
                      return (
                        <p key={idx} className="text-[15px] leading-7">
                          {block.text}
                        </p>
                      );
                    })}
                  </div>
                )}

                {readerData.links.length > 0 && (
                  <section className="mt-8 border-t cb-border pt-4">
                    <h3 className="mb-3 text-xs font-semibold uppercase tracking-wider cb-text-muted">
                      Extracted Links
                    </h3>
                    <div className="grid gap-1.5 sm:grid-cols-2">
                      {readerData.links.map((link) => (
                        <button
                          key={link.url}
                          type="button"
                          onClick={() => onNavigate(link.url)}
                          className="truncate rounded-xl border cb-border px-3 py-2 text-left text-xs cb-btn-ghost"
                          style={{ color: 'var(--cb-primary)' }}
                        >
                          {link.text}
                        </button>
                      ))}
                    </div>
                  </section>
                )}
              </article>
            )}
          </div>
        </div>
      )}
    </div>
  );
}
