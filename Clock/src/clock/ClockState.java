package clock;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.util.ArrayList;
import java.util.List;

/**
 * What the window remembers between runs, in {@code ~/.clock.txt}: the tab, the face, 12 or 24 hours, the timer,
 * stopwatch and focus session as wall clock times, so a running timer is still running (or has rung) when the window
 * opens again, and the minutes focused on each of the last two weeks.
 */
final class ClockState {
   static final String CLOCK = "clock";
   static final String TIMER = "timer";
   static final String STOPWATCH = "stopwatch";
   static final String FOCUS = "focus";
   static final String WORLD = "world";
   /** The World tab's cities when the file names none. */
   static final String[] DEFAULT_CITIES = {"London", "New York", "Tokyo"};

   private final File file;
   String mode = CLOCK;
   boolean analog = true;
   /** The flip clock face, when not analog. */
   boolean flip;
   boolean twentyFour = false;
   /** Whether the Westminster quarters ring. */
   boolean chimes = false;
   /** The World tab shows the map of day and night (else the 24-hour dial). */
   boolean worldMap = true;
   final Countdown countdown = new Countdown();
   final Stopwatch stopwatch = new Stopwatch();
   final Focus focus = new Focus();
   final Alarm alarm = new Alarm();
   /** The cities on the World tab, in the order they were picked. */
   final List<Zone> cities = new ArrayList<>();

   ClockState(File file) {
      this.file = file;
   }

   /** Reads the file; a missing file or an unknown line leaves the defaults. */
   static ClockState load(File file) {
      ClockState state = new ClockState(file);
      for (String name : DEFAULT_CITIES) {
         state.cities.add(Zone.named(name));
      }
      state.read(file);
      return state;
   }

