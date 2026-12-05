package test;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;

/**
 * Where the user left the key, in ~/.windows-key.txt: its left edge and bottom edge on the screen ("x=1780",
 * "bottom=1016"; the bottom, since the shelf grows the window upward), its size ("size=2" for the biggest of
 * {@link #SCALES}), whether the shelf was open ("shelf=on"), whether hover to press was on ("hover=on"), whether the key has been slid to snap a window ("slid=on"), whether scan to press was on ("scan=on") and the edge it is tucked into, if any ("tuck=left" or "tuck=right"). A missing file or a damaged line leaves the defaults:
 * the lower right of the screen, the smallest key, the shelf open.
 */
final class Placement {
   static final File FILE = new File(System.getProperty("user.home", "."), ".windows-key.txt");
   /** The key's sizes, as multiples of the first: a mouse, a finger, a finger from across the room. */
   static final double[] SCALES = {1, 1.5, 2};
   static final String[] SIZE_NAMES = {"Small", "Medium", "Large"};
   /** -1 until the user first moves the key. */
   int x = -1;
   int bottom = -1;
   int size;
   /** Open the first time, so a new user sees every shortcut by name; after that, as they left it. */
   boolean shelf = true;
   boolean hover;
   /** Whether the user has snapped a window by sliding the key ("slid=on"); until then the key shows how. */
   boolean slid;
   /** The edge of the screen the key is tucked into: -1 the left, 1 the right, 0 none. */
   int tuck;
   /** Whether scan to press was on ("scan=on"). */
   boolean scan;
   /** The backlight picked ("light=2", an index into {@link WindowsKey#LIGHT_NAMES}), 0 (blue) until another is. */
   int light;

   double scale() {
      return SCALES[this.size];
   }

   static Placement load(File file) {
      Placement p = new Placement();
      try (BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(file), "utf-8"))) {
         for (String line = reader.readLine(); line != null; line = reader.readLine()) {
            int eq = line.indexOf('=');
            String name = eq < 0 ? line : line.substring(0, eq).trim();
            String value = eq < 0 ? "" : line.substring(eq + 1).trim();
            try {
               if (name.equals("x")) {
                  p.x = Math.max(0, Integer.parseInt(value));
               } else if (name.equals("bottom")) {
                  p.bottom = Math.max(0, Integer.parseInt(value));
               } else if (name.equals("size")) {
                  int size = Integer.parseInt(value);
                  if (size >= 0 && size < SCALES.length) {
                     p.size = size;
                  }
               } else if (name.equals("shelf")) {
                  p.shelf = value.equals("on");
               } else if (name.equals("hover")) {
                  p.hover = value.equals("on");
               } else if (name.equals("scan")) {
                  p.scan = value.equals("on");
               } else if (name.equals("slid")) {
                  p.slid = value.equals("on");
               } else if (name.equals("light")) {
                  int light = Integer.parseInt(value);
                  if (light >= 0 && light < WindowsKey.LIGHT_NAMES.length) {
                     p.light = light;
                  }
               } else if (name.equals("tuck")) {
                  p.tuck = value.equals("left") ? -1 : value.equals("right") ? 1 : 0;
               }
            } catch (NumberFormatException damaged) {
               // A damaged line is skipped; the rest still count.
            }
         }
      } catch (IOException | RuntimeException missing) {
         // No file yet: the defaults.
      }
      // Half a place is no place: both edges or neither.
      if (p.x < 0 || p.bottom < 0) {
         p.x = -1;
         p.bottom = -1;
      }
      return p;
   }

   void save(File file) {
      try (Writer writer = new OutputStreamWriter(new FileOutputStream(file), "utf-8")) {
         if (this.x >= 0) {
            writer.write("x=" + this.x + "\nbottom=" + this.bottom + "\n");
         }
         writer.write("size=" + this.size + "\nshelf=" + (this.shelf ? "on" : "off") + "\nhover="
            + (this.hover ? "on" : "off") + "\nslid=" + (this.slid ? "on" : "off")
            + "\ntuck=" + (this.tuck < 0 ? "left" : this.tuck > 0 ? "right" : "off") + "\nscan=" + (this.scan ? "on" : "off") + "\nlight=" + this.light + "\n");
      } catch (IOException | RuntimeException exception) {
         System.err.println("Could not save " + file + ": " + exception);
      }
   }
}
