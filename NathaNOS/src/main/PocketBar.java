package main;

import java.awt.Component;
import java.awt.Rectangle;
import java.awt.Window;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JFrame;
import javax.swing.JInternalFrame;
import javax.swing.JPanel;

/**
 * The taskbar on a phone-sized screen. There most apps open a window as big as the screen, over the taskbar, so the
 * only way back to the desktop was to close the app. While such a window is up, the taskbar leaves the desktop for a
 * borderless window of its own right under the app's, past the screen's bottom edge: the browser page draws all the
 * windows scaled to fit, so the app and the taskbar under it both show. When no window covers the taskbar any more
 * (closed, or minimized by its button), the taskbar goes back onto the desktop.
 */
final class PocketBar {
   private final JFrame window = new JFrame();
   private final JInternalFrame home;
   private final JPanel bar;
   private final int screenWidth;
   private final int screenHeight;

   /** bar is the taskbar's panel, which lives in home (the taskbar on the desktop) while nothing covers it. */
   PocketBar(JInternalFrame home, JPanel bar, Main screen) {
      this.home = home;
      this.bar = bar;
      this.screenWidth = screen.getWidth();
      this.screenHeight = screen.getHeight();
      this.window.setUndecorated(true);
      // Like the desktop: a press on the taskbar must not take the app's window out of the front.
      this.window.setFocusableWindowState(false);
      this.window.getContentPane().setBackground(LauncherWindow.BAR);
      this.window.setCursor(screen.getCursor());
   }

   /** A screen too small for windows beside each other: narrower than 600 pixels (a phone upright) or shorter than 500 (on its side). */
   static boolean fits(int screenWidth, int screenHeight) {
      return screenWidth < 600 || screenHeight < 500;
   }

   /** True for the taskbar's own window, which is no app's. */
   boolean owns(Object window) {
      return window == this.window;
   }

   /** True while the taskbar rides under an app's window. */
   boolean docked() {
      return this.window.isVisible();
   }

   /** Moves the taskbar under the app windows covering it, or back onto the desktop when none does. */
   void follow(List<TaskList.Task> showing) {
      List<Rectangle> open = new ArrayList<>();
      for (TaskList.Task task : showing) {
         Component window = task.window;
         if (window instanceof Window && window.isVisible()) {
            open.add(window.getBounds());
         }
      }
      Rectangle dock = dock(open, this.screenWidth, this.screenHeight, this.home.getHeight());
      if (dock == null) {
         if (this.docked()) {
            this.window.setVisible(false);
            this.home.add(this.bar);
            this.home.revalidate();
            this.home.repaint();
         }
         return;
      }
      if (!this.docked()) {
         this.window.add(this.bar);
      }
      if (!dock.equals(this.window.getBounds()) || !this.docked()) {
         this.window.setBounds(dock);
         this.window.setVisible(true);
         this.window.validate();
      }
   }

   /**
    * Where the taskbar's window goes: under the lowest of the windows that reach over the taskbar (the bottom
    * barHeight of the screen), as wide as the screen or the widest of them. Null when none reaches it.
    */
   static Rectangle dock(List<Rectangle> windows, int screenWidth, int screenHeight, int barHeight) {
      Rectangle dock = null;
      for (Rectangle window : windows) {
         // A window placed above or left of the screen is drawn at its edge.
         int right = Math.max(0, window.x) + window.width;
         int bottom = Math.max(0, window.y) + window.height;
         if (bottom > screenHeight - barHeight && window.y < screenHeight && window.x < screenWidth && right > 0) {
            if (dock == null) {
               dock = new Rectangle(0, screenHeight, screenWidth, barHeight);
            }
            dock.y = Math.max(dock.y, bottom);
            dock.width = Math.max(dock.width, right);
         }
      }
      return dock;
   }
}
