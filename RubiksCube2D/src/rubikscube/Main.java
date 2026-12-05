package rubikscube;

import javax.swing.SwingUtilities;

public class Main {
   public static void main(String[] args) {
      // The browser build passes its page's address (<body data-args-page>), with ?cube= when a friend sent a dare.
      String page = args.length > 0 && args[0].startsWith("http") ? args[0] : null;
      SwingUtilities.invokeLater(() -> {
         CubeFrame frame = new CubeFrame();
         frame.open(page);
         frame.setVisible(true);
      });
   }
}
