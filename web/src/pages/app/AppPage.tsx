// An app's own page (<App>/index.html) and, for the apps with a Then version, the page that runs it as first
// restored (<App>/then.html): the shell its TeaVM program runs in. Each is static HTML, rendered from this file
// once per app when the site is built (vite/pages.ts), with no React on the page: boot.js (the site's shared
// runtime) builds the page around the app, and classes.js (then.js) is the app compiled with TeaVM.
// Keep this file free of CSS imports: the build reads it in Node.
import { renderToStaticMarkup } from 'react-dom/server';
import type { ReactElement } from 'react';
import { APPS, webp, type App } from '../../shared/catalog';
import { NO_QUIRKS, WATCH, moreParts, quirkItems, thenHint } from '../../runtime/title-card';
import { NowPostcard } from '../../runtime/now-postcard';
import { TitleHint } from '../../runtime/title-hint';
import { EarlyScript, RuntimeScript } from '../../shared/EarlyScript';
import { SITE, ShareTags } from '../../shared/ShareTags';

/**
 * What an app's <body> says besides data-app, for boot.js:
 *  - data-files: files its program reads, preloaded from its folder before main() runs
 *  - data-args: its program's arguments (FlappyBird's frame rate, as run.ps1 passes it)
 *  - data-args-page: main also gets the page's address, to build links that reopen it (a tune, a game by link)
 *  - data-own-layout: it places its windows itself, so boot.js does not center them (CircleSpawner, Windows)
 *  - data-shell: its program presses Windows keys, so boot.js plays a pretend Windows for them (Windows, WindowsE)
 *  - data-tab-title: the browser tab follows its window title (Clock)
 * Values are attribute values; an empty string is an attribute without a value.
 */
const BODY: Record<string, Record<string, string>> = {
  BibleDownloader: { 'data-args-page': '' },
  CircleSpawner: { 'data-own-layout': '', 'data-args-page': '' },
  Clock: { 'data-tab-title': '', 'data-args-page': '' },
  DinoGame: { 'data-args-page': '' },
  FlappyBird: { 'data-files': 'bg.jpg bird.png bottomPipe.png ground.jpg topPipe.png', 'data-args': '120', 'data-args-page': '' },
  GroupCreator: { 'data-args-page': '' },
  // NathaNOS: its own pictures, a jar of each app on its desktop (each naming today's app, Clock included), the
  // apps' icons, and the files those apps read from their own folder. Keep in step with web/nathanos/pom.xml.
  NathaNOS: {
    'data-files': [
      // Only the pictures its program opens: background.png (2.4 MB), NOS.png and transparent.png are in assets/ but never read.
      'assets/NathaNOS.png assets/background.jpg assets/clock.png assets/cursor.png',
      'assets/Clock.jar assets/CircleSpawner.jar assets/FlappyBird.jar assets/Minesweeper.jar assets/RubiksCube2D.jar assets/ScreenSaver.jar assets/SpriteFloatyStars.jar assets/StockChecker.jar assets/SynthesizerKeyboard.jar assets/UltimateTicTacToe.jar assets/GroupCreator.jar assets/MusicTheoryExpert.jar assets/NumberGuess.jar assets/SimpleAlgorithms.jar assets/TankGame.jar assets/BibleDownloader.jar assets/DinoGame.jar',
      'assets/BibleDownloader.png assets/CircleSpawner.png assets/DinoGame.png assets/FlappyBird.png assets/GroupCreator.png assets/Minesweeper.png assets/MusicTheoryExpert.png assets/NumberGuess.png assets/RubiksCube2D.png assets/ScreenSaver.png assets/SimpleAlgorithms.png assets/SpriteFloatyStars.png assets/StockChecker.png assets/SynthesizerKeyboard.png assets/TankGame.png assets/UltimateTicTacToe.png',
      'bg.jpg bird.png bottomPipe.png ground.jpg topPipe.png myStocks.txt stockCheck.csv',
    ].join(' '),
  },
  MusicTheoryExpert: { 'data-args-page': '' },
  NumberGuess: { 'data-args-page': '' },
  RubiksCube2D: { 'data-args-page': '' },
  SpriteFloatyStars: { 'data-args-page': '' },
  StockChecker: { 'data-files': 'myStocks.txt stockCheck.csv' },
  SynthesizerKeyboard: { 'data-args-page': '' },
  UltimateTicTacToe: { 'data-args-page': '' },
  Windows: { 'data-shell': '', 'data-own-layout': '' },
  WindowsE: { 'data-shell': '', 'data-args-page': '' },
};

