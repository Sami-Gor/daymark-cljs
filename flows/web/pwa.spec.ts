import { expect, test, type Page, type Request } from '@playwright/test';

const forecast = {
  latitude: 51.5,
  longitude: -0.125,
  timezone: 'Europe/London',
  current: {
    time: '2026-12-12T10:00',
    temperature_2m: 8.2,
    apparent_temperature: 6.4,
    relative_humidity_2m: 70,
    dew_point_2m: 3.1,
    weather_code: 3,
    uv_index: 1,
    wind_speed_10m: 12,
    wind_direction_10m: 180,
    wind_gusts_10m: 20,
    is_day: 1,
    precipitation: 0,
    cloud_cover: 80,
  },
  hourly: {
    time: ['2026-12-12T10:00', '2026-12-12T11:00', '2026-12-12T12:00', '2026-12-12T13:00', '2026-12-12T14:00'],
    temperature_2m: [8.2, 8.4, 8.6, 8.8, 9],
    precipitation_probability: [10, 20, 30, 40, 50],
    uv_index: [1, 1, 1, 1, 1],
    precipitation: [0, 0, 0, 0, 0],
    weather_code: [3, 3, 3, 3, 3],
    wind_speed_10m: [12, 12, 12, 12, 12],
    wind_gusts_10m: [20, 20, 20, 20, 20],
    snowfall: [0, 0, 0, 0, 0],
  },
  daily: {
    time: ['2026-12-12', '2026-12-13', '2026-12-14'],
    weather_code: [3, 2, 61],
    temperature_2m_max: [11, 10, 9],
    temperature_2m_min: [4, 3, 2],
    uv_index_max: [1, 2, 1],
    sunrise: ['2026-12-12T07:56', '2026-12-13T07:57', '2026-12-14T07:58'],
    sunset: ['2026-12-12T15:50', '2026-12-13T15:49', '2026-12-14T15:48'],
    precipitation_probability_max: [60, 40, 20],
    precipitation_sum: [1, 0.2, 0],
    wind_gusts_10m_max: [29, 30, 28],
  },
};

const air = {
  current: { us_aqi: 42, pm2_5: 8, pm10: 12, ozone: 40, nitrogen_dioxide: 10 },
};

const places = {
  results: [
    {
      name: 'Paris',
      country: 'France',
      admin1: 'Ile-de-France',
      latitude: 48.8566,
      longitude: 2.3522,
    },
  ],
};

async function installGuards(page: Page, requests: string[]) {
  const violations: string[] = [];
  await page.addInitScript(() => {
    const state = { geo: 0, csp: [] as string[] };
    (window as unknown as { __daymark: typeof state }).__daymark = state;
    document.addEventListener('securitypolicyviolation', (event) => {
      state.csp.push(`${event.violatedDirective} ${event.blockedURI}`);
    });
    const geo = {
      getCurrentPosition() {
        state.geo += 1;
      },
      watchPosition() {
        state.geo += 1;
        return 0;
      },
    };
    Object.defineProperty(navigator, 'geolocation', {
      configurable: true,
      get() {
        state.geo += 1;
        return geo;
      },
    });
  });
  page.on('request', (request: Request) => {
    if (request.url().includes('open-meteo.com')) requests.push(request.url());
  });
  page.on('console', (message) => {
    if (message.type() === 'error' && /content security policy/i.test(message.text())) {
      violations.push(message.text());
    }
  });
  await page.route(/open-meteo\.com/, async (route) => {
    const url = route.request().url();
    const body = url.includes('geocoding-api')
      ? places
      : url.includes('air-quality-api')
        ? air
        : url.includes('models=')
          ? { current: { temperature_2m: 7.5, precipitation: 0 } }
          : forecast;
    await route.fulfill({
      status: 200,
      contentType: 'application/json',
      body: JSON.stringify(body),
    });
  });
  return violations;
}

async function counters(page: Page) {
  return page.evaluate(() => {
    const state = (window as unknown as { __daymark?: { geo: number; csp: string[] } }).__daymark;
    return state ?? { geo: -1, csp: ['missing'] };
  });
}

test.beforeEach(async ({ page }) => {
  const requests: string[] = [];
  const violations = await installGuards(page, requests);
  await page.goto('/');
  await expect(page.getByText('daymark', { exact: true })).toBeVisible();
  await expect(page.getByText('Overcast').first()).toBeVisible();
  (page as Page & { meteo?: string[]; cspMessages?: string[] }).meteo = requests;
  (page as Page & { cspMessages?: string[] }).cspMessages = violations;
});

