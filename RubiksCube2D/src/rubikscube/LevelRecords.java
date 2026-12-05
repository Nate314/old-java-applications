package rubikscube;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.Writer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * The best stars and fewest moves on each solved level and the level played last, kept in a small text file of
 * {@code name=value} lines: {@code level=4}, then one line such as {@code 3=3,3} (stars, moves) per solved level, and
 * {@code view=net} when the flat net was picked over the 3D cube, {@code mirrors=off} when the 3D cube's mirrors
 * were turned off, {@code shapes=on} while Shapes marks the colors, and {@code patterns=spots,checkerboard} for the
 * patterns made by hand, and {@code times=12340,9870} for the speed timer's latest solves in milliseconds, oldest first.
 */
public final class LevelRecords {
   public static final int LEVELS = 20;
   /** The speed timer keeps this many of the latest times. */
   public static final int TIMES_KEPT = 100;
   private final File file;
   private final int[] stars = new int[LEVELS + 1];
   private final int[] moves = new int[LEVELS + 1];
   private int lastLevel = 1;
   private boolean netView = false;
   private boolean mirrorsOff = false;
   private boolean shapes = false;
   private final Set<String> patterns = new LinkedHashSet<>();
   private final List<Long> times = new ArrayList<>();

   private LevelRecords(File file) {
      this.file = file;
   }

