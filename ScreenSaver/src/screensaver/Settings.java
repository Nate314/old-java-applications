package screensaver;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.Writer;
import java.util.BitSet;

/**
 * The saver last shown, whether it cycles, the speed, the tile size and the Aquarium's fish, kept in ~/.screensaver.txt
 * between runs.
 */
class Settings {
   private final File file;
   int saver = 0;
   boolean cycle = true;
   double speed = 1.0;
   /** 0 picks a size from the screen. */
   double tileSize = 0;
   final Tank tank = new Tank();
   /** Mirror (K): every saver seen through a kaleidoscope. */
   boolean mirror = false;
   /** The savers left out of the turns (set on the wall); cycling skips them. */
   final BitSet out = new BitSet();
   /** The away note (A), as a number into Note.NOTES; 0 is none. */
   int note = 0;
   /** How bright the savers are drawn, from Swipe.MIN_LIGHT to 1 (a slide up or down on the left half). */
   double light = 1;

   Settings(File file) {
      this.file = file;
   }

   static File defaultFile() {
      return new File(System.getProperty("user.home", "."), ".screensaver.txt");
   }

   /** Reads the file, keeping the defaults for anything missing or unreadable. */
   void load() {
      if (!this.file.isFile()) {
         return;
      }
      try (BufferedReader in = new BufferedReader(new FileReader(this.file))) {
         String line;
         while ((line = in.readLine()) != null) {
            String[] parts = line.trim().split(" ");
            if (this.tank.read(parts) || parts.length != 2) {
               continue;
            }
            try {
               if (parts[0].equals("saver")) {
                  this.saver = Integer.parseInt(parts[1]);
               } else if (parts[0].equals("cycle")) {
                  this.cycle = parts[1].equals("on");
               } else if (parts[0].equals("speed")) {
                  this.speed = Math.max(Main.MIN_SPEED, Math.min(Main.MAX_SPEED, Double.parseDouble(parts[1])));
               } else if (parts[0].equals("light")) {
                  double light = Double.parseDouble(parts[1]);
                  // NaN would make a color no painter takes.
                  this.light = Double.isNaN(light) ? 1 : Swipe.light(light, 0);
               } else if (parts[0].equals("mirror")) {
                  this.mirror = parts[1].equals("on");
               } else if (parts[0].equals("note")) {
                  int n = Integer.parseInt(parts[1]);
                  this.note = n >= 0 && n < Note.NOTES.length ? n : 0;
               } else if (parts[0].equals("tiles")) {
                  this.tileSize = Math.max(0, Double.parseDouble(parts[1]));
               } else if (parts[0].equals("skip")) {
                  int i = Integer.parseInt(parts[1]);
                  // A damaged number must not grow the set without end.
                  if (i >= 0 && i < 64) {
                     this.out.set(i);
                  }
               }
            } catch (NumberFormatException e) {
               // Keep the default for this line.
            }
         }
      } catch (IOException e) {
         System.out.println("Could not read " + this.file + ": " + e.getMessage());
      }
   }

   /** The saver whose turn comes after saver from: the next one not left out, round the list of count. */
   int nextInTurn(int from, int count) {
      for (int i = 1; i <= count; i++) {
         int next = (from + i) % count;
         if (!this.out.get(next)) {
            return next;
         }
      }
      return (from + 1) % count;
   }

   /** Saver i in or out of the turns; the last one in stays in, so there is always something to take turns. */
   void toggleTurn(int i, int count) {
      if (this.out.get(i)) {
         this.out.clear(i);
      } else if (this.out.get(0, count).cardinality() < count - 1) {
         this.out.set(i);
      }
   }

   void save() {
      try (Writer out = new FileWriter(this.file)) {
         out.write("saver " + this.saver + "\ncycle " + (this.cycle ? "on" : "off") + "\nspeed " + this.speed
            + "\ntiles " + this.tileSize + "\nmirror " + (this.mirror ? "on" : "off") + "\nnote " + this.note + "\nlight " + this.light + "\n" + this.skipLines() + this.tank.lines());
      } catch (IOException e) {
         System.out.println("Could not save " + this.file + ": " + e.getMessage());
      }
   }

   private String skipLines() {
      StringBuilder lines = new StringBuilder();
      for (int i = this.out.nextSetBit(0); i >= 0; i = this.out.nextSetBit(i + 1)) {
         lines.append("skip ").append(i).append('\n');
      }
      return lines.toString();
   }
}
