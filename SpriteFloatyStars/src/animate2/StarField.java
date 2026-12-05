package animate2;

import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.swing.Timer;

public final class StarField extends Component {
   /** Movement per star per step was tuned for an uncapped repaint loop; this many steps per second keeps a similar pace. */
   private static final double STEPS_PER_SECOND = 200.0;
   /** The five original modes, by the names Star Catcher gives the nights flown over them, then Orbits and Sky writing. */
   static final String[] MODE_NAMES = {"Drift", "Burst", "Compass", "Confetti", "Flock", "Orbits", "Sky writing"};
   /** Mode 5: the stars flock as a murmuration (see {@link Flock}). */
   static final int FLOCK = 4;
   /** Mode 6: the stars circle suns the visitor places (see {@link Orbits}). */
   static final int ORBITS = 5;
   /** Mode 7: the stars spell a message the visitor types (see {@link SkyWriting}). */
   static final int SKY_WRITING = 6;
   /** Held down, the pointer pulls every star toward it this hard (px per step, per step). */
   private static final double PULL = 0.03;
   /** A kick from the pointer keeps this much of itself each step, so a flung star glides back to its own drift. */
   private static final double KICK_KEPT_PER_STEP = 0.985;
   /** While the pull lasts, kicks die away more slowly, so the stars swing through the pointer and swarm round it. */
   private static final double KICK_KEPT_PULLING = 0.996;
   /** A pointer resting on the field nudges the stars within this many px out of its way. */
   private static final double WAKE_RADIUS = 60.0;
   private static final double WAKE_PUSH = 0.08;
   /** A plain click bursts the stars near it this hard; letting go after holding FLING_FULL_SECONDS, FLING_MAX. */
   static final double BURST = 2.5;
   private static final double FLING_MAX = 6.0;
   private static final double FLING_FULL_SECONDS = 1.5;
   private static final double HINT_SECONDS = 9.0;
   private static final double BADGE_SECONDS = 1.6;
   /** Left alone, the buttons fade to this (of 255) rather than out, so a finger still finds them where they were. */
   static final int DOCK_GHOST = 70;
   private static final double RING_SECONDS = 0.5;
   /** With trails on, each frame lays this much (of 255) of the sky over the last, so a path fades in about a second. */
   private static final int TRAIL_FADE = 28;
   public int starCount;
   private int starSize = 20;
   private int fieldWidth;
   private int fieldHeight;
   private Dimension startSize;
   private double[] x;
   private double[] y;
   private double[] velocityX;
   private double[] velocityY;
   private int[] randomColorValues;
   /** Each star's push from the pointer, on top of its own velocity, in px per step; it dies away by itself. */
   private double[] kickX;
   private double[] kickY;
   private int mode = 2;
   private long lastTickNanos = System.nanoTime();
   /** Seconds the field has moved for; the pull, the hint, the mode badge and the burst ring are timed by it. */
   private double clock;
   private boolean pulling;
   private double pullStart;
   private double pressX;
   private double pressY;
   private boolean pointerOn;
   private double pointerMovedAt = Double.NEGATIVE_INFINITY;
   private double pointerX;
   private double pointerY;
   private boolean hintShown;
   private double hintShownAt;
   private double badgeAt = Double.NEGATIVE_INFINITY;
   private double ringAt = Double.NEGATIVE_INFINITY;
   private double ringX;
   private double ringY;
   private double ringRadius;
   /** T: each frame fades the last one instead of clearing it, so every star draws its path. */
   private boolean trails;
   private BufferedImage trailImage;
   /** C: near stars are joined by lines, so the sky draws its own constellations (see {@link Constellation}). */
   private boolean lines;
   private final Orbits orbits = new Orbits(this);
   private final Flock flock = new Flock(this);
   private final SkyWriting skyWriting;
   private final StarMusic music = new StarMusic();
   /** Moves the stars while the window is open; null for Star Catcher's sky. */
   private Timer timer;
   /** What the badge in the top left corner says: the mode's name after a change, or whether the music is on. */
   private String badge;
   /** The buttons along the bottom (see {@link SkyDock}): only in a stars' window, not on a tile or Star Catcher's sky. */
   private boolean docked;
   /** The buttons show from this time (the window opening, the pointer moving, a key) and fade HINT_SECONDS later. */
   private double dockShownAt;
   /** The buttons as last drawn: a press finds them where the visitor saw them. */
   private List<SkyDock.Chip> dockChips = new ArrayList<>();
   /** In the browser: the page's address, for the links Send (L) makes in Sky writing; null on the desktop. */
   private String page;
   /** Told after a key or a button changes the field, so the window's title can follow the mode. */
   private Runnable changed;

