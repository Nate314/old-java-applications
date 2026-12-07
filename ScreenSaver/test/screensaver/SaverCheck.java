package screensaver;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Random;

/** Self-check for the savers, the dot clock's digits, the corner hit and the settings file. Run with java -ea. */
public class SaverCheck {
   public static void main(String[] args) throws Exception {
      // Tile size: the original's greatest common factor where it gives sensible rows, otherwise about 9 rows.
      check(Tiles.autoSize(1920, 1080) == 120, "1920x1080 keeps the original 120 px");
      check(Tiles.autoSize(1366, 768) == 85, "1366x768 (factor 2) gets about 9 rows: " + Tiles.autoSize(1366, 768));
      check(Tiles.autoSize(400, 300) == 33, "400x300 (factor 100, only 3 rows) gets about 9 rows");

      // A tile cycle fills the grid one tile per 250 ms, then empties it.
      Tiles tiles = new Tiles(Tiles.GREEN_CIRCLES);
      tiles.reset(1920, 1080, new Random(1));
      check(tiles.tileCount() == 16 * 9, "16 x 9 tiles on 1920x1080: " + tiles.tileCount());
      tiles.tick(249);
      check(tiles.revealedCount() == 0, "nothing before 250 ms");
      tiles.tick(1);
      check(tiles.revealedCount() == 1, "one tile at 250 ms");
      tiles.tick(250.0 * (tiles.tileCount() - 1));
      check(tiles.revealedCount() == tiles.tileCount(), "full after one step per tile");
      tiles.tick(250.0 * 10);
      check(tiles.revealedCount() == tiles.tileCount() - 10, "then emptying");
      // Tiles spring in with a bounce and shrink away rather than blinking.
      Tiles spring = new Tiles(Tiles.GREEN_CIRCLES);
      spring.reset(900, 600, new Random(1));
      spring.tick(250);
      check(spring.revealedCount() == 1 && spring.scale(0) < 1e-9 && litPixels(shot(spring)) == 0, "a new tile starts from nothing");
      spring.tick(Tiles.IN_MILLIS / 2);
      check(spring.scale(0) > 1 && litPixels(shot(spring)) > 0, "halfway in it overshoots: " + spring.scale(0));
      spring.tick(Tiles.IN_MILLIS);
      check(spring.scale(0) == 1, "then sits at its size");
      spring.tick(250.0 * spring.tileCount() - Tiles.IN_MILLIS * 1.5 + 100);
      int last = spring.revealedCount();
      check(last == spring.tileCount() - 1 && spring.scale(last) > 0 && spring.scale(last) < 1, "a leaving tile shrinks: " + spring.scale(last));
      spring.tick(Tiles.OUT_MILLIS);
      check(spring.scale(last) == 0, "and is gone once shrunk");
      tiles.setSize(5);
      check(tiles.size() == Tiles.MIN_SIZE && tiles.revealedCount() == 0, "size floor, and a new cycle");

      // Every saver runs and paints at a desktop size and a phone size without throwing, and draws something.
      for (int[] size : new int[][] {{1920, 1080}, {375, 600}}) {
         for (Saver saver : savers()) {
            saver.reset(size[0], size[1], new Random(7));
            BufferedImage image = new BufferedImage(size[0], size[1], BufferedImage.TYPE_INT_RGB);
            boolean drew = false;
            for (int frame = 0; frame < 3000; frame++) {
               saver.tick(16 * (frame % 50 == 0 ? 6 : 1));
               if (frame % 100 == 99) {
                  Graphics2D g = image.createGraphics();
                  g.setColor(Color.BLACK);
                  g.fillRect(0, 0, size[0], size[1]);
                  saver.paint(g);
                  g.dispose();
                  drew |= litPixels(image) > 0;
               }
            }
            check(drew, saver.name() + " draws something at " + size[0] + "x" + size[1]);
         }
      }

      // Pipes clear the screen when it fills, so the list of pieces stays bounded.
      Pipes pipes = new Pipes();
      pipes.reset(1920, 1080, new Random(3));
      int most = 0;
      for (int i = 0; i < 20000; i++) {
         pipes.tick(Pipes.STEP_MILLIS);
         most = Math.max(most, pipes.pieceCount());
      }
      check(most > 50 && most < 2000, "pipes grow and get cleared: at most " + most + " pieces");

      // The dot clock's face and digits.
      check(DotClock.face(new Date(2026 - 1900, 10, 1, 9, 5)).equals(" 9:05"), "9:05 with a blank tens digit");
      check(DotClock.face(new Date(2026 - 1900, 10, 1, 0, 30)).equals("12:30"), "half past midnight is 12:30");
      check(DotClock.face(new Date(2026 - 1900, 10, 1, 23, 59)).equals("11:59"), "11:59 PM");
      String face = "12:34";
      check(!DotClock.dotOn(face, 0, 0, true) && DotClock.dotOn(face, 1, 0, true), "the 1's top dot is in the middle");
      check(DotClock.dotOn(face, 8, 1, true) && !DotClock.dotOn(face, 8, 2, true), "colon dots at rows 1 and 3");
      check(!DotClock.dotOn(face, 8, 1, false), "the colon blinks");
      check(!DotClock.dotOn(" 9:05", 0, 0, true), "a blank digit has no dots");
      for (int c = 0; c < DotClock.COLUMNS; c++) {
         for (int r = 0; r < 5; r++) {
            check(!DotClock.dotOn("88:88", c, r, true) || DotClock.hasDot(c, r), "a lit dot is never in a gap");
         }
      }
      check(!DotClock.hasDot(3, 0) && !DotClock.hasDot(13, 4) && !DotClock.hasDot(8, 2), "gaps have no dots");
      for (String[] digit : DotClock.DIGITS) {
         check(digit.length == 5 && digit[0].length() == 3, "digits are 3 x 5");
      }

      // The logo aimed straight at a corner counts one corner hit; a plain bounce counts none.
      BouncingLogo logo = new BouncingLogo();
      logo.reset(800, 600, new Random(5));
      logo.place(100, 50, 5, 5, -0.1, -0.1);
      logo.tick(100);
      check(logo.corners() == 1, "one corner hit: " + logo.corners());
      logo.place(100, 50, 5, 300, -0.1, 0.1);
      logo.tick(100);
      check(logo.corners() == 1, "a side bounce is not a corner");

      // Settings round-trip and survive damaged lines.
      File file = File.createTempFile("screensaver", ".txt");
      file.deleteOnExit();
      Settings settings = new Settings(file);
      settings.saver = 5;
      settings.cycle = false;
      settings.speed = 2.5;
      settings.tileSize = 64;
      settings.light = 0.35;
      settings.save();
      Settings loaded = new Settings(file);
      loaded.load();
      check(loaded.saver == 5 && !loaded.cycle && loaded.speed == 2.5 && loaded.tileSize == 64 && loaded.light == 0.35, "settings round-trip");
      try (java.io.FileWriter out = new java.io.FileWriter(file)) {
         out.write("saver x\nspeed 99999\ngarbage\ncycle off\nlight NaN\n");
      }
      Settings damaged = new Settings(file);
      damaged.load();
      check(damaged.saver == 0 && damaged.speed == Main.MAX_SPEED && !damaged.cycle && damaged.light == 1, "damaged lines keep defaults");
      try (java.io.FileWriter out = new java.io.FileWriter(file)) {
         out.write("light -3\n");
      }
      Settings dark = new Settings(file);
      dark.load();
      check(dark.light == Swipe.MIN_LIGHT, "a light below the dimmest is read as the dimmest, never black");
      Settings missing = new Settings(new File(file.getPath() + ".missing"));
      missing.load();
      check(missing.cycle && missing.speed == 1.0 && missing.light == 1, "no file: defaults");

      // Turns: savers left out are skipped by the cycling, the last one in stays in, and the choice is kept.
      Settings turns = new Settings(file);
      turns.toggleTurn(1, 11);
      turns.toggleTurn(2, 11);
      check(turns.nextInTurn(0, 11) == 3, "the turn after 1 skips 2 and 3 left out: " + turns.nextInTurn(0, 11));
      check(turns.nextInTurn(10, 11) == 0, "round the list from the last");
      turns.save();
      Settings kept = new Settings(file);
      kept.load();
      check(kept.out.equals(turns.out), "left out savers round-trip: " + kept.out);
      turns.toggleTurn(2, 11);
      check(!turns.out.get(2), "ticked back in");
      for (int i = 0; i < 11; i++) {
         turns.toggleTurn(i, 11);
      }
      check(turns.out.get(0, 11).cardinality() == 10, "the last saver in stays in: " + turns.out);
      int only = turns.out.nextClearBit(0);
      check(turns.nextInTurn(only, 11) == only, "with one in turn it follows itself");
      try (java.io.FileWriter out = new java.io.FileWriter(file)) {
         out.write("skip 99999999\nskip -3\nskip x\nskip 4\n");
      }
      Settings badSkips = new Settings(file);
      badSkips.load();
      check(badSkips.out.cardinality() == 1 && badSkips.out.get(4), "damaged skip lines ignored: " + badSkips.out);

      checkTank();
      checkMaze();
      checkGallery();
      checkPlay();
      checkFireworks();
      checkLife();
      checkMusic();
      checkCalm();
      checkSwipe();
      checkMirror();
      checkNote();
      checkSleep();
      checkAway();

      System.out.println("SaverCheck passed");
   }

