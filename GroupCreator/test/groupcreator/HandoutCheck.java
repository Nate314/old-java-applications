package groupcreator;

import java.awt.Rectangle;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Self-check for Share and the round that comes by link: the code and its link, what is refused, the message, the
 * class that is never saved, and the board that only reads such a round. It never touches the clipboard.
 */
public class HandoutCheck {
   public static void main(String[] args) {
      List<List<String>> round = new ArrayList<>();
      round.add(Arrays.asList("Alice", "Bob", "Carol"));
      round.add(Arrays.asList("Mary Jane", "Zoë", "O'Neil-Smith"));
      round.add(Arrays.asList("a_b~c*d", "50%.off"));

      // The code: letters, digits, - and . only, and it reads back as the same round.
      String code = Handout.code(3, round, true);
      check(code.startsWith("3r-Alice-Bob-Carol--Mary.20Jane-Zo.c3.ab-"), "the code reads as names: " + code);
      check(code.matches("[A-Za-z0-9.-]+"), "only letters, digits, - and . in " + code);
      Handout back = Handout.read(code);
      check(back != null && back.round == 3 && back.roles && back.groups.equals(round), "the code reads back");
      check(!Handout.read(Handout.code(12, round, false)).roles, "roles hidden travel too");
      check(Handout.read(Handout.code(12, round, false)).round == 12, "and the round's number");

      // In a link, with other parameters around it; the page is the address without them.
      String link = "https://example.org/GroupCreator/index.html?embed&groups=" + code + "&full#top";
      check(Handout.read(link).groups.equals(round), "the link reads back");
      check("https://example.org/GroupCreator/index.html".equals(Handout.pageOf(link)), "the page of a link");
      check(Handout.pageOf(code) == null, "a code is not a page");
      check(Handout.read("https://example.org/GroupCreator/index.html?embed&full") == null, "a page with no round");

      // What is not a round is refused, never half read.
      for (String bad : new String[] {"", "3r", "3r-", "r-Alice", "3x-Alice", "0r-Alice", "3r-Alice-", "3r-Alice---Bob", "3r--Alice",
         "3r-Al ice", "3r-Alice.2", "3r-Alice.zz", "3r-.20", "3r-Alice_Bob", "Alice,Bob"}) {
         check(Handout.read(bad) == null, "refused: " + bad);
      }
      StringBuilder crowd = new StringBuilder("1n");
      for (int i = 0; i < 201; i++) {
         crowd.append("-n").append(i);
      }
      check(Handout.read(crowd.toString()) == null, "201 names are not a class");

      // The message: a line per group, and the link where there is a page.
      String text = Handout.message(null, 3, round, true, new Topics());
      check(text.startsWith("Round 3\nGroup 1: Alice (Leader), Bob (Scribe), Carol (Timer)\nGroup 2: "), "the lines: " + text);
      check(!text.contains("http") && !text.contains("---"), "no link without a page");
      String sent = Handout.message("https://example.org/GroupCreator/index.html", 3, round, false, new Topics());
      check(sent.contains("Group 1: Alice, Bob, Carol\n"), "no roles when they are hidden");
      check(sent.endsWith("Find your name: https://example.org/GroupCreator/index.html?groups=" + Handout.code(3, round, false) + "\n"),
         "the link ends the message: " + sent);

      // The class a link brings: its names, its one round, and no file (saving does nothing).
      Roster guest = Roster.guest(back);
      check(guest.history.size() == 1 && guest.history.last().equals(round) && guest.roles, "the guest class holds the round");
      check(GroupMaker.parseNames(guest.names).size() == 8, "and its eight names");
      try {
         guest.save();
      } catch (java.io.IOException e) {
         throw new AssertionError("a guest class is not saved", e);
      }

      // The board with a round that came by link: one button, a tap finds a name's group, and nothing changes the round.
      Stub stub = new Stub(GroupMaker.parseNames(guest.names));
      GroupBoard board = new GroupBoard(guest.history, guest.picks, guest.rules, stub);
      board.roles = true;
      board.setSize(760, 440);
      board.showRound(stub.names, false);
      board.handout(3);
      paint(board);
      check(board.barBounds().length == 1, "one button: Open my own class");
      check(board.found(0, 1).equals("Bob is in Group 1 with Alice and Carol, as the Scribe."), board.found(0, 1));
      check(board.found(2, 0).equals("a_b~c*d is in Group 3 with 50%.off, as the Leader."), board.found(2, 0));
      Rectangle bob = board.chipBounds(0, 1);
      Rectangle mary = board.chipBounds(1, 0);
      click(board, bob.x + 5, bob.y + 5);
      paint(board);
      click(board, mary.x + 5, mary.y + 5);
      paint(board);
      for (char key : "nrwcpaoxfgu ".toCharArray()) {
         key(board, key);
         paint(board);
      }
      check(stub.calls.isEmpty(), "taps and the class's keys change nothing: " + stub.calls);
      check(board.barBounds().length == 1, "and the view stays");
      key(board, 'm');
      check(stub.calls.equals(Arrays.asList("ownClass")), "M opens the class kept here: " + stub.calls);
      Rectangle own = board.barBounds()[0];
      click(board, own.x + own.width / 2, own.y + own.height / 2);
      check(stub.calls.equals(Arrays.asList("ownClass", "ownClass")), "and so does its button");

      // The class's own board: G shares the newest round, on a phone's board too; not from the chart or while presenting.
      Stub mine = new Stub(stub.names);
      GroupBoard own2 = new GroupBoard(guest.history, new PickBag(), new ClassRules(), mine);
      own2.showRound(mine.names, false);
      for (int width : new int[] {760, 376}) {
         own2.setSize(width, 520);
         paint(own2);
         key(own2, 'g');
      }
      check(mine.calls.equals(Arrays.asList("share", "share")), "G shares: " + mine.calls);
      key(own2, 'c');
      paint(own2);
      key(own2, 'g');
      key(own2, 'c');
      paint(own2);
      key(own2, 'f');
      paint(own2);
      key(own2, 'g');
      check(mine.calls.equals(Arrays.asList("share", "share", "present")), "no Share from the chart or while presenting: " + mine.calls);
      System.out.println("HandoutCheck: all checks passed");
   }

