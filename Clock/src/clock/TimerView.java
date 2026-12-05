package clock;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.KeyEvent;

/**
 * The Timer tab: a 60-minute dial whose red wedge is the time left, set by dragging its knob (or a preset), shrinking
 * back to 12 as it counts down, and a bell when it runs out. Turning on past 12 winds in whole hours (up to four):
 * the hours still to come shade the rest of the dial and show as "+2 h" under the middle.
 */
final class TimerView implements Tab {
   private static final int[] PRESETS = {3, 5, 10, 25, 60, 120};
   /** The dial under the wedge while whole hours wait behind it. */
   private static final Color HOURS = new Color(250, 190, 192);

   private final Main clock;
   private Rectangle[] presets;
   private Rectangle[] buttons;
   private int centerX;
   private int centerY;
   private int radius;
   private boolean dragging;
   private int dragMinutes;

   TimerView(Main clock) {
      this.clock = clock;
   }

   private Countdown countdown() {
      return this.clock.state.countdown;
   }

   @Override
   public String label(long now) {
      Countdown countdown = this.countdown();
      if (countdown.isDone()) {
         return "Time's up";
      }
      return countdown.isRunning() || countdown.isPaused() ? "Timer " + Ui.countdown(countdown.remaining(now)) : "Timer";
   }

   @Override
   public String hint() {
      return "Turn past 12 for hours   Space: start/pause   R: reset   Up/Down: +-1 min";
   }

   @Override
   public void paint(Graphics2D g, Rectangle area, long now) {
      Countdown countdown = this.countdown();
      int gap = Math.max(4, area.height / 50);
      Rectangle[] beside = Ui.beside(area, gap * 3);
      int buttonHeight = beside != null ? clamp(area.height / 6, 24, 52) : clamp(area.height / 9, 24, 44);
      int presetHeight = beside != null ? clamp(area.height / 8, 20, 40) : clamp(area.height / 12, 20, 34);
      int readoutHeight = beside != null ? clamp(area.height / 3, 30, 120) : clamp(area.height / 6, 30, 90);
      // Beside the dial the time and the buttons stand in the middle of the column, under the thumb.
      int stack = readoutHeight + presetHeight + buttonHeight + 2 * gap;
      Rectangle column = beside == null ? area : new Rectangle(beside[1].x, area.y + (area.height - stack) / 2, beside[1].width, stack);
      Rectangle buttonRow = new Rectangle(column.x, column.y + column.height - buttonHeight, column.width, buttonHeight);
      Rectangle presetRow = new Rectangle(column.x, buttonRow.y - gap - presetHeight, column.width, presetHeight);
      Rectangle readout = new Rectangle(column.x, presetRow.y - gap - readoutHeight, column.width, readoutHeight);
      Rectangle dialBox = beside != null ? beside[0] : new Rectangle(area.x, area.y, area.width, readout.y - gap - area.y);

      if (countdown.isDone() && (!this.clock.chime.isRinging() || (now / 500) % 2 == 0)) {
         g.setColor(Ui.ALARM);
         g.fillRect(area.x - gap, area.y - gap, area.width + 2 * gap, area.height + 2 * gap);
      }

      this.paintDial(g, dialBox, countdown.remaining(now));

      // The time left, and below it what the timer is doing.
      long left = countdown.remaining(now);
      String big;
      String small;
      if (countdown.isDone()) {
         big = "Time's up!";
         small = "Rang at " + Ui.wallTime(countdown.finishedAt(), this.clock.state.twentyFour);
      } else if (countdown.isRunning()) {
         big = Ui.countdown(left);
         small = "Ends at " + Ui.wallTime(now + left, this.clock.state.twentyFour);
      } else if (countdown.length() == 0) {
         big = "0:00";
         small = "Drag the dial or pick a time";
      } else {
         big = Ui.countdown(left);
         small = countdown.isPaused() ? "Paused" : "Ready";
      }
      g.setColor(countdown.isDone() ? Ui.SLOWEST : Ui.INK);
      Ui.line(g, big, Ui.DIGITS, new Rectangle(readout.x, readout.y, readout.width, readout.height * 7 / 10));
      g.setColor(Ui.FAINT);
      Ui.line(g, small, Ui.LABELS, new Rectangle(readout.x, readout.y + readout.height * 7 / 10, readout.width, readout.height * 3 / 10));

      this.presets = Ui.row(presetRow, PRESETS.length, gap);
      for (int i = 0; i < PRESETS.length; i++) {
         boolean chosen = countdown.length() == PRESETS[i] * Countdown.MINUTE;
         Ui.button(g, this.presets[i], PRESETS[i] < 60 ? PRESETS[i] + " min" : PRESETS[i] / 60 + " h", chosen);
      }

      this.buttons = Ui.row(buttonRow, 2, gap);
      String go = countdown.isDone() ? "Stop" : countdown.isRunning() ? "Pause" : countdown.isPaused() ? "Resume" : "Start";
      Ui.button(g, this.buttons[0], go, countdown.isDone() || countdown.remaining(now) > 0);
      Ui.button(g, this.buttons[1], countdown.isDone() ? "Again" : "Reset", false);
   }

