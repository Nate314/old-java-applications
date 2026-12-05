package stockchecker;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Writer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The practice desk: the watch list, today's {@link Market}, the {@link Portfolio}, the computer {@link Rival}s
 * trading the same market, the clock's speed, and the file ({@code ~/.stockchecker-desk.txt}) that keeps them, so a
 * day carries on where it was left.
 */
final class Desk {
   /** A trader's place in the race: you ({@code rival} null) or a rival, with the net worth now and today's gain. */
   static final class Standing {
      final Rival rival;
      final String name;
      final Portfolio portfolio;
      final double worth;
      /** The change since today's open, as a fraction (0.01 is 1%). */
      final double today;

      Standing(Rival rival, Portfolio portfolio, Market market) {
         this.rival = rival;
         this.name = rival == null ? "You" : rival.name;
         this.portfolio = portfolio;
         this.worth = portfolio.worth(market);
         this.today = worth / portfolio.openingWorth() - 1;
      }
   }

   /**
    * A standing order: a line on a stock's chart that trades by itself when the price reaches it, from above
    * ({@code above} false: a dip to buy, or a stop to sell) or from below ({@code above} true: a breakout to buy, or
    * a target to sell). A buy spends all the cash it can, a sell sells every share held. Orders last the day.
    */
   static final class Order {
      final String symbol;
      final boolean buy;
      final boolean above;
      /** Where the line is; a trailing stop's moves its way as the price runs the other way. */
      double price;
      /** A trailing stop's distance from the price, as a fraction (0.01 for 1%), or 0 for a line that stays put. */
      double trail;
      /**
       * A trailing stop's levels as {minute, price}, the first when it began to trail, for the chart's staircase.
       * shortcut: not saved, so a reload starts the staircase over; save them if players miss it.
       */
      final List<double[]> steps = new ArrayList<>();

      Order(String symbol, boolean buy, boolean above, double price) {
         this.symbol = symbol;
         this.buy = buy;
         this.above = above;
         this.price = price;
      }
   }

   static final int MAX_SYMBOLS = 8;
   /** Finished days kept per stock for the Days chart (today's candle makes 20). */
   static final int HISTORY = 19;
   /** Speeds: paused, normal (a day in about 2.5 minutes) and fast (about 30 seconds). */
   static final int PAUSED = 0;
   static final int NORMAL = 1;
   static final int FAST = 2;

   private final File file;
   private final Map<String, Double> firstPrices;
   /** Each symbol's last close (the price its next day opens from), or its starting price before any close. */
   private final Map<String, Double> bases = new LinkedHashMap<>();
   private List<String> watch = new ArrayList<>();
   /** Each stock's finished days, oldest first, the last {@link #HISTORY}: {day, open, high, low, close}. */
   final Map<String, List<double[]>> days = new LinkedHashMap<>();
   final Portfolio portfolio = new Portfolio();
   final List<Rival> rivals = Rival.all();
   /** Your standing orders, at most one above and one below the price per stock. */
   final List<Order> orders = new ArrayList<>();
   /** The orders that the last tick reached, as the trades they made (0 shares when there was no cash or nothing held). */
   final List<Portfolio.Trade> fills = new ArrayList<>();
   Market market;
   int speed = NORMAL;
   /** Your net worth at the close of each earlier try of today (Try again), first try first. */
   final List<Double> tries = new ArrayList<>();
   /** Your last try of today as it closed (its holdings and trades): the ghost to beat on the chart and the Race tab, or null. */
   Portfolio ghost;

   private Desk(File file, Map<String, Double> firstPrices) {
      this.file = file;
      this.firstPrices = firstPrices;
   }