   /** Calm (less motion asked for): moving savers slowed right down, tiles kept from flickering, slow settings kept. */
   private static void checkCalm() {
      Saver stars = new Starfield();
      Saver circles = new Tiles(Tiles.GREEN_CIRCLES);
      check(Main.speedFor(stars, 1, true) == Main.CALM_MOTION_SPEED, "calm: the stars slowed at 1x");
      check(Main.speedFor(stars, 0.2, true) == 0.2, "calm: a slower setting stays");
      check(Main.speedFor(stars, 20, false) == Main.MAX_MOTION_SPEED, "not calm: the moving savers still stop at 8x");
      check(Main.speedFor(circles, 250, true) == Main.CALM_TILE_SPEED, "calm: tiles no faster than 4x");
      check(Main.speedFor(circles, 250, false) == 250, "not calm: tiles up to 250x");
      check(Main.speedText(1, 0.35, true).equals("1.0x (calm, for less motion: 0.35x)"), "calm: the caption says so");
      check(Main.speedText(20, 8, false).equals("20.0x"), "not calm: the 8x stop is not called calm");
      check(!Main.calm(), "the desktop JDK never asks for calm");
      // Calm Maze: the walk from above, with the lantern and the orb on it and the rooms walked lit.
      Maze maze = new Maze();
      maze.reset(900, 600, new Random(8));
      maze.tick(20_000);
      BufferedImage image = new BufferedImage(900, 600, BufferedImage.TYPE_INT_RGB);
      Graphics2D g = image.createGraphics();
      maze.paintAbove(g, 900, 600);
      g.dispose();
      int lantern = 0;
      int orb = 0;
      int walked = 0;
      for (int y = 0; y < 600; y++) {
         for (int x = 0; x < 900; x++) {
            int rgb = image.getRGB(x, y) & 0xffffff;
            lantern += rgb == 0xfff8dc ? 1 : 0;
            orb += rgb == 0xffc43c ? 1 : 0;
            walked += rgb == 0x5c4622 ? 1 : 0;
         }
      }
      check(lantern > 0 && orb > 0 && walked > 0, "calm maze from above: lantern " + lantern + ", orb " + orb + ", walked " + walked);
   }

   /** The gallery (G): twelve same-sized screens inside the window, under the header, never overlapping; keys move. */
   private static void checkGallery() {
      for (int[] size : new int[][] {{1920, 1080}, {375, 600}, {900, 600}, {400, 700}}) {
         java.awt.Rectangle[] cells = Gallery.layout(size[0], size[1], savers().size(), 16 / 9.0);
         String at = " at " + size[0] + "x" + size[1];
         for (int i = 0; i < cells.length; i++) {
            java.awt.Rectangle c = cells[i];
            check(c.x >= 0 && c.y > Gallery.textSize(size[0], size[1]) * 2 && c.x + c.width <= size[0]
               && c.y + c.height + Gallery.textSize(size[0], size[1]) * 2 <= size[1], "screen " + i + " fits" + at + ": " + c);
            check(c.width == cells[0].width && c.height == cells[0].height && c.width > 40, "screens the same size" + at);
            for (int j = 0; j < i; j++) {
               check(!c.intersects(cells[j]), "screens " + j + " and " + i + " apart" + at);
            }
         }
         java.awt.Rectangle[] buttons = Gallery.buttons(size[0], size[1]);
         for (int k = 0; k < buttons.length; k++) {
            java.awt.Rectangle r = buttons[k];
            check(r.x >= 0 && r.x + r.width <= size[0] && r.y + r.height <= size[1] && r.height >= 22 && r.width >= 80,
               "button " + k + " inside the window and big enough to tap" + at + ": " + r);
            check(k == 0 || !r.intersects(buttons[k - 1]), "buttons apart" + at);
            for (java.awt.Rectangle c : cells) {
               check(r.y >= c.y + c.height + Gallery.textSize(size[0], size[1]) * 2, "button " + k + " under every screen and name" + at);
            }
         }
         for (java.awt.Rectangle c : cells) {
            java.awt.Rectangle b = Gallery.badge(c, Gallery.textSize(size[0], size[1]));
            check(c.contains(b) && b.height >= 16 && b.width >= 36, "the Play badge inside its screen and tappable" + at + ": " + b);
            java.awt.Rectangle t = Gallery.turnBox(c, Gallery.textSize(size[0], size[1]));
            check(c.contains(t) && t.height >= 16 && t.width >= 44 && !t.intersects(b), "the In turn box inside its screen, tappable, apart from Play" + at + ": " + t);
         }
         System.out.println("Gallery" + at + ": " + Gallery.columns(cells) + " across, " + cells[0].width + "x" + cells[0].height);
      }
      check(Gallery.columns(Gallery.layout(1920, 1080, savers().size(), 16 / 9.0)) == 4, "four across on 1920x1080 (larger than five)");
      List<Saver> list = savers();
      for (Saver s : list) {
         s.reset(1920, 1080, new Random(5));
         s.tick(2000);
      }
      Gallery gallery = new Gallery(list, 0);
      BufferedImage image = new BufferedImage(960, 540, BufferedImage.TYPE_INT_RGB);
      Graphics2D g = image.createGraphics();
      gallery.paint(g, 960, 540, 1920, 1080);
      g.dispose();
      for (int i = 0; i < list.size(); i++) {
         java.awt.Rectangle c = gallery.cell(i);
         check(gallery.at(c.x + c.width / 2, c.y + c.height / 2) == i, "a click on screen " + i + " picks it");
         check(litPixels(image.getSubimage(c.x, c.y, c.width, c.height)) > 0, list.get(i).name() + " shows on its little screen");
      }
      check(gallery.at(0, 0) == -1, "a click on the header picks nothing");
      for (int i = 0; i < list.size(); i++) {
         java.awt.Rectangle c = gallery.cell(i);
         java.awt.Rectangle b = Gallery.badge(c, Gallery.textSize(960, 540));
         check(gallery.playAt(b.x + b.width / 2, b.y + b.height / 2) == i, "a click on screen " + i + "'s Play badge plays with it");
         check(gallery.playAt(c.x + c.width / 4, c.y + c.height / 4) == -1, "the rest of screen " + i + " is for watching");
      }
      java.awt.Rectangle[] buttons = Gallery.buttons(960, 540);
      for (int k = 0; k < buttons.length; k++) {
         java.awt.Rectangle r = buttons[k];
         check(gallery.button(r.x + r.width / 2, r.y + r.height / 2) == k && gallery.at(r.x + r.width / 2, r.y + r.height / 2) == -1
            && gallery.playAt(r.x + r.width / 2, r.y + r.height / 2) == -1, "a click on button " + k + " presses only it");
         check(litPixels(image.getSubimage(r.x, r.y, r.width, r.height)) > 0, "button " + k + " is drawn");
      }
      check(gallery.button(0, 0) == -1, "a click on the header presses no button");
      for (int i = 0; i < list.size(); i++) {
         java.awt.Rectangle t = Gallery.turnBox(gallery.cell(i), Gallery.textSize(960, 540));
         check(gallery.turnAt(t.x + t.width / 2, t.y + t.height / 2) == i && gallery.playAt(t.x + t.width / 2, t.y + t.height / 2) == -1,
            "a click on screen " + i + "'s In turn box presses only it");
      }
      // Left out of the turns: the screen dims and the box empties, the rest stay as they were.
      java.awt.Rectangle first = gallery.cell(0);
      java.awt.Rectangle box = Gallery.turnBox(first, Gallery.textSize(960, 540));
      int greenBefore = greenPixels(image.getSubimage(box.x, box.y, box.width, box.height));
      gallery.out.set(0);
      BufferedImage dimmed = new BufferedImage(960, 540, BufferedImage.TYPE_INT_RGB);
      g = dimmed.createGraphics();
      gallery.paint(g, 960, 540, 1920, 1080);
      g.dispose();
      check(greenBefore > 20 && greenPixels(dimmed.getSubimage(box.x, box.y, box.width, box.height)) < greenBefore / 4,
         "a saver left out has an empty box: " + greenBefore);
      // The Aquarium's screen under its box and left of its Play badge.
      java.awt.Rectangle tank = gallery.cell(8);
      java.awt.Rectangle chip = Gallery.turnBox(tank, Gallery.textSize(960, 540));
      java.awt.Rectangle mid = new java.awt.Rectangle(tank.x, chip.y + chip.height, tank.width / 2 - 4, tank.y + tank.height - chip.y - chip.height);
      long lit = brightness(image.getSubimage(mid.x, mid.y, mid.width, mid.height));
      check(lit > 0 && brightness(dimmed.getSubimage(mid.x, mid.y, mid.width, mid.height)) == lit, "a saver in turn is not dimmed");
      gallery.out.set(8);
      g = dimmed.createGraphics();
      gallery.paint(g, 960, 540, 1920, 1080);
      g.dispose();
      long dim = brightness(dimmed.getSubimage(mid.x, mid.y, mid.width, mid.height));
      check(dim < lit / 2, "a saver left out is dimmed on the wall: " + dim + " of " + lit);
      gallery.out.clear();
      gallery.move(-1, 0);
      int last = list.size() - 1;
      check(gallery.selected == last, "Left from the first wraps to the last");
      gallery.move(0, -1);
      int across = Gallery.columns(Gallery.layout(960, 540, list.size(), 16 / 9.0));
      check(gallery.selected == last - across, "Up goes a row up (" + across + " across): " + gallery.selected);
      gallery.move(0, -1);
      gallery.move(0, -1);
      check(gallery.selected == last % across, "Up on the top row stays: " + gallery.selected);
   }

