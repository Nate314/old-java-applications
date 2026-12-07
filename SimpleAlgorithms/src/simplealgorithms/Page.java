package simplealgorithms;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;

/**
 * One page of the Algorithm Lab: it paints its part of the graph-paper window, takes clicks and keys there, and
 * lists the buttons {@link LabPanel} draws along the bottom.
 */
abstract class Page {
	/**
	 * A phone held upright (in the browser): the lab is 480 px wide and taller, and each page stacks its parts instead
	 * of the whole window being shrunk to half. Chosen at start; the desktop (and a headless self-check) is wide.
	 */
	static final boolean NARROW = narrowScreen();

	private static boolean narrowScreen() {
		try {
			// -Dsimplealgorithms.narrow=true shows the phone layout on the desktop.
			return "true".equals(System.getProperty("simplealgorithms.narrow")) || Toolkit.getDefaultToolkit().getScreenSize().width < 600;
		} catch (RuntimeException headless) {
			return false;
		}
	}

	/**
	 * Narrow, the lab's height: the screen's shape at 480 px wide, so a phone taller than 3 by 5 (an installed lab on a
	 * 390 x 800 phone) is filled to its foot instead of leaving a strip under the lab. At least 800, at most 1100.
	 */
	static final int NARROW_HEIGHT = narrowHeight();

	private static int narrowHeight() {
		try {
			// -Dsimplealgorithms.height=955 shows a taller phone's lab on the desktop.
			String asked = System.getProperty("simplealgorithms.height");
			java.awt.Dimension screen = asked != null ? null : Toolkit.getDefaultToolkit().getScreenSize();
			int height = asked != null ? Integer.parseInt(asked) : 480 * screen.height / Math.max(1, screen.width);
			return Math.max(800, Math.min(1100, height));
		} catch (RuntimeException headless) {
			return 800;
		}
	}

	/**
	 * A phone on its side: a screen under 480 px tall and at least half again as wide. The tabs become a column on the
	 * left and the buttons one on the right, so the lab fills the width and its page is drawn larger.
	 */
	static final boolean SIDEWAYS = !NARROW && sidewaysScreen();

	private static boolean sidewaysScreen() {
		// -Dsimplealgorithms.sideways=true shows it on the desktop.
		if ("true".equals(System.getProperty("simplealgorithms.sideways"))) {
			return true;
		}
		try {
			java.awt.Dimension screen = Toolkit.getDefaultToolkit().getScreenSize();
			return screen.height < 480 && screen.width * 2 >= screen.height * 3;
		} catch (RuntimeException headless) {
			return false;
		}
	}

	static final Color PAPER = new Color(251, 248, 240);
	static final Color GRID = new Color(214, 226, 240);
	static final Color INK = new Color(31, 58, 104);
	static final Color PENCIL = new Color(120, 128, 140);
	static final Color RED = new Color(200, 69, 58);
	static final Color GREEN = new Color(46, 125, 80);
	static final Color HIGHLIGHT = new Color(255, 226, 120);

	static final Font TITLE = new Font("Serif", Font.ITALIC | Font.BOLD, 20);
	static final Font TEXT = new Font("SansSerif", Font.PLAIN, 13);
	static final Font BOLD = new Font("SansSerif", Font.BOLD, 13);
	static final Font SMALL = new Font("SansSerif", Font.PLAIN, 11);
	static final Font CODE = new Font("Monospaced", Font.PLAIN, 13);
	static final Font CODE_BOLD = new Font("Monospaced", Font.BOLD, 13);

	/** A button in the bottom bar: its label can change (Play and Pause), and key is its keyboard shortcut. */
	static final class Button {
		String label;
		final char key;
		final Runnable action;
		final Rectangle bounds = new Rectangle();

		Button(String label, char key, Runnable action) {
			this.label = label;
			this.key = key;
			this.action = action;
		}
	}

	final String title;
	final List<Button> buttons = new ArrayList<>();

	Page(String title) {
		this.title = title;
	}

	Button button(String label, char key, Runnable action) {
		Button button = new Button(label, key, action);
		buttons.add(button);
		return button;
	}

	/** Paints the page in a w x h area whose top left is (0, 0). */
	abstract void paint(Graphics2D g, int w, int h);

