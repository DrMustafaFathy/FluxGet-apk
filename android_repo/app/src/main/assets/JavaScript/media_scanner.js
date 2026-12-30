(function () {
  if (window.__fluxgetMediaScan) return;
  var bridge = window.FluxGetMediaBridge;
  if (!bridge) return;
  var stringify = JSON.stringify;
  var mediaScan = (function () {
    function shadowOf(el) {
      try { return el.shadowRoot || null; } catch (e) { return null; }
    }

    var EXT = "mp4|m4v|webm|mkv|mov|3gp|3g2|flv|avi|wmv|m3u8|mpd|mp3|m4a|aac|ogg|oga|opus|flac|wav|weba|vtt|srt|ass|ssa|ttml";
    var SUB_EXT = /\.(vtt|srt|ass|ssa|ttml)$/i;
    var AUDIO_EXT = /\.(mp3|m4a|aac|oga|opus|flac|wav|weba)$/i;
    var MEDIA_EXT_NO_SUB = "mp4|m4v|webm|mkv|mov|3gp|3g2|flv|avi|wmv|m3u8|mpd|mp3|m4a|aac|ogg|oga|opus|flac|wav|weba";
    var PATH_RE = new RegExp("\\.(" + EXT + ")$", "i");
    var ABS_RE = new RegExp("https?://[^\\s\"'<>()\\[\\]{}|^`\\\\]+?\\.(?:" + MEDIA_EXT_NO_SUB + ")(?:[?#][^\\s\"'<>()\\[\\]{}|^`\\\\]*)?(?=[\\s\"'<>()\\[\\]{}|^`\\\\,;]|$)", "gi");
    var QUOTED_RE = new RegExp("[\"']((?:\\.{0,2}/)?[^\\s\"'<>()\\[\\]{}|^`\\\\:]{1,1024}?\\.(?:" + MEDIA_EXT_NO_SUB + ")(?:\\?[^\\s\"'<>\\\\]*)?)[\"']", "gi");
    var FB_STUB_RE = /(\/captions\/empty|\/subtitles\/empty|\/api\/graphql|\/ajax\/|\/logging|placeholder|auto_caption_stub|dummy)/i;
    var LABEL_ATTRS = ["label", "data-label", "title", "res", "data-res", "size", "data-size", "data-quality", "quality", "data-title"];
    var DATA_SELECTOR = "[data-setup],[data-config],[data-video],[data-videos],[data-sources],[data-src],[data-file],[data-url],[data-hls],[data-mp4],[data-stream],[data-source],[data-video-src],[data-video-url],[data-media],[data-mp4-url],[data-hls-url],[data-dash],[flashvars]";
    var META_SELECTOR = "meta[property^='og:video'],meta[property^='og:audio'],meta[name^='twitter:player:stream'],meta[itemprop='contentUrl'],meta[itemprop='embedUrl'],link[itemprop='contentUrl'],link[rel='preload'][as='video'],link[rel='preload'][as='audio'],link[rel='preload'][as='fetch']";
    var MAX_ITEMS = 120;
    var MAX_SCRIPT_CHARS = 4 * 1024 * 1024;
    var sent = new Set();
    var scannedScripts = new WeakSet();
    var active = false;
    var observer = null;
    var timer = 0;
    var sentCount = 0;
    var activeTimer = 0;
    var lastSpaUrl = "";
    var lastActiveSig = "";
    var lastActiveVideoEl = null;
    var spaHooked = false;

    function isFacebookHost() {
      var h = (location.hostname || "").toLowerCase();
      return h === "facebook.com" || h.endsWith(".facebook.com") || h === "fb.watch" || h.endsWith(".fb.watch") || h === "fb.com" || h.endsWith(".fb.com");
    }

    function isTikTokHost() {
      var h = (location.hostname || "").toLowerCase();
      return h === "tiktok.com" || h.endsWith(".tiktok.com");
    }

    var sentInlineDash = new Set();

    function absolute(u) {
      if (!u) return null;
      var s = String(u).trim();
      if (!s || s.length > 4096) return null;
      if (/^(blob|data|javascript|mediasource|about):/i.test(s)) return null;
      try {
        var r = new URL(s, document.baseURI);
        return r.protocol === "http:" || r.protocol === "https:" ? r.href.split("#")[0] : null;
      } catch (e) { return null; }
    }

    function hasMediaPath(u) {
      try { return PATH_RE.test(new URL(u).pathname); } catch (e) { return false; }
    }

    function kindOf(u, hint) {
      if (hint) return hint;
      var p = "";
      try { p = new URL(u).pathname; } catch (e) {}
      if (SUB_EXT.test(p)) return "s";
      if (AUDIO_EXT.test(p)) return "a";
      return "";
    }

    function cleanLabel(v) {
      if (v === null || v === undefined) return "";
      var s = String(v).replace(/\s+/g, " ").trim();
      if (/^\d{3,4}$/.test(s)) s += "p";
      return s.length > 40 ? "" : s;
    }

    var GENERIC_TITLE_RE = /^(?:facebook|fb|watch|reels?|videos?|home|play|pause|mute|unmute|muted|fullscreen|exit fullscreen|video player|media player|audio player|loading\.{0,3}|untitled|document|about:blank|instagram|tiktok|twitter|x|youtube|shorts|original audio|see more|see less|follow|following|like|liked|comment|comments|share|save|more|live|hd|sd|ad|sponsored|suggested for you)$/i;
    var NOTIF_PREFIX_RE = /^\(\d+\+?\)\s*/;
    var SITE_SUFFIX_RE = /\s+(?:[|\-–—•·]\s*(?:facebook|facebook watch|reels?|instagram|tiktok|youtube|twitter|x|vimeo|dailymotion|reddit|twitch)|on\s+(?:facebook|instagram|tiktok|x|twitter))\s*$/i;
    var STAT_ONLY_RE = /^(?:[\d.,]+[kmbt]?|\d+\s*[smhdwy]|just now|yesterday|today|\d+:\d+(?::\d+)?)$/i;

    function cleanTitle(v, stripSiteSuffix) {
      if (v === null || v === undefined) return "";
      var raw = String(v).replace(/[\u200B-\u200F\u202A-\u202E\u2066-\u2069\uFEFF]/g, " ");
      var lines = raw.split(/[\r\n]+/);
      var chosen = "";
      for (var i = 0; i < lines.length; i++) {
        var line = lines[i].replace(/\s+/g, " ").trim();
        if (!line) continue;
        line = line.replace(NOTIF_PREFIX_RE, "").trim();
        if (stripSiteSuffix) line = line.replace(SITE_SUFFIX_RE, "").trim();
        if (!line || line.length < 2) continue;
        if (GENERIC_TITLE_RE.test(line)) continue;
        if (STAT_ONLY_RE.test(line)) continue;
        if (/^https?:\/\//i.test(line)) continue;
        if (/^video\s+by\s+/i.test(line)) continue;
        chosen = line;
        break;
      }
      if (!chosen) return "";
      if (chosen.length > 120) {
        var cut = chosen.slice(0, 120);
        var lastSpace = cut.lastIndexOf(" ");
        chosen = (lastSpace >= 60 ? cut.slice(0, lastSpace) : cut).trim();
      }
      return chosen;
    }

    function readMetaContent(selector) {
      try {
        var el = document.querySelector(selector);
        return el ? (el.getAttribute("content") || "") : "";
      } catch (e) { return ""; }
    }

    function isNoiseAncestor(el, boundary) {
      var cur = el;
      while (cur && cur !== boundary && cur.nodeType === 1) {
        var tag = cur.tagName;
        if (tag === "BUTTON" || tag === "NAV" || tag === "HEADER" || tag === "FOOTER" || tag === "SCRIPT" || tag === "STYLE") {
          return true;
        }
        var role = (cur.getAttribute("role") || "").toLowerCase();
        if (role === "button" || role === "navigation" || role === "banner") return true;
        var aria = (cur.getAttribute("aria-label") || "").toLowerCase();
        if (aria && /(?:like|react|comment|share|menu|close|more options|search|notification|back|mute|unmute|pause|play|fullscreen|seek|volume|settings)/i.test(aria)) {
          return true;
        }
        cur = cur.parentElement;
      }
      return false;
    }

    function pickBestText(container, selectors, minLen, maxLen) {
      if (!container) return "";
      var fallbackShort = "";
      for (var i = 0; i < selectors.length; i++) {
        var nodes;
        try { nodes = container.querySelectorAll(selectors[i]); } catch (e) { continue; }
        for (var j = 0; j < nodes.length && j < 25; j++) {
          var n = nodes[j];
          if (isNoiseAncestor(n, container)) continue;
          if (n.tagName === "A" && selectors[i].indexOf("dir=") >= 0) continue;
          var txt = (n.textContent || "").trim();
          if (!txt || txt.length > maxLen) continue;
          var cleaned = cleanTitle(txt, false);
          if (!cleaned) continue;
          if (cleaned.length >= minLen) return cleaned;
          if (!fallbackShort && cleaned.length >= 4) fallbackShort = cleaned;
        }
      }
      return fallbackShort;
    }

    function extractFacebookCaption(videoEl) {
      var direct = cleanTitle(videoEl.getAttribute("aria-label") || "", false) ||
        cleanTitle(videoEl.getAttribute("title") || "", false);
      if (direct && direct.length >= 4) return direct;

      var specificSelectors = [
        "[data-ad-preview='message']",
        "[data-ad-comet-preview='message']",
        "[data-testid='post_message']",
        "[data-sigil='m-feed-story-body']",
        "[data-ft] p",
        "figcaption",
        "h1",
        "h2"
      ];
      var genericSelectors = ["div[dir='auto']", "span[dir='auto']"];

      var node = videoEl.parentElement;
      for (var depth = 0; node && node !== document.body && depth < 12; depth++) {
        var role = (node.getAttribute("role") || "").toLowerCase();
        var isCard = role === "article" || role === "dialog" || role === "main" ||
          node.hasAttribute("data-ft") || node.hasAttribute("data-sigil") || depth >= 4;
        if (isCard) {
          var found = pickBestText(node, specificSelectors, 4, 600);
          if (found) return found;
          if (role === "article" || role === "dialog" || depth >= 6) {
            found = pickBestText(node, genericSelectors, 8, 500);
            if (found) return found;
          }
          if (role === "article" || role === "dialog") break;
        }
        node = node.parentElement;
      }

      return cleanTitle(readMetaContent("meta[property='og:title']"), true) ||
        cleanTitle(readMetaContent("meta[property='og:description']"), true) ||
        cleanTitle(readMetaContent("meta[name='twitter:title']"), true) ||
        cleanTitle(readMetaContent("meta[name='description']"), true) ||
        cleanTitle(document.title, true);
    }

    function extractGeneralVideoTitle(videoEl) {
      var direct = cleanTitle(videoEl.getAttribute("data-title") || "", false) ||
        cleanTitle(videoEl.getAttribute("data-name") || "", false) ||
        cleanTitle(videoEl.getAttribute("aria-label") || "", false) ||
        cleanTitle(videoEl.getAttribute("title") || "", false);
      if (direct && direct.length >= 3) return direct;

      var localSelectors = [
        "figcaption",
        "[itemprop='name']",
        "h1",
        "h2",
        "[class*='video-title' i]",
        "[class*='video_title' i]",
        "[class*='caption' i]",
        "h3",
        "[class*='title' i]"
      ];
      var node = videoEl.parentElement;
      for (var depth = 0; node && node !== document.body && depth < 7; depth++) {
        var found = pickBestText(node, localSelectors, 3, 240);
        if (found) return found;
        var tag = node.tagName;
        if (tag === "FIGURE" || tag === "ARTICLE") break;
        node = node.parentElement;
      }

      var h1 = document.querySelector("h1");
      var h1Title = h1 ? cleanTitle(h1.textContent || "", false) : "";
      if (h1Title) return h1Title;

      return cleanTitle(readMetaContent("meta[property='og:title']"), true) ||
        cleanTitle(readMetaContent("meta[name='twitter:title']"), true) ||
        cleanTitle(readMetaContent("meta[itemprop='name']"), true) ||
        cleanTitle(readMetaContent("meta[property='og:description']"), true) ||
        cleanTitle(document.title, true);
    }

    function add(out, raw, hint, label, lang, fromTrack) {
      if (sentCount + out.length >= MAX_ITEMS) return;
      var u = absolute(raw);
      if (!u || u === location.href || sent.has(u)) return;
      var t = kindOf(u, hint);
      if (t === "s" && isFacebookHost() && FB_STUB_RE.test(u)) return;
      sent.add(u);
      var entry = { u: u, t: t, l: cleanLabel(label), g: lang ? String(lang).slice(0, 16) : "" };
      if (fromTrack === true) entry.tr = true;
      out.push(entry);
    }

    function normalize(text) {
      return text
        .replace(/\\u002[fF]/g, "/")
        .replace(/\\u0026/g, "&")
        .replace(/\\u003[dD]/g, "=")
        .replace(/\\\//g, "/")
        .replace(/&amp;/g, "&");
    }

    function scanText(out, text, quoted) {
      if (!text || text.indexOf(".") < 0) return;
      var t = normalize(text);
      var m;
      ABS_RE.lastIndex = 0;
      while ((m = ABS_RE.exec(t)) !== null) add(out, m[0], "", "", "");
      if (!quoted) return;
      QUOTED_RE.lastIndex = 0;
      while ((m = QUOTED_RE.exec(t)) !== null) {
        if (m[1].indexOf("/") >= 0) add(out, m[1], "", "", "");
      }
    }

    function labelOf(el) {
      for (var i = 0; i < LABEL_ATTRS.length; i++) {
        var v = el.getAttribute(LABEL_ATTRS[i]);
        if (v) return v;
      }
      return "";
    }

    function roots(full) {
      var list = [document];
      if (!full || !document.documentElement) return list;
      var all = document.querySelectorAll("*");
      for (var i = 0; i < all.length; i++) {
        var sr = shadowOf(all[i]);
        if (sr) list.push(sr);
      }
      return list;
    }

    function scanMediaElements(out, root) {
      var media = root.querySelectorAll("video,audio");
      for (var i = 0; i < media.length; i++) {
        var el = media[i];
        var hint = el.tagName === "AUDIO" ? "a" : "";
        add(out, el.getAttribute("src"), hint, labelOf(el), "");
        add(out, el.currentSrc, hint, labelOf(el), "");
        add(out, el.getAttribute("data-src"), hint, labelOf(el), "");
      }
      var sources = root.querySelectorAll("source");
      for (var j = 0; j < sources.length; j++) {
        var s = sources[j];
        var parent = s.parentElement ? s.parentElement.tagName : "";
        if (parent === "PICTURE") continue;
        var type = (s.getAttribute("type") || "").toLowerCase();
        var sh = parent === "AUDIO" || type.indexOf("audio/") === 0 ? "a" : "";
        add(out, s.getAttribute("src"), sh, labelOf(s), "");
        add(out, s.getAttribute("data-src"), sh, labelOf(s), "");
      }
      var tracks = root.querySelectorAll("track");
      for (var k = 0; k < tracks.length; k++) {
        var tr = tracks[k];
        var kind = (tr.getAttribute("kind") || "subtitles").toLowerCase();
        if (kind !== "subtitles" && kind !== "captions") continue;
        add(out, tr.getAttribute("src"), "s", tr.getAttribute("label"), tr.getAttribute("srclang"), true);
      }
    }

    function scanLinks(out, root) {
      var links = root.querySelectorAll("a[href]");
      for (var i = 0; i < links.length; i++) {
        var href = absolute(links[i].getAttribute("href"));
        if (href && hasMediaPath(href)) add(out, href, "", "", "");
      }
      var metas = root.querySelectorAll(META_SELECTOR);
      for (var j = 0; j < metas.length; j++) {
        var v = metas[j].getAttribute("content") || metas[j].getAttribute("href");
        var u = absolute(v);
        if (!u) continue;
        var prop = (metas[j].getAttribute("property") || metas[j].getAttribute("name") || metas[j].getAttribute("as") || "").toLowerCase();
        if (hasMediaPath(u) || prop.indexOf("stream") >= 0 || prop === "video" || prop === "audio" ||
            prop === "og:video" || prop === "og:video:url" || prop === "og:video:secure_url" ||
            prop === "og:audio" || prop === "og:audio:url" || prop === "og:audio:secure_url") {
          add(out, u, prop.indexOf("audio") >= 0 ? "a" : "", "", "");
        }
      }
      var embeds = root.querySelectorAll("embed[src],object[data],param[value]");
      for (var k = 0; k < embeds.length; k++) {
        var e = embeds[k];
        var val = e.getAttribute("src") || e.getAttribute("data") || e.getAttribute("value") || "";
        scanText(out, val, false);
        var abs = absolute(val);
        if (abs && hasMediaPath(abs)) add(out, abs, "", "", "");
      }
    }

    function scanDataAttributes(out, root) {
      var els = root.querySelectorAll(DATA_SELECTOR);
      for (var i = 0; i < els.length && i < 500; i++) {
        var attrs = els[i].attributes;
        for (var j = 0; j < attrs.length; j++) {
          var name = attrs[j].name;
          if (name.indexOf("data-") !== 0 && name !== "flashvars") continue;
          var value = attrs[j].value;
          if (!value || value.length > 200000) continue;
          scanText(out, value, true);
          var abs = /^[\w./-]/.test(value) && value.indexOf(" ") < 0 ? absolute(value) : null;
          if (abs && hasMediaPath(abs)) add(out, abs, "", labelOf(els[i]), "");
        }
      }
    }

    function scanScripts(out) {
      var scripts = document.querySelectorAll("script:not([src])");
      var budget = MAX_SCRIPT_CHARS;
      for (var i = 0; i < scripts.length && budget > 0; i++) {
        var s = scripts[i];
        if (scannedScripts.has(s)) continue;
        var type = (s.getAttribute("type") || "").toLowerCase();
        if (type && type.indexOf("javascript") < 0 && type.indexOf("json") < 0 && type !== "module" && type.indexOf("text/x-") !== 0) continue;
        var text = s.textContent || "";
        if (!text) continue;
        scannedScripts.add(s);
        if (text.length > budget) text = text.slice(0, budget);
        budget -= text.length;
        scanText(out, text, true);
      }
    }

    function addRich(out, raw, opts) {
      if (sentCount + out.length >= MAX_ITEMS) return;
      var u = absolute(raw);
      if (!u || u === location.href || sent.has(u)) return;
      sent.add(u);
      var entry = { u: u, t: opts.t || "v", l: cleanLabel(opts.l), g: opts.g ? String(opts.g).slice(0, 16) : "" };
      if (opts.w > 0) entry.w = opts.w | 0;
      if (opts.h > 0) entry.h = opts.h | 0;
      if (opts.bw > 0) entry.bw = Math.round(opts.bw);
      if (opts.sz > 0) entry.sz = Math.round(opts.sz);
      if (opts.c) entry.c = String(opts.c).slice(0, 64);
      if (opts.m) entry.m = String(opts.m).slice(0, 64);
      if (opts.fmt) entry.fmt = String(opts.fmt).slice(0, 16);
      if (opts.ha === true || opts.ha === false) entry.ha = opts.ha;
      if (opts.grp) entry.grp = String(opts.grp).slice(0, 2048);
      if (opts.vid) entry.vid = String(opts.vid).slice(0, 64);
      out.push(entry);
    }

    function extractCurrentFbVideoId() {
      var href = location.href || "";
      var m = href.match(/[?&]v=(\d{5,})/) || href.match(/\/(?:reels?|videos?|watch)\/(\d{5,})/);
      return m ? m[1] : "";
    }

    function unescapeJsonString(raw) {
      var s = raw;
      try { s = JSON.parse('"' + raw + '"'); } catch (e) {
        s = raw
          .replace(/\\u003[cC]/g, "<")
          .replace(/\\u003[eE]/g, ">")
          .replace(/\\u002[fF]/g, "/")
          .replace(/\\u0026/g, "&")
          .replace(/\\u003[dD]/g, "=")
          .replace(/\\u0022/g, '"')
          .replace(/\\"/g, '"')
          .replace(/\\\//g, "/")
          .replace(/\\n/g, "\n")
          .replace(/\\r/g, "")
          .replace(/\\t/g, " ");
      }
      if (typeof s === "string" && s.indexOf("\\u003") >= 0) {
        s = s
          .replace(/\\u003[cC]/g, "<")
          .replace(/\\u003[eE]/g, ">")
          .replace(/\\u002[fF]/g, "/")
          .replace(/\\u0026/g, "&")
          .replace(/\\u003[dD]/g, "=")
          .replace(/\\u0022/g, '"')
          .replace(/\\"/g, '"')
          .replace(/\\\//g, "/");
      }
      if (typeof s === "string" && s.indexOf("&lt;MPD") >= 0) {
        s = s
          .replace(/&lt;/g, "<")
          .replace(/&gt;/g, ">")
          .replace(/&quot;/g, '"')
          .replace(/&amp;/g, "&");
      }
      return s;
    }

    function countRepresentations(xml) {
      if (!xml) return 0;
      var matches = xml.match(/<Representation\b/g);
      return matches ? matches.length : 0;
    }

    function sendInlineDash(xml, vid) {
      if (!xml || xml.indexOf("<MPD") < 0 || xml.indexOf("<Representation") < 0) return;
      if (typeof bridge.reportInlineDash !== "function") return;
      var key = (vid || "") + ":" + xml.length + ":" + xml.slice(0, 96) + ":" + xml.slice(-64);
      if (sentInlineDash.has(key)) return;
      sentInlineDash.add(key);
      try {
        bridge.reportInlineDash(stringify({ f: location.href, ua: navigator.userAgent, xml: xml, vid: vid || "" }));
      } catch (e) {}
    }

    function nearestVideoIdWindow(text, videoId, matchPos) {
      // Find the closest occurrence of videoId before or just after matchPos inside a multi-video JSON script.
      var bestDist = 1e9;
      var idx = text.indexOf(videoId);
      while (idx >= 0) {
        var dist = Math.abs(idx - matchPos);
        if (dist < bestDist) bestDist = dist;
        if (idx > matchPos + 4000) break;
        idx = text.indexOf(videoId, idx + videoId.length);
      }
      return bestDist;
    }

    function scanFacebookScripts(out) {
      var videoId = extractCurrentFbVideoId();
      var scripts = document.querySelectorAll("script:not([src])");
      var budget = MAX_SCRIPT_CHARS;
      var fallbackManifests = [];
      var fallbackProgressive = [];
      var idManifests = [];
      var idProgressive = [];
      var dashRe = /"(?:dash_manifest|dash_manifest_xml_string|dash_manifest_xml|dashManifest|manifest_xml|xml_manifest)"\s*:\s*"((?:\\.|[^"\\]){80,})"/g;
      var progRe = /"(playable_url_quality_hd|browser_native_hd_url|hd_src_no_ratelimit|hd_src|playable_url|browser_native_sd_url|sd_src_no_ratelimit|sd_src|progressive_url)"\s*:\s*"(https?:[^"\\]*(?:\\.[^"\\]*)*)"/g;
      var matchedAnyForId = false;

      function extractFromText(text, targetProg, targetDash, matchVid) {
        var m;
        dashRe.lastIndex = 0;
        while ((m = dashRe.exec(text)) !== null) {
          var xml = unescapeJsonString(m[1]);
          if (xml && xml.indexOf("<MPD") >= 0 && xml.indexOf("<Representation") >= 0) {
            if (matchVid) {
              var dDist = nearestVideoIdWindow(text, matchVid, m.index);
              if (dDist <= 12000) targetDash.push({ xml: xml, dist: dDist });
            } else {
              targetDash.push({ xml: xml, dist: 0 });
            }
          }
        }
        progRe.lastIndex = 0;
        while ((m = progRe.exec(text)) !== null) {
          var key = m[1];
          var rawUrl = unescapeJsonString(m[2]);
          if (!rawUrl || FB_STUB_RE.test(rawUrl)) continue;
          var isHd = key.indexOf("hd") >= 0;
          var entry = { u: rawUrl, l: isHd ? "HD" : (key.indexOf("progressive") >= 0 ? "" : "SD") };
          if (matchVid) {
            var pDist = nearestVideoIdWindow(text, matchVid, m.index);
            if (pDist <= 16000) {
              entry.dist = pDist;
              targetProg.push(entry);
            }
          } else {
            targetProg.push(entry);
          }
        }
      }

      for (var i = 0; i < scripts.length && budget > 0; i++) {
        var s = scripts[i];
        if (scannedScripts.has(s)) continue;
        var text = s.textContent || "";
        if (!text) continue;
        if (text.indexOf("dash_manifest") < 0 && text.indexOf("dashManifest") < 0 &&
            text.indexOf("manifest_xml") < 0 && text.indexOf("playable_url") < 0 &&
            text.indexOf("browser_native_") < 0 && text.indexOf("hd_src") < 0 &&
            text.indexOf("sd_src") < 0 && text.indexOf("progressive_url") < 0) {
          continue;
        }
        scannedScripts.add(s);
        if (text.length > budget) text = text.slice(0, budget);
        budget -= text.length;
        if (videoId && text.indexOf(videoId) >= 0) {
          var curDash = [];
          var curProg = [];
          extractFromText(text, curProg, curDash, videoId);
          if (curDash.length || curProg.length) {
            matchedAnyForId = true;
            for (var d = 0; d < curDash.length; d++) idManifests.push(curDash[d]);
            for (var p = 0; p < curProg.length; p++) idProgressive.push(curProg[p]);
          } else {
            extractFromText(text, fallbackProgressive, fallbackManifests, "");
          }
        } else {
          extractFromText(text, fallbackProgressive, fallbackManifests, "");
        }
      }

      var stores = document.querySelectorAll("[data-store]");
      for (var st = 0; st < stores.length && st < 50; st++) {
        var val = stores[st].getAttribute("data-store") || "";
        if (!val || (val.indexOf("dash_manifest") < 0 && val.indexOf("playable_url") < 0 &&
            val.indexOf("hd_src") < 0 && val.indexOf("sd_src") < 0 && val.indexOf("src") < 0)) {
          continue;
        }
        extractFromText(val, fallbackProgressive, fallbackManifests, "");
      }

      if (matchedAnyForId) {
        if (idManifests.length) {
          idManifests.sort(function (a, b) {
            return (a.dist - b.dist) || (countRepresentations(b.xml) - countRepresentations(a.xml));
          });
          sendInlineDash(idManifests[0].xml, videoId);
        }
        idProgressive.sort(function (a, b) { return a.dist - b.dist; });
        for (var ip = 0; ip < idProgressive.length && ip < 6; ip++) {
          addRich(out, idProgressive[ip].u, { t: "v", l: idProgressive[ip].l, fmt: "MP4", ha: true, vid: videoId });
        }
      } else {
        if (fallbackManifests.length) {
          var bestXml = fallbackManifests[0].xml;
          var bestCount = countRepresentations(bestXml);
          for (var fm = 1; fm < fallbackManifests.length; fm++) {
            var c = countRepresentations(fallbackManifests[fm].xml);
            if (c > bestCount) {
              bestCount = c;
              bestXml = fallbackManifests[fm].xml;
            }
          }
          sendInlineDash(bestXml, "");
        }
        for (var fp = 0; fp < fallbackProgressive.length && fp < 6; fp++) {
          addRich(out, fallbackProgressive[fp].u, { t: "v", l: fallbackProgressive[fp].l, fmt: "MP4", ha: true });
        }
      }
    }

    function firstTikTokUrl(addr) {
      if (!addr) return "";
      if (typeof addr === "string") return addr;
      var list = addr.UrlList || addr.urlList || addr.url_list;
      if (list && list.length) {
        for (var i = 0; i < list.length; i++) {
          if (typeof list[i] === "string" && /^https?:\/\//i.test(list[i])) return list[i];
        }
      }
      return "";
    }

    function collectTikTokVideo(out, videoObj) {
      if (!videoObj || typeof videoObj !== "object") return;
      var bitrateInfo = videoObj.bitrateInfo;
      if (Array.isArray(bitrateInfo)) {
        for (var i = 0; i < bitrateInfo.length; i++) {
          var bi = bitrateInfo[i];
          if (!bi || typeof bi !== "object") continue;
          var addr = bi.PlayAddr || bi.playAddr || {};
          var u = firstTikTokUrl(addr);
          if (!u) continue;
          var w = Number(addr.Width || addr.width || videoObj.width || 0) || 0;
          var h = Number(addr.Height || addr.height || videoObj.height || 0) || 0;
          var sz = Number(addr.DataSize || addr.dataSize || 0) || 0;
          var bw = Number(bi.Bitrate || bi.bitrate || 0) || 0;
          var codec = String(bi.CodecType || bi.codecType || "").trim();
          var gear = String(bi.GearName || bi.gearName || "").trim();
          var label = h > 0 ? (h + "p" + (codec ? " " + codec : "")) : (gear || (bi.QualityType ? "Q" + bi.QualityType : ""));
          addRich(out, u, {
            t: "v",
            l: label,
            w: w,
            h: h,
            bw: bw,
            sz: sz,
            c: codec,
            fmt: "MP4",
            ha: true
          });
        }
      }
      var playUrl = firstTikTokUrl(videoObj.playAddr);
      if (playUrl) {
        var pw = Number(videoObj.width || 0) || 0;
        var ph = Number(videoObj.height || 0) || 0;
        addRich(out, playUrl, { t: "v", l: ph > 0 ? ph + "p" : "Default", w: pw, h: ph, fmt: "MP4", ha: true });
      }
      var dlUrl = firstTikTokUrl(videoObj.downloadAddr);
      if (dlUrl) {
        addRich(out, dlUrl, { t: "v", l: "Download", w: Number(videoObj.width || 0) || 0, h: Number(videoObj.height || 0) || 0, fmt: "MP4", ha: true });
      }
    }

    function scanTikTokScripts(out) {
      var univ = document.getElementById("__UNIVERSAL_DATA_FOR_REHYDRATION__");
      if (univ && !scannedScripts.has(univ)) {
        var uText = univ.textContent || "";
        if (uText && uText.length <= MAX_SCRIPT_CHARS) {
          scannedScripts.add(univ);
          try {
            var uData = JSON.parse(uText);
            var scope = uData && uData.__DEFAULT_SCOPE__;
            var detail = scope && scope["webapp.video-detail"];
            var itemStruct = detail && detail.itemInfo && detail.itemInfo.itemStruct;
            if (itemStruct && itemStruct.video) collectTikTokVideo(out, itemStruct.video);
          } catch (e) {}
        }
      }
      var sigi = document.getElementById("SIGI_STATE");
      if (sigi && !scannedScripts.has(sigi)) {
        var sText = sigi.textContent || "";
        if (sText && sText.length <= MAX_SCRIPT_CHARS) {
          scannedScripts.add(sigi);
          try {
            var sData = JSON.parse(sText);
            var mod = sData && sData.ItemModule;
            if (mod && typeof mod === "object") {
              var idMatch = (location.href || "").match(/\/video\/(\d{5,})/);
              var keys = idMatch && mod[idMatch[1]] ? [idMatch[1]] : Object.keys(mod).slice(0, 1);
              for (var k = 0; k < keys.length; k++) {
                var item = mod[keys[k]];
                if (item && item.video) collectTikTokVideo(out, item.video);
              }
            }
          } catch (e) {}
        }
      }
    }

    function readProp(obj, name) {
      try { return obj ? obj[name] : undefined; } catch (e) { return undefined; }
    }

    function scanPlayerList(out, list) {
      var n = Math.min(readProp(list, "length") || 0, 50);
      for (var i = 0; i < n; i++) {
        var item = readProp(list, i);
        if (!item) continue;
        var file = readProp(item, "file") || readProp(item, "src") || readProp(item, "url");
        if (typeof file === "string") add(out, file, "", readProp(item, "label") || readProp(item, "res") || readProp(item, "size") || readProp(item, "quality"), "");
        var sources = readProp(item, "sources");
        if (sources) scanPlayerList(out, sources);
        var tracks = readProp(item, "tracks");
        var tn = Math.min(readProp(tracks, "length") || 0, 50);
        for (var j = 0; j < tn; j++) {
          var tr = readProp(tracks, j);
          var tk = String(readProp(tr, "kind") || "captions").toLowerCase();
          if (tk !== "captions" && tk !== "subtitles") continue;
          var tf = readProp(tr, "file") || readProp(tr, "src");
          if (typeof tf === "string") add(out, tf, "s", readProp(tr, "label"), readProp(tr, "language") || readProp(tr, "srclang"), true);
        }
      }
    }

    function scanPlayers(out) {
      try {
        var jw = window.jwplayer;
        if (typeof jw === "function") {
          for (var i = 0; i < 10; i++) {
            var p = jw(i);
            if (!p || typeof p.getPlaylist !== "function") break;
            scanPlayerList(out, p.getPlaylist());
          }
        }
      } catch (e) {}
      try {
        var vjs = window.videojs;
        var players = vjs && typeof vjs.getPlayers === "function" ? vjs.getPlayers() : null;
        if (players) {
          var keys = Object.keys(players);
          for (var k = 0; k < keys.length && k < 10; k++) {
            var pl = players[keys[k]];
            if (!pl) continue;
            if (typeof pl.currentSources === "function") scanPlayerList(out, pl.currentSources());
            var opts = readProp(pl, "options_");
            if (opts) scanPlayerList(out, readProp(opts, "sources"));
          }
        }
      } catch (e) {}
      try {
        var plyr = readProp(window, "player");
        var src = plyr ? readProp(plyr, "source") : null;
        if (src && typeof src === "object") scanPlayerList(out, readProp(src, "sources"));
      } catch (e) {}
    }

    function report(out) {
      if (!out.length) return;
      sentCount += out.length;
      try { bridge.report(stringify({ f: location.href, ua: navigator.userAgent, items: out })); } catch (e) {}
    }

    function extractActiveFacebookVideoId(videoEl) {
      if (!isFacebookHost() || !videoEl) return "";
      var node = videoEl;
      for (var depth = 0; node && node !== document.body && depth < 12; depth++) {
        try {
          var attrId = node.getAttribute("data-video-id") || node.getAttribute("data-vid") || "";
          if (/^\d{5,}$/.test(attrId)) return attrId;
          if (depth >= 2 && depth <= 10) {
            var link = node.querySelector("a[href*='/reel/'],a[href*='/videos/'],a[href*='/watch/?v=']");
            if (link) {
              var href = link.getAttribute("href") || "";
              var m = href.match(/\/(?:reel|reels|videos)\/(\d{5,})/) || href.match(/[?&]v=(\d{5,})/);
              if (m && m[1]) return m[1];
            }
          }
        } catch (e) {}
        node = node.parentElement;
      }
      return extractCurrentFbVideoId() || "";
    }

    function reportActiveVideo() {
      if (window !== window.top || typeof bridge.reportActiveVideo !== "function") return;
      try {
        if (lastSpaUrl && location.href !== lastSpaUrl) notifySpaNavigation();
        var videos = document.querySelectorAll("video");
        if (!videos.length) return;
        var vw = window.innerWidth || document.documentElement.clientWidth || 1;
        var vh = window.innerHeight || document.documentElement.clientHeight || 1;
        var best = null;
        var bestScore = -1;
        for (var i = 0; i < videos.length; i++) {
          var v = videos[i];
          var rect = v.getBoundingClientRect();
          if (rect.width < 20 || rect.height < 20) continue;
          var visW = Math.max(0, Math.min(rect.right, vw) - Math.max(rect.left, 0));
          var visH = Math.max(0, Math.min(rect.bottom, vh) - Math.max(rect.top, 0));
          var visArea = visW * visH;
          var ratio = (rect.width * rect.height) > 0 ? visArea / (rect.width * rect.height) : 0;
          var playing = !v.paused && !v.ended && v.currentTime > 0 ? 1 : 0;
          var score = playing * 10000000 + ratio * 100000 + visArea * 0.01;
          if (score > bestScore) {
            bestScore = score;
            best = v;
          }
        }
        if (!best) return;
        var elementChanged = best !== lastActiveVideoEl;
        lastActiveVideoEl = best;
        var srcs = [];
        function pushSrc(val) {
          var u = absolute(val);
          if (u && srcs.indexOf(u) < 0) srcs.push(u);
        }
        pushSrc(best.currentSrc);
        pushSrc(best.getAttribute("src"));
        pushSrc(best.getAttribute("data-src"));
        var children = best.querySelectorAll("source");
        for (var j = 0; j < children.length; j++) {
          pushSrc(children[j].getAttribute("src"));
          pushSrc(children[j].getAttribute("data-src"));
        }
        var poster = absolute(best.getAttribute("poster")) || "";
        var title = isFacebookHost() ? extractFacebookCaption(best) : extractGeneralVideoTitle(best);
        var vid = extractActiveFacebookVideoId(best);
        var dur = (typeof best.duration === "number" && isFinite(best.duration) && best.duration > 0) ? best.duration : 0;
        var payload = {
          f: location.href,
          srcs: srcs,
          poster: poster,
          title: title,
          w: best.videoWidth || 0,
          h: best.videoHeight || 0,
          vid: vid,
          dur: dur
        };
        var sig = payload.f + "|" + vid + "|" + Math.round(dur) + "|" + srcs.join(",") + "|" + poster + "|" + title + "|" + payload.w + "x" + payload.h;
        if (sig === lastActiveSig) return;
        lastActiveSig = sig;
        bridge.reportActiveVideo(stringify(payload));
        if (isFacebookHost() && elementChanged) {
          schedule(250, true);
        }
      } catch (e) {}
    }

    function scheduleActiveVideo(delay) {
      if (window !== window.top || activeTimer) return;
      activeTimer = setTimeout(function () {
        activeTimer = 0;
        reportActiveVideo();
      }, delay);
    }

    function notifySpaNavigation() {
      var href = location.href;
      if (!href || href === lastSpaUrl) return;
      lastSpaUrl = href;
      sent.clear();
      sentInlineDash.clear();
      scannedScripts = new WeakSet();
      sentCount = 0;
      lastActiveSig = "";
      lastActiveVideoEl = null;
      try {
        if (typeof bridge.onSpaNavigation === "function") bridge.onSpaNavigation(href);
      } catch (e) {}
      schedule(600, true);
      scheduleActiveVideo(700);
    }

    function hookSpaNavigation() {
      if (spaHooked) return;
      spaHooked = true;
      lastSpaUrl = location.href;
      try {
        var origPush = history.pushState;
        if (typeof origPush === "function") {
          history.pushState = function () {
            var res = origPush.apply(this, arguments);
            notifySpaNavigation();
            return res;
          };
        }
        var origReplace = history.replaceState;
        if (typeof origReplace === "function") {
          history.replaceState = function () {
            var res = origReplace.apply(this, arguments);
            notifySpaNavigation();
            return res;
          };
        }
      } catch (e) {}
      window.addEventListener("popstate", notifySpaNavigation, true);
    }

    function scan(full) {
      if (!document.documentElement || sentCount >= MAX_ITEMS) return;
      var out = [];
      try {
        var list = roots(full);
        for (var i = 0; i < list.length; i++) {
          scanMediaElements(out, list[i]);
          scanLinks(out, list[i]);
          scanDataAttributes(out, list[i]);
        }
        if (isFacebookHost()) {
          scanFacebookScripts(out);
        } else {
          if (isTikTokHost()) scanTikTokScripts(out);
          scanScripts(out);
        }
        scanPlayers(out);
      } catch (e) {}
      report(out);
      reportActiveVideo();
    }

    function schedule(delay, full) {
      if (timer) return;
      timer = setTimeout(function () {
        timer = 0;
        scan(full);
      }, delay);
    }

    function watch() {
      if (observer || !document.documentElement) return;
      observer = new MutationObserver(function (records) {
        for (var i = 0; i < records.length; i++) {
          var r = records[i];
          if (r.type === "attributes" || r.addedNodes.length) {
            schedule(1500, false);
            scheduleActiveVideo(500);
            return;
          }
        }
      });
      observer.observe(document.documentElement, {
        childList: true,
        subtree: true,
        attributes: true,
        attributeFilter: ["src", "data-src", "href"]
      });
      document.addEventListener("loadstart", function () { schedule(500, false); }, true);
      ["play", "playing", "loadedmetadata"].forEach(function (ev) {
        document.addEventListener(ev, function () { scheduleActiveVideo(500); }, true);
      });
      if (isFacebookHost()) {
        document.addEventListener("pause", function () { scheduleActiveVideo(500); }, true);
        window.addEventListener("scroll", function () { scheduleActiveVideo(600); }, { passive: true, capture: true });
      }
    }

    function start() {
      hookSpaNavigation();
      scan(true);
      watch();
      setTimeout(function () { scan(true); }, 2500);
      setTimeout(function () { scan(true); }, 8000);
    }

    return function (m) {
      if (m && m.full) {
        sent.clear();
        sentInlineDash.clear();
        scannedScripts = new WeakSet();
        sentCount = 0;
        lastActiveSig = "";
        for (var f = 0; f < window.frames.length; f++) {
          try { window.frames[f].postMessage({ __fluxgetMediaScan: true }, "*"); } catch (e) {}
        }
      }
      if (active) { scan(true); return; }
      active = true;
      if (document.readyState === "loading") {
        document.addEventListener("DOMContentLoaded", start, { once: true });
      } else {
        start();
      }
      window.addEventListener("load", function () { scan(true); }, { once: true });
    };
  })();

  window.__fluxgetMediaScan = mediaScan;
  window.addEventListener("message", function (e) {
    if (e.source === window.parent && e.source !== window && e.data && e.data.__fluxgetMediaScan === true) mediaScan({ full: true });
  });
  var enabled = false;
  try { enabled = bridge.isEnabled() === true; } catch (e) {}
  if (enabled) mediaScan({});
})();
