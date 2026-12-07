package animate2;

import javax.swing.SwingUtilities;

public class Animate2Main {
   public static void main(String[] args) {
      // The browser build passes its page's address (<body data-args-page>), with ?sky= when a friend's link opened it.
      String page = args.length > 0 && args[0].startsWith("http") ? args[0] : null;
      SkyLink sky = page == null ? null : SkyLink.from(page);
      SwingUtilities.invokeLater(() -> {
         SettingsFrame settings = new SettingsFrame(page);
         settings.setVisible(true);
         if (sky != null) {
            settings.openSky(sky);
         }
      });
   }
}
