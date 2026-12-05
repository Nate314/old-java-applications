package stockchecker;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;

/**
 * Self-check for the desk's layouts (wide, narrow for a phone held upright, low for a phone on its side, the last two
 * at several screen sizes): every button showing lies inside the desk and no two overlap, with the market open and at
 * the close, and the desk paints in each, with Compare's lines kept on the chart; and a slide along the chart reads it where a tap puts an order line. Run
 * with java -ea. With a folder as its argument it also saves a picture of each desk there.
 */
public class LayoutCheck {
   public static void main(String[] args) {
      try {
         run(args);
      } catch (Throwable e) {
         // The desks' timers would keep a failed check running for good.
         e.printStackTrace();
         System.exit(1);
      }
   }

   private static void run(String[] args) throws Exception {
      out = args.length > 0 ? new File(args[0]) : null;
      // A skip rings the bells as the day runs on: no synthesizer here.
      Bell.silent = true;
      check(DeskPanel.sizeFor(1280, 800, 36).equals(new java.awt.Dimension(720, 440)), "a desktop screen keeps the 720 x 440 desk");
      check(DeskPanel.sizeFor(390, 776, 36).equals(new java.awt.Dimension(390, 740)), "an upright phone's desk is its screen under the ticker bar");
      check(DeskPanel.sizeFor(360, 640, 36).equals(new java.awt.Dimension(360, 680)), "a short upright screen keeps the 680 px desk");
      check(DeskPanel.sizeFor(800, 366, 36).equals(new java.awt.Dimension(800, 330)), "a phone on its side: its screen under the ticker bar");
      check(DeskPanel.sizeFor(640, 300, 36).equals(new java.awt.Dimension(720, 300)), "a small screen on its side keeps a 720 x 300 desk");
      for (int[] size : new int[][] {{720, 440}, {360, 680}, {390, 740}, {430, 860}, {800, 330}, {720, 300}, {932, 394}}) {
         boolean narrow = size[0] < DeskPanel.NARROW;
         File file = File.createTempFile("stockchecker-layout", ".txt");
         file.deleteOnExit();
         Desk desk = Desk.load(file, Arrays.asList("CRM", "LMT", "TSN", "NFLX", "SWK"), new HashMap<>());
         desk.setSpeed(Desk.PAUSED);
         DeskPanel panel = new DeskPanel(desk, size[0], size[1]);
         String name = (narrow ? "narrow " : size[1] < 440 ? "low " : "wide ") + size[0] + "x" + size[1];
         int width = panel.getPreferredSize().width;
         int height = panel.getPreferredSize().height;
         check(width == size[0] && height == size[1], name + " desk size");
         desk.buy("CRM", 10);
         // Day 1's CRM reports at noon: before then its chart and row say when, and the chart draws the minute.
         desk.market.minute = 125;
         check(desk.market.stock("CRM").report == 150, name + ": CRM reports at noon on day 1");
         paintAndCheck(panel, name + ", report due", width, height, 17);
         desk.market.minute = 200;
         paintAndCheck(panel, name + ", open", width, height, 17);
         // Compare: every stock from the same open, all of them kept on the chart's scale.
         panel.toggleCompare();
         paintAndCheck(panel, name + ", compare", width, height, 17);
         Market.Stock crm = desk.market.stock("CRM");
         double[] range = panel.range(crm, true);
         for (String symbol : desk.symbols()) {
            for (int m = 0; m <= desk.market.minute; m++) {
               double price = DeskPanel.onScaleOf(crm, desk.market.stock(symbol), m);
               check(price >= range[0] && price <= range[0] + range[1], name + ": compared " + symbol + " stays on the chart at minute " + m);
            }
         }
         check(Math.abs(DeskPanel.onScaleOf(crm, crm, 200) - crm.path[200]) < 1e-9, name + ": the picked stock is on its own scale");
         panel.toggleCompare();
         // A trade flies to its row and lands, and the shown cash rolls to the real figure instead of jumping.
         panel.animate();
         double before = desk.portfolio.cash;
         panel.trade(10);
         check(panel.flying() == 1, name + ": the trade flies");
         panel.animate();
         check(panel.shownCash() < before && panel.shownCash() > desk.portfolio.cash, name + ": the cash rolls, " + panel.shownCash());
         paintAndCheck(panel, name + ", trade flying", width, height, 17);
         for (int i = 0; i < 60; i++) {
            panel.animate();
         }
         check(panel.flying() == 0 && panel.shownCash() == desk.portfolio.cash, name + ": the trade landed and the cash settled");
         // A finger sliding along the chart reads it; only a press lifted where it landed puts an order line.
         int x = narrow ? 60 : 320;
         int y = narrow ? 122 : 100;
         panel.press(x, y);
         panel.release(x + 40, y + 2);
         check(desk.orders.isEmpty(), name + ": a slide along the chart puts no order line");
         panel.press(x, y);
         panel.release(x + 2, y - 1);
         check(desk.orders.size() == 1, name + ": a tap on the chart puts an order line");
         paintAndCheck(panel, name + ", order line", width, height, 17);
         // A press on the line that slides carries it (up, to the top of the chart, away from the price), drawn where the finger is, and it is put down where it is let go.
         Desk.Order line = desk.orders.get(0);
         int lineY = panel.yOfPlot(line.price);
         panel.press(x, lineY + 1);
         panel.drag(x, lineY - 30);
         paintAndCheck(panel, name + ", line dragged", width, height, 17);
         check(desk.orders.size() == 1 && desk.orders.get(0) == line, name + ": a line being dragged stays put until it is let go");
         panel.release(x, lineY - 30);
         check(desk.orders.size() == 1 && desk.orders.get(0).price > line.price, name + ": a dragged line moves up, " + line.price + " to " + desk.orders.get(0).price);
         Desk.Order sell = desk.orders.get(0);
         int held = desk.portfolio.shares("CRM");
         check(!sell.buy && panel.outcome(sell).equals(": " + Money.change(held * sell.price - desk.portfolio.holdings.get("CRM").cost)),
            name + ": a sell line's tag says what selling there makes, " + panel.outcome(sell));
         // Sold out and then sold short: the buttons turn into Short and Cover, the chart into a short's stake.
         panel.trade(Integer.MIN_VALUE);
         panel.trade(-10);
         check(desk.portfolio.shares("CRM") == -10, name + ": Short 10 shorts");
         paintAndCheck(panel, name + ", short", width, height, 17);
         // The Race tab, then the standings at the close, then back to the Chart tab for the results.
         int raceX = narrow ? width - 33 : size[1] < 440 ? width - 127 : 685;
         int tabY = narrow ? 93 : 71;
         panel.press(raceX, tabY);
         paintAndCheck(panel, name + ", race", width, height, 12);
         desk.market.minute = Market.CLOSE;
         paintAndCheck(panel, name + ", standings", width, height, 9);
         panel.press(raceX - 92, tabY);
         paintAndCheck(panel, name + ", closed", width, height, 9);
         // Try again: the same day from the open, the last try's trades and net worth drawn as a ghost.
         check(desk.tryAgain() && desk.ghost != null, name + ": try again");
         desk.market.minute = 200;
         paintAndCheck(panel, name + ", try again", width, height, 17);
         panel.press(raceX, tabY);
         paintAndCheck(panel, name + ", try again race", width, height, 12);
         desk.market.minute = Market.CLOSE;
         panel.press(raceX - 92, tabY);
         paintAndCheck(panel, name + ", try again closed", width, height, 9);
      }
      checkSkip();
      checkTrail();
      System.out.println("LayoutCheck passed.");
      System.exit(0);
   }

