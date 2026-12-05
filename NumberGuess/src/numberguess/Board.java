package numberguess;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.Stroke;
import java.awt.Toolkit;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import javax.swing.JPanel;
import javax.swing.Timer;

/**
 * The game board: tabs for the five ranges and You pick along the top, the verdict, and two number lines. The top
 * line is the whole range with what is still possible lit; the bottom one zooms in on just that part, so a click on
 * it guesses the number under the pointer, even in 1 to 1,000,000. The guesses so far sit underneath as chips.
 * The Magic tab is a card trick instead: see {@link MagicCards}, drawn by {@link MagicView}. The Duel tab is a race
 * against the computer to find each other's number: see {@link Duel}, drawn by {@link DuelView}. Hot and cold answers
 * only warmer or colder than the guess before: see {@link Warmth}, drawn by {@link WarmthView}. Codes is a code of four
 * digits to crack from how many are in the right place: see {@link Codebreak}, drawn by {@link CodebreakView}. Liar is
 * higher and lower with one answer a lie: see {@link Liar}, drawn by {@link LiarView}.
 */
@SuppressWarnings("serial")
public final class Board extends JPanel {
	public static final int WIDTH = 640, HEIGHT = 350;
	/** On a narrow screen: the second row of tabs and the subline's second line push the rest down, and Magic's cards stack. */
	private static final int NARROW_SHIFT = 44 + 6 + 16, NARROW_HEIGHT = HEIGHT + NARROW_SHIFT + 90;
	/** The shortest narrow board: room for two rows of chips; Magic's card and the chips give up the rest. */
	static final int NARROW_MIN_HEIGHT = HEIGHT + NARROW_SHIFT - 16;
	/** Room the window's title bar and the row under the board take on the screen. */
	private static final int WINDOW_EXTRA = 80;
	/** The number pad under a narrow board: two rows of keys, so a phone needs no keyboard of its own to guess. */
	static final int PAD_HEIGHT = 112;

	static final Color BACKGROUND = new Color(22, 25, 36);
	static final Color CARD = new Color(36, 40, 56);
	static final Color CARD_HOVER = new Color(50, 55, 76);
	static final Color SELECTED = new Color(60, 70, 110);
	static final Color TEXT = new Color(236, 238, 245);
	static final Color SOFT = new Color(152, 158, 180);
	static final Color DIM = new Color(86, 92, 112);
	static final Color RULED_OUT = new Color(48, 52, 68);
	static final Color POSSIBLE = new Color(72, 196, 160);
	static final Color POSSIBLE_DARK = new Color(40, 120, 100);
	static final Color LOW = new Color(90, 150, 255);
	static final Color HIGH = new Color(240, 100, 96);
	static final Color GOLD = new Color(255, 198, 64);
	static final Color WARN = new Color(255, 170, 70);
	static final Color RIGHT = new Color(80, 205, 120);
	/** You pick with a lie allowed: a number that fits all but one answer. */
	static final Color ONE_LIE = new Color(214, 142, 64);
	static final Color ONE_LIE_DARK = new Color(122, 82, 42);

	private static final int MARGIN = 20;
	private static final int TABS_Y = 10, TAB_HEIGHT = 44;
	private static final int FULL_Y = 150, BAR_HEIGHT = 12;
	private static final int ZOOM_Y = 198, ZOOM_HEIGHT = 36;
	private static final int CHIPS_Y = 264;
	/** The tabs after the five ranges. */
	private static final int DUEL_TAB = Level.values().length, PICK_TAB = DUEL_TAB + 1, MAGIC_TAB = DUEL_TAB + 2, WARM_TAB = DUEL_TAB + 3, CODE_TAB = DUEL_TAB + 4, LIAR_TAB = DUEL_TAB + 5;
	/** The six other games' names in the saved records (in tab order), and what each one is, for the subline while the pointer is on its tab. */
	private static final String[] GAMES = { "duel", "pick", "magic", "warm", "code", "liar" };
	private static final String[] GAME_PITCHES = { "Duel: you and I each hide a number from 1 to 100. Fewer guesses wins.",
			"You pick: think of a number from 1 to 100 and I find it. You may even lie once.",
			"Magic: say which of six cards hold your number, and I read your mind.",
			"Hot & cold: no higher or lower, only warmer or colder than your last guess.",
			"Codes: crack four digits from how many are in the right place, or hide yours.",
			"Liar: higher and lower, but one of my answers is a lie." };

	private final Records records;
	private final Random random = new Random();
	private final Runnable modeChanged;
	/** A screen narrower than the board (a phone held upright, in the browser): two rows of tabs, everything below them lower. */
	private final boolean narrow;
	private Level level;
	private Game game;
	private MindReader reader;
	/** You pick allows one lie. */
	private boolean lying;
	private MagicCards magic;
	private final MagicView magicView = new MagicView(this::repaint);
	private Duel duel;
	private final DuelView duelView = new DuelView(this::repaint);
	private Warmth warm;
	private final WarmthView warmView = new WarmthView();
	private Codebreak code;
	private final CodebreakView codeView = new CodebreakView();
	/** Codes the other way round: you hide a code and the computer cracks it. */
	private boolean codeYours;
	private Liar liar;
	private final LiarView liarView = new LiarView();
	/** Makes the computer's guess in a duel, a moment after yours. */
	private final Timer computerTurn = new Timer(DuelView.thinkMillis(), event -> computerGuesses());
	private String headline = "";
	private String subline = "";
	private Color headlineColor = TEXT;
	private boolean newBest;
	private Level opened;
	/** The friend's won game this number came from, or null. */
	private Challenge challenge;

	// The lit part of the top line slides to its new size instead of jumping.
	private double shownLow, shownHigh;
	private final Timer slide = new Timer(15, event -> step());

	// Where things were last drawn, for the mouse.
	private final List<Rectangle> tabs = new ArrayList<>();
	private Rectangle zoom = new Rectangle();
	private int hoverTab = -1;
	/** Where the pointer is over the zoomed line, or -1. */
	private int hoverX = -1;
	/** The whole number in the text field, or 0: the lines show where it would land before Enter is pressed. */
	private int typed;

	/** {@code modeChanged} runs when the board needs other buttons (a switch of tab, or a step of the card trick). */
	public Board(Records records, Runnable modeChanged) {
		this.records = records;
		this.modeChanged = modeChanged;
		setBackground(BACKGROUND);
		Dimension screen = Toolkit.getDefaultToolkit().getScreenSize();
		Dimension size = boardSize(screen.width, screen.height);
		narrow = size.width != WIDTH;
		setPreferredSize(size);
		setFocusable(true);
		MouseAdapter mouse = new MouseAdapter() {
			@Override
			public void mousePressed(MouseEvent event) {
				click(event.getX(), event.getY());
			}

			@Override
			public void mouseMoved(MouseEvent event) {
				hover(event.getX(), event.getY());
			}

			@Override
			public void mouseExited(MouseEvent event) {
				hoverTab = -1;
				hoverX = -1;
				if (isWarm()) {
					warmView.hover(warm, -1, -1);
				}
				if (isLiar()) {
					liarView.hover(liar, -1, -1);
				}
				repaint();
			}
		};
		addMouseListener(mouse);
		addMouseMotionListener(mouse);
		computerTurn.setRepeats(false);
		// The cut-off side shows in its answer's colour for a moment before the line zooms in on what is left.
		slide.setInitialDelay(300);
		start(records.suggested());
	}

	/**
	 * The board for a screen: on one narrower than the wide board (a phone held upright) the narrow board, as tall as the
	 * screen allows from {@link #NARROW_MIN_HEIGHT} up, so the numbers stay full size on short phones too; a screen too
	 * short even for that (a small embedded frame) gets the wide board, scaled to fit.
	 */
	static Dimension boardSize(int screenWidth, int screenHeight) {
		int tall = Math.min(NARROW_HEIGHT, screenHeight - WINDOW_EXTRA - (padFits(screenWidth, screenHeight) ? PAD_HEIGHT : 0));
		if (screenWidth - 24 >= WIDTH || tall < NARROW_MIN_HEIGHT) {
			return new Dimension(WIDTH, HEIGHT);
		}
		return new Dimension(Math.max(340, screenWidth - 24), tall);
	}

	/** True on a screen for the narrow board with room under it for the number pad too (an upright phone, but not a short one). */
	static boolean padFits(int screenWidth, int screenHeight) {
		return screenWidth - 24 < WIDTH && screenHeight - WINDOW_EXTRA - PAD_HEIGHT >= NARROW_MIN_HEIGHT;
	}

	/** True when the window should put the number pad under this board. */
	public boolean hasPad() {
		Dimension screen = Toolkit.getDefaultToolkit().getScreenSize();
		return padFits(screen.width, screen.height);
	}

	// ---- state ----

	public boolean isPicking() {
		return reader != null;
	}

	public boolean isMagic() {
		return magic != null;
	}

	public boolean isDuel() {
		return duel != null;
	}

	public boolean isWarm() {
		return warm != null;
	}

	public boolean isCode() {
		return code != null;
	}

	public boolean isLiar() {
		return liar != null;
	}

