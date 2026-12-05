package simplealgorithms;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The original console program, live: main's calls with their numbers in blue, and the lines they print as a
 * terminal shows them. Drag a number (or pick it and press Less or More) and main runs again; each result's digits
 * that agree with java.lang.Math are green. The commented-out Hanoi line can be switched on.
 */
class PrintoutPage extends Page {
	/** A number in main's code the visitor can change, from min to max, one step per px of drag. */
	static final class Chip {
		final String name;
		final int original;
		final int min;
		final int max;
		final int px;
		final String about;
		int value;
		final Rectangle bounds = new Rectangle();

		Chip(String name, int original, int min, int max, int px, String about) {
			this.name = name;
			this.original = original;
			this.min = min;
			this.max = max;
			this.px = px;
			this.about = about;
			value = original;
		}

		/** Sets the value, kept from min to max; true if it changed. */
		boolean set(int to) {
			int old = value;
			value = Math.max(min, Math.min(max, to));
			return value != old;
		}
	}

	/** A printed line: real is java.lang.Math's answer for a result line (null for others), block groups lines that may be cut short. */
	static final class Line {
		static final int OTHER = 0, HANOI = 1, STEPS = 2, CUT = 3;
		final String text;
		final String value;
		final String real;
		final int block;

		Line(String text, String value, String real, int block) {
			this.text = text;
			this.value = value;
			this.real = real;
			this.block = block;
		}
	}

	final Chip disks = new Chip("disks", 5, 1, 6, 16, "How many disks Hanoi.solve moves: 2^n - 1 lines. Tap // to run the line, as main's author once did.");
	final Chip root = new Chip("n", 42, 0, 999, 3, "The number estimateSquareRoot averages its way to the root of. At 0 it never settles and stops after 100 guesses.");
	final Chip sinOver = new Chip("x = pi / this", 4, 1, 12, 14, "x is pi divided by this. Far from 0 (pi / 1) the same few terms fall well short.");
	final Chip sinTerms = new Chip("terms", 4, 1, 10, 14, "How many Taylor terms estimateSine adds. Each one adds correct digits.");
	final Chip cosOver = new Chip("x = pi / this", 4, 1, 12, 14, "x is pi divided by this. Far from 0 (pi / 1) the same few terms fall well short.");
	final Chip cosTerms = new Chip("terms", 4, 1, 10, 14, "How many Taylor terms estimateCosine adds. Each one adds correct digits.");
	final Chip fact = new Chip("n", 5, 0, 25, 12, "n! is kept in a long, which holds up to 20!. From 21 on it overflows and the digits go wrong.");
	final Chip base = new Chip("base", 5, 0, 20, 12, "The number pow multiplies by itself.");
	final Chip exponent = new Chip("exponent", 3, 0, 20, 12, "How many times pow multiplies: a loop of exactly this many steps, so its answers are exact.");
	final Chip over = new Chip("a", 4, 1, 99, 6, "What divide divides. It counts its guess up by 1 past a / b, then by 0.1, then by 0.01, printing each guess.");
	final Chip under = new Chip("b", 2, 1, 12, 14, "What divide divides by. A b that does not go evenly shows tenths that do not add up exactly in a double.");
	final Chip[] chips = { disks, root, sinOver, sinTerms, cosOver, cosTerms, fact, base, exponent, over, under };

	/** True once the Hanoi line is uncommented. */
	boolean hanoi;
	private Chip picked = root;
	private Chip held;
	private int holdX;
	private int holdValue;
	private final Rectangle comment = new Rectangle();
	private List<Line> lines = run();
	/** Lines new since the last run, lit for a moment. */
	private Set<String> fresh = new HashSet<>();
	private float flash;

	PrintoutPage() {
		super("Printout");
		button("Less", '-', () -> change(-1));
		button("More", '+', () -> change(1));
		button("Uncomment Hanoi", 'h', this::toggleHanoi);
		button("Original", 'r', () -> {
			for (Chip chip : chips) {
				chip.set(chip.original);
			}
			rerun();
		});
	}

