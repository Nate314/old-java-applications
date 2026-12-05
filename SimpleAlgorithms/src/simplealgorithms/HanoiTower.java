package simplealgorithms;

/**
 * A Tower of Hanoi on three pegs (0 left, 1 middle, 2 right) that the Algorithm Lab plays on. All disks start on
 * peg 0, disk 0 being the smallest, and the goal is to stack them all on peg 2.
 */
public class HanoiTower {
	public final int disks;
	public final int goal = 2;
	private final int[] pegOf;

	public HanoiTower(int disks) {
		this.disks = disks;
		this.pegOf = new int[disks];
	}

	public int pegOf(int disk) {
		return pegOf[disk];
	}

	/** The smallest disk on the peg, or -1 when it is empty. */
	public int top(int peg) {
		for (int disk = 0; disk < disks; disk++) {
			if (pegOf[disk] == peg) {
				return disk;
			}
		}
		return -1;
	}

	/** Number of disks on the peg. */
	public int height(int peg) {
		int count = 0;
		for (int peg2 : pegOf) {
			if (peg2 == peg) {
				count++;
			}
		}
		return count;
	}

	/** True when the top disk of from may go on to: never onto a smaller disk. */
	public boolean canMove(int from, int to) {
		int disk = top(from);
		int under = top(to);
		return from != to && disk >= 0 && (under < 0 || under > disk);
	}

	/** Moves the top disk of from to to, if allowed, and returns it (or -1). */
	public int move(int from, int to) {
		if (!canMove(from, to)) {
			return -1;
		}
		int disk = top(from);
		pegOf[disk] = to;
		return disk;
	}

	/** The peg a move from {@link Hanoi#moves} carries its disk to. */
	public int target(Hanoi.Move move) {
		return (pegOf[move.disk] + (move.right ? 1 : 2)) % 3;
	}

	public boolean isSolved() {
		return height(goal) == disks;
	}

	/**
	 * The first move of a shortest solution from this position, as {from, to}, or null when solved. Going from the
	 * largest disk down, each disk not yet on the peg it needs (the goal, for the largest) must get there, and every
	 * smaller disk must first gather on the third peg. The smallest disk that has to move moves first.
	 */
	public int[] nextMove() {
		int[] next = null;
		int need = goal;
		for (int disk = disks - 1; disk >= 0; disk--) {
			if (pegOf[disk] != need) {
				next = new int[] { pegOf[disk], need };
				need = 3 - pegOf[disk] - need;
			}
		}
		return next;
	}

	/** This position as a number from 0 to 3^disks - 1: disk d's peg is its base-3 digit d. */
	public int state() {
		int state = 0;
		for (int disk = disks - 1; disk >= 0; disk--) {
			state = state * 3 + pegOf[disk];
		}
		return state;
	}

	/** Puts every disk where state (as {@link #state} numbers it) says. */
	public void setState(int state) {
		for (int disk = 0; disk < disks; disk++) {
			pegOf[disk] = state % 3;
			state /= 3;
		}
	}

	/** The position after moving the top disk of from to to (which must be allowed). */
	public int stateAfter(int from, int to) {
		int power = 1;
		for (int disk = top(from); disk > 0; disk--) {
			power *= 3;
		}
		return state() + (to - from) * power;
	}

	/**
	 * Where a position sits on the map of every position, a Sierpinski triangle of side 1 with all disks on the left
	 * peg at the top corner (0.5, 0), on the middle at the bottom left (0, h) and on the right at the bottom right (1, h).
	 * The largest disk's peg picks a third of the triangle, the next disk's a third of that, and so on; inside each
	 * third the other two pegs' corners swap, so positions one move apart are always 1 / (2^disks - 1) apart.
	 */
	public static double[] mapPoint(int state, int disks) {
		double h = Math.sqrt(3) / 2;
		double[] xs = { 0.5, 0, 1 };
		double[] ys = { 0, h, h };
		int power = 1;
		for (int disk = 1; disk < disks; disk++) {
			power *= 3;
		}
		for (int disk = disks - 1; disk >= 0; disk--) {
			int c = state / power % 3;
			power /= 3;
			double f = ((1 << disk) - 1) / (double) ((2 << disk) - 1);
			double[] nx = new double[3];
			double[] ny = new double[3];
			for (int peg = 0; peg < 3; peg++) {
				int toward = peg == c ? c : 3 - c - peg;
				nx[peg] = xs[c] + (xs[toward] - xs[c]) * f;
				ny[peg] = ys[c] + (ys[toward] - ys[c]) * f;
			}
			xs = nx;
			ys = ny;
		}
		// The smallest disk's third has side 0: all three corners are the point.
		return new double[] { xs[0], ys[0] };
	}

	/** Fewest moves left to solve from this position (2^disks - 1 from the start). */
	public int movesLeft() {
		int left = 0;
		int need = goal;
		for (int disk = disks - 1; disk >= 0; disk--) {
			if (pegOf[disk] != need) {
				left += 1 << disk;
				need = 3 - pegOf[disk] - need;
			}
		}
		return left;
	}
}
