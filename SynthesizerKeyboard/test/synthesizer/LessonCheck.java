package synthesizer;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.Writer;

/** Assert-based self-check of the songs, the lesson, the saved records, recorded tunes and chord keys. Run with {@code java -ea}. */
public final class LessonCheck {
   public static void main(String[] args) throws IOException {
      boolean enabled = false;
      assert enabled = true;
      if (!enabled) {
         throw new IllegalStateException("Run with -ea");
      }
      checkSongs();
      checkFall();
      checkWords();
      checkLesson();
      checkTiming();
      checkRecords();
      checkTunes();
      checkChords();
      checkBacking();
      checkSoundButton();
      checkFinder();
      checkRange();
      checkPhone();
      checkDuet();
      checkEcho();
      System.out.println("LessonCheck: all checks passed");
   }

   /** On a phone the window is the screen: an upright one gets a tall space of notes over keys kept in shape, and a lesson has buttons a finger can reach. */
   private static void checkPhone() {
      PianoPanel piano = new PianoPanel();
      // Upright, 390 px wide: white keys 48 px wide and six times as long, the notes over them.
      piano.setSize(390, 670);
      assert piano.keysTop() == 670 - 6 * 48 : "an upright phone's keys are six widths long, got a top of " + piano.keysTop();
      assert piano.keyAt(20, 381) == -1 && piano.keyAt(20, 382) == 0 : "the keys start under the tall space";
      // The taller space shows more beats at the scale of 120 px: a two-beat note is still 53 px.
      assert piano.barHeight(new long[]{4, 1000, 0}, 1840) == 53 : "a tall space keeps the notes' scale";
      // On its side, 260 px left for the piano: the keys keep three fifths.
      piano.setSize(800, 260);
      assert piano.keysTop() == 104 && piano.keyAt(50, 104) == 0 : "a short panel keeps three fifths for its keys";

      LessonBar bar = new LessonBar(SongRecords.load(new File("no-such-records.txt")));
      bar.setSize(390, LessonBar.HEIGHT);
      assert bar.lessonChipAt(380, 60) == -1 : "free play has no lesson buttons";
      Lesson lesson = new Lesson(Song.ALL[0]);
      bar.show(lesson, -1, false);
      // Narrow: five buttons of 44 px end 10 px from the right edge.
      int left = 390 - 10 - 5 * 44;
      assert bar.lessonChipAt(left + 5, 60) == 0 && bar.lessonChipAt(left + 50, 60) == 1 && bar.lessonChipAt(left + 100, 60) == 2
         && bar.lessonChipAt(left + 140, 60) == 3 && bar.lessonChipAt(left + 215, 60) == 4 : "Listen, In time, By ear, Restart, Songs";
      assert bar.lessonChipAt(left - 3, 60) == -1 && bar.lessonChipAt(left + 5, 20) == -1 && bar.lessonChipAt(385, 60) == -1 : "off the buttons";
      assert bar.chipAt(left + 5, 60) == -1 : "the song chips are away during a lesson";
      // The notes coming up stop short of the buttons: the strip's background shows in the gap before them.
      assert (paint(bar).getRGB(left - 3, 60) & 0xffffff) == 0x20232e : "notes stop before the lesson's buttons";
      bar.setSize(900, LessonBar.HEIGHT);
      assert bar.lessonChipAt(900 - 10 - 5 * 78 + 5, 60) == 0 && bar.lessonChipAt(900 - 12, 60) == 4 : "wide: five buttons of 78 px";
      // An In time result paints (its lines fit or are cut short) at every width, and keeps its five buttons.
      Timing run = new Timing(Song.ALL[0], 420);
      run.press(Song.ALL[0].key(0), 0);
      for (int width : new int[]{390, 500, 900}) {
         bar.setSize(width, LessonBar.HEIGHT);
         bar.show(lesson, -1, false, run, Song.ALL[0].length());
         paint(bar);
         assert bar.lessonChipAt(width - 12, 60) == 4 : "Songs is the last button after a run";
      }
   }

