import type { CSSProperties } from 'react';
import { useLayoutEffect, useRef, useState } from 'react';
import { setPadLight } from './gamepads';
import { flushSync } from 'react-dom';
import { openLayer } from './ui/layer';
import { redrawBar } from './install';
import { appId } from './catalog';
import { store, stored } from './stored';
import { sendKey } from './phone-keys';

export let pad: OldjavaPad;

/** One group of an app's on-screen controller: a titled D-pad and fire button, a piano, or a row of buttons. */
interface PadGroup {
  title?: string;
  tint?: string;
  dpad?: string[];
  fire?: string;
  fireLabel?: string;
  piano?: string[];
  buttons?: { k: string; label: string; big?: boolean }[];
  /** The app draws this group itself on a screen narrower than this (as the app decides it at start). */
  ownBelow?: number;
}

// ---- touch controller ----
// The keyboard games get an on-screen controller, so they can be played on a phone or tablet. Its buttons
// press and release the same keys the app listens for (taken from the apps' sources), and they light up
// when the real key is pressed, so the controller doubles as a key chart. The home page docks it under
// its player (window.oldjavaPad.render); an app page floats it at the bottom.
const PADS: Record<string, PadGroup[]> = {
  FlappyBird: [
    { buttons: [{ k: 'Space', label: 'Flap', big: true }] },
    { buttons: [{ k: 'Z', label: 'Rewind' }, { k: 'C', label: 'Course' }, { k: 'P', label: 'Pause' }, { k: 'R', label: 'Reset' }] }
  ],
  DinoGame: [
    // DinoGame/Main.java: thumb pads of its own under the game below Runner.WIDTH + 24
    { buttons: [{ k: 'Space', label: 'Jump', big: true }, { k: 'S', label: 'Duck' }], ownBelow: 744 },
    { buttons: [{ k: 'T', label: 'Whole run' }, { k: 'B', label: 'Bot' }, { k: 'X', label: 'Reset eye' }, { k: 'G', label: 'Ghost' }, { k: 'P', label: '2 players' }, { k: 'E', label: 'Evolve' }, { k: 'F', label: 'Speed' }, { k: 'M', label: 'Sound' }] }
  ],
  TankGame: [
    { title: 'Red tank', tint: 'red', dpad: ['W', 'A', 'S', 'D'], fire: 'Q' },
    { title: 'Green tank', tint: 'green', dpad: ['ArrowUp', 'ArrowLeft', 'ArrowDown', 'ArrowRight'], fire: 'M' }
  ],
  SynthesizerKeyboard: [
    // SynthesizerKeyboard/KeyboardWindow.java: on a phone, upright or on its side, the window is the screen and its keys run edge to edge
    { piano: ['Z', 'S', 'X', 'D', 'C', 'V', 'G', 'B', 'H', 'N', 'J', 'M', ','], ownBelow: 940 },
    { buttons: [{ k: 'T', label: 'Song' }, { k: 'L', label: 'Listen' }, { k: 'R', label: 'Restart' },
                { k: 'Space', label: 'Record' }, { k: 'Enter', label: 'Copy link' }, { k: 'I', label: 'Mic' },
                { k: 'O', label: 'Looper' }, { k: 'P', label: 'In time / Play loop' }] },
    { buttons: [{ k: 'ArrowLeft', label: 'Octave −' }, { k: 'ArrowRight', label: 'Octave +' },
                { k: 'ArrowDown', label: 'Sound −' }, { k: 'ArrowUp', label: 'Sound +' }, { k: 'W', label: 'Duet' }, { k: 'E', label: 'By ear / Band' }] }
  ],
  SpriteFloatyStars: [
    // SpriteFloatyStars: on a phone, either way up, Star Catcher is played by tapping the stars, so its net's D-pad
    // would only stand under the stars' windows (which have their own buttons, SkyDock.java)
    { title: 'Star Catcher', tint: 'gold', dpad: ['ArrowUp', 'ArrowLeft', 'ArrowDown', 'ArrowRight'], fire: 'Space', fireLabel: 'Catch', ownBelow: 940 },
    { buttons: [{ k: 'N', label: 'Next' }, { k: 'R', label: 'Again' }, { k: 'M', label: 'Nights' },
                { k: 'ArrowUp', label: 'Add star' }, { k: 'ArrowDown', label: 'Remove star' }, { k: 'T', label: 'Trails' },
                { k: 'S', label: 'Music' }, { k: 'H', label: 'Help' }] }
  ]
};

const ARROWS: Record<string, [number, string]> = { ArrowUp: [38, '↑'], ArrowDown: [40, '↓'], ArrowLeft: [37, '←'], ArrowRight: [39, '→'] };

// A key name from PADS as the fields of a DOM key event, plus the label on its keycap.
export function keyOf(name: string) {
  if (name === 'Space') return { key: ' ', code: 'Space', which: 32, cap: 'Space' };
  if (name === 'Enter') return { key: 'Enter', code: 'Enter', which: 13, cap: 'Enter' };
  if (ARROWS[name]) return { key: name, code: name, which: ARROWS[name][0], cap: ARROWS[name][1] };
  if (name === ',') return { key: ',', code: 'Comma', which: 188, cap: ',' };
  return { key: name.toLowerCase(), code: 'Key' + name, which: name.charCodeAt(0), cap: name };
}

