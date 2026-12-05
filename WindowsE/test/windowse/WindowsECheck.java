package windowse;

import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import javax.swing.SwingUtilities;

/**
 * Self-check for the presses each shortcut sends, with a key list in place of java.awt.Robot (nothing reaches the
 * real keyboard): every press holds Windows only around its own key (so keys typed between presses are not Win
 * shortcuts), the Windows key alone is tapped, a list of steps is pressed in order, Stop ends early, and onDone runs
 * once. Also what the little screen says each list does.
 */
public class WindowsECheck {
   /** Writes each press as "+code" and each release as "-code". */
   static final class Recorder implements Keys {
      final List<String> log = new ArrayList<>();

      @Override
      public void press(int keyCode) {
         this.log.add("+" + keyCode);
      }

      @Override
      public void release(int keyCode) {
         this.log.add("-" + keyCode);
      }
   }

   private static final int WIN = KeyEvent.VK_WINDOWS;

   public static void main(String[] args) throws Exception {
      String winE = list("+" + WIN, "+69", "-69", "-" + WIN);
      String winE3 = list(winE, winE, winE);
      check(run(Shortcut.EXPLORER, 3, -1).equals(winE3), "Win+E three times lets go of Windows after each: " + run(Shortcut.EXPLORER, 3, -1));
      check(run(Shortcut.START, 2, -1).equals(list("+" + WIN, "-" + WIN, "+" + WIN, "-" + WIN)), "the Windows key alone, twice");
      check(run(Shortcut.TASKS, 1, -1).equals(list("+" + WIN, "+9", "-9", "-" + WIN)), "Win+Tab");
      check(run(Shortcut.LEFT, 1, -1).equals(list("+" + WIN, "+37", "-37", "-" + WIN)), "Win+Left");
      String stopped = run(Shortcut.EXPLORER, 10, 2);
      check(stopped.equals(list(winE, winE)), "Stop after two: " + stopped);
      String sides = run(WindowsEWindow.SIDE_BY_SIDE, -1);
      check(sides.equals(list(winE, "+" + WIN, "+37", "-37", "-" + WIN, winE, "+" + WIN, "+39", "-39", "-" + WIN)),
         "Side by side presses Win+E, Win+Left, Win+E, Win+Right in order: " + sides);
      List<Step> mixed = Arrays.asList(new Step(Shortcut.START, 1), new Step(Shortcut.EXPLORER, 2));
      check(run(mixed, -1).equals(list("+" + WIN, "-" + WIN, winE, winE)), "a list of steps, each its times");
      check(WindowsEWindow.labels(mixed).equals("Win, Win+E x2"), "the list is written out: " + WindowsEWindow.labels(mixed));
      for (Shortcut s : Shortcut.values()) {
         check(s.times >= 1 && !s.title.isEmpty() && !s.does.isEmpty() && s.combo().startsWith("Win"), s + " is described");
      }
      check(Shortcut.EXPLORER.times == 10, "Win+E still offers 10, as the original did");
      typingChecks();
      screenChecks();
      motionChecks();
      boardChecks();
      lapChecks();
      sendChecks();
      recordChecks();
      readyChecks();
      pillChecks();
      moveChecks();
      touchChecks();
      showChecks();
      matchChecks();
      dareChecks();
      tidyChecks();
      countChecks();
      barChecks();
      System.out.println("WindowsECheck: all checks passed");
      System.exit(0);
   }

   /** Both keyboards place every shortcut's key once, inside the board and clear of the others; the pocket pad fits a phone. */
   /** The little monitor's glide: from where an item was to its new place, easing out, chaining when retargeted. */
   static void motionChecks() {
      Motion m = new Motion();
      int[] dock = {100, 110, 8, 6};
      int[] left = {0, 0, 96, 110};
      check(Arrays.equals(m.at(0, left, dock, 0), dock), "a new window starts at its taskbar icon");
      check(m.settle(0), "it is on its way");
      int[] mid = m.at(0, left, dock, Motion.MILLIS / 2);
      check(mid[0] < 50 && mid[2] > 52 && mid[2] < 96, "half way it is past half (easing out): " + Arrays.toString(mid));
      m.settle(Motion.MILLIS / 2);
      int[] right = {96, 0, 96, 110};
      int[] turned = m.at(0, right, null, Motion.MILLIS / 2);
      check(Arrays.equals(turned, mid), "a new place mid-glide starts from where it is drawn: " + Arrays.toString(turned));
      check(Arrays.equals(m.at(0, right, null, Motion.MILLIS * 3 / 2), right), "it lands on its new place");
      check(!m.settle(Motion.MILLIS * 3 / 2), "and stops there");
      check(Arrays.equals(m.at(1, right, null, 0), right) && !m.settle(0), "an item first seen where it belongs does not move");
      check(Arrays.equals(m.at(0, right, dock, 5000), dock), "an item the last frame did not draw is forgotten, and comes back from its icon");
   }

   static void boardChecks() {
      for (boolean pocket : new boolean[] {false, true}) {
         javax.swing.JTextField field = new javax.swing.JTextField();
         ShortcutBoard board = new ShortcutBoard(s -> { }, s -> { }, i -> { }, l -> { }, (a, b) -> { }, s -> { }, pocket, field);
         java.awt.Dimension size = board.getPreferredSize();
         java.util.Set<Shortcut> seen = java.util.EnumSet.noneOf(Shortcut.class);
         List<java.awt.Rectangle> placed = new ArrayList<>();
         for (java.awt.Component c : board.getComponents()) {
            if (c == field) {
               continue;
            }
            if (!(c instanceof KeyCap)) {   // the monitor's touch layer (checked after the keys), Tidy's offer
               continue;
            }
            KeyCap cap = (KeyCap) c;
            java.awt.Rectangle r = cap.getBounds();
            check(seen.add(cap.shortcut), cap.shortcut + " has one key (pocket " + pocket + ")");
            check(r.x >= 0 && r.y >= 0 && r.x + r.width <= size.width && r.y + r.height <= size.height, cap.shortcut + " is on the board");
            for (java.awt.Rectangle o : placed) {
               check(!r.intersects(o), cap.shortcut + " clears the other keys");
            }
            placed.add(r);
         }
         for (java.awt.Component c : board.getComponents()) {
            if (c instanceof ScreenTouch) {
               java.awt.Rectangle r = c.getBounds();
               check(r.width > 100 && r.x + r.width <= size.width && r.y + r.height <= size.height && placed.stream().noneMatch(r::intersects),
                  "the monitor's touch layer is on the board, clear of the keys (pocket " + pocket + "): " + r);
            }
         }
         check(seen.size() == Shortcut.values().length, "every shortcut has a key (pocket " + pocket + ")");
         for (Shortcut s : Shortcut.values()) {   // the count field sits after the picked key's chips, above the keyboard
            board.pick(s);
            java.awt.Rectangle r = field.getBounds();
            check(r.x >= 60 && r.y >= 0 && r.x + r.width <= size.width - 150 && placed.stream().noneMatch(r::intersects),
               "the count field is in the head for " + s + " (pocket " + pocket + "): " + r);
         }
         check(pocket ? size.width <= 400 : size.width > 800, "board width " + size.width + " (pocket " + pocket + ")");
      }
   }

