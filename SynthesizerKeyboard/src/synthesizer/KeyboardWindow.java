package synthesizer;

import java.awt.BorderLayout;
import java.awt.Insets;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.Timer;

/**
 * The keyboard window: a lesson bar over the keys. Keys sound for as long as the computer key or the mouse button is
 * held. Picking a song starts a lesson that lights the next key to press, and Listen plays the song first. Space
 * records a tune of your own, which goes to the clipboard as a link (see Tune) for a friend to hear and learn.
 * With the microphone on (I, or its button), notes sung, whistled or played on a real instrument count like keys.
 * The looper (O) records two bars at a time into up to four layers that play round and round under the keys.
 * With chord keys on (Q, or its button), each key plays its chord (see Chord).
 * During a lesson a backing (A, or its pill over the falling notes) plays the song's chords under it (see Backing).
 */
public final class KeyboardWindow extends JFrame implements KeyListener {
   private static final int MOUSE = -1;
   private static final int BEAT_MILLIS = 420;
   /** How long the falling notes take to move down to the next note after a right one. */
   private static final int FOLLOW_MILLIS = 160;
   private static final int[] FANFARE = {0, 4, 7, 12};
   /** What a new sound plays when picked on the sound button: C E G. */
   private static final int[] PREVIEW = {0, 4, 7};
   /** The highest sound Up and the sound button reach (the first of the Effects family). */
   private static final int MAX_INSTRUMENT = 120;
   /** The microphone ignores what it hears until the keyboard's own notes have been silent this long. */
   private static final int ECHO_MILLIS = 500;
   /** The backing's channel, clear of the keys (0), the looper's layers (1 to 4) and the click (9). */
   private static final int BACKING_CHANNEL = 5;
   private static final int BACKING_VELOCITY = 58;
   private final MidiPlayer midiPlayer = new MidiPlayer();
   private final SongRecords records = SongRecords.load(new File(System.getProperty("user.home"), ".synthesizer-songs.txt"));
   private final PianoPanel piano = new PianoPanel();
   private final LessonBar bar = new LessonBar(this.records);
   private final RangeStrip range = new RangeStrip();
   private final File tuneFile = new File(System.getProperty("user.home"), ".synthesizer-tune.txt");
   /** The address of the page this runs on, for tune links; null on the desktop, which sends the code alone. */
   private final String page;
   /** The last tune recorded or received, the sixth song in the menu; null if there is none. */
   private Song tune = Tune.load(this.tuneFile);
   /** The tune being recorded, or null when not recording. */
   private Tune.Recorder recorder;
   private boolean spaceDown;
   /** Computer keys in note order from C (60) to C (72). */
   private final int[] keyCodes = new int[]{
      KeyEvent.VK_Z, KeyEvent.VK_S, KeyEvent.VK_X, KeyEvent.VK_D, KeyEvent.VK_C, KeyEvent.VK_V, KeyEvent.VK_G,
      KeyEvent.VK_B, KeyEvent.VK_H, KeyEvent.VK_N, KeyEvent.VK_J, KeyEvent.VK_M, KeyEvent.VK_COMMA
   };
   private int octaveShift = 0;
   private int instrument = 0;
   /**
    * Keys sounding, by what holds them (a key code, or MOUSE): {the keys lit, the MIDI notes}, one of each for a
    * note and three for a chord, so a release after an octave change stops the right notes.
    */
   private final Map<Integer, int[][]> heldNotes = new HashMap<>();
   /** Whether each key plays its chord rather than its note. */
   private boolean chords;
   /** Hears which song free play is the start of, so its lesson can carry on from there. */
   private final SongFinder finder = new SongFinder(Song.ALL);
   /** The song being played along with, or null in free play. */
   private Lesson lesson;
   private boolean newBest;
   /** The note Listen is playing, or -1; {@code listenRun} changes when it stops, so its pending timers do nothing. */
   private int listenNote = -1;
   private int listenRun = 0;
   /** The key and MIDI note Listen is sounding, or -1. */
   private int listenKey = -1;
   private int listenMidi;
   /**
    * An In time run of the lesson's song (see Timing), under way or just over, or null; {@code timingRun} changes when
    * one starts or stops, so its pending timers do nothing. {@code timingStart} is when its first note lands, and
    * {@code timingNote} the note on the keys (-1 in the count-in, the song's length once over).
    */
   private Timing timing;
   private int timingRun;
   private long timingStart;
   private int timingNote;
   /** In time counts in with a bar of clicks, on the General MIDI drum channel as the looper's are. */
   private static final int COUNT_IN = 4;
   private static final int CLICK_CHANNEL = 9;
   private static final int CLICK_NOTE = 76;
   private final Microphone microphone = new Microphone(new Microphone.Ears() {
      @Override
      public void listening() {
         KeyboardWindow.this.micState(LessonBar.MIC_ON);
         KeyboardWindow.this.bar.setNotice("Listening: sing, whistle or play " + (KeyboardWindow.this.lesson == null ? "a note" : "the gold note"));
      }

      @Override
      public void heard(int midi) {
         KeyboardWindow.this.heard(midi);
      }

      @Override
      public void hearing(int midi, int cents) {
         KeyboardWindow.this.hearing(midi, cents);
      }

      @Override
      public void failed(String why) {
         KeyboardWindow.this.micState(LessonBar.MIC_FAILED);
         KeyboardWindow.this.bar.setNotice(why);
      }
   });
   private int mic = LessonBar.MIC_OFF;
   private final LoopView loopView = new LoopView();
   private final Looper looper = new Looper(this.midiPlayer, new File(System.getProperty("user.home"), ".synthesizer-loop.txt"),
      () -> this.instrument, new Looper.Listener() {
         @Override
         public void changed() {
            KeyboardWindow.this.loopChanged();
         }

         @Override
         public void taken(int layer) {
            KeyboardWindow.this.bar.setNotice(layer < 0 ? "Nothing played in that take: Space to try again"
               : "Layer " + (layer + 1) + " is looping" + (KeyboardWindow.this.looper.loop().full() ? ": all four are full" : ": Space adds another"));
            KeyboardWindow.this.loopChanged();
         }
      });
   /** Whether the looper is on (the strip holds its buttons and its lanes sit over the keys). */
   private boolean looping;
   /** Whether Clear was pressed once and waits for a second press to delete every layer. */
   private boolean clearArmed;
   /** Whether lessons are backed by their chords; the chords of the lesson's song, and the MIDI notes sounding (none: empty). */
   private boolean backing = true;
   private int[] backingChords;
   private int[] backingNotes = new int[0];
   private int backingChord = -1;
   /** A screen narrower or shorter than these is a phone's (upright or on its side), which the window fills. */
   private static final int PHONE_WIDTH = 600;
   private static final int PHONE_HEIGHT = 500;
   /** A filled screen at least this tall has room for the looper's lanes as it is. */
   private static final int ROOMY_HEIGHT = 640;
   /** Whether the window fills a tall screen, so the looper's lanes open inside it and it does not grow for them. */
   private boolean roomy;
   /**
    * Duet (W, or its pill over the rising notes): in free play the keyboard answers each phrase you play (see Duet).
    * {@code call} holds the phrase so far (null before its first note); {@code duetRun} changes with each note and
    * when an answer stops, so pending timers do nothing; {@code answerKey} is the key the answer is sounding, or -1.
    */
   private boolean duet;
   private Tune.Recorder call;
   private int duetRun;
   private boolean answering;
   private int answerKey = -1;
   private int answerMidi;
   /** A phrase is over once no key has been played or held for this long. */
   private static final int PAUSE_MILLIS = 900;
   /** The answer's channel, clear of the keys (0), the looper's layers (1 to 4), the backing (5) and the click (9). */
   private static final int DUET_CHANNEL = 6;
   private static final int DUET_VELOCITY = 92;
   /**
    * By ear (E, or its button): the lesson's song in phrases with its notes hidden (see Echo), or null. Each phrase
    * is played by Duet's player, in the keys' own sound, its notes rising in lilac; you play it back and your notes rise in blue.
    */
   private Echo echo;
   /** The pause after a phrase played back (or a wrong note) before the next phrase (or the same one again) plays. */
   private static final int ECHO_GAP_MILLIS = 700;

