package clock;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.event.KeyEvent;

/**
 * The original clock: an analog face with a red second hand, or the day, date and time as text. A button in the corner
 * turns on the Westminster quarters; each bell they strike sends a ripple across the analog face. The analog face has a
 * fourth, brass hand, as a wind-up alarm clock does: drag its knob to set the alarm, which the other corner's button
 * turns on and off.
 */
final class ClockFace implements Tab {
   static final Color BRASS = new Color(200, 140, 20);
   /** The alarm hand while the alarm is off. */
   private static final Color UNSET = new Color(205, 205, 205);
   private final Main clock;
   private final FlipFace flip = new FlipFace();
   private final DigitalFace digital = new DigitalFace();
   private Rectangle chimesBox;
   private Rectangle alarmBox;
   /** The analog face's middle and the alarm knob, for dragging it; knobRadius is 0 on the digital face. */
   private int centerX;
   private int centerY;
   private int knobX;
   private int knobY;
   private int knobRadius;
   /** Whether the last paint had room for the dial and the figures at once. */
   private boolean both;
   /** The window's sky through the night before the alarm: night blue, then dawn's purple, red, orange and gold. */
   private static final Color[] SKY = {new Color(10, 14, 40), new Color(70, 30, 90), new Color(210, 70, 50),
         new Color(250, 150, 50), new Color(255, 220, 140)};
   /** How dark the night lies over the window, as an alpha. */
   static final int NIGHT_DIM = 170;
   /** A tap in the night lights the clock up for this long. */
   static final long LIT = Countdown.MINUTE;
   private long litUntil;

   ClockFace(Main clock) {
      this.clock = clock;
   }

   @Override
   public String label(long now) {
      return "Clock";
   }

   @Override
   public String hint() {
      if (this.clock.state.alarm.isRinging()) {
         return "Space or click: snooze 9 min   A or Stop: stop until tomorrow";
      }
      ClockState state = this.clock.state;
      long now = System.currentTimeMillis();
      if (this.dim(now) > 0) {
         long at = state.alarm.nextAt(now);
         return (at - now > Alarm.DAWN ? "Dimmed for the night, sunrise from " + Ui.wallTime(at - Alarm.DAWN, state.twentyFour)
               : "Sunrise until the alarm") + ": tap to light it up";
      }
      // On the LED figures the weekdays are the alarm's days, to tap; elsewhere D steps through them.
      String days = (this.both || !state.analog) && !state.flip ? "   Tap a day: alarm days" : "   D: alarm days";
      return (this.both ? "Drag knob: alarm" + days + "   Click: " + (state.flip ? "LED clock" : "flip clock")
            : state.analog ? "Drag knob: alarm" + days + "   Click: digital" : "Up/Down: alarm" + days + "   Click: " + (state.flip ? "analog" : "flip clock"))
            + "   Right click: 12/24 h   B: chimes";
   }

