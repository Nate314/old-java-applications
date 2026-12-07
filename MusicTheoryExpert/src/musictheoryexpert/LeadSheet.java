package musictheoryexpert;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * The Songwriter's song written out as a lead sheet: a treble staff with the key signature and 4/4, the chord
 * names over the bars, and the melody as notes and rests (or a slash a beat when there is no melody yet), four bars
 * a line (two while a song of up to four bars has a melody, to give its notes room), ending in a repeat sign because the song loops.
 * Over the music, as in a songbook, a guitar chord chart: each chord of the song once, as a box of its easiest shape.
 */
final class LeadSheet {
	/** Written lengths in eighths, longest first: whole, dotted half, half, dotted quarter, quarter, eighth. */
	static final int[] VALUES = { 8, 6, 4, 3, 2, 1 };
	/** Marks for {@link #accidentals}: no sign, or the sign to write (-1 flat, 0 natural, 1 sharp). */
	static final int NONE = 2;
	/** A stem not on a beam. */
	private static final int NO_BEAM = Integer.MIN_VALUE;
	/** A line of music's height before scaling: the chord names, the staff, and room for ledger lines and stems. */
	private static final int LINE_HEIGHT = 110;
	private static final String LETTERS = "CDEFGAB";
	/** Staff steps of the key signature's sharps and flats on a treble staff (F5 is 38, the top line). */
	private static final int[] SHARP_STEPS = { 38, 35, 39, 36, 33, 37, 34 }, FLAT_STEPS = { 34, 37, 33, 36, 32, 35, 31 };
	private static final Color PAPER = new Color(250, 247, 238), INK = new Color(32, 32, 40);
	private static final Color NOW = new Color(255, 226, 150), NOW_INK = new Color(196, 120, 0);
	/** The guitar chord chart's height over the music: the name, the open and unplayed strings' marks, four frets; less on a short sheet. */
	private static final int CHART_HEIGHT = 68, SHORT_CHART_HEIGHT = 50;
	/** Guitar shapes by the chord's notes and bass ({@link Guitar#shape} searches, and the sheet repaints every eighth). */
	private static final Map<Integer, int[]> SHAPES = new HashMap<>();
	/** Capo places offered: none, or frets 1 to 7. */
	static final int CAPOS = 8;

	/** One written note, chord or rest: its start in eighths from the song's start, its written length, its pitches (none for a rest), and whether it is tied to the next mark. */
	static final class Mark {
		final int slot, length;
		final int[] pitches;
		final boolean tied;

		Mark(int slot, int length, int[] pitches, boolean tied) {
			this.slot = slot;
			this.length = length;
			this.pitches = pitches;
			this.tied = tied;
		}

		boolean isRest() {
			return pitches.length == 0;
		}
	}

	private LeadSheet() {
	}

	/**
	 * The melody ({slot, pitch, length} notes) as marks over {@code bars} bars. Notes that start together are one
	 * chord as long as its longest note; a note still sounding when the next one starts is written up to it. Every
	 * gap is a rest, and a note over a bar line, or of a length no single note has, is written as tied notes.
	 */
	static List<Mark> marks(List<int[]> melody, int bars) {
		int end = bars * Progression.EIGHTHS;
		TreeMap<Integer, List<int[]>> starts = new TreeMap<>();
		for (int[] note : melody) {
			if (note[0] >= 0 && note[0] < end) {
				starts.computeIfAbsent(note[0], k -> new ArrayList<>()).add(note);
			}
		}
		List<Mark> marks = new ArrayList<>();
		int at = 0;
		for (Map.Entry<Integer, List<int[]>> start : starts.entrySet()) {
			int slot = start.getKey(), length = 0;
			TreeSet<Integer> pitches = new TreeSet<>();
			for (int[] note : start.getValue()) {
				length = Math.max(length, note[2]);
				pitches.add(note[1]);
			}
			Integer next = starts.higherKey(slot);
			int stop = Math.min(slot + length, next == null ? end : next);
			write(marks, at, slot, new int[0]);
			write(marks, slot, stop, pitches.stream().mapToInt(Integer::intValue).toArray());
			at = stop;
		}
		write(marks, at, end, new int[0]);
		return marks;
	}