   private void paintDial(Graphics2D g, Rectangle box, long left) {
      int diameter = Math.max(20, Math.min(box.width, box.height));
      this.radius = diameter / 2;
      this.centerX = box.x + box.width / 2;
      this.centerY = box.y + box.height / 2;
      int r = this.radius;
      int stroke = Math.max(2, r / 30);
      Ui.face(g, this.centerX, this.centerY, r);

      // The wedge: from 12 o'clock clockwise, one degree per ten seconds left in this hour; whole hours after it
      // shade the rest of the dial, so the wedge shrinks back to 12 and then shows the next hour full.
      int hours = left <= 0 ? 0 : (int) ((left - 1) / Countdown.HOUR);
      double fraction = (left - hours * Countdown.HOUR) / (double) Countdown.HOUR;
      int wedge = (int) (r * 0.84);
      if (hours > 0) {
         g.setColor(HOURS);
         g.fillOval(this.centerX - wedge, this.centerY - wedge, 2 * wedge, 2 * wedge);
      }
      if (fraction > 0) {
         int steps = Math.max(2, (int) Math.ceil(fraction * 180));
         int[] xs = new int[steps + 2];
         int[] ys = new int[steps + 2];
         xs[0] = this.centerX;
         ys[0] = this.centerY;
         for (int i = 0; i <= steps; i++) {
            double angle = fraction * 2 * Math.PI * i / steps;
            xs[i + 1] = this.centerX + (int) Math.round(wedge * Math.sin(angle));
            ys[i + 1] = this.centerY - (int) Math.round(wedge * Math.cos(angle));
         }
         g.setColor(Ui.WEDGE);
         g.fillPolygon(xs, ys, steps + 2);
      }

      // Minute ticks round the rim, longer every five, and the minutes every five (white over the wedge).
      g.setColor(Ui.INK);
      for (int minute = 0; minute < 60; minute++) {
         double angle = minute * Math.PI / 30;
         double inner = minute % 5 == 0 ? 0.87 : 0.92;
         g.setStroke(new BasicStroke(minute % 5 == 0 ? stroke : Math.max(1, stroke / 2)));
         g.drawLine(this.centerX + (int) (r * inner * Math.sin(angle)), this.centerY - (int) (r * inner * Math.cos(angle)),
               this.centerX + (int) (r * 0.97 * Math.sin(angle)), this.centerY - (int) (r * 0.97 * Math.cos(angle)));
      }
      int numberSize = Math.max(8, r / 8);
      Font numbers = new Font(Ui.LABELS, Font.BOLD, numberSize);
      boolean everyFive = r >= 70;
      for (int minute = 0; minute < 60; minute += everyFive ? 5 : 15) {
         double angle = minute * Math.PI / 30;
         int x = this.centerX + (int) (r * 0.70 * Math.sin(angle));
         int y = this.centerY - (int) (r * 0.70 * Math.cos(angle));
         g.setColor(minute > 0 && minute < fraction * 60 ? Ui.FACE : Ui.INK);
         Ui.center(g, String.valueOf(minute), numbers, new Rectangle(x - numberSize, y - numberSize / 2, 2 * numberSize, numberSize));
      }
      Ui.rim(g, this.centerX, this.centerY, r, stroke * 2);

      // The knob at the wedge's edge, to drag, and the hub.
      double edge = fraction * 2 * Math.PI;
      int knob = Math.max(5, r / 11);
      int knobX = this.centerX + (int) Math.round(wedge * Math.sin(edge));
      int knobY = this.centerY - (int) Math.round(wedge * Math.cos(edge));
      g.setStroke(new BasicStroke(Math.max(2, r / 25)));
      g.drawLine(this.centerX, this.centerY, knobX, knobY);
      g.fillOval(knobX - knob, knobY - knob, 2 * knob, 2 * knob);
      g.setColor(Ui.FACE);
      g.fillOval(knobX - knob / 2, knobY - knob / 2, knob, knob);
      g.setColor(Ui.INK);
      int hub = Math.max(4, r / 14);
      g.fillOval(this.centerX - hub, this.centerY - hub, 2 * hub, 2 * hub);
      Ui.glass(g, this.centerX, this.centerY, r);

      // How many more hours wait after this one, in a pill under the middle.
      if (hours > 0) {
         String more = "+" + hours + " h";
         Font font = new Font(Ui.LABELS, Font.BOLD, Math.max(9, r / 7));
         int width = g.getFontMetrics(font).stringWidth(more) + font.getSize();
         int height = font.getSize() * 3 / 2;
         Rectangle pill = new Rectangle(this.centerX - width / 2, this.centerY + r * 30 / 100, width, height);
         g.setColor(Ui.FACE);
         g.fillRoundRect(pill.x, pill.y, pill.width, pill.height, height, height);
         g.setColor(Ui.WEDGE);
         g.setStroke(new BasicStroke(Math.max(1, stroke / 2)));
         g.drawRoundRect(pill.x, pill.y, pill.width, pill.height, height, height);
         Ui.center(g, more, font, pill);
      }
   }

