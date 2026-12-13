import { expect, test, type Page } from '@playwright/test';

/*
 * The hourly trend chart draws only the hours that actually carry a finite
 * temperature. Missing values must not be plotted, the stroke must not be
 * stretched by the non-uniform viewBox, and degenerate series must not leave
 * empty paths behind.
 */

type HourlyTemps = (number | null)[];

const times = [
  '2026-12-12T10:00',
  '2026-12-12T11:00',
  '2026-12-12T12:00',
  '2026-12-12T13:00',
  '2026-12-12T14:00',
];

function forecastWith(temperatures: HourlyTemps, hourlyTimes: string[] = times) {
  return {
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
      time: hourlyTimes,
      temperature_2m: temperatures,
      precipitation_probability: hourlyTimes.map((_, index) => 10 * (index + 1)),
      uv_index: hourlyTimes.map(() => 1),
      precipitation: hourlyTimes.map(() => 0),
      weather_code: hourlyTimes.map(() => 3),
      wind_speed_10m: hourlyTimes.map(() => 12),
      wind_gusts_10m: hourlyTimes.map(() => 20),
      snowfall: hourlyTimes.map(() => 0),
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
}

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

async function mockOpenMeteo(page: Page, forecast: unknown) {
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
}

function captureErrors(page: Page) {
  const errors: string[] = [];
  page.on('console', (message) => {
    if (message.type() !== 'error') return;
    // The shell ships no favicon yet (tracked separately from this work), so the
    // browser's automatic /favicon.ico request 404s on every page. Ignore that
    // one request and nothing else.
    const url = message.location()?.url ?? '';
    if (url.endsWith('/favicon.ico')) return;
    errors.push(`${message.text()} (${url})`);
  });
  page.on('pageerror', (error) => errors.push(String(error)));
  return errors;
}

async function openWith(page: Page, forecast: unknown) {
  const errors = captureErrors(page);
  await mockOpenMeteo(page, forecast);
  await page.goto('/');
  await expect(page.getByText('Overcast').first()).toBeVisible();
  return errors;
}

function parsePairs(d: string | null) {
  if (!d) return [];
  const commands = d.match(/[MLZ]/g) ?? [];
  const numbers = d.trim().split(/[A-Za-z]/).filter(Boolean);
  return { commands, numbers, d };
}

/**
 * Structural check for an SVG path: every command must carry the right number
 * of finite, even coordinates. A malformed `d` (e.g. a stray third number in a
 * lineto) is silently ignored by the renderer but drops the shape, so it has to
 * be asserted rather than eyeballed.
 */
function assertWellFormedPath(d: string | null, label: string) {
  expect(d, `${label} must exist`).toBeTruthy();
  expect(d, `${label} must not contain NaN/undefined/Infinity`).not.toMatch(/NaN|undefined|Infinity/);
  const commands = d!.trim().match(/[MLZ][^MLZ]*/g) ?? [];
  expect(commands.length, `${label} must contain commands`).toBeGreaterThan(0);
  for (const command of commands) {
    const letter = command[0];
    const numbers = command.slice(1).trim().split(/[\s,]+/).filter(Boolean).map(Number);
    if (letter === 'Z') {
      expect(numbers, `${label}: Z takes no coordinates`).toHaveLength(0);
      continue;
    }
    expect(numbers.length, `${label}: ${letter} needs at least one coordinate pair`).toBeGreaterThan(0);
    expect(numbers.length % 2, `${label}: ${letter} coordinates must pair up`).toBe(0);
    numbers.forEach((value, index) =>
      expect(Number.isFinite(value), `${label}: ${letter} coordinate ${index} must be finite`).toBe(true),
    );
  }
}

function trendCard(page: Page) {
  return page.locator('.card').filter({ has: page.getByRole('heading', { name: 'Temperature' }) });
}

function dotPositions(page: Page) {
  return page.locator('.temp-dot').evaluateAll((nodes) =>
    nodes.map((node) => {
      const style = (node as HTMLElement).style;
      return {
        left: Number.parseFloat(style.left),
        top: Number.parseFloat(style.top),
      };
    }),
  );
}

test.describe('hourly trend chart', () => {
  test('plots every finite hour of a valid series', async ({ page }) => {
    const errors = await openWith(page, forecastWith([8.2, 8.4, 8.6, 8.8, 9]));

    await expect(page.getByRole('heading', { name: 'Temperature' })).toBeVisible();
    await expect(page.locator('.temp-dot')).toHaveCount(5);
    await expect(page.locator('.temp-value')).toHaveCount(await page.locator('.temp-dot').count());
    await expect(trendCard(page).locator('.temp-time')).toHaveCount(5);

    const line = page.locator('path.temp-line');
    await expect(line).toHaveCount(1);
    const d = await line.getAttribute('d');
    expect(d).toBeTruthy();
    expect(d).not.toMatch(/NaN|undefined|Infinity/);
    expect(parsePairs(d).commands.filter((command) => command === 'M')).toHaveLength(1);
    expect(parsePairs(d).commands.filter((command) => command === 'L')).toHaveLength(4);

    // Five points span the full width; the warmest sits highest.
    const dots = await dotPositions(page);
    expect(dots.map((dot) => dot.left)).toEqual([0, 25, 50, 75, 100]);
    const tops = dots.map((dot) => dot.top);
    expect(tops[4]).toBeLessThan(tops[0]);

    // The area path closes both ends on the baseline; every command must be
    // structurally valid (a stray coordinate silently drops the fill).
    const area = await page.locator('path.temp-area').getAttribute('d');
    assertWellFormedPath(area, 'temp-area');
    expect(area?.trim().endsWith('Z')).toBe(true);
    assertWellFormedPath(d, 'temp-line');
    // 5 line points + 2 baseline corners (parsePairs returns one entry per
    // coordinate pair), plus the closing Z.
    expect(parsePairs(area).numbers).toHaveLength(7);
    // No rendering errors of any kind (an invalid `d` logs one).
    expect(errors).toEqual([]);

    // Inert attributes are gone; the stroke is pinned to device pixels.
    await expect(line).not.toHaveAttribute('path-length', /.*/);
    await expect(line).toHaveAttribute('vector-effect', 'non-scaling-stroke');
  });

  test('skips missing hours instead of plotting them on the floor', async ({ page }) => {
    const errors = await openWith(page, forecastWith([8.2, null, 8.6, null, 9]));

    await expect(page.locator('.temp-dot')).toHaveCount(3);
    await expect(page.locator('.temp-value')).toHaveCount(await page.locator('.temp-dot').count());

    const d = await page.locator('path.temp-line').getAttribute('d');
    expect(d).toBeTruthy();
    expect(d).not.toMatch(/NaN|undefined|Infinity/);
    const { commands } = parsePairs(d);
    expect(commands.filter((command) => command === 'M')).toHaveLength(1);
    expect(commands.filter((command) => command === 'L')).toHaveLength(2);
    // Three coordinate pairs, bridged across the two gaps.
    expect(commands).toHaveLength(3);

    const dots = await dotPositions(page);
    // Only the hours that carry a value are drawn: 10:00, 12:00, 14:00.
    expect(dots.map((dot) => dot.left)).toEqual([0, 50, 100]);
    // Nothing is invented for the missing hours at x = 25% / 75%.
    expect(dots.some((dot) => dot.left === 25 || dot.left === 75)).toBe(false);
    // Nothing is drawn on the baseline (the floor of the chart).
    expect(dots.some((dot) => dot.top >= 99)).toBe(false);

    const values = await page.locator('.temp-value').allTextContents();
    expect(values).toEqual(['8°', '9°', '9°']);

    assertWellFormedPath(d, 'temp-line (sparse)');
    const area = await page.locator('path.temp-area').getAttribute('d');
    assertWellFormedPath(area, 'temp-area (sparse)');
    expect(parsePairs(area).numbers).toHaveLength(5);
    expect(errors).toEqual([]);
  });

  test('renders no chart at all when every hour is missing', async ({ page }) => {
    const errors = await openWith(page, forecastWith([null, null, null, null, null]));

    await expect(page.getByRole('heading', { name: 'Temperature' })).toBeVisible();
    await expect(page.locator('.temp-dot')).toHaveCount(0);
    await expect(page.locator('.temp-value')).toHaveCount(0);
    await expect(page.locator('path.temp-line')).toHaveCount(0);
    await expect(page.locator('path.temp-area')).toHaveCount(0);
    await expect(page.locator('.chart-wrap')).toHaveCount(0);
    const lineWithPath = await page.locator('path.temp-line[d]').count();
    expect(lineWithPath).toBe(0);

    // The rest of the page is untouched.
    await expect(page.getByText('Overcast').first()).toBeVisible();
    await expect(page.locator('.hero-temp')).toBeVisible();
    await expect(page.getByRole('heading', { name: 'Rain' })).toBeVisible();
    expect(errors).toEqual([]);
  });

  test('draws a dot but no area for a single finite hour', async ({ page }) => {
    const errors = await openWith(page, forecastWith([8.2, null, null, null, null]));

    await expect(page.locator('.temp-dot')).toHaveCount(1);
    await expect(page.locator('.temp-value')).toHaveCount(await page.locator('.temp-dot').count());
    await expect(page.locator('path.temp-area')).toHaveCount(0);
    const d = await page.locator('path.temp-line').getAttribute('d');
    expect(d).toBeTruthy();
    expect(d?.trim().startsWith('M')).toBe(true);
    expect(parsePairs(d).commands.filter((command) => command === 'L')).toHaveLength(0);
    expect(errors).toEqual([]);
  });

  test('survives an empty hourly array', async ({ page }) => {
    const errors = await openWith(page, forecastWith([], []));

    await expect(page.getByText('Overcast').first()).toBeVisible();
    await expect(page.locator('.hero-temp')).toBeVisible();
    await expect(page.locator('.temp-dot')).toHaveCount(0);
    await expect(page.locator('.chart-wrap')).toHaveCount(0);
    expect(errors).toEqual([]);
  });

  test('draws a two-pixel stroke on both axes', async ({ page }) => {
    await page.setViewportSize({ width: 1280, height: 900 });
    await openWith(page, forecastWith([8.2, 8.4, 8.6, 8.8, 9]));

    const line = page.locator('path.temp-line');
    await expect(line).toHaveCount(1);

    const measure = () =>
      line.evaluate((node) => {
        const path = node as SVGPathElement;
        const ctm = path.getScreenCTM();
        const style = getComputedStyle(path);
        const strokeWidth = Number.parseFloat(style.strokeWidth);
        const vectorEffect = style.vectorEffect;
        const scaleX = ctm?.a ?? 1;
        const scaleY = ctm?.d ?? 1;
        const pinned = vectorEffect === 'non-scaling-stroke';
        return {
          ctm: { a: scaleX, d: scaleY },
          strokeWidth,
          vectorEffect,
          effective: {
            x: pinned ? strokeWidth : strokeWidth * scaleX,
            y: pinned ? strokeWidth : strokeWidth * scaleY,
          },
          attribute: path.getAttribute('vector-effect'),
        };
      });

    const after = await measure();
    expect(after.vectorEffect).toBe('non-scaling-stroke');
    expect(after.attribute).toBe('non-scaling-stroke');
    expect(after.effective.x).toBeCloseTo(2, 1);
    expect(after.effective.y).toBeCloseTo(2, 1);

    // A/B on the same element: drop the effect and the viewBox stretches the
    // stroke exactly as it did before the fix.
    const before = await line.evaluate((node) => {
      const path = node as SVGPathElement;
      path.style.vectorEffect = 'none';
      const ctm = path.getScreenCTM();
      const strokeWidth = Number.parseFloat(getComputedStyle(path).strokeWidth);
      const scaleX = ctm?.a ?? 1;
      const scaleY = ctm?.d ?? 1;
      const measurement = {
        ctm: { a: scaleX, d: scaleY },
        strokeWidth,
        vectorEffect: getComputedStyle(path).vectorEffect,
        effective: { x: strokeWidth * scaleX, y: strokeWidth * scaleY },
      };
      path.style.vectorEffect = '';
      return measurement;
    });

    // The un-pinned stroke is wildly anisotropic; the pinned one is square.
    expect(before.effective.x / before.effective.y).toBeGreaterThan(2);
    expect(after.effective.x / after.effective.y).toBeCloseTo(1, 1);

    const report = { before, after };
    test.info().attachments.push({
      name: 'stroke-measurement.json',
      contentType: 'application/json',
      body: Buffer.from(JSON.stringify(report, null, 2)),
    });
    console.log(`STROKE_MEASUREMENT ${JSON.stringify(report)}`);
  });
});
