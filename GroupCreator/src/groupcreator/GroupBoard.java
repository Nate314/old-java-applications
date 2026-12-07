package groupcreator;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import javax.swing.JPanel;
import javax.swing.Timer;

/**
 * The board under the inputs. In Groups it deals the newest round onto one card per group, marks the people who were
 * together before, labels each member's role, and swaps two names when one is dragged onto the other (or two names of
 * different groups are clicked one after the other). Partner chart shows, for every pair in the class, how many rounds put them in one group. Pick someone
 * spins a wheel of the class that lands on someone who has not had a turn yet. Roll call marks who is away today and which names are kept apart.
 * Its buttons run along the bottom, and change with the view.
 */
@SuppressWarnings("serial")
public class GroupBoard extends JPanel {
   static final int WIDTH = 760;
   static final int HEIGHT = 440;
   private static final int HEADER = 50;
   private static final int BAR = 50;
   private static final int GAP = 12;
   private static final int FLY_MS = 260;
   /** The height kept under the cards for the rounds timeline. */
   private static final int TIMELINE = 24;
   /** The key of the Newest button: Esc. */
   private static final char ESC = 27;

   static final Color DESK = new Color(236, 230, 218);
   static final Color INK = new Color(40, 44, 52);
   static final Color MUTED = new Color(110, 112, 120);
   static final Color FRESH = new Color(38, 128, 78);
   static final Color AGAIN = new Color(214, 132, 20);
   static final Color AGAIN_FILL = new Color(255, 236, 200);
   static final Color PICKED = new Color(255, 222, 102);
   static final Color ERROR = new Color(190, 52, 44);
   private static final Color[] CARD_COLORS = {
      new Color(66, 120, 212), new Color(220, 92, 70), new Color(46, 150, 100), new Color(150, 92, 200),
      new Color(230, 160, 30), new Color(40, 150, 170), new Color(210, 80, 140), new Color(110, 120, 60)
   };

   /** Soft fills for the role tags, in the order of {@link Roles#NAMES}. */
   private static final Color[] ROLE_COLORS = {
      new Color(255, 224, 140), new Color(190, 222, 255), new Color(196, 236, 200), new Color(226, 208, 250), new Color(255, 206, 214),
   };
   private static final Font TITLE = new Font("SansSerif", Font.BOLD, 15);
   private static final Font TEXT = new Font("SansSerif", Font.PLAIN, 13);
   static final Font BOLD = new Font("SansSerif", Font.BOLD, 13);
   private static final Font SMALL = new Font("SansSerif", Font.PLAIN, 11);
   private static final Font CLOCK = new Font("SansSerif", Font.BOLD, 22);

   /** What the board's buttons and edits ask the window to do. */
   public interface Actions {
      void newRound();

      void reshuffle();

      void clearHistory();

      /** Round {@code from}'s groups, dealt again as a new round (Look back's Use again). */
      void reuse(int from);

      /** The newest round was changed by hand (two names swapped). */
      void edited(List<List<String>> groups);

      /** The names typed in the names field now (the wheel follows the field, not only the saved rounds). */
      List<String> classNames();

      /** The min and max typed now, or null when they are not whole numbers (the board previews round 1 with them). */
      int[] sizes();

      /** A size was picked on the board before round 1: put min and max in their fields. */
      void setSizes(int min, int max);

      /** The wheel picked someone, or a pick was put back or forgotten: save the class. */
      void picksChanged();

      /** Someone was marked away or here, or a keep-apart rule was added or removed: save the class. */
      void rulesChanged();

      /** The roles were shown or hidden: save the class. */
      void rolesShown(boolean shown);

      /** The work time's length changed: save the class. */
      void workChanged();

      /** Present was turned on or off: the window gives the board the whole screen, or puts the inputs back. */
      void present(boolean on);

      /** Share: copy the newest round, to send to the class. */
      default void share() {
      }

      /** Leave a round that came by link for the class kept here. */
      default void ownClass() {
      }
   }

   private final class Button {
      final char key;
      final Runnable action;
      final Rectangle bounds = new Rectangle();
      String label;
      boolean enabled = true;
      /** A switch that is on: drawn filled. */
      boolean on;

      Button(String label, char key, Runnable action) {
         this.label = label;
         this.key = key;
         this.action = action;
      }
   }

   private final PartnerHistory history;
   private final PickBag picks;
   private final ClassRules rules;
   private final Actions actions;
   private final List<Button> groupButtons = new ArrayList<>();
   private final List<Button> pickButtons = new ArrayList<>();
   private final List<Button> rollButtons = new ArrayList<>();
   private final List<Button> backButtons = new ArrayList<>();
   private final Button earlier;
   private final Button keepApartButton;
   private final Button reshuffle;
   private final Button chartButton;
   private final Button clear;
   private final Button rolesButton;
   private final Button workButton;
   /** The work-time countdown (the window gives it the class's own, with its saved length). */
   WorkTimer work = new WorkTimer();
   private Timer workTick;
   private final Rectangle workLess = new Rectangle();
   private final Rectangle workMore = new Rectangle();
   /** The newest round's team points (the window gives it the class's own), and each card's + and - in the last paint. */
   TeamPoints points = new TeamPoints();
   /** The newest round's groups' topics (the window gives it the class's own). */
   Topics topics = new Topics();
   private Rectangle[] plusButtons = new Rectangle[0];
   private Rectangle[] minusButtons = new Rectangle[0];
   /** The + or - under the pointer: its group, and whether it is the +. */
   private int hoverPoint = -1;
   private boolean hoverPlus;
   /** The group whose "+1" rises from its score, and since when. */
   private int flashGroup = -1;
   private long flashStart;
   private static final int FLASH_MS = 700;
   static final Color GOLD = new Color(232, 172, 24);
   private static final Color[] MEDALS = {GOLD, new Color(176, 182, 192), new Color(196, 124, 64)};
   /** Results: the newest round's groups on a podium, rising since resultsStart (0 when risen at once). */
   private boolean results;
   private long resultsStart;
   private boolean cheered;
   private final Rectangle resultsPill = new Rectangle();
   private final List<Button> resultsButtons = new ArrayList<>();
   private static final int RISE_MS = 450;
   private static final int RISE_GAP = 400;
   private static final int CONFETTI_MS = 2800;
   private final Button spin;
   private final Button putBack;
   private final Button startOver;
   private final PickWheel wheel;
   private final Random random = new Random();
   private boolean picking;
   private boolean rollCall;
   /** Whether the cards label each member's role (see {@link Roles}). */
   boolean roles;
   /** Present: the groups or the wheel drawn as large as fit, without the button bar, for a projector. */
   private boolean presenting;
   /** How much the board is enlarged while presenting (mouse positions are divided by it). */
   private double scale = 1;
   private final Rectangle presentButton = new Rectangle();
   private final Rectangle shareButton = new Rectangle();
   /** The number of the round shown when it came by link (see {@link Handout}), or 0: it is only read, and nothing is saved. */
   private int handoutRound;
   private final List<Button> handoutButtons = new ArrayList<>();
   /** The message is good news (a copy that worked), drawn green instead of red. */
   private boolean messageGood;
   /** A board narrower than this (a phone held upright) wraps the header's line, the button bar, and stacks Pick someone and Roll call. */
   private static final int NARROW = 560;
   private boolean narrow;
   /** The header's and the button bar's heights in the last paint: taller on a narrow board. */
   private int headerHeight = HEADER;
   private int barHeight = BAR;
   /** The bar's buttons were wrapped onto rows (and drawn without their key letters); its padding. */
   private boolean barWrapped;
   private boolean barKeys = true;
   private int barPad = 12;

   // Roll call: the name tiles, the keep-apart list beside them, and the keyboard's place among the tiles.
   private boolean keepApart;
   private String linkFrom;
   private List<String> tileNames = Collections.emptyList();
   private Rectangle[] tiles = new Rectangle[0];
   private int tileColumns = 1;
   private List<String[]> ruleList = Collections.emptyList();
   private Rectangle[] ruleRows = new Rectangle[0];
   private int focus = -1;
   private boolean keyboard;

   private List<List<String>> groups = Collections.emptyList();
   /** Before round 1: where each name of the class sits on the board, and the Deal round 1 button. */
   private final Map<String, Rectangle> pile = new HashMap<>();
   private final Rectangle dealButton = new Rectangle();
   /** Before round 1: the size chips under the pile ({min, max} each) and where they were drawn. */
   private List<int[]> sizeChoices = Collections.emptyList();
   private Rectangle[] sizeChips = new Rectangle[0];
   /** Where round 1's names fly from: their places in the class before the deal (null for later rounds). */
   private Map<String, Rectangle> dealFrom;
   /** Looking back: the number of the earlier round shown, or 0 while the newest is shown. */
   private int shownRound;
   /** The round the newest round's groups were taken from by Use again, or 0. */
   private int reusedFrom;
   /** The rounds timeline under the cards: the round number and place of each dot drawn. */
   private int[] dotRounds = new int[0];
   private Rectangle[] dots = new Rectangle[0];
   /** The rounds before the one shown, for marking who meets again. */
   private PartnerHistory before = new PartnerHistory();
   private List<String> names = Collections.emptyList();
   private String message;
   private boolean chart;
   private boolean clearArmed;
   private long dealStart;
   private int dealStep = 45;
   private final Timer dealTimer;

   private Rectangle[][] chips = new Rectangle[0][];
   private int pickedGroup = -1;
   private int pickedIndex = -1;
   private int hoverGroup = -1;
   private int hoverIndex = -1;
   private int mouseX = -1;
   private int mouseY = -1;
   /** A name pressed on a card: its group and place, where it was pressed, and whether it is being dragged yet. */
   private int dragGroup = -1;
   private int dragIndex = -1;
   private int pressX;
   private int pressY;
   private boolean dragging;
   /** The name pressed was already picked: a press and release without a drag lets it go. */
   private boolean pressedPicked;
   /** After a swap (or a drop on no name): where names were drawn, so they glide into their places. */
   private final Map<String, Rectangle> glideFrom = new HashMap<>();
   private long glideStart;

   public GroupBoard(PartnerHistory history, PickBag picks, ClassRules rules, Actions actions) {
      this.history = history;
      this.picks = picks;
      this.rules = rules;
      this.actions = actions;
      setPreferredSize(new Dimension(WIDTH, HEIGHT));
      setFocusable(true);
      wheel = new PickWheel(this::repaint, CARD_COLORS);
      List<Button> buttons = groupButtons;
      buttons.add(new Button("New round", 'n', actions::newRound));
      reshuffle = new Button("Reshuffle", 'r', actions::reshuffle);
      buttons.add(reshuffle);
      workButton = new Button("", 'w', () -> {
         if (work.running()) {
            work.stop();
         } else {
            work.start(System.currentTimeMillis());
            workTick.start();
         }
      });
      buttons.add(workButton);
      chartButton = new Button("Partner chart", 'c', () -> {
         chart = !chart;
         unpick();
      });
      buttons.add(chartButton);
      buttons.add(new Button("Pick someone", 'p', () -> {
         picking = true;
         unpick();
      }));
      buttons.add(new Button("Roll call", 'a', () -> {
         rollCall = true;
         unpick();
      }));
      rollButtons.add(new Button("Everyone here", 'e', () -> {
         rules.everyoneHere();
         actions.rulesChanged();
      }));
      keepApartButton = new Button("Keep apart", 'k', () -> {
         keepApart = !keepApart;
         linkFrom = null;
      });
      rollButtons.add(keepApartButton);
      rollButtons.add(new Button("Make groups", 'n', actions::newRound));
      rollButtons.add(new Button("Groups", 'a', () -> {
         rollCall = false;
         keepApart = false;
         linkFrom = null;
      }));
      earlier = new Button("Earlier", '<', () -> lookAt(current() - 1));
      backButtons.add(earlier);
      backButtons.add(new Button("Later", '>', () -> lookAt(current() + 1)));
      backButtons.add(new Button("Use again", 'u', () -> actions.reuse(shownRound)));
      backButtons.add(new Button("New round", 'n', actions::newRound));
      backButtons.add(new Button("Newest", ESC, () -> lookAt(history.size())));
      spin = new Button("Spin", 's', this::spin);
      pickButtons.add(spin);
      putBack = new Button("Put back", 'b', () -> {
         wheel.reset();
         picks.putBack(actions.classNames());
         actions.picksChanged();
      });
      pickButtons.add(putBack);
      startOver = new Button("Start over", 'o', () -> {
         wheel.reset();
         picks.clear();
         actions.picksChanged();
      });
      pickButtons.add(startOver);
      pickButtons.add(new Button("Groups", 'p', () -> {
         wheel.finish();
         picking = false;
      }));
      rolesButton = new Button("Roles", 'o', () -> {
         roles = !roles;
         actions.rolesShown(roles);
      });
      buttons.add(rolesButton);
      clear = new Button("Clear history", 'x', () -> {
         if (clearArmed) {
            clearArmed = false;
            actions.clearHistory();
         } else {
            clearArmed = true;
         }
      });
      buttons.add(clear);
      handoutButtons.add(new Button("Open my own class", 'm', actions::ownClass));
      resultsButtons.add(new Button("Groups", 'q', () -> results = false));
      resultsButtons.add(new Button("New round", 'n', actions::newRound));
      workTick = new Timer(250, event -> {
         if (work.ring(System.currentTimeMillis())) {
            wheel.sound.chime();
         }
         if (!work.running()) {
            ((Timer) event.getSource()).stop();
         }
         repaint();
      });
      dealTimer = new Timer(16, event -> {
         if (results && !cheered && resultsStart > 0 && System.currentTimeMillis() - resultsStart >= resultsLand()) {
            cheered = true;
            if (isShowing()) {
               wheel.sound.chime();   // first place has landed (a board on no screen, as in a self-check, stays quiet)
            }
         }
         if (!dealing() && !gliding() && !flashing() && !celebrating()) {
            ((Timer) event.getSource()).stop();
         }
         repaint();
      });

      MouseAdapter mouse = new MouseAdapter() {
         @Override
         public void mousePressed(MouseEvent event) {
            requestFocusInWindow();
            keyboard = false;
            press((int) (event.getX() / scale), (int) (event.getY() / scale));
            repaint();
         }

         @Override
         public void mouseMoved(MouseEvent event) {
            mouseX = (int) (event.getX() / scale);
            mouseY = (int) (event.getY() / scale);
            repaint();
         }

         @Override
         public void mouseDragged(MouseEvent event) {
            mouseX = (int) (event.getX() / scale);
            mouseY = (int) (event.getY() / scale);
            if (dragGroup >= 0 && Math.abs(mouseX - pressX) + Math.abs(mouseY - pressY) > 5) {
               dragging = true;
            }
            repaint();
         }

         @Override
         public void mouseReleased(MouseEvent event) {
            release((int) (event.getX() / scale), (int) (event.getY() / scale));
            repaint();
         }

         @Override
         public void mouseExited(MouseEvent event) {
            mouseX = -1;
            mouseY = -1;
            repaint();
         }
      };
      addMouseListener(mouse);
      addMouseMotionListener(mouse);
      addKeyListener(new KeyAdapter() {
         @Override
         public void keyPressed(KeyEvent event) {
            key(event);
            repaint();
         }
      });
   }

