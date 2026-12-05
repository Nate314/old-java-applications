// The story (story.html): HISTORY.md told with the real code and the apps; its live panels are in panels.tsx.
import './story.css';
import { APPS, webp } from '../../shared/catalog';
import { ChainShow, EraPanel, PickLink, RenamePanel, Tape } from './panels';
import { ShareStory } from './ShareStory';
import { StoryPlay } from './StoryPlay';
import { PlayHere } from '../../shared/PlayHere';
import { Deeper } from './Deeper';

// Where each app came from (HISTORY.md, The recovery).
const FROM: Record<string, string> = {
  Clock: 'site', FlappyBird: 'site', Minesweeper: 'site', NathaNOS: 'site', RubiksCube2D: 'site', ScreenSaver: 'site',
  SpriteFloatyStars: 'site', UltimateTicTacToe: 'site',
  CircleSpawner: 'history', DinoGame: 'history', StockChecker: 'history', SynthesizerKeyboard: 'history', Windows: 'history', WindowsE: 'history',
  MusicTheoryExpert: 'source', NumberGuess: 'source', SimpleAlgorithms: 'source', TankGame: 'source',
  BibleDownloader: 'files', GroupCreator: 'files',
};
const GROUPS = [['site', "Published on the author's site, downloaded and decompiled", 'jar on the site'],
                ['history', "Gone from the site, found in its repo's git history", 'jar in old git history'],
                ['source', "From the author's files: the original Eclipse source", 'original source'],
                ['files', "From the author's files: jars, decompiled", 'jar in old files']];

/** The 20 apps, grouped by where each came from. */
function Apps20() {
  return (
    <div className="apps20" id="apps20" aria-label="The 20 apps and where each came from">
      {GROUPS.map(([key, title, from]) => {
        const mine = APPS.filter(a => FROM[a.id] === key);
        return mine.length ? [
          <h3 key={key}>{title + ' (' + mine.length + ')'}</h3>,
          ...mine.map(a => (
            <a key={a.id} href={a.id + '/index.html'}>
              <img src={webp(a.shot, true)} srcSet={webp(a.shot, true) + ' 240w, ' + webp(a.shot) + ' 480w'}
                // Two columns of tiles below 410 px, three to 535 px, then 140 px at most (story.css .apps20).
                sizes="(max-width: 409px) calc(50vw - 34px), (max-width: 535px) calc(33vw - 30px), 140px" alt="" loading="lazy" />
              <b>{a.name}</b>
              <span className="from">{from}</span>
            </a>
          )),
        ] : null;
      })}
    </div>
  );
}

