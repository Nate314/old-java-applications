package simplealgorithms;

import static simplealgorithms.LayoutCheck.check;
import static simplealgorithms.LayoutCheck.fits;
import static simplealgorithms.LayoutCheck.key;
import static simplealgorithms.LayoutCheck.show;

import java.awt.Rectangle;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Self-check for a phone on its side. Run with java -ea -Djava.awt.headless=true -Dsimplealgorithms.sideways=true:
 * the tabs are a column on the left and the buttons one on the right, with the page (720 x 390, as on the desktop)
 * between them. A press in a tab's row picks it, a press in the page reaches the page at its own coordinates, a press
 * on a button runs it, and on every page, after LayoutCheck's run of keys, nothing is drawn outside the lab and the
 * buttons sit in the right column without overlapping.
 */
public class SidewaysCheck {
	public static void main(String[] args) throws Exception {
		// The lab's timer keeps the JVM alive, so it exits either way.
		try {
			run();
		} catch (Throwable failure) {
			failure.printStackTrace();
			System.exit(1);
		}
		System.out.println("SidewaysCheck passed");
		System.exit(0);
	}

	private static void run() throws Exception {
		check(Page.SIDEWAYS && !Page.NARROW, "run with -Dsimplealgorithms.sideways=true");
		check(LabPanel.WIDTH == 720 && LabPanel.PAGE_HEIGHT == 390, "the page is the desktop's 720 x 390");
		SortPage sort = new SortPage();
		// Sound off before the panel's timer starts, so the race never opens a synthesizer.
		Field sound = SortPage.class.getDeclaredField("sound");
		sound.setAccessible(true);
		((SortSound) sound.get(sort)).toggle();
		check(!((SortSound) sound.get(sort)).isOn(), "the race is silent");
		Page[] pages = { sort, new HanoiPage(), new RootPage(), new TaylorPage(), new PathPage(), new DividePage(), new WeighPage(), new PrintoutPage() };
		LabPanel lab = new LabPanel(pages);
		int labW = LabPanel.RAIL + LabPanel.WIDTH + LabPanel.SIDE;
		check(lab.getPreferredSize().width == labW && lab.getPreferredSize().height == LabPanel.HEIGHT, "the lab is " + labW + " x " + LabPanel.HEIGHT);
		// About as wide for its height as a phone on its side (800 x 366 under the Menu tab), so it fills one.
		check(labW * 100 / LabPanel.HEIGHT >= 230, "the lab is wide enough to fill a phone on its side");
		lab.setSize(labW, LabPanel.HEIGHT);

		Method press = LabPanel.class.getDeclaredMethod("press", int.class, int.class);
		press.setAccessible(true);
		Field current = LabPanel.class.getDeclaredField("current");
		current.setAccessible(true);
		for (int i = pages.length - 1; i >= 0; i--) {
			for (int y : new int[] { i * LabPanel.HEIGHT / pages.length + 2, (2 * i + 1) * LabPanel.HEIGHT / pages.length / 2, (i + 1) * LabPanel.HEIGHT / pages.length - 2 }) {
				show(lab, i == 0 ? 1 : 0);
				press.invoke(lab, LabPanel.RAIL / 2, y);
				check((int) current.get(lab) == i, "a press at y " + y + " in the left column shows " + pages[i].title);
			}
			fits(lab, pages[i].title);
		}
		for (int i = 0; i < pages.length; i++) {
			show(lab, i);
			for (char key : LayoutCheck.KEYS[i].toCharArray()) {
				key(lab, key);
				fits(lab, pages[i].title + " after " + key);
			}
		}

		// A press on the Sorting race's Draw switch, shifted by the left column, opens Draw: the page gets its own coordinates.
		show(lab, 0);
		Field views = SortPage.class.getDeclaredField("VIEWS");
		views.setAccessible(true);
		Rectangle draw = ((Rectangle[]) views.get(null))[2];
		press.invoke(lab, LabPanel.RAIL + (int) draw.getCenterX(), (int) draw.getCenterY());
		check(sort.drags() && lab.getMouseMotionListeners().length == 2, "Sorting race: a press on Draw, right of the tabs, opens it");
		fits(lab, "Sorting race, Draw");
		// A press on the first button in the right column runs it: Race leaves Draw.
		Rectangle race = sort.buttons.get(0).bounds;
		check(race.x >= labW - LabPanel.SIDE, "the first button is in the right column, at " + race);
		press.invoke(lab, (int) race.getCenterX(), (int) race.getCenterY());
		check(!sort.drags() && lab.getMouseMotionListeners().length == 1, "Sorting race: a press on Race in the right column leaves Draw");
		fits(lab, "Sorting race, racing drawn numbers");
	}
}
