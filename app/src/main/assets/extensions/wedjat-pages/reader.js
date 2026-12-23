/*
 * Reader handlers for the wedjat-pages extension (added by the reading module).
 *
 * Loaded as a content script alongside the extension's own content.js; it only
 * answers the commands below and returns undefined for everything else, so both
 * listeners can live in the same extension.
 *
 * Every command returns plain JSON: the app renders the article itself, so no
 * HTML is injected back into the page for reading.
 */
(function () {
  if (window.__wedjatCompanion) return;
  window.__wedjatCompanion = true;

  const api = typeof browser !== "undefined" ? browser : chrome;

  const MAX_TABLES = 6;
  const MAX_ROWS = 40;
  const MAX_COLS = 8;

  const clean = (s) => (s || "").replace(/\s+/g, " ").trim();

  function abs(url) {
    try {
      return new URL(url, document.baseURI).href;
    } catch (e) {
      return null;
    }
  }

  function imgBlock(img) {
    const src = abs(img.currentSrc || img.src || "");
    if (!src || !/^https?:/i.test(src)) return null;
    return {
      type: "img",
      src,
      alt: clean(img.alt || ""),
      width: img.naturalWidth || img.width || 0,
      height: img.naturalHeight || img.height || 0,
    };
  }

  function collect(node, out) {
    const children = node.children || [];
    for (let i = 0; i < children.length; i++) {
      const el = children[i];
      const tag = (el.tagName || "").toLowerCase();
      if (/^h[1-6]$/.test(tag)) {
        const text = clean(el.textContent);
        if (text) out.push({ type: tag, text });
        continue;
      }
      if (tag === "p") {
        const text = clean(el.textContent);
        if (text) out.push({ type: "p", text });
        continue;
      }
      if (tag === "blockquote") {
        const text = clean(el.textContent);
        if (text) out.push({ type: "quote", text });
        continue;
      }
      if (tag === "pre") {
        const text = (el.textContent || "").replace(/\n{3,}/g, "\n\n").trim();
        if (text) out.push({ type: "pre", text: text.slice(0, 4000) });
        continue;
      }
      if (tag === "ul" || tag === "ol") {
        const items = el.querySelectorAll(":scope > li");
        for (let j = 0; j < items.length; j++) {
          const text = clean(items[j].textContent);
          if (text) out.push({ type: "li", text, ordered: tag === "ol" });
        }
        continue;
      }
      if (tag === "figure") {
        const img = el.querySelector("img");
        if (img) {
          const b = imgBlock(img);
          if (b) out.push(b);
        }
        const cap = el.querySelector("figcaption");
        if (cap && clean(cap.textContent)) out.push({ type: "caption", text: clean(cap.textContent) });
        continue;
      }
      if (tag === "img") {
        const b = imgBlock(el);
        if (b) out.push(b);
        continue;
      }
      if (tag === "hr") {
        out.push({ type: "hr", text: "" });
        continue;
      }
      if (tag === "table" || tag === "script" || tag === "style" || tag === "noscript") continue;
      collect(el, out);
    }
  }

  function tables() {
    const result = [];
    const nodes = document.querySelectorAll("table");
    for (let i = 0; i < nodes.length && result.length < MAX_TABLES; i++) {
      const table = nodes[i];
      const rows = table.querySelectorAll("tr");
      if (rows.length < 2) continue;
      const grid = [];
      let cols = 0;
      for (let r = 0; r < rows.length && grid.length < MAX_ROWS; r++) {
        const cells = rows[r].querySelectorAll("th,td");
        if (!cells.length) continue;
        const row = [];
        for (let c = 0; c < cells.length && c < MAX_COLS; c++) {
          row.push(clean(cells[c].textContent).slice(0, 160));
        }
        cols = Math.max(cols, row.length);
        grid.push(row);
      }
      if (grid.length < 2 || cols < 2) continue;
      const caption = table.querySelector("caption");
      result.push({
        caption: caption ? clean(caption.textContent) : "",
        rows: grid,
      });
    }
    return result;
  }

  function wordCount(text) {
    const t = (text || "").trim();
    if (!t) return 0;
    const arabic = (t.match(/[\u0600-\u06FF]+/g) || []).length;
    const latin = (t.match(/[A-Za-z\u00C0-\u024F]+/g) || []).length;
    const cjk = (t.match(/[\u4E00-\u9FFF]/g) || []).length;
    return arabic + latin + Math.round(cjk / 2);
  }

  function extract() {
    const clone = document.cloneNode(true);
    let article = null;
    try {
      if (typeof Readability !== "undefined") {
        article = new Readability(clone, { charThreshold: 250, keepClasses: false }).parse();
      }
    } catch (e) {
      article = null;
    }
    const blocks = [];
    if (article && article.content) {
      try {
        const parsed = new DOMParser().parseFromString(article.content, "text/html");
        collect(parsed.body, blocks);
      } catch (e) {
        /* fall through to the plain-text path */
      }
    }
    if (!blocks.length) {
      // Fallback: the densest block of paragraphs on the page.
      let best = null;
      let bestLen = 0;
      document.querySelectorAll("article, main, section, div").forEach((node) => {
        const ps = node.querySelectorAll("p");
        if (ps.length < 2) return;
        let len = 0;
        ps.forEach((p) => (len += (p.textContent || "").trim().length));
        if (len > bestLen) {
          bestLen = len;
          best = node;
        }
      });
      if (best) {
        best.querySelectorAll("h1,h2,h3,p,blockquote,li").forEach((el) => {
          const tag = el.tagName.toLowerCase();
          const text = clean(el.textContent);
          if (text) blocks.push({ type: tag === "li" ? "li" : tag, text });
        });
      }
    }
    const plain = blocks
      .filter((b) => b.text)
      .map((b) => b.text)
      .join("\n\n");
    const title = (article && article.title) || document.title || location.hostname;
    const meta = (name) => {
      const el = document.querySelector(
        `meta[property="${name}"], meta[name="${name}"]`
      );
      return el ? clean(el.getAttribute("content")) : "";
    };
    const html = document.documentElement;
    const dir =
      (article && article.dir) || html.getAttribute("dir") || (isArabic(plain) ? "rtl" : "ltr");
    return {
      url: location.href,
      title: clean(title),
      siteName: (article && article.siteName) || meta("og:site_name") || location.hostname,
      byline: (article && article.byline) || meta("author") || "",
      lang: (article && article.lang) || html.getAttribute("lang") || "",
      dir,
      excerpt: (article && article.excerpt) || meta("description") || "",
      blocks,
      tables: tables(),
      words: wordCount(plain),
      heroImage: meta("og:image") ? abs(meta("og:image")) : null,
    };
  }

  function isArabic(text) {
    const arabic = (text.match(/[\u0600-\u06FF]/g) || []).length;
    const latin = (text.match(/[A-Za-z]/g) || []).length;
    return arabic > latin * 0.5 && arabic > 20;
  }

  function images() {
    const out = [];
    const seen = new Set();
    document.querySelectorAll("img").forEach((img) => {
      if (out.length >= 60) return;
      const src = abs(img.currentSrc || img.src || "");
      if (!src || seen.has(src) || !/^https?:/i.test(src)) return;
      const w = img.naturalWidth || img.width || 0;
      const h = img.naturalHeight || img.height || 0;
      if (w && h && w < 90 && h < 90) return;
      seen.add(src);
      out.push({ src, alt: clean(img.alt || ""), width: w, height: h });
    });
    return out;
  }

  /* --------------------------- auto scroll --------------------------- */

  let scroller = null;

  function stopScroll() {
    if (scroller) {
      cancelAnimationFrame(scroller);
      scroller = null;
    }
  }

  function startScroll(pxPerFrame) {
    stopScroll();
    let carry = 0;
    const step = () => {
      const before = window.scrollY;
      carry += pxPerFrame;
      const whole = carry >= 0 ? Math.floor(carry) : Math.ceil(carry);
      carry -= whole;
      window.scrollBy(0, whole);
      const max = document.documentElement.scrollHeight - window.innerHeight;
      if (window.scrollY === before || window.scrollY >= max - 1) {
        stopScroll();
        return;
      }
      scroller = requestAnimationFrame(step);
    };
    scroller = requestAnimationFrame(step);
    return { running: true };
  }

  const handlers = {
    extract: () => extract(),
    selection: () => ({
      text: clean(window.getSelection() ? window.getSelection().toString() : ""),
      title: clean(document.title),
      url: location.href,
    }),
    images: () => ({ images: images() }),
    scroll: () => ({
      y: window.scrollY,
      max: Math.max(0, document.documentElement.scrollHeight - window.innerHeight),
    }),
    autoScroll: (msg) => {
      if (msg.stop) {
        stopScroll();
        return { running: false };
      }
      return startScroll(Number(msg.px) || 1);
    },
    readAloud: () => ({ text: clean(document.body ? document.body.innerText : "").slice(0, 20000) }),
  };

  /* The page's port dispatcher in content.js calls these directly. */
  window.__wedjatReader = handlers;

  api.runtime.onMessage.addListener((msg) => {
    if (!msg || !msg.cmd) return;
    const fn = handlers[msg.cmd];
    if (!fn) return;
    try {
      return Promise.resolve(fn(msg));
    } catch (e) {
      return Promise.resolve({ error: String(e && e.message ? e.message : e) });
    }
  });

})();
