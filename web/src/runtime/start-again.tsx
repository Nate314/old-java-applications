import { CHROME, floatToast } from './passport';

// ---- Start again: the one question an installed app asks ----
// An app page that is the whole window (?embed&full) has two reasons to start again: its screen crossed the phone
// line (screen-floor.ts followFrame) and a newer build is on the device (launch-newer.tsx). An app nobody has
// touched just restarts. A touched one is asked, since a restart ends what is in play. The two used to ask with a
// toast each, and the site shows one toast at a time, so one question replaced the other, and either was gone after
// the toast's 9 seconds: a phone turned mid-game then stayed in the wrong layout, scaled, with nothing left to press.
// Now there is one question for both reasons. It stays until it is answered, closed, or no longer true (the phone
// was turned back), in a place of its own (shim.css .shim-toast.stay), so the site's other toasts leave it be.
// That place is the bottom of the window, where four apps keep their controls (the piano's keys, Number Guess's
// SUBMIT), so while the question is up the app is drawn above it (--ask-h, screen-floor.ts screenFloor), or the
// question moves to the right of a wide screen when the app is drawn bigger that way (data-ask-side, set there).

let touched = false;
// mousedown, keydown: a controller's, the on-screen keys'. A press on the site's own parts (the menu tab and its
// panel, this question) is no touch on the app.
['pointerdown', 'mousedown', 'keydown'].forEach(function (type) {
  addEventListener(type, function (e) {
    if (!(e.target instanceof Element && e.target.closest(CHROME))) touched = true;
  }, true);
});

/** Whether the visitor has pressed anything on this page since it loaded: from then on a restart could lose something. */
export const wasTouched = () => touched;

export const restart = () => location.reload();

type Why = 'shape' | 'newer';

const why = new Set<Why>();

let ask: ReturnType<typeof floatToast> | null = null;

/** Keeps --ask-h at the height the question takes from the bottom of the window (0 once it is gone, however it went). */
function keepRoom() {
  const el = document.querySelector<HTMLElement>('.shim-toast.stay');
  if (!el || !window.ResizeObserver) return;
  const watch = new ResizeObserver(function () {
    const up = el.isConnected;
    if (!up) watch.disconnect();
    // from 8 px above its top edge to the bottom of the window (its animation moves it, so not its drawn place)
    document.documentElement.style.setProperty('--ask-h', (up ? Math.ceil(parseFloat(getComputedStyle(el).bottom) + el.offsetHeight + 8) : 0) + 'px');
    dispatchEvent(new Event('shimfloor'));
  });
  watch.observe(el);
}

/** Says whether `reason` to start again holds now; the question on screen follows the reasons that do. */
export function askRestart(reason: Why, on: boolean) {
  if (ask && !ask.shown()) { ask = null; why.clear(); }   // closed with its ×: what it asked is answered
  if (why.has(reason) === on) return;
  if (on) why.add(reason); else why.delete(reason);
  if (ask) ask.remove();
  ask = null;
  if (!why.size) return;
  const newer = why.has('newer'), shape = why.has('shape');
  const icon = document.querySelector<HTMLLinkElement>('link[rel~="icon"]');
  ask = floatToast(icon ? icon.href : '', newer ? 'A newer version is ready' : 'This screen changed shape',
    'Starting again ' + (!newer ? 'fits the app to it' : shape ? 'switches to it and fits this screen' : 'switches to it') + ', and ends what is in play.',
    null, function () {
      return <button type="button" className="shim-toast-go" onClick={restart}>{'Start again ›'}</button>;
    }, true);
  keepRoom();
}
