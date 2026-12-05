package numberguess;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Codes: crack a hidden code of four different digits from 1 to 9 (the old pencil game bulls and cows). Each guess is
 * a code too, and the answer counts its digits in the right place and those in the code but in the wrong place. Every
 * code that would have given the same answers still fits; the board shows how many, and which digits each place can
 * still hold.
 */
final class Codebreak {
	static final int LENGTH = 4, LIMIT = 10;
	/** Every code: four different digits from 1 to 9 (3,024 of them). */
	private static final int[] PLACES = { 1000, 100, 10, 1 };
	static final List<Integer> ALL = all();

	enum Read {
		/** Not four different digits from 1 to 9: not counted. */
		BAD,
		/** Guessed before: not counted. */
		REPEAT, SCORED, FOUND
	}

	private final int code;
	private final List<Integer> guesses = new ArrayList<>();
	/** Each guess's answer as right * 10 + wrong place. */
	private final List<Integer> answers = new ArrayList<>();
	/** How many codes still fitted after each guess. */
	private final List<Integer> lefts = new ArrayList<>();
	private List<Integer> left = ALL;

	Codebreak(Random random) {
		this(ALL.get(random.nextInt(ALL.size())));
	}

	Codebreak(int code) {
		this.code = code;
	}

	private static List<Integer> all() {
		List<Integer> codes = new ArrayList<>();
		for (int n = 1234; n <= 9876; n++) {
			if (valid(n)) {
				codes.add(n);
			}
		}
		return Collections.unmodifiableList(codes);
	}

	/** True for four different digits from 1 to 9. */
	static boolean valid(int n) {
		if (n < 1000 || n > 9999) {
			return false;
		}
		int seen = 0;
		for (int i = 0; i < LENGTH; i++, n /= 10) {
			int bit = 1 << (n % 10);
			if (n % 10 == 0 || (seen & bit) != 0) {
				return false;
			}
			seen |= bit;
		}
		return true;
	}

	/** The digit of {@code n} at {@code place}, 0 for the leftmost. */
	static int digit(int n, int place) {
		return n / PLACES[place] % 10;
	}

	/** The answer {@code code} gives to {@code guess}: right place * 10 + wrong place. */
	static int answer(int code, int guess) {
		int right = 0, common = 0;
		for (int i = 0; i < LENGTH; i++) {
			int d = digit(guess, i);
			if (digit(code, i) == d) {
				right++;
			}
			for (int j = 0; j < LENGTH; j++) {
				if (digit(code, j) == d) {
					common++;
				}
			}
		}
		return right * 10 + common - right;
	}

	Read guess(int guess) {
		if (!valid(guess)) {
			return Read.BAD;
		}
		if (guesses.contains(guess)) {
			return Read.REPEAT;
		}
		int answer = answer(code, guess);
		guesses.add(guess);
		answers.add(answer);
		List<Integer> fit = new ArrayList<>();
		for (int each : left) {
			if (answer(each, guess) == answer) {
				fit.add(each);
			}
		}
		left = fit;
		lefts.add(left.size());
		return guess == code ? Read.FOUND : Read.SCORED;
	}

	/** True when {@code n} could still be the code. */
	boolean fits(int n) {
		return left.contains(n);
	}

	/** True when some code that still fits has {@code digit} at {@code place}. */
	boolean canHold(int place, int digit) {
		for (int each : left) {
			if (digit(each, place) == digit) {
				return true;
			}
		}
		return false;
	}

	int code() {
		return code;
	}

	List<Integer> guesses() {
		return guesses;
	}

	List<Integer> answers() {
		return answers;
	}

	List<Integer> lefts() {
		return lefts;
	}

	int left() {
		return left.size();
	}

	/** The codes that still fit (a list kept by the game: do not change it). */
	List<Integer> fitting() {
		return left;
	}

	boolean isFound() {
		return guesses.contains(code);
	}

	boolean isOver() {
		return isFound() || guesses.size() >= LIMIT;
	}

	int guessesLeft() {
		return LIMIT - guesses.size();
	}
}
