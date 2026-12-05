package numberguess;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;

/**
 * Draws Liar: one cell per number from 1 to 100, green where it fits every answer and orange where it fits all but
 * one, every guess in its answer's colour (blue: it is higher, red: lower), the coach's read of the latest guess, and
 * the guesses as chips. When the game ends, the answer that lied turns orange and the line gives way to hindsight.
 */
final class LiarView {
	private static final int LINE_Y = 160, LINE_HEIGHT = 36, CHIPS_Y = 232, HINDSIGHT_HEIGHT = 150;

	private Rectangle line = new Rectangle();
	/** The number under the pointer, or 0. */
	private int hover;
	/** The number in the text field, or 0. */
	private int typed;

	/** The number a click at x, y guesses, or 0 off the line. */
	int numberAt(int x, int y) {
		if (!line.contains(x, y)) {
			return 0;
		}
		return Math.max(1, Math.min(Liar.MAX, 1 + (x - line.x) * Liar.MAX / line.width));
	}

	/** Follows the pointer; true if the number under it changed. */
	boolean hover(Liar liar, int x, int y) {
		int over = liar.isOver() ? 0 : numberAt(x, y);
		boolean changed = over != hover;
		hover = over;
		return changed;
	}

	/** Follows the text field. */
	void type(int number) {
		typed = number;
	}

	int hoverNumber() {
		return hover;
	}

	private int xOf(int n) {
		return line.x + (n - 1) * line.width / Liar.MAX;
	}

	/** The colour of answer {@code i}: blue for higher, red for lower, green for found, orange once it is shown to be the lie. */
	private static Color color(Liar liar, int i) {
		int answer = liar.answers().get(i);
		return liar.isOver() && i == liar.lie() ? Board.ONE_LIE : answer > 0 ? Board.LOW : answer < 0 ? Board.HIGH : Board.RIGHT;
	}

	void paint(Graphics2D g, Liar liar, Rectangle area) {
		line = new Rectangle(area.x, LINE_Y, area.width, LINE_HEIGHT);
		if (liar.isOver()) {
			hover = 0; // the pointer may not have moved since the last guess
		}
		// The pointer wins over the text field; only a number that would count is marked.
		int pointed = hover > 0 ? hover : typed;
		int shown = !liar.isOver() && liar.isPossible(pointed) ? pointed : 0;
		paintMeter(g, liar, area.x);
		if (liar.isOver()) {
			// The line gives way to hindsight, and the chips move down under it.
			paintHindsight(g, liar, new Rectangle(area.x, 134, area.width, HINDSIGHT_HEIGHT));
			paintChips(g, liar, area, 134 + HINDSIGHT_HEIGHT + 10);
			return;
		}
		paintLegend(g, liar, area);
		List<Integer> guesses = liar.guesses();
		g.setColor(Board.CARD);
		g.fillRoundRect(line.x - 2, line.y - 2, line.width + 4, line.height + 4, 8, 8);
		for (int n = 1; n <= Liar.MAX; n++) {
			int index = guesses.indexOf(n);
			Color color = n == shown ? Board.GOLD
					: liar.isOver() && n == liar.number() ? Board.RIGHT
							: index >= 0 ? color(liar, index)
									: liar.isSure(n) ? Board.POSSIBLE_DARK : liar.isPossible(n) ? Board.ONE_LIE_DARK : Board.RULED_OUT;
			g.setColor(color);
			int x0 = xOf(n), x1 = xOf(n + 1);
			g.fillRect(x0 + (x1 - x0 > 3 ? 1 : 0), line.y + (index >= 0 ? 0 : 4), Math.max(1, x1 - x0 - 1), line.height - (index >= 0 ? 0 : 8));
		}
		g.setFont(new Font("SansSerif", Font.PLAIN, 11));
		FontMetrics small = g.getFontMetrics();
		int below = line.y + line.height + 15;
		g.setColor(Board.SOFT);
		g.drawString("1", line.x, below);
		g.drawString("100", line.x + line.width - small.stringWidth("100"), below);
		if (shown > 0 && !liar.isOver()) {
			// What each answer would leave, before the guess is made.
			int[] split = liar.split(shown);
			paintWords(g, new String[] { shown + ": ", "lower leaves " + split[0], ", ", "higher " + split[1] },
					new Color[] { Board.SOFT, Board.HIGH, Board.SOFT, Board.LOW }, below);
		} else if (!liar.isOver()) {
			// Nothing shown with a number pointed at or typed: it is out of range or ruled out.
			String note = pointed == 0 ? null : pointed > Liar.MAX ? Level.commas(pointed) + " is out of range" : pointed + " is ruled out: it would not count";
			int last = liar.guesses().size() - 1;
			if (note == null && last >= 0) {
				// With nothing pointed at, the coach reads the latest guess against my best one.
				g.setColor(PathChart.color(liar.coach(last)));
				String text = coachText(liar, last);
				int ends = small.stringWidth("100") + 8; // clear of the 1 and 100 at the ends
				Board.drawFitted(g, text, line.x + Math.max(ends, (line.width - small.stringWidth(text)) / 2), below, line.width - 2 * ends);
			} else {
				String middle = note != null ? note : "Click a green or orange number";
				g.setColor(note != null ? Board.WARN : Board.SOFT);
				g.drawString(middle, line.x + (line.width - small.stringWidth(middle)) / 2, below);
			}
		}
		if (shown > 0) {
			Board.paintBubble(g, shown, (xOf(shown) + xOf(shown + 1)) / 2, line);
		}
		paintChips(g, liar, area, CHIPS_Y);
	}

