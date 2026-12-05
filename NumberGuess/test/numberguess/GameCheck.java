package numberguess;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.Writer;
import java.util.List;
import java.util.Random;

/** Self-check for the ranges, games, You pick, the Magic cards and saved records. Run with java -ea. */
public class GameCheck {
	public static void main(String[] args) throws IOException {
		int[] pars = { 4, 7, 10, 14, 20 };
		for (Level level : Level.values()) {
			check(level.par() == pars[level.ordinal()], level + " par");
			check(level.starsFor(level.par()) == 3 && level.starsFor(level.par() + 2) == 2
					&& level.starsFor(level.limit()) == 1 && level.starsFor(level.limit() + 1) == 0, level + " stars");
			// Guessing the middle always finds the number within par.
			Random random = new Random(level.ordinal());
			for (int i = 0; i < 2000; i++) {
				Game game = new Game(level, random);
				check(game.number() >= 1 && game.number() <= level.max(), "number in range");
				while (!game.isOver()) {
					game.guess((game.low() + game.high()) / 2);
				}
				check(game.isFound() && game.getGuesses() <= level.par() && game.stars() == 3, level + " halving wins at par");
			}
			for (int number : new int[] { 1, level.max() }) {
				Game game = new Game(level, number);
				while (!game.isOver()) {
					game.guess((game.low() + game.high()) / 2);
				}
				check(game.isFound() && game.getGuesses() <= level.par(), level + " finds " + number);
			}
		}
		check(Level.commas(1000000).equals("1,000,000") && Level.commas(100).equals("100") && Level.commas(1000).equals("1,000"), "commas");
		check(Level.THOUSAND.label().equals("1-1,000"), "label");

		// Board size: wide on a roomy screen, narrow and as tall as fits on an upright phone (short ones too), wide again when too short.
		java.awt.Dimension wide = new java.awt.Dimension(Board.WIDTH, Board.HEIGHT);
		check(Board.boardSize(1280, 720).equals(wide), "wide board");
		check(Board.boardSize(400, 735).equals(new java.awt.Dimension(376, 506)), "tall phone board");
		check(Board.boardSize(375, 495).equals(new java.awt.Dimension(351, 415)), "short phone board");
		check(Board.boardSize(320, 480).equals(new java.awt.Dimension(340, Board.NARROW_MIN_HEIGHT)), "shortest phone board");
		check(Board.boardSize(375, 470).equals(wide) && Board.boardSize(660, 400).equals(wide), "too short for narrow");
		// The number pad: under the narrow board where the screen has room for both, the board giving up height for it before the pad goes.
		check(Board.padFits(400, 735) && Board.padFits(390, 800) && !Board.padFits(1280, 720) && !Board.padFits(375, 495), "pad on an upright phone only");
		check(Board.boardSize(390, 660).equals(new java.awt.Dimension(366, 660 - 80 - Board.PAD_HEIGHT)), "board makes room for the pad");
		check(Board.padFits(360, 592) && Board.boardSize(360, 592).height == Board.NARROW_MIN_HEIGHT && !Board.padFits(360, 591)
				&& Board.boardSize(360, 591).height == 506, "pad goes when the board would be too short");
		// Chips: all of them when they fit, else the latest ones (three of 44 px make a row of 150 px).
		int[] chips = { 44, 44, 44, 44, 44, 44, 44 };
		check(Board.firstChip(chips, 0, 150, 3) == 0 && Board.firstChip(chips, 0, 150, 2) == 1 && Board.firstChip(chips, 0, 150, 1) == 4, "latest chips stay");
		check(Board.firstChip(new int[0], 0, 150, 1) == 0, "no chips");
		// The zoomed line: settled on 21-49, each of the 29 numbers owns its slice; mid-zoom (still showing 1-100) a click lands on what is left.
		java.awt.Rectangle line = new java.awt.Rectangle(20, 0, 290, 36);
		for (int n = 21; n <= 49; n++) {
			check(Board.numberOn(20 + (n - 21) * 10, line, 20, 49, 21, 49) == n && Board.numberOn(29 + (n - 21) * 10, line, 20, 49, 21, 49) == n, "zoomed line slice " + n);
		}
		check(Board.numberOn(20, line, 0, 100, 21, 49) == 21 && Board.numberOn(309, line, 0, 100, 21, 49) == 49
				&& Board.numberOn(20 + 29 * 29 / 10 + 1, line, 0, 100, 21, 49) == 30, "mid-zoom clicks stay in what is left");

		Game game = new Game(Level.HUNDRED, 40);
		check(game.guess(0) == Game.Verdict.OUT_OF_RANGE && game.guess(101) == Game.Verdict.OUT_OF_RANGE, "out of range");
		check(game.getGuesses() == 0, "out of range not counted");
		check(game.guess(50) == Game.Verdict.TOO_HIGH && game.high() == 49 && game.low() == 1, "too high narrows");
		check(game.guess(20) == Game.Verdict.TOO_LOW && game.low() == 21, "too low narrows");
		check(game.guess(60) == Game.Verdict.RULED_OUT && game.guess(20) == Game.Verdict.RULED_OUT, "ruled out");
		check(game.getGuesses() == 2 && game.guessesLeft() == Level.HUNDRED.limit() - 2, "ruled out not counted");
		check(game.guess(40) == Game.Verdict.CORRECT && game.isOver() && game.stars() == 3, "correct");
		check(game.guess(41) == Game.Verdict.OVER, "over");

		// Running out of guesses gives the number away.
		game = new Game(Level.TEN, 10);
		for (int i = 1; i <= Level.TEN.limit(); i++) {
			check(game.guess(i) == Game.Verdict.TOO_LOW, "walking up");
		}
		check(game.isOver() && !game.isFound() && game.stars() == 0, "out of guesses");

		// Hindsight: middle guesses are halved, off-middle ones lucky or costly by what they left.
		check(Hindsight.read(1, 100, 50, 7) == Hindsight.Read.HALVED && Hindsight.read(1, 100, 51, 7) == Hindsight.Read.HALVED, "both middles halve");
		check(Hindsight.read(1, 100, 10, 7) == Hindsight.Read.LUCKY && Hindsight.read(1, 100, 10, 60) == Hindsight.Read.COSTLY, "lucky or costly");
		check(Hindsight.read(1, 100, 7, 7) == Hindsight.Read.LUCKY && Hindsight.read(5, 5, 5, 5) == Hindsight.Read.HALVED, "hits");
		check(Hindsight.left(Level.HUNDRED, 40, java.util.Arrays.asList(50, 20, 40)).equals(java.util.Arrays.asList(100L, 49L, 29L, 0L)), "left after each guess");
		check(Hindsight.reads(Level.HUNDRED, 40, java.util.Arrays.asList(50, 20)).equals(java.util.Arrays.asList(Hindsight.Read.HALVED, Hindsight.Read.COSTLY)), "reads");
		for (Level level : Level.values()) {
			for (int number : new int[] { 1, level.max() / 3, level.max() }) {
				java.util.List<Integer> halving = Hindsight.halving(level, number);
				check(halving.size() <= level.par() && halving.get(halving.size() - 1) == number, level + " halving path finds " + number);
				check(!Hindsight.reads(level, number, halving).contains(Hindsight.Read.COSTLY), "halving is never costly");
			}
		}

		// You pick: the computer finds every number within par, and catches answers that contradict.
		for (int number = 1; number <= MindReader.MAX; number++) {
			MindReader reader = new MindReader();
			while (!reader.isOver()) {
				if (reader.guess() < number) {
					reader.higher();
				} else if (reader.guess() > number) {
					reader.lower();
				} else {
					reader.correct();
				}
			}
			check(reader.isFound() && reader.guess() == number && reader.guesses().size() <= MindReader.par(), "reads " + number);
		}
		MindReader reader = new MindReader();
		check(reader.guess() == 50, "first guess");
		reader.higher();
		check(reader.low() == 51 && reader.guess() == 75, "higher");
		while (!reader.isOver()) {
			reader.lower();
		}
		check(reader.isCaught() && reader.low() == 51 && reader.high() == 50, "caught");
		int asked = reader.guesses().size();
		reader.higher();
		check(reader.guesses().size() == asked, "no more guesses once caught");
		reader = new MindReader();
		while (!reader.isOver()) {
			reader.higher();
		}
		check(reader.isCaught() && reader.low() == MindReader.MAX + 1, "higher than 100");

		// Lie once: every number is found within LIAR_PAR, honest or with a lie at any one answer, and the lie is named.
		int most = 0;
		for (int number = 1; number <= MindReader.MAX; number++) {
			for (int lieAt = -1; lieAt < MindReader.LIAR_PAR; lieAt++) {
				for (int falseWay = -1; falseWay <= 1; falseWay += 2) {
					reader = new MindReader(1);
					while (!reader.isOver() && reader.guesses().size() <= MindReader.LIAR_PAR) {
						int truth = Integer.compare(number, reader.guess());
						int said = reader.guesses().size() - 1 == lieAt ? (truth == 0 ? falseWay : -truth) : truth;
						if (said > 0) {
							reader.higher();
						} else if (said < 0) {
							reader.lower();
						} else {
							reader.correct();
						}
					}
					boolean lied = lieAt >= 0 && lieAt < reader.answers().size();
					check(reader.isFound() && reader.guess() == number && reader.guesses().size() <= MindReader.LIAR_PAR, "liar " + number + " lie at " + lieAt);
					check(reader.lie() == (lied ? lieAt : -1), "names the lie for " + number + " at " + lieAt);
					most = Math.max(most, reader.guesses().size());
				}
			}
		}
		check(most == MindReader.LIAR_PAR, "liar par is tight: " + most);
		reader = new MindReader(1);
		reader.higher();
		reader.lower();
		check(!reader.isCaught() && reader.isPossible(50) == (reader.broken(50) <= 1), "one lie keeps numbers");
		while (!reader.isOver()) {
			reader.higher();
			reader.lower();
		}
		check(reader.isCaught() && !reader.isFound(), "two lies caught");

		// Magic: six cards of 32, each card's smallest number is its key, and honest answers add up to the number.
		Random shuffle = new Random(7);
		for (int number = 0; number <= MagicCards.MAX; number++) {
			MagicCards cards = new MagicCards(shuffle);
			int keys = 0;
			for (int i = 0; i < MagicCards.CARDS; i++) {
				check(cards.numbers(i).size() == 32 && java.util.Collections.min(cards.numbers(i)) == cards.key(i), "card " + i);
				keys |= cards.key(i);
				check(cards.current() == i && cards.answer(i) == null, "asks in order");
				cards.answer(cards.numbers(i).contains(number));
			}
			check(keys == MagicCards.MAX, "one card per key");
			check(cards.isDone() && cards.number() == number, "magic reads " + number);
			cards.answer(true);
			check(cards.number() == number, "no answers after the last card");
		}

		File file = File.createTempFile("numberguess", ".txt");
		file.deleteOnExit();
		try (Writer writer = new FileWriter(file)) {
			writer.write("TEN=3,3\nHUNDRED=1,99\nBOGUS=3,1\nTHOUSAND=x\nMILLION=2,0\n");
		}
		Records records = Records.load(file);
		check(records.best(Level.TEN) == 3 && records.stars(Level.TEN) == 3, "reads a record");
		check(records.best(Level.HUNDRED) == 0 && records.best(Level.MILLION) == 0, "skips bad lines");
		check(records.isOpen(Level.TEN) && records.isOpen(Level.HUNDRED) && !records.isOpen(Level.THOUSAND), "open ranges");
		check(records.suggested() == Level.HUNDRED, "suggested");
		Game slow = new Game(Level.HUNDRED, 1);
		for (int i = 100; i >= 1 && !slow.isOver(); i -= 10) {
			slow.guess(i);
		}
		check(!slow.isFound() || slow.stars() < Records.STARS_TO_OPEN, "slow game");
		Game won = new Game(Level.HUNDRED, 30);
		won.guess(50);
		won.guess(25);
		won.guess(37);
		won.guess(31);
		won.guess(30);
		check(records.add(won) && records.best(Level.HUNDRED) == 5 && records.isOpen(Level.THOUSAND), "adds a win and opens the next range");
		Game worse = new Game(Level.HUNDRED, 30);
		for (int i = 21; i <= 30; i++) {
			worse.guess(i);
		}
		check(worse.isFound() && !records.add(worse) && records.best(Level.HUNDRED) == 5, "keeps the best");
		check(!records.add(slow), "a lost game is not a record");
		Records again = Records.load(file);
		check(again.best(Level.TEN) == 3 && again.best(Level.HUNDRED) == 5 && again.totalStars() == 6, "saved and read back");

		checkDuels(file);
		checkHidingGrid(file);
		System.out.println("GameCheck: all checks passed");
	}