   /** The lap pad, for a phone on its side: picked by the screen's shape, and the pad, the eight frames and the monitor side by side. */
   static void lapChecks() {
      check(WindowsEWindow.lap(800, 390) && WindowsEWindow.lap(932, 430), "a phone on its side gets the lap pad");
      check(!WindowsEWindow.lap(390, 800) && !WindowsEWindow.lap(900, 600) && !WindowsEWindow.lap(1920, 1080) && !WindowsEWindow.lap(560, 300),
         "an upright phone, a desktop and a small frame do not");
      javax.swing.JTextField field = new javax.swing.JTextField();
      ShortcutBoard board = new ShortcutBoard(s -> { }, s -> { }, i -> { }, l -> { }, (a, b) -> { }, s -> { }, false, true, field);
      java.awt.Dimension size = board.getPreferredSize();
      check(size.width <= 790 && size.height <= 270, "the lap board is " + size.width + " x " + size.height);
      java.awt.Rectangle keys = null;
      for (java.awt.Component c : board.getComponents()) {
         if (c instanceof KeyCap) {
            keys = keys == null ? c.getBounds() : keys.union(c.getBounds());
         }
      }
      check(keys != null && keys.y + keys.height <= size.height, "the lap pad's keys are on the board: " + keys);
      List<java.awt.Rectangle> frames = new ArrayList<>();
      for (int i = 0; i < WindowsEWindow.MAX_STEPS; i++) {
         java.awt.Rectangle r = board.frame(i);
         check(r.x > keys.x + keys.width && r.x + r.width < size.width - 150 && r.y >= 40 && r.y + r.height <= size.height,
            "frame " + i + " stands between the pad and the monitor: " + r);
         for (java.awt.Rectangle o : frames) {
            check(!r.intersects(o), "frame " + i + " clears the other frames");
         }
         frames.add(r);
      }
   }

   /** The real keyboard: E, D and R pick their key, other keys none; the count keeps digits; E then 5 is Win+E x5. */
   static void typingChecks() throws Exception {
      check(Shortcut.forLetter(KeyEvent.VK_E) == Shortcut.EXPLORER && Shortcut.forLetter(KeyEvent.VK_D) == Shortcut.DESKTOP
         && Shortcut.forLetter(KeyEvent.VK_R) == Shortcut.RUN, "E, D and R pick their keys");
      for (int code : new int[] {KeyEvent.VK_Q, KeyEvent.VK_TAB, KeyEvent.VK_LEFT, KeyEvent.VK_UP, 0}) {
         check(Shortcut.forLetter(code) == null, "key " + code + " picks nothing");
      }
      check(WindowsEWindow.countAfter("10e", -1).equals("10") && WindowsEWindow.countAfter("105", 5).equals("5")
         && WindowsEWindow.countAfter("1x2", -1).equals("12"), "the count keeps its digits, or the digit replacing it");
      if (java.awt.GraphicsEnvironment.isHeadless()) {
         return;
      }
      Recorder keys = new Recorder();
      String[] got = new String[3];
      SwingUtilities.invokeAndWait(() -> {
         WindowsEWindow w = new WindowsEWindow(keys, t -> { }, null, null, false);
         javax.swing.JTextField field = field(w);
         type(field, KeyEvent.VK_D, field.getText() + "d");   // as the field would have it after the letter
         got[0] = field.getText();
         type(field, KeyEvent.VK_5, field.getText() + "5");
         type(field, KeyEvent.VK_2, field.getText() + "2");
         got[1] = field.getText();
         type(field, KeyEvent.VK_E, field.getText() + "e");
         type(field, KeyEvent.VK_BACK_SPACE, "1");
         type(field, KeyEvent.VK_3, "13");
         got[2] = field.getText();
         w.dispose();
      });
      check("1".equals(got[0]), "D picks Win+D and its count, the letter left out: " + got[0]);
      check("52".equals(got[1]), "5 then 2 replace the offered count: " + got[1]);
      check("13".equals(got[2]), "after Backspace, digits go on the count: " + got[2]);
      check(keys.log.isEmpty(), "typing presses nothing");
   }

   /** A key let go in the field, once the field's text is text. */
   private static void type(javax.swing.JTextField field, int code, String text) {
      field.setText(text);
      KeyEvent e = new KeyEvent(field, KeyEvent.KEY_RELEASED, 0, 0, code, KeyEvent.CHAR_UNDEFINED);
      for (java.awt.event.KeyListener l : field.getKeyListeners()) {   // straight to the listeners: the window is not shown
         l.keyReleased(e);
      }
   }

   private static javax.swing.JTextField field(java.awt.Container in) {
      for (java.awt.Component c : in.getComponents()) {
         javax.swing.JTextField f = c instanceof javax.swing.JTextField ? (javax.swing.JTextField) c
            : c instanceof java.awt.Container ? field((java.awt.Container) c) : null;
         if (f != null) {
            return f;
         }
      }
      return null;
   }

   /** Send's codes read back as the same list, a bad code is no list, and a friend's list is loaded without a press. */
   static void sendChecks() throws Exception {
      String sides = Step.code(WindowsEWindow.SIDE_BY_SIDE);
      check(sides.equals("E-Left-E-Right"), "Side by side's code: " + sides);
      List<Step> mixed = steps(Shortcut.START, 1, Shortcut.EXPLORER, 40, Shortcut.TASKS, 1, Shortcut.DESKTOP, 2, Shortcut.RUN, 1,
         Shortcut.UP, 1, Shortcut.DOWN, 3);
      String code = Step.code(mixed);
      check(code.equals("Win-Ex40-Tab-Dx2-R-Up-Downx3"), "a mixed list's code: " + code);
      check(WindowsEWindow.labels(Step.parse(code)).equals(WindowsEWindow.labels(mixed)), "the code reads back as the list");
      check(WindowsEWindow.labels(Step.parse("ex10-LEFT-right")).equals("Win+E x10, Win+Left, Win+Right"), "codes in any case");
      for (String bad : new String[] {"", "Q", "E-", "Ex0", "Ex1000", "Exy", "E-E-E-E-E-E-E-E-E", "Win+E"}) {
         check(Step.parse(bad) == null, "'" + bad + "' is no list");
      }
      check(Step.parse("Ex999") != null && Step.parse("E-E-E-E-E-E-E-E") != null, "999 times and 8 steps are allowed");
      if (java.awt.GraphicsEnvironment.isHeadless()) {
         System.out.println("WindowsECheck: headless, the window's Send checks skipped");
         return;
      }
      for (boolean pocket : new boolean[] {false, true}) {
         for (String page : new String[] {null, "https://example.test/WindowsE/"}) {
            Recorder keys = new Recorder();
            List<String> copied = new ArrayList<>();
            String[] got = new String[3];
            SwingUtilities.invokeAndWait(() -> {
               WindowsEWindow w = new WindowsEWindow(keys, copied::add, page, Step.parse("Ex3-Left"), pocket);
               got[0] = w.getTitle();
               button(w, "Send").doClick();
               got[1] = w.getTitle();
               got[2] = String.valueOf(w.getWidth());
               w.dispose();
            });
            String where = " (pocket " + pocket + ", page " + page + ")";
            check(got[0].contains("a friend sent this list"), "a friend's list is announced" + where + ": " + got[0]);
            check(keys.log.isEmpty(), "a friend's list presses nothing" + where);
            check(copied.equals(Collections.singletonList(page == null ? "Ex3-Left" : page + "?keys=Ex3-Left")), "Send copies " + copied + where);
            check(got[1].equals(page == null ? "Windows+E: code Ex3-Left copied" : "Windows+E: link copied, send it to a friend"), "Send says so: " + got[1]);
            check(pocket ? Integer.parseInt(got[2]) <= 400 : true, "the window is " + got[2] + " wide" + where);
            System.out.println("WindowsECheck: window " + got[2] + " px wide" + where);
         }
      }
   }

