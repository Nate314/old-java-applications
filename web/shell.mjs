// Checks where the pretend Windows (src/runtime/pretend-windows.tsx) puts its own parts on a phone, in headless
// Chrome over the DevTools protocol with Node's built-ins only. Windows and WindowsE as installed phone apps
// (?embed&full at 800x390 and 390x800): three Win+E presses, then Win+Up, sent as the shim's Robot sends them
// (window.__shimShell), so no place on an app's screen is named here. After each, no File Explorer window may lie
// under one of the app's always-on-top windows (Windows' keys covered the right 190 px of each before round 93), and
// the tray may cover none of the app's buttons (it lay over WindowsE's Add step and Clear on a phone on its side).
// A phone turned mid-play is turn.ps1's (-App Windows, -App WindowsE). Sound is off, Chrome's profile lives under
// -ProfileRoot and is deleted afterwards, and the server and Chrome are stopped by PID. Exits 1 on any FAIL.
// Build first (mvn -f web/pom.xml package), then from the repo root:
//   node web/shell.mjs -Port 8107 -DebugPort 9307 -ProfileRoot C:\some\scratch   (no defaults for these three)
import { options, sleep, tabCheck } from './harness.mjs';

const opt = options('shell');
// What is wrong on the page now, as a list of sentences.
const WRONG = `(function () {
  var hit = function (a, b) { return a.right > b.left + 0.5 && a.left < b.right - 0.5 && a.bottom > b.top + 0.5 && a.top < b.bottom - 0.5; };
  var rects = function (q, ok) { return [].filter.call(document.querySelectorAll(q), function (e) { return e.getClientRects().length && (!ok || ok(e)); }).map(function (e) { return e.getBoundingClientRect(); }); };
  var keys = rects('#desktop > .window', function (w) { return +w.style.zIndex >= 1000000; }), buttons = rects('#desktop button');
  var wins = rects('.shim-shell > .shim-explorer'), tray = rects('.shim-shell-tray'), wrong = [];
  if (!wins.length) wrong.push('no File Explorer window is open');
  if (!tray.length) wrong.push('no tray shows');
  if (wins.some(function (w) { return keys.some(function (k) { return hit(w, k); }); })) wrong.push("a File Explorer window lies under the app's always-on-top window");
  if (tray.some(function (t) { return buttons.some(function (b) { return hit(t, b); }); })) wrong.push("the tray covers one of the app's buttons");
  return wrong;
})()`;

await tabCheck('shell', opt, async ({ send, js, base, report }) => {
  for (const app of ['Windows', 'WindowsE']) for (const [w, h] of [[800, 390], [390, 800]]) {
    const problems = [];
    try {
      await send('Emulation.setDeviceMetricsOverride', { width: w, height: h, deviceScaleFactor: 1, mobile: true });
      await send('Page.navigate', { url: base + 'shim.css' });
      await sleep(300);
      await send('Page.navigate', { url: base + app + '/index.html?embed&full' });
      let up = false;
      for (let t = 0; t < 600 && !up; t++) { await sleep(50); up = await js('!!document.querySelector("#desktop .window") && !!window.__shimShell').catch(() => false); }
      if (!up) throw new Error('no window after 30 s');
      await sleep(1500);
      for (const [keys, what] of [[[69, 69, 69], 'after Win+E three times'], [[38], 'after Win+Up']]) {
        for (const k of keys) await js('__shimShell(' + k + ')');
        await sleep(600);   // a snapped window slides for 260 ms
        problems.push(...(await js(WRONG)).map(p => what + ', ' + p));
      }
    } catch (e) { problems.push(e.message); }
    report(app + ' at ' + w + 'x' + h + ': the pretend Windows opens clear of the keys and the buttons', problems);
  }
});
