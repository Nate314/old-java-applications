package circlewindow;

import java.util.ArrayList;
import java.util.List;

/**
 * The Show: the windows play through what they can do on their own, from the shape on screen through the other
 * shapes, a spin and a scatter, and back to the shape they started as.
 */
final class Show {
   /** Steps that are not shapes. */
   static final String SPIN = "spin";
   static final String SCATTER = "scatter";
   /** How long each step is left on screen once its windows have settled, in milliseconds (a spin is one turn). */
   static final int HOLD_MILLIS = 1100;
   static final int SPIN_MILLIS = 2400;
   /** Long enough to see the Clock tick, which it does while it is held. */
   static final int CLOCK_MILLIS = 2600;

   private Show() {
   }

   /** How long after it starts a step is held at least. */
   static int hold(String step) {
      return SPIN.equals(step) ? SPIN_MILLIS : Shapes.CLOCK.equals(step) ? CLOCK_MILLIS : HOLD_MILLIS;
   }

   /**
    * The steps from the shape on screen (start): shapes to turn into, SPIN and SCATTER, ending on start. A word
    * is left out when there is none to spell, the spin and scatter with reduced motion on, and a shape is never
    * followed by itself.
    */
   static List<String> steps(String start, boolean hasWord, boolean reducedMotion) {
      String[] all = {Shapes.CIRCLE, Shapes.RING, Shapes.HEART, SPIN, Shapes.STAR, Shapes.WORD, Shapes.CLOCK, SCATTER};
      List<String> steps = new ArrayList<>();
      String shown = start;
      for (String step : all) {
         if (step.equals(shown) || Shapes.WORD.equals(step) && !hasWord
               || reducedMotion && (SPIN.equals(step) || SCATTER.equals(step))) {
            continue;
         }
         steps.add(step);
         if (!SPIN.equals(step) && !SCATTER.equals(step)) {
            shown = step;
         }
      }
      if (!start.equals(shown)) {
         steps.add(start);   // even an empty word: the show ends on the visitor's own shape
      }
      return steps;
   }
}
