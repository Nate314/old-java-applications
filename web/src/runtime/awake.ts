import { real } from './slow-mo';
import { paintWatch } from './painted';
import { appId } from './catalog';
import { SAVER_SKIP } from './saver';

// ---- The screen stays on while the app on it is moving ----
// A phone dims its screen about half a minute after the last touch and then locks, and a laptop does the same a few
// minutes later. A video player asks the device to wait while it plays; these apps never did. So Clock as an
// installed app on a nightstand went dark, Screen Saver was put out by the device's own, and a game played with a
// controller or watched while the computer plays dimmed mid-game (a device does not count a controller's buttons
// as someone being there). Now an app that is the page itself (an installed app, or the app's own page) holds a
// screen wake lock while both are true:
//   - it is drawing: the shim drew on a canvas in the last MOVING ms (painted.ts), so a finished game, a still
//     board or an app that has exited lets the screen rest;
//   - someone is there: a press or key (a controller's and the on-screen keys' included) in the last PRESENT ms,
//     so a game left running does not keep a phone lit in a pocket all day. The apps made to be watched without
//     touching them (the ones the site's own screen saver leaves alone, SAVER_SKIP) skip this one.
// The browser lets go of the lock by itself when the page is hidden, and the next look asks again once the app
// draws in view. A browser without the Screen Wake Lock API, or one that says no (battery saver), is as before.
// shortcut: an app in a frame (the home page's player, play.html) asks for nothing, upgrade if visitors play there with a controller
const MOVING = 30000;

const PRESENT = 600000;

const EVERY = 5000;

export function init() {
  if (!('wakeLock' in navigator) || window.parent !== window) return;
  var drew = paintWatch(), movedAt = -Infinity, touchedAt = real.now();   // opening the page counts as being there
  var lock: WakeLockSentinel | null = null, asking = false;
  var touch = function () { touchedAt = real.now(); };
  ['pointerdown', 'mousedown', 'keydown'].forEach(function (type) { addEventListener(type, touch, true); });
  real.setInterval(function () {
    var now = real.now();
    if (drew()) movedAt = now;
    var on = !document.hidden && now - movedAt < MOVING && (now - touchedAt < PRESENT || SAVER_SKIP[appId() || ''] === true);
    if (!on) {
      if (lock) lock.release().catch(function () { /* already let go */ });
      lock = null;
    } else if (!lock && !asking) {
      asking = true;
      navigator.wakeLock.request('screen').then(function (l) {
        lock = l;
        l.addEventListener('release', function () { if (lock === l) lock = null; });   // the browser's own: the page was hidden
      }, function () { /* not allowed now: the next look asks again */ }).then(function () { asking = false; });
    }
  }, EVERY);
}
