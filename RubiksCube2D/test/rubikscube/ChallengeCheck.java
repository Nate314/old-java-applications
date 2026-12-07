package rubikscube;

import java.awt.Component;
import java.awt.Dimension;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.function.BooleanSupplier;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

/**
 * Self-check for Send and a friend's dare (?cube=): every one of the 216 moves goes into the link and comes back;
 * damaged links are turned away; a solved level's Send copies a link (and draws its button only where there is a
 * page); the link opened in another window plays the very same mix, says Beat n, and a solve under their count beats
 * them without touching the saved levels; Retry mixes the same cube again. Needs a display (it makes windows without
 * showing them) and a scratch user.home, whose level records it puts back as they were. Run with java -ea.
 */
public class ChallengeCheck {
   private static CubeFrame frame;
   private static final String PAGE = "https://example.test/RubiksCube2D/index.html";

   public static void main(String[] args) throws Exception {
      // The level records as they were, put back at the end so the other checks sharing this home see no change.
      java.nio.file.Path saved = new java.io.File(System.getProperty("user.home"), ".rubikscube-levels.txt").toPath();
      byte[] before = java.nio.file.Files.exists(saved) ? java.nio.file.Files.readAllBytes(saved) : null;
      // Every move, and random mixes, round trip through the link.
      List<String[]> every = new ArrayList<>();
      for (String face : CubeGeometry.FACE_COLORS) {
         for (String key : CubeGeometry.KEYS) {
            for (int cubie = 1; cubie <= 9; cubie++) {
               every.add(new String[]{face, key, String.valueOf(cubie)});
            }
         }
      }
      Challenge all = Challenge.from(PAGE + "?embed&cube=" + new Challenge(20, 37, every).code() + "#x");
      check(all != null && all.level == 20 && all.moves == 37 && same(all.mix, every), "all 216 moves come back from the link");
      Random random = new Random(7);
      for (int i = 0; i < 200; i++) {
         List<String[]> mix = new ArrayList<>();
         for (int m = 0; m <= i % 25; m++) {
            mix.add(Scrambler.randomMove(random));
         }
         Challenge back = Challenge.from(new Challenge(1 + i % 20, 1 + i, mix).message(PAGE + "?embed&full"));
         check(back != null && back.level == 1 + i % 20 && back.moves == 1 + i && same(back.mix, mix), "mix " + i + " comes back");
      }
      check(new Challenge(3, 4, every.subList(0, 1)).message(PAGE + "?embed&full").contains(PAGE + "?cube=3.4.00"),
            "the link leaves the page's own query off");
      for (String bad : new String[]{"", "?cube=", "?cube=3.4", "?cube=0.4.00", "?cube=21.4.00", "?cube=3.0.00", "?cube=3.4.0",
            "?cube=3.4.60", "?cube=3.4.-1", "?cube=3.4.0!", "?cube=x.4.00", "?cube=3.4.00.00", "?cubes=3.4.00"}) {
         check(Challenge.from(PAGE + bad) == null, "a damaged link is turned away: " + bad);
      }
      check(Challenge.from(null) == null, "no page, no dare");

      // The desktop: no page, so a solved level has Replay but no Send.
      SwingUtilities.invokeAndWait(() -> frame = new CubeFrame(new Dimension(1920, 1080)));
      CubeView3D view = viewOf();
      SwingUtilities.invokeAndWait(() -> frame.open(null));
      SwingUtilities.invokeAndWait(() -> frame.startLevel(3));
      waitFor(() -> "Your turn".equals(view.stripLabel()), "level 3's mix ends");
      solve();
      paint(view);
      check(view.replayButton() != null && view.sendButton() == null, "the desktop has Replay and no Send");
      frame.dispose();

      // The browser: solve level 3, press Send on the strip.
      SwingUtilities.invokeAndWait(() -> frame = new CubeFrame(new Dimension(1920, 1080)));
      CubeView3D sender = viewOf();
      String[] copied = {null};
      frame.copy = text -> copied[0] = text;
      SwingUtilities.invokeAndWait(() -> frame.open(PAGE + "?embed&full"));
      SwingUtilities.invokeAndWait(() -> frame.startLevel(3));
      waitFor(() -> "Your turn".equals(sender.stripLabel()), "the sender's level 3 mix ends");
      SwingUtilities.invokeAndWait(() -> frame.levelKey('f'));
      check(copied[0] == null, "Send does nothing before the level is solved");
      String[] mixed = (String[]) get(frame, "mixed");
      int par = (int) get(frame, "par");
      // Two moves over par: a turn and its turn back first.
      SwingUtilities.invokeAndWait(() -> {
         frame.select("red", 5);
         frame.applyUserMove("w");
         frame.applyUserMove("s");
      });
      solve();
      int theirs = ((List<?>) get(frame, "userMoves")).size();
      check(theirs == par + 2, "the sender took par + 2: " + theirs);
      paint(sender);
      int[] send = sender.sendButton();
      int[] replay = sender.replayButton();
      check(send != null && within(send, sender.stripBox()) && replay != null && replay[0] + replay[2] <= send[0],
            "Send sits on the strip after Replay");
      check(sender.stripBox()[0] >= 0 && sender.stripBox()[0] + sender.stripBox()[2] <= sender.getWidth(), "the strip is inside the view");
      check(text().contains("Send"), "the solved message offers Send: " + text());
      SwingUtilities.invokeAndWait(() -> click(sender, send[0] + send[2] / 2, send[1] + send[3] / 2));
      check(copied[0] != null && copied[0].contains(PAGE + "?cube=3." + theirs + ".") && copied[0].contains(" " + theirs + " moves"),
            "Send copies a dare with the link: " + copied[0]);
      check(text().contains("copied"), "Send says the link is copied: " + text());
      int records = (int) LevelRecords.class.getMethod("totalStars").invoke(get(frame, "records"));
      String link = copied[0].substring(copied[0].indexOf("https://"));
      frame.dispose();

      // The friend opens the link: the very same cube, their count to beat.
      SwingUtilities.invokeAndWait(() -> frame = new CubeFrame(new Dimension(412, 800)));
      CubeView3D friend = viewOf();
      SwingUtilities.invokeAndWait(() -> frame.open(link));
      waitFor(() -> ("Beat " + theirs).equals(friend.stripLabel()), "the friend's strip says Beat " + theirs);
      check(Arrays.equals((String[]) get(frame, "mixed"), mixed), "the friend gets the very same mix");
      check((int) get(frame, "par") == par && (int) get(frame, "level") == 3, "same level and par");
      check(((JLabel) get(frame, "levelLabel")).getText().startsWith("Friend's"), "the level panel says it is a friend's");
      solve();
      check(text().contains("beat your friend") && text().contains(par + " moves to their " + theirs), "a shorter solve beats them: " + text());
      check((int) LevelRecords.class.getMethod("totalStars").invoke(get(frame, "records")) == records, "a friend's cube saves no stars");
      paint(friend);
      check(friend.sendButton() != null && within(friend.sendButton(), friend.stripBox())
            && friend.stripBox()[0] + friend.stripBox()[2] <= friend.getWidth(), "412 px: Send fits on the strip");
      String[] back = {null};
      frame.copy = text -> back[0] = text;
      SwingUtilities.invokeAndWait(() -> frame.send());
      check(back[0] != null && back[0].contains("?cube=3." + par + "." + link.substring(link.lastIndexOf('.') + 1)), "the dare goes back with the same mix");

      // Retry: the same cube again; a level of one's own forgets the friend.
      SwingUtilities.invokeAndWait(() -> frame.levelKey('r'));
      waitFor(() -> ("Beat " + theirs).equals(friend.stripLabel()), "Retry mixes the friend's cube again");
      check(Arrays.equals((String[]) get(frame, "mixed"), mixed), "the same mix again");
      SwingUtilities.invokeAndWait(() -> frame.startLevel(1));
      waitFor(() -> "Your turn".equals(friend.stripLabel()), "a level of one's own says Your turn");
      check(get(frame, "friend") == null, "and forgets the friend");
      frame.dispose();
      if (before != null) {
         java.nio.file.Files.write(saved, before);
      } else {
         java.nio.file.Files.deleteIfExists(saved);
      }
      System.out.println("ChallengeCheck passed.");
      System.exit(0);
   }

