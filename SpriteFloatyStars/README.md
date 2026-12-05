# SpriteFloatyStars

A background program written in Java that animates colored dots ("stars") on a blue field. A small settings window picks the mode, window size, star count and star size, then opens the animation. The stars in that window now answer the mouse: hold to pull them all in, let go to fling them out (see Playing with the stars). A sixth mode, **Orbits**, turns the field into a small galaxy: the stars fall round suns you place and drag, and **Dance** sets the suns falling round each other, carrying their stars. A seventh, **Sky writing**, has the stars spell a message you type, or line up along a picture you draw with the mouse or a finger; the picture is kept, and **Show** has the stars turn from your words into your picture and back. In the browser, **Send** copies a link to your sky: whoever opens it sees your message and picture in their own stars. Mode 5, **Flock**, is a murmuration: the stars wheel as one flock and swerve from the pointer or from a **Hawk** that hunts them. **C** (or **Lines**) turns on **constellations**: near stars are joined by faint lines as they move, in every mode. **S** turns on **star music**: every star rings a note as it bounces, swings past a sun or lands in a letter. It also has **Star Catcher**, a game played over those same animations.

## Pick a sky

The settings window used to offer seven modes by number ("Mode 1" to "Mode 7") with nothing to say what each one was. Now every mode plays live in a small tile above the fields, four on top and three below, each named in its corner ("1 Drift" to "7 Sky writing"):

- **Point** at a tile: a white frame lights round it and the line under the tiles says what that mode does. With the pointer away, the line describes the mode chosen in the Mode list, whose tile keeps a gold frame.
- **Click** a tile: that mode is chosen in the Mode list and its window opens at once, with the X/Y, Number and Size fields as they are (as OK would). The Mode list and OK still work as before, from the keyboard too.
- On a screen narrower than 580 px (a phone held upright, in the browser) the settings window takes the screen's width: the tiles are bigger, two to a row in four rows, the line about a mode wraps onto two lines, and the fields take two rows (Mode and X/Y, then Number, Size and OK).
- The tiles are small fields of their own (60 stars, or 160 in Orbits and Sky writing, which spells HELLO), started a few seconds in so a Burst has already spread and the letters have formed. They stop moving while Star Catcher has the settings window hidden, and hold still as a picture when the browser asks for reduced motion.

## Playing with the stars

The original animation only played to itself. Now the mouse (or a finger, in the browser) reaches into it:

- **Hold** the button anywhere on the field: every star is pulled toward the pointer. The stars keep their own drift, so they swing through the pointer and swarm round it, under a glowing ring that grows while you hold. Drag to lead the swarm round the window.
- **Let go**: the stars near the pointer burst away from it, harder the longer you held (full strength after 1.5 seconds), and a ring spreads out from the spot. Then each star glides back to its own drift.
- **Click** (press and let go at once): a small burst.
- **Rest** the pointer on the field: the stars near it slide out of its way.
- In the bouncing modes (2 to 4) a flung star bounces off the edges; in the drifting modes (1 and 5) it wraps round to the other side.
- **1** to **7** (or the number pad): start the stars over in that mode, with the same number of stars, sized to the window as it is now. **N**: the next mode. The mode's name shows in the top left corner for a moment ("Mode 3: Compass", by the names Star Catcher gives its nights).
- **Space**: a burst from the middle of the field.
- **T**: trails on or off, in any mode. With trails on, each frame fades the last one instead of clearing it, so every star draws the path it took, fading in about a second.
- **C**: constellations on or off, in any mode (see Constellations).
- **S**: star music on or off (see Star music).
- **H**: show or hide the lines of help along the bottom. They show when the window opens (and when Orbits starts) and fade after 9 seconds. In a window narrower than a line, each line wraps.
- **Left / Right**: the previous or next mode, as the arrows on the buttons do.

## The buttons along the bottom

The keys above were the only way to change a sky, so on a phone (no keyboard) a stars' window could only be pulled and flung. Now a row of buttons sits along the bottom of every stars' window, and each one presses its key:

