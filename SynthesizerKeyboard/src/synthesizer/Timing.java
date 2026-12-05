package synthesizer;

/**
 * An In time run: the song goes by at tempo and does not wait, and each press is judged by when it lands. A press
 * takes the nearest note on its key not yet played, if that note is within CLOSE_MILLIS of it: within ON_TIME_MILLIS
 * it is on time, else close (early or late). Any other press is wrong. A note never played is missed. Stars: three
 * for nine tenths of the points, two for six tenths, one for any note played, where a note on time is worth two
 * points, a close one one, and each wrong press costs a note's two points of room.
 */
public final class Timing {
   public static final int ON_TIME_MILLIS = 110;
   public static final int CLOSE_MILLIS = 250;
   /** What a note was given: not played (yet), close, or on time. */
   public static final int MISSED = 0;
   public static final int CLOSE = 1;
   public static final int ON_TIME = 2;
   private final Song song;
   private final int beatMillis;
   private final int[] grades;
   private int wrong;

   public Timing(Song song, int beatMillis) {
      this.song = song;
      this.beatMillis = beatMillis;
      this.grades = new int[song.length()];
   }

   public Song song() {
      return this.song;
   }

   /** When note {@code note} lands, in milliseconds from the first note; the song's end for {@code length()}. */
   public long at(int note) {
      return Math.round(this.song.start(note) * this.beatMillis);
   }

   /**
    * Judges a press of key {@code key} at {@code millis} from the first note: the note it played (its grade is now
    * CLOSE or ON_TIME), or -1 for a wrong press.
    */
   public int press(int key, long millis) {
      int best = -1;
      for (int note = 0; note < this.grades.length; note++) {
         long off = Math.abs(millis - this.at(note));
         if (this.grades[note] == MISSED && this.song.key(note) == key && off <= CLOSE_MILLIS
            && (best < 0 || off < Math.abs(millis - this.at(best)))) {
            best = note;
         }
      }
      if (best < 0) {
         this.wrong++;
         return -1;
      }
      this.grades[best] = Math.abs(millis - this.at(best)) <= ON_TIME_MILLIS ? ON_TIME : CLOSE;
      return best;
   }

   public int grade(int note) {
      return this.grades[note];
   }

   /** How many notes got grade {@code grade}. */
   public int count(int grade) {
      int count = 0;
      for (int each : this.grades) {
         count += each == grade ? 1 : 0;
      }
      return count;
   }

   public int wrong() {
      return this.wrong;
   }

   public int stars() {
      int points = 2 * this.count(ON_TIME) + this.count(CLOSE);
      int room = 2 * (this.grades.length + this.wrong);
      if (points == 0) {
         return 0;
      }
      return points * 10 >= room * 9 ? 3 : points * 10 >= room * 6 ? 2 : 1;
   }
}