	/** From {@code from} to {@code to}, split at the bar lines and into written lengths; a note's pieces are tied. */
	private static void write(List<Mark> marks, int from, int to, int[] pitches) {
		while (from < to) {
			int room = Math.min(to, (from / Progression.EIGHTHS + 1) * Progression.EIGHTHS) - from;
			int value = 1;
			for (int v : VALUES) {
				if (v <= room) {
					value = v;
					break;
				}
			}
			marks.add(new Mark(from, value, pitches, pitches.length > 0 && from + value < to));
			from += value;
		}
	}

	/**
	 * The eighth notes beamed together, as {first, last} mark indexes: each run of two or more eighth notes (not
	 * rests) in the same half bar, as 4/4 is beamed so the beats 1-2 and 3-4 can be read at a glance.
	 */
	static List<int[]> beams(List<Mark> marks) {
		List<int[]> beams = new ArrayList<>();
		for (int first = 0; first < marks.size(); first++) {
			int last = first;
			while (isEighth(marks, first) && isEighth(marks, last + 1) && marks.get(last + 1).slot / 4 == marks.get(first).slot / 4) {
				last++;
			}
			if (last > first) {
				beams.add(new int[] { first, last });
				first = last;
			}
		}
		return beams;
	}

	private static boolean isEighth(List<Mark> marks, int i) {
		return i < marks.size() && marks.get(i).length == 1 && !marks.get(i).isRest();
	}

	/** {staff step, accidental} for a pitch spelled in the key at {@code position}: C4 is step 28, F5 step 38. */
	static int[] spell(int pitch, int position) {
		String name = Progression.noteName(pitch, position);
		int accidental = name.length() == 1 ? 0 : name.charAt(1) == '#' ? 1 : -1;
		int natural = pitch - accidental;
		return new int[] { (Math.floorDiv(natural, 12) - 1) * 7 + LETTERS.indexOf(name.charAt(0)), accidental };
	}

	/** What the key signature at {@code position} does to each letter, C to B: 1 sharp, -1 flat, 0 nothing. */
	static int[] signature(int position) {
		int p = Math.floorMod(position, 12);
		int[] letters = new int[7];
		for (int i = 0; i < (p <= 6 ? p : 12 - p); i++) {
			letters[LETTERS.indexOf((p <= 6 ? "FCGDAEB" : "BEADGCF").charAt(i))] = p <= 6 ? 1 : -1;
		}
		return letters;
	}

	/**
	 * The sign to write before each pitch of each mark ({@link #NONE} for none): only where the note differs from
	 * the key signature or from an earlier sign on that line of the staff in the same bar. A note tied over from the
	 * mark before needs none.
	 */
	static List<int[]> accidentals(List<Mark> marks, int position) {
		int[] key = signature(position);
		List<int[]> signs = new ArrayList<>();
		Map<Integer, Integer> inBar = new TreeMap<>();
		int bar = -1;
		Mark before = null;
		for (Mark mark : marks) {
			if (mark.slot / Progression.EIGHTHS != bar) {
				bar = mark.slot / Progression.EIGHTHS;
				inBar.clear();
			}
			int[] sign = new int[mark.pitches.length];
			for (int i = 0; i < sign.length; i++) {
				int[] spelled = spell(mark.pitches[i], position);
				int current = inBar.getOrDefault(spelled[0], key[Math.floorMod(spelled[0], 7)]);
				boolean tiedOver = before != null && before.tied;
				sign[i] = spelled[1] == current || tiedOver ? NONE : spelled[1];
				inBar.put(spelled[0], spelled[1]);
			}
			signs.add(sign);
			before = mark;
		}
		return signs;
	}

	// ---- drawing ----