   private static File out;

   /** J runs the day on to the next headline, the minute before a report, or a line filling, pauses there, and ends at the bell. */
   private static void checkSkip() throws Exception {
      File file = File.createTempFile("stockchecker-skip", ".txt");
      file.deleteOnExit();
      Desk desk = Desk.load(file, Arrays.asList("CRM", "LMT", "TSN", "NFLX", "SWK"), new HashMap<>());
      DeskPanel panel = new DeskPanel(desk, 720, 440);
      int stops = 0;
      boolean filled = false;
      while (!desk.market.closed()) {
         int from = desk.market.minute;
         if (stops == 2) {
            // A line on each side of the price, close by: the next skip stops where one fills, never past it.
            desk.setOrder("CRM", desk.market.price("CRM") * 0.998);
            desk.setOrder("CRM", desk.market.price("CRM") * 1.002);
         }
         panel.skip();
         stops++;
         int to = desk.market.minute;
         check(to > from, "a skip moves the clock, from " + from);
         for (int m = from + 1; m <= to; m++) {
            boolean news = false;
            for (Market.Headline headline : desk.market.news(desk.symbols())) {
               news |= headline.minute == m;
            }
            boolean report = false;
            for (String symbol : desk.symbols()) {
               report |= desk.market.stock(symbol).report == m + 1;
            }
            check(m == to || !news && !report, "a skip from " + from + " stops at minute " + m + ", not " + to);
            if (m == to && !desk.market.closed()) {
               check(news || report || !desk.fills.isEmpty(), "a skip stops at " + to + " for a reason");
               check(desk.speed == Desk.PAUSED, "a skip pauses where it stops");
               filled |= !desk.fills.isEmpty();
            }
         }
      }
      check(stops > 2 && filled, "a day takes several skips (" + stops + ") and one stopped at a fill");
   }

