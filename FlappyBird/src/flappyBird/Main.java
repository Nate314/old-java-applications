package flappyBird;

import java.awt.Dimension;
import java.awt.Toolkit;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;

public class Main extends JFrame {
   public static final int FRAME_WIDTH = Toolkit.getDefaultToolkit().getScreenSize().width * 3 / 4;
   public static final int FRAME_HEIGHT = Toolkit.getDefaultToolkit().getScreenSize().height * 3 / 4;

   private Main(int stepsPerSecond, String page) {
      this.setTitle("Flappy Bird");
      this.setDefaultCloseOperation(3);
      int screenWidth = Toolkit.getDefaultToolkit().getScreenSize().width;
      int screenHeight = Toolkit.getDefaultToolkit().getScreenSize().height;
      GamePanel gamePanel = new GamePanel(stepsPerSecond);
      gamePanel.open(page);
      // The game draws FRAME_WIDTH by FRAME_HEIGHT, so that is the inside of the window; the title bar and borders
      // come on top (a panel sized to the whole window was clipped by them, and overflowed an installed app's screen).
      gamePanel.setPreferredSize(new Dimension(FRAME_WIDTH, FRAME_HEIGHT));
      this.add(gamePanel);
      this.pack();
      this.setLocation((screenWidth - this.getWidth()) / 2, (screenHeight - this.getHeight()) / 2);
      this.addKeyListener(gamePanel);
      // A flight waits when the window loses the keyboard: another window or tab, a phone switching apps. Whichever
      // of the two holds the keyboard hears it; focus moving between them (not temporary) is no reason to pause.
      FocusAdapter away = new FocusAdapter() {
         @Override
         public void focusLost(FocusEvent event) {
            if (event.isTemporary()) {
               gamePanel.pause(true);
            }
         }
      };
      this.addFocusListener(away);
      gamePanel.addFocusListener(away);
      this.setVisible(true);
      this.requestFocusInWindow();
   }

   public static void main(String[] args) {
      int stepsPerSecond = 120;
      // The browser build passes its page's address last (<body data-args-page>), with ?flap= when a friend's dare opened it.
      String page = args.length > 0 && args[args.length - 1].startsWith("http") ? args[args.length - 1] : null;
      if (args.length > (page == null ? 0 : 1)) {
         try {
            stepsPerSecond = Math.max(1, Integer.parseInt(args[0].trim()));
         } catch (NumberFormatException e) {
            System.err.println("Expected a whole number of game steps per second, using " + stepsPerSecond);
         }
      }

      int speed = stepsPerSecond;
      SwingUtilities.invokeLater(() -> new Main(speed, page));
   }
}