   /** Each step is a pill: a click on its x (or Delete) takes that step off, a click elsewhere on it only shows it. */
   static void pillChecks() throws Exception {
      if (java.awt.GraphicsEnvironment.isHeadless()) {
         System.out.println("WindowsECheck: headless, the step pill checks skipped");
         return;
      }
      for (boolean pocket : new boolean[] {false, true}) {
         Recorder keys = new Recorder();
         List<String> copied = new ArrayList<>();
         String[] got = new String[4];
         SwingUtilities.invokeAndWait(() -> {
            WindowsEWindow w = new WindowsEWindow(keys, copied::add, null, Step.parse("Ex3-Left-E-Right"), pocket);
            List<StepPill> pills = pills(w);
            got[0] = String.valueOf(pills.size());
            click(pills.get(0), 4);   // on its label: shown, not taken off
            button(w, "Send").doClick();
            StepPill second = pills.get(1);
            click(second, second.getWidth() - 6);   // on its x
            button(w, "Send").doClick();
            StepPill last = pills(w).get(2);
            for (java.awt.event.KeyListener l : last.getKeyListeners()) {
               l.keyPressed(new KeyEvent(last, KeyEvent.KEY_PRESSED, 0, 0, KeyEvent.VK_DELETE, KeyEvent.CHAR_UNDEFINED));
            }
            button(w, "Send").doClick();
            got[1] = String.valueOf(pills(w).size());
            w.dispose();
            // A full list of 8: every step gets its own frame, on the board and clear of the others.
            WindowsEWindow full = new WindowsEWindow(keys, copied::add, null, Step.parse("E-Left-Ex2-Right-Tab-Up-Down-D"), pocket);
            List<StepPill> eight = pills(full);
            int width = eight.isEmpty() ? 0 : eight.get(0).getParent().getPreferredSize().width;
            boolean apart = eight.size() == 8;
            for (int i = 0; apart && i < 8; i++) {
               java.awt.Rectangle r = eight.get(i).getBounds();
               apart = r.x >= 0 && r.x + r.width <= width && r.width >= 60;
               for (int j = 0; j < i; j++) {
                  apart &= !r.intersects(eight.get(j).getBounds());
               }
            }
            got[3] = eight.size() + (apart ? " apart" : " overlapping or off the board");
            full.dispose();
         });
         String where = " (pocket " + pocket + ")";
         check("4".equals(got[0]), "four steps, four pills" + where + ": " + got[0]);
         check(copied.equals(Arrays.asList("Ex3-Left-E-Right", "Ex3-E-Right", "Ex3-E")), "a click on a label keeps the step, its x and Delete take it off" + where + ": " + copied);
         check("2".equals(got[1]), "two pills left" + where + ": " + got[1]);
         check("8 apart".equals(got[3]), "eight steps, eight frames on the board" + where + ": " + got[3]);
         check(keys.log.isEmpty(), "editing the list presses nothing" + where);
      }
   }

   /**
    * Turning a step's count: one up or down, kept from 1 to 999; with a display, on all three keyboards, a frame's + and
    * - corners and Up and Down on it turn its count, a click on its label or at 1 on its - turns nothing, the keyboard
    * stays on it and the monitor shows the screen after it. None of it presses a key.
    */
   static void countChecks() throws Exception {
      List<Step> list = Step.parse("Ex3-Left");
      check(Step.code(ShortcutBoard.recounted(list, 0, 1)).equals("Ex4-Left"), "+ turns a count up");
      check(Step.code(ShortcutBoard.recounted(list, 0, -1)).equals("Ex2-Left"), "- turns a count down");
      check(Step.code(ShortcutBoard.recounted(list, 1, -1)).equals("Ex3-Left"), "- stops at 1 (the x takes a step off)");
      check(Step.code(ShortcutBoard.recounted(Step.parse("Ex999"), 0, 1)).equals("Ex999"), "+ stops at 999");
      check(Step.code(list).equals("Ex3-Left"), "turning makes a new list");
      if (java.awt.GraphicsEnvironment.isHeadless()) {
         System.out.println("WindowsECheck: headless, the count turn checks skipped");
         return;
      }
      for (int pad = 0; pad < 3; pad++) {
         boolean pocket = pad > 0, lap = pad == 2;
         Recorder keys = new Recorder();
         List<String> copied = new ArrayList<>();
         String[] got = new String[2];
         SwingUtilities.invokeAndWait(() -> {
            WindowsEWindow w = new WindowsEWindow(keys, copied::add, null, Step.parse("Ex3-Left"), pocket, lap);
            StepPill first = pills(w).get(0);
            click(first, first.getWidth() - 6, first.getHeight() - 6);   // its +
            button(w, "Send").doClick();
            StepPill second = pills(w).get(1);
            click(second, 6, second.getHeight() - 6);   // its - at 1: nothing
            click(second, second.getWidth() / 2, second.getHeight() - 6);   // its label: nothing
            button(w, "Send").doClick();
            second = pills(w).get(1);
            for (java.awt.event.KeyListener l : second.getKeyListeners()) {
               l.keyPressed(new KeyEvent(second, KeyEvent.KEY_PRESSED, 0, 0, KeyEvent.VK_UP, KeyEvent.CHAR_UNDEFINED));
            }
            button(w, "Send").doClick();
            first = pills(w).get(0);
            click(first, 6, first.getHeight() - 6);   // its -
            click(pills(w).get(0), 6, first.getHeight() - 6);
            button(w, "Send").doClick();
            ShortcutBoard board = (ShortcutBoard) pills(w).get(0).getParent();
            got[0] = board.peekedStep() + "";
            got[1] = pills(w).size() + " frames";
            w.dispose();
         });
         String where = " (pad " + pad + ")";
         check(copied.equals(Arrays.asList("Ex4-Left", "Ex4-Left", "Ex4-Leftx2", "Ex2-Leftx2")),
            "+ on the first, - at 1 and a label click turn nothing, Up on the second, - twice on the first" + where + ": " + copied);
         check("0".equals(got[0]), "the monitor shows the screen after the step turned" + where + ": " + got[0]);
         check("2 frames".equals(got[1]), "turning keeps every step" + where + ": " + got[1]);
         check(keys.log.isEmpty(), "turning counts presses nothing" + where);
      }
   }

   /**
    * The step bar: on the pocket and lap pads a tap on a frame puts a bar of 44 px buttons over the storyboard (the full
    * keyboard has none); its + counts that step once more, its arrows move it and the bar follows, its x takes it off,
    * - at 1 and > on the last step do nothing, Done puts it away, and so does picking a key. None of it presses a key.
    */
   static void barChecks() throws Exception {
      if (java.awt.GraphicsEnvironment.isHeadless()) {
         return;
      }
      for (int pad = 0; pad < 3; pad++) {
         boolean pocket = pad > 0, lap = pad == 2;
         Recorder keys = new Recorder();
         List<String> copied = new ArrayList<>();
         String[] got = new String[4];
         SwingUtilities.invokeAndWait(() -> {
            WindowsEWindow w = new WindowsEWindow(keys, copied::add, null, Step.parse("Ex3-Left-Up"), pocket, lap);
            StepPill first = pills(w).get(0);
            ShortcutBoard board = (ShortcutBoard) first.getParent();
            click(first, first.getWidth() / 2, 20);   // its screen
            ShortcutBoard.BarButton plus = bar(w, "One press more");
            got[0] = board.editing() + (plus == null ? " no bar" : " " + plus.isVisible() + " " + plus.getWidth() + "x" + plus.getHeight()
               + (plus.getY() + plus.getHeight() <= first.getY() && bar(w, "Done changing the step").getX()
                  + bar(w, "Done changing the step").getWidth() <= board.getWidth() ? " clear" : " over"));
            if (plus == null) {
               w.dispose();
               return;
            }
            plus.doClick();
            button(w, "Send").doClick();
            bar(w, "Move it on a place").doClick();
            button(w, "Send").doClick();
            got[1] = board.editing() + "";
            bar(w, "Take it off the list").doClick();
            button(w, "Send").doClick();
            ShortcutBoard.BarButton less = bar(w, "One press less"), on = bar(w, "Move it on a place");
            got[2] = board.editing() + " " + less.isEnabled() + " " + on.isEnabled();
            less.doClick();
            on.doClick();
            button(w, "Send").doClick();
            bar(w, "Done changing the step").doClick();
            String done = board.editing() + " " + plus.isVisible();
            click(pills(w).get(0), pills(w).get(0).getWidth() / 2, 20);
            cap(w, Shortcut.RUN).doClick();
            got[3] = done + ", " + board.editing();
            w.dispose();
         });
         String where = " (pad " + pad + ")";
         if (!pocket) {
            check("-1 no bar".equals(got[0]), "the full keyboard has no step bar: " + got[0]);
            continue;
         }
         check("0 true 44x44 clear".equals(got[0]), "a tap on a frame shows the bar, 44 px buttons clear of the frames" + where + ": " + got[0]);
         check(copied.equals(Arrays.asList("Ex4-Left-Up", "Left-Ex4-Up", "Left-Up", "Left-Up")),
            "+ counts once more, > moves it, x takes it off, - at 1 and > at the end do nothing" + where + ": " + copied);
         check("1".equals(got[1]), "the bar follows the step it moved" + where + ": " + got[1]);
         check("1 false false".equals(got[2]), "the bar goes on to the step in its place, at 1 and last" + where + ": " + got[2]);
         check("-1 false, -1".equals(got[3]), "Done puts the bar away, and so does picking a key" + where + ": " + got[3]);
         check(keys.log.isEmpty(), "the step bar presses nothing" + where);
      }
   }

