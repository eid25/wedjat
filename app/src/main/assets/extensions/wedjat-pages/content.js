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
    if (message.cmd === "settings") {
      applyPageStyle(message.settings || {});
      return { applied: true };
    }
    if (message.cmd === "videoSpeed") {
      return setVideoSpeed(Number(message.rate) || 1.0);
    }
    if (message.cmd === "videoFullscreen") {
      return enterVideoFullscreen();
    }
    if (message.cmd === "videoState") {
      return getVideoState();
    }
    if (message.cmd === "pageText") {
      return extractPageText();
    }
    var reader = window.__wedjatReader;
    if (reader && typeof reader[message.cmd] === "function") {
      return reader[message.cmd](message);
    }
    return null;
  }

  function setVideoSpeed(rate) {
    var clamped = Math.max(0.25, Math.min(3.0, rate));
    var videos = document.querySelectorAll("video");
    var count = 0;
    videos.forEach(function (v) {
      try {
        v.playbackRate = clamped;
        count++;
      } catch (e) {}
    });
    return { count: count, rate: clamped };
  }

  function getVideoState() {
    var videos = document.querySelectorAll("video");
    var active = null;
    for (var i = 0; i < videos.length; i++) {
      if (!videos[i].paused) {
        active = videos[i];
        break;
      }
    }
    if (!active && videos.length > 0) active = videos[0];
    return {
      count: videos.length,
      rate: active ? Number(active.playbackRate || 1.0) : 1.0,
      playing: active ? !active.paused : false
    };
  }

  function enterVideoFullscreen() {
    var videos = document.querySelectorAll("video");
    if (!videos.length) return { entered: false, reason: "no_video" };
    var target = videos[0];
    for (var i = 0; i < videos.length; i++) {
      if (!videos[i].paused) {
        target = videos[i];
        break;
      }
    }
    try {
      if (typeof target.scrollIntoView === "function") {
        target.scrollIntoView({ behavior: "smooth", block: "center" });
      }
      if (typeof target.requestFullscreen === "function") {
        target.requestFullscreen().catch(function () {});
        return { entered: true };
      }
      if (typeof target.mozRequestFullScreen === "function") {
        target.mozRequestFullScreen();
        return { entered: true };
      }
    } catch (e) {}
    return { entered: false, reason: "blocked" };
  }

  function extractPageText() {
    var sel = "";
    try {
      sel = String(window.getSelection ? window.getSelection() : "").trim();
    } catch (e) {}
    var bodyText = (document.body && document.body.innerText ? document.body.innerText : "")
      .replace(/\s+/g, " ")
      .trim();
    var text = sel || bodyText.slice(0, 1500);
    return {
      title: document.title || "",
      url: location.href,
      text: text
    };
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
