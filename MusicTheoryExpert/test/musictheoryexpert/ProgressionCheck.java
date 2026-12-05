package musictheoryexpert;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.Writer;
import java.util.Arrays;

import musictheoryexpert.Progression.Preset;
import musictheoryexpert.Progression.Style;
import musictheoryexpert.Progression.Voicing;

/** Self-check for the Songwriter's keys, chord names, voicing and saved song. Run with java -ea. */
public class ProgressionCheck {
	public static void main(String[] args) throws IOException {
		Progression song = new Progression();
		check(song.keyName().equals("G major") && !song.isMinor(), "opens in G major: " + song.keyName());
		check(Arrays.equals(song.degrees(), new int[] { 1, 4, 5, 1 }), "opens on I-IV-V-I");
		song.setVoicing(Voicing.ROOT);
		int[][] demo = song.voiced();
		check(Arrays.equals(demo[0], new int[] { 67, 71, 74 }) && Arrays.equals(demo[1], new int[] { 72, 76, 79 })
				&& Arrays.equals(demo[2], new int[] { 74, 78, 81 }), "root position is the original demo's chords");
		check(song.matchingPreset() == Preset.ORIGINAL, "the original demo preset");

		String[] gNames = { "G", "Am", "Bm", "C", "D", "Em", "F#dim" };
		String[] majorNumerals = { "I", "ii", "iii", "IV", "V", "vi", "vii°" };
		for (int d = 1; d <= 7; d++) {
			check(song.chordName(d).equals(gNames[d - 1]), "G major chord " + d + ": " + song.chordName(d));
			check(song.numeral(d).equals(majorNumerals[d - 1]), "major numeral " + d + ": " + song.numeral(d));
		}
		check(song.noteNames(7).equals("F# A C"), "vii of G: " + song.noteNames(7));

		song.setKey(11, false);
		check(song.keyName().equals("F major") && song.chordName(4).equals("Bb"), "F major has B flat: " + song.chordName(4));
		check(Progression.signature(11).equals("1 flat") && Progression.signature(1).equals("1 sharp")
				&& Progression.signature(0).equals("no sharps or flats") && Progression.signature(6).equals("6 sharps")
				&& Progression.signature(9).equals("3 flats"), "key signatures");
		check(Progression.keyName(9, false).equals("Eb major") && Progression.keyName(9, true).equals("c minor"),
				"three flats: Eb major, c minor");

		song.setKey(0, true);
		check(song.keyName().equals("A minor"), "C's relative minor: " + song.keyName());
		String[] aNames = { "Am", "Bdim", "C", "Dm", "Em", "F", "G" };
		String[] minorNumerals = { "i", "ii°", "III", "iv", "v", "VI", "VII" };
		for (int d = 1; d <= 7; d++) {
			check(song.chordName(d).equals(aNames[d - 1]), "A minor chord " + d + ": " + song.chordName(d));
			check(song.numeral(d).equals(minorNumerals[d - 1]), "minor numeral " + d + ": " + song.numeral(d));
		}

		// Every key: the circle's neighbors hold its major and minor chords, and the chord qualities follow the mode.
		String[] majorQualities = { "", "m", "m", "", "", "m", "dim" };
		String[] minorQualities = { "m", "dim", "", "m", "m", "", "" };
		for (int p = 0; p < 12; p++) {
			for (int m = 0; m < 2; m++) {
				boolean minor = m == 1;
				song.setKey(p, minor);
				check(song.tonic() == Progression.tonicAt(p, minor), "tonic");
				for (int d = 1; d <= 7; d++) {
					String expected = (minor ? minorQualities : majorQualities)[d - 1];
					check(song.quality(d).equals(expected), song.keyName() + " degree " + d + " is " + song.quality(d));
					int root = Math.floorMod(song.triad(d)[0], 12);
					if (!expected.equals("dim")) {
						boolean found = false;
						for (int q = p - 1; q <= p + 1; q++) {
							found |= Progression.tonicAt(q, expected.equals("m")) == root;
						}
						check(found, song.keyName() + " chord " + d + " sits next to the key on the circle");
					}
				}
			}
		}

		// Smooth voicing: the same notes as the chord, kept in range, moving no more than root position does.
		song.setVoicing(Voicing.SMOOTH);
		for (int p = 0; p < 12; p++) {
			for (int a = 1; a <= 7; a++) {
				for (int b = 1; b <= 7; b++) {
					song.setKey(p, p % 2 == 0);
					song.clear();
					song.add(a);
					song.add(b);
					int[][] chords = song.voiced();
					int[] root = song.triad(b);
					int[] pitches = pitchClasses(chords[1]);
					check(Arrays.equals(pitches, pitchClasses(root)), "smooth voicing keeps the chord's notes");
					check(chords[1][0] >= 52 && chords[1][2] <= 84 && chords[1][0] < chords[1][1] && chords[1][1] < chords[1][2],
							"smooth voicing in range and in order " + Arrays.toString(chords[1]));
					check(chords[1][2] - chords[1][0] < 12, "close position");
					check(chords[0][0] >= 52 && chords[0][2] <= 84, "first chord in range");
					if (root[0] >= 52 && root[2] <= 84) {
						check(move(chords[0], chords[1]) <= move(chords[0], root), "moves no more than root position");
					}
				}
			}
		}
		song.setKey(0, false);
		song.clear();
		song.add(1);
		song.add(4);
		song.add(5);
		int[][] cChords = song.voiced();
		check(Arrays.equals(cChords[1], new int[] { 60, 65, 69 }), "C to F keeps C: " + Arrays.toString(cChords[1]));
		check(Arrays.equals(cChords[2], new int[] { 62, 67, 71 }), "F to G: " + Arrays.toString(cChords[2]));
		check(song.bassOf(4) == 53 && song.bassOf(5) == 55, "bass notes are the roots in the third octave");

		// Editing and presets.
		song.clear();
		for (int i = 0; i < 9; i++) {
			check(song.add(1 + i % 7) == i < Progression.MAX_CHORDS, "eight chords at most");
		}
		check(!song.add(0) && !song.add(8), "degrees 1 to 7 only");
		song.set(0, 6);
		song.remove(7);
		check(song.size() == 7 && song.degree(0) == 6, "set and remove");
		song.setKey(3, false);
		song.apply(Preset.MINOR);
		check(song.isMinor() && song.position() == 3 && song.keyName().equals("F# minor"), "minor preset goes to the relative minor: " + song.keyName());
		song.apply(Preset.CANON);
		check(!song.isMinor() && song.size() == 8 && song.matchingPreset() == Preset.CANON, "canon preset");
		check(Arrays.equals(Progression.usualNext(5), new int[] { 1, 6 }) && Progression.usualNext(0).length == 0, "usual next chords");
		song.setTempo(500);
		check(song.tempo() == Progression.MAX_TEMPO, "tempo capped");
		song.setTempo(10);
		check(song.tempo() == Progression.MIN_TEMPO, "tempo floor");

		// The melody: kept as if in C, so it moves with the key, and stays put for the relative minor.
		song.setKey(0, false);
		song.clearMelody();
		song.addNote(0, 64, 2);
		song.addNote(0, 64, 4);
		song.addNote(3, 67, 20);
		song.addNote(-1, 60, 1);
		song.addNote(Progression.MAX_CHORDS * Progression.EIGHTHS, 60, 1);
		check(song.melody().size() == 2, "same slot and pitch replaces, out of range is skipped: " + song.melody().size());
		check(song.notesAt(0).size() == 1 && song.notesAt(0).get(0)[1] == 64 && song.notesAt(0).get(0)[2] == 4, "the note at 0");
		check(song.notesAt(3).get(0)[2] == Progression.LONGEST_NOTE && song.notesAt(1).isEmpty(), "length capped at a bar");
		song.setKey(1, false);
		check(song.notesAt(0).get(0)[1] == 59, "to G major the melody moves down a fourth: " + song.notesAt(0).get(0)[1]);
		song.setKey(6, false);
		check(song.notesAt(0).get(0)[1] == 70, "to F# major it moves up: " + song.notesAt(0).get(0)[1]);
		song.setKey(6, true);
		check(song.notesAt(0).get(0)[1] == 70, "the relative minor keeps the notes");
		for (int p = 0; p < 12; p++) {
			check(Math.abs(Progression.shift(p)) <= 6 && Math.floorMod(Progression.shift(p), 12) == Progression.tonicAt(p, false),
					"shift " + p);
		}
		song.setKey(1, false);
		song.addNote(5, 59, 1);
		check(song.notesAt(5).get(0)[1] == 59, "a note added in G stays where it was played");
		// Drawing on the piano roll: a click snaps to the key and a click on a note takes it out, in any key.
		check(song.nearestInKey(66.4, 60, 81) == 66 && song.nearestInKey(65, 60, 81) == 64 && song.nearestInKey(90, 60, 81) == 81,
				"in G the roll snaps to F#, to E for F (a tie goes down), and stays in range");
		check(!song.removeNote(5, 60) && song.notesAt(5).size() == 1, "only the note there at that pitch is taken out");
		song.setKey(6, false);
		int moved = song.notesAt(5).get(0)[1];
		check(song.removeNote(5, moved) && song.notesAt(5).isEmpty(), "a note is taken out where it sounds after a key change");
		song.setKey(1, false);
		song.addNote(5, 59, 1);

		// Saving and loading.
		File file = File.createTempFile("songwriter", ".txt");
		file.deleteOnExit();
		song.setKey(10, true);
		song.clear();
		song.add(1);
		song.add(6);
		song.add(7);
		song.setTempo(120);
		song.setStyle(Style.ARPEGGIO);
		song.setVoicing(Voicing.ROOT);
		song.save(file);
		Progression loaded = Progression.load(file);
		check(loaded.position() == 10 && loaded.isMinor() && Arrays.equals(loaded.degrees(), new int[] { 1, 6, 7 })
				&& loaded.tempo() == 120 && loaded.style() == Style.ARPEGGIO && loaded.voicing() == Voicing.ROOT, "saved song loads");
		check(loaded.melody().size() == 3 && loaded.notesAt(5).get(0)[1] == song.notesAt(5).get(0)[1]
				&& loaded.notesAt(3).get(0)[2] == Progression.LONGEST_NOTE, "the melody is saved");
		try (Writer writer = new FileWriter(file)) {
			writer.write("key=nine\nminor=true\nchords=2,x,9,5,1,1,1,1,1,1,1,1\nstyle=JAZZ\ntempo=72\nnonsense\n"
					+ "melody=0:60:2,99:60:1,1:200:1,2:62,x,3:61:1\n");
		}
		loaded = Progression.load(file);
		check(loaded.position() == 1 && loaded.isMinor() && loaded.tempo() == 72 && loaded.style() == Style.BLOCK,
				"bad values keep the defaults");
		check(loaded.melody().size() == 2 && loaded.notesAt(0).get(0)[2] == 2, "bad melody notes are skipped");
		check(Progression.load(new File(file.getPath() + ".missing")).matchingPreset() == Preset.ORIGINAL, "no file: the demo");

		// The song as a link: the code carries all of it, and anything else is refused.
		check(new Progression().code().equals("1M1451.100.00"), "the demo's code: " + new Progression().code());
		Progression sent = Progression.fromCode(song.code());
		check(sent != null && sent.code().equals(song.code()) && sent.position() == 10 && sent.isMinor()
				&& Arrays.equals(sent.degrees(), new int[] { 1, 6, 7 }) && sent.tempo() == 120 && sent.style() == Style.ARPEGGIO
				&& sent.voicing() == Voicing.ROOT, "a sent song arrives the same: " + song.code());
		check(sent.melody().size() == 3 && sent.notesAt(5).get(0)[1] == song.notesAt(5).get(0)[1]
				&& sent.notesAt(3).get(0)[2] == Progression.LONGEST_NOTE, "with its melody");
		Progression full = Progression.fromCode("bM12345671.180.21");
		check(full != null && full.position() == 11 && full.size() == 8 && full.melody().isEmpty(), "eight chords, no melody");
		for (String bad : new String[] { null, "", "1M1451", "cM1451.100.00", "1M.100.00", "1M123456712.100.00", "1M1851.100.00",
				"1M1451.59.00", "1M1451.181.00", "1M1451.100.30", "1M1451.100.02", "1M1451.100.00.", "1M1451.100.00.ABC",
				"1M1451.100.00.ACAA", "1M1451.100.00.ACAJ", "1M1451.100.00.AH__", "1m1451.100.00.ABC<", "1M1451.100.00 ", "1M1451.100.00.ABAB.ABAB", "1M1451..100.00" }) {
			check(Progression.fromCode(bad) == null, "refused: " + bad);
		}
		StringBuilder huge = new StringBuilder("1M1.100.00.");
		while (huge.length() <= Progression.MAX_CODE) {
			huge.append("ABAB");
		}
		check(Progression.fromCode(huge.toString()) == null, "a code longer than the tab writes is refused");
		checkTunes();
		checkFit();
		System.out.println("ProgressionCheck passed");
	}

