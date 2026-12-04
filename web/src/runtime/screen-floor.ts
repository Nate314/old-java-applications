import { askRestart, restart, wasTouched } from './start-again';

// ---- screen floor: ?embed&full in a frame smaller than an old screen ----
// These apps were made for screens of 640 x 480 and up, and many size their windows from the screen they are
// given (the shim reports #desktop as the screen). ?embed&full is an app page put straight into someone else's
// page, so its screen was whatever frame that page drew: in a 320 x 240 or 400 x 300 frame apps switched to
// their narrow phone layouts in a landscape frame (Number Guess, Bible Downloader), cut their text, or (Circle
// Spawner) left out their shape and hung their window past the frame's edge. Here #desktop becomes a pretend
// screen whose long side is at least FLOOR_LONG and short side at least FLOOR_SHORT, in the frame's shape,
// drawn scaled down into the frame, so the app lays out as on a small desktop and all of it shows. A phone-
// shaped frame (360 x 640) is left alone, so apps keep their upright phone layouts there. The site's own
// frames already keep a big enough screen their own way (play.html at least 640 x 520, the home page's
// player at least 900 x 520, or a phone's own screen on purpose), so plain ?embed, app pages and a popped-out
// desktop are unchanged. The pretend Windows pages (<body data-shell>) were left out too until round 93, because
// their shell is drawn on the page, outside #desktop. That left them with no screen of their own: nothing kept
// Windows' keys on a turned phone (keepScreenFloor) and nothing drew WindowsE clear of the Start again question.
// They get the screen every app gets now, and the shell's layer keeps to the same room (shim.css, .shim-shell).
const FLOOR_LONG = 640;

const FLOOR_SHORT = 360;

export interface Floor {
  /** How far the pretend screen is scaled down into the frame (1: the frame is the screen). */
  k: number;
  /** The transform that fits it to the frame, put before any other on #desktop ('' when k is 1). */
  fit: string;
}

// The Start again question (start-again.tsx) is put beside the app, not under it, when that leaves the app drawn
// bigger: a column this wide (shim.css, :root[data-ask-side]) at the right of a frame wider than tall and at least
// SIDE_MIN tall. UNDER is about what the question takes as a row at the bottom; the choice is made from these two
// fixed numbers, not from the question as measured, so the form it is in now never sways the choice.
const SIDE = 176, SIDE_MIN = 300, UNDER = 80;

// The width the screen would have now were it not held (0: it is not held, #desktop's own width is the one).
let unheldWidth = 0;

/**
 * Sizes #desktop to the pretend screen for the frame's size now. `held` ([width, height]) is a screen to keep at
 * that size whatever the frame's is now (keepScreenFloor), drawn scaled down into the frame when it is bigger.
 * `content` ([width, height] in the screen's own pixels) is the size of what the app shows, centered on the screen
 * (stage.ts centerWindows); without it the whole screen is what must stay clear of the Start again question.
 */
