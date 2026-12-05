package windowse;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.Timer;

/**
 * A small keyboard with the Windows shortcuts on it. The keys that do something with the Windows key are blue-edged
 * buttons ({@link KeyCap}); the rest are drawn, dimmed. Above it, the picked shortcut and what it does, and the list
 * of steps DO IT!!! presses; while they are pressed, the Windows key and the other key go down with each press, the
 * step being pressed lights up and a count runs.
 */
final class ShortcutBoard extends JPanel {
   private static final int MARGIN = 12;
   private static final int PAD = 10;
   private static final int BEZEL = 5;
   private static final Color BACK = new Color(243, 245, 249);
   private static final Color DECK = new Color(28, 30, 36);
   private static final Color KEY = new Color(48, 51, 60);
   private static final Color KEY_SIDE = new Color(22, 23, 28);
   private static final Color KEY_DOWN = new Color(78, 84, 98);
   private static final Color KEY_TEXT = new Color(128, 133, 145);
   private static final Color INK = new Color(28, 32, 40);
   private static final Color MUTED = new Color(92, 98, 110);
   private static final int HEAD_Y = 14;
   /** The count's slot after the keys: the "x" and the field (or, while a run goes, the step's count). */
   private static final int COUNT_W = 58;
   private static final int TIMES_W = 20;
   /** The storyboard of steps: the room between two frames (for the ">"), and between two rows. */
   private static final int FRAME_GAP = 16;
   private static final int ROW_GAP = 8;

   /** One key of a row: its label (null for a gap), its width in tenths of a key, and its shortcut if it has one. */
   private static final class Slot {
      final String label;
      final int tenths;
      final Shortcut shortcut;

      Slot(String label, int tenths, Shortcut shortcut) {
         this.label = label;
         this.tenths = tenths;
         this.shortcut = shortcut;
      }
   }

   private static Slot key(String label, int tenths) {
      return new Slot(label, tenths, null);
   }

   private static Slot cap(Shortcut shortcut, int tenths) {
      return new Slot(null, tenths, shortcut);
   }

   private static final Slot[][] LAYOUT = {
      {cap(Shortcut.TASKS, 15), key("Q", 10), key("W", 10), cap(Shortcut.EXPLORER, 10), cap(Shortcut.RUN, 10),
         key("T", 10), key("Y", 10), key("U", 10), key("I", 10), key("O", 10), key("P", 10), key("Bksp", 10)},
      {key("Caps", 17), key("A", 10), key("S", 10), cap(Shortcut.DESKTOP, 10), key("F", 10), key("G", 10),
         key("H", 10), key("J", 10), key("K", 10), key("L", 10), key("Enter", 18)},
      {key("Shift", 22), key("Z", 10), key("X", 10), key("C", 10), key("V", 10), key("B", 10), key("N", 10),
         key("M", 10), key("Shift", 13), cap(Shortcut.UP, 10), new Slot(null, 10, null)},
      {key("Ctrl", 12), cap(Shortcut.START, 13), key("Alt", 12), key("", 46), key("Alt", 12),
         cap(Shortcut.LEFT, 10), cap(Shortcut.DOWN, 10), cap(Shortcut.RIGHT, 10)},
   };

   /** The shortcut keys alone, three by three, for a narrow screen (a phone): the Windows key, then the arrows below. */
   private static final Slot[][] POCKET = {
      {cap(Shortcut.START, 10), cap(Shortcut.EXPLORER, 10), cap(Shortcut.RUN, 10)},
      {cap(Shortcut.TASKS, 10), cap(Shortcut.UP, 10), cap(Shortcut.DESKTOP, 10)},
      {cap(Shortcut.LEFT, 10), cap(Shortcut.DOWN, 10), cap(Shortcut.RIGHT, 10)},
   };