	/**
	 * Draws the sheet in {@code box}: {@code playing} is the bar playing (or -1) and {@code beat} its beat, so the
	 * bar is shaded and the notes sounding are inked in gold.
	 */
	static void paint(Graphics2D g, Rectangle box, Progression song, String title, int playing, int beat, int capo) {
		g.setColor(PAPER);
		g.fillRoundRect(box.x, box.y, box.width, box.height, 10, 10);
		g.setColor(INK);
		g.setFont(new Font("Serif", Font.BOLD, 22));
		Map<Integer, Rectangle> chart = chart(box, song);
		if (chart.isEmpty() || chart.values().iterator().next().height == CHART_HEIGHT) {
			g.drawString(title, box.x + (box.width - g.getFontMetrics().stringWidth(title)) / 2, box.y + 30);
		}
		g.setFont(new Font("Serif", Font.ITALIC, 14));
		String key = song.keyName();
		g.drawString(key, box.x + box.width - 18 - g.getFontMetrics().stringWidth(key), box.y + 30);
		// The tempo as a quarter note "= 100".
		int qx = box.x + 22, qy = box.y + 28;
		g.fillOval(qx, qy - 4, 8, 6);
		g.drawLine(qx + 7, qy - 2, qx + 7, qy - 16);
		g.drawString("= " + song.tempo(), qx + 14, qy + 2);
		if (capo > 0) {
			// As songbooks write it: the capo under the key, and the chart's boxes the shapes to finger.
			g.setFont(new Font("Serif", Font.BOLD, 14));
			String capoText = "Capo " + capo;
			g.drawString(capoText, box.x + box.width - 18 - g.getFontMetrics().stringWidth(capoText), box.y + 46);
		}
		if (song.size() == 0) {
			g.setFont(new Font("Serif", Font.ITALIC, 16));
			String hint = "Pick chords (1 to 7) and they are written out here.";
			g.drawString(hint, box.x + (box.width - g.getFontMetrics().stringWidth(hint)) / 2, box.y + box.height / 2);
			return;
		}
		int bars = song.size();
		List<Mark> marks = song.melody().isEmpty() ? new ArrayList<>() : marks(song.melody(), bars);
		int perLine = perLine(box, song);
		int lines = (bars + perLine - 1) / perLine;
		int gap = 8;
		int p = Math.floorMod(song.position(), 12);
		boolean sharps = p <= 6;
		int signs = sharps ? p : 12 - p;
		int firstBar = 34 + signs * 9 + 26;
		paintChart(g, chart, song, playing < 0 ? -1 : song.degree(playing), capo);
		Rectangle band = chart.values().iterator().next();
		int below = band.y + band.height + 6 - box.y - 46; // how far the chart pushes the music down
		int room = box.height - 96 - below;
		// The music is drawn for an 8 px staff gap, then scaled to fill the sheet: at most 1.3 times, and only as
		// much as leaves a melody's eighth notes 16 px apart.
		double fit = Math.min(room / (double) (lines * LINE_HEIGHT),
				(box.width - 36) / (double) (firstBar + perLine * (marks.isEmpty() ? 100 : 20 + 16 * Progression.EIGHTHS)));
		double scale = Math.max(0.6, Math.min(1.3, fit));
		Graphics2D sheet = g;
		g = (Graphics2D) sheet.create();
		g.translate(box.x + 18, box.y + 46 + below + Math.max(0, (int) (room - lines * LINE_HEIGHT * scale) / 2));
		g.scale(scale, scale);
		int left = 0, right = (int) ((box.width - 36) / scale);
		int barWidth = (right - firstBar) / perLine;
		List<int[]> signsOf = accidentals(marks, song.position());
		int now = playing < 0 ? -1 : playing * Progression.EIGHTHS + beat * 2;
		// Stems: each mark's direction and, for beamed eighths, where its stem meets the beam (y from the staff's
		// top line; NO_BEAM for a stem of its own length, with a flag on an eighth).
		boolean[] upOf = new boolean[marks.size()];
		int[] stemTo = new int[marks.size()];
		for (int m = 0; m < marks.size(); m++) {
			int[] range = range(marks.get(m), song.position());
			upOf[m] = range[0] + range[1] < 68;
			stemTo[m] = NO_BEAM;
		}
		List<int[]> beamLines = new ArrayList<>(); // {first mark, x0, y0, x1, y1, up}
		for (int[] beam : beams(marks)) {
			int sum = 0;
			for (int m = beam[0]; m <= beam[1]; m++) {
				int[] range = range(marks.get(m), song.position());
				sum += range[0] + range[1];
			}
			boolean up = sum < 68 * (beam[1] - beam[0] + 1); // the way the group's notes lean from the middle line
			int x0 = slotX(marks.get(beam[0]).slot, firstBar, perLine, barWidth), x1 = slotX(marks.get(beam[1]).slot, firstBar, perLine, barWidth);
			int y0 = stemEnd(range(marks.get(beam[0]), song.position()), up, gap), y1 = stemEnd(range(marks.get(beam[1]), song.position()), up, gap);
			y1 = Math.max(y0 - gap, Math.min(y0 + gap, y1)); // a beam rises or falls at most a staff space
			int shift = 0;
			for (int m = beam[0]; m <= beam[1]; m++) {
				int[] range = range(marks.get(m), song.position());
				int at = y0 + (y1 - y0) * (slotX(marks.get(m).slot, firstBar, perLine, barWidth) - x0) / (x1 - x0);
				// Every stem at least two and a half staff spaces long.
				int limit = up ? stepY(0, gap, range[1]) - 5 * gap / 2 : stepY(0, gap, range[0]) + 5 * gap / 2;
				shift = up ? Math.max(shift, at - limit) : Math.min(shift, at - limit);
			}
			y0 -= shift;
			y1 -= shift;
			for (int m = beam[0]; m <= beam[1]; m++) {
				upOf[m] = up;
				stemTo[m] = y0 + (y1 - y0) * (slotX(marks.get(m).slot, firstBar, perLine, barWidth) - x0) / (x1 - x0);
			}
			beamLines.add(new int[] { beam[0], x0, y0, x1, y1, up ? 1 : 0 });
		}
		for (int line = 0; line < lines; line++) {
			int top = line * LINE_HEIGHT + 42;
			int lastBar = Math.min(bars, (line + 1) * perLine) - line * perLine;
			int end = firstBar + lastBar * barWidth;
			if (playing >= line * perLine && playing < line * perLine + lastBar) {
				g.setColor(NOW);
				g.fillRect(firstBar + (playing % perLine) * barWidth + 1, top - 3 * gap, barWidth - 1, 8 * gap);
			}
			g.setColor(INK);
			g.setStroke(new BasicStroke(1f));
			for (int i = 0; i < 5; i++) {
				g.drawLine(left, top + i * gap, end, top + i * gap);
			}
			g.drawLine(left, top, left, top + 4 * gap);
			Look.paintTrebleClef(g, left + 14, top, gap);
			for (int i = 0; i < signs; i++) {
				paintSign(g, left + 42 + i * 9, stepY(top, gap, sharps ? SHARP_STEPS[i] : FLAT_STEPS[i]), sharps ? 1 : -1);
			}
			if (line == 0) {
				g.setFont(new Font("Serif", Font.BOLD, 19));
				int tx = firstBar - 20;
				g.drawString("4", tx, top + 2 * gap - 1);
				g.drawString("4", tx, top + 4 * gap - 1);
			}
			for (int b = 0; b < lastBar; b++) {
				int index = line * perLine + b;
				int bx = firstBar + b * barWidth;
				g.setColor(index == playing ? NOW_INK : INK);
				g.setFont(new Font("SansSerif", Font.BOLD, 15));
				g.drawString(song.chordName(song.degree(index)), bx + 6, top - 2 * gap - 4);
				g.setColor(INK);
				if (index > 0 || b > 0) {
					g.drawLine(bx, top, bx, top + 4 * gap);
				}
				if (marks.isEmpty()) {
					// No melody yet: a slash a beat, as a rhythm part is written.
					g.setStroke(new BasicStroke(3f));
					for (int beatAt = 0; beatAt < 4; beatAt++) {
						int sx = bx + 10 + beatAt * (barWidth - 14) / 4;
						g.setColor(index * Progression.EIGHTHS + beatAt * 2 == now ? NOW_INK : INK);
						g.drawLine(sx, top + 3 * gap, sx + gap, top + gap);
					}
					g.setStroke(new BasicStroke(1f));
					g.setColor(INK);
				}
			}
			// The end: a repeat sign, since the song loops; a line that does not end the song ends in a bar line.
			if (line == lines - 1) {
				g.fillOval(end - 12, top + gap + gap / 2 - 2, 4, 4);
				g.fillOval(end - 12, top + 2 * gap + gap / 2 - 2, 4, 4);
				g.drawLine(end - 6, top, end - 6, top + 4 * gap);
				g.fillRect(end - 3, top, 4, 4 * gap + 1);
			} else {
				g.drawLine(end, top, end, top + 4 * gap);
			}
			for (int m = 0; m < marks.size(); m++) {
				Mark mark = marks.get(m);
				int index = mark.slot / Progression.EIGHTHS;
				if (index / perLine != line) {
					continue;
				}
				int x = slotX(mark.slot, firstBar, perLine, barWidth);
				boolean sounding = now >= mark.slot && now < mark.slot + mark.length;
				g.setColor(sounding ? NOW_INK : INK);
				if (mark.isRest()) {
					if (mark.length == 8) {
						x = firstBar + (index % perLine) * barWidth + barWidth / 2 - gap / 2;
					}
					paintRest(g, x, top, gap, mark.length);
				} else {
					Mark next = m + 1 < marks.size() ? marks.get(m + 1) : null;
					int nextX = next == null ? x + 20 : slotX(next.slot, firstBar, perLine, barWidth);
					if (next != null && next.slot / Progression.EIGHTHS / perLine != line) {
						nextX = end + 6; // tied over to the next line: the tie runs off this line's end
					}
					paintNote(g, mark, signsOf.get(m), x, nextX, top, gap, song.position(), upOf[m],
							stemTo[m] == NO_BEAM ? NO_BEAM : top + stemTo[m]);
				}
			}
			g.setColor(INK);
			for (int[] beam : beamLines) {
				if (marks.get(beam[0]).slot / Progression.EIGHTHS / perLine == line) {
					// A beam half a staff space thick, on the stems' ends, its thickness toward the heads.
					int sx = beam[5] == 1 ? 9 : 0, thick = (beam[5] == 1 ? 1 : -1) * gap / 2;
					g.fillPolygon(new int[] { beam[1] + sx, beam[3] + sx + 1, beam[3] + sx + 1, beam[1] + sx },
							new int[] { top + beam[2], top + beam[4], top + beam[4] + thick, top + beam[2] + thick }, 4);
				}
			}
		}
		g.dispose();
	}

