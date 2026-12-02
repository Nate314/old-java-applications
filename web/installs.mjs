// Checks that every app of a built site installs as an app of its own, by asking Chrome itself, in headless Chrome
// over the DevTools protocol with Node's built-ins only (no npm packages). An app's install identity is worked out by
// the browser (from the manifest's "id", or its start_url when there is none), so reading the manifest files cannot
// prove two apps are not one: round 85 first gave every app's manifest "id": "./", which a browser resolves against the
// site's origin, and all 20 apps and the arcade were the same app, of which only one could be installed.
// It serves the site with serve.ps1 (the headers visitors get) and, for each app in apps.json, opens <App>/index.html and expects:
//   - the page links its own <App>/manifest.webmanifest, and Chrome parses it with no errors;
//   - Chrome's id for it (Page.getAppId) is inside <App>/ and no other app's, nor the arcade's;
//   - Chrome finds nothing against installing it (Page.getInstallabilityErrors);
//   - its name is the app's name in apps.json, its scope is <App>/, and its start_url is inside that scope and answers;
//   - every icon it names answers, and a PNG is the size the manifest says; one is "any" and one "maskable".
// The home page and one Then page must both install the arcade (manifest.webmanifest), under one id.
// Sound is off (--mute-audio, __shimSynth.noteOn stubbed, new AudioContexts suspended) and alert/confirm/prompt and the
// clipboard are stubbed, though no app is started. Chrome's profile lives under -ProfileRoot and is deleted afterwards,
// and the server and Chrome are stopped by PID. Prints PASS or FAIL per page, exits 1 on any FAIL.
// Build first (mvn -f web/pom.xml package), then from the repo root:
//   node web/installs.mjs -Port 8107 -DebugPort 9307 -ProfileRoot C:\some\scratch   (no defaults for these three)
//   node web/installs.mjs -Site <site> -Port 8107 -DebugPort 9307 -ProfileRoot C:\some\scratch
import { spawn, execSync } from 'node:child_process';
import { existsSync, mkdirSync, readFileSync, rmSync } from 'node:fs';
import { dirname, join, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const here = dirname(fileURLToPath(import.meta.url));
const opt = { Site: join(here, 'target/site'), Port: '', DebugPort: '', ProfileRoot: '',
  Chrome: join(process.env.ProgramFiles || 'C:\\Program Files', 'Google\\Chrome\\Application\\chrome.exe') };
for (let i = 2; i < process.argv.length; i += 2) {
  const k = process.argv[i].replace(/^-+/, '');
  if (!(k in opt) || process.argv[i + 1] === undefined) { console.error('Usage: node web/installs.mjs [-Site dir] -Port n -DebugPort n -ProfileRoot dir [-Chrome exe]'); process.exit(2); }
  opt[k] = process.argv[i + 1];
}
// No defaults: two runs on one machine must never share a port or a Chrome profile folder.
for (const k of ['Port', 'DebugPort', 'ProfileRoot']) if (!opt[k]) { console.error('Pass -' + k + ': -Port, -DebugPort and -ProfileRoot have no defaults.'); process.exit(2); }
const site = resolve(opt.Site), DEBUG = +opt.DebugPort, base = 'http://localhost:' + +opt.Port + '/';
if (!existsSync(join(site, 'index.html')) || !existsSync(join(site, 'apps.json'))) { console.error('No built site in ' + site + '. Run: mvn -f web/pom.xml package'); process.exit(2); }
const apps = JSON.parse(readFileSync(join(site, 'apps.json'), 'utf8'));
mkdirSync(opt.ProfileRoot, { recursive: true });
// Its 8.3 short form, with backslashes: a long or forward-slash profile path makes Chrome's CacheStorage writes fail.
const root = execSync('cmd /c for %I in ("' + resolve(opt.ProfileRoot) + '") do @echo %~sI', { encoding: 'utf8' }).trim();
const work = join(root, 'installs-' + +opt.Port + '-' + Math.random().toString(36).slice(2, 8));
const sleep = ms => new Promise(r => setTimeout(r, ms));
const kill = p => { try { execSync('taskkill /PID ' + p.pid + ' /T /F', { stdio: 'ignore' }); } catch { } };

// The silent and clipboard stubs every page check in web/ uses, in place before any page script runs.
const QUIET = `(function () {
  var s; Object.defineProperty(window, '__shimSynth', { configurable: true, get: function () { return s; }, set: function (x) { if (x) x.noteOn = function () {}; s = x; } });
  ['AudioContext', 'webkitAudioContext'].forEach(function (n) { var A = window[n]; if (!A) return;
    window[n] = function (o) { var c = new A(o); c.suspend(); c.resume = function () { return Promise.resolve(); }; return c; }; window[n].prototype = A.prototype; });
  var ok = function () { return Promise.resolve(); };
  try { Object.defineProperty(navigator, 'clipboard', { configurable: true, value: { writeText: ok, write: ok, readText: function () { return Promise.resolve(''); }, read: function () { return Promise.resolve([]); } } }); } catch (e) {}
  document.execCommand = function () { return false; };
  ['alert', 'confirm', 'prompt'].forEach(function (n) { window[n] = function () { return null; }; });
})();`;

/** A PNG's "WxH" from its header, or '' when the bytes are not a PNG. */
const pngSize = b => b.length > 24 && b.toString('latin1', 1, 4) === 'PNG' ? b.readUInt32BE(16) + 'x' + b.readUInt32BE(20) : '';

let server, chrome, ws, failed = 0;
try {
  server = spawn('pwsh', ['-NoProfile', '-File', join(here, 'serve.ps1'), '-Port', String(+opt.Port), '-Root', site], { stdio: 'ignore' });
  let up = false;
  for (let t = 0; t < 75 && !up; t++) { try { up = (await fetch(base + 'index.html')).ok; } catch { } if (!up) await sleep(200); }
  if (!up) throw new Error('serve.ps1 did not answer at ' + base);
  mkdirSync(work, { recursive: true });
  chrome = spawn(opt.Chrome, ['--headless=new', '--mute-audio', '--no-first-run', '--no-default-browser-check', '--disable-extensions',
    '--remote-debugging-port=' + DEBUG, '--user-data-dir=' + join(work, 'p'), 'about:blank'], { stdio: 'ignore' });
  let tab;
  for (let i = 0; i < 75 && !tab; i++) { await sleep(200); try { tab = (await (await fetch('http://127.0.0.1:' + DEBUG + '/json/list')).json()).find(t => t.type === 'page'); } catch { } }
  if (!tab) throw new Error("Chrome's DevTools port " + DEBUG + ' did not answer');
  // The window Chrome opened, not a new browser context: Chrome treats those as incognito, where nothing installs.
  ws = new WebSocket(tab.webSocketDebuggerUrl);
  await new Promise((ok, no) => { ws.addEventListener('open', ok); ws.addEventListener('error', no); });
  let nid = 0;
  const waiting = new Map();
  ws.addEventListener('message', m => {
    const msg = JSON.parse(m.data), w = waiting.get(msg.id);
    if (!w) return;
    waiting.delete(msg.id);
    msg.error ? w.no(new Error(msg.error.message)) : w.ok(msg.result);
  });
  const send = (method, params = {}) => new Promise((ok, no) => {
    const id = ++nid;
    waiting.set(id, { ok, no });
    setTimeout(() => { if (waiting.delete(id)) no(new Error('timeout: ' + method)); }, 60000);
    ws.send(JSON.stringify({ id, method, params }));
  });
  await send('Page.enable');
  await send('Page.addScriptToEvaluateOnNewDocument', { source: QUIET });

  /** Opens a page and returns what Chrome makes of the manifest it links: its URL, Chrome's id for it, the parsed file and every complaint. */
  async function installOf(path) {
    await send('Page.navigate', { url: base + path });
    let linked = '';
    for (let t = 0; t < 100 && !linked; t++) {   // boot.js adds the link (runtime/install.tsx)
      await sleep(200);
      const r = await send('Runtime.evaluate', { expression: '(document.querySelector(\'link[rel="manifest"]\') || {}).href || ""', returnByValue: true }).catch(() => null);
      linked = r && r.result.value || '';
    }
    if (!linked) throw new Error('the page links no manifest after 20 s');
    const m = await send('Page.getAppManifest');
    const { appId } = await send('Page.getAppId');
    const { installabilityErrors } = await send('Page.getInstallabilityErrors');
    const complaints = m.errors.map(e => 'manifest: ' + e.message).concat(installabilityErrors.map(e => 'not installable: ' + e.errorId));
    return { url: m.url, appId: appId || '', manifest: m.data ? JSON.parse(m.data) : {}, complaints };
  }

  const owner = new Map();   // Chrome's id -> the first page that had it
  const report = (path, problems) => {
    if (problems.length) failed++;
    console.log((problems.length ? 'FAIL ' : 'PASS ') + path + (problems.length ? ': ' + problems.join('; ') : ''));
  };
  const arcade = [];
  for (const path of ['index.html', ...apps.filter(a => a.then).slice(0, 1).map(a => a.id + '/then.html')]) {
    try {
      const i = await installOf(path), problems = [...i.complaints];
      if (i.url !== base + 'manifest.webmanifest') problems.push('links ' + i.url + ', not the arcade\'s manifest');
      if (!i.appId) problems.push('Chrome gives it no id');
      arcade.push(i.appId);
      if (arcade[0] !== i.appId) problems.push('its id ' + i.appId + ' is not the home page\'s ' + arcade[0]);
      owner.set(i.appId, 'the arcade');
      report(path + ' (the arcade)', problems);
    } catch (e) { report(path, [e.message]); }
  }
  for (const app of apps) {
    const path = app.id + '/index.html', folder = base + app.id + '/';
    try {
      const i = await installOf(path), problems = [...i.complaints], m = i.manifest;
      if (i.url !== folder + 'manifest.webmanifest') problems.push('links ' + i.url + ', not its own manifest');
      if (!i.appId.startsWith(folder)) problems.push('its id ' + (i.appId || '(none)') + ' is not inside ' + folder);
      if (owner.has(i.appId)) problems.push('its id ' + i.appId + ' is also ' + owner.get(i.appId) + '\'s: only one of them could be installed');
      else owner.set(i.appId, app.id);
      if (m.name !== app.name) problems.push('name "' + m.name + '", not "' + app.name + '"');
      if (m.display !== 'standalone') problems.push('display "' + m.display + '", not standalone');
      const scope = new URL(m.scope || '.', i.url).href, start = new URL(m.start_url || '', i.url).href;
      if (scope !== folder) problems.push('scope ' + scope + ', not ' + folder);
      if (!start.startsWith(scope)) problems.push('start_url ' + start + ' is outside its scope');
      else if (!(await fetch(start)).ok) problems.push('start_url ' + start + ' does not answer');
      const icons = m.icons || [];
      for (const purpose of ['any', 'maskable']) if (!icons.some(c => (c.purpose || 'any').split(' ').includes(purpose))) problems.push('no ' + purpose + ' icon');
      for (const c of icons) {
        const r = await fetch(new URL(c.src, i.url));
        if (!r.ok) { problems.push('icon ' + c.src + ' does not answer'); continue; }
        const size = pngSize(Buffer.from(await r.arrayBuffer()));
        if (c.type === 'image/png' && size !== c.sizes) problems.push('icon ' + c.src + ' is ' + (size || 'not a PNG') + ', the manifest says ' + c.sizes);
      }
      report(path, problems);
    } catch (e) { report(path, [e.message]); }
  }
  console.log('installs: ' + apps.length + ' apps and the arcade, ' + (failed ? failed + ' pages failed' : owner.size + ' apps to install, each its own'));
} catch (e) {
  failed++;
  console.log('FAIL installs ran: ' + e.message);
} finally {
  if (ws) ws.close();
  if (chrome) kill(chrome);
  if (server) kill(server);
  // Chrome can take a few seconds to let go of its profile after it is stopped.
  for (let t = 0; t < 30 && existsSync(work); t++) { await sleep(500); try { rmSync(work, { recursive: true, force: true }); } catch { } }
  if (existsSync(work)) console.warn('Could not remove ' + work);
}
process.exit(failed ? 1 : 0);
