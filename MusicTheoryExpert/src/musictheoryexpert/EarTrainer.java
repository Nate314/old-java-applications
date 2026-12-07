package musictheoryexpert;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;

import javax.swing.JPanel;
import javax.swing.Timer;

import static musictheoryexpert.Look.*;

import musictheoryexpert.Notes.MusicalTerms;
import synthesizer.MySynthesizer;

/**
 * The Ear training tab: a list of drills on the left and the current round on the right. Play sounds the question,
 * the answer buttons (or keys 1 to 9, 0, - and =) name it, and the keyboard at the bottom shows the notes once it is
 * answered. A right answer moves on by itself; a wrong one plays the question again with its notes lit, then what the
 * answer picked would have sounded like from the same note, and every answer can then be heard to compare.
 */
@SuppressWarnings("serial")
public final class EarTrainer extends JPanel {
	private static final String CHOICE_KEYS = "1234567890-=";
	private static final int[] FANFARE = { 72, 76, 79, 84 };
	private static final int RIGHT_PAUSE_MILLIS = 1000;
	/** The gap between the right answer and yours after a wrong answer. */
	private static final int COMPARE_GAP_MILLIS = 450;
	/** The drill list's rows on a wide tab, eight of them under the header. */
	private static final int ROW_PITCH = 54;
	private final DrillRecords records;
	private final StepPlayer player;
	private final Random random = new Random();
	private Round round;
	/** False until the round's first question is played. */
	private boolean started;
	private int chosen = -1;
	/** The answer whose sound is playing after a wrong answer, -1, or REPLAY while a progression plays again. */
	private int hearing = -1;
	private static final int REPLAY = -2;
	private int[] sounding;
	private Timer pause;
	private boolean newBest;
	private Drill opened;
	private String notice = "";

	// Where things were last drawn, for the mouse.
	private final List<Rectangle> drillRows = new ArrayList<>();
	private final List<Rectangle> choiceBoxes = new ArrayList<>();
	private Rectangle playButton = new Rectangle();
	/** The baseline of the question's line. */
	private int promptY;
	private Rectangle againButton = new Rectangle();
	private Rectangle nextButton = new Rectangle();
	private Object hover;

	// Play it back: the tune's notes played right so far, the wrong one that ended it (or -1), and the typed keys.
	private final List<Integer> played = new ArrayList<>();
	private int missed = -1;
	private int typedBase = 60;
	private final Set<Integer> keysDown = new HashSet<>();
	private Rectangle keyboard = new Rectangle();
	private Rectangle tuneRow = new Rectangle();

	public EarTrainer(MySynthesizer synth, DrillRecords records) {
		this.records = records;
		this.player = new StepPlayer(synth, notes -> {
			sounding = notes;
			repaint();
		});
		setBackground(BACKGROUND);
		setFocusable(true);
		select(records.suggested());
		MouseAdapter mouse = new MouseAdapter() {
			@Override
			public void mousePressed(MouseEvent event) {
				requestFocusInWindow();
				int note = echo() && keyboard.contains(event.getPoint()) ? Look.keyAt(keyboard.x, keyboard.y,
						keyboard.width, keyboard.height, narrow(), event.getX(), event.getY()) : -1;
				if (note >= 0) {
					playKey(note);
				} else {
					click(targetAt(event.getX(), event.getY()));
				}
			}

			@Override
			public void mouseMoved(MouseEvent event) {
				Object target = targetAt(event.getX(), event.getY());
				if (target != hover) {
					hover = target;
					setCursor(Cursor.getPredefinedCursor(target == null ? Cursor.DEFAULT_CURSOR : Cursor.HAND_CURSOR));
					repaint();
				}
			}

			@Override
			public void mouseExited(MouseEvent event) {
				hover = null;
				repaint();
			}
		};
		addMouseListener(mouse);
		addMouseMotionListener(mouse);
	}

	public Round round() {
		return round;
	}

	/** Starts a new, not yet played round of {@code drill}. */
	public void select(Drill drill) {
		stopAll();
		round = new Round(drill, random);
		started = false;
		chosen = -1;
		hearing = -1;
		played.clear();
		missed = -1;
		newBest = false;
		opened = null;
		notice = "";
		repaint();
	}

	/** Space: play the first question, play it again, or (after a wrong answer) move on. */
	public void primary() {
		notice = "";
		if (round.isOver()) {
			select(round.drill());
			return;
		}
		if (round.answered()) {
			nextQuestion();
		} else {
			started = true;
			playQuestion();
		}
	}

	public void answer(int choice) {
		if (comparing() && choice >= 0 && choice < round.drill().choiceCount()) {
			hear(choice);
			return;
		}
		// Play it back has no answer buttons: playKey answers it with 0 (right) or 1 (wrong).
		if (!started || round.answered() || choice < 0 || choice >= (echo() ? 2 : round.drill().choiceCount())) {
			return;
		}
		if (chain()) {
			pickChord(choice);
			return;
		}
		settle(choice);
	}

