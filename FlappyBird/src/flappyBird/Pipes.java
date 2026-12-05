package flappyBird;

import java.awt.Image;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Pipe pairs, generated endlessly: new pairs appear on the right and pairs that leave the screen are dropped. */
public final class Pipes {
   public static final int PIPE_HEIGHT = Main.FRAME_HEIGHT;
   public static final int PIPE_WIDTH = Main.FRAME_WIDTH / 8;
   public static float scrollSpeed = Main.FRAME_WIDTH / 500.0F;
   public Image topPipeImage;
   public Image bottomPipeImage;
   /** Alternating top and bottom pipe of each on-screen pair: even indexes are top pipes. */
   public List<Position> positions = new ArrayList<>();
   /** Pairs whose right edge has passed the bird: the score. */
   public int passed = 0;
   private int dropped = 0;
   /** Each pair's gap top, in the order made, so a rewound run meets the same pipes again (see remember / recall). */
   private final List<Integer> gapTops = new ArrayList<>();
   /** Pairs made so far: the next pair takes gapTops at this index. */
   private int made = 0;
   private int gapHeight = gapHeight(PIPE_WIDTH, Bird.HEIGHT);
   private int pipeSpacing = (int)((double)Main.FRAME_WIDTH / 3.5);
   private final Random random;

   /** Pipes from {@code random}: a seeded one gives the same pipes every run (today's course). */
   public Pipes(Image topPipeImage, Image bottomPipeImage, Random random) {
      this.random = random;
      this.topPipeImage = topPipeImage;
      this.bottomPipeImage = bottomPipeImage;
      this.addPair(Main.FRAME_WIDTH);
      this.scroll();
   }

   /**
    * The title screen demo's pipes: each opening at most a fifth of the way up or down the range from the last one,
    * where random pipes may jump all of it. Guide.pilot gets through these on any screen; on an upright phone's random
    * pipes it got through 10 on only about a quarter of courses, the big climbs between close pipes being too steep.
    */
   static Random gentle(long seed) {
      return new Random(seed) {
         private double last = 0.5;

         @Override
         public double nextDouble() {
            this.last = Math.max(0.0, Math.min(1.0, this.last + (super.nextDouble() - 0.5) * 0.4));
            return this.last;
         }
      };
   }

   /**
    * The opening of a pair: two pipe widths, but never less than 4.5 bird heights. A flap rises about 1.75 bird
    * heights whatever the window, while pipes are as wide as the window allows, so on an upright phone two pipe
    * widths left barely more than one flap of room; a wide window keeps two pipe widths, as before.
    */
   static int gapHeight(int pipeWidth, int birdHeight) {
      return Math.max(2 * pipeWidth, birdHeight * 9 / 2);
   }

   private void addPair(float x) {
      if (this.made == this.gapTops.size()) {
         this.gapTops.add((int)(this.random.nextDouble() * (PIPE_HEIGHT - this.gapHeight - (Main.FRAME_HEIGHT - Background.groundY))));
      }
      int gapTop = this.gapTops.get(this.made++);
      this.positions.add(new Position(x, (float)(gapTop - PIPE_HEIGHT)));
      this.positions.add(new Position(x, (float)(gapTop + this.gapHeight)));
   }

   public final void scroll() {
      for (Position position : this.positions) {
         position.set(new Position(position.x - scrollSpeed, position.y));
      }

      // Drop pairs that are fully off the left edge; they still count toward the score.
      while (!this.positions.isEmpty() && this.positions.get(0).x + PIPE_WIDTH < 0.0F) {
         this.positions.remove(0);
         this.positions.remove(0);
         this.dropped++;
      }

      this.countPassed();

      float lastX = this.positions.get(this.positions.size() - 1).x;
      if (lastX < Main.FRAME_WIDTH + PIPE_WIDTH) {
         this.addPair(lastX + this.pipeSpacing);
      }
   }

   /** The pipes as they are now: x and y of each on-screen pipe, then the pairs made and dropped. */
   final float[] remember() {
      float[] memory = new float[this.positions.size() * 2 + 2];
      for (int i = 0; i < this.positions.size(); i++) {
         memory[i * 2] = this.positions.get(i).x;
         memory[i * 2 + 1] = this.positions.get(i).y;
      }
      memory[memory.length - 2] = this.made;
      memory[memory.length - 1] = this.dropped;
      return memory;
   }

   /** Puts the pipes back as {@link #remember} saw them; pairs made after that come back with the same gaps. */
   final void recall(float[] memory) {
      this.positions.clear();
      for (int i = 0; i + 2 < memory.length; i += 2) {
         this.positions.add(new Position(memory[i], memory[i + 1]));
      }
      this.made = (int)memory[memory.length - 2];
      this.dropped = (int)memory[memory.length - 1];
      this.countPassed();
   }

   /** Each on-screen pipe's shape as a crash counts it ({@link Hitbox#pipe}), in the order of {@link #positions}. */
   final List<float[][]> shapes() {
      List<float[][]> shapes = new ArrayList<>();
      for (int i = 0; i < this.positions.size(); i++) {
         Position pipe = this.positions.get(i);
         shapes.add(Hitbox.pipe(pipe.collisionX, pipe.collisionY, PIPE_WIDTH, PIPE_HEIGHT, i % 2 == 0));
      }
      return shapes;
   }

   private void countPassed() {
      int behindBird = 0;
      for (int i = 0; i < this.positions.size(); i += 2) {
         if (this.positions.get(i).x + PIPE_WIDTH < Main.FRAME_WIDTH / 4.0F) {
            behindBird++;
         }
      }
      this.passed = this.dropped + behindBird;
   }
}