package clock;

import java.util.Date;

/**
 * The alarm, set like a wind-up alarm clock's fourth hand: a time of day that rings on the days picked (every day, the
 * weekdays, the weekend or any set) while it is on, with a nine-minute snooze. It keeps the chimes quiet through the
 * night before it rings, so a night with no alarm after it (a weekend, say) stays a plain night.
 */
final class Alarm {
   static final int DAY = 24 * 60;
   /** Up and Down, and the hand, move it in steps of five minutes. */
   static final int STEP = 5;
   static final long SNOOZE = 9 * Countdown.MINUTE;
   /** An alarm found later than this (the computer slept, or the tab was asleep) is skipped, not rung. */
   static final long LATE = 10 * Countdown.MINUTE;
   /** The chimes keep quiet for this long before the alarm: the night. */
   static final long NIGHT = 8 * 60 * Countdown.MINUTE;
   /** The last half hour of the night, when the Clock tab dawns like a wake-up light. */
   static final long DAWN = 30 * Countdown.MINUTE;

   /** The days it rings on, bit 0 for Sunday to bit 6 for Saturday (as {@code Date.getDay()} counts them). */
   static final int EVERY_DAY = 0x7F;
   static final int WEEKDAYS = 0x3E;
   static final int WEEKEND = 0x41;
   private static final int[] SETS = {EVERY_DAY, WEEKDAYS, WEEKEND};
   private static final String[] DAY_NAMES = {"Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"};

   /** Minutes after midnight, 0 to 1439. */
   private int minute = 7 * 60;
   private boolean on;
   private int days = EVERY_DAY;
   /** When it next rings, or 0 until worked out on the first tick (so one missed while closed does not ring). */
   private long nextAt;
   private long snoozeUntil;
   private boolean ringing;

   int minute() {
      return this.minute;
   }

   boolean isOn() {
      return this.on;
   }

   int days() {
      return this.days;
   }

   /** "Every day", "Weekdays", "Weekend", or the days themselves ("Mon Wed Fri"). */
   String daysName() {
      if (this.days == EVERY_DAY || this.days == WEEKDAYS || this.days == WEEKEND) {
         return this.days == EVERY_DAY ? "Every day" : this.days == WEEKDAYS ? "Weekdays" : "Weekend";
      }
      StringBuilder names = new StringBuilder();
      for (int day = 0; day < 7; day++) {
         if ((this.days >> day & 1) != 0) {
            names.append(names.length() > 0 ? " " : "").append(DAY_NAMES[day]);
         }
      }
      return names.toString();
   }

   /** D: every day, then the weekdays, then the weekend (from any other set, every day). Turns it on. */
   void cycleDays(long now) {
      int at = 0;
      while (at < SETS.length && SETS[at] != this.days) {
         at++;
      }
      this.setDays(SETS[at < SETS.length ? (at + 1) % SETS.length : 0], now);
   }

   /**
    * A tap on a weekday adds it or takes it away and turns the alarm on. The only day left is kept: a tap on it turns
    * the alarm off (or on again).
    */
   void toggleDay(int day, long now) {
      int toggled = this.days ^ (1 << day);
      if (toggled == 0) {
         this.toggle(now);
      } else {
         this.setDays(toggled, now);
      }
   }

   private void setDays(int days, long now) {
      this.days = days;
      this.set(this.minute, now);
   }

   boolean isRinging() {
      return this.ringing;
   }

   /** When a snooze rings again, or 0. */
   long snoozeUntil() {
      return this.snoozeUntil;
   }

   /** When it rings next (the snooze, if one is waiting), or 0 when off. */
   long nextAt(long now) {
      if (!this.on) {
         return 0;
      }
      if (this.nextAt == 0) {
         this.nextAt = next(this.minute, this.days, now);
      }
      return this.snoozeUntil > 0 ? Math.min(this.snoozeUntil, this.nextAt) : this.nextAt;
   }

   /** Sets the time (wrapping round the day) and turns it on. */
   void set(int minute, long now) {
      this.minute = ((minute % DAY) + DAY) % DAY;
      this.on = true;
      this.snoozeUntil = 0;
      this.ringing = false;
      this.nextAt = next(this.minute, this.days, now);
   }

