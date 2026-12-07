package test;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import javax.swing.JButton;
import javax.swing.Timer;

/**
 * The key tucked into the side of the screen: dragged partly off the left or right edge, the window folds into this
 * slim tab there, the edge of a keycap with the logo on it, so it is out of the way of the window it presses keys on.
 * Pointing at it a moment, a click or a tap brings the key out until the pointer leaves it; Space or Enter brings it
 * out for good.
 */
final class EdgeTab extends JButton {
   /** The tab's width at the small size. */
   static final int WIDTH = 22;
   /** How long the pointer rests on the tab before the key comes out, so a pointer passing by does not pull it. */
   static final int PEEK_MS = 250;
   static final String NAME = "Show the Windows key";

   /** -1 tucked into the left edge, 1 into the right. */
   int side = 1;
   /** Brings the key out (set by the window). */
   Runnable peek = () -> { };
   /** Brings the key out for good (Space or Enter: the keyboard cannot tuck it again, so it does not go back). */
   Runnable untuck = () -> { };
   private boolean hover;
   private final Timer peekSoon;

   EdgeTab() {
      this.peekSoon = new Timer(PEEK_MS, e -> this.peek.run());
      this.peekSoon.setRepeats(false);
      this.setFocusPainted(false);
      this.setBorderPainted(false);
      this.setContentAreaFilled(false);
      this.setToolTipText("Windows key: point here or click to bring it out");
      this.getAccessibleContext().setAccessibleName(NAME);
      this.addMouseListener(new MouseAdapter() {
         @Override
         public void mousePressed(MouseEvent e) {
            EdgeTab.this.peekSoon.stop();
            EdgeTab.this.peek.run();
         }

         @Override
         public void mouseEntered(MouseEvent e) {
            EdgeTab.this.hover = true;
            EdgeTab.this.peekSoon.restart();
            EdgeTab.this.repaint();
         }

         @Override
         public void mouseExited(MouseEvent e) {
            EdgeTab.this.hover = false;
            EdgeTab.this.peekSoon.stop();
            EdgeTab.this.repaint();
         }
      });
      this.addKeyListener(new KeyAdapter() {
         @Override
         public void keyReleased(KeyEvent e) {
            if (e.getKeyCode() == KeyEvent.VK_SPACE || e.getKeyCode() == KeyEvent.VK_ENTER) {
               EdgeTab.this.untuck.run();
            }
         }
      });
   }

   /**
    * Which edge a window let go of at x, w wide, is tucked into on a screen that wide: -1 the left, 1 the right,
    * 0 neither (it lies wholly on the screen).
    */
   static int side(int x, int w, int screenWidth) {
      return x < 0 ? -1 : x + w > screenWidth ? 1 : 0;
   }

   @Override
   protected void paintComponent(Graphics graphics) {
      Graphics2D g = (Graphics2D) graphics;
      g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      int w = this.getWidth();
      int h = this.getHeight();
      double s = w / (double) WIDTH;
      g.setColor(WindowsKey.BACK);
      g.fillRect(0, 0, w, h);
      // The cap runs on past the screen's edge, so only its rounded inner side shows, as if the key were behind it.
      int over = (int) Math.round(16 * s);
      int pad = (int) Math.round(3 * s);
      int x = this.side > 0 ? pad : -over;
      WindowsKey.drawCap(g, x, pad, w - pad + over, h - 2 * pad, (int) Math.round(12 * s), (int) Math.round(4 * s),
         WindowsKey.FACE, WindowsKey.SIDE, 0, this.hover ? 0.8 : 0.35);
      // The logo's four panes, small, and under them a chevron pointing out onto the screen.
      int pane = Math.max(2, (int) Math.round(4 * s));
      int gap = Math.max(1, (int) Math.round(s));
      int cx = this.side > 0 ? pad + (w - pad) / 2 : (w - pad) / 2;
      int cy = h / 2 - pane - gap;
      g.setColor(this.hover ? Color.WHITE : WindowsKey.ACCENT_TEXT);
      for (int p = 0; p < 4; p++) {
         g.fillRect(cx - pane - gap / 2 + p % 2 * (pane + gap), cy - pane + p / 2 * (pane + gap), pane, pane);
      }
      int c = Math.max(2, (int) Math.round(3 * s));
      int cyc = cy + 2 * pane + 4 * gap + c;
      g.setStroke(new BasicStroke((float) Math.max(1.5, 1.5 * s), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
      int tip = -this.side * c;
      g.drawLine(cx - tip / 2, cyc - c, cx + tip / 2, cyc);
      g.drawLine(cx + tip / 2, cyc, cx - tip / 2, cyc + c);
      if (this.isFocusOwner()) {
         g.setColor(Color.WHITE);
         g.drawRect(1, 1, w - 3, h - 3);
      }
   }
}
