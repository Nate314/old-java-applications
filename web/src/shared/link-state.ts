// What a friend's link brings an app: the address parameter each app reads from its own page (<body data-args-page>,
// see the apps' READMEs). Pages that run an app in a frame (the home page's player, play.html) pass it on, so the
// link lands in the same state from any page it points at. Each app's row also says what a well-formed value starts
// with (value, matched right after 'name=') and the line its title screen shows for one (src/runtime/share.tsx).
// The runtime (boot.js) imports this file too, so vite.config.ts keeps it in a chunk of its own.
const LINKS: Record<string, { name: string; value: RegExp; invite: string }> = {
  DinoGame: { name: 'race', value: /-?\d+\.\d+(?:\.\d+)*(?:&|$)/, invite: 'A friend sent you their run. Press Play and race their ghost on the same course.' },
  CircleSpawner: { name: 'shape', value: /[CRHSWKD][RBS]/, invite: 'A friend sent you a shape. Press Play to see it built; your own shape stays saved.' },
  GroupCreator: { name: 'groups', value: /\d+[rn]-[a-z0-9.]/i, invite: 'Someone sent you their groups. Press Play to find your name; your own class stays saved.' },
  NumberGuess: { name: 'challenge', value: /[0-5][0-9a-z-]+(?:&|$)/i, invite: 'A friend sent you a number to find or a code to crack. Press Play and try to beat their guesses.' },
  UltimateTicTacToe: { name: 'game', value: /[a-i1-9]+(?:&|$)/i, invite: 'A friend sent you a game. Press Play to answer their move, or to watch it play back if it is over.' },
  SynthesizerKeyboard: { name: 'tune', value: /(?:(?:[a-m][1-8]){2,}|loop[0-9a-z]{3}(?:-[0-9a-z]+)+)(?:&|$)/i, invite: 'A friend sent you a tune or a band. Press Play to hear it, then play along.' },
  MusicTheoryExpert: { name: 'song', value: /[0-9ab][Mm][1-7]/, invite: 'A friend sent you a song. Press Play to hear it, change it, and keep it if you like it.' },
  SpriteFloatyStars: { name: 'sky', value: /[0-9a-z_.~-]+(?:&|$)/i, invite: 'A friend sent you a sky. Press Play to see their message and picture in your stars.' },
  Clock: { name: 'call', value: /[0-9a-z]{1,9}\.-?\d+(?:\.\d+)*(?:&|$)/i, invite: 'A friend sent you a time for a call. Press Play to see it in your own time, beside theirs.' },
  RubiksCube2D: { name: 'cube', value: /\d{1,2}\.\d{1,4}\.(?:[0-9a-z]{2})+(?:&|$)/i, invite: 'A friend sent you a cube they solved. Press Play for the very same mix and try to beat their moves.' },
  BibleDownloader: { name: 'verse', value: /[1-3]?[a-z]{2,20}\.[1-9]\d{0,2}\.[1-9]\d{0,2}(?:&|$)/i, invite: 'A friend sent you a verse. Press Play to open the Bible at it, glowing on its page.' },
  FlappyBird: { name: 'flap', value: /-?[0-9a-z]{1,13}\.\d{1,4}(?:&|$)/i, invite: 'A friend dared you to beat their score. Press Play to fly their very same pipes.' },
  WindowsE: { name: 'keys', value: /[a-z0-9]+(?:-[a-z0-9]+)*(?:&|$)/i, invite: 'A friend sent you a list of Windows shortcuts, or dares you to make their screen. Press Play; nothing is pressed until DO IT!!!.' },
};

/** The app whose parameter the address carries (/?challenge=... is a NumberGuess link), or null. */
export function linkedApp(search: string): string | null {
  const params = new URLSearchParams(search);
  return Object.keys(LINKS).find(id => params.has(LINKS[id].name)) || null;
}

/** '&name=value' to add to app id's page address when the address carries its parameter, or ''. */
export function linkState(id: string, search: string): string {
  const name = LINKS[id]?.name, value = name && new URLSearchParams(search).get(name);
  return value ? '&' + name + '=' + encodeURIComponent(value) : '';
}

/** What the title screen says about the first well-formed friend's value the address carries, or ''. */
export function linkInvite(search: string): string {
  const link = Object.values(LINKS).find(l => new RegExp('[?&]' + l.name + '=' + l.value.source, l.value.flags).test(search));
  return link ? link.invite : '';
}
