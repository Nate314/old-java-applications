package simplealgorithms;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.event.KeyEvent;
import java.util.ArrayDeque;
import java.util.List;

/**
 * Tower of Hanoi: plays the moves {@link Hanoi#moves} prints, showing for each one the move number in binary (the
 * lowest 1 bit names the disk), or lets the visitor play by clicking pegs. Off the printed path, Step and Play
 * continue with the shortest solution from wherever the disks are.
 */
class HanoiPage extends Page {
	private static final Color[] DISK_COLORS = { new Color(200, 69, 58), new Color(224, 140, 46),
			new Color(214, 182, 50), new Color(92, 160, 72), new Color(46, 140, 150), new Color(60, 100, 180),
			new Color(110, 80, 170), new Color(160, 70, 130) };
	private static final String[] PEG_NAMES = { "left", "middle", "right" };
	private static final double[] SPEEDS = { 0.035, 0.07, 0.16, 0.5 };
	private static final String[] SPEED_NAMES = { "Slow", "Normal", "Fast", "Turbo" };
	private static final int BASE = NARROW ? 540 + LabPanel.TALLER : 350;
	/** The explanation box: narrow, it is taller, as its lines wrap. */
	private static final int BOX_TOP = NARROW ? 84 : 68;
	private static final int BOX_H = NARROW ? 124 : 76;
	/** The two text lines in the box, wide; narrow has four, LINE apart. */
	private static final int LINE1 = BOX_TOP + 28;
	private static final int LINE = NARROW ? 22 : 24;
	/** Narrow, the widest disk fits a third of the lab. */
	private static final int DISK_MIN = NARROW ? 34 : 44;
	private static final int DISK_MAX = NARROW ? 150 : 200;
	/** The goal peg's green patch, inside the lab when narrow. */
	private static final int GOAL_W = NARROW ? 156 : 230;

	HanoiTower tower;
	private List<Hanoi.Move> printed;
	/** Moves made so far that match the printed list, or -1 once a hand move left it. */
	int onPath;
	/** Every move made, as {from, to, onPath before it}, so Back can take them back one by one. */
	private final ArrayDeque<int[]> history = new ArrayDeque<>();
	private int moves;
	private int lifted = -1;
	private String warning;
	private boolean playing = true;
	private int speed = 1;
	private int disks = 5;

	/** The move being animated: its disk, pegs and progress from 0 to 1. */
	private int animDisk = -1;
	private int animFrom;
	private int animTo;
	private double animT;

	/** A disk carried by the pointer: it hangs from (carryX, carryY) once the pointer has moved off the press. */
	private boolean carrying;
	private boolean carried;
	private int pressX;
	private int pressY;
	private int carryX;
	private int carryY;
	/** A dropped disk gliding from where it was let go to the top of its peg, progress from 0 to 1. */
	private int settleDisk = -1;
	private int settleX;
	private int settleY;
	private double settleT;

	private final Button play;
	private final Button speedButton;

	HanoiPage() {
		super("Hanoi");
		play = button("Pause", ' ', this::togglePlay);
		button("Step", 's', this::step);
		button("Back", 'b', this::back);
		button("Reset", 'r', this::reset);
		button("Fewer disks", '-', () -> resize(disks - 1));
		button("More disks", '+', () -> resize(disks + 1));
		speedButton = button("Normal", 'f', this::nextSpeed);
		reset();
	}

	private void reset() {
		tower = new HanoiTower(disks);
		printed = Hanoi.moves(disks);
		onPath = 0;
		moves = 0;
		history.clear();
		lifted = -1;
		warning = null;
		animDisk = -1;
		carrying = false;
		settleDisk = -1;
	}

	private void resize(int count) {
		if (count >= 1 && count <= DISK_COLORS.length) {
			disks = count;
			reset();
		}
	}

	private void togglePlay() {
		if (tower.isSolved() && animDisk < 0) {
			reset();
			playing = true;
		} else {
			playing = !playing;
		}
		lifted = -1;
		updatePlay();
	}

