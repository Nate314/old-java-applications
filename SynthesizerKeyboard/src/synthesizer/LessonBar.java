package synthesizer;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.JPanel;

/**
 * The strip above the keys. In free play it lists the songs with their best stars, the recorded tune if there is
 * one, and Record; during a song it shows the notes coming up (the computer key and note name, wider for longer
 * notes) with the next one lit; after a song it shows the stars won. While recording it shows the notes so far.
 * The microphone button sits at the top right, and doubles as a tuner while the microphone listens; the chord keys
 * button sits left of it, and names the chord last played while they are on. Left of that the sound button names the
 * sound the keys play, with arrows to step through its families. With the
 * looper on, the strip holds the looper's buttons instead, each with its key.
 */
public final class LessonBar extends JPanel {
   public static final int HEIGHT = 100;
   private static final Color BACKGROUND = new Color(32, 35, 46);
   private static final Color CHIP = new Color(52, 57, 74);
   private static final Color PLAYED = new Color(46, 92, 70);
   private static final Color MISSED = new Color(110, 48, 56);
   private static final Color NEXT = new Color(255, 196, 60);
   private static final Color LISTEN = new Color(96, 164, 255);
   private static final Color TEXT = new Color(238, 240, 246);
   private static final Color SOFT = new Color(160, 166, 184);
   private static final Color RECORD = new Color(232, 72, 72);
   private static final Color STAR_OFF = new Color(88, 94, 112);
   private static final Color IN_TUNE = new Color(110, 214, 140);
   /** The microphone's states, for setMic. */
   public static final int MIC_OFF = 0;
   public static final int MIC_ASKING = 1;
   public static final int MIC_ON = 2;
   public static final int MIC_FAILED = 3;
   private static final int MIC_TOP = 8;
   private static final int MIC_HEIGHT = 24;
   private static final Font HEADLINE = new Font("SansSerif", Font.BOLD, 16);
   private static final Font HELP = new Font("SansSerif", Font.PLAIN, 12);
   private static final Font CHIP_FONT = new Font("SansSerif", Font.BOLD, 13);
   private static final Font SMALL_CHIP_FONT = new Font("SansSerif", Font.BOLD, 11);
   private static final Font LETTER_FONT = new Font("SansSerif", Font.BOLD, 18);
   private static final int CHIP_TOP = 38;
   private static final int MARGIN = 10;
   private static final int NOTE_UNIT = 34;

   private final SongRecords records;
   private Lesson lesson;
   private int listenNote = -1;
   private boolean newBest;
   /** The songs in the free play menu, which ends with a Record chip. */
   private Song[] menu = Song.ALL;
   /** The song free play was heard to be the start of (gold in the menu), or null; and whether picking it carries on. */
   private Song found;
   private boolean carryOn;
   /** Whether recording is on, and the notes so far (null before the first). */
   private boolean recording;
   private Song recorded;
   /** A line shown in gold in place of the help, such as "Link copied", until it is cleared; null for none. */
   private String notice;
   private int mic = MIC_OFF;
   /** The note the microphone hears (MIDI), or -1, and how far off it is in cents. */
   private int micNote = -1;
   private int micCents;
   /** Whether chord keys are on, and the chord last played (null before the first). */
   private boolean chords;
   private String chordName;
   /** The General MIDI program the keys play, named on the sound button. */
   private int sound;
   private static final Color CHORDS_ON = new Color(34, 52, 88);
   /** The looper, while it is on; null otherwise. */
   private Looper looper;
   private static final int LOOP_CHIPS = 10;
   /** The looper's buttons, by their index in loopChipAt. */
   public static final int LOOP_PLAY = 0;
   public static final int LOOP_RECORD = 1;
   public static final int LOOP_BAND = 2;
   public static final int LOOP_SLOWER = 3;
   public static final int LOOP_FASTER = 4;
   public static final int LOOP_CLICK = 5;
   public static final int LOOP_UNDO = 6;
   public static final int LOOP_CLEAR = 7;
   public static final int LOOP_SEND = 8;
   public static final int LOOP_SONGS = 9;
   private static final String[] LOOP_KEYS = {"P", "Space", "E", "-", "=", "K", "Bksp", "Del", "Enter", "O"};
   /** How many buttons a lesson has at the right of the strip (see lessonChipAt). */
   private static final int LESSON_CHIPS = 5;
   /** A By ear run of the lesson's song (see Echo), or null; and whether its phrase is being played to you. */
   private Echo echo;
   private boolean echoPlaying;
   /** An In time run (see Timing) under way or just over, or null; and the note on the keys (-1 in the count-in, the song's length once over). */
   private Timing timing;
   private int timingNote;

   public LessonBar(SongRecords records) {
      this.records = records;
      this.setFocusable(false);
      this.setPreferredSize(new Dimension(0, HEIGHT));
   }