	/** Duel: turns, the same-round rule, the computer's guesses, its odds against halving, and the saved tally. */
	private static void checkDuels(File file) throws IOException {
		Random random = new Random(7);
		Duel duel = new Duel(random, 40);
		check(duel.isHiding() && !duel.isYourTurn() && duel.guess(50) == Game.Verdict.OVER, "hide first");
		check(!duel.hide(0) && !duel.hide(101) && duel.hide(70) && !duel.hide(5) && duel.hidden() == 70, "hide once, in range");
		check(duel.isYourTurn() && duel.round() == 1, "you start");
		check(duel.guess(101) == Game.Verdict.OUT_OF_RANGE && duel.isYourTurn(), "out of range keeps the turn");
		check(duel.guess(50) == Game.Verdict.TOO_HIGH && duel.isComputersTurn() && duel.guess(30) == Game.Verdict.OVER, "turns");
		int guess = duel.computerGuess();
		check(guess >= 26 && guess <= 75 && duel.isYourTurn() && duel.round() == 2, "the computer guesses the middle half");
		check(duel.guess(60) == Game.Verdict.RULED_OUT && duel.isYourTurn(), "ruled out keeps the turn");
		check(duel.guess(40) == Game.Verdict.CORRECT && !duel.isOver() && duel.isComputersTurn(), "it answers in the same round");
		duel.computerGuess();
		check(duel.isOver() && duel.result() == (duel.its().isFound() ? Duel.Result.DRAWN : Duel.Result.WON), "won or drawn");
		check(duel.computerGuess() == 0 && duel.guess(40) == Game.Verdict.OVER, "nothing after the end");

		// Played out: the computer always finds a number, and someone who halves wins more often than it does.
		int[] results = new int[4];
		for (int i = 0; i < 20000; i++) {
			duel = new Duel(random);
			duel.hide(random.nextInt(Duel.MAX) + 1);
			while (!duel.isOver()) {
				Game yours = duel.yours();
				duel.guess((yours.low() + yours.high()) / 2);
				int its = duel.computerGuess();
				check(its >= 1 && its <= Duel.MAX, "a guess in range");
			}
			check(duel.yours().getGuesses() <= Level.HUNDRED.par(), "halving finds it within par");
			results[duel.result().ordinal()]++;
		}
		check(results[Duel.Result.WON.ordinal()] > results[Duel.Result.LOST.ordinal()] && results[Duel.Result.LOST.ordinal()] > 4000,
				"halving beats the computer, but not always");
		// Only a computer left to guess: it finds every number.
		for (int number = 1; number <= Duel.MAX; number++) {
			duel = new Duel(random, 1);
			duel.hide(number);
			for (int i = 100; i > 1 && !duel.isOver(); i--) {
				duel.guess(i);
				duel.computerGuess();
			}
			check(duel.isOver() && duel.its().isFound(), "the computer finds " + number);
		}

		Records records = Records.load(file);
		records.add(Duel.Result.WON);
		records.add(Duel.Result.WON);
		records.add(Duel.Result.LOST);
		records.add(Duel.Result.NONE);
		Records back = Records.load(file);
		check(back.duels(Duel.Result.WON) == 2 && back.duels(Duel.Result.LOST) == 1 && back.duels(Duel.Result.DRAWN) == 0
				&& back.best(Level.HUNDRED) == 5, "duels saved beside the ranges");
		try (Writer writer = new FileWriter(file)) {
			writer.write("duel=x,1,2\nTEN=3,3\n");
		}
		back = Records.load(file);
		check(back.duels(Duel.Result.LOST) == 0 && back.best(Level.TEN) == 3, "a bad duel line is skipped");
		check(!back.isTried("code"), "no game tried yet");
		back.tried("code");
		back.tried("liar");
		back.tried("code");
		Records tried = Records.load(file);
		check(tried.isTried("code") && tried.isTried("liar") && !tried.isTried("duel") && tried.best(Level.TEN) == 3,
				"the games tried are saved beside the ranges");

		// Challenge: a won game survives its code, in every range, and the code does not show the number.
		Random seeded = new Random(9);
		for (Level level : Level.values()) {
			for (int i = 0; i < 300; i++) {
				Game game = new Game(level, i < 2 ? (i == 0 ? 1 : level.max()) : seeded.nextInt(level.max()) + 1);
				while (!game.isOver()) {
					game.guess(game.low() + seeded.nextInt(game.high() - game.low() + 1));
				}
				if (game.isFound()) { // only won games are sent
					String code = Challenge.encode(game);
					Challenge back2 = Challenge.decode(code);
					check(back2 != null && back2.level() == level && back2.guesses().equals(game.guesses()) && back2.number() == game.number(),
							level + " challenge round trip " + code);
				}
			}
		}
		Game game = new Game(Level.THOUSAND, 549);
		game.guess(500);
		game.guess(750);
		game.guess(549);
		String code = Challenge.encode(game);
		check(!code.contains(Long.toString(549, 36)) && Challenge.decode(code).number() == 549, "challenge hides the number: " + code);
		check(Challenge.decode(code + "-0") == null, "a guess after the number is found is no challenge");
		check(Challenge.decode(null) == null && Challenge.decode("") == null && Challenge.decode("9ab") == null && Challenge.decode("2zz!") == null
				&& Challenge.decode("2") == null && Challenge.decode("2-") == null, "bad codes");
		check(Challenge.codeIn("https://x.io/apps/NumberGuess.html?challenge=2AB-c&shared=3").equals("2ab-c") && Challenge.codeIn(" 2ab ").equals("2ab"), "code in a link");
		check("https://x.io/a.html".equals(Challenge.pageOf("https://x.io/a.html?challenge=2a#t")) && Challenge.pageOf("2ab") == null, "page of a link");
		check(Challenge.message(null, code).equals(code) && Challenge.message("https://x.io/a.html", code).equals("https://x.io/a.html?challenge=" + code), "message");
		// A cracked Codes code survives its challenge code too, and the code does not show the secret.
		for (int i = 0; i < 300; i++) {
			Codebreak cracked = new Codebreak(Codebreak.ALL.get(i * 10));
			while (!cracked.isOver()) {
				cracked.guess(cracked.fitting().get(seeded.nextInt(cracked.fitting().size())));
			}
			String sent = Challenge.encode(cracked);
			Challenge got = Challenge.decode(sent);
			check(got != null && got.isCode() && got.level() == null && got.guesses().equals(cracked.guesses()) && got.number() == cracked.code()
					&& sent.startsWith("5") && !sent.contains(Long.toString(cracked.code(), 36)), "codes challenge round trip " + sent);
		}
		Codebreak twice = new Codebreak(1234);
		twice.guess(5678);
		twice.guess(1234);
		String twiceCode = Challenge.encode(twice);
		check(Challenge.decode(twiceCode).guesses().equals(twice.guesses()) && Challenge.decode(twiceCode + "-0") == null,
				"a codes challenge ends on the code, with nothing after it");
		check(Challenge.decode("6ab") == null, "no game after Codes");

		checkWarmth();
		checkCodes();
		checkLiar();
	}