   /** By ear: phrases are lines cut where a word ends, a wrong note starts the phrase over, and the strip hides the notes not played back. */
   private static void checkEcho() {
      // Mary's lines of 13 notes are cut after "lamb,": "Ma- ry had a lit- tle lamb," then "lit- tle lamb, lit- tle lamb,".
      assert java.util.Arrays.equals(Echo.starts(Song.ALL[0]), new int[]{0, 7, 13, 20, 26}) : java.util.Arrays.toString(Echo.starts(Song.ALL[0]));
      // Ode to Joy's 15-note lines: "Freu- de, schö- ner Göt- ter- fun- ken," then "Toch- ter aus E- ly- si- um!".
      assert java.util.Arrays.equals(Echo.starts(Song.ALL[2]), new int[]{0, 8, 15, 23, 30}) : java.util.Arrays.toString(Echo.starts(Song.ALL[2]));
      for (Song song : Song.ALL) {
         int[] starts = Echo.starts(song);
         for (int phrase = 0; phrase + 1 < starts.length; phrase++) {
            int length = starts[phrase + 1] - starts[phrase];
            assert length >= 2 && length <= Echo.MAX_PHRASE : song.id() + " phrase " + phrase + " has " + length + " notes";
            assert starts[phrase] == 0 || song.word(starts[phrase] - 1).endsWith(" ") : song.id() + " phrase " + phrase + " starts mid-word";
         }
      }
      // A recorded tune of 20 notes, no words: three phrases of up to eight.
      Song tune = Tune.decode("a2c2e2a2c2e2a2c2e2a2c2e2a2c2e2a2c2e2a2c2", "x");
      assert java.util.Arrays.equals(Echo.starts(tune), new int[]{0, 6, 13, 20}) : java.util.Arrays.toString(Echo.starts(tune));

      Echo echo = new Echo(Song.ALL[0]);
      assert echo.phrases() == 4 && Tune.encode(echo.phraseSong()).equals("e2c2a2c2e2e2e4") : Tune.encode(echo.phraseSong());
      Song mary = Song.ALL[0];
      // Phrase 1 with a slip on its third note: back to its start, and it no longer counts as first time.
      assert echo.press(mary.key(0)) == Echo.RIGHT && echo.press(mary.key(1)) == Echo.RIGHT;
      assert echo.press(11) == Echo.WRONG && echo.position() == 0 && echo.wrong() == 1;
      for (int note = 0; note < 7; note++) {
         assert echo.press(mary.key(note)) == (note == 6 ? Echo.PHRASE_DONE : Echo.RIGHT);
      }
      assert echo.phrase() == 1 && echo.phraseStart() == 7 && echo.clean() == 0;
      LessonBar bar = new LessonBar(SongRecords.load(new File("no-such-records.txt")));
      bar.setSize(900, LessonBar.HEIGHT);
      bar.setEcho(echo, false);
      bar.show(new Lesson(mary), -1, false);
      // The next note's chip is gold with a "?", never its key.
      java.awt.image.BufferedImage shown = paint(bar);
      assert (shown.getRGB(10 + 6, 60) & 0xffffff) == 0xffc43c : "the hidden next note is gold";
      for (int note = 7; note < mary.length(); note++) {
         assert echo.press(mary.key(note)) != Echo.WRONG;
      }
      assert echo.finished() && echo.clean() == 3 && echo.stars() == 2 && echo.press(0) == Echo.WRONG;
      for (int width : new int[]{390, 500, 900}) {
         bar.setSize(width, LessonBar.HEIGHT);
         paint(bar);
         assert bar.lessonChipAt(width - 12, 60) == 4 : "Songs is the last button after a run by ear";
      }
      Echo perfect = new Echo(Song.ALL[1]);
      for (int note = 0; note < Song.ALL[1].length(); note++) {
         perfect.press(Song.ALL[1].key(note));
      }
      assert perfect.finished() && perfect.stars() == 3 && perfect.clean() == perfect.phrases();
   }