   /** Pocket: the 3x3 pad of bigger keys and a smaller monitor, about 380 px wide instead of about 860. */
   final boolean pocket;
   /**
    * Lap: the pocket pad for a phone on its side, about 780 px wide and 256 tall instead of 378 by 414: the storyboard
    * stands between the pad and the monitor, not over them.
    */
   final boolean lap;
   private final Slot[][] layout;
   private final int unit;
   private final int head;
   private final int stepsY;
   /** The storyboard: where its frames start, how many go on a row, and how wide each is. */
   private final int stripX;
   private final int stripY;
   private final int cols;
   private final int frameW;
   private final int deckW;
   private final int screenW;
   private final int screenH;
   private final int monitorX;
   private final int monitorW;
   private final Map<Shortcut, KeyCap> caps = new EnumMap<>(Shortcut.class);
   private final Timer release = new Timer(60, event -> this.letGo());
   /** The little monitor's windows glide to their places; the timer draws it again while they do. */
   private final Motion motion = new Motion();
   private final Timer glide = new Timer(16, event -> this.repaintMonitor());
   private Shortcut picked;
   private List<Step> shown = new ArrayList<>();
   private List<Step> run = new ArrayList<>();
   private Shortcut current;
   private final JComponent count;
   private int done;
   private int total;
   private boolean running;
   private boolean dry;
   /** The screen after the plan, and while a run goes (and after it, until the plan changes) the screen it made. */
   private Screen after = new Screen();
   private Screen live;
   /** The drawn key (its label) last typed on the real keyboard, down for a moment; null when none. */
   private String echoed;
   private final IntConsumer onRemove;
   /** The list's steps as frames of a storyboard, every one of them: one row of 8, or on the pocket pad two of 4. */
   private final List<StepPill> pills = new ArrayList<>();
   /** The step whose screen the little monitor shows (pointed at), or -1 for the whole plan. */
   private int peek = -1;
   /** While the list is empty, ready-made lists stand where its frames go; the one pointed at shows on the monitor. */
   private final Consumer<List<Step>> onReady;
   private final List<ReadyList> readies = new ArrayList<>();
   private ReadyList.Recipe hint;
   /** Record is on: each key tapped goes on the list. */
   private boolean recording;
   /** A step moved along the list: from its place to another (the window checks both). */
   private final BiConsumer<Integer, Integer> onMove;
   /** The frame being dragged, where the pointer holds it, and the place it would land; null when none is. */
   private StepPill dragged;
   private java.awt.Point grab;
   private int dragTo;
   /** What DO IT!!! would press now: the list, or the picked key that many times; a tap on the monitor adds to it. */
   private List<Step> planned = new ArrayList<>();
   /** A swipe held on the monitor, the arrow it would add; null when none is. */
   private Shortcut swiping;
   private final Consumer<Shortcut> onAct;
   /**
    * The opening show: when the window opens, the little monitor plays what DO IT!!! will do (the keys going down with
    * each press, a friend's frames lighting in turn) a few times, until anything is touched. It presses no key.
    */
   static final int SHOW_PLAYS = 3;
   /** Longer than this many presses, the show would drag on: the monitor just shows where it ends, as before. */
   static final int SHOW_MOST = 40;
   private final Timer show = new Timer(0, event -> this.showNext());
   private boolean showing;
   private boolean friend;
   private int plays;
   /** Match: the goal whose screen the plan should leave (-1: off); its card stands in the last two frames' place. */
   private int goal = -1;
   private ReadyList goalCard;
   private boolean matched;
   /** Match's goals: a friend's dare first when a link brought one (see {@link #dare}), then the eight. */
   private ReadyList.Recipe[] goals = ReadyList.GOALS;
   /**
    * Tidy: when fewer presses leave the same screen as the plan, an offer on the storyboard's line puts that shorter list
    * in its place; after it, the line says what it saved until the plan changes again.
    */
   static final int TIDY_BUDGET = 8000;
   private List<Step> tidy;
   private String tidied;
   private final JButton tidyButton = new JButton() {
      @Override
      protected void paintComponent(Graphics graphics) {
         Graphics2D g = (Graphics2D) graphics;
         g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
         g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
         boolean on = ShortcutBoard.this.tidyHover || this.isFocusOwner();
         g.setColor(on ? TIDY_EDGE : TIDY_BACK);
         g.fillRoundRect(0, 0, this.getWidth(), this.getHeight(), this.getHeight(), this.getHeight());
         g.setColor(on ? Color.WHITE : TIDY_EDGE);
         g.drawRoundRect(0, 0, this.getWidth() - 1, this.getHeight() - 1, this.getHeight(), this.getHeight());
         g.setFont(TIDY_FONT);
         g.drawString(ShortcutBoard.this.tidyText, 9, this.getHeight() / 2 + 4);
      }
   };
   private boolean tidyHover;
   /** What the offer says; drawn by it, not its text, which the browser would draw over it. */
   private String tidyText = "";
   private static final Font TIDY_FONT = new Font("SansSerif", Font.BOLD, 11);
   private static final Color TIDY_BACK = new Color(222, 245, 226);
   private static final Color TIDY_EDGE = new Color(40, 140, 70);
   /**
    * Pocket pads: the step being changed (-1: none), picked by tapping its frame. A bar of finger-sized buttons takes the
    * head's place: - and + turn its count, the arrows move it, x takes it off and Done gives the head back to the picked key.
    */
   private int editing = -1;
   private final List<BarButton> bar = new ArrayList<>();
   /** The bar's buttons are 44 px, a finger's size on a phone (the frames' own corners are 24). */
   static final int BAR = 44;

   /** One of the step bar's buttons, drawing its own sign: '-', '+', '<', '>', 'x', or 'd' for Done. */
   static final class BarButton extends JButton {
      private static final Color FAINT = new Color(200, 204, 214);
      final char kind;

      BarButton(char kind, String name, Runnable act) {
         this.kind = kind;
         this.setFocusable(false);   // the keyboard stays on the frame being changed
         this.setFocusPainted(false);
         this.setBorderPainted(false);
         this.setContentAreaFilled(false);
         this.setToolTipText(name);
         this.getAccessibleContext().setAccessibleName(name);
         this.addActionListener(event -> act.run());
      }

      @Override
      protected void paintComponent(Graphics graphics) {
         Graphics2D g = (Graphics2D) graphics;
         g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
         g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
         int w = this.getWidth(), h = this.getHeight(), cx = w / 2, cy = h / 2;
         boolean done = this.kind == 'd', on = this.isEnabled();
         g.setColor(done ? KeyCap.ACCENT : Color.WHITE);
         g.fillRoundRect(0, 0, w, h, 12, 12);
         g.setColor(done ? KeyCap.ACCENT : on ? new Color(170, 176, 190) : FAINT);
         g.drawRoundRect(0, 0, w - 1, h - 1, 12, 12);
         Color ink = done ? Color.WHITE : on ? INK : FAINT;
         g.setColor(ink);
         g.setStroke(new java.awt.BasicStroke(2.5f));
         switch (this.kind) {
            case '+': g.drawLine(cx, cy - 8, cx, cy + 8);   // and its bar, as the -
            case '-': g.drawLine(cx - 8, cy, cx + 8, cy); break;
            case '<': KeyCap.paintArrow(g, Shortcut.LEFT, cx, cy, ink); break;
            case '>': KeyCap.paintArrow(g, Shortcut.RIGHT, cx, cy, ink); break;
            case 'x': g.drawLine(cx - 6, cy - 6, cx + 6, cy + 6); g.drawLine(cx - 6, cy + 6, cx + 6, cy - 6); break;
            default:
               g.setFont(new Font("SansSerif", Font.BOLD, 13));
               g.drawString("Done", cx - g.getFontMetrics().stringWidth("Done") / 2, cy + 5);
         }
      }
   }

   /**
    * onPick runs when a key is clicked; onPress when one is double-clicked (pick it and press it). count: the field
    * for how many times, placed after the picked shortcut's keys so the head reads "Win + E x 10". onRemove: a step's
    * x was clicked, with its place on the list. onReady: a ready list was picked, its steps to list. onMove: a frame
    * was dragged (or moved with Ctrl and an arrow) from one place on the list to another. onAct: the little monitor was
    * tapped or swiped, the shortcut that does that to go on the list.
    */
   ShortcutBoard(Consumer<Shortcut> onPick, Consumer<Shortcut> onPress, IntConsumer onRemove, Consumer<List<Step>> onReady,
      BiConsumer<Integer, Integer> onMove, Consumer<Shortcut> onAct, boolean pocket, JComponent count) {
      this(onPick, onPress, onRemove, onReady, onMove, onAct, pocket, false, count);
   }

