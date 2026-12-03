// Checks an installed app's launch screen (src/runtime/title-launch.ts, #shim-launch) in headless Chrome over the
// DevTools protocol, with Node's built-ins only. An installed app's window is <App>/index.html?embed&full as the top
// page, so that is what it opens, on a slowed connection so the launch lasts, at a phone's size and at 900x600, for an
// app with no data files (Number Guess) and one with some (Flappy Bird), and at the phone's size in each skin. It
// expects: the screen covering the window in the manifest's background color until the first app window is up, with the
// icon and the app's name, taking no presses; no "Loading..." box at any time; and the screen gone within 2 seconds of
// the first window. With the program blocked, the "did not finish downloading" box shows and the screen is gone. The
// app's ordinary page, and the same address inside a frame, never show it.
// Sound is off (--mute-audio and the harness stubs). Chrome's profile lives under -ProfileRoot and is deleted
// afterwards, and the server and Chrome are stopped by PID. -Shots dir also saves a picture of each launch there.
// Build first, then from the repo root:
//   node web/launch.mjs -Port 8125 -DebugPort 9325 -ProfileRoot C:\some\scratch   (no defaults for these three)
import { existsSync, mkdirSync, readFileSync, writeFileSync } from 'node:fs';
import { join, resolve } from 'node:path';
import { connect, devtools, discard, kill, launch, options, serve, sleep, stubs, workFolder } from './harness.mjs';

const opt = options('launch', { Shots: '' }, '[-Shots dir] ');
const site = resolve(opt.Site), base = 'http://localhost:' + +opt.Port + '/';
if (!existsSync(join(site, 'apps.json'))) { console.error('No built site in ' + site + '. Run: mvn -f web/pom.xml package'); process.exit(2); }
const apps = JSON.parse(readFileSync(join(site, 'apps.json'), 'utf8'));
const work = workFolder(opt, 'launch');
if (opt.Shots) mkdirSync(opt.Shots, { recursive: true });

let server, chrome, ws, failed = 0;
const report = (what, problems) => {
  if (problems.length) failed++;
  console.log((problems.length ? 'FAIL ' : 'PASS ') + what + (problems.length ? ': ' + problems.join('; ') : ''));
};
// In every page before its scripts: notes a "Loading..." box if one is ever drawn, and whether the launch screen was
// still whole (shown, not fading) when the app's first window came.
const WATCH = `window.__sawLoading = false; new MutationObserver(function () {
  var e = document.getElementById('shim-launch');
  if (window.__coveredFirst === undefined && document.querySelector('#desktop .window')) window.__coveredFirst = !!e && getComputedStyle(e).display !== 'none' && !e.classList.contains('gone');
  if ([].some.call(document.querySelectorAll('.shim-overlay-box'), function (b) { return /Loading/.test(b.textContent); })) window.__sawLoading = true;
}).observe(document, { childList: true, subtree: true });`;
// What the launch screen looks like now: null when the page has none or does not show it.
const LOOK = `(function () { var e = document.getElementById('shim-launch'); if (!e) return null; var c = getComputedStyle(e);
  if (c.display === 'none') return null; var r = e.getBoundingClientRect(), i = e.querySelector('i').getBoundingClientRect();
  return { box: [r.left, r.top, r.width, r.height], bg: c.backgroundColor, presses: c.pointerEvents, name: e.querySelector('b').textContent,
    icon: [i.width, i.height, getComputedStyle(e.querySelector('i')).backgroundImage], gone: e.classList.contains('gone') }; })()`;