   private static void paint(GroupBoard board) {
      BufferedImage image = new BufferedImage(board.getWidth(), board.getHeight(), BufferedImage.TYPE_INT_RGB);
      board.paint(image.createGraphics());
   }

   private static void key(GroupBoard board, char c) {
      for (java.awt.event.KeyListener listener : board.getKeyListeners()) {
         listener.keyPressed(new KeyEvent(board, KeyEvent.KEY_PRESSED, 0, 0, KeyEvent.getExtendedKeyCodeForChar(c), c));
      }
   }

   private static void click(GroupBoard board, int x, int y) {
      for (java.awt.event.MouseListener listener : board.getMouseListeners()) {
         listener.mousePressed(new MouseEvent(board, MouseEvent.MOUSE_PRESSED, 0, 0, x, y, 1, false));
         listener.mouseReleased(new MouseEvent(board, MouseEvent.MOUSE_RELEASED, 0, 0, x, y, 1, false));
      }
   }

   private static void check(boolean condition, String message) {
      if (!condition) {
         throw new AssertionError(message);
      }
   }

   /** Records what the board asks of the window, by name. */
   private static final class Stub implements GroupBoard.Actions {
      final List<String> calls = new ArrayList<>();
      final List<String> names;

      Stub(List<String> names) {
         this.names = names;
      }

      public void share() {
         calls.add("share");
      }

      public void ownClass() {
         calls.add("ownClass");
      }

      public void present(boolean on) {
         calls.add("present");
      }

      public void newRound() {
         calls.add("newRound");
      }

      public void reshuffle() {
         calls.add("reshuffle");
      }

      public void clearHistory() {
         calls.add("clearHistory");
      }

      public void edited(List<List<String>> groups) {
         calls.add("edited");
      }

      public void reuse(int from) {
         calls.add("reuse");
      }

      public List<String> classNames() {
         return names;
      }

      public void picksChanged() {
         calls.add("picksChanged");
      }

      public void rulesChanged() {
         calls.add("rulesChanged");
      }

      public void rolesShown(boolean shown) {
         calls.add("rolesShown");
      }

      public void workChanged() {
         calls.add("workChanged");
      }

      public int[] sizes() {
         return new int[] {2, 3};
      }

      public void setSizes(int min, int max) {
         calls.add("setSizes");
      }
   }
}
