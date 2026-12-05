package synthesizer;

/**
 * Duet: in free play the keyboard answers each phrase you play, the way two players trade lines. The answer keeps
 * your rhythm, starts on the note you ended on, moves the other way (each step your tune went up, it goes down) and
 * comes home on the note you started on, so a question gets a reply. It stays on the keys (folded into the octave)
 * and on the white keys, unless your phrase used that black key.
 */
final class Duet {
   /** The answer covers at most this many of the phrase's last notes. */
   static final int MAX_NOTES = 8;

   private Duet() {
   }

   /** The answer to {@code phrase}, or null for a phrase under two notes. */
   static Song answer(Song phrase) {
      if (phrase == null || phrase.length() < 2) {
         return null;
      }
      int from = Math.max(0, phrase.length() - MAX_NOTES);
      int count = phrase.length() - from;
      boolean[] used = new boolean[12];
      for (int note = from; note < phrase.length(); note++) {
         used[phrase.key(note) % 12] = true;
      }
      int first = phrase.key(from);
      int last = phrase.key(phrase.length() - 1);
      int[] keys = new int[count];
      double[] beats = new double[count];
      for (int note = 0; note < count; note++) {
         int key = note == count - 1 ? first : last - (phrase.key(from + note) - first);
         keys[note] = onScale(fold(key), used);
         beats[note] = phrase.beats(from + note);
      }
      return new Song("Duet", keys, beats);
   }

   /** {@code key} moved by octaves onto the keyboard (0 to 12). */
   private static int fold(int key) {
      while (key < 0) {
         key += 12;
      }
      while (key >= PianoPanel.KEYS) {
         key -= 12;
      }
      return key;
   }

   /** The nearest key to {@code key} that is white or a note the phrase used (a black key has a white one beside it). */
   private static int onScale(int key, boolean[] used) {
      for (int step : new int[]{0, 1, -1, 2, -2}) {
         int near = key + step;
         if (near >= 0 && near < PianoPanel.KEYS && (used[near % 12] || !PianoPanel.isBlack(near))) {
            return near;
         }
      }
      return key;
   }
}