	/** Liar: the lie lands on its answer, a number goes only when it breaks two, and the best guess always finds it within par. */
	private static void checkLiar() {
		Liar liar = new Liar(30, 1);
		check(liar.guess(0) == Liar.Read.OUT_OF_RANGE && liar.guess(101) == Liar.Read.OUT_OF_RANGE, "liar out of range");
		check(liar.guess(50) == Liar.Read.LOWER && liar.left()[0] == 49 && liar.left()[1] == 50 && liar.strikes() == 2 * 49 + 50, "liar first answer true, one-lie numbers kept");
		check(liar.split(20)[0] == 19 + 29 && liar.split(20)[1] == 29 + 50 + 19, "liar split counts what each answer keeps");
		check(liar.guess(20) == Liar.Read.LOWER && liar.isSure(10) && !liar.isSure(30) && liar.isPossible(30) && !liar.isPossible(60), "liar second answer lies");
		check(liar.guess(20) == Liar.Read.RULED_OUT && liar.guess(60) == Liar.Read.RULED_OUT, "a guessed or twice-broken number is not counted");
		check(liar.guess(30) == Liar.Read.FOUND && liar.isOver() && liar.lie() == 1 && liar.guesses().size() == 3, "liar found, lie named");
		liar = new Liar(30, 2);
		check(liar.guess(30) == Liar.Read.FOUND && liar.lie() == -1, "found before the lie");
		int most = 0;
		for (int number = 1; number <= Liar.MAX; number++) {
			for (int lieAt = 0; lieAt <= Liar.LIE_BY; lieAt++) { // LIE_BY itself: never lies in time
				liar = new Liar(number, lieAt);
				while (!liar.isOver()) {
					int guess = liar.bestGuess();
					check(liar.isPossible(number) && liar.guess(guess) != Liar.Read.RULED_OUT, "liar keeps the number " + number);
				}
				check(liar.isFound(), "liar best guess finds " + number + " lie at " + lieAt);
				most = Math.max(most, liar.guesses().size());
				for (int i = 0; i < liar.guesses().size(); i++) {
					check(liar.coach(i) == Codebreak.Coach.SHARP, "liar best guess reads sharp");
				}
			}
		}
		check(most == Liar.PAR, "liar par is what the best guess needs at most: " + most);
		// The coach over random games: no guess leaves more than it risked, each read follows, and my plan finds the same number from the same first guess.
		Random random = new Random(655);
		for (int game = 0; game < 300; game++) {
			liar = new Liar(random);
			while (!liar.isOver()) {
				liar.guess(random.nextInt(Liar.MAX) + 1);
			}
			List<Integer> path = liar.path();
			check(path.size() == liar.guesses().size() + 1 && path.get(0) == 2 * Liar.MAX && (path.get(path.size() - 1) == 0) == liar.isFound(), "liar path");
			for (int i = 0; i < liar.guesses().size(); i++) {
				int best = liar.bestBefore(i)[1], left = path.get(i + 1);
				Codebreak.Coach read = liar.coach(i);
				check(left <= liar.risked(i), "liar guess leaves no more than it risked");
				check(read == (liar.risked(i) <= best ? Codebreak.Coach.SHARP : left <= best ? Codebreak.Coach.LUCKY : Codebreak.Coach.COSTLY), "liar read");
			}
			Liar plan = liar.bestPlay();
			check(plan.isFound() && plan.number() == liar.number() && plan.guesses().get(0).equals(liar.guesses().get(0)), "liar plan finds it from the same first guess");
		}
		Liar atOnce = new Liar(42, 0);
		atOnce.guess(42);
		check(LiarView.planLine(atOnce.bestPlay()).equals("Your first guess was it, nothing to plan."), "liar plan line when the first guess is the number");
		Liar later = new Liar(30, 1);
		later.guess(50);
		check(LiarView.planLine(later.bestPlay()).startsWith("My plan from 50: "), "liar plan line lists the plan's guesses");
	}

