package clock;

import java.util.ArrayList;
import java.util.List;

/**
 * A time for a call sent by link: the instant, the sender's offset from UTC then, and the cities on their World tab.
 * It rides in the page address as {@code ?call=<minutes since 1970, base 36>.<offset>.<city>.<city>}, a city being
 * its place in {@link Zone#CITIES}, so the friend who opens it sees the same moment in their own time.
 */
final class Call {
   static final String PARAM = "call=";
   private static final long MINUTE = Countdown.MINUTE;

   final long at;
   /** The sender, as a zone of their fixed offset at that instant. */
   final Zone friend;
   final List<Zone> cities;

   private Call(long at, int offset, List<Zone> cities) {
      this.at = at;
      // shortcut: the sender's offset is fixed at the call's instant, so their strip is an hour out across a daylight
      // saving change that same day; send their rule too if that ever matters.
      this.friend = new Zone("Friend", offset, Zone.NONE, Double.NaN, Double.NaN);
      this.cities = cities;
   }

   /** The code for a call at {@code at} from someone {@code offset} minutes ahead of UTC with these cities. */
   static String code(long at, int offset, List<Zone> cities) {
      StringBuilder code = new StringBuilder(Long.toString(Math.floorDiv(at, MINUTE), 36)).append('.').append(offset);
      for (Zone city : cities) {
         for (int i = 0; i < Zone.CITIES.length; i++) {
            if (Zone.CITIES[i] == city) {
               code.append('.').append(i);
            }
         }
      }
      return code.toString();
   }

   /** The call in a page address ({@code ...?call=...}), or null when there is none or it is damaged. */
   static Call from(String page) {
      if (page == null) {
         return null;
      }
      int start = page.indexOf("?" + PARAM);
      start = start >= 0 ? start : page.indexOf("&" + PARAM);
      if (start < 0) {
         return null;
      }
      String value = page.substring(start + 1 + PARAM.length()).split("[&#]", 2)[0];
      String[] parts = value.split("\\.");
      try {
         if (parts.length < 2 || parts[0].length() > 9) {
            return null;
         }
         long at = Long.parseLong(parts[0], 36) * MINUTE;
         int offset = Integer.parseInt(parts[1]);
         if (offset < -12 * 60 || offset > 14 * 60) {
            return null;
         }
         List<Zone> cities = new ArrayList<>();
         for (int i = 2; i < parts.length; i++) {
            int index = Integer.parseInt(parts[i]);
            if (index >= 0 && index < Zone.CITIES.length && !cities.contains(Zone.CITIES[index])
                  && cities.size() < WorldView.MAX_CITIES) {
               cities.add(Zone.CITIES[index]);
            }
         }
         return new Call(at, offset, cities);
      } catch (NumberFormatException e) {
         return null;
      }
   }

   /**
    * What Send copies: the time in words, here and in each city, then the link to see it in your own time, or the words alone on the desktop, where there is no page.
    */
   static String message(String page, long at, List<Zone> cities, boolean twentyFour) {
      long day = Zone.HERE.day(at);
      StringBuilder text = new StringBuilder("Call on ").append(WorldView.date(day)).append(" at ")
            .append(Zone.HERE.time(at, twentyFour)).append(" my time");
      List<String> times = new ArrayList<>();
      for (Zone city : cities) {
         long cityDay = city.day(at);
         times.add(city.name + " " + city.time(at, twentyFour)
               + (cityDay > day ? " next day" : cityDay < day ? " day before" : ""));
      }
      if (!times.isEmpty()) {
         text.append(" (").append(String.join(", ", times)).append(')');
      }
      text.append('.');
      if (page != null) {
         // The page's query and fragment left off (an installed app's embed&full would hide the friend's title screen).
         text.append(" See it in your own time: ").append(page.split("[?#]")[0]).append('?').append(PARAM)
               .append(code(at, Zone.HERE.offset(at), cities));
      }
      return text.toString();
   }
}
