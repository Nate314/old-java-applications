package screensaver;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.event.MouseMotionListener;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Random;
import javax.swing.ImageIcon;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/**
 * A full-screen gallery of screen savers: the original green circles and its two variants, then Starfield, Mystify,
 * Pipes, a bouncing logo, a dot clock, an aquarium of fish that stay yours between runs, a brick maze walked in first person, fireworks over a city and the Game of Life in the original's beads. K shows any of them through a kaleidoscope, A puts an away note over them, and Z winds them down to sleep. It moves on to the next one
 * every 30 seconds unless one was picked; moving the mouse wakes it to a wall of all twelve, and Esc closes it. M plays music made by the saver on screen.
 */
public class Main extends JFrame implements KeyListener, MouseListener, MouseMotionListener {
   static final double CYCLE_MILLIS = 30_000;
   static final double CAPTION_MILLIS = 5_000;
   static final double FADE_MILLIS = 450;
   /** While cycling, the next saver runs this long in a little screen in the corner before it grows to the whole one. */
   static final double PREVIEW_MILLIS = 4_000;
   /** How long the corner screen takes to grow in when it appears. */
   static final double PREVIEW_IN_MILLIS = 300;
   /** Mouse moves in the first moments only set where the mouse rests, since showing the window can report one. */
   static final long GRACE_MILLIS = 1_500;
   static final double MIN_SPEED = 0.05;
   /** 250 times faster is the original's fastest: one tile per millisecond. */
   static final double MAX_SPEED = 250;
   /** The moving savers stop speeding up here; past it they are only a blur. */
   static final double MAX_MOTION_SPEED = 8;
   /** Calm (the system asks for less motion): the moving savers go no faster than this... */
   static final double CALM_MOTION_SPEED = 0.35;
   /** ...and the tiles no faster than this, so a fast setting never makes the grid flicker. */
   static final double CALM_TILE_SPEED = 4;

   public int SCREEN_WIDTH = Toolkit.getDefaultToolkit().getScreenSize().width;
   public int SCREEN_HEIGHT = Toolkit.getDefaultToolkit().getScreenSize().height;
   private final Random random = new Random();
   private final Settings settings = new Settings(Settings.defaultFile());
   private final List<Saver> savers;
   private Saver saver;
   private final Timer timer;
   /** The picture; it is what each frame repaints (in the browser, repainting the frame would not reach it). */
   private final JPanel screen;
   private long lastTick = System.nanoTime();
   private final long startMillis = System.currentTimeMillis();
   private double shownFor;
   private double fadeLeft;
   private double captionLeft = CAPTION_MILLIS;
   /** Where the mouse was first seen after the grace period. */
   private Point firstMouse = null;
   /** All the savers at once (G), or null. */
   private Gallery gallery;
   /** A saver picked from the gallery grows from its little screen to the whole one. */
   private Rectangle zoomFrom;
   private double zoomLeft;
   /** Woken by the mouse: the saver shrinks back from the whole screen into its little one on the wall. */
   private double shrinkLeft;
   /** The press or drag that woke it is still held: its release must not pick the screen under it. */
   private boolean wakeHeld;
   /** When a saver was last picked from the gallery: the mouse that picked it needs a moment to come to rest. */
   private long pickedMillis;
   /** Play (T): the mouse (or a finger) plays with the saver instead of closing it; Esc still closes. */
   private boolean play;
   /** Music (M): off at every start and never saved, so the site's idle screen saver stays silent. */
   private boolean music;
   /** Cycling, in the last moments of a saver: the next one, already running in its corner screen, or null. */
   private Saver upNext;
   /** A press that may become a swipe to the saver beside (a finger on a phone), or null. */
   private Swipe swipe;
   /** Swiping: the saver being pulled in beside the one on screen (null with the picture where it was), and from which side. */
   private Saver beside;
   private int besideDir;
   /** A key has been pressed, so there is a keyboard: the caption names the keys even on a small screen. */
   private boolean keyed;
   /** Mirror (K): the saver is painted here first, then drawn as a kaleidoscope of it. */
   private BufferedImage mirrorBuffer;
   /** When the away note (A) was set, or this run started with one: its owner has been away since then. */
   private long noteSince = this.startMillis;
   /** A slide up or down: the light or speed it began from, which of the two it sets, and how long its bar still shows. */
   private double slideFrom;
   private boolean slideLight;
   private double slideLeft;
   static final double SLIDE_MILLIS = 1_200;
   /** The sleep timer (Z, or the Sleep chip): a choice in Sleep.MINUTES (0 for off) and when it ends. Never saved. */
   private int sleep;
   private long sleepAt;
   /** What each saver did on screen since the wall was last left (not in play), for its tag when the mouse wakes it. */
   private int[] missed;
   private long awaySince = this.startMillis;

   public Main() {
      this.savers = Arrays.asList(new Tiles(Tiles.GREEN_CIRCLES), new Tiles(Tiles.GREEN_SQUARES), new Tiles(Tiles.BRIGHT_CIRCLES),
         new Starfield(), new Mystify(), new Pipes(), new BouncingLogo(), new DotClock(Date::new),
         new Aquarium(this.settings.tank, Date::new, this.settings::save), new Maze(), new Fireworks(), new Life());
      this.missed = new int[this.savers.size()];
      this.setUndecorated(true);
      this.setSize(this.SCREEN_WIDTH, this.SCREEN_HEIGHT);
      this.setDefaultCloseOperation(3);
      JPanel panel = this.screen = new JPanel() {
         @Override
         protected void paintComponent(Graphics g) {
            Main.this.paintScreen((Graphics2D)g, this.getWidth(), this.getHeight());
         }
      };
      panel.setFocusable(false);
      panel.addMouseListener(this);
      panel.addMouseMotionListener(this);
      this.setContentPane(panel);
      this.addKeyListener(this);
      // The original jar used a custom cursor.png, which did not ship; use it only if one is present.
      if (new File("cursor.png").isFile()) {
         this.setCursor(this.getToolkit().createCustomCursor(new ImageIcon("cursor.png").getImage(), new Point(), "defaultCursor"));
      }
      // Read after the window exists: in the browser, saved files come back when the first window is made.
      this.settings.load();
      for (Saver s : this.savers) {
         if (s instanceof Tiles && this.settings.tileSize > 0) {
            ((Tiles)s).setSize(this.settings.tileSize);
         }
      }
      this.show(Math.max(0, Math.min(this.savers.size() - 1, this.settings.saver)), false);
      this.fadeLeft = 0;
      this.timer = new Timer(16, event -> this.tick());
      this.timer.start();
      this.setVisible(true);
   }

