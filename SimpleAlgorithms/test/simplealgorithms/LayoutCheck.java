package simplealgorithms;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Self-check for the phone layout. Run with java -ea -Djava.awt.headless=true -Dsimplealgorithms.narrow=true: the
 * lab is 480 x 800 (or the height asked for), every tab can be picked by a click in its row, and on every page, in several states, nothing is
 * drawn outside the lab and the bar's buttons fit inside it without overlapping. Only the pages that take drags
 * (Hanoi, Square root, Pathfinding, Prints, Draw) listen for them, and the Sorting race's Code view opens from its part
 * of the switch and follows the sort whose row is pressed, so on the others a swipe over an embedded lab scrolls the page around it.
 */
public class LayoutCheck {
	private static final int SENTINEL = new Color(255, 0, 255).getRGB();
	/** Keys each page takes, a few presses each, checked after every press. */
	static final String[] KEYS = { "svsvbbbnoooodbbbbno dvcssbbcvcdc", "s-------++++++++ssbrm-------s+++++++ssbm", "nnnnnsss", "c++++++cpf--c+++f", "mamaaaaxs", "csssssssssscnnnnn", "?   w++++    v?                  wv", "h++++++--r" };

	public static void main(String[] args) throws Exception {
		// The lab's timer keeps the JVM alive, so it exits either way.
		try {
			run();
		} catch (Throwable failure) {
			failure.printStackTrace();
			System.exit(1);
		}
		System.out.println("LayoutCheck passed");
		System.exit(0);
	}

