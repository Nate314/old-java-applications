package windowse;

import java.awt.Cursor;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/**
 * Laid over the little monitor's screen, so the screen itself takes a finger or the mouse: a tap opens one more File
 * Explorer window (Win+E), the Start button is the Windows key and the far right of the taskbar Win+D, and a swipe
 * moves the window in front as the arrow that way does (Win+Left, Right, Up, Down). Each goes on the list as its keys.
 * While a swipe is held the monitor shows where it would leave the screen; swiping back under 6 px calls it off.
 */
final class ScreenTouch extends javax.swing.JPanel {
   /** A press that moves less than this is a tap, as on a frame. */
   static final int SLOP = 6;
   static final String SAYS = "Tap or swipe this screen to list the keys that do it: a tap opens a File Explorer window (Win+E),"
      + " a swipe moves the window in front (Win+Left, Right, Up, Down), the Start button is Win and the far right of the taskbar Win+D";
   private Point downAt;
   private boolean swiped;

   ScreenTouch(ShortcutBoard board) {
      super(null);
      this.setOpaque(false);   // the board draws the monitor under it
      this.setToolTipText(SAYS);
      this.getAccessibleContext().setAccessibleName(SAYS);
      this.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
      MouseAdapter touch = new MouseAdapter() {
         @Override
         public void mousePressed(MouseEvent event) {
            ScreenTouch.this.downAt = event.getPoint();
            ScreenTouch.this.swiped = false;
         }

         @Override
         public void mouseDragged(MouseEvent event) {
            Shortcut s = ScreenTouch.this.at(board, event);
            if (s != null && (ScreenTouch.this.swiped || swipe(s))) {
               ScreenTouch.this.swiped = true;
               board.swipe(swipe(s) ? s : null);
            }
         }

         @Override
         public void mouseReleased(MouseEvent event) {
            Shortcut s = ScreenTouch.this.at(board, event);
            ScreenTouch.this.downAt = null;
            if (s != null && (swipe(s) || !ScreenTouch.this.swiped)) {
               board.act(s);
            } else if (ScreenTouch.this.swiped) {
               board.swipe(null);   // swiped back: called off
            }
         }
      };
      this.addMouseListener(touch);
      this.addMouseMotionListener(touch);
   }

   /** What the press so far would do on the monitor's screen, or null when there is no press. */
   private Shortcut at(ShortcutBoard board, MouseEvent event) {
      return this.downAt == null ? null
         : gesture(board.touched(), this.getWidth(), this.getHeight(), this.downAt.x, this.downAt.y, event.getX(), event.getY());
   }

   private static boolean swipe(Shortcut s) {
      return s == Shortcut.LEFT || s == Shortcut.RIGHT || s == Shortcut.UP || s == Shortcut.DOWN;
   }

   /** The shortcut a press at x0, y0 let go at x1, y1 stands for, on a screen w by h drawn from screen. */
   static Shortcut gesture(Screen screen, int w, int h, int x0, int y0, int x1, int y1) {
      int dx = x1 - x0, dy = y1 - y0;
      if (Math.max(Math.abs(dx), Math.abs(dy)) >= SLOP) {
         return Math.abs(dx) > Math.abs(dy) ? (dx < 0 ? Shortcut.LEFT : Shortcut.RIGHT) : dy < 0 ? Shortcut.UP : Shortcut.DOWN;
      }
      if (y0 >= h * 3 / 4) {   // the taskbar, with a finger's room above it
         Rectangle start = MiniScreen.startButton(screen, w, h);
         if (Math.abs(x0 - start.x - start.width / 2) <= Math.max(start.width, 12)) {
            return Shortcut.START;
         }
         if (x0 >= w - w / 8) {
            return Shortcut.DESKTOP;
         }
      }
      return Shortcut.EXPLORER;
   }
}
