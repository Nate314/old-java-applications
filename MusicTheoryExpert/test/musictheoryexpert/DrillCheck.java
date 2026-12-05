package musictheoryexpert;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.Writer;
import java.util.Arrays;
import java.util.Random;

/** Self-check for the ear training drills, rounds and saved records. Run with java -ea. */
public class DrillCheck {
	public static void main(String[] args) throws IOException {
		Random random = new Random(7);
		for (Drill drill : Drill.values()) {
			if (drill == Drill.ECHO) {
				checkTunes(random);
				continue;
			}
			if (drill == Drill.PROGRESSIONS) {
				checkProgressions(random);
				continue;
			}
			boolean[] asked = new boolean[drill.choiceCount()];
			for (int i = 0; i < 500; i++) {
				Drill.Question question = drill.ask(random);
				int answer = question.answer();
				check(answer >= 0 && answer < drill.choiceCount(), drill + " answer in range");
				asked[answer] = true;
				int[][] steps = question.steps();
				for (int[] step : steps) {
					for (int note : step) {
						check(note >= 48 && note <= 96, drill + " note " + note + " is on the keyboard");
					}
				}
				checkSound(drill, answer, steps);
				// Every other answer, heard from the same note to compare, sounds as that answer and starts there.
				check(Arrays.deepEquals(drill.as(question, answer).steps(), steps), drill + " as itself is the question");
				int other = (answer + 1 + random.nextInt(drill.choiceCount() - 1)) % drill.choiceCount();
				int[][] compared = drill.as(question, other).steps();
				checkSound(drill, other, compared);
				check(compared[0][0] == steps[0][0], drill + " compared from the same note");
				for (int[] step : compared) {
					for (int note : step) {
						check(note >= 48 && note <= 96, drill + " compared note " + note + " is on the keyboard");
					}
				}
			}
			for (int choice = 0; choice < asked.length; choice++) {
				check(asked[choice], drill + " asks " + drill.choice(choice));
			}
		}
		check(EarTrainer.noteNames(new int[][] { { 67 }, { 71 }, { 74 }, { 67, 71, 74 } }).equals("G4 B4 D5"), "note names");
		check(EarTrainer.noteNames(new int[][] { { 66 } }).equals("F#4"), "sharp note name");

		Round round = new Round(Drill.MAJOR_MINOR, new Random(1));
		check(!round.answered() && round.index() == 0, "new round");
		round.next();
		check(round.index() == 0, "no moving on before answering");
		for (int i = 0; i < Round.QUESTIONS; i++) {
			int right = round.question().answer();
			boolean correct = round.answer(i < 3 ? 1 - right : right);
			check(correct == (i >= 3), "answer " + i);
			check(!round.answer(right), "a question is answered once");
			check(round.isOver() == (i == Round.QUESTIONS - 1), "over only after the last question");
			round.next();
		}
		check(round.score() == 7 && round.bestStreak() == 7 && round.streak() == 7, "score and streak");
		check(round.stars() == 1, "7 right is one star");
		check(Round.starsFor(10) == 3 && Round.starsFor(9) == 2 && Round.starsFor(8) == 2 && Round.starsFor(6) == 1
				&& Round.starsFor(5) == 0, "star rules");

		File file = File.createTempFile("drills", ".txt");
		file.deleteOnExit();
		try (Writer writer = new FileWriter(file)) {
			writer.write("NOT_A_DRILL=3,10\nSCALES=x,y\nCHORD_QUALITY=3,11\n");
		}
		DrillRecords records = DrillRecords.load(file);
		check(records.score(Drill.CHORD_QUALITY) == -1 && records.totalStars() == 0, "bad lines skipped");
		check(records.isOpen(Drill.MAJOR_MINOR) && !records.isOpen(Drill.CHORD_QUALITY), "only the first drill is open");
		check(records.suggested() == Drill.MAJOR_MINOR, "suggests the first drill");
		check(records.add(round), "first finished round is kept");
		check(!records.add(round), "the same score is not a new best");
		check(records.isOpen(Drill.CHORD_QUALITY) && !records.isOpen(Drill.BIG_INTERVALS), "a star opens the next drill");
		records = DrillRecords.load(file);
		check(records.score(Drill.MAJOR_MINOR) == 7 && records.stars(Drill.MAJOR_MINOR) == 1, "saved and read back");
		check(records.suggested() == Drill.MAJOR_MINOR, "suggests the drill without three stars");
		System.out.println("DrillCheck passed");
	}

	/**
	 * Play it back: the home chord, then a tune that starts on the home note, keeps to the major scale between the
	 * fifth below and the octave above, moves a step or two of the scale at a time, and over many tunes varies.
	 */
	private static void checkTunes(Random random) {
		int[] major = { 0, 2, 4, 5, 7, 9, 11 };
		java.util.Set<String> seen = new java.util.HashSet<>();
		for (int i = 0; i < 2000; i++) {
			Drill.Question question = Drill.ECHO.ask(random);
			int[][] steps = question.steps();
			int root = steps[0][0];
			check(question.answer() == 0 && Drill.ECHO.choiceCount() == 0, "a tune has no answers to pick");
			check(root >= 55 && root <= 66 && Arrays.equals(steps[0], new int[] { root, root + 4, root + 7 }), "tune opens on the home chord");
			check(steps.length == Drill.TUNE_NOTES + 1 && steps[1][0] == root, "tune starts on the home note");
			for (int s = 1; s < steps.length; s++) {
				int note = steps[s][0];
				check(steps[s].length == 1 && note >= root - 5 && note <= root + 12, "tune note " + note + " in range of " + root);
				check(Arrays.binarySearch(major, Math.floorMod(note - root, 12)) >= 0, "tune note " + note + " in the key of " + root);
				if (s > 1) {
					int leap = Math.abs(note - steps[s - 1][0]);
					check(leap >= 1 && leap <= 4, "tune moves a step or two, not " + leap);
				}
			}
			seen.add(Arrays.toString(new int[] { steps[2][0] - root, steps[3][0] - root, steps[4][0] - root }));
		}
		check(seen.size() >= 20, "tunes vary: " + seen.size());
	}

