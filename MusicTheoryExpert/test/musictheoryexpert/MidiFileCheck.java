package musictheoryexpert;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.sound.midi.MetaMessage;
import javax.sound.midi.MidiEvent;
import javax.sound.midi.MidiSystem;
import javax.sound.midi.Sequence;
import javax.sound.midi.ShortMessage;
import javax.sound.midi.Track;

import musictheoryexpert.Progression.Preset;
import musictheoryexpert.Progression.Style;
import musictheoryexpert.Progression.Voicing;

/**
 * Self-check for the Songwriter's MIDI file: Java's own MIDI file reader must read it back as the song. It reads
 * the file only, and opens no synthesizer. Run with java -ea.
 */
public class MidiFileCheck {
	public static void main(String[] args) throws Exception {
		// The original demo, held chords in root position: I-IV-V-I in G major at 100.
		Progression song = new Progression();
		song.setVoicing(Voicing.ROOT);
		song.setStyle(Style.BLOCK);
		Sequence file = read(song);
		check(file.getDivisionType() == Sequence.PPQ && file.getResolution() == 480, "480 ticks a quarter note");
		Track[] tracks = file.getTracks();
		check(tracks.length == 4, "a tempo track and three parts: " + tracks.length);
		check(file.getTickLength() == 4 * 4 * 480, "four bars long: " + file.getTickLength());
		for (Track track : tracks) {
			check(track.ticks() == 4 * 4 * 480, "every track ends with the song: " + track.ticks());
		}
		check(Arrays.equals(meta(tracks[0], 0x51), new byte[] { 0x09, 0x27, (byte) 0xC0 }), "100 beats a minute is 600000 microseconds a beat");
		check(Arrays.equals(meta(tracks[0], 0x58), new byte[] { 4, 2, 24, 8 }), "4/4");
		check(Arrays.equals(meta(tracks[0], 0x59), new byte[] { 1, 0 }), "G major: one sharp");
		check(new String(meta(tracks[1], 0x03)).equals("Chords") && new String(meta(tracks[2], 0x03)).equals("Bass")
				&& new String(meta(tracks[3], 0x03)).equals("Melody"), "the parts are named");
		int[][] chords = { { 67, 71, 74 }, { 72, 76, 79 }, { 74, 78, 81 }, { 67, 71, 74 } };
		for (int bar = 0; bar < 4; bar++) {
			check(Arrays.equals(startingAt(tracks[1], 3, bar * 1920), chords[bar]), "bar " + bar + " chord: " + Arrays.toString(startingAt(tracks[1], 3, bar * 1920)));
			check(Arrays.equals(startingAt(tracks[2], 4, bar * 1920), new int[] { song.bassOf(song.degree(bar)) }), "bar " + bar + " bass");
		}
		check(notes(tracks[1], 3).size() == 12 && notes(tracks[2], 4).size() == 4 && notes(tracks[3], 5).isEmpty(), "held: a chord and a bass note a bar, no melody");
		for (int[] note : notes(tracks[1], 3)) {
			check(note[2] == 1920, "a held chord lasts its bar: " + note[2]);
		}
		check(program(tracks[2]) == 32 && program(tracks[3]) == 73, "acoustic bass and flute");

		// A melody note is written where it plays, for as long as it plays.
		song.addNote(10, 79, 3);
		List<int[]> melody = notes(read(song).getTracks()[3], 5);
		check(melody.size() == 1 && melody.get(0)[0] == 10 * 240 && melody.get(0)[1] == 79 && melody.get(0)[2] == 3 * 240, "the melody note: " + Arrays.toString(melody.get(0)));
		// One that rings past the end of the song is cut there.
		song.addNote(31, 81, 4);
		melody = notes(read(song).getTracks()[3], 5);
		check(melody.size() == 2 && melody.get(1)[0] == 31 * 240 && melody.get(1)[2] == 240, "the last note ends with the song");

		// Every style, voicing, preset and key: every note that starts also ends, inside the song, and the key is right.
		for (Preset preset : Preset.values()) {
			for (Style style : Style.values()) {
				for (Voicing voicing : Voicing.values()) {
					for (int position = 0; position < 12; position++) {
						Progression other = new Progression();
						other.apply(preset);
						other.setKey(position, preset.minor());
						other.setStyle(style);
						other.setVoicing(voicing);
						other.setTempo(60 + 10 * position);
						Sequence sequence = read(other);
						String what = preset + " " + style + " " + voicing + " at " + position;
						long length = other.size() * 1920L;
						check(sequence.getTickLength() == length, what + " length");
						check(Arrays.equals(meta(sequence.getTracks()[0], 0x59), new byte[] { (byte) (position <= 6 ? position : position - 12), (byte) (preset.minor() ? 1 : 0) }), what + " key");
						int beat = 60000000 / other.tempo();
						check(Arrays.equals(meta(sequence.getTracks()[0], 0x51), new byte[] { (byte) (beat >> 16), (byte) (beat >> 8), (byte) beat }), what + " tempo");
						int chordNotes = notes(sequence.getTracks()[1], 3).size();
						int expected = other.size() * (style == Style.BLOCK ? 3 : style == Style.PULSE ? 12 : 8);
						check(chordNotes == expected, what + " chord notes: " + chordNotes);
					}
				}
			}
		}
		check(MidiFile.bytes(new Progression()).length > 0 && read(empty()).getTickLength() == 0, "a song with no chords is an empty file, not an error");

		// Saving never writes over a file that is there.
		File folder = Files.createTempDirectory("midifilecheck").toFile();
		try {
			File first = MidiFile.save(song, new File(folder, "Downloads"));
			File second = MidiFile.save(song, new File(folder, "Downloads"));
			check(first.getName().equals("my-song.mid") && second.getName().equals("my-song-2.mid"), "file names: " + first.getName() + ", " + second.getName());
			check(Arrays.equals(Files.readAllBytes(first.toPath()), MidiFile.bytes(song)), "the file holds the song");
			first.delete();
			second.delete();
		} finally {
			new File(folder, "Downloads").delete();
			folder.delete();
		}
		System.out.println("MidiFileCheck passed");
	}

