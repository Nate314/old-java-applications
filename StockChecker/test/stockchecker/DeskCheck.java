package stockchecker;

import java.io.File;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Self-check for the simulated market, the practice portfolio and the desk file. Run with java -ea. */
public class DeskCheck {
   public static void main(String[] args) throws Exception {
      Map<String, Double> first = new HashMap<>();
      first.put("CRM", 76.37);
      first.put("NFLX", 87.88);
      Map<String, Double> none = new HashMap<>();
      List<String> symbols = Arrays.asList("CRM", "NFLX", "ZZZ");

      // Day 1 opens at the real quotes (or a steady made-up price) and replays the same every time.
      Market a = new Market(1, symbols, none, first);
      Market b = new Market(1, Arrays.asList("ZZZ", "CRM"), none, first);
      check(a.stock("CRM").open() == 76.37, "CRM opens at its 2016 quote");
      check(a.stock("ZZZ").open() == Math.round(Market.madeUpPrice("ZZZ") * 100) / 100.0, "unknown symbol opens at its made-up price");
      check(Arrays.equals(a.stock("CRM").path, b.stock("CRM").path), "a stock's day does not depend on the other symbols");
      check(!Arrays.equals(a.stock("CRM").path, new Market(2, symbols, none, first).stock("CRM").path), "each day differs");
      double pushed = 0;
      int pushes = 0;
      int reports = 0;
      for (int day = 1; day <= 200; day++) {
         Market market = new Market(day, symbols, none, first);
         for (Market.Stock stock : market.stocks()) {
            for (double price : stock.path) {
               check(price >= 0.5, "prices stay positive");
            }
            check(stock.close() / stock.open() > 0.7 && stock.close() / stock.open() < 1.4, "a day moves a stock a sane amount");
         }
         int last = -1;
         for (Market.Headline headline : market.news(symbols)) {
            check(false, "no news is shown before the open on day " + day + ": " + headline.text);
         }
         market.minute = Market.CLOSE;
         for (Market.Headline headline : market.news(symbols)) {
            check(headline.minute >= last, "headlines in time order");
            last = headline.minute;
            Market.Stock about = headline.symbol == null ? null : market.stock(headline.symbol);
            if (about != null && about.report == headline.minute) {
               // A report: 10:30 AM to 2:30 PM on a quarter hour, and the price jumps 3% to 7% its way that minute.
               reports++;
               double jump = Math.log(about.path[headline.minute] / about.path[headline.minute - 1]) * (headline.up ? 1 : -1);
               check(headline.length == 1 && headline.minute >= 60 && headline.minute <= 300 && headline.minute % 15 == 0,
                  "a report at " + Market.clock(headline.minute));
               check(jump > 0.025 && jump < 0.075, "a report jumps its way, 3% to 7%: " + jump);
               continue;
            }
            // The chart shades each headline's push over its length: 15 to 45 minutes for a stock, 30 to 60 for the market.
            check(headline.symbol == null ? headline.length >= 30 && headline.length <= 60 : headline.length >= 15 && headline.length <= 45,
               "a headline's push length: " + headline.length);
            if (headline.symbol != null) {
               double[] path = market.stock(headline.symbol).path;
               pushed += Math.log(path[Math.min(Market.CLOSE, headline.minute + headline.length)] / path[headline.minute - 1]) * (headline.up ? 1 : -1);
               pushes++;
            }
         }
      }
      check(reports > 100 && reports < 200, "about one stock in four reports on a day: " + reports + " of 600");
      Market reporting = new Market(1, symbols, none, first);
      for (Market.Stock stock : reporting.stocks()) {
         check(stock.report == -1 || stock.path[stock.report - 1] == a.stock(stock.symbol).path[stock.report - 1], "a report replays the same");
      }
      check(pushes > 100 && pushed / pushes > 0.004, "news moves its stock its way over the shaded minutes, on average: " + pushed / pushes);
      Market quiet = new Market(3, symbols, none, first);
      quiet.minute = Market.CLOSE;
      for (Market.Headline headline : quiet.news(Arrays.asList("CRM"))) {
         check(headline.symbol == null || headline.symbol.equals("CRM"), "news only about the stocks shown");
      }
      // The browser's Random.nextInt(bound) differs, so the market draws through below(), the JDK's way on both.
      java.util.Random jdk = new java.util.Random(7);
      java.util.Random ours = new java.util.Random(7);
      for (int i = 0; i < 3000; i++) {
         int bound = 3 + 2 * (i % 150);
         check(Market.below(ours, bound) == jdk.nextInt(bound), "below() is the JDK's nextInt(" + bound + ")");
      }
      check(Market.clock(0).equals("9:30 AM") && Market.clock(150).equals("12:00 PM") && Market.clock(390).equals("4:00 PM"), "clock");

      // Buying spends cash, selling returns it, and nobody spends more than they have.
      Portfolio portfolio = new Portfolio();
      check(portfolio.buy("CRM", 10, 76.37, 5) == 10, "buy 10");
      check(Math.abs(portfolio.cash - (10000 - 763.70)) < 1e-6, "cash after buying: " + portfolio.cash);
      check(portfolio.buy("NFLX", Integer.MAX_VALUE, 100, 6) == 92, "buy max spends what is left");
      check(portfolio.cash >= 0 && portfolio.cash < 100, "cash left under a share: " + portfolio.cash);
      check(portfolio.buy("NFLX", 1, 100, 7) == 0, "no buying on credit");
      check(portfolio.sell("CRM", 4, 80, 8) == 4, "sell 4");
      check(Math.abs(portfolio.holdings.get("CRM").cost - 6 * 76.37) < 1e-6, "average cost kept after a sale");
      check(portfolio.heldSince("CRM") == 5 && portfolio.heldSince("TSN") == -1, "held since the first buy, through a part sale");
      check(portfolio.sell("CRM", Integer.MAX_VALUE, 80, 9) == 6 && portfolio.shares("CRM") == 0, "sell all");
      check(portfolio.sell("CRM", 1, 80, 9) == 0, "nothing left to sell");
      check(portfolio.heldSince("CRM") == -1, "not held once sold out");
      Portfolio again1 = new Portfolio();
      again1.buy("CRM", 2, 70, 3);
      again1.sell("CRM", 2, 71, 4);
      again1.buy("CRM", 1, 72, 9);
      again1.buy("CRM", 1, 73, 11);
      check(again1.heldSince("CRM") == 9, "held since the buy after selling out: " + again1.heldSince("CRM"));
      check(portfolio.trades.size() == 4, "trades logged: " + portfolio.trades.size());

      // The desk file carries the day on, mid-day and across a close.
      File file = File.createTempFile("stockchecker-desk", ".txt");
      file.delete();
      Desk desk = Desk.load(file, Arrays.asList("crm", "nflx", "crm", " "), first);
      check(desk.watch().equals(Arrays.asList("CRM", "NFLX")), "watch list cleaned: " + desk.watch());
      for (int i = 0; i < 100; i++) {
         desk.tick();
      }
      // The trade buttons' notes ask the desk what a trade would do; it must match what the trade then does.
      // Holding none, a sell sells short, up to the net worth's worth of shares.
      check(desk.canSell("CRM", Integer.MAX_VALUE) == (int) Math.floor(Portfolio.START / desk.market.price("CRM")), "holding none, can short the net worth's worth");
      int covers = desk.portfolio.affordable(desk.market.price("CRM"));
      check(desk.canBuy("CRM", Integer.MAX_VALUE) == covers && desk.canBuy("CRM", 10) == 10, "can buy what the cash covers");
      check(desk.buy("CRM", 10) == 10, "desk buy");
      check(desk.canSell("CRM", Integer.MAX_VALUE) == 10 && desk.canSell("CRM", 4) == 4, "can sell what is held");
      check(desk.canBuy("CRM", Integer.MAX_VALUE) == desk.portfolio.affordable(desk.market.price("CRM")), "can buy shrinks with the cash");
      double paid = desk.market.price("CRM");
      desk.setWatch(Arrays.asList("NFLX"));
      check(desk.symbols().equals(Arrays.asList("NFLX", "CRM")), "a held stock stays on the desk: " + desk.symbols());
      desk.setSpeed(Desk.FAST);
      Desk again = Desk.load(file, Arrays.asList("NFLX"), first);
      check(again.market.day == 1 && again.market.minute == 100, "reload keeps the minute");
      check(again.speed == Desk.FAST, "reload keeps the speed");
      check(again.portfolio.shares("CRM") == 10 && again.portfolio.trades.size() == 1, "reload keeps holdings and trades");
      check(again.market.price("CRM") == paid, "reload replays the same prices");
      double worth = again.portfolio.worth(again.market);
      again.nextDay();
      check(again.market.day == 1, "no next day before the close");
      while (!again.tick()) {
         // run to the closing bell
      }
      check(again.market.closed() && again.buy("CRM", 1) == 0, "no trading after the close");
      check(again.canBuy("CRM", 1) == 0 && again.canSell("CRM", 1) == 0, "nothing to trade after the close");
      double close = again.market.price("CRM");
      double closingWorth = again.portfolio.worth(again.market);
      again.nextDay();
      check(again.market.day == 2 && again.market.minute == 0, "day 2 opens");
      check(again.portfolio.heldSince("CRM") == 0, "shares held overnight count from the open");
      check(again.portfolio.closes.size() == 1 && Math.abs(again.portfolio.closes.get(0) - closingWorth) < 0.01, "day 1's close noted");
      check(Math.abs(again.market.stock("CRM").open() / close - 1) < 0.06, "day 2 opens near day 1's close");
      check(again.portfolio.trades.isEmpty(), "trades are per day");
      Desk third = Desk.load(file, Arrays.asList("NFLX"), first);
      check(third.market.day == 2 && third.market.stock("CRM").open() == again.market.stock("CRM").open(), "day 2 reloads the same");
      // The Days chart: each close keeps a candle per stock, across a reload.
      double[] candle = third.days.get("CRM").get(0);
      check(third.days.get("CRM").size() == 1 && candle[0] == 1 && candle[4] == close, "day 1's CRM candle kept: " + Arrays.toString(candle));
      check(candle[2] >= Math.max(candle[1], candle[4]) && candle[3] <= Math.min(candle[1], candle[4]), "a candle's wick spans its body");
      double[] live = third.market.bar(third.market.stock("CRM"));
      check(live[0] == 2 && live[1] == live[4] && live[2] == live[1], "today's candle at the open is one price");
      third.startOver();
      check(third.market.day == 1 && third.portfolio.cash == Portfolio.START && third.portfolio.holdings.isEmpty(), "start over");
      check(third.days.isEmpty(), "start over clears the days");
      check(worth > 0, "worth");
      for (Rival rival : third.rivals) {
         check(rival.portfolio.cash == Portfolio.START && rival.portfolio.holdings.isEmpty() && rival.portfolio.closes.isEmpty(),
            "start over resets " + rival.name);
      }
      for (int day = 1; day <= Desk.HISTORY + 3; day++) {
         while (!third.tick()) {
            // run to the closing bell
         }
         third.nextDay();
      }
      List<double[]> kept = Desk.load(file, Arrays.asList("NFLX"), first).days.get("NFLX");
      check(kept.size() == Desk.HISTORY && kept.get(0)[0] == 4 && kept.get(kept.size() - 1)[0] == Desk.HISTORY + 3,
         "the last " + Desk.HISTORY + " days are kept: " + kept.size());
      file.delete();


      // The rivals: same trades for everybody, carried across a reload, no credit, day traders out by the close.
      List<String> five = Arrays.asList("crm", "lmt", "tsn", "nflx", "swk");
      Desk one = Desk.load(null, five, first);
      Desk two = Desk.load(null, five, first);
      int trades = 0;
      for (int day = 1; day <= 6; day++) {
         while (!one.tick()) {
            for (Rival rival : one.rivals) {
               check(rival.portfolio.cash >= 0, rival.name + " never spends more than he or she has");
            }
         }
         while (!two.tick()) {
            // the same day again
         }
         Rival hal = one.rivals.get(Rival.HAL);
         check(hal.portfolio.holdings.keySet().containsAll(one.watch()), "Hal holds the whole list: " + hal.portfolio.holdings.keySet());
         for (Rival rival : one.rivals) {
            Rival twin = two.rivals.get(rival.kind);
            check(rival.portfolio.trades.size() == twin.portfolio.trades.size()
               && rival.portfolio.worth(one.market) == twin.portfolio.worth(two.market), rival.name + " trades the same for everybody");
            if (rival.kind != Rival.HAL) {
               check(rival.portfolio.holdings.isEmpty(), rival.name + " holds nothing overnight");
               trades += rival.portfolio.trades.size();
            }
            double[] series = rival.portfolio.worthToday(one.market);
            check(series.length == Market.CLOSE + 1 && Math.abs(series[Market.CLOSE] - rival.portfolio.worth(one.market)) < 0.01,
               "worth through the day ends at the worth now");
            check(rival.kind == Rival.HAL || Math.abs(series[0] - rival.portfolio.openingWorth()) < 1, rival.name + " opens the day at the last close: "
               + series[0] + " vs " + rival.portfolio.openingWorth());
         }
         check(one.standings(false).size() == 5 && one.rank(false) >= 1 && one.rank(true) <= 5, "five in the standings");
         one.nextDay();
         two.nextDay();
      }
      check(trades > 20, "the day traders trade: " + trades);

      File saved = File.createTempFile("stockchecker-rivals", ".txt");
      saved.delete();
      Desk straight = Desk.load(saved, five, first);
      for (int i = 0; i < 210; i++) {
         straight.tick();
      }
      Desk reloaded = Desk.load(saved, five, first);
      for (Rival rival : straight.rivals) {
         Rival copy = reloaded.rivals.get(rival.kind);
         check(copy.portfolio.cash == rival.portfolio.cash && copy.portfolio.trades.size() == rival.portfolio.trades.size()
            && copy.portfolio.holdings.keySet().equals(rival.portfolio.holdings.keySet()), rival.name + " reloads mid-day");
      }
      while (!straight.tick()) {
         reloaded.tick();
      }
      reloaded.tick();
      for (Rival rival : straight.rivals) {
         check(Math.abs(reloaded.rivals.get(rival.kind).portfolio.worth(reloaded.market) - rival.portfolio.worth(straight.market)) < 0.01,
            rival.name + " ends the day the same after a reload");
      }
      // Hal sells a stock that left the list at the next open, and its price is still known until then.
      straight.setWatch(Arrays.asList("crm", "lmt"));
      check(straight.marketSymbols().contains("NFLX"), "a stock Hal holds stays in the market");
      straight.nextDay();
      straight.tick();
      check(straight.rivals.get(Rival.HAL).portfolio.holdings.keySet().equals(new java.util.HashSet<>(Arrays.asList("CRM", "LMT"))),
         "Hal sells what left the list: " + straight.rivals.get(Rival.HAL).portfolio.holdings.keySet());
      // A desk saved before the rivals existed gives them $10,000 each.
      try (java.io.Writer writer = new java.io.FileWriter(saved)) {
         writer.write("day=3\nminute=10\ncash=9000\nclose=10100\nclose=10200\n");
      }
      Desk old = Desk.load(saved, five, first);
      check(old.market.day == 3 && old.portfolio.cash == 9000, "old desk loads");
      for (Rival rival : old.rivals) {
         check(rival.portfolio.cash == Portfolio.START && rival.portfolio.openingWorth() == Portfolio.START, rival.name + " joins an old desk");
      }
      saved.delete();

      // Orders: a line below the price buys the dip, a stop sells all, the other line on the stock is cancelled.
      File ordered = File.createTempFile("stockchecker-orders", ".txt");
      ordered.delete();
      Desk lines = Desk.load(ordered, Arrays.asList("CRM"), first);
      lines.tick();
      double now = lines.market.price("CRM");
      check(lines.setOrder("CRM", now * 1.0005) == null, "no order right at the price");
      Desk.Order dip = lines.setOrder("CRM", now * 0.999);
      Desk.Order breakout = lines.setOrder("CRM", now * 1.5);
      check(dip.buy && !dip.above && breakout.buy && breakout.above && lines.orders.size() == 2, "a buy line each side");
      check(lines.setOrder("CRM", now * 1.4).above && lines.orders.size() == 2, "a new line replaces the one on its side");
      Desk.Order dipCopy = Desk.load(ordered, Arrays.asList("CRM"), first).order("CRM", false);
      check(dipCopy != null && dipCopy.buy && dipCopy.price == dip.price, "orders reload");
      Portfolio.Trade bought = null;
      while (bought == null && !lines.tick()) {
         if (!lines.fills.isEmpty()) {
            bought = lines.fills.get(0);
         }
      }
      check(bought != null && bought.shares > 0 && bought.price <= dip.price, "the dip line buys at or under it");
      check(lines.portfolio.shares("CRM") == bought.shares && lines.portfolio.cash < bought.price, "it buys max");
      check(lines.orders.isEmpty(), "a fill cancels the stock's other line");
      check(!lines.market.closed(), "the dip comes before the close");
      double held = lines.market.price("CRM");
      Desk.Order stop = lines.setOrder("CRM", held * 0.5);
      check(stop != null && !stop.buy && !stop.above, "holding, a line below is a stop");
      lines.sell("CRM", Integer.MAX_VALUE);
      check(lines.orders.isEmpty(), "selling everything drops the sell lines");
      lines.setOrder("CRM", held * 0.99);
      lines.setWatch(Arrays.asList("NFLX"));
      check(lines.orders.isEmpty(), "a stock that leaves the desk takes its lines");
      lines.setOrder("NFLX", lines.market.price("NFLX") * 0.5);
      check(lines.orders.size() == 1, "a line on NFLX");
      while (!lines.tick()) {
         // to the close
      }
      lines.nextDay();
      check(lines.orders.isEmpty(), "orders last the day");
      ordered.delete();

      // A trailing stop: 1% under the high since it was put, never back down, reloaded trailing, and it sells all when reached.
      File trailed = File.createTempFile("stockchecker-trail", ".txt");
      trailed.delete();
      Desk trailer = Desk.load(trailed, Arrays.asList("CRM"), first);
      trailer.tick();
      check(trailer.setTrail("CRM", 0.01) == null && trailer.stop("CRM") == null, "no trailing stop with nothing held");
      trailer.buy("CRM", 10);
      Desk.Order trail = trailer.setTrail("CRM", 0.01);
      check(trail != null && !trail.buy && !trail.above && trailer.stop("CRM") == trail, "holding, a trailing stop sells below");
      check(Desk.load(trailed, Arrays.asList("CRM"), first).stop("CRM").trail == 0.01, "a trailing stop reloads trailing");
      double high = trailer.market.price("CRM");
      double level = trail.price;
      Portfolio.Trade stopped = null;
      while (stopped == null && !trailer.tick()) {
         if (!trailer.fills.isEmpty()) {
            stopped = trailer.fills.get(0);
            break;
         }
         high = Math.max(high, trailer.market.price("CRM"));
         check(trail.price >= level, "a trailing stop never falls back");
         check(trail.price == Math.round(high * 0.99 * 100) / 100.0, "it stays 1% under the high: " + trail.price + " for " + high);
         level = trail.price;
      }
      check(stopped != null && stopped.shares == -10 && stopped.price <= level, "the trailing stop sells all at or under it");
      check(trail.steps.size() > 1, "it stepped up on the way: " + trail.steps.size());
      // Over a short it trails above, falling with the price.
      Desk shortTrail = Desk.load(null, Arrays.asList("CRM"), first);
      shortTrail.tick();
      shortTrail.sell("CRM", 10);
      Desk.Order guard = shortTrail.setTrail("CRM", 0.02);
      check(guard != null && guard.buy && guard.above, "short, a trailing stop covers above");
      double trough = shortTrail.market.price("CRM");
      for (int i = 0; i < 60 && shortTrail.orders.contains(guard); i++) {
         double was = guard.price;
         shortTrail.tick();
         trough = Math.min(trough, shortTrail.market.price("CRM"));
         check(guard.price <= was && (!shortTrail.orders.contains(guard) || guard.price == Math.round(trough * 1.02 * 100) / 100.0),
            "a short's trailing stop follows the low down: " + guard.price + " for " + trough);
      }
      trailed.delete();

      // Closed stakes: each sale or cover with where its stake began, the average paid, and what it made on it.
      Portfolio trips = new Portfolio();
      trips.holdings.put("CRM", new Portfolio.Holding());
      trips.holdings.get("CRM").shares = 5;
      trips.holdings.get("CRM").cost = 500;
      trips.markOpen();
      trips.buy("CRM", 5, 120, 30);
      trips.sell("CRM", 4, 130, 60);
      trips.sell("CRM", 6, 100, 90);
      trips.sellShort("CRM", 10, 100, 120);
      trips.buy("CRM", 10, 90, 150);
      trips.buy("TSN", 1, 50, 160);
      List<double[]> made = trips.trips("CRM");
      check(made.size() == 3, "three closing trades: " + made.size());
      check(Arrays.equals(made.get(0), new double[] {0, 60, 110, -4, 80, 0}), "a part sale of a stake held from the open: " + Arrays.toString(made.get(0)));
      check(Arrays.equals(made.get(1), new double[] {0, 90, 110, -6, -60, 1}), "the rest, at a loss, closing it");
      check(Arrays.equals(made.get(2), new double[] {120, 150, 100, 10, 100, 1}), "a cover from the minute it was shorted: " + Arrays.toString(made.get(2)));
      check(trips.trips("TSN").isEmpty() && new Portfolio().trips("CRM").isEmpty(), "no sale, no trip");

      // Selling short: the money comes in now, the shares are owed, and the gain is what the price fell.
      Portfolio shorts = new Portfolio();
      check(shorts.sellShort("CRM", 10, 80, 5) == 10 && shorts.shares("CRM") == -10 && shorts.cash == Portfolio.START + 800, "short 10");
      check(shorts.sellShort("CRM", 5, 70, 6) == 5 && Math.abs(shorts.holdings.get("CRM").cost / -15 - 76.67) < 0.01, "short more averages: "
         + shorts.holdings.get("CRM").cost);
      Market flat = new Market(1, Arrays.asList("CRM"), none, first);
      check(Math.abs(shorts.owed(flat) - 15 * flat.price("CRM")) < 1e-6, "owed at the price now");
      check(Math.abs(shorts.worth(flat) - (Portfolio.START + 1150 - 15 * flat.price("CRM"))) < 1e-6, "a short counts against net worth");
      check(shorts.sell("CRM", 1, 70, 7) == 0, "a short has nothing to sell");
      check(shorts.buy("CRM", 100, 60, 8) == 15 && shorts.shares("CRM") == 0 && !shorts.holdings.containsKey("CRM"), "a buy covers no more than owed");
      check(Math.abs(shorts.cash - (Portfolio.START + 1150 - 900)) < 0.01, "covering lower keeps the fall: " + shorts.cash);
      check(shorts.buy("CRM", 2, 60, 9) == 2 && shorts.sellShort("CRM", 1, 60, 10) == 0, "no short while holding");
      shorts.sell("CRM", 2, 60, 11);
      shorts.sellShort("CRM", 4, 50, 12);
      check(shorts.heldSince("CRM") == 12, "a short is held from its sale");
      shorts.buy("CRM", 1, 40, 13);
      check(shorts.shares("CRM") == -3 && Math.abs(shorts.holdings.get("CRM").cost + 150) < 1e-6, "a part cover keeps the average");
      File shorted = File.createTempFile("stockchecker-short", ".txt");
      shorted.delete();
      Desk bear = Desk.load(shorted, Arrays.asList("CRM", "NFLX"), first);
      for (int i = 0; i < 60; i++) {
         bear.tick();
      }
      Desk.Order low = bear.setOrder("CRM", bear.market.price("CRM") * 0.9);
      check(low != null && low.buy, "holding none, a line is a buy");
      int room = bear.canSell("CRM", Integer.MAX_VALUE);
      check(bear.sell("CRM", Integer.MAX_VALUE) == room && bear.portfolio.shares("CRM") == -room, "short max shorts the room");
      check(bear.orders.isEmpty(), "shorting drops the buy lines put while holding none");
      check(bear.canSell("CRM", 1) == 0 && bear.canSell("NFLX", 1) == 0 && bear.sell("NFLX", 1) == 0, "no room past the net worth");
      check(bear.canBuy("CRM", Integer.MAX_VALUE) == room, "a buy covers what is owed");
      Desk.Order cover = bear.setOrder("CRM", bear.market.price("CRM") * 1.5);
      check(cover != null && cover.buy && cover.above, "short, a line above is a stop that covers");
      Desk back = Desk.load(shorted, Arrays.asList("CRM"), first);
      check(back.portfolio.shares("CRM") == -room && back.orders.size() == 1, "a short and its line survive a reload");
      check(bear.buy("CRM", 1) == 1 && bear.orders.size() == 1, "a part cover keeps the line");
      bear.buy("CRM", Integer.MAX_VALUE);
      check(bear.portfolio.shares("CRM") == 0 && bear.orders.isEmpty(), "covering all drops the lines, so none turns into a buy");
      shorted.delete();

      // Try again: the same day from the open, everyone back to what they held then, the market and the rivals the same.
      File tryFile = File.createTempFile("stockchecker-again", ".txt");
      tryFile.deleteOnExit();
      Desk replay = Desk.load(tryFile, Arrays.asList("CRM", "NFLX"), first);
      replay.market.minute = Market.CLOSE;
      replay.nextDay();
      check(!replay.canTryAgain() && !replay.tryAgain(), "no try again while the market is open");
      double openCash = replay.portfolio.cash;
      String halOpen = holdingsOf(replay.rivals.get(Rival.HAL).portfolio);
      while (replay.market.minute < 100) {
         replay.tick();
      }
      replay.buy("CRM", 10);
      replay.sell("NFLX", 3);
      while (!replay.market.closed()) {
         replay.tick();
      }
      double tried = Math.round(replay.portfolio.worth(replay.market) * 100) / 100.0;
      double[] triedLine = replay.portfolio.worthToday(replay.market);
      String rivalsTried = rivalTrades(replay);
      check(replay.canTryAgain() && replay.tryAgain(), "try again after the close");
      check(replay.market.day == 2 && replay.market.minute == 0 && !replay.market.closed(), "the same day, from the open");
      check(replay.portfolio.cash == openCash && replay.portfolio.trades.isEmpty() && replay.portfolio.holdings.isEmpty(), "your open is back");
      check(holdingsOf(replay.rivals.get(Rival.HAL).portfolio).equals(halOpen) && rivalTrades(replay).isEmpty(), "the rivals' open is back");
      check(replay.tries.equals(Arrays.asList(tried)) && replay.ghost.trades.size() == 2, "the try is kept as the ghost");
      check(replay.portfolio.closes.size() == 1, "a try adds no close");
      Desk reread = Desk.load(tryFile, Arrays.asList("CRM", "NFLX"), first);
      check(reread.tries.equals(replay.tries) && reread.ghost.trades.size() == 2 && reread.ghost.shares("NFLX") == -3, "tries and the ghost survive a reload");
      while (!replay.market.closed()) {
         replay.tick();
      }
      check(rivalTrades(replay).equals(rivalsTried), "the rivals trade the same on a try again");
      double[] ghostLine = replay.ghost.worthToday(replay.market);
      for (int m = 0; m <= Market.CLOSE; m++) {
         check(Math.abs(ghostLine[m] - triedLine[m]) < 0.01, "the ghost's line is the last try's at minute " + m);
      }
      Desk second = Desk.load(tryFile, Arrays.asList("CRM", "NFLX"), first);
      check(second.canTryAgain() && second.tryAgain() && second.tries.size() == 2 && second.ghost.trades.isEmpty(), "a third try after a reload");
      second.market.minute = Market.CLOSE;
      second.nextDay();
      check(second.tries.isEmpty() && second.ghost == null && second.market.day == 3, "the next day forgets the tries");
      try (java.io.Writer oldDesk = new java.io.FileWriter(tryFile)) {
         oldDesk.write("day=1\nminute=390\ncash=9000\nhold=CRM:10:1000\ntrade=100:CRM:10:100\n");
      }
      check(!Desk.load(tryFile, Arrays.asList("CRM"), first).canTryAgain(), "an old desk saved mid-day after trading cannot try again");
      tryFile.delete();

      // Money text.
      check(Money.dollars(10234.5).equals("$10,234.50"), Money.dollars(10234.5));
      check(Money.dollars(-0.004).equals("$0.00") && Money.change(-12).equals("-$12.00") && Money.change(5).equals("+$5.00"), "change");
      check(Money.percent(100, 98.75).equals("-1.25%") && Money.percent(100, 100).equals("+0.00%"), Money.percent(100, 98.75));
      check(Money.dollars(1234567.891).equals("$1,234,567.89"), Money.dollars(1234567.891));

      // Hearing the chart: the chart's bottom is the low note, its top the high one, and a hearing runs open to now.
      check(ChartEar.note(90, 90, 10) == ChartEar.LOW_NOTE && ChartEar.note(100, 90, 10) == ChartEar.HIGH_NOTE, "chart edges");
      check(ChartEar.note(95, 90, 10) == (ChartEar.LOW_NOTE + ChartEar.HIGH_NOTE) / 2, "middle of the chart");
      check(ChartEar.note(50, 90, 10) == ChartEar.LOW_NOTE && ChartEar.note(500, 90, 10) == ChartEar.HIGH_NOTE, "off the chart clamps");
      check(ChartEar.note(95, 95, 0) == (ChartEar.LOW_NOTE + ChartEar.HIGH_NOTE) / 2, "no span plays the middle");
      check(ChartEar.minuteAt(0, 200) == 0 && ChartEar.minuteAt(ChartEar.STEPS - 1, 200) == 200, "a hearing runs from the open to now");
      for (int step = 1; step < ChartEar.STEPS; step++) {
         check(ChartEar.minuteAt(step, 390) >= ChartEar.minuteAt(step - 1, 390), "the playhead only moves forward");
      }
      check(ChartEar.minuteAt(ChartEar.STEPS / 2, 0) == 0, "a hearing at the open stays on the open");

      // Hindsight: the best buy before a later sell, only up to the minute asked, and none on a day that only fell.
      double[] path = {10, 12, 9, 11, 14, 8, 12};
      check(Arrays.equals(Market.bestTrade(path, 6), new int[] {2, 4}), "best trade buys the low before the high");
      check(Arrays.equals(Market.bestTrade(path, 1), new int[] {0, 1}), "best trade so far looks only up to now");
      check(Market.bestTrade(new double[] {5, 4, 3, 3}, 3) == null, "no best trade when it never rose");
      check(Market.bestTrade(path, 0) == null, "no best trade at the open");
      for (int day = 1; day <= 50; day++) {
         for (Market.Stock stock : new Market(day, symbols, none, first).stocks()) {
            int[] best = Market.bestTrade(stock.path, Market.CLOSE);
            double most = 1;
            for (int i = 0; i <= Market.CLOSE; i++) {
               for (int j = i + 1; j <= Market.CLOSE; j++) {
                  most = Math.max(most, stock.path[j] / stock.path[i]);
               }
            }
            check(best == null ? most == 1 : best[0] < best[1] && stock.path[best[1]] / stock.path[best[0]] == most,
               "best trade matches every buy and sell pair on day " + day);
         }
      }

      // The day's charts reach a little past now (the first hour at least), never back, and the whole day by the close.
      for (int at = 0; at <= Market.CLOSE; at++) {
         int end = DeskPanel.chartEnd(at);
         check(end >= Math.min(Market.CLOSE, at + 10) && end >= 60 && end <= Market.CLOSE, "the chart reaches past now at minute " + at);
         check(at == 0 || end >= DeskPanel.chartEnd(at - 1), "the chart never shrinks at minute " + at);
      }
      check(DeskPanel.chartEnd(Market.CLOSE) == Market.CLOSE, "the whole day shows at the close");
      check(DeskPanel.timeLabel(30).equals("10 AM") && DeskPanel.timeLabel(60).equals("10:30") && DeskPanel.timeLabel(390).equals("4 PM"),
         "time labels: " + DeskPanel.timeLabel(30) + ", " + DeskPanel.timeLabel(60) + ", " + DeskPanel.timeLabel(390));

      System.out.println("DeskCheck passed");
   }

   private static String holdingsOf(Portfolio portfolio) {
      StringBuilder out = new StringBuilder();
      portfolio.holdings.forEach((symbol, holding) -> out.append(symbol).append(holding.shares).append('@').append(holding.cost).append(' '));
      return out.append(portfolio.cash).toString();
   }

   private static String rivalTrades(Desk desk) {
      StringBuilder out = new StringBuilder();
      for (Rival rival : desk.rivals) {
         for (Portfolio.Trade trade : rival.portfolio.trades) {
            out.append(rival.name).append(trade.minute).append(trade.symbol).append(trade.shares).append('@').append(trade.price).append(' ');
         }
      }
      return out.toString();
   }

   private static void check(boolean ok, String what) {
      if (!ok) {
         throw new AssertionError(what);
      }
   }
}
