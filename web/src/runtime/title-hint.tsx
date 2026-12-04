// An app's hint on its title card, to be read at a glance: its first sentence is the pitch, and each sentence after it
// is a point of its own (a list beside the picture; on a phone a row of small cards to swipe, shim.css), where the card
// had one paragraph of up to 558 characters. Both the live card (title-screen.tsx) and the page's early card
// (src/pages/app/AppPage.tsx) draw it, so they match row for row. No imports: the build reads it in Node.

/** A hint's sentences: a full stop, a space and then a capital or a digit ends one. */
export const hintPoints = (hint: string) => hint.replace(/\. (?=[A-Z0-9])/g, '.\n').split('\n');

export function TitleHint({ hint }: { hint: string }) {
  const [pitch, ...points] = hintPoints(hint);
  return (
    <>
      <p className="shim-title-hint">{pitch}</p>
      {points.length > 0 && <ul className="shim-title-points">{points.map((p, i) => <li key={i}>{p}</li>)}</ul>}
    </>
  );
}