	/** Write a tune: in every preset, key and many seeds, the tune fills each bar, beats on chord notes, the rest in key. */
	private static void checkTunes() {
		for (Preset preset : Preset.values()) {
			for (int position = 0; position < 12; position++) {
				for (int seed = 0; seed < 40; seed++) {
					Progression song = new Progression();
					song.apply(preset);
					song.setKey(position, preset.minor());
					song.addNote(3, 61, 2); // a played melody is replaced
					song.compose(new java.util.Random(seed * 31 + position));
					java.util.List<int[]> notes = song.melody();
					notes.sort((a, b) -> a[0] - b[0]);
					int[] scale = pitchClasses(song.scale());
					int end = 0, previous = -1;
					for (int[] note : notes) {
						String where = preset + " key " + position + " seed " + seed + " slot " + note[0];
						check(note[0] == end, "one note after another, no gaps: " + where);
						int bar = note[0] / Progression.EIGHTHS;
						check((note[0] + note[2] - 1) / Progression.EIGHTHS == bar, "no note crosses a bar line: " + where);
						check(note[1] >= Progression.TUNE_LOW && note[1] <= Progression.TUNE_HIGH, "in range: " + where);
						check(Arrays.binarySearch(scale, Math.floorMod(note[1], 12)) >= 0, "in the key: " + where);
						if (note[0] % 2 == 0) {
							check(Arrays.binarySearch(pitchClasses(song.triad(song.degree(bar))), Math.floorMod(note[1], 12)) >= 0,
									"a chord note on the beat: " + where);
						}
						check(previous < 0 || Math.abs(note[1] - previous) <= 12, "no leap past an octave: " + where);
						previous = note[1];
						end += note[2];
					}
					check(end == song.size() * Progression.EIGHTHS, "fills every bar: " + preset + " " + position + " " + seed);
					int[] last = notes.get(notes.size() - 1);
					check(Math.floorMod(last[1] - song.triad(song.degree(song.size() - 1))[0], 12) == 0 && last[2] >= 4,
							"ends long on the last chord's root: " + preset + " " + position + " " + seed);
					check(Progression.fromCode(song.code()).code().equals(song.code()), "a written tune can be sent");
				}
			}
		}
		Progression empty = new Progression();
		empty.clear();
		empty.compose(new java.util.Random(1));
		check(empty.melody().isEmpty(), "no chords, no tune");
	}