- **◀** and **3 Compass ▶**: the previous and next sky, by name (a press on the name goes on to the next one, like N).
- **Trails** (T) and **Music** (S): lit gold while on. **Burst** (Space): a burst from the middle. **Help** (H): the lines of help, lit while they show; they now sit just above the buttons and only say what the pointer does, since the keys are on the buttons.
- **Lines** (C): the constellations, lit gold while on.
- **Hawk** (K), in Flock: sends a hawk to hunt the flock, lit gold while it flies; again calls it off (see Flock).
- **Dance** (G), in Orbits: sets the suns falling round each other, lit gold while they dance; again holds them still (see Dance).
- **Write** (Enter), in Sky writing: starts a message, and reads **Done** while you write (the browser's Keyboard button brings up a phone's keyboard). **Draw** (D), beside it: lit gold while a drag draws; while it is on, **Undo** (Z) stands where Write does. **Show** (O) joins them once there is a picture (see Show), lit gold while it plays, and in the browser **Send** (L) after them (see Send).
- In a window at least 560 px wide each button shows its key in a small keycap after its name; narrower (a phone), the keys are left off and the buttons take two rows. Every button is at least 40 px tall, for a fingertip.
- The buttons fade to a faint ghost 9 seconds after the pointer last moved (or a key was pressed), so the sky is left nearly clear, and light up again when the pointer moves or the field is touched. A ghost still answers a press, so a finger finds a button where it saw it. While a message is being written they stay lit. A press on a button never pulls or bursts the stars.

## Constellations

The stars only ever showed as dots, so a sky of a thousand of them read as noise. Now **Lines** (C) joins every two stars closer than an eighth of the window's short side (at least two and a half stars wide) with a thin pale line, brighter the closer they are, so the sky draws its own constellations and redraws them as the stars move: a web that tears and mends in Drift, a net round the flock in Flock, rings of threads round each sun in Orbits, and letters joined up like handwriting in Sky writing. The pointer resting on the field draws gold threads to the stars near it, as if holding them on strings (not while pulling, when every star crowds in). The lines go over the trails, so they do not smear. At most 2500 lines are drawn a frame, so a crowded sky stays smooth; the stars are sorted into a grid of reach-sized cells, so each one only looks at its neighbours. Lines starts off in every sky, and Star Catcher and the tiles have none.

## Star music

**S** turns the field into a music box (and back). Each note is one of the pentatonic scale from middle C up two octaves, so any mix of them sounds right, and a small ring spreads from the star that rang it, gold for low notes through green to sky blue for high ones:

- In the bouncing modes (2 to 4) a star rings as it bounces off an edge: higher toward the top of the side edges, and toward the right of the top and bottom edges. In the drifting modes (1 and 5) it rings as it wraps round an edge, more softly.
- In Orbits a star rings each time it swings across the line out to the right of its nearest sun, higher the closer it goes round, so the inner stars tick quickly and high and the outer ones slowly and low.
- In Sky writing a star rings as it lands in its letter, higher further along the message, so typing a letter or letting go after a pull plays the stars home.
- A click, a fling or **Space** strikes a low chord, louder for a harder burst.
- With hundreds of stars, only one note starts in any 0.07 seconds, and the same note not again within a quarter of a second; each rings for about a third of a second.

The music starts off each time a window opens, and the badge in the top left corner says "Star music on" or "off". It plays on the MIDI synthesizer (the Crystal sound) on the desktop, and on the page's own synthesizer in the browser; with no synthesizer the rings still show. Star Catcher's sky and the settings window's tiles stay silent.

## Flock (Mode 5)

Flock used to be Drift with one rule: two stars that overlapped averaged their speeds, so the sky drifted left and down in clumps. Now every star is a bird in a murmuration:

