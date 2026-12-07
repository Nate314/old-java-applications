package groupcreator;

import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Self-check for team points: the scores, the lead, the class file, and the + and - on the cards. */
public class PointsCheck {
   private static final List<String> NAMES = GroupMaker.parseNames("Alice,Bob,Carol,Dave,Erin,Frank");
   private static int saves;

   public static void main(String[] args) throws Exception {
      TeamPoints points = new TeamPoints();
      check(points.isEmpty() && points.standing(3) == null && points.leaders(3).isEmpty(), "no points yet");
      check(!points.remove(0) && points.takeBack() == -1, "nothing to take");
      points.add(1);
      points.add(1);
      points.add(0);
      check(points.of(1) == 2 && points.of(0) == 1 && points.of(2) == 0 && points.of(7) == 0, "scores " + points.text());
      check(points.standing(3).equals("Group 2 leads with 2 points, then Group 1 with 1."), points.standing(3));
      check(points.takeBack() == 0 && points.of(0) == 0, "Backspace takes back the newest point");
      check(points.standing(3).equals("Group 2 leads with 2 points."), "no runner-up without points: " + points.standing(3));
      check(points.remove(1) && points.of(1) == 1, "a point less");
      // The take-back list skips a group the - already emptied.
      check(points.remove(1) && points.takeBack() == -1 && points.isEmpty(), "nothing left to take back");
      points.add(0);
      points.add(2);
      check(points.leaders(3).equals(Arrays.asList(0, 2)), "a tie leads together");
      check(points.standing(3).equals("Groups 1 and 3 share the lead with 1 point."), points.standing(3));
      points.add(1);
      check(points.standing(3).equals("All groups are level on 1 point."), points.standing(3));
      check(points.standing(1).equals("Group 1 leads with 1 point."), points.standing(1));

      // The results' order, places and line: tied groups share a place, and the next place is skipped.
      TeamPoints quiz = new TeamPoints();
      check(quiz.winners(3) == null, "no winners before a point");
      for (int group : new int[] {2, 2, 0, 0, 3, 3, 3}) {
         quiz.add(group);
      }
      check(quiz.ranking(5).equals(Arrays.asList(3, 0, 2, 1, 4)), "most points first, a tie in group order: " + quiz.ranking(5));
      check(quiz.place(3, 5) == 1 && quiz.place(0, 5) == 2 && quiz.place(2, 5) == 2 && quiz.place(1, 5) == 4, "tied groups share 2nd");
      check(quiz.winners(5).equals("Group 4 wins with 3 points!"), quiz.winners(5));
      quiz.add(0);
      check(quiz.winners(5).equals("Groups 1 and 4 share first place with 3 points!"), quiz.winners(5));
      check(quiz.winners(1).equals("Group 1 wins with 3 points!"), "one group alone wins: " + quiz.winners(1));
      quiz.add(1);
      quiz.add(1);
      quiz.add(1);
      check(quiz.winners(2).equals("A draw: every group finishes on 3 points!"), quiz.winners(2));
      check(TeamPoints.ordinal(1).equals("1st") && TeamPoints.ordinal(2).equals("2nd") && TeamPoints.ordinal(3).equals("3rd")
         && TeamPoints.ordinal(4).equals("4th") && TeamPoints.ordinal(11).equals("11th") && TeamPoints.ordinal(12).equals("12th")
         && TeamPoints.ordinal(13).equals("13th") && TeamPoints.ordinal(21).equals("21st") && TeamPoints.ordinal(112).equals("112th"), "ordinals");

      // The class file keeps the newest round's points, and skips bad ones.
      File file = File.createTempFile("groupcreator", ".txt");
      file.deleteOnExit();
      Roster roster = Roster.load(file);
      check(!roster.text().contains("points="), "no line without points");
      roster.history.add(groups());
      roster.points.add(2);
      roster.points.add(2);
      roster.save();
      check(Roster.load(file).points.text().equals("0,0,2"), "points=0,0,2 round trips: " + Roster.load(file).points.text());
      Files.write(file.toPath(), "points=3,x\nround=a,b|c,d\n".getBytes(StandardCharsets.UTF_8));
      check(Roster.load(file).points.isEmpty(), "a bad line gives no points");
      Files.write(file.toPath(), "points=4,-2,5000\nround=a,b|c,d\n".getBytes(StandardCharsets.UTF_8));
      check(Roster.load(file).points.text().equals("4,0," + TeamPoints.MAX), "kept within 0 and the most");
      Files.write(file.toPath(), "points=4\n".getBytes(StandardCharsets.UTF_8));
      check(Roster.load(file).points.isEmpty(), "no round, no points");

      // On the board: + gives a point, 3 gives Group 3 one, Backspace takes the last back, - takes one away.
      PartnerHistory history = new PartnerHistory();
      history.add(groups());
      GroupBoard board = new GroupBoard(history, new PickBag(), new ClassRules(), new Stub());
      board.setSize(760, 440);
      board.showRound(NAMES, false);
      paint(board);
      check(board.pointButton(0, false).isEmpty() && !board.pointButton(0, true).isEmpty(), "a + only at first");
      check(!board.resultsOffered(), "no results before a point");
      typed(board, 'q');
      check(!board.showingResults(), "Q does nothing before a point");
      click(board, board.pointButton(1, true));
      check(board.points.of(1) == 1 && saves == 1, "a click on + gives Group 2 a point and saves");
      typed(board, '3');
      typed(board, '3');
      typed(board, '9');
      check(board.points.text().equals("0,1,2"), "3 twice for Group 3, 9 for no group: " + board.points.text());
      paint(board);
      check(!board.pointButton(2, false).isEmpty(), "a - once a group has points");
      pressed(board, KeyEvent.VK_BACK_SPACE, KeyEvent.CHAR_UNDEFINED);
      check(board.points.of(2) == 1, "Backspace takes Group 3's last point back");
      click(board, board.pointButton(2, false));
      check(board.points.text().equals("0,1,0"), "- takes one away: " + board.points.text());
      // Results: Q (or the header's button) shows the podium, where the cards' buttons and digits do nothing.
      check(board.resultsOffered(), "results once a group has a point");
      typed(board, 'q');
      check(board.showingResults() && !board.resultsOffered(), "Q shows the results");
      paint(board);
      check(board.pointButton(1, true).isEmpty(), "no + on the podium");
      typed(board, '2');
      check(board.points.text().equals("0,1,0"), "2 gives no point on the podium");
      for (int[] size : new int[][] {{376, 640}, {800, 390}, {340, 560}}) {
         board.setSize(size[0], size[1]);
         paint(board);   // the podium fits a phone either way up without failing
      }
      board.setSize(760, 440);
      pressed(board, KeyEvent.VK_ESCAPE, (char) 27);
      check(!board.showingResults(), "Esc goes back to the groups");
      typed(board, 'q');
      typed(board, 'q');
      check(!board.showingResults(), "Q again goes back too");
      typed(board, 'q');
      board.showRound(NAMES, false);
      check(!board.showingResults(), "a new round leaves the results");
      // A narrow phone's cards still get their buttons, inside the card.
      board.setSize(376, 640);
      paint(board);
      for (int c = 0; c < 3; c++) {
         Rectangle plus = board.pointButton(c, true);
         Rectangle card = board.chipBounds(c, 0);
         check(plus.x > card.x && plus.x + plus.width <= card.x + card.width + 8, "Group " + (c + 1) + "'s + lies on its card");
      }
      // An earlier round is only looked at: no buttons, and the digits do nothing.
      board.setSize(760, 440);
      history.add(groups());
      board.showRound(NAMES, false);
      paint(board);
      pressed(board, KeyEvent.VK_LEFT, KeyEvent.CHAR_UNDEFINED);
      paint(board);
      check(board.pointButton(0, true).isEmpty(), "no + on an earlier round");
      typed(board, '1');
      check(board.points.of(0) == 0, "1 gives no point in an earlier round");
      System.out.println("PointsCheck: all checks passed");
   }