	private static void run() throws Exception {
		check(Page.NARROW, "run with -Dsimplealgorithms.narrow=true");
		// -Dsimplealgorithms.height=1000 (as the README runs it) checks a tall phone's lab, whose pages place their parts lower.
		int height = Integer.getInteger("simplealgorithms.height", 800);
		check(LabPanel.WIDTH == 480 && LabPanel.HEIGHT == height && LabPanel.TALLER == height - 800, "the narrow lab is 480 x " + height);
		SortPage sort = new SortPage();
		// Sound off before the panel's timer starts, so the race never opens a synthesizer.
		Field sound = SortPage.class.getDeclaredField("sound");
		sound.setAccessible(true);
		((SortSound) sound.get(sort)).toggle();
		check(!((SortSound) sound.get(sort)).isOn(), "the race is silent");
		Page[] pages = { sort, new HanoiPage(), new RootPage(), new TaylorPage(), new PathPage(), new DividePage(), new WeighPage(), new PrintoutPage() };
		LabPanel lab = new LabPanel(pages);
		lab.setSize(LabPanel.WIDTH, LabPanel.HEIGHT);

		Method press = LabPanel.class.getDeclaredMethod("press", int.class, int.class);
		press.setAccessible(true);
		Method tabX = LabPanel.class.getDeclaredMethod("tabX", int.class, int.class);
		tabX.setAccessible(true);
		Field current = LabPanel.class.getDeclaredField("current");
		current.setAccessible(true);
		// Two rows of four tabs, each picked by a click on its middle.
		for (int i = pages.length - 1; i >= 0; i--) {
			int left = (int) tabX.invoke(lab, i, LabPanel.WIDTH);
			int right = i % 4 == 3 ? LabPanel.WIDTH : (int) tabX.invoke(lab, i + 1, LabPanel.WIDTH);
			press.invoke(lab, (left + right) / 2, i / 4 * 36 + 18);
			check((int) current.get(lab) == i, "a click on tab " + pages[i].title + " shows it");
			fits(lab, pages[i].title);
			check((lab.getMouseMotionListeners().length == 2) == (pages[i] instanceof PathPage || pages[i] instanceof HanoiPage || pages[i] instanceof RootPage || pages[i] instanceof PrintoutPage),
					pages[i].title + ": listens for drags only if it takes them");
		}

		// Other states: KEYS, checked after every press.
		for (int i = 0; i < pages.length; i++) {
			show(lab, i);
			for (char key : KEYS[i].toCharArray()) {
				key(lab, key);
				fits(lab, pages[i].title + " after " + key);
				if (pages[i] == sort) {
					check((lab.getMouseMotionListeners().length == 2) == sort.drags(), "Sorting race: listens for drags only in Prints and Draw");
				}
			}
		}
		// Sorting race, Draw: a press on its part of the switch opens it, a drag across the bars (and past their
		// box) draws, the forecast fits, and Race runs the drawn numbers with the drag listener off again.
		show(lab, 0);
		press.invoke(lab, 276, 72 + 27);
		check(sort.drags() && lab.getMouseMotionListeners().length == 2, "Sorting race: a press on Draw opens it");
		fits(lab, "Sorting race, Draw");
		press.invoke(lab, 30, 72 + 200);
		for (int[] to : new int[][] { { 240, 400 }, { 600, 100 }, { -50, 900 } }) {
			sort.drag(to[0], to[1]);
			fits(lab, "Sorting race, drawn to " + to[0]);
		}
		sort.release();
		key(lab, ' ');
		check(!sort.drags() && lab.getMouseMotionListeners().length == 1, "Sorting race: Race leaves Draw");
		fits(lab, "Sorting race, racing drawn numbers");
		// Sorting race, Code: a press on its part of the switch opens it without the drag listener, it fits while
		// stepping, and each sort's row in its list is where a press follows that sort.
		press.invoke(lab, 328, 72 + 27);
		Field code = SortPage.class.getDeclaredField("code");
		code.setAccessible(true);
		check((boolean) code.get(sort) && !sort.drags() && lab.getMouseMotionListeners().length == 1, "Sorting race: a press on Code opens it");
		for (char key : "sssss".toCharArray()) {
			key(lab, key);
			fits(lab, "Sorting race, Code after " + key);
		}
		Method laneAt = SortPage.class.getDeclaredMethod("laneAt", int.class, int.class);
		laneAt.setAccessible(true);
		Method chip = SortPage.class.getDeclaredMethod("chip", int.class, int.class);
		chip.setAccessible(true);
		for (int i = 0; i < Sorts.NAMES.length; i++) {
			Rectangle row = (Rectangle) chip.invoke(null, i, LabPanel.PAGE_HEIGHT);
			check((int) laneAt.invoke(sort, (int) row.getCenterX(), (int) row.getCenterY()) == i, "Sorting race, Code: the row of " + Sorts.NAMES[i]);
		}
		// Sine & cosine: a new term pulls the red curve over in a few ticks, fitting all the way, then the page rests.
		show(lab, 3);
		TaylorPage taylor = (TaylorPage) pages[3];
		key(lab, '+');
		int ticks = 0;
		while (taylor.tick()) {
			fits(lab, "Sine & cosine, tick " + ++ticks + " of a new term");
		}
		// The lab's own timer ticks the page too, so this loop sees only some of the ticks.
		check(ticks >= 1 && ticks <= 12, "Sine & cosine: a new term plays for a few ticks, not " + ticks);
		// Square root: drag a side out to each end of its reach and let go; the picture stays inside the lab.
		show(lab, 2);
		RootPage root = (RootPage) pages[2];
		for (int x : new int[] { 470, 240, 10, 300 }) {
			press.invoke(lab, 240 + 40, 72 + 214);
			root.drag(x, 214);
			fits(lab, "Square root, dragged to " + x);
			root.release();
			fits(lab, "Square root, let go at " + x);
		}
		// Pathfinding, All five: on the example map the race fits as it plays, lists all five at the goal, and a press
		// on a map follows that search.
		show(lab, 4);
		PathPage path = (PathPage) pages[4];
		Field algorithm = PathPage.class.getDeclaredField("algorithm");
		algorithm.setAccessible(true);
		key(lab, 'x');
		for (int i = 0; i < 6 && (int) algorithm.get(path) != Paths.NAMES.length; i++) {
			key(lab, 'a');
		}
		check((int) algorithm.get(path) == Paths.NAMES.length, "Pathfinding: A reaches All five");
		for (int tick = 0; path.tick(); tick++) {
			if (tick % 25 == 0) {
				fits(lab, "Pathfinding, All five, tick " + tick);
			}
		}
		Method finishers = PathPage.class.getDeclaredMethod("finishers");
		finishers.setAccessible(true);
		check(((java.util.List<?>) finishers.invoke(path)).size() == Paths.NAMES.length, "Pathfinding, All five: all five reach the goal");
		fits(lab, "Pathfinding, All five, done");
		Method tileX = PathPage.class.getDeclaredMethod("tileX", int.class);
		tileX.setAccessible(true);
		Method tileY = PathPage.class.getDeclaredMethod("tileY", int.class);
		tileY.setAccessible(true);
		press.invoke(lab, (int) tileX.invoke(null, Paths.DIJKSTRA) + 50, 72 + (int) tileY.invoke(null, Paths.DIJKSTRA) + 50);
		check((int) algorithm.get(path) == Paths.DIJKSTRA, "Pathfinding, All five: a press on Dijkstra's map follows it");
		// Weigh until sorted: the results list fits too.
		show(lab, 6);
		for (int i = 0; i < 25; i++) {
			key(lab, ' ');
		}
		fits(lab, "Weigh, sorted");
	}