   /** {@code friendCode} is the code of a tune a friend sent (null for none); {@code page} as in the field. */
   public KeyboardWindow(String page, String friendCode) {
      this.page = page;
      int screenWidth = (int)Toolkit.getDefaultToolkit().getScreenSize().getWidth();
      int screenHeight = (int)Toolkit.getDefaultToolkit().getScreenSize().getHeight();
      if (screenWidth < PHONE_WIDTH || screenHeight < PHONE_HEIGHT) {
         // A phone, upright or on its side: the keyboard is the whole screen, as an instrument is, its keys from edge to edge.
         Insets frame = this.getInsets();
         this.setSize(screenWidth + frame.left + frame.right, screenHeight + frame.top + frame.bottom);
         this.roomy = screenHeight >= ROOMY_HEIGHT;
      } else {
         // The space over the keys (falling notes in a lesson, your notes rising outside one) has room of its own.
         this.setSize(screenWidth * 3 / 4, Math.max(screenHeight / 2, 340) + PianoPanel.FALL + RangeStrip.HEIGHT);
      }
      this.setDefaultCloseOperation(3);
      this.addKeyListener(this);
      this.getContentPane().setLayout(new BorderLayout());
      JPanel top = new JPanel(new BorderLayout());
      top.setFocusable(false);
      top.add(this.bar, BorderLayout.NORTH);
      top.add(this.loopView, BorderLayout.CENTER);
      top.add(this.range, BorderLayout.SOUTH);
      this.getContentPane().add(top, BorderLayout.NORTH);
      this.getContentPane().add(this.piano, BorderLayout.CENTER);
      this.loopView.addMouseListener(new MouseAdapter() {
         @Override
         public void mousePressed(MouseEvent event) {
            KeyboardWindow.this.loopLaneClicked(KeyboardWindow.this.loopView.laneAt(event.getX(), event.getY()));
         }
      });
      MouseAdapter keys = new MouseAdapter() {
         /** The key the mouse (or a finger) holds down, or -1. */
         private int held = -1;

         @Override
         public void mousePressed(MouseEvent event) {
            int key = KeyboardWindow.this.piano.keyAt(event.getX(), event.getY());
            if (KeyboardWindow.this.piano.backingAt(event.getX(), event.getY())) {
               KeyboardWindow.this.toggleBacking();
            } else if (KeyboardWindow.this.piano.duetAt(event.getX(), event.getY())) {
               KeyboardWindow.this.toggleDuet();
            } else if (key >= 0) {
               KeyboardWindow.this.press(MOUSE, key);
               this.held = key;
            }
         }

         /** A glissando: sliding a held press onto another key lets the old one go and plays the new one. */
         @Override
         public void mouseDragged(MouseEvent event) {
            int key = KeyboardWindow.this.piano.keyAt(event.getX(), event.getY());
            if (this.held >= 0 && key >= 0 && key != this.held) {
               KeyboardWindow.this.release(MOUSE);
               KeyboardWindow.this.press(MOUSE, key);
               this.held = key;
            }
         }

         @Override
         public void mouseReleased(MouseEvent event) {
            KeyboardWindow.this.release(MOUSE);
            this.held = -1;
         }
      };
      MouseAdapter reach = new MouseAdapter() {
         /** Whether the press began on the small keys, so a drag slides the frame (a press on an arrow steps once). */
         private boolean sliding;

         @Override
         public void mousePressed(MouseEvent event) {
            int arrow = KeyboardWindow.this.range.arrowAt(event.getX());
            this.sliding = arrow == 0;
            KeyboardWindow.this.setOctave(arrow != 0 ? KeyboardWindow.this.octaveShift + arrow : KeyboardWindow.this.range.shiftAt(event.getX()));
         }

         @Override
         public void mouseDragged(MouseEvent event) {
            if (this.sliding) {
               KeyboardWindow.this.setOctave(KeyboardWindow.this.range.shiftAt(event.getX()));
            }
         }
      };
      this.range.addMouseListener(reach);
      this.range.addMouseMotionListener(reach);
      this.piano.addMouseListener(keys);
      this.piano.addMouseMotionListener(keys);
      this.bar.addMouseListener(new MouseAdapter() {
         @Override
         public void mousePressed(MouseEvent event) {
            KeyboardWindow window = KeyboardWindow.this;
            int chip = window.bar.chipAt(event.getX(), event.getY());
            int step = window.bar.soundAt(event.getX(), event.getY());
            if (step != 0) {
               window.stepFamily(step);
            } else if (window.bar.micAt(event.getX(), event.getY())) {
               window.toggleMic();
            } else if (window.bar.chordsAt(event.getX(), event.getY())) {
               window.toggleChords();
            } else if (window.bar.lessonChipAt(event.getX(), event.getY()) >= 0) {
               window.lessonButton(window.bar.lessonChipAt(event.getX(), event.getY()));
            } else if (window.looping) {
               window.loopButton(window.bar.loopChipAt(event.getX(), event.getY()));
            } else if (window.recorder != null) {
               window.stopRecording();
            } else if (chip == window.menu().length) {
               window.startRecording();
            } else if (chip == window.menu().length + 1) {
               window.startLooper();
            } else if (chip >= 0) {
               window.startSong(chip);
            }
         }
      });
      this.bar.setMenu(this.menu());
      this.updateTitle();
      this.refresh();
      this.setVisible(true);
      if (friendCode != null && friendCode.startsWith(Loop.LINK)) {
         this.openFriendsBand(friendCode);
      } else if (friendCode != null) {
         this.openFriendsTune(friendCode);
      }
   }