   ShortcutBoard(Consumer<Shortcut> onPick, Consumer<Shortcut> onPress, IntConsumer onRemove, Consumer<List<Step>> onReady,
      BiConsumer<Integer, Integer> onMove, Consumer<Shortcut> onAct, boolean pocket, boolean lap, JComponent count) {
      pocket |= lap;
      this.onMove = onMove;
      this.onAct = onAct;
      this.pocket = pocket;
      this.lap = lap;
      this.onRemove = onRemove;
      this.onReady = onReady;
      this.count = count;
      this.add(count);   // first, so it has the keyboard when the window opens
      this.layout = pocket ? POCKET : LAYOUT;
      this.unit = pocket ? 56 : 48;
      this.stepsY = lap ? 52 : pocket ? 86 : 56;   // pocket: what it does gets its own lines under the chips
      this.stripY = this.stepsY + 22;
      this.cols = pocket ? 4 : WindowsEWindow.MAX_STEPS;
      int rows = (WindowsEWindow.MAX_STEPS + this.cols - 1) / this.cols;
      this.head = lap ? this.stepsY + 4 : this.stripY + rows * (StepPill.HEIGHT + ROW_GAP) + 4;
      this.deckW = 2 * PAD + (pocket ? 30 : 125) * this.unit / 10;   // 3 keys, or 12.5
      this.screenW = pocket ? 144 : 192;
      this.screenH = pocket ? 90 : 120;
      this.stripX = lap ? MARGIN + this.deckW + 14 : MARGIN + 2;
      int lapFrameW = 85;
      this.monitorX = lap ? this.stripX + this.cols * (lapFrameW + FRAME_GAP) - FRAME_GAP + 14 : MARGIN + this.deckW + (pocket ? 12 : 16);
      this.monitorW = this.screenW + 2 * BEZEL;
      this.setLayout(null);
      int width = this.monitorX + this.monitorW + MARGIN;
      this.frameW = lap ? lapFrameW : (width - 2 * (MARGIN + 2) - (this.cols - 1) * FRAME_GAP) / this.cols;
      this.setPreferredSize(new Dimension(width,
         this.head + 2 * PAD + this.layout.length * this.unit + MARGIN));
      this.release.setRepeats(false);
      this.show.setRepeats(false);
      for (int row = 0; row < this.layout.length; row++) {
         int tenths = 0;
         for (Slot slot : this.layout[row]) {
            if (slot.shortcut != null) {
               KeyCap cap = new KeyCap(slot.shortcut, onPick, onPress);
               int[] r = this.bounds(row, tenths, slot.tenths);
               cap.setBounds(r[0], r[1], r[2], r[3]);
               this.add(cap);
               this.caps.put(slot.shortcut, cap);
            }
            tenths += slot.tenths;
         }
      }
      ScreenTouch touch = new ScreenTouch(this);
      touch.setBounds(this.monitorX + BEZEL, this.head + BEZEL, this.screenW, this.screenH);
      this.add(touch);
      this.tidyButton.setFocusPainted(false);
      this.tidyButton.setBorderPainted(false);
      this.tidyButton.setContentAreaFilled(false);
      this.tidyButton.addMouseListener(new java.awt.event.MouseAdapter() {
         @Override
         public void mouseEntered(java.awt.event.MouseEvent event) {
            ShortcutBoard.this.tidyHover = true;
            ShortcutBoard.this.tidyButton.repaint();
         }

         @Override
         public void mouseExited(java.awt.event.MouseEvent event) {
            ShortcutBoard.this.tidyHover = false;
            ShortcutBoard.this.tidyButton.repaint();
         }
      });
      this.tidyButton.setVisible(false);
      this.tidyButton.addActionListener(event -> this.tidyUp());
      this.add(this.tidyButton);
      if (pocket) {   // after Tidy's offer, which the self-check finds as the board's first plain button
         int y = lap ? 4 : 12;
         this.barButton('-', "One press less", () -> this.recount(this.editing, -1), MARGIN + 2, y);
         this.barButton('+', "One press more", () -> this.recount(this.editing, 1), MARGIN + 2 + BAR + 56, y);
         this.barButton('<', "Move it back a place", () -> this.nudge(this.editing, -1), MARGIN + 2 + 2 * BAR + 64, y);
         this.barButton('>', "Move it on a place", () -> this.nudge(this.editing, 1), MARGIN + 2 + 3 * BAR + 68, y);
         this.barButton('x', "Take it off the list", () -> this.onRemove.accept(this.editing), MARGIN + 2 + 4 * BAR + 76, y);
         this.barButton('d', "Done changing the step", () -> this.edit(-1), MARGIN + 2 + 5 * BAR + 84, y);
      }
   }

   private void barButton(char kind, String name, Runnable act, int x, int y) {
      BarButton b = new BarButton(kind, name, act);
      b.setBounds(x, y, kind == 'd' ? BAR + 4 : BAR, BAR);
      b.setVisible(false);
      this.add(b);
      this.bar.add(b);
   }

   /** Pocket pads: step i (from 0) is the one to change on the bar, or none (-1); it shows or hides the bar. */
   void edit(int i) {
      if (this.pocket) {
         this.editing = i >= 0 && i < this.shown.size() ? i : -1;
         this.layoutBar();
         this.repaint();
      }
   }

   int editing() {
      return this.editing;
   }

   /** The bar shows while a step is being changed and no run goes, the count field in its place otherwise. */
   private void layoutBar() {
      boolean on = this.editing >= 0 && this.editing < this.shown.size() && !this.running;
      this.count.setVisible(!this.running && !on);
      for (BarButton b : this.bar) {
         b.setVisible(on);
         int times = on ? this.shown.get(this.editing).times : 0;
         b.setEnabled(on && (b.kind == '-' ? times > 1 : b.kind == '+' ? times < Step.MOST_TIMES
            : b.kind == '<' ? this.editing > 0 : b.kind != '>' || this.editing < this.shown.size() - 1));
         b.repaint();
      }
   }

   /** A key's x, y, width and height, from its row and where it starts and how wide it is, in tenths of a key. */
   int[] bounds(int row, int startTenths, int tenths) {
      int x = MARGIN + PAD + startTenths * this.unit / 10;
      int y = this.head + PAD + row * this.unit;
      return new int[] {x + 2, y + 2, tenths * this.unit / 10 - 4, this.unit - 4};
   }

   void pick(Shortcut shortcut) {
      this.picked = shortcut;
      this.count.setBounds(chipsEnd(shortcut) + TIMES_W, HEAD_Y, COUNT_W, 30);
      for (KeyCap cap : this.caps.values()) {
         cap.setPicked(cap.shortcut == shortcut);
      }
      this.edit(-1);   // the head is the picked key's again
      this.repaint();
   }

