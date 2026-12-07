package animate2;

import java.awt.Dimension;
import java.awt.event.KeyEvent;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Self-check for Send: a Sky writing message and picture carried in a link (SkyLink). Run with java -ea. */
public class SkyLinkCheck {
   private static final String PAGE = "https://example.com/SpriteFloatyStars/index.html";

   public static void main(String[] args) throws IOException {
      // Every mark the font has comes back, and the link needs no escaping.
      String message = "HI, YOU! 3-2? IT'S: A & B.";
      String link = new SkyLink(message, new ArrayList<>()).link(PAGE + "?embed&full#top");
      check(link.startsWith(PAGE + "?sky="), "the link is the page's, its own query left off: " + link);
      check(link.substring(PAGE.length() + 1).matches("[A-Za-z0-9_.~=-]+"), "nothing in the link needs escaping: " + link);
      SkyLink back = SkyLink.from(link);
      check(back != null && back.text.equals(message) && back.strokes.isEmpty(), "the message comes back: " + (back == null ? null : back.text));

      // A picture comes back within a grid cell, a line for a line, and points in one cell are sent once.
      List<List<double[]>> picture = new ArrayList<>();
      picture.add(Arrays.asList(new double[]{0.1, 0.2}, new double[]{0.101, 0.201}, new double[]{0.5, 0.9}, new double[]{1.0, 0.0}));
      picture.add(Arrays.asList(new double[]{0.0, 1.0}));
      back = SkyLink.from(new SkyLink("", picture).link(PAGE) + "&other=1");
      check(back != null && back.text.isEmpty() && back.strokes.size() == 2, "both lines come back");
      check(back.strokes.get(0).size() == 3 && back.strokes.get(1).size() == 1, "a point in the last one's cell is left out");
      check(near(back.strokes.get(0).get(1), 0.5, 0.9) && near(back.strokes.get(0).get(2), 1.0, 0.0) && near(back.strokes.get(1).get(0), 0.0, 1.0), "the points come back in place");

      // A page without a sky, or with a damaged one, opens as ever.
      for (String bad : new String[]{PAGE, PAGE + "?xsky=HI", PAGE + "?sky=", PAGE + "?sky=HI%20YOU", PAGE + "?sky=HI-9", PAGE + "?sky=_~", PAGE + "?sky=HI~A*"}) {
         check(SkyLink.from(bad) == null, "no sky from " + bad);
      }
      check(SkyLink.from(PAGE + "?sky=hi_there").text.equals("HI THERE"), "lower case comes out as capitals");
      StringBuilder scribble = new StringBuilder(PAGE + "?sky=~");
      for (int i = 0; i < 2 * SkyWriting.MAX_POINTS; i++) {
         scribble.append(i % 2 == 0 ? "AA" : "BB");
      }
      check(SkyLink.from(scribble.toString()).strokes.get(0).size() == SkyWriting.MAX_POINTS, "a link brings no more points than a picture may hold");

      // Send is offered in the browser, in Sky writing, with something to send, and not while writing or drawing.
      StarField field = new StarField(StarField.SKY_WRITING, new Dimension(600, 500), 300, 12, false);
      field.setSize(600, 500);
      check(!field.canSend(), "no Send on the desktop");
      field.linked(PAGE);
      check(field.canSend(), "Send in the browser");
      check(SkyLink.from(field.skyLink()).text.equals(SkyWriting.FIRST_MESSAGE), "Send's link carries the message");
      field.key(KeyEvent.VK_ENTER);
      check(!field.canSend(), "no Send while writing");
      for (int i = 0; i < SkyWriting.FIRST_MESSAGE.length(); i++) {
         field.skyWriting().type('\b');
      }
      field.key(KeyEvent.VK_ENTER);
      check(!field.canSend(), "no Send with nothing to send");
      field.key(KeyEvent.VK_D);
      field.skyWriting().startStroke(100, 100);
      field.skyWriting().drawTo(400, 300);
      field.skyWriting().endStroke();
      check(!field.canSend(), "no Send while drawing");
      field.key(KeyEvent.VK_D);
      check(field.canSend(), "Send for a picture alone");
      check(SkyLink.from(field.skyLink()).strokes.size() == 1, "Send's link carries the picture");
      field.key(KeyEvent.VK_1);
      check(!field.canSend(), "no Send in another sky");

      // A friend's sky takes the place of the visitor's, with Show on, and is never kept over theirs.
      File home = new File(System.getProperty("user.home"));
      File messageFile = new File(home, "skylinkcheck-message.txt");
      File pictureFile = new File(home, "skylinkcheck-picture.txt");
      try {
         write(messageFile, "MINE");
         write(pictureFile, "0.1,0.1 0.2,0.2 \n");
         StarField friend = new StarField(StarField.SKY_WRITING, new Dimension(600, 500), 300, 12, false);
         SkyWriting sky = new SkyWriting(friend, messageFile, pictureFile);
         check(sky.text().equals("MINE") && sky.hasDrawing(), "the visitor's own sky reads back");
         sky.receive(SkyLink.from(new SkyLink("HELLO THERE", picture).link(PAGE)));
         check(sky.received() && sky.text().equals("HELLO THERE") && sky.hasDrawing() && sky.showing(), "the friend's sky shows, Show on");
         sky.startWriting();
         sky.type('!');
         sky.stopWriting();
         sky.toggleDrawing();
         sky.startStroke(10, 10);
         sky.endStroke();
         check(read(messageFile).equals("MINE") && read(pictureFile).startsWith("0.1,0.1"), "the visitor's own message and picture are kept as they were");
      } finally {
         messageFile.delete();
         pictureFile.delete();
      }
      System.out.println("SkyLinkCheck passed");
   }

   private static boolean near(double[] point, double x, double y) {
      return Math.abs(point[0] - x) <= 0.5 / 63 + 1e-9 && Math.abs(point[1] - y) <= 0.5 / 63 + 1e-9;
   }

   private static void write(File file, String text) throws IOException {
      try (FileWriter writer = new FileWriter(file)) {
         writer.write(text);
      }
   }

   private static String read(File file) throws IOException {
      return new String(Files.readAllBytes(file.toPath()));
   }

   private static void check(boolean ok, String what) {
      if (!ok) {
         throw new AssertionError(what);
      }
   }
}