   /** Life: Conway's rules on a board that wraps round, new life sown when it settles, and drawing in play. */
   private static void checkLife() {
      Life life = new Life();
      life.reset(900, 600, new Random(6));
      check(life.population() > life.cells() / 5 && life.population() < life.cells() / 2, "a random soup to start: " + life.population());
      // A blinker lying across the left and right edges turns upright on the edge column.
      life.clear();
      int last = life.columns() - 1;
      life.bear(last, 5, 0);
      life.bear(0, 5, 0);
      life.bear(1, 5, 0);
      life.step(0);
      check(life.population() == 3 && life.alive(0, 4) && life.alive(0, 5) && life.alive(0, 6) && !life.alive(last, 5) && !life.alive(1, 5),
         "a blinker across the edge turns, wrapping round");
      // An empty board settles at once: new life is sown and grows.
      life.clear();
      for (int i = 0; i < 3; i++) {
         life.step(0);
      }
      check(life.sown() >= 1 && life.population() > 0, "an empty board is sown: " + life.population());
      // Ten minutes at 1920x1080: one generation per step, never dying out, never full, sown again as it settles.
      Life run = new Life();
      run.reset(1920, 1080, new Random(3));
      int fewest = Integer.MAX_VALUE;
      int most = 0;
      for (int frame = 0; frame < 600_000 / 16; frame++) {
         run.tick(16);
         if (frame > 100) {
            fewest = Math.min(fewest, run.population());
            most = Math.max(most, run.population());
         }
      }
      System.out.println("Life: " + fewest + " to " + most + " of " + run.cells() + " alive over ten minutes, sown " + run.sown() + " times");
      check(Math.abs(run.generation() - 600_000 / Life.STEP_MILLIS) <= 1, "one generation per 160 ms: " + run.generation());
      check(fewest > 0 && most < run.cells() / 2 && run.sown() >= 1, "alive for ten minutes: " + fewest + " to " + most + " of " + run.cells()
         + ", sown " + run.sown() + " times");
      Life fast = new Life();
      fast.reset(1920, 1080, new Random(3));
      fast.tick(60_000);
      check(fast.generation() == 50, "a long pause runs at most 50 generations: " + fast.generation());
      // Play (T): a held drag draws living beads all along its way, and stops when let go.
      Life play = new Life();
      play.reset(1000, 800, new Random(2));
      play.clear();
      play.touch(new Point(300, 400), true);
      play.touch(new Point(700, 400), true);
      check(play.aliveAt(300, 400) && play.aliveAt(500, 400) && play.aliveAt(700, 400), "a drag draws all along its way");
      int drawn = play.population();
      play.touch(new Point(700, 400), false);
      play.touch(new Point(500, 200), false);
      check(play.population() == drawn && !play.aliveAt(500, 200), "nothing drawn without a press: " + drawn);
   }

   /** Fireworks: rockets burst at the top of their climb, a finale every 30 s, sparks bounded, and a press sends one there. */
   private static void checkFireworks() {
      Fireworks show = new Fireworks();
      show.reset(1920, 1080, new Random(9));
      int most = 0;
      int before = 0;
      for (int frame = 0; frame < 20_000 / 16 - 2; frame++) {
         show.tick(16);
         most = Math.max(most, show.sparkCount());
      }
      before = show.bursts();
      check(before >= 8, "rockets go up and burst on their own: " + before + " in 20 s");
      int rockets = 0;
      for (int frame = 0; frame < 3000 / 16; frame++) {
         show.tick(16);
         rockets = Math.max(rockets, show.rocketCount());
      }
      check(rockets >= Fireworks.FINALE_ROCKETS && show.bursts() - before >= Fireworks.FINALE_ROCKETS, "the finale at 20 s: " + rockets + " up at once");
      for (int frame = 0; frame < 120_000 / 16; frame++) {
         show.tick(16);
         most = Math.max(most, show.sparkCount());
      }
      check(most > 100 && most <= Fireworks.MAX_SPARKS, "sparks fly and stay bounded: at most " + most);
      // A fast speed ticks in big steps: a rocket still climbs to its top and bursts, never off the screen.
      Fireworks fast = new Fireworks();
      fast.reset(1920, 1080, new Random(2));
      fast.launchAt(960, 300);
      fast.tick(5000);
      check(fast.bursts() >= 1 && fast.rocketCount() <= 3, "a big step still bursts the rockets");
      // Play (T): a press sends a rocket that bursts where it was pressed; held, more follow.
      Fireworks play = new Fireworks();
      play.reset(1000, 800, new Random(4));
      play.touch(new Point(700, 250), true);
      check(play.rocketCount() >= 1, "a press sends a rocket up");
      for (int frame = 0; frame < 1000 / 16; frame++) {
         play.touch(new Point(700, 250), true);
         play.tick(16);
      }
      play.touch(new Point(700, 250), false);
      check(play.bursts() + play.rocketCount() >= 4, "held, a volley follows: " + (play.bursts() + play.rocketCount()));
      Fireworks aimed = new Fireworks();
      aimed.reset(1000, 800, new Random(4));
      aimed.launchAt(300, 200);
      BufferedImage image = new BufferedImage(1000, 800, BufferedImage.TYPE_INT_RGB);
      for (int frame = 0; aimed.bursts() == 0 && frame < 500; frame++) {
         aimed.tick(4);
      }
      Graphics2D g = image.createGraphics();
      aimed.paint(g);
      g.dispose();
      int near = 0;
      for (int y = 170; y < 230; y++) {
         for (int x = 270; x < 330; x++) {
            Color c = new Color(image.getRGB(x, y));
            near += c.getRed() + c.getGreen() + c.getBlue() > 300 ? 1 : 0;
         }
      }
      check(aimed.bursts() == 1 && near > 0, "a rocket bursts where it was aimed: " + near + " bright pixels there");
   }