test('loads without geolocation and keeps a strict content security policy', async ({ page }) => {
  const state = await counters(page);
  expect(state.geo).toBe(0);
  expect(state.csp).toEqual([]);
  expect((page as Page & { cspMessages?: string[] }).cspMessages).toEqual([]);
  const csp = await page.locator('meta[http-equiv="Content-Security-Policy"]').getAttribute('content');
  expect(csp).toContain("default-src 'none'");
  expect(csp).toContain("script-src 'self'");
  expect(csp).not.toContain('unsafe-eval');
});

test('asks Open-Meteo only for the rounded London cell', async ({ page }) => {
  const urls = (page as Page & { meteo?: string[] }).meteo ?? [];
  const forecastUrl = urls.find((url) => url.includes('/v1/forecast') && !url.includes('models='));
  expect(forecastUrl).toBeTruthy();
  expect(forecastUrl).toContain('latitude=51.5');
  expect(forecastUrl).toContain('longitude=-0.125');
  expect(forecastUrl).not.toContain('51.5074');
  expect(forecastUrl).not.toContain('-0.1278');
  expect(urls.some((url) => url.includes('air-quality-api.open-meteo.com') && url.includes('latitude=51.5'))).toBe(true);
});

test('switches language and temperature unit', async ({ page }) => {
  await page.selectOption('.locale-select', 'fr');
  await expect(page.getByText('la météo, simplement')).toBeVisible();
  await page.selectOption('.locale-select', 'es');
  await expect(page.getByText('el tiempo, sencillo')).toBeVisible();
  await page.selectOption('.locale-select', 'en');
  await expect(page.getByText('weather, simply')).toBeVisible();
  await expect(page.getByText('8°', { exact: true }).first()).toBeVisible();
  await page.locator('.unit-button', { hasText: '°F' }).click();
  await expect(page.getByText('47°', { exact: true }).first()).toBeVisible();
});

test('searches for a place and requests the rounded cell', async ({ page }) => {
  await page.getByLabel('Location', { exact: true }).fill('Paris');
  await page.getByRole('button', { name: /Paris/ }).click();
  await expect(page.getByText('Paris, France')).toBeVisible();
  const urls = (page as Page & { meteo?: string[] }).meteo ?? [];
  expect(urls.some((url) => url.includes('geocoding-api.open-meteo.com') && url.includes('name=Paris'))).toBe(true);
  expect(urls.some((url) => url.includes('latitude=48.85') && url.includes('longitude=2.35'))).toBe(true);
  expect(urls.some((url) => url.includes('48.8566') || url.includes('2.3522'))).toBe(false);
});

test('does not render the Android voice bar and registers the service worker', async ({ page }) => {
  await expect(page.getByRole('heading', { name: 'On-device voice' })).toHaveCount(0);
  await expect(page.getByRole('button', { name: 'Hear today' })).toHaveCount(0);
  await expect(page.getByRole('button', { name: 'Ask Daymark' })).toHaveCount(0);
  await expect.poll(async () => {
    return page.evaluate(async () => {
      const registration = await navigator.serviceWorker.getRegistration();
      return Boolean(registration);
    });
  }).toBe(true);
});

function channel(value: number) {
  const scaled = value / 255;
  return scaled <= 0.04045 ? scaled / 12.92 : ((scaled + 0.055) / 1.055) ** 2.4;
}

