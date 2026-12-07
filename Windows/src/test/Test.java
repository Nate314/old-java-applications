package test;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Robot;
import java.awt.Toolkit;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.util.function.Supplier;

/**
 * Presses the Windows key once, as it always has, and then, instead of quitting, leaves a Windows key on the screen:
 * a small window that stays on top without taking the keyboard, so the key works on whatever window is in front.
 */
public class Test {
   static final String TITLE = "Windows key";
   static final int WIDTH = 116;
   static final int HEIGHT = 138;
   private static final Color BAR = new Color(36, 38, 46);
   static final String SHOW_SHORTCUTS = "Show shortcuts";
   static final String HIDE_SHORTCUTS = "Hide shortcuts";
   static final String KEY_SIZE = "Key size: ";
   static final String NAME = " Windows";
   static final String LET_GO_TUCK = " Tuck in";
   /** How long the key stays out of its side after the pointer leaves it. */
   static final int TUCK_BACK_MS = 1500;
   /** The dock a phone gets: at most this wide, the key this wide at its left, under a strip this tall. */
   static final int DOCK_WIDTH = 420;
   static final int DOCK_KEY = 144;
   static final int DOCK_STRIP = 32;
   /** Four rows of keys at least 44 px tall: E and D, R and Tab, the arrows, Practice, Show me, Scan to press and the backlight. */
   static final int DOCK_HEIGHT = 240;
   /** The room the dock leaves under it, for the taskbar. */
   static final int DOCK_TASKBAR = 48;

   public static void main(String[] args) throws Exception {
      Robot robot = new Robot();
      robot.keyPress(KeyEvent.VK_WINDOWS);
      robot.keyRelease(KeyEvent.VK_WINDOWS);
      Thread.sleep(100L);
      SwingUtilities.invokeLater(() -> open(new WindowsKey.Keys() {
         @Override
         public void press(int keyCode) {
            robot.keyPress(keyCode);
         }

         @Override
         public void release(int keyCode) {
            robot.keyRelease(keyCode);
         }
      }, Placement.FILE).setVisible(true));
   }

   /**
    * A button in the strip, drawn by hand so it is as narrow as its sign on the desktop too (a JButton's margins
    * would push the name out of the strip).
    */
   private static JButton stripButton(Supplier<String> sign) {
      JButton button = new JButton() {
         @Override
         protected void paintComponent(Graphics g) {
            g.setColor(BAR);
            g.fillRect(0, 0, this.getWidth(), this.getHeight());
            g.setColor(new Color(236, 239, 244));
            // The sign grows with the strip, which grows with the key's size.
            g.setFont(new Font("SansSerif", Font.BOLD, Math.round(13f * this.getHeight() / 24)));
            String s = sign.get();
            FontMetrics m = g.getFontMetrics();
            g.drawString(s, (this.getWidth() - m.stringWidth(s)) / 2, (this.getHeight() + m.getAscent()) / 2 - 2);
            if (this.isFocusOwner()) {
               g.drawRect(2, 3, this.getWidth() - 5, this.getHeight() - 7);
            }
         }
      };
      button.setPreferredSize(new Dimension(22, 24));
      button.setContentAreaFilled(false);
      button.setBorderPainted(false);
      button.setFocusPainted(false);
      return button;
   }

   /**
    * The key's window, not yet shown: where the user left it, at the size they picked and with the shelf as it was
    * (from that file, which every move, resize and shelf change rewrites), or else small at the lower right of the
    * screen above the taskbar.
    */
   static JFrame open(WindowsKey.Keys keys, File file) {
      return open(keys, file, Toolkit.getDefaultToolkit().getScreenSize());
   }

   /**
    * A phone's screen, upright or on its side: there the small window is a spot too small for a finger, so the key
    * and its shortcuts are a dock at the bottom of the screen, a piece of keyboard with every key a finger wide.
    */
   static boolean dock(int screenWidth, int screenHeight) {
      return screenWidth < 600 || screenHeight < 420;
   }