	/** The coach's read of guess {@code i} (from 0), with the strikes to go after it and my best guess there. */
	static String coachText(Liar liar, int i) {
		int left = liar.path().get(i + 1);
		int[] best = liar.bestBefore(i);
		String fit = left + (left == 1 ? " strike to go" : " strikes to go");
		switch (liar.coach(i)) {
		case SHARP:
			return "Sharp: " + fit + "; it risked no more than my pick, " + best[0] + ".";
		case LUCKY:
			return "Lucky: " + fit + ", but it risked " + liar.risked(i) + "; " + best[0] + " risked only " + best[1] + ".";
		default:
			return "Costly: " + fit + "; " + best[0] + " risked only " + best[1] + ".";
		}
	}

	/** The line over the chart: your guesses against my plan for the same number and lie, from your first guess. */
	static String summary(Liar liar, int mine) {
		int yours = liar.guesses().size();
		String takes = "My plan finds " + liar.number() + " in " + mine;
		if (!liar.isFound()) {
			return takes + ".";
		}
		if (yours < mine) {
			return "You beat my plan by " + (mine - yours) + ".";
		}
		return yours == mine ? "Even with my plan: " + mine + " each." : takes + ", " + (yours - mine) + " fewer.";
	}

	/** After the game: the strikes to go after each guess, beside my plan's path, with the lie ringed on yours. */
	private static void paintHindsight(Graphics2D g, Liar liar, Rectangle box) {
		Liar plan = liar.bestPlay();
		List<Codebreak.Coach> coach = new ArrayList<>();
		for (int i = 0; i < liar.guesses().size(); i++) {
			coach.add(liar.coach(i));
		}
		PathChart.paint(g, box, summary(liar, plan.guesses().size()), PathChart.counts(coach) + ". " + planLine(plan), coach, liar.isFound(), liar.path(),
				plan.path(), null, 2 * Liar.MAX, "My plan", liar.lie() + 1);
	}

	/** My plan's guesses after your first one, or that it was found at once. */
	static String planLine(Liar plan) {
		List<Integer> guesses = plan.guesses();
		if (guesses.size() == 1) {
			return "Your first guess was it, nothing to plan.";
		}
		StringBuilder line = new StringBuilder("My plan from ").append(guesses.get(0)).append(':');
		for (int guess : guesses.subList(1, guesses.size())) {
			line.append(' ').append(guess);
		}
		return line.toString();
	}

