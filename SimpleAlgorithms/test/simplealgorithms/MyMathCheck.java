package simplealgorithms;

/** Self-check for the math estimates. Run with java -ea. */
public class MyMathCheck {
	public static void main(String[] args) {
		for (double x = -Math.PI; x <= Math.PI; x += 0.1) {
			check(Math.abs(MyMath.estimateSine(x, 10) - Math.sin(x)) < 1e-7, "sin(" + x + ")");
			check(Math.abs(MyMath.estimateCosine(x, 10) - Math.cos(x)) < 1e-7, "cos(" + x + ")");
		}
		check(Math.abs(MyMath.estimateSine(Math.PI / 4, 4) - Math.sqrt(0.5)) < 1e-6, "sin(pi/4) with 4 terms");
		check(Math.abs(MyMath.estimateCosine(Math.PI / 4, 4) - Math.sqrt(0.5)) < 1e-4, "cos(pi/4) with 4 terms");
		check(Math.abs(MyMath.estimateSquareRoot(42) - Math.sqrt(42)) < 1e-12, "sqrt(42)");
		check(MyMath.squareRootSteps(0).size() == 100, "sqrt(0) stops after 100 guesses");
		java.util.List<Double> steps = MyMath.squareRootSteps(2);
		check(steps.get(0) == 1 && steps.get(1) == 1.5 && Math.abs(steps.get(steps.size() - 1) - Math.sqrt(2)) < 1e-15, "sqrt(2) steps");
		// From any first guess above 0 the averaging settles on the root (the lab lets the visitor pick it; a guess may
		// then bounce between two neighbouring doubles until the 100-guess stop).
		for (double n : new double[] { 2, 42, 0.5, 1000, 123456789 }) {
			for (double start : new double[] { 1e-3, 0.5, 3, 77, 1e6 }) {
				java.util.List<Double> from = MyMath.squareRootSteps(n, start);
				check(from.get(0) == start && Math.abs(from.get(from.size() - 1) - Math.sqrt(n)) < 1e-12 * Math.sqrt(n),
						"sqrt(" + n + ") from " + start);
			}
		}
		check(MyMath.squareRootSteps(42, 1).equals(MyMath.squareRootSteps(42)), "the start of 1 is the author's loop");
		// The Sine & cosine page's Fold x: x lands in -pi/2 to pi/2 with a sign that carries the value back exactly, so the
		// terms there reach everywhere: 3 sine terms and 4 cosine terms stay within 0.01 out to 2pi, 2 and 3 do not.
		double sinWorst2 = 0, sinWorst3 = 0, cosWorst3 = 0, cosWorst4 = 0;
		for (double x = -2 * Math.PI; x <= 2 * Math.PI; x += 0.01) {
			double[] s = TaylorPage.fold(x, true);
			double[] c = TaylorPage.fold(x, false);
			check(Math.abs(s[0]) <= Math.PI / 2 + 1e-12 && s[0] == c[0], "fold(" + x + ") lands in -pi/2 to pi/2");
			check(Math.abs(s[1] * Math.sin(s[0]) - Math.sin(x)) < 1e-12 && Math.abs(c[1] * Math.cos(c[0]) - Math.cos(x)) < 1e-12, "fold(" + x + ") keeps the value");
			sinWorst2 = Math.max(sinWorst2, Math.abs(MyMath.estimateSine(s[0], 2) - Math.sin(x)));
			sinWorst3 = Math.max(sinWorst3, Math.abs(MyMath.estimateSine(s[0], 3) - Math.sin(x)));
			cosWorst3 = Math.max(cosWorst3, Math.abs(c[1] * MyMath.estimateCosine(c[0], 3) - Math.cos(x)));
			cosWorst4 = Math.max(cosWorst4, Math.abs(c[1] * MyMath.estimateCosine(c[0], 4) - Math.cos(x)));
		}
		check(sinWorst2 > 0.01 && sinWorst3 < 0.01 && cosWorst3 > 0.01 && cosWorst4 < 0.01,
				"folded worst errors " + sinWorst2 + ", " + sinWorst3 + ", " + cosWorst3 + ", " + cosWorst4);
		check(MyMath.factorial(5) == 120, "5!");
		check(MyMath.factorial(20) == 2432902008176640000L, "20!");
		check(MyMath.pow(5, 3) == 125, "5^3");
		check(MyMath.divide(4, 2) == 2, "4/2");
		System.out.println("MyMathCheck passed");
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}
}