	static void show(LabPanel lab, int index) throws Exception {
		Method show = LabPanel.class.getDeclaredMethod("show", int.class);
		show.setAccessible(true);
		show.invoke(lab, index);
	}

	static void key(LabPanel lab, char c) throws Exception {
		Method m = LabPanel.class.getDeclaredMethod("keyPressed", KeyEvent.class);
		m.setAccessible(true);
		int code = c == ' ' ? KeyEvent.VK_SPACE : c == '-' ? KeyEvent.VK_MINUS : KeyEvent.getExtendedKeyCodeForChar(c);
		m.invoke(lab, new KeyEvent(lab, KeyEvent.KEY_PRESSED, 0, 0, code, c));
	}

	/**
	 * Paints the lab on a bigger sheet: nothing may land outside it, and the bar's buttons sit in the bar (the right
	 * column on a phone on its side), apart.
	 */
	static void fits(LabPanel lab, String what) throws Exception {
		int labW = LabPanel.RAIL + LabPanel.WIDTH + LabPanel.SIDE;
		BufferedImage image = new BufferedImage(labW + 200, LabPanel.HEIGHT + 100, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		g.setColor(new Color(SENTINEL));
		g.fillRect(0, 0, image.getWidth(), image.getHeight());
		// paintComponent itself, unclipped (paint would clip to the lab and hide anything drawn past it).
		lab.paintComponent(g);
		g.dispose();
		for (int x = 0; x < image.getWidth(); x++) {
			for (int y = 0; y < image.getHeight(); y++) {
				// The graph paper's lines end on the edge pixel itself (cut off on screen), so the check starts one past it.
				if (x > labW || y > LabPanel.HEIGHT) {
					check(image.getRGB(x, y) == SENTINEL, what + ": drawn outside the lab at " + x + ", " + y);
				}
			}
		}
		Field field = LabPanel.class.getDeclaredField("pages");
		field.setAccessible(true);
		Field current = LabPanel.class.getDeclaredField("current");
		current.setAccessible(true);
		Page page = ((Page[]) field.get(lab))[(int) current.get(lab)];
		for (Page.Button button : page.buttons) {
			Rectangle r = button.bounds;
			Rectangle bar = Page.SIDEWAYS ? new Rectangle(labW - LabPanel.SIDE, 0, LabPanel.SIDE, LabPanel.HEIGHT) : new Rectangle(0, LabPanel.HEIGHT - LabPanel.BAR, labW, LabPanel.BAR);
			check(r.x >= bar.x + 8 && r.x + r.width <= bar.x + bar.width - 8 && r.y >= bar.y && r.y + r.height <= bar.y + bar.height,
					what + ": button " + button.label + " in the bar, at " + r);
			for (Page.Button other : page.buttons) {
				check(other == button || !other.bounds.intersects(r), what + ": " + button.label + " and " + other.label + " apart");
			}
		}
	}

	static void check(boolean ok, String what) {
		if (!ok) {
			throw new AssertionError(what);
		}
	}
}
