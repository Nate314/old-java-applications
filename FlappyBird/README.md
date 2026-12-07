# FlappyBird

A Flappy Bird clone. The bird falls under gravity and flaps upward; fly through the gaps between scrolling pipes. Hitting a pipe or the ground ends the game. The score (pipes passed) is drawn at the top center, and the best score is saved between runs.

It moves and sounds like the original Flappy Bird:

- The bird hovers on the title screen, tilts nose up with each flap and turns into a nose-down dive as it falls, and each flap stretches it for a moment and puffs a little air.
- Its wing beats. A flap lifts the wing over its back and sweeps it down hard before it settles along the body again; in a glide it rests there, in a dive it folds back, on the title screen it flutters twice to each bob (held still with reduced motion) and after a crash it hangs limp. The wing is drawn in code (`Wing.java`) over a bird picture that has none, at a tilt worked out from the flap's stretch and the dive, so a rewind plays it backwards too.
- The score is big white digits outlined in black, and it pops bigger with each pipe passed.
- A crash flashes the screen white, shakes it and scatters feathers (on the web page, when the system asks for reduced motion, it only scatters feathers); after hitting a pipe the bird drops to the ground before the game over screen rises into place. For half a second that screen ignores Space, a click or a tap, so a flap pressed at the moment of the crash does not skip it.
- Sounds on the MIDI synthesizer: a tick for each flap, a two-note ding for each pipe, a thud for a crash and a falling run of notes as the bird drops. M turns them off and on.

## Scenery in depth

The world behind the pipes is in layers that each go by at their own pace: the sky and the sun stay put, the clouds drift slowly, the far hills pass a little faster, the near hills and their trees faster again, the meadow faster still, and the ground keeps pace with the pipes. So the flight has depth, and the sun hangs low over the hills as they slide past it.

The layers are drawn in code (`Background.java`) from the shapes in `art/bg.svg`, scaled by the window's height alone and repeated sideways every 1.6 window heights. Before, the whole picture was one layer stretched to the window, so an upright phone squeezed the round clouds, the sun and the trees into tall narrow shapes; now they keep their shape in any window. A rewind puts every layer back where it was.

## Title screen

The title screen is a card in the scoreboard's teal glass and copper, under the name and the hovering bird: two course tiles side by side, the chosen one lit in copper with its record (Best, or today's ghost to race), and the flight guide's switch under them. Each is a button, so a phone can choose without keys: a tap on the other course's tile switches to it, a tap on the chosen tile starts the run, and a tap on the switch turns the guide on or off. A tap anywhere else flaps, as before. Under the card a prompt to flap breathes gently (still with reduced motion), with C, G and M named under it.

There are two courses, chosen on the title screen:

- **Endless**: new random pipes every run (the original game).
- **Today's course**: the pipes are seeded by the date, so every run on the same day meets the same pipes, and a new course starts each day. Your best run of the day is kept and flies beside you as a see-through ghost labelled with its score. Passing its score shows "You passed your ghost!", and a better run replaces it.

## The bird shows how it is done

A title screen left alone used to only hover, so a visitor who had not pressed anything yet, or the site's home page playing the game by itself, never saw a pipe. Now, after 6 seconds on the title screen without a key, click or tap, the title card gives way to a demo: the bird flies on from its hover through new pipes by itself (each opening at most a fifth of the way up or down from the last, `Pipes.gentle`, so the pilot gets through on any screen; on an upright phone's fully random pipes it got through 10 on only about a quarter of courses), with the score counting up and the sky turning, and each of its flaps sends out a white ring, so the rhythm a player taps is there to see. A line at the top reads "Demo: each ring is a flap. Space, click or tap to play". Any key, click or tap brings the title card back at once (that press is not a flap), and after 10 pipes the demo hands back to the title by itself. The demo is silent, keeps no records, and does not start with reduced motion.

The pilot (`Guide.pilot`) flies the next second twice, flapping now and not, each flown on by a player's habit (flap as the bird falls past a bird height above the bottom of the next opening), and flaps if that lasts longer; when both last alike it follows the habit. So it flaps about twice a pipe, as a player does, not in a flutter.

## Flight guide

Most first runs end at the first pipe or two, before the flap has a feel. So until your best reaches 5 pipes, the game flies the next second ahead for you, with the bird's own physics, and draws it in front of the bird: yellow dots for where it goes if you flap now, white dots for where it goes if you do not, and a red ring where either path would hit a pipe or the ground. Flap when the white path ends in a ring; wait when the yellow one does. A line under the score says which dots are which until the first pipe is passed.

