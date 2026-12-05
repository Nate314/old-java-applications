package test;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.BooleanSupplier;
import javax.swing.JButton;

/**
 * The shortcuts the Windows key makes, as a shelf of keys to click: each one presses Win+that key. Holding the key
 * and typing a letter needs a keyboard, so this is how a touch screen or a mouse alone gets File Explorer, the
 * desktop, Run and task view, and the four snaps. With the keyboard focus (in the browser, by Tab), the arrow keys
 * pick a shortcut and Space or Enter presses it. The last row turns hover to press ({@link Dwell}) on and off for
 * the shelf and the key alike.
 */
final class ShortcutShelf extends JButton {
   private static final int[] CODES = {KeyEvent.VK_E, KeyEvent.VK_D, KeyEvent.VK_R, KeyEvent.VK_TAB,
      KeyEvent.VK_LEFT, KeyEvent.VK_UP, KeyEvent.VK_RIGHT, KeyEvent.VK_DOWN};
   private static final String[] CAPS = {"E", "D", "R", "Tab", "←", "↑", "→", "↓"};
   private static final String[] NAMES = {"File Explorer", "Desktop", "Run", "Task view",
      "Snap left", "Fill the screen", "Snap right", "Restore or minimize"};
   /** The rows of one shortcut each; the arrows share the last row. */
   private static final int ROWS = 4;
   /** The row after the arrows, which turns hover to press on and off; it comes after the shortcuts. */
   static final int HOVER_ROW = CODES.length;
   static final String HOVER_NAME = "Hover to press";
   /**
    * The row after hover to press: practice. The shelf hides what each shortcut does and asks for one by name, so the
    * shortcuts are learned by heart and the keyboard's own Windows key can do them. It presses nothing while it asks.
    */
   static final int PRACTICE_ROW = HOVER_ROW + 1;
   static final String PRACTICE_NAME = "Practice";
   /** How long a right answer, a wrong one and the score at the end show before the next. */
   static final int RIGHT_MS = 700;
   static final int WRONG_MS = 1600;
   static final int DONE_MS = 2600;
   /**
    * The row after practice: show me. The shelf presses each shortcut for real, one every TOUR_MS, lit and named as it
    * goes, so what each one does is seen happening before it is learned: File Explorer opens, is snapped left and back,
    * fills the screen and comes back, task view opens and closes, the desktop shows and the windows come back, and
    * last the Run box opens, ready for a name. Each pair undoes itself, so the screen ends as it began, plus that File Explorer and the Run box.
    */
   static final int TOUR_ROW = PRACTICE_ROW + 1;
   static final String TOUR_NAME = "Show me";
   static final int TOUR_MS = 1800;
   /** The shortcuts the tour presses, in order (indexes into CODES), and what the row says for each. */
   static final int[] TOUR = {0, 4, 6, 5, 7, 3, 3, 1, 1, 2};
   static final String[] TOUR_SAID = {"File Explorer opens", "Snap left", "Snap back", "Fill the screen", "Restore",
      "Task view", "Task view closes", "Desktop", "Windows back", "Run: type a name"};
   /**
    * The last row: scan to press, for someone who can work one switch (a single button that clicks) but not point.
    * With it on, the key and then each shortcut light in turn, SCAN_MS each, and a click anywhere on the key or the
    * shelf presses the one lit. The row itself comes last in the turn, so the switch can turn it off.
    */
   static final int SCAN_ROW = TOUR_ROW + 1;
   static final String SCAN_NAME = "Scan to press";
   static final int SCAN_MS = 1500;
   /** What the scan lights besides the shelf's rows: the big key, or nothing (scan off, or the shelf folded away). */
   static final int SCAN_KEY = -2;
   static final int SCAN_NONE = -1;
   /**
    * The row after scan to press: the backlight. Each click lights every cap of the window in the next of
    * {@link WindowsKey#LIGHT_NAMES}, as a keyboard's light key does; it presses nothing.
    */
   static final int LIGHT_ROW = SCAN_ROW + 1;
   static final String LIGHT_NAME = "Backlight";
   /** A press on the shelf that the scan takes, to press what it has lit. */
   private static final int SCAN_TAKEN = -3;
   private static final String TIP = "Click a shortcut for Win+that key";
   private static final int PAD = 4;
   private static final int ROW = 26;
   /** The arrows' row is taller: each arrow shows a little screen with the window where that snap puts it. */
   private static final int ARROW_ROW = ROW + 14;
   static final int HEIGHT = 2 * PAD + (ROWS + 5) * ROW + ARROW_ROW;
   private static final Color FACE = new Color(48, 51, 61);
   private static final Color HOVER = new Color(66, 70, 82);
   private static final Color TEXT = new Color(236, 239, 244);
   private static final Color DIM = new Color(170, 176, 190);
   private static final Color RIGHT = new Color(120, 220, 140);

