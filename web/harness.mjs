// What web/'s headless Chrome checks share (offline.mjs, vitals.mjs, installs.mjs), with Node's built-ins only: the
// command line (-Port, -DebugPort and -ProfileRoot have no defaults), serve.ps1 as the server, one headless Chrome on
// a profile of its own, a DevTools connection, the sound and clipboard stubs, and the clean-up. Each of the three used
// to carry its own copy, and only one copy had --disable-extensions (without it a fresh profile stayed locked for
// about a minute on one machine). A new check imports these instead of copying them a fourth time.
import { spawn, execSync } from 'node:child_process';
import { existsSync, mkdirSync, readFileSync, rmSync } from 'node:fs';
import { dirname, join, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

export const here = dirname(fileURLToPath(import.meta.url));
export const sleep = ms => new Promise(r => setTimeout(r, ms));
/** Stops a process this script started, and its children, by PID. */
export const kill = p => { try { execSync('taskkill /PID ' + p.pid + ' /T /F', { stdio: 'ignore' }); } catch { } };

/** The command line as { Site, ...extra, Port, DebugPort, ProfileRoot, Chrome }; exits 2 on an unknown option or a missing port or folder. */
export function options(script, extra = {}, extraUsage = '') {
  const opt = { Site: join(here, 'target/site'), ...extra, Port: '', DebugPort: '', ProfileRoot: '',
    Chrome: join(process.env.ProgramFiles || 'C:\\Program Files', 'Google\\Chrome\\Application\\chrome.exe') };
  for (let i = 2; i < process.argv.length; i += 2) {
    const k = process.argv[i].replace(/^-+/, '');
    if (!(k in opt) || process.argv[i + 1] === undefined) { console.error('Usage: node web/' + script + '.mjs [-Site dir] ' + extraUsage + '-Port n -DebugPort n -ProfileRoot dir [-Chrome exe]'); process.exit(2); }
    opt[k] = process.argv[i + 1];
  }
  // No defaults: two runs on one machine must never share a port or a Chrome profile folder.
  for (const k of ['Port', 'DebugPort', 'ProfileRoot']) if (!opt[k]) { console.error('Pass -' + k + ': -Port, -DebugPort and -ProfileRoot have no defaults.'); process.exit(2); }
  return opt;
}

/** Makes this run's own folder under -ProfileRoot, for Chrome's profile, and returns its path. */
export function workFolder(opt, script) {
  mkdirSync(opt.ProfileRoot, { recursive: true });
  // Its 8.3 short form, with backslashes: a long or forward-slash profile path makes Chrome's CacheStorage writes fail.
  const root = execSync('cmd /c for %I in ("' + resolve(opt.ProfileRoot) + '") do @echo %~sI', { encoding: 'utf8' }).trim();
  const work = join(root, script + '-' + +opt.Port + '-' + Math.random().toString(36).slice(2, 8));
  mkdirSync(work, { recursive: true });
  return work;
}

/** Serves dir with serve.ps1 (the headers visitors get) and returns the server once it answers. */
export async function serve(port, dir) {
  const url = 'http://localhost:' + port + '/';
  const server = spawn('pwsh', ['-NoProfile', '-File', join(here, 'serve.ps1'), '-Port', String(port), '-Root', dir], { stdio: 'ignore' });
  for (let t = 0; t < 75; t++) { try { if ((await fetch(url + 'index.html')).ok) return server; } catch { } await sleep(200); }
  kill(server);
  throw new Error('serve.ps1 did not answer at ' + url);
}

/** Starts headless Chrome, muted, on a profile inside work. It is not ready until devtools() answers. */
export const launch = (opt, work, flags = []) => spawn(opt.Chrome, ['--headless=new', '--mute-audio', '--no-first-run', '--no-default-browser-check',
  '--disable-extensions', ...flags, '--remote-debugging-port=' + +opt.DebugPort, '--user-data-dir=' + join(work, 'p'), 'about:blank'], { stdio: 'ignore' });

/** What Chrome's DevTools port answers at /json/<what>, through pick, once pick finds something in it. */
export async function devtools(debugPort, what, pick = x => x) {
  for (let i = 0; i < 75; i++) { await sleep(200); try { const got = pick(await (await fetch('http://127.0.0.1:' + debugPort + '/json/' + what)).json()); if (got) return got; } catch { } }
  throw new Error("Chrome's DevTools port " + debugPort + ' did not answer');
}

/** A DevTools connection: send(method, params, sessionId) resolves with the result, and each event goes to every function in listeners. */
export async function connect(url, timeout) {
  const ws = new WebSocket(url);
  await new Promise((ok, no) => { ws.addEventListener('open', ok); ws.addEventListener('error', no); });
  let nid = 0;
  const waiting = new Map(), listeners = [];
  ws.addEventListener('message', m => {
    const msg = JSON.parse(m.data);
    if (msg.id && waiting.has(msg.id)) { const w = waiting.get(msg.id); waiting.delete(msg.id); msg.error ? w.no(new Error(msg.error.message)) : w.ok(msg.result); }
    else listeners.forEach(f => f(msg));
  });
  const send = (method, params = {}, sessionId) => new Promise((ok, no) => {
    const id = ++nid;
    waiting.set(id, { ok, no });
    setTimeout(() => { if (waiting.delete(id)) no(new Error('timeout: ' + method)); }, timeout);
    ws.send(JSON.stringify({ id, method, params, sessionId }));
  });
  return { ws, send, listeners };
}

/** The silent and clipboard stubs, for Page.addScriptToEvaluateOnNewDocument: in place before any page script runs.
 *  onDialog is script text run when the page calls alert, confirm or prompt (n is which). */
export const stubs = (onDialog = '') => `(function () {
  var s; Object.defineProperty(window, '__shimSynth', { configurable: true, get: function () { return s; }, set: function (x) { if (x) x.noteOn = function () {}; s = x; } });
  ['AudioContext', 'webkitAudioContext'].forEach(function (n) { var A = window[n]; if (!A) return;
    window[n] = function (o) { var c = new A(o); c.suspend(); c.resume = function () { return Promise.resolve(); }; return c; }; window[n].prototype = A.prototype; });
  var ok = function () { return Promise.resolve(); };
  try { Object.defineProperty(navigator, 'clipboard', { configurable: true, value: { writeText: ok, write: ok, readText: function () { return Promise.resolve(''); }, read: function () { return Promise.resolve([]); } } }); } catch (e) {}
  document.execCommand = function () { return false; };
  ['alert', 'confirm', 'prompt'].forEach(function (n) { window[n] = function () { ${onDialog} return null; }; });
})();`;

/** Deletes the work folder. Chrome can take a few seconds to let go of its profile after it is stopped. */
export async function discard(work) {
  for (let t = 0; t < 30 && existsSync(work); t++) { await sleep(500); try { rmSync(work, { recursive: true, force: true }); } catch { } }
  if (existsSync(work)) console.warn('Could not remove ' + work);
}

/** A whole check of a built site in one tab, the window Chrome opens (not a new browser context: Chrome treats those
 *  as incognito, where nothing installs). installs.mjs, appgrid.mjs, launch.mjs and ownmenu.mjs each carried this start and end.
 *  Serves opt.Site, starts Chrome, puts the stubs (and `script`) in every new page, then awaits body with
 *  { send, js, apps, base, report }: js(text) is the text's value in the page, apps is the site's apps.json, base the
 *  site's address, and report(what, problems) prints PASS or FAIL and counts the failures in report.failed. Whatever
 *  body does, the server and Chrome are stopped by PID and the profile deleted. Exits 1 on any failure, 2 with no built site. */
export async function tabCheck(name, opt, body, script = '') {
  const site = resolve(opt.Site), base = 'http://localhost:' + +opt.Port + '/';
  if (!existsSync(join(site, 'apps.json'))) { console.error('No built site in ' + site + '. Run: mvn -f web/pom.xml package'); process.exit(2); }
  const apps = JSON.parse(readFileSync(join(site, 'apps.json'), 'utf8'));
  const work = workFolder(opt, name);
  let server, chrome, ws;
  const report = (what, problems) => {
    if (problems.length) report.failed++;
    console.log((problems.length ? 'FAIL ' : 'PASS ') + what + (problems.length ? ': ' + problems.join('; ') : ''));
  };
  report.failed = 0;
  try {
    server = await serve(+opt.Port, site);
    chrome = launch(opt, work);
    const tab = await devtools(+opt.DebugPort, 'list', l => l.find(t => t.type === 'page'));
    let send;
    ({ ws, send } = await connect(tab.webSocketDebuggerUrl, 60000));
    await send('Page.enable');
    await send('Page.addScriptToEvaluateOnNewDocument', { source: stubs() + script });
    const js = async expression => (await send('Runtime.evaluate', { expression, returnByValue: true, awaitPromise: true })).result.value;
    await body({ send, js, apps, base, report });
  } catch (e) {
    report.failed++;
    console.log('FAIL ' + name + ' ran: ' + e.message);
  } finally {
    if (ws) ws.close();
    if (chrome) kill(chrome);
    if (server) kill(server);
    await discard(work);
  }
  process.exit(report.failed ? 1 : 0);
}