   /** Switches to saver number index, fading in from black, and shows the caption. */
   private void show(int index, boolean save) {
      this.dropSwipe();
      if (this.saver != null) {
         this.saver.touch(null, false);
      }
      this.saver = this.savers.get(index);
      this.saver.reset(this.SCREEN_WIDTH, this.SCREEN_HEIGHT, this.random);
      this.settings.saver = index;
      this.shownFor = 0;
      this.fadeLeft = FADE_MILLIS;
      this.captionLeft = CAPTION_MILLIS;
      if (save) {
         this.settings.save();
      }
   }

   private int index() {
      return this.savers.indexOf(this.saver);
   }

   private void tick() {
      long now = System.nanoTime();
      double millis = Math.min(100, (now - this.lastTick) / 1e6);
      this.lastTick = now;
      Music.volume(this.sleepLeft());
      if (this.asleep()) {
         // Asleep: dark and quiet, and nothing runs until a touch or a key wakes it.
         this.gallery = null;
         Music.live(false);
         this.screen.repaint();
         return;
      }
      // The gallery's ten savers at once would be a din: music only plays for the one on screen.
      Music.live(this.music && this.gallery == null);
      Music.tick(millis);
      if (this.gallery != null) {
         this.shrinkLeft = Math.max(0, this.shrinkLeft - millis);
         for (Saver s : this.savers) {
            s.tick(millis * this.speedFor(s));
         }
         this.screen.repaint();
         return;
      }
      this.zoomLeft = Math.max(0, this.zoomLeft - millis);
      this.slideLeft = Math.max(0, this.slideLeft - millis);
      int before = this.saver.count();
      this.saver.tick(millis * this.speedFor(this.saver));
      if (!this.play) {
         this.missed[this.index()] += Math.max(0, this.saver.count() - before);
      }
      this.tickSwipe(millis);
      this.fadeLeft = Math.max(0, this.fadeLeft - millis);
      this.captionLeft = Math.max(0, this.captionLeft - millis);
      this.tickUpNext(millis);
      this.screen.repaint();
   }

   /** The saver a swipe is pulling in runs (quietly) beside the one on screen, whose turn waits meanwhile. */
   private void tickSwipe(double millis) {
      Saver b = this.beside;
      if (b == null) {
         this.shownFor += millis;
      } else {
         Music.quietly(() -> b.tick(millis * this.speedFor(b)));
      }
      if (this.swipe != null && this.swipe.released() && this.swipe.settle(millis, calm())) {
         if (this.swipe.result() != 0 && b != null) {
            // Like the corner screen's hand over: the saver pulled in carries on from where it was.
            this.saver.touch(null, false);
            this.saver = b;
            this.settings.saver = this.index();
            this.shownFor = 0;
            this.captionLeft = CAPTION_MILLIS;
            this.settings.save();
         }
         this.dropSwipe();
         this.pickedMillis = System.currentTimeMillis();
         this.firstMouse = null;
      }
   }

   /** The finger moved: the saver on the side it uncovers starts over there, the next one on the right, the previous on the left. */
   private void follow(int x, int y) {
      this.swipe.dragTo(x, y, this.screen.getHeight());
      if (this.swipe.slide()) {
         this.slideLight = this.swipe.onLeft(this.screen.getWidth());
         if (this.slideLight) {
            this.settings.light = Swipe.light(this.slideFrom, this.swipe.rise);
         } else {
            this.settings.speed = Swipe.speed(this.slideFrom, this.swipe.rise);
         }
         this.slideLeft = SLIDE_MILLIS;
         return;
      }
      int dir = this.swipe.direction();
      if (dir == this.besideDir) {
         return;
      }
      int count = this.savers.size();
      this.besideDir = dir;
      this.beside = dir == 0 ? null : this.savers.get((this.index() + dir + count) % count);
      if (this.beside != null) {
         Saver b = this.beside;
         b.reset(this.SCREEN_WIDTH, this.SCREEN_HEIGHT, this.random);
         // A saver that has only just started is mostly black: it comes in as it looks three seconds on.
         Music.quietly(() -> {
            for (int i = 0; i < 30; i++) {
               b.tick(100 * this.speedFor(b));
            }
         });
         // No corner screen while swiping: the next saver's turn starts counting again after it.
         this.shownFor = Math.min(this.shownFor, CYCLE_MILLIS - PREVIEW_MILLIS - 1);
         this.upNext = null;
      }
   }

   /** The press ends: a tap wakes to the wall, a swipe goes on across to the saver beside or springs back. */
   private void letGo() {
      if (this.swipe.released()) {
         return;
      }
      if (this.swipe.tap()) {
         this.swipe = null;
         this.wake(false);
      } else if (this.swipe.slide()) {
         // The light or speed stays where the finger left it, kept for the site's idle screen saver too.
         this.swipe = null;
         this.settings.save();
         this.pickedMillis = System.currentTimeMillis();
         this.firstMouse = null;
      } else {
         this.swipe.release(this.screen.getWidth());
         // A finger lifted also leaves the window: that must not wake it.
         this.pickedMillis = System.currentTimeMillis();
      }
   }