   /** The songs to pick from: the five, then the tune if there is one. */
   private Song[] menu() {
      if (this.tune == null) {
         return Song.ALL;
      }
      Song[] menu = Arrays.copyOf(Song.ALL, Song.ALL.length + 1);
      menu[Song.ALL.length] = this.tune;
      return menu;
   }

   /** Starts a lesson on the tune a friend sent, and plays it to the visitor first. */
   private void openFriendsTune(String code) {
      Song friends = Tune.decode(code, Tune.FRIENDS);
      if (friends == null) {
         this.bar.setNotice("That tune link is not complete");
         return;
      }
      this.keepTune(friends);
      this.startSong(this.menu().length - 1);
      later(700, this::listen);
   }

   /** Opens the looper on the band a friend sent (their layers, sounds, tempo and mutes) and plays it. */
   private void openFriendsBand(String code) {
      Loop friends = Loop.fromLink(code);
      if (friends == null) {
         this.bar.setNotice("That band link is not complete");
         return;
      }
      this.looper.adopt(friends);
      this.startLooper();
      later(700, () -> {
         if (this.looping && !this.looper.playing()) {
            this.looper.togglePlay();
         }
      });
   }

   private void keepTune(Song song) {
      this.tune = song;
      Tune.save(this.tuneFile, song);
      this.bar.setMenu(this.menu());
   }

   private void startRecording() {
      this.startSong(-1);
      this.recorder = new Tune.Recorder();
      this.bar.setRecording(true, null);
      this.refresh();
   }

   /** Ends the recording; a tune of two notes or more becomes the sixth song and its link goes to the clipboard. */
   private void stopRecording() {
      Song recorded = this.recorder.song(Tune.MINE);
      this.recorder = null;
      this.bar.setRecording(false, null);
      if (recorded == null || recorded.length() < 2) {
         this.bar.setNotice("Too short: record at least two notes");
         return;
      }
      this.keepTune(recorded);
      this.startSong(this.menu().length - 1);
      this.copyTune();
   }

   /** Puts the tune's link (or code, on the desktop) on the clipboard and says so. */
   private void copyTune() {
      if (this.tune != null) {
         this.copy(Tune.encode(this.tune), false);
      }
   }

   /** Puts the loop's link (or code) on the clipboard, so a friend hears the band and can play over it. */
   private void copyBand() {
      if (this.looper.loop().layers().isEmpty()) {
         this.bar.setNotice("Send: record first");
      } else {
         this.copy(this.looper.loop().link(), true);
      }
   }

