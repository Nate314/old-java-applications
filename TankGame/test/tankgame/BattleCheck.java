package tankgame;

import java.awt.Color;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.Random;

/** Assert-based self-check of the tank rules and the computer. Run with {@code java -ea}. */
public final class BattleCheck
{
    private static final int W = 484;
    private static final int H = 461;

    /** Controls a test sets by hand. */
    static final class Script implements Controls
    {
        boolean forward, back, left, right, fire;

        public boolean forward() { return forward; }
        public boolean back() { return back; }
        public boolean left() { return left; }
        public boolean right() { return right; }
        public boolean fire() { boolean f = fire; fire = false; return f; }
    }

    public static void main(String[] args) throws Exception
    {
        boolean assertions = false;
        assert assertions = true;
        if (!assertions) throw new IllegalStateException("run with java -ea");
        hitBox();
        shellsHitTheOtherTankOnly();
        shellsBounceOnce();
        shellsShootEachOtherDown();
        tanksAreSolid();
        reloadLimitsFire();
        wallsStopShellsAndTanks();
        wallsCrumble();
        arenasFitTheField();
        eachLayoutHasItsOwnGround();
        eachGroundHasItsWallsKicksAndAir();
        matchRulesAndRecord();
        computerDestroysASittingTarget();
        computerShootsRoundTheBunker();
        computerAgainstComputerFinishes();
        watchPlaysOnItsOwn();
        powersFromCrates();
        cratesFallAndAreTaken();
        suppliesSetting();
        soundSetting();
        computerAgainstComputerWithSupplies();
        pointerDrivesAndFires();
        titleButtons();
        buildYourOwnBattlefield();
        computerFightsOnABuiltBattlefield();
        narrowWindowSetsABlockingFieldAside();
        sightShowsWhereTheShellGoes();
        pauseHoldsTheMatch();
        losersPick();
        uprightField();
        barrageClosesIn();
        System.out.println("BattleCheck: all checks passed");
    }

    /** Watch (C): from the title the computer starts matches against itself, they are not recorded, and C hands red back. */
    private static void watchPlaysOnItsOwn() throws Exception
    {
        File file = File.createTempFile("tankgame-watch", ".txt");
        file.delete();
        Script redKeys = new Script();
        Tank red = new Tank("Red", Color.RED, redKeys, 100, 250, 90);
        Tank green = new Tank("Green", Color.GREEN, new Script(), 380, 250, 270);
        // Two seeds: two computers on one seed mirror each other move for move, so every shot meets the other's head on
        // in the air and is shot down, and the round never ends (the game gives each computer its own Random).
        Battle battle = new Battle(red, green, new ComputerControls(new Random(1)), Record.load(file));
        battle.setRandom(new Random(2));
        battle.toggleWatch();
        assert battle.watching() && red.controls() instanceof ComputerControls;
        int ticks = 0;
        while (battle.phase() == Battle.Phase.TITLE && ticks++ < Battle.WATCH_START_TICKS + 5) battle.tick(W, H);
        assert battle.phase() == Battle.Phase.ROUND_START && battle.vsComputer() : "watch did not start a match";
        ticks = 0;
        while (battle.phase() != Battle.Phase.MATCH_OVER && ticks++ < 60 * 60 * 20) battle.tick(W, H);
        assert battle.phase() == Battle.Phase.MATCH_OVER : "computer against computer did not finish a match";
        assert Record.load(file).wins() + Record.load(file).losses() == 0 : "a watched match was recorded";
        ticks = 0;
        while (battle.phase() == Battle.Phase.MATCH_OVER && ticks++ < Battle.WATCH_START_TICKS + 5) battle.tick(W, H);
        assert battle.phase() == Battle.Phase.ROUND_START : "watch did not start the next match";
        battle.toggleWatch();
        assert !battle.watching() && red.controls() == redKeys;
        file.delete();
    }

    private static Tank tank(Controls c, int x, int y, int rotation)
    {
        return new Tank("T", Color.RED, c, x, y, rotation);
    }

    private static void hitBox()
    {
        Tank t = tank(new Script(), 200, 200, 0);
        assert t.contains(200, 200) && t.contains(249, 249) && !t.contains(252, 200);
        Tank turned = tank(new Script(), 200, 200, 45);
        // A 45 degree turn puts a corner 70 px out along the axis and pulls the old corner in.
        assert turned.contains(268, 200) && !turned.contains(248, 248);
    }

    private static void shellsHitTheOtherTankOnly()
    {
        Tank a = tank(new Script(), 100, 200, 90);
        Tank b = tank(new Script(), 300, 200, 270);
        Shell own = new Shell(a, 100, 200, 1, 0);
        assert !own.hits(a) && !new Shell(a, 300, 200, 1, 0).hits(a);
        assert new Shell(a, 300, 200, 1, 0).hits(b);
        List<Shell> shells = new ArrayList<>();
        a.fireTank(shells);
        Shell s = shells.get(0);
        assert Math.abs(s.x() - 175) < 1e-9 && Math.abs(s.y() - 200) < 1e-9 && s.dx() > 0.99;
        b.hit(s, W, H);
        assert b.health() == Tank.MAX_HEALTH - 1 && b.x() > 300;
        b.hit(s, W, H);
        b.hit(s, W, H);
        assert !b.isAlive() && !s.hits(b) && b.health() == 0;
    }

    private static void shellsBounceOnce()
    {
        Tank a = tank(new Script(), 100, 200, 90);
        Shell s = new Shell(a, 470, 200, 1, 0);
        assert s.move(W, H);                     // 480: still inside
        assert s.move(W, H) && s.dx() < 0;       // 490 bounces back to 478
        assert Math.abs(s.x() - 478) < 1e-9;
        int ticks = 0;
        while (s.move(W, H)) ticks++;
        assert ticks > 40 && s.x() < 0;          // flew out the far side after one bounce
    }

    /** Shells of the two tanks that meet in the air burst each other; a near miss or a tank's own volley does not. */
    private static void shellsShootEachOtherDown()
    {
        Tank a = tank(new Script(), 100, 200, 90);
        Tank b = tank(new Script(), 380, 200, 270);
        // Head on, 15 px apart: they pass through each other within one move, which still counts.
        Shell x = new Shell(a, 200, 200, 1, 0);
        Shell y = new Shell(b, 215, 200, -1, 0);
        x.move(W, H);
        y.move(W, H);
        assert Shell.meet(x, y) && Shell.meet(y, x);
        Shell side = new Shell(b, 215, 215, -1, 0);
        Shell own = new Shell(a, 215, 200, -1, 0);
        Shell fresh = new Shell(a, 200, 200, 1, 0);
        fresh.move(W, H);
        side.move(W, H);
        own.move(W, H);
        assert !Shell.meet(fresh, side) && !Shell.meet(fresh, own);

        // In a match: both tanks fire at each other on the same tick, the shells meet halfway and nobody is hit.
        Script redKeys = new Script();
        Script greenKeys = new Script();
        Tank red = new Tank("Red", Color.RED, redKeys, 100, 250, 90);
        Tank green = new Tank("Green", Color.GREEN, greenKeys, 380, 250, 270);
        Battle battle = new Battle(red, green, new ComputerControls(new Random(1)), null);
        battle.setLayouts(Arena.OPEN);
        Sounds sounds = Sounds.silent();
        battle.setSounds(sounds);
        greenKeys.fire = true;
        battle.tick(W, H);
        for (int i = 0; i < Battle.ROUND_START_TICKS; i++) battle.tick(W, H);
        assert battle.phase() == Battle.Phase.FIGHT;
        redKeys.fire = greenKeys.fire = true;
        battle.tick(W, H);
        assert battle.shells().size() == 2 && battle.clash() == null;
        for (int i = 0; i < 30 && !battle.shells().isEmpty(); i++) battle.tick(W, H);
        assert battle.shells().isEmpty() && battle.clash() != null && Math.abs(battle.clash()[0] - 240) < 12
                        && Math.abs(battle.clash()[1] - 250) < 1 : "the shells did not meet halfway";
        assert red.health() == Tank.MAX_HEALTH && green.health() == Tank.MAX_HEALTH;
        assert sounds.heard().contains("clash") && !sounds.heard().contains("hit") : sounds.heard();
        assert battle.clashTicks() < 30;
    }