   /** Shows the newest round of the history, dealt card by card when {@code deal} is set. */
   public void showRound(List<String> roster, boolean deal) {
      names = new ArrayList<>(roster);
      groups = history.last();
      shownRound = 0;
      results = false;
      reusedFrom = 0;
      if (deal) {
         picking = false;
         rollCall = false;
         keepApart = false;
         linkFrom = null;
      }
      before = history.first(history.size() - 1);
      message = null;
      clearArmed = false;
      unpick();
      glideFrom.clear();
      if (deal && !groups.isEmpty()) {
         chart = false;
      }
      // With reduced motion on, the names are in their groups at once.
      if (deal && !groups.isEmpty() && !reducedMotion()) {
         int count = 0;
         for (List<String> group : groups) {
            count += group.size();
         }
         // A big class is dealt faster, so the whole deal takes about two seconds at most.
         dealStep = Math.max(8, Math.min(45, 1700 / Math.max(1, count)));
         dealStart = System.currentTimeMillis();
         dealFrom = history.size() == 1 && !pile.isEmpty() ? new HashMap<>(pile) : null;
         dealTimer.start();
      } else {
         dealStart = 0;
      }
      repaint();
   }

   /** Shows a message (why groups could not be made) in place of the round's summary. */
   public void showMessage(String text) {
      message = text;
      messageGood = false;
      repaint();
   }

   /** Shows good news (the groups were copied) in place of the round's summary, until the next press. */
   public void showNotice(String text) {
      message = text;
      messageGood = true;
      repaint();
   }

   /** The round shown came by link as round {@code round}: it is read, not changed; call after showRound. */
   public void handout(int round) {
      handoutRound = round;
      repaint();
   }

   /** Says the newest round is round {@code from}'s groups dealt again (0 when it is not); call after showRound. */
   public void dealtAgain(int from) {
      reusedFrom = from;
      repaint();
   }

   /** The number of the round shown (the newest when not looking back). */
   private int current() {
      return shownRound > 0 ? shownRound : history.size();
   }

   /** Looks back at round {@code n} (kept within 1 and the newest; the newest ends looking back). */
   private void lookAt(int n) {
      int newest = history.size();
      if (newest == 0) {
         return;
      }
      n = Math.max(1, Math.min(newest, n));
      shownRound = n == newest ? 0 : n;
      groups = history.round(n);
      before = history.first(n - 1);
      dealStart = 0;
      message = null;
      unpick();
      repaint();
   }

   private boolean dealing() {
      return dealStart > 0 && System.currentTimeMillis() - dealStart < (long) (dealOrder().size() - 1) * dealStep + FLY_MS;
   }

   private void unpick() {
      pickedGroup = -1;
      pickedIndex = -1;
      dragGroup = -1;
      dragIndex = -1;
      dragging = false;
   }

   private boolean gliding() {
      return !glideFrom.isEmpty() && System.currentTimeMillis() - glideStart < FLY_MS;
   }

   private boolean flashing() {
      return flashGroup >= 0 && System.currentTimeMillis() - flashStart < FLASH_MS;
   }

   /** Team points are given on the newest round's cards (not an earlier round's, or one that came by link). */
   private boolean scoring() {
      return handoutRound == 0 && shownRound == 0 && !groups.isEmpty() && !picking && !chart && !rollCall && !results;
   }

   /** Results (Q) are offered on the newest round's cards once a group has a point. */
   boolean resultsOffered() {
      return scoring() && !points.isEmpty();
   }

   /** Shows the results: the podium rises third place first and the winners last, with a chime and confetti (at once with reduced motion on). */
   private void openResults() {
      results = true;
      unpick();
      message = null;
      clearArmed = false;
      cheered = reducedMotion();
      resultsStart = cheered ? 0 : System.currentTimeMillis();
      if (!cheered) {
         dealTimer.start();
      } else if (isShowing()) {
         wheel.sound.chime();
      }
   }

   boolean showingResults() {
      return results;
   }

   /** When first place lands, in ms after the results open. */
   private long resultsLand() {
      return (long) (Math.min(3, groups.size()) - 1) * RISE_GAP + RISE_MS;
   }

   private boolean celebrating() {
      return results && resultsStart > 0 && System.currentTimeMillis() - resultsStart < resultsLand() + CONFETTI_MS;
   }

   /** A point for group c, with a "+1" rising from its score (not with reduced motion on), saved with the class. */
   private void givePoint(int c) {
      if (!points.add(c)) {
         return;
      }
      if (!reducedMotion()) {
         flashGroup = c;
         flashStart = System.currentTimeMillis();
         dealTimer.start();
      }
      actions.picksChanged();
   }

   /** Where group c's + (or -) was drawn in the last paint, for the self-check; empty when it was not drawn. */
   Rectangle pointButton(int c, boolean plus) {
      Rectangle[] buttons = plus ? plusButtons : minusButtons;
      return c < buttons.length ? buttons[c] : new Rectangle();
   }

   /** Where the name held in a drag is drawn: under the pointer, as far from it as where it was pressed. */
   private Rectangle held() {
      Rectangle slot = chips[dragGroup][dragIndex];
      return new Rectangle(slot.x + mouseX - pressX, slot.y + mouseY - pressY, slot.width, slot.height);
   }

   /** The group and place of the name at (x, y) on the cards, or null. */
   private int[] chipAt(int x, int y) {
      for (int g = 0; g < chips.length; g++) {
         for (int k = 0; k < chips[g].length; k++) {
            if (chips[g][k] != null && chips[g][k].contains(x, y)) {
               return new int[] {g, k};
            }
         }
      }
      return null;
   }

   /** The name under the pointer that the dragged name would swap with (not itself), or null. */
   private int[] dropTarget() {
      int[] at = chipAt(mouseX, mouseY);
      return at == null || (at[0] == dragGroup && at[1] == dragIndex) ? null : at;
   }

   /** The end of a press on a name: a drag swaps it with the name it was dropped on; a click on a picked name lets it go. */
   private void release(int x, int y) {
      if (dragGroup < 0 || dragGroup >= chips.length || dragIndex >= chips[dragGroup].length) {
         dragGroup = -1;
         dragging = false;
         return;
      }
      if (!dragging) {
         dragGroup = -1;
         if (pressedPicked) {
            unpick();
         }
         return;
      }
      mouseX = x;
      mouseY = y;
      int[] target = dropTarget();
      Rectangle held = held();
      String name = groups.get(dragGroup).get(dragIndex);
      if (target != null) {
         swap(dragGroup, dragIndex, held, target[0], target[1]);
      } else {
         unpick();
         glide(name, held);   // dropped on no name: it slides back to its place
      }
   }

   /** Name k of group c trades places (and roles) with name k2 of group c2; both glide over from where they were drawn. */
   private void swap(int c, int k, Rectangle from, int c2, int k2) {
      List<List<String>> swapped = PartnerHistory.copy(groups);
      String a = swapped.get(c).get(k);
      String b = swapped.get(c2).get(k2);
      swapped.get(c).set(k, b);
      swapped.get(c2).set(k2, a);
      Rectangle other = chips[c2][k2];
      unpick();
      actions.edited(swapped);
      glide(a, from);
      glide(b, other);
   }

   /** The name slides from where it is drawn now into its place (at once with reduced motion on). */
   private void glide(String name, Rectangle from) {
      if (reducedMotion()) {
         return;
      }
      glideFrom.put(name, new Rectangle(from));
      glideStart = System.currentTimeMillis();
      dealTimer.start();
   }

   /** The site's reduced-motion setting (null, so false, on the desktop). */
   private static boolean reducedMotion() {
      return Boolean.TRUE.equals(Toolkit.getDefaultToolkit().getDesktopProperty("oldjava.reducedMotion"));
   }

   private List<Button> buttons() {
      return handoutRound > 0 ? handoutButtons : results ? resultsButtons : picking ? pickButtons : rollCall ? rollButtons : shownRound > 0 ? backButtons : groupButtons;
   }

   /** Where the bar's buttons were laid out in the last paint (for NarrowCheck). */
   Rectangle[] barBounds() {
      List<Rectangle> bounds = new ArrayList<>();
      for (Button button : buttons()) {
         bounds.add(button.bounds);
      }
      return bounds.toArray(new Rectangle[0]);
   }

   /** Picks someone who has not had a turn yet, and spins the wheel to them. */
   private void spin() {
      if (wheel.spinning()) {
         return;
      }
      List<String> names = rules.present(actions.classNames());
      List<String> pool = picks.pool(names);
      String name = picks.pick(names, random);
      if (name == null) {
         return;
      }
      wheel.spin(pool, name);
      if (reducedMotion()) {
         wheel.finish();   // lands on the name at once
      }
      actions.picksChanged();
   }

   private void press(int x, int y) {
      if (work.running() && (workLess.contains(x, y) || workMore.contains(x, y))) {
         adjustWork(workMore.contains(x, y) ? 1 : -1);
         return;
      }
      if (presentable() && presentButton.contains(x, y)) {
         present(!presenting);
         return;
      }
      if (shareButton.contains(x, y)) {
         actions.share();
         return;
      }
      if (resultsPill.contains(x, y)) {
         openResults();
         return;
      }
      if (!presenting && y >= getHeight() - barHeight) {
         for (Button button : buttons()) {
            if (button.enabled && button.bounds.contains(x, y)) {
               if (button != clear) {
                  clearArmed = false;
               }
               button.action.run();
               return;
            }
         }
         return;
      }
      clearArmed = false;
      message = null;
      if (results) {
         resultsStart = Math.min(resultsStart, 1);   // a click has the podium up at once
         return;
      }
      if (rollCall) {
         pressRollCall(x, y);
         return;
      }
      if (picking) {
         if (wheel.spinning()) {
            wheel.finish();
         } else if (wheel.contains(x, y)) {
            spin();
         }
         return;
      }
      if (dealing()) {
         dealStart = 1;   // finish the deal
         return;
      }
      if (chart) {
         return;
      }
      if (scoring()) {
         for (int c = 0; c < Math.min(groups.size(), plusButtons.length); c++) {
            if (grown(plusButtons[c]).contains(x, y)) {
               givePoint(c);
               return;
            }
            if (grown(minusButtons[c]).contains(x, y)) {
               if (points.remove(c)) {
                  actions.picksChanged();
               }
               return;
            }
         }
      }
      for (int i = 0; i < dots.length; i++) {
         if (dots[i].contains(x, y)) {
            lookAt(dotRounds[i]);
            return;
         }
      }
      if (groups.isEmpty()) {
         for (int i = 0; i < sizeChips.length; i++) {
            if (sizeChips[i].contains(x, y)) {
               actions.setSizes(sizeChoices.get(i)[0], sizeChoices.get(i)[1]);
               return;
            }
         }
      }
      if (groups.isEmpty() && (dealButton.contains(x, y) || pileContains(x, y))) {
         actions.newRound();
         return;
      }
      if (shownRound > 0) {
         return;   // an earlier round is only looked at; Use again deals it as a new round
      }
      if (handoutRound > 0) {
         // A round that came by link: a tap on a name finds its group, and nothing is swapped.
         int[] mine = chipAt(x, y);
         unpick();
         if (mine != null) {
            pickedGroup = mine[0];
            pickedIndex = mine[1];
         }
         return;
      }
      int[] at = chipAt(x, y);
      if (at == null) {
         unpick();
         return;
      }
      if (pickedGroup >= 0 && pickedGroup != at[0]) {
         // The second click: a name of another group swaps with the picked one.
         swap(pickedGroup, pickedIndex, chips[pickedGroup][pickedIndex], at[0], at[1]);
         return;
      }
      // The first click picks a name (a second click on it lets go), and holding it starts a drag.
      pressedPicked = pickedGroup == at[0] && pickedIndex == at[1];
      pickedGroup = at[0];
      pickedIndex = at[1];
      dragGroup = at[0];
      dragIndex = at[1];
      pressX = x;
      pressY = y;
      dragging = false;
   }

   private void key(KeyEvent event) {
      if (handoutRound > 0) {
         // A round that came by link is only read: M opens the class kept here, Esc lets the found name go.
         if (event.getKeyCode() == KeyEvent.VK_ESCAPE) {
            unpick();
         } else if (Character.toLowerCase(event.getKeyChar()) == 'm') {
            actions.ownClass();
         }
         return;
      }
      if (rollCall && rollCallKey(event)) {
         return;
      }
      if (results && (event.getKeyCode() == KeyEvent.VK_ESCAPE || Character.toLowerCase(event.getKeyChar()) == 'q')) {
         results = false;
         return;
      }
      if (Character.toLowerCase(event.getKeyChar()) == 'q' && resultsOffered()) {
         openResults();
         return;
      }
      if (!picking && !chart && !results && (event.getKeyCode() == KeyEvent.VK_LEFT || event.getKeyCode() == KeyEvent.VK_RIGHT)) {
         lookAt(current() + (event.getKeyCode() == KeyEvent.VK_LEFT ? -1 : 1));
         return;
      }
      if (event.getKeyCode() == KeyEvent.VK_ESCAPE) {
         if (shownRound > 0) {
            lookAt(history.size());
         } else if (pickedGroup < 0 && presenting) {
            present(false);
         }
         unpick();
         clearArmed = false;
         return;
      }
      char key = Character.toLowerCase(event.getKeyChar());
      if (key == 'f' && presentable()) {
         present(!presenting);
         return;
      }
      if (key == 'g' && sharable()) {
         actions.share();
         return;
      }
      if (key == '+' || key == '=' || key == '-') {
         adjustWork(key == '-' ? -1 : 1);
         return;
      }
      // On the newest round's cards, 1 to 9 give that group a point, and Backspace takes back the last one given.
      if (scoring() && event.getKeyCode() == KeyEvent.VK_BACK_SPACE) {
         if (points.takeBack() >= 0) {
            actions.picksChanged();
         }
         return;
      }
      if (scoring() && key >= '1' && key <= '9' && key - '1' < groups.size()) {
         givePoint(key - '1');
         return;
      }
      if (key == ' ') {
         key = picking ? 's' : 'n';
      }
      // Before round 1, 2 to 6 pick that size's chip.
      if (!picking && !chart && !rollCall && groups.isEmpty()) {
         for (int[] choice : sizeChoices) {
            if (key == (char) ('0' + choice[0])) {
               actions.setSizes(choice[0], choice[1]);
               return;
            }
         }
      }
      for (Button button : buttons()) {
         if (button.key == key && button.enabled) {
            if (button != clear) {
               clearArmed = false;
            }
            if (presenting && (button == chartButton || button.key == 'a')) {
               present(false);   // the chart and the roll call are for the teacher's screen
            }
            button.action.run();
            return;
         }
      }
   }