   private final WindowsKey.Keys keys;
   private final BooleanSupplier dwellOn;
   private final Runnable toggleDwell;
   private final Dwell dwell;
   /** The big key, which shows each chord the shelf makes and, held, lights the shelf's keys; null for none. */
   private final WindowsKey key;
   /** The shortcut under the pointer, the one the mouse button holds, and the one the arrow keys picked; -1 for none. */
   private int hover = -1;
   private int held = -1;
   private int picked;
   /** On a phone (Test.dock): every row a keycap a finger wide, two rows of two, the four arrows, Practice, Show me, Scan to press and the backlight side by side; no hover row. */
   private boolean dock;
   private static final int DOCK_GAP = 6;
   /** Practice: the shortcuts still to ask, the one asked first (null when not practicing); those missed once; how many were right first time. */
   private java.util.List<Integer> quiz;
   private final java.util.Set<Integer> missed = new java.util.HashSet<>();
   private int firstTry;
   /** What the last answer said ("Yes: Win+R"), the shortcut it lights (the right one), and whether it was right; null for none. */
   private String said;
   private int saidCap = -1;
   private boolean saidRight;
   private final javax.swing.Timer after = new javax.swing.Timer(RIGHT_MS, e -> this.next());
   /** Scan to press: on or off, and how far round its turn it is (0 the key, then each shortcut, then its own row). */
   private boolean scanning;
   private int scanStep;
   private final javax.swing.Timer scanTick = new javax.swing.Timer(SCAN_MS, e -> this.scanNext());
   /** Show me: the step of TOUR pressed last, or -1 when it is not showing. */
   private int tourStep = -1;
   private final javax.swing.Timer tourTick = new javax.swing.Timer(TOUR_MS, e -> this.tourNext());
   /** Told when scan to press is turned on or off from its row, so it is kept. */
   Runnable scanChanged = () -> { };
   /** Told when the backlight is changed from its row, so it is kept and the rest of the window relit. */
   Runnable lightChanged = () -> { };

   ShortcutShelf(WindowsKey.Keys keys) {
      this(keys, () -> false, () -> { });
   }

   ShortcutShelf(WindowsKey.Keys keys, BooleanSupplier dwellOn, Runnable toggleDwell) {
      this(keys, dwellOn, toggleDwell, null);
   }

   ShortcutShelf(WindowsKey.Keys keys, BooleanSupplier dwellOn, Runnable toggleDwell, WindowsKey key) {
      this.keys = keys;
      this.key = key;
      if (key != null) {
         key.heldChanged = () -> {
            // The key's own hand takes over from the tour.
            if (key.isDown()) {
               this.tour(false);
            }
            this.repaint();
         };
         key.scanning = () -> this.scanned() != SCAN_NONE;
         key.scanLit = () -> this.scanned() == SCAN_KEY;
         key.scanPress = this::scanPress;
      }
      this.dwellOn = dwellOn;
      this.toggleDwell = toggleDwell;
      this.dwell = new Dwell(this, dwellOn, this::press);
      this.after.setRepeats(false);
      this.setFocusPainted(false);
      this.setBorderPainted(false);
      this.setContentAreaFilled(false);
      this.setPreferredSize(new Dimension(Test.WIDTH, HEIGHT));
      this.setToolTipText(TIP);
      this.name();
      MouseAdapter mouse = new MouseAdapter() {
         @Override
         public void mousePressed(MouseEvent e) {
            if (e.getButton() == MouseEvent.BUTTON1) {
               int i = ShortcutShelf.this.at(e.getX(), e.getY());
               // Scanning, a click anywhere presses what is lit; only its own row is still pressed where it is, to turn it off.
               ShortcutShelf.this.held = ShortcutShelf.this.scanned() != SCAN_NONE && i != SCAN_ROW ? SCAN_TAKEN : i;
               ShortcutShelf.this.dwell.clicked();
               ShortcutShelf.this.repaint();
            }
         }

         @Override
         public void mouseReleased(MouseEvent e) {
            if (e.getButton() == MouseEvent.BUTTON1) {
               int i = ShortcutShelf.this.held;
               ShortcutShelf.this.held = -1;
               if (i == SCAN_TAKEN) {
                  ShortcutShelf.this.scanPress();
               }
               // Letting go off the shortcut it pressed calls it off, as with any button.
               if (i >= 0 && i == ShortcutShelf.this.at(e.getX(), e.getY())) {
                  ShortcutShelf.this.press(i);
               }
               ShortcutShelf.this.repaint();
            }
         }

         @Override
         public void mouseMoved(MouseEvent e) {
            ShortcutShelf.this.hoverAt(e.getX(), e.getY());
         }

         @Override
         public void mouseDragged(MouseEvent e) {
            ShortcutShelf.this.hoverAt(e.getX(), e.getY());
         }

         @Override
         public void mouseExited(MouseEvent e) {
            ShortcutShelf.this.hoverAt(-1, -1);
         }
      };
      this.addMouseListener(mouse);
      this.addMouseMotionListener(mouse);
      this.addKeyListener(new KeyAdapter() {
         @Override
         public void keyPressed(KeyEvent e) {
            int code = e.getKeyCode();
            if (code == KeyEvent.VK_DOWN || code == KeyEvent.VK_RIGHT) {
               ShortcutShelf.this.pick(1);
            } else if (code == KeyEvent.VK_UP || code == KeyEvent.VK_LEFT) {
               ShortcutShelf.this.pick(-1);
            }
         }

         @Override
         public void keyReleased(KeyEvent e) {
            if (e.getKeyCode() == KeyEvent.VK_SPACE || e.getKeyCode() == KeyEvent.VK_ENTER) {
               ShortcutShelf.this.press(ShortcutShelf.this.picked);
            }
         }
      });
   }