	private void updatePlay() {
		play.label = playing ? "Pause" : "Play";
	}

	private void nextSpeed() {
		speed = (speed + 1) % SPEEDS.length;
		speedButton.label = SPEED_NAMES[speed];
	}

	/**
	 * Takes back one move, paused: a move in flight goes back to its peg, a lifted disk is put down, and otherwise
	 * the last move made (by Step, Play or hand) is undone, back on the printed path if it was on it then.
	 */
	void back() {
		playing = false;
		updatePlay();
		warning = null;
		if (animDisk >= 0) {
			animDisk = -1;
		} else if (lifted >= 0) {
			lifted = -1;
			carrying = false;
		} else if (!history.isEmpty()) {
			int[] last = history.pop();
			tower.move(last[1], last[0]);
			moves--;
			onPath = last[2];
		}
	}

	/** One move of the solution: finishes a move in flight first. */
	void step() {
		playing = false;
		updatePlay();
		if (animDisk >= 0) {
			finishAnimation();
		}
		startNextMove();
		if (animDisk >= 0) {
			finishAnimation();
		}
	}

	/** Starts animating the next printed move, or the solver's move off the printed path. */
	private void startNextMove() {
		lifted = -1;
		carrying = false;
		settleDisk = -1;
		int[] next = tower.nextMove();
		if (next == null) {
			return;
		}
		if (onPath >= 0) {
			Hanoi.Move move = printed.get(onPath);
			next = new int[] { tower.pegOf(move.disk), tower.target(move) };
		}
		animDisk = tower.top(next[0]);
		animFrom = next[0];
		animTo = next[1];
		animT = 0;
		warning = null;
	}

	private void finishAnimation() {
		apply(animFrom, animTo);
		animDisk = -1;
	}

	/** Makes a move, and keeps track of whether it is still the printed one. */
	private void apply(int from, int to) {
		boolean printedMove = onPath >= 0 && onPath < printed.size() && tower.pegOf(printed.get(onPath).disk) == from
				&& tower.top(from) == printed.get(onPath).disk && tower.target(printed.get(onPath)) == to;
		if (tower.move(from, to) >= 0) {
			history.push(new int[] { from, to, onPath });
			moves++;
			onPath = printedMove ? onPath + 1 : -1;
		}
	}

	@Override
	boolean tick() {
		if (settleDisk >= 0) {
			settleT += 0.2;
			if (settleT >= 1) {
				settleDisk = -1;
			}
			return true;
		}
		if (animDisk >= 0) {
			animT += SPEEDS[speed];
			if (animT >= 1) {
				finishAnimation();
			}
			return true;
		}
		if (playing) {
			if (tower.isSolved()) {
				playing = false;
				updatePlay();
				return true;
			}
			startNextMove();
			return true;
		}
		return false;
	}

	@Override
	void click(int x, int y) {
		if (y < BOX_TOP + BOX_H + 6) {
			return;
		}
		if (playing || animDisk >= 0) {
			playing = false;
			updatePlay();
			if (animDisk >= 0) {
				finishAnimation();
			}
		}
		settleDisk = -1;
		int peg = pegAt(x);
		if (lifted < 0) {
			if (tower.top(peg) >= 0) {
				lifted = peg;
				warning = null;
				// Held, it can be carried to another peg; let go where it was pressed, it stays lifted for a second click.
				carrying = true;
				carried = false;
				pressX = x;
				pressY = y;
				carryX = x;
				carryY = y;
			}
			return;
		}
		carrying = false;
		if (lifted == peg) {
			lifted = -1;
		} else if (tower.canMove(lifted, peg)) {
			apply(lifted, peg);
			lifted = -1;
			warning = null;
		} else {
			warning = tooBig(peg);
		}
	}

	private String tooBig(int peg) {
		return "Disk " + tower.top(lifted) + " can't go on disk " + tower.top(peg) + ", which is smaller.";
	}

	private static int pegAt(int x) {
		return Math.max(0, Math.min(2, x * 3 / LabPanel.WIDTH));
	}