   private static ShortcutBoard.BarButton bar(java.awt.Container in, String name) {
      for (java.awt.Component c : in.getComponents()) {
         ShortcutBoard.BarButton b = c instanceof ShortcutBoard.BarButton
            && name.equals(c.getAccessibleContext().getAccessibleName()) ? (ShortcutBoard.BarButton) c
            : c instanceof java.awt.Container ? bar((java.awt.Container) c, name) : null;
         if (b != null) {
            return b;
         }
      }
      return null;
   }

   /**
    * Moving a step: the list in its new order; with a display, on both keyboards, a frame dragged onto another place
    * lands there (the frames making room as it goes), a short wiggle is still a click, and Ctrl+Left moves a frame one
    * place back. None of it presses a key.
    */
   static void moveChecks() throws Exception {
      List<Step> list = Step.parse("Ex3-Left-E-Right");
      check(Step.code(WindowsEWindow.moved(list, 0, 2)).equals("Left-E-Ex3-Right"), "the first step moved to third");
      check(Step.code(WindowsEWindow.moved(list, 3, 0)).equals("Right-Ex3-Left-E"), "the last step moved to first");
      check(Step.code(list).equals("Ex3-Left-E-Right"), "moving makes a new list");
      if (java.awt.GraphicsEnvironment.isHeadless()) {
         System.out.println("WindowsECheck: headless, the drag checks skipped");
         return;
      }
      for (boolean pocket : new boolean[] {false, true}) {
         Recorder keys = new Recorder();
         List<String> copied = new ArrayList<>();
         String[] got = new String[2];
         SwingUtilities.invokeAndWait(() -> {
            WindowsEWindow w = new WindowsEWindow(keys, copied::add, null, Step.parse("Ex3-Left-E-Right"), pocket);
            List<StepPill> pills = pills(w);
            StepPill first = pills.get(0);
            java.awt.Point start = first.getLocation();
            java.awt.Rectangle third = pills.get(2).getBounds();
            mouse(first, java.awt.event.MouseEvent.MOUSE_PRESSED, 10, 10);
            mouse(first, java.awt.event.MouseEvent.MOUSE_DRAGGED, 13, 12);   // under the slop: not a drag yet
            got[0] = first.getLocation().equals(start) ? "still" : "moved";
            for (int step = 1; step <= 4; step++) {   // across to the third frame, as the pointer goes (on the board)
               int x = start.x + 10 + (third.x - start.x) * step / 4;
               int y = start.y + 10 + (third.y - start.y) * step / 4;
               mouse(first, java.awt.event.MouseEvent.MOUSE_DRAGGED, x - first.getX(), y - first.getY());
            }
            boolean madeRoom = first.getLocation().equals(third.getLocation()) && !pills.get(2).getLocation().equals(third.getLocation());
            mouse(first, java.awt.event.MouseEvent.MOUSE_RELEASED, 10, 10);
            first.doClick();   // the click a drag ends with: neither shown nor taken off
            button(w, "Send").doClick();
            StepPill moved = pills(w).get(2);
            for (java.awt.event.KeyListener l : moved.getKeyListeners()) {
               l.keyPressed(new KeyEvent(moved, KeyEvent.KEY_PRESSED, 0, java.awt.event.InputEvent.CTRL_DOWN_MASK, KeyEvent.VK_LEFT, KeyEvent.CHAR_UNDEFINED));
            }
            button(w, "Send").doClick();
            StepPill short1 = pills(w).get(0);   // a wiggle under the slop is a click on its label
            mouse(short1, java.awt.event.MouseEvent.MOUSE_PRESSED, 10, 30);
            mouse(short1, java.awt.event.MouseEvent.MOUSE_DRAGGED, 12, 31);
            mouse(short1, java.awt.event.MouseEvent.MOUSE_RELEASED, 12, 31);
            short1.doClick();
            button(w, "Send").doClick();
            got[1] = madeRoom ? "made room" : "did not make room";
            w.dispose();
         });
         String where = " (pocket " + pocket + ")";
         check("still".equals(got[0]), "a move under the slop leaves the frame in place" + where);
         check("made room".equals(got[1]), "the dragged frame follows the pointer and the third makes room" + where);
         check(copied.equals(Arrays.asList("Left-E-Ex3-Right", "Left-Ex3-E-Right", "Left-Ex3-E-Right")),
            "dragged to third, Ctrl+Left back one, a wiggle keeps the list" + where + ": " + copied);
         check(keys.log.isEmpty(), "moving steps presses nothing" + where);
      }
   }

   /**
    * The little monitor takes taps and swipes: a swipe is the arrow that way, a tap Win+E, the Start button Win and the
    * taskbar's far right Win+D; with a display, on all three keyboards, they go on the list after what the monitor
    * showed, a swipe taken back under 6 px adds nothing, and none of it presses a key.
    */
   static void touchChecks() throws Exception {
      Screen clear = new Screen();
      check(ScreenTouch.gesture(clear, 192, 120, 100, 50, 60, 55) == Shortcut.LEFT, "a swipe left is Win+Left");
      check(ScreenTouch.gesture(clear, 192, 120, 100, 50, 140, 40) == Shortcut.RIGHT, "a swipe right is Win+Right");
      check(ScreenTouch.gesture(clear, 192, 120, 100, 80, 95, 20) == Shortcut.UP, "a swipe up is Win+Up");
      check(ScreenTouch.gesture(clear, 192, 120, 100, 20, 104, 90) == Shortcut.DOWN, "a swipe down is Win+Down");
      check(ScreenTouch.gesture(clear, 192, 120, 100, 50, 104, 53) == Shortcut.EXPLORER, "a tap (under 6 px) is Win+E");
      java.awt.Rectangle start = MiniScreen.startButton(clear, 192, 120);
      check(ScreenTouch.gesture(clear, 192, 120, start.x + 2, 114, start.x + 2, 114) == Shortcut.START, "the Start button is Win");
      check(ScreenTouch.gesture(clear, 192, 120, 188, 115, 188, 115) == Shortcut.DESKTOP, "the taskbar's far right is Win+D");
      check(ScreenTouch.gesture(clear, 192, 120, 188, 40, 188, 40) == Shortcut.EXPLORER, "the far right above the taskbar is Win+E");
      Screen many = Screen.after(Step.parse("Ex6"));
      java.awt.Rectangle moved = MiniScreen.startButton(many, 192, 120);
      check(moved.x < start.x && ScreenTouch.gesture(many, 192, 120, moved.x + 2, 114, moved.x + 2, 114) == Shortcut.START,
         "the Start button is found where folders have pushed it");
      if (java.awt.GraphicsEnvironment.isHeadless()) {
         return;
      }
      for (int pad = 0; pad < 3; pad++) {
         boolean pocket = pad > 0, lap = pad == 2;
         Recorder keys = new Recorder();
         List<String> copied = new ArrayList<>();
         SwingUtilities.invokeAndWait(() -> {
            WindowsEWindow w = new WindowsEWindow(keys, copied::add, null, null, pocket, lap);
            ScreenTouch touch = touch(w);
            int cx = touch.getWidth() / 2, cy = touch.getHeight() / 3;
            touchAt(touch, cx, cy, cx - 30, cy);   // swipe left over Win+E x10
            button(w, "Send").doClick();
            touchAt(touch, cx, cy, cx, cy);   // tap
            touchAt(touch, cx, cy, cx, cy);   // tap again: counted twice
            button(w, "Send").doClick();
            touchAt(touch, cx, cy, cx, cy + 30, cx + 2, cy + 2);   // down, then back: called off
            java.awt.Rectangle st = MiniScreen.startButton(Screen.after(Step.parse("Ex10-Left-Ex2")), touch.getWidth(), touch.getHeight());
            touchAt(touch, st.x + st.width / 2, touch.getHeight() - 3, st.x + st.width / 2, touch.getHeight() - 3);
            button(w, "Send").doClick();
            w.dispose();
         });
         String where = " (pocket " + pocket + ", lap " + lap + ")";
         check(copied.equals(Arrays.asList("Ex10-Left", "Ex10-Left-Ex2", "Ex10-Left-Ex2-Win")),
            "a swipe, two taps and the Start button list Win+E x10, Win+Left, Win+E x2, Win" + where + ": " + copied);
         check(keys.log.isEmpty(), "the monitor's taps press nothing" + where);
      }
   }

