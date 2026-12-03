// Checks the installed arcade's grid of app icons (src/pages/home/AppGrid.tsx) in headless Chrome over the DevTools
// protocol, with Node's built-ins only. The grid is drawn only in a standalone window, and headless Chrome has none
// (Emulation.setEmulatedMedia takes display-mode: standalone and changes nothing, Chrome 158). So the mode is faked,
// as round 87 did by hand: before any page script runs, matchMedia is made to answer true for a display-mode:
// standalone query, and once the page has drawn, the stylesheets' display-mode: standalone rules are switched on.
// It is the page's own code and rules that run, but not an installed app's real window. At a phone's size and at
// 900x600 it expects:
//   - in a browser tab: no grid, and the lead that explains the site is shown;
//   - standalone: the lead and the wall of windows are gone, the grid starts on the first screen and nothing is wider
//     than the window; it has every app of apps.json in order, each with its name, its how-to-play line as the title,
//     a link to <App>/index.html, its own icon loaded at 56 px inside the window, and a New pill (nothing played yet);
//   - a real press on an icon opens that app's page, which starts at once (no title screen asking for Play);
//   - back on the home page with that app in the passport (localStorage oldjava.played), its New pill is gone and
//     the others keep theirs.
// Not checked: the "Not saved" pill of an app the device has not kept, with no connection.
// Sound is off (--mute-audio and the harness stubs). Chrome's profile lives under -ProfileRoot and is deleted
// afterwards, and the server and Chrome are stopped by PID. Prints PASS or FAIL per step, exits 1 on any FAIL.
// Build first, then from the repo root:
//   node web/appgrid.mjs -Port 8128 -DebugPort 9328 -ProfileRoot C:\some\scratch   (no defaults for these three)
import { existsSync, readFileSync } from 'node:fs';
import { join, resolve } from 'node:path';
import { connect, devtools, discard, kill, launch, options, serve, sleep, stubs, workFolder } from './harness.mjs';

const opt = options('appgrid');
const site = resolve(opt.Site), base = 'http://localhost:' + +opt.Port + '/';
if (!existsSync(join(site, 'apps.json'))) { console.error('No built site in ' + site + '. Run: mvn -f web/pom.xml package'); process.exit(2); }
const apps = JSON.parse(readFileSync(join(site, 'apps.json'), 'utf8'));
const work = workFolder(opt, 'appgrid');
const OPENED = 'NumberGuess';   // keeps its own time and makes no sound on start