   /** Play (T): what the pointer does to each saver, and that letting go or a reset puts it back. */
   private static void checkPlay() {
      double[] none = Saver.away(10, 10, null, 50, 20);
      double[] near = Saver.away(110, 100, new Point(100, 100), 50, 20);
      double[] far = Saver.away(200, 100, new Point(100, 100), 50, 20);
      check(none[0] == 0 && none[1] == 0 && far[0] == 0, "nothing is pushed with no pointer or out of reach");
      check(near[0] > 0 && Math.abs(near[1]) < 1e-9 && near[0] < 20, "a thing right of the pointer is pushed right: " + near[0]);
      check(Saver.away(100, 100, new Point(100, 100), 50, 20)[1] == -20, "on the pointer, pushed straight up the most");

      // The tile savers and the dot clock paint differently with the pointer over them, and the same after it goes.
      for (Saver s : Arrays.asList(new Tiles(Tiles.BRIGHT_CIRCLES), new DotClock(() -> new Date(2026 - 1900, 10, 2, 12, 34)))) {
         s.reset(900, 600, new Random(3));
         s.tick(60_000);
         BufferedImage before = shot(s);
         s.touch(new Point(450, 300), false);
         BufferedImage pushed = shot(s);
         s.touch(null, false);
         check(!same(before, pushed) && same(before, shot(s)), s.name() + ": the pointer pushes things aside, and they come back");
      }

      // Starfield: the stars stream out of a point most of the way to the pointer, then back to the middle.
      Starfield stars = new Starfield();
      stars.reset(1000, 600, new Random(1));
      stars.touch(new Point(900, 100), true);
      for (int i = 0; i < 200; i++) {
         stars.tick(16);
      }
      double[] c = stars.center();
      check(Math.abs(c[0] - 820) < 5 && Math.abs(c[1] - 140) < 5, "stars come from near the pointer: " + c[0] + "," + c[1]);
      stars.touch(null, false);
      for (int i = 0; i < 200; i++) {
         stars.tick(16);
      }
      c = stars.center();
      check(Math.abs(c[0] - 500) < 5 && Math.abs(c[1] - 300) < 5, "and from the middle once it goes");

      // Mystify: held, the corners speed up toward the pointer, at most three times their speed; let go, they slow back.
      Mystify mystify = new Mystify();
      mystify.reset(900, 600, new Random(2));
      mystify.touch(new Point(450, 300), true);
      mystify.tick(3000);
      boolean faster = false;
      boolean capped = true;
      for (int s = 0; s < 2; s++) {
         for (int k = 0; k < 4; k++) {
            faster |= mystify.speed(s, k) > mystify.cruise(s, k) * 1.5;
            capped &= mystify.speed(s, k) <= mystify.cruise(s, k) * 3 + 1e-9;
         }
      }
      check(faster && capped, "held, the corners speed up, up to three times");
      mystify.touch(null, false);
      mystify.tick(20_000);
      boolean back = true;
      for (int s = 0; s < 2; s++) {
         for (int k = 0; k < 4; k++) {
            back &= Math.abs(mystify.speed(s, k) - mystify.cruise(s, k)) < mystify.cruise(s, k) * 0.05;
         }
      }
      check(back, "let go, the corners slow back to their own speed");

      // Pipes: a press on a free cell starts a pipe there, and held, it grows to the pointer.
      Pipes pipes = new Pipes();
      pipes.reset(900, 600, new Random(4));
      pipes.touch(new Point(20, 20), true);
      check(pipes.head()[0] == 0 && pipes.head()[1] == 0, "a press starts a pipe at the top left cell");
      pipes.touch(new Point(880, 580), true);
      for (int i = 0; i < 60; i++) {
         pipes.tick(Pipes.STEP_MILLIS);
      }
      int[] head = pipes.head();
      check(head[0] == 23 && head[1] == 15, "held, the pipe grows to the pointer and waits there: " + head[0] + "," + head[1]);
      pipes.touch(null, false);

      // Bouncing logo: a press off it does nothing; on it, it is held and follows; thrown, it flies fast, then slows.
      BouncingLogo logo = new BouncingLogo();
      logo.reset(900, 600, new Random(6));
      logo.place(100, 50, 400, 300, 0.1, 0.08);
      double drift = Math.hypot(0.1, 0.08);
      logo.touch(new Point(10, 10), true);
      check(!logo.held(), "a press off the logo does not pick it up");
      logo.touch(new Point(10, 10), false);
      logo.touch(new Point(450, 320), true);
      check(logo.held(), "a press on the logo picks it up");
      for (int i = 1; i <= 10; i++) {
         logo.tick(16);
         logo.touch(new Point(450 - i * 10, 320 - i * 6), true);
      }
      check(Math.abs(logo.at()[0] - 300) < 1 && Math.abs(logo.at()[1] - 240) < 1, "held, the logo follows the pointer");
      logo.touch(new Point(350, 260), false);
      check(!logo.held() && logo.speed() > 0.4, "thrown, it flies fast: " + logo.speed());
      logo.tick(16);
      check(logo.at()[0] < 300, "the way it was thrown");
      for (int i = 0; i < 1000; i++) {
         logo.tick(16);
      }
      check(Math.abs(logo.speed() - logo.cruise()) < 1e-9, "then slows back to its drift");

      // Aquarium: one press drops one pinch of flakes, where it was.
      Aquarium tank = new Aquarium(new Tank(), () -> new Date(2026 - 1900, 10, 2, 12, 0), () -> { });
      tank.reset(900, 600, new Random(7));
      tank.touch(new Point(300, 300), true);
      int pinch = tank.flakeCount();
      tank.touch(new Point(310, 300), true);
      check(pinch > 0 && tank.flakeCount() == pinch, "a press drops one pinch, a drag no more");
      tank.touch(new Point(310, 300), false);
      tank.touch(new Point(600, 300), true);
      check(tank.flakeCount() == pinch * 2, "the next press drops another");

      // Maze: held, the walker takes three times the steps.
      Maze slow = new Maze();
      Maze quick = new Maze();
      slow.reset(900, 600, new Random(8));
      quick.reset(900, 600, new Random(8));
      quick.touch(new Point(1, 1), true);
      for (int i = 0; i < 300; i++) {
         slow.tick(16);
         quick.tick(16);
      }
      check(quick.steps > slow.steps * 2, "held, the walker hurries: " + quick.steps + " vs " + slow.steps);

      for (Saver s : savers()) {
         check(!Main.playHint(s).isEmpty(), s.name() + " says what the mouse does");
      }
   }

   private static BufferedImage shot(Saver s) {
      BufferedImage image = new BufferedImage(900, 600, BufferedImage.TYPE_INT_RGB);
      Graphics2D g = image.createGraphics();
      s.paint(g);
      g.dispose();
      return image;
   }

   private static boolean same(BufferedImage a, BufferedImage b) {
      for (int y = 0; y < a.getHeight(); y++) {
         for (int x = 0; x < a.getWidth(); x++) {
            if (a.getRGB(x, y) != b.getRGB(x, y)) {
               return false;
            }
         }
      }
      return true;
   }

   /** Music (M): silent until switched on; then every saver rings notes of the one scale, never faster than its gap. */
   private static void checkMusic() {
      List<int[]> heard = new java.util.ArrayList<>();
      int[] open = new int[1];
      Music.listen(new Music.Voice() {
         @Override
         public void on(int part, int note, int velocity) {
            heard.add(new int[] {part, note, velocity});
            open[0]++;
         }

         @Override
         public void off(int part, int note) {
            open[0]--;
         }
      });
      List<Saver> list = savers();
      Music.live(false);
      for (Saver s : list) {
         s.reset(1920, 1080, new Random(3));
         for (int frame = 0; frame < 1000; frame++) {
            s.tick(16);
            Music.tick(16);
         }
      }
      check(heard.isEmpty(), "no music until M");
      Music.live(true);
      for (Saver s : list) {
         heard.clear();
         s.reset(1920, 1080, new Random(3));
         // The logo learns its size from its first paint.
         s.paint(new BufferedImage(1920, 1080, BufferedImage.TYPE_INT_RGB).createGraphics());
         for (int frame = 0; frame < 4000; frame++) {
            s.tick(16 * (s instanceof Tiles ? 40 : 1));
            Music.tick(16);
         }
         System.out.println("Music: " + s.name() + ", " + heard.size() + " notes in 64 s");
         check(!heard.isEmpty(), s.name() + " plays music");
         // 64 s of real time: even the beads at 40x speed (160 tiles a second) keep to one note per 0.06 s.
         check(heard.size() <= 64 / 0.06 + 40, s.name() + " is not a buzz: " + heard.size() + " notes");
         for (int[] n : heard) {
            check(n[1] >= 36 && n[1] <= 108 && java.util.Arrays.asList(0, 2, 4, 7, 9).contains(n[1] % 12),
               s.name() + " stays in the pentatonic scale: " + n[1]);
            check(n[2] > 0 && n[2] <= 127, "a fair loudness");
         }
      }
      check(Music.sounding() <= 32, "a bounded number of notes held");
      // The next saver, previewing in its corner while cycling, ticks quietly: it rings nothing and cuts no note short.
      int held = Music.sounding();
      heard.clear();
      Saver next = list.get(0);
      next.reset(1920, 1080, new Random(4));
      for (int frame = 0; frame < 1000; frame++) {
         Music.quietly(() -> next.tick(16 * 40));
      }
      check(heard.isEmpty() && Music.sounding() == held && Music.live(), "a previewing saver is quiet: " + heard.size() + " notes");
      Music.live(false);
      check(Music.sounding() == 0 && open[0] == 0, "off lets every note go: " + open[0]);
      Music.listen(null);
   }

