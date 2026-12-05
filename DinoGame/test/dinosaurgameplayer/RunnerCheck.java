package dinosaurgameplayer;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/** Self-check for the game, the in-window bot and the saved records. Run with java -ea (headless is fine). */
public final class RunnerCheck {
   public static void main(String[] args) throws Exception {
      if (!RunnerCheck.class.desiredAssertionStatus()) {
         throw new IllegalStateException("Run with -ea");
      }

      // The bot's rule looks at the blue channel only, as the original did.
      assert ObstacleDetector.isObstacle(0x535353);
      assert ObstacleDetector.isObstacle(0xFF0053) : "any color with blue 83";
      assert !ObstacleDetector.isObstacle(0x535354) && !ObstacleDetector.isObstacle(0xF7F7F7);
      assert !ObstacleDetector.isObstacle(RunnerPanel.PAPER.getRGB()) && !ObstacleDetector.isObstacle(RunnerPanel.MARKER.getRGB());

      // A tap is a short hop, a held key goes higher, and the run starts on the first press.
      Runner tap = new Runner(1);
      assert tap.state() == Runner.State.READY;
      tap.press();
      assert tap.state() == Runner.State.RUNNING && tap.isJumping();
      tap.step();
      tap.release();
      int tapPeak = peak(tap);
      Runner held = new Runner(1);
      held.press();
      int heldPeak = peak(held);
      assert tapPeak >= 30 && tapPeak < heldPeak : "tap " + tapPeak + ", held " + heldPeak;
      assert heldPeak > 58 : "a held jump clears a middle bird: " + heldPeak;

      // Ducking makes the dinosaur lower; not while in the air.
      Runner duck = new Runner(1);
      duck.press();
      duck.release();
      duck.duck(true);
      assert !duck.isDucking() : "no ducking in the air";
      while (duck.isJumping()) {
         duck.step();
      }
      duck.step();
      assert duck.isDucking() && duck.dinoTop() == Runner.GROUND - Runner.DUCK_H;

      // The same seed plays the same game.
      assert botRun(5, null) == botRun(5, null);

      // The bot plays well past the first birds with its marker where it starts, then a bird it cannot see ends it.
      int total = 0;
      for (long seed = 2; seed <= 7; seed++) {
         RunnerPanel p = panel(seed, null);
         p.setBot(true);
         run(p);
         assert p.runner().score() > 300 : "seed " + seed + ": bot scored " + p.runner().score();
         assert p.crashLines().length == 2 && p.crashLines()[0].startsWith("The bot scored ") && !p.crashLines()[1].isEmpty();
         total += p.runner().score();
      }
      assert total / 6 > 400 : "bot average " + total / 6;
      assert p2BotBest(3) > 0 : "a bot run sets the bot's best";

      // A marker on the far side of the window jumps much too early.
      assert botRun(4, new int[] { 600, PixelBot.DEFAULT_Y }) < botRun(4, null);
      // The marker stays ahead of the dinosaur and above the ground.
      PixelBot bot = new PixelBot();
      bot.moveTo(0, 999);
      assert bot.x() > Runner.DINO_X + Runner.DINO_W && bot.y() < Runner.GROUND;

      // Your runs count for your best; a run the bot joined counts for nobody.
      File file = File.createTempFile("dinogame", ".txt");
      file.delete();
      RunnerPanel you = new RunnerPanel(Records.load(file), 9);
      you.runner().press();
      run(you);
      Records saved = Records.load(file);
      assert saved.best == you.runner().score() && saved.best > 0 && saved.botBest == 0 : "your best " + saved.best;
      RunnerPanel team = new RunnerPanel(Records.load(file), 9);
      team.runner().press();
      team.step();
      team.setBot(true);
      run(team);
      assert team.crashLines()[0].startsWith("You and the bot") : team.crashLines()[0];
      assert Records.load(file).botBest == 0 && Records.load(file).best == saved.best;

      // An evolved bot's eye sees exactly the obstacles drawn into the frame, birds and cacti alike.
      Evolution.Dino strong = new Evolution.Dino(Brain.decode("144,146,65,117,120,299"), 1);
      BufferedImage img = new BufferedImage(Runner.WIDTH, RunnerPanel.HEIGHT, BufferedImage.TYPE_INT_RGB);
      int inked = 0;
      boolean sawBird = false;
      for (int s = 0; strong.running(); s++) {
         if (s % 29 == 0) {
            Graphics2D g = img.createGraphics();
            RunnerPanel.paintWorld(g, strong.runner);
            g.dispose();
            for (int y = Brain.MIN_Y; y <= Brain.MAX_Y; y++) {
               for (int x = Brain.MIN_X; x <= Brain.MAX_X; x++) {
                  boolean ink = ObstacleDetector.isObstacle(img.getRGB(x, y) & 0xFFFFFF);
                  assert ink == strong.runner.inkAt(x, y) : "step " + s + " pixel " + x + "," + y;
                  inked += ink ? 1 : 0;
               }
            }
            for (Runner.Obstacle o : strong.runner.obstacles()) {
               sawBird |= o.kind == Runner.Kind.BIRD && o.x < Runner.WIDTH - o.w;
            }
         }
         strong.step();
      }
      assert inked > 10000 && sawBird : "checked " + inked + " inked pixels";
      // That brain ducks under the middle birds and runs the whole course of seed 1.
      assert strong.finished() && strong.score() == Evolution.FINISH && strong.ducks() > 0 : "scored " + strong.score();

      // Evolution: generation 1 races the original bot and 19 random brains on one course; 40 generations
      // later the best brain runs much further than the original did.
      Evolution ev = new Evolution(5, null, 0, 0, new ArrayList<>());
      assert ev.generation() == 1 && ev.dinos().size() == Evolution.SIZE;
      assert ev.dinos().get(0).brain.encode().equals(Brain.original().encode());
      for (Evolution.Dino d : ev.dinos()) {
         assert d.runner.obstacles().isEmpty() && d.runner.state() == Runner.State.RUNNING;
      }
      int originalScore = -1;
      while (ev.generation() <= 40) {
         if (ev.step()) {
            assert ev.result() != null && ev.result()[0].startsWith("Generation " + ev.generation() + ": the best ran ");
            if (originalScore < 0) {
               originalScore = ev.dinos().get(0).score();
            }
         }
      }
      assert ev.history().size() == 40 && ev.championScore() == maxOf(ev.history());
      assert ev.championScore() > 2 * originalScore && ev.champion().ducks()
         : "record " + ev.championScore() + " vs the original's " + originalScore;
      // Carrying on from a saved champion: the next generation number, the champion runs first.
      Evolution more = new Evolution(6, ev.champion(), 40, ev.championScore(), ev.history());
      assert more.generation() == 41 && more.dinos().get(0).brain.encode().equals(ev.champion().encode());
      assert Brain.decode("1,2,3") == null && Brain.decode("a,b,c,d,e,f") == null;
      assert Brain.decode("0,0,0,999,999,-5").encode().equals(Brain.MIN_X + "," + Brain.MIN_Y + "," + Brain.MIN_MS + ","
         + Brain.MAX_X + "," + Brain.MAX_Y + ",0") : "numbers are kept in range";

      // In the window: E starts evolving where the file left off, and each generation is saved.
      File evoFile = File.createTempFile("dinogame", ".txt");
      evoFile.delete();
      RunnerPanel evo = new RunnerPanel(Records.load(evoFile), 3);
      evo.runner().press();
      evo.step();
      evo.setEvolving(true);
      assert evo.evolution() != null && evo.runner().state() == Runner.State.READY : "the run under way is dropped";
      for (int i = 0; i < 60 * 600 && Records.load(evoFile).generations < 2; i++) {
         evo.step();
      }
      Records evoSaved = Records.load(evoFile);
      assert evoSaved.generations == 2 && evoSaved.champion != null && evoSaved.chart.size() == 2
         && evoSaved.evolvedBest == maxOf(evoSaved.chart) : "saved " + evoSaved.generations;
      evo.setEvolving(false);
      assert evo.evolution() == null && evo.runner().state() == Runner.State.READY;
      evo.setEvolving(true);
      assert evo.evolution().generation() == 3 : "carries on at generation " + evo.evolution().generation();
      evoFile.delete();

      // Night falls at 700 for 12 s, fading in and out, and again at 1400; a new run starts by day.
      Sky sky = new Sky();
      sky.step(699);
      assert sky.darkness() == 0 && sky.nights() == 0;
      sky.step(700);
      assert sky.darkness() > 0 && sky.darkness() < 0.1 && sky.nights() == 1 : "dusk " + sky.darkness();
      for (int i = 0; i < Sky.NIGHT_STEPS / 2; i++) {
         sky.step(700 + i / 10);
      }
      assert sky.darkness() == 1 : "full night";
      for (int i = 0; i < Sky.NIGHT_STEPS / 2; i++) {
         sky.step(800);
      }
      assert sky.darkness() == 0 && sky.nightStep() == -1 : "dawn";
      sky.step(1399);
      assert sky.darkness() == 0;
      sky.step(1400);
      assert sky.darkness() > 0 && sky.nights() == 2 && sky.moonPhase() == 1;
      sky.reset();
      assert sky.darkness() == 0 && sky.nights() == 0;

      // From the first moment of dusk no color the game draws has blue 83, so the original bot is blind at night
      // and a fading sky never makes it jump.
      java.awt.Color[] colors = { RunnerPanel.INK, RunnerPanel.PAPER, RunnerPanel.MUTED, RunnerPanel.CLOUD,
         RunnerPanel.DUST, RunnerPanel.STRIP_BG, RunnerPanel.SAND, RunnerPanel.SUN, RunnerPanel.DINO, Land.FAR, Land.SHADE, Land.NEAR,
         RunnerPanel.CACTUS, RunnerPanel.CACTUS_LIGHT, RunnerPanel.BIRD };
      for (java.awt.Color c : colors) {
         for (int i = 1; i <= 1000; i++) {
            assert !ObstacleDetector.isObstacle(Sky.tint(c, i / 1000.0).getRGB() & 0xFFFFFF) : c + " at " + i;
            assert !ObstacleDetector.isObstacle(Sky.mix(Sky.tint(RunnerPanel.PAPER, i / 1000.0), new java.awt.Color(0xE6E6E6), i / 1000.0).getRGB() & 0xFFFFFF);
         }
      }
      // By day the bot sees every obstacle color, and nothing else the game draws.
      for (java.awt.Color c : colors) {
         boolean obstacle = c == RunnerPanel.CACTUS || c == RunnerPanel.CACTUS_LIGHT || c == RunnerPanel.BIRD;
         assert ObstacleDetector.isObstacle(Sky.tint(c, 0).getRGB() & 0xFFFFFF) == obstacle : "by day " + c;
      }
      // Drawn: a course with birds under a whole night, dusk to dawn, shows the bot no obstacle anywhere it can look,
      // though the same frames by day are full of them.
      Evolution.Dino nightRun = new Evolution.Dino(Brain.decode("144,146,65,117,120,299"), 1);
      Sky nightSky = new Sky();
      int dayInk = 0;
      for (int s = 0; s < Sky.NIGHT_STEPS + 300 && nightRun.running(); s++) {
         nightSky.step(s == 150 ? Sky.NIGHT_EVERY : 0);
         if (s % 11 == 0) {
            Graphics2D g = img.createGraphics();
            RunnerPanel.paintWorld(g, nightRun.runner, nightSky);
            g.dispose();
            boolean night = nightSky.darkness() > 0;
            for (int y = Runner.GROUND - 110; y < Runner.GROUND; y++) {
               for (int x = Runner.DINO_X + Runner.DINO_W + 1; x < Runner.WIDTH; x++) {
                  boolean ink = ObstacleDetector.isObstacle(img.getRGB(x, y) & 0xFFFFFF);
                  assert !(night && ink) : "night step " + nightSky.nightStep() + " pixel " + x + "," + y;
                  dayInk += ink ? 1 : 0;
               }
            }
         }
         nightRun.step();
      }
      assert dayInk > 1000 && nightSky.nights() == 1 && nightSky.darkness() == 0 : "day ink " + dayInk;
      // A bot crash at night says why.
      Runner blind = new Runner(2);
      blind.press();
      blind.release();
      while (blind.state() == Runner.State.RUNNING) {
         blind.step();
      }
      assert PixelBot.whyItCrashed(blind, true).startsWith("Night fell") && !PixelBot.whyItCrashed(blind, false).startsWith("Night");

      // Dust: a jump kicks some up and the landing more, and it all stays behind the bot's marker.
      Dust dust = new Dust();
      Runner hop = new Runner(1);
      hop.press();
      dust.step(hop);
      assert dust.count() >= 5 : "take-off dust";
      while (hop.isJumping()) {
         hop.step();
         dust.step(hop);
         assert dust.right() < PixelBot.DEFAULT_X - 30 : "dust at " + dust.right();
      }
      assert dust.count() >= 8 : "landing dust " + dust.count();
      for (int i = 0; i < 60; i++) {
         hop.step();
         dust.step(hop);
      }
      assert dust.count() < 8 : "dust settles";

      // The ghost: a run of yours plays again, jump for jump, from its course and keys.
      File gfile = File.createTempFile("dinogame", ".txt");
      gfile.delete();
      RunnerPanel gp = new RunnerPanel(Records.load(gfile), 11);
      gp.runner().press();
      runYou(gp);
      int mine = gp.runner().score();
      long crashStep = gp.runner().steps();
      Ghost kept = Records.load(gfile).ghost;
      assert kept != null && kept.score == mine && mine > 150 : "your run is kept as a ghost: " + mine;
      kept.start();
      while (kept.runner().state() == Runner.State.RUNNING) {
         kept.step();
      }
      assert kept.runner().score() == mine && kept.runner().steps() == crashStep : "the ghost crashes where you did";
      assert Ghost.decode(kept.encode()).encode().equals(kept.encode()) && Ghost.decode("1,2,9,3") == null && Ghost.decode("x") == null;
      // T: the whole run in one picture, played again from its keys: same score, its jumps, every row inside the game.
      key(gp, java.awt.event.KeyEvent.VK_T, true);
      RunPicture pic = gp.picture();
      assert pic != null && pic.you.score == mine && pic.ghost == null && pic.you.jumps > 5 && !pic.you.obstacles.isEmpty()
         : "the picture replays your run";
      assert pic.you.steps.size() == crashStep && pic.rowHeight() >= 150 / pic.shrink + 4 : pic.rows + " rows at 1/" + pic.shrink;
      int[] endAt = pic.at(pic.you.end());
      assert endAt[1] == pic.rows - 1 && endAt[0] <= Runner.WIDTH - 10 : "the crash is on the last row";
      BufferedImage shot = new BufferedImage(Runner.WIDTH, RunnerPanel.HEIGHT, BufferedImage.TYPE_INT_RGB);
      Graphics2D sg = shot.createGraphics();
      gp.setSize(Runner.WIDTH, RunnerPanel.HEIGHT);
      gp.paint(sg);
      sg.dispose();
      int trail = 0;
      for (int y = 0; y < RunnerPanel.STRIP; y++) {
         for (int x = 0; x < Runner.WIDTH; x++) {
            trail += shot.getRGB(x, y) == RunPicture.TRAIL.getRGB() ? 1 : 0;
         }
      }
      assert trail > 300 : "the ribbon is drawn: " + trail;
      key(gp, java.awt.event.KeyEvent.VK_T, true);
      assert gp.picture() == null : "T again goes back";
      gp.setBot(true);
      key(gp, java.awt.event.KeyEvent.VK_T, true);
      assert gp.picture() == null : "no picture while the bot plays";
      gp.setBot(false);
      // The next run is a new course; G races the ghost on its own.
      gp.runner().restart();
      for (int i = 0; i < 200; i++) {
         gp.step();
      }
      assert gp.runner().course() != kept.course : "a new course each run";
      gp.toggleRace();
      assert gp.runner().state() == Runner.State.READY && gp.ghost() == null : "G drops the run under way";
      gp.runner().press();
      gp.step();
      assert gp.ghost() != null && gp.runner().course() == kept.course;
      run(gp);   // no keys this time: an early crash
      assert gp.runner().score() < mine && gp.crashLines()[1].equals("Your ghost runs on to " + mine + ". Watch where it jumps.")
         : gp.crashLines()[1];
      double before = gp.ghost().runner().distance();
      for (int i = 0; i < 30; i++) {
         gp.step();
      }
      assert gp.ghost().runner().distance() > before : "the ghost runs on after you crash";
      assert Records.load(gfile).ghost.score == mine : "a worse run keeps the ghost";
      // Raced, the picture has the ghost too, further along, and building it leaves the ghost where it is.
      double ghostAt = gp.ghost().runner().distance();
      key(gp, java.awt.event.KeyEvent.VK_T, true);
      assert gp.picture() != null && gp.picture().ghost.score == mine && gp.picture().ghost.end() > gp.picture().you.end()
         && gp.picture().you.score == gp.runner().score() && gp.ghost().runner().distance() == ghostAt;
      for (int i = 0; i < RunnerPanel.STRIP; i++) {
         gp.step();
      }
      key(gp, java.awt.event.KeyEvent.VK_SPACE, true);
      key(gp, java.awt.event.KeyEvent.VK_SPACE, false);
      assert gp.picture() == null && gp.runner().state() == Runner.State.RUNNING : "Space goes on: a new run";
      gp.toggleRace();
      gp.runner().press();
      gp.step();
      assert gp.ghost() == null && gp.runner().course() != kept.course : "G again: new courses";
      gfile.delete();
      friendChecks();
      rewindChecks();
      endsChecks();
      rivalChecks();

      // Two players (P): one course for both, started together, P2 ahead of P1 and clear of it; the further one wins
      // the round, and duel runs count for nobody's best.
      File dfile = File.createTempFile("dinogame", ".txt");
      dfile.delete();
      Records dr = Records.load(dfile);
      RunnerPanel dp = new RunnerPanel(dr, 11);
      dp.setBot(true);
      dp.togglePlayers();
      Duel duel = dp.duel();
      assert duel != null && !dp.bot().isOn() : "P turns the bot off";
      assert duel.p2.dinoX() >= Runner.DINO_X + Runner.DUCK_W : "P2 stands clear of P1";
      key(dp, java.awt.event.KeyEvent.VK_UP, true);
      assert duel.p1.state() == Runner.State.RUNNING && duel.p2.state() == Runner.State.RUNNING : "one key starts both";
      assert !duel.p1.isJumping() && !duel.p2.isJumping() : "the start is not a jump";
      assert duel.p1.course() == duel.p2.course();
      dp.step();
      key(dp, java.awt.event.KeyEvent.VK_W, true);
      assert duel.p1.isJumping() && !duel.p2.isJumping() : "W jumps P1 only";
      key(dp, java.awt.event.KeyEvent.VK_W, false);
      while (duel.p1.isJumping()) {
         dp.step();
      }
      runYou(dp);   // P1 plays, P2 never jumps
      for (int i = 0; i < 60 * 600 && duel.running(); i++) {
         dp.step();
      }
      assert duel.over() && duel.winner() == 1 && duel.wins(1) == 1 && duel.wins(2) == 0 : duel.p1.score() + " vs " + duel.p2.score();
      assert dp.crashLines()[0].equals("P1 wins, " + duel.p1.score() + " to " + duel.p2.score() + ".") : dp.crashLines()[0];
      assert duel.p2.crashedInto() != null && duel.p2.score() > 0;
      assert dr.best == 0 && dr.ghost == null && !dfile.exists() : "duel runs do not count";
      key(dp, java.awt.event.KeyEvent.VK_UP, true);
      assert duel.over() : "a held key does not start the next round at once";
      for (int i = 0; i < 30; i++) {
         dp.step();
      }
      long lastCourse = duel.p1.course();
      key(dp, java.awt.event.KeyEvent.VK_SPACE, true);
      dp.step();
      assert duel.running() && dp.crashLines().length == 0 && duel.p1.course() != lastCourse : "the next round, a new course";
      dp.togglePlayers();
      assert dp.duel() == null && dp.runner().state() == Runner.State.READY : "P again: one player";
      dp.runner().press();
      assert dp.runner().course() != duel.p2.course() : "back to new courses";
      // Neither jumps: both fall at the first obstacle, P2 first since it stands ahead, and that is a dead heat.
      dp.togglePlayers();
      key(dp, java.awt.event.KeyEvent.VK_SPACE, true);
      for (int i = 0; i < 60 * 60 && dp.duel().running(); i++) {
         dp.step();
      }
      assert dp.duel().over() && dp.duel().winner() == 0 && dp.duel().wins(1) + dp.duel().wins(2) == 0
         && dp.duel().p2.score() < dp.duel().p1.score() && dp.crashLines()[0].startsWith("A dead heat") : dp.crashLines()[0];

      // Play by ear: a player who never looks, only pressing on the beats (and holding as long as each rings), runs far.
      int earTotal = 0;
      int lateTotal = 0;
      for (long seed = 1; seed <= 40; seed++) {
         earTotal += earRun(seed, 0);
         lateTotal += earRun(seed, 2);
      }
      assert earTotal / 40 > 1000 : "ear player average " + earTotal / 40;
      assert lateTotal / 40 > 1000 : "an ear player up to 2 steps late averages " + lateTotal / 40;
      // Each cactus and low bird gets a low warning then the beat to act on, 14 or 15 steps later; a middle bird two high
      // ones; a high bird none. Every beat to act on comes before the obstacle reaches the dinosaur.
      Runner er = new Runner(25);
      er.press();
      java.util.Map<Runner.Obstacle, Long> warned = new java.util.HashMap<>();
      java.util.Set<String> heard = new java.util.HashSet<>();
      for (int i = 0; i < 60 * 60 && er.state() == Runner.State.RUNNING; i++) {
         er.step();
         for (Runner.Obstacle o : er.obstacles()) {
            assert o.lift != Runner.BIRD_HEIGHTS[2] || o.beats == 0 : "a high bird is silent";
            assert o.x > Runner.DINO_X + Runner.DINO_W || Ears.need(o) == 0 || o.beats == 2 : "beats come before the obstacle";
         }
         for (int[] b : Ears.beats(er)) {
            Runner.Obstacle o = null;
            for (Runner.Obstacle c : er.obstacles()) {
               boolean fresh = b[1] == 0 ? c.beats == 1 && !warned.containsKey(c) : c.beats == 2 && warned.containsKey(c) && warned.get(c) >= 0;
               if (fresh && Ears.need(c) == b[0]) {
                  o = c;
                  break;
               }
            }
            assert o != null : "a beat names an obstacle";
            assert b[0] == (o.kind == Runner.Kind.BIRD && o.lift == Runner.BIRD_HEIGHTS[1] ? Ears.DUCK : Ears.JUMP);
            if (b[1] == 0) {
               warned.put(o, er.steps());
            } else {
               assert Math.abs(er.steps() - warned.get(o) - Ears.BEAT + 0.5) <= 0.5 : "the beat to act on is " + (er.steps() - warned.get(o)) + " steps after the warning";
               assert b[1] > 0 && b[1] < 40 : "hold " + b[1];
               warned.put(o, -1L);
               heard.add(o.kind + (o.kind == Runner.Kind.BIRD ? " " + o.lift : ""));
            }
         }
         // A seeing player keeps this run going, so the course reaches the birds.
         Runner.Obstacle o = er.at(Runner.DINO_X);
         if (o != null && !er.isJumping() && Ears.need(o) == Ears.JUMP && o.x - Runner.DINO_X - Runner.DINO_W < er.speed() * 5) {
            er.press();
         } else if (er.isJumping()) {
            er.release();
         }
         er.duck(o != null && Ears.need(o) == Ears.DUCK && o.x - Runner.DINO_X - Runner.DINO_W < 60);
      }
      assert heard.contains("SMALL_CACTUS") && heard.contains("LARGE_CACTUS") : "heard " + heard;

      // L goes from off to beats to the blindfold and back, and is saved; the blindfold hides the obstacles on screen
      // during a run (the bot's frame still has them), and the crash shows them again.
      File earFile = File.createTempFile("dinogame", ".txt");
      earFile.delete();
      RunnerPanel ep = new RunnerPanel(Records.load(earFile), 3);
      key(ep, java.awt.event.KeyEvent.VK_L, true);
      assert Records.load(earFile).ears == Ears.Mode.CUES;
      key(ep, java.awt.event.KeyEvent.VK_L, true);
      assert Records.load(earFile).ears == Ears.Mode.BLINDFOLD && !ep.blindfolded() : "the blindfold goes on with the run";
      ep.setSize(Runner.WIDTH, RunnerPanel.HEIGHT);
      key(ep, java.awt.event.KeyEvent.VK_SPACE, true);
      key(ep, java.awt.event.KeyEvent.VK_SPACE, false);
      while (ep.runner().at(Runner.DINO_X + Runner.DINO_W) == null || ep.runner().at(Runner.DINO_X + Runner.DINO_W).x > 400) {
         ep.step();
      }
      assert ep.blindfolded() && inkInField(ep) == 0 : "blindfolded, no obstacle drawn";
      ep.setBot(true);
      ep.step();
      assert inkInField(ep) == 0 : "the screen stays blindfolded while the bot plays";
      run(ep);
      assert ep.runner().score() > 100 : "the bot still sees through the blindfold: " + ep.runner().score();
      assert !ep.blindfolded() && inkInField(ep) > 0 : "the crash shows what was hit";
      key(ep, java.awt.event.KeyEvent.VK_L, true);
      assert Records.load(earFile).ears == Ears.Mode.OFF && !Files.readString(earFile.toPath()).contains("ears=") : "off is not written";
      earFile.delete();

      // The file keeps both bests and the marker; damaged lines are skipped.
      Records r = Records.load(file);
      r.best = 812;
      r.botBest = 431;
      r.markerX = 150;
      r.markerY = 120;
      r.save();
      Records back = Records.load(file);
      assert back.best == 812 && back.botBest == 431 && back.markerX == 150 && back.markerY == 120;
      assert back.generations == 0 && back.champion == null : "no evolution saved yet";
      r.generations = 12;
      r.evolvedBest = 1500;
      r.champion = Brain.original();
      r.chart.add(700);
      r.chart.add(1500);
      r.save();
      back = Records.load(file);
      assert back.generations == 12 && back.evolvedBest == 1500 && back.champion.encode().equals(Brain.original().encode())
         && back.chart.equals(java.util.Arrays.asList(700, 1500)) && back.best == 812;
      assert back.sound : "sound starts on";
      back.sound = false;
      back.save();
      assert !Records.load(file).sound && Records.load(file).best == 812 : "sound=off is kept";
      try (FileOutputStream out = new FileOutputStream(file)) {
         out.write("best=oops\nbot=7\nmarker=1\n".getBytes(StandardCharsets.UTF_8));
      }
      Records broken = Records.load(file);
      assert broken.sound && broken.best == 0 && broken.botBest == 7 && broken.markerX == PixelBot.DEFAULT_X;
      file.delete();

      coachChecks();
      guideChecks();
      padChecks();
      uprightChecks();
      landChecks();
      timingChecks();
      System.out.println("RunnerCheck passed (bot average " + total / 6 + ", evolved record " + ev.championScore()
         + ", ear player average " + earTotal / 40 + ", " + lateTotal / 40 + " when up to 2 steps late)");
      System.exit(0);
   }

