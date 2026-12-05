package clock;

import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.awt.event.MouseMotionListener;
import javax.swing.JPanel;

/**
 * The window's content: a strip of five tabs (Clock, Timer, Stopwatch, Focus, World) over the chosen tab and a line of help.
 * It routes the mouse and keys to that tab and saves the state after each change.
 */
public final class ClockPanel extends JPanel implements MouseListener, MouseMotionListener {
   private static final String[] MODES = {ClockState.CLOCK, ClockState.TIMER, ClockState.STOPWATCH, ClockState.FOCUS, ClockState.WORLD};
   private static final Color NIGHT_TEXT = new Color(200, 205, 230);

   private final Main clock;
   private final Tab[] tabs;
   private Rectangle[] tabBoxes;
   private Tab pressed;
   private final KeyListener keys = new KeyAdapter() {
      @Override
      public void keyReleased(KeyEvent event) {
         ClockPanel.this.keyReleased(event.getKeyCode());
      }
   };

   public ClockPanel(Main clock) {
      this.clock = clock;
      this.tabs = new Tab[]{new ClockFace(clock), new TimerView(clock), new StopwatchView(clock), new FocusView(clock), new WorldView(clock)};
      this.addMouseListener(this);
      this.addMouseMotionListener(this);
      this.setFocusable(true);
   }

   KeyListener keys() {
      return this.keys;
   }

   private int current() {
      for (int i = 0; i < MODES.length; i++) {
         if (MODES[i].equals(this.clock.state.mode)) {
            return i;
         }
      }
      return 0;
   }

   void show(String mode) {
      this.clock.state.mode = mode;
   }

   /** Opens the World tab on a friend's call. */
   void openCall(Call call) {
      ((WorldView) this.tabs[4]).open(call);
      this.show(ClockState.WORLD);
      this.changed();
   }

   /** The tab strip, the tab and the help line, laid out for the panel's size. */
   @Override
   public final void paint(Graphics graphics) {
      Graphics2D g2 = (Graphics2D)graphics;
      g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
      long now = System.currentTimeMillis();
      int current = this.current();
      // The Clock tab is a bedside clock: through the night before the alarm the window darkens, then dawns.
      ClockFace face = current == 0 ? (ClockFace)this.tabs[0] : null;
      Color sky = face == null ? Ui.BACKGROUND : face.sky(now);
      g2.setColor(sky);
      g2.fillRect(0, 0, this.getWidth(), this.getHeight());
      int pad = Math.max(4, Math.min(this.getWidth(), this.getHeight()) / 40);
      int stripHeight = Math.max(24, Math.min(40, this.getHeight() / 11));
      int hintHeight = Math.max(12, Math.min(18, this.getHeight() / 26));

      // On a phone the tabs sit at the bottom, under the thumbs (and tall enough for one when it is upright), with the
      // help line over them.
      boolean thumbs = this.clock.phone;
      boolean upright = thumbs && this.getHeight() > this.getWidth();
      if (upright) {
         stripHeight = 48;
      }
      this.tabBoxes = Ui.row(new Rectangle(pad, thumbs ? this.getHeight() - pad - stripHeight : pad, this.getWidth() - 2 * pad, stripHeight), MODES.length, pad / 2);
      for (int i = 0; i < this.tabs.length; i++) {
         Ui.button(g2, this.tabBoxes[i], this.tabs[i].label(now), i == current);
      }

      Tab tab = this.tabs[current];
      int top = thumbs ? pad : pad * 2 + stripHeight;
      int hintTop = this.getHeight() - pad - hintHeight - (thumbs ? stripHeight + pad : 0);
      Rectangle area = new Rectangle(pad, top, this.getWidth() - 2 * pad, hintTop - pad - top);
      tab.paint(g2, area, now);

      int dim = face == null ? 0 : face.dim(now);
      if (dim > 0) {
         g2.setColor(new Color(0, 0, 0, dim));
         g2.fillRect(0, 0, this.getWidth(), this.getHeight());
      }
      // The help line, over the night's dimming so it says how to light the clock up: teal on the cyan, black on dawn's light sky, pale on a dark one.
      g2.setColor(sky == Ui.BACKGROUND ? Ui.FAINT : sky.getRed() + sky.getGreen() + sky.getBlue() > 380 ? Ui.INK : NIGHT_TEXT);
      String hint = tab.hint();
      Ui.center(g2, hint, Ui.fit(g2, Ui.LABELS, hint, this.getWidth() - 2 * pad, hintHeight, hintHeight),
            new Rectangle(pad, hintTop, this.getWidth() - 2 * pad, hintHeight));
   }

   private void changed() {
      this.clock.state.save();
      this.clock.refresh();
   }

   @Override
   public final void mousePressed(MouseEvent event) {
      this.requestFocusInWindow();
      int x = event.getX();
      int y = event.getY();
      Rectangle box = Ui.hit(this.tabBoxes, x, y);
      if (box != null) {
         this.show(MODES[Ui.indexOf(this.tabBoxes, box)]);
         this.pressed = null;
         this.changed();
         return;
      }
      this.pressed = this.tabs[this.current()];
      this.pressed.press(x, y, event.getButton() == MouseEvent.BUTTON3, System.currentTimeMillis());
      this.clock.refresh();
   }

   @Override
   public final void mouseDragged(MouseEvent event) {
      if (this.pressed != null) {
         this.pressed.drag(event.getX(), event.getY(), System.currentTimeMillis());
         this.clock.refresh();
      }
   }

   @Override
   public final void mouseReleased(MouseEvent event) {
      if (this.pressed != null) {
         this.pressed.release(event.getX(), event.getY(), System.currentTimeMillis());
         this.pressed = null;
         this.changed();
      }
   }

   @Override
   public final void mouseClicked(MouseEvent event) {
   }

   @Override
   public final void mouseMoved(MouseEvent event) {
   }

   @Override
   public final void mouseEntered(MouseEvent event) {
   }

   @Override
   public final void mouseExited(MouseEvent event) {
   }

   /** 1 to 5 (or C T S F W) pick a tab; other keys go to the tab. */
   private void keyReleased(int keyCode) {
      int pick = keyCode == KeyEvent.VK_1 || keyCode == KeyEvent.VK_C ? 0
            : keyCode == KeyEvent.VK_2 || keyCode == KeyEvent.VK_T ? 1
            : keyCode == KeyEvent.VK_3 || keyCode == KeyEvent.VK_S ? 2
            : keyCode == KeyEvent.VK_4 || keyCode == KeyEvent.VK_F ? 3
            : keyCode == KeyEvent.VK_5 || keyCode == KeyEvent.VK_W ? 4 : -1;
      if (pick >= 0) {
         this.show(MODES[pick]);
         this.changed();
      } else if (this.tabs[this.current()].key(keyCode, System.currentTimeMillis())) {
         this.changed();
      }
   }
}