    private static void tanksAreSolid()
    {
        Script drive = new Script();
        Tank a = tank(drive, 100, 200, 90);
        Tank b = tank(new Script(), 260, 200, 270);
        drive.forward = true;
        List<Shell> shells = new ArrayList<>();
        for (int i = 0; i < 100; i++) a.update(W, H, shells, b);
        assert a.distanceTo(b) >= 2 * Tank.SIZE - Tank.SPEED && a.x() < 165 : a.x();
        drive.forward = false;
        drive.back = true;
        a.update(W, H, shells, b);
        assert a.x() < 156;                      // backing away is allowed
    }

    private static void reloadLimitsFire()
    {
        Script s = new Script();
        Tank a = tank(s, 100, 200, 90);
        Tank b = tank(new Script(), 400, 200, 270);
        List<Shell> shells = new ArrayList<>();
        for (int i = 0; i < Tank.RELOAD_TICKS * 2; i++)
        {
            s.fire = true;
            a.update(W, H, shells, b);
        }
        assert shells.size() == 2 : shells.size();
    }

    private static void wallsStopShellsAndTanks()
    {
        Tank a = tank(new Script(), 100, 200, 90);
        Arena bunker = Arena.build(Arena.LAYOUTS.get(1), W, H, a);
        Arena.Wall wall = bunker.walls().get(0);
        assert bunker.name().equals("The Bunker") && Math.abs(wall.left - 229) < 1e-9 && Math.abs(wall.right - 255) < 1e-9;
        // A shell flying right bounces off the wall's left side, then bursts on the next wall it meets.
        Shell s = new Shell(a, 200, 200, 1, 0);
        assert s.move(W, H, bunker) && s.move(W, H, bunker) && s.move(W, H, bunker) && s.bounced() && s.dx() < 0;
        assert s.x() <= wall.left - Shell.RADIUS + 1e-6 : s.x();
        Shell twice = new Shell(a, 470, 200, 1, 0);   // off the edge, then into the wall
        int ticks = 0;
        while (twice.move(W, H, bunker) && ticks++ < 100) { }
        assert twice.burst() && twice.x() >= wall.right && ticks < 100 : twice.x();
        assert !bunker.clear(150, 230, 350, 230) && bunker.clear(150, 125, 350, 125);
        // A tank cannot drive into the wall, but slides along it.
        Script drive = new Script();
        Tank t = tank(drive, 150, 200, 135);
        Tank far = tank(new Script(), 420, 420, 0);
        List<Shell> shells = new ArrayList<>();
        drive.forward = true;
        for (int i = 0; i < 40; i++) t.update(W, H, shells, far, bunker);
        assert t.x() + Tank.SIZE <= wall.left && t.y() > 260 : t.x() + "," + t.y();
        // A barrel poking through the wall fires into it (and the shell bounces back), not past it.
        Script gun = new Script();
        Tank close = tank(gun, (int) wall.left - Tank.SIZE - 1, 230, 90);
        gun.fire = true;
        close.update(W, H, shells, far, bunker);
        Shell point = shells.get(0);
        assert shells.size() == 1 && point.move(W, H, bunker) && point.bounced() && point.x() < wall.left;
    }

    /**
     * A wall takes {@link Arena#STRENGTH} shells and crumbles on the last, with its sound and rubble, opening the way;
     * the next round's battlefield has it back.
     */
    private static void wallsCrumble()
    {
        Script redKeys = new Script();
        Script greenKeys = new Script();
        Tank red = new Tank("Red", Color.RED, redKeys, 100, 250, 90);
        Tank green = new Tank("Green", Color.GREEN, greenKeys, 380, 250, 270);
        Battle battle = new Battle(red, green, new ComputerControls(new Random(1)), null);
        Sounds sounds = Sounds.silent();
        battle.setSounds(sounds);
        battle.tick(W, H);
        greenKeys.fire = true;
        battle.tick(W, H);
        for (int i = 0; i < Battle.ROUND_START_TICKS; i++) battle.tick(W, H);
        assert battle.phase() == Battle.Phase.FIGHT && battle.arena().name().equals("Stepping Stones");
        Arena.Wall middle = battle.arena().walls().get(1);
        assert middle.top < 250 && middle.bottom > 250 && middle.left < 250 && middle.right > 250;
        // Shells down onto the middle stone: each one dents it, the fifth brings it down.
        boolean fell = false;
        for (int shot = 1; shot <= Arena.STRENGTH; shot++)
        {
            battle.shells().add(new Shell(red, 200, 160, 0.6, 0.8)); // bounces off up and away, clear of the top stone
            for (int i = 0; i < 60 && !battle.shells().isEmpty(); i++)
            {
                battle.tick(W, H);
                fell |= battle.fallen().contains(middle);
            }
            assert battle.shells().isEmpty() : "shell " + shot + " still flying";
            boolean standing = battle.arena().walls().contains(middle);
            assert standing == shot < Arena.STRENGTH : "after " + shot + " shells the wall is " + (standing ? "up" : "down");
            if (standing) assert middle.dents().size() == shot : middle.dents().size() + " dents after " + shot;
        }
        assert fell && sounds.heard().contains("crumble") : sounds.heard();
        assert battle.arena().walls().size() == 2 && battle.arena().clear(250, 160, 250, 340);
        assert red.health() == 3 && green.health() == 3 : "a crumbling wall hurt a tank";
        // A new round puts the wall back up.
        Arena next = Arena.build(Arena.LAYOUTS.get(0), W, H, red, green);
        assert next.walls().size() == 3 && next.walls().get(1).dents().isEmpty();
    }

    /** The four layouts are fought on four different grounds; the open field and your own battlefield on the meadow. */
    private static void eachLayoutHasItsOwnGround()
    {
        java.util.Set<Terrain> seen = java.util.EnumSet.noneOf(Terrain.class);
        for (Arena.Layout layout : Arena.LAYOUTS) seen.add(Terrain.of(Arena.build(layout, W, H)));
        assert seen.size() == Arena.LAYOUTS.size() : "grounds " + seen;
        assert Terrain.of(Arena.EMPTY) == Terrain.MEADOW;
        assert Terrain.of(Arena.build(Arena.custom(new boolean[Arena.GRID][Arena.GRID]), W, H)) == Terrain.MEADOW;
    }

    /**
     * Each ground paints its walls in its own material inside the wall (only a shadow and, in the desert, drifted sand
     * reach past it), every ground but the meadow throws something up from each track, and each has air that moves.
     */
    private static void eachGroundHasItsWallsKicksAndAir()
    {
        Arena.Wall wall = new Arena.Wall(100, 100, 220, 124);
        Set<Integer> middles = new HashSet<>();
        for (Terrain terrain : Terrain.values())
        {
            BufferedImage image = new BufferedImage(320, 240, BufferedImage.TYPE_INT_ARGB);
            java.awt.Graphics2D g = image.createGraphics();
            terrain.wall(g, wall);
            g.dispose();
            middles.add(image.getRGB(130, 108));
            for (int y = 0; y < image.getHeight(); y++)
                for (int x = 0; x < image.getWidth(); x++)
                    assert image.getRGB(x, y) == 0 || x >= 95 && x < 235 && y >= 95 && y < 140
                                    : terrain + " painted a wall at " + x + "," + y;

            List<Spark> kicks = new ArrayList<>();
            for (int i = 0; i < 30; i++) terrain.kick(kicks, 50, 50, -2.5, 0, new Random(i));
            assert terrain == Terrain.MEADOW ? !kicks.isEmpty() && kicks.size() < 30 : kicks.size() >= 30 : terrain + " kicked " + kicks.size();
            for (int i = 0; i < 80; i++) kicks.removeIf(k -> !k.move());
            assert kicks.isEmpty() : terrain + "'s kicks never settled";

            Weather weather = new Weather(terrain, W, H);
            BufferedImage before = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
            BufferedImage after = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
            g = before.createGraphics();
            weather.paint(g);
            g.dispose();
            // Long enough for every bit to cross the field and come back in from its edge.
            for (int i = 0; i < 60 * 60; i++) weather.tick(W, H);
            g = after.createGraphics();
            weather.paint(g);
            g.dispose();
            int lit = 0;
            int changed = 0;
            for (int y = 0; y < H; y++)
                for (int x = 0; x < W; x++)
                {
                    if (after.getRGB(x, y) != 0) lit++;
                    if (after.getRGB(x, y) != before.getRGB(x, y)) changed++;
                }
            assert lit > 20 && changed > 20 : terrain + "'s air: " + lit + " lit, " + changed + " changed";
        }
        assert middles.size() == Terrain.values().length : "two grounds share a wall material";
    }