	/** The guitar chart's boxes, by degree: each chord of the song once, in the order they first come, centered under the title. */
	static Map<Integer, Rectangle> chart(Rectangle box, Progression song) {
		List<Integer> degrees = degrees(song);
		Map<Integer, Rectangle> chart = new LinkedHashMap<>();
		int width = degrees.isEmpty() ? 0 : Math.min(66, (box.width - 36) / degrees.size());
		int x = box.x + (box.width - width * degrees.size()) / 2;
		int perLine = perLine(box, song), lines = (song.size() + perLine - 1) / perLine;
		// On a sheet too short for the title, the chart and the music at three quarters size (a phone on its side),
		// a smaller chart takes the title's place, when it leaves the tempo and the key their corners.
		boolean low = box.height - 96 - CHART_HEIGHT < lines * LINE_HEIGHT * 0.75 && box.width - width * degrees.size() >= 240;
		for (int degree : degrees) {
			chart.put(degree, low ? new Rectangle(x, box.y + 4, width, SHORT_CHART_HEIGHT) : new Rectangle(x, box.y + 40, width, CHART_HEIGHT));
			x += width;
		}
		return chart;
	}

	/** Each chord of the song once, by degree, in the order they first come. */
	private static List<Integer> degrees(Progression song) {
		List<Integer> degrees = new ArrayList<>();
		for (int i = 0; i < song.size(); i++) {
			if (!degrees.contains(song.degree(i))) {
				degrees.add(song.degree(i));
			}
		}
		return degrees;
	}

