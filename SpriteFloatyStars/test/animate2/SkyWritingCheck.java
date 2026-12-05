package animate2;

import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Arrays;
import java.util.List;

/** Self-check for Mode 7, Sky writing: wrapping, typing, stars finding their letters and coming back after a fling. Run with java -ea. */
public class SkyWritingCheck {
   private static final int W = 800;
   private static final int H = 600;

   public static void main(String[] args) throws Exception {
      // Cleaning and wrapping.
      check(SkyWriting.clean("hi  there~!").equals("HI THERE!"), "clean upper-cases, drops what the font lacks and doubled spaces");
      check(SkyWriting.clean(" x").equals("X"), "no leading space");
      List<String> one = SkyWriting.wrap("HELLO", W, H);
      check(one.equals(Arrays.asList("HELLO")), "a short word stays on one line: " + one);
      List<String> two = SkyWriting.wrap("HAPPY BIRTHDAY SAM", W, H);
      check(two.size() >= 2, "a long message wraps: " + two);
      check(SkyWriting.dotSize(two, W, H) > SkyWriting.dotSize(Arrays.asList("HAPPY BIRTHDAY SAM"), W, H), "wrapping makes the letters bigger");
      check(SkyWriting.wrap("HI ", W, H).get(0).equals("HI "), "a trailing space is kept for the caret");

      // The stars settle into HELLO: every star has a place in a lit dot, and gets there.
      StarField field = field();
      SkyWriting sky = field.skyWriting();
      check(field.mode() == StarField.SKY_WRITING && field.trails(), "Sky writing opens with the trails on");
      check(field.hintVisible(), "Sky writing shows its help");
      check(sky.text().equals(SkyWriting.FIRST_MESSAGE), "the first message");
      run(field, 4.0);
      check(sky.settled(0.8), "the stars settle into their letters");
      for (int star = 0; star < field.starCount; star++) {
         check(sky.hasPlace(star), "star " + star + " has a place");
      }
      // The places lie on the letters: the middle of HELLO's H has no dot, the H's crossbar does.
      double[] box = box(field);
      double dot = (box[1] - box[0]) / 28.0; // HELLO is 29 dots across, 28 between the first and last dots' middles
      double middle = (box[2] + box[3]) / 2.0;
      check(box[1] - box[0] > W * 0.6, "HELLO spans most of the width (" + (int)(box[1] - box[0]) + " px)");
      check(near(field, box[0] + 2 * dot, middle, 0.45 * dot) > 0, "the H's crossbar has stars");
      check(near(field, box[0] + 2 * dot, middle - 2 * dot, 0.45 * dot) == 0, "the H is open above its crossbar");

      // A fling scatters them; they come back.
      field.startPull(W / 2.0, H / 2.0);
      run(field, 1.0);
      field.release(W / 2.0, H / 2.0);
      field.pointer(W / 2.0, H / 2.0, false); // the pointer leaves, so its wake does not hold stars off the middle
      run(field, 0.3);
      check(!sky.settled(0.8), "a fling scatters the letters");
      run(field, 6.0);
      check(sky.settled(0.8), "the stars find their letters again");

      // Typing: only while writing (the window routes keys), letters go on, Backspace takes off, the cap holds.
      sky.startWriting();
      check(sky.writing(), "Enter starts writing");
      sky.type('!');
      sky.type('\n');
      sky.type('~');
      check(sky.text().equals("HELLO!"), "a letter goes on, a control or unknown key does not: " + sky.text());
      sky.type('\b');
      sky.type('\b');
      check(sky.text().equals("HELL"), "Backspace erases");
      for (int i = 0; i < 60; i++) {
         sky.type('A');
      }
      check(sky.text().length() == SkyWriting.MAX_LENGTH, "at most " + SkyWriting.MAX_LENGTH + " letters");
      for (int i = 0; i < 60; i++) {
         sky.type('\b');
      }
      check(sky.text().isEmpty(), "all erased");
      run(field, 0.1);
      for (int star = 0; star < field.starCount; star++) {
         check(!sky.hasPlace(star), "no message: no places");
      }
      run(field, 4.0);
      double[] spread = box(field);
      check(spread[1] - spread[0] > W * 0.8 && spread[3] - spread[2] > H * 0.8, "no message: the stars spread over the sky");
      for (char c : "WE MISSED YOU".toCharArray()) {
         sky.type(c);
      }
      sky.stopWriting();
      check(!sky.writing(), "Enter keeps the message");
      run(field, 5.0);
      check(sky.settled(0.8), "a new message settles");

      // More stars and fewer: every one gets a place.
      field.addStar();
      field.removeStar();
      field.removeStar();
      run(field, 0.1);
      for (int star = 0; star < field.starCount; star++) {
         check(sky.hasPlace(star), "after a change in stars, star " + star + " has a place");
      }

      // The message is kept between runs.
      File file = File.createTempFile("skywriting", ".txt");
      file.delete(); // no file yet: the first message
      file.deleteOnExit();
      SkyWriting saved = new SkyWriting(field, file, null);
      saved.startWriting();
      saved.type('\b');
      saved.type('S');
      saved.stopWriting();
      check(new SkyWriting(field, file, null).text().equals("HELLS"), "the message reads back");

      // The picture is kept between runs too, and the next Sky writing opens on it with Draw off.
      File pictureFile = File.createTempFile("skypicture", ".txt");
      pictureFile.delete();
      pictureFile.deleteOnExit();
      SkyWriting drawer = new SkyWriting(field, null, pictureFile);
      drawer.toggleDrawing();
      drawer.startStroke(100, 300);
      drawer.drawTo(700, 300);
      drawer.endStroke();
      drawer.startStroke(400, 100);
      drawer.drawTo(400, 500);
      drawer.endStroke();
      check(pictureFile.exists(), "a line drawn is kept");
      SkyWriting reopened = new SkyWriting(field, null, pictureFile);
      check(reopened.hasDrawing() && !reopened.drawing() && reopened.pictureNow(), "the next Sky writing opens on the picture");
      double[] span = places(field, reopened);
      check(span[0] < 110 && span[1] > 690 && span[2] < 110 && span[3] > 490, "the kept picture has both its lines: " + Arrays.toString(span));
      reopened.undo();
      check(new SkyWriting(field, null, pictureFile).hasDrawing(), "Undo keeps what is left");
      reopened.undo();
      check(!pictureFile.exists() && !new SkyWriting(field, null, pictureFile).hasDrawing(), "with every line undone the next visit opens on the message");
      try (java.io.Writer writer = new java.io.FileWriter(pictureFile)) {
         writer.write("not a picture\n0.5,0.5 2,2 x,y 0.25\n\n");
      } catch (java.io.IOException e) {
         throw new AssertionError(e);
      }
      SkyWriting odd = new SkyWriting(field, null, pictureFile);
      span = places(field, odd);
      check(odd.hasDrawing() && Math.abs(span[0] - W / 2.0) < 20 && Math.abs(span[2] - H / 2.0) < 20, "a kept picture skips what is not a point: " + Arrays.toString(span));
      pictureFile.delete();

      // Draw: with Draw on a drag lays a line instead of pulling, and the stars leave the letters to line up along it.
      field = field();
      sky = field.skyWriting();
      StarHand hand = new StarHand(field);
      run(field, 12.0);
      field.key(KeyEvent.VK_D);
      check(sky.drawing() && field.hintVisible(), "D turns Draw on and brings the help back");
      hand.mousePressed(mouse(field, MouseEvent.MOUSE_PRESSED, 100, 300));
      check(!field.pulling(), "a press with Draw on does not pull the stars");
      for (int x = 110; x <= 700; x += 10) {
         hand.mouseDragged(mouse(field, MouseEvent.MOUSE_DRAGGED, x, 300));
      }
      hand.mouseReleased(mouse(field, MouseEvent.MOUSE_RELEASED, 700, 300));
      check(sky.hasDrawing(), "the drag drew a line");
      run(field, 4.0);
      check(sky.settled(0.8), "the stars settle along the line");
      box = box(field);
      check(box[0] < 110 && box[1] > 690, "the stars' places run the length of the line: " + box[0] + " to " + box[1]);
      check(box[2] > 290 && box[3] < 310, "and lie on it: " + box[2] + " to " + box[3]);
      // In a window half the size the line is half as long.
      field.advance(0.015, W / 2, H / 2);
      box = box(field);
      check(box[1] < 360 && box[3] < 160, "the drawing keeps its shape in a smaller window: " + box[1] + ", " + box[3]);
      field.advance(0.015, W, H);
      // A second line, then Undo twice: the second goes, then the first, and the letters are back.
      hand.mousePressed(mouse(field, MouseEvent.MOUSE_PRESSED, 400, 100));
      hand.mouseDragged(mouse(field, MouseEvent.MOUSE_DRAGGED, 400, 500));
      hand.mouseReleased(mouse(field, MouseEvent.MOUSE_RELEASED, 400, 500));
      box = box(field);
      check(box[2] < 110 && box[3] > 490, "a second line shares the stars: " + box[2] + " to " + box[3]);
      field.key(KeyEvent.VK_Z);
      box = box(field);
      check(sky.hasDrawing() && box[2] > 290 && box[3] < 310, "Undo takes the last line away");
      field.key(KeyEvent.VK_Z);
      box = box(field);
      check(!sky.hasDrawing() && box[3] - box[2] > 40, "Undo again and the stars go back to the message");
      // Draw off: a press pulls again. Write puts the drawing away.
      hand.mousePressed(mouse(field, MouseEvent.MOUSE_PRESSED, 100, 300));
      hand.mouseReleased(mouse(field, MouseEvent.MOUSE_RELEASED, 100, 300));
      field.key(KeyEvent.VK_D);
      check(!sky.drawing() && sky.hasDrawing(), "Draw off keeps the picture");
      hand.mousePressed(mouse(field, MouseEvent.MOUSE_PRESSED, 100, 300));
      check(field.pulling(), "with Draw off a press pulls the stars");
      hand.mouseReleased(mouse(field, MouseEvent.MOUSE_RELEASED, 100, 300));
      field.key(KeyEvent.VK_ENTER);
      check(sky.writing() && !sky.hasDrawing(), "Write puts the drawing away for the message");
      field.key(KeyEvent.VK_ENTER);
      // A scribble past the most points there may be still lays out.
      field.key(KeyEvent.VK_D);
      hand.mousePressed(mouse(field, MouseEvent.MOUSE_PRESSED, 10, 10));
      for (int i = 0; i < SkyWriting.MAX_POINTS + 500; i++) {
         hand.mouseDragged(mouse(field, MouseEvent.MOUSE_DRAGGED, i % 2 == 0 ? 700 : 10, 10 + i % 500));
      }
      run(field, 0.1);
      check(sky.hasPlace(0), "a long scribble still gives the stars places");
      field.key(KeyEvent.VK_D);
      sky = field().skyWriting();

      // Show: with a picture and Draw off, the stars take turns between the message and the picture, message first.
      field = field();
      sky = field.skyWriting();
      hand = new StarHand(field);
      field.key(KeyEvent.VK_O);
      check(!sky.showing(), "no Show without a picture");
      field.key(KeyEvent.VK_D);
      hand.mousePressed(mouse(field, MouseEvent.MOUSE_PRESSED, 100, 300));
      hand.mouseDragged(mouse(field, MouseEvent.MOUSE_DRAGGED, 700, 300));
      hand.mouseReleased(mouse(field, MouseEvent.MOUSE_RELEASED, 700, 300));
      field.key(KeyEvent.VK_D);
      field.key(KeyEvent.VK_O);
      check(sky.showing() && !sky.pictureNow(), "O starts Show on the message");
      run(field, 2.0);
      box = box(field);
      check(box[3] - box[2] > 40, "the stars go back to the letters: " + box[2] + " to " + box[3]);
      run(field, SkyWriting.SHOW_SECONDS);
      box = box(field);
      check(sky.pictureNow() && box[2] > 290 && box[3] < 310, "then to the picture: " + box[2] + " to " + box[3]);
      run(field, SkyWriting.SHOW_SECONDS);
      check(!sky.pictureNow(), "and back to the message");
      field.key(KeyEvent.VK_O);
      check(!sky.showing() && sky.pictureNow(), "O again stops Show on the picture");
      field.key(KeyEvent.VK_O);
      field.key(KeyEvent.VK_D);
      check(!sky.showing() && sky.pictureNow(), "Draw stops Show, so the picture being drawn on is in view");
      field.key(KeyEvent.VK_D);
      field.key(KeyEvent.VK_ENTER);
      check(!sky.showing() && !sky.hasDrawing(), "Write puts the picture and Show away");
      field.key(KeyEvent.VK_ENTER);

      // It draws, caret and all.
      BufferedImage image = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
      Graphics2D g2 = image.createGraphics();
      sky.startWriting();
      sky.drawStars(g2);
      sky.drawCaret(g2);
      g2.dispose();

      System.out.println("SkyWritingCheck: all checks passed");
   }

