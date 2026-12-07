package musictheoryexpert;

import java.util.Random;

import musictheoryexpert.Notes.MusicalTerms;

/**
 * The ear training drills, easiest first. Each one plays a question (notes, chords or a scale, as MIDI note numbers)
 * and offers a few names to pick from; {@link #ask(Random)} makes a new question.
 */
public enum Drill {
	MAJOR_MINOR("Major or minor", "Is this chord major or minor?", 520, "Major", "Minor") {
		@Override
		Question build(int answer, int root) {
			return triad(answer, root, TRIADS[answer]);
		}
	},
	CHORD_QUALITY("Chord qualities", "Which kind of chord is this?", 520, "Major", "Minor", "Diminished", "Augmented") {
		@Override
		Question build(int answer, int root) {
			return triad(answer, root, TRIADS[answer]);
		}
	},
	BIG_INTERVALS("Five intervals", "How far apart are the two notes?", 640, "Major 2nd", "Major 3rd", "Perfect 4th",
			"Perfect 5th", "Octave") {
		@Override
		Question build(int answer, int root) {
			return interval(answer, root, BIG_INTERVAL_STEPS[answer]);
		}
	},
	ALL_INTERVALS("All intervals", "Name the interval between the two notes.", 640, "Minor 2nd", "Major 2nd",
			"Minor 3rd", "Major 3rd", "Perfect 4th", "Tritone", "Perfect 5th", "Minor 6th", "Major 6th", "Minor 7th",
			"Major 7th", "Octave") {
		@Override
		Question build(int answer, int root) {
			return interval(answer, root, answer + 1);
		}
	},
	SCALES("Scales", "Which scale is this?", 360, "Major", "Natural minor", "Harmonic minor", "Melodic minor") {
		@Override
		Question build(int answer, int root) {
			int[] scale = Notes.getScale(keyName(root), SCALE_TYPES[answer]);
			int[][] steps = new int[scale.length + 1][];
			for (int i = 0; i < scale.length; i++) {
				steps[i] = new int[] { scale[i] };
			}
			steps[scale.length] = new int[] { scale[0] + 12 };
			return new Question(answer, root, steps);
		}
	},
	CHORDS_IN_KEY("Chords in a key", "Home chord first. Which chord comes next?", 900, "I", "ii", "IV", "V", "vi") {
		@Override
		Question build(int answer, int root) {
			int[] scale = Notes.getScale(keyName(root), MusicalTerms.MAJOR);
			return new Question(answer, root, new int[][] { Notes.getTriadByRomanNumeral(scale, 1),
					Notes.getTriadByRomanNumeral(scale, DEGREES[answer]) });
		}
	},
	/** No answers to pick: the tune is played back on the keyboard, note for note. */
	ECHO("Play it back", "Play the tune back on the keys.", 600) {
		@Override
		Question ask(Random random) {
			return tune(random, randomRoot(random));
		}

		@Override
		Question build(int answer, int root) {
			return tune(new Random(root), root);
		}
	},
	/** Three chords after the home chord, named in order with the answers of Chords in a key. */
	PROGRESSIONS("Progressions", "Name the next three chords.", 900, "I", "ii", "IV", "V", "vi") {
		@Override
		Question ask(Random random) {
			return progression(random, 60 + random.nextInt(12));
		}

		/** An answer heard to compare is that chord after the home chord, as Chords in a key plays it. */
		@Override
		Question build(int answer, int root) {
			return CHORDS_IN_KEY.build(answer, root);
		}
	},
	/** The four notes of a seventh chord one at a time, then together, as Chord qualities plays a triad. */
	SEVENTHS("Seventh chords", "Which seventh chord is this?", 480, "Major 7th", "Dominant 7th", "Minor 7th",
			"Half-diminished", "Diminished 7th") {
		@Override
		Question build(int answer, int root) {
			int[] chord = SEVENTH_CHORDS[answer];
			return new Question(answer, root, new int[][] { { root }, { root + chord[0] }, { root + chord[1] },
					{ root + chord[2] }, { root, root + chord[0], root + chord[1], root + chord[2] } });
		}
	};

	/** Third and fifth above the root of a major, minor, diminished and augmented triad, in half steps. */
	static final int[][] TRIADS = { { 4, 7 }, { 3, 7 }, { 3, 6 }, { 4, 8 } };
	/** Third, fifth and seventh above the root of maj7, 7, m7, m7b5 and dim7 chords, in half steps. */
	static final int[][] SEVENTH_CHORDS = { { 4, 7, 11 }, { 4, 7, 10 }, { 3, 7, 10 }, { 3, 6, 10 }, { 3, 6, 9 } };
	static final int[] BIG_INTERVAL_STEPS = { 2, 4, 5, 7, 12 };
	static final MusicalTerms[] SCALE_TYPES = { MusicalTerms.MAJOR, MusicalTerms.NATURAL_MINOR,
			MusicalTerms.HARMONIC_MINOR, MusicalTerms.MELODIC_MINOR };
	static final int[] DEGREES = { 1, 2, 4, 5, 6 };
	/** Every step but the last sounds for the drill's step time; the last one rings for this long. */
	public static final int LAST_STEP_MILLIS = 1200;