   /**
    * The opening show: a window opens playing its plan on the little monitor, a friend's frames lighting in turn, for
    * three plays and then rests; a long plan has none; a touch ends it; none of it presses a key.
    */
   static void showChecks() throws Exception {
      if (java.awt.GraphicsEnvironment.isHeadless()) {
         return;
      }
      for (int pad = 0; pad < 3; pad++) {
         boolean pocket = pad > 0, lap = pad == 2;
         Recorder keys = new Recorder();
         String[] got = new String[4];
         SwingUtilities.invokeAndWait(() -> {
            WindowsEWindow w = new WindowsEWindow(keys, t -> { }, null, Step.parse("Ex2-Left"), pocket, lap);
            ShortcutBoard board = (ShortcutBoard) touch(w).getParent();
            boolean opened = board.showing();
            StringBuilder lit = new StringBuilder();
            for (int beat = 0; beat < 3; beat++) {   // three presses: Win+E, Win+E, Win+Left
               board.showNext();
               for (StepPill pill : pills(w)) {
                  lit.append(pill.lit() ? pill.index : "");
               }
            }
            int beats = 0;
            while (board.showing() && beats < 100) {
               board.showNext();
               beats++;
            }
            got[0] = opened + " " + lit + " " + beats;
            boolean litAfter = false;
            for (StepPill pill : pills(w)) {
               litAfter |= pill.lit();
            }
            got[1] = String.valueOf(litAfter);
            w.dispose();
            WindowsEWindow touched = new WindowsEWindow(keys, t -> { }, null, null, pocket, lap);
            ShortcutBoard b = (ShortcutBoard) touch(touched).getParent();
            boolean before = b.showing();
            b.showNext();
            button(touched, "Record").doClick();
            got[2] = before + " " + b.showing();
            touched.dispose();
            WindowsEWindow long_ = new WindowsEWindow(keys, t -> { }, null, Step.parse("Ex41"), pocket, lap);
            got[3] = String.valueOf(((ShortcutBoard) touch(long_).getParent()).showing());
            long_.dispose();
         });
         String where = " (pocket " + pocket + ", lap " + lap + ")";
         // After the first play: the rest on its end, then the second and third plays (a clear beat and three presses each).
         check(("true 001 " + (1 + 2 * 4)).equals(got[0]), "a friend's list plays on open, its frames lit in turn, three times" + where + ": " + got[0]);
         check("false".equals(got[1]), "after the show no frame stays lit" + where);
         check("true false".equals(got[2]), "Win+E x10 plays on open and a touch ends it" + where + ": " + got[2]);
         check("false".equals(got[3]), "a plan of 41 presses has no show" + where);
         check(keys.log.isEmpty(), "the show presses nothing" + where);
      }
   }

   private static ScreenTouch touch(java.awt.Container in) {
      for (java.awt.Component c : in.getComponents()) {
         ScreenTouch t = c instanceof ScreenTouch ? (ScreenTouch) c : c instanceof java.awt.Container ? touch((java.awt.Container) c) : null;
         if (t != null) {
            return t;
         }
      }
      return null;
   }

   /** Pressed at the first point, dragged through the rest, let go at the last: straight to the layer's listeners. */
   private static void touchAt(ScreenTouch touch, int... xy) {
      fire(touch, java.awt.event.MouseEvent.MOUSE_PRESSED, xy[0], xy[1]);
      for (int i = 2; i < xy.length; i += 2) {
         fire(touch, java.awt.event.MouseEvent.MOUSE_DRAGGED, xy[i], xy[i + 1]);
      }
      fire(touch, java.awt.event.MouseEvent.MOUSE_RELEASED, xy[xy.length - 2], xy[xy.length - 1]);
   }

   private static void fire(java.awt.Component c, int id, int x, int y) {
      java.awt.event.MouseEvent e = new java.awt.event.MouseEvent(c, id, 0, id == java.awt.event.MouseEvent.MOUSE_DRAGGED
         ? java.awt.event.InputEvent.BUTTON1_DOWN_MASK : 0, x, y, 1, false, java.awt.event.MouseEvent.BUTTON1);
      for (java.awt.event.MouseListener l : c.getMouseListeners()) {
         if (id == java.awt.event.MouseEvent.MOUSE_PRESSED) {
            l.mousePressed(e);
         } else if (id == java.awt.event.MouseEvent.MOUSE_RELEASED) {
            l.mouseReleased(e);
         }
      }
      for (java.awt.event.MouseMotionListener l : c.getMouseMotionListeners()) {
         if (id == java.awt.event.MouseEvent.MOUSE_DRAGGED) {
            l.mouseDragged(e);
         }
      }
   }

   /** A mouse event at x, y on the pill, straight to its listeners (the window is not shown). */
   private static void mouse(StepPill pill, int id, int x, int y) {
      java.awt.event.MouseEvent e = new java.awt.event.MouseEvent(pill, id, 0, id == java.awt.event.MouseEvent.MOUSE_DRAGGED
         ? java.awt.event.InputEvent.BUTTON1_DOWN_MASK : 0, x, y, 1, false, java.awt.event.MouseEvent.BUTTON1);
      if (id == java.awt.event.MouseEvent.MOUSE_DRAGGED) {
         for (java.awt.event.MouseMotionListener l : pill.getMouseMotionListeners()) {
            l.mouseDragged(e);
         }
      } else {
         for (java.awt.event.MouseListener l : pill.getMouseListeners()) {
            if (id == java.awt.event.MouseEvent.MOUSE_PRESSED) {
               l.mousePressed(e);
            } else {
               l.mouseReleased(e);
            }
         }
      }
   }

