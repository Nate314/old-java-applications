package synthesizer;

import java.util.ArrayList;
import java.util.List;

/**
 * By ear: a song taught in short phrases with the notes hidden. The keyboard plays a phrase and you play it back from
 * memory; the right notes move on, a wrong one sends you back to the phrase's start to hear it again. A phrase is a
 * line of the words, or half of one longer than MAX_PHRASE notes (cut where a word ends), or for a recorded tune a
 * run of up to MAX_PHRASE notes. Stars: three when every phrase was played back with no wrong note, two for half of
 * them, one otherwise.
 */
public final class Echo {
   public static final int MAX_PHRASE = 8;
   /** What a press did: a wrong note (back to the phrase's start), a right one, or the phrase's last. */
   public static final int WRONG = 0;
   public static final int RIGHT = 1;
   public static final int PHRASE_DONE = 2;
   private final Song song;
   /** The first note of each phrase, then the song's length. */
   private final int[] starts;
   private int phrase;
   private int position;
   private boolean slipped;
   private int clean;
   private int wrong;

   public Echo(Song song) {
      this.song = song;
      this.starts = starts(song);
   }

   /** The first note of each phrase of {@code song}, then its length. */
   static int[] starts(Song song) {
      List<Integer> starts = new ArrayList<>();
      for (int note = 0; note < song.length();) {
         int end = song.hasWords() ? song.lineEnd(note) : song.length();
         int length = end - note;
         int parts = (length + MAX_PHRASE - 1) / MAX_PHRASE;
         starts.add(note);
         for (int part = 1; part < parts; part++) {
            starts.add(cut(song, note, end, note + length * part / parts));
         }
         note = end;
      }
      starts.add(song.length());
      int[] array = new int[starts.size()];
      for (int at = 0; at < array.length; at++) {
         array[at] = starts.get(at);
      }
      return array;
   }

   /**
    * Where to cut a line near {@code target}: after a comma or other mark within two notes of it, else at the
    * nearest word's start (strictly inside the line); {@code target} for a song without words.
    */
   private static int cut(Song song, int lineStart, int lineEnd, int target) {
      for (int pass = 0; pass < 2 && song.hasWords(); pass++) {
         for (int away = 0; away <= (pass == 0 ? 2 : lineEnd - lineStart); away++) {
            for (int at : new int[]{target + away, target - away}) {
               String word = at > lineStart && at < lineEnd ? song.word(at - 1) : "";
               if (word.endsWith(" ") && (pass == 1 || ",.;!?".indexOf(word.charAt(Math.max(0, word.length() - 2))) >= 0)) {
                  return at;
               }
            }
         }
      }
      return target;
   }

   public Song song() {
      return this.song;
   }

   public int phrases() {
      return this.starts.length - 1;
   }

   /** The phrase being learnt (0 first), or phrases() once finished. */
   public int phrase() {
      return this.phrase;
   }

   public int phraseStart() {
      return this.starts[Math.min(this.phrase, this.phrases())];
   }

   public int phraseEnd() {
      return this.starts[Math.min(this.phrase + 1, this.phrases())];
   }

   /** The note to play next (in the whole song). */
   public int position() {
      return this.position;
   }

   public boolean finished() {
      return this.phrase >= this.phrases();
   }

   /** The phrase being learnt as a tune of its own, to be played to you. */
   public Song phraseSong() {
      int from = this.phraseStart();
      int[] keys = new int[this.phraseEnd() - from];
      double[] beats = new double[keys.length];
      for (int note = 0; note < keys.length; note++) {
         keys[note] = this.song.key(from + note);
         beats[note] = this.song.beats(from + note);
      }
      return new Song(this.song.title(), keys, beats);
   }

   /** Counts a press of key {@code key}: WRONG, RIGHT or PHRASE_DONE (ignored, WRONG, once finished). */
   public int press(int key) {
      if (this.finished()) {
         return WRONG;
      }
      if (key != this.song.key(this.position)) {
         this.wrong++;
         this.slipped = true;
         this.position = this.phraseStart();
         return WRONG;
      }
      this.position++;
      if (this.position < this.phraseEnd()) {
         return RIGHT;
      }
      this.clean += this.slipped ? 0 : 1;
      this.slipped = false;
      this.phrase++;
      return PHRASE_DONE;
   }

   /** How many phrases were played back with no wrong note. */
   public int clean() {
      return this.clean;
   }

   public int wrong() {
      return this.wrong;
   }

   public int stars() {
      return this.clean == this.phrases() ? 3 : this.clean * 2 >= this.phrases() ? 2 : 1;
   }
}