   /**
    * A run played by ear alone, from seed: on each beat to act on, jump 1 to late + 1 steps after it and hold as long as
    * the beat rings, or duck at once for as long. Stops at 3,000.
    */
   /**
    * The timing words: a player pressing on the beat sees PERFECT with its streak, 3 steps off GOOD, 5 off EARLY or
    * LATE (only just clearing), wider of the beat crashes; the bot sees none.
    */
   private static void timingChecks() throws Exception {
      assert Timing.grade(Ears.JUMP, -2) == Timing.PERFECT && Timing.grade(Ears.JUMP, 2) == Timing.PERFECT;
      assert Timing.grade(Ears.JUMP, 3) == Timing.GOOD && Timing.grade(Ears.JUMP, -3) == Timing.GOOD;
      assert Timing.grade(Ears.JUMP, 5) == Timing.EARLY && Timing.grade(Ears.JUMP, -5) == Timing.LATE;
      assert Timing.grade(Ears.DUCK, 30) == Timing.GOOD && Timing.grade(Ears.DUCK, -5) == Timing.LATE : "an early duck does no harm";
      String[] expect = { Timing.LATE, Timing.GOOD, Timing.PERFECT, Timing.GOOD, Timing.EARLY };
      int[] leads = { -4, -2, 0, 3, 5 };
      StringBuilder seen = new StringBuilder();
      for (int k = 0; k < leads.length; k++) {
         int jumps = 0;
         int score = 0;
         for (long seed = 1; seed <= 6; seed++) {
            List<String> words = new ArrayList<>();
            RunnerPanel p = gradedRun(seed, leads[k], words);
            score += p.runner().score();
            for (String w : words) {
               // Ducks are pressed on the beat, so they are PERFECT whatever the jumps' lead.
               assert w.startsWith(expect[k]) || w.startsWith(Timing.PERFECT) : "lead " + leads[k] + ", seed " + seed + ": " + words;
               jumps += w.startsWith(expect[k]) ? 1 : 0;
            }
            if (leads[k] == 0) {
               assert words.size() >= 30 && words.get(words.size() - 1).endsWith("x" + words.size()) && p.timing().streak() == words.size()
                  : "a streak of PERFECT: " + words;
            }
         }
         assert jumps >= 6 : "lead " + leads[k] + " shows " + expect[k] + " only " + jumps + " times";
         seen.append(leads[k]).append(": ").append(jumps).append(' ').append(expect[k]).append(", average ").append(score / 6).append("; ");
      }
      // The words are drawn while the run goes on, never while the bot plays.
      RunnerPanel shown = panel(3, null);
      shown.runner().press();
      shown.runner().release();
      for (int i = 0; i < 2000 && shown.timing().words().isEmpty() && shown.runner().state() == Runner.State.RUNNING; i++) {
         leadKeys(shown, 0);
      }
      assert !shown.timing().words().isEmpty() : "a word once the first obstacle has passed";
      int withWord = count(shot(shown), RunnerPanel.DINO.getRGB(), RunnerPanel.HEIGHT);
      shown.timing().words().clear();
      assert withWord > count(shot(shown), RunnerPanel.DINO.getRGB(), RunnerPanel.HEIGHT) : "PERFECT is drawn in the dinosaur's teal";
      RunnerPanel botPanel = panel(3, null);
      botPanel.setBot(true);
      for (int i = 0; i < 1500 && botPanel.runner().state() != Runner.State.CRASHED; i++) {
         botPanel.step();
         assert botPanel.timing().words().isEmpty() : "no words for the bot";
      }
      System.out.println("timing: steps before the beat " + seen);
   }

