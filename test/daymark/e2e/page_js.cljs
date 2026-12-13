(ns daymark.e2e.page-js
  "Functions evaluated inside the browser page.

   Playwright stringifies them, so each one is a plain JavaScript function
   with no ClojureScript references.")

(def init-guards
  (js* "(function () {
          var state = {geo: 0, csp: []};
          window.__daymark = state;
          document.addEventListener('securitypolicyviolation', function (event) {
            state.csp.push(event.violatedDirective + ' ' + event.blockedURI);
          });
          var geo = {
            getCurrentPosition: function () { state.geo += 1; },
            watchPosition: function () { state.geo += 1; return 0; }
          };
          Object.defineProperty(navigator, 'geolocation', {
            configurable: true,
            get: function () { state.geo += 1; return geo; }
          });
        })"))

(def counters
  (js* "(function () { return window.__daymark || {geo: -1, csp: ['missing']}; })"))

(def dot-positions
  (js* "(function (nodes) {
          return nodes.map(function (node) {
            return {left: Number.parseFloat(node.style.left), top: Number.parseFloat(node.style.top)};
          });
        })"))

(def stroke-measure
  (js* "(function (node) {
          var ctm = node.getScreenCTM();
          var style = getComputedStyle(node);
          var strokeWidth = Number.parseFloat(style.strokeWidth);
          var vectorEffect = style.vectorEffect;
          var scaleX = ctm ? ctm.a : 1;
          var scaleY = ctm ? ctm.d : 1;
          var pinned = vectorEffect === 'non-scaling-stroke';
          return {
            ctm: {a: scaleX, d: scaleY},
            strokeWidth: strokeWidth,
            vectorEffect: vectorEffect,
            effective: {
              x: pinned ? strokeWidth : strokeWidth * scaleX,
              y: pinned ? strokeWidth : strokeWidth * scaleY
            },
            attribute: node.getAttribute('vector-effect')
          };
        })"))

(def stroke-unpinned
  (js* "(function (node) {
          node.style.vectorEffect = 'none';
          var ctm = node.getScreenCTM();
          var strokeWidth = Number.parseFloat(getComputedStyle(node).strokeWidth);
          var scaleX = ctm ? ctm.a : 1;
          var scaleY = ctm ? ctm.d : 1;
          var measurement = {
            ctm: {a: scaleX, d: scaleY},
            strokeWidth: strokeWidth,
            vectorEffect: getComputedStyle(node).vectorEffect,
            effective: {x: strokeWidth * scaleX, y: strokeWidth * scaleY}
          };
          node.style.vectorEffect = '';
          return measurement;
        })"))

(def font-face-urls
  (js* "(function () {
          var urls = [];
          var seen = {};
          var sheets = Array.from(document.styleSheets);
          for (var i = 0; i < sheets.length; i++) {
            var sheet = sheets[i];
            var rules;
            try { rules = Array.from(sheet.cssRules); } catch (e) { continue; }
            for (var j = 0; j < rules.length; j++) {
              var rule = rules[j];
              if (!(rule instanceof CSSFontFaceRule)) continue;
              var src = rule.style.getPropertyValue('src');
              var parts = src.split('url(');
              for (var k = 1; k < parts.length; k++) {
                var end = parts[k].indexOf(')');
                if (end < 0) continue;
                var raw = parts[k].slice(0, end).trim();
                var quote = raw.charAt(0);
                if ((quote === '\"' || quote === \"'\") && raw.charAt(raw.length - 1) === quote) {
                  raw = raw.slice(1, -1);
                }
                var href = new URL(raw, sheet.href || document.baseURI).href;
                if (!seen[href]) { seen[href] = true; urls.push(href); }
              }
            }
          }
          return urls;
        })"))

(def interactive-targets
  (js* "(function () {
          var selectors = ['.unit-button', '.icon-button', '.local-button', '.location-search-field', '.results button', '.site-footer a'];
          var boxes = [];
          selectors.forEach(function (selector) {
            Array.from(document.querySelectorAll(selector)).forEach(function (el) {
              var rect = el.getBoundingClientRect();
              boxes.push({selector: selector, width: rect.width, height: rect.height});
            });
          });
          return boxes;
        })"))

(def card-padding
  (js* "(function (els) {
          return els.map(function (el) {
            var style = getComputedStyle(el);
            var titleEl = el.querySelector('.section-title');
            return {
              title: ((titleEl && titleEl.textContent) || '').trim(),
              promo: el.classList.contains('promo-card'),
              paddingTop: parseFloat(style.paddingTop),
              paddingRight: parseFloat(style.paddingRight),
              paddingBottom: parseFloat(style.paddingBottom),
              paddingLeft: parseFloat(style.paddingLeft)
            };
          });
        })"))

(def element-width
  (js* "(function (el) { return el.getBoundingClientRect().width; })"))

(def grid-metrics
  (js* "(function (el) {
          var style = getComputedStyle(el);
          return {
            columns: style.gridTemplateColumns.split(' ').filter(Boolean),
            gap: parseFloat(style.columnGap),
            width: el.getBoundingClientRect().width
          };
        })"))

(def twelve-column
  (js* "(function () {
          return Array.from(document.querySelectorAll('*')).some(function (el) {
            return getComputedStyle(el).gridTemplateColumns.split(' ').filter(Boolean).length >= 12;
          });
        })"))

(def wide-widths
  (js* "(function () {
          return Array.from(document.querySelectorAll('.content-grid > .card.section-wide')).map(function (el) {
            return el.getBoundingClientRect().width;
          });
        })"))

(def tokens
  (js* "(function () {
          var style = getComputedStyle(document.documentElement);
          return {
            scheme: style.colorScheme,
            paper: style.getPropertyValue('--paper').trim(),
            card: style.getPropertyValue('--card').trim(),
            line: style.getPropertyValue('--line').trim(),
            accent: style.getPropertyValue('--accent').trim(),
            temp: style.getPropertyValue('--temp-fill').trim()
          };
        })"))

(def type-scale
  (js* "(function () {
          function style(selector) { return getComputedStyle(document.querySelector(selector)); }
          var body = getComputedStyle(document.body);
          return {
            bodyFamily: body.fontFamily,
            bodySize: parseFloat(body.fontSize),
            bodyLineHeight: parseFloat(body.lineHeight),
            bodySmoothing: body.getPropertyValue('-webkit-font-smoothing').trim(),
            placeFamily: style('.place-name').fontFamily,
            place: parseFloat(style('.place-name').fontSize),
            temp: parseFloat(style('.hero-temp').fontSize),
            tempColor: style('.hero-temp').color,
            tempSpacing: parseFloat(style('.hero-temp').letterSpacing),
            cue: parseFloat(style('.day-cue-emoji').fontSize)
          };
        })"))

(def glass
  (js* "(function () {
          var card = document.querySelector('.content-grid .details-panel');
          if (!card) throw new Error('no details panel');
          var style = getComputedStyle(card);
          return {background: style.backgroundColor, blur: style.backdropFilter};
        })"))

(def loaded-fonts
  (js* "(async function () {
          await document.fonts.ready;
          return {
            fraunces: document.fonts.check('500 156px Fraunces'),
            sans: document.fonts.check('400 16px \"Plus Jakarta Sans\"'),
            mono: document.fonts.check('400 10px \"DM Mono\"'),
            faces: Array.from(document.fonts).map(function (face) {
              return {family: face.family, weight: face.weight, status: face.status};
            })
          };
        })"))

(def fonts-ready
  (js* "(function () { return document.fonts.ready; })"))

(def card-geometry
  (js* "(function (els) {
          return els.map(function (el) {
            var style = getComputedStyle(el);
            return {
              radius: style.borderTopLeftRadius,
              background: style.backgroundImage,
              border: [style.borderTopWidth, style.borderRightWidth, style.borderBottomWidth, style.borderLeftWidth],
              borderStyle: style.borderTopStyle
            };
          });
        })"))

(def section-meta
  (js* "(function (els) {
          return els.map(function (el) {
            var style = getComputedStyle(el);
            return {
              text: (el.textContent || '').trim(),
              family: style.fontFamily,
              size: style.fontSize,
              transform: style.textTransform,
              spacing: parseFloat(style.letterSpacing)
            };
          });
        })"))

(def focus-ring
  (js* "(function (el) {
          var style = getComputedStyle(el);
          return {width: parseFloat(style.outlineWidth), style: style.outlineStyle, color: style.outlineColor};
        })"))

(def focused?
  (js* "(function (el) { return el === document.activeElement; })"))

(def page-background
  (js* "(function () {
          var body = getComputedStyle(document.body).backgroundColor;
          var transparent = body === 'rgba(0, 0, 0, 0)' || body === 'transparent';
          return transparent ? getComputedStyle(document.documentElement).getPropertyValue('--paper').trim() : body;
        })"))

(def next-sibling-text
  (js* "(function (el) { return el.nextElementSibling ? el.nextElementSibling.textContent : null; })"))

(def mobile-metrics
  (js* "(function () {
          function style(selector) { return getComputedStyle(document.querySelector(selector)); }
          var grid = document.querySelector('.content-grid');
          return {
            place: parseFloat(style('.place-name').fontSize),
            temp: parseFloat(style('.hero-temp').fontSize),
            cue: parseFloat(style('.day-cue-emoji').fontSize),
            columns: getComputedStyle(grid).gridTemplateColumns.split(' ').filter(Boolean),
            gridWidth: grid.getBoundingClientRect().width,
            wide: Array.from(document.querySelectorAll('.content-grid > .card.section-wide')).map(function (el) {
              return el.getBoundingClientRect().width;
            })
          };
        })"))

(def fits-viewport
  (js* "(function () { return document.documentElement.scrollWidth <= document.documentElement.clientWidth + 1; })"))

(def service-worker-registered
  (js* "(async function () {
          var registration = await navigator.serviceWorker.getRegistration();
          return Boolean(registration);
        })"))
