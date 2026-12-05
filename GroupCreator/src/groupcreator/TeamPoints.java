package groupcreator;

import java.util.ArrayList;
import java.util.List;

/**
 * Team points for the newest round's groups, for a quiz or a challenge: a score per group (kept with the class as
 * {@code points=3,0,2}), a point more or less, the groups in the lead, and the line the header says about them.
 */
final class TeamPoints {
   /** A group's score is never more than this. */
   static final int MAX = 999;
   private final List<Integer> scores = new ArrayList<>();
   /** The groups given a point, in order, so the newest can be taken back (not kept in the file). */
   private final List<Integer> given = new ArrayList<>();

   int of(int group) {
      return group >= 0 && group < scores.size() ? scores.get(group) : 0;
   }

   /** A point for the group. False when it is at {@link #MAX}. */
   boolean add(int group) {
      if (group < 0 || of(group) >= MAX) {
         return false;
      }
      while (scores.size() <= group) {
         scores.add(0);
      }
      scores.set(group, scores.get(group) + 1);
      given.add(group);
      return true;
   }

   /** A point less for the group (never below 0). False when it had none. */
   boolean remove(int group) {
      if (of(group) == 0) {
         return false;
      }
      scores.set(group, scores.get(group) - 1);
      return true;
   }

   /** Takes back the newest point given (skipping groups a minus has emptied), and returns its group, or -1 when there is none. */
   int takeBack() {
      while (!given.isEmpty()) {
         int group = given.remove(given.size() - 1);
         if (of(group) > 0) {
            scores.set(group, scores.get(group) - 1);
            return group;
         }
      }
      return -1;
   }

   boolean isEmpty() {
      for (int score : scores) {
         if (score > 0) {
            return false;
         }
      }
      return true;
   }

   void clear() {
      scores.clear();
      given.clear();
   }

   /** The groups (of the first {@code count}) with the highest score, when it is above 0. */
   List<Integer> leaders(int count) {
      int top = 0;
      for (int c = 0; c < count; c++) {
         top = Math.max(top, of(c));
      }
      List<Integer> leaders = new ArrayList<>();
      for (int c = 0; top > 0 && c < count; c++) {
         if (of(c) == top) {
            leaders.add(c);
         }
      }
      return leaders;
   }

   /** "Group 2 leads with 5 points, Group 1 has 3." for the header, or null before any point. */
   String standing(int count) {
      List<Integer> leaders = leaders(count);
      if (leaders.isEmpty()) {
         return null;
      }
      int top = of(leaders.get(0));
      String points = top + (top == 1 ? " point" : " points");
      if (leaders.size() == count && count > 1) {
         return "All groups are level on " + points + ".";
      }
      if (leaders.size() > 1) {
         List<String> numbers = new ArrayList<>();
         for (int c : leaders) {
            numbers.add(String.valueOf(c + 1));
         }
         String last = numbers.remove(numbers.size() - 1);
         return "Groups " + String.join(", ", numbers) + " and " + last + " share the lead with " + points + ".";
      }
      int second = -1;
      for (int c = 0; c < count; c++) {
         if (c != leaders.get(0) && (second < 0 || of(c) > of(second))) {
            second = c;
         }
      }
      String line = "Group " + (leaders.get(0) + 1) + " leads with " + points;
      return second < 0 || of(second) == 0 ? line + "." : line + ", then Group " + (second + 1) + " with " + of(second) + ".";
   }

   /** The first {@code count} groups, most points first (a tie in group order): the order of the results' podium. */
   List<Integer> ranking(int count) {
      List<Integer> ranking = new ArrayList<>();
      for (int c = 0; c < count; c++) {
         int at = 0;
         while (at < ranking.size() && of(ranking.get(at)) >= of(c)) {
            at++;
         }
         ranking.add(at, c);
      }
      return ranking;
   }

   /** The group's place among the first {@code count}: 1 + the groups with more points, so tied groups share a place. */
   int place(int group, int count) {
      int place = 1;
      for (int c = 0; c < count; c++) {
         if (of(c) > of(group)) {
            place++;
         }
      }
      return place;
   }

   /** "1st", "2nd", "3rd", "4th"... "11th", "12th", "13th", "21st". */
   static String ordinal(int n) {
      int ten = n % 100 / 10 == 1 ? 0 : n % 10;
      return n + (ten == 1 ? "st" : ten == 2 ? "nd" : ten == 3 ? "rd" : "th");
   }

   /** The results' line: "Group 2 wins with 5 points!", a shared first place, or a draw; null before any point. */
   String winners(int count) {
      List<Integer> leaders = leaders(count);
      if (leaders.isEmpty()) {
         return null;
      }
      int top = of(leaders.get(0));
      String points = top + (top == 1 ? " point" : " points");
      if (leaders.size() == count && count > 1) {
         return "A draw: every group finishes on " + points + "!";
      }
      if (leaders.size() == 1) {
         return "Group " + (leaders.get(0) + 1) + " wins with " + points + "!";
      }
      List<String> numbers = new ArrayList<>();
      for (int c : leaders) {
         numbers.add(String.valueOf(c + 1));
      }
      String last = numbers.remove(numbers.size() - 1);
      return "Groups " + String.join(", ", numbers) + " and " + last + " share first place with " + points + "!";
   }

   /** The file's {@code points=} value: each group's score, in group order. */
   String text() {
      StringBuilder text = new StringBuilder();
      for (int i = 0; i < scores.size(); i++) {
         text.append(i > 0 ? "," : "").append(scores.get(i));
      }
      return text.toString();
   }

   /** Reads a {@code points=} value; a bad one leaves no points. */
   void load(String value) {
      clear();
      try {
         for (String score : value.split(",")) {
            scores.add(Math.max(0, Math.min(MAX, Integer.parseInt(score.trim()))));
         }
      } catch (NumberFormatException e) {
         scores.clear();
      }
   }
}
