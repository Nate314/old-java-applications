package dinosaurgameplayer;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * How well each jump and duck was timed: once the obstacle it was for has passed, a word rises over the dinosaur,
 * PERFECT, GOOD, EARLY or LATE, against the beat to act on (Ears, the same moment the first runs' mark lights), with
 * the streak of PERFECT and GOOD in a row. Only drawn: nothing in the game or the bot depends on it.
 */
final class Timing {
   static final String PERFECT = "PERFECT";
   static final String GOOD = "GOOD";
   static final String EARLY = "EARLY";
   static final String LATE = "LATE";
   /** A word rises for this many steps, then is gone. */
   static final int LIFE = 45;
   /** A streak shows beside the word from this many in a row. */
   static final int SHOW_STREAK = 3;
   /**
    * A word starts here, just right of the dinosaur (so a jump never runs into it) and above the highest bird, and
    * rises clear of the top left's lines (ghost, by ear).
    */
   private static final int TOP = 76;
   private static final Font WORD = new Font(Font.SANS_SERIF, Font.BOLD, 13);

   static final class Word {
      final String text;
      final String grade;
      final int x;
      final int y;
      int age;

      Word(String grade, int streak, int x, int y) {
         this.grade = grade;
         this.text = streak >= SHOW_STREAK ? grade + "  x" + streak : grade;
         this.x = x;
         this.y = y;
      }
   }

   /** Obstacles a jump or duck was made for, and how many steps before its beat it came (less than 0: after). */
   private final Map<Runner.Obstacle, Double> pressed = new IdentityHashMap<>();
   private final List<Word> words = new ArrayList<>();
   private boolean wasJumping;
   private boolean wasDucking;
   private int streak;

   void clear() {
      this.pressed.clear();
      this.words.clear();
      this.wasJumping = false;
      this.wasDucking = false;
      this.streak = 0;
   }

   /**
    * The word for a press early steps before the beat to act on. A jump clears from about 5 steps before the beat to
    * 5 after (the self-check measures it), so EARLY and LATE are jumps that only just cleared. Ducking early does no
    * harm, so a duck is never EARLY.
    */
   static String grade(int need, double early) {
      if (Math.abs(early) <= 2) {
         return PERFECT;
      }
      if (early < -4) {
         return LATE;
      }
      return early <= 4 || need == Ears.DUCK ? GOOD : EARLY;
   }

   /** After a running step: notes a jump or duck just begun, and grades each obstacle one was made for once it has passed. */
   void step(Runner r) {
      boolean jumping = r.isJumping();
      boolean ducking = r.isDucking();
      if (jumping && !this.wasJumping) {
         this.note(r, Ears.JUMP, 20);
      }
      if (ducking && !this.wasDucking) {
         this.note(r, Ears.DUCK, 40);
      }
      this.wasJumping = jumping;
      this.wasDucking = ducking;
      for (Iterator<Map.Entry<Runner.Obstacle, Double>> it = this.pressed.entrySet().iterator(); it.hasNext();) {
         Map.Entry<Runner.Obstacle, Double> e = it.next();
         Runner.Obstacle o = e.getKey();
         if (o.x + o.w < r.dinoX() + 4 && r.state() == Runner.State.RUNNING) {
            String grade = grade(Ears.need(o), e.getValue());
            this.streak = grade == PERFECT || grade == GOOD ? this.streak + 1 : 0;
            this.words.add(new Word(grade, this.streak, r.dinoX() + Runner.DINO_W + 6, TOP));
            it.remove();
         }
      }
      this.words.removeIf(w -> ++w.age > LIFE);
   }

   /** A jump or duck began a step ago: it is for the next obstacle that needs it, if that one's beat is within window steps. */
   private void note(Runner r, int need, int window) {
      for (Runner.Obstacle o : r.obstacles()) {
         if (Ears.need(o) != need || this.pressed.containsKey(o) || o.x + o.w < r.dinoX() + 4) {
            continue;
         }
         double early = Ears.stepsToAct(r, o) + 1;
         if (early <= window && early >= -15) {
            this.pressed.put(o, early);
         }
         return;
      }
   }

   int streak() {
      return this.streak;
   }

   List<Word> words() {
      return this.words;
   }

   /** The words, rising as they age: PERFECT in good, GOOD in ink, EARLY and LATE muted. */
   void paint(Graphics2D g, Color good, Color ink, Color muted) {
      g.setFont(WORD);
      for (Word w : this.words) {
         g.setColor(w.grade == PERFECT ? good : w.grade == GOOD ? ink : muted);
         g.drawString(w.text, w.x, w.y - w.age / 2);
      }
   }
}