   void setDock(boolean dock) {
      this.dock = dock;
   }

   static int count() {
      return CODES.length;
   }

   static int code(int i) {
      return CODES[i];
   }

   static String cap(int i) {
      return CAPS[i];
   }

   /** Win+the i-th shortcut: the Windows key goes down, the key is tapped, the Windows key comes up; with the big key already down (locked), only the key. */
   void send(int i) {
      boolean held = this.keyHeld();
      if (!held) {
         this.keys.press(WindowsKey.WIN);
      }
      this.keys.press(CODES[i]);
      this.keys.release(CODES[i]);
      if (!held) {
         this.keys.release(WindowsKey.WIN);
      }
      if (this.key != null) {
         this.key.echo("Win+" + CAPS[i], i >= ROWS ? CODES[i] : 0);
      }
   }

   /** Whether the big key is held, so that every key on the shelf is one a key typed now would add to it. */
   boolean keyHeld() {
      return this.key != null && this.key.isDown();
   }

   /** A row pressed: Win+its key (while practicing, an answer instead), hover to press or scan to press turned on or off, or practice. */
   void press(int i) {
      if (i == LIGHT_ROW) {
         WindowsKey.light(WindowsKey.light + 1);
         this.name();
         this.scanRepaint();
         this.lightChanged.run();
      } else if (i == SCAN_ROW) {
         this.setScanning(!this.scanning);
         this.scanChanged.run();
      } else if (i == TOUR_ROW) {
         this.tour(this.tourStep < 0);
      } else if (i == PRACTICE_ROW) {
         this.tour(false);
         this.practice(this.quiz == null);
      } else if (this.quiz != null && i < HOVER_ROW) {
         this.answer(i);
      } else if (i == HOVER_ROW) {
         this.toggleDwell.run();
         this.name();
         this.repaint();
      } else {
         // A shortcut pressed by hand ends the tour: the hand has taken over.
         this.tour(false);
         this.send(i);
      }
   }

   /** Starts show me at its first step (stopping practice), or stops it. */
   void tour(boolean on) {
      this.tourTick.stop();
      this.tourStep = -1;
      if (on) {
         this.practice(false);
         this.tourTick.setDelay(TOUR_MS);
         this.tourTick.start();
         this.tourNext();
      }
      this.name();
      this.repaint();
   }

   /** The tour's next shortcut pressed, lit and named; after the last has been read, the tour ends. Folded away, it stops. */
   void tourNext() {
      if (this.tourStep + 1 >= TOUR.length || !this.isVisible()) {
         this.tour(false);
         return;
      }
      this.tourStep++;
      this.send(TOUR[this.tourStep]);
      if (this.tourStep == TOUR.length - 1) {
         // The last, the Run box, stays named a while: it waits for a name to be typed.
         this.tourTick.setDelay(TOUR_MS * 2);
      }
      this.name();
      this.repaint();
   }

   /** The step of the tour showing, or -1. */
   int touring() {
      return this.tourStep;
   }

   Dwell dwell() {
      return this.dwell;
   }

   /** Turns scan to press on, its turn starting at the key, or off. */
   void setScanning(boolean on) {
      this.scanning = on;
      this.scanStep = 0;
      if (on) {
         this.scanTick.restart();
      } else {
         this.scanTick.stop();
      }
      this.name();
      this.scanRepaint();
   }

   boolean scanning() {
      return this.scanning;
   }

   /** What the scan has lit: SCAN_KEY, a row, or SCAN_NONE (off, or the shelf folded away, when the key works as ever). */
   int scanned() {
      if (!this.scanning || !this.isVisible()) {
         return SCAN_NONE;
      }
      return this.scanStep == 0 ? SCAN_KEY : this.scanStep <= CODES.length ? this.scanStep - 1 : SCAN_ROW;
   }

   /** The scan's next step: the key, E, D, R, Tab, the four arrows, its own row, and round again. */
   void scanNext() {
      this.scanStep = (this.scanStep + 1) % (CODES.length + 2);
      this.scanRepaint();
   }

