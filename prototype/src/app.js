/* glm-quota-notify UI prototype: behaviour. Throwaway code; all state lives in memory. */
(() => {
'use strict';
window.addEventListener('error', e => { const d = document.createElement('div'); d.className = 'jserr'; d.textContent = 'JS error: ' + e.message; document.body.appendChild(d); });

/* ---------- helpers ---------- */
const $ = (s, r = document) => r.querySelector(s);
const $$ = (s, r = document) => [...r.querySelectorAll(s)];
const esc = s => String(s).replace(/[&<>"]/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]));
/* Wrap Latin and digit runs in one span. First glue what must never break apart with a non-breaking space:
   the groups of one number, a number to its unit, a Latin word to the Chinese that follows it, the two halves
   of "636,000 / 720,000". */
const NB = String.fromCharCode(160);
const glue = s => s
  .replace(/(\d) (?=\d)/g, '$1' + NB)
  .replace(/(\d[%:]?) (?=[^\s\d])/g, '$1' + NB)
  .replace(/([A-Za-z%]) (?=[\u4e00-\u9fff])/g, '$1' + NB)
  .replace(/\/ (?=\d)/g, '/' + NB);
/* A number and its unit are one unbreakable piece. The space between them is made non-breaking above; the unit
   word itself, two characters that a line may otherwise break in the middle of, is held together with the number. */
const PAIR = /(<span class="l">\s*\d[\d.,:]*\u00a0<\/span>(?:小时|分钟|秒钟?|积分|次调用|个|次|周|天|条|倍|万|亿)|<span class="l">\s*\d[\d.,:]*\u00a0<\/span><span class="l">Token<\/span>)/g;
/* Words that a line must not break in the middle of: Chinese has no spaces to break at, and a browser that
   balances lines will split a two-character word to even them out. */
const WHOLE = /(自动重置|无法撤销|同时开启|最长|未确认|无法发送|无法更新)/g;
/* the runs of digits and Latin are wrapped so that a number keeps its digits together; a space that opens a run stays outside
   the span, since inside it a line could not break there ("11 小时 20 分钟" has to break before the 20) */
const tx = s => esc(glue(s)).replace(/([0-9A-Za-z%.,:/+\-\u2212\u00a5\s]+)/g, (m) => { const lead = m.match(/^\s*/)[0], run = m.slice(lead.length); return run ? lead + '<span class="l">' + run + '</span>' : lead; }).replace(PAIR, '<span class="nb">$1</span>').replace(WHOLE, '<span class="nb">$1</span>');
/* Text built through tx is glued there. Everything else written straight into the page, static markup and raw
   templates alike, is glued here: once on start, then on every change. glue never matches its own output, so the
   observer cannot wake itself. The prototype's control bar is left alone. */
function glueTree(root) {
  const walker = document.createTreeWalker(root, NodeFilter.SHOW_TEXT);
  for (let n = walker.nextNode(); n; n = walker.nextNode()) {
    const par = n.parentElement; if (!par || par.closest('.pbar')) continue;
    const t = n.nodeValue, g = glue(t); if (g !== t) n.nodeValue = g;
  }
}
function watchText() {
  new MutationObserver(ms => ms.forEach(m => m.type === 'characterData' ? glueTree(m.target) : m.addedNodes.forEach(glueTree)))
    .observe($('#screen'), { subtree: true, childList: true, characterData: true });
}
/* One child, so a flex parent adds no gaps inside the text. The optional ghost holds a line's height without showing it. */
const put = (el, s, ghost) => { el.innerHTML = s ? '<span' + (ghost ? ' style="visibility:hidden"' : '') + '>' + tx(s) + '</span>' : ''; };
const num = n => Math.round(n).toLocaleString('en-US');

/* ---------- time: instants are absolute ms; fields are read in Asia/Shanghai (UTC+8, no DST) ---------- */
const TZ = 8 * 3600e3, SEC = 1000, MIN = 60e3, HOUR = 3600e3, DAY = 86400e3;
const bj = t => new Date(t + TZ);
const pad = n => String(n).padStart(2, '0');
const hm = t => { const c = bj(t); return pad(c.getUTCHours()) + ':' + pad(c.getUTCMinutes()); };
const hms = t => { const c = bj(t); return hm(t) + ':' + pad(c.getUTCSeconds()); };
const WD = ['周日', '周一', '周二', '周三', '周四', '周五', '周六'];
const dayNum = t => Math.floor((t + TZ) / DAY);
const md = t => { const c = bj(t); return (c.getUTCMonth() + 1) + ' 月 ' + c.getUTCDate() + ' 日'; };
/* Today "17:42", tomorrow "明天 21:35", later this week "周五 21:35", otherwise "12 月 3 日 16:20". */
const when = (t, now) => { const d = dayNum(t) - dayNum(now); return d === 0 ? hm(t) : d === 1 ? '明天 ' + hm(t) : d < 7 ? WD[bj(t).getUTCDay()] + ' ' + hm(t) : md(t) + ' ' + hm(t); };
/* Durations in Chinese units at minute precision. Countdowns round up so they never show zero;
   estimates round down so they never overstate. Seconds appear only on a reset's expiry. */
function dur(ms, mode) {
  if (!(ms > 0)) return '不到 1 分钟';
  const c = mode === 'ceil', s = c ? Math.ceil(ms / SEC) : Math.floor(ms / SEC);
  const d = Math.floor(s / 86400), h = Math.floor(s / 3600) % 24, m = Math[c ? 'ceil' : 'floor']((s % 3600) / 60);
  if (d) return d + ' 天' + (h ? ' ' + h + ' 小时' : '');
  if (h) return h + ' 小时' + (m ? ' ' + m + ' 分钟' : '');
  return m ? m + ' 分钟' : '不到 1 分钟';
}
/* a reset's last hour counts down per second, in the Clock app's notation: 41:59 */
const durExp = ms => ms >= HOUR ? dur(ms, 'ceil') : Math.floor(ms / MIN) + ':' + pad(Math.floor(ms / SEC) % 60);
const ageText = age => age < 5 * SEC ? '刚才' : age < MIN ? Math.floor(age / SEC) + ' 秒前' : age < HOUR ? Math.floor(age / MIN) + ' 分钟前' : Math.floor(age / HOUR) + ' 小时前';

/* ---------- icons: own line icons on a 24 grid, about 1.7 to 2.2 thick ---------- */
const SOLID = 'fill="currentColor" stroke="currentColor" stroke-width="1.4" stroke-linejoin="round"';
const ICON = {
  sliders: '<path d="M4 7h8.6M17.4 7H20M4 17h2.6M11.4 17H20"/><circle cx="15" cy="7" r="2.2"/><circle cx="9" cy="17" r="2.2"/>',
  back: '<path d="M14.5 5.5L8 12l6.5 6.5"/>',
  gauge: '<path d="M6.72 19.94A9.2 9.2 0 1 1 17.28 19.94"/><path d="M12 13.4l4.1-4.9"/><circle cx="12" cy="13.4" r="1.4" fill="currentColor" stroke="none"/>',
  chart: '<path d="M4 3.5v15a1.5 1.5 0 0 0 1.5 1.5H21"/><path d="M8.6 16.5v-5.2M13 16.5V8.2M17.4 16.5v-2.8"/>',
  clock: '<circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/>',
  chev: '<path d="M6 9.4l6 5.8 6-5.8"/>',
  chevr: '<path d="M9 5.6l6.4 6.4L9 18.4"/>',
  chevd: '<path d="m6 9 6 6 6-6"/>',
  settings: '<path d="M12.22 2h-.44a2 2 0 0 0-2 2v.18a2 2 0 0 1-1 1.73l-.43.25a2 2 0 0 1-2 0l-.15-.08a2 2 0 0 0-2.73.73l-.22.38a2 2 0 0 0 .73 2.73l.15.1a2 2 0 0 1 1 1.72v.51a2 2 0 0 1-1 1.74l-.15.09a2 2 0 0 0-.73 2.73l.22.38a2 2 0 0 0 2.73.73l.15-.08a2 2 0 0 1 2 0l.43.25a2 2 0 0 1 1 1.73V20a2 2 0 0 0 2 2h.44a2 2 0 0 0 2-2v-.18a2 2 0 0 1 1-1.73l.43-.25a2 2 0 0 1 2 0l.15.08a2 2 0 0 0 2.73-.73l.22-.39a2 2 0 0 0-.73-2.73l-.15-.08a2 2 0 0 1-1-1.74v-.5a2 2 0 0 1 1-1.74l.15-.09a2 2 0 0 0 .73-2.73l-.22-.38a2 2 0 0 0-2.73-.73l-.15.08a2 2 0 0 1-2 0l-.43-.25a2 2 0 0 1-1-1.73V4a2 2 0 0 0-2-2z"/><circle cx="12" cy="12" r="3"/>',
  copy: '<rect width="14" height="14" x="8" y="8" rx="2" ry="2"/><path d="M4 16c-1.1 0-2-.9-2-2V4c0-1.1.9-2 2-2h10c1.1 0 2 .9 2 2"/>',
  bell: '<path d="M10.268 21a2 2 0 0 0 3.464 0"/><path d="M3.262 15.326A1 1 0 0 0 4 17h16a1 1 0 0 0 .74-1.673C19.41 13.956 18 12.499 18 8A6 6 0 0 0 6 8c0 4.499-1.411 5.956-2.738 7.326"/>',
  xmark: '<path d="M6 6l12 12M18 6L6 18"/>',
  check: '<path d="M4.8 12.6l4.8 4.9L19.2 6.8"/>',
  plus: '<path d="M12 5v14M5 12h14"/>',
  key: '<circle cx="7.6" cy="15.6" r="4.6"/><circle cx="7.6" cy="15.6" r="1.6"/><path d="M11 12.3l9.2-9.2M16.4 7l2.9 2.9M13.4 10l1.9 1.9"/>',
  reset: '<path d="M3 12a9 9 0 1 0 9-9 9.75 9.75 0 0 0-6.74 2.74L3 8"/><path d="M3 3v5h5"/>',
  tri: '<path d="m21.73 18-8-14a2 2 0 0 0-3.48 0l-8 14A2 2 0 0 0 4 21h16a2 2 0 0 0 1.73-3Z"/><path d="M12 9v4"/><path d="M12 17h.01"/>',
  info: '<circle cx="12" cy="12" r="10"/><path d="M12 16v-4"/><path d="M12 8h.01"/>',
  gift: '<rect x="3" y="8" width="18" height="4" rx="1"/><path d="M12 8v13"/><path d="M19 12v7a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2v-7"/><path d="M7.5 8a2.5 2.5 0 0 1 0-5A4.8 8 0 0 1 12 8a4.8 8 0 0 1 4.5-5 2.5 2.5 0 0 1 0 5"/>',
  refresh: '<path d="M3 12a9 9 0 0 1 9-9 9.75 9.75 0 0 1 6.74 2.74L21 8"/><path d="M21 3v5h-5"/><path d="M21 12a9 9 0 0 1-9 9 9.75 9.75 0 0 1-6.74-2.74L3 16"/><path d="M8 16H3v5"/>',
  arrowr: '<path d="M5 12h14"/><path d="m12 5 7 7-7 7"/>',
  warn: `<path fill="currentColor" stroke="currentColor" stroke-width="1.6" stroke-linejoin="round" d="M12 3.8L21.5 20.1H2.5Z"/><path stroke="var(--bg)" stroke-width="2.2" d="M12 10.2v4.2"/><circle cx="12" cy="17.4" r="1.15" fill="var(--bg)" stroke="none"/>`,
};
const svg = name => '<svg class="i" viewBox="0 0 24 24" aria-hidden="true">' + ICON[name] + '</svg>';
const CHEV = '<svg class="i" viewBox="0 0 24 24" aria-hidden="true">' + ICON.chevr + '</svg>';

/* ---------- fake but reconciled data (sources: docs/research/2026-11-25-glm-coding-plan-ui-facts.md) ---------- */
/* Pro = 12,000 credits per Five-Hour Window and 60,000 per Weekly Cycle; Lite = 2,000 and 10,000; Max = 28,000 and 140,000.
   The Weekly Cycle resets 7 days after the order. Peak Hours are Mon-Fri 14:00-18:00 Asia/Shanghai. */
/* A plan sets the allowances. It is a fact about an account and never the account's name. */
const PLANS = { Pro: { name: 'Pro 套餐', w5: 12000, wk: 60000 }, Lite: { name: 'Lite 套餐', w5: 2000, wk: 10000 }, Max: { name: 'Max 套餐', w5: 28000, wk: 140000 } };
/* Accounts are just accounts: any number, each with a name and the plan the app reads from the quota endpoint. The
   name is whatever its owner knows the account by: a nickname, a phone number or the name of its API key. The three
   samples show one of each. Most owners have one account, and nothing about switching is shown then.
   KEYS holds the accounts in use; the variable keeps the glossary's word for the monitored thing, Monitored Key. */
const POOL = [{ id: 'pro', plan: 'Pro', name: '小明', key: '5f2c...R7t' }, { id: 'lite', plan: 'Lite', name: '138 0013 8000', key: '9d1e...k4Q' }, { id: 'max', plan: 'Max', name: 'dev-key', key: 'c07a...Xz2' }];
let KEYS = [];
const label = k => k.name;
/* Burn Rate from the owner's own history, per regime. Used while the current window has no requests to measure. */
const HIST = { pro: { peak: 3400, off: 1650 }, lite: { peak: 1130, off: 550 }, max: { peak: 7900, off: 3850 } };
const at = (d, h, m, s) => Date.UTC(2026, 10, d, h, m, s || 0) - TZ;   // a day of Nov 2026, Asia/Shanghai
const DEC22 = Date.UTC(2026, 11, 22, 23, 59, 0) - TZ;                   // campaign resets expire 22 Dec 23:59
const RESETS = () => [{ k: 'h', exp: DEC22 }, { k: 'w', exp: DEC22 }];
const snap = o => Object.assign({ r5: at(26, 17, 42), rw: at(30, 21, 35), resets: RESETS(), s: 7440, burn: 2750, sw: 28200 }, o);
const LITE = { r5: null, rw: at(29, 1, 20), resets: [], s: 2000, burn: 0, sw: 4400 };
const MAXS = { r5: at(26, 16, 50), rw: at(28, 9, 0), resets: [], s: 21000, burn: 0, sw: 98000 };
const T0 = at(26, 16, 20, 7);                                             // Thu 26 Nov 2026, 16:20:07, inside Peak Hours
/* One scenario per moment the owner lives through. agent: a request loop is still running against this key. */
const SC = {
  normal:   { label: '正常',         t: T0,                 fetched: 2000,      pro: snap({}) },
  low:      { label: '余量紧张 28%', t: T0,                 fetched: 2000,      pro: snap({ s: 3360, burn: 1100 }) },
  crit:     { label: '余量紧张 9%',  t: T0,                 fetched: 2000,      pro: snap({ s: 1080, burn: 1800 }) },
  pace:     { label: '重置前将用完', t: T0,                 fetched: 2000,      pro: snap({ s: 6600, burn: 22000 }) },
  out:      { label: '已用完',       t: T0,  agent: true,   fetched: 3000,      pro: snap({ r5: at(26, 16, 48, 21), s: 0, burn: 0, sw: 7200 }) },
  idle:     { label: '未开始计时',   t: T0,                 fetched: 2000,      pro: snap({ r5: null, s: 12000, burn: 0, sw: 42600 }) },
  weeklow:  { label: '每周紧张',     t: T0,                 fetched: 2000,      pro: snap({ rw: at(27, 21, 35), s: 7440, burn: 2750, sw: 3600 }) },
  weekout:  { label: '每周用完',     t: T0,  agent: true,   fetched: 3000,      pro: snap({ s: 4560, burn: 0, sw: 0 }) },
  resetq:   { label: '用完，重置还是等', t: T0, agent: true, fetched: 3000, pro: snap({ r5: at(26, 17, 20), s: 0, burn: 5000, sw: 52000 }) },   /* the owner's question of 2026-12-01: used up, an hour to the refresh, a reset in hand */
  offpeak:  { label: '非高峰时段',   t: at(26, 19, 5),      fetched: 9000,      pro: snap({ r5: at(26, 21, 42), resets: [], s: 6600, burn: 1375, sw: 51000 }) },
  peaksoon: { label: '即将进入高峰时段',   t: at(26, 13, 52, 10), fetched: 5000,      pro: snap({ r5: at(26, 18, 7), s: 8400, burn: 800, sw: 51000 }) },
  resetsoon:{ label: '即将重置',     t: at(26, 17, 17, 0),  fetched: 1500,      pro: snap({ s: 4560, burn: 0 }) },
  night:    { label: '昨夜被系统中断', t: T0,                 fetched: 2000,      pro: snap({}), night: [['01:10', '04:22'], ['05:30', '06:58']] },
  autoexp:  { label: '重置额度 90 秒后过期', t: T0,           fetched: 2000,      pro: snap({ resets: [{ k: 'h', exp: T0 + 90 * SEC }] }) },
  autoreset: { label: '自动重置后', t: T0,                 fetched: 2000,      pro: snap({ resets: [], s: 12000, r5: null, burn: 0 }), autoAgo: 2 * MIN, autoKind: 'h' },
  resetexp:  { label: '重置额度即将过期', t: T0,                 fetched: 2000,      pro: snap({ resets: [{ k: 'h', exp: T0 + 42 * MIN }, { k: 'w', exp: DEC22 }] }) },
  stale:    { label: '更新失败',     t: T0,                 fetched: -12 * MIN, fail: '网络连接失败', pro: snap({ s: 1080, burn: 1800 }) },
  badkey:   { label: 'Key 已失效',   t: T0,                 fetched: -3 * MIN,  fail: '令牌已过期或验证不正确', failKind: 'key', pro: snap({}) },
  degraded: { label: '后台受限',     t: T0,                 fetched: 4000, res: true, pro: snap({}) },
  await:    { label: '等待确认',     t: at(26, 16, 48, 40), agent: true, fetched: -40 * SEC, pro: snap({ r5: at(26, 16, 48, 21), s: 0, burn: 0, sw: 7200 }) },
};
/* the other account is the one in trouble while the owner is looking at this one; many: needs at least two */
SC.otherkey = { label: '另一账号紧张', t: T0, fetched: 2000, pro: snap({}), lite: Object.assign({}, LITE, { r5: at(26, 17, 5), s: 180, burn: 900 }), mon: 'resident', many: true };
Object.keys(SC).forEach(id => { SC[id].lite = SC[id].lite || LITE; SC[id].max = SC[id].max || MAXS; SC[id].mon = 'resident'; });

/* stats: a ledger that closes. Every completed Weekly Cycle granted the full weekly credits and splits into
   used, left over when a Five-Hour Window ended, left over when the cycle ended, and resets that expired. */
const CYC = [[55200,2400,1200,1200],[49800,5400,2400,2400],[58100,0,1900,0],[47400,5400,3600,3600],[52000,3200,2400,2400],[56400,2400,0,1200],
             [51300,5100,1200,2400],[54900,2400,1500,1200],[46200,6600,3600,3600],[57600,2400,0,0],[52800,2400,2400,2400],[54300,700,1400,3600]];
const CUR = { used: [2100, 9400, 8900, 11400], win: 1700, days: ['一', '二', '三', '四'] };   // Mon 23 Nov 21:35 to Thu 16:20
const CYC0 = Date.UTC(2026, 7, 31, 21, 35) - TZ;                                               // first listed cycle starts Mon 31 Aug 2026
const SPEED = { pro: [['高峰时段', 3400], ['非高峰时段', 1650], ['平均', 2100]], lite: [['高峰时段', 1130], ['非高峰时段', 550], ['平均', 700]], max: [['高峰时段', 7900], ['非高峰时段', 3850], ['平均', 4900]] };
const COVER = { pro: ['监控覆盖率 98%'], lite: ['监控覆盖率 96%'], max: ['监控覆盖率 99%'], all: ['监控覆盖率 98%'] };
const PRICES = { Pro: { basis: '按 Pro 月付标价 ¥538 折算', per: 538 / (60000 * 30 / 7) } };      // list price per credit, only where one is published

/* ---------- statistics: what the plan's usage endpoints return ---------- */
/* The official client asks (docs/research/2026-11-25-glm-coding-plan-ui-facts.md, sections 4 and 5): usage-detail for today by
   the hour and for the last 7 or 30 days by the day, per model, with cached and uncached input, output and the credits each cost;
   activity for a year by the day. The monitor's own samples give every Five-Hour Window its curve. A model's credits are
   (uncached input x its coefficient + cached input x its coefficient + output x its coefficient) / 10000, halved outside
   Peak Hours. The sample closes with the ledger above: a day's credits are those of its windows. */
const MOM = (m, d, h, mi) => Date.UTC(2026, m - 1, d, h, mi) - TZ;   // a moment of 2026, Asia/Shanghai
const W5 = 12000;
/* The Five-Hour Windows of the last seven days, the one in progress first: when each opened, when it refreshes, what was spent
   in it. Sunday the 22nd had no request, so it has no window. The cycle that began on Monday 21:35 holds 900 + 15,540 +
   10,800 + 4,560 = 31,800 spent; the one before held 35,600 + 11,000 + 11,000 = 57,600, its windows leaving 1,400 at their
   refresh and 1,000 at the end of the cycle */
const WINDOWS = [
  { s: MOM(11, 26, 12, 42), used: 4560, cur: true },
  { s: MOM(11, 25, 10, 10), used: 10800 },
  { s: MOM(11, 24, 14, 6), used: 3640 },
  { s: MOM(11, 24, 9, 5), used: 11900 },
  { s: MOM(11, 23, 16, 48), used: 11900 },   // opens before the cycle and ends in it: 11,000 before 21:35, 900 after
  { s: MOM(11, 21, 10, 30), used: 11000 },
  { s: MOM(11, 20, 19, 40), used: 11800 },
  { s: MOM(11, 20, 14, 2), used: 11900 },
  { s: MOM(11, 20, 9, 0), used: 11900 },
].map(w => Object.assign(w, { e: w.s + 5 * HOUR, cap: W5, left: W5 - w.used }));
const CYC_START = MOM(11, 23, 21, 35);
CUR.used = [900, 15540, 10800, 4560];   // Mon 23 (from 21:35), Tue, Wed, Thu so far
CUR.win = WINDOWS.filter(w => !w.cur && w.e > CYC_START).reduce((a, w) => a + w.left, 0);
CYC[11] = [57600, 1400, 1000, 0];

/* ---------- the models, the days and the hours ---------- */
const MODELS = [
  { code: 'glm-5.4', name: 'GLM-5.4', cin: 4.6, ccached: 1.1, cout: 16, mix: .66, ctx: 42000, cache: .62, out: 2100 },
  { code: 'glm-5.3', name: 'GLM-5.3', cin: 6.9, ccached: 1.7, cout: 24, mix: .18, ctx: 38000, cache: .58, out: 2400 },
  { code: 'glm-5.3-flash', name: 'GLM-5.3-Flash', cin: 1.15, ccached: .28, cout: 4, mix: .16, ctx: 14000, cache: .5, out: 600 },
];
const DAY0 = MOM(9, 28, 0, 0);   // the first of sixty days, a Monday as the cycles are counted
const WK = [1, 1.12, 1.08, 1.18, .92, .38, .22], WKS = WK.reduce((a, b) => a + b, 0);   // how a cycle's credits spread over its days
const FIXED = [35600, 11000, 0, 11900, 15540, 10800, 4560];   // Fri 20 to Thu 26: what the windows of each day spent, before midnight divides them
const HPROF = [.03, .02, .02, .01, .01, .02, .06, .25, .7, 1.25, 1.35, 1.2, .45, .55, 1.45, 1.5, 1.45, 1.3, .85, .6, .85, .85, .55, .25];   // a working day by the hour
const EPROF = [.02, .01, .01, .01, .01, .01, .03, .1, .4, .8, 1, .9, .5, .5, .9, 1.1, 1.2, 1.1, .9, .9, 1, .9, .6, .3];                      // a day away from work
const rndGen = seed => { let s = seed; return () => { s = (s * 1103515245 + 12345) % 2147483648; return s / 2147483648; }; };
const NOWH = 16 + 20 / 60;   // the hour of the snapshot inside its day
const inPeak = (h, dow) => dow < 5 && h >= 14 && h < 18;

function buildUsage() {
  const r = rndGen(20261126), days = [];
  for (let d = 0; d < 60; d++) {
    const t = DAY0 + d * DAY, dow = d % 7, wknd = dow >= 5, aimed = d >= 53 ? FIXED[d - 53] : Math.round(CYC[4 + Math.floor(d / 7)][0] * WK[dow] / WKS * (.9 + .2 * r()) / 10) * 10;
    /* the credits of each hour: those of the windows open in the day, spread evenly over the time each was open (the one in
       progress up to the snapshot); a day without a window follows a profile */
    const hours = Array(24).fill(0), ws = WINDOWS.filter(w => w.e > t && w.s < t + DAY);
    if (ws.length) ws.forEach(w => { const a = w.s, b = w.cur ? T0 : w.e; for (let h = 0; h < 24; h++) hours[h] += w.used * Math.max(0, Math.min(b, t + (h + 1) * HOUR) - Math.max(a, t + h * HOUR)) / (b - a); });
    else { const p = (wknd ? EPROF : HPROF).map(v => v * (.7 + .6 * r())), ps = p.reduce((a, b) => a + b, 0); for (let h = 0; h < 24; h++) hours[h] = aimed * p[h] / ps; }
    const credits = ws.length ? hours.reduce((a, b) => a + b, 0) : aimed;   // a window that crosses midnight is spent on both of its days
    /* the share of the day spent in Peak Hours decides the rate its tokens were charged at */
    const w = hours.map(v => v / (credits || 1)), pk = w.reduce((a, v, h) => a + (inPeak(h, dow) ? v : 0), 0), f = pk + (1 - pk) * .5;
    /* tokens and calls per model, scaled so that the credits come out as the windows spent them */
    let raw = 0;
    const parts = MODELS.map(m => {
      const calls = credits ? Math.max(1, Math.round(credits / 13.4 * m.mix * (.8 + .4 * r()))) : 0;
      const tin = calls * m.ctx * (1 - m.cache) * (.7 + .6 * r()), tcached = calls * m.ctx * m.cache * (.8 + .4 * r()), tout = calls * m.out * (.7 + .6 * r());
      const base = (tin * m.cin + tcached * m.ccached + tout * m.cout) / 1e4; raw += base * f;
      return { calls, tin, tcached, tout, base };
    });
    const k = raw ? credits / raw : 0;
    const models = parts.map((p, i) => { const m = MODELS[i];
      const cIn = p.tin * k * m.cin / 1e4 * f, cCached = p.tcached * k * m.ccached / 1e4 * f, cOut = p.tout * k * m.cout / 1e4 * f;
      return { code: m.code, name: m.name, calls: p.calls, tin: p.tin * k, tcached: p.tcached * k, tout: p.tout * k, cIn, cCached, cOut, credits: cIn + cCached + cOut, peakCredits: p.base * k * pk, tokens: (p.tin + p.tcached + p.tout) * k }; });
    const sum = key => models.reduce((a, m) => a + m[key], 0);
    days.push({ d, t, dow, wknd, credits, hours, models, calls: sum('calls'), tokens: sum('tokens'), tin: sum('tin'), tcached: sum('tcached'), tout: sum('tout'),
      cIn: sum('cIn'), cCached: sum('cCached'), cOut: sum('cOut'), peakCredits: sum('peakCredits') });
  }
  /* today by the hour, as the monitor reports it: a total for each hour, which takes the day's mix of the models and of the
     kinds of token; the same share of a day stands for any part of it */
  const today = days[59];
  const part = (day, g) => { const c = {}; for (const k of ['calls', 'tokens', 'tin', 'tcached', 'tout', 'cIn', 'cCached', 'cOut', 'peakCredits']) c[k] = day[k] * g; c.models = day.models.map(m => ({ credits: m.credits * g, tokens: m.tokens * g, calls: m.calls * g })); return c; };
  const hoursT = today.hours.map((c, h) => Object.assign(part(today, c / (today.credits || 1)), { h, credits: c }));
  /* twenty weeks of activity by the day: the sixty days as they are, the eighty before them at the plan's usual pace, some Sundays quiet */
  const r2 = rndGen(1130), act = [];
  for (let d = 59 - 139; d < 60; d++) {
    const t = DAY0 + d * DAY, dow = ((d % 7) + 7) % 7;
    if (d >= 0) { const day = days[d]; act.push({ t, tokens: day.tokens, credits: day.credits, calls: day.calls }); continue; }
    const credits = dow === 6 && r2() < .6 ? 0 : Math.round((46000 + r2() * 10000) * WK[dow] / WKS * (.7 + .6 * r2()) / 10) * 10;
    act.push({ t, tokens: credits * (3200 + r2() * 800), credits, calls: Math.round(credits / 13.4 * (.8 + .4 * r2())) });
  }
  return { days, today, hoursT, act, part, nowH: NOWH };
}
const USAGE = buildUsage();

/* ---------- prototype state (URL-addressable so every screen can be screenshotted) ---------- */
const q = new URLSearchParams(location.search);
/* The names three links had while a reset was called a card; they still open the same screens */
['state', 'notif', 'open'].forEach(k => { const v = { cardexp: 'resetexp', cardgot: 'resetgot', cards: 'resets' }[q.get(k)]; if (v) q.set(k, v); });
/* Automatic reset: off; when an allowance has 1 % left; one minute before a reset runs out; or both rules at once, the best
   of them. Each way is an id, the name the settings row shows, the note under it in the chooser, and what the monitor page says. */
const AUTO = [
  ['off', '关闭', '不自动使用', ''],
  ['low', '余量不足时', '额度剩 1% 时使用', '余量剩 1% 时'],
  ['expiring', '即将过期时', '过期前 1 分钟使用', '过期前 1 分钟'],
  ['auto', '自动', '两条规则同时开启', '余量剩 1% 或过期前 1 分钟'],
];
const st = {
  variant: ['A', 'B', 'C'].includes(q.get('variant')) ? q.get('variant') : 'B',
  sc: SC[q.get('state')] ? q.get('state') : 'normal',
  key: POOL.some(k => k.id === q.get('key')) ? q.get('key') : 'pro', nAcc: Math.min(3, Math.max(1, parseInt(q.get('accounts'), 10) || 1)),
  tab: q.get('tab') === 'stats' ? 'stats' : 'watch', range: q.get('range') === 'w12' ? 'w12' : 'cycle',
  theme: ['auto', 'light', 'dark'].includes(q.get('theme')) ? q.get('theme') : 'auto',
  mode: q.get('mode') === 'ondemand' ? 'ondemand' : null, bare: q.get('bare') === '1', freeze: q.get('freeze') === '1',
  notif: q.get('notif'),
  auto: AUTO.some(a => a[0] === q.get('auto')) ? q.get('auto') : 'auto',   /* automatic reset, on with both rules until the owner turns it off */
  ts: Math.min(2, Math.max(1, parseFloat(q.get('ts')) || 1)),   /* text scale: the phone's font-size setting, 1 to 2 */
  skin: q.get('skin') === 'flat' ? 'flat' : 'zcode',   /* the design the owner chose opens by default; the first stays as a reference */
  /* the statistics of the second design: its part, its range, its measure and its grouping, read from a link */
  ztab: q.get('ztab') === 'record' ? 'record' : 'usage', zrange: ['today', '7d', '30d'].includes(q.get('zrange')) ? q.get('zrange') : '7d',
  zm: q.get('zm') === 'tokens' ? 'tokens' : 'credits', zby: q.get('zby') === 'type' ? 'type' : 'model',
  zoff: new Set(), zstep: 0, zb: null, zh: null, zhist: q.get('zhist') === 'wk' ? 'wk' : 'w5', zwaste: 'cycle', zrecBack: [],
};
const VNAME = { A: 'A 双额度并排', B: 'B 状态优先', C: 'C 全部账号' };
/* Accounts the owner adds, renames or removes stay for this session on top of the samples. */
const acc = { names: {}, removed: new Set(), extra: [], seq: 0 };
const buildKeys = n => POOL.slice(0, n).filter(k => !acc.removed.has(k.id)).map(k => Object.assign({}, k, acc.names[k.id] ? { name: acc.names[k.id] } : {})).concat(acc.extra.map(k => Object.assign({}, k)));
KEYS = buildKeys(st.nAcc);
let live = {}, fetchAt = 0, loadedAt = Date.now(), snapAt = 0, timers = [];
const now = () => st.freeze ? SC[st.sc].t : SC[st.sc].t + (Date.now() - loadedAt);
const after = (ms, fn) => timers.push(setTimeout(fn, ms));   /* a dwell time, never an animation's length: motion is not the only thing a wait can be for */
/* an account the owner added has no sample history of its own, so it shows the history of the sample account on its plan */
const dataId = kid => { const k = KEYS.find(z => z.id === kid); return (k && k.data) || kid; };
const raw = kid => Object.assign({}, SC[st.sc][dataId(kid)], live[kid] || {});
const plan = kid => PLANS[KEYS.find(k => k.id === kid).plan];
const mode = () => st.mode || SC[st.sc].mon;
const isZ = () => st.skin === 'zcode';   /* the second design is on screen: it has its own pages, menu and Settings */
/* In the second design the statistics and the settings stand at the right of the state, on the line of the verdict: there is no row above it. With no account, and always in the first design, they are the topbar's. */
function placeHeadButtons() {
  const bar = $('#p-watch .topbar'), home = isZ() && KEYS.length ? $('#zqActions') : bar;
  [$('#zStats'), $('#btnSettings')].forEach(b => { if (b.parentElement !== home) home.appendChild(b); });
}
/* HyperOS has restricted background activity for this app (a property of the device, not of the chosen mode). */
const restricted = () => mode() === 'resident' && !!SC[st.sc].res;

/* ---------- Peak Hours: Mon-Fri 14:00-18:00 Asia/Shanghai. Peak is the base rate; off-peak costs 50 % ---------- */
function peakInfo(t) {
  const c = bj(t), wd = c.getUTCDay(), m = c.getUTCHours() * 60 + c.getUTCMinutes() + c.getUTCSeconds() / 60;
  const on = wd >= 1 && wd <= 5 && m >= 840 && m < 1080;
  let next = Infinity;
  if (on) next = Date.UTC(c.getUTCFullYear(), c.getUTCMonth(), c.getUTCDate(), 18, 0, 0) - TZ;
  else for (let i = 0; i < 8 && next === Infinity; i++) { const s = Date.UTC(c.getUTCFullYear(), c.getUTCMonth(), c.getUTCDate() + i, 14, 0, 0) - TZ, dw = bj(s).getUTCDay(); if (s > t && dw >= 1 && dw <= 5) next = s; }
  return { on, next };
}
/* Projected exhaustion with the known rate change at the next boundary folded in: the measured rate belongs to
   the current regime, and the other regime costs half (off-peak) or double (peak). */
function exhaustAt(s, t, burn, on) {
  let cur = t, rate = burn, left = s, peak = on;
  for (let i = 0; i < 6; i++) {
    const nb = peakInfo(cur).next, need = left / rate * HOUR;
    if (cur + need <= nb) return cur + need;
    left -= (nb - cur) / HOUR * rate; cur = nb; peak = !peak; rate = peak ? rate * 2 : rate / 2;
  }
  return cur + left / rate * HOUR;
}
function peakRow(p, t) {
  const k = peakInfo(t), left = k.next - t, soon = left <= 10 * MIN, dd = dayNum(k.next) - dayNum(t);
  put($('#' + p + '-peakt'), k.on ? '高峰时段' : '非高峰时段');
  put($('#' + p + '-peaksub'), k.on ? (soon ? dur(left, 'ceil') + '后结束' : '按标准积分消耗，18:00 结束')
                                    : (soon ? dur(left, 'ceil') + '后进入高峰时段' : '积分消耗 50%，' + (dd === 0 ? '今天' : dd === 1 ? '明天' : WD[bj(k.next).getUTCDay()]) + ' 14:00 结束'));
}

/* ---------- polling ---------- */
/* Densified only when something is at stake: little left, or a reset instant close enough to confirm promptly. */
function pollMs(t) {
  if (mode() === 'ondemand') return Infinity;
  if (restricted()) return 15 * MIN;
  const stake = KEYS.some(k => { const d = raw(k.id), p = plan(k.id); return d.s / p.w5 <= .3 || d.sw / p.wk <= .3 || (d.r5 != null && d.r5 - t < 10 * MIN); });
  return stake ? 10 * SEC : 60 * SEC;
}
/* The prototype's clock is real but its data is one fixed snapshot, so "fetches" are arithmetic from the snapshot's
   own time. A fetch can never be newer than a reset instant that the held snapshot still describes. */
function syncClock(t) {
  if (fetchAt) { snapAt = fetchAt; return; }
  const sc = SC[st.sc], base = sc.t + sc.fetched, p = pollMs(t);
  let f = base;
  if (!sc.fail && p < Infinity) f += Math.floor(Math.max(0, t - base) / p) * p;
  KEYS.forEach(k => { const d = raw(k.id); [d.r5, d.rw].forEach(r => { if (r != null && base < r && f >= r) f = Math.min(f, r - 1); }); });
  snapAt = f;
}

/* ---------- derived view of one key ---------- */
const pctText = (s, cap) => s > 0 && s / cap < .01 ? '<1%' : Math.round(s / cap * 100) + '%';
const cls = v => v.c === 'bad' ? 'bad' : v.c === 'warn' ? 'warn' : '';
function vm(kid, t) {
  const p = plan(kid), sc = SC[st.sc], d = raw(kid);
  const fail = 'fail' in d ? d.fail : sc.fail;
  const t5 = d.r5 == null ? null : d.r5, tw = d.rw, idle = t5 == null;
  const out5 = d.s <= 0, outw = d.sw <= 0, pct5 = d.s / p.w5 * 100, pctw = d.sw / p.wk * 100;
  const ttr5 = idle ? Infinity : t5 - t, ttw = tw - t, age = Math.max(0, t - snapAt);
  /* A reset instant has passed but the held snapshot predates it: nothing on screen is known yet. */
  const await5 = !idle && t >= t5 && snapAt < t5, awaitw = t >= tw && snapAt < tw;
  const stale = !!fail || age > (restricted() ? 30 * MIN : 2 * MIN);
  const on = peakInfo(t).on, hist = HIST[dataId(kid)][on ? 'peak' : 'off'];
  const burn = d.burn > 0 ? d.burn : hist, basis = d.burn > 0 ? 'now' : 'hist';
  const e5 = out5 ? null : exhaustAt(d.s, t, burn, on), ew = outw ? null : exhaustAt(d.sw, t, burn, on);
  const run5 = e5 == null ? Infinity : e5 - t, runw = ew == null ? Infinity : ew - t;
  /* The pace estimate is noisy, so a pace warning turns only when the allowance would run out with a fifth of the time still to go.
     Nobody works round the clock for days, so for the Weekly Cycle "before the reset" means within one long sitting. */
  const slack = .8, sitting = Math.min(ttw * slack, 5 * HOUR), pace5 = !out5 && run5 < ttr5 * slack, pacew = !outw && runw < sitting;
  const lvl = (pct, out) => out ? 'out' : pct <= 15 ? 'bad' : pct <= 30 ? 'warn' : 'ok';
  const lvl5 = lvl(pct5, out5), lvlw = lvl(pctw, outw);
  const LV = { out: 0, bad: 1, warn: 2, ok: 3 };
  const pick = (a, b) => LV[a] < LV[b] ? 'w5' : LV[a] > LV[b] ? 'wk' : run5 <= runw ? 'w5' : 'wk';   /* the allowance in the worse state, then the one that runs out first */
  let v, cause = null;
  if (stale) v = { c: 'stale', t: fail && sc.failKind === 'key' ? '无法获取额度' : '数据已过期' };
  else if (d.pending) v = { c: 'wait', t: d.pending === 'w' ? '正在重置每周额度…' : '正在重置 5 小时额度…' };
  else if (await5 || awaitw) v = { c: 'wait', t: '正在确认额度' };
  else if (outw) { v = { c: 'bad', out: true, t: '每周额度已用完' }; cause = 'wk'; }
  else if (out5) { v = { c: 'bad', out: true, t: '5 小时额度已用完' }; cause = 'w5'; }
  else if (idle) v = { c: 'idle', t: '未开始计时' };
  else if (lvl5 === 'bad' || lvlw === 'bad') { cause = pick(lvl5, lvlw); v = { c: 'bad', t: cause === 'w5' ? '5 小时余量紧张' : '每周余量紧张' }; }
  else if (lvl5 === 'warn' || lvlw === 'warn') { cause = pick(lvl5, lvlw); v = { c: 'warn', t: cause === 'w5' ? '5 小时余量紧张' : '每周余量紧张' }; }
  else if (pace5 || pacew) { cause = run5 <= runw ? 'w5' : 'wk'; v = { c: 'warn', t: '重置前将用完' }; }
  else v = { c: 'ok', t: '余量充足' };
  /* Enough means: each allowance outlasts its own reset. An idle window has no reset to outlast. */
  const enough = (idle || run5 >= ttr5 * slack) && runw >= sitting;
  const runway = { basis, text: enough ? '重置前不会用完' : '预计 ' + when(t + Math.min(run5, runw), t) + ' 用完' };
  const capped = outw || d.sw < d.s;
  return Object.assign(d, { p, t5, tw, idle, out5, outw, pct5, pctw, ttr5, ttw, age, await5, awaitw, stale, fail,
    e5, ew, run5, runw, pace5, pacew, lvl5, lvlw, v, cause, runway, capped, windows: d.sw / p.w5 });
  /* (vm ends here) */
}

/* ---------- resets: soonest expiry first; each one has its own validity period ---------- */
const KIND = { h: '5 小时额度重置', w: '每周额度重置' };
function resetsInfo(x, t) {
  const cs = x.resets.filter(c => c.exp > t).sort((a, b) => a.exp - b.exp), n = cs.length;
  if (!n) return { n: 0, list: [], sub: '暂无可用' };
  const h = cs.filter(c => c.k === 'h').length, w = n - h, left = cs[0].exp - t;
  const sub = left < DAY ? KIND[cs[0].k] + ' ' + durExp(left) + '后过期'
            : h && w ? (h === w ? '5 小时和每周各 ' + h + ' 次' : '5 小时 ' + h + ' 次，每周 ' + w + ' 次')
            : (h ? '5 小时额度重置 ' : '每周额度重置 ') + n + ' 次';
  return { n, list: cs, urgent: left < HOUR, sub };
}
/* Resets that would actually change the situation: a reset refills its own allowance only, and a full Five-Hour
   Window is worth nothing while the Weekly Cycle caps it. */
function helpfulResets(x, t) {
  if (x.v.c === 'ok' || x.v.c === 'idle' || x.v.c === 'stale' || x.v.c === 'wait') return [];
  const weeklyOnly = x.cause === 'wk' || x.capped;
  return resetsInfo(x, t).list.filter(c => !weeklyOnly || c.k === 'w');
}
const gainOf = (x, c) => { const h = c.k === 'h'; return Math.max(0, (h ? x.p.w5 : x.p.wk) - (h ? x.s : x.sw)); };
/* A reset about to run out is worth an alert, and the page's action, while something can still be gained with it */
const expiring = (x, t) => resetsInfo(x, t).list.filter(c => c.exp - t < HOUR && gainOf(x, c) > 0);
/* The reset the state of the page is about, and so the filled button: the reset of the allowance in trouble, or, while
   nothing is short, the one about to run out. */
function pickReset(x, t) {
  if (x.v.c === 'ok') return expiring(x, t)[0];
  const k = x.cause === 'wk' || x.capped ? 'w' : 'h';
  return helpfulResets(x, t).find(c => c.k === k);
}

/* ---------- the best moment for a reset: what each way of using it leads to ---------- */
/* A simulation of the hours ahead, in steps of five minutes, on three assumptions that the screen states with the result: the
   owner keeps working at the current pace whenever an allowance is there; a Five-Hour Window refreshes to full five hours after
   it opened, and a reset refills its allowance and restarts those five hours, whatever was left in the window being lost; outside
   Peak Hours a credit counts half, so the same tokens cost half the credits. Tokens are counted at the full rate: a credit spent
   at half price counts double. A Five-Hour reset is judged over the next day, a weekly one over the rest of the Weekly Cycle,
   since what it refills lasts until the cycle ends. While a window runs out, a reset is spent only when the natural refresh is
   farther than the wait that resetting would cause (the analysis's rule: wait when the time to the refresh is under five hours
   minus the life of a full window at the pace of the moment); the way that spends it now, and a reset about to expire, are not
   held back by that rule. */
const SIM_STEP = 5 * MIN;
const TPC = 4000;   /* tokens for a credit at the full rate, the sample's mix of the models */
function simulateReset(x, t, reset, plan) {
  const on = peakInfo(t).on, B = (x.burn > 0 && x.runway.basis === 'now' ? x.burn : HIST[dataId(st.key)][on ? 'peak' : 'off']) / (on ? 1 : .5);   /* credits an hour at the full rate */
  const H = reset.k === 'w' ? Math.max(SIM_STEP, x.tw - t + SIM_STEP) : 24 * HOUR;
  let s5 = x.out5 ? 0 : x.s, sw = x.outw ? 0 : x.sw, e5 = x.idle ? null : x.t5, ew = x.tw, used = false, usedAt = null, lost = 0, left = reset.count || 1;   /* left: the cards of this kind still in hand */
  let credits = 0, units = 0, idle = 0, resumeAt = null, stretch = 0, working = false;   /* stretch: the first unbroken run after resuming */
  const refresh0 = e5 == null ? t : Math.max(t, e5), line = []; let blockedOnce = false;
  for (let tt = t; tt < t + H; tt += SIM_STEP) {
    const m = peakInfo(tt).on ? 1 : .5;
    if (e5 == null) e5 = tt + 5 * HOUR;   /* a window that has not opened opens at the first request */
    if (tt >= e5) { s5 = Math.min(x.p.w5, sw); e5 = tt + 5 * HOUR; }   /* the natural refresh: full again, and a new window */
    if (tt >= ew) { sw = x.p.wk; ew += 7 * DAY; }
    const blocked = !(s5 > 0 && sw > 0), gain = reset.k === 'w' ? x.p.wk - sw : Math.min(x.p.w5, sw) - s5;   /* read after the refreshes of the step */
    /* whether a reset spent at this step would buy time: the life of a full window at the pace of this step's price against
       the time left to the window's natural refresh (docs/design/2026-12-01-reset-decision.md, section 4: wait when that time
       is under five hours minus this life). A weekly reset is always worth its moment, its refresh being days away */
    const life = x.p.w5 / (B * m) * HOUR, worth = reset.k === 'w' || e5 == null || e5 - tt >= 5 * HOUR - life;
    /* the plan's moment: now; when the window in hand runs out; when a window after the next natural refresh runs out; before
       the reset expires; never. A reset is spent while an allowance is left only by the plan that spends it now, or to save it
       from expiring; the two that wait for a window to run out wait for the refresh instead when the reset would buy no time */
    const go = left > 0 && (plan === 'now' ? tt <= t : plan === 'exhaust' ? blocked && worth : plan === 'refresh' ? blocked && tt >= refresh0 && worth : plan === 'expiry' ? tt >= reset.exp - 15 * MIN : false);
    if (go && tt < reset.exp && gain > 0) {   /* a reset that would add nothing is kept */ lost += Math.max(0, Math.min(s5, sw)); if (reset.k === 'w') sw = x.p.wk; s5 = Math.min(x.p.w5, sw); e5 = tt + 5 * HOUR; left--; if (!used) usedAt = tt; used = true; }
    const c = Math.max(0, Math.min(s5, sw, B * m * SIM_STEP / HOUR));
    if (c > 0) { s5 -= c; sw -= c; credits += c; units += c / m; if (!working) { working = true; if (resumeAt == null) resumeAt = tt; } if (resumeAt != null && !blockedOnce) stretch = tt + SIM_STEP - resumeAt; }
    else { idle += SIM_STEP; working = false; if (resumeAt != null) blockedOnce = true; }
    line.push(reset.k === 'w' ? sw / x.p.wk : Math.min(s5, sw) / x.p.w5);
  }
  return { plan, used, usedAt, spent: (reset.count || 1) - left, lost, credits, units, idle, resumeAt, refresh0, outw: x.outw, unopened: x.idle, stretch, line };   /* idle: the time spent waiting; unopened: the window had not opened at the start */
}
/* Every way of using one reset, ranked. Ways within two parts in a hundred of the most tokens count as equal (the step of the
   simulation is five minutes, and a reset kept can still lift a block); among equals a reset kept comes first unless a plan's
   first unbroken run is two hours longer, then the plan that wastes no credit, the one that waits less, the reset spent later,
   the longer run, the earlier resumption. Two ways that spend the reset within a quarter of an hour of each other are one:
   nobody tells 17:40 from 17:45, and the first of them stands for both */
function resetPlans(x, t, reset) {
  const u = [];
  ['now', 'exhaust', 'refresh', 'expiry', 'never'].forEach(p => { const r = simulateReset(x, t, reset, p), same = r.usedAt == null ? u.find(q => q.usedAt == null) : u.find(q => q.usedAt != null && Math.abs(q.usedAt - r.usedAt) < 15 * MIN); if (same) same.ids.push(p); else { r.ids = [p]; u.push(r); } });
  const top = Math.max(...u.map(p => p.units)), tier = p => p.units >= top * .98 ? 0 : 1;
  const kept = p => !p.used && u.some(q => q.used && !tier(q) && q.stretch >= p.stretch + 2 * HOUR) ? 1 : 0;
  u.sort((a, b) => tier(a) - tier(b) || kept(a) - kept(b) || (tier(a) ? b.units - a.units : 0) || a.lost - b.lost || a.idle - b.idle || (b.used ? b.usedAt : Infinity) - (a.used ? a.usedAt : Infinity) || b.stretch - a.stretch || (a.resumeAt == null ? Infinity : a.resumeAt) - (b.resumeAt == null ? Infinity : b.resumeAt));
  return u;
}
/* what a plan is called: by the moment it spends the reset at, not by the rule that found it */
function planTitle(p, reset, t) {
  if (!p.used) return '不使用重置额度';
  if (p.usedAt <= t) return '现在重置';
  if (p.usedAt >= reset.exp - 15 * MIN) return hm(p.usedAt) + ' 过期前使用';
  if (p.unopened) return when(p.usedAt, t) + ' 用完后重置';   /* a window that has not opened: the first one to run out */
  if (p.usedAt < p.refresh0 || p.usedAt > p.refresh0 + 5 * HOUR) return when(p.usedAt, t) + ' 用完后重置';
  return p.outw ? '等到 ' + when(p.refresh0, t) + ' 再重置' : '等到 ' + when(p.refresh0, t) + ' 刷新，用完后重置';
}
/* The plan to follow is the first of the ranking */
const pickBest = plans => plans[0];

/* ---------- the allowance over its period: what was left at each moment since the period began, and where the current speed
   leads it until the reset ---------- */
st.zcur = null;   /* the period shown: null follows the allowance the state is about, until the owner picks one */
const creditPrice = u => peakInfo(u).on ? 1 : .5;   /* what a credit's worth of work costs at a moment: half outside Peak Hours */
/* the owner's day by the hour, as the statistics draw it (时段分布): a working day and a day away from work */
const dayProfile = u => { const c = bj(u); return (c.getUTCDay() === 0 || c.getUTCDay() === 6 ? EPROF : HPROF)[c.getUTCHours()]; };
/* The speed of the hours ahead for one allowance, as credits an hour at each moment: within a window what is running now,
   measured over the last half hour, or while nothing runs the usual speed at this price; over a week the owner's usual day at
   the level of the last seven days, since nobody works round the clock and a straight line over days says nothing */
function paceAt(x, w, t) {
  if (w === 'h') { const on = peakInfo(t).on, B = (x.burn > 0 && x.runway.basis === 'now' ? x.burn : HIST[dataId(st.key)][on ? 'peak' : 'off']) / (on ? 1 : .5); return u => B * creditPrice(u); }
  const f = plan(st.key).wk / 60000, days = USAGE.days.slice(-7);
  let shape = 0; days.forEach(d => d.hours.forEach((_, h) => { const u = d.t + (h + .5) * HOUR; shape += dayProfile(u) * creditPrice(u); }));
  const level = days.reduce((a, d) => a + d.credits, 0) * f / (shape || 1);
  return u => level * dayProfile(u) * creditPrice(u);
}
const paceBasis = (x, w) => w === 'w' ? '按近 7 天各时段的用量' : x.runway.basis === 'now' ? '按当前速度' : '按近期速度';
/* Where the current speed leads: from now to the reset, a point at each change of speed (the end of an hour, the start or the
   end of Peak Hours), stopped where the allowance runs out. Returns the points, their last one being the end */
function projectTo(x, w, t) {
  const reset = w === 'h' ? x.t5 : x.tw, rate = paceAt(x, w, t), pts = [[t, w === 'h' ? x.s : x.sw]];
  let cur = pts[0][1], tt = t;
  for (let i = 0; i < 400 && tt < reset; i++) {
    const c = bj(tt), hb = Date.UTC(c.getUTCFullYear(), c.getUTCMonth(), c.getUTCDate(), c.getUTCHours() + 1, 0, 0) - TZ, nb = Math.min(reset, hb, peakInfo(tt).next), need = rate(tt + (nb - tt) / 2) * (nb - tt) / HOUR;
    if (cur <= need) { tt += (nb - tt) * cur / (need || 1); cur = 0; break; }
    cur -= need; tt = nb; pts.push([tt, cur]);
  }
  if (pts[pts.length - 1][0] !== tt) pts.push([tt, cur]);
  return pts;
}
/* The pace said one way, on the page: in clock times, with what is left at the reset or how much sooner than the reset the
   allowance ends, and what the figure rests on. The Weekly Cycle has no second phrase: its reset is days away */
function paceText(x, w, t) {
  const pj = projectTo(x, w, t), [et, ev] = pj[pj.length - 1], reset = w === 'h' ? x.t5 : x.tw, cap = w === 'h' ? x.p.w5 : x.p.wk;
  if (et >= reset) return paceBasis(x, w) + '，重置时剩 ' + Math.max(0, Math.round(ev / cap * 100)) + '%';
  return paceBasis(x, w) + '，预计 ' + when(et, t) + ' 用完' + (w === 'h' ? '，比重置早 ' + dur(reset - et) : '');
}
/* What was left in the window at each moment since it opened: ten-minute steps, seeded so that a frozen screen stays as it is;
   while something runs, the last half hour at the measured speed, so that the forecast continues the line the owner sees; while
   nothing has run for an hour, flat for that hour. A credit's worth of work costs half outside Peak Hours */
function windowLine(x, start, te, cap) {
  const step = 10 * MIN, n = Math.max(1, Math.ceil((te - start) / step)), used = Math.max(0, cap - x.s);
  let seed = (Math.floor(x.t5 / MIN) + 7 + dataId(st.key).length * 31) % 233280; const rnd = () => (seed = (seed * 9301 + 49297) % 233280) / 233280;
  const at = i => start + i * step, len = i => Math.min(step, te - at(i)) / HOUR, act = Array.from({ length: n }, () => .3 + rnd() * 1.4), fixed = new Set();
  let need = 0;
  if (x.burn > 0 && x.runway.basis === 'now') {
    const now = creditPrice(te);
    for (let k = 0; k < 3 && k < n; k++) { const i = n - 1 - k, c = x.burn / now * len(i) * creditPrice(at(i)); if (need + c > used * .9) break; act[i] = x.burn / now; fixed.add(i); need += c; }
  } else for (let k = 0; k < 6 && k < n; k++) { act[n - 1 - k] = 0; fixed.add(n - 1 - k); }
  const free = act.reduce((a, v, i) => a + (fixed.has(i) ? 0 : v * len(i) * creditPrice(at(i))), 0), k = free > 0 ? Math.max(0, used - need) / free : 0;
  const pts = [[start, cap]]; let left = cap;
  for (let i = 0; i < n; i++) { left -= (fixed.has(i) ? act[i] : act[i] * k) * len(i) * creditPrice(at(i)); pts.push([Math.min(te, at(i) + step), Math.max(0, left)]); }
  pts[pts.length - 1] = [te, Math.max(0, x.s)]; return pts;
}
/* What was left of the week at each hour of the cycle so far, from the credits of the sample's hours (the ledger the statistics
   show), ending at what is left now; an account on another plan reads the same hours scaled by its weekly credits */
function weekLine(x, start, te, cap) {
  const f = plan(st.key).wk / 60000, hours = []; let cum = 0;
  for (let tt = start; tt < te; tt += HOUR) { const d = USAGE.days[Math.floor((tt - DAY0) / DAY)]; if (!d) continue; cum += d.hours[bj(tt).getUTCHours()] * f * (Math.min(te, tt + HOUR) - tt) / HOUR; hours.push([Math.min(te, tt + HOUR), cum]); }
  const k = cum > 0 ? Math.max(0, cap - x.sw) / cum : 0;
  return [[start, cap]].concat(hours.map(([tb, c]) => [tb, cap - c * k]), [[te, Math.max(0, x.sw)]]);
}
/* the width of a label, counted from its characters: the layout of the chart depends on it, so no measuring */
const twidth = (str, fs) => [...str].reduce((a, ch) => a + (/\d/.test(ch) ? .6 : ch === ' ' ? .3 : ch === ':' ? .32 : ch === '%' ? 1 : 1.02) * fs, 0);
/* the frame every curve shares: the two alert levels of the tiles as zones in their colours (the curve entering one is the alert),
   dashed rules at 100 and 50 and a line at 0, the shares at the left */
function curveGrid(x0, x1, y0, y1, Y, cap) {
  const f1 = v => v.toFixed(1);
  return [[.15, 'bad'], [.3, 'warn']].map(([f, k]) => `<rect class="zone ${k}" x="${f1(x0)}" y="${f1(Y(cap * f))}" width="${f1(x1 - x0)}" height="${f1((f === .15 ? y1 : Y(cap * .15)) - Y(cap * f))}"/>`).join('')
    + [1, .5].map(f => `<line class="grid" x1="${f1(x0)}" x2="${f1(x1)}" y1="${f1(Y(cap * f))}" y2="${f1(Y(cap * f))}"/>`).join('')
    + `<text x="${f1(x0 - 6)}" y="${f1(Y(cap) + 4)}" text-anchor="end">100%</text><text x="${f1(x0 - 6)}" y="${f1(Y(cap * .5) + 4)}" text-anchor="end">50%</text>`
    + `<line class="grid" x1="${f1(x0)}" x2="${f1(x1)}" y1="${f1(y1)}" y2="${f1(y1)}"/><text x="${f1(x0 - 6)}" y="${f1(y1 + 4)}" text-anchor="end">0</text>`;
}
/* One allowance curve in the frame above, drawn in the units of its viewBox with its text in the same units (a px font stays
   while the drawing scales, and its labels were cut at 200 %): what was left as a line to now and a hairline at now; the hours
   ahead tinted, with where the current speed leads as a dotted line from now, named where it starts, at its end and at the
   moments it enters an alert level; the hours or the days on the axis between the start and the reset; what the numbers rest
   on while the line under the tiles does not say it. Labels are placed in order of importance, none over another */
function drawCurve(c) {
  const fs = 12 * st.ts, W = 336, x0 = 10 + 2.7 * fs, x1 = W - 6, f1 = v => v.toFixed(1);
  const last = c.pts[c.pts.length - 1], proj = c.proj && !c.gone ? c.proj : null, end = proj ? proj[proj.length - 1] : [c.te, last[1]];
  const before = !!proj && end[0] < c.reset, hmw = tt => c.weekly ? WD[bj(tt).getUTCDay()] + ' ' + hm(tt) : hm(tt), left = Math.max(0, Math.round(end[1] / c.cap * 100));
  const endLabel = c.label || (c.gone ? '已用完' : !proj ? '' : before ? '预计 ' + hmw(end[0]) + ' 用完' : '预计剩 ' + left + '%'), said = c.gone ? '已用完' : !proj ? '' : before ? hmw(end[0]) + ' 用完' : '重置时剩 ' + left + '%';
  /* what the numbers rest on stands in the chart while the line under the tiles does not say it, and only with a forecast to rest on */
  const basis = c.basis && !c.said && proj ? c.basis : '';
  /* a row for labels above the plot, at every text size; two when the basis and the end of the forecast cannot share one */
  const rows = basis && twidth(basis, fs) + 12 + twidth(endLabel, fs) > x1 - x0 ? 2 : 1, y0 = fs * 1.3 * rows + 2, plot = 100 + 20 * (st.ts - 1), y1 = y0 + plot, ax = y1 + fs + 2, H = ax + 8;
  const X = tt => x0 + (x1 - x0) * Math.min(1, Math.max(0, (tt - c.start) / c.span)), Y = v => y1 - plot * Math.min(1, Math.max(0, v / c.cap));
  const path = p => p.map((q, i) => (i ? 'L' : 'M') + f1(X(q[0])) + ' ' + f1(Y(q[1]))).join(' ');
  const nowX = X(c.te), nowY = Y(last[1]), ex = X(end[0]), ey = Y(end[1]);
  /* a label's box in the units of the viewBox: [left, top, right, bottom] */
  const boxes = [], box = (x, y, str, anchor) => { const w = twidth(str, fs); return [anchor === 'middle' ? x - w / 2 : anchor === 'end' ? x - w : x, y - fs * .8, anchor === 'middle' ? x + w / 2 : anchor === 'end' ? x : x + w, y + fs * .25]; };
  const clear = b => b[0] >= 0 && b[2] <= W && b[1] >= 0 && !boxes.some(o => b[0] < o[2] + 4 && o[0] < b[2] + 4 && b[1] < o[3] + 2 && o[1] < b[3] + 2);
  const place = (x, y, str, anchor, cls) => { const b = box(x, y, str, anchor); if (!clear(b)) return ''; boxes.push(b); return `<text class="${cls}" x="${f1(x)}" y="${f1(y)}"${anchor === 'middle' ? ' text-anchor="middle"' : anchor === 'end' ? ' text-anchor="end"' : ''}>${esc(str)}</text>`; };
  let labels = '';
  if (c.now !== false) boxes.push([nowX - 5.5, y0 + 2, nowX + 5.5, y1 - 2]);   /* nothing is written over the hairline of now: its box is widened by the margins of the test, and exact in height */
  /* the end of the forecast, named with the forecast: to the right of the end while it fits before the reset, else to its left
     above every point of the line under it, else in the corner above the hours ahead */
  const lw = twidth(endLabel, fs), top = lx => Math.min(...[...c.pts, ...(proj || [])].filter(q => X(q[0]) >= lx - 2).map(q => Y(q[1])));
  const at = (lx, y) => endLabel ? place(lx, y, endLabel, 'start', 'endt' + (c.warn || before ? ' warn' : '')) : '';
  const beside = () => { const lx = ex - 8 - lw; return lx >= x0 - 6 ? at(lx, Math.max(fs + 2, Math.min(ey, top(lx)) - 7)) : ''; };
  labels += ex + 8 + lw <= x1 ? at(ex + 4, Math.max(fs + 2, Math.min(ey, top(ex + 4)) - 7)) || beside() : beside();
  if (!labels) labels += at(x1 - lw, fs * 1.3 * (rows - 1) + fs);
  if (basis) labels += place(x0, fs, basis, 'start', 'tag');
  /* the moments the forecast comes into an alert level, the time right above the point where it does; two close together are one */
  if (proj) { let lastX = -Infinity; [.3, .15].forEach(f => { for (let i = 1; i < proj.length; i++) if (proj[i - 1][1] > c.cap * f && proj[i][1] <= c.cap * f) { const [t0, v0] = proj[i - 1], [t1, v1] = proj[i], tc = t1 > t0 ? t0 + (t1 - t0) * (v0 - c.cap * f) / (v0 - v1) : t1, x = X(tc); if (x - lastX >= 36) { const s = place(x + 5, Y(c.cap * f) - 5, hmw(tc), 'start', 'cross'); if (s) { lastX = x; labels += s; } } break; } }); }
  /* the axis: the start and the reset, the hours or the days between them as far as they fit; a week names its start by its
     day alone, so that the days between have room */
  let resetLabel = (c.weekly ? WD[bj(c.reset).getUTCDay()] + ' ' : '') + hm(c.reset) + ' 重置', startLabel = c.weekly ? WD[bj(c.start).getUTCDay()] : hm(c.start);
  if (x0 + twidth(startLabel, fs) + 12 + twidth(resetLabel, fs) > x1) { startLabel = hm(c.start); resetLabel = hm(c.reset) + ' 重置'; }   /* the weekdays go first when the row is full */
  const stepT = c.weekly ? DAY : HOUR, ticks = [];
  for (let tt = Math.ceil((c.start + TZ) / stepT) * stepT - TZ; tt < c.reset; tt += stepT) ticks.push([tt, c.weekly ? WD[bj(tt).getUTCDay()] : hm(tt)]);
  const rb = x1 - twidth(resetLabel, fs) - 5; let upto = x0 + twidth(startLabel, fs) + 5;
  const kept = ticks.filter(([tt, s]) => { const cx = X(tt), w = twidth(s, fs), l = cx - w / 2 - 2, r = cx + w / 2 + 2; if (l < upto || r > rb) return false; upto = r; return true; });
  /* what a finger or the pointer reads: the moments as shares of the span, what is left as shares of the allowance, small enough to travel in an attribute */
  const pack = p => p.map(([tt, v]) => [Math.round((tt - c.start) / c.span * 1e4) / 1e4, Math.round(Math.max(0, v) / c.cap * 1e4) / 1e4]);
  const data = JSON.stringify({ x0: X(c.start), x1: X(c.start + c.span), y1, plot, start: c.start, span: c.span, cap: c.cap, te: Math.round((c.te - c.start) / c.span * 1e4) / 1e4, weekly: !!c.weekly, pts: pack(c.pts), proj: proj ? pack(proj) : null });
  return `<svg viewBox="0 0 ${W} ${H}" font-size="${fs}" role="img" aria-label="${esc((c.weekly ? '每周' : '5 小时') + '剩余额度曲线' + (basis ? '，' + basis : '') + (said ? '，' + said : ''))}" data-curve='${data}'>` + curveGrid(x0, x1, y0, y1, Y, c.cap)
    + (proj ? `<rect class="fut" x="${f1(nowX)}" y="${f1(y0)}" width="${f1(x1 - nowX)}" height="${f1(plot)}"/>` : '')
    + `<text x="${f1(x0)}" y="${f1(ax)}">${esc(startLabel)}</text>` + kept.map(([tt, s]) => `<text x="${f1(X(tt))}" y="${f1(ax)}" text-anchor="middle">${esc(s)}</text>`).join('') + `<text x="${f1(x1)}" y="${f1(ax)}" text-anchor="end">${esc(resetLabel)}</text>`
    + (c.pts.length > 1 ? `<path class="line" d="${path(c.pts)}"/>` : '')
    + (c.now === false ? `<circle class="end${c.warn ? ' warn' : ''}" cx="${f1(ex)}" cy="${f1(ey)}" r="3.5"/>` : `<line class="nowline" x1="${f1(nowX)}" x2="${f1(nowX)}" y1="${f1(y0)}" y2="${f1(y1)}"/><circle class="now" cx="${f1(nowX)}" cy="${f1(nowY)}" r="3"/>`)
    + (proj ? `<path class="proj" d="${path(proj)}"/><circle class="end${before ? ' warn' : ''}" cx="${f1(ex)}" cy="${f1(ey)}" r="3.5"/>` : '')
    + labels + '<g class="tip"></g></svg>';
}
function curveSvg(x, w, t, said) {
  const h = w === 'h', reset = h ? x.t5 : x.tw, cap = h ? x.p.w5 : x.p.wk;
  if (!(reset > 0) || (h && x.idle)) return '<p class="zcur-empty">首次请求后开始计时</p>';
  const span = h ? 5 * HOUR : 7 * DAY, start = reset - span, te = Math.max(start, Math.min(t, snapAt || t)), elapsed = Math.max(0, Math.min(span, te - start));   /* the line ends at the moment of its data */
  const pts = elapsed > 0 ? (h ? windowLine : weekLine)(x, start, te, cap) : [[start, cap]];
  /* no forecast while the data is stale or a reset is being confirmed: the last data is shown, nothing is said of the hours ahead */
  const still = ['stale', 'wait'].includes(x.v.c);
  return drawCurve({ start, span, reset, te, cap, pts, proj: still ? null : projectTo(x, w, te), gone: h ? x.out5 : x.outw, weekly: !h, said, basis: paceBasis(x, w), now: true });
}
const CURVES = new WeakMap();
/* a finger or the pointer on a curve reads the moment it is on: a hairline, the point, and the time with what is left then, on
   the line up to now and on the forecast after it */
function readCurve(e) {
  const svg = e.target.closest && e.target.closest('.zcur svg[data-curve]'), g = svg && $('.tip', svg); if (!g) return;
  const away = e.type === 'pointerout' && !(e.relatedTarget && svg.contains(e.relatedTarget)), lift = e.type === 'pointerup' && e.pointerType !== 'mouse';
  if (away || lift) { g.innerHTML = ''; svg.classList.remove('reading'); return; }
  if (e.type !== 'pointermove' && e.type !== 'pointerdown') return;
  const d = CURVES.get(svg) || (CURVES.set(svg, JSON.parse(svg.dataset.curve)), CURVES.get(svg)), m = svg.getScreenCTM(); if (!m) return;
  const pt = svg.createSVGPoint(); pt.x = e.clientX; pt.y = e.clientY;
  const f = Math.min(1, Math.max(0, (pt.matrixTransform(m.inverse()).x - d.x0) / (d.x1 - d.x0))), line = f <= d.te || !d.proj ? d.pts : d.proj;
  let v = line[line.length - 1][1]; for (let i = 1; i < line.length; i++) if (f <= line[i][0]) { const [t0, v0] = line[i - 1], [t1, v1] = line[i]; v = t1 > t0 ? v0 + (v1 - v0) * (f - t0) / (t1 - t0) : v1; break; }
  v = Math.min(1, Math.max(0, v));
  const fs = 12 * st.ts, tm = d.start + f * d.span, label = (d.weekly ? WD[bj(tm).getUTCDay()] + ' ' : '') + hm(tm) + ' 剩 ' + Math.round(v * 100) + '%', w = twidth(label, fs);
  const x = d.x0 + f * (d.x1 - d.x0), y = d.y1 - d.plot * v, cx = Math.max(d.x0 - 6 + w / 2, Math.min(d.x1 - w / 2, x)), cy = y - 10 - fs * .8 >= 0 ? y - 10 : y + fs + 8;
  svg.classList.add('reading');   /* the chart's own labels step back while a moment is being read */
  g.innerHTML = `<line x1="${x.toFixed(1)}" x2="${x.toFixed(1)}" y1="${(d.y1 - d.plot).toFixed(1)}" y2="${d.y1.toFixed(1)}"/><circle cx="${x.toFixed(1)}" cy="${y.toFixed(1)}" r="4"/><text x="${cx.toFixed(1)}" y="${cy.toFixed(1)}" text-anchor="middle">${esc(label)}</text>`;
}
function renderCurve(x, t) {
  const body = $('#z-curve-body'), cur = st.zcur || (x.cause === 'wk' || x.idle ? 'w' : 'h'); $('#z-curve').hidden = false;
  body.className = 'zcur' + (cur === 'w' ? ' w' : ''); body.innerHTML = curveSvg(x, cur, t, cur === zPaceSaid);
  $$('#z-curve [data-cur]').forEach(b => { const on = b.dataset.cur === cur; b.setAttribute('aria-checked', on); b.tabIndex = on ? 0 : -1; });
}

/* ---------- lines under each meter: one fact per line ---------- */
/* Nothing may be projected from a snapshot that is too old, that a reset instant has just overtaken, or that a reset is being applied to. */
const unknown = x => x.stale || x.await5 || x.awaitw || x.out5 || x.outw || !!x.pending;
function cap5(x, t) {
  if (x.await5) return ['正在更新额度'];
  if (x.idle) return ['首次请求后开始计时'];
  if (x.outw) return ['受每周额度限制', '当前不可用'];
  if (x.sw < x.s) return ['受每周额度限制', '最多可用 ' + num(x.sw) + ' 积分'];
  if (x.out5) return [when(x.t5, t) + ' 重置'];
  if (x.pace5 && !unknown(x)) return [when(x.e5, t) + ' 用完', when(x.t5, t) + ' 重置'];
  return [dur(x.ttr5, 'ceil') + '后重置'];
}
function capw(x, t, brief) {
  if (x.awaitw) return ['正在更新额度'];
  if (x.outw) return [when(x.tw, t) + ' 重置'];
  if (x.pacew && !unknown(x)) return [when(x.ew, t) + ' 用完', when(x.tw, t) + ' 重置'];
  if (brief) return [when(x.tw, t) + ' 重置'];
  return [when(x.tw, t) + ' 重置', x.windows >= 1 ? '还可用 ' + Math.floor(x.windows + 1e-9) + ' 个 5 小时窗口' : '不足 1 个 5 小时窗口'];
}

/* ---------- rendering ---------- */
const state = (el, v) => { el.className = 'state ' + cls(v); put(el, v.t); };
function number(el, base, s, cap, lvl) { el.className = base + (lvl === 'bad' ? ' bad' : lvl === 'warn' ? ' warn' : ''); put(el, pctText(s, cap)); }
function numberBig(el, s, cap, lvl) { el.className = 'pct' + (lvl === 'bad' ? ' bad' : lvl === 'warn' ? ' warn' : ''); el.innerHTML = '<span>' + tx(pctText(s, cap).replace('%', '')) + '</span><small>%</small>'; }
function meter(el, s, cap, old) { const v = Math.max(0, Math.min(100, s / cap * 100)); el.className = 'meter' + (v >= 99.5 ? ' full' : '') + (old ? ' old' : ''); el.setAttribute('aria-valuenow', Math.round(v)); el.firstElementChild.style.transform = 'scaleX(' + v / 100 + ')'; }
function lines(a, b, arr) { put(a, arr[0]); put(b, arr[1] || ''); b.hidden = arr.length < 2; }
function runpair(basis, val, rv, hideBasis) { basis.hidden = !!hideBasis; if (!hideBasis) put(basis, rv.basis === 'now' ? '按当前速度' : '按近期速度'); put(val, rv.text); }
function cardsRow(p, x, t) {
  const c = resetsInfo(x, t), row = $('#' + p + '-resets'), sub = $('#' + p + '-resetsub');
  row.disabled = !c.n;
  sub.className = 'rs' + (c.urgent ? ' warn' : ''); put(sub, c.sub);
  $('#' + p + '-resetval').innerHTML = c.n ? tx(c.n + ' 次') + CHEV : '';
}
/* Another account that needs attention gets one row at the top of the rows card; a tap switches to it. */
function otherRow(p, t) {
  const row = $('#' + p + '-other'), needy = KEYS.filter(k => k.id !== st.key && ['warn', 'bad', 'stale'].includes(vm(k.id, t).v.c));
  row.hidden = !needy.length;
  if (needy.length) { const x = vm(needy[0].id, t); row.dataset.other = needy[0].id; put($('#' + p + '-other-name'), label(needy[0])); const v = $('#' + p + '-other-state'); v.className = 'rv ' + cls(x.v); v.innerHTML = tx(x.v.t) + CHEV; }
}
function ctaRow(x, t) {
  const help = helpfulResets(x, t), big = x.v.out;
  const other = KEYS.find(k => k.id !== st.key && ['ok', 'idle'].includes(vm(k.id, t).v.c));
  const use = $('#b-use'), sw = $('#b-switch');
  use.hidden = !help.length; use.classList.toggle('sec', !big);
  sw.hidden = !(big && other); if (other) put(sw, '切换到' + label(other));
  $('#b-cta').hidden = use.hidden && sw.hidden;
}
function renderA(x, t) {
  numberBig($('#a-p5'), x.s, x.p.w5, x.lvl5); meter($('#a-m5'), x.s, x.p.w5, x.stale);
  numberBig($('#a-pw'), x.sw, x.p.wk, x.lvlw); meter($('#a-mw'), x.sw, x.p.wk, x.stale);
  const u5 = $('#a-u5');
  u5.className = 'under' + (x.out5 ? ' hot' : '');
  put(u5, x.idle ? '重置' : x.out5 ? dur(x.ttr5, 'ceil') + '后重置' : x.outw ? '当前不可用' : x.sw < x.s ? '最多可用 ' + num(x.sw) + ' 积分' : x.pace5 && !unknown(x) ? when(x.e5, t) + ' 用完' : when(x.t5, t) + ' 重置', x.idle);
  const uw = $('#a-uw'); uw.className = 'under' + (x.outw ? ' hot' : '');
  put(uw, x.outw ? dur(x.ttw, 'ceil') + '后重置' : x.pacew && !unknown(x) ? when(x.ew, t) + ' 用完' : when(x.tw, t) + ' 重置');
  state($('#a-state'), x.v);
  const run = $('#a-run'), basis = $('#a-basis'), val = $('#a-runv');
  run.hidden = !['ok', 'warn', 'idle', 'bad', 'stale'].includes(x.v.c); val.classList.toggle('age', x.v.c === 'stale');
  if (x.v.out) runpair(basis, val, { text: dur(x.cause === 'wk' ? x.ttw : x.ttr5, 'ceil') + '后重置' }, true);
  else if (x.v.c === 'stale') runpair(basis, val, { text: ageText(x.age) + '更新' }, true);
  else if (!run.hidden) runpair(basis, val, x.runway, true);
  $('#a-use').hidden = !helpfulResets(x, t).length; $('#a-use').classList.toggle('sec', !x.v.out); $('#a-cta').hidden = $('#a-use').hidden;
  otherRow('a', t); peakRow('a', t); cardsRow('a', x, t);
}
function renderB(x, t) {
  const head = $('#b-head'), big = x.v.out;
  head.classList.toggle('big', !!big);   /* toggle without a real boolean flips on every render */
  state($('#b-state'), x.v);
  const hero = $('#b-hero'); hero.hidden = !big;
  if (big) put(hero, dur(x.cause === 'wk' ? x.ttw : x.ttr5, 'ceil') + '后重置');
  const run = $('#b-run'), basis = $('#b-basis'), val = $('#b-runv'), showRun = !x.v.out && !['stale', 'wait'].includes(x.v.c);
  run.hidden = !(showRun || x.v.c === 'stale'); run.classList.toggle('age', x.v.c === 'stale');
  if (showRun) runpair(basis, val, x.runway); else if (x.v.c === 'stale') runpair(basis, val, { text: ageText(x.age) + '更新' }, true);
  const aged = showRun && x.age > 2 * MIN, just = autoJust(t), line = $('#b-age');
  line.hidden = !(aged || just); head.classList.toggle('pad', aged || !!just);
  if (just) put(line, autoLine(just)); else if (aged) put(line, '按 ' + ageText(x.age) + '的数据估算');
  number($('#b-p5'), 'qval', x.s, x.p.w5, x.lvl5); meter($('#b-m5'), x.s, x.p.w5, x.stale);
  lines($('#b-s5a'), $('#b-s5b'), cap5(x, t));
  number($('#b-pw'), 'qval', x.sw, x.p.wk, x.lvlw); meter($('#b-mw'), x.sw, x.p.wk, x.stale);
  lines($('#b-swa'), $('#b-swb'), capw(x, t));
  ctaRow(x, t);
  otherRow('b', t); peakRow('b', t); cardsRow('b', x, t);
}
/* ---------- the ZCode design: ZCode's quota section, its banner and its key-value rows ---------- */
/* What is shown is the prototype's. How, is ZCode's own usage page (docs/research/2026-11-27-zcode-design-system.md,
   7.1 and 7.4): the state is the heading of the section, with the plan as a pill and the resets as the green pill that
   counts them; the time of the last refresh sits under it; each allowance is
   one tile, the label, a large percentage on one baseline with its reset time, and a thin bar whose length is what
   remains; what cannot be trusted is a neutral banner above it all. */
let zPaceSaid = null;   /* the period the pace line under the tiles speaks about, or null while it is not on the page */
function zTile(box, p, tm, fill, fact, size, x, w, t) {
  const cap = w === '5' ? x.p.w5 : x.p.wk, s = w === '5' ? x.s : x.sw, lvl = w === '5' ? x.lvl5 : x.lvlw;
  const out = w === '5' ? x.out5 : x.outw, wait = w === '5' ? x.await5 : x.awaitw, rst = w === '5' ? x.t5 : x.tw;
  const v = Math.max(0, Math.min(100, s / cap * 100)), tone = out || lvl === 'bad' ? 'bad' : lvl === 'warn' ? 'warn' : '';
  box.className = 'ztile ' + (w === 'w' ? 'w ' : '') + tone;
  p.className = tone ? 'znum ' + tone : 'znum'; put(p, pctText(s, cap));
  put(tm, wait ? '正在更新额度' : w === '5' && x.idle ? '首次请求后开始计时' : when(rst, t) + ' 重置');
  const track = fill.parentElement; track.setAttribute('aria-valuenow', Math.round(v));
  fill.style.transform = 'scaleX(' + v / 100 + ')'; fill.style.minWidth = v > 0 ? (800 / v) + 'px' : '0';   /* the bar scales, so nothing is laid out again while it moves; its least is 8 px, as in ZCode */
  put(size, num(cap) + ' 积分');
  /* the reset time and the two waiting notes are in the tile already, so the line under the bar carries only what remains:
     when the pace runs out, how many whole windows the week still covers, a week that limits the window */
  const abs = when(rst, t), said = [abs, dur((w === '5' ? x.ttr5 : x.ttw), 'ceil') + '后重置', '首次请求后开始计时', '正在更新额度'];
  const ls = (w === '5' ? cap5(x, t) : capw(x, t)).filter(l => !said.some(z => l.startsWith(z)) && !(zPaceSaid === (w === '5' ? 'h' : 'w') && l.endsWith(' 用完')));   /* the line under the tiles says when it runs out */
  fact.innerHTML = ls.map(l => tx(l)).join('<br>'); fact.hidden = !ls.length;
}
function renderZ(t) {
  const x = vm(st.key, t), still = ['stale', 'wait'].includes(x.v.c);
  $('#notice').hidden = true;
  const title = $('#z-state'); title.className = 'zh3 ' + (still ? '' : cls(x.v)); put(title, x.v.t);
  put($('#z-plan'), x.p.name.replace(' 套餐', ''));
  /* the resets: ZCode's green pill says how many there are and when the first of them runs out while that is within a day. It is information; the way to use one is a button of its own below the tiles */
  const ci = resetsInfo(x, t), left = ci.n ? ci.list[0].exp - t : 0, rp = $('#z-reset');
  rp.classList.toggle('none', !ci.n);
  put($('#z-reset-t'), ci.n ? ci.n + ' 次重置额度' + (left < DAY ? ' ' + durExp(left) + '后过期' : '') : '暂无重置额度');
  put($('#z-age'), hms(t) + ' 更新');
  /* the pace, one line under the tiles: enough to outlast the reset, or what is left of it and how much sooner than the reset it ends;
     while a reset is about to run out, the reason the button below is there. zPaceSaid names the period it speaks about, so that
     the tile and the chart do not say it again */
  const hot = x.v.c === 'ok' ? expiring(x, t) : [], run = $('#z-run'), show = !x.v.out && !still && !x.idle, te = Math.min(t, snapAt || t), just = autoJust(t);
  const pw = x.cause === 'wk' ? 'w' : 'h', pj = projectTo(x, pw, te), early = pj[pj.length - 1][0] < (pw === 'h' ? x.t5 : x.tw);
  run.hidden = !(show || just);
  if (just) { put(run, autoLine(just)); run.className = 'znote'; }
  else if (show && hot.length) { put(run, '重置额度 ' + durExp(hot[0].exp - t) + '后过期，可恢复 ' + num(gainOf(x, hot[0])) + ' 积分'); run.className = 'znote warn'; }
  else if (show) { put(run, paceText(x, pw, te) + (x.age > 2 * MIN ? '，按 ' + ageText(x.age) + '的数据' : '')); run.className = 'znote' + (early && x.v.c === 'warn' ? ' warn' : ''); }
  zPaceSaid = show && !just && !hot.length ? pw : null;
  /* the way to use a reset, while the window in hand will run out before its refresh or the Weekly Cycle is the limit:
     the plan that comes first, in its numbers; the derivation itself stays in the algorithm and is never shown to be learnt */
  const weekly = x.cause === 'wk' || x.capped, ak = weekly ? 'w' : 'h', adv = !still && !x.idle && !just && !x.v.c.startsWith('wait') && (x.out5 || x.pace5 || (weekly && (x.outw || x.pacew))) ? resetAdvice(x, t, ak) : null;
  const advice = $('#z-advice');
  advice.hidden = !adv;
  if (adv) advice.innerHTML = `<span class="zadvice-t">${tx(adviceLine(adv, x, t))}</span>`;   /* information, not a way in: the comparison of the ways is the algorithm's, not the owner's to read */
  zTile($('#z-m5'), $('#z-p5'), $('#z-t5'), $('#z-f5'), $('#z-s5'), $('#z-cap5'), x, '5', t);
  zTile($('#z-mw'), $('#z-pw'), $('#z-tw'), $('#z-fw'), $('#z-sw'), $('#z-capw'), x, 'w', t);
  renderCurve(x, t);
  /* what today has cost so far, in the three measures, and the way to the statistics of the day */
  const tf = plan(st.key).wk / 60000, td = USAGE.today;
  $('#z-today').innerHTML = `<span class="ztoday-l">${tx('今日用量')}</span><span class="ztoday-c">${tx(num(td.credits * tf) + ' 积分')}</span><span class="ztoday-c">${tx(compact(td.tokens * tf) + ' Token')}</span><span class="ztoday-c">${tx(num(td.calls * tf) + ' 次调用')}</span>${CHEV}`;
  $('#z-today').hidden = false;
  /* Every reset that can still give something back is a button of its own: one tap to its confirmation, no list between.
     The one the state of the page is about (the allowance that is short, or a reset about to run out) is the filled button; the rest sit on the surface */
  /* one button for each kind of reset, the first of them: the list is soonest expiry first, so the one that runs out first is the one to spend */
  const usable = [];
  resetsInfo(x, t).list.forEach((c, i) => { if (gainOf(x, c) > 0 && !(c.k === 'h' && x.capped) && !usable.some(([d]) => d.k === c.k)) usable.push([c, i]); });
  const pick = pickReset(x, t), alerting = x.v.out || x.v.c === 'bad' || (x.v.c === 'warn' && (x.pace5 || x.pacew)) || hot.length > 0, other = KEYS.find(k => k.id !== st.key && ['ok', 'idle'].includes(vm(k.id, t).v.c));
  /* when the way that comes first is to use the reset later, the automatic reset can be turned on right there, beside the
     button that would spend it now */
  const zauto = !!(adv && adv.best.used && adv.best.usedAt > t && st.auto !== 'low' && st.auto !== 'auto');
  $('#z-resets').innerHTML = usable.map(([c, i]) => `<button class="zbtn block${alerting && pick === c ? '' : ' outline'}" type="button" data-rst="${i}">${c.k === 'h' ? '重置 5 小时额度' : '重置本周额度'}</button>`).join('')
    + (zauto ? '<button class="zbtn outline block" type="button" data-zauto>开启自动重置</button>' : '');
  const sw = $('#z-switch');
  sw.hidden = !(x.v.out && other); if (other) put(sw, '切换到 ' + label(other));
  $('#z-actions').hidden = !usable.length && sw.hidden && !zauto;
  /* the other accounts, the worst off first; a dot in the state's colour marks one that needs attention */
  const rest = KEYS.filter(k => k.id !== st.key).sort((a, b) => RANK[vm(a.id, t).v.c] - RANK[vm(b.id, t).v.c] || KEYS.indexOf(a) - KEYS.indexOf(b)), acc = $('#z-accounts');
  acc.hidden = !rest.length;
  $('#z-acc-list').innerHTML = rest.map(k => { const o = vm(k.id, t), c = o.v.c; return `<button class="zli" type="button" data-other="${k.id}" aria-label="查看 ${esc(label(k))}"><span class="zli-dot ${c}"><i></i></span><span class="zli-n">${tx(label(k))}</span><span class="zli-s ${['stale', 'wait'].includes(c) ? '' : cls(o.v)}">${tx(o.v.t)}</span></button>`; }).join('');
  const pk = peakInfo(t), till = pk.next - t, soon = till <= 10 * MIN, dd = dayNum(pk.next) - dayNum(t);
  put($('#z-peak-t'), pk.on ? '高峰时段' : '非高峰时段');
  put($('#z-peak-v'), pk.on ? (soon ? dur(till, 'ceil') + '后结束' : '按标准积分消耗，18:00 结束')
                            : (soon ? dur(till, 'ceil') + '后进入高峰时段' : '积分消耗 50%，' + (dd === 0 ? '今天' : dd === 1 ? '明天' : WD[bj(pk.next).getUTCDay()]) + ' 14:00 结束'));
  /* why the numbers cannot be trusted, and the one thing to do about it, as a banner above the section */
  const n = noticeFor(t), box = $('#z-notice');
  box.hidden = !n; box.classList.toggle('hard', !!(n && n.hard));
  if (n) { put($('#z-notice-t'), n.t); put($('#z-notice-s'), n.s); const b = $('#z-notice-act'); b.hidden = !n.act; put(b, n.act || ''); }
}
const RANK = { bad: 0, stale: 1, warn: 2, wait: 3, ok: 4, idle: 5 };
/* ---------- automatic reset on the page ---------- */
/* The rule stands on the monitor page whenever one is set, so that the owner sees when a reset will be spent for him. */
function autoRows() {
  const on = st.auto !== 'off', text = AUTO.find(a => a[0] === st.auto)[3];
  ['a', 'b', 'c'].forEach(p => { $('#' + p + '-auto').hidden = !on; if (on) put($('#' + p + '-autov'), text); });
  $('#z-auto').hidden = mode() === 'ondemand'; put($('#z-autov'), on ? text : '关闭');   /* in the second design the row is the way to the rule, so it stays while the rule is off */
}
/* A reset spent automatically: how long ago, from the live flow or from a scenario that opens on that moment. */
const autoJust = t => { const o = live[st.key], sc = SC[st.sc]; return o && o.autoAt != null ? { ago: t - o.autoAt, kind: o.autoKind } : sc.autoAgo ? { ago: sc.autoAgo, kind: sc.autoKind } : null; };
const autoLine = j => ageText(j.ago) + '已自动重置' + (j.kind === 'w' ? '每周额度' : ' 5 小时额度');   /* a space only before a number */
/* The chooser: one row for each way, the chosen one marked with a tick at its right. */
function renderAutoList() {
  $('#autoList').innerHTML = AUTO.map(([id, name, note]) => `<button class="row" type="button" role="radio" aria-checked="${id === st.auto}" data-auto="${id}" tabindex="${id === st.auto ? 0 : -1}"><div class="rwrap"><div class="rt">${tx(name)}</div><div class="rs">${tx(note)}</div></div><div class="rv">${id === st.auto ? '<svg class="i sel" viewBox="0 0 24 24" aria-hidden="true">' + ICON.check + '</svg>' : ''}</div></button>`).join('');
}
function pickAuto(v) {
  st.auto = v; $('#autoSel').value = v; renderAll(); if (settingsShown()) renderSettings(now()); if (isZ()) closeZSelect(true); else closeSheet(); syncUrl();
}
function blockHTML(label, aria, s, cap, lvl, ls, id) {
  const v = Math.max(0, Math.min(100, s / cap * 100));
  return `<div class="q"><div class="q-head"><span class="qlabel">${tx(label)}</span><span class="qval${lvl === 'bad' ? ' bad' : lvl === 'warn' ? ' warn' : ''}" id="c-${id}">${tx(pctText(s, cap))}</span></div>` +
    `<div class="meter${v >= 99.5 ? ' full' : ''}" role="meter" aria-label="${aria}" aria-valuemin="0" aria-valuemax="100" aria-valuenow="${Math.round(v)}"><i style="transform:scaleX(${v / 100})"></i></div>` +
    (ls[0] ? `<div class="qcap">${tx(ls[0])}</div>` : '') + (ls[1] ? `<div class="qcap">${tx(ls[1])}</div>` : '') + '</div>';
}
function renderC(t) {
  const view = KEYS.map(k => ({ k, x: vm(k.id, t) })).sort((a, b) => RANK[a.x.v.c] - RANK[b.x.v.c] || KEYS.indexOf(a.k) - KEYS.indexOf(b.k));
  $('#c-list').innerHTML = view.map(({ k, x }) => {
    const foot = x.v.out ? `<b>${tx(dur(x.cause === 'wk' ? x.ttw : x.ttr5, 'ceil') + '后重置')}</b>`
      : x.v.c === 'stale' ? `<span class="rval" style="color:var(--label-2)">${tx(ageText(x.age) + '更新')}</span>`
      : !x.v.out && ['ok', 'warn', 'idle', 'bad'].includes(x.v.c) ? `<span class="rlabel">${tx(x.runway.basis === 'now' ? '按当前速度' : '按近期速度')}</span><span class="rval">${tx(x.runway.text)}</span>` : '';
    const ci = resetsInfo(x, t), resets = ci.n && x.v.out ?
      `<div class="hair"></div><button class="row" data-resets="${k.id}"><div class="rwrap"><div class="rt">重置额度</div><div class="rs${ci.urgent ? ' warn' : ''}">${tx(ci.sub)}</div></div><div class="rv">${tx(ci.n + ' 次')}${CHEV}</div></button>` : '';
    return `<div class="card vcard" data-key="${k.id}"><button class="khead" data-open="${k.id}" aria-label="查看 ${esc(label(k))}"><span class="kname">${tx(label(k))}</span><span class="state ${cls(x.v)}">${tx(x.v.t)}</span></button>` +
      `<div class="hair"></div>` + blockHTML('5 小时剩余', '5 小时窗口剩余额度', x.s, x.p.w5, x.lvl5, cap5(x, t), 'p5-' + k.id) +
      `<div class="hair"></div>` + blockHTML('每周剩余', '每周剩余额度', x.sw, x.p.wk, x.lvlw, capw(x, t, true), 'pw-' + k.id) +
      `<div class="hair"></div><div class="kfoot">${foot}</div>` + resets + '</div>';
  }).join('');
  peakRow('c', t);
}
function noticeFor(t) {
  if (restricted()) return { t: '后台监控已降级', s: '提醒最多延迟 15 分钟', act: '打开设置', open: 'settings' };
  /* A night the system interrupted is over, but alerts may have been late: say it once, and point at the numbers. */
  const froze = SC[st.sc].night;
  if (froze) return { t: '昨夜监控中断', s: '最长 ' + longest(froze) + '，提醒延迟', act: '查看自检', open: 'health' };
  const all = st.variant === 'C', kid = all ? KEYS.map(k => k.id).find(id => vm(id, t).v.c === 'stale') : st.key;
  if (!kid) return null;
  const x = vm(kid, t), k = KEYS.find(z => z.id === kid);
  if (x.v.c !== 'stale') return null;
  const many = KEYS.length > 1;
  return x.fail && SC[st.sc].failKind === 'key' ? { t: many ? belong(k) + ' Key 已失效' : 'Key 已失效', s: x.fail, act: '打开设置', open: 'settings', kid, hard: true }
    : { t: many ? belong(k) + '额度无法更新' : '无法更新额度', s: x.fail || '最近一次更新在 ' + ageText(x.age), act: '重试', kid };   /* a dead key is a hard failure: the ZCode design colours its sign for it */
}
function renderAll() {
  const t = now(); syncClock(t);
  /* No account yet: the page says so and offers the one thing to do. Statistics need an account. */
  $('#tab-stats').disabled = !KEYS.length; $('#tab-stats').setAttribute('aria-disabled', String(!KEYS.length)); $('#zStats').disabled = !KEYS.length;
  /* the second design's head shows the account that is on screen only when there is another to switch to */
  $('#p-watch .topbar').classList.toggle('one', isZ() && KEYS.length === 1);
  placeHeadButtons();
  if (!KEYS.length) {
    if (st.tab === 'stats') switchTab('watch');
    showVariants(); put($('#titleLabel'), '监控'); put($('#navSub'), ''); $('#titleBtn').disabled = true; $('.tm-chev').classList.add('off');
    $('#zLead').hidden = true; $('#zTitlePlan').hidden = true;
    $('#notice').hidden = true; renderFresh(t); return;
  }
  const all = st.variant === 'C', k = KEYS.find(x => x.id === st.key), p = plan(st.key);
  /* With one account the title is simply its name: no menu, no chevron, nothing to switch. */
  $('#titleBtn').disabled = !isZ() && KEYS.length < 2; $('.tm-chev').classList.toggle('off', KEYS.length < 2);
  put($('#titleLabel'), all && !isZ() ? '全部账号' : label(k));
  put($('#navSub'), all ? KEYS.length + ' 个账号同时监控' : '5 小时 ' + num(p.w5) + ' 积分，每周 ' + num(p.wk) + ' 积分');
  /* the second design: the avatar of the account and its plan in the bar of ZCode's phone shell */
  $('#zLead').hidden = false; $('#zTitlePlan').hidden = false; put($('#zAvatar'), [...label(k)][0] || '?'); put($('#zTitlePlan'), k.plan);
  const n = noticeFor(t), box = $('#notice');
  box.hidden = !n;
  if (n) { put($('#noticeT'), n.t); put($('#noticeS'), n.s); const b = $('#noticeBtn'); b.hidden = !n.act; put(b, n.act || ''); b.dataset.go = n.open || ''; b.dataset.kid = n.kid || ''; }
  if (st.skin === 'zcode') renderZ(t); else if (all) renderC(t); else { const x = vm(st.key, t); if (st.variant === 'A') renderA(x, t); else renderB(x, t); }
  autoRows();
  renderFresh(t);
}
/* The owner wants the server-authoritative clock on screen: countdowns are read against it. Second line: how old the data is. */
function renderFresh(t) {
  ['a', 'b', 'c'].forEach(p => { const el = $('#' + p + '-fresh'); el.style.whiteSpace = 'pre-line'; put(el, '服务器时间 ' + hms(t) + '\n' + ageText(Math.max(0, t - snapAt)) + '更新'); });
}

/* ---------- stats ---------- */
const scope = () => st.variant === 'C' ? 'all' : st.key;
function ledger(ids) {
  /* history is kept for Pro and scaled by each plan's weekly credits */
  const r10 = v => Math.round(v / 10) * 10, scale = (id, v) => { const f = plan(id).wk / 60000; return f === 1 ? v : r10(v * f); };
  const cyc = CYC.map(row => ids.map(id => row.map(v => scale(id, v))).reduce((a, b) => a.map((x, j) => x + b[j])));
  const cur = CUR.used.map(v => ids.reduce((a, id) => a + scale(id, v), 0)), win = ids.reduce((a, id) => a + scale(id, CUR.win), 0);
  return { cyc, cur, win, cap: ids.reduce((a, id) => a + plan(id).wk, 0) };
}
function renderStats() {
  if (!KEYS.length) return;
  const ids = scope() === 'all' ? KEYS.map(k => k.id) : [scope()], L = ledger(ids), w12 = st.range === 'w12';
  put($('#statsSub'), scope() === 'all' ? '全部账号' : label(KEYS.find(k => k.id === scope())));
  /* series: completed periods first, the current partial period last */
  const bars = w12 ? L.cyc.map(r => r[0]).concat([L.cur.reduce((a, b) => a + b, 0)]) : L.cur;
  const labels = w12 ? L.cyc.map((r, i) => { const d = bj(CYC0 + i * 7 * DAY); return (d.getUTCMonth() + 1) + ' 月'; }) : CUR.days;
  const partial = w12 ? [12] : [0, bars.length - 1], today = bars.length - 1;
  const done = bars.filter((v, i) => !partial.includes(i)), avg = done.reduce((a, b) => a + b, 0) / done.length;
  const max = Math.max(...bars), H = Math.round(102 * (1 + .5 * (st.ts - 1)));   /* the plot grows with its labels, so the bars keep their proportion */
  $('#stPlot').style.height = (H + 4 + 32 * st.ts + (st.skin === 'zcode' ? 32 : 0)) + 'px';   /* the ZCode design sets the plot in a panel with 16 of padding on every side */
  $('#stChartT').textContent = w12 ? '每周消耗' : '每日消耗';
  put($('#stAvgCap'), w12 ? '周均' : '日均'); $('#stAvg').innerHTML = '<span>' + tx(num(avg)) + '</span><small>积分</small>';
  put($('#stTodayCap'), w12 ? '本周期' : '今天'); $('#stToday').innerHTML = '<span>' + tx(num(bars[today])) + '</span><small>积分</small>';
  $('#stBars').innerHTML = bars.map((v, i) => `<div class="bar${i === today ? ' now' : ''}${partial.includes(i) ? ' part' : ''}"><i style="height:${Math.max(4, v / max * 100)}%"></i></div>`).join('');
  /* The label rides centred on the line and needs half its line box of clear space above; without it, it goes under the line. */
  $('#stAvgLine').classList.toggle('under', avg / max > 1 - (8 * st.ts + 2) / H);
  $('#stDays').classList.toggle('dense', w12);   /* thirteen bars: at large text only the first and last label fit */
  let last = ''; const tags = labels.map((x, i) => { const s = w12 && i !== 0 && x === last ? '' : x; last = x; return s; });
  const end = tags.reduce((a, s, i) => s ? i : a, 0);   /* at large text only the first and the last named bar keep their label */
  $('#stDays').innerHTML = tags.map((s, i) => `<span class="${i === 0 || i === end ? 'edge' : ''}${i === today ? ' now' : ''}">${tx(s)}</span>`).join('');
  put($('#stScale'), num(max));
  $('#stAvgLine').style.bottom = 'calc(' + 16 * st.ts + 'px + ' + (avg / max * H).toFixed(1) + 'px)';   /* above the day band, which grows with the text */
  const used = done.reduce((a, b) => a + b, 0), granted = done.length * L.cap;
  const usedAll = bars.reduce((a, b) => a + b, 0);
  put($('#stUsed'), '已用 ' + num(w12 ? used : usedAll) + (w12 ? ' / ' + num(granted) : '') + ' 积分');
  $('#stTable').innerHTML = '<caption>' + (w12 ? '每周消耗' : '每日消耗') + '</caption>' + bars.map((v, i) => `<tr><th scope="row">${w12 ? md(CYC0 + i * 7 * DAY) + ' 开始的一周' : '周' + labels[i]}</th><td>${tx(num(v) + ' 积分' + (partial.includes(i) ? '，不完整' : ''))}</td></tr>`).join('');
  $('#stCover').innerHTML = ((ids.length === 1 ? COVER[dataId(ids[0])] : null) || COVER.all).concat(w12 ? ['本周期数据不完整，不计入平均'] : ['本周期 ' + md(at(30, 21, 35)) + ' 21:35 结束，数据未结算']).map(l => '<span>' + tx(l) + '</span>').join('');   /* one fact per line */
  /* waste: the share of granted credits that was never used, and what was lost to */
  const waste = w12 ? [0, 1, 2, 3].map(j => L.cyc.reduce((a, r) => a + r[j], 0)) : [usedAll, L.win, 0, 0];
  const total = w12 ? granted : L.cap, W = waste.slice(1).reduce((a, b) => a + b, 0), usedStack = w12 ? used : usedAll;
  put($('#stWaste'), num(W)); put($('#stShare'), w12 ? '利用率 ' + Math.round(usedStack / total * 100) + '%' : '周期结束后结算');
  $('#stStack').innerHTML = `<i class="used" style="width:${usedStack / total * 100}%"></i><i class="waste" style="width:${W / total * 100}%"></i>`;
  $('#stStack').setAttribute('aria-label', `已使用 ${num(usedStack)} 积分，浪费 ${num(W)} 积分，共发放 ${num(total)} 积分`);
  const pct = v => Math.round(v / total * 100) + '%';
  /* only what was lost gets a row: nothing is drawn for a cause that cost nothing */
  $('#stWasteRows').innerHTML = [['已使用', usedStack, 'used'], ['窗口到期剩余', waste[1]], ['周期结束剩余', waste[2]], ['重置额度过期未用', waste[3]]].filter(([, v]) => v > 0).map(([n, v, c]) =>
    `<div class="row ${c || ''}"><div class="rt">${tx(n)}</div><div class="meter" role="meter" aria-label="${esc(n)}占已发放的比例" aria-valuemin="0" aria-valuemax="100" aria-valuenow="${Math.round(v / total * 100)}"><i style="transform:scaleX(${v / total})"></i></div><div class="rv">${tx(pct(v))}</div></div>`).join('');   /* an attribute takes plain text: tx returns markup */
  const price = ids.length === 1 && PRICES[KEYS.find(k => k.id === ids[0]).plan];
  $('#stMoney').hidden = !price;
  if (price) { $('#stMoney').style.whiteSpace = 'pre-line'; put($('#stMoney'), price.basis + '\n合计 ¥' + (W * price.per).toFixed(1)); }
  const sp = ids.length === 1 ? SPEED[dataId(ids[0])] : SPEED[dataId(ids[0])].map(([n], i) => [n, ids.reduce((a, id) => a + SPEED[dataId(id)][i][1], 0)]);
  $('#stSpeed').innerHTML = sp.map(([n, v]) => `<div class="row"><div class="rt">${tx(n)}</div><div class="rv">${tx(num(v))}</div></div>`).join('');
}

/* ---------- settings ---------- */
function renderSettings(t) {
  const res = restricted(), m = mode();
  $('#autoResetV').innerHTML = tx(AUTO.find(a => a[0] === st.auto)[1]) + CHEV;
  put($('#setModeCap'), m === 'resident' ? '持续监控并提前发送提醒' : '仅在打开应用时更新额度\n不发送提醒'); $('#setModeCap').style.whiteSpace = 'pre-line';
  const vd = verdict(), h = $('#setHealth'); put(h, { off: '未开启', notif: '无法发送提醒', set: '待设置', res: '受限', night: '昨夜有中断', ok: '正常' }[vd.k]); h.classList.toggle('warn', vd.k !== 'off' && vd.k !== 'ok');
  put($('#setPoll'), m === 'ondemand' ? '打开应用时' : res ? '后台 15 分钟' : Math.round(pollMs(t) / SEC) + ' 秒');
  /* On demand nothing runs in the background, so its alerts, its resident notification and its settings are not offered */
  $$('[data-resident]', $('#shSettings')).forEach(el => { el.hidden = m === 'ondemand'; });
  $('#setPerms').innerHTML = SETUP.map(s => { const st = setupState(s); return `<button class="row" type="button" data-setup-open><div class="rt">${tx(s[1])}</div><div class="rv${st[1] ? ' warn' : ''}">${tx(st[0])}${CHEV}</div></button>`; }).join('');
  if (isZ()) renderZSettings(t);
}
function renderKeyRows(t) {
  $('#setKeys').innerHTML = KEYS.map(k => {
    const x = vm(k.id, t), bad = x.v.c === 'stale';
    return `<button class="row big" type="button" data-keyrow="${k.id}" aria-label="账号 ${esc(label(k))}"><span class="ric">${svg('key')}</span><div class="rwrap"><div class="rt">${tx(label(k))}</div>` +
      (bad ? `<div class="rs warn">${tx(x.fail || ageText(x.age) + '没有更新')}</div>` : `<div class="rs">${tx(k.key || '')}</div>`) + `</div><div class="rv">${tx(x.p.name)}${CHEV}</div></button>`;
  }).join('') + `<button class="row" type="button" id="addAccount"><span class="ric">${svg('plus')}</span><div class="rt">添加账号</div></button>`;
}

/* ---------- alerts: what each one says. The card is HyperOS's, drawn from its stock resources, not this app's ---------- */
/* An alert names its account only when there is more than one to tell apart. Only an alert the owner must act on now
   interrupts (heads up); the rest wait in the shade. An action never repeats what a tap does: a tap opens the app. */
const SQUIRCLE = 'M100,63.22C100,73.81 100,79.11 98.2,84.81C95.93,91.03 91.03,95.94 84.81,98.2C79.78,99.79 75.07,99.98 66.77,100H50H33.23C24.93,99.98 20.22,99.79 15.19,98.2C8.97,95.94 4.07,91.03 1.8,84.81C0,79.11 0,73.81 0,63.22V50V36.78C0,26.19 0,20.89 1.8,15.19C4.07,8.97 8.97,4.06 15.19,1.8C20.22,0.21 24.93,0.02 33.23,0H50H66.77C75.07,0.02 79.78,0.21 84.81,1.8C91.03,4.06 95.93,8.97 98.2,15.19C100,20.89 100,26.19 100,36.78V50V63.22Z';
const APPICON = `<svg class="appic" viewBox="0 0 100 100" aria-hidden="true"><path d="${SQUIRCLE}" fill="#111"/><g fill="none" stroke="#fff" stroke-width="4.2" stroke-linecap="round"><path d="M39.97 67.33A17.48 17.48 0 1 1 60.03 67.33"/><path d="M50 54.9l7.79-9.31"/></g><circle cx="50" cy="54.9" r="2.85" fill="#fff"/></svg>`;
const cur = () => KEYS.find(k => k.id === st.key) || KEYS[0];
const who = () => KEYS.length > 1 ? label(cur()) + ' ' : '';
const belong = k => label(k) + (/[A-Za-z0-9]$/.test(label(k)) ? ' ' : '') + '的';   /* 小明的, dev-key 的 */
const whose = () => KEYS.length > 1 ? belong(cur()) : '';
/* what the pace is in each of the three scenarios whose alert carries it: the page's own words for that scenario, held still so that the card does not depend on the page's scenario */
const PACE = { low: '按当前速度，重置时剩 15%', crit: '按当前速度，预计 16:56 用完，比重置早 45 分钟', weeklow: '按当前速度，预计 17:38 用完' };
const NOTIFS = {
  low30:    { label: '悬浮通知 余量 30%',     sc: 'low',      heads: false, title: () => who() + '5 小时额度剩余 28%',       text: PACE.low },
  low15:    { label: '悬浮通知 余量 9%',      sc: 'crit',     heads: true,  title: () => who() + '5 小时额度剩余 9%',        text: PACE.crit, acts: ['使用重置额度'] },
  pace:     { label: '悬浮通知 即将用完',     sc: 'pace',     heads: true,  title: () => who() + '5 小时额度 18 分钟后用完',   text: '比重置早 1 小时 3 分钟', acts: ['使用重置额度'] },
  out:      { label: '悬浮通知 已用完',       sc: 'out',      heads: true,  title: () => who() + '5 小时额度已用完',          text: '29 分钟后重置', acts: ['使用重置额度'] },
  weeklow:  { label: '悬浮通知 每周紧张',     sc: 'weeklow',  heads: true,  title: () => who() + '每周额度剩余 6%',            text: PACE.weeklow, acts: ['使用重置额度'] },
  weekout:  { label: '悬浮通知 每周用完',     sc: 'weekout',  heads: true,  title: () => who() + '每周额度已用完',              text: '1 天 5 小时后重置', acts: ['使用重置额度'] },
  recovered:{ label: '悬浮通知 额度已重置',   sc: 'idle',     heads: true,  title: () => who() + '5 小时额度已重置',          text: '新额度已可用' },
  resetexp:  { label: '悬浮通知 重置额度即将过期', sc: 'resetexp',  heads: true,  title: '重置额度 42 分钟后过期',                       text: () => whose() + '5 小时额度重置，可恢复 4,560 积分', acts: ['使用'] },
  failed:   { label: '悬浮通知 更新失败',     sc: 'stale',    heads: true,  title: () => KEYS.length > 1 ? label(cur()) + '额度无法更新' : '无法更新额度', text: '网络连接失败，数据为 12 分钟前', acts: ['重试'] },
  badkey:   { label: '悬浮通知 Key 已失效',   sc: 'badkey',   heads: true,  title: () => KEYS.length > 1 ? label(cur()) + ' Key 已失效' : 'Key 已失效', text: '令牌已过期或验证不正确' },
  resetsoon:{ label: '通知栏 即将重置',       sc: 'resetsoon', heads: false, view: 'shade', title: () => who() + '5 小时额度 25 分钟后重置',   text: '剩余 4,560 积分未使用' },
  test:     { label: '通知栏 测试提醒',     sc: 'normal',   heads: false, view: 'shade', title: '测试提醒', text: '提醒通道正常' },
  autoreset: { label: '通知栏 已自动重置',     sc: 'autoreset', heads: false, view: 'shade', title: '5 小时额度已自动重置',                 text: () => (KEYS.length > 1 ? label(cur()) + ' ' : '') + '消耗 1 次重置额度' },
  resetgot:  { label: '通知栏 获得重置额度',     sc: 'normal',   heads: false, view: 'shade', title: '获得 1 次重置额度',                       text: () => (KEYS.length > 1 ? label(cur()) + ' ' : '') + '12 月 22 日 23:59 到期' },
  peaksoon: { label: '通知栏 高峰时段开始',     sc: 'peaksoon', heads: false, view: 'shade', title: '10 分钟后进入高峰时段',                 text: '按标准积分消耗，持续到 18:00' },
  peakend:  { label: '通知栏 高峰时段结束',     sc: 'offpeak',  heads: false, view: 'shade', title: '高峰时段已结束',                        text: '非高峰时段积分消耗 50%' },
  fgs:      { label: '通知栏 常驻监控通知',   sc: 'normal',   heads: false, view: 'fgs' },
  /* a heads-up alert after a downward swipe is shown expanded in place, with its action: ?notif=<id>&expanded=1 */
};
const textOf = v => typeof v === 'function' ? v() : v;
/* A card is the stock template: content-sized, the clock time (never "now") at the right of the title line and only
   when the text runs to two lines, action pills only on an expanded card. On an expanded alert a pill is the action itself. */
const ndCard = (n, o = {}) => {
  const lines = o.lines || [textOf(n.text)];
  const time = n.time === false || lines.length < 2 ? '' : `<span class="nd-time">${tx(n.time || hm(now()))}</span>`;
  if (o.one) return `<div class="nd one" role="${o.role || 'listitem'}">${APPICON}<div class="nd-main"><div class="nd-l1"><span class="nd-title">${tx(textOf(n.title))}</span><span class="nd-text">${tx(textOf(n.text))}</span></div></div></div>`;
  return `<div class="nd" role="${o.role || 'listitem'}">${APPICON}<div class="nd-main">` +
    `<div class="nd-l1"><span class="nd-title">${tx(textOf(n.title))}</span>${time}</div>` +
    `<div class="nd-text${o.expanded ? '' : ' clamp'}">${lines.map(l => tx(l)).join('<br>')}</div>` +
    (o.acts && o.acts.length ? `<div class="nd-acts">${o.acts.map((a, i) => o.live ? `<button type="button" class="nd-act" data-nact="${i}">${tx(a)}</button>` : `<span class="nd-act">${tx(a)}</span>`).join('')}</div>` : '') + `</div></div>`;
};
/* the ongoing notification of the resident monitor. The owner dislikes a busy shade, so collapsed it is one line:
   the account in the worst state and its Five-Hour Window. Expanded: every account, one line per allowance, and the
   stop action the system requires. A setting keeps it out of the shade entirely. */
function fgsNotif(t, expanded) {
  const at = (tt, idle) => idle ? '未开始计时' : when(tt, t) + ' 重置';
  const view = KEYS.map(k => ({ k, x: vm(k.id, t) })).sort((u, v) => RANK[u.x.v.c] - RANK[v.x.v.c]);
  const many = KEYS.length > 1;
  if (!expanded) {
    const { k, x } = view[0];
    return ndCard({ title: '额度监控运行中', time: false, text: (many ? label(k) + ' ' : '') + pctText(x.s, x.p.w5) + ' ' + at(x.t5, x.idle) }, { one: true });
  }
  const line = ({ k, x }) => [(many ? label(k) + '  ' : '') + '5 小时 ' + pctText(x.s, x.p.w5) + '  ' + at(x.t5, x.idle), (many ? label(k) + '  ' : '') + '每周 ' + pctText(x.sw, x.p.wk) + '  ' + at(x.tw, false)];
  const lines = view.flatMap(line);
  return ndCard({ title: '额度监控运行中', time: false, text: lines.join(String.fromCharCode(10)) }, { expanded, lines, acts: ['停止监控'] });
}
const EDITOR = `<div class="bar"><span class="tab">QuotaMonitor.kt</span><span class="tab off">UsageApi.kt</span></div><div class="code">` + [
  '<span class="ln">41</span><span class="k">private suspend fun</span> <span class="f">poll</span>(key: Key) {',
  '<span class="ln">42</span>  <span class="k">val</span> quota = api.<span class="f">usageQuota</span>(key.token)',
  '<span class="ln">43</span>  <span class="k">val</span> snapshot = Snapshot(',
  '<span class="ln">44</span>    credits5h = quota.limits.first { it.unit == <span class="s">"5h"</span> }.remaining,',
  '<span class="ln">45</span>    creditsWeekly = quota.limits.first { it.unit == <span class="s">"weekly"</span> }.remaining,',
  '<span class="ln">46</span>    reset5h = quota.nextResetTime,',
  '<span class="ln">47</span>    fetchedAt = clock.<span class="f">now</span>(),',
  '<span class="ln">48</span>  )',
  '<span class="ln">49</span>  dao.<span class="f">insert</span>(snapshot)',
  '<span class="ln">50</span>  <span class="k">val</span> view = projector.<span class="f">project</span>(snapshot, rate = burnRate.last)',
  '<span class="ln">51</span>  <span class="k">if</span> (view.level == Level.<span class="t">CRITICAL</span>) notifier.<span class="f">alertLow</span>(key, view)',
  '<span class="ln">52</span>}',
  '',
  '<span class="ln">53</span><span class="c">/** Re-check one second after a reset instant so no stale "exhausted" outlives it. */</span>',
  '<span class="ln">54</span><span class="k">override suspend fun</span> <span class="f">onReset</span>(key: Key, at: Instant) {',
  '<span class="ln">55</span>  delay(at - clock.<span class="f">now</span>() + <span class="t">1.seconds</span>)',
  '<span class="ln">56</span>  <span class="f">poll</span>(key)',
  '<span class="ln">57</span>}<span class="cur"></span>',
].map(l => l ? '<div>' + l + '</div>' : '<div>&nbsp;</div>').join('') + '</div>';
function hideNotifs() { ['#sysEd', '#shade', '#hud'].forEach(sel => { $(sel).hidden = true; }); $('#screen').classList.remove('sysmode'); }
let hudAway = null;   /* cancels the slide-away still pending for the heads-up shown before this one */
function showNotif(id, expanded) {
  if (hudAway) { hudAway(); hudAway = null; }
  hideNotifs();
  const base = NOTIFS[id]; if (!base) return;
  /* expanded: the same alert after a downward swipe on the heads-up, in place and only now with its action */
  const n = expanded && base.heads ? Object.assign({}, base, { expanded: true }) : base;
  const t = now(); $('#sysEd').hidden = false; $('#sysEd').innerHTML = EDITOR; $('#screen').classList.add('sysmode');
  if (n.heads) {
    const h = $('#hud'); hudAlert = id;
    h.classList.remove('away'); h.innerHTML = ndCard(n, { expanded: !!n.expanded, acts: n.expanded ? n.acts : null, live: !!n.expanded, role: 'alertdialog' }); h.hidden = false;
    /* the system keeps an ordinary heads-up for five seconds and then slides it back into the shade; an expanded one stays */
    if (!n.expanded && !st.bare) { const idt = setTimeout(() => { hudAway = null; h.classList.add('away'); after(320, hideNotifs); }, 5000); timers.push(idt); hudAway = () => clearTimeout(idt); }
    return;
  }
  const c = bj(t), sh = $('#shade');
  const head = `<div class="shade-clock">${tx(hm(t))}</div><div class="shade-date">${tx((c.getUTCMonth() + 1) + '月' + c.getUTCDate() + '日 ' + WD[c.getUTCDay()])}</div>`;
  const foot = '<div class="shade-hint">' + tx('系统界面示意，按 HyperOS 3 固件资源绘制') + '</div><div class="shade-foot"><i></i></div>';
  const group = `<div class="nd-grp"><b>glm-quota-notify</b><span>${tx('1 条新提醒')}</span></div>`;
  sh.innerHTML = n.view === 'fgs' ? head + fgsNotif(t, true) + foot : head + group + ndCard(n) + fgsNotif(t, false) + foot;
  sh.hidden = false;
}
$('#shade').addEventListener('click', hideNotifs);   /* a tap on the shade stands for the swipe that puts it away */
/* The head of a page shares the colour of the page: once content has scrolled under it, the edge of the content fades (the
   class `edge` on the scroller) instead of a rule being drawn under the head. */
document.addEventListener('scroll', e => { const el = e.target; if (el instanceof Element && el.matches('.scroll, .sheet-body')) el.classList.toggle('edge', el.scrollTop > 0); }, true);
/* A tap on a heads-up stands for the system's downward swipe: the alert expands in place, and only now shows its action.
   The action does what it says without a pass through the page: a reset goes straight to the confirmation of the reset
   the alert is about, the allowance's own, or the one about to run out; a retry fetches at once. */
let hudAlert = null;
$('#hud').addEventListener('click', e => {
  if (!hudAlert) return;
  const b = e.target.closest('[data-nact]');
  if (!b) { showNotif(hudAlert, true); return; }
  const n = NOTIFS[hudAlert], a = n.acts[+b.dataset.nact], t = now();
  hideNotifs();
  if (a === '重试') { retryNow(); return; }
  if (!/^使用/.test(a)) return;
  const x = vm(st.key, t), weekly = /每周/.test(textOf(n.title));
  const pick = n.sc === 'resetexp' ? expiring(x, t)[0] : resetsInfo(x, t).list.find(c => c.k === (weekly ? 'w' : 'h') && gainOf(x, c) > 0);
  if (pick) openAlert(pick, null); else { buildResetList(t); openSheet(shResets, null); }
});

/* ---------- prototype chrome ---------- */
function syncUrl() { const u = new URL(location.href); u.searchParams.set('variant', st.variant); ['state', 'key', 'tab', 'range', 'accounts', 'ts', 'skin', 'auto'].forEach(f => { const v = { state: st.sc, key: st.key, tab: st.tab, range: st.range, accounts: KEYS.length, ts: st.ts, skin: st.skin, auto: st.auto }[f]; if (v != null && v !== { state: 'normal', key: 'pro', tab: 'watch', range: 'cycle', accounts: 1, ts: 1, skin: 'zcode', auto: 'auto' }[f]) u.searchParams.set(f, v); else u.searchParams.delete(f);   /* no key to name when there is no account */ }); history.replaceState(null, '', u); syncPms(); }   /* and the buttons of the bar name what is chosen */
/* Which design is on screen: the chosen one, or the page for an owner who has no account yet. */
const showVariants = () => { const v = !KEYS.length ? 'empty' : st.skin === 'zcode' ? 'Z' : st.variant; $$('.variant').forEach(s => { s.hidden = s.dataset.v !== v; }); };
function setVariant(v) { st.variant = v; if (v === 'C' && KEYS.length < 2) { setAccounts(2); return; }   /* all accounts needs two */ showVariants(); put($('#vLabel'), VNAME[v]); renderAll(); syncUrl(); }
function setScenario(id) { st.sc = id; live = {}; fetchAt = 0; loadedAt = Date.now(); timers.forEach(clearTimeout); timers = []; $('#scSel').value = id; if (SC[id].many && KEYS.length < 2) setAccounts(2); renderAll(); if (settingsShown()) renderSettings(now()); renderKeyRows(now()); syncUrl(); }
/* How many accounts are in use. Removing the one on screen falls back to the first; the all-accounts view needs two. */
function setAccounts(n) {
  if (SC[st.sc].many && n < 2) n = 2;
  KEYS = buildKeys(n);
  st.nAcc = n;
  if (!KEYS.some(k => k.id === st.key)) st.key = KEYS[0] ? KEYS[0].id : null;
  if (n < 2 && st.variant === 'C') st.variant = 'B';
  $('#acSel').value = String(n); showVariants(); put($('#vLabel'), VNAME[st.variant]);
  renderAll(); renderKeyRows(now()); if (st.tab === 'stats') renderStats(); syncUrl();
}
function applyTheme() {
  /* Colours change at once when the theme changes. With their transitions on, every one of them would run at the same moment. */
  const off = document.createElement('style'); off.textContent = '*,*::before,*::after{transition:none!important}'; document.head.append(off);
  const r = st.theme === 'auto' ? (matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light') : st.theme; $('#screen').dataset.theme = r; $$('.pseg [role=radio]').forEach(b => b.setAttribute('aria-checked', b.dataset.th === st.theme));
  void document.body.offsetHeight;
  requestAnimationFrame(() => requestAnimationFrame(() => off.remove()));
}
/* The text scale is one multiplier on the six type tokens; the page reflows around the larger text. */
function applyTextScale() {
  document.documentElement.style.setProperty('--ts', st.ts); $('#screen').classList.toggle('ts-big', st.ts >= 1.4); $('#tsSel').value = String(st.ts); fit();
}
function fit() { if (st.bare) return; const pb = $('.pbar').offsetHeight; document.documentElement.style.setProperty('--pb', (pb + 24) + 'px'); const s = Math.min(1, (innerHeight - pb - 36) / 889, (innerWidth - 24) / 420); $('.phone').style.setProperty('--s', s.toFixed(4)); }
function switchTab(name) {
  if (isZ() && name === 'stats') { openZStats($('#zStats')); return; }   /* the second design has a page for its statistics, not a tab */
  st.tab = name;
  ['watch', 'stats'].forEach(n => { const p = $('#p-' + n), on = n === name; p.hidden = !on; const tb = $('#tab-' + n); tb.setAttribute('aria-selected', on); tb.tabIndex = on ? 0 : -1; });   /* the content changes at once */
  put($('#statsTitle'), isZ() ? '用量统计' : '统计');
  if (name === 'stats') renderStats(); syncUrl();
}
function wireSeg(el, onPick) {
  const btns = $$('[role=radio]', el), thumb = $('.thumb', el);
  const pick = b => { btns.forEach(x => { const on = x === b; x.setAttribute('aria-checked', on); x.tabIndex = on ? 0 : -1; }); if (thumb) thumb.style.transform = 'translateX(' + (btns.indexOf(b) * 100) + '%)'; onPick(b); };
  el.addEventListener('click', e => { const b = e.target.closest('[role=radio]'); if (b) pick(b); });
  el.addEventListener('keydown', e => { const i = btns.indexOf(document.activeElement); if (i < 0) return; let j = null; if (e.key === 'ArrowRight' || e.key === 'ArrowDown') j = (i + 1) % btns.length; if (e.key === 'ArrowLeft' || e.key === 'ArrowUp') j = (i - 1 + btns.length) % btns.length; if (j != null) { e.preventDefault(); e.stopPropagation(); btns[j].focus(); pick(btns[j]); } });
}
const toggle = el => { const on = el.getAttribute('aria-checked') !== 'true'; el.setAttribute('aria-checked', on); el.classList.toggle('on', on); };

/* ---------- overlays ---------- */
const scrim = $('#scrim'), scrim2 = $('#scrim2'), tabbar = $('.tabbar'), menu = $('#keyMenu'), shResets = $('#shResets'), shAuto = $('#shAuto'), shOnboard = $('#shOnboard'), shHealth = $('#shHealth'), shSettings = $('#shSettings'), shAcc = $('#shAccount'), alUse = $('#alUse');
let openEl = null, lastUseBtn = null, pendingUse = -1, alAction = null;
/* The second scrim catches the tap outside a menu, a select or a confirmation. Only a confirmation dims the page: a dropdown is an overlay with a shadow and nothing behind it, as ZCode's own are. */
const syncScrim2 = () => scrim2.classList.toggle('dim', !alUse.hidden);
const under = [];   /* the sheets under the open one, the one just under it last */
/* An overlay opens by one class and is hidden by a timer. That timer must not outlive a new opening of the same
   overlay: a close followed at once by an open once let the old timer hide what had just opened. Its length is the
   exit the stylesheet gives the element, so the two can never disagree. */
const ms = el => Math.max(...getComputedStyle(el).transitionDuration.split(',').map(t => parseFloat(t) * 1000));
const show = el => { clearTimeout(el._t); el.hidden = false; el.classList.remove('open'); el.getBoundingClientRect(); el.classList.add('open'); };
const hide = el => {
  if (el.hidden) return;
  el.classList.remove('open', 'drag'); el.style.transform = ''; clearTimeout(el._t);
  el._t = setTimeout(() => { el.hidden = true; }, ms(el) + 40);
};
/* A sheet can open above another, and a page above a page: the account sheet above the settings page, the setup page
   above the self-check page. The ones below stay, inert, and are handed back in turn as the ones above close. Each
   sheet remembers the control that opened it. */
function openSheet(el, trigger, quiet) {
  el._tr = trigger || null; el._trId = trigger ? trigger.id || trigger.dataset.resets : null;
  if (openEl) { openEl.inert = true; under.push(openEl); } openEl = el;
  if (el === pgSettings()) { renderSettings(now()); if (!isZ()) renderKeyRows(now()); }
  show(el); scrim.classList.toggle('on', !el.classList.contains('full')); $('#app').inert = true; tabbar.inert = true;
  /* focus lands once it has risen, unless the sheet has already put it somewhere more useful, such as a text field */
  if (!quiet && !el.contains(document.activeElement)) setTimeout(() => { const c = $('[data-close]', el); if (c) c.focus({ preventScroll: true }); }, ms(el) * .8);
}
/* Focus returns to the control that opened the sheet; variant C rebuilds its rows, so look the trigger up again by key. */
function refocus(el) {
  let b = el && el._tr;
  if (b && !b.isConnected) b = (el._trId && $('[data-resets="' + el._trId + '"]')) || document.getElementById(el._trId);
  if (b) b.focus({ preventScroll: true });
}
function closeSheet() {
  if (!openEl) return;
  if (zRecBack()) return;   /* a window reached through its cycle goes back to the cycle first */
  const el = openEl;
  openEl = under.pop() || null;
  hide(el); scrim.classList.toggle('on', !!openEl && !openEl.classList.contains('full'));
  if (openEl) openEl.inert = false; else { $('#app').inert = false; tabbar.inert = false; }
  /* the self-check page shows the settings among its facts, so it is drawn again when the setup page above it closes */
  redrawUnder(el);
  if (el === zpRec) { st.zrecBack = []; zRecCur = null; }   /* the page closed for good: nothing to go back to */
  refocus(el);
}
/* drag any sheet down to dismiss: 1:1 tracking, rubber band, projection with release velocity */
let drag = null;
[shResets, shSettings, shAcc].forEach(sh => {
  sh.addEventListener('pointerdown', e => {
    if (openEl !== sh || e.target.closest('button,[role=radio],[role=switch],select,input,a,label')) return;   /* a press on a control is the control's, never a drag */
    if (e.target.closest('.sheet-body') && $('.sheet-body', sh).scrollTop > 0) return;
    drag = { y: e.clientY, ly: e.clientY, lt: performance.now(), vy: 0 }; sh.classList.add('drag'); sh.setPointerCapture(e.pointerId);
  });
  sh.addEventListener('pointermove', e => {
    if (!drag) return; const t = performance.now(), dy = Math.max(0, e.clientY - drag.y);
    drag.vy = (e.clientY - drag.ly) / Math.max(1, t - drag.lt) * 1000; drag.ly = e.clientY; drag.lt = t; drag.dy = dy;
    sh.style.transform = 'translateY(' + (dy * 1.6 / (1 + 1.6 * Math.abs(dy) / sh.offsetHeight)).toFixed(1) + 'px)';
  });
  /* It commits once half of it has been pulled away, or on a flick; otherwise it settles back where it was. */
  const end = () => { if (!drag) return; const d = drag; drag = null; sh.classList.remove('drag'); if ((d.dy || 0) > sh.offsetHeight / 2 || d.vy > 600) closeSheet(); else sh.style.transform = ''; };
  sh.addEventListener('pointerup', end); sh.addEventListener('pointercancel', end);
});
/* title menu: one roving tab stop, the checked item focused, closes when focus leaves it */
function openMenu(trigger, quiet) {
  if (!KEYS.length) return;   /* no account, no account menu */
  /* The menu hangs 8 px to the left of the block under the title and 10 px below it: the line under the title where the
     design shows one (the first design), the title itself where there is none (the second, which hides that line). */
  const lab = $('#titleLabel').getBoundingClientRect(), sub = $('#navSub').getBoundingClientRect(), s = $('#screen').getBoundingClientRect(), sc = s.width / 400, t = now();
  const hasSub = sub.width > 0, under = hasSub ? sub : trigger.getBoundingClientRect(), n = hasSub ? sub : lab;
  const z = isZ(), many = KEYS.length > 1 && (z || st.variant !== 'A'), cur = !z && st.variant === 'C' ? 'all' : st.key;
  const items = (!z && many ? [{ id: 'all', label: '全部账号', right: KEYS.length + ' 个' }] : [])
    .concat(many || !z ? KEYS.map(k => { const x = vm(k.id, t); return { id: k.id, label: label(k), right: x.v.t, cls: cls(x.v) }; }) : []);
  const k = KEYS.find(x => x.id === st.key);
  /* in the second design the menu opens with the head of the sidebar footer's menu (7.1.6): the avatar, the name, the plan, the key; and it keeps the way to the statistics */
  const head = z && k ? `<div class="zmh"><span class="zavatar">${esc([...label(k)][0] || '?')}</span><div class="zmh-t"><div class="zmh-n"><span>${tx(label(k))}</span><span class="zpill">${tx(k.plan)}</span></div><div class="zmh-id">${tx(k.key || '')}${svg('copy')}</div></div></div>` : '';
  menu.innerHTML = head + (z && many ? '<div class="zmenu-sep"></div>' : '') +
    items.map(it => `<button class="mi" role="menuitemradio" aria-checked="${it.id === cur}" data-key="${it.id}" tabindex="${it.id === cur ? 0 : -1}"><span class="chk">${svg('check')}</span>${tx(it.label)}<small class="${it.cls || ''}">${tx(it.right)}</small></button>`).join('') +
    (z && KEYS.length ? `<div class="zmenu-sep"></div><button class="mi go" role="menuitem" data-go="stats" tabindex="-1"><span class="chk">${svg('chart')}</span>用量统计</button>` : '');
  trigger.setAttribute('aria-expanded', 'true'); show(menu);
  menu.style.left = ((n.left - s.left) / sc - 8) + 'px'; menu.style.top = ((n.bottom - s.top) / sc + 10) + 'px';
  scrim2.classList.add('on'); syncScrim2();
  const first = $('.mi[aria-checked=true]', menu) || $('.mi', menu);
  if (!quiet && first) first.focus({ preventScroll: true });
}
function closeMenu(refocus) {
  if (menu.hidden) return; hide(menu); if (alUse.hidden && zMenu.hidden) scrim2.classList.remove('on'); syncScrim2();
  $('#titleBtn').setAttribute('aria-expanded', 'false');
  if (refocus) $('#titleBtn').focus({ preventScroll: true });
}
let toastTimer = 0;
function toast(s) { const el = $('#toast'); put(el, s); el.classList.add('on'); clearTimeout(toastTimer); toastTimer = setTimeout(() => el.classList.remove('on'), 2600); }

/* resets: the list, then an irreversible confirmation that says what is gained and what it costs */
function buildResetList(t) {
  const x = vm(st.key, t), ci = resetsInfo(x, t);
  if (st.skin === 'zcode') {
    /* ZCode's reset dialog lists each reset as a row on the surface colour: its name, what it gives back, when it runs out, then a green button */
    $('#resetList').innerHTML = ci.list.length ? ci.list.map((c, i) => {
      const h = c.k === 'h', gain = Math.max(0, (h ? x.p.w5 : x.p.wk) - (h ? x.s : x.sw)), full = gain <= 0, blocked = h && x.capped, left = c.exp - t;
      const side = !h && x.s < x.p.w5 ? '5 小时额度同时重置' : blocked ? (x.outw ? '每周额度重置后可用' : '受每周额度限制') : '';
      return `<div class="zcr"><div class="zcr-tx"><div class="zcr-t">${tx(KIND[c.k])}${i === 0 && ci.list.length > 1 ? '<span class="zpill">优先</span>' : ''}</div>` +
        `<div class="zcr-s">${tx('可恢复 ' + num(gain) + ' 积分')}</div>${side ? `<div class="zcr-s">${tx(side)}</div>` : ''}<div class="zcr-s exp${left < HOUR ? ' warn' : ''}">${tx(md(c.exp) + '过期')}</div></div>` +
        `<button class="zbtn sm ok" data-use="${i}" aria-label="使用${KIND[c.k]}" ${full || blocked ? 'disabled' : ''}>${full ? '无需重置' : blocked ? '暂不可用' : '重置'}</button></div>`;
    }).join('') : '<p class="zcr-empty">暂无可用的重置额度</p>';
    return;
  }
  $('#resetList').innerHTML = ci.list.length ? ci.list.map((c, i) => {
    const h = c.k === 'h', gain = Math.max(0, (h ? x.p.w5 : x.p.wk) - (h ? x.s : x.sw)), full = gain <= 0, blocked = h && x.capped, left = c.exp - t;
    const side = !h && x.s < x.p.w5 ? '<div class="rs">' + tx('5 小时额度同时重置') + '</div>' : blocked ? `<div class="rs">${x.outw ? '每周额度重置后可用' : '受每周额度限制'}</div>` : '';
    return `<div class="row big"><span class="ric">${svg('reset')}</span><div class="rwrap"><div class="rt">${tx(KIND[c.k])}${i === 0 && ci.list.length > 1 ? '<span class="tag">优先</span>' : ''}</div>` +
      `<div class="rs">${tx('可恢复 ' + num(gain) + ' 积分')}</div>${side}<div class="rs${left < HOUR ? ' warn' : ''}">${tx(md(c.exp) + ' 过期')}</div></div>` +
      `<button class="btn" data-use="${i}" aria-label="使用${KIND[c.k]}" ${full || blocked ? 'disabled' : ''}>${full ? '无需重置' : blocked ? '暂不可用' : '使用'}</button></div>`;
  }).join('') : '<div class="row"><div class="rt">暂无可用的重置额度</div></div>';
}
function openAlert(reset, btn, quiet) {
  const t = now(), x = vm(st.key, t), h = reset.k === 'h', gain = Math.max(0, (h ? x.p.w5 : x.p.wk) - (h ? x.s : x.sw));
  put($('#alT'), h ? '重置 5 小时额度？' : '重置本周额度？');
  const ls = ['恢复 ' + num(gain) + ' 积分'];
  if (!h && x.s < x.p.w5) ls.push('5 小时额度同时重置');
  const tt = h ? x.ttr5 : x.ttw;
  if (h && x.capped) ls.push(x.outw ? '每周额度已用完，重置后仍不可用' : '受每周额度限制，最多可用 ' + num(x.sw) + ' 积分');
  else if (tt > 0 && tt < 3 * HOUR) ls.push((h ? '5 小时额度' : '每周额度') + ' ' + dur(tt, 'ceil') + '后自动重置');
  ls.push('重置后无法撤销');
  if (st.skin === 'zcode') {
    /* ZCode's second step: a tile that shows what is left now, an arrow, what will be left after; then what it costs, and what to think over first */
    const pct = s => Math.round(s / (h ? x.p.w5 : x.p.wk) * 100) + '%', notes = [];
    if (!h && x.s < x.p.w5) notes.push(['5 小时额度同时重置', 0]);
    if (h && x.capped) notes.push([x.outw ? '每周额度已用完，重置后仍不可用' : '受每周额度限制，最多可用 ' + num(x.sw) + ' 积分', 1]);
    else if (tt > 0 && tt < 3 * HOUR) notes.push([(h ? '5 小时额度' : '每周额度') + ' ' + dur(tt, 'ceil') + '后刷新', 1]);   /* the natural refresh: never 自动重置 here, which is the name of the feature the owner may be about to rely on */
    notes.push(['消耗 1 次重置额度，' + md(reset.exp) + '过期，重置后无法撤销', 0]);
    /* what the simulation says of this reset: that now is the best moment for it, or the plan that gives more */
    const a = resetAdvice(x, t, reset.k);
    if (a && a.best.used && a.best.usedAt <= t) notes.push(['现在重置，连续可用 ' + dur(a.best.stretch), 0]);
    else if (a && a.best.used) notes.push([planTitle(a.best, a.reset, t) + '，连续可用 ' + dur(a.best.stretch) + (a.nowP && a.best.stretch > a.nowP.stretch ? '，多 ' + dur(a.best.stretch - a.nowP.stretch) : ''), 1]);
    else if (a && a.nowP && x.t5 != null) notes.push([(x.s > 0 && reset.k === 'h' ? '当前还剩 ' + num(x.s) + ' 积分，重置会丢掉。' : '') + (x.out5 ? when(x.t5, t) + ' 刷新后可用' : '等 ' + when(x.t5, t) + ' 刷新') + '，不使用重置额度', 1]);
    else if (a && a.nowP) notes.push(['现在重置会丢掉 ' + num(reset.k === 'h' ? x.s : x.sw) + ' 积分', 1]);
    $('#alM').innerHTML = '<span class="ztile-c"><span class="ztile-c-l">' + tx(h ? '5 小时剩余' : '每周剩余') + '</span><span class="ztile-c-v"><span class="was">' + tx(pct(h ? x.s : x.sw)) + '</span>' + svg('arrowr') +
      '<span>' + tx(h && x.capped ? num(Math.min(x.p.w5, x.sw)) + ' 积分' : '100%') + '</span></span></span>' +
      notes.map(([l, w]) => '<span class="zhint' + (w ? ' warn' : '') + '">' + tx(l) + '</span>').join('');
  } else $('#alM').innerHTML = '<b>' + tx(ls[0]) + '</b>' + ls.slice(1).map(l => tx(l)).join('<br>');
  alUse.classList.remove('zconfirm');
  lastUseBtn = btn || null; pendingUse = resetsInfo(x, t).list.indexOf(reset); alAction = useReset; put($('#alOk'), '重置'); $('#alOk').classList.remove('danger');
  scrim2.classList.add('on'); if (openEl) openEl.inert = true; show(alUse); syncScrim2(); if (!quiet) $('#alCancel').focus();
}
/* The same confirmation for anything irreversible that is not a reset. */
function openConfirm(o) {
  lastUseBtn = o.back || null; pendingUse = -1; alAction = o.act;
  alUse.classList.add('zconfirm');   /* anything but a reset takes ZCode's shared confirmation: a warning sign, a title, stacked buttons */
  put($('#alT'), o.t); $('#alM').innerHTML = o.lines.map(l => tx(l)).join('<br>'); put($('#alOk'), o.ok); $('#alOk').classList.toggle('danger', !!o.danger);
  scrim2.classList.add('on'); if (openEl) openEl.inert = true; show(alUse); syncScrim2();
}
function closeAlert() {
  hide(alUse); if (menu.hidden && zMenu.hidden) scrim2.classList.remove('on'); syncScrim2(); if (openEl && zMenu.hidden) openEl.inert = false;
  const b = lastUseBtn && lastUseBtn.isConnected ? lastUseBtn : $('[data-use]:not([disabled])', $('#resetList')); if (b) b.focus({ preventScroll: true });
}

/* ---------- wiring ---------- */
$$('[data-icon]').forEach(el => { el.innerHTML = ICON[el.dataset.icon]; el.setAttribute('aria-hidden', 'true'); });
if (st.bare) { document.body.setAttribute('bare', ''); document.body.classList.add('shot'); }
if (q.get('full')) document.body.classList.add('full');   /* screenshots only: the page unrolled, nothing left below the fold */
$('#scSel').innerHTML = Object.keys(SC).map(id => `<option value="${id}">${SC[id].label}</option>`).join('');
syncClock(now()); renderKeyRows(now());

$('#tab-watch').addEventListener('click', () => switchTab('watch'));
$('#tab-stats').addEventListener('click', () => switchTab('stats'));
wireSeg($('#z-curve .zseg'), b => { st.zcur = b.dataset.cur; renderAll(); });
['pointermove', 'pointerdown', 'pointerout', 'pointerup'].forEach(ev => $('#screen').addEventListener(ev, readCurve));   /* a finger or the pointer reads a curve */
$('#zStats').addEventListener('click', () => switchTab('stats'));   /* the second design: the statistics are one tap away at the right of the state, as ZCode's own headers keep their icons */
/* the rule for the automatic reset, on the monitor page of the second design: the row leads to Settings on its section 重置额度 and puts the focus on the select. It does not open the dropdown: a page just arrived at is not covered by a menu and a scrim */
$('#z-auto').addEventListener('click', e => { st.zsec = 'resets'; openSheet(zpSettings, e.currentTarget); const s = $('[data-sel="auto"]', zpSettings); if (s) s.focus({ preventScroll: true }); });
$('.tabbar').addEventListener('keydown', e => { if (e.key !== 'ArrowLeft' && e.key !== 'ArrowRight') return; e.preventDefault(); e.stopPropagation(); const n = st.tab === 'watch' ? 'stats' : 'watch'; switchTab(n); $('#tab-' + n).focus(); });

$('#titleBtn').addEventListener('click', e => { e.stopPropagation(); menu.classList.contains('open') ? closeMenu(true) : openMenu(e.currentTarget); });
$('#titleBtn').addEventListener('keydown', e => { if (e.key !== 'ArrowDown' && e.key !== 'ArrowUp') return; e.preventDefault(); e.stopPropagation(); if (!menu.classList.contains('open')) openMenu(e.currentTarget); });
menu.addEventListener('click', e => { const g = e.target.closest('[data-go]'); if (g) { closeMenu(false); if (g.dataset.go === 'stats') switchTab('stats'); return; }
  const b = e.target.closest('[data-key]'); if (!b) return;
  if (b.dataset.key === 'all') setVariant('C'); else { st.key = b.dataset.key; if (st.variant === 'C') setVariant('B'); else renderAll(); }
  closeMenu(true); });
menu.addEventListener('keydown', e => {
  const items = $$('.mi', menu), i = items.indexOf(document.activeElement);
  if (e.key === 'Escape') { e.preventDefault(); closeMenu(true); }
  else if (e.key === 'Tab') closeMenu(false);
  else if (e.key === 'ArrowDown' || e.key === 'ArrowUp' || e.key === 'Home' || e.key === 'End') {
    e.preventDefault(); const n = items.length, j = e.key === 'Home' ? 0 : e.key === 'End' ? n - 1 : (i + (e.key === 'ArrowDown' ? 1 : n - 1)) % n;
    items.forEach((it, k) => { it.tabIndex = k === j ? 0 : -1; }); items[j].focus();
  }
});

$('#btnSettings').addEventListener('click', e => openSheet(pgSettings(), e.currentTarget));
$('#noticeBtn').addEventListener('click', e => {
  const b = e.currentTarget;
  if (b.dataset.go === 'settings') { openSheet(pgSettings(), b); return; }
  if (b.dataset.go === 'health') { renderHealth(); openSheet(pgHealth(), b); return; }
  retryNow();
});
/* A retry asks for every account at once, as the notice on the page and the alert's action do */
function retryNow() { KEYS.forEach(k => { live[k.id] = Object.assign({}, live[k.id], { fail: null }); }); fetchAt = now(); renderAll(); renderKeyRows(now()); toast('额度已更新'); }
document.addEventListener('click', e => {
  const rst = e.target.closest('#z-resets [data-rst]');   /* a reset of the second design's monitor page: straight to its confirmation */
  if (rst) { openAlert(resetsInfo(vm(st.key, now()), now()).list[+rst.dataset.rst], rst); return; }
  const c = e.target.closest('[data-resets], #a-resets, #b-resets, #a-use, #b-use');
  if (c && !c.disabled) {
    if (c.dataset.resets) st.key = c.dataset.resets; buildResetList(now()); openSheet(shResets, c); return;
  }
  const ot = e.target.closest('[data-other]');
  if (ot) { st.key = ot.dataset.other; renderAll(); syncUrl(); return; }
  const o = e.target.closest('[data-open]');
  if (o) { st.key = o.dataset.open; setVariant('B'); $('#titleBtn').focus({ preventScroll: true }); return; }
  if (e.target.closest('[data-close]')) closeSheet();
  const u = e.target.closest('[data-use]');
  if (u && !u.disabled) openAlert(resetsInfo(vm(st.key, now()), now()).list[+u.dataset.use], u);
  const kr = e.target.closest('[data-keyrow]'); if (kr) { openAccount(kr.dataset.keyrow, kr); return; }
  if (e.target.closest('#addAccount, #e-add')) { openAccount(null, e.target.closest('#addAccount, #e-add')); return; }
});

/* ---------- background setup: the step after the first account, and again from Settings ---------- */
/* The five things the system asks for before alerts arrive on time from the background. What the app can read back
   (notifications, the battery exemption, exact alarms) it shows as done once it is; Xiaomi's autostart and power
   policy have no official API (docs/research/2026-11-19-android-keep-alive.md, D.3), so the app only says that it
   opened the page and leaves the state for the owner to confirm. */
const SETUP = [
  ['notif', '通知', '未允许时无法收到提醒', '允许', '已允许', true],
  ['battery', '电池优化', '无限制时后台不受限', '设置', '无限制', true],
  ['policy', '省电策略', '与电池优化相同，设为无限制', '设置', '已打开', false],
  ['alarm', '精确闹钟', '监控被结束后 15 分钟内重启', '允许', '已允许', true],
  ['autostart', '自启动', '开机或更新后自动开始监控', '设置', '已打开', false],
];
/* Done by default, as on a phone that is set up; ?setup=pending shows the page before; a restricted background
   (a scenario with res) comes from settings that are missing. */
const setup = Object.fromEntries(SETUP.map(([id]) => [id, !(q.get('setup') === 'pending' || (SC[st.sc].res && id !== 'notif'))]));
const setupState = ([id, , , , done, known]) => { const ok = setup[id]; return known ? (ok ? [done, false] : ['未设置', true]) : (ok ? [done, false] : ['未确认', false]); };
function renderSetup() {
  if (isZ()) { renderZSetup(); return; }
  put($('#onbLater'), mode() === 'ondemand' ? '保持按需模式' : '改为按需模式');
  $('#onbList').innerHTML = SETUP.map(s => { const [txt, warn] = setupState(s), ok = setup[s[0]]; return `<button class="row big" type="button" data-step="${s[0]}"><div class="rwrap"><div class="rt">${tx(s[1])}</div><div class="rs">${tx(s[2])}</div></div>` +
    (ok ? `<div class="rv ok">${CHECK}${tx(txt)}</div>` : `<div class="rv act${warn ? ' warn' : ''}">${tx(s[3])}${CHEV}</div>`) + '</button>'; }).join('');
}
/* ---------- the self-check: what really happened, for the owner to judge his own HyperOS build ---------- */
/* ADR-0002: the screen is required and must be shown from real data. The numbers come from the log the app keeps:
   every poll it planned and whether it ran on time, and every time the service came back by itself, by the watchdog,
   or after a boot or an update. "Planned" is the app's own schedule, so the comparison shows what the system allowed,
   not how tight the schedule was. The night is reported on its own, because HyperOS freezes apps overnight on some
   builds and not on others. */
const NIGHT_MIN = 540;   /* 23:00 to 08:00 at the normal minute */
const NIGHT_QUIET = { gaps: [['03:40', '03:42']] };
const mins = s => { const [h, m] = s.split(':').map(Number); return h * 60 + m; };
const gapLen = g => (mins(g[1]) - mins(g[0]) + 1440) % 1440 || 1440;   /* a gap may cross midnight */
const longest = gaps => dur(Math.max(...gaps.map(gapLen)) * MIN);
/* The verdict names the first thing that is wrong, in the order the owner can fix it: the notification permission,
   a setting the app can read, the ones it cannot and only knows were opened, then what the run shows. */
function verdict() {
  if (mode() === 'ondemand') return { k: 'off', v: ['', '按需模式，仅打开应用时更新'], cap: '不在后台运行，不发送提醒' };
  const todo = setupTodo(), readable = todo.filter(s => s[5]), names = list => list.map(s => s[1]).join('，');
  if (!setup.notif) return { k: 'notif', v: ['bad', '无法发送提醒'], cap: '通知权限未开启' };
  if (readable.length) return { k: 'set', v: ['warn', names(readable) + '未设置'], cap: '系统会限制后台运行' };
  if (todo.length) return { k: 'set', v: ['warn', todo.length + ' 项设置未确认'], cap: names(todo) };
  if (restricted()) return { k: 'res', v: ['warn', '监控正被系统限制'], cap: '已连续运行 42 分钟，更新间隔 15 分钟' };
  if (SC[st.sc].night) return { k: 'night', v: ['warn', '昨夜监控中断'], cap: '当前运行正常' };
  return { k: 'ok', v: ['ok', '监控在后台正常运行'], cap: '已连续运行 3 小时 12 分钟' };
}
function health() {
  const t = now(), sc = SC[st.sc], vd = verdict();
  if (vd.k === 'off') return Object.assign(vd, { ondemand: true, last: { ok: snapAt ? hms(snapAt) : '', fail: ['', ''] } });
  const res = restricted(), night = sc.night ? { gaps: sc.night } : NIGHT_QUIET, lost = night.gaps.reduce((a, g) => a + gapLen(g), 0);
  const x = KEYS.length ? vm(st.key, t) : null;
  return Object.assign(vd, {
    day: res ? { done: 1200, planned: 1440, gaps: [['09:00', '09:14'], ['13:02', '13:17']] } : { done: 1436, planned: 1440, gaps: [['01:12', '01:16']] },
    night: Object.assign({ done: NIGHT_MIN - lost, planned: NIGHT_MIN }, night),
    back: res ? { sticky: 0, watchdog: 0, boot: 1 } : { sticky: 2, watchdog: 1, boot: 0 },
    last: { ok: snapAt ? hms(snapAt) : '', fail: x && x.fail ? ['刚才', x.fail] : ['昨天 22:41', '网络连接失败'] },
    since: '11 月 21 日',
  });
}
const gapList = gaps => gaps.map(g => g[0] + ' 至 ' + g[1]).join('，');
/* An interruption is worth a warning colour from ten minutes: at a poll a minute, a few missed polls are not */
const gapHot = gaps => gaps.some(g => gapLen(g) >= 10);
const gapNote = gaps => gaps.length ? '中断 ' + gaps.length + ' 段，最长 ' + longest(gaps) + (gapHot(gaps) ? '，' + gapList(gaps) : '') : '无中断';
/* What is left to do among the settings, in one line. */
const setupTodo = () => SETUP.filter(s => !setup[s[0]]);
const setupLine = () => { const todo = setupTodo(); return todo.length ? [todo.length + ' 项待处理', todo.map(s => s[1]).join('，')] : [SETUP.length + ' 项已设置', '']; };
function renderHealth() {
  const h = health();
  if (isZ()) { $('#zheaBody').innerHTML = zHealth(h); return; }
  const body = $('#heaBody');
  /* the first design: the verdict first, as a state word, then one card of what happened and one of what is set */
  const kv = (k, v, sub, warn) => `<div class="row"><div class="rwrap"><div class="rt${warn ? ' warn' : ''}">${tx(k)}</div>${sub ? `<div class="rs">${tx(sub)}</div>` : ''}</div><div class="rv${warn ? ' warn' : ''}">${tx(v)}</div></div>`;
  const sec = (title, inner) => `<div class="h"><h2>${tx(title)}</h2></div><div class="rows">${inner}</div>`;
  const [line, names] = setupLine(), hot = setupTodo().some(s => setupState(s)[1]);
  let html = `<p class="verdict ${h.v[0]}">${tx(h.v[1])}</p><p class="caption">${tx(h.cap)}</p>`;
  html += sec('运行记录', (h.ondemand ? '' :
      kv('更新', num(h.day.done) + ' / ' + num(h.day.planned) + ' 次', '最近 24 小时，' + gapNote(h.day.gaps), gapHot(h.day.gaps))
      + kv('昨夜更新', num(h.night.done) + ' / ' + num(h.night.planned) + ' 次', '23:00 至 08:00，' + gapNote(h.night.gaps), gapHot(h.night.gaps))
      + kv('自动恢复', (h.back.sticky + h.back.watchdog + h.back.boot) + ' 次', '被结束后重启 ' + h.back.sticky + '，闹钟唤醒 ' + h.back.watchdog + '，开机或更新 ' + h.back.boot))
    + kv('上次更新', h.last.ok || '暂无', h.last.fail[1] ? '上次失败 ' + h.last.fail[0] + '，' + h.last.fail[1] : ''));
  html += sec('相关设置', (h.ondemand ? `<button class="row" type="button" data-setup-open><div class="rt">改为常驻监控</div><div class="rv">${CHEV}</div></button>`
      : `<button class="row" type="button" data-setup-open><div class="rwrap"><div class="rt${hot ? ' warn' : ''}">${tx(line)}</div>${names ? `<div class="rs">${tx(names)}</div>` : ''}</div><div class="rv">${CHEV}</div></button>`) + kv('常驻通知', h.ondemand ? '没有' : '通知栏显示'));
  if (!h.ondemand) html += `<div class="cta-row hea"><button class="cta sec" type="button" data-act="test">发送测试提醒</button><button class="cta sec" type="button" data-act="recheck">重新检测</button></div>`;
  html += `<p class="caption">${h.ondemand ? '按需模式没有后台运行记录' : '自 ' + tx(h.since) + ' 起记录，数据来自本机的运行日志'}</p>`;
  body.innerHTML = html;
}
/* The self-check page of the second design: ZCode's error notice (7.4), a sign and the verdict with no container, its
   caption under it, then the record and the settings as cards of settings rows, and the two actions as an action bar */
function zHealth(h) {
  const val = (s, warn) => `<span class="zsv${warn ? ' warn' : ''}">${tx(s)}</span>`;
  let html = `<div class="znote-i ${h.v[0] || 'neutral'}">${svg(h.v[0] === 'ok' ? 'check' : h.v[0] === 'bad' ? 'xmark' : 'info')}<span>${tx(h.v[1])}</span></div><p class="znote-c">${tx(h.cap)}</p>`;
  html += `<section class="zsec2"><div class="zgh">运行记录</div><div class="zcard">` + (h.ondemand ? zRow('上次更新', '', val(h.last.ok || '暂无')) :
      zRow('最近 24 小时', gapNote(h.day.gaps), val(num(h.day.done) + ' / ' + num(h.day.planned) + ' 次', gapHot(h.day.gaps)))
      + zRow('昨夜 23:00 至 08:00', gapNote(h.night.gaps), val(num(h.night.done) + ' / ' + num(h.night.planned) + ' 次', gapHot(h.night.gaps)))
      + zRow('自动恢复', '被结束后重启 ' + h.back.sticky + '，闹钟唤醒 ' + h.back.watchdog + '，开机或更新 ' + h.back.boot, val((h.back.sticky + h.back.watchdog + h.back.boot) + ' 次'))
      + zRow('上次更新', h.last.fail[1] ? '上次失败 ' + h.last.fail[0] + '，' + h.last.fail[1] : '', val(h.last.ok || '暂无'))) + `</div></section>`;
  const [line, names] = setupLine(), hot = setupTodo().some(s => setupState(s)[1]);
  html += `<section class="zsec2"><div class="zgh">相关设置</div><div class="zcard">` + (h.ondemand ? zRow('改为常驻监控', '在后台更新额度并发送提醒', '', 'setup')
      : zRow('系统设置', names, val(line, hot), 'setup') + zRow('常驻通知', '', val(h.ondemand ? '没有' : '通知栏显示'))) + `</div></section>`;
  if (!h.ondemand) html += `<div class="zact"><button class="zbtn outline" type="button" data-act="recheck">重新检测</button><button class="zbtn outline" type="button" data-act="test">发送测试提醒</button></div>`;   /* the action bar stacks from its end: the test alert shows above */
  html += `<p class="zfoot">${tx(h.ondemand ? '按需模式没有后台运行记录' : '自 ' + h.since + ' 起记录，数据来自本机的运行日志')}</p>`;
  return html;
}
const CHECK = '<svg class="i sel" viewBox="0 0 24 24" aria-hidden="true">' + ICON.check + '</svg>';
/* ---------- add, rename or remove an account ---------- */
/* The app holds only the key. A name is the owner's to give, as the console asks for one when a key is made: one to
   twenty characters. What the key reveals is asked from the quota endpoint: the plan and its allowances, or that the
   key is no good. The key itself is shown the way the console shows one, four characters of each end. */
const DEMO_KEY = '5f2c8e91d4a7b3f0e6c1a9d8b2f4e7c3.aB3xY9kL2mQ5wR7t';
let accEdit = null, accOk = null, accCheck = 0, accTimer = 0;
function openAccount(id, trigger, quiet) {
  accEdit = id || null; accOk = null; accCheck++; clearTimeout(accTimer);
  const k = id ? KEYS.find(z => z.id === id) : null;
  put($('#shAccT'), k ? '账号' : '添加账号'); put($('#zpAccT'), k ? '账号' : '添加账号'); $('#accName').value = k ? k.name : '';
  $('#accKey').value = ''; $('#accKeyField').hidden = !!k; $('#accKeyInfo').hidden = !k; if (k) put($('#accMask'), k.key || '');
  put($('#accNote'), ''); $('#accNote').className = 'fnote'; put($('#accSave'), k ? '保存' : '添加'); $('#accRemove').hidden = !k;
  accRefresh(); openSheet(pgAccount(), trigger, quiet);
  if (!quiet) (k ? $('#accName') : $('#accKey')).focus({ preventScroll: true });
}
/* The button wakes once there is a name and, for a new account or a replaced key, a key that has checked out. */
function accRefresh() {
  const name = $('#accName').value.trim(), k = accEdit ? KEYS.find(z => z.id === accEdit) : null, ready = !!accOk;
  $('#accSave').disabled = !name.length || (k ? name === k.name && !ready : !ready);
  put($('#accNameNote'), !name.length && (k || ready) ? '未填写名称' : '');
}
/* The key of an existing account can be replaced: the masked row gives way to the field, empty, and the save button waits for a key that has checked out. */
$('#accKeyChange').addEventListener('click', () => { $('#accKeyField').hidden = false; $('#accKeyInfo').hidden = true; $('#accKey').value = ''; put($('#accNote'), ''); $('#accNote').className = 'fnote'; accRefresh(); $('#accKey').focus({ preventScroll: true }); });
/* Ask the quota endpoint what this key is. In the prototype the answer is the one chosen in the control bar. */
function accVerify(instant) {
  const v = $('#accKey').value.trim(), note = $('#accNote'), mine = ++accCheck;
  clearTimeout(accTimer); accOk = null;
  if (v.length < 20) { note.className = 'fnote'; put(note, ''); accRefresh(); return; }
  note.className = 'fnote'; put(note, '正在验证…');
  const answer = () => {
    if (mine !== accCheck) return;
    const found = PLANS[$('#addSel').value];
    if (found) { accOk = { plan: $('#addSel').value, mask: v.slice(0, 4) + '...' + v.slice(-4) }; put(note, found.name + '，5 小时 ' + num(found.w5) + ' 积分，每周 ' + num(found.wk) + ' 积分'); }
    else { note.className = 'fnote warn'; put(note, $('#addSel').value === 'noplan' ? '该账号没有 Coding Plan' : 'Key 无效'); }
    accRefresh();
  };
  if (instant) answer(); else accTimer = setTimeout(answer, 700);
}
$('#accName').addEventListener('input', accRefresh);
$('#accKey').addEventListener('input', () => accVerify());
$('#accPaste').addEventListener('click', () => { $('#accKey').value = DEMO_KEY; accVerify(); });   /* the clipboard on a phone */
$('#accSave').addEventListener('click', () => {
  const name = $('#accName').value.trim(), first = !accEdit && accOk && !KEYS.length;
  if (accEdit) {
    acc.names[accEdit] = name;
    KEYS = KEYS.map(k => k.id === accEdit ? (accOk ? Object.assign({}, k, { name, key: accOk.mask, plan: accOk.plan, data: accOk.plan.toLowerCase() }) : Object.assign({}, k, { name })) : k);
    toast(accOk ? 'Key 已更换' : '名称已保存');
  } else if (accOk) {
    /* a new account has no history of its own yet: it shows the history of the sample account on its plan */
    const k = { id: 'u' + (++acc.seq), plan: accOk.plan, name, key: accOk.mask, data: accOk.plan.toLowerCase() };
    acc.extra.push(k); KEYS = KEYS.concat([Object.assign({}, k)]); st.key = k.id; toast('已添加 ' + name);
  }
  showVariants(); renderAll(); renderKeyRows(now()); closeSheet(); syncUrl();   /* the list is redrawn first, so focus can return to the row that opened the sheet */
  /* ADR-0002: the battery exemption is a first-class step, so the first account is followed by the page that sets it up */
  if (first) { Object.keys(setup).forEach(id => { setup[id] = false; }); renderSetup(); openSheet(pgSetup(), $('#addAccount')); }
});
$('#accRemove').addEventListener('click', () => {
  const id = accEdit, k = KEYS.find(z => z.id === id);
  openConfirm({ t: '移除 ' + label(k) + '？', lines: ['不再监控该账号', '移除后无法恢复'], ok: '移除', danger: true, back: $('#accRemove'), act: () => {
    if (POOL.some(p => p.id === id)) acc.removed.add(id); else acc.extra = acc.extra.filter(z => z.id !== id);
    KEYS = KEYS.filter(z => z.id !== id);
    if (!KEYS.some(z => z.id === st.key)) st.key = KEYS[0] ? KEYS[0].id : null;
    if (KEYS.length < 2 && st.variant === 'C') st.variant = 'B';
    showVariants(); renderAll(); renderKeyRows(now()); pgAccount()._tr = $('#addAccount'); closeAlert(); closeSheet(); syncUrl(); toast('已移除 ' + label(k));
  } });
});
const switchAway = () => { const o = KEYS.find(k => k.id !== st.key && ['ok', 'idle'].includes(vm(k.id, now()).v.c)); if (o) { st.key = o.id; renderAll(); syncUrl(); } };
$('#b-switch').addEventListener('click', switchAway);
$('#z-switch').addEventListener('click', switchAway);
$('#z-refresh').addEventListener('click', refresh);
$$('.ztab').forEach(b => b.addEventListener('click', () => switchTab(b.dataset.tab)));
$('#z-notice-act').addEventListener('click', () => {
  const n = noticeFor(now()); if (!n || !n.act) return;
  if (n.open === 'settings') { openSheet(pgSettings(), $('#z-notice-act')); return; }
  if (n.open === 'health') { renderHealth(); openSheet(pgHealth(), $('#z-notice-act')); return; }
  KEYS.forEach(k => { live[k.id] = Object.assign({}, live[k.id], { fail: null }); }); fetchAt = now(); renderAll(); renderKeyRows(now()); toast('额度已更新');
});
$('#alCancel').addEventListener('click', closeAlert);
scrim.addEventListener('click', closeSheet);
scrim2.addEventListener('click', () => { if (!alUse.hidden) closeAlert(); else if (!menu.hidden) closeMenu(false); else if (!zMenu.hidden) closeZSelect(false); });
function useReset() {
  const t = now(), reset = resetsInfo(vm(st.key, t), t).list[pendingUse];
  if (!reset) { closeAlert(); return; }
  applyReset(st.key, reset, false);
}
/* One reset is spent. The request succeeds at once; the screen waits for the next fetch to agree before it shows any
   new number or time. A reset spent by the rule says so when it is done, and the page remembers it for ten minutes. */
function applyReset(kid, reset, automatic) {
  const p = plan(kid), wasRunning = !!SC[st.sc].agent, k = KEYS.find(z => z.id === kid);
  const o = live[kid] = Object.assign({}, live[kid]);
  o.resets = raw(kid).resets.filter(c => c !== reset); o.pending = reset.k; lastUseBtn = null;
  if (automatic) { if (openEl === shResets) buildResetList(now()); }   /* the list that is open loses the one just spent */
  else { closeAlert(); alUse.hidden = true; closeSheet(); }   /* a confirmed reset takes the confirmation away at once */
  renderAll();
  after(1500, () => {
    const t2 = now(), c = live[kid]; delete c.pending;
    if (reset.k === 'w') { c.sw = p.wk; c.rw = t2 + 7 * DAY; }
    /* After a reset the Five-Hour Window has no active timer: it opens with the next request, and only a fetch can report its reset time. */
    c.s = p.w5; c.r5 = wasRunning ? t2 + 5 * HOUR : null; fetchAt = t2;
    const what = reset.k === 'w' ? '每周额度' : '5 小时额度';
    if (automatic) { c.autoAt = t2; c.autoKind = reset.k; toast((KEYS.length > 1 ? belong(k) + ' ' : '') + what + '已自动重置'); }
    else toast(what + '已重置');
    renderAll();
  });
}
/* ---------- the rule itself ---------- */
/* On fresh data only, never while a reset is already under way or the owner is deciding on one. A reset that runs
   out within a minute is spent first, whatever the allowance: it is about not losing it, so it takes any reset that
   gives something back. Then an allowance that has a percent left spends a reset that would change its situation,
   each on its own window. It only runs while the clock does: a frozen screen never spends anything. */
function autoReset(t) {
  if (st.freeze || st.auto === 'off' || openEl || !alUse.hidden || !menu.hidden || !zMenu.hidden) return;
  KEYS.forEach(k => {
    const o = live[k.id] || {}; if (o.pending || (o.autoAt != null && t - o.autoAt < MIN)) return;
    const x = vm(k.id, t); if (x.stale || x.await5 || x.awaitw || x.idle) return;
    const room = c => c.k === 'w' ? x.sw < x.p.wk : !x.idle && x.s < Math.min(x.p.w5, x.sw);   /* a full or idle allowance would give a reset nothing to give */
    const any = resetsInfo(x, t).list.filter(room);
    if (st.auto !== 'low' && any.length && any[0].exp - t <= MIN) { applyReset(k.id, any[0], true); return; }
    const list = helpfulResets(x, t);
    if (st.auto === 'expiring') return;
    const low = (s, cap) => s / cap <= .01;
    if (low(x.sw, x.p.wk)) { const r = list.find(c => c.k === 'w'); if (r) { applyReset(k.id, r, true); return; } }
    if (low(x.s, x.p.w5)) { const r = list.find(c => c.k === 'h'); if (r) applyReset(k.id, r, true); }
  });
}
/* The confirming button does what the confirmation was opened for. */
$('#alOk').addEventListener('click', () => { const fn = alAction; alAction = null; if (fn) fn(); else closeAlert(); });
$$('.sw[role=switch]').forEach(el => { el.addEventListener('click', () => toggle(el)); el.addEventListener('keydown', e => { if (e.key === ' ' || e.key === 'Enter') { e.preventDefault(); toggle(el); } }); });
document.addEventListener('keydown', e => {
  if (e.key === 'Escape') { if (!pdrop.hidden) closeDrop(true); else if (!alUse.hidden) closeAlert(); else if (!menu.hidden) closeMenu(true); else if (!zMenu.hidden) closeZSelect(true); else if (openEl) closeSheet(); return; }
  if (e.target.closest('input,textarea,select,[contenteditable],.pbar') || openEl || !alUse.hidden || !menu.hidden) return;
  const i = 'ABC'.indexOf(st.variant);
  if (e.key === 'ArrowRight') setVariant('ABC'[(i + 1) % 3]);
  if (e.key === 'ArrowLeft') setVariant('ABC'[(i + 2) % 3]);
});
$('#vPrev').addEventListener('click', () => setVariant('ABC'[('ABC'.indexOf(st.variant) + 2) % 3]));
$('#vNext').addEventListener('click', () => setVariant('ABC'[('ABC'.indexOf(st.variant) + 1) % 3]));
$('#scSel').addEventListener('change', e => setScenario(e.target.value));
$('#acSel').addEventListener('change', e => setAccounts(+e.target.value));
$('#tsSel').addEventListener('change', e => { st.ts = +e.target.value; applyTextScale(); renderAll(); if (st.tab === 'stats') renderStats(); syncUrl(); });
$('#alSel').innerHTML = '<option value="">无</option>' + Object.keys(NOTIFS).map(id => `<option value="${id}">${NOTIFS[id].label}</option>`).join('');
$('#autoSel').innerHTML = AUTO.map(a => `<option value="${a[0]}">${a[1]}</option>`).join(''); $('#autoSel').value = st.auto;
$('#autoSel').addEventListener('change', e => { st.auto = e.target.value; renderAll(); if (settingsShown()) renderSettings(now()); syncUrl(); });

/* ---------- the control bar's menus ---------- */
/* Each choice of the bar is a button that opens a menu in the page. The select beside it stays for the deep links and the checks, but the browser's own list is not what the owner sees: a menu in the page opens where an embedded preview does not open a select, and its button names what is chosen. */
const pdrop = document.createElement('div'); pdrop.id = 'pdrop'; pdrop.setAttribute('role', 'menu'); pdrop.hidden = true; document.body.appendChild(pdrop);
let dropFor = null;
function syncPm(sel) { const b = $('.pm[data-for="' + sel.id + '"] b'); if (b) b.textContent = sel.selectedOptions[0] ? sel.selectedOptions[0].textContent : ''; }
function openDrop(btn, quiet) {
  const sel = document.getElementById(btn.dataset.for); if (!sel) return;
  dropFor = sel;
  pdrop.innerHTML = [...sel.options].map((o, i) => `<button type="button" role="menuitemradio" aria-checked="${o.selected}" data-i="${i}" tabindex="-1">${tx(o.textContent)}<span class="chk">${svg('check')}</span></button>`).join('');
  pdrop.hidden = false; btn.setAttribute('aria-expanded', 'true');
  const r = btn.getBoundingClientRect();   /* above its button: the bar sits at the foot of the window */
  pdrop.style.left = Math.max(8, Math.min(r.left, innerWidth - pdrop.offsetWidth - 8)) + 'px'; pdrop.style.top = ''; pdrop.style.bottom = Math.max(8, innerHeight - r.top + 6) + 'px';
  if (!quiet) ($('[aria-checked=true]', pdrop) || $('button', pdrop)).focus({ preventScroll: true });
}
function closeDrop(refocus) {
  if (pdrop.hidden) return; const b = $('.pm[aria-expanded=true]');
  pdrop.hidden = true; dropFor = null; if (b) b.setAttribute('aria-expanded', 'false');
  if (refocus && b) b.focus({ preventScroll: true });
}
$$('.pm').forEach(btn => btn.addEventListener('click', () => { if (pdrop.hidden) openDrop(btn); else closeDrop(true); }));
pdrop.addEventListener('click', e => {
  const o = e.target.closest('[data-i]'); if (!o || !dropFor) return;
  const sel = dropFor; sel.selectedIndex = +o.dataset.i; closeDrop(true); sel.dispatchEvent(new Event('change', { bubbles: true }));
});
pdrop.addEventListener('keydown', e => {
  const items = $$('button', pdrop), i = items.indexOf(document.activeElement); if (i < 0) return;
  let j = null;
  if (e.key === 'ArrowDown') j = (i + 1) % items.length; else if (e.key === 'ArrowUp') j = (i + items.length - 1) % items.length; else if (e.key === 'Home') j = 0; else if (e.key === 'End') j = items.length - 1;
  if (j === null) return; e.preventDefault(); items[j].focus();
});
document.addEventListener('click', e => { if (!pdrop.hidden && !e.target.closest('.pm, #pdrop')) closeDrop(false); });
const PM_SELECTS = ['scSel', 'acSel', 'alSel', 'addSel', 'autoSel', 'skinSel', 'tsSel'];
function syncPms() { PM_SELECTS.forEach(id => syncPm($('#' + id))); }
PM_SELECTS.forEach(id => { const s = $('#' + id); s.addEventListener('change', () => syncPm(s)); });
$('#autoReset').addEventListener('click', e => { renderAutoList(); openSheet(shAuto, e.currentTarget); });
$('#healthBtn').addEventListener('click', e => { renderHealth(); openSheet(shHealth, e.currentTarget); });
/* The monitoring mode of the segment in Settings, kept in step with the state everywhere. */
function setMode(m, quiet) {
  st.mode = m;
  $$('[role=radio]', $('#modeSeg')).forEach(b => { const on = b.dataset.mode === m; b.setAttribute('aria-checked', on); b.tabIndex = on ? 0 : -1; });
  if (quiet) return;
  if (settingsShown()) renderSettings(now());
  renderAll(); syncUrl();
}
/* The settings page is open, under whatever is above it: it is drawn again after a change made from there. */
const settingsShown = () => shSettings.classList.contains('open') || zpSettings.classList.contains('open');
/* The setup page sits above the page it was reached from. Its rows stand for the system's own screens: one tap is a
   return from one. Done keeps resident monitoring, or turns it on for an owner who was on demand; back is the page below. */
$('#onbList').addEventListener('click', e => { const r = e.target.closest('[data-step]'); if (!r) return; setup[r.dataset.step] = true; renderSetup(); if (settingsShown()) renderSettings(now()); });
$('#onbDone').addEventListener('click', () => { setMode('resident'); closeSheet(); });
/* Zero background activity instead: the monitoring mode of ADR-0002 for an owner who wants none. */
$('#onbLater').addEventListener('click', () => { setMode('ondemand'); closeSheet(); });
/* The self-check's own actions, and its settings rows, which open the setup page above it. */
$('#heaBody').addEventListener('click', e => {
  const b = e.target.closest('[data-act],[data-setup-open]'); if (!b) return;
  if (b.dataset.act === 'test') { showNotif('test'); return; }
  if (b.dataset.act === 'recheck') { renderHealth(); toast('已重新检测'); return; }
  renderSetup(); openSheet(shOnboard, b);
});
/* From Settings: the setup page above it. */
document.addEventListener('click', e => { if (e.target.closest('#setPerms [data-setup-open]') && openEl === shSettings) { renderSetup(); openSheet(shOnboard, e.target.closest('[data-setup-open]')); } });
$('#autoList').addEventListener('click', e => { const b = e.target.closest('[data-auto]'); if (b) pickAuto(b.dataset.auto); });
$('#autoList').addEventListener('keydown', e => {
  if (e.key !== 'ArrowDown' && e.key !== 'ArrowUp') return;
  const bs = $$('#autoList [data-auto]'), i = bs.indexOf(document.activeElement); if (i < 0) return;
  e.preventDefault(); const b = bs[(i + (e.key === 'ArrowDown' ? 1 : bs.length - 1)) % bs.length]; b.focus(); pickAuto(b.dataset.auto);
});
$('#alSel').addEventListener('change', e => { st.notif = e.target.value || null; if (NOTIFS[st.notif]) { setScenario(NOTIFS[st.notif].sc); showNotif(st.notif); } else hideNotifs(); });
$$('.pseg [role=radio]').forEach(b => b.tabIndex = b.getAttribute('aria-checked') === 'true' ? 0 : -1);
wireSeg($('.pseg'), b => { st.theme = b.dataset.th; applyTheme(); });
wireSeg($('#rangeSeg'), b => { st.range = b.dataset.range; renderStats(); });
wireSeg($('#modeSeg'), b => setMode(b.dataset.mode));
matchMedia('(prefers-color-scheme: dark)').addEventListener('change', applyTheme);
addEventListener('resize', fit);

/* ---------- updates: pull to refresh, or the keyboard and screen-reader equivalent ---------- */
function refresh() {
  const t = now(); fetchAt = t; KEYS.forEach(k => { live[k.id] = Object.assign({}, live[k.id], { fail: null }); });
  renderAll(); renderKeyRows(t);
}
let pull = null;
const scroller = $('#watchScroll'), ptr = $('#ptr');
scroller.addEventListener('pointerdown', e => { pull = scroller.scrollTop > 0 ? null : { y: e.clientY }; });
const hidePtr = () => { ptr.style.opacity = 0; setTimeout(() => { ptr.classList.remove('live', 'settle'); ptr.style.translate = ''; }, 200); };   /* out of sight, and its spinner stops */
scroller.addEventListener('pointermove', e => {
  if (!pull) return; const dy = e.clientY - pull.y;
  if (dy <= 0 || scroller.scrollTop > 0) { if (ptr.classList.contains('live')) hidePtr(); return; }
  ptr.classList.add('live'); ptr.dataset.d = dy; ptr.style.opacity = Math.min(1, dy / 70); ptr.style.translate = '0 ' + (dy * 1.6 / (1 + 1.6 * Math.abs(dy) / 320) - 40).toFixed(1) + 'px';
});
scroller.addEventListener('pointerup', () => {
  if (!pull) return; const go = +ptr.dataset.d > 70; pull = null; ptr.dataset.d = 0;
  if (!go) { if (ptr.classList.contains('live')) hidePtr(); return; }
  ptr.classList.add('settle'); ptr.style.opacity = 1; ptr.style.translate = '0 -6px';
  setTimeout(() => { refresh(); hidePtr(); }, 700);
});
$('#btnRefresh').addEventListener('click', refresh);

/* ---------- clock ---------- */
let lastTick = -1;
/* A reset instant that has just passed is confirmed by one fetch: the window is full again, and its timer starts
   with the next request if a request loop is still running, otherwise it waits idle for one. */
function confirmResets(t) {
  KEYS.forEach(k => {
    const x = vm(k.id, t), o = live[k.id];
    if (!(x.await5 || x.awaitw) || st.freeze || (o && o.confirmed)) return;
    const c = live[k.id] = Object.assign({}, o, { confirmed: true });
    after(1500, () => { const t2 = now(), p = plan(k.id); delete c.confirmed; c.s = p.w5; if (x.awaitw) { c.sw = p.wk; c.rw = t2 + 7 * DAY; } c.r5 = SC[st.sc].agent ? t2 + 5 * HOUR : null; fetchAt = t2; renderAll(); });
  });
}
function tick() {
  const t = now(); $('#sbTime').textContent = hm(t);
  const sec = Math.floor(t / SEC);
  if (sec === lastTick) return; lastTick = sec;
  syncClock(t); confirmResets(t); autoReset(t);
  renderFresh(t);
  if (openEl === shSettings) renderSettings(t);
  if (openEl === shResets) { const list = resetsInfo(vm(st.key, t), t).list; $$('#resetList .rwrap', $('#resetList')).forEach((w, i) => { const c = list[i]; if (c) put($('.rs:last-child', w), md(c.exp) + ' 过期'); }); $$('#resetList .exp', $('#resetList')).forEach((el, i) => { const c = list[i]; if (c) put(el, md(c.exp) + '过期'); }); }
  if (st.tab !== 'watch' || openEl || !menu.hidden || !alUse.hidden) return;
  const urgent = KEYS.some(k => resetsInfo(vm(k.id, t), t).urgent);
  if (urgent || sec % 60 === 0 || !tick.done) { tick.done = true; renderAll(); }
}
setInterval(tick, 250);

/* ---------- the pages of the second design, built from what ZCode mounts ---------- */
/* Which page belongs to the design on screen: the first design keeps its own, the second has these. */
const zpSettings = $('#zpSettings'), zpHealth = $('#zpHealth'), zpSetup = $('#zpSetup'), zpAccount = $('#zpAccount'), zMenu = $('#zMenu');
const pgSettings = () => isZ() ? zpSettings : shSettings, pgHealth = () => isZ() ? zpHealth : shHealth, pgSetup = () => isZ() ? zpSetup : shOnboard, pgAccount = () => isZ() ? zpAccount : shAcc;
/* A page that shows a fact changed on the page above it is drawn again when that page closes. */
function redrawUnder(closed) {
  if (openEl === pgHealth() && (closed === pgSetup() || closed === zpAccount)) renderHealth();
  else if (openEl === pgSettings() && (closed === pgHealth() || closed === pgSetup() || closed === zpAccount)) renderSettings(now());
}
/* A settings row (7.4): its text takes the line, label in medium weight with its description under it; the control sits at the right
   end of that line, or drops under the text, at the right, when it is a select or a segmented control. A row that leads to a page is
   a button with the fact it leads to at its right. */
const zCell = c => !c ? '' : `<span class="zsc${typeof c === 'object' && c.wrap ? ' wrap' : ''}">${typeof c === 'string' ? c : c.html}</span>`;
let zRowSeq = 0;
/* a row: the label, its description under it, the control at the right. A select's button is named by the label of its row and
   then its own value: its text alone is only the value, and says nothing of what is chosen */
const zRow = (label, desc, control, go) => {
  const html = control && typeof control === 'object' ? control.html : control, named = typeof html === 'string' && html.startsWith('<button class="zsel"');
  const id = named ? 'zsl' + (++zRowSeq) : '';
  const ctl = named ? html.replace('<button ', `<button aria-labelledby="${id} ${id}v" `).replace('<span>', `<span id="${id}v">`) : control;
  const body = `<span class="zst"><span class="zsl"${named ? ` id="${id}"` : ''}>${tx(label)}</span>${desc ? `<span class="zsd">${tx(desc)}</span>` : ''}</span>` + zCell(named && typeof control === 'object' ? Object.assign({}, control, { html: ctl }) : ctl);
  return go ? `<button class="zsr" type="button" data-zgo="${go}">${body}${CHEV}</button>` : `<div class="zsr">${body}</div>`;
};   /* a row that leads elsewhere ends in a chevron */
const zVal = (s, warn) => `<span class="zsv${warn ? ' warn' : ''}">${tx(s)}</span>`;
const verdictWord = vd => ({ off: '未开启', notif: '无法发送提醒', set: '待设置', res: '受限', night: '昨夜有中断', ok: '正常' })[vd.k];
/* Settings as ZCode has it on a narrow screen (3.6): a strip of its sections; each is a page with its name for a heading. */
const ZSEC = [['alerts', '提醒', 'bell'], ['resets', '重置额度', 'reset'], ['background', '后台运行', 'gauge'], ['accounts', '账号', 'key']];
st.zsec = 'alerts';
st.zsw = { alerts: true, perPoint: false, monNotif: true };   /* the switches of the second design's Settings */
/* ---------- Settings › 重置额度: the algorithm applied to the current scene ---------- */
/* Not a preview with a list of situations (owner, 2026-12-01: 难道不是适配当前情况的吗): the section reads the live
   state, as the monitor page does. The allowances as they are now in brief, the chart of the hours ahead under the
   ways that come first, the sentence of the monitor page. The derivation stays in the algorithm. */
function planCard(x, t) {
  const just = autoJust(t);
  if (x.v.c === 'stale') return `<div class="znotice">${tx('数据过期时不显示额度规划')}</div>`;
  if (x.v.c === 'wait' || just) return `<div class="znotice">${tx(x.v.c === 'wait' ? x.v.t : '刚自动重置，确认前不显示额度规划')}</div>`;
  const k0 = x.cause === 'wk' || x.capped ? 'w' : 'h';
  const a = resetAdvice(x, t, k0) || resetAdvice(x, t, k0 === 'w' ? 'h' : 'w');
  if (!a) return '';   /* no reset of the kind in hand: nothing for the algorithm to apply */
  const k = a.reset.k, end = t + (k === 'w' ? x.tw - t : 24 * HOUR);
  /* the way that comes first and the next way it is judged against, drawn; nothing else of the derivation */
  const other = [a.best.used && a.best.usedAt <= t ? a.plans.find(p => p !== a.best) : a.nowP, ...a.plans].filter(p => p && p !== a.best)[0];
  const two = [a.best, other].filter(Boolean);
  const brief = (n, s, cap, rst, idl) => zRow(n, '', zVal(idl ? '未开始计时' : pctText(s, cap) + '，' + when(rst, t) + ' 重置'));
  return '<div class="zcard" id="z-planbox">' + brief('5 小时额度', x.s, x.p.w5, x.t5, x.idle)
    + brief('本周额度', x.sw, x.p.wk, x.tw, false)
    + `<div class="zplan-body"><div class="zcur">${planChart(two, a, x, t, end, k)}</div>`
    + `<div class="zlegend">${two.map((p, i) => `<span class="zkey">${zDot(i ? 'var(--chart-2)' : 'var(--chart-1)')}${tx(planTitle(p, a.reset, t))}${p === a.best ? '<span class="zpill">推荐</span>' : ''}</span>`).join('')}</div>`
    + `<p class="znote">${tx(adviceLine(a, x, t))}</p></div></div>`;
}
/* the chart of the plans: what is left of the allowance at each moment ahead under the first two ways, so that a flat line at
   zero is the time spent waiting. Restored 2026-12-02 after the owner: 什么鬼，你怎么把最重要最方便理解的曲线图删掉了 */
function planChart(shown, a, x, t, end, k) {
  const fs = 12 * st.ts, W = 336, x0 = 10 + 2.7 * fs, x1 = W - 6, y0 = fs + 4, plot = 100 + 20 * (st.ts - 1), y1 = y0 + plot, ax = y1 + fs + 2, H = ax + 8, f1 = v => v.toFixed(1);
  const n = shown[0].line.length, step = Math.max(1, Math.ceil(n / 240)), X = i => x0 + (x1 - x0) * i / (n - 1), Y = v => y1 - plot * Math.min(1, Math.max(0, v));
  const path = p => { let d = ''; for (let i = 0; i < n; i += step) d += (d ? 'L' : 'M') + f1(X(i)) + ' ' + f1(Y(p.line[Math.min(i, n - 1)])); return d + 'L' + f1(x1) + ' ' + f1(Y(p.line[n - 1])); };
  const ticks = []; if (k === 'w') { for (let tt = (Math.floor((t + TZ) / DAY) + 1) * DAY - TZ; tt < end; tt += DAY) ticks.push(tt); } else for (let h = 6; h < 24; h += 6) ticks.push(t + h * HOUR);
  const endLabel = k === 'w' ? when(end, t) : hm(end);
  const fits = tt => { const x = X((tt - t) / (end - t) * (n - 1)), w = twidth(k === 'w' ? WD[bj(tt).getUTCDay()].slice(1) : hm(tt), fs); return x - w / 2 > x0 + twidth(hm(t), fs) + 8 && x + w / 2 < x1 - twidth(endLabel, fs) - 8; };
  return `<svg viewBox="0 0 ${W} ${H}" font-size="${fs}" role="img" aria-label="${esc((shown.length > 1 ? '两种用法下的剩余额度' : '当前用法下的剩余额度') + '，' + shown.map(p => planTitle(p, a.reset, t)).join('和'))}">`
    + [1, .5].map(f => `<line class="grid" x1="${f1(x0)}" x2="${f1(x1)}" y1="${f1(Y(f))}" y2="${f1(Y(f))}"/>`).join('')
    + `<line class="grid" x1="${f1(x0)}" x2="${f1(x1)}" y1="${f1(y1)}" y2="${f1(y1)}"/><text x="${f1(x0 - 6)}" y="${f1(Y(1) + 4)}" text-anchor="end">100%</text><text x="${f1(x0 - 6)}" y="${f1(Y(.5) + 4)}" text-anchor="end">50%</text><text x="${f1(x0 - 6)}" y="${f1(y1 + 4)}" text-anchor="end">0</text>`
    + `<text x="${f1(x0)}" y="${f1(ax)}">${hm(t)}</text>` + ticks.filter(tt => end - tt > 3 * HOUR && fits(tt)).map(tt => `<text x="${f1(X((tt - t) / (end - t) * (n - 1)))}" y="${f1(ax)}" text-anchor="middle">${k === 'w' ? WD[bj(tt).getUTCDay()].slice(1) : hm(tt)}</text>`).join('')
    + `<text x="${f1(x1)}" y="${f1(ax)}" text-anchor="end">${endLabel}</text>`
    + shown.map((p, i) => `<path class="line${i ? ' alt' : ''}" d="${path(p)}"/>`).join('') + `</svg>`;
}
/* the section under the rule card: the plan when the algorithm has one to show */
function planSection(t) {
  const card = planCard(vm(st.key, t), t);
  if (!card) return '';
  return `<section class="zsec2"><div class="zgh">额度规划</div>${card}</section>`;
}
st.zsel = { low: 0, out: 0, reset: 0, rcard: 0, peak: 0 };
st.zsel = { low: 0, out: 0, reset: 0, rcard: 0, peak: 0, preview: 0 };     /* which option of each select is chosen */
/* What each select offers. The first option is what the first design shows; the rest are the other sensible choices. A value is short: the trigger names the time, the row above it already names the event. */
const ZSEL = {
  low:   { options: ['30% 和 15%', '20% 和 10%', '仅 15%'], get: () => st.zsel.low, pick: i => { st.zsel.low = i; } },
  out:   { options: ['提前 30 分钟', '提前 15 分钟', '提前 1 小时'], get: () => st.zsel.out, pick: i => { st.zsel.out = i; } },
  reset: { options: ['提前 30 分钟', '提前 15 分钟', '提前 1 小时'], get: () => st.zsel.reset, pick: i => { st.zsel.reset = i; } },
  rcard: { options: ['获得时和提前 1 小时', '仅提前 15 分钟', '关闭'], get: () => st.zsel.rcard, pick: i => { st.zsel.rcard = i; } },
  peak:  { options: ['提前 10 分钟', '提前 30 分钟', '关闭'], get: () => st.zsel.peak, pick: i => { st.zsel.peak = i; } },
  auto:  { options: AUTO.map(a => a[1]), get: () => Math.max(0, AUTO.findIndex(a => a[0] === st.auto)), pick: i => { st.auto = AUTO[i][0]; $('#autoSel').value = st.auto; renderAll(); syncUrl(); } },
};
function renderZSettings(t) {
  const m = mode(), vd = verdict(), secs = ZSEC.filter(s => s[0] !== 'alerts' || m !== 'ondemand');   /* on demand there are no alerts to set */
  if (!secs.some(s => s[0] === st.zsec)) st.zsec = secs[0][0];
  const sw = (id, on, name) => `<span class="zsw${on ? ' on' : ''}" role="switch" aria-checked="${on}" aria-label="${esc(name)}" tabindex="0" data-sw="${id}"></span>`;
  const sel = id => { const s = ZSEL[id]; return `<button class="zsel" type="button" aria-haspopup="menu" data-sel="${id}"><span>${tx(s.options[s.get()])}</span>${svg('chevd')}</button>`; };
  const seg = `<span class="zseg" role="radiogroup" aria-label="监控模式"><button type="button" role="radio" aria-checked="${m === 'resident'}" data-mode="resident" tabindex="${m === 'resident' ? 0 : -1}">常驻</button><button type="button" role="radio" aria-checked="${m === 'ondemand'}" data-mode="ondemand" tabindex="${m === 'ondemand' ? 0 : -1}">按需</button></span>`;
  let html = `<div class="zstrip" role="tablist" aria-label="设置的分区">${secs.map(s => `<button type="button" role="tab" data-sec="${s[0]}" aria-selected="${s[0] === st.zsec}" tabindex="${s[0] === st.zsec ? 0 : -1}">${svg(s[2])}${tx(s[1])}</button>`).join('')}</div>`;
  html += `<h2 class="zh2">${tx(secs.find(s => s[0] === st.zsec)[1])}</h2>`;
  if (st.zsec === 'alerts') html += `<section class="zsec2"><div class="zcard">`
      + zRow('发送提醒', '', sw('alerts', st.zsw.alerts, '发送提醒'))
      + zRow('余量提醒', '', { html: sel('low') })
      + zRow('额度用完提醒', '', { html: sel('out') })
      + zRow('每降 1% 提醒', '仅在余量低于 15% 时', sw('perPoint', st.zsw.perPoint, '每降 1% 提醒'))
      + zRow('额度重置提醒', '', { html: sel('reset') })
      + zRow('重置额度过期提醒', '', { html: sel('rcard') })
      + zRow('高峰时段提醒', '', { html: sel('peak') })
      + zRow('暂停提醒', '', '<button class="zbtn sm outline" type="button" data-zpause>暂停 1 小时</button>')
    + `</div></section>`;
  if (st.zsec === 'resets') html += `<section class="zsec2"><div class="zcard">` + zRow('自动重置额度', AUTO.find(a => a[0] === st.auto)[3], { html: sel('auto') }) + `</div></section>` + planSection(t);
  if (st.zsec === 'background') {
    html += `<p class="zintro">后台监控状态</p><section class="zsec2"><div class="zcard">`
      + zRow('监控模式', m === 'resident' ? '持续监控并提前发送提醒' : '仅在打开应用时更新额度，不发送提醒', { html: seg })
      + zRow('后台运行自检', vd.v[1], zVal(verdictWord(vd), vd.k !== 'off' && vd.k !== 'ok'), 'health')
      + zRow('更新间隔', '', zVal(m === 'ondemand' ? '打开应用时' : restricted() ? '后台 15 分钟' : Math.round(pollMs(t) / SEC) + ' 秒'));
    if (m !== 'ondemand') html += zRow('时钟', '', zVal('已按服务器校时')) + zRow('监控通知', '通知栏显示额度监控运行中', sw('monNotif', st.zsw.monNotif, '监控通知'));
    html += `</div></section>`;
    if (m !== 'ondemand') { const todo = setupTodo(), [line, names] = setupLine(); html += `<section class="zsec2"><div class="zcard">` + zRow('系统设置', names, zVal(line, todo.some(s => setupState(s)[1])), 'setup') + `</div></section>`; }
  }
  if (st.zsec === 'accounts') html += `<section class="zsec2">` + (KEYS.length ? `<div class="zcard">${KEYS.map(k => zRow(label(k), k.key || '', `<span class="zpill">${tx(k.plan)}</span>`, 'account:' + k.id)).join('')}</div>` : '<div class="znotice">暂无账号</div>')
    + `<div class="zact"><button class="zbtn outline" type="button" data-zadd>添加账号</button></div></section>`;
  $('#zsetBody').innerHTML = html;
}
/* The setup step as a page of settings rows: each setting with its reason, and at its right either what the system
   reports or the way there. One tap on a row stands for the return from the screen of the system. */
function renderZSetup() {
  $('#zonbBody').innerHTML = `<section class="zsec2"><div class="zgh">后台提醒所需的系统设置</div><div class="zcard">` + SETUP.map(s => { const ok = setup[s[0]]; return zRow(s[1], s[2], ok ? `<span class="zsv ok">${svg('check')}${tx(setupState(s)[0])}</span>` : `<button class="zbtn sm outline" type="button" data-step="${s[0]}">${tx(s[3])}</button>`); }).join('') + `</div></section>`
    + `<div class="znotice">常驻通知在通知栏显示额度监控运行中。关闭不影响监控和提醒</div>`
    + `<div class="zact"><button class="zbtn ghost" type="button" data-later>${mode() === 'ondemand' ? '保持按需模式' : '改为按需模式'}</button><button class="zbtn block" type="button" data-done>完成</button></div>`
    + `<p class="zfoot proto">原型中点击任一行视为从系统设置返回</p>`;
}
/* The account form is one set of fields in the page of whichever design is on screen. */
function placeAccountForm() {
  const home = isZ() ? $('#zaccBody') : $('.sheet-body', shAcc);
  ['.formcard', '.keynote', '#accNote', '.actbar'].forEach(sel => { const n = $(sel); if (n && n.parentElement !== home) home.appendChild(n); });
}
/* A select (2.4): its trigger is a hairline with the value and a chevron; what opens under it is a dropdown of radio
   items (2.10), the chosen one marked with a tick at its right. */
let zPick = null, zPickSel = null;
function openZSelect(trigger, quiet) {
  const s = ZSEL[trigger.dataset.sel]; if (!s) return;
  zPick = s.pick; zPickSel = trigger.dataset.sel;
  zMenu.innerHTML = s.options.map((o, i) => `<button class="mi" type="button" role="menuitemradio" aria-checked="${i === s.get()}" data-pick="${i}" tabindex="${i === s.get() ? 0 : -1}"><span class="chk">${svg('check')}</span>${tx(o)}</button>`).join('');
  const r = trigger.getBoundingClientRect(), sc = $('#screen').getBoundingClientRect(), k = sc.width / 400;
  show(zMenu);
  zMenu.style.left = Math.max(8, Math.min((r.left - sc.left) / k, 400 - zMenu.offsetWidth - 8)) + 'px';
  zMenu.style.top = ((r.bottom - sc.top) / k + 2) + 'px';
  scrim2.classList.add('on'); syncScrim2(); if (openEl) openEl.inert = true;
  if (!quiet) ($('.mi[aria-checked=true]', zMenu) || $('.mi', zMenu)).focus({ preventScroll: true });
}
function closeZSelect(refocus) {
  if (zMenu.hidden) return; const sel = zPickSel;
  hide(zMenu); if (menu.hidden && alUse.hidden) scrim2.classList.remove('on'); syncScrim2(); if (openEl) openEl.inert = false;
  if (refocus && sel) { const b = $('[data-sel="' + sel + '"]'); if (b) b.focus({ preventScroll: true }); }
}
function pickZ(i) {
  const fn = zPick, sel = zPickSel; closeZSelect(false);
  if (fn) fn(+i); if (settingsShown()) renderSettings(now());
  if (sel) { const b = $('[data-sel="' + sel + '"]'); if (b) b.focus({ preventScroll: true }); }
}
/* Everything on these pages is drawn again after a change, so their controls answer through one delegate. */
document.addEventListener('click', e => {
  if (!isZ()) return;
  const t = e.target;
  const strip = t.closest('.zstrip [data-sec]'); if (strip) { st.zsec = strip.dataset.sec; renderSettings(now()); return; }
  const sel = t.closest('[data-sel]'); if (sel) { openZSelect(sel); return; }
  const mi = t.closest('#zMenu [data-pick]'); if (mi) { pickZ(mi.dataset.pick); return; }
  const sw = t.closest('[data-sw]'); if (sw) { toggleZ(sw); return; }
  const md = t.closest('.zseg [data-mode]'); if (md) { setMode(md.dataset.mode); return; }
  const go = t.closest('[data-zgo]'); if (go) { zGo(go.dataset.zgo, go); return; }
  const step = t.closest('#zonbBody [data-step]'); if (step) { setup[step.dataset.step] = true; renderSetup(); return; }
  if (t.closest('#zonbBody [data-done]')) { setMode('resident'); closeSheet(); return; }
  if (t.closest('#zonbBody [data-later]')) { setMode('ondemand'); closeSheet(); return; }
  const act = t.closest('#zheaBody [data-act]'); if (act) { if (act.dataset.act === 'test') showNotif('test'); else { renderHealth(); toast('已重新检测'); } return; }
  if (t.closest('[data-zadd]')) { openAccount(null, t.closest('[data-zadd]')); return; }
  /* the statistics page: its part, its range, its measure, its grouping, a series turned off, a bar or a day chosen, what it
     records, the range of its ledger; a window or a cycle opens its page. The page is drawn again, so the control takes focus back */
  const zt = t.closest('#zstaBody [data-ztab]'); if (zt) { st.ztab = zt.dataset.ztab; renderZStats('[data-ztab="' + st.ztab + '"]'); return; }
  const zr = t.closest('#zstaBody [data-zrange]'); if (zr) { st.zrange = zr.dataset.zrange; st.zstep = 0; st.zb = null; renderZStats('[data-zrange="' + st.zrange + '"]'); return; }
  const zsp = t.closest('#zstaBody [data-zstep]'); if (zsp) { st.zstep = Math.max(0, st.zstep + +zsp.dataset.zstep); st.zb = null; renderZStats('[data-zstep="' + zsp.dataset.zstep + '"]'); return; }
  const zm = t.closest('#zstaBody [data-zm]'); if (zm) { st.zm = zm.dataset.zm; renderZStats('[data-zm="' + st.zm + '"]'); return; }
  const zb = t.closest('#zstaBody [data-zby]'); if (zb) { st.zby = zb.dataset.zby; st.zoff.clear(); renderZStats('[data-zby="' + st.zby + '"]'); return; }
  const zs = t.closest('#zstaBody [data-zs]'); if (zs) { const key = st.zby + zs.dataset.zs; st.zoff.has(key) ? st.zoff.delete(key) : st.zoff.add(key); renderZStats('[data-zs="' + zs.dataset.zs + '"]'); return; }
  const zbar = t.closest('#zstaBody [data-b]'); if (zbar) { st.zb = +zbar.dataset.b; renderZStats('[data-b="' + st.zb + '"]'); return; }
  const zh = t.closest('#zstaBody [data-zh]'); if (zh) { st.zh = st.zh === +zh.dataset.zh ? null : +zh.dataset.zh; renderZStats('[data-zh="' + zh.dataset.zh + '"]'); return; }
  const zhst = t.closest('#zstaBody [data-zhist]'); if (zhst) { st.zhist = zhst.dataset.zhist; renderZStats('[data-zhist="' + st.zhist + '"]'); return; }
  const zws = t.closest('#zstaBody [data-zwaste]'); if (zws) { st.zwaste = zws.dataset.zwaste; renderZStats('[data-zwaste="' + st.zwaste + '"]'); return; }
  const zw = t.closest('[data-zwin]'); if (zw) { openZRec('w', +zw.dataset.zwin, zw); return; }
  const zc = t.closest('[data-zcyc]'); if (zc) { openZRec('c', +zc.dataset.zcyc, zc); return; }
  if (t.closest('#z-today')) { openZStats($('#z-today'), 'today'); return; }
  if (t.closest('[data-zauto]')) { st.auto = 'low'; $('#autoSel').value = 'low'; renderAll(); syncUrl(); toast('自动重置已开启，额度剩 1% 时使用'); return; }   /* the way to use the reset later, adopted */
  if (t.closest('[data-zpause]')) { toast('提醒已暂停 1 小时'); return; }
});
function zGo(where, trigger) {
  if (where === 'health') { renderHealth(); openSheet(zpHealth, trigger); return; }
  if (where === 'setup') { renderSetup(); openSheet(zpSetup, trigger); return; }
  if (where.startsWith('account:')) openAccount(where.slice(8), trigger);
}
function toggleZ(el) { const on = el.getAttribute('aria-checked') !== 'true', id = el.dataset.sw; el.setAttribute('aria-checked', on); el.classList.toggle('on', on); if (id in st.zsw) st.zsw[id] = on; }
/* In the select's dropdown the arrows move, Escape closes it (the page's own key handler does that) and Tab leaves it. */
document.addEventListener('keydown', e => {
  if (!isZ() || !e.target.closest || !e.target.closest('#zMenu, [data-sw]')) return;
  const sw = e.target.closest('[data-sw]');
  if (sw && (e.key === ' ' || e.key === 'Enter')) { e.preventDefault(); toggleZ(sw); return; }
  if (e.key === 'Escape') return;
  if (e.key === 'Tab') { closeZSelect(false); return; }
  const items = $$('.mi', zMenu), i = items.indexOf(document.activeElement);
  if (e.key === 'ArrowDown' || e.key === 'ArrowUp' || e.key === 'Home' || e.key === 'End') {
    e.preventDefault(); e.stopPropagation(); const n = items.length, j = e.key === 'Home' ? 0 : e.key === 'End' ? n - 1 : (i + (e.key === 'ArrowDown' ? 1 : n - 1)) % n;
    items.forEach((it, k) => { it.tabIndex = k === j ? 0 : -1; }); items[j].focus();
  }
});
$('#zLead').addEventListener('click', e => { e.stopPropagation(); menu.classList.contains('open') ? closeMenu(true) : openMenu($('#titleBtn')); });
$('#zBack').addEventListener('click', () => switchTab('watch'));
placeAccountForm();

/* ---------- statistics of the ZCode design: one page in two parts ---------- */
/* 用量 says what was spent, in tokens, credits and calls, over today, the last 7 or the last 30 days, by model, by the kind of
   token and by the hour of the day; 记录 keeps every Five-Hour Window and every Weekly Cycle, each one a page with its curve.
   It is ZCode's own Usage page as a narrow screen has it (7.1.2): the range beside the heading of the trend, tiles of one figure
   over its name and its change, a panel with two segmented controls, a legend that turns a series off and stacked bars, tiles
   again and a heatmap. The tooltip of the desktop is a readout under the chart, for the bar last touched. */
const zpStats = $('#zpStats'), zpRec = $('#zpRec');
const compact = n => { n = Math.round(n); return n >= 1e8 ? (n / 1e8).toFixed(2).replace(/\.?0+$/, '') + ' 亿' : n >= 1e6 ? Math.round(n / 1e4) + ' 万' : n >= 1e4 ? (n / 1e4).toFixed(1).replace(/\.0$/, '') + ' 万' : num(n); };   /* ZCode's compact units in Chinese: 万 and 亿 */
const RANGES = [['today', '今天'], ['7d', '近 7 天'], ['30d', '近 30 天']];
const KINDS = [['model', '模型'], ['type', '类型']];
const MEASURES = [['credits', '积分'], ['tokens', 'Token']];
const SERIES = { model: MODELS.map(m => m.name), type: ['输入', '缓存命中', '输出'] };
const SCOLOR = { model: ['var(--chart-1)', 'var(--chart-2)', 'var(--chart-3)'], type: ['var(--chart-1)', 'var(--chart-3)', 'var(--chart-5)'] };
const svals = (c, by, m) => by === 'model' ? c.models.map(x => m === 'credits' ? x.credits : x.tokens) : m === 'credits' ? [c.cIn, c.cCached, c.cOut] : [c.tin, c.tcached, c.tout];
const sumOf = (cells, k) => cells.reduce((a, c) => a + (c[k] || 0), 0);
const dayLabel = t => { const dd = dayNum(t) - dayNum(T0); return dd === 0 ? '今天' : dd === -1 ? '昨天' : WD[bj(t).getUTCDay()]; };
const zSeg = (label, attr, options, cur) => `<span class="zseg" role="radiogroup" aria-label="${esc(label)}">${options.map(([v, n]) => `<button type="button" role="radio" aria-checked="${v === cur}" data-${attr}="${v}" tabindex="${v === cur ? 0 : -1}">${tx(n)}</button>`).join('')}</span>`;
const zDot = c => `<i class="zdot" style="--c:${c}"></i>`;
const signed = v => v > 0 ? '+' + v : v < 0 ? '\u2212' + Math.abs(v) : '0';
const zFig = (v, name, sub, tone) => `<div class="zkpi"><div class="zkpi-v">${tx(v)}</div><div class="zkpi-l">${tx(name)}</div>${sub ? `<div class="zkpi-s${tone ? ' ' + tone : ''}">${tx(sub)}</div>` : ''}</div>`;
const CK = ['credits', 'calls', 'tokens', 'tin', 'tcached', 'tout', 'cIn', 'cCached', 'cOut', 'peakCredits'];
/* One bucket of the charts. A day carries all its figures, and so does an hour of today. f scales an account on another plan
   onto the sample's history; the hours of a day stay as they are and are scaled where they are summed. */
const cellOf = (src, f, label, axis) => { const c = { t: src.t, d: src.d, hours: src.hours, h: src.h, label, axis }; CK.forEach(k => { c[k] = (src[k] || 0) * f; }); c.models = src.models.map(m => ({ credits: m.credits * f, tokens: m.tokens * f, calls: m.calls * f })); return c; };
/* the buckets of a range, and those of the time before it, for the change under each figure */
function cellsOf(r, f) {
  const n0 = r === '7d' ? 7 : 30, back = Math.min(st.zstep, Math.floor(60 / n0) - 1), end = 60 - n0 * back;   /* a week or a month steps back by its own length */
  if (r === 'today') {
    const n = Math.floor(NOWH) + 1, y = USAGE.days[58], g = y.hours.slice(0, n).reduce((a, b) => a + b, 0) / (y.credits || 1);
    return { cells: USAGE.hoursT.slice(0, n).map((h, i) => cellOf(h, f, pad(i) + ':00', pad(i))), prev: [cellOf(USAGE.part(y, g), f)], partial: [n - 1] };
  }
  const n = n0, day = d => cellOf(d, f, dayLabel(d.t), d.d === 59 ? '今天' : r === '7d' ? dayLabel(d.t) : String(bj(d.t).getUTCDate()));
  return { cells: USAGE.days.slice(end - n, end).map(day), prev: USAGE.days.slice(Math.max(0, end - 2 * n), end - n).map(d => cellOf(d, f)), partial: end === 60 ? [n - 1] : [], back };
}
/* The labels of a chart's axis thin out as its text grows, so that two never meet: every third hour today, all seven days of a
   week, every fifth day of a month, each at a wider step at 150 % and at 200 % */
function thin(r, n) {
  const k = st.ts >= 2 ? 3 : st.ts >= 1.5 ? 2 : 1, every = r === 'today' ? 3 * k : r === '7d' ? k : 5 * k;
  const room = r === '7d' && k === 1 ? 0 : 2 * k;   /* a label next to the last one gives way to it */
  return i => i === n - 1 || (i % every === 0 && n - 1 - i >= room);
}
/* ZCode's bar chart (CodingPlanUsageBarChart): dashed rules, no vertical axis, the top the largest value, stacked segments with
   the top one rounded; the labels thinned so that they never meet. Each bar is a button that chooses what the readout says. */
function zBars(cells, totals, o) {
  const max = Math.max(...totals, 1), n = cells.length, sel = o.sel == null ? -1 : o.sel, show = o.axis || (() => true);
  const bars = cells.map((c, i) => { const v = o.values ? o.values(c) : [totals[i]], top = v.reduce((x, y, j) => y > 0 ? j : x, -1);
    const label = esc(c.label + '，' + num(totals[i]) + ' ' + o.unit);
    if (o.plain) return `<div class="zb${o.partial && o.partial.includes(i) ? ' part' : ''}" role="img" aria-label="${label}"><span class="zcol">${v.map((x, j) => x > 0 ? `<i style="--c:${o.colors ? o.colors[j] : 'var(--chart-1)'};height:${(x / max * 100).toFixed(2)}%"></i>` : '').join('')}</span></div>`;
    return `<button type="button" class="zb${o.partial && o.partial.includes(i) ? ' part' : ''}${i === sel ? ' on' : ''}" data-b="${i}" aria-label="${label}" aria-pressed="${i === sel}"><span class="zcol">${v.map((x, j) => x > 0 ? `<i class="s${j}${j === top ? ' top' : ''}" style="--c:${o.colors ? o.colors[j] : 'var(--chart-1)'};height:${(x / max * 100).toFixed(2)}%"></i>` : '').join('')}</span></button>`; }).join('');
  return `<div class="ztrend" style="--n:${n}"><div class="zrules" aria-hidden="true"></div><span class="zscale">${tx(compact(max) + ' ' + o.unit)}</span><div class="zbars" role="group" aria-label="${esc(o.name)}">${bars}</div><div class="zbx" aria-hidden="true">${cells.map((c, i) => `<span>${show(i) && c.axis ? tx(c.axis) : ''}</span>`).join('')}</div></div>`;
}
const zTable = (caption, cells, totals, unit) => `<table class="vh"><caption>${esc(caption)}</caption>${cells.map((c, i) => `<tr><th scope="row">${esc(c.label)}</th><td>${esc(num(totals[i]) + ' ' + unit)}</td></tr>`).join('')}</table>`;
const sec = (head, body) => `<div class="zg"><section class="zsec">${head}${body}</section></div>`;

function usageTab(f) {
  const r = st.zrange, by = st.zby, m = st.zm, unit = MEASURES.find(z => z[0] === m)[1], C = cellsOf(r, f), P = C.prev, n = C.cells.length, rname = RANGES.find(z => z[0] === r)[1];
  const whole = r === 'today' ? 1 : 0;   /* the last bucket of today is still running; of a week or a month only while it is this one */
  /* four figures of the range, each with its change against the time before it; more spent is neither good nor bad, so only the
     change of the cache rate takes a colour */
  const a = { tokens: sumOf(C.cells, 'tokens'), credits: sumOf(C.cells, 'credits'), calls: sumOf(C.cells, 'calls') }, b = { tokens: sumOf(P, 'tokens'), credits: sumOf(P, 'credits'), calls: sumOf(P, 'calls') };
  const rate = cells => { const i = sumOf(cells, 'tin'), c = sumOf(cells, 'tcached'); return i + c ? c / (i + c) : null; }, ra = rate(C.cells), rb = rate(P);
  const cmp = '较' + (r === 'today' ? '昨日同时段' : '前 ' + (r === '7d' ? '7' : '30') + ' 天') + ' ', change = (x, y) => y ? cmp + signed(Math.round((x - y) / y * 100)) + '%' : '';
  const dpts = ra != null && rb != null ? Math.round((ra - rb) * 100) : null;
  let html = `<div class="zg"><section class="zsec"><div class="zcur-hd"><h2 class="zh3">趋势</h2>${zSeg('时间范围', 'zrange', RANGES, r)}</div><div class="zkpis zkpis4">`
    + zFig(compact(a.tokens), 'Token 总数', change(a.tokens, b.tokens)) + zFig(num(a.credits), '已用积分', change(a.credits, b.credits))
    + zFig(num(a.calls), '调用次数', change(a.calls, b.calls)) + zFig(ra == null ? '暂无' : Math.round(ra * 100) + '%', 'Cache 命中率', dpts == null ? '' : cmp + signed(dpts) + ' 个百分点', dpts > 0 ? 'up' : dpts < 0 ? 'down' : '') + `</div>`;
  /* the trend: stacked by model or by the kind of token, in credits or in tokens */
  const names = SERIES[by], colors = SCOLOR[by], vis = names.map((_, j) => !st.zoff.has(by + j));
  const vals = c => svals(c, by, m).map((v, j) => vis[j] ? v : 0), totals = C.cells.map(c => vals(c).reduce((x, y) => x + y, 0));
  const sel = st.zb == null || st.zb < 0 || st.zb >= n ? n - 1 : st.zb, c = C.cells[sel], v = vals(c), t = v.reduce((x, y) => x + y, 0);
  const full = r === 'today' ? '今天 ' + c.label : r === '7d' ? c.label : md(USAGE.days[60 - 30 * (C.back + 1) + sel].t) + ' ' + c.label, fig = x => m === 'tokens' ? compact(x) : num(x);
  /* the stepper of the trend: a week or a month at a time, back into the past and forward again; today has no earlier hours */
  const most = Math.floor(60 / (r === '7d' ? 7 : 30)) - 1, step = r === 'today' ? '' : `<span class="zstep">${[['1', '前', C.back >= most, 'back'], ['-1', '后', C.back <= 0, 'chevr']].map(([v, w, off, ic]) => `<button type="button" class="zsb" data-zstep="${v}" aria-label="${w}${r === '7d' ? ' 7 天' : ' 30 天'}"${off ? ' disabled' : ''}>${svg(ic)}</button>`).join('')}</span>`;
  const span = C.back ? `<p class="znote zspan">${tx(md(C.cells[0].t) + '至' + md(C.cells[n - 1].t))}</p>` : '';
  const legend = names.map((nm, j) => `<button type="button" class="zlg${vis[j] ? '' : ' off'}" data-zs="${j}" aria-pressed="${vis[j]}">${zDot(colors[j])}<span class="zlg-t">${tx(nm)}</span></button>`).join('');
  html += `<div class="zpanel"><div class="zctr">${zSeg('度量', 'zm', MEASURES, m)}<i class="zvline" aria-hidden="true"></i>${zSeg('按什么分', 'zby', KINDS, by)}${step}</div>${span}<div class="zlegend">${legend}</div>`
    + zBars(C.cells, totals, { values: vals, colors, sel, partial: C.partial, unit, name: '用量趋势', axis: thin(r, n) })
    + `<div class="zread" aria-live="polite"><div class="zread-h"><span>${tx(full)}</span><span class="zread-t">${tx(fig(t) + ' ' + unit)}</span></div>${names.map((nm, j) => vis[j] ? `<div class="zread-r">${zDot(colors[j])}<span class="zn">${tx(nm)}</span><span class="zv">${tx(fig(v[j]))}</span><span class="zp">${tx(Math.round(v[j] / (t || 1) * 100) + '%')}</span></div>` : '').join('')}</div>`
    + zTable(rname + '的' + unit, C.cells, totals, unit) + `</div></section></div>`;
  /* by model: its share of the range, a bar, and its tokens, credits and calls */
  const mj = (j, k) => C.cells.reduce((s, cc) => s + cc.models[j][k], 0), totM = MODELS.reduce((s, _, j) => s + mj(j, m), 0) || 1, maxM = Math.max(...MODELS.map((_, j) => mj(j, m)), 1);
  html += sec(`<h2 class="zh3">按模型</h2>`, `<div class="zcard zmodels">${MODELS.map((mm, j) => `<div class="zmrow"><div class="zmh">${zDot(SCOLOR.model[j])}<span class="zmn">${tx(mm.name)}</span><span class="zmp">${tx(Math.round(mj(j, m) / totM * 100) + '%')}</span></div><div class="zmbar" aria-hidden="true"><i style="--c:${SCOLOR.model[j]};transform:scaleX(${(mj(j, m) / maxM).toFixed(3)})"></i></div><div class="zmfigs"><span>${tx(compact(mj(j, 'tokens')) + ' Token')}</span><span>${tx(num(mj(j, 'credits')) + ' 积分')}</span><span>${tx(num(mj(j, 'calls')) + ' 次调用')}</span></div></div>`).join('')}</div>`);
  /* the hours of the day: what the range spent in each, Peak Hours marked; the credits spent at half price are the off-peak share */
  const hours = Array(24).fill(0); C.cells.forEach(cc => { if (cc.h != null) hours[cc.h] += cc.credits; else if (cc.hours) cc.hours.forEach((x, h) => { hours[h] += x * f; }); });
  const off = Math.round((1 - sumOf(C.cells, 'peakCredits') / (a.credits || 1)) * 100), hc = hours.map((x, h) => ({ label: pad(h) + ':00' }));
  html += sec(`<h2 class="zh3">时段分布</h2>`, `<div class="zpanel zhours"><div class="zhplot"><span class="zhband" aria-hidden="true"></span><span class="zhband-t">高峰时段</span><div class="zhbars" aria-hidden="true">${hours.map(x => `<i style="height:${(x / (Math.max(...hours) || 1) * 100).toFixed(1)}%"></i>`).join('')}</div></div><div class="zbx" aria-hidden="true">${[0, 6, 12, 18, 24].map(h => `<span>${h}</span>`).join('')}</div></div><p class="znote">低峰时段占 ${off}% 的积分</p>${zTable('各小时的积分', hc, hours, '积分')}`);
  /* activity: twenty weeks of tokens by the day, in five levels as ZCode's heatmap, from quantiles so that one great day flattens nothing */
  const act = USAGE.act, peak = act.reduce((x, y) => y.tokens > x.tokens ? y : x); let cur = 0; for (let i = act.length - 1; i >= 0 && act[i].tokens > 0; i--) cur++;
  let best = 0, run = 0; act.forEach(x => { run = x.tokens > 0 ? run + 1 : 0; if (run > best) best = run; });
  const pos = act.map(x => x.tokens).filter(x => x > 0).sort((x, y) => x - y), qq = p => pos.length ? pos[Math.min(pos.length - 1, Math.floor(pos.length * p))] : 0, t1 = qq(.34), t2 = qq(.67), t3 = qq(.9);
  const lvl = x => x <= 0 ? 0 : x <= t1 ? 1 : x <= t2 ? 2 : x <= t3 ? 3 : 4;
  const lead = Math.round(((act[0].t - DAY0) / DAY % 7 + 7) % 7), cols = Math.ceil((lead + act.length) / 7), first = ci => act[Math.max(0, ci * 7 - lead)];
  const mons = Array.from({ length: cols }, (_, ci) => ci === 0 || bj(first(ci).t).getUTCMonth() !== bj(first(ci - 1).t).getUTCMonth() ? bj(first(ci).t).getUTCMonth() + 1 + ' 月' : '');
  const selH = st.zh != null && act[st.zh] ? act[st.zh] : null;
  html += sec(`<div class="zcur-hd"><h2 class="zh3">活跃度</h2><span class="zhleg" aria-hidden="true">少${[0, 1, 2, 3, 4].map(i => `<i class="l${i}"></i>`).join('')}多</span></div>`, `<div class="zkpis zkpis4">` + zFig(compact(sumOf(act, 'tokens') * f), '累计 Token 数', '近 20 周') + zFig(compact(peak.tokens * f), '峰值 Token 数', md(peak.t)) + zFig(cur + ' 天', '当前连续天数') + zFig(best + ' 天', '最长连续天数', '近 20 周') + `</div>`
    + `<div class="zheat" style="--cols:${cols}"><div class="zhm" aria-hidden="true">${mons.map(x => `<span>${x}</span>`).join('')}</div><div class="zhg">${'<i></i>'.repeat(lead)}${act.map((x, i) => `<button type="button" class="zhc l${lvl(x.tokens)}" data-zh="${i}" aria-label="${esc(md(x.t) + '，' + (x.tokens ? compact(x.tokens * f) + ' Token' : '没有使用'))}" aria-pressed="${i === st.zh}"></button>`).join('')}</div></div>`
    + `<p class="znote${selH ? '' : ' vh'}">${selH ? tx(md(selH.t) + ' ' + dayLabel(selH.t) + '，' + (selH.tokens ? compact(selH.tokens * f) + ' Token，' + num(selH.calls * f) + ' 次调用' : '没有使用')) : ''}</p>${zTable('每日 Token', act.map(x => ({ label: md(x.t) })), act.map(x => x.tokens * f), 'Token')}`);
  return html;
}

/* ---------- 记录: the windows and the cycles, the waste, the speeds ---------- */
const spanLabel = (a, b) => { const x = bj(a), y = bj(b); return md(a) + '至' + (x.getUTCMonth() === y.getUTCMonth() ? y.getUTCDate() + ' 日' : md(b)); };
const winTitle = w => dayLabel(w.s) + ' ' + hm(w.s) + ' 至 ' + (dayNum(w.e) !== dayNum(w.s) ? dayLabel(w.e) + ' ' : '') + hm(w.e);
const zHistRow = (title, sub, share, attr, i, value, pill) => `<button class="zsr" type="button" ${attr}="${i}"><span class="zst"><span class="zsl">${tx(title)}${pill ? `<span class="zpill">${tx(pill)}</span>` : ''}</span><span class="zsd">${tx(sub)}</span></span><span class="zsc"><span class="zsv">${tx(value)}</span><span class="zmini" aria-hidden="true"><i style="transform:scaleX(${share.toFixed(3)})"></i></span></span>${CHEV}</button>`;
function recordTab(f) {
  const L = ledger([dataId(st.key)]), hist = st.zhist;
  let rows = '';
  if (hist === 'w5') rows = WINDOWS.map((w, i) => { const cur = !!w.cur; return zHistRow(winTitle(w), (cur ? '剩 ' : '重置时剩 ') + num(w.left * f) + ' 积分', w.used / w.cap, 'data-zwin', i, num(w.used * f) + ' 积分', cur ? '进行中' : ''); }).join('');
  else rows = Array.from({ length: 13 }, (_, i) => {
    const cur = i === 12, start = CYC0 + i * 7 * DAY, used = cur ? L.cur.reduce((a, b) => a + b, 0) : L.cyc[i][0], pct = used / L.cap;
    return zHistRow(cur ? '本周' : spanLabel(start, start + 7 * DAY), cur ? '剩 ' + num(L.cap - used) + ' 积分' : '利用率 ' + Math.round(pct * 100) + '%', pct, 'data-zcyc', i, num(used) + ' 积分', cur ? '进行中' : '');
  }).join('');
  let html = sec(`<div class="zcur-hd"><h2 class="zh3">${hist === 'w5' ? '窗口记录' : '周期记录'}</h2>${zSeg('记录什么', 'zhist', [['w5', '5 小时'], ['wk', '每周']], hist)}</div>`, `<div class="zcard zhist${hist === 'wk' ? ' wk' : ''}">${rows}</div>`);
  /* what the plan granted and was never used, in the ledger's four parts */
  const w12 = st.zwaste === 'w12', used12 = L.cyc.reduce((a, r) => a + r[0], 0), curAll = L.cur.reduce((a, b) => a + b, 0);
  const waste = w12 ? [0, 1, 2, 3].map(j => L.cyc.reduce((a, r) => a + r[j], 0)) : [curAll, L.win, 0, 0], total = w12 ? L.cyc.length * L.cap : L.cap;
  const W = waste.slice(1).reduce((a, b) => a + b, 0), usedStack = w12 ? used12 : curAll, price = PRICES[KEYS.find(z => z.id === st.key).plan];
  const parts = [['已使用', usedStack, 'var(--chart-1)'], ['窗口到期剩余', waste[1], 'var(--chart-2)'], ['周期结束剩余', waste[2], 'var(--chart-5)'], ['重置额度过期未用', waste[3], 'var(--red)']].filter(p => p[1] > 0);
  html += sec(`<div class="zcur-hd"><h2 class="zh3">浪费的积分</h2>${zSeg('统计范围', 'zwaste', [['cycle', '本周期'], ['w12', '近 12 周']], st.zwaste)}</div>`, `<div class="zcard zwaste"><div class="zwhero"><span class="zwnum">${tx(num(W))}</span><span class="zwsub">${tx(w12 ? '利用率 ' + Math.round(usedStack / total * 100) + '%' : '周期结束后结算')}</span></div>`
    + `<div class="zstack" role="img" aria-label="${esc('已使用 ' + num(usedStack) + ' 积分，浪费 ' + num(W) + ' 积分，共发放 ' + num(total) + ' 积分')}"><i class="used" style="width:${(usedStack / total * 100).toFixed(2)}%"></i><i class="waste" style="width:${(W / total * 100).toFixed(2)}%"></i></div>`
    + parts.map(([nm, v, c]) => `<div class="zwrow">${zDot(c)}<span class="zn">${tx(nm)}</span><span class="zwbar" aria-hidden="true"><i style="--c:${c};transform:scaleX(${(v / total).toFixed(3)})"></i></span><span class="zp">${tx(Math.round(v / total * 100) + '%')}</span></div>`).join('') + `</div>`
    + (price ? `<p class="znote">${tx(price.basis + '，浪费合计 ¥' + (W * price.per).toFixed(1))}</p>` : ''));
  html += sec(`<h2 class="zh3">消耗速度</h2>`, `<div class="zcard">${SPEED[dataId(st.key)].map(([nm, v]) => zRow(nm, '', zVal(num(v * f)))).join('')}</div><p class="znote">单位为积分每小时，按有请求的小时计算</p>`);
  return html;
}
function renderZStats(focus) {
  const k = KEYS.find(z => z.id === st.key) || KEYS[0]; if (!k) return;
  const f = plan(st.key).wk / 60000;   /* an account on another plan is read on the sample's history, scaled by its weekly credits */
  let html = (KEYS.length > 1 ? `<p class="zintro">${tx(label(k))}</p>` : '')
    + `<div class="zstrip" role="tablist" aria-label="统计的分区">${[['usage', '用量', 'chart'], ['record', '记录', 'clock']].map(([v, n, ic]) => `<button type="button" role="tab" data-ztab="${v}" aria-selected="${v === st.ztab}" tabindex="${v === st.ztab ? 0 : -1}">${svg(ic)}${tx(n)}</button>`).join('')}</div>`;
  html += `<h2 class="zh2">${st.ztab === 'usage' ? '用量' : '记录'}</h2>` + (st.ztab === 'usage' ? usageTab(f) : recordTab(f));
  $('#zstaBody').innerHTML = html;
  if (focus) { const b = $(focus, $('#zstaBody')); if (b) b.focus({ preventScroll: true }); }
}
function openZStats(trigger, range) {
  if (range) { st.zrange = range; st.zb = null; }
  renderZStats(); openSheet(zpStats, trigger);
}

/* ---------- a window or a cycle as a page of its own: its curve, then its facts ---------- */
/* The curve of a window that is over: what was left from its opening to its refresh, ending at zero before the refresh when the
   allowance ran out. Its shape is seeded, so that a frozen screen stays as it is. */
function pastCurve(w) {
  let seed = Math.floor(w.s / MIN) % 233280; const rnd = () => (seed = (seed * 9301 + 49297) % 233280) / 233280;
  const span = 5 * HOUR, out = w.used >= w.cap, endT = w.s + span * (.8 + (Math.floor(w.s / MIN) % 9) / 45), te = out ? endT : w.e, spent = out ? w.cap : w.used, n = 20;
  const wts = Array.from({ length: n }, () => .3 + rnd() * 1.4), tot = wts.reduce((x, y) => x + y, 0);
  let acc = 0; const pts = [[w.s, w.cap]]; wts.forEach((wt, i) => { acc += wt; pts.push([w.s + (te - w.s) * (i + 1) / n, Math.max(0, w.cap - spent * acc / tot)]); });
  return drawCurve({ start: w.s, span, reset: w.e, te, cap: w.cap, pts, proj: null, gone: out, weekly: false, said: true, basis: '', now: false,
    label: out ? hm(endT) + ' 用完' : '重置时剩 ' + num(w.left) + ' 积分', warn: out });
}
const zkv = (l, v) => zRow(l, '', zVal(v));
let zRecCur = null;   /* what the page of a window or a cycle shows now */
function renderZRec(kind, i) {
  const k = KEYS.find(z => z.id === st.key) || KEYS[0], f = plan(st.key).wk / 60000, t = now(), price = PRICES[k.plan];
  let html = '';
  if (kind === 'w') {
    const w = WINDOWS[i], cur = !!w.cur;
    $('#zpRecT').textContent = '5' + NB + '小时窗口';
    /* the share of the window's credits spent in Peak Hours, read off the hours of the days it covers */
    let pk = 0, all = 0; for (let tt = w.s; tt < (cur ? t : w.e); tt += 10 * MIN) { const d = USAGE.days[Math.floor((tt - DAY0) / DAY)]; if (!d) continue; const h = bj(tt).getUTCHours(), x = d.hours[h] / 6; all += x; if (inPeak(h, d.dow)) pk += x; }
    const rows = [['开始', dayLabel(w.s) + ' ' + hm(w.s)], [cur ? '刷新' : '结束', hm(w.e)], ['已用', num(w.used * f) + ' 积分' + (cur ? '，进行中' : '')]];
    if (!cur) rows.push(['重置时剩余', num(w.left * f) + ' 积分']);
    if (all) rows.push(['高峰时段', Math.round(pk / all * 100) + '% 的积分']);
    /* tokens and calls are known for today's hours, so for the window in progress alone */
    if (cur) { const td = USAGE.today; rows.push(['Token', compact(td.tokens * f) + ' Token，缓存命中 ' + Math.round(td.tcached / (td.tcached + td.tin) * 100) + '%'], ['调用次数', num(td.calls * f) + ' 次']); }
    html = `<p class="zintro">${tx(winTitle(w))}</p><div class="zsec"><div class="zcur">${cur ? curveSvg(vm(st.key, t), 'h', t, false) : pastCurve(w)}</div></div>`
      + sec(`<h2 class="zh3">详情</h2>`, `<div class="zcard">${rows.map(([l, v]) => zkv(l, v)).join('')}</div>`)
      + (cur ? sec(`<h2 class="zh3">按模型</h2>`, `<div class="zcard">${MODELS.map((mm, j) => zkv(mm.name, compact(USAGE.today.models[j].tokens * f) + ' Token')).join('')}</div>`) : '');
  } else {
    const cur = i === 12, start = CYC0 + i * 7 * DAY, L = ledger([dataId(st.key)]), used = cur ? L.cur.reduce((a, b) => a + b, 0) : L.cyc[i][0];
    $('#zpRecT').textContent = '每周周期';
    /* its days: the ledger's credits of the cycle spread over them as the days were spent */
    const ws = i >= 4 ? USAGE.days.slice((i - 4) * 7, (i - 4) * 7 + 7).map(d => d.credits) : WK, kk = used / (ws.reduce((a, b) => a + b, 0) || 1);
    const cells = cur ? L.cur.map((v, d) => ({ label: '周' + CUR.days[d], axis: d === L.cur.length - 1 ? '今天' : '周' + CUR.days[d], credits: v })) : ws.map((v, d) => ({ label: WD[(d + 1) % 7], axis: WD[(d + 1) % 7], credits: v * kk }));
    const rows = [['已用', num(used) + ' 积分' + (cur ? '，进行中' : '')]];
    if (cur) rows.push(['窗口到期剩余', num(L.win) + ' 积分'], ['剩余', num(L.cap - used) + ' 积分']);
    else { rows.push(['利用率', Math.round(used / L.cap * 100) + '%']); [['窗口到期剩余', L.cyc[i][1]], ['周期结束剩余', L.cyc[i][2]], ['重置额度过期未用', L.cyc[i][3]]].filter(p => p[1] > 0).forEach(([l, v]) => rows.push([l, num(v) + ' 积分'])); }
    if (price && !cur) rows.push(['折合金额', '¥' + (used * price.per).toFixed(1)]);
    const wins = WINDOWS.map((w, j) => ({ w, j })).filter(o => cur ? o.w.e > CYC_START : o.w.s >= start && o.w.s < start + 7 * DAY);
    html = `<p class="zintro">${tx(spanLabel(start, start + 7 * DAY))}</p><div class="zsec">` + zBars(cells, cells.map(c => c.credits), { unit: '积分', name: '每日消耗', colors: [cur ? 'var(--chart-2)' : 'var(--chart-1)'], partial: cur ? [cells.length - 1] : [], plain: true }) + zTable('每日消耗', cells, cells.map(c => c.credits), '积分') + `</div>`
      + sec(`<h2 class="zh3">结算</h2>`, `<div class="zcard">${rows.map(([l, v]) => zkv(l, v)).join('')}</div>`)
      + (wins.length ? sec(`<h2 class="zh3">周期内的窗口</h2>`, `<div class="zcard zhist">${wins.map(({ w, j }) => zHistRow(winTitle(w), (w.cur ? '剩 ' : '重置时剩 ') + num(w.left * f) + ' 积分', w.used / w.cap, 'data-zwin', j, num(w.used * f) + ' 积分', w.cur ? '进行中' : '')).join('')}</div>`) : '');
  }
  $('#zrecBody').innerHTML = html;
}
function openZRec(kind, i, trigger) {
  if (openEl === zpRec && zRecCur) { st.zrecBack.push(zRecCur); zRecCur = { kind, i }; renderZRec(kind, i); $('#zrecBody').scrollTop = 0; return; }   /* a window of the cycle on screen replaces it; back returns to the cycle */
  zRecCur = { kind, i }; renderZRec(kind, i); openSheet(zpRec, trigger);
}
/* Going back from a window reached through its cycle returns to the cycle. True when it did. */
function zRecBack() {
  if (!(isZ() && openEl === zpRec) || !st.zrecBack.length) return false;
  zRecCur = st.zrecBack.pop(); renderZRec(zRecCur.kind, zRecCur.i); $('#zrecBody').scrollTop = 0; return true;
}
/* the arrows move inside the segmented controls of the page, as in ZCode's own */
document.addEventListener('keydown', e => {
  const b = e.target.closest && e.target.closest('#zstaBody .zseg [role=radio], #zstaBody .zstrip [role=tab]'); if (!b || !(e.key === 'ArrowRight' || e.key === 'ArrowLeft')) return;
  const all = [...b.parentElement.children], j = (all.indexOf(b) + (e.key === 'ArrowRight' ? 1 : -1) + all.length) % all.length;
  e.preventDefault(); e.stopPropagation(); all[j].focus(); all[j].click();
});

/* ---------- the advice on the screen: the plan that comes first, in its numbers ---------- */
function resetAdvice(x, t, k) {
  const list = resetsInfo(x, t).list.filter(c => c.k === k), reset = list.find(c => gainOf(x, c) > 0) || list[0];
  if (!reset) return null;
  const plans = resetPlans(x, t, reset);
  return { reset, plans, best: pickBest(plans, x, t), nowP: plans.find(p => p.used && p.usedAt <= t) || null, keep: plans.find(p => !p.used) || null };
}
/* one sentence under the tiles: the plan that comes first and what it gives */
function adviceLine(a, x, t) {
  const b = a.best;
  if (b.used && b.usedAt <= t) return '现在重置，连续可用 ' + dur(b.stretch);
  if (b.used) return planTitle(b, a.reset, t) + '。' + (b.resumeAt <= t ? '立即可用' : dur(b.resumeAt - t) + '后可用') + '，连续可用 ' + dur(b.stretch);
  if (x.idle) return '窗口未开始计时，不需要重置';
  if (a.reset.k === 'w') return (x.outw ? '本周额度已用完，等到 ' + when(x.tw, t) + ' 刷新' : '本周额度用完后等到 ' + when(x.tw, t) + ' 刷新') + '，不使用重置额度';
  return (x.out5 ? '等到 ' + when(x.t5, t) + ' 刷新，' + dur(x.t5 - t) + '后可用' : '用完剩余额度后等 ' + when(x.t5, t) + ' 刷新') + '，不使用重置额度';
}
/* ---------- boot ---------- */
if (q.get('debug')) addEventListener('load', () => {
  const r = e => { const b = e.getBoundingClientRect(); return [Math.round(b.left), Math.round(b.top), Math.round(b.width), Math.round(b.height)]; };
  const d = document.createElement('pre'); d.id = 'dbg';
  d.textContent = JSON.stringify({ iw: innerWidth, ih: innerHeight, dpr: devicePixelRatio, bare: document.body.hasAttribute('bare'), screen: r($('#screen')), docW: document.documentElement.scrollWidth, fontsLoaded: [...document.fonts].filter(f => f.status === 'loaded').length });
  document.body.appendChild(d);
});
if (NOTIFS[st.notif] && !q.get('state')) st.sc = NOTIFS[st.notif].sc;   /* a notification deep link opens on the state that produced it */
put($('#vLabel'), VNAME[st.variant]); $('#scSel').value = st.sc;
showVariants();
/* the skin is set before anything is drawn, so no screen is ever seen in the other one's colours */
$('#screen').dataset.skin = st.skin; $('#skinSel').value = st.skin; document.body.dataset.skin = st.skin;
$('#skinSel').addEventListener('change', e => {
  st.skin = e.target.value; $('#screen').dataset.skin = st.skin; document.body.dataset.skin = st.skin; applyTheme(); syncUrl();
  /* what is open was drawn for the other design: the list is drawn again, a confirmation closes at once */
  /* each design has its own pages: what was open belongs to the other one */
  while (openEl) closeSheet(); closeMenu(false); closeZSelect(false); placeAccountForm(); placeHeadButtons();
  put($('#statsTitle'), isZ() ? '用量统计' : '统计');
  if (openEl === shResets) buildResetList(now());
  if (st.tab === 'stats') renderStats();
  if (!alUse.hidden) { hide(alUse); alUse.hidden = true; if (menu.hidden && zMenu.hidden) scrim2.classList.remove('on'); syncScrim2(); if (openEl) openEl.inert = false; }
});
glueTree($('#screen')); watchText(); applyTheme(); applyTextScale(); setAccounts(st.nAcc); setMode(mode(), true);
(function (el) { if (!el) return; $$('[role=radio]', el).forEach((b, i) => { const on = b.dataset.range === st.range; b.setAttribute('aria-checked', on); b.tabIndex = on ? 0 : -1; if (on && $('.thumb', el)) $('.thumb', el).style.transform = 'translateX(' + i * 100 + '%)'; }); })($('#rangeSeg'));
if (st.tab === 'stats') { renderStats(); switchTab('stats'); }
/* deep links for screenshots and for the owner: ?open=resets|settings|menu|alert */
const openQ = q.get('open');
if (openQ === 'resets' || openQ === 'alert') { buildResetList(now()); openSheet(shResets, $('#b-resets'), true); }
if (ZSEC.some(s => s[0] === q.get('sec'))) st.zsec = q.get('sec');   /* the section of Settings a link names */
if (openQ === 'settings') openSheet(pgSettings(), $('#btnSettings'), true);
if (openQ === 'onboard') { renderSetup(); openSheet(pgSetup(), $('#btnSettings'), true); }
if (openQ === 'health') { openSheet(pgSettings(), $('#btnSettings'), true); renderHealth(); openSheet(pgHealth(), $('#healthBtn'), true); }
if (openQ === 'auto') {
  if (isZ()) { st.zsec = 'resets'; openSheet(zpSettings, $('#btnSettings'), true); const s = $('[data-sel="auto"]', zpSettings); if (s) openZSelect(s, true); }
  else { openSheet(shSettings, $('#btnSettings'), true); renderAutoList(); openSheet(shAuto, $('#autoReset'), true); }
}
if (openQ === 'menu') openMenu($('#titleBtn'), true);
/* the statistics of the second design: its page in the part a link names, or the page of a window (w) or of a cycle (c) over it */
if (isZ() && openQ === 'stats') openZStats(null);
if (isZ() && (openQ === 'win' || openQ === 'cyc')) { st.ztab = 'record'; st.zhist = openQ === 'win' ? 'w5' : 'wk'; renderZStats(); openSheet(zpStats, null, true); openZRec(openQ === 'win' ? 'w' : 'c', Math.max(0, +(q.get(openQ === 'win' ? 'w' : 'c') || 0)), null); }
if (openQ === 'account') {
  const a = q.get('acc');
  if (a === 'empty') { KEYS = []; renderAll(); }
  else {
    openSheet(pgSettings(), $('#btnSettings'), true);
    if (a === 'edit') openAccount(st.key, $('#setKeys [data-keyrow]'), true);
    else { openAccount(null, $('#addAccount'), true); if (a) { $('#accName').value = '新账号'; if (a === 'invalid' || a === 'noplan') $('#addSel').value = a; $('#accKey').value = DEMO_KEY; accVerify(true); } }
  }
}
if (NOTIFS[st.notif]) showNotif(st.notif, q.get('expanded') === '1');
if (openQ === 'alert') { const x = vm(st.key, now()), cs = resetsInfo(x, now()).list; openAlert(cs.find(c => !(c.k === 'h' && x.capped)) || cs[0], null, true); }
})();
