import express from 'express';
import dns from 'node:dns/promises';
import net from 'node:net';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

const PORT = Number(process.env.PORT || 3000);
const HOST = '0.0.0.0';
const MAX_HTML_BYTES = 2 * 1024 * 1024; // 2 MB cap
const FETCH_TIMEOUT_MS = 10000;

function isPrivateIp(ip: string): boolean {
  if (net.isIPv4(ip)) {
    const parts = ip.split('.').map(Number);
    if (parts[0] === 10) return true;
    if (parts[0] === 127) return true;
    if (parts[0] === 0) return true;
    if (parts[0] === 169 && parts[1] === 254) return true;
    if (parts[0] === 172 && parts[1] >= 16 && parts[1] <= 31) return true;
    if (parts[0] === 192 && parts[1] === 168) return true;
    if (parts[0] >= 224) return true;
    return false;
  }
  if (net.isIPv6(ip)) {
    const lower = ip.toLowerCase();
    if (lower === '::1' || lower === '::') return true;
    if (lower.startsWith('fc') || lower.startsWith('fd')) return true;
    if (lower.startsWith('fe80:')) return true;
    if (lower.startsWith('::ffff:')) {
      return isPrivateIp(lower.replace('::ffff:', ''));
    }
    return false;
  }
  return true;
}

async function assertSafePublicUrl(rawUrl: string): Promise<URL> {
  let parsed: URL;
  try {
    parsed = new URL(rawUrl);
  } catch {
    throw new Error('Invalid URL');
  }
  if (parsed.protocol !== 'http:' && parsed.protocol !== 'https:') {
    throw new Error('Only HTTP and HTTPS URLs are allowed');
  }
  const hostname = parsed.hostname.toLowerCase();
  if (hostname === 'localhost' || hostname.endsWith('.local') || hostname.endsWith('.internal')) {
    throw new Error('Private or local hostnames are blocked');
  }
  if (net.isIP(hostname)) {
    if (isPrivateIp(hostname)) throw new Error('Private IP addresses are blocked');
    return parsed;
  }
  const records = await dns.lookup(hostname, { all: true });
  if (!records.length) {
    throw new Error('Hostname could not be resolved');
  }
  for (const r of records) {
    if (isPrivateIp(r.address)) {
      throw new Error('Resolved IP is private and blocked');
    }
  }
  return parsed;
}

async function fetchHtmlSafely(rawUrl: string): Promise<{ url: string; html: string; contentType: string }> {
  const safeUrl = await assertSafePublicUrl(rawUrl);
  const controller = new AbortController();
  const timeout = setTimeout(() => controller.abort(), FETCH_TIMEOUT_MS);
  try {
    const resp = await fetch(safeUrl.toString(), {
      signal: controller.signal,
      redirect: 'manual',
      headers: {
        'User-Agent': 'ClintBrowser-Web/1.3 (+https://github.com/jhaiian/ClintBrowser)',
        Accept: 'text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8',
      },
    });
    if (resp.status >= 300 && resp.status < 400) {
      const loc = resp.headers.get('location');
      if (loc) {
        const nextUrl = new URL(loc, safeUrl).toString();
        const checked = await assertSafePublicUrl(nextUrl);
        const follow = await fetch(checked.toString(), {
          signal: controller.signal,
          redirect: 'error',
          headers: {
            'User-Agent': 'ClintBrowser-Web/1.3',
            Accept: 'text/html,application/xhtml+xml,*/*;q=0.8',
          },
        });
        const buf = await follow.arrayBuffer();
        const slice = buf.byteLength > MAX_HTML_BYTES ? buf.slice(0, MAX_HTML_BYTES) : buf;
        return {
          url: checked.toString(),
          html: new TextDecoder('utf-8', { fatal: false }).decode(slice),
          contentType: follow.headers.get('content-type') || 'text/html',
        };
      }
    }
    if (!resp.ok) {
      throw new Error(`Upstream returned HTTP ${resp.status}`);
    }
    const buf = await resp.arrayBuffer();
    const slice = buf.byteLength > MAX_HTML_BYTES ? buf.slice(0, MAX_HTML_BYTES) : buf;
    return {
      url: safeUrl.toString(),
      html: new TextDecoder('utf-8', { fatal: false }).decode(slice),
      contentType: resp.headers.get('content-type') || 'text/html',
    };
  } finally {
    clearTimeout(timeout);
  }
}

