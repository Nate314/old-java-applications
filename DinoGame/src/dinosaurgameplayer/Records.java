package dinosaurgameplayer;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Your best run, the bot's best run and where its marker sits, kept in ~/.dinogame.txt, with the evolution's
 * progress: generations bred, the best score and the brain that ran it, and each generation's best for the chart, and
 * the ghost of your best run.
 */
final class Records {
   private final File file;
   int best;
   int botBest;
   int markerX = PixelBot.DEFAULT_X;
   int markerY = PixelBot.DEFAULT_Y;
   int generations;
   int evolvedBest;
   Brain champion;
   /** Your best run of your own since ghosts were kept, to race (G). */
   Ghost ghost;
   /** The game's beeps; M switches them. Saved only when off, as sound=off. */
   boolean sound = true;
   /** Play by ear (L): saved only when on, as ears=cues or ears=blindfold. */
   Ears.Mode ears = Ears.Mode.OFF;
   final List<Integer> chart = new ArrayList<>();
   /** Where your last runs of your own ended (their scores, oldest first), marked in the sand as you run. */
   final List<Integer> ends = new ArrayList<>();
   static final int ENDS = 10;

   Records(File file) {
      this.file = file;
   }

   static Records load(File file) {
      Records r = new Records(file);
      if (!file.isFile()) {
         return r;
      }
      try (InputStream in = new FileInputStream(file)) {
         for (String line : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\n")) {
            String[] kv = line.trim().split("=", 2);
            if (kv.length < 2) {
               continue;
            }
            try {
               if (kv[0].equals("best")) {
                  r.best = Math.max(0, Integer.parseInt(kv[1].trim()));
               } else if (kv[0].equals("bot")) {
                  r.botBest = Math.max(0, Integer.parseInt(kv[1].trim()));
               } else if (kv[0].equals("marker")) {
                  String[] xy = kv[1].split(",");
                  int x = Integer.parseInt(xy[0].trim());
                  r.markerY = Integer.parseInt(xy[1].trim());
                  r.markerX = x;
               } else if (kv[0].equals("evolved")) {
                  String[] gb = kv[1].split(",");
                  int gens = Math.max(0, Integer.parseInt(gb[0].trim()));
                  r.evolvedBest = Math.max(0, Integer.parseInt(gb[1].trim()));
                  r.generations = gens;
               } else if (kv[0].equals("sound")) {
                  r.sound = !kv[1].trim().equals("off");
               } else if (kv[0].equals("ears")) {
                  r.ears = Ears.decode(kv[1]);
               } else if (kv[0].equals("champion")) {
                  r.champion = Brain.decode(kv[1]);
               } else if (kv[0].equals("ghost")) {
                  r.ghost = Ghost.decode(kv[1]);
               } else if (kv[0].equals("chart")) {
                  r.chart.addAll(numbers(kv[1]));
               } else if (kv[0].equals("ends")) {
                  List<Integer> ends = numbers(kv[1]);
                  r.ends.addAll(ends.subList(Math.max(0, ends.size() - ENDS), ends.size()));
               }
            } catch (RuntimeException e) {
               // a damaged line is skipped
            }
         }
      } catch (IOException e) {
         System.err.println("Could not read " + file + ": " + e.getMessage());
      }
      return r;
   }

   void save() {
      StringBuilder text = new StringBuilder("best=" + this.best + "\nbot=" + this.botBest + "\nmarker=" + this.markerX + "," + this.markerY + "\n");
      if (!this.sound) {
         text.append("sound=off\n");
      }
      if (Ears.encode(this.ears) != null) {
         text.append("ears=").append(Ears.encode(this.ears)).append('\n');
      }
      if (this.champion != null && this.generations > 0) {
         text.append("evolved=").append(this.generations).append(',').append(this.evolvedBest).append('\n');
         text.append("champion=").append(this.champion.encode()).append('\n');
         text.append("chart=").append(join(this.chart)).append('\n');
      }
      if (!this.ends.isEmpty()) {
         text.append("ends=").append(join(this.ends)).append('\n');
      }
      if (this.ghost != null) {
         text.append("ghost=").append(this.ghost.encode()).append('\n');
      }
      try (OutputStream out = new FileOutputStream(this.file)) {
         out.write(text.toString().getBytes(StandardCharsets.UTF_8));
      } catch (IOException e) {
         System.err.println("Could not save " + this.file + ": " + e.getMessage());
      }
   }

   /** A run of your own ended at score: kept among the last ENDS, and saved. */
   void ended(int score) {
      this.ends.add(score);
      while (this.ends.size() > ENDS) {
         this.ends.remove(0);
      }
      this.save();
   }

   private static List<Integer> numbers(String text) {
      List<Integer> list = new ArrayList<>();
      for (String n : text.split(",")) {
         list.add(Math.max(0, Integer.parseInt(n.trim())));
      }
      return list;
   }

   private static String join(List<Integer> list) {
      StringBuilder text = new StringBuilder();
      for (int n : list) {
         text.append(text.length() > 0 ? "," : "").append(n);
      }
      return text.toString();
   }
}
