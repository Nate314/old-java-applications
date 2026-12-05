package circlewindow;

import java.awt.Color;
import java.awt.Rectangle;
import java.util.Arrays;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Self-check for morph matching, drawn shapes and the drawing pad. Run with java -ea (headless is fine). */
public class MorphCheck {
   public static void main(String[] args) {
      // Matching: every wanted rectangle gets one, each used once while any are left, the nearest first.
      List<Rectangle> have = Arrays.asList(new Rectangle(0, 0, 10, 10), new Rectangle(90, 0, 10, 10), new Rectangle(0, 90, 10, 10));
      List<Rectangle> mirrored = Arrays.asList(new Rectangle(500, 590, 10, 10), new Rectangle(590, 500, 10, 10), new Rectangle(500, 500, 10, 10));
      int[] m = Morph.match(mirrored, have, false);
      check(Arrays.equals(m, new int[] {2, 1, 0}), "same places in their shapes pair up, wherever the shapes are: " + Arrays.toString(m));

      List<Rectangle> more = Arrays.asList(new Rectangle(0, 0, 5, 5), new Rectangle(5, 0, 5, 5), new Rectangle(95, 0, 5, 5),
         new Rectangle(0, 95, 5, 5), new Rectangle(50, 50, 5, 5));
      m = Morph.match(more, have, false);
      Set<Integer> used = new HashSet<>();
      for (int s : m) {
         check(s >= 0 && s < have.size(), "every new window has a source");
         used.add(s);
      }
      check(used.size() == have.size(), "with more windows wanted, every old one is reused");

      m = Morph.match(have, more, false);
      check(new HashSet<>(Arrays.asList(m[0], m[1], m[2])).size() == 3, "with fewer wanted, no source is shared");
      check(Morph.match(have, Arrays.asList(), false).length == 3 && Morph.match(have, Arrays.asList(), false)[0] == -1, "nothing to match gives -1");
      check(Morph.match(Arrays.asList(), have, false).length == 0, "nothing wanted gives nothing");

      // Button pictures: every shape fits its 30 x 20 box, touching two opposite sides, and an empty one is empty.
      for (String shape : Shapes.ALL) {
         List<Rectangle> fitted = Shapes.fit(Shapes.build(shape, 120, "9:30", smileCells(), 0, 0, Integer.MAX_VALUE), 30, 20);
         Rectangle box = new Rectangle(0, 0, 30, 20);
         Rectangle area = new Rectangle(fitted.get(0));
         for (Rectangle r : fitted) {
            check(box.contains(r), shape + " picture stays in its box: " + r);
            area.add(r);
         }
         check(area.width == 30 || area.height == 20, shape + " picture fills its box one way: " + area);
      }
      check(Shapes.fit(Arrays.asList(), 30, 20).isEmpty(), "an empty drawing has an empty picture");

      // Drawing: the smile builds a few dozen windows inside the size asked for; an empty pad builds none.
      DrawPad pad = new DrawPad(t -> Color.BLUE, () -> { });
      pad.smile();
      List<Rectangle> smile = Shapes.build(Shapes.DRAW, 200, "", pad.cells(), 500, 400, 900);
      check(smile.size() > 5 && smile.size() < 80, "smile is " + smile.size() + " windows");
      Rectangle area = new Rectangle(smile.get(0));
      for (Rectangle r : smile) {
         area.add(r);
      }
      check(area.width <= 200 && area.height <= 200 && area.contains(500, 400), "smile fits and is centered: " + area);
      check(Shapes.build(Shapes.DRAW, 200, "", new int[DrawPad.CELLS][DrawPad.CELLS], 500, 400, 900).isEmpty(), "empty pad, no windows");

      // The pad's saved text round-trips, and damaged text reads as far as it goes.
      String text = pad.text();
      DrawPad copy = new DrawPad(t -> Color.BLUE, () -> { });
      copy.setText(text);
      check(copy.text().equals(text), "drawing round-trips");
      copy.setText("##/x");
      check(copy.cells()[0][0] == 1 && copy.cells()[0][1] == 1 && copy.cells()[0][2] == 0 && copy.cells()[1][0] == 0, "short rows read what is there");
      // Paints: a cell keeps its paint when saved, and windows never join across two inks.
      copy.setText("#22/#33/9a");
      check(copy.text().startsWith("#22................./#33................./...................."), "paints are saved as their digits, unknown ones as empty: " + copy.text().substring(0, 62));
      List<Rectangle> painted = Shapes.build(Shapes.DRAW, 200, "", copy.cells(), 500, 400, 900);
      int[] inks = new int[DrawPad.PAINTS.length];
      for (Rectangle r : painted) {
         inks[((Shapes.Piece)r).ink] += r.width * r.height;
      }
      check(painted.size() == 3 && inks[1] == 200 && inks[2] == 200 && inks[3] == 200, "one window per ink, each of two cells: " + painted);
      // Flipbook: the first drawing winks in a second frame, every frame saves, an old one-frame save reads as one.
      check(pad.frameCount() == 2 && pad.frame() == 0, "the first drawing has two frames");
      int[][] open = pad.cells();
      pad.goTo(1);
      check(!Arrays.deepEquals(open, pad.cells()), "the second frame differs (a wink)");
      List<Rectangle> wink = Shapes.build(Shapes.DRAW, 200, "", pad.cells(), 500, 400, 900);
      int[] turn = Morph.match(wink, smile, true);
      int kept = 0;
      int shared = 0;
      for (int i = 0; i < wink.size(); i++) {
         if (smile.contains(wink.get(i))) {
            shared++;
            kept += smile.get(turn[i]).equals(wink.get(i)) ? 1 : 0;
         }
      }
      check(shared > 0 && kept == shared, "turning the page keeps " + kept + " of " + shared + " unchanged windows still");
      check(text.contains("|") && text.split("\\|").length == 2, "both frames are saved");
      copy.setText(text);
      check(copy.frameCount() == 2 && copy.frame() == 0 && copy.text().equals(text), "frames round-trip");
      String oneFrame = text.substring(0, text.indexOf('|'));
      copy.setText(oneFrame);
      check(copy.frameCount() == 1 && copy.text().equals(oneFrame), "an older one-frame save reads as one frame");
      check(copy.addFrame() && copy.frameCount() == 2 && copy.frame() == 1 && Arrays.deepEquals(copy.cells(), open),
         "+ adds a copy of the frame after it and shows it");
      check(copy.deleteFrame() && copy.frameCount() == 1 && copy.frame() == 0, "Delete removes the frame shown");
      check(!copy.deleteFrame(), "the last frame stays");
      while (copy.addFrame()) {
         // Fill the flipbook.
      }
      check(copy.frameCount() == DrawPad.MAX_FRAMES, "a flipbook holds " + DrawPad.MAX_FRAMES + " frames");
      copy.goTo(DrawPad.MAX_FRAMES);
      check(copy.frame() == 0, "playing past the last frame goes back to the first");
      int[] changes = {0};
      DrawPad counted = new DrawPad(t -> Color.BLUE, () -> changes[0]++);
      counted.clear();
      check(changes[0] == 1, "clear tells the window");
      // Clock: a desk clock's time, and from one second to the next the digits that did not change keep their windows.
      check("9:05:07".equals(Shapes.clockText(new Date(2026 - 1900, 0, 1, 21, 5, 7))), "clock text at 21:05:07");
      check("12:00:00".equals(Shapes.clockText(new Date(2026 - 1900, 0, 1, 0, 0, 0))), "clock text at midnight");
      check(PixelFont.has(':') && PixelFont.lit(':', 2, 1) && !PixelFont.lit(':', 2, 3), "the font has a colon");
      List<Rectangle> before = Shapes.build(Shapes.CLOCK, 200, "12:34:56", null, 500, 400, 900);
      List<Rectangle> after = Shapes.build(Shapes.CLOCK, 200, "12:34:51", null, 500, 400, 900);
      int[] tick = Morph.match(after, before, true);
      int stayed = 0;
      int same = 0;
      for (int i = 0; i < after.size(); i++) {
         if (before.contains(after.get(i))) {
            same++;
            stayed += before.get(tick[i]).equals(after.get(i)) ? 1 : 0;
         }
      }
      check(same > 20 && stayed == same, "a tick keeps " + stayed + " of the " + same + " windows that did not change");
      // Size track: its ends are the smallest and largest sizes, past them it stays there, and a knob drawn at a
      // size reads back as that size.
      check(SizeSlider.valueAt(0, 150, 400) == SizeSlider.MIN, "left end is the smallest size");
      check(SizeSlider.valueAt(150, 150, 400) == 400 && SizeSlider.valueAt(999, 150, 400) == 400, "right end is the largest");
      check(SizeSlider.valueAt(-50, 150, 400) == SizeSlider.MIN, "left of the track stays at the smallest");
      for (int size = SizeSlider.MIN; size <= 400; size += 13) {
         int back = SizeSlider.valueAt(SizeSlider.xOf(size, 150, 400), 150, 400);
         check(Math.abs(back - size) <= 3, "the knob at " + size + " reads back as " + back);
      }
      // Size track keys: arrows step a fiftieth (at least 1), pages five steps, Home/End the ends, never past them.
      check(SizeSlider.stepped(200, java.awt.event.KeyEvent.VK_RIGHT, 510) == 210, "Right steps up");
      check(SizeSlider.stepped(200, java.awt.event.KeyEvent.VK_DOWN, 510) == 190, "Down steps down");
      check(SizeSlider.stepped(200, java.awt.event.KeyEvent.VK_PAGE_UP, 510) == 250, "Page Up takes five steps");
      check(SizeSlider.stepped(200, java.awt.event.KeyEvent.VK_HOME, 510) == SizeSlider.MIN, "Home is the smallest");
      check(SizeSlider.stepped(200, java.awt.event.KeyEvent.VK_END, 510) == 510, "End is the largest");
      check(SizeSlider.stepped(505, java.awt.event.KeyEvent.VK_PAGE_UP, 510) == 510, "never past the largest");
      check(SizeSlider.stepped(12, java.awt.event.KeyEvent.VK_LEFT, 20) == 11, "a short track still steps by 1");
      check(SizeSlider.stepped(200, java.awt.event.KeyEvent.VK_A, 510) == 200, "other keys leave it");
      // Color buttons: each strip runs from its colors' start to their end.
      check(CircleCreatorWindow.shade("Blue", 0).equals(CircleCreatorWindow.shade("Blue", 1)), "blue is one color");
      check(!CircleCreatorWindow.shade("Rainbow", 0).equals(CircleCreatorWindow.shade("Rainbow", 1)), "the rainbow changes");
      // Where the creator window stands: at the side only when that gives the shape a much bigger square.
      check(CircleCreatorWindow.atSide(800, 366, 380, 203), "a phone on its side puts the controls at the left");
      check(CircleCreatorWindow.atSide(800, 366, 620, 324), "and the drawing pad too");
      check(!CircleCreatorWindow.atSide(390, 776, 380, 203), "an upright phone keeps them on top");
      check(!CircleCreatorWindow.atSide(1920, 1040, 380, 203), "so does a desktop screen");
      check(!CircleCreatorWindow.atSide(1366, 728, 380, 203), "and a laptop's");

      System.out.println("MorphCheck: all checks passed");
   }

   private static int[][] smileCells() {
      DrawPad pad = new DrawPad(t -> Color.BLUE, () -> { });
      pad.smile();
      return pad.cells();
   }

   private static void check(boolean ok, String what) {
      if (!ok) {
         throw new AssertionError(what);
      }
   }
}
