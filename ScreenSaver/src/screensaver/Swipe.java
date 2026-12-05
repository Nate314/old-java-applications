package screensaver;

/**
 * A press that may turn into a swipe: a finger dragged sideways across the saver pulls the next (or previous) one in
 * beside it, and letting go far enough across hands the screen over. Slid up or down instead, it dims or brightens
 * (left half) or slows or speeds (right half), as in a video player. A press let go where it started is a tap.
 */
class Swipe {
   /** A drag shorter than this is still a tap. */
   static final double SLOP = 12;
   /** Let go at least this share of the screen across, and the saver beside comes in; less, and it springs back. */
   static final double COMMIT = 0.2;
   /** Let go, the picture covers about two thirds of what is left every this many milliseconds. */
   static final double SETTLE_MILLIS = 60;

   /** The dimmest a slide on the left half sets the light. */
   static final double MIN_LIGHT = 0.1;

   private final int startX, startY;
   /** How far the picture has been dragged: negative to the left, which brings in the next saver from the right. */
   double dx;
   /** Slid up or down instead: how far the finger has risen, as a share of the screen's height (down is negative). */
   double rise;
   private boolean sideways;
   private boolean upright;
   private boolean released;
   private double target;

   Swipe(int x, int y) {
      this.startX = x;
      this.startY = y;
   }

   /**
    * The finger is at (x, y) on a screen height tall: past the slop it becomes a swipe (more sideways than up or down),
    * the picture following it, or a slide up or down, and stays what it became.
    */
   void dragTo(int x, int y, int height) {
      if (this.released) {
         return;
      }
      int across = x - this.startX;
      int down = y - this.startY;
      if (!this.sideways && !this.upright) {
         this.sideways = Math.abs(across) > SLOP && Math.abs(across) > Math.abs(down);
         this.upright = Math.abs(down) > SLOP && Math.abs(down) >= Math.abs(across);
      }
      if (this.sideways) {
         this.dx = across;
      } else if (this.upright) {
         this.rise = -down / (double)Math.max(1, height);
      }
   }

   /** Still a tap: the finger has gone neither sideways nor up or down. */
   boolean tap() {
      return !this.sideways && !this.upright;
   }

   /** A slide up or down: on the left half of a screen width wide it sets the light, on the right half the speed. */
   boolean slide() {
      return this.upright;
   }

   boolean onLeft(int width) {
      return this.startX < width / 2;
   }

   /** The light a slide sets from where it began: a rise of two thirds of the screen goes from dimmest to full. */
   static double light(double from, double rise) {
      return Math.max(MIN_LIGHT, Math.min(1, from + rise * 1.35));
   }

   /** The speed a slide sets from where it began: twice as fast for every sixth of the screen risen. */
   static double speed(double from, double rise) {
      return Math.max(Main.MIN_SPEED, Math.min(Main.MAX_SPEED, from * Math.pow(2, rise * 6)));
   }

   /** 1 when the next saver is coming in (dragged left), -1 for the previous one, 0 with the picture where it was. */
   int direction() {
      return this.dx < 0 ? 1 : this.dx > 0 ? -1 : 0;
   }

   boolean released() {
      return this.released;
   }

   /** The finger let go on a screen this wide: on across to the saver beside, or back. */
   void release(int width) {
      this.released = true;
      this.target = Math.abs(this.dx) >= width * COMMIT ? Math.signum(this.dx) * width : 0;
   }

   /** After release: moves on by millis (all the way at once when now) and says whether it has arrived. */
   boolean settle(double millis, boolean now) {
      this.dx += (this.target - this.dx) * (now ? 1 : 1 - Math.exp(-millis / SETTLE_MILLIS));
      if (Math.abs(this.target - this.dx) < 1.5) {
         this.dx = this.target;
      }
      return this.dx == this.target;
   }

   /** Once settled: 1 if the next saver took the screen, -1 the previous one, 0 if it sprang back. */
   int result() {
      return this.target < 0 ? 1 : this.target > 0 ? -1 : 0;
   }
}
