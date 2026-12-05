package stockchecker;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Practice money: cash, the shares held with what they cost, today's trades and the net worth at each day's close. */
final class Portfolio {
   static final double START = 10000;

   static final class Holding {
      /** Shares held, or below 0 for shares sold short (owed). */
      int shares;
      /** What the shares held cost in all; for a short, minus what selling them brought. */
      double cost;
   }

   /** A buy (shares above 0) or sell (below 0) at a minute of today. */
   static final class Trade {
      final int minute;
      final String symbol;
      final int shares;
      final double price;

      Trade(int minute, String symbol, int shares, double price) {
         this.minute = minute;
         this.symbol = symbol;
         this.shares = shares;
         this.price = price;
      }
   }

   double cash = START;
   final Map<String, Holding> holdings = new LinkedHashMap<>();
   final List<Trade> trades = new ArrayList<>();
   /** Net worth when each finished day closed, day 1 first. */
   final List<Double> closes = new ArrayList<>();
   /** The cash and holdings as today opened, which Try again goes back to; null for a desk saved mid-day before they were kept. */
   Portfolio atOpen;

   int shares(String symbol) {
      Holding holding = holdings.get(symbol);
      return holding == null ? 0 : holding.shares;
   }

   int affordable(double price) {
      return price <= 0 ? 0 : (int) Math.floor((cash + 1e-9) / price);
   }

   /**
    * The minute today the shares of {@code symbol} held now started being held (0 when some were held at the open),
    * or -1 when none are held.
    */
   int heldSince(String symbol) {
      int held = shares(symbol);
      if (held == 0) {
         return -1;
      }
      for (int t = trades.size() - 1; t >= 0; t--) {
         Trade trade = trades.get(t);
         if (trade.symbol.equals(symbol)) {
            held -= trade.shares;
            if (held == 0) {
               return trade.minute;
            }
         }
      }
      return 0;
   }

   /**
    * Buys up to {@code want} shares, as many as the cash covers; while {@code symbol} is sold short, only buys back
    * (covers) up to the shares owed. Returns how many were bought.
    */
   int buy(String symbol, int want, double price, int minute) {
      int count = Math.min(want, affordable(price));
      int held = shares(symbol);
      if (held < 0) {
         count = Math.min(count, -held);
      }
      if (count <= 0) {
         return 0;
      }
      Holding holding = holdings.computeIfAbsent(symbol, k -> new Holding());
      cash = cents(cash - count * price);
      if (held < 0) {
         reduce(symbol, holding, count);
      } else {
         holding.shares += count;
         holding.cost += count * price;
      }
      trades.add(new Trade(minute, symbol, count, price));
      return count;
   }

   /** Sells up to {@code want} of the shares held. Returns how many were sold. */
   int sell(String symbol, int want, double price, int minute) {
      Holding holding = holdings.get(symbol);
      int count = holding == null ? 0 : Math.min(want, holding.shares);
      if (count <= 0) {
         return 0;
      }
      cash = cents(cash + count * price);
      reduce(symbol, holding, -count);
      trades.add(new Trade(minute, symbol, -count, price));
      return count;
   }

   /**
    * Sells short up to {@code want} shares of a stock not held (or already short): the money comes in now and the
    * shares are owed until bought back. Returns how many were sold.
    */
   int sellShort(String symbol, int want, double price, int minute) {
      int count = shares(symbol) > 0 ? 0 : want;
      if (count <= 0) {
         return 0;
      }
      Holding holding = holdings.computeIfAbsent(symbol, k -> new Holding());
      cash = cents(cash + count * price);
      holding.shares -= count;
      holding.cost -= count * price;
      trades.add(new Trade(minute, symbol, -count, price));
      return count;
   }

   /** Moves {@code holding} {@code count} shares toward none, taking its cost down in step; drops it at none. */
   private void reduce(String symbol, Holding holding, int count) {
      holding.cost -= holding.cost * Math.abs(count) / Math.abs(holding.shares);
      holding.shares += count;
      if (holding.shares == 0) {
         holdings.remove(symbol);
      }
   }

   /** What the shares owed on every short add up to at the market's price now. */
   double owed(Market market) {
      double total = 0;
      for (Map.Entry<String, Holding> entry : holdings.entrySet()) {
         total += Math.max(0, -entry.getValue().shares) * market.price(entry.getKey());
      }
      return total;
   }

