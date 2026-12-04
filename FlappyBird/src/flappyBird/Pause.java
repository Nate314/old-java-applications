package flappyBird;

/**
 * A pause a finger can reach: where the corner button and the pause screen's row of buttons go, in the unit the
 * title card and the scoreboard use, and the count a resumed flight starts with (3, 2, 1) so the bird is not
 * dropped into a pipe the moment the game comes back.
 */
final class Pause {
   /** How long the count before a resumed flight lasts: half a second for each of 3, 2 and 1. */
   static final double COUNT_SECONDS = 1.5;

   private Pause() {
   }

   static int unit(int width, int height) {
      return Math.max(8, Math.min(height / 24, width / 17));
   }

   /** The round button in the top right corner, {x, y, size, size}: pause in flight, the sound on the other screens. */
   static int[] corner(int width, int height) {
      int u = unit(width, height);
      return new int[]{width - u * 5 / 2, u / 2, u * 2, u * 2};
   }

   /** Whether (px, py) is in a box {x, y, width, height}. */
   static boolean in(int[] box, int px, int py) {
      return px >= box[0] && px < box[0] + box[2] && py >= box[1] && py < box[1] + box[3];
   }

   /**
    * The pause screen, top to bottom: {unit, row x, row y, row width, title baseline, line baseline}. The row holds
    * Title, Sound and Resume ({@link GamePanel#overButtons}); the line under the title says why the game paused.
    */
   static int[] screen(int width, int height) {
      int u = unit(width, height);
      int w = Math.min(width * 23 / 25, u * 15);
      int titleY = height * 3 / 8;
      return new int[]{u, (width - w) / 2, titleY + u * 5 / 2, w, titleY, titleY + u * 3 / 2};
   }

   /** The number the count shows with stepsLeft game steps to go: 3, then 2, then 1, and 0 once the flight is on. */
   static int count(int stepsLeft, double stepsPerSecond) {
      return stepsLeft <= 0 ? 0 : Math.min(3, (int)Math.ceil(stepsLeft * 3.0 / (stepsPerSecond * COUNT_SECONDS)));
   }

   /** How far into its own number the count is, 0 as the number appears to 1 as it gives way to the next. */
   static float countPart(int stepsLeft, double stepsPerSecond) {
      double each = stepsPerSecond * COUNT_SECONDS / 3.0;
      return (float)(count(stepsLeft, stepsPerSecond) - stepsLeft / each);
   }
}