   /** The away note (A): steps round to none, says how long its owner has been away, stays on screen as it drifts, and is kept. */
   private static void checkNote() throws Exception {
      int note = 0;
      for (int i = 1; i < Note.NOTES.length; i++) {
         note = Note.next(note);
         check(note == i && Note.NOTES[note] != null && Note.chip(note).equals("Note: " + Note.NOTES[note]), "the next note: " + Note.chip(note));
      }
      check(Note.next(note) == 0 && Note.chip(0).equals("Note: off"), "and round to none");
      Date left = new Date(2026 - 1900, 10, 2, 14, 5);
      check(Note.since(left, new Date(left.getTime() + 30_000)).equals("Away since 2:05, just now"), Note.since(left, new Date(left.getTime() + 30_000)));
      check(Note.since(left, new Date(left.getTime() + 12 * 60_000)).equals("Away since 2:05, 12 min"), "twelve minutes away");
      check(Note.since(left, new Date(left.getTime() + 95 * 60_000)).equals("Away since 2:05, 1 h 35 min"), "over an hour away");
      check(Note.since(left, new Date(left.getTime() - 60_000)).endsWith("just now"), "a clock set back is not a negative time");
      for (int[] size : new int[][] {{1920, 1080}, {390, 800}, {800, 390}, {900, 600}}) {
         String at = " at " + size[0] + "x" + size[1];
         java.awt.Rectangle first = null;
         for (double millis = 0; millis < 120_000; millis += 1_000) {
            BufferedImage image = new BufferedImage(size[0], size[1], BufferedImage.TYPE_INT_RGB);
            Graphics2D g = image.createGraphics();
            java.awt.Rectangle r = Note.paint(g, 5, left, new Date(left.getTime() + 95 * 60_000), size[0], size[1], millis);
            g.dispose();
            check(r.x >= 0 && r.y >= 0 && r.x + r.width <= size[0] && r.y + r.height <= size[1], "the note stays on the screen" + at + ": " + r);
            check(greenPixels(image.getSubimage(r.x, r.y, r.width, r.height)) > r.width * r.height / 60, "the note is written in green" + at);
            first = first == null ? r : first;
            if (millis == 20_000) {
               check(r.getLocation().distance(first.getLocation()) > Math.min(size[0], size[1]) / 10.0, "the note drifts" + at);
            }
         }
      }
      // The Note chip on the wall: inside the header, clear of every screen and button, big enough to tap.
      for (int[] size : new int[][] {{1920, 1080}, {375, 600}, {900, 600}, {400, 700}, {800, 390}}) {
         String at = " at " + size[0] + "x" + size[1];
         java.awt.Rectangle chip = Gallery.noteChip(size[0], size[1]);
         check(chip.x >= 0 && chip.y >= 0 && chip.x + chip.width <= size[0] && chip.height >= 22 && chip.width >= 80, "the Note chip fits and can be tapped" + at + ": " + chip);
         for (java.awt.Rectangle c : Gallery.layout(size[0], size[1], savers().size(), 16 / 9.0)) {
            check(!chip.intersects(c), "the Note chip clear of the screens" + at);
         }
         for (java.awt.Rectangle b : Gallery.buttons(size[0], size[1])) {
            check(!chip.intersects(b), "the Note chip clear of the buttons" + at);
         }
         List<Saver> list = savers();
         for (Saver s : list) {
            s.reset(1920, 1080, new Random(5));
         }
         Gallery gallery = new Gallery(list, 0);
         gallery.note = 2;
         BufferedImage image = new BufferedImage(size[0], size[1], BufferedImage.TYPE_INT_RGB);
         Graphics2D g = image.createGraphics();
         gallery.paint(g, size[0], size[1], 1920, 1080);
         g.dispose();
         check(gallery.button(chip.x + chip.width / 2, chip.y + chip.height / 2) == Gallery.NOTE, "a click on the Note chip presses it" + at);
         check(greenPixels(image.getSubimage(chip.x, chip.y, chip.width, chip.height)) > chip.width * chip.height / 30, "the Note chip is lit with a note on" + at);
      }
      File file = File.createTempFile("screensaver-note", ".txt");
      file.deleteOnExit();
      Settings settings = new Settings(file);
      check(settings.note == 0, "no note at first");
      settings.note = 3;
      settings.save();
      Settings kept = new Settings(file);
      kept.load();
      check(kept.note == 3, "the note is kept");
      try (java.io.FileWriter out = new java.io.FileWriter(file)) {
         out.write("note 99\n");
      }
      Settings bad = new Settings(file);
      bad.load();
      check(bad.note == 0, "a damaged note line is no note");
   }

   /** The sleep timer (Z): its choices, the winding down of light, music and speed, and its chip on the wall. */
   private static void checkSleep() {
      int choice = 0;
      for (int minutes : new int[] {15, 30, 60}) {
         choice = Sleep.next(choice);
         check(Sleep.MINUTES[choice] == minutes && Sleep.chip(choice, minutes * 60_000.0).equals("Sleep: " + minutes + " min"), "the next sleep timer: " + Sleep.chip(choice, minutes * 60_000.0));
      }
      check(Sleep.next(choice) == 0 && Sleep.chip(0, 0).equals("Sleep: off"), "and round to off");
      check(Sleep.chip(1, 61_000).equals("Sleep: 2 min") && Sleep.chip(1, 500).equals("Sleep: 1 min"), "minutes left rounded up, never 0");
      check(Sleep.left(30 * 60_000) == 1 && Sleep.left(Sleep.WIND_MILLIS) == 1 && Sleep.speed(Sleep.WIND_MILLIS) == 1, "nothing winds down before the last ten minutes");
      check(Math.abs(Sleep.left(Sleep.WIND_MILLIS / 2) - 0.5) < 1e-9, "half the light halfway through the winding down");
      check(Sleep.left(0) == 0 && Sleep.left(-5_000) == 0 && Sleep.speed(0) == Sleep.SLOWEST, "dark, and at the slowest, at the end");
      double was = 2;
      for (double millis = Sleep.WIND_MILLIS; millis >= 0; millis -= 10_000) {
         check(Sleep.left(millis) <= was && Sleep.speed(millis) >= Sleep.SLOWEST && Sleep.speed(millis) <= 1, "it only ever winds down");
         was = Sleep.left(millis);
      }
      // The music winds down with it.
      List<Integer> velocities = new java.util.ArrayList<>();
      Music.listen(new Music.Voice() {
         @Override
         public void on(int part, int note, int velocity) {
            velocities.add(velocity);
         }

         @Override
         public void off(int part, int note) {
         }
      });
      Music.live(true);
      Music.tick(1_000);
      Music.ring(Music.BEADS, 0.5, 1);
      Music.volume(0.5);
      Music.tick(1_000);
      Music.ring(Music.BEADS, 0.5, 1);
      Music.volume(0);
      Music.tick(1_000);
      check(!Music.ring(Music.BEADS, 0.5, 1), "no note once the music has wound down");
      Music.volume(1);
      Music.live(false);
      Music.listen(null);
      check(velocities.size() == 2 && velocities.get(0) == 100 && velocities.get(1) == 50, "half the volume, half as hard: " + velocities);
      // The Sleep chip on the wall: inside the header beside the Note chip, clear of everything else, big enough to tap.
      for (int[] size : new int[][] {{1920, 1080}, {375, 600}, {900, 600}, {400, 700}, {800, 390}}) {
         String at = " at " + size[0] + "x" + size[1];
         java.awt.Rectangle chip = Gallery.sleepChip(size[0], size[1]);
         check(chip.x > size[0] / 3 && chip.y >= 0 && chip.height >= 22 && chip.width >= 70, "the Sleep chip fits and can be tapped" + at + ": " + chip);
         check(!chip.intersects(Gallery.noteChip(size[0], size[1])), "the Sleep chip clear of the Note chip" + at);
         for (java.awt.Rectangle c : Gallery.layout(size[0], size[1], savers().size(), 16 / 9.0)) {
            check(!chip.intersects(c), "the Sleep chip clear of the screens" + at);
         }
         for (java.awt.Rectangle b : Gallery.buttons(size[0], size[1])) {
            check(!chip.intersects(b), "the Sleep chip clear of the buttons" + at);
         }
         List<Saver> list = savers();
         for (Saver s : list) {
            s.reset(1920, 1080, new Random(5));
         }
         Gallery gallery = new Gallery(list, 0);
         gallery.sleep = Sleep.chip(2, 23 * 60_000.0);
         BufferedImage image = new BufferedImage(size[0], size[1], BufferedImage.TYPE_INT_RGB);
         Graphics2D g = image.createGraphics();
         gallery.paint(g, size[0], size[1], 1920, 1080);
         g.dispose();
         check(gallery.button(chip.x + chip.width / 2, chip.y + chip.height / 2) == Gallery.SLEEP, "a click on the Sleep chip presses it" + at);
         check(greenPixels(image.getSubimage(chip.x, chip.y, chip.width, chip.height)) > chip.width * chip.height / 30, "the Sleep chip is lit while the timer runs" + at);
      }
   }

