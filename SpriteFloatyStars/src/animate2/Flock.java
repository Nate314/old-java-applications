package animate2;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Stroke;
import java.util.Arrays;

/**
 * Mode 5, Flock: a murmuration. Every star is a bird that steers by the birds round it: it turns the way they are
 * heading, closes in on them and keeps out of their way, so the sky folds into flocks that wheel as one. Birds swerve
 * from a moving pointer and from the hawk ({@code K}), and the swerve runs through the flock as a ripple.
 * Headings are on screen (x and y both growing); {@link StarField} moves a Flock star left by its velocityX.
 */
final class Flock {
   /** A turn toward the neighbours' heading, their middle, and away from any too close, per step. */
   private static final double ALIGN = 0.025;
   private static final double COHERE = 0.0004;
   private static final double SEPARATE = 0.05;
   private static final double FEAR = 0.22;
   private static final double WANDER = 0.012;
   /** A frightened pointer counts for this long after it last moved; a pointer left still is a perch, not a hawk. */
   private static final double POINTER_SCARES_SECONDS = 1.5;
   private static final double HAWK_SPEED_SHARE = 1.45;
   private static final double HAWK_TURN = 0.035;
   private static final double HAWK_RETARGET_SECONDS = 3.0;

   private final StarField field;
   private boolean hawk;
   private double hawkX;
   private double hawkY;
   private double hawkHeadingX;
   private double hawkHeadingY;
   private int hawkTarget;
   private double hawkTargetAt;
   private int[] cellHead = new int[0];
   private int[] next = new int[0];

   Flock(StarField field) {
      this.field = field;
   }

   /** The hawk flies off: a new Flock starts without one. */
   void reset() {
      this.hawk = false;
   }

   /** Px per step a bird keeps to: slower in a small sky, so a tile's flock does not blur. */
   double cruise() {
      return Math.max(0.45, Math.min(1.0, Math.min(this.field.fieldWidth(), this.field.fieldHeight()) / 700.0));
   }

   /** Birds keep this far apart. */
   double spacing() {
      return Math.max(5.0, this.field.starSize() * 0.6);
   }

   /** A bird sees the birds this near. */
   double sight() {
      return this.spacing() * 3.5;
   }

   /** Birds swerve from the pointer and the hawk inside this distance. */
   double fearRadius() {
      return Math.max(30.0, this.spacing() * 8.0);
   }

   /** A new bird heads off any way at the cruising speed. */
   void launch(int star) {
      double angle = Math.random() * 2.0 * Math.PI;
      this.setHeading(star, Math.cos(angle) * this.cruise(), Math.sin(angle) * this.cruise());
   }

   double headingX(int star) {
      return -this.field.velocityX(star);
   }

   double headingY(int star) {
      return this.field.velocityY(star);
   }

   private void setHeading(int star, double headingX, double headingY) {
      this.field.setVelocity(star, -headingX, headingY);
   }

   boolean hawk() {
      return this.hawk;
   }

   double hawkX() {
      return this.hawkX;
   }

   double hawkY() {
      return this.hawkY;
   }

   /** K: a hawk sweeps in from the left edge and hunts the flock, or flies off. */
   void toggleHawk() {
      this.hawk = !this.hawk;
      if (this.hawk) {
         this.hawkX = 0.0;
         this.hawkY = this.field.fieldHeight() * (0.2 + 0.6 * Math.random());
         this.hawkHeadingX = this.cruise() * HAWK_SPEED_SHARE;
         this.hawkHeadingY = 0.0;
         this.hawkTargetAt = Double.NEGATIVE_INFINITY;
      }
   }

