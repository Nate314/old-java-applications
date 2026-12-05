package windowse;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.MouseMotionAdapter;
import java.util.function.IntConsumer;
import javax.swing.JButton;

/**
 * One step of the list, as a frame of a storyboard: a tiny screen as it is after this step, the step's keys under it,
 * and an x in its corner. Pointing at it (or Space on it) shows that screen on the little monitor too, its x (or
 * Delete on it) takes it off the list. Dragged (or Ctrl+Left and Ctrl+Right on it), it moves along the list. Its - and +
 * in the bottom corners (or Down and Up on it) turn its count down or up.
 */
final class StepPill extends JButton {
   static final Font FONT = new Font("SansSerif", Font.BOLD, 11);
   /** The frame's height: its screen, then its label. */
   static final int HEIGHT = 66;
   /** The x's corner: a press this far from the top right corner takes the step off (24 px, a finger's minimum). */
   static final int CROSS_W = 24;
   private static final Color EDGE = new Color(170, 176, 190);
   private static final Color INK = new Color(28, 32, 40);
   private static final Color CROSS = new Color(120, 126, 140);
   private static final Color PEEK = new Color(222, 236, 252);
   /** How far the pointer goes before a press on a frame is a drag, not a click. */
   private static final int SLOP = 6;

   final int index;
   private final String text;
   private final int times;
   /** The screen after this step, from a clear desktop. */
   private Screen after;
   private boolean lit;
   private boolean peeked;
   /** The press began on the x: the click takes the step off instead of showing it. */
   private boolean onCross;
   /** The press began on the - (-1) or the + (1) corner: the click turns the count instead of showing the step. */
   private int onTurn;
   /** This press became a drag: the click it ends with neither shows the step nor takes it off. */
   private boolean dragged;
   private java.awt.Point downAt = new java.awt.Point();

   /** onPeek: the screen after this step is wanted (-1: no longer); onRemove: take it off. */
   StepPill(int index, int of, Step step, Screen after, IntConsumer onPeek, IntConsumer onRemove, ShortcutBoard board) {
      this.index = index;
      this.text = text(step);
      this.times = step.times;
      this.after = after;
      this.setText("");
      this.setFocusPainted(false);
      this.setBorderPainted(false);
      this.setContentAreaFilled(false);
      this.setToolTipText("Step " + (index + 1) + " of " + of + ": point at it to see the screen after it, drag it to move it, - and + turn its count; its x takes it off");
      this.getAccessibleContext().setAccessibleName("Step " + (index + 1) + " of " + of + ", " + step.label()
         + ". Space shows the screen after it, Up and Down turn its count, Ctrl+Left and Ctrl+Right move it, Delete takes it off the list");
      this.addActionListener(event -> {
         if (this.dragged) {
            return;   // the drop already moved it
         }
         if (this.onCross) {
            onRemove.accept(index);
         } else if (this.onTurn != 0) {
            board.recount(index, this.onTurn);
         } else {
            onPeek.accept(index);
         }
         this.onCross = false;
      });
      this.addMouseListener(new MouseAdapter() {
         @Override
         public void mousePressed(MouseEvent event) {
            StepPill.this.onCross = event.getX() >= StepPill.this.getWidth() - CROSS_W && event.getY() < CROSS_W;
            boolean low = event.getY() >= StepPill.this.getHeight() - CROSS_W;   // the - and + corners are 24 px too
            StepPill.this.onTurn = !low ? 0 : event.getX() < CROSS_W ? -1 : event.getX() >= StepPill.this.getWidth() - CROSS_W ? 1 : 0;
            StepPill.this.dragged = false;
            StepPill.this.downAt = event.getPoint();
            board.edit(index);   // pocket pads: the step bar turns to this step
         }

         @Override
         public void mouseReleased(MouseEvent event) {
            if (StepPill.this.dragged) {
               board.drop(StepPill.this);
            }
         }

         @Override
         public void mouseEntered(MouseEvent event) {
            onPeek.accept(index);
         }

         @Override
         public void mouseExited(MouseEvent event) {
            onPeek.accept(-1);
         }
      });
      this.addMouseMotionListener(new MouseMotionAdapter() {
         @Override
         public void mouseDragged(MouseEvent event) {
            if (StepPill.this.dragged || event.getPoint().distance(StepPill.this.downAt) >= SLOP) {
               StepPill.this.dragged = true;
               board.drag(StepPill.this, new java.awt.Point(StepPill.this.getX() + event.getX(), StepPill.this.getY() + event.getY()),
                  StepPill.this.downAt);
            }
         }
      });
      this.addFocusListener(new java.awt.event.FocusAdapter() {
         @Override
         public void focusLost(java.awt.event.FocusEvent event) {
            java.awt.Component to = event.getOppositeComponent();
            if (!event.isTemporary() && to != null && !(to instanceof StepPill) && !(to instanceof ShortcutBoard.BarButton)) {
               board.edit(-1);   // the keyboard went to a key or a button: the head is the picked key's again
            }
         }
      });
      this.addKeyListener(new KeyAdapter() {
         @Override
         public void keyPressed(KeyEvent event) {
            int code = event.getKeyCode();
            if (event.isControlDown() && (code == KeyEvent.VK_LEFT || code == KeyEvent.VK_RIGHT)) {
               board.nudge(index, code == KeyEvent.VK_LEFT ? -1 : 1);
            } else if (!event.isControlDown() && (code == KeyEvent.VK_UP || code == KeyEvent.VK_DOWN)) {
               board.recount(index, code == KeyEvent.VK_UP ? 1 : -1);
            } else if (event.getKeyCode() == KeyEvent.VK_DELETE || event.getKeyCode() == KeyEvent.VK_BACK_SPACE) {
               onRemove.accept(index);
            }
         }
      });
   }

