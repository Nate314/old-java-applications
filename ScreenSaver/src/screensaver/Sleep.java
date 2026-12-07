package screensaver;

/**
 * The sleep timer (Z, or the Sleep chip on the wall), for a screen by the bed: in its last ten minutes the saver winds
 * down like a music box, its light, its music and its speed easing away together, until the screen is dark and quiet.
 */
final class Sleep {
   /** The choices a press steps through, in minutes; 0 is off. */
   static final int[] MINUTES = {0, 15, 30, 60};
   /** How long before the end the winding down starts. */
   static final double WIND_MILLIS = 10 * 60_000;
   /** The slowest it winds down to, as a share of the speed set, just before the screen goes dark. */
   static final double SLOWEST = 0.25;

   private Sleep() {
   }

   /** The choice after choice, round to off. */
   static int next(int choice) {
      return (choice + 1) % MINUTES.length;
   }

   /** How much is left of the light and the music with millisLeft to go: 1 until the last ten minutes, then easing to 0. */
   static double left(double millisLeft) {
      double t = Math.max(0, Math.min(1, millisLeft / WIND_MILLIS));
      return t * t * (3 - 2 * t);
   }

   /** The share of the speed set that the savers run at with millisLeft to go. */
   static double speed(double millisLeft) {
      return SLOWEST + (1 - SLOWEST) * left(millisLeft);
   }

   /** The chip's label: off, or the whole minutes left (rounded up, so it never says 0 while still on). */
   static String chip(int choice, double millisLeft) {
      return choice == 0 ? "Sleep: off" : "Sleep: " + minutes(millisLeft) + " min";
   }

   static long minutes(double millisLeft) {
      return Math.max(1, (long)Math.ceil(millisLeft / 60_000));
   }
}