	/**
	 * Progressions: the chord picked sounds, and it must be the next chord of the progression. A wrong one answers
	 * the question wrong; the last right one answers it right.
	 */
	private void pickChord(int choice) {
		notice = "";
		player.play(new int[][] { round.drill().as(round.question(), choice).steps()[1] }, 0);
		if (choice != expected()) {
			missed = choice;
			settle(1);
		} else {
			played.add(choice);
			if (played.size() == Drill.PROGRESSION_CHORDS) {
				settle(0);
			}
		}
		repaint();
	}

	/** Answers the question with {@code choice} (Play it back and Progressions: 0 right, 1 wrong). */
	private void settle(int choice) {
		chosen = choice;
		notice = "";
		boolean right = round.answer(choice);
		if (round.isOver()) {
			finish();
		} else if (right) {
			// Play it back and Progressions let the last note or chord played ring.
			if (!echo() && !chain()) {
				player.stop();
			}
			pause = new Timer(RIGHT_PAUSE_MILLIS, event -> nextQuestion());
			pause.setRepeats(false);
			pause.start();
		} else if (echo() || chain()) {
			// The wrong note or chord rings a moment, then the question plays again with its notes lit (and, after a
			// wrong chord, that chord after the home chord, to compare).
			int yours = wrongChoice();
			pause = new Timer(COMPARE_GAP_MILLIS + 250, event -> {
				hearing = chain() ? REPLAY : rightChoice();
				player.play(round.question().steps(), round.drill().stepMillis(), () -> {
					hearing = -1;
					if (chain()) {
						pause = new Timer(COMPARE_GAP_MILLIS, then -> hear(yours));
						pause.setRepeats(false);
						pause.start();
					}
					repaint();
				});
			});
			pause.setRepeats(false);
			pause.start();
		} else {
			// Hear it again with its notes lit, then yours from the same note, so the difference can be heard.
			int yours = choice;
			hearing = rightChoice();
			player.play(round.question().steps(), round.drill().stepMillis(), () -> {
				hearing = -1;
				pause = new Timer(COMPARE_GAP_MILLIS, event -> hear(yours));
				pause.setRepeats(false);
				pause.start();
				repaint();
			});
		}
		repaint();
	}

	/** True on the Play it back drill, where the keyboard answers. */
	private boolean echo() {
		return round.drill() == Drill.ECHO;
	}

	/** True on the Progressions drill, where the answers name three chords in a row. */
	private boolean chain() {
		return round.drill() == Drill.PROGRESSIONS;
	}

	/** Progressions: the answer for the chord the progression waits for next (or the one missed). */
	private int expected() {
		return round.question().chords()[played.size()];
	}

	/** The answer to show as right: on Progressions the chord missed, if one was, else none. */
	private int rightChoice() {
		return chain() ? (missed >= 0 ? expected() : -1) : round.question().answer();
	}

	/** The answer to show as yours and wrong: on Progressions the chord picked wrong. */
	private int wrongChoice() {
		return chain() ? missed : chosen;
	}

	/**
	 * Play it back: a key sounds, and while a tune waits for its answer it must be the tune's next note. A wrong
	 * note answers the question wrong; the last right one answers it right. Before and after, the keys just play.
	 */
	private void playKey(int note) {
		notice = "";
		player.play(new int[][] { { note } }, 0);
		if (started && !round.answered()) {
			if (note != round.question().steps()[played.size() + 1][0]) {
				missed = note;
				settle(1);
			} else {
				played.add(note);
				if (played.size() == Drill.TUNE_NOTES) {
					settle(0);
				}
			}
		}
		repaint();
	}

	/** True after a wrong answer, until the next question: every answer can be heard from the question's note. */
	public boolean comparing() {
		return started && round.answered() && !round.isOver() && chosen != round.question().answer();
	}

	/** Plays what answer {@code choice} sounds like from the question's note. */
	private void hear(int choice) {
		stopAll();
		hearing = choice;
		player.play(round.drill().as(round.question(), choice).steps(), round.drill().stepMillis(), () -> {
			hearing = -1;
			repaint();
		});
		repaint();
	}

	/** Handles a key press on this tab; returns true when the key was used. */
	public boolean keyPressed(KeyEvent event) {
		int code = event.getKeyCode();
		char key = Character.toLowerCase(event.getKeyChar());
		int choice = CHOICE_KEYS.indexOf(key);
		int piano = PIANO_KEYS.indexOf(key);
		if (echo() && piano >= 0 && key != KeyEvent.CHAR_UNDEFINED) {
			if (event.isControlDown() || event.isAltDown() || event.isMetaDown()) {
				return false;
			}
			// A held key repeats; only its first press counts.
			if (keysDown.add(code)) {
				playKey(typedBase + piano);
			}
		} else if (echo() && (code == KeyEvent.VK_Z || code == KeyEvent.VK_X)) {
			typedBase = Math.max(LOW_NOTE, Math.min(HIGH_NOTE - 16, typedBase + (code == KeyEvent.VK_Z ? -12 : 12)));
			repaint();
		} else if (code == KeyEvent.VK_SPACE || code == KeyEvent.VK_ENTER) {
			primary();
		} else if (choice >= 0 && key != KeyEvent.CHAR_UNDEFINED && !echo()) {
			answer(choice);
		} else if (code == KeyEvent.VK_UP || code == KeyEvent.VK_DOWN) {
			Drill[] drills = Drill.values();
			int index = round.drill().ordinal() + (code == KeyEvent.VK_UP ? -1 : 1);
			if (index >= 0 && index < drills.length) {
				tryOpen(drills[index]);
			}
		} else if (code == KeyEvent.VK_R) {
			select(round.drill());
		} else if (code == KeyEvent.VK_N) {
			Drill next = nextDrill();
			if (next != null) {
				tryOpen(next);
			}
		} else {
			return false;
		}
		return true;
	}

