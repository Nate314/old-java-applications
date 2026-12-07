package rubikscube;

import java.awt.Component;
import java.awt.Dimension;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JPanel;

/**
 * Self-check for the phone layout: on screens narrower than 600 px the window takes the screen's width, fits its
 * height, and in both views every control lies inside the window, clear of the others and of the cube; the desktop
 * window is unchanged. On landscape screens too short for it (a laptop's browser) the window fits the screen, the cube
 * takes its height at the left and the same controls stand clear of it at the right. Needs a display (it makes the window without showing it). Run with java -ea.
 */
public class LayoutCheck {
   public static void main(String[] args) throws Exception {
      CubeFrame desk = new CubeFrame(new Dimension(1920, 1080));
      check(desk.getWidth() == 550 && desk.getHeight() == 700, "desktop window is 550x700");
      check(findButton(desk, "Teach me").getBounds().equals(new Rectangle(12, 10, 116, 28)), "desktop Teach me where it was");
      desk.dispose();
      for (int[] screen : new int[][]{{360, 640}, {390, 700}, {412, 800}, {599, 900}}) {
         CubeFrame frame = new CubeFrame(new Dimension(screen[0], screen[1]));
         String name = screen[0] + "x" + screen[1];
         check(frame.getWidth() == screen[0], name + ": window as wide as the screen, not " + frame.getWidth());
         check(frame.getHeight() <= Math.max(640, screen[1]), name + ": window fits the screen's height, not " + frame.getHeight());
         for (int pass = 0; pass < 2; pass++) {
            checkLayout(frame, name + (pass == 0 ? ", 3D" : ", net"), true);
            frame.toggleView();
         }
         checkTimerPad(frame, name);
         frame.dispose();
      }
      for (int[] screen : new int[][]{{900, 560}, {1024, 480}, {1366, 650}, {760, 700}, {1920, 739}}) {
         CubeFrame frame = new CubeFrame(new Dimension(screen[0], screen[1]));
         String name = screen[0] + "x" + screen[1];
         check(frame.getWidth() <= screen[0] && frame.getHeight() == Math.min(720, screen[1]), name + ": window fits the screen, not " + frame.getWidth() + "x" + frame.getHeight());
         for (int pass = 0; pass < 2; pass++) {
            checkLayout(frame, name + (pass == 0 ? ", 3D" : ", net"), false);
            frame.toggleView();
         }
         Rectangle cube = cubeOf(frame);
         check(cube.height == frame.getHeight() - 40 && cube.width >= 360, name + ": the cube takes the height at the left, " + cube);
         check(findButton(frame, "Solve").getX() > cube.width, name + ": the controls stand right of the cube");
         frame.dispose();
      }
      // A phone on its side: the window is the whole screen, the cube takes its height and the controls fit beside it.
      for (int[] screen : new int[][]{{640, 360}, {800, 366}, {844, 390}, {932, 430}}) {
         CubeFrame frame = new CubeFrame(new Dimension(screen[0], screen[1]));
         String name = screen[0] + "x" + screen[1];
         check(frame.getWidth() == screen[0] && frame.getHeight() == screen[1], name + ": window is the screen, not " + frame.getWidth() + "x" + frame.getHeight());
         for (int pass = 0; pass < 2; pass++) {
            checkLayout(frame, name + (pass == 0 ? ", 3D" : ", net"), false);
            frame.toggleView();
         }
         Rectangle cube = cubeOf(frame);
         check(cube.height == screen[1] && cube.width == screen[0] - CubeFrame.CONTROLS, name + ": the cube takes the height at the left, " + cube);
         check(findButton(frame, "Solve").getX() > cube.width, name + ": the controls stand right of the cube");
         check(helpOf(frame).contains("Hint shows") && !helpOf(frame).contains("Keys:"), name + ": the help speaks of fingers, not keys");
         checkTimerPad(frame, name);
         frame.dispose();
      }
      check(helpOf(new CubeFrame(new Dimension(1920, 1080))).contains("Keys:"), "the desktop help still lists the keys");
      check(new CubeFrame(new Dimension(1366, 768)).getHeight() == 700, "a screen tall enough keeps the desktop window");
      check(CardPaint.forFingers("Retry (R) or Next (N) for another go.").equals("Retry or Next for another go."), "phone words drop keys");
      check(CardPaint.forFingers("turn it back (or Undo, Z). ").equals("turn it back (or Undo). "), "phone words drop Z");
      CubeFrame deskTimer = new CubeFrame(new Dimension(1920, 1080));
      deskTimer.toggleTimer();
      deskTimer.timerKey(java.awt.event.KeyEvent.KEY_PRESSED, java.awt.event.KeyEvent.VK_SPACE);
      check(timerOf(deskTimer).getHeight() == 294, "the desktop's Timer card stays a card while Space is held");
      deskTimer.dispose();
      System.out.println("LayoutCheck passed.");
      System.exit(0);
   }