   private static List<List<String>> groups() {
      return Arrays.asList(new ArrayList<>(NAMES.subList(0, 2)), new ArrayList<>(NAMES.subList(2, 4)), new ArrayList<>(NAMES.subList(4, 6)));
   }

   private static void paint(GroupBoard board) {
      BufferedImage image = new BufferedImage(board.getWidth(), board.getHeight(), BufferedImage.TYPE_INT_RGB);
      board.paint(image.createGraphics());
   }

   private static void click(GroupBoard board, Rectangle button) {
      check(!button.isEmpty(), "the button was drawn");
      MouseEvent event = new MouseEvent(board, MouseEvent.MOUSE_PRESSED, 0, 0, button.x + button.width / 2, button.y + button.height / 2, 1, false);
      for (java.awt.event.MouseListener listener : board.getMouseListeners()) {
         listener.mousePressed(event);
         listener.mouseReleased(event);
      }
      paint(board);
   }

   private static void typed(GroupBoard board, char c) {
      pressed(board, KeyEvent.VK_UNDEFINED, c);
   }

   private static void pressed(GroupBoard board, int code, char c) {
      for (java.awt.event.KeyListener listener : board.getKeyListeners()) {
         listener.keyPressed(new KeyEvent(board, KeyEvent.KEY_PRESSED, 0, 0, code, c));
      }
   }

   private static void check(boolean condition, String message) {
      if (!condition) {
         throw new AssertionError(message);
      }
   }

   /** Counts saves; the rest does nothing. */
   private static final class Stub implements GroupBoard.Actions {
      public void picksChanged() {
         saves++;
      }

      public void edited(List<List<String>> groups) {
      }

      public void present(boolean on) {
      }

      public void newRound() {
      }

      public void reshuffle() {
      }

      public void clearHistory() {
      }

      public void reuse(int from) {
      }

      public List<String> classNames() {
         return NAMES;
      }

      public void rulesChanged() {
      }

      public void rolesShown(boolean shown) {
      }

      public void workChanged() {
      }

      public int[] sizes() {
         return new int[] {2, 2};
      }

      public void setSizes(int min, int max) {
      }
   }
}
