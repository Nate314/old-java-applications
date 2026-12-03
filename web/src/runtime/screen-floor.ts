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
// player at least 900 x 520, or a phone's own screen on purpose), so plain ?embed, app pages, a popped-out
// desktop and the pretend Windows pages (their shell is drawn on the page, outside #desktop) are unchanged.
const FLOOR_LONG = 640;

const FLOOR_SHORT = 360;

export interface Floor {
  /** How far the pretend screen is scaled down into the frame (1: the frame is the screen). */
  k: number;
  /** The transform that fits it to the frame, put before any other on #desktop ('' when k is 1). */
  fit: string;
}

/** Sizes #desktop to the pretend screen for the frame's size now. */
export function screenFloor(desktop: HTMLElement): Floor {
  var html = document.documentElement;
  var on = desktop.ownerDocument === document && html.hasAttribute('data-full') && !document.body.hasAttribute('data-shell');
  if (!on) return unfloored(desktop);   // before reading the frame's size, which lays the page out
  var px = function (name: string) { return parseFloat(html.style.getPropertyValue(name)) || 0; };
  // Above the frame's own controller (padInFrame), and under an installed app's menu strip (shim.css moves #desktop's top).
  var fw = innerWidth, fh = innerHeight - px('--pad-h') - desktop.offsetTop;
  // The Start again question (start-again.tsx) keeps the bottom --ask-h of the frame while it is up. The screen
  // stays the size it was (so no app lays out again, and followFrame reads the same shape): it is drawn smaller, above the question.
  var room = Math.max(1, fh - Math.max(0, px('--ask-h') - px('--pad-h')));
  var big = fw > 0 && fh > 0 ? Math.max(1, FLOOR_LONG / Math.max(fw, fh), FLOOR_SHORT / Math.min(fw, fh)) : 1;
  var s = desktop.style;
  if (big === 1 && room === fh) return unfloored(desktop);
  var w = Math.round(fw * big), h = Math.round(fh * big), k = Math.min(fw / w, room / h);
  s.right = s.bottom = 'auto';
  s.width = w + 'px';
  s.height = h + 'px';
  // About #desktop's center, the transform origin centerWindows also uses: its center lands on the room's.
  return { k: k, fit: 'translate(' + (fw - w) / 2 + 'px, ' + (room - h) / 2 + 'px) scale(' + k + ')' };
}

// These apps pick a phone or a desktop layout once, from the screen they start on, so a resized frame only scaled
// what they had drawn: a phone turned upright kept the desktop layout at half size. A frame whose screen (#desktop,
// floored above) has crossed the line most of them draw between the two starts the app again, at its new size.
const PHONE = 600;

/** ?embed&full: once a resize has settled, starts the app again if its screen went from phone to desktop or back. */
export function followFrame(desktop: HTMLElement) {
  if (!document.documentElement.hasAttribute('data-full')) return;
  var timer = 0;
  var read = function () { return desktop.clientWidth < PHONE; };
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

/** For apps that place their own windows (no centerWindows): keep the pretend screen fitted to the frame. */
export function keepScreenFloor(desktop: HTMLElement) {
  function fit() {
    var f = screenFloor(desktop);
    desktop.style.transform = f.fit;
    window.__shimScale = f.k;   // the shim divides mouse positions by it
  }
  fit();
  addEventListener('resize', fit);
  addEventListener('shimfloor', fit);   // start-again.tsx: the question came or went
}