   private static BufferedImage shot(RunnerPanel p) {
      p.setSize(Runner.WIDTH, RunnerPanel.HEIGHT);
      BufferedImage img = new BufferedImage(Runner.WIDTH, RunnerPanel.HEIGHT, BufferedImage.TYPE_INT_RGB);
      Graphics2D g = img.createGraphics();
      p.paint(g);
      g.dispose();
      return img;
   }

   /**
    * One step of a player who jumps lead steps before each beat to act on (after it, for a lead under 0), holding as
    * long as the beat would ring, and ducks on the beat.
    */
   private static void leadKeys(RunnerPanel p, int lead) {
      Runner r = p.runner();
      p.step();
      if (r.state() != Runner.State.RUNNING) {
         return;
      }
      if (r.isJumping() && r.steps() >= leadHold) {
         r.release();
      }
      if (r.isDucking() && r.steps() >= leadHold) {
         r.duck(false);
      }
      for (Runner.Obstacle o : r.obstacles()) {
         int need = Ears.need(o);
         if (need == 0 || o.x + o.w < r.dinoX() + 4) {
            continue;
         }
         if (o.beats < 2 && Ears.stepsToAct(r, o) <= (need == Ears.DUCK ? 0 : lead) && !r.isJumping()) {
            o.beats = 2;   // pressed for: Play by ear is off in this panel, so its beats are free to mark it
            leadHold = r.steps() + Ears.holdSteps(r, o);
            r.duck(need == Ears.DUCK);
            if (need == Ears.JUMP) {
               r.press();
            }
         }
         return;
      }
   }

