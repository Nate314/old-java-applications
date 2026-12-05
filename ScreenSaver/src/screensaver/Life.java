package screensaver;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Point;
import java.util.Arrays;
import java.util.Random;

/**
 * The original's green beads come alive: Conway's Game of Life on a grid of beads that wraps round at the edges. A bead
 * with two or three neighbors lives on, an empty cell with exactly three is born, and the rest die. Newborns spring in
 * pale green and deepen to teal and then blue the longer they live, so the still parts of the board turn blue while
 * the busy edges glow green. When the board settles (it repeats itself, or hardly anything is born or alive any more), new life
 * is sown: a few R-pentominoes, five beads that grow into a thousand generations of chaos.
 */
class Life implements Saver {
   /** One generation per step at normal speed. */
   static final double STEP_MILLIS = 160;
   /** A newborn springs in over this long, a dying bead shrinks away over this long (saver time). */
   static final double IN_MILLIS = 260;
   static final double OUT_MILLIS = 220;
   /** A board with hardly any births for this many generations in a row, or one repeating itself, gets new life. */
   static final int QUIET_GENERATIONS = 24;
   static final int REMEMBERED = 6;
   static final double START_FILL = 0.3;
   /** The R-pentomino: five beads that take over a thousand generations to settle. */
   private static final int[][] SEED = {{1, 0}, {2, 0}, {0, 1}, {1, 1}, {1, 2}};
   /** A bead's color by how long it has lived: pale green when new, then green, teal and at last blue. */
   private static final Color[] SHADES = new Color[24];

   static {
      int[][] stops = {{200, 255, 200}, {60, 235, 90}, {0, 180, 150}, {40, 110, 210}};
      for (int i = 0; i < SHADES.length; i++) {
         double at = i * (stops.length - 1) / (double)(SHADES.length - 1);
         int k = Math.min(stops.length - 2, (int)at);
         double f = at - k;
         SHADES[i] = new Color((int)(stops[k][0] + (stops[k + 1][0] - stops[k][0]) * f), (int)(stops[k][1] + (stops[k + 1][1] - stops[k][1]) * f),
            (int)(stops[k][2] + (stops[k + 1][2] - stops[k][2]) * f));
      }
   }

   private int width;
   private int height;
   private Random random;
   private int cell;
   private int columns;
   private int rows;
   private int left;
   private int top;
   private boolean[] alive = new boolean[0];
   /** Generations each bead has lived (kept after it dies, for the color it shrinks away in). */
   private int[] age = new int[0];
   /** Saver time each cell was last born or died. */
   private double[] changed = new double[0];
   private final int[] remembered = new int[REMEMBERED];
   private double clock;
   private double waited;
   private int generation;
   private int quiet;
   private int sown;
   /** Play (T): where the held pointer last drew, or null. */
   private Point drawing;

   @Override
   public String name() {
      return "Life";
   }

   @Override
   public void reset(int width, int height, Random random) {
      this.width = width;
      this.height = height;
      this.random = random;
      this.cell = Math.max(8, Math.min(width, height) / 30);
      this.columns = Math.max(3, (width + this.cell - 1) / this.cell);
      this.rows = Math.max(3, (height + this.cell - 1) / this.cell);
      this.left = (width - this.columns * this.cell) / 2;
      this.top = (height - this.rows * this.cell) / 2;
      int n = this.columns * this.rows;
      this.alive = new boolean[n];
      this.age = new int[n];
      this.changed = new double[n];
      Arrays.fill(this.changed, Double.NEGATIVE_INFINITY);
      Arrays.fill(this.remembered, 0);
      this.clock = 0;
      this.waited = 0;
      this.generation = 0;
      this.quiet = 0;
      this.sown = 0;
      this.drawing = null;
      for (int i = 0; i < n; i++) {
         if (random.nextDouble() < START_FILL) {
            this.alive[i] = true;
            this.changed[i] = 0;
         }
      }
   }

   @Override
   public void tick(double millis) {
      this.clock += millis;
      this.waited += millis;
      // A fast speed runs several generations a frame; the cap keeps a long pause from running thousands.
      for (int steps = 0; this.waited >= STEP_MILLIS && steps < 50; steps++) {
         this.waited -= STEP_MILLIS;
         this.step(this.clock - this.waited);
      }
      this.waited = Math.min(this.waited, STEP_MILLIS);
   }