   /** Every bird turns by its neighbours (found through a grid of cells one sight across) and away from danger. */
   void steer(double steps) {
      int count = this.field.starCount;
      double sight = this.sight();
      double spacing = this.spacing();
      double fear = this.fearRadius();
      double cruise = this.cruise();
      int columns = Math.max(1, (int)Math.ceil(this.field.fieldWidth() / sight));
      int rows = Math.max(1, (int)Math.ceil(this.field.fieldHeight() / sight));
      if (this.cellHead.length < columns * rows) {
         this.cellHead = new int[columns * rows];
      }
      Arrays.fill(this.cellHead, 0, columns * rows, -1);
      if (this.next.length < count) {
         this.next = new int[count];
      }
      for (int star = 0; star < count; star++) {
         int cell = this.cell(star, sight, columns, rows);
         this.next[star] = this.cellHead[cell];
         this.cellHead[cell] = star;
      }
      boolean pointer = this.field.pointerMoving(POINTER_SCARES_SECONDS);
      if (this.hawk) {
         this.moveHawk(steps, cruise);
      }
      double rate = Math.min(4.0, steps); // after a stall, no bird turns more than a few steps' worth at once
      for (int star = 0; star < count; star++) {
         double x = this.field.centerX(star);
         double y = this.field.centerY(star);
         double headingX = this.headingX(star);
         double headingY = this.headingY(star);
         double sumHeadingX = 0.0;
         double sumHeadingY = 0.0;
         double sumX = 0.0;
         double sumY = 0.0;
         double awayX = 0.0;
         double awayY = 0.0;
         int seen = 0;
         int column = Math.max(0, Math.min(columns - 1, (int)(x / sight)));
         int row = Math.max(0, Math.min(rows - 1, (int)(y / sight)));
         for (int c = Math.max(0, column - 1); c <= Math.min(columns - 1, column + 1); c++) {
            for (int r = Math.max(0, row - 1); r <= Math.min(rows - 1, row + 1); r++) {
               for (int other = this.cellHead[r * columns + c]; other >= 0; other = this.next[other]) {
                  double dx = this.field.centerX(other) - x;
                  double dy = this.field.centerY(other) - y;
                  double distance = Math.hypot(dx, dy);
                  if (other == star || distance >= sight) {
                     continue;
                  }
                  seen++;
                  sumHeadingX += this.headingX(other);
                  sumHeadingY += this.headingY(other);
                  sumX += dx;
                  sumY += dy;
                  if (distance < spacing && distance > 0.01) {
                     awayX -= dx / distance * (1.0 - distance / spacing);
                     awayY -= dy / distance * (1.0 - distance / spacing);
                  }
               }
            }
         }
         double turnX = (Math.random() - 0.5) * WANDER;
         double turnY = (Math.random() - 0.5) * WANDER;
         if (seen > 0) {
            turnX += (sumHeadingX / seen - headingX) * ALIGN + sumX / seen * COHERE + awayX * SEPARATE;
            turnY += (sumHeadingY / seen - headingY) * ALIGN + sumY / seen * COHERE + awayY * SEPARATE;
         }
         if (pointer) {
            turnX += this.flee(x, y, this.field.pointerX(), this.field.pointerY(), fear, true);
            turnY += this.flee(x, y, this.field.pointerX(), this.field.pointerY(), fear, false);
         }
         if (this.hawk) {
            turnX += this.flee(x, y, this.hawkX, this.hawkY, fear, true);
            turnY += this.flee(x, y, this.hawkX, this.hawkY, fear, false);
         }
         headingX += turnX * rate;
         headingY += turnY * rate;
         // Each bird eases back to the cruising speed; a frightened one may dash at up to twice it.
         double speed = Math.max(0.01, Math.hypot(headingX, headingY));
         double eased = speed + (cruise - speed) * Math.min(1.0, 0.04 * steps);
         eased = Math.min(cruise * 2.0, eased);
         this.setHeading(star, headingX / speed * eased, headingY / speed * eased);
      }
   }

   private int cell(int star, double sight, int columns, int rows) {
      int column = Math.max(0, Math.min(columns - 1, (int)(this.field.centerX(star) / sight)));
      int row = Math.max(0, Math.min(rows - 1, (int)(this.field.centerY(star) / sight)));
      return row * columns + column;
   }

