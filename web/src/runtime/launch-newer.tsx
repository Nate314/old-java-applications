import { floatToast } from './passport';

// ---- an installed app's launch, and a newer build ----
// An installed app's window (<App>/index.html?embed&full as the top page) starts from the device, and the service
// worker fetches the server's copy behind it (sw.ts launched, catchUp). When that copy is a newer build, the worker
// says so (tellNewer): an app nobody has touched yet starts again on it at once, so the first launch after a deploy
// already runs the new build. A touched one goes on, and a toast offers Start again (a restart ends what is in play).

export function init() {
  if (document.documentElement.getAttribute('data-full') !== 'page' || !('serviceWorker' in navigator)) return;
  const sw = navigator.serviceWorker;
  if (!sw.controller) return;   // not answered from the device, so already the server's copy
  let touched = false, told = false;
  const touch = function () { touched = true; };
  ['pointerdown', 'mousedown', 'keydown'].forEach(function (type) { addEventListener(type, touch, true); });   // as screen-floor.ts followFrame
  const restart = function () { location.reload(); };
  sw.addEventListener('message', function (e) {
    if (!e.data || !e.data.oldjavaNewer || told) return;
    told = true;
    // a page that is itself a restart asks instead: a server whose page differs on every answer must not loop
    const nav = performance.getEntriesByType('navigation')[0] as PerformanceNavigationTiming | undefined;
    if (!touched && !(nav && nav.type === 'reload')) { restart(); return; }
    const icon = document.querySelector<HTMLLinkElement>('link[rel~="icon"]');
    floatToast(icon ? icon.href : '', 'A newer version is ready', 'Starting again switches to it, and ends what is in play.', null, function () {
      return <button type="button" className="shim-toast-go" onClick={restart}>{'Start again ›'}</button>;
    });
  });
  // the worker may have found the newer copy before this page could listen: ask once
  sw.controller.postMessage({ oldjavaLaunched: true });
}