   /** The switch was pressed: what is lit is pressed (the key tapped for Start), and the turn starts again at the key. */
   void scanPress() {
      int i = this.scanned();
      if (i == SCAN_NONE) {
         return;
      }
      this.scanStep = 0;
      this.scanTick.restart();
      if (i == SCAN_KEY) {
         this.key.tap();
      } else {
         this.press(i);
      }
      this.scanRepaint();
   }

   private void scanRepaint() {
      this.repaint();
      if (this.key != null) {
         this.key.repaint();
      }
   }

   /** Starts practice, every shortcut asked once in a shuffled order, or stops it. */
   void practice(boolean on) {
      this.after.stop();
      this.said = null;
      this.saidCap = -1;
      this.quiz = null;
      if (on) {
         this.quiz = new java.util.ArrayList<>();
         for (int i = 0; i < CODES.length; i++) {
            this.quiz.add(i);
         }
         java.util.Collections.shuffle(this.quiz);
         this.missed.clear();
         this.firstTry = 0;
      }
      this.name();
      this.repaint();
   }

   /** The shortcut practice asks for now, or -1 (not practicing, or the score is showing). */
   int asked() {
      return this.quiz == null || this.quiz.isEmpty() ? -1 : this.quiz.get(0);
   }

   String said() {
      return this.said;
   }

   /**
    * A shortcut picked in practice: the one asked is done (and counted if it was never missed); another shows which
    * key was asked for, lit, and the one asked comes back after the rest. After the last, the score.
    */
   void answer(int i) {
      if (this.said != null) {
         // A quick hand need not wait for the last answer to fade: that one ends now and this one answers the next.
         this.next();
      }
      int q = this.asked();
      if (q < 0) {
         return;
      }
      this.quiz.remove(0);
      this.saidRight = i == q;
      this.saidCap = q;
      if (this.saidRight) {
         this.firstTry += this.missed.contains(q) ? 0 : 1;
         this.said = this.quiz.isEmpty() ? this.firstTry + " of " + CODES.length + " first time" : "Yes: Win+" + CAPS[q];
      } else {
         this.missed.add(q);
         this.quiz.add(q);
         this.said = "No: it is Win+" + CAPS[q];
      }
      this.after.setInitialDelay(this.quiz.isEmpty() ? DONE_MS : this.saidRight ? RIGHT_MS : WRONG_MS);
      this.after.restart();
      this.name();
      this.repaint();
   }

   /** The last answer has been read: on to the next one asked, or, after the score, the names back. */
   void next() {
      this.after.stop();
      if (this.quiz != null && this.quiz.isEmpty()) {
         this.practice(false);
         return;
      }
      this.said = null;
      this.saidCap = -1;
      this.name();
      this.repaint();
   }

   boolean practicing() {
      return this.quiz != null;
   }

   /** How much bigger than the small key's shelf this one is (the window's size picks it). */
   double scale() {
      return this.getWidth() > 0 && !this.dock ? this.getWidth() / (double) Test.WIDTH : 1;
   }

   /**
    * Where the i-th shortcut is drawn, at the small size (see {@link #scale}): a whole row for the first four, a
    * quarter of the last row for an arrow.
    */
   Rectangle rect(int i) {
      if (this.dock) {
         if (i == HOVER_ROW) {
            return new Rectangle();
         }
         // Two rows of two, the four arrows, then Practice, Show me, Scan to press and the backlight.
         int w = this.getWidth() - 2 * DOCK_GAP;
         int row = (this.getHeight() - 5 * DOCK_GAP) / 4;
         int cell = i < ROWS ? (w - DOCK_GAP) / 2 : (w - 3 * DOCK_GAP) / 4;
         int column = i < ROWS ? i % 2 : i > HOVER_ROW ? i - PRACTICE_ROW : i - ROWS;
         int line = i < ROWS ? i / 2 : i < HOVER_ROW ? 2 : 3;
         return new Rectangle(DOCK_GAP + column * (cell + DOCK_GAP), DOCK_GAP + line * (row + DOCK_GAP), cell, row);
      }
      int w = (int) Math.round(this.getWidth() / this.scale()) - 2 * PAD;
      if (i < ROWS || i >= HOVER_ROW) {
         return new Rectangle(PAD, PAD + (i < ROWS ? i * ROW : (i - HOVER_ROW + ROWS) * ROW + ARROW_ROW), w, ROW - 3);
      }
      int cap = (w - 3 * PAD) / 4;
      return new Rectangle(PAD + (i - ROWS) * (cap + PAD), PAD + ROWS * ROW + 2, cap, ARROW_ROW - 5);
   }

   /** The shortcut at (x, y) on the screen, or -1. */
   int at(int x, int y) {
      double s = this.scale();
      for (int i = 0; i <= LIGHT_ROW; i++) {
         if (this.rect(i).contains((int) (x / s), (int) (y / s))) {
            return i;
         }
      }
      return -1;
   }

   int picked() {
      return this.picked;
   }