	/** Bars a line: four, or two on a narrow sheet and while a song of up to four bars has a melody. */
	private static int perLine(Rectangle box, Progression song) {
		return box.width < Look.NARROW || !song.melody().isEmpty() && song.size() <= 4 ? 2 : 4;
	}

	/** The easiest guitar shape for the song's chord on {@code degree} (see {@link Guitar#shape}), low E first, or null. */
	static int[] shape(Progression song, int degree) {
		return shape(song, degree, 0);
	}

	/**
	 * The easiest shape to finger for that chord with a capo on fret {@code capo}: the shape of the chord {@code capo}
	 * half steps down, frets counted from the capo, which sounds as the song's chord.
	 */
	static int[] shape(Progression song, int degree, int capo) {
		List<Integer> notes = new ArrayList<>();
		for (int note : song.triad(degree)) {
			notes.add(note - capo);
		}
		return SHAPES.computeIfAbsent(ChordNamer.maskOf(notes) * 12 + Math.floorMod(notes.get(0), 12), key -> Guitar.shape(notes));
	}

	/** The chord a player reads in the box with a capo on fret {@code capo}: G for Bb with capo 3. */
	static String shapeName(Progression song, int degree, int capo) {
		int[] frets = shape(song, degree, capo);
		return capo == 0 || frets == null ? song.chordName(degree) : ChordNamer.name(Guitar.notes(frets)).get(0).name();
	}