	/** What main prints with the numbers as they stand, in order: Hanoi's moves (if on), then the original lines. */
	List<Line> run() {
		List<Line> out = new ArrayList<>();
		if (hanoi) {
			for (Hanoi.Move move : Hanoi.moves(disks.value)) {
				out.add(new Line(move.toString(), null, null, Line.HANOI));
			}
		}
		double x = Math.PI / sinOver.value;
		double cx = Math.PI / cosOver.value;
		result(out, "sqrt(" + root.value + ") ~= ", String.valueOf(MyMath.estimateSquareRoot(root.value)), String.valueOf(Math.sqrt(root.value)));
		result(out, "sin(pi/" + sinOver.value + ") ~= ", String.valueOf(MyMath.estimateSine(x, sinTerms.value)), String.valueOf(Math.sin(x)));
		result(out, "cos(pi/" + cosOver.value + ") ~= ", String.valueOf(MyMath.estimateCosine(cx, cosTerms.value)), String.valueOf(Math.cos(cx)));
		BigInteger exact = BigInteger.ONE;
		for (int i = 2; i <= fact.value; i++) {
			exact = exact.multiply(BigInteger.valueOf(i));
		}
		result(out, fact.value + "! = ", String.valueOf(MyMath.factorial(fact.value)), exact.toString());
		result(out, base.value + "^" + exponent.value + " = ", String.valueOf(MyMath.pow(base.value, exponent.value)),
				String.valueOf(Math.pow(base.value, exponent.value)));
		double quotient = MyMath.divide(over.value, under.value, step -> out.add(new Line(step, null, null, Line.STEPS)));
		result(out, over.value + "/" + under.value + " = ", String.valueOf(quotient), String.valueOf((double) over.value / under.value));
		return out;
	}

	private static void result(List<Line> out, String label, String value, String real) {
		out.add(new Line(label + value, value, real, Line.OTHER));
	}

	/** How many leading characters of value agree with real (Math's answer): the green part. */
	static int agree(String value, String real) {
		int i = 0;
		while (i < value.length() && i < real.length() && value.charAt(i) == real.charAt(i)) {
			i++;
		}
		return i;
	}

	/**
	 * The lines cut to rows: while too many, the middle of the longest run of Hanoi moves or division steps gives way
	 * to one "..." line, keeping that run's first and last lines.
	 */
	static List<Line> fit(List<Line> all, int rows) {
		List<Line> shown = new ArrayList<>(all);
		while (shown.size() > rows) {
			int[] count = new int[Line.CUT + 1];
			for (Line line : shown) {
				count[line.block]++;
			}
			int block = count[Line.HANOI] >= count[Line.STEPS] ? Line.HANOI : Line.STEPS;
			if (count[block] < 3) {
				break;
			}
			int cut = Math.min(shown.size() - rows + 1, count[block] - 2);
			int first = 0;
			while (shown.get(first).block != block) {
				first++;
			}
			int start = first + (count[block] - cut) / 2;
			shown.subList(start, start + cut).clear();
			shown.add(start, new Line("  ... " + cut + " more lines", null, null, Line.CUT));
		}
		return shown;
	}

	private void rerun() {
		Set<String> before = new HashSet<>();
		for (Line line : lines) {
			before.add(line.text);
		}
		lines = run();
		fresh = new HashSet<>();
		for (Line line : lines) {
			if (!before.contains(line.text)) {
				fresh.add(line.text);
			}
		}
		flash = fresh.isEmpty() ? 0 : 1;
	}

	private void toggleHanoi() {
		hanoi = !hanoi;
		buttons.get(2).label = hanoi ? "Comment out Hanoi" : "Uncomment Hanoi";
		rerun();
	}

	private void change(int by) {
		if (picked.set(picked.value + by)) {
			rerun();
		}
	}

	@Override
	void click(int x, int y) {
		if (comment.contains(x, y)) {
			toggleHanoi();
			return;
		}
		for (Chip chip : chips) {
			if (chip.bounds.contains(x, y)) {
				picked = chip;
				held = chip;
				holdX = x;
				holdValue = chip.value;
			}
		}
	}

	@Override
	void drag(int x, int y) {
		if (held != null && held.set(holdValue + (x - holdX) / held.px)) {
			rerun();
		}
	}

	@Override
	void release() {
		held = null;
	}

	@Override
	boolean drags() {
		return true;
	}

	@Override
	boolean key(KeyEvent event) {
		switch (event.getKeyCode()) {
		case KeyEvent.VK_LEFT:
			change(-1);
			return true;
		case KeyEvent.VK_RIGHT:
			change(1);
			return true;
		case KeyEvent.VK_UP:
		case KeyEvent.VK_DOWN:
			// Up and Down pick the number before or after.
			int i = java.util.Arrays.asList(chips).indexOf(picked) + (event.getKeyCode() == KeyEvent.VK_UP ? -1 : 1);
			picked = chips[(i + chips.length) % chips.length];
			return true;
		default:
			if (event.getKeyChar() == '=') {
				change(1);
				return true;
			}
			return false;
		}
	}

	@Override
	boolean tick() {
		if (flash <= 0) {
			return false;
		}
		flash = Math.max(0, flash - 0.05f);
		return true;
	}

	@Override
	void hidden() {
		held = null;
	}

	/** main's calls, one row each: text runs and the chips that sit between them. */
	private Object[][] code() {
		return new Object[][] {
				{ "new Hanoi().solve(", disks, ", true);" },
				{ "estimateSquareRoot(", root, ");" },
				{ "estimateSine(Math.PI / ", sinOver, ", ", sinTerms, ");" },
				{ "estimateCosine(Math.PI / ", cosOver, ", ", cosTerms, ");" },
				{ "factorial(", fact, ");" },
				{ "pow(", base, ", ", exponent, ");" },
				{ "divide(", over, ", ", under, ");" } };
	}

