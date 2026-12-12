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
  await expect(page.getByText('Daymark', { exact: true })).toBeVisible();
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
  await page.getByRole('button', { name: 'FR', exact: true }).click();
  await expect(page.getByText('La météo, sans le bruit.')).toBeVisible();
  await page.getByRole('button', { name: 'ES', exact: true }).click();
  await expect(page.getByText('El tiempo, sin ruido.')).toBeVisible();
  await page.getByRole('button', { name: 'EN', exact: true }).click();
  await expect(page.getByText('Weather without the noise.')).toBeVisible();
  await expect(page.getByText('8°', { exact: true }).first()).toBeVisible();
  await page.getByRole('button', { name: '°F', exact: true }).click();
  await expect(page.getByText('47°', { exact: true }).first()).toBeVisible();
});

test('searches for a place and requests the rounded cell', async ({ page }) => {
  await page.getByLabel('Location').fill('Paris');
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

test('links to the locale privacy policy', async ({ page }) => {
  await expect(page.getByRole('link', { name: 'Privacy' })).toHaveAttribute('href', '/privacy/en.html');
  await page.getByRole('button', { name: 'FR', exact: true }).click();
  await page.getByRole('link', { name: 'Confidentialité' }).click();
  await expect(page.getByRole('heading', { level: 1 })).toContainText('Confidentialité');
  await expect(page.getByText('Open-Meteo')).toBeVisible();
});