	/** Codes' coach: the quick answer agrees with counting by hand, the best guess is the best, reads and the best play. */
	private static void checkCoach() {
		Random random = new Random(9);
		for (int k = 0; k < 20000; k++) {
			int a = Codebreak.ALL.get(random.nextInt(Codebreak.ALL.size())), b = Codebreak.ALL.get(random.nextInt(Codebreak.ALL.size()));
			int right = 0, common = 0;
			for (int i = 0; i < 4; i++) {
				right += Codebreak.digit(a, i) == Codebreak.digit(b, i) ? 1 : 0;
				for (int j = 0; j < 4; j++) {
					common += Codebreak.digit(a, i) == Codebreak.digit(b, j) ? 1 : 0;
				}
			}
			check(Codebreak.answer(a, b) == right * 10 + common - right, "quick answer " + a + " " + b);
		}
		// After 1234 answers 1 right, 2 in the wrong place, no guess risks fewer than the best one, and it could be the code if one of those does as well.
		Codebreak code = new Codebreak(4271);
		code.guess(1234);
		java.util.List<Integer> before = code.fitting();
		int[] best = Codebreak.best(before);
		boolean fitterAsGood = false;
		for (int guess : Codebreak.ALL) {
			int worst = Codebreak.worst(guess, before, Integer.MAX_VALUE);
			check(worst >= best[1], "best guess is best");
			fitterAsGood |= worst == best[1] && before.contains(guess);
		}
		check(Codebreak.worst(best[0], before, Integer.MAX_VALUE) == best[1] && before.contains(best[0]) == fitterAsGood, "best guess " + best[0]);
		check(code.coach(0) == Codebreak.Coach.SHARP, "any first guess is sharp");
		code.guess(best[0]);
		check(code.coach(1) == Codebreak.Coach.SHARP, "the best guess is sharp");
		// 1235 after 1234 adds next to nothing: costly unless the answer happens to rule out as many.
		Codebreak slow = new Codebreak(4271);
		slow.guess(1234);
		slow.guess(1235);
		int risked = Codebreak.worst(1235, slow.before(1), Integer.MAX_VALUE), left = slow.left();
		check(risked > slow.bestBefore(1)[1] && slow.coach(1) == (left <= slow.bestBefore(1)[1] ? Codebreak.Coach.LUCKY : Codebreak.Coach.COSTLY), "reads");
		// With one code left, any other guess is costly: guessing that one cracks it.
		Codebreak last = new Codebreak(4271);
		while (last.left() > 1) {
			last.guess(last.fitting().get(last.fitting().get(0) == 4271 ? 1 : 0));
		}
		int other = Codebreak.ALL.stream().filter(c -> c != 4271 && !last.guesses().contains(c)).findFirst().get();
		check(last.guess(other) == Codebreak.Read.SCORED, "another guess");
		check(last.coach(last.guesses().size() - 1) == Codebreak.Coach.COSTLY && last.bestBefore(last.guesses().size() - 1)[0] == 4271, "a wasted last guess is costly");
		java.util.List<Integer> path = code.path();
		check(path.get(0) == 3024 && path.size() == 3 && path.get(2) == code.left(), "path while playing");
		// The best guesses crack a spread of codes (every 24th, to keep the check quick) within 7, the most any code needs (tried once for all 3,024).
		int most = 0;
		for (int i = 0; i < Codebreak.ALL.size(); i += 24) {
			Codebreak play = new Codebreak(Codebreak.ALL.get(i)).bestPlay();
			java.util.List<Integer> played = play.path();
			check(play.isFound() && played.get(played.size() - 1) == 0, "best play cracks " + Codebreak.ALL.get(i));
			for (int g = 0; g < play.guesses().size(); g++) {
				check(play.coach(g) == Codebreak.Coach.SHARP, "best play is sharp");
			}
			most = Math.max(most, play.guesses().size());
		}
		check(most <= 7, "best play needs at most 7, not " + most);
		// I crack yours: honest answers to the computer's guesses, from a random first guess, crack a spread of codes within 7.
		random = new Random(7);
		most = 0;
		for (int i = 5; i < Codebreak.ALL.size(); i += 24) {
			int secret = Codebreak.ALL.get(i);
			Codebreak yours = Codebreak.yours(random);
			check(yours.isYours() && yours.ask() > 0 && !yours.isOver(), "yours starts asking");
			while (!yours.isOver()) {
				yours.answerAsked(Codebreak.answer(secret, yours.ask()));
				check(yours.fits(secret), "yours keeps " + secret);
			}
			check(yours.isFound() && yours.ask() == 0 && yours.guesses().get(yours.guesses().size() - 1) == secret, "yours cracks " + secret);
			most = Math.max(most, yours.guesses().size());
		}
		check(most <= 7, "yours needs at most 7, not " + most);
		// A miscounted answer is caught: say none of the first guess's digits are in the code, then answer honestly for that guess.
		Codebreak lied = Codebreak.yours(random);
		int first = lied.ask();
		lied.answerAsked(0);
		while (!lied.isOver()) {
			lied.answerAsked(Codebreak.answer(first, lied.ask()));
		}
		check(lied.isCaught() && !lied.isFound() && lied.ask() == 0, "a wrong count is caught");
		check(CodebreakView.answerOf("12") == 12 && CodebreakView.answerOf("02") == 2 && CodebreakView.answerOf("00") == 0 && CodebreakView.answerOf("40") == 40
				&& CodebreakView.answerOf("31") < 0 && CodebreakView.answerOf("23") < 0 && CodebreakView.answerOf("2") < 0 && CodebreakView.answerOf("15") < 0
				&& CodebreakView.answerOf("123") < 0, "typed answers");
		Codebreak noted = Codebreak.yours(random);
		check(CodebreakView.answerNote(noted, "") == null
				&& CodebreakView.answerNote(noted, "1").startsWith("1 in the right place") && CodebreakView.answerNote(noted, "40").equals("Enter says I cracked it")
				&& CodebreakView.answerNote(noted, "12").startsWith("Enter answers 1 right, 2 in the wrong place: "), "answer notes");
		check(CodebreakView.summary(slow, 5).equals("Best guesses crack 4271 in 5."), "summary");
	}

