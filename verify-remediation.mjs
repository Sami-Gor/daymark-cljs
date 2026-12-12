import { chromium } from '@playwright/test';
import fs from 'node:fs';

const forecast = (over={}) => ({ latitude:51.5, longitude:-0.125, timezone:'Europe/London',
 current:{time:'2026-12-12T10:00',temperature_2m:8.2,apparent_temperature:6.4,relative_humidity_2m:70,dew_point_2m:3.1,weather_code:3,uv_index:1,wind_speed_10m:12,wind_direction_10m:180,wind_gusts_10m:20,is_day:1,precipitation:0,cloud_cover:80, ...(over.current||{})},
 hourly:{time:['2026-12-12T10:00','2026-12-12T11:00','2026-12-12T12:00','2026-12-12T13:00','2026-12-12T14:00'],temperature_2m:[8.2,8.4,8.6,8.8,9],precipitation_probability:[10,20,30,40,50],uv_index:[1,1,1,1,1],precipitation:[0,0,0,0,0],weather_code:[3,3,3,3,3],wind_speed_10m:[12,12,12,12,12],wind_gusts_10m:[20,20,20,20,20],snowfall:[0,0,0,0,0], ...(over.hourly||{})},
 daily:{time:['2026-12-12','2026-12-13','2026-12-14'],weather_code:[3,2,61],temperature_2m_max:[11,10,9],temperature_2m_min:[4,3,2],uv_index_max:[1,2,1],sunrise:['2026-12-12T07:56','2026-12-13T07:57','2026-12-14T07:58'],sunset:['2026-12-12T15:50','2026-12-13T15:49','2026-12-14T15:48'],precipitation_probability_max:[60,40,20],precipitation_sum:[1,0.2,0],wind_gusts_10m_max:[29,30,28]}});
const air={current:{us_aqi:42,pm2_5:8,pm10:12,ozone:40,nitrogen_dioxide:10}};

async function open(url, payload, vp={width:1280,height:800}, mobile=false) {
  const b = await chromium.launch({ channel:'chrome' });
  const c = await b.newContext({ viewport: vp, deviceScaleFactor:1, isMobile: mobile, hasTouch: mobile });
  const p = await c.newPage();
  const errors = [];
  p.on('pageerror', e => errors.push(String(e)));
  await p.route(/open-meteo\.com/, async (r) => {
    const u = r.request().url();
    const body = u.includes('geocoding-api')?{results:[]}:u.includes('air-quality-api')?air:u.includes('models=')?{current:{temperature_2m:7.5,precipitation:0}}:payload;
    await r.fulfill({status:200,contentType:'application/json',body:JSON.stringify(body)});
  });
  await p.goto(url); await p.waitForTimeout(2200);
  return { b, c, p, errors };
}