   /** Duet: the answer starts where the phrase ended, moves the other way in its rhythm, comes home, and rises in lilac with a pill to turn it off. */
   private static void checkDuet() {
      assert Duet.answer(Tune.decode("e2c2", "x")) != null && Duet.answer(new Song("x", new int[]{4}, new double[]{1})) == null : "one note gets no answer";
      // C D E (one beat each, the last two) is answered E D C in the same rhythm.
      Song answer = Duet.answer(Tune.decode("a2c2e4", "x"));
      assert Tune.encode(answer).equals("e2c2a4") : Tune.encode(answer);
      // Mary's E D C D E E E: from E, down where it went up; F# and G# are off the phrase's notes, so G and A.
      assert Tune.encode(Duet.answer(Tune.decode("e2c2a2c2e2e2e4", "x"))).equals("e2h2j2h2e2e2e4") : Tune.encode(Duet.answer(Tune.decode("e2c2a2c2e2e2e4", "x")));
      // The high C and low C fold onto the keys; black keys the phrase used stay; ten notes are answered by their last eight.
      assert Tune.encode(Duet.answer(Tune.decode("m2a2", "x"))).equals("a2m2");
      assert Tune.encode(Duet.answer(Tune.decode("g2i2", "x"))).equals("i2g2");
      Song ten = Duet.answer(Tune.decode("a1c1e1f1h1j1l1m1l1j2", "x"));
      assert ten.length() == Duet.MAX_NOTES && ten.key(ten.length() - 1) == 4 && ten.beats(0) == 0.5 : Tune.encode(ten);
      for (Song song : Song.ALL) {
         Song reply = Duet.answer(song);
         for (int note = 0; note < reply.length(); note++) {
            assert reply.key(note) >= 0 && reply.key(note) < PianoPanel.KEYS && !PianoPanel.isBlack(reply.key(note)) : song.id() + " answered off the white keys";
         }
      }

      PianoPanel piano = new PianoPanel();
      piano.setSize(802, 300);
      assert !piano.duetAt(780, 15) : "no pill until free play shows it";
      piano.setDuet(1);
      assert piano.duetAt(780, 15) && !piano.duetAt(780, 40) && !piano.duetAt(500, 15) : "the pill sits at the top right";
      piano.setPartner(0, true);
      assert (paint(piano).getRGB(50, 118) & 0xffffff) == 0xc8aaff : "the answer's held C rises in lilac";
      piano.setPartner(0, false);
      piano.setSong(Song.ALL[0]);
      assert !piano.duetAt(780, 15) && piano.backingAt(780, 15) : "a lesson's pill is the backing's";
   }

   /** In time: a press is judged by how far it is from its note's beat, takes the nearest unplayed note on its key, and scores stars. */
   private static void checkTiming() {
      Song mary = Song.ALL[0];   // E D C D E E E (2 beats) ...: one beat is 420 ms
      Timing run = new Timing(mary, 420);
      assert run.at(0) == 0 && run.at(1) == 420 && run.at(7) == 8 * 420 : "notes land on their beats";
      assert run.press(mary.key(0), 60) == 0 && run.grade(0) == Timing.ON_TIME : "60 ms late is on time";
      assert run.press(mary.key(1), 420 - 200) == 1 && run.grade(1) == Timing.CLOSE : "200 ms early is close";
      assert run.press(mary.key(2), 840 + 300) == -1 && run.wrong() == 1 : "300 ms late is too late";
      assert run.press(mary.key(1), 420) == -1 && run.wrong() == 2 : "a note counts once";
      // E E E on beats 4, 5 and 6: each press takes the nearest of them not yet played.
      assert run.press(mary.key(4), 5 * 420 + 30) == 5 && run.press(mary.key(4), 4 * 420 + 240) == 4 : "the nearest unplayed E";
      assert run.press(mary.key(4), 5 * 420 + 220) == 6 && run.grade(6) == Timing.CLOSE : "the next E, early";
      assert run.count(Timing.ON_TIME) == 2 && run.count(Timing.CLOSE) == 3 && run.count(Timing.MISSED) == mary.length() - 5;
      assert run.stars() == 1 : "most notes missed is one star";

      Timing perfect = new Timing(mary, 420);
      assert perfect.stars() == 0 : "nothing played, no stars";
      for (int note = 0; note < mary.length(); note++) {
         perfect.press(mary.key(note), perfect.at(note) + (note % 2 == 0 ? 40 : -40));
      }
      assert perfect.stars() == 3 && perfect.count(Timing.ON_TIME) == mary.length() : "every note on time is three stars";
      perfect.press(PianoPanel.KEYS - 1, 0);
      perfect.press(PianoPanel.KEYS - 1, 0);
      perfect.press(PianoPanel.KEYS - 1, 0);
      perfect.press(PianoPanel.KEYS - 1, 0);
      assert perfect.wrong() == 4 && perfect.stars() == 2 : "wrong presses cost stars, got " + perfect.stars();
   }