- Each bird turns the way the birds within about three and a half spacings of it are heading, closes in on them, and keeps out of the way of any nearer than its spacing (six tenths of the Size setting, at least 5 px). So the sky folds into flocks that wheel and stream together, splitting and merging as they meet. The birds fly any way, at an even speed (slower in a small window), and wrap round the edges.
- They are drawn as short white streaks along the way they fly, so the stream of a flock shows.
- **Move the pointer** through the flock: the birds within about eight spacings of it turn away hard (and may dash at up to twice their speed), and the turn runs on through the flock as a ripple. A pointer left still for 1.5 seconds is a perch, not a danger, and the birds close back over it.
- **Hawk** (or **K**): a dark hawk edged in gold sweeps in from the left edge and hunts, turning toward one bird after another (a new one every 3 seconds), a little faster than the birds fly. The birds scatter round it, so it carves a moving hole through the murmuration. Hawk again calls it off, and so does another sky. It works with a finger, where a pointer only moves while it pulls.
- **Hold**, **let go**, **click** and **Space** pull and fling as ever; once let go the birds find each other again. **T** trails show the flocks' paths.

## Orbits (Mode 6)

The five original modes move each star in a straight line. Orbits gives them gravity. It opens on a dark night sky with one sun in the middle and every star on a circle round it, going round at the speed that keeps it on that circle: the inner stars fast and white hot, the outer ones slower, through blue-white, gold and orange to rose and violet. Trails come on with it, so the circles draw themselves.

- **Click** anywhere: a new sun grows in there. Every star feels every sun, so the neat circles bend into loops and tangles, and stars pass from one sun to another. Up to four suns: a fifth takes the place of the oldest.
- **Drag a sun** to move it; the stars round it follow, and the ones it passes are pulled along. Let go of it at (or past) the edge of the window to take it away (it turns red when letting go would do that). On the desktop a right click on a sun takes it away too.
- **Hold** on empty sky: the pointer pulls as in the other modes, but there are no brakes in space, so the stars keep what they gain and swing round in new orbits. Letting go after a hold, and **Space**, burst at about a third of their strength in the other modes.
- A star that falls into a sun, or is flung far off, starts again on a circle round one of the suns, so the number of stars stays the same. With no suns left the stars drift and wrap round the edges until a click places one.
- Stars are drawn a third of the Size setting across in this mode (at least 2 px), so a thousand of them still show their paths. An orbit takes about as long in any window size (gravity grows with the window).

### Dance

The suns used to stand where they were put, so after a few turns every sky settled into the same loops. Now they can move too:

- **Dance** (or **G**) sets the suns falling round each other: each one starts on the circle round the suns' middle that their pull keeps it on, and takes its own stars with it, so two suns waltz like a pair of small galaxies, and three or four tangle. A lone sun first gets a partner, about a third of the window away toward the middle. The badge says "The suns dance".
- The suns pull each other (softened, so two that meet pass through) and bounce off the edges of the window, so a dance never leaves it.
- Only a close orbit lasts round a dancing sun: the others' pull tears the far ones off, and the stars slingshot across the sky. A star that leaves the window starts again on a close circle round a sun, so the suns gather tight swarms as they go.
- **Click** to place a sun: it joins the dance, already going round. **Drag a sun** and let go while moving: it is thrown, at the speed it was dragged (up to 4 px a step, as fast as any sun goes). Dropping it at the edge still takes it away.
- **Dance** again holds the suns still where they are, and their stars lose the suns' speed with them. A new Orbits starts still.

## Sky writing (Mode 7)