    private static void arenasFitTheField()
    {
        for (int width : new int[] { W, 344 })
        {
            Tank red = tank(new Script(), 100, 250, 90);
            Tank green = tank(new Script(), width - 120, 250, 270);
            for (Arena.Layout layout : Arena.LAYOUTS)
            {
                Arena arena = Arena.build(layout, width, H, red, green);
                assert !arena.walls().isEmpty() : layout.name() + " lost every wall at width " + width;
                assert !arena.blocks(red.x(), red.y(), Tank.SIZE) && !arena.blocks(green.x(), green.y(), Tank.SIZE);
            }
        }
    }

    /**
     * After the round's banner the round's last ticks play back: green whole at the start and a wreck at the end, the
     * winning shell's path running from red's barrel to green, the last part slowed down. A fire press during the blast
     * skips nothing; one during the replay skips it (round 2), or it plays to the end (round 1). Called right after red
     * destroyed green in a two-player match.
     */
    private static void replayOfTheWinningShot(Battle battle, Script redKeys, Script greenKeys, Tank red, boolean skip)
    {
        assert battle.replayNow() == null : "the replay waits for the blast and the banner";
        redKeys.fire = true;                     // mashed at the end of the round: dropped
        for (int i = 0; i < Battle.ROUND_OVER_TICKS; i++) battle.tick(W, H);
        Battle.Frame first = battle.replayNow();
        assert battle.phase() == Battle.Phase.ROUND_OVER && first != null : "no replay after the banner";
        assert first.green.health() == Tank.MAX_HEALTH && first.red.x() == red.x() : "the replay starts before the hits";
        assert !battle.replaySlow();
        int ticks = 0;
        while (!battle.replaySlow() && ticks++ < 1000) battle.tick(W, H);
        int fast = ticks;
        // Played to the last frame, the wreck: the winning shell's path runs from red's barrel to green.
        while (battle.replayNow().green.isAlive() && ticks++ < 1000) battle.tick(W, H);
        assert ticks - fast >= (Battle.REPLAY_SLOW - 1) * 3 : "the end is slowed down: " + (ticks - fast);
        List<double[]> path = battle.fatalPath();
        assert path.size() > 5 && path.get(0)[0] < 200 : "the winning shot's path starts by red";
        for (int i = 1; i < path.size(); i++) assert path.get(i)[0] > path.get(i - 1)[0] : "the path runs toward green";
        assert battle.green().contains(path.get(path.size() - 1)[0], path.get(path.size() - 1)[1]) : "the path ends on green";
        if (skip)
        {
            greenKeys.fire = true;               // a fresh press during the replay skips it
            battle.tick(W, H);
            assert battle.phase() == Battle.Phase.ROUND_START : "fire did not skip the replay";
            return;
        }
        ticks = 0;
        while (battle.replayNow() != null && ticks++ < 1000) battle.tick(W, H);
        assert ticks >= Battle.REPLAY_HOLD : "the wreck is held: " + ticks;
        assert battle.phase() == Battle.Phase.ROUND_START : "the replay ran into the next round";
    }

    private static void matchRulesAndRecord() throws Exception
    {
        File file = File.createTempFile("tankgame-record", ".txt");
        file.delete();
        Script redKeys = new Script();
        Script greenKeys = new Script();
        Tank red = new Tank("Red", Color.RED, redKeys, 100, 250, 90);
        Tank green = new Tank("Green", Color.GREEN, greenKeys, 380, 250, 270);
        Battle battle = new Battle(red, green, new ComputerControls(new Random(1)), Record.load(file));
        battle.setLayouts(Arena.OPEN);           // the rules on an open field; walls are checked on their own
        Sounds sounds = Sounds.silent();
        battle.setSounds(sounds);
        battle.tick(W, H);
        assert battle.phase() == Battle.Phase.TITLE;
        greenKeys.fire = true;                   // green's fire picks two players
        battle.tick(W, H);
        assert battle.phase() == Battle.Phase.ROUND_START && !battle.vsComputer() && green.controls() == greenKeys;
        greenKeys.fire = true;                   // dropped while the round starts
        for (int i = 0; i < Battle.ROUND_START_TICKS; i++) battle.tick(W, H);
        assert battle.phase() == Battle.Phase.FIGHT && battle.shells().isEmpty();
        // Red faces green across the field: three shots end the round.
        for (int round = 1; round <= Battle.ROUNDS_TO_WIN; round++)
        {
            while (battle.phase() != Battle.Phase.ROUND_OVER)
            {
                redKeys.fire = true;
                battle.tick(W, H);
            }
            assert battle.winner() == red && battle.redWins() == round && green.health() == 0;
            if (round == 1)
            {
                // FIGHT!'s horn, then the cannon, two hits and the boom of the third; nothing else on an open field.
                List<String> heard = new ArrayList<>(sounds.heard());
                assert heard.get(0).equals("fight") && heard.contains("fire") : heard;
                heard.removeIf(name -> name.equals("fire"));
                assert heard.equals(java.util.Arrays.asList("fight", "hit", "hit", "destroyed")) : heard;
            }
            // The destroying hit is one blast (the panel plays it in slow motion) and shakes the field hard.
            assert battle.blasts() == round && battle.shake() >= 10 : battle.blasts() + " " + battle.shake();
            if (round < Battle.ROUNDS_TO_WIN) replayOfTheWinningShot(battle, redKeys, greenKeys, red, round == 2);
            while (battle.phase() == Battle.Phase.ROUND_OVER) battle.tick(W, H);
            assert battle.shake() == 0 : "the shake dies down";
            if (round < Battle.ROUNDS_TO_WIN)
            {
                assert battle.phase() == Battle.Phase.ROUND_START && battle.round() == round + 1;
                assert green.health() == Tank.MAX_HEALTH && red.x() == 100;
                for (int i = 0; i < Battle.ROUND_START_TICKS; i++) battle.tick(W, H);
            }
        }
        assert battle.phase() == Battle.Phase.MATCH_OVER && battle.winner() == red;
        assert Record.load(file).wins() + Record.load(file).losses() == 0;   // two-player matches are not recorded
        assert last(sounds).equals("won") : "a two-player match ends on the fanfare";
        redKeys.fire = true;                     // too early: the match-over screen holds for a moment
        battle.tick(W, H);
        assert battle.phase() == Battle.Phase.MATCH_OVER;
        for (int i = 0; i < Battle.MATCH_OVER_TICKS; i++) battle.tick(W, H);
        battle.setLayouts(Arena.LAYOUTS);        // the computer has to find red behind the walls
        redKeys.fire = true;                     // red's fire picks the computer
        battle.tick(W, H);
        assert battle.vsComputer() && green.controls() instanceof ComputerControls && green.name().equals("Computer");
        assert battle.redWins() == 0 && battle.round() == 1;
        int ticks = 0;
        while (battle.phase() != Battle.Phase.MATCH_OVER && ticks++ < 60 * 60 * 10) battle.tick(W, H);
        assert battle.phase() == Battle.Phase.MATCH_OVER : "the computer finished a match against a red tank that sits still";
        assert battle.winner() == green;
        assert last(sounds).equals("lost") : "losing to the computer ends on the falling line";
        Record saved = Record.load(file);
        assert saved.wins() == 0 && saved.losses() == 1 && saved.toString().equals("0 wins, 1 loss") : saved;
        file.delete();
    }

    private static void computerDestroysASittingTarget()
    {
        ComputerControls ai = new ComputerControls(new Random(2));
        Tank self = tank(ai, 380, 350, 0);
        Tank target = tank(new Script(), 100, 100, 180);
        List<Shell> shells = new ArrayList<>();
        int ticks = 0;
        while (target.isAlive() && ticks++ < 60 * 20)
        {
            ai.plan(self, target, shells, W, H);
            self.update(W, H, shells, target);
            target.update(W, H, shells, self);
            shells.removeIf(s -> {
                if (!s.move(W, H)) return true;
                if (!s.hits(target)) return false;
                target.hit(s, W, H);
                return true;
            });
        }
        assert !target.isAlive() : "the computer did not destroy a still target in 20 s";
        System.out.println("  computer destroyed a still target in " + ticks + " ticks");
    }

