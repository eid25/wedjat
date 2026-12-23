/* Wedjat page tools.
 *
 * GeckoView 162 has no evaluateJS, so a content script is the only way the app
 * can see the DOM. This script opens one port per page and answers the single
 * question the download layer asks: what is on this page?
 *
 * It never sends anything by itself; it answers when asked.
 */
(function () {
  "use strict";

  var PORT_NAME = "wedjat";
  var MAX_ELEMENTS = 4000;

  function absolute(url) {
    if (!url) return null;
    try {
      var resolved = new URL(url, document.baseURI).href;
      return /^https?:/i.test(resolved) ? resolved : null;
    } catch (error) {
      return null;
    }
  }

  function fromSrcset(srcset) {
    if (!srcset) return [];
    return srcset
      .split(",")
      .map(function (part) {
        return part.trim().split(/\s+/)[0];
      })
      .filter(Boolean);
  }

  function collectImages() {
    var seen = Object.create(null);
    var images = [];

    function push(url) {
      var resolved = absolute(url);
      if (!resolved || seen[resolved]) return;
      seen[resolved] = true;
      images.push(resolved);
    }

    document.querySelectorAll("img").forEach(function (img) {
      push(img.currentSrc || img.getAttribute("src"));
      fromSrcset(img.getAttribute("srcset")).forEach(push);
    });

    document.querySelectorAll("picture source").forEach(function (source) {
      fromSrcset(source.getAttribute("srcset")).forEach(push);
      push(source.getAttribute("src"));
    });

    document
      .querySelectorAll('meta[property="og:image"], meta[property="og:image:url"], meta[name="twitter:image"]')
      .forEach(function (meta) {
        push(meta.getAttribute("content"));
      });

    // CSS backgrounds: bounded, because getComputedStyle is not free.
    var elements = document.querySelectorAll("*");
    var limit = Math.min(elements.length, MAX_ELEMENTS);
    for (var i = 0; i < limit; i++) {
      var background = null;
      try {
        background = window.getComputedStyle(elements[i]).backgroundImage;
      } catch (error) {
        background = null;
      }
      if (!background || background === "none") continue;
      var matches = background.match(/url\((["']?)([^"')]+)\1\)/g) || [];
      matches.forEach(function (match) {
        push(match.replace(/^url\((["']?)/, "").replace(/(["']?)\)$/, ""));
      });
    }

    return images;
  }

  function collectStylesheets() {
    var sheets = [];
    document.querySelectorAll('link[rel~="stylesheet"]').forEach(function (link) {
      var resolved = absolute(link.getAttribute("href"));
      if (resolved) sheets.push(resolved);
    });
    return sheets;
  }

  function isStreamed(url) {
    return /\.(m3u8|mpd)(\?|$)/i.test(url || "");
  }

  function collectVideos() {
    var seen = Object.create(null);
    var videos = [];

    function push(url, type, label, streamed) {
      var resolved = absolute(url);
      if (!resolved || seen[resolved]) return;
      seen[resolved] = true;
      videos.push({
        url: resolved,
        type: type || "",
        label: label || "",
        streamed: !!streamed || isStreamed(resolved)
      });
    }

    document.querySelectorAll("video").forEach(function (video) {
      push(
        video.currentSrc || video.getAttribute("src"),
        video.getAttribute("type"),
        video.getAttribute("title") || document.title,
        false
      );
      video.querySelectorAll("source").forEach(function (source) {
        push(
          source.getAttribute("src"),
          source.getAttribute("type"),
          "",
          isStreamed(source.getAttribute("src"))
        );
      });
    });

    document
      .querySelectorAll(
        'meta[property="og:video"], meta[property="og:video:url"], meta[property="og:video:secure_url"]'
      )
      .forEach(function (meta) {
        var content = meta.getAttribute("content");
        push(content, meta.getAttribute("type"), "", isStreamed(content));
      });

    document.querySelectorAll("a[href]").forEach(function (link) {
      var href = link.getAttribute("href");
      if (!href || !/\.(mp4|webm|mkv|m4v|mov)(\?|#|$)/i.test(href)) return;
      push(href, "", (link.textContent || "").trim().slice(0, 80), false);
    });

    return videos;
  }

  function snapshot() {
    var root = document.documentElement;
    return {
      pageUrl: location.href,
      title: document.title || "",
      html: root ? root.outerHTML : "",
      images: collectImages().slice(0, 200),
      stylesheets: collectStylesheets().slice(0, 20),
      videos: collectVideos().slice(0, 20)
    };
  }

  function connect() {
    var port;
    try {
      port = browser.runtime.connect(PORT_NAME);
    } catch (error) {
      return;
    }
    if (!port) return;
    port.onMessage.addListener(function (message) {
      if (!message || !message.cmd) return;
      var result;
      try {
        result = dispatch(message);
      } catch (error) {
        reply(port, message.id, false, {
          error: String(error && error.message ? error.message : error)
        });
        return;
      }
      if (result && typeof result.then === "function") {
        result.then(
          function (value) {
            reply(port, message.id, true, value);
          },
          function (error) {
            reply(port, message.id, false, {
              error: String(error && error.message ? error.message : error)
            });
          }
        );
      } else if (result === null) {
        reply(port, message.id, false, { error: "unknown command: " + message.cmd });
      } else {
        reply(port, message.id, true, result);
      }
    });
  }

  function reply(port, id, ok, data) {
    try {
      port.postMessage({ id: id == null ? -1 : id, ok: ok, data: data });
    } catch (error) {
      /* the port closed between question and answer */
    }
  }

  /* One command table for the whole extension: the page inventory lives here, the
     reader's commands come from reader.js, which registers itself on window. */
  function dispatch(message) {
    if (message.cmd === "collect") return snapshot();
    if (message.cmd === "metrics") return pageMetrics();
    if (message.cmd === "zoom") return zoomPage(message);
    if (message.cmd === "settings") {
      applyPageStyle(message.settings || {});
      return { applied: true };
    }
    var reader = window.__wedjatReader;
    if (reader && typeof reader[message.cmd] === "function") {
      return reader[message.cmd](message);
    }
    return null;
  }

  /* One-tap zoom: what the page looks like right now, in CSS pixels. The app does
     the arithmetic (library/TapZoom); this only reports. */
  function pageMetrics() {
    var root = document.documentElement;
    var body = document.body;
    return {
      viewportWidth: window.innerWidth,
      viewportHeight: window.innerHeight,
      scrollX: window.scrollX,
      scrollY: window.scrollY,
      pageWidth: Math.max(root ? root.scrollWidth : 0, body ? body.scrollWidth : 0),
      pageHeight: Math.max(root ? root.scrollHeight : 0, body ? body.scrollHeight : 0),
      zoom: Number(root && root.style.zoom) || 1
    };
  }

  /* CSS `zoom` is the whole trick: it enlarges the page without rewriting the
     site's layout, and clearing it puts everything back exactly. */
  function zoomPage(message) {
    var root = document.documentElement;
    if (!root) return { scale: 1, scrollX: 0, scrollY: 0 };
    var scale = Number(message.scale) || 1;
    if (scale <= 1.001) {
      root.style.zoom = "";
      scale = 1;
    } else {
      root.style.zoom = String(scale);
    }
    var x = Number(message.scrollX) || 0;
    var y = Number(message.scrollY) || 0;
    window.scrollTo(x, y);
    return { scale: scale, scrollX: window.scrollX, scrollY: window.scrollY };
  }

  /* Page styling goes through CSSOM: a page's CSP blocks a <style> element and
     does not block a constructed stylesheet. */
  var pageStyle = null;

  function applyPageStyle(settings) {
    var css = "";
    if (settings.forceDark) {
      css += "html{background:#101014 !important;color:#e9e9ee !important}";
      css += "img,video{opacity:.85 !important}";
      css += "a{color:#8ab4f8 !important}";
    }
    if (settings.sepia) {
      css += "html{background:#f4ecd8 !important;color:#4a3f2f !important}";
      css += "a{color:#8a6d3b !important}";
    }
    if (settings.distractionFree) {
      css += "aside,nav,footer,[role=complementary],[role=navigation]{display:none !important}";
    }
    var scale = Number(settings.textScale) || 0;
    if (scale > 0 && scale !== 100) {
      css += "body{font-size:" + scale + "% !important}";
    }
    try {
      if (!pageStyle) {
        pageStyle = new CSSStyleSheet();
        document.adoptedStyleSheets = document.adoptedStyleSheets.concat([pageStyle]);
      }
      pageStyle.replaceSync(css);
    } catch (error) {
      /* no constructable stylesheets: leave the page as it is */
    }
  }

  connect();
})();
