package test;

import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;

/**
 * Self-check with a key list in place of java.awt.Robot (nothing reaches the real keyboard): the key goes down with
 * the mouse button and up with it, a repeated press or release sends nothing more, Space taps it, the right button
 * does nothing, a slide off the key makes Win+that arrow (and a slide back onto it does not), and the window stays on top without taking the keyboard. Run it headless or not; no window is shown.
 */
public class WindowsKeyCheck {
   public static void main(String[] args) throws Exception {
      List<String> log = new ArrayList<>();
      WindowsKey.Keys keys = new WindowsKey.Keys() {
         @Override
         public void press(int keyCode) {
            log.add("+" + keyCode);
         }

         @Override
         public void release(int keyCode) {
            log.add("-" + keyCode);
         }
      };
      int win = KeyEvent.VK_WINDOWS;
      SwingUtilities.invokeAndWait(() -> {
         WindowsKey key = new WindowsKey(keys);
         key.setSize(100, 106);
         mouse(key, MouseEvent.MOUSE_PRESSED, MouseEvent.BUTTON1);
         check(log.equals(List.of("+" + win)) && key.isDown(), "the mouse button down holds Windows: " + log);
         mouse(key, MouseEvent.MOUSE_PRESSED, MouseEvent.BUTTON1);
         check(log.size() == 1, "a second press while held sends nothing: " + log);
         paint(key);
         mouse(key, MouseEvent.MOUSE_RELEASED, MouseEvent.BUTTON1);
         check(log.equals(List.of("+" + win, "-" + win)) && !key.isDown(), "the button up lets go: " + log);
         mouse(key, MouseEvent.MOUSE_RELEASED, MouseEvent.BUTTON1);
         mouse(key, MouseEvent.MOUSE_PRESSED, MouseEvent.BUTTON3);
         check(log.size() == 2, "a stray release and the right button send nothing: " + log);
         log.clear();
         // Straight to the listeners: Swing's focus manager would hand the key to the focus owner, and there is none.
         for (java.awt.event.KeyListener l : key.getKeyListeners()) {
            l.keyReleased(new KeyEvent(key, KeyEvent.KEY_RELEASED, 0, 0, KeyEvent.VK_SPACE, ' '));
         }
         check(log.equals(List.of("+" + win, "-" + win)), "Space taps it: " + log);
         paint(key);
         log.clear();
         int right = KeyEvent.VK_RIGHT;
         mouse(key, MouseEvent.MOUSE_PRESSED, MouseEvent.BUTTON1);
         drag(key, 50 + WindowsKey.SLIDE - 1, 50);
         check(key.slide() == 0, "a short slide picks no arrow");
         drag(key, 50 + WindowsKey.SLIDE + 30, 40);
         check(key.slide() == right, "a slide to the right picks the right arrow");
         paint(key);
         if (System.getProperty("keyshot") != null) {
            // Held and slid right: the four arrows round the logo, the right one lit, "Snap right" under it.
            try {
               BufferedImage held = new BufferedImage(key.getWidth(), key.getHeight(), BufferedImage.TYPE_INT_ARGB);
               key.paint(held.getGraphics());
               javax.imageio.ImageIO.write(held, "png", new File(System.getProperty("keyshot")));
            } catch (java.io.IOException e) {
               throw new RuntimeException(e);
            }
         }
         key.dispatchEvent(new MouseEvent(key, MouseEvent.MOUSE_RELEASED, 0, 0, 50 + WindowsKey.SLIDE + 30, 40, 1, false, MouseEvent.BUTTON1));
         check(log.equals(List.of("+" + win, "+" + right, "-" + right, "-" + win)) && key.slide() == 0,
            "letting go after the slide makes Win+Right: " + log);
         log.clear();
         mouse(key, MouseEvent.MOUSE_PRESSED, MouseEvent.BUTTON1);
         drag(key, 45, 50 - WindowsKey.SLIDE - 5);
         check(key.slide() == KeyEvent.VK_UP, "a slide up picks the up arrow");
         drag(key, 52, 48);
         mouse(key, MouseEvent.MOUSE_RELEASED, MouseEvent.BUTTON1);
         check(log.equals(List.of("+" + win, "-" + win)), "sliding back onto the key before letting go is a plain click: " + log);
         log.clear();
         // The corners: up-left E, up-right R, down-left D, down-right Tab; mostly one way is still that arrow.
         int[][] corners = {{-40, -35, KeyEvent.VK_E}, {40, -30, KeyEvent.VK_R}, {-35, 40, KeyEvent.VK_D}, {40, 40, KeyEvent.VK_TAB},
            {40, -19, right}, {-19, 40, KeyEvent.VK_DOWN}};
         for (int[] c : corners) {
            mouse(key, MouseEvent.MOUSE_PRESSED, MouseEvent.BUTTON1);
            drag(key, 50 + c[0], 50 + c[1]);
            check(key.slide() == c[2], "a slide by " + c[0] + "," + c[1] + " picks " + KeyEvent.getKeyText(c[2]) + ": " + key.slide());
            paint(key);
            if (c[2] == KeyEvent.VK_E && System.getProperty("cornershot") != null) {
               try {
                  BufferedImage held = new BufferedImage(key.getWidth(), key.getHeight(), BufferedImage.TYPE_INT_ARGB);
                  key.paint(held.getGraphics());
                  javax.imageio.ImageIO.write(held, "png", new File(System.getProperty("cornershot")));
               } catch (java.io.IOException e) {
                  throw new RuntimeException(e);
               }
            }
            key.dispatchEvent(new MouseEvent(key, MouseEvent.MOUSE_RELEASED, 0, 0, 50 + c[0], 50 + c[1], 1, false, MouseEvent.BUTTON1));
            check(log.equals(List.of("+" + win, "+" + c[2], "-" + c[2], "-" + win)), "letting go there makes Win+that key: " + log);
            log.clear();
         }
         check(WindowsKey.slideName(KeyEvent.VK_TAB).equals("Task view") && WindowsKey.slideName(KeyEvent.VK_LEFT).equals("Snap left"),
            "a slide names what it does");
         // The slide lesson: a fingertip drawn holding the key and sliding it right, then left; it presses nothing.
         int loop = WindowsKey.LESSON_LOOP;
         check(WindowsKey.lesson(-1) == null && WindowsKey.lesson(2L * loop) == null, "no lesson before it starts or after it ends");
         int[] pose = WindowsKey.lesson(1800);
         check(pose[0] == 1 && pose[1] == right && pose[2] == WindowsKey.SLIDE + 12 && pose[3] == 255, "first the lesson slides right");
         pose = WindowsKey.lesson(1000);
         check(pose[0] == 1 && pose[1] == 0 && pose[2] > 0 && pose[2] < WindowsKey.SLIDE, "short of SLIDE it picks no arrow yet: " + pose[2]);
         pose = WindowsKey.lesson(loop + 1800);
         check(pose[0] == 1 && pose[1] == KeyEvent.VK_LEFT && pose[2] == -(WindowsKey.SLIDE + 12), "then left");
         pose = WindowsKey.lesson(2600);
         check(pose[0] == 0 && pose[3] == 0, "between slides it lets go and fades");
         WindowsKey taught = new WindowsKey(keys);
         taught.setSize(100, 106);
         int[] slid = {0};
         taught.slid = () -> slid[0]++;
         BufferedImage plain = new BufferedImage(100, 106, BufferedImage.TYPE_INT_ARGB);
         taught.paint(plain.getGraphics());
         taught.teach(-1800);
         check(taught.teaching() && !taught.isDown(), "a lesson under way, the key itself not down");
         BufferedImage ghost = new BufferedImage(100, 106, BufferedImage.TYPE_INT_ARGB);
         taught.paint(ghost.getGraphics());
         int changed = 0;
         for (int py = 0; py < 106; py++) {
            for (int px = 0; px < 100; px++) {
               changed += plain.getRGB(px, py) != ghost.getRGB(px, py) ? 1 : 0;
            }
         }
         check(changed > 1500 && log.isEmpty(), "the lesson draws the key held and slid, pressing nothing: " + changed + " px, " + log);
         if (System.getProperty("lessonshot") != null) {
            try {
               javax.imageio.ImageIO.write(ghost, "png", new File(System.getProperty("lessonshot")));
            } catch (java.io.IOException e) {
               throw new RuntimeException(e);
            }
         }
         mouse(taught, MouseEvent.MOUSE_ENTERED, MouseEvent.NOBUTTON);
         check(!taught.teaching(), "the pointer coming onto the key ends the lesson");
         taught.teach(-1800);
         mouse(taught, MouseEvent.MOUSE_PRESSED, MouseEvent.BUTTON1);
         check(!taught.teaching(), "and so does a press");
         drag(taught, 50 + WindowsKey.SLIDE + 30, 50);
         taught.dispatchEvent(new MouseEvent(taught, MouseEvent.MOUSE_RELEASED, 0, 0, 50 + WindowsKey.SLIDE + 30, 50, 1, false, MouseEvent.BUTTON1));
         check(slid[0] == 1, "a real slide is told, so the lesson can stop for good");
         mouse(taught, MouseEvent.MOUSE_PRESSED, MouseEvent.BUTTON1);
         mouse(taught, MouseEvent.MOUSE_RELEASED, MouseEvent.BUTTON1);
         check(slid[0] == 1, "a plain click is not a slide");
         // Locked down by a double-click: Start and back, then Windows held until a click, the shelf adding only its key.
         log.clear();
         WindowsKey locking = new WindowsKey(keys);
         locking.setSize(100, 106);
         ShortcutShelf beside = new ShortcutShelf(keys, () -> false, () -> { }, locking);
         beside.setSize(Test.WIDTH, ShortcutShelf.HEIGHT);
         mouse(locking, MouseEvent.MOUSE_PRESSED, MouseEvent.BUTTON1);
         mouse(locking, MouseEvent.MOUSE_RELEASED, MouseEvent.BUTTON1);
         locking.dispatchEvent(new MouseEvent(locking, MouseEvent.MOUSE_PRESSED, 0, 0, 50, 50, 2, false, MouseEvent.BUTTON1));
         locking.dispatchEvent(new MouseEvent(locking, MouseEvent.MOUSE_RELEASED, 0, 0, 50, 50, 2, false, MouseEvent.BUTTON1));
         check(locking.locked() && locking.isDown() && beside.keyHeld() && log.equals(List.of("+" + win, "-" + win, "+" + win)),
            "a double-click's first click is Start, its second puts the key down and it stays: " + log);
         check(WindowsKey.LOCKED_NAME.equals(locking.getAccessibleContext().getAccessibleName()), "and says it is locked");
         paint(locking);
         if (System.getProperty("lockshot") != null) {
            BufferedImage lockImage = new BufferedImage(100, 106, BufferedImage.TYPE_INT_ARGB);
            locking.paint(lockImage.getGraphics());
            try {
               javax.imageio.ImageIO.write(lockImage, "png", new File(System.getProperty("lockshot")));
            } catch (java.io.IOException e) {
               throw new RuntimeException(e);
            }
         }
         log.clear();
         locking.lockFor(10);
         for (int i : new int[] {0, 4}) {
            java.awt.Rectangle r = beside.rect(i);
            click(beside, r.x + r.width / 2, r.y + r.height / 2, r.x + r.width / 2, r.y + r.height / 2);
         }
         int e = KeyEvent.VK_E;
         check(log.equals(List.of("+" + e, "-" + e, "+" + KeyEvent.VK_LEFT, "-" + KeyEvent.VK_LEFT)) && locking.isDown()
            && locking.lockLeft() > WindowsKey.LOCK_MS - 1000, "locked, the shelf adds only its key, and each use keeps it locked: " + log);
         log.clear();
         mouse(locking, MouseEvent.MOUSE_PRESSED, MouseEvent.BUTTON1);
         check(log.isEmpty() && locking.isDown(), "a press on the locked key sends nothing");
         mouse(locking, MouseEvent.MOUSE_RELEASED, MouseEvent.BUTTON1);
         int ctrl = KeyEvent.VK_CONTROL;
         check(!locking.locked() && !locking.isDown() && log.equals(List.of("+" + ctrl, "-" + ctrl, "-" + win))
            && WindowsKey.NAME.equals(locking.getAccessibleContext().getAccessibleName()), "a click lets go, Ctrl between so Start stays shut: " + log);
         locking.lock();
         log.clear();
         locking.lockFrame();
         check(locking.isDown() && log.isEmpty(), "locked, it waits");
         locking.lockFor(-1);
         locking.lockFrame();
         check(!locking.isDown() && log.equals(List.of("+" + ctrl, "-" + ctrl, "-" + win)), "and lets go by itself once its time is up: " + log);
         log.clear();
         locking.lock();
         mouse(locking, MouseEvent.MOUSE_PRESSED, MouseEvent.BUTTON1);
         drag(locking, 50 + WindowsKey.SLIDE + 30, 50);
         locking.dispatchEvent(new MouseEvent(locking, MouseEvent.MOUSE_RELEASED, 0, 0, 50 + WindowsKey.SLIDE + 30, 50, 1, false, MouseEvent.BUTTON1));
         check(!locking.locked() && log.equals(List.of("+" + win, "+" + right, "-" + right, "+" + ctrl, "-" + ctrl, "-" + win)),
            "a slide on the locked key snaps and lets go: " + log);
         log.clear();
         ShortcutShelf shelf = new ShortcutShelf(keys);
         shelf.setSize(Test.WIDTH, ShortcutShelf.HEIGHT);
         for (int i = 0; i < ShortcutShelf.count(); i++) {
            java.awt.Rectangle r = shelf.rect(i);
            check(r.x >= 0 && r.y >= 0 && r.x + r.width <= Test.WIDTH && r.y + r.height <= ShortcutShelf.HEIGHT
               && shelf.at(r.x + r.width / 2, r.y + r.height / 2) == i, "shortcut " + i + " is inside the shelf and found there");
            log.clear();
            click(shelf, r.x + r.width / 2, r.y + r.height / 2, r.x + r.width / 2, r.y + r.height / 2);
            int code = ShortcutShelf.code(i);
            check(log.equals(List.of("+" + win, "+" + code, "-" + code, "-" + win)), "a click on shortcut " + i + " makes Win+" + code + ": " + log);
         }
         check(ShortcutShelf.code(0) == KeyEvent.VK_E && ShortcutShelf.code(4) == KeyEvent.VK_LEFT, "the shelf starts with E and the arrows follow");
         java.awt.Rectangle leftCap = shelf.rect(4);
         shelf.dispatchEvent(new MouseEvent(shelf, MouseEvent.MOUSE_MOVED, 0, 0, leftCap.x + 3, leftCap.y + 3, 0, false, MouseEvent.NOBUTTON));
         check("Win+←: Snap left".equals(shelf.getToolTipText()), "pointing at the left arrow names it: " + shelf.getToolTipText());
         shelf.dispatchEvent(new MouseEvent(shelf, MouseEvent.MOUSE_EXITED, 0, 0, -1, -1, 0, false, MouseEvent.NOBUTTON));
         check(shelf.getToolTipText().startsWith("Click a shortcut"), "and off the shelf, the shelf's own tip again");
         log.clear();
         java.awt.Rectangle first = shelf.rect(0);
         java.awt.Rectangle second = shelf.rect(1);
         click(shelf, first.x + 5, first.y + 5, second.x + 5, second.y + 5);
         check(log.isEmpty(), "letting go on another shortcut presses none: " + log);
         for (java.awt.event.KeyListener l : shelf.getKeyListeners()) {
            l.keyPressed(new KeyEvent(shelf, KeyEvent.KEY_PRESSED, 0, 0, KeyEvent.VK_DOWN, KeyEvent.CHAR_UNDEFINED));
            l.keyReleased(new KeyEvent(shelf, KeyEvent.KEY_RELEASED, 0, 0, KeyEvent.VK_ENTER, (char) 10));
         }
         check(shelf.picked() == 1 && log.equals(List.of("+" + win, "+" + KeyEvent.VK_D, "-" + KeyEvent.VK_D, "-" + win)),
            "Down then Enter presses Win+D: " + log);
         for (java.awt.event.KeyListener l : shelf.getKeyListeners()) {
            l.keyPressed(new KeyEvent(shelf, KeyEvent.KEY_PRESSED, 0, 0, KeyEvent.VK_UP, KeyEvent.CHAR_UNDEFINED));
            l.keyPressed(new KeyEvent(shelf, KeyEvent.KEY_PRESSED, 0, 0, KeyEvent.VK_UP, KeyEvent.CHAR_UNDEFINED));
         }
         check(shelf.picked() == ShortcutShelf.LIGHT_ROW, "Up from the first wraps round to the last, the backlight");
         log.clear();
         // Practice: the shelf asks for each shortcut by name and presses nothing while it does.
         java.awt.Rectangle practiceRow = shelf.rect(ShortcutShelf.PRACTICE_ROW);
         check(practiceRow.y > shelf.rect(ShortcutShelf.HOVER_ROW).y && practiceRow.y + practiceRow.height <= ShortcutShelf.HEIGHT
            && shelf.at(practiceRow.x + 5, practiceRow.y + 5) == ShortcutShelf.PRACTICE_ROW, "the practice row is below hover to press, inside the shelf");
         click(shelf, practiceRow.x + 5, practiceRow.y + 5, practiceRow.x + 5, practiceRow.y + 5);
         check(shelf.practicing() && shelf.asked() >= 0 && log.isEmpty(), "a click on it starts practice, asking for a shortcut");
         java.util.Set<Integer> seen = new java.util.HashSet<>();
         int wrongOnce = shelf.asked();
         java.awt.Rectangle wrongCap = shelf.rect((wrongOnce + 1) % ShortcutShelf.count());
         click(shelf, wrongCap.x + 3, wrongCap.y + 3, wrongCap.x + 3, wrongCap.y + 3);
         check(log.isEmpty() && shelf.said().equals("No: it is Win+" + ShortcutShelf.cap(wrongOnce)), "a wrong answer presses nothing and names the right one: " + shelf.said());
         shelf.paint(new BufferedImage(Test.WIDTH, ShortcutShelf.HEIGHT, BufferedImage.TYPE_INT_ARGB).getGraphics());
         shelf.next();
         check(shelf.asked() != wrongOnce, "and that one comes back later, not at once");
         for (int n = 0; n < 20 && shelf.asked() >= 0; n++) {
            int q = shelf.asked();
            seen.add(q);
            java.awt.Rectangle r = shelf.rect(q);
            click(shelf, r.x + 3, r.y + 3, r.x + 3, r.y + 3);
            if (shelf.asked() >= 0) {
               check(shelf.said().equals("Yes: Win+" + ShortcutShelf.cap(q)), "a right answer says so: " + shelf.said());
            }
         }
         check(log.isEmpty() && seen.size() == ShortcutShelf.count(), "every shortcut was asked, nothing pressed: " + seen + " " + log);
         check(shelf.said().equals((ShortcutShelf.count() - 1) + " of " + ShortcutShelf.count() + " first time"), "the score counts the one missed: " + shelf.said());
         if (System.getProperty("practiceshot") != null) {
            try {
               BufferedImage image = new BufferedImage(Test.WIDTH, ShortcutShelf.HEIGHT, BufferedImage.TYPE_INT_ARGB);
               shelf.paint(image.getGraphics());
               javax.imageio.ImageIO.write(image, "png", new File(System.getProperty("practiceshot")));
            } catch (java.io.IOException ex) {
               throw new RuntimeException(ex);
            }
         }
         shelf.next();
         check(!shelf.practicing(), "after the score, practice ends");
         click(shelf, practiceRow.x + 5, practiceRow.y + 5, practiceRow.x + 5, practiceRow.y + 5);
         click(shelf, practiceRow.x + 5, practiceRow.y + 5, practiceRow.x + 5, practiceRow.y + 5);
         check(!shelf.practicing() && log.isEmpty(), "a second click on the row stops it");

         // Show me: the shelf presses each shortcut in turn, for real, lit and named, each pair undoing the one before.
         java.awt.Rectangle tourRow = shelf.rect(ShortcutShelf.TOUR_ROW);
         check(tourRow.y > practiceRow.y && tourRow.y + tourRow.height <= ShortcutShelf.HEIGHT
            && shelf.at(tourRow.x + 5, tourRow.y + 5) == ShortcutShelf.TOUR_ROW, "the show me row is below practice, inside the shelf");
         click(shelf, tourRow.x + 5, tourRow.y + 5, tourRow.x + 5, tourRow.y + 5);
         check(shelf.touring() == 0 && log.equals(List.of("+" + win, "+" + KeyEvent.VK_E, "-" + KeyEvent.VK_E, "-" + win)),
            "a click on it presses the first, Win+E, at once: " + log);
         for (int n = 1; n < ShortcutShelf.TOUR.length; n++) {
            shelf.tourNext();
         }
         List<String> tourWant = new java.util.ArrayList<>();
         for (int code : new int[] {KeyEvent.VK_E, KeyEvent.VK_LEFT, KeyEvent.VK_RIGHT, KeyEvent.VK_UP, KeyEvent.VK_DOWN,
            KeyEvent.VK_TAB, KeyEvent.VK_TAB, KeyEvent.VK_D, KeyEvent.VK_D, KeyEvent.VK_R}) {
            tourWant.addAll(List.of("+" + win, "+" + code, "-" + code, "-" + win));
         }
         check(log.equals(tourWant) && shelf.touring() == ShortcutShelf.TOUR.length - 1,
            "it presses E, then Left and Right, Up and Down, Tab twice, D twice, and last R: " + log);
         check(ShortcutShelf.TOUR.length == ShortcutShelf.TOUR_SAID.length, "every step of the tour is named");
         if (System.getProperty("tourshot") != null) {
            try {
               BufferedImage image = new BufferedImage(Test.WIDTH, ShortcutShelf.HEIGHT, BufferedImage.TYPE_INT_ARGB);
               shelf.paint(image.getGraphics());
               javax.imageio.ImageIO.write(image, "png", new File(System.getProperty("tourshot")));
            } catch (java.io.IOException ex) {
               throw new RuntimeException(ex);
            }
         }
         log.clear();
         shelf.tourNext();
         check(shelf.touring() == -1 && log.isEmpty(), "after the last it ends, pressing nothing more");
         click(shelf, tourRow.x + 5, tourRow.y + 5, tourRow.x + 5, tourRow.y + 5);
         click(shelf, tourRow.x + 5, tourRow.y + 5, tourRow.x + 5, tourRow.y + 5);
         check(shelf.touring() == -1, "a second click on the row stops it");
         click(shelf, tourRow.x + 5, tourRow.y + 5, tourRow.x + 5, tourRow.y + 5);
         log.clear();
         java.awt.Rectangle byHand = shelf.rect(2);
         click(shelf, byHand.x + 5, byHand.y + 5, byHand.x + 5, byHand.y + 5);
         check(shelf.touring() == -1 && log.equals(List.of("+" + win, "+" + KeyEvent.VK_R, "-" + KeyEvent.VK_R, "-" + win)),
            "a shortcut pressed by hand ends the tour and is pressed: " + log);
         click(shelf, tourRow.x + 5, tourRow.y + 5, tourRow.x + 5, tourRow.y + 5);
         click(shelf, practiceRow.x + 5, practiceRow.y + 5, practiceRow.x + 5, practiceRow.y + 5);
         check(shelf.touring() == -1 && shelf.practicing(), "practice ends the tour");
         click(shelf, practiceRow.x + 5, practiceRow.y + 5, practiceRow.x + 5, practiceRow.y + 5);
         WindowsKey tourKey = new WindowsKey(keys);
         ShortcutShelf tourShelf = new ShortcutShelf(keys, () -> false, () -> { }, tourKey);
         tourShelf.tour(true);
         mouse(tourKey, MouseEvent.MOUSE_PRESSED, MouseEvent.BUTTON1);
         check(tourShelf.touring() == -1, "the key pressed ends the tour");
         mouse(tourKey, MouseEvent.MOUSE_RELEASED, MouseEvent.BUTTON1);
         tourShelf.tour(true);
         tourShelf.setVisible(false);
         tourShelf.tourNext();
         check(tourShelf.touring() == -1, "the shelf folded away ends the tour");
         log.clear();

         // Scan to press: the key and each shortcut light in turn, and a click anywhere presses the one lit.
         java.awt.Rectangle scanRow = shelf.rect(ShortcutShelf.SCAN_ROW);
         check(scanRow.y > practiceRow.y && scanRow.y + scanRow.height <= ShortcutShelf.HEIGHT
            && shelf.at(scanRow.x + 5, scanRow.y + 5) == ShortcutShelf.SCAN_ROW, "the scan row is below practice, inside the shelf");
         WindowsKey scanKey = new WindowsKey(keys);
         scanKey.setSize(Test.WIDTH, Test.HEIGHT - 24);
         ShortcutShelf scanShelf = new ShortcutShelf(keys, () -> false, () -> { }, scanKey);
         scanShelf.setSize(Test.WIDTH, ShortcutShelf.HEIGHT);
         int[] kept = {0};
         scanShelf.scanChanged = () -> kept[0]++;
         check(scanShelf.scanned() == ShortcutShelf.SCAN_NONE, "scan to press starts off");
         log.clear();
         click(scanShelf, scanRow.x + 5, scanRow.y + 5, scanRow.x + 5, scanRow.y + 5);
         check(scanShelf.scanning() && kept[0] == 1 && log.isEmpty() && scanShelf.scanned() == ShortcutShelf.SCAN_KEY,
            "a click on its row turns it on, kept, pressing nothing, and the key is lit first");
         paint(scanKey);
         mouse(scanKey, MouseEvent.MOUSE_PRESSED, MouseEvent.BUTTON1);
         check(log.isEmpty() && !scanKey.isDown(), "a press on the key is the switch, not the key going down");
         mouse(scanKey, MouseEvent.MOUSE_RELEASED, MouseEvent.BUTTON1);
         check(log.equals(List.of("+" + win, "-" + win)), "the switch with the key lit taps it, for Start: " + log);
         log.clear();
         for (int i = 0; i < ShortcutShelf.count(); i++) {
            scanShelf.scanNext();
            check(scanShelf.scanned() == i, "the scan lights shortcut " + i + " in turn: " + scanShelf.scanned());
         }
         scanShelf.scanNext();
         check(scanShelf.scanned() == ShortcutShelf.SCAN_ROW, "then its own row");
         scanShelf.scanNext();
         check(scanShelf.scanned() == ShortcutShelf.SCAN_KEY, "then round again to the key");
         scanShelf.scanNext();
         scanShelf.scanNext();
         scanShelf.scanNext();
         check(scanShelf.scanned() == 2, "the third shortcut, R, is lit");
         java.awt.Rectangle elsewhere = scanShelf.rect(6);
         click(scanShelf, elsewhere.x + 3, elsewhere.y + 3, elsewhere.x + 3, elsewhere.y + 3);
         check(log.equals(List.of("+" + win, "+" + KeyEvent.VK_R, "-" + KeyEvent.VK_R, "-" + win)) && scanShelf.scanned() == ShortcutShelf.SCAN_KEY,
            "a click anywhere on the shelf presses the one lit, Win+R, and the turn starts again at the key: " + log);
         if (System.getProperty("scanshot") != null) {
            scanShelf.scanNext();
            try {
               BufferedImage image = new BufferedImage(Test.WIDTH, ShortcutShelf.HEIGHT, BufferedImage.TYPE_INT_ARGB);
               scanShelf.paint(image.getGraphics());
               javax.imageio.ImageIO.write(image, "png", new File(System.getProperty("scanshot")));
            } catch (java.io.IOException ex) {
               throw new RuntimeException(ex);
            }
         }
         log.clear();
         scanShelf.setVisible(false);
         check(scanShelf.scanned() == ShortcutShelf.SCAN_NONE, "with the shelf folded away, nothing is lit");
         mouse(scanKey, MouseEvent.MOUSE_PRESSED, MouseEvent.BUTTON1);
         check(scanKey.isDown(), "and the key goes down as ever");
         mouse(scanKey, MouseEvent.MOUSE_RELEASED, MouseEvent.BUTTON1);
         scanShelf.setVisible(true);
         log.clear();
         click(scanShelf, scanRow.x + 5, scanRow.y + 5, scanRow.x + 5, scanRow.y + 5);
         check(!scanShelf.scanning() && kept[0] == 2 && log.isEmpty(), "a click on its own row turns it off, whatever is lit: " + log);
         scanShelf.setScanning(true);
         for (int i = 0; i <= ShortcutShelf.count(); i++) {
            scanShelf.scanNext();
         }
         scanShelf.scanPress();
         check(!scanShelf.scanning() && kept[0] == 3 && log.isEmpty(), "the switch with its own row lit turns it off too");

         java.awt.Rectangle hoverRow = shelf.rect(ShortcutShelf.HOVER_ROW);
         check(hoverRow.y > shelf.rect(ShortcutShelf.count() - 1).y && hoverRow.y + hoverRow.height <= ShortcutShelf.HEIGHT
            && shelf.at(hoverRow.x + 5, hoverRow.y + 5) == ShortcutShelf.HOVER_ROW, "the hover to press row is below the arrows, inside the shelf");
         // Hover to press, timed by hand: a time far ahead, so the real timer never reaches it.
         long t = System.currentTimeMillis() + 1_000_000_000L;
         boolean[] on = {false};
         int[] toggles = {0};
         ShortcutShelf hovering = new ShortcutShelf(keys, () -> on[0], () -> {
            on[0] = !on[0];
            toggles[0]++;
         });
         hovering.setSize(Test.WIDTH, ShortcutShelf.HEIGHT);
         Dwell d = hovering.dwell();
         d.at(0, t);
         d.tick(t + 5000);
         check(log.isEmpty() && d.progress(0, t + 500) == 0, "with hover to press off, resting on a shortcut presses nothing: " + log);
         click(hovering, hoverRow.x + 5, hoverRow.y + 5, hoverRow.x + 5, hoverRow.y + 5);
         check(on[0] && toggles[0] == 1 && log.isEmpty(), "a click on the hover row turns it on and presses no key: " + log);
         check(hovering.getAccessibleContext().getAccessibleName().contains("Win+E"), "the shelf still names its picked shortcut");
         d.at(-1, t);
         d.at(1, t);
         d.tick(t + Dwell.MS - 1);
         check(log.isEmpty() && Math.abs(d.progress(1, t + Dwell.MS / 2) - 0.5) < 1e-9 && d.progress(0, t + 500) == 0,
            "just short of a second, nothing yet, half way at half a second: " + log);
         d.tick(t + Dwell.MS);
         check(log.equals(List.of("+" + win, "+" + KeyEvent.VK_D, "-" + KeyEvent.VK_D, "-" + win)), "a second on Desktop presses Win+D: " + log);
         d.tick(t + 3 * Dwell.MS);
         check(log.size() == 4 && d.progress(1, t + 3 * Dwell.MS) == 0, "and only once while the pointer stays: " + log);
         paint(hovering);
         d.at(-1, t + 3 * Dwell.MS);
         d.at(1, t + 4 * Dwell.MS);
         d.tick(t + 5 * Dwell.MS);
         check(log.size() == 8, "leaving and coming back presses it again: " + log);
         log.clear();
         d.at(2, t);
         d.clicked();
         d.tick(t + 2 * Dwell.MS);
         check(log.isEmpty(), "a click while waiting calls the wait off: " + log);
         d.at(ShortcutShelf.HOVER_ROW, t);
         d.tick(t + Dwell.MS);
         check(!on[0] && toggles[0] == 2 && log.isEmpty(), "resting on the hover row turns it off again, hands free: " + log);
         d.at(-1, t);
         on[0] = true;
         WindowsKey resting = new WindowsKey(keys, () -> on[0]);
         resting.setSize(100, 106);
         resting.dwell().at(0, t);
         resting.dwell().tick(t + Dwell.MS / 3);
         paint(resting);
         resting.dwell().tick(t + Dwell.MS);
         check(log.equals(List.of("+" + win, "-" + win)) && !resting.isDown(), "resting on the key a second taps it, for Start: " + log);
         resting.dwell().at(-1, t);
         log.clear();
         resting.dwell().at(0, t);
         mouse(resting, MouseEvent.MOUSE_PRESSED, MouseEvent.BUTTON1);
         mouse(resting, MouseEvent.MOUSE_RELEASED, MouseEvent.BUTTON1);
         resting.dwell().tick(t + 2 * Dwell.MS);
         check(log.equals(List.of("+" + win, "-" + win)), "a click is one press, the hover not a second: " + log);
         resting.dwell().at(-1, t);
         log.clear();
         BufferedImage image = new BufferedImage(Test.WIDTH, ShortcutShelf.HEIGHT, BufferedImage.TYPE_INT_ARGB);
         shelf.paint(image.getGraphics());
         // The large key's shelf: the same shortcuts, twice as big, found where they are drawn.
         ShortcutShelf big = new ShortcutShelf(keys);
         big.setSize(2 * Test.WIDTH, 2 * ShortcutShelf.HEIGHT);
         for (int i = 0; i < ShortcutShelf.count(); i++) {
            java.awt.Rectangle r = big.rect(i);
            log.clear();
            click(big, 2 * r.x + r.width, 2 * r.y + r.height, 2 * r.x + r.width, 2 * r.y + r.height);
            int code = ShortcutShelf.code(i);
            check(log.equals(List.of("+" + win, "+" + code, "-" + code, "-" + win)), "on the large shelf, shortcut " + i + " makes Win+" + code + ": " + log);
         }
         image = new BufferedImage(big.getWidth(), big.getHeight(), BufferedImage.TYPE_INT_ARGB);
         big.paint(image.getGraphics());
         key.setSize(2 * Test.WIDTH, 2 * (Test.HEIGHT - 24));
         paint(key);
      });
      // The shelf and the key as one: a shortcut shows its chord on the key for a moment, and the key held lights the shelf.
      WindowsKey[] paired = new WindowsKey[1];
      SwingUtilities.invokeAndWait(() -> {
         log.clear();
         WindowsKey key = new WindowsKey(keys);
         key.setSize(100, 106);
         ShortcutShelf shelf = new ShortcutShelf(keys, () -> false, () -> { }, key);
         shelf.setSize(Test.WIDTH, ShortcutShelf.HEIGHT);
         check(key.echoed() == null && !shelf.keyHeld(), "nothing echoed or held at first");
         java.awt.Rectangle r = shelf.rect(0);
         click(shelf, r.x + 5, r.y + 5, r.x + 5, r.y + 5);
         check("Win+E".equals(key.echoed()) && !key.isDown() && log.equals(List.of("+" + win, "+" + KeyEvent.VK_E, "-" + KeyEvent.VK_E, "-" + win)),
            "a click on E makes Win+E once and the key shows Win+E without pressing Windows again: " + key.echoed() + " " + log);
         paint(key);
         r = shelf.rect(4);
         click(shelf, r.x + 5, r.y + 5, r.x + 5, r.y + 5);
         check("Win+←".equals(key.echoed()) && key.echoArrow() == KeyEvent.VK_LEFT, "an arrow echoes as Win+← with its snap: " + key.echoed());
         paint(key);
         // Each snap's little screen: left fills the left half, right the right, up all of it, down only a sliver.
         int[][] filled = new int[4][2];
         for (int a = 0; a < 4; a++) {
            BufferedImage snap = new BufferedImage(40, 30, BufferedImage.TYPE_INT_ARGB);
            java.awt.Graphics2D sg = snap.createGraphics();
            WindowsKey.drawSnap(sg, KeyEvent.VK_LEFT + a, 0, 0, 40, 26, java.awt.Color.GRAY, java.awt.Color.WHITE);
            for (int y = 0; y < 26; y++) {
               for (int x = 0; x < 40; x++) {
                  if (snap.getRGB(x, y) == java.awt.Color.WHITE.getRGB()) {
                     filled[a][x < 20 ? 0 : 1]++;
                  }
               }
            }
         }
         int l = 0, u = 1, rt = 2, d = 3;
         check(filled[l][0] > 300 && filled[l][1] == 0 && filled[rt][0] == 0 && filled[rt][1] > 300
            && filled[u][0] > 300 && filled[u][1] > 300 && filled[d][0] + filled[d][1] < 60 && filled[d][0] + filled[d][1] > 0,
            "each snap draws where the window goes: " + java.util.Arrays.deepToString(filled));
         mouse(key, MouseEvent.MOUSE_PRESSED, MouseEvent.BUTTON1);
         check(shelf.keyHeld(), "the key held: the shelf knows, to light its keys");
         shelf.paint(new BufferedImage(Test.WIDTH, ShortcutShelf.HEIGHT, BufferedImage.TYPE_INT_ARGB).getGraphics());
         mouse(key, MouseEvent.MOUSE_RELEASED, MouseEvent.BUTTON1);
         check(!shelf.keyHeld(), "let go: the shelf's keys go back");
         if (System.getProperty("litshot") != null) {
            // The shelf lit under a held key, above the key, as on the screen.
            mouse(key, MouseEvent.MOUSE_PRESSED, MouseEvent.BUTTON1);
            BufferedImage lit = new BufferedImage(Test.WIDTH, ShortcutShelf.HEIGHT + 106, BufferedImage.TYPE_INT_ARGB);
            java.awt.Graphics g = lit.getGraphics();
            shelf.paint(g);
            g.translate(8, ShortcutShelf.HEIGHT);
            key.paint(g);
            mouse(key, MouseEvent.MOUSE_RELEASED, MouseEvent.BUTTON1);
            try {
               javax.imageio.ImageIO.write(lit, "png", new File(System.getProperty("litshot")));
            } catch (java.io.IOException e) {
               throw new RuntimeException(e);
            }
         }
         paired[0] = key;
      });
      Thread.sleep(WindowsKey.ECHO_MS + 400);
      SwingUtilities.invokeAndWait(() -> check(paired[0].echoed() == null && paired[0].echoArrow() == 0, "the echo goes after a moment"));
      log.clear();
      // Where the key was left: kept in a file of its own, damaged or missing lines falling back to the defaults.
      File file = File.createTempFile("windows-key", ".txt");
      file.deleteOnExit();
      Placement fresh = Placement.load(new File(file.getPath() + ".missing"));
      check(fresh.x == -1 && fresh.bottom == -1 && fresh.size == 0 && fresh.shelf, "no file: the defaults, the shelf open for a first look");
      Placement left = new Placement();
      left.x = 300;
      left.bottom = 500;
      left.size = 2;
      left.shelf = true;
      left.hover = true;
      left.slid = true;
      left.scan = true;
      left.save(file);
      Placement back = Placement.load(file);
      check(back.x == 300 && back.bottom == 500 && back.size == 2 && back.shelf && back.hover && back.slid && back.scan && back.scale() == 2, "a place comes back as it was saved");
      check(!fresh.slid, "the slide lesson shows until the key has been slid");
      check(!fresh.hover && !fresh.scan, "hover to press and scan to press start off");
      java.nio.file.Files.write(file.toPath(), "x=12\nbottom=oops\nsize=9\nshelf=on\njunk\n".getBytes("utf-8"));
      back = Placement.load(file);
      check(back.x == -1 && back.bottom == -1 && back.size == 0 && back.shelf, "damaged lines are skipped, half a place is none");
      // The backlight: its row is the last, each click lights the caps in the next color and presses nothing, and it is kept.
      check(WindowsKey.light == 0 && WindowsKey.LIT.equals(new java.awt.Color(96, 182, 255)) && fresh.light == 0, "the backlight starts blue");
      left.light = 3;
      left.save(file);
      check(Placement.load(file).light == 3, "the backlight is kept: " + Placement.load(file).light);
      java.nio.file.Files.write(file.toPath(), "light=99\n".getBytes("utf-8"));
      check(Placement.load(file).light == 0, "a backlight out of range is blue");
      SwingUtilities.invokeAndWait(() -> {
         ShortcutShelf lighting = new ShortcutShelf(keys);
         lighting.setSize(Test.WIDTH, ShortcutShelf.HEIGHT);
         java.awt.Rectangle row = lighting.rect(ShortcutShelf.LIGHT_ROW);
         check(row.y > lighting.rect(ShortcutShelf.SCAN_ROW).y && row.y + row.height <= ShortcutShelf.HEIGHT
            && lighting.at(row.x + 5, row.y + 5) == ShortcutShelf.LIGHT_ROW, "the backlight row is below scan to press, inside the shelf");
         int[] changed = {0};
         lighting.lightChanged = () -> changed[0]++;
         log.clear();
         click(lighting, row.x + 5, row.y + 5, row.x + 5, row.y + 5);
         check(WindowsKey.light == 1 && changed[0] == 1 && log.isEmpty() && !WindowsKey.LIT.equals(new java.awt.Color(96, 182, 255)),
            "a click on it lights the caps green, kept, pressing nothing: " + WindowsKey.LIGHT_NAMES[WindowsKey.light] + " " + log);
         lighting.dispatchEvent(new MouseEvent(lighting, MouseEvent.MOUSE_MOVED, 0, 0, row.x + 5, row.y + 5, 0, false, MouseEvent.NOBUTTON));
         check(lighting.getToolTipText().startsWith("Backlight: Green"), "pointing at it names the light: " + lighting.getToolTipText());
         BufferedImage before = new BufferedImage(Test.WIDTH, ShortcutShelf.HEIGHT, BufferedImage.TYPE_INT_ARGB);
         lighting.paint(before.getGraphics());
         for (int n = 2; n < WindowsKey.LIGHT_NAMES.length; n++) {
            click(lighting, row.x + 5, row.y + 5, row.x + 5, row.y + 5);
         }
         check(WindowsKey.light == WindowsKey.LIGHT_NAMES.length - 1, "each click the next light, to the last: " + WindowsKey.light);
         if (System.getProperty("lightshot") != null) {
            try {
               WindowsKey.light(2);
               WindowsKey lightKey = new WindowsKey(keys);
               lightKey.setSize(Test.WIDTH, Test.HEIGHT - 24);
               BufferedImage image = new BufferedImage(Test.WIDTH, ShortcutShelf.HEIGHT + Test.HEIGHT - 24, BufferedImage.TYPE_INT_ARGB);
               java.awt.Graphics g = image.getGraphics();
               lighting.paint(g);
               g.translate(0, ShortcutShelf.HEIGHT);
               lightKey.paint(g);
               javax.imageio.ImageIO.write(image, "png", new File(System.getProperty("lightshot")));
               WindowsKey.light(WindowsKey.LIGHT_NAMES.length - 1);
            } catch (java.io.IOException ex) {
               throw new RuntimeException(ex);
            }
         }
         click(lighting, row.x + 5, row.y + 5, row.x + 5, row.y + 5);
         check(WindowsKey.light == 0 && WindowsKey.LIT.equals(new java.awt.Color(96, 182, 255)) && changed[0] == WindowsKey.LIGHT_NAMES.length,
            "and after the last, blue again");
         // The other caps are drawn in the light: the shelf in green differs from the shelf in blue.
         BufferedImage after = new BufferedImage(Test.WIDTH, ShortcutShelf.HEIGHT, BufferedImage.TYPE_INT_ARGB);
         lighting.paint(after.getGraphics());
         check(differs(before, after, lighting.rect(0)), "the E cap's glow is drawn in the light");
      });
      // A phone gets the dock: every shortcut a key a finger wide, none over another, each found where it is drawn.
      check(Test.dock(390, 776) && Test.dock(800, 366) && !Test.dock(800, 600) && !Test.dock(1920, 1080), "a phone's screen gets the dock, a bigger one the small key");
      for (int width : new int[] {360 - Test.DOCK_KEY, Test.DOCK_WIDTH - Test.DOCK_KEY}) {
         List<String> sent = new ArrayList<>();
         ShortcutShelf docked = new ShortcutShelf(new WindowsKey.Keys() {
            @Override
            public void press(int keyCode) {
               sent.add("+" + keyCode);
            }

            @Override
            public void release(int keyCode) {
               sent.add("-" + keyCode);
            }
         });
         docked.setDock(true);
         docked.setSize(width, Test.DOCK_HEIGHT - Test.DOCK_STRIP);
         for (int i = 0; i < ShortcutShelf.count(); i++) {
            java.awt.Rectangle r = docked.rect(i);
            check(r.width >= 44 && r.height >= 44 && new java.awt.Rectangle(docked.getSize()).contains(r), "the dock's key " + i + " is a finger wide and on the dock: " + r);
            for (int j = 0; j < i; j++) {
               check(!r.intersects(docked.rect(j)), "the dock's keys " + j + " and " + i + " do not overlap");
            }
            sent.clear();
            click(docked, r.x + r.width / 2, r.y + r.height / 2, r.x + r.width / 2, r.y + r.height / 2);
            check(sent.equals(List.of("+" + win, "+" + ShortcutShelf.code(i), "-" + ShortcutShelf.code(i), "-" + win)), "a tap on the dock's key " + i + " makes Win+it: " + sent);
         }
         check(docked.rect(ShortcutShelf.HOVER_ROW).isEmpty(), "the dock has no hover to press switch");
         // Practice, Show me, Scan to press and the backlight: keys a finger wide too, side by side under the arrows, clear of the others.
         for (int row : new int[] {ShortcutShelf.PRACTICE_ROW, ShortcutShelf.TOUR_ROW, ShortcutShelf.SCAN_ROW, ShortcutShelf.LIGHT_ROW}) {
            java.awt.Rectangle r = docked.rect(row);
            check(r.width >= 44 && r.height >= 44 && new java.awt.Rectangle(docked.getSize()).contains(r) && r.y > docked.rect(ShortcutShelf.count() - 1).y,
               "the dock's row " + row + " is a finger wide, on the dock, under the arrows: " + r);
            for (int j = 0; j < row; j++) {
               check(!r.intersects(docked.rect(j)), "the dock's rows " + j + " and " + row + " do not overlap");
            }
            check(docked.at(r.x + r.width / 2, r.y + r.height / 2) == row, "the dock's row " + row + " is found where it is drawn");
         }
         java.awt.Rectangle p = docked.rect(ShortcutShelf.PRACTICE_ROW);
         sent.clear();
         click(docked, p.x + 5, p.y + 5, p.x + 5, p.y + 5);
         check(docked.practicing() && docked.asked() >= 0 && sent.isEmpty(), "a tap on the dock's Practice asks for a shortcut and presses nothing");
         paint(docked);
         click(docked, p.x + 5, p.y + 5, p.x + 5, p.y + 5);
         check(!docked.practicing(), "a second tap stops practice");
         java.awt.Rectangle t = docked.rect(ShortcutShelf.TOUR_ROW);
         sent.clear();
         click(docked, t.x + 5, t.y + 5, t.x + 5, t.y + 5);
         check(docked.touring() == 0 && sent.equals(List.of("+" + win, "+" + KeyEvent.VK_E, "-" + KeyEvent.VK_E, "-" + win)),
            "a tap on the dock's Show me starts the tour with Win+E: " + sent);
         paint(docked);
         click(docked, t.x + 5, t.y + 5, t.x + 5, t.y + 5);
         check(docked.touring() == -1, "a second tap stops it");
         java.awt.Rectangle s = docked.rect(ShortcutShelf.SCAN_ROW);
         click(docked, s.x + 5, s.y + 5, s.x + 5, s.y + 5);
         check(docked.scanning() && docked.scanned() == ShortcutShelf.SCAN_KEY, "a tap on the dock's Scan to press turns it on, ringing the key first");
         paint(docked);
         click(docked, s.x + 5, s.y + 5, s.x + 5, s.y + 5);
         check(!docked.scanning(), "a tap on it again turns it off");
         paint(docked);
         java.awt.Rectangle l = docked.rect(ShortcutShelf.LIGHT_ROW);
         sent.clear();
         click(docked, l.x + 5, l.y + 5, l.x + 5, l.y + 5);
         check(WindowsKey.light == 1 && sent.isEmpty(), "a tap on the dock's backlight lights it green, pressing nothing");
         paint(docked);
         WindowsKey.light(0);
      }
      // Let go partly off a side, the key tucks into it; wholly on the screen, it does not.
      check(EdgeTab.side(-1, 116, 1000) == -1 && EdgeTab.side(885, 116, 1000) == 1 && EdgeTab.side(0, 116, 1000) == 0
         && EdgeTab.side(884, 116, 1000) == 0, "a window let go partly off the left or right side tucks into it");
      for (int side : new int[] {-1, 1, 0}) {
         Placement in = new Placement();
         in.tuck = side;
         in.save(file);
         check(Placement.load(file).tuck == side, "the side it is tucked into is kept: " + side);
      }
      if (!java.awt.GraphicsEnvironment.isHeadless()) {
         SwingUtilities.invokeAndWait(() -> {
            file.delete();
            // On a phone's screen, upright and on its side: the dock, across the bottom above the taskbar.
            Placement mine = new Placement();
            mine.x = 300;
            mine.bottom = 500;
            mine.hover = true;
            mine.save(file);
            for (java.awt.Dimension phone : new java.awt.Dimension[] {new java.awt.Dimension(390, 776), new java.awt.Dimension(800, 366)}) {
               JFrame dock = Test.open(keys, file, phone);
               int w = Math.min(phone.width, Test.DOCK_WIDTH);
               check(dock.getBounds().equals(new java.awt.Rectangle(phone.width - w, phone.height - Test.DOCK_TASKBAR - Test.DOCK_HEIGHT, w, Test.DOCK_HEIGHT)),
                  "the dock lies across the bottom of a " + phone.width + " by " + phone.height + " screen: " + dock.getBounds());
               check(find(dock.getContentPane(), Test.KEY_SIZE + "Small, click for Medium") == null, "the dock has no size button");
               // As below: a peer (still hidden) lets validate() lay out a window that was never shown.
               dock.addNotify();
               dock.validate();
               ShortcutShelf keysOf = (ShortcutShelf) find(dock.getContentPane(), null);
               check(keysOf.getWidth() == w - Test.DOCK_KEY && keysOf.getHeight() == Test.DOCK_HEIGHT - Test.DOCK_STRIP, "its shortcuts lie beside the key: " + keysOf.getBounds());
               if (System.getProperty("dockshot") != null && phone.width < 600) {
                  shot(dock, System.getProperty("dockshot"));
               }
               javax.swing.JButton hide = find(dock.getContentPane(), Test.HIDE_SHORTCUTS);
               hide.doClick();
               check(dock.getWidth() == Test.DOCK_KEY && dock.getX() + dock.getWidth() == phone.width && dock.getHeight() == Test.DOCK_HEIGHT, "without its shortcuts the dock is the key alone: " + dock.getBounds());
               hide.doClick();
               Placement kept = Placement.load(file);
               check(kept.x == 300 && kept.bottom == 500 && kept.hover && kept.shelf, "the dock leaves the small key's own place as it was: " + kept.x + ", " + kept.bottom);
               dock.dispose();
            }
            file.delete();
            JFrame frame = Test.open(keys, file);
            check(frame.isAlwaysOnTop() && !frame.getFocusableWindowState() && frame.isUndecorated(),
               "the window stays on top, borderless, without taking the keyboard");
            check(!frame.isVisible() && frame.getWidth() == Test.WIDTH, "open() builds it without showing it");
            javax.swing.JButton more = find(frame.getContentPane(), Test.HIDE_SHORTCUTS);
            check(more != null && frame.getHeight() == Test.HEIGHT + ShortcutShelf.HEIGHT, "the first time, the shelf is open");
            more.doClick();
            check(Test.SHOW_SHORTCUTS.equals(more.getAccessibleContext().getAccessibleName()) && frame.getHeight() == Test.HEIGHT,
               "and closes");
            int bottom = frame.getY() + frame.getHeight();
            more.doClick();
            check(frame.getHeight() == Test.HEIGHT + ShortcutShelf.HEIGHT && frame.getY() + frame.getHeight() == bottom,
               "the shortcuts open upward, keeping the key where it was");
            // A window that was never shown is not laid out; a peer (still hidden) lets validate() do it.
            frame.addNotify();
            frame.validate();
            ShortcutShelf shelf = (ShortcutShelf) find(frame.getContentPane(), null);
            check(shelf.isVisible() && shelf.getHeight() == ShortcutShelf.HEIGHT, "the shelf gets its height: " + shelf.getHeight());
            java.awt.Rectangle row = shelf.rect(ShortcutShelf.HOVER_ROW);
            click(shelf, row.x + 5, row.y + 5, row.x + 5, row.y + 5);
            check(Placement.load(file).hover, "hover to press is kept once turned on");
            WindowsKey frameKey = (WindowsKey) frame.getContentPane().getComponent(1);
            check(frameKey.teaching(), "a first start shows the slide lesson");
            frameKey.dwell().at(0, System.currentTimeMillis() - Dwell.MS * 2 / 3);
            shelf.dwell().at(1, System.currentTimeMillis() - Dwell.MS / 3);
            if (System.getProperty("shot") != null) {
               shot(frame, System.getProperty("shot"));
            }
            frameKey.dwell().at(-1);
            shelf.dwell().at(-1);
            click(shelf, row.x + 5, row.y + 5, row.x + 5, row.y + 5);
            check(!Placement.load(file).hover, "and off");
            more.doClick();
            check(frame.getHeight() == Test.HEIGHT && frame.getY() + frame.getHeight() == bottom && !shelf.isVisible(), "and close again");
            check(Placement.load(file).x == frame.getX() && Placement.load(file).bottom == bottom, "the place is kept once the user acts");
            javax.swing.JButton size = find(frame.getContentPane(), Test.KEY_SIZE + "Small, click for Medium");
            int right = frame.getX() + frame.getWidth();
            size.doClick();
            check(frame.getWidth() == Math.round(Test.WIDTH * 1.5) && frame.getHeight() == Math.round(Test.HEIGHT * 1.5)
               && frame.getX() + frame.getWidth() == right && frame.getY() + frame.getHeight() == bottom,
               "Medium makes it half again as big, its bottom right corner kept: " + frame.getBounds());
            check(Test.KEY_SIZE.concat("Medium, click for Large").equals(size.getAccessibleContext().getAccessibleName()), "the size button says what it is");
            size.doClick();
            more.doClick();
            check(frame.getWidth() == 2 * Test.WIDTH && frame.getHeight() == 2 * (Test.HEIGHT + ShortcutShelf.HEIGHT), "Large, with the shelf: " + frame.getBounds());
            frame.validate();
            check(shelf.getWidth() == 2 * Test.WIDTH && shelf.getHeight() == 2 * ShortcutShelf.HEIGHT, "the large shelf is twice as big: " + shelf.getSize());
            if (System.getProperty("bigshot") != null) {
               shot(frame, System.getProperty("bigshot"));
            }
            java.awt.Rectangle was = frame.getBounds();
            frame.dispose();
            // Opened again, it is where it was left, as big, with the shelf open.
            JFrame again = Test.open(keys, file);
            check(again.getBounds().equals(was) && find(again.getContentPane(), Test.HIDE_SHORTCUTS) != null,
               "opened again, it comes back as it was left: " + again.getBounds() + " vs " + was);
            again.dispose();
            // Left off the screen (a smaller screen since), it comes back whole on this one.
            Placement off = new Placement();
            off.x = 100000;
            off.bottom = 100000;
            off.save(file);
            JFrame lost = Test.open(keys, file);
            java.awt.Dimension screen = java.awt.Toolkit.getDefaultToolkit().getScreenSize();
            check(lost.getX() + lost.getWidth() == screen.width && lost.getY() + lost.getHeight() == screen.height,
               "a place off the screen is brought back onto it: " + lost.getBounds());
            lost.dispose();
            off.x = 0;
            off.bottom = 10;
            off.save(file);
            lost = Test.open(keys, file);
            check(lost.getX() == 0 && lost.getY() == 0, "and so is one above it: " + lost.getBounds());
            lost.dispose();
            // Let go partly off the right side, it tucks into it as a slim tab, kept for the next start.
            file.delete();
            tucked[0] = Test.open(keys, file);
            JFrame t = tucked[0];
            t.addNotify();
            t.validate();
            java.awt.Component grip = ((java.awt.Container) t.getContentPane().getComponent(0)).getComponent(0);
            int startX = t.getX();
            grip.dispatchEvent(new MouseEvent(grip, MouseEvent.MOUSE_PRESSED, 0, MouseEvent.BUTTON1_DOWN_MASK, 5, 5, 1, false, MouseEvent.BUTTON1));
            grip.dispatchEvent(new MouseEvent(grip, MouseEvent.MOUSE_DRAGGED, 0, MouseEvent.BUTTON1_DOWN_MASK, 5 + screen.width - startX - 40, 5, 1, false, MouseEvent.NOBUTTON));
            check(EdgeTab.side(t.getX(), t.getWidth(), screen.width) == 1, "the drag took it past the right side: " + t.getBounds());
            javax.swing.JLabel name = (javax.swing.JLabel) ((java.awt.Container) grip).getComponent(0);
            check(Test.LET_GO_TUCK.equals(name.getText()), "the strip says letting go there tucks it: " + name.getText());
            grip.dispatchEvent(new MouseEvent(grip, MouseEvent.MOUSE_RELEASED, 0, 0, 5 + screen.width - startX - 40, 5, 1, false, MouseEvent.BUTTON1));
            EdgeTab edge = (EdgeTab) t.getContentPane().getComponent(2);
            WindowsKey hidden = (WindowsKey) t.getContentPane().getComponent(1);
            check(t.getWidth() == EdgeTab.WIDTH && t.getX() + t.getWidth() == screen.width && edge.isVisible() && !hidden.isVisible()
               && Test.NAME.equals(name.getText()), "let go there, it is a tab at the right side: " + t.getBounds());
            check(Placement.load(file).tuck == 1, "and that is kept");
            t.validate();
            if (System.getProperty("tuckshot") != null) {
               shot(t, System.getProperty("tuckshot"));
            }
            paint(edge);
            int tabBottom = t.getY() + t.getHeight();
            click(edge, 5, 5, 5, 5);
            check(hidden.isVisible() && !edge.isVisible() && t.getX() + t.getWidth() == screen.width && t.getY() + t.getHeight() == tabBottom
               && t.getWidth() == Test.WIDTH, "a click on the tab brings the key out against that side: " + t.getBounds());
            hidden.dispatchEvent(new MouseEvent(hidden, MouseEvent.MOUSE_ENTERED, 0, 0, 5, 5, 0, false, MouseEvent.NOBUTTON));
            hidden.dispatchEvent(new MouseEvent(hidden, MouseEvent.MOUSE_EXITED, 0, 0, -1, -1, 0, false, MouseEvent.NOBUTTON));
         });
         // A moment after the pointer leaves it, it goes back in.
         Thread.sleep(Test.TUCK_BACK_MS + 400);
         SwingUtilities.invokeAndWait(() -> {
            JFrame t = tucked[0];
            EdgeTab edge = (EdgeTab) t.getContentPane().getComponent(2);
            java.awt.Dimension screen = java.awt.Toolkit.getDefaultToolkit().getScreenSize();
            check(edge.isVisible() && t.getWidth() == EdgeTab.WIDTH, "after the pointer leaves, it tucks back in: " + t.getBounds());
            // Space or Enter on the tab brings it out for good.
            for (java.awt.event.KeyListener l : edge.getKeyListeners()) {
               l.keyReleased(new KeyEvent(edge, KeyEvent.KEY_RELEASED, 0, 0, KeyEvent.VK_ENTER, (char) 10));
            }
            check(!edge.isVisible() && t.getX() + t.getWidth() == screen.width && Placement.load(file).tuck == 0, "Enter on the tab brings it out for good");
            // Let go partly off the left side, it tucks in there, and opens there next time.
            java.awt.Component grip = ((java.awt.Container) t.getContentPane().getComponent(0)).getComponent(0);
            grip.dispatchEvent(new MouseEvent(grip, MouseEvent.MOUSE_PRESSED, 0, MouseEvent.BUTTON1_DOWN_MASK, 5, 5, 1, false, MouseEvent.BUTTON1));
            grip.dispatchEvent(new MouseEvent(grip, MouseEvent.MOUSE_DRAGGED, 0, MouseEvent.BUTTON1_DOWN_MASK, 5 - t.getX() - 30, 5, 1, false, MouseEvent.NOBUTTON));
            grip.dispatchEvent(new MouseEvent(grip, MouseEvent.MOUSE_RELEASED, 0, 0, 5, 5, 1, false, MouseEvent.BUTTON1));
            check(t.getX() == 0 && t.getWidth() == EdgeTab.WIDTH && edge.side == -1 && Placement.load(file).tuck == -1, "and tucks into the left side: " + t.getBounds());
            t.dispose();
            JFrame again = Test.open(keys, file);
            check(again.getX() == 0 && again.getWidth() == EdgeTab.WIDTH, "opened again, it is still tucked in: " + again.getBounds());
            again.dispose();
            // A press on the strip that does not move it leaves it where it is.
            file.delete();
            JFrame still = Test.open(keys, file);
            java.awt.Rectangle was = still.getBounds();
            java.awt.Component g2 = ((java.awt.Container) still.getContentPane().getComponent(0)).getComponent(0);
            click(g2, 5, 5, 5, 5);
            check(still.getBounds().equals(was) && Placement.load(file).tuck == 0, "a press on the strip without a drag does not tuck it");
            still.dispose();
         });
      }
      System.out.println("WindowsKeyCheck: all checks passed");
      System.exit(0);
   }

