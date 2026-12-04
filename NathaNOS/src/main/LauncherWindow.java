package main;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import javax.swing.ImageIcon;
import javax.swing.JComponent;
import javax.swing.JInternalFrame;
import javax.swing.JPanel;
import javax.swing.Timer;
import javax.swing.plaf.basic.BasicInternalFrameUI;

/** The taskbar: the MENU button, a button for each open app window, a clock, and Show desktop at the right end. */
public class LauncherWindow extends JInternalFrame {
   static final Color BAR = new Color(18, 26, 42);
   static final Color HOVER = new Color(44, 58, 84);
   static final Color ON = new Color(56, 74, 106);
   private static final int START_WIDTH = 116;
   private static final int CLOCK_WIDTH = 96;
   private static final int SHOW_DESKTOP_WIDTH = 16;
   private static final int MAX_TASK_WIDTH = 190;
   private static final String[] MONTHS = {"Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"};

   public JPanel panel = new JPanel();
   private final Main screen;
   private final TaskList tasks;
   private final List<TaskList.Task> shown = new ArrayList<>();
   private final List<FlatButton> taskButtons = new ArrayList<>();
   private final TrayClock clock = new TrayClock();
   /** On a phone-sized screen, carries the taskbar under an app window that covers it; null on a bigger screen. */
   private final PocketBar pocket;

   public LauncherWindow(Main screen, TaskList tasks) {
      super("Launcher", false, false, false);
      this.screen = screen;
      this.tasks = tasks;
      this.setBorder(null);
      this.setSize(screen.getWidth(), Math.max(36, screen.getHeight() / 20));
      this.setLocation(0, screen.getHeight() - this.getHeight());
      this.setVisible(true);
      this.setCursor(screen.getCursor());
      ((BasicInternalFrameUI)this.getUI()).setNorthPane(null);
      this.add(this.panel);
      this.panel.setBackground(BAR);
      this.panel.setLayout(null);
      this.pocket = PocketBar.fits(screen.getWidth(), screen.getHeight()) ? new PocketBar(this, this.panel, screen) : null;

      FlatButton start = new FlatButton(
         new ImageIcon("assets/NathaNOS.png").getImage(), "NathaNOS", "MENU", new Color(0, 120, 215), new Color(0, 150, 255), null,
         () -> {
            if (this.pocket != null && this.pocket.docked()) {
               // Under an app the button is the way home: the desktop first, its menu on the next press.
               this.showDesktop();
               return;
            }
            screen.desktopMenu.hideMenu();
            screen.calendar.hideMenu();
            screen.iconTip.hideTip();
            screen.startMenu.toggleVisibility();
         }
      );
      start.setBounds(4, 0, START_WIDTH, this.getHeight());
      this.panel.add(start);
      this.clock.setBounds(this.getWidth() - SHOW_DESKTOP_WIDTH - CLOCK_WIDTH, 0, CLOCK_WIDTH, this.getHeight());
      this.panel.add(this.clock);
      JComponent showDesktop = new ShowDesktop();
      showDesktop.setBounds(this.getWidth() - SHOW_DESKTOP_WIDTH, 0, SHOW_DESKTOP_WIDTH, this.getHeight());
      this.panel.add(showDesktop);

      Timer timer = new Timer(500, e -> this.refresh());
      timer.start();
   }

   /** Follows windows opening and closing, which window is active, and the time. */
   void refresh() {
      List<TaskList.Task> showing = this.tasks.showing();
      if (this.pocket != null) {
         this.pocket.follow(showing);
      }
      if (!showing.equals(this.shown)) {
         this.shown.clear();
         this.shown.addAll(showing);
         this.layoutTasks();
      }
      for (int i = 0; i < this.shown.size(); i++) {
         this.taskButtons.get(i).setOn(!this.shown.get(i).minimized && this.shown.get(i).isActive());
      }
      this.clock.repaint();
   }

   private void layoutTasks() {
      for (FlatButton button : this.taskButtons) {
         this.panel.remove(button);
      }
      this.taskButtons.clear();
      int left = START_WIDTH + 12;
      int room = this.getWidth() - SHOW_DESKTOP_WIDTH - CLOCK_WIDTH - 8 - left;
      int width = this.shown.isEmpty() ? 0 : Math.min(MAX_TASK_WIDTH, room / this.shown.size());
      for (int i = 0; i < this.shown.size(); i++) {
         TaskList.Task task = this.shown.get(i);
         int at = i;
         FlatButton button = new FlatButton(task.icon, task.name, AppIcon.words(task.name), null, HOVER, ON, () -> this.tasks.press(task, this.buttonBounds(at)));
         button.setBounds(left + i * width, 0, width, this.getHeight());
         this.taskButtons.add(button);
         this.panel.add(button);
      }
      this.panel.repaint();
   }