/** Presses or releases a key named as in PADS. */
export function fireKey(type: string, name: string) {
  var k = keyOf(name);
  sendKey(type, { key: k.key, code: k.code }, k.which);
}

const PAD_KEY = 'oldjava.pad';

/** The width the shim reports to the app as its screen (Js.viewportWidth): #desktop, else the window. */
const screenWidth = () => (document.getElementById('desktop') || document.documentElement).clientWidth || innerWidth;

/** Leaves out the groups the app draws on screen itself at screen width w, so a phone never shows two of a control. */
export function notOwn(groups: PadGroup[], w: number) {
  return groups.filter(g => !(g.ownBelow && w > 0 && w < g.ownBelow));
}

/** The controllers drawn, by the element they are in, with what takes each out again. */
const drawn = new WeakMap<HTMLElement, () => void>();

/** An app's controller: its groups, each a D-pad and fire button, a piano or a row of buttons. */
function Pad({ groups, send, onMount }: {
  groups: PadGroup[]; send: (type: string, key: string) => void; onMount: (light: (which: number, down: boolean) => void) => void;
}) {
  const [lit, setLit] = useState<Record<number, boolean>>({});
  useLayoutEffect(() => { onMount((which, down) => setLit(l => ({ ...l, [which]: down }))); }, []);
  const button = (name: string, cls: string, label?: string, style?: CSSProperties) =>
    <PadButton key={cls + name} name={name} cls={cls} label={label} style={style} lit={!!lit[keyOf(name).which]} send={send} />;
  return (
    <>
      {groups.map((g, gi) => {
        let white = 0;
        return (
          <div key={gi} className={'shim-pad-group' + (g.tint ? ' tint-' + g.tint : '')}>
            {g.title && <span className="shim-pad-title">{g.title}</span>}
            <div className="shim-pad-body">
              {g.dpad && <div className="shim-dpad">{['up', 'left', 'down', 'right'].map((dir, i) => button(g.dpad![i], 'shim-pad-btn ' + dir))}</div>}
              {g.dpad && g.fire && button(g.fire, 'shim-pad-btn fire', g.fireLabel || 'Fire')}
              {g.piano && (
                <div className="shim-piano">
                  {g.piano.map((name, i) => {
                    const black = [1, 3, 6, 8, 10].indexOf(i % 12) >= 0;
                    if (!black) white++;
                    // a black key stands on the line between two white keys
                    return button(name, 'shim-pad-btn ' + (black ? 'black' : 'white'), undefined, black ? { left: 'calc(' + (white * 12.5) + '% - 5%)' } : undefined);
                  })}
                </div>
              )}
              {(g.buttons || []).map(o => button(o.k, 'shim-pad-btn' + (o.big ? ' big' : ''), o.label))}
            </div>
          </div>
        );
      })}
    </>
  );
}

/** One of the controller's buttons: held, it holds its key down; lit, its key is down on the keyboard. */
function PadButton({ name, cls, label, style, lit, send }: {
  name: string; cls: string; label?: string; style?: CSSProperties; lit: boolean; send: (type: string, key: string) => void;
}) {
  const held = useRef(false);
  const [on, setOn] = useState(false);
  const k = keyOf(name);
  function up() {
    if (!held.current) return;
    held.current = false;
    setOn(false);
    send('keyup', name);
  }
  // tabIndex -1: it never takes focus, so the app keeps the keyboard
  return (
    <button type="button" tabIndex={-1} className={cls + (on ? ' on' : '') + (lit ? ' lit' : '')} data-which={k.which} style={style}
      title={(label ? label + ': ' : '') + k.cap + ' key'}
      onPointerDown={e => {
        e.preventDefault();   // no focus change, text selection or (on touch) emulated mouse events
        if (held.current) return;
        held.current = true;
        try { e.currentTarget.setPointerCapture(e.pointerId); } catch (x) { /* released by pointerup anyway */ }
        setOn(true);
        send('keydown', name);
      }}
      onPointerUp={up} onPointerCancel={up} onLostPointerCapture={up} onContextMenu={e => e.preventDefault()}>
      {label && <span>{label}</span>}
      <kbd>{k.cap}</kbd>
    </button>
  );
}

// An app page's own controller, at the bottom of the page; Controls in the toolbar shows or hides it (togglePad).
// It starts shown where the main pointer is a finger.
let onPage: { shown: boolean; el: HTMLDivElement; redraw: () => void } | null = null;
/** Whether the app page's controller shows: Controls in the toolbar is pressed while it does. */
export function padShown() { return !!onPage && onPage.shown; }

const fingerFirst = () => !!((window.matchMedia as typeof matchMedia | undefined) && matchMedia('(pointer: coarse)').matches);