   /** Shows {@code lesson} (null for free play); {@code listenNote} is the note being played to the visitor, or -1. */
   public void show(Lesson lesson, int listenNote, boolean newBest) {
      this.show(lesson, listenNote, newBest, null, 0);
   }

   /** As above, with an In time run of the lesson's song ({@code timing} null for none) at note {@code timingNote}. */
   public void show(Lesson lesson, int listenNote, boolean newBest, Timing timing, int timingNote) {
      this.lesson = lesson;
      this.listenNote = listenNote;
      this.newBest = newBest;
      this.timing = timing;
      this.timingNote = timingNote;
      this.repaint();
   }

   /** Shows a By ear run ({@code echo} null for none), {@code playing} while the keyboard plays its phrase; takes effect with show. */
   public void setEcho(Echo echo, boolean playing) {
      this.echo = echo;
      this.echoPlaying = playing;
   }

   /** Whether a By ear run is over and its result is shown. */
   private boolean echoOver() {
      return this.echo != null && this.echo.finished();
   }

   /** Whether an In time run is over and its result is shown. */
   private boolean timingOver() {
      return this.timing != null && this.timingNote >= this.timing.song().length();
   }

   /** Whether the strip shows a result: the lesson finished, or an In time run over. */
   private boolean done() {
      return this.lesson.finished() || this.timingOver() || this.echoOver();
   }

   /** Lights {@code song}'s chip in gold as the song just heard (null for none), saying whether it plays on or starts over. */
   public void setFound(Song song, boolean carryOn) {
      this.found = song;
      this.carryOn = carryOn;
      this.repaint();
   }

   public void setMenu(Song[] menu) {
      this.menu = menu;
      this.repaint();
   }

   /** Shows the recording ({@code soFar} is null before the first note), or ends it. */
   public void setRecording(boolean on, Song soFar) {
      this.recording = on;
      this.recorded = soFar;
      this.repaint();
   }

   /** Shows the looper's buttons, or the songs again for null. */
   public void setLooper(Looper looper) {
      this.looper = looper;
      this.repaint();
   }

   /** With the looper on, the button at a point (LOOP_PLAY to LOOP_SONGS), or -1. */
   public int loopChipAt(int x, int y) {
      if (this.looper == null || y < CHIP_TOP || y > HEIGHT - MARGIN || x < MARGIN) {
         return -1;
      }
      int chip = (x - MARGIN) / this.loopChipWidth();
      return chip < LOOP_CHIPS ? chip : -1;
   }

   /**
    * During a lesson, the button at a point, or -1: 0 Listen, 1 In time (Stop during a run), 2 By ear (Stop during a
    * run), 3 Restart and 4 Songs while the song is played, and after its last note (or an In time or By ear run) 0
    * Again, 1 In time, 2 By ear, 3 Next (Reply on a recorded tune) and 4 Songs. They do what L, P, E, R, T, Space and
    * 0 do, for a mouse or a finger with no keyboard.
    */
   public int lessonChipAt(int x, int y) {
      int left = this.lessonChipsLeft();
      if (this.looper != null || this.recording || this.lesson == null || y < CHIP_TOP || y > HEIGHT - MARGIN || x < left) {
         return -1;
      }
      int chip = (x - left) / this.lessonChipWidth();
      return chip < LESSON_CHIPS ? chip : -1;
   }

   private int lessonChipWidth() {
      return this.getWidth() < 420 ? 44 : this.getWidth() < 640 ? 64 : 78;
   }

   private int lessonChipsLeft() {
      return this.getWidth() - MARGIN - LESSON_CHIPS * this.lessonChipWidth();
   }

   private int loopChipWidth() {
      return Math.max(1, (this.getWidth() - 2 * MARGIN) / LOOP_CHIPS);
   }

   public void setNotice(String notice) {
      this.notice = notice;
      this.repaint();
   }

   /** Shows the microphone's state, and while it is on the note it hears ({@code midi} -1 for none). */
   public void setMic(int state, int midi, int cents) {
      if (state != this.mic || midi != this.micNote || cents != this.micCents) {
         this.mic = state;
         this.micNote = midi;
         this.micCents = cents;
         this.repaint();
      }
   }

   /** Shows chord keys on or off, and while on the chord just played ({@code name} null to keep the last one). */
   public void setChords(boolean on, String name) {
      this.chordName = on && name == null && this.chords ? this.chordName : name;
      this.chords = on;
      this.repaint();
   }

   /** Shows the sound the keys play. */
   public void setSound(int program) {
      this.sound = program;
      this.repaint();
   }

