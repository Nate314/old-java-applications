// Parts of the home page that are built only once a visitor can see them. The page used to build every part as it
// started, shown or not: on a phone's first visit about 480 of its 1330 elements were built inside display: none
// (the hero's wall, the tour's steps, the passport's stamps, the cartridge case). Nothing looks these up by id.
import { useEffect, useRef, useState, useSyncExternalStore, type RefObject } from 'react';

/** Whether the box is within a screen of the window, or has been (or `already`: the caller knows it starts there). */
export function useNear(box: RefObject<Element | null>, already: boolean): boolean {
  const [near, setNear] = useState(already);
  useEffect(() => {
    if (near || !box.current) return;
    const io = new IntersectionObserver(es => { if (es.some(e => e.isIntersecting)) setNear(true); }, { rootMargin: '100% 0px' });
    io.observe(box.current);
    return () => io.disconnect();
  }, [near]);
  return near;
}

/** True from the first drawing that wants the part: once built it stays, with its state and its pictures. */
export function useKept(want: boolean): boolean {
  const kept = useRef(false);
  kept.current ||= want;
  return kept.current;
}

/** Whether the window matches a media query now, drawn again when that changes. */
export function useMedia(query: string): boolean {
  const [m] = useState(() => matchMedia(query));
  return useSyncExternalStore(on => { m.addEventListener('change', on); return () => m.removeEventListener('change', on); }, () => m.matches);
}
