package stockchecker;

import javax.sound.midi.MidiChannel;
import javax.sound.midi.MidiSystem;
import javax.sound.midi.Synthesizer;
import javax.swing.Timer;

/** The opening and closing bell: a few strikes of a tubular bell on the MIDI synthesizer. Silent without one. */
final class Bell {
   private static final int TUBULAR_BELLS = 14;
   private static final int NOTE = 76;
   private final Timer strike = new Timer(380, event -> this.strike());
   private MidiChannel channel;
   private boolean noSynth;
   private int left;

   void ring(int strikes) {
      this.left = strikes;
      this.strike();
      this.strike.start();
   }

   private void strike() {
      MidiChannel bell = this.channel();
      if (bell != null) {
         bell.noteOff(NOTE);
      }
      if (this.left <= 0) {
         this.strike.stop();
         return;
      }
      this.left--;
      if (bell != null) {
         bell.noteOn(NOTE, 100);
      }
   }

   private MidiChannel channel() {
      if (this.channel == null && !this.noSynth) {
         this.channel = channel(0, TUBULAR_BELLS);
         this.noSynth = this.channel == null;
      }
      return this.channel;
   }

   private static Synthesizer synthesizer;
   /** Set by the self-checks: no synthesizer is opened, so nothing can sound. */
   static boolean silent;

   /** Channel {@code index} of the one synthesizer the desk opens, set to {@code program}; null without one. */
   static MidiChannel channel(int index, int program) {
      if (silent) {
         return null;
      }
      try {
         if (synthesizer == null) {
            synthesizer = MidiSystem.getSynthesizer();
            synthesizer.open();
         }
         MidiChannel channel = synthesizer.getChannels()[index];
         channel.programChange(program);
         return channel;
      } catch (Exception e) {
         return null;
      }
   }
}