   /** The list of steps under the picked shortcut. */
   void steps(List<Step> steps) {
      this.shown = new ArrayList<>(steps);
      this.peek = -1;
      this.dragged = null;
      for (StepPill pill : this.pills) {
         this.remove(pill);
      }
      this.pills.clear();
      for (int i = 0; i < this.shown.size(); i++) {
         Screen after = Screen.after(this.shown.subList(0, i + 1));
         StepPill pill = new StepPill(i, this.shown.size(), this.shown.get(i), after, this::peek, this.onRemove, this);
         java.awt.Rectangle r = this.frame(i);
         pill.setBounds(r.x, r.y, r.width, r.height);
         this.add(pill);
         this.pills.add(pill);
      }
      for (ReadyList card : this.readies) {
         this.remove(card);
      }
      this.readies.clear();
      this.hint = null;
      this.goalCard = null;
      if (this.goal >= 0 && this.shown.size() <= WindowsEWindow.MAX_STEPS - 2) {   // a 7th or 8th step covers it
         this.goalCard = new ReadyList(this.goals[this.goal], this::hint, recipe -> this.nextGoal());
         this.goalCard.setBounds(this.frame(WindowsEWindow.MAX_STEPS - 2).union(this.frame(WindowsEWindow.MAX_STEPS - 1)));
         this.add(this.goalCard);
         this.readies.add(this.goalCard);
         this.judge();
      }
      this.editing = Math.min(this.editing, this.shown.size() - 1);   // the last step taken off: the one before it
      this.layoutBar();
      for (int i = 0; this.shown.isEmpty() && this.goal < 0 && i < ReadyList.RECIPES.length; i++) {   // each card two frames wide
         ReadyList card = new ReadyList(ReadyList.RECIPES[i], this::hint, recipe -> this.onReady.accept(recipe.steps));
         card.setBounds(this.frame(2 * i).union(this.frame(2 * i + 1)));
         this.add(card);
         this.readies.add(card);
      }
      this.revalidate();
      this.repaint();
   }

   /** Match turned on (from the first goal) or off: the goal's card comes or goes, and the ready lists give way to it. */
   void match(boolean on) {
      this.endShow();
      this.goal = on ? 0 : -1;
      this.tidied = null;
      this.steps(this.shown);
      this.offer();
   }

   /** The goal card clicked: on to the next goal (after the last, the first), the keyboard staying on its card. */
   private void nextGoal() {
      boolean focused = this.goalCard != null && this.goalCard.isFocusOwner();
      this.goal = (this.goal + 1) % this.goals.length;
      this.steps(this.shown);
      if (focused && this.goalCard != null) {
         this.goalCard.requestFocusInWindow();
      }
   }

   /** Whether the plan leaves the goal's screen now; the goal's card says so, or how many presses can make it. */
   private void judge() {
      ReadyList.Recipe target = this.goals[Math.max(0, this.goal)];
      int par = presses(target.steps);
      int used = presses(this.planned);
      this.matched = this.goal >= 0 && this.after.look().equals(target.after.look());
      if (this.goalCard != null) {
         this.goalCard.note(this.dared() ? "Friend's dare" : "Goal " + (this.goal + 1 - (this.goals.length - ReadyList.GOALS.length)) + " of " + ReadyList.GOALS.length,
            !this.matched ? "Make it in " + par + (par == 1 ? " press" : " presses") : used <= par ? "Matched in " + used + ": the fewest!"
            : "Matched in " + used + "; " + par + " can do it",
            this.matched);
      }
   }

   /**
    * A friend's dare (their list, which the card keeps to itself): its screen becomes Match's first goal, to make in
    * the fewest presses Tidy's search finds (or the friend's own, when it finds none fewer).
    */
   void dare(List<Step> steps) {
      List<Step> fewest = Screen.fewest(steps, TIDY_BUDGET);
      String words = Screen.after(steps).summary();
      ReadyList.Recipe dare = new ReadyList.Recipe("A friend's screen", fewest != null ? fewest : steps,
         Character.toLowerCase(words.charAt(0)) + words.substring(1, words.length() - 1));
      this.goals = new ReadyList.Recipe[ReadyList.GOALS.length + 1];
      this.goals[0] = dare;
      System.arraycopy(ReadyList.GOALS, 0, this.goals, 1, ReadyList.GOALS.length);
   }

   /** Match is on a friend's dare. */
   private boolean dared() {
      return this.goal == 0 && this.goals != ReadyList.GOALS;
   }

   /** Match is on: Send dares a friend with the plan's screen instead of sending its keys. */
   boolean matching() {
      return this.goal >= 0;
   }

   static int presses(List<Step> steps) {
      int n = 0;
      for (Step step : steps) {
         n += step.times;
      }
      return n;
   }

   /** Record turned on or off: the storyboard's line says what a tap does. */
   void recording(boolean on) {
      this.recording = on;
      this.offer();
      this.repaint();
   }

   /** Tidy's offer shows while a shorter list leaves the same screen and nothing else speaks on the storyboard's line. */
   private void offer() {
      boolean on = this.tidy != null && this.goal < 0 && !this.recording && !this.showing && !this.running;
      if (on) {
         int to = presses(this.tidy), from = presses(this.planned);
         String says = this.pocket ? "Tidy: same screen in " + to + ", not " + from
            : "Tidy: the same screen in " + to + (to == 1 ? " press" : " presses") + ", not " + from;
         this.tidyText = says;
         this.tidyButton.setToolTipText("Puts " + WindowsEWindow.labels(this.tidy) + " on the list in place of " + WindowsEWindow.labels(this.planned));
         this.tidyButton.getAccessibleContext().setAccessibleName("Tidy the list: " + WindowsEWindow.labels(this.tidy)
            + " leaves the same screen in " + to + " presses instead of " + from);
         this.tidyButton.setBounds(this.stripX + 48, this.stepsY + 1, this.getFontMetrics(TIDY_FONT).stringWidth(says) + 18, 18);
      }
      if (on != this.tidyButton.isVisible()) {
         this.tidyButton.setVisible(on);
      }
      this.tidyButton.repaint();
   }