   /** Present is offered in Groups and Pick someone (not in the partner chart or the roll call). */
   private boolean presentable() {
      return !rollCall && !chart && handoutRound == 0;
   }

   /** Share is offered for the newest round on its cards (not while presenting it, or looking back). */
   private boolean sharable() {
      return presentable() && !presenting && !picking && !results && shownRound == 0 && !groups.isEmpty();
   }

   private void present(boolean on) {
      presenting = on;
      clearArmed = false;
      unpick();
      actions.present(on);
   }

   /**
    * How much to enlarge a w x h board while presenting: the groups by what draws the names largest, the enlargement
    * times the row the cards then grow to (see {@link #tallest}), the wheel (or the empty deck) as much as its 760 x
    * 390 view fits. Never less than 1 or more than 4.
    */
   static double presentScale(int w, int h, int count, int longest, boolean wheel) {
      if (wheel || count == 0) {
         return Math.max(1, Math.min(4, Math.min(w / (double) WIDTH, h / (double) (HEIGHT - BAR))));
      }
      double best = 1;
      double largest = 0;
      for (int step = 80; step >= 20; step--) {
         double s = step / 20.0;
         int row = tallest((int) (w / s), (int) (h / s) - HEADER - 12, count, longest)[1];
         if (row >= 22 && s * row > largest) {
            largest = s * row;
            best = s;
         }
      }
      return best;
   }

   /** A minute more or less on the work time (and on its length, which the class keeps). */
   private void adjustWork(int delta) {
      if (work.adjust(delta, System.currentTimeMillis())) {
         actions.workChanged();
      }
   }

   /** Group and place of each name, in the order they are dealt: the first of every group, then the second... */
   private List<int[]> dealOrder() {
      List<int[]> order = new ArrayList<>();
      int longest = 0;
      for (List<String> group : groups) {
         longest = Math.max(longest, group.size());
      }
      for (int k = 0; k < longest; k++) {
         for (int g = 0; g < groups.size(); g++) {
            if (k < groups.get(g).size()) {
               order.add(new int[] {g, k});
            }
         }
      }
      return order;
   }

   @Override
   protected void paintComponent(Graphics graphics) {
      Graphics2D g = (Graphics2D) graphics;
      g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
      int w = getWidth();
      int h = getHeight();
      g.setColor(DESK);
      g.fillRect(0, 0, w, h);
      scale = presenting ? presentScale(w, h, groups.size(), largest(), picking || results) : 1;
      if (scale != 1) {
         g.scale(scale, scale);
         w = (int) (w / scale);
         h = (int) (h / scale);
      }
      reshuffle.enabled = !history.isEmpty();
      clear.enabled = !history.isEmpty();
      earlier.enabled = shownRound > 1;
      chartButton.label = chart ? "Groups" : "Partner chart";
      rolesButton.on = roles;
      clear.label = clearArmed ? "Sure? Press again" : "Clear history";
      List<String> present = rules.present(actions.classNames());
      classOrder = distinct(actions.classNames());
      spin.enabled = !wheel.spinning() && !present.isEmpty();
      putBack.enabled = !wheel.spinning() && !picks.picked(present).isEmpty();
      keepApartButton.label = keepApart ? "Keep apart: on" : "Keep apart";
      startOver.enabled = putBack.enabled;
      long now = System.currentTimeMillis();
      workButton.on = work.running();
      workButton.label = work.up(now) ? "Time's up" : work.running() ? "Stop timer" : "Work " + work.minutes + " min";
      // Laid out once every label above is set.
      narrow = w < NARROW;
      headerHeight = narrow ? HEADER + 24 : HEADER;
      barHeight = presenting ? 0 : layoutBar(g, w, h);
      int bottom = h - barHeight;
      String[] header;
      if (picking) {
         header = paintPick(g, w, bottom);
      } else if (rollCall) {
         header = paintRollCall(g, w, bottom);
      } else if (results) {
         header = paintResults(g, w, bottom);
      } else if (chart) {
         header = paintChart(g, w, bottom);
      } else {
         header = paintGroups(g, w, bottom);
      }
      if (message != null) {
         header = new String[] {header[0], message, messageGood ? "fresh" : "error"};
      } else if (!picking && !rollCall && !results && workButton.bounds.contains(mouseX, mouseY)) {
         header = new String[] {header[0], work.running() ? "W stops the work time. + and - (or the buttons by the clock) add or take a minute."
            : "Work time: a " + work.minutes + " minute countdown for the groups, shown on each Timer's tag. + and - change the length.", ""};
      } else if (!picking && !rollCall && !chart && !results && hoverGroup < 0 && pickedGroup < 0 && work.running() && work.left(now) <= 60_000) {
         header = work.up(now)
            ? new String[] {header[0], "Time's up!" + (roles && largest() >= 4 ? " Reporters, tell the class what your group found." : "")
               + " W stops the timer.", "error"}
            : new String[] {header[0], "One minute left" + (roles && largest() >= 3 ? ": Timers, help your group wrap up." : "."), "again"};
      }
      paintHeader(g, w, header);
      if (!presenting) {
         paintBar(g, w, h);
      }
   }

   /** Two lines for the header: a title, and a detail line drawn in the color of the third entry. */
   private void paintHeader(Graphics2D g, int w, String[] header) {
      int right = w - 16;
      presentButton.setBounds(0, 0, 0, 0);
      if (presentable()) {
         right = paintPresentButton(g, right) - 10;
      }
      resultsPill.setBounds(0, 0, 0, 0);
      if (resultsOffered()) {
         right = paintPill(g, resultsPill, "Results", "Q", right) - 10;
      }
      shareButton.setBounds(0, 0, 0, 0);
      // On a phone the running work clock or Results takes the button's place (G still shares), so the title keeps some room.
      if (sharable() && !(narrow && (work.running() || resultsOffered()))) {
         right = paintPill(g, shareButton, "Share", "G", right) - 10;
      }
      if (work.running()) {
         right = paintWorkClock(g, right) - 10;
      }
      int room = right - 16;
      // Beside two buttons on a phone, "Round 1: 12 names in 5 groups" is said shorter rather than cut off.
      String title = width(g, header[0], TITLE) > room ? header[0].replace(" names in ", " in ") : header[0];
      text(g, fit(g, title, TITLE, room), TITLE, INK, 16, 22);
      Color color = header[2].equals("fresh") ? FRESH : header[2].equals("again") ? AGAIN : header[2].equals("error") ? ERROR : MUTED;
      if (!narrow) {
         text(g, fit(g, header[1], TEXT, room), TEXT, color, 16, 41);
         return;
      }
      // Narrow: the line runs under the buttons, across the board, on two lines.
      String line = header[1];
      int full = w - 32;
      if (width(g, line, TEXT) > full) {
         int cut = line.length();
         while (cut > 0 && (line.charAt(cut - 1) != ' ' || width(g, line.substring(0, cut - 1), TEXT) > full)) {
            cut--;
         }
         if (cut > 0) {
            text(g, line.substring(0, cut - 1), TEXT, color, 16, 52);
            line = line.substring(cut);
            text(g, fit(g, line, TEXT, full), TEXT, color, 16, 69);
            return;
         }
      }
      text(g, fit(g, line, TEXT, full), TEXT, color, 16, 52);
   }

   /** The Present (or, while presenting, Back) button, ending at x = right. Returns its left edge. */
   private int paintPresentButton(Graphics2D g, int right) {
      return paintPill(g, presentButton, presenting ? "Back" : "Present", presenting ? "Esc" : "F", right);
   }

   /**
    * A header button with its key letter (left off on a narrow board, where two buttons would squeeze the title),
    * ending at x = right; {@code bounds} is set to where it is. Returns its left edge.
    */
   private int paintPill(Graphics2D g, Rectangle bounds, String label, String key, int right) {
      int bw = 10 + width(g, label, BOLD) + (narrow ? 0 : 8 + width(g, key, SMALL)) + 10;
      int x = right - bw;
      bounds.setBounds(x, 11, bw, 28);
      boolean hover = bounds.contains(mouseX, mouseY);
      g.setColor(hover ? new Color(255, 250, 238) : Color.WHITE);
      g.fillRoundRect(x, 11, bw, 28, 14, 14);
      g.setColor(INK);
      g.setStroke(new BasicStroke(hover ? 2f : 1.2f));
      g.drawRoundRect(x, 11, bw, 28, 14, 14);
      g.setStroke(new BasicStroke(1f));
      text(g, label, BOLD, INK, x + 10, 30);
      if (!narrow) {
         text(g, key, SMALL, MUTED, x + bw - 10 - width(g, key, SMALL), 30);
      }
      return x;
   }

   /** The running work time in the header, ending at x = right, between a minute less and a minute more. Returns its left edge. */
   private int paintWorkClock(Graphics2D g, int right) {
      long now = System.currentTimeMillis();
      long left = work.left(now);
      String clock = work.up(now) ? "Time's up" : WorkTimer.clock(left);
      int clockWidth = Math.max(width(g, "00:00", CLOCK), width(g, clock, CLOCK));
      int d = 22;
      int pillWidth = 8 + d + 8 + clockWidth + 8 + d + 8;
      int x = right - pillWidth;
      int y = 7;
      int h = 36;
      // Dark while there is time, amber in the last minute, red (blinking) when it is up.
      boolean blink = work.up(now) && (now / 500) % 2 == 0;
      g.setColor(work.up(now) ? (blink ? mix(ERROR, Color.WHITE, 0.25f) : ERROR) : left <= 60_000 ? AGAIN : INK);
      g.fillRoundRect(x, y, pillWidth, h, h, h);
      workLess.setBounds(x + 8, y + (h - d) / 2, d, d);
      workMore.setBounds(x + pillWidth - 8 - d, y + (h - d) / 2, d, d);
      for (Rectangle button : new Rectangle[] {workLess, workMore}) {
         boolean hover = button.contains(mouseX, mouseY);
         g.setColor(new Color(255, 255, 255, hover ? 120 : 60));
         g.fillOval(button.x, button.y, d, d);
         centered(g, button == workLess ? "-" : "+", TITLE, Color.WHITE, button.x + d / 2, button.y + d / 2 + 5);
      }
      centered(g, clock, CLOCK, Color.WHITE, x + pillWidth / 2, y + h / 2 + 8);
      return x;
   }

   /** The size of the biggest group in the round shown. */
   private int largest() {
      int most = 0;
      for (List<String> group : groups) {
         most = Math.max(most, group.size());
      }
      return most;
   }