   /** As {@link #open(WindowsKey.Keys, File)}, on a screen of that size. */
   static JFrame open(WindowsKey.Keys keys, File file, Dimension screen) {
      JFrame frame = new JFrame(TITLE);
      // After the first component: in the browser, that is what puts the saved files in place.
      Placement place = Placement.load(file);
      WindowsKey.light(place.light);
      boolean dock = dock(screen.width, screen.height);
      // A finger does not hover, and the dock has no switch for it.
      java.util.function.BooleanSupplier hover = () -> place.hover && !dock;
      WindowsKey key = new WindowsKey(keys, hover);
      JPanel grip = new JPanel(new BorderLayout());
      JLabel name = new JLabel(NAME);
      name.setToolTipText("Drag to move. Let go partly off the left or right side to tuck it in there.");
      JButton close = stripButton(() -> "×");
      grip.setBackground(BAR);
      name.setForeground(new Color(170, 176, 190));
      name.setFont(new Font("SansSerif", Font.PLAIN, 11));
      close.setToolTipText("Close the Windows key");
      close.getAccessibleContext().setAccessibleName("Close the Windows key");
      close.addActionListener(e -> {
         key.setDown(false);
         System.exit(0);
      });
      ShortcutShelf shelf = new ShortcutShelf(keys, hover, () -> {
         place.hover = !place.hover;
         key.repaint();
         // Every move rewrites the place, so the rest of it is current.
         place.save(file);
      }, key);
      shelf.setDock(dock);
      shelf.setScanning(place.scan);
      shelf.scanChanged = () -> {
         place.scan = shelf.scanning();
         place.save(file);
      };
      shelf.lightChanged = () -> {
         place.light = WindowsKey.light;
         place.save(file);
         frame.repaint();
      };
      shelf.setVisible(place.shelf);
      if (!place.slid) {
         key.teach(WindowsKey.LESSON_WAIT);
      }
      key.slid = () -> {
         if (!place.slid) {
            place.slid = true;
            place.save(file);
         }
      };
      JButton more = stripButton(() -> shelf.isVisible() ? "▾" : "▴");
      more.setToolTipText("Shortcuts");
      more.getAccessibleContext().setAccessibleName(place.shelf ? HIDE_SHORTCUTS : SHOW_SHORTCUTS);
      // The size it is, S, M or L (a + here read as "Windows +", a chord); a click goes to the next, L back to S.
      JButton size = stripButton(() -> Placement.SIZE_NAMES[place.size].substring(0, 1));
      Runnable nameSize = () -> {
         String now = Placement.SIZE_NAMES[place.size];
         String next = Placement.SIZE_NAMES[(place.size + 1) % Placement.SCALES.length];
         size.setToolTipText("Key size: " + now + ". Click for " + next);
         size.getAccessibleContext().setAccessibleName(KEY_SIZE + now + ", click for " + next);
      };
      nameSize.run();
      JButton[] signs = dock ? new JButton[] {more, close} : new JButton[] {size, more, close};
      JPanel top = new JPanel(new BorderLayout());
      // Tucked into a side (place.tuck), the window is this tab there until it is brought out (out[0]).
      EdgeTab tab = new EdgeTab();
      boolean[] out = {false};
      // Sizes everything for the scale picked and puts the window back on the screen, its bottom right corner kept.
      Runnable fit = () -> {
         if (dock) {
            // The dock has one size and one place: across the bottom, above the taskbar; without its shortcuts, the key alone.
            int w = shelf.isVisible() ? Math.min(screen.width, DOCK_WIDTH) : DOCK_KEY;
            grip.setPreferredSize(new Dimension(w, DOCK_STRIP));
            for (JButton b : signs) {
               b.setPreferredSize(new Dimension(44, DOCK_STRIP));
               b.repaint();
            }
            name.setFont(new Font("SansSerif", Font.PLAIN, 13));
            key.setPreferredSize(new Dimension(DOCK_KEY, DOCK_HEIGHT - DOCK_STRIP));
            frame.setBounds(screen.width - w, Math.max(0, screen.height - DOCK_TASKBAR - DOCK_HEIGHT), w, DOCK_HEIGHT);
            frame.validate();
            frame.repaint();
            return;
         }
         double s = place.scale();
         boolean tucked = place.tuck != 0 && !out[0];
         top.setVisible(!tucked);
         key.setVisible(!tucked);
         tab.setVisible(tucked);
         if (tucked) {
            tab.side = place.tuck;
            int tw = (int) Math.round(EdgeTab.WIDTH * s);
            int th = (int) Math.round((HEIGHT - 24) * s);
            tab.setPreferredSize(new Dimension(tw, th));
            frame.setBounds(place.tuck < 0 ? 0 : screen.width - tw,
               Math.max(0, Math.min(frame.getY() + frame.getHeight(), screen.height) - th), tw, th);
            frame.validate();
            frame.repaint();
            return;
         }
         int w = (int) Math.round(WIDTH * s);
         int h = (int) Math.round((shelf.isVisible() ? HEIGHT + ShortcutShelf.HEIGHT : HEIGHT) * s);
         grip.setPreferredSize(new Dimension(w, (int) Math.round(24 * s)));
         for (JButton b : signs) {
            b.setPreferredSize(new Dimension((int) Math.round(22 * s), (int) Math.round(24 * s)));
            // Their signs change with the shelf and the size, and the shim repaints a button only when asked.
            b.repaint();
         }
         name.setFont(new Font("SansSerif", Font.PLAIN, (int) Math.round(11 * s)));
         shelf.setPreferredSize(new Dimension(w, (int) Math.round(ShortcutShelf.HEIGHT * s)));
         // Brought out of a side, it lies against that side.
         int x = place.tuck < 0 ? 0 : place.tuck > 0 ? screen.width - w
            : Math.max(0, Math.min(frame.getX() + frame.getWidth() - w, screen.width - w));
         int y = Math.max(0, Math.min(frame.getY() + frame.getHeight(), screen.height) - h);
         frame.setBounds(x, y, w, h);
         frame.validate();
         frame.repaint();
      };
      Runnable keep = () -> {
         if (!dock) {
            // The dock's place is not one the user picked: the small key keeps its own for a bigger screen.
            place.x = frame.getX();
            place.bottom = frame.getY() + frame.getHeight();
         }
         place.shelf = shelf.isVisible();
         place.save(file);
      };
      more.addActionListener(e -> {
         boolean show = !shelf.isVisible();
         shelf.setVisible(show);
         more.getAccessibleContext().setAccessibleName(show ? HIDE_SHORTCUTS : SHOW_SHORTCUTS);
         // The shelf opens upward, so the key stays where it was, above the taskbar.
         fit.run();
         keep.run();
      });
      size.addActionListener(e -> {
         place.size = (place.size + 1) % Placement.SCALES.length;
         nameSize.run();
         fit.run();
         keep.run();
      });
      JPanel buttons = new JPanel(new BorderLayout());
      buttons.setBackground(BAR);
      if (!dock) {
         buttons.add(size, BorderLayout.WEST);
      }
      buttons.add(more, BorderLayout.CENTER);
      buttons.add(close, BorderLayout.EAST);
      grip.add(name, BorderLayout.CENTER);
      grip.add(buttons, BorderLayout.EAST);
      top.add(grip, BorderLayout.NORTH);
      top.add(shelf, BorderLayout.CENTER);
      boolean[] dragging = {false};
      // Brought out of its side, the key goes back in a moment after the pointer leaves it (or a tap, which leaves at once).
      Timer back = new Timer(TUCK_BACK_MS, e -> {
         if (dragging[0] || key.isDown()) {
            ((Timer) e.getSource()).restart();
         } else if (place.tuck != 0 && out[0]) {
            out[0] = false;
            fit.run();
         }
      });
      back.setRepeats(false);
      tab.peek = () -> {
         out[0] = true;
         fit.run();
         back.restart();
      };
      tab.untuck = () -> {
         place.tuck = 0;
         fit.run();
         keep.run();
         key.requestFocusInWindow();
      };
      tab.setVisible(false);
      MouseAdapter stay = new MouseAdapter() {
         @Override
         public void mouseEntered(MouseEvent e) {
            back.stop();
         }

         @Override
         public void mouseExited(MouseEvent e) {
            if (place.tuck != 0 && out[0]) {
               back.restart();
            }
         }
      };
      for (java.awt.Component c : new java.awt.Component[] {grip, name, key, shelf, size, more, close}) {
         c.addMouseListener(stay);
      }
      // No title bar, so the strip above the key moves the window; let go partly off a side, it tucks into it.
      MouseAdapter drag = new MouseAdapter() {
         private int x;
         private int y;
         private boolean moved;

         @Override
         public void mousePressed(MouseEvent e) {
            this.x = e.getX();
            this.y = e.getY();
            this.moved = false;
            dragging[0] = true;
         }

         @Override
         public void mouseDragged(MouseEvent e) {
            this.moved = true;
            frame.setLocation(frame.getX() + e.getX() - this.x, frame.getY() + e.getY() - this.y);
            // Says what letting go here will do, so tucking is found by doing it.
            name.setText(EdgeTab.side(frame.getX(), frame.getWidth(), screen.width) != 0 ? LET_GO_TUCK : NAME);
         }

         @Override
         public void mouseReleased(MouseEvent e) {
            dragging[0] = false;
            if (this.moved) {
               place.tuck = EdgeTab.side(frame.getX(), frame.getWidth(), screen.width);
               out[0] = false;
               name.setText(NAME);
            }
            // Dropped partly off the top or bottom, it comes back whole; then it is remembered there.
            fit.run();
            keep.run();
         }
      };
      frame.setUndecorated(true);
      frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
      if (dock) {
         // The key at the left, where a keyboard has it, its shortcuts beside it; a dock is not dragged.
         frame.add(grip, BorderLayout.NORTH);
         frame.add(key, BorderLayout.WEST);
         frame.add(shelf, BorderLayout.CENTER);
      } else {
         grip.addMouseListener(drag);
         grip.addMouseMotionListener(drag);
         name.addMouseListener(drag);
         name.addMouseMotionListener(drag);
         frame.add(top, BorderLayout.NORTH);
         frame.add(key, BorderLayout.CENTER);
         frame.add(tab, BorderLayout.EAST);
      }
      frame.setAlwaysOnTop(true);
      // An on-screen key must not take the keyboard from the window it presses keys on.
      frame.setFocusableWindowState(false);
      // shortcut: 64 px is a guess at the taskbar's height; GraphicsEnvironment's usable bounds would be exact on the desktop.
      // An empty window at the bottom right corner it will have; fit grows it from there, onto the screen.
      frame.setBounds(place.x >= 0 ? place.x + (int) Math.round(WIDTH * place.scale()) : screen.width - 24,
         place.bottom >= 0 ? place.bottom : screen.height - 64, 0, 0);
      fit.run();
      return frame;
   }
}