   private static long leadHold;

   /** A run of leadKeys up to 1,500 points or a crash, the words it showed in words. */
   private static RunnerPanel gradedRun(long seed, int lead, List<String> words) throws Exception {
      RunnerPanel p = panel(seed, null);
      p.runner().press();
      p.runner().release();
      leadHold = 0;
      while (p.runner().state() == Runner.State.RUNNING && p.runner().score() < 1500) {
         leadKeys(p, lead);
         for (Timing.Word w : p.timing().words()) {
            if (w.age == 1) {
               words.add(w.text);
            }
         }
      }
      return p;
   }

   /** The coach after a crash: its fix is checked by playing it with the keys, and its lines and marks. */
   private static void coachChecks() throws Exception {
      assert Coach.seconds(6).equals("0.10 s") && Coach.seconds(1).equals("0.05 s") && Coach.seconds(60).equals("1.00 s");
      int late = 0;
      int early = 0;
      int ducks = 0;
      for (long seed = 1; seed <= 30; seed++) {
         // No key after the start: the first cactus ends it, and the coach says when to jump.
         Runner r = new Runner(seed);
         r.press();
         r.release();
         stepToCrash(r);
         int crash = (int) r.steps();
         Coach c = Coach.of(r);
         assert c != null && c.fix == Coach.Fix.JUMP && c.line.startsWith("Jump when it reaches the mark") && c.pressX == -1
            : "seed " + seed + ": " + (c == null ? null : c.line);
         assert c.markX > r.crashedInto().x && c.markX < Runner.WIDTH && c.step < crash;
         assert passes(seed, c) : "seed " + seed + ": the coach's jump clears it";
         // Pressed a moment too late or too soon: it says which, and how much.
         for (int at : new int[] { crash - 2, crash - 38 }) {
            Runner p = new Runner(seed);
            p.press();
            p.release();
            while (p.state() == Runner.State.RUNNING) {
               if (p.steps() == at) {
                  p.press();
               } else if (p.steps() == at + 1) {
                  p.release();
               }
               p.step();
            }
            Coach pc = Coach.of(p);
            if (pc != null && pc.line.contains(" late: ")) {
               late++;
               assert pc.step < at && pc.pressX >= 0 : pc.line;
            } else if (pc != null && pc.line.contains(" early: ")) {
               early++;
               assert pc.step > at : pc.line;
            }
         }
      }
      for (long seed = 1; seed <= 80; seed++) {
         // Never ducking or jumping a bird: a middle bird's coach says duck, and the duck clears it.
         Runner b = new Runner(seed);
         b.press();
         b.release();
         int held = 0;
         while (b.state() == Runner.State.RUNNING) {
            Runner.Obstacle o = b.at(Runner.DINO_X);
            double ahead = o == null ? 999 : o.x - Runner.DINO_X - Runner.DINO_W;
            if (o != null && o.kind != Runner.Kind.BIRD && !b.isJumping() && ahead < b.speed() * 5 && ahead > 0) {
               b.press();
               held = 14;
            } else if (held > 0 && --held == 0) {
               b.release();
            }
            b.step();
         }
         if (b.crashedInto() != null && b.crashedInto().lift == Runner.BIRD_HEIGHTS[1]) {
            Coach bc = Coach.of(b);
            assert bc != null && bc.fix == Coach.Fix.DUCK && bc.line.startsWith("Duck under that bird") : bc == null ? null : bc.line;
            assert passes(seed, b, bc);
            ducks++;
         }
      }
      assert late >= 10 && early >= 5 && ducks >= 3 : "late " + late + ", early " + early + ", ducks " + ducks;

      // In the window: the line joins the score, the mark is drawn under the ground, and the bot's crashes get none.
      RunnerPanel p = panel(11, null);
      p.runner().press();
      p.runner().release();
      run(p);
      Coach c = p.coach();
      assert c != null && p.crashLines()[0].endsWith(" " + p.runner().score() + ". " + c.line) : p.crashLines()[0];
      BufferedImage shot = new BufferedImage(Runner.WIDTH, RunnerPanel.HEIGHT, BufferedImage.TYPE_INT_RGB);
      Graphics2D sg = shot.createGraphics();
      p.setSize(Runner.WIDTH, RunnerPanel.HEIGHT);
      for (int i = 0; i < 20; i++) {
         p.step();   // past the crash shake
      }
      p.paint(sg);
      sg.dispose();
      assert shot.getRGB(c.markX, Runner.GROUND + 9) == RunnerPanel.INK.getRGB() : "the mark under the ground";
      // The slow replay: past the shake the fix's run plays at half speed, its mark hollow until the fix presses and lit
      // from then on, the fix gets past what you hit, and the replay starts over. A touch screen's line names the pad.
      assert p.replayView() == null : "no replay during the shake";
      Runner.Obstacle hit = p.runner().crashedInto();
      double clear = p.runner().distance() + hit.x + hit.w - Runner.DINO_X;
      boolean hollow = false;
      boolean lit = false;
      boolean cleared = false;
      boolean looped = false;
      int frames = 0;
      long last = -1;
      for (int i = 0; i < 1200 && !looped; i++) {
         p.step();
         Runner v = p.replayView();
         if (v == null) {
            continue;
         }
         looped = last > v.steps();
         last = v.steps();
         frames++;
         cleared |= v.state() == Runner.State.RUNNING && v.distance() >= clear;
         Graphics2D rg = shot.createGraphics();
         p.paint(rg);
         rg.dispose();
         boolean filled = shot.getRGB(c.markX, Runner.GROUND + 9) == RunnerPanel.INK.getRGB();
         if (v.steps() < c.step) {
            hollow |= !filled;
         } else {
            lit |= filled;
         }
      }
      assert hollow && lit && cleared && looped : "replay: hollow " + hollow + ", lit " + lit + ", cleared " + cleared + ", looped " + looped;
      assert Coach.of(p.runner(), true).line.endsWith("tap JUMP.") : Coach.of(p.runner(), true).line;
      key(p, java.awt.event.KeyEvent.VK_SPACE, true);
      key(p, java.awt.event.KeyEvent.VK_SPACE, false);
      assert p.runner().state() == Runner.State.RUNNING && p.replayView() == null : "Space runs again during the replay";
      stepToCrash(p.runner());
      System.out.println("replay: " + frames + " steps a loop, the fix clears it");
      p.setBot(true);
      for (int i = 0; i < 600 && p.runner().state() != Runner.State.RUNNING; i++) {
         p.step();
      }
      run(p);
      assert p.coach() == null : "no coach for the bot";

      // Fast enough to run at a crash: a long run of good play, coached.
      RunnerPanel y = panel(3, null);
      y.runner().press();
      runYou(y);
      long t0 = System.nanoTime();
      Coach.of(y.runner());
      long ms = (System.nanoTime() - t0) / 1000000;
      System.out.println("coach: late " + late + ", early " + early + ", ducks " + ducks + "; after a "
         + y.runner().steps() + "-step run in " + ms + " ms");
   }

   /**
    * The mark that says when to jump or duck: a player who only follows it (tapping when it lights with TAP, holding
    * while it says HOLD, ducking while it says DUCK) gets well past the first cacti; it is drawn filled when lit; it goes once your best reaches 700,
    * and never shows for the bot.
    */
   private static void guideChecks() throws Exception {
      int reached = 0;
      int total = 0;
      for (long seed = 1; seed <= 10; seed++) {
         RunnerPanel p = panel(seed, null);
         Runner r = p.runner();
         assert p.guiding() && p.guide()[1] == 0 : "the ready screen shows the mark, unlit";
         r.press();
         r.release();
         boolean lit = false;
         boolean wasLit = false;
         long pressed = 0;
         BufferedImage shot = new BufferedImage(Runner.WIDTH, RunnerPanel.HEIGHT, BufferedImage.TYPE_INT_RGB);
         p.setSize(Runner.WIDTH, RunnerPanel.HEIGHT);
         while (r.state() == Runner.State.RUNNING && r.score() < RunnerPanel.GUIDE_UNTIL) {
            // As the screen says: tap when it lights with TAP, hold while it says HOLD, duck while it says DUCK.
            int[] g = p.guide();
            boolean jump = g[1] == 1 && g[0] == Ears.JUMP;
            if (jump && !r.isJumping() && !wasLit) {
               r.press();
               pressed = r.steps();
            } else if (!jump || g[2] == 0 && r.steps() - pressed >= 2) {
               r.release();   // a quick tap
            }
            wasLit = g[1] == 1;
            r.duck(g[1] == 1 && g[0] == Ears.DUCK);
            if (g[1] == 1 && !lit) {
               Graphics2D sg = shot.createGraphics();
               p.paint(sg);
               sg.dispose();
               assert shot.getRGB(RunnerPanel.guideX(r, g[0]), Runner.GROUND + 9) == RunnerPanel.INK.getRGB() : "the lit mark is filled";
               lit = true;
            }
            p.step();
         }
         total += r.score();
         reached += r.score() >= RunnerPanel.GUIDE_UNTIL ? 1 : 0;
         assert lit && r.score() > 150 : "seed " + seed + ": following the mark scored " + r.score();
      }
      assert reached >= 8 : "following the mark reached " + RunnerPanel.GUIDE_UNTIL + " on " + reached + " of 10";
      RunnerPanel fresh = panel(1, null);
      fresh.setBot(true);
      assert !fresh.guiding() : "never for the bot";
      fresh.setBot(false);
      assert fresh.guiding();
      File file = File.createTempFile("dinogame", ".txt");
      file.delete();
      file.deleteOnExit();
      Records past = Records.load(file);
      past.best = RunnerPanel.GUIDE_UNTIL;
      assert !new RunnerPanel(past, 1).guiding() : "gone once your best reaches the first night";
      System.out.println("guide: following the mark reached " + RunnerPanel.GUIDE_UNTIL + " on " + reached + " of 10 courses, average "
         + total / 10);
   }