const STARTED = '!!document.querySelector("#desktop .window")';
try {
  server = await serve(+opt.Port, site);
  chrome = launch(opt, work);
  const tab = await devtools(+opt.DebugPort, 'list', l => l.find(t => t.type === 'page'));
  let send;
  ({ ws, send } = await connect(tab.webSocketDebuggerUrl, 60000));
  await send('Page.enable');
  await send('Network.enable');
  await send('Network.setBypassServiceWorker', { bypass: true });   // every launch downloads, so each one lasts
  await send('Page.addScriptToEvaluateOnNewDocument', { source: stubs() + WATCH });
  const js = async expression => (await send('Runtime.evaluate', { expression, returnByValue: true, awaitPromise: true })).result.value;
  /** Waits until `ready` (script text) is truthy in the page, or `ms`, looking every 50 ms; returns its value. */
  const until = async (ready, ms = 30000) => {
    for (let t = 0; t < ms / 50; t++) { const got = await js(ready).catch(() => null); if (got) return got; await sleep(50); }
    return null;
  };
  const slow = on => send('Network.emulateNetworkConditions', on ? { offline: false, latency: 150, downloadThroughput: 50000, uploadThroughput: 50000 }
    : { offline: false, latency: 0, downloadThroughput: -1, uploadThroughput: -1 });
  const setSkin = skin => js('localStorage.setItem("oldjava.skin", ' + JSON.stringify(skin) + ')');

  await send('Page.navigate', { url: base + 'shim.css' });   // a page of this origin, to set the skin from
  await sleep(500);
  const cases = [[390, 800, 'NumberGuess', 'modern'], [390, 800, 'FlappyBird', 'modern'], [900, 600, 'NumberGuess', 'modern'], [900, 600, 'FlappyBird', 'modern'],
    [390, 800, 'NumberGuess', 'classic'], [390, 800, 'NumberGuess', 'arcade']];
  for (const [width, height, id, skin] of cases) {
    const app = apps.find(a => a.id === id), problems = [], what = id + '/index.html?embed&full at ' + width + 'x' + height + ' in ' + skin;
    try {
      await setSkin(skin);
      await send('Emulation.setDeviceMetricsOverride', { width, height, deviceScaleFactor: 1, mobile: false });
      await send('Network.clearBrowserCache');
      await slow(true);
      await send('Page.navigate', { url: base + id + '/index.html?embed&full' });
      const seen = await until(LOOK, 10000);
      if (!seen) throw new Error('no launch screen in the first 10 s');
      if (seen.box.join() !== [0, 0, width, height].join()) problems.push('it covers ' + seen.box + ', not the window');
      if (seen.bg !== 'rgb(23, 10, 46)') problems.push('its background is ' + seen.bg + ', not the manifest\'s #170a2e');
      if (seen.presses !== 'none') problems.push('it takes presses');
      if (seen.name !== app.name) problems.push('its name reads "' + seen.name + '"');
      if (seen.icon[0] < 64 || seen.icon[0] !== seen.icon[1] || !seen.icon[2].includes('icons/apps/' + id + '.svg')) problems.push('its icon is ' + seen.icon);
      if (opt.Shots) await sleep(700);   // the icon is in by then
      if (opt.Shots) writeFileSync(join(opt.Shots, id + '-' + width + '-' + skin + '.png'), Buffer.from((await send('Page.captureScreenshot')).data, 'base64'));
      if (!await until(STARTED)) throw new Error('no app window after 30 s');
      if (await js('window.__sawLoading')) problems.push('a Loading... box was drawn');
      if (!await js('window.__coveredFirst')) problems.push('it was not there when the first window came');
      await sleep(2000);
      if (await js('!!document.getElementById("shim-launch")')) problems.push('still there 2 s after the first window');
    } catch (e) { problems.push(e.message); }
    await slow(false);
    report(what, problems);
  }
  await setSkin('modern');

  // The program never arrives: the box that says so must be readable, not under the launch screen.
  const lost = [];
  try {
    await send('Network.setBlockedURLs', { urls: ['*classes.js*'] });
    await send('Page.navigate', { url: base + 'NumberGuess/index.html?embed&full' });
    if (!await until('/did not finish downloading/.test((document.querySelector(".shim-overlay-box") || {}).textContent || "")', 15000)) lost.push('no "did not finish downloading" box');
    await sleep(600);
    if (await js(LOOK + ' && !' + LOOK + '.gone')) lost.push('the launch screen stays over it');
  } catch (e) { lost.push(e.message); }
  await send('Network.setBlockedURLs', { urls: [] });
  report('the program blocked: its box shows and the launch screen goes', lost);

  // No launch screen where there is a page around the app: its ordinary page, and ?embed&full inside a frame.
  const none = [];
  try {
    await send('Page.navigate', { url: base + 'NumberGuess/index.html' });
    if (!await until('!!document.querySelector(".shim-title")')) none.push('the ordinary page did not open');
    else if (await js(LOOK)) none.push('the ordinary page shows it');
    await send('Page.navigate', { url: base + 'shim.css' });
    await sleep(500);
    const framed = await js(`new Promise(function(done){var f=document.createElement("iframe");f.src="NumberGuess/index.html?embed&full";
      document.documentElement.appendChild(f);var n=0,shown=false,t=setInterval(function(){var d=f.contentDocument,e=d&&d.getElementById("shim-launch");
      if(e&&f.contentWindow.getComputedStyle(e).display!=="none")shown=true;
      if(d&&d.querySelector("#desktop .window")){clearInterval(t);done(shown?"shown":"none")}else if(++n>400){clearInterval(t);done("no app")}},50)})`);
    if (framed !== 'none') none.push('in a frame: ' + framed);
  } catch (e) { none.push(e.message); }
  report('no launch screen on the ordinary page or in a frame', none);
} catch (e) {
  failed++;
  console.log('FAIL launch ran: ' + e.message);
} finally {
  if (ws) ws.close();
  if (chrome) kill(chrome);
  if (server) kill(server);
  await discard(work);
}
process.exit(failed ? 1 : 0);
