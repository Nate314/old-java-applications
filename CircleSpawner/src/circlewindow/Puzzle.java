package circlewindow;

import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * The shape as a puzzle: a few of its windows fall out to the floor, and each snaps back into its own place when
 * it is dropped near it. The rest of the shape stays where it is, so the gaps show where the pieces go.
 */
final class Puzzle {
   /** At most this many windows fall out: a heart loses 12 of its 20, a big circle 12 of its slices. */
   static final int PIECES = 12;
   /** How near (in pixels, either way) a piece's corner must be dropped to its place to snap into it. */
   static final int SNAP = 24;

   /** Each window's place in the shape while it is out, or null once it is in place (or never fell). */
   private final Rectangle[] home;
   private int left;
   private final long start = System.currentTimeMillis();

   Puzzle(List<Rectangle> bounds, Random random) {
      this.home = new Rectangle[bounds.size()];
      List<Integer> order = new ArrayList<>();
      for (int i = 0; i < bounds.size(); i++) {
         order.add(i);
      }
      Collections.shuffle(order, random);
      this.left = Math.min(PIECES, order.size());
      for (int i = 0; i < this.left; i++) {
         int index = order.get(i);
         this.home[index] = new Rectangle(bounds.get(index));
      }
   }

   /** The pieces that fall out, in window order. */
   List<Integer> pieces() {
      List<Integer> pieces = new ArrayList<>();
      for (int i = 0; i < this.home.length; i++) {
         if (this.home[i] != null) {
            pieces.add(i);
         }
      }
      return pieces;
   }

   boolean loose(int index) {
      return index >= 0 && index < this.home.length && this.home[index] != null;
   }

   Rectangle home(int index) {
      return this.home[index];
   }

   /** A piece let go with its corner at (x, y): its place when that is near enough (it is then in place), else null. */
   Rectangle drop(int index, int x, int y) {
      Rectangle place = this.home[index];
      if (place == null || Math.abs(x - place.x) > SNAP || Math.abs(y - place.y) > SNAP) {
         return null;
      }
      this.home[index] = null;
      this.left--;
      return place;
   }

   int total() {
      return Math.min(PIECES, this.home.length);
   }

   int left() {
      return this.left;
   }

   /** Whole seconds since the pieces fell. */
   long seconds() {
      return (System.currentTimeMillis() - this.start) / 1000;
   }
}
