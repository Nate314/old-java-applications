package screensaver;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.Date;

/**
 * The away note (A, or the Note chip on the wall): a sign over whatever saver is on, such as "Back soon", with when
 * its owner left and how long ago, so a screen left on says why. It drifts slowly so nothing stays burnt in one place.
 */
class Note {
   /** The notes in the order a press steps through them; 0 is no note. */
   static final String[] NOTES = {null, "Back soon", "In a meeting", "On a call", "Out to lunch", "Do not disturb"};
   /** How long the drift takes to cross the screen and back, across and down (different, so it never retraces a line). */
   static final double DRIFT_X_MILLIS = 47_000, DRIFT_Y_MILLIS = 31_000;

   /** The note after note, round to none. */
   static int next(int note) {
      return (note + 1) % NOTES.length;
   }

   /** Its label on the wall's chip. */
   static String chip(int note) {
      return note == 0 ? "Note: off" : "Note: " + NOTES[note];
   }

   /** The line under the note: "Away since 2:05, 12 min" (12-hour, like the dot clock), "just now" in the first minute. */
   static String since(Date left, Date now) {
      return "Away since " + DotClock.face(left).trim() + ", " + ago(now.getTime() - left.getTime());
   }

   /** How long millis is: "just now" under a minute, "12 min", "1 h 5 min"; never negative. */
   static String ago(long millis) {
      long minutes = Math.max(0, millis / 60_000);
      return minutes < 1 ? "just now" : minutes < 60 ? minutes + " min" : minutes / 60 + " h " + minutes % 60 + " min";
   }

   /** Where the card is on a width x height screen at time millis: it drifts, never leaving the screen. */
   static Rectangle card(int width, int height, int cardWidth, int cardHeight, double millis) {
      double fx = 0.5 - 0.5 * Math.cos(millis / DRIFT_X_MILLIS * 2 * Math.PI);
      double fy = 0.5 - 0.5 * Math.cos(millis / DRIFT_Y_MILLIS * 2 * Math.PI + 1);
      int x = (int)(Math.max(0, width - cardWidth) * (0.15 + 0.7 * fx));
      int y = (int)(Math.max(0, height - cardHeight) * (0.15 + 0.7 * fy));
      return new Rectangle(x, y, Math.min(width, cardWidth), Math.min(height, cardHeight));
   }

   /** Note number note on a dark glass card, large enough to read across a room, and when its owner left under it. */
   static Rectangle paint(Graphics2D g, int note, Date left, Date now, int width, int height, double millis) {
      String text = NOTES[note];
      String under = since(left, now);
      int size = Math.max(18, Math.min(width / 11, height / 7));
      Font big = new Font(Font.SANS_SERIF, Font.BOLD, size);
      Font small = new Font(Font.SANS_SERIF, Font.PLAIN, Math.max(11, size * 2 / 5));
      // Shrunk until the wider line fits the screen with room to drift.
      while (size > 14 && Math.max(width(g, big, text), width(g, small, under)) > width * 0.8) {
         size--;
         big = big.deriveFont((float)size);
         small = small.deriveFont((float)Math.max(11, size * 2 / 5));
      }
      int pad = size / 2;
      FontMetrics bm = g.getFontMetrics(big);
      FontMetrics sm = g.getFontMetrics(small);
      Rectangle r = card(width, height, Math.max(bm.stringWidth(text), sm.stringWidth(under)) + pad * 2,
         bm.getHeight() + sm.getHeight() + pad * 2, millis);
      g.setColor(new Color(0, 0, 0, 175));
      g.fillRoundRect(r.x, r.y, r.width, r.height, pad, pad);
      g.setStroke(new BasicStroke(Math.max(2f, size / 24f)));
      g.setColor(new Color(140, 255, 140, 150));
      g.drawRoundRect(r.x, r.y, r.width - 1, r.height - 1, pad, pad);
      g.setStroke(new BasicStroke(1));
      g.setFont(big);
      g.setColor(Gallery.GREEN);
      g.drawString(text, r.x + (r.width - bm.stringWidth(text)) / 2, r.y + pad + bm.getAscent());
      g.setFont(small);
      g.setColor(new Color(200, 215, 200));
      g.drawString(under, r.x + (r.width - sm.stringWidth(under)) / 2, r.y + pad + bm.getHeight() + sm.getAscent());
      return r;
   }

   private static int width(Graphics2D g, Font font, String text) {
      return g.getFontMetrics(font).stringWidth(text);
   }
}