	public boolean isOver() {
		return isLiar() ? liar.isOver() : isCode() ? code.isOver() : isWarm() ? warm.isOver() : isDuel() ? duel.isOver() : isMagic() ? magic.isDone() : isPicking() ? reader.isOver() : game.isOver();
	}

	/** The open tab: a range's ordinal, then Duel, You pick and Magic. */
	private int tab() {
		return isLiar() ? LIAR_TAB : isCode() ? CODE_TAB : isWarm() ? WARM_TAB : isDuel() ? DUEL_TAB : isMagic() ? MAGIC_TAB : isPicking() ? PICK_TAB : level.ordinal();
	}

	/** Which buttons the window needs: 0 for guessing, 1 for You pick, 2 for Magic, 3 for a won range (Challenge a friend), 4 for hiding a number in Duel. */
	private int kind() {
		return isMagic() ? 2 : isPicking() ? 1 : canChallenge() ? 3 : isHiding() ? 4 : isCodeYours() ? 5 : isCode() ? 6 : 0;
	}

	/** True in Codes the other way round, where what is typed is your answer to the computer's guess. */
	public boolean isCodeYours() {
		return isCode() && code.isYours();
	}

	/** True before a duel starts, while your number is still to be hidden. */
	public boolean isHiding() {
		return isDuel() && duel.isHiding();
	}

	/** True when a range was just won or a code cracked, so it can be sent to a friend to beat. */
	public boolean canChallenge() {
		return game != null && !isDuel() && game.isFound() || isCode() && !code.isYours() && code.isFound();
	}

	/** The challenge code for the game just won (see {@link #canChallenge}). */
	public String challengeCode() {
		return isCode() ? Challenge.encode(code) : Challenge.encode(game);
	}

	/** How many guesses the game just won took. */
	public int wonGuesses() {
		return isCode() ? code.guesses().size() : game.getGuesses();
	}

	/** Tells the window when a switch of tab needs other buttons. */
	private void switched(int kindBefore) {
		if (kind() != kindBefore) {
			modeChanged.run();
		}
	}

	public Game game() {
		return game;
	}

	/** A new number to guess in {@code level}. */
	public void start(Level level) {
		int before = kind();
		this.level = level;
		reader = null;
		magic = null;
		warm = null;
		code = null;
		liar = null;
		endDuel();
		game = new Game(level, random);
		newBest = false;
		opened = null;
		challenge = null;
		say("Guess a number from 1 to " + Level.commas(level.max()), TEXT,
				"Par " + level.par() + ": guess the middle of what is left. " + level.limit() + " guesses before it is given away.");
		reset();
		switched(before);
	}

	/** A friend's won game: the same number in the same range, with their guesses to beat (even in a range not yet open). */
	public void startChallenge(Challenge challenge) {
		int before = kind();
		if (challenge.isCode()) {
			records.tried(GAMES[CODE_TAB - DUEL_TAB]);
			codeYours = false;
			startCode();
			this.challenge = challenge;
			code = new Codebreak(challenge.number());
			int theirs = challenge.guesses().size();
			say("A friend cracked a code in " + guesses(theirs), GOLD, "The same code: four different digits, 1 to 9. Can you crack it in "
					+ (theirs == 1 ? "1 too?" : "fewer? The gold ring is theirs."));
			repaint();
			switched(before);
			return;
		}
		start(challenge.level());
		this.challenge = challenge;
		game = new Game(level, challenge.number());
		int theirs = challenge.guesses().size();
		say("A friend found a number in " + guesses(theirs), GOLD, "The same number, 1 to " + Level.commas(level.max()) + ". Can you find it in "
				+ (theirs == 1 ? "1 too?" : "fewer? The gold ring is theirs."));
		reset();
		switched(before);
	}

	/** You think of a number and the computer guesses it. */
	public void startPicking() {
		int before = kind();
		reader = new MindReader(lying ? 1 : 0);
		game = null;
		magic = null;
		warm = null;
		code = null;
		liar = null;
		endDuel();
		askReader();
		reset();
		switched(before);
	}

	/** The card trick: a fresh shuffle of the six cards. */
	public void startMagic() {
		magic = new MagicCards(random);
		reader = null;
		game = null;
		warm = null;
		code = null;
		liar = null;
		endDuel();
		magicView.dealt(false);
		askMagic();
		slide.stop();
		repaint();
		modeChanged.run();
	}

	/** A new duel: you hide a number, the computer has hidden one. */
	public void startDuel() {
		int before = kind();
		endDuel();
		duel = new Duel(random);
		reader = null;
		game = null;
		magic = null;
		warm = null;
		code = null;
		liar = null;
		say("Duel: hide a number from 1 to " + Duel.MAX, TEXT, "Then race the computer to find each other's. You guess first each round.");
		slide.stop();
		repaint();
		switched(before);
	}

	/** Hot and cold: a new number, found only by warmer or colder. */
	public void startWarm() {
		int before = kind();
		endDuel();
		warm = new Warmth(random);
		code = null;
		liar = null;
		reader = null;
		game = null;
		magic = null;
		say("Hot and cold: find a number from 1 to " + Warmth.MAX, TEXT, "Each answer only says warmer or colder than your last guess. Par " + Warmth.PAR
				+ ", " + Warmth.LIMIT + " guesses.");
		slide.stop();
		repaint();
		switched(before);
	}

	/** Codes: a new code of four different digits to crack. */
	public void startCode() {
		int before = kind();
		endDuel();
		code = codeYours ? Codebreak.yours(random) : new Codebreak(random);
		challenge = null;
		liar = null;
		reader = null;
		game = null;
		magic = null;
		warm = null;
		if (codeYours) {
			say("Think of four different digits. Is it " + code.ask() + "?", TEXT, "Answer how many are in the right place, then the wrong place, as 12. I need about 5.");
		} else {
			say("Crack a code of four different digits, 1 to 9", TEXT, "Each answer counts digits in the right place (green) and in the wrong place (gold). "
					+ Codebreak.LIMIT + " guesses.");
		}
		slide.stop();
		repaint();
		switched(before);
	}

	/** Liar: a new number, found from higher and lower with one answer a lie. */
	public void startLiar() {
		int before = kind();
		endDuel();
		liar = new Liar(random);
		code = null;
		warm = null;
		reader = null;
		game = null;
		magic = null;
		say("Liar: find a number from 1 to " + Liar.MAX, TEXT, "One of my higher or lower answers will be a lie, so a number is out at two strikes. Par " + Liar.PAR + ", " + Liar.LIMIT
				+ " guesses.");
		slide.stop();
		repaint();
		switched(before);
	}

	private void endDuel() {
		computerTurn.stop();
		duel = null;
	}

	/** The same game again: a new number in this range, a new duel, or a new round of You pick. */
	public void again() {
		if (isLiar()) {
			startLiar();
		} else if (isCode()) {
			startCode();
		} else if (isWarm()) {
			startWarm();
		} else if (isDuel()) {
			startDuel();
		} else if (isMagic()) {
			if (!magicView.isFlipping()) {
				startMagic();
			}
		} else if (isPicking()) {
			startPicking();
		} else {
			// After a friend's challenge in a range not yet open, the next number is in one that is.
			start(opened != null ? opened : records.isOpen(level) ? level : records.suggested());
		}
	}

	/** Page Up / Page Down: the tab before or after this one. */
	public void moveTab(int by) {
		int index = tab() + by;
		// Locked ranges are passed over, so Duel, You pick and Magic can be reached from the keyboard from the start.
		while (index > 0 && index < DUEL_TAB && !records.isOpen(Level.values()[index])) {
			index += by;
		}
		if (index >= 0 && index <= LIAR_TAB) {
			openTab(index);
		}
	}

	private void reset() {
		shownLow = low();
		shownHigh = high();
		slide.stop();
		repaint();
	}

	/** The top of the range being played. */
	int max() {
		return isLiar() ? Liar.MAX : isWarm() ? Warmth.MAX : isDuel() ? Duel.MAX : isPicking() ? MindReader.MAX : level.max();
	}

	private int low() {
		return isPicking() ? Math.min(reader.low(), MindReader.MAX) : game.low();
	}

	private int high() {
		return isPicking() ? Math.max(reader.high(), 1) : game.high();
	}

	private List<Integer> guesses() {
		return isPicking() ? reader.guesses() : game.guesses();
	}

	private void say(String headline, Color color, String subline) {
		this.headline = headline;
		this.headlineColor = color;
		this.subline = subline;
	}

	/** Shows a short message in place of the subline, for a guess that could not be used. */
	public void notice(String text) {
		subline = text;
		repaint();
	}