function parseColor(input: string) {
  const value = input.trim();
  const hex = value.match(/^#([0-9a-f]{6})$/i);
  if (hex) {
    const digits = hex[1];
    return [parseInt(digits.slice(0, 2), 16), parseInt(digits.slice(2, 4), 16), parseInt(digits.slice(4, 6), 16)];
  }
  const rgb = value.match(/rgba?\(\s*(\d+(?:\.\d+)?)\s*,\s*(\d+(?:\.\d+)?)\s*,\s*(\d+(?:\.\d+)?)/i);
  if (!rgb) throw new Error(`unparsed color ${value}`);
  return [Number(rgb[1]), Number(rgb[2]), Number(rgb[3])];
}

function contrast(foreground: string, background: string) {
  const lum = (color: string) => {
    const [red, green, blue] = parseColor(color);
    return 0.2126 * channel(red) + 0.7152 * channel(green) + 0.0722 * channel(blue);
  };
  const lighter = Math.max(lum(foreground), lum(background));
  const darker = Math.min(lum(foreground), lum(background));
  return (lighter + 0.05) / (darker + 0.05);
}

/* ---------------------------------------------------------------- identity
   The values below are the original Daymark design (artifacts/weather-app/src/
   index.css), not "close enough" thresholds: a 156px hero that renders at
   150px, a 34px promo radius that renders at 23px, a font family that resolves
   but whose @font-face 404s, or a card whose hairline became a 4px border all
   have to fail here. Every number in this block is pinned with a ±0.5px
   tolerance so the assertion survives sub-pixel rounding but not a re-tune. */

const DESKTOP = { width: 1280, height: 800 };
const MOBILE = { width: 390, height: 800 };

type PxAssert = (
  actual: unknown,
  message?: string,
) => { toBe: (expected: boolean) => void; toBeLessThanOrEqual: (expected: number) => void };

/** Pin a computed pixel length. ±0.5px absorbs fractional layout rounding. */
function expectPx(actual: number, expected: number, label: string, assert: PxAssert = expect) {
  assert(Number.isFinite(actual), `${label} must be a finite px length, got ${actual}`).toBe(true);
  assert(Math.abs(actual - expected), `${label}: expected ${expected}px ±0.5, got ${actual}px`).toBeLessThanOrEqual(0.5);
}

type CardPadding = {
  title: string;
  promo: boolean;
  paddingTop: number;
  paddingRight: number;
  paddingBottom: number;
  paddingLeft: number;
};

/** Promo padding is 20/16/16/16 at every width. Standard panels are 20/22/22/22 until the ≤520px tightening. */
const PROMO_PADDING = [20, 16, 16, 16] as const;
const STANDARD_DESKTOP_PADDING = [20, 22, 22, 22] as const;
const STANDARD_MOBILE_PADDING = [16, 15, 18, 15] as const;

function readCardPadding(page: Page) {
  return page.locator('.content-grid > .card').evaluateAll((els) =>
    els.map((el) => {
      const style = getComputedStyle(el);
      return {
        title: (el.querySelector('.section-title')?.textContent ?? '').trim(),
        promo: el.classList.contains('promo-card'),
        paddingTop: parseFloat(style.paddingTop),
        paddingRight: parseFloat(style.paddingRight),
        paddingBottom: parseFloat(style.paddingBottom),
        paddingLeft: parseFloat(style.paddingLeft),
      };
    }),
  );
}

function expectPadding(
  box: CardPadding,
  [top, right, bottom, left]: readonly [number, number, number, number],
  card: string,
  viewport: number,
) {
  // Soft so a promo miss and a standard-panel miss in the same run are both reported.
  const assert = expect.soft as PxAssert;
  expectPx(box.paddingTop, top, `${card} paddingTop at ${viewport}`, assert);
  expectPx(box.paddingRight, right, `${card} paddingRight at ${viewport}`, assert);
  expectPx(box.paddingBottom, bottom, `${card} paddingBottom at ${viewport}`, assert);
  expectPx(box.paddingLeft, left, `${card} paddingLeft at ${viewport}`, assert);
}

/** All four sides, for every promo card and every standard card. */
async function expectPanelPadding(page: Page, viewport: number) {
  const cards = await readCardPadding(page);
  const promo = cards.filter((card) => card.promo);
  const standard = cards.filter((card) => !card.promo);
  expect(promo, `promo cards at ${viewport}`).toHaveLength(4);
  // The seven-section layout has no bare `.card` panels: the pair, details,
  // forecast, micro, UV and air surfaces are `.panel` elements inside sections.
  expect(standard, `standard cards at ${viewport}`).toHaveLength(0);
  if (viewport !== DESKTOP.width && viewport !== MOBILE.width && viewport !== 320) {
    throw new Error(`no pinned card padding at ${viewport}px`);
  }
  const standardPadding = viewport === DESKTOP.width ? STANDARD_DESKTOP_PADDING : STANDARD_MOBILE_PADDING;
  // Standard panels first, then promo cards.
  standard.forEach((card, index) => {
    expectPadding(card, standardPadding, `standard card ${index + 1} (${card.title})`, viewport);
  });
  promo.forEach((card, index) => {
    expectPadding(card, PROMO_PADDING, `promo card ${index + 1} (${card.title})`, viewport);
  });
}

/** Every URL referenced by a `src: url(...)` inside an @font-face rule. */
function fontFaceUrls(page: Page) {
  return page.evaluate(() => {
    const urls = new Set<string>();
    for (const sheet of Array.from(document.styleSheets)) {
      let rules: CSSRule[];
      try {
        rules = Array.from(sheet.cssRules);
      } catch {
        continue;
      }
      for (const rule of rules) {
        if (!(rule instanceof CSSFontFaceRule)) continue;
        for (const match of rule.style.getPropertyValue('src').matchAll(/url\((['"]?)([^'")]+)\1\)/g)) {
          urls.add(new URL(match[2], sheet.href ?? document.baseURI).href);
        }
      }
    }
    return [...urls];
  });
}

/** Interactive targets, measured on the live page. */
function interactiveTargets(page: Page) {
  return page.evaluate(() => {
    const selectors = ['.unit-button', '.icon-button', '.local-button', '.location-search-field', '.results button', '.site-footer a'];
    const boxes: { selector: string; width: number; height: number }[] = [];
    for (const selector of selectors) {
      for (const el of Array.from(document.querySelectorAll(selector))) {
        const rect = el.getBoundingClientRect();
        boxes.push({ selector, width: rect.width, height: rect.height });
      }
    }
    return boxes;
  });
}

async function assertInteractiveTargets(page: Page, viewport: number) {
  // Open the results list so `.results button` exists in the DOM.
  await page.getByLabel('Location', { exact: true }).fill('Paris');
  await page.locator('.results button').first().waitFor();
  const boxes = await interactiveTargets(page);
  const seen = new Set(boxes.map((box) => box.selector));
  for (const selector of ['.unit-button', '.icon-button', '.local-button', '.location-search-field', '.results button', '.site-footer a']) {
    expect(seen.has(selector), `${selector} must be present at ${viewport}`).toBe(true);
  }
  for (const box of boxes) {
    expect(box.width, `${box.selector} width at ${viewport}`).toBeGreaterThanOrEqual(44);
    expect(box.height, `${box.selector} height at ${viewport}`).toBeGreaterThanOrEqual(44);
  }
}

test('locks the shell, the original identity, and the landmarks', async ({ page }) => {
  await page.setViewportSize(DESKTOP);
  await page.evaluate(() => document.fonts.ready);

  await test.step('the shell is the original 1480px app-shell', async () => {
    const pageWidth = await page.locator('.page').evaluate((el) => el.getBoundingClientRect().width);
    expect(pageWidth).toBeLessThanOrEqual(1480);
    expect(pageWidth).toBeGreaterThan(1000);
  });

  await test.step('desktop keeps the two-column card composition', async () => {
    const grid = await page.locator('.content-grid').evaluate((el) => {
      const style = getComputedStyle(el);
      return {
        columns: style.gridTemplateColumns.split(' ').filter(Boolean),
        gap: parseFloat(style.columnGap),
        width: el.getBoundingClientRect().width,
      };
    });
    expect(grid.columns).toHaveLength(2);
    expectPx(grid.gap, 28, 'card grid gap at 1280');
    const twelveColumn = await page.evaluate(() => {
      return [...document.querySelectorAll('*')].some((el) => {
        return getComputedStyle(el).gridTemplateColumns.split(' ').filter(Boolean).length >= 12;
      });
    });
    expect(twelveColumn).toBe(false);

    // A lost `section-wide` composition (a wide card collapsing to one column)
    // is invisible unless the wide cards are measured against the grid.
    const wide = await page.evaluate(() => {
      return [...document.querySelectorAll('.content-grid > .card.section-wide')].map((el) => el.getBoundingClientRect().width);
    });
    expect(wide.length).toBeGreaterThanOrEqual(2);
    for (const width of wide) {
      expect(Math.abs(width - grid.width), `.section-wide card must span the full grid (${grid.width}px), got ${width}px`).toBeLessThanOrEqual(1);
    }
  });

  await test.step('identity tokens are the original Daymark values', async () => {
    const tokens = await page.evaluate(() => {
      const style = getComputedStyle(document.documentElement);
      return {
        scheme: style.colorScheme,
        paper: style.getPropertyValue('--paper').trim(),
        card: style.getPropertyValue('--card').trim(),
        line: style.getPropertyValue('--line').trim(),
        accent: style.getPropertyValue('--accent').trim(),
        temp: style.getPropertyValue('--temp-fill').trim(),
      };
    });
    expect(tokens.scheme).toBe('light');
    expect(tokens.paper.toUpperCase()).toBe('#E7F4F8');
    expect(tokens.card.toUpperCase()).toBe('#F2FAFC');
    expect(tokens.line.toUpperCase()).toBe('#CADCE3');
    expect(tokens.accent.toUpperCase()).toBe('#226C9B');

    // The card edge stays a hairline (line vs card < 2:1); the chart ink must
    // still be legible (temp fill vs card >= 3:1). Both are intended.
    expect(contrast(tokens.line, tokens.card)).toBeLessThan(2);
    expect(contrast(tokens.temp, tokens.card)).toBeGreaterThanOrEqual(3);
  });

  await test.step('the display type scale is exact, not approximate', async () => {
    const type = await page.evaluate(() => {
      const style = (selector: string) => getComputedStyle(document.querySelector(selector) as Element);
      const body = getComputedStyle(document.body);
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
        cue: parseFloat(style('.day-cue-emoji').fontSize),
      };
    });
    // was >= 56 / >= 150 / >= 84: a 156 -> 150 re-tune would have passed.
    expectPx(type.place, 58, '.place-name font-size at 1280');
    expectPx(type.temp, 156, '.hero-temp font-size at 1280');
    expectPx(type.cue, 88, '.day-cue-emoji font-size at 1280 (clamp(64px,19vw,88px))');

    expect(type.placeFamily.startsWith('Fraunces')).toBe(true);
    expect(type.tempColor).toBe('rgb(34, 108, 155)');
    // clamp() keeps Fraunces' -0.1em tracking proportional to the hero size.
    expect(type.tempSpacing).toBeLessThan(0);
    expect(Math.abs(type.tempSpacing / type.temp + 0.1), `hero letter-spacing must be -0.1em, got ${type.tempSpacing}px on ${type.temp}px`).toBeLessThanOrEqual(0.01);

    expect(type.bodyFamily.startsWith('"Plus Jakarta Sans"') || type.bodyFamily.startsWith('Plus Jakarta Sans')).toBe(true);
    expect(Math.abs(type.bodyLineHeight / type.bodySize - 1.5), `body line-height must be 1.5, got ${type.bodyLineHeight}px / ${type.bodySize}px`).toBeLessThanOrEqual(0.01);
    expect(type.bodySmoothing).toBe('antialiased');

    // The standard panel keeps the original glass treatment.
    const glass = await page.evaluate(() => {
      const card = document.querySelector('.content-grid .details-panel');
      if (!card) throw new Error('no details panel');
      const style = getComputedStyle(card);
      return { background: style.backgroundColor, blur: style.backdropFilter };
    });
    expect(glass.background).toContain('0.67');
    expect(glass.blur).toContain('blur(10px)');
  });

  await test.step('the webfonts are actually served, not just named', async () => {
    // `font-family` keeps the correct string even when the @font-face URL
    // 404s and the browser silently falls back, so pin both the loaded
    // FontFaceSet and the HTTP status of every file the stylesheet points at.
    const loaded = await page.evaluate(async () => {
      await document.fonts.ready;
      return {
        fraunces: document.fonts.check('500 156px Fraunces'),
        sans: document.fonts.check('400 16px "Plus Jakarta Sans"'),
        mono: document.fonts.check('400 10px "DM Mono"'),
        faces: [...document.fonts].map((face) => ({ family: face.family, weight: face.weight, status: face.status })),
      };
    });
    expect(loaded.fraunces, 'Fraunces must be loaded for check(500 156px Fraunces)').toBe(true);
    expect(loaded.sans, 'Plus Jakarta Sans must be loaded').toBe(true);
    expect(loaded.mono, 'DM Mono must be loaded').toBe(true);
    expect(loaded.faces.length).toBeGreaterThanOrEqual(4);
    for (const face of loaded.faces) {
      expect(face.status, `@font-face ${face.family} ${face.weight} must load, got ${face.status}`).toBe('loaded');
    }

    const urls = await fontFaceUrls(page);
    expect(urls.length).toBeGreaterThanOrEqual(4);
    for (const url of urls) {
      expect(url, 'font src must be a .woff2 file').toMatch(/\.woff2(\?|$)/);
      const response = await page.request.get(url);
      expect(response.ok(), `font file ${url} must be served, got HTTP ${response.status()}`).toBe(true);
      expect((await response.body()).byteLength, `font file ${url} must not be empty`).toBeGreaterThan(1024);
    }
  });

  await test.step('panel geometry: 4 promo cards and the paired row', async () => {
    const cards = await page.locator('.content-grid > .card').evaluateAll((els) =>
      els.map((el) => {
        const style = getComputedStyle(el);
        return {
          radius: style.borderTopLeftRadius,
          background: style.backgroundImage,
          border: [style.borderTopWidth, style.borderRightWidth, style.borderBottomWidth, style.borderLeftWidth],
          borderStyle: style.borderTopStyle,
        };
      }),
    );
    const standard = cards.filter((card) => card.radius === '23px');
    const promo = cards.filter((card) => card.radius === '34px');
    expect(cards).toHaveLength(4);
    expect(standard, 'the pair and detail panels sit inside their own surfaces').toHaveLength(0);
    expect(promo, 'the trend/rain/sun/air promo cards use the 34px radius').toHaveLength(4);
    for (const card of standard) {
      expect(card.border, 'a standard card edge is a 1px hairline, never 4px').toEqual(['1px', '1px', '1px', '1px']);
      expect(card.borderStyle).toBe('solid');
    }
    for (const card of promo) {
      expect(card.background, 'a promo card is painted with a gradient').toContain('gradient');
      expect(card.border, 'a promo card edge is a 1px hairline, never 4px').toEqual(['1px', '1px', '1px', '1px']);
    }

    await expectPanelPadding(page, DESKTOP.width);
  });

  await test.step('the eight section-meta labels are present and styled', async () => {
    const meta = await page.locator('.section-meta').evaluateAll((els) =>
      els.map((el) => {
        const style = getComputedStyle(el);
        return {
          text: (el.textContent ?? '').trim(),
          family: style.fontFamily,
          size: style.fontSize,
          transform: style.textTransform,
          spacing: parseFloat(style.letterSpacing),
        };
      }),
    );
    expect(meta).toHaveLength(8);
    // The exact strings and order from the original app (locales/en.ts).
    expect(
      meta.map((label) => label.text.toLowerCase()),
      'section-meta strings and order must match the original',
    ).toEqual(['next hours', 'hour by hour', 'at a glance', 'sunrise to sunset', '3 days', 'forecast vs regional model', 'uv forecast', 'live aqi']);
    for (const label of meta) {
      expect(label.text.length, 'every section-meta label carries text').toBeGreaterThan(1);
      expect(label.family.startsWith('"DM Mono"') || label.family.startsWith('DM Mono')).toBe(true);
      expect(label.size).toBe('10px');
      expect(label.transform).toBe('uppercase');
      expect(Number.isFinite(label.spacing) && label.spacing > 0.5, `section-meta must be tracked out, got ${label.spacing}`).toBe(true);
    }
  });

  await test.step('one main, one h1, and the banner/contentinfo landmarks', async () => {
    await expect(page.locator('main')).toHaveCount(1);
    await expect(page.locator('h1')).toHaveCount(1);
    await expect(page.getByRole('banner')).toHaveCount(1);
    await expect(page.getByRole('contentinfo')).toHaveCount(1);
    await expect(page.locator('main header, main footer')).toHaveCount(0);
  });

  await test.step('the skip link works and its focus ring is visible', async () => {
    await page.keyboard.press('Tab');
    const skip = page.getByRole('link', { name: 'Skip to forecast' });
    await expect(skip).toBeFocused();
    const ring = await skip.evaluate((el) => {
      const style = getComputedStyle(el);
      return { width: parseFloat(style.outlineWidth), style: style.outlineStyle, color: style.outlineColor };
    });
    expect(ring.width).toBeGreaterThanOrEqual(2);
    expect(ring.style).not.toBe('none');

    const pageBackground = await page.evaluate(() => {
      const body = getComputedStyle(document.body).backgroundColor;
      const transparent = body === 'rgba(0, 0, 0, 0)' || body === 'transparent';
      return transparent ? getComputedStyle(document.documentElement).getPropertyValue('--paper').trim() : body;
    });
    // WCAG 1.4.11 non-text contrast: the ring is drawn on the page, not the card.
    expect(
      contrast(ring.color, pageBackground),
      `focus ring ${ring.color} on ${pageBackground} must reach 3:1`,
    ).toBeGreaterThanOrEqual(3);

    await page.keyboard.press('Enter');
    await expect(page.locator('main')).toBeFocused();
  });

  await test.step('the chart is decorative', async () => {
    const chart = page.locator('svg.temp-chart-svg');
    await expect(chart).toHaveAttribute('aria-hidden', 'true');
    await expect(chart).toHaveAttribute('focusable', 'false');
    await expect(chart).toHaveAttribute('viewBox', '0 0 100 100');
  });

  await test.step('hero copy, the web-only voice, and the privacy link', async () => {
    const degree = page.getByText('8°', { exact: true }).first();
    await expect(degree).toHaveText('8°');
    expect(await degree.evaluate((el) => el.nextElementSibling?.textContent)).toBe('C');

    await expect(page.getByRole('heading', { name: 'On-device voice' })).toHaveCount(0);
    await expect(page.getByRole('button', { name: 'Hear today' })).toHaveCount(0);
    await expect(page.getByRole('button', { name: 'Ask Daymark' })).toHaveCount(0);
    await expect(page.getByRole('link', { name: 'Privacy' })).toHaveAttribute('href', '/privacy/en.html');
  });

  await test.step('every interactive target is 44x44 at 1280', async () => {
    await assertInteractiveTargets(page, DESKTOP.width);
    await page.goto('/');
    await expect(page.getByText('Overcast').first()).toBeVisible();
  });

  await test.step('the mobile identity at 390', async () => {
    await page.setViewportSize(MOBILE);
    await page.goto('/');
    await expect(page.getByText('Overcast').first()).toBeVisible();

    const mobile = await page.evaluate(() => {
      const style = (selector: string) => getComputedStyle(document.querySelector(selector) as Element);
      const grid = document.querySelector('.content-grid') as Element;
      return {
        place: parseFloat(style('.place-name').fontSize),
        temp: parseFloat(style('.hero-temp').fontSize),
        cue: parseFloat(style('.day-cue-emoji').fontSize),
        columns: getComputedStyle(grid).gridTemplateColumns.split(' ').filter(Boolean),
        gridWidth: grid.getBoundingClientRect().width,
        wide: [...document.querySelectorAll('.content-grid > .card.section-wide')].map((el) => el.getBoundingClientRect().width),
      };
    });
    expectPx(mobile.place, 46.8, '.place-name font-size at 390');
    expectPx(mobile.temp, 101.4, '.hero-temp font-size at 390');
    expectPx(mobile.cue, 74.1, '.day-cue-emoji font-size at 390');
    expect(mobile.columns, 'mobile collapses to one column').toHaveLength(1);
    for (const width of mobile.wide) {
      expect(Math.abs(width - mobile.gridWidth), `.section-wide card must span the single 390px column, got ${width}px`).toBeLessThanOrEqual(1);
    }

    await expectPanelPadding(page, MOBILE.width);
    await page.setViewportSize({ width: 320, height: MOBILE.height });
    await expectPanelPadding(page, 320);
    await page.setViewportSize(MOBILE);

    await assertInteractiveTargets(page, MOBILE.width);
    await page.setViewportSize(DESKTOP);
  });

  await test.step('no horizontal overflow at 320/390/768/1280', async () => {
    for (const width of [320, 390, 768, 1280]) {
      await page.setViewportSize({ width, height: 800 });
      for (const path of ['/', '/privacy/en.html', '/privacy/fr.html', '/privacy/es.html']) {
        await page.goto(path);
        if (path === '/') await expect(page.getByText('Overcast').first()).toBeVisible();
        const fits = await page.evaluate(() => document.documentElement.scrollWidth <= document.documentElement.clientWidth + 1);
        expect(fits, `${path} at ${width}`).toBe(true);
      }
    }
  });
});

test('links to the locale privacy policy', async ({ page }) => {
  await expect(page.getByRole('link', { name: 'Privacy' })).toHaveAttribute('href', '/privacy/en.html');
  await page.selectOption('.locale-select', 'fr');
  await page.getByRole('link', { name: 'Confidentialité' }).click();
  await expect(page.getByRole('heading', { level: 1 })).toContainText('Confidentialité');
  await expect(page.getByText('Open-Meteo')).toBeVisible();
});