   /** The range strip: the arrows at its ends, a press on the small keys centres the octave frame there, clamped to the reach. */
   private static void checkRange() {
      RangeStrip range = new RangeStrip();
      range.setSize(40 + 710 + 40, RangeStrip.HEIGHT);
      // The small keys run from x = 40, 10 px per white key: C4 (white 35) to C5 (white 42) is the unshifted frame.
      assert range.arrowAt(10) == -1 && range.arrowAt(780) == 1 && range.arrowAt(400) == 0 : "arrows at the ends";
      assert range.shiftAt(40 + 390) == 0 : "a press on G4 frames C4 to C5";
      assert range.shiftAt(40 + 460) == 1 && range.shiftAt(40 + 320) == -1 : "a press an octave up or down moves the frame an octave";
      assert range.shiftAt(0) == RangeStrip.LOWEST && range.shiftAt(790) == RangeStrip.HIGHEST : "the frame stops at the reach's ends";
      assert RangeStrip.name(0).equals("C4") && RangeStrip.name(RangeStrip.LOWEST).equals("C-1") && RangeStrip.name(RangeStrip.HIGHEST).equals("C8");
      range.setHeld(new int[]{-3, 60, 127});
      java.awt.image.BufferedImage strip = paint(range);
      assert (strip.getRGB(388, 14) & 0xffffff) == 0xffc43c : "the gold frame's left side sits at C4";
      assert (strip.getRGB(394, 22) & 0xffffff) == 0x6e96f0 : "a held middle C is lit on the strip";
      assert brightness(strip, 384, 22) < brightness(strip, 404, 22) : "keys outside the frame are dimmer";
   }

   private static void checkBacking() {
      for (Song song : Song.ALL) {
         int[] chords = Backing.chords(song);
         assert chords.length == song.length() && chords[0] >= 0 : song.id() + " starts on a chord";
         for (int note = 0; note < song.length(); note++) {
            int chord = Backing.at(chords, note);
            assert chord >= 0 && chord < 12 && chord != 11 : song.id() + " note " + note + " has chord " + chord;
            assert note == 0 || chords[note] != Backing.at(chords, note - 1) : song.id() + " starts the chord it has already";
         }
         assert Backing.at(chords, song.length() - 1) == (song.id().equals("JINGLE") ? 7 : 0) : song.id() + " ends on C (Jingle Bells on G)";
      }
      // Mary: C under E D C D, G under D D D, C under E G G, and G under D D E D before the last C.
      int[] mary = Backing.chords(Song.ALL[0]);
      assert mary[0] == 0 && mary[7] == 7 && mary[10] == 0 && mary[21] == 7 && mary[25] == 0;
      assert Backing.at(mary, 23) == 7 : "the E in D D E D keeps the G";
      // Twinkle: C C G G | F F C | F F C C | G G C, its first line's chords.
      int[] twinkle = Backing.chords(Song.ALL[1]);
      String line = "";
      for (int note = 0; note < 14; note++) {
         line += twinkle[note] < 0 ? "" : Chord.name(twinkle[note]) + " ";
      }
      assert line.equals("C F C F C G C ") : line;
      // A friend's tune on black keys gets their major chords; Bdim is never picked.
      Song sharp = Tune.decode("g2k2b2g2", Tune.FRIENDS);
      assert Backing.chords(sharp)[0] == 6 : "F# A# C# F# is F#, got " + Backing.chords(sharp)[0];
      int[] notes = Backing.notes(7, 60);
      assert java.util.Arrays.equals(notes, new int[]{43, 55, 59, 62}) : "G: a low G, then G B D an octave below the keys";
   }

   private static void checkSoundButton() {
      assert LoopView.sound(0).equals("Piano") && LoopView.sound(33).equals("Bass 2") && LoopView.sound(120).equals("Effects")
         : "sounds read as their family, numbered after the first";
      LessonBar bar = new LessonBar(SongRecords.load(new File("no-such-records.txt")));
      bar.setSize(900, LessonBar.HEIGHT);
      // Wide: the sound button sits left of Chords (100) and Sing along (132), 124 wide, its left arrow on its first 26 px.
      int left = 900 - 10 - 132 - 6 - 100 - 6 - 124;
      assert bar.soundAt(left + 5, 20) == -1 && bar.soundAt(left + 60, 20) == 1 && bar.soundAt(left + 120, 20) == 1;
      assert bar.soundAt(left - 2, 20) == 0 && bar.soundAt(left + 126, 20) == 0 && bar.soundAt(left + 60, 40) == 0 : "off the button";
      assert !bar.chordsAt(left + 120, 20) && bar.chordsAt(left + 130, 20) : "the sound button ends where Chords begins";
      // Narrow: a 34 px note that steps forward.
      bar.setSize(400, LessonBar.HEIGHT);
      int narrow = 400 - 10 - 34 - 6 - 34 - 6 - 34;
      assert bar.soundAt(narrow + 2, 20) == 1 && bar.soundAt(narrow + 33, 20) == 1 && bar.soundAt(narrow + 35, 20) == 0;
      // A headline too long for the room left of the buttons is cut short to fit.
      java.awt.FontMetrics metrics = new java.awt.image.BufferedImage(1, 1, java.awt.image.BufferedImage.TYPE_INT_RGB)
         .getGraphics().getFontMetrics(new java.awt.Font("SansSerif", java.awt.Font.BOLD, 16));
      String cut = LessonBar.fit(metrics, "Listening: Twinkle Twinkle Little Star", 150);
      assert cut.endsWith("..") && metrics.stringWidth(cut) <= 150 : cut;
      assert LessonBar.fit(metrics, "Free play", 150).equals("Free play");
   }

