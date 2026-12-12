import { chromium } from '@playwright/test';
import fs from 'node:fs';
const AXE = fs.readFileSync('/Users/m1/daymark-verify/orig/node_modules/.pnpm/axe-core@4.13.0/node_modules/axe-core/axe.min.js','utf8');
const forecast = { latitude:51.5, longitude:-0.125, timezone:'Europe/London',
 current:{time:'2026-12-12T10:00',temperature_2m:8.2,apparent_temperature:6.4,relative_humidity_2m:70,dew_point_2m:3.1,weather_code:3,uv_index:1,wind_speed_10m:12,wind_direction_10m:180,wind_gusts_10m:20,is_day:1,precipitation:0,cloud_cover:80},
 hourly:{time:['2026-12-12T10:00','2026-12-12T11:00','2026-12-12T12:00','2026-12-12T13:00','2026-12-12T14:00'],temperature_2m:[8.2,8.4,8.6,8.8,9],precipitation_probability:[10,20,30,40,50],uv_index:[1,1,1,1,1],precipitation:[0,0,0,0,0],weather_code:[3,3,3,3,3],wind_speed_10m:[12,12,12,12,12],wind_gusts_10m:[20,20,20,20,20],snowfall:[0,0,0,0,0]},
 daily:{time:['2026-12-12','2026-12-13','2026-12-14'],weather_code:[3,2,61],temperature_2m_max:[11,10,9],temperature_2m_min:[4,3,2],uv_index_max:[1,2,1],sunrise:['2026-12-12T07:56','2026-12-13T07:57','2026-12-14T07:58'],sunset:['2026-12-12T15:50','2026-12-13T15:49','2026-12-14T15:48'],precipitation_probability_max:[60,40,20],precipitation_sum:[1,0.2,0],wind_gusts_10m_max:[29,30,28]}};
const air={current:{us_aqi:42,pm2_5:8,pm10:12,ozone:40,nitrogen_dioxide:10}};
function parseRGB(s){const m=s.match(/\d+/g);return m?m.slice(0,3).map(Number):null;}
function lum([r,g,b]){const f=c=>{c/=255;return c<=0.04045?c/12.92:Math.pow((c+0.055)/1.055,2.4);};return 0.2126*f(r)+0.7152*f(g)+0.0722*f(b);}
function cr(a,b){const la=lum(a),lb=lum(b);const hi=Math.max(la,lb),lo=Math.min(la,lb);return +((hi+0.05)/(lo+0.05)).toFixed(2);}

const b = await chromium.launch({ channel:'chrome' });
const out = {};
for (const [name, vp] of [['desktop',{width:1280,height:800}],['mobile',{width:390,height:844}]]) {
  const c = await b.newContext({ viewport: vp, deviceScaleFactor:1 });
  const p = await c.newPage();
  await p.route(/open-meteo\.com/, async (r)=>{const u=r.request().url();await r.fulfill({status:200,contentType:'application/json',body:JSON.stringify(u.includes('geocoding-api')?{results:[]}:u.includes('air-quality-api')?air:u.includes('models=')?{current:{temperature_2m:7.5,precipitation:0}}:forecast)});});
  await p.goto('http://127.0.0.1:4404/'); await p.waitForTimeout(1500);
  // focus each control and read the painted outline
  const focus = await p.evaluate(() => {
    const sels = ['.seg button', '.search input', '.btn.location', '.site-footer a'];
    const page = getComputedStyle(document.body).backgroundColor;
    return sels.map(sel => {
      const el = document.querySelector(sel); if (!el) return {sel, missing:true};
      el.focus();
      const s = getComputedStyle(el);
      const cs = getComputedStyle(document.querySelector('.card'));
      return { sel, outlineColor: s.outlineColor, outlineWidth: s.outlineWidth, outlineStyle: s.outlineStyle, offset: s.outlineOffset, page, card: cs.backgroundColor };
    });
  });
  const inputBorder = await p.evaluate(() => {
    const el = document.querySelector('.search input'); const s = getComputedStyle(el);
    return { borderColor: s.borderTopColor, bg: s.backgroundColor, page: getComputedStyle(document.body).backgroundColor };
  });
  await p.evaluate(AXE);
  const res = await p.evaluate(async () => await window.axe.run(document, { runOnly: ['wcag2a','wcag2aa','wcag21a','wcag21aa','wcag22aa','best-practice'] }));
  out[name] = {
    focus: focus.map(f => ({...f, ringVsPage: f.outlineColor ? cr(parseRGB(f.outlineColor), parseRGB(f.page)) : null})),
    inputBorder: {...inputBorder, borderVsPage: cr(parseRGB(inputBorder.borderColor), parseRGB(inputBorder.page)), borderVsCard: cr(parseRGB(inputBorder.borderColor), [242,250,252])},
    axe: { violations: res.violations.map(v=>({id:v.id, impact:v.impact, nodes:v.nodes.length})), incomplete: res.incomplete.map(v=>({id:v.id, nodes:v.nodes.length})) }
  };
  await c.close();
}
console.log(JSON.stringify(out,null,2));
await b.close();