	/** A typed or clicked guess. */
	public void guess(int number) {
		if (isLiar()) {
			liarGuess(number);
			return;
		}
		if (isCode()) {
			codeGuess(number);
			return;
		}
		if (isWarm()) {
			warmGuess(number);
			return;
		}
		if (isDuel()) {
			duelGuess(number);
			return;
		}
		if (isPicking() || isMagic()) {
			return;
		}
		if (game.isOver()) {
			again();
			return;
		}
		String range = "It is from " + Level.commas(game.low()) + " to " + Level.commas(game.high()) + ".";
		switch (game.guess(number)) {
		case OUT_OF_RANGE:
			say("Out of range", WARN, "Pick a number from 1 to " + Level.commas(level.max()) + ". Not counted.");
			break;
		case RULED_OUT:
			say(Level.commas(number) + " is already ruled out", WARN, range + " Not counted.");
			break;
		case TOO_LOW:
		case TOO_HIGH:
			boolean low = number < game.number();
			if (game.isOver()) {
				say("Out of guesses. It was " + Level.commas(game.number()), HIGH, (challenge != null ? "Your friend found it in "
						+ guesses(challenge.guesses().size()) + ". " : "") + "Press Enter or click the line for a new number.");
			} else {
				say(Level.commas(number) + (low ? " is too low" : " is too high"), low ? LOW : HIGH, readText(lastRead())
						+ " It is from " + Level.commas(game.low()) + " to " + Level.commas(game.high()) + ". "
								+ guessesLeft(game.guessesLeft()) + ".");
			}
			break;
		case CORRECT:
			win();
			modeChanged.run(); // Challenge a friend shows
			break;
		default:
			break;
		}
		slide.start();
		repaint();
	}

	/** How the latest guess narrowed it, compared with guessing the middle. */
	private Hindsight.Read lastRead() {
		List<Hindsight.Read> reads = Hindsight.reads(level, game.number(), game.guesses());
		return reads.get(reads.size() - 1);
	}

	private static String readText(Hindsight.Read read) {
		switch (read) {
		case HALVED:
			return "Halved it.";
		case LUCKY:
			return "Lucky: off the middle, and it paid off.";
		default:
			return "Costly: the middle would have left less.";
		}
	}

	private static Color readColor(Hindsight.Read read) {
		return read == Hindsight.Read.HALVED ? POSSIBLE : read == Hindsight.Read.LUCKY ? GOLD : WARN;
	}

	private static String guessesLeft(int left) {
		return left + (left == 1 ? " guess left" : " guesses left");
	}

	private void win() {
		Level next = level.ordinal() + 1 < Level.values().length ? Level.values()[level.ordinal() + 1] : null;
		boolean wasOpen = next != null && records.isOpen(next);
		// A friend's challenge can be in a range not yet open; winning it there keeps no record.
		newBest = records.isOpen(level) && records.add(game);
		opened = next != null && !wasOpen && records.isOpen(next) ? next : null;
		int guesses = game.getGuesses();
		if (challenge != null) {
			int theirs = challenge.guesses().size();
			say(guesses < theirs ? "You beat your friend: " + guesses(guesses) + " to " + theirs
					: guesses == theirs ? "A tie with your friend: " + guesses(guesses) + " each"
							: "Your friend wins: " + theirs + " guesses to your " + guesses, guesses <= theirs ? RIGHT : GOLD,
					(newBest ? "New best! " : "") + "Both paths are below. Enter plays a new number.");
			return;
		}
		String more = opened != null ? " " + opened.label() + " is open: Enter plays it."
				: game.stars() < 3 ? " Par is " + level.par() + "." : " Press Enter for another.";
		say("Got it: " + Level.commas(game.number()) + " in " + guesses + (guesses == 1 ? " guess" : " guesses"), RIGHT,
				(newBest ? "New best! " : "") + more.trim());
	}

	// ---- Hot and cold ----

	private void warmGuess(int number) {
		if (warm.isOver()) {
			startWarm();
			return;
		}
		Integer before = warm.previous();
		Warmth.Read read = warm.guess(number);
		int left = warm.left();
		String fit = left + (left == 1 ? " number fits" : " numbers fit") + ". " + guessesLeft(warm.guessesLeft()) + ".";
		switch (read) {
		case OUT_OF_RANGE:
			notice("Pick a number from 1 to " + Warmth.MAX + ". Not counted.");
			return;
		case REPEAT:
			notice(number + " was your last guess: it would be just as warm. Not counted.");
			return;
		case FOUND:
			int count = warm.guesses().size();
			say("Got it: " + number + " in " + guesses(count), RIGHT, (count <= Warmth.PAR ? "Within par! " : "Par is " + Warmth.PAR + ". ")
					+ "The best plan never needs more than " + Warmth.PAR + ". Enter plays again.");
			break;
		default:
			if (warm.isOver()) {
				say("Out of guesses. It was " + warm.number(), HIGH, "Press Enter or click the board for a new number.");
			} else if (read == Warmth.Read.FIRST) {
				say("Not " + number + ". Now guess again", TEXT, "The answer will say if that guess is warmer or colder than " + number + ".");
			} else if (read == Warmth.Read.SAME) {
				say("Just as close as " + before, GOLD, "So it is exactly halfway between them. " + guessesLeft(warm.guessesLeft()) + ".");
			} else {
				boolean warmer = read == Warmth.Read.WARMER;
				boolean above = (number > before) == warmer;
				say(number + (warmer ? " is warmer" : " is colder") + " than " + before, warmer ? HIGH : LOW, (warmer ? "Closer" : "Further")
						+ ", so it is " + (above ? "above" : "below") + " halfway, " + half(number + before) + ". " + fit);
			}
			break;
		}
		repaint();
	}

	// ---- Liar ----

	private void liarGuess(int number) {
		if (liar.isOver()) {
			startLiar();
			return;
		}
		Liar.Read read = liar.guess(number);
		switch (read) {
		case OUT_OF_RANGE:
			notice("Pick a number from 1 to " + Liar.MAX + ". Not counted.");
			return;
		case RULED_OUT:
			notice(liar.guesses().contains(number) ? number + " was guessed already. Not counted."
					: number + " breaks two answers, and only one is a lie. Not counted.");
			return;
		case FOUND:
			int count = liar.guesses().size();
			say("Got it: " + number + " in " + guesses(count), RIGHT, lieText() + (count <= Liar.PAR ? " Within par!" : " Par is " + Liar.PAR + ".")
					+ " Enter plays again.");
			break;
		default:
			if (liar.isOver()) {
				say("Out of guesses. It was " + liar.number(), HIGH, lieText() + " Enter plays again.");
			} else {
				int[] left = liar.left();
				boolean higher = read == Liar.Read.HIGHER;
				say((higher ? "Higher" : "Lower") + " than " + number, higher ? LOW : HIGH, (left[0] == 0 ? "No number fits every answer: one was my lie. "
						: left[0] + " fit every answer, " + left[1] + " all but one: ") + liar.strikes() + " strikes to go. " + guessesLeft(liar.guessesLeft()) + ".");
			}
			break;
		}
		repaint();
	}

	/** After the game: which answer lied, or that the number was found before it could. */
	private String lieText() {
		int lie = liar.lie();
		if (lie < 0) {
			return "You found it before I lied.";
		}
		int answer = liar.answers().get(lie);
		return "My lie was answer " + (lie + 1) + ": I said " + (answer > 0 ? "higher" : "lower") + " than " + liar.guesses().get(lie) + ".";
	}

	private void codeGuess(int number) {
		if (code.isOver()) {
			startCode();
			return;
		}
		switch (code.guess(number)) {
		case BAD:
			notice("Guess four different digits from 1 to 9, as 1234. Not counted.");
			return;
		case REPEAT:
			notice(number + " was guessed already. Not counted.");
			return;
		case FOUND:
			int count = code.guesses().size();
			if (challenge != null) {
				int theirs = challenge.guesses().size();
				say(count < theirs ? "You beat your friend: " + guesses(count) + " to " + theirs
						: count == theirs ? "A tie with your friend: " + guesses(count) + " each"
								: "Your friend wins: " + theirs + " guesses to your " + count, count <= theirs ? RIGHT : GOLD,
						"Their path is gold in hindsight. Send it back, or Enter plays a new code.");
			} else {
				say("Cracked it: " + number + " in " + guesses(count) + "!", RIGHT, "Send it to a friend to beat, or Enter plays a new code.");
			}
			modeChanged.run(); // Challenge a friend shows
			break;
		default:
			int answer = code.answers().get(code.answers().size() - 1), left = code.left();
			if (code.isOver()) {
				say("Out of guesses. It was " + code.code(), HIGH, (challenge != null ? "Your friend cracked it in " + guesses(challenge.guesses().size()) + ". "
						: "") + "Press Enter or click the board for a new code.");
			} else {
				say(number + ": " + answer / 10 + " right, " + answer % 10 + " in the wrong place", answer / 10 > 0 ? RIGHT : answer % 10 > 0 ? GOLD : TEXT,
						coachText(code) + " " + guessesLeft(code.guessesLeft()) + ".");
			}
			break;
		}
		repaint();
	}

	/** Codes: crack the computer's code, or hide yours for it to crack (a new round either way). */
	public void toggleCodeSide() {
		if (isCode()) {
			codeYours = !codeYours;
			startCode();
		}
	}

