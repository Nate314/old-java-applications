package simplealgorithms;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Toolkit;
import java.awt.event.KeyEvent;

/**
 * Sine and cosine: plots {@link MyMath#estimateSine} or {@link MyMath#estimateCosine} with 1 to 10 Taylor terms
 * against the real curve, the fewer-term sums fading behind. Pointing at the plot picks x; the side lists each term
 * at that x, their sum and its error. It opens on the original program's sin(pi/4) with 4 terms. At x, a ladder of
 * arrows adds the terms one by one (blue up for a plus term, orange down for a minus), climbing to the red sum; a
 * green band shows how far out the sum stays within 0.01 of the curve, and a new term pulls the red curve over.
 * Fold x adds the terms at x folded into -pi/2 to pi/2 instead, the way a math library keeps its series short.
 */
class TaylorPage extends Page {
	private static final int MAX_TERMS = 10;
	private static final int LEFT = 30;
	/** Narrow, the plot takes the lab's width and the terms go under it, in two columns. */
	private static final int TOP = NARROW ? 92 : 74;
	private static final int PLOT_W = NARROW ? 420 : 450;
	private static final int PLOT_H = NARROW ? 240 : 270;
	private static final double X_RANGE = 2 * Math.PI;
	private static final double Y_RANGE = 2;
	static final Color PLUS = new Color(52, 104, 190);
	static final Color MINUS = new Color(222, 126, 36);
	private static final Color BAND = new Color(46, 125, 80, 34);
	private static final Color STRIP = new Color(52, 104, 190, 22);
	/** Ticks a change of terms takes to pull the red curve over (about 300 ms). */
	private static final int MORPH_TICKS = 10;

	private boolean sine = true;
	private int terms = 4;
	private double x = Math.PI / 4;
	private boolean playing;
	private int wait;
	/** The terms the red curve is leaving while a change of terms plays, and how far it has got (1: there). */
	private int from = 4;
	private boolean fromFold;
	private double morph = 1;
	/** Whether the terms are added at x folded into -pi/2 to pi/2 rather than at x itself. */
	private boolean fold;

	private final Button play;
	private final Button which;
	private final Button folding;

	TaylorPage() {
		super("Sine & cosine");
		play = button("Play", ' ', this::togglePlay);
		button("Fewer terms", '-', () -> setTerms(terms - 1));
		button("More terms", '+', () -> setTerms(terms + 1));
		which = button("Cosine", 'c', this::toggle);
		button("x = pi/4", 'p', () -> x = Math.PI / 4);
		folding = button("Fold x", 'f', this::toggleFold);
	}

	private void setTerms(int count) {
		goTo(count);
		playing = false;
		play.label = "Play";
	}

	/** Changes the terms, pulling the red curve over from the old sum unless reduced motion is on. */
	private void goTo(int count) {
		count = Math.max(1, Math.min(MAX_TERMS, count));
		if (count == terms) {
			return;
		}
		from = terms;
		fromFold = fold;
		terms = count;
		startMorph();
	}

	/** Folds x or unfolds it, pulling the red curve over like a change of terms. */
	private void toggleFold() {
		from = terms;
		fromFold = fold;
		fold = !fold;
		folding.label = fold ? "Unfold" : "Fold x";
		startMorph();
	}

	private void startMorph() {
		morph = Boolean.TRUE.equals(Toolkit.getDefaultToolkit().getDesktopProperty("oldjava.reducedMotion")) ? 1 : 0;
	}

	/** The red curve's height at x: the sum of the terms, or on its way there from the old sum. */
	private double shown(double at) {
		double to = approx(at, terms, fold);
		double was = approx(at, from, fromFold);
		return morph >= 1 ? to : was + (to - was) * ease();
	}

	private double ease() {
		return morph * morph * (3 - 2 * morph);
	}

	private void toggle() {
		sine = !sine;
		which.label = sine ? "Cosine" : "Sine";
	}

	private void togglePlay() {
		playing = !playing;
		play.label = playing ? "Pause" : "Play";
		if (playing) {
			goTo(1);
			wait = 0;
		}
	}

	private double estimate(double at, int count) {
		return sine ? MyMath.estimateSine(at, count) : MyMath.estimateCosine(at, count);
	}