	/** Fit chords: arpeggios find their chords, in major and minor; bars with no notes keep theirs. */
	private static void checkFit() {
		int[][] arpeggios = { { 60, 64, 67, 72 }, { 65, 69, 72, 77 }, { 67, 71, 74, 79 } };
		for (boolean minor : new boolean[] { false, true }) {
			Progression song = new Progression();
			song.setKey(0, minor); // C major, or A minor with the same notes
			song.clear();
			for (int bar = 0; bar < 4; bar++) {
				song.add(2);
			}
			int shift = minor ? -3 : 0; // A C E, D F A, E G B in A minor
			for (int bar = 0; bar < 3; bar++) {
				for (int k = 0; k < 4; k++) {
					song.addNote(bar * 8 + k * 2, arpeggios[bar][k] + shift, 2);
				}
			}
			song.addNote(24, 72 + shift, 8);
			check(Arrays.equals(song.fitChords(), new int[] { 1, 4, 5, 1 }), (minor ? "i iv v i" : "I IV V I") + ": " + Arrays.toString(song.fitChords()));
		}
		Progression quiet = new Progression();
		quiet.setKey(0, false);
		quiet.clear();
		for (int degree : new int[] { 2, 6, 3, 4 }) {
			quiet.add(degree);
		}
		check(Arrays.equals(quiet.fitChords(), new int[] { 2, 6, 3, 4 }), "no melody, no change");
		quiet.addNote(0, 60, 2);
		quiet.addNote(2, 64, 2);
		quiet.addNote(4, 67, 4);
		quiet.addNote(40, 62, 8); // past the last chord: not heard, not fitted
		check(Arrays.equals(quiet.fitChords(), new int[] { 1, 6, 3, 4 }), "only the bar with notes changes: " + Arrays.toString(quiet.fitChords()));
		quiet.clear();
		check(quiet.fitChords().length == 0, "no chords, nothing to fit");
		for (Preset preset : Preset.values()) {
			for (int seed = 0; seed < 20; seed++) {
				Progression song = new Progression();
				song.apply(preset);
				song.compose(new java.util.Random(seed));
				int[] fit = song.fitChords();
				check(fit.length == song.size(), "a chord a bar: " + preset);
				for (int bar = 0; bar < fit.length; bar++) {
					int[] chord = pitchClasses(song.triad(fit[bar]));
					for (int[] note : song.notesAt(bar * Progression.EIGHTHS)) {
						check(Arrays.binarySearch(chord, Math.floorMod(note[1], 12)) >= 0, "a written tune's downbeat is in its fitted chord: " + preset + " " + seed + " bar " + bar);
					}
				}
			}
		}
	}

	private static int[] pitchClasses(int[] chord) {
		int[] pitches = new int[chord.length];
		for (int i = 0; i < chord.length; i++) {
			pitches[i] = Math.floorMod(chord[i], 12);
		}
		Arrays.sort(pitches);
		return pitches;
	}

	private static int move(int[] from, int[] to) {
		int total = 0;
		for (int i = 0; i < from.length; i++) {
			total += Math.abs(from[i] - to[i]);
		}
		return total;
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}
}