   /**
    * Whether a point is on the sound button, and which way it steps: -1 on its left arrow, 1 elsewhere on it (its
    * right arrow, its name, or the whole button when narrow), 0 off it.
    */
   public int soundAt(int x, int y) {
      int left = this.soundLeft();
      if (y < MIC_TOP || y >= MIC_TOP + MIC_HEIGHT || x < left || x >= this.chordsLeft() - 6) {
         return 0;
      }
      return this.soundWidth() >= 100 && x < left + 26 ? -1 : 1;
   }

   private int soundWidth() {
      return this.getWidth() < 420 ? 34 : 124;
   }

   private int soundLeft() {
      return this.chordsLeft() - 6 - this.soundWidth();
   }

   /** Whether a point is on the chord keys button. */
   public boolean chordsAt(int x, int y) {
      return y >= MIC_TOP && y < MIC_TOP + MIC_HEIGHT && x >= this.chordsLeft() && x < this.micLeft() - 6;
   }

   private int chordsLeft() {
      return this.micLeft() - 6 - (this.getWidth() < 420 ? 34 : 100);
   }

   /** Whether a point is on the microphone button. */
   public boolean micAt(int x, int y) {
      return y >= MIC_TOP && y < MIC_TOP + MIC_HEIGHT && x >= this.micLeft() && x < this.getWidth() - MARGIN;
   }

   /** The button shows a word or the note heard when there is room, else the microphone alone. */
   private int micWidth() {
      return this.getWidth() < 420 ? 34 : 132;
   }

   private int micLeft() {
      return this.getWidth() - MARGIN - this.micWidth();
   }

   /**
    * In free play, the chip at a point: a song's index in the menu, the menu's length for Record, one more for the
    * looper, or -1.
    */
   public int chipAt(int x, int y) {
      if (this.looper != null || this.recording || this.lesson != null || y < CHIP_TOP || y > HEIGHT - MARGIN || x < MARGIN) {
         return -1;
      }
      int chip = (x - MARGIN) / this.menuChipWidth();
      return chip <= this.menu.length + 1 ? chip : -1;
   }

   private int menuChipWidth() {
      return Math.max(1, (this.getWidth() - 2 * MARGIN) / (this.menu.length + 2));
   }

   @Override
   protected void paintComponent(Graphics graphics) {
      super.paintComponent(graphics);
      Graphics2D g = (Graphics2D)graphics;
      g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
      g.setColor(BACKGROUND);
      g.fillRect(0, 0, this.getWidth(), this.getHeight());
      if (this.looper != null) {
         this.header(g, "Looper", TEXT, "Play over your loop: each layer keeps its own sound   1-4 mute a layer");
         this.paintLoopChips(g);
      } else if (this.recording) {
         int notes = this.recorded == null ? 0 : this.recorded.length();
         this.header(g, "Recording", RECORD, (notes == 0 ? "Play your tune" : notes + " of " + Tune.MAX_NOTES + " notes")
            + "   Space or click here to stop");
         if (this.recorded == null) {
            this.paintLine(g, "Play the keys. Your timing sets the note lengths.");
         } else {
            this.paintNotes(g, this.recorded, this.lastFitting(this.recorded), notes - 1, RECORD, this.getWidth() - MARGIN);
         }
      } else if (this.lesson == null && this.found != null) {
         this.header(g, "That's " + this.found.shortTitle() + "!", NEXT,
            (java.util.Arrays.asList(this.menu).indexOf(this.found) + 1) + " or click it to " + (this.carryOn ? "play on with the notes lit" : "learn it"));
         this.paintMenu(g);
      } else if (this.lesson == null) {
         this.header(g, "Free play", TEXT, "Pick a song: click it, or T or 1-" + this.menu.length + "   Space record   O looper   W duet");
         this.paintMenu(g);
      } else if (this.echoOver()) {
         this.header(g, this.lesson.song().title() + ": by ear", TEXT, "R again   P in time   0 free play");
         this.paintResult(g);
         this.paintLessonChips(g);
      } else if (this.echo != null) {
         String title = this.lesson.song().title();
         this.header(g, (this.echoPlaying ? "Listen: " : "Your turn: ") + title, this.echoPlaying ? LISTEN : NEXT,
            "Phrase " + (this.echo.phrase() + 1) + " of " + this.echo.phrases() + "   play it back   L hear it again   E stops");
         int position = this.echo.position();
         this.paintNotes(g, this.echo.song(), Math.max(this.echo.phraseStart(), position - 2), this.echoPlaying ? -1 : position, NEXT,
            this.lessonChipsLeft() - 4);
         this.paintLessonChips(g);
      } else if (this.timingOver()) {
         this.header(g, this.lesson.song().title() + ": in time", TEXT, "P again in time   R learn it   0 free play");
         this.paintResult(g);
         this.paintLessonChips(g);
      } else if (this.timing != null) {
         String title = this.lesson.song().title();
         this.header(g, this.timingNote < 0 ? "Get ready: " + title : "In time: " + title, NEXT, "Play each note as it lands   P stops");
         this.paintNotes(g, this.lesson.song(), Math.max(0, this.timingNote - 2), this.timingNote, NEXT, this.lessonChipsLeft() - 4);
         this.paintLessonChips(g);
      } else if (this.lesson.finished()) {
         this.header(g, this.lesson.song().title() + ": done!", TEXT,
            this.onTune() ? "R again   P in time   Space reply   0 free play" : "R again   P in time   T next song   0 free play");
         this.paintResult(g);
         this.paintLessonChips(g);
      } else if (this.listenNote >= 0) {
         this.header(g, "Listening: " + this.lesson.song().title(), TEXT, "Press any piano key to play it yourself");
         this.paintNotes(g, this.lesson.song(), Math.max(0, this.listenNote - 2), this.listenNote, LISTEN, this.lessonChipsLeft() - 4);
         this.paintLessonChips(g);
      } else {
         this.header(g, this.lesson.song().title(), TEXT, "Note " + (this.lesson.position() + 1) + " of " + this.lesson.song().length()
            + "   misses " + this.lesson.misses() + "   L listen   P in time   E by ear   R restart   A backing   0 free play");
         this.paintNotes(g, this.lesson.song(), Math.max(0, this.lesson.position() - 2), this.lesson.position(), NEXT, this.lessonChipsLeft() - 4);
         this.paintLessonChips(g);
      }
   }