let server, chrome, ws, failed = 0;
const report = (what, problems) => {
  if (problems.length) failed++;
  console.log((problems.length ? 'FAIL ' : 'PASS ') + what + (problems.length ? ': ' + problems.join('; ') : ''));
};
try {
  server = await serve(+opt.Port, site);
  chrome = launch(opt, work);
  const tab = await devtools(+opt.DebugPort, 'list', l => l.find(t => t.type === 'page'));
  let send;
  ({ ws, send } = await connect(tab.webSocketDebuggerUrl, 60000));
  await send('Page.enable');
  await send('Page.addScriptToEvaluateOnNewDocument', { source: stubs() });
  const js = async expression => (await send('Runtime.evaluate', { expression, returnByValue: true, awaitPromise: true })).result.value;
  /** Waits until `ready` (script text) is true in the page, or 20 s. */
  const until = async ready => {
    for (let t = 0; t < 100; t++) { await sleep(200); if (await js(ready).catch(() => false)) return true; }
    return false;
  };
  // The faked mode (see the top): the script for new pages, and the rules to switch on in a page that has drawn.
  const FAKE = '(function(){var m=window.matchMedia;window.matchMedia=function(q){return m.call(window,/display-mode: ?standalone/.test(q)?"all":q)}})()';
  const RULES = '[].forEach.call(document.styleSheets,function(s){try{[].forEach.call(s.cssRules,function(r){if(r.media&&/display-mode: ?standalone/.test(r.media.mediaText))r.media.mediaText="all"})}catch(e){}})';
  let fake;
  const standalone = async on => {
    if (fake) await send('Page.removeScriptToEvaluateOnNewDocument', { identifier: fake });
    fake = on ? (await send('Page.addScriptToEvaluateOnNewDocument', { source: FAKE })).identifier : '';
  };
  // The home page once its script has drawn (the gallery's cards), with every picture of the grid in or failed.
  const HOME = 'document.querySelectorAll("main .card, main [data-app]").length>0&&[].every.call(document.querySelectorAll(".app-grid img"),function(i){return i.complete})';
  const home = async () => { await send('Page.navigate', { url: base + 'index.html' }); if (!await until(HOME)) throw new Error('the home page did not draw in 20 s'); if (fake) await js(RULES); };
  const GRID = `(function(){var g=document.querySelector(".app-grid");if(!g)return null;var shown=function(s){var e=document.querySelector(s);return!!e&&e.getClientRects().length>0};
    return{top:g.getBoundingClientRect().top+scrollY,wide:document.documentElement.scrollWidth>innerWidth,lead:shown("main p.lead"),wall:shown("main .hero-wall"),
      items:[].map.call(g.querySelectorAll("li a"),function(a){var i=a.querySelector("img"),r=i.getBoundingClientRect(),p=a.querySelector(".pill");
        return{href:a.href,title:a.title,name:a.querySelector(".name").textContent,icon:i.src,drawn:i.naturalWidth>0,box:[r.left,r.right,r.width,r.height],pill:p?p.textContent:""}})}})()`;

  for (const [width, height] of [[400, 800], [900, 600]]) {
    await send('Emulation.setDeviceMetricsOverride', { width, height, deviceScaleFactor: 1, mobile: false });
    const at = ' at ' + width + 'x' + height;

    let problems = [];
    try {
      await standalone(false);
      await home();
      if (await js('!!document.querySelector(".app-grid")')) problems.push('the grid is drawn');
      if (!await js('(function(){var p=document.querySelector("main p.lead");return!!p&&p.getClientRects().length>0})()')) problems.push('the lead is not shown');
    } catch (e) { problems.push(e.message); }
    report('a browser tab has no grid' + at, problems);

    problems = [];
    try {
      await standalone(true);
      await js('localStorage.removeItem("oldjava.played")');
      await home();
      const g = await js(GRID);
      if (!g) throw new Error('no grid');
      if (g.lead || g.wall) problems.push('still shown beside the grid:' + (g.lead ? ' the lead' : '') + (g.wall ? ' the wall of windows' : ''));
      if (g.wide) problems.push('something is wider than the window');
      if (g.top > height / 2) problems.push('the grid starts ' + Math.round(g.top) + ' px down');
      if (g.items.length !== apps.length) problems.push(g.items.length + ' icons for ' + apps.length + ' apps');
      apps.forEach((a, i) => {
        const it = g.items[i], bad = [];
        if (!it) return;
        if (it.href !== base + a.id + '/index.html') bad.push('goes to ' + it.href);
        if (it.name !== a.name) bad.push('is named "' + it.name + '"');
        if (it.title !== a.hint) bad.push('has the title "' + it.title + '"');
        if (it.icon !== base + 'icons/apps/' + a.id + '.svg' || !it.drawn) bad.push('has no picture (' + it.icon + ')');
        if (it.box[2] !== 56 || it.box[3] !== 56 || it.box[0] < 0 || it.box[1] > width) bad.push('has its icon at ' + it.box);
        if (it.pill !== 'New') bad.push('has the pill "' + it.pill + '", not New');
        if (bad.length) problems.push('icon ' + (i + 1) + ' (' + a.id + ') ' + bad.join(', '));
      });
    } catch (e) { problems.push(e.message); }
    report('standalone: the grid leads with all ' + apps.length + ' apps' + at, problems);

    problems = [];
    try {
      const SEL = 'document.querySelector(\'.app-grid a[href="' + OPENED + '/index.html"] img\')';
      const b = await js('(function(){var e=' + SEL + ';if(!e)return null;e.scrollIntoView({block:"center"});var r=e.getBoundingClientRect();return[r.left+r.width/2,r.top+r.height/2]})()');
      if (!b) throw new Error('no icon to press');
      for (const type of ['mousePressed', 'mouseReleased']) await send('Input.dispatchMouseEvent', { type, x: b[0], y: b[1], button: 'left', clickCount: 1 });
      if (!await until('location.pathname.indexOf("/' + OPENED + '/")===0&&!!document.querySelector("#desktop .window")')) throw new Error('no app window 20 s after the press, at ' + await js('location.href'));
      // Nothing pressed Play, so the window alone says it started at once; the title screen still has to fade away.
      if (!await until('(function(){var t=document.querySelector(".shim-title");return!t||!t.getClientRects().length})()')) problems.push('a title screen stays over the started app');
      await js('localStorage.setItem("oldjava.played",JSON.stringify({' + OPENED + ':Date.now()}))');
      await home();
      const pills = (await js(GRID)).items.map(it => it.pill);
      const want = apps.map(a => a.id === OPENED ? '' : 'New');
      if (pills.join() !== want.join()) problems.push('the pills are ' + pills.filter(p => p).length + ' New, with "' + pills[apps.findIndex(a => a.id === OPENED)] + '" on ' + OPENED);
    } catch (e) { problems.push(e.message); }
    report('standalone: a press on an icon starts ' + OPENED + ', and a played app is no longer New' + at, problems);
  }
} catch (e) {
  failed++;
  console.log('FAIL appgrid ran: ' + e.message);
} finally {
  if (ws) ws.close();
  if (chrome) kill(chrome);
  if (server) kill(server);
  await discard(work);
}
process.exit(failed ? 1 : 0);