	private final String title;
	private final String prompt;
	private final int stepMillis;
	private final String[] choices;

	Drill(String title, String prompt, int stepMillis, String... choices) {
		this.title = title;
		this.prompt = prompt;
		this.stepMillis = stepMillis;
		this.choices = choices;
	}

	/** What answer {@code answer} sounds like from {@code root} (a MIDI note; C4 to B4 names the key of a key drill). */
	abstract Question build(int answer, int root);

	/** A new question for this drill: a random answer from a random root. */
	Question ask(Random random) {
		int answer = random.nextInt(choiceCount());
		return build(answer, this == SCALES || this == CHORDS_IN_KEY ? 60 + random.nextInt(12) : randomRoot(random));
	}

	/** The same question as {@code question} had it been answer {@code answer}, from the same note, to compare by ear. */
	public Question as(Question question, int answer) {
		return build(answer, question.root);
	}

	public String title() {
		return title;
	}

	public String prompt() {
		return prompt;
	}

	public int stepMillis() {
		return stepMillis;
	}

	public String choice(int index) {
		return choices[index];
	}

	public int choiceCount() {
		return choices.length;
	}

	/** G3 (55) to F#4 (66), so every question sits in a comfortable range. */
	static int randomRoot(Random random) {
		return 55 + random.nextInt(12);
	}

	/** The key a root from C4 (60) to B4 names, such as "Fs". */
	static String keyName(int root) {
		return Notes.notesSharpBias[root - 60];
	}

	/** The three notes one at a time, then together. */
	static Question triad(int answer, int root, int[] intervals) {
		int third = root + intervals[0];
		int fifth = root + intervals[1];
		return new Question(answer, root, new int[][] { { root }, { third }, { fifth }, { root, third, fifth } });
	}

	/** The two notes one after the other, then together. */
	static Question interval(int answer, int low, int halfSteps) {
		int high = low + halfSteps;
		return new Question(answer, low, new int[][] { { low }, { high }, { low, high } });
	}

	/** Notes in a tune of the Play it back drill. */
	static final int TUNE_NOTES = 4;
	private static final int[] MAJOR = { 0, 2, 4, 5, 7, 9, 11 };

	/**
	 * The key's home chord, then a tune of {@link #TUNE_NOTES} notes of its major scale that starts on the home note
	 * and moves a step or two at a time (mostly one), between the fifth below and the octave above. Answer 0 is right.
	 */
	static Question tune(Random random, int root) {
		int[][] steps = new int[TUNE_NOTES + 1][];
		steps[0] = new int[] { root, root + 4, root + 7 };
		int degree = 0;
		for (int i = 1; i <= TUNE_NOTES; i++) {
			steps[i] = new int[] { root + 12 * Math.floorDiv(degree, 7) + MAJOR[Math.floorMod(degree, 7)] };
			int move;
			do {
				move = (random.nextInt(3) == 0 ? 2 : 1) * (random.nextBoolean() ? 1 : -1);
			} while (degree + move < -3 || degree + move > 7);
			degree += move;
		}
		return new Question(0, root, steps);
	}

	/** Chords after the home chord in a Progressions question. */
	static final int PROGRESSION_CHORDS = 3;

	/**
	 * The key's home chord, then {@link #PROGRESSION_CHORDS} chords of the key (I, ii, IV, V or vi in root position),
	 * each one different from the chord before it. Answer 0 is right; {@code chords} holds each chord's answer.
	 */
	static Question progression(Random random, int root) {
		int[] scale = Notes.getScale(keyName(root), MusicalTerms.MAJOR);
		int[] chords = new int[PROGRESSION_CHORDS];
		int[][] steps = new int[PROGRESSION_CHORDS + 1][];
		steps[0] = Notes.getTriadByRomanNumeral(scale, 1);
		int last = 0;
		for (int i = 0; i < PROGRESSION_CHORDS; i++) {
			// One of the four chords that are not the last one, so every change is heard.
			int chord = (last + 1 + random.nextInt(DEGREES.length - 1)) % DEGREES.length;
			chords[i] = chord;
			steps[i + 1] = Notes.getTriadByRomanNumeral(scale, DEGREES[chord]);
			last = chord;
		}
		return new Question(0, root, steps, chords);
	}

	/** What a question plays (steps of notes sounding together) and the index of the right choice. */
	public static final class Question {
		private final int answer;
		private final int root;
		private final int[][] steps;
		private final int[] chords;

		Question(int answer, int root, int[][] steps) {
			this(answer, root, steps, new int[0]);
		}

		Question(int answer, int root, int[][] steps, int[] chords) {
			this.answer = answer;
			this.root = root;
			this.steps = steps;
			this.chords = chords;
		}

		/** Progressions: the answer that names each chord after the home chord, in order (none on other drills). */
		public int[] chords() {
			return chords;
		}

		public int answer() {
			return answer;
		}

		public int[][] steps() {
			return steps;
		}
	}
}