   private static int clamp(int value, int min, int max) {
      return Math.max(min, Math.min(max, value));
   }

   /** The whole minute the point aims at on the dial, 0 to 59. */
   private int minuteAt(int x, int y) {
      double angle = Math.atan2(x - this.centerX, this.centerY - y);
      if (angle < 0) {
         angle += 2 * Math.PI;
      }
      return (int) Math.round(angle / (2 * Math.PI) * 60) % 60;
   }

   private boolean onDial(int x, int y) {
      double dx = x - this.centerX;
      double dy = y - this.centerY;
      return this.radius > 0 && dx * dx + dy * dy <= this.radius * this.radius * 1.1;
   }

   @Override
   public void press(int x, int y, boolean rightButton, long now) {
      Countdown countdown = this.countdown();
      Rectangle preset = Ui.hit(this.presets, x, y);
      Rectangle button = Ui.hit(this.buttons, x, y);
      if (countdown.isDone() && button == null) {
         this.stopAlarm();
      } else if (preset != null) {
         countdown.set(PRESETS[Ui.indexOf(this.presets, preset)] * Countdown.MINUTE, now);
      } else if (button != null) {
         if (Ui.indexOf(this.buttons, button) == 0) {
            this.startOrPause(now);
         } else {
            this.reset(now);
         }
      } else if (this.onDial(x, y)) {
         this.dragging = true;
         this.dragMinutes = Countdown.turn((int) ((countdown.remaining(now) + Countdown.MINUTE / 2) / Countdown.MINUTE),
               this.minuteAt(x, y), true);
         countdown.set(this.dragMinutes * Countdown.MINUTE, now);
      }
   }

   /** Turning the knob: snaps to whole minutes, winds on into the next hour past 12, and stops at 0 and at the most. */
   @Override
   public void drag(int x, int y, long now) {
      if (!this.dragging) {
         return;
      }
      this.dragMinutes = Countdown.turn(this.dragMinutes, this.minuteAt(x, y), false);
      this.countdown().set(this.dragMinutes * Countdown.MINUTE, now);
   }

   @Override
   public void release(int x, int y, long now) {
      this.dragging = false;
   }

   @Override
   public boolean key(int keyCode, long now) {
      Countdown countdown = this.countdown();
      if (countdown.isDone() && keyCode != KeyEvent.VK_R) {
         this.stopAlarm();
         return true;
      }
      switch (keyCode) {
         case KeyEvent.VK_SPACE:
         case KeyEvent.VK_ENTER:
            this.startOrPause(now);
            return true;
         case KeyEvent.VK_R:
            this.reset(now);
            return true;
         case KeyEvent.VK_UP:
            countdown.addMinutes(1, now);
            return true;
         case KeyEvent.VK_DOWN:
            countdown.addMinutes(-1, now);
            return true;
         default:
            return false;
      }
   }

   private void startOrPause(long now) {
      if (this.countdown().isDone()) {
         this.stopAlarm();
      } else {
         this.countdown().toggle(now);
      }
   }

   /** Reset, or once done Again: the same length, started again. */
   private void reset(long now) {
      boolean again = this.countdown().isDone();
      this.clock.chime.stop();
      this.countdown().reset();
      if (again) {
         this.countdown().toggle(now);
      }
   }

   private void stopAlarm() {
      this.clock.chime.stop();
      this.countdown().dismiss();
   }
}