   private void dropSwipe() {
      this.swipe = null;
      this.beside = null;
      this.besideDir = 0;
   }

   /** Both savers of a swipe, side by side under the finger, and a row of dots: one per saver, lit where the picture is. */
   private void paintSwipe(Graphics2D g, int width, int height) {
      int dx = (int)this.swipe.dx;
      this.paintBetween(g, this.saver, new Rectangle(dx, 0, width, height), 0, width, height);
      this.paintBetween(g, this.beside, new Rectangle(dx + this.besideDir * width, 0, width, height), 0, width, height);
      int count = this.savers.size();
      int gap = Math.max(16, Math.min(width, height) / 22);
      double at = this.index() - this.swipe.dx / width;
      for (int i = 0; i < count; i++) {
         double away = Math.abs(i - at);
         double lit = Math.max(0, 1 - Math.min(away, count - away));
         int d = (int)(gap * (0.4 + 0.3 * lit));
         int x = width / 2 + (int)((i - (count - 1) / 2.0) * gap);
         g.setColor(new Color(0, 0, 0, 150));
         g.fillOval(x - d / 2 - 2, height - gap * 2 - d / 2 - 2, d + 4, d + 4);
         g.setColor(new Color(110 + (int)(30 * lit), 110 + (int)(145 * lit), 110 + (int)(30 * lit)));
         g.fillOval(x - d / 2, height - gap * 2 - d / 2, d, d);
      }
   }

   /** A phone's screen (as when installed as its own app there): a finger does everything, so the caption names no keys. */
   static boolean phone(int width, int height) {
      return width < 600 || height < 500;
   }

   /**
    * Cycling: for the last few seconds the next saver runs (quietly) in a little screen in the corner, then grows from
    * it to the whole screen, so one saver hands over to the next instead of cutting to black.
    */
   private void tickUpNext(double millis) {
      if (!this.settings.cycle || this.shownFor < CYCLE_MILLIS - PREVIEW_MILLIS) {
         this.upNext = null;
         return;
      }
      if (this.upNext == null) {
         this.upNext = this.savers.get(this.settings.nextInTurn(this.index(), this.savers.size()));
         this.upNext.reset(this.SCREEN_WIDTH, this.SCREEN_HEIGHT, this.random);
      }
      Saver next = this.upNext;
      Music.quietly(() -> next.tick(millis * this.speedFor(next)));
      if (this.shownFor >= CYCLE_MILLIS) {
         this.handOff();
      }
   }

   /** The corner screen becomes the whole one: the next saver carries on from where its preview was. */
   private void handOff() {
      this.saver.touch(null, false);
      this.zoomFrom = this.preview(this.screen.getWidth(), this.screen.getHeight(), 1);
      // Calm: no growing, the next saver fades in as one picked by the keys does.
      this.zoomLeft = calm() ? 0 : Gallery.ZOOM_MILLIS;
      this.fadeLeft = calm() ? FADE_MILLIS : 0;
      this.saver = this.upNext;
      this.upNext = null;
      this.settings.saver = this.index();
      this.shownFor = 0;
      this.captionLeft = CAPTION_MILLIS;
      this.settings.save();
   }

   /** The corner screen, bottom right, in the whole screen's shape, grown t (0 to 1) of the way in from that corner. */
   Rectangle preview(int width, int height, double t) {
      int margin = Math.max(8, Math.min(width, height) / 40);
      int w = Math.max(1, (int)(Math.min(width * 0.4, Math.max(110, width / 5.0)) * t));
      int h = Math.max(1, (int)(w * (double)this.SCREEN_HEIGHT / this.SCREEN_WIDTH));
      return new Rectangle(width - margin - w, height - margin - h, w, h);
   }

