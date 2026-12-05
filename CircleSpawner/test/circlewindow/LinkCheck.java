package circlewindow;

/** Checks Send's codes: every shape, a word with its odd characters and a flipbook come back as they were sent. */
public final class LinkCheck {
   public static void main(String[] args) {
      for (String shape : Shapes.ALL) {
         for (String colors : CircleCreatorWindow.COLOR_NAMES) {
            Link back = Link.parse(Link.code(shape, colors, "HI", ""));
            assert back.shape.equals(shape) && back.colors.equals(colors) : shape + " " + colors + " comes back";
         }
      }

      String word = Link.code(Shapes.WORD, "Sunset", "it's 9:05?", "");
      assert word.equals("WSIT'S_9*05~") : "a word keeps to characters a link leaves alone: " + word;
      assert Link.parse(word).word.equals("IT'S 9:05?") : "the word comes back";
      assert Link.parse("https://x.example/CircleSpawner/?shape=" + word + "&v=2").word.equals("IT'S 9:05?")
         : "read from a whole link, up to the next parameter";

      // A message: its words one after another, '/' between them, sent without a '/' (a page passing the link on
      // would write it %2F, and 2 and F are letters of a word).
      assert Shapes.words("happy//birthday%/ / sam! ").equals(java.util.Arrays.asList("HAPPY", "BIRTHDAY", "SAM!"))
         : "a message's words, cleaned, empty ones left out: " + Shapes.words("happy//birthday%/ / sam! ");
      assert Shapes.words("A/B/C/D/E/F/G/H").size() == Shapes.MAX_WORDS : "at most six words";
      String message = Link.code(Shapes.WORD, "Rainbow", "hi/there you!", "");
      assert message.equals("WRHInTHERE_YOU!") : "the words joined by n: " + message;
      assert Link.parse(message).word.equals("HI/THERE YOU!") : "the message comes back";

      DrawPad pad = new DrawPad(t -> java.awt.Color.BLUE, () -> { });
      pad.smile();
      pad.addFrame();
      String code = Link.code(Shapes.DRAW, "Rainbow", "", pad.text());
      assert code.length() == 2 + 3 * 67 + 2 : "three frames of 67 characters: " + code.length();
      assert code.matches("DR[A-Za-z0-9_.-]+") : "only characters a link leaves alone: " + code;
      Link drawing = Link.parse(code);
      assert drawing.drawing.equals(pad.text()) : "every frame comes back cell for cell";

      // A frame with paints is longer (3 bits a cell); the frames without stay as short as before.
      String paints = "#234567" + ".".repeat(13) + ("/" + ".".repeat(20)).repeat(18) + "/" + ".".repeat(19) + "7";
      pad.setText(pad.text() + "|" + paints);
      String painted = Link.code(Shapes.DRAW, "Blue", "", pad.text());
      assert painted.length() == 2 + 3 * 67 + 1 + 200 + 3 : "three plain frames and a painted one: " + painted.length();
      assert painted.matches("DB[A-Za-z0-9_.~-]+") && painted.startsWith(code.substring(2), 2)
         : "the plain frames are sent as before: " + painted;
      assert Link.parse(painted).drawing.equals(pad.text()) : "every paint comes back";

      assert Link.parse("") == null && Link.parse("XR") == null && Link.parse("CX") == null : "not a shape";
      assert Link.parse("WR") == null : "a word with no letters is not sent";
      assert Link.parse("DR!!") == null : "a drawing with characters it never uses is not one";
      assert Link.parse("DR").drawing.equals(new DrawPad(t -> java.awt.Color.BLUE, () -> { }).text()) : "an empty drawing is one empty frame";
      System.out.println("LinkCheck passed");
   }
}
