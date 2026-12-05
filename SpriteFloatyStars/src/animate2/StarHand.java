package animate2;

import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/**
 * The mouse (or a finger) on an animation window's stars: rest to nudge them, hold to pull them in, let go to fling.
 * In Orbits a press on a sun drags the sun instead, and a right click on one takes it away. In Sky writing with
 * Draw on, a drag draws a line for the stars to line up along.
 */
final class StarHand extends MouseAdapter {
   private final StarField field;
   /** The press landed on one of the buttons along the bottom: its drag and release are not the stars'. */
   private boolean onDock;

   StarHand(StarField field) {
      this.field = field;
      field.addMouseListener(this);
      field.addMouseMotionListener(this);
   }

   private Orbits orbits() {
      return this.field.mode() == StarField.ORBITS ? this.field.orbits() : null;
   }

   /** Sky writing with Draw on: the pointer draws. */
   private SkyWriting pen() {
      return this.field.mode() == StarField.SKY_WRITING && this.field.skyWriting().drawing() ? this.field.skyWriting() : null;
   }

   @Override
   public void mousePressed(MouseEvent e) {
      int key = this.field.dockKeyAt(e.getX(), e.getY());
      this.onDock = key >= 0;
      if (this.onDock) {
         this.field.key(key);
         return;
      }
      if (this.pen() != null) {
         this.field.pointer(e.getX(), e.getY(), true);
         this.pen().startStroke(e.getX(), e.getY());
         return;
      }
      Orbits orbits = this.orbits();
      if (orbits != null && e.getButton() == MouseEvent.BUTTON3) {
         orbits.removeAt(e.getX(), e.getY());
         return;
      }
      this.field.pointer(e.getX(), e.getY(), true);
      if (orbits == null || !orbits.grab(e.getX(), e.getY())) {
         this.field.startPull(e.getX(), e.getY());
      }
   }

   @Override
   public void mouseReleased(MouseEvent e) {
      if (this.onDock) {
         this.onDock = false;
         return;
      }
      if (this.pen() != null) {
         this.pen().endStroke();
         return;
      }
      Orbits orbits = this.orbits();
      if (orbits != null && orbits.holding()) {
         orbits.dragTo(e.getX(), e.getY());
         orbits.drop();
         return;
      }
      this.field.release(e.getX(), e.getY());
   }

   @Override
   public void mouseDragged(MouseEvent e) {
      this.field.pointer(e.getX(), e.getY(), true);
      Orbits orbits = this.orbits();
      if (orbits != null && !this.onDock) {
         orbits.dragTo(e.getX(), e.getY());
      }
      if (this.pen() != null && !this.onDock) {
         this.pen().drawTo(e.getX(), e.getY());
      }
   }

   @Override
   public void mouseMoved(MouseEvent e) {
      this.field.pointer(e.getX(), e.getY(), true);
   }

   @Override
   public void mouseEntered(MouseEvent e) {
      this.field.pointer(e.getX(), e.getY(), true);
   }

   @Override
   public void mouseExited(MouseEvent e) {
      this.field.pointer(e.getX(), e.getY(), false);
   }
}