   private static void checkChords() {
      String[] names = {"C", "C#", "Dm", "D#", "Em", "F", "F#", "G", "G#", "Am", "A#", "Bdim", "C"};
      for (int key = 0; key < PianoPanel.KEYS; key++) {
         assert Chord.name(key).equals(names[key]) : key + " is " + Chord.name(key);
         int[] keys = Chord.keys(key);
         assert keys.length == 3 && keys[0] == key : "a chord starts on its own key";
         for (int tone = 0; tone < 3; tone++) {
            assert keys[tone] >= 0 && keys[tone] < PianoPanel.KEYS : key + " lights " + keys[tone];
            assert Math.floorMod(keys[tone] - key, 12) == Chord.intervals(key)[tone] : "key " + key + " tone " + tone + " has the chord's pitch";
         }
      }
      assert java.util.Arrays.equals(Chord.keys(12), new int[]{12, 4, 7}) : "the high C's E and G light below it";
      assert java.util.Arrays.equals(Chord.keys(9), new int[]{9, 12, 4}) : "Am: A, the high C, and E below";
   }

   private static void checkSongs() {
      assert Song.ALL.length == 5;
      for (Song song : Song.ALL) {
         assert song.length() >= 20 : song.id();
         for (int note = 0; note < song.length(); note++) {
            assert song.key(note) >= 0 && song.key(note) < PianoPanel.KEYS : song.id() + " note " + note;
            assert song.beats(note) > 0 : song.id() + " note " + note;
         }
         assert song.key(song.length() - 1) == 0 || song.id().equals("JINGLE") : song.id() + " should end on C";
      }
      Song mary = Song.ALL[0];
      assert mary.key(0) == 4 && mary.key(1) == 2 && mary.key(2) == 0 : "Mary starts E D C";
      assert mary.beats(6) == 2 && mary.beats(mary.length() - 1) == 4;
      Song row = Song.ALL[3];
      assert row.beats(0) == 1.5 && row.beats(3) == 0.5 && row.key(10) == 12 : "Row Row: dotted, half beats and the high C";
      try {
         new Song("BAD", "Bad", "Bad", "C H");
         assert false : "unknown note accepted";
      } catch (IllegalArgumentException expected) {
         // as it should be
      }
      assert Song.noteName(12).equals("C") && Song.noteName(6).equals("F#");
      assert mary.start(0) == 0 && mary.start(7) == 8 && mary.start(mary.length()) == 32 : "Mary's notes start on their beats";
      assert row.start(1) == 1.5 && row.start(4) == 4.5 : "Row Row: dotted and half beats";
   }

   /** The falling (lesson) or rising (free play) notes take the top of the piano, and the keys stay where they are drawn. */
   private static void checkFall() {
      PianoPanel piano = new PianoPanel();
      piano.setSize(802, 300);
      assert piano.keyAt(50, 10) == -1 && piano.keyAt(50, 120) == 0 : "free play: the keys sit below the rising notes";
      checkRise(piano);
      piano.setRising(false);
      assert piano.keyAt(50, 10) == 0 && piano.keyAt(50, 299) == 0 : "the looper: the keys fill the panel";
      piano.setRising(true);
      piano.setSong(Song.ALL[0]);
      assert piano.keyAt(50, 10) == -1 && piano.keyAt(50, 119) == -1 : "the falling notes are not keys";
      assert piano.keyAt(50, 120) == 0 && piano.keyAt(50, 299) == 0 && piano.keyAt(100, 130) == 1 : "the keys moved below them";
      piano.follow(7, 0);
      assert piano.shownBeat() == 8 : "follow moves the song to the note's beat";
      piano.play(2, 0);
      assert piano.shownBeat() == 3 : "Listen moves on to the end of the note it plays";
      piano.setSong(null);
      assert piano.keyAt(50, 120) == 0 : "free play keeps the keys where the lesson had them";
      piano.setRising(false);
      // A key's front edge shows below its face, and a press pushes the face down over most of it.
      int edge = 300 - 2 - PianoPanel.lip(300) / 2;
      int upFront = brightness(paint(piano), 10, edge);
      piano.setPressed(0, true);
      java.awt.image.BufferedImage down = paint(piano);
      assert brightness(down, 10, edge) > upFront + 40 : "a pressed key's face covers its front edge";
      assert brightness(down, 10, 2) < brightness(down, 10, 40) : "a pressed key is shaded where it dips under the panel";
      piano.setPressed(0, false);
      // The looper's band lights the keys that fit its chord (C E G here): both Cs, not D.
      piano.setFits(1 | 1 << 4 | 1 << 7);
      java.awt.image.BufferedImage fits = paint(piano);
      assert (fits.getRGB(50, 250) & 0xffffff) == 0xc4eed2 && (fits.getRGB(750, 250) & 0xffffff) == 0xc4eed2 : "the Cs fit";
      assert (fits.getRGB(150, 250) & 0xffffff) == 0xfafaf6 : "D does not";
      piano.setFits(0);
   }

