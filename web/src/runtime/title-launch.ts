// ---- an installed app's launch screen ----
// An installed app's window (<App>/index.html?embed&full as the top page) has no title screen, so until its program
// had downloaded and drawn its first window it showed the bare desk (or a "Loading..." box). Its page now carries a
// launch screen (#shim-launch, written by pages/app/AppPage.tsx and shown by shim.css only there): the app's icon and
// name on the color its manifest gives the device's own splash screen, so the two read as one. It takes no presses and
// starts nothing later: the app loads under it, and this file lifts it once the first window is drawn.

const screen = () => document.getElementById('shim-launch');

/** Whether this page opened on the launch screen. */
export function launching() {
  return !!screen() && document.documentElement.getAttribute('data-full') === 'page';
}

/**
 * Lifts the launch screen once the app's first window has had two frames to be fitted and drawn, or after 1.5 s for
 * an app that opens none; `now` lifts it at once (a box that must be read is waiting under it).
 */
export function launchDone(now?: boolean) {
  const el = screen();
  if (!el) return;
  const began = performance.now(), shell = document.body.hasAttribute('data-shell');   // pretend Windows draws outside #desktop
  const desktop = document.getElementById('desktop');
  let frames = 0, seen = 0;
  (function look() {
    const win = shell || !!document.querySelector('#desktop .window');
    if (win && !seen) seen = performance.now();
    // Fitted: stage.ts centerWindows looks every 250 ms and then sets the desk's transform. Until then the window is
    // where the app put it, title bar and all (400 ms covers a page whose windows are never fitted).
    const fitted = shell || !!desktop?.style.transform || performance.now() - seen > 400;
    const up = win ? fitted && ++frames > 2 : performance.now() - began > 1500;
    if (!now && !up) { requestAnimationFrame(look); return; }
    el.classList.add('gone');
    setTimeout(function () { el.remove(); }, 250);   // after shim.css's fade
  })();
}