   /** Puts the link to {@code code} (the code alone on the desktop) on the clipboard and says so. */
   private void copy(String code, boolean band) {
      String kind = this.page == null ? "Code" : "Link";
      try {
         Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(Tune.message(this.page, code)), null);
         // The looper's headline leaves less room for a notice, so the band's is short.
         this.bar.setNotice(band ? "Band " + kind.toLowerCase() + " copied" : kind + " copied: send it to a friend");
      } catch (RuntimeException e) {
         this.bar.setNotice("Could not copy the " + kind.toLowerCase() + ": " + code);   // headless, or the clipboard is busy
      }
   }

   /** Turns the looper on: the songs make way for its buttons, and its lanes open over the keys. */
   private void startLooper() {
      this.startSong(-1);
      this.clearArmed = false;
      this.bar.setLooper(this.looper);
      if (!this.looping && !this.roomy) {
         // The lanes take the rising notes' place and some more room, so the keys keep their size.
         this.setSize(this.getWidth(), this.getHeight() + LoopView.HEIGHT - PianoPanel.FALL);
      }
      this.looping = true;
      // On a tall filled screen the keys keep their shape under the lanes, and the notes played still rise over them.
      this.piano.setRising(this.roomy);
      this.loopView.setLooper(this.looper);
      this.bar.setNotice(this.looper.adopted() ? "A friend's band"
         : this.looper.loop().layers().isEmpty() ? null : "Your loop is back: P plays it");
      this.refresh();
   }

   /** Stops the loop and goes back to the songs; the loop is kept for next time. */
   private void stopLooper() {
      this.looper.stop();
      if (this.looping && !this.roomy) {
         this.setSize(this.getWidth(), this.getHeight() - LoopView.HEIGHT + PianoPanel.FALL);
      }
      this.looping = false;
      this.piano.setFits(0);
      this.piano.setRising(true);
      this.bar.setLooper(null);
      this.loopView.setLooper(null);
      this.bar.setNotice(null);
      this.refresh();
   }

   private void loopChanged() {
      int step = this.looper.step();
      this.piano.setFits(this.looping && step >= 0 ? this.looper.loop().fits(step) : 0);
      this.bar.repaint();
      this.loopView.repaint();
   }

   /** A looper button in the strip (LessonBar.LOOP_PLAY and so on), or -1 for none. */
   private void loopButton(int button) {
      if (button < 0) {
         return;
      }
      boolean clear = button == LessonBar.LOOP_CLEAR;
      this.bar.setNotice(null);
      if (button == LessonBar.LOOP_PLAY) {
         this.looper.togglePlay();
      } else if (button == LessonBar.LOOP_RECORD) {
         this.recordLayer();
      } else if (button == LessonBar.LOOP_BAND) {
         this.band();
      } else if (button == LessonBar.LOOP_SLOWER || button == LessonBar.LOOP_FASTER) {
         this.looper.changeTempo(button == LessonBar.LOOP_SLOWER ? -Loop.TEMPO_STEP : Loop.TEMPO_STEP);
      } else if (button == LessonBar.LOOP_CLICK) {
         this.looper.toggleClick();
      } else if (button == LessonBar.LOOP_UNDO) {
         if (!this.looper.undo()) {
            this.bar.setNotice("No layers to undo");
         }
      } else if (clear && this.clearArmed) {
         this.looper.clear();
         this.bar.setNotice("Every layer is gone: Space to start again");
      } else if (clear) {
         this.bar.setNotice(this.looper.loop().layers().isEmpty() ? "No layers to clear" : "Clear again to delete every layer");
      } else if (button == LessonBar.LOOP_SEND) {
         this.copyBand();
      } else if (button == LessonBar.LOOP_SONGS) {
         this.stopLooper();
      }
      this.clearArmed = clear && !this.clearArmed && !this.looper.loop().layers().isEmpty();
   }

   private void recordLayer() {
      if (this.looper.loop().full() && !this.looper.taking()) {
         this.bar.setNotice("All four layers are full: Undo or mute one");
         return;
      }
      this.looper.record();
   }

   /** Starts an empty loop as a band (bass and chords) and plays it; on a band already, the next groove. */
   private void band() {
      int groove = Groove.of(this.looper.loop());
      if (groove < 0 && !this.looper.loop().layers().isEmpty()) {
         // Short notices: the strip drops one that does not fit beside the headline.
         this.bar.setNotice("Band: Clear first");
         return;
      }
      int next = (groove + 1) % Groove.COUNT;
      this.looper.replace(Groove.layers(next));
      this.bar.setNotice(Groove.name(next) + ": " + Groove.chords(next));
   }

   /** A click on a lane: a layer's lane mutes or unmutes it, the empty lane records the next layer. */
   private void loopLaneClicked(int lane) {
      if (lane < 0) {
         return;
      }
      if (lane < this.looper.loop().layers().size()) {
         this.looper.toggleMute(lane);
      } else {
         this.loopButton(LessonBar.LOOP_RECORD);
      }
   }

   /** The looper's own keys; false for any other key, which then works as usual. */
   private boolean loopKey(int keyCode) {
      if (keyCode == KeyEvent.VK_SPACE) {
         if (!this.spaceDown) {
            this.spaceDown = true;
            this.loopButton(LessonBar.LOOP_RECORD);
         }
      } else if (keyCode == KeyEvent.VK_P) {
         this.loopButton(LessonBar.LOOP_PLAY);
      } else if (keyCode == KeyEvent.VK_E) {
         this.loopButton(LessonBar.LOOP_BAND);
      } else if (keyCode == KeyEvent.VK_MINUS) {
         this.loopButton(LessonBar.LOOP_SLOWER);
      } else if (keyCode == KeyEvent.VK_EQUALS || keyCode == KeyEvent.VK_PLUS) {
         this.loopButton(LessonBar.LOOP_FASTER);
      } else if (keyCode == KeyEvent.VK_K) {
         this.loopButton(LessonBar.LOOP_CLICK);
      } else if (keyCode == KeyEvent.VK_BACK_SPACE) {
         this.loopButton(LessonBar.LOOP_UNDO);
      } else if (keyCode == KeyEvent.VK_DELETE) {
         this.loopButton(LessonBar.LOOP_CLEAR);
      } else if (keyCode == KeyEvent.VK_ENTER) {
         this.loopButton(LessonBar.LOOP_SEND);
      } else if (keyCode == KeyEvent.VK_O || keyCode == KeyEvent.VK_ESCAPE) {
         this.loopButton(LessonBar.LOOP_SONGS);
      } else if (keyCode >= KeyEvent.VK_1 && keyCode < KeyEvent.VK_1 + Loop.MAX_LAYERS) {
         this.looper.toggleMute(keyCode - KeyEvent.VK_1);
      } else {
         return false;
      }
      return true;
   }

   private int keyIndex(int keyCode) {
      for (int index = 0; index < this.keyCodes.length; index++) {
         if (this.keyCodes[index] == keyCode) {
            return index;
         }
      }
      return -1;
   }

   /** Moves the keys to octave shift {@code shift} (clamped to the strip's reach); held notes keep their pitch. */
   private void setOctave(int shift) {
      this.octaveShift = Math.max(RangeStrip.LOWEST, Math.min(RangeStrip.HIGHEST, shift));
      this.range.setShift(this.octaveShift);
      this.piano.setOctave(4 + this.octaveShift);
      this.updateTitle();
   }

   /** Lights on the range strip the notes the keys are sounding. */
   private void showHeld() {
      int count = 0;
      for (int[][] held : this.heldNotes.values()) {
         count += held[1].length;
      }
      int[] notes = new int[count];
      for (int[][] held : this.heldNotes.values()) {
         for (int note : held[1]) {
            notes[--count] = note;
         }
      }
      this.range.setHeld(notes);
   }

   private int midiNote(int key) {
      return 60 + key + 12 * this.octaveShift;
   }

   /** The sound button: the first sound of the next or previous family (round from Effects to Piano), heard at once. */
   private void stepFamily(int step) {
      int families = MAX_INSTRUMENT / 8 + 1;
      this.setInstrument(Math.floorMod(this.instrument / 8 + step, families) * 8);
      for (int tone = 0; tone < PREVIEW.length; tone++) {
         int note = this.midiNote(PREVIEW[tone]);
         later(tone * 110, () -> this.midiPlayer.playNote(note, 260));
      }
      this.updateTitle();
   }

   private void setInstrument(int program) {
      this.instrument = program;
      this.midiPlayer.setInstrument(program);
      this.bar.setSound(program);
      this.loopView.setInstrument(program);
   }

   private void updateTitle() {
      this.setTitle("Synthesizer: " + LoopView.sound(this.instrument) + ", octave " + (this.octaveShift >= 0 ? "+" : "") + this.octaveShift
         + (this.chords ? ", chord keys" : ""));
   }

   /** Shows the lesson state on the bar and lights the next key. */
   private void refresh() {
      this.bar.setEcho(this.echo, this.answering);
      this.bar.show(this.lesson, this.listenNote, this.newBest, this.timing, this.timingNote);
      this.piano.setHint(this.timing != null ? this.timingKey() : this.lesson == null || this.listenNote >= 0 || this.echo != null ? -1 : this.lesson.expectedKey());
      this.piano.setDuet(!this.freePlay() ? -1 : !this.duet ? 0 : this.answering ? 2 : 1);
   }

   /** Whether the keys are in free play: no lesson, no recording, no looper. */
   private boolean freePlay() {
      return this.lesson == null && this.recorder == null && !this.looping;
   }

   /** Turns Duet on or off; on, a lesson gives way to free play. */
   private void toggleDuet() {
      this.duet = !this.duet || this.lesson != null;
      this.stopAnswer();
      this.call = null;
      if (this.duet && this.lesson != null) {
         this.startSong(-1);
      }
      this.bar.setNotice(this.duet ? "Duet on: play, then stop" : null);
      this.refresh();
   }

   /** Duet: a note of your phrase; an answer under way gives way to you. */
   private void duetNote(int key) {
      this.stopAnswer();
      if (this.call == null || this.call.full()) {
         this.call = new Tune.Recorder();
      }
      this.call.press(key, System.currentTimeMillis());
      this.waitForPause();
   }

   /** Duet: answers the phrase once nothing has been played or held for PAUSE_MILLIS. */
   private void waitForPause() {
      int run = ++this.duetRun;
      later(PAUSE_MILLIS, () -> {
         if (run != this.duetRun || !this.duet || !this.freePlay() || !this.heldNotes.isEmpty() || this.call == null) {
            return;
         }
         Song answer = Duet.answer(this.call.song("Duet"));
         this.call = null;
         if (answer == null) {
            this.bar.setNotice("Duet: play two notes or more");
            return;
         }
         // The answer takes a sound of its own family, so the two players tell apart (Vibraphone, or Organ beside Bells).
         this.midiPlayer.setInstrument(DUET_CHANNEL, this.instrument / 8 % 4 == 1 ? 16 : 11);
         this.answering = true;
         this.refresh();
         this.answerStep(run, answer, 0);
      });
   }

   private void answerStep(int run, Song answer, int note) {
      if (run != this.duetRun) {
         return;
      }
      if (note >= answer.length()) {
         this.stopAnswer();
         return;
      }
      int millis = (int)(answer.beats(note) * BEAT_MILLIS);
      this.answerKey = answer.key(note);
      this.answerMidi = this.midiNote(this.answerKey);
      this.midiPlayer.noteOn(DUET_CHANNEL, this.answerMidi, DUET_VELOCITY);
      this.piano.setPartner(this.answerKey, true);
      later(millis * 85 / 100, () -> {
         if (run == this.duetRun) {
            this.endAnswerNote();
         }
      });
      later(millis, () -> this.answerStep(run, answer, note + 1));
   }

   private void endAnswerNote() {
      if (this.answerKey >= 0) {
         this.midiPlayer.noteOff(DUET_CHANNEL, this.answerMidi);
         if (!this.isHeld(this.answerKey)) {
            this.piano.setPartner(this.answerKey, false);
         }
      }
      this.answerKey = -1;
   }

   /** Stops the answer (if one plays) and its pending notes; your turn again. */
   private void stopAnswer() {
      this.duetRun++;
      this.endAnswerNote();
      if (this.answering) {
         this.answering = false;
         this.refresh();
      }
   }

   /** By ear (E, or its button): starts the lesson's song (the first in free play) by ear; during a run, back to its lesson. */
   private void byEar() {
      boolean running = this.echo != null && !this.echo.finished();
      this.startSong(Math.max(0, this.songIndex()));
      if (!running) {
         this.startEcho();
      }
   }

   /** Starts the lesson's song by ear from its first phrase: the falling notes give way to the rising ones. */
   private void startEcho() {
      this.startSong(this.songIndex());
      this.echo = new Echo(this.lesson.song());
      this.piano.setSong(null);
      this.playPhrase();
   }

   /** By ear: plays the phrase to learn in the keys' sound, its keys going down and its notes rising in lilac. */
   private void playPhrase() {
      this.stopAnswer();
      this.midiPlayer.setInstrument(DUET_CHANNEL, this.instrument);
      this.answering = true;
      this.answerStep(this.duetRun, this.echo.phraseSong(), 0);
      this.refresh();
   }

   /** By ear: key {@code key}, pressed or heard; a key during the phrase stops it, as your turn has begun. */
   private void echoPlayed(int key) {
      if (this.echo.finished()) {
         return;
      }
      this.stopAnswer();
      Echo run = this.echo;
      int result = run.press(key);
      if (result == Echo.WRONG) {
         this.piano.miss(key);
         this.bar.setNotice("Not quite: listen again");
      } else if (result == Echo.PHRASE_DONE && run.finished()) {
         if (run.stars() == 3) {
            this.fanfare();
         }
      } else if (result == Echo.PHRASE_DONE) {
         this.bar.setNotice("Got it!");
      }
      if (result != Echo.RIGHT && !run.finished()) {
         int phrase = run.phrase();
         // Heard again only if you have not started the phrase over yourself meanwhile.
         later(ECHO_GAP_MILLIS, () -> {
            if (this.echo == run && run.phrase() == phrase && run.position() == run.phraseStart() && !this.answering) {
               this.playPhrase();
            }
         });
      }
   }

   /** In time: the key of the note on the keys now, or -1 in the count-in and once the run is over. */
   private int timingKey() {
      return this.timingNote >= 0 && this.timingNote < this.timing.song().length() ? this.timing.song().key(this.timingNote) : -1;
   }

   /**
    * In time (P, or its button): the song plays its backing at tempo after a bar of clicks and does not wait, and
    * each note played is judged by when it lands (see Timing). During a run, P stops it.
    */
   private void inTime() {
      boolean running = this.timing != null && this.timingNote < this.timing.song().length();
      this.startSong(Math.max(0, this.songIndex()));
      if (running) {
         return;
      }
      Song song = this.lesson.song();
      Timing run = new Timing(song, BEAT_MILLIS);
      this.timing = run;
      this.timingNote = -1;
      this.timingStart = System.currentTimeMillis() + COUNT_IN * BEAT_MILLIS;
      int id = this.timingRun;
      this.piano.run(run, COUNT_IN, BEAT_MILLIS);
      for (int beat = 0; beat < COUNT_IN; beat++) {
         int velocity = beat == 0 ? 110 : 80;
         later(beat * BEAT_MILLIS, () -> {
            if (id == this.timingRun) {
               this.midiPlayer.noteOn(CLICK_CHANNEL, CLICK_NOTE, velocity);
               later(80, () -> this.midiPlayer.noteOff(CLICK_CHANNEL, CLICK_NOTE));
            }
         });
      }
      for (int note = 0; note <= song.length(); note++) {
         int step = note;
         // The run is over once a late press on the last note could no longer count.
         later((int)(this.timingStart - System.currentTimeMillis() + run.at(note)) + (note == song.length() ? Timing.CLOSE_MILLIS : 0),
            () -> this.timingStep(id, step));
      }
      this.refresh();
   }

   /** In time: note {@code note} lands on the keys (its chord with it), or the run is over for the song's length. */
   private void timingStep(int id, int note) {
      if (id != this.timingRun) {
         return;
      }
      this.timingNote = note;
      this.piano.setNext(note);
      if (note < this.timing.song().length()) {
         this.backChord(note);
      } else {
         this.stopBacking();
         this.bar.setNotice(null);
         if (this.timing.stars() == 3) {
            this.fanfare();
         }
      }
      this.refresh();
   }

   /** In time: judges key {@code key}, pressed or heard now; presses in the count-in before the first note's reach do not count. */
   private void timed(int key) {
      long millis = System.currentTimeMillis() - this.timingStart;
      if (this.timingNote >= this.timing.song().length() || millis < -Timing.CLOSE_MILLIS) {
         return;
      }
      int note = this.timing.press(key, millis);
      if (note < 0) {
         this.piano.miss(key);
      } else {
         this.piano.repaint();
         this.bar.setNotice(this.timing.grade(note) == Timing.ON_TIME ? "On time!" : millis < this.timing.at(note) ? "Early" : "Late");
      }
   }

   /** Starts sounding key {@code key}, held by {@code holder} (a key code or MOUSE), and counts it in the lesson. */
   private void press(int holder, int key) {
      // Holding a key auto-repeats key presses; only the first one starts the note.
      if (this.heldNotes.containsKey(holder)) {
         return;
      }
      int[] keys = this.chords ? Chord.keys(key) : new int[]{key};
      int[] notes = this.chords ? Chord.intervals(key).clone() : new int[]{0};
      for (int tone = 0; tone < notes.length; tone++) {
         notes[tone] += this.midiNote(key);
         // A note another held chord is sounding already sounds on; starting it again would cut it short on release.
         if (!this.holdsNote(notes[tone])) {
            this.midiPlayer.noteOn(notes[tone]);
            if (this.looping) {
               this.looper.press(notes[tone]);
            }
         }
         this.piano.setPressed(keys[tone], true);
      }
      this.heldNotes.put(holder, new int[][]{keys, notes});
      this.showHeld();
      if (this.chords) {
         this.bar.setChords(true, Chord.name(key));
      }
      this.played(key);
   }

   /** Turns chord keys on or off; notes already held keep sounding until released. */
   private void toggleChords() {
      this.chords = !this.chords;
      this.bar.setChords(this.chords, null);
      this.piano.setChords(this.chords);
      this.bar.setNotice(this.chords ? "Chord keys: each key plays its chord, Z for C, X for Dm..." : null);
      this.updateTitle();
   }

   /** Lets the microphone go when the window closes without ending the program (NathaNOS disposes its apps' windows). */
   @Override
   public void dispose() {
      this.microphone.stop();
      this.looper.stop();
      this.stopBacking();
      this.stopAnswer();
      super.dispose();
   }

   /** Turns the microphone on or off. */
   private void toggleMic() {
      if (this.mic == LessonBar.MIC_OFF || this.mic == LessonBar.MIC_FAILED) {
         this.micState(LessonBar.MIC_ASKING);
         this.bar.setNotice(null);
         this.stopBacking();
         this.microphone.start();
      } else {
         this.microphone.stop();
         this.micState(LessonBar.MIC_OFF);
         this.bar.setNotice(null);
      }
   }

   private void micState(int state) {
      this.mic = state;
      this.piano.setBacking(this.backing, this.micListening(), this.backingChord);
      this.bar.setMic(state, -1, 0);
      this.piano.setHeard(-1);
   }

   /** Whether the microphone may be hearing the keyboard itself (a key held, Listen, the fanfare) rather than you. */
   private boolean echoing() {
      return !this.midiPlayer.quietFor(ECHO_MILLIS);
   }

   /** The tuner: the note the microphone hears now (-1 for none), shown on the button and tinted on the keys. */
   private void hearing(int midi, int cents) {
      boolean heard = midi >= 0 && !this.echoing();
      this.bar.setMic(this.mic, heard ? midi : -1, cents);
      this.piano.setHeard(heard ? Math.floorMod(midi, 12) : -1);
   }

   /** A note the microphone heard start: it counts like a key (the key of the same name, in any octave), unsounded. */
   private void heard(int midi) {
      if (this.echoing()) {
         return;
      }
      int key = Math.floorMod(midi, 12);
      int expected = this.echo != null && !this.echo.finished() ? this.echo.song().key(this.echo.position())
         : this.timing != null ? this.timingKey() : this.lesson != null ? this.lesson.expectedKey() : -1;
      if (key == 0 && expected == 12) {
         key = 12;
      }
      this.played(key);
   }

   /** Counts key {@code key}, pressed or heard, in the recording and the lesson, and takes over from Listen. */
   private void played(int key) {
      this.bar.setNotice(null);
      if (this.recorder != null) {
         this.recorder.press(key, System.currentTimeMillis());
         this.bar.setRecording(true, this.recorder.song(Tune.MINE));
         if (this.recorder.full()) {
            this.stopRecording();
         }
      }
      if (this.listenNote >= 0) {
         this.stopListening();
      }
      if (this.lesson == null && this.recorder == null && !this.looping) {
         this.finder.add(key);
         this.bar.setFound(this.finder.song(), this.finder.inKey());
         this.piano.setFound(this.finder.song() != null);
         if (this.duet) {
            this.duetNote(key);
         }
      }
      if (this.echo != null) {
         this.echoPlayed(key);
      } else if (this.timing != null) {
         this.timed(key);
      } else if (this.lesson != null && !this.lesson.finished()) {
         if (this.lesson.press(key)) {
            this.backChord(this.lesson.position() - 1);
            this.piano.follow(this.lesson.position(), FOLLOW_MILLIS);
         } else {
            this.piano.miss(key);
         }
         if (this.lesson.finished()) {
            this.newBest = this.lesson.song().id() != null && this.records.add(this.lesson);
            this.fanfare();
            // The last chord rings on under the fanfare.
            later(1200, () -> {
               if (this.lesson != null && this.lesson.finished()) {
                  this.stopBacking();
               }
            });
         }
      }
      this.refresh();
   }

   private void release(int holder) {
      int[][] held = this.heldNotes.remove(holder);
      if (held == null) {
         return;
      }
      this.showHeld();
      for (int note : held[1]) {
         // Overlapping chords share notes: a note stops with the last key holding it (Listen's note stops at its time).
         if (!this.holdsNote(note) && (this.listenKey < 0 || note != this.listenMidi)) {
            this.midiPlayer.noteOff(note);
            if (this.looping) {
               this.looper.release(note);
            }
         }
      }
      for (int key : held[0]) {
         if (!this.isHeld(key) && key != this.listenKey) {
            this.piano.setPressed(key, false);
         }
      }
      // Duet: the pause that ends a phrase counts from the last key let go.
      if (this.duet && this.call != null && this.heldNotes.isEmpty()) {
         this.waitForPause();
      }
   }

   /** Starts song {@code index} of the menu from its first note, or free play for -1. */
   private void startSong(int index) {
      this.stopListening();
      this.stopAnswer();
      this.call = null;
      this.echo = null;
      this.timing = null;
      this.timingRun++;
      this.bar.setNotice(null);
      Song song = index < 0 ? null : this.menu()[index];
      // The song just heard in free play, in its own key, carries on after the notes played.
      int played = song != null && song == this.finder.song() && this.finder.inKey() ? this.finder.notes() : 0;
      this.finder.clear();
      this.bar.setFound(null, false);
      this.piano.setFound(false);
      this.lesson = song == null ? null : new Lesson(song, played);
      this.stopBacking();
      this.backingChords = song == null ? null : Backing.chords(song);
      this.piano.setSong(song);
      if (played > 0) {
         this.piano.follow(played, 0);
         this.backChord(played - 1);
      }
      this.newBest = false;
      this.refresh();
   }

   /** A lesson's button in the strip (see LessonBar.lessonChipAt): what L, P, E, R, T, Space and 0 do, for a mouse or a finger. */
   private void lessonButton(int chip) {
      boolean done = this.lesson.finished() || this.timing != null && this.timingNote >= this.timing.song().length()
         || this.echo != null && this.echo.finished();
      if (chip == 4) {
         this.startSong(-1);
      } else if (chip == 1) {
         this.inTime();
      } else if (chip == 2) {
         this.byEar();
      } else if (chip == 0 && !done) {
         this.listen();
      } else if (chip == 3 && done && this.lesson.song().id() == null) {
         this.startRecording();
      } else if (this.echo != null && (chip == 0 || !done)) {
         // Again, or Restart, by ear.
         this.startEcho();
      } else {
         this.startSong(chip == 3 && done ? (this.songIndex() + 1) % this.menu().length : this.songIndex());
      }
   }

   private int songIndex() {
      Song[] menu = this.menu();
      for (int index = 0; this.lesson != null && index < menu.length; index++) {
         if (menu[index] == this.lesson.song()) {
            return index;
         }
      }
      return -1;
   }

   /** Plays the current song (the first one in free play) to the visitor, lighting each key; any piano key takes over. */
   private void listen() {
      if (this.echo != null && !this.echo.finished()) {
         this.playPhrase();
         return;
      }
      if (this.lesson == null || this.lesson.finished() || this.timing != null) {
         this.startSong(Math.max(0, this.songIndex()));
      }
      this.stopListening();
      this.listenStep(this.listenRun, 0);
   }

   private void listenStep(int run, int note) {
      if (run != this.listenRun) {
         return;
      }
      Song song = this.lesson.song();
      if (note >= song.length()) {
         this.stopListening();
         return;
      }
      int millis = (int)(song.beats(note) * BEAT_MILLIS);
      this.listenNote = note;
      this.listenKey = song.key(note);
      this.listenMidi = this.midiNote(this.listenKey);
      this.midiPlayer.noteOn(this.listenMidi);
      this.backChord(note);
      this.piano.setPressed(this.listenKey, true);
      this.piano.play(note, millis);
      this.refresh();
      later(millis * 85 / 100, () -> {
         if (run == this.listenRun) {
            this.endListenNote();
         }
      });
      later(millis, () -> this.listenStep(run, note + 1));
   }

   /** Whether a held key or chord lights key {@code key}. */
   private boolean isHeld(int key) {
      return this.holds(key, 0);
   }

   /** Whether a held key or chord sounds MIDI note {@code note}. */
   private boolean holdsNote(int note) {
      return this.holds(note, 1);
   }

   private boolean holds(int value, int part) {
      for (int[][] held : this.heldNotes.values()) {
         for (int each : held[part]) {
            if (each == value) {
               return true;
            }
         }
      }
      return false;
   }

   /** Stops the note Listen is sounding, unless the visitor has taken over on that same key or note. */
   private void endListenNote() {
      if (this.listenKey >= 0) {
         if (!this.holdsNote(this.listenMidi)) {
            this.midiPlayer.noteOff(this.listenMidi);
         }
         if (!this.isHeld(this.listenKey)) {
            this.piano.setPressed(this.listenKey, false);
         }
      }
      this.listenKey = -1;
   }

   private void stopListening() {
      this.listenRun++;
      this.endListenNote();
      if (this.listenNote >= 0) {
         this.listenNote = -1;
         // The lesson goes back to where it was; its chord sounds again with the next right note.
         this.stopBacking();
         this.piano.follow(this.lesson.position(), FOLLOW_MILLIS * 2);
         this.refresh();
      }
   }

   private boolean micListening() {
      return this.mic == LessonBar.MIC_ASKING || this.mic == LessonBar.MIC_ON;
   }

   /** Sounds the chord the song has at note {@code note}, unless it is sounding already; the backing rests while the microphone listens. */
   private void backChord(int note) {
      int chord = this.backingChords == null ? -1 : Backing.at(this.backingChords, note);
      if (!this.backing || this.micListening() || chord == this.backingChord) {
         return;
      }
      this.stopBacking();
      this.backingChord = chord;
      this.backingNotes = chord < 0 ? new int[0] : Backing.notes(chord, this.midiNote(0));
      for (int midi : this.backingNotes) {
         this.midiPlayer.noteOn(BACKING_CHANNEL, midi, BACKING_VELOCITY);
      }
      this.piano.setBacking(this.backing, false, chord);
   }

   private void stopBacking() {
      for (int midi : this.backingNotes) {
         this.midiPlayer.noteOff(BACKING_CHANNEL, midi);
      }
      this.backingNotes = new int[0];
      this.backingChord = -1;
      this.piano.setBacking(this.backing, this.micListening(), -1);
   }

   /** Turns the backing on or off; turned on mid-song, it joins in at once on the chord of the note just played. */
   private void toggleBacking() {
      this.backing = !this.backing;
      this.stopBacking();
      if (this.backing && this.lesson != null && this.lesson.position() > 0 && !this.lesson.finished()) {
         this.backChord(this.lesson.position() - 1);
      }
      this.bar.setNotice(this.backing ? (this.micListening() ? "Backing on: it rests while the microphone listens" : "Backing on: the song's chords play under you") : "Backing off");
   }

   /** A quick rising arpeggio when a song is finished. */
   private void fanfare() {
      for (int step = 0; step < FANFARE.length; step++) {
         int note = this.midiNote(FANFARE[step]) + 12;
         int millis = step == FANFARE.length - 1 ? 500 : 160;
         later(250 + step * 90, () -> this.midiPlayer.playNote(note, millis));
      }
   }

   private static void later(int millis, Runnable action) {
      Timer timer = new Timer(Math.max(1, millis), event -> action.run());
      timer.setRepeats(false);
      timer.start();
   }

   @Override
   public final void keyTyped(KeyEvent event) {
   }

   @Override
   public final void keyPressed(KeyEvent event) {
      int keyCode = event.getKeyCode();
      int songs = this.menu().length;
      boolean recording = this.recorder != null;
      if (this.looping && this.loopKey(keyCode)) {
         return;
      }
      if (keyCode == KeyEvent.VK_SPACE) {
         // Holding Space auto-repeats it; only the first press counts.
         if (this.spaceDown) {
            return;
         }
         this.spaceDown = true;
         if (recording) {
            this.stopRecording();
         } else {
            this.startRecording();
         }
      } else if (keyCode == KeyEvent.VK_ENTER && !recording) {
         this.copyTune();
      } else if (keyCode == KeyEvent.VK_I) {
         this.toggleMic();
      } else if (keyCode == KeyEvent.VK_Q) {
         this.toggleChords();
      } else if (keyCode == KeyEvent.VK_A) {
         this.toggleBacking();
      } else if (keyCode == KeyEvent.VK_LEFT || keyCode == KeyEvent.VK_RIGHT) {
         this.setOctave(this.octaveShift + (keyCode == KeyEvent.VK_LEFT ? -1 : 1));
      } else if (keyCode == KeyEvent.VK_UP) {
         this.setInstrument(Math.min(MAX_INSTRUMENT, this.instrument + 1));
      } else if (keyCode == KeyEvent.VK_DOWN) {
         this.setInstrument(Math.max(0, this.instrument - 1));
      } else if (recording || this.looping) {
         // Song keys wait until the recording is stopped or the looper is off; the piano keys below still play.
      } else if (keyCode == KeyEvent.VK_O) {
         this.startLooper();
      } else if (keyCode == KeyEvent.VK_T) {
         this.startSong((this.songIndex() + 1) % songs);
      } else if (keyCode >= KeyEvent.VK_1 && keyCode < KeyEvent.VK_1 + songs) {
         this.startSong(keyCode - KeyEvent.VK_1);
      } else if (keyCode == KeyEvent.VK_0) {
         this.startSong(-1);
      } else if (keyCode == KeyEvent.VK_R && this.echo != null) {
         this.startEcho();
      } else if (keyCode == KeyEvent.VK_R && this.lesson != null) {
         this.startSong(this.songIndex());
      } else if (keyCode == KeyEvent.VK_L) {
         this.listen();
      } else if (keyCode == KeyEvent.VK_P) {
         this.inTime();
      } else if (keyCode == KeyEvent.VK_W) {
         this.toggleDuet();
      } else if (keyCode == KeyEvent.VK_E) {
         this.byEar();
      }
      this.updateTitle();

      int index = this.keyIndex(keyCode);
      if (index >= 0) {
         this.press(keyCode, index);
      }
   }

   @Override
   public final void keyReleased(KeyEvent event) {
      if (event.getKeyCode() == KeyEvent.VK_SPACE) {
         this.spaceDown = false;
      }
      this.release(event.getKeyCode());
   }
}
