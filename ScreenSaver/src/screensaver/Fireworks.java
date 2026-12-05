package screensaver;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Point;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * A fireworks show over a city at night: rockets climb from behind the rooftops with a trail of embers and burst at
 * the top of their climb into a ball of sparks, a tilted ring or a drooping gold willow, lighting the sky as they go.
 * Every 30 seconds of the show there is a finale of eight at once.
 */
class Fireworks implements Saver {
   static final int PEONY = 0, RING = 1, WILLOW = 2;
   /** Sparks alive at once at most, so a finale never piles up. */
   static final int MAX_SPARKS = 1400;
   /** The first finale comes this far into the show (before a cycling saver hands over at 30 s), then every 30 s. */
   static final double FINALE_AT = 20_000;
   static final double FINALE_EVERY = 30_000;
   static final int FINALE_ROCKETS = 8;
   /** Play (T): held down, another rocket goes up toward the pointer this often. */
   static final double VOLLEY_MILLIS = 300;

   /** A rocket climbing to burst at the top of its climb. */
   static final class Rocket {
      double x, y, vx, vy;
      final int type;
      final Color color;
      final Color second;
      double sinceEmber;

      Rocket(double x, double y, double vx, double vy, int type, Color color, Color second) {
         this.x = x;
         this.y = y;
         this.vx = vx;
         this.vy = vy;
         this.type = type;
         this.color = color;
         this.second = second;
      }
   }

   /** A spark or an ember: falls slowly, slows in the air and fades out over its life. */
   static final class Spark {
      double x, y, vx, vy, age;
      final double life;
      final Color color;
      /** How long a streak it draws behind it, in milliseconds of its motion: willow sparks hang in long trails. */
      final double streak;

      Spark(double x, double y, double vx, double vy, double life, Color color, double streak) {
         this.x = x;
         this.y = y;
         this.vx = vx;
         this.vy = vy;
         this.life = life;
         this.color = color;
         this.streak = streak;
      }
   }

   private final List<Rocket> rockets = new ArrayList<>();
   private final List<Spark> sparks = new ArrayList<>();
   private int width;
   private int height;
   private Random random;
   /** Pixels per millisecond squared: a rocket aimed at the top third climbs for about 1.3 s. */
   private double gravity;
   private double untilLaunch;
   private double showClock;
   private double nextFinale;
   private int finaleLeft;
   private double untilFinaleRocket;
   private int bursts;
   /** The sky lit by the last burst: how brightly (fading from 1) and in what color. */
   private double flash;
   private Color flashColor = Color.WHITE;
   /** The rooftops: {left, width, top} each, and the lit windows {x, y}. */
   private final List<int[]> roofs = new ArrayList<>();
   private final List<int[]> windows = new ArrayList<>();
   private final List<int[]> stars = new ArrayList<>();
   /** Play (T): the pointer, and whether it is held down. */
   private Point pointer;
   private boolean down;
   private double untilVolley;

   @Override
   public String name() {
      return "Fireworks";
   }

   @Override
   public void reset(int width, int height, Random random) {
      this.width = width;
      this.height = height;
      this.random = random;
      this.gravity = height / 1.2e6;
      this.rockets.clear();
      this.sparks.clear();
      this.untilLaunch = 300;
      this.showClock = 0;
      this.nextFinale = FINALE_AT;
      this.finaleLeft = 0;
      this.bursts = 0;
      this.flash = 0;
      this.pointer = null;
      this.down = false;
      this.roofs.clear();
      this.windows.clear();
      this.stars.clear();
      int unit = Math.max(4, height / 90);
      for (int x = -random.nextInt(40); x < width; ) {
         int w = (int)(width * (0.03 + random.nextDouble() * 0.05)) + unit * 2;
         int top = height - (int)(height * (0.04 + random.nextDouble() * random.nextDouble() * 0.14)) - unit;
         this.roofs.add(new int[] {x, w, top});
         for (int wy = top + unit; wy < height - unit; wy += unit * 2) {
            for (int wx = x + unit; wx < x + w - unit; wx += unit * 2) {
               if (random.nextInt(7) == 0) {
                  this.windows.add(new int[] {wx, wy});
               }
            }
         }
         x += w;
      }
      for (int i = 0; i < 90; i++) {
         this.stars.add(new int[] {random.nextInt(Math.max(1, width)), random.nextInt(Math.max(1, height * 3 / 4))});
      }
   }

   /** The highest rooftop line, where the sky ends. */
   private double skyline() {
      return this.height * 0.82;
   }