   /** G with nothing held puts nothing; holding, it puts a stop 1% under that steps up behind the price, and G again leaves it put. */
   private static void checkTrail() throws Exception {
      File file = File.createTempFile("stockchecker-trail", ".txt");
      file.deleteOnExit();
      Desk desk = Desk.load(file, Arrays.asList("CRM", "LMT"), new HashMap<>());
      desk.setSpeed(Desk.PAUSED);
      DeskPanel panel = new DeskPanel(desk, 720, 440);
      desk.tick();
      panel.toggleTrail();
      check(desk.orders.isEmpty(), "Trail with nothing held puts no line");
      panel.trade(10);
      panel.toggleTrail();
      Desk.Order stop = desk.stop("CRM");
      check(stop != null && stop.trail == 0.01 && desk.orders.size() == 1, "Trail puts a trailing stop under a holding");
      for (int i = 0; i < 120 && desk.orders.contains(stop); i++) {
         desk.tick();
         double[] range = panel.range(desk.market.stock("CRM"), true);
         for (double[] step : stop.steps) {
            check(step[1] >= range[0] && step[1] <= range[0] + range[1], "the trailing stop's staircase stays on the chart: " + step[1]);
         }
      }
      paintAndCheck(panel, "wide 720x440, trailing", 720, 440, 17);
      if (desk.orders.contains(stop)) {
         panel.toggleTrail();
         check(stop.trail == 0 && desk.orders.contains(stop), "G again leaves the stop where it is");
      } else {
         check(desk.portfolio.shares("CRM") == 0, "the trailing stop sold the holding");
      }
   }

   private static void paintAndCheck(DeskPanel panel, String what, int width, int height, int expected) {
      List<Rectangle> shown = panel.shownButtons();
      check(shown.size() == expected, what + ": " + expected + " buttons show, not " + shown.size());
      Rectangle desk = new Rectangle(0, 0, width, height);
      for (int i = 0; i < shown.size(); i++) {
         check(desk.contains(shown.get(i)), what + ": button " + shown.get(i) + " inside the desk");
         for (int j = i + 1; j < shown.size(); j++) {
            check(!shown.get(i).intersects(shown.get(j)), what + ": buttons " + shown.get(i) + " and " + shown.get(j) + " apart");
         }
      }
      panel.setSize(width, height);
      BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
      panel.paint(image.createGraphics());
      if (out != null) {
         try {
            javax.imageio.ImageIO.write(image, "png", new File(out, what.replaceAll("[, ]+", "-") + ".png"));
         } catch (java.io.IOException e) {
            throw new AssertionError(e);
         }
      }
   }

   private static void check(boolean ok, String what) {
      if (!ok) {
         throw new AssertionError(what);
      }
   }
}