	public void keyReleased(KeyEvent event) {
		keysDown.remove(event.getKeyCode());
	}

	/** The drill after this one, or null at the end. */
	private Drill nextDrill() {
		int index = round.drill().ordinal() + 1;
		return index < Drill.values().length ? Drill.values()[index] : null;
	}

	private void tryOpen(Drill drill) {
		if (records.isOpen(drill)) {
			select(drill);
		} else {
			notice = "Win a star on " + Drill.values()[drill.ordinal() - 1].title() + " to open " + drill.title() + ".";
			repaint();
		}
	}

	private void click(Object target) {
		if (target == null) {
			return;
		}
		if (target == playButton) {
			primary();
		} else if (target == againButton) {
			select(round.drill());
		} else if (target == nextButton && nextDrill() != null) {
			tryOpen(nextDrill());
		} else if (drillRows.contains(target)) {
			tryOpen(Drill.values()[drillRows.indexOf(target)]);
		} else if (choiceBoxes.contains(target)) {
			answer(choiceBoxes.indexOf(target));
		}
	}

	private void nextQuestion() {
		stopAll();
		round.next();
		chosen = -1;
		hearing = -1;
		played.clear();
		missed = -1;
		playQuestion();
		repaint();
	}

	private void playQuestion() {
		player.play(round.question().steps(), round.drill().stepMillis());
	}

	private void finish() {
		boolean wasOpen = nextDrill() != null && records.isOpen(nextDrill());
		newBest = records.add(round);
		if (nextDrill() != null && !wasOpen && records.isOpen(nextDrill())) {
			opened = nextDrill();
		}
		if (round.stars() > 0) {
			int[][] steps = new int[FANFARE.length][];
			for (int i = 0; i < FANFARE.length; i++) {
				steps[i] = new int[] { FANFARE[i] };
			}
			player.play(steps, 140);
		} else {
			player.stop();
		}
	}

	private void stopAll() {
		if (pause != null) {
			pause.stop();
			pause = null;
		}
		player.stop();
	}

	// ---- drawing ----

	private boolean narrow() {
		return getWidth() < NARROW;
	}

	/** A phone held on its side: no header, the drills down the left edge, the round beside them from the top. */
	private boolean low() {
		return Look.isShort(getWidth(), getHeight());
	}

	private int mainX() {
		return narrow() ? 14 : low() ? 200 : 236;
	}

	/** How far the round sits below where it does on a wide tab: narrow, the drills are a row of chips above it. */
	private int dy() {
		return narrow() ? 66 : 0;
	}

	private int choiceColumns(int count) {
		// Low, at most two rows: four in one row, twelve as six and six.
		// Narrow, five long names (Seventh chords) take two columns, so "Half-diminished" stays readable.
		return count <= 3 || low() && count == 4 ? count : count == 4 || narrow() && count == 5 && longestChoice() > 9 ? 2
				: count <= 6 || narrow() ? 3 : low() ? 6 : 4;
	}

	private int longestChoice() {
		int longest = 0;
		for (int i = 0; i < round.drill().choiceCount(); i++) {
			longest = Math.max(longest, round.drill().choice(i).length());
		}
		return longest;
	}

	/** Works out where everything goes, so painting and the mouse agree. */
	private void layOut() {
		int width = getWidth();
		drillRows.clear();
		int drills = Drill.values().length;
		int chip = (width - 28 - 6 * (drills - 1)) / drills;
		boolean low = low();
		int pitch = Math.min(58, (getHeight() - 10) / drills), widePitch = widePitch();
		for (int i = 0; i < drills; i++) {
			drillRows.add(narrow() ? new Rectangle(14 + i * (chip + 6), 60, chip, 46)
					: low ? new Rectangle(12, 8 + i * pitch, mainX() - 24, pitch - 6) : new Rectangle(14, 66 + i * widePitch, mainX() - 32, widePitch - 6));
		}
		int x = mainX(), dy = dy();
		int mainWidth = Math.max(200, width - x - (narrow() ? 14 : 18));
		promptY = low ? 28 : 82 + dy;
		playButton = low ? new Rectangle(x, 66, Math.min(mainWidth, 300), 42) : new Rectangle(x, 128 + dy, Math.min(mainWidth, 300), 52);
		choiceBoxes.clear();
		int count = round.drill().choiceCount();
		int columns = choiceColumns(count);
		int gap = 10;
		int boxWidth = (mainWidth - gap * (columns - 1)) / columns;
		for (int i = 0; i < count; i++) {
			choiceBoxes.add(new Rectangle(x + (i % columns) * (boxWidth + gap), (low ? 118 : 200 + dy) + (i / columns) * (low ? 50 : 54), boxWidth, 44));
		}
		tuneRow = new Rectangle(x, low ? 118 : 200 + dy, Math.min(mainWidth, Drill.TUNE_NOTES * 90), 44);
		int buttonWidth = Math.min(180, (mainWidth - gap) / 2);
		againButton = new Rectangle(x, 284 + resultDy(), buttonWidth, 46);
		nextButton = new Rectangle(x + buttonWidth + gap, 284 + resultDy(), buttonWidth, 46);
	}

