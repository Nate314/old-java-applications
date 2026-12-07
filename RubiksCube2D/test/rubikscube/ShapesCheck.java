package rubikscube;

import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.HashSet;
import java.util.Set;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JPanel;

/**
 * Self-check for Shapes: each color but white has a mark, no two alike however a side is turned (their corner counts
 * differ), drawn in an ink that stands out from its square in the 3D and the net colors; a mark lands in its square's
 * middle and white stays plain; the setting is saved and read back; and in the window the Shapes box fits its words,
 * L turns the net's marks on and off, and they follow a turn. Needs a display (it makes the window without showing it)
 * and writes level records to {@code ~}, so give it a scratch home. Run with java -ea.
 */
public class ShapesCheck {
   private static final String[] COLORS = {"blue", "red", "yellow", "green", "orange", "white"};

   public static void main(String[] args) throws Exception {
      Set<Integer> corners = new HashSet<>();
      ColorPalette net = new ColorPalette();
      for (String name : COLORS) {
         double[][] shape = ColorMarks.shape(name);
         if (name.equals("white")) {
            check(shape == null && ColorMarks.icon(name, Color.WHITE, 20) == null, "white stays plain");
            continue;
         }
         check(shape != null && corners.add(shape.length), name + " has a mark of its own");
         for (double[] point : shape) {
            check(Math.abs(point[0]) < 0.7 && Math.abs(point[1]) < 0.7, name + "'s mark stays inside its square");
         }
         for (Color color : new Color[]{CubeView3D.colorOf(name), net.colorFor(name)}) {
            check(Math.abs(light(ColorMarks.ink(color)) - light(color)) >= 60, name + "'s mark stands out from " + color);
         }
      }
      BufferedImage image = new BufferedImage(40, 40, BufferedImage.TYPE_INT_ARGB);
      Graphics2D g = image.createGraphics();
      int[] quad = {0, 0, 0, 40, 0, 40, 40, 0, 40};
      ColorMarks.draw(g, "blue", CubeView3D.colorOf("blue"), quad);
      check(image.getRGB(20, 20) == ColorMarks.ink(CubeView3D.colorOf("blue")).getRGB(), "the dot is in the square's middle");
      check(image.getRGB(2, 2) == 0, "the square's corner is left alone");
      image = new BufferedImage(40, 40, BufferedImage.TYPE_INT_ARGB);
      ColorMarks.draw(image.createGraphics(), "white", Color.WHITE, quad);
      check(image.getRGB(20, 20) == 0, "nothing is drawn on white");

      File file = new File(System.getProperty("user.home"), ".rubikscube-levels.txt");
      LevelRecords records = LevelRecords.load(file);
      records.setShapes(true);
      records.record(3, 2, 7);
      check(LevelRecords.load(file).shapes() && LevelRecords.load(file).stars(3) == 2, "shapes=on is saved beside the level records");
      records.setShapes(false);
      check(!LevelRecords.load(file).shapes(), "turned off, it is dropped");

      // On the event thread, so a level's mix playing on its timer cannot turn the cube between two looks.
      javax.swing.SwingUtilities.invokeAndWait(() -> {
         for (Dimension screen : new Dimension[]{new Dimension(1920, 1080), new Dimension(390, 800), new Dimension(844, 390)}) {
            CubeFrame frame = new CubeFrame(screen);
            String name = screen.width + "x" + screen.height;
            JCheckBox box = box(frame);
            check(box.getPreferredSize().width <= box.getWidth(), name + ": the Shapes box fits its words, " + box.getPreferredSize().width + " in " + box.getWidth());
            JButton redSquare = frame.cube.frontFace.panel.getComponent(0) instanceof JButton ? (JButton) frame.cube.frontFace.panel.getComponent(0) : null;
            check(redSquare != null && redSquare.getIcon() == null, name + ": no marks at first");
            frame.toggleShapes();
            check(box.isSelected() && redSquare.getIcon() != null, name + ": L marks the net's squares");
            check(LevelRecords.load(file).shapes(), name + ": and saves it");
            frame.select("red", 1);
            frame.applyUserMove("a");
            int marked = 0;
            for (Face face : frame.cube.faces()) {
               for (Component c : face.panel.getComponents()) {
                  JButton square = (JButton) c;
                  boolean white = square.getBackground().equals(net.colorFor("white"));
                  check(white == (square.getIcon() == null), name + ": after a turn each square has its color's mark");
                  marked += white ? 0 : 1;
               }
            }
            check(marked == 45, name + ": 45 squares are not white, " + marked);
            frame.toggleShapes();
            check(!box.isSelected() && redSquare.getIcon() == null && !LevelRecords.load(file).shapes(), name + ": L again takes them off");
            frame.dispose();
         }
      });
      System.out.println("ShapesCheck passed.");
      System.exit(0);
   }

   private static JCheckBox box(CubeFrame frame) {
      for (Component c : ((JPanel) frame.getContentPane().getComponent(0)).getComponents()) {
         if (c instanceof JCheckBox && "Shapes".equals(((JCheckBox) c).getText())) {
            return (JCheckBox) c;
         }
      }
      throw new AssertionError("no Shapes box");
   }

   private static double light(Color c) {
      return 0.299 * c.getRed() + 0.587 * c.getGreen() + 0.114 * c.getBlue();
   }

   private static void check(boolean ok, String what) {
      if (!ok) {
         throw new AssertionError(what);
      }
   }
}