/**
 * Fetched with the page, not after the runtime asks: the title screen waits unseen for apps.json (its name, hint and
 * Then | Now), and keeps room for today's page's story line (news.js and history.txt). Asked for late, after boot.js,
 * they arrived after the first frame on a slow phone and moved the card under the visitor's eyes.
 */
function Preloads({ story }: { story: boolean }) {
  return (
    <>
      <link rel="preload" href="../apps.json" as="fetch" crossOrigin="anonymous" />
      {story && <link rel="modulepreload" href="../assets/news.js" />}
      {story && <link rel="preload" href="../history.txt" as="fetch" crossOrigin="anonymous" />}
    </>
  );
}

/**
 * The title screen's picture, asked for with the page (and first among its files), so it is in by the time the
 * runtime opens the title screen. Not in frames (?embed: the home page's player, play.html) or with ?watch, which
 * open on the app itself. A script, ahead of the stylesheet so it need not wait for it, as a preload tag cannot say "unless".
 */
function TitlePicture({ app }: { app: App }) {
  const href = JSON.stringify('../' + webp(app.shot));
  return <script dangerouslySetInnerHTML={{ __html: 'if(!/[?&](embed|watch)(=|&|$)/.test(location.search)){var l=document.createElement("link");' +
    'l.rel="preload";l.as="image";l.fetchPriority="high";l.href=' + href + ';document.head.appendChild(l)}' }} />;
}

/**
 * The files the program reads (data-files), asked for with the page. The runtime fetches them at DOMContentLoaded,
 * which waits for the program (a deferred script) to arrive and run, so they used to start only then: one more wait
 * before Play. Its fetches pick these up (the same mode as apps.json's). Low priority, and after the program in the
 * head, so the stylesheets, the runtime and the title picture still come first.
 */
function DataFiles({ body }: { body?: Record<string, string> }) {
  const files = ((body && body['data-files']) || '').split(/\s+/).filter(Boolean);
  return <>{files.map(f => <link key={f} rel="preload" href={f} as="fetch" crossOrigin="anonymous" fetchPriority="low" />)}</>;
}

/** The page's head: its name, the link preview tags (with the app's card from web/cards.ps1), skins and programs. */
function AppHead({ app }: { app: App }) {
  const from = app.origin === 'original' ? 'Built from the original Java source' : 'Recovered from an old Java jar';
  const description = app.hint + ' ' + from + ' and playable in the browser.';
  return (
    <>
      <meta charSet="utf-8" />
      <meta name="viewport" content="width=device-width, initial-scale=1" />
      <title>{app.name}</title>
      <TitlePicture app={app} />
      <meta name="description" content={description} />
      <ShareTags title={app.name + ' | ' + SITE} description={description} url={'../' + app.id + '/index.html'}
        image={'../cards/' + app.id + '.jpg'} alt={app.name + ', running in the browser'} />
      <link rel="stylesheet" href="../shim.css" />
      <EarlyScript />
      <RuntimeScript src="../assets/boot.js" />
      <Preloads story />
      {/* Deferred, so it runs after the runtime module: TeaVM reads $rt_putStdoutCustom as it loads. */}
      <script defer src="classes.js" />
      <DataFiles body={BODY[app.id]} />
    </>
  );
}

/**
 * The body attributes of an app's Then page (web/then and web/then-nathanos compile its then.js): its program as
 * first restored needs fewer of them, and two of the apps printed to System.out then (data-console).
 */