const EXT_SETS = {
  subtitle: new Set(['srt', 'vtt', 'ass', 'sub', 'ssa', 'sbv', 'smi']),
  video: new Set(['mp4', 'mkv', 'webm', 'avi', 'mov', 'wmv', 'flv', 'm4v', '3gp', 'mpg', 'mpeg', 'ts', 'ogv', 'm3u8']),
  audio: new Set(['mp3', 'm4a', 'aac', 'wav', 'flac', 'ogg', 'wma', 'opus', 'mid', 'midi', 'aiff', 'alac']),
  image: new Set(['jpg', 'jpeg', 'png', 'gif', 'webp', 'bmp', 'heic', 'heif', 'svg', 'tiff', 'tif', 'ico', 'avif']),
  document: new Set(['pdf', 'doc', 'docx', 'xls', 'xlsx', 'ppt', 'pptx', 'txt', 'rtf', 'odt', 'csv', 'epub', 'md', 'json', 'xml']),
  compressed: new Set(['zip', 'rar', '7z', 'tar', 'gz', 'bz2', 'xz', 'iso', 'zst', 'tgz']),
  program: new Set(['apk', 'apks', 'xapk', 'exe', 'msi', 'dmg', 'deb', 'rpm', 'appimage']),
  torrent: new Set(['torrent']),
};

function classifyExt(ext: string): string | null {
  const e = ext.toLowerCase();
  if (EXT_SETS.subtitle.has(e)) return 'subtitle';
  if (EXT_SETS.video.has(e)) return 'video';
  if (EXT_SETS.audio.has(e)) return 'audio';
  if (EXT_SETS.image.has(e)) return 'image';
  if (EXT_SETS.document.has(e)) return 'document';
  if (EXT_SETS.compressed.has(e)) return 'compressed';
  if (EXT_SETS.program.has(e)) return 'program';
  if (EXT_SETS.torrent.has(e)) return 'torrent';
  return null;
}