    /** Red sits behind the bunker: the computer has no straight shot, so it banks one off the edge from where it stands. */
    private static void computerShootsRoundTheBunker()
    {
        ComputerControls ai = new ComputerControls(new Random(4));
        Tank self = tank(ai, 380, 230, 270);
        Tank target = tank(new Script(), 100, 230, 90);
        Arena bunker = Arena.build(Arena.LAYOUTS.get(1), W, H, self, target);
        assert !bunker.clear(self.x(), self.y(), target.x(), target.y());
        List<Shell> shells = new ArrayList<>();
        int ticks = 0;
        while (target.isAlive() && ticks++ < 60 * 30)
        {
            ai.plan(self, target, shells, W, H, bunker);
            self.update(W, H, shells, target, bunker);
            target.update(W, H, shells, self, bunker);
            shells.removeIf(s -> {
                if (!s.move(W, H, bunker)) return true;
                if (!s.hits(target)) return false;
                target.hit(s, W, H, bunker);
                return true;
            });
            assert !bunker.blocks(self.x(), self.y(), Tank.SIZE);
            assert Math.hypot(self.x() - 380, self.y() - 230) < 1 : "the computer drove off instead of banking a shot";
        }
        assert !target.isAlive() : "the computer did not get round the bunker in 30 s";
        System.out.println("  computer banked round the bunker in " + ticks + " ticks");
    }

    private static void computerAgainstComputerFinishes()
    {
        Random random = new Random(3);
        int redWins = 0;
        int greenWins = 0;
        for (int match = 0; match < 20; match++)
        {
            ComputerControls left = new ComputerControls(random);
            ComputerControls right = new ComputerControls(random);
            Tank red = new Tank("Red", Color.RED, left, 100, 250, 90);
            Tank green = new Tank("Green", Color.GREEN, new Script(), 380, 250, 270);
            Battle battle = new Battle(red, green, right, null);
            battle.startMatch(true);
            int ticks = 0;
            while (battle.phase() != Battle.Phase.MATCH_OVER && ticks++ < 60 * 60 * 10)
            {
                left.plan(red, green, battle.shells(), W, H, battle.arena());
                battle.tick(W, H);
            }
            assert battle.phase() == Battle.Phase.MATCH_OVER : "a computer-vs-computer match did not end in 10 minutes";
            if (battle.winner() == red) redWins++;
            else greenWins++;
            System.out.println("  match " + (match + 1) + ": " + battle.redWins() + "-" + battle.greenWins() + " in " + ticks / 60 + " s");
        }
        // Twenty matches, not six: six were too few (this seed gives green the first six), and fewer than 4 of 20 is about 1 in 400
        // for evenly matched sides (either one), while a side that never or seldom wins still fails.
        assert redWins >= 4 && greenWins >= 4 : "one side seldom won: " + redWins + "-" + greenWins;
    }

    /** Each crate's power: repair, shield, triple shot, ricochet and turbo; and a crate is taken or shot only once landed. */
    private static void powersFromCrates()
    {
        Script s = new Script();
        Tank a = tank(s, 100, 200, 90);
        Tank b = tank(new Script(), 400, 200, 270);
        Shell shot = new Shell(b, 100, 200, -1, 0);
        a.hit(shot, W, H);
        a.give(Supply.Power.REPAIR);
        assert a.health() == Tank.MAX_HEALTH;
        a.give(Supply.Power.REPAIR);
        assert a.health() == Tank.MAX_HEALTH : "repair went over full health";

        a.give(Supply.Power.SHIELD);
        assert a.shielded() && !a.hit(shot, W, H) && a.health() == Tank.MAX_HEALTH && !a.shielded();
        assert a.hit(shot, W, H) && a.health() == Tank.MAX_HEALTH - 1 : "the shield stopped more than one hit";

        List<Shell> shells = new ArrayList<>();
        a.give(Supply.Power.TRIPLE);
        for (int i = 0; i < Tank.TRIPLE_SHOTS; i++) a.fireTank(shells);
        assert shells.size() == 3 * Tank.TRIPLE_SHOTS && a.tripleShots() == 0 : shells.size();
        // Facing right (90): the middle shell flies straight, the others fan up and down.
        assert Math.abs(shells.get(0).dy()) < 1e-9 && shells.get(1).dy() < 0 && shells.get(2).dy() > 0 : "no fan";
        a.fireTank(shells);
        assert shells.size() == 3 * Tank.TRIPLE_SHOTS + 1 : "triple shot did not run out";
        // A volley hits a tank once at most; the next volley can hit again.
        Tank target = tank(new Script(), 400, 200, 0);
        assert target.hit(shells.get(0), W, H) && !target.hit(shells.get(1), W, H) && !target.hit(shells.get(2), W, H);
        assert target.hit(shells.get(3), W, H) && target.health() == Tank.MAX_HEALTH - 2 : target.health();

        a.reset();
        assert a.tripleShots() == 0 && !a.shielded() && a.ricochetTicks() == 0 && a.turboTicks() == 0;
        a.give(Supply.Power.RICOCHET);
        shells.clear();
        a.fireTank(shells);
        Shell r = shells.get(0);
        int bounces = 0;
        while (r.move(W, H)) if (r.bounced()) bounces++;
        assert r.ricochet() && bounces == Shell.RICOCHET_BOUNCES : bounces;

        a.give(Supply.Power.TURBO);
        s.forward = true;
        double x = a.x();
        a.update(W, H, shells, b);
        assert Math.abs(a.x() - x - Tank.TURBO_SPEED) < 1e-9 : a.x() - x;
        s.forward = false;
        for (int i = 0; i < Tank.TURBO_TICKS; i++) a.update(W, H, shells, b);
        s.forward = true;
        x = a.x();
        a.update(W, H, shells, b);
        assert Math.abs(a.x() - x - Tank.SPEED) < 1e-9 && a.turboTicks() == 0 : "turbo did not wear off";

        Supply crate = new Supply(Supply.Power.SHIELD, 300, 300);
        Tank over = tank(new Script(), 300, 300, 0);
        Shell atCrate = new Shell(b, 300, 300, 1, 0);
        assert !crate.takenBy(over) && !crate.hitBy(atCrate) : "a falling crate was taken";
        for (int i = 0; i < Supply.FALL_TICKS; i++) crate.tick();
        assert crate.landed() && crate.takenBy(over) && crate.hitBy(atCrate);
        assert !crate.takenBy(tank(new Script(), 300, 420, 0)) && !crate.hitBy(new Shell(b, 340, 300, 1, 0));
    }

    /** With supply drops on, crates fall a few seconds into a round, clear of walls and tanks, and the computer takes them. */
    private static void cratesFallAndAreTaken() throws Exception
    {
        File file = File.createTempFile("tankgame-crates", ".txt");
        file.delete();
        Tank red = new Tank("Red", Color.RED, new Script(), 100, 250, 90);
        Tank green = new Tank("Green", Color.GREEN, new Script(), 380, 250, 270);
        Battle battle = new Battle(red, green, new ComputerControls(new Random(5)), Record.load(file));
        battle.setRandom(new Random(5));
        battle.setSupplies(true);
        battle.startMatch(false);
        while (battle.phase() != Battle.Phase.FIGHT) battle.tick(W, H);
        for (int i = 1; i < Battle.FIRST_DROP_TICKS; i++)
        {
            battle.tick(W, H);
            assert battle.supply() == null : "a crate came early";
        }
        int ticks = 0;
        while (battle.supply() == null && ticks++ < 20) battle.tick(W, H);
        Supply crate = battle.supply();
        assert crate != null && !crate.landed() : "no crate fell";
        assert !battle.arena().blocks(crate.x(), crate.y(), Supply.HALF) && crate.y() >= 80;
        assert Math.hypot(crate.x() - red.x(), crate.y() - red.y()) > Tank.SIZE + 50;
        assert Math.hypot(crate.x() - green.x(), crate.y() - green.y()) > Tank.SIZE + 50;
        for (int i = 0; i < Supply.FALL_TICKS; i++) battle.tick(W, H);
        assert battle.supply() == crate && crate.landed() : "nobody moved, but the crate went";

        battle.setSupplies(false);
        assert battle.supply() == null : "turning supplies off left the crate";
        for (int i = 0; i < Battle.DROP_GAP_TICKS * 3; i++)
        {
            battle.tick(W, H);
            assert battle.supply() == null : "a crate fell with supplies off";
        }

        // Watch: both computers drive; between them they should take crates of several kinds.
        battle.setSupplies(true);
        battle.toggleWatch();
        battle.startMatch(true);
        ticks = 0;
        Set<Supply.Power> taken = new HashSet<>();
        while (taken.size() < 3 && ticks++ < 60 * 60 * 10)
        {
            battle.tick(W, H);
            if (battle.noticePower() != null && battle.noticeTicks() == 0) taken.add(battle.noticePower());
        }
        assert taken.size() >= 3 : "the computers took only " + taken;
        System.out.println("  computers took " + taken + " in " + ticks / 60 + " s");
        file.delete();
    }