	/** A click at (x, y) in the page's area. */
	void click(int x, int y) {
	}

	/** The pointer moved to (x, y) with the button held, after a click on the page's area. */
	void drag(int x, int y) {
	}

	/** The button held since a click on the page's area was let go. */
	void release() {
	}

	/** The pointer moved to (x, y) in the page's area, or left it (x and y are -1). */
	void hover(int x, int y) {
	}

	/** A key the bar's buttons did not take. Returns true if the page used it. */
	boolean key(KeyEvent event) {
		return false;
	}

	/** True while the page follows drags on its area (only then does the panel listen for them). */
	boolean drags() {
		return false;
	}

	/** Called about 30 times a second while the page shows. Returns true if it needs a repaint. */
	boolean tick() {
		return false;
	}

	/** The page was hidden by another tab. */
	void hidden() {
	}

	static void text(Graphics2D g, String text, Font font, Color color, int x, int y) {
		g.setFont(font);
		g.setColor(color);
		g.drawString(text, x, y);
	}

	static void centered(Graphics2D g, String text, Font font, Color color, int centerX, int y) {
		g.setFont(font);
		g.setColor(color);
		g.drawString(text, centerX - g.getFontMetrics().stringWidth(text) / 2, y);
	}

	/** Splits text into lines no wider than width, at spaces; the first line is indent narrower. */
	static List<String> wrap(Graphics2D g, String text, Font font, int width, int indent) {
		List<String> lines = new ArrayList<>();
		String line = "";
		for (String word : text.split(" ")) {
			String longer = line.isEmpty() ? word : line + " " + word;
			if (!line.isEmpty() && width(g, longer, font) > width - (lines.isEmpty() ? indent : 0)) {
				lines.add(line);
				line = word;
			} else {
				line = longer;
			}
		}
		if (!line.isEmpty()) {
			lines.add(line);
		}
		return lines;
	}

	/**
	 * Draws text wrapped to width from (x, y), at most maxLines lines lineHeight apart (the last one cut short with
	 * "..."), the first line starting indent further right. Returns the baseline after the last line.
	 */
	static int paragraph(Graphics2D g, String text, Font font, Color color, int x, int y, int width, int indent, int lineHeight, int maxLines) {
		List<String> lines = wrap(g, text, font, width, indent);
		for (int i = 0; i < lines.size() && i < maxLines; i++) {
			String line = lines.get(i);
			if (i == maxLines - 1 && lines.size() > maxLines) {
				while (!line.isEmpty() && width(g, line + "...", font) > width - (i == 0 ? indent : 0)) {
					line = line.substring(0, line.length() - 1);
				}
				line += "...";
			}
			text(g, line, font, color, x + (i == 0 ? indent : 0), y);
			y += lineHeight;
		}
		return y;
	}

	static int width(Graphics2D g, String text, Font font) {
		FontMetrics metrics = g.getFontMetrics(font);
		return metrics.stringWidth(text);
	}

	/** A number with at most the given significant digits, without a trailing ".0". */
	static String number(double value, int digits) {
		if (Double.isNaN(value) || Double.isInfinite(value)) {
			return String.valueOf(value);
		}
		if (value == 0) {
			return "0";
		}
		int magnitude = (int) Math.floor(Math.log10(Math.abs(value)));
		if (magnitude < -4 || magnitude > 14) {
			// Tiny errors and huge sums: Java's own notation, like 1.2E-9.
			double scale = Math.pow(10, digits - 1 - magnitude);
			return String.valueOf(Math.round(value * scale) / scale);
		}
		// Written out by hand, so 617283950 never turns into 6.1728395E8.
		int places = Math.max(0, Math.min(digits - 1 - magnitude, 17 - magnitude));
		long scale = 1;
		for (int i = 0; i < places; i++) {
			scale *= 10;
		}
		long scaled = Math.round(Math.abs(value) * scale);
		String sign = value < 0 && scaled != 0 ? "-" : "";
		String fraction = String.valueOf(scaled % scale + scale).substring(1);
		while (fraction.endsWith("0")) {
			fraction = fraction.substring(0, fraction.length() - 1);
		}
		return sign + scaled / scale + (fraction.isEmpty() ? "" : "." + fraction);
	}
}