   private void hoverAt(int x, int y) {
      int i = this.at(x, y);
      this.dwell.at(i);
      if (i != this.hover) {
         this.hover = i;
         // The arrows' caps carry no names, so the one pointed at says what it does.
         this.setToolTipText(i == LIGHT_ROW ? LIGHT_NAME + ": " + WindowsKey.LIGHT_NAMES[WindowsKey.light] + ". Click for another color"
            : i == SCAN_ROW ? SCAN_NAME + ": the key and each shortcut light in turn, and a click presses the one lit, for one switch"
            : i == TOUR_ROW ? (this.tourStep < 0 ? TOUR_NAME + ": presses each shortcut in turn, so you see what it does" : "Stop showing")
            : i == PRACTICE_ROW ? (this.quiz == null ? PRACTICE_NAME + ": the shelf asks for each shortcut by name, to learn them by heart" : "Stop practice")
            : i == HOVER_ROW ? HOVER_NAME + ": resting the pointer on the key or a shortcut a second presses it"
            // Practicing, a tip would give the answer away.
            : i >= 0 ? "Win+" + CAPS[i] + (this.quiz == null ? ": " + NAMES[i] : "") : TIP);
         this.repaint();
      }
   }

   private void pick(int step) {
      int rows = LIGHT_ROW + 1;
      this.picked = (this.picked + step + rows) % rows;
      if (this.dock && this.picked == HOVER_ROW) {
         // The dock has no hover to press row.
         this.picked = (this.picked + step + rows) % rows;
      }
      this.name();
      this.repaint();
   }

   private void name() {
      int q = this.asked();
      String row = this.picked == PRACTICE_ROW ? (this.quiz == null ? PRACTICE_NAME + ": learn each shortcut by heart"
         : (this.said != null ? this.said + ". " : "") + (q >= 0 ? "Which is " + NAMES[q] + "? Practice, press to stop" : ""))
         : this.quiz != null && this.picked < HOVER_ROW ? (this.said != null ? this.said + ". " : "") + "Win+" + CAPS[this.picked]
            + (q >= 0 ? ". Which is " + NAMES[q] + "?" : "")
         : this.picked == TOUR_ROW ? (this.tourStep < 0 ? TOUR_NAME + ": press each shortcut in turn, to see what it does"
            : TOUR_NAME + ", " + (this.tourStep + 1) + " of " + TOUR.length + ": Win+" + CAPS[TOUR[this.tourStep]] + ", "
            + TOUR_SAID[this.tourStep] + ". Press to stop")
         : this.picked == HOVER_ROW ? HOVER_NAME + ", " + (this.dwellOn.getAsBoolean() ? "on" : "off")
         + ": resting the pointer on the key or a shortcut presses it"
         : this.picked == LIGHT_ROW ? LIGHT_NAME + ", " + WindowsKey.LIGHT_NAMES[WindowsKey.light] + ": press for another color"
         : this.picked == SCAN_ROW ? SCAN_NAME + ", " + (this.scanning ? "on" : "off")
         + ": the key and each shortcut light in turn, and a click presses the one lit"
         : "Win+" + CAPS[this.picked] + ", " + NAMES[this.picked];
      this.getAccessibleContext().setAccessibleName("Windows key shortcuts: " + row + ". Arrow keys for another, Space to press it");
   }

   /** The hover to press or scan to press row: a switch, lit when on, and its name. */
   private void paintSwitchRow(Graphics2D g, Rectangle r, boolean lit, Font nameFont, boolean on, String name) {
      int sw = 20;
      int sh = r.height - 10;
      int sx = r.x + 3;
      int sy = r.y + 5;
      g.setColor(on ? WindowsKey.CAP : WindowsKey.BACK);
      g.fillRoundRect(sx, sy, sw, sh, sh, sh);
      g.setColor(on || lit ? Color.WHITE : DIM);
      g.fillOval(on ? sx + sw - sh + 2 : sx + 2, sy + 2, sh - 4, sh - 4);
      g.setFont(nameFont);
      g.setColor(lit ? Color.WHITE : TEXT);
      g.drawString(name, sx + sw + 5, r.y + (r.height + g.getFontMetrics().getAscent()) / 2 - 2);
   }