/** The chapters and the rest of the page, after the top bar and the hero that story.html comes with (Hero.tsx). */
export function Story() {
  return (
    <>
        <section className="chapter" id="originals" aria-labelledby="h-originals">
          <div className="words">
            <p className="kicker">Chapter 1</p>
            <h2 id="h-originals">The originals</h2>
            <p>
              The author wrote them in high school, while learning programming concepts with Java, as Java Swing and AWT desktop programs: games, toys, music tools and small utilities.
            </p>
            <p>
              Fourteen of them were published as jars and zips on the author's site. The files inside carry timestamps from April 28 to May 16, 2016. ScreenSaver's are the oldest.
            </p>
            <p>
              The other six came from the author's own files, with no dates recorded. Four of those were still the original Eclipse source.
            </p>
            <p>One date survives inside an app: Stock Checker saved its last quotes to a file, and they are from Friday, May 13, 2016.</p>
          </div>
          <div className="show">
            <Tape />
            <Apps20 />
          </div>
        </section>
        <section className="chapter" id="recovery" aria-labelledby="h-recovery">
          <div className="words">
            <p className="kicker">Chapter 2</p>
            <h2 id="h-recovery">The recovery</h2>
            <p>
              With the source gone, the code was rebuilt from the compiled programs. The first eight were downloaded from the author's site and decompiled with Vineflower 1.10.1. Six more were no longer on the site, but turned up in the git history of its repo. The last six came from the author's own files.
            </p>
            <p>
              {"Most of the jars had been obfuscated, so the decompiled classes were called "}
              <code>a</code>
              {", "}
              <code>b</code>
              {", "}
              <code>c</code>
              {" and their locals "}
              <code>var1</code>
              {", "}
              <code>var2</code>
              . Every one of those names was replaced with a descriptive English one, without changing any logic.
            </p>
            <p>
              {"Here is Flappy Bird's bird, exactly as it came out of the decompiler. Press "}
              <b>Rename</b>
              {" to watch it become readable: the same code, token for token."}
            </p>
          </div>
          <div className="show">
            <RenamePanel />
            <p className="caption">
              {"From the repo's first commit (4fea701, decompiled) and "}
              <a href="https://github.com/Nate314/old-java-applications/pull/1">#1</a>
              {" (renamed). "}
              <a href="FlappyBird/index.html#source">Today's Flappy Bird source</a>
            </p>
          </div>
        </section>
        <section className="chapter" id="restoration" aria-labelledby="h-restoration">
          <div className="words">
            <p className="kicker">Chapter 3</p>
            <h2 id="h-restoration">The first restoration</h2>
            <ul>
              <li>
                <b>A README for every app</b>
                {", with its controls and its known quirks, and "}
                <code>run.ps1</code>
                {" to build and run any of them."}
              </li>
              <li>
                <b>Modernized all 20</b>
                : the bugs each README listed were fixed (Minesweeper's mine count and flood fill, Ultimate Tic-Tac-Toe's winner check and many more), keeping each app recognizably itself.
              </li>
              <li>
                <b>Into the browser</b>
                : 16 of the 20 were compiled to JavaScript with TeaVM, on a hand-written AWT, Swing and MIDI layer that draws the original windows in the page.
              </li>
            </ul>
            <p>
              {"That state is what every app's "}
              <b>Then</b>
              {" version plays today. Try one, then switch to "}
              <b>Now</b>
              {" to see how far it has come since."}
            </p>
          </div>
          <div className="show">
            <EraPanel />
          </div>
        </section>
        <section className="chapter" id="chain" aria-labelledby="h-chain">
          <div className="words">
            <p className="kicker">Chapter 4</p>
            <h2 id="h-chain">The Claude Code chain</h2>
            <p>
              From then on, the changes were made by a chain of Claude Code agents. Each got the same task: look at the project and make one bold change that improves the experience. Later they worked in rounds, three at once at first and seven or eight by the end, and one more agent merged each round's work. Over five runs that made 663 attempts.
            </p>
            <ol className="phases">
              <li>
                <b>The site around the apps</b>
                a home page with a live player, a passport, a touch controller, skins, sounds, title screens, a source viewer and share cards.
              </li>
              <li>
                <b>The apps themselves</b>
                a deeper pass for every app, until all 20 ran in the browser, even the ones that press keys, on a pretend Windows.
              </li>
              <li>
                <b>Across apps and the whole site</b>
                Then and now, game controllers, screen readers, instant replay, the computer playing the games, and much more app work.
              </li>
            </ol>
            <p>The numbers on the right are counted from the repo's own history: every commit of every pull request, not only the one commit each run became in the end. Press an app to list each change made to it.</p>
          </div>
          <ChainShow />
        </section>
        <section className="chapter" id="numbers" aria-labelledby="h-numbers">
          <div className="words">
            <p className="kicker">Chapter 5</p>
            <h2 id="h-numbers">The run in numbers</h2>
            <p>
              The 100 attempts became pull requests #10 to #90: 69 made one at a time, then eleven rounds in which two or three agents built at once and an integrator merged their work, plus the one-off #83 that wrote the history.
            </p>
            <p>
              {"Every agent, and the orchestrator session that started them and read their reports, ran on "}
              <b>Claude Opus 5.5</b>
              {" ("}
              <code>claude-opus-5-5</code>
              ) in Claude Code. The usage of all 124 finished agents was found in their transcripts.
            </p>
            <p>
              Almost all of the tokens are the same context read again from the prompt cache on each turn; the output, what the agents actually wrote, is the smaller number. The orchestrator is counted on its own line, and the agent making the final pull request is not counted.
            </p>
            <p>
              {"That final pull request also replaced the pictures some apps had taken from the apps they imitated (Flappy Bird's art, a Bible app's icon, Chrome's dinosaur, a Windows mine) with original art, and added a "}
              <b>Download .jar</b>
              {" link to every app page, to run each app on the desktop with Java 17 or newer."}
            </p>
          </div>
          <div className="show">
            <div className="panel">
              <div className="panel-head"><strong>Who worked when</strong><a href="agents-timeline.svg">Full size</a></div>
              <a className="timeline" href="agents-timeline.svg">
                <img src="agents-timeline.svg" width="1200" height="640" loading="lazy" alt="Timeline from November 1 to 3, 2026: 69 agents one after another, then eleven rounds of builders and an integrator, the one-off #83, and the output tokens of each pull request, all on Claude Opus 5.5" />
              </a>
            </div>
            <div className="panel" style={{ marginTop: "14px" }}>
              <div className="panel-head"><strong>Tokens</strong><span>from the session's transcripts</span></div>
              <ul className="usage">
                <li><span>Agents (124)</span><b>7,769,877 output</b></li>
                <li><span>{'  of which the 100 attempts (111 agents)'}</span><b>6,978,117 output</b></li>
                <li><span>Agents, all tokens incl. cache reads</span><b>1,551,728,877</b></li>
                <li><span>Orchestrator</span><b>522,249 output</b></li>
                <li><span>Orchestrator, all tokens incl. cache reads</span><b>181,962,955</b></li>
                <li><span>Tool calls by the agents</span><b>15,299</b></li>
                <li><span>From the first attempt to the last</span><b>about 36 hours</b></li>
              </ul>
            </div>
            <p className="caption">
              {"The 36 hours include a pause of about 7.7 hours while attempt 35's agent was stalled. The breakdown is in "}
              <a href="https://github.com/Nate314/old-java-applications/blob/master/HISTORY.md#the-run-in-numbers">HISTORY.md</a>
              .
            </p>
          </div>
        </section>
        <section className="chapter" id="continued" aria-labelledby="h-continued">
          <div className="words">
            <p className="kicker">Chapter 6</p>
            <h2 id="h-continued">The continued run</h2>
            <p>
              Then the chain was asked for 150 more attempts, numbered 101 to 250. They became pull requests #97 to #134: 38 rounds in which four agents built at once (two in the last round) and an integrator merged, checked and opened one pull request per round.
            </p>
            <p>
              The fourth lane took the app with the fewest attempts so far. From round 14, every other round it was instead a careful refactor of the site's own code, with nothing visible changing.
            </p>
            <ol className="phases">
              <li>
                <b>The apps, deeper</b>
                Minesweeper's exact mine odds, a cube you paint to match your own, Westminster chimes, a battlefield builder, sheet music, and a trail showing where each tic-tac-toe move sends you.
              </li>
              <li>
                <b>The site</b>
                a far lighter head script and thumbnails, Slow-mo, high contrast, passport stamps, Then and Now side by side, and What's new as release notes.
              </li>
              <li>
                <b>The shim and the code</b>
                saves merged across open pages, reduced motion the apps can read, freed windows, and 18 refactors.
              </li>
            </ol>
          </div>
          <div className="show">
            <Deeper />
            <div className="panel" style={{ marginTop: "14px" }}>
              <div className="panel-head"><strong>Who worked when</strong><a href="continued-timeline.svg">Full size</a></div>
              <a className="timeline" href="continued-timeline.svg">
                <img src="continued-timeline.svg" width="1200" height="640" loading="lazy" alt="Timeline from November 15 to 16, 2026: 38 rounds of four builders (two in the last) and an integrator, with the output tokens of each pull request, all on Claude Opus 5.5" />
              </a>
            </div>
            <div className="panel" style={{ marginTop: "14px" }}>
              <div className="panel-head"><strong>Tokens</strong><span>from the session's transcripts</span></div>
              <ul className="usage">
                <li><span>Agents (150 builders, 38 integrators)</span><b>6,578,546 output</b></li>
                <li><span>Agents, all tokens incl. cache reads</span><b>1,336,185,594</b></li>
                <li><span>Orchestrator</span><b>366,007 output</b></li>
                <li><span>Orchestrator, all tokens incl. cache reads</span><b>194,660,812</b></li>
                <li><span>Tool calls by the agents</span><b>16,016</b></li>
                <li><span>From the first attempt to the last</span><b>about 22 hours</b></li>
              </ul>
            </div>
            <p className="caption">
              {"All on Claude Opus 5.5, November 15 to 16, 2026 (UTC). The breakdown is in "}
              <a href="https://github.com/Nate314/old-java-applications/blob/master/HISTORY.md#the-continued-run-97-to-134">HISTORY.md</a>
              .
            </p>
          </div>
        </section>
        <section className="chapter" id="third" aria-labelledby="h-third">
          <div className="words">
            <p className="kicker">Chapter 7</p>
            <h2 id="h-third">The third run</h2>
            <p>
              Then came 250 more attempts, numbered 251 to 500. They became pull requests #138 to #173: 36 rounds in which seven agents built at once (five in the last round), each in a lane of its own, and an integrator merged, tested and opened one pull request per round.
            </p>
            <p>
              Three lanes took an app each: a game or toy, a tool or music app, and the app with the fewest attempts. The other four took the pages visitors land on, speed and the platform with before and after numbers, the AWT/Swing shim, and the code's health and tests.
            </p>
            <ol className="phases">
              <li>
                <b>The apps, deeper</b>
                a cube layer that follows your drag, a dinosaur that coaches you after a crash, a wall of all ten screen savers, real-looking clock dials and an open Bible with depth.
              </li>
              <li>
                <b>The site and its speed</b>
                a phone gallery of tiles, a channel guide, gallery search, a reel in What's new, a trophy shelf, a picture of your passport, and phone pages painted straight from the HTML.
              </li>
              <li>
                <b>The shim and the tests</b>
                more Java 2D shapes, a name for every field and key, apps that go quiet when hidden, and a smoke test grown to 110 pages.
              </li>
            </ol>
          </div>
          <div className="show">
            <div className="panel">
              <div className="panel-head"><strong>Who worked when</strong><a href="third-timeline.svg">Full size</a></div>
              <a className="timeline" href="third-timeline.svg">
                <img src="third-timeline.svg" width="1200" height="710" loading="lazy" alt="Timeline from November 21 to 23, 2026: 36 rounds of seven builders (five in the last) and an integrator, with the output tokens of each pull request, all on Claude Opus 5.5" />
              </a>
            </div>
            <div className="panel" style={{ marginTop: "14px" }}>
              <div className="panel-head"><strong>Tokens</strong><span>from the session's transcripts</span></div>
              <ul className="usage">
                <li><span>Agents (250 builders, 36 integrators)</span><b>9,358,398 output</b></li>
                <li><span>Agents, all tokens incl. cache reads</span><b>2,097,283,177</b></li>
                <li><span>Orchestrator</span><b>539,189 output</b></li>
                <li><span>Orchestrator, all tokens incl. cache reads</span><b>294,559,300</b></li>
                <li><span>Tool calls by the agents</span><b>21,403</b></li>
                <li><span>From the first attempt to the last</span><b>about 42 hours</b></li>
              </ul>
            </div>
            <p className="caption">
              {"All on Claude Opus 5.5, November 21 to 23, 2026 (UTC), with a 50 minute pause for review after round 50. The breakdown is in "}
              <a href="https://github.com/Nate314/old-java-applications/blob/master/HISTORY.md#the-third-run-138-to-173">HISTORY.md</a>
              .
            </p>
          </div>
        </section>
        <section className="chapter" id="own" aria-labelledby="h-own">
          <div className="words">
            <p className="kicker">Chapter 8</p>
            <h2 id="h-own">Apps of their own</h2>
            <p>
              Until December 2026 the site installed as one app, the arcade. One more pull request let each of the 20 be installed by itself, from its own page, with the browser's Install or Add to Home Screen.
            </p>
            <p>
              Each has its own icon: the arcade's purple tile and magenta monitor, with a sign for the app on the screen where the arcade has its coffee cup.
            </p>
            <p>
              An installed app opens with no page around it. The program fills the window, lays itself out for a phone on a phone, and starts again in its other layout when the window is turned or resized between phone and desktop width. Once played, it starts with no connection.
            </p>
          </div>
          <div className="show">
            <div className="panel">
              <div className="panel-head"><strong>Twenty icons</strong><span>one for each app</span></div>
              <div className="icons20" aria-label="The icon of each of the 20 apps">
                {APPS.map(a => (
                  <a key={a.id} href={a.id + '/index.html'}>
                    <img src={'icons/apps/' + a.id + '.svg'} width="64" height="64" alt="" loading="lazy" />
                    {a.name}
                  </a>
                ))}
              </div>
            </div>
            <p className="caption">
              {"Open an app's own page and use the browser's Install (Add to Home Screen on a phone). The arcade still installs from the home page. More in "}
              <a href="https://github.com/Nate314/old-java-applications/blob/master/HISTORY.md#apps-of-their-own">HISTORY.md</a>
              .
            </p>
          </div>
        </section>
        <section className="chapter" id="fourth" aria-labelledby="h-fourth">
          <div className="words">
            <p className="kicker">Chapter 9</p>
            <h2 id="h-fourth">The fourth run</h2>
            <p>
              Then the chain went on from there, this time on Claude Fable 5.2: first 21 more attempts, then 29 more to make an even 50, numbered 501 to 550. They became pull requests #177 to #184: seven rounds in which seven agents built at once, each in a lane of its own, and an integrator merged, tested and opened one pull request per round, and then one last attempt by itself.
            </p>
            <p>
              The account's usage limit stopped the run three times: once just after an integrator had merged its seven branches, and twice with all seven builders mid-work. Each time the work went on from where it had stopped. Of the 43 hours from the first attempt to the last, some agent was working for about 11.5.
            </p>
            <ol className="phases">
              <li>
                <b>The apps on a phone</b>
                a tall battlefield for Tank Game, a number pad for Number Guess, layouts that fill a phone's screen for Dino Game, Clock, Minesweeper, Stock Checker, the Rubik's Cube and more, savers to swipe through, and a dock of finger-wide keys for Windows.
              </li>
              <li>
                <b>An installed app's own window</b>
                a launch screen, a Menu tab on a strip of its own, the arcade opening on its 20 icons, a turned phone no longer ending a game, one Start again question that stands beside or under the app, and a screen that stays on while an app is moving.
              </li>
              <li>
                <b>The pages</b>
                the home gallery as a shelf of picture cards, a Quick look at any app from its card, and a title card that makes one pitch and then its points.
              </li>
              <li>
                <b>The platform and the tests</b>
                an installed app answered from the device first and moved to a newer build on the first launch after it, a press no longer lost just after a window is hidden, and thirteen checks of a built site behind one command.
              </li>
            </ol>
          </div>
          <div className="show">
            <div className="panel">
              <div className="panel-head"><strong>Who worked when</strong><a href="fourth-timeline.svg">Full size</a></div>
              <a className="timeline" href="fourth-timeline.svg">
                <img src="fourth-timeline.svg" width="1200" height="730" loading="lazy" alt="Timeline from December 2 to 4, 2026: seven rounds of seven builders and an integrator and one last attempt, five stretches with no agent working (three after the usage limit was reached), and the output tokens of each round, all on Claude Fable 5.2" />
              </a>
            </div>
            <div className="panel" style={{ marginTop: "14px" }}>
              <div className="panel-head"><strong>Tokens</strong><span>from the session's transcripts</span></div>
              <ul className="usage">
                <li><span>Agents (50 builders, 8 integrators)</span><b>2,426,883 output</b></li>
                <li><span>Agents, all tokens incl. cache reads</span><b>397,115,376</b></li>
                <li><span>Orchestrator</span><b>107,796 output</b></li>
                <li><span>Orchestrator, all tokens incl. cache reads</span><b>20,557,465</b></li>
                <li><span>Tool calls by the agents</span><b>4,152</b></li>
                <li><span>From the first attempt to the last</span><b>about 43.2 hours</b></li>
                <li><span>With some agent working</span><b>about 11.5 hours</b></li>
              </ul>
            </div>
            <p className="caption">
              {"All on Claude Fable 5.2, December 2 to 4, 2026 (UTC). Nothing in this run was seen on a real phone or in a really installed app. The breakdown is in "}
              <a href="https://github.com/Nate314/old-java-applications/blob/master/HISTORY.md#the-fourth-run-177-to-184">HISTORY.md</a>
              .
            </p>
          </div>
        </section>
        <section className="chapter" id="fifth" aria-labelledby="h-fifth">
          <div className="words">
            <p className="kicker">Chapter 10</p>
            <h2 id="h-fifth">The fifth run</h2>
            <p>
              After the fourth run, the panel of changes to each app's folder in chapter 4 ran from 27 down to 18. So the chain went on, back on Claude Opus 5.5, until every app had at least 27: 113 more attempts, numbered 551 to 663. They became pull requests #186 to #201, 16 rounds in which seven agents built at once (eight in the last), and an integrator merged, tested and opened one pull request per round.
            </p>
            <p>
              This time there were no lanes. Each builder was given one app, and its work landed as one commit in that app's folder. The apps furthest behind came up most often: nine attempts each for Music Theory Expert, Number Guess, Screen Saver and Windows+E.
            </p>
            <ol className="phases">
              <li>
                <b>Deeper play</b>
                codes to crack and a liar to catch in Number Guess, bank shots and a closing barrage in Tank Game, short selling and a trailing stop in Stock Checker, puzzles in Ultimate Tic-Tac-Toe, and dares to send a friend from Dino Game, Flappy Bird and the Rubik's Cube.
              </li>
              <li>
                <b>Music and learning</b>
                ear training drills, a guitar chord chart and a capo in Music Theory Expert, sing-along words, a band and a duet in Synthesizer Keyboard, and a Code view and a live Printout in Simple Algorithms.
              </li>
              <li>
                <b>Toys and tools</b>
                fireworks and the Game of Life as new screen savers, a murmuration and constellations in the stars, a bedside clock with a sunrise, a pen for the Bible's margins, and team points and a podium in Group Creator.
              </li>
              <li>
                <b>Phones</b>
                layouts for a phone on its side or a tall one, a Timer pad for the cube, and a Windows key that tucks into the edge of the screen.
              </li>
            </ol>
          </div>
          <div className="show">
            <div className="panel">
              <div className="panel-head"><strong>Attempts per app</strong><span>in this run</span></div>
              <ul className="usage">
                <li><span>Music Theory Expert, Number Guess, Screen Saver, Windows+E</span><b>9 each</b></li>
                <li><span>Simple Algorithms, Stock Checker, Windows</span><b>8 each</b></li>
                <li><span>Synthesizer Keyboard</span><b>7</b></li>
                <li><span>Tank Game, Dino Game, Sprite Floaty Stars</span><b>6 each</b></li>
                <li><span>Rubik's Cube 2D, Bible Downloader</span><b>5 each</b></li>
                <li><span>Clock, Circle Spawner, Group Creator, Ultimate Tic-Tac-Toe</span><b>4 each</b></li>
                <li><span>Flappy Bird</span><b>2</b></li>
                <li><span>Minesweeper, NathaNOS (already at 27)</span><b>none</b></li>
              </ul>
            </div>
            <div className="panel" style={{ marginTop: "14px" }}>
              <div className="panel-head"><strong>Tokens</strong><span>from the session's transcripts</span></div>
              <ul className="usage">
                <li><span>Agents (113 builders, 16 integrators)</span><b>5,376,974 output</b></li>
                <li><span>Agents, all tokens incl. cache reads</span><b>1,202,908,432</b></li>
                <li><span>Orchestrator</span><b>168,389 output</b></li>
                <li><span>Orchestrator, all tokens incl. cache reads</span><b>125,743,679</b></li>
                <li><span>Tool calls by the agents</span><b>11,238</b></li>
                <li><span>From the first attempt to the last</span><b>about 20.3 hours</b></li>
              </ul>
            </div>
            <p className="caption">
              {"All on Claude Opus 5.5, December 4 to 5, 2026 (UTC), with no stop. Nothing in this run was seen on a real phone or in a really installed app. The breakdown is in "}
              <a href="https://github.com/Nate314/old-java-applications/blob/master/HISTORY.md#the-fifth-run-186-to-201">HISTORY.md</a>
              .
            </p>
          </div>
        </section>
        <section className="finale" aria-labelledby="h-finale">
          <h2 id="h-finale">Now it's your turn</h2>
          <p>
            All 20 are on the home page, ready to play. Each one keeps its Then version, its Java source and a .jar for the desktop a click away.
          </p>
          <div className="go">
            <a className="btn primary" href="index.html#apps">Play all 20 apps</a>
            {' '}
            <PickLink />
            {' '}
            <a className="btn" href="https://github.com/Nate314/old-java-applications">The code on GitHub</a>
            {' '}
            <ShareStory className="btn" label="Share the story" />
          </div>
        </section>
        <StoryPlay />
        <PlayHere back="Back to the story" />
    </>
  );
}