   /** The turn away from danger at (fromX, fromY) along x (or y): hardest close by, none past {@code fear}. */
   private double flee(double x, double y, double fromX, double fromY, double fear, boolean alongX) {
      double dx = x - fromX;
      double dy = y - fromY;
      double distance = Math.hypot(dx, dy);
      if (distance >= fear || distance < 0.01) {
         return 0.0;
      }
      return (alongX ? dx : dy) / distance * FEAR * (1.0 - distance / fear);
   }

   /** The hawk turns toward its quarry (a new one every few seconds) and wraps round the edges as the birds do. */
   private void moveHawk(double steps, double cruise) {
      int count = this.field.starCount;
      if (count > 0 && (this.field.clock() - this.hawkTargetAt > HAWK_RETARGET_SECONDS || this.hawkTarget >= count)) {
         this.hawkTarget = (int)(Math.random() * count);
         this.hawkTargetAt = this.field.clock();
      }
      double speed = cruise * HAWK_SPEED_SHARE;
      if (count > 0) {
         double dx = this.field.centerX(this.hawkTarget) - this.hawkX;
         double dy = this.field.centerY(this.hawkTarget) - this.hawkY;
         double distance = Math.max(0.01, Math.hypot(dx, dy));
         double turn = Math.min(1.0, HAWK_TURN * steps);
         this.hawkHeadingX += (dx / distance * speed - this.hawkHeadingX) * turn;
         this.hawkHeadingY += (dy / distance * speed - this.hawkHeadingY) * turn;
      }
      double now = Math.max(0.01, Math.hypot(this.hawkHeadingX, this.hawkHeadingY));
      this.hawkHeadingX *= speed / now;
      this.hawkHeadingY *= speed / now;
      this.hawkX = wrap(this.hawkX + this.hawkHeadingX * steps, this.field.fieldWidth());
      this.hawkY = wrap(this.hawkY + this.hawkHeadingY * steps, this.field.fieldHeight());
   }

   private static double wrap(double value, int size) {
      return size <= 0 ? value : ((value % size) + size) % size;
   }

   /** Each bird as a short white streak along its heading, its head the brightest end. */
   void drawStars(Graphics2D g2) {
      double length = Math.max(3.0, this.field.starSize() * 0.65);
      float width = (float)Math.max(1.5, this.field.starSize() / 6.0);
      Stroke before = g2.getStroke();
      g2.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
      g2.setColor(Color.white);
      for (int star = 0; star < this.field.starCount; star++) {
         double x = this.field.centerX(star);
         double y = this.field.centerY(star);
         double headingX = this.headingX(star);
         double headingY = this.headingY(star);
         double speed = Math.max(0.01, Math.hypot(headingX, headingY));
         g2.drawLine((int)x, (int)y, (int)(x - headingX / speed * length), (int)(y - headingY / speed * length));
      }
      g2.setStroke(before);
   }

   /** The hawk: a dark bird of prey with swept wings, edged in gold so it shows on the blue. */
   void drawHawk(Graphics2D g2) {
      if (!this.hawk) {
         return;
      }
      double size = Math.max(18.0, this.field.starSize() * 1.6);
      double speed = Math.max(0.01, Math.hypot(this.hawkHeadingX, this.hawkHeadingY));
      double forwardX = this.hawkHeadingX / speed;
      double forwardY = this.hawkHeadingY / speed;
      // Points of the shape along (forward, side): beak, wingtip, tail notch, other wingtip.
      double[][] shape = {{0.9, 0.0}, {-0.5, -1.0}, {-0.15, 0.0}, {-0.5, 1.0}};
      int[] xs = new int[shape.length];
      int[] ys = new int[shape.length];
      for (int i = 0; i < shape.length; i++) {
         xs[i] = (int)(this.hawkX + (shape[i][0] * forwardX - shape[i][1] * forwardY) * size);
         ys[i] = (int)(this.hawkY + (shape[i][0] * forwardY + shape[i][1] * forwardX) * size);
      }
      g2.setColor(new Color(24, 16, 36));
      g2.fillPolygon(xs, ys, shape.length);
      g2.setColor(new Color(255, 214, 90));
      g2.drawPolygon(xs, ys, shape.length);
   }
}