The stars spell a message on a dark sky, in a 5 x 7 pixel font (the one CircleSpawner's words use), colored along the message from gold through orange, rose and violet to sky blue. It opens on HELLO, or on the message you kept last time, with the stars flying in from all over the sky and the trails on, so each letter draws itself in streaks of light.

- **Enter**: write your own message. Every key now types: letters, digits, spaces and `! ? . - ' : , &` (other keys are left out, lower case comes out as capitals), up to 40 of them, and **Backspace** erases. Each letter typed sends stars swooping into it as it appears, and a blinking caret shows where the next one goes. **Enter** (or **Esc**) keeps the message, and the other keys work again.
- The message wraps onto as many lines as make its letters biggest in the window, and is laid out again when the window changes size.
- Every star has a place in one dot of a letter and glides to it, swaying a little round it and twinkling. The stars go to the dots in the order they stand from left to right, so a new message sorts them across the sky without a tangle.
- Erase the whole message and the stars spread out over the sky until you type again.
- **Hold**, **let go**, **click** and **Space** pull and fling the stars as in the other modes; once let go, they find their letters again. **Up / Down** add or take away a star; the letters share out the stars there are.
- The message is kept in `.spritefloatystars-message.txt` in the user's home folder, so the next Sky writing opens on it.

### Draw

Writing needs a keyboard, which a phone only raises when asked. **Draw** (or **D**) needs a finger:

- With Draw on (the button is lit gold), a **drag** across the sky lays down a line, and the stars leave the letters and line up along it while you draw, colored from gold at the picture's left to sky blue at its right. Each further drag adds a line, and the lines share out the stars. A tap leaves a single knot of stars (the dot of an i).
- **Undo** (or **Z**) takes the last line away. With none left the stars go back to the message.
- **Draw** again turns the pen off and the picture stays: now a hold pulls the stars off it and letting go flings them, and they find their lines again, as they do their letters.
- **Write** (Enter) puts the picture away and writes the message again.
- A picture keeps its shape when the window changes size. It may hold 3000 points in all (a few screens' worth of scribble); past that a drag draws no more until Undo.
- The picture is kept: each line is saved as it is let go (and each Undo too) in `.spritefloatystars-picture.txt` in the user's home folder, one line of `x,y` shares of the window per line drawn, so the next Sky writing opens on the picture, with Draw off, at the window's size then. With every line undone, or the picture put away by Write, the file goes and the next Sky writing opens on the message.
- While Draw is on, a resting pointer does not push the stars out of its way, so the end of a line just drawn closes up.

### Show

A picture used to replace the message until Write put it away. Now the two can share the sky:

- With a picture and Draw off, **Show** (or **O**) starts a show: the stars leave the picture and fly into the message, and every 5 seconds they turn from one to the other, ringing as they land when star music is on. Pull and fling as ever; the stars find whichever is showing.
- **Show** again stops on the picture. **Draw** stops it too, so the picture being drawn on is in view, and **Write** puts the picture and the show away.

### Send

A message and a picture in the stars could only be seen on the screen they were made on. Now, in the browser, a sky can be sent:

- **Send** (or **L**) stands after Draw (and Show) in Sky writing, once there is a message or a picture, and not while writing or drawing. It copies a link to the page that carries the message and the picture, and the badge says "Link copied: send it to a friend". Paste it in a message to anyone.
- Opening the link (after Play on the title screen, or at once in an installed app) opens Sky writing straight away on the sky it carries, with the badge "A sky sent to you": the stars fly into the message, and with a picture Show is on, so they turn between the two.
- A sky from a link is not kept: the visitor's own kept message and picture stay as they were for their next Sky writing. They can Write or Draw on it and Send their own link back.
- The link holds the message after `?sky=` (letters and digits as they are, a space as `_`, each other mark as `-` and a digit), then `~` and the picture's lines, split by `.`, each point as two characters on a 64 x 64 grid, with a point in the same square as the one before left out. Nothing in it needs escaping. A damaged link opens the app as usual.
- On the desktop there is no page to link to, so there is no Send.

On a phone, either way up, the site's controller no longer shows Star Catcher's D-pad under the stars' windows (Flock included): Star Catcher is played by tapping, and the stars' windows have their own buttons.

## Star Catcher

**Play Star Catcher** at the top of the settings window opens the game in its own window (640 x 480) and hides the settings window until the game window is closed.

On a screen narrower than 580 px (a phone held upright, in the browser) the game stands upright instead of shrinking a 640 x 480 field: its window takes the screen's width and as much of its height as there is (600 to 760 px), so the stars and black holes are drawn and caught at full size. The night cards sit two to a row, the bar at the top takes two rows (the night and the clock, then the catch count), the lines say "Tap" instead of naming keys, and the result card's buttons read Again, Next night and Nights.

Click the gold stars before the clock runs out, and stay off the black holes. Each night starts with 30 seconds and asks for a number of gold stars; a few are on the field at a time, and each one caught is replaced somewhere else. Every night flies over one of the original five animation modes, drawn small and dim as its sky:

- **1. Drift** (Mode 1 sky): catch 6, no black holes.
- **2. Burst** (Mode 2): catch 8, 1 black hole. Black holes cost 3 seconds.
- **3. Compass** (Mode 3): catch 10, 2 black holes, faster stars.
- **4. Confetti** (Mode 4): catch 12, 3 black holes. Stars twinkle out after 5 seconds and appear elsewhere.
- **5. Flock** (Mode 5): catch 12, 3 black holes, two stars at a time, twinkling out after 4 seconds.
- **6. Supernova** (Mode 2): catch 15, 4 black holes that pull the stars in and swallow them.

- A click within 8 px of a gold star catches it, even if it also touches a black hole. A click on a black hole takes 3 seconds off the clock.
- **Lasso**: a star used to be caught only by a click right on it. Now a drag draws a loop of light, and letting go with its end back within 60 px of its start, round at least a 50 px square of sky, catches every gold star inside at once. While the loop would close it is drawn shut and lit. Each star it holds counts as a catch in a row, so a loop round three starts a combo, and the stars fly into the count one after another; the badge says "Lasso x3". A black hole inside spoils it: nothing is caught, the loop flashes red ("Black hole in the loop") and it costs 3 seconds, as a click on the hole does. The stars and holes keep moving while you draw, so what counts is what is inside when you let go. A loop never catches past the night's goal, and a stroke that does not close catches nothing and costs nothing (the press that began it still catches or misses as a click).
- Catches each within 1.5 seconds of the last make a combo: from the third catch in a row on, each one adds half a second to the clock. A miss or a black hole ends it.
- Catching a night with 10 or more seconds left is three stars, with 5 or more two stars, and in time at all one star. Catching a night opens the next one.
- The menu shows the six nights as cards with their stars and best time left (locked nights show a padlock). The clock bar in the game is marked at 10 and 5 seconds, and turns orange and then red as it passes them.
- A caught star flies up out of the field, trailing fainter stars, into its place in the catch count at the top, which lights and pops as it lands (in under half a second, so the count is never behind for long). A black hole tints the field red for a moment, and the seconds it took stay on the clock bar in red before draining down to the new time, so you can see what the mistake cost.
- **Pause**: the button at the right end of the bar (or **P**) stops the clock and the stars and dims the field under a Paused card that says how many gold stars and seconds are left, with Resume, Again and Nights. Tapping it is the way back to the menu on a phone, which has no Esc key; the same button (now a gold play arrow) or **P**, Space or Enter resumes.
- After a night, a card shows the stars won (with "New best!" when more time was left than before), and Again, Next night and Nights.

The most time left for each night caught is saved to `.spritefloatystars-nights.txt` in the user's home folder, one `NIGHT=stars,tenths` line per night (for example `DRIFT=3,142` for three stars and 14.2 seconds left).

## Controls / usage

Settings window:

- **Play Star Catcher**: open the game (see above).
- **The seven tiles**: each mode playing live; click one to open it (see Pick a sky).
- **Mode**: Mode 1 to Mode 7.
  - Mode 1: white stars at random positions drift left and down, wrapping at the edges.
  - Mode 2: stars burst from the center and bounce off the edges, colored by position.
  - Mode 3: same burst and bounce, colored by direction (red, green, magenta or cyan).
  - Mode 4: stars start at random positions and bounce off the edges, each in its own random color.
  - Mode 5: Flock, a murmuration with a hawk (see above), new.
  - Mode 6: Orbits (see above), new.
  - Mode 7: Sky writing, with Draw (see above), new.
- **X/Y**: animation window width and height (default 800 x 800, or the screen's width or height where it is smaller, so a sky opens the shape of the browser's stage: wide on a laptop, upright on a phone).
- **Number**: star count (default 1000, any size; with a smaller default window, as many fewer as keeps the sky as full: 1000 for each 800 x 800, at least 100).
- **Size**: star diameter in px (default 20).
- **OK**: open a new animation window with those settings. Each click opens another window. If a field is not a positive whole number, the settings title says so and no window opens.

Animation window:

- **Up / Down arrows**: add or remove one star. **Left / Right arrows**: the previous or next mode.
- **The buttons along the bottom**: ◀ and the sky's name ▶, Trails, Lines, Music, Burst, Hawk (Flock), Dance (Orbits), Write, Draw, Show and Send (Sky writing) and Help, each pressing its key (see The buttons along the bottom).
- **Mouse**: hold to pull, let go to fling, click to burst (in Orbits: click to place a sun, drag a sun to move it); **1** to **7**, **N**, **T**, **C**, **S**, **Space** and **H** as in Playing with the stars.
- **K** (Flock): send the hawk, or call it off.
- **G** (Orbits): Dance, the suns fall round each other; again holds them still.
- **Enter** (Sky writing): write the message; while writing every key types, and Enter or Esc keeps it. **D**: Draw, **Z**: Undo, **O**: Show, **L**: Send (in the browser).

Star Catcher window:

- **Mouse**: click a night's card to play it; click gold stars, or drag a loop round them; click the buttons on the result card.
- **Arrow keys**: pick a night on the menu; in a night, move a net (a ring with crosshairs) around the field. **Space** or **Enter** catches under the net.
- **1** to **6**: play that night, if it is open. **Enter**, **Space** or **N** on the menu plays the chosen night; after a night they play the next one (or the same one again if the next is still locked).
- **P** (or the pause button): pause the night; P, Space or Enter resumes.
- **R**: play the night again. **Esc** or **M**: back to the menu.

Closing the settings window exits the program. Closing an animation window (or the Star Catcher window) goes back to the settings window, so a first look at one sky is one click from the next tile; the closed window's stars stop and any star music still ringing is let go. An animation window's title names the mode playing ("Sprite Floaty Stars: Orbits") and follows 1 to 7 and N. If a stars' window is open then, it comes to the front and keeps the keyboard, so the first key (Space, a number) reaches the stars rather than pressing Play Star Catcher again. No command-line arguments.

## Code layout

- `src/animate2/Animate2Main.java`: entry point; shows the `SettingsFrame`.
- `src/animate2/SettingsFrame.java`: the settings window; parses the fields and opens an `AnimationFrame`, or a `CatchFrame`.
- `src/animate2/SkyPicker.java`: the settings window's seven live tiles, the line describing a mode, and a click on a tile opening it.
- `src/animate2/AnimationFrame.java`: the animation window holding a `StarField`.
- `src/animate2/StarField.java`: star positions, velocities and colors; moves them on a 15 ms Swing timer (scaled by the time since the last tick, so the speed does not depend on the machine) and draws them for each mode. Each star also has a kick from the pointer (the pull, the wake and bursts) that dies away by itself, and the field draws the pull's glow, the burst ring, the mode name and the help. Star Catcher makes one without a timer or pointer and moves and draws it as its sky.
- `src/animate2/SkyDock.java`: the buttons along the bottom of a stars' window: which there are for the mode, laid out in centred rows from the bottom up, drawn (lit, under the pointer, fading), and which key a press finds. `StarField.key` handles a key the same whether it was pressed or came from a button.
- `src/animate2/Constellation.java`: Lines (C): which stars are near enough to join (through a grid of cells), the lines and the pointer's threads drawn, at most 2500 a frame.
- `src/animate2/StarHand.java`: the mouse on an animation window's field: a press on a button presses its key; otherwise press starts the pull, release flings, moving sets where the pointer rests; in Orbits, a press on a sun drags it.
- `src/animate2/Flock.java`: Mode 5: each bird's turn by its neighbours (found through a grid of cells), away from a moving pointer and the hawk, its even speed, the hawk's hunt, and the streaks and the hawk drawn.
- `src/animate2/Orbits.java`: Mode 6: the suns, gravity on every star (in steps of at most one, with a speed cap and softened close passes), stars starting again after falling in or flying off, Dance (the suns pulling each other, set going round their middle, bouncing off the edges and thrown by a drag), and the star and sun drawing.
- `src/animate2/SkyWriting.java`: Mode 7: the message (typing, wrapping, saving), the lines drawn with Draw (kept as shares of the window, and saved), Show's turns between message and picture, each star's place in a letter, the stars gliding there and their colors, and the caret.
- `src/animate2/SkyLink.java`: Send's links: a message and picture written into a link after `?sky=`, and read back from the page's address.
- `src/animate2/StarMusic.java`: star music: the scale, which star may ring when (one note per 0.07 s, the same one not within 0.25 s), letting notes go, the low chord for a burst, the rings drawn where notes rang, and the MIDI synthesizer.
- `src/animate2/PixelFont.java`: the 5 x 7 pixel font, copied from CircleSpawner's with `,` and `&` added.
- `src/animate2/Night.java`: the six nights (sky mode, goal, gold stars, black holes, speed, twinkle and pull) and the stars for the time left.
- `src/animate2/CatchGame.java`: one night with no drawing: moving and bouncing, catching, black holes, the clock and combos.
- `src/animate2/NightRecords.java`: reads and writes the most time left per night, and which nights are open.
- `src/animate2/CatchPanel.java`: draws the menu, the night, the effects (caught stars flying into the count, the clock bar draining after a black hole) and the result card, and handles the mouse, keys and net.
- `src/animate2/CatchFrame.java`: the Star Catcher window.

## Running

From the repo root: `./run.ps1 old SpriteFloatyStars` (or `./run.ps1 old SpriteFloatyStars -Build` to build a jar).

## Self-check

`test/animate2/CatchCheck.java` checks the stars for the time left, that every night starts with its gold stars and black holes and keeps them inside the field until the clock runs out, that stars twinkle out only on the nights that say so and Supernova's holes swallow stars, catching within reach, combos and their bonus, black holes costing time (never below zero), a lasso (only a stroke that ends near its start round enough sky closes; one round the field catches all three of Drift's stars as a combo, two of them catch the night, a black hole inside catches nothing and costs 3 seconds, and a lasso stops at the night's goal), and that the saved records keep the most time left, skip bad lines and open nights in order. `test/animate2/StarHandCheck.java` checks, in every mode, that holding gathers the stars, letting go spreads them and they all end up back on the field, that a click bursts near stars away, a longer hold flings harder (up to a cap), the wake nudges a star, mode changes keep the stars (Burst mode starts them in the middle) and wrap round, and the help shows, hides and fades. `test/animate2/OrbitsCheck.java` checks that Orbits starts with one sun and the trails on, that a lone sun's stars keep their distance while going round, that a click places a sun but a hold or a drag does not, the four-sun limit, dragging a sun, taking one away at the edge or by right click, a sun swallowing a star that then starts again, wrapping with no suns, the T key, and that the sun and both skies are drawn; and Dance: a lone sun gets a partner, the pair go round their middle keeping their distance and most of their stars, a sun placed in a dance joins it, the suns stay on the field, a sun let go mid-drag is thrown, Dance again holds them still, a new Orbits starts still and G does nothing in other modes. `test/animate2/SkyWritingCheck.java` checks that a message is cleaned and wrapped to make its letters bigger, that the stars settle into HELLO (the H's crossbar has stars, the gap above it none), scatter under a fling and find their letters again, that typing adds only what the font has, Backspace erases, 40 letters is the most, an empty message spreads the stars over the sky, every star gets a place after stars are added or taken away, that a kept message reads back, and Draw: a drag with Draw on lays a line and does not pull, the stars settle along it, it keeps its shape in a smaller window, a second line shares the stars, Undo takes the lines away one by one and the letters come back, Draw off pulls again, Write puts the picture away, and a scribble past 3000 points still lays out; that a picture is kept line by line and reopens with both lines, Undo keeps what is left and the last Undo removes the file, a kept file's bad points are skipped; and Show: not without a picture, it starts on the message, turns to the picture after 5 seconds and back after 10, stops on the picture, Draw and Write stop it. `test/animate2/SkyLinkCheck.java` checks that every mark the font has comes back from a link that needs no escaping, without the page's own query; that a picture comes back a line for a line within a grid square, a point in the last one's square left out; that a page with no sky or a damaged one opens none, lower case comes back as capitals and a link brings no more than 3000 points; that Send is offered only in the browser, in Sky writing, with something to send, not while writing or drawing, and its link carries the message and the picture; and that a friend's sky shows with Show on while the visitor's own kept message and picture stay as they were after writing and drawing on it. `test/animate2/StarMusicCheck.java` checks that the scale runs from middle C up two octaves in pentatonic notes, that the music starts off and stays silent until S, that every mode rings with it on, never two notes within 0.07 s nor the same one within 0.25 s, with only a few sounding at once, that S again lets every note go and silences the field, that a bounce near the top right rings high and near the bottom left low, that a burst strikes a low chord that is let go, that closing a stars' window lets its notes go and keeps it silent, and that Star Catcher's sky is silent. `test/animate2/CatchFeelCheck.java` draws Star Catcher and checks that a caught star's place in the count stays dark while it flies, the star is drawn on its path, and the place lights when it lands, and that a black hole's lost seconds show red on the clock bar and then drain away; that a loop dragged round a gold star with the mouse is drawn while it is drawn, catches nothing until let go, then catches the star and it lands in the count; and that on a phone the game takes the screen's width (640 x 480 on a wide screen), its night cards sit two to a row inside the field without overlapping, the catch count leaves room for its number, a tap still catches a star, and the result buttons fit; and, wide and upright, that the pause button is at least 40 px, a tap on it holds the clock and the stars still, and the paused card's Resume, Again and Nights fit, sit apart and do what they say. `test/animate2/SkyPickerCheck.java` checks that a click on each of the seven tiles finds its mode (and the gaps, the outside and the eighth cell find none) and that every tile shows its stars; that the phone layout's two columns fit 400 px with the same clicks; that every mode's line wraps without losing a word; and the default window and star count for a big screen, a short one and a phone. `test/animate2/SkyDockCheck.java` checks that in every mode, from 320 to 800 px wide, the buttons along the bottom fit inside the window in at most two rows, never overlap, are at least 40 px tall and are found by a press on them; that pressing Trails, Music, the arrows and Write/Done does what their keys do without pulling the stars, the window hears of a mode change, and Trails shows lit; that Flock has Hawk and Orbits has Dance; that Show joins Sky writing's buttons once there is a picture (ten, from 320 px), and Send too in the browser (eleven, still in the bottom 160 px on a phone held upright), and turns the show on and shows lit; that Lines turns the constellations on and shows lit; that the buttons stay while writing, fade to a ghost 9 seconds after the pointer last moved that still answers a press, and come back with the pointer; and that the settings window's tiles have none. `test/animate2/FlockCheck.java` checks that birds starting every way come to head the way their neighbours do, gather into flocks but keep apart, keep near their cruising speed and stay on the field; that a lone bird flying at a moving pointer turns back, and flies on at one left still; that K sends a hawk that stays on the field and that the birds keep clear of, K again, another sky or Flock opened again call it off, and K outside Flock sends none. `test/animate2/ConstellationCheck.java` checks that the reach is an eighth of the short side and at least two and a half stars, that a row of three stars 50 px apart makes two lines, a square across cell borders makes its four sides and two diagonals once each, far stars none, the pointer a thread to the star near it, stars just off the edge are joined, a crowd stops at 2500 lines, a random sky of 300 gets every near pair a brute-force count finds, and that C turns the lines on and off in every mode and the field paints with them. From `SpriteFloatyStars/`:

```powershell
javac -d ../out/check/SpriteFloatyStars src/animate2/*.java test/animate2/*.java
java -ea -cp ../out/check/SpriteFloatyStars animate2.CatchCheck
java -ea -cp ../out/check/SpriteFloatyStars animate2.StarHandCheck
java -ea -cp ../out/check/SpriteFloatyStars animate2.OrbitsCheck
java -ea -cp ../out/check/SpriteFloatyStars animate2.SkyWritingCheck
java -ea -cp ../out/check/SpriteFloatyStars animate2.SkyPickerCheck
java -ea -cp ../out/check/SpriteFloatyStars animate2.StarMusicCheck
java -ea -cp ../out/check/SpriteFloatyStars animate2.CatchFeelCheck
java -ea -cp ../out/check/SpriteFloatyStars animate2.SkyDockCheck
java -ea -cp ../out/check/SpriteFloatyStars animate2.FlockCheck
java -ea -cp ../out/check/SpriteFloatyStars animate2.SkyLinkCheck
java -ea -cp ../out/check/SpriteFloatyStars animate2.ConstellationCheck
```