const THEN_BODY: Record<string, Record<string, string>> = {
  CircleSpawner: { 'data-own-layout': '' },
  FlappyBird: BODY.FlappyBird,
  GroupCreator: { 'data-console': '' },
  // NathaNOS as first restored: its pictures, the jars on its desktop then, their icons and the files they read.
  NathaNOS: {
    'data-files': [
      // As above: NathaNOS.jpg (1 MB, the same bytes as NathaNOS.png) was never opened then either.
      'assets/NathaNOS.png assets/background.jpg assets/clock.png assets/cursor.png',
      'assets/Clock.jar assets/CircleSpawner.jar assets/FlappyBird.jar assets/Minesweeper.jar assets/RubiksCube2D.jar assets/ScreenSaver.jar assets/SpriteFloatyStars.jar assets/StockChecker.jar assets/SynthesizerKeyboard.jar assets/UltimateTicTacToe.jar assets/GroupCreator.jar assets/MusicTheoryExpert.jar assets/NumberGuess.jar assets/SimpleAlgorithms.jar assets/TankGame.jar',
      'assets/Minesweeper.png assets/NumberGuess.png assets/RubiksCube2D.png assets/StockChecker.png assets/SynthesizerKeyboard.png assets/UltimateTicTacToe.png',
      'bg.jpg bird.png bottomPipe.png ground.jpg topPipe.png myStocks.txt stockCheck.csv',
    ].join(' '),
  },
  SimpleAlgorithms: { 'data-console': '' },
  StockChecker: BODY.StockChecker,
  Windows: BODY.Windows,
  WindowsE: { 'data-shell': '' },
};

/** The head of an app's Then page. */
function ThenHead({ app }: { app: App }) {
  return (
    <>
      <meta charSet="utf-8" />
      <meta name="viewport" content="width=device-width, initial-scale=1" />
      <title>{app.name + ', as first restored'}</title>
      <meta name="description" content={app.name + ' as it was first restored in 2026: the recovered Java code with light bug fixes, before the later reworks, playable in the browser.'} />
      <link rel="stylesheet" href="../shim.css" />
      <EarlyScript />
      <RuntimeScript src="../assets/boot.js" />
      <Preloads story={false} />
      {/* The live card's known quirks (then-and-now.tsx quirks), in by the time it takes over from the early one. */}
      <link rel="preload" href="then-source/README.md" as="fetch" crossOrigin="anonymous" />
      <script defer src="then.js" />
      <DataFiles body={THEN_BODY[app.id]} />
    </>
  );
}

/**
 * Today's title card as it first shows (src/runtime/title-screen.tsx draws the live one): picture, category, name, a
 * Loading… Play, hint, the Watch link, and the room the stamp and More lines take, so a slow phone paints it with the stylesheets,
 * not after boot.js and React have run (vite/pages.ts lets the first frame go before boot.js, except on a trip). A
 * template, so frames and ?watch (which open on the app itself) and Run again never fetch its picture; the script
 * after it puts it in the page otherwise, before the first frame. The live card replaces it in one frame.
 */
