package dinosaurgameplayer;

import java.awt.Dimension;
import java.awt.Toolkit;
import java.io.File;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;

/**
 * DinoGame: the dinosaur game the original bot was written for, with the bot built in. Play it yourself, or press B
 * and the bot plays, watching one pixel exactly as it watched Chrome's game.
 *
 * With the argument "screen" this runs the original instead (DinosaurGamePlayer): it watches the real screen and
 * presses the real Space key, for playing Chrome's own game.
 */
public final class Main extends JFrame {
   private static final long serialVersionUID = 1L;

   private Main(String page) {
      this.setTitle("Dino Game");
      this.setDefaultCloseOperation(3);
      this.setResizable(false);
      // Read after the window exists, so the browser build has put the saved file back.
      Records records = Records.load(new File(System.getProperty("user.home"), ".dinogame.txt"));
      // A screen narrower than the game (a phone held upright, in the browser) gets thumb pads under it.
      // A screen shaped like one fills it: the game in close-up, its buttons and the pads (Upright).
      Dimension screen = Toolkit.getDefaultToolkit().getScreenSize();
      boolean pads = screen.width < Runner.WIDTH + 24;
      RunnerPanel panel = new RunnerPanel(records, System.nanoTime(), Sounds.open(records.sound), pads,
         Upright.height(screen.width, screen.height));
      if (page != null) {
         int query = page.indexOf('?') >= 0 ? page.indexOf('?') : page.indexOf('#');
         panel.linked(query < 0 ? page : page.substring(0, query), Ghost.fromLink(page));
      }
      this.add(panel);
      this.pack();
      this.setLocationRelativeTo(null);
      this.setVisible(true);
      panel.requestFocusInWindow();
      panel.start();
   }

   public static void main(String[] args) throws InterruptedException {
      if (args.length > 0 && args[0].equalsIgnoreCase("screen")) {
         DinosaurGamePlayer.main(new String[0]);
         return;
      }
      // The browser build passes its page's address (<body data-args-page>), with ?race= when a friend's link opened it.
      // Only the browser makes links: the desktop's courses differ (TeaVM's Random.nextInt is not the JDK's).
      String page = args.length > 0 && args[0].startsWith("http") ? args[0] : null;
      SwingUtilities.invokeLater(() -> new Main(page));
   }
}