   /**
    * The thumb pads (a phone held upright): only when asked for, under the game; a press on RUN starts the run, DUCK ducks
    * until let go, JUMP jumps, the lit mark fills its pad, a crash's pad says RUN AGAIN, and in two players they are P1 and P2.
    */
   /** The land behind a run: drawn, never ink, and the mesas slide an eighth as far as the ground. */
   private static void landChecks() {
      BufferedImage a = landAt(0);
      BufferedImage b = landAt(800);
      int far = 0;
      int near = 0;
      int same = 0;
      int row = Runner.GROUND - 30;
      for (int x = 0; x < Runner.WIDTH; x++) {
         for (int y = 0; y < Runner.GROUND; y++) {
            int c = a.getRGB(x, y);
            assert !ObstacleDetector.isObstacle(c & 0xFFFFFF) : "land the bot would see at " + x + "," + y;
            far += c == Land.FAR.getRGB() ? 1 : 0;
            near += c == Land.NEAR.getRGB() ? 1 : 0;
         }
         if (x >= 100) {
            same += a.getRGB(x, row) == b.getRGB(x - 100, row) ? 1 : 0;
         }
      }
      assert far > 2000 && near > 2000 : "mesas " + far + ", dunes " + near;
      assert same == Runner.WIDTH - 100 : "800 along the ground is 100 for the mesas, " + same;
   }

   private static BufferedImage landAt(double distance) {
      BufferedImage img = new BufferedImage(Runner.WIDTH, RunnerPanel.HEIGHT, BufferedImage.TYPE_INT_RGB);
      Graphics2D g = img.createGraphics();
      g.setColor(RunnerPanel.PAPER);
      g.fillRect(0, 0, Runner.WIDTH, RunnerPanel.HEIGHT);
      Land.paint(g, distance, 0);
      g.dispose();
      return img;
   }

   private static void padChecks() throws Exception {
      assert panel(1, null).getPreferredSize().height == RunnerPanel.HEIGHT : "no pads unless asked for";
      File file = File.createTempFile("dinogame", ".txt");
      file.delete();
      file.deleteOnExit();
      RunnerPanel p = new RunnerPanel(Records.load(file), 1, Sounds.silent(false), true, 0);
      int height = RunnerPanel.HEIGHT + RunnerPanel.PADS;
      assert p.getPreferredSize().height == height;
      p.setSize(Runner.WIDTH, height);
      Runner r = p.runner();
      int padY = RunnerPanel.HEIGHT + RunnerPanel.PADS / 2;
      int duckX = Runner.WIDTH / 4;
      int jumpX = Runner.WIDTH * 3 / 4;
      mouse(p, jumpX, padY, true);
      assert r.state() == Runner.State.RUNNING : "RUN starts the run";
      mouse(p, jumpX, padY, false);
      while (r.isJumping()) {
         p.step();
      }
      mouse(p, duckX, padY, true);
      p.step();
      assert r.isDucking() : "DUCK ducks while held";
      mouse(p, duckX, padY, false);
      p.step();
      assert !r.isDucking() : "and lets go";
      mouse(p, jumpX, padY, true);
      assert r.isJumping() : "JUMP jumps";
      mouse(p, jumpX, padY, false);
      BufferedImage shot = new BufferedImage(Runner.WIDTH, height, BufferedImage.TYPE_INT_RGB);
      // The lit mark fills the pad it asks for (sampled at the pad's top left, inside its border, clear of its words).
      boolean litPad = false;
      for (int i = 0; i < 600 && r.state() == Runner.State.RUNNING && !litPad; i++) {
         int[] g = p.guide();
         if (g[1] == 1 && !r.isJumping()) {
            Graphics2D sg = shot.createGraphics();
            p.paint(sg);
            sg.dispose();
            int x = g[0] == Ears.DUCK ? 30 : Runner.WIDTH / 2 + 24;
            litPad = shot.getRGB(x, RunnerPanel.HEIGHT + 20) == RunnerPanel.INK.getRGB()
               && shot.getRGB(g[0] == Ears.DUCK ? Runner.WIDTH / 2 + 24 : 30, RunnerPanel.HEIGHT + 20) == RunnerPanel.PAPER.getRGB();
         }
         p.step();
      }
      assert litPad : "the lit mark fills its pad, the other stays paper";
      stepToCrash(r);
      for (int i = 0; i < 30; i++) {
         p.step();
      }
      mouse(p, jumpX, padY, true);
      mouse(p, jumpX, padY, false);
      assert r.state() == Runner.State.RUNNING : "RUN AGAIN runs again";
      p.togglePlayers();
      mouse(p, duckX, padY, true);
      mouse(p, duckX, padY, false);
      assert p.duel().running() : "either pad starts both players";
      while (p.duel().p1.isJumping() || p.duel().p2.isJumping()) {
         p.step();
      }
      mouse(p, duckX, padY, true);
      assert p.duel().p1.isJumping() && !p.duel().p2.isJumping() : "the left pad is P1's jump";
      mouse(p, duckX, padY, false);
      System.out.println("pads: run, duck, jump, lit mark, run again and two players");
   }