   private static boolean same(List<String[]> a, List<String[]> b) {
      if (a.size() != b.size()) {
         return false;
      }
      for (int i = 0; i < a.size(); i++) {
         if (!Arrays.equals(a.get(i), b.get(i))) {
            return false;
         }
      }
      return true;
   }

   private static String text() {
      return ((JLabel) get(frame, "messageLabel")).getText();
   }

   /** Makes the hinted moves back to solved, the way a player would. */
   private static void solve() throws Exception {
      for (int i = 0; i < 60; i++) {
         boolean[] more = {false};
         SwingUtilities.invokeAndWait(() -> {
            String[] move = ((MoveHistory) get(frame, "history")).hint();
            if (move != null) {
               frame.select(move[0], Integer.parseInt(move[2]));
               frame.applyUserMove(move[1]);
               more[0] = true;
            }
         });
         if (!more[0]) {
            return;
         }
      }
   }

   private static CubeView3D viewOf() {
      for (Component c : ((JPanel) frame.getContentPane().getComponent(0)).getComponents()) {
         if (c instanceof CubeView3D) {
            return (CubeView3D) c;
         }
      }
      throw new AssertionError("no cube");
   }

   private static void paint(CubeView3D view) throws Exception {
      SwingUtilities.invokeAndWait(() -> {
         BufferedImage image = new BufferedImage(view.getWidth(), view.getHeight(), BufferedImage.TYPE_INT_RGB);
         view.paint(image.getGraphics());
      });
   }

   private static void click(CubeView3D view, int x, int y) {
      invoke(view, "pressed", x, y, System.currentTimeMillis());
      invoke(view, "released", System.currentTimeMillis());
   }

   private static void invoke(Object target, String name, Object... args) {
      try {
         for (java.lang.reflect.Method m : target.getClass().getDeclaredMethods()) {
            if (m.getName().equals(name) && m.getParameterCount() == args.length) {
               m.setAccessible(true);
               m.invoke(target, args);
               return;
            }
         }
      } catch (ReflectiveOperationException e) {
         throw new AssertionError(e);
      }
      throw new AssertionError("no method " + name);
   }

   private static boolean within(int[] inner, int[] outer) {
      return inner[0] >= outer[0] && inner[1] >= outer[1] && inner[0] + inner[2] <= outer[0] + outer[2]
            && inner[1] + inner[3] <= outer[1] + outer[3];
   }

   private static void waitFor(BooleanSupplier test, String what) throws Exception {
      long end = System.currentTimeMillis() + 20000;
      while (System.currentTimeMillis() < end) {
         boolean[] ok = {false};
         SwingUtilities.invokeAndWait(() -> ok[0] = test.getAsBoolean());
         if (ok[0]) {
            return;
         }
         Thread.sleep(30);
      }
      check(false, what);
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