	/**
	 * The capo (0 to 7) that leaves the fewest of the song's chords off the open chords (a shape with an open string
	 * and nothing past fret 3), which is what a capo is for; then the easiest shapes all told ({@link Guitar#cost}).
	 * A capo has to save a little to be worth putting on, and ties go lower.
	 */
	static int bestCapo(Progression song) {
		int best = 0, lowest = Integer.MAX_VALUE;
		for (int capo = 0; capo < CAPOS; capo++) {
			int cost = capo > 0 ? 50 : 0;
			for (int degree : degrees(song)) {
				int[] frets = shape(song, degree, capo);
				cost += frets == null ? 100_000 : Guitar.cost(frets) + (open(frets) ? 0 : 10_000);
			}
			if (cost < lowest) {
				lowest = cost;
				best = capo;
			}
		}
		return best;
	}

	/** An open chord: an open string rings and no finger goes past fret 3. */
	private static boolean open(int[] frets) {
		boolean ringing = false;
		for (int f : frets) {
			if (f > 3) {
				return false;
			}
			ringing |= f == 0;
		}
		return ringing;
	}

	/**
	 * The chart: each chord's name over a box of its shape, the strings upright and low E at the left, as guitar chord
	 * boxes are drawn: a dot a finger, a bar for a barre, o and x over open and unplayed strings, and the nut, or the
	 * first fret's number when the shape sits higher. The chord playing is gold.
	 */
	private static void paintChart(Graphics2D g, Map<Integer, Rectangle> chart, Progression song, int playingDegree, int capo) {
		for (Map.Entry<Integer, Rectangle> entry : chart.entrySet()) {
			Rectangle r = entry.getValue();
			int[] frets = shape(song, entry.getKey(), capo);
			boolean now = entry.getKey() == playingDegree;
			if (now) {
				g.setColor(NOW);
				g.fillRoundRect(r.x + 2, r.y, r.width - 4, r.height, 8, 8);
			}
			Color ink = now ? NOW_INK : INK;
			g.setColor(ink);
			String name = shapeName(song, entry.getKey(), capo);
			boolean small = r.height < CHART_HEIGHT;
			g.setFont(Look.fitFont(g, name, Font.BOLD, small ? 11 : 13, r.width - 6));
			g.drawString(name, r.x + (r.width - g.getFontMetrics().stringWidth(name)) / 2, r.y + (small ? 10 : 14));
			int left = r.x + 12, width = r.width - 24, top = r.y + (small ? 25 : 30), fret = small ? 6 : 9, dot = small ? 5 : 7;
			int high = 0, low = Integer.MAX_VALUE;
			for (int f : frets == null ? new int[0] : frets) {
				high = Math.max(high, f);
				low = f > 0 ? Math.min(low, f) : low;
			}
			int first = high <= 4 ? 1 : low;
			g.setStroke(new BasicStroke(1f));
			for (int s = 0; s < 6; s++) {
				int x = left + s * width / 5;
				g.drawLine(x, top, x, top + 4 * fret);
			}
			for (int f = 0; f <= 4; f++) {
				g.drawLine(left, top + f * fret, left + width, top + f * fret);
			}
			if (first == 1) {
				g.fillRect(left, top - 2, width + 1, 3);
			} else {
				g.setFont(new Font("SansSerif", Font.PLAIN, 9));
				g.drawString(first + "fr", left + width + 3, top + fret - 1);
			}
			if (frets == null) {
				continue;
			}
			int barre = Guitar.barre(frets), from = 0;
			while (barre > 0 && frets[from] != barre) {
				from++;
			}
			for (int s = 0; s < 6; s++) {
				int x = left + s * width / 5;
				if (frets[s] < 0) {
					g.drawLine(x - 2, top - 9, x + 2, top - 5);
					g.drawLine(x - 2, top - 5, x + 2, top - 9);
				} else if (frets[s] == 0) {
					g.drawOval(x - 2, top - 9, 4, 4);
				} else if (frets[s] != barre) {
					g.fillOval(x - dot / 2, top + (frets[s] - first) * fret + (fret - dot) / 2, dot, dot);
				} else if (s == from) {
					// A barre runs from its first string up to the top string (see Guitar.barre).
					g.fillRoundRect(x - dot / 2, top + (barre - first) * fret + (fret - dot) / 2, left + width - x + dot, dot, dot, dot);
				}
			}
		}
	}

