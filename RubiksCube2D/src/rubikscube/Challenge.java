package rubikscube;

import java.util.ArrayList;
import java.util.List;

/**
 * A friend's dare: a level's mix and the moves the sender took to turn it back. It rides in the page address as
 * {@code ?cube=<level>.<moves>.<mix>}, the mix two base-36 digits a move (face, key and square as one number of 216),
 * so the friend gets the very same cube, not one mixed again at random.
 */
final class Challenge {
   static final String PARAM = "cube=";
   /** As many mixing moves as a level's mix can take (20 x 20 + 50 ticks for level 20). */
   private static final int MAX_MIX = 450;
   final int level;
   final int moves;
   final List<String[]> mix;

   Challenge(int level, int moves, List<String[]> mix) {
      this.level = level;
      this.moves = moves;
      this.mix = mix;
   }

   /** The address's value: level, moves and the mix. */
   String code() {
      StringBuilder text = new StringBuilder().append(this.level).append('.').append(this.moves).append('.');
      for (String[] move : this.mix) {
         int n = (CubeGeometry.faceIndex(move[0]) * 4 + index(CubeGeometry.KEYS, move[1])) * 9 + Integer.parseInt(move[2]) - 1;
         text.append(Character.forDigit(n / 36, 36)).append(Character.forDigit(n % 36, 36));
      }
      return text.toString();
   }

   /** What Send copies: a dare in words, then the link (the page's own query and fragment left off). */
   String message(String page) {
      return "I turned level " + this.level + " of Rubik's Cube back in " + this.moves + (this.moves == 1 ? " move" : " moves")
            + ". Can you beat that on the very same cube? " + page.split("[?#]")[0] + '?' + PARAM + this.code();
   }

   /** The dare in a page address ({@code ...?cube=...}), or null when there is none or it is damaged. */
   static Challenge from(String page) {
      if (page == null) {
         return null;
      }
      int start = page.indexOf("?" + PARAM);
      start = start >= 0 ? start : page.indexOf("&" + PARAM);
      if (start < 0) {
         return null;
      }
      String[] parts = page.substring(start + 1 + PARAM.length()).split("[&#]", 2)[0].split("\\.");
      try {
         if (parts.length != 3 || parts[0].length() > 2 || parts[1].length() > 4 || parts[2].isEmpty()
               || parts[2].length() % 2 != 0 || parts[2].length() > 2 * MAX_MIX) {
            return null;
         }
         int level = Integer.parseInt(parts[0]);
         int moves = Integer.parseInt(parts[1]);
         if (level < 1 || level > LevelRecords.LEVELS || moves < 1) {
            return null;
         }
         List<String[]> mix = new ArrayList<>();
         for (int i = 0; i < parts[2].length(); i += 2) {
            int n = Integer.parseInt(parts[2].substring(i, i + 2), 36);
            if (n < 0 || n >= 6 * 4 * 9) {
               return null;
            }
            mix.add(new String[]{CubeGeometry.FACE_COLORS[n / 36], CubeGeometry.KEYS[n / 9 % 4], String.valueOf(n % 9 + 1)});
         }
         return new Challenge(level, moves, mix);
      } catch (NumberFormatException e) {
         return null;
      }
   }

   private static int index(String[] names, String name) {
      for (int i = 0; i < names.length; i++) {
         if (names[i].equals(name)) {
            return i;
         }
      }
      throw new IllegalArgumentException(name);
   }
}
