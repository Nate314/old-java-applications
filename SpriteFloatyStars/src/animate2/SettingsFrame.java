package animate2;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

public final class SettingsFrame extends JFrame implements ActionListener {
   /** Below this screen width (an upright phone, in the browser) the window takes the screen's width. */
   static final int NARROW = 580;
   private JPanel panel = new JPanel();
   private String[] modeNames = new String[]{"Mode 1", "Mode 2", "Mode 3", "Mode 4", "Mode 5", "Mode 6", "Mode 7"};
   private JComboBox<String> modeComboBox = new JComboBox<>(this.modeNames);
   private JLabel[] labels = new JLabel[]{new JLabel("Mode:"), new JLabel("X/Y:"), new JLabel("Number:"), new JLabel("Size:")};
   private JTextField[] textFields = new JTextField[]{new JTextField("0"), new JTextField("800"), new JTextField("800"), new JTextField("1000"), new JTextField("20")};
   private JButton okButton = new JButton("OK");
   private JButton catchButton = new JButton("Play Star Catcher");
   /** The last stars' window opened, if any. */
   private AnimationFrame stars;
   /** In the browser: the page's address, for Sky writing's Send; null on the desktop. */
   private final String page;

   public SettingsFrame(String page) {
      this.page = page;
      this.setTitle("Sprite Floaty Stars");
      this.setDefaultCloseOperation(3);
      Dimension screen = Toolkit.getDefaultToolkit().getScreenSize();
      boolean narrow = screen.width < NARROW;
      this.setSize(narrow ? new Dimension(screen.width, 640) : new Dimension(580, 350));
      // A sky opens the shape of the screen when the screen is smaller than the 800 x 800 window,
      // with the stars thinned to keep the same look.
      Dimension sky = skySize(screen);
      this.textFields[1].setText("" + sky.width);
      this.textFields[2].setText("" + sky.height);
      this.textFields[3].setText("" + starsFor(sky));
      this.okButton.addActionListener(this);
      this.catchButton.setFont(this.catchButton.getFont().deriveFont(Font.BOLD, 15f));
      this.catchButton.addActionListener(event -> {
         new CatchFrame(this).setVisible(true);
         this.setVisible(false);
      });
      this.add(this.catchButton, BorderLayout.NORTH);
      this.add(new SkyPicker(this.modeComboBox, this::open, narrow), BorderLayout.CENTER);
      this.add(this.panel, BorderLayout.SOUTH);
      // On a phone the fields take two rows, so none falls off the window's edge.
      JPanel first = this.panel;
      JPanel second = this.panel;
      if (narrow) {
         this.panel.setLayout(new GridLayout(2, 1));
         this.panel.add(first = new JPanel());
         this.panel.add(second = new JPanel());
      }
      first.add(this.labels[0]);
      first.add(this.modeComboBox);
      this.textFields[1].setColumns(4);
      this.textFields[2].setColumns(4);
      first.add(this.labels[1]);
      first.add(this.textFields[1]);
      first.add(this.textFields[2]);
      this.textFields[3].setColumns(5);
      second.add(this.labels[2]);
      second.add(this.textFields[3]);
      this.textFields[4].setColumns(3);
      second.add(this.labels[3]);
      second.add(this.textFields[4]);
      second.add(this.okButton);
   }

   /** The stars' window: 800 x 800 as it always was, or no bigger than the screen in either direction. */
   static Dimension skySize(Dimension screen) {
      return new Dimension(Math.min(800, screen.width), Math.min(800, screen.height));
   }

   /** 1000 stars for 800 x 800, fewer in a smaller sky so it is as full as ever (at least 100). */
   static int starsFor(Dimension sky) {
      return Math.max(100, (int)Math.round(1000.0 * sky.width * sky.height / (800 * 800)));
   }

   @Override
   public final void actionPerformed(ActionEvent e) {
      if (e.getSource() == this.okButton) {
         this.open();
      }
   }

   /**
    * Star Catcher has closed: the settings window comes back. If a stars' window is open, it comes to the front and
    * keeps the keyboard, so Space bursts the stars instead of pressing Play Star Catcher again.
    */
   void catcherClosed() {
      if (this.stars == null || !this.stars.isVisible()) {
         this.setVisible(true);
         return;
      }
      this.setFocusableWindowState(false);
      this.setVisible(true);
      this.stars.toFront();
      SwingUtilities.invokeLater(() -> this.setFocusableWindowState(true));
   }

   /** A friend's link opened the page: Sky writing opens at once on the sky it carries. */
   void openSky(SkyLink sky) {
      this.modeComboBox.setSelectedIndex(StarField.SKY_WRITING);
      this.open();
      if (this.stars != null) {
         this.stars.starField().receive(sky);
      }
   }

   /** Opens an animation window in the chosen mode, or says in the title why the fields will not do. */
   private void open() {
      this.textFields[0].setText("" + this.modeComboBox.getSelectedIndex());
      try {
         int mode = Integer.parseInt(this.textFields[0].getText());
         int width = Integer.parseInt(this.textFields[1].getText().trim());
         int height = Integer.parseInt(this.textFields[2].getText().trim());
         int starCount = Integer.parseInt(this.textFields[3].getText().trim());
         int starSize = Integer.parseInt(this.textFields[4].getText().trim());
         if (width <= 0 || height <= 0 || starCount < 0 || starSize <= 0) {
            throw new NumberFormatException();
         }
         this.setTitle("Sprite Floaty Stars");
         this.stars = new AnimationFrame(mode, new Dimension(width, height), starCount, starSize);
         this.stars.starField().linked(this.page);
         this.stars.setVisible(true);
      } catch (NumberFormatException exception) {
         this.setTitle("Use positive whole numbers");
      }
   }
}
