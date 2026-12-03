import { useEffect, useLayoutEffect, useRef, useState } from 'react';
import { appId, catalog, root, type CatalogApp } from './catalog';
import { APPS as MOVERS, hold } from './slow-mo';
import { setAppMuted } from './midi';
import { openShare } from './share';
import { watchWanted } from './watch';
import { CloseButton, openLayer, useOwnKeys } from './ui/layer';
import { openPanel } from './ui/panel';

// ---- An installed app's own menu ----
// An installed app's window (<App>/index.html?embed&full as the top page) is the program and nothing else: no title
// screen said how to play, and nothing led to Share, to the page with the toolbar or to the other 19 apps. Now a
// small tab hangs from the top edge of the window. It reads Menu for a few seconds after the app opens, then
// shrinks to a thin bar. It opens a panel with the app's how-to-play line, Start again, Share, the full page and
// the other apps' icons. While the panel is open a game that moves on its own holds its clock (slow-mo.tsx hold),
// so nothing is lost by looking, and every app's voices are silent.
// The other apps open in a new window: they are outside this app's scope, so the device shows them in the browser
// (or in their own installed app), and this one stays where it was.

let shown = false;

/** Whether the app moves on its own (the ones Slow-mo slows), so its clock can be held. */
function moves() { return MOVERS.indexOf(appId() || '') >= 0; }

function pause(on: boolean) {
  if (moves()) hold(on);
  if (!watchWanted()) setAppMuted(on);   // ?watch keeps the app muted itself
}

function open(opener: HTMLElement) {
  if (shown) return;
  shown = true;
  pause(true);
  openPanel(shut => <Menu onClose={shut} opener={opener} />, opener, () => {
    shown = false;
    if (!document.hidden) pause(false);   // a hidden page is held by hidden-hold.ts, which lets go when it shows
  });
}

function Menu({ onClose, opener }: { onClose: () => void; opener: HTMLElement }) {
  const panel = useRef<HTMLElement>(null);
  const [apps, setApps] = useState<CatalogApp[] | null>(null);
  useOwnKeys(panel, onClose);
  useLayoutEffect(() => { panel.current!.querySelector<HTMLElement>('.shim-appmenu-back')!.focus(); }, []);
  useEffect(() => { catalog().then(setApps); }, []);
  const id = appId()!;
  const app = apps && apps.find(a => a.id === id);
  const name = app ? app.name : document.title;
  return (
    <>
      <div className="shim-scrim" onClick={onClose} />
      <aside className="shim-drawer shim-appmenu" role="dialog" aria-modal="true" aria-label={name + ' menu'} ref={panel}>
        <div className="shim-drawer-head">
          <strong><img alt="" width="28" height="28" src={root() + 'icons/apps/' + id + '.svg'} />{name}</strong>
          <CloseButton onClick={onClose} />
        </div>
        <div className="shim-appmenu-body">
          {app && <p className="shim-appmenu-hint">{app.hint}</p>}
          {moves() && <p className="shim-appmenu-held">{name + ' is paused while this is open.'}</p>}
          <div className="shim-appmenu-acts">
            <button type="button" className="shim-appmenu-back" onClick={onClose}>Keep going</button>
            <button type="button" data-sound="none" onClick={() => location.reload()}>Start again</button>
            <button type="button" data-sound="none" onClick={() => { onClose(); openShare(id, opener); }}>{'↗ Share'}</button>
            <a href="index.html" title="The same app on its page, with replay, the source, Then and now and the rest">Full page</a>
          </div>
          {apps && (
            <>
              <h3>More from the arcade</h3>
              <ul>
                {apps.filter(a => a.id !== id).map(a => (
                  <li key={a.id}>
                    <a href={root() + a.id + '/index.html'} target="_blank" title={a.hint}>
                      <img alt="" width="48" height="48" loading="lazy" src={root() + 'icons/apps/' + a.id + '.svg'} />
                      <span>{a.name}</span>
                    </a>
                  </li>
                ))}
              </ul>
              <a className="shim-appmenu-all" href={root() + 'index.html'} target="_blank">{'The whole arcade ›'}</a>
            </>
          )}
        </div>
      </aside>
    </>
  );
}

export function init() {
  if (document.documentElement.getAttribute('data-full') !== 'page' || !appId()) return;
  // hidden-hold.ts (whose listener is ahead of this one) lets a page that shows again run on: not under the menu.
  // shortcut: a held game takes one step as it is held again, upgrade if hidden-hold.ts learns of the menu
  document.addEventListener('visibilitychange', function () { if (shown && !document.hidden) pause(true); });
  openLayer(<button type="button" className="shim-appmenu-handle" aria-haspopup="dialog" aria-label="Menu" data-sound="none"
    onClick={e => open(e.currentTarget)}><span aria-hidden="true">Menu</span></button>);
}