    /** X: supply drops are on by default, and turning them off is saved beside the record without losing it. */
    private static String last(Sounds sounds)
    {
        return sounds.heard().get(sounds.heard().size() - 1);
    }

    /** V: the sound is on by default, off is saved beside the record, and while off nothing is played. */
    private static void soundSetting() throws Exception
    {
        File file = File.createTempFile("tankgame-sound", ".txt");
        file.delete();
        assert Record.load(file).sound() : "the sound should start on";
        Record record = Record.load(file);
        record.add(true);
        Script redKeys = new Script();
        Battle battle = new Battle(tank(redKeys, 100, 250, 90), tank(new Script(), 380, 250, 270),
                        new ComputerControls(new Random(1)), record);
        Sounds sounds = Sounds.silent();
        battle.setSounds(sounds);
        battle.toggleSound();
        assert !battle.sound() && !Record.load(file).sound() && Record.load(file).wins() == 1 : "sound=off not saved";
        String text = new String(java.nio.file.Files.readAllBytes(file.toPath()), "UTF-8");
        assert text.startsWith("1,0\n") && text.contains("sound=off") : text;
        redKeys.fire = true;
        for (int i = 0; i < Battle.ROUND_START_TICKS + 60; i++)
        {
            redKeys.fire = true;
            battle.tick(W, H);
        }
        assert battle.phase() == Battle.Phase.FIGHT && sounds.heard().isEmpty() : sounds.heard();
        battle.toggleSound();
        assert battle.sound() && Record.load(file).sound() && Record.load(file).wins() == 1;
        file.delete();
    }

    private static void suppliesSetting() throws Exception
    {
        File file = File.createTempFile("tankgame-supplies", ".txt");
        file.delete();
        assert Record.load(file).supplies() : "supply drops should start on";
        Record record = Record.load(file);
        record.add(true);
        record.add(false);
        Battle battle = new Battle(tank(new Script(), 100, 250, 90), tank(new Script(), 380, 250, 270),
                        new ComputerControls(new Random(1)), record);
        battle.setSupplies(record.supplies());
        battle.toggleSupplies();
        assert !battle.supplies();
        Record back = Record.load(file);
        assert !back.supplies() && back.wins() == 1 && back.losses() == 1 : back;
        String text = new String(java.nio.file.Files.readAllBytes(file.toPath()), "UTF-8");
        assert text.startsWith("1,1\n") && text.contains("supplies=off") : text;
        back.add(true);
        assert !Record.load(file).supplies() && Record.load(file).wins() == 2 : "a win forgot the setting";
        battle.toggleSupplies();
        assert Record.load(file).supplies() && Record.load(file).wins() == 1;
        file.delete();
    }

    /** Computer against computer with crates still finishes matches, without one side winning every one. */
    private static void computerAgainstComputerWithSupplies()
    {
        Random random = new Random(11);
        int redWins = 0;
        int picks = 0;
        for (int match = 0; match < 6; match++)
        {
            ComputerControls left = new ComputerControls(random);
            Tank red = new Tank("Red", Color.RED, left, 100, 250, 90);
            Tank green = new Tank("Green", Color.GREEN, new Script(), 380, 250, 270);
            Battle battle = new Battle(red, green, new ComputerControls(random), null);
            battle.setRandom(random);
            battle.setSupplies(true);
            battle.startMatch(true);
            int ticks = 0;
            while (battle.phase() != Battle.Phase.MATCH_OVER && ticks++ < 60 * 60 * 10)
            {
                left.plan(red, green, battle.shells(), W, H, battle.arena(), battle.supply());
                battle.tick(W, H);
                // Between rounds the computer that lost picks a power on its own, in about a second.
                if (battle.phase() == Battle.Phase.PICK && battle.phaseTicks() == 1) picks++;
                assert battle.phase() != Battle.Phase.PICK || battle.phaseTicks() <= Battle.COMPUTER_PICK_TICKS;
            }
            assert battle.phase() == Battle.Phase.MATCH_OVER : "a match with crates did not end in 10 minutes";
            if (battle.winner() == red) redWins++;
            System.out.println("  with crates, match " + (match + 1) + ": " + battle.redWins() + "-" + battle.greenWins()
                            + " in " + ticks / 60 + " s");
        }
        assert redWins > 0 && redWins < 6 : "one side won every match with crates: " + redWins;
        assert picks >= 12 : "the loser did not pick between rounds: " + picks;
    }

    /** The mouse or a finger: holding drives to the pointer, a tap turns and fires there, a tap on the title starts. */
    private static void pointerDrivesAndFires()
    {
        PointerControls pointer = new PointerControls(new Script());
        Tank red = new Tank("Red", Color.RED, pointer, 100, 250, 90);
        pointer.drive(red);
        Tank green = new Tank("Green", Color.GREEN, new Script(), 380, 250, 270);
        List<Shell> shells = new ArrayList<>();
        // Hold at a spot up and to the right: it turns, drives there and stops, without firing.
        pointer.press(300, 100);
        for (int i = 0; i < 120; i++) red.update(W, H, shells, green);
        assert Math.hypot(red.x() - 300, red.y() - 100) <= PointerControls.ARRIVED + Tank.SPEED : red.x() + "," + red.y();
        assert shells.isEmpty();
        double x = red.x(), y = red.y();
        red.update(W, H, shells, green);
        assert red.x() == x && red.y() == y : "stops at the pointer";
        pointer.release(300, 100);
        assert shells.isEmpty() : "a long hold is not a tap";
        // A tap straight below: it turns to face down (180) without moving, and fires once.
        pointer.press(red.x(), 400);
        pointer.release(red.x(), 400);
        for (int i = 0; i < 60; i++) red.update(W, H, shells, green);
        assert red.rotation() == 180 : red.rotation();
        assert red.x() == x && red.y() == y : "a tap does not drive";
        assert shells.size() == 1 : shells.size();
        // A tap on the tank fires along the barrel at once.
        shells.clear();
        pointer.press(red.x(), red.y());
        pointer.release(red.x(), red.y());
        red.update(W, H, shells, green);
        assert shells.size() == 1 && red.rotation() == 180;
        // On the title card a tap starts a match against the computer.
        Tank red2 = new Tank("Red", Color.RED, pointer, 100, 250, 90);
        pointer.drive(red2);
        Battle battle = new Battle(red2, green, new ComputerControls(new Random(3)), null);
        battle.tick(W, H);
        assert battle.phase() == Battle.Phase.TITLE;
        pointer.tapToStart();
        battle.tick(W, H);
        assert battle.phase() == Battle.Phase.ROUND_START && battle.vsComputer();
    }

    /**
     * The title card's buttons, at full and phone width: a press on "2 players" starts a two-player match, and the
     * Crates setting (bottom left: a row of four when wide, two by two when narrow) turns crates off like X.
     */
    private static void titleButtons()
    {
        for (int width : new int[] { W, 360 })
        {
            Tank red = new Tank("Red", Color.RED, new Script(), 100, 250, 90);
            Tank green = new Tank("Green", Color.GREEN, new Script(), width - 120, 250, 270);
            Battle battle = new Battle(red, green, new ComputerControls(new Random(4)), null);
            battle.setSupplies(true);
            GamePanel panel = new GamePanel(battle);
            panel.setSize(width, H);
            battle.tick(width, H);
            panel.paint(new BufferedImage(width, H, BufferedImage.TYPE_INT_RGB).getGraphics());
            press(panel, 40, H - (width >= 440 ? 25 : 61));
            assert !battle.supplies() : "the Crates button turns crates off at " + width;
            // 2 players: the right half of the row of buttons under the title card's lines.
            press(panel, width * 3 / 4, 150);
            assert battle.phase() == Battle.Phase.ROUND_START && !battle.vsComputer() : battle.phase() + " at " + width;
        }
    }

