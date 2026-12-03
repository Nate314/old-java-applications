// Checks an installed app's own menu (src/runtime/own-menu.tsx) in headless Chrome over the DevTools protocol, with
// Node's built-ins only. An installed app's window is <App>/index.html?embed&full as the top page, so that is what it
// opens, at a phone's size and at 900x600, for an app that keeps its own time (Number Guess) and one that moves
// (Tank Game). It expects: the tab at the top edge, inside the window; a real press on it opens the panel, inside the
// window, with the how-to-play line, the full page's link inside the app's folder and the other 19 apps, each in a new
// window; Tank Game's clock stands still while it is open and runs again once Escape has closed it; and the same
// address inside a frame, and the app's ordinary page, have no tab. Then every app, as a phone upright and on its
// side: the tab lies over none of the app's windows (it has a strip of the window to itself).
// Sound is off (--mute-audio and the harness stubs). Chrome's profile lives under -ProfileRoot and is deleted
// afterwards, and the server and Chrome are stopped by PID. -Shots dir also saves a picture of each open panel there.
// Build first, then from the repo root:
//   node web/ownmenu.mjs -Port 8118 -DebugPort 9318 -ProfileRoot C:\some\scratch   (no defaults for these three)
import { existsSync, mkdirSync, readFileSync, writeFileSync } from 'node:fs';
import { join, resolve } from 'node:path';
import { connect, devtools, discard, kill, launch, options, serve, sleep, stubs, workFolder } from './harness.mjs';