   /**
    * The ready lists: each a real list leaving its own screen; with a display, an empty list shows them on the board
    * (clear of each other), a click lists its steps, and the cards give way to the frames, pressing nothing.
    */
   static void readyChecks() throws Exception {
      java.util.Set<String> screens = new java.util.HashSet<>();
      for (ReadyList.Recipe r : ReadyList.RECIPES) {
         check(r.steps != null && !r.steps.isEmpty() && r.steps.size() <= WindowsEWindow.MAX_STEPS, r.name + " is a list");
         check(screens.add(r.after.summary()), r.name + " leaves a screen of its own: " + r.after.summary());
      }
      check(ReadyList.RECIPES[0].keys().equals("E, Left, E, Right"), "keys as the frames write them: " + ReadyList.RECIPES[0].keys());
      if (java.awt.GraphicsEnvironment.isHeadless()) {
         return;
      }
      for (boolean pocket : new boolean[] {false, true}) {
         Recorder keys = new Recorder();
         List<String> copied = new ArrayList<>();
         String[] got = new String[3];
         SwingUtilities.invokeAndWait(() -> {
            WindowsEWindow w = new WindowsEWindow(keys, copied::add, null, null, pocket);
            List<ReadyList> cards = cards(w);
            int width = cards.isEmpty() ? 0 : cards.get(0).getParent().getPreferredSize().width;
            boolean apart = true;
            for (int i = 0; i < cards.size(); i++) {
               java.awt.Rectangle r = cards.get(i).getBounds();
               apart &= r.x >= 0 && r.x + r.width <= width && r.width >= 140;
               for (int j = 0; j < i; j++) {
                  apart &= !r.intersects(cards.get(j).getBounds());
               }
            }
            got[0] = cards.size() + (apart ? " apart" : " overlapping, off the board or narrow");
            cards.get(2).doClick();
            button(w, "Send").doClick();
            got[1] = pills(w).size() + " frames, " + cards(w).size() + " cards";
            button(w, "Clear").doClick();
            got[2] = String.valueOf(cards(w).size());
            w.dispose();
         });
         String where = " (pocket " + pocket + ")";
         check(("" + ReadyList.RECIPES.length + " apart").equals(got[0]), "an empty list shows the ready lists" + where + ": " + got[0]);
         check(copied.equals(Collections.singletonList("Ex4-Tab")), "a ready list's click lists its steps" + where + ": " + copied);
         check("2 frames, 0 cards".equals(got[1]), "its steps take the cards' place" + where + ": " + got[1]);
         check(String.valueOf(ReadyList.RECIPES.length).equals(got[2]), "Clear brings the ready lists back" + where + ": " + got[2]);
         check(keys.log.isEmpty(), "a ready list presses nothing" + where);
      }
   }

   /**
    * Match: each goal is a screen of its own that its list makes, and no list of fewer presses makes it; with a display,
    * on all three keyboards, Match shows the goal's card in the last two frames' place, the goal's list matches it,
    * a click goes on to the next goal, End match puts it away, and none of it presses a key.
    */
   static void matchChecks() throws Exception {
      check(Screen.after(Step.parse("E-Right-Left")).look().equals(Screen.after(Step.parse("E")).look()), "a snap and back looks as before");
      check(!Screen.after(Step.parse("E-Left")).look().equals(Screen.after(Step.parse("E")).look()), "a snap looks different");
      java.util.Set<String> looks = new java.util.HashSet<>();
      for (ReadyList.Recipe goal : ReadyList.GOALS) {
         String look = goal.after.look();
         check(looks.add(look), goal.name + " is a screen of its own: " + look);
         int par = ShortcutBoard.presses(goal.steps);
         check(!fewer(new ArrayList<>(), par - 1, look), goal.name + " cannot be made in fewer than " + par + " presses");
      }
      if (java.awt.GraphicsEnvironment.isHeadless()) {
         return;
      }
      for (int pad = 0; pad < 3; pad++) {
         boolean pocket = pad > 0, lap = pad == 2;
         Recorder keys = new Recorder();
         String[] got = new String[5];
         SwingUtilities.invokeAndWait(() -> {
            WindowsEWindow w = new WindowsEWindow(keys, t -> { }, null, null, pocket, lap);
            button(w, "Match").doClick();
            List<ReadyList> cards = cards(w);
            ShortcutBoard board = (ShortcutBoard) touch(w).getParent();
            java.awt.Rectangle r = cards.get(0).getBounds();
            boolean on = r.x >= 0 && r.x + r.width <= board.getPreferredSize().width && r.y + r.height <= board.getPreferredSize().height
               && r.equals(board.frame(6).union(board.frame(7)));
            got[0] = cards.size() + (on ? " in place" : " off its place") + ", " + cards.get(0).getAccessibleContext().getAccessibleName();
            button(w, "Record").doClick();
            cap(w, Shortcut.EXPLORER).doClick();
            cap(w, Shortcut.LEFT).doClick();
            got[1] = cards(w).get(0).getAccessibleContext().getAccessibleName();
            cards(w).get(0).doClick();
            got[2] = cards(w).get(0).getAccessibleContext().getAccessibleName();
            button(w, "End match").doClick();
            got[3] = cards(w).size() + " cards";
            button(w, "Clear").doClick();
            got[4] = cards(w).size() + " cards";
            w.dispose();
         });
         String where = " (pad " + pad + ")";
         check(got[0].startsWith("1 in place, Goal 1 of 8, Lean left") && got[0].contains("Make it in 2 presses"), "Match shows the first goal in the last frames' place" + where + ": " + got[0]);
         check(got[1].contains("Matched in 2: the fewest!"), "E, Left matches Lean left" + where + ": " + got[1]);
         check(got[2].startsWith("Goal 2 of 8, Big behind") && got[2].contains("Make it in 3"), "a click goes on to the next goal" + where + ": " + got[2]);
         check("0 cards".equals(got[3]), "End match puts the goal away" + where + ": " + got[3]);
         check(("" + ReadyList.RECIPES.length + " cards").equals(got[4]), "the ready lists come back after Match" + where + ": " + got[4]);
         check(keys.log.isEmpty(), "Match presses nothing" + where);
      }
   }

   /**
    * Dare: with Match on, Send reads Dare and copies the plan's screen as a dare (dare- before its code), saying how few
    * presses make it; a clear desktop is no dare. A friend's dare opens Match on their screen, its keys kept back, the
    * fewest presses as its par; making it matches, a click goes on to the eight goals, and none of it presses a key.
    */
   static void dareChecks() throws Exception {
      check(Step.parse("dare-E-Left") == null, "a dare is no list, so a build without dares ignores it");
      if (java.awt.GraphicsEnvironment.isHeadless()) {
         return;
      }
      for (int pad = 0; pad < 3; pad++) {
         boolean pocket = pad > 0, lap = pad == 2;
         Recorder keys = new Recorder();
         List<String> copied = new ArrayList<>();
         String[] got = new String[7];
         SwingUtilities.invokeAndWait(() -> {
            WindowsEWindow w = new WindowsEWindow(keys, copied::add, "https://example.test/WindowsE/", Step.parse("E-Left-Right-Left"), pocket, lap);
            button(w, "Match").doClick();
            button(w, "Dare").doClick();
            got[0] = w.getTitle();
            w.dispose();
            WindowsEWindow none = new WindowsEWindow(keys, copied::add, null, Step.parse("Win-Win"), pocket, lap);
            button(none, "Match").doClick();
            button(none, "Dare").doClick();
            got[1] = none.getTitle();
            none.dispose();
            WindowsEWindow friend = new WindowsEWindow(keys, copied::add, null, null, pocket, lap);
            friend.dared(Step.parse("E-Left-Right-Left"));
            got[2] = friend.getTitle();
            got[3] = cards(friend).size() + ", " + cards(friend).get(0).getAccessibleContext().getAccessibleName();
            button(friend, "Record").doClick();
            cap(friend, Shortcut.EXPLORER).doClick();
            cap(friend, Shortcut.LEFT).doClick();
            got[4] = cards(friend).get(0).getAccessibleContext().getAccessibleName();
            cards(friend).get(0).doClick();
            got[5] = cards(friend).get(0).getAccessibleContext().getAccessibleName();
            button(friend, "End match").doClick();
            got[6] = button(friend, "Send").getText();
            friend.dispose();
         });
         String where = " (pad " + pad + ")";
         check(copied.equals(Collections.singletonList("https://example.test/WindowsE/?keys=dare-E-Left-Right-Left")), "Dare copies a dare link" + where + ": " + copied);
         check(got[0].endsWith("dare copied: the fewest is 2 presses"), "Dare says how few presses make it" + where + ": " + got[0]);
         check(got[1].contains("nothing to dare"), "a clear desktop is no dare" + where + ": " + got[1]);
         check(got[2].contains("dares you"), "a friend's dare is announced" + where + ": " + got[2]);
         check(got[3].startsWith("1, Friend's dare") && got[3].contains("Make it in 2 presses") && !got[3].contains("Right"), "the dare is Match's first goal, keys kept back" + where + ": " + got[3]);
         check(got[4].contains("Matched in 2: the fewest!"), "E, Left makes the friend's screen" + where + ": " + got[4]);
         check(got[5].startsWith("Goal 1 of 8, Lean left"), "after the dare come the eight goals" + where + ": " + got[5]);
         check("Send".equals(got[6]), "End match turns Dare back to Send" + where + ": " + got[6]);
         check(keys.log.isEmpty(), "a dare presses nothing" + where);
      }
   }