   /** The hand points at {@code dialMinute} of a 12-hour dial: like a real alarm clock, the next time the hour comes round. */
   void setFromDial(int dialMinute, int nowMinute, long now) {
      int am = ((dialMinute % 720) + 720) % 720;
      int pm = am + 720;
      this.set(until(am, nowMinute) <= until(pm, nowMinute) ? am : pm, now);
   }

   /** Minutes from {@code nowMinute} until {@code minute} next comes round, 1 to 1440. */
   private static int until(int minute, int nowMinute) {
      int wait = ((minute - nowMinute) % DAY + DAY) % DAY;
      return wait == 0 ? DAY : wait;
   }

   void toggle(long now) {
      if (this.on) {
         this.on = false;
         this.snoozeUntil = 0;
         this.ringing = false;
         this.nextAt = 0;
      } else {
         this.set(this.minute, now);
      }
   }

   /** Silences it until tomorrow. */
   void stop() {
      this.ringing = false;
      this.snoozeUntil = 0;
   }

   void snooze(long now) {
      this.ringing = false;
      this.snoozeUntil = now + SNOOZE;
   }

   /** True once each time it (or a snooze) comes due; one found more than {@link #LATE} late is skipped. */
   boolean update(long now) {
      if (!this.on) {
         return false;
      }
      this.nextAt(now);
      boolean ring = false;
      if (this.snoozeUntil > 0 && now >= this.snoozeUntil) {
         ring = now - this.snoozeUntil < LATE;
         this.snoozeUntil = 0;
      }
      if (now >= this.nextAt) {
         ring |= now - this.nextAt < LATE;
         this.nextAt = next(this.minute, this.days, now);
      }
      if (ring) {
         this.ringing = true;
      }
      return ring;
   }

   /** True in the night before it rings, when the quarter chimes keep quiet. */
   boolean quiet(long now) {
      return this.dawn(now) >= 0;
   }

   /**
    * How far the night before it has come: -1 outside the night (or off), 0 through the night, rising to 1 over the
    * last {@link #DAWN}, and 1 while it rings.
    */
   double dawn(long now) {
      long at = this.nextAt(now);
      return this.ringing ? 1 : at == 0 || at - now > NIGHT ? -1 : Math.max(0, 1 - (at - now) / (double)DAWN);
   }

   /** Restores the saved alarm; a snooze is kept if it has not yet come due. No day or a damaged set means every day. */
   void restore(int minute, boolean on, long snoozeUntil, int days) {
      this.minute = minute >= 0 && minute < DAY ? minute : this.minute;
      this.days = days > 0 && days <= EVERY_DAY ? days : EVERY_DAY;
      this.on = on;
      this.snoozeUntil = on ? snoozeUntil : 0;
      this.nextAt = 0;
   }

   /** The first time after {@code now} that the local clock reads {@code minute}, today or tomorrow. */
   static long next(int minute, long now) {
      return next(minute, EVERY_DAY, now);
   }

   /** The first time after {@code now} that the local clock reads {@code minute} on one of {@code days}. */
   @SuppressWarnings("deprecation")
   static long next(int minute, int days, long now) {
      // Date's getters and constructor are local time on the desktop and in the browser, daylight saving included.
      Date today = new Date(now);
      for (int day = 0; day < 9; day++) {
         Date date = new Date(today.getYear(), today.getMonth(), today.getDate() + day, minute / 60, minute % 60);
         if (date.getTime() > now && (days >> date.getDay() & 1) != 0) {
            return date.getTime();
         }
      }
      return next(minute, EVERY_DAY, now); // no day picked: never reached, the set is never empty
   }

   /** "Mon", the day {@code at} falls on. */
   @SuppressWarnings("deprecation")
   static String dayName(long at) {
      return DAY_NAMES[new Date(at).getDay()];
   }

   /** "8 h 5 min", "45 min": how long until {@code at}, rounded up to the minute. */
   static String wait(long at, long now) {
      long minutes = (Math.max(0, at - now) + Countdown.MINUTE - 1) / Countdown.MINUTE;
      return minutes >= 60 ? minutes / 60 + " h " + minutes % 60 + " min" : minutes + " min";
   }
}
