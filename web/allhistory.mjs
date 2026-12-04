// allhistory.mjs: writes web/public/history-all.txt, every commit the project ever had, for the story's
// "Changes to each app's folder" panel. master holds each run as one squashed commit, so history.txt (git log
// of the checkout, written by the build) has lost the commits inside; they survive as the pull requests' heads.
//
//   node web/allhistory.mjs [-Open <PR number>]...
//
// It fetches every pull request's head, takes the commits of the merged ones, of each -Open one and of HEAD
// (merges left out), and writes them in history.txt's format: "@@<commit time> <subject>", then the top-level
// folders the commit changed. Before them comes one "##<title>" line per pull request covered: the panel drops a
// history.txt commit with that subject, because it is that pull request squashed. Run it before a run's wrap-up
// pull request is merged (name it with -Open), and commit the file. Needs git and gh.
import { execFileSync } from 'node:child_process';
import { writeFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const repo = join(dirname(fileURLToPath(import.meta.url)), '..');
const run = (cmd, args) => execFileSync(cmd, args, { cwd: repo, encoding: 'utf8', maxBuffer: 1 << 28 });

const open = process.argv.slice(2).filter((a, i, all) => all[i - 1] === '-Open');
run('git', ['fetch', '-q', 'origin', '+refs/pull/*/head:refs/remotes/pr/*']);
const prs = JSON.parse(run('gh', ['pr', 'list', '--state', 'all', '--limit', '1000', '--json', 'number,title,state']))
  .filter(p => p.state === 'MERGED' || open.includes(String(p.number)))
  .sort((a, b) => a.number - b.number);
if (!prs.length) throw new Error('gh listed no merged pull requests');

const log = run('git', ['log', '--no-merges', '--format=@@%ct %s', '--name-only', 'HEAD', ...prs.map(p => 'refs/remotes/pr/' + p.number)]);
const out = prs.map(p => '##' + p.title);
// A covered pull request's own squashed commit ("<title> (#N)" on master, an ancestor of HEAD) is left out: its commits stand for it.
const covered = new Set(prs.map(p => String(p.number)));
let seen = null, commits = 0;
for (const line of log.split(/\r?\n/)) {
  if (!line.trim()) continue;
  if (line.startsWith('@@')) {
    const squash = /\(#(\d+)\)$/.exec(line);
    seen = squash && covered.has(squash[1]) ? null : new Set();
    if (seen) { out.push(line); commits++; }
    continue;
  }
  const top = line.split('/')[0];
  if (seen && !seen.has(top)) { seen.add(top); out.push(top); }
}
writeFileSync(join(repo, 'web/public/history-all.txt'), out.join('\n') + '\n');
console.log(`history-all.txt: ${commits} commits from ${prs.length} pull requests and HEAD`);