   /**
    * A phone's Timer: held (or running), the card becomes one big pad over all the controls, beside or under the
    * cube and inside the window, topmost so a tap anywhere on it is the timer's; let go early, it is a card again.
    */
   private static void checkTimerPad(CubeFrame frame, String name) {
      frame.toggleTimer();
      Component card = timerOf(frame);
      Rectangle small = card.getBounds();
      frame.timerKey(java.awt.event.KeyEvent.KEY_PRESSED, java.awt.event.KeyEvent.VK_SPACE);
      Rectangle pad = card.getBounds();
      check(card.getParent().getComponentZOrder(card) == 0, name + ": the timer pad lies over every control");
      check(pad.contains(findButton(frame, "Solve").getBounds()) && pad.contains(small), name + ": the held timer covers the controls, " + pad);
      check(!pad.intersects(cubeOf(frame)), name + ": the timer pad leaves the cube clear, " + pad);
      check(pad.x + pad.width <= frame.getWidth() && pad.y + pad.height <= frame.getHeight(), name + ": the timer pad inside the window, " + pad);
      frame.timerKey(java.awt.event.KeyEvent.KEY_RELEASED, java.awt.event.KeyEvent.VK_SPACE);
      check(card.getBounds().equals(small), name + ": a short hold leaves the card as it was");
      frame.toggleTimer();
   }

   private static Component timerOf(CubeFrame frame) {
      for (Component c : ((JPanel) frame.getContentPane().getComponent(0)).getComponents()) {
         if (c instanceof TimerPanel) {
            return c;
         }
      }
      throw new AssertionError("no timer");
   }

   private static Rectangle cubeOf(CubeFrame frame) {
      for (Component c : ((JPanel) frame.getContentPane().getComponent(0)).getComponents()) {
         if (c instanceof CubeView3D) {
            return c.getBounds();
         }
      }
      throw new AssertionError("no cube");
   }

   /** The help under the message (the label that says what turns: a row, column or ring). */
   private static String helpOf(CubeFrame frame) {
      for (Component c : ((JPanel) frame.getContentPane().getComponent(0)).getComponents()) {
         if (c instanceof javax.swing.JLabel && ((javax.swing.JLabel) c).getText().contains("row, column or ring")) {
            return ((javax.swing.JLabel) c).getText();
         }
      }
      throw new AssertionError("no help");
   }

   private static void checkLayout(CubeFrame frame, String what, boolean phone) {
      JPanel panel = (JPanel) frame.getContentPane().getComponent(0);
      // The window's content: its size less a title bar's worth (about 40 px tall and 16 px wide on the desktop).
      // A phone's window (narrower than 600 px or shorter than 480) has no borders here and is all content.
      boolean whole = frame.getWidth() < CubeFrame.NARROW || frame.getHeight() < CubeFrame.SIDE_BELOW;
      Rectangle window = new Rectangle(0, 0, frame.getWidth() - (whole ? 0 : 16), frame.getHeight() - (whole ? 0 : 40));
      Rectangle cube = null;
      List<Component> shown = new ArrayList<>();
      for (Component c : panel.getComponents()) {
         if (!c.isVisible() || c.getWidth() == 0) {
            continue;
         }
         check(window.contains(c.getBounds()), what + ": " + c + " inside the window");
         if (c instanceof CubeView3D) {
            cube = c.getBounds();
         } else {
            shown.add(c);
         }
      }
      check(shown.size() > 20, what + ": controls show");
      int bottom = 0;
      for (int i = 0; i < shown.size(); i++) {
         Rectangle a = shown.get(i).getBounds();
         for (int j = i + 1; j < shown.size(); j++) {
            check(!a.intersects(shown.get(j).getBounds()), what + ": " + shown.get(i) + " overlaps " + shown.get(j));
         }
         bottom = Math.max(bottom, a.y + a.height);
         // Over the cube only the row of buttons at the top.
         if (cube != null && a.y > 40) {
            check(!a.intersects(cube), what + ": " + shown.get(i) + " clear of the cube");
         }
      }
      check(!phone || window.height - bottom < 40, what + ": no empty strip at the bottom (" + (window.height - bottom) + " px)");
   }

   private static javax.swing.JButton findButton(CubeFrame frame, String text) {
      for (Component c : ((JPanel) frame.getContentPane().getComponent(0)).getComponents()) {
         if (c instanceof javax.swing.JButton && text.equals(((javax.swing.JButton) c).getText())) {
            return (javax.swing.JButton) c;
         }
      }
      throw new AssertionError("no " + text + " button");
   }

   private static void check(boolean ok, String what) {
      if (!ok) {
         throw new AssertionError(what);
      }
   }
}