   private String[] paintGroups(Graphics2D g, int w, int bottom) {
      if (groups.isEmpty()) {
         chips = new Rectangle[0][];
         dots = new Rectangle[0];
         return paintClass(g, w, bottom);
      }
      pile.clear();
      boolean timeline = history.size() >= 2 && !presenting;
      Rectangle[] cards = layoutCards(w, headerHeight + 6, bottom - headerHeight - 12 - (timeline ? TIMELINE : 0));
      if (timeline) {
         paintTimeline(g, w, bottom - TIMELINE / 2 - 4);
      } else {
         dots = new Rectangle[0];
      }
      int rowHeight = cardRow;
      int band = cardBand;
      double zoom = cardZoom();
      Font title = zoomed(BOLD, zoom);
      Font small = zoomed(SMALL, zoom);
      chips = new Rectangle[groups.size()][];
      plusButtons = new Rectangle[groups.size()];
      minusButtons = new Rectangle[groups.size()];
      hoverPoint = -1;
      List<Integer> leaders = scoring() ? points.leaders(groups.size()) : Collections.<Integer>emptyList();
      for (int c = 0; c < groups.size(); c++) {
         Rectangle card = cards[c];
         chips[c] = new Rectangle[groups.get(c).size()];
         g.setColor(new Color(0, 0, 0, 30));
         g.fillRoundRect(card.x + 2, card.y + 3, card.width, card.height, 14, 14);
         g.setColor(Color.WHITE);
         g.fillRoundRect(card.x, card.y, card.width, card.height, 14, 14);
         Color color = CARD_COLORS[c % CARD_COLORS.length];
         g.setColor(color);
         g.fillRoundRect(card.x, card.y, card.width, band, 14, 14);
         g.fillRect(card.x, card.y + 14, card.width, band - 14);
         int baseline = card.y + band / 2 + (int) Math.round(5 * zoom);
         int titleRight = card.x + card.width - 10;
         plusButtons[c] = new Rectangle();
         minusButtons[c] = new Rectangle();
         if (scoring()) {
            titleRight = paintScore(g, c, card, band, zoom, leaders.contains(c)) - 6;
         }
         // The newest round's cards carry their group's topic after the number, cut short to fit.
         String topic = shownRound == 0 && handoutRound == 0 ? topics.of(c) : null;
         String name = topic == null ? "Group " + (c + 1) : (c + 1) + ": " + topic;
         if (card.x + 10 + width(g, name, title) > titleRight) {
            // A narrow card keeps its score's buttons, and says only its number (and as much of its topic as fits).
            name = topic == null ? String.valueOf(c + 1) : fit(g, (c + 1) + ": " + topic, title, titleRight - card.x - 10);
         }
         text(g, name, title, Color.WHITE, card.x + 10, baseline);
         if (work.running()) {
            // The work time left, as a strip along the bottom of the card's band that runs down.
            int track = card.width - 20;
            g.setColor(new Color(255, 255, 255, 70));
            g.fillRect(card.x + 10, card.y + band - 4, track, 2);
            g.setColor(new Color(255, 255, 255, 230));
            g.fillRect(card.x + 10, card.y + band - 4, Math.round(track * (1 - work.gone(System.currentTimeMillis()))), 2);
         }
         String size = groups.get(c).size() + (groups.get(c).size() == 1 ? " name" : " names");
         if (topic == null && titleRight - card.x >= 20 + width(g, name, title) + width(g, size, small)) {
            text(g, size, small, Color.WHITE, titleRight - width(g, size, small), baseline);
         }
         boolean ringed = handoutRound > 0 && c == pickedGroup;
         if (ringed || leaders.contains(c) && leaders.size() < groups.size()) {
            // The found name's group, or the group in the lead (not when every group is level), ringed.
            g.setColor(ringed ? INK : GOLD);
            g.setStroke(new BasicStroke(3f));
            g.drawRoundRect(card.x - 2, card.y - 2, card.width + 4, card.height + 4, 16, 16);
            g.setStroke(new BasicStroke(1f));
         }
         for (int k = 0; k < groups.get(c).size(); k++) {
            chips[c][k] = new Rectangle(card.x + 8, card.y + band + 6 + k * rowHeight, card.width - 16, rowHeight - 3);
            g.setColor(new Color(244, 242, 236));
            Rectangle slot = chips[c][k];
            g.fillRoundRect(slot.x, slot.y, slot.width, slot.height, 8, 8);
         }
      }

      // The deal: each name flies from the top of the board to its place.
      long elapsed = dealStart > 0 ? System.currentTimeMillis() - dealStart : Long.MAX_VALUE / 2;
      List<int[]> order = dealOrder();
      String timerClock = work.running() ? WorkTimer.clock(work.left(System.currentTimeMillis())) : null;
      double glided = glideFrom.isEmpty() ? 1 : Math.min(1, (System.currentTimeMillis() - glideStart) / (double) FLY_MS);
      if (glided >= 1) {
         glideFrom.clear();
      }
      int[] target = dragging ? dropTarget() : null;
      hoverGroup = -1;
      hoverIndex = -1;
      for (int i = 0; i < order.size(); i++) {
         int c = order.get(i)[0];
         int k = order.get(i)[1];
         double t = Math.min(1, (elapsed - (double) i * dealStep) / FLY_MS);
         Rectangle from = dealFrom == null ? null : dealFrom.get(groups.get(c).get(k));
         if (t <= 0) {
            if (from != null) {
               // Round 1's names wait in the pile until their turn to fly.
               paintChip(g, groups.get(c).get(k), -1, false, null, from.x, from.y, from.width, from.height, false, false, false);
            }
            continue;
         }
         double ease = 1 - (1 - t) * (1 - t) * (1 - t);
         Rectangle slot = chips[c][k];
         double fromX = from == null ? w / 2.0 - slot.width / 2.0 : from.x;
         double fromY = from == null ? headerHeight - 20 : from.y;
         int x = (int) Math.round(fromX + (slot.x - fromX) * ease);
         int y = (int) Math.round(fromY + (slot.y - fromY) * ease);
         boolean landed = t >= 1;
         Rectangle glide = landed ? glideFrom.get(groups.get(c).get(k)) : null;
         if (glide != null) {
            double slide = 1 - Math.pow(1 - glided, 3);
            x = (int) Math.round(glide.x + (slot.x - glide.x) * slide);
            y = (int) Math.round(glide.y + (slot.y - glide.y) * slide);
         }
         if (landed && slot.contains(mouseX, mouseY) && !dealing()) {
            hoverGroup = c;
            hoverIndex = k;
         }
         if (dragging && c == dragGroup && k == dragIndex) {
            continue;   // drawn last, under the pointer
         }
         boolean dropOn = target != null && target[0] == c && target[1] == k;
         int role = roles ? Roles.of(k, groups.get(c).size()) : -1;
         paintChip(g, groups.get(c).get(k), role, landed && role >= 0 && hadRole(c, k), timerClock, x, y, slot.width, slot.height,
            landed ? metAgain(c, k) : false,
            c == pickedGroup && k == pickedIndex || dropOn, c == hoverGroup && k == hoverIndex, zoom);
         if (landed && clashes(c, k)) {
            // Kept apart from someone in this group: a red ring.
            g.setColor(ERROR);
            g.setStroke(new BasicStroke(2f));
            g.drawRoundRect(x, y, slot.width, slot.height, 8, 8);
            g.setStroke(new BasicStroke(1f));
         }
      }
      if (dragging) {
         // The held name, lifted off the card under the pointer, so the tinted name it would land on shows under it.
         Rectangle held = held();
         g.setColor(new Color(0, 0, 0, 45));
         g.fillRoundRect(held.x + 3, held.y + 2, held.width, held.height, 8, 8);
         paintChip(g, groups.get(dragGroup).get(dragIndex), -1, false, null, held.x - 3, held.y - 8, held.width, held.height, false, true, true, zoom);
      }
      return summary();
   }

   /**
    * Group c's team points at the right of its band: a + at first, then the score between a - and the + (the - left
    * off when the card is too narrow), on gold for a group in the lead. Returns the left edge.
    */
   private int paintScore(Graphics2D g, int c, Rectangle card, int band, double zoom, boolean leads) {
      int score = points.of(c);
      Font font = zoomed(BOLD, zoom);
      int d = Math.max(18, band - 10);
      int pad = 3;
      int y = card.y + (band - d) / 2;
      int right = card.x + card.width - 6;
      Rectangle plus = new Rectangle(right - pad - d, y, d, d);
      plusButtons[c] = plus;
      int left = plus.x;
      if (score > 0) {
         String text = String.valueOf(score);
         int textX = plus.x - 4 - width(g, text, font);
         int minusX = textX - 4 - d;
         boolean minus = minusX - pad >= card.x + 16 + width(g, String.valueOf(c + 1), font);
         left = (minus ? minusX : textX - 4) - pad;
         g.setColor(leads ? GOLD : new Color(0, 0, 0, 45));
         g.fillRoundRect(left, y - pad, right - left, d + 2 * pad, d + 2 * pad, d + 2 * pad);
         text(g, text, font, Color.WHITE, textX, y + d / 2 + (int) Math.round(5 * zoom));
         if (minus) {
            minusButtons[c] = new Rectangle(minusX, y, d, d);
         }
      }
      for (Rectangle button : new Rectangle[] {plus, minusButtons[c]}) {
         if (button.isEmpty()) {
            continue;
         }
         boolean hover = grown(button).contains(mouseX, mouseY);
         if (hover) {
            hoverPoint = c;
            hoverPlus = button == plus;
         }
         g.setColor(new Color(255, 255, 255, hover ? 130 : 65));
         g.fillOval(button.x, button.y, d, d);
         centered(g, button == plus ? "+" : "-", font, Color.WHITE, button.x + d / 2, button.y + d / 2 + (int) Math.round(5 * zoom));
      }
      if (flashGroup == c && flashing()) {
         // "+1" rises from the + and fades.
         double t = (System.currentTimeMillis() - flashStart) / (double) FLASH_MS;
         g.setColor(new Color(INK.getRed(), INK.getGreen(), INK.getBlue(), (int) Math.round(255 * (1 - t))));
         centered(g, "+1", font, g.getColor(), plus.x + d / 2, (int) Math.round(card.y - 4 - t * 22 * zoom));
      }
      return left;
   }

   /** A + or - with a few px more around it, so a finger finds it; an empty one stays empty. */
   private static Rectangle grown(Rectangle button) {
      return button.isEmpty() ? button : new Rectangle(button.x - 4, button.y - 4, button.width + 8, button.height + 8);
   }

   /**
    * Results: the top three groups on a podium (first in the middle, second on the left, third on the right), each
    * block in its card's color with a medal, its score and its members standing on it, rising third place first; the
    * rest on a line under it; confetti once first place lands.
    */
   private String[] paintResults(Graphics2D g, int w, int bottom) {
      chips = new Rectangle[0][];
      dots = new Rectangle[0];
      plusButtons = new Rectangle[0];
      minusButtons = new Rectangle[0];
      int count = groups.size();
      List<Integer> ranking = points.ranking(count);
      int onPodium = Math.min(3, count);
      int[] columns = onPodium == 3 ? new int[] {1, 0, 2} : onPodium == 2 ? new int[] {1, 0} : new int[] {0};
      int top = headerHeight + 8;
      int floor = bottom - (count > 3 ? 34 : 14);
      int gap = 10;
      int blockWidth = Math.min(220, (w - 2 * GAP - (onPodium - 1) * gap) / onPodium);
      int left = (w - onPodium * blockWidth - (onPodium - 1) * gap) / 2;
      int tallest = Math.max(56, Math.min(150, (floor - top) * 2 / 5));
      long elapsed = resultsStart > 0 ? System.currentTimeMillis() - resultsStart : Long.MAX_VALUE / 2;
      long land = resultsLand();
      int longest = largest();
      for (int i = 0; i < onPodium; i++) {
         int c = ranking.get(i);
         int place = points.place(c, count);
         int full = place == 1 ? tallest : place == 2 ? tallest * 7 / 10 : tallest / 2;
         // Third place rises first and first place last.
         double t = Math.max(0, Math.min(1, (elapsed - (double) (onPodium - 1 - i) * RISE_GAP) / RISE_MS));
         double ease = 1 - Math.pow(1 - t, 3);
         int height = (int) Math.round(full * ease);
         int x = left + columns[i] * (blockWidth + gap);
         int y = floor - height;
         Color color = CARD_COLORS[c % CARD_COLORS.length];
         g.setColor(new Color(0, 0, 0, 30));
         g.fillRoundRect(x + 2, y + 3, blockWidth, height, 14, 14);
         g.setColor(color);
         g.fillRoundRect(x, y, blockWidth, height, 14, 14);
         g.fillRect(x, y + Math.min(height, 14) / 2, blockWidth, height - Math.min(height, 14) / 2);   // square at the floor
         java.awt.Shape clip = g.getClip();
         g.clipRect(x, y, blockWidth, height);
         int score = points.of(c);
         String scored = score + (score == 1 ? " point" : " points");
         // A tall block stacks its medal, name and score; a low one (a phone on its side) puts them on one row.
         boolean stacked = full >= 70;
         int d = stacked ? Math.min(40, full - 50) : Math.min(24, full - 8);
         int medalX = stacked ? x + (blockWidth - d) / 2 : x + 8;
         int medalY = stacked ? y + 8 : y + (full - d) / 2;
         g.setColor(MEDALS[place - 1]);
         g.fillOval(medalX, medalY, d, d);
         g.setColor(new Color(255, 255, 255, 200));
         g.setStroke(new BasicStroke(2f));
         g.drawOval(medalX, medalY, d, d);
         g.setStroke(new BasicStroke(1f));
         Font medal = new Font("SansSerif", Font.BOLD, Math.max(9, d * 9 / 20));
         centered(g, TeamPoints.ordinal(place), medal, Color.WHITE, medalX + d / 2, medalY + d / 2 + medal.getSize() * 2 / 5);
         if (stacked) {
            centered(g, fit(g, "Group " + (c + 1), BOLD, blockWidth - 12), BOLD, Color.WHITE, x + blockWidth / 2, y + 8 + d + 18);
            centered(g, fit(g, scored, TEXT, blockWidth - 12), TEXT, Color.WHITE, x + blockWidth / 2, y + 8 + d + 35);
         } else {
            text(g, fit(g, "Group " + (c + 1) + ": " + scored, BOLD, blockWidth - d - 22), BOLD, Color.WHITE, medalX + d + 6, y + full / 2 + 5);
         }
         g.setClip(clip);
         if (t < 1) {
            continue;
         }
         // Its members stand on the block, dropping in once it is up; the winners are ringed in gold.
         double drop = Math.min(1, (elapsed - (double) (onPodium - 1 - i) * RISE_GAP - RISE_MS) / 250.0);
         int fall = (int) Math.round(-18 * (1 - Math.max(0, drop)));
         List<String> members = groups.get(c);
         int row = Math.max(14, Math.min(30, (floor - tallest - top - 8) / Math.max(1, longest)));
         int memberTop = y - members.size() * row - 4;
         for (int k = 0; k < members.size(); k++) {
            paintChip(g, members.get(k), -1, false, null, x + 4, memberTop + k * row + fall, blockWidth - 8, row - 3, false,
               false, false, Math.max(1, row / 26.0));
         }
         if (place == 1 && ranking.size() > 1 && points.of(ranking.get(ranking.size() - 1)) < score) {
            g.setColor(GOLD);
            g.setStroke(new BasicStroke(3f));
            g.drawRoundRect(x - 3, memberTop + fall - 4, blockWidth + 6, floor - memberTop - fall + 4, 16, 16);
            g.setStroke(new BasicStroke(1f));
         }
      }
      g.setColor(new Color(150, 140, 122));
      g.fillRoundRect(left - 12, floor, onPodium * blockWidth + (onPodium - 1) * gap + 24, 5, 5, 5);
      if (count > 3) {
         List<String> rest = new ArrayList<>();
         for (int i = 3; i < count; i++) {
            int c = ranking.get(i);
            rest.add(TeamPoints.ordinal(points.place(c, count)) + " Group " + (c + 1) + " (" + points.of(c) + ")");
         }
         centered(g, fit(g, String.join("   ", rest), TEXT, w - 32), TEXT, MUTED, w / 2, bottom - 12);
      }
      if (elapsed >= land && elapsed < land + CONFETTI_MS) {
         paintConfetti(g, w, top, floor, (elapsed - land) / (double) CONFETTI_MS);
      }
      String title = "Results of round " + history.size();
      if (elapsed < land) {
         return new String[] {title, "And first place goes to...", ""};
      }
      String winners = points.winners(count);
      List<Integer> leaders = points.leaders(count);
      if (leaders.size() == 1 && count > 1) {
         List<String> team = new ArrayList<>(groups.get(leaders.get(0)));
         String last = team.remove(team.size() - 1);
         winners += " Well done, " + (team.isEmpty() ? last : String.join(", ", team) + " and " + last) + ".";
      }
      return new String[] {title, winners == null ? "No points yet." : winners, "fresh"};
   }

