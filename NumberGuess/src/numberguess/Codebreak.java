package numberguess;

import java.util.ArrayList;
import java.util.Arrays;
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
	/** Each number's digits, a nibble per place, and a bit per digit it holds: what {@link #answer} compares. */
	private static final int[] PACKED = new int[10000], DIGITS = new int[10000];
	static {
		for (int n = 0; n < 10000; n++) {
			for (int place = 0; place < LENGTH; place++) {
				PACKED[n] |= digit(n, place) << 4 * place;
				DIGITS[n] |= 1 << digit(n, place);
			}
		}
	}
	static final List<Integer> ALL = all();

	enum Read {
		/** Not four different digits from 1 to 9: not counted. */
		BAD,
		/** Guessed before: not counted. */
		REPEAT, SCORED, FOUND
	}

	/** A guess read against the best one. SHARP: no guess could promise fewer codes left. LUCKY: it could have left more, but left no more than the best would promise. COSTLY: it left more. */
	enum Coach {
		SHARP, LUCKY, COSTLY
	}

	private final int code;
	private final List<Integer> guesses = new ArrayList<>();
	/** Each guess's answer as right * 10 + wrong place. */
	private final List<Integer> answers = new ArrayList<>();
	/** How many codes still fitted after each guess. */
	private final List<Integer> lefts = new ArrayList<>();
	private List<Integer> left = ALL;
	/** The codes that fitted before each guess, and the best guess for them once worked out. */
	private final List<List<Integer>> befores = new ArrayList<>();
	private final List<int[]> bests = new ArrayList<>();
	private Codebreak bestPlay;
	/** I crack yours: the guess waiting for your answer, or 0. */
	private int ask;

	Codebreak(Random random) {
		this(ALL.get(random.nextInt(ALL.size())));
	}

	Codebreak(int code) {
		this.code = code;
	}

	/** I crack yours: a code you keep in your head (never told), which the computer cracks from your answers, from a random first guess. */
	static Codebreak yours(Random random) {
		Codebreak yours = new Codebreak(0);
		yours.ask = ALL.get(random.nextInt(ALL.size()));
		return yours;
	}

	/** True when the code is yours to answer for, and the computer guesses. */
	boolean isYours() {
		return code == 0;
	}

	/** I crack yours: the guess waiting for an answer, or 0 once it is over. */
	int ask() {
		return ask;
	}

	/** I crack yours: your answer (right place * 10 + wrong place) to the guess asked; the next guess is the best one for what still fits. */
	Read answerAsked(int answer) {
		Read read = score(ask, answer);
		ask = isOver() ? 0 : bestBefore(guesses.size())[0];
		return read;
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
		int same = PACKED[code] ^ PACKED[guess], right = 0;
		for (int shift = 0; shift < 4 * LENGTH; shift += 4) {
			if ((same >> shift & 15) == 0) {
				right++;
			}
		}
		return right * 10 + Integer.bitCount(DIGITS[code] & DIGITS[guess]) - right;
	}

	/** The most of {@code codes} that {@code guess} can leave to find (cracking it leaves none), over every answer it could get; it stops counting once that passes {@code cap}. */
	static int worst(int guess, List<Integer> codes, int cap) {
		int[] counts = new int[41];
		int worst = 0;
		for (int each : codes) {
			if (each == guess) {
				continue;
			}
			int count = ++counts[answer(each, guess)];
			if (count > worst) {
				worst = count;
				if (worst > cap) {
					break;
				}
			}
		}
		return worst;
	}

	/** The guess whose worst answer leaves the fewest of {@code codes}, preferring one of them (it could be the code): {guess, that worst}. */
	static int[] best(List<Integer> codes) {
		if (codes.size() == ALL.size()) {
			// Any first guess is 1234 with its digits renamed and places swapped, so all are as good.
			return new int[] { 1234, worst(1234, ALL, Integer.MAX_VALUE) };
		}
		int[] best = { 0, Integer.MAX_VALUE };
		for (List<Integer> from : Arrays.asList(codes, ALL)) {
			for (int guess : from) {
				int worst = worst(guess, codes, best[1] - 1);
				if (worst < best[1]) {
					best = new int[] { guess, worst };
				}
			}
		}
		return best;
	}

	/** The best guess before guess {@code i} (from 0; the next guess too) and the most codes it could leave. */
	int[] bestBefore(int i) {
		while (bests.size() <= i) {
			bests.add(best(bests.size() < befores.size() ? befores.get(bests.size()) : left));
		}
		return bests.get(i);
	}

	/** The codes that fitted before guess {@code i} (from 0). */
	List<Integer> before(int i) {
		return befores.get(i);
	}

	/** Guess {@code i} (from 0) read against the best guess. */
	Coach coach(int i) {
		int best = bestBefore(i)[1];
		if (worst(guesses.get(i), befores.get(i), best) == best) {
			return Coach.SHARP;
		}
		return path().get(i + 1) <= best ? Coach.LUCKY : Coach.COSTLY;
	}

	/** This code cracked by taking the best guess every time. */
	Codebreak bestPlay() {
		if (bestPlay == null) {
			bestPlay = new Codebreak(code);
			while (!bestPlay.isFound()) {
				int[] best = best(bestPlay.left);
				bestPlay.guess(best[0]);
				bestPlay.bests.add(best);
			}
		}
		return bestPlay;
	}

	/** How many codes fitted before the first guess and after each one, with 0 once it is cracked. */
	List<Integer> path() {
		List<Integer> path = new ArrayList<>(lefts);
		path.add(0, ALL.size());
		if (isFound()) {
			path.set(path.size() - 1, 0);
		}
		return path;
	}

	Read guess(int guess) {
		if (!valid(guess)) {
			return Read.BAD;
		}
		if (guesses.contains(guess)) {
			return Read.REPEAT;
		}
		return score(guess, answer(code, guess));
	}

	/** Records {@code guess} (a valid code not guessed before) with the answer it got, and keeps the codes that would give it. */
	private Read score(int guess, int answer) {
		guesses.add(guess);
		answers.add(answer);
		befores.add(left);
		List<Integer> fit = new ArrayList<>();
		for (int each : left) {
			if (answer(each, guess) == answer) {
				fit.add(each);
			}
		}
		left = fit;
		lefts.add(left.size());
		return answer == LENGTH * 10 ? Read.FOUND : Read.SCORED;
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
		return !answers.isEmpty() && answers.get(answers.size() - 1) == LENGTH * 10;
	}

	/** I crack yours: no code gives every answer, so one was counted wrong. */
	boolean isCaught() {
		return left.isEmpty();
	}

	boolean isOver() {
		return isFound() || isCaught() || guesses.size() >= LIMIT;
	}

	int guessesLeft() {
		return LIMIT - guesses.size();
	}
}