	/** A wide tab's drill rows: 54 px apart, closer when the window is too short for every row and the key help under them. */
	private int widePitch() {
		return Math.max(36, Math.min(ROW_PITCH, (getHeight() - 66 - 44) / Drill.values().length));
	}

	/** How far the result sits below where it does on a wide tab. */
	private int resultDy() {
		return low() ? -80 : dy();
	}

	private Object targetAt(int x, int y) {
		layOut();
		for (Rectangle row : drillRows) {
			if (row.contains(x, y)) {
				return row;
			}
		}
		if (round.isOver()) {
			if (againButton.contains(x, y)) {
				return againButton;
			}
			return nextDrill() != null && nextButton.contains(x, y) ? nextButton : null;
		}
		if (playButton.contains(x, y)) {
			return playButton;
		}
		if (started && !round.answered() || comparing()) {
			for (Rectangle box : choiceBoxes) {
				if (box.contains(x, y)) {
					return box;
				}
			}
		}
		return null;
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
		paintHeader(g);
		paintDrills(g);
		int x = mainX(), dy = dy();
		if (narrow()) {
			// The chips show only numbers and stars, so the drill's name and best score go over its question.
			Drill drill = round.drill();
			int best = records.score(drill);
			g.setColor(SOFT);
			g.setFont(new Font("SansSerif", Font.BOLD, 13));
			g.drawString(Look.fit(g, (drill.ordinal() + 1) + ". " + drill.title() + (best >= 0 ? "   best " + best + "/" + Round.QUESTIONS : ""),
					getWidth() - x - 14), x, 126);
		}
		boolean low = low();
		g.setColor(TEXT);
		g.setFont(new Font("SansSerif", Font.BOLD, 18));
		// Low, the stars won so far end the same line.
		g.drawString(Look.fit(g, round.drill().prompt(), getWidth() - x - (low ? 110 : 18)), x, promptY);
		paintProgress(g, x, promptY + (low ? 22 : 24));
		int used;
		if (round.isOver()) {
			paintResult(g, x);
			used = low ? 284 : 380 + dy;
		} else {
			paintPlayButton(g);
			Rectangle last;
			if (echo()) {
				paintTune(g);
				last = tuneRow;
			} else {
				paintChoices(g);
				last = choiceBoxes.get(choiceBoxes.size() - 1);
			}
			// Low, the lines sit closer, so two rows of answers leave the keyboard its height.
			int line = low ? 20 : 22;
			paintFeedback(g, x, last.y + last.height + line + 4, line);
			used = last.y + last.height + line * (comparing() ? 3 : 2) + (low ? 12 : 20);
		}
		// The keyboard fills the bottom: up to 116 px tall (176 px for a narrow tab's two rows), never over the feedback.
		int top = Math.max(used, getHeight() - (narrow() ? 190 : 130));
		keyboard = new Rectangle(x, top, Math.max(200, getWidth() - x - 18), Math.max(40, getHeight() - 14 - top));
		paintPiano(g, keyboard.x, keyboard.y, keyboard.width, keyboard.height);
	}

	/** Play it back: a box per note of the tune, filled in as it is played, the wrong note red. */
	private void paintTune(Graphics2D g) {
		Rectangle row = tuneRow;
		int gap = 10, width = (row.width - gap * (Drill.TUNE_NOTES - 1)) / Drill.TUNE_NOTES;
		int[][] steps = round.question().steps();
		for (int i = 0; i < Drill.TUNE_NOTES; i++) {
			int bx = row.x + i * (width + gap);
			boolean wrong = i == played.size() && missed >= 0;
			g.setColor(i < played.size() ? RIGHT : wrong ? WRONG : CARD);
			g.fillRoundRect(bx, row.y, width, row.height, 12, 12);
			// Once answered, the notes not reached show what they were.
			String label = i < played.size() ? noteName(played.get(i)) : wrong ? noteName(missed)
					: round.answered() ? noteName(steps[i + 1][0]) : String.valueOf(i + 1);
			g.setColor(i < played.size() || wrong ? TEXT : round.answered() ? SOFT : DIM);
			g.setFont(Look.fitFont(g, label, Font.BOLD, 17, width - 12));
			g.drawString(label, bx + (width - g.getFontMetrics().stringWidth(label)) / 2, row.y + 29);
		}
	}

	private void paintHeader(Graphics2D g) {
		// Low, the tab names it: only the stars are left, at the end of the question's line.
		int up = low() ? 6 : 0;
		if (up == 0) {
			g.setColor(CARD);
			g.fillRect(0, 0, getWidth(), 52);
			g.setColor(TEXT);
			g.setFont(new Font("SansSerif", Font.BOLD, 22));
			g.drawString("Ear Training", 18, 34);
		}
		g.setColor(TEXT);
		String total = records.totalStars() + " / " + Drill.values().length * 3;
		g.setFont(new Font("SansSerif", Font.BOLD, 16));
		int width = g.getFontMetrics().stringWidth(total);
		g.drawString(total, getWidth() - 18 - width, 33 - up);
		paintStar(g, getWidth() - 34 - width, 27 - up, 10, GOLD);
	}