   public StarField(int mode, Dimension size, int starCount, int starSize) {
      this(mode, size, starCount, starSize, true);
   }

   /**
    * With {@code animate} false nothing moves until {@link #advance} is called and the pointer is not listened to
    * (Star Catcher draws it as its sky).
    */
   StarField(int mode, Dimension size, int starCount, int starSize, boolean animate) {
      this.mode = mode;
      this.starCount = starCount;
      this.starSize = starSize;
      this.startSize = size;
      this.fieldWidth = size.width;
      this.fieldHeight = size.height;
      this.x = new double[starCount];
      this.y = new double[starCount];
      this.velocityX = new double[starCount];
      this.velocityY = new double[starCount];
      this.randomColorValues = new int[starCount * 3];
      this.kickX = new double[starCount];
      this.kickY = new double[starCount];
      File home = new File(System.getProperty("user.home"));
      this.skyWriting = animate
         ? new SkyWriting(this, new File(home, ".spritefloatystars-message.txt"), new File(home, ".spritefloatystars-picture.txt"))
         : new SkyWriting(this, null, null);
      this.startOrbits();

      for (int star = 0; star < this.starCount; star++) {
         this.initStar(star);
      }

      if (animate) {
         this.dock();
         this.hintShown = true;
         this.showBadge(this.modeBadge());
         new StarHand(this);
         this.timer = new Timer(15, event -> this.tick());
         this.timer.start();
      }
   }

   private void initStar(int star) {
      this.kickX[star] = 0.0;
      this.kickY[star] = 0.0;
      if (this.mode == 0 || this.mode == 3 || this.mode == 4 || this.mode == SKY_WRITING) {
         this.x[star] = Math.random() * this.startSize.getWidth();
         this.y[star] = Math.random() * this.startSize.getHeight();
         if (this.mode == 3) {
            this.velocityX[star] = 2.0 * (Math.random() - 0.5);
            this.velocityY[star] = 2.0 * (Math.random() - 0.5);
         } else if (this.mode == FLOCK) {
            this.flock.launch(star);
         } else {
            this.velocityX[star] = Math.random();
            this.velocityY[star] = Math.random();
         }
      } else if (this.mode == ORBITS) {
         this.orbits.place(star, true);
      } else if (this.mode == 1 || this.mode == 2) {
         this.x[star] = this.startSize.getWidth() / 2.0 - (double)(this.starSize / 2);
         this.y[star] = this.startSize.getHeight() / 2.0 - (double)(this.starSize / 2);
         this.velocityX[star] = 2.0 * (Math.random() - 0.5);
         this.velocityY[star] = 2.0 * (Math.random() - 0.5);
      }

      for (int channel = 0; channel < 3; channel++) {
         this.randomColorValues[star * 3 + channel] = (int)(Math.random() * 255.0);
      }
   }

   /** Up arrow: adds a star, growing the arrays when needed. */
   public final void addStar() {
      if (this.starCount == this.x.length) {
         int capacity = Math.max(16, this.x.length * 2);
         this.x = Arrays.copyOf(this.x, capacity);
         this.y = Arrays.copyOf(this.y, capacity);
         this.velocityX = Arrays.copyOf(this.velocityX, capacity);
         this.velocityY = Arrays.copyOf(this.velocityY, capacity);
         this.randomColorValues = Arrays.copyOf(this.randomColorValues, capacity * 3);
         this.kickX = Arrays.copyOf(this.kickX, capacity);
         this.kickY = Arrays.copyOf(this.kickY, capacity);
      }
      this.initStar(this.starCount);
      this.starCount++;
   }

   /** Down arrow: removes the last star. */
   public final void removeStar() {
      if (this.starCount > 0) {
         this.starCount--;
      }
   }

   /**
    * Keys 1 to 7 and N: the stars start over in another mode (0 to 6), sized to the window as it is now. Orbits
    * starts with one sun in the middle, turns the trails on and shows its own help.
    */
   final void setMode(int mode) {
      this.mode = Math.floorMod(mode, MODE_NAMES.length);
      this.startSize = new Dimension(this.fieldWidth, this.fieldHeight);
      this.startOrbits();
      this.flock.reset();
      for (int star = 0; star < this.starCount; star++) {
         this.initStar(star);
      }
      this.showBadge(this.modeBadge());
   }

   private String modeBadge() {
      return "Mode " + (this.mode + 1) + ": " + MODE_NAMES[this.mode];
   }

   private void showBadge(String text) {
      this.badge = text;
      this.badgeAt = this.clock;
   }