   /** Confetti falling from the top of the board to the podium's floor, {@code t} of the way through (0 to 1). */
   private static void paintConfetti(Graphics2D g, int w, int top, int floor, double t) {
      for (int i = 0; i < 70; i++) {
         Random piece = new Random(i * 7919L + 17);
         double x = piece.nextDouble() * w + Math.sin(t * 9 + i) * 14;
         double y = top - 30 + (floor - top + 30) * Math.min(1, t * (0.8 + piece.nextDouble() * 0.9)) - piece.nextDouble() * 60;
         if (y < top - 4 || y > floor - 4) {
            continue;
         }
         g.setColor(CARD_COLORS[i % CARD_COLORS.length]);
         int flip = (int) Math.round(Math.abs(Math.cos(t * 20 + i)) * 6) + 1;   // a flat piece turning over as it falls
         g.fillRect((int) x, (int) y, flip, 5);
      }
   }

   /** The wheel on the left, and on the right who it picked, how far round the class it is, and the turns so far. */
   private String[] paintPick(Graphics2D g, int w, int bottom) {
      chips = new Rectangle[0][];
      List<String> names = rules.present(actions.classNames());
      List<String> done = picks.picked(names);
      List<String> pool = picks.pool(names);
      List<String> toGo = picks.remaining(names);
      if (wheel.spinning() && !done.isEmpty()) {
         // The pick is made when the spin starts; keep it secret until the wheel stops.
         done.remove(done.size() - 1);
         toGo = new ArrayList<>();
         for (String name : names) {
            if (!done.contains(name) && !toGo.contains(name)) {
               toGo.add(name);
            }
         }
      }
      int everyone = toGo.size() + done.size();
      int top = headerHeight + 4;
      int height = bottom - top - 6;
      int size = Math.min(height, w * 56 / 100);
      int left = GAP + size + 20;
      int cardTop = top + 14;
      if (narrow) {
         // The wheel on top, the card under it.
         size = Math.max(120, Math.min(w - 2 * GAP, height - 170));
         wheel.paint(g, pool, (w - size) / 2, top, size, size);
         left = 16;
         cardTop = top + size + 4;
      } else {
         wheel.paint(g, pool, GAP, top, size, height);
      }
      int width = w - left - 16;
      String landed = wheel.landedOn();
      String under = wheel.underPointer();
      // The result card.
      int cardHeight = 112;
      g.setColor(new Color(0, 0, 0, 30));
      g.fillRoundRect(left + 2, cardTop + 3, width, cardHeight, 14, 14);
      g.setColor(Color.WHITE);
      g.fillRoundRect(left, cardTop, width, cardHeight, 14, 14);
      Color strip = landed != null ? wheel.landedColor() : INK;
      g.setColor(strip);
      g.fillRoundRect(left, cardTop, width, 26, 14, 14);
      g.fillRect(left, cardTop + 14, width, 12);
      String label = landed != null ? "Turn " + done.size() + " of " + everyone : wheel.spinning() ? "Spinning..." : "Who is next?";
      text(g, label, BOLD, Color.WHITE, left + 12, cardTop + 18);
      Font big = new Font("SansSerif", Font.BOLD, 30);
      if (landed != null) {
         Badge.paint(g, landed, classOrder, left + 12, cardTop + 36, 44, false);
         text(g, fit(g, landed, big, width - 80), big, INK, left + 66, cardTop + 70);
         String group = groupOf(landed);
         if (group != null) {
            text(g, group, SMALL, MUTED, left + 66, cardTop + 94);
         }
      } else if (wheel.spinning() && under != null) {
         text(g, fit(g, under, big, width - 24), big, MUTED, left + 12, cardTop + 70);
      } else {
         boolean allAway = names.isEmpty() && !actions.classNames().isEmpty();
         text(g, names.isEmpty() ? "Nobody yet" : "Spin the wheel", big, new Color(190, 186, 176), left + 12, cardTop + 70);
         text(g, allAway ? "Everyone is marked away in Roll call." : names.isEmpty() ? "Type the class in the names field."
            : "Space, S or a click on the wheel", SMALL, MUTED, left + 12, cardTop + 94);
      }

      // How far round the class this time around.
      int y = cardTop + cardHeight + 26;
      int had = done.size();
      text(g, "Had a turn: " + had + " of " + everyone, BOLD, INK, left, y);
      y += 8;
      g.setColor(new Color(222, 214, 198));
      g.fillRoundRect(left, y, width, 10, 10, 10);
      if (everyone > 0 && had > 0) {
         g.setColor(FRESH);
         g.fillRoundRect(left, y, Math.max(10, width * had / everyone), 10, 10, 10);
      }
      y += 30;
      // The turns so far, newest first, as many as fit.
      List<String> recent = new ArrayList<>(done);
      Collections.reverse(recent);
      int lines = Math.max(0, (bottom - 26 - y) / 18);
      for (int i = 0; i < Math.min(lines, recent.size()); i++) {
         String line = (done.size() - i) + ". " + recent.get(i);
         if (i == lines - 1 && recent.size() > lines) {
            line = "... and " + (recent.size() - i) + " more";
         }
         text(g, fit(g, line, TEXT, width), i == 0 && landed != null ? BOLD : TEXT, i == 0 && landed != null ? INK : MUTED, left, y);
         y += 18;
      }
      if (!toGo.isEmpty() && !done.isEmpty()) {
         text(g, fit(g, "Still to go: " + String.join(", ", toGo), SMALL, width), SMALL, MUTED, left, bottom - 12);
      }

      String title = "Pick someone: " + (names.isEmpty() ? "no names yet"
         : toGo.size() + " of " + everyone + " still to have a turn this time around");
      if (wheel.spinning()) {
         return new String[] {title, "Round and round it goes... (a click stops it where it was heading)", ""};
      }
      if (landed != null && toGo.isEmpty()) {
         return new String[] {title, landed + " is up, and everyone has now had a turn. The next spin puts everyone else back on the wheel.", "fresh"};
      }
      if (landed != null) {
         return new String[] {title, landed + " is up. Away today? Put back (B), and mark them away in Roll call.", "fresh"};
      }
      if (!names.isEmpty() && toGo.isEmpty()) {
         return new String[] {title, "Everyone has had a turn. The next spin starts again with everyone but the last pick.", "fresh"};
      }
      List<String> away = new ArrayList<>(distinct(actions.classNames()));
      away.removeAll(names);
      if (!away.isEmpty()) {
         return new String[] {title, "The wheel holds those here today who have not had a turn yet. Away today: "
            + String.join(", ", away) + ".", ""};
      }
      return new String[] {title, "The wheel only holds people who have not had a turn yet, so everyone gets one before anyone gets two.", ""};
   }

   /** "In Group 2 this round" for a name in the newest round, or null. */
   private String groupOf(String name) {
      for (int c = 0; c < groups.size(); c++) {
         if (groups.get(c).contains(name)) {
            return "In Group " + (c + 1) + " this round";
         }
      }
      return null;
   }

   /**
    * A name on a card, with its role's tag (ringed in orange when they had that role more than another) when role is
    * not -1. A Timer's tag shows the work time left while it runs ({@code timerClock} is not null).
    */
   private void paintChip(Graphics2D g, String name, int role, boolean hadRole, String timerClock, int x, int y, int width, int height,
         boolean again, boolean picked, boolean hover) {
      paintChip(g, name, role, hadRole, timerClock, x, y, width, height, again, picked, hover, 1);
   }

   /** The same, with its text, badge and tag enlarged {@code zoom} times (on cards grown to fill the board). */
   private void paintChip(Graphics2D g, String name, int role, boolean hadRole, String timerClock, int x, int y, int width, int height,
         boolean again, boolean picked, boolean hover, double zoom) {
      g.setColor(picked ? PICKED : again ? AGAIN_FILL : Color.WHITE);
      g.fillRoundRect(x, y, width, height, 8, 8);
      g.setColor(picked ? AGAIN : hover ? INK : new Color(205, 200, 190));
      g.setStroke(new BasicStroke(hover || picked ? 1.6f : 1f));
      g.drawRoundRect(x, y, width, height, 8, 8);
      g.setStroke(new BasicStroke(1f));
      Font font = height >= 16 ? zoomed(TEXT, zoom) : SMALL;
      Font small = zoomed(SMALL, zoom);
      int baseline = y + height / 2 + (int) Math.round((height >= 16 ? 5 : 4) * zoom);
      int room = width - 16 - (again ? 14 : 0);
      int nameX = x + 8;
      if (height >= 14 && width >= 70) {
         // The person's badge leads the name.
         int d = Math.min((int) Math.round(22 * zoom), height - 5);
         Badge.paint(g, name, classOrder, x + 3, y + (height - d) / 2, d, false);
         nameX = x + 3 + d + 4;
         room = x + width - 6 - (again ? 14 : 0) - nameX;
      }
      if (role >= 0 && height >= 12) {
         // The role's tag at the right; only its first letter when the name would be squeezed.
         boolean timing = role == 2 && timerClock != null;
         String tag = timing ? "Timer " + timerClock : Roles.NAMES[role];
         if (room - width(g, tag, small) - 16 < Math.min(60 * zoom, width(g, name, font))) {
            tag = timing ? timerClock : tag.substring(0, 1);
         }
         int tagWidth = width(g, tag, small) + (int) Math.round(10 * zoom);
         int tagHeight = Math.min((int) Math.round(16 * zoom), height - 4);
         int tagX = nameX + room - tagWidth;
         int tagY = y + (height - tagHeight) / 2;
         g.setColor(ROLE_COLORS[role]);
         g.fillRoundRect(tagX, tagY, tagWidth, tagHeight, tagHeight, tagHeight);
         if (hadRole) {
            g.setColor(AGAIN);
            g.setStroke(new BasicStroke(1.4f));
            g.drawRoundRect(tagX, tagY, tagWidth, tagHeight, tagHeight, tagHeight);
            g.setStroke(new BasicStroke(1f));
         }
         centered(g, tag, small, INK, tagX + tagWidth / 2, tagY + tagHeight / 2 + (int) Math.round(4 * zoom));
         room -= tagWidth + 6;
      }
      text(g, fit(g, name, font, room), font, INK, nameX, baseline);
      if (again) {
         int dot = Math.min((int) Math.round(8 * zoom), height - 6);
         g.setColor(AGAIN);
         g.fillOval(x + width - 8 - dot, y + (height - dot) / 2, dot, dot);
      }
   }

   /** True when name k of group c had the role of their place more often than another role of the group. */
   private boolean hadRole(int c, int k) {
      return Roles.repeatsEarly(before, groups.get(c).get(k), k, groups.get(c).size());
   }

   /** True when name k of group c shares this group with someone they were grouped with before. */
   private boolean metAgain(int c, int k) {
      List<String> group = groups.get(c);
      for (int other = 0; other < group.size(); other++) {
         if (other != k && before.together(group.get(k), group.get(other)) > 0) {
            return true;
         }
      }
      return false;
   }

   /** True when name k of group c shares this group with someone they are kept apart from. */
   private boolean clashes(int c, int k) {
      List<String> group = groups.get(c);
      return !rules.apartFrom(group.get(k), group).isEmpty();
   }

   /** The header for the round shown, or for the name under the pointer or picked for a swap. */
   private String[] summary() {
      int round = handoutRound > 0 ? handoutRound : current();
      int count = 0;
      for (List<String> group : groups) {
         count += group.size();
      }
      String title = "Round " + round + (shownRound > 0 ? " of " + history.size() : "") + ": " + count + (count == 1 ? " name" : " names") + " in " + groups.size()
         + (groups.size() == 1 ? " group" : " groups");
      if (handoutRound > 0) {
         return new String[] {title, pickedGroup < 0 ? "These groups came by link. Tap your name to find your group."
            : found(pickedGroup, pickedIndex), pickedGroup < 0 ? "" : "fresh"};
      }
      if (dragging) {
         return new String[] {title, dragLine(), ""};
      }
      if (pickedGroup >= 0) {
         return new String[] {title, groups.get(pickedGroup).get(pickedIndex)
            + " is picked: click a name in another group to swap them, or drag it onto any name (Esc cancels).", ""};
      }
      if (hoverPoint >= 0) {
         return new String[] {title, hoverPlus
            ? "A point for Group " + (hoverPoint + 1) + (hoverPoint < 9 ? " (or press " + (hoverPoint + 1) + ")" : "") + ". Backspace takes back the last point."
            : "A point less for Group " + (hoverPoint + 1) + ".", ""};
      }
      if (hoverGroup >= 0) {
         return new String[] {title, describe(hoverGroup, hoverIndex), metAgain(hoverGroup, hoverIndex) ? "again" : "fresh"};
      }
      if (shownRound > 0) {
         return new String[] {title, "As it was then. Use again (U) deals these groups as round " + (history.size() + 1)
            + "; Esc goes back to round " + history.size() + ".", ""};
      }
      List<String[]> broken = rules.broken(groups);
      String standing = points.standing(groups.size());
      if (standing != null && broken.isEmpty()) {
         return new String[] {title, standing, "fresh"};
      }
      if (reusedFrom > 0) {
         return new String[] {title, "Round " + reusedFrom + "'s groups again, with the roles rotated"
            + (broken.isEmpty() ? "." : ", but a keep-apart pair shares a group (ringed in red)."), broken.isEmpty() ? "fresh" : "error"};
      }
      if (!broken.isEmpty()) {
         String detail = broken.size() == 1
            ? broken.get(0)[0] + " and " + broken.get(0)[1] + " should be kept apart, but share Group " + groupNumber(broken.get(0)[0])
               + " (ringed in red)."
            : broken.size() + " keep-apart pairs share a group (ringed in red). Swap a name by hand, or Reshuffle (R).";
         return new String[] {title, detail, "error"};
      }
      int kept = rules.rules(flatten(groups)).size();
      if (round == 1 && kept > 0) {
         return new String[] {title, "A shuffle that keeps " + kept + (kept == 1 ? " pair" : " pairs")
            + " apart. From the next round on, people also get partners they have not had yet.", "fresh"};
      }
      if (round == 1) {
         return new String[] {title, "The first round is a plain shuffle. Later rounds give people partners they have not had yet.", ""};
      }
      List<String[]> repeats = before.repeats(groups);
      if (repeats.isEmpty()) {
         return new String[] {title, "Everyone has new partners: no two people in a group were together before"
            + (kept > 0 ? ", and every keep-apart pair is apart." : "."), "fresh"};
      }
      String[] pair = repeats.get(0);
      String detail = repeats.size() == 1
         ? "1 pair was together before (" + pair[0] + " and " + pair[1] + "), the fewest repeats found."
         : repeats.size() + " pairs were together before (marked), the fewest repeats found.";
      return new String[] {title, detail, "again"};
   }

