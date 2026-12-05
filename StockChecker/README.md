# StockChecker

Originally an editable list of ticker symbols with a price label beside each, refreshed from the Yahoo Finance CSV API. That API has since been retired, so the app is now a practice trading desk: $10,000 of play money in a simulated market whose first day opens at the last real quotes the app saved (`stockCheck.csv`, dated 5/13/2016). Recovered from the git history of github.com/Nate314/site (`assets/javaApplications`).

## Controls / usage

- **Tickers** (top): the watch list, comma or space separated, seeded from `myStocks.txt` (`crm,lmt,tsn,nflx,swk`). **Enter** or **Watch** applies it and saves it back to `myStocks.txt`. Up to 8 tickers. A stock you still hold stays on the desk ("held, off list") until it is sold.
- **COLOR!**: a random dark background with a bright accent of the opposite hue, in the spirit of the original's random colors.
- **Header**: the day, the market clock (9:30 AM to 4:00 PM), OPEN/PAUSED/CLOSED, the speed buttons, cash, today's change and net worth.
  - **Pause** (Space toggles), **Play** (P, a trading day in about 2.5 minutes) and **Fast** (F, about 30 seconds).
  - **Skip** (J, under the chart beside Compare; the key works on every tab): runs the market on to the next minute that matters and pauses there (see Skip ahead).
  - **Trail** (G, under the chart left of Skip): a stop behind what you hold of the picked stock that follows the price (see Trailing stops).
- **Watch list** (left): each stock's price, change since the open, shares held and a sparkline of the day so far. Click a row, or use **Up**/**Down**, to pick it.
- **Chart** (right): the picked stock's day so far, with the open as a dashed line, price and time axes, and a green or red marker at each of your buys and sells.
- **The charts follow the day**: the chart, the watch list's sparklines and the Race tab's lines span the day so far and a fifth more (at least the first hour, so 9:30 to 10:30 at the opening bell), growing until they show the whole day from about 2:45 PM. So the line fills the chart from the first minute instead of a sliver at its left edge. The time lines fall on the quarter, half or whole hours, or every two hours, whichever keeps them apart. Compare, Hindsight and Hear have a row of their own along the chart card's foot, under the time labels, so they never cover one. With a short watch list the rows grow to fill the column (up to 60 px), with longer sparklines.
- **Buy 1** (B), **Buy 10** (V), **Buy max** (M), **Sell 1** (S), **Sell 10** (D), **Sell all** (A): trade the picked stock at the current price, with no fees. You can only spend the cash you have. While you hold none of it, the sell buttons sell short and the buys cover a short (see Selling short). The line under the chart shows your position (shares, average cost, gain or loss) or how many shares your cash buys.
- Each trade button says under its name what it would do right now: the cost or the money back ("$763.20"), how many shares Buy max and Sell all would trade ("131 shares"), "only 3" when the cash or the shares held cover fewer, or "no cash" and "none held", faded, when it would trade nothing. Pointing at one spells it out on the line under the chart: "Buys 10 CRM for $763.20, leaving $9,236.80 cash." or, for a sale, the gain or loss on what those shares cost ("Sells 10 CRM for $790.00: +$26.80 (+3.51%) on what you paid."). After a trade that line says what it came to in all.
- **The desk moves like a live board**: when a price in the watch list changes, it lights up green or red for a moment. A trade flies to its stock as a chip ("+10 CRM" in green for a buy, "-10 CRM" in red for a sale) from the button pressed, or from the chart when an order line fills, and the stock's row glows as it lands. The cash and net worth roll to their new figures over about a second, the cash red while it is spent and green while a sale pays it back. While the market runs, a ring spreads from the price on the chart once a second. With reduced motion the chip and the ring do not show and the figures change at once; the row still glows.
- **Your stake on the chart**: while you hold the picked stock, the chart draws a dashed line at what you paid a share on average ("You paid $75.90", kept in view like an order line) and, from the minute you bought (the open, for shares held overnight), shades the gap between the price and that line, green where the price is above it and red where it is below; the plain fill under the line before then is dimmer. At the price now, a dotted line runs to a tag on the price scale with what your shares have made or lost so far ("+$17.40"), in the small font when it is long. The desk's screen reader name says it too ("you hold 10, +$17.40 on what you paid").
- **What each sale made**: every sale today (and every cover of a short) gets a dashed line on the chart, green for a gain and red for a loss, from where its stake began at what you paid to the sale's marker, and a tag by the marker with what it made ("+$26.80", on the average paid, as the line under the chart says at the sale). A stake you have closed stays shaded, fainter, over the minutes you held it, so the chart keeps the story of the day's trades after the live stake shading is gone. A tag that would cover an earlier one is left out (its line still shows). The screen reader name adds "2 sales of it today made +$41.20". Shares held overnight count from the open at what they cost; a desk saved mid-day by a version that did not keep its open shows none.
- **Chart** / **Days** / **Race** (tabs at the top right of the chart, C, W and R; R toggles): the Days tab shows the picked stock day by day (see below), the Race tab how you are doing against four computer traders (see below).
- **Header rank**: "2nd of 5" beside your net worth is your place among you and the four rivals by net worth.
- **News** (bottom): the latest headline about the market or a stock on the desk. A headline comes with a push of 0.6% to 2.2% in that direction over the next 15 to 45 minutes. Under it, a ticker tape of every stock on the desk.
- **Closing bell**: at 4:00 PM a bell rings (tubular bells on the MIDI synthesizer) and the chart gives way to the day's results: net worth, the change today and since day 1, the best and worst stock, and a bar chart of net worth at every close so far (the last 14). **Next day** (Enter or N) opens the next day, **Try again** (T) plays the same day again from 9:30 (see below). **Start over** (X, press twice) goes back to day 1 with $10,000.
- The desk is saved in `~/.stockchecker-desk.txt` (on trades, speed changes, every 15 market minutes and at the close), so it carries on from the same minute next time. The rivals are saved there too (`rival=`, `rhold=`, `rtrade=` and `rclose=` lines), and so are the Days tab's candles (`bar=` lines).

