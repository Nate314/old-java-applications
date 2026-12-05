package flappyBird;

import java.util.Random;

/** Self-check for a friend's dare: the link carries the pipes' seed and the score, and the same seed flies the same pipes. Run with java -ea. */
public final class DareCheck {
   public static void main(String[] args) {
      if (!DareCheck.class.desiredAssertionStatus()) {
         throw new IllegalStateException("Run with -ea");
      }
      String page = "https://example.test/FlappyBird/index.html";

      // An endless run's seed (30 bits) and today's course's (a whole long, perhaps negative) come back from the link.
      Random random = new Random(5);
      for (int i = 0; i < 200; i++) {
         long seed = i % 2 == 0 ? random.nextLong() >>> 34 : new DailyCourse(20261101 + i).pipeSeed();
         int score = 1 + random.nextInt(300);
         Dare dare = new Dare(seed, score);
         Dare back = Dare.from(link(dare.message(page + "?embed#x")));
         assert back != null && back.seed == seed && back.score == score : "round trip " + dare.code();
      }
      Dare dare = new Dare(12345L, 23);
      assert dare.message(page + "?flap=old.1&embed").equals("I flew Flappy Bird through 23 pipes. Can you beat that on the very same pipes? "
            + page + "?flap=9ix.23") : dare.message(page);
      assert new Dare(1L, 1).message(page).contains(" 1 pipe. ") : "one pipe";
      assert Dare.from(page + "?embed&flap=9ix.23&full").score == 23 : "among other parameters";

      // Damaged or missing dares are turned away, so the page opens on the player's own course.
      String[] bad = {null, page, page + "?flap=", page + "?flap=9ix", page + "?flap=9ix.0", page + "?flap=9ix.-3", page + "?flap=.5",
            page + "?flap=9ix.23.1", page + "?flap=!!.5", page + "?flap=9ix.99999", page + "?flap=zzzzzzzzzzzzzzz.5", page + "?xflap=9ix.5"};
      for (String link : bad) {
         assert Dare.from(link) == null : "turned away: " + link;
      }

      // What the game over screen says of the friend's run.
      assert dare.verdict(24).equals("You beat your friend's 23!");
      assert dare.verdict(23).equals("A tie with your friend's 23");
      assert dare.verdict(22).equals("Your friend's 23 stands: 2 more pipes win");
      assert dare.verdict(0).equals("Your friend's 23 stands: 24 more pipes win");
      assert new Dare(1L, 3).verdict(2).equals("Your friend's 3 stands: 2 more pipes win");

      // The very same pipes: one seed, one course; another seed, other pipes.
      assert gaps(dare.seed).equals(gaps(Dare.from(link(dare.message(page))).seed)) : "same pipes";
      assert !gaps(dare.seed).equals(gaps(dare.seed + 1)) : "another seed, other pipes";
      System.out.println("DareCheck passed");
   }

   /** The link at the end of a dare's words. */
   private static String link(String message) {
      return message.substring(message.indexOf("https"));
   }

   private static String gaps(long seed) {
      Pipes pipes = new Pipes(null, null, new Random(seed));
      StringBuilder gaps = new StringBuilder();
      for (int step = 0; step < 3000; step++) {
         pipes.scroll();
         gaps.append(pipes.positions.get(pipes.positions.size() - 1).y).append(' ');
      }
      return gaps.toString();
   }
}