   /** A round that came by link: where name k of group c is, with whom, and in which role. */
   String found(int c, int k) {
      List<String> others = new ArrayList<>(groups.get(c));
      String name = others.remove(k);
      int role = roles ? Roles.of(k, groups.get(c).size()) : -1;
      String last = others.isEmpty() ? null : others.remove(others.size() - 1);
      return name + " is in Group " + (c + 1) + (last == null ? " on their own" : " with " + (others.isEmpty() ? "" : String.join(", ", others) + " and ") + last)
         + (role < 0 ? "." : ", as the " + Roles.NAMES[role] + ".");
   }

   /** The header's line while a name is dragged: what dropping it here would do. */
   String dragLine() {
      String name = groups.get(dragGroup).get(dragIndex);
      int[] target = dropTarget();
      if (target == null) {
         return "Drop " + name + " on a name to swap them" + (roles && groups.get(dragGroup).size() > 1
            ? ", or on someone in Group " + (dragGroup + 1) + " to trade roles." : ".");
      }
      String other = groups.get(target[0]).get(target[1]);
      if (target[0] != dragGroup) {
         return "Drop to swap " + name + " into Group " + (target[0] + 1) + " and " + other + " into Group " + (dragGroup + 1) + ".";
      }
      int mine = Roles.of(dragIndex, groups.get(dragGroup).size());
      int theirs = Roles.of(target[1], groups.get(dragGroup).size());
      if (!roles || mine == theirs) {
         return "Drop to trade places with " + other + ".";
      }
      return "Drop to trade roles: " + name + " becomes " + role(theirs) + ", " + other + " " + role(mine) + ".";
   }

   private static String role(int role) {
      return role < 0 ? "no role" : Roles.NAMES[role];
   }

   /** Where name k of group c was drawn in the last paint (for DragCheck). */
   Rectangle chipBounds(int c, int k) {
      return chips[c][k];
   }

   /** Where size chip i was drawn in the last paint, or null (for DragCheck). */
   Rectangle sizeChipBounds(int i) {
      return i < sizeChips.length ? sizeChips[i] : null;
   }

   /** Who name k of group c meets again, and who is new to them. */
   private String describe(int c, int k) {
      List<String> group = groups.get(c);
      String name = group.get(k);
      List<String> again = new ArrayList<>();
      List<String> fresh = new ArrayList<>();
      for (int other = 0; other < group.size(); other++) {
         if (other == k) {
            continue;
         }
         List<Integer> rounds = before.roundsTogether(name, group.get(other));
         if (rounds.isEmpty()) {
            fresh.add(group.get(other));
         } else {
            again.add(group.get(other) + " (round " + join(rounds) + ")");
         }
      }
      List<String> clash = rules.apartFrom(name, group);
      if (!clash.isEmpty()) {
         return name + " should be kept apart from " + String.join(", ", clash) + ". Click a name, then one in another group, to swap.";
      }
      if (again.isEmpty() && fresh.isEmpty()) {
         return name + " is on their own this round. Click a name, then a name in another group, to swap them.";
      }
      StringBuilder text = new StringBuilder(name).append(": ");
      if (!fresh.isEmpty()) {
         text.append("new partners ").append(String.join(", ", fresh));
      }
      if (!again.isEmpty()) {
         text.append(fresh.isEmpty() ? "" : "; ").append("again with ").append(String.join(", ", again));
      }
      int role = roles ? Roles.of(k, group.size()) : -1;
      if (role >= 0) {
         List<Integer> before = Roles.roundsAs(this.before, name, role);
         text.append(". ").append(Roles.NAMES[role])
            .append(before.isEmpty() ? " for the first time" : " again (round " + join(before) + ")");
      }
      return text.toString();
   }

   /** The number (from 1) of the group holding {@code name} in the round shown, or 0. */
   private int groupNumber(String name) {
      for (int c = 0; c < groups.size(); c++) {
         if (groups.get(c).contains(name)) {
            return c + 1;
         }
      }
      return 0;
   }

   private static List<String> flatten(List<List<String>> groups) {
      List<String> all = new ArrayList<>();
      for (List<String> group : groups) {
         all.addAll(group);
      }
      return all;
   }

   private static String join(List<Integer> numbers) {
      List<String> parts = new ArrayList<>();
      for (int number : numbers) {
         parts.add(String.valueOf(number));
      }
      if (parts.size() == 1) {
         return parts.get(0);
      }
      return String.join(", ", parts.subList(0, parts.size() - 1)) + " and " + parts.get(parts.size() - 1);
   }

   /**
    * Before round 1: the class waits on the board, one chip per name here (each a little off the grid, like a pile of
    * name cards), with what Make groups will deal and a Deal round 1 button under it. The names then fly from here
    * into their groups. With no names typed, an empty stack of cards.
    */
   private String[] paintClass(Graphics2D g, int w, int bottom) {
      chips = new Rectangle[0][];
      dots = new Rectangle[0];
      pile.clear();
      List<String> here = distinct(rules.present(actions.classNames()));
      int away = distinct(actions.classNames()).size() - here.size();
      sizeChoices = GroupMaker.sizeChoices(here.size());
      sizeChips = new Rectangle[0];
      if (here.isEmpty()) {
         dealButton.setBounds(0, 0, 0, 0);
         paintEmptyDeck(g, w, bottom);
         return new String[] {"Group Creator", away > 0 ? "Everyone is marked away. Mark who is here in Roll call (A)."
            : "Type the class above, names separated by commas, then Make groups (N) deals round 1.", away > 0 ? "error" : ""};
      }
      String plan;
      boolean ok = true;
      int[] sizes = actions.sizes();
      try {
         if (sizes == null) {
            throw new IllegalArgumentException("min and max must be whole numbers.");
         }
         plan = "Make groups deals " + GroupMaker.plan(here.size(), sizes[0], sizes[1]) + ".";
      } catch (IllegalArgumentException ex) {
         plan = ex.getMessage() + (sizeChoices.isEmpty() ? " Change min or max above." : " Pick a size below, or change min or max above.");
         ok = false;
      }
      // Under the pile, a row of size chips (when there are some to pick from), then the button.
      int sizesHeight = sizeChoices.isEmpty() ? 0 : 52;
      // The pile: as many columns of chips as fit, rows squeezed to fit the board.
      int top = headerHeight + 14;
      int buttonTop = bottom - 56 - sizesHeight;
      int chipWidth = Math.min(130, Math.max(70, (w - 48) / Math.max(1, Math.min(6, here.size())) - 8));
      int columns = Math.max(1, Math.min(here.size(), (w - 48) / (chipWidth + 8)));
      // Chips fill their row, so a badge leaves room for the name.
      chipWidth = Math.max(chipWidth, Math.min(130, (w - 48) / columns - 8));
      int rows = (here.size() + columns - 1) / columns;
      int rowHeight = Math.max(14, Math.min(34, (buttonTop - 12 - top) / rows));
      int chipHeight = Math.min(26, rowHeight - 6);
      int left = (w - columns * (chipWidth + 8) + 8) / 2;
      // The pile and the button, as one block in the middle of the board.
      int y0 = Math.max(top, (headerHeight + bottom - rows * rowHeight - 52 - sizesHeight) / 2);
      buttonTop = y0 + rows * rowHeight + 12;
      paintSizes(g, w, buttonTop, sizes, here.size());
      buttonTop += sizesHeight;
      boolean hover = groups.isEmpty() && ok && (dealButton.contains(mouseX, mouseY) || pileContains(mouseX, mouseY));
      for (int i = 0; i < here.size(); i++) {
         String name = here.get(i);
         // A steady nudge per name, so the pile looks laid down by hand but does not jiggle between paints.
         int jitter = name.hashCode();
         int x = left + (i % columns) * (chipWidth + 8) + Math.floorMod(jitter, 7) - 3;
         int y = y0 + (i / columns) * rowHeight + Math.floorMod(jitter >> 4, 5) - 2;
         Rectangle chip = new Rectangle(x, y, chipWidth, chipHeight);
         pile.put(name, chip);
         g.setColor(new Color(0, 0, 0, 22));
         g.fillRoundRect(x + 1, y + 2, chipWidth, chipHeight, 8, 8);
         paintChip(g, name, -1, false, null, x, y, chipWidth, chipHeight, false, false, hover);
      }
      // The Deal round 1 button, in the first card's color.
      String label = "Deal round 1";
      int bw = width(g, label, TITLE) + 70;
      dealButton.setBounds((w - bw) / 2, buttonTop, bw, 40);
      g.setColor(new Color(0, 0, 0, 40));
      g.fillRoundRect(dealButton.x + 2, dealButton.y + 3, bw, 40, 20, 20);
      g.setColor(!ok ? new Color(180, 176, 168) : hover ? CARD_COLORS[0].darker() : CARD_COLORS[0]);
      g.fillRoundRect(dealButton.x, dealButton.y, bw, 40, 20, 20);
      centered(g, label, TITLE, Color.WHITE, dealButton.x + bw / 2 - 10, dealButton.y + 26);
      text(g, "N", SMALL, new Color(255, 255, 255, 190), dealButton.x + bw - 26, dealButton.y + 25);
      if (!ok) {
         dealButton.setBounds(0, 0, 0, 0);
      }
      String title = "Your class: " + here.size() + (here.size() == 1 ? " name" : " names") + (away > 0 ? " here, " + away + " away" : "");
      return new String[] {title, plan + (ok ? " Later rounds mix in new partners and new roles." : ""), ok ? "" : "error"};
   }

   /** The class as typed, each name once: the order that gives each person their badge's color. */
   private List<String> classOrder = new ArrayList<>();

   private static final String[] SIZE_NAMES = {"", "", "Pairs", "Threes", "Fours", "Fives", "Sixes"};

   /**
    * The size chips, one per {@link GroupMaker#sizeChoices} entry, centered at {@code y}: the size's name, how many
    * groups it makes, and the one matching min and max now filled in. A click (or its digit) puts it in min and max.
    */
   private void paintSizes(Graphics2D g, int w, int y, int[] sizes, int count) {
      int n = sizeChoices.size();
      if (n == 0) {
         return;
      }
      int chipWidth = Math.min(118, (w - 32 - (n - 1) * 8) / n);
      int left = (w - n * chipWidth - (n - 1) * 8) / 2;
      sizeChips = new Rectangle[n];
      for (int i = 0; i < n; i++) {
         int[] choice = sizeChoices.get(i);
         Rectangle chip = new Rectangle(left + i * (chipWidth + 8), y, chipWidth, 40);
         sizeChips[i] = chip;
         boolean on = sizes != null && sizes[0] == choice[0] && sizes[1] == choice[1];
         boolean hover = chip.contains(mouseX, mouseY);
         g.setColor(new Color(0, 0, 0, 22));
         g.fillRoundRect(chip.x + 1, chip.y + 2, chip.width, chip.height, 12, 12);
         g.setColor(on ? INK : Color.WHITE);
         g.fillRoundRect(chip.x, chip.y, chip.width, chip.height, 12, 12);
         g.setColor(hover ? CARD_COLORS[0] : on ? INK : new Color(205, 198, 186));
         g.drawRoundRect(chip.x, chip.y, chip.width - 1, chip.height - 1, 12, 12);
         Color ink = on ? Color.WHITE : INK;
         int cx = chip.x + chip.width / 2;
         centered(g, fit(g, SIZE_NAMES[choice[0]], BOLD, chipWidth - 8), BOLD, ink, cx, chip.y + 18);
         String groups = GroupMaker.groupCount(count, choice[0], choice[1]);
         if (width(g, groups, SMALL) > chipWidth - 8) {
            groups = groups.replace(" groups", "");   // "5 to 6" on a narrow chip
         }
         centered(g, fit(g, groups, SMALL, chipWidth - 8), SMALL, on ? new Color(255, 255, 255, 200) : MUTED, cx, chip.y + 33);
      }
   }

   private boolean pileContains(int x, int y) {
      for (Rectangle chip : pile.values()) {
         if (chip.contains(x, y)) {
            return true;
         }
      }
      return false;
   }

   /** A small stack of blank cards, before the first round. */
   private void paintEmptyDeck(Graphics2D g, int w, int bottom) {
      int cx = w / 2;
      int cy = (headerHeight + bottom) / 2;
      for (int i = 3; i >= 0; i--) {
         int x = cx - 80 + i * 10;
         int y = cy - 55 - i * 6;
         g.setColor(new Color(0, 0, 0, 25));
         g.fillRoundRect(x + 2, y + 3, 160, 110, 14, 14);
         g.setColor(Color.WHITE);
         g.fillRoundRect(x, y, 160, 110, 14, 14);
         g.setColor(CARD_COLORS[i]);
         g.fillRoundRect(x, y, 160, 26, 14, 14);
         g.fillRect(x, y + 14, 160, 12);
      }
      centered(g, "No groups yet", BOLD, MUTED, cx - 80 + 80, cy + 10);
   }