	@Override
	void drag(int x, int y) {
		if (carrying) {
			carried |= Math.abs(x - pressX) > 6 || Math.abs(y - pressY) > 6;
			carryX = x;
			carryY = y;
		}
	}

	/** A carried disk is let go: on the peg under it if it may go there, else back on its own peg; either way it glides into place. */
	@Override
	void release() {
		if (!carrying) {
			return;
		}
		carrying = false;
		if (!carried) {
			return;
		}
		int disk = tower.top(lifted);
		int peg = pegAt(carryX);
		if (peg != lifted) {
			if (tower.canMove(lifted, peg)) {
				apply(lifted, peg);
				warning = null;
			} else {
				warning = tooBig(peg);
			}
		}
		lifted = -1;
		settleDisk = disk;
		settleX = carryX;
		settleY = carryY - diskHeight() / 2;
		settleT = 0;
	}

	@Override
	boolean drags() {
		return true;
	}

	@Override
	void hidden() {
		carrying = false;
		settleDisk = -1;
	}

	@Override
	boolean key(KeyEvent event) {
		if (event.getKeyChar() == '=') {
			resize(disks + 1);
			return true;
		}
		if (event.getKeyCode() == KeyEvent.VK_RIGHT) {
			step();
			return true;
		}
		if (event.getKeyCode() == KeyEvent.VK_LEFT) {
			back();
			return true;
		}
		return false;
	}

	@Override
	void paint(Graphics2D g, int w, int h) {
		text(g, "Tower of Hanoi", TITLE, INK, 20, 32);
		paragraph(g, "Stack every disk on the right peg, never on a smaller one. " + (NARROW ? "Drag a disk to another peg; Back takes a move back."
				: "Drag a disk to another peg; B takes a move back."), TEXT, PENCIL, 20, 54, w - 40, 0, 16, 2);
		text(g, "Moves " + moves, BOLD, INK, w - 20 - width(g, "Moves " + moves, BOLD), 32);
		paintExplanation(g, w);
		paintPegs(g, w);
	}

