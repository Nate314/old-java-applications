package flappyBird;

/** Checks the corner button, the pause screen's row and the count before a resumed flight, at any shape of window. */
public final class PauseCheck {
   public static void main(String[] args) {
      int[][] sizes = {{1440, 810}, {960, 600}, {300, 520}, {390, 800}, {600, 600}, {1600, 400}};
      for (int[] size : sizes) {
         int width = size[0];
         int height = size[1];
         String at = width + "x" + height + ": ";
         int[] corner = Pause.corner(width, height);
         assert corner[0] >= 0 && corner[0] + corner[2] < width && corner[1] > 0 : at + "the corner button is on the screen";
         assert corner[2] >= 16 && corner[2] == corner[3] : at + "the corner button is round and big enough, " + corner[2];
         assert Pause.in(corner, corner[0] + corner[2] / 2, corner[1] + corner[3] / 2) : at + "its middle is a hit";
         assert !Pause.in(corner, corner[0] - 1, corner[1] + 1) && !Pause.in(corner, width / 2, height / 2) : at + "beside it flaps";
         // The score's digits (two of them at the height's ninth) and the title card's name stay clear of it.
         assert width / 2 + height / 9 < corner[0] || corner[1] + corner[3] < height / 6 - height / 9 * 8 / 10 : at + "the score is clear of it";
         int bird = height / 12;
         TitleCard card = new TitleCard(width, height, height / 3 - bird / 5, height / 3 + bird + bird / 5);
         assert corner[1] + corner[3] < card.titleY - card.u * 12 / 5 * 8 / 10 : at + "the title's name is under it";

         int[] screen = Pause.screen(width, height);
         int u = screen[0];
         int[][] row = GamePanel.overButtons(screen[1], screen[2], screen[3], u, true, false);
         assert row[GamePanel.DARE_BUTTON] == null : at + "no Dare while paused";
         assert screen[1] >= 0 && screen[1] + screen[3] <= width : at + "the row fits across";
         assert corner[1] + corner[3] < screen[4] - u * 12 / 5 : at + "Paused is under the corner";
         assert screen[5] > screen[4] && screen[5] + u / 2 < screen[2] : at + "title, line, then the row";
         assert screen[2] + u * 7 / 2 < height * 7 / 8 : at + "the hint is above the ground";
         for (int i = 0; i < GamePanel.DARE_BUTTON; i++) {
            assert GamePanel.overHit(row, row[i][0] + 1, row[i][1] + row[i][3] / 2) == i : at + "button " + i + " is hit";
         }
         assert GamePanel.overHit(row, width / 2, screen[4]) == -1 : at + "a press on the title resumes";
      }

      for (double sps : new double[]{120.0, 60.0, 30.0}) {
         int all = (int)(sps * Pause.COUNT_SECONDS);
         assert Pause.count(all, sps) == 3 : "the count starts at 3";
         assert Pause.count(1, sps) == 1 : "it ends on 1";
         assert Pause.count(0, sps) == 0 && Pause.count(-1, sps) == 0 : "then the flight is on";
         int last = 3;
         int[] seen = new int[4];
         for (int left = all; left > 0; left--) {
            int n = Pause.count(left, sps);
            assert n == last || n == last - 1 : "it counts down one at a time";
            last = n;
            seen[n]++;
            float part = Pause.countPart(left, sps);
            assert part >= 0.0F && part <= 1.0F : "each number runs from 0 to 1, " + part;
         }
         assert seen[3] == seen[2] && seen[2] == seen[1] : "each number gets the same time";
      }
      System.out.println("PauseCheck passed");
   }
}