    /**
     * Pause: not on the title; in a fight everything holds still (tanks, shells, the round's clock) while keys are held;
     * a fire key goes on into a countdown that drops presses; then the match moves again. On the panel the pause button
     * pauses and a tap anywhere goes on.
     */
    private static void pauseHoldsTheMatch()
    {
        Script redKeys = new Script();
        Script greenKeys = new Script();
        Tank red = new Tank("Red", Color.RED, redKeys, 100, 250, 90);
        Tank green = new Tank("Green", Color.GREEN, greenKeys, 380, 250, 270);
        Battle battle = new Battle(red, green, new ComputerControls(new Random(5)), null);
        battle.setLayouts(Arena.OPEN);
        battle.tick(W, H);
        battle.pause(true);
        assert !battle.paused() : "the title card paused";
        greenKeys.fire = true;
        battle.tick(W, H);
        for (int i = 0; i < Battle.ROUND_START_TICKS; i++) battle.tick(W, H);
        assert battle.phase() == Battle.Phase.FIGHT;
        redKeys.fire = true;
        battle.tick(W, H);
        assert battle.shells().size() == 1;
        double shellX = battle.shells().get(0).x();
        int clock = battle.phaseTicks();
        battle.pause(true);
        assert battle.paused() && battle.pausedAway();
        redKeys.forward = true;
        greenKeys.left = true;
        for (int i = 0; i < 200; i++) battle.tick(W, H);
        assert red.x() == 100 && green.rotation() == 270 : "a tank moved while paused";
        assert battle.shells().get(0).x() == shellX && battle.phaseTicks() == clock : "the fight went on while paused";
        greenKeys.fire = true;                   // a fire key goes on
        battle.tick(W, H);
        assert !battle.paused() && battle.resumeTicks() > 0;
        redKeys.fire = true;                     // dropped while counting down
        while (battle.held()) battle.tick(W, H);
        assert red.x() == 100 && battle.shells().size() == 1 : "the countdown let something move";
        battle.tick(W, H);
        assert red.x() > 100 && battle.shells().size() == 1 && battle.shells().get(0).x() != shellX : "the match did not go on";
        redKeys.forward = greenKeys.left = false;
        battle.togglePause();
        assert battle.paused() && !battle.pausedAway();
        battle.togglePause();
        assert !battle.paused() && battle.held();
        while (battle.held()) battle.tick(W, H);

        GamePanel panel = new GamePanel(battle);
        panel.setSize(W, H);
        press(panel, W / 2, 30);                 // the pause button between the score bars
        assert battle.paused() : "the pause button did not pause";
        press(panel, 60, H - 60);                // anywhere goes on
        assert !battle.paused() && battle.held() : "a tap did not go on";
        while (battle.held()) battle.tick(W, H);
        press(panel, W / 2, 30);
        press(panel, W / 2, 160);                // the Go on button
        assert !battle.paused() : "Go on did not go on";
    }

    /**
     * The loser's pick: with crates on, the destroyed tank's player picks one of two powers (never a repair) with its
     * turn and fire keys, the winner's fire does nothing, and the round starts with it; time running out takes the
     * chosen card, a tap on a card takes that one, the pause works, and with crates off there is no pick.
     */
    private static void losersPick()
    {
        Script redKeys = new Script();
        Script greenKeys = new Script();
        Tank red = new Tank("Red", Color.RED, redKeys, 100, 250, 90);
        Tank green = new Tank("Green", Color.GREEN, greenKeys, 380, 250, 270);
        Battle battle = new Battle(red, green, new ComputerControls(new Random(6)), null);
        battle.setLayouts(Arena.OPEN);
        battle.setRandom(new Random(6));
        battle.setSupplies(true);
        Sounds sounds = Sounds.silent();
        battle.setSounds(sounds);
        battle.startMatch(false);
        GamePanel panel = new GamePanel(battle);
        panel.setSize(W, H);
        // Round 1: red shoots green three times.
        while (battle.phase() != Battle.Phase.FIGHT) battle.tick(W, H);
        while (battle.phase() != Battle.Phase.ROUND_OVER)
        {
            redKeys.fire = true;
            battle.tick(W, H);
        }
        while (battle.phase() == Battle.Phase.ROUND_OVER) battle.tick(W, H);
        assert battle.phase() == Battle.Phase.PICK && battle.loser() == green : battle.phase();
        Supply.Power[] offer = battle.offer();
        assert offer[0] != offer[1] && offer[0] != Supply.Power.REPAIR && offer[1] != Supply.Power.REPAIR;
        redKeys.fire = true;                     // the winner has no say
        battle.tick(W, H);
        assert battle.phase() == Battle.Phase.PICK && battle.choice() == 0;
        battle.pause(false);
        assert battle.paused() : "the pick did not pause";
        battle.togglePause();
        while (battle.held()) battle.tick(W, H);
        greenKeys.right = true;
        battle.tick(W, H);
        greenKeys.right = false;
        assert battle.choice() == 1 : "the right key did not choose the right card";
        greenKeys.fire = true;
        battle.tick(W, H);
        assert battle.phase() == Battle.Phase.ROUND_START && battle.round() == 2 && last(sounds).equals("take");
        assert holds(green, offer[1]) && !holds(red, offer[1]) : "green did not start the round with " + offer[1];
        assert battle.noticePower() == offer[1] && battle.noticeTank() == green;
        // Round 2: nobody chooses, and time running out takes the left card.
        while (battle.phase() != Battle.Phase.FIGHT) battle.tick(W, H);
        while (battle.phase() != Battle.Phase.ROUND_OVER)
        {
            redKeys.fire = true;
            battle.tick(W, H);
        }
        while (battle.phase() == Battle.Phase.ROUND_OVER) battle.tick(W, H);
        offer = battle.offer();
        for (int i = 0; i < Battle.PICK_TICKS - 1; i++) battle.tick(W, H);
        assert battle.phase() == Battle.Phase.PICK : "the pick ran out early";
        battle.tick(W, H);
        assert battle.phase() == Battle.Phase.ROUND_START && holds(green, offer[0]) : "time running out took nothing";
        // Round 3 is red's third win: the match is over, nobody picks.
        while (battle.phase() != Battle.Phase.FIGHT) battle.tick(W, H);
        while (battle.phase() != Battle.Phase.ROUND_OVER)
        {
            redKeys.fire = true;
            battle.tick(W, H);
        }
        while (battle.phase() == Battle.Phase.ROUND_OVER) battle.tick(W, H);
        assert battle.phase() == Battle.Phase.MATCH_OVER;

        // A tap on the right card takes it (the box sits in the middle of the field).
        battle.startMatch(false);
        while (battle.phase() != Battle.Phase.FIGHT) battle.tick(W, H);
        while (battle.phase() != Battle.Phase.ROUND_OVER)
        {
            redKeys.fire = true;
            battle.tick(W, H);
        }
        while (battle.phase() == Battle.Phase.ROUND_OVER) battle.tick(W, H);
        offer = battle.offer();
        press(panel, W / 2 - 80, H / 2 + 20);    // between the cards' rows of text: the left card
        assert battle.phase() == Battle.Phase.ROUND_START && holds(green, offer[0]) : "a tap on the left card did not take it";

        // Crates off: no pick, the next round starts at once.
        battle.setSupplies(false);
        while (battle.phase() != Battle.Phase.FIGHT) battle.tick(W, H);
        while (battle.phase() != Battle.Phase.ROUND_OVER)
        {
            redKeys.fire = true;
            battle.tick(W, H);
        }
        while (battle.phase() == Battle.Phase.ROUND_OVER) battle.tick(W, H);
        assert battle.phase() == Battle.Phase.ROUND_START : "a pick with crates off";
    }