	private void paintExplanation(Graphics2D g, int w) {
		g.setColor(new Color(255, 255, 255, 200));
		g.fillRoundRect(16, BOX_TOP, w - 32, BOX_H, 12, 12);
		g.setColor(GRID);
		g.drawRoundRect(16, BOX_TOP, w - 32, BOX_H, 12, 12);
		int fewest = (1 << disks) - 1;
		int textW = w - 60;
		String warning = this.warning;
		int over = pegAt(carryX);
		if (carrying && carried && over != lifted && !tower.canMove(lifted, over)) {
			// Said while the disk hangs over the peg, before it is let go.
			warning = tooBig(over);
		}
		if (warning != null) {
			int y = paragraph(g, warning, BOLD, RED, 30, LINE1, textW, 0, LINE, 2);
			String how = carrying && carried ? "Let go over an empty peg or a bigger disk; anywhere else it goes back."
					: lifted >= 0 ? "Drop it on an empty peg or a bigger disk, or " + (NARROW ? "tap" : "click") + " its own peg to put it back."
					: "It went back to its peg. A disk goes on an empty peg or a bigger disk.";
			paragraph(g, how,
					TEXT, INK, 30, NARROW ? y : LINE1 + LINE, textW, 0, LINE, 2);
			return;
		}
		if (tower.isSolved() && animDisk < 0) {
			String done = "Solved in " + moves + " moves" + (moves == fewest ? ", the fewest possible." : ". The fewest is " + fewest + ".");
			int y = paragraph(g, done, BOLD, GREEN, 30, LINE1, textW, 0, LINE, 2);
			paragraph(g, onPath >= 0 ? "That is exactly the list Hanoi.solve(" + disks + ", true) prints. Play runs it again."
					+ (disks < DISK_COLORS.length ? " " + (disks + 1) + " disks take " + (2 * fewest + 1) + " moves." : "")
					: "Reset and press Play to watch the printed solution, or try " + (disks + 1) + " disks.", TEXT, INK, 30,
					NARROW ? y : LINE1 + LINE, textW, 0, LINE, 3);
			return;
		}
		int index = onPath;
		if (index >= 0 && index < printed.size()) {
			int number = index + 1;
			text(g, "Move " + number + " of " + fewest + ".  " + number + " in binary:", TEXT, INK, 30, LINE1);
			int x = 30 + width(g, "Move " + number + " of " + fewest + ".  " + number + " in binary:", TEXT) + 10;
			int lowest = Integer.numberOfTrailingZeros(number);
			for (int bit = disks - 1; bit >= 0; bit--) {
				boolean one = (number >> bit & 1) == 1;
				if (bit == lowest) {
					g.setColor(HIGHLIGHT);
					g.fillRoundRect(x - 3, LINE1 - 16, 20, 22, 6, 6);
				}
				text(g, one ? "1" : "0", CODE_BOLD, bit < lowest ? PENCIL : bit == lowest ? RED : INK, x + 3, LINE1);
				x += 20;
			}
			Hanoi.Move move = printed.get(index);
			// Narrow, each part takes a line of its own.
			String why = "The lowest 1 is bit " + lowest + ", so disk " + lowest + " moves.";
			int y = LINE1 + LINE + (NARROW ? 2 : 2);
			if (NARROW) {
				text(g, why, TEXT, INK, 30, LINE1 + LINE);
				y = LINE1 + 2 * LINE + 2;
			} else {
				text(g, "  " + why, TEXT, INK, x, LINE1);
			}
			text(g, "Hanoi.solve prints:", TEXT, PENCIL, 30, y);
			int x2 = 30 + width(g, "Hanoi.solve prints:", TEXT) + 8;
			text(g, move.toString(), CODE_BOLD, RED, x2, y);
			String where = "(one peg " + (move.right ? "right" : "left") + ", wrapping around: " + PEG_NAMES[tower.pegOf(move.disk)]
					+ " to " + PEG_NAMES[tower.target(move)] + ")";
			if (NARROW) {
				text(g, where, TEXT, PENCIL, 30, y + LINE);
			} else {
				text(g, where, TEXT, PENCIL, x2 + width(g, move.toString(), CODE_BOLD) + 8, y);
			}
		} else {
			int[] next = tower.nextMove();
			int y = paragraph(g, "Off the printed path: you moved by hand.  Fewest moves from here: " + tower.movesLeft() + ".", TEXT, INK,
					30, LINE1, textW, 0, LINE, 2);
			if (next != null) {
				paragraph(g, "Best next move: disk " + tower.top(next[0]) + " from " + PEG_NAMES[next[0]] + " to " + PEG_NAMES[next[1]]
						+ ".  Step or Play finishes from here.", TEXT, PENCIL, 30, NARROW ? y : LINE1 + LINE + 2, textW, 0, LINE, 2);
			}
		}
	}

	private int diskHeight() {
		// Narrow, the pegs have more height to fill.
		return NARROW ? Math.min(32, (260 + LabPanel.TALLER) / (disks + 1)) : Math.min(24, 170 / (disks + 1));
	}

	private int diskWidth(int disk) {
		return disks == 1 ? 120 : DISK_MIN + disk * (DISK_MAX - DISK_MIN) / (disks - 1);
	}

	private static int pegX(int peg) {
		return LabPanel.WIDTH / 6 + peg * LabPanel.WIDTH / 3;
	}