	/** The sum of count terms at x, or, folded, at x's folded point with the sign that carries back. */
	double approx(double at, int count, boolean folded) {
		if (!folded) {
			return estimate(at, count);
		}
		double[] f = fold(at, sine);
		return f[1] * estimate(f[0], count);
	}

	/**
	 * Where x folds to in -pi/2 to pi/2, and the sign that carries the value back: the curve repeats every 2pi, and
	 * sin(pi - x) = sin x while cos(pi - x) = -cos x (the same for -pi - x).
	 */
	static double[] fold(double at, boolean sine) {
		double a = at - 2 * Math.PI * Math.floor(at / (2 * Math.PI) + 0.5);
		if (a > Math.PI / 2) {
			return new double[] { Math.PI - a, sine ? 1 : -1 };
		}
		if (a < -Math.PI / 2) {
			return new double[] { -Math.PI - a, sine ? 1 : -1 };
		}
		return new double[] { a, 1 };
	}

	private double exact(double at) {
		return sine ? Math.sin(at) : Math.cos(at);
	}

	@Override
	boolean key(KeyEvent event) {
		if (event.getKeyChar() == '=' || event.getKeyCode() == KeyEvent.VK_UP) {
			setTerms(terms + 1);
		} else if (event.getKeyCode() == KeyEvent.VK_DOWN) {
			setTerms(terms - 1);
		} else if (event.getKeyCode() == KeyEvent.VK_LEFT) {
			x = Math.max(-X_RANGE, x - Math.PI / 32);
		} else if (event.getKeyCode() == KeyEvent.VK_RIGHT) {
			x = Math.min(X_RANGE, x + Math.PI / 32);
		} else {
			return false;
		}
		return true;
	}

	@Override
	void hover(int px, int py) {
		if (px >= LEFT && px <= LEFT + PLOT_W && py >= TOP && py <= TOP + PLOT_H) {
			x = toX(px);
		}
	}

	@Override
	void click(int px, int py) {
		hover(px, py);
	}

	@Override
	boolean tick() {
		boolean moved = morph < 1;
		morph = Math.min(1, morph + 1.0 / MORPH_TICKS);
		if (playing && ++wait >= 25) {
			wait = 0;
			if (terms < MAX_TERMS) {
				goTo(terms + 1);
			} else {
				playing = false;
				play.label = "Play";
			}
			return true;
		}
		return moved;
	}

	private static double toX(int px) {
		return (px - LEFT) * 2 * X_RANGE / PLOT_W - X_RANGE;
	}

	private static double toPx(double at) {
		return LEFT + (at + X_RANGE) * PLOT_W / (2 * X_RANGE);
	}

	private static double toPy(double y) {
		return TOP + PLOT_H / 2.0 - y * PLOT_H / (2 * Y_RANGE);
	}

	@Override
	void paint(Graphics2D g, int w, int h) {
		String name = sine ? "sine" : "cosine";
		text(g, "Taylor series for " + name, TITLE, INK, 20, 32);
		paragraph(g, "MyMath.estimate" + (sine ? "Sine" : "Cosine") + " with " + terms + " term" + (terms == 1 ? "" : "s")
				+ " (red) against the real curve (green). " + (NARROW ? "Tap" : "Point at") + " the plot to pick x.", TEXT, PENCIL, 20, 54, w - 40, 0, 16, 2);
		paintAxes(g);
		if (fold) {
			paintStrip(g);
		}
		paintBand(g);
		for (int count = 1; count < terms; count++) {
			int fade = 40 + 120 * count / terms;
			paintCurve(g, count, new Color(31, 58, 104, fade), 1f);
		}
		paintCurve(g, 0, GREEN, 2f);
		paintCurve(g, -1, RED, 2.5f);
		int px = (int) Math.round(toPx(x));
		g.setColor(PENCIL);
		g.drawLine(px, TOP, px, TOP + PLOT_H);
		double[] folded = fold(x, sine);
		if (fold) {
			paintFold(g, px, folded);
		}
		paintLadder(g, fold ? (int) Math.round(toPx(folded[0])) : px, fold ? folded[0] : x);
		int py = (int) Math.round(toPy(shown(x)));
		if (py >= TOP && py <= TOP + PLOT_H) {
			g.setColor(RED);
			g.fillOval(px - 4, py - 4, 8, 8);
		}
		paintTerms(g, w);
		paintCaption(g, h);
	}