   /** Every song has its words, a syllable per note in lines, and the falling notes show the line being sung, the next syllable gold. */
   private static void checkWords() {
      for (Song song : Song.ALL) {
         assert song.hasWords() : song.id() + " has words";
         for (int note = 0; note < song.length(); note++) {
            assert !song.word(note).trim().isEmpty() : song.id() + " note " + note + " has a syllable";
         }
      }
      Song mary = Song.ALL[0];
      String line = "";
      for (int note = mary.lineStart(5); note < mary.lineEnd(5); note++) {
         line += mary.word(note);
      }
      assert line.equals("Mary had a little lamb, little lamb, little lamb, ") : line;
      assert mary.lineStart(20) == 13 && mary.lineEnd(20) == mary.length() && mary.word(25).equals("snow. ");
      assert Song.ALL[2].word(2).equals("schö") : "Ode to Joy has Schiller's words";
      assert !Tune.decode("e2c2a4", Tune.FRIENDS).hasWords() : "a tune has no words";
      try {
         new Song("BAD", "Bad", "Bad", "C D E", "one two");
         assert false : "too few syllables accepted";
      } catch (IllegalArgumentException expected) {
         // as it should be
      }

      PianoPanel piano = new PianoPanel();
      piano.setSize(802, 300);
      piano.setSong(mary);
      assert goldIn(paint(piano), 16, 40) : "the first syllable is gold";
      piano.follow(7, 0);
      // "Mary had a little lamb, " is sung: the gold "lit" sits further right, and green before it.
      java.awt.image.BufferedImage sung = paint(piano);
      assert !goldIn(sung, 16, 40) && goldIn(sung, 140, 230) : "the next syllable is gold";
      // Every line paints at a phone's width, sliding where it is too long.
      for (Song song : Song.ALL) {
         piano.setSize(390, 670);
         piano.setSong(song);
         for (int note = 0; note <= song.length(); note++) {
            piano.follow(note, 0);
            paint(piano);
         }
      }
   }

   /** Whether the words' pill has a gold pixel between {@code left} and {@code right}. */
   private static boolean goldIn(java.awt.image.BufferedImage image, int left, int right) {
      for (int x = left; x < right; x++) {
         for (int y = 8; y < 26; y++) {
            int rgb = image.getRGB(x, y);
            if (((rgb >> 16) & 255) > 230 && ((rgb >> 8) & 255) > 170 && ((rgb >> 8) & 255) < 220 && (rgb & 255) < 90) {
               return true;
            }
         }
      }
      return false;
   }

   /** A note played outside a lesson grows from its key while held, then rises at the falling notes' scale. */
   private static void checkRise(PianoPanel piano) {
      long[] note = {4, 1000, 0};
      // 120 px show 4.5 beats of 420 ms: about 0.0635 px per ms.
      assert piano.risen(note, 1840) == 0 && piano.barHeight(note, 1840) == 53 : "held two beats: a two-beat bar on the key";
      note[2] = 1840;
      assert piano.risen(note, 2260) == 27 && piano.barHeight(note, 2260) == 53 : "released: it rises a beat's height per beat";
      assert piano.barHeight(new long[]{4, 1000, 1001}, 1001) == 4 : "a tap still shows";
      int rest = brightness(paint(piano), 140, 118);
      piano.setPressed(2, true);
      assert brightness(paint(piano), 140, 118) > rest + 100 : "a held key's bar starts on its lane";
      piano.setPressed(2, false);
      piano.setFound(true);
      int rgb = paint(piano).getRGB(140, 118);
      assert ((rgb >> 16) & 255) > 200 && (rgb & 255) < 120 : "a known song's notes rise in gold";
      piano.setFound(false);
   }

