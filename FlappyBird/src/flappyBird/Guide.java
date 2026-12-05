package flappyBird;

import java.util.ArrayList;
import java.util.List;

/**
 * The flight guide: where the bird's body will be over the next moment if it flaps now, and if it does not, flown
 * ahead with the bird's own physics. The pipes scroll left at a steady speed, so flying ahead against still pipes is
 * the bird moving right by as much.
 */
final class Guide {
   /** The best score at which the guide stops showing by itself (G still brings it back, as practice). */
   static final int UNTIL = 5;

   private Guide() {
   }

   /**
    * The body's centre {x, y} every `every` steps for `steps` steps from now, with a flap first or not. If the body
    * would hit one of `pipes` (shapes from Hitbox.pipe) or the ground first, the path ends there and its last point
    * is {x, y, 1}. The bird is left as it was.
    */
   static List<float[]> path(Bird bird, boolean flap, int steps, int every, List<float[][]> pipes, float groundY) {
      float[] saved = bird.remember();
      List<float[]> path = new ArrayList<>();
      if (flap) {
         bird.flap();
      }
      for (int step = 1; step <= steps; step++) {
         bird.update();
         float ahead = Pipes.scrollSpeed * step;
         float[] body = Hitbox.body(bird.position.collisionX + ahead, bird.position.collisionY, Bird.WIDTH, bird.rotation());
         if (hits(bird, body, pipes, groundY)) {
            path.add(new float[]{body[0], body[1], 1.0F});
            break;
         }
         if (step % every == 0) {
            path.add(new float[]{body[0], body[1]});
         }
      }
      bird.recall(saved);
      return path;
   }

   /**
    * The title screen's demo pilot: whether to flap now. It flies the next `steps` both ways, flown on by {@link #habit},
    * and flaps if that lasts longer; when both last alike, it follows the habit.
    */
   static boolean pilot(Bird bird, int steps, List<float[][]> pipes, float groundY) {
      int now = lasts(bird, true, steps, pipes, groundY);
      int wait = lasts(bird, false, steps, pipes, groundY);
      return now != wait ? now > wait : habit(bird, 0, pipes);
   }

   /**
    * A player's habit: flap as the bird falls past a bird height above the bottom of the next opening (the next pipe
    * whose right edge is still ahead of the bird, `ahead` steps from now).
    */
   private static boolean habit(Bird bird, int ahead, List<float[][]> pipes) {
      float x = bird.position.collisionX + Pipes.scrollSpeed * ahead;
      for (int i = 1; i < pipes.size(); i += 2) {   // bottom pipes; [1] is the flange at the opening
         float[] flange = pipes.get(i)[1];
         if (flange[0] + flange[2] > x) {
            return bird.remember()[1] < 0.0F && bird.position.collisionY + Bird.HEIGHT * 2 > flange[1];
         }
      }
      return false;
   }

   /** How many of `steps` the bird flies before a crash (all of them if none), flapping first or not, then by habit. */
   private static int lasts(Bird bird, boolean flap, int steps, List<float[][]> pipes, float groundY) {
      float[] saved = bird.remember();
      int step = 1;
      for (; step <= steps; step++) {
         if (step == 1 ? flap : habit(bird, step - 1, pipes)) {
            bird.flap();
         }
         bird.update();
         if (hits(bird, Hitbox.body(bird.position.collisionX + Pipes.scrollSpeed * step, bird.position.collisionY, Bird.WIDTH, bird.rotation()), pipes, groundY)) {
            break;
         }
      }
      bird.recall(saved);
      return step;
   }

   /** Whether the body (moved ahead) touches one of the pipes, or the bird the ground. */
   private static boolean hits(Bird bird, float[] body, List<float[][]> pipes, float groundY) {
      boolean hit = bird.position.collisionY + Bird.HEIGHT > groundY;
      for (int i = 0; i < pipes.size() && !hit; i++) {
         hit = Hitbox.touch(body, pipes.get(i)) != null;
      }
      return hit;
   }

   static boolean crashes(List<float[]> path) {
      return !path.isEmpty() && path.get(path.size() - 1).length == 3;
   }
}
