package stockchecker;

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
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import javax.swing.JPanel;
import javax.swing.Timer;

/**
 * The trading desk, drawn by hand: the clock and net worth across the top, the watch list with sparklines on the
 * left, the chosen stock's day chart with its buy and sell buttons on the right, and the news and a ticker tape along
 * the bottom. At the closing bell the chart gives way to the day's results and a chart of every close so far.
 */
@SuppressWarnings("serial")
final class DeskPanel extends JPanel {
   /** A screen narrower than this (a phone held upright, in the browser) gets the desk in one column. */
   static final int NARROW = 600;
   private static final int TICK_MS = 40;
   private static final int MESSAGE_MS = 3000;

   private static final Color UP = new Color(70, 224, 128);
   private static final Color DOWN = new Color(255, 104, 104);
   private static final Color WARN = new Color(255, 200, 70);
   private static final Color TEXT = new Color(240, 244, 255);
   private static final Color MUTED = new Color(170, 184, 220);
   /** Your last try of a replayed day (Try again), on the chart and the Race tab. */
   private static final Color GHOST = new Color(255, 255, 255, 150);
   /** Hal, Mo, Val and Nell (in {@link Rival} order); you are drawn in {@link #TEXT}. */
   private static final Color[] RIVALS = {new Color(120, 196, 255), new Color(255, 172, 64), new Color(196, 150, 255), new Color(255, 128, 200)};
   /** Compare's lines, one per place on the watch list (the picked stock keeps its green or red). */
   private static final Color[] COMPARE = {new Color(110, 210, 255), new Color(255, 150, 90), new Color(190, 140, 255), new Color(255, 120, 190),
      new Color(90, 220, 200), new Color(230, 210, 120), new Color(160, 170, 255), new Color(200, 230, 120)};
   private static final Font BIG = new Font("SansSerif", Font.BOLD, 18);
   private static final Font TITLE = new Font("SansSerif", Font.BOLD, 15);
   private static final Font BOLD = new Font("SansSerif", Font.BOLD, 13);
   private static final Font PLAIN = new Font("SansSerif", Font.PLAIN, 13);
   private static final Font SMALL = new Font("SansSerif", Font.PLAIN, 11);
   private static final Font TAPE = new Font("Monospaced", Font.BOLD, 13);

   private final class Button {
      final String label;
      final char key;
      final Runnable action;
      final BooleanSupplier shown;
      final Color fill;
      final Rectangle bounds;
      /** Whether a button with no fill of its own shows as on (the current speed, the open tab). */
      BooleanSupplier lit = () -> false;
      /** A trade button's shares (+ to buy, - to sell, MAX_VALUE and MIN_VALUE for all), or 0 for any other button. */
      int count;

      Button(String label, char key, Color fill, Rectangle bounds, BooleanSupplier shown, Runnable action) {
         this.label = label;
         this.key = key;
         this.fill = fill;
         this.bounds = bounds;
         this.shown = shown;
         this.action = action;
      }
   }

   private final Desk desk;
   private final Bell bell = new Bell();
   private final ChartEar ear = new ChartEar();
   private final List<Button> buttons = new ArrayList<>();
   private final Timer timer;
   private Color background = new Color(14, 24, 96);
   private Color accent = new Color(0, 255, 255);
   private int selected;
   private int ticks;
   private int mouseX = -1;
   private int mouseY = -1;
   private String message;
   private Color messageColor = TEXT;
   private long messageUntil;
   private boolean startOverArmed;
   /** Whether the chart shows, in hindsight, the best single buy and sell of the picked stock so far today (I). */
   private boolean hindsight;
   /** Whether the chart also draws every other stock on the desk from the same open, in percent (K). */
   private boolean compare;
   /** The chart card's tabs: the picked stock's day, its days so far as candles, or the race against the rivals. */
   private static final int CHART = 0;
   private static final int DAYS = 1;
   private static final int RACE = 2;
   private int tab = CHART;
   private final Rectangle[] rows = new Rectangle[Desk.MAX_SYMBOLS * 2];
   /** The big chart's plot box and price range as last drawn (null when no chart shows), for placing order lines. */
   private Rectangle plot;
   /** The trade markers on the big chart as last drawn, which order line tags keep clear of. */
   private final List<Rectangle> marks = new ArrayList<>();
   private double plotLow;
   private double plotSpan;
   /** Where the chart was pressed, until the lift; and how far (px) a press may wander and still be a click, not a slide. */
   private java.awt.Point pressed;
   /** Whether this press has wandered: it is reading the chart, so no order line is previewed or put. */
   private boolean slid;
   private static final int SLIDE = 6;
   /** The order line this press landed on: a tap cancels it, a drag moves it to where it is let go. */
   private Desk.Order moving;

   /** A trade on its way from its button (or the chart, for an order line) to the stock's row: "+10 CRM". */
   private static final class Flight {
      final String symbol;
      final String label;
      final boolean buy;
      final int fromX;
      final int fromY;
      int age;

      Flight(String symbol, int shares, int fromX, int fromY) {
         this.symbol = symbol;
         this.label = (shares > 0 ? "+" : "-") + Math.abs(shares) + " " + symbol;
         this.buy = shares > 0;
         this.fromX = fromX;
         this.fromY = fromY;
      }
   }

   /** Ticks a trade takes to fly to its row (about half a second), then ticks its row glows after it lands. */
   private static final int FLY = 12;
   private static final int LAND = 12;
   /** Ticks a watch row's price stays tinted after it moves. */
   private static final int FLASH = 9;
   private final List<Flight> flights = new ArrayList<>();
   /** The tick of the last market minute, which the prices' flashes fade from. */
   private int minuteTick = -FLASH;
   /** The cash and net worth as shown: they roll to the real figures over about a second, so a trade's cost shows. */
   private double shownCash = Double.NaN;
   private double shownWorth = Double.NaN;

   /**
    * Where the parts of the desk go. Wide (720 x 440): the watch list on the left, the chart card with the trade buttons
    * under it on the right. Narrow (360 x 680, a phone held upright): a two-row header, the chart card across the
    * width, the trade buttons in two rows of three under it, then the watch list, all at full size instead of shrunk.
    */
   private final boolean narrow;
   /** Low (a phone on its side): the wide desk at the screen's own size, the trade buttons in a column at its right edge. */
   private final boolean low;
   private final int width;
   private final int height;
   private final int header;
   /** The chart card (Chart, Days and Race while the market is open). */
   private final Rectangle card;
   /** The results card at the closing bell (and the standings): the chart card and the trade buttons' room. */
   private final Rectangle closeCard;
   /** The room at the foot of the results card that Next day and Start over take. */
   private final int closeFoot;
   private final Rectangle watchBox;
   /** The baseline of the first of the two lines under the chart card. */
   private final int positionY;
   /** The baseline of the headline; the ticker tape and the note about the prices are under it. */
   private final int newsY;

   /**
    * The desk's size on a screen of {@code screenW} x {@code screenH} whose top {@code top} px the ticker bar takes: a
    * phone's whole screen, upright (at least 360 x 680) or on its side (at least 720 x 300, at most 960 wide), and 720 x 440 anywhere
    * that has the room for it.
    */
   static Dimension sizeFor(int screenW, int screenH, int top) {
      int room = screenH - top;
      if (screenW < NARROW) {
         return new Dimension(Math.max(360, screenW), Math.max(680, room));
      }
      return room < 440 ? new Dimension(Math.max(720, Math.min(960, screenW)), Math.max(300, room)) : new Dimension(720, 440);
   }

   DeskPanel(Desk desk, boolean narrow) {
      this(desk, narrow ? 360 : 720, narrow ? 680 : 440);
   }

