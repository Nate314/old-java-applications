package rubikscube;

import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JButton;

/**
 * Checks that a drag on the 3D cube takes the layer by hand: it follows the pointer, becomes the move when let go
 * past half way (or flicked), the other way when dragged back past half way, springs back when let go short, and the
 * move's own turn goes on from where the drag left it.
 */
public final class DragCheck {
   private static final List<String> taken = new ArrayList<>();
   private static boolean refuse = false;
   private static CubeView3D view;
   private static String face;
   private static int square;

   public static void main(String[] args) throws Exception {
      // A failed assert must end the run: the view's Swing timer keeps the event thread, and so the JVM, alive.
      Thread.setDefaultUncaughtExceptionHandler((thread, e) -> {
         e.printStackTrace();
         System.exit(1);
      });
      view = new CubeView3D(new Cube(null, new JButton[6][9], 50, 50), (f, s) -> {
         face = f;
         square = s;
      }, key -> {
         taken.add(key);
         if (!refuse) {
            view.turned(CubeGeometry.turnOf(face, key, square));
         }
      });
      view.setSize(550, 352);
      // Only this check's ticks() move the view: its own 16 ms timer ticking on the event thread raced them, and on a
      // busy machine finished the turn before "the turn goes on from where the drag left it" could see it.
      Field timerField = CubeView3D.class.getDeclaredField("timer");
      timerField.setAccessible(true);
      javax.swing.Timer timer = (javax.swing.Timer) timerField.get(view);
      for (java.awt.event.ActionListener l : timer.getActionListeners()) {
         timer.removeActionListener(l);
      }
      paint();
      // The top-left square of the side most toward the viewer.
      int best = 0;
      for (int f = 1; f < 6; f++) {
         best = view.facingOf(f * 9) > view.facingOf(best * 9) ? f : best;
      }
      int sticker = best * 9;
      int[] at = centerOf(sticker);
      double[] along = view.screenAlong(sticker, "d", 1.6);

      drag(at, along, 0.3, 1000);
      assert taken.isEmpty() : "a slow drag let go short of half way makes no move";
      assert live() != null : "the layer is still out of place, springing back";
      ticks(30);
      assert live() == null : "it springs back";

      drag(at, along, 0.7, 1000);
      assert taken.equals(List.of("d")) : "past half way makes the move: " + taken;
      assert live() == null;
      ticks(1);
      assert (double) get("turnAngle") > 0.55 * Math.PI / 2 : "the turn goes on from where the drag left it";
      ticks(40);

      taken.clear();
      drag(at, along, -0.7, 1000);
      assert taken.equals(List.of("a")) : "dragged back past half way turns the other way: " + taken;
      ticks(40);

      taken.clear();
      drag(at, along, 0.25, 120);
      assert taken.equals(List.of("d")) : "a quick flick makes the move: " + taken;
      ticks(40);

      taken.clear();
      refuse = true;
      drag(at, along, 0.8, 1000);
      assert taken.size() == 1 && live() != null : "a move the frame does not take springs back";
      ticks(30);
      assert live() == null && (double) get("resumeFrom") == 0.0;
      refuse = false;

      taken.clear();
      view.demo(CubeGeometry.FACE_COLORS[best], 1, "d");
      Thread.sleep(1300);
      ticks(1);
      assert view.demoing() && (double) get("demoFraction") > 0.2 : "Show me how pulls the layer part way";
      assert taken.isEmpty() && live() == null : "and makes no move";
      Thread.sleep(1000);
      ticks(1);
      assert (double) get("demoFraction") < 0.01 : "then lets it spring back";
      press(at, 0);
      assert !view.demoing() : "a press on the cube stops it";
      release(at, along, 0, 0);

      taken.clear();
      view.canTurn = () -> false;
      press(at, 0);
      move(at, along, 0.3, 500);
      assert taken.size() == 1 && live() == null : "while the frame takes no moves, the drag asks at once as before";
      release(at, along, 0.3, 500);
      ticks(40);

      // The turn arrow: round the turning layer, inside the view, going the way the layer's squares facing you go;
      // drawn while a key, a mix or Solve turns it and a moment after, never for the player's own drag.
      view.canTurn = () -> true;
      for (int s = best * 9; s < best * 9 + 9; s++) {
         for (String key : CubeGeometry.KEYS) {
            CubeGeometry.Turn turn = CubeGeometry.turnOf(CubeGeometry.FACE_COLORS[best], key, s % 9 + 1);
            double[][] arc = view.arc(turn, 1);
            for (double[] p : arc) {
               assert p[0] > 0 && p[0] < 550 && p[1] > 0 && p[1] < 352 : "the arrow is in view: " + p[0] + "," + p[1];
            }
            double[] square = view.screenAlong(s, key, 0.4);
            double[] middle = {arc[13][0] - arc[11][0], arc[13][1] - arc[11][1]};
            assert square[0] * middle[0] + square[1] * middle[1] > 0 : "the arrow goes the way the layer turns: " + key + " on " + s;
         }
      }
      int plain = white();
      drag(at, along, 0.7, 1000);
      ticks(3);
      assert white() < plain + 30 : "a turn the player's drag made has no arrow";
      ticks(40);
      Thread.sleep(150);
      face = CubeGeometry.FACE_COLORS[best];
      square = 1;
      view.turned(CubeGeometry.turnOf(face, "d", square));
      ticks(1);
      Thread.sleep(150);
      ticks(1);
      assert white() > plain + 150 : "an arrow round the layer while a key, mix or Solve turns it: " + plain + " -> " + white();
      // Tick only until the turn ends: a fixed 30 ticks on a busy machine outlasted the turn plus ARC_FADE.
      for (int i = 0; i < 200 && !((List<?>) get("pending")).isEmpty(); i++) {
         ticks(1);
         Thread.sleep(10);
      }
      assert get("arcTurn") != null : "the arrow stays a moment after the turn";
      Thread.sleep(CubeView3D.ARC_FADE + 50);
      ticks(2);
      assert get("arcTurn") == null && white() < plain + 30 : "it fades after the turn";

      // A solve's cheer: two gold stars pop in over the cube a beat apart, then go; a press ends it early.
      int before = gold();
      view.cheer(2, "Level 2 solved!", true);
      ticks(1);
      int two = gold();
      assert two > before + 200 : "the stars won show in gold: " + before + " -> " + two;
      view.cheer(1, "Level 1 solved!", true);
      ticks(1);
      assert gold() < two && gold() > before + 100 : "one star won shows less gold than two";
      Thread.sleep(CubeView3D.CHEER_MILLIS + 100);
      ticks(1);
      assert !view.cheering() && gold() <= before : "the cheer goes by itself";
      view.cheer(3, "Level 3 solved!", false);
      Thread.sleep(150);
      ticks(1);
      assert gold() <= before + 20 : "moving, the stars pop in a beat after the solve";
      Thread.sleep(1200);
      ticks(1);
      assert gold() > two : "then all three show";
      press(new int[]{2, 350}, 0);
      release(new int[]{2, 350}, along, 0, 0);
      assert !view.cheering() : "a press on the view ends it";
      // Let the mirrors glide home so the view's timer stops and the JVM can exit.
      ticks(60);
      System.out.println("DragCheck passed");
   }

