package audiobibledownloader;

import java.util.ArrayList;
import java.util.List;

/**
 * Writing in the margins, as in a journaling Bible: each pen stroke belongs to the word nearest where it began (a verse
 * and the word's place in it), and its points are kept in hundredths of a line, down from the top of that word's line
 * and across from the page's left text edge, so the note follows its verse's line to another page, window or text
 * size, and a note in the margin stays in the margin.
 */
public final class Ink {
   /** The pens: brown-black ink, red ink and a broad yellow marker. */
   public static final String[] PENS = {"Ink", "Red", "Marker"};
   /** Points kept per stroke at most; a longer scribble keeps its start. */
   static final int MAX_POINTS = 600;

   private Ink() {
   }

   /** One stroke of a pen. */
   public static final class Stroke {
      public final int book;
      public final int chapter;
      public final int verse;
      /** The anchor word's place among the verse's words and verse number, from 0. */
      public final int word;
      public final int pen;
      /** x, y, x, y ... from the anchor (the page's text edge, the word's line top), in hundredths of a line height. */
      final int[] points;

      Stroke(int book, int chapter, int verse, int word, int pen, int[] points) {
         this.book = book;
         this.chapter = chapter;
         this.verse = verse;
         this.word = word;
         this.pen = pen;
         this.points = points;
      }

      /** A stroke drawn at panel points xy (x, y pairs), anchored at (ax, atop): its word's page's text edge and line top. */
      public static Stroke drawn(int book, int chapter, int verse, int word, int pen, int ax, int atop, int lh, int[] xy) {
         int[] points = new int[Math.min(xy.length, MAX_POINTS * 2) & ~1];
         for (int i = 0; i < points.length; i += 2) {
            points[i] = Math.round((xy[i] - ax) * 100f / lh);
            points[i + 1] = Math.round((xy[i + 1] - atop) * 100f / lh);
         }
         return new Stroke(book, chapter, verse, word, pen, points);
      }

      /** The stroke's panel points (x, y pairs) for its anchor at (ax, atop) and a line height. */
      public int[] at(int ax, int atop, int lh) {
         int[] xy = new int[this.points.length];
         for (int i = 0; i < xy.length; i += 2) {
            xy[i] = ax + Math.round(this.points[i] * lh / 100f);
            xy[i + 1] = atop + Math.round(this.points[i + 1] * lh / 100f);
         }
         return xy;
      }

      /** The key of its line in the remembered file, after "ink.": "LUK.1.46". */
      public String ref() {
         return Shelf.verseRef(this.book, this.chapter, this.verse);
      }

      /** "3,1:12 -40 15 -38": the word, the pen, then the points. */
      public String line() {
         StringBuilder out = new StringBuilder().append(this.word).append(',').append(this.pen).append(':');
         for (int i = 0; i < this.points.length; i++) {
            out.append(i == 0 ? "" : " ").append(this.points[i]);
         }
         return out.toString();
      }

      /** Reads a remembered stroke; throws on a damaged one (a verse of no book, a pen that is none, no points). */
      public static Stroke parse(String ref, String value) {
         String[] p = ref.trim().split("\\.");
         int book = Books.find(p[0]);
         int chapter = Integer.parseInt(p[1]);
         int verse = Integer.parseInt(p[2]);
         int colon = value.indexOf(':');
         String[] head = value.substring(0, colon).split(",");
         int word = Integer.parseInt(head[0].trim());
         int pen = Integer.parseInt(head[1].trim());
         String[] numbers = value.substring(colon + 1).trim().split(" +");
         if (p.length != 3 || book < 0 || chapter < 1 || chapter > Books.CHAPTERS[book] || verse < 1 || word < 0
               || pen < 0 || pen >= PENS.length || numbers.length < 4 || numbers.length % 2 != 0 || numbers.length > MAX_POINTS * 2) {
            throw new IllegalArgumentException("not a stroke: " + ref + "=" + value);
         }
         int[] points = new int[numbers.length];
         for (int i = 0; i < points.length; i++) {
            points[i] = Integer.parseInt(numbers[i]);
         }
         return new Stroke(book, chapter, verse, word, pen, points);
      }
   }

   /** The strokes of one chapter, in the order they were drawn. */
   public static List<Stroke> of(List<Stroke> all, int book, int chapter) {
      List<Stroke> out = new ArrayList<>();
      for (Stroke s : all) {
         if (s.book == book && s.chapter == chapter) {
            out.add(s);
         }
      }
      return out;
   }

   /** The anchor nearest (x, y) among {verse, word, x, top} anchors, measured to each word's middle; null for none. */
   public static int[] nearest(List<int[]> anchors, int x, int y, int lh) {
      int[] best = null;
      long bestD = Long.MAX_VALUE;
      for (int[] a : anchors) {
         long dx = x - a[2];
         long dy = y - (a[3] + lh / 2);
         long d = dx * dx + dy * dy * 4;
         if (d < bestD) {
            bestD = d;
            best = a;
         }
      }
      return best;
   }
}