    /** Whether the tank holds the power (at the start of a round, before any of it is used). */
    private static boolean holds(Tank tank, Supply.Power power)
    {
        switch (power)
        {
            case SHIELD:
                return tank.shielded();
            case TRIPLE:
                return tank.tripleShots() > 0;
            case RICOCHET:
                return tank.ricochetTicks() > 0;
            case TURBO:
                return tank.turboTicks() > 0;
            default:
                return false;
        }
    }

    /**
     * A phone held upright: red starts at the bottom facing up and green at the top facing down, every layout keeps all
     * its upright walls with a way between the tanks, a short field stays the classic one, the title card's buttons sit
     * in the middle clear of both tanks, and two computers finish matches there.
     */
    private static void uprightField()
    {
        assert !Arena.upright(H) && !Arena.upright(500) && Arena.upright(Arena.UPRIGHT_HEIGHT);
        assert Arena.starts(W, H)[0][0] == 100 && Arena.starts(W, H)[1][0] == W - 120 : "the classic starts moved";
        for (int[] size : new int[][] { { Arena.UPRIGHT_WIDTH, Arena.UPRIGHT_HEIGHT }, { 390, 844 }, { 430, 932 }, { 499, 1097 } })
        {
            int w = size[0];
            int h = size[1];
            int[][] at = Arena.starts(w, h);
            Tank red = tank(new Script(), at[0][0], at[0][1], at[0][2]);
            Tank green = tank(new Script(), at[1][0], at[1][1], at[1][2]);
            assert red.y() > green.y() + h / 2 && red.x() == green.x() : "red is not under green at " + w + " x " + h;
            for (Arena.Layout layout : Arena.LAYOUTS)
            {
                Arena arena = Arena.build(layout, w, h, red, green);
                String where = layout.name() + " at " + w + " x " + h;
                assert arena.walls().size() >= 3 : where + " lost a wall";
                assert arena.connected(w, h, red, green) : where + " shuts the tanks apart";
            }
            Battle battle = new Battle(red, green, new ComputerControls(new Random(4)), null);
            GamePanel panel = new GamePanel(battle);
            panel.setSize(w, h);
            battle.tick(w, h);
            // 2 players: the right button of the box in the middle of the field, between the tanks.
            press(panel, w * 3 / 4, h / 2 + 60);
            assert battle.phase() == Battle.Phase.ROUND_START && !battle.vsComputer() : "2 players at " + w + " x " + h;
        }
        Random random = new Random(6);
        int redWins = 0;
        for (int match = 0; match < 6; match++)
        {
            int w = 390;
            int h = 844;
            int[][] at = Arena.starts(w, h);
            ComputerControls bottom = new ComputerControls(random);
            Tank red = new Tank("Red", Color.RED, bottom, at[0][0], at[0][1], at[0][2]);
            Tank green = new Tank("Green", Color.GREEN, new Script(), at[1][0], at[1][1], at[1][2]);
            Battle battle = new Battle(red, green, new ComputerControls(random), null);
            battle.setRandom(random); // crates from the fixed seed too, so the check gives the same result every run
            battle.setSupplies(true);
            battle.startMatch(true);
            int ticks = 0;
            while (battle.phase() != Battle.Phase.MATCH_OVER && ticks++ < 60 * 60 * 10)
            {
                bottom.plan(red, green, battle.shells(), w, h, battle.arena(), battle.supply());
                battle.tick(w, h);
            }
            assert battle.phase() == Battle.Phase.MATCH_OVER : "an upright computer-vs-computer match did not end in 10 minutes";
            if (battle.winner() == red) redWins++;
            System.out.println("  upright match " + (match + 1) + ": " + battle.redWins() + "-" + battle.greenWins() + " in "
                            + ticks / 60 + " s");
        }
        assert redWins > 0 && redWins < 6 : "one side won every upright match: " + redWins;
    }

    /**
     * The barrage: nothing for 30 s of a round, then it closes in from the edges to a square round the middle; a tank
     * left in it loses its shield, then a health square each second until destroyed, with no replay (there was no
     * winning shot), while a tank in the middle is untouched; and the computer drives out of it.
     */
    private static void barrageClosesIn()
    {
        Tank red = new Tank("Red", Color.RED, new Script(), 100, 250, 90);
        Tank green = new Tank("Green", Color.GREEN, new Script(), W / 2, 250, 270);
        Battle battle = new Battle(red, green, new ComputerControls(new Random(1)), null);
        battle.setLayouts(Arena.OPEN);
        battle.startMatch(false);
        while (battle.phase() != Battle.Phase.FIGHT) battle.tick(W, H);
        red.give(Supply.Power.SHIELD);
        while (battle.phaseTicks() < Battle.BARRAGE_TICKS) battle.tick(W, H);
        assert battle.arena().safe() == null : "the barrage came early";
        battle.tick(W, H);
        assert battle.arena().safe() != null && battle.arena().safe()[0] < 1 : "the barrage did not start at the edge";
        int entered = -1;
        int shieldGone = -1;
        List<Integer> hits = new ArrayList<>();
        int health = red.health();
        for (int t = 0; red.isAlive() && t < 1200; t++)
        {
            battle.tick(W, H);
            if (entered < 0 && battle.arena().inFire(red.x(), red.y(), Tank.SIZE / 2.0)) entered = t;
            if (shieldGone < 0 && !red.shielded()) shieldGone = t;
            if (red.health() < health) hits.add(t);
            health = red.health();
        }
        assert !red.isAlive() && green.health() == Tank.MAX_HEALTH : "the barrage did not destroy red alone";
        assert shieldGone == entered + Battle.BARRAGE_HIT_TICKS - 1 : "the shield did not stop the first hit: " + entered + " " + shieldGone;
        assert hits.size() == 3 && hits.get(0) == shieldGone + Battle.BARRAGE_HIT_TICKS
                        && hits.get(2) - hits.get(0) == 2 * Battle.BARRAGE_HIT_TICKS : "hits at " + hits;
        double[] safe = battle.arena().safe();
        assert Math.abs(safe[0] - (W / 2.0 - Tank.SIZE / 2.0 - Battle.BARRAGE_ROOM)) < 1e-9
                        && Math.abs(safe[3] - (H / 2.0 + Tank.SIZE / 2.0 + Battle.BARRAGE_ROOM)) < 1e-9 : "the barrage closed too far";
        assert battle.phase() == Battle.Phase.ROUND_OVER && battle.winner() == green && battle.greenWins() == 1;
        for (int t = 0; battle.phase() == Battle.Phase.ROUND_OVER; t++)
        {
            assert battle.replayNow() == null && t <= Battle.ROUND_OVER_TICKS : "a barrage win has no shot to replay";
            battle.tick(W, H);
        }
        battle.tick(W, H);
        assert battle.arena().safe() == null : "the next round started under the barrage";

        Arena arena = Arena.build(Arena.OPEN.get(0), W, H);
        arena.barrage(120, 120, W - 120, H - 120);
        Tank self = new Tank("Computer", Color.GREEN, new Script(), 60, 120, 0);
        Tank enemy = new Tank("Red", Color.RED, new Script(), W / 2, H / 2 + 40, 0);
        ComputerControls computer = new ComputerControls(new Random(7));
        self.setControls(computer);
        List<Shell> shells = new ArrayList<>();
        for (int t = 0; t < 180; t++)
        {
            computer.plan(self, enemy, shells, W, H, arena, null);
            self.update(W, H, shells, enemy, arena);
        }
        assert !arena.inFire(self.x(), self.y(), Tank.SIZE / 2.0) : "the computer stayed in the barrage at " + self.x() + ", " + self.y();
    }

    private static void press(GamePanel panel, int x, int y)
    {
        panel.paint(new BufferedImage(panel.getWidth(), panel.getHeight(), BufferedImage.TYPE_INT_RGB).getGraphics());
        panel.dispatchEvent(new MouseEvent(panel, MouseEvent.MOUSE_PRESSED, 0, 0, x, y, 1, false, MouseEvent.BUTTON1));
    }