   /** Whether the lesson is on a recorded tune (which keeps no records) rather than one of the five songs. */
   private boolean onTune() {
      return this.lesson != null && this.lesson.song().id() == null;
   }

   /** The headline (with a red dot while recording), and the help, or the notice in gold, right-aligned. */
   private void header(Graphics2D g, String headline, Color headlineColor, String help) {
      g.setFont(HEADLINE);
      g.setColor(headlineColor);
      int x = MARGIN;
      if (headlineColor == RECORD) {
         g.fillOval(x, 12, 14, 14);
         x += 20;
      }
      headline = fit(g.getFontMetrics(), headline, this.soundLeft() - 8 - x);
      g.drawString(headline, x, 24);
      int headlineEnd = x + g.getFontMetrics().stringWidth(headline);
      this.paintMic(g);
      this.paintChords(g);
      this.paintSound(g);
      int rightEdge = this.soundLeft() - MARGIN;
      String right = this.notice != null ? this.notice : help;
      g.setFont(this.notice != null ? HEADLINE : HELP);
      g.setColor(this.notice != null ? NEXT : SOFT);
      int rightWidth = g.getFontMetrics().stringWidth(right);
      // Right-aligned when there is room, else dropped: the chips below say enough on a narrow window.
      if (headlineEnd + rightWidth + MARGIN <= rightEdge) {
         g.drawString(right, rightEdge - rightWidth, 24);
      }
   }

   /**
    * The microphone button: "Sing along" while off; while on, the note heard and how far off it is (green when
    * within 10 cents), or "Listening..." in the quiet.
    */
   private void paintMic(Graphics2D g) {
      int left = this.micLeft();
      int width = this.micWidth();
      boolean on = this.mic == MIC_ON;
      g.setColor(on ? new Color(70, 40, 46) : CHIP);
      g.fillRoundRect(left, MIC_TOP, width, MIC_HEIGHT, MIC_HEIGHT, MIC_HEIGHT);
      if (on) {
         g.setColor(RECORD);
         g.drawRoundRect(left, MIC_TOP, width - 1, MIC_HEIGHT - 1, MIC_HEIGHT, MIC_HEIGHT);
      }
      // The microphone: a capsule on a cradle and a stem.
      int cx = left + 17;
      g.setColor(on ? RECORD : this.mic == MIC_FAILED ? STAR_OFF : TEXT);
      g.fillRoundRect(cx - 3, MIC_TOP + 4, 7, 10, 7, 7);
      g.drawArc(cx - 6, MIC_TOP + 6, 13, 11, 180, 180);
      g.drawLine(cx, MIC_TOP + 17, cx, MIC_TOP + 20);
      g.drawLine(cx - 3, MIC_TOP + 20, cx + 4, MIC_TOP + 20);
      if (this.mic == MIC_FAILED) {
         g.setColor(RECORD);
         g.drawLine(cx - 7, MIC_TOP + 20, cx + 8, MIC_TOP + 3);
      }
      if (width < 100) {
         return;
      }
      String label;
      Color color = TEXT;
      if (this.mic == MIC_OFF) {
         label = "Sing along";
      } else if (this.mic == MIC_ASKING) {
         label = "Allow mic...";
         color = NEXT;
      } else if (this.mic == MIC_FAILED) {
         label = "No mic";
         color = SOFT;
      } else if (this.micNote < 0) {
         label = "Listening...";
         color = SOFT;
      } else {
         label = Song.noteName(Math.floorMod(this.micNote, 12)) + (this.micNote / 12 - 1)
            + "  " + (this.micCents > 0 ? "+" : "") + this.micCents + "¢";
         color = Math.abs(this.micCents) <= 10 ? IN_TUNE : NEXT;
      }
      g.setFont(CHIP_FONT);
      g.setColor(color);
      g.drawString(label, left + 30, MIC_TOP + 17);
   }

