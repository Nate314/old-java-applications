package dinosaurgameplayer;

import java.awt.FontMetrics;
import java.util.ArrayList;
import java.util.List;

/**
 * The layout of a phone held upright, where the window is the whole screen (RunnerPanel draws it): on top a band of
 * sky with the game in close-up, drawn twice its size so the dinosaur, the cacti and the words can be read on a small
 * screen; under it the buttons, three to a row, big enough for a finger; and the thumb pads fill the rest.
 *
 * A close-up shows less of the road ahead, so the camera pulls back as the run speeds up: half the game's width at the
 * first step, two thirds at full speed. The game itself is the same on every screen (same courses, same speeds, same
 * ghosts); only how much of it shows differs.
 */
final class Upright {
   /** Sky over the close-up, for the score and the words between runs, clear of the highest jump. */
   static final int SKY = 232;
   /** The band the game is drawn in: the sky and the close-up at its closest. */
   static final int BAND = SKY + 2 * RunnerPanel.STRIP;
   private static final int ROWS = 3;
   private static final int COLUMNS = 3;
   private static final int CHIP_H = 76;
   private static final int GAP = 10;
   /** Where the thumb pads start: under the band and three rows of buttons. */
   static final int PADS_TOP = BAND + GAP + ROWS * (CHIP_H + GAP);
   /** The shortest panel this layout fits in; a lower screen keeps the game at its own size with the pads under it. */
   static final int MIN = PADS_TOP + RunnerPanel.PADS;
   /** The road shown at the first step, and how much more at full speed. */
   private static final double NEAR = Runner.WIDTH / 2.0;
   private static final double FAR = Runner.WIDTH / 6.0;

   private Upright() {
   }

   /** The panel's height on a screen of this size, as wide as the game: the screen's shape, or 0 when it is too low. */
   static int height(int screenWidth, int screenHeight) {
      int h = screenWidth <= 0 ? 0 : Runner.WIDTH * screenHeight / screenWidth;
      return h >= MIN ? h : 0;
   }

   /** How many times its size the game is drawn at this speed: 2 at the start, 1.5 at full speed. */
   static double zoom(double speed) {
      double t = Math.max(0, Math.min(1, (speed - Runner.START_SPEED) / (Runner.MAX_SPEED - Runner.START_SPEED)));
      return Runner.WIDTH / (NEAR + FAR * t);
   }

   /** Button i of n as { x, y, width, height }: three to a row, a seventh (the last) across the whole third row. */
   static int[] chip(int i, int n) {
      int w = (Runner.WIDTH - GAP) / COLUMNS - GAP;
      int y = BAND + GAP + i / COLUMNS * (CHIP_H + GAP);
      if (i == n - 1 && i % COLUMNS == 0) {
         return new int[] { GAP, y, Runner.WIDTH - 2 * GAP, CHIP_H };
      }
      return new int[] { GAP + i % COLUMNS * (w + GAP), y, w, CHIP_H };
   }

   /** A button's words on a phone: without the key in brackets at the end. */
   static String label(String chip) {
      int key = chip.lastIndexOf(" (");
      return key > 0 && chip.endsWith(")") ? chip.substring(0, key) : chip;
   }

   /** s broken at spaces into lines no wider than width. */
   static List<String> wrap(FontMetrics fm, String s, int width) {
      List<String> lines = new ArrayList<>();
      String line = "";
      for (String word : s.split(" ")) {
         String longer = line.isEmpty() ? word : line + " " + word;
         if (!line.isEmpty() && fm.stringWidth(longer) > width) {
            lines.add(line);
            line = word;
         } else {
            line = longer;
         }
      }
      if (!line.isEmpty()) {
         lines.add(line);
      }
      return lines;
   }
}
