import { useEffect, useState } from 'react';
import { root } from './catalog';

// An app's own page links the app's own manifest (install.tsx), so the browser can install that app alone. The title
// screen says so: a row with the app's icon. Where the browser hands over its install prompt (Chrome, Edge) the row
// opens it; elsewhere it says where the browser keeps Install. install.tsx leaves the prompt alone on an app page, so
// it is kept here.
window.addEventListener('beforeinstallprompt', function (e) {
  if (!document.body || !document.body.hasAttribute('data-app') || document.body.hasAttribute('data-then')) return;
  e.preventDefault();
  window.oldjavaInstall = e as Event & OldjavaInstallPrompt;
});

/** The title screen's Install row (today's page only: a Then page installs the arcade). */
export function InstallRow({ id, name }: { id: string; name: string }) {
  const [how, setHow] = useState(false);
  const [done, setDone] = useState(false);
  useEffect(() => {
    const installed = () => { window.oldjavaInstall = null; setDone(true); };
    window.addEventListener('appinstalled', installed);
    return () => window.removeEventListener('appinstalled', installed);
  }, []);
  function click() {
    const prompt = window.oldjavaInstall;
    if (!prompt) { setHow(!how); return; }
    window.oldjavaInstall = null;   // a prompt opens once
    prompt.prompt();
  }
  return (
    <div className="shim-title-install">
      <button type="button" data-sound="none" aria-expanded={how} disabled={done} onClick={click}>
        <img alt="" width="24" height="24" src={root() + 'icons/apps/' + id + '.svg'} />
        {done ? 'Installed: ' + name + ' has its own icon now' : 'Install ' + name + ' as its own app'}
      </button>
      {how && !done && (
        <p role="status">
          {'Look in your browser’s menu for Install or Add to Home Screen (on an iPhone or iPad: Share, then Add to Home Screen). ' +
            'Some browsers have neither. Installed, ' + name + ' gets this icon, opens with no page around it and plays offline once it has been played.'}
        </p>
      )}
    </div>
  );
}
