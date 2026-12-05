package numberguess;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.List;

/**
 * The hindsight chart Codes and Hot & cold share: how many were still left after each of your guesses, on a log scale,
 * each point in its coach read's colour, beside a plan's path for the same secret. Liar rings the step its lie came at.
 */
final class PathChart {
	private PathChart() {
	}

	static Color color(Codebreak.Coach coach) {
		return coach == Codebreak.Coach.SHARP ? Board.POSSIBLE : coach == Codebreak.Coach.LUCKY ? Board.GOLD : Board.WARN;
	}

	/** "5 sharp, 1 lucky, 2 costly". */
	static String counts(List<Codebreak.Coach> reads) {
		int[] counts = new int[3];
		for (Codebreak.Coach read : reads) {
			counts[read.ordinal()]++;
		}
		return counts[0] + " sharp, " + counts[1] + " lucky, " + counts[2] + " costly";
	}

	/**
	 * {@code yours}, {@code theirs} and {@code friend} (a challenger's, in gold, or null) count what was left before the
	 * first guess and after each one, out of {@code all}; {@code reads} has one read per guess of yours.
	 */
	static void paint(Graphics2D g, Rectangle box, String summary, String detail, List<Codebreak.Coach> reads, boolean found, List<Integer> yours,
			List<Integer> theirs, List<Integer> friend, int all, String theirName) {
		paint(g, box, summary, detail, reads, found, yours, theirs, friend, all, theirName, 0);
	}

	/** As above, with an orange ring on your point after guess {@code ring} (from 1), or none for 0. */
	static void paint(Graphics2D g, Rectangle box, String summary, String detail, List<Codebreak.Coach> reads, boolean found, List<Integer> yours,
			List<Integer> theirs, List<Integer> friend, int all, String theirName, int ring) {
		g.setColor(Board.CARD);
		g.fillRoundRect(box.x, box.y, box.width, box.height, 10, 10);
		g.setFont(new Font("SansSerif", Font.BOLD, 13));
		g.setColor(Board.TEXT);
		Board.drawFitted(g, summary, box.x + 10, box.y + 18, box.width - 20);
		g.setFont(new Font("SansSerif", Font.PLAIN, 11));
		g.setColor(Board.SOFT);
		Board.drawFitted(g, detail, box.x + 10, box.y + 33, box.width - 20);
		FontMetrics metrics = g.getFontMetrics();
		String top = Level.commas(all);
		Rectangle plot = new Rectangle(box.x + 18 + metrics.stringWidth(top), box.y + 46, 0, box.height - 70);
		plot.width = box.x + box.width - 14 - plot.x;
		g.drawString(top, plot.x - 6 - metrics.stringWidth(top), plot.y + 4);
		g.drawString("0", plot.x - 6 - metrics.stringWidth("0"), plot.y + plot.height + 4);
		g.setColor(Board.RULED_OUT);
		g.drawLine(plot.x, plot.y + plot.height, plot.x + plot.width, plot.y + plot.height);
		int steps = Math.max(1, Math.max(Math.max(yours.size(), theirs.size()), friend != null ? friend.size() : 0) - 1);
		g.setStroke(new BasicStroke(2f));
		paintPath(g, theirs, plot, steps, all, Board.DIM);
		if (friend != null) {
			paintPath(g, friend, plot, steps, all, Board.GOLD);
		}
		g.setStroke(new BasicStroke(3f));
		paintPath(g, yours, plot, steps, all, Board.POSSIBLE);
		g.setStroke(new BasicStroke(1f));
		for (int i = 0; i <= steps; i++) {
			int x = plot.x + plot.width * i / steps;
			if (i < theirs.size()) {
				g.setColor(Board.DIM);
				g.fillOval(x - 3, yOn(plot, theirs.get(i), all) - 3, 7, 7);
			}
			if (friend != null && i < friend.size()) {
				g.setColor(Board.GOLD);
				g.drawOval(x - 4, yOn(plot, friend.get(i), all) - 4, 8, 8);
			}
			if (i < yours.size()) {
				boolean missed = i == yours.size() - 1 && !found;
				g.setColor(i == 0 ? Board.POSSIBLE : missed ? Board.HIGH : color(reads.get(i - 1)));
				g.fillOval(x - 5, yOn(plot, yours.get(i), all) - 5, 11, 11);
				if (i == ring && i > 0) {
					g.setColor(Board.ONE_LIE);
					g.setStroke(new BasicStroke(2f));
					g.drawOval(x - 9, yOn(plot, yours.get(i), all) - 9, 18, 18);
					g.setStroke(new BasicStroke(1f));
				}
			}
		}
		// The key, under the plot at the right.
		int keyX = box.x + box.width - 14 - 68 - metrics.stringWidth(theirName), keyY = box.y + box.height - 8;
		g.setColor(Board.POSSIBLE);
		g.fillRoundRect(keyX, keyY - 4, 16, 4, 3, 3);
		g.setColor(Board.SOFT);
		g.drawString("You", keyX + 20, keyY);
		g.setColor(Board.DIM);
		g.fillRoundRect(keyX + 48, keyY - 4, 16, 4, 3, 3);
		g.setColor(Board.SOFT);
		g.drawString(theirName, keyX + 68, keyY);
		if (friend != null) {
			int friendX = keyX - 24 - metrics.stringWidth("Friend") - 10;
			g.setColor(Board.GOLD);
			g.fillRoundRect(friendX, keyY - 4, 16, 4, 3, 3);
			g.setColor(Board.SOFT);
			g.drawString("Friend", friendX + 20, keyY);
		}
	}

	/** {@code left} of {@code all} on a log scale: all of them at the top, none at the bottom. */
	private static int yOn(Rectangle plot, int left, int all) {
		return (int) Math.round(plot.y + plot.height * (1 - Math.log(left + 1) / Math.log(all + 1.0)));
	}

	private static void paintPath(Graphics2D g, List<Integer> left, Rectangle plot, int steps, int all, Color color) {
		g.setColor(color);
		for (int i = 1; i < left.size(); i++) {
			g.drawLine(plot.x + plot.width * (i - 1) / steps, yOn(plot, left.get(i - 1), all), plot.x + plot.width * i / steps, yOn(plot, left.get(i), all));
		}
	}
}