   private static java.awt.image.BufferedImage paint(javax.swing.JComponent piano) {
      java.awt.image.BufferedImage image = new java.awt.image.BufferedImage(piano.getWidth(), piano.getHeight(), java.awt.image.BufferedImage.TYPE_INT_RGB);
      piano.paint(image.getGraphics());
      return image;
   }

   private static int brightness(java.awt.image.BufferedImage image, int x, int y) {
      int rgb = image.getRGB(x, y);
      return ((rgb >> 16) & 255) + ((rgb >> 8) & 255) + (rgb & 255);
   }

   private static void checkLesson() {
      Song mary = Song.ALL[0];
      Lesson lesson = new Lesson(mary);
      assert lesson.expectedKey() == 4 && !lesson.finished();
      assert !lesson.press(0) && lesson.misses() == 1 && lesson.position() == 0 : "wrong key is a miss and does not advance";
      assert lesson.press(4) && lesson.position() == 1;
      for (int note = 1; note < mary.length(); note++) {
         assert lesson.press(mary.key(note));
      }
      assert lesson.finished() && lesson.expectedKey() == -1;
      assert !lesson.press(4) && lesson.misses() == 1 : "presses after the end are ignored";
      assert lesson.stars() == 2;

      assert perfect(mary).stars() == 3;
      Lesson sloppy = new Lesson(mary);
      for (int miss = 0; miss < 3; miss++) {
         sloppy.press(11);
      }
      assert sloppy.stars() == 1 : "three misses in 26 notes is one star";
   }

   private static Lesson perfect(Song song) {
      Lesson lesson = new Lesson(song);
      for (int note = 0; note < song.length(); note++) {
         lesson.press(song.key(note));
      }
      return lesson;
   }

   private static void checkRecords() throws IOException {
      File file = File.createTempFile("synthesizer-songs", ".txt");
      file.delete();
      SongRecords records = SongRecords.load(file);
      Song ode = Song.ALL[2];
      assert records.stars(ode) == 0 : "never finished";

      Lesson twoMisses = new Lesson(ode);
      twoMisses.press(11);
      twoMisses.press(11);
      for (int note = 0; note < ode.length(); note++) {
         twoMisses.press(ode.key(note));
      }
      assert records.add(twoMisses) && records.stars(ode) == 2 : "first finish is a new best";
      assert !records.add(twoMisses) : "same misses is not a new best";
      assert records.add(perfect(ode)) && records.stars(ode) == 3;
      assert !records.add(twoMisses) && records.stars(ode) == 3 : "a worse run keeps the best";

      SongRecords reloaded = SongRecords.load(file);
      assert reloaded.stars(ode) == 3 && reloaded.stars(Song.ALL[0]) == 0 : "records survive a reload";

      try (Writer writer = new FileWriter(file)) {
         writer.write("MARY=2,1\nnonsense\nODE=x,y\nTWINKLE=9,0\n");
      }
      SongRecords odd = SongRecords.load(file);
      assert odd.stars(Song.ALL[0]) == 2 && odd.stars(ode) == 0 && odd.stars(Song.ALL[1]) == 3 : "bad lines skipped, stars clamped";
      file.delete();
   }

