package numberguess;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Liar: find a number from 1 to {@link #MAX} from higher and lower, but one of the computer's answers is a lie (one of
 * its first {@link #LIE_BY}, unless the number is found first). "That's it" is never a lie, so a wrong guess is out for
 * good, and a number is only ruled out once it breaks two answers: green numbers fit every answer, orange ones all but
 * one.
 */
public final class Liar {
	public static final int MAX = 100;
	/** The most guesses {@link #bestGuess()} ever needs, for any number and any lie (the self-check plays them all). */
	public static final int PAR = 11;
	public static final int LIMIT = PAR + 4;
	/** The lie is one of the first this many answers. */
	static final int LIE_BY = 6;

	public enum Read {
		HIGHER, LOWER, FOUND, OUT_OF_RANGE, RULED_OUT, OVER
	}

	private final int number;
	/** The index of the answer that lies. */
	private final int lieAt;
	private final List<Integer> guesses = new ArrayList<>();
	/** Each answer as given: 1 higher, -1 lower, 0 found. */
	private final List<Integer> answers = new ArrayList<>();
	/** How many answers each number breaks (index 1 to MAX). */
	private final int[] broken = new int[MAX + 1];

	public Liar(Random random) {
		this(random.nextInt(MAX) + 1, random.nextInt(LIE_BY));
	}

	/** A game with a known number and lie, for the self-check. */
	Liar(int number, int lieAt) {
		this.number = number;
		this.lieAt = lieAt;
	}

	public Read guess(int guess) {
		if (isOver()) {
			return Read.OVER;
		}
		if (guess < 1 || guess > MAX) {
			return Read.OUT_OF_RANGE;
		}
		if (!isPossible(guess)) {
			return Read.RULED_OUT;
		}
		guesses.add(guess);
		if (guess == number) {
			answers.add(0);
			return Read.FOUND;
		}
		int truth = Integer.compare(number, guess);
		int answer = answers.size() == lieAt ? -truth : truth;
		answers.add(answer);
		for (int n = 1; n <= MAX; n++) {
			broken[n] += Integer.compare(n, guess) == answer ? 0 : 1;
		}
		return answer > 0 ? Read.HIGHER : Read.LOWER;
	}

	/** True if {@code n} breaks at most one answer and has not been guessed (once found, only the number). */
	public boolean isPossible(int n) {
		return isFound() ? n == number : n >= 1 && n <= MAX && broken[n] <= 1 && !guesses.contains(n);
	}

	/** True if {@code n} is possible and fits every answer, so no lie is needed to explain it. */
	public boolean isSure(int n) {
		return isPossible(n) && broken[n] == 0;
	}

	/** How many possible numbers fit every answer ([0]) and all but one ([1]). */
	public int[] left() {
		int[] left = new int[2];
		for (int n = 1; n <= MAX; n++) {
			if (isPossible(n)) {
				left[broken[n]]++;
			}
		}
		return left;
	}

	/** How many numbers each answer to {@code guess} would leave possible: lower ([0]) and higher ([1]). */
	public int[] split(int guess) {
		int[] parts = new int[2];
		for (int n = 1; n <= MAX; n++) {
			if (n != guess && isPossible(n)) {
				parts[n < guess ? 0 : 1]++;
				// The other answer keeps it too, if it is still allowed one broken answer.
				parts[n < guess ? 1 : 0] += broken[n] == 0 ? 1 : 0;
			}
		}
		return parts;
	}

	/**
	 * The guess that leaves the least work after the worse answer (Berlekamp's volume, as You pick's liar uses): with
	 * {@code q} questions to go, a number that may still be lied about weighs {@code q + 1}, one that may not weighs 1.
	 */
	public int bestGuess() {
		int questions = 0;
		while (volume(0, 0, questions) > 1L << questions) {
			questions++;
		}
		int best = 0;
		long bestWorst = Long.MAX_VALUE;
		for (int g = 1; g <= MAX; g++) {
			if (isPossible(g)) {
				long worst = Math.max(volume(g, -1, questions - 1), volume(g, 1, questions - 1));
				if (worst < bestWorst) {
					bestWorst = worst;
					best = g;
				}
			}
		}
		return best;
	}

	private long volume(int g, int answer, int questions) {
		long volume = 0;
		for (int n = 1; n <= MAX; n++) {
			if (n != g && isPossible(n)) {
				int b = broken[n] + (answer != 0 && Integer.compare(n, g) != answer ? 1 : 0);
				volume += b == 0 ? questions + 1 : b == 1 ? 1 : 0;
			}
		}
		return volume;
	}

	/** The index of the answer that was the lie, or -1 if the number was found before it. */
	public int lie() {
		return lieAt < answers.size() && answers.get(lieAt) != 0 ? lieAt : -1;
	}

	/** The secret number; only shown once the game is over. */
	public int number() {
		return number;
	}

	public List<Integer> guesses() {
		return Collections.unmodifiableList(guesses);
	}

	public List<Integer> answers() {
		return Collections.unmodifiableList(answers);
	}

	public int guessesLeft() {
		return LIMIT - guesses.size();
	}

	public boolean isFound() {
		return !answers.isEmpty() && answers.get(answers.size() - 1) == 0;
	}

	public boolean isOver() {
		return isFound() || guessesLeft() <= 0;
	}
}