   /**
    * The practice row: a ? cap and "Practice"; practicing, the name of the shortcut asked for (or what the last answer
    * said, green-lit when right) over a bar of how many are done.
    */
   private void paintPracticeRow(Graphics2D g, Rectangle r, int i, boolean lit, Font capFont, Font nameFont) {
      boolean on = i == PRACTICE_ROW ? this.quiz != null : this.tourStep >= 0;
      int capW = 18;
      WindowsKey.drawCap(g, r.x + 3, r.y + 2, capW, r.height - 4, 6, 3, lit || on ? WindowsKey.LIT : WindowsKey.FACE,
         lit || on ? WindowsKey.ACCENT_SIDE : WindowsKey.SIDE, 0, lit || on ? 1 : 0.3);
      g.setFont(capFont);
      int base = r.y + (r.height + g.getFontMetrics().getAscent()) / 2 - 2;
      g.setColor(lit || on ? Color.WHITE : WindowsKey.ACCENT_TEXT);
      int room = r.width - capW - 12;
      if (i == TOUR_ROW) {
         play(g, r.x + 3 + capW / 2, r.y + r.height / 2 - 2, 4);
         this.paintTourText(g, r.x + capW + 8, base, room, r.y + r.height - 2, lit, nameFont);
         return;
      }
      g.drawString("?", r.x + 3 + (capW - g.getFontMetrics().stringWidth("?")) / 2, base - 2);
      this.paintPracticeText(g, r.x + capW + 8, base, room, r.y + r.height - 2, lit, capFont, nameFont);
   }

   /**
    * The backlight row: a cap glowing in the light with a sun on it, the light's name, and a dot of each light, the
    * one on ringed, so the colors to come are seen before clicking through them.
    */
   private void paintLightRow(Graphics2D g, Rectangle r, boolean lit, Font nameFont) {
      int capW = 18;
      WindowsKey.drawCap(g, r.x + 3, r.y + 2, capW, r.height - 4, 6, 3, WindowsKey.FACE, WindowsKey.ACCENT_SIDE, 0, 1);
      sun(g, r.x + 3 + capW / 2, r.y + r.height / 2 - 2);
      int n = WindowsKey.LIGHT_NAMES.length;
      int dot = 5;
      int gap = 2;
      int dotsX = r.x + r.width - 4 - n * (dot + gap) + gap;
      int base = r.y + (r.height + g.getFontMetrics(nameFont).getAscent()) / 2 - 2;
      String text = WindowsKey.LIGHT_NAMES[WindowsKey.light];
      g.setColor(lit ? Color.WHITE : TEXT);
      fit(g, text, dotsX - (r.x + capW + 8) - 3, nameFont);
      g.drawString(text, r.x + capW + 8, base);
      int keep = WindowsKey.light;
      for (int i = 0; i < n; i++) {
         WindowsKey.light(i);
         int x = dotsX + i * (dot + gap);
         int y = r.y + (r.height - dot) / 2 - 1;
         g.setColor(WindowsKey.LIT);
         g.fillOval(x, y, dot, dot);
         if (i == keep) {
            g.setColor(Color.WHITE);
            g.setStroke(new BasicStroke(1f));
            g.drawOval(x - 2, y - 2, dot + 3, dot + 3);
         }
      }
      WindowsKey.light(keep);
   }

   /** A little sun in the light's legend color, centred on (cx, cy): the backlight's sign, as on a keyboard's light key. */
   private static void sun(Graphics2D g, int cx, int cy) {
      g.setColor(WindowsKey.ACCENT_TEXT);
      g.fillOval(cx - 3, cy - 3, 7, 7);
      g.setStroke(new BasicStroke(1.2f));
      for (int a = 0; a < 8; a++) {
         double t = a * Math.PI / 4;
         g.drawLine(cx + (int) Math.round(5 * Math.cos(t)), cy + (int) Math.round(5 * Math.sin(t)),
            cx + (int) Math.round(7 * Math.cos(t)), cy + (int) Math.round(7 * Math.sin(t)));
      }
   }

   /** A play sign (a triangle pointing right) centred on (cx, cy), r px from its middle to its top. */
   private static void play(Graphics2D g, int cx, int cy, int r) {
      g.fillPolygon(new int[] {cx - r * 2 / 3, cx - r * 2 / 3, cx + r}, new int[] {cy - r, cy + r, cy}, 3);
   }

   /** Show me's words at (x, y), shrunk to fit room: its name, or showing, what the shortcut just pressed does over a bar of how far it is. */
   private void paintTourText(Graphics2D g, int x, int y, int room, int barY, boolean lit, Font nameFont) {
      boolean on = this.tourStep >= 0;
      String text = on ? TOUR_SAID[this.tourStep] : TOUR_NAME;
      g.setColor(lit || on ? Color.WHITE : TEXT);
      fit(g, text, room, nameFont);
      g.drawString(text, x, y);
      if (on) {
         g.setColor(WindowsKey.CAP);
         g.fillRect(x, barY, room * (this.tourStep + 1) / TOUR.length, 2);
      }
   }

   /** Practice's words at (x, y), shrunk to fit room, and practicing, a bar at barY of how many are done. */
   private void paintPracticeText(Graphics2D g, int x, int y, int room, int barY, boolean lit, Font capFont, Font nameFont) {
      boolean on = this.quiz != null;
      String text = !on ? PRACTICE_NAME : this.said != null ? this.said : NAMES[this.asked()] + "?";
      g.setColor(this.said != null && this.saidRight ? RIGHT : lit ? Color.WHITE : TEXT);
      fit(g, text, room, this.said == null && on ? capFont : nameFont);
      g.drawString(text, x, y);
      if (on) {
         int done = CODES.length - this.quiz.size();
         g.setColor(WindowsKey.CAP);
         g.fillRect(x, barY, room * done / CODES.length, 2);
      }
   }