   private static void checkTunes() throws IOException {
      Tune.Recorder recorder = new Tune.Recorder();
      assert recorder.song(Tune.MINE) == null : "nothing recorded yet";
      // E for a beat, D for half a beat, C for two beats (840 ms), then G: 420 ms is a beat.
      long[] times = {1000, 1420, 1630, 2470};
      int[] keys = {4, 2, 0, 7};
      for (int note = 0; note < keys.length; note++) {
         assert recorder.press(keys[note], times[note]);
      }
      Song tune = recorder.song(Tune.MINE);
      assert tune.length() == 4 && tune.id() == null && tune.title().equals(Tune.MINE);
      assert tune.beats(0) == 1 && tune.beats(1) == 0.5 && tune.beats(2) == 2 && tune.beats(3) == 2 : "lengths from the gaps, last note two beats";
      assert Tune.encode(tune).equals("e2c1a4h4");

      Tune.Recorder extremes = new Tune.Recorder();
      extremes.press(0, 0);
      extremes.press(12, 10);
      extremes.press(1, 60000);
      Song clamped = extremes.song(Tune.MINE);
      assert clamped.beats(0) == 0.5 && clamped.beats(1) == 4 : "lengths kept between half a beat and four beats";

      Tune.Recorder full = new Tune.Recorder();
      for (int note = 0; note < Tune.MAX_NOTES; note++) {
         assert full.press(note % PianoPanel.KEYS, note * 300L);
      }
      assert full.full() && !full.press(0, 1000000) && full.length() == Tune.MAX_NOTES : "a tune stops at the most notes a link carries";

      Song back = Tune.decode("e2c1a4h4", Tune.FRIENDS);
      assert back.length() == 4 && back.key(3) == 7 && back.beats(1) == 0.5 && back.title().equals(Tune.FRIENDS);
      assert Tune.encode(back).equals("e2c1a4h4") : "a code survives decoding";
      for (String bad : new String[]{"", "e2", "e2d", "n2a2", "e0a2", "e9a2", "E2A2", "e2a2".repeat(Tune.MAX_NOTES)}) {
         assert Tune.decode(bad, Tune.FRIENDS) == null : "not a tune: " + bad;
      }

      String page = "https://example.com/SynthesizerKeyboard/index.html";
      assert Tune.pageOf(page + "?tune=e2a2#x").equals(page) && Tune.pageOf("e2a2") == null;
      assert Tune.codeIn(page + "?embed&tune=E2a2&x=1").equals("e2a2") && Tune.codeIn(" e2 a2 ").equals("e2a2");
      assert Tune.message(page, back).equals(page + "?tune=e2c1a4h4") && Tune.message(null, back).equals("e2c1a4h4");

      File file = File.createTempFile("synthesizer-tune", ".txt");
      file.delete();
      assert Tune.load(file) == null : "no tune yet";
      Tune.save(file, back);
      Song friends = Tune.load(file);
      assert friends.title().equals(Tune.FRIENDS) && Tune.encode(friends).equals("e2c1a4h4") : "a friend's tune survives a reload";
      Tune.save(file, tune);
      assert Tune.load(file).title().equals(Tune.MINE);
      try (Writer writer = new FileWriter(file)) {
         writer.write("MINE=zz\n");
      }
      assert Tune.load(file) == null : "a broken tune is skipped";
      file.delete();
   }

   private static void checkFinder() {
      Song mary = Song.ALL[0];
      Song ode = Song.ALL[2];
      // Mary's first five, after some noodling, in C: found, and her lesson carries on at the sixth note.
      SongFinder finder = play("C C C E D C D");
      assert finder.song() == null : "four notes of Mary are not enough";
      finder.add(4);
      assert finder.song() == mary && finder.notes() == 5 && finder.inKey() : "E D C D E is Mary in C";
      finder.add(4);
      assert finder.song() == mary && finder.notes() == 6 : "each right note extends the match";
      Lesson lesson = new Lesson(mary, finder.notes());
      assert lesson.position() == 6 && lesson.expectedKey() == mary.key(6) && lesson.misses() == 0 : "the lesson carries on";
      finder.add(11);
      assert finder.song() == null : "a wrong note loses the song";
      // Ode to Joy two steps up is found, but not in its key.
      finder = play("F# F# G A A");
      assert finder.song() == ode && !finder.inKey() : "Ode to Joy in D is still Ode to Joy";
      // Twinkle in G folds round the one octave: G G D D E.
      finder = play("G G D D E");
      assert finder.song() == Song.ALL[1] && !finder.inKey() : "Twinkle in G";
      // One key over and over, or two, is no song; Jingle Bells needs its third note.
      finder = play("E E E E E E E G");
      assert finder.song() == null : "E E E E E E E G is not yet Jingle Bells";
      finder.add(0);
      assert finder.song() == Song.ALL[4] && finder.inKey() : "E x7 G C is Jingle Bells";
      // A whole song played leaves no note to carry on with, so it is not offered.
      finder = new SongFinder(Song.ALL);
      for (int note = 0; note < mary.length(); note++) {
         finder.add(mary.key(note));
         assert finder.song() == null || finder.notes() < finder.song().length() : "always a note left";
      }
      assert finder.song() == null : "Mary played to the end is not offered again";
      finder.clear();
      assert finder.song() == null && !finder.inKey();
   }

   private static SongFinder play(String notes) {
      SongFinder finder = new SongFinder(Song.ALL);
      Song song = new Song("X", "x", "x", notes);
      for (int note = 0; note < song.length(); note++) {
         finder.add(song.key(note));
      }
      return finder;
   }
}
