package musictheoryexpert;

import static musictheoryexpert.Look.*;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.swing.JPanel;

import musictheoryexpert.Progression.Preset;
import musictheoryexpert.Progression.Style;
import musictheoryexpert.Progression.Voicing;
import synthesizer.MySynthesizer;

/**
 * The Songwriter tab: pick a key on the circle of fifths, build a progression of up to eight chords from the key's
 * seven, and hear it loop with a bass line. The original program played one progression (I-IV-V-I in G major) and
 * the tab opens on it; the chords still come from the original scale and triad code. Melody mode (R) turns the
 * computer keyboard and the on-screen keys into a flute to play over the loop, and keeps what is played as a melody.
 */
@SuppressWarnings("serial")
public final class Songwriter extends JPanel {
	private static final String CHORD_KEYS = "1234567";
	private static final Color OUT_OF_KEY = new Color(150, 153, 162);
	private static final Color IN_KEY_BLACK = new Color(78, 84, 108);
	private static final Color MELODY_BLACK = new Color(40, 140, 76);
	private static final Color RECORD = new Color(232, 70, 70);
	private static final int TEMPO_STEP = 5;
	private static final int HEADER = 52;
	private static final Color SUGGESTED = new Color(255, 196, 60, 150);
	private static final Color BASS = new Color(120, 170, 255);
	private static final Color BASS_BLACK = new Color(60, 100, 200);
	private static final Color GOLD_BLACK = new Color(214, 150, 20);

	private Progression song;
	private final File file;
	/** The address a link to the song points at, or null (the desktop sends the code alone). */
	private final String page;
	/** A friend's song from a link is played and changed here, but saved over the user's own only once kept. */
	private boolean visiting;
	private final ProgressionPlayer player;
	/** The progression's chord being changed (the next chord picked replaces it), or -1. */
	private int selected = -1;
	/** The chord the loop is on, or -1. */
	private int playing = -1;
	private int beat;
	private List<Integer> sounding = new ArrayList<>();
	private List<Integer> soundingBass = new ArrayList<>();
	/** The chord last sounded (from the loop or a button), for the line under the buttons; 0 for none. */
	private int heardDegree;
	private String notice = "";
	/** Melody mode: the piano keys play the melody, and what is played while the loop plays is kept. */
	private boolean melodyMode;
	/** The song written out as sheet music, over the circle and the buttons (I). */
	private boolean sheet;
	/** The typed keys' lowest note (A types it). */
	private int typedBase = 60;
	/** Melody notes held down, each with {the loop slot it started on (-1 when not looping), when it started}. */
	private final Map<Integer, long[]> held = new HashMap<>();
	private final Set<Integer> keysDown = new HashSet<>();
	/** The note held by the mouse, or -1. */
	private int mouseNote = -1;
	/** A note being drawn on the piano roll, {slot, pitch, length, picked up (1) or new (0), moved (1), slot pressed}, or null. */
	private int[] drawing;
	/** The roll's grid while a note is drawn, kept so the rows hold still under the pointer. */
	private double[] drawGrid;
	private int keysTop;

	// Where things were last drawn, for the mouse.
	private final List<Rectangle> chordButtons = new ArrayList<>();
	private final List<Rectangle> slots = new ArrayList<>();
	private final List<Rectangle> presetButtons = new ArrayList<>();
	private Rectangle playButton = new Rectangle(), slower = new Rectangle(), faster = new Rectangle();
	private Rectangle styleButton = new Rectangle(), voicingButton = new Rectangle(), clearButton = new Rectangle();
	private Rectangle melodyButton = new Rectangle(), melodyRoll = new Rectangle();
	private Rectangle sheetButton = new Rectangle(), sheetArea = new Rectangle(), capoButton = new Rectangle();
	/** The guitar chart's capo fret, 0 for none. */
	private int capo;
	private Rectangle sendButton = new Rectangle(), keepButton = new Rectangle(), mineButton = new Rectangle();
	private Rectangle midiButton = new Rectangle(), tuneButton = new Rectangle(), fitButton = new Rectangle();
	private final java.util.Random random = new java.util.Random();
	/** The melody is one Write a tune wrote, so another may take its place without asking. */
	private boolean tuneWritten;
	/** Write a tune said it would write over a played melody; pressed again, it does. */
	private boolean replaceAsked;
	/** The chords Fit chords replaced and the ones it wrote, so pressed again it can put them back; or null. */
	private int[] beforeFit, fitted;
	private int circleX, circleY, radius;
	private Object hover;

