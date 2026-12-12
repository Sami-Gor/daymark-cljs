import { chromium } from '@playwright/test';
const forecast = { latitude:51.5, longitude:-0.125, timezone:'Europe/London',
 current:{time:'2026-12-12T10:00',temperature_2m:8.2,apparent_temperature:6.4,relative_humidity_2m:70,dew_point_2m:3.1,weather_code:3,uv_index:1,wind_speed_10m:12,wind_direction_10m:180,wind_gusts_10m:20,is_day:1,precipitation:0,cloud_cover:80},
 hourly:{time:['2026-12-12T10:00','2026-12-12T11:00','2026-12-12T12:00','2026-12-12T13:00','2026-12-12T14:00'],temperature_2m:[8.2,8.4,8.6,8.8,9],precipitation_probability:[10,20,30,40,50],uv_index:[1,1,1,1,1],precipitation:[0,0,0,0,0],weather_code:[3,3,3,3,3],wind_speed_10m:[12,12,12,12,12],wind_gusts_10m:[20,20,20,20,20],snowfall:[0,0,0,0,0]},
 daily:{time:['2026-12-12','2026-12-13','2026-12-14'],weather_code:[3,2,61],temperature_2m_max:[11,10,9],temperature_2m_min:[4,3,2],uv_index_max:[1,2,1],sunrise:['2026-12-12T07:56','2026-12-13T07:57','2026-12-14T07:58'],sunset:['2026-12-12T15:50','2026-12-13T15:49','2026-12-14T15:48'],precipitation_probability_max:[60,40,20],precipitation_sum:[1,0.2,0],wind_gusts_10m_max:[29,30,28]}};
const air={current:{us_aqi:42,pm2_5:8,pm10:12,ozone:40,nitrogen_dioxide:10}};
const b = await chromium.launch({ channel:'chrome' });
for (const [name,url,sel] of [['orig','http://127.0.0.1:4174/','.promo-temperature'],['rem','http://127.0.0.1:4404/','.promo-temperature']]) {
  const c = await b.newContext({ viewport:{width:1280,height:900}, deviceScaleFactor:1 });
  const p = await c.newPage();
  await p.route(/open-meteo\.com/, async r => { const u=r.request().url();
    await r.fulfill({status:200,contentType:'application/json',body:JSON.stringify(u.includes('geocoding-api')?{results:[]}:u.includes('air-quality-api')?air:u.includes('models=')?{current:{temperature_2m:7.5,precipitation:0}}:forecast)}); });
  await p.goto(url); await p.waitForTimeout(2000);
  const el = p.locator(sel).first();
  await el.screenshot({ path: `/tmp/card-${name}.png` });
  const box = await el.boundingBox();
  console.log(name, JSON.stringify(box));
  await c.close();
}
await b.close();