Once your best reaches 5, the next title screen says "The flight guide steps aside (G brings it back)", and runs are flown without it. **G** turns the guide on or off, on the title screen or in flight (a note says which); a run flown with the guide brought back after that, even for part of the way, is practice, like a rewind: the score shows "Practice: the flight guide" and the run keeps no best score, no "New best!" and no ghost. While a rewound run waits, frozen, for the flap that flies on, the guide shows what that flap will do.

The paths come from `Guide.java`: it keeps the bird's state, flies a copy of it ahead step by step (moving it right as fast as the pipes scroll left, so the pipes can stay where they are), checks its round body against each pipe's shaft and flange and the ground as a real crash does, and puts the bird back.

## From sunrise into night

A long run is a day's flight. The sky starts at the sunrise the art is drawn at and turns a little with every pipe passed: clear blue noon by 10 pipes (Bronze), a purple and orange sunset by 20 (Silver), and night by 30 (Gold), when the pipes and ground darken, stars twinkle and a moon is up, while the bird stays bright. At 40 (Platinum) it is sunrise again, and the day goes round. Each pipe moves the sky a tenth of the way to the next time of day over about half a second, a rewind turns it back with the score, and every run starts at sunrise. With reduced motion the stars hold still.

The sky is drawn over the background picture in code (`Sky.java`): bands of color down to the horizon, blended between the four times of day, then the stars and moon, and a see-through wash over the pipes and ground.

## Fair crashes

A crash only happens where the drawings really meet. The bird used to count as the whole square picture around it, so a pipe brushing the empty corner beside its round body, or the see-through margin beside a pipe's shaft, ended the run. Now:

- The bird is its round body: the circle drawn in `art/bird.svg` (centre at 48, 54 of 100, radius 36), turning with the bird as it tilts. The beak and the tail tip do not count.
- A pipe is its shaft (inset 22 of 240 on each side, as drawn in `art/topPipe.svg`) and its flange, full width at the open end. The ground still counts from the bottom of the picture.
- Where the body met the pipe is marked with a pulsing yellow spark, through the fall and on the game over screen, so a crash shows what was hit. A crash into the ground has no spark.
- **D** (debug mode) draws these shapes: the body's circle and each pipe's shaft and flange.

## Room to fly on a phone

The opening between a pair of pipes is two pipe widths, but never less than 4.5 bird heights. The bird, its flap and its fall are sized by the window's height, so a flap rises about 1.75 bird heights in any window, while the pipes are sized by its width. Two pipe widths are 4.5 bird heights or more in any window at least 3:2 wide (about five on a 16:9 screen), so nothing changes there. A squarer window had less (4 on a 4:3 screen), and an upright phone (a 400 px wide page) about two or less: barely more than one flap of room. Now those openings are 4.5 bird heights, and the pipes still come at the same pace as in a wide window. `Pipes.gapHeight` works it out.

## Fly again in one tap

A crash used to lead back to the title screen, so every new try took two presses and a stop on the title card. Now Space, a click or a tap anywhere on the game over screen (once it has been up half a second) starts a new run straight away on the same course, and that press is the run's first flap. The title screen, to change course or turn the flight guide, is the **Title** button or **R**.

## A pause a thumb can reach

Pause and the sound were keys only (P and M), so a phone, or the game installed as an app of its own, had neither. Now a round button sits in the top right corner. In flight it is pause (two bars). On the title and game over screens it is the sound: a speaker with its waves, crossed out in red when the sound is off.

The pause screen dims the flight under "Paused" and a row of three buttons: **Title**, **Sound: on** or **Sound: off**, and **Resume**, the widest, in the pipes' copper. Space, P, or a click or tap anywhere else resumes too.

A resumed flight does not start at once. The game counts 3, 2, 1 over a second and a half with the bird held where it was, under "Get ready to flap", and a tick for each number; a flap pressed during the count is ignored, and P or the corner button pauses again. With the flight guide on, its dots show through the count what a flap will do. With reduced motion the numbers appear without swelling.

The flight also pauses by itself when the game's window loses the keyboard: another window or tab, a click on the page around the game, a phone switching to another app. Its pause screen then says "The game waited while you were away", so coming back never finds the bird already in a pipe.

`Pause.java` holds where the corner button and the row go, in the unit the title card and the scoreboard use, and which number the count shows.

## Dare a friend