	/** I crack yours: {@code text} is your answer to the computer's guess, as two digits (right place, then wrong place). */
	public void answerCode(String text) {
		if (code.isOver()) {
			startCode();
			return;
		}
		int answer = CodebreakView.answerOf(text), asked = code.ask();
		if (answer < 0) {
			notice("Answer with two digits, each 0 to 4: 12 is 1 in the right place, 2 in the wrong place.");
			return;
		}
		int count = code.guesses().size() + 1;
		code.answerAsked(answer);
		if (code.isFound()) {
			say("Your code is " + asked + "!", RIGHT, "Cracked in " + guesses(count) + ". Enter plays again, or Give me a code to crack.");
		} else if (code.isCaught()) {
			say("Wait, no code fits!", HIGH, "No four different digits give all those answers. Did you count right? Enter plays again.");
		} else {
			int left = code.left();
			say("Is it " + code.ask() + "?", TEXT, (left == 1 ? "Only one code fits" : Level.commas(left) + " codes fit") + " your answers. Right place, then wrong place.");
		}
		repaint();
	}

	/** The latest guess read against the best one, with how many codes fit after it. */
	private static String coachText(Codebreak code) {
		int i = code.guesses().size() - 1, left = code.left();
		int[] best = code.bestBefore(i);
		String fit = Level.commas(left) + (left == 1 ? " code fits" : " codes fit");
		String bestText = best[0] + (best[1] == 0 ? " would have cracked it." : " risked only " + Level.commas(best[1]) + ".");
		switch (code.coach(i)) {
		case SHARP:
			return "Sharp: " + fit + ", and no guess could promise fewer.";
		case LUCKY:
			return "Lucky: " + fit + ", but it risked " + Level.commas(Codebreak.worst(code.guesses().get(i), code.before(i), Integer.MAX_VALUE)) + "; " + bestText;
		default:
			return "Costly: " + fit + "; " + bestText;
		}
	}

	/** Half of {@code twice}, as "49" or "49.5". */
	static String half(int twice) {
		return twice / 2 + (twice % 2 == 0 ? "" : ".5");
	}

	// ---- Duel ----

	private void duelGuess(int number) {
		if (duel.isOver()) {
			startDuel();
			return;
		}
		if (duel.isHiding()) {
			if (duel.hide(number)) {
				say("Round 1: your guess", TEXT, "Its number is from 1 to " + Duel.MAX + ". Type a guess or click your line.");
				switched(4);
			} else {
				notice("Hide a number from 1 to " + Duel.MAX + ".");
			}
			repaint();
			return;
		}
		if (!duel.isYourTurn()) {
			notice("Wait for the computer's guess.");
			return;
		}
		Game yours = duel.yours();
		String range = "Its number is from " + yours.low() + " to " + yours.high() + ".";
		switch (duel.guess(number)) {
		case OUT_OF_RANGE:
			say("Out of range", WARN, "Guess a number from 1 to " + Duel.MAX + ". Not counted.");
			break;
		case RULED_OUT:
			say(number + " is already ruled out", WARN, range + " Not counted.");
			break;
		case CORRECT:
			say("Found it: " + number + " in " + guesses(yours.getGuesses()) + "!", RIGHT, "The computer has this round's guess to tie...");
			computerThinks();
			break;
		default:
			boolean low = number < yours.number();
			say(number + (low ? " is too low" : " is too high"), low ? LOW : HIGH, "Its number is from " + yours.low() + " to "
					+ yours.high() + ". The computer is guessing yours...");
			computerThinks();
			break;
		}
		repaint();
	}

	private void computerThinks() {
		duelView.moved();
		computerTurn.restart();
	}

	private void computerGuesses() {
		if (!isDuel() || !duel.isComputersTurn()) {
			return;
		}
		int guess = duel.computerGuess();
		duelView.moved();
		Game yours = duel.yours(), its = duel.its();
		if (duel.isOver()) {
			records.add(duel.result());
			String rematch = " Enter or a click on the line for a rematch.";
			switch (duel.result()) {
			case WON:
				say("You win! " + yours.number() + " in " + guesses(yours.getGuesses()), RIGHT,
						"The computer had your " + duel.hidden() + " down to " + its.low() + "-" + its.high() + "." + rematch);
				break;
			case DRAWN:
				say("A draw: both found in " + guesses(yours.getGuesses()), GOLD, "It guessed your " + duel.hidden() + " too." + rematch);
				break;
			default:
				say("The computer found your " + duel.hidden() + " in " + guesses(its.getGuesses()), HIGH, "Its number was " + yours.number()
						+ "." + rematch);
				break;
			}
		} else {
			String verdict = guess < duel.hidden() ? "too low" : "too high";
			say("Round " + duel.round() + ": your guess", TEXT, "It guessed " + guess + ", " + verdict + ". Its number is from "
					+ yours.low() + " to " + yours.high() + ".");
		}
		repaint();
	}

	private static String guesses(int count) {
		return count + (count == 1 ? " guess" : " guesses");
	}

	// ---- You pick ----

	/** You pick: allow one lie, or go back to the truth (a new round either way). */
	public void toggleLies() {
		if (isPicking()) {
			lying = !lying;
			startPicking();
		}
	}

	public boolean isLying() {
		return lying;
	}

	private void askReader() {
		if (reader.allowsLie()) {
			askLiar();
		} else if (reader.isFound()) {
			int guesses = reader.guesses().size();
			say("Your number is " + reader.guess() + "!", RIGHT, "Found in " + guesses + (guesses == 1 ? " guess" : " guesses")
					+ ". Guessing the middle never needs more than " + MindReader.par() + ".");
		} else if (reader.isCaught()) {
			say("Wait, that can't be!", HIGH, caughtReason() + " Did your number change?");
		} else {
			int number = reader.guesses().size();
			say("Is it " + reader.guess() + "?", TEXT, number == 1
					? "Think of a number from 1 to " + MindReader.MAX + ". Is yours lower, higher, or this one?"
					: "Guess " + number + ". It is from " + reader.low() + " to " + reader.high() + ", if you told the truth.");
		}
	}

	private void askLiar() {
		int number = reader.guesses().size();
		if (reader.isFound()) {
			int lie = reader.lie();
			int guess = reader.guess();
			say("Your number is " + guess + "!", RIGHT, lie < 0 ? "Found in " + guesses(number) + ", and you told the truth every time."
					: "Found in " + guesses(number) + ". Your lie was answer " + (lie + 1) + ": " + guess + " is not " + (reader.answers().get(lie) > 0 ? "higher" : "lower")
							+ " than " + reader.guesses().get(lie) + ".");
		} else if (reader.isCaught()) {
			say("That's two lies!", HIGH, "Every number breaks at least two of your answers. One lie is allowed.");
		} else {
			say("Is it " + reader.guess() + "?", TEXT, number == 1
					? "Think of a number from 1 to " + MindReader.MAX + ". Lie once if you like: I will still find it in " + MindReader.LIAR_PAR + "."
					: "Guess " + number + ". Green fits every answer, orange all but one.");
		}
	}

	private String caughtReason() {
		if (reader.high() < 1) {
			return "You said lower than 1.";
		}
		if (reader.low() > MindReader.MAX) {
			return "You said higher than " + MindReader.MAX + ".";
		}
		return "You said higher than " + (reader.low() - 1) + " and lower than " + (reader.high() + 1) + ".";
	}

	public void higher() {
		answer(1);
	}

	public void lower() {
		answer(-1);
	}

	public void correct() {
		answer(0);
	}

	private void answer(int direction) {
		if (!isPicking()) {
			return;
		}
		if (reader.isOver()) {
			startPicking();
			return;
		}
		if (direction > 0) {
			reader.higher();
		} else if (direction < 0) {
			reader.lower();
		} else {
			reader.correct();
		}
		askReader();
		slide.start();
		repaint();
	}

	// ---- Magic ----

	private void askMagic() {
		if (!magic.isDone()) {
			int card = magic.current() + 1;
			say("Is your number on this card?", TEXT, card == 1
					? "Think of a number from 1 to " + MagicCards.MAX + " and keep it secret. Card 1 of " + MagicCards.CARDS + "."
					: "Card " + card + " of " + MagicCards.CARDS + ". Just yes or no, I will do the rest.");
		} else if (magic.number() == 0) {
			say("Not on any card?", HIGH, "Every number from 1 to " + MagicCards.MAX + " is on at least one card. Enter tries again.");
		} else if (magicView.isExplaining()) {
			say("How it works", GOLD, "Each card's smallest number is its key. Add the keys of the cards you said yes to.");
		} else {
			say("Your number is " + magic.number() + "!", RIGHT, "Read from six yes or no answers. S shows how, Enter does it again.");
		}
	}

	/** Your number is ({@code yes}) or is not on the card shown; after the reveal, either one starts again. */
	public void magicAnswer(boolean yes) {
		if (!isMagic()) {
			return;
		}
		if (magicView.isFlipping()) {
			return; // a quick second click on No or Yes must not skip the reveal
		}
		if (magic.isDone()) {
			startMagic();
			return;
		}
		magic.answer(yes);
		magicView.dealt(magic.isDone() && magic.number() > 0);
		askMagic();
		repaint();
		if (magic.isDone()) {
			modeChanged.run();
		}
	}

	/** After the reveal: shows or hides how the trick works. */
	public void explain() {
		if (canExplain()) {
			magicView.toggleExplaining();
			askMagic();
			repaint();
			modeChanged.run();
		}
	}

	/** True after the reveal of a number (not after answers that put it on no card). */
	public boolean canExplain() {
		return isMagic() && magic.isDone() && magic.number() > 0;
	}