const out = {};
// --- remediation build, desktop ---
{
  const { b, p, errors } = await open('http://127.0.0.1:4404/', forecast());
  out.desktop = await p.evaluate(() => {
    const cs = (sel, prop) => { const el=document.querySelector(sel); return el?getComputedStyle(el).getPropertyValue(prop):null; };
    const size = (sel) => { const el=document.querySelector(sel); return el?getComputedStyle(el).fontSize:null; };
    const rect = (sel) => { const el=document.querySelector(sel); if(!el) return null; const r=el.getBoundingClientRect(); return {w:Math.round(r.width),h:Math.round(r.height)}; };
    const metas = [...document.querySelectorAll('.section-meta')].map(e=>e.textContent.trim());
    const promo = [...document.querySelectorAll('.promo-card')].map(e=>({cls:e.className, radius:getComputedStyle(e).borderRadius, bg:getComputedStyle(e).backgroundImage.slice(0,52)}));
    const cards = [...document.querySelectorAll('.card')];
    return {
      themeColor: document.querySelector('meta[name=theme-color]')?.content,
      h1: document.querySelector('h1')?.textContent,
      place: size('.place-name'), temp: size('.hero-temp'), tempColor: cs('.hero-temp','color'),
      cue: size('.day-cue-emoji'),
      bodyLineHeight: cs('body','line-height'), smoothing: cs('body','-webkit-font-smoothing'),
      sup: { verticalAlign: cs('.temp-unit','vertical-align'), lineHeight: cs('.temp-unit','line-height') },
      dew: { badgeSize: size('.hero-meta .badge'), badgeFamily: (cs('.hero-meta .badge','font-family')||'').split(',')[0], valueSize: size('.dew-temp') },
      metaCount: metas.length, metas,
      promoCount: promo.length, promo,
      cardCount: cards.length,
      cardRadius: cs('.card','border-radius'), cardBorder: cs('.card','border-width'),
      grid: { cols: getComputedStyle(document.querySelector('.content-grid')).gridTemplateColumns.split(' ').filter(Boolean).length, gap: getComputedStyle(document.querySelector('.content-grid')).gap },
      focusOutline: cs('.search input','outline-color'),
      targets: ['.btn','.seg button','.search input','.results button','.site-footer a'].map(sel=>{const r=rect(sel); return {sel, ...r};}),
      voice: !!document.querySelector('.voice-band'),
      fonts: { status: document.fonts.status, fraunces: document.fonts.check('500 156px Fraunces'), jakarta: document.fonts.check('400 16px "Plus Jakarta Sans"'), mono: document.fonts.check('400 10px "DM Mono"') },
      chart: (()=>{const path=document.querySelector('.trend-line'); if(!path) return null; const ctm=path.getScreenCTM(); return {vectorEffect:getComputedStyle(path).vectorEffect, strokeX:+(2*ctm.a).toFixed(2), strokeY:+(2*ctm.d).toFixed(2), d:(path.getAttribute('d')||'').slice(0,60)};})()
    };
  });
  out.desktopErrors = errors;
  await p.screenshot({ path: '/tmp/rem-desktop-full.png', fullPage: true });
  await p.screenshot({ path: '/tmp/rem-desktop-viewport.png' });
  await b.close();
}
// --- original, desktop (for the same measurements) ---
{
  const { b, p } = await open('http://127.0.0.1:4174/', forecast());
  out.original = await p.evaluate(() => {
    const cs=(s,p)=>{const e=document.querySelector(s);return e?getComputedStyle(e).getPropertyValue(p):null;};
    const size=(s)=>{const e=document.querySelector(s);return e?getComputedStyle(e).fontSize:null;};
    const unit=document.querySelector('.current-temp sup');
    const temp=document.querySelector('.current-temp');
    const r=(el)=>{const b=el.getBoundingClientRect();return {top:Math.round(b.top),bottom:Math.round(b.bottom)};};
    return {
      themeColor: document.querySelector('meta[name=theme-color]')?.content,
      place: size('.place-title'), temp: size('.current-temp'),
      sup:{verticalAlign:cs('.current-temp sup','vertical-align'), lineHeight:cs('.current-temp sup','line-height')},
      metaCount: document.querySelectorAll('.section-meta').length,
      metas: [...document.querySelectorAll('.section-meta')].map(e=>e.textContent.trim()),
      promoRadius: cs('.promo-card','border-radius'),
      bodyLineHeight: cs('body','line-height'), smoothing: cs('body','-webkit-font-smoothing'),
      dewPill: size('.dew-pill') || null,
      cue: size('.day-cue-emoji'),
      unitOffset: unit && temp ? { unitTop: r(unit).top - r(temp).top } : null
    };
  });
  await p.screenshot({ path: '/tmp/orig-desktop-full.png', fullPage: true });
  await b.close();
}
// --- remediation build, mobile ---
{
  const { b, p } = await open('http://127.0.0.1:4404/', forecast(), {width:390,height:844}, true);
  out.mobile = await p.evaluate(() => {
    const size=(s)=>{const e=document.querySelector(s);return e?getComputedStyle(e).fontSize:null;};
    const rect=(s)=>{const e=document.querySelector(s);if(!e)return null;const r=e.getBoundingClientRect();return {w:Math.round(r.width),h:Math.round(r.height)};};
    return { place:size('.place-name'), temp:size('.hero-temp'), cue:size('.day-cue-emoji'),
      gridCols: getComputedStyle(document.querySelector('.content-grid')).gridTemplateColumns.split(' ').filter(Boolean).length,
      targets: ['.btn','.seg button','.search input','.site-footer a'].map(s=>({s, ...rect(s)})),
      overflow: document.documentElement.scrollWidth - document.documentElement.clientWidth };
  });
  await p.screenshot({ path: '/tmp/rem-mobile-full.png', fullPage: true });
  await b.close();
}
// --- malformed date ---
{
  const { b, p, errors } = await open('http://127.0.0.1:4404/', forecast({current:{time:'2026-AB-12T10:00'}}));
  out.malformedDate = await p.evaluate(() => ({
    bodyLen: document.body.innerText.trim().length,
    cards: document.querySelectorAll('.card').length,
    h1: document.querySelector('h1')?.textContent ?? null,
    dateLine: document.querySelector('.date-line')?.textContent ?? null
  }));
  out.malformedErrors = errors;
  await b.close();
}
// --- null temps in the chart ---
{
  const { b, p } = await open('http://127.0.0.1:4404/', forecast({hourly:{temperature_2m:[8.2,null,8.6,null,9]}}));
  out.nullChart = await p.evaluate(() => ({
    dots: document.querySelectorAll('.trend-dot').length,
    values: document.querySelectorAll('.trend-value').length,
    d: document.querySelector('.trend-line')?.getAttribute('d') ?? null,
    hasNaN: /NaN|undefined/.test(document.querySelector('.trend-line')?.getAttribute('d') ?? '')
  }));
  await b.close();
}
console.log(JSON.stringify(out, null, 2));