   /** The chord keys button: three stacked notes, then "Chords" while off, or the chord last played while on. */
   private void paintChords(Graphics2D g) {
      int left = this.chordsLeft();
      int width = this.micLeft() - 6 - left;
      g.setColor(this.chords ? CHORDS_ON : CHIP);
      g.fillRoundRect(left, MIC_TOP, width, MIC_HEIGHT, MIC_HEIGHT, MIC_HEIGHT);
      if (this.chords) {
         g.setColor(LISTEN);
         g.drawRoundRect(left, MIC_TOP, width - 1, MIC_HEIGHT - 1, MIC_HEIGHT, MIC_HEIGHT);
      }
      g.setColor(this.chords ? LISTEN : TEXT);
      for (int dot = 0; dot < 3; dot++) {
         g.fillOval(left + 12 + (dot == 1 ? 4 : 0), MIC_TOP + 4 + dot * 6, 7, 5);
      }
      g.drawLine(left + 23, MIC_TOP + 3, left + 23, MIC_TOP + 19);
      if (width < 80) {
         return;
      }
      g.setFont(CHIP_FONT);
      g.setColor(TEXT);
      g.drawString(this.chords && this.chordName != null ? this.chordName : "Chords", left + 32, MIC_TOP + 17);
   }

   /** The sound button: a note, or the sound's name between arrows when there is room. */
   private void paintSound(Graphics2D g) {
      int left = this.soundLeft();
      int width = this.soundWidth();
      g.setColor(CHIP);
      g.fillRoundRect(left, MIC_TOP, width, MIC_HEIGHT, MIC_HEIGHT, MIC_HEIGHT);
      g.setColor(TEXT);
      if (width < 100) {
         // An eighth note: head, stem and flag.
         g.fillOval(left + 10, MIC_TOP + 13, 9, 7);
         g.fillRect(left + 17, MIC_TOP + 4, 2, 13);
         g.drawLine(left + 18, MIC_TOP + 4, left + 23, MIC_TOP + 9);
         return;
      }
      int middle = MIC_TOP + MIC_HEIGHT / 2;
      g.fillPolygon(new int[]{left + 10, left + 16, left + 16}, new int[]{middle, middle - 5, middle + 5}, 3);
      int right = left + width - 10;
      g.fillPolygon(new int[]{right, right - 6, right - 6}, new int[]{middle, middle - 5, middle + 5}, 3);
      String name = LoopView.sound(this.sound);
      g.setFont(CHIP_FONT);
      if (g.getFontMetrics().stringWidth(name) > width - 48) {
         g.setFont(SMALL_CHIP_FONT);
      }
      g.drawString(name, left + (width - g.getFontMetrics().stringWidth(name)) / 2, MIC_TOP + 17);
   }

   /** {@code text}, cut short with ".." (keeping at least four characters) when it is wider than {@code room}. */
   static String fit(FontMetrics metrics, String text, int room) {
      if (metrics.stringWidth(text) <= room) {
         return text;
      }
      while (text.length() > 4 && metrics.stringWidth(text + "..") > room) {
         text = text.substring(0, text.length() - 1);
      }
      return text.trim() + "..";
   }

   private void paintLine(Graphics2D g, String line) {
      g.setFont(HELP);
      g.setColor(SOFT);
      g.drawString(line, MARGIN, CHIP_TOP + 26);
   }