	private static Progression empty() {
		Progression song = new Progression();
		song.clear();
		return song;
	}

	private static Sequence read(Progression song) throws Exception {
		return MidiSystem.getSequence(new ByteArrayInputStream(MidiFile.bytes(song)));
	}

	private static byte[] meta(Track track, int type) {
		for (int i = 0; i < track.size(); i++) {
			if (track.get(i).getMessage() instanceof MetaMessage && ((MetaMessage) track.get(i).getMessage()).getType() == type) {
				return ((MetaMessage) track.get(i).getMessage()).getData();
			}
		}
		throw new AssertionError("no meta event " + type);
	}

	private static int program(Track track) {
		for (int i = 0; i < track.size(); i++) {
			if (track.get(i).getMessage() instanceof ShortMessage && ((ShortMessage) track.get(i).getMessage()).getCommand() == ShortMessage.PROGRAM_CHANGE) {
				return ((ShortMessage) track.get(i).getMessage()).getData1();
			}
		}
		return -1;
	}

	/** The track's notes in the order they start, as {start, pitch, length}; fails on a note that never ends or one on another channel. */
	private static List<int[]> notes(Track track, int channel) {
		List<int[]> notes = new ArrayList<>();
		List<int[]> open = new ArrayList<>();
		for (int i = 0; i < track.size(); i++) {
			MidiEvent event = track.get(i);
			if (!(event.getMessage() instanceof ShortMessage)) {
				continue;
			}
			ShortMessage message = (ShortMessage) event.getMessage();
			check(message.getChannel() == channel, "channel " + message.getChannel() + " in the track of " + channel);
			if (message.getCommand() == ShortMessage.NOTE_ON && message.getData2() > 0) {
				check(message.getData2() <= 127, "velocity");
				int[] note = { (int) event.getTick(), message.getData1(), -1 };
				notes.add(note);
				open.add(note);
			} else if (message.getCommand() == ShortMessage.NOTE_OFF || message.getCommand() == ShortMessage.NOTE_ON) {
				int[] started = null;
				for (int[] note : open) {
					if (note[1] == message.getData1()) {
						started = note;
						break;
					}
				}
				check(started != null, "a note ends that never started: " + message.getData1());
				open.remove(started);
				started[2] = (int) event.getTick() - started[0];
				check(started[2] > 0, "a note with no length");
			}
		}
		check(open.isEmpty(), open.size() + " notes never end");
		return notes;
	}

	private static int[] startingAt(Track track, int channel, int tick) {
		return notes(track, channel).stream().filter(note -> note[0] == tick).mapToInt(note -> note[1]).sorted().toArray();
	}

	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}
}
