package flappyBird;

/**
 * A dare for a friend: the seed of a run's pipes and the pipes it passed. It rides in the page address as
 * {@code ?flap=<seed>.<score>}, the seed in base 36, so the friend flies the very same pipes (as shares of their own
 * window, as today's course does) with the score to beat.
 */
final class Dare {
   static final String PARAM = "flap=";
   final long seed;
   final int score;

   Dare(long seed, int score) {
      this.seed = seed;
      this.score = score;
   }

   /** The address's value: seed and score. */
   String code() {
      return Long.toString(this.seed, 36) + '.' + this.score;
   }

   /** What the Dare button copies: a dare in words, then the link (the page's own query and fragment left off). */
   String message(String page) {
      return "I flew Flappy Bird through " + this.score + (this.score == 1 ? " pipe" : " pipes")
            + ". Can you beat that on the very same pipes? " + page.split("[?#]")[0] + '?' + PARAM + this.code();
   }

   /** The dare in a page address ({@code ...?flap=...}), or null when there is none or it is damaged. */
   static Dare from(String page) {
      if (page == null) {
         return null;
      }
      int start = page.indexOf("?" + PARAM);
      start = start >= 0 ? start : page.indexOf("&" + PARAM);
      if (start < 0) {
         return null;
      }
      String[] parts = page.substring(start + 1 + PARAM.length()).split("[&#]", 2)[0].split("\\.");
      try {
         if (parts.length != 2 || parts[0].isEmpty() || parts[0].length() > 14 || parts[1].isEmpty() || parts[1].length() > 4) {
            return null;
         }
         int score = Integer.parseInt(parts[1]);
         return score < 1 ? null : new Dare(Long.parseLong(parts[0], 36), score);
      } catch (NumberFormatException e) {
         return null;
      }
   }

   /** How the friend's run went against the dare, for the game over screen. */
   String verdict(int score) {
      if (score > this.score) {
         return "You beat your friend's " + this.score + "!";
      }
      if (score == this.score) {
         return "A tie with your friend's " + this.score;
      }
      int more = this.score - score + 1;
      return "Your friend's " + this.score + " stands: " + more + (more == 1 ? " more pipe wins" : " more pipes win");
   }
}
