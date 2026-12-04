// Runs every check of a built site with one command and prints one summary, with Node's built-ins only. A round's
// integrator used to run eleven commands from memory, each with its own ports and options: wiring.mjs, checks.ps1,
// smoke.ps1, offline.mjs, installs.mjs, ownmenu.mjs, appgrid.mjs, launch.mjs, recording.mjs, turn.ps1 and awake.ps1.
// (Round 92 added press.mjs after launch.mjs.) (Round 93 added shell.mjs after press.mjs.) This runs them in that order, one at a time, so all of them use the one -Port, -DebugPort and -ProfileRoot (each
// check stops its own server and Chrome by PID before the next starts). Each check's whole output goes to
// <ProfileRoot>/all-logs/<name>.log; the screen gets one PASS or FAIL line per check with its time, and under a FAIL
// the check's own FAIL lines. A check passes when it exits 0. Exits 1 when any check failed.
// The checks run as they do by hand, with their defaults (turn.ps1 with NumberGuess); the apps' self-checks write
// under <ProfileRoot>/checks, not the repo's out/. vitals.mjs and sitediff.mjs are measurements, not checks, and are
// not run. Build first (mvn -f web/pom.xml package), then from the repo root:
//   node web/all.mjs -Port 8107 -DebugPort 9307 -ProfileRoot C:\some\scratch   (no defaults for these three)
//   node web/all.mjs -Only wiring,installs -Port ...     only those
//   node web/all.mjs -Skip checks,smoke -Port ...        all but those
// shortcut: a check that hangs is not stopped (the checks carry their own waits), add a time limit if one ever does.
import { spawnSync } from 'node:child_process';
import { closeSync, mkdirSync, openSync, readFileSync } from 'node:fs';
import { join, resolve } from 'node:path';
import { here, options } from './harness.mjs';

const opt = options('all', { Only: '', Skip: '' }, '[-Only a,b] [-Skip a,b] ');
const root = resolve(opt.ProfileRoot), logs = join(root, 'all-logs');
const browser = ['-Site', resolve(opt.Site), '-Port', opt.Port, '-DebugPort', opt.DebugPort, '-ProfileRoot', root, '-Chrome', opt.Chrome];
const node = (name, args = browser) => [name, process.execPath, [join(here, name + '.mjs'), ...args]];
const pwsh = (name, args = browser) => [name, 'pwsh', ['-NoProfile', '-File', join(here, name + '.ps1'), ...args]];
const CHECKS = [node('wiring', []), pwsh('checks', ['-Out', join(root, 'checks')]), pwsh('smoke'), node('offline'), node('installs'),
  node('ownmenu'), node('appgrid'), node('launch'), node('press'), node('shell'), node('recording'), pwsh('turn'), pwsh('awake')];

const names = CHECKS.map(c => c[0]), list = s => s.split(',').map(x => x.trim()).filter(Boolean);
const only = list(opt.Only), skip = list(opt.Skip);
const unknown = [...only, ...skip].filter(n => !names.includes(n));
if (unknown.length) { console.error('No check named ' + unknown.join(', ') + '. The checks: ' + names.join(', ')); process.exit(2); }
const chosen = CHECKS.filter(([n]) => (!only.length || only.includes(n)) && !skip.includes(n));
if (!chosen.length) { console.error('-Only and -Skip leave no check to run.'); process.exit(2); }

mkdirSync(logs, { recursive: true });
const failed = [], total = Date.now();
for (const [name, exe, args] of chosen) {
  const log = join(logs, name + '.log'), out = openSync(log, 'w'), t = Date.now();
  const run = spawnSync(exe, args, { stdio: ['ignore', out, out] });
  closeSync(out);
  const ok = run.status === 0;
  console.log((ok ? 'PASS ' : 'FAIL ') + name.padEnd(10) + ((Date.now() - t) / 1000).toFixed(0).padStart(5) + ' s' +
    (ok ? '' : '  ' + (run.error ? run.error.message : 'exit ' + run.status) + ', see ' + log));
  if (ok) continue;
  failed.push(name);
  for (const line of new Set(readFileSync(log, 'utf8').split(/\r?\n/).filter(l => /^FAIL\b/.test(l)))) console.log('     ' + line);
}
console.log((failed.length ? 'FAILED: ' + failed.join(', ') : 'Passed: ' + chosen.map(c => c[0]).join(', ')) + ' in ' +
  ((Date.now() - total) / 60000).toFixed(1) + ' min. Logs: ' + logs);
process.exit(failed.length ? 1 : 0);