	@Override
	void paint(Graphics2D g, int w, int h) {
		text(g, "What the original program prints", TITLE, INK, 20, 32);
		int top = paragraph(g, "Drag a blue number in main left or right, or tap it and press Less or More: main runs again and prints anew.",
				TEXT, PENCIL, 20, 54, w - 40, 0, 16, 2) - 8;
		int rowHeight = NARROW ? 28 : SIDEWAYS ? 24 : 22;
		Object[][] code = code();
		int cardWidth = NARROW ? w - 40 : 296;
		int cardHeight = (code.length + 2) * rowHeight + 12;
		g.setColor(Color.WHITE);
		g.fillRoundRect(20, top, cardWidth, cardHeight, 12, 12);
		g.setColor(GRID);
		g.drawRoundRect(20, top, cardWidth, cardHeight, 12, 12);
		text(g, "main(String[] args) {", CODE, PENCIL, 30, top + 6 + rowHeight / 2 + 5);
		for (int row = 0; row < code.length; row++) {
			int rowTop = top + 6 + (row + 1) * rowHeight;
			int baseline = rowTop + rowHeight / 2 + 5;
			int x = 44;
			boolean off = row == 0 && !hanoi;
			if (row == 0) {
				int commentWidth = width(g, "// ", CODE_BOLD);
				comment.setBounds(x - 10, rowTop, commentWidth + 14, rowHeight);
				if (off) {
					text(g, "//", CODE_BOLD, GREEN, x, baseline);
					x += commentWidth;
				}
			}
			for (Object part : code[row]) {
				if (part instanceof Chip) {
					Chip chip = (Chip) part;
					String value = String.valueOf(chip.value);
					int chipWidth = width(g, value, CODE_BOLD);
					chip.bounds.setBounds(x - 6, rowTop, chipWidth + 12, rowHeight);
					g.setColor(chip == picked ? HIGHLIGHT : new Color(226, 236, 250));
					g.fillRoundRect(x - 3, rowTop + 3, chipWidth + 6, rowHeight - 6, 8, 8);
					text(g, value, CODE_BOLD, new Color(36, 92, 190), x, baseline);
					g.drawLine(x, baseline + 2, x + chipWidth, baseline + 2);
					x += chipWidth;
				} else {
					text(g, (String) part, CODE, off ? GREEN : INK, x, baseline);
					x += width(g, (String) part, CODE);
				}
			}
		}
		text(g, "}", CODE, PENCIL, 30, top + 6 + (code.length + 1) * rowHeight + rowHeight / 2 + 5);
		paragraph(g, picked.name + " = " + picked.value + " (" + picked.min + " to " + picked.max + "). " + picked.about,
				TEXT, PENCIL, 20, top + cardHeight + 20, cardWidth, 0, 16, NARROW ? 3 : 4);

		// The terminal: right of the code when wide, under it on a phone.
		int left = NARROW ? 20 : 20 + cardWidth + 16;
		// Narrow, the terminal stays put whichever number's note (up to three lines) is above it.
		int termTop = NARROW ? top + cardHeight + 62 : top;
		int termWidth = w - 20 - left;
		g.setColor(new Color(24, 28, 36));
		g.fillRoundRect(left, termTop, termWidth, h - termTop - 12, 12, 12);
		int rows = Math.max(1, (h - termTop - 12 - 40) / 17);
		List<Line> shown = fit(lines, rows);
		for (int i = 0; i < shown.size() && i < rows; i++) {
			Line line = shown.get(i);
			int y = termTop + 22 + i * 17;
			if (flash > 0 && fresh.contains(line.text)) {
				g.setColor(new Color(255, 226, 120, Math.round(70 * flash)));
				g.fillRect(left + 6, y - 13, termWidth - 12, 17);
			}
			int x = left + 14;
			if (line.real == null) {
				text(g, line.text, CODE, line.block == Line.CUT ? new Color(120, 130, 145) : new Color(190, 198, 210), x, y);
				continue;
			}
			String label = line.text.substring(0, line.text.length() - line.value.length());
			text(g, label, CODE_BOLD, new Color(190, 198, 210), x, y);
			x += width(g, label, CODE_BOLD);
			int good = agree(line.value, line.real);
			text(g, line.value.substring(0, good), CODE_BOLD, new Color(140, 220, 150), x, y);
			text(g, line.value.substring(good), CODE_BOLD, new Color(240, 150, 120), x + width(g, line.value.substring(0, good), CODE_BOLD), y);
		}
		text(g, "Green: digits that agree with java.lang.Math", SMALL, new Color(140, 150, 165), left + 14, h - 22);
	}
}
