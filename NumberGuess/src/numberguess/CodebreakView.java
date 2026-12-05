package numberguess;

import java.awt.BasicStroke;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;

/**
 * Draws Codes: a grid of which digits each of the four places can still hold (lit when some code that still fits has
 * it there), how many codes still fit, and the guesses so far, each with a peg per digit in the right place (green)
 * and in the wrong place (gold), and how many codes fitted after it.
 */
final class CodebreakView {
	private static final int ROW = 21;

	/** The number in the text field, or 0. */
	private int typed;

	void type(int number) {
		typed = number;
	}

	/** The digit grid: four rows (the places) of nine cells (the digits 1 to 9); beside the guesses on a wide board, above them on a narrow one. */
	static Rectangle grid(Rectangle area) {
		boolean wide = area.width >= 500;
		int cell = wide ? 30 : area.width / 9;
		return new Rectangle(area.x, area.y + 28, cell * 9, (wide ? 26 : 22) * Codebreak.LENGTH);
	}

	/** Where the guesses are listed: right of the grid on a wide board, under it in two columns on a narrow one. */
	static Rectangle list(Rectangle area) {
		Rectangle grid = grid(area);
		if (area.width >= 500) {
			int x = grid.x + grid.width + 40;
			return new Rectangle(x, area.y + 4, area.x + area.width - x, area.height - 4);
		}
		int y = grid.y + grid.height + 26;
		return new Rectangle(area.x, y, area.width, area.y + area.height - y);
	}

	/** How many guesses the list has room for, in columns of {@code columnWidth}. */
	static int capacity(Rectangle list, int columnWidth) {
		return Math.max(1, list.width / columnWidth) * Math.max(1, list.height / ROW);
	}

	/** What Enter would do with the typed digits, or why it would not count; null when nothing is typed. */
	static String note(Codebreak code, int typed) {
		if (typed == 0) {
			return null;
		}
		String digits = Integer.toString(typed);
		if (digits.indexOf('0') >= 0) {
			return "Digits 1 to 9 only";
		}
		if (digits.length() > Codebreak.LENGTH) {
			return "Four digits, no more";
		}
		if (digits.length() < Codebreak.LENGTH) {
			int more = Codebreak.LENGTH - digits.length();
			return "Type " + more + " more digit" + (more == 1 ? "" : "s");
		}
		if (!Codebreak.valid(typed)) {
			return "Four different digits";
		}
		if (code.guesses().contains(typed)) {
			return typed + " was guessed already";
		}
		int worst = Codebreak.worst(typed, code.fitting(), Integer.MAX_VALUE);
		return "Enter guesses " + typed + (code.fits(typed) ? ": could be it" : ": can't be it") + ", risks " + Level.commas(worst) + " left";
	}

	/** True when {@link #note} says why Enter would not count. */
	static boolean warns(Codebreak code, int typed) {
		String note = note(code, typed);
		return note != null && !note.startsWith("Enter") && !note.startsWith("Type");
	}

	/** {@code friend}: the guesses a friend cracked this code with (a challenge), or null. */
	void paint(Graphics2D g, Codebreak code, List<Integer> friend, Rectangle area) {
		paintMeter(g, code, friend, area.x);
		Rectangle grid = grid(area);
		paintGuesses(g, code, list(area), area.width >= 500);
		if (code.isOver()) {
			paintHindsight(g, code, friend, new Rectangle(grid.x, grid.y - 22, grid.width, grid.height + 44));
			return;
		}
		String note = code.isOver() ? null : note(code, typed);
		g.setFont(new Font("SansSerif", Font.PLAIN, 11));
		g.setColor(note == null ? Board.SOFT : warns(code, typed) ? Board.WARN : Board.GOLD);
		Board.drawFitted(g, note != null ? note : "What each place can still hold", grid.x, grid.y - 8, area.width);
		String digits = code.isOver() ? Integer.toString(code.code()) : Integer.toString(typed);
		int cellWidth = grid.width / 9, cellHeight = grid.height / Codebreak.LENGTH;
		g.setFont(new Font("SansSerif", Font.BOLD, 14));
		FontMetrics metrics = g.getFontMetrics();
		for (int place = 0; place < Codebreak.LENGTH; place++) {
			int marked = typed == 0 && !code.isOver() || place >= digits.length() ? -1 : digits.charAt(place) - '0';
			for (int d = 1; d <= 9; d++) {
				boolean can = code.canHold(place, d);
				int x = grid.x + (d - 1) * cellWidth, y = grid.y + place * cellHeight;
				// A typed digit this place can no longer hold is only ringed in gold, so it shows as a wasted place.
				boolean filled = d == marked && (can || code.isOver());
				g.setColor(filled ? (code.isOver() ? Board.RIGHT : Board.GOLD) : can ? Board.POSSIBLE_DARK : Board.RULED_OUT);
				g.fillRoundRect(x + 1, y + 1, cellWidth - 2, cellHeight - 2, 6, 6);
				if (d == marked && !filled) {
					g.setColor(Board.GOLD);
					g.drawRoundRect(x + 1, y + 1, cellWidth - 3, cellHeight - 3, 6, 6);
				}
				g.setColor(filled ? Board.BACKGROUND : d == marked ? Board.GOLD : can ? Board.TEXT : Board.DIM);
				String text = Integer.toString(d);
				g.drawString(text, x + (cellWidth - metrics.stringWidth(text)) / 2, y + (cellHeight + metrics.getAscent()) / 2 - 2);
			}
		}
		int left = code.left();
		g.setColor(left == 1 ? Board.GOLD : Board.POSSIBLE);
		g.setFont(new Font("SansSerif", Font.BOLD, 14));
		String count = left == 1 && !code.isFound() ? "Only " + code.fitting().get(0) + " fits" : Level.commas(left) + (left == 1 ? " code fits" : " codes fit");
		g.drawString(count, grid.x, grid.y + grid.height + 18);
	}