   /** While you were away: what the savers count, their tags in words, and the tags drawn on the wall in their own place. */
   private static void checkAway() {
      List<Saver> list = savers();
      int[] counts = new int[list.size()];
      for (int i = 0; i < list.size(); i++) {
         Saver s = list.get(i);
         s.reset(1920, 1080, new Random(3));
         for (int t = 0; t < 6_000; t++) {
            int before = s.count();
            s.tick(100);
            check(s.count() >= before, s.name() + "'s count never goes back");
         }
         counts[i] = s.count();
         boolean counts10 = s instanceof Tiles || s instanceof Pipes || s instanceof Maze || s instanceof Fireworks || s instanceof Life;
         check(!counts10 || counts[i] > 0, s.name() + " counts what it did in ten minutes: " + counts[i]);
         check((s.tally(1) == null) == (counts[i] == 0 && !(s instanceof BouncingLogo)), s.name() + " has words only if it counts: " + s.tally(1));
      }
      BouncingLogo logo = new BouncingLogo();
      logo.reset(1920, 1080, new Random(1));
      logo.place(100, 50, 5, 5, -0.1, -0.1);
      logo.tick(100);
      check(logo.count() == 1 && logo.tally(1).equals("1 corner hit") && logo.tally(2).equals("2 corners hit"), "the logo counts its corners: " + logo.tally(2));
      check(new Maze().tally(3).equals("3 mazes solved") && new Fireworks().tally(1).equals("1 firework"), "tags in words");
      check(Note.ago(-5_000).equals("just now") && Note.ago(12 * 60_000).equals("12 min") && Note.ago(65 * 60_000).equals("1 h 5 min"), "how long away");
      String[] tags = Main.missedTags(list, counts);
      check(tags[6] == null && tags[9] != null && tags[9].endsWith("solved"), "only savers that did something get a tag: " + Arrays.toString(tags));
      for (int[] size : new int[][] {{1920, 1080}, {375, 600}, {900, 600}, {400, 700}, {390, 800}, {800, 390}}) {
         String at = " at " + size[0] + "x" + size[1];
         int text = Gallery.textSize(size[0], size[1]);
         Gallery gallery = new Gallery(list, 0);
         gallery.woke = true;
         gallery.missed = tags;
         gallery.awayMillis = 23 * 60_000;
         BufferedImage image = new BufferedImage(size[0], size[1], BufferedImage.TYPE_INT_RGB);
         Graphics2D g = image.createGraphics();
         gallery.paint(g, size[0], size[1], 1920, 1080);
         g.dispose();
         // Life's pill, where paint put it (drawn again on a scratch image to learn where).
         java.awt.Rectangle life = gallery.cell(11);
         Graphics2D scratch = new BufferedImage(size[0], size[1], BufferedImage.TYPE_INT_RGB).createGraphics();
         java.awt.Rectangle pill = Gallery.paintTag(scratch, life, text, tags[11], new java.awt.Font(java.awt.Font.SANS_SERIF, java.awt.Font.PLAIN, Math.max(10, text * 4 / 5)));
         scratch.dispose();
         check(life.contains(pill) && pill.width >= 30 && !pill.intersects(Gallery.turnBox(life, text)) && !pill.intersects(Gallery.badge(life, text)),
            "Life's tag inside its screen, clear of In turn and Play" + at + ": " + pill);
         check(amberPixels(image.getSubimage(pill.x, pill.y, pill.width, pill.height)) > pill.width * pill.height / 3, "the tag is drawn in amber" + at);
         gallery.missed = new String[list.size()];
         BufferedImage plain = new BufferedImage(size[0], size[1], BufferedImage.TYPE_INT_RGB);
         g = plain.createGraphics();
         gallery.paint(g, size[0], size[1], 1920, 1080);
         g.dispose();
         check(amberPixels(plain.getSubimage(pill.x, pill.y, pill.width, pill.height)) == 0, "no tag where nothing happened" + at);
      }
   }

   private static int amberPixels(BufferedImage image) {
      int n = 0;
      for (int y = 0; y < image.getHeight(); y++) {
         for (int x = 0; x < image.getWidth(); x++) {
            Color c = new Color(image.getRGB(x, y));
            n += c.getRed() > 220 && c.getGreen() > 150 && c.getGreen() < 230 && c.getBlue() < 120 ? 1 : 0;
         }
      }
      return n;
   }

   private static int greenPixels(BufferedImage image) {
      int n = 0;
      for (int y = 0; y < image.getHeight(); y++) {
         for (int x = 0; x < image.getWidth(); x++) {
            Color c = new Color(image.getRGB(x, y));
            n += c.getGreen() > 200 && c.getRed() < 180 && c.getBlue() < 180 ? 1 : 0;
         }
      }
      return n;
   }

   private static long brightness(BufferedImage image) {
      long sum = 0;
      for (int y = 0; y < image.getHeight(); y++) {
         for (int x = 0; x < image.getWidth(); x++) {
            int rgb = image.getRGB(x, y);
            sum += ((rgb >> 16) & 255) + ((rgb >> 8) & 255) + (rgb & 255);
         }
      }
      return sum;
   }

   private static List<Saver> savers() {
      return Arrays.asList(new Tiles(Tiles.GREEN_CIRCLES), new Tiles(Tiles.GREEN_SQUARES), new Tiles(Tiles.BRIGHT_CIRCLES),
         new Starfield(), new Mystify(), new Pipes(), new BouncingLogo(), new DotClock(Date::new),
         new Aquarium(new Tank(), Date::new, () -> { }), new Maze(), new Fireworks(), new Life());
   }