   private static final JFrame[] tucked = new JFrame[1];

   private static void mouse(WindowsKey key, int id, int button) {
      key.dispatchEvent(new MouseEvent(key, id, 0, 0, 50, 50, 1, false, button));
   }

   private static void click(java.awt.Component c, int x, int y, int upX, int upY) {
      c.dispatchEvent(new MouseEvent(c, MouseEvent.MOUSE_PRESSED, 0, MouseEvent.BUTTON1_DOWN_MASK, x, y, 1, false, MouseEvent.BUTTON1));
      c.dispatchEvent(new MouseEvent(c, MouseEvent.MOUSE_RELEASED, 0, 0, upX, upY, 1, false, MouseEvent.BUTTON1));
   }

   /** The button with that accessible name in the window (with null, the shortcut shelf). */
   private static javax.swing.JButton find(java.awt.Container in, String name) {
      for (java.awt.Component c : in.getComponents()) {
         if (c instanceof javax.swing.JButton && (name == null ? c instanceof ShortcutShelf
            : name.equals(c.getAccessibleContext().getAccessibleName()))) {
            return (javax.swing.JButton) c;
         }
         if (c instanceof java.awt.Container) {
            javax.swing.JButton b = find((java.awt.Container) c, name);
            if (b != null) {
               return b;
            }
         }
      }
      return null;
   }