   /** One generation by Conway's rules, the board wrapping round at its edges, then new life if it has settled. */
   void step(double at) {
      int n = this.alive.length;
      boolean[] next = new boolean[n];
      int births = 0;
      int population = 0;
      double rowSum = 0;
      for (int r = 0; r < this.rows; r++) {
         int up = (r + this.rows - 1) % this.rows * this.columns;
         int here = r * this.columns;
         int down = (r + 1) % this.rows * this.columns;
         for (int c = 0; c < this.columns; c++) {
            int west = (c + this.columns - 1) % this.columns;
            int east = (c + 1) % this.columns;
            int k = count(this.alive, up + west, up + c, up + east, here + west, here + east, down + west, down + c, down + east);
            int i = here + c;
            next[i] = k == 3 || this.alive[i] && k == 2;
            population += next[i] ? 1 : 0;
            if (next[i] && !this.alive[i]) {
               births++;
               rowSum += r;
               this.age[i] = 0;
               this.changed[i] = at;
            } else if (next[i]) {
               this.age[i]++;
            } else if (this.alive[i]) {
               this.changed[i] = at;
            }
         }
      }
      this.alive = next;
      this.generation++;
      int hash = Arrays.hashCode(next);
      boolean repeats = false;
      for (int h : this.remembered) {
         repeats |= h == hash;
      }
      this.remembered[this.generation % REMEMBERED] = hash;
      // Hardly any births, or a nearly empty board, counts as quiet.
      this.quiet = births <= Math.max(3, n / 300) || population < n / 30 ? this.quiet + 1 : 0;
      if (repeats || this.quiet >= QUIET_GENERATIONS) {
         this.sow(at);
      }
      // Music (M): every other generation a music box note, higher the nearer the top the births were.
      if (births > 0 && this.generation % 2 == 0) {
         Music.ring(Music.BEADS, 1 - (rowSum / births + 0.5) / this.rows, 0.3 + 0.4 * Math.min(1, births / (n * 0.02)));
      }
   }

   private static int count(boolean[] a, int... cells) {
      int k = 0;
      for (int i : cells) {
         k += a[i] ? 1 : 0;
      }
      return k;
   }

   /** New life on a settled board: three R-pentominoes, each turned a random way, at random places. */
   private void sow(double at) {
      for (int s = 0; s < 3; s++) {
         int c0 = this.random.nextInt(this.columns);
         int r0 = this.random.nextInt(this.rows);
         boolean flipX = this.random.nextBoolean();
         boolean flipY = this.random.nextBoolean();
         boolean swap = this.random.nextBoolean();
         for (int[] p : SEED) {
            int dx = flipX ? 2 - p[0] : p[0];
            int dy = flipY ? 2 - p[1] : p[1];
            this.bear(c0 + (swap ? dy : dx), r0 + (swap ? dx : dy), at);
         }
      }
      this.quiet = 0;
      Arrays.fill(this.remembered, 0);
      this.sown++;
   }

   /** Makes the bead at column c, row r (wrapped round) alive, springing in now, if it is not already. */
   void bear(int c, int r, double at) {
      int i = Math.floorMod(r, this.rows) * this.columns + Math.floorMod(c, this.columns);
      if (!this.alive[i]) {
         this.alive[i] = true;
         this.age[i] = 0;
         this.changed[i] = at;
      }
   }

   /** Play (T): held down, the pointer draws living beads along its path (a plus five beads wide), which join in at once. */
   @Override
   public void touch(Point at, boolean down) {
      if (at == null || !down) {
         this.drawing = null;
         return;
      }
      Point from = this.drawing == null ? at : this.drawing;
      double d = from.distance(at);
      int steps = Math.max(1, (int)Math.ceil(d / (this.cell / 2.0)));
      for (int s = 0; s <= steps; s++) {
         double x = from.x + (at.x - from.x) * s / (double)steps;
         double y = from.y + (at.y - from.y) * s / (double)steps;
         int c = (int)Math.floor((x - this.left) / this.cell);
         int r = (int)Math.floor((y - this.top) / this.cell);
         this.bear(c, r, this.clock);
         this.bear(c - 1, r, this.clock);
         this.bear(c + 1, r, this.clock);
         this.bear(c, r - 1, this.clock);
         this.bear(c, r + 1, this.clock);
      }
      this.quiet = 0;
      this.drawing = new Point(at.x, at.y);
   }

   /** An empty board (the self-check builds its own patterns on it). */
   void clear() {
      Arrays.fill(this.alive, false);
   }

   int columns() {
      return this.columns;
   }

   boolean alive(int c, int r) {
      return this.alive[Math.floorMod(r, this.rows) * this.columns + Math.floorMod(c, this.columns)];
   }

   int population() {
      int k = 0;
      for (boolean a : this.alive) {
         k += a ? 1 : 0;
      }
      return k;
   }

   int generation() {
      return this.generation;
   }

   @Override
   public int count() {
      return this.generation;
   }

   @Override
   public String tally(int n) {
      return Saver.of(n, "generation");
   }

   int sown() {
      return this.sown;
   }

   int cells() {
      return this.alive.length;
   }

   /** Whether the bead under screen point (x, y) is alive. */
   boolean aliveAt(int x, int y) {
      return this.alive((int)Math.floor((x - this.left) / (double)this.cell), (int)Math.floor((y - this.top) / (double)this.cell));
   }

   @Override
   public void paint(Graphics2D g) {
      boolean calm = Main.calm();
      for (int i = 0; i < this.alive.length; i++) {
         double u = this.clock - this.changed[i];
         double grown;
         if (this.alive[i]) {
            grown = Tiles.springIn(Math.min(1, u / IN_MILLIS), calm);
         } else if (u < OUT_MILLIS) {
            double v = u / OUT_MILLIS;
            grown = 1 - v * v;
         } else {
            continue;
         }
         int t = (int)Math.round(this.cell * 0.92 * grown);
         if (t <= 0) {
            continue;
         }
         int x = this.left + i % this.columns * this.cell + (this.cell - t) / 2;
         int y = this.top + i / this.columns * this.cell + (this.cell - t) / 2;
         Tiles.bead(g, SHADES[Math.min(SHADES.length - 1, (int)Math.round(Math.sqrt(this.age[i]) * 2.4))], x, y, t, false);
      }
   }
}
