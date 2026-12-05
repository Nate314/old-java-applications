# SynthesizerKeyboard

A one-octave piano (C to C, 8 white and 5 black keys) that plays through the Java MIDI synthesizer, teaches five songs, records tunes of your own to send to a friend, and loops two bars of your playing into a band of up to four layers, and in a Duet answers the phrases you play. By ear, it teaches a song a phrase at a time with the notes hidden. Play it with the computer keyboard, by clicking the keys, or by singing, whistling or playing a real instrument to the microphone. Recovered from the git history of github.com/Nate314/site (`assets/javaApplications`).

## Songs

A strip above the keys lists five songs, each with the best stars won on it: Mary Had a Little Lamb, Twinkle Twinkle Little Star, Ode to Joy, Row, Row, Row Your Boat and Jingle Bells (the chorus). Picking one starts a lesson:

- The key to press next turns gold, and the strip shows the notes coming up (the computer key in large type, the note name under it, wider for longer notes), with the ones already played in green.
- The lesson waits for you: the right key moves on, any other key is counted as a miss (it still sounds).
- After the last note a short fanfare plays and the strip shows the stars: three with no misses, two with up to one miss per ten notes (at least two), one otherwise. "New best!" shows when the run has fewer misses than the best one so far.
- **Listen** plays the song to you at tempo, lighting each key. Press any piano key to stop it and play yourself; the lesson carries on where you were.
- Five buttons at the right of the strip work a lesson with a mouse or a finger, each with its key under its name: **Listen** (L), **In time** (P, see In time), **By ear** (E, see By ear), **Restart** (R) and **Songs** (0, back to free play). After the last note they are **Again** (R), **In time** (P), **By ear** (E), **Next** (T, the next song; **Reply**, Space, on a recorded tune) and **Songs**. On a strip under 420 px wide they are 44 px each. The notes coming up stop short of them, and on a strip under 640 px wide the result has smaller stars and "New best!" on its second line. Before, a lesson could only be left, restarted or listened to from the computer keyboard, so on a phone a picked song had no way back.

The keyboard also knows the songs when you play them yourself. In free play, once the notes you play are the start of one of the five (at least five notes, with at least three different ones), the strip's headline names it ("That's Ode to Joy!") and the song's chip turns gold. It listens by the steps between the notes, folded into the one octave, so a song is found in any key, and a sung or whistled tune counts too. Played in the song's own key, the chip says "play on": picking it (its number, or a click) starts the lesson after the notes already played, with them counted right, the falling notes on the next one and the backing joining in at once. In another key it says "learn it" and the lesson starts from the top. A wrong note, or a song played to its end, puts the strip back to free play. `SongFinder` does the listening.

While a song is picked, falling notes fill the 120 px space over the keys (more on an upright phone, see On a phone), showing the song: each note a bar over its own key, as tall as it is long (four and a half beats fit in 120 px), with the computer key on it when there is room. The next note is gold and sits on the keys, the ones after it are blue, and a right press moves the song down a note, so the played one sinks into the key in green. A wrong key flashes its lane red. During Listen the notes fall at tempo and each one sinks into its key while it sounds; when Listen stops, the song moves back to where the lesson was. Clicks on the falling notes play nothing.

Outside a lesson the same space shows what you play: each note rises out of its key as a bar, growing while the key is held and then floating up at the falling notes' pace, so a tune leaves its shape over the keys for about two seconds. The notes are blue, and turn gold (with a gold line under them) once the keyboard knows the song you are playing. Before the first note the space says "Play a key, or slide across them: your notes rise here" ("Play or slide across the keys" when that does not fit). Chord keys raise a bar for each key a chord lights. With reduced motion on, a note's bar stays on its key for a second and a half and then goes, without moving. In the looper the lanes take this space, and the keys fill the panel.

The song's words sing along with it, karaoke style: a pill at the top left of the falling notes shows the line being sung, with the syllables already played in green, the next one in gold and the rest in white, so the gold key and the gold syllable go together and singing to the microphone (see Sing along) has words to sing. The line moves on with the lesson, with Listen and with In time, where a syllable let go by turns red. A line too wide for the room is set smaller and then slides to keep the next syllable in view. The words are the traditional ones; Ode to Joy has Schiller's German ("Freude, schöner Götterfunken"), the words Beethoven set. Recorded tunes have no words.

A backing plays under every lesson: the chords of the song, a low root and the chord an octave below the keys, so even Mary Had a Little Lamb sounds like a song and not a row of single notes. Since the lesson waits for you, so does the band: each chord starts with the right note it goes under and holds until the next one, and Listen plays them at tempo. The chord names ride down with the falling notes, each on a faint line where its chord starts, and a pill at the top right of the falling notes names the chord sounding ("Backing G"). **A** (or a click on the pill) turns the backing off or on; turned on mid-song it joins in at once. While the microphone listens the backing rests ("Backing rests (mic)"), so it does not drown out the notes you sing.

The chords are worked out from the notes, so a friend's tune gets a backing too: the song is cut into stretches of two beats, and each stretch takes the chord that holds most of its notes' beats, from the chords of C major (C, F, G, Am, Dm, Em, the first three preferred on a tie) and the major chords on the black keys, keeping the chord before when it holds as many. Mary gets C, G, C, G, C, and Twinkle's first line C, F, C, F, C, G, C. The backing plays on MIDI channel 5 in the piano's sound.

The best result for each song is saved to `.synthesizer-songs.txt` in the user's home folder, one `ID=stars,misses` line per finished song (for example `ODE=3,0`).

## In time