	/** Words in their colours, centred on the line at {@code y}. */
	private void paintWords(Graphics2D g, String[] words, Color[] colors, int y) {
		FontMetrics metrics = g.getFontMetrics();
		int width = 0;
		for (String word : words) {
			width += metrics.stringWidth(word);
		}
		int x = line.x + (line.width - width) / 2;
		for (int i = 0; i < words.length; i++) {
			g.setColor(colors[i]);
			g.drawString(words[i], x, y);
			x += metrics.stringWidth(words[i]);
		}
	}

	/** What each colour means, with the counts, above the line. */
	private void paintLegend(Graphics2D g, Liar liar, Rectangle area) {
		if (liar.isOver()) {
			return;
		}
		int[] left = liar.left();
		g.setFont(new Font("SansSerif", Font.BOLD, 12));
		String[] words = { left[0] + " fit every answer", "   ", left[1] + " all but one" };
		FontMetrics metrics = g.getFontMetrics();
		int x = area.x, y = LINE_Y - 12;
		for (int i = 0; i < words.length; i++) {
			if (i != 1) {
				g.setColor(i == 0 ? Board.POSSIBLE : Board.ONE_LIE);
				g.fillRect(x, y - 9, 10, 10);
				x += 14;
			}
			g.drawString(words[i], x, y);
			x += metrics.stringWidth(words[i]);
		}
	}

	/** Guess dots: grey up to par, orange for the spare ones, like the ranges. */
	private void paintMeter(Graphics2D g, Liar liar, int x) {
		int used = liar.guesses().size(), size = 9, gap = 4;
		for (int i = 0; i < Liar.LIMIT; i++) {
			int dotX = x + i * (size + gap) + (i >= Liar.PAR ? 6 : 0);
			boolean par = i < Liar.PAR;
			g.setColor(i < used ? color(liar, i) : par ? Board.RULED_OUT : Board.CARD);
			g.fillOval(dotX, 117, size, size);
			if (i >= used) {
				g.setColor(par ? Board.DIM : Board.WARN.darker().darker());
				g.drawOval(dotX, 117, size, size);
			}
		}
	}

	private static String label(Liar liar, int i) {
		int answer = liar.answers().get(i);
		String word = answer > 0 ? "higher" : answer < 0 ? "lower" : "found";
		return liar.guesses().get(i) + " " + word + (liar.isOver() && i == liar.lie() ? ": lie!" : "");
	}

	private void paintChips(Graphics2D g, Liar liar, Rectangle area, int top) {
		g.setFont(new Font("SansSerif", Font.BOLD, 12));
		FontMetrics metrics = g.getFontMetrics();
		int count = liar.guesses().size();
		int x = area.x, y = top, height = 22;
		int[] widths = new int[count];
		for (int i = 0; i < count; i++) {
			widths[i] = metrics.stringWidth(label(liar, i)) + 16;
		}
		for (int i = Board.firstChip(widths, area.x, area.x + area.width, (area.y + area.height + 12 - top + 6) / (height + 6)); i < count; i++) {
			if (x + widths[i] > area.x + area.width) {
				x = area.x;
				y += height + 6;
			}
			Color color = color(liar, i);
			boolean lie = liar.isOver() && i == liar.lie();
			g.setColor(lie ? Board.ONE_LIE_DARK : Board.CARD);
			g.fillRoundRect(x, y, widths[i], height, 10, 10);
			g.setColor(lie ? Board.TEXT : color);
			g.drawRoundRect(x, y, widths[i] - 1, height - 1, 10, 10);
			g.drawString(label(liar, i), x + 8, y + 16);
			// The coach's read as a bar along the chip's foot, as Codes and Hot & cold do.
			g.setColor(PathChart.color(liar.coach(i)));
			g.fillRect(x + 6, y + height - 3, widths[i] - 12, 2);
			x += widths[i] + 6;
		}
	}
}
