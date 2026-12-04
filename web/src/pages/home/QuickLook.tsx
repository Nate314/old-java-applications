// Quick look: one app at a time over the gallery, for choosing before playing. A card had room for two or three lines
// of its app's hint (180 to 560 letters), and a phone's tile had no way to read the rest. The i on a card opens this
// instead: the app's preview clip playing large (its picture where clips do not play), what it is, the whole hint, the
// visitor's record there, and Play. Previous and Next (or the arrow keys) leaf through the apps the gallery is showing,
// so the 20 can be browsed like a deck without scrolling. A native modal <dialog>: Escape and the backdrop close it.
import { useLayoutEffect, useRef, type MouseEvent as ReactMouseEvent } from 'react';
import './quick-look.css';
import { clipMoves, webp, type App } from '../../shared/catalog';
import { H } from './model';
import { played } from './Stamp';
import * as P from './player';

const KIND = { game: 'Game', music: 'Music', toy: 'Toy', tool: 'Tool' };

export function QuickLook({ app: a, list, record, thenHint, look }: {
  app: App; list: App[]; record?: string; thenHint: string;
  look: (id: string | null) => void;   // show another app, or none (closed)
}) {
  const box = useRef<HTMLDialogElement>(null);
  useLayoutEffect(() => {
    box.current!.showModal();
    box.current!.querySelector<HTMLElement>('.btn.primary')!.focus();   // Enter plays; the picture would be first otherwise
  }, []);
  const at = list.indexOf(a), page = a.id + '/index.html';
  const flip = (by: number) => look(list[(at + by + list.length) % list.length].id);
  const shut = () => box.current!.close();
  /** Play in the page's player, unless the click asks for the app's own page (a new tab). */
  const play = (e: ReactMouseEvent, asThen?: boolean) => {
    if (e.button !== 0 || e.ctrlKey || e.metaKey || e.shiftKey || e.altKey) return;
    e.preventDefault();
    shut();
    P.choose(a, asThen);
  };
  const facts = [KIND[a.cat], a.origin ? 'Original source' : 'Recovered from a jar', a.then && 'Then and Now', played(a) && 'Played ✓',
    H.take.checked && H.take.saved[a.id] && 'Offline ✓'].filter(Boolean);
  return (
    <dialog className="quick-look" ref={box} aria-labelledby="look-name" aria-describedby="look-hint"
      onClose={() => {
        look(null);
        // Back to the card last looked at, not the one it was opened from.
        document.querySelector<HTMLElement>('#apps li[data-app="' + a.id + '"] .about')?.focus();
      }}
      onClick={e => { if (e.target === box.current) shut(); }}
      onKeyDown={e => { if (list.length > 1 && (e.key === 'ArrowLeft' || e.key === 'ArrowRight')) { e.preventDefault(); flip(e.key === 'ArrowLeft' ? -1 : 1); } }}>
      <a className="pic" href={page} aria-label={'Play ' + a.name} onClick={play}>
        {a.clip && !H.clip.broken[a.id] && clipMoves()
          ? <video key={a.id} muted loop playsInline autoPlay aria-hidden="true" poster={webp(a.shot)} src={'clips/' + a.id + '.mp4'} />
          : <img key={a.id} src={webp(a.shot)} alt={a.alt} />}
      </a>
      <div className="words">
        <p className="facts">{facts.join(' · ')}</p>
        <h3 id="look-name">{a.name}</h3>
        <p className="hint" id="look-hint">{a.hint}</p>
        {record && <p className="record">{record}</p>}
        <div className="actions">
          <a className="btn primary" href={page} onClick={play}>Play here</a>
          <a className="btn" href={page}>Full page</a>
          {a.then && <a className="btn" href={a.id + '/then.html'} title={thenHint} onClick={e => play(e, true)}>As first restored</a>}
        </div>
      </div>
      {/* After the words in the page, so a screen reader hears the app before the way to the next one. */}
      <div className="flip" hidden={list.length < 2}>
        <button type="button" className="btn" aria-label="Previous app" onClick={() => flip(-1)}>‹</button>
        <span aria-live="polite">{(at + 1) + ' of ' + list.length}</span>
        <button type="button" className="btn" aria-label="Next app" onClick={() => flip(1)}>›</button>
        <button type="button" className="btn shut" onClick={shut}>Close</button>
      </div>
    </dialog>
  );
}