	public boolean isExplaining() {
		return isMagic() && magicView.isExplaining();
	}

	// ---- mouse ----

	private void openTab(int index) {
		if (index >= DUEL_TAB) {
			records.tried(GAMES[index - DUEL_TAB]);
		}
		if (index == LIAR_TAB) {
			startLiar();
			return;
		}
		if (index == CODE_TAB) {
			startCode();
			return;
		}
		if (index == WARM_TAB) {
			startWarm();
			return;
		}
		if (index == MAGIC_TAB) {
			startMagic();
			return;
		}
		if (index == PICK_TAB) {
			startPicking();
			return;
		}
		if (index == DUEL_TAB) {
			startDuel();
			return;
		}
		Level target = Level.values()[index];
		if (records.isOpen(target)) {
			start(target);
		} else {
			notice(lockText(index));
		}
	}

	private static String lockText(int index) {
		return "Win " + Level.values()[index - 1].label() + " with " + Records.STARS_TO_OPEN + " stars (par + 2 or better) to open "
				+ Level.values()[index].label() + ".";
	}

	/** What the tab at {@code index} holds, said in the subline while the pointer is on it. */
	private String pitch(int index) {
		if (index >= DUEL_TAB) {
			return GAME_PITCHES[index - DUEL_TAB];
		}
		Level target = Level.values()[index];
		if (!records.isOpen(target)) {
			return lockText(index);
		}
		int best = records.best(target);
		return "Find a number from 1 to " + Level.commas(target.max()) + ". Par " + target.par()
				+ (best > 0 ? ", your best " + best + "." : ", not won yet.");
	}

	/** The first of the six other games not opened yet, or -1. */
	private int nextUntried() {
		for (int i = DUEL_TAB; i <= LIAR_TAB; i++) {
			if (!records.isTried(GAMES[i - DUEL_TAB])) {
				return i;
			}
		}
		return -1;
	}

	private void click(int x, int y) {
		requestFocusInWindow();
		layOut();
		for (int i = 0; i < tabs.size(); i++) {
			if (tabs.get(i).contains(x, y)) {
				openTab(i);
				return;
			}
		}
		y -= shift();
		if (isCode()) {
			if (code.isOver() && y > TABS_Y + TAB_HEIGHT) {
				again();
			}
			return;
		}
		if (isLiar()) {
			int number = liarView.numberAt(x, y);
			if (number > 0 || liar.isOver() && y > TABS_Y + TAB_HEIGHT) {
				guess(number);
				liarView.hover(liar, x, y);
			}
			return;
		}
		if (isWarm()) {
			int number = warmView.numberAt(x, y);
			if (number > 0 || warm.isOver() && y > TABS_Y + TAB_HEIGHT) {
				guess(number);
				warmView.hover(warm, x, y);
			}
			return;
		}
		if (isDuel()) {
			int number = duelView.numberAt(duel, x, y);
			if (number > 0 || duel.isOver() && y > TABS_Y + TAB_HEIGHT) {
				guess(number);
			}
			return;
		}
		if (zoom.contains(x, y) && !isPicking() && !isMagic()) {
			guess(numberAt(x));
		}
	}