   /**
    * A phone held upright: the layout only on a screen tall enough; the close-up twice the game's size, pulling back to
    * one and a half as the run speeds up; a tap on the close-up or JUMP jumps and DUCK ducks; the buttons, with one for
    * the bot, turn things on, and Whole run comes last; the bot's eye is dragged where the camera shows it.
    */
   private static void uprightChecks() throws Exception {
      int tall = Upright.height(390, 800);
      assert tall == Runner.WIDTH * 800 / 390 && Upright.height(360, 640) > 0 : "a phone's screen, as wide as the game";
      assert Upright.height(640, 520) == 0 && Upright.height(800, 390) == 0 && Upright.height(700, 1000) == 0 : "too low: pads under the game";
      assert Upright.zoom(Runner.START_SPEED) == 2 && Math.abs(Upright.zoom(Runner.MAX_SPEED) - 1.5) < 1e-9;
      assert Upright.zoom(8) < 2 && Upright.zoom(8) > Upright.zoom(11) : "the camera pulls back as the run speeds up";
      // Play by ear's warning beat sounds BEAT steps before the mark: the obstacle is on screen by then, at every speed.
      double lead = (Ears.markX(new Runner(1), Ears.JUMP) - Runner.DINO_X - 27) / Runner.START_SPEED + Ears.BEAT;
      for (double speed = Runner.START_SPEED; speed <= Runner.MAX_SPEED; speed += 0.5) {
         double warned = Runner.DINO_X + 27 + lead * speed;
         assert warned < Runner.WIDTH / Upright.zoom(speed) : "at speed " + speed + " the warning comes at " + warned;
      }
      assert Upright.label("Race your ghost (G)").equals("Race your ghost") && Upright.label("Sure? Tap again").equals("Sure? Tap again");

      File file = File.createTempFile("dinogame", ".txt");
      file.delete();
      file.deleteOnExit();
      RunnerPanel p = new RunnerPanel(Records.load(file), 1, Sounds.silent(false), true, tall);
      assert p.getPreferredSize().height == tall && p.getPreferredSize().width == Runner.WIDTH;
      p.setSize(Runner.WIDTH, tall);
      assert new RunnerPanel(Records.load(file), 1, Sounds.silent(false), false, tall).getPreferredSize().height == RunnerPanel.HEIGHT : "only with the pads";
      Runner r = p.runner();
      // The dinosaur is drawn twice its size: four times the pixels of the game at its own size.
      BufferedImage own = new BufferedImage(Runner.WIDTH, RunnerPanel.HEIGHT, BufferedImage.TYPE_INT_RGB);
      Graphics2D og = own.createGraphics();
      RunnerPanel desk = panel(1, null);
      desk.setSize(Runner.WIDTH, RunnerPanel.HEIGHT);
      desk.paint(og);
      og.dispose();
      BufferedImage shot = uprightShot(p, tall);
      int small = count(own, RunnerPanel.DINO.getRGB(), RunnerPanel.HEIGHT);
      assert small > 300 && count(shot, RunnerPanel.DINO.getRGB(), Upright.BAND) == 4 * small : "the close-up is twice the size";
      assert count(shot, RunnerPanel.DINO.getRGB(), tall) == 4 * small : "and nothing of the game is drawn under the band";
      int[] at = p.world(2 * 100, Upright.BAND - 2 * (RunnerPanel.STRIP - 50));
      assert at[0] == 100 && at[1] == 50 : "a point of the close-up in the game's pixels: " + at[0] + "," + at[1];

      int padY = Upright.PADS_TOP + (tall - Upright.PADS_TOP) / 2;
      int duckX = Runner.WIDTH / 4;
      int jumpX = Runner.WIDTH * 3 / 4;
      mouse(p, jumpX, padY, true);
      assert r.state() == Runner.State.RUNNING : "RUN starts the run";
      mouse(p, jumpX, padY, false);
      while (r.isJumping()) {
         p.step();
      }
      mouse(p, duckX, tall - 2, true);
      p.step();
      assert r.isDucking() : "DUCK ducks, down to the bottom of the screen";
      mouse(p, duckX, tall - 2, false);
      p.step();
      mouse(p, 500, 300, true);
      assert r.isJumping() : "a tap on the close-up jumps";
      mouse(p, 500, 300, false);
      while (r.isJumping()) {
         p.step();
      }

      // The buttons: Sound, By ear, Two players, Evolve a bot and Watch the bot, three to a row.
      uprightShot(p, tall);
      int[] botChip = Upright.chip(4, 5);
      assert botChip[1] >= Upright.BAND && botChip[1] + botChip[3] <= Upright.PADS_TOP && botChip[0] + botChip[2] <= Runner.WIDTH;
      mouse(p, botChip[0] + 20, botChip[1] + 20, true);
      mouse(p, botChip[0] + 20, botChip[1] + 20, false);
      assert p.bot().isOn() && !r.isJumping() : "Watch the bot turns the bot on, and is not a jump";
      // Its eye is dragged where the close-up shows it.
      double zoom = Upright.zoom(r.speed());
      int ex = (int) ((p.bot().x() + 5) * zoom);
      int ey = (int) (Upright.BAND - (RunnerPanel.STRIP - p.bot().y() - 5) * zoom);
      mouse(p, ex, ey, true);
      java.awt.event.MouseEvent drag = new java.awt.event.MouseEvent(p, java.awt.event.MouseEvent.MOUSE_DRAGGED, 0, 0,
         ex + 40, ey - 20, 1, false, java.awt.event.MouseEvent.BUTTON1);
      int beforeX = p.bot().x();
      int beforeY = p.bot().y();
      for (java.awt.event.MouseMotionListener l : p.getMouseMotionListeners()) {
         l.mouseDragged(drag);
      }
      mouse(p, ex + 40, ey - 20, false);
      assert Math.abs(p.bot().x() - beforeX - 40 / zoom) < 2 && Math.abs(p.bot().y() - beforeY + 20 / zoom) < 2
         : "the eye moved " + (p.bot().x() - beforeX) + "," + (p.bot().y() - beforeY);
      uprightShot(p, tall);
      mouse(p, botChip[0] + 20, botChip[1] + 20, true);
      mouse(p, botChip[0] + 20, botChip[1] + 20, false);
      assert !p.bot().isOn() : "Bot off";

      // After a crash of your own Whole run joins as the last button, across the third row, and the others stay put.
      RunnerPanel q = new RunnerPanel(Records.load(file), 1, Sounds.silent(false), true, tall);
      q.setSize(Runner.WIDTH, tall);
      assert Upright.chip(6, 7)[2] == Runner.WIDTH - 2 * Upright.chip(6, 7)[0] : "a seventh button across the third row";
      mouse(q, jumpX, padY, true);
      mouse(q, jumpX, padY, false);
      run(q);
      for (int i = 0; i < 30; i++) {
         q.step();
      }
      BufferedImage crash = uprightShot(q, tall);
      int[] wholeChip = Upright.chip(6, 7);   // a ghost was kept, so Race your ghost is there too
      assert Upright.chip(4, 7)[0] == Upright.chip(4, 6)[0];
      assert crash.getRGB(wholeChip[0] + 20, wholeChip[1] + 8) == RunnerPanel.INK.getRGB() : "Whole run is drawn filled";
      // In the browser Send run shares the third row with it, half each.
      q.linked("https://example.com/DinoGame/index.html", null);
      BufferedImage sendShot = uprightShot(q, tall);
      int[] sendChip = Upright.chip(7, 8);
      assert Upright.chip(6, 8)[2] == sendChip[2] && sendChip[0] + sendChip[2] == Runner.WIDTH - Upright.chip(6, 8)[0]
         && sendChip[1] == wholeChip[1] && sendChip[2] > 300 : "Whole run and Send run share the third row";
      assert sendShot.getRGB(sendChip[0] + 20, sendChip[1] + 8) == RunnerPanel.INK.getRGB() : "Send run is drawn filled";
      if (java.awt.GraphicsEnvironment.isHeadless()) {   // never the real clipboard
         mouse(q, sendChip[0] + 100, sendChip[1] + 20, true);
         mouse(q, sendChip[0] + 100, sendChip[1] + 20, false);
         assert q.crashLines()[1].equals("Could not copy the link.") : "Send run is tapped";
      }
      mouse(q, wholeChip[0] + 100, wholeChip[1] + 20, true);
      mouse(q, wholeChip[0] + 100, wholeChip[1] + 20, false);
      assert q.picture() != null : "Whole run shows the run";
      // Laid out for half the screen's width and drawn twice its size: the rows fit, and the ribbon fills the band.
      RunPicture wp = q.picture();
      int[] wend = wp.at(wp.you.end());
      assert wend[1] == wp.rows - 1 && wend[0] <= Runner.WIDTH / 2 - 10 && wp.rowHeight() >= 150 / wp.shrink + 4 : wp.rows + " rows at 1/" + wp.shrink;
      BufferedImage whole = uprightShot(q, tall);
      int ribbon = count(whole, RunPicture.TRAIL.getRGB(), Upright.BAND);
      assert ribbon > 1200 && ribbon == count(whole, RunPicture.TRAIL.getRGB(), tall) : "the ribbon, twice its size, in the band: " + ribbon;
      mouse(q, jumpX, padY, true);
      mouse(q, jumpX, padY, false);
      assert q.picture() == null && q.runner().state() == Runner.State.RUNNING : "RUN AGAIN closes it and runs";

      // Two players race in the close-up too: P1 at twice its size, the scores over it.
      File duoFile = File.createTempFile("dinogame", ".txt");
      duoFile.delete();
      duoFile.deleteOnExit();
      RunnerPanel d = new RunnerPanel(Records.load(duoFile), 1, Sounds.silent(false), true, tall);
      d.setSize(Runner.WIDTH, tall);
      uprightShot(d, tall);   // the buttons are placed as they are drawn
      int[] twoChip = Upright.chip(2, 5);
      mouse(d, twoChip[0] + 20, twoChip[1] + 20, true);
      mouse(d, twoChip[0] + 20, twoChip[1] + 20, false);
      assert d.duel() != null : "Two players";
      BufferedImage duo = uprightShot(d, tall);
      int p1 = count(duo, RunnerPanel.DINO.getRGB(), Upright.BAND) - count(duo, RunnerPanel.DINO.getRGB(), Upright.SKY);
      assert p1 == 4 * small : "P1 in close-up: " + p1 + " pixels, " + small + " at its own size";
      assert count(duo, RunnerPanel.P2.getRGB(), Upright.BAND) - count(duo, RunnerPanel.P2.getRGB(), Upright.SKY) > 2 * small : "and P2";
      mouse(d, 100, 400, true);
      mouse(d, 100, 400, false);
      assert d.duel().running() : "a tap on the left half starts both";
      for (int i = 0; i < 30; i++) {
         d.step();
      }
      uprightShot(d, tall);

      // The evolving bots race at the game's own size along the band's bottom, every eye in sight; the badge, the
      // record and the chart fill the sky above at twice their size.
      int[] evolveChip = Upright.chip(2, 3);
      mouse(d, evolveChip[0] + 20, evolveChip[1] + 20, true);
      mouse(d, evolveChip[0] + 20, evolveChip[1] + 20, false);
      assert d.evolution() != null : "Evolve a bot";
      BufferedImage evo = uprightShot(d, tall);
      assert evo.getRGB(40, 30) == RunnerPanel.INK.getRGB() && evo.getRGB(40, 60) == RunnerPanel.INK.getRGB() : "the badge, twice its size";
      int leadPixels = count(evo, RunnerPanel.DINO.getRGB(), Upright.BAND);
      assert leadPixels > small / 2 && leadPixels < 3 * small && count(evo, RunnerPanel.DINO.getRGB(), Upright.BAND - RunnerPanel.STRIP) == 0 : "the race at its own size, at the bottom: " + leadPixels + " pixels, " + small + " at its own size";

      // The words between runs are broken to fit the screen.
      java.awt.FontMetrics fm = shot.createGraphics().getFontMetrics(new java.awt.Font(java.awt.Font.SANS_SERIF, java.awt.Font.PLAIN, 24));
      String words = "Jump when a cactus reaches the mark under the ground: a quick tap, or hold on HOLD.";
      List<String> lines = Upright.wrap(fm, words, 400);
      assert lines.size() > 1 && String.join(" ", lines).equals(words);
      for (String line : lines) {
         assert fm.stringWidth(line) <= 400 : line;
      }
      System.out.println("upright phone: the close-up, its camera, the pads, the buttons, the bot's eye, the whole run, two players and the bots");
   }