	private void paintPegs(Graphics2D g, int w) {
		int dh = diskHeight();
		int pegTop = BASE - (disks + 1) * dh - 12;
		g.setColor(new Color(225, 240, 228));
		g.fillRoundRect(pegX(2) - GOAL_W / 2, pegTop - 8, GOAL_W, BASE - pegTop + 12, 16, 16);
		g.setColor(new Color(130, 96, 60));
		g.fillRoundRect(30, BASE, w - 60, 8, 6, 6);
		for (int peg = 0; peg < 3; peg++) {
			g.setColor(new Color(130, 96, 60));
			g.fillRoundRect(pegX(peg) - 4, pegTop, 8, BASE - pegTop, 6, 6);
			centered(g, PEG_NAMES[peg] + (peg == tower.goal ? " (goal)" : ""), BOLD, peg == tower.goal ? GREEN : PENCIL, pegX(peg), BASE + 26);
		}
		boolean held = carrying && carried;
		if (held) {
			paintTarget(g, pegTop, dh);
		}
		for (int peg = 0; peg < 3; peg++) {
			int level = 0;
			for (int disk = disks - 1; disk >= 0; disk--) {
				if (tower.pegOf(disk) != peg) {
					continue;
				}
				int y = BASE - (level + 1) * dh;
				level++;
				if (disk == animDisk || disk == settleDisk || held && peg == lifted && disk == tower.top(peg)) {
					continue;
				}
				if (peg == lifted && disk == tower.top(peg)) {
					y = pegTop - dh - 14;
				}
				paintDisk(g, disk, pegX(peg), y, dh);
			}
		}
		if (held) {
			paintDisk(g, tower.top(lifted), carryX, carryY - dh / 2, dh);
		}
		if (settleDisk >= 0) {
			double t = 1 - (1 - settleT) * (1 - settleT);
			int peg = tower.pegOf(settleDisk);
			int y = BASE - tower.height(peg) * dh;
			paintDisk(g, settleDisk, (int) (settleX + (pegX(peg) - settleX) * t), (int) (settleY + (y - settleY) * t), dh);
		}
		if (animDisk >= 0) {
			double t = animT * animT * (3 - 2 * animT);
			int y0 = BASE - tower.height(animFrom) * dh;
			int y1 = BASE - (tower.height(animTo) + 1) * dh;
			int lift = pegTop - dh - 14;
			double x = pegX(animFrom) + (pegX(animTo) - pegX(animFrom)) * t;
			double y = y0 + (y1 - y0) * t - Math.sin(Math.PI * t) * (Math.min(y0, y1) - lift);
			paintDisk(g, animDisk, (int) x, (int) y, dh);
		}
	}

	/**
	 * While a disk is carried, the peg under it lights: green with an outline where the disk would land, red with the
	 * smaller disk ringed when it can't go there.
	 */
	private void paintTarget(Graphics2D g, int pegTop, int dh) {
		int peg = pegAt(carryX);
		if (peg == lifted) {
			return;
		}
		boolean ok = tower.canMove(lifted, peg);
		Color tint = ok ? GREEN : RED;
		int colW = LabPanel.WIDTH / 3 - 16;
		g.setColor(new Color(tint.getRed(), tint.getGreen(), tint.getBlue(), 36));
		g.fillRoundRect(pegX(peg) - colW / 2, pegTop - dh - 20, colW, BASE - pegTop + dh + 28, 16, 16);
		g.setColor(tint);
		g.setStroke(new BasicStroke(2f));
		int dw = diskWidth(tower.top(lifted));
		int y = BASE - (tower.height(peg) + 1) * dh;
		if (ok) {
			g.drawRoundRect(pegX(peg) - dw / 2, y + 1, dw, dh - 2, dh - 2, dh - 2);
		} else {
			int top = tower.top(peg);
			int tw = diskWidth(top) + 8;
			g.drawRoundRect(pegX(peg) - tw / 2, y + dh - 3, tw, dh + 4, dh, dh);
		}
		g.setStroke(new BasicStroke(1f));
	}

	private void paintDisk(Graphics2D g, int disk, int centerX, int y, int dh) {
		int dw = diskWidth(disk);
		g.setColor(DISK_COLORS[disk]);
		g.fillRoundRect(centerX - dw / 2, y + 1, dw, dh - 2, dh - 2, dh - 2);
		g.setColor(DISK_COLORS[disk].darker());
		g.setStroke(new BasicStroke(1.5f));
		g.drawRoundRect(centerX - dw / 2, y + 1, dw, dh - 2, dh - 2, dh - 2);
		g.setStroke(new BasicStroke(1f));
		centered(g, String.valueOf(disk), dh >= 18 ? BOLD : SMALL, Color.WHITE, centerX, y + dh / 2 + 5);
	}
}