	private static int stepY(int top, int gap, int step) {
		return top + (38 - step) * gap / 2;
	}

	/** A mark's x: its eighth's column in its bar on its line. */
	private static int slotX(int slot, int firstBar, int perLine, int barWidth) {
		return firstBar + (slot / Progression.EIGHTHS % perLine) * barWidth + 12 + slot % Progression.EIGHTHS * (barWidth - 20) / Progression.EIGHTHS;
	}

	/** A note or chord's lowest and highest staff steps. */
	private static int[] range(Mark mark, int position) {
		int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
		for (int pitch : mark.pitches) {
			int step = spell(pitch, position)[0];
			low = Math.min(low, step);
			high = Math.max(high, step);
		}
		return new int[] { low, high };
	}

	/** Where a stem of its own length (three and a half staff spaces past the far head) ends, from the staff's top line. */
	private static int stemEnd(int[] range, boolean up, int gap) {
		return up ? stepY(0, gap, range[1]) - 7 * gap / 2 : stepY(0, gap, range[0]) + 7 * gap / 2;
	}

	/**
	 * A note or chord: ledger lines, signs, heads, its stem (up or down; to {@code stemTo} on a beam, or its own
	 * length and a flag on an eighth when that is {@link #NO_BEAM}), its dot and its tie to {@code nextX}.
	 */
	private static void paintNote(Graphics2D g, Mark mark, int[] signs, int x, int nextX, int top, int gap, int position, boolean up, int stemTo) {
		int[] range = range(mark, position);
		Color ink = g.getColor();
		for (int i = 0; i < mark.pitches.length; i++) {
			int step = spell(mark.pitches[i], position)[0];
			int y = stepY(top, gap, step);
			g.setColor(INK);
			for (int s = 28; s >= step; s -= 2) {
				g.drawLine(x - 3, stepY(top, gap, s), x + 12, stepY(top, gap, s));
			}
			for (int s = 40; s <= step; s += 2) {
				g.drawLine(x - 3, stepY(top, gap, s), x + 12, stepY(top, gap, s));
			}
			g.setColor(ink);
			if (signs[i] != NONE) {
				paintSign(g, x - 9, y, signs[i]);
			}
			if (mark.length >= 4) {
				g.setStroke(new BasicStroke(2f));
				g.drawOval(x, y - 3, 9, 6);
				g.setStroke(new BasicStroke(1f));
			} else {
				g.fillOval(x, y - 3, 10, 7);
			}
			if (mark.length == 3 || mark.length == 6) {
				g.fillOval(x + 13, y - (step % 2 == 0 ? gap / 2 : 0) - 1, 3, 3);
			}
			if (mark.tied) {
				g.drawArc(x + 5, y + 3, Math.max(8, nextX - x), 6, 180, 180);
			}
		}
		if (mark.length == 8) {
			return;
		}
		g.setStroke(new BasicStroke(1.4f));
		int stemX = up ? x + 9 : x;
		int from = stepY(top, gap, up ? range[0] : range[1]), to = stemTo == NO_BEAM ? top + stemEnd(range, up, gap) : stemTo;
		g.drawLine(stemX, from, stemX, to);
		if (mark.length == 1 && stemTo == NO_BEAM) {
			g.drawLine(stemX, to, stemX + 6, to + (up ? gap + 3 : -gap - 3));
			g.drawLine(stemX + 6, to + (up ? gap + 3 : -gap - 3), stemX + 5, to + (up ? 2 * gap : -2 * gap));
		}
		g.setStroke(new BasicStroke(1f));
	}