   private void read(File file) {
      long length = this.countdown.length();
      long endsAt = 0;
      long left = -1;
      long finishedAt = 0;
      long watchStart = 0;
      long watchBanked = 0;
      List<Long> laps = new ArrayList<>();
      int[] focus = {0, Focus.FOCUS, 0};
      long focusEnd = 0;
      long focusLeft = -1;
      int[] alarm = {-1, 0, Alarm.EVERY_DAY};
      long snoozeUntil = 0;
      try (BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(file), "utf-8"))) {
         for (String line; (line = reader.readLine()) != null;) {
            int split = line.indexOf('=');
            if (split < 0) {
               continue;
            }
            String key = line.substring(0, split);
            String value = line.substring(split + 1).trim();
            try {
               if (key.equals("mode") && (value.equals(CLOCK) || value.equals(TIMER) || value.equals(STOPWATCH) || value.equals(FOCUS) || value.equals(WORLD))) {
                  this.mode = value;
               } else if (key.equals("face")) {
                  this.analog = !value.equals("digital") && !value.equals("flip");
                  this.flip = value.equals("flip");
               } else if (key.equals("hours")) {
                  this.twentyFour = value.equals("24");
               } else if (key.equals("chimes")) {
                  this.chimes = value.equals("on");
               } else if (key.equals("worldMap")) {
                  this.worldMap = !value.equals("off");
               } else if (key.equals("alarm")) {
                  alarm[0] = Integer.parseInt(value);
               } else if (key.equals("alarmOn")) {
                  alarm[1] = value.equals("on") ? 1 : 0;
               } else if (key.equals("alarmDays")) {
                  alarm[2] = Integer.parseInt(value);
               } else if (key.equals("alarmSnooze")) {
                  snoozeUntil = Long.parseLong(value);
               } else if (key.equals("timer")) {
                  length = Long.parseLong(value);
               } else if (key.equals("timerEnd")) {
                  endsAt = Long.parseLong(value);
               } else if (key.equals("timerLeft")) {
                  left = Long.parseLong(value);
               } else if (key.equals("timerDone")) {
                  finishedAt = Long.parseLong(value);
               } else if (key.equals("watchStart")) {
                  watchStart = Long.parseLong(value);
               } else if (key.equals("watchBanked")) {
                  watchBanked = Long.parseLong(value);
               } else if (key.equals("focusPlan")) {
                  focus[0] = Integer.parseInt(value);
               } else if (key.equals("focusPhase")) {
                  focus[1] = Integer.parseInt(value);
               } else if (key.equals("focusDone")) {
                  focus[2] = Integer.parseInt(value);
               } else if (key.equals("focusEnd")) {
                  focusEnd = Long.parseLong(value);
               } else if (key.equals("focusLeft")) {
                  focusLeft = Long.parseLong(value);
               } else if (key.equals("focusLog") && !value.isEmpty()) {
                  for (String day : value.split(",")) {
                     String[] parts = day.trim().split(":");
                     if (parts.length == 3) {
                        this.focus.restoreDay(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]), Integer.parseInt(parts[2]));
                     }
                  }
               } else if (key.equals("world")) {
                  this.cities.clear();
                  for (String name : value.split(",")) {
                     Zone zone = Zone.named(name.trim());
                     if (zone != null && !this.cities.contains(zone) && this.cities.size() < WorldView.MAX_CITIES) {
                        this.cities.add(zone);
                     }
                  }
               } else if (key.equals("laps") && !value.isEmpty()) {
                  for (String lap : value.split(",")) {
                     laps.add(Long.parseLong(lap.trim()));
                  }
               }
            } catch (NumberFormatException e) {
               // A damaged number: keep the default for that line.
            }
         }
      } catch (IOException e) {
         return;
      }
      this.countdown.restore(length, endsAt, left < 0 ? length : left, finishedAt);
      this.stopwatch.restore(watchStart, watchBanked, laps);
      this.focus.restore(focus[0], focus[1], focus[2], focusEnd, focusLeft);
      this.alarm.restore(alarm[0], alarm[1] == 1, snoozeUntil, alarm[2]);
   }

   void save() {
      try (Writer writer = new OutputStreamWriter(new FileOutputStream(this.file), "utf-8")) {
         writer.write(this.text());
      } catch (IOException e) {
         System.err.println("Could not save " + this.file + ": " + e);
      }
   }

   /** The file's contents. */
   String text() {
      StringBuilder text = new StringBuilder();
      text.append("mode=").append(this.mode).append('\n');
      text.append("face=").append(this.analog ? "analog" : this.flip ? "flip" : "digital").append('\n');
      text.append("hours=").append(this.twentyFour ? "24" : "12").append('\n');
      text.append("chimes=").append(this.chimes ? "on" : "off").append('\n');
      text.append("alarm=").append(this.alarm.minute()).append('\n');
      text.append("alarmOn=").append(this.alarm.isOn() ? "on" : "off").append('\n');
      text.append("alarmDays=").append(this.alarm.days()).append('\n');
      if (this.alarm.snoozeUntil() > 0) {
         text.append("alarmSnooze=").append(this.alarm.snoozeUntil()).append('\n');
      }
      text.append("timer=").append(this.countdown.length()).append('\n');
      if (this.countdown.isRunning()) {
         text.append("timerEnd=").append(this.countdown.endsAt()).append('\n');
      } else {
         text.append("timerLeft=").append(this.countdown.left()).append('\n');
      }
      if (this.countdown.isDone()) {
         text.append("timerDone=").append(this.countdown.finishedAt()).append('\n');
      }
      if (this.stopwatch.isRunning()) {
         text.append("watchStart=").append(this.stopwatch.startedAt()).append('\n');
      }
      text.append("watchBanked=").append(this.stopwatch.banked()).append('\n');
      List<String> laps = new ArrayList<>();
      for (int i = 0; i < this.stopwatch.lapCount(); i++) {
         laps.add(String.valueOf(this.stopwatch.lapEnd(i)));
      }
      text.append("laps=").append(String.join(",", laps)).append('\n');
      text.append("focusPlan=").append(this.focus.plan()).append('\n');
      text.append("focusPhase=").append(this.focus.phase()).append('\n');
      text.append("focusDone=").append(this.focus.done()).append('\n');
      if (this.focus.isRunning()) {
         text.append("focusEnd=").append(this.focus.endsAt()).append('\n');
      } else {
         text.append("focusLeft=").append(this.focus.left()).append('\n');
      }
      List<String> days = new ArrayList<>();
      for (java.util.Map.Entry<Integer, int[]> day : this.focus.log().entrySet()) {
         days.add(day.getKey() + ":" + day.getValue()[0] + ":" + day.getValue()[1]);
      }
      text.append("focusLog=").append(String.join(",", days)).append('\n');
      List<String> cities = new ArrayList<>();
      for (Zone zone : this.cities) {
         cities.add(zone.name);
      }
      text.append("world=").append(String.join(",", cities)).append('\n');
      text.append("worldMap=").append(this.worldMap ? "on" : "off").append('\n');
      return text.toString();
   }
}
