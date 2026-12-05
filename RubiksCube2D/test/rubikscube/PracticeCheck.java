package rubikscube;

import java.awt.Dimension;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.util.List;
import java.util.Random;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;

/**
 * Self-check for practicing one step of Teach me: for every stage, practice cubes are real cubes whose next step is
 * that stage's; in the window, 1 to 7 with Teach me up (and a click on a numbered tab of its card, on the desktop and
 * a 412 px phone) set one up, following the coach makes the step and the card says it is done, and Hint then carries
 * on with the next step. Needs a display (it makes windows without showing them) and a scratch user.home, whose
 * level records it puts back as they were. Run with java -ea.
 */
public class PracticeCheck {
   private static CubeFrame frame;

   public static void main(String[] args) throws Exception {
      java.nio.file.Path saved = new java.io.File(System.getProperty("user.home"), ".rubikscube-levels.txt").toPath();
      byte[] before = java.nio.file.Files.exists(saved) ? java.nio.file.Files.readAllBytes(saved) : null;
      Random random = new Random(11);
      for (int stage = 0; stage < Coach.STAGES.length; stage++) {
         for (int i = 0; i < 40; i++) {
            String[] colors = Coach.practice(stage, random);
            check(RealCube.problem(colors) == null, "stage " + stage + " cube " + i + " is a real cube");
            List<Coach.Step> steps = Coach.plan(colors);
            check(!steps.isEmpty() && steps.get(0).stage == stage, "stage " + stage + " cube " + i + " starts at that step");
         }
      }

      SwingUtilities.invokeAndWait(() -> frame = new CubeFrame(new Dimension(1920, 1080)));
      SwingUtilities.invokeAndWait(() -> frame.pickPattern(4));
      check((int) get(frame, "practiceStage") < 0, "without Teach me, 5 is still a pattern's key");
      SwingUtilities.invokeAndWait(() -> {
         if ((boolean) get(frame, "patterning")) {
            frame.togglePatterns();
         }
         frame.toggleCoach();
      });
      for (int stage = 0; stage < Coach.STAGES.length; stage++) {
         int s = stage;
         SwingUtilities.invokeAndWait(() -> frame.pickPattern(s));
         check((int) get(frame, "practiceStage") == stage, "key " + (stage + 1) + " practices step " + (stage + 1));
         check(label("levelLabel").equals("Practice") && label("goalLabel").startsWith("Step " + (stage + 1) + ": "),
               "the level panel says Practice, step " + (stage + 1) + ": " + label("goalLabel"));
         check(title().startsWith("Step " + (stage + 1) + ":"), "the card shows step " + (stage + 1) + ": " + title());
         followCoach();
         check(title().equals("Step " + (stage + 1) + " done!"), "the card says step " + (stage + 1) + " is done: " + title());
         if (stage < Coach.STAGES.length - 1) {
            SwingUtilities.invokeAndWait(() -> frame.levelKey('h'));
            // Usually the next step, but a step the cube happens to have made already is skipped.
            int next = Integer.parseInt(title().replaceAll("^Step (\\d):.*", "$1"));
            check(next > stage + 1, "Hint goes on to a later step: " + title());
         } else {
            check(((Cube) get(frame, "cube")).isSolved(), "the last step leaves the cube solved");
         }
      }
      clickTab(2);
      check((int) get(frame, "practiceStage") == 2 && title().startsWith("Step 3:"), "a click on tab 3 practices step 3");
      frame.dispose();

      SwingUtilities.invokeAndWait(() -> frame = new CubeFrame(new Dimension(412, 800)));
      SwingUtilities.invokeAndWait(() -> frame.toggleCoach());
      clickTab(6);
      check((int) get(frame, "practiceStage") == 6 && title().startsWith("Step 7:"), "412 px: a tap on tab 7 practices step 7");
      frame.dispose();
      if (before != null) {
         java.nio.file.Files.write(saved, before);
      } else {
         java.nio.file.Files.deleteIfExists(saved);
      }
      System.out.println("PracticeCheck passed.");
      System.exit(0);
   }

   /** Makes the turn the coach rings, the way a player would, until the step is done. */
   private static void followCoach() throws Exception {
      for (int i = 0; i < 200 && !(boolean) get(frame, "practiceDone"); i++) {
         SwingUtilities.invokeAndWait(() -> {
            String[] move = (String[]) get(frame, "hinted");
            check(move != null, "the coach rings a turn");
            frame.select(move[0], Integer.parseInt(move[2]));
            frame.applyUserMove(move[1]);
         });
      }
      check((boolean) get(frame, "practiceDone"), "following the coach makes the step");
   }

   /** Paints the card (its tabs are laid out as it paints) and presses the middle of tab i. */
   private static void clickTab(int i) throws Exception {
      CoachPanel card = (CoachPanel) get(frame, "coachPanel");
      SwingUtilities.invokeAndWait(() -> {
         card.paint(new BufferedImage(card.getWidth(), card.getHeight(), BufferedImage.TYPE_INT_RGB).getGraphics());
         int inner = card.getWidth() - 18;
         int segment = (inner - 18) / 7;
         int x = 9 + i * (segment + 3) + segment / 2;
         card.dispatchEvent(new MouseEvent(card, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(), 0, x, 30, 1, false));
      });
   }

   private static String title() {
      return (String) get(get(frame, "coachPanel"), "title");
   }

   private static String label(String name) {
      return ((JLabel) get(frame, name)).getText();
   }

   private static Object get(Object target, String name) {
      try {
         Field field = target.getClass().getDeclaredField(name);
         field.setAccessible(true);
         return field.get(target);
      } catch (ReflectiveOperationException e) {
         throw new AssertionError(e);
      }
   }

   private static void check(boolean ok, String what) {
      if (!ok) {
         throw new AssertionError("FAILED: " + what);
      }
   }
}