	/** Codes: the answers count right and wrong places, bad guesses are not counted, the code always fits, and it fits the boards. */
	private static void checkCodes() {
		check(Codebreak.ALL.size() == 3024 && Codebreak.valid(1234) && Codebreak.valid(9876) && !Codebreak.valid(1123) && !Codebreak.valid(1230)
				&& !Codebreak.valid(123) && !Codebreak.valid(12345), "codes are four different digits from 1 to 9");
		check(Codebreak.answer(1234, 1234) == 40 && Codebreak.answer(1234, 1243) == 22 && Codebreak.answer(1234, 5678) == 0
				&& Codebreak.answer(1234, 4321) == 4 && Codebreak.answer(1234, 1567) == 10 && Codebreak.answer(1234, 5167) == 1, "answers");
		Codebreak code = new Codebreak(4271);
		check(code.guess(4270) == Codebreak.Read.BAD && code.guess(4471) == Codebreak.Read.BAD && code.guesses().isEmpty(), "bad codes not counted");
		check(code.guess(1234) == Codebreak.Read.SCORED && code.answers().get(0) == 12 && code.guess(1234) == Codebreak.Read.REPEAT
				&& code.guesses().size() == 1 && code.left() < 3024 && code.fits(4271) && !code.fits(1234), "a guess narrows it");
		check(code.canHold(0, 4) && code.canHold(0, 1) == code.fitting().stream().anyMatch(c -> Codebreak.digit(c, 0) == 1), "places");
		check(code.guess(4271) == Codebreak.Read.FOUND && code.isOver() && code.left() == 1, "cracked");
		// Random guesses always keep the code; guessing the first code that still fits cracks every one within the limit.
		Random random = new Random(5);
		int most = 0;
		for (int secret : Codebreak.ALL) {
			code = new Codebreak(secret);
			while (!code.isOver()) {
				code.guess(Codebreak.ALL.get(random.nextInt(Codebreak.ALL.size())));
				check(code.fits(secret), "codes keep " + secret);
			}
			code = new Codebreak(secret);
			while (!code.isOver()) {
				code.guess(code.fitting().get(0));
			}
			check(code.isFound(), "guessing what fits cracks " + secret);
			most = Math.max(most, code.guesses().size());
		}
		check(most == 8, "guessing the first code that fits needs at most 8, not " + most);
		// The latest guesses show on every board: all ten on the wide one, at least four on the shortest phone.
		java.awt.Rectangle[] areas = { new java.awt.Rectangle(20, 122, 600, 216), new java.awt.Rectangle(20, 122, 336, 306),
				new java.awt.Rectangle(20, 122, 300, 200) };
		int[] room = { Codebreak.LIMIT, Codebreak.LIMIT, 4 };
		for (int i = 0; i < areas.length; i++) {
			java.awt.Rectangle list = CodebreakView.list(areas[i]), grid = CodebreakView.grid(areas[i]);
			boolean wide = areas[i].width >= 500;
			check(grid.x + grid.width <= areas[i].x + areas[i].width && (wide ? grid.x + grid.width < list.x : grid.y + grid.height < list.y)
					&& CodebreakView.capacity(list, wide ? list.width : list.width / 2) >= room[i], "codes fit " + areas[i].width + "x" + areas[i].height);
		}
		checkCoach();
		check(CodebreakView.note(code, 0) == null && CodebreakView.note(code, 12).equals("Type 2 more digits") && CodebreakView.warns(code, 1203)
				&& !CodebreakView.warns(code, 123) && CodebreakView.warns(code, 1123), "typed notes");
	}