   /** True for the window the taskbar rides in on a phone-sized screen, which is no app's. */
   boolean owns(Object window) {
      return this.pocket != null && this.pocket.owns(window);
   }

   /** Where taskbar button i is on the desktop, for the outlines a minimized window flies into. */
   private Rectangle buttonBounds(int i) {
      return Zoom.on(this.taskButtons.get(i), this.screen.desktopPane);
   }

   /** Minimizes every window to its button, or, when they are all minimized already, brings them all back. */
   private void showDesktop() {
      this.refresh();
      // A copy: minimizing a window makes the taskbar look again, mid-loop.
      List<TaskList.Task> shown = new ArrayList<>(this.shown);
      boolean restore = this.tasks.allMinimized(shown);
      for (int i = 0; i < shown.size(); i++) {
         TaskList.Task task = shown.get(i);
         if (restore) {
            this.tasks.restore(task, this.buttonBounds(i));
         } else if (!task.minimized) {
            this.tasks.minimize(task, this.buttonBounds(i));
         }
      }
   }

   /** A thin strip at the right end of the taskbar, as on Windows: a click shows the desktop. */
   private final class ShowDesktop extends JComponent {
      private boolean hovered;

      ShowDesktop() {
         this.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
               ShowDesktop.this.hovered = true;
               ShowDesktop.this.repaint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
               ShowDesktop.this.hovered = false;
               ShowDesktop.this.repaint();
            }

            @Override
            public void mouseClicked(MouseEvent e) {
               if (e.getButton() == MouseEvent.BUTTON1) {
                  LauncherWindow.this.showDesktop();
               }
            }
         });
      }

      @Override
      protected void paintComponent(Graphics g) {
         if (this.hovered) {
            g.setColor(HOVER);
            g.fillRect(1, 0, this.getWidth() - 1, this.getHeight());
         }
         g.setColor(ON);
         g.fillRect(0, 6, 1, this.getHeight() - 12);
      }
   }

   /** The time and date at the right end of the taskbar; a click opens the calendar above it. */
   private final class TrayClock extends JComponent {
      private boolean hovered;

      TrayClock() {
         this.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
               TrayClock.this.hovered = true;
               TrayClock.this.repaint();
            }

            @Override
            public void mouseExited(MouseEvent e) {
               TrayClock.this.hovered = false;
               TrayClock.this.repaint();
            }

            @Override
            public void mouseClicked(MouseEvent e) {
               if (e.getButton() == MouseEvent.BUTTON1) {
                  LauncherWindow.this.screen.startMenu.hideMenu();
                  LauncherWindow.this.screen.desktopMenu.hideMenu();
                  LauncherWindow.this.screen.iconTip.hideTip();
                  LauncherWindow.this.screen.calendar.toggleVisibility();
                  TrayClock.this.repaint();
               }
            }
         });
      }

      @Override
      @SuppressWarnings("deprecation")
      protected void paintComponent(Graphics g) {
         super.paintComponent(g);
         AppIcon.smooth(g);
         boolean open = LauncherWindow.this.screen.calendar != null && LauncherWindow.this.screen.calendar.isVisible();
         if (open || this.hovered) {
            g.setColor(open ? ON : HOVER);
            g.fillRoundRect(2, 3, this.getWidth() - 4, this.getHeight() - 6, 8, 8);
         }
         // Date's local-time getters, not Calendar: in the browser (TeaVM) Calendar's default time zone is UTC.
         Date now = new Date();
         int hour = now.getHours() % 12 == 0 ? 12 : now.getHours() % 12;
         int minute = now.getMinutes();
         String time = hour + ":" + (minute < 10 ? "0" : "") + minute + (now.getHours() < 12 ? " AM" : " PM");
         String date = MONTHS[now.getMonth()] + " " + now.getDate() + ", " + (1900 + now.getYear());
         boolean twoLines = this.getHeight() >= 34;
         g.setColor(FlatButton.TEXT);
         g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
         FontMetrics metrics = g.getFontMetrics();
         int timeY = twoLines ? this.getHeight() / 2 - 2 : (this.getHeight() + metrics.getAscent() - metrics.getDescent()) / 2;
         g.drawString(time, (this.getWidth() - metrics.stringWidth(time)) / 2, timeY);
         if (twoLines) {
            g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 11));
            metrics = g.getFontMetrics();
            g.drawString(date, (this.getWidth() - metrics.stringWidth(date)) / 2, this.getHeight() / 2 + metrics.getAscent());
         }
      }
   }
}
