package rubikscube;

import java.awt.KeyEventDispatcher;
import java.awt.event.KeyEvent;
import javax.swing.JTextField;

/**
 * Global keys: W/A/S/D turn the selected square, Z/H/R/N/P/E are the level keys (E replays a solve), T turns Teach me on or off (1 to 7 then practice that step), G the
 * Patterns card (1 to 7 pick a pattern, M makes it, Backspace goes back to the list), C paints the cube to match a real one, K opens the speed timer (Space then holds, starts and stops it), V switches between the 3D cube and the flat net, X turns the 3D cube's mirrors off or on, L Shapes (a mark on each color) and the arrow keys turn the 3D cube to look around. Typing in the Mix fields is left alone.
 */
public final class MoveKeyDispatcher implements KeyEventDispatcher {
   private CubeFrame frame = null;

   public MoveKeyDispatcher(CubeFrame frame) {
      this.frame = frame;
   }

   @Override
   public final boolean dispatchKeyEvent(KeyEvent event) {
      if (!(event.getComponent() instanceof JTextField) && this.frame.timerKey(event.getID(), event.getKeyCode())) {
         // The timer's key: not also a press of the focused button.
         return true;
      }
      if (event.getID() == KeyEvent.KEY_PRESSED && !(event.getComponent() instanceof JTextField)) {
         int keyCode = event.getKeyCode();
         if (keyCode == KeyEvent.VK_W) {
            this.frame.applyUserMove("w");
         } else if (keyCode == KeyEvent.VK_A) {
            this.frame.applyUserMove("a");
         } else if (keyCode == KeyEvent.VK_S) {
            this.frame.applyUserMove("s");
         } else if (keyCode == KeyEvent.VK_D) {
            this.frame.applyUserMove("d");
         } else if (keyCode == KeyEvent.VK_Z) {
            this.frame.levelKey('z');
         } else if (keyCode == KeyEvent.VK_H) {
            this.frame.levelKey('h');
         } else if (keyCode == KeyEvent.VK_R) {
            this.frame.levelKey('r');
         } else if (keyCode == KeyEvent.VK_N) {
            this.frame.levelKey('n');
         } else if (keyCode == KeyEvent.VK_P) {
            this.frame.levelKey('p');
         } else if (keyCode == KeyEvent.VK_E) {
            this.frame.levelKey('e');
         } else if (keyCode == KeyEvent.VK_F) {
            this.frame.levelKey('f');
         } else if (keyCode == KeyEvent.VK_T) {
            this.frame.toggleCoach();
         } else if (keyCode == KeyEvent.VK_G) {
            this.frame.togglePatterns();
         } else if (keyCode >= KeyEvent.VK_1 && keyCode <= KeyEvent.VK_7) {
            this.frame.pickPattern(keyCode - KeyEvent.VK_1);
         } else if (keyCode == KeyEvent.VK_M) {
            this.frame.patternKey('m');
         } else if (keyCode == KeyEvent.VK_BACK_SPACE) {
            this.frame.patternKey('\b');
         } else if (keyCode == KeyEvent.VK_C) {
            this.frame.togglePaint();
         } else if (keyCode == KeyEvent.VK_K) {
            this.frame.toggleTimer();
         } else if (keyCode == KeyEvent.VK_V) {
            this.frame.toggleView();
         } else if (keyCode == KeyEvent.VK_X) {
            this.frame.toggleMirrors();
         } else if (keyCode == KeyEvent.VK_L) {
            this.frame.toggleShapes();
         } else if (keyCode == KeyEvent.VK_LEFT) {
            this.frame.orbit(-1, 0);
         } else if (keyCode == KeyEvent.VK_RIGHT) {
            this.frame.orbit(1, 0);
         } else if (keyCode == KeyEvent.VK_UP) {
            this.frame.orbit(0, -1);
         } else if (keyCode == KeyEvent.VK_DOWN) {
            this.frame.orbit(0, 1);
         }
      }

      return false;
   }
}