	/** Hot and cold: warmer and colder split at the halfway point, the number always still fits, and par is right. */
	private static void checkWarmth() {
		Warmth warm = new Warmth(40);
		check(warm.guess(0) == Warmth.Read.OUT_OF_RANGE && warm.guess(101) == Warmth.Read.OUT_OF_RANGE, "hot and cold out of range");
		check(warm.guess(10) == Warmth.Read.FIRST && warm.left() == 99 && warm.guess(10) == Warmth.Read.REPEAT, "first guess, then no repeat");
		check(warm.guess(70) == Warmth.Read.SAME && warm.left() == 1 && warm.isPossible(40), "just as close means halfway");
		check(warm.guess(40) == Warmth.Read.FOUND && warm.isOver() && warm.guesses().size() == 3, "found");
		warm = new Warmth(30);
		warm.guess(10);
		check(warm.guess(70) == Warmth.Read.COLDER && warm.high() == 39 && warm.left() == 38, "colder keeps the far side of halfway");
		check(warm.guess(20) == Warmth.Read.WARMER && warm.high() == 39 && warm.left() == 37, "warmer keeps this side, a ruled-out guess allowed");
		check(warm.guess(31) == Warmth.Read.WARMER && warm.low() == 26 && warm.high() == 39, "warmer above halfway");
		// Whatever is guessed, the number always fits every answer until it is found or the guesses run out.
		Random random = new Random(7);
		for (int number = 1; number <= Warmth.MAX; number++) {
			for (int round = 0; round < 40; round++) {
				warm = new Warmth(number);
				while (!warm.isOver()) {
					int guess = random.nextInt(Warmth.MAX) + 1;
					// The preview of a guess's split leaves exactly what its answer then leaves.
					int[] split = warm.previous() == null || warm.previous() == guess ? null : warm.split(guess);
					Warmth.Read read = warm.guess(guess);
					int part = read == Warmth.Read.WARMER ? 0 : read == Warmth.Read.COLDER ? 1 : read == Warmth.Read.SAME ? 2 : -1;
					check(part < 0 || split[part] == warm.left(), "hot and cold split of " + guess + " after " + warm.guesses());
					check(warm.isPossible(number), "hot and cold keeps " + number + " after " + warm.guesses());
					// The coach: no guess risks fewer than the safest, none leaves more than it risked, and the read follows.
					int i = warm.guesses().size() - 1, risked = warm.risked(i), best = warm.bestBefore(i)[1], left = warm.path().get(i + 1);
					Codebreak.Coach coach = warm.coach(i);
					check(risked >= best && left <= risked, "hot and cold risk of " + warm.guesses());
					check(coach == (risked == best ? Codebreak.Coach.SHARP : left <= best ? Codebreak.Coach.LUCKY : Codebreak.Coach.COSTLY), "hot and cold coach");
					check(i > 0 || coach == Codebreak.Coach.SHARP, "any first guess is sharp");
				}
				check(warm.isFound() == warm.guesses().contains(number), "found only by guessing it");
			}
		}
		// The safest guess every time, from a spread of first guesses, finds every number within 10 and reads sharp throughout.
		for (int first = 1; first <= Warmth.MAX; first += 9) {
			for (int number = 1; number <= Warmth.MAX; number++) {
				warm = new Warmth(number);
				warm.guess(first);
				Warmth safest = warm.bestPlay();
				check(safest.isFound() && safest.guesses().size() <= 10 && safest.guesses().get(0) == first, "safest plan for " + number + " from " + first);
				for (int i = 0; i < safest.guesses().size(); i++) {
					check(safest.coach(i) == Codebreak.Coach.SHARP, "safest plan reads sharp");
				}
			}
		}
		check(Warmth.par(10) == 5 && Warmth.par(Warmth.MAX) == Warmth.PAR, "hot and cold par");
	}

