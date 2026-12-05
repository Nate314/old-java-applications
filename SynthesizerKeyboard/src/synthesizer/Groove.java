package synthesizer;

import java.util.ArrayList;
import java.util.List;

/**
 * The looper's band: ready-made two-bar grooves, each a bass layer and a chord layer over four chords of two beats,
 * so an empty loop can start as a band to play along with or record over.
 */
public final class Groove {
   public static final int COUNT = 4;
   private static final String[] NAMES = {"Pop", "Fifties", "Ballad", "Offbeat"};
   /** Each groove's four chords, by key (see Chord): C G Am F, C Am F G, Am F C G, C F G F. */
   private static final int[][] CHORDS = {{0, 7, 9, 5}, {0, 9, 5, 7}, {9, 5, 0, 7}, {0, 5, 7, 5}};
   /** Each groove's bass and chord sounds (General MIDI programs). */
   private static final int[][] PROGRAMS = {{33, 4}, {32, 24}, {33, 48}, {33, 16}};
   /** Each groove's bass under one chord: {step, length, semitones above the root}. */
   private static final int[][][] BASS = {
      {{0, 3, 0}, {4, 2, 0}, {6, 2, 7}},
      {{0, 4, 0}, {4, 4, 7}},
      {{0, 2, 0}, {2, 2, 0}, {4, 2, 0}, {6, 2, 0}},
      {{0, 3, 0}, {4, 2, 7}, {6, 2, 12}}
   };
   /** Each groove's chord part under one chord: {step, length, tone}, the tone 0 to 2 (3 is the root an octave up, -1 all three). */
   private static final int[][][] PART = {
      {{0, 3, -1}, {4, 2, -1}, {6, 2, -1}},
      {{0, 2, 0}, {2, 2, 1}, {4, 2, 2}, {6, 2, 3}},
      {{0, 8, -1}},
      {{2, 1, -1}, {6, 1, -1}}
   };
   private static final int BASS_C = 36;
   private static final int CHORD_C = 48;
   private static final int STEPS_PER_CHORD = Loop.STEPS / 4;

   private Groove() {
   }

   public static String name(int groove) {
      return NAMES[groove];
   }

   /** The chords' names, such as "C G Am F". */
   public static String chords(int groove) {
      StringBuilder names = new StringBuilder();
      for (int chord : CHORDS[groove]) {
         names.append(names.length() == 0 ? "" : " ").append(Chord.name(chord));
      }
      return names.toString();
   }

   /** The groove's layers: the bass, then the chords. */
   public static List<Loop.Layer> layers(int groove) {
      List<Loop.Note> bass = new ArrayList<>();
      List<Loop.Note> part = new ArrayList<>();
      for (int slot = 0; slot < CHORDS[groove].length; slot++) {
         int root = CHORDS[groove][slot];
         int[] intervals = Chord.intervals(root);
         int at = slot * STEPS_PER_CHORD;
         for (int[] note : BASS[groove]) {
            bass.add(new Loop.Note(at + note[0], note[1], BASS_C + root + note[2]));
         }
         for (int[] note : PART[groove]) {
            for (int tone = 0; tone < intervals.length; tone++) {
               if (note[2] < 0 || note[2] == tone) {
                  part.add(new Loop.Note(at + note[0], note[1], CHORD_C + root + intervals[tone]));
               }
            }
            if (note[2] == intervals.length) {
               part.add(new Loop.Note(at + note[0], note[1], CHORD_C + 12 + root));
            }
         }
      }
      List<Loop.Layer> layers = new ArrayList<>();
      layers.add(new Loop.Layer(PROGRAMS[groove][0], bass));
      layers.add(new Loop.Layer(PROGRAMS[groove][1], part));
      return layers;
   }

   /** Which groove the loop is (mutes aside), or -1 when it is empty or holds layers of its own. */
   public static int of(Loop loop) {
      for (int groove = 0; groove < COUNT; groove++) {
         List<Loop.Layer> band = layers(groove);
         if (loop.layers().size() == band.size() && same(loop.layers().get(0), band.get(0)) && same(loop.layers().get(1), band.get(1))) {
            return groove;
         }
      }
      return -1;
   }

   private static boolean same(Loop.Layer a, Loop.Layer b) {
      if (a.program != b.program || a.notes().size() != b.notes().size()) {
         return false;
      }
      for (int i = 0; i < a.notes().size(); i++) {
         Loop.Note x = a.notes().get(i);
         Loop.Note y = b.notes().get(i);
         if (x.step != y.step || x.length != y.length || x.midi != y.midi) {
            return false;
         }
      }
      return true;
   }
}