   /** Tidy clicked: the shorter list in place of the plan, the keyboard on its first frame, and the line says what it saved. */
   private void tidyUp() {
      List<Step> to = this.tidy;
      int from = presses(this.planned);
      if (to == null || this.running) {
         return;
      }
      this.onReady.accept(to);
      int n = presses(to);
      this.tidied = this.pocket ? "Tidied: " + n + " presses, not " + from + ", same screen"
         : "Tidied: the same screen in " + n + (n == 1 ? " press" : " presses") + " instead of " + from + ". DO IT!!! presses the shorter list.";
      this.focusStep(0);
      this.repaint();
   }

   /** Where step i's frame goes on the storyboard. */
   java.awt.Rectangle frame(int i) {
      int x = this.stripX + (i % this.cols) * (this.frameW + FRAME_GAP);
      int y = this.stripY + (i / this.cols) * (StepPill.HEIGHT + ROW_GAP);
      return new java.awt.Rectangle(x, y, this.frameW, StepPill.HEIGHT);
   }

   /**
    * A frame dragged: it follows the pointer (at, on the board, holding it where it was pressed, grab), the other frames make room where it would land, and
    * every frame and the little monitor show the screens the list would leave in that order.
    */
   void drag(StepPill pill, java.awt.Point at, java.awt.Point grab) {
      if (this.running) {
         return;
      }
      this.endShow();
      if (this.dragged != pill) {
         this.dragged = pill;
         this.grab = grab;
         this.dragTo = -1;
         this.peek = -1;
         this.setComponentZOrder(pill, 0);   // drawn over the frames it passes
      }
      pill.setLocation(at.x - this.grab.x, at.y - this.grab.y);
      int to = 0;   // the place whose frame is nearest the dragged frame
      for (int i = 1; i < this.pills.size(); i++) {
         java.awt.Rectangle f = this.frame(i), best = this.frame(to);
         if (Math.hypot(f.x - pill.getX(), f.y - pill.getY()) < Math.hypot(best.x - pill.getX(), best.y - pill.getY())) {
            to = i;
         }
      }
      if (to != this.dragTo) {
         this.dragTo = to;
         List<StepPill> order = WindowsEWindow.moved(this.pills, pill.index, to);
         List<Step> steps = WindowsEWindow.moved(this.shown, pill.index, to);
         for (int i = 0; i < order.size(); i++) {
            if (order.get(i) != pill) {
               order.get(i).setLocation(this.frame(i).x, this.frame(i).y);
            }
            order.get(i).showAfter(Screen.after(steps.subList(0, i + 1)));
         }
         this.after = Screen.after(steps);
         this.live = null;
      }
      this.repaint();
   }

   /** The dragged frame let go: the list takes its new order (the same one if it landed where it was). */
   void drop(StepPill pill) {
      if (this.dragged == pill) {
         this.dragged = null;
         this.onMove.accept(pill.index, this.dragTo < 0 ? pill.index : this.dragTo);
      }
   }

   /** Ctrl+Left or Ctrl+Right on a frame: one place along the list. */
   void nudge(int index, int by) {
      if (!this.running) {
         this.onMove.accept(index, index + by);
      }
   }

   /** A frame's - or + (or Down or Up on it): its step's count turned by one, 1 to 999, the keyboard and the monitor staying on it. */
   void recount(int index, int by) {
      if (this.running || index < 0 || index >= this.shown.size()) {
         return;
      }
      List<Step> turned = recounted(this.shown, index, by);
      if (!turned.equals(this.shown)) {
         this.onReady.accept(turned);
      }
      this.focusStep(index);
      this.peek(index);
   }

   /** The list with step i's count turned by one way or the other, kept from 1 to 999 (the same steps when it can go no further). */
   static List<Step> recounted(List<Step> steps, int i, int by) {
      List<Step> turned = new ArrayList<>(steps);
      int times = Math.max(1, Math.min(Step.MOST_TIMES, steps.get(i).times + by));
      if (times != steps.get(i).times) {
         turned.set(i, new Step(steps.get(i).shortcut, times));
      }
      return turned;
   }

   /** The keyboard to step i's pill; false when there is no such pill. */
   boolean focusStep(int i) {
      if (i < 0 || i >= this.pills.size()) {
         return false;
      }
      this.pills.get(i).requestFocusInWindow();
      if (this.editing >= 0) {   // the bar follows the step it changed (or the one now in its place)
         this.edit(i);
      }
      return true;
   }

   /** The step whose screen the little monitor shows (-1: the whole plan). */
   int peekedStep() {
      return this.peek;
   }

   /** Show on the little monitor the screen after step i (from 0), or the whole plan again (-1). */
   void peek(int i) {
      if (i >= 0) {
         this.endShow();
      }
      int was = this.peek;
      this.peek = this.running || this.dragged != null || i >= this.shown.size() ? -1 : i;
      if (this.peek != was) {
         this.light();
         this.repaint();
      }
   }

   /** Show on the little monitor the screen a ready list leaves, or the plan again (null). */
   private void hint(ReadyList.Recipe recipe) {
      if (recipe != null) {
         this.endShow();
      }
      if (this.hint != recipe) {
         this.hint = recipe;
         this.repaint();
      }
   }

   /** Each pill drawn lit (being pressed) or peeked (its screen on the monitor). */
   private void light() {
      int lit = (this.running || this.showing) && this.run.equals(this.shown) && this.done > 0 ? this.stepAt(this.done - 1) : -1;
      for (StepPill pill : this.pills) {
         pill.show(pill.index == lit, pill.index == this.peek);
      }
   }

   /** What DO IT!!! would press now; the little screen shows what that does. */
   void plan(List<Step> plan) {
      this.endShow();
      this.planned = new ArrayList<>(plan);
      this.swiping = null;
      this.after = Screen.after(plan);
      this.live = null;
      this.tidy = Screen.fewest(plan, TIDY_BUDGET);
      this.tidied = null;
      this.judge();
      this.offer();
      this.repaint();
   }

   /** The window has opened: the show starts (friend: the list came from a friend's link), unless motion is unwanted or the plan is long. */
   void opened(boolean friend) {
      int presses = presses(this.planned);
      if (presses == 0 || presses > SHOW_MOST || reducedMotion()) {
         return;
      }
      this.friend = friend;
      this.showing = true;
      this.plays = 0;
      this.run = this.planned;
      this.total = presses;
      this.done = 0;
      this.live = new Screen();
      this.show.setInitialDelay(700);
      this.show.restart();
      this.light();
      this.offer();
      this.repaint();
   }

   boolean showing() {
      return this.showing;
   }