   /** A desk of this size: narrow under {@link #NARROW} px wide, low under 440 px tall, else the 720 x 440 desk. */
   DeskPanel(Desk desk, int w, int h) {
      this.desk = desk;
      narrow = w < NARROW;
      low = !narrow && h < 440;
      width = w;
      height = h;
      header = narrow ? 70 : 46;
      if (narrow) {
         // A taller screen than 680 gives the chart the rest.
         card = new Rectangle(8, 76, w - 16, h - 458);
         closeCard = new Rectangle(8, 76, w - 16, h - 330);
         watchBox = new Rectangle(8, h - 246, w - 16, 180);
         newsY = h - 46;
      } else if (low) {
         // The two lines about your position keep 40 px under the chart; the headline shares its line with the note.
         card = new Rectangle(272, 54, w - 374, h - 140);
         closeCard = new Rectangle(272, 54, w - 282, h - 100);
         watchBox = new Rectangle(10, 54, 250, h - 96);
         newsY = h - 30;
      } else {
         card = new Rectangle(272, 54, 438, 222);
         closeCard = new Rectangle(272, 54, 438, 322);
         watchBox = new Rectangle(10, 54, 250, 322);
         newsY = 398;
      }
      closeFoot = low ? 44 : 54;
      positionY = card.y + card.height + (narrow ? 18 : low ? 16 : 22);
      setPreferredSize(new Dimension(width, height));
      setFocusable(true);
      BooleanSupplier open = () -> !desk.market.closed();
      BooleanSupplier closed = () -> desk.market.closed();
      BooleanSupplier always = () -> true;
      String[] speeds = {"Pause", "Play", "Fast"};
      char[] speedKeys = {' ', 'p', 'f'};
      for (int i = 0; i < speeds.length; i++) {
         int speed = i;
         Button button = new Button(speeds[i], speedKeys[i], null, narrow ? new Rectangle(10 + i * 52, 38, 48, 26) : new Rectangle(236 + i * 64, 10, 60, 26), always, () -> speed(speed));
         button.lit = () -> desk.speed == speed;
         buttons.add(button);
      }
      // The chart card's tabs: Chart (C), Days (W) and Race (R, which toggles).
      String[] tabs = {"Chart", "Days", "Race"};
      char[] tabKeys = {'c', 'w', 'r'};
      for (int i = 0; i < tabs.length; i++) {
         int which = i;
         Button button = new Button(tabs[i], tabKeys[i], null, new Rectangle(card.x + card.width - 138 + i * 46, card.y + 6, 42, 22), always, () -> tab = which);
         button.lit = () -> tab == which;
         buttons.add(button);
      }
      // On a row of their own along the chart card's foot, under the time labels: Compare, Hindsight and Hear.
      int under = card.y + card.height - 17;
      Button hear = new Button("Hear", 'h', null, new Rectangle(card.x + card.width - 50, under, 46, 16), () -> open.getAsBoolean() && tab == CHART, this::hear);
      hear.lit = () -> ear.hearing() != null;
      buttons.add(hear);
      Button look = new Button("Hindsight", 'i', null, new Rectangle(card.x + card.width - 118, under, 64, 16), () -> open.getAsBoolean() && tab == CHART, this::toggleHindsight);
      look.lit = () -> hindsight;
      buttons.add(look);
      Button against = new Button("Compare", 'k', null, new Rectangle(card.x + card.width - 186, under, 64, 16), () -> open.getAsBoolean() && tab == CHART, this::toggleCompare);
      against.lit = () -> compare;
      buttons.add(against);
      buttons.add(new Button("Skip", 'j', null, new Rectangle(card.x + card.width - 254, under, 64, 16), () -> open.getAsBoolean() && tab == CHART, this::skip));
      Button trail = new Button("Trail", 'g', null, new Rectangle(card.x + card.width - 314, under, 56, 16), () -> open.getAsBoolean() && tab == CHART, this::toggleTrail);
      trail.lit = () -> trailing(symbol()) != null;
      buttons.add(trail);
      String[] labels = {"Buy 1", "Buy 10", "Buy max", "Sell 1", "Sell 10", "Sell all"};
      char[] keys = {'b', 'v', 'm', 's', 'd', 'a'};
      int[] counts = {1, 10, Integer.MAX_VALUE, -1, -10, Integer.MIN_VALUE};
      for (int i = 0; i < labels.length; i++) {
         int count = counts[i];
         Color fill = count > 0 ? new Color(30, 140, 80) : new Color(170, 50, 60);
         int wide = (card.width - 8) / 3;
         int tall = (closeCard.height - 20) / 6;
         Button button = new Button(labels[i], keys[i], fill, narrow ? new Rectangle(card.x + i % 3 * (wide + 4), positionY + 26 + i / 3 * 44, wide, 40)
            : low ? new Rectangle(card.x + card.width + 8, card.y + i * (tall + 4), 84, tall) : new Rectangle(272 + i * 74, 336, 68, 36), open, () -> trade(count));
         button.count = count;
         buttons.add(button);
      }
      int footY = closeCard.y + closeCard.height - closeFoot + 8;
      int footX = closeCard.x + 18;
      int footW = Math.min(150, (closeCard.width - 56) / 3);
      buttons.add(new Button("Next day", '\n', new Color(30, 140, 80), new Rectangle(footX, footY, footW, 32), closed, this::nextDay));
      buttons.add(new Button("Try again", 't', new Color(40, 90, 170), new Rectangle(footX + footW + 10, footY, footW, 32), desk::canTryAgain, this::tryAgain));
      buttons.add(new Button("Start over", 'x', null, new Rectangle(footX + 2 * (footW + 10), footY, footW, 32), closed, this::startOver));

      timer = new Timer(TICK_MS, event -> tick());
      timer.start();

      MouseAdapter mouse = new MouseAdapter() {
         @Override
         public void mousePressed(MouseEvent event) {
            requestFocusInWindow();
            press(event.getX(), event.getY());
            repaint();
         }

         @Override
         public void mouseMoved(MouseEvent event) {
            mouseX = event.getX();
            mouseY = event.getY();
         }

         /** A finger (or a held mouse) sliding over the desk points as it goes, so the chart can be read by touch. */
         @Override
         public void mouseDragged(MouseEvent event) {
            drag(event.getX(), event.getY());
         }

         @Override
         public void mouseReleased(MouseEvent event) {
            release(event.getX(), event.getY());
            repaint();
         }

         @Override
         public void mouseExited(MouseEvent event) {
            mouseX = -1;
            mouseY = -1;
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

   /** COLOR!: a random dark background and a bright accent of the opposite hue, like the original's random colors. */
   void recolor() {
      float hue = (float) Math.random();
      background = Color.getHSBColor(hue, 0.75f, 0.36f);
      accent = Color.getHSBColor((hue + 0.5f) % 1f, 0.55f, 1f);
      repaint();
   }

   Color background() {
      return background;
   }

   /** Called after the watch list changed, to keep the same stock picked when it is still there. */
   void watchChanged(String note) {
      selected = Math.max(0, Math.min(selected, desk.symbols().size() - 1));
      if (note != null) {
         say(note, WARN);
      }
      repaint();
   }

   private void tick() {
      ticks++;
      String symbol = symbol();
      if (ear.hearing() != null && (!ear.hearing().equals(symbol) || tab != CHART || desk.market.closed())) {
         ear.stop();
      }
      ear.tick();
      int every = desk.speed == Desk.FAST ? 2 : desk.speed == Desk.NORMAL ? 10 : 0;
      if (every > 0 && ticks % every == 0) {
         boolean closing = minute();
         if (!closing && symbol != null) {
            Market.Stock stock = desk.market.stock(symbol);
            double[] range = range(stock, true);
            ear.minute(stock.path[desk.market.minute], range[0], range[1]);
         }
      }
      animate();
      String name = summary();
      if (!name.equals(getAccessibleContext().getAccessibleName())) {
         getAccessibleContext().setAccessibleName(name);
      }
      repaint();
   }

   /** One market minute: the clock moves on, lines fill, reports are told and the bells ring. True at the closing bell. */
   private boolean minute() {
      boolean opening = desk.market.minute == 0;
      boolean closing = desk.tick();
      minuteTick = ticks;
      // Compare's line keeps up with the clock while it shows, instead of naming the leader of a minute gone.
      if (compare && message != null && message.startsWith("Compare: ") && desk.symbols().size() > 1) {
         message = compareNote();
      }
      // So does a trailing stop's, which names the price the stop has climbed to, not the one it was put at.
      Desk.Order trail = trailing(symbol());
      if (trail != null && message != null && message.startsWith("Trail ")) {
         message = trailNote(trail);
      }
      announceFills();
      for (Market.Headline news : desk.market.news(desk.symbols())) {
         Market.Stock reported = news.symbol == null ? null : desk.market.stock(news.symbol);
         if (reported != null && reported.report == news.minute && news.minute == desk.market.minute) {
            say(Market.clock(news.minute) + ": " + news.text + ", " + Money.percent(reported.path[news.minute - 1], reported.path[news.minute]) + ".", news.up ? UP : DOWN);
         }
      }
      if (closing) {
         bell.ring(3);
         startOverArmed = false;
      } else if (opening && !desk.market.closed()) {
         bell.ring(1);
      }
      return closing;
   }

   /**
    * J: runs the market on to the next minute that matters and pauses there: a headline about the market or a stock on
    * the desk, the minute before a report, one of your lines filling, or the closing bell. Says how far it went and why.
    */
   void skip() {
      if (desk.market.closed()) {
         return;
      }
      int from = desk.market.minute;
      String why = null;
      while (why == null) {
         if (minute()) {
            return;
         }
         why = stopFor();
      }
      desk.setSpeed(Desk.PAUSED);
      int gone = desk.market.minute - from;
      // A fill or a report already said what happened, with its time; the skip goes in front of it. The header shows the time.
      say("Skipped " + gone + " min" + (why.isEmpty() ? ". " + message : ": " + why) + " J skips on.",
         why.isEmpty() ? messageColor : WARN);
   }

   /** Why a skip stops at this minute ("" when a fill or a report has said so already), or null to go on. */
   private String stopFor() {
      Market market = desk.market;
      if (!desk.fills.isEmpty()) {
         return "";
      }
      for (Market.Headline news : market.news(desk.symbols())) {
         if (news.minute == market.minute) {
            Market.Stock reported = news.symbol == null ? null : market.stock(news.symbol);
            return reported != null && reported.report == news.minute ? "" : news.text + ".";
         }
      }
      for (String symbol : desk.symbols()) {
         if (market.stock(symbol).report == market.minute + 1) {
            return symbol + " reports next minute.";
         }
      }
      return null;
   }

   /** One tick of the trades in flight and the rolling cash and net worth (all at once with reduced motion). */
   void animate() {
      boolean still = still();
      flights.removeIf(flight -> (flight.age = still ? Math.max(flight.age, FLY) + 1 : flight.age + 1) >= FLY + LAND);
      shownCash = roll(shownCash, desk.portfolio.cash, still);
      shownWorth = roll(shownWorth, desk.portfolio.worth(desk.market), still);
   }

   private static double roll(double shown, double real, boolean still) {
      return still || Double.isNaN(shown) || Math.abs(real - shown) < 0.01 ? real : shown + (real - shown) * 0.3;
   }

   private static boolean still() {
      return Boolean.TRUE.equals(java.awt.Toolkit.getDefaultToolkit().getDesktopProperty("oldjava.reducedMotion"));
   }

   /** The trades still flying or glowing (for LayoutCheck). */
   int flying() {
      return flights.size();
   }

   /** The cash as the header shows it now (for LayoutCheck). */
   double shownCash() {
      return Double.isNaN(shownCash) ? desk.portfolio.cash : shownCash;
   }

   /** H: plays the picked stock's day so far as notes, or stops the one playing. */
   private void hear() {
      String symbol = symbol();
      if (ear.hearing() != null) {
         ear.stop();
      } else if (symbol != null) {
         Market.Stock stock = desk.market.stock(symbol);
         double[] range = range(stock, true);
         ear.hear(stock, desk.market.minute, range[0], range[1], desk.portfolio.trades);
         say("Hearing " + symbol + ": high notes, high prices; chimes at trades. L: live.", MUTED);
      }
   }

   /** I: shows or hides the best trade so far today on the chart, and says what it would have made. */
   private void toggleHindsight() {
      hindsight = !hindsight;
      String symbol = symbol();
      String[] parts = symbol == null ? null : hindsight(symbol, desk.market.minute);
      say(!hindsight ? "Hindsight off." : parts == null ? symbol + " has not risen yet today: no trade to catch. I hides it."
         : parts[2] + " I hides it.", hindsight ? WARN : MUTED);
   }

   /** The picked stock's stop while it trails, or null. */
   private Desk.Order trailing(String symbol) {
      Desk.Order stop = symbol == null ? null : desk.stop(symbol);
      return stop != null && stop.trail > 0 ? stop : null;
   }

   /**
    * G: a stop behind what you hold of the picked stock that follows the price as it runs your way and never back (1%
    * behind, or as far as the stop you had), or, on a trailing stop, leaves it where it is.
    */
   void toggleTrail() {
      String symbol = symbol();
      if (symbol == null || desk.market.closed()) {
         return;
      }
      Desk.Order on = trailing(symbol);
      if (on != null) {
         on.trail = 0;
         desk.save();
         say("The " + symbol + " stop stays at " + Money.dollars(on.price) + " now. G trails it again.", MUTED);
         return;
      }
      int held = desk.portfolio.shares(symbol);
      if (held == 0) {
         say("Buy or short " + symbol + " first: Trail puts a stop that follows it.", WARN);
         return;
      }
      Desk.Order stop = desk.stop(symbol);
      double now = desk.market.price(symbol);
      Desk.Order order = desk.setTrail(symbol, stop != null ? Math.abs(stop.price / now - 1) : 0.01);
      if (order == null) {
         say("Put the stop a little further from the price.", WARN);
         return;
      }
      say(trailNote(order), order.buy ? UP : DOWN);
   }

   /** "Trail 1%: Sell all if CRM falls to $72.65, rising with CRM." */
   private String trailNote(Desk.Order order) {
      return describe(order) + (order.above ? ", falling with " : ", rising with ") + order.symbol + ".";
   }

   /** K: draws every stock on the desk from the same open on the chart, or stops, and says which leads and which trails. */
   void toggleCompare() {
      if (!compare && desk.symbols().size() < 2) {
         say("Compare needs two stocks or more on the watch list.", WARN);
         return;
      }
      compare = !compare;
      say(compare ? compareNote() : "Compare off.", compare ? WARN : MUTED);
   }

   /** "Compare: TSN +0.63% leads, LMT -0.15% trails. K hides." at the minute now. */
   private String compareNote() {
      List<String> ranked = compared(desk.market.minute);
      return "Compare: " + ranked.get(0) + " leads, " + ranked.get(ranked.size() - 1) + " trails. K hides.";
   }

   /** The desk's stocks by their change from the open to {@code minute}, the best first, as "LMT +0.80%". */
   private List<String> compared(int minute) {
      List<String> symbols = desk.symbols();
      symbols.sort(java.util.Comparator.comparingDouble(s -> -desk.market.stock(s).path[minute] / desk.market.stock(s).open()));
      List<String> out = new ArrayList<>();
      for (String symbol : symbols) {
         Market.Stock stock = desk.market.stock(symbol);
         out.add(symbol + " " + Money.percent(stock.open(), stock.path[minute]));
      }
      return out;
   }

   /** {@code other}'s price at {@code minute} on {@code picked}'s scale: the same change from the same open. */
   static double onScaleOf(Market.Stock picked, Market.Stock other, int minute) {
      return picked.open() * other.path[minute] / other.open();
   }

   /**
    * The best single trade in {@code symbol} from the open to {@code upTo}, in three pieces: "CRM's best trade so far:
    * buy at 10:41 AM for $75.20", "sell at 2:58 PM for $78.10, +3.86%, about +$386 with all your money in it" and the
    * short "In hindsight, CRM: +3.86%, about +$386 with all your money." Null when it has not risen.
    */
   private String[] hindsight(String symbol, int upTo) {
      Market.Stock stock = desk.market.stock(symbol);
      int[] best = Market.bestTrade(stock.path, upTo);
      if (best == null) {
         return null;
      }
      double buy = stock.path[best[0]];
      double sell = stock.path[best[1]];
      String gain = Money.percent(buy, sell) + ", about " + Money.change(desk.portfolio.openingWorth() * (sell / buy - 1)) + " with all your money";
      return new String[] {symbol + "'s best trade " + (upTo >= Market.CLOSE ? "today" : "so far") + ": buy at " + Market.clock(best[0])
         + " for " + Money.dollars(buy), "sell at " + Market.clock(best[1]) + " for " + Money.dollars(sell) + ", " + gain + " in it",
         "In hindsight, " + symbol + ": " + gain + "."};
   }

   /** What a screen reader says for the desk: the time, the picked stock and your money. */
   private String summary() {
      Market market = desk.market;
      StringBuilder out = new StringBuilder("Trading desk, day " + market.day + ", " + Market.clock(market.minute)
         + (market.closed() ? ", closed. " : desk.speed == Desk.PAUSED ? ", paused. " : ", open. "));
      String symbol = symbol();
      if (symbol != null) {
         Market.Stock stock = market.stock(symbol);
         double price = stock.path[market.minute];
         out.append(symbol).append(' ').append(Money.dollars(price)).append(", ").append(Money.percent(stock.open(), price))
            .append(" today");
         int held = desk.portfolio.shares(symbol);
         out.append(held > 0 ? ", you hold " + held + ", " + Money.change(held * (price - paid(symbol))) + " on what you paid. "
            : held < 0 ? ", you are short " + -held + ", " + Money.change(held * (price - paid(symbol))) + " on what you shorted at. " : ". ");
         List<double[]> trips = desk.portfolio.trips(symbol);
         if (!trips.isEmpty()) {
            out.append(trips.size()).append(trips.size() == 1 ? " sale" : " sales").append(" of it today made ")
               .append(Money.change(trips.stream().mapToDouble(t -> t[4]).sum())).append(". ");
         }
         Desk.Order trail = trailing(symbol);
         if (trail != null) {
            out.append(describe(trail)).append(outcome(trail)).append(". ");
         }
         if (stock.report > market.minute) {
            out.append(reportNote(stock)).append(": a 3% to 7% jump, up or down. ");
         }
         if (tab == DAYS) {
            out.append("Days tab: ").append(daysChange(bars(symbol))).append(". ");
         } else if (tab == CHART && hindsight && !market.closed()) {
            String[] parts = hindsight(symbol, market.minute);
            out.append(parts == null ? "In hindsight, no rise to catch yet. " : "In hindsight, " + parts[0] + ", " + parts[1] + ". ");
         }
         if (tab == CHART && compare) {
            out.append("Compared from the open: ").append(String.join(", ", compared(market.minute))).append(". ");
         }
      }
      if (!desk.tries.isEmpty()) {
         out.append("Try ").append(desk.tries.size() + 1).append(" of this day. ");
      }
      out.append("Net worth ").append(Money.dollars(desk.portfolio.worth(market))).append(", ").append(ordinal(desk.rank(false)))
         .append(" of ").append(desk.rivals.size() + 1).append(". H hears the chart, L listens live.");
      return out.toString();
   }

   /** Says what the orders the last tick reached did, and rings the bell twice when one traded. */
   private void announceFills() {
      for (Portfolio.Trade fill : desk.fills) {
         if (fill.shares != 0) {
            // From the chart's right edge, where the line was reached.
            flights.add(new Flight(fill.symbol, fill.shares, card.x + card.width - 60, card.y + card.height / 2));
         }
         String at = Market.clock(fill.minute) + ": your " + fill.symbol + " line ";
         if (fill.shares > 0) {
            say(at + (desk.portfolio.shares(fill.symbol) == 0 ? "covered " : "bought ") + fill.shares + " at " + Money.dollars(fill.price) + ".", UP);
         } else if (fill.shares < 0) {
            say(at + "sold " + -fill.shares + " at " + Money.dollars(fill.price) + ".", DOWN);
         } else {
            say(at + "was reached at " + Money.dollars(fill.price) + ", with nothing to trade.", WARN);
         }
      }
      if (!desk.fills.isEmpty()) {
         bell.ring(2);
      }
   }

   /** The order a click at {@code y} on the chart would cancel (its line within 5 px), or null. */
   private Desk.Order orderAt(String symbol, int y) {
      for (Desk.Order order : desk.orders) {
         if (order.symbol.equals(symbol) && Math.abs(yOfPlot(order.price) - y) <= 5) {
            return order;
         }
      }
      return null;
   }

   int yOfPlot(double price) {
      return plot.y + plot.height - (int) Math.round((price - plotLow) / plotSpan * plot.height);
   }

   private double priceOfPlot(int y) {
      return plotLow + (double) (plot.y + plot.height - y) / plot.height * plotSpan;
   }

   /** Whether the pointer is over the chart where a click places or cancels an order. */
   private boolean onPlot(int x, int y) {
      return plot != null && tab == CHART && !desk.market.closed() && symbol() != null && plot.contains(x, y);
   }

   /** A click on the chart: cancels the order line under it, or puts one at that price. */
   private void clickPlot(int y) {
      String symbol = symbol();
      Desk.Order order = orderAt(symbol, y);
      if (order != null) {
         desk.cancel(order);
         say("Cancelled the " + symbol + " line at " + Money.dollars(order.price) + ".", MUTED);
      } else {
         placed(desk.setOrder(symbol, priceOfPlot(y)));
      }
   }

   /** - and =: a line 1% below or above the price, or the line on that side moved 1% further out. */
   private void nudgeOrder(boolean above) {
      String symbol = symbol();
      if (symbol == null || desk.market.closed()) {
         return;
      }
      Desk.Order order = desk.order(symbol, above);
      double from = order != null ? order.price : desk.market.price(symbol);
      placed(desk.setOrder(symbol, from * (above ? 1.01 : 0.99)));
   }

   private void placed(Desk.Order order) {
      if (order == null) {
         say("Put the line a little further from the price.", WARN);
      } else {
         say(describe(order) + outcome(order) + (narrow || low ? ". Drag to move, tap to cancel." : ". Drag to move, click to cancel."), order.buy ? UP : DOWN);
      }
   }

   /** "Buy max if CRM falls to $75.00", "Sell all if CRM rises to $80.00", "Cover all if CRM rises to $80.00". */
   private String describe(Desk.Order order) {
      long tenths = Math.round(order.trail * 1000);
      String trail = tenths == 0 ? "" : "Trail " + tenths / 10 + (tenths % 10 == 0 ? "" : "." + tenths % 10) + "%: ";
      return trail + (!order.buy ? "Sell all" : desk.portfolio.shares(order.symbol) < 0 ? "Cover all" : "Buy max") + " if " + order.symbol + (order.above ? " rises to " : " falls to ")
         + Money.dollars(order.price);
   }

   /**
    * What {@code order} would come to if it filled at its line, for its tag: ": +$41.20" on what was paid (or shorted
    * at) for a sell or a cover, ": 131 shares" for a buy.
    */
   String outcome(Desk.Order order) {
      int held = desk.portfolio.shares(order.symbol);
      if (order.buy && held >= 0) {
         int shares = (int) (desk.portfolio.cash / order.price);
         return ": " + shares + (shares == 1 ? " share" : " shares");
      }
      return ": " + Money.change(held * (order.price - paid(order.symbol)));
   }

   private void speed(int speed) {
      desk.setSpeed(speed);
   }

   private String symbol() {
      List<String> symbols = desk.symbols();
      return symbols.isEmpty() ? null : symbols.get(Math.max(0, Math.min(selected, symbols.size() - 1)));
   }

   /** How many shares a trade button would want: Buy max and Sell all as many as there are. */
   private static int want(int count) {
      return count == Integer.MIN_VALUE ? Integer.MAX_VALUE : Math.abs(count);
   }

   /**
    * A trade button's name for the position in {@code symbol}: the sells short while none are held ("Short 10",
    * "Short max") and the buys cover while it is short ("Cover 1", "Cover all").
    */
   private String tradeLabel(int count, String symbol) {
      int held = symbol == null ? 0 : desk.portfolio.shares(symbol);
      String amount = count == Integer.MAX_VALUE || count == Integer.MIN_VALUE ? null : String.valueOf(Math.abs(count));
      if (count < 0 && held <= 0) {
         return "Short " + (amount == null ? "max" : amount);
      }
      if (count > 0 && held < 0) {
         return "Cover " + (amount == null ? "all" : amount);
      }
      return (count > 0 ? "Buy " : "Sell ") + (amount != null ? amount : count > 0 ? "max" : "all");
   }

   /** How many shares the trade button for {@code count} would trade in the picked stock now (0 for none). */
   private int wouldTrade(int count) {
      String symbol = symbol();
      return symbol == null ? 0 : count > 0 ? desk.canBuy(symbol, want(count)) : desk.canSell(symbol, want(count));
   }

   /** Why a trade button would trade nothing. */
   private String cannot(int count, String symbol) {
      return count > 0 ? "Not enough cash for a share of " + symbol + " at " + Money.dollars(desk.market.price(symbol)) + "."
         : "No room to short more: what you owe is worth your net worth. Cover some first.";
   }

   /** The second line on a trade button: what it would cost or bring now ("$761.40", "131 shares", "only 3", "no cash"). */
   private String buttonNote(int count) {
      int n = wouldTrade(count);
      if (n == 0) {
         return count > 0 ? "no cash" : "no room";
      }
      if (want(count) == Integer.MAX_VALUE) {
         return n + (n == 1 ? " share" : " shares");
      }
      return n < want(count) ? "only " + n : Money.dollars(n * desk.market.price(symbol()));
   }

   /** Pointing at a trade button: "Buys 10 CRM for $761.40, leaving $9,238.60 cash." or the sale's gain on what was paid. */
   private String tradePreview(int count) {
      String symbol = symbol();
      int n = wouldTrade(count);
      if (n == 0) {
         return cannot(count, symbol);
      }
      double total = n * desk.market.price(symbol);
      int held = desk.portfolio.shares(symbol);
      if (count < 0 && held <= 0) {
         return "Shorts " + n + " " + symbol + " for " + Money.dollars(total) + ": you owe the shares and gain if " + symbol + " falls.";
      }
      if (count > 0 && held < 0) {
         double cost = -desk.portfolio.holdings.get(symbol).cost * n / -held;
         return "Covers " + n + " " + symbol + " for " + Money.dollars(total) + ": " + Money.change(cost - total) + " ("
            + Money.percent(cost, 2 * cost - total) + ") on what you shorted.";
      }
      if (count > 0) {
         return "Buys " + n + " " + symbol + " for " + Money.dollars(total) + ", leaving " + Money.dollars(desk.portfolio.cash - total) + " cash.";
      }
      Portfolio.Holding holding = desk.portfolio.holdings.get(symbol);
      double cost = holding.cost * n / holding.shares;
      return "Sells " + n + " " + symbol + " for " + Money.dollars(total) + ": " + Money.change(total - cost) + " ("
         + Money.percent(cost, total) + ") on what you paid.";
   }

   void trade(int count) {
      String symbol = symbol();
      if (symbol == null) {
         say("Add a ticker above first.", WARN);
         return;
      }
      double price = desk.market.price(symbol);
      String verb = tradeLabel(count, symbol).split(" ")[0];
      int done = count > 0 ? desk.buy(symbol, want(count)) : desk.sell(symbol, want(count));
      if (done == 0) {
         say(cannot(count, symbol), WARN);
      } else {
         say((verb.equals("Buy") ? "Bought " : verb.equals("Cover") ? "Covered " : verb.equals("Short") ? "Shorted " : "Sold ") + done + " " + symbol + " at " + Money.dollars(price) + ", "
            + Money.dollars(done * price) + (count > 0 ? " in all." : verb.equals("Short") ? " in, the shares owed." : " back."), count > 0 ? UP : DOWN);
         for (Button button : buttons) {
            if (button.count == count) {
               flights.add(new Flight(symbol, count > 0 ? done : -done, (int) button.bounds.getCenterX(), (int) button.bounds.getCenterY()));
            }
         }
      }
      // A stock sold off the watch list leaves the desk, so keep the pick in range.
      selected = Math.max(0, Math.min(selected, desk.symbols().size() - 1));
   }

   private void nextDay() {
      desk.nextDay();
      startOverArmed = false;
      say("Day " + desk.market.day + ": the market opens at 9:30.", TEXT);
   }

   private void tryAgain() {
      if (desk.tryAgain()) {
         say("Day " + desk.market.day + " again from 9:30, try " + (desk.tries.size() + 1) + ". Your last try made "
            + Money.change(desk.tries.get(desk.tries.size() - 1) - desk.portfolio.openingWorth()) + "; its trades show faintly.", TEXT);
      }
   }

   private void startOver() {
      if (!startOverArmed) {
         startOverArmed = true;
         return;
      }
      startOverArmed = false;
      desk.startOver();
      say("A fresh start: day 1 with " + Money.dollars(Portfolio.START) + ".", TEXT);
   }

   private void say(String text, Color color) {
      message = text;
      messageColor = color;
      messageUntil = System.currentTimeMillis() + MESSAGE_MS;
   }

   void press(int x, int y) {
      for (Button button : buttons) {
         if (button.shown.getAsBoolean() && button.bounds.contains(x, y)) {
            if (!button.label.equals("Start over")) {
               startOverArmed = false;
            }
            button.action.run();
            return;
         }
      }
      for (int i = 0; i < rows.length; i++) {
         if (rows[i] != null && rows[i].contains(x, y)) {
            selected = i;
            return;
         }
      }
      // Anywhere else a press points, as a mouse does before it clicks: a finger has no other way to.
      mouseX = x;
      mouseY = y;
      pressed = onPlot(x, y) ? new java.awt.Point(x, y) : null;
      moving = pressed != null ? orderAt(symbol(), y) : null;
      slid = false;
   }

   /** A finger (or a held mouse) sliding over the desk: it reads the chart, or carries the order line it was pressed on. */
   void drag(int x, int y) {
      mouseX = x;
      mouseY = y;
      slid |= pressed != null && (Math.abs(x - pressed.x) > SLIDE || Math.abs(y - pressed.y) > SLIDE);
   }

   /**
    * Lifting where the chart was pressed puts (or cancels) an order line there; after a slide along it, nothing, unless
    * the press landed on a line: then the line moves to where it is let go.
    */
   void release(int x, int y) {
      drag(x, y);
      if (pressed != null && !slid && onPlot(pressed.x, pressed.y)) {
         startOverArmed = false;
         clickPlot(pressed.y);
      } else if (moving != null && desk.orders.contains(moving) && onPlot(pressed.x, pressed.y)) {
         // A line the market filled during the drag is gone, and stays gone.
         startOverArmed = false;
         moveOrder(moving, Math.max(plot.y, Math.min(plot.y + plot.height, y)));
      }
      pressed = null;
      moving = null;
   }

   /** Puts {@code order}'s line at {@code y} instead, on whichever side of the price that is; too near the price, it stays. */
   private void moveOrder(Desk.Order order, int y) {
      Desk.Order moved = desk.setOrder(order.symbol, priceOfPlot(y));
      if (moved == null) {
         say("Too near the price: the line stays at " + Money.dollars(order.price) + ".", WARN);
         return;
      }
      // On its own side, setOrder already put the new line in its place; across the price, the old one goes too.
      desk.cancel(order);
      if (order.trail > 0 && moved == desk.stop(order.symbol)) {
         // A trailing stop dragged nearer or further keeps trailing, from there.
         Desk.Order trailed = desk.setTrail(order.symbol, Math.abs(moved.price / desk.market.price(order.symbol) - 1));
         moved = trailed != null ? trailed : moved;
      }
      say("Moved: " + describe(moved) + outcome(moved) + ".", moved.buy ? UP : DOWN);
   }

   private void key(KeyEvent event) {
      int code = event.getKeyCode();
      int count = desk.symbols().size();
      if (code == KeyEvent.VK_UP && count > 0) {
         selected = (selected + count - 1) % count;
         return;
      }
      if (code == KeyEvent.VK_DOWN && count > 0) {
         selected = (selected + 1) % count;
         return;
      }
      char key = code == KeyEvent.VK_ENTER ? '\n' : Character.toLowerCase(event.getKeyChar());
      if (key == 'n') {
         key = '\n';
      }
      if (key == ' ') {
         // Space pauses, or plays again when paused.
         speed(desk.speed == Desk.PAUSED ? Desk.NORMAL : Desk.PAUSED);
         return;
      }
      if (key == 'r') {
         tab = tab == RACE ? CHART : RACE;
         return;
      }
      if (key == '-' || key == '=' || key == '+') {
         nudgeOrder(key != '-');
         return;
      }
      if (key == 'l') {
         ear.live = !ear.live;
         say(ear.live ? "Listening live: a note each minute for the picked stock, higher when it is higher on the chart. L stops."
            : "Stopped listening live.", MUTED);
         return;
      }
      if (key == 'j') {
         // J skips from any tab, not only where its button shows.
         skip();
         return;
      }
      if (key == 'o') {
         String symbol = symbol();
         if (symbol != null && desk.orders.removeIf(order -> order.symbol.equals(symbol))) {
            desk.save();
            say("Cancelled the " + symbol + " lines.", MUTED);
         }
         return;
      }
      for (Button button : buttons) {
         if (button.key == key && button.shown.getAsBoolean()) {
            if (!button.label.equals("Start over")) {
               startOverArmed = false;
            }
            button.action.run();
            return;
         }
      }
   }

   // ---- painting ----

   @Override
   protected void paintComponent(Graphics graphics) {
      Graphics2D g = (Graphics2D) graphics;
      g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
      g.setColor(background);
      g.fillRect(0, 0, getWidth(), getHeight());
      paintHeader(g);
      paintWatch(g);
      plot = null;
      if (desk.market.closed()) {
         if (tab == RACE) {
            paintStandings(g);
         } else if (tab == DAYS) {
            paintDays(g, new Rectangle(closeCard.x, closeCard.y, closeCard.width, closeCard.height - closeFoot));
         } else {
            paintClose(g);
         }
      } else {
         if (tab == RACE) {
            paintRace(g);
         } else if (tab == DAYS) {
            paintDays(g, card);
         } else {
            paintChart(g);
         }
         paintPosition(g);
      }
      paintButtons(g);
      paintNews(g);
      paintFlights(g);
   }

   /** Each trade in flight: a chip with its shares and symbol, arcing from its button to the stock's row. */
   private void paintFlights(Graphics2D g) {
      List<String> symbols = desk.symbols();
      for (Flight flight : flights) {
         int i = symbols.indexOf(flight.symbol);
         if (flight.age >= FLY || i < 0 || i >= rows.length || rows[i] == null) {
            continue;
         }
         double t = (double) flight.age / FLY;
         double p = 1 - Math.pow(1 - t, 3);
         int toX = rows[i].x + 120;
         int toY = rows[i].y + rows[i].height / 2;
         int w = width(g, flight.label, BOLD) + 14;
         int x = (int) Math.round(flight.fromX + (toX - flight.fromX) * p) - w / 2;
         int y = (int) Math.round(flight.fromY + (toY - flight.fromY) * p - Math.sin(Math.PI * p) * 40) - 10;
         g.setColor(flight.buy ? UP : DOWN);
         g.fillRoundRect(x, y, w, 20, 20, 20);
         g.setColor(new Color(255, 255, 255, 200));
         g.drawRoundRect(x, y, w, 20, 20, 20);
         text(g, flight.label, BOLD, new Color(10, 16, 40), x + 7, y + 15);
      }
   }

   private void paintHeader(Graphics2D g) {
      Market market = desk.market;
      g.setColor(new Color(0, 0, 0, 70));
      g.fillRect(0, 0, width, header);
      text(g, "Day " + market.day, BIG, accent, 14, 30);
      int x = 14 + width(g, "Day " + market.day, BIG) + 12;
      text(g, Market.clock(market.minute), PLAIN, TEXT, x, 29);
      x += width(g, "12:00 PM", PLAIN) + 10;
      String state = market.closed() ? "CLOSED" : desk.speed == Desk.PAUSED ? "PAUSED" : "OPEN";
      Color color = market.closed() ? DOWN : desk.speed == Desk.PAUSED ? WARN : UP;
      int pill = width(g, state, SMALL) + 14;
      g.setColor(color);
      g.fillRoundRect(x, 14, pill, 18, 18, 18);
      text(g, state, SMALL, new Color(10, 16, 40), x + 7, 27);

      double worth = Double.isNaN(shownWorth) ? desk.portfolio.worth(market) : shownWorth;
      double opening = desk.portfolio.openingWorth();
      String value = Money.dollars(worth);
      int valueX = width - 14 - width(g, value, BIG);
      text(g, value, BIG, TEXT, valueX, narrow ? 29 : 38);
      // Your place among the five traders by net worth.
      int rank = desk.rank(false);
      String place = ordinal(rank) + " of " + (desk.rivals.size() + 1);
      String today = Money.change(worth - opening) + " today";
      double cashNow = shownCash();
      String cash = "Cash " + Money.dollars(cashNow);
      // While the cash rolls after a trade: red as it is spent, green as a sale pays.
      Color cashColor = cashNow > desk.portfolio.cash ? DOWN : cashNow < desk.portfolio.cash ? UP : MUTED;
      int right = width - 14 - width(g, today, SMALL);
      if (narrow) {
         // Under the net worth, beside the speed buttons: the place and today's change, then the cash.
         text(g, today, SMALL, worth >= opening ? UP : DOWN, right, 49);
         text(g, place, BOLD, rank == 1 ? UP : WARN, right - 10 - width(g, place, BOLD), 49);
         text(g, cash, SMALL, cashColor, width - 14 - width(g, cash, SMALL), 64);
         return;
      }
      text(g, place, BOLD, rank == 1 ? UP : WARN, valueX - 12 - width(g, place, BOLD), 37);
      text(g, today, SMALL, worth >= opening ? UP : DOWN, right, 17);
      cash += "   ";
      text(g, cash, SMALL, cashColor, right - width(g, cash, SMALL), 17);
   }

   private void paintWatch(Graphics2D g) {
      List<String> symbols = desk.symbols();
      for (int i = 0; i < rows.length; i++) {
         rows[i] = null;
      }
      if (symbols.isEmpty()) {
         text(g, "Type tickers in the box above,", PLAIN, MUTED, watchBox.x + 10, watchBox.y + 26);
         text(g, "then press Enter.", PLAIN, MUTED, watchBox.x + 10, watchBox.y + 44);
         return;
      }
      // Wide, a short list's rows grow to fill the column (up to 60 px), with longer sparklines.
      int rowHeight = Math.min(narrow ? 36 : 60, watchBox.height / symbols.size());
      for (int i = 0; i < symbols.size() && i < rows.length; i++) {
         String symbol = symbols.get(i);
         Market.Stock stock = desk.market.stock(symbol);
         if (stock == null) {
            continue;
         }
         Rectangle row = new Rectangle(watchBox.x, watchBox.y + i * rowHeight, watchBox.width, rowHeight - 4);
         rows[i] = row;
         boolean picked = i == selected;
         g.setColor(picked ? withAlpha(accent, 60) : row.contains(mouseX, mouseY) ? new Color(255, 255, 255, 30) : new Color(255, 255, 255, 14));
         g.fillRoundRect(row.x, row.y, row.width, row.height, 10, 10);
         if (picked) {
            g.setColor(accent);
            g.fillRoundRect(row.x, row.y + 4, 4, row.height - 8, 4, 4);
         }
         double price = stock.path[desk.market.minute];
         boolean up = price >= stock.open();
         // The text sits in the middle of a tall row.
         int dy = Math.max(0, (row.height - 36) / 2);
         int top = row.y + dy + Math.min(17, row.height / 2 + 4);
         text(g, symbol, TITLE, TEXT, row.x + 12, top);
         String price1 = Money.dollars(price);
         int priceW = width(g, price1, BOLD);
         if (stock.report > desk.market.minute) {
            // A pill after the symbol with the time it reports, when it fits before the price.
            String at = Market.clock(stock.report).replace(":00", "").replace(" ", "");
            int x = row.x + 18 + width(g, symbol, TITLE);
            int w = width(g, at, SMALL) + 8;
            if (x + w < row.x + 152 - priceW) {
               g.setColor(WARN);
               g.drawRoundRect(x, top - 12, w, 14, 7, 7);
               text(g, at, SMALL, WARN, x + 4, top - 1);
            }
         }
         // A price that moved this minute lights up green or red for a moment, like a live board.
         int fade = FLASH - (ticks - minuteTick);
         int minute = desk.market.minute;
         if (fade > 0 && minute > 0 && !price1.equals(Money.dollars(stock.path[minute - 1]))) {
            g.setColor(withAlpha(price > stock.path[minute - 1] ? UP : DOWN, 110 * fade / FLASH));
            g.fillRoundRect(row.x + 156 - priceW, top - 13, priceW + 8, 17, 8, 8);
         }
         text(g, price1, BOLD, TEXT, row.x + 160 - priceW, top);
         // A trade that has just landed in this row: the row glows in the trade's color.
         for (Flight flight : flights) {
            if (flight.symbol.equals(symbol) && flight.age >= FLY) {
               g.setColor(withAlpha(flight.buy ? UP : DOWN, 230 * (FLY + LAND - flight.age) / LAND));
               g.setStroke(new BasicStroke(2f));
               g.drawRoundRect(row.x, row.y, row.width, row.height, 10, 10);
               g.setStroke(new BasicStroke(1f));
            }
         }
         if (row.height >= 30) {
            int held = desk.portfolio.shares(symbol);
            String note = held > 0 ? held + " held" : held < 0 ? -held + " short" : "";
            if (held != 0 && !desk.watch().contains(symbol)) {
               note += ", off list";
            }
            text(g, note, SMALL, accent, row.x + 12, row.y + dy + 31);
            String change = Money.percent(stock.open(), price);
            text(g, change, SMALL, up ? UP : DOWN, row.x + 160 - width(g, change, SMALL), row.y + dy + 31);
         }
         paintLine(g, stock, new Rectangle(row.x + 170, row.y + 5, row.width - 178, row.height - 10), false);
      }
   }

   /** The stock's day so far inside {@code box}: the line, and for the big chart a fill, grid, labels and trades. */
   private void paintLine(Graphics2D g, Market.Stock stock, Rectangle box, boolean big) {
      int now = desk.market.minute;
      double[] range = range(stock, big);
      double low = range[0];
      double lowF = low;
      double span = range[1];
      if (big) {
         plot = box;
         plotLow = low;
         plotSpan = span;
      }
      java.util.function.DoubleToIntFunction yOf = price -> box.y + box.height - (int) Math.round((price - lowF) / span * box.height);
      int end = chartEnd(now);
      java.util.function.IntUnaryOperator xOf = m -> box.x + (int) Math.round((double) m * box.width / end);
      boolean up = stock.path[now] >= stock.open();
      Color line = up ? UP : DOWN;

      if (big) {
         // Compared, the stocks share the open and the scale reads in percent from it.
         paintScale(g, box, low, span, compare ? stock.open() : 0);
         // Time lines on the clock's quarter, half or whole hours, or every two hours, at least 48 px apart.
         int step = 15;
         while (step < 120 && step * box.width < 48 * end) {
            step *= 2;
         }
         int first = (step - OPEN_CLOCK % step) % step;
         for (int m = first == 0 ? step : first; m <= end; m += step) {
            int x = xOf.applyAsInt(m);
            g.setColor(new Color(255, 255, 255, 22));
            g.drawLine(x, box.y, x, box.y + box.height);
            String name = timeLabel(m);
            text(g, name, SMALL, MUTED, x - width(g, name, SMALL) / 2, box.y + box.height + 14);
         }
         // The fill under the line, up to the minute you bought it when you hold it (your stake is shaded from there).
         int since = desk.portfolio.heldSince(stock.symbol);
         int filled = since >= 0 ? since : now;
         int[] xs = new int[filled + 3];
         int[] ys = new int[filled + 3];
         for (int m = 0; m <= filled; m++) {
            xs[m] = xOf.applyAsInt(m);
            ys[m] = yOf.applyAsInt(stock.path[m]);
         }
         xs[filled + 1] = xOf.applyAsInt(filled);
         ys[filled + 1] = box.y + box.height;
         xs[filled + 2] = box.x;
         ys[filled + 2] = box.y + box.height;
         g.setColor(withAlpha(line, since >= 0 ? 20 : 40));
         g.fillPolygon(xs, ys, filled + 3);
         // Each headline that moved this stock (its own or the market's): a faint band over the minutes it has pushed so far.
         for (Market.Headline news : newsOf(stock.symbol)) {
            int x1 = xOf.applyAsInt(news.minute);
            g.setColor(withAlpha(news.up ? UP : DOWN, 28));
            g.fillRect(x1, box.y, Math.max(2, xOf.applyAsInt(Math.min(now, news.minute + news.length)) - x1), box.height);
         }
         // Your stake: from the minute you bought, the gap between the price and what you paid, green above it, red below.
         if (since >= 0) {
            double paid = paid(stock.symbol);
            int paidY = yOf.applyAsInt(paid);
            for (int m = since; m <= now; m++) {
               int x1 = xOf.applyAsInt(m);
               int y = yOf.applyAsInt(stock.path[m]);
               // A short gains as the price falls, so its stake is green below what it was shorted at.
               g.setColor(withAlpha((stock.path[m] >= paid) == (desk.portfolio.shares(stock.symbol) > 0) ? UP : DOWN, 110));
               g.fillRect(x1, Math.min(y, paidY), Math.max(1, xOf.applyAsInt(m + 1) - x1), Math.max(1, Math.abs(y - paidY)));
            }
         }
         // Each stake you closed today stays shaded, fainter, over the minutes you held it, by the price it closed against.
         for (double[] trip : desk.portfolio.trips(stock.symbol)) {
            if (trip[5] == 1 && trip[1] <= now) {
               int paidY = clampY(box, yOf.applyAsInt(trip[2]));
               boolean longs = trip[3] < 0;
               for (int m = (int) trip[0]; m < (int) trip[1]; m++) {
                  int x1 = xOf.applyAsInt(m);
                  int y = yOf.applyAsInt(stock.path[m]);
                  g.setColor(withAlpha((stock.path[m] >= trip[2]) == longs ? UP : DOWN, 55));
                  g.fillRect(x1, Math.min(y, paidY), Math.max(1, xOf.applyAsInt(m + 1) - x1), Math.max(1, Math.abs(y - paidY)));
               }
            }
         }
      }

      // The open, dashed.
      int openY = yOf.applyAsInt(stock.open());
      g.setColor(new Color(255, 255, 255, big ? 90 : 60));
      for (int x = box.x; x < box.x + box.width; x += 6) {
         g.drawLine(x, openY, Math.min(x + 2, box.x + box.width), openY);
      }

      if (big && compare) {
         paintCompared(g, stock, now, xOf, yOf, box);
      }
      g.setColor(line);
      g.setStroke(new BasicStroke(big ? 2f : 1.4f));
      for (int m = 1; m <= now; m++) {
         g.drawLine(xOf.applyAsInt(m - 1), yOf.applyAsInt(stock.path[m - 1]), xOf.applyAsInt(m), yOf.applyAsInt(stock.path[m]));
      }
      g.setStroke(new BasicStroke(1f));
      int dot = big ? 8 : 5;
      g.fillOval(xOf.applyAsInt(now) - dot / 2, yOf.applyAsInt(stock.path[now]) - dot / 2, dot, dot);
      if (big && desk.speed != Desk.PAUSED && !desk.market.closed() && !still()) {
         // While the market runs, a ring keeps spreading from the price now, once a second.
         int beat = ticks % 25;
         int r = dot / 2 + beat / 2;
         g.setColor(withAlpha(line, 170 * (25 - beat) / 25));
         g.drawOval(xOf.applyAsInt(now) - r, yOf.applyAsInt(stock.path[now]) - r, r * 2, r * 2);
      }

      if (big) {
         marks.clear();
         // A pin at the foot of the chart at each headline's minute, pointing the way it pushed.
         for (Market.Headline news : newsOf(stock.symbol)) {
            int x = xOf.applyAsInt(news.minute);
            int bottom = box.y + box.height - 1;
            g.setColor(news.up ? UP : DOWN);
            g.fillPolygon(new int[] {x - 5, x + 5, x}, news.up ? new int[] {bottom, bottom, bottom - 9} : new int[] {bottom - 9, bottom - 9, bottom}, 3);
            marks.add(new Rectangle(x - 6, bottom - 10, 12, 11));
         }
         // The rivals' trades in this stock: a dot in their color with their initial, filled for a buy, a ring for a sell.
         for (Rival rival : desk.rivals) {
            for (Portfolio.Trade trade : rival.portfolio.trades) {
               if (trade.symbol.equals(stock.symbol) && trade.minute <= now) {
                  int x = xOf.applyAsInt(trade.minute);
                  int y = yOf.applyAsInt(trade.price);
                  Color color = RIVALS[rival.kind];
                  boolean buy = trade.shares > 0;
                  g.setColor(buy ? color : new Color(10, 16, 40, 160));
                  g.fillOval(x - 7, y - 7, 14, 14);
                  marks.add(new Rectangle(x - 8, y - 8, 16, 16));
                  if (!buy) {
                     g.setColor(color);
                     g.setStroke(new BasicStroke(2f));
                     g.drawOval(x - 7, y - 7, 14, 14);
                     g.setStroke(new BasicStroke(1f));
                  }
                  String initial = rival.name.substring(0, 1);
                  text(g, initial, SMALL, buy ? new Color(10, 16, 40) : color, x - width(g, initial, SMALL) / 2, y + 4);
               }
            }
         }
         // Your last try's trades in this stock, as hollow ghosts of your markers, as the day reaches them.
         if (desk.ghost != null) {
            g.setColor(GHOST);
            for (Portfolio.Trade trade : desk.ghost.trades) {
               if (trade.symbol.equals(stock.symbol) && trade.minute <= now) {
                  int x = xOf.applyAsInt(trade.minute);
                  int y = yOf.applyAsInt(trade.price);
                  int[] ty = trade.shares > 0 ? new int[] {y + 14, y + 14, y + 4} : new int[] {y - 14, y - 14, y - 4};
                  g.drawPolygon(new int[] {x - 6, x + 6, x}, ty, 3);
                  marks.add(new Rectangle(x - 7, Math.min(ty[0], ty[2]) - 1, 14, 12));
               }
            }
         }
         for (Portfolio.Trade trade : desk.portfolio.trades) {
            if (trade.symbol.equals(stock.symbol) && trade.minute <= now) {
               int x = xOf.applyAsInt(trade.minute);
               int y = yOf.applyAsInt(trade.price);
               boolean buy = trade.shares > 0;
               g.setColor(buy ? UP : DOWN);
               int[] tx = {x - 6, x + 6, x};
               int[] ty = buy ? new int[] {y + 14, y + 14, y + 4} : new int[] {y - 14, y - 14, y - 4};
               g.fillPolygon(tx, ty, 3);
               g.setColor(Color.WHITE);
               g.drawPolygon(tx, ty, 3);
               marks.add(new Rectangle(x - 7, Math.min(ty[0], ty[2]) - 1, 14, 12));
            }
         }
         paintTrips(g, stock, now, xOf, yOf, box);
         if (hindsight) {
            paintHindsight(g, stock, now, xOf, yOf, box);
         }
         int held = desk.portfolio.shares(stock.symbol);
         if (held != 0) {
            double paid = paid(stock.symbol);
            orderLine(g, box, yOf.applyAsInt(paid), accent, paidTag(held) + Money.dollars(paid), 230, false);
            // On the price scale at the price now, what your shares have made or lost since you paid for them,
            // with a dotted line over to it from the price.
            double gain = held * (stock.path[now] - paid);
            String tag = Money.change(gain);
            Color color = gain >= -0.005 ? UP : DOWN;
            // The scale's column is 70 px wide: a big gain goes in the small font.
            Font font = width(g, tag, BOLD) + 10 <= 66 ? BOLD : SMALL;
            int w = Math.min(66, width(g, tag, font) + 10);
            int y = yOf.applyAsInt(stock.path[now]);
            int left = box.x + box.width + 2;
            int top = Math.max(box.y - 2, Math.min(box.y + box.height - 16, y - 9));
            g.setColor(withAlpha(color, 150));
            for (int x = xOf.applyAsInt(now) + 6; x < left; x += 5) {
               g.drawLine(x, y, Math.min(x + 1, left), y);
            }
            g.setColor(new Color(10, 16, 40, 235));
            g.fillRoundRect(left, top, w, 18, 9, 9);
            g.setColor(color);
            g.drawRoundRect(left, top, w, 18, 9, 9);
            text(g, tag, font, color, left + 5, top + 13);
         }
         Desk.Order trail = trailing(stock.symbol);
         if (trail != null && !trail.steps.isEmpty()) {
            // A trailing stop's staircase: each step it took behind the price since it began to trail.
            g.setColor(withAlpha(trail.buy ? UP : DOWN, 170));
            g.setStroke(new BasicStroke(2f));
            for (int i = 0; i < trail.steps.size(); i++) {
               double[] step = trail.steps.get(i);
               int x1 = xOf.applyAsInt((int) step[0]);
               int y1 = yOf.applyAsInt(step[1]);
               double[] next = i + 1 < trail.steps.size() ? trail.steps.get(i + 1) : null;
               int x2 = xOf.applyAsInt(next == null ? now : (int) next[0]);
               g.drawLine(x1, y1, x2, y1);
               if (next != null) {
                  g.drawLine(x2, y1, x2, yOf.applyAsInt(next[1]));
               }
            }
            g.setStroke(new BasicStroke(1f));
         }
         paintOrders(g, stock.symbol, box);
         if (stock.report > now) {
            // A report still to come today: a dotted line at its minute once the chart reaches it, and a tag at the top.
            int x = stock.report <= end ? xOf.applyAsInt(stock.report) : -1;
            g.setColor(WARN);
            for (int y = box.y; x >= 0 && y < box.y + box.height; y += 6) {
               g.drawLine(x, y, x, Math.min(y + 2, box.y + box.height));
            }
            String tag = fit(g, reportNote(stock), SMALL, box.width - 12);
            int w = width(g, tag, SMALL) + 10;
            int left = x >= 0 ? Math.max(box.x + 2, Math.min(x + 4, box.x + box.width - 2 - w)) : box.x + box.width - 2 - w;
            g.setColor(new Color(10, 16, 40, 230));
            g.fillRoundRect(left, box.y + 2, w, 15, 8, 8);
            g.setColor(WARN);
            g.drawRoundRect(left, box.y + 2, w, 15, 8, 8);
            text(g, tag, SMALL, WARN, left + 5, box.y + 13);
         }
         if (compare) {
            paintComparedTags(g, stock, now, xOf, yOf, box);
         }
         // While the chart is heard, a playhead at the minute playing, with its time and price.
         int heard = ear.minute();
         if (stock.symbol.equals(ear.hearing()) && heard <= now) {
            cursor(g, box, xOf.applyAsInt(heard), yOf.applyAsInt(stock.path[heard]), Market.clock(heard) + "  " + Money.dollars(stock.path[heard]), withAlpha(accent, 200));
         } else if (box.contains(mouseX, mouseY) && !(moving != null && slid)) {
            // Under the pointer: that minute's time, price and change, or the headline when a pin is near.
            int pointed = (int) Math.round((double) (mouseX - box.x) * end / box.width);
            Market.Headline near = newsNear(stock.symbol, pointed);
            int m = near != null ? near.minute : pointed;
            if (m <= now) {
               String tag = Market.clock(m) + "  " + (near != null ? near.text : compare ? String.join("  ", compared(m))
                  : Money.dollars(stock.path[m]) + "  " + Money.percent(stock.open(), stock.path[m]));
               cursor(g, box, xOf.applyAsInt(m), yOf.applyAsInt(stock.path[m]), tag, near != null ? (near.up ? UP : DOWN) : withAlpha(TEXT, 150));
            }
         }
      }
   }

   /** "Reports at 1:00 PM, in 1 h 20 min" for a stock that reports later today. */
   private String reportNote(Market.Stock stock) {
      int left = stock.report - desk.market.minute;
      return "Reports at " + Market.clock(stock.report) + ", in " + (left >= 60 ? left / 60 + " h " : "") + left % 60 + " min";
   }

   /** What a share of {@code symbol} cost you on average (or brought, for a short), or 0 when you hold none. */
   private double paid(String symbol) {
      int held = desk.portfolio.shares(symbol);
      return held != 0 ? desk.portfolio.holdings.get(symbol).cost / held : 0;
   }

   /** The tag on the line at {@link #paid}: "You paid " or, for a short, "You shorted at ". */
   private static String paidTag(int held) {
      return held < 0 ? "You shorted at " : "You paid ";
   }

   /** The headlines so far today that moved {@code symbol}: its own and the market-wide ones, oldest first. */
   private List<Market.Headline> newsOf(String symbol) {
      return desk.market.news(java.util.Collections.singletonList(symbol));
   }

   /** The headline about {@code symbol} within 4 minutes of {@code minute} (the nearest), so a pin is easy to point at; or null. */
   private Market.Headline newsNear(String symbol, int minute) {
      Market.Headline near = null;
      for (Market.Headline news : newsOf(symbol)) {
         if (Math.abs(news.minute - minute) <= 4 && (near == null || Math.abs(news.minute - minute) < Math.abs(near.minute - minute))) {
            near = news;
         }
      }
      return near;
   }

   /** A vertical line down the chart at {@code x}, a dot on the price at {@code y}, and {@code tag} along the top. */
   private void cursor(Graphics2D g, Rectangle box, int x, int y, String tag, Color color) {
      g.setColor(color);
      g.setStroke(new BasicStroke(2f));
      g.drawLine(x, box.y, x, box.y + box.height);
      g.setStroke(new BasicStroke(1f));
      g.fillOval(x - 6, y - 6, 12, 12);
      tag = fit(g, tag, SMALL, box.width - 10);
      int w = width(g, tag, SMALL) + 10;
      int left = Math.max(box.x, Math.min(x + 6, box.x + box.width - w));
      g.setColor(new Color(10, 16, 40, 230));
      g.fillRoundRect(left, box.y + 2, w, 15, 8, 8);
      g.setColor(color);
      g.drawRoundRect(left, box.y + 2, w, 15, 8, 8);
      text(g, tag, SMALL, TEXT, left + 5, box.y + 13);
   }

   /**
    * Compare: every other stock on the desk as a thin line in its own color, on the picked stock's scale from the same
    * open (their tags come later, over the rest of the chart).
    */
   private void paintCompared(Graphics2D g, Market.Stock picked, int now, java.util.function.IntUnaryOperator xOf,
         java.util.function.DoubleToIntFunction yOf, Rectangle box) {
      List<String> symbols = desk.symbols();
      g.setStroke(new BasicStroke(1.5f));
      for (int i = 0; i < symbols.size(); i++) {
         Market.Stock other = desk.market.stock(symbols.get(i));
         if (other != picked) {
            g.setColor(withAlpha(COMPARE[i % COMPARE.length], 210));
            for (int m = 1; m <= now; m++) {
               g.drawLine(xOf.applyAsInt(m - 1), yOf.applyAsInt(onScaleOf(picked, other, m - 1)), xOf.applyAsInt(m), yOf.applyAsInt(onScaleOf(picked, other, m)));
            }
         }
      }
      g.setStroke(new BasicStroke(1f));
   }

   /** Compare's tags, drawn over the rest of the chart: each stock's change at its line's price now. */
   private void paintComparedTags(Graphics2D g, Market.Stock picked, int now, java.util.function.IntUnaryOperator xOf,
         java.util.function.DoubleToIntFunction yOf, Rectangle box) {
      List<String> symbols = desk.symbols();
      List<int[]> tags = new ArrayList<>();
      for (int i = 0; i < symbols.size(); i++) {
         tags.add(new int[] {i, yOf.applyAsInt(onScaleOf(picked, desk.market.stock(symbols.get(i)), now))});
      }
      // Stacked down from each line's own height, then pushed back up from the foot if they run past it.
      tags.sort(java.util.Comparator.comparingInt(t -> t[1]));
      int[] tops = new int[tags.size()];
      for (int k = 0, next = box.y; k < tops.length; k++) {
         tops[k] = Math.max(next, tags.get(k)[1] - 7);
         next = tops[k] + 14;
      }
      for (int k = tops.length - 1, limit = box.y + box.height; k >= 0; k--) {
         tops[k] = Math.max(box.y, Math.min(tops[k], limit - 14));
         limit = tops[k];
      }
      for (int k = 0; k < tops.length; k++) {
         int i = tags.get(k)[0];
         Market.Stock stock = desk.market.stock(symbols.get(i));
         Color color = stock == picked ? (stock.path[now] >= stock.open() ? UP : DOWN) : COMPARE[i % COMPARE.length];
         String tag = stock.symbol + " " + Money.percent(stock.open(), stock.path[now]);
         int w = width(g, tag, SMALL) + 8;
         int left = Math.min(xOf.applyAsInt(now) + 8, box.x + box.width - w);
         g.setColor(new Color(10, 16, 40, 210));
         g.fillRoundRect(left, tops[k], w, 13, 7, 7);
         text(g, tag, SMALL, color, left + 4, tops[k] + 10);
      }
   }

   /**
    * The best single buy and later sell so far today, in gold: a ring at each end, a dashed line between them, the
    * span between their prices shaded, and a tag with the times, prices and gain.
    */
   private void paintHindsight(Graphics2D g, Market.Stock stock, int now, java.util.function.IntUnaryOperator xOf,
         java.util.function.DoubleToIntFunction yOf, Rectangle box) {
      int[] best = Market.bestTrade(stock.path, now);
      String tag;
      if (best == null) {
         tag = "Hindsight: no rise to catch yet";
      } else {
         double buy = stock.path[best[0]];
         double sell = stock.path[best[1]];
         int x1 = xOf.applyAsInt(best[0]);
         int y1 = yOf.applyAsInt(buy);
         int x2 = xOf.applyAsInt(best[1]);
         int y2 = yOf.applyAsInt(sell);
         g.setColor(withAlpha(WARN, 34));
         g.fillRect(x1, y2, Math.max(1, x2 - x1), y1 - y2);
         g.setColor(WARN);
         g.setStroke(new BasicStroke(2f));
         dashed(g, x1, y1, x2, y2);
         g.drawOval(x1 - 6, y1 - 6, 12, 12);
         g.drawOval(x2 - 6, y2 - 6, 12, 12);
         g.setStroke(new BasicStroke(1f));
         tag = "Hindsight: " + Market.clock(best[0]) + " " + Money.dollars(buy) + " to " + Market.clock(best[1]) + " "
            + Money.dollars(sell) + ", " + Money.percent(buy, sell);
      }
      tag = fitOr(g, tag, tag.substring("Hindsight: ".length()), SMALL, box.width - 12);
      int w = width(g, tag, SMALL) + 10;
      int top = box.y + box.height - 17;
      g.setColor(new Color(10, 16, 40, 220));
      g.fillRoundRect(box.x + 2, top, w, 15, 8, 8);
      g.setColor(WARN);
      g.drawRoundRect(box.x + 2, top, w, 15, 8, 8);
      text(g, tag, SMALL, TEXT, box.x + 7, top + 11);
   }

   /** A dashed line, drawn by hand: the web build's BasicStroke has no dashes. */
   private static void dashed(Graphics2D g, int x1, int y1, int x2, int y2) {
      double length = Math.max(1, Math.hypot(x2 - x1, y2 - y1));
      for (double d = 0; d < length; d += 9) {
         double e = Math.min(length, d + 5);
         g.drawLine((int) Math.round(x1 + (x2 - x1) * d / length), (int) Math.round(y1 + (y2 - y1) * d / length),
            (int) Math.round(x1 + (x2 - x1) * e / length), (int) Math.round(y1 + (y2 - y1) * e / length));
      }
   }

   private static int clampY(Rectangle box, int y) {
      return Math.max(box.y, Math.min(box.y + box.height, y));
   }

   /**
    * What each of today's sales (and covers) in {@code stock} made: a dashed line in green or red from where its stake
    * began, at what was paid, to the trade, and a tag beside the trade's marker with the gain or loss ("+$26.80"). A tag
    * that would cover an earlier one is left out; the line still shows.
    */
   private void paintTrips(Graphics2D g, Market.Stock stock, int now, java.util.function.IntUnaryOperator xOf,
         java.util.function.DoubleToIntFunction yOf, Rectangle box) {
      List<Rectangle> tags = new ArrayList<>();
      for (double[] trip : desk.portfolio.trips(stock.symbol)) {
         if (trip[1] > now) {
            continue;
         }
         Color color = trip[4] >= -0.005 ? UP : DOWN;
         int x1 = xOf.applyAsInt((int) trip[0]);
         int x2 = xOf.applyAsInt((int) trip[1]);
         int y2 = yOf.applyAsInt(stock.path[(int) trip[1]]);
         g.setColor(withAlpha(color, 200));
         g.setStroke(new BasicStroke(1.5f));
         dashed(g, x1, clampY(box, yOf.applyAsInt(trip[2])), x2, y2);
         g.setStroke(new BasicStroke(1f));
         String tag = Money.change(trip[4]);
         int w = width(g, tag, SMALL) + 8;
         // Over a sale's marker (it points down from above the price), under a cover's.
         int top = trip[3] < 0 ? y2 - 31 : y2 + 16;
         Rectangle r = new Rectangle(Math.max(box.x, Math.min(box.x + box.width - w, x2 - w / 2)),
            Math.max(box.y + 1, Math.min(box.y + box.height - 16, top)), w, 15);
         if (tags.stream().anyMatch(r::intersects)) {
            continue;
         }
         tags.add(r);
         marks.add(r);
         g.setColor(new Color(10, 16, 40, 225));
         g.fillRoundRect(r.x, r.y, r.width, r.height, 8, 8);
         g.setColor(color);
         g.drawRoundRect(r.x, r.y, r.width, r.height, 8, 8);
         text(g, tag, SMALL, color, r.x + 4, r.y + 11);
      }
   }

   /**
    * {@code stock}'s price scale so far as {low, span}; with {@code orders}, the big chart's (stretched to keep its
    * order lines in view), which the ear plays on too.
    */
   double[] range(Market.Stock stock, boolean orders) {
      double low = stock.open();
      double high = stock.open();
      for (int m = 0; m <= desk.market.minute; m++) {
         low = Math.min(low, stock.path[m]);
         high = Math.max(high, stock.path[m]);
      }
      if (orders) {
         // Keep every order line on the chart, and what you paid.
         for (Desk.Order order : desk.orders) {
            if (order.symbol.equals(stock.symbol)) {
               low = Math.min(low, order.price);
               high = Math.max(high, order.price);
               // And a trailing stop's staircase, from its first step.
               for (double[] step : order.steps) {
                  low = Math.min(low, step[1]);
                  high = Math.max(high, step[1]);
               }
            }
         }
         double paid = paid(stock.symbol);
         if (paid > 0) {
            low = Math.min(low, paid);
            high = Math.max(high, paid);
         }
         // And, compared, every other stock's line.
         for (String symbol : compare ? desk.symbols() : new ArrayList<String>()) {
            for (int m = 0; m <= desk.market.minute; m++) {
               double price = onScaleOf(stock, desk.market.stock(symbol), m);
               low = Math.min(low, price);
               high = Math.max(high, price);
            }
         }
      }
      // At least a 1% range, so a quiet morning is not drawn as wild swings.
      double room = Math.max(high - low, stock.open() * 0.01);
      double mid = (high + low) / 2;
      return new double[] {mid - room * 0.6, room * 1.2};
   }

   /**
    * The picked stock's order lines (green to buy, red to sell, with a tag saying what each does), and under the
    * pointer a preview of the line a click would put, or the hint that the chart takes clicks.
    */
   private void paintOrders(Graphics2D g, String symbol, Rectangle box) {
      boolean dragging = moving != null && slid && desk.orders.contains(moving);
      for (Desk.Order order : desk.orders) {
         if (order.symbol.equals(symbol)) {
            // The line being dragged stays faintly where it was until it is let go.
            orderLine(g, box, yOfPlot(order.price), withAlpha(order.buy ? UP : DOWN, dragging && order == moving ? 90 : 255),
               describe(order) + outcome(order), dragging && order == moving ? 90 : 230, false);
         }
      }
      if (dragging) {
         int y = Math.max(box.y, Math.min(box.y + box.height, mouseY));
         double price = Math.round(priceOfPlot(y) * 100) / 100.0;
         double now = desk.market.price(symbol);
         Desk.Order there = new Desk.Order(symbol, moving.buy, price > now, price);
         boolean near = Math.abs(price / now - 1) < 0.001;
         orderLine(g, box, y, near ? WARN : moving.buy ? UP : DOWN, near ? "Too near the price" : "Let go: " + describe(there) + outcome(there), 255, false);
         return;
      }
      if (!onPlot(mouseX, mouseY)) {
         if (desk.order(symbol, true) == null && desk.order(symbol, false) == null) {
            text(g, narrow || low ? "Slide to read, tap to set a buy or sell line" : "Click the chart to set a buy or sell line (- and = keys)", SMALL, withAlpha(MUTED, 170), box.x + 4, box.y + 12);
         }
         return;
      }
      if (slid) {
         return;
      }
      Desk.Order under = orderAt(symbol, mouseY);
      if (under != null) {
         orderLine(g, box, yOfPlot(under.price), WARN, (narrow || low ? "Drag or tap: " : "Drag to move, click to cancel: ") + describe(under) + outcome(under), 255, false);
         return;
      }
      double price = Math.round(priceOfPlot(mouseY) * 100) / 100.0;
      double now = desk.market.price(symbol);
      if (Math.abs(price / now - 1) < 0.001) {
         return;
      }
      boolean buy = desk.portfolio.shares(symbol) <= 0;
      Desk.Order preview = new Desk.Order(symbol, buy, price > now, price);
      orderLine(g, box, mouseY, withAlpha(buy ? UP : DOWN, 150), (narrow || low ? "Tap: " : "Click: ") + describe(preview) + outcome(preview), 150, true);
   }

   /**
    * A dashed line across {@code box} at {@code y}, with a tag holding {@code label} at its left end (or its right end, for the preview, so it never covers the tag of a line beside it).
    */
   private void orderLine(Graphics2D g, Rectangle box, int y, Color color, String label, int alpha, boolean right) {
      g.setColor(color);
      g.setStroke(new BasicStroke(1.5f));
      for (int x = box.x; x < box.x + box.width; x += 11) {
         g.drawLine(x, y, Math.min(x + 6, box.x + box.width), y);
      }
      g.setStroke(new BasicStroke(1f));
      String tag = fit(g, label, SMALL, box.width - 12);
      int w = width(g, tag, SMALL) + 10;
      int left = right ? box.x + box.width - 2 - w : box.x + 2;
      int top = y - 17 < box.y ? y + 2 : y - 17;
      // Slide a left tag along past any trade marker it would cover (a rival's 9:30 dot sits right at the edge).
      for (boolean moved = !right; moved; ) {
         moved = false;
         for (Rectangle mark : marks) {
            if (mark.x < left + w && left < mark.x + mark.width && mark.y < top + 15 && top < mark.y + mark.height
               && mark.x + mark.width + 2 + w <= box.x + box.width) {
               left = mark.x + mark.width + 2;
               moved = true;
            }
         }
      }
      g.setColor(new Color(10, 16, 40, alpha));
      g.fillRoundRect(left, top, w, 15, 8, 8);
      g.setColor(color);
      g.drawRoundRect(left, top, w, 15, 8, 8);
      text(g, tag, SMALL, TEXT, left + 5, top + 11);
   }

   private void paintChart(Graphics2D g) {
      g.setColor(new Color(255, 255, 255, 14));
      g.fillRoundRect(card.x, card.y, card.width, card.height, 12, 12);
      String symbol = symbol();
      if (symbol == null) {
         text(g, "No stock picked.", PLAIN, MUTED, card.x + 14, card.y + 24);
         return;
      }
      Market.Stock stock = desk.market.stock(symbol);
      double price = stock.path[desk.market.minute];
      int x = card.x + 14;
      text(g, symbol, BIG, accent, x, card.y + 25);
      x += width(g, symbol, BIG) + 10;
      text(g, Money.dollars(price), BIG, TEXT, x, card.y + 25);
      x += width(g, Money.dollars(price), BIG) + 10;
      boolean up = price >= stock.open();
      String change = Money.change(price - stock.open()) + " (" + Money.percent(stock.open(), price) + ") today";
      text(g, fitOr(g, change, Money.percent(stock.open(), price), PLAIN, tabsX() - 8 - x), PLAIN, up ? UP : DOWN, x, card.y + 24);
      // A row shorter than the card, so Compare, Hindsight and Hear sit under its time labels.
      paintLine(g, stock, new Rectangle(card.x + 14, card.y + 38, card.width - 84, card.height - 80), true);
   }

   /** Five price lines across {@code box}, from {@code low} up by {@code span}, labelled at the right (in percent from {@code base} when it is set). */
   private void paintScale(Graphics2D g, Rectangle box, double low, double span, double base) {
      for (int k = 0; k <= 4; k++) {
         int y = box.y + box.height - (int) Math.round(box.height * k / 4.0);
         g.setColor(new Color(255, 255, 255, 22));
         g.drawLine(box.x, y, box.x + box.width, y);
         double price = low + span * k / 4;
         text(g, base > 0 ? Money.percent(base, price) : Money.dollars(price), SMALL, MUTED, box.x + box.width + 6, y + 4);
      }
   }

   /** The stock's finished days kept on the desk and today so far, oldest first, as {day, open, high, low, close}. */
   private List<double[]> bars(String symbol) {
      List<double[]> bars = new ArrayList<>(desk.days.getOrDefault(symbol, new ArrayList<>()));
      bars.add(desk.market.bar(desk.market.stock(symbol)));
      return bars;
   }

   /** "+3.20% since day 4", or "+0.40% today" while today is the only day. */
   private static String daysChange(List<double[]> bars) {
      double[] last = bars.get(bars.size() - 1);
      return Money.percent(bars.get(0)[1], last[4]) + (bars.size() == 1 ? " today" : " since day " + (int) bars.get(0)[0]);
   }

   /**
    * The Days tab: the picked stock's days on the desk as candles (a body from the open to the close, a wick from the
    * low to the high), today's outlined and still moving, your average cost as a line while you hold some, and the
    * prices of the day under the pointer.
    */
   private void paintDays(Graphics2D g, Rectangle card) {
      g.setColor(new Color(255, 255, 255, 14));
      g.fillRoundRect(card.x, card.y, card.width, card.height, 12, 12);
      String symbol = symbol();
      if (symbol == null) {
         text(g, "No stock picked.", PLAIN, MUTED, card.x + 14, card.y + 24);
         return;
      }
      List<double[]> bars = bars(symbol);
      double first = bars.get(0)[1];
      double price = bars.get(bars.size() - 1)[4];
      int x = card.x + 14;
      text(g, symbol, BIG, accent, x, card.y + 25);
      x += width(g, symbol, BIG) + 10;
      text(g, Money.dollars(price), BIG, TEXT, x, card.y + 25);
      x += width(g, Money.dollars(price), BIG) + 10;
      text(g, fitOr(g, daysChange(bars), daysChange(bars).split(" ")[0], PLAIN, tabsX() - 8 - x), PLAIN, price >= first ? UP : DOWN, x, card.y + 24);

      double paid = paid(symbol);
      double low = paid > 0 ? Math.min(first, paid) : first;
      double high = paid > 0 ? Math.max(first, paid) : first;
      for (double[] bar : bars) {
         low = Math.min(low, bar[3]);
         high = Math.max(high, bar[2]);
      }
      // At least a 2% range, so a quiet day is not drawn as a wild one.
      double room = Math.max(high - low, first * 0.02);
      double lowF = (high + low) / 2 - room * 0.6;
      double span = room * 1.2;
      Rectangle box = new Rectangle(card.x + 14, card.y + 38, card.width - 84, card.height - 62);
      paintScale(g, box, lowF, span, 0);
      java.util.function.DoubleToIntFunction yOf = p -> box.y + box.height - (int) Math.round((p - lowF) / span * box.height);
      int slot = box.width / Math.max(bars.size(), 10);
      int hover = box.contains(mouseX, mouseY) ? (mouseX - box.x) / slot : -1;
      // Label every day when the labels fit, or every other one (today always).
      int every = (24 + slot - 1) / slot;
      for (int i = 0; i < bars.size(); i++) {
         double[] bar = bars.get(i);
         boolean today = i == bars.size() - 1;
         int cx = box.x + i * slot + slot / 2;
         if (i == hover) {
            g.setColor(new Color(255, 255, 255, 26));
            g.fillRect(box.x + i * slot, box.y, slot, box.height);
         }
         Color color = bar[4] >= bar[1] ? UP : DOWN;
         g.setColor(today ? color : withAlpha(color, 190));
         g.setStroke(new BasicStroke(1.5f));
         g.drawLine(cx, yOf.applyAsInt(bar[2]), cx, yOf.applyAsInt(bar[3]));
         g.setStroke(new BasicStroke(1f));
         int w = Math.max(3, slot - 6);
         int top = yOf.applyAsInt(Math.max(bar[1], bar[4]));
         int tall = Math.max(2, yOf.applyAsInt(Math.min(bar[1], bar[4])) - top);
         g.fillRect(cx - w / 2, top, w, tall);
         if (today) {
            g.setColor(accent);
            g.drawRect(cx - w / 2 - 2, top - 2, w + 3, tall + 3);
         }
         if ((bars.size() - 1 - i) % every == 0) {
            String label = "D" + (int) bar[0];
            text(g, label, SMALL, today ? accent : MUTED, cx - width(g, label, SMALL) / 2, box.y + box.height + 14);
         }
      }
      marks.clear();
      if (paid > 0) {
         orderLine(g, box, yOf.applyAsInt(paid), accent, paidTag(desk.portfolio.shares(symbol)) + Money.dollars(paid) + " a share", 230, false);
      }
      if (hover >= 0 && hover < bars.size()) {
         double[] bar = bars.get(hover);
         boolean now = hover == bars.size() - 1 && !desk.market.closed();
         String head = (now ? "Today so far" : "Day " + (int) bar[0]) + ": " + Money.percent(bar[1], bar[4]);
         String body = "Open " + Money.dollars(bar[1]) + ", high " + Money.dollars(bar[2]) + ", low " + Money.dollars(bar[3])
            + (now ? ", now " : ", close ") + Money.dollars(bar[4]);
         int w = Math.max(width(g, head, BOLD), width(g, body, SMALL)) + 12;
         // On the side away from the pointer, so the candle stays in sight.
         int left = mouseX < box.x + box.width / 2 ? box.x + box.width - w : box.x;
         g.setColor(new Color(10, 16, 40, 235));
         g.fillRoundRect(left, box.y + 2, w, 34, 8, 8);
         g.setColor(withAlpha(accent, 200));
         g.drawRoundRect(left, box.y + 2, w, 34, 8, 8);
         text(g, head, BOLD, bar[4] >= bar[1] ? UP : DOWN, left + 6, box.y + 16);
         text(g, body, SMALL, TEXT, left + 6, box.y + 31);
      } else if (bars.size() == 1) {
         text(g, "Each closing bell adds a day here.", SMALL, withAlpha(MUTED, 170), box.x + slot + 8, box.y + 12);
      } else {
         text(g, "Point at a day for its prices", SMALL, withAlpha(MUTED, 170), box.x + box.width - 160, box.y + 12);
      }
   }

   private static Color colorOf(Desk.Standing standing) {

      return standing.rival == null ? TEXT : RIVALS[standing.rival.kind];
   }

   private static String styleOf(Desk.Standing standing) {
      return standing.rival == null ? "your trades" : Rival.STYLES[standing.rival.kind];
   }

   private static String planOf(Desk.Standing standing) {
      return standing.rival == null ? "Your own trades." : standing.rival.plan;
   }

   /** The race tab while the market is open: everyone's net worth today as a line, the order, the latest rival trade. */
   private void paintRace(Graphics2D g) {
      g.setColor(new Color(255, 255, 255, 14));
      g.fillRoundRect(card.x, card.y, card.width, card.height, 12, 12);
      text(g, "Race today", BIG, accent, card.x + 14, card.y + 25);
      Market market = desk.market;
      int now = market.minute;
      List<Desk.Standing> standings = desk.standings(true);

      // Each trader's change since the open, minute by minute, on one scale (at least +/-0.5%).
      Rectangle box = new Rectangle(card.x + 14, card.y + 44, card.width - 206, card.height - 82);
      List<double[]> series = new ArrayList<>();
      double reach = 0.005;
      for (Desk.Standing standing : standings) {
         double[] worth = standing.portfolio.worthToday(market);
         double opening = standing.portfolio.openingWorth();
         for (int m = 0; m < worth.length; m++) {
            worth[m] = worth[m] / opening - 1;
            reach = Math.max(reach, Math.abs(worth[m]));
         }
         series.add(worth);
      }
      // Your last try of this day, a dashed ghost up to now (it holds what it held at its close, so undoing its later trades gives each minute).
      double[] ghost = desk.ghost == null ? null : desk.ghost.worthToday(market);
      if (ghost != null) {
         for (int m = 0; m < ghost.length; m++) {
            ghost[m] = ghost[m] / desk.portfolio.openingWorth() - 1;
            reach = Math.max(reach, Math.abs(ghost[m]));
         }
      }
      double top = reach * 1.15;
      java.util.function.DoubleToIntFunction yOf = change -> box.y + box.height / 2 - (int) Math.round(change / top * box.height / 2);
      int end = chartEnd(now);
      java.util.function.IntUnaryOperator xOf = m -> box.x + (int) Math.round((double) m * box.width / end);
      g.setColor(new Color(0, 0, 0, 50));
      g.fillRect(box.x, box.y, box.width, box.height);
      int zero = yOf.applyAsInt(0);
      g.setColor(new Color(255, 255, 255, 90));
      for (int x = box.x; x < box.x + box.width; x += 6) {
         g.drawLine(x, zero, Math.min(x + 2, box.x + box.width), zero);
      }
      String high = "+" + percentText(top);
      text(g, high, SMALL, MUTED, box.x + box.width + 4, box.y + 10);
      text(g, "0%", SMALL, MUTED, box.x + box.width + 4, zero + 4);
      text(g, "-" + percentText(top), SMALL, MUTED, box.x + box.width + 4, box.y + box.height);
      text(g, "9:30", SMALL, MUTED, box.x, box.y + box.height + 13);
      String endLabel = Market.clock(end).replace(" AM", "").replace(" PM", "");
      text(g, endLabel, SMALL, MUTED, box.x + box.width - width(g, endLabel, SMALL), box.y + box.height + 13);
      if (ghost != null) {
         g.setColor(GHOST);
         g.setStroke(new BasicStroke(1.6f));
         for (int m = 1; m < ghost.length; m++) {
            // Dashed by hand, 5 px on and 5 off (the browser's BasicStroke has no dashes).
            if ((xOf.applyAsInt(m - 1) - box.x) / 5 % 2 == 0) {
               g.drawLine(xOf.applyAsInt(m - 1), yOf.applyAsInt(ghost[m - 1]), xOf.applyAsInt(m), yOf.applyAsInt(ghost[m]));
            }
         }
         g.setStroke(new BasicStroke(1f));
         String tag = "Try " + desk.tries.size();
         text(g, tag, SMALL, GHOST, Math.max(box.x, xOf.applyAsInt(now) - width(g, tag, SMALL) - 6), yOf.applyAsInt(ghost[now]) - 6);
      }
      // Rivals first, you on top, thicker.
      for (int pass = 0; pass < 2; pass++) {
         for (int i = 0; i < standings.size(); i++) {
            Desk.Standing standing = standings.get(i);
            if ((standing.rival == null) != (pass == 1)) {
               continue;
            }
            double[] line = series.get(i);
            g.setColor(colorOf(standing));
            g.setStroke(new BasicStroke(standing.rival == null ? 2.4f : 1.5f));
            for (int m = 1; m < line.length; m++) {
               g.drawLine(xOf.applyAsInt(m - 1), yOf.applyAsInt(line[m - 1]), xOf.applyAsInt(m), yOf.applyAsInt(line[m]));
            }
            g.setStroke(new BasicStroke(1f));
            g.fillOval(xOf.applyAsInt(now) - 3, yOf.applyAsInt(line[now]) - 3, 7, 7);
         }
      }

      // The order today, with each trader's style; pointing at one shows their rule below.
      Desk.Standing pointed = null;
      int lx = box.x + box.width + 44;
      // On a short card the rows close up and leave out each trader's style.
      int pitch = Math.min(31, (card.height - 54) / standings.size());
      int mid = pitch >= 30 ? 14 : pitch / 2 + 4;
      for (int i = 0; i < standings.size(); i++) {
         Desk.Standing standing = standings.get(i);
         Rectangle row = new Rectangle(lx - 4, card.y + 36 + i * pitch, card.x + card.width - lx - 2, pitch - 2);
         boolean hover = row.contains(mouseX, mouseY);
         if (hover) {
            pointed = standing;
         }
         if (standing.rival == null || hover) {
            g.setColor(new Color(255, 255, 255, hover ? 34 : 20));
            g.fillRoundRect(row.x, row.y, row.width, row.height, 8, 8);
         }
         text(g, Integer.toString(i + 1), BOLD, MUTED, lx, row.y + mid + 1);
         text(g, standing.name, BOLD, colorOf(standing), lx + 14, row.y + mid);
         if (pitch >= 30) {
            text(g, styleOf(standing), SMALL, MUTED, lx + 14, row.y + 26);
         }
         String change = Money.percent(1, 1 + standing.today);
         text(g, change, BOLD, standing.today >= 0 ? UP : DOWN, row.x + row.width - 4 - width(g, change, BOLD), row.y + mid);
      }

      String line;
      Color color;
      if (pointed != null) {
         line = pointed.name + ": " + planOf(pointed);
         color = colorOf(pointed);
      } else {
         Rival who = null;
         Portfolio.Trade last = null;
         for (Rival rival : desk.rivals) {
            for (Portfolio.Trade trade : rival.portfolio.trades) {
               if (last == null || trade.minute >= last.minute) {
                  last = trade;
                  who = rival;
               }
            }
         }
         if (last == null) {
            line = "No rival has traded yet today. Point at a name to read their rule.";
            color = MUTED;
         } else {
            int count = Math.abs(last.shares);
            line = Market.clock(last.minute) + "  " + who.name + (last.shares > 0 ? " bought " : " sold ") + count + " "
               + last.symbol + " at " + Money.dollars(last.price) + ".";
            color = RIVALS[who.kind];
         }
      }
      text(g, fit(g, line, SMALL, card.width - 28), SMALL, color, card.x + 14, card.y + card.height - 8);
   }

   /** "0.5%" or "1.2%": a scale label. */
   private static String percentText(double fraction) {
      long tenths = Math.round(fraction * 1000);
      return tenths / 10 + "." + tenths % 10 + "%";
   }

   /** The race tab after the closing bell: the five traders by net worth, with today's change and their rules. */
   private void paintStandings(Graphics2D g) {
      Rectangle card = closeCard;
      g.setColor(new Color(0, 0, 0, 60));
      g.fillRoundRect(card.x, card.y, card.width, card.height, 12, 12);
      g.setColor(withAlpha(accent, 120));
      g.drawRoundRect(card.x, card.y, card.width, card.height, 12, 12);
      text(g, "Standings, day " + desk.market.day, BIG, accent, card.x + 18, card.y + (low ? 26 : 30));
      int todayRight = card.x + card.width - 98;
      int worthRight = card.x + card.width - 12;
      int headY = card.y + (low ? 42 : 52);
      text(g, "Today", SMALL, MUTED, todayRight - width(g, "Today", SMALL), headY);
      text(g, "Net worth", SMALL, MUTED, worthRight - width(g, "Net worth", SMALL), headY);
      List<Desk.Standing> standings = desk.standings(false);
      // Low, a row is one line (place, name, rule, today, net worth), close enough for all five above the buttons.
      int pitch = low ? (card.height - closeFoot - 48) / standings.size() : 40;
      for (int i = 0; i < standings.size(); i++) {
         Desk.Standing standing = standings.get(i);
         int y = headY + 6 + i * pitch;
         if (standing.rival == null) {
            g.setColor(withAlpha(accent, 40));
            g.fillRoundRect(card.x + 8, y, card.width - 16, pitch - 3, 10, 10);
         }
         if (low) {
            int base = y + pitch / 2 + 3;
            text(g, Integer.toString(i + 1), BOLD, MUTED, card.x + 18, base);
            text(g, standing.name, BOLD, colorOf(standing), card.x + 36, base);
            text(g, fit(g, planOf(standing), SMALL, todayRight - 60 - card.x - 76), SMALL, MUTED, card.x + 76, base);
            String today = Money.percent(1, 1 + standing.today);
            text(g, today, BOLD, standing.today >= 0 ? UP : DOWN, todayRight - width(g, today, BOLD), base);
            String worth = Money.dollars(standing.worth);
            text(g, worth, BOLD, TEXT, worthRight - width(g, worth, BOLD), base);
            continue;
         }
         text(g, Integer.toString(i + 1), BIG, MUTED, card.x + 18, y + 25);
         text(g, standing.name, BOLD, colorOf(standing), card.x + 42, y + 16);
         text(g, fit(g, planOf(standing), SMALL, todayRight - 60 - card.x - 42), SMALL, MUTED, card.x + 42, y + 31);
         String today = Money.percent(1, 1 + standing.today);
         text(g, today, BOLD, standing.today >= 0 ? UP : DOWN, todayRight - width(g, today, BOLD), y + 22);
         String worth = Money.dollars(standing.worth);
         text(g, worth, BOLD, TEXT, worthRight - width(g, worth, BOLD), y + 16);
         String all = Money.percent(Portfolio.START, standing.worth) + " in all";
         text(g, all, SMALL, standing.worth >= Portfolio.START ? UP : DOWN, worthRight - width(g, all, SMALL), y + 31);
      }
   }

   /** Minutes from midnight to the open, 9:30 AM. */
   private static final int OPEN_CLOCK = 9 * 60 + 30;

   /**
    * The last minute the day's charts reach at minute {@code now}: the day so far and a fifth more (at least the first
    * hour), up to the close. So the line fills the chart from the opening bell instead of a sliver at its left edge.
    */
   static int chartEnd(int now) {
      return Math.min(Market.CLOSE, Math.max(60, now + now / 5 + 12));
   }

   /** A time line's label: "10 AM" on the hour, else "10:30". */
   static String timeLabel(int minute) {
      String clock = Market.clock(minute);
      return clock.contains(":00") ? clock.replace(":00", "") : clock.substring(0, clock.length() - 3);
   }

   private static String ordinal(int n) {
      return n + (n == 1 ? "st" : n == 2 ? "nd" : n == 3 ? "rd" : "th");
   }

   private void paintPosition(Graphics2D g) {
      String symbol = symbol();
      if (symbol == null) {
         return;
      }
      double price = desk.market.price(symbol);
      int held = desk.portfolio.shares(symbol);
      String first;
      String second;
      Color color = MUTED;
      if (held > 0) {
         Portfolio.Holding holding = desk.portfolio.holdings.get(symbol);
         double worth = held * price;
         first = "You hold " + held + " " + symbol + ", bought at " + Money.dollars(holding.cost / held) + " a share on average.";
         second = "Worth " + Money.dollars(worth) + " now: " + Money.change(worth - holding.cost) + " (" + Money.percent(holding.cost, worth) + ").";
         color = worth >= holding.cost ? UP : DOWN;
      } else if (held < 0) {
         Portfolio.Holding holding = desk.portfolio.holdings.get(symbol);
         double owe = -held * price;
         double got = -holding.cost;
         first = "You are short " + -held + " " + symbol + ", sold at " + Money.dollars(got / -held) + " a share on average.";
         second = "Owe " + Money.dollars(owe) + " to buy back: " + Money.change(got - owe) + " (" + Money.percent(got, 2 * got - owe) + ").";
         color = owe <= got ? UP : DOWN;
      } else {
         first = "You hold no " + symbol + ".";
         int can = desk.portfolio.affordable(price);
         second = "Your cash buys up to " + can + (can == 1 ? " share" : " shares") + " at " + Money.dollars(price) + ", or Short to gain if it falls.";
      }
      if (message != null && System.currentTimeMillis() < messageUntil) {
         second = message;
         color = messageColor;
      } else {
         for (Button button : buttons) {
            if (button.count != 0 && button.bounds.contains(mouseX, mouseY)) {
               boolean can = wouldTrade(button.count) > 0;
               second = tradePreview(button.count);
               color = !can ? WARN : button.count > 0 ? UP : DOWN;
            }
         }
      }
      Font font = narrow || low ? SMALL : PLAIN;
      text(g, fit(g, first, font, card.width), font, TEXT, card.x + 2, positionY);
      text(g, fit(g, second, font, card.width), font, color, card.x + 2, positionY + (narrow || low ? 16 : 20));
   }

   private void paintClose(Graphics2D g) {
      Rectangle card = closeCard;
      g.setColor(new Color(0, 0, 0, 60));
      g.fillRoundRect(card.x, card.y, card.width, card.height, 12, 12);
      g.setColor(withAlpha(accent, 120));
      g.drawRoundRect(card.x, card.y, card.width, card.height, 12, 12);
      Market market = desk.market;
      double worth = desk.portfolio.worth(market);
      double opening = desk.portfolio.openingWorth();
      int x = card.x + 18;
      // Narrow, "Since day 1" takes a line of its own under "Today", and everything under it moves down one line.
      int drop = narrow ? 18 : 0;
      // Low, the card is short and wide: the figures in its left half, closer together, the bars (under the tabs) and hindsight in its right.
      int[] ys = low ? new int[] {28, 50, 68, 85, 102, 118} : new int[] {30, 56, 78, 78 + drop, 100 + drop, 120 + drop};
      int col = low ? card.width / 2 - 24 : card.width - 36;
      int x2 = card.x + card.width / 2 + 6;
      text(g, fitOr(g, "Closing bell, day " + market.day, "Day " + market.day + " close", BIG, tabsX() - 8 - x), BIG, accent, x, card.y + ys[0]);
      text(g, fit(g, "Net worth " + Money.dollars(worth), TITLE, col), TITLE, TEXT, x, card.y + ys[1]);
      text(g, fit(g, "Today " + Money.change(worth - opening) + " (" + Money.percent(opening, worth) + ")", PLAIN, col), PLAIN, worth >= opening ? UP : DOWN, x, card.y + ys[2]);
      text(g, fit(g, "Since day 1 " + Money.change(worth - Portfolio.START) + " (" + Money.percent(Portfolio.START, worth) + ")", PLAIN, col), PLAIN,
         worth >= Portfolio.START ? UP : DOWN, x + (narrow || low ? 0 : 210), card.y + ys[3]);
      Market.Stock best = null;
      Market.Stock worst = null;
      for (Market.Stock stock : market.stocks()) {
         if (!desk.symbols().contains(stock.symbol)) {
            continue;
         }
         double move = stock.close() / stock.open();
         if (best == null || move > best.close() / best.open()) {
            best = stock;
         }
         if (worst == null || move < worst.close() / worst.open()) {
            worst = stock;
         }
      }
      if (!desk.tries.isEmpty()) {
         // A replayed day: this try against the best of the earlier ones, in place of the best and worst stock.
         double before = java.util.Collections.max(desk.tries);
         String was = Money.change(before - opening);
         String tries = "Try " + (desk.tries.size() + 1) + ": " + Money.change(worth - opening) + (worth > before + 0.005 ? ", best yet (was " + was + ")"
            : worth < before - 0.005 ? "; your best try made " + was : ", as good as your best");
         text(g, fit(g, tries, SMALL, col), SMALL, worth > before + 0.005 ? UP : WARN, x, card.y + ys[5]);
      } else if (best != null) {
         String movers = "Best " + best.symbol + " " + Money.percent(best.open(), best.close())
            + "    Worst " + worst.symbol + " " + Money.percent(worst.open(), worst.close());
         text(g, fit(g, movers, SMALL, col), SMALL, MUTED, x, card.y + ys[5]);
      }
      // In hindsight, the day's best single trade among the stocks on the desk.
      String bestSymbol = null;
      double bestGain = 1;
      for (Market.Stock stock : market.stocks()) {
         int[] trade = desk.symbols().contains(stock.symbol) ? Market.bestTrade(stock.path, Market.CLOSE) : null;
         if (trade != null && stock.path[trade[1]] / stock.path[trade[0]] > bestGain) {
            bestGain = stock.path[trade[1]] / stock.path[trade[0]];
            bestSymbol = stock.symbol;
         }
      }
      if (bestSymbol != null) {
         String[] parts = hindsight(bestSymbol, Market.CLOSE);
         String[] lines = {"In hindsight, " + parts[0] + ",", parts[1] + "."};
         if (narrow || low) {
            // Four short lines: "In hindsight, NFLX's best trade today:", "buy at ...,", "sell at ..., +3.76%,", "about ...".
            int colon = parts[0].indexOf(": ");
            int about = parts[1].indexOf(", about");
            lines = new String[] {"In hindsight, " + parts[0].substring(0, colon + 1), parts[0].substring(colon + 2) + ",",
               parts[1].substring(0, about + 1), parts[1].substring(about + 2) + "."};
         }
         for (int i = 0; i < lines.length; i++) {
            text(g, fit(g, lines[i], SMALL, col), SMALL, WARN, low ? x2 : x, card.y + (low ? 112 : 138 + drop) + i * 14);
         }
      }
      // How the race against the rivals went today.
      List<Desk.Standing> race = desk.standings(true);
      int place = desk.rank(true);
      Desk.Standing winner = race.get(0);
      String finish = place == 1 ? "You won today's race, " + (race.size() - 1) + " rivals behind you. R: standings"
         : "You came " + ordinal(place) + " of " + race.size() + " today; " + winner.name + " won with "
            + Money.percent(1, 1 + winner.today) + ". R: standings";
      Font font = narrow || low ? SMALL : PLAIN;
      text(g, fit(g, finish, font, col), font, place == 1 ? UP : WARN, x, card.y + ys[4]);

      // Net worth at every close so far (the last 14), today's bar last, against the starting cash.
      List<Double> closes = new ArrayList<>(desk.portfolio.closes);
      closes.add(worth);
      int from = Math.max(0, closes.size() - 14);
      Rectangle box = narrow ? new Rectangle(x, card.y + 210, card.width - 36, card.height - 290)
         : low ? new Rectangle(x2, card.y + 36, col, 44) : new Rectangle(x, card.y + 164, card.width - 36, 92);
      double low = Portfolio.START;
      double high = Portfolio.START;
      for (int i = from; i < closes.size(); i++) {
         low = Math.min(low, closes.get(i));
         high = Math.max(high, closes.get(i));
      }
      double room = Math.max(high - low, Portfolio.START * 0.02);
      low = Math.min(low, Portfolio.START) - room * 0.1;
      high = Math.max(high, Portfolio.START) + room * 0.1;
      int baseY = box.y + box.height - (int) Math.round((Portfolio.START - low) / (high - low) * box.height);
      int count = closes.size() - from;
      int slot = box.width / 14;
      for (int i = 0; i < count; i++) {
         double value = closes.get(from + i);
         int y = box.y + box.height - (int) Math.round((value - low) / (high - low) * box.height);
         int bx = box.x + i * slot + 3;
         g.setColor(value >= Portfolio.START ? UP : DOWN);
         if (i < count - 1) {
            g.setColor(withAlpha(g.getColor(), 150));
         }
         g.fillRect(bx, Math.min(y, baseY), slot - 6, Math.max(2, Math.abs(baseY - y)));
         String label = "D" + (from + i + 1);
         // Every other day (today always) where the labels would run together.
         if (slot >= 20 || (count - 1 - i) % 2 == 0) {
            text(g, label, SMALL, MUTED, bx + (slot - 6 - width(g, label, SMALL)) / 2, box.y + box.height + 14);
         }
      }
      g.setColor(new Color(255, 255, 255, 120));
      g.drawLine(box.x, baseY, box.x + box.width, baseY);
      text(g, Money.dollars(Portfolio.START), SMALL, MUTED, box.x + box.width - width(g, "$10,000.00", SMALL), baseY - 4);
      if (startOverArmed) {
         text(g, "Start over wipes every day so far. Click it again to be sure.", SMALL, WARN, x, card.y + card.height - (this.low ? 42 : 6));
      }
   }

   private void paintButtons(Graphics2D g) {
      for (Button button : buttons) {
         if (!button.shown.getAsBoolean()) {
            continue;
         }
         Rectangle r = button.bounds;
         boolean hover = r.contains(mouseX, mouseY);
         boolean on = button.fill == null && button.lit.getAsBoolean();
         // A trade button that would trade nothing now is faded (a press still says why).
         boolean faded = button.count != 0 && wouldTrade(button.count) == 0;
         Color fill = button.fill != null ? button.fill : on ? withAlpha(accent, 150) : new Color(255, 255, 255, 30);
         if (faded) {
            fill = withAlpha(fill, 70);
         }
         g.setColor(hover ? fill.brighter() : fill);
         g.fillRoundRect(r.x, r.y, r.width, r.height, 10, 10);
         g.setColor(new Color(255, 255, 255, hover ? 160 : 70));
         g.drawRoundRect(r.x, r.y, r.width, r.height, 10, 10);
         String label = button.label.equals("Start over") && startOverArmed ? "Sure? Click again"
            : button.count != 0 ? tradeLabel(button.count, symbol()) : button.label;
         Font font = r.height >= 30 && width(g, label, BOLD) <= r.width - 6 ? BOLD : SMALL;
         Color ink = on ? new Color(10, 16, 40) : faded ? MUTED : TEXT;
         if (button.count != 0) {
            String note = fit(g, buttonNote(button.count), SMALL, r.width - 6);
            text(g, label, font, ink, r.x + (r.width - width(g, label, font)) / 2, r.y + r.height / 2 - 2);
            text(g, note, SMALL, faded ? MUTED : withAlpha(TEXT, 210), r.x + (r.width - width(g, note, SMALL)) / 2, r.y + r.height / 2 + 12);
         } else {
            text(g, label, font, ink, r.x + (r.width - width(g, label, font)) / 2, r.y + r.height / 2 + 5);
         }
      }
   }

   private static final String LOW_NOTE = "Simulated prices, not real quotes.";

   private void paintNews(Graphics2D g) {
      Market market = desk.market;
      List<Market.Headline> news = market.news(desk.symbols());
      if (news.isEmpty()) {
         String due = "";
         for (String symbol : desk.symbols()) {
            Market.Stock stock = market.stock(symbol);
            if (stock != null && stock.report > market.minute) {
               due += (due.isEmpty() ? " Reporting today: " : ", ") + symbol + " at " + Market.clock(stock.report);
            }
         }
         text(g, fit(g, due.isEmpty() ? "No news yet today." : "No news yet." + due + ".", PLAIN, width - 24
            - (low ? width(g, LOW_NOTE, SMALL) + 16 : 0)), PLAIN, MUTED, 14, newsY);
      } else {
         Market.Headline last = news.get(news.size() - 1);
         int x = 14;
         g.setColor(last.up ? UP : DOWN);
         int[] tx = {x, x + 10, x + 5};
         int[] ty = last.up ? new int[] {newsY - 2, newsY - 2, newsY - 11} : new int[] {newsY - 11, newsY - 11, newsY - 2};
         g.fillPolygon(tx, ty, 3);
         x += 16;
         String time = Market.clock(last.minute);
         text(g, time, BOLD, accent, x, newsY);
         x += width(g, time, BOLD) + 8;
         text(g, fit(g, last.text, PLAIN, width - 10 - x - (low ? width(g, LOW_NOTE, SMALL) + 16 : 0)), PLAIN, TEXT, x, newsY);
      }

      // The ticker tape: every stock's price and change, sliding left.
      g.setColor(new Color(0, 0, 0, 110));
      g.fillRect(0, newsY + 8, width, 20);
      StringBuilder tape = new StringBuilder();
      List<String> symbols = desk.symbols();
      List<int[]> spans = new ArrayList<>();
      g.setFont(TAPE);
      for (String symbol : symbols) {
         Market.Stock stock = market.stock(symbol);
         if (stock == null) {
            continue;
         }
         String part = symbol + " " + Money.dollars(stock.path[market.minute]).substring(1) + " " + Money.percent(stock.open(), stock.path[market.minute]) + "     ";
         spans.add(new int[] {tape.length(), part.length(), stock.path[market.minute] >= stock.open() ? 1 : 0});
         tape.append(part);
      }
      if (tape.length() > 0) {
         String text = tape.toString();
         int full = width(g, text, TAPE);
         int start = -(ticks % Math.max(1, full));
         for (int copy = start; copy < width; copy += full) {
            for (int[] span : spans) {
               String part = text.substring(span[0], span[0] + span[1]);
               int px = copy + width(g, text.substring(0, span[0]), TAPE);
               if (px > width || px + width(g, part, TAPE) < 0) {
                  continue;
               }
               text(g, part, TAPE, span[2] == 1 ? UP : DOWN, px, newsY + 23);
            }
         }
      }
      if (low) {
         // No line to spare under the tape: the note goes at the right end of the headline's.
         text(g, LOW_NOTE, SMALL, MUTED, width - 14 - width(g, LOW_NOTE, SMALL), newsY);
         return;
      }
      text(g, narrow ? "Practice market with simulated prices, not real quotes."
         : "Practice market with simulated prices. Day 1 opens at the last real quotes saved in stockCheck.csv (May 13, 2016).",
         SMALL, MUTED, 14, newsY + 39);
   }

   // ---- helpers ----

   private static Color withAlpha(Color color, int alpha) {
      return new Color(color.getRed(), color.getGreen(), color.getBlue(), alpha);
   }

   private static void text(Graphics2D g, String text, Font font, Color color, int x, int y) {
      g.setFont(font);
      g.setColor(color);
      g.drawString(text, x, y);
   }

   private static int width(Graphics2D g, String text, Font font) {
      return g.getFontMetrics(font).stringWidth(text);
   }

   /** The bounds of the buttons showing now (for LayoutCheck). */
   List<Rectangle> shownButtons() {
      List<Rectangle> shown = new ArrayList<>();
      for (Button button : buttons) {
         if (button.shown.getAsBoolean()) {
            shown.add(button.bounds);
         }
      }
      return shown;
   }

   /** Where the chart card's tabs start: the title row's text keeps left of them. */
   private int tabsX() {
      return card.x + card.width - 138;
   }

   /** The text when it fits {@code room} pixels, else the shorter one (cut short if even that does not fit). */
   private static String fitOr(Graphics2D g, String text, String shorter, Font font, int room) {
      return fit(g, width(g, text, font) <= room ? text : shorter, font, room);
   }

   /** The text, cut short with "..." to fit {@code room} pixels. */
   private static String fit(Graphics2D g, String text, Font font, int room) {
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