	private void paintDrills(Graphics2D g) {
		Drill[] drills = Drill.values();
		for (int i = 0; i < drills.length; i++) {
			Rectangle row = drillRows.get(i);
			boolean open = records.isOpen(drills[i]);
			boolean selected = drills[i] == round.drill();
			g.setColor(selected ? SELECTED : row == hover ? CARD_HOVER : CARD);
			g.fillRoundRect(row.x, row.y, row.width, row.height, 12, 12);
			if (narrow()) {
				paintChip(g, row, i, open, selected);
				continue;
			}
			g.setColor(open ? (selected ? GOLD : SOFT) : DIM);
			g.setFont(new Font("SansSerif", Font.BOLD, 13));
			g.drawString(String.valueOf(i + 1), row.x + 12, at(row, 30));
			g.setColor(open ? TEXT : DIM);
			g.setFont(new Font("SansSerif", Font.BOLD, 14));
			g.drawString(drills[i].title(), row.x + 32, at(row, 22));
			if (open) {
				int stars = records.stars(drills[i]);
				for (int s = 0; s < 3; s++) {
					paintStar(g, row.x + 40 + s * 18, at(row, 36), 7, s < stars ? GOLD : DIM);
				}
				int best = records.score(drills[i]);
				if (best >= 0) {
					g.setColor(SOFT);
					g.setFont(new Font("SansSerif", Font.PLAIN, 12));
					g.drawString("best " + best + "/" + Round.QUESTIONS, row.x + 98, at(row, 41));
				}
			} else {
				paintLock(g, row.x + 32, at(row, 29));
				g.setColor(DIM);
				g.setFont(new Font("SansSerif", Font.PLAIN, 12));
				g.drawString("star on " + (i) + " opens it", row.x + 48, at(row, 41));
			}
		}
		if (narrow() || low()) {
			return;
		}
		g.setColor(SOFT);
		g.setFont(new Font("SansSerif", Font.PLAIN, 12));
		int y = 66 + drills.length * widePitch() + 12;
		g.drawString("Up / Down: drill   R: restart", 16, y);
		g.drawString("Space: play   1-9: answer", 16, y + 18);
	}

	/** {@code offset} px down a drill row 48 px tall, closer together in a lower row (a phone on its side). */
	private static int at(Rectangle row, int offset) {
		return row.y + offset * Math.min(48, row.height) / 48;
	}

	/** A narrow tab's drill: its number and best stars, or a lock. */
	private void paintChip(Graphics2D g, Rectangle row, int i, boolean open, boolean selected) {
		g.setColor(open ? (selected ? GOLD : TEXT) : DIM);
		g.setFont(new Font("SansSerif", Font.BOLD, 15));
		String number = String.valueOf(i + 1);
		int cx = row.x + row.width / 2;
		g.drawString(number, cx - g.getFontMetrics().stringWidth(number) / 2, row.y + 20);
		if (open) {
			int stars = records.stars(Drill.values()[i]);
			// Nine chips on a 390 px phone are about 34 px wide: smaller stars, closer together.
			int step = row.width >= 42 ? 13 : 10, size = row.width >= 42 ? 6 : 4;
			for (int s = 0; s < 3; s++) {
				paintStar(g, cx - step + s * step, row.y + 33, size, s < stars ? GOLD : DIM);
			}
		} else {
			paintLock(g, cx - 6, row.y + 27);
		}
	}

	private void paintProgress(Graphics2D g, int x, int y) {
		int step = narrow() ? 18 : 22;
		for (int i = 0; i < Round.QUESTIONS; i++) {
			int result = round.result(i);
			Color color = result == Round.RIGHT ? RIGHT : result == Round.WRONG ? WRONG : DIM;
			int cx = x + 8 + i * step;
			g.setColor(color);
			g.fillOval(cx - 7, y - 7, 14, 14);
			if (i == round.index() && started && !round.isOver()) {
				g.setColor(TEXT);
				g.drawOval(cx - 9, y - 9, 18, 18);
			}
		}
		g.setFont(new Font("SansSerif", Font.BOLD, 14));
		String score = "Score " + round.score() + (round.streak() >= 2 ? "   Streak " + round.streak() : "");
		g.setColor(round.streak() >= 3 ? GOLD : SOFT);
		g.drawString(score, x + Round.QUESTIONS * step + 14, y + 5);
	}

