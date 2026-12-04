// Where instant replay records, and what a running app costs a slow phone, in headless Chrome over the DevTools
// protocol with Node's built-ins only. Replay records only where a Replay button is in reach while the app runs
// (start.ts): the app's own page, and the home page's player. This loads each of -Pages on a 390x800 phone at 2x with
// the CPU slowed 4 times, lets it run -Seconds, and prints the MediaRecorders the page and its frames made, the main
// thread's task and script time, the blocking time of its long tasks, the frames in which the app drew and the CPU time of all of
// Chrome's processes (the video encoders run outside the page). An app's own page gets Play pressed first.
// It fails (exit 1) when an ?embed page made a recorder, or an app's own page made none.
// With -Before <site> -BeforePort <n> the same pages load from a before build too, in turn, and both are printed
// (nothing is expected of the before build). -Slow 1 leaves the CPU as it is: read the CPU time only then
// (Chrome's slowing itself burns CPU: about 20 s of it in a 15 s load). The main thread's times are wall time, so on
// a busy machine the CPU time at -Slow 1 is the steadier number. Sound is off and the clipboard stubbed (harness.mjs).
//   node web/recording.mjs -Port 8126 -DebugPort 9326 -ProfileRoot C:\some\scratch
//   node web/recording.mjs -Before C:\before\site -BeforePort 8226 -Runs 3 -Pages "Clock/index.html?embed&full" ...
import { connect, devtools, discard, kill, launch, options, serve, sleep, stubs, workFolder } from './harness.mjs';

const opt = options('recording', { Before: '', BeforePort: '', Runs: '1', Seconds: '15', Slow: '4',
  Pages: 'Minesweeper/index.html?embed&full,Clock/index.html?embed&full,TankGame/index.html?embed&full,Minesweeper/index.html' },
  '[-Before dir -BeforePort n] [-Pages a,b] [-Runs n] [-Seconds n] [-Slow rate] ');
if (!!opt.Before !== !!opt.BeforePort) { console.error('-Before and -BeforePort go together.'); process.exit(2); }
const builds = (opt.Before ? [{ name: 'before', port: +opt.BeforePort, dir: opt.Before }] : []).concat({ name: 'after', port: +opt.Port, dir: opt.Site });
const PAGES = opt.Pages.split(',').map(p => p.trim()).filter(Boolean);
/** Whether a page may record: an app's own page does, an embed (here the top page, as an installed app's window) does not. */
const records = page => !/[?&]embed(=|&|$)/.test(page);
console.assert(records('Clock/index.html') && !records('Clock/index.html?embed&full'), 'records');

// Counted in the top page, for its frames too (they are the same site).
const COUNT = `(function () {
  var v; try { v = window.top.__c = window.top.__c || { tbt: 0, recs: 0, frames: 0 }; } catch (e) { return; }
  try { new PerformanceObserver(function (l) { l.getEntries().forEach(function (e) { v.tbt += Math.max(0, e.duration - 50); }); }).observe({ type: 'longtask', buffered: true }); } catch (e) {}
  var M = window.MediaRecorder;
  if (M) { window.MediaRecorder = function (s, o) { v.recs++; return new M(s, o); }; window.MediaRecorder.isTypeSupported = M.isTypeSupported.bind(M); window.MediaRecorder.prototype = M.prototype; }
  // frames: the ones in which the app drew on a canvas (the shim tells window.__shimPainted, runtime/painted.ts)
  var drew = false, hook = setInterval(function () {
    var d = Object.getOwnPropertyDescriptor(window, '__shimPainted');
    if (!d || !d.set) return;
    clearInterval(hook);
    Object.defineProperty(window, '__shimPainted', { configurable: true, set: function (x) { if (x) drew = true; d.set.call(window, x); } });
  }, 50);
  requestAnimationFrame(function tick() { if (drew) v.frames++; drew = false; requestAnimationFrame(tick); });
})();`;
const PLAY = `new Promise(function (ok) { var n = 0, t = setInterval(function () {
  var b = document.querySelector('.shim-title-play:not([disabled])');
  if (b) b.click();
  if (b || document.querySelector('#desktop > *') || ++n > 100) { clearInterval(t); ok(!!b); } }, 100); })`;