	/**
	 * Progressions: the home chord, then three chords of the key, each as Chords in a key plays that answer and each
	 * different from the chord before; every answer comes at every place; an answer heard to compare is that chord
	 * after the home chord.
	 */
	private static void checkProgressions(Random random) {
		Drill drill = Drill.PROGRESSIONS;
		boolean[][] asked = new boolean[Drill.PROGRESSION_CHORDS][drill.choiceCount()];
		java.util.Set<String> seen = new java.util.HashSet<>();
		for (int i = 0; i < 2000; i++) {
			Drill.Question question = drill.ask(random);
			int[][] steps = question.steps();
			int[] chords = question.chords();
			int root = steps[0][0];
			check(question.answer() == 0 && root >= 60 && root <= 71, "progression's home note in C4 to B4");
			check(Arrays.equals(steps[0], new int[] { root, root + 4, root + 7 }), "progression opens on the home chord");
			check(steps.length == Drill.PROGRESSION_CHORDS + 1 && chords.length == Drill.PROGRESSION_CHORDS, "three chords");
			int last = 0;
			for (int c = 0; c < chords.length; c++) {
				check(chords[c] >= 0 && chords[c] < drill.choiceCount() && chords[c] != last, "chord " + c + " changes");
				int[][] alone = Drill.CHORDS_IN_KEY.build(chords[c], root).steps();
				check(Arrays.equals(steps[c + 1], alone[1]), "chord " + c + " sounds as " + drill.choice(chords[c]));
				for (int note : steps[c + 1]) {
					check(note >= 48 && note <= 96, "progression note " + note + " is on the keyboard");
				}
				asked[c][chords[c]] = true;
				last = chords[c];
			}
			int other = random.nextInt(drill.choiceCount());
			check(Arrays.deepEquals(drill.as(question, other).steps(), Drill.CHORDS_IN_KEY.build(other, root).steps()),
					"a compared answer is that chord after the home chord");
			seen.add(Arrays.toString(chords));
		}
		for (int c = 0; c < Drill.PROGRESSION_CHORDS; c++) {
			for (int choice = 0; choice < drill.choiceCount(); choice++) {
				check(asked[c][choice] == (c > 0 || choice > 0), "chord " + c + " is " + drill.choice(choice) + " only after another chord");
			}
		}
		// Four choices for the first chord, four after each: 64 progressions.
		check(seen.size() == 64, "progressions vary: " + seen.size());
	}

	/** The last step (or, for scales and chords in a key, the whole question) sounds like the right answer. */
	private static void checkSound(Drill drill, int answer, int[][] steps) {
		int[] last = steps[steps.length - 1];
		switch (drill) {
		case MAJOR_MINOR:
		case CHORD_QUALITY:
			check(Arrays.equals(new int[] { last[1] - last[0], last[2] - last[0] }, Drill.TRIADS[answer]), drill + " triad");
			break;
		case BIG_INTERVALS:
			check(last[1] - last[0] == Drill.BIG_INTERVAL_STEPS[answer], drill + " interval");
			break;
		case ALL_INTERVALS:
			check(last[1] - last[0] == answer + 1, drill + " interval");
			break;
		case SCALES:
			int[] pattern = new int[][] { Notes.majorSteps, Notes.naturalMinorSteps, Notes.harmonicMinorSteps, Notes.melodicMinorSteps }[answer];
			check(steps.length == 8, "scale has eight notes");
			for (int i = 0; i < 7; i++) {
				check(steps[i + 1][0] - steps[i][0] == pattern[i], drill + " step " + i);
			}
			break;
		case SEVENTHS:
			check(steps.length == 5 && last.length == 4, "seventh chord: four notes, then together");
			check(Arrays.equals(new int[] { last[1] - last[0], last[2] - last[0], last[3] - last[0] }, Drill.SEVENTH_CHORDS[answer]), drill + " shape");
			for (int i = 0; i < 4; i++) {
				check(steps[i][0] == last[i], drill + " note " + i + " alone first");
			}
			// Each answer is the Chord finder's name for those notes, so the two tabs agree.
			ChordNamer.Reading named = ChordNamer.name(Arrays.asList(last[0], last[1], last[2], last[3])).get(0);
			check(named.root == last[0] % 12 && named.bass == named.root && named.quality == new ChordNamer.Quality[] {
					ChordNamer.Quality.MAJOR_7, ChordNamer.Quality.DOMINANT_7, ChordNamer.Quality.MINOR_7,
					ChordNamer.Quality.HALF_DIMINISHED, ChordNamer.Quality.DIMINISHED_7 }[answer], drill + " named " + named.name());
			break;
		case CHORDS_IN_KEY:
			check(steps.length == 2, "home chord then the question");
			int degree = Drill.DEGREES[answer];
			// The home chord's root is the key; the question's root is that degree of the major scale above it.
			int[] major = { 0, 2, 4, 5, 7, 9, 11 };
			check(last[0] - steps[0][0] == major[degree - 1], drill + " degree " + degree);
			break;
		default:
			throw new AssertionError("unchecked drill " + drill);
		}
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}
}
