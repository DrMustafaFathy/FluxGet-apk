import dns from 'node:dns/promises';
import fs from 'node:fs/promises';
import net from 'node:net';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import express from 'express';
import type { Request, Response } from 'express';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const PORT = Number(process.env.PORT) || 3000;
const IS_PROD = process.env.NODE_ENV === 'production';

const FETCH_TIMEOUT_MS = 10_000;
const MAX_HTML_BYTES = 2 * 1024 * 1024;
const MAX_GRAB_PAGES = 4;

function isPrivateIp(ip: string): boolean {
  if (net.isIPv4(ip)) {
    const parts = ip.split('.').map(Number);
    if (parts.length !== 4) return true;
    const [a, b] = parts;
    if (a === 0 || a === 10 || a === 127) return true;
    if (a === 169 && b === 254) return true;
    if (a === 172 && b >= 16 && b <= 31) return true;
    if (a === 192 && b === 168) return true;
    if (a === 100 && b >= 64 && b <= 127) return true;
    if (a >= 224) return true;
    return false;
  }
  if (net.isIPv6(ip)) {
    const norm = ip.toLowerCase();
    if (norm === '::1' || norm === '::') return true;
    if (norm.startsWith('fc') || norm.startsWith('fd') || norm.startsWith('fe80')) return true;
    if (norm.startsWith('::ffff:')) {
      return isPrivateIp(norm.slice('::ffff:'.length));
    }
    return false;
  }
  return true;
}

async function assertPublicHttpUrl(rawUrl: string): Promise<URL> {
  let parsed: URL;
  try {
    parsed = new URL(rawUrl);
  } catch {
    throw new Error('Invalid URL format.');
  }
  if (parsed.protocol !== 'http:' && parsed.protocol !== 'https:') {
    throw new Error('Only HTTP and HTTPS URLs are allowed.');
  }
  const host = parsed.hostname.toLowerCase();
  if (host === 'localhost' || host.endsWith('.local') || host.endsWith('.internal')) {
    throw new Error('Local or private hosts are blocked.');
  }
  if (net.isIP(host)) {
    if (isPrivateIp(host)) {
      throw new Error('Private IP addresses are blocked.');
    }
    return parsed;
  }
  const records = await dns.lookup(host, { all: true, verbatim: true });
  if (!records.length || records.some((r) => isPrivateIp(r.address))) {
    throw new Error('Host resolves to a blocked private address.');
  }
  return parsed;
}

async function fetchPublicText(rawUrl: string): Promise<{ finalUrl: string; html: string; contentType: string }> {
  const safeUrl = await assertPublicHttpUrl(rawUrl);
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), FETCH_TIMEOUT_MS);
  try {
    const response = await fetch(safeUrl.toString(), {
      signal: controller.signal,
      redirect: 'follow',
      headers: {
        'User-Agent': 'FluxGetWeb/1.0 (+https://github.com/DrMustafaFathy/FluxGet-apk)',
        Accept: 'text/html,application/xhtml+xml,text/plain;q=0.9,*/*;q=0.5',
      },
    });
    if (!response.ok) {
      throw new Error(`Remote server returned HTTP ${response.status}.`);
    }
    const finalUrl = response.url || safeUrl.toString();
    await assertPublicHttpUrl(finalUrl);
    const contentType = response.headers.get('content-type') || 'text/html';
    const reader = response.body?.getReader();
    if (!reader) {
      return { finalUrl, html: await response.text(), contentType };
    }
    const chunks: Uint8Array[] = [];
    let total = 0;
    while (true) {
      const { done, value } = await reader.read();
      if (done) break;
      if (value) {
        total += value.byteLength;
        if (total > MAX_HTML_BYTES) break;
        chunks.push(value);
      }
    }
    const merged = Buffer.concat(chunks);
    return { finalUrl, html: merged.toString('utf-8'), contentType };
  } finally {
    clearTimeout(timer);
  }
}