	private void paintPlayButton(Graphics2D g) {
		Rectangle b = playButton;
		g.setColor(hover == b ? BLUE_HOVER : BLUE);
		g.fillRoundRect(b.x, b.y, b.width, b.height, 26, 26);
		boolean next = started && round.answered();
		int cx = b.x + 28, cy = b.y + b.height / 2;
		g.setColor(Color.WHITE);
		if (next) {
			g.fillPolygon(new int[] { cx - 8, cx + 2, cx - 8 }, new int[] { cy - 9, cy, cy + 9 }, 3);
			g.fillPolygon(new int[] { cx + 2, cx + 12, cx + 2 }, new int[] { cy - 9, cy, cy + 9 }, 3);
		} else {
			g.fillPolygon(new int[] { cx - 7, cx + 11, cx - 7 }, new int[] { cy - 11, cy, cy + 11 }, 3);
		}
		String label = !started ? "Play question 1" : next ? "Next question" : "Hear it again";
		g.setFont(new Font("SansSerif", Font.BOLD, 17));
		g.drawString(label, b.x + 52, cy + 6);
		g.setFont(new Font("SansSerif", Font.PLAIN, 12));
		FontMetrics metrics = g.getFontMetrics();
		g.drawString("Space", b.x + b.width - 14 - metrics.stringWidth("Space"), cy + 5);
	}

	private void paintChoices(Graphics2D g) {
		Drill drill = round.drill();
		boolean answered = round.answered();
		boolean comparing = comparing();
		for (int i = 0; i < choiceBoxes.size(); i++) {
			Rectangle box = choiceBoxes.get(i);
			Color fill = CARD;
			if (answered && i == rightChoice()) {
				fill = RIGHT;
			} else if (answered && i == wrongChoice()) {
				fill = WRONG;
			} else if ((started && !answered || comparing) && box == hover) {
				fill = CARD_HOVER;
			}
			g.setColor(fill);
			g.fillRoundRect(box.x, box.y, box.width, box.height, 12, 12);
			if (i == hearing) {
				g.setColor(TEXT);
				g.drawRoundRect(box.x + 1, box.y + 1, box.width - 3, box.height - 3, 12, 12);
				g.drawRoundRect(box.x + 2, box.y + 2, box.width - 5, box.height - 5, 10, 10);
			}
			boolean live = started && !answered || comparing;
			g.setColor(live || fill != CARD ? TEXT : SOFT);
			// Low, six answers share a row: the number key (a phone has none) leaves its room to the name.
			boolean keyed = !low();
			g.setFont(Look.fitFont(g, drill.choice(i), Font.BOLD, 16, box.width - (keyed ? 52 : comparing ? 34 : 22)));
			g.drawString(drill.choice(i), box.x + (keyed ? 14 : 11), box.y + 28);
			g.setFont(new Font("SansSerif", Font.PLAIN, 12));
			g.setColor(live || fill != CARD ? SOFT : DIM);
			if (fill != CARD && fill != CARD_HOVER) {
				g.setColor(new Color(255, 255, 255, 200));
			}
			String key = String.valueOf(CHOICE_KEYS.charAt(i));
			int keyX = keyed ? box.x + box.width - 12 - g.getFontMetrics().stringWidth(key) : box.x + box.width + 2;
			if (keyed) {
				g.drawString(key, keyX, box.y + 27);
			}
			if (comparing) {
				// A small play mark: this answer can be heard.
				int cx = keyX - 12, cy = box.y + 23;
				g.fillPolygon(new int[] { cx - 3, cx + 4, cx - 3 }, new int[] { cy - 5, cy, cy + 5 }, 3);
			}
		}
	}

	private void paintFeedback(Graphics2D g, int x, int y, int lineHeight) {
		Drill.Question question = round.question();
		String line;
		String detail = "";
		Color color = SOFT;
		if (!notice.isEmpty()) {
			line = notice;
		} else if (echo()) {
			String[] lines = echoFeedback(question);
			line = lines[0];
			detail = lines[1];
			color = !round.answered() ? SOFT : missed < 0 ? RIGHT : WRONG;
		} else if (chain()) {
			// The chord chips take the first line; what to do, or how it went, the second.
			paintChain(g, x, y - 18);
			line = "";
			detail = chainFeedback();
			color = !round.answered() ? SOFT : missed < 0 ? RIGHT : WRONG;
		} else if (!started) {
			line = "Listen, then pick the answer. Ten questions: 6 right wins a star.";
		} else if (!round.answered()) {
			line = "What did you hear?";
		} else {
			String answer = round.drill().choice(question.answer());
			boolean right = chosen == question.answer();
			line = right ? "Right: " + answer + "." : "It was " + answer + ", not " + round.drill().choice(chosen) + ".";
			color = right ? RIGHT : WRONG;
			detail = "Notes: " + noteNames(question.steps());
		}
		String compare = "";
		Color compareColor = SOFT;
		if (comparing() && notice.isEmpty() && echo()) {
			compare = "Try it on the keys, then Space: next question.";
		} else if (comparing() && notice.isEmpty()) {
			Drill drill = round.drill();
			String from = chain() ? "after the home chord" : "from the same note";
			if (hearing == REPLAY) {
				compare = "Hearing the progression again";
				compareColor = RIGHT;
			} else if (hearing < 0) {
				compare = "Pick any answer to hear it " + from + ".";
			} else if (hearing == rightChoice()) {
				compare = "Hearing the right one: " + drill.choice(hearing);
				compareColor = RIGHT;
			} else if (hearing == wrongChoice()) {
				compare = "Now yours, " + from + ": " + drill.choice(hearing);
				compareColor = WRONG;
			} else {
				compare = "Hearing " + drill.choice(hearing) + ": " + noteNames(drill.as(question, hearing).steps());
				compareColor = BLUE_HOVER;
			}
		}
		g.setColor(color);
		g.setFont(Look.fitFont(g, line, Font.BOLD, 16, getWidth() - x - 18));
		g.drawString(line, x, y);
		if (!detail.isEmpty()) {
			g.setColor(chain() && notice.isEmpty() ? color : SOFT);
			g.setFont(Look.fitFont(g, detail, Font.PLAIN, 14, getWidth() - x - 18));
			g.drawString(detail, x, y + lineHeight);
		}
		if (!compare.isEmpty()) {
			g.setColor(compareColor);
			g.setFont(Look.fitFont(g, compare, Font.BOLD, 14, getWidth() - x - 18));
			g.drawString(compare, x, y + 2 * lineHeight);
		}
	}