	private void paintAxes(Graphics2D g) {
		g.setColor(new Color(255, 255, 255, 200));
		g.fillRect(LEFT, TOP, PLOT_W, PLOT_H);
		g.setColor(PENCIL);
		g.drawRect(LEFT, TOP, PLOT_W, PLOT_H);
		int zeroY = (int) toPy(0);
		g.drawLine(LEFT, zeroY, LEFT + PLOT_W, zeroY);
		String[] labels = { "-2pi", "-pi", "0", "pi", "2pi" };
		for (int i = 0; i < labels.length; i++) {
			int tx = (int) toPx((i - 2) * Math.PI);
			g.setColor(GRID);
			g.drawLine(tx, TOP, tx, TOP + PLOT_H);
			centered(g, labels[i], SMALL, PENCIL, tx, TOP + PLOT_H + 14);
		}
		for (int y = -1; y <= 1; y += 2) {
			int ty = (int) toPy(y);
			g.setColor(GRID);
			g.drawLine(LEFT, ty, LEFT + PLOT_W, ty);
			text(g, String.valueOf(y), SMALL, PENCIL, LEFT - 6 - width(g, String.valueOf(y), SMALL), ty + 4);
		}
	}

	/** Shades the stretch of x, either side of 0, where the sum stays within 0.01 of the real function. */
	private void paintBand(Graphics2D g) {
		double reach = reach();
		int left = (int) Math.round(toPx(-reach));
		int right = (int) Math.round(toPx(reach));
		g.setColor(BAND);
		g.fillRect(left, TOP + 1, right - left, PLOT_H - 1);
		g.setColor(new Color(46, 125, 80, 120));
		g.drawLine(left, TOP + 1, left, TOP + PLOT_H - 1);
		g.drawLine(right, TOP + 1, right, TOP + PLOT_H - 1);
		String label = "within 0.01";
		if (right - left > width(g, label, SMALL) + 8) {
			centered(g, label, SMALL, GREEN, (left + right) / 2, TOP + 14);
		}
	}

	/** Shades -pi/2 to pi/2, where a folded x lands. */
	private void paintStrip(Graphics2D g) {
		int left = (int) Math.round(toPx(-Math.PI / 2));
		int right = (int) Math.round(toPx(Math.PI / 2));
		g.setColor(STRIP);
		g.fillRect(left, TOP + 1, right - left, PLOT_H - 1);
		centered(g, "folded into here", SMALL, PLUS, (left + right) / 2, TOP + PLOT_H - 6);
	}

	/**
	 * x's folded point x' (a dashed line and a hollow dot on the sum there) and a dashed link from that dot to the red
	 * dot at x, which has the same height, or the opposite one for cosine past pi/2.
	 */
	private void paintFold(Graphics2D g, int px, double[] folded) {
		Graphics2D c = (Graphics2D) g.create();
		c.clipRect(LEFT + 1, TOP + 1, PLOT_W - 1, PLOT_H - 1);
		int fx = (int) Math.round(toPx(folded[0]));
		double sum = estimate(folded[0], terms);
		int fy = (int) Math.round(clamp(toPy(sum)));
		int py = (int) Math.round(clamp(toPy(folded[1] * sum)));
		c.setColor(PLUS);
		c.setStroke(new BasicStroke(1.5f));
		dashed(c, fx, TOP, fx, TOP + PLOT_H);
		dashed(c, fx, fy, px, py);
		c.setStroke(new BasicStroke(2f));
		c.drawOval(fx - 5, fy - 5, 10, 10);
		c.dispose();
		String label = folded[1] < 0 ? "x', times -1" : "x'";
		centered(g, label, SMALL, PLUS, Math.max(LEFT + 30, Math.min(LEFT + PLOT_W - 30, fx)), TOP + 26);
	}

