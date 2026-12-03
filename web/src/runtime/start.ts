import { clipMode, embedded } from './skin';
import { keepOffline, toolbar } from './install';
import { centerWindows, stageEdge } from './stage';
import { followFrame, keepScreenFloor } from './screen-floor';
import { bringBack } from './pop-out';
import { replay, setReplay, startReplay } from './replay';
import { setPhotoDesk } from './photo-booth';
import { passport, stampOnPlay, stampToast } from './passport';
import { watchApp, watchWanted } from './watch';
import { saverHost } from './saver';
import { padInFrame, padInPlayer } from './touch-pad';
import { gamepads } from './gamepads';
import { appId, catalog } from './catalog';
import { programFile } from './then-and-now';
import { howToPlay, sourceFromHash } from './source-viewer';
import { exitScreen, inHomePlayer } from './exit-screen';
import { pretendWindows } from './pretend-windows';
import { AGAIN_KEY, followTitle } from './records';
import { clockFollows, clockOpen, clockPage } from './clock-follows';
import { titleScreen } from './title-screen';
import { preload } from './preload';
import { overlay, runAgain } from './ui/overlay';
import { launchDone, launching } from './title-launch';
import { showConsole } from './system-out';
import { playSound } from './sounds';
import { fitBand, whenShown } from './toolbar-more';
import { afterPaint } from './after-paint';



// The stage and its band. On an app page they go up in a task of their own just after the frame that shows the
// early title screen (it opens once apps.json has answered, title-screen.tsx), not at DOMContentLoaded: that waits
// for the app's program (classes.js) to arrive and run, so a slow phone showed the title screen without its band,
// then froze for the band's render and layout on top of the program's own start-up before its next frame. If the
// program comes first, DOMContentLoaded does it.
var staged = false;
function stage(isApp: boolean) {
  if (staged) return;
  staged = true;
  if (isApp && !embedded) document.documentElement.setAttribute('data-stage', '');
  if (!embedded) toolbar(isApp);
}