function EarlyTitle({ app, quirks }: { app: App; quirks?: string[][] }) {
  const shot = '../' + webp(app.shot);
  // A Then page's card (then.html) has its README's known quirks where today's has the picture, and no Watch.
  const then = !!quirks;
  const card = renderToStaticMarkup(
    <div className={'shim-title' + (then ? ' then' : '')} id="shim-title-early" role="dialog" aria-label={then ? app.name + ', as first restored' : app.name} aria-busy="true">
      <div className="shim-title-card">
        <div className="shim-title-art">
          {quirks ? <><h2>Known quirks, from its README then</h2><ul>{(quirks.length ? quirks : [[NO_QUIRKS]]).map((parts, i) =>
            <li key={i}>{parts.map((p, j) => j % 2 ? <code key={j}>{p}</code> : p)}</li>)}</ul></> : <><img className="shim-title-tone" alt="" src={shot} /><img alt="" src={shot} /></>}
        </div>
        <div className="shim-title-text">
          <span className="shim-title-cat">{then ? 'As first restored' : app.cat[0].toUpperCase() + app.cat.slice(1)}</span>
          <h1>{app.name}</h1>
          <button type="button" className="shim-title-play" disabled>▶ Play</button>
          <span className="shim-title-press">or press any key</span>
          <TitleHint hint={then ? thenHint(app) : app.hint} />
          {then && <NowPostcard pic={'../' + webp(app.shot, true)} href={'../compare.html?app=' + app.id} />}
          <p className="shim-title-stamp" style={{ visibility: 'hidden' }}>{'New: playing it adds stamp 1 of ' + APPS.length + ' to your passport'}</p>
          {app.id === 'ScreenSaver' && !then && <p className="shim-title-saver" style={{ visibility: 'hidden' }}>Also this site’s screen saver, after 3 minutes away. Turn off</p>}
          {WATCH[app.id] && !then && <a className="shim-title-watch" href="?watch">Watch the computer play it first</a>}
          {!then && <div className="shim-title-install" aria-hidden="true" />}
          <details className="shim-title-more" style={{ visibility: 'hidden' }} aria-hidden="true"><summary>{'More: ' + moreParts(app, then)}</summary></details>
        </div>
        <span className="shim-meter shim-title-meter" />
        <pre className="shim-title-log" aria-hidden="true" />
      </div>
    </div>,
  ).replace(/^<link rel="preload"[^>]*>/, '');   // React's own preload for the picture: the head already asks for it
  // A press already counts on it (a click on the card, or a key): it reads Starting…, and the runtime starts the app once
  // its files are in (title-screen.tsx: oldjavaWanted on arrival, oldjavaPress after).
  return '<template id="shim-title-early-t">' + card + '</template><script>try{if(!(/[?&](embed|watch)(=|&|$)/.test(location.search)||' +
    'sessionStorage.getItem("oldjava.again")===' + JSON.stringify(app.id) + ')){' +
    'document.currentScript.before(document.getElementById("shim-title-early-t").content);' +
    'var c=document.getElementById("shim-title-early"),b=c.querySelector(".shim-title-play");' +
    'if(matchMedia("(pointer: coarse)").matches)c.querySelector(".shim-title-press").textContent="or tap anywhere";' +
    'var w=function(e){if(!c.isConnected||(e.type=="click"?e.target.closest("a"):/^(Tab|Shift|Control|Alt|Meta)$/.test(e.key)||' +
    '(e.target!=document.body&&!c.contains(e.target))))return;window.oldjavaWanted=1;c.classList.add("starting");b.textContent="Starting…";' +
    'window.oldjavaPress&&window.oldjavaPress(e)};c.addEventListener("click",w);document.addEventListener("keydown",w,true)}}catch(e){}</script>\n';
}

/**
 * An installed app's launch screen (src/runtime/title-launch.ts lifts it): the app's icon and name, on the page from
 * its first frame. shim.css shows it only where ?embed&full is the page itself, so no other page draws it or fetches
 * the icon for it (there the icon is the one the tab shows).
 */
function Launch({ app }: { app: App }) {
  return renderToStaticMarkup(
    <div id="shim-launch" role="status">
      <i style={{ backgroundImage: 'url(../icons/apps/' + app.id + '.svg)' }} />
      <b>{app.name}</b>
      <span />
    </div>,
  ) + '\n';
}

function page(head: ReactElement, body: Record<string, string>, inBody = ''): string {
  const attrs = Object.entries(body).map(([name, value]) => ' ' + name + (value ? '="' + value + '"' : '')).join('');
  return '<!doctype html>\n<html lang="en">\n<head>\n' + renderToStaticMarkup(head) + '\n</head>\n<body' + attrs + '>\n' + inBody + '</body>\n</html>\n';
}

/** The whole document for one app. */
export function appPage(app: App): string {
  return page(<AppHead app={app} />, { 'data-app': app.id, ...BODY[app.id] }, Launch({ app }) + EarlyTitle({ app }));
}

/** The whole document for an app's Then page; readme is its README as first restored (for the known quirks). */
export function thenPage(app: App, readme: string): string {
  return page(<ThenHead app={app} />, { 'data-app': app.id, 'data-then': '', ...THEN_BODY[app.id] }, EarlyTitle({ app, quirks: quirkItems(readme) }));
}