	/** A line in 4 px dashes (the browser's stroke has no dash pattern). */
	private static void dashed(Graphics2D g, int x1, int y1, int x2, int y2) {
		double length = Math.hypot(x2 - x1, y2 - y1);
		for (double d = 0; d < length; d += 8) {
			double e = Math.min(length, d + 4);
			g.drawLine((int) Math.round(x1 + (x2 - x1) * d / length), (int) Math.round(y1 + (y2 - y1) * d / length),
					(int) Math.round(x1 + (x2 - x1) * e / length), (int) Math.round(y1 + (y2 - y1) * e / length));
		}
	}

	/**
	 * The terms at x as a ladder of arrows: each starts where the sum of the ones before it ends, so the rungs climb
	 * and fall onto the sum. It steps away from x toward the middle of the plot, and the newest term grows in while the
	 * red curve is pulled over.
	 */
	private void paintLadder(Graphics2D g, int px, double at) {
		Graphics2D c = (Graphics2D) g.create();
		c.clipRect(LEFT + 1, TOP + 1, PLOT_W - 1, PLOT_H - 1);
		int step = px < LEFT + PLOT_W / 2 ? 7 : -7;
		boolean growing = morph < 1 && terms == from + 1 && fold == fromFold;
		double sum = 0;
		for (int i = 0; i < terms; i++) {
			double next = estimate(at, i + 1);
			if (growing && i == terms - 1) {
				next = sum + (next - sum) * ease();
			}
			int ax = px + step * (i + 1);
			int y1 = (int) Math.round(clamp(toPy(sum)));
			int y2 = (int) Math.round(clamp(toPy(next)));
			c.setColor(new Color(120, 128, 140, 150));
			c.drawLine(ax - step, y1, ax, y1);
			c.setColor(next >= sum ? PLUS : MINUS);
			c.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
			c.drawLine(ax, y1, ax, y2);
			c.setStroke(new BasicStroke(1f));
			if (Math.abs(y2 - y1) >= 6 && y2 > TOP + 1 && y2 < TOP + PLOT_H - 1) {
				int back = y2 > y1 ? -5 : 5;
				c.fillPolygon(new int[] { ax - 4, ax + 4, ax }, new int[] { y2 + back, y2 + back, y2 }, 3);
			}
			sum = next;
		}
		c.dispose();
	}

	/** A plot row kept a little past the plot's edges, so an arrow off the plot still runs to its border. */
	private static double clamp(double py) {
		return Math.max(TOP - 2, Math.min(TOP + PLOT_H + 2, py));
	}