   /** The maze: one way between any two rooms, and the left-hand walker always gets through, then a new maze. */
   private static void checkMaze() {
      Maze maze = new Maze();
      for (int seed = 0; seed < 30; seed++) {
         maze.reset(800, 600, new Random(seed));
         int openBlocks = 0;
         int links = 0;
         for (int y = 0; y < Maze.SIZE; y++) {
            for (int x = 0; x < Maze.SIZE; x++) {
               if (maze.open[y][x]) {
                  openBlocks++;
                  links += (x + 1 < Maze.SIZE && maze.open[y][x + 1] ? 1 : 0) + (y + 1 < Maze.SIZE && maze.open[y + 1][x] ? 1 : 0);
               }
            }
         }
         // A tree of rooms and doorways: every room carved, and one link fewer than blocks means no loops.
         check(openBlocks == Maze.ROOMS * Maze.ROOMS * 2 - 1, "every room carved: " + openBlocks);
         check(links == openBlocks - 1, "no loops in maze " + seed);
         check(maze.route[1][1] && maze.route[Maze.SIZE - 2][Maze.SIZE - 2], "the route joins start and goal");
         double walked = 0;
         while (!maze.showingMap() && walked < 4_000_000) {
            maze.tick(50);
            walked += 50;
         }
         check(maze.showingMap() && maze.atGoal(), "the walker reaches the orb in maze " + seed);
         check(maze.steps < Maze.SIZE * Maze.SIZE * 2, "and walks no block more than twice each way: " + maze.steps);
         check(!maze.led && maze.steps == maze.leftSteps && maze.mapLine().equals("Through in " + maze.steps + " steps"),
            "unled, it walks the left wall's " + maze.leftSteps + " steps: " + maze.steps);
         maze.tick(Maze.MAP_MILLIS);
         check(!maze.showingMap() && maze.bx == 1 && maze.by == 1 && maze.steps == 0, "then a new maze from the start");
      }
      // Play (T): the pointer in the right third leads by the right wall, which arrives too, and the map compares.
      int differed = 0;
      for (int seed = 0; seed < 30; seed++) {
         Maze led = new Maze();
         led.reset(800, 600, new Random(seed));
         led.touch(new Point(700, 300), false);
         double walked = 0;
         while (!led.showingMap() && walked < 4_000_000) {
            led.tick(50);
            walked += 50;
         }
         check(led.showingMap() && led.atGoal() && led.steps < Maze.SIZE * Maze.SIZE * 2, "led right, it reaches the orb in maze " + seed);
         if (led.steps != led.leftSteps) {
            differed++;
            check(led.led && led.mapLine().equals("You led it through in " + led.steps + " steps, the left wall takes " + led.leftSteps),
               "a led walk's map compares: " + led.mapLine());
         }
      }
      check(differed > 5, "the right wall's way differs from the left's in most mazes: " + differed);
      // In the middle third it goes straight on past a left turning the left wall would take.
      Maze ahead = new Maze();
      ahead.reset(800, 600, new Random(3));
      ahead.touch(new Point(400, 300), false);
      for (int i = 0; i < 4000 && !ahead.led; i++) {
         ahead.tick(50);
      }
      check(ahead.led, "the middle third leads it straight on");
      Maze bare = new Maze();
      bare.reset(800, 600, new Random(3));
      bare.touch(new Point(400, 300), false);
      Maze kept = new Maze();
      kept.reset(800, 600, new Random(3));
      kept.touch(new Point(400, 300), true);
      kept.pointerLeft();
      for (int i = 0; i < 4000 && !kept.led; i++) {
         kept.tick(50);
      }
      check(kept.led, "a finger lifted (the pointer left), it keeps going the way it was led");
      bare.touch(null, false);
      while (!bare.showingMap()) {
         bare.tick(50);
      }
      check(!bare.led && bare.steps == bare.leftSteps, "out of play (the pointer gone) it keeps to the left wall");
   }

   /** The aquarium's tank: arrivals by day, growth, feeding, and the saved lines. */
   private static void checkTank() throws Exception {
      check(Tank.civilDays(1970, 1, 1) == 0, "day 0 is 1970-01-01");
      check(Tank.civilDays(2026, 11, 2) == java.time.LocalDate.of(2026, 11, 2).toEpochDay(), "2026-11-02");
      check(Tank.civilDays(2024, 3, 1) - Tank.civilDays(2024, 2, 28) == 2, "2024 is a leap year");
      check(Tank.dayNumber(new Date(2026 - 1900, 10, 2, 23, 59)) == Tank.dayNumber(new Date(2026 - 1900, 10, 2, 0, 1)),
         "the day turns over at local midnight");

      Tank tank = new Tank();
      Random random = new Random(4);
      check(tank.arrive(100, random).size() == Tank.FIRST_FISH, "three fish on the first look");
      check(tank.arrive(100, random).isEmpty(), "none more the same day");
      check(tank.arrive(99, random).isEmpty(), "none when the clock goes back");
      check(tank.arrive(101, random).size() == 1, "one the next day");
      check(tank.arrive(140, random).size() == 1, "one after a long gap, not one per missed day");
      for (int day = 141; day < 160; day++) {
         tank.arrive(day, random);
      }
      check(tank.fish.size() == Tank.MAX_FISH, "the tank fills up: " + tank.fish.size());
      java.util.Set<String> names = new java.util.HashSet<>();
      int[] species = new int[Tank.SPECIES.length];
      for (Tank.Fish fish : tank.fish) {
         names.add(fish.name);
         species[fish.species]++;
      }
      check(names.size() == Tank.MAX_FISH, "every fish has its own name");
      for (int count : species) {
         check(count == Tank.MAX_FISH / Tank.SPECIES.length, "an even mix of species");
      }
      Tank.Fish first = tank.fish.get(0);
      check(Tank.growth(first, 100) == 0 && Tank.growth(first, 107) == 0.5 && Tank.growth(first, 200) == 1, "grows over a fortnight");
      first.meals = 8;
      check(Tank.growth(first, 100) == 2 / 14.0, "flakes help it grow");

      // Feeding: the flakes get eaten and counted against the fish that ate them.
      Tank fed = new Tank();
      int[] saves = {0};
      Aquarium aquarium = new Aquarium(fed, () -> new Date(2026 - 1900, 10, 2, 12, 0), () -> saves[0]++);
      aquarium.reset(1280, 720, new Random(9));
      check(fed.fish.size() == Tank.FIRST_FISH && saves[0] == 1, "the first look moves fish in and saves");
      aquarium.reset(1280, 720, new Random(9));
      check(fed.fish.size() == Tank.FIRST_FISH && saves[0] == 1, "showing it again the same day changes nothing");
      aquarium.feed();
      check(aquarium.flakeCount() > 0, "F drops flakes");
      for (int frame = 0; frame < 1500 && aquarium.flakeCount() > 0; frame++) {
         aquarium.tick(16);
      }
      int meals = 0;
      for (Tank.Fish fish : fed.fish) {
         meals += fish.meals;
      }
      check(meals > 0 && saves[0] > 1, "the fish eat the flakes: " + meals + " eaten");
      check(aquarium.flakeCount() == 0, "uneaten flakes do not stay forever");
      Aquarium night = new Aquarium(new Tank(), () -> new Date(2026 - 1900, 10, 2, 23, 0), () -> { });
      check(night.daylight() == 0 && aquarium.daylight() == 1, "dark at night, light at noon");

      // The tank is saved with the settings and read back; damaged fish lines are skipped.
      File file = File.createTempFile("screensaver-tank", ".txt");
      file.deleteOnExit();
      Settings settings = new Settings(file);
      settings.tank.fish.addAll(fed.fish);
      settings.tank.lastArrival = fed.lastArrival;
      settings.save();
      Settings loaded = new Settings(file);
      loaded.load();
      check(loaded.tank.fish.size() == fed.fish.size() && loaded.tank.lastArrival == fed.lastArrival, "fish round-trip");
      Tank.Fish back = loaded.tank.fish.get(0);
      check(back.name.equals(fed.fish.get(0).name) && back.meals == fed.fish.get(0).meals
         && back.species == fed.fish.get(0).species && back.born == fed.fish.get(0).born, "a fish keeps name, meals, species, day");
      try (java.io.FileWriter out = new java.io.FileWriter(file)) {
         out.write("saver 8\nfish 9 1 1 Bad\nfish x 1 1 Bad\nfish 1 20000 3 Fin\nfish 2 20000 0 Fin\nfishday nope\n");
      }
      Settings damaged = new Settings(file);
      damaged.load();
      check(damaged.saver == 8 && damaged.tank.fish.size() == 1 && damaged.tank.lastArrival == -1, "damaged fish lines are skipped");
   }

