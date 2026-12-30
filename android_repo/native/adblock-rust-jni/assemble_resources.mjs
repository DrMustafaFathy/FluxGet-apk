import fs from 'node:fs';
import path from 'node:path';
import { pathToFileURL } from 'node:url';

// Pure Node.js ESM assembler for Brave's adblock-rust (zero native/Rust build needed).
// Usage: node assemble_resources.mjs <brave-resources.json|-> <uBlock-dir> <out-resources.json>
const [braveDistPath, ublockDir, outPath] = process.argv.slice(2);
if (!braveDistPath || !ublockDir || !outPath) {
  console.error('Usage: node assemble_resources.mjs <brave-resources.json|-> <uBlock-dir> <out-resources.json>');
  process.exit(1);
}

function findExisting(candidates) {
  for (const p of candidates) {
    if (fs.existsSync(p)) return p;
  }
  return null;
}

const warDir = findExisting([path.join(ublockDir, 'src', 'web_accessible_resources')]);
const jsDir = findExisting([path.join(ublockDir, 'src', 'js')]);
const redirectJs = jsDir ? findExisting([path.join(jsDir, 'redirect-resources.js')]) : null;
const scriptletsDir = jsDir ? findExisting([path.join(jsDir, 'resources')]) : null;
const scriptletsJs = scriptletsDir ? findExisting([path.join(scriptletsDir, 'scriptlets.js')]) : null;

if (!warDir || !redirectJs || !scriptletsJs) {
  console.error('Missing uBlock Origin source files:', { warDir, redirectJs, scriptletsJs });
  process.exit(1);
}

// Mirrors brave/adblock-rust MimeType::from_extension().
function mimeFromName(resourceName) {
  const dot = resourceName.lastIndexOf('.');
  if (dot === -1) return 'text/plain';
  switch (resourceName.slice(dot + 1).toLowerCase()) {
    case 'css': return 'text/css';
    case 'gif': return 'image/gif';
    case 'html': return 'text/html';
    case 'js': return 'application/javascript';
    case 'json': return 'application/json';
    case 'mp3': return 'audio/mp3';
    case 'mp4': return 'video/mp4';
    case 'png': return 'image/png';
    case 'txt': return 'text/plain';
    case 'xml': return 'text/xml';
    default: return 'application/octet-stream';
  }
}

async function importWithTempEsmPackage(dir, entryFile) {
  const pkgPath = path.join(dir, 'package.json');
  const created = !fs.existsSync(pkgPath);
  if (created) {
    fs.writeFileSync(pkgPath, JSON.stringify({ type: 'module' }));
  }
  try {
    return await import(pathToFileURL(entryFile).href);
  } finally {
    if (created) {
      fs.rmSync(pkgPath, { force: true });
    }
  }
}

// 1. Assemble redirect surrogates directly from uBlock's redirect-resources.js ES module.
const redirectMod = await importWithTempEsmPackage(jsDir, redirectJs);
const redirectMap = redirectMod.default;
if (!(redirectMap instanceof Map)) {
  console.error('ERROR: uBlock redirect-resources.js did not export a default Map.');
  process.exit(1);
}

const uboRedirects = [];
let skippedParamRedirects = 0;
for (const [name, props] of redirectMap.entries()) {
  if (props && Array.isArray(props.params) && props.params.length > 0) {
    skippedParamRedirects += 1;
    continue;
  }
  const filePath = path.join(warDir, name);
  if (!fs.existsSync(filePath) || !fs.statSync(filePath).isFile()) {
    console.warn(`Skipping missing web_accessible_resource: ${name}`);
    continue;
  }
  const mime = mimeFromName(name);
  let bytes = fs.readFileSync(filePath);
  if (mime === 'application/javascript' || mime === 'text/html' || mime === 'text/plain') {
    bytes = Buffer.from(bytes.toString('utf8').replace(/\r/g, ''), 'utf8');
  }
  const aliases = [];
  if (typeof props?.alias === 'string' && props.alias.length > 0) {
    aliases.push(props.alias);
  } else if (Array.isArray(props?.alias)) {
    for (const a of props.alias) {
      if (typeof a === 'string' && a.length > 0) aliases.push(a);
    }
  }
  uboRedirects.push({
    name,
    aliases,
    kind: { mime },
    content: bytes.toString('base64'),
  });
}
console.log(`Loaded ${uboRedirects.length} uBlock Origin redirect resources (skipped ${skippedParamRedirects} parameterized).`);

// 2. Load modern ES-module scriptlets directly from gorhill/uBlock/src/js/resources/scriptlets.js
const scriptletsMod = await importWithTempEsmPackage(scriptletsDir, scriptletsJs);
const builtinScriptlets = Array.isArray(scriptletsMod.builtinScriptlets) ? scriptletsMod.builtinScriptlets : [];
console.log(`Loaded ${builtinScriptlets.length} raw builtinScriptlets from uBlock Origin.`);