const median = xs => { const s = [...xs].sort((a, b) => a - b), m = s.length >> 1; return s.length % 2 ? s[m] : (s[m - 1] + s[m]) / 2; };
const KEYS = ['recorders', 'task ms', 'script ms', 'blocking ms', 'frames the app drew', 'chrome cpu ms'];

const work = workFolder(opt, 'recording'), servers = [];
let chrome, failed = 0;
try {
  for (const b of builds) servers.push(await serve(b.port, b.dir));
  chrome = launch(opt, work, ['--window-size=390,800']);
  const c = await connect((await devtools(opt.DebugPort, 'version')).webSocketDebuggerUrl, 60000);
  // per process: one that ended between two readings (the page before this one) must not count against the sum
  const cpu = async () => new Map((await c.send('SystemInfo.getProcessInfo')).processInfo.map(p => [p.id, p.cpuTime]));
  const spent = (a, b) => [...b].reduce((t, [id, x]) => t + x - (a.get(id) || 0), 0);
  for (const page of PAGES) {
    const rows = {};
    for (let run = 0; run < Math.max(1, +opt.Runs); run++) for (const b of run % 2 ? [...builds].reverse() : builds) {
      const { targetId } = await c.send('Target.createTarget', { url: 'about:blank' });
      const { sessionId: s } = await c.send('Target.attachToTarget', { targetId, flatten: true });
      await c.send('Page.enable', {}, s);
      await c.send('Performance.enable', {}, s);
      await c.send('Page.addScriptToEvaluateOnNewDocument', { source: stubs() + COUNT }, s);
      await c.send('Emulation.setDeviceMetricsOverride', { width: 390, height: 800, deviceScaleFactor: 2, mobile: true }, s);
      await c.send('Emulation.setCPUThrottlingRate', { rate: +opt.Slow }, s);
      const cpu0 = await cpu();
      await c.send('Page.navigate', { url: 'http://localhost:' + b.port + '/' + page }, s);
      if (records(page)) await c.send('Runtime.evaluate', { expression: PLAY, awaitPromise: true }, s);
      await sleep(+opt.Seconds * 1000);
      const cpu1 = await cpu();
      const m = Object.fromEntries((await c.send('Performance.getMetrics', {}, s)).metrics.map(x => [x.name, x.value]));
      const v = JSON.parse((await c.send('Runtime.evaluate', { expression: 'JSON.stringify(window.__c)', returnByValue: true }, s)).result.value);
      (rows[b.name] ??= []).push([v.recs, m.TaskDuration * 1000, m.ScriptDuration * 1000, v.tbt, v.frames, spent(cpu0, cpu1) * 1000]);
      await c.send('Target.closeTarget', { targetId });
      await sleep(500);
    }
    console.log(page);
    for (const [name, runs] of Object.entries(rows)) {
      const mid = KEYS.map((_, i) => Math.round(median(runs.map(r => r[i]))));
      const bad = name === 'after' && (records(page) ? mid[0] === 0 : mid[0] > 0);
      if (bad) failed++;
      console.log('  ' + name.padEnd(7) + KEYS.map((k, i) => k + ' ' + mid[i]).join(', ') + (bad ? (records(page) ? '   FAIL: no recorder on the app\'s own page' : '   FAIL: it records, with no Replay button in reach') : ''));
    }
  }
} finally {
  if (chrome) kill(chrome);
  servers.forEach(kill);
  await discard(work);
}
console.log(failed ? failed + ' page(s) failed' : 'PASS');
process.exit(failed ? 1 : 0);