   /** The show's next beat: one more press on the monitor, or after the last a rest on where it ends, then again from a clear desktop. */
   void showNext() {
      if (!this.showing) {
         return;
      }
      if (this.done < this.total) {
         this.tapped(this.done + 1);
         // About two and a half seconds a play, but no press quicker than the eye follows or slower than a beat.
         this.show.setInitialDelay(this.done == this.total ? 1800 : Math.max(120, Math.min(450, 2400 / this.total)));
      } else if (++this.plays < SHOW_PLAYS) {
         this.done = 0;
         this.live = new Screen();
         this.light();
         this.repaint();
         this.show.setInitialDelay(600);
      } else {
         this.endShow();
         return;
      }
      this.show.restart();
   }

   /** Anything touched (or the plays are over): the show stops, and the monitor shows where the plan ends, as before. */
   void endShow() {
      if (this.showing) {
         this.showing = false;
         this.show.stop();
         this.live = null;
         this.done = 0;
         this.release.stop();
         this.letGo();
         this.light();
         this.offer();
         this.repaint();
      }
   }

   private static boolean reducedMotion() {
      return Boolean.TRUE.equals(Toolkit.getDefaultToolkit().getDesktopProperty("oldjava.reducedMotion"));
   }

   /** The screen a tap on the monitor acts on: the one DO IT!!! would leave. */
   Screen touched() {
      return Screen.after(this.planned);
   }

   /** A swipe held on the monitor: it shows the screen with that arrow pressed after the plan (null: the plan again). */
   void swipe(Shortcut arrow) {
      if (this.running || arrow == this.swiping) {
         return;
      }
      this.endShow();
      this.swiping = arrow;
      this.peek = -1;
      this.hint = null;
      this.after = Screen.after(arrow == null ? this.planned : WindowsEWindow.recorded(this.planned, arrow));
      this.live = null;
      this.repaint();
   }

   /** The monitor tapped or swiped: its keys go down for a moment, and the shortcut goes on the list. */
   void act(Shortcut shortcut) {
      if (this.running) {
         return;
      }
      this.swiping = null;
      this.onAct.accept(shortcut);
      this.letGo();
      this.caps.get(Shortcut.START).setPushed(true);
      this.caps.get(shortcut).setPushed(true);
      this.release.restart();
   }

   /** The little screen's words for what the plan does (empty plan: the count is not a number). */
   String afterSummary() {
      return this.after.summary();
   }

   /** A run of these steps starts (the list itself, or one step of the picked key); dry: only on the little screen. */
   void started(List<Step> run, boolean dry) {
      this.endShow();
      this.running = true;
      this.dry = dry;
      this.live = new Screen();
      this.run = run;
      this.done = 0;
      this.total = 0;
      for (Step step : run) {
         this.total += step.times;
      }
      this.layoutBar();   // the head shows the step being pressed, and its count, in the field's (or the bar's) place
      this.peek = -1;
      this.hint = null;
      for (ReadyList card : this.readies) {
         card.setEnabled(false);
      }
      for (StepPill pill : this.pills) {
         pill.setEnabled(false);
         pill.repaint();   // its x goes
      }
      this.offer();
      this.light();
      this.repaint();
   }

   /** One more press is done: the Windows key and the key pressed with it go down for a moment. */
   void tapped(int done) {
      this.done = done;
      this.letGo();
      this.current = this.run.get(this.stepAt(done - 1)).shortcut;
      this.live.apply(this.current);
      this.caps.get(Shortcut.START).setPushed(true);
      this.caps.get(this.current).setPushed(true);
      this.release.restart();
      this.light();
      this.repaint();
   }

   /** Which step of the run press number tap (from 0) belongs to. */
   private int stepAt(int tap) {
      int i = 0;
      for (int left = tap; i < this.run.size() - 1 && left >= this.run.get(i).times; i++) {
         left -= this.run.get(i).times;
      }
      return i;
   }

   void stopped() {
      this.running = false;
      this.current = null;
      this.layoutBar();
      this.release.stop();
      for (KeyCap cap : this.caps.values()) {
         cap.setPushed(false);
      }
      for (ReadyList card : this.readies) {
         card.setEnabled(true);
      }
      for (StepPill pill : this.pills) {
         pill.setEnabled(true);
         pill.repaint();
      }
      this.offer();
      this.light();
      this.repaint();
   }

   /** Every shortcut's key hears the real keyboard too (a key that has the focus gets the typing). */
   void listen(KeyListener listener) {
      for (KeyCap cap : this.caps.values()) {
         cap.addKeyListener(listener);
      }
   }

   /** A key held down on the real keyboard: its drawn key, if the board has one with that letter, goes down until {@link #letGo}. */
   void echo(int keyCode) {
      Shortcut s = Shortcut.forLetter(keyCode);
      if (s != null && this.caps.containsKey(s)) {
         this.caps.get(s).setPushed(true);
      } else if (keyCode >= KeyEvent.VK_A && keyCode <= KeyEvent.VK_Z) {
         this.echoed = String.valueOf((char) keyCode);
      }
      this.repaint();
   }

   /** The press is over (or the real key let go): the keys come back up. */
   void letGo() {
      if (this.echoed != null) {
         this.echoed = null;
         this.repaint();
      }
      for (KeyCap cap : this.caps.values()) {
         cap.setPushed(false);
      }
   }

   @Override
   protected void paintComponent(Graphics graphics) {
      Graphics2D g = (Graphics2D) graphics;
      g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
      g.setColor(BACK);
      g.fillRect(0, 0, this.getWidth(), this.getHeight());
      this.paintHead(g);
      this.paintSteps(g);

      this.paintMonitor(g);
      g.setColor(DECK);
      g.fillRoundRect(MARGIN, this.head, this.deckW, 2 * PAD + this.layout.length * this.unit, 16, 16);
      g.setFont(new Font("SansSerif", Font.PLAIN, 11));
      for (int row = 0; row < this.layout.length; row++) {
         int tenths = 0;
         for (Slot slot : this.layout[row]) {
            if (slot.shortcut == null && slot.label != null) {
               int[] r = this.bounds(row, tenths, slot.tenths);
               boolean down = slot.label.equals(this.echoed);
               g.setColor(KEY_SIDE);
               g.fillRoundRect(r[0], r[1] + 3, r[2], r[3] - 3, 9, 9);
               g.setColor(down ? KEY_DOWN : KEY);
               g.fillRoundRect(r[0], r[1] + (down ? 3 : 0), r[2], r[3] - 4, 9, 9);
               g.setColor(down ? Color.WHITE : KEY_TEXT);
               g.drawString(slot.label, r[0] + 8, r[1] + 17 + (down ? 3 : 0));
            }
            tenths += slot.tenths;
         }
      }
   }