function decodeHtmlEntities(str: string): string {
  return str
    .replace(/&nbsp;/gi, ' ')
    .replace(/&amp;/gi, '&')
    .replace(/&lt;/gi, '<')
    .replace(/&gt;/gi, '>')
    .replace(/&quot;/gi, '"')
    .replace(/&#39;/gi, "'")
    .replace(/&#(\d+);/g, (_, n) => String.fromCharCode(Number(n)));
}

function extractReaderContent(html: string, baseUrl: string) {
  const titleMatch = html.match(/<title[^>]*>([\s\S]*?)<\/title>/i);
  const title = titleMatch ? decodeHtmlEntities(titleMatch[1].replace(/\s+/g, ' ').trim()) : baseUrl;

  const descMatch = html.match(/<meta[^>]+name=["']description["'][^>]+content=["']([^"']*)["']/i);
  const description = descMatch ? decodeHtmlEntities(descMatch[1].trim()) : '';

  const cleaned = html
    .replace(/<script[\s\S]*?<\/script>/gi, '')
    .replace(/<style[\s\S]*?<\/style>/gi, '')
    .replace(/<noscript[\s\S]*?<\/noscript>/gi, '')
    .replace(/<svg[\s\S]*?<\/svg>/gi, '')
    .replace(/<!--[\s\S]*?-->/g, '');

  const blocks: { kind: 'h1' | 'h2' | 'h3' | 'p' | 'li'; text: string }[] = [];
  const blockRegex = /<(h1|h2|h3|p|li)(?:\s[^>]*)?>([\s\S]*?)<\/\1>/gi;
  let m: RegExpExecArray | null;
  while ((m = blockRegex.exec(cleaned)) !== null && blocks.length < 180) {
    const kind = m[1].toLowerCase() as 'h1' | 'h2' | 'h3' | 'p' | 'li';
    const text = decodeHtmlEntities(m[2].replace(/<[^>]+>/g, ' ').replace(/\s+/g, ' ').trim());
    if (text.length >= (kind === 'p' ? 25 : 4)) {
      blocks.push({ kind, text });
    }
  }

  const links: { text: string; url: string }[] = [];
  const seenLinks = new Set<string>();
  const linkRegex = /<a[^>]+href=["']([^"'#]+)["'][^>]*>([\s\S]*?)<\/a>/gi;
  while ((m = linkRegex.exec(cleaned)) !== null && links.length < 25) {
    const rawHref = m[1].trim();
    const label = decodeHtmlEntities(m[2].replace(/<[^>]+>/g, ' ').replace(/\s+/g, ' ').trim());
    if (!label || label.length > 90 || rawHref.startsWith('javascript:')) continue;
    try {
      const resolved = new URL(rawHref, baseUrl).toString();
      if ((resolved.startsWith('http://') || resolved.startsWith('https://')) && !seenLinks.has(resolved)) {
        seenLinks.add(resolved);
        links.push({ text: label, url: resolved });
      }
    } catch {
      // ignore invalid URLs
    }
  }

  return { title, description, blocks, links };
}

function extractGrabberFiles(html: string, sourceUrl: string) {
  const seen = new Set<string>();
  const files: {
    url: string;
    filename: string;
    extension: string;
    type: string;
    sourcePage: string;
    sizeBytes: number | null;
  }[] = [];

  const attrRegex = /(?:href|src|data-src|poster)=["']([^"'#]+)["']/gi;
  let m: RegExpExecArray | null;
  while ((m = attrRegex.exec(html)) !== null && files.length < 300) {
    const raw = m[1].trim();
    if (!raw || raw.startsWith('data:') || raw.startsWith('javascript:')) continue;
    let abs: URL;
    try {
      abs = new URL(raw, sourceUrl);
    } catch {
      continue;
    }
    if (abs.protocol !== 'http:' && abs.protocol !== 'https:') continue;
    const urlStr = abs.toString();
    if (seen.has(urlStr)) continue;

    const seg = decodeURIComponent(abs.pathname.split('/').pop() || '');
    const dot = seg.lastIndexOf('.');
    const ext = dot !== -1 && dot < seg.length - 1 ? seg.slice(dot + 1).toLowerCase() : '';
    const detected = classifyExt(ext);
    if (!detected) continue;

    seen.add(urlStr);
    files.push({
      url: urlStr,
      filename: seg || abs.hostname,
      extension: ext,
      type: detected,
      sourcePage: sourceUrl,
      sizeBytes: null,
    });
  }

  const sameHostLinks: string[] = [];
  const host = new URL(sourceUrl).hostname;
  const linkRegex = /<a[^>]+href=["']([^"'#]+)["']/gi;
  const seenPages = new Set<string>([sourceUrl]);
  while ((m = linkRegex.exec(html)) !== null && sameHostLinks.length < 6) {
    try {
      const next = new URL(m[1].trim(), sourceUrl);
      if (
        (next.protocol === 'http:' || next.protocol === 'https:') &&
        next.hostname === host &&
        !seenPages.has(next.toString())
      ) {
        const ext = (next.pathname.split('.').pop() || '').toLowerCase();
        if (!classifyExt(ext)) {
          seenPages.add(next.toString());
          sameHostLinks.push(next.toString());
        }
      }
    } catch {
      // ignore invalid
    }
  }

  return { files, sameHostLinks };
}

async function startServer() {
  const app = express();
  app.use(express.json());

  app.get('/api/health', (_req, res) => {
    res.json({ status: 'ok', app: 'clint-browser-web' });
  });

  app.get('/api/reader', async (req, res) => {
    const rawUrl = String(req.query.url || '').trim();
    if (!rawUrl) {
      res.status(400).json({ error: 'Missing url query parameter' });
      return;
    }
    try {
      const { url, html } = await fetchHtmlSafely(rawUrl);
      const parsed = extractReaderContent(html, url);
      res.json({ url, ...parsed });
    } catch (err) {
      res.status(502).json({ error: err instanceof Error ? err.message : 'Unable to fetch page' });
    }
  });

  app.get('/api/grab', async (req, res) => {
    const rawUrl = String(req.query.url || '').trim();
    const depth = Math.min(2, Math.max(1, Number(req.query.depth || 1)));
    if (!rawUrl) {
      res.status(400).json({ error: 'Missing url query parameter' });
      return;
    }
    try {
      const root = await fetchHtmlSafely(rawUrl);
      const firstPass = extractGrabberFiles(root.html, root.url);
      const combinedMap = new Map<string, (typeof firstPass.files)[number]>();
      for (const f of firstPass.files) {
        combinedMap.set(f.url, f);
      }
      let pagesScanned = 1;
      if (depth >= 2 && firstPass.sameHostLinks.length > 0) {
        const subLinks = firstPass.sameHostLinks.slice(0, 4);
        const results = await Promise.allSettled(subLinks.map((u) => fetchHtmlSafely(u)));
        for (const r of results) {
          if (r.status === 'fulfilled') {
            pagesScanned++;
            const sub = extractGrabberFiles(r.value.html, r.value.url);
            for (const f of sub.files) {
              if (!combinedMap.has(f.url)) combinedMap.set(f.url, f);
            }
          }
        }
      }
      res.json({
        url: root.url,
        pagesScanned,
        files: Array.from(combinedMap.values()),
      });
    } catch (err) {
      res.status(502).json({ error: err instanceof Error ? err.message : 'Unable to scan page' });
    }
  });

  if (process.env.NODE_ENV === 'production') {
    const distPath = path.resolve(__dirname, 'dist');
    app.use(express.static(distPath));
    app.get('*', (_req, res) => {
      res.sendFile(path.join(distPath, 'index.html'));
    });
  } else {
    const { createServer: createViteServer } = await import('vite');
    const vite = await createViteServer({
      server: {
        middlewareMode: true,
        hmr: false,
        watch: {
          ignored: [
            '**/android_repo/**',
            '**/phase1_changed_files/**',
            '**/phase1_changed_files.zip',
            '**/repomix-output-*.md',
          ],
        },
      },
      appType: 'spa',
    });
    app.use(vite.middlewares);
  }

  app.listen(PORT, HOST, () => {
    console.log(`Clint Browser Web listening on http://${HOST}:${PORT}`);
  });
}

startServer().catch((err) => {
  console.error('Failed to start server:', err);
  process.exit(1);
});