A lesson waits for you, so it teaches which notes come next but not when. **In time** (P, or its button in a lesson's strip, also after the last note) plays the song the way a band would: a bar of four clicks counts you in, then the falling notes move down at Listen's tempo without waiting, the backing changes chord on each note's beat, and the key a note has landed on turns gold. You play the tune yourself; the keyboard does not play it for you.

- Each press is judged by when it lands: within 110 ms of its note's beat it is on time ("On time!" in the strip), within 250 ms it is close ("Early" or "Late"), and a press with no note of its key that near is wrong and flashes its lane red. A press takes the nearest note on its key not played yet, so three Es in a row are three notes, each counted once.
- Notes played turn green as they sink into the keys; notes that go by unplayed turn red, in the falling notes and in the strip.
- After the last note the strip shows the stars and the count: "14 on time", then how many were close, missed and wrong. A note on time is worth two points and a close one one; three stars take nine tenths of the points, two take six tenths, and one any note played. Each wrong press makes the room a note bigger, so pressing every key does not win. Three stars play the fanfare.
- During a run its button reads **Stop** (P again). L, R, T, a song's number and 0 stop it too. Presses in the count-in do not count, except in the last 250 ms before the first note. A sung or whistled note counts like a key, as in a lesson.
- Runs keep no records: the stars saved per song are the lesson's.

## By ear

A lesson shows every note, so a song can be played without ever being heard. **By ear** (E, or its button in a lesson's strip, also after the last note; in free play E starts the first song) teaches it the way a song is learnt from someone singing it: the keyboard plays a short phrase, then it is your turn to play it back from memory.

- The falling notes give way to the rising ones: the phrase plays in the keys' own sound, its keys going down and its notes rising in lilac, and the notes you play rise in blue beside them. No key is lit gold.
- The strip says "Listen" while the phrase plays and "Your turn" after it, with "Phrase 2 of 4". Its notes are hidden: the next one is a gold "?", the ones after it grey "?" chips, and each right note shows its key in green.
- A wrong note flashes its lane red, sends you back to the phrase's start, and after 0.7 seconds the phrase plays again ("Not quite: listen again"), unless you have already started it over. The last right note of a phrase says "Got it!" and the next phrase plays after the same pause. A key pressed while a phrase plays stops it: your turn has begun. **L** (Listen) plays the phrase again.
- A phrase is a line of the words; a line longer than eight notes is cut in two near its middle, after a comma when there is one within two notes, else where a word ends, so Mary is "Mary had a little lamb," / "little lamb, little lamb," and Ode to Joy's lines are cut after "Götterfunken,". A recorded tune, which has no words, is cut into runs of up to eight notes.
- After the last phrase the strip shows the stars and how many phrases were played back first time, with no wrong note: three stars for every phrase, two for half of them, one otherwise, and the fanfare for three. Runs keep no records.
- **E** again (the button reads **Stop**) goes back to the lesson; **R** (Restart, or Again) starts again by ear from the first phrase. The backing rests while you play by ear. A sung or whistled note counts like a key. `Echo` holds the phrases and the count.

## Duet

Free play has a partner. **W** (or the Duet pill at the top right of the rising notes) turns Duet on, and the keyboard answers you the way two players trade lines: play a few notes and stop, and after 0.9 seconds with no key played or held it plays a phrase back in a sound of its own (Vibraphone, or Organ while the keys play a sound of the Bells family or of a family that shares its waveform in the browser: Strings, Pipe, World), its keys going down and its notes rising in lilac beside your blue ones.

- The answer keeps your rhythm (the lengths a recorded tune would get, see Send a tune), starts on the note you ended on, moves the other way (each step your tune went up, it goes down) and comes home on the note you started on: C D E is answered E D C, and Mary's E D C D E E E with E G A G E E E.
- It stays on the keys, folded into the octave, and on the white keys unless your phrase used that black key. A phrase longer than eight notes is answered by its last eight; one note gets no answer ("Duet: play two notes or more").
- The pill reads "Duet: your turn" while it waits and "Duet: my turn" while it answers. Play a key during the answer and it stops, and your new phrase begins.
- Sung or whistled notes make a phrase too; the microphone ignores the answer, as it does the keys' own notes. The song finder keeps listening, so a duet can still turn into a lesson.
- W in a lesson turns Duet on and goes back to free play. While recording or in the looper the pill is away and W waits. `Duet` writes the answer.

## On a phone

On a screen under 600 px wide or under 500 px tall (a phone, upright or on its side) the window is the whole screen, so the keys run from edge to edge: on its side an 800 px phone is a one-octave piano with white keys 99 px wide, where it used to show the desktop window scaled down to 478 px of the 800, with keys under 60 px. Upright, the keys keep their shape (at most six times as long as they are wide) and the space over them takes the rest of the height, at the same scale as on the desktop: about 14 beats of the song fall towards the keys instead of four and a half, and the notes you play rise that much further. On a short panel the keys keep three fifths of it. The looper's lanes open inside a window that fills a screen 640 px tall or more, where the keys keep their shape under the lanes and the notes played still rise over them; on a shorter one the window still grows for the lanes, and is shown scaled to fit.

In the browser the site's touch controller leaves out its own small piano where the screen is under 940 px wide (`ownBelow` in `web/src/runtime/touch-pad.tsx`), since these keys are the ones to play. A finger plays one key at a time (the browser build hands the app one pointer), so two notes at once need chord keys or a keyboard.

## Send a tune

Record a tune and send it: your friend hears it, then learns to play it, and can record one back.

- **Space** (or the Record chip at the end of the song strip) starts recording. Play your tune, then press Space again (or click the strip) to stop. The strip shows the notes as they are recorded, up to 64.
- The time from one note to the next sets each note's length, rounded to half beats (half a beat to four beats, a beat being 420 ms, the speed Listen plays at). The last note gets two beats.
- When you stop, the tune becomes song 6, "Your tune", and its link goes to the clipboard ("Link copied: send it to a friend"). **Enter** copies it again. In the browser the link is the keyboard's page with the tune in it (`?tune=e2c2a4`); the desktop app has no page, so it copies the code alone (`e2c2a4`).
- The code has two characters per note: the key by its place on the keyboard (`a` for C, `b` for C#, up to `m` for the high C) and the length in half beats (1 to 8). `e2c2a4` is E D C, the C held for two beats.
- Opening a link (or starting the desktop app with a code or link as its argument, see Running) loads the tune (or, for a looper's band, opens the looper on it: see Looper) as song 6, "A friend's tune", plays it once, and then teaches it like the other songs: the next key lights, misses are counted and the stars shown. After the last note the strip suggests recording a reply.
- Tunes keep no records. The last tune recorded or received is kept in `.synthesizer-tune.txt` in the user's home folder (`MINE=code` or `FRIEND=code`), so song 6 is still there next time.

## Sing along

Turn on the microphone (**I**, or the Sing along button at the top right of the strip) and the keyboard listens:

- **Tuner**: the button shows the note it hears and how far off it is in cents (`A4 +12¢`, green within 10 cents), and the keys of that note turn blue (both Cs for a C).
- **Lessons**: a sung, whistled or played note counts like a key press: the right note moves the lesson on, any other is a miss. Any octave counts, so a low voice and a high whistle can both sing along. Heard notes do not sound the synthesizer.
- **Recording**: notes sung while recording (Space) are recorded like keys, so you can hum a tune and send it.
- A note counts once it has held its pitch for about a tenth of a second, and only once however long it is held. Singing the same note again counts after a pause, a consonant, or a fresh attack after the sound has faded ("la la la"), so a fading piano or guitar string counts once.
- While the keyboard itself is sounding (a key held, Listen, the fanfare) and for half a second after, the microphone is ignored, so it does not hear the keyboard and count its notes twice.
- If there is no microphone, or the browser blocks it, the button says "No mic" and the strip says why. **I** again turns it off. Closing the window lets it go.

Pitch is found with the YIN method (`PitchDetector`) on readings of 2048 samples taken every 1024 (about 23 ms apart at 44.1 kHz), from a low voice (75 Hz) to a high whistle (2500 Hz). Nothing is recorded or kept.

## Looper

Build a little band out of your own playing: the looper records two bars at a time and plays them round and round, and each new layer joins the ones before it in its own sound.

- **O** (or the Looper chip at the end of the song strip) turns the looper on. The strip shows its buttons, each with its key under it, and four lanes open over the keys: a ruler of the two bars of four beats, and a lane per layer, with its notes drawn like a piano roll (higher notes higher). The step playing is lit and notes turn white while they sound. **O** again (or Songs, or Esc) stops the loop and goes back to the songs.
- **Space** (Record, or a click on the empty lane) records a layer. When the loop is stopped, a bar of four clicks counts you in and the take starts on the next downbeat; while it plays, the take starts at the next bar. A take lasts one pass of the loop (two bars, 32 sixteenth-note steps), then joins the loop at once ("Layer 1 is looping"). Space during the count or the take calls it off.
- Notes snap to the nearest sixteenth note and last at least one. A note played up to half a step before the take starts counts as its first note, and one played in the half step after it ends wraps round to its start. A note still held when the pass ends stops with it. A take keeps at most 64 notes.
- Each layer keeps the sound and octave it was recorded with, on its own MIDI channel, so pick the next layer's sound first: **Up / Down** changes the instrument (the sound button and the empty lane name it, such as "Bass 2") and **Left / Right** the octave. The keys keep playing over the loop in the sound you have now.
- **E** (Band, next to Record) starts an empty loop as a band, so there is something to play over before a note is recorded: a bass layer and a chord layer, four chords of two beats each, playing at once. Pressed again it swaps in the next of four grooves: Pop (C G Am F, a fingered bass and an electric piano), Fifties (C Am F G, a bass and a broken chord on a guitar), Ballad (Am F C G, an eighth-note bass under held string chords) and Offbeat (C F G F, an organ on the offbeats). The button names the groove playing and is lit, and the strip names its chords ("Pop: C G Am F") where there is room; the band's layers are ordinary layers, so Space records a tune over them, 1 and 2 mute them, and Undo takes away the chords. Once the loop holds a layer of your own the button dims and a press asks you to Clear first ("Band: Clear first"), so it never deletes your playing. `Groove` writes the grooves.
- While the loop plays, the keys that fit it glow green: every key whose note the unmuted layers sound in the two beats playing now (a band's chord, its bass, and any tune recorded over it), lit on both Cs for a C. So over a band, a first-time player sees which keys sound right with the chord, and the glow moves on with it every two beats (`Loop.fits`). A lit gold key or a heard note keeps its own color, and the glow goes out when the loop stops.
- **Enter** (Send) puts a link to the loop on the clipboard ("Band link copied"; the desktop app copies the code alone, "Band code copied", as for a tune). The link carries every layer with its sound and mute, the tempo and the click in `?tune=`, as `loop` and then letters and digits (`Loop.link`); for the Fifties band the code is 111 characters. A friend who opens it gets the looper with the band playing ("A friend's band"), can record layers over it and Send it back. A friend's band is never saved: the visitor's own loop stays in its file and is back on the next visit without the link. The button is dim until the loop holds a layer.
- **1** to **4** (or a click on a layer's lane) mute or unmute that layer. **Backspace** (Undo) removes the newest layer. **Delete** (Clear), pressed twice, deletes every layer.
- **P** plays or stops the loop. **-** and **=** make it 4 beats per minute slower or faster (60 to 180; it starts at 96) without losing your place. **K** turns the click on the beats off or on (the count-in always clicks).
- Up to four layers. The loop, its tempo, click and mutes are saved to `.synthesizer-loop.txt` in the user's home folder (`tempo=96`, `click=1`, then one `layer=program,muted,step.length.note;...` line per layer), so it is still there next time: "Your loop is back: P plays it".
- The loop runs on a quick Swing timer that reads the clock, so its beat does not drift when a timer runs late. The click is a wood block on the General MIDI drum channel; in the browser it sounds as a short tone, since the web synthesizer has no drums. While the loop's notes sound, the microphone ignores what it hears, as it does for the keys' own notes.

## Chord keys

Turn on chord keys (**Q**, or the Chords button left of Sing along) and each key plays a three-note chord built up from it, so one finger accompanies a song:

- The white keys play the chords of C major: C, Dm, Em, F, G, Am, Bdim and C again on the high C. The black keys play major chords: C#, D#, F#, G#, A#.
- The keys show their chord's name in place of the note name, a held chord lights its three keys (a note above the high C lights the key of the same name below it), and the button names the chord last played. **Q** again turns them off.
- Chords that share notes can overlap: holding C and then pressing Am keeps C and E sounding, and a shared note stops only when the last key holding it is let go.
- In the looper a chord records all three notes, so a layer of chords can back a melody played on top. Lessons and recorded tunes count the key pressed (the chord's lowest note), since a tune keeps one note at a time.

## Sounds

The keys can play any of 121 General MIDI sounds, in sixteen families of eight (Piano, Bells, Organ, Guitar, Bass, Strings, Ensemble, Brass, Reed, Pipe, Synth lead, Synth pad, Synth effects, World, Percussive, and the first of Effects). The sound button, left of Chords at the top of the strip, names the sound the keys play: the family alone for its first sound ("Organ"), then a number for the other seven ("Organ 3"). Its arrows step to the first sound of the previous or next family (a click on the name steps forward, and Effects comes round to Piano), and each pick plays C E G in the new sound, so a first visitor hears the keyboard change its voice with one click. **Up / Down** still step one sound at a time. On a window under 420 px wide the button is a note that steps forward. In the browser the shim's synthesizer gives each family a waveform rather than a recorded instrument, so the sounds within a family sound alike there and families four apart share a waveform.

## Keys

The keys are drawn with depth, so a press looks and feels like one. Each white key has a front edge in a darker shade of its face, and each black key a dark rim and a sloped front below its top; a held key's face moves down over most of that edge, takes a deeper shadow where it dips under the panel's top, and its labels move down with it. Held white keys turn a warm grey and held black keys a lighter grey. Black keys cast a soft shadow down and to the right onto the white keys, which shortens while they are held. The lit next key (gold) and the heard note (blue) get the same edges in their own colors. The shading is drawn in bands, as the browser's shim has no gradient paint.

## Range strip

The one octave of keys can sit anywhere from C-1 to C9, and a strip between the song strip and the keys shows where: a small piano of that whole reach (MIDI 0 to 120), with the octave the keys play framed in gold and named on a tag at its foot ("C4" for the keys as they start, when the frame is wide enough for it). The keys outside the frame are dimmer, and every note the keys are sounding lights blue on the small piano at its real pitch. A press on the small keys moves the frame there (to the nearest octave the keys reach) and a drag slides it; the arrows at each end step it an octave, like **Left / Right**, and dim at the ends of the reach. So a visitor on a phone, with no arrow keys, can still play low or high. The note names on the keys carry their octave number ("C4", "F#4", "C5"), and follow the frame.

## Controls / usage

- **Computer keyboard**: hold to sound a note, release to stop. Every key shows its computer key and note name, and goes down while held (see Keys).
  - White keys (C to C): `Z X C V B N M ,`
  - Black keys: `S D G H J`
- **Click a key**: sounds it for as long as the mouse button is held.
- **Slide across the keys** (a glissando): with the mouse button or a finger down, moving onto another key lets the old one go and plays the new one, so a sweep plays every key it crosses and leaves a staircase of rising notes. Moving off the keys keeps the last one sounding until you let go. Every key a slide plays counts like a press: in a lesson the keys crossed on the way to the gold one count as misses, and recordings, the looper and the song finder hear each one.
- **T**: next song. **1** to **5**: that song (**6**: the recorded tune, when there is one). **0**: free play (no song). Clicking a song in the strip also starts it.
- **Space**: start or stop recording a tune. **Enter**: copy the tune's link (or code) again (in the looper, send the band). While recording, the song keys wait; the piano, octave and instrument keys work.
- **L**: listen to the current song (the first one in free play). **R**: restart the current song. **A**: the backing on or off (see Songs). **P**: play the current song in time, or stop the run (see In time; in the looper P plays the loop).
- **E**: learn the current song by ear (the first one in free play), or stop and go back to its lesson (see By ear; in the looper E is Band).
- **I**: turn the microphone on or off (see Sing along). Clicking the Sing along button does the same.
- **Q**: chord keys on or off (see Chord keys). Clicking the Chords button does the same.
- **O**: the looper on or off (see Looper, for its own keys). While it is on, the song keys wait.
- **W**: Duet on or off (see Duet). Clicking the Duet pill over the rising notes does the same.
- **Left / Right** (or the range strip's arrows, or a press on its small keys): shift the notes down / up one octave (5 down to 4 up). Notes already held keep the pitch they started with and stop when released. Lessons follow the keys, so they work in any octave.
- **Up / Down**: next / previous MIDI instrument (program 0 to 120). The sound button steps a whole family at a time (see Sounds).
- On a phone's screen the window fills it (see On a phone). Otherwise the window is 3/4 of the screen wide and half of it tall (at least 340 px) plus 120 px for the space over the keys and 30 px for the range strip (falling notes in a lesson, rising notes outside one); while the looper's lanes are open it is 48 px taller again, as the lanes take that space. The title shows the current sound's name and the octave shift.
- Arguments, all optional: a tune code or link to open (see Send a tune), and the address of the page the keyboard runs on, which the browser build passes so the links it copies point back at it.

## Code layout

- `src/synthesizer/Main.java`: entry point; reads a tune code or link and the page address from the arguments, and creates a `KeyboardWindow`.
- `src/synthesizer/KeyboardWindow.java`: the window; handles key presses, mouse presses on the keys, chord keys, songs, Listen, recording, copying the tune and the fanfare.
- `src/synthesizer/PianoPanel.java`: draws the keys with their labels, the held keys and the lit next key, and above them the lesson's falling notes or the notes played rising, and finds the key under the mouse.
- `src/synthesizer/RangeStrip.java`: the range strip: the small piano of the keys' whole reach, the gold frame round the octave played, the notes held, and the shift a press or its arrows ask for.
- `src/synthesizer/LessonBar.java`: the strip above the keys (song list with stars, Record and Looper, upcoming notes, the recording, result, the looper's buttons, the sound, Chords and Sing along buttons, and notices such as "Link copied").
- `src/synthesizer/Song.java`: the five songs, written as note names with lengths, and their words, a syllable per note in lines.
- `src/synthesizer/Backing.java`: the chords under a lesson, worked out from the song's notes, and the notes that play each one.
- `src/synthesizer/Chord.java`: the chord each key plays with chord keys on, the keys it lights and its name.
- `src/synthesizer/Duet.java`: Duet's answer to a phrase played in free play.
- `src/synthesizer/Echo.java`: a By ear run: the song's phrases, the note to play back next, a wrong note back to the phrase's start, and the stars.
- `src/synthesizer/Lesson.java`: playing along with one song: next note, misses, stars.
- `src/synthesizer/Timing.java`: an In time run: when each note lands, which note a press plays and how close it was, and the stars.
- `src/synthesizer/SongFinder.java`: hears which song free play is the start of, in any key.
- `src/synthesizer/SongRecords.java`: reads and writes the best result per song.
- `src/synthesizer/Tune.java`: the tune code and links, the saved tune, and `Tune.Recorder`, which turns timed key presses into a song.
- `src/synthesizer/Loop.java`: the looper's loop: layers of notes on sixteenth-note steps, mutes, tempo and click, `Loop.Take` (one pass of recording, which snaps notes to steps), the saved file and the link code a band is sent in.
- `src/synthesizer/Groove.java`: the looper's band: four ready-made grooves, each a bass layer and a chord layer, and which one a loop is.
- `src/synthesizer/Looper.java`: plays the loop on a clock-read Swing timer (count-in, click, one MIDI channel per layer) and records takes into it.
- `src/synthesizer/LoopView.java`: the looper's lanes between the strip and the keys: ruler, piano-roll notes, the step playing and the take as it records.
- `src/synthesizer/MidiPlayer.java`: opens the synthesizer; note on/off (on any channel), instrument change and timed notes (stopped by a one-shot Swing timer); knows when it last sounded, so the microphone can ignore it.
- `src/synthesizer/Microphone.java`: reads the microphone (`javax.sound.sampled.TargetDataLine`) on its own thread and tells the window, on the Swing thread, the note it hears and each note that starts.
- `src/synthesizer/PitchDetector.java`: the pitch of a reading (YIN), its loudness, and the nearest MIDI note and cents.
- `src/synthesizer/NoteFollower.java`: turns readings into notes started (held long enough, counted once, counted again after a pause or a new attack).

The keys used to be `JButton`s (an empty `KeyButton` subclass) laid out in a `JLayeredPane`; they are now drawn by `PianoPanel`, so they can carry labels and a lit next key. The old `TickCounter` (a 1 ms tick timer used to time clicked notes) and the unused `NoteNameConverter` were removed earlier.

## Running

From the repo root: `./run.ps1 old SynthesizerKeyboard` (or `./run.ps1 old SynthesizerKeyboard -Build` to build a jar). To open a tune a friend sent: `./run.ps1 old SynthesizerKeyboard e2c2a4` (a code or a whole link).

## Self-check

`test/synthesizer/LessonCheck.java` checks that a held key's face covers its front edge and is shaded at the top, that every song parses to keys on the keyboard with positive lengths and starts each note on the right beat, that every song has a syllable per note in lines (too few syllables are refused, a tune has none) and the falling notes paint the line being sung with its next syllable gold, at every note of every song on an upright phone, that the falling notes take the top of the keyboard only during a lesson (where they are not keys) and scroll to the right beat, that a lesson only moves on for the right key and counts misses, the star rules, that the saved records keep the best run and skip bad lines, and that recorded tunes get their lengths from the timing, stop at 64 notes, survive their code, link and saved file, and that broken codes are refused, that an upright phone's panel keeps its keys six widths long under a taller space at the same scale and a short panel keeps three fifths for its keys, that a lesson's four buttons sit where clicks find them (narrow and wide) and the notes stop before them, and an In time result paints at three widths with its buttons in place, that In time judges a press on time, close or wrong by its distance from the note's beat, counts a note once, gives each press the nearest unplayed note on its key, and scores stars (none for nothing played, three for every note on time, fewer for wrong presses), and that every chord key names its chord and lights three keys of the right pitches on the keyboard, and that every song's backing starts on a chord, never repeats one, never picks Bdim, ends on C (Jingle Bells' chorus on G), gives Mary and Twinkle their usual chords, gives a tune on black keys their major chord, and voices G as a low G under G B D, and that sounds are named by family ("Piano", "Bass 2") and the sound button's arrows sit where clicks find them, wide and narrow, and that free play finds a song from its first five notes in its own key or another (Twinkle folded round the octave), not from one key pressed over and over, loses it on a wrong note, never offers a song played to its end, and that a lesson can carry on after the notes found, and that the range strip's arrows sit at its ends, a press on its small keys centres the frame on the nearest octave (clamped to the reach), and the frame and a held note are drawn where they belong, and that Duet answers C D E with E D C and Mary's opening with E G A G E E E in the phrase's rhythm, folds the high and low C onto the keys, keeps black keys the phrase used and answers every song on the white keys, takes the last eight of a long phrase, gives one note no answer, and that its pill sits at the top right of the rising notes (the backing's in a lesson) and its notes rise in lilac, and that By ear cuts Mary's and Ode to Joy's long lines after their commas, keeps every song's phrases two to eight notes long and starting on a word, cuts a tune without words into runs of up to eight, sends a wrong note back to the phrase's start and no longer counts it first time, paints the next hidden note as a gold chip, and gives stars by the phrases played first time, with its result painting at three widths and five buttons in place. `test/synthesizer/MicrophoneCheck.java` needs no microphone: it checks that pitches from a low voice to a whistle (pure and rich in overtones, at 44.1 and 48 kHz) read as the right note within 3 cents, that silence, quiet and noise read as none, that a note counts once however long it is held and again after a pause or a new attack but not for an octave slip, a fading string or a slide through notes, and that a made-up line singing E D C D E E E is heard as those seven notes. `test/synthesizer/LoopCheck.java` checks that a take snaps notes to steps (an early downbeat, a short tap, a note wrapping round from just after the pass, a held note ending with the pass, a take from the second bar ringing on into the first), skips presses outside the take and stops at 64 notes, that the loop keeps at most four layers with mutes, Undo and Clear, the tempo limits, that the saved file comes back the same and skips bad lines, and that each band groove is two layers within the loop's limits (steps, lengths, 64 notes, the bass under the keys), is known again muted and after saving, and is not once a layer of your own joins it, and that a loop sent as a link comes back the same (sounds, mutes, tempo, click, a note held a whole pass), is not read as a tune, and that broken or overlong links are refused, and that the keys that fit a band are a triad at every step of every groove (Pop's C, then G, ending on F), none when its layers are muted, and include a note ringing on past the loop's end into its start. LessonCheck also checks that the glow paints both Cs and leaves D white. From `SynthesizerKeyboard/`:

```
javac -d ../out/check/SynthesizerKeyboard src/synthesizer/*.java test/synthesizer/*.java
java -ea -cp ../out/check/SynthesizerKeyboard synthesizer.LessonCheck
java -ea -cp ../out/check/SynthesizerKeyboard synthesizer.MicrophoneCheck
java -ea -cp ../out/check/SynthesizerKeyboard synthesizer.LoopCheck
```