	/** {@code friend}: a song a link brought, which opens playing instead of the saved one; or null. */
	public Songwriter(MySynthesizer synth, File file, String page, Progression friend) {
		this.file = file;
		this.page = page;
		this.visiting = friend != null;
		this.song = visiting ? friend : Progression.load(file);
		this.player = new ProgressionPlayer(synth, (index, beat, chord, bass) -> {
			if (index >= 0 && !isShowing()) {
				// Its tab was left: the loop stops rather than play over the ear trainer.
				player().stop();
				return;
			}
			playing = index;
			this.beat = beat;
			sounding = chord;
			soundingBass = bass;
			if (index >= 0) {
				heardDegree = song.degree(index);
			}
			repaint();
		});
		setBackground(BACKGROUND);
		setFocusable(true);
		MouseAdapter mouse = new MouseAdapter() {
			@Override
			public void mousePressed(MouseEvent event) {
				requestFocusInWindow();
				int key = keyAt(event.getX(), event.getY());
				if (melodyMode && !sheet && melodyRoll.contains(event.getPoint())) {
					startDrawing(event.getX(), event.getY());
				} else if (key >= 0) {
					setMelodyMode(true);
					mouseNote = key;
					press(key);
				} else {
					click(targetAt(event.getX(), event.getY()));
				}
			}

			@Override
			public void mouseReleased(MouseEvent event) {
				if (drawing != null) {
					endDrawing();
				}
				if (mouseNote >= 0) {
					letGo(mouseNote);
					mouseNote = -1;
				}
			}

			@Override
			public void mouseDragged(MouseEvent event) {
				if (drawing != null) {
					dragDrawing(event.getX(), event.getY());
				}
			}

			@Override
			public void mouseMoved(MouseEvent event) {
				Object target = targetAt(event.getX(), event.getY());
				if (!same(target, hover)) {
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
		if (visiting) {
			notice = "A friend sent you this song. Keep it (K) to make it yours, or Mine (Y) for your own.";
			// Once the window shows, so the loop's own check does not stop it for an unseen tab.
			javax.swing.SwingUtilities.invokeLater(() -> player.play(song));
		}
	}

	private ProgressionPlayer player() {
		return player;
	}

	public Progression song() {
		return song;
	}

	public boolean isPlaying() {
		return player.isPlaying();
	}

	// ---- what the controls do ----

	public void togglePlay() {
		notice = "";
		if (player.isPlaying()) {
			player.stop();
		} else if (song.size() == 0) {
			notice = "Add a chord first: click one above, or press 1 to 7.";
		} else {
			player.play(song);
		}
		repaint();
	}

	/** Adds the chord on {@code degree}, or puts it in place of the selected one. */
	public void pick(int degree) {
		notice = "";
		if (selected >= 0) {
			song.set(selected, degree);
			selected = -1;
		} else if (!song.add(degree)) {
			notice = "Eight chords is the most. Click one to change it, or Backspace removes the last.";
		}
		heardDegree = degree;
		if (!player.isPlaying()) {
			player.preview(song.triad(degree), song.bassOf(degree));
		}
		changed();
	}

	public void removeChord() {
		if (song.size() == 0) {
			return;
		}
		song.remove(selected >= 0 ? selected : song.size() - 1);
		selected = -1;
		if (song.size() == 0) {
			player.stop();
		}
		changed();
	}

	public void clearChords() {
		song.clear();
		song.clearMelody();
		selected = -1;
		player.stop();
		notice = "Cleared. Pick chords to start a new progression.";
		changed();
	}

	public void setKey(int position, boolean minor) {
		song.setKey(position, minor);
		notice = "";
		if (!player.isPlaying()) {
			heardDegree = 1;
			player.preview(song.triad(1), song.bassOf(1));
		}
		changed();
	}

	public void applyPreset(Preset preset) {
		song.apply(preset);
		selected = -1;
		notice = "";
		player.play(song);
		changed();
	}

	/** Writes {@code degrees} (1 to 7, up to eight) as the progression in the given key and starts it playing. */
	public void takeChords(int position, boolean minor, int[] degrees) {
		song.setKey(position, minor);
		song.clear();
		for (int degree : degrees) {
			song.add(degree);
		}
		selected = -1;
		notice = "";
		if (song.size() > 0) {
			player.play(song);
		} else {
			player.stop();
		}
		changed();
	}

	public void changeTempo(int by) {
		song.setTempo(song.tempo() + by);
		changed();
	}

	public void nextStyle() {
		song.setStyle(Style.values()[(song.style().ordinal() + 1) % Style.values().length]);
		changed();
	}

	public void nextVoicing() {
		song.setVoicing(Voicing.values()[(song.voicing().ordinal() + 1) % Voicing.values().length]);
		changed();
	}

	// ---- the melody ----

	public boolean isMelodyMode() {
		return melodyMode;
	}

	public void setMelodyMode(boolean on) {
		if (on == melodyMode) {
			return;
		}
		melodyMode = on;
		if (!on) {
			for (int note : new ArrayList<>(held.keySet())) {
				letGo(note);
			}
			keysDown.clear();
		}
		notice = "";
		repaint();
	}

	/** Starts a melody note: it sounds until let go, and is written where it started if the loop is playing. */
	public void press(int note) {
		if (note < LOW_NOTE || note > HIGH_NOTE || held.containsKey(note)) {
			return;
		}
		player.liveOn(note);
		held.put(note, new long[] { player.nearestSlot(), System.currentTimeMillis() });
		repaint();
	}

	/** Ends a melody note; one started while the loop played joins the melody, as long as it was held (in eighths). */
	public void letGo(int note) {
		long[] start = held.remove(note);
		if (start == null) {
			return;
		}
		player.liveOff(note);
		if (start[0] >= 0 && player.isPlaying()) {
			tuneWritten = false;
			song.addNote((int) start[0], note, Math.round((System.currentTimeMillis() - start[1]) / (float) player.eighthMillis()));
			changed();
		} else {
			repaint();
		}
	}

	// ---- drawing on the piano roll ----

	/** The roll's grid: {left, top, column width, row height, lowest note, highest note, columns}. */
	private double[] rollGrid() {
		if (drawing != null) {
			return drawGrid;
		}
		Rectangle r = melodyRoll;
		int columns = Math.max(1, song.size()) * Progression.EIGHTHS;
		// Where Write a tune writes, and wider for notes played outside it.
		int low = Progression.TUNE_LOW, high = Progression.TUNE_HIGH;
		for (int[] note : song.melody()) {
			if (note[0] < columns) {
				low = Math.min(low, note[1]);
				high = Math.max(high, note[1]);
			}
		}
		return new double[] { r.x + 4, r.y + 4, (r.width - 8) / (double) columns, (r.height - 8) / (double) (high - low + 1), low, high, columns };
	}

	private int slotAt(double[] grid, int x) {
		return Math.max(0, Math.min((int) grid[6] - 1, (int) Math.floor((x - grid[0]) / grid[2])));
	}

	/** The pitch under {@code y}, between rows: the row of note n runs from n to n + 1. */
	private static double pitchAt(double[] grid, int y) {
		return grid[5] + 1 - (y - grid[1]) / grid[3];
	}

	/** Whether {@code pitch} (from {@link #pitchAt}) is on the row of {@code note}, with at least 6 px to spare for a finger. */
	private static boolean onRow(double[] grid, int note, double pitch) {
		double spare = Math.max(0.5, 6 / grid[3]);
		return pitch >= note - spare && pitch < note + 1 + spare;
	}

	/** A press on the roll: picks up the note under it, or starts a new eighth note of the key there, and sounds it. */
	private void startDrawing(int x, int y) {
		double[] grid = rollGrid();
		int slot = slotAt(grid, x);
		double pitch = pitchAt(grid, y);
		int[] found = null;
		for (int[] note : song.melody()) {
			if (slot >= note[0] && slot < note[0] + note[2] && onRow(grid, note[1], pitch)) {
				found = note;
			}
		}
		if (found != null) {
			song.removeNote(found[0], found[1]);
			drawing = new int[] { found[0], found[1], found[2], 1, 0, slot };
		} else {
			drawing = new int[] { slot, song.nearestInKey(pitch - 0.5, (int) grid[4], (int) grid[5]), 1, 0, 0, slot };
		}
		drawGrid = grid;
		notice = "";
		player.liveOn(drawing[1]);
		repaint();
	}

	/** Dragging a drawn note: up and down picks its note of the key (heard as it changes), right makes it longer. */
	private void dragDrawing(int x, int y) {
		double[] grid = drawGrid;
		int slot = slotAt(grid, x);
		double pitch = pitchAt(grid, y);
		if (!onRow(grid, drawing[1], pitch)) {
			int note = song.nearestInKey(pitch - 0.5, (int) grid[4], (int) grid[5]);
			if (note != drawing[1]) {
				player.liveOff(drawing[1]);
				player.liveOn(note);
				drawing[1] = note;
			}
			drawing[4] = 1;
		}
		if (slot != drawing[5]) {
			drawing[4] = 1;
		}
		if (drawing[4] == 1) {
			drawing[2] = Math.max(1, Math.min(Math.min(Progression.LONGEST_NOTE, (int) grid[6] - drawing[0]), slot - drawing[0] + 1));
		}
		repaint();
	}

	/** Lets go: a note picked up and not moved is taken out; any other joins the melody where it was drawn. */
	private void endDrawing() {
		player.liveOff(drawing[1]);
		if (drawing[3] == 1 && drawing[4] == 0) {
			notice = "Note taken out. Click the roll to draw one, drag up or down for its note, right to hold it.";
		} else {
			song.addNote(drawing[0], drawing[1], drawing[2]);
		}
		drawing = null;
		tuneWritten = false;
		changed();
	}

	public void eraseMelody() {
		song.clearMelody();
		notice = "Melody erased. Play the loop and the keys again to write a new one.";
		changed();
	}

	/** Writes a tune over the chords (asking first before it writes over one played by hand) and plays it. */
	public void writeTune() {
		if (song.size() == 0) {
			notice = "Add a chord first, then write a tune over it.";
			repaint();
			return;
		}
		if (!song.melody().isEmpty() && !tuneWritten && !replaceAsked) {
			replaceAsked = true;
			setMelodyMode(true);
			notice = "Write a tune again (Q) to write over your melody.";
			repaint();
			return;
		}
		song.compose(random);
		tuneWritten = true;
		setMelodyMode(true);
		notice = "A new tune! Write a tune (Q) again for another.";
		if (!player.isPlaying()) {
			player.play(song);
		}
		changed();
	}

	/** Puts the chords that fit the melody best in place of the bars' chords, and plays them; pressed again, puts them back. */
	public void fitChords() {
		boolean hasNotes = false;
		for (int[] note : song.melody()) {
			hasNotes |= note[0] < song.size() * Progression.EIGHTHS;
		}
		if (song.size() == 0 || !hasNotes) {
			notice = song.size() == 0 ? "Add a chord first, then play a melody over it." : "Draw or play a melody first, then fit chords to it.";
			repaint();
			return;
		}
		setMelodyMode(true); // first: it clears the notice
		int[] now = song.degrees();
		int[] put;
		if (beforeFit != null && java.util.Arrays.equals(now, fitted)) {
			put = beforeFit;
			beforeFit = null;
			notice = "Your chords are back.";
		} else {
			put = song.fitChords();
			if (java.util.Arrays.equals(now, put)) {
				notice = "These chords already fit your melody best.";
				repaint();
				return;
			}
			beforeFit = now;
			fitted = put;
			StringBuilder names = new StringBuilder();
			for (int degree : put) {
				names.append(names.length() == 0 ? "" : " ").append(song.numeral(degree));
			}
			notice = "Chords to fit your melody: " + names + ". Fit chords again to put yours back.";
		}
		for (int i = 0; i < put.length; i++) {
			song.set(i, put[i]);
		}
		selected = -1;
		if (!player.isPlaying()) {
			player.play(song);
		}
		changed();
	}

	public void shiftTyped(int octaves) {
		typedBase = Math.max(LOW_NOTE, Math.min(HIGH_NOTE - 16, typedBase + 12 * octaves));
		notice = "Typed keys now start at C" + (typedBase / 12 - 1) + ".";
		repaint();
	}

	/** Lets go of a typed melody key. */
	public void keyReleased(KeyEvent event) {
		if (keysDown.remove(event.getKeyCode())) {
			int piano = PIANO_KEYS.indexOf(Character.toLowerCase(event.getKeyChar()));
			if (piano >= 0) {
				letGo(typedBase + piano);
			}
		}
	}

	private void changed() {
		replaceAsked = false;
		if (!visiting) {
			song.save(file);
		}
		repaint();
	}

	// ---- the sheet music ----

	public boolean isSheet() {
		return sheet;
	}

	public void setSheet(boolean on) {
		sheet = on;
		notice = "";
		repaint();
	}

	// ---- sending the song ----

	public boolean isVisiting() {
		return visiting;
	}

	/** What to send a friend: a link to this page with the song in it, or the code alone where there is no page. */
	public String message() {
		return page == null ? song.code() : page + "?song=" + song.code();
	}

	/** Puts the song's link (or code, on the desktop) on the clipboard and says so. */
	public void send() {
		if (song.size() == 0) {
			notice = "Add a chord first, then send the song.";
		} else {
			try {
				Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(message()), null);
				notice = page == null ? "Code copied: a friend opens it with ./run.ps1 old MusicTheoryExpert " + song.code()
						: "Link copied: send it to a friend. They hear your song and can keep it.";
			} catch (RuntimeException e) {
				notice = "Could not copy it. Send this: " + message(); // headless, or the clipboard is busy
			}
		}
		repaint();
	}

	/**
	 * Writes the song into the Downloads folder as a MIDI file (in the browser, that folder is the browser's own
	 * downloads), so it can be opened in any music program.
	 */
	public void saveMidi() {
		if (song.size() == 0) {
			notice = "Add a chord first, then save the song.";
		} else {
			try {
				File saved = MidiFile.save(song, new File(System.getProperty("user.home"), "Downloads"));
				notice = "Saved " + saved.getName() + " in your Downloads folder: a MIDI file, for any music program.";
			} catch (IOException | RuntimeException e) {
				notice = "Could not save the MIDI file.";
			}
		}
		repaint();
	}

	/** The friend's song becomes the user's own, saved over the one they had. */
	public void keep() {
		if (visiting) {
			visiting = false;
			notice = "Kept: it is your song now, saved like any change.";
			changed();
		}
	}

	/** Leaves the friend's song for the user's own saved one. */
	public void backToMine() {
		if (!visiting) {
			return;
		}
		setMelodyMode(false);
		player.stop();
		song = Progression.load(file);
		visiting = false;
		tuneWritten = false;
		selected = -1;
		heardDegree = 0;
		notice = "Back to your own song.";
		repaint();
	}

	/** Handles a key press on this tab; returns true when the key was used. */
	public boolean keyPressed(KeyEvent event) {
		int code = event.getKeyCode();
		char key = Character.toLowerCase(event.getKeyChar());
		int chord = CHORD_KEYS.indexOf(key);
		int piano = PIANO_KEYS.indexOf(key);
		if (event.isControlDown() || event.isAltDown() || event.isMetaDown()) {
			return false;
		}
		if (code == KeyEvent.VK_I || sheet && code == KeyEvent.VK_ESCAPE) {
			setSheet(!sheet);
			return true;
		}
		if (sheet && !melodyMode && code == KeyEvent.VK_G) {
			nextCapo();
			return true;
		}
		if (melodyMode && piano >= 0 && key != KeyEvent.CHAR_UNDEFINED) {
			// A held key repeats; only its first press counts.
			if (keysDown.add(code)) {
				press(typedBase + piano);
			}
		} else if (code == KeyEvent.VK_Q && event.isShiftDown()) {
			fitChords();
		} else if (code == KeyEvent.VK_Q) {
			writeTune();
		} else if (code == KeyEvent.VK_N) {
			send();
		} else if (code == KeyEvent.VK_B) {
			saveMidi();
		} else if (visiting && code == KeyEvent.VK_K) {
			keep();
		} else if (visiting && code == KeyEvent.VK_Y) {
			backToMine();
		} else if (melodyMode && (code == KeyEvent.VK_Z || code == KeyEvent.VK_X)) {
			shiftTyped(code == KeyEvent.VK_X ? 1 : -1);
		} else if (melodyMode && (code == KeyEvent.VK_BACK_SPACE || code == KeyEvent.VK_DELETE)) {
			eraseMelody();
		} else if (code == KeyEvent.VK_R) {
			setMelodyMode(!melodyMode);
		} else if (code == KeyEvent.VK_SPACE || code == KeyEvent.VK_ENTER) {
			togglePlay();
		} else if (chord >= 0 && key != KeyEvent.CHAR_UNDEFINED) {
			pick(chord + 1);
		} else if (code == KeyEvent.VK_BACK_SPACE || code == KeyEvent.VK_DELETE) {
			removeChord();
		} else if (code == KeyEvent.VK_ESCAPE) {
			selected = -1;
			repaint();
		} else if (code == KeyEvent.VK_LEFT || code == KeyEvent.VK_RIGHT) {
			setKey(song.position() + (code == KeyEvent.VK_RIGHT ? 1 : -1), song.isMinor());
		} else if (code == KeyEvent.VK_M) {
			setKey(song.position(), !song.isMinor());
		} else if (key == '-' || code == KeyEvent.VK_DOWN) {
			changeTempo(-TEMPO_STEP);
		} else if (key == '+' || key == '=' || code == KeyEvent.VK_UP) {
			changeTempo(TEMPO_STEP);
		} else if (code == KeyEvent.VK_S) {
			nextStyle();
		} else if (code == KeyEvent.VK_V) {
			nextVoicing();
		} else if (code == KeyEvent.VK_C) {
			clearChords();
		} else if (code == KeyEvent.VK_P) {
			Preset current = song.matchingPreset();
			applyPreset(Preset.values()[current == null ? 0 : (current.ordinal() + 1) % Preset.values().length]);
		} else {
			return false;
		}
		return true;
	}

	private void click(Object target) {
		if (target == null) {
			return;
		}
		if (target instanceof Integer) {
			int code = (Integer) target;
			setKey(code % 100, code >= 200);
		} else if (target == sheetButton) {
			setSheet(!sheet);
		} else if (target == sendButton) {
			send();
		} else if (target == midiButton) {
			saveMidi();
		} else if (target == capoButton) {
			nextCapo();
		} else if (target == keepButton) {
			keep();
		} else if (target == mineButton) {
			backToMine();
		} else if (target == playButton) {
			togglePlay();
		} else if (target == slower || target == faster) {
			changeTempo(target == faster ? TEMPO_STEP : -TEMPO_STEP);
		} else if (target == styleButton) {
			nextStyle();
		} else if (target == voicingButton) {
			nextVoicing();
		} else if (target == clearButton) {
			clearChords();
		} else if (target == tuneButton) {
			writeTune();
		} else if (target == fitButton) {
			fitChords();
		} else if (target == melodyButton) {
			setMelodyMode(!melodyMode);
		} else if (chordButtons.contains(target)) {
			pick(chordButtons.indexOf(target) + 1);
		} else if (presetButtons.contains(target)) {
			applyPreset(Preset.values()[presetButtons.indexOf(target)]);
		} else if (slots.contains(target)) {
			int index = slots.indexOf(target);
			if (index >= song.size() || index == selected) {
				selected = -1;
			} else {
				selected = index;
				notice = "";
				int degree = song.degree(index);
				heardDegree = degree;
				if (!player.isPlaying()) {
					player.preview(song.voiced()[index], song.bassOf(degree));
				}
			}
			repaint();
		} else if (sheet) {
			for (Map.Entry<Integer, Rectangle> entry : LeadSheet.chart(sheetArea, song).entrySet()) {
				if (entry.getValue().equals(target)) {
					hearOnGuitar(entry.getKey());
				}
			}
		}
	}

	/** A click on the sheet's guitar chart: says how the chord is fingered and, while the loop is still, plays that shape. */
	private void hearOnGuitar(int degree) {
		int[] frets = LeadSheet.shape(song, degree, capo);
		heardDegree = degree;
		notice = frets == null ? "" : capo == 0 ? song.chordName(degree) + " on guitar: " + Guitar.text(frets) + ", low E string first."
				: song.chordName(degree) + " with capo " + capo + ": the " + LeadSheet.shapeName(song, degree, capo) + " shape, "
						+ Guitar.text(frets) + " from the capo, low E string first.";
		if (frets != null && !player.isPlaying()) {
			player.preview(Guitar.notes(frets).stream().mapToInt(note -> note + capo).toArray(), song.bassOf(degree));
		}
		repaint();
	}

	/**
	 * The sheet's Capo button (G): from no capo, straight to the capo that makes the song's guitar shapes easiest;
	 * after that a fret higher each press, round to none.
	 */
	private void nextCapo() {
		if (song.size() == 0) {
			notice = "Add a chord first, then pick a capo for it.";
			repaint();
			return;
		}
		int best = LeadSheet.bestCapo(song);
		capo = capo == 0 && best > 0 ? best : (capo + 1) % LeadSheet.CAPOS;
		StringBuilder shapes = new StringBuilder();
		for (int degree : LeadSheet.chart(sheetArea, song).keySet()) {
			shapes.append(shapes.length() == 0 ? "" : " ").append(LeadSheet.shapeName(song, degree, capo));
		}
		notice = capo == 0 ? "No capo: the chart shows the chords as they sound." + (best > 0 ? " Capo " + best + " is easiest." : "")
				: "Capo on fret " + capo + (capo == best ? ", the easiest" : "") + ": play " + shapes + " and it sounds in " + song.keyName() + ".";
		repaint();
	}

	private static boolean same(Object a, Object b) {
		return a == null ? b == null : a.equals(b);
	}

	// ---- layout ----

	private int rightX() {
		return circleX + radius + 28;
	}

	/** Works out where everything goes, so painting and the mouse agree. */
	private void layOut() {
		int width = getWidth(), height = getHeight();
		if (width < NARROW) {
			layOutNarrow(width, height);
		} else if (low()) {
			layOutLow(width, height);
		} else {
			layOutWide(width, height);
		}
		// Over the sheet, Capo ends the row of Back to the circle and Save MIDI, at the sheet's right.
		capoButton = new Rectangle(sheetArea.x + sheetArea.width - 8 - 150, sheetButton.y, 150, sheetButton.height);
	}

	private void layOutWide(int width, int height) {
		radius = Math.max(90, Math.min(140, Math.min((width - 380) / 2, (height - HEADER - 200) / 2)));
		circleX = 18 + radius;
		circleY = HEADER + 14 + radius;
		int x = rightX();
		int w = Math.max(280, width - x - 16);
		chordButtons.clear();
		int gap = 6;
		int cw = (w - gap * 6) / 7;
		for (int i = 0; i < 7; i++) {
			chordButtons.add(new Rectangle(x + i * (cw + gap), HEADER + 30, cw, 62));
		}
		slots.clear();
		int sw = (w - gap * (Progression.MAX_CHORDS - 1)) / Progression.MAX_CHORDS;
		for (int i = 0; i < Progression.MAX_CHORDS; i++) {
			slots.add(new Rectangle(x + i * (sw + gap), HEADER + 128, sw, 62));
		}
		int row = HEADER + 202;
		playButton = new Rectangle(x, row, 112, 40);
		slower = new Rectangle(x + 122, row, 34, 40);
		faster = new Rectangle(x + 122 + 34 + 76, row, 34, 40);
		clearButton = new Rectangle(x + w - 58, row, 58, 40);
		int melodyX = faster.x + faster.width + 8;
		melodyButton = new Rectangle(melodyX, row, Math.max(64, clearButton.x - 8 - melodyX), 40);
		int half = (w - gap) / 2;
		styleButton = new Rectangle(x, row + 48, half, 32);
		voicingButton = new Rectangle(x + half + gap, row + 48, half, 32);
		presetButtons.clear();
		int pw = (w - gap * 2) / 3;
		for (int i = 0; i < Preset.values().length; i++) {
			presetButtons.add(new Rectangle(x + (i % 3) * (pw + gap), row + 112 + (i / 3) * 36, pw, 30));
		}
		// In melody mode the melody's piano roll takes the famous progressions' place.
		keysTop = Math.max(row + 112 + 36 + 76, height - 96);
		// Down to the line over the keyboard, so its rows are tall enough to draw notes on.
		melodyRoll = new Rectangle(x, row + 112, w, Math.max(66, keysTop - 36 - row - 112));
		tuneButton = new Rectangle(x + w - 124, melodyRoll.y - 27, 124, 23);
		fitButton = new Rectangle(tuneButton.x - 6 - 124, tuneButton.y, 124, 23);
		sheetArea = new Rectangle(8, HEADER + 6, width - 16, keysTop - 40 - HEADER);
		// Under the circle; over the sheet, in its lower left corner.
		// Save MIDI sits beside it: the two share the circle's width.
		int sheetWidth = sheet ? 190 : (x - 28 - 6) / 2;
		sheetButton = new Rectangle(16, sheet ? sheetArea.y + sheetArea.height - 42 : circleY + radius + 66, sheetWidth, 34);
		midiButton = new Rectangle(sheetButton.x + sheetWidth + 6, sheetButton.y, sheet ? 130 : sheetWidth, 34);
		sendButton = new Rectangle(150, 10, 122, 32);
		keepButton = new Rectangle(sendButton.x + sendButton.width + 104, 10, 76, 32);
		mineButton = new Rectangle(keepButton.x + keepButton.width + 6, 10, 72, 32);
	}

	/**
	 * A phone held upright: the circle in the top corner with the options and Sheet music beside it, then the chords,
	 * the progression, the controls and the famous progressions across the whole width, and the keyboard at the bottom.
	 */
	private void layOutNarrow(int width, int height) {
		int x = 14, w = width - 28, gap = 6;
		// Everything under the circle takes about 440 px; the circle gets what is left, within reason.
		radius = Math.max(66, Math.min(100, Math.min((width - 190) / 2, (height - HEADER - 460) / 2)));
		circleX = x + radius;
		circleY = HEADER + 10 + radius;
		int colX = circleX + radius + 14, colW = width - colX - 12;
		styleButton = new Rectangle(colX, HEADER + 12, colW, 40);
		voicingButton = new Rectangle(colX, HEADER + 58, colW, 40);
		int top = Math.max(circleY + radius, HEADER + 150) + 30;
		chordButtons.clear();
		int cw = (w - gap * 6) / 7;
		for (int i = 0; i < 7; i++) {
			chordButtons.add(new Rectangle(x + i * (cw + gap), top, cw, 56));
		}
		slots.clear();
		int sw = (w - gap * (Progression.MAX_CHORDS - 1)) / Progression.MAX_CHORDS;
		for (int i = 0; i < Progression.MAX_CHORDS; i++) {
			slots.add(new Rectangle(x + i * (sw + gap), top + 84, sw, 56));
		}
		int row = top + 152;
		playButton = new Rectangle(x, row, 88, 40);
		slower = new Rectangle(x + 96, row, 30, 40);
		faster = new Rectangle(x + 96 + 30 + 46, row, 30, 40);
		clearButton = new Rectangle(x + w - 54, row, 54, 40);
		int melodyX = faster.x + faster.width + 8;
		melodyButton = new Rectangle(melodyX, row, Math.max(64, clearButton.x - 8 - melodyX), 40);
		presetButtons.clear();
		int pw = (w - gap * 2) / 3;
		for (int i = 0; i < Preset.values().length; i++) {
			presetButtons.add(new Rectangle(x + (i % 3) * (pw + gap), row + 70 + (i / 3) * 36, pw, 30));
		}
		keysTop = Math.max(row + 70 + 66 + 34, height - 120);
		melodyRoll = new Rectangle(x, row + 70, w, Math.max(66, keysTop - 36 - row - 70));
		tuneButton = new Rectangle(x + w - 108, melodyRoll.y - 26, 108, 22);
		fitButton = new Rectangle(tuneButton.x - 6 - 96, tuneButton.y, 96, 22);
		sheetArea = new Rectangle(8, HEADER + 6, width - 16, keysTop - 40 - HEADER);
		sheetButton = sheet ? new Rectangle(16, sheetArea.y + sheetArea.height - 42, 190, 34) : new Rectangle(colX, HEADER + 104, colW, 34);
		// The header's buttons side by side: Send song, Save MIDI, and for a friend's song Keep it and Mine.
		sendButton = new Rectangle(12, 10, 96, 32);
		midiButton = new Rectangle(sendButton.x + sendButton.width + 6, 10, 92, 32);
		keepButton = new Rectangle(midiButton.x + midiButton.width + 6, 10, 72, 32);
		mineButton = new Rectangle(keepButton.x + keepButton.width + 6, 10, 68, 32);
	}

	/** A phone held on its side: no header and the tab the height of what a wide tab shows over its keyboard. */
	private boolean low() {
		return Look.isShort(getWidth(), getHeight());
	}

	/**
	 * A phone held on its side: the circle at the left with Sheet music and Save MIDI under it, and beside it the
	 * chords, the progression, one row of controls and options and one row of famous progressions. Send song ends
	 * the line over the keyboard, which keeps the bottom.
	 */
	private void layOutLow(int width, int height) {
		int gap = 6;
		keysTop = height - 8 - Math.max(48, Math.min(96, height - 268));
		int floor = keysTop - 34; // where the line over the keyboard starts
		radius = Math.max(60, Math.min(110, (floor - 6 - 38) / 2));
		circleX = 12 + radius;
		circleY = 6 + radius;
		int x = circleX + radius + 16, w = width - x - 12;
		chordButtons.clear();
		int cw = (w - gap * 6) / 7;
		for (int i = 0; i < 7; i++) {
			chordButtons.add(new Rectangle(x + i * (cw + gap), 20, cw, 48));
		}
		slots.clear();
		int sw = (w - gap * (Progression.MAX_CHORDS - 1)) / Progression.MAX_CHORDS;
		for (int i = 0; i < Progression.MAX_CHORDS; i++) {
			slots.add(new Rectangle(x + i * (sw + gap), 88, sw, 60));
		}
		int row = 154;
		playButton = new Rectangle(x, row, 92, 36);
		slower = new Rectangle(x + 98, row, 30, 36);
		faster = new Rectangle(x + 98 + 30 + 52, row, 30, 36);
		// Play chords and Voicing end the row, each a label over its value.
		int option = Math.max(84, Math.min(130, (w - 410) / 2));
		voicingButton = new Rectangle(x + w - option, row, option, 36);
		styleButton = new Rectangle(voicingButton.x - gap - option, row, option, 36);
		clearButton = new Rectangle(styleButton.x - gap - 54, row, 54, 36);
		int melodyX = faster.x + faster.width + gap;
		melodyButton = new Rectangle(melodyX, row, Math.max(64, clearButton.x - gap - melodyX), 36);
		presetButtons.clear();
		int presets = Preset.values().length;
		int pw = (w - gap * (presets - 1)) / presets;
		for (int i = 0; i < presets; i++) {
			presetButtons.add(new Rectangle(x + i * (pw + gap), row + 42, pw, Math.max(24, Math.min(34, floor - row - 44))));
		}
		melodyRoll = new Rectangle(x, row + 56, w, Math.max(20, floor - row - 56));
		tuneButton = new Rectangle(x + w - 112, row + 38, 112, 16);
		fitButton = new Rectangle(tuneButton.x - 6 - 100, tuneButton.y, 100, 16);
		sheetArea = new Rectangle(8, 2, width - 16, floor - 2); // from the top, so no heading shows over it
		int half = radius - 3;
		sheetButton = sheet ? new Rectangle(16, sheetArea.y + sheetArea.height - 38, 190, 30) : new Rectangle(12, circleY + radius + 6, half, 30);
		midiButton = new Rectangle(sheetButton.x + sheetButton.width + 6, sheetButton.y, sheet ? 130 : half, 30);
		// Send song ends the line over the keyboard; a friend's song has Keep it and Mine before it.
		sendButton = new Rectangle(width - 16 - 96, keysTop - 32, 96, 28);
		mineButton = new Rectangle(sendButton.x - 6 - 64, sendButton.y, 64, 28);
		keepButton = new Rectangle(mineButton.x - 6 - 72, sendButton.y, 72, 28);
	}

	private int keyboardHeight() {
		return Math.max(40, getHeight() - 12 - keysTop);
	}

	/** The on-screen key under the point, or -1. */
	private int keyAt(int x, int y) {
		layOut();
		return Look.keyAt(16, keysTop, getWidth() - 32, keyboardHeight(), getWidth() < NARROW, x, y);
	}

	private Object targetAt(int x, int y) {
		layOut();
		if (sheet) {
			// Over the sheet only its buttons, its guitar chords and the header's buttons answer (not the hidden circle).
			for (Rectangle box : visiting ? new Rectangle[] { sheetButton, midiButton, capoButton, sendButton, keepButton, mineButton } : new Rectangle[] { sheetButton, midiButton, capoButton, sendButton }) {
				if (box.contains(x, y)) {
					return box;
				}
			}
			for (Rectangle box : LeadSheet.chart(sheetArea, song).values()) {
				if (box.contains(x, y)) {
					return box;
				}
			}
			return null;
		}
		double dx = x - circleX, dy = y - circleY;
		double distance = Math.sqrt(dx * dx + dy * dy);
		if (distance <= radius && distance >= radius * 0.36) {
			double degrees = Math.toDegrees(Math.atan2(dy, dx)) + 90 + 15;
			int position = Math.floorMod((int) Math.floor(degrees / 30), 12);
			return distance >= radius * 0.66 ? 100 + position : 200 + position;
		}
		List<Rectangle> all = new ArrayList<>(chordButtons);
		all.addAll(slots.subList(0, Math.min(slots.size(), song.size() + (selected >= 0 ? 1 : 0))));
		if (!melodyMode) {
			all.addAll(presetButtons);
		} else {
			all.add(tuneButton);
			all.add(fitButton);
			all.add(melodyRoll);
		}
		all.add(melodyButton);
		all.add(playButton);
		all.add(slower);
		all.add(faster);
		all.add(styleButton);
		all.add(voicingButton);
		all.add(clearButton);
		all.add(sendButton);
		all.add(sheetButton);
		all.add(midiButton);
		if (visiting) {
			all.add(keepButton);
			all.add(mineButton);
		}
		for (Rectangle box : all) {
			if (box.contains(x, y)) {
				return box;
			}
		}
		return null;
	}

	// ---- drawing ----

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
		paintCircle(g);
		paintChordButtons(g);
		paintSlots(g);
		paintControls(g);
		if (melodyMode) {
			paintMelodyRoll(g);
		} else {
			paintPresets(g);
		}
		if (sheet) {
			Preset preset = song.matchingPreset();
			String title = visiting ? "A friend's song" : preset != null && song.melody().isEmpty() ? preset.title() : "Your song";
			LeadSheet.paint(g, sheetArea, song, title, playing, beat, capo);
		}
		paintSheetButton(g);
		paintInfo(g, keysTop - 14);
		paintKeys(g, keysTop);
	}

	private void paintHeader(Graphics2D g) {
		// Low, there is no header: its buttons end the line over the keyboard.
		boolean low = low();
		if (!low) {
			g.setColor(CARD);
			g.fillRect(0, 0, getWidth(), HEADER);
		}
		// Narrow, the tab names the Songwriter and the circle's middle the key, so the header keeps only its buttons.
		if (getWidth() >= NARROW && !low) {
			g.setColor(TEXT);
			g.setFont(new Font("SansSerif", Font.BOLD, 22));
			g.drawString("Songwriter", 18, 34);
			String key = song.keyName() + "   " + Progression.signature(song.position());
			g.setFont(new Font("SansSerif", Font.BOLD, 16));
			g.drawString(key, getWidth() - 18 - g.getFontMetrics().stringWidth(key), 33);
		}
		Rectangle b = sendButton;
		g.setColor(hover == b ? BLUE_HOVER : BLUE);
		g.fillRoundRect(b.x, b.y, b.width, b.height, 12, 12);
		g.setColor(Color.WHITE);
		g.setFont(new Font("SansSerif", Font.BOLD, 14));
		g.drawString("Send song", b.x + 12, b.y + 21);
		g.setFont(new Font("SansSerif", Font.PLAIN, 11));
		if (b.width > 110) {
			g.drawString("N", b.x + b.width - 18, b.y + 20);
		}
		if (visiting) {
			g.setColor(GOLD);
			g.setFont(new Font("SansSerif", Font.BOLD, 13));
			// Narrow, Save MIDI has the label's place; the gold Keep it and the line over the keys say whose song it is.
			if (getWidth() >= NARROW && !low) {
				g.drawString("From a friend:", b.x + b.width + 10, b.y + 21);
			}
			// On the header's card color: Keep it filled gold, Mine outlined.
			g.setColor(hover == keepButton ? GOLD.brighter() : GOLD);
			g.fillRoundRect(keepButton.x, keepButton.y, keepButton.width, keepButton.height, 12, 12);
			g.setColor(BACKGROUND);
			g.drawString("Keep it", keepButton.x + (keepButton.width - g.getFontMetrics().stringWidth("Keep it")) / 2, keepButton.y + 21);
			g.setColor(hover == mineButton ? CARD_HOVER : CARD);
			g.fillRoundRect(mineButton.x, mineButton.y, mineButton.width, mineButton.height, 12, 12);
			g.setColor(SOFT);
			g.drawRoundRect(mineButton.x, mineButton.y, mineButton.width - 1, mineButton.height - 1, 12, 12);
			g.setColor(TEXT);
			g.drawString("Mine", mineButton.x + (mineButton.width - g.getFontMetrics().stringWidth("Mine")) / 2, mineButton.y + 21);
		}
	}

	/**
	 * The circle of fifths: major keys round the outside, their relative minors inside. The key's own six chords
	 * (I, IV and V outside, vi, ii and iii inside) are the three neighbors in both rings.
	 */
	private void paintCircle(Graphics2D g) {
		int p = song.position();
		int heardPosition = -1;
		boolean heardMinor = false;
		if (heardDegree > 0 && !sounding.isEmpty()) {
			int root = song.triad(heardDegree)[0];
			String quality = song.quality(heardDegree);
			for (int i = 0; i < 12; i++) {
				if (quality.equals("") && Progression.tonicAt(i, false) == Math.floorMod(root, 12)) {
					heardPosition = i;
				} else if (quality.equals("m") && Progression.tonicAt(i, true) == Math.floorMod(root, 12)) {
					heardPosition = i;
					heardMinor = true;
				}
			}
		}
		for (int ring = 0; ring < 2; ring++) {
			boolean minor = ring == 1;
			double outer = radius * (minor ? 0.66 : 1.0), inner = radius * (minor ? 0.36 : 0.66);
			for (int i = 0; i < 12; i++) {
				int distance = Math.min(Math.floorMod(i - p, 12), Math.floorMod(p - i, 12));
				boolean home = i == p && minor == song.isMinor();
				Color fill = home ? BLUE : distance <= 1 ? SELECTED : CARD;
				if (i == heardPosition && minor == heardMinor) {
					fill = GOLD;
				} else if (same(hover, (minor ? 200 : 100) + i)) {
					fill = home ? BLUE_HOVER : CARD_HOVER;
				}
				fillSegment(g, i, inner, outer, fill);
				g.setColor(fill == GOLD ? BACKGROUND : distance <= 1 || home ? TEXT : SOFT);
				String name = Progression.keyName(i, minor);
				name = name.substring(0, name.indexOf(' '));
				g.setFont(new Font("SansSerif", Font.BOLD, minor ? 12 : 15));
				double angle = Math.toRadians(-90 + i * 30);
				double middle = (outer + inner) / 2;
				int tx = circleX + (int) Math.round(Math.cos(angle) * middle);
				int ty = circleY + (int) Math.round(Math.sin(angle) * middle);
				g.drawString(name, tx - g.getFontMetrics().stringWidth(name) / 2, ty + (minor ? 4 : 5));
			}
		}
		g.setColor(BACKGROUND);
		g.setStroke(new BasicStroke(2f));
		for (int i = 0; i < 12; i++) {
			double angle = Math.toRadians(-90 + i * 30 - 15);
			g.drawLine(circleX + (int) (Math.cos(angle) * radius * 0.36), circleY + (int) (Math.sin(angle) * radius * 0.36),
					circleX + (int) (Math.cos(angle) * radius), circleY + (int) (Math.sin(angle) * radius));
		}
		int ring = (int) (radius * 0.66);
		g.drawOval(circleX - ring, circleY - ring, ring * 2, ring * 2);
		g.setStroke(new BasicStroke(1f));
		// The middle names the key.
		String tonic = song.keyName();
		g.setColor(TEXT);
		g.setFont(new Font("SansSerif", Font.BOLD, 20));
		String note = tonic.substring(0, tonic.indexOf(' '));
		g.drawString(note, circleX - g.getFontMetrics().stringWidth(note) / 2, circleY + 2);
		g.setColor(SOFT);
		g.setFont(new Font("SansSerif", Font.PLAIN, 12));
		String mode = song.isMinor() ? "minor" : "major";
		g.drawString(mode, circleX - g.getFontMetrics().stringWidth(mode) / 2, circleY + 18);
		// Under it, how to use it (narrow, the chords take that room).
		if (getWidth() < NARROW || low()) {
			return;
		}
		g.setFont(new Font("SansSerif", Font.PLAIN, 12));
		int y = circleY + radius + 22;
		g.drawString("Click a key, or Left / Right to move a fifth.", 16, y);
		g.drawString("M: major or its relative minor.", 16, y + 17);
		g.drawString("Shaded: the key's six chords.", 16, y + 34);
	}

	/** One twelfth of a ring, as a polygon along both arcs. */
	private void fillSegment(Graphics2D g, int position, double inner, double outer, Color color) {
		int steps = 8;
		int[] xs = new int[2 * (steps + 1)];
		int[] ys = new int[2 * (steps + 1)];
		double start = Math.toRadians(-90 + position * 30 - 15);
		for (int k = 0; k <= steps; k++) {
			double angle = start + Math.toRadians(30.0 * k / steps);
			xs[k] = circleX + (int) Math.round(Math.cos(angle) * outer);
			ys[k] = circleY + (int) Math.round(Math.sin(angle) * outer);
			double back = start + Math.toRadians(30.0 * (steps - k) / steps);
			xs[steps + 1 + k] = circleX + (int) Math.round(Math.cos(back) * inner);
			ys[steps + 1 + k] = circleY + (int) Math.round(Math.sin(back) * inner);
		}
		g.setColor(color);
		g.fillPolygon(xs, ys, xs.length);
	}

	private void paintChordButtons(Graphics2D g) {
		int x = chordButtons.get(0).x, heading = chordButtons.get(0).y - 8;
		g.setColor(SOFT);
		g.setFont(new Font("SansSerif", Font.BOLD, 13));
		g.drawString("Chords in " + song.keyName(), x, heading);
		int last = selected > 0 ? song.degree(selected - 1) : selected < 0 && song.size() > 0 ? song.degree(song.size() - 1) : 0;
		int[] next = Progression.usualNext(last);
		for (int i = 0; i < 7; i++) {
			int degree = i + 1;
			Rectangle b = chordButtons.get(i);
			boolean lit = degree == heardDegree && !sounding.isEmpty();
			g.setColor(lit ? GOLD : hover == b ? CARD_HOVER : CARD);
			g.fillRoundRect(b.x, b.y, b.width, b.height, 12, 12);
			for (int n : next) {
				if (n == degree && !lit) {
					g.setColor(SUGGESTED);
					g.setStroke(new BasicStroke(2f));
					g.drawRoundRect(b.x + 1, b.y + 1, b.width - 2, b.height - 2, 12, 12);
					g.setStroke(new BasicStroke(1f));
					g.setColor(GOLD);
					g.fillOval(b.x + b.width - 11, b.y + 5, 6, 6);
				}
			}
			Color text = lit ? BACKGROUND : TEXT;
			g.setColor(text);
			String numeral = song.numeral(degree);
			g.setFont(Look.fitFont(g, numeral, Font.BOLD, 18, b.width - 8));
			g.drawString(numeral, b.x + (b.width - g.getFontMetrics().stringWidth(numeral)) / 2, b.y + 25);
			String name = song.chordName(degree);
			g.setFont(Look.fitFont(g, name, Font.PLAIN, 14, b.width - 8));
			g.drawString(name, b.x + (b.width - g.getFontMetrics().stringWidth(name)) / 2, b.y + 44);
			g.setColor(lit ? BACKGROUND : DIM);
			g.setFont(new Font("SansSerif", Font.PLAIN, 10));
			g.drawString(String.valueOf(degree), b.x + 5, b.y + b.height - 5);
		}
		if (next.length > 0) {
			// Beside the heading: what the gold rings mean.
			g.setColor(GOLD);
			g.setFont(new Font("SansSerif", Font.PLAIN, 12));
			Rectangle end = chordButtons.get(6);
			String hint = Look.fit(g, "Gold: often comes after " + song.numeral(last), end.x + end.width - x - 170);
			g.drawString(hint, end.x + end.width - g.getFontMetrics().stringWidth(hint), heading);
		}
	}

	private void paintSlots(Graphics2D g) {
		int x = slots.get(0).x;
		Rectangle first = slots.get(0);
		g.setColor(SOFT);
		g.setFont(new Font("SansSerif", Font.BOLD, 13));
		g.drawString("Your progression", x, first.y - 8);
		for (int i = 0; i < slots.size(); i++) {
			Rectangle s = slots.get(i);
			if (i >= song.size()) {
				g.setColor(CARD);
				g.drawRoundRect(s.x, s.y, s.width - 1, s.height - 1, 12, 12);
				if (i == song.size()) {
					g.setColor(DIM);
					g.setFont(new Font("SansSerif", Font.PLAIN, 20));
					g.drawString("+", s.x + s.width / 2 - 6, s.y + s.height / 2 + 7);
				}
				continue;
			}
			int degree = song.degree(i);
			boolean now = i == playing;
			g.setColor(now ? SELECTED : hover == s ? CARD_HOVER : CARD);
			g.fillRoundRect(s.x, s.y, s.width, s.height, 12, 12);
			if (now || i == selected) {
				g.setColor(i == selected ? BLUE : GOLD);
				g.setStroke(new BasicStroke(3f));
				g.drawRoundRect(s.x + 1, s.y + 1, s.width - 3, s.height - 3, 12, 12);
				g.setStroke(new BasicStroke(1f));
			}
			g.setColor(TEXT);
			String numeral = song.numeral(degree);
			g.setFont(Look.fitFont(g, numeral, Font.BOLD, 17, s.width - 6));
			g.drawString(numeral, s.x + (s.width - g.getFontMetrics().stringWidth(numeral)) / 2, s.y + 24);
			g.setColor(SOFT);
			String name = song.chordName(degree);
			g.setFont(Look.fitFont(g, name, Font.PLAIN, 13, s.width - 6));
			g.drawString(name, s.x + (s.width - g.getFontMetrics().stringWidth(name)) / 2, s.y + 42);
			// Four beat dots, lit up to the beat being played.
			for (int b = 0; b < 4; b++) {
				g.setColor(now && b <= beat ? GOLD : DIM);
				int dot = 5;
				int dx = s.x + s.width / 2 - 2 * (dot + 3) + b * (dot + 3) + 1;
				g.fillOval(dx, s.y + s.height - 13, dot, dot);
			}
		}
		g.setColor(DIM);
		g.setFont(new Font("SansSerif", Font.PLAIN, 12));
		String help = selected >= 0 ? "Pick a chord to put in its place. Esc: keep it." : "Click a chord to change it. Backspace: remove.";
		Rectangle last = slots.get(slots.size() - 1);
		g.drawString(Look.fit(g, help, last.x + last.width - x - 120), x + 120, first.y - 8);
	}

	private void paintControls(Graphics2D g) {
		boolean on = player.isPlaying();
		Rectangle b = playButton;
		g.setColor(hover == b ? BLUE_HOVER : BLUE);
		g.fillRoundRect(b.x, b.y, b.width, b.height, 22, 22);
		g.setColor(Color.WHITE);
		int cx = b.x + 22, cy = b.y + b.height / 2;
		if (on) {
			g.fillRect(cx - 7, cy - 8, 14, 16);
		} else {
			g.fillPolygon(new int[] { cx - 6, cx + 9, cx - 6 }, new int[] { cy - 9, cy, cy + 9 }, 3);
		}
		g.setFont(new Font("SansSerif", Font.BOLD, 16));
		g.drawString(on ? "Stop" : "Play", b.x + 42, cy + 6);

		paintSmallButton(g, slower, "-");
		paintSmallButton(g, faster, "+");
		g.setColor(TEXT);
		g.setFont(new Font("SansSerif", Font.BOLD, 16));
		String tempo = String.valueOf(song.tempo());
		int middle = (slower.x + slower.width + faster.x) / 2;
		g.drawString(tempo, middle - g.getFontMetrics().stringWidth(tempo) / 2, slower.y + 19);
		g.setColor(SOFT);
		g.setFont(new Font("SansSerif", Font.PLAIN, 11));
		g.drawString("beats/min", middle - g.getFontMetrics().stringWidth("beats/min") / 2, slower.y + 34);

		paintSmallButton(g, clearButton, "Clear");
		paintMelodyButton(g);
		paintOption(g, styleButton, "Play chords", song.style().title(), "S");
		paintOption(g, voicingButton, "Voicing", song.voicing().title(), "V");
	}

	/** Melody (R): blue while melody mode is on, with a red dot while what is played is being recorded. */
	private void paintMelodyButton(Graphics2D g) {
		Rectangle b = melodyButton;
		g.setColor(melodyMode ? hover == b ? BLUE_HOVER : BLUE : hover == b ? CARD_HOVER : CARD);
		g.fillRoundRect(b.x, b.y, b.width, b.height, 12, 12);
		boolean recording = melodyMode && player.isPlaying();
		g.setColor(recording ? RECORD : melodyMode ? Color.WHITE : SOFT);
		g.fillOval(b.x + 9, b.y + b.height / 2 - 5, 10, 10);
		g.setColor(melodyMode ? Color.WHITE : TEXT);
		g.setFont(Look.fitFont(g, "Melody", Font.BOLD, 14, b.width - 30));
		g.drawString("Melody", b.x + 24, b.y + b.height / 2 + 5);
	}

	/**
	 * The melody as a piano roll over the progression's bars: one column per eighth note, higher notes higher, the
	 * bar being played shaded and the beat playing marked in gold.
	 */
	private void paintMelodyRoll(Graphics2D g) {
		Rectangle r = melodyRoll;
		List<int[]> notes = song.melody();
		int bars = Math.max(1, song.size());
		int columns = bars * Progression.EIGHTHS;
		notes.removeIf(note -> note[0] >= columns); // past the last chord: kept, but not played until there are chords there
		if (drawing != null) {
			notes.add(drawing);
		}
		g.setColor(SOFT);
		g.setFont(new Font("SansSerif", Font.BOLD, 13));
		g.drawString("Melody (R)", r.x, r.y - 8);
		String count = notes.isEmpty() ? "No notes yet" : (notes.size() == 1 ? "1 note" : notes.size() + " notes") + ". Click one to take it out";
		g.setColor(DIM);
		g.setFont(new Font("SansSerif", Font.PLAIN, 12));
		int countEnd = fitButton.x - 10;
		if (g.getFontMetrics().stringWidth(count) > countEnd - r.x - 90 && count.contains(".")) {
			count = count.substring(0, count.indexOf('.')); // no room for the tip: the count alone
		}
		count = Look.fit(g, count, countEnd - r.x - 90);
		g.drawString(count, countEnd - g.getFontMetrics().stringWidth(count), r.y - 8);
		// Write a tune: gold, as the chords' suggestions are, at the heading's end.
		Rectangle t = tuneButton;
		g.setColor(hover == t ? GOLD.brighter() : GOLD);
		g.fillRoundRect(t.x, t.y, t.width, t.height, 10, 10);
		g.setColor(BACKGROUND);
		String tune = t.width > 120 ? "Write a tune  Q" : "Write a tune";
		g.setFont(Look.fitFont(g, tune, Font.BOLD, 13, t.width - 12));
		g.drawString(tune, t.x + (t.width - g.getFontMetrics().stringWidth(tune)) / 2, t.y + t.height / 2 + 5);
		// Fit chords, its other way round: gold outlined, beside it.
		Rectangle f = fitButton;
		g.setColor(hover == f ? CARD_HOVER : CARD);
		g.fillRoundRect(f.x, f.y, f.width, f.height, 10, 10);
		g.setColor(GOLD);
		g.drawRoundRect(f.x, f.y, f.width - 1, f.height - 1, 10, 10);
		String fit = "Fit chords";
		g.setFont(Look.fitFont(g, fit, Font.BOLD, 13, f.width - 12));
		g.drawString(fit, f.x + (f.width - g.getFontMetrics().stringWidth(fit)) / 2, f.y + f.height / 2 + 5);
		g.setColor(CARD);
		g.fillRoundRect(r.x, r.y, r.width, r.height, 10, 10);
		double[] grid = rollGrid();
		double column = grid[2], row = grid[3];
		int left = (int) grid[0], top = (int) grid[1], high = (int) grid[5];
		if (row >= 3) {
			// The key's notes as lanes, its home note brighter: a click snaps to them.
			Set<Integer> inKey = new HashSet<>();
			for (int note : song.scale()) {
				inKey.add(Math.floorMod(note, 12));
			}
			for (int note = (int) grid[4]; note <= high; note++) {
				if (inKey.contains(note % 12)) {
					g.setColor(note % 12 == Math.floorMod(song.tonic(), 12) ? CARD_HOVER.brighter() : CARD_HOVER);
					g.fillRect(left, top + (int) ((high - note) * row), r.width - 8, Math.max(1, (int) row - 1));
				}
			}
		}
		if (playing >= 0) {
			g.setColor(SELECTED);
			g.fillRect(left + (int) (playing * 8 * column), r.y + 2, (int) (8 * column), r.height - 4);
			g.setColor(new Color(255, 196, 60, 110));
			g.fillRect(left + (int) ((playing * 8 + beat * 2) * column), r.y + 2, (int) Math.ceil(2 * column), r.height - 4);
		}
		g.setColor(DIM);
		for (int bar = 1; bar < bars; bar++) {
			int bx = left + (int) (bar * 8 * column);
			g.drawLine(bx, r.y + 4, bx, r.y + r.height - 4);
		}
		for (int[] note : notes) {
			g.setColor(note == drawing ? GOLD : RIGHT);
			int nx = left + (int) (note[0] * column);
			int nw = Math.max(3, (int) (Math.min(note[2], columns - note[0]) * column) - 1);
			int ny = top + (int) ((high - note[1]) * row);
			g.fillRoundRect(nx, ny, nw, Math.max(3, (int) row), 4, 4);
		}
		if (notes.isEmpty()) {
			g.setColor(SOFT);
			g.setFont(new Font("SansSerif", Font.PLAIN, 13));
			String hint = player.isPlaying() ? "Draw a note here, or play the keys: each joins the loop."
					: "Draw a note here, or press Play and play the keys.";
			hint = Look.fit(g, hint, r.width - 16);
			g.drawString(hint, r.x + (r.width - g.getFontMetrics().stringWidth(hint)) / 2, r.y + r.height / 2 + 5);
		}
	}

	/** Sheet music (I) under the circle; over the sheet it takes you back. */
	private void paintSheetButton(Graphics2D g) {
		Rectangle b = sheetButton;
		g.setColor(sheet ? hover == b ? BLUE_HOVER : BLUE : hover == b ? CARD_HOVER : CARD);
		g.fillRoundRect(b.x, b.y, b.width, b.height, 12, 12);
		g.setColor(sheet ? Color.WHITE : TEXT);
		String label = sheet ? "Back to the circle" : "Sheet music";
		// A button too thin for its key's letter keeps less of an edge, for the label's sake.
		int edge = b.width > 110 ? 12 : 7;
		g.setFont(Look.fitFont(g, label, Font.BOLD, 14, b.width - 2 * edge));
		g.drawString(label, b.x + edge, b.y + 22);
		if (b.width > 110) {
			g.setColor(sheet ? Color.WHITE : DIM);
			g.setFont(new Font("SansSerif", Font.PLAIN, 11));
			g.drawString("I", b.x + b.width - 16, b.y + 21);
		}
		// Save MIDI (B): beside it, or narrow in the header.
		b = midiButton;
		boolean lit = sheet || b.y < HEADER;
		g.setColor(hover == b ? CARD_HOVER : lit ? SELECTED : CARD);
		g.fillRoundRect(b.x, b.y, b.width, b.height, 12, 12);
		g.setColor(TEXT);
		edge = b.width > 110 ? 12 : 7;
		g.setFont(Look.fitFont(g, "Save MIDI", Font.BOLD, 14, b.width - 2 * edge));
		g.drawString("Save MIDI", b.x + edge, b.y + (b.y < HEADER ? 21 : 22));
		if (b.width > 110) {
			g.setColor(lit ? TEXT : DIM);
			g.setFont(new Font("SansSerif", Font.PLAIN, 11));
			g.drawString("B", b.x + b.width - 18, b.y + 21);
		}
		if (!sheet || song.size() == 0) {
			return;
		}
		// Capo (G): gold while it offers an easier capo than the one on.
		b = capoButton;
		int best = LeadSheet.bestCapo(song);
		boolean offer = capo == 0 && best > 0;
		g.setColor(offer ? hover == b ? GOLD.brighter() : GOLD : hover == b ? CARD_HOVER : SELECTED);
		g.fillRoundRect(b.x, b.y, b.width, b.height, 12, 12);
		g.setColor(offer ? BACKGROUND : TEXT);
		label = offer ? "Try capo " + best : capo == 0 ? "Capo: none" : "Capo " + capo + (capo == best ? ", easiest" : "");
		g.setFont(Look.fitFont(g, label, Font.BOLD, 14, b.width - 36));
		g.drawString(label, b.x + 12, b.y + b.height / 2 + 5);
		g.setColor(offer ? BACKGROUND : DIM);
		g.setFont(new Font("SansSerif", Font.PLAIN, 11));
		g.drawString("G", b.x + b.width - 18, b.y + b.height / 2 + 4);
	}

	private void paintSmallButton(Graphics2D g, Rectangle b, String label) {
		g.setColor(hover == b ? CARD_HOVER : CARD);
		g.fillRoundRect(b.x, b.y, b.width, b.height, 12, 12);
		g.setColor(TEXT);
		g.setFont(new Font("SansSerif", Font.BOLD, label.length() == 1 ? 20 : 14));
		g.drawString(label, b.x + (b.width - g.getFontMetrics().stringWidth(label)) / 2, b.y + b.height / 2 + (label.length() == 1 ? 7 : 5));
	}

	private void paintOption(Graphics2D g, Rectangle b, String label, String value, String key) {
		g.setColor(hover == b ? CARD_HOVER : CARD);
		g.fillRoundRect(b.x, b.y, b.width, b.height, 12, 12);
		if (b.width < 200) {
			// Too narrow for one line: the label over the value.
			g.setFont(new Font("SansSerif", Font.PLAIN, 11));
			g.setColor(SOFT);
			g.drawString(label, b.x + 10, b.y + 15);
			g.setFont(new Font("SansSerif", Font.BOLD, 13));
			g.setColor(TEXT);
			g.drawString(Look.fit(g, value, b.width - 20), b.x + 10, b.y + 32);
			return;
		}
		g.setFont(new Font("SansSerif", Font.PLAIN, 13));
		g.setColor(SOFT);
		g.drawString(label + ":", b.x + 10, b.y + 21);
		int labelWidth = g.getFontMetrics().stringWidth(label + ": ");
		g.setColor(TEXT);
		g.setFont(new Font("SansSerif", Font.BOLD, 13));
		g.drawString(Look.fit(g, value, b.width - labelWidth - 34), b.x + 10 + labelWidth, b.y + 21);
		g.setColor(DIM);
		g.setFont(new Font("SansSerif", Font.PLAIN, 11));
		g.drawString(key, b.x + b.width - 10 - g.getFontMetrics().stringWidth(key), b.y + 20);
	}

	private void paintPresets(Graphics2D g) {
		Rectangle first = presetButtons.get(0);
		g.setColor(SOFT);
		g.setFont(new Font("SansSerif", Font.BOLD, 13));
		if (!low()) {
			g.drawString("Famous progressions (P)", first.x, first.y - 8);
		}
		Preset current = song.matchingPreset();
		for (int i = 0; i < presetButtons.size(); i++) {
			Preset preset = Preset.values()[i];
			Rectangle b = presetButtons.get(i);
			g.setColor(preset == current ? SELECTED : hover == b ? CARD_HOVER : CARD);
			g.fillRoundRect(b.x, b.y, b.width, b.height, 10, 10);
			g.setColor(preset == current ? GOLD : TEXT);
			g.setFont(Look.fitFont(g, preset.title(), Font.BOLD, 13, b.width - 12));
			g.drawString(preset.title(), b.x + 8, b.y + b.height / 2 + 5);
		}
	}

	/** One line over the keyboard: a notice, or the chord sounding and its notes. */
	private void paintInfo(Graphics2D g, int y) {
		String line;
		Color color = SOFT;
		if (!notice.isEmpty()) {
			line = notice;
			color = GOLD;
		} else if (sheet && !melodyMode && !player.isPlaying()) {
			line = "Your song as sheet music: click a guitar chord to hear it, Space plays, 1 to 7 add chords, R writes a melody, I goes back.";
		} else if (melodyMode && !player.isPlaying()) {
			line = "Melody: type A W S E D F T G Y H U J K (C" + (typedBase / 12 - 1)
					+ " up), Z / X: octave, or click the keys. Grey keys are not in " + song.keyName() + ".";
			color = TEXT;
		} else if (melodyMode && heardDegree > 0) {
			line = "Recording over " + song.chordName(heardDegree) + ": its notes " + song.noteNames(heardDegree)
					+ " are gold, the safest to land on.";
			color = TEXT;
		} else if (heardDegree > 0 && !sounding.isEmpty()) {
			line = song.chordName(heardDegree) + " (" + song.numeral(heardDegree) + " in " + song.keyName() + "): "
					+ song.noteNames(heardDegree);
			color = TEXT;
		} else if (song.size() == 0) {
			line = "Pick chords from the key above, or a famous progression, then press Play.";
		} else {
			line = "Space plays your progression round and round, with a bass line. Click the keys below (or R) to add a melody, or Q to have one written.";
		}
		g.setColor(color);
		int room = low() ? (visiting ? keepButton.x : sendButton.x) - 28 : getWidth() - 32;
		g.setFont(Look.fitFont(g, line, Font.BOLD, 14, room));
		g.drawString(Look.fit(g, line, room), 16, y);
	}

	/**
	 * The keyboard, with the chord's notes in gold and the bass in blue; in melody mode the notes out of the key are
	 * greyed and the melody's notes are green.
	 */
	private void paintKeys(Graphics2D g, int top) {
		Color[] colors = new Color[HIGH_NOTE + 1];
		if (melodyMode) {
			Set<Integer> inKey = new HashSet<>();
			for (int note : song.scale()) {
				inKey.add(Math.floorMod(note, 12));
			}
			for (int note = LOW_NOTE; note <= HIGH_NOTE; note++) {
				boolean in = inKey.contains(note % 12);
				colors[note] = isBlack(note) ? in ? IN_KEY_BLACK : null : in ? null : OUT_OF_KEY;
			}
		}
		String[] names = new String[HIGH_NOTE + 1];
		for (int note : sounding) {
			colors[note] = isBlack(note) ? GOLD_BLACK : GOLD;
			names[note] = Progression.noteName(note % 12, song.position());
		}
		for (int note : soundingBass) {
			colors[note] = isBlack(note) ? BASS_BLACK : BASS;
			names[note] = Progression.noteName(note % 12, song.position());
		}
		for (int note : player.melodySounding()) {
			colors[note] = isBlack(note) ? MELODY_BLACK : RIGHT;
			names[note] = Progression.noteName(note % 12, song.position());
		}
		Look.paintKeyboard(g, 16, top, getWidth() - 32, keyboardHeight(), getWidth() < NARROW, colors, names);
	}
}
