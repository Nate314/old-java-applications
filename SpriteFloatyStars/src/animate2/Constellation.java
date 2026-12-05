package animate2;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Stroke;
import java.util.Arrays;

/**
 * Lines (C): every two stars closer than a reach are joined by a thin line, brighter the closer they are, so the sky
 * draws its own constellations as the stars move; the pointer joins the stars near it too, like threads in a hand.
 * Stars are sorted into a grid of reach-sized cells, so each one only looks at its neighbours.
 */
final class Constellation {
   /** At most this many lines a frame, so a crowded sky (a pull gathers a thousand stars) stays smooth. */
   static final int MAX_LINES = 2500;
   private static final int MAX_ALPHA = 150;
   private static final Color LINE = new Color(220, 232, 255);
   private static final Color THREAD = new Color(255, 230, 140);

   private Constellation() {
   }

   /** How near two stars must be to be joined: further apart in a bigger window, and never closer than two stars wide. */
   static double reach(int width, int height, int starSize) {
      return Math.max(2.5 * starSize, Math.min(width, height) / 8.0);
   }

   /** Draws the lines of {@code field}'s stars (and to the pointer when {@code pointerOn}), returning how many. */
   static int draw(Graphics2D g2, StarField field, boolean pointerOn, double pointerX, double pointerY) {
      int count = field.starCount;
      double reach = reach(field.fieldWidth(), field.fieldHeight(), field.starSize());
      int columns = (int)(field.fieldWidth() / reach) + 3; // a column either side for stars just off the field
      int rows = (int)(field.fieldHeight() / reach) + 3;
      int[] first = new int[columns * rows];
      int[] next = new int[count];
      int[] cell = new int[count];
      Arrays.fill(first, -1);
      for (int star = 0; star < count; star++) {
         int column = clamp((int)Math.floor(field.centerX(star) / reach) + 1, columns);
         int row = clamp((int)Math.floor(field.centerY(star) / reach) + 1, rows);
         cell[star] = row * columns + column;
         next[star] = first[cell[star]];
         first[cell[star]] = star;
      }
      Stroke stroke = g2.getStroke();
      g2.setStroke(new BasicStroke(1.2f));
      int lines = 0;
      for (int star = 0; star < count && lines < MAX_LINES; star++) {
         int column = cell[star] % columns;
         int row = cell[star] / columns;
         // This cell and the four after it (right, and the three below), so each pair is met once.
         for (int k = 0; k < 5 && lines < MAX_LINES; k++) {
            int c = column + (k == 0 ? 0 : k == 1 ? 1 : k - 3);
            int r = row + (k < 2 ? 0 : 1);
            if (c < 0 || c >= columns || r >= rows) {
               continue;
            }
            for (int other = first[r * columns + c]; other >= 0 && lines < MAX_LINES; other = next[other]) {
               if (k == 0 && other <= star) {
                  continue; // in its own cell a pair is met from both ends: keep it once
               }
               if (line(g2, field.centerX(star), field.centerY(star), field.centerX(other), field.centerY(other), reach, LINE)) {
                  lines++;
               }
            }
         }
      }
      if (pointerOn) {
         for (int star = 0; star < count && lines < MAX_LINES; star++) {
            if (line(g2, pointerX, pointerY, field.centerX(star), field.centerY(star), 1.5 * reach, THREAD)) {
               lines++;
            }
         }
      }
      g2.setStroke(stroke);
      return lines;
   }

   /** A line from (x1, y1) to (x2, y2) fading out toward {@code reach}; false (and nothing drawn) at or past it. */
   private static boolean line(Graphics2D g2, double x1, double y1, double x2, double y2, double reach, Color color) {
      double distance = Math.hypot(x2 - x1, y2 - y1);
      if (distance >= reach) {
         return false;
      }
      int alpha = (int)(MAX_ALPHA * (1.0 - distance / reach));
      g2.setColor(new Color(color.getRed(), color.getGreen(), color.getBlue(), alpha));
      g2.drawLine((int)x1, (int)y1, (int)x2, (int)y2);
      return true;
   }

   private static int clamp(int value, int size) {
      return Math.max(0, Math.min(size - 1, value));
   }
}