    /**
     * B: the builder lays walls on the grid (merging a row's run into one wall) but never beside a tank, saves them with
     * the record, every round is fought on them, and clearing them brings back the four layouts.
     */
    private static void buildYourOwnBattlefield() throws Exception
    {
        File file = File.createTempFile("tankgame-field", ".txt");
        file.delete();
        Record record = Record.load(file);
        record.add(true);
        record.setSupplies(false);
        Script redKeys = new Script();
        Tank red = new Tank("Red", Color.RED, redKeys, 100, 250, 90);
        Tank green = new Tank("Green", Color.GREEN, new Script(), W - 120, 250, 270);
        Battle battle = new Battle(red, green, new ComputerControls(new Random(1)), record);
        battle.setField(Arena.cells(record.field()));
        assert !battle.hasField();
        battle.tick(W, H);
        assert battle.arena().name().equals("Stepping Stones") : battle.arena().name();
        battle.setCell(5, 2, true, W, H);
        assert !battle.cell(5, 2) : "a wall was laid outside the builder";
        battle.toggleBuild();
        assert battle.phase() == Battle.Phase.BUILD;
        battle.tick(W, H);
        assert battle.arena().walls().isEmpty() : "the builder should start on an empty field";
        battle.setCell(2, 6, true, W, H);       // under red's starting spot
        assert !battle.cell(2, 6) : "a wall was laid on a tank";
        assert !Arena.cellFree(2, 6, W, H, red, green) && Arena.cellFree(5, 2, W, H, red, green);
        battle.setCell(5, 2, true, W, H);
        battle.setCell(6, 2, true, W, H);
        battle.setCell(6, 9, true, W, H);
        battle.tick(W, H);
        List<Arena.Wall> walls = battle.arena().walls();
        assert walls.size() == 2 : "a row's run should be one wall: " + walls.size();
        Arena.Wall run = walls.get(0);
        assert Math.abs(run.left - 5.0 * W / Arena.GRID) < 1e-9 && Math.abs(run.right - 7.0 * W / Arena.GRID) < 1e-9
                        && Math.abs(run.top - 2.0 * H / Arena.GRID) < 1e-9 : "the wall is not on its cells";
        assert battle.arena().blocks(6.0 * W / Arena.GRID, 2.5 * H / Arena.GRID, 1);
        // Saved with the record and the supplies setting, and read back.
        Record back = Record.load(file);
        assert back.wins() == 1 && !back.supplies() : back;
        boolean[][] cells = Arena.cells(back.field());
        assert cells[2][5] && cells[2][6] && cells[9][6] && !cells[2][4] : back.field();
        assert Arena.text(cells).equals(back.field()) && Arena.cells("#x/garbage")[0][0] && !Arena.cells(null)[0][0];
        // Q fights on it, round after round.
        redKeys.fire = true;
        battle.tick(W, H);
        assert battle.phase() == Battle.Phase.ROUND_START && battle.vsComputer();
        battle.tick(W, H);
        assert battle.arena().name().equals("Your Battlefield") && battle.arena().walls().size() == 2;
        // Clearing the walls brings back the four layouts.
        battle.clearField();
        assert !battle.hasField() && Record.load(file).field().isEmpty();
        Battle fresh = new Battle(red, green, new ComputerControls(new Random(1)), Record.load(file));
        fresh.setField(Arena.cells(Record.load(file).field()));
        fresh.tick(W, H);
        assert fresh.arena().name().equals("Stepping Stones");
        assert Record.load(file).wins() == 1 && !Record.load(file).supplies() : "clearing lost the record";
        file.delete();
    }

    /** Two computers finish a match on a built battlefield: a broken wall down the middle, cell by cell. */
    private static void computerFightsOnABuiltBattlefield()
    {
        ComputerControls left = new ComputerControls(new Random(7));
        ComputerControls right = new ComputerControls(new Random(8));
        Tank red = new Tank("Red", Color.RED, left, 100, 250, 90);
        Tank green = new Tank("Green", Color.GREEN, new Script(), W - 120, 250, 270);
        Battle battle = new Battle(red, green, right, null);
        battle.toggleBuild();
        // A wall right down the middle would shut the tanks apart, so part of it is refused.
        for (int row = 0; row < Arena.GRID; row++) battle.setCell(Arena.GRID / 2, row, true, W, H);
        int laid = 0;
        for (int row = 0; row < Arena.GRID; row++) laid += battle.cell(Arena.GRID / 2, row) ? 1 : 0;
        assert laid < Arena.GRID : "a wall shut the tanks apart";
        assert battle.refused();
        battle.newStroke();
        battle.setCell(3, 2, true, W, H);
        assert !battle.refused();
        battle.tick(W, H);
        assert battle.arena().connected(W, H, red, green);
        battle.setCell(8, 9, true, W, H);
        battle.fightHere(true);
        int ticks = 0;
        while (battle.phase() != Battle.Phase.MATCH_OVER && ticks++ < 60 * 60 * 10)
        {
            left.plan(red, green, battle.shells(), W, H, battle.arena());
            battle.tick(W, H);
        }
        assert battle.arena().name().equals("Your Battlefield");
        assert battle.phase() == Battle.Phase.MATCH_OVER : "a match on a built battlefield did not end in 10 minutes";
        System.out.println("  built battlefield: " + battle.redWins() + "-" + battle.greenWins() + " in " + ticks / 60 + " s");
    }

    /**
     * A battlefield built at full width (a gap the tanks fit through) can shut them apart in a phone-wide window: there
     * the rounds go back to the four layouts, and the battlefield is kept for a wider window.
     */
    private static void narrowWindowSetsABlockingFieldAside()
    {
        String text = "############/############/############/###.......##/#..........#/#..........#/#.....#....#"
                        + "/#...####...#/############/############/############/############";
        Tank red = new Tank("Red", Color.RED, new Script(), 100, 250, 90);
        Tank green = new Tank("Green", Color.GREEN, new Script(), 380, 250, 270);
        Battle wide = new Battle(red, green, new ComputerControls(new Random(1)), null);
        wide.setField(Arena.cells(text));
        wide.tick(W, H);
        assert !wide.fieldBlocked() && wide.arena().name().equals("Your Battlefield");
        int narrow = 384;
        Tank red2 = new Tank("Red", Color.RED, new Script(), 100, 250, 90);
        Tank green2 = new Tank("Green", Color.GREEN, new Script(), 400 - 120, 250, 270);
        Battle small = new Battle(red2, green2, new ComputerControls(new Random(1)), null);
        small.setField(Arena.cells(text));
        small.tick(narrow, H);
        assert small.fieldBlocked() && small.arena().name().equals("Stepping Stones") : small.arena().name();
        assert small.hasField() : "the battlefield should be kept for a wider window";
    }

    /** The aiming line follows the shell the battle would fire: straight, off the edge, round a wall, and it tells the truth. */
    private static void sightShowsWhereTheShellGoes()
    {
        Tank green = tank(new Script(), 380, 250, 270);
        Tank.Sight straight = tank(new Script(), 100, 250, 90).sight(W, H, Arena.EMPTY, green, null);
        assert straight.target == green && straight.points.size() == 2 : "a straight shot is a line to the target";
        Tank up = tank(new Script(), 100, 250, 0);
        Tank.Sight off = up.sight(W, H, Arena.EMPTY, green, null);
        assert off.target == null && off.points.size() == 3 : "one bounce off the top, then out";
        assert Math.abs(off.points.get(1)[0] - 100) < 1e-9 && Math.abs(off.points.get(1)[1]) < 1e-9 : "the bounce is on the edge";
        up.give(Supply.Power.RICOCHET);
        assert up.sight(W, H, Arena.EMPTY, green, null).points.size() == 5 : "ricochet shells bounce three times";
        // Round The Bunker: for every heading, the line's verdict is what a real shell does, and some bank shot hits.
        int banks = 0;
        for (int rotation = 0; rotation < 360; rotation += 5)
        {
            Tank red = tank(new Script(), 100, 230, rotation);
            Tank target = tank(new Script(), 380, 230, 270);
            Arena bunker = Arena.build(Arena.LAYOUTS.get(1), W, H, red, target);
            Tank.Sight sight = red.sight(W, H, bunker, target, null);
            List<Shell> shells = new ArrayList<>();
            red.fireTank(shells);
            Shell shell = shells.get(0);
            boolean hit = false;
            while (shell.move(W, H, bunker))
                if (shell.hits(target))
                {
                    hit = true;
                    break;
                }
            assert hit == (sight.target == target) : "the line was wrong at " + rotation + " degrees";
            if (hit && sight.points.size() > 2) banks++;
        }
        assert banks > 0 : "no bank shot round The Bunker";
    }
}