A score is more fun to beat when it was flown on the same pipes. In the browser, the game over screen of a run that passed a pipe (and keeps its records, so not practice) has a **Dare** button at the end of its row, in pale gold; **F** does the same. It copies a dare to paste to a friend: "I flew Flappy Bird through 23 pipes. Can you beat that on the very same pipes?" and a link to the game's page with `?flap=` and the run's pipe seed and score (`?flap=9ix.23`). Endless runs now each start from a seed the game picks (30 bits, so the link stays short), and a dare from today's course carries the day's seed.

The friend who opens the link finds the title card's first tile turned into **FRIEND'S DARE**, "Their very pipes", "Beat 23", already chosen. Their runs meet the same pipes as the sender's, as shares of their own window (as today's course does, so a phone and a wide screen get the same course), and passing the score shows "You beat your friend!". Their game over screen says how it went, "You beat your friend's 23!", "A tie with your friend's 23" or "Your friend's 23 stands: 2 more pipes win", over the medal line (not for a practice run), Fly again flies the same pipes again, and their own Dare sends them back with their score. Picking the other course (C or its tile) forgets the friend's dare. Runs on a friend's pipes count toward the best score as any endless run does. A damaged link opens the game as usual. The desktop game has no page to link to, so it shows no Dare.

`Dare.java` writes the dare and its link and reads one back.

## Rewind a crash

Crashed? Press **Z** (or Backspace), or click or tap the **Rewind and fly on** button on the game over screen. The last 2.5 seconds of flight play backwards at three times speed, tinted like an old video tape winding back (scan lines, a rolling band and a blinking REWIND sign, with a quick falling run of bells). The game then waits, frozen, until you flap to fly on from there, and the same pipes come back, including the ones that had not appeared yet. While you fly on, the path you flew into the crash stays drawn as white dots, scrolling with the pipes, with a red cross where you crashed, so you can see what to fly around.

A run with a rewind in it is practice: the score shows "Practice: 1 rewind" under it, and its game over screen says "(practice, not a record)". It does not set a best score, a "New best!", or today's best run and ghost. You can rewind again after each crash; each rewind goes back as far as you have flown since the last one, up to 2.5 seconds.

## Medals and records

The game over screen shows your score, best and today's best, and a medal: Bronze at 10 pipes, Silver at 20, Gold at 30 and Platinum at 40 (the thresholds of the original Flappy Bird), with how many more pipes the next medal needs. In endless mode, beating your best score shows "New best!" during the run.

The game over screen is a scoreboard in the game's own colors: "Game Over" in the score's outlined lettering, then a panel of deep teal glass (the bird's color, with the sky showing through) in a copper rim like the pipes. The medal sits centered on top, and under it a row of tiles reads SCORE, BEST and (once there is a today's best) TODAY. The score counts up from 0 once the screen has risen (in up to 0.8 s), then the medal lands with a small bounce and a sparkle keeps glinting on it, and a best or today's best the run just beat lights its tile in copper and reads NEW BEST or NEW TODAY. With no medal yet, an empty ring shows the pipes the first one needs (10). Under the panel come the medal line, the practice note for a practice run, and a row of buttons: **Title** (back to the title screen), **Rewind** (once there is flight to rewind) and **Fly again**, the widest, in the pipes' copper with a soft glow (held still with reduced motion). With reduced motion the numbers, medal and NEW labels show at once and the sparkle is off. The layout is measured in one unit that fits both the window's height and a narrow page's width, so the panel stays whole on a phone. Platinum is an icy blue so it does not pass for Silver.

## Controls / usage

- **Space**, or a **click** or **tap** anywhere in the game: end the title screen's demo, start from the title screen, flap, or (on the game over screen) fly again on the same course. The game over screen's Title button goes back to the title screen.
- **Z** or **Backspace**: after a crash, rewind the last 2.5 seconds and fly on from there (practice). The game over screen's Rewind button does the same.
- **M**: sound off / on (also the corner button on the title and game over screens, and the pause screen's Sound button).
- **C**: on the title screen, switch between endless pipes and today's course (or click or tap the other course's tile).
- **G**: turn the flight guide on or off, on the title screen (or click or tap its switch) or in flight (it is on by itself until your best reaches 5; after that, a run guided even part of the way is practice).
- **F**: in the browser, on the game over screen of a run that passed a pipe: copy a dare with a link to the same pipes (also the Dare button).
- **P**: pause a flight, or resume it after a count of 3, 2, 1 (also the corner button in flight; on the pause screen Space, a click or a tap resumes). A flight pauses by itself when the window loses the keyboard.
- **R**: reset the game to the title screen (also from the game over screen).
- **D**: toggle debug mode. Draws hitboxes (the bird's round body, each pipe's shaft and flange), shows a debug text panel, and on collision shows "COLISION" instead of ending the game.
- **Up / Down**: increase / decrease the debug text font size by 5.
- **T**: rotate the loaded images one slot (ground, top pipe, bottom pipe, bird). Takes effect on the next reset. Prints "test".
- **Argument**: an optional integer, e.g. `java flappyBird.Main 120`: the game speed in steps per second. Defaults to 120 if omitted or not a number (the original `run.bat` passed 120; the original code printed it but never used it). In the browser the page's address follows it, for Dare and a friend's `?flap=`.
- The inside of the window is 3/4 of the screen size, centered, with the title bar and borders around it. (The game used to size its picture to the whole window, so the borders cut off its right and bottom edges, and in an installed app the picture ran past the window and pushed the corner button partly off screen.)
- The best score is stored in `.flappybird-highscore.txt` in your home folder, and today's best run in `.flappybird-today.txt` (the date, the score, and the bird's height every 4 game steps in thousandths of the window height, so the ghost replays at any window size). A file from an earlier day is ignored.

