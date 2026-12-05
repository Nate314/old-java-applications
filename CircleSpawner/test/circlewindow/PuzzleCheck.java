package circlewindow;

import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;

/** Checks the puzzle: which pieces fall out, and that each snaps back only into its own place and only near it. */
public final class PuzzleCheck {
   public static void main(String[] args) {
      List<Rectangle> heart = strips(20);
      Puzzle puzzle = new Puzzle(heart, new Random(7));
      List<Integer> pieces = puzzle.pieces();
      assert pieces.size() == Puzzle.PIECES && puzzle.total() == Puzzle.PIECES && puzzle.left() == Puzzle.PIECES
         : "a 20-window shape loses " + pieces.size();
      assert new HashSet<>(pieces).size() == pieces.size() : "a piece fell out twice";
      int out = pieces.get(0);
      int in = -1;
      for (int i = 0; i < heart.size() && in < 0; i++) {
         in = pieces.contains(i) ? -1 : i;
      }
      assert !puzzle.loose(in) && puzzle.drop(in, heart.get(in).x, heart.get(in).y) == null
         : "a window that never fell out cannot be dropped in";
      Rectangle home = heart.get(out);
      assert puzzle.drop(out, home.x + Puzzle.SNAP + 1, home.y) == null && puzzle.loose(out)
         : "dropped too far away, a piece stays out";
      Rectangle place = puzzle.drop(out, home.x - Puzzle.SNAP, home.y + Puzzle.SNAP);
      assert home.equals(place) && !puzzle.loose(out) && puzzle.left() == Puzzle.PIECES - 1
         : "dropped near its place, a piece snaps into it";
      assert puzzle.drop(out, home.x, home.y) == null && puzzle.left() == Puzzle.PIECES - 1
         : "a piece in place does not count twice";
      for (int i : puzzle.pieces()) {
         Rectangle r = heart.get(i);
         assert puzzle.drop(i, r.x, r.y) != null;
      }
      assert puzzle.left() == 0 && puzzle.pieces().isEmpty() : "every piece put back solves it";

      Puzzle small = new Puzzle(strips(5), new Random(1));
      assert small.pieces().size() == 5 && small.total() == 5 : "a shape of 5 windows loses all 5";
      System.out.println("PuzzleCheck passed");
   }

   private static List<Rectangle> strips(int n) {
      List<Rectangle> strips = new ArrayList<>();
      for (int i = 0; i < n; i++) {
         strips.add(new Rectangle(100 + 10 * i, 200 + i, 10, 40 + i));
      }
      return strips;
   }
}