   /**
    * Tidy: the fewest presses that leave the same screen, checked against trying every shorter list on small ones;
    * with a display, on all three keyboards, a list with presses to spare offers Tidy, a click lists the shorter one in
    * its place and the offer goes, Match hides it, and none of it presses a key.
    */
   static void tidyChecks() throws Exception {
      String[][] cases = {{"Ex10-Left-Right", "Ex10"}, {"Tabx3", "Tab"}, {"E-Up-Down", "E"}, {"Ex3-D-D", "Ex3"},
         {"Ex999", "Ex40"}, {"Winx2-E", "E"}, {"E-Left-Tab-Tab-E-Right", "E-Left-E-Right"}, {"Dx2", null}, {"Ex10", null}};
      for (String[] c : cases) {
         List<Step> got = Screen.fewest(Step.parse(c[0]), ShortcutBoard.TIDY_BUDGET);
         check(c[1] == null ? got == null : got != null && Step.code(got).equals(c[1]), c[0] + " tidies to " + c[1] + ": " + (got == null ? null : Step.code(got)));
      }
      for (ReadyList.Recipe r : ReadyList.RECIPES) {
         check(Screen.fewest(r.steps, ShortcutBoard.TIDY_BUDGET) == null, "the ready list " + r.name + " has no shorter list");
      }
      for (ReadyList.Recipe r : ReadyList.GOALS) {
         check(Screen.fewest(r.steps, ShortcutBoard.TIDY_BUDGET) == null, "the goal " + r.name + " has no shorter list");
      }
      java.util.Random random = new java.util.Random(614);
      for (int t = 0; t < 400; t++) {
         List<Step> list = new ArrayList<>();
         for (int i = 1 + random.nextInt(5); i > 0; i--) {
            list.add(new Step(Shortcut.values()[random.nextInt(Shortcut.values().length)], 1));
         }
         String look = Screen.after(list).look();
         int presses = ShortcutBoard.presses(list);
         List<Step> got = Screen.fewest(list, ShortcutBoard.TIDY_BUDGET);
         if (got == null) {
            check(look.equals(new Screen().look()) || !fewer(new ArrayList<>(), presses - 1, look), Step.code(list) + " has a shorter list that Tidy missed");
         } else {
            int n = ShortcutBoard.presses(got);
            check(n < presses && Screen.after(got).look().equals(look) && !fewer(new ArrayList<>(), n - 1, look),
               Step.code(list) + " tidies to the fewest presses with the same screen: " + Step.code(got));
         }
      }
      long started = System.nanoTime();
      Screen.fewest(Step.parse("Ex6-Left-Tab-Up-Win-R-Down-Right"), ShortcutBoard.TIDY_BUDGET);
      long millis = (System.nanoTime() - started) / 1000000;
      check(millis < 1000, "a hard list gives up in time: " + millis + " ms");
      if (java.awt.GraphicsEnvironment.isHeadless()) {
         return;
      }
      for (int pad = 0; pad < 3; pad++) {
         boolean pocket = pad > 0, lap = pad == 2;
         Recorder keys = new Recorder();
         String[] got = new String[5];
         SwingUtilities.invokeAndWait(() -> {
            WindowsEWindow w = new WindowsEWindow(keys, t -> { }, null, null, pocket, lap);
            ShortcutBoard board = (ShortcutBoard) touch(w).getParent();
            javax.swing.JButton tidy = tidy(board);
            got[0] = tidy.isVisible() + "";
            button(w, "Record").doClick();
            for (Shortcut s : new Shortcut[] {Shortcut.EXPLORER, Shortcut.EXPLORER, Shortcut.TASKS, Shortcut.TASKS, Shortcut.LEFT}) {
               cap(w, s).doClick();
            }
            got[1] = tidy.isVisible() + "";
            button(w, "Done").doClick();
            java.awt.Rectangle r = tidy.getBounds();
            got[2] = tidy.isVisible() + (r.x >= 0 && r.x + r.width <= board.getPreferredSize().width && pills(w).stream().noneMatch(p -> p.getBounds().intersects(r)) ? " in place, " : " off its place, ")
               + tidy.getAccessibleContext().getAccessibleName();
            button(w, "Match").doClick();
            got[3] = tidy.isVisible() + "";
            button(w, "End match").doClick();
            tidy.doClick();
            got[4] = tidy.isVisible() + " " + pills(w).size() + " frames, " + button(w, "DO IT!!!").getAccessibleContext().getAccessibleName();
            w.dispose();
         });
         String where = " (pad " + pad + ")";
         check("false".equals(got[0]), "the opening Win+E x10 offers no Tidy" + where);
         check("false".equals(got[1]), "no Tidy while recording" + where);
         check(got[2].startsWith("true in place, Tidy the list: Win+E x2, Win+Left leaves the same screen in 3 presses instead of 5"), "E E Tab Tab Left offers Tidy" + where + ": " + got[2]);
         check("false".equals(got[3]), "Match hides Tidy" + where);
         check(got[4].startsWith("false 2 frames, DO IT!!! presses the 2 steps: Win+E x2, Win+Left. After:"), "Tidy lists the shorter list and its offer goes" + where + ": " + got[4]);
         check(keys.log.isEmpty(), "Tidy presses nothing" + where);
      }
   }

   private static javax.swing.JButton tidy(ShortcutBoard board) {
      for (java.awt.Component c : board.getComponents()) {
         if (c instanceof javax.swing.JButton && !(c instanceof KeyCap) && !(c instanceof ReadyList) && !(c instanceof StepPill)) {
            return (javax.swing.JButton) c;
         }
      }
      return null;
   }

   /** Whether some sequence of up to left more presses after these makes a screen that looks like look. */
   private static boolean fewer(List<Step> pressed, int left, String look) {
      if (Screen.after(pressed).look().equals(look)) {
         return true;
      }
      for (int i = 0; left > 0 && i < Shortcut.values().length; i++) {
         pressed.add(new Step(Shortcut.values()[i], 1));
         boolean found = fewer(pressed, left - 1, look);
         pressed.remove(pressed.size() - 1);
         if (found) {
            return true;
         }
      }
      return false;
   }

   /** Record: taps go on the list, a repeat counts the last step once more, at most 8 steps, and nothing is pressed. */
   static void recordChecks() throws Exception {
      List<Step> list = new ArrayList<>();
      for (Shortcut s : new Shortcut[] {Shortcut.EXPLORER, Shortcut.EXPLORER, Shortcut.LEFT, Shortcut.EXPLORER}) {
         list = WindowsEWindow.recorded(list, s);
      }
      check(Step.code(list).equals("Ex2-Left-E"), "taps E E Left E record Ex2-Left-E: " + Step.code(list));
      List<Step> full = Step.parse("E-Left-E-Right-E-Up-E-Down");
      check(WindowsEWindow.recorded(full, Shortcut.TASKS).size() == WindowsEWindow.MAX_STEPS, "a ninth key is not recorded");
      check(Step.code(WindowsEWindow.recorded(full, Shortcut.DOWN)).endsWith("Downx2"), "the last key still counts on a full list");
      check(WindowsEWindow.recorded(Step.parse("Ex999"), Shortcut.EXPLORER).get(0).times == Step.MOST_TIMES, "a count stops at 999");
      if (java.awt.GraphicsEnvironment.isHeadless()) {
         return;
      }
      for (boolean pocket : new boolean[] {false, true}) {
         Recorder keys = new Recorder();
         List<String> copied = new ArrayList<>();
         String[] got = new String[2];
         SwingUtilities.invokeAndWait(() -> {
            WindowsEWindow w = new WindowsEWindow(keys, copied::add, null, null, pocket);
            KeyCap e = cap(w, Shortcut.EXPLORER), right = cap(w, Shortcut.RIGHT);
            e.doClick();   // Record off: a tap only picks
            got[0] = pills(w).size() + " frames";
            button(w, "Record").doClick();
            e.doClick();
            e.doClick();
            right.doClick();
            button(w, "Send").doClick();
            button(w, "Done").doClick();
            e.doClick();
            got[1] = pills(w).size() + " frames, " + (button(w, "Record") != null ? "Record" : "no Record");
            w.dispose();
         });
         String where = " (pocket " + pocket + ")";
         check("0 frames".equals(got[0]), "a tap with Record off lists nothing" + where + ": " + got[0]);
         check(copied.equals(Collections.singletonList("Ex2-Right")), "taps while recording become the list" + where + ": " + copied);
         check("2 frames, Record".equals(got[1]), "Done stops recording" + where + ": " + got[1]);
         check(keys.log.isEmpty(), "recording presses nothing" + where);
      }
   }