	/** Duel's hiding grid: every number is a cell a click finds, inside the duel's area on wide, tall and short boards. */
	private static void checkHidingGrid(File file) {
		Records records = Records.load(file);
		// The duel's area on the wide board, a tall phone's and the shortest phone's.
		java.awt.Rectangle[] areas = { new java.awt.Rectangle(20, 122, 600, 216), new java.awt.Rectangle(20, 122, 336, 306),
				new java.awt.Rectangle(20, 122, 300, 200) };
		for (java.awt.Rectangle area : areas) {
			DuelView view = new DuelView(() -> { });
			Duel duel = new Duel(new Random(3), 40);
			java.awt.image.BufferedImage image = new java.awt.image.BufferedImage(area.x * 2 + area.width, 520, java.awt.image.BufferedImage.TYPE_INT_RGB);
			view.paint(image.createGraphics(), duel, records, area);
			java.awt.Rectangle grid = DuelView.hidingGrid(area);
			check(grid.y + grid.height <= area.y + area.height - 14 && grid.height / (grid.width >= 500 ? 5 : 10) >= 16, "hiding grid fits " + area.width + "x" + area.height);
			for (int number = 1; number <= Duel.MAX; number++) {
				java.awt.Rectangle cell = DuelView.cellOf(grid, area.width >= 500 ? 20 : 10, number);
				check(cell.width >= 28 && view.numberAt(duel, (int) cell.getCenterX(), (int) cell.getCenterY()) == number
						&& view.numberAt(duel, cell.x, cell.y) == number && view.numberAt(duel, cell.x + cell.width - 1, cell.y + cell.height - 1) == number,
						"a click on " + number + " in the hiding grid hides it");
			}
		}
	}

	private static void check(boolean condition, String what) {
		if (!condition) {
			throw new AssertionError(what);
		}
	}
}