   /** A finger across the saver: a tap stays a tap, a sideways drag follows the finger and goes on across or springs back. */
   private static void checkSwipe() {
      Swipe tap = new Swipe(200, 400);
      tap.dragTo(206, 404, 800);
      check(tap.tap() && tap.dx == 0 && !tap.slide(), "a finger that barely moves is a tap");
      tap.dragTo(210, 240, 800);
      check(!tap.tap() && tap.slide() && tap.dx == 0 && tap.direction() == 0 && tap.rise == 0.2, "a drag up is a slide, not a swipe: " + tap.rise);
      tap.dragTo(390, 240, 800);
      check(tap.slide() && tap.dx == 0 && tap.direction() == 0, "and stays a slide when it wanders sideways");
      check(tap.onLeft(500) && !tap.onLeft(390), "pressed on the left half it sets the light, on the right the speed");
      check(Swipe.light(1, 0.2) == 1 && Swipe.light(0.5, -2) == Swipe.MIN_LIGHT, "the light stays between the dimmest and full");
      check(Math.abs(Swipe.light(1, -0.5) - 0.325) < 1e-9 && Swipe.light(Swipe.MIN_LIGHT, 2 / 3.0) > 0.999, "two thirds of the screen goes from dimmest to full");
      check(Math.abs(Swipe.speed(1, 1 / 6.0) - 2) < 1e-9 && Math.abs(Swipe.speed(1, -1 / 3.0) - 0.25) < 1e-9, "a sixth of the screen up doubles the speed, down halves it");
      check(Swipe.speed(100, 1) == Main.MAX_SPEED && Swipe.speed(1, -1) == Main.MIN_SPEED, "the speed stays between its slowest and fastest");
      for (int[] size : new int[][] {{1920, 1080}, {900, 600}, {390, 800}, {800, 390}, {400, 700}}) {
         int text = Gallery.textSize(size[0], size[1]);
         java.awt.Rectangle light = Main.slideBar(size[0], size[1], true, text);
         java.awt.Rectangle speed = Main.slideBar(size[0], size[1], false, text);
         String at = " at " + size[0] + "x" + size[1];
         check(light.x > 0 && light.x + light.width < size[0] / 2 && speed.x > size[0] / 2 && speed.x + speed.width < size[0], "the light's bar on the left half, the speed's on the right" + at);
         check(light.y - text * 2 >= 0 && light.y + light.height < size[1] && light.height >= size[1] / 3, "a tall bar with room over it for its name" + at);
      }
      Swipe sideways = new Swipe(300, 400);
      sideways.dragTo(280, 400, 800);
      sideways.dragTo(280, 200, 800);
      check(!sideways.slide() && sideways.dx == -20, "a swipe that wanders up stays a swipe");
      Swipe next = new Swipe(300, 400);
      next.dragTo(180, 410, 800);
      check(!next.tap() && next.dx == -120 && next.direction() == 1, "dragged left, the next saver follows the finger in");
      next.release(390);
      next.dragTo(0, 0, 800);
      check(next.dx == -120, "let go, the finger no longer moves it");
      int steps = 0;
      double last = next.dx;
      while (!next.settle(16, false) && steps++ < 200) {
         check(next.dx < last && next.dx >= -390, "it slides on across without overshooting: " + next.dx);
         last = next.dx;
      }
      check(next.dx == -390 && next.result() == 1 && steps < 40, "and the next saver has the screen in well under a second: " + steps + " frames");
      Swipe back = new Swipe(100, 400);
      back.dragTo(160, 400, 800);
      check(back.direction() == -1, "dragged right, the previous saver comes in");
      back.release(390);
      check(!back.settle(16, false), "let go short of a fifth across, it takes a moment to spring back");
      check(back.settle(16, true) && back.dx == 0 && back.result() == 0, "and with less motion asked for it is back at once");
      Swipe turned = new Swipe(100, 400);
      turned.dragTo(160, 400, 800);
      turned.dragTo(100, 400, 800);
      check(!turned.tap() && turned.direction() == 0, "dragged back to where it started, it is still a swipe, with nothing beside");
      check(Main.phone(390, 800) && Main.phone(800, 390) && !Main.phone(900, 600) && !Main.phone(1920, 1080), "a phone's screen, upright or sideways");
      for (boolean play : new boolean[] {false, true}) {
         for (String line : Main.phoneCaption("Green circles   1 of 10", new Tiles(Tiles.GREEN_CIRCLES), play)) {
            check(line.length() <= 60 && !line.matches(".*(mouse|click|Esc|[A-Z] ?[:/]).*"), "a phone's caption is short and names no keys or mouse: " + line);
         }
      }
      check(Main.phoneCaption("Aquarium   9 of 10", new Aquarium(new Tank(), Date::new, () -> { }), false).length == 4, "the aquarium keeps its status line on a phone");
   }

   /** Mirror (K): the kaleidoscope draws each spot from where source says, so play lands under the finger; kept and on the wall. */
   private static void checkMirror() throws Exception {
      Random random = new Random(11);
      for (int[] size : new int[][] {{1920, 1080}, {390, 800}, {900, 600}}) {
         int w = size[0];
         int h = size[1];
         String at = " at " + w + "x" + h;
         // A patchwork of colors, one per 30 px block, so a wrong source shows as a wrong color.
         BufferedImage src = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
         for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
               src.setRGB(x, y, 0x101010 + (x / 30) * 0x0b0300 + (y / 30) * 0x00050d);
            }
         }
         BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
         Graphics2D g = out.createGraphics();
         Kaleidoscope.paint(g, src, w, h);
         g.dispose();
         int tried = 0;
         for (int i = 0; i < 3000; i++) {
            int x = random.nextInt(w);
            int y = random.nextInt(h);
            java.awt.Point s = Kaleidoscope.source(x, y, w, h);
            check(s.x >= 0 && s.x < w && s.y >= 0 && s.y < h, "every spot comes from inside the picture" + at + ": " + x + "," + y + " from " + s);
            double angle = Math.toDegrees(Math.atan2(y - h / 2.0, x - w / 2.0)) + (w >= h ? 0 : -90);
            double fromEdge = Math.abs(((angle % 30) + 30 + 15) % 30 - 15);
            boolean nearBlockEdge = s.x % 30 < 3 || s.x % 30 > 27 || s.y % 30 < 3 || s.y % 30 > 27;
            if (Math.hypot(x - w / 2.0, y - h / 2.0) < 20 || Math.abs(fromEdge - 15) < 1.5 || nearBlockEdge) {
               continue;
            }
            tried++;
            check(out.getRGB(x, y) == src.getRGB(s.x, s.y), "the mirror shows at " + x + "," + y + " what source says (" + s + ")" + at);
         }
         check(tried > 1000, "enough spots tried" + at + ": " + tried);
         // Six-fold: a spot and the same spot turned a sixth of the way round show the same.
         java.awt.Point p = Kaleidoscope.source(w / 2 + 100, h / 2 + 37, w, h);
         double turn = Math.PI / 3;
         int rx = (int)Math.round(w / 2.0 + 100 * Math.cos(turn) - 37 * Math.sin(turn));
         int ry = (int)Math.round(h / 2.0 + 100 * Math.sin(turn) + 37 * Math.cos(turn));
         check(Kaleidoscope.source(rx, ry, w, h).distance(p) <= 2, "turned a sixth of the way round, the same spot" + at);
      }
      // Kept in the settings file, off by default.
      File file = File.createTempFile("screensaver", ".txt");
      file.deleteOnExit();
      Settings settings = new Settings(file);
      check(!settings.mirror, "the mirror starts off");
      settings.mirror = true;
      settings.save();
      Settings loaded = new Settings(file);
      loaded.load();
      check(loaded.mirror, "the mirror round-trips");
      // On the wall: the Mirror button lights and every little screen still shows its saver.
      List<Saver> list = savers();
      for (Saver s : list) {
         s.reset(1920, 1080, new Random(5));
         s.tick(2000);
      }
      Gallery gallery = new Gallery(list, 0);
      gallery.mirror = true;
      BufferedImage image = new BufferedImage(960, 540, BufferedImage.TYPE_INT_RGB);
      Graphics2D g = image.createGraphics();
      gallery.paint(g, 960, 540, 1920, 1080);
      g.dispose();
      java.awt.Rectangle button = Gallery.buttons(960, 540)[Gallery.MIRROR];
      check(greenPixels(image.getSubimage(button.x, button.y, button.width, button.height)) > button.width * button.height / 30, "the Mirror button is lit");
      check(gallery.button(button.x + button.width / 2, button.y + button.height / 2) == Gallery.MIRROR, "a click on Mirror presses it");
      for (int i = 0; i < list.size(); i++) {
         java.awt.Rectangle c = gallery.cell(i);
         check(litPixels(image.getSubimage(c.x, c.y, c.width, c.height)) > 0, list.get(i).name() + " shows mirrored on its little screen");
      }
   }

   private static int litPixels(BufferedImage image) {
      int count = 0;
      for (int x = 0; x < image.getWidth(); x += 3) {
         for (int y = 0; y < image.getHeight(); y += 3) {
            if ((image.getRGB(x, y) & 0xFFFFFF) != 0) {
               count++;
            }
         }
      }
      return count;
   }

   private static void check(boolean ok, String what) {
      if (!ok) {
         throw new AssertionError(what);
      }
   }
}
