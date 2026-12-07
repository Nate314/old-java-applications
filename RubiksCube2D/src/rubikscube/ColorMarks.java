package rubikscube;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;
import javax.swing.ImageIcon;

/**
 * Shapes: a mark on every square by its color (a blue dot, a red triangle, an orange square, a green plus, a yellow
 * star; white stays plain), so colors that look alike to a color-blind player tell apart by shape. The marks differ
 * however a side is turned, so a plus never reads as a turned square.
 */
final class ColorMarks {
   /** The net's icons, one per color, size and shade, made once: a turn sets 54 of them. */
   private static final Map<String, ImageIcon> ICONS = new HashMap<>();

   private ColorMarks() {
   }

   /** The mark's outline in a square from -1 to 1 (x right, y down), or null for white and anything else. */
   static double[][] shape(String color) {
      switch (color) {
         case "blue": return ring(20, 0.42, 0.42, 0);
         case "red": return ring(3, 0.56, 0.56, -Math.PI / 2);
         case "orange": return ring(4, 0.5, 0.5, Math.PI / 4);
         case "green": {
            double w = 0.16;
            double l = 0.54;
            return new double[][]{{-w, -l}, {w, -l}, {w, -w}, {l, -w}, {l, w}, {w, w}, {w, l}, {-w, l}, {-w, w}, {-l, w}, {-l, -w}, {-w, -w}};
         }
         case "yellow": return ring(10, 0.6, 0.25, -Math.PI / 2);
         default: return null;
      }
   }

   /** n points round the middle, every other one at the inner radius (a star), starting at angle {@code start}. */
   private static double[][] ring(int n, double outer, double inner, double start) {
      double[][] points = new double[n][];
      for (int i = 0; i < n; i++) {
         double r = i % 2 == 0 ? outer : inner;
         double angle = start + 2 * Math.PI * i / n;
         points[i] = new double[]{r * Math.cos(angle), r * Math.sin(angle)};
      }
      return points;
   }

   /** The mark's color on a square of {@code color}: darker on a light square, lighter on a dark one, as see-through. */
   static Color ink(Color color) {
      double light = 0.299 * color.getRed() + 0.587 * color.getGreen() + 0.114 * color.getBlue();
      Color ink = light >= 140 ? CubeView3D.mix(color, Color.BLACK, 0.5) : CubeView3D.mix(color, Color.WHITE, 0.62);
      return new Color(ink.getRed(), ink.getGreen(), ink.getBlue(), color.getAlpha());
   }

   /**
    * Draws the mark of {@code name} on a square of that color drawn as {@code quad} ({slot, x0, y0, ..., x3, y3}: its
    * corners in order round it), lying on the square in perspective.
    */
   static void draw(Graphics2D g, String name, Color color, int[] quad) {
      double[][] shape = shape(name);
      if (shape == null) {
         return;
      }
      int[] xs = new int[shape.length];
      int[] ys = new int[shape.length];
      for (int i = 0; i < shape.length; i++) {
         double s = (shape[i][0] + 1) / 2;
         double t = (shape[i][1] + 1) / 2;
         xs[i] = (int) Math.round((1 - s) * (1 - t) * quad[1] + s * (1 - t) * quad[3] + s * t * quad[5] + (1 - s) * t * quad[7]);
         ys[i] = (int) Math.round((1 - s) * (1 - t) * quad[2] + s * (1 - t) * quad[4] + s * t * quad[6] + (1 - s) * t * quad[8]);
      }
      g.setColor(ink(color));
      g.fillPolygon(xs, ys, xs.length);
   }

   /** The mark as an icon for a net button of that color, {@code size} px square, or null for white. */
   static ImageIcon icon(String name, Color color, int size) {
      if (shape(name) == null) {
         return null;
      }
      String key = name + size + color.getRGB();
      ImageIcon icon = ICONS.get(key);
      if (icon == null) {
         BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
         Graphics2D g = image.createGraphics();
         g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
         draw(g, name, color, new int[]{0, 0, 0, size, 0, size, size, 0, size});
         g.dispose();
         icon = new ImageIcon(image);
         ICONS.put(key, icon);
      }
      return icon;
   }
}