export function init() {
  if (document.body && document.body.hasAttribute('data-app')) catalog().then(function () {
    requestAnimationFrame(function () { setTimeout(function () { stage(true); fitBand(); gamepads(true); }); });   // fitted at once, as at load
  }, function () { /* DOMContentLoaded does it */ });
  document.addEventListener('DOMContentLoaded', function () {
    var body = document.body;
    var isApp = body.hasAttribute('data-app');
    stage(isApp);
    // The player's iframe leaves the toast to the home page around it, which hears the stamp too. An app page
    // shows only its own stamp; the home page shows any.
    if (!embedded) passport.onChange(function (id: string | null) { if (id && (!isApp || id === appId())) stampToast(id); });
    gamepads(isApp);
    if (!embedded) whenShown(clockFollows);   // a prerendered page must not take the bell from the one in view
    if (!isApp) return;
    if (!embedded) sourceFromHash();

    var desktop = document.createElement('div');
    desktop.id = 'desktop';
    // The app is the page's main content: a screen reader's landmarks jump straight to it, and borderless windows
    // (NathaNOS's full-screen desktop, a screen saver) are inside a landmark like the titled ones (role=dialog).
    desktop.setAttribute('role', 'main');
    desktop.setAttribute('aria-label', document.title);
    body.insertBefore(desktop, body.firstChild);
    // <body data-own-layout> (CircleSpawner): the app places its windows on the screen itself, and recentering
    // them as a group while a shape grows in, one window at a time, would slide the whole group about.
    if (!document.documentElement.hasAttribute('data-shot') && !body.hasAttribute('data-own-layout')) centerWindows(desktop);
    else if (embedded) keepScreenFloor(desktop);
    followFrame(desktop);
    if (body.hasAttribute('data-tab-title') && !embedded) followTitle(desktop);
    var saverMode = document.documentElement.hasAttribute('data-saver');
    if (embedded && window.parent !== window && !saverMode) padInPlayer();
    if (embedded && !saverMode && !clipMode && !document.documentElement.hasAttribute('data-shot')) padInFrame();
    if (body.hasAttribute('data-console')) {
      var out = showConsole();
      if (!embedded) stageEdge(out, '--out-h');
    }

    var files = (body.getAttribute('data-files') || '').split(/\s+/).filter(Boolean);
    var args = (body.getAttribute('data-args') || '').split(/\s+/).filter(Boolean);
    // <body data-args-page> (UltimateTicTacToe, SynthesizerKeyboard): main also gets the page's address, to build
    // links to itself (a game with a friend travels in ?game=, a recorded tune in ?tune=, see the apps' READMEs) and
    // to read what a link brought.
    if (body.hasAttribute('data-args-page')) args.push(location.href);
    var extras = !document.documentElement.hasAttribute('data-shot') && !saverMode;
    var again = null;
    try {
      again = sessionStorage.getItem(AGAIN_KEY);
      sessionStorage.removeItem(AGAIN_KEY);
    } catch (e) { /* no Run again shortcut */ }
    // The player's iframe starts at once (the visitor's click on the home page started it).
    var watch = extras && watchWanted();
    var title = extras && !embedded && !watch && again !== appId() && typeof main === 'function' ? titleScreen(files) : null;
    // Prerendered (instant open): the page had its own copy of sessionStorage until it is opened, so the shortcut is
    // read again then, both to clear it (the copy's removal is gone) and because a link that skips the title screen
    // (clockbar's Clock chip) may have set it with the click, after this page had loaded.
    if (document.prerendering) document.addEventListener('prerenderingchange', function () {
      try {
        if (sessionStorage.getItem(AGAIN_KEY) !== appId()) return;
        sessionStorage.removeItem(AGAIN_KEY);
      } catch (e) { return; }
      if (title) title.skip();
    }, { once: true });
    var loading = !title && files.length && !launching() ? overlay('Loading...') : null;   // an installed app's launch screen says it
    var shell = body.hasAttribute('data-shell') ? pretendWindows() : null;
    window.__shimExited = function (msg) {
      bringBack();   // the app closed in its own window: its exit screen shows on the page
      if (saverMode) { var host = saverHost(); if (host) host.wake(); return; }   // the mouse moved: back to the page
      function show() { if (extras) exitScreen(msg); else overlay(msg, 'Run again'); }
      if (!shell || !shell.holdExit(show)) show();
    };

    function start() {
      // TeaVM hands main's outcome to this callback. System.exit unwinds the calling thread with an error
      // (web.rt.Exit); from main itself (Windows, which has no window) that is the end of the program, not a crash.
      launchDone();   // before main: it only watches for the first window, and a main that throws must not leave it up
      main(args, function (result) {
        if (result instanceof Error && !/System\.exit$/.test(String(result))) throw result;
      });
      if (extras && !embedded) playSound('start');   // in the player, the home page plays it when it swaps an app in
      if (extras && !embedded) howToPlay();
      // Recorded only where a Replay button is in reach while the app runs: its own page (the toolbar) and the home
      // page's player (its bar). An installed app's window and every other frame (play.html, Then and now, Side by
      // side, another site's page) had only the exit screen's clip to show for it, at about half a slow phone's
      // main thread and two video encoders for as long as the app ran. A preview clip (clips.ps1) is the recording.
      var reach = !embedded || clipMode || inHomePlayer();
      var record = function () { if (extras && !shell && !replay && reach) setReplay(startReplay(desktop)); };
      // While the computer plays, replay waits for the visitor to take over: drawing the demo cost a slow phone a sixth of its time.
      if (watch) watchApp(desktop, record); else if (extras) stampOnPlay();
      if (!watch || clipMode) record();   // a preview clip (clips.ps1) records the computer playing
      if (extras && !shell) {   // the photo booth draws the app's windows (pretend Windows is drawn by the page)
        setPhotoDesk(desktop);
        document.documentElement.setAttribute('data-photo', '');
        if (embedded && window.parent !== window) window.parent.postMessage({ oldjavaPhoto: true }, location.origin);
      }
      if (clockPage() && !saverMode) clockOpen();
    }
    Promise.all(files.map(function (f) {
      return title ? preload(f).then(function () { title!.loaded(f); }) : preload(f);
    })).then(function () {
      if (loading) loading.remove();
      if (typeof main !== 'function') {
        // A visitor's download failed (a dropped or slow connection), so say so and offer a retry; a local
        // checkout that was never built gets the same box, with the build hint in the console.
        console.warn(programFile() + ' did not load. Building the site yourself? Run Maven first (see web/README.md).');
        launchDone(true);
        overlay('This app did not finish downloading. Check your connection, then try again.', 'Try again');
        window.addEventListener('online', runAgain, { once: true });   // the connection came back: try by itself
        return;
      }
      // Play paints its press (the title screen starts leaving) first, then the app's main runs: on a slow phone
      // main and its first timer held that paint for 0.4 to 1 s.
      if (title) title.ready(function () { afterPaint(start); }); else whenShown(start);   // no app runs unseen in a prerendered page
      keepOffline();   // only now: installing the worker downloads the whole build
    });
  });
}