   /** The picked shortcut as keys ("[logo] + [E]"), its name and what it does; on the right, the count while running. */
   private void paintHead(Graphics2D g) {
      Step step = this.running ? this.run.get(this.stepAt(Math.max(0, this.done - 1))) : null;
      Shortcut head = step != null ? step.shortcut : this.picked;
      if (this.bar.size() > 0 && this.bar.get(0).isVisible()) {   // the step bar: its keys between - and +, and which step it is
         Step edited = this.shown.get(this.editing);
         int y = this.bar.get(0).getY();
         g.setColor(INK);
         g.setFont(new Font("SansSerif", Font.BOLD, 15));
         String keys = StepPill.text(edited);
         g.drawString(keys, MARGIN + 2 + BAR + 28 - g.getFontMetrics().stringWidth(keys) / 2, y + BAR / 2 + 5);
         g.setColor(MUTED);
         g.setFont(new Font("SansSerif", Font.PLAIN, 12));
         String says = "Changing step " + (this.editing + 1) + " of " + this.shown.size() + ": " + edited.label();
         g.drawString(says, this.lap ? MARGIN + 2 + 6 * BAR + 98 : MARGIN + 2, this.lap ? y + BAR / 2 + 5 : y + BAR + 18);
         return;
      }
      if (head == null) {
         return;
      }
      int y = HEAD_Y;
      int x = chip(g, MARGIN + 2, y, null) + 6;
      g.setFont(new Font("SansSerif", Font.BOLD, 16));
      if (head != Shortcut.START) {
         g.setColor(MUTED);
         g.drawString("+", x, y + 21);
         chip(g, x + 18, y, head);
      }
      x = chipsEnd(head);
      g.setColor(MUTED);
      g.setFont(new Font("SansSerif", Font.BOLD, 20));
      g.drawString("\u00d7", x + 4, y + 22);
      if (step != null) {
         g.setColor(KeyCap.ACCENT);
         g.drawString(String.valueOf(step.times), x + TIMES_W + 6, y + 21);
      }
      x += TIMES_W + COUNT_W + 14;
      g.setColor(INK);
      Font title = new Font("SansSerif", Font.BOLD, 17);
      g.setFont(title);
      if (g.getFontMetrics().stringWidth(head.title) > this.getWidth() - MARGIN - x) {   // pocket: "Restore or minimize"
         g.setFont(title.deriveFont(14f));
      }
      g.drawString(head.title, x, y + 13);
      g.setColor(MUTED);
      g.setFont(new Font("SansSerif", Font.PLAIN, 12));
      String does = head.combo() + " " + head.does + ".";
      if (this.pocket && !this.lap) {   // under the keys, the width of the window, in up to two lines
         List<String> lines = wrap(does, g.getFontMetrics(), this.getWidth() - 2 * MARGIN - 4, 2);
         for (int i = 0; i < lines.size(); i++) {
            g.drawString(lines.get(i), MARGIN + 2, y + 50 + 14 * i);
         }
      } else {
         g.drawString(does, x, y + 31);
      }

      String right = this.running ? (this.dry ? "Preview " : "Pressing ") + this.done + " of " + this.total
         : this.lap ? "" : "Double-click a key, or type E 5 Enter";   // a phone has no keys to type on
      g.setFont(new Font("SansSerif", this.running ? Font.BOLD : Font.PLAIN, this.running ? 14 : 11));
      g.setColor(this.running ? KeyCap.ACCENT : MUTED);
      FontMetrics fm = g.getFontMetrics();
      int rx = this.getWidth() - MARGIN - 2 - fm.stringWidth(right);
      if (rx > x + 230) {   // only where it clears the description
         g.drawString(right, rx, y + 13);
      }
   }

   /**
    * The storyboard of steps: each step a frame showing the screen after it, joined by arrows, and faint empty frames
    * for the room left. Over it, what the list is for, or how many steps it has.
    */
   private void paintSteps(Graphics2D g) {
      int x = this.stripX;
      int y = this.stepsY;
      g.setColor(MUTED);
      g.setFont(new Font("SansSerif", Font.BOLD, 11));
      g.drawString("STEPS", x, y + 14);
      g.setFont(new Font("SansSerif", Font.PLAIN, 12));
      int n = this.shown.size();
      String says = this.showing && this.friend ? (this.pocket ? "A friend sent this list: watch the little monitor" : "A friend sent you this list: watch it play on the little monitor, then Preview it or DO IT!!!")
         : this.recording ? (this.pocket ? "Recording: tap keys, Done when done" : "Recording: each key you tap goes on the list (tap it again to count it twice). Done stops.")
         : this.dared() && !this.matched ? (this.pocket ? "A friend dares you: make their screen" : "A friend dares you to make their screen in " + presses(this.goals[0].steps) + (presses(this.goals[0].steps) == 1 ? " press" : " presses") + ": point at the dare to see it big.")
         : this.goal >= 0 ? (this.matched ? (this.pocket ? "Matched! Tap the goal for the next" : "Matched: the little monitor shows the goal's screen. Click the goal for the next one.")
            : this.pocket ? "Match: make the goal's screen" : "Match: list keys until the little monitor shows the goal's screen (point at the goal to see it big).")
         : this.tidyButton.isVisible() ? ""
         : this.tidied != null ? this.tidied
         : n == 0 ? (this.pocket ? "Add step, or start from a ready list:" : "Add step lists the picked key, or start from a ready list; DO IT!!! presses it in order.")
         : n + " of " + WindowsEWindow.MAX_STEPS + (this.pocket ? ": tap one to change it, drag to reorder" : ", each frame the screen after it: point at one to see it bigger, drag one to reorder");
      g.setColor(this.recording ? WindowsEWindow.RECORDING : this.goal >= 0 && this.matched || this.tidied != null ? TIDY_EDGE : this.showing && this.friend ? KeyCap.ACCENT : MUTED);
      g.drawString(says, x + 48, y + 14);
      for (int i = 0; i < WindowsEWindow.MAX_STEPS; i++) {
         java.awt.Rectangle r = this.frame(i);
         if (i >= n && (n > 0 || this.goal >= 0)) {   // room for more (an empty list has its ready lists there)
            g.setColor(new Color(222, 226, 234));
            g.drawRoundRect(r.x, r.y, r.width - 1, r.height - 1, 12, 12);
         } else if (i < n - 1 && (i + 1) % this.cols != 0) {
            g.setColor(MUTED);
            g.setFont(StepPill.FONT);
            g.drawString(">", r.x + r.width + FRAME_GAP / 2 - 3, r.y + (r.height - 20) / 2 + 4);
         }
      }
   }