## Skip ahead

Most minutes of a day are a slow drift, and the ones that call for a decision are few. **Skip** (J) runs the market on at once to the next of them and pauses there, so a day can be played as a handful of decisions instead of watched minute by minute:

- a headline about the market or a stock on the desk ("Skipped 47 min: CRM climbs on heavy volume. J skips on."),
- the minute before a stock on the desk reports ("CRM reports next minute."), so there is still a minute to hold, sell, short or put a line on each side, and the report itself on the next skip,
- one of your order lines filling (the fill's own note, after "Skipped 12 min."),
- or the closing bell, when nothing else comes first.

Everything that happens in the skipped minutes happens as if they had been played: lines fill, the rivals trade, the bells ring and the desk is saved, so a skipped day ends the same as a played one. Play (P) or Space carries on at the old pace. A day of five stocks takes about half a dozen skips.

## Try again

The market is worked out from the day number, so a day can be played again move for move: at the closing bell, **Try again** (T, between Next day and Start over) goes back to 9:30 of the same day, with the cash and shares you had at the open, and you get to see whether a second go beats the first.

- Everyone goes back to the open: you, and the four rivals, who make the same trades again since their rules see the same prices. Order lines are cleared. No close is noted, so the bars of every close and the Days candles count the day once.
- Your last try plays alongside as a ghost: on the Chart tab its trades in the picked stock show as hollow markers as the day reaches them, so you can see where you bought and sold last time, and on the Race tab its net worth is a dashed white line, labelled "Try 1" (or the try's number), up to now.
- At the next closing bell, the line under the race result says how this try did against your best earlier one: "Try 2: +$41.20, best yet (was -$32.40)" or "Try 2: -$5.00; your best try made +$12.00". It takes the place of the best and worst stock while the day has been tried more than once.
- Try again as often as you like; Next day (or Start over) forgets the tries. The desk file keeps them: each try's close as a `try=` line, the last try as `gcash=`, `ghold=` and `gtrade=` lines, and what everyone held at the open as `ocash=` and `ohold=` lines (`rocash=` and `rohold=` for the rivals). A desk saved by an older version in the middle of a day it had already traded in cannot try that day again; the next day can.
- The screen reader name says "Try 2 of this day" while a day is replayed.

## Selling short

A falling stock is something to trade too, not only to sit out. While you hold none of the picked stock, the three sell buttons become **Short 1**, **Short 10** and **Short max** (the same keys, S, D and A): they sell shares you do not own, so the money comes in now and you owe the shares, and you gain what the price falls before you buy them back.

- While you are short, the three buy buttons become **Cover 1**, **Cover 10** and **Cover all** (B, V and M): they buy back what you owe, never more, so a buy never turns a short into a holding in one press, as a sale never turns a holding into a short. Covering needs the cash, like any buy.
- All the shares you owe, at today's prices, may be worth up to your net worth: Short max shorts what that leaves room for, and a short button says "no room" when there is none. A short counts against your net worth at the price now, so a rise costs you and a fall pays.
- The line under the chart says it: "You are short 10 CRM, sold at $76.37 a share on average." and "Owe $741.20 to buy back: +$22.50 (+2.95%)." Pointing at Short 10 says "Shorts 10 CRM for $763.70: you owe the shares and gain if CRM falls.", and at Cover 10 what covering would make or lose on what you shorted.
- On the chart, a dashed line at what you shorted at ("You shorted at $76.37"), and from the minute you shorted the gap between the price and that line is shaded green where the price is under it and red where it is over it; the tag on the price scale is what the short has made or lost so far. The watch list says "10 short", the Days tab draws the same line, and the screen reader name says "you are short 10".
- Order lines work on a short as on a holding, the other way up: a line is a buy that covers every share owed, so a line above the price is a stop and a line below it a target ("Cover all if CRM rises to $80.00"). Shorting a stock you had a buy line on drops that line, and covering the last share drops the stock's lines, so a line never does something other than what it said when it was put.
- A short can be kept overnight; it opens at the next day's price, gap and all. It is saved in the desk file as a `hold=` line with fewer than no shares. The rivals do not sell short.

## Order lines

You do not have to watch every minute: draw a line on the chart and the desk trades when the price gets there.

- **Click the chart** at a price to put a line there. While you hold none of the stock, a line is a buy: below the price it buys the dip, above it buys the breakout. While you hold some, a line is a sell: below the price it is a stop, above it a target. Pointing at the chart previews the line and what it would do ("Click: Buy max if CRM falls to $76.14").
- Each stock has at most one line above the price and one below; a new click on that side moves it. Click a line (or point within 5 px of it) to cancel it.
- **Drag a line to move it**: press on a line and slide, with a mouse or a finger, and the line follows, with a tag saying what it would do where it is ("Let go: Sell all if CRM rises to $193.81: +$114.00"); let go and it is put there, on whichever side of the price that is (it replaces a line already on that side). Let go within 0.1% of the price and the line stays where it was. A press that does not land on a line still only reads the chart.
- **What a line would come to**: each line's tag ends with what it would make if it filled right at the line: for a sell line or a cover, the gain or loss on what you paid or shorted at ("Sell all if CRM rises to $192.76: +$93.00"), for a buy line how many shares your cash buys there ("Buy max if CRM falls to $75.00: 131 shares"). The preview under the pointer and the note when a line is put say it too. A fast move can fill a line past its price, so the figure is what the line asks for, not a promise. **-** puts the line below the price 1% under it (or moves it 1% further down), **=** does the same above, and **O** cancels the picked stock's lines.
- A buy line spends all the cash it can and a sell line sells every share held, at the price of the first minute that reaches the line (so a fast drop can fill under a buy line or a stop). The bell rings twice, the line under the chart says what was traded, and the stock's other line is cancelled, so a stop and a target work as a pair.
- Lines are green for a buy and red for a sell, each with a tag saying what it does, and the chart's scale stretches to keep them in view. Selling every share by hand drops the stock's sell lines, a stock that leaves the desk takes its lines with it, and lines last only the day: they are gone at the next open. They are saved in the desk file as `order=` lines.

## Trailing stops

A stop at a fixed price guards what you paid, but not what a stock has made since. **Trail** (G) puts a stop that keeps up: 1% under the price while you hold the picked stock (1% over it while you are short), and each minute the stock makes a new high it moves up to stay 1% under it. It never moves back down, so when the run turns, it sells all near the top instead of near where you bought. It is the rule Mo sells by (he trails by 0.6%), on your own shares.

- The line's tag says how far it trails ("Trail 1%: Sell all if CRM falls to $190.07: +$12.40"), and behind it the chart draws its staircase: every step it has taken up since it began to trail, in its line's color. While the line under the chart is about the trailing stop, it names the price the stop has climbed to, minute by minute.
- On a short it is a cover line above the price that steps down with each new low.
- With a stop already under a holding, Trail makes that one trail, at its own distance from the price. Drag a trailing line nearer or further and it trails from there. G again leaves it where it is, as a plain stop; the button is lit while the picked stock's stop trails.
- It fills like any stop (a fast drop can sell under it) and cancels the stock's other line. With nothing held, Trail says to buy or short first. It is saved with the order lines (an `order=` line with the distance after the price); the staircase starts over after a reload.
- The screen reader name says the trailing stop for the picked stock.

## Report days

Most moves on the desk are a slow drift; a report is the opposite. About one stock in four reports on a given day, at a time known from the opening bell, and at that minute its price jumps 3% to 7%, up or down. Nothing on the desk says which way, so the time to decide is before it: hold through it, sell first, sell short, or put an order line on each side and let the desk catch the move.

- The watch list shows the time in a small amber pill after the symbol ("2:15PM") until it reports, and while there is no news yet the news line names the stocks reporting today and when.
- On the chart, an amber tag along the top counts down: "Reports at 2:15 PM, in 25 min". Once the chart reaches that minute, a dotted amber line marks it.
- At the minute, the price jumps in one step, a headline says so ("CRM sinks on its report"), with its news arrow on the chart like any other, and the line under the chart says what it came to ("2:15 PM: CRM sinks on its report," then the change from the minute before). Nell treats it as news, like any headline about a stock on the list.
- The report's time, direction and size come from the day number and the symbol on a seed of their own, so a day still replays the same (Try again included), and a day's prices before the report are what they were before reports came in. A desk saved later in a day than its report finds that stock's prices since the report changed.
- The screen reader name says it for the picked stock: "Reports at 2:15 PM, in 25 min: a 3% to 7% jump, up or down."

## Reading the chart

The chart says why a stock moved and what it cost at any minute, not only where it is now.

- **News on the chart**: every headline that moved the picked stock so far today, its own or the whole market's ("Stocks slide across the board"), puts a small arrow at the foot of the chart at its minute (green pointing up, red pointing down) and shades the minutes it has pushed the price so far, in the same color. So a climb that starts at a green arrow was the news, and a red band over a green one shows the market dragging a stock down against its own good news. The band grows only up to now, so it does not give away how long the push will last.
- **Point at the chart** to read it: a line down the chart at the minute under the pointer, a dot on the price, and a tag along the top with the time, the price and the change since the open ("12:49 PM  $79.99  -1.00%"). Within 4 minutes of a news arrow it jumps to it and the tag reads the headline instead ("10:43 AM  CRM climbs on heavy volume"). Clicking still puts an order line, as before.

## Hear the chart

The chart can be listened to as well as looked at, so you can follow a stock without watching it, or without seeing the screen at all.

- **Hear** (H, at the chart's bottom right corner) plays the picked stock's day so far, from the open to now, in about three seconds: one note at a time, higher for a higher price on the chart's own scale (the bottom of the chart is C3, the top C6), so the tune rises and falls with the line. A chime sounds at each of your trades in it, high for a buy and low for a sell. A playhead runs across the chart with the time and price it is playing. H again stops it, as does picking another stock, the Race tab or the closing bell.
- **L** listens live: while the market runs, a short note each market minute for the picked stock's price, on the same scale. L again stops.
- For screen readers, the desk's accessible name says the day, the time, whether the market is open, the picked stock's price and change, the shares you hold, your net worth and your place, and that H and L listen.
- An order line's tag slides right past any trade marker it would cover, such as a rival's dot at 9:30 at the chart's left edge.

## Compare

One stock's chart says how it moved, not whether it moved more than the others. **Compare** (K, left of Hindsight under the chart) draws every stock on the desk on the picked stock's chart, all from the same open, so the one pulling ahead and the one lagging show at a glance.

- Each other stock is a thin line in its own color (one per place on the watch list), drawn on the picked stock's scale so that the same change from the open is the same height: a stock up 1% sits where the picked one would be at +1%. The price scale reads in percent from the open while Compare is on, and stretches to keep every line in view.
- At the price now each line ends in a tag with its symbol and change ("TSN +0.63%"), the picked stock's in its green or red; the tags stack so none covers another.
- Turning it on says which stock leads and which trails ("Compare: TSN +0.63% leads, LMT -0.15% trails."), and while that line shows it follows the clock, minute by minute. Pointing at the chart, or sliding a finger along it, reads every stock's change at that minute, best first, instead of the one price.
- K again hides it. It shows on the Chart tab while the market is open, and the desk's screen reader name lists the changes, best first, while it is on.

## Hindsight

Every chart is easy to trade after the fact. **Hindsight** (I, beside Hear under the chart) shows it: the best single buy and later sell of the picked stock from the open to now, so you can see what the day offered and how close your own trades came.

- On the Chart tab, a gold ring at the buy and at the sell, a dashed line between them and the price span between them shaded, with a tag at the chart's bottom left: "Hindsight: 10:21 AM $75.67 to 12:14 PM $76.76, +1.44%". It follows the market as it runs, so a new low or high moves it. "No rise to catch yet" while the stock has only fallen since the open.
- Turning it on says what that trade would have made with all your money in it (your net worth at the open). I again hides it.
- At the closing bell, the results show the day's best trade of all the stocks on the desk: "In hindsight, NFLX's best trade today: buy at 10:28 AM for $147.14, sell at 3:58 PM for $152.67, +3.76%, about +$375.83 with all your money in it."
- While it is on, the desk's screen reader name says the same for the picked stock.

## Days

The Chart tab shows one day; the **Days** tab (W) shows the picked stock across the days you have played, so you can see whether a dip today is part of a slide or a blip in a climb.

- One candle per day, oldest at the left, today's at the right, outlined and still moving while the market is open: the body runs from the day's open to its close (green when it closed higher, red when lower) and the thin wick from its low to its high. Up to 20 days show (today and the 19 before it), labelled D1, D2 and so on underneath (every other day when they would not fit).
- Beside the price, the change from the open of the first day shown to now ("+4.15% since day 1"; just today's change while today is the only day).
- While you hold the stock, a dashed line marks your average cost ("You paid $79.66 a share"), so you can see at a glance how far the price has run from it.
- Point at a candle for that day's change, open, high, low and close (for today: "Today so far", and the price now). The Days tab takes no clicks; order lines are put on the Chart tab.
- It works after the closing bell too, with the finished day as the last candle. The screen reader name of the desk adds the change shown while the tab is open.
- Each closing bell keeps every stock on the desk's candle in the desk file, as `bar=` lines (the last 19 per stock). The candles start with the first close after this change: a desk saved before it shows only the days closed since. Start over clears them. A stock that was off the desk for some days simply has no candles for them, so its D labels skip.

## The rivals

Four computer traders start with $10,000 each and trade the same market, the same minutes, at the same prices as you. Each follows one plain rule, decided only from the prices and headlines up to that minute, so their trades are the same for everybody and the rule is all there is to beat:

- **Hal** (holds): at the first minute of each day (and whenever he holds nothing, as when he joins), sells any stock that has left your watch list and splits his cash evenly over the listed stocks he does not hold yet; then he holds. He is the "just buy the list" benchmark.
- **Mo** (momentum): every 10 minutes from 10:00 AM, buys as much as he can of the stock up most over the last half hour, if it is up at least 0.4% and he has not sold it in the last half hour; sells when it falls 0.6% below its high since he bought.
- **Val** (bargains): every 5 minutes from 9:50 AM, buys as much as she can of the stock down most since the open, if it is down at least 1.2% and she has not sold it in the last half hour; sells when it is back at its open, or when it falls 1.5% below what she paid.
- **Nell** (news): 10 minutes after a good headline about a stock on the list, buys as much as she can of it; sells 30 minutes after buying, or at once on a bad headline about it.

Mo, Val and Nell hold one stock at a time, buy nothing new after 3:30 PM and sell what they hold at 3:59 PM, so only Hal holds overnight.

- **Race** tab, while the market is open: everyone's net worth today as a line (change since the open, you in white and thicker), the order today with each trader's style, and the latest rival trade. Point at a name to read that trader's rule.
- **Chart** tab: the rivals' trades in the picked stock show on its chart as a dot with their initial in their color (Hal blue, Mo orange, Val purple, Nell pink), filled for a buy and a ring for a sell.
- At the closing bell, the results say where you came in today's race and who won it, and the Race tab becomes the standings: all five by net worth, with today's change, the change since day 1 and each rule.
- **Start over** starts the rivals over with you. A desk saved before the rivals existed gives them $10,000 each on the day it is on.
- The window's content is 720 x 476 px and it is not resizable. No command-line arguments.

## On a phone

In the browser, a phone gets a desk the size of its own screen (the screen under the ticker bar), so nothing is shrunk to fit and no bars are left beside it. The size is chosen when the app starts (`DeskPanel.sizeFor`).

- **By touch**: slide a finger along the chart to read it, the same tag a mouse gets by pointing (the time, the price and the change, or the headline at a news arrow). An order line is put, or cancelled, only by a tap: a press lifted within 6 px of where it landed. A slide puts none, so reading the chart cannot trade by accident. This holds for a mouse too: a click still puts a line, a drag only reads. A tap on a rival's name in the Race tab shows their rule, and a tap on a candle in the Days tab its prices. While a press slides, no order line is previewed. On a phone the hint on an empty chart says "Slide to read, tap to set a buy or sell line", and the tags and notes say Tap where the wide desk says Click.

### On its side

On a screen 600 px or wider with less than 440 px under the ticker bar (a phone on its side) the desk keeps its two columns at the screen's width (720 to 960 px) and height (300 px at least), where it used to be the 720 x 440 desk shrunk to about three quarters with bars beside it:

- The six trade buttons form a column down the right edge, buys over sells, under the right thumb, each 84 px wide.
- The chart card fills the room between the watch list and the buttons; the two lines about your position sit under it in the small font.
- The latest headline shares its line with the note "Simulated prices, not real quotes."; the ticker tape runs along the bottom edge.
- At the closing bell the results card is short and wide: the figures in its left half, the bars of every close and the day's best trade in hindsight in its right. The standings give each trader one line. The Race tab's order leaves out each trader's style.

### Held upright

On a screen narrower than 600 px (a phone held upright) the desk is laid out in one column as wide as the screen (360 px at least) and as tall (680 px at least); a taller screen gives the chart the extra height:

- The header takes two rows: the day, the clock and OPEN/PAUSED/CLOSED with your net worth on the first; Pause, Play and Fast with your place, today's change and your cash on the second.
- The chart card goes across the whole width, with its Chart, Days and Race tabs and the row of Compare, Hindsight and Hear under the time labels, and the title shows just the percent change when the whole line does not fit.
- The two lines about your position, then the trade buttons in two rows of three, buys over sells, each a third of the width (112 x 40 px on a 360 px screen).
- The watch list comes under the buttons, each row as wide as the screen with a longer sparkline; then the news, the ticker tape and a shorter note that the prices are simulated.
- At the closing bell the results card covers the chart and the buttons: "Since day 1" and the day's best trade in hindsight get lines of their own.
- The ticker box at the top is shorter. The layout is chosen when the app starts, so turning the phone does not switch it.

## The simulated market

- Each stock's whole day is a random walk worked out from the day number and its symbol, so a day replays the same after a reload, does not depend on which other stocks are on the desk, and is the same for everybody.
- Each stock has a daily volatility of 0.8% to 2% (from its symbol). The stocks share a market-wide move, and most days have one market-wide swing ("Stocks rally across the board").
- Day 1 opens at the price in `stockCheck.csv` for a symbol it has (CRM, LMT, TSN, NFLX, SWK), or a made-up steady price between $10 and $300 for any other. Each later day opens at the previous close plus an overnight gap of about 1%.
- The prices are not real and say nothing about the real companies; the desk says so along its bottom edge.

## Code layout

- `src/stockchecker/Main.java`: entry point; opens the `Window`.
- `src/stockchecker/Window.java`: the window: the ticker field, Watch and COLOR! across the top, the `DeskPanel` under them; reads `myStocks.txt` and the first prices from `stockCheck.csv`.
- `src/stockchecker/DeskPanel.java`: draws the desk and handles its clicks and keys; runs the market clock on a Swing timer.
- `src/stockchecker/Desk.java`: the watch list, today's market, the portfolio and the speed, and the `~/.stockchecker-desk.txt` file.
- `src/stockchecker/Market.java`: one simulated day of prices and headlines.
- `src/stockchecker/Portfolio.java`: cash, holdings with their cost, today's trades, the net worth at each close and through today (worked back from the trades).
- `src/stockchecker/Rival.java`: the four computer traders and their rules.
- `src/stockchecker/Money.java`: dollar and percent text.
- `src/stockchecker/Bell.java`: the opening and closing bell, and the one MIDI synthesizer the desk opens (none while `Bell.silent` is set, as LayoutCheck sets it).
- `src/stockchecker/ChartEar.java`: hearing the chart (Hear and listening live).
- `src/stockchecker/StockChecker.java`: from the original app: builds the retired Yahoo URL and downloads it to `stockCheck.csv` (no longer called), and looks up a symbol's price in the CSV rows (used for day 1).
- `src/stockchecker/WebpageDownloader.java`, `CSVReader.java`, `TextReader.java`: from the original app: copy a URL into a file, read a CSV into rows, read a `.txt` file.

## Running

From the repo root: `./run.ps1 old StockChecker` (or `./run.ps1 old StockChecker -Build` to build a jar).

The working directory must be `StockChecker/`, since `myStocks.txt` and `stockCheck.csv` are opened by relative path. If `myStocks.txt` is missing or empty, the desk watches the original five tickers. If `stockCheck.csv` is missing, every symbol starts at a made-up price.

## Self-check

`test/stockchecker/StockCheckerCheck.java` checks CSV parsing, symbol lookup and the quote URL. `test/stockchecker/DeskCheck.java` checks the market (replays the same, stays positive, news in time order and only about the stocks shown, each headline pushing for 15 to 45 minutes, or 30 to 60 for the market, and moving its stock its way on average), buying and selling, selling short (the money in, the average, a short counted against net worth, covering no more than owed, no short while holding, the room the net worth leaves, the lines dropped on shorting and on covering all, a short and its line across a reload), since when a stake has been held (from its first buy, through a part sale, from the buy after selling out, from the open for shares held overnight), the desk file across a reload and a close, Start over, the rivals (the same trades on two desks, never on credit, day traders out by the close, Hal holding the list and selling what left it, the same day's end after a mid-day reload, an old desk without them), Try again (the same day from the open, your and the rivals' open restored, the rivals trading the same on the replay, the try kept as a ghost whose net worth line is the last try's, across a reload, forgotten by the next day, not offered to an old desk saved mid-day after trading), the Days candles (kept at each close and across a reload, the wick spanning the body, the last 19 kept, cleared by Start over), the money text, what a trade would buy or sell matching what it then does (and nothing after the close), how far the day's charts reach (past now, never back, the whole day at the close) and their time labels, Hindsight's best trade (the low before the high, only up to now, none on a day that only fell, and the same as trying every buy and sell pair over 50 days) and the notes Hear plays (the chart's bottom and top, clamping, the playhead running from the open to now), trailing stops (none with nothing held, 1% under the high since put and never back down, reloaded trailing, selling all at or under the line, stepping up on the way, and over a short falling with the low), what each sale or cover made (from where its stake began, on the average paid, a part sale and the rest, a short's cover) and the reports (about one stock in four a day, 10:30 AM to 2:30 PM on a quarter hour, a 3% to 7% jump the headline's way that minute). `test/stockchecker/LayoutCheck.java` checks the layouts (wide, upright phone at 360 x 680, 390 x 740 and 430 x 860, a phone on its side at 800 x 330, 720 x 300 and 932 x 394): the size chosen for a screen, the desk's size, that Compare keeps every stock's line on the chart's scale, and that every button showing lies inside the desk with no two overlapping, with the market open, before a report, on the Race tab, in the standings and at the close, and again after Try again with the ghost drawn, and that each paints, that a trade flies to its row and lands while the shown cash rolls to the real figure, that a slide along the chart puts no order line where a tap puts one, that Skip stops at the first headline, minute before a report or line filling and nowhere sooner, pauses there and runs a whole day in a few skips, and that a press on a line that slides leaves the line in place while it is dragged, then moves it to where it is let go, with the sell line's tag saying what selling there makes, and that Trail puts nothing with nothing held, a trailing stop under a holding, and leaves it put when pressed again. With a folder as its argument it saves a picture of each desk there. From `StockChecker/`:

```
javac -d ../out/check/StockChecker src/stockchecker/*.java test/stockchecker/*.java
java -ea -cp ../out/check/StockChecker stockchecker.StockCheckerCheck
java -ea -cp ../out/check/StockChecker stockchecker.DeskCheck
java -ea -cp ../out/check/StockChecker stockchecker.LayoutCheck
```
