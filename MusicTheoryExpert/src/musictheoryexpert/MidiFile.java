package musictheoryexpert;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * The Songwriter's song as a Standard MIDI File, so it can leave the app for any music program: the progression once
 * through, as {@link ProgressionPlayer} sounds it (the same notes, style and voicing), a track each for the chords,
 * the bass and the melody after a first track with the tempo, 4/4 and the key signature.
 */
final class MidiFile {
	/** Ticks per quarter note. */
	static final int TICKS = 480;
	private static final int EIGHTH = TICKS / 2;
	/** The player's channels in track order, with the names the tracks get. */
	private static final int[] CHANNELS = { 3, 4, 5 };
	private static final String[] NAMES = { "Chords", "Bass", "Melody" };

	private MidiFile() {
	}

	static byte[] bytes(Progression song) {
		// Each event as {tick, status byte, first data byte, second data byte or -1}.
		List<int[]> events = new ArrayList<>();
		int[] now = { 0 };
		ProgressionPlayer.playOnce(song, new ProgressionPlayer.Voice() {
			@Override
			public void instrument(int channel, int program) {
				events.add(new int[] { 0, 0xC0 | channel, program, -1 });
			}

			@Override
			public void on(int channel, int note, int velocity) {
				events.add(new int[] { now[0], 0x90 | channel, note, Math.min(127, velocity) });
			}

			@Override
			public void off(int channel, int note) {
				events.add(new int[] { now[0], 0x80 | channel, note, 0 });
			}
		}, eighth -> now[0] = eighth * EIGHTH);
		int length = song.size() * Progression.EIGHTHS * EIGHTH;

		ByteArrayOutputStream out = new ByteArrayOutputStream();
		text(out, "MThd");
		number(out, 6, 4);
		number(out, 1, 2); // format 1: tracks that play together
		number(out, 1 + CHANNELS.length, 2);
		number(out, TICKS, 2);

		ByteArrayOutputStream track = new ByteArrayOutputStream();
		name(track, "Songwriter: " + song.keyName());
		meta(track, 0x51, 3);
		number(track, 60000000 / song.tempo(), 3); // microseconds per quarter note
		meta(track, 0x58, 4);
		track.write(4); // 4/4
		track.write(2);
		track.write(24);
		track.write(8);
		meta(track, 0x59, 2);
		int position = Math.floorMod(song.position(), 12);
		track.write(position <= 6 ? position : position - 12); // sharps, or flats as a negative number
		track.write(song.isMinor() ? 1 : 0);
		end(out, track, length);

		for (int i = 0; i < CHANNELS.length; i++) {
			track = new ByteArrayOutputStream();
			name(track, NAMES[i]);
			int last = 0;
			for (int[] event : events) {
				if ((event[1] & 0x0F) == CHANNELS[i]) {
					variable(track, event[0] - last);
					last = event[0];
					track.write(event[1]);
					track.write(event[2]);
					if (event[3] >= 0) {
						track.write(event[3]);
					}
				}
			}
			end(out, track, length - last);
		}
		return out.toByteArray();
	}

	/**
	 * Writes the song into {@code folder} as {@code my-song.mid}, or {@code my-song-2.mid} and so on, so a file already
	 * there is never written over. Returns the file.
	 */
	static File save(Progression song, File folder) throws IOException {
		folder.mkdirs();
		File file = new File(folder, "my-song.mid");
		for (int n = 2; file.exists(); n++) {
			file = new File(folder, "my-song-" + n + ".mid");
		}
		try (OutputStream out = new FileOutputStream(file)) {
			out.write(bytes(song));
		}
		return file;
	}

	/** Ends a track {@code delta} ticks after its last event and adds it to the file as a chunk. */
	private static void end(ByteArrayOutputStream out, ByteArrayOutputStream track, int delta) {
		variable(track, delta);
		track.write(0xFF);
		track.write(0x2F);
		track.write(0);
		text(out, "MTrk");
		number(out, track.size(), 4);
		out.write(track.toByteArray(), 0, track.size());
	}

	private static void name(ByteArrayOutputStream track, String name) {
		meta(track, 0x03, name.length());
		text(track, name);
	}

	/** The start of a meta event at the time of the one before it. */
	private static void meta(ByteArrayOutputStream track, int type, int length) {
		track.write(0);
		track.write(0xFF);
		track.write(type);
		track.write(length);
	}

	private static void text(ByteArrayOutputStream out, String text) {
		for (int i = 0; i < text.length(); i++) {
			out.write(text.charAt(i));
		}
	}

	private static void number(ByteArrayOutputStream out, int value, int bytes) {
		for (int i = bytes - 1; i >= 0; i--) {
			out.write(value >> 8 * i);
		}
	}

	/** A time in MIDI's variable length: seven bits a byte, the high bit set on all but the last. */
	private static void variable(ByteArrayOutputStream out, int value) {
		for (int shift = 21; shift > 0; shift -= 7) {
			if (value >= 1 << shift) {
				out.write(0x80 | value >> shift & 0x7F);
			}
		}
		out.write(value & 0x7F);
	}
}