   private void repaintMonitor() {
      this.repaint(this.monitorX, this.head, this.monitorW, this.screenH + 2 * BEZEL);
   }

   /** Beside the keyboard, a little monitor showing what the presses do, and under it the same in words. */
   private void paintMonitor(Graphics2D g) {
      boolean hinted = this.hint != null && !this.running;
      Screen screen = this.peek >= 0 ? Screen.after(this.shown.subList(0, this.peek + 1))
         : hinted ? this.hint.after : this.live != null ? this.live : this.after;
      int x = this.monitorX;
      int y = this.head;
      int mw = this.monitorW;
      int sh = this.screenH;
      g.setColor(DECK);
      g.fillRoundRect(x, y, mw, sh + 2 * BEZEL, 10, 10);
      g.fillRect(x + mw / 2 - 10, y + sh + 2 * BEZEL, 20, 10);
      g.fillRoundRect(x + mw / 2 - 36, y + sh + 2 * BEZEL + 10, 72, 5, 4, 4);
      if (reducedMotion()) {
         MiniScreen.paint(g, screen, x + BEZEL, y + BEZEL, this.screenW, sh);
         this.glide.stop();
      } else {
         long now = System.currentTimeMillis();
         MiniScreen.paint(g, screen, x + BEZEL, y + BEZEL, this.screenW, sh, this.motion, now);
         if (this.motion.settle(now)) {
            this.glide.start();
         } else {
            this.glide.stop();
         }
      }

      String label = this.swiping != null ? "LET GO FOR " + this.swiping.combo().toUpperCase()
         : this.dragged != null ? "IF DROPPED THERE" : this.peek >= 0 ? "AFTER STEP " + (this.peek + 1) + " OF " + this.shown.size()
         : hinted ? (this.goal >= 0 ? "GOAL: " : "READY LIST: ") + this.hint.name.toUpperCase()
         : this.showing ? "WHAT DO IT!!! WILL DO"
         : this.running ? (this.dry ? "PREVIEW, NO KEYS PRESSED" : "PRESSING")
         : this.live != null ? (this.dry ? "PREVIEW" : "WHAT IT DID") : "AFTER DO IT!!!";
      g.setColor(this.running || this.showing ? KeyCap.ACCENT : MUTED);
      g.setFont(new Font("SansSerif", Font.BOLD, 11));
      int ty = y + sh + 2 * BEZEL + 30;
      g.drawString(label, x, ty);
      if (label.equals("AFTER DO IT!!!")) {   // the screen takes taps and swipes: say so where it fits
         int lw = g.getFontMetrics().stringWidth(label);
         g.setFont(new Font("SansSerif", Font.PLAIN, 11));
         String more = "tap or swipe";
         int room = mw + MARGIN - 2;   // as wide as the words under it
         int tw = g.getFontMetrics().stringWidth(more);
         if (lw + 8 + tw <= room) {
            g.setColor(KeyCap.ACCENT);
            g.drawString(more, x + room - tw, ty);
         }
      }
      g.setColor(INK);
      g.setFont(new Font("SansSerif", Font.PLAIN, 11));
      FontMetrics fm = g.getFontMetrics();
      List<String> lines = wrap(screen.summary(), fm, mw + MARGIN - 2, this.pocket ? 4 : 3);
      for (int i = 0; i < lines.size(); i++) {
         g.drawString(lines.get(i), x, ty + 15 * (i + 1));
      }
   }

   /** Text broken into lines of at most width pixels, at most max lines (the last one ending "..." if cut). */
   static List<String> wrap(String text, FontMetrics fm, int width, int max) {
      List<String> lines = new ArrayList<>();
      String line = "";
      for (String word : text.split(" ")) {
         String next = line.isEmpty() ? word : line + " " + word;
         if (fm.stringWidth(next) <= width || line.isEmpty()) {
            line = next;
         } else {
            lines.add(line);
            line = word;
         }
      }
      lines.add(line);
      if (lines.size() > max) {
         lines = new ArrayList<>(lines.subList(0, max));
         lines.set(max - 1, lines.get(max - 1) + "...");
      }
      return lines;
   }

   /** Where the head's keys for shortcut end: the Windows logo, then "+" and its own key. */
   private static int chipsEnd(Shortcut shortcut) {
      int logo = MARGIN + 2 + chipWidth(null);
      return shortcut == Shortcut.START ? logo : logo + 6 + 18 + chipWidth(shortcut);
   }

   private static int chipWidth(Shortcut shortcut) {
      return shortcut == null || shortcut.legend.isEmpty() ? 32 : Math.max(32, 16 + shortcut.legend.length() * 10);
   }

   /** A small key: the Windows logo (shortcut null) or the shortcut's key. Returns where it ends. */
   private static int chip(Graphics2D g, int x, int y, Shortcut shortcut) {
      int w = chipWidth(shortcut);
      g.setColor(new Color(205, 210, 220));
      g.fillRoundRect(x, y + 2, w, 32, 8, 8);
      g.setColor(Color.WHITE);
      g.fillRoundRect(x, y, w, 30, 8, 8);
      g.setColor(new Color(170, 176, 190));
      g.drawRoundRect(x, y, w - 1, 30, 8, 8);
      if (shortcut == null) {
         KeyCap.paintLogo(g, x + 8, y + 7, 16, KeyCap.ACCENT);
      } else if (shortcut.legend.isEmpty()) {
         KeyCap.paintArrow(g, shortcut, x + w / 2, y + 15, INK);
      } else {
         g.setColor(INK);
         g.setFont(new Font("SansSerif", Font.BOLD, 15));
         FontMetrics fm = g.getFontMetrics();
         g.drawString(shortcut.legend, x + (w - fm.stringWidth(shortcut.legend)) / 2, y + 20);
      }
      return x + w;
   }
}