const uboScriptlets = [];
let trustedCount = 0;
let skippedInvalid = 0;
for (const entry of builtinScriptlets) {
  if (!entry || !entry.name || typeof entry.fn !== 'function') {
    skippedInvalid += 1;
    continue;
  }
  const isFn = entry.name.endsWith('.fn');
  const source = entry.fn.toString();
  const resource = {
    name: entry.name,
    aliases: Array.isArray(entry.aliases) ? entry.aliases.filter((a) => typeof a === 'string' && a.length > 0) : [],
    kind: { mime: isFn ? 'fn/javascript' : 'application/javascript' },
    content: Buffer.from(source, 'utf8').toString('base64'),
  };
  if (Array.isArray(entry.dependencies) && entry.dependencies.length > 0) {
    resource.dependencies = entry.dependencies.filter((d) => typeof d === 'string' && d.length > 0);
  }
  // Gate trusted-only scriptlets behind PermissionMask(1) so only official built-in
  // uBlock Origin filter lists can invoke them (custom/untrusted lists stay at mask 0).
  if (entry.requiresTrust === true) {
    resource.permission = 1;
    trustedCount += 1;
  }
  uboScriptlets.push(resource);
}
console.log(`Converted ${uboScriptlets.length} uBlock Origin scriptlets/helpers (${trustedCount} trusted permission=1, ${skippedInvalid} invalid).`);

// 3. Load Brave custom resources (cookie consent, YouTube/Maps fixes, etc.).
let braveResources = [];
if (braveDistPath !== '-' && fs.existsSync(braveDistPath)) {
  braveResources = JSON.parse(fs.readFileSync(braveDistPath, 'utf8'));
  console.log(`Loaded ${braveResources.length} Brave custom resources.`);
}

// 4. Merge by canonical name (Brave custom overrides win on collision).
const byName = new Map();
for (const r of uboRedirects) {
  if (r && r.name) byName.set(r.name, r);
}
for (const r of uboScriptlets) {
  if (r && r.name) byName.set(r.name, r);
}
for (const r of braveResources) {
  if (r && r.name) byName.set(r.name, r);
}

// 5. Deduplicate aliases globally so adblock-rust InMemoryResourceStorage never rejects
//    a resource with AddResourceError::NameAlreadyAdded.
const claimedIdents = new Set(byName.keys());
const merged = [];
for (const r of byName.values()) {
  const cleanAliases = [];
  if (Array.isArray(r.aliases)) {
    for (const alias of r.aliases) {
      if (typeof alias === 'string' && alias.length > 0 && !claimedIdents.has(alias)) {
        claimedIdents.add(alias);
        cleanAliases.push(alias);
      }
    }
  }
  const out = {
    name: r.name,
    aliases: cleanAliases,
    kind: r.kind,
    content: r.content,
  };
  if (Array.isArray(r.dependencies) && r.dependencies.length > 0) {
    out.dependencies = r.dependencies;
  }
  if (typeof r.permission === 'number' && r.permission !== 0) {
    out.permission = r.permission;
  }
  merged.push(out);
}

console.log(`Merged total: ${merged.length} unique resources.`);

// 6. Validate dependencies, function headers, and core anti-adblock / popup resources.
const missingDeps = [];
const badFnHeaders = [];
for (const r of merged) {
  if (Array.isArray(r.dependencies)) {
    for (const dep of r.dependencies) {
      if (!byName.has(dep)) missingDeps.push(`${r.name} -> ${dep}`);
    }
  }
  if (r.kind?.mime === 'application/javascript' && r.dependencies) {
    const decoded = Buffer.from(r.content, 'base64').toString('utf8');
    if (!/^function\s+[^\(\)\{\}\s]+\s*\(/.test(decoded)) {
      badFnHeaders.push(r.name);
    }
  }
}
if (missingDeps.length > 0) {
  console.error('ERROR: Unresolved scriptlet dependencies:', missingDeps);
  process.exit(1);
}
if (badFnHeaders.length > 0) {
  console.error('ERROR: Injectable scriptlets missing standard function header for adblock-rust:', badFnHeaders);
  process.exit(1);
}

const requiredResources = [
  'nowoif.js',
  'prevent-window-open.js',
  'set-constant.js',
  'set.js',
  'abort-on-property-read.js',
  'aopr.js',
  'prevent-addEventListener.js',
  'aeld.js',
  'noop.js',
];
const presentResources = requiredResources.filter((n) => claimedIdents.has(n));
const missingResources = requiredResources.filter((n) => !claimedIdents.has(n));
console.log('Core uBlock resource check:', {
  uboRedirectsCount: uboRedirects.length,
  uboScriptletsCount: uboScriptlets.length,
  braveCount: braveResources.length,
  presentResources,
  missingResources,
});

if (uboRedirects.length < 30 || uboScriptlets.length < 80 || missingResources.length > 0) {
  console.error('ERROR: Missing core uBlock Origin resources:', missingResources);
  process.exit(1);
}

fs.mkdirSync(path.dirname(outPath), { recursive: true });
fs.writeFileSync(outPath, JSON.stringify(merged));
const stat = fs.statSync(outPath);
console.log(`Wrote ${outPath} (${(stat.size / (1024 * 1024)).toFixed(2)} MB, ${merged.length} resources).`);
