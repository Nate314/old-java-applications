package tankgame;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * The rules of a match, one tick at a time: three hits destroy a tank, destroying the other tank wins the round, and
 * the first to win three rounds wins the match. Red's fire key starts a match against the computer, green's fire key
 * a match for two players. Each round is fought on the next battlefield of walls (see {@link Arena}). Knows nothing
 * about Swing, so the self-check can play whole matches.
 * <p>
 * With supply drops on, a crate floats down by parachute a few seconds into each round and again a while after each one
 * is taken or shot: the first tank to drive over it gets its power (see {@link Supply.Power}). And between rounds the
 * tank that was destroyed picks one of two powers to start the next round with (the loser's pick), so a match that
 * goes one way can still turn.
 */
public class Battle
{
    public enum Phase
    {
        /** Waiting for a fire key to pick the opponent. */
        TITLE,
        /** The round's name is shown and the tanks wait. */
        ROUND_START,
        FIGHT,
        /** A tank was destroyed; the result is shown before the next round. */
        ROUND_OVER,
        /** With crates on, the destroyed tank's player picks one of two powers for the next round (turn keys, fire). */
        PICK,
        /** Someone won three rounds; a fire key starts the next match. */
        MATCH_OVER,
        /** The player lays walls on the grid for a battlefield of their own (B); a fire key fights on it. */
        BUILD
    }

    public static final int  ROUNDS_TO_WIN      = 3;
    public static final int  ROUND_START_TICKS  = 75;
    public static final int  ROUND_OVER_TICKS   = 110;
    /** A pause before the match-over screen takes fire presses, so a last shot does not skip it. */
    public static final int  MATCH_OVER_TICKS   = 90;
    /** Watch: the computer starts a match after the title (or the last match's result) has shown this long. */
    public static final int  WATCH_START_TICKS  = 120;
    /** Supply drops: the first crate comes 2.5 s into a round, the next 5 to 9 s after one is taken or shot. */
    public static final int  FIRST_DROP_TICKS   = 150;
    public static final int  DROP_GAP_TICKS     = 300;
    public static final int  DROP_GAP_RANDOM    = 240;
    /** How long the name of a power just taken shows over the tank. */
    public static final int  NOTICE_TICKS       = 90;
    /** After a pause the match counts down this long (3, 2, 1) before anything moves again. */
    public static final int  RESUME_TICKS       = 90;
    /** Crates land at least this far below the top, clear of the score bar. */
    /** The loser's pick: ticks before the card it has chosen is taken for it, and the computer's time to choose. */
    public static final int  PICK_TICKS         = 360;
    public static final int  COMPUTER_PICK_TICKS = 70;
    private static final int DROP_TOP           = 80;
    /**
     * The replay of the winning shot, after the round's banner: the round's last 90 ticks (1.5 s), the last 30 of them
     * at a third of the speed, then the last one held. A fresh fire press (or a tap) skips it.
     */
    public static final int  REPLAY_FRAMES      = 90;
    public static final int  REPLAY_SLOW        = 30;
    public static final int  REPLAY_HOLD        = 30;
    /**
     * The barrage: 30 s into a round, shells start falling along the edges of the field and close in at BARRAGE_SPEED
     * px a tick, from the sides and from the top and bottom alike, until BARRAGE_ROOM px round the middle are left (the
     * square the tanks' centers can still use). A tank half in it is hit every BARRAGE_HIT_TICKS it stays, so a round
     * cannot stall behind cover. BARRAGE_WARN ticks before, the field says it is coming.
     */
    public static final int  BARRAGE_TICKS      = 1800;
    public static final int  BARRAGE_WARN       = 300;
    public static final double BARRAGE_SPEED    = 0.3;
    public static final int  BARRAGE_ROOM       = 110;
    public static final int  BARRAGE_HIT_TICKS  = 60;

    /** One tick of a round as it looked: copies of both tanks and of the shells in the air. */
    public static final class Frame
    {
        public final Tank        red;
        public final Tank        green;
        public final List<Shell> shells  = new ArrayList<>();
        /** The live shell each copy was taken from, to trace the winning shot's path. */
        private final List<Shell> sources = new ArrayList<>();

        private Frame(Tank red, Tank green)
        {
            this.red = red.copy();
            this.green = green.copy();
        }
    }

    /** The round's last ticks, the replay made of them when a tank was destroyed (else null), and the shot that did it. */
    private final java.util.ArrayDeque<Frame> frames = new java.util.ArrayDeque<>();
    private List<Frame>      replay;
    private Shell            fatal;
    private double[]         fatalAt;
    private final Tank       red;
    private final Tank       green;
    private final Controls   greenKeys;
    private final Controls   redKeys;
    /** Watch: the computer drives red too. */
    private ComputerControls redComputer = new ComputerControls(new Random());
    private boolean          watching;
    /** The computer drove red at some point in this match, so it does not count in the record. */
    private boolean          watchedMatch;
    private final ComputerControls computer;
    private final Record     record;
    private final List<Shell> shells            = new ArrayList<>();
    private final List<Spark> sparks            = new ArrayList<>();
    /** Marks this tick's blasts left on the ground: x, y and radius. */
    private final List<double[]> scorches       = new ArrayList<>();
    /** Walls that crumbled this tick, for their rubble on the ground. */
    private final List<Arena.Wall> fallen       = new ArrayList<>();
    private static final Color CHIPS            = new Color(170, 165, 155);
    /** How far the field shakes, in px: set by hits and blasts, dying away each tick. */
    private double           shake;
    /** Counts the tanks destroyed so far, so the panel can play each one's blast in slow motion. */
    private int              blasts;
    private List<Arena.Layout> layouts          = Arena.LAYOUTS;
    /** The player's battlefield on the grid; with any wall on it, every round is fought there. */
    private boolean[][]      field              = new boolean[Arena.GRID][Arena.GRID];
    private boolean          refused;
    /** Whether this window is too small for the player's battlefield to leave the tanks a way through. */
    private boolean          fieldBlocked;
    private Arena            arena              = Arena.EMPTY;
    /** The round, field width and height the arena was placed for, so it is placed again when one changes. */
    private int              arenaRound         = -1;
    private int              arenaWidth;
    private int              arenaHeight;
    /** The battle's sounds (V turns them off); silent until the window gives it the synthesizer's. */
    private Sounds           sounds             = Sounds.silent();
    private Phase            phase              = Phase.TITLE;
    private int              phaseTicks;
    private boolean          vsComputer;
    private int              redWins;
    private int              greenWins;
    private int              round;
    /** The winner of the round or match just finished; null for a round where both tanks fell. */
    private Tank             winner;
    private boolean          supplies;
    private Random           dropRandom         = new Random();
    /** The crate on the field (falling or landed), or null. */
    private Supply           supply;
    private int              supplyClock;
    private int              nextDrop           = FIRST_DROP_TICKS;
    /** The last power taken, by which tank, and ticks since, for the line that rises over it. */
    private Supply.Power     noticePower;
    private Tank             noticeTank;
    private int              noticeTicks;
    /** Where two shells last shot each other down this round (null for none), and ticks since, for its word. */
    private double[]         clash;
    private int              clashTicks;
    /** Ticks red (0) and green (1) have stood in the barrage since its last hit on them. */
    private final int[]      burning            = new int[2];
    /** The loser's pick: the two powers offered, which one is chosen, and the one taken, for the next round. */
    private final Supply.Power[] offer          = new Supply.Power[2];
    private int              choice;
    private Supply.Power     picked;
    private Tank             pickedBy;
    /** A match on hold (P, the pause button, or the window losing the keyboard), and why. */
    private boolean          paused;
    private boolean          pausedAway;
    /** Ticks left of the countdown after a pause. */
    private int              resumeTicks;

    public Battle(Tank red, Tank green, ComputerControls computer, Record record)
    {
        this.red = red;
        this.green = green;
        this.greenKeys = green.controls();
        this.redKeys = red.controls();
        this.computer = computer;
        this.record = record;
    }

    /** Starts a new match, against the computer or for two players. */
    public void startMatch(boolean againstComputer)
    {
        vsComputer = againstComputer;
        watchedMatch = watching;
        green.setControls(againstComputer ? computer : greenKeys);
        green.setName(againstComputer ? "Computer" : "Green");
        redWins = greenWins = 0;
        round = 0;
        nextRound();
    }

    private void nextRound()
    {
        round++;
        red.reset();
        green.reset();
        shells.clear();
        winner = null;
        supply = null;
        supplyClock = 0;
        nextDrop = FIRST_DROP_TICKS;
        noticePower = null;
        clash = null;
        burning[0] = burning[1] = 0;
        frames.clear();
        replay = null;
        fatal = null;
        if (picked != null)
        {
            // The loser's pick starts the round on the tank, said over it like a crate's power.
            pickedBy.give(picked);
            noticePower = picked;
            noticeTank = pickedBy;
            noticeTicks = 0;
            picked = null;
        }
        enter(Phase.ROUND_START);
    }

    private void enter(Phase next)
    {
        phase = next;
        phaseTicks = 0;
    }

    /** The battlefields the rounds take turns on (a test can play on an open field). */
    public void setLayouts(List<Arena.Layout> layouts)
    {
        this.layouts = layouts;
        arenaRound = -1;
    }

    /** The player's battlefield, as read from the record (see {@link Arena#cells}). */
    public void setField(boolean[][] cells)
    {
        field = cells;
        useField();
    }

    /** Rounds are fought on the player's battlefield if it has any wall, else on the four layouts in turn. */
    private void useField()
    {
        setLayouts(hasField() || phase == Phase.BUILD ? Collections.singletonList(Arena.custom(field)) : Arena.LAYOUTS);
    }

    public boolean hasField()
    {
        for (boolean[] row : field)
            for (boolean wall : row)
                if (wall) return true;
        return false;
    }

    /** B: from the title or match-over screen, opens the builder with both tanks on their starting spots; again, back. */
    public void toggleBuild()
    {
        if (phase == Phase.BUILD) enter(Phase.TITLE);
        else if (phase == Phase.TITLE || phase == Phase.MATCH_OVER)
        {
            red.reset();
            green.reset();
            shells.clear();
            sparks.clear();
            supply = null;
            round = 0;
            refused = false;
            enter(Phase.BUILD);
        }
        useField();
    }

    /** Leaves the builder and starts a match (on the battlefield just built, if it has any wall). */
    public void fightHere(boolean againstComputer)
    {
        if (phase != Phase.BUILD) return;
        toggleBuild();
        startMatch(againstComputer);
    }

    /** Whether a cell of the grid holds a wall. */
    public boolean cell(int col, int row)
    {
        return field[row][col];
    }

    /**
     * Lays or lifts a wall in a cell while building, saved at once. Cells on or beside a tank stay empty, and so does
     * a cell whose wall would leave the tanks no way to reach each other (see {@link #refused}).
     */
    public void setCell(int col, int row, boolean wall, int width, int height)
    {
        if (phase != Phase.BUILD || col < 0 || row < 0 || col >= Arena.GRID || row >= Arena.GRID
                        || field[row][col] == wall || wall && !Arena.cellFree(col, row, width, height, red, green)) return;
        field[row][col] = wall;
        if (wall && !Arena.build(Arena.custom(field), width, height, red, green).connected(width, height, red, green))
        {
            field[row][col] = false;
            refused = true;
        }
        else saveField();
    }

    /** A new press in the builder: forgets the last refusal, which otherwise shows for the rest of the stroke. */
    public void newStroke()
    {
        refused = false;
    }

    /** Whether the last wall laid was left out because it would shut the tanks apart (a match could never end). */
    public boolean refused()
    {
        return refused;
    }

    /** Lifts every wall of the player's battlefield, so rounds go back to the four layouts. */
    public void clearField()
    {
        field = new boolean[Arena.GRID][Arena.GRID];
        refused = false;
        saveField();
    }

    private void saveField()
    {
        useField();
        if (record != null) record.setField(hasField() ? Arena.text(field) : "");
    }

    /** Places the round's battlefield; the title shows the first round's. */
    private void placeArena(int width, int height)
    {
        int r = Math.max(round, 1);
        if (r == arenaRound && width == arenaWidth && height == arenaHeight) return;
        arena = Arena.build(layouts.get((r - 1) % layouts.size()), width, height, red, green);
        // A battlefield built in a wider window can shut the tanks apart in a narrower one: then fight on the layouts.
        fieldBlocked = phase != Phase.BUILD && hasField() && !arena.connected(width, height, red, green);
        if (fieldBlocked) arena = Arena.build(Arena.LAYOUTS.get((r - 1) % Arena.LAYOUTS.size()), width, height, red, green);
        arenaRound = r;
        arenaWidth = width;
        arenaHeight = height;
    }

    public void tick(int width, int height)
    {
        if (held())
        {
            // Everything holds still. A fire key goes on from a pause; presses during the countdown are dropped.
            boolean fired = redKeys.fire() | greenKeys.fire();
            if (paused && fired) resume();
            else if (!paused) resumeTicks--;
            sounds.engines(false, false, false, false);
            return;
        }
        scorches.clear();
        fallen.clear();
        shake = shake < 0.3 ? 0 : shake * 0.8;
        placeArena(width, height);
        sparks.removeIf(spark -> !spark.move());
        red.fadeFlash();
        green.fadeFlash();
        if (phase != Phase.TITLE)
        {
            smoke(red);
            smoke(green);
        }
        phaseTicks++;
        noticeTicks++;
        clashTicks++;
        switch (phase)
        {
            case TITLE:
            case MATCH_OVER:
                boolean redFire = red.controls().fire();
                boolean greenFire = greenKeys.fire();
                if (phase == Phase.MATCH_OVER && phaseTicks < MATCH_OVER_TICKS) break;
                if (redFire || watching && phaseTicks >= WATCH_START_TICKS) startMatch(true);
                else if (greenFire) startMatch(false);
                break;
            case BUILD:
                boolean redGo = red.controls().fire();
                boolean greenGo = greenKeys.fire();
                if (redGo || greenGo) fightHere(redGo);
                break;
            case ROUND_START:
                // Presses while waiting are dropped, so nobody fires the instant the round starts.
                red.controls().fire();
                green.controls().fire();
                if (phaseTicks >= ROUND_START_TICKS)
                {
                    enter(Phase.FIGHT);
                    sounds.fight();
                }
                break;
            case FIGHT:
                fight(width, height);
                break;
            case ROUND_OVER:
                shells.removeIf(shell -> !fly(shell, width, height));
                clashes();
                // Fire presses during the blast are dropped (a shot mashed at the end skips nothing); one during the
                // replay skips it. A tap the pointer is still turning to fire at is dropped as the replay starts.
                boolean skip = redKeys.fire() | greenKeys.fire();
                if (phaseTicks == ROUND_OVER_TICKS && redKeys instanceof PointerControls) ((PointerControls) redKeys).forget();
                if (phaseTicks >= ROUND_OVER_TICKS + replayTicks() || skip && replayNow() != null) finishRound();
                break;
            case PICK:
                pick();
                break;
        }
        boolean fighting = phase == Phase.FIGHT;
        sounds.engines(fighting && moving(red), red.turboTicks() > 0, fighting && moving(green), green.turboTicks() > 0);
    }

    private static boolean moving(Tank tank)
    {
        return tank.velocityX() != 0 || tank.velocityY() != 0;
    }

    private void fight(int width, int height)
    {
        if (vsComputer) computer.plan(green, red, shells, width, height, arena, supply);
        if (watching) redComputer.plan(red, green, shells, width, height, arena, supply);
        drive(red, green, width, height);
        drive(green, red, width, height);
        shells.removeIf(shell -> !fly(shell, width, height) || strike(shell, red, width, height)
                        || strike(shell, green, width, height) || shootCrate(shell));
        clashes();
        supplies(width, height);
        barrage(width, height);
        remember();
        if (red.isAlive() && green.isAlive()) return;
        explodeIfDead(red);
        explodeIfDead(green);
        winner = red.isAlive() ? red : green.isAlive() ? green : null;
        // A round the barrage ended has no winning shot to replay.
        replay = winner == null || fatal == null ? null : new ArrayList<>(frames);
        if (winner == red) redWins++;
        if (winner == green) greenWins++;
        enter(Phase.ROUND_OVER);
    }

    /** Moves a tank one tick, with a muzzle flash when it fires. */
    private void drive(Tank tank, Tank other, int width, int height)
    {
        int fired = shells.size();
        tank.update(width, height, shells, other, arena);
        if (shells.size() > fired)
        {
            Shell shell = shells.get(fired);
            sounds.fire();
            Spark.burst(sparks, shell.x(), shell.y(), 8, 2.5, new Color(255, 160, 60));
        }
        // Turbo: a trail of yellow sparks from the back of a moving tank.
        if (tank.turboTicks() > 0 && moving(tank))
        {
            double heading = Math.toRadians(tank.rotation());
            Spark.burst(sparks, tank.x() - Math.sin(heading) * Tank.SIZE, tank.y() + Math.cos(heading) * Tank.SIZE, 1,
                            1.5, Supply.Power.TURBO.color);
        }
    }

    /** Counts down to the next crate and drops it, lets it fall, and gives its power to the first tank over it. */
    private void supplies(int width, int height)
    {
        if (!supplies) return;
        if (supply == null)
        {
            if (++supplyClock >= nextDrop) supply = drop(width, height);
            return;
        }
        boolean falling = !supply.landed();
        supply.tick();
        if (falling && supply.landed()) sounds.landed();
        for (Tank tank : new Tank[] { red, green })
        {
            if (!supply.takenBy(tank)) continue;
            tank.give(supply.power());
            sounds.take();
            Spark.burst(sparks, supply.x(), supply.y(), 24, 3.5, supply.power().color);
            noticePower = supply.power();
            noticeTank = tank;
            noticeTicks = 0;
            crateGone();
            return;
        }
    }

    /** A shell that hits a landed crate blows it up, and is used up. */
    private boolean shootCrate(Shell shell)
    {
        if (supply == null || !supply.hitBy(shell)) return false;
        sounds.crateShot();
        Spark.burst(sparks, supply.x(), supply.y(), 20, 3.5, new Color(170, 120, 66));
        Spark.blast(sparks, supply.x(), supply.y(), 40);
        shake(4);
        scorches.add(new double[] { supply.x(), supply.y(), 14 });
        crateGone();
        return true;
    }

    private void crateGone()
    {
        supply = null;
        supplyClock = 0;
        nextDrop = DROP_GAP_TICKS + dropRandom.nextInt(DROP_GAP_RANDOM);
    }

    /**
     * A crate of a random power at a random spot clear of the walls and the score bar and not right next to a tank;
     * null (try again next tick) if none of the spots tried is free.
     */
    private Supply drop(int width, int height)
    {
        Supply.Power[] powers = Supply.Power.values();
        Supply.Power power = powers[dropRandom.nextInt(powers.length)];
        int margin = Supply.HALF + 10;
        for (int i = 0; i < 40; i++)
        {
            double x = margin + dropRandom.nextDouble() * Math.max(1, width - 2 * margin);
            double y = DROP_TOP + dropRandom.nextDouble() * Math.max(1, height - DROP_TOP - margin);
            if (arena.blocks(x, y, Supply.HALF + 6) || arena.inFire(x, y, Supply.HALF)) continue;
            if (Math.hypot(red.x() - x, red.y() - y) < Tank.SIZE + 60) continue;
            if (Math.hypot(green.x() - x, green.y() - y) < Tank.SIZE + 60) continue;
            return new Supply(power, x, y);
        }
        return null;
    }

    /** Moves a shell one tick, chipping a wall it strikes (crumbling it at the last strike); returns false once it is gone. */
    private boolean fly(Shell shell, int width, int height)
    {
        boolean flying = shell.move(width, height, arena);
        Arena.Wall wall = shell.struck();
        if (wall != null && arena.strike(wall, shell.x(), shell.y())) crumble(wall);
        if (shell.bounced())
        {
            Spark.burst(sparks, shell.x(), shell.y(), 5, 2, CHIPS);
            sounds.ricochet();
        }
        if (shell.burst())
        {
            sounds.burst();
            Spark.burst(sparks, shell.x(), shell.y(), 14, 3, CHIPS);
            Spark.blast(sparks, shell.x(), shell.y(), 22);
            scorches.add(new double[] { shell.x(), shell.y(), 9 });
            shake(2);
        }
        return flying;
    }

    /** Two shells of the two tanks that meet in the air burst each other, so a shell can be shot down. */
    private void clashes()
    {
        for (int i = 0; i < shells.size(); i++)
            for (int j = i + 1; j < shells.size(); j++)
            {
                if (!Shell.meet(shells.get(i), shells.get(j))) continue;
                Shell a = shells.remove(j);
                Shell b = shells.remove(i);
                double x = (a.x() + b.x()) / 2;
                double y = (a.y() + b.y()) / 2;
                Spark.burst(sparks, x, y, 12, 3.5, a.owner().color());
                Spark.burst(sparks, x, y, 12, 3.5, b.owner().color());
                Spark.blast(sparks, x, y, 30);
                shake(3);
                sounds.clash();
                clash = new double[] { x, y };
                clashTicks = 0;
                i--;
                break;
            }
    }

    /** A wall falls in a cloud of its own material, leaving rubble on the ground for the rest of the round. */
    private void crumble(Arena.Wall wall)
    {
        Color stone = Terrain.of(arena).body();
        double cx = (wall.left + wall.right) / 2;
        double cy = (wall.top + wall.bottom) / 2;
        double length = Math.max(wall.right - wall.left, wall.bottom - wall.top);
        // Scraps and dust all along the wall, so a long wall falls along its length.
        for (double f = 0.1; f < 1; f += 0.2)
        {
            double x = wall.left + (wall.right - wall.left) * f;
            double y = wall.top + (wall.bottom - wall.top) * f;
            Spark.scraps(sparks, x, y, 4, stone);
            Spark.dust(sparks, x, y, 0, -0.3, Tank.shade(stone, 1.2), 34);
        }
        Spark.blast(sparks, cx, cy, Math.min(120, length));
        shake(6);
        sounds.crumble();
        fallen.add(wall);
    }

    /** Applies a hit if the shell struck the tank; returns whether the shell is used up. */
    private boolean strike(Shell shell, Tank tank, int width, int height)
    {
        if (!shell.hits(tank)) return false;
        boolean shielded = tank.shielded();
        boolean damaged = tank.hit(shell, width, height, arena);
        if (damaged && !tank.isAlive())
        {
            fatal = shell;
            fatalAt = new double[] { shell.x(), shell.y() };
        }
        hurt(tank, shell.x(), shell.y(), damaged, shielded && !tank.shielded());
        return true;
    }

    /** The sparks, sound and shake of a hit at (x, y): damage, a shield popping, or a glancing blow. */
    private void hurt(Tank tank, double x, double y, boolean damaged, boolean popped)
    {
        Spark.burst(sparks, x, y, popped ? 22 : 12, 4, damaged ? tank.color() : popped ? Supply.Power.SHIELD.color : CHIPS);
        if (damaged) Spark.blast(sparks, x, y, 34);
        // The last hit's sound is the destroyed tank's boom (explodeIfDead).
        if (damaged && tank.isAlive()) sounds.hit();
        else if (popped) sounds.shieldPop();
        else if (!damaged) sounds.ricochet();
        shake(damaged ? 7 : 3);
    }

    /**
     * The barrage (see {@link #BARRAGE_TICKS}): closes in from the edges, throws up blasts where its shells land, and
     * hits a tank that stands half in it once every BARRAGE_HIT_TICKS.
     */
    private void barrage(int width, int height)
    {
        double closed = (phaseTicks - BARRAGE_TICKS) * BARRAGE_SPEED;
        if (closed <= 0) return;
        double x = Math.max(0, Math.min(closed, width / 2.0 - Tank.SIZE / 2.0 - BARRAGE_ROOM));
        double y = Math.max(0, Math.min(closed, height / 2.0 - Tank.SIZE / 2.0 - BARRAGE_ROOM));
        arena.barrage(x, y, width - x, height - y);
        if (phaseTicks % 5 == 0)
        {
            // A shell of the barrage lands somewhere in the band along one edge (only seen: it hits nothing).
            boolean side = Math.random() < 0.5;
            double depth = Math.random() * (side ? x : y);
            double along = Math.random() * (side ? height : width);
            boolean far = Math.random() < 0.5;
            double bx = side ? (far ? width - depth : depth) : along;
            double by = side ? along : (far ? height - depth : depth);
            Spark.burst(sparks, bx, by, 6, 2.5, new Color(255, 150, 60));
            Spark.blast(sparks, bx, by, 26);
            scorches.add(new double[] { bx, by, 10 });
            if (phaseTicks % 30 == 0) sounds.burst();
        }
        Tank[] tanks = { red, green };
        for (int i = 0; i < 2; i++)
        {
            Tank tank = tanks[i];
            if (!tank.isAlive() || !arena.inFire(tank.x(), tank.y(), Tank.SIZE / 2.0))
            {
                burning[i] = 0;
                continue;
            }
            if (++burning[i] < BARRAGE_HIT_TICKS) continue;
            burning[i] = 0;
            boolean shielded = tank.shielded();
            boolean damaged = tank.shelled();
            hurt(tank, tank.x(), tank.y(), damaged, shielded && !damaged);
        }
    }

    private void explodeIfDead(Tank tank)
    {
        if (tank.isAlive()) return;
        Spark.burst(sparks, tank.x(), tank.y(), 70, 9, tank.color());
        Spark.blast(sparks, tank.x(), tank.y(), 150);
        Spark.scraps(sparks, tank.x(), tank.y(), 14, tank.color());
        shake(12);
        sounds.destroyed();
        blasts++;
        scorches.add(new double[] { tank.x(), tank.y(), 62 });
    }

    private void shake(double px)
    {
        shake = Math.max(shake, px);
    }

    /** How far the field shakes this tick, in px. */
    public double shake()
    {
        return shake;
    }

    /** How many tanks have been destroyed since the game started. */
    public int blasts()
    {
        return blasts;
    }

    /** A damaged tank smokes, more with each hit, and a wreck smokes most. */
    private void smoke(Tank tank)
    {
        double chance = new double[] { 0.4, 0.22, 0.08, 0 }[tank.health()];
        if (Math.random() < chance) Spark.smoke(sparks, tank.x(), tank.y());
    }

    private void finishRound()
    {
        if (redWins < ROUNDS_TO_WIN && greenWins < ROUNDS_TO_WIN)
        {
            if (supplies && winner != null) makeOffer();
            else nextRound();
            return;
        }
        winner = redWins > greenWins ? red : green;
        if (vsComputer && !watchedMatch && record != null) record.add(winner == red);
        sounds.matchOver(vsComputer && !watching && winner != red);
        enter(Phase.MATCH_OVER);
    }

    /** Two different powers for the loser to pick from; a repair is left out, as the round starts at full health. */
    private void makeOffer()
    {
        List<Supply.Power> powers = new ArrayList<>(java.util.Arrays.asList(Supply.Power.values()));
        powers.remove(Supply.Power.REPAIR);
        offer[0] = powers.remove(dropRandom.nextInt(powers.size()));
        offer[1] = powers.get(dropRandom.nextInt(powers.size()));
        choice = 0;
        if (red.controls() instanceof PointerControls) ((PointerControls) red.controls()).forget();
        enter(Phase.PICK);
    }

    /**
     * The loser's pick, one tick: its turn keys (or a tap on a card, see {@link #choose}) choose the left or the right
     * card and its fire key takes it; the computer chooses in about a second. When time runs out the chosen card is
     * taken, so a match nobody is playing goes on. The winner's fire presses are dropped.
     */
    private void pick()
    {
        Controls keys = loser().controls();
        winner.controls().fire();
        boolean fire = keys.fire();
        if (keys instanceof ComputerControls)
        {
            // It shows its choice first, then takes it: the earlier power in the crate list (a shield above all).
            if (phaseTicks == COMPUTER_PICK_TICKS / 2) choice = offer[0].ordinal() < offer[1].ordinal() ? 0 : 1;
            fire = phaseTicks >= COMPUTER_PICK_TICKS;
        }
        else if (keys.left() != keys.right()) choice = keys.left() ? 0 : 1;
        if (fire || phaseTicks >= PICK_TICKS) take(choice);
    }

    /** A tap on one of the loser's cards (0 left, 1 right) takes it; the computer's are its own to pick. */
    public void choose(int card)
    {
        if (phase != Phase.PICK || loser().controls() instanceof ComputerControls) return;
        take(card);
    }

    private void take(int card)
    {
        picked = offer[card];
        pickedBy = loser();
        sounds.take();
        nextRound();
    }

    /** The tank destroyed in the last round, which picks (only meaningful once a round has a winner). */
    public Tank loser()
    {
        return winner == red ? green : red;
    }

    /** The two powers offered to the loser. */
    public Supply.Power[] offer()
    {
        return offer.clone();
    }

    /** The card the loser has chosen so far: 0 the left one, 1 the right one. */
    public int choice()
    {
        return choice;
    }

    /**
     * Watch (C): the computer drives red as well, starting matches against itself, until C again. Turned off in a
     * match, red is the player's again; that match does not count in the record.
     */
    public void toggleWatch()
    {
        watching = !watching;
        watchedMatch |= watching;
        red.setControls(watching ? redComputer : redKeys);
        // The computer's first match starts a moment after C, not at once.
        if (phase == Phase.TITLE || phase == Phase.MATCH_OVER) phaseTicks = Math.min(phaseTicks, MATCH_OVER_TICKS);
    }

    public boolean watching()
    {
        return watching;
    }

    /**
     * Puts a match on hold (only between the round's start and its end, not on the title, the builder or the match-over
     * screen); away says the window lost the keyboard, rather than a press of P or the pause button.
     */
    public void pause(boolean away)
    {
        if (paused || (phase != Phase.ROUND_START && phase != Phase.FIGHT && phase != Phase.ROUND_OVER && phase != Phase.PICK))
            return;
        paused = true;
        pausedAway = away;
        resumeTicks = 0;
    }

    /** Ends a pause with a countdown, so both players have their hands back on the keys before anything moves. */
    public void resume()
    {
        if (!paused) return;
        paused = false;
        resumeTicks = RESUME_TICKS;
    }

    /** P: pause, or go on. */
    public void togglePause()
    {
        if (paused) resume();
        else pause(false);
    }

    public boolean paused()
    {
        return paused;
    }

    /** Whether the pause came from the window losing the keyboard. */
    public boolean pausedAway()
    {
        return pausedAway;
    }

    /** Ticks left of the countdown after a pause; 0 when none. */
    public int resumeTicks()
    {
        return resumeTicks;
    }

    /** Paused or counting down: nothing on the field moves. */
    public boolean held()
    {
        return paused || resumeTicks > 0;
    }

    /** Supply drops (X): on or off, saved with the record. Turning them off takes away the crate on the field. */
    public void setSupplies(boolean on)
    {
        supplies = on;
        if (!on) supply = null;
    }

    public void toggleSupplies()
    {
        setSupplies(!supplies);
        if (record != null) record.setSupplies(supplies);
    }

    /** The sounds the battle plays (the window's on the synthesizer, a self-check's silent ones). */
    void setSounds(Sounds sounds)
    {
        this.sounds = sounds;
    }

    /** V: the sound on or off, saved with the record. */
    public void toggleSound()
    {
        sounds.setOn(!sounds.isOn());
        if (record != null) record.setSound(sounds.isOn());
    }

    public boolean sound()
    {
        return sounds.isOn();
    }

    public boolean supplies()
    {
        return supplies;
    }

    /** Where crates fall, what they hold and how the computer drives red while watching (a test fixes them; call before C). */
    void setRandom(Random random)
    {
        dropRandom = random;
        redComputer = new ComputerControls(random);
    }

    /** The crate on the field, falling or landed, or null. */
    public Supply supply()
    {
        return supply;
    }

    /** The last power a tank took this round, or null. */
    public Supply.Power noticePower()
    {
        return noticePower;
    }

    public Tank noticeTank()
    {
        return noticeTank;
    }

    public int noticeTicks()
    {
        return noticeTicks;
    }

    /** Where two shells last shot each other down this round, or null. */
    public double[] clash()
    {
        return clash;
    }

    public int clashTicks()
    {
        return clashTicks;
    }

    public Phase phase()
    {
        return phase;
    }

    public int phaseTicks()
    {
        return phaseTicks;
    }

    public boolean vsComputer()
    {
        return vsComputer;
    }

    public int redWins()
    {
        return redWins;
    }

    public int greenWins()
    {
        return greenWins;
    }

    public int round()
    {
        return round;
    }

    public Tank winner()
    {
        return winner;
    }

    public Tank red()
    {
        return red;
    }

    public Tank green()
    {
        return green;
    }

    public Record record()
    {
        return record;
    }

    public List<Shell> shells()
    {
        return shells;
    }

    public List<Spark> sparks()
    {
        return sparks;
    }

    /** Whether the player's battlefield was set aside for this round because it shuts the tanks apart at this size. */
    public boolean fieldBlocked()
    {
        return fieldBlocked;
    }

    /** The battlefield of this round (or of the first round, on the title). */
    public Arena arena()
    {
        return arena;
    }

    /** Walls that crumbled this tick. */
    public List<Arena.Wall> fallen()
    {
        return fallen;
    }

    /** Keeps this tick of the fight for the replay, dropping the oldest past REPLAY_FRAMES. */
    private void remember()
    {
        Frame frame = new Frame(red, green);
        for (Shell shell : shells)
        {
            frame.shells.add(shell.copy());
            frame.sources.add(shell);
        }
        frames.addLast(frame);
        if (frames.size() > REPLAY_FRAMES) frames.removeFirst();
    }

    /** Ticks the replay takes after the round's banner: the fast part, the slowed end, the held last frame; 0 for none. */
    private int replayTicks()
    {
        if (replay == null || replay.isEmpty()) return 0;
        int fast = Math.max(0, replay.size() - REPLAY_SLOW);
        return fast + (replay.size() - fast) * 3 + REPLAY_HOLD;
    }

    /** Which frame of the replay shows now, or -1 when none is playing. */
    private int replayIndex()
    {
        int t = phaseTicks - ROUND_OVER_TICKS;
        if (phase != Phase.ROUND_OVER || replay == null || replay.isEmpty() || t < 0) return -1;
        int fast = Math.max(0, replay.size() - REPLAY_SLOW);
        return Math.min(replay.size() - 1, t < fast ? t : fast + (t - fast) / 3);
    }

    /** The frame of the winning shot's replay that shows now, or null when no replay is playing. */
    public Frame replayNow()
    {
        int i = replayIndex();
        return i < 0 ? null : replay.get(i);
    }

    /** Whether the replay is in its slowed end. */
    public boolean replaySlow()
    {
        return replayIndex() >= replay.size() - REPLAY_SLOW;
    }

    /** The winning shot's path up to the frame showing now (each tick's spot, then where it struck at the end). */
    public List<double[]> fatalPath()
    {
        List<double[]> path = new ArrayList<>();
        int now = replayIndex();
        for (int i = 0; i <= now; i++)
        {
            Frame frame = replay.get(i);
            for (int k = 0; k < frame.shells.size(); k++)
                if (frame.sources.get(k) == fatal) path.add(new double[] { frame.shells.get(k).x(), frame.shells.get(k).y() });
        }
        if (now == replay.size() - 1 && fatalAt != null && !path.isEmpty()) path.add(fatalAt);
        return path;
    }

    /** A tap during the replay skips it, like a fire key. */
    public void skipReplay()
    {
        if (replayNow() != null) finishRound();
    }

    /** Blast marks this tick left on the ground: x, y and radius each. */
    public List<double[]> scorches()
    {
        return scorches;
    }
}