const opt = options('ownmenu', { Shots: '' }, '[-Shots dir] ');
const site = resolve(opt.Site), base = 'http://localhost:' + +opt.Port + '/';
if (!existsSync(join(site, 'apps.json'))) { console.error('No built site in ' + site + '. Run: mvn -f web/pom.xml package'); process.exit(2); }
const apps = JSON.parse(readFileSync(join(site, 'apps.json'), 'utf8'));
const work = workFolder(opt, 'ownmenu');
if (opt.Shots) mkdirSync(opt.Shots, { recursive: true });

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
  /** Opens a page and waits until `ready` (script text) is true there, or 20 s. */
  const go = async (path, ready) => {
    await send('Page.navigate', { url: base + path });
    for (let t = 0; t < 100; t++) { await sleep(200); if (await js(ready).catch(() => false)) return true; }
    return false;
  };
  const press = async (x, y) => {
    for (const type of ['mousePressed', 'mouseReleased']) await send('Input.dispatchMouseEvent', { type, x, y, button: 'left', clickCount: 1 });
  };
  const HANDLE = 'document.querySelector(".shim-appmenu-handle")', STARTED = '!!document.querySelector("#desktop .window")';
  const box = sel => js('(function(){var e=' + sel + ';if(!e)return null;var r=e.getBoundingClientRect();return[r.left,r.top,r.right,r.bottom]})()');

  // How many of the app's windows (or a pretend Windows' shell) reach under the tab's box. A lone window is drawn
  // without its title bar and border (data-full-one), so what counts is its content, as in stage.ts fullBox.
  const UNDER = '(function(){var h=' + HANDLE + '.getBoundingClientRect(),one=document.documentElement.hasAttribute("data-full-one");' +
    'return [].filter.call(document.querySelectorAll("#desktop > *, .shim-shell"),function(w){' +
    'if(one)w=[].find.call(w.children,function(c){return !c.classList.contains("titlebar")&&c.offsetWidth>0})||w;' +
    'var r=w.getBoundingClientRect();return r.width>0&&r.top<h.bottom-0.5&&r.bottom>h.top&&r.left<h.right&&r.right>h.left}).length})()';
  for (const [width, height] of [[390, 800], [800, 390]]) {
    await send('Emulation.setDeviceMetricsOverride', { width, height, deviceScaleFactor: 1, mobile: false });
    const problems = [];
    for (const app of apps) {
      if (!await go(app.id + '/index.html?embed&full', STARTED + '&&!!' + HANDLE)) { problems.push(app.id + ' has no app window with a menu tab after 20 s'); continue; }
      await sleep(600);   // centerWindows fits the window to the screen every 250 ms
      if (await js(UNDER)) problems.push('the tab lies over ' + app.id);
    }
    report('the tab lies over none of the ' + apps.length + ' apps at ' + width + 'x' + height, problems);
  }
  for (const [width, height] of [[400, 800], [900, 600]]) {
    await send('Emulation.setDeviceMetricsOverride', { width, height, deviceScaleFactor: 1, mobile: false });
    for (const id of ['NumberGuess', 'TankGame']) {
      const app = apps.find(a => a.id === id), problems = [], what = id + '/index.html?embed&full at ' + width + 'x' + height;
      try {
        if (!await go(id + '/index.html?embed&full', STARTED + '&&!!' + HANDLE)) throw new Error('no app window with a menu tab after 20 s');
        const inside = b => b && b[0] >= 0 && b[1] >= 0 && b[2] <= width && b[3] <= height;
        const h = await box(HANDLE);
        if (!inside(h) || h[1] > 1 || Math.abs((h[0] + h[2]) / 2 - width / 2) > 1) problems.push('the tab is at ' + h + ', not the top middle');
        await press((h[0] + h[2]) / 2, (h[1] + h[3]) / 2);
        await sleep(400);
        const p = await box('document.querySelector(".shim-appmenu")');
        if (!p) throw new Error('a press on the tab opened no panel');
        if (!inside(p)) problems.push('the panel is at ' + p + ', outside the window');
        const seen = await js(`(function(){var d=document.querySelector(".shim-appmenu");return{hint:(d.querySelector(".shim-appmenu-hint")||{}).textContent,
          full:d.querySelector(".shim-appmenu-acts a").href,wide:d.scrollWidth>d.clientWidth||document.documentElement.scrollWidth>innerWidth,
          others:[].map.call(d.querySelectorAll("li a"),function(a){return a.target+" "+a.href}),focus:d.contains(document.activeElement)}})()`);
        if (seen.hint !== app.hint) problems.push('the how-to-play line is "' + seen.hint + '"');
        if (seen.full !== base + id + '/index.html') problems.push('Full page goes to ' + seen.full);
        if (seen.wide) problems.push('something is wider than the window');
        if (!seen.focus) problems.push('the keyboard is not in the panel');
        const want = apps.filter(a => a.id !== id).map(a => '_blank ' + base + a.id + '/index.html');
        if (seen.others.join() !== want.join()) problems.push('the other apps are ' + seen.others.length + ' links, not the other ' + want.length + ' in new windows');
        if (opt.Shots) writeFileSync(join(opt.Shots, id + '-' + width + '.png'), Buffer.from((await send('Page.captureScreenshot')).data, 'base64'));
        // the page's clock (performance.now, which slow-mo.tsx holds) while the panel is open, and after Escape
        const t0 = await js('performance.now()');
        await sleep(600);
        const held = await js('performance.now()') - t0;
        if (id === 'TankGame' ? held !== 0 : held < 300) problems.push('with the panel open its clock moved ' + held + ' ms in 600');
        for (const type of ['keyDown', 'keyUp']) await send('Input.dispatchKeyEvent', { type, key: 'Escape', code: 'Escape', windowsVirtualKeyCode: 27 });
        await sleep(300);
        if (await js('!!document.querySelector(".shim-appmenu, .shim-scrim")')) problems.push('Escape left the panel open');
        const t1 = await js('performance.now()');
        await sleep(600);
        if (await js('performance.now()') - t1 < 300) problems.push('its clock did not run on after the panel closed');
      } catch (e) { problems.push(e.message); }
      report(what, problems);
    }
  }
  // No tab where there is a page around the app: its ordinary page, and ?embed&full inside a frame.
  // The frame's page is the site's own stylesheet, so the frame is same-origin and nothing else runs there.
  const none = [];
  try {
    if (!await go('NumberGuess/index.html', '!!document.querySelector(".shim-title, #desktop .window")')) none.push('the ordinary page did not open');
    else if (await js('!!' + HANDLE)) none.push('the ordinary page has the tab');
    await go('shim.css', 'document.readyState==="complete"');
    const framed = await js(`new Promise(function(done){var f=document.createElement("iframe");f.src="NumberGuess/index.html?embed&full";
      document.documentElement.appendChild(f);var n=0,t=setInterval(function(){var d=f.contentDocument;
      if(d&&d.querySelector("#desktop .window")){clearInterval(t);done(d.querySelector(".shim-appmenu-handle")?"tab":"none")}else if(++n>100){clearInterval(t);done("no app")}},200)})`);
    if (framed !== 'none') none.push('in a frame: ' + framed);
  } catch (e) { none.push(e.message); }
  report('no tab on the ordinary page or in a frame', none);
} catch (e) {
  failed++;
  console.log('FAIL ownmenu ran: ' + e.message);
} finally {
  if (ws) ws.close();
  if (chrome) kill(chrome);
  if (server) kill(server);
  await discard(work);
}
process.exit(failed ? 1 : 0);