function decodeEntities(text: string): string {
  return text
    .replace(/&nbsp;/gi, ' ')
    .replace(/&amp;/gi, '&')
    .replace(/&lt;/gi, '<')
    .replace(/&gt;/gi, '>')
    .replace(/&quot;/gi, '"')
    .replace(/&#39;|&apos;/gi, "'")
    .replace(/&#(\d+);/g, (_, num) => String.fromCharCode(Number(num)))
    .replace(/&#x([0-9a-f]+);/gi, (_, hex) => String.fromCharCode(parseInt(hex, 16)));
}

function stripTags(html: string): string {
  return decodeEntities(
    html
      .replace(/<script[\s\S]*?<\/script>/gi, ' ')
      .replace(/<style[\s\S]*?<\/style>/gi, ' ')
      .replace(/<noscript[\s\S]*?<\/noscript>/gi, ' ')
      .replace(/<svg[\s\S]*?<\/svg>/gi, ' ')
      .replace(/<[^>]+>/g, ' ')
      .replace(/\s+/g, ' ')
      .trim()
  );
}

function extractMeta(html: string, names: string[]): string {
  for (const name of names) {
    const patternA = new RegExp(`<meta[^>]+(?:name|property)=["']${name}["'][^>]+content=["']([^"']+)["']`, 'i');
    const patternB = new RegExp(`<meta[^>]+content=["']([^"']+)["'][^>]+(?:name|property)=["']${name}["']`, 'i');
    const match = html.match(patternA) || html.match(patternB);
    if (match?.[1]) return decodeEntities(match[1].trim());
  }
  return '';
}

function extractReaderContent(html: string, pageUrl: string) {
  const titleMatch = html.match(/<title[^>]*>([\s\S]*?)<\/title>/i);
  const title =
    extractMeta(html, ['og:title', 'twitter:title']) ||
    (titleMatch ? stripTags(titleMatch[1]) : '') ||
    pageUrl;
  const siteName = extractMeta(html, ['og:site_name']) || new URL(pageUrl).hostname.replace(/^www\./, '');
  const byline = extractMeta(html, ['author', 'article:author']);
  const excerpt = extractMeta(html, ['description', 'og:description']);

  const mainRegion =
    html.match(/<article[\s\S]*?<\/article>/i)?.[0] ||
    html.match(/<main[\s\S]*?<\/main>/i)?.[0] ||
    html.match(/<body[\s\S]*?<\/body>/i)?.[0] ||
    html;

  const cleaned = mainRegion
    .replace(/<script[\s\S]*?<\/script>/gi, '')
    .replace(/<style[\s\S]*?<\/style>/gi, '')
    .replace(/<nav[\s\S]*?<\/nav>/gi, '')
    .replace(/<footer[\s\S]*?<\/footer>/gi, '')
    .replace(/<aside[\s\S]*?<\/aside>/gi, '')
    .replace(/<header[\s\S]*?<\/header>/gi, '');

  const blocks: Array<{ kind: 'heading' | 'paragraph' | 'quote'; text: string }> = [];
  const blockRegex = /<(h1|h2|h3|p|blockquote|li)[^>]*>([\s\S]*?)<\/\1>/gi;
  let match: RegExpExecArray | null;
  while ((match = blockRegex.exec(cleaned)) !== null && blocks.length < 180) {
    const tag = match[1].toLowerCase();
    const text = stripTags(match[2]);
    if (!text || text.length < 12) continue;
    if (tag.startsWith('h')) {
      blocks.push({ kind: 'heading', text });
    } else if (tag === 'blockquote') {
      blocks.push({ kind: 'quote', text });
    } else {
      blocks.push({ kind: 'paragraph', text });
    }
  }

  const wordCount = blocks.reduce((acc, b) => acc + b.text.split(/\s+/).length, 0);
  const readingMinutes = Math.max(1, Math.round(wordCount / 220));

  return {
    url: pageUrl,
    title,
    siteName,
    byline,
    excerpt,
    wordCount,
    readingMinutes,
    blocks: blocks.length
      ? blocks
      : [{ kind: 'paragraph' as const, text: excerpt || stripTags(cleaned).slice(0, 1200) || 'No readable text found.' }],
  };
}

const CATEGORY_MAP: Record<string, string[]> = {
  Videos: ['mp4', 'webm', 'mkv', 'mov', 'avi', 'm3u8', 'mpd', 'flv', 'm4v', 'ogv'],
  Subtitles: ['srt', 'vtt', 'ass', 'ssa', 'sub'],
  Audio: ['mp3', 'wav', 'flac', 'aac', 'ogg', 'm4a', 'opus'],
  Images: ['jpg', 'jpeg', 'png', 'webp', 'gif', 'svg', 'avif', 'bmp', 'ico'],
  Documents: ['pdf', 'doc', 'docx', 'xls', 'xlsx', 'ppt', 'pptx', 'txt', 'md', 'csv', 'epub', 'json'],
  Compressed: ['zip', 'rar', '7z', 'tar', 'gz', 'bz2', 'xz'],
  Programs: ['apk', 'exe', 'msi', 'dmg', 'pkg', 'deb', 'rpm', 'appimage', 'iso'],
  Torrents: ['torrent'],
};

function classifyExtension(ext: string): string {
  const lower = ext.toLowerCase();
  for (const [category, list] of Object.entries(CATEGORY_MAP)) {
    if (list.includes(lower)) return category;
  }
  return 'Other';
}

function extractLinksFromHtml(html: string, baseUrl: string) {
  const origin = new URL(baseUrl).origin;
  const assetRegex = /(?:href|src|data-src|poster)=["']([^"'#]+)["']/gi;
  const found: Array<{ url: string; filename: string; extension: string; category: string; sourcePage: string }> = [];
  const pageLinks: string[] = [];
  const seen = new Set<string>();

  let match: RegExpExecArray | null;
  while ((match = assetRegex.exec(html)) !== null) {
    const raw = decodeEntities(match[1].trim());
    if (!raw || raw.startsWith('data:') || raw.startsWith('javascript:') || raw.startsWith('mailto:')) continue;
    let resolved: URL;
    try {
      resolved = new URL(raw, baseUrl);
    } catch {
      continue;
    }
    if (resolved.protocol !== 'http:' && resolved.protocol !== 'https:') continue;
    const href = resolved.toString();
    if (seen.has(href)) continue;
    seen.add(href);

    const pathname = resolved.pathname;
    const lastSegment = pathname.split('/').pop() || '';
    const dotIndex = lastSegment.lastIndexOf('.');
    const ext = dotIndex > 0 ? lastSegment.slice(dotIndex + 1).toLowerCase() : '';
    const isKnownExt = ext && /^[a-z0-9]{2,8}$/.test(ext);
    const category = isKnownExt ? classifyExtension(ext) : 'Other';

    if (category !== 'Other') {
      found.push({
        url: href,
        filename: decodeURIComponent(lastSegment || `asset.${ext}`),
        extension: ext,
        category,
        sourcePage: baseUrl,
      });
    } else if (resolved.origin === origin && (!ext || ext === 'html' || ext === 'htm' || ext === 'php')) {
      pageLinks.push(href);
    }
  }

  return { found, pageLinks };
}

async function createServer() {
  const app = express();
  app.use(express.json({ limit: '1mb' }));

  app.get('/api/health', (_req: Request, res: Response) => {
    res.json({ ok: true, app: 'FluxGet Web Edition' });
  });

  app.get('/api/reader', async (req: Request, res: Response) => {
    const rawUrl = String(req.query.url || '').trim();
    if (!rawUrl) {
      res.status(400).json({ error: 'Missing url query parameter.' });
      return;
    }
    try {
      const { finalUrl, html } = await fetchPublicText(rawUrl);
      const article = extractReaderContent(html, finalUrl);
      res.json(article);
    } catch (err) {
      const message = err instanceof Error ? err.message : 'Unable to fetch page.';
      res.status(502).json({ error: message });
    }
  });

  app.get('/api/grab', async (req: Request, res: Response) => {
    const rawUrl = String(req.query.url || '').trim();
    const depth = Math.min(2, Math.max(1, Number(req.query.depth) || 1));
    if (!rawUrl) {
      res.status(400).json({ error: 'Missing url query parameter.' });
      return;
    }
    try {
      const visited = new Set<string>();
      const queue: Array<{ url: string; level: number }> = [{ url: rawUrl, level: 1 }];
      const itemsByUrl = new Map<
        string,
        { url: string; filename: string; extension: string; category: string; sourcePage: string }
      >();

      while (queue.length > 0 && visited.size < MAX_GRAB_PAGES) {
        const current = queue.shift();
        if (!current || visited.has(current.url)) continue;
        visited.add(current.url);

        try {
          const { finalUrl, html } = await fetchPublicText(current.url);
          const { found, pageLinks } = extractLinksFromHtml(html, finalUrl);
          for (const item of found) {
            if (!itemsByUrl.has(item.url)) itemsByUrl.set(item.url, item);
          }
          if (current.level < depth) {
            for (const link of pageLinks.slice(0, MAX_GRAB_PAGES)) {
              if (!visited.has(link)) queue.push({ url: link, level: current.level + 1 });
            }
          }
        } catch {
          if (visited.size === 1) throw new Error('Unable to scan the requested URL.');
        }
      }

      res.json({
        scannedUrl: rawUrl,
        pagesScanned: visited.size,
        count: itemsByUrl.size,
        items: Array.from(itemsByUrl.values()).slice(0, 200),
      });
    } catch (err) {
      const message = err instanceof Error ? err.message : 'Scan failed.';
      res.status(502).json({ error: message });
    }
  });

  app.get('/api/proxy-download', async (req: Request, res: Response) => {
    const rawUrl = String(req.query.url || '').trim();
    if (!rawUrl) {
      res.status(400).json({ error: 'Missing url query parameter.' });
      return;
    }
    try {
      const safeUrl = await assertPublicHttpUrl(rawUrl);
      const controller = new AbortController();
      const timer = setTimeout(() => controller.abort(), FETCH_TIMEOUT_MS);
      const upstream = await fetch(safeUrl.toString(), {
        signal: controller.signal,
        redirect: 'follow',
      });
      clearTimeout(timer);
      if (!upstream.ok || !upstream.body) {
        res.status(502).json({ error: `Upstream returned HTTP ${upstream.status}.` });
        return;
      }
      await assertPublicHttpUrl(upstream.url || safeUrl.toString());
      const filename = path.basename(safeUrl.pathname) || 'download';
      const contentType = upstream.headers.get('content-type') || 'application/octet-stream';
      res.setHeader('Content-Type', contentType);
      res.setHeader('Content-Disposition', `attachment; filename="${filename.replace(/[^a-zA-Z0-9._-]/g, '_')}"`);
      const buffer = Buffer.from(await upstream.arrayBuffer());
      res.send(buffer);
    } catch (err) {
      const message = err instanceof Error ? err.message : 'Download failed.';
      res.status(502).json({ error: message });
    }
  });

  if (!IS_PROD) {
    const { createServer: createViteServer } = await import('vite');
    const vite = await createViteServer({
      server: { middlewareMode: true, hmr: false },
      appType: 'spa',
    });
    app.use(vite.middlewares);
  } else {
    const distPath = path.join(__dirname, 'dist');
    app.use(express.static(distPath));
    app.get('*', async (_req: Request, res: Response) => {
      const html = await fs.readFile(path.join(distPath, 'index.html'), 'utf-8');
      res.setHeader('Content-Type', 'text/html').send(html);
    });
  }

  app.listen(PORT, '0.0.0.0', () => {
    console.log(`FluxGet web server running on http://0.0.0.0:${PORT}`);
  });
}

createServer().catch((err) => {
  console.error('Failed to start FluxGet server:', err);
  process.exit(1);
});