   private void paintMenu(Graphics2D g) {
      int chipWidth = this.menuChipWidth();
      int chipHeight = HEIGHT - CHIP_TOP - MARGIN;
      for (int song = 0; song <= this.menu.length + 1; song++) {
         int x = MARGIN + song * chipWidth;
         if (song == this.menu.length + 1) {
            this.paintLoopChip(g, x, chipWidth, chipHeight);
            continue;
         }
         boolean record = song == this.menu.length;
         boolean found = !record && this.menu[song] == this.found;
         g.setColor(found ? NEXT : CHIP);
         g.fillRoundRect(x + 2, CHIP_TOP, chipWidth - 4, chipHeight, 10, 10);
         g.setFont(CHIP_FONT);
         g.setColor(found ? BACKGROUND : TEXT);
         // Too narrow for a name: just the number to press.
         String label = record ? (chipWidth < 90 ? "Rec" : "Record")
            : chipWidth < 90 ? String.valueOf(song + 1) : (song + 1) + "  " + this.menu[song].shortTitle();
         FontMetrics metrics = g.getFontMetrics();
         label = fit(metrics, label, chipWidth - 12);
         g.drawString(label, x + (chipWidth - metrics.stringWidth(label)) / 2, CHIP_TOP + 20);
         if (record) {
            g.setColor(RECORD);
            g.fillOval(x + chipWidth / 2 - 7, CHIP_TOP + 31, 14, 14);
         } else if (found) {
            // In place of the stars: what a click does with the notes just played.
            g.setFont(HELP);
            String action = this.carryOn ? "play on" : "learn it";
            int actionWidth = g.getFontMetrics().stringWidth(action);
            int center = x + chipWidth / 2;
            if (actionWidth <= chipWidth - 8) {
               g.drawString(action, center - actionWidth / 2, CHIP_TOP + 42);
            } else {
               g.fillPolygon(new int[]{center - 4, center - 4, center + 5}, new int[]{CHIP_TOP + 32, CHIP_TOP + 44, CHIP_TOP + 38}, 3);
            }
         } else if (this.menu[song].id() == null) {
            g.setFont(HELP);
            g.setColor(SOFT);
            String notes = this.menu[song].length() + " notes";
            g.drawString(notes, x + (chipWidth - g.getFontMetrics().stringWidth(notes)) / 2, CHIP_TOP + 42);
         } else {
            // Three stars span seven radii: smaller stars on a narrow chip.
            int radius = Math.max(3, Math.min(7, (chipWidth - 10) / 7));
            this.paintStars(g, x + chipWidth / 2, CHIP_TOP + 38, radius, this.records.stars(this.menu[song]));
         }
      }
   }

   /** The menu's Looper chip: its name over a ring of four dots, one per layer. */
   private void paintLoopChip(Graphics2D g, int x, int chipWidth, int chipHeight) {
      g.setColor(CHIP);
      g.fillRoundRect(x + 2, CHIP_TOP, chipWidth - 4, chipHeight, 10, 10);
      g.setFont(CHIP_FONT);
      g.setColor(TEXT);
      String label = chipWidth < 90 ? "Loop" : "Looper";
      g.drawString(label, x + (chipWidth - g.getFontMetrics().stringWidth(label)) / 2, CHIP_TOP + 20);
      int cx = x + chipWidth / 2;
      int cy = CHIP_TOP + 37;
      g.setColor(SOFT);
      g.drawOval(cx - 8, cy - 7, 16, 14);
      Color[] dots = {NEXT, LISTEN, IN_TUNE, RECORD};
      int[][] at = {{0, -7}, {8, 0}, {0, 7}, {-8, 0}};
      for (int dot = 0; dot < dots.length; dot++) {
         g.setColor(dots[dot]);
         g.fillOval(cx + at[dot][0] - 3, cy + at[dot][1] - 3, 6, 6);
      }
   }

   /** The looper's buttons, each with its key under its name; Record is red, and lit while a take is under way. */
   private void paintLoopChips(Graphics2D g) {
      int chipWidth = this.loopChipWidth();
      int chipHeight = HEIGHT - CHIP_TOP - MARGIN;
      Loop loop = this.looper.loop();
      // The Band button names the groove the loop is, and dims once the loop holds layers of its own.
      int groove = Groove.of(loop);
      String band = groove >= 0 ? Groove.name(groove) : "Band";
      String[] labels = {
         this.looper.playing() ? "Stop" : "Play",
         this.looper.taking() ? "Cancel" : loop.full() ? "Full" : "Record",
         band, "Slower", "Faster", loop.click() ? "Click on" : "Click off", "Undo", "Clear", "Send", "Songs"
      };
      // For a narrow window.
      String[] shorts = {
         labels[0], this.looper.taking() ? "X" : loop.full() ? "Full" : "Rec", band, "Slow", "Fast", loop.click() ? "Click" : "Off", "Undo", "Clear", "Send", "Songs"
      };
      for (int chip = 0; chip < LOOP_CHIPS; chip++) {
         int x = MARGIN + chip * chipWidth;
         boolean lit = chip == LOOP_RECORD && this.looper.taking() || chip == LOOP_PLAY && this.looper.playing() || chip == LOOP_BAND && groove >= 0;
         String label = labels[chip];
         if (g.getFontMetrics(chipFont(chipWidth)).stringWidth(label) > chipWidth - 8) {
            label = shorts[chip];
         }
         String key = chip == LOOP_SLOWER || chip == LOOP_FASTER ? LOOP_KEYS[chip] + "   " + loop.tempo() + " bpm" : LOOP_KEYS[chip];
         if (g.getFontMetrics(HELP).stringWidth(key) > chipWidth - 6) {
            key = LOOP_KEYS[chip];
         }
         // Band dims once the loop holds layers, and Send while it holds none.
         boolean dim = chip == LOOP_BAND && !lit && !loop.layers().isEmpty() || chip == LOOP_SEND && loop.layers().isEmpty();
         paintChip(g, x, chipWidth, chipHeight, lit ? (chip == LOOP_RECORD ? RECORD : PLAYED) : CHIP, label,
            chip == LOOP_RECORD && !lit && !loop.full() ? RECORD : dim ? SOFT : TEXT, key, lit ? TEXT : SOFT);
      }
   }