   private static void drag(int[] at, double[] along, double fraction, long millis) throws Exception {
      press(at, 0);
      for (int step = 1; step <= 10; step++) {
         move(at, along, (fraction > 0 ? 1 : -1) * Math.abs(fraction) * step / 10.0 + (fraction < 0 && step < 4 ? 0.4 : 0), millis * step / 10);
      }
      assert live() != null : "the layer follows the pointer";
      release(at, along, fraction, millis);
   }

   private static void press(int[] at, long when) {
      view.dispatchEvent(new MouseEvent(view, MouseEvent.MOUSE_PRESSED, when, 0, at[0], at[1], 1, false, MouseEvent.BUTTON1));
   }

   private static void move(int[] at, double[] along, double f, long when) {
      int x = (int) Math.round(at[0] + along[0] * f);
      int y = (int) Math.round(at[1] + along[1] * f);
      view.dispatchEvent(new MouseEvent(view, MouseEvent.MOUSE_DRAGGED, when, 0, x, y, 0, false, MouseEvent.BUTTON1));
   }

   private static void release(int[] at, double[] along, double f, long when) {
      int x = (int) Math.round(at[0] + along[0] * f);
      int y = (int) Math.round(at[1] + along[1] * f);
      view.dispatchEvent(new MouseEvent(view, MouseEvent.MOUSE_RELEASED, when, 0, x, y, 1, false, MouseEvent.BUTTON1));
   }

   private static int[] centerOf(int sticker) {
      long sx = 0;
      long sy = 0;
      int n = 0;
      for (int x = 0; x < 550; x += 2) {
         for (int y = 0; y < 352; y += 2) {
            if (view.stickerAt(x, y) == sticker) {
               sx += x;
               sy += y;
               n++;
            }
         }
      }
      assert n > 0 : "the square is in view";
      return new int[]{(int) (sx / n), (int) (sy / n)};
   }

   private static Object live() throws Exception {
      return get("liveTurn");
   }

   private static Object get(String name) throws Exception {
      Field field = CubeView3D.class.getDeclaredField(name);
      field.setAccessible(true);
      return field.get(view);
   }

   private static void ticks(int n) throws Exception {
      Method tick = CubeView3D.class.getDeclaredMethod("tick");
      tick.setAccessible(true);
      for (int i = 0; i < n; i++) {
         if (i % 10 == 9) {
            Thread.sleep(100);
         }
         tick.invoke(view);
         paint();
      }
   }

   private static BufferedImage image;

   private static void paint() {
      image = new BufferedImage(550, 352, BufferedImage.TYPE_INT_RGB);
      view.paint(image.createGraphics());
   }

   /** Pure white pixels: the arrows (squares are glossy, never flat 255 white over a whole stroke). */
   private static int white() {
      paint();
      int n = 0;
      for (int y = 0; y < 352; y++) {
         for (int x = 0; x < 550; x++) {
            n += (image.getRGB(x, y) & 0xffffff) == 0xffffff ? 1 : 0;
         }
      }
      return n;
   }

   /** Pixels of the stars' gold (strong orange-yellow, unlike the cube's yellow squares near the stars' band). */
   private static int gold() {
      paint();
      int n = 0;
      for (int y = 90; y < 262; y++) {
         for (int x = 0; x < 550; x++) {
            int rgb = image.getRGB(x, y);
            int r = rgb >> 16 & 255;
            int g = rgb >> 8 & 255;
            int b = rgb & 255;
            n += r > 230 && g > 185 && g < 210 && b > 25 && b < 60 ? 1 : 0;
         }
      }
      return n;
   }
}