   @Override
   public void touch(Point at, boolean down) {
      if (at != null && down && !this.down) {
         this.launchAt(at.x, at.y);
         this.untilVolley = VOLLEY_MILLIS;
      }
      this.pointer = at;
      this.down = at != null && down;
   }

   /** A rocket that bursts at (tx, ty), sent up from the rooftops below it. */
   void launchAt(double tx, double ty) {
      ty = Math.max(this.height * 0.08, Math.min(this.skyline() - this.height * 0.08, ty));
      double x = tx + (this.random.nextDouble() - 0.5) * this.width * 0.2;
      x = Math.max(this.width * 0.04, Math.min(this.width * 0.96, x));
      double vy = -Math.sqrt(2 * this.gravity * (this.height - ty));
      double climb = -vy / this.gravity;
      Color color = Color.getHSBColor(this.random.nextFloat(), 0.55f + this.random.nextFloat() * 0.35f, 1f);
      int type = this.random.nextInt(5);
      type = type < 3 ? PEONY : type == 3 ? RING : WILLOW;
      Color second = this.random.nextBoolean() ? color : Color.getHSBColor(this.random.nextFloat(), 0.6f, 1f);
      this.rockets.add(new Rocket(x, this.height, (tx - x) / climb, vy, type, color, second));
   }

   /** A rocket to a random spot in the upper sky. */
   private void launch() {
      this.launchAt(this.width * (0.12 + this.random.nextDouble() * 0.76), this.height * (0.12 + this.random.nextDouble() * 0.35));
   }

   @Override
   public void tick(double millis) {
      this.showClock += millis;
      this.flash = Math.max(0, this.flash - millis / 600);
      this.untilLaunch -= millis;
      if (this.untilLaunch <= 0) {
         this.launch();
         if (this.random.nextInt(4) == 0) {
            this.launch();
         }
         this.untilLaunch = 700 + this.random.nextDouble() * 1100;
      }
      if (this.showClock >= this.nextFinale) {
         this.nextFinale += FINALE_EVERY;
         this.finaleLeft = FINALE_ROCKETS;
         this.untilFinaleRocket = 0;
      }
      if (this.finaleLeft > 0) {
         this.untilFinaleRocket -= millis;
         while (this.finaleLeft > 0 && this.untilFinaleRocket <= 0) {
            this.launch();
            this.finaleLeft--;
            this.untilFinaleRocket += 160;
         }
      }
      if (this.down && this.pointer != null) {
         this.untilVolley -= millis;
         if (this.untilVolley <= 0) {
            this.launchAt(this.pointer.x + (this.random.nextDouble() - 0.5) * this.height * 0.12, this.pointer.y);
            this.untilVolley = VOLLEY_MILLIS;
         }
      }
      // Ticked in small steps, so a fast speed (or a long first tick) climbs and falls the same way.
      for (double left = millis; left > 0; left -= 20) {
         this.step(Math.min(20, left));
      }
   }

   private void step(double ms) {
      for (Iterator<Rocket> it = this.rockets.iterator(); it.hasNext(); ) {
         Rocket r = it.next();
         r.x += r.vx * ms;
         r.y += r.vy * ms;
         r.vy += this.gravity * ms;
         r.sinceEmber += ms;
         if (r.sinceEmber >= 25 && this.sparks.size() < MAX_SPARKS) {
            r.sinceEmber = 0;
            this.sparks.add(new Spark(r.x, r.y, (this.random.nextDouble() - 0.5) * 0.02, 0.02, 350 + this.random.nextDouble() * 250,
               new Color(255, 190, 110), 0));
         }
         if (r.vy >= 0) {
            it.remove();
            this.burst(r);
         }
      }
      double drag = Math.exp(-ms / 900);
      for (Iterator<Spark> it = this.sparks.iterator(); it.hasNext(); ) {
         Spark s = it.next();
         s.age += ms;
         if (s.age >= s.life) {
            it.remove();
            continue;
         }
         s.vx *= drag;
         s.vy = s.vy * drag + this.gravity * 0.3 * ms;
         s.x += s.vx * ms;
         s.y += s.vy * ms;
      }
   }