   /** A lesson's buttons at the right of the strip (see lessonChipAt), each with its key under its name; Listen is lit while it plays. */
   private void paintLessonChips(Graphics2D g) {
      boolean done = this.done();
      boolean running = this.timing != null && !done;
      boolean byEar = this.echo != null && !done;
      String[] labels = done ? new String[]{"Again", "In time", "By ear", this.onTune() ? "Reply" : "Next", "Songs"}
         : new String[]{"Listen", running ? "Stop" : "In time", byEar ? "Stop" : "By ear", "Restart", "Songs"};
      String[] keys = done ? new String[]{"R", "P", "E", this.onTune() ? "Space" : "T", "0"} : new String[]{"L", "P", "E", "R", "0"};
      int chipWidth = this.lessonChipWidth();
      int chipHeight = HEIGHT - CHIP_TOP - MARGIN;
      int left = this.lessonChipsLeft();
      // Over whatever the result's lines put there on a narrow strip.
      g.setColor(BACKGROUND);
      g.fillRect(left - 4, CHIP_TOP, this.getWidth() - left + 4, HEIGHT - CHIP_TOP);
      for (int chip = 0; chip < LESSON_CHIPS; chip++) {
         boolean lit = chip == 0 && (this.listenNote >= 0 || byEar && this.echoPlaying) || chip == 1 && running || chip == 2 && byEar;
         Color fill = !lit ? CHIP : chip == 0 ? LISTEN : NEXT;
         paintChip(g, left + chip * chipWidth, chipWidth, chipHeight, fill, labels[chip], lit ? BACKGROUND : TEXT, keys[chip],
            lit ? BACKGROUND : SOFT);
      }
   }

   private static Font chipFont(int chipWidth) {
      return chipWidth < 64 ? SMALL_CHIP_FONT : CHIP_FONT;
   }

   /** One button of the strip: its name, and under it the key that does the same. */
   private static void paintChip(Graphics2D g, int x, int chipWidth, int chipHeight, Color fill, String label, Color labelColor, String key, Color keyColor) {
      g.setColor(fill);
      g.fillRoundRect(x + 2, CHIP_TOP, chipWidth - 4, chipHeight, 10, 10);
      g.setFont(chipFont(chipWidth));
      g.setColor(labelColor);
      g.drawString(label, x + (chipWidth - g.getFontMetrics().stringWidth(label)) / 2, CHIP_TOP + 20);
      g.setFont(HELP);
      g.setColor(keyColor);
      g.drawString(key, x + (chipWidth - g.getFontMetrics().stringWidth(key)) / 2, CHIP_TOP + 40);
   }

   private static int noteWidth(Song song, int note) {
      return (int)(NOTE_UNIT * Math.max(1, Math.min(2, song.beats(note))));
   }

   /** The note from which the song's last notes fill the strip. */
   private int lastFitting(Song song) {
      int room = this.getWidth() - 2 * MARGIN;
      int first = song.length();
      while (first > 0 && room >= noteWidth(song, first - 1)) {
         first--;
         room -= noteWidth(song, first);
      }
      return first;
   }

   /** The song's notes from {@code first}, as many as fit left of {@code right}; note {@code current} in {@code lit}. */
   private void paintNotes(Graphics2D g, Song song, int first, int current, Color lit, int right) {
      int chipHeight = HEIGHT - CHIP_TOP - MARGIN;
      int x = MARGIN;
      for (int note = first; note < song.length(); note++) {
         int width = noteWidth(song, note);
         if (x + width > right) {
            break;
         }
         // By ear: the phrase's notes not played back yet are hidden, and the strip stops at the phrase's end.
         boolean hidden = this.echo != null && song == this.echo.song() && note >= this.echo.position();
         if (hidden && note >= this.echo.phraseEnd()) {
            break;
         }
         boolean now = note == current;
         // In time: the notes gone by unplayed show red.
         boolean missed = this.timing != null && song == this.timing.song() && note < current && this.timing.grade(note) == Timing.MISSED;
         g.setColor(now ? lit : missed ? MISSED : note < current ? PLAYED : CHIP);
         g.fillRoundRect(x + 2, CHIP_TOP, width - 4, chipHeight, 10, 10);
         int key = song.key(note);
         String letter = hidden ? "?" : PianoPanel.LETTERS[key];
         g.setColor(now ? BACKGROUND : TEXT);
         g.setFont(LETTER_FONT);
         FontMetrics metrics = g.getFontMetrics();
         g.drawString(letter, x + (width - metrics.stringWidth(letter)) / 2, CHIP_TOP + 23);
         g.setFont(HELP);
         metrics = g.getFontMetrics();
         g.setColor(now ? BACKGROUND : SOFT);
         String name = hidden ? "" : Song.noteName(key);
         g.drawString(name, x + (width - metrics.stringWidth(name)) / 2, CHIP_TOP + 42);
         x += width;
      }
   }

