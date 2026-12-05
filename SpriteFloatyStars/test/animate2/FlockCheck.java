package animate2;

import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;

/** Self-check for Flock (Mode 5), the murmuration: flocking, keeping apart, swerving from the pointer and the hawk. Run with java -ea. */
public class FlockCheck {
   private static final int W = 800;
   private static final int H = 600;

   public static void main(String[] args) {
      // Birds start every way; within a few seconds each one heads the way the birds round it do.
      StarField field = field(400);
      Flock flock = field.flock();
      double before = order(field);
      run(field, 8.0);
      double after = order(field);
      check(before < 0.5 && after > 0.85, "the birds turn with their neighbours (" + before + " -> " + after + ")");
      // They close in on each other, but keep apart.
      check(neighbours(field, flock.sight()) > 4.0, "the birds gather into flocks (" + neighbours(field, flock.sight()) + ")");
      check(neighbours(field, flock.spacing() * 0.3) < 0.5, "and keep out of each other's way (" + neighbours(field, flock.spacing() * 0.3) + ")");
      // Every bird keeps near its cruising speed, and the flock stays on the field.
      for (int star = 0; star < field.starCount; star++) {
         double speed = Math.hypot(flock.headingX(star), flock.headingY(star));
         check(speed > flock.cruise() * 0.25 && speed <= flock.cruise() * 2.0 + 1e-9, "bird " + star + " cruises (" + speed + ")");
         check(field.centerX(star) > -40 && field.centerX(star) < W + 40 && field.centerY(star) > -40 && field.centerY(star) < H + 40, "bird " + star + " stays on the field");
      }

      // A lone bird flying at a moving pointer turns away from it; a pointer left still is a perch it flies past.
      field = field(1);
      double cruise = field.flock().cruise();
      field.setStar(0, 400, 300, -cruise, 0.0); // heading right, at the pointer 40 px ahead
      for (int i = 0; i < 40; i++) {
         field.pointer(440, 300 + (i % 2), true);
         field.advance(0.015, W, H);
      }
      check(field.flock().headingX(0) < 0.0 && field.centerX(0) < 440, "a bird turns back from a moving pointer (" + field.centerX(0) + ", heading " + field.flock().headingX(0) + ")");
      check(!field.flock().hawk(), "no hawk until asked");
      run(field, 3.0);
      check(!field.pointerMoving(1.5), "a pointer left still stops scaring");
      field.setStar(0, 400, 300, -cruise, 0.0);
      run(field, 0.3);
      check(field.flock().headingX(0) > 0.0 && field.centerX(0) > 420, "and the bird flies on at it (" + field.centerX(0) + ")");

      // K sends a hawk; the birds keep clear of it, and K again, or another sky, calls it off.
      field = field(600);
      field.key(KeyEvent.VK_K);
      check(field.flock().hawk(), "K sends a hawk");
      paint(field);
      double nearHawk = 0;
      double reach = field.flock().fearRadius() * 0.5;
      double even = field.starCount * Math.PI * reach * reach / (W * H); // birds that near any spot, were they spread evenly
      for (int i = 0; i < 1000; i++) {
         field.advance(0.015, W, H);
         Flock f = field.flock();
         check(f.hawkX() >= 0 && f.hawkX() <= W && f.hawkY() >= 0 && f.hawkY() <= H, "the hawk stays on the field");
         if (i >= 300) {
            nearHawk += within(field, f.hawkX(), f.hawkY(), reach);
         }
      }
      check(nearHawk / 700 < even * 0.5, "the birds keep clear of the hawk (" + nearHawk / 700 + " near it, " + even + " spread evenly)");
      field.key(KeyEvent.VK_K);
      check(!field.flock().hawk(), "K again calls the hawk off");
      field.key(KeyEvent.VK_K);
      field.key(KeyEvent.VK_1);
      check(!field.flock().hawk(), "another sky sends the hawk away");
      field.key(KeyEvent.VK_K);
      check(!field.flock().hawk(), "K sends no hawk outside Flock");
      field.key(KeyEvent.VK_5);
      check(!field.flock().hawk(), "and Flock comes back without one");

      System.out.println("FlockCheck: all checks passed");
   }

   private static StarField field(int stars) {
      return new StarField(StarField.FLOCK, new Dimension(W, H), stars, 20, false);
   }

   /** How alike each bird's heading is to its neighbours' on average, 0 (every way) to 1 (all one way). */
   private static double order(StarField field) {
      Flock flock = field.flock();
      double sum = 0;
      int counted = 0;
      for (int star = 0; star < field.starCount; star++) {
         double hx = 0;
         double hy = 0;
         for (int other = 0; other < field.starCount; other++) {
            if (other != star && Math.hypot(field.centerX(other) - field.centerX(star), field.centerY(other) - field.centerY(star)) < flock.sight()) {
               double speed = Math.hypot(flock.headingX(other), flock.headingY(other));
               hx += flock.headingX(other) / speed;
               hy += flock.headingY(other) / speed;
            }
         }
         double length = Math.hypot(hx, hy);
         if (length > 0) {
            double speed = Math.hypot(flock.headingX(star), flock.headingY(star));
            sum += (hx * flock.headingX(star) + hy * flock.headingY(star)) / length / speed;
            counted++;
         }
      }
      return counted == 0 ? 0 : sum / counted;
   }

   /** Birds within {@code reach} of a bird, on average. */
   private static double neighbours(StarField field, double reach) {
      double sum = 0;
      for (int star = 0; star < field.starCount; star++) {
         sum += within(field, field.centerX(star), field.centerY(star), reach) - 1;
      }
      return sum / field.starCount;
   }

   private static int within(StarField field, double x, double y, double reach) {
      int count = 0;
      for (int star = 0; star < field.starCount; star++) {
         if (Math.hypot(field.centerX(star) - x, field.centerY(star) - y) < reach) {
            count++;
         }
      }
      return count;
   }

   private static void run(StarField field, double seconds) {
      for (double t = 0; t < seconds; t += 0.015) {
         field.advance(0.015, W, H);
      }
   }

   private static void paint(StarField field) {
      field.setSize(W, H);
      BufferedImage image = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
      Graphics2D g = image.createGraphics();
      field.paint(g);
      g.dispose();
   }

   private static void check(boolean ok, String what) {
      if (!ok) {
         throw new AssertionError(what);
      }
   }
}