	/** Progressions: the home chord and a chip per chord after it, filled in as each is named, the wrong one red. */
	private void paintChain(Graphics2D g, int x, int top) {
		Drill drill = round.drill();
		int width = narrow() ? 52 : 60, height = 26, gap = 8;
		for (int i = 0; i <= Drill.PROGRESSION_CHORDS; i++) {
			int bx = x + i * (width + gap), slot = i - 1;
			boolean right = slot >= 0 && slot < played.size();
			boolean wrong = slot >= 0 && slot == played.size() && missed >= 0;
			g.setColor(i == 0 ? SELECTED : right ? RIGHT : wrong ? WRONG : CARD);
			g.fillRoundRect(bx, top, width, height, 10, 10);
			// Once answered, the chords not reached show what they were.
			String label = i == 0 ? "I" : right ? drill.choice(played.get(slot)) : wrong ? drill.choice(missed)
					: round.answered() ? drill.choice(round.question().chords()[slot]) : "?";
			g.setColor(i == 0 || right || wrong ? TEXT : round.answered() ? SOFT : DIM);
			g.setFont(new Font("SansSerif", Font.BOLD, 15));
			g.drawString(label, bx + (width - g.getFontMetrics().stringWidth(label)) / 2, top + 19);
		}
	}

	/** Progressions' line under the chips: what to do, or how it went and the whole progression. */
	private String chainFeedback() {
		Drill drill = round.drill();
		int[] chords = round.question().chords();
		StringBuilder all = new StringBuilder("I");
		for (int chord : chords) {
			all.append(' ').append(drill.choice(chord));
		}
		if (!started) {
			return "Listen, then name them in order. 6 right of 10 wins a star.";
		}
		if (!round.answered()) {
			return "Chord " + (played.size() + 1) + " of " + Drill.PROGRESSION_CHORDS + ": pick its numeral.";
		}
		if (missed < 0) {
			return "Right: " + all + ".";
		}
		return "Chord " + (played.size() + 1) + " was " + drill.choice(expected()) + ", not " + drill.choice(missed)
				+ ". It was " + all + ".";
	}

	/** Play it back's two lines under the tune: what to do, or how it went and the tune's notes. */
	private String[] echoFeedback(Drill.Question question) {
		int[][] steps = question.steps();
		StringBuilder tune = new StringBuilder();
		for (int i = 1; i < steps.length; i++) {
			tune.append(i == 1 ? "" : " ").append(noteName(steps[i][0]));
		}
		// A phone has no letter keys to type, so a narrow tab only says where to tap.
		String typing = narrow() ? "Tap the keys of the keyboard below." : "Click the keys, or type A W S E D F T G Y H U J K (C" + (typedBase / 12 - 1) + " up), Z / X: octave";
		if (!started) {
			return new String[] { "Listen, then play the tune back on the keys. Ten tunes: 6 right wins a star.", typing };
		}
		if (!round.answered()) {
			return new String[] { "It starts on " + noteName(steps[1][0]) + ", lit blue. Play it note for note.", typing };
		}
		if (missed < 0) {
			return new String[] { "Right: note for note.", "The tune: " + tune };
		}
		return new String[] { "Note " + (played.size() + 1) + " was " + noteName(steps[played.size() + 1][0]) + ", not "
				+ noteName(missed) + ".", "The tune: " + tune };
	}

	private void paintResult(Graphics2D g, int x) {
		int dy = resultDy();
		g.setColor(TEXT);
		g.setFont(new Font("SansSerif", Font.BOLD, 40));
		String score = round.score() + " / " + Round.QUESTIONS;
		g.drawString(score, x, 186 + dy);
		int starsX = x + g.getFontMetrics().stringWidth(score) + 30;
		for (int s = 0; s < 3; s++) {
			paintStar(g, starsX + s * 44, 172 + dy, 18, s < round.stars() ? GOLD : DIM);
		}
		g.setFont(new Font("SansSerif", Font.BOLD, 16));
		String verdict = round.stars() == 3 ? "Perfect round!" : round.stars() > 0 ? "Drill passed." : "Six right wins a star. Try again!";
		if (newBest && round.stars() > 0) {
			verdict += "  New best!";
		}
		g.setColor(round.stars() > 0 ? GOLD : SOFT);
		g.drawString(verdict, x, 230 + dy);
		g.setColor(SOFT);
		g.setFont(new Font("SansSerif", Font.PLAIN, 14));
		String extra = "Longest streak: " + round.bestStreak();
		if (opened != null) {
			extra += ".  Opened: " + opened.title() + ".";
		}
		g.drawString(Look.fit(g, extra, getWidth() - x - 18), x, 256 + dy);
		if (!notice.isEmpty()) {
			g.drawString(Look.fit(g, notice, getWidth() - x - 18), x, (low() ? 352 : 360) + dy);
		}
		paintButton(g, againButton, "Again", "R", hover == againButton ? BLUE_HOVER : BLUE);
		if (nextDrill() != null) {
			boolean open = records.isOpen(nextDrill());
			paintButton(g, nextButton, "Next drill", "N", !open ? CARD : hover == nextButton ? CARD_HOVER : SELECTED);
		}
	}