   private static MouseEvent mouse(StarField field, int id, int x, int y) {
      return new MouseEvent(field, id, 0, 0, x, y, 1, false, MouseEvent.BUTTON1);
   }

   private static StarField field() {
      return new StarField(StarField.SKY_WRITING, new Dimension(W, H), 600, 20, false);
   }

   private static void run(StarField field, double seconds) {
      for (double t = 0; t < seconds; t += 0.015) {
         field.advance(0.015, W, H);
      }
   }

   /** Left, right, top and bottom of the stars' places (or of the stars, when they have none). */
   private static double[] box(StarField field) {
      double[] box = {Double.MAX_VALUE, -Double.MAX_VALUE, Double.MAX_VALUE, -Double.MAX_VALUE};
      SkyWriting sky = field.skyWriting();
      for (int star = 0; star < field.starCount; star++) {
         double x = sky.hasPlace(star) ? sky.placeX(star) : field.centerX(star);
         double y = sky.hasPlace(star) ? sky.placeY(star) : field.centerY(star);
         box[0] = Math.min(box[0], x);
         box[1] = Math.max(box[1], x);
         box[2] = Math.min(box[2], y);
         box[3] = Math.max(box[3], y);
      }
      return box;
   }

   /** Left, right, top and bottom of the places {@code sky} gives the field's stars. */
   private static double[] places(StarField field, SkyWriting sky) {
      double[] box = {Double.MAX_VALUE, -Double.MAX_VALUE, Double.MAX_VALUE, -Double.MAX_VALUE};
      for (int star = 0; star < field.starCount; star++) {
         box[0] = Math.min(box[0], sky.placeX(star));
         box[1] = Math.max(box[1], sky.placeX(star));
         box[2] = Math.min(box[2], sky.placeY(star));
         box[3] = Math.max(box[3], sky.placeY(star));
      }
      return box;
   }

   /** How many places are within {@code reach} px of (x, y). */
   private static int near(StarField field, double x, double y, double reach) {
      int count = 0;
      for (int star = 0; star < field.starCount; star++) {
         if (Math.hypot(field.skyWriting().placeX(star) - x, field.skyWriting().placeY(star) - y) < reach) {
            count++;
         }
      }
      return count;
   }

   private static void check(boolean ok, String what) {
      if (!ok) {
         throw new AssertionError(what);
      }
   }
}