   /** Sets a font for text, shrunk until it fits room: a long name ("Restore or minimize") on a narrow row. */
   private static void fit(Graphics2D g, String text, int room, Font f) {
      g.setFont(f);
      while (g.getFontMetrics().stringWidth(text) > room && f.getSize() > 7) {
         f = f.deriveFont((float) f.getSize() - 1);
         g.setFont(f);
      }
   }

   /**
    * The dock's Practice, Show me, Scan to press and backlight keys, drawn like its other keys: a ?, a play sign, a switch or a sun where a key has its
    * letter, the words under it.
    */
   private void paintDockRow(Graphics2D g, Rectangle r, int i, boolean lit, int sink, Font capFont, Font nameFont) {
      int x = r.x + 10;
      int y = r.y + r.height - 11 + sink;
      if (i == PRACTICE_ROW) {
         g.setFont(capFont);
         g.setColor(lit || this.quiz != null ? Color.WHITE : WindowsKey.ACCENT_TEXT);
         g.drawString("?", x, r.y + 20 + sink);
         // The question in bold at the names' size, so it stays clear of the ? above it.
         this.paintPracticeText(g, x, y, r.width - 20, r.y + r.height - 6, lit, nameFont.deriveFont(Font.BOLD), nameFont);
         return;
      }
      if (i == TOUR_ROW) {
         g.setColor(lit || this.tourStep >= 0 ? Color.WHITE : WindowsKey.ACCENT_TEXT);
         play(g, x + 4, r.y + 14 + sink, 6);
         this.paintTourText(g, x, y, r.width - 20, r.y + r.height - 6, lit, nameFont);
         return;
      }
      if (i == LIGHT_ROW) {
         sun(g, x + 6, r.y + 15 + sink);
         g.setColor(lit ? Color.WHITE : TEXT);
         fit(g, WindowsKey.LIGHT_NAMES[WindowsKey.light], r.width - 20, nameFont);
         g.drawString(WindowsKey.LIGHT_NAMES[WindowsKey.light], x, y);
         return;
      }
      int sh = 14;
      int sw = 28;
      int sy = r.y + 7 + sink;
      g.setColor(this.scanning ? WindowsKey.CAP : WindowsKey.BACK);
      g.fillRoundRect(x, sy, sw, sh, sh, sh);
      g.setColor(this.scanning || lit ? Color.WHITE : DIM);
      g.fillOval(this.scanning ? x + sw - sh + 2 : x + 2, sy + 2, sh - 4, sh - 4);
      g.setColor(lit ? Color.WHITE : TEXT);
      // A quarter of the row has no room for "Scan to press" at a readable size; its spoken name keeps the whole.
      fit(g, "Scan", r.width - 20, nameFont);
      g.drawString("Scan", x, y);
   }