   /** What the frame says under its screen: "E x3", "Left" ("Win" alone stays), so every label fits a frame. */
   static String text(Step step) {
      return step.label().replace("Win+", "");
   }

   /** The screen after this step where it would land while a frame is dragged. */
   void showAfter(Screen after) {
      if (this.after != after) {
         this.after = after;
         this.repaint();
      }
   }

   boolean lit() {
      return this.lit;
   }

   /** Lit: being pressed; peeked: its screen is on the little monitor. */
   void show(boolean lit, boolean peeked) {
      if (this.lit != lit || this.peeked != peeked) {
         this.lit = lit;
         this.peeked = peeked;
         this.repaint();
      }
   }

   /** A - or + button 14 px round at x, y, faint when the count can go no further that way. */
   private void turn(Graphics2D g, int x, int y, boolean can, boolean plus) {
      int d = 14;
      g.setColor(this.lit ? KeyCap.ACCENT : Color.WHITE);
      g.fillOval(x, y, d, d);
      g.setColor(!can ? EDGE : this.peeked ? KeyCap.ACCENT : CROSS);
      g.drawOval(x, y, d - 1, d - 1);
      int c = d / 2;
      g.drawLine(x + c - 3, y + c, x + c + 3, y + c);
      if (plus) {
         g.drawLine(x + c, y + c - 3, x + c, y + c + 3);
      }
   }

   @Override
   protected void paintComponent(Graphics graphics) {
      Graphics2D g = (Graphics2D) graphics;
      g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
      int w = this.getWidth();
      int h = this.getHeight();
      g.setColor(this.lit ? KeyCap.ACCENT : this.peeked ? PEEK : Color.WHITE);
      g.fillRoundRect(0, 0, w, h, 12, 12);
      g.setColor(this.lit || this.peeked ? KeyCap.ACCENT : EDGE);
      g.drawRoundRect(0, 0, w - 1, h - 1, 12, 12);
      if (this.isFocusOwner()) {
         g.drawRoundRect(2, 2, w - 5, h - 5, 10, 10);
      }
      MiniScreen.paint(g, this.after, 4, 4, w - 8, h - 24);
      g.setFont(FONT);
      FontMetrics fm = g.getFontMetrics();
      g.setColor(this.lit ? Color.WHITE : INK);
      g.drawString(this.text, (w - fm.stringWidth(this.text)) / 2, h - 7);
      if (this.isEnabled()) {   // no x while the list is being pressed
         int d = 16;
         int bx = w - d - 3;
         int by = 3;
         g.setColor(Color.WHITE);
         g.fillOval(bx, by, d, d);
         g.setColor(this.peeked ? KeyCap.ACCENT : CROSS);
         g.drawOval(bx, by, d - 1, d - 1);
         int cx = bx + d / 2;
         int cy = by + d / 2;
         g.drawLine(cx - 3, cy - 3, cx + 3, cy + 3);
         g.drawLine(cx - 3, cy + 3, cx + 3, cy - 3);
         this.turn(g, 3, h - 17, this.times > 1, false);
         this.turn(g, w - 17, h - 17, this.times < Step.MOST_TIMES, true);
      }
   }
}
