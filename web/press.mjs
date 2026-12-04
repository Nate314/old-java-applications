// Checks that a press right after a window is hidden is not lost, in headless Chrome over the DevTools protocol with
// Node's built-ins only. NathaNOS as an installed phone app (?embed&full at 390x800, touch): Minesweeper is opened
// and fills the screen with the taskbar docked under it, MENU goes home, and a second press on MENU a moment later
// must open the Start menu. Before round 92 that second press was lost for up to about 400 ms, for two reasons:
// the desk was still drawn at the docked window's scale until the runtime's next 250 ms look (stage.ts), and then
// NathaNOS's outline layer (Zoom.java, a component that listens for no mouse events) lay over the taskbar while the
// window flew to its button, and the shim gave it the press that Swing sends on to what is under it (TDesktop.under).
// The Start menu counts as open when as many of the app's parts show as did when it was opened with nothing else going on.
// Sound is off (--mute-audio, new AudioContexts suspended), Chrome's profile lives under -ProfileRoot and is deleted
// afterwards, and the server and Chrome are stopped by PID. Prints PASS or FAIL per delay, exits 1 on any FAIL.
// Build first (mvn -f web/pom.xml package), then from the repo root:
//   node web/press.mjs -Port 8107 -DebugPort 9307 -ProfileRoot C:\some\scratch   (no defaults for these three)
import { options, sleep, tabCheck } from './harness.mjs';

const opt = options('press');
const SHOWN = `[].filter.call(document.querySelectorAll('#desktop .c'), function (e) { return e.offsetWidth > 0; }).length`;
const MENU = [60, 780], DOCKED_MENU = [65, 781], MINESWEEPER = [60, 620];

await tabCheck('press', opt, async ({ send, js, base, report }) => {
  const tap = async ([x, y]) => {
    await send('Input.dispatchTouchEvent', { type: 'touchStart', touchPoints: [{ x, y }] });
    await send('Input.dispatchTouchEvent', { type: 'touchEnd', touchPoints: [] });
  };
  await send('Emulation.setDeviceMetricsOverride', { width: 390, height: 800, deviceScaleFactor: 1, mobile: true });
  await send('Emulation.setTouchEmulationEnabled', { enabled: true });
  for (const delay of [0, 100, 200, 300, 400]) {
    const problems = [];
    try {
      await send('Page.navigate', { url: base + 'shim.css' });
      await sleep(300);
      await send('Page.navigate', { url: base + 'NathaNOS/index.html?embed&full' });
      let up = false;
      for (let t = 0; t < 600 && !up; t++) { await sleep(50); up = await js('!!document.querySelector("#desktop .window")').catch(() => false); }
      if (!up) throw new Error('no window after 30 s');
      await sleep(3000);
      const home = await js(SHOWN);
      await tap(MENU);
      await sleep(1000);
      const open = await js(SHOWN);
      if (open <= home) throw new Error('MENU on the home screen opened nothing (' + home + ' parts shown, then ' + open + ')');
      await tap(MENU);
      await sleep(1000);
      await tap(MINESWEEPER);
      await sleep(120);
      await tap(MINESWEEPER);
      await sleep(3000);
      if (await js('document.querySelectorAll("#desktop > .window").length') < 2) throw new Error('Minesweeper did not open');
      await tap(DOCKED_MENU);
      await sleep(delay);
      await tap(MENU);
      await sleep(1500);
      const after = await js(SHOWN);
      if (after < open) problems.push('the press was lost: ' + after + ' parts shown, ' + open + ' with the Start menu open');
    } catch (e) { problems.push(e.message); }
    report('NathaNOS: MENU pressed again ' + delay + ' ms after it hid a window opens the Start menu', problems);
  }
});