   @Override
   protected void paintComponent(Graphics graphics) {
      Graphics2D g = (Graphics2D) graphics;
      g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
      g.setColor(WindowsKey.BACK);
      g.fillRect(0, 0, this.getWidth(), this.getHeight());
      g.scale(this.scale(), this.scale());
      Font capFont = new Font("SansSerif", Font.BOLD, this.dock ? 15 : 11);
      Font nameFont = new Font("SansSerif", Font.PLAIN, 11);
      boolean focus = this.isFocusOwner();
      boolean held = this.keyHeld();
      boolean quiz = this.quiz != null;
      int scanned = this.scanned();
      for (int i = 0; i <= LIGHT_ROW; i++) {
         Rectangle r = this.rect(i);
         // Practicing, the shortcut a wrong answer asked for lights up, so the answer is seen as well as read.
         boolean lit = i == this.held || i == this.saidCap && this.said != null
            // Showing, the shortcut just pressed lights up, so it is seen with what it did.
            || this.tourStep >= 0 && i == TOUR[this.tourStep];
         boolean arrow = i >= ROWS && i < HOVER_ROW;
         // An arrow is a key of its own, a keycap like the big key's; the other rows hold a keycap and a name.
         boolean cap = arrow || this.dock;
         int sink = cap && lit ? 2 : 0;
         if (r.isEmpty()) {
            continue;
         }
         if (cap) {
            WindowsKey.drawCap(g, r.x, r.y, r.width, r.height, 8, 3, lit ? WindowsKey.LIT : i == this.hover ? WindowsKey.mix(WindowsKey.FACE, Color.WHITE, 0.12)
               : WindowsKey.FACE, lit || held ? WindowsKey.ACCENT_SIDE : WindowsKey.SIDE, sink, lit || held ? 1 : 0.25);
         } else {
            g.setColor(lit ? WindowsKey.LIT : i == this.hover ? HOVER : FACE);
            g.fillRoundRect(r.x, r.y, r.width, r.height, 8, 8);
         }
         // Hover to press: the row fills from the left while the pointer rests on it.
         int fill = (int) Math.round(r.width * this.dwell.progress(i));
         if (fill > 0 && !lit) {
            g.setColor(WindowsKey.CAP);
            g.fillRoundRect(r.x, r.y, fill, r.height, 8, 8);
         }
         if (focus && i == this.picked) {
            g.setColor(TEXT);
            g.setStroke(new BasicStroke(1f));
            g.drawRoundRect(r.x, r.y, r.width - 1, r.height - 1, 8, 8);
         }
         if (i == scanned) {
            // Scan to press: a thick ring round what a click would press now.
            g.setColor(Color.WHITE);
            g.setStroke(new BasicStroke(2.5f));
            g.drawRoundRect(r.x + 1, r.y + 1, r.width - 3, r.height - 3, 8, 8);
         }
         g.setFont(capFont);
         if (this.dock && i > HOVER_ROW) {
            this.paintDockRow(g, r, i, lit, sink, capFont, nameFont);
            continue;
         }
         if (i == HOVER_ROW || i == SCAN_ROW) {
            this.paintSwitchRow(g, r, lit, nameFont, i == HOVER_ROW ? this.dwellOn.getAsBoolean() : this.scanning, i == HOVER_ROW ? HOVER_NAME : SCAN_NAME);
            continue;
         }
         if (i == LIGHT_ROW) {
            this.paintLightRow(g, r, lit, nameFont);
            continue;
         }
         if (i == PRACTICE_ROW || i == TOUR_ROW) {
            this.paintPracticeRow(g, r, i, lit, capFont, nameFont);
            continue;
         }
         int capW = i < ROWS ? Math.max(18, g.getFontMetrics().stringWidth(CAPS[i]) + 8) : r.width;
         int base = r.y + (r.height + g.getFontMetrics().getAscent()) / 2 - 2;
         if (i < ROWS && this.dock) {
            // The whole row is the key: its letter where a keycap has it, what it opens under it.
            g.setColor(lit || held ? Color.WHITE : WindowsKey.ACCENT_TEXT);
            g.drawString(CAPS[i], r.x + 10, r.y + 20 + sink);
            g.setFont(nameFont);
            g.setColor(lit || held ? Color.WHITE : TEXT);
            g.drawString(quiz && !lit ? "?" : NAMES[i], r.x + 10, r.y + r.height - 11 + sink);
         } else if (i < ROWS) {
            // A backlit cap: its letter glows in the accent; pressed, or the big key held, the whole cap lights.
            WindowsKey.drawCap(g, r.x + 3, r.y + 2, capW, r.height - 4, 6, 3, lit ? Color.WHITE : held ? WindowsKey.LIT : WindowsKey.FACE,
               lit || held ? WindowsKey.ACCENT_SIDE : WindowsKey.SIDE, lit ? 2 : 0, lit || held ? 1 : 0.3);
            if (held) {
               // The big key is down: these are the keys to type now.
               g.setColor(Color.WHITE);
               g.setStroke(new BasicStroke(1f));
               g.drawRoundRect(r.x + 3, r.y + 2, capW - 1, r.height - 9, 6, 6);
            }
            g.setColor(lit ? WindowsKey.ACCENT_SIDE : held ? Color.WHITE : WindowsKey.ACCENT_TEXT);
            g.drawString(CAPS[i], r.x + 3 + (capW - g.getFontMetrics().stringWidth(CAPS[i])) / 2, base - 2 + (lit ? 2 : 0));
            g.setFont(nameFont);
            g.setColor(lit ? Color.WHITE : quiz ? DIM : TEXT);
            // Practicing, the name is what is asked: hidden until it is the answer.
            g.drawString(quiz && !lit ? "?" : NAMES[i], r.x + capW + 8, base);
         } else {
            if (held) {
               g.setColor(Color.WHITE);
               g.setStroke(new BasicStroke(1f));
               g.drawRoundRect(r.x, r.y, r.width - 1, r.height - 1, 8, 8);
            }
            // Where the window goes, over the arrow that sends it there.
            // Practicing, an empty screen until it is the answer: where the window goes is what is asked.
            WindowsKey.drawSnap(g, quiz && !lit ? 0 : CODES[i], r.x + 4, r.y + 4 + sink, r.width - 8, this.dock ? 16 : 12, lit || held || i == this.hover ? Color.WHITE : DIM,
               lit ? Color.WHITE : WindowsKey.CAP);
            g.setColor(lit || held ? Color.WHITE : WindowsKey.ACCENT_TEXT);
            g.drawString(CAPS[i], r.x + (r.width - g.getFontMetrics().stringWidth(CAPS[i])) / 2, r.y + r.height - 7 + sink);
         }
      }
   }
}
