package synthesizer;

/**
 * A tune that fits the one-octave keyboard: each note is a key index from 0 (C) to 12 (the high C) and a length in
 * beats. Songs are written as space-separated notes such as {@code E D C D E E E2}: a note name (C, C#, D, D#, E, F,
 * F#, G, G#, A, A#, B, or C' for the high C) and an optional length, none for one beat, / for half a beat, . for
 * one and a half, or a number of beats.
 */
public final class Song {
   private static final String[] NOTE_NAMES = {"C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B", "C'"};

   /**
    * Easiest first. All five are traditional tunes or, for Ode to Joy, Beethoven's. Each has its words, a syllable per
    * note: a syllable ending in - runs on into the next one, and / starts a new line. Ode to Joy has Schiller's German,
    * the words Beethoven set.
    */
   public static final Song[] ALL = {
      new Song("MARY", "Mary Had a Little Lamb", "Mary's Lamb",
         "E D C D E E E2 D D D2 E G G2 E D C D E E E E D D E D C4",
         "Ma- ry had a lit- tle lamb, lit- tle lamb, lit- tle lamb, / Ma- ry had a lit- tle lamb, its fleece was white as snow."),
      new Song("TWINKLE", "Twinkle Twinkle Little Star", "Twinkle",
         "C C G G A A G2 F F E E D D C2 G G F F E E D2 G G F F E E D2 C C G G A A G2 F F E E D D C2",
         "Twin- kle, twin- kle, lit- tle star, / how I won- der what you are! / Up a- bove the world so high, / "
            + "like a dia- mond in the sky. / Twin- kle, twin- kle, lit- tle star, / how I won- der what you are!"),
      new Song("ODE", "Ode to Joy", "Ode to Joy",
         "E E F G G F E D C C D E E. D/ D2 E E F G G F E D C C D E D. C/ C2",
         "Freu- de, sch\u00f6- ner G\u00f6t- ter- fun- ken, Toch- ter aus E- ly- si- um! / "
            + "Wir be- tre- ten feu- er- trun- ken, Himm- li- sche, dein Hei- lig- tum!"),
      new Song("ROW", "Row, Row, Row Your Boat", "Row Your Boat",
         "C. C. C D/ E. E D/ E F/ G3 C'/ C'/ C'/ G/ G/ G/ E/ E/ E/ C/ C/ C/ G F/ E D/ C3",
         "Row, row, row your boat gent- ly down the stream. / Mer- ri- ly, mer- ri- ly, mer- ri- ly, mer- ri- ly, / life is but a dream."),
      new Song("JINGLE", "Jingle Bells", "Jingle Bells",
         "E E E2 E E E2 E G C. D/ E4 F F F. F/ F E E E/ E/ E D D E D2 G2",
         "Jin- gle bells, jin- gle bells, jin- gle all the way! / Oh, what fun it is to ride in a one horse o- pen sleigh, hey!")
   };

   private final String id;
   private final String title;
   private final String shortTitle;
   private final int[] keys;
   private final double[] beats;
   /** Each note's syllable as shown (with the space after it when a word ends there), or null when there are no words. */
   private String[] words;
   /** Whether a line of the words starts at each note. */
   private boolean[] lineStarts;

   Song(String id, String title, String shortTitle, String notes) {
      this(id, title, shortTitle, notes, null);
   }

   Song(String id, String title, String shortTitle, String notes, String lyrics) {
      this.id = id;
      this.title = title;
      this.shortTitle = shortTitle;
      String[] tokens = notes.trim().split("\\s+");
      this.keys = new int[tokens.length];
      this.beats = new double[tokens.length];
      for (int i = 0; i < tokens.length; i++) {
         this.parse(i, tokens[i]);
      }
      if (lyrics != null) {
         this.parseWords(lyrics);
      }
   }

   private void parseWords(String lyrics) {
      this.words = new String[this.keys.length];
      this.lineStarts = new boolean[this.keys.length];
      this.lineStarts[0] = true;
      int note = 0;
      for (String token : lyrics.trim().split("\\s+")) {
         if (token.equals("/")) {
            this.lineStarts[Math.min(note, this.keys.length - 1)] = true;
         } else if (note < this.keys.length) {
            this.words[note] = token.endsWith("-") ? token.substring(0, token.length() - 1) : token + " ";
         }
         note += token.equals("/") ? 0 : 1;
      }
      if (note != this.keys.length) {
         throw new IllegalArgumentException(this.id + " has " + note + " syllables for " + this.keys.length + " notes");
      }
   }

   /** A recorded tune (see Tune): no id, since its results are not kept. */
   Song(String title, int[] keys, double[] beats) {
      this.id = null;
      this.title = title;
      this.shortTitle = title;
      this.keys = keys;
      this.beats = beats;
   }

   private void parse(int i, String token) {
      int nameLength = token.length() > 1 && (token.charAt(1) == '#' || token.charAt(1) == '\'') ? 2 : 1;
      String name = token.substring(0, nameLength);
      String length = token.substring(nameLength);
      this.keys[i] = -1;
      for (int key = 0; key < NOTE_NAMES.length; key++) {
         if (NOTE_NAMES[key].equals(name)) {
            this.keys[i] = key;
         }
      }
      if (this.keys[i] < 0) {
         throw new IllegalArgumentException("Unknown note " + token + " in " + this.id);
      }
      this.beats[i] = length.isEmpty() ? 1 : length.equals("/") ? 0.5 : length.equals(".") ? 1.5 : Integer.parseInt(length);
   }

   /** The note name of key index {@code key} (0 to 12), e.g. "F#"; the high C is plain "C". */
   public static String noteName(int key) {
      return key == 12 ? "C" : NOTE_NAMES[key];
   }

   /** The name used in the saved records; null for a recorded tune. */
   public String id() {
      return this.id;
   }

   public String title() {
      return this.title;
   }

   public String shortTitle() {
      return this.shortTitle;
   }

   public int length() {
      return this.keys.length;
   }

   public int key(int note) {
      return this.keys[note];
   }

   public double beats(int note) {
      return this.beats[note];
   }

   /** The beat note {@code note} starts on, counted from 0 at the first note; the song's whole length for {@code length()}. */
   public double start(int note) {
      double beat = 0;
      for (int before = 0; before < note; before++) {
         beat += this.beats[before];
      }
      return beat;
   }

   /** Whether the song has words (a recorded tune has none). */
   public boolean hasWords() {
      return this.words != null;
   }

   /** Note {@code note}'s syllable as shown, such as "Ma" or "ry " (a word ends with its space). */
   public String word(int note) {
      return this.words[note];
   }

   /** The first note of the line of words note {@code note} is in. */
   public int lineStart(int note) {
      while (note > 0 && !this.lineStarts[note]) {
         note--;
      }
      return note;
   }

   /** The note after the last one of the line of words note {@code note} is in. */
   public int lineEnd(int note) {
      note++;
      while (note < this.keys.length && !this.lineStarts[note]) {
         note++;
      }
      return note;
   }
}