   private static KeyCap cap(java.awt.Container in, Shortcut shortcut) {
      for (java.awt.Component c : in.getComponents()) {
         KeyCap k = c instanceof KeyCap && ((KeyCap) c).shortcut == shortcut ? (KeyCap) c
            : c instanceof java.awt.Container ? cap((java.awt.Container) c, shortcut) : null;
         if (k != null) {
            return k;
         }
      }
      return null;
   }

   private static List<ReadyList> cards(java.awt.Container in) {
      List<ReadyList> found = new ArrayList<>();
      for (java.awt.Component c : in.getComponents()) {
         if (c instanceof ReadyList) {
            found.add((ReadyList) c);
         } else if (c instanceof java.awt.Container) {
            found.addAll(cards((java.awt.Container) c));
         }
      }
      return found;
   }

   private static List<StepPill> pills(java.awt.Container in) {
      List<StepPill> found = new ArrayList<>();
      for (java.awt.Component c : in.getComponents()) {
         if (c instanceof StepPill) {
            found.add((StepPill) c);
         } else if (c instanceof java.awt.Container) {
            found.addAll(pills((java.awt.Container) c));
         }
      }
      return found;
   }

   /** A click at x on the pill, as the mouse makes it: pressed there, then the button's action. */
   private static void click(StepPill pill, int x) {
      click(pill, x, 8);
   }

   /** A click at x, y on the pill, as the mouse makes it. */
   private static void click(StepPill pill, int x, int y) {
      java.awt.event.MouseEvent e = new java.awt.event.MouseEvent(pill, java.awt.event.MouseEvent.MOUSE_PRESSED, 0, 0, x, y, 1, false);
      for (java.awt.event.MouseListener l : pill.getMouseListeners()) {
         l.mousePressed(e);
      }
      pill.doClick();
   }

   private static javax.swing.JButton button(java.awt.Container in, String text) {
      for (java.awt.Component c : in.getComponents()) {
         if (c instanceof javax.swing.JButton && text.equals(((javax.swing.JButton) c).getText())) {
            return (javax.swing.JButton) c;
         }
         javax.swing.JButton b = c instanceof java.awt.Container ? button((java.awt.Container) c, text) : null;
         if (b != null) {
            return b;
         }
      }
      return null;
   }

   /** The little screen: what each shortcut does to it, and the words for it. */
   private static void screenChecks() {
      Screen sides = Screen.after(WindowsEWindow.SIDE_BY_SIDE);
      check(sides.summary().equals("2 File Explorer windows: 1 on the left half, 1 on the right half."), "Side by side: " + sides.summary());
      check(says(steps(Shortcut.EXPLORER, 10), "10 File Explorer windows."), "Win+E x10");
      check(says(steps(Shortcut.EXPLORER, 1000), "40 File Explorer windows."), "Win+E stops at 40 windows, as the pretend Windows does");
      check(says(steps(Shortcut.EXPLORER, 2, Shortcut.DESKTOP, 1), "2 File Explorer windows: 2 hidden by Win+D."), "Win+D hides");
      check(says(steps(Shortcut.EXPLORER, 2, Shortcut.DESKTOP, 2), "2 File Explorer windows."), "Win+D again brings them back");
      check(says(steps(Shortcut.EXPLORER, 1, Shortcut.LEFT, 1, Shortcut.RIGHT, 1), "1 File Explorer window."), "Right from the left half puts it back");
      check(says(steps(Shortcut.EXPLORER, 1, Shortcut.UP, 1, Shortcut.DOWN, 2), "1 File Explorer window: 1 minimized."), "Down restores, then minimizes");
      check(says(steps(Shortcut.EXPLORER, 2, Shortcut.DOWN, 1, Shortcut.LEFT, 1), "2 File Explorer windows: 1 on the left half, 1 minimized."),
         "the arrows move the window in front, the next one once the first is minimized");
      check(says(steps(Shortcut.LEFT, 1), "Nothing open. The arrows found no File Explorer window to move."), "an arrow with no window");
      check(says(steps(Shortcut.START, 1, Shortcut.RUN, 1), "The Start menu open; the Run box open."), "Start and Run");
      check(says(steps(Shortcut.START, 2), "Nothing open."), "the Windows key twice closes the Start menu");
      check(says(steps(Shortcut.START, 1, Shortcut.DESKTOP, 1), "Nothing open."), "Win+D closes the Start menu");
      check(says(steps(Shortcut.TASKS, 1000001), "Task view open."), "a huge count keeps a toggle's parity");
      check(WindowsEWindow.parseCount(" 7 ") == 7 && WindowsEWindow.parseCount("-3") == 0 && WindowsEWindow.parseCount("x") == -1, "counts");
   }

   /** Steps from pairs: shortcut, times, shortcut, times... */
   private static List<Step> steps(Object... pairs) {
      List<Step> list = new ArrayList<>();
      for (int i = 0; i < pairs.length; i += 2) {
         list.add(new Step((Shortcut) pairs[i], (Integer) pairs[i + 1]));
      }
      return list;
   }

   private static boolean says(List<Step> steps, String summary) {
      String got = Screen.after(steps).summary();
      if (!got.equals(summary)) {
         System.out.println(WindowsEWindow.labels(steps) + " says: " + got);
      }
      return got.equals(summary);
   }

   /** Presses shortcut count times (stopping after stopAfter presses, unless -1) and returns the log. */
   private static String run(Shortcut shortcut, int count, int stopAfter) throws Exception {
      return run(Collections.singletonList(new Step(shortcut, count)), stopAfter);
   }

   /** Presses the steps (stopping after stopAfter presses, unless -1) and returns the log. */
   private static String run(List<Step> steps, int stopAfter) throws Exception {
      String what = WindowsEWindow.labels(steps);
      Recorder keys = new Recorder();
      CountDownLatch done = new CountDownLatch(1);
      int[] doneCalls = {0};
      WindowsEPresser[] presser = new WindowsEPresser[1];
      SwingUtilities.invokeAndWait(() -> {
         presser[0] = new WindowsEPresser(keys, steps, n -> {
            if (n == stopAfter) {
               SwingUtilities.invokeLater(() -> presser[0].stop());
            }
         }, () -> {
            doneCalls[0]++;
            done.countDown();
         });
         presser[0].start();
      });
      check(done.await(5, TimeUnit.SECONDS), what + " finishes");
      Thread.sleep(250);   // a stray timer tick would show up here
      check(doneCalls[0] == 1, what + " calls onDone once");
      String[] log = new String[1];
      SwingUtilities.invokeAndWait(() -> log[0] = String.join(" ", keys.log));
      return log[0];
   }

   private static String list(String... keys) {
      return String.join(" ", keys);
   }

   private static void check(boolean ok, String what) {
      if (!ok) {
         throw new AssertionError("failed: " + what);
      }
   }
}