   /** The next saver live in its corner screen, framed as on the wall, with its name and the seconds left over it. */
   private void paintUpNext(Graphics2D g, int width, int height) {
      double in = calm() ? 1 : Math.min(1, (this.shownFor - (CYCLE_MILLIS - PREVIEW_MILLIS)) / PREVIEW_IN_MILLIS);
      Rectangle r = this.preview(width, height, in);
      this.paintBetween(g, this.upNext, r, 0, width, height);
      g.setStroke(new BasicStroke(2));
      g.setColor(Gallery.GREEN);
      g.drawRect(r.x - 1, r.y - 1, r.width + 1, r.height + 1);
      g.setStroke(new BasicStroke(1));
      if (in < 1) {
         return;
      }
      int size = Math.max(10, Gallery.textSize(width, height) * 4 / 5);
      g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, size));
      FontMetrics m = g.getFontMetrics();
      String label = this.upNextLabel();
      if (m.stringWidth(label) > r.width) {
         label = "Next: " + this.upNext.name();
      }
      int x = r.x + r.width - m.stringWidth(label);
      int y = r.y - size / 2 - m.getDescent();
      g.setColor(new Color(0, 0, 0, 170));
      g.fillRoundRect(x - size / 2, y - m.getAscent() - size / 4, m.stringWidth(label) + size, m.getHeight() + size / 2, size, size);
      g.setColor(Gallery.GREEN);
      g.drawString(label, x, y);
   }

   /** Over the corner screen: what comes next and in how many seconds, or null when nothing is coming. */
   String upNextLabel() {
      return this.upNext == null ? null
         : "Next: " + this.upNext.name() + " in " + (int)Math.ceil((CYCLE_MILLIS - this.shownFor) / 1000);
   }

   private double speedFor(Saver s) {
      return speedFor(s, this.settings.speed * (this.sleep == 0 ? 1 : Sleep.speed(this.millisToSleep())), calm());
   }

   private double millisToSleep() {
      return this.sleepAt - System.currentTimeMillis();
   }

   /** How much of the light and the music the sleep timer leaves: 1 when it is off or far from its end. */
   private double sleepLeft() {
      return this.sleep == 0 ? 1 : Sleep.left(this.millisToSleep());
   }

   /** The sleep timer has run out: the screen is dark until woken. */
   private boolean asleep() {
      return this.sleep != 0 && this.millisToSleep() <= 0;
   }

   /** Z, or the Sleep chip on the wall: the next sleep timer, round to off, counted from now. */
   private void nextSleep() {
      this.sleep = Sleep.next(this.sleep);
      this.sleepAt = System.currentTimeMillis() + Sleep.MINUTES[this.sleep] * 60_000L;
      this.captionLeft = CAPTION_MILLIS;
   }

   /** The speed saver s runs at when speed is set; calm slows the moving savers right down and keeps tiles from flickering. */
   static double speedFor(Saver s, double speed, boolean calm) {
      if (s instanceof Tiles) {
         return calm ? Math.min(CALM_TILE_SPEED, speed) : speed;
      }
      return Math.min(calm ? CALM_MOTION_SPEED : MAX_MOTION_SPEED, speed);
   }

   /** The visitor's system asks for less motion (in the browser; the desktop JDK answers null, so never there). */
   static boolean calm() {
      return Boolean.TRUE.equals(Toolkit.getDefaultToolkit().getDesktopProperty("oldjava.reducedMotion"));
   }

   /** G: every saver at once. The ones not on screen start over at full size, to be painted small. */
   private void openGallery() {
      this.dropSwipe();
      this.saver.touch(null, false);
      for (Saver s : this.savers) {
         if (s != this.saver) {
            s.reset(this.SCREEN_WIDTH, this.SCREEN_HEIGHT, this.random);
         }
      }
      this.gallery = new Gallery(this.savers, this.index());
      this.gallery.music = this.music;
      this.gallery.mirror = this.settings.mirror;
      this.gallery.out = this.settings.out;
      this.gallery.note = this.settings.note;
      this.captionLeft = 0;
      this.fadeLeft = 0;
   }

   /**
    * The mouse moved, clicked or left: instead of closing (Esc does that), the saver wakes up to the wall of all twelve,
    * shrinking into its own little screen there, so whoever moved the mouse sees what else there is to watch.
    */
   private void wake(boolean held) {
      if (this.asleep()) {
         this.sleep = 0;
      }
      this.openGallery();
      this.gallery.woke = true;
      this.gallery.missed = missedTags(this.savers, this.missed);
      this.gallery.awayMillis = System.currentTimeMillis() - this.awaySince;
      this.wakeHeld = held;
      this.shrinkLeft = calm() ? 0 : Gallery.ZOOM_MILLIS;
   }

   /** Each saver's tag on the wall from its count: "2 corners hit", or null where it counted nothing. */
   static String[] missedTags(List<Saver> savers, int[] missed) {
      String[] tags = new String[savers.size()];
      for (int i = 0; i < tags.length; i++) {
         tags[i] = missed[i] > 0 ? savers.get(i).tally(missed[i]) : null;
      }
      return tags;
   }

   /** Leaves the gallery on saver index, growing it from its cell; picking one (stay) stops the cycling, as 1-9 do. */
   private void pick(int index, boolean stay) {
      this.play = false;
      this.zoomFrom = this.gallery.cell(index);
      // Calm: the picked saver is simply there, without growing out of its cell.
      this.zoomLeft = this.zoomFrom == null || calm() ? 0 : Gallery.ZOOM_MILLIS;
      this.gallery = null;
      this.saver = this.savers.get(index);
      this.settings.saver = index;
      if (stay) {
         this.settings.cycle = false;
      }
      this.shownFor = 0;
      this.captionLeft = CAPTION_MILLIS;
      this.pickedMillis = System.currentTimeMillis();
      this.firstMouse = null;
      // Someone was at the wall: the tally of what they miss starts again.
      this.missed = new int[this.savers.size()];
      this.awaySince = this.pickedMillis;
      this.settings.save();
   }

   /** Picked by its Play badge (or T on the wall): straight into play with it, the mouse its to play with. */
   private void pickToPlay(int index) {
      this.pick(index, true);
      this.play = true;
   }

   /** A button along the bottom of the wall: every saver in turn, music on or off, mirror on or off, or close. */
   private void press(int button) {
      if (button == Gallery.TURNS) {
         this.settings.cycle = true;
         int from = this.gallery.selected;
         // Cycling starts from the lit one, or the next to take a turn if it is left out.
         this.pick(this.settings.out.get(from) ? this.settings.nextInTurn(from, this.savers.size()) : from, false);
      } else if (button == Gallery.MUSIC) {
         this.gallery.music = this.music = !this.music;
      } else if (button == Gallery.MIRROR) {
         this.toggleMirror();
      } else if (button == Gallery.NOTE) {
         this.nextNote();
      } else if (button == Gallery.SLEEP) {
         this.nextSleep();
      } else {
         this.kill();
      }
   }

   /** A, or the Note chip on the wall: the next away note (round to none), away from now; kept, so the site's idle saver shows it. */
   private void nextNote() {
      this.settings.note = Note.next(this.settings.note);
      this.noteSince = System.currentTimeMillis();
      if (this.gallery != null) {
         this.gallery.note = this.settings.note;
      }
      this.settings.save();
   }

   /** Saver index into the turns or out of them (its In turn box, or X on the wall), lit, and kept for next time. */
   private void toggleTurn(int index) {
      this.settings.toggleTurn(index, this.savers.size());
      this.gallery.selected = index;
      this.settings.save();
   }

   /** The Done chip, top right while playing, so a finger (with no keyboard for T) can stop playing and get back to the wall. */
   private Rectangle done(int width, int height) {
      int size = Gallery.textSize(width, height);
      int margin = Math.max(8, Math.min(width, height) / 40);
      return new Rectangle(width - margin - size * 5, margin, size * 5, size * 2);
   }

   private boolean justPicked() {
      return System.currentTimeMillis() - this.pickedMillis < GRACE_MILLIS;
   }

   private void paintScreen(Graphics2D g, int width, int height) {
      g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      g.setColor(Color.BLACK);
      g.fillRect(0, 0, width, height);
      if (this.asleep()) {
         return;
      }
      if (this.gallery != null) {
         this.gallery.sleep = Sleep.chip(this.sleep, this.millisToSleep());
         this.gallery.paint(g, width, height, this.SCREEN_WIDTH, this.SCREEN_HEIGHT);
         Rectangle to = this.gallery.cell(this.index());
         if (this.shrinkLeft > 0 && to != null) {
            this.paintBetween(g, this.saver, to, this.shrinkLeft / Gallery.ZOOM_MILLIS, width, height);
         }
         return;
      }
      if (this.beside != null) {
         this.paintSwipe(g, width, height);
      } else if (this.zoomLeft > 0) {
         this.paintBetween(g, this.saver, this.zoomFrom, 1 - this.zoomLeft / Gallery.ZOOM_MILLIS, width, height);
      } else {
         this.paintSaver(g, this.saver);
      }
      if (this.fadeLeft > 0) {
         g.setColor(new Color(0, 0, 0, (int)(255 * this.fadeLeft / FADE_MILLIS)));
         g.fillRect(0, 0, width, height);
      }
      if (this.settings.note != 0) {
         long now = System.currentTimeMillis();
         Note.paint(g, this.settings.note, new Date(this.noteSince), new Date(now), width, height, now - this.startMillis);
      }
      if (this.captionLeft > 0 && this.beside == null) {
         this.paintCaption(g, width, height);
      }
      if (this.upNext != null) {
         this.paintUpNext(g, width, height);
      }
      if (this.playing()) {
         Font font = new Font(Font.SANS_SERIF, Font.BOLD, Gallery.textSize(width, height));
         Gallery.paintButton(g, this.done(width, height), "Done", false, font);
      }
      this.paintSlide(g, width, height);
   }

   /** While sliding up or down, and a moment after: a bar on that side, filled to the light or the speed, named over it. */
   private void paintSlide(Graphics2D g, int width, int height) {
      double alpha = this.swipe != null && this.swipe.slide() ? 1 : Math.min(1, this.slideLeft / 600);
      if (alpha <= 0) {
         return;
      }
      double speed = this.settings.speed;
      double level = this.slideLight ? (this.settings.light - Swipe.MIN_LIGHT) / (1 - Swipe.MIN_LIGHT)
         : Math.log(speed / MIN_SPEED) / Math.log(MAX_SPEED / MIN_SPEED);
      double runs = this.speedFor(this.saver);
      String label = this.slideLight ? "Light " + Math.round(this.settings.light * 100) + "%"
         : "Speed " + Math.round(speed * 10) / 10.0 + "x" + (runs < speed ? " (" + Math.round(runs * 100) / 100.0 + "x here)" : "");
      int size = Gallery.textSize(width, height);
      Rectangle bar = slideBar(width, height, this.slideLight, size);
      g.setColor(new Color(0, 0, 0, (int)(170 * alpha)));
      g.fillRoundRect(bar.x - 4, bar.y - 4, bar.width + 8, bar.height + 8, bar.width + 8, bar.width + 8);
      // An outline, so the empty part of the bar shows on a black saver too.
      g.setColor(new Color(200, 200, 200, (int)(140 * alpha)));
      g.setStroke(new BasicStroke(2));
      g.drawRoundRect(bar.x - 4, bar.y - 4, bar.width + 8, bar.height + 8, bar.width + 8, bar.width + 8);
      g.setStroke(new BasicStroke(1));
      int fill = (int)Math.round(bar.height * level);
      g.setColor(new Color(Gallery.GREEN.getRed(), Gallery.GREEN.getGreen(), Gallery.GREEN.getBlue(), (int)(255 * alpha)));
      g.fillRoundRect(bar.x, bar.y + bar.height - fill, bar.width, fill, bar.width, bar.width);
      g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, size));
      FontMetrics m = g.getFontMetrics();
      int w = m.stringWidth(label);
      // Centered over the bar, but never off the screen's edge.
      int x = Math.max(size / 2, Math.min(width - size / 2 - w, bar.x + bar.width / 2 - w / 2));
      int y = bar.y - size;
      g.setColor(new Color(0, 0, 0, (int)(170 * alpha)));
      g.fillRoundRect(x - size / 2, y - m.getAscent() - size / 4, w + size, m.getHeight() + size / 2, size, size);
      g.setColor(new Color(Gallery.GREEN.getRed(), Gallery.GREEN.getGreen(), Gallery.GREEN.getBlue(), (int)(255 * alpha)));
      g.drawString(label, x, y);
   }

   /** The slide's bar: a little in from the left edge for the light, from the right for the speed, upright in the middle. */
   static Rectangle slideBar(int width, int height, boolean light, int size) {
      int barHeight = (int)(height * 0.4);
      int margin = Math.max(size * 2, width / 12);
      return new Rectangle(light ? margin : width - margin - size, (height - barHeight) / 2 + size, size, barHeight);
   }

   /** Paints saver s t of the way (eased) from its little screen cell to the whole width x height one. */
   private void paintBetween(Graphics2D g, Saver s, Rectangle cell, double t, int width, int height) {
      t = t * t * (3 - 2 * t);
      Graphics2D z = (Graphics2D)g.create();
      z.translate(cell.x * (1 - t), cell.y * (1 - t));
      z.clipRect(0, 0, (int)Math.ceil(cell.width + (width - cell.width) * t), (int)Math.ceil(cell.height + (height - cell.height) * t));
      z.scale((cell.width + (width - cell.width) * t) / this.SCREEN_WIDTH, (cell.height + (height - cell.height) * t) / this.SCREEN_HEIGHT);
      z.setColor(Color.BLACK);
      z.fillRect(0, 0, this.SCREEN_WIDTH, this.SCREEN_HEIGHT);
      this.paintSaver(z, s);
      z.dispose();
   }

   /** Paints saver s at screen size, as it is or, with Mirror on (K), as a kaleidoscope of it. */
   private void paintSaver(Graphics2D g, Saver s) {
      if (this.settings.mirror) {
         this.paintMirrored(g, s);
      } else {
         s.paint(g);
      }
      // The light (a slide on the left half): dimmed under a veil, for a bedside screen at night, and darker as the sleep timer runs out.
      double light = this.settings.light * this.sleepLeft();
      if (light < 1) {
         g.setColor(new Color(0, 0, 0, (int)Math.round(255 * (1 - light))));
         g.fillRect(0, 0, this.SCREEN_WIDTH, this.SCREEN_HEIGHT);
      }
   }

   private void paintMirrored(Graphics2D g, Saver s) {
      if (this.mirrorBuffer == null || this.mirrorBuffer.getWidth() != this.SCREEN_WIDTH || this.mirrorBuffer.getHeight() != this.SCREEN_HEIGHT) {
         this.mirrorBuffer = new BufferedImage(this.SCREEN_WIDTH, this.SCREEN_HEIGHT, BufferedImage.TYPE_INT_RGB);
      }
      Graphics2D b = this.mirrorBuffer.createGraphics();
      b.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      b.setColor(Color.BLACK);
      b.fillRect(0, 0, this.SCREEN_WIDTH, this.SCREEN_HEIGHT);
      s.paint(b);
      b.dispose();
      Kaleidoscope.paint(g, this.mirrorBuffer, this.SCREEN_WIDTH, this.SCREEN_HEIGHT);
   }

   /** Where the pointer is on the saver's own picture: with Mirror on, the spot in the slice that is mirrored under it. */
   private Point onSaver(MouseEvent e) {
      return this.settings.mirror ? Kaleidoscope.source(e.getX(), e.getY(), this.SCREEN_WIDTH, this.SCREEN_HEIGHT) : e.getPoint();
   }

   /** K, or the Mirror button on the wall: every saver as a kaleidoscope, or as itself again; kept for next time. */
   private void toggleMirror() {
      this.settings.mirror = !this.settings.mirror;
      if (this.gallery != null) {
         this.gallery.mirror = this.settings.mirror;
      }
      this.saver.touch(null, false);
      this.captionLeft = CAPTION_MILLIS;
      this.settings.save();
   }

   /** The caption lines: the saver's name and number, then the keys. */
   String[] caption() {
      String speed = speedText(this.settings.speed, this.speedFor(this.saver), calm());
      String cycle = this.settings.cycle ? "C: stop cycling (next in " + (int)Math.ceil((CYCLE_MILLIS - this.shownFor) / 1000) + " s)"
         : "C: cycle every 30 s";
      String head = this.saver.name() + "   " + (this.index() + 1) + " of " + this.savers.size()
         + (this.sleep == 0 ? "" : "   Sleep in " + Sleep.minutes(this.millisToSleep()) + " min");
      if (!this.keyed && phone(this.SCREEN_WIDTH, this.SCREEN_HEIGHT)) {
         return phoneCaption(head, this.saver, this.play);
      }
      String keys = "N / P: next, previous   1-9, 0: pick   G: see all   " + cycle;
      if (this.saver instanceof Aquarium) {
         return new String[] {head, ((Aquarium)this.saver).status(), keys,
            "Left / Right: speed " + speed + "   " + this.musicKey() + "   " + this.mirrorKey() + "   A: note   Z: sleep   H: names and these keys", this.closeLine()};
      }
      return new String[] {
         head,
         keys,
         "Left / Right: speed " + speed + (this.saver instanceof Tiles ? "   Up / Down: tile size" : "") + "   " + this.musicKey() + "   " + this.mirrorKey() + "   A: note   Z: sleep   H: these keys",
         this.closeLine(),
      };
   }

   /** The caption on a phone: what a finger does, in lines short enough to stay large. */
   static String[] phoneCaption(String head, Saver s, boolean play) {
      String first = play ? "Playing: " + playHint(s).replace("the mouse", "a finger").replace("click", "tap") : "Swipe: next, previous   Slide up, down: light, speed";
      String second = play ? "Done: back to all twelve" : "Tap: all twelve, play, music, mirror, note, sleep, close";
      return s instanceof Aquarium ? new String[] {head, ((Aquarium)s).status(), first, second} : new String[] {head, first, second};
   }

   /** The speed set, and when calm holds this saver slower, the speed it really runs at. */
   static String speedText(double set, double runs, boolean calm) {
      String text = Math.round(set * 10) / 10.0 + "x";
      return calm && runs < set ? text + " (calm, for less motion: " + Math.round(runs * 100) / 100.0 + "x)" : text;
   }

   private String musicKey() {
      return this.music ? "M: stop the music" : "M: music";
   }

   private String mirrorKey() {
      return this.settings.mirror ? "K: no mirror" : "K: mirror";
   }

   /** The last caption line: how to close, or in play what the mouse does to this saver. */
   private String closeLine() {
      if (!this.play) {
         return "Move the mouse to see all twelve   Drag up, down: light, speed   Esc: close   T: play with it";
      }
      return "Playing: " + playHint(this.saver) + "   Done or T: back to watching   Esc: close";
   }

   /** What the mouse does to each saver in play (T). */
   static String playHint(Saver s) {
      if (s instanceof Tiles) {
         return "the mouse pushes the " + (s.name().endsWith("squares") ? "squares" : "circles") + " aside, harder when held";
      } else if (s instanceof Starfield) {
         return "point to steer, hold for warp speed";
      } else if (s instanceof Mystify) {
         return "hold to pull the shapes in";
      } else if (s instanceof Pipes) {
         return "press to start a pipe, hold and it follows";
      } else if (s instanceof BouncingLogo) {
         return "grab the logo and throw it at a corner";
      } else if (s instanceof DotClock) {
         return "the mouse scatters the dots";
      } else if (s instanceof Aquarium) {
         return "click to drop flakes there";
      } else if (s instanceof Fireworks) {
         return "click to send a rocket there, hold for a volley";
      } else if (s instanceof Life) {
         return "hold and drag to draw living beads";
      }
      return "point left, middle or right to lead the walker, hold to hurry";
   }

   /** Bottom left, fading out over its last second, scaled down until its widest line fits the screen. */
   private void paintCaption(Graphics2D g, int width, int height) {
      String[] lines = this.caption();
      int size = Math.max(10, Math.min(22, height / 28));
      int margin = Math.max(12, width / 60);
      Font font = new Font(Font.SANS_SERIF, Font.PLAIN, size);
      g.setFont(font);
      FontMetrics metrics = g.getFontMetrics();
      int widest = 0;
      for (String line : lines) {
         widest = Math.max(widest, metrics.stringWidth(line));
      }
      while (size > 9 && widest + margin * 3 > width) {
         size--;
         font = new Font(Font.SANS_SERIF, Font.PLAIN, size);
         g.setFont(font);
         metrics = g.getFontMetrics();
         widest = 0;
         for (String line : lines) {
            widest = Math.max(widest, metrics.stringWidth(line));
         }
      }
      double alpha = Math.min(1, this.captionLeft / 1000);
      int lineHeight = metrics.getHeight();
      int boxHeight = lineHeight * lines.length + lineHeight / 2 + size / 2;
      int boxTop = height - margin - boxHeight;
      g.setColor(new Color(0, 0, 0, (int)(170 * alpha)));
      g.fillRoundRect(margin, boxTop, widest + margin * 2, boxHeight, size, size);
      for (int i = 0; i < lines.length; i++) {
         g.setFont(i == 0 ? new Font(Font.SANS_SERIF, Font.BOLD, size) : font);
         g.setColor(i == 0 ? new Color(140, 255, 140, (int)(255 * alpha)) : new Color(220, 220, 220, (int)(230 * alpha)));
         g.drawString(lines[i], margin * 2, boxTop + lineHeight / 2 + metrics.getAscent() + i * lineHeight);
      }
   }

   /** Closes the window as its close button would: exits when run alone, and only closes itself inside NathaNOS. */
   private void kill() {
      this.timer.stop();
      Music.live(false);
      this.dispatchEvent(new WindowEvent(this, WindowEvent.WINDOW_CLOSING));
   }

   @Override
   public void keyPressed(KeyEvent e) {
   }

   @Override
   public void keyReleased(KeyEvent e) {
      int keyCode = e.getKeyCode();
      int count = this.savers.size();
      this.keyed = true;
      if (this.asleep()) {
         // A key wakes it from sleep, and does what it does as well.
         this.sleep = 0;
      }
      if (keyCode == KeyEvent.VK_ESCAPE) {
         this.kill();
      } else if (this.gallery != null) {
         this.galleryKey(keyCode);
      } else if (keyCode == KeyEvent.VK_G) {
         this.openGallery();
      } else if (keyCode == KeyEvent.VK_N || keyCode == KeyEvent.VK_SPACE) {
         this.show((this.index() + 1) % count, true);
      } else if (keyCode == KeyEvent.VK_P) {
         this.show((this.index() + count - 1) % count, true);
      } else if (keyCode >= KeyEvent.VK_0 && keyCode <= KeyEvent.VK_9) {
         // Picking a saver keeps it on screen; 0 is the tenth.
         this.settings.cycle = false;
         this.show(keyCode == KeyEvent.VK_0 ? 9 : keyCode - KeyEvent.VK_1, true);
      } else if (keyCode == KeyEvent.VK_T) {
         this.play = !this.play;
         this.saver.touch(null, false);
         this.captionLeft = CAPTION_MILLIS;
         // Coming out of play, the hand still on the mouse gets a moment before a move closes the saver.
         this.pickedMillis = System.currentTimeMillis();
         this.firstMouse = null;
      } else if (keyCode == KeyEvent.VK_M) {
         this.music = !this.music;
         this.captionLeft = CAPTION_MILLIS;
      } else if (keyCode == KeyEvent.VK_K) {
         this.toggleMirror();
      } else if (keyCode == KeyEvent.VK_A) {
         this.nextNote();
      } else if (keyCode == KeyEvent.VK_Z) {
         this.nextSleep();
      } else if (keyCode == KeyEvent.VK_C) {
         this.settings.cycle = !this.settings.cycle;
         this.shownFor = 0;
         this.captionLeft = CAPTION_MILLIS;
         this.settings.save();
      } else if (keyCode == KeyEvent.VK_H) {
         this.captionLeft = CAPTION_MILLIS;
         if (this.saver instanceof Aquarium) {
            ((Aquarium)this.saver).showNames();
         }
      } else if (keyCode == KeyEvent.VK_F && this.saver instanceof Aquarium) {
         ((Aquarium)this.saver).feed();
      } else if (keyCode == KeyEvent.VK_LEFT || keyCode == KeyEvent.VK_RIGHT) {
         double factor = keyCode == KeyEvent.VK_RIGHT ? 1.1 : 1 / 1.1;
         this.settings.speed = Math.max(MIN_SPEED, Math.min(MAX_SPEED, this.settings.speed * factor));
         this.captionLeft = CAPTION_MILLIS;
         this.settings.save();
      } else if ((keyCode == KeyEvent.VK_UP || keyCode == KeyEvent.VK_DOWN) && this.saver instanceof Tiles) {
         double size = ((Tiles)this.saver).size();
         size = keyCode == KeyEvent.VK_UP ? size / 1.1 : Math.max(size + 1.0, size * 1.1);
         for (Saver s : this.savers) {
            if (s instanceof Tiles) {
               ((Tiles)s).setSize(size);
            }
         }
         this.settings.tileSize = ((Tiles)this.saver).size();
         this.settings.save();
      }
   }

   private void galleryKey(int keyCode) {
      Gallery g = this.gallery;
      if (keyCode == KeyEvent.VK_G) {
         this.pick(this.index(), false);
      } else if (keyCode == KeyEvent.VK_T) {
         this.pickToPlay(g.selected);
      } else if (keyCode == KeyEvent.VK_M) {
         this.press(Gallery.MUSIC);
      } else if (keyCode == KeyEvent.VK_K) {
         this.press(Gallery.MIRROR);
      } else if (keyCode == KeyEvent.VK_A) {
         this.press(Gallery.NOTE);
      } else if (keyCode == KeyEvent.VK_Z) {
         this.press(Gallery.SLEEP);
      } else if (keyCode == KeyEvent.VK_C) {
         this.press(Gallery.TURNS);
      } else if (keyCode == KeyEvent.VK_X) {
         this.toggleTurn(g.selected);
      } else if (keyCode == KeyEvent.VK_ENTER || keyCode == KeyEvent.VK_SPACE) {
         this.pick(g.selected, true);
      } else if (keyCode >= KeyEvent.VK_0 && keyCode <= KeyEvent.VK_9) {
         this.pick(keyCode == KeyEvent.VK_0 ? 9 : keyCode - KeyEvent.VK_1, true);
      } else if (keyCode == KeyEvent.VK_LEFT || keyCode == KeyEvent.VK_P) {
         g.move(-1, 0);
      } else if (keyCode == KeyEvent.VK_RIGHT || keyCode == KeyEvent.VK_N) {
         g.move(1, 0);
      } else if (keyCode == KeyEvent.VK_UP || keyCode == KeyEvent.VK_DOWN) {
         g.move(0, keyCode == KeyEvent.VK_UP ? -1 : 1);
      }
   }

   @Override
   public void keyTyped(KeyEvent e) {
   }

   /** A press let go wakes the saver to the wall, except in the gallery (where letting go picks) and just after a pick. */
   private void clicked(MouseEvent e, boolean release) {
      if (this.asleep()) {
         this.wake(!release);
         return;
      }
      if (this.playing() && this.done(this.screen.getWidth(), this.screen.getHeight()).contains(e.getX(), e.getY())) {
         if (release) {
            this.saver.touch(null, false);
            this.play = false;
            this.wake(false);
         }
      } else if (this.playing()) {
         this.saver.touch(this.onSaver(e), !release);
      } else if (this.gallery != null) {
         if (release && this.wakeHeld) {
            this.wakeHeld = false;
            return;
         }
         this.wakeHeld = this.wakeHeld && release;
         int button = release ? this.gallery.button(e.getX(), e.getY()) : -1;
         int toPlay = release ? this.gallery.playAt(e.getX(), e.getY()) : -1;
         int turn = release ? this.gallery.turnAt(e.getX(), e.getY()) : -1;
         int index = release ? this.gallery.at(e.getX(), e.getY()) : -1;
         if (button >= 0) {
            this.press(button);
         } else if (toPlay >= 0) {
            this.pickToPlay(toPlay);
         } else if (turn >= 0) {
            this.toggleTurn(turn);
         } else if (index >= 0) {
            this.pick(index, true);
         }
      } else if (this.swipe != null) {
         if (release) {
            this.letGo();
         }
      } else if (!release) {
         // Not awake yet: a press let go where it is wakes it, one dragged sideways swipes to the saver beside.
         this.swipe = new Swipe(e.getX(), e.getY());
         this.slideFrom = this.swipe.onLeft(this.screen.getWidth()) ? this.settings.light : this.settings.speed;
      }
   }

   @Override
   public void mouseClicked(MouseEvent e) {
   }

   /** Play is on and a saver (not the gallery) is showing. */
   private boolean playing() {
      return this.play && this.gallery == null;
   }

   @Override
   public void mousePressed(MouseEvent e) {
      this.clicked(e, false);
   }

   @Override
   public void mouseReleased(MouseEvent e) {
      this.clicked(e, true);
   }

   @Override
   public void mouseEntered(MouseEvent e) {
   }

   @Override
   public void mouseExited(MouseEvent e) {
      if (this.playing()) {
         this.saver.pointerLeft();
      } else if (this.swipe != null) {
         this.letGo();
      } else if (!this.inGrace() && this.gallery == null) {
         this.wake(false);
      }
   }

   private boolean inGrace() {
      return System.currentTimeMillis() - this.startMillis < GRACE_MILLIS || this.justPicked();
   }

   /** Wakes to the wall once the mouse has really moved after the grace period. */
   private void mouseMovedTo(MouseEvent e, boolean down) {
      Point point = e.getLocationOnScreen();
      if (this.asleep()) {
         this.wake(down);
      } else if (this.playing()) {
         this.saver.touch(this.onSaver(e), down);
      } else if (this.swipe != null) {
         if (down && !this.swipe.released()) {
            this.follow(e.getX(), e.getY());
         }
      } else if (this.gallery != null) {
         int index = this.gallery.at(e.getX(), e.getY());
         if (index >= 0) {
            this.gallery.selected = index;
         }
      } else if (this.firstMouse == null || this.inGrace()) {
         this.firstMouse = point;
      } else if (this.firstMouse.distance(point) > 5.0) {
         this.wake(down);
      }
   }

   public static void main(String[] args) {
      SwingUtilities.invokeLater(Main::new);
   }

   @Override
   public void mouseDragged(MouseEvent e) {
      this.mouseMovedTo(e, true);
   }

   @Override
   public void mouseMoved(MouseEvent e) {
      this.mouseMovedTo(e, false);
   }
}