   /**
    * The stars won and the misses (or, after an In time run, the notes on time, close, missed and wrong), left of the
    * lesson's buttons: smaller stars on a narrow strip, and only the lines that fit.
    */
   private void paintResult(Graphics2D g) {
      boolean timed = this.timingOver();
      int stars = this.echoOver() ? this.echo.stars() : timed ? this.timing.stars() : this.lesson.stars();
      int radius = this.getWidth() < 420 ? 8 : this.getWidth() < 640 ? 10 : 16;
      int textLeft = MARGIN + radius * 7 + 8;
      int room = this.lessonChipsLeft() - 8 - textLeft;
      this.paintStars(g, MARGIN + radius * 7 / 2, CHIP_TOP + 26, radius, stars);
      int misses = this.lesson.misses();
      g.setFont(HEADLINE);
      g.setColor(TEXT);
      if (this.echoOver()) {
         g.drawString(fit(g.getFontMetrics(), this.echo.clean() + " of " + this.echo.phrases() + " first time", room), textLeft, CHIP_TOP + 22);
         g.setFont(HELP);
         g.setColor(SOFT);
         String rest = this.echo.wrong() == 0 ? "Every phrase by ear, no wrong notes" : this.echo.wrong() + " wrong " + (this.echo.wrong() == 1 ? "note" : "notes");
         g.drawString(fit(g.getFontMetrics(), rest, room), textLeft, CHIP_TOP + 42);
         return;
      }
      String line = timed ? this.timing.count(Timing.ON_TIME) + " on time" : misses == 0 ? "No misses!" : misses == 1 ? "1 miss" : misses + " misses";
      g.drawString(fit(g.getFontMetrics(), line, room), textLeft, CHIP_TOP + 22);
      if (timed) {
         int close = this.timing.count(Timing.CLOSE);
         String rest = close + " close, " + (this.timing.song().length() - close - this.timing.count(Timing.ON_TIME)) + " missed, "
            + this.timing.wrong() + " wrong";
         g.setFont(HELP);
         g.setColor(SOFT);
         g.drawString(fit(g.getFontMetrics(), rest, room), textLeft, CHIP_TOP + 42);
         return;
      }
      boolean best = this.newBest && !this.onTune();
      int lineWidth = g.getFontMetrics().stringWidth(line);
      boolean beside = best && lineWidth + 16 + g.getFontMetrics().stringWidth("New best!") <= room;
      if (beside) {
         g.setColor(NEXT);
         g.drawString("New best!", textLeft + 16 + lineWidth, CHIP_TOP + 22);
      }
      g.setFont(HELP);
      g.setColor(best && !beside ? NEXT : SOFT);
      // With no room beside the misses, "New best!" takes the second line.
      String help = best && !beside ? "New best!" : this.onTune() ? "Now record a reply: press Space."
         : stars == 3 ? "Perfect. Try another song." : "Three stars for no misses. Press R to try again.";
      if (g.getFontMetrics().stringWidth(help) <= room) {
         g.drawString(help, textLeft, CHIP_TOP + 42);
      }
   }

   /** Three stars centred on (centerX, centerY), the first {@code lit} of them gold. */
   private void paintStars(Graphics2D g, int centerX, int centerY, int radius, int lit) {
      for (int star = 0; star < 3; star++) {
         g.setColor(star < lit ? NEXT : STAR_OFF);
         star(g, centerX + (star - 1) * radius * 5 / 2, centerY, radius);
      }
   }

   private static void star(Graphics2D g, int centerX, int centerY, int radius) {
      int[] xs = new int[10];
      int[] ys = new int[10];
      for (int point = 0; point < 10; point++) {
         double r = point % 2 == 0 ? radius : radius * 0.45;
         double angle = -Math.PI / 2 + point * Math.PI / 5;
         xs[point] = centerX + (int)Math.round(r * Math.cos(angle));
         ys[point] = centerY + (int)Math.round(r * Math.sin(angle));
      }
      g.fillPolygon(xs, ys, 10);
   }
}