   /**
    * Send run (C), in the browser only: its link carries the run (course, score and keys), and a page opened with
    * it races that run at once, says whose it is, and lets it go on G; your own ghost stays yours.
    */
   private static void friendChecks() throws Exception {
      String page = "https://example.com/DinoGame/index.html";
      File sfile = File.createTempFile("dinogame", ".txt");
      sfile.delete();
      RunnerPanel sp = new RunnerPanel(Records.load(sfile), 11);
      sp.runner().press();
      runYou(sp);
      assert sp.runLink() == null : "the desktop makes no links";
      sp.linked(page, null);
      String link = sp.runLink();
      assert link.startsWith(page + "?race=") && link.indexOf(',') < 0 && link.indexOf('%') < 0 : link;
      Ghost sent = Ghost.fromLink(link + "&embed");
      assert sent != null && sent.encode().equals(Records.load(sfile).ghost.encode()) : "the link carries the run";
      assert Ghost.fromLink(page + "?embed&race=1.2.9.3") == null && Ghost.fromLink(page + "?embed") == null
         && Ghost.fromLink(page + "?trace=1.2") == null && Ghost.fromLink(page + "?race=x") == null : "damaged links race nothing";
      if (java.awt.GraphicsEnvironment.isHeadless()) {   // never the real clipboard
         key(sp, java.awt.event.KeyEvent.VK_C, true);
         assert sp.crashLines()[1].equals("Could not copy the link.") && sp.crashLines()[0].startsWith("New best") : String.join("|", sp.crashLines());
      }
      sp.setBot(true);
      assert sp.runLink() == null : "not once the bot has played";
      sfile.delete();

      // The friend's side: their run is raced at once, its score at the top left; a run without keys loses to it.
      File ffile = File.createTempFile("dinogame", ".txt");
      ffile.delete();
      RunnerPanel fp = new RunnerPanel(Records.load(ffile), 99);
      fp.linked(page, sent);
      fp.runner().press();
      fp.step();
      assert fp.ghost() == sent && fp.runner().course() == sent.course : "a friend's link races their run";
      run(fp);
      assert fp.crashLines()[1].equals("Their run goes on to " + sent.score + ". Watch where it jumps.") : fp.crashLines()[1];
      Ghost mine = Records.load(ffile).ghost;
      assert mine != null && mine.score == fp.runner().score() && mine.score < sent.score : "your own ghost is your run";
      // Beating their run says so and asks for yours back.
      RunnerPanel bp = new RunnerPanel(Records.load(ffile), 98);
      bp.linked(page, mine);
      bp.runner().press();
      runYou(bp);
      int beat = bp.runner().score() - mine.score;
      assert beat > 0 && bp.crashLines()[1].equals("You beat their run by " + beat + ". Press C to send yours back.") : bp.crashLines()[1];
      // G lets their run go: new courses, and G again races your own ghost.
      fp.toggleRace();
      fp.runner().press();
      fp.step();
      assert fp.ghost() == null && fp.runner().course() != sent.course : "G leaves their run";
      fp.toggleRace();
      fp.runner().press();
      fp.step();
      assert fp.ghost() != null && fp.ghost().score == mine.score && fp.ghost() != sent :"G again races your own ghost";
      ffile.delete();
      System.out.println("friend's link: Send run carries the run, and a page opened with it races it (" + link.length() + " characters for " + sent.score + ")");
   }

   /**
    * Race the bot (V): a bot plays each new course before you start, and runs beside you as a ghost; the rounds are counted.
    */
   private static void rivalChecks() throws Exception {
      // A bot's run is a ghost: replayed from its keys it crashes with the same score; past the finish it runs into the next obstacle.
      Brain strong = Brain.decode("144,146,65,117,120,299");
      long t0 = System.nanoTime();
      Ghost long1 = Ghost.ofBot(strong, 1);
      long ms = (System.nanoTime() - t0) / 1_000_000;
      assert long1.score >= Evolution.FINISH && long1.encode().equals(Ghost.ofBot(strong, 1).encode()) : long1.score;
      Ghost replay = long1.copy();
      replay.start();
      while (replay.runner().state() == Runner.State.RUNNING) {
         replay.step();
      }
      assert replay.runner().score() == long1.score : "the bot's ghost replays to its score";

      File file = File.createTempFile("dinogame", ".txt");
      file.delete();
      RunnerPanel p = new RunnerPanel(Records.load(file), 21);
      key(p, java.awt.event.KeyEvent.VK_V, true);
      p.runner().press();
      p.step();
      long course = p.runner().course();
      Ghost bot = p.ghost();
      assert bot != null && bot.course == course && bot.score == Ghost.ofBot(Brain.original(), course).score
         : "with no champion, the original bot races you on this course";
      run(p);   // no keys: the first cactus ends it, and the bot runs on
      String[] lines = p.crashLines();
      assert lines[1].equals("The bot runs on to " + bot.score + ". Rounds: you 0, the bot 1.") : lines[1];
      assert Records.load(file).ghost != null : "your run still counts for your best and your ghost";
      // The next run is a new course, played by the bot again.
      for (int i = 0; i < 30; i++) {
         p.step();
      }
      key(p, java.awt.event.KeyEvent.VK_SPACE, true);
      key(p, java.awt.event.KeyEvent.VK_SPACE, false);
      p.step();
      assert p.runner().course() != course && p.ghost() != bot && p.ghost().course == p.runner().course() : "a new course each run";
      runYou(p);
      int mine = p.runner().score();
      int theirs = p.ghost().score;
      String expect = mine > theirs ? "You beat the bot by " + (mine - theirs) + ". Rounds: you 1, the bot 1."
         : mine == theirs ? "A dead heat with the bot. Rounds: you 0, the bot 1."
         : "The bot runs on to " + theirs + ". Rounds: you 0, the bot 2.";
      assert p.crashLines()[1].equals(expect) : p.crashLines()[1] + " / " + expect;
      // V again: no bot; P leaves it too.
      key(p, java.awt.event.KeyEvent.VK_V, true);
      p.runner().press();
      p.step();
      assert p.ghost() == null : "V again races nobody";
      key(p, java.awt.event.KeyEvent.VK_V, true);
      p.togglePlayers();
      p.togglePlayers();
      p.runner().press();
      p.step();
      assert p.ghost() == null : "P leaves the bot race";
      file.delete();

      // From Evolve a bot, V leaves the evolution and races the saved champion.
      File cfile = File.createTempFile("dinogame", ".txt");
      cfile.delete();
      Records rec = Records.load(cfile);
      rec.champion = strong;
      RunnerPanel cp = new RunnerPanel(rec, 22);
      key(cp, java.awt.event.KeyEvent.VK_E, true);
      assert cp.evolution() != null;
      key(cp, java.awt.event.KeyEvent.VK_V, true);
      cp.runner().press();
      cp.step();
      assert cp.evolution() == null && cp.ghost() != null
         && cp.ghost().encode().equals(Ghost.ofBot(strong, cp.runner().course()).encode()) : "V races the champion";
      cfile.delete();
      System.out.println("race the bot: the champion's run to " + long1.score + " was played in " + ms + " ms; the rounds count");
   }

   /**
    * Rewind (R): after a crash of your own the run goes back about 3 s to a moment on the ground, exactly as it was
    * then, waits through a count-in and runs on; a rewound run is practice and keeps no record.
    */
   /** Where your runs ended: each run of your own leaves a cross in the sand (the last 10 kept), your best a flag. */
   private static void endsChecks() throws Exception {
      File file = File.createTempFile("dinogame", ".txt");
      file.delete();
      RunnerPanel p = new RunnerPanel(Records.load(file), 13);
      p.runner().press();
      runYou(p);
      int score = p.runner().score();
      assert Records.load(file).ends.equals(List.of(score)) : "a run of your own is kept: " + Records.load(file).ends;
      key(p, java.awt.event.KeyEvent.VK_R, true);
      run(p);
      assert Records.load(file).ends.size() == 1 : "a rewound run is practice";
      p.setBot(true);
      for (int i = 0; i < 400 && p.runner().state() != Runner.State.RUNNING; i++) {
         p.step();
      }
      run(p);
      assert Records.load(file).ends.size() == 1 : "the bot's run is not yours";
      Records r = Records.load(file);
      for (int i = 1; i <= 12; i++) {
         r.ended(i);
      }
      assert Records.load(file).ends.size() == Records.ENDS && Records.load(file).ends.get(0) == 3 : "the last 10";
      Files.writeString(file.toPath(), "best=12\nends=8,x\n");
      assert Records.load(file).ends.isEmpty() : "a damaged line is skipped";

      // Drawn on the course: the latest cross solid, an older one fainter, and the best's flag in the dinosaur's teal.
      Files.writeString(file.toPath(), "best=12\nends=8,12\n");
      RunnerPanel q = new RunnerPanel(Records.load(file), 13);
      q.runner().press();
      for (int i = 0; i < 5; i++) {
         q.step();
      }
      q.setSize(Runner.WIDTH, RunnerPanel.HEIGHT);
      BufferedImage shot = new BufferedImage(Runner.WIDTH, RunnerPanel.HEIGHT, BufferedImage.TYPE_INT_RGB);
      Graphics2D g = shot.createGraphics();
      q.paint(g);
      g.dispose();
      int last = RunnerPanel.endX(q.runner(), 12);
      int older = RunnerPanel.endX(q.runner(), 8);
      int cross = Runner.GROUND + 9;
      assert last > Runner.WIDTH / 2 && last < Runner.WIDTH - 20 && older < last - 100 : "on screen ahead: " + older + ", " + last;
      assert shot.getRGB(last, cross) == RunnerPanel.MUTED.getRGB() : "the last run's cross";
      int faint = shot.getRGB(older, cross);
      assert faint != RunnerPanel.MUTED.getRGB() && faint != RunnerPanel.SAND.getRGB() : "an older one, fainter";
      assert shot.getRGB(last + 3, Runner.GROUND - RunnerPanel.END_FLAG + 5) == RunnerPanel.DINO.getRGB() : "the best's flag";
      q.setBot(true);
      g = shot.createGraphics();
      q.paint(g);
      g.dispose();
      assert shot.getRGB(last + 3, Runner.GROUND - RunnerPanel.END_FLAG + 5) != RunnerPanel.DINO.getRGB() : "not while the bot plays";
      file.delete();
      System.out.println("ends: a run of your own leaves a cross where it ended, the last 10 kept; the best a flag");
   }