   /**
    * One card per group, centered on the board, in the columns that make the names tallest: the cards grow to fill
    * the board (a name's row from 22 up to {@link #MAX_ROW} px, each px of growth needing 6 px more card width), so a
    * class reads from across the room. When even 22 px rows do not fit, as many columns as fit with shorter rows.
    */
   private Rectangle[] layoutCards(int w, int top, int height) {
      int count = groups.size();
      int longest = largest();
      int[] best = tallest(w, height, count, longest);
      int columns = best[0];
      int row = best[1];
      if (row < 22) {
         // Too many to fit at full size: as many columns as fit, with shorter rows.
         columns = Math.max(1, Math.min(count, (w - GAP) / (100 + GAP)));
         int rows = (count + columns - 1) / columns;
         row = Math.max(12, Math.min(22, ((height - (rows - 1) * GAP) / rows - 38) / Math.max(1, longest)));
      }
      cardRow = row;
      cardBand = Math.max(26, row + 4);
      int cardWidth = Math.min(230 + (row - 22) * 8, (w - 2 * GAP - (columns - 1) * GAP) / columns);
      int cardHeight = cardBand + 12 + longest * row;
      int rows = (count + columns - 1) / columns;
      int y = top + Math.max(0, (height - rows * cardHeight - (rows - 1) * GAP) / 2);
      Rectangle[] cards = new Rectangle[count];
      for (int r = 0; r < rows; r++) {
         int inRow = Math.min(columns, count - r * columns);
         int x = (w - inRow * cardWidth - (inRow - 1) * GAP) / 2;
         for (int i = 0; i < inRow; i++) {
            cards[r * columns + i] = new Rectangle(x + i * (cardWidth + GAP), y + r * (cardHeight + GAP), cardWidth, cardHeight);
         }
      }
      return cards;
   }

   /**
    * The columns whose cards give the names the tallest rows on a w x height board, and that row's height, as
    * {columns, row}; a row under 22 means no full-size cards fit.
    */
   static int[] tallest(int w, int height, int count, int longest) {
      int columns = -1;
      int row = 0;
      for (int c = 1; c <= count; c++) {
         int rows = (count + c - 1) / c;
         int cardWidth = (w - 2 * GAP - (c - 1) * GAP) / c;
         int byWidth = cardWidth < 110 ? 0 : 22 + (cardWidth - 110) / 6;
         int byHeight = ((height - (rows - 1) * GAP) / rows - 16) / (longest + 1);
         int fits = Math.min(MAX_ROW, Math.min(byWidth, byHeight));
         if (fits > row) {
            row = fits;
            columns = c;
         }
      }
      return new int[] {columns, row};
   }

   /** The columns of the fewest rows whose cards are at least 110 px wide and fit at full height, or -1 when none do. */
   static int fullColumns(int w, int height, int count, int longest) {
      for (int rows = 1; rows <= count; rows++) {
         int c = (count + rows - 1) / rows;
         int cardWidth = (w - 2 * GAP - (c - 1) * GAP) / c;
         if (cardWidth >= 110 && rows * (38 + longest * 22) + (rows - 1) * GAP <= height) {
            return c;
         }
      }
      return -1;
   }

   /** The longest name row the cards may grow to. */
   private static final int MAX_ROW = 40;
   /** A name's row and the colored band's height on the cards laid out last. */
   private int cardRow = 22;
   private int cardBand = 26;

   /** How much the cards' text is enlarged for rows of the last layout (1 at 22 px). */
   private double cardZoom() {
      return Math.max(1, cardRow / 22.0);
   }

   private static Font zoomed(Font font, double zoom) {
      return zoom == 1 ? font : font.deriveFont((float) Math.round(font.getSize() * zoom));
   }

   /** The partner chart: a cell for every pair of names, darker the more rounds they shared. */
   private String[] paintChart(Graphics2D g, int w, int bottom) {
      chips = new Rectangle[0][];
      List<String> people = new ArrayList<>();
      for (String name : names) {
         if (!people.contains(name)) {
            people.add(name);
         }
      }
      int n = people.size();
      if (n < 2 || history.isEmpty()) {
         centered(g, "The chart fills in as you make rounds.", BOLD, MUTED, w / 2, (headerHeight + bottom) / 2);
         return new String[] {"Partner chart", "Who has been in a group with whom, over every round so far.", ""};
      }
      int labelWidth = 0;
      for (int i = 0; i < n; i++) {
         labelWidth = Math.max(labelWidth, width(g, people.get(i), SMALL));
      }
      labelWidth = Math.min(labelWidth, 130) + 26;
      int metWidth = 70;
      int top = headerHeight + 22;
      int cell = Math.max(6, Math.min(26, Math.min((w - 32 - labelWidth - metWidth) / n, (bottom - top - 8) / n)));
      int left = (w - labelWidth - n * cell - metWidth) / 2 + labelWidth;

      int hoverRow = -1;
      int hoverColumn = -1;
      if (mouseX >= left && mouseX < left + n * cell && mouseY >= top && mouseY < top + n * cell) {
         hoverRow = (mouseY - top) / cell;
         hoverColumn = (mouseX - left) / cell;
      }

      int pairsMet = 0;
      int most = 1;
      for (int i = 0; i < n; i++) {
         for (int j = i + 1; j < n; j++) {
            int together = history.together(people.get(i), people.get(j));
            pairsMet += together > 0 ? 1 : 0;
            most = Math.max(most, together);
         }
      }
      for (int i = 0; i < n; i++) {
         boolean lit = i == hoverRow || i == hoverColumn;
         String label = fit(g, people.get(i), SMALL, labelWidth - 26);
         text(g, label, lit ? BOLD : SMALL, lit ? INK : MUTED, left - 8 - width(g, label, lit ? BOLD : SMALL), top + i * cell + cell / 2 + 4);
         if (cell >= 14 || i % 2 == 0) {
            String number = String.valueOf(i + 1);
            centered(g, number, SMALL, lit ? INK : MUTED, left + i * cell + cell / 2, top - 6);
         }
         int met = 0;
         for (int j = 0; j < n; j++) {
            int together = history.together(people.get(i), people.get(j));
            met += together > 0 ? 1 : 0;
            int x = left + j * cell;
            int y = top + i * cell;
            if (i == j) {
               g.setColor(new Color(200, 196, 186));
            } else if (together == 0) {
               g.setColor(Color.WHITE);
            } else {
               // From a light to a full green: the most-met pair is the darkest.
               float share = (float) together / most;
               g.setColor(mix(new Color(196, 232, 206), FRESH, share));
            }
            g.fillRect(x, y, cell - 1, cell - 1);
            if (together > 0 && cell >= 16) {
               centered(g, String.valueOf(together), SMALL, share(together, most) > 0.6f ? Color.WHITE : INK, x + cell / 2, y + cell / 2 + 4);
            }
            if ((i == hoverRow && j == hoverColumn) && i != j) {
               g.setColor(INK);
               g.setStroke(new BasicStroke(2f));
               g.drawRect(x, y, cell - 2, cell - 2);
               g.setStroke(new BasicStroke(1f));
            }
         }
         text(g, "met " + met + "/" + (n - 1), SMALL, met == n - 1 ? FRESH : MUTED, left + n * cell + 8, top + i * cell + cell / 2 + 4);
      }
      // Number the rows too, so a column number can be matched to its name.
      for (int i = 0; i < n; i++) {
         if (cell >= 14 || i % 2 == 0) {
            text(g, String.valueOf(i + 1), SMALL, MUTED, left - labelWidth + 2, top + i * cell + cell / 2 + 4);
         }
      }

      int pairs = n * (n - 1) / 2;
      String title = "Partner chart: " + pairsMet + " of " + pairs + " pairs have shared a group in "
         + history.size() + (history.size() == 1 ? " round" : " rounds");
      if (hoverRow >= 0 && hoverRow != hoverColumn) {
         String a = people.get(hoverRow);
         String b = people.get(hoverColumn);
         List<Integer> rounds = history.roundsTogether(a, b);
         if (rounds.isEmpty()) {
            return new String[] {title, a + " and " + b + " have not been in a group together yet.", "fresh"};
         }
         return new String[] {title, a + " and " + b + ": together in round " + join(rounds) + ".", "again"};
      }
      if (pairsMet == pairs) {
         return new String[] {title, "Everyone has worked with everyone. New rounds now repeat the pairs met least.", "fresh"};
      }
      return new String[] {title, "Each cell counts the rounds a pair shared a group. Point at one for the rounds.", ""};
   }

   private static float share(int together, int most) {
      return (float) together / most;
   }

   static Color mix(Color from, Color to, float amount) {
      return new Color(
         Math.round(from.getRed() + (to.getRed() - from.getRed()) * amount),
         Math.round(from.getGreen() + (to.getGreen() - from.getGreen()) * amount),
         Math.round(from.getBlue() + (to.getBlue() - from.getBlue()) * amount));
   }

   /** Places the bar's buttons along the bottom of a w x h board, and returns the bar's height. */
   private int layoutBar(Graphics2D g, int w, int h) {
      int gap = 8;
      List<Button> buttons = buttons();
      // Narrower padding, then gaps, then no key letters, when the buttons would not fit (the Groups bar's eight).
      int pad = 12;
      boolean keys = true;
      int total = barWidth(g, buttons, pad, gap, keys);
      if (total > w - 16) {
         pad = 7;
         total = barWidth(g, buttons, pad, gap, keys);
      }
      if (total > w - 16) {
         gap = 3;
         total = barWidth(g, buttons, pad, gap, keys);
      }
      if (total > w - 16) {
         keys = false;
         total = barWidth(g, buttons, pad, gap, keys);
      }
      barPad = pad;
      barKeys = keys;
      barWrapped = total > w - 16;
      if (!barWrapped) {
         int x = (w - total) / 2;
         for (Button button : buttons) {
            int bw = buttonWidth(g, button, pad, keys);
            button.bounds.setBounds(x, h - BAR + 10, bw, 30);
            x += bw + gap;
         }
         return BAR;
      }
      // Still too wide (a phone): rows of buttons, each row stretched across the board.
      gap = 6;
      List<List<Button>> rows = new ArrayList<>();
      List<Button> row = new ArrayList<>();
      int used = 0;
      for (Button button : buttons) {
         int bw = buttonWidth(g, button, pad, false);
         if (!row.isEmpty() && used + gap + bw > w - 16) {
            rows.add(row);
            row = new ArrayList<>();
            used = 0;
         }
         used += (row.isEmpty() ? 0 : gap) + bw;
         row.add(button);
      }
      rows.add(row);
      int height = 10 + rows.size() * 36 + 4;
      int y = h - height + 10;
      for (List<Button> line : rows) {
         int natural = barWidth(g, line, pad, gap, false);
         int extra = (w - 16 - natural) / line.size();
         int x = 8;
         for (Button button : line) {
            int bw = buttonWidth(g, button, pad, false) + extra;
            button.bounds.setBounds(x, y, bw, 30);
            x += bw + gap;
         }
         y += 36;
      }
      return height;
   }

   private void paintBar(Graphics2D g, int w, int h) {
      int top = h - barHeight;
      g.setColor(new Color(222, 214, 198));
      g.fillRect(0, top, w, barHeight);
      for (Button button : buttons()) {
         Rectangle b = button.bounds;
         int x = b.x;
         int bw = b.width;
         boolean hover = button.enabled && button.bounds.contains(mouseX, mouseY);
         boolean armed = button == clear && clearArmed;
         g.setColor(armed ? ERROR : button.on ? PICKED : hover ? new Color(255, 250, 238) : Color.WHITE);
         g.fillRoundRect(x, b.y, bw, 30, 14, 14);
         g.setColor(button.enabled ? INK : new Color(180, 176, 168));
         g.setStroke(new BasicStroke(hover ? 2f : 1.2f));
         g.drawRoundRect(x, b.y, bw, 30, 14, 14);
         g.setStroke(new BasicStroke(1f));
         Color ink = armed ? Color.WHITE : button.enabled ? INK : new Color(170, 166, 158);
         if (barWrapped) {
            centered(g, button.label, BOLD, ink, x + bw / 2, b.y + 20);
         } else {
            text(g, button.label, BOLD, ink, x + barPad, b.y + 20);
         }
         if (barKeys) {
            String key = keyName(button);
            text(g, key, SMALL, armed ? Color.WHITE : MUTED, x + bw - barPad - width(g, key, SMALL), b.y + 20);
         }
      }
   }

   private static int barWidth(Graphics2D g, List<Button> buttons, int pad, int gap, boolean keys) {
      int total = -gap;
      for (Button button : buttons) {
         total += buttonWidth(g, button, pad, keys) + gap;
      }
      return total;
   }

   private static int buttonWidth(Graphics2D g, Button button, int pad, boolean keys) {
      return pad + width(g, button.label, BOLD) + (keys ? 10 + width(g, keyName(button), SMALL) : 0) + pad;
   }

   private static String keyName(Button button) {
      return button.key == ESC ? "Esc" : String.valueOf(Character.toUpperCase(button.key));
   }

   /**
    * The rounds timeline under the cards, centered on y: a dot per round (as many as fit, around the one shown), the
    * one shown drawn large with its number. A click on a dot looks back at that round.
    */
   private void paintTimeline(Graphics2D g, int w, int y) {
      int n = history.size();
      int shown = current();
      int count = Math.min(n, Math.max(2, (w - 240) / 10));
      int first = Math.max(1, Math.min(shown - count / 2, n - count + 1));
      int step = Math.min(30, (w - 240) / count);
      int x0 = (w - (count - 1) * step) / 2;
      text(g, "Rounds", SMALL, MUTED, x0 - 20 - width(g, "Rounds", SMALL), y + 4);
      g.setColor(new Color(200, 192, 176));
      g.fillRect(x0, y - 1, (count - 1) * step, 2);
      dotRounds = new int[count];
      dots = new Rectangle[count];
      for (int i = 0; i < count; i++) {
         int round = first + i;
         int x = x0 + i * step;
         dotRounds[i] = round;
         dots[i] = new Rectangle(x - step / 2, y - 10, step, 20);
         if (round == shown) {
            g.setColor(shownRound > 0 ? PICKED : INK);
            g.fillOval(x - 9, y - 9, 18, 18);
            g.setColor(INK);
            g.drawOval(x - 9, y - 9, 18, 18);
            centered(g, String.valueOf(round), SMALL, shownRound > 0 ? INK : Color.WHITE, x, y + 4);
         } else if (step >= 22) {
            // Room for numbers: a small numbered dot per round.
            boolean hover = dots[i].contains(mouseX, mouseY);
            g.setColor(hover ? Color.WHITE : new Color(246, 242, 234));
            g.fillOval(x - 8, y - 8, 16, 16);
            g.setColor(hover ? INK : new Color(180, 174, 162));
            g.drawOval(x - 8, y - 8, 16, 16);
            centered(g, String.valueOf(round), SMALL, hover ? INK : MUTED, x, y + 4);
         } else {
            boolean hover = dots[i].contains(mouseX, mouseY);
            int r = hover ? 6 : 4;
            g.setColor(hover ? INK : new Color(160, 154, 142));
            g.fillOval(x - r, y - r, 2 * r, 2 * r);
         }
      }
      text(g, shownRound > 0 ? "Left, Right or a dot" : "Left looks back", SMALL, MUTED, x0 + (count - 1) * step + 20, y + 4);
   }

