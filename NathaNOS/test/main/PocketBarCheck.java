package main;

import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Checks where the taskbar goes on a phone-sized screen. Run with -ea. */
public class PocketBarCheck {
   public static void main(String[] args) {
      // Phone-sized: upright, on its side, and the 400 px wide page. Not a small desktop.
      assert PocketBar.fits(390, 776) && PocketBar.fits(800, 366) && PocketBar.fits(400, 600);
      assert !PocketBar.fits(900, 600) && !PocketBar.fits(600, 500) && !PocketBar.fits(1920, 1080);

      List<Rectangle> none = new ArrayList<>();
      assert PocketBar.dock(none, 390, 776, 38) == null : "nothing open: the taskbar stays on the desktop";
      // A window above the taskbar leaves it where it is, even one that ends exactly on its top edge.
      assert PocketBar.dock(Arrays.asList(new Rectangle(0, 0, 390, 738)), 390, 776, 38) == null;
      // A window as big as the screen plus its frame (Minesweeper on a phone): the taskbar goes right under it, as wide.
      Rectangle dock = PocketBar.dock(Arrays.asList(new Rectangle(0, 0, 398, 808)), 390, 776, 38);
      assert new Rectangle(0, 808, 398, 38).equals(dock) : dock;
      // Two windows: under the lowest, as wide as the widest; the one clear of the taskbar does not count.
      dock = PocketBar.dock(Arrays.asList(new Rectangle(0, 0, 398, 808), new Rectangle(10, 20, 300, 760), new Rectangle(0, 0, 900, 100)), 390, 776, 38);
      assert new Rectangle(0, 808, 398, 38).equals(dock) : dock;
      // A narrow window over the taskbar: the bar is never narrower than the screen, nor higher than its bottom edge.
      dock = PocketBar.dock(Arrays.asList(new Rectangle(40, 700, 200, 60)), 390, 776, 38);
      assert new Rectangle(0, 776, 390, 38).equals(dock) : dock;
      // A window placed above the screen is drawn at its top edge, so that is where its bottom is measured from.
      dock = PocketBar.dock(Arrays.asList(new Rectangle(-4, -30, 398, 808)), 390, 776, 38);
      assert new Rectangle(0, 808, 398, 38).equals(dock) : dock;
      // A window wholly off the screen covers nothing.
      assert PocketBar.dock(Arrays.asList(new Rectangle(500, 0, 300, 900)), 390, 776, 38) == null;
      System.out.println("PocketBarCheck passed");
   }
}