   private static void rewindChecks() throws Exception {
      File file = File.createTempFile("dinogame", ".txt");
      file.delete();
      RunnerPanel p = new RunnerPanel(Records.load(file), 13);
      p.runner().press();
      runYou(p);
      Runner r = p.runner();
      int crash = (int) r.steps();
      int score = r.score();
      Ghost whole = Ghost.of(r);
      assert crash > 400 && Records.load(file).best == score : "a run of your own: " + score;
      key(p, java.awt.event.KeyEvent.VK_R, true);
      int at = (int) r.steps();
      assert r.state() == Runner.State.RUNNING && at <= crash - 180 && at > crash - 300 && !r.isJumping() && !r.isDucking()
         : "back to step " + at + " of " + crash;
      // Exactly where the run was then: the same distance, speed and obstacles as the run played again to that step.
      whole.start();
      while (whole.runner().steps() < at) {
         whole.step();
      }
      assert whole.runner().distance() == r.distance() && whole.runner().speed() == r.speed()
         && whole.runner().obstacles().size() == r.obstacles().size() && whole.runner().obstacles().get(0).x == r.obstacles().get(0).x;
      // The count-in: the run stands still and a jump does nothing, then it runs on.
      key(p, java.awt.event.KeyEvent.VK_SPACE, true);
      key(p, java.awt.event.KeyEvent.VK_SPACE, false);
      for (int i = 0; i < 90; i++) {
         p.step();
      }
      assert r.steps() == at && !r.isJumping() : "still during the count-in";
      p.step();
      assert r.steps() == at + 1;
      // Played with no keys it crashes; practice keeps no record, and says so.
      run(p);
      assert p.crashLines()[1].equals("Rewound once: practice, so it counts for no record.") : p.crashLines()[1];
      Records kept = Records.load(file);
      assert kept.best == score && kept.ghost.score == score : "the record and the ghost stay the run before the rewind";
      p.linked("https://example.com/DinoGame/index.html", null);
      assert p.runLink() == null : "a rewound run cannot be sent";
      // The rewound run's keys play again into the same run, so the whole run, the coach and the replay still hold.
      Ghost again = Ghost.of(r);
      again.start();
      while (again.runner().state() == Runner.State.RUNNING) {
         again.step();
      }
      assert again.runner().steps() == r.steps() && again.runner().score() == r.score() : "the rewound run plays again";
      // The button beside the round arrow rewinds it too, once Space could run again; a second rewind is counted.
      for (int i = 0; i < 30; i++) {
         p.step();
      }
      p.setSize(Runner.WIDTH, RunnerPanel.HEIGHT);
      BufferedImage shot = new BufferedImage(Runner.WIDTH, RunnerPanel.HEIGHT, BufferedImage.TYPE_INT_RGB);
      Graphics2D g = shot.createGraphics();
      p.paint(g);
      g.dispose();
      assert shot.getRGB(Runner.WIDTH / 2 + 30, 155) == RunnerPanel.INK.getRGB() : "the Rewind button, filled";
      mouse(p, Runner.WIDTH / 2 + 30, 147, true);
      mouse(p, Runner.WIDTH / 2 + 30, 147, false);
      assert r.state() == Runner.State.RUNNING && !r.isJumping() : "a click on Rewind rewinds, and is no jump";
      run(p);
      assert p.crashLines()[1].startsWith("Rewound 2 times") : p.crashLines()[1];
      // A new run is a run again: it counts.
      for (int i = 0; i < 30; i++) {
         p.step();
      }
      key(p, java.awt.event.KeyEvent.VK_SPACE, true);
      key(p, java.awt.event.KeyEvent.VK_SPACE, false);
      p.step();
      run(p);
      assert !p.crashLines()[1].startsWith("Rewound") : p.crashLines()[1];
      // Not after the bot's run.
      p.setBot(true);
      int bot = (int) r.steps();
      key(p, java.awt.event.KeyEvent.VK_R, true);
      assert r.state() == Runner.State.CRASHED && r.steps() == bot : "the bot's run is not rewound";
      file.delete();
      System.out.println("rewind: from step " + crash + " back to " + at + ", exactly as it was; practice keeps no record");
   }

   private static BufferedImage uprightShot(RunnerPanel p, int tall) {
      BufferedImage shot = new BufferedImage(Runner.WIDTH, tall, BufferedImage.TYPE_INT_RGB);
      Graphics2D g = shot.createGraphics();
      p.paint(g);
      g.dispose();
      return shot;
   }

   /** How many pixels of img's top rows are exactly rgb. */
   private static int count(BufferedImage img, int rgb, int rows) {
      int n = 0;
      for (int y = 0; y < rows; y++) {
         for (int x = 0; x < img.getWidth(); x++) {
            n += img.getRGB(x, y) == rgb ? 1 : 0;
         }
      }
      return n;
   }

   private static void mouse(RunnerPanel p, int x, int y, boolean down) {
      java.awt.event.MouseEvent e = new java.awt.event.MouseEvent(p, down ? java.awt.event.MouseEvent.MOUSE_PRESSED
         : java.awt.event.MouseEvent.MOUSE_RELEASED, 0, 0, x, y, 1, false, java.awt.event.MouseEvent.BUTTON1);
      for (java.awt.event.MouseListener l : p.getMouseListeners()) {
         if (down) {
            l.mousePressed(e);
         } else {
            l.mouseReleased(e);
         }
      }
   }

   private static void stepToCrash(Runner r) {
      while (r.state() == Runner.State.RUNNING) {
         r.step();
      }
   }

   /** Plays the start-only run of seed with the coach's jump: it gets past the cactus that ended it. */
   private static boolean passes(long seed, Coach c) {
      Runner r = new Runner(seed);
      r.press();
      r.release();
      Runner first = new Runner(seed);
      first.press();
      first.release();
      stepToCrash(first);
      double clear = first.distance() + first.crashedInto().x + first.crashedInto().w - Runner.DINO_X;
      while (r.state() == Runner.State.RUNNING && r.distance() < clear) {
         if (r.steps() == c.step) {
            r.press();
         } else if (r.steps() == c.step + c.hold) {
            r.release();
         }
         r.step();
      }
      return r.state() == Runner.State.RUNNING;
   }

   /** Plays crashed's keys up to the coach's duck, then ducks: it gets past the bird. */
   private static boolean passes(long seed, Runner crashed, Coach c) {
      double clear = crashed.distance() + crashed.crashedInto().x + crashed.crashedInto().w - Runner.DINO_X;
      List<Integer> keys = new ArrayList<>();
      for (int in : crashed.inputs()) {
         if (in / 4 < c.step) {
            keys.add(in);
         }
      }
      keys.add(c.step * 4 + Runner.RELEASE);
      keys.add(c.step * 4 + Runner.DUCK);
      Ghost g = new Ghost(crashed.course(), 0, keys.stream().mapToInt(Integer::intValue).toArray());
      g.start();
      while (g.runner().state() == Runner.State.RUNNING && g.runner().distance() < clear) {
         g.step();
      }
      return g.runner().state() == Runner.State.RUNNING;
   }

   private static int earRun(long seed, int late) {
      Runner r = new Runner(seed);
      r.press();
      r.release();
      java.util.Random lateness = new java.util.Random(seed);
      int hold = 0;
      int duck = 0;
      int wait = 0;
      int pendingHold = 0;
      while (r.state() == Runner.State.RUNNING && r.score() < 3000) {
         r.step();
         if (wait > 0 && --wait == 0) {
            r.duck(false);
            duck = 0;
            r.press();
            hold = pendingHold;
         }
         if (hold > 0 && --hold == 0) {
            r.release();
         }
         if (duck > 0 && --duck == 0) {
            r.duck(false);
         }
         for (int[] b : Ears.beats(r)) {
            if (b[1] == 0) {
               continue;
            }
            if (b[0] == Ears.DUCK) {
               r.duck(true);
               duck = b[1];
            } else {
               wait = 1 + lateness.nextInt(late + 1);
               pendingHold = b[1];
            }
         }
      }
      return r.score();
   }

   /** Obstacle-colored (blue 83) pixels the panel draws on screen ahead of the dinosaur, between the score and the ground. */
   private static int inkInField(RunnerPanel p) {
      BufferedImage img = new BufferedImage(Runner.WIDTH, RunnerPanel.HEIGHT, BufferedImage.TYPE_INT_RGB);
      Graphics2D g = img.createGraphics();
      p.paint(g);
      g.dispose();
      int n = 0;
      for (int y = 50; y < Runner.GROUND; y++) {
         for (int x = Runner.DINO_X + Runner.DUCK_W + 8; x < Runner.WIDTH; x++) {
            n += ObstacleDetector.isObstacle(img.getRGB(x, y) & 0xFFFFFF) ? 1 : 0;
         }
      }
      return n;
   }

   private static int maxOf(List<Integer> list) {
      int max = 0;
      for (int n : list) {
         max = Math.max(max, n);
      }
      return max;
   }

   private static int peak(Runner r) {
      int top = r.dinoTop();
      while (r.isJumping()) {
         r.step();
         top = Math.min(top, r.dinoTop());
      }
      return Runner.GROUND - Runner.DINO_H - top;
   }

   private static RunnerPanel panel(long seed, int[] marker) throws Exception {
      File file = File.createTempFile("dinogame", ".txt");
      file.delete();
      file.deleteOnExit();
      Records r = Records.load(file);
      if (marker != null) {
         r.markerX = marker[0];
         r.markerY = marker[1];
      }
      return new RunnerPanel(r, seed);
   }

   private static void run(RunnerPanel p) {
      for (int i = 0; i < 60 * 600 && p.runner().state() != Runner.State.CRASHED; i++) {
         p.step();
      }
      assert p.runner().state() == Runner.State.CRASHED : "the run ends";
   }

   /** Plays like a person would, roughly: jumps cacti and low birds with held or tapped keys, ducks the middle birds. */
   private static void runYou(RunnerPanel p) {
      Runner r = p.runner();
      int held = 0;
      for (int i = 0; i < 60 * 600 && r.state() == Runner.State.RUNNING; i++) {
         Runner.Obstacle o = r.at(Runner.DINO_X);
         double ahead = o == null ? 999 : o.x - Runner.DINO_X - Runner.DINO_W;
         boolean duck = o != null && o.kind == Runner.Kind.BIRD && o.lift == Runner.BIRD_HEIGHTS[1] && ahead < 60;
         r.duck(duck);
         if (!duck && !r.isJumping() && o != null && o.lift < Runner.BIRD_HEIGHTS[1] && ahead < r.speed() * 5 && ahead > 0) {
            r.press();
            held = o.kind == Runner.Kind.LARGE_CACTUS ? 14 : 3;
         } else if (held > 0 && --held == 0) {
            r.release();
         }
         p.step();
      }
   }

   private static void key(RunnerPanel p, int code, boolean down) {
      java.awt.event.KeyEvent e = new java.awt.event.KeyEvent(p, down ? java.awt.event.KeyEvent.KEY_PRESSED : java.awt.event.KeyEvent.KEY_RELEASED,
         0, 0, code, java.awt.event.KeyEvent.CHAR_UNDEFINED);
      for (java.awt.event.KeyListener l : p.getKeyListeners()) {
         if (down) {
            l.keyPressed(e);
         } else {
            l.keyReleased(e);
         }
      }
   }

   private static int botRun(long seed, int[] marker) throws Exception {
      RunnerPanel p = panel(seed, marker);
      p.setBot(true);
      run(p);
      return p.runner().score();
   }

   private static int p2BotBest(long seed) throws Exception {
      File file = File.createTempFile("dinogame", ".txt");
      file.delete();
      RunnerPanel p = new RunnerPanel(Records.load(file), seed);
      p.setBot(true);
      run(p);
      int best = Records.load(file).botBest;
      file.delete();
      return best;
   }
}