   /** The class's names, each once, in the order typed. */
   private static List<String> distinct(List<String> names) {
      List<String> once = new ArrayList<>();
      for (String name : names) {
         if (!once.contains(name)) {
            once.add(name);
         }
      }
      return once;
   }

   /** A click in Roll call: a tile marks someone away or here (or links two names in Keep apart), a rule row removes it. */
   private void pressRollCall(int x, int y) {
      for (int i = 0; i < tiles.length; i++) {
         if (tiles[i] != null && tiles[i].contains(x, y)) {
            focus = i;
            activateTile(i);
            return;
         }
      }
      for (int r = 0; r < ruleRows.length; r++) {
         if (ruleRows[r] != null && ruleRows[r].contains(x, y)) {
            rules.toggleApart(ruleList.get(r)[0], ruleList.get(r)[1]);
            actions.rulesChanged();
            return;
         }
      }
      linkFrom = null;
   }

   private void activateTile(int i) {
      String name = tileNames.get(i);
      if (!keepApart) {
         rules.toggleAway(name);
         actions.rulesChanged();
      } else if (linkFrom == null) {
         linkFrom = name;
      } else if (linkFrom.equals(name)) {
         linkFrom = null;
      } else {
         rules.toggleApart(linkFrom, name);
         actions.rulesChanged();
      }
   }

   /** Arrow keys move among the tiles, Enter or Space acts on the one with the ring, Esc lets go. True when used. */
   private boolean rollCallKey(KeyEvent event) {
      int code = event.getKeyCode();
      int n = tileNames.size();
      int step = code == KeyEvent.VK_LEFT ? -1 : code == KeyEvent.VK_RIGHT ? 1
         : code == KeyEvent.VK_UP ? -tileColumns : code == KeyEvent.VK_DOWN ? tileColumns : 0;
      if (step != 0 && n > 0) {
         keyboard = true;
         focus = focus < 0 ? 0 : Math.max(0, Math.min(n - 1, focus + step));
         return true;
      }
      if ((code == KeyEvent.VK_ENTER || code == KeyEvent.VK_SPACE) && n > 0) {
         keyboard = true;
         if (focus < 0 || focus >= n) {
            focus = 0;
         } else {
            activateTile(focus);
         }
         return true;
      }
      if (code == KeyEvent.VK_ESCAPE) {
         if (linkFrom != null) {
            linkFrom = null;
         } else {
            keepApart = false;
         }
         return true;
      }
      return false;
   }

   /** Roll call: a tile per name, here or away, and the keep-apart rules in a card beside them. */
   private String[] paintRollCall(Graphics2D g, int w, int bottom) {
      chips = new Rectangle[0][];
      List<String> people = distinct(actions.classNames());
      tileNames = people;
      int n = people.size();
      if (focus >= n) {
         focus = n - 1;
      }
      if (linkFrom != null && !people.contains(linkFrom)) {
         linkFrom = null;
      }
      int side = 232;
      int top = headerHeight + 8;
      int areaWidth = w - side - 3 * GAP;
      int areaHeight = bottom - top - 8;
      // Narrow: the keep-apart card under the tiles, across the board.
      int rulesHeight = Math.min(150, areaHeight * 2 / 5);
      if (narrow) {
         areaWidth = w - 2 * GAP;
         areaHeight -= rulesHeight + GAP;
      }
      tiles = new Rectangle[n];
      String hovered = null;
      if (n == 0) {
         centered(g, "Type the class in the names field above.", BOLD, MUTED, GAP + areaWidth / 2, (top + bottom) / 2);
      } else {
         int columns = Math.max(1, Math.min(n, (areaWidth + 8) / 118));
         int rows = (n + columns - 1) / columns;
         int tileHeight = Math.max(16, Math.min(48, (areaHeight - (rows - 1) * 6) / rows));
         int tileWidth = (areaWidth - (columns - 1) * 8) / columns;
         int y0 = top;
         tileColumns = columns;
         for (int i = 0; i < n; i++) {
            tiles[i] = new Rectangle(GAP + (i % columns) * (tileWidth + 8), y0 + (i / columns) * (tileHeight + 6), tileWidth, tileHeight);
            if (tiles[i].contains(mouseX, mouseY)) {
               hovered = people.get(i);
            }
         }
         for (int i = 0; i < n; i++) {
            paintTile(g, people, i);
         }
         // Red threads from the name being linked (or under the pointer) to the names it is kept apart from.
         String from = linkFrom != null ? linkFrom : hovered != null ? hovered : keyboard && focus >= 0 ? people.get(focus) : null;
         if (from != null) {
            Rectangle a = tiles[people.indexOf(from)];
            g.setColor(new Color(ERROR.getRed(), ERROR.getGreen(), ERROR.getBlue(), 170));
            g.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            for (String other : rules.apartFrom(from, people)) {
               Rectangle b = tiles[people.indexOf(other)];
               dashed(g, a.x + a.width / 2, a.y + a.height / 2, b.x + b.width / 2, b.y + b.height / 2);
            }
            g.setStroke(new BasicStroke(1f));
            for (String other : rules.apartFrom(from, people)) {
               Rectangle b = tiles[people.indexOf(other)];
               g.setColor(ERROR);
               g.fillOval(b.x + b.width / 2 - 4, b.y + b.height / 2 - 4, 8, 8);
            }
         }
      }
      if (narrow) {
         paintRules(g, people, GAP, bottom - 8 - rulesHeight, w - 2 * GAP, rulesHeight);
      } else {
         paintRules(g, people, w - side - GAP, top, side, bottom - top - 8);
      }

      int away = rules.awayCount(people);
      int pairs = rules.rules(people).size();
      String title = "Roll call: " + (n - away) + " of " + n + " here" + (pairs == 0 ? ""
         : ", " + pairs + (pairs == 1 ? " pair" : " pairs") + " kept apart");
      if (n == 0) {
         return new String[] {title, "Mark who is away today, and who should not share a group.", ""};
      }
      if (keepApart && linkFrom != null) {
         List<String> others = rules.apartFrom(linkFrom, people);
         return new String[] {title, linkFrom + (others.isEmpty() ? " is linked to nobody yet" : " is kept apart from " + String.join(", ", others))
            + ". Click names to add or remove; Esc when done.", "error"};
      }
      if (hovered != null) {
         List<String> others = rules.apartFrom(hovered, people);
         String state = hovered + (rules.isAway(hovered) ? " is away today: they sit out the groups and the wheel." : " is here.");
         return new String[] {title, state + (others.isEmpty() ? "" : " Kept apart from " + String.join(", ", others) + "."), ""};
      }
      if (keepApart) {
         return new String[] {title, "Keep apart: click a name, then each name they should never share a group with.", "error"};
      }
      return new String[] {title, "Click a name to mark them away today (again for here). Away names keep their history and turns.", ""};
   }

   /** A dashed line, drawn as short segments (the browser build's strokes have no dash pattern). */
   private static void dashed(Graphics2D g, int x1, int y1, int x2, int y2) {
      double length = Math.hypot(x2 - x1, y2 - y1);
      for (double d = 0; d < length; d += 11) {
         double e = Math.min(length, d + 6);
         g.drawLine((int) Math.round(x1 + (x2 - x1) * d / length), (int) Math.round(y1 + (y2 - y1) * d / length),
            (int) Math.round(x1 + (x2 - x1) * e / length), (int) Math.round(y1 + (y2 - y1) * e / length));
      }
   }

   private void paintTile(Graphics2D g, List<String> people, int i) {
      Rectangle t = tiles[i];
      String name = people.get(i);
      boolean away = rules.isAway(name);
      boolean selected = name.equals(linkFrom);
      boolean linked = linkFrom != null && rules.apart(linkFrom, name);
      boolean hover = t.contains(mouseX, mouseY);
      if (!away) {
         g.setColor(new Color(0, 0, 0, 30));
         g.fillRoundRect(t.x + 2, t.y + 3, t.width, t.height, 10, 10);
      }
      g.setColor(selected ? PICKED : away ? new Color(226, 220, 207) : Color.WHITE);
      g.fillRoundRect(t.x, t.y, t.width, t.height, 10, 10);
      if (!away) {
         // A green strip down the left edge: here today.
         g.setColor(FRESH);
         g.fillRoundRect(t.x, t.y, 8, t.height, 8, 8);
         g.setColor(selected ? PICKED : Color.WHITE);
         g.fillRect(t.x + 5, t.y, 4, t.height);
      }
      boolean ring = keyboard && i == focus;
      g.setColor(ring ? new Color(40, 100, 220) : linked ? ERROR : hover ? INK : away ? new Color(190, 184, 172) : new Color(205, 200, 190));
      g.setStroke(new BasicStroke(ring ? 2.6f : hover || linked ? 1.8f : 1f));
      g.drawRoundRect(t.x, t.y, t.width, t.height, 10, 10);
      g.setStroke(new BasicStroke(1f));

      int count = rules.apartFrom(name, people).size();
      int room = t.width - 22 - (count > 0 ? 22 : 0);
      boolean twoLines = t.height >= 34;
      int nameY = twoLines ? t.y + t.height / 2 - 2 : t.y + t.height / 2 + 5;
      int nameX = t.x + 14;
      if (t.height >= 18 && t.width >= 90) {
         int d = Math.min(30, t.height - 8);
         Badge.paint(g, name, people, nameX, t.y + (t.height - d) / 2, d, away);
         room -= d + 6;
         nameX += d + 6;
      }
      text(g, fit(g, name, BOLD, room), BOLD, away ? MUTED : INK, nameX, nameY);
      if (twoLines) {
         String status = away ? "Away today" : linked ? "Kept apart" : "Here";
         text(g, status, SMALL, linked ? ERROR : away ? MUTED : FRESH, nameX, nameY + 15);
      }
      if (away) {
         // A line through the name.
         g.setColor(MUTED);
         g.drawLine(nameX - 2, nameY - 4, nameX + 2 + Math.min(room, width(g, name, BOLD)), nameY - 4);
      }
      if (count > 0) {
         // A red badge: how many names this one is kept apart from.
         int d = Math.min(18, t.height - 8);
         int bx = t.x + t.width - d - 6;
         int by = t.y + (t.height - d) / 2;
         g.setColor(ERROR);
         g.fillOval(bx, by, d, d);
         centered(g, String.valueOf(count), SMALL, Color.WHITE, bx + d / 2, by + d / 2 + 4);
      }
   }

   /** The keep-apart card: one row per rule, a click on a row removes it. */
   private void paintRules(Graphics2D g, List<String> people, int x, int y, int width, int height) {
      ruleList = rules.rules(people);
      g.setColor(new Color(0, 0, 0, 30));
      g.fillRoundRect(x + 2, y + 3, width, height, 14, 14);
      g.setColor(Color.WHITE);
      g.fillRoundRect(x, y, width, height, 14, 14);
      g.setColor(ERROR);
      g.fillRoundRect(x, y, width, 26, 14, 14);
      g.fillRect(x, y + 14, width, 12);
      text(g, "Keep apart", BOLD, Color.WHITE, x + 10, y + 18);
      String count = ruleList.size() + (ruleList.size() == 1 ? " pair" : " pairs");
      text(g, count, SMALL, Color.WHITE, x + width - 10 - width(g, count, SMALL), y + 18);
      ruleRows = new Rectangle[ruleList.size()];
      int rowY = y + 34;
      if (ruleList.isEmpty()) {
         String[] lines = width >= 300
            // The wide card under the tiles on a phone.
            ? new String[] {"Names that should never share a group:", "turn on Keep apart (K), then click two", "names. The mix keeps them apart", "whenever the group sizes allow."}
            : new String[] {"Names that should never", "share a group: turn on", "Keep apart (K), then click", "two names. The mix keeps", "them apart whenever the", "group sizes allow."};
         for (String line : lines) {
            text(g, line, TEXT, MUTED, x + 12, rowY + 12);
            rowY += 18;
         }
         return;
      }
      int fits = Math.max(1, (y + height - 8 - rowY) / 22);
      for (int r = 0; r < ruleList.size(); r++) {
         if (r == fits - 1 && ruleList.size() > fits) {
            text(g, "... and " + (ruleList.size() - r) + " more", SMALL, MUTED, x + 12, rowY + 15);
            break;
         }
         Rectangle row = new Rectangle(x + 6, rowY, width - 12, 20);
         ruleRows[r] = row;
         boolean hover = row.contains(mouseX, mouseY);
         if (hover) {
            g.setColor(new Color(255, 230, 226));
            g.fillRoundRect(row.x, row.y, row.width, row.height, 8, 8);
         }
         String[] pair = ruleList.get(r);
         String label = fit(g, pair[0] + "  /  " + pair[1], TEXT, row.width - 58);
         text(g, label, TEXT, INK, row.x + 6, row.y + 15);
         text(g, hover ? "remove" : "x", SMALL, hover ? ERROR : MUTED, row.x + row.width - 6 - width(g, hover ? "remove" : "x", SMALL), row.y + 14);
         rowY += 22;
      }
   }

   static void text(Graphics2D g, String text, Font font, Color color, int x, int y) {
      g.setFont(font);
      g.setColor(color);
      g.drawString(text, x, y);
   }

   static void centered(Graphics2D g, String text, Font font, Color color, int centerX, int y) {
      text(g, text, font, color, centerX - width(g, text, font) / 2, y);
   }

   static int width(Graphics2D g, String text, Font font) {
      return g.getFontMetrics(font).stringWidth(text);
   }

   /** The text, cut short with "..." to fit in {@code room} pixels. */
   static String fit(Graphics2D g, String text, Font font, int room) {
      if (width(g, text, font) <= room) {
         return text;
      }
      String cut = text;
      while (cut.length() > 1 && width(g, cut + "...", font) > room) {
         cut = cut.substring(0, cut.length() - 1);
      }
      return cut + "...";
   }
}
