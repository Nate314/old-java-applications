package animate2;

import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;

/** Self-check for Lines (C): which stars are joined, the pointer's threads, the cap and the key. Run with java -ea. */
public class ConstellationCheck {
   private static final int W = 800;
   private static final int H = 600;

   public static void main(String[] args) {
      double reach = Constellation.reach(W, H, 20);
      check(reach == 75.0, "reach is an eighth of the short side (" + reach + ")");
      check(Constellation.reach(200, 200, 20) == 50.0, "reach is at least two and a half stars");

      // Three in a row 50 px apart: the two neighbour pairs are joined, the ends (100 px) are not.
      StarField field = field(3);
      place(field, 0, 100, 100);
      place(field, 1, 150, 100);
      place(field, 2, 200, 100);
      check(lines(field, false) == 2, "a row of three makes two lines");
      // Pairs across every kind of cell border are met once each: a square of four 40 px apart makes its 4 sides and 2 diagonals.
      field = field(4);
      place(field, 0, 74, 74);
      place(field, 1, 114, 74);
      place(field, 2, 74, 114);
      place(field, 3, 114, 114);
      check(lines(field, false) == 6, "a square makes its sides and diagonals once each");
      // Far apart: none; the pointer near one star threads to it alone.
      field = field(2);
      place(field, 0, 100, 100);
      place(field, 1, 600, 500);
      check(lines(field, false) == 0, "far stars are not joined");
      check(lines(field, true) == 1, "the pointer threads to the star near it");
      // A star off the field still counts, and a crowd stops at the cap.
      place(field, 0, -30, 100);
      place(field, 1, -30, 140);
      check(lines(field, false) == 1, "stars just off the edge are joined");
      field = field(400);
      for (int star = 0; star < 400; star++) {
         place(field, star, 400 + star % 20, 300 + star / 20);
      }
      check(lines(field, false) == Constellation.MAX_LINES, "a crowd stops at the cap");

      // Brute force agrees on a random sky.
      field = field(300);
      for (int star = 0; star < 300; star++) {
         place(field, star, Math.random() * W, Math.random() * H);
      }
      int expected = 0;
      for (int a = 0; a < 300; a++) {
         for (int b = a + 1; b < 300; b++) {
            if (Math.hypot(field.centerX(a) - field.centerX(b), field.centerY(a) - field.centerY(b)) < reach) {
               expected++;
            }
         }
      }
      check(lines(field, false) == Math.min(expected, Constellation.MAX_LINES), "the grid finds every near pair (" + expected + ")");

      // C turns them on and off in any mode, and the painted field shows them.
      for (int mode = 0; mode < StarField.MODE_NAMES.length; mode++) {
         StarField sky = field(50);
         sky.setMode(mode);
         check(!sky.lines(), "mode " + mode + " starts without lines");
         sky.key(KeyEvent.VK_C);
         check(sky.lines(), "mode " + mode + " C turns lines on");
         sky.setSize(W, H);
         BufferedImage image = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
         Graphics2D g2 = image.createGraphics();
         sky.paint(g2);
         g2.dispose();
         sky.key(KeyEvent.VK_C);
         check(!sky.lines(), "mode " + mode + " C again turns them off");
      }
      System.out.println("ConstellationCheck: all checks passed");
   }

   private static StarField field(int stars) {
      return new StarField(0, new Dimension(W, H), stars, 20, false);
   }

   private static void place(StarField field, int star, double x, double y) {
      field.setStar(star, x, y, 0.0, 0.0);
   }

   private static int lines(StarField field, boolean pointer) {
      BufferedImage image = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
      Graphics2D g2 = image.createGraphics();
      int lines = Constellation.draw(g2, field, pointer, 120, 100);
      g2.dispose();
      return lines;
   }

   private static void check(boolean ok, String what) {
      if (!ok) {
         throw new AssertionError(what);
      }
   }
}