   /** The window drawn into a PNG without showing it, to look at the layout. */
   private static void shot(JFrame frame, String path) {
      try {
         BufferedImage image = new BufferedImage(frame.getWidth(), frame.getHeight(), BufferedImage.TYPE_INT_ARGB);
         frame.getContentPane().paint(image.getGraphics());
         javax.imageio.ImageIO.write(image, "png", new java.io.File(path));
      } catch (java.io.IOException e) {
         throw new RuntimeException(e);
      }
   }

   private static void drag(WindowsKey key, int x, int y) {
      key.dispatchEvent(new MouseEvent(key, MouseEvent.MOUSE_DRAGGED, 0, MouseEvent.BUTTON1_DOWN_MASK, x, y, 1, false, MouseEvent.NOBUTTON));
   }

   /** Draws the key into an image, up and down, so a drawing mistake throws here. */
   private static void paint(javax.swing.JComponent key) {
      BufferedImage image = new BufferedImage(key.getWidth(), key.getHeight(), BufferedImage.TYPE_INT_ARGB);
      key.paint(image.getGraphics());
   }

   /** Whether two pictures differ anywhere in r. */
   private static boolean differs(BufferedImage a, BufferedImage b, java.awt.Rectangle r) {
      for (int y = r.y; y < r.y + r.height; y++) {
         for (int x = r.x; x < r.x + r.width; x++) {
            if (a.getRGB(x, y) != b.getRGB(x, y)) {
               return true;
            }
         }
      }
      return false;
   }

   private static void check(boolean ok, String what) {
      if (!ok) {
         System.out.println("FAILED: " + what);
         System.exit(1);
      }
   }
}