	private void hover(int x, int y) {
		layOut();
		int tab = -1;
		for (int i = 0; i < tabs.size(); i++) {
			if (tabs.get(i).contains(x, y)) {
				tab = i;
			}
		}
		y -= shift();
		if (isLiar()) {
			boolean changed = liarView.hover(liar, x, y);
			if (tab != hoverTab || changed) {
				hoverTab = tab;
				setCursor(Cursor.getPredefinedCursor(tab >= 0 || liarView.hoverNumber() > 0 ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
				repaint();
			}
			return;
		}
		if (isWarm()) {
			boolean changed = warmView.hover(warm, x, y);
			if (tab != hoverTab || changed) {
				hoverTab = tab;
				setCursor(Cursor.getPredefinedCursor(tab >= 0 || warmView.hoverNumber() > 0 ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
				repaint();
			}
			return;
		}
		if (isDuel()) {
			boolean changed = duelView.hover(duel, x, y);
			if (tab != hoverTab || changed) {
				hoverTab = tab;
				setCursor(Cursor.getPredefinedCursor(tab >= 0 || duelView.hoverNumber(duel) > 0 ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
				repaint();
			}
			return;
		}
		int over = zoom.contains(x, y) ? x : -1;
		if (tab != hoverTab || over != hoverX) {
			hoverTab = tab;
			hoverX = over;
			setCursor(Cursor.getPredefinedCursor(tab >= 0 || hoverNumber() > 0 ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
			repaint();
		}
	}

	/** The number a click on the zoomed line would guess now, or 0. */
	private int hoverNumber() {
		return hoverX >= 0 && game != null && !isOver() ? numberAt(hoverX) : 0;
	}

	/** The number the zoomed line marks: the one under the pointer, else the typed one while it is still possible. */
	private int shown() {
		int hover = hoverNumber();
		return hover > 0 || game == null || isOver() || isPicking() || isMagic() || typed < low() || typed > high() ? hover : typed;
	}

	/** Follows the text field: marks the typed number on the line, in every game you type into. */
	public void preview(String text) {
		try {
			typed = Math.max(0, Integer.parseInt(text.trim().replace(",", "")));
		} catch (NumberFormatException e) {
			typed = 0;
		}
		duelView.type(typed);
		warmView.type(typed);
		liarView.type(typed);
		codeView.type(typed, text.trim().replace(",", ""));
		repaint();
	}

	/** The still possible number under {@code x} on the zoomed line, as it is drawn now (mid-zoom too). */
	private int numberAt(int x) {
		return numberOn(x, zoom, shownLow - 1, shownHigh, low(), high());
	}

	/** The number under {@code x} on {@code line} showing {@code from} to {@code to} (number n covers n - 1 to n), kept within {@code low} to {@code high}. */
	static int numberOn(int x, Rectangle line, double from, double to, int low, int high) {
		long number = (long) Math.floor(from + (x - line.x) * (to - from) / line.width) + 1;
		return (int) Math.max(low, Math.min(high, number));
	}

	// ---- drawing ----

	private void step() {
		double low = low(), high = high();
		shownLow += (low - shownLow) * 0.22;
		shownHigh += (high - shownHigh) * 0.22;
		if (Math.abs(shownLow - low) < 0.01 * max() / getWidth() + 0.01 && Math.abs(shownHigh - high) < 0.01 * max() / getWidth() + 0.01) {
			shownLow = low;
			shownHigh = high;
			slide.stop();
		}
		repaint();
	}

	private void layOut() {
		int width = getWidth();
		tabs.clear();
		if (narrow) {
			// The five ranges on one row, the six other games on the next.
			addTabs(0, DUEL_TAB, TABS_Y);
			addTabs(DUEL_TAB, LIAR_TAB + 1 - DUEL_TAB, TABS_Y + TAB_HEIGHT + 6);
		} else {
			addTabs(0, LIAR_TAB + 1, TABS_Y);
		}
		zoom = new Rectangle(MARGIN, ZOOM_Y, width - 2 * MARGIN, ZOOM_HEIGHT);
	}

	private void addTabs(int first, int count, int y) {
		int gap = 6;
		int tabWidth = (getWidth() - 2 * MARGIN - gap * (count - 1)) / count;
		for (int i = 0; i < count; i++) {
			tabs.add(new Rectangle(MARGIN + i * (tabWidth + gap), y, tabWidth, TAB_HEIGHT));
		}
	}

	/** How far below its wide-screen place everything under the tabs and the subline is drawn. */
	private int shift() {
		return narrow ? NARROW_SHIFT : 0;
	}

	/** Draws {@code text} in the current font, made smaller (down to 9 pt) until it fits {@code width}. */
	static void drawFitted(Graphics2D g, String text, int x, int y, int width) {
		Font font = g.getFont();
		for (int size = font.getSize(); size > 9 && g.getFontMetrics().stringWidth(text) > width; size--) {
			g.setFont(new Font(font.getName(), font.getStyle(), size - 1));
		}
		g.drawString(text, x, y);
		g.setFont(font);
	}

	/** The subline: on a narrow screen, broken at a space onto a second line when it is too wide for one. */
	private void paintSubline(Graphics2D g, String text, int y) {
		int width = getWidth() - 2 * MARGIN;
		FontMetrics metrics = g.getFontMetrics();
		if (!narrow || metrics.stringWidth(text) <= width) {
			drawFitted(g, text, MARGIN, y, width);
			return;
		}
		int cut = text.length();
		while (cut > 0 && (text.charAt(cut - 1) != ' ' || metrics.stringWidth(text.substring(0, cut - 1)) > width)) {
			cut--;
		}
		if (cut == 0) {
			cut = text.length() / 2;
		}
		g.drawString(text.substring(0, cut).trim(), MARGIN, y);
		drawFitted(g, text.substring(cut).trim(), MARGIN, y + 16, width);
	}

	@Override
	protected void paintComponent(Graphics graphics) {
		super.paintComponent(graphics);
		Graphics2D g = (Graphics2D) graphics;
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
		layOut();
		g.setColor(BACKGROUND);
		g.fillRect(0, 0, getWidth(), getHeight());
		paintTabs(g);
		int rows = narrow ? TAB_HEIGHT + 6 : 0;
		// The trick keeps its secret while the last card turns over.
		boolean flipping = isMagic() && magicView.isFlipping();
		g.setColor(flipping ? GOLD : headlineColor);
		g.setFont(new Font("SansSerif", Font.BOLD, 22));
		drawFitted(g, flipping ? "Let me see..." : headline, MARGIN, 86 + rows, getWidth() - 2 * MARGIN);
		// The pointer on another tab says what that tab holds, in place of the subline.
		boolean pitching = hoverTab >= 0 && hoverTab != tab();
		g.setColor(pitching ? GOLD : SOFT);
		g.setFont(new Font("SansSerif", Font.PLAIN, 13));
		paintSubline(g, pitching ? pitch(hoverTab) : flipping ? "" : subline, 108 + rows);
		// Everything below is laid out for the wide board; on a narrow one it moves down as a whole.
		g.translate(0, shift());
		int bottom = getHeight() - shift();
		if (isMagic()) {
			magicView.paint(g, magic, new Rectangle(MARGIN, 122, getWidth() - 2 * MARGIN, bottom - 122 - 12));
			return;
		}
		if (isCode()) {
			codeView.paint(g, code, challenge != null ? challenge.guesses() : null, new Rectangle(MARGIN, 122, getWidth() - 2 * MARGIN, bottom - 122 - 12));
			return;
		}
		if (isLiar()) {
			liarView.paint(g, liar, new Rectangle(MARGIN, 122, getWidth() - 2 * MARGIN, bottom - 122 - 12));
			return;
		}
		if (isWarm()) {
			warmView.paint(g, warm, new Rectangle(MARGIN, 122, getWidth() - 2 * MARGIN, bottom - 122 - 12));
			return;
		}
		if (isDuel()) {
			duelView.paint(g, duel, records, new Rectangle(MARGIN, 122, getWidth() - 2 * MARGIN, bottom - 122 - 12));
			return;
		}
		paintGuessMeter(g);
		if (!isPicking() && game.isOver()) {
			paintHindsight(g);
		} else {
			paintFullLine(g);
			paintZoom(g);
		}
		paintChips(g);
	}

	private void paintTabs(Graphics2D g) {
		// When a game ends, the first game not yet opened is ringed in gold, an invitation to try it next.
		int glow = isOver() ? nextUntried() : -1;
		for (int i = 0; i < tabs.size(); i++) {
			Rectangle tab = tabs.get(i);
			boolean duelTab = i == DUEL_TAB;
			boolean picking = i == PICK_TAB;
			boolean magicTab = i == MAGIC_TAB;
			boolean warmTab = i == WARM_TAB;
			boolean codeTab = i == CODE_TAB;
			boolean liarTab = i == LIAR_TAB;
			Level tabLevel = i < DUEL_TAB ? Level.values()[i] : null;
			boolean selected = i == tab();
			boolean open = tabLevel == null || records.isOpen(tabLevel);
			g.setColor(selected ? SELECTED : i == hoverTab ? CARD_HOVER : CARD);
			g.fillRoundRect(tab.x, tab.y, tab.width, tab.height, 10, 10);
			if (selected) {
				g.setColor(POSSIBLE);
				g.fillRoundRect(tab.x + 8, tab.y + tab.height - 3, tab.width - 16, 3, 3, 3);
			}
			if (i >= DUEL_TAB && !records.isTried(GAMES[i - DUEL_TAB])) {
				// Still new: a gold ring round the tab when it is the one to try next, and a gold badge on its corner,
				// edged in the background so it stays clear of the tab's name.
				g.setColor(GOLD);
				if (i == glow) {
					Stroke stroke = g.getStroke();
					g.setStroke(new BasicStroke(2f));
					g.drawRoundRect(tab.x + 1, tab.y + 1, tab.width - 2, tab.height - 2, 10, 10);
					g.setStroke(stroke);
				}
				g.setColor(BACKGROUND);
				g.fillOval(tab.x + tab.width - 8, tab.y - 3, 11, 11);
				g.setColor(GOLD);
				g.fillOval(tab.x + tab.width - 6, tab.y - 1, 7, 7);
			}
			g.setFont(new Font("SansSerif", Font.BOLD, 13));
			g.setColor(open ? TEXT : DIM);
			String label = liarTab ? "Liar" : codeTab ? "Codes" : warmTab ? "Hot & cold" : duelTab ? "Duel" : picking ? "You pick" : magicTab ? "Magic" : tabLevel.label();
			if (g.getFontMetrics().stringWidth(label) > tab.width - 6) {
				g.setFont(new Font("SansSerif", Font.BOLD, 11));
			}
			FontMetrics metrics = g.getFontMetrics();
			drawFitted(g, label, tab.x + Math.max(3, (tab.width - metrics.stringWidth(label)) / 2), tab.y + 19, tab.width - 6);
			int centerX = tab.x + tab.width / 2;
			if (tabLevel == null) {
				g.setFont(new Font("SansSerif", Font.PLAIN, 11));
				g.setColor(SOFT);
				String sub = liarTab ? "One lie" : codeTab ? "Crack it" : warmTab ? "Warmer?" : duelTab ? "Race me" : picking ? "I guess yours" : "Card trick";
				int subWidth = Math.min(g.getFontMetrics().stringWidth(sub), tab.width - 4);
				drawFitted(g, sub, centerX - subWidth / 2, tab.y + 35, tab.width - 4);
			} else if (!open) {
				paintLock(g, centerX, tab.y + 31);
			} else {
				int stars = records.stars(tabLevel);
				for (int s = 0; s < 3; s++) {
					paintStar(g, centerX - 16 + s * 16, tab.y + 31, 6, s < stars ? GOLD : DIM);
				}
			}
		}
	}

	/** Dots for the guesses allowed: used ones filled, par marked by a gap. */
	private void paintGuessMeter(Graphics2D g) {
		if (isPicking()) {
			return;
		}
		int limit = level.limit();
		int used = game.getGuesses();
		int size = 9, gap = 4;
		int x = MARGIN;
		int y = 117;
		for (int i = 0; i < limit; i++) {
			int dotX = x + i * (size + gap) + (i >= level.par() ? 6 : 0);
			boolean usedDot = i < used;
			boolean par = i < level.par();
			g.setColor(usedDot ? (game.isFound() && i == used - 1 ? RIGHT : par ? SOFT : WARN) : par ? RULED_OUT : CARD);
			g.fillOval(dotX, y, size, size);
			if (!usedDot) {
				g.setColor(par ? DIM : WARN.darker().darker());
				g.drawOval(dotX, y, size, size);
			}
			if (challenge != null && i == challenge.guesses().size() - 1) {
				// The friend's count: find it by this dot to tie, before it to win.
				g.setColor(GOLD);
				g.drawOval(dotX - 3, y - 3, size + 6, size + 6);
			}
		}
	}

	private int xOn(Rectangle line, double value, double from, double to) {
		if (to <= from) {
			return line.x + line.width / 2;
		}
		return (int) Math.round(line.x + (value - from) / (to - from) * line.width);
	}

	private void paintFullLine(Graphics2D g) {
		Rectangle line = new Rectangle(MARGIN, FULL_Y, getWidth() - 2 * MARGIN, BAR_HEIGHT);
		int max = max();
		g.setColor(RULED_OUT);
		g.fillRoundRect(line.x, line.y, line.width, line.height, BAR_HEIGHT, BAR_HEIGHT);
		// Each number owns a slice of the line: number n covers n - 1 to n.
		int left = xOn(line, shownLow - 1, 0, max);
		int right = Math.max(left + 3, xOn(line, shownHigh, 0, max));
		boolean caught = isPicking() && reader.isCaught();
		if (isPicking() && reader.allowsLie() && !isOver()) {
			// Not one stretch: numbers drop out only on their second broken answer.
			for (int n = 1; n <= max; n++) {
				if (reader.isPossible(n)) {
					int x0 = xOn(line, n - 1, 0, max);
					g.setColor(reader.broken(n) == 0 ? POSSIBLE : ONE_LIE);
					g.fillRect(x0, line.y, Math.max(1, xOn(line, n, 0, max) - x0), line.height);
				}
			}
		} else if (!caught) {
			g.setColor(isOver() ? RIGHT : POSSIBLE);
			g.fillRoundRect(left, line.y, right - left, line.height, 6, 6);
		}
		g.setFont(new Font("SansSerif", Font.PLAIN, 11));
		g.setColor(SOFT);
		g.drawString("1", line.x + 4, line.y + line.height + 14);
		String end = Level.commas(max);
		g.drawString(end, line.x + line.width - 4 - g.getFontMetrics().stringWidth(end), line.y + line.height + 14);
		// A marker over the line for each guess, the latest one labelled.
		List<Integer> guesses = guesses();
		for (int i = 0; i < guesses.size(); i++) {
			int guess = guesses.get(i);
			int x = xOn(line, guess - 0.5, 0, max);
			g.setColor(chipColor(i));
			g.fillPolygon(new int[] { x - 4, x + 4, x }, new int[] { line.y - 8, line.y - 8, line.y - 1 }, 3);
			if (i == guesses.size() - 1) {
				String label = Level.commas(guess);
				int width = g.getFontMetrics().stringWidth(label);
				int labelX = Math.max(line.x, Math.min(line.x + line.width - width, x - width / 2));
				g.drawString(label, labelX, line.y - 11);
			}
		}
		// The magnifier: the lit part of the top line opens out into the zoomed line below.
		if (!caught) {
			g.setColor(POSSIBLE_DARK);
			g.drawLine(left, line.y + line.height + 1, zoom.x, zoom.y - 2);
			g.drawLine(right, line.y + line.height + 1, zoom.x + zoom.width, zoom.y - 2);
		}
	}

	/**
	 * After the game, in place of the number lines: how many numbers were left after each guess (on a log scale, so
	 * every halving is the same step down), yours beside the halving search's for the same number.
	 */
	private void paintHindsight(Graphics2D g) {
		int number = game.number();
		List<Integer> halving = Hindsight.halving(level, number);
		List<Long> yours = Hindsight.left(level, number, game.guesses());
		List<Long> theirs = Hindsight.left(level, number, halving);
		List<Hindsight.Read> reads = Hindsight.reads(level, number, game.guesses());
		List<Long> friend = challenge != null ? Hindsight.left(level, number, challenge.guesses()) : null;
		Rectangle box = new Rectangle(MARGIN, 134, getWidth() - 2 * MARGIN, 120);
		g.setColor(CARD);
		g.fillRoundRect(box.x, box.y, box.width, box.height, 10, 10);
		Rectangle plot = new Rectangle(box.x + 62, box.y + 46, box.width - 84, box.height - 58);
		int steps = Math.max(Math.max(yours.size(), theirs.size()), friend != null ? friend.size() : 0) - 1;
		g.setFont(new Font("SansSerif", Font.BOLD, 13));
		g.setColor(TEXT);
		drawFitted(g, hindsightSummary(halving.size()), box.x + 12, box.y + 20, box.width - (narrow ? 24 : 170));
		g.setFont(new Font("SansSerif", Font.PLAIN, 11));
		g.setColor(SOFT);
		int[] counts = new int[3];
		for (Hindsight.Read read : reads) {
			counts[read.ordinal()]++;
		}
		drawFitted(g, counts[0] + " halved, " + counts[1] + " lucky, " + counts[2] + " costly. Steep drops are lucky, shallow ones cost guesses.",
				box.x + 12, box.y + 36, box.width - 24);
		g.drawString(Level.commas(level.max()), plot.x - 8 - g.getFontMetrics().stringWidth(Level.commas(level.max())), plot.y + 4);
		g.drawString("found", plot.x - 8 - g.getFontMetrics().stringWidth("found"), plot.y + plot.height + 4);
		g.setColor(RULED_OUT);
		g.drawLine(plot.x, plot.y + plot.height, plot.x + plot.width, plot.y + plot.height);
		g.setStroke(new BasicStroke(2f));
		paintPath(g, theirs, plot, steps, DIM);
		if (friend != null) {
			paintPath(g, friend, plot, steps, GOLD);
		}
		g.setStroke(new BasicStroke(3f));
		paintPath(g, yours, plot, steps, POSSIBLE);
		g.setStroke(new BasicStroke(1f));
		for (int i = 0; i <= steps; i++) {
			int x = plot.x + plot.width * i / steps;
			if (i < theirs.size()) {
				g.setColor(DIM);
				g.fillOval(x - 3, yOn(plot, theirs.get(i)) - 3, 7, 7);
			}
			if (friend != null && i < friend.size()) {
				g.setColor(GOLD);
				g.drawOval(x - 4, yOn(plot, friend.get(i)) - 4, 8, 8);
			}
			if (i < yours.size()) {
				boolean last = i == yours.size() - 1;
				g.setColor(i == 0 ? POSSIBLE : last && !game.isFound() ? HIGH : readColor(reads.get(i - 1)));
				g.fillOval(x - 5, yOn(plot, yours.get(i)) - 5, 11, 11);
			}
		}
		// The key, top right.
		// On a narrow board the lines above take the box's width, so the key moves into the plot's bottom left, which the paths never cross.
		int keyX = narrow ? plot.x + 10 : box.x + box.width - 150, keyY = narrow ? plot.y + plot.height - (friend != null ? 22 : 6) : box.y + 16;
		g.setColor(POSSIBLE);
		g.fillRoundRect(keyX, keyY - 4, 18, 4, 3, 3);
		g.setColor(SOFT);
		g.drawString("You", keyX + 24, keyY);
		g.setColor(DIM);
		g.fillRoundRect(keyX + 56, keyY - 4, 18, 4, 3, 3);
		g.setColor(SOFT);
		g.drawString("Halving", keyX + 80, keyY);
		if (friend != null) {
			g.setColor(GOLD);
			g.fillRoundRect(keyX, keyY + 12, 18, 4, 3, 3);
			g.setColor(SOFT);
			g.drawString("Friend", keyX + 24, keyY + 16);
		}
	}

	/** The line under the game: yours against always guessing the middle. */
	private String hindsightSummary(int halving) {
		int yours = game.getGuesses();
		String number = Level.commas(game.number());
		String takes = "Halving finds " + number + " in " + guesses(halving);
		if (!game.isFound()) {
			return takes + ".";
		}
		if (yours < halving) {
			return "Luck saved you " + guesses(halving - yours) + ". " + takes + ".";
		}
		if (yours == halving) {
			return "Even with halving: it finds " + number + " in " + guesses(halving) + " too.";
		}
		return takes + ": " + (yours - halving) + " fewer than you.";
	}

	/** {@code left} numbers on a log scale: the whole range at the top, the number found at the bottom. */
	private int yOn(Rectangle plot, long left) {
		double scale = Math.log(left + 1) / Math.log(level.max() + 1.0);
		return (int) Math.round(plot.y + plot.height * (1 - scale));
	}

	private void paintPath(Graphics2D g, List<Long> left, Rectangle plot, int steps, Color color) {
		g.setColor(color);
		for (int i = 1; i < left.size(); i++) {
			g.drawLine(plot.x + plot.width * (i - 1) / steps, yOn(plot, left.get(i - 1)), plot.x + plot.width * i / steps, yOn(plot, left.get(i)));
		}
	}

	private void paintZoom(Graphics2D g) {
		Rectangle line = zoom;
		g.setColor(CARD);
		g.fillRoundRect(line.x, line.y, line.width, line.height, 8, 8);
		if (isPicking() && reader.isCaught()) {
			g.setColor(HIGH);
			g.setFont(new Font("SansSerif", Font.BOLD, 14));
			String text = "No number fits those answers";
			g.drawString(text, line.x + (line.width - g.getFontMetrics().stringWidth(text)) / 2, line.y + 23);
			paintZoomEnds(g, "", "");
			return;
		}
		int low = low(), high = high();
		// The line shows what the top line's lit part shows: after a guess it zooms in, and the cut-off side slides away in the colour of the answer that cut it.
		double from = shownLow - 1, to = shownHigh, count = to - from;
		int latest = guesses().isEmpty() ? 0 : guesses().get(guesses().size() - 1);
		g.setFont(new Font("SansSerif", Font.BOLD, 12));
		FontMetrics metrics = g.getFontMetrics();
		Shape clip = g.getClip();
		g.clipRect(line.x, line.y, line.width, line.height);
		if (count <= line.width / 4) {
			// Few enough to draw one cell per number.
			boolean labels = metrics.stringWidth(Level.commas(high)) + 4 <= line.width / count;
			for (int number = Math.max(1, (int) Math.floor(from) + 1); number <= Math.min(max(), (int) Math.ceil(to)); number++) {
				int x0 = xOn(line, number - 1, from, to), x1 = xOn(line, number, from, to);
				boolean cut = number < low || number > high;
				g.setColor(cut ? cutColor(number, latest) : cellColor(number));
				g.fillRoundRect(x0 + 1, line.y + 3, x1 - x0 - 2, line.height - 6, 6, 6);
				if (labels) {
					String label = Level.commas(number);
					g.setColor(cut ? SOFT : number == shown() || isOver() ? BACKGROUND : TEXT);
					g.drawString(label, (x0 + x1 - metrics.stringWidth(label)) / 2, line.y + 23);
				}
			}
		} else {
			int x0 = xOn(line, low - 1, from, to), x1 = xOn(line, high, from, to);
			if (x0 > line.x || x1 < line.x + line.width) {
				g.setColor(cutColor(low - 1, 0));
				g.fillRect(line.x, line.y + 3, x0 - line.x, line.height - 6);
				g.setColor(cutColor(high + 1, 0));
				g.fillRect(x1, line.y + 3, line.x + line.width - x1, line.height - 6);
				if (latest > 0) {
					int blade = xOn(line, latest - 0.5, from, to);
					g.setColor(cutColor(latest, latest));
					g.fillRect(blade - 2, line.y + 1, 4, line.height - 2);
				}
			}
			g.setColor(POSSIBLE_DARK);
			g.fillRoundRect(x0 + 1, line.y + 3, x1 - x0 - 2, line.height - 6, 6, 6);
			// Ticks every tenth of what is left.
			g.setColor(POSSIBLE);
			for (int i = 1; i < 10; i++) {
				int x = x0 + (x1 - x0) * i / 10;
				g.fillRect(x, line.y + (i == 5 ? 6 : 12), 1, line.height - (i == 5 ? 12 : 24));
			}
			if (shown() > 0) {
				int s0 = xOn(line, shown() - 1, from, to), s1 = xOn(line, shown(), from, to);
				g.setColor(GOLD);
				g.fillRect(s0, line.y + 3, Math.max(2, s1 - s0), line.height - 6);
			}
		}
		g.setClip(clip);
		if (isPicking() && !reader.isOver()) {
			int guess = reader.guess();
			int x = xOn(line, guess - 0.5, from, to);
			g.setColor(GOLD);
			g.fillPolygon(new int[] { x - 6, x + 6, x }, new int[] { line.y - 9, line.y - 9, line.y }, 3);
		}
		// The end numbers count along with the zoom.
		paintZoomEnds(g, low == high ? "" : Level.commas((int) Math.max(1, Math.round(shownLow))), low == high ? "" : Level.commas((int) Math.min(max(), Math.round(shownHigh))));
		if (shown() > 0) {
			paintBubble(g, shown(), xOn(line, shown() - 0.5, from, to), zoom);
		}
	}

	/** A number just ruled out, sliding off the zoomed line: blue below what is left, red above, and the guess that cut it lit. */
	private Color cutColor(int number, int latest) {
		Color side = number < low() ? LOW : HIGH;
		return number == latest ? side : new Color((side.getRed() + 2 * RULED_OUT.getRed()) / 3, (side.getGreen() + 2 * RULED_OUT.getGreen()) / 3,
				(side.getBlue() + 2 * RULED_OUT.getBlue()) / 3);
	}

	private Color cellColor(int number) {
		if (isOver()) {
			return RIGHT;
		}
		if (number == shown()) {
			return GOLD;
		}
		if (isPicking() && number == reader.guess()) {
			return SELECTED;
		}
		if (isPicking() && reader.allowsLie()) {
			return !reader.isPossible(number) ? RULED_OUT : reader.broken(number) == 0 ? POSSIBLE_DARK : ONE_LIE_DARK;
		}
		return POSSIBLE_DARK;
	}

	private void paintZoomEnds(Graphics2D g, String low, String high) {
		g.setFont(new Font("SansSerif", Font.PLAIN, 11));
		g.setColor(SOFT);
		int y = zoom.y + zoom.height + 14;
		g.drawString(low, zoom.x, y);
		g.drawString(high, zoom.x + zoom.width - g.getFontMetrics().stringWidth(high), y);
		String middle = isOver() ? "" : isPicking() ? "What is still possible" : typedNote();
		g.setColor(!isPicking() && typed > 0 && shown() == 0 ? WARN : SOFT); // a typed number Enter would not count
		g.drawString(middle, zoom.x + (zoom.width - g.getFontMetrics().stringWidth(middle)) / 2, y);
	}

	/** Under the lower line: what Enter would do with the typed number, so a wasted guess shows before it is made. */
	private String typedNote() {
		String note = hoverNumber() > 0 ? null : typedNote(typed, "guesses", low(), high(), level.max());
		return note != null ? note : "Click to guess";
	}

	/** What Enter would do with {@code typed} on a line of {@code low} to {@code high} in a range up to {@code max}; null when nothing is typed. */
	static String typedNote(int typed, String verb, int low, int high, int max) {
		if (typed == 0) {
			return null;
		}
		if (typed > max) {
			return Level.commas(typed) + " is out of range";
		}
		return typed < low || typed > high ? Level.commas(typed) + " is already ruled out" : "Enter " + verb + " " + Level.commas(typed);
	}

	/** The number under the pointer, in a bubble above {@code zoom}, the line it is on. */
	static void paintBubble(Graphics2D g, int number, int x, Rectangle zoom) {
		g.setFont(new Font("SansSerif", Font.BOLD, 14));
		String text = Level.commas(number);
		int width = g.getFontMetrics().stringWidth(text) + 16;
		int left = Math.max(zoom.x, Math.min(zoom.x + zoom.width - width, x - width / 2));
		int top = zoom.y - 30;
		g.setColor(GOLD);
		g.fillRoundRect(left, top, width, 24, 10, 10);
		g.fillPolygon(new int[] { x - 5, x + 5, x }, new int[] { top + 23, top + 23, top + 29 }, 3);
		g.setColor(BACKGROUND);
		g.drawString(text, left + 8, top + 17);
	}

	/** The colour of guess {@code index}: blue when too low, red when too high, green when right. */
	private Color chipColor(int index) {
		List<Integer> guesses = guesses();
		int guess = guesses.get(index);
		if (!isPicking()) {
			return guess < game.number() ? LOW : guess > game.number() ? HIGH : RIGHT;
		}
		if (index == reader.lie()) {
			return ONE_LIE;
		}
		if (index < reader.answers().size()) {
			return reader.answers().get(index) > 0 ? LOW : HIGH;
		}
		return reader.isFound() ? RIGHT : reader.isCaught() ? WARN : GOLD;
	}

	private void paintChips(Graphics2D g) {
		List<Integer> guesses = guesses();
		g.setFont(new Font("SansSerif", Font.BOLD, 12));
		FontMetrics metrics = g.getFontMetrics();
		int x = MARGIN, y = CHIPS_Y, height = 22;
		int right = getWidth() - MARGIN;
		if (isOver() && !(isPicking() && reader.isCaught())) {
			int stars = isPicking() ? 0 : game.stars();
			if (!isPicking()) {
				for (int s = 0; s < 3; s++) {
					paintStar(g, right - 72 + s * 26, y + 26, 11, s < stars ? GOLD : DIM);
				}
			}
		}
		List<Hindsight.Read> reads = isPicking() ? null : Hindsight.reads(level, game.number(), guesses);
		int[] widths = new int[guesses.size()];
		for (int i = 0; i < widths.length; i++) {
			widths[i] = metrics.stringWidth(Level.commas(guesses.get(i))) + 26;
		}
		for (int i = firstChip(widths, MARGIN, right - 90, (getHeight() - shift() - CHIPS_Y + 6) / (height + 6)); i < guesses.size(); i++) {
			String label = Level.commas(guesses.get(i));
			int width = metrics.stringWidth(label) + 26;
			if (x + width > right - 90) {
				x = MARGIN;
				y += height + 6;
			}
			Color color = chipColor(i);
			g.setColor(CARD);
			g.fillRoundRect(x, y, width, height, 10, 10);
			g.setColor(color);
			g.drawRoundRect(x, y, width - 1, height - 1, 10, 10);
			g.drawString(label, x + 8, y + 16);
			int arrowX = x + width - 11;
			// The lie, in its own colour, still points the way it was told.
			boolean up = color == LOW || color == ONE_LIE && reader.answers().get(i) > 0;
			if (up) {
				g.fillPolygon(new int[] { arrowX - 4, arrowX + 4, arrowX }, new int[] { y + 14, y + 14, y + 8 }, 3);
			} else if (color == HIGH || color == ONE_LIE) {
				g.fillPolygon(new int[] { arrowX - 4, arrowX + 4, arrowX }, new int[] { y + 8, y + 8, y + 14 }, 3);
			} else {
				g.fillOval(arrowX - 3, y + 8, 7, 7);
			}
			if (reads != null) {
				// How the guess narrowed it: teal halved, gold lucky, orange costly.
				g.setColor(readColor(reads.get(i)));
				g.fillRoundRect(x + 6, y + height + 1, width - 12, 3, 3, 3);
			}
			x += width + 6;
		}
	}

	/**
	 * The first chip to draw so the latest ones fit in {@code rows} rows from {@code left} to {@code right}: on a short
	 * board a long game's earliest chips give way.
	 */
	static int firstChip(int[] widths, int left, int right, int rows) {
		for (int first = 0; first < widths.length; first++) {
			int used = 1, x = left;
			for (int i = first; i < widths.length; i++) {
				if (x + widths[i] > right) {
					used++;
					x = left;
				}
				x += widths[i] + 6;
			}
			if (used <= Math.max(1, rows)) {
				return first;
			}
		}
		return Math.max(0, widths.length - 1);
	}

	static void paintStar(Graphics2D g, int centerX, int centerY, int radius, Color color) {
		int[] xs = new int[10], ys = new int[10];
		for (int i = 0; i < 10; i++) {
			double angle = -Math.PI / 2 + i * Math.PI / 5;
			double r = i % 2 == 0 ? radius : radius * 0.45;
			xs[i] = (int) Math.round(centerX + r * Math.cos(angle));
			ys[i] = (int) Math.round(centerY + r * Math.sin(angle));
		}
		g.setColor(color);
		g.fillPolygon(xs, ys, 10);
	}

	private static void paintLock(Graphics2D g, int centerX, int centerY) {
		g.setColor(DIM);
		g.drawRoundRect(centerX - 4, centerY - 8, 8, 10, 6, 6);
		g.fillRoundRect(centerX - 6, centerY - 3, 12, 9, 3, 3);
	}
}