   /** The desk saved in {@code file}, or day 1 with the starting cash. {@code firstPrices} are real quotes. */
   static Desk load(File file, List<String> watch, Map<String, Double> firstPrices) {
      Desk desk = new Desk(file, firstPrices);
      int day = 1;
      int minute = 0;
      try {
         if (file != null && file.isFile()) {
            BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(file), "utf-8"));
            for (String line; (line = reader.readLine()) != null;) {
               int at = line.indexOf('=');
               if (at < 0) {
                  continue;
               }
               String key = line.substring(0, at).trim();
               String value = line.substring(at + 1).trim();
               String[] parts = value.split(":");
               switch (key) {
                  case "day": day = Math.max(1, Integer.parseInt(value)); break;
                  case "minute": minute = Math.max(0, Math.min(Market.CLOSE, Integer.parseInt(value))); break;
                  case "speed": desk.speed = Math.max(PAUSED, Math.min(FAST, Integer.parseInt(value))); break;
                  case "cash": desk.portfolio.cash = Double.parseDouble(value); break;
                  case "base": desk.bases.put(parts[0], Double.parseDouble(parts[1])); break;
                  case "hold":
                     Portfolio.Holding holding = new Portfolio.Holding();
                     holding.shares = Integer.parseInt(parts[1]);
                     holding.cost = Double.parseDouble(parts[2]);
                     if (holding.shares != 0) {
                        desk.portfolio.holdings.put(parts[0], holding);
                     }
                     break;
                  case "trade":
                     desk.portfolio.trades.add(new Portfolio.Trade(Integer.parseInt(parts[0]), parts[1],
                        Integer.parseInt(parts[2]), Double.parseDouble(parts[3])));
                     break;
                  case "close": desk.portfolio.closes.add(Double.parseDouble(value)); break;
                  case "rival": desk.rival(parts[0]).cash = Double.parseDouble(parts[1]); break;
                  case "rhold":
                     Portfolio.Holding held = new Portfolio.Holding();
                     held.shares = Integer.parseInt(parts[2]);
                     held.cost = Double.parseDouble(parts[3]);
                     if (held.shares > 0) {
                        desk.rival(parts[0]).holdings.put(parts[1], held);
                     }
                     break;
                  case "rtrade":
                     desk.rival(parts[0]).trades.add(new Portfolio.Trade(Integer.parseInt(parts[1]), parts[2],
                        Integer.parseInt(parts[3]), Double.parseDouble(parts[4])));
                     break;
                  case "rclose": desk.rival(parts[0]).closes.add(Double.parseDouble(parts[1])); break;
                  case "order":
                     Order order = new Order(parts[0], parts[1].equals("buy"), parts[2].equals("above"), Double.parseDouble(parts[3]));
                     order.trail = parts.length > 4 ? Double.parseDouble(parts[4]) : 0;
                     desk.orders.add(order);
                     break;
                  case "ocash": opening(desk.portfolio).cash = Double.parseDouble(value); break;
                  case "ohold": opening(desk.portfolio).holdings.put(parts[0], holding(parts[1], parts[2])); break;
                  case "rocash": opening(desk.rival(parts[0])).cash = Double.parseDouble(parts[1]); break;
                  case "rohold": opening(desk.rival(parts[0])).holdings.put(parts[1], holding(parts[2], parts[3])); break;
                  case "try": desk.tries.add(Double.parseDouble(value)); break;
                  case "gcash": desk.ghost().cash = Double.parseDouble(value); break;
                  case "ghold": desk.ghost().holdings.put(parts[0], holding(parts[1], parts[2])); break;
                  case "gtrade":
                     desk.ghost().trades.add(new Portfolio.Trade(Integer.parseInt(parts[0]), parts[1],
                        Integer.parseInt(parts[2]), Double.parseDouble(parts[3])));
                     break;
                  case "bar":
                     desk.days.computeIfAbsent(parts[0], k -> new ArrayList<>()).add(new double[] {Integer.parseInt(parts[1]),
                        Double.parseDouble(parts[2]), Double.parseDouble(parts[3]), Double.parseDouble(parts[4]), Double.parseDouble(parts[5])});
                     break;
                  default: break;
               }
            }
            reader.close();
         }
      } catch (IOException | RuntimeException e) {
         System.err.println("Could not read " + file + ", starting a new desk: " + e);
         desk = new Desk(file, firstPrices);
         day = 1;
         minute = 0;
      }
      // A desk saved before the open was kept knows it only while nothing has been traded today.
      for (Portfolio portfolio : desk.portfolios()) {
         if (portfolio.atOpen == null && portfolio.trades.isEmpty()) {
            portfolio.markOpen();
         }
      }
      desk.watch = clean(watch);
      desk.market = new Market(day, desk.marketSymbols(), desk.bases, firstPrices);
      desk.market.minute = minute;
      return desk;
   }

   /** The rival's portfolio by name (an unknown name gets a throwaway one, so a stray line is ignored). */
   private Portfolio rival(String name) {
      for (Rival rival : rivals) {
         if (rival.name.equals(name)) {
            return rival.portfolio;
         }
      }
      return new Portfolio();
   }

   private static Portfolio opening(Portfolio portfolio) {
      if (portfolio.atOpen == null) {
         portfolio.atOpen = new Portfolio();
      }
      return portfolio.atOpen;
   }

   private static Portfolio.Holding holding(String shares, String cost) {
      Portfolio.Holding holding = new Portfolio.Holding();
      holding.shares = Integer.parseInt(shares);
      holding.cost = Double.parseDouble(cost);
      return holding;
   }

   private Portfolio ghost() {
      if (ghost == null) {
         ghost = new Portfolio();
      }
      return ghost;
   }

   /** Yours, then the rivals'. */
   private List<Portfolio> portfolios() {
      List<Portfolio> all = new ArrayList<>();
      all.add(portfolio);
      for (Rival rival : rivals) {
         all.add(rival.portfolio);
      }
      return all;
   }

   /** Upper case, no blanks or repeats, at most {@code MAX_SYMBOLS}. */
   static List<String> clean(List<String> symbols) {
      List<String> clean = new ArrayList<>();
      for (String symbol : symbols) {
         String s = symbol.trim().toUpperCase();
         if (!s.isEmpty() && s.length() <= 8 && !clean.contains(s) && clean.size() < MAX_SYMBOLS) {
            clean.add(s);
         }
      }
      return clean;
   }

   List<String> watch() {
      return watch;
   }

   /** The watch list, then any symbol still held that is not on it (it stays until it is sold). */
   List<String> symbols() {
      List<String> symbols = new ArrayList<>(watch);
      for (String held : portfolio.holdings.keySet()) {
         if (!symbols.contains(held)) {
            symbols.add(held);
         }
      }
      return symbols;
   }

   /** The desk's symbols, then any a rival still holds (Hal keeps a stock that left the list until the next open). */
   List<String> marketSymbols() {
      List<String> symbols = symbols();
      for (Rival rival : rivals) {
         for (String held : rival.portfolio.holdings.keySet()) {
            if (!symbols.contains(held)) {
               symbols.add(held);
            }
         }
      }
      return symbols;
   }

   /**
    * You and the rivals, the highest net worth first, or with {@code today} the biggest gain since today's open first
    * (you first on a tie).
    */
   List<Standing> standings(boolean today) {
      List<Standing> standings = new ArrayList<>();
      standings.add(new Standing(null, portfolio, market));
      for (Rival rival : rivals) {
         standings.add(new Standing(rival, rival.portfolio, market));
      }
      if (today) {
         Collections.sort(standings, (a, b) -> Long.compare(Math.round(b.today * 1e6), Math.round(a.today * 1e6)));
      } else {
         Collections.sort(standings, (a, b) -> Long.compare(Math.round(b.worth * 100), Math.round(a.worth * 100)));
      }
      return standings;
   }

   /** Your place by net worth, or with {@code today} by today's gain: 1 for first. */
   int rank(boolean today) {
      List<Standing> standings = standings(today);
      for (int i = 0; i < standings.size(); i++) {
         if (standings.get(i).rival == null) {
            return i + 1;
         }
      }
      return 1;
   }

   /** Replaces the watch list; new symbols join today's market at the current minute. */
   void setWatch(List<String> symbols) {
      watch = clean(symbols);
      for (String symbol : marketSymbols()) {
         market.add(symbol, bases, firstPrices);
      }
      List<String> shown = symbols();
      orders.removeIf(order -> !shown.contains(order.symbol));
      save();
   }

   /** Moves the clock on a minute. Returns true when that minute is the closing bell. */
   boolean tick() {
      if (market.closed()) {
         return false;
      }
      market.minute++;
      fill();
      follow();
      for (Rival rival : rivals) {
         rival.act(market, watch);
      }
      if (market.closed()) {
         save();
         return true;
      }
      if (market.minute % 15 == 0) {
         save();
      }
      return false;
   }

   /** Trades every order the price has reached this minute, at this minute's price; the stock's other order is cancelled. */
   private void fill() {
      fills.clear();
      for (Order order : new ArrayList<>(orders)) {
         double price = market.price(order.symbol);
         if (!orders.contains(order) || (order.above ? price < order.price : price > order.price)) {
            continue;
         }
         orders.removeIf(other -> other.symbol.equals(order.symbol));
         int done = order.buy ? portfolio.buy(order.symbol, Integer.MAX_VALUE, price, market.minute)
            : -portfolio.sell(order.symbol, Integer.MAX_VALUE, price, market.minute);
         fills.add(new Portfolio.Trade(market.minute, order.symbol, done, price));
      }
      if (!fills.isEmpty()) {
         save();
      }
   }

   /** Moves each trailing stop up behind a rising price (down over a falling one for a short), never back. */
   private void follow() {
      for (Order order : orders) {
         if (order.trail > 0) {
            double level = Math.round(market.price(order.symbol) * (order.above ? 1 + order.trail : 1 - order.trail) * 100) / 100.0;
            if (order.above ? level < order.price : level > order.price) {
               order.price = level;
               order.steps.add(new double[] {market.minute, level});
            }
         }
      }
   }

   /** The stop guarding what you hold of {@code symbol}: the sell line below a holding, the cover line above a short, or null. */
   Order stop(String symbol) {
      int held = portfolio.shares(symbol);
      Order order = held == 0 ? null : order(symbol, held < 0);
      return order != null && order.buy == (held < 0) ? order : null;
   }

   /**
    * Puts a trailing stop {@code distance} (0.01 for 1%) from {@code symbol}'s price, behind what you hold of it, in place
    * of its stop: it follows the price its way and never back. Null when nothing is held or the market is closed.
    */
   Order setTrail(String symbol, double distance) {
      int held = portfolio.shares(symbol);
      Order order = held == 0 ? null : setOrder(symbol, market.price(symbol) * (held > 0 ? 1 - distance : 1 + distance));
      if (order != null) {
         order.trail = distance;
         order.steps.add(new double[] {market.minute, order.price});
         save();
      }
      return order;
   }

   /** The order on {@code symbol} above or below its price, or null. */
   Order order(String symbol, boolean above) {
      for (Order order : orders) {
         if (order.symbol.equals(symbol) && order.above == above) {
            return order;
         }
      }
      return null;
   }

   /**
    * Puts an order on {@code symbol} at {@code price}, in place of the one on that side of the price: a sell while
    * you hold the stock, a buy while you do not (which buys back every share owed while it is sold short). Returns null (and changes nothing) when the market is closed or the
    * price is within 0.1% of the current one.
    */
   Order setOrder(String symbol, double price) {
      double now = market.price(symbol);
      price = Math.round(price * 100) / 100.0;
      if (market.closed() || now <= 0 || price <= 0 || Math.abs(price / now - 1) < 0.001) {
         return null;
      }
      boolean above = price > now;
      cancel(order(symbol, above));
      Order order = new Order(symbol, portfolio.shares(symbol) <= 0, above, price);
      orders.add(order);
      save();
      return order;
   }

   void cancel(Order order) {
      if (order != null && orders.remove(order)) {
         save();
      }
   }

   /** After the close: notes the day's net worth and opens the next day from today's closing prices. */
   void nextDay() {
      if (!market.closed()) {
         return;
      }
      portfolio.closeDay(market);
      orders.clear();
      for (Rival rival : rivals) {
         rival.portfolio.closeDay(market);
      }
      for (Market.Stock stock : market.stocks()) {
         bases.put(stock.symbol, stock.close());
         List<double[]> bars = days.computeIfAbsent(stock.symbol, k -> new ArrayList<>());
         bars.add(market.bar(stock));
         while (bars.size() > HISTORY) {
            bars.remove(0);
         }
      }
      market = new Market(market.day + 1, marketSymbols(), bases, firstPrices);
      tries.clear();
      ghost = null;
      save();
   }

   /** Whether Try again can play today again: after the close, with everyone's open kept. */
   boolean canTryAgain() {
      return market.closed() && portfolios().stream().allMatch(p -> p.atOpen != null);
   }

   /**
    * After the close: plays the same day again from 9:30, everyone back to what they held at the open (the market
    * replays the same, and so do the rivals). This try's close is kept in {@link #tries} and the try itself as the
    * {@link #ghost}.
    */
   boolean tryAgain() {
      if (!canTryAgain()) {
         return false;
      }
      tries.add(Math.round(portfolio.worth(market) * 100) / 100.0);
      ghost = portfolio.copy();
      for (Portfolio each : portfolios()) {
         each.rewind();
      }
      orders.clear();
      market = new Market(market.day, marketSymbols(), bases, firstPrices);
      save();
      return true;
   }

   /** Back to day 1 with the starting cash and nothing held. */
   void startOver() {
      portfolio.reset();
      orders.clear();
      for (Rival rival : rivals) {
         rival.portfolio.reset();
      }
      bases.clear();
      days.clear();
      tries.clear();
      ghost = null;
      market = new Market(1, symbols(), bases, firstPrices);
      save();
   }

   /** Buys, or while {@code symbol} is sold short buys back (covers) up to the shares owed. */
   int buy(String symbol, int want) {
      boolean shorted = portfolio.shares(symbol) < 0;
      int done = market.closed() ? 0 : portfolio.buy(symbol, want, market.price(symbol), market.minute);
      if (shorted && portfolio.shares(symbol) == 0) {
         // Nothing left owed for a cover order to buy back, and it must not turn into a plain buy.
         orders.removeIf(order -> order.symbol.equals(symbol));
      }
      save();
      return done;
   }

   /** How many shares buy(symbol, want) would buy now, without buying: what the cash covers, none after the close. */
   int canBuy(String symbol, int want) {
      int held = portfolio.shares(symbol);
      int can = market.closed() ? 0 : Math.min(want, portfolio.affordable(market.price(symbol)));
      return held < 0 ? Math.min(can, -held) : can;
   }

   /** How many shares sell(symbol, want) would sell now, without selling: the shares held, or the room left to short. */
   int canSell(String symbol, int want) {
      int held = portfolio.shares(symbol);
      return market.closed() ? 0 : Math.min(want, held > 0 ? held : shortRoom(symbol));
   }

   /**
    * How many more shares of {@code symbol} may be sold short now: all the shares owed may be worth up to the net
    * worth, at today's prices.
    */
   int shortRoom(String symbol) {
      double price = market.price(symbol);
      double room = portfolio.worth(market) - portfolio.owed(market);
      return price <= 0 || room <= 0 ? 0 : (int) Math.floor((room + 1e-9) / price);
   }

   /** Sells the shares held, or while none are held sells short within the room left. */
   int sell(String symbol, int want) {
      int held = portfolio.shares(symbol);
      int done = market.closed() ? 0 : held > 0 ? portfolio.sell(symbol, want, market.price(symbol), market.minute)
         : portfolio.sellShort(symbol, canSell(symbol, want), market.price(symbol), market.minute);
      if (held > 0 && portfolio.shares(symbol) == 0) {
         // Nothing left for a sell order to sell.
         orders.removeIf(order -> order.symbol.equals(symbol) && !order.buy);
      } else if (held == 0 && done > 0) {
         // A buy line put while none were held would now buy back the short: a line means what it said when it was put.
         orders.removeIf(order -> order.symbol.equals(symbol));
      }
      save();
      return done;
   }

   void setSpeed(int speed) {
      this.speed = speed;
      save();
   }

   void save() {
      if (file == null) {
         return;
      }
      StringBuilder out = new StringBuilder();
      out.append("day=").append(market.day).append('\n');
      out.append("minute=").append(market.minute).append('\n');
      out.append("speed=").append(speed).append('\n');
      out.append("cash=").append(portfolio.cash).append('\n');
      for (Map.Entry<String, Double> base : bases.entrySet()) {
         out.append("base=").append(base.getKey()).append(':').append(base.getValue()).append('\n');
      }
      write(out, "", "", portfolio);
      for (Double done : tries) {
         out.append("try=").append(done).append('\n');
      }
      if (ghost != null) {
         out.append("gcash=").append(ghost.cash).append('\n');
         write(out, "g", "", ghost);
      }
      for (Map.Entry<String, List<double[]>> bars : days.entrySet()) {
         for (double[] bar : bars.getValue()) {
            out.append("bar=").append(bars.getKey()).append(':').append((int) bar[0]).append(':').append(bar[1]).append(':')
               .append(bar[2]).append(':').append(bar[3]).append(':').append(bar[4]).append('\n');
         }
      }
      for (Order order : orders) {
         out.append("order=").append(order.symbol).append(':').append(order.buy ? "buy" : "sell").append(':')
            .append(order.above ? "above" : "below").append(':').append(order.price)
            .append(order.trail > 0 ? ":" + order.trail : "").append('\n');
      }
      for (Rival rival : rivals) {
         out.append("rival=").append(rival.name).append(':').append(rival.portfolio.cash).append('\n');
         write(out, "r", rival.name + ":", rival.portfolio);
      }
      try (Writer writer = new FileWriter(file)) {
         writer.write(out.toString());
      } catch (IOException e) {
         System.err.println("Could not save " + file + ": " + e.getMessage());
      }
   }

   /**
    * Holdings, today's trades, closes and the open: yours as hold=, trade=, close=, ocash=, ohold=; a rival's ({@code r}
    * "r") as rhold=Name:..., and so on; the ghost's ("g") as ghold= and gtrade=.
    */
   private static void write(StringBuilder out, String r, String who, Portfolio portfolio) {
      holds(out, r + "hold=", who, portfolio.holdings);
      if (portfolio.atOpen != null) {
         out.append(r).append("ocash=").append(who).append(portfolio.atOpen.cash).append('\n');
         holds(out, r + "ohold=", who, portfolio.atOpen.holdings);
      }
      for (Portfolio.Trade trade : portfolio.trades) {
         out.append(r).append("trade=").append(who).append(trade.minute).append(':').append(trade.symbol).append(':')
            .append(trade.shares).append(':').append(trade.price).append('\n');
      }
      for (Double close : portfolio.closes) {
         out.append(r).append("close=").append(who).append(close).append('\n');
      }
   }

   private static void holds(StringBuilder out, String key, String who, Map<String, Portfolio.Holding> holdings) {
      for (Map.Entry<String, Portfolio.Holding> hold : holdings.entrySet()) {
         out.append(key).append(who).append(hold.getKey()).append(':').append(hold.getValue().shares)
            .append(':').append(hold.getValue().cost).append('\n');
      }
   }
}