	/** Plots the sum of count terms, the real function for count 0, or the red curve as shown for -1, clipped to the plot. */
	private void paintCurve(Graphics2D g, int count, Color color, float thickness) {
		g.setColor(color);
		g.setStroke(new BasicStroke(thickness, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
		double lastX = 0;
		double lastY = 0;
		for (int px = LEFT; px <= LEFT + PLOT_W; px += 2) {
			double at = toX(px);
			double y = count == 0 ? exact(at) : count < 0 ? shown(at) : approx(at, count, fold);
			if (px > LEFT) {
				segment(g, lastX, lastY, px, y);
			}
			lastX = px;
			lastY = y;
		}
		g.setStroke(new BasicStroke(1f));
	}

	/** Draws the part of the segment from (x1, y1) to (x2, y2), in pixels across and plot units up, inside the plot. */
	private static void segment(Graphics2D g, double x1, double y1, double x2, double y2) {
		double low = Math.max(Math.min(y1, y2), -Y_RANGE);
		double high = Math.min(Math.max(y1, y2), Y_RANGE);
		if (low > high) {
			return;
		}
		double ta = y1 == y2 ? 0 : (low - y1) / (y2 - y1);
		double tb = y1 == y2 ? 1 : (high - y1) / (y2 - y1);
		double t1 = Math.max(0, Math.min(ta, tb));
		double t2 = Math.min(1, Math.max(ta, tb));
		g.drawLine((int) Math.round(x1 + (x2 - x1) * t1), (int) Math.round(toPy(y1 + (y2 - y1) * t1)),
				(int) Math.round(x1 + (x2 - x1) * t2), (int) Math.round(toPy(y1 + (y2 - y1) * t2)));
	}

	private void paintTerms(Graphics2D g, int w) {
		int left = NARROW ? LEFT : LEFT + PLOT_W + 24;
		int y = NARROW ? TOP + PLOT_H + 40 : TOP + 6;
		double[] folded = fold(x, sine);
		double at = fold ? folded[0] : x;
		text(g, (fold ? "at x' = " + number(at, 5) : "at x = " + number(x, 5)), BOLD, fold ? PLUS : INK, left, y);
		y += 22;
		int first = sine ? 1 : 0;
		// Narrow: five terms a column, two columns across.
		int perColumn = NARROW ? 5 : MAX_TERMS;
		int columnW = NARROW ? (w - 20 - left - 24) / 2 : w - 20 - left;
		for (int i = 0; i < terms; i++) {
			int power = 2 * i + first;
			double value = (i % 2 == 0 ? 1 : -1) * MyMath.pow(at, power) / MyMath.factorial(power);
			String term = (i % 2 == 0 ? (i == 0 ? "  " : "+ ") : "- ") + (power == 0 ? "1" : "x^" + power + "/" + power + "!");
			int tx = left + i / perColumn * (columnW + 24);
			int ty = y + i % perColumn * 18;
			text(g, term, CODE, INK, tx, ty);
			String shown = number(value, 4);
			// The value in its arrow's color, so a row and its rung on the plot read together.
			text(g, shown, CODE, value >= 0 ? PLUS : MINUS, tx + columnW - width(g, shown, CODE), ty);
		}
		y += Math.min(terms, perColumn) * 18;
		g.setColor(PENCIL);
		g.drawLine(left, y - 12, w - 20, y - 12);
		y += 4;
		double sum = approx(x, terms, fold);
		double error = Math.abs(sum - exact(x));
		row(g, fold && folded[1] < 0 ? "- sum" : "sum", number(sum, 8), RED, left, w, y);
		row(g, sine ? "sin x" : "cos x", number(exact(x), 8), GREEN, left, w, y + 18);
		row(g, "error", error < 1e-15 ? "0" : number(error, 2), error < 1e-6 ? GREEN : RED, left, w, y + 36);
		String how = !fold ? "The arrows at x add the terms in turn: blue up, orange down, ending on the red dot."
				: (sine ? "sin(pi - x) = sin x" : "cos(pi - x) = -cos x") + " and the curve repeats every 2pi, so the terms are added at x'.";
		paragraph(g, how, SMALL, PENCIL, left, y + 58,
				w - 20 - left, 0, 14, 3);
	}

	private static void row(Graphics2D g, String name, String value, Color color, int left, int w, int y) {
		text(g, name, BOLD, color, left, y);
		text(g, value, CODE_BOLD, color, w - 20 - width(g, value, CODE_BOLD), y);
	}

	private void paintCaption(Graphics2D g, int h) {
		double reach = reach();
		String caption = fold
				? reach >= X_RANGE ? "Folded, " + terms + (terms == 1 ? " term stays" : " terms stay") + " within 0.01 everywhere: the worst error is " + number(worst(), 2) + "."
						: "Folded, x' is never past pi/2, but with " + terms + " term" + (terms == 1 ? "" : "s") + " the worst error is " + number(worst(), 2) + ", over 0.01."
				: Math.abs(x - Math.PI / 4) < 1e-12 && terms == 4
				? "The original program printed this: " + (sine ? "sin" : "cos") + "(pi/4) ~= " + estimate(x, terms)
				: "More terms reach further: with " + terms + ", the sum stays within 0.01 of the curve out to x = "
						+ number(reach, 3) + ".";
		if (NARROW) {
			paragraph(g, caption, BOLD, INK, 20, h - 32, LabPanel.WIDTH - 40, 0, 18, 2);
		} else {
			text(g, caption, BOLD, INK, 20, h - 14);
		}
	}

	/** The largest x from 0 out to which the sum stays within 0.01 of the real function. */
	private double reach() {
		double at = 0;
		while (at < X_RANGE && Math.abs(approx(at + 0.01, terms, fold) - exact(at + 0.01)) < 0.01) {
			at += 0.01;
		}
		return Math.min(at, X_RANGE);
	}

	/** The largest error of the sum anywhere on the plot. */
	private double worst() {
		double worst = 0;
		for (int px = LEFT; px <= LEFT + PLOT_W; px++) {
			worst = Math.max(worst, Math.abs(approx(toX(px), terms, fold) - exact(toX(px))));
		}
		return worst;
	}
}