   @Override
   public void paint(Graphics2D g2, Rectangle area, long now) {
      int margin = Math.min(area.width, area.height) / 50;
      int boxHeight = Math.max(20, Math.min(30, area.height / 12));
      this.chimesBox = new Rectangle(area.x, area.y, Math.min(area.width / 3, boxHeight * 4), boxHeight);
      this.alarmBox = new Rectangle(area.x + area.width - this.chimesBox.width, area.y, this.chimesBox.width, boxHeight);
      this.knobRadius = 0;
      this.digital.days = null;
      Alarm alarm = this.clock.state.alarm;
      // Ringing, the clock shakes on its feet like a bell-topped alarm clock, unless the browser page asks for less motion.
      int shake = alarm.isRinging() && !Boolean.TRUE.equals(Toolkit.getDefaultToolkit().getDesktopProperty("oldjava.reducedMotion")) ? (int)Math.round(Math.sin(now / 18.0) * Math.max(2, margin * 0.8)) : 0;
      g2.translate(shake, 0);
      // With room for two faces (a phone, upright or on its side) the dial keeps a square at the top or left and the
      // figures have the rest, so the time reads both ways at once.
      Rectangle dial = dialBox(area);
      this.both = dial != area;
      Rectangle figures = !this.both ? new Rectangle(area.x, area.y + boxHeight, area.width, area.height - boxHeight)
            : dial.width < area.width ? new Rectangle(area.x + dial.width, area.y + boxHeight, area.width - dial.width, area.height - boxHeight)
            : new Rectangle(area.x, area.y + dial.height, area.width, area.height - dial.height);
      String alarmLine = alarm.isOn() && !this.both ? this.alarmWhen(alarm, now) : null;
      if (this.both && this.clock.state.flip) {
         this.flip.paint(g2, figures, this.clock, null, now);
      } else if (this.both) {
         this.digital.paint(g2, figures, this.clock, null, now);
      }
      if (this.both || this.clock.state.analog) {
         g2.setStroke(new BasicStroke((float)margin));
         int diameter = Math.min(dial.width, dial.height) - (margin << 1);
         int radius = diameter / 2;
         int left = dial.x + (dial.width - diameter) / 2;
         int top = dial.y + (dial.height - diameter) / 2;
         int centerX = left + radius;
         int centerY = top + radius;
         double seconds = this.clock.seconds + this.clock.milliseconds / 1000.0;
         double minutes = this.clock.minutes + seconds / 60.0;
         double hours = this.clock.hours % 12 + minutes / 60.0;
         Ui.face(g2, centerX, centerY, radius);
         // A focus session or break under way shows on the face: a band round the rim from now to when it ends.
         Focus focus = this.clock.state.focus;
         if (focus.isRunning()) {
            g2.setColor(focus.onBreak() ? FocusView.BREAK : Ui.WEDGE);
            Ui.band(g2, centerX, centerY, radius, radius * 88 / 100, minutes / 60.0, focus.remaining(now) / (60.0 * Countdown.MINUTE));
         }
         // The bell just struck: a brass ring running in from the rim and fading, further and bolder for the hour bell.
         Chime bells = this.clock.bells;
         long since = now - bells.struckAt;
         if (bells.isRinging() && since >= 0 && since < 1000) {
            float fade = 1 - since / 1000f;
            boolean hour = bells.struck == Westminster.HOUR_BELL;
            int ring = radius - margin * 2 - (int)(radius * (hour ? 0.6 : 0.3) * since / 1000);
            g2.setColor(new Color(mix(BRASS.getRed(), fade), mix(BRASS.getGreen(), fade), mix(BRASS.getBlue(), fade)));
            g2.setStroke(new BasicStroke(margin * (hour ? 2.5f : 1.2f)));
            g2.drawOval(centerX - ring, centerY - ring, ring * 2, ring * 2);
            g2.setStroke(new BasicStroke((float)margin));
         }
         Ui.rim(g2, centerX, centerY, radius, margin * 2);
         paintDial(g2, centerX, centerY, radius, margin);
         this.paintAlarm(g2, alarm, centerX, centerY, radius, margin, now);
         // The hands stand off the dial, so each casts a soft shadow down and to the right of it.
         int shadowX = Math.max(1, margin / 2);
         int shadowY = Math.max(2, margin);
         for (int pass = 0; pass < 2; pass++) {
            int x = centerX + (pass == 0 ? shadowX : 0);
            int y = centerY + (pass == 0 ? shadowY : 0);
            g2.setColor(pass == 0 ? Ui.SHADOW : Ui.INK);
            drawHand(g2, x, y, (Math.PI / 2) - hours * (Math.PI / 6), radius * 0.5, radius * 0.06, Math.max(4, margin * 2.2));
            drawHand(g2, x, y, (Math.PI / 2) - minutes * (Math.PI / 30), radius * 0.8, radius * 0.06, Math.max(3, margin * 1.5));
         }
         int cap = Math.max(3, margin * 3 / 2);
         g2.fillOval(centerX - cap, centerY - cap, cap * 2, cap * 2);
         // The second hand: thin, with a short tail behind the middle and a red cap over the others.
         double angle = (Math.PI / 2) - seconds * (Math.PI / 30);
         g2.setStroke(new BasicStroke(Math.max(1.5f, margin * 0.45f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
         for (int pass = 0; pass < 2; pass++) {
            int x = centerX + (pass == 0 ? shadowX * 3 / 2 : 0);
            int y = centerY + (pass == 0 ? shadowY * 3 / 2 : 0);
            g2.setColor(pass == 0 ? Ui.SHADOW : Ui.HAND);
            g2.drawLine((int)Math.round(x - radius * 0.2 * Math.cos(angle)), (int)Math.round(y + radius * 0.2 * Math.sin(angle)),
                  (int)Math.round(x + radius * 0.9 * Math.cos(angle)), (int)Math.round(y - radius * 0.9 * Math.sin(angle)));
         }
         g2.setStroke(new BasicStroke((float)margin));
         cap = Math.max(2, margin * 4 / 5);
         g2.fillOval(centerX - cap, centerY - cap, cap * 2, cap * 2);
         Ui.glass(g2, centerX, centerY, radius);
      } else if (this.clock.state.flip) {
         this.flip.paint(g2, figures, this.clock, alarmLine, now);
      } else {
         this.digital.paint(g2, figures, this.clock, alarmLine, now);
      }
      g2.translate(-shake, 0);
      Ui.button(g2, this.chimesBox, this.clock.state.chimes ? "Chimes on" : "Chimes off", this.clock.state.chimes);
      Ui.button(g2, this.alarmBox, alarm.isRinging() ? "Stop"
            : alarm.isOn() ? "Alarm " + Ui.wallTime(Alarm.next(alarm.minute(), now), this.clock.state.twentyFour) : "Alarm off",
            alarm.isOn());
   }

   /**
    * The dial's square in the tab's area: the area itself in the square window, or the top (or left) of an area at
    * least half as long again as it is wide (or tall), which leaves room for the figures beside the dial.
    */
   static Rectangle dialBox(Rectangle area) {
      return area.height * 2 >= area.width * 3 ? new Rectangle(area.x, area.y, area.width, area.width)
            : area.width * 2 >= area.height * 3 ? new Rectangle(area.x, area.y, area.height, area.height)
            : area;
   }

   /** The window behind the tab: the usual cyan, or the sky of the night before the alarm as it dawns. */
   Color sky(long now) {
      return skyAt(this.clock.state.alarm.dawn(now));
   }

   static Color skyAt(double dawn) {
      if (dawn < 0) {
         return Ui.BACKGROUND;
      }
      double at = Math.min(1, dawn) * (SKY.length - 1);
      int i = Math.min(SKY.length - 2, (int)at);
      float f = (float)(at - i);
      Color a = SKY[i];
      Color b = SKY[i + 1];
      return new Color(Math.round(a.getRed() + (b.getRed() - a.getRed()) * f), Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * f),
            Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * f));
   }

   /** How dark the night lies over the window (an alpha, 0 for none), unless a tap lit it up. */
   int dim(long now) {
      return now < this.litUntil ? 0 : dimAt(this.clock.state.alarm.dawn(now));
   }

   /** Darkest through the night, lifting as the sky dawns and gone two thirds of the way to the alarm. */
   static int dimAt(double dawn) {
      return dawn < 0 ? 0 : (int)Math.round(NIGHT_DIM * Math.max(0, 1 - dawn * 1.5));
   }

   /** The alarm hand with its knob (brass when set, grey when not) and, under the middle, when it rings. */
   private void paintAlarm(Graphics2D g2, Alarm alarm, int centerX, int centerY, int radius, int margin, long now) {
      double angle = (Math.PI / 2) - (alarm.minute() % 720) * (Math.PI / 360);
      int reach = radius * 62 / 100;
      this.centerX = centerX;
      this.centerY = centerY;
      this.knobX = (int)Math.round(centerX + reach * Math.cos(angle));
      this.knobY = (int)Math.round(centerY - reach * Math.sin(angle));
      this.knobRadius = Math.max(7, radius / 14);
      g2.setColor(alarm.isOn() ? BRASS : UNSET);
      g2.setStroke(new BasicStroke(Math.max(2f, margin * 0.6f)));
      g2.drawLine(centerX, centerY, this.knobX, this.knobY);
      g2.fillOval(this.knobX - this.knobRadius, this.knobY - this.knobRadius, this.knobRadius * 2, this.knobRadius * 2);
      g2.setColor(Ui.FACE);
      int dot = Math.max(2, this.knobRadius / 3);
      g2.fillOval(this.knobX - dot, this.knobY - dot, dot * 2, dot * 2);
      g2.setStroke(new BasicStroke((float)margin));
      if (alarm.isOn()) {
         g2.setColor(BRASS);
         // Under the middle, or over it while the knob is in the lower half, so the knob never covers it.
         int height = Math.max(10, radius / 10);
         int y = this.knobY > centerY ? centerY - radius * 45 / 100 - height : centerY + radius * 45 / 100;
         Ui.line(g2, this.alarmWhen(alarm, now), Ui.LABELS, new Rectangle(centerX - radius / 2, y, radius, height));
      }
   }

   /** When an alarm that is on rings, as said under the face: on which days, and how long until (or the day, a day or more off). */
   private String alarmWhen(Alarm alarm, long now) {
      long snooze = alarm.snoozeUntil();
      long at = alarm.nextAt(now);
      // The weekdays or the weekend are named; any other set is too long for under the middle, and the LED row shows it.
      String days = alarm.days() == Alarm.WEEKDAYS || alarm.days() == Alarm.WEEKEND ? alarm.daysName() + ": " : "";
      return alarm.isRinging() ? "Wake up!"
            : snooze > now ? "Snoozing, rings at " + Ui.wallTime(snooze, this.clock.state.twentyFour)
            : at - now >= 24 * 60 * Countdown.MINUTE ? days + "rings " + Alarm.dayName(at) + " " + Ui.wallTime(at, this.clock.state.twentyFour)
            : days + (days.isEmpty() ? "Rings in " : "rings in ") + Alarm.wait(at, now);
   }

   /** A brass channel {@code amount} of the way from the white face. */
   private static int mix(int brass, float amount) {
      return Math.round(255 + (brass - 255) * amount);
   }

   /**
    * The dial a clock face is read by: a tick for every minute, a longer, bolder one for every hour, and the hours'
    * numbers inside them, clear of the alarm knob's circle (62% out).
    */
   static void paintDial(Graphics2D g2, int centerX, int centerY, int radius, int margin) {
      g2.setColor(Ui.INK);
      BasicStroke minuteTick = new BasicStroke(Math.max(1f, margin * 0.3f));
      BasicStroke hourTick = new BasicStroke(Math.max(2f, margin * 0.9f));
      for (int minute = 0; minute < 60; minute++) {
         boolean hour = minute % 5 == 0;
         double angle = (Math.PI / 2) - minute * (Math.PI / 30);
         double inner = radius * (hour ? 0.84 : 0.89);
         double outer = radius * 0.94;
         g2.setStroke(hour ? hourTick : minuteTick);
         g2.drawLine((int)Math.round(centerX + inner * Math.cos(angle)), (int)Math.round(centerY - inner * Math.sin(angle)),
               (int)Math.round(centerX + outer * Math.cos(angle)), (int)Math.round(centerY - outer * Math.sin(angle)));
      }
      g2.setStroke(new BasicStroke((float)margin));
      int size = Math.max(8, radius * 12 / 100);
      Font font = new Font(Ui.DIGITS, Font.BOLD, size);
      for (int hour = 1; hour <= 12; hour++) {
         double angle = (Math.PI / 2) - hour * (Math.PI / 6);
         int x = (int)Math.round(centerX + radius * 0.76 * Math.cos(angle));
         int y = (int)Math.round(centerY - radius * 0.76 * Math.sin(angle));
         Ui.center(g2, String.valueOf(hour), font, new Rectangle(x - size, y - size / 2, size * 2, size));
      }
   }

   /** A hand as a filled baton, {@code width} wide at the middle and narrowing towards its tip, with a short tail. */
   private static void drawHand(Graphics2D g2, int centerX, int centerY, double angle, double length, double tail, double width) {
      double dx = Math.cos(angle);
      double dy = -Math.sin(angle);
      double[] along = {-tail, -tail, length, length};
      double[] across = {width / 2, -width / 2, -width / 5, width / 5};
      int[] xs = new int[4];
      int[] ys = new int[4];
      for (int i = 0; i < 4; i++) {
         xs[i] = (int)Math.round(centerX + along[i] * dx - across[i] * dy);
         ys[i] = (int)Math.round(centerY + along[i] * dy + across[i] * dx);
      }
      g2.fillPolygon(xs, ys, 4);
   }

   private boolean rightPressed;
   private boolean chimesPressed;
   private boolean alarmPressed;
   private boolean knobPressed;
   /** The press tapped a weekday on the LED figures, so its release does not change the face. */
   private boolean dayPressed;
   /** The press silenced a ringing alarm, so its release does nothing more. */
   private boolean hushed;

   @Override
   public void press(int x, int y, boolean rightButton, long now) {
      this.rightPressed = rightButton;
      this.chimesPressed = this.chimesBox != null && this.chimesBox.contains(x, y);
      this.alarmPressed = this.alarmBox != null && this.alarmBox.contains(x, y);
      // Like tapping a bedside clock in the dark: the first tap only lights it up.
      boolean dark = this.dim(now) > 0;
      this.hushed = dark || this.clock.state.alarm.isRinging() && !this.chimesPressed;
      if (dark) {
         this.litUntil = now + LIT;
         return;
      }
      if (this.hushed) {
         this.clock.hushAlarm(!this.alarmPressed);
         return;
      }
      int day = Ui.indexOf(this.digital.days, Ui.hit(this.digital.days, x, y));
      this.dayPressed = !rightButton && !this.chimesPressed && !this.alarmPressed && day >= 0;
      if (this.dayPressed) {
         this.clock.state.alarm.toggleDay(day, now);
         return;
      }
      int dx = x - this.knobX;
      int dy = y - this.knobY;
      int grab = this.knobRadius * 2;
      this.knobPressed = !rightButton && !this.chimesPressed && !this.alarmPressed && this.knobRadius > 0
            && dx * dx + dy * dy <= grab * grab;
   }

   /** Dragging the knob turns the alarm hand, in five-minute steps, and sets the alarm. */
   @Override
   public void drag(int x, int y, long now) {
      if (this.knobPressed) {
         double turn = Math.atan2(x - this.centerX, this.centerY - y) / (2 * Math.PI);
         int dialMinute = (int)Math.round((turn < 0 ? turn + 1 : turn) * 720 / Alarm.STEP) * Alarm.STEP;
         this.clock.state.alarm.setFromDial(dialMinute, this.clock.hours * 60 + this.clock.minutes, now);
      }
   }

   /** As in the original, on release: left click switches the face (analog, digital, flip clock), right click 12 and 24 hours. */
   @Override
   public void release(int x, int y, long now) {
      if (this.hushed || this.knobPressed || this.dayPressed) {
         this.hushed = false;
         this.knobPressed = false;
         this.dayPressed = false;
      } else if (this.alarmPressed) {
         if (this.alarmBox.contains(x, y)) {
            this.clock.state.alarm.toggle(now);
         }
      } else if (this.chimesPressed) {
         if (this.chimesBox.contains(x, y)) {
            this.clock.toggleChimes();
         }
      } else if (this.rightPressed) {
         this.clock.state.twentyFour = !this.clock.state.twentyFour;
      } else if (this.both) {
         // The dial stays: the click changes the figures beside it, LED or flip clock.
         this.clock.state.flip = !this.clock.state.flip;
         this.clock.state.analog = false;
      } else {
         ClockState state = this.clock.state;
         state.flip = !state.analog && !state.flip;
         state.analog = !state.analog && !state.flip;
      }
   }

   @Override
   public boolean key(int keyCode, long now) {
      Alarm alarm = this.clock.state.alarm;
      boolean ringing = alarm.isRinging();
      if (keyCode == KeyEvent.VK_B) {
         this.clock.toggleChimes();
      } else if (ringing && (keyCode == KeyEvent.VK_SPACE || keyCode == KeyEvent.VK_ENTER)) {
         this.clock.hushAlarm(true);
      } else if (ringing && (keyCode == KeyEvent.VK_A || keyCode == KeyEvent.VK_ESCAPE)) {
         this.clock.hushAlarm(false);
      } else if (keyCode == KeyEvent.VK_A) {
         alarm.toggle(now);
      } else if (keyCode == KeyEvent.VK_D) {
         alarm.cycleDays(now);
      } else if (keyCode == KeyEvent.VK_UP || keyCode == KeyEvent.VK_DOWN) {
         alarm.set(alarm.minute() / Alarm.STEP * Alarm.STEP + (keyCode == KeyEvent.VK_UP ? Alarm.STEP : -Alarm.STEP), now);
      } else {
         return false;
      }
      return true;
   }
}