export function screenFloor(desktop: HTMLElement, held?: number[] | null, content?: number[] | null): Floor {
  var html = document.documentElement;
  var on = desktop.ownerDocument === document && html.hasAttribute('data-full');
  if (!on) { html.removeAttribute('data-ask-side'); return unfloored(desktop); }   // before reading the frame's size, which lays the page out
  var px = function (name: string) { return parseFloat(html.style.getPropertyValue(name)) || 0; };
  // Above the frame's own controller (padInFrame), and under an installed app's menu strip (shim.css moves #desktop's top).
  var fw = innerWidth, fh = innerHeight - px('--pad-h') - desktop.offsetTop;
  // The Start again question (start-again.tsx) keeps the bottom --ask-h of the frame while it is up, or a column
  // at its right. The screen stays the size it was (so no app lays out again, and followFrame reads the same shape).
  var ask = Math.max(0, px('--ask-h') - px('--pad-h'));
  var big = fw > 0 && fh > 0 ? Math.max(1, FLOOR_LONG / Math.max(fw, fh), FLOOR_SHORT / Math.min(fw, fh)) : 1;
  var s = desktop.style;
  var w = Math.round(fw * big), h = Math.round(fh * big);
  unheldWidth = held ? w : 0;
  if (held) { w = held[0]; h = held[1]; }
  var k = Math.min(1, fw / w, fh / h);
  // What must stay clear of the question, as the frame would draw it with no question up: only that is made
  // smaller, and only as far as it reaches into the question's place. Fitting the whole screen above the question
  // (round 89) shrank an app that filled a tenth of a turned phone's screen all the same, to 158 px wide at worst.
  var cw = (content ? content[0] : w) * k, ch = (content ? content[1] : h) * k;
  var side = ask > 0 && fw > fh && fh >= SIDE_MIN && Math.min(1, (fw - SIDE) / cw) > Math.min(1, (fh - UNDER) / ch);
  html.toggleAttribute('data-ask-side', side);
  if (side) {
    var q = document.querySelector<HTMLElement>('.shim-toast.stay');   // as it is now, beside: a phone's rounded corner or notch can move it in
    var roomW = Math.max(1, fw - (q ? Math.ceil(parseFloat(getComputedStyle(q).right) + q.offsetWidth + 8) : SIDE)), roomH = fh;
  } else { roomW = fw; roomH = Math.max(1, fh - ask); }
  if (w === fw && h === fh && !ask) return unfloored(desktop);
  k *= Math.min(1, roomW / cw, roomH / ch);
  s.right = s.bottom = 'auto';
  s.width = w + 'px';
  s.height = h + 'px';
  // About #desktop's center, the transform origin centerWindows also uses: its center lands on the room's.
  return { k: k, fit: 'translate(' + (roomW - w) / 2 + 'px, ' + (roomH - h) / 2 + 'px) scale(' + k + ')' };
}

// These apps pick a phone or a desktop layout once, from the screen they start on, so a resized frame only scaled
// what they had drawn: a phone turned upright kept the desktop layout at half size. A frame whose screen (#desktop,
// floored above) has crossed the line most of them draw between the two starts the app again, at its new size.
const PHONE = 600;

/** ?embed&full: once a resize has settled, starts the app again if its screen went from phone to desktop or back. */
export function followFrame(desktop: HTMLElement) {
  if (!document.documentElement.hasAttribute('data-full')) return;
  var timer = 0;
  var read = function () { return (unheldWidth || desktop.clientWidth) < PHONE; };   // the frame's shape, not a held screen's
  // Read now, as the app is about to (its screen was floored just above): read a frame later, a resize while the
  // page was still loading, or in a tab not being drawn, went unseen and left the wrong shape as the first one.
  var phone = read();
  addEventListener('resize', function () {
    clearTimeout(timer);
    timer = window.setTimeout(function () {
      var crossed = read() !== phone;
      // A restart loses what is in play (saved files are kept), so only an app nobody has touched since it started
      // restarts by itself. A touched one is asked, and goes on scaled to fit until the visitor says so; back in
      // its first shape, the question goes.
      if (crossed && !wasTouched()) restart();
      else askRestart('shape', crossed);
    }, 400);
  });
}

function unfloored(desktop: HTMLElement): Floor {
  var s = desktop.style;
  s.width = s.height = s.right = s.bottom = '';
  return { k: 1, fit: '' };
}

/**
 * For apps that place their own windows (no centerWindows): keep the pretend screen fitted to the frame.
 * Such an app (Circle Spawner) puts each window at a place it works out from the screen, once. When the frame then
 * changed shape (a phone turned mid-play, a browser window made smaller), the screen changed with it and the windows
 * stayed where they were: the ones placed low on an upright phone hung past the bottom of the same phone on its
 * side, out of reach. So once the app has a window up, the screen stays the size those windows were placed on,
 * drawn smaller when the frame no longer holds it, until the app starts again (followFrame).
 */
export function keepScreenFloor(desktop: HTMLElement) {
  var held: number[] | null = null;
  function fit() {
    var f = screenFloor(desktop, held);
    desktop.style.transform = f.fit;
    window.__shimScale = f.k;   // the shim divides mouse positions by it
  }
  fit();
  // The app's first window: from here the screen is the one its windows are placed on.
  if (document.documentElement.hasAttribute('data-full') && window.MutationObserver) {
    var first = new MutationObserver(function () {
      first.disconnect();
      held = [desktop.clientWidth, desktop.clientHeight];
    });
    first.observe(desktop, { childList: true });
  }
  addEventListener('resize', fit);
  addEventListener('shimfloor', fit);   // start-again.tsx: the question came or went
}