	/** A sharp, flat or natural sign drawn with lines, centered on {@code y}, its right edge near {@code x}. */
	private static void paintSign(Graphics2D g, int x, int y, int sign) {
		if (sign == 1) {
			g.drawLine(x - 5, y - 6, x - 5, y + 7);
			g.drawLine(x - 2, y - 7, x - 2, y + 6);
			g.setStroke(new BasicStroke(2f));
			g.drawLine(x - 8, y - 1, x + 1, y - 3);
			g.drawLine(x - 8, y + 3, x + 1, y + 1);
			g.setStroke(new BasicStroke(1f));
		} else if (sign == -1) {
			g.drawLine(x - 6, y - 10, x - 6, y + 4);
			g.drawArc(x - 6, y - 3, 6, 7, 270, 180);
			g.drawLine(x - 6, y - 1, x - 3, y - 3);
		} else {
			g.drawLine(x - 6, y - 7, x - 6, y + 3);
			g.drawLine(x - 2, y - 3, x - 2, y + 7);
			g.setStroke(new BasicStroke(2f));
			g.drawLine(x - 6, y - 2, x - 2, y - 3);
			g.drawLine(x - 6, y + 3, x - 2, y + 2);
			g.setStroke(new BasicStroke(1f));
		}
	}

	/** A rest of {@code length} eighths at {@code x}, with a dot for dotted ones. */
	private static void paintRest(Graphics2D g, int x, int top, int gap, int length) {
		int middle = top + 2 * gap;
		if (length >= 4) {
			// Whole rest hangs from the fourth line; half rests sit on the middle line.
			g.fillRect(x, length == 8 ? top + gap : middle - gap / 2, gap + 2, gap / 2);
		} else if (length >= 2) {
			g.setStroke(new BasicStroke(2f));
			g.drawLine(x + 2, middle - 10, x + 6, middle - 5);
			g.drawLine(x + 6, middle - 5, x + 2, middle);
			g.drawLine(x + 2, middle, x + 6, middle + 5);
			g.drawLine(x + 6, middle + 5, x + 3, middle + 9);
			g.setStroke(new BasicStroke(1f));
		} else {
			g.fillOval(x + 1, middle - 6, 4, 4);
			g.setStroke(new BasicStroke(1.4f));
			g.drawLine(x + 3, middle - 3, x + 8, middle - 5);
			g.drawLine(x + 8, middle - 5, x + 4, middle + 7);
			g.setStroke(new BasicStroke(1f));
		}
		if (length == 3 || length == 6) {
			g.fillOval(x + gap + 6, middle - gap / 2 - 1, 3, 3);
		}
	}
}