   /** L: puts a link to this sky on the clipboard, to send to a friend. */
   private void send() {
      try {
         Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(this.skyLink()), null);
         this.showBadge("Link copied: send it to a friend");
      } catch (Exception e) {
         this.showBadge("Could not copy the link"); // headless, or the clipboard is busy
      }
   }

   /** The window has closed: the stars stop moving and any notes still ringing are let go. */
   final void stop() {
      if (this.timer != null) {
         this.timer.stop();
      }
      if (this.music.on()) {
         this.music.toggle();
      }
   }

   /** S: star music on or off (see {@link StarMusic}). */
   final void toggleMusic() {
      this.music.toggle();
      this.showBadge(this.music.on() ? "Star music on" : "Star music off");
   }

   final StarMusic music() {
      return this.music;
   }

   /** A star at its center (x, y) asks to ring the note {@code share} of the way up the scale. */
   final void ring(double share, double loudness, double x, double y) {
      this.music.ring(share, loudness, x, y, this.clock);
   }

   /** Orbits and Sky writing open on a dark sky with the trails on, and show their own help. */
   private void startOrbits() {
      if (this.mode == ORBITS || this.mode == SKY_WRITING) {
         if (this.mode == ORBITS) {
            this.orbits.reset();
         }
         this.trails = true;
         this.trailImage = null;
         this.hintShown = true;
         this.hintShownAt = this.clock;
      }
   }

   /** T: trails on or off, in any mode. */
   final void toggleTrails() {
      this.trails = !this.trails;
      this.trailImage = null;
   }

   final boolean trails() {
      return this.trails;
   }

   /** C: the constellation lines on or off, in any mode. */
   final void toggleLines() {
      this.lines = !this.lines;
      this.showBadge(this.lines ? "Constellations on" : "Constellations off");
   }

   final boolean lines() {
      return this.lines;
   }

   final Orbits orbits() {
      return this.orbits;
   }

   final SkyWriting skyWriting() {
      return this.skyWriting;
   }

   /** Sky writing moves a star by its center, keeping its velocity and kick. */
   final void moveStar(int star, double centerX, double centerY) {
      this.x[star] = centerX - this.starSize / 2.0;
      this.y[star] = centerY - this.starSize / 2.0;
   }

   final int fieldWidth() {
      return this.fieldWidth;
   }

   final int fieldHeight() {
      return this.fieldHeight;
   }

   final int starSize() {
      return this.starSize;
   }

   final double clock() {
      return this.clock;
   }

   /** Orbits keeps each star's place and velocity here, by its center, in px and px per step (x and y both growing). */
   final void setStar(int star, double centerX, double centerY, double velocityX, double velocityY) {
      this.x[star] = centerX - this.starSize / 2.0;
      this.y[star] = centerY - this.starSize / 2.0;
      this.velocityX[star] = velocityX;
      this.velocityY[star] = velocityY;
      this.kickX[star] = 0.0;
      this.kickY[star] = 0.0;
   }

   /** Flock turns a star by setting its velocity, keeping its place and kick. */
   final void setVelocity(int star, double velocityX, double velocityY) {
      this.velocityX[star] = velocityX;
      this.velocityY[star] = velocityY;
   }

   final Flock flock() {
      return this.flock;
   }

   final double pointerX() {
      return this.pointerX;
   }

   final double pointerY() {
      return this.pointerY;
   }

   /** The pointer is over the field, not pulling, and moved within the last {@code seconds}. */
   final boolean pointerMoving(double seconds) {
      return this.pointerOn && !this.pulling && this.clock - this.pointerMovedAt < seconds;
   }

   final double velocityX(int star) {
      return this.velocityX[star];
   }

   final double velocityY(int star) {
      return this.velocityY[star];
   }

   final int mode() {
      return this.mode;
   }

   /** H: shows or hides the two lines of controls along the bottom (they also fade by themselves). */
   final void toggleHint() {
      this.hintShown = !this.hintVisible();
      this.hintShownAt = this.clock;
   }

   final boolean hintVisible() {
      return this.hintShown && this.clock - this.hintShownAt < HINT_SECONDS;
   }

   /** The pointer is over the field at (x, y), or has left it. Moving it brings the buttons back. */
   final void pointer(double x, double y, boolean on) {
      this.pointerX = x;
      this.pointerY = y;
      this.pointerOn = on;
      if (on) {
         this.dockShownAt = this.clock;
         this.pointerMovedAt = this.clock;
      }
   }

   /** Gives the field its buttons along the bottom (a stars' window does this when it opens). */
   final void dock() {
      this.docked = true;
      this.dockShownAt = this.clock;
   }

   /** In the browser: the page's address, so Sky writing can Send a link to its sky. */
   final void linked(String page) {
      this.page = page;
   }

   /** Send (L) is offered: in the browser, in Sky writing, with something to send, not while writing or drawing. */
   final boolean canSend() {
      return this.page != null && this.mode == SKY_WRITING && !this.skyWriting.writing() && !this.skyWriting.drawing()
         && (this.skyWriting.hasDrawing() || !this.skyWriting.text().trim().isEmpty());
   }

   /** The link Send copies: whoever opens it sees this sky's message and picture. */
   final String skyLink() {
      return this.skyWriting.sky().link(this.page);
   }

   /** A friend's link opened the page: their sky takes this one's place, and the badge says whose it is. */
   final void receive(SkyLink sky) {
      this.skyWriting.receive(sky);
      this.showBadge("A sky sent to you");
   }

   final void onChange(Runnable changed) {
      this.changed = changed;
   }

   /** The key of the button drawn under (x, y), or -1. */
   final int dockKeyAt(int x, int y) {
      return SkyDock.keyAt(this.dockChips, x, y);
   }

   final List<SkyDock.Chip> dockChips() {
      return this.dockChips;
   }

   /** How strongly the buttons show, 0 to 255: a while after the pointer last moved they fade to a ghost, but not while writing. */
   final int dockAlpha() {
      if (!this.docked) {
         return 0;
      }
      return this.mode == SKY_WRITING && this.skyWriting.writing() ? 255 : Math.max(DOCK_GHOST, fade(HINT_SECONDS - (this.clock - this.dockShownAt)));
   }

   /**
    * A key pressed in a stars' window, or the button named by it: 1 to 7 (and the number pad), N, Left and Right
    * change the mode, Up and Down add or take away a star, Space bursts, T, S and H turn trails, music and help on or
    * off, C joins near stars with lines, in Flock K sends a hawk or calls it off, in Orbits G sets the suns dancing or stops them, and in Sky writing Enter starts and keeps a message (while writing, only Enter and Esc are keys here), D
    * turns Draw on or off, Z takes the last line drawn away and O turns Show on or off.
    */
   final void key(int key) {
      this.dockShownAt = this.clock;
      if (this.mode == SKY_WRITING && this.skyWriting.writing()) {
         if (key == KeyEvent.VK_ENTER || key == KeyEvent.VK_ESCAPE) {
            this.skyWriting.stopWriting();
         }
      } else if (key == KeyEvent.VK_ENTER && this.mode == SKY_WRITING) {
         this.skyWriting.startWriting();
      } else if (key == KeyEvent.VK_D && this.mode == SKY_WRITING) {
         this.skyWriting.toggleDrawing();
         this.hintShown = true; // the lines say what a drag does now
         this.hintShownAt = this.clock;
      } else if (key == KeyEvent.VK_Z && this.mode == SKY_WRITING) {
         this.skyWriting.undo();
      } else if (key == KeyEvent.VK_O && this.mode == SKY_WRITING) {
         this.skyWriting.toggleShow();
      } else if (key == KeyEvent.VK_L && this.canSend()) {
         this.send();
      } else if (key == KeyEvent.VK_K && this.mode == FLOCK) {
         this.flock.toggleHawk();
      } else if (key == KeyEvent.VK_G && this.mode == ORBITS) {
         this.orbits.toggleDance();
         this.showBadge(this.orbits.dancing() ? "The suns dance" : "The suns hold still");
      } else if (key == KeyEvent.VK_UP) {
         this.addStar();
      } else if (key == KeyEvent.VK_DOWN) {
         this.removeStar();
      } else if (key >= KeyEvent.VK_1 && key <= KeyEvent.VK_7) {
         this.setMode(key - KeyEvent.VK_1);
      } else if (key >= KeyEvent.VK_NUMPAD1 && key <= KeyEvent.VK_NUMPAD7) {
         this.setMode(key - KeyEvent.VK_NUMPAD1);
      } else if (key == KeyEvent.VK_N || key == KeyEvent.VK_RIGHT) {
         this.setMode(this.mode + 1);
      } else if (key == KeyEvent.VK_LEFT) {
         this.setMode(this.mode - 1);
      } else if (key == KeyEvent.VK_SPACE) {
         this.burstCenter();
      } else if (key == KeyEvent.VK_H) {
         this.toggleHint();
      } else if (key == KeyEvent.VK_T) {
         this.toggleTrails();
      } else if (key == KeyEvent.VK_S) {
         this.toggleMusic();
      } else if (key == KeyEvent.VK_C) {
         this.toggleLines();
      }
      if (this.changed != null) {
         this.changed.run();
      }
   }

   /** Pressed: from now on every star is drawn toward the pointer. */
   final void startPull(double x, double y) {
      this.pointer(x, y, true);
      this.pulling = true;
      this.pullStart = this.clock;
      this.pressX = x;
      this.pressY = y;
   }

   /**
    * Let go: the stars near the pointer burst away, harder the longer they were gathered. In Orbits a click (a
    * quick press that stayed put) places a sun there instead.
    */
   final void release(double x, double y) {
      if (!this.pulling) {
         return;
      }
      this.pulling = false;
      this.pointer(x, y, this.pointerOn);
      if (this.mode == ORBITS && this.clock - this.pullStart < Orbits.CLICK_SECONDS
         && Math.hypot(x - this.pressX, y - this.pressY) < Orbits.CLICK_SLOP) {
         this.orbits.addSun(x, y);
         return;
      }
      this.burst(x, y, this.flingStrength());
   }

   /** How hard letting go now would burst the stars: from a click's BURST up to FLING_MAX after a long hold. */
   final double flingStrength() {
      return BURST + (FLING_MAX - BURST) * this.held();
   }

   final boolean pulling() {
      return this.pulling;
   }

   /** How far the pull has charged the fling, 0 to 1. */
   private double held() {
      return Math.min(1.0, (this.clock - this.pullStart) / FLING_FULL_SECONDS);
   }

   /** Pushes the stars within reach of (x, y) straight away from it, hardest at the middle. */
   final void burst(double x, double y, double strength) {
      double reach = Math.max(200.0, 0.4 * Math.min(this.fieldWidth, this.fieldHeight));
      for (int star = 0; star < this.starCount; star++) {
         double dx = this.centerX(star) - x;
         double dy = this.centerY(star) - y;
         double distance = Math.hypot(dx, dy);
         if (distance >= reach) {
            continue;
         }
         if (distance < 0.5) { // right under the pointer: any way out
            double angle = Math.random() * 2.0 * Math.PI;
            dx = Math.cos(angle);
            dy = Math.sin(angle);
            distance = 1.0;
         }
         double push = strength * (1.0 - distance / reach) * (this.mode == ORBITS ? Orbits.BURST_SHARE : 1.0);
         this.kickX[star] += dx / distance * push;
         this.kickY[star] += dy / distance * push;
      }
      this.ringAt = this.clock;
      this.ringX = x;
      this.ringY = y;
      this.ringRadius = reach;
      this.music.burst(strength * (this.mode == ORBITS ? Orbits.BURST_SHARE : 1.0), x, y, this.clock);
   }

   /** Space: a burst from the middle of the field. */
   final void burstCenter() {
      this.burst(this.fieldWidth / 2.0, this.fieldHeight / 2.0, BURST + 1.5);
   }

   final double centerX(int star) {
      return this.x[star] + this.starSize / 2.0;
   }

   final double centerY(int star) {
      return this.y[star] + this.starSize / 2.0;
   }

   private void tick() {
      long now = System.nanoTime();
      // Cap the step so a stall (dragging the window, a GC pause) does not teleport the stars.
      double steps = Math.min(50.0, (now - this.lastTickNanos) / 1.0E9 * STEPS_PER_SECOND);
      this.lastTickNanos = now;
      if (this.getWidth() > 0) {
         this.fieldWidth = this.getWidth();
         this.fieldHeight = this.getHeight();
      }
      this.move(steps);
      this.repaint();
   }

   /** Moves the stars on by {@code seconds} in a field of the given size, without a timer or repaint. */
   final void advance(double seconds, int width, int height) {
      this.fieldWidth = width;
      this.fieldHeight = height;
      this.move(Math.min(50.0, seconds * STEPS_PER_SECOND));
   }

   private void move(double steps) {
      this.clock += steps / STEPS_PER_SECOND;
      this.music.update(this.clock);
      if (this.mode == FLOCK) {
         this.flock.steer(steps);
      }

      this.pushByPointer(steps);
      if (this.mode == ORBITS) {
         this.orbits.move(steps);
         return;
      }
      if (this.mode == SKY_WRITING) {
         this.skyWriting.move(steps);
         return;
      }
      for (int star = 0; star < this.starCount; star++) {
         if (this.mode == 0 || this.mode == 4) {
            this.x[star] = this.x[star] - this.velocityX[star] * steps;
            this.y[star] = this.y[star] + this.velocityY[star] * steps;
            // The drift only goes left and down; a kick can carry a star off any edge, and it wraps there too.
            if (this.x[star] < (double)(0 - this.starSize)) {
               this.x[star] = this.x[star] + (double)(this.fieldWidth + 2 * this.starSize);
               this.edgeNote(star, false, 0.5);
            } else if (this.x[star] > (double)(this.fieldWidth + this.starSize)) {
               this.x[star] = this.x[star] - (double)(this.fieldWidth + 2 * this.starSize);
               this.edgeNote(star, false, 0.5);
            }
            if (this.y[star] > (double)(this.fieldHeight + this.starSize)) {
               this.y[star] = this.y[star] - (double)(this.fieldHeight + 2 * this.starSize);
               this.edgeNote(star, true, 0.5);
            } else if (this.y[star] < (double)(0 - this.starSize)) {
               this.y[star] = this.y[star] + (double)(this.fieldHeight + 2 * this.starSize);
               this.edgeNote(star, true, 0.5);
            }
         } else {
            this.x[star] = this.x[star] - this.velocityX[star] * steps;
            this.y[star] = this.y[star] - this.velocityY[star] * steps;
            // Bounce by heading back inside, so a star never sticks to an edge by flipping every frame.
            // A kick bounces off the edges too, losing some of itself.
            double headingX = this.velocityX[star];
            double headingY = this.velocityY[star];
            if (this.x[star] < 0) {
               this.velocityX[star] = Math.abs(this.velocityX[star]) * -1.0;
               this.kickX[star] = Math.abs(this.kickX[star]) * 0.7;
            } else if (this.x[star] > this.fieldWidth - this.starSize) {
               this.velocityX[star] = Math.abs(this.velocityX[star]);
               this.kickX[star] = Math.abs(this.kickX[star]) * -0.7;
            }
            if (this.y[star] > this.fieldHeight - this.starSize) {
               this.velocityY[star] = Math.abs(this.velocityY[star]);
               this.kickY[star] = Math.abs(this.kickY[star]) * -0.7;
            } else if (this.y[star] < 0) {
               this.velocityY[star] = Math.abs(this.velocityY[star]) * -1.0;
               this.kickY[star] = Math.abs(this.kickY[star]) * 0.7;
            }
            // A bounce is a turn of heading (a star still past the edge after one is already on its way back).
            double speed = Math.min(1.0, Math.hypot(headingX, headingY) / 1.4);
            if (headingX != this.velocityX[star]) {
               this.edgeNote(star, false, speed);
            } else if (headingY != this.velocityY[star]) {
               this.edgeNote(star, true, speed);
            }
         }
      }
   }

   /**
    * A star meeting an edge rings the note for its place along it: higher toward the top of a side edge, or toward
    * the right of the top and bottom edges.
    */
   private void edgeNote(int star, boolean topOrBottom, double loudness) {
      double x = Math.max(0, Math.min(this.fieldWidth, this.centerX(star)));
      double y = Math.max(0, Math.min(this.fieldHeight, this.centerY(star)));
      this.ring(topOrBottom ? x / Math.max(1, this.fieldWidth) : 1.0 - y / Math.max(1, this.fieldHeight), loudness, x, y);
   }

   /**
    * Held down, the pointer pulls every star toward it, and they swarm round it still jiggling with their own drift;
    * resting on the field, it nudges the nearest ones aside. Then each kick moves its star and dies away a little.
    */
   private void pushByPointer(double steps) {
      double kept = Math.pow(this.pulling ? KICK_KEPT_PULLING : KICK_KEPT_PER_STEP, steps);
      for (int star = 0; star < this.starCount; star++) {
         if (this.pulling || this.pointerOn) {
            double dx = this.pointerX - this.centerX(star);
            double dy = this.pointerY - this.centerY(star);
            double distance = Math.hypot(dx, dy);
            if (this.pulling) {
               if (distance > 1.0) {
                  this.kickX[star] += dx / distance * PULL * steps;
                  this.kickY[star] += dy / distance * PULL * steps;
               }
            } else if (distance < WAKE_RADIUS && distance > 0.5 && this.mode != FLOCK // Flock's birds swerve from a moving pointer themselves
               && !(this.mode == SKY_WRITING && this.skyWriting.drawing())) { // a pen leaves no wake, or the line's end would stay open
               double push = WAKE_PUSH * (1.0 - distance / WAKE_RADIUS) * steps;
               this.kickX[star] -= dx / distance * push;
               this.kickY[star] -= dy / distance * push;
            }
         }
         if (this.mode == ORBITS) { // a push changes a star's orbit for good, as it would in space
            this.velocityX[star] += this.kickX[star];
            this.velocityY[star] += this.kickY[star];
            this.kickX[star] = 0.0;
            this.kickY[star] = 0.0;
            continue;
         }
         this.kickX[star] *= kept;
         this.kickY[star] *= kept;
         this.x[star] += this.kickX[star] * steps;
         this.y[star] += this.kickY[star] * steps;
      }
   }

   @Override
   public final void paint(Graphics g) {
      super.paint(g);
      Graphics2D g2 = (Graphics2D)g;
      g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      Color sky = this.mode == ORBITS || this.mode == SKY_WRITING ? Orbits.SKY : Color.blue;
      int width = this.getWidth();
      int height = this.getHeight();
      if (this.trails && width > 0 && height > 0) {
         if (this.trailImage == null || this.trailImage.getWidth() != width || this.trailImage.getHeight() != height) {
            this.trailImage = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
            Graphics2D first = this.trailImage.createGraphics();
            first.setColor(sky);
            first.fillRect(0, 0, width, height);
            first.dispose();
         }
         Graphics2D trail = this.trailImage.createGraphics();
         trail.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
         trail.setColor(new Color(sky.getRed(), sky.getGreen(), sky.getBlue(), TRAIL_FADE));
         trail.fillRect(0, 0, width, height);
         this.drawStars(trail);
         trail.dispose();
         g2.drawImage(this.trailImage, 0, 0, null);
         this.drawLines(g2); // over the trails, so the lines do not smear
      } else {
         g2.setColor(sky);
         g2.fillRect(0, 0, width, height);
         this.drawLines(g2);
         this.drawStars(g2);
      }
      if (this.mode == ORBITS) {
         this.orbits.drawSuns(g2);
      }
      if (this.mode == SKY_WRITING) {
         this.skyWriting.drawCaret(g2);
      }
      if (this.mode == FLOCK) {
         this.flock.drawHawk(g2);
      }
      this.music.draw(g2, this.clock);
      this.drawHand(g2);
   }

   private void drawLines(Graphics2D g2) {
      if (this.lines) {
         Constellation.draw(g2, this, this.pointerOn && !this.pulling, this.pointerX, this.pointerY);
      }
   }

   /** Draws the stars alone, in the current mode's colors. */
   final void drawStars(Graphics2D g2) {
      if (this.mode == ORBITS) {
         this.orbits.drawStars(g2);
         return;
      }
      if (this.mode == SKY_WRITING) {
         this.skyWriting.drawStars(g2);
         return;
      }
      if (this.mode == FLOCK) {
         this.flock.drawStars(g2);
         return;
      }
      for (int star = 0; star < this.starCount; star++) {
         this.setStarColor(g2, star);
         g2.fillOval((int)this.x[star], (int)this.y[star], this.starSize, this.starSize);
      }
   }

   /** The pull's glow round the pointer, the ring a burst sends out, the mode's name after a change, and the hint. */
   private void drawHand(Graphics2D g2) {
      if (this.pulling) {
         double pulse = 0.5 + 0.5 * Math.sin(this.clock * 9.0);
         int r = (int)(10 + 16 * this.held() + 4 * pulse);
         int px = (int)this.pointerX;
         int py = (int)this.pointerY;
         g2.setColor(new Color(255, 255, 255, 30 + (int)(40 * this.held())));
         g2.fillOval(px - r, py - r, 2 * r, 2 * r);
         g2.setColor(new Color(255, 230, 140, 220));
         g2.drawOval(px - r, py - r, 2 * r, 2 * r);
      }
      double ringAge = (this.clock - this.ringAt) / RING_SECONDS;
      if (ringAge >= 0.0 && ringAge < 1.0) {
         int r = (int)(this.ringRadius * Math.sqrt(ringAge));
         g2.setColor(new Color(255, 255, 255, (int)(180 * (1.0 - ringAge))));
         g2.drawOval((int)this.ringX - r, (int)this.ringY - r, 2 * r, 2 * r);
      }
      double badgeAge = this.clock - this.badgeAt;
      if (badgeAge >= 0.0 && badgeAge < BADGE_SECONDS) {
         g2.setFont(new Font(Font.SANS_SERIF, Font.BOLD, this.textSize() * 3 / 2));
         this.tag(g2, this.badge, 14, 14, fade(BADGE_SECONDS - badgeAge));
      }
      boolean writing = this.mode == SKY_WRITING && this.skyWriting.writing();
      int bottom = this.getHeight();
      if (this.docked) {
         g2.setFont(SkyDock.font(this.getWidth()));
         this.dockChips = SkyDock.layout(g2.getFontMetrics(), this.getWidth(), this.getHeight(), this.mode, this.trails, this.lines, this.music.on(), writing, this.mode == SKY_WRITING && this.skyWriting.drawing(),
            this.mode == SKY_WRITING && this.skyWriting.hasDrawing(), this.mode == SKY_WRITING && this.skyWriting.showing(), this.mode == FLOCK && this.flock.hawk(), this.mode == ORBITS && this.orbits.dancing(), this.hintVisible(), this.canSend());
         SkyDock.draw(g2, this.dockChips, this.dockAlpha(), this.pointerX, this.pointerY, this.pointerOn);
         bottom = SkyDock.top(this.dockChips, bottom);
      }
      if (this.hintVisible() || writing) {
         int alpha = writing ? 255 : fade(HINT_SECONDS - (this.clock - this.hintShownAt));
         g2.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, this.textSize()));
         int lineHeight = g2.getFontMetrics().getHeight() + 10;
         // The keys are on the buttons below them; the lines say what the pointer does.
         String[] lines = writing
            ? new String[]{"Type your message (up to " + SkyWriting.MAX_LENGTH + " letters). Backspace erases.",
                           "Done (or Enter) keeps it."}
            : this.mode == SKY_WRITING && this.skyWriting.drawing()
            ? new String[]{"Drag across the sky: the stars line up along what you draw.",
                           "Undo takes the last line away. Draw again, and a hold pulls the stars."}
            : this.mode == SKY_WRITING && this.skyWriting.received()
            ? new String[]{"A sky sent to you by link (yours stays kept). Write or",
                           "Draw your own on it, then Send copies a link to send back."}
            : this.mode == SKY_WRITING && this.skyWriting.hasDrawing()
            ? new String[]{"Your picture is kept for next time. Show: the stars take turns",
                           "between your picture and your message. Write puts the picture away."}
            : this.mode == SKY_WRITING
            ? new String[]{"Write: your own message in the stars. Draw: your own picture.",
                           "Hold to pull the stars, let go to fling them: they find their letters again."}
            : this.mode == FLOCK
            ? new String[]{"Move the pointer through the flock and the birds swerve round it.",
                           "Hawk: a hawk hunts them. Hold to pull them in, let go to fling them."}
            : this.mode == ORBITS
            ? new String[]{"Click to place a sun (up to " + Orbits.MAX_SUNS + "). Drag a sun to move it, or off the edge to take it away.",
                           "Dance: the suns fall round each other, and a sun let go mid-drag is thrown. Hold to pull the stars."}
            : new String[]{"Hold to pull the stars in, let go to fling them. Click to burst."};
         // A phone-sized window is narrower than a line: wrap each at the window's width, inside its tag.
         List<String> wrapped = new ArrayList<>();
         for (String line : lines) {
            wrapped.addAll(wrap(g2.getFontMetrics(), line, this.getWidth() - 44));
         }
         int top = bottom - 8 - wrapped.size() * lineHeight;
         for (String line : wrapped) {
            this.tag(g2, line, 14, top, alpha);
            top += lineHeight;
         }
      }
   }

   /** {@code text} split at spaces into lines no wider than {@code width} (a word wider than that keeps its own line). */
   static List<String> wrap(FontMetrics metrics, String text, int width) {
      List<String> lines = new ArrayList<>();
      String line = "";
      for (String word : text.split(" ")) {
         String longer = line.isEmpty() ? word : line + " " + word;
         if (!line.isEmpty() && metrics.stringWidth(longer) > width) {
            lines.add(line);
            line = word;
         } else {
            line = longer;
         }
      }
      lines.add(line);
      return lines;
   }

   /** Text grows with the window, so it stays readable where the browser shows a big window scaled down. */
   private int textSize() {
      return Math.max(14, this.getWidth() / 38);
   }

   /** Full strength until the last 0.4 s of {@code secondsLeft}, then fading out. */
   private static int fade(double secondsLeft) {
      return (int)(255 * Math.max(0.0, Math.min(1.0, secondsLeft / 0.4)));
   }

   /** Text on a dark rounded tag whose top left corner is (x, y). */
   private void tag(Graphics2D g2, String text, int x, int y, int alpha) {
      FontMetrics metrics = g2.getFontMetrics();
      g2.setColor(new Color(0, 0, 40, alpha * 3 / 4));
      g2.fillRoundRect(x, y, metrics.stringWidth(text) + 16, metrics.getHeight() + 6, 10, 10);
      g2.setColor(new Color(255, 255, 255, alpha));
      g2.drawString(text, x + 8, y + 3 + metrics.getAscent());
   }

   private void setStarColor(Graphics g, int star) {
      if (this.mode == 0) {
         g.setColor(Color.white);
      } else if (this.mode == 1) {
         int red = clampColor(this.x[star] / (double)this.fieldWidth * 250.0);
         int greenBlue = clampColor(this.y[star] / (double)this.fieldHeight * 250.0);
         g.setColor(new Color(red, greenBlue, greenBlue));
      } else if (this.mode == 2) {
         boolean right = this.velocityX[star] > 0;
         boolean up = this.velocityY[star] > 0;
         g.setColor(right && up ? new Color(255, 0, 0) : right ? new Color(0, 255, 0) : up ? new Color(0, 255, 255) : new Color(255, 0, 255));
      } else if (this.mode == 3) {
         g.setColor(new Color(this.randomColorValues[star * 3], this.randomColorValues[star * 3 + 1], this.randomColorValues[star * 3 + 2]));
      }
   }

   private static int clampColor(double value) {
      return Math.max(0, Math.min(255, (int)value));
   }
}
