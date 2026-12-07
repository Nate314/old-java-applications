package animate2;

import java.util.ArrayList;
import java.util.List;

/**
 * A Sky writing message and picture carried in a link, after {@code ?sky=}: the message's letters and digits as they
 * are, a space as {@code _} and each other mark as {@code -} and its place in {@link #MARKS}; then, after {@code ~},
 * the picture's lines, split by {@code .}, each point two characters (its x and y on a 64 x 64 grid). Nothing in it
 * needs escaping in an address.
 */
final class SkyLink {
   private static final String KEY = "sky=";
   private static final String MARKS = "!?.-':,&";
   private static final String GRID = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_";

   final String text;
   final List<List<double[]>> strokes;

   SkyLink(String text, List<List<double[]>> strokes) {
      this.text = text;
      this.strokes = strokes;
   }

   /**
    * A link to {@code page} (its query and fragment left off) that opens this sky.
    * shortcut: a long scribble (3000 points) makes a link of a few KB; thin the lines further if links get too long to send.
    */
   String link(String page) {
      StringBuilder out = new StringBuilder(page.split("[?#]")[0]).append('?').append(KEY);
      for (char c : this.text.toCharArray()) {
         int mark = MARKS.indexOf(c);
         out.append(c == ' ' ? "_" : mark >= 0 ? "-" + mark : String.valueOf(c));
      }
      if (!this.strokes.isEmpty()) {
         out.append('~');
         for (int i = 0; i < this.strokes.size(); i++) {
            out.append(i > 0 ? "." : "");
            String last = "";
            for (double[] point : this.strokes.get(i)) {
               String cell = "" + GRID.charAt(cell(point[0])) + GRID.charAt(cell(point[1]));
               if (!cell.equals(last)) { // a point in the same cell as the last adds nothing
                  out.append(cell);
                  last = cell;
               }
            }
         }
      }
      return out.toString();
   }

   private static int cell(double share) {
      return (int)Math.round(Math.max(0.0, Math.min(1.0, share)) * 63);
   }

   /** The sky an address carries after sky=, or null when it has none or it is damaged. */
   static SkyLink from(String address) {
      int at = address.indexOf(KEY);
      if (at <= 0 || "?&".indexOf(address.charAt(at - 1)) < 0) {
         return null;
      }
      String code = address.substring(at + KEY.length()).split("[&#]", 2)[0];
      String[] parts = code.split("~", -1);
      StringBuilder text = new StringBuilder();
      String message = parts[0];
      for (int i = 0; i < message.length(); i++) {
         char c = message.charAt(i);
         if (c == '-' && i + 1 < message.length() && Character.isDigit(message.charAt(i + 1)) && message.charAt(i + 1) - '0' < MARKS.length()) {
            text.append(MARKS.charAt(message.charAt(++i) - '0'));
         } else if (c == '_' || Character.isLetterOrDigit(c)) {
            text.append(c == '_' ? ' ' : c);
         } else {
            return null;
         }
      }
      List<List<double[]>> strokes = new ArrayList<>();
      int points = 0;
      for (String line : parts.length > 1 ? parts[1].split("\\.") : new String[0]) {
         List<double[]> stroke = new ArrayList<>();
         for (int i = 0; i + 1 < line.length() && points < SkyWriting.MAX_POINTS; i += 2, points++) {
            int x = GRID.indexOf(line.charAt(i));
            int y = GRID.indexOf(line.charAt(i + 1));
            if (x < 0 || y < 0) {
               return null;
            }
            stroke.add(new double[]{x / 63.0, y / 63.0});
         }
         if (!stroke.isEmpty()) {
            strokes.add(stroke);
         }
      }
      String clean = SkyWriting.clean(text.toString());
      return clean.trim().isEmpty() && strokes.isEmpty() ? null : new SkyLink(clean, strokes);
   }
}