	/** After the game, in the grid's place: how many codes fitted after each guess, on a log scale, beside taking the best guess every time (and the friend's path, in a challenge). */
	private static void paintHindsight(Graphics2D g, Codebreak code, List<Integer> friend, Rectangle box) {
		Codebreak best = code.bestPlay();
		List<Codebreak.Coach> reads = new ArrayList<>();
		for (int i = 0; i < code.guesses().size(); i++) {
			reads.add(code.coach(i));
		}
		List<Integer> friendPath = null;
		if (friend != null) {
			Codebreak theirs = new Codebreak(code.code());
			for (int guess : friend) {
				theirs.guess(guess);
			}
			friendPath = theirs.path();
		}
		PathChart.paint(g, box, summary(code, best.guesses().size()), PathChart.counts(reads), reads, code.isFound(), code.path(), best.path(),
				friendPath, Codebreak.ALL.size(), "Best guess");
	}

	/** The line over the chart: your guesses against the best guess every time. */
	static String summary(Codebreak code, int best) {
		int yours = code.guesses().size();
		String takes = "Best guesses crack " + code.code() + " in " + best;
		if (!code.isFound()) {
			return takes + ".";
		}
		if (yours < best) {
			return "Luck beat the best guesses by " + (best - yours) + ".";
		}
		return yours == best ? "Even with the best guesses: " + best + " each." : takes + ", " + (yours - best) + " fewer.";
	}

	/** One dot per guess allowed, the used ones lit (green for the one that cracked it), and a gold ring on the one a friend cracked it on. */
	private static void paintMeter(Graphics2D g, Codebreak code, List<Integer> friend, int x) {
		int used = code.guesses().size(), size = 9, gap = 4;
		for (int i = 0; i < Codebreak.LIMIT; i++) {
			int dotX = x + i * (size + gap);
			g.setColor(i < used ? (code.isFound() && i == used - 1 ? Board.RIGHT : Board.SOFT) : Board.RULED_OUT);
			g.fillOval(dotX, 117, size, size);
			if (i >= used) {
				g.setColor(Board.DIM);
				g.drawOval(dotX, 117, size, size);
			}
			if (friend != null && i == friend.size() - 1) {
				g.setColor(Board.GOLD);
				g.drawOval(dotX - 2, 115, size + 4, size + 4);
			}
		}
	}

	private static void paintGuesses(Graphics2D g, Codebreak code, Rectangle list, boolean wide) {
		List<Integer> guesses = code.guesses();
		int columnWidth = wide ? list.width : list.width / 2;
		int shown = Math.min(guesses.size(), capacity(list, columnWidth));
		int rows = Math.max(1, list.height / ROW);
		int box = 17;
		for (int k = 0; k < shown; k++) {
			int i = guesses.size() - shown + k; // the latest always show
			int x = list.x + k / rows * columnWidth, y = list.y + k % rows * ROW;
			int guess = guesses.get(i), answer = code.answers().get(i);
			boolean found = guess == code.code();
			g.setFont(new Font("SansSerif", Font.BOLD, 13));
			FontMetrics metrics = g.getFontMetrics();
			for (int place = 0; place < Codebreak.LENGTH; place++) {
				int boxX = x + place * (box + 1);
				g.setColor(found ? Board.RIGHT : Board.CARD);
				g.fillRoundRect(boxX, y, box, box + 1, 5, 5);
				g.setColor(found ? Board.BACKGROUND : Board.TEXT);
				String text = Integer.toString(Codebreak.digit(guess, place));
				g.drawString(text, boxX + (box - metrics.stringWidth(text)) / 2, y + 14);
			}
			g.setColor(PathChart.color(code.coach(i)));
			g.fillRect(x, y + box + 1, Codebreak.LENGTH * (box + 1) - 1, 2);
			int pegX = x + Codebreak.LENGTH * (box + 1) + 6;
			for (int p = 0; p < Codebreak.LENGTH; p++) {
				int right = answer / 10, near = answer % 10;
				g.setColor(p < right ? Board.RIGHT : p < right + near ? Board.GOLD : Board.RULED_OUT);
				g.fillOval(pegX + p * 9, y + 5, 7, 7);
			}
			g.setFont(new Font("SansSerif", Font.PLAIN, 11));
			g.setColor(Board.SOFT);
			int after = code.lefts().get(i);
			g.drawString(Level.commas(after) + (columnWidth >= 200 ? " fit" : ""), pegX + Codebreak.LENGTH * 9 + 6, y + 13);
		}
	}
}