## Code layout

- `src/flappyBird/Main.java`: the `JFrame`; sizes the window, parses the argument, wires the key listener and pauses the flight when the window loses the keyboard.
- `src/flappyBird/GamePanel.java`: loads images; a Swing timer runs fixed game steps based on elapsed time, then repaints. Draws the game, the ghost and the title, pause and game over screens (with the medal), the tilted bird, its puffs and feathers, the game over buttons (Title, Rewind, Fly again), the crash's flash and shake; checks collisions, handles keys, clicks and the saved best score, records the run for today's course, and runs a rewind (tape, backwards playback, the frozen wait and the last flight's path).
- `src/flappyBird/TitleCard.java`: where the title screen's title, card, course tiles, guide switch and prompt go, in one unit that fits any window, and which part a click lands on.
- `src/flappyBird/Dare.java`: a friend's dare: the pipes' seed and the score, written into a link (`?flap=`) and read back from one, and how a friend's run went against it.
- `src/flappyBird/Pause.java`: where the corner button (pause in flight, the sound elsewhere) and the pause screen's row of buttons go, and the count a resumed flight starts with.
- `src/flappyBird/Sky.java`: the time of day the score has reached: the sky's colors at sunrise, noon, sunset and night and the blend between them, the stars and the moon, and the dimming of the pipes and ground.
- `src/flappyBird/Guide.java`: the flight guide: the bird's next second with and without a flap, as body positions, ending where it would crash; and the demo's pilot.
- `src/flappyBird/Hitbox.java`: what counts as touching a pipe: the bird's round body (turned with its tilt) against a pipe's shaft and flange, and where they touch.
- `src/flappyBird/Rewind.java`: the rewind tape: the last 2.5 seconds as one moment per game step (what the bird, pipes and background remember), given back newest first, and the path into the crash.
- `src/flappyBird/Sounds.java`: the flap, pipe, crash, fall and rewind sounds on the MIDI synthesizer, opened on a background thread.
- `src/flappyBird/DailyCourse.java`: today's course: the date's pipe seed, today's best score and ghost, and its file.
- `src/flappyBird/Wing.java`: the bird's wing: its tilt through a flap, a glide, a dive, the title screen's flutter and a crash, and its drawing.
- `src/flappyBird/Bird.java`: bird position, gravity and flap, its tilt (nose up after a flap, diving as it falls) and the stretch of a flap.
- `src/flappyBird/Pipes.java`: generates pipe pairs endlessly from a random source as they scroll in (a seeded one for today's course), drops them once off screen, and counts the pairs passed. It keeps every gap it has made, so pipes put back by a rewind scroll on into the same pipes.
- `src/flappyBird/Background.java`: the scenery in depth: a still sky with the sun, then clouds, far hills, near hills with trees and the meadow, drawn once from `art/bg.svg`'s shapes at the window's height, each scrolling at its own pace and wrapping around, and the ground at the pipes' pace.
- `src/flappyBird/Position.java`: x/y plus collision x/y.
- `src/*.jpg`, `src/*.png`: the game images.

## Running

From the repo root: `./run.ps1 old FlappyBird` (or `./run.ps1 old FlappyBird -Build` to build a jar).

Images are loaded by relative path (`bg.jpg`, `bird.png`, ...), so the working directory must be `FlappyBird/src`. The downloadable `FlappyBird.jar` on the site carries them and unpacks them into `~/.oldjava/FlappyBird` before it starts (see [Download .jar](../web/README.md#download-jar)).

The images are original art for this repo (a teal bird, copper pipes, hills at sunrise and a grassy ground strip), drawn as SVG in `art/` and rendered to these files by `web/art.ps1`. The bird is drawn without its wing, which the game draws so it can beat. The game draws its scenery from `art/bg.svg`'s shapes in code (see Scenery in depth); `bg.jpg` is still rendered from it but no longer drawn by the game. They replaced the original Flappy Bird game's art, which the recovered jar had used; the old files remain in the git history.

## Self-check

`test/flappyBird/CourseCheck.java` checks that the same day gives the same pipes and the next day different ones, that only a better run replaces today's ghost, that the ghost fills in the steps between samples and ends with its run, that the course file loads back the same ghost while a file from another day or a broken one is ignored, and the medal names and lines. `test/flappyBird/RewindCheck.java` checks that the rewind tape keeps only its latest moments and gives them back newest first with the path into the crash, that pipes put back from memory scroll on into exactly the same pipes (including pairs not yet made), and that a bird put back flies the same way again. `test/flappyBird/HitboxCheck.java` checks the body's place as drawn and as it tilts, the shaft and flange of a top and a bottom pipe, that the picture's empty corner over a flange and the margin beside a shaft are not crashes, and that a body dipping into a flange or brushing a shaft is, at the spot it touches. `test/flappyBird/SkyCheck.java` checks that sunrise leaves the art as drawn and 40 pipes come round to it again, that a time of day fades in from a clear sky in its own color rather than through black, and that the stars come out through dusk and are gone by day. `test/flappyBird/TitleCheck.java` checks, for wide, narrow and square windows, that the title card sits under the hovering bird and its key line above the ground, that both tiles fit in it, and that a click on each tile and the switch picks it while one above the card, on the prompt or on its rim flaps, and that the game over screen's Title, Rewind, Fly again and Dare buttons sit in a row inside the scoreboard without overlapping, Fly again the widest, each taking its own clicks. `test/flappyBird/DareCheck.java` checks that 200 seeds of endless runs and of today's course and their scores come back from a dare's link (among other parameters too), the dare's words, that damaged links are turned away, what the game over screen says of a win, a tie and a loss, and that a dare's seed flies the very same pipes while another seed does not. `test/flappyBird/GuideCheck.java` checks that the guide leaves the bird as it was, that without a flap the path falls and with one it rises first, that its first dot is exactly where the bird then flies, that a path into a pipe or the ground ends at the crash, that a flap's rise fits 2.5 times in an upright phone's pipe opening while a wide window's opening is unchanged, and that the demo's pipes move a fifth of the range at most from one opening to the next and its pilot flies 10 of them on each of 40 seeds without a crash, with more than one flap and fewer than four a pipe. `test/flappyBird/WingCheck.java` checks that a glide rests the wing and a dive folds it, that a flap starts from rest, lifts the wing, then sweeps it down below rest and brings it back without a jump, and that the title screen's flutter holds still with reduced motion. `test/flappyBird/DepthCheck.java` checks that each nearer layer of scenery scrolls further than the one behind it with the ground at the pipes' pace, that every layer wraps at its tile, that a rewind puts them all back, and that a cloud and a hill are drawn where the art puts them, scaled by the window's height. `test/flappyBird/PauseCheck.java` checks, for wide, narrow, square and upright phone windows, that the corner button is on the screen, clear of the score and above the title's name, with only its own disc a hit, that the pause screen's title, line, row and hint follow each other above the ground with each button taking its own clicks, and that the count goes 3, 2, 1 one at a time with the same time for each number. From `FlappyBird/`:

```
javac -d ../out/check/FlappyBird src/flappyBird/*.java test/flappyBird/*.java
java -ea -cp ../out/check/FlappyBird flappyBird.CourseCheck
java -ea -cp ../out/check/FlappyBird flappyBird.RewindCheck
java -ea -cp ../out/check/FlappyBird flappyBird.HitboxCheck
java -ea -cp ../out/check/FlappyBird flappyBird.SkyCheck
java -ea -cp ../out/check/FlappyBird flappyBird.GuideCheck
java -ea -cp ../out/check/FlappyBird flappyBird.TitleCheck
java -ea -cp ../out/check/FlappyBird flappyBird.WingCheck
java -ea -cp ../out/check/FlappyBird flappyBird.DepthCheck
java -ea -cp ../out/check/FlappyBird flappyBird.PauseCheck
java -ea -cp ../out/check/FlappyBird flappyBird.DareCheck
```
