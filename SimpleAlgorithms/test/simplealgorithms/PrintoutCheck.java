package simplealgorithms;

import java.util.ArrayList;
import java.util.List;

/**
 * Self-check for the Printout page: with main's own numbers it prints exactly what Main prints, the Hanoi line puts
 * Hanoi.moves first, the numbers stay in their ranges, the green part is right, and cutting lines keeps each run's
 * ends and fits the rows.
 */
public class PrintoutCheck {
	public static void main(String[] args) {
		PrintoutPage page = new PrintoutPage();
		check(texts(page.run()).equals(Main.printout()), "the original numbers print what main prints: " + texts(page.run()));

		page.hanoi = true;
		List<String> withHanoi = texts(page.run());
		List<Hanoi.Move> moves = Hanoi.moves(5);
		check(withHanoi.size() == moves.size() + Main.printout().size(), "the Hanoi line adds 31 moves");
		for (int i = 0; i < moves.size(); i++) {
			check(withHanoi.get(i).equals(moves.get(i).toString()), "move " + i + " comes first, in order");
		}

		page.fact.set(99);
		check(page.fact.value == 25, "factorial's n stops at 25");
		page.fact.set(-4);
		check(page.fact.value == 0, "factorial's n stops at 0");

		// Green digits: sin(pi/4) from 4 terms agrees to 0.707106; 21! overflows a long, so nothing agrees.
		check(PrintoutPage.agree(String.valueOf(MyMath.estimateSine(Math.PI / 4, 4)), String.valueOf(Math.sin(Math.PI / 4))) == 8, "sin(pi/4) agrees to 6 places");
		page.fact.set(21);
		PrintoutPage.Line factorial = find(page.run(), "21! = ");
		check(factorial.real.equals("51090942171709440000") && PrintoutPage.agree(factorial.value, factorial.real) == 0, "21! overflows: " + factorial.value);
		check(PrintoutPage.agree("2.0", "2.0") == 3, "an exact answer is all green");

		// Cutting: 99/1 counts 99 steps; with Hanoi on, both runs are cut to fit, keeping their first and last lines.
		page.over.set(99);
		page.under.set(1);
		List<PrintoutPage.Line> all = page.run();
		for (int rows : new int[] { 12, 20, 40 }) {
			List<PrintoutPage.Line> shown = PrintoutPage.fit(all, rows);
			check(shown.size() == rows, "cut to " + rows + " rows, not " + shown.size());
			check(shown.get(0) == all.get(0) && shown.get(shown.size() - 1) == all.get(all.size() - 1), "the first and last lines stay");
			int cut = 0;
			for (PrintoutPage.Line line : shown) {
				if (line.block == PrintoutPage.Line.CUT) {
					cut += Integer.parseInt(line.text.trim().split(" ")[1]);
				}
			}
			check(shown.size() - countCut(shown) + cut == all.size(), "the ... lines count what they stand for");
		}
		check(PrintoutPage.fit(all, 500).size() == all.size(), "nothing is cut when it all fits");
		System.out.println("PrintoutCheck passed");
	}

	private static int countCut(List<PrintoutPage.Line> lines) {
		int n = 0;
		for (PrintoutPage.Line line : lines) {
			n += line.block == PrintoutPage.Line.CUT ? 1 : 0;
		}
		return n;
	}

	private static PrintoutPage.Line find(List<PrintoutPage.Line> lines, String start) {
		for (PrintoutPage.Line line : lines) {
			if (line.text.startsWith(start)) {
				return line;
			}
		}
		throw new AssertionError("no line starts " + start);
	}

	private static List<String> texts(List<PrintoutPage.Line> lines) {
		List<String> texts = new ArrayList<>();
		for (PrintoutPage.Line line : lines) {
			texts.add(line.text);
		}
		return texts;
	}

	private static void check(boolean ok, String what) {
		if (!ok) {
			throw new AssertionError(what);
		}
	}
}
