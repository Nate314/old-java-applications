package circlewindow;

import java.util.Arrays;
import java.util.List;

/** Checks the Show's steps: every shape but the drawing, a spin and a scatter, back to the start, no repeats. */
public final class ShowCheck {
   public static void main(String[] args) {
      for (String start : Shapes.ALL) {
         List<String> steps = Show.steps(start, true, false);
         assert steps.contains(Show.SPIN) && steps.contains(Show.SCATTER) : start + ": a spin and a scatter";
         String shown = start;
         for (String step : steps) {
            assert !step.equals(shown) : start + ": " + step + " follows itself";
            shown = Show.SPIN.equals(step) || Show.SCATTER.equals(step) ? shown : step;
         }
         assert shown.equals(start) : start + ": the show comes back to " + start + ", not " + shown;
         for (String shape : Shapes.ALL) {
            assert Shapes.DRAW.equals(shape) && !Shapes.DRAW.equals(start) ? !steps.contains(shape)
               : steps.contains(shape) || shape.equals(start) : start + ": " + shape;
         }
      }
      assert Show.steps(Shapes.CIRCLE, true, false).equals(Arrays.asList(Shapes.RING, Shapes.HEART, Show.SPIN,
         Shapes.STAR, Shapes.WORD, Shapes.CLOCK, Show.SCATTER, Shapes.CIRCLE)) : Show.steps(Shapes.CIRCLE, true, false);
      List<String> still = Show.steps(Shapes.HEART, false, true);
      assert !still.contains(Show.SPIN) && !still.contains(Show.SCATTER) : "reduced motion: no spin or scatter";
      assert !still.contains(Shapes.WORD) : "no word to spell: no Word step";
      List<String> empty = Show.steps(Shapes.WORD, false, false);
      assert empty.get(empty.size() - 1).equals(Shapes.WORD) && empty.indexOf(Shapes.WORD) == empty.size() - 1
         : "an empty word chosen: the show still ends on it, and only there " + empty;
      assert Show.hold(Show.SPIN) == Show.SPIN_MILLIS && Show.hold(Shapes.CLOCK) > 2000 : "a spin is held one turn";
      System.out.println("ShowCheck passed");
   }
}