   /** Reads the file; a missing or unreadable file gives no records and level 1. */
   public static LevelRecords load(File file) {
      LevelRecords records = new LevelRecords(file);
      if (file == null) {
         return records;
      }
      try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
         for (String line; (line = reader.readLine()) != null; ) {
            int split = line.indexOf('=');
            if (split > 0) {
               records.read(line.substring(0, split).trim(), line.substring(split + 1).trim());
            }
         }
      } catch (IOException e) {
         // No file yet: nothing solved so far.
      }
      return records;
   }

   private void read(String name, String value) {
      try {
         if (name.equals("view")) {
            this.netView = value.equals("net");
            return;
         }
         if (name.equals("mirrors")) {
            this.mirrorsOff = value.equals("off");
            return;
         }
         if (name.equals("shapes")) {
            this.shapes = value.equals("on");
            return;
         }
         if (name.equals("patterns")) {
            for (String key : value.split(",")) {
               if (Patterns.byKey(key.trim()) != null) {
                  this.patterns.add(key.trim());
               }
            }
            return;
         }
         if (name.equals("times")) {
            for (String time : value.split(",")) {
               long millis = Long.parseLong(time.trim());
               if (millis > 0) {
                  this.times.add(millis);
               }
            }
            return;
         }
         if (name.equals("level")) {
            this.lastLevel = clamp(Integer.parseInt(value));
            return;
         }
         int level = Integer.parseInt(name);
         String[] parts = value.split(",");
         int starCount = Integer.parseInt(parts[0].trim());
         int moveCount = Integer.parseInt(parts[1].trim());
         if (level >= 1 && level <= LEVELS && starCount >= 1 && starCount <= 3 && moveCount > 0) {
            this.stars[level] = starCount;
            this.moves[level] = moveCount;
         }
      } catch (RuntimeException e) {
         // A line this version does not know: skip it.
      }
   }

   private static int clamp(int level) {
      return Math.max(1, Math.min(LEVELS, level));
   }

   /** Stars (1 to 3) won on that level, or 0 when it has not been solved. */
   public int stars(int level) {
      return this.stars[level];
   }

   /** Fewest moves on that level, or 0 when it has not been solved. */
   public int moves(int level) {
      return this.moves[level];
   }

   public int totalStars() {
      int total = 0;
      for (int count : this.stars) {
         total += count;
      }
      return total;
   }

   /** The highest level that can be played: one past the highest level solved in order from level 1. */
   public int unlocked() {
      int level = 1;
      while (level < LEVELS && this.stars[level] > 0) {
         level++;
      }
      return level;
   }

   public int lastLevel() {
      return Math.min(this.lastLevel, this.unlocked());
   }

   public void setLastLevel(int level) {
      if (this.lastLevel != level) {
         this.lastLevel = level;
         this.save();
      }
   }

   /** True when the flat net was picked over the 3D cube. */
   public boolean netView() {
      return this.netView;
   }

   public void setNetView(boolean net) {
      if (this.netView != net) {
         this.netView = net;
         this.save();
      }
   }

   /** True unless the 3D cube's mirrors of its hidden sides were turned off (X). */
   public boolean mirrors() {
      return !this.mirrorsOff;
   }

   public void setMirrors(boolean on) {
      if (this.mirrorsOff == on) {
         this.mirrorsOff = !on;
         this.save();
      }
   }

   /** True once Shapes (a mark on each color's squares) was turned on (L). */
   public boolean shapes() {
      return this.shapes;
   }

   public void setShapes(boolean on) {
      if (this.shapes != on) {
         this.shapes = on;
         this.save();
      }
   }

   /** The keys of the patterns made by hand (see {@link Patterns}). */
   public Set<String> patternsMade() {
      return Collections.unmodifiableSet(this.patterns);
   }

   /** Records a pattern made by hand and saves, the first time. */
   public void madePattern(String key) {
      if (this.patterns.add(key)) {
         this.save();
      }
   }

   /** The speed timer's times in milliseconds, oldest first. */
   public List<Long> times() {
      return Collections.unmodifiableList(this.times);
   }

   /** Keeps a speed timer time (dropping the oldest past {@link #TIMES_KEPT}) and saves. */
   public void addTime(long millis) {
      this.times.add(millis);
      while (this.times.size() > TIMES_KEPT) {
         this.times.remove(0);
      }
      this.save();
   }

   /** Deletes the latest time (a start by mistake) and saves. */
   public void dropLastTime() {
      if (!this.times.isEmpty()) {
         this.times.remove(this.times.size() - 1);
         this.save();
      }
   }

   /** Records a solve; keeps the most stars and the fewest moves seen on that level and saves. */
   public void record(int level, int starCount, int moveCount) {
      this.stars[level] = Math.max(this.stars[level], starCount);
      this.moves[level] = this.moves[level] == 0 ? moveCount : Math.min(this.moves[level], moveCount);
      this.save();
   }

   /** Stars for solving a level of that par in that many moves: 3 at par or better, 2 within twice par plus 2, else 1; a hint caps it at 1. */
   public static int starsFor(int par, int moveCount, boolean usedHint) {
      if (usedHint) {
         return 1;
      }
      return moveCount <= par ? 3 : moveCount <= 2 * par + 2 ? 2 : 1;
   }

   private void save() {
      if (this.file == null) {
         return;
      }
      try (Writer writer = new FileWriter(this.file)) {
         writer.write("level=" + this.lastLevel + "\n");
         if (this.netView) {
            writer.write("view=net\n");
         }
         if (this.mirrorsOff) {
            writer.write("mirrors=off\n");
         }
         if (this.shapes) {
            writer.write("shapes=on\n");
         }
         if (!this.patterns.isEmpty()) {
            writer.write("patterns=" + String.join(",", this.patterns) + "\n");
         }
         if (!this.times.isEmpty()) {
            StringBuilder line = new StringBuilder("times=");
            for (int i = 0; i < this.times.size(); i++) {
               line.append(i == 0 ? "" : ",").append(this.times.get(i));
            }
            writer.write(line + "\n");
         }
         for (int level = 1; level <= LEVELS; level++) {
            if (this.stars[level] > 0) {
               writer.write(level + "=" + this.stars[level] + "," + this.moves[level] + "\n");
            }
         }
      } catch (IOException e) {
         System.err.println("Could not save level records: " + e.getMessage());
      }
   }
}
