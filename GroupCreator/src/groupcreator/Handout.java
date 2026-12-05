package groupcreator;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * A round to hand to the class: its groups as lines of text and, on the web, in a link to the app's page that shows
 * them to whoever opens it ({@code ?groups=3r-Alice-Bob--Carol-Dave}). The code is the round's number, {@code r} when
 * the roles are shown ({@code n} when not), then the names in role order, each led by {@code -}, with an empty name
 * between two groups. A name keeps its letters and digits; every other byte of its UTF-8 text is {@code .} and two
 * hex digits ("Mary Jane" is {@code Mary.20Jane}), so a link is made of letters, digits, {@code -} and {@code .}
 * only, which chat programs and the site's own pages pass on unchanged.
 */
final class Handout {
   private static final String PARAM = "groups=";
   /** More names than this is not a class: such a link is not read. */
   private static final int MOST = 200;

   final int round;
   final boolean roles;
   final List<List<String>> groups;

   private Handout(int round, boolean roles, List<List<String>> groups) {
      this.round = round;
      this.roles = roles;
      this.groups = groups;
   }

   /** The code of a round. */
   static String code(int round, List<List<String>> groups, boolean roles) {
      StringBuilder code = new StringBuilder().append(round).append(roles ? 'r' : 'n');
      for (int c = 0; c < groups.size(); c++) {
         if (c > 0) {
            code.append('-');
         }
         for (String name : groups.get(c)) {
            code.append('-');
            for (byte b : name.getBytes(StandardCharsets.UTF_8)) {
               char ch = (char) (b & 0xff);
               if (ch < 128 && Character.isLetterOrDigit(ch)) {
                  code.append(ch);
               } else {
                  code.append('.').append(Character.forDigit(ch >> 4, 16)).append(Character.forDigit(ch & 15, 16));
               }
            }
         }
      }
      return code.toString();
   }

   /** The round in a link (the value of groups=) or in a code alone; null when the text holds none that is well formed. */
   static Handout read(String text) {
      int at = text.indexOf(PARAM);
      String code = at < 0 ? text : text.substring(at + PARAM.length());
      int end = 0;
      while (end < code.length() && code.charAt(end) != '&' && code.charAt(end) != '#') {
         end++;
      }
      code = code.substring(0, end);
      int digits = 0;
      while (digits < code.length() && digits < 4 && Character.isDigit(code.charAt(digits))) {
         digits++;
      }
      if (digits == 0 || digits + 1 >= code.length() || "rn".indexOf(code.charAt(digits)) < 0 || code.charAt(digits + 1) != '-') {
         return null;
      }
      int round = Integer.parseInt(code.substring(0, digits));
      List<List<String>> groups = new ArrayList<>();
      List<String> group = new ArrayList<>();
      int count = 0;
      // The limit keeps the empty name after a closing '-', so "a-" is a group left open, and is refused below.
      for (String part : code.substring(digits + 2).split("-", -1)) {
         if (part.isEmpty()) {
            if (group.isEmpty()) {
               return null;   // a group with no names
            }
            groups.add(group);
            group = new ArrayList<>();
            continue;
         }
         String name = name(part);
         if (name == null || ++count > MOST) {
            return null;
         }
         group.add(name);
      }
      if (round < 1 || group.isEmpty()) {
         return null;
      }
      groups.add(group);
      return new Handout(round, code.charAt(digits) == 'r', groups);
   }

   /** A name from its part of the code; null when the part has anything but letters, digits and whole escapes. */
   private static String name(String part) {
      byte[] bytes = new byte[part.length()];
      int length = 0;
      for (int i = 0; i < part.length(); i++) {
         char ch = part.charAt(i);
         if (ch == '.') {
            int high = i + 2 < part.length() ? Character.digit(part.charAt(i + 1), 16) : -1;
            int low = high < 0 ? -1 : Character.digit(part.charAt(i + 2), 16);
            if (low < 0) {
               return null;
            }
            bytes[length++] = (byte) (high * 16 + low);
            i += 2;
         } else if (ch < 128 && Character.isLetterOrDigit(ch)) {
            bytes[length++] = (byte) ch;
         } else {
            return null;
         }
      }
      String name = new String(bytes, 0, length, StandardCharsets.UTF_8).trim();
      return name.isEmpty() ? null : name;
   }

   /** The address of the page a link points at (without its ? query or # part), or null if the text is not a web address. */
   static String pageOf(String text) {
      if (!text.startsWith("http://") && !text.startsWith("https://")) {
         return null;
      }
      int end = 0;
      while (end < text.length() && text.charAt(end) != '?' && text.charAt(end) != '#') {
         end++;
      }
      return text.substring(0, end);
   }

   /**
    * What to send the class: a line per group ("Group 1: Alice (Leader), Bob (Scribe)") and, where the app runs on a
    * page, the link that shows the round there.
    */
   static String message(String page, int round, List<List<String>> groups, boolean roles, Topics topics) {
      StringBuilder text = new StringBuilder("Round ").append(round).append('\n');
      for (String line : GroupMaker.describe(groups, roles, topics)) {
         text.append(line.replace(" --- ", ": ")).append('\n');
      }
      if (page != null) {
         text.append("Find your name: ").append(page).append('?').append(PARAM).append(code(round, groups, roles)).append('\n');
      }
      return text.toString();
   }
}
