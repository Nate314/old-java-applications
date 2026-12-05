package ultimateticktacktoe;

/**
 * Who plays O: the computer at one of two strengths, a second person at the same screen, a friend elsewhere, one move per
 * link, or the computer defending a Win in two puzzle.
 */
public enum Mode {
   EASY("Computer: Easy", "Easy", "Easy"),
   HARD("Computer: Hard", "Hard", "Hard"),
   TWO_PLAYERS("Two players", "2 players", "2P"),
   FRIEND("Friend by link", "By link", "Link"),
   PUZZLE("Win in two", "Puzzle", "Puzzle");

   public final String label;
   /** The button's label when the full ones do not fit across the board (a narrow screen). */
   public final String shortLabel;
   /** Shorter still, so the Sound button keeps its place on an upright phone. */
   public final String tinyLabel;

   Mode(String label, String shortLabel, String tinyLabel) {
      this.label = label;
      this.shortLabel = shortLabel;
      this.tinyLabel = tinyLabel;
   }

   /** A computer level, with a record kept. */
   public boolean vsComputer() {
      return this == EASY || this == HARD;
   }

   /** The computer answers the moves made at this screen: a level, or a puzzle (where you are always X). */
   public boolean againstComputer() {
      return this.vsComputer() || this == PUZZLE;
   }
}
