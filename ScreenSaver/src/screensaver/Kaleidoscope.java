package screensaver;

import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Polygon;
import java.awt.image.BufferedImage;

/**
 * Mirror (K, or its button on the wall): any saver seen through a kaleidoscope. One slice of the picture, a 30 degree
 * wedge from the middle toward the far side of the longer edge, is drawn twelve times round the middle, every other
 * one flipped, so each slice meets its neighbors in a mirror line and the whole has six-fold symmetry.
 */
final class Kaleidoscope {
   static final int PIECES = 12;
   private static final double STEP = 2 * Math.PI / PIECES;

   private Kaleidoscope() {
   }

   /** The direction of the slice that is copied: along the longer edge, where the picture reaches furthest. */
   private static double axis(int w, int h) {
      return w >= h ? 0 : Math.PI / 2;
   }

   /** How much the slice is enlarged so its copies reach the corners: half the diagonal over half the longer edge. */
   static double zoom(int w, int h) {
      return Math.hypot(w, h) / Math.max(w, h);
   }

   /** Draws src (w x h) onto g's 0..w x 0..h as twelve mirrored copies of its slice. */
   static void paint(Graphics2D g, BufferedImage src, int w, int h) {
      double cx = w / 2.0;
      double cy = h / 2.0;
      double a0 = axis(w, h);
      double zoom = zoom(w, h);
      double reach = Math.hypot(w, h);
      for (int k = 0; k < PIECES; k++) {
         double mid = a0 + k * STEP;
         // A little wider than its share, so antialiased edges of neighbors overlap rather than leave a seam.
         double half = STEP / 2 + 0.01;
         Polygon wedge = new Polygon();
         wedge.addPoint((int)Math.round(cx), (int)Math.round(cy));
         for (int i = 0; i <= 4; i++) {
            double a = mid - half + 2 * half * i / 4;
            wedge.addPoint((int)Math.round(cx + reach * Math.cos(a)), (int)Math.round(cy + reach * Math.sin(a)));
         }
         Graphics2D piece = (Graphics2D)g.create();
         piece.clip(wedge);
         piece.translate(cx, cy);
         piece.rotate(mid);
         if (k % 2 == 1) {
            piece.scale(1, -1);
         }
         piece.rotate(-a0);
         piece.scale(zoom, zoom);
         piece.translate(-cx, -cy);
         piece.drawImage(src, 0, 0, null);
         piece.dispose();
      }
   }

   /** Where on the picture (w x h) a point on the mirrored screen comes from: the inverse of paint, for play (T). */
   static Point source(int x, int y, int w, int h) {
      double cx = w / 2.0;
      double cy = h / 2.0;
      double a0 = axis(w, h);
      double dx = x - cx;
      double dy = y - cy;
      double angle = Math.atan2(dy, dx) - a0;
      int k = (int)Math.floor((angle + STEP / 2) / STEP);
      double within = angle - k * STEP;
      if (Math.floorMod(k, 2) == 1) {
         within = -within;
      }
      double r = Math.hypot(dx, dy) / zoom(w, h);
      return new Point((int)Math.round(cx + r * Math.cos(a0 + within)), (int)Math.round(cy + r * Math.sin(a0 + within)));
   }
}
