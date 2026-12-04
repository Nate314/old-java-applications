// Draws each app's own icon in the arcade icon's look (public/icons/icon.svg: the purple tile, the magenta monitor
// with scanlines and its stand), with a glyph for the app on the screen where the arcade has its coffee cup. Writes
// public/icons/apps/<App>.svg and, with headless Chrome, <App>-512.png and <App>-maskable-512.png (full bleed, the
// art inside the safe zone), which each app's manifest names (vite/pages.ts). Node's built-ins only. From the repo root:
//   node web/icons.mjs --profile-root C:\some\scratch            (Chrome's throwaway profile goes there)
//   node web/icons.mjs --svg-only                                (no Chrome: the SVGs alone)
import { execFileSync } from 'node:child_process';
import { mkdirSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';

const web = dirname(fileURLToPath(import.meta.url));
const out = join(web, 'public/icons/apps');
const arg = name => { const i = process.argv.indexOf(name); return i < 0 ? null : process.argv[i + 1]; };
const svgOnly = process.argv.includes('--svg-only');
const profileRoot = arg('--profile-root');
const chrome = arg('--chrome') || join(process.env.ProgramFiles || '', 'Google/Chrome/Application/chrome.exe');
if (!svgOnly && !profileRoot) throw new Error('--profile-root is required (no default: keep Chrome profiles in your own scratch folder)');

// Each glyph is drawn about the screen's center, within about 80 px of it (drawn 1.25 times as big): c is stroked cyan, m magenta, and cf and
// mf are filled shapes in those colors.
const GLYPHS = {
  Minesweeper: { c: '<circle r="34"/><path d="M-64 0H-46M46 0H64M0-64V-46M0 46V64M-45-45l12 12M33 33l12 12M45-45l-12 12M-33 33l-12 12"/>', mf: '<circle cx="-11" cy="-11" r="9"/>' },
  FlappyBird: { c: '<ellipse cx="-8" rx="48" ry="38"/>', cf: '<circle cx="12" cy="-12" r="8"/>', m: '<path d="M40-8l36 12l-36 12M-38 6q18 24 36 0"/>' },
  DinoGame: { c: '<path d="M0 58V-62M0 12H-36V-24M0-6H36V-40"/>', m: '<path d="M-78 66H78"/>' },
  NathaNOS: { c: '<rect x="-72" y="-62" width="144" height="100" rx="10"/><path d="M-72-32H72"/>', m: '<path d="M-72 66H72"/>', mf: '<circle cx="-50" cy="-47" r="6"/>' },
  UltimateTicTacToe: { c: '<path d="M-24-70V70M24-70V70M-70-24H70M-70 24H70"/>', m: '<path d="M-12-12L12 12M12-12L-12 12"/><circle cx="48" cy="-48" r="12"/>' },
  RubiksCube2D: { c: '<rect x="-64" y="-64" width="128" height="128" rx="12"/><path d="M-21-64V64M21-64V64M-64-21H64M-64 21H64"/>', mf: '<rect x="-13" y="-13" width="26" height="26" rx="3"/><rect x="29" y="-55" width="26" height="26" rx="3"/>' },
  SynthesizerKeyboard: { c: '<rect x="-78" y="-56" width="156" height="116" rx="10"/><path d="M-39 14V60M0 14V60M39 14V60"/>', mf: '<rect x="-49" y="-56" width="20" height="62" rx="4"/><rect x="-10" y="-56" width="20" height="62" rx="4"/><rect x="29" y="-56" width="20" height="62" rx="4"/>' },
  Clock: { c: '<circle r="64"/><path d="M0 0V-40"/>', m: '<path d="M0 0L28 18"/>' },
  SpriteFloatyStars: { c: '<path d="M-8-56L6.3-16.2L48.5-14.9L15.1 10.9L26.9 51.5L-8 27.7L-42.9 51.5L-31.1 10.9L-64.5-14.9L-22.3-16.2Z"/>', m: '<path d="M58-70V-38M42-54H74"/>' },
  NumberGuess: { c: '<path d="M-32-30a32 32 0 1 1 48 28c-10 6-16 12-16 26"/>', mf: '<circle cy="58" r="10"/>' },
  TankGame: { c: '<rect x="-64" y="6" width="128" height="46" rx="18"/><rect x="-32" y="-34" width="56" height="40" rx="10"/>', m: '<path d="M24-16H78"/>' },
  MusicTheoryExpert: { c: '<path d="M-26 40V-50L48-66V24"/>', cf: '<ellipse cx="-44" cy="42" rx="19" ry="15"/><ellipse cx="30" cy="26" rx="19" ry="15"/>', m: '<path d="M-26-22L48-38"/>' },
  CircleSpawner: { c: '<circle r="66"/><circle r="38"/>', mf: '<circle r="13"/>' },
  ScreenSaver: { c: '<path d="M-78-14q19.5-64 39 0t39 0t39 0t39 0"/>', m: '<path d="M-78 34q19.5-52 39 0t39 0t39 0t39 0"/>' },
  Windows: { c: '<rect x="-66" y="-66" width="58" height="58" rx="8"/><rect x="8" y="-66" width="58" height="58" rx="8"/><rect x="-66" y="8" width="58" height="58" rx="8"/>', m: '<rect x="8" y="8" width="58" height="58" rx="8"/>' },
  WindowsE: { c: '<path d="M-72-50h48l16 18h80v88h-144z"/>', m: '<path d="M-72-4H72"/>' },
  BibleDownloader: { c: '<path d="M0-44c-24-14-52-14-78-4v94c26-10 54-10 78 4c24-14 52-14 78-4v-94c-26-10-54-10-78 4zM0-44V50"/>', m: '<path d="M26-24q14-8 30-6M26 4q14-8 30-6"/>' },
  StockChecker: { c: '<path d="M-72-62V60H76"/>', m: '<path d="M-50 34L-18-6L10 16L58-44M34-44H58V-20"/>' },
  GroupCreator: { c: '<circle cy="-40" r="24"/><circle cx="-46" cy="36" r="24"/>', m: '<circle cx="46" cy="36" r="24"/>' },
  SimpleAlgorithms: { c: '<path d="M-54 60V24M-18 60V-8M54 60V-64"/>', m: '<path d="M18 60V-36"/>' },
};

function svg(id, maskable, size) {
  const g = GLYPHS[id];
  if (!g) throw new Error(id + ': no glyph in web/icons.mjs GLYPHS');
  const art = `<rect x="72" y="84" width="368" height="282" rx="44" fill="#0b0620" stroke="#ff2bd6" stroke-width="14" filter="url(#glow)"/>
  <rect x="86" y="98" width="340" height="254" rx="32" fill="url(#scan)"/>
  <g transform="translate(256 225) scale(1.25)" stroke-linecap="round" stroke-linejoin="round" filter="url(#glow)">
    <g fill="none" stroke="#00e5ff" stroke-width="13">${g.c || ''}</g>
    <g fill="#00e5ff">${g.cf || ''}</g>
    <g fill="none" stroke="#ff2bd6" stroke-width="10">${g.m || ''}</g>
    <g fill="#ff2bd6">${g.mf || ''}</g>
  </g>
  <rect x="216" y="378" width="80" height="26" rx="6" fill="#ff2bd6"/>
  <rect x="156" y="404" width="200" height="24" rx="12" fill="#00e5ff"/>`;
  return `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 512 512"${size ? ` width="${size}" height="${size}"` : ''}>
  <defs>
    <filter id="glow" x="-20%" y="-20%" width="140%" height="140%">
      <feGaussianBlur stdDeviation="7" result="b"/>
      <feMerge><feMergeNode in="b"/><feMergeNode in="SourceGraphic"/></feMerge>
    </filter>
    <pattern id="scan" width="8" height="8" patternUnits="userSpaceOnUse">
      <rect width="8" height="3" fill="#ffffff" opacity="0.07"/>
    </pattern>
  </defs>
  <rect width="512" height="512"${maskable ? '' : ' rx="104"'} fill="#170a2e"/>
  ${maskable ? `<g transform="translate(256 256) scale(0.62) translate(-256 -256)">${art}</g>` : art}
</svg>
`;
}

const ids = JSON.parse(readFileSync(join(web, 'src/shared/apps.json'), 'utf8')).map(a => a.id);
const scratch = profileRoot && join(profileRoot, 'oldjava-icons-' + process.pid);
mkdirSync(out, { recursive: true });
if (scratch) mkdirSync(scratch, { recursive: true });
try {
  for (const id of ids) {
    writeFileSync(join(out, id + '.svg'), svg(id, false));
    if (svgOnly) continue;
    for (const maskable of [false, true]) {
      const source = join(scratch, 'icon.svg');
      writeFileSync(source, svg(id, maskable, 512));
      execFileSync(chrome, ['--headless', '--disable-gpu', '--hide-scrollbars', '--user-data-dir=' + join(scratch, 'profile'),
        '--default-background-color=00000000', '--force-device-scale-factor=1', '--window-size=512,512',
        '--screenshot=' + join(out, id + (maskable ? '-maskable' : '') + '-512.png'), pathToFileURL(source).href], { stdio: 'ignore' });
    }
    console.log(id);
  }
} finally {
  if (scratch) rmSync(scratch, { recursive: true, force: true });
}
