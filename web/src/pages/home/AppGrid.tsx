// The installed arcade's first screen: opened from its own icon (a standalone window), the home page leads with the
// 20 apps as a grid of their icons, as a phone's home screen does, in place of the lead that explains the site to a
// first visitor. An icon opens that app's own page, which starts at once (title-screen.tsx: arrived by a link here).
// In a browser tab the page is as it was.
import './app-grid.css';
import { APPS } from '../../shared/catalog';
import { H } from './model';
import { played } from './Stamp';
import { installed } from './takeaway';

export function AppGrid() {
  if (!installed()) return null;
  const t = H.take;
  return (
    <nav className="app-grid" aria-label="Your apps">
      <ul>
        {APPS.map(a => {
          // With no connection, an app the device has not kept cannot open (the gallery's "Needs a connection").
          const away = t.checked && t.offline && !t.saved[a.id];
          return (
            <li key={a.id}>
              <a href={a.id + '/index.html'} title={a.hint} className={away ? 'away' : undefined}>
                <img src={'icons/apps/' + a.id + '.svg'} width="56" height="56" alt="" />
                <span className="name">{a.name}</span>
                {away ? <span className="pill">Not saved</span> : !played(a) && <span className="pill new">New</span>}
              </a>
            </li>
          );
        })}
      </ul>
    </nav>
  );
}