	private void paintButton(Graphics2D g, Rectangle b, String label, String key, Color fill) {
		g.setColor(fill);
		g.fillRoundRect(b.x, b.y, b.width, b.height, 22, 22);
		g.setColor(TEXT);
		g.setFont(new Font("SansSerif", Font.BOLD, 16));
		g.drawString(label, b.x + 18, b.y + 29);
		g.setFont(new Font("SansSerif", Font.PLAIN, 12));
		g.setColor(SOFT);
		g.drawString(key, b.x + b.width - 14 - g.getFontMetrics().stringWidth(key), b.y + 28);
	}

	/** The keyboard: every key a question can use, with its notes lit once it has been answered. */
	private void paintPiano(Graphics2D g, int x, int y, int width, int height) {
		boolean reveal = started && round.answered() && !round.isOver() || round.isOver() && sounding != null;
		Color[] colors = new Color[Look.HIGH_NOTE + 1];
		String[] names = new String[Look.HIGH_NOTE + 1];
		int[][] steps = round.question().steps();
		if (reveal && !round.isOver()) {
			// Play it back lights only the tune, not the home chord before it.
			for (int s = echo() ? 1 : 0; s < steps.length; s++) {
				for (int note : steps[s]) {
					int key = clamp(note);
					colors[key] = Look.isBlack(key) ? new Color(214, 160, 40) : new Color(255, 226, 150);
					names[key] = sharpName(key);
				}
			}
		}
		if (echo() && !round.isOver()) {
			// The tune's first note is given; the notes played back show green, a wrong one red.
			if (!round.answered()) {
				colors[steps[1][0]] = BLUE;
				names[steps[1][0]] = sharpName(steps[1][0]);
			}
			for (int note : played) {
				colors[note] = RIGHT;
				names[note] = sharpName(note);
			}
			if (missed >= 0) {
				colors[missed] = WRONG;
				names[missed] = sharpName(missed);
			}
		}
		// Keys played before the round starts light up as they sound; once it has, only an answered tune's do.
		if ((reveal || echo() && !started) && sounding != null) {
			// Yours sounds red and any other answer blue, over the right answer's notes, so the difference shows.
			Color lit = hearing < 0 || hearing == rightChoice() ? GOLD : hearing == wrongChoice() ? WRONG : BLUE;
			for (int note : sounding) {
				colors[clamp(note)] = lit;
				names[clamp(note)] = sharpName(clamp(note));
			}
		}
		Look.paintKeyboard(g, x, y, width, height, narrow(), colors, names);
	}

	private static int clamp(int note) {
		return Math.min(Look.HIGH_NOTE, Math.max(Look.LOW_NOTE, note));
	}

	/** A note's name with sharps, such as "F#". */
	private static String sharpName(int note) {
		return Notes.getNoteName(note, MusicalTerms.SHARP).replace('s', '#');
	}

	/** A note's name with its octave, such as "F#4". */
	static String noteName(int note) {
		return sharpName(note) + (note / 12 - 1);
	}

	/** The distinct notes of a question in the order they first sound, as names such as "F#4". */
	static String noteNames(int[][] steps) {
		StringBuilder names = new StringBuilder();
		List<Integer> seen = new ArrayList<>();
		for (int[] step : steps) {
			for (int note : step) {
				if (!seen.contains(note)) {
					seen.add(note);
					names.append(names.length() == 0 ? "" : " ").append(noteName(note));
				}
			}
		}
		return names.toString();
	}

	private static void paintStar(Graphics2D g, int cx, int cy, int radius, Color color) {
		int[] xs = new int[10];
		int[] ys = new int[10];
		for (int i = 0; i < 10; i++) {
			double angle = -Math.PI / 2 + i * Math.PI / 5;
			double r = i % 2 == 0 ? radius : radius * 0.45;
			xs[i] = cx + (int) Math.round(Math.cos(angle) * r);
			ys[i] = cy + (int) Math.round(Math.sin(angle) * r);
		}
		g.setColor(color);
		g.fillPolygon(xs, ys, 10);
	}

	private static void paintLock(Graphics2D g, int x, int y) {
		g.setColor(DIM);
		g.drawOval(x + 2, y - 2, 8, 10);
		g.fillRoundRect(x, y + 3, 12, 10, 3, 3);
	}
}
