package screensaver;

/**
 * A press that may turn into a swipe: a finger dragged sideways across the saver pulls the next (or previous) one in
 * beside it, and letting go far enough across hands the screen over. A press let go where it started is a tap.
 */
class Swipe {
   /** A drag shorter than this is still a tap. */
   static final double SLOP = 12;
   /** Let go at least this share of the screen across, and the saver beside comes in; less, and it springs back. */
   static final double COMMIT = 0.2;
   /** Let go, the picture covers about two thirds of what is left every this many milliseconds. */
   static final double SETTLE_MILLIS = 60;

   private final int startX, startY;
   /** How far the picture has been dragged: negative to the left, which brings in the next saver from the right. */
   double dx;
   private boolean sideways;
   private boolean released;
   private double target;

   Swipe(int x, int y) {
      this.startX = x;
      this.startY = y;
   }

   /** The finger is at (x, y): sideways past the slop (and more sideways than up or down) the picture follows it. */
   void dragTo(int x, int y) {
      if (this.released) {
         return;
      }
      int across = x - this.startX;
      this.sideways |= Math.abs(across) > SLOP && Math.abs(across) > Math.abs(y - this.startY);
      if (this.sideways) {
         this.dx = across;
      }
   }

   /** Still a tap: the finger has not gone sideways. */
   boolean tap() {
      return !this.sideways;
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