   /** The rocket bursts: its sparks fly out, the sky lights up, and with the music on it booms, higher further up. */
   private void burst(Rocket r) {
      this.bursts++;
      this.flash = 1;
      this.flashColor = r.color;
      Music.ring(Music.FIREWORKS, 1 - r.y / this.skyline(), r.type == WILLOW ? 0.4 : 0.55);
      int count = Math.min(MAX_SPARKS - this.sparks.size(), r.type == RING ? 40 : 70);
      double speed = this.height * (r.type == WILLOW ? 0.00026 : 0.00036);
      double tilt = 0.35 + this.random.nextDouble() * 0.5;
      double turn = this.random.nextDouble() * Math.PI;
      for (int i = 0; i < count; i++) {
         double vx;
         double vy;
         if (r.type == RING) {
            double a = 2 * Math.PI * i / count;
            vx = Math.cos(a) * speed;
            vy = Math.sin(a) * speed * tilt;
            double c = Math.cos(turn) * 0.3;
            vx += vy * c;
         } else {
            // A point on a sphere, seen from the side: the ball is fuller in the middle, as a real one looks.
            double z = this.random.nextDouble() * 2 - 1;
            double a = this.random.nextDouble() * 2 * Math.PI;
            double rim = Math.sqrt(1 - z * z);
            double s = speed * (0.85 + this.random.nextDouble() * 0.15);
            vx = Math.cos(a) * rim * s;
            vy = Math.sin(a) * rim * s;
         }
         Color color = r.type == WILLOW ? new Color(255, 200, 90) : i % 2 == 0 ? r.color : r.second;
         double life = r.type == WILLOW ? 2600 + this.random.nextDouble() * 900 : 1300 + this.random.nextDouble() * 700;
         this.sparks.add(new Spark(r.x, r.y, vx, vy, life, color, r.type == WILLOW ? 220 : 45));
      }
   }

   @Override
   public void paint(Graphics2D g) {
      // The night sky, a little lighter toward the horizon, and lit for a moment by each burst.
      int bands = 8;
      for (int i = 0; i < bands; i++) {
         int top = this.height * i / bands;
         g.setColor(new Color(4 + i * 2, 5 + i * 2, 18 + i * 3));
         g.fillRect(0, top, this.width, this.height * (i + 1) / bands - top);
      }
      if (this.flash > 0) {
         Color c = this.flashColor;
         g.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), (int)(28 * this.flash)));
         g.fillRect(0, 0, this.width, this.height);
      }
      g.setColor(new Color(150, 160, 190));
      for (int[] s : this.stars) {
         g.fillRect(s[0], s[1], 1, 1);
      }
      float unit = Math.max(1f, this.height / 540f);
      g.setStroke(new BasicStroke(unit * 1.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
      float head = unit * 2.6f;
      for (Spark s : this.sparks) {
         double left = 1 - s.age / s.life;
         int alpha = (int)(255 * Math.min(1, left * 1.6));
         Color c = s.color;
         g.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.max(0, alpha)));
         double tail = Math.max(s.streak, 12);
         g.drawLine((int)(s.x - s.vx * tail), (int)(s.y - s.vy * tail), (int)s.x, (int)s.y);
         if (s.streak > 0 && left > 0.4) {
            // A young spark's head burns white hot.
            g.setColor(new Color((c.getRed() + 255) / 2, (c.getGreen() + 255) / 2, (c.getBlue() + 255) / 2, alpha));
            g.fillOval((int)(s.x - head / 2), (int)(s.y - head / 2), (int)head, (int)head);
         }
      }
      g.setStroke(new BasicStroke(unit * 2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
      g.setColor(new Color(255, 235, 200));
      for (Rocket r : this.rockets) {
         g.drawLine((int)(r.x - r.vx * 30), (int)(r.y - r.vy * 30), (int)r.x, (int)r.y);
      }
      g.setStroke(new BasicStroke(1));
      // The city in front, its rooftops catching a little of each burst's light.
      Color c = this.flashColor;
      double lit = this.flash * 0.12;
      g.setColor(new Color((int)(8 + c.getRed() * lit), (int)(9 + c.getGreen() * lit), (int)(16 + c.getBlue() * lit)));
      for (int[] roof : this.roofs) {
         g.fillRect(roof[0], roof[2], roof[1], this.height - roof[2]);
      }
      int size = Math.max(2, this.height / 180);
      g.setColor(new Color(255, 205, 120, 190));
      for (int[] w : this.windows) {
         g.fillRect(w[0], w[1], size, size);
      }
   }

   int rocketCount() {
      return this.rockets.size();
   }

   int sparkCount() {
      return this.sparks.size();
   }

   int bursts() {
      return this.bursts;
   }

   @Override
   public int count() {
      return this.bursts;
   }

   @Override
   public String tally(int n) {
      return Saver.of(n, "firework");
   }
}