export function padOnPage(groups = notOwn(PADS[appId()!], screenWidth())) {
  var light!: (which: number, down: boolean) => void;
  openLayer(<PadOnPage groups={groups} onMount={(el, redraw, l) => { onPage = { shown: true, el: el, redraw: redraw }; light = l; }} />);
  setPadLight(light);
  showPad(pad.wanted(fingerFirst()));
  addEventListener('resize', function () { if (onPage!.shown) showPad(true); });
  ['keydown', 'keyup'].forEach(function (type) {
    document.addEventListener(type, function (e) { if (e.isTrusted) light((e as KeyboardEvent).keyCode, type === 'keydown'); }, true);
  });
}
function showPad(on: boolean) {
  onPage!.shown = on;
  onPage!.redraw();
  redrawBar();
  // From its top edge to the bottom of the page, so the gap under it is kept off the stage too.
  document.documentElement.style.setProperty('--pad-h', on ? Math.ceil(innerHeight - onPage!.el.getBoundingClientRect().top) + 'px' : '0px');
  dispatchEvent(new Event('shimpad'));   // the screen is fitted to the room that leaves, before the app next reads it
}
/** Controls in the toolbar: shows or hides the app page's controller, and remembers which. */
export function togglePad() {
  showPad(!onPage!.shown);
  pad.remember(onPage!.shown);
}

function PadOnPage({ groups, onMount }: { groups: PadGroup[]; onMount: (el: HTMLDivElement, redraw: () => void, light: (which: number, down: boolean) => void) => void }) {
  const el = useRef<HTMLDivElement>(null);
  const light = useRef<(which: number, down: boolean) => void>(null);
  const [, setTick] = useState(0);
  useLayoutEffect(() => { onMount(el.current!, () => flushSync(() => setTick(n => n + 1)), (w, d) => light.current!(w, d)); }, []);
  return (
    <div className="shim-pad" aria-label="Controller" hidden={!!onPage && !onPage.shown} ref={el}>
      <Pad groups={groups} send={fireKey} onMount={l => { light.current = l; }} />
    </div>
  );
}

// An embedded app outside the home page's player (the story's sheet, play.html, compare.html, a docked app) has no
// controller around it, so on a touch screen it floats its own at the bottom of the frame, with only the groups
// that play (a D-pad, a piano, a big button): the shortcut rows would take half a small frame. The player
// docks its own under the screen (padInPlayer), so its frame draws none.
export function padInFrame() {
  var id = appId()!;
  if (!PADS[id] || (window.frameElement && window.frameElement.id === 'player-frame') || !pad.wanted(fingerFirst())) return;
  var play = notOwn(PADS[id], screenWidth()).filter(function (g) { return g.dpad || g.piano || (g.buttons || []).some(function (b) { return b.big; }); });
  if (play.length) padOnPage(play);
}

// In the home page's player the controller lives on the home page: it sends presses here, and hears
// about real key presses (which go to this frame) to light its buttons.
export function padInPlayer() {
  window.parent.postMessage({ oldjavaPadScreen: screenWidth() }, location.origin);
  window.addEventListener('message', function (e) {
    var m = e.data && e.data.oldjavaKey;
    if (e.origin !== location.origin || e.source !== window.parent || !m) return;
    if ((m.type === 'keydown' || m.type === 'keyup') && typeof m.name === 'string') fireKey(m.type, m.name);
  });
  ['keydown', 'keyup'].forEach(function (type) {
    document.addEventListener(type, function (e) {
      if (!e.isTrusted) return;
      window.parent.postMessage({ oldjavaKeyLit: { which: (e as KeyboardEvent).keyCode, down: type === 'keydown' } }, location.origin);
    }, true);
  });
}

/** Redraws the home page's docked controller for the app's screen width, as the player's frame reports it. */
let docked: ((w: number) => void) | null = null;

export function init() {
  window.addEventListener('message', function (e) {
    var w = e.data && e.data.oldjavaPadScreen, f = document.getElementById('player-frame') as HTMLIFrameElement | null;
    if (docked && typeof w === 'number' && e.origin === location.origin && f && e.source === f.contentWindow) docked(w);
  });
  pad = window.oldjavaPad = {
    has: function (id) { return !!PADS[id]; },
    // Shown or not: the visitor's last choice, else `byDefault`.
    wanted: function (byDefault) {
      var v = stored(PAD_KEY);
      return v === 'on' || (v !== 'off' && byDefault);
    },
    remember: function (on) {
      store(PAD_KEY, on ? 'on' : 'off');
    },
    // Builds app `id`'s controller in `el` (in place of what it held). send(type, keyName) delivers each press and
    // release. Returns light(keyCode, down), which shows a real key press on the matching buttons.
    render: function (el, id, send) {
      var light!: (which: number, down: boolean) => void;
      // Every group at first; the player's frame says how wide the app's screen is once it loads (padInPlayer).
      function put(w: number) {
        var was = drawn.get(el);
        if (was) was();
        drawn.set(el, openLayer(<Pad groups={notOwn(PADS[id], w)} send={send} onMount={l => { light = l; }} />, el));
      }
      put(0);
      docked = put;
      return function (which, down) { light(which, down); };
    }
  };
}