   /** Cash plus every holding at the market's price now. */
   double worth(Market market) {
      double total = cash;
      for (Map.Entry<String, Holding> entry : holdings.entrySet()) {
         total += entry.getValue().shares * market.price(entry.getKey());
      }
      return total;
   }

   /** Net worth at every minute of today up to now, worked back from what is held now by undoing later trades. */
   double[] worthToday(Market market) {
      int now = market.minute;
      double[] worth = new double[now + 1];
      double money = cash;
      Map<String, Integer> shares = new HashMap<>();
      for (Map.Entry<String, Holding> entry : holdings.entrySet()) {
         shares.put(entry.getKey(), entry.getValue().shares);
      }
      int t = trades.size() - 1;
      for (int m = now; m >= 0; m--) {
         for (; t >= 0 && trades.get(t).minute > m; t--) {
            Trade trade = trades.get(t);
            money += trade.shares * trade.price;
            Integer had = shares.get(trade.symbol);
            shares.put(trade.symbol, (had == null ? 0 : had) - trade.shares);
         }
         double total = money;
         for (Map.Entry<String, Integer> entry : shares.entrySet()) {
            Market.Stock stock = market.stock(entry.getKey());
            if (stock != null) {
               total += entry.getValue() * stock.path[m];
            }
         }
         worth[m] = total;
      }
      return worth;
   }

   /** At the closing bell: notes the day's net worth and clears the day's trades. */
   void closeDay(Market market) {
      closes.add(cents(worth(market)));
      trades.clear();
      markOpen();
   }

   /** Back to the starting cash with nothing held. */
   void reset() {
      cash = START;
      holdings.clear();
      trades.clear();
      closes.clear();
      markOpen();
   }

   /** The cash, the holdings (each copied) and today's trades; not the closes. */
   Portfolio copy() {
      Portfolio copy = new Portfolio();
      copy.cash = cash;
      for (Map.Entry<String, Holding> entry : holdings.entrySet()) {
         Holding holding = new Holding();
         holding.shares = entry.getValue().shares;
         holding.cost = entry.getValue().cost;
         copy.holdings.put(entry.getKey(), holding);
      }
      copy.trades.addAll(trades);
      return copy;
   }

   /** Keeps what is held now as the day's open, for {@link #rewind}. */
   void markOpen() {
      atOpen = copy();
   }

   /** Back to the cash and holdings of today's open, with no trades today. False (and nothing changed) when they were not kept. */
   boolean rewind() {
      if (atOpen == null) {
         return false;
      }
      Portfolio open = atOpen.copy();
      cash = open.cash;
      holdings.clear();
      holdings.putAll(open.holdings);
      trades.clear();
      return true;
   }

   /**
    * Every sale of shares held and every cover of a short in {@code symbol} today, as {from, to, paid, shares, gain,
    * flat}: the minute the position began (0 for one held at the open), the minute of the trade, the average price paid
    * (or shorted at) then, the shares traded (below 0 for a sale), what they made on that price, and 1 when it left
    * none held (0 for part of a position). Worked forward from the open, so none for a desk that did not keep it.
    */
   List<double[]> trips(String symbol) {
      List<double[]> trips = new ArrayList<>();
      if (atOpen == null) {
         return trips;
      }
      Holding open = atOpen.holdings.get(symbol);
      int held = open == null ? 0 : open.shares;
      double cost = open == null ? 0 : open.cost;
      int from = 0;
      for (Trade trade : trades) {
         if (!trade.symbol.equals(symbol)) {
            continue;
         }
         if (held == 0 || (held > 0) == (trade.shares > 0)) {
            from = held == 0 ? trade.minute : from;
            held += trade.shares;
            cost += trade.shares * trade.price;
         } else {
            double paid = cost / held;
            trips.add(new double[] {from, trade.minute, paid, trade.shares, cents(-trade.shares * (trade.price - paid)),
               held + trade.shares == 0 ? 1 : 0});
            cost -= cost * Math.abs(trade.shares) / Math.abs(held);
            held += trade.shares;
         }
      }
      return trips;
   }

   /** Net worth when today opened: the last close, or the starting cash. */
   double openingWorth() {
      return closes.isEmpty() ? START : closes.get(closes.size() - 1);
   }

   private static double cents(double value) {
      return Math.round(value * 100) / 100.0;
   }
}
