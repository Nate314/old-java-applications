package circlewindow;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Random;
import java.util.function.Consumer;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/**
 * The creator window, top center of the screen. It builds the chosen shape below itself out of borderless
 * windows, a few per frame so the shape grows in. Choosing another shape, size or colors morphs the windows
 * on screen into it, and drawing on the pad (the Draw shape) reshapes them as you draw. Clicking any window
 * of the shape scatters it; dragging one carries the whole shape like a jelly, and it can be thrown. A drawing
 * with several frames plays as a flipbook: the windows glide from one frame
 * to the next, those of the parts that did not change staying where they are.
 */
public final class CircleCreatorWindow extends JFrame {
   private static final String BLUE = "Blue";
   private static final String RAINBOW = "Rainbow";
   private static final String SUNSET = "Sunset";
   static final String[] COLOR_NAMES = {RAINBOW, BLUE, SUNSET};
   private static final int WIDTH = 380;
   private static final int HEIGHT = 203;
   /** The window with the drawing pad beside its controls, or (on a narrow screen) under them. */
   private static final int DRAW_WIDTH = 620;
   /** The room the row of inks over the pad takes. */
   private static final int INK_ROW = 34;
   private static final int DRAW_HEIGHT = 290 + INK_ROW;
   private static final int DRAW_BELOW_HEIGHT = 461 + INK_ROW;
   /** About how many frames building a shape takes, whatever its window count. */
   private static final int BUILD_FRAMES = 45;
   /** Frames for one shape to turn into another, and for the drawing to follow the pen. */
   private static final int MORPH_FRAMES = 40;
   private static final int DRAW_FRAMES = 10;
   /** Frames for the Clock to turn into the next second, so it settles well before the one after. */
   private static final int TICK_FRAMES = 24;
   /** Frames for a word on screen to follow a letter typed or deleted: quick, so it keeps up with typing. */
   private static final int TYPE_FRAMES = 16;
   private static final int FRAME_MILLIS = 16;
   /** How often the Clock looks at the time. */
   private static final int TICK_MILLIS = 100;
   /** A message on screen turns into its next word every WORD_MILLIS, and waits longer after a change or typing. */
   private static final int WORD_MILLIS = 1600;
   private static final int WORD_WAIT_MILLIS = 2600;
   /** A flipbook frame every PLAY_MILLIS, the windows gliding into it over PLAY_FRAMES frames and then holding. */
   private static final int PLAY_MILLIS = 300;
   private static final int PLAY_FRAMES = 9;

   /** The shape the shape buttons chose: one of Shapes.ALL. */
   private String chosenShape = Shapes.CIRCLE;
   private final JButton[] shapeButtons = new JButton[Shapes.ALL.length];
   /** The size of the picture on each shape button. */
   private static final int ICON_WIDTH = 30;
   private static final int ICON_HEIGHT = 24;
   private final JTextField sizeField = new JTextField("200", 4);
   /** The colors chosen (one of COLOR_NAMES), each a button showing a strip of its colors. */
   private String scheme = RAINBOW;
   private final JButton[] colorButtons = new JButton[COLOR_NAMES.length];
   private static final int SWATCH_WIDTH = 34;
   private static final int SWATCH_HEIGHT = 16;
   private final SizeSlider sizeSlider = new SizeSlider(this::shade, size -> {
      this.sizeField.setText(String.valueOf(size));
      this.show(DRAW_FRAMES);   // quick, like the pad, so the shape keeps up with the drag
   });
   private final JTextField wordField = new JTextField("HELLO/WORLD!", 8);
   private final JButton createButton = new JButton("Build it");
   private final JButton spinButton = new JButton("Spin");
   private final JButton sendButton = new JButton("Send");
   private final JButton puzzleButton = new JButton("Puzzle");
   private final JButton showButton = new JButton("Show");
   /** Keeps every window of the shape in front of all other windows. */
   private final JCheckBox onTopBox = new JCheckBox("On top");
   /** Puts a link (or, on the desktop, a code) on the clipboard; the address of this page in the browser, else null. */
   private final Consumer<String> copy;
   private final String page;
   /** True when the app opened on a shape from a friend's link: nothing is saved, so the visitor's own stays. */
   private final boolean fromFriend;
   /** True until the first shape is laid out: the size in the field is the saved one, perhaps from a roomier screen. */
   private boolean savedSize = true;
   /** True when this window stands at the top left and the shape is built in the room at its right (see atSide). */
   private boolean atSide;
   private final JLabel status = new JLabel(" ");
   private final DrawPad pad = new DrawPad(this::shade, () -> {
      this.stopPlaying();
      this.show(DRAW_FRAMES);
   });
   /** The inks to draw in, over the pad: the chosen colors first, then each paint (see DrawPad). */
   private final JButton[] inkButtons = new JButton[DrawPad.PAINTS.length - DrawPad.COLORS_INK];
   private static final int INK_SIZE = 16;
   private final JButton mirrorButton = new JButton();
   private final JButton playButton = new JButton("Play");
   private final JLabel frameLabel = new JLabel();
   private final JPanel padPanel = new JPanel(new BorderLayout());
   private final List<CircleSliceWindow> slices = new ArrayList<>();
   private final List<Rectangle> pending = new ArrayList<>();
   private final List<Color> pendingColors = new ArrayList<>();
   /** The box of the shape being built, which its light is stretched over. */
   private Rectangle pendingLight;
   private final Random random = new Random();
   private final Timer buildTimer = new Timer(FRAME_MILLIS, event -> this.buildStep());
   private final Timer scatterTimer = new Timer(FRAME_MILLIS, event -> this.scatterStep());
   private final Timer morphTimer = new Timer(FRAME_MILLIS, event -> this.morphStep());
   private final Timer clockTimer = new Timer(TICK_MILLIS, event -> this.tick());
   private final Timer playTimer = new Timer(PLAY_MILLIS, event -> this.playStep());
   private final Timer jellyTimer = new Timer(FRAME_MILLIS, event -> this.jellyStep());
   private final Timer spinTimer = new Timer(FRAME_MILLIS, event -> this.spinStep());
   private final Timer puzzleTimer = new Timer(FRAME_MILLIS, event -> this.puzzleStep());
   private final Timer showTimer = new Timer(TICK_MILLIS, event -> this.showStep());
   /** The Show's steps while it is on (else null), the next one, and when it may start (nanoTime ms). */
   private List<String> showSteps;
   private int showAt;
   private long showNext;
   /** True while the Show itself changes the shape, which must not stop it as a visitor's change does. */
   private boolean acting;
   private Spin spin;
   /** The puzzle being solved, the fall of its pieces (over puzzle.pieces(), in order) and the piece held, or -1. */
   private Puzzle puzzle;
   private Tumble puzzleFall;
   private int grabbed = -1;
   private int grabX;
   private int grabY;
   /** When the spin began, in nanoTime milliseconds (so the web page's Slow-mo slows it too). */
   private long spinStart;
   /** How far a press must move to pick the shape up rather than click it. */
   private static final int DRAG_START = 5;
   /** Presses and drags on the shape's windows: a click scatters it, a drag picks it up (see Jelly). */
   private final MouseAdapter hand = new MouseAdapter() {
      @Override
      public void mousePressed(MouseEvent e) {
         CircleCreatorWindow.this.pressX = e.getXOnScreen();
         CircleCreatorWindow.this.pressY = e.getYOnScreen();
         CircleCreatorWindow.this.dragged = false;
         CircleCreatorWindow.this.grab(e);
      }

      @Override
      public void mouseDragged(MouseEvent e) {
         if (CircleCreatorWindow.this.puzzle != null) {
            CircleCreatorWindow.this.movePiece(e.getXOnScreen(), e.getYOnScreen());
         } else {
            CircleCreatorWindow.this.drag(e.getXOnScreen(), e.getYOnScreen());
         }
      }

      @Override
      public void mouseReleased(MouseEvent e) {
         if (CircleCreatorWindow.this.puzzle != null) {
            CircleCreatorWindow.this.dropPiece();
         } else {
            CircleCreatorWindow.this.letGo();
         }
      }
   };
   private Jelly jelly;
   private int pressX;
   private int pressY;
   /** True once the press has moved past DRAG_START (so letting go is not a click), and while the shape is held. */
   private boolean dragged;
   private boolean holding;
   /** How far the shape has been carried from its place under this window; Build it and scattering bring it back. */
   private int movedX;
   private int movedY;
   private final Saved saved = Saved.load();
   private Morph morph;
   private String builtShape = "";
   /** The time the Clock on screen spells (or is turning into). */
   private String shownTime = "";
   /** Which word of a message is spelled (taken round its words), and when the next may come (nanoTime ms). */
   private int wordAt;
   private long wordNext;
   /** True while the Clock turns into the next second: no messages, nothing saved, windows stay in place. */
   private boolean ticking;
   private int built;
   private Tumble tumble;
   /** Tumble frames run so far, and when the tumble began (nanoTime ms, so Slow-mo slows it). */
   private int tumbleFrames;
   private long tumbleStart;
   private boolean settingUp = true;

   /** sent: the shape of a friend's link, shown instead of the saved one, or null. */
   public CircleCreatorWindow(Consumer<String> copy, String page, Link sent) {
      this.copy = copy;
      this.page = page;
      this.fromFriend = sent != null;
      this.setTitle("Circle Creator");
      this.setDefaultCloseOperation(3);
      String opening = sent != null ? sent.shape : this.saved.get("shape", Shapes.CIRCLE);
      if (Arrays.asList(Shapes.ALL).contains(opening)) {
         this.chosenShape = opening;
      }
      String colors = sent != null ? sent.colors : this.saved.get("colors", RAINBOW);
      if (Arrays.asList(COLOR_NAMES).contains(colors)) {
         this.scheme = colors;
      }
      this.sizeField.setText(this.saved.get("size", "200"));
      this.wordField.setText(sent != null && sent.word != null ? sent.word : this.saved.get("word", "HELLO/WORLD!"));
      String drawing = sent != null && sent.drawing != null ? sent.drawing : this.saved.get("drawing", "");
      if (drawing.isEmpty()) {
         this.pad.smile();
      } else {
         this.pad.setText(drawing);
      }
      this.pad.setMirror(!"0".equals(this.saved.get("mirror", "1")));
      this.onTopBox.setSelected("1".equals(this.saved.get("ontop", "0")));

      // Every shape is a button showing a little picture of itself, so a first look shows all seven.
      JPanel shapeRow = new JPanel();
      for (int i = 0; i < Shapes.ALL.length; i++) {
         String shape = Shapes.ALL[i];
         JButton button = new JButton();
         button.setPreferredSize(new Dimension(ICON_WIDTH + 10, ICON_HEIGHT + 8));
         button.addActionListener(event -> this.pick(shape));
         this.shapeButtons[i] = button;
         shapeRow.add(button);
      }
      // The colors are buttons too, each a strip of its colors, so all three show at a glance.
      JPanel optionRow = new JPanel();
      for (int i = 0; i < COLOR_NAMES.length; i++) {
         String name = COLOR_NAMES[i];
         JButton button = new JButton();
         button.setPreferredSize(new Dimension(SWATCH_WIDTH + 10, SWATCH_HEIGHT + 8));
         button.addActionListener(event -> {
            this.scheme = name;
            this.show(MORPH_FRAMES);
         });
         this.colorButtons[i] = button;
         optionRow.add(button);
      }
      optionRow.add(new JLabel("Word"));
      optionRow.add(this.wordField);
      JPanel sizeRow = new JPanel();
      JLabel sizeLabel = new JLabel("Size");
      sizeLabel.setLabelFor(this.sizeField);
      sizeRow.add(sizeLabel);
      sizeRow.add(this.sizeSlider);
      sizeRow.add(this.sizeField);
      sizeRow.add(this.onTopBox);   // beside Size, leaving the row of buttons room for Puzzle
      JPanel options = new JPanel(new BorderLayout());
      options.add(optionRow, BorderLayout.NORTH);
      options.add(sizeRow, BorderLayout.SOUTH);
      JPanel actionRow = new JPanel();
      actionRow.add(this.createButton);
      actionRow.add(this.spinButton);
      actionRow.add(this.puzzleButton);
      actionRow.add(this.showButton);
      actionRow.add(this.sendButton);
      JPanel statusRow = new JPanel();
      statusRow.add(this.status);
      JPanel lower = new JPanel(new BorderLayout());
      lower.add(options, BorderLayout.NORTH);
      lower.add(actionRow, BorderLayout.CENTER);
      lower.add(statusRow, BorderLayout.SOUTH);
      JPanel panel = new JPanel(new BorderLayout());
      panel.add(shapeRow, BorderLayout.NORTH);
      panel.add(lower, BorderLayout.CENTER);
      JPanel inkRow = new JPanel();
      for (int i = 0; i < this.inkButtons.length; i++) {
         int ink = DrawPad.COLORS_INK + i;
         JButton button = new JButton();
         button.setPreferredSize(new Dimension(INK_SIZE + 10, INK_SIZE + 8));
         button.addActionListener(event -> {
            this.pad.setInk(ink);
            this.showInks();
            this.status.setText(ink == DrawPad.COLORS_INK ? this.scheme + " colors: they change along the shape."
               : DrawPad.INK_NAMES[ink] + " paint: draw on the pad. Press a " + DrawPad.INK_NAMES[ink].toLowerCase()
                  + " square to rub it out.");
         });
         this.inkButtons[i] = button;
         inkRow.add(button);
      }
      this.showShapes();

      JButton clearButton = new JButton("Clear");
      JButton deleteButton = new JButton("Delete");
      JButton previousButton = new JButton("<");
      JButton nextButton = new JButton(">");
      JButton addButton = new JButton("+");
      previousButton.setToolTipText("Previous frame");
      nextButton.setToolTipText("Next frame");
      addButton.setToolTipText("Add a frame: a copy of this one, to change");
      deleteButton.setToolTipText("Delete this frame");
      JPanel frameRow = new JPanel();
      frameRow.add(previousButton);
      frameRow.add(this.frameLabel);
      frameRow.add(nextButton);
      frameRow.add(addButton);
      frameRow.add(this.playButton);
      JPanel editRow = new JPanel();
      editRow.add(clearButton);
      editRow.add(deleteButton);
      editRow.add(this.mirrorButton);
      JPanel padButtons = new JPanel(new BorderLayout());
      padButtons.add(frameRow, BorderLayout.NORTH);
      padButtons.add(editRow, BorderLayout.SOUTH);
      JPanel padHolder = new JPanel();
      padHolder.add(this.pad);
      this.padPanel.add(inkRow, BorderLayout.NORTH);
      this.padPanel.add(padHolder, BorderLayout.CENTER);
      this.padPanel.add(padButtons, BorderLayout.SOUTH);
      JPanel controls = new JPanel(new BorderLayout());
      controls.add(panel, BorderLayout.NORTH);   // a taller window (beside the pad) leaves its room below the status line
      this.add(controls, BorderLayout.CENTER);
      this.showMirror();
      this.showFrame();

      this.sizeField.addActionListener(event -> this.show(MORPH_FRAMES));
      // Enter in the word field builds the word, whatever shape was showing, and the word follows every edit.
      this.wordField.addActionListener(event -> this.pick(Shapes.WORD));
      this.wordField.setToolTipText("Type, and the windows spell it as you go. Put / between words for a message.");
      this.wordField.getDocument().addDocumentListener(new DocumentListener() {
         @Override
         public void insertUpdate(DocumentEvent event) {
            CircleCreatorWindow.this.typed(event.getOffset() + event.getLength());
         }

         @Override
         public void removeUpdate(DocumentEvent event) {
            CircleCreatorWindow.this.typed(event.getOffset());
         }

         @Override
         public void changedUpdate(DocumentEvent event) {
         }
      });
      this.createButton.addActionListener(event -> {
         this.movedX = 0;
         this.movedY = 0;
         this.build();
      });
      this.spinButton.setToolTipText("Turn the shape round like a coin");
      this.spinButton.addActionListener(event -> {
         boolean showing = this.showSteps != null;
         this.endShow();
         if (this.spin != null && !showing) {
            this.endSpin();
            this.showBuilt();
         } else {
            this.startSpin();
         }
      });
      this.puzzleButton.setToolTipText("Knock pieces out of the shape and put them back");
      this.puzzleButton.addActionListener(event -> {
         if (this.puzzle != null) {
            this.show(MORPH_FRAMES);   // give up: the shape is made again from its windows where they lie
         } else {
            this.startPuzzle();
         }
      });
      this.showButton.setToolTipText("Watch the windows play through every shape and trick");
      this.showButton.addActionListener(event -> {
         if (this.showSteps != null) {
            this.endShow();
            this.showBuilt();
         } else {
            this.startShow();
         }
      });
      this.sendButton.setToolTipText("Copy a link that builds this shape on a friend's screen");
      this.sendButton.addActionListener(event -> this.send());
      this.onTopBox.setToolTipText("Keep the shape in front of every other window");
      this.onTopBox.addActionListener(event -> {
         for (int i = 0; i < this.slices.size(); i++) {
            this.slices.get(i).setAlwaysOnTop(this.onTop(i));
         }
         this.remember();
      });
      clearButton.addActionListener(event -> this.pad.clear());
      previousButton.addActionListener(event -> this.turnTo(this.pad.frame() - 1));
      nextButton.addActionListener(event -> this.turnTo(this.pad.frame() + 1));
      addButton.addActionListener(event -> {
         this.stopPlaying();
         if (this.pad.addFrame()) {
            this.showFrame();
            this.remember();
            this.status.setText("Frame " + (this.pad.frame() + 1) + ": a copy to change.");
         } else {
            this.status.setText("A flipbook holds " + DrawPad.MAX_FRAMES + " frames.");
         }
      });
      deleteButton.addActionListener(event -> {
         this.stopPlaying();
         if (this.pad.deleteFrame()) {
            this.showFrame();
            this.show(DRAW_FRAMES);
         }
      });
      this.playButton.addActionListener(event -> {
         if (this.playTimer.isRunning()) {
            this.stopPlaying();
         } else if (this.pad.frameCount() < 2) {
            this.status.setText("Press + to add a frame, then Play.");
         } else {
            this.playTimer.start();
            this.playButton.setText("Stop");
            this.showBuilt();
         }
      });
      this.mirrorButton.addActionListener(event -> {
         this.pad.setMirror(!this.pad.mirror());
         this.showMirror();
         this.remember();
      });
      this.fitWindow();
      this.setVisible(true);
      this.settingUp = false;
      this.build();
      this.clockTimer.start();
      if (this.fromFriend && this.drawing() && this.pad.frameCount() > 1) {
         this.playButton.doClick();   // a friend's flipbook plays as it opens
      }
   }

   /** The shape chosen, as a link to this page (or a code on the desktop) on the clipboard. */
   private void send() {
      String shape = this.chosenShape;
      if (Shapes.WORD.equals(shape) && Shapes.cleanWord(this.wordField.getText()).isEmpty()) {
         this.status.setText("Type a word to send");
         return;
      }
      String code = Link.code(shape, this.scheme, this.wordField.getText(),
         this.pad.text());
      String text = this.page == null ? code : this.page + "?shape=" + code;
      try {
         this.copy.accept(text);
         this.status.setText(this.page == null ? "Code " + code + " copied." : "Link copied: send it to a friend.");
      } catch (RuntimeException e) {
         this.status.setText("Send this: " + text);   // headless, or the clipboard is busy
      }
   }

   /**
    * Turns the Clock on screen into the time now when the second has changed, and a message into its next word
    * when its word has been held long enough, once whatever it is doing is done (so a slow screen skips a second
    * rather than never settling).
    */
   private void tick() {
      if (!this.chosenShape.equals(this.builtShape)
            || this.slices.isEmpty() || this.buildTimer.isRunning() || this.scatterTimer.isRunning()
            || this.morphTimer.isRunning() || this.jellyTimer.isRunning() || this.spin != null || this.puzzle != null) {
         return;
      }
      long now = System.nanoTime() / 1_000_000;
      if (Shapes.WORD.equals(this.chosenShape)) {
         if (Shapes.words(this.wordField.getText()).size() < 2 || now < this.wordNext) {
            return;
         }
         this.wordAt++;
         this.wordNext = now + WORD_MILLIS;
      } else if (!Shapes.CLOCK.equals(this.chosenShape) || Shapes.clockText(new Date()).equals(this.shownTime)) {
         return;
      }
      this.ticking = true;
      try {
         this.show(TICK_FRAMES);
      } finally {
         this.ticking = false;
      }
   }

   /**
    * The word was edited: a word on screen glides into the new one, its windows pairing by where they are on
    * screen (as in a Clock tick) so the letters that stay only slide over; any other shape turns into the word.
    */
   private void typed(int caret) {
      String text = this.wordField.getText();
      // The word being typed (the one the caret is in) is spelled, and held a while before the message goes on.
      this.wordAt = Math.max(0, Shapes.words(text.substring(0, Math.min(caret, text.length()))).size() - 1);
      this.wordNext = System.nanoTime() / 1_000_000 + WORD_WAIT_MILLIS;
      this.endShow();
      if (!Shapes.WORD.equals(this.chosenShape) || !Shapes.WORD.equals(this.builtShape) || this.slices.isEmpty()
            || this.scatterTimer.isRunning()) {
         this.pick(Shapes.WORD);
         return;
      }
      this.ticking = true;
      try {
         this.show(TYPE_FRAMES);
      } finally {
         this.ticking = false;
      }
      this.remember();
   }

   /** Shows another frame of the drawing on the pad and on screen. */
   private void turnTo(int index) {
      this.stopPlaying();
      this.pad.goTo(index);
      this.showFrame();
      this.show(DRAW_FRAMES);
   }

   private void showFrame() {
      this.frameLabel.setText((this.pad.frame() + 1) + " / " + this.pad.frameCount());
   }

   private void stopPlaying() {
      if (this.playTimer.isRunning()) {
         this.playTimer.stop();
         this.playButton.setText("Play");
         this.showBuilt();
      }
   }

   /**
    * Turns the windows into the next frame of the flipbook, pairing them by where they are on screen as a Clock
    * tick does, so the parts the frames share stay still. A frame still gliding (or a shape growing in) waits.
    */
   private void playStep() {
      if (!this.drawing()) {
         this.stopPlaying();
         return;
      }
      if (this.buildTimer.isRunning() || this.scatterTimer.isRunning() || this.morphTimer.isRunning()
            || this.jellyTimer.isRunning()) {
         return;
      }
      this.pad.goTo(this.pad.frame() + 1);
      this.showFrame();
      this.ticking = true;
      try {
         this.show(PLAY_FRAMES);
      } finally {
         this.ticking = false;
      }
   }

   private boolean drawing() {
      return Shapes.DRAW.equals(this.chosenShape);
   }

   /** Chooses a shape: the window fits it (with the pad for Draw) and the shape on screen turns into it. */
   private void pick(String shape) {
      this.chosenShape = shape;
      this.fitWindow();
      this.show(MORPH_FRAMES);
   }

   /**
    * Draws each shape button's picture in the chosen colors: the chosen shape bright with a bar under it, the
    * others greyed. The Draw button shows the frame on the pad.
    */
   private void showShapes() {
      for (int i = 0; i < Shapes.ALL.length; i++) {
         String shape = Shapes.ALL[i];
         boolean on = shape.equals(this.chosenShape);
         List<Rectangle> pieces = Shapes.build(shape, 120, Shapes.CLOCK.equals(shape) ? "9:30" : "AB",
            this.pad.cells(), 0, 0, Integer.MAX_VALUE);
         List<Color> colors = this.colors(pieces, shape);
         List<Rectangle> fitted = Shapes.fit(pieces, ICON_WIDTH, ICON_HEIGHT - 4);
         BufferedImage image = new BufferedImage(ICON_WIDTH, ICON_HEIGHT, BufferedImage.TYPE_INT_ARGB);
         Graphics g = image.getGraphics();
         for (int j = 0; j < fitted.size(); j++) {
            Color c = colors.get(j);
            g.setColor(on ? c : faint(c));
            Rectangle r = fitted.get(j);
            g.fillRect(r.x, r.y, r.width, r.height);
         }
         if (on) {
            g.setColor(colors.isEmpty() ? Color.GRAY : colors.get(colors.size() / 2));
            g.fillRect(ICON_WIDTH / 4, ICON_HEIGHT - 2, ICON_WIDTH / 2, 2);
         }
         g.dispose();
         this.shapeButtons[i].setIcon(new ImageIcon(image));
         this.shapeButtons[i].setToolTipText(on ? shape + " (showing)" : shape);
      }
      for (int i = 0; i < COLOR_NAMES.length; i++) {
         String name = COLOR_NAMES[i];
         boolean on = name.equals(this.scheme);
         BufferedImage image = new BufferedImage(SWATCH_WIDTH, SWATCH_HEIGHT, BufferedImage.TYPE_INT_ARGB);
         Graphics g = image.getGraphics();
         for (int x = 0; x < SWATCH_WIDTH; x++) {
            Color c = shade(name, x / (double)(SWATCH_WIDTH - 1));
            g.setColor(on ? c : faint(c));
            g.fillRect(x, 0, 1, SWATCH_HEIGHT - 4);
         }
         if (on) {
            g.setColor(shade(name, 0.5));
            g.fillRect(SWATCH_WIDTH / 4, SWATCH_HEIGHT - 2, SWATCH_WIDTH / 2, 2);
         }
         g.dispose();
         this.colorButtons[i].setIcon(new ImageIcon(image));
         this.colorButtons[i].setToolTipText(name + " colors" + (on ? " (showing)" : ""));
      }
      this.sizeSlider.repaint();   // its track is in the chosen colors
      this.pad.repaint();          // and so are its cells drawn in them
      this.showInks();
   }

   /**
    * Draws each ink button's swatch: the chosen colors, then each paint. The ink being drawn with fills its
    * button; the others are smaller.
    */
   private void showInks() {
      for (int i = 0; i < this.inkButtons.length; i++) {
         int ink = DrawPad.COLORS_INK + i;
         boolean on = ink == this.pad.ink();
         int inset = on ? 0 : 4;
         BufferedImage image = new BufferedImage(INK_SIZE, INK_SIZE, BufferedImage.TYPE_INT_ARGB);
         Graphics g = image.getGraphics();
         for (int x = inset; x < INK_SIZE - inset; x++) {
            g.setColor(ink == DrawPad.COLORS_INK ? this.shade(x / (INK_SIZE - 1.0)) : DrawPad.PAINTS[ink]);
            g.fillRect(x, inset, 1, INK_SIZE - 2 * inset);
         }
         g.setColor(Color.GRAY);   // an edge, so black and white paint show on any skin's button
         g.drawRect(inset, inset, INK_SIZE - 2 * inset - 1, INK_SIZE - 2 * inset - 1);
         g.dispose();
         this.inkButtons[i].setIcon(new ImageIcon(image));
         String name = ink == DrawPad.COLORS_INK ? this.scheme + " colors ink" : DrawPad.INK_NAMES[ink] + " paint";
         this.inkButtons[i].setToolTipText(on ? name + " (drawing with it)" : name);
      }
   }

   /** Greyed, not see-through: the circle's slices overlap and would add up to full color. */
   private static Color faint(Color c) {
      return new Color((2 * c.getRed() + 3 * 128) / 5, (2 * c.getGreen() + 3 * 128) / 5, (2 * c.getBlue() + 3 * 128) / 5);
   }

   private void showMirror() {
      this.mirrorButton.setText(this.pad.mirror() ? "Mirror: on" : "Mirror: off");
   }

   /**
    * Sizes the window for the chosen shape (wider and taller with the drawing pad) and keeps it top center, or at
    * the top left when that leaves the shape a much bigger square beside it (a phone on its side, a short screen).
    */
   private void fitWindow() {
      boolean draw = this.drawing();
      Dimension screen = Toolkit.getDefaultToolkit().getScreenSize();
      boolean beside = screen.width >= DRAW_WIDTH;
      int width = draw && beside ? DRAW_WIDTH : WIDTH;
      int height = !draw ? HEIGHT : beside ? DRAW_HEIGHT : DRAW_BELOW_HEIGHT;
      this.remove(this.padPanel);
      if (draw) {
         this.add(this.padPanel, beside ? BorderLayout.EAST : BorderLayout.SOUTH);
      }
      this.atSide = atSide(screen.width, screen.height, width, height);
      this.setBounds(this.atSide ? 0 : Math.max(0, (screen.width - width) / 2), 0, width, height);
      this.validate();
      this.repaint();
   }

   /**
    * True when a window of this size leaves the shape a square at least half as big again at its right (the
    * window at the left edge) as under it: on a phone on its side the shape gets the whole height.
    */
   static boolean atSide(int screenWidth, int screenHeight, int width, int height) {
      int under = Math.min(screenWidth, screenHeight - height);
      int right = Math.min(screenWidth - width, screenHeight);
      return 2 * right > 3 * under;
   }

   /** The shape's room: the screen under this window, or right of it when it stands at the side. */
   private Rectangle room() {
      Dimension screen = Toolkit.getDefaultToolkit().getScreenSize();
      if (this.atSide) {
         int left = this.getX() + this.getWidth();
         return new Rectangle(left, 0, screen.width - left, screen.height);
      }
      int top = this.getY() + this.getHeight();
      return new Rectangle(0, top, screen.width, screen.height - top);
   }

   /**
    * The windows of the chosen shape, centered in the room under this window, with the status line set; null
    * (and a message) when the size or word will not do. An empty drawing gives no windows.
    */
   private List<Rectangle> target() {
      this.showShapes();   // the pictures follow the colors and the drawing
      Dimension screen = Toolkit.getDefaultToolkit().getScreenSize();
      Rectangle room = this.room();
      int maxSize = Math.max(2, Math.min(room.width, room.height));
      int size;
      try {
         size = Integer.parseInt(this.sizeField.getText().trim());
      } catch (NumberFormatException e) {
         size = -1;
      }
      if (this.savedSize && size > maxSize) {
         // A size saved on a roomier screen shrinks to this one's room rather than leaving no shape.
         size = maxSize;
         this.sizeField.setText(String.valueOf(size));
      }
      this.savedSize = false;
      this.sizeSlider.show(size, maxSize);
      boolean draw = this.drawing();
      if (draw && size > maxSize) {
         // The pad makes this window taller: a drawing shrinks to the room left rather than refusing.
         size = maxSize;
      }
      if (size < 2 || size > maxSize) {
         this.status.setText("Size: use 2 to " + maxSize);
         return null;
      }
      String shape = this.chosenShape;
      if (Shapes.WORD.equals(shape) && Shapes.cleanWord(this.wordField.getText()).isEmpty()) {
         this.status.setText("Type a word to build");
         return null;
      }
      this.builtShape = shape;
      List<String> words = Shapes.words(this.wordField.getText());
      String word = words.isEmpty() ? "" : words.get(this.wordAt % words.size());
      if (!this.ticking) {
         this.wordNext = System.nanoTime() / 1_000_000 + WORD_WAIT_MILLIS;
      }
      if (Shapes.CLOCK.equals(shape)) {
         word = Shapes.clockText(new Date());
         this.shownTime = word;
      }
      if (!this.ticking) {
         this.remember();
      }
      List<Rectangle> pieces = Shapes.build(shape, size, word, this.pad.cells(),
         (int)room.getCenterX(), (int)room.getCenterY(), room.width * 9 / 10);
      this.carry(pieces, screen);
      if (pieces.isEmpty()) {
         this.status.setText("Draw on the pad and the windows follow.");
      }
      return pieces;
   }

   /** Saves the current choices and drawing for next time. */
   private void remember() {
      if (this.fromFriend || this.showSteps != null) {   // the Show's shapes are not the visitor's choices
         return;
      }
      this.saved.put("shape", this.chosenShape);
      this.saved.put("colors", this.scheme);
      this.saved.put("size", this.sizeField.getText().trim());
      this.saved.put("word", this.wordField.getText());
      this.saved.put("drawing", this.pad.text());
      this.saved.put("mirror", this.pad.mirror() ? "1" : "0");
      this.saved.put("ontop", this.onTopBox.isSelected() ? "1" : "0");
      this.saved.store();
   }

   /** Replaces the shape on screen with the chosen one, which then appears a few windows per frame. */
   private void build() {
      this.stopAll();
      this.clear();
      List<Rectangle> pieces = this.target();
      if (pieces == null || pieces.isEmpty()) {
         return;
      }
      this.pending.addAll(pieces);
      this.pendingColors.addAll(this.colors(pieces, this.builtShape));
      this.pendingLight = new Rectangle(pieces.get(0));
      for (Rectangle r : pieces) {
         this.pendingLight.add(r);
      }
      this.built = 0;
      this.status.setText("Building...");
      this.buildTimer.start();
   }

   /**
    * Turns the shape on screen into the chosen one over the given number of frames. With nothing on screen
    * (or while it is flying apart) the new shape is built from scratch instead.
    */
   private void show(int frames) {
      if (this.settingUp) {
         return;
      }
      if (this.slices.isEmpty()) {
         this.build();
         return;
      }
      List<Rectangle> pieces = this.target();
      if (pieces == null) {
         return;
      }
      this.stopAll();
      this.pending.clear();
      this.pendingColors.clear();
      this.morph = new Morph(this.slices, pieces, this.colors(pieces, this.builtShape), frames, this.ticking,
         (bounds, color) -> new CircleSliceWindow(bounds, color, null, "", this.onTopBox.isSelected(), this.hand));
      if (frames > DRAW_FRAMES && !this.ticking) {
         this.status.setText("Changing into " + this.shapeName() + "...");
      }
      this.morphTimer.start();
   }

   private String shapeName() {
      int count = Shapes.words(this.wordField.getText()).size();
      if (Shapes.WORD.equals(this.builtShape) && count > 1) {
         return "word " + (this.wordAt % count + 1) + " of " + count;   // short: the status line has room for one line
      }
      return Shapes.DRAW.equals(this.builtShape) ? "your drawing" : "a " + this.builtShape.toLowerCase();
   }

   /** One frame of a morph; at the end the windows are numbered and layered as a freshly built shape. */
   private void morphStep() {
      // The web page's timers can run once more after stop(): each step below shrugs off a late frame.
      if (this.morph == null || !this.morph.step()) {
         return;
      }
      this.morphTimer.stop();
      this.morph = null;
      for (int i = 0; i < this.slices.size(); i++) {
         CircleSliceWindow slice = this.slices.get(i);
         slice.setTitle(String.valueOf(i + 1));
         slice.setAlwaysOnTop(this.onTop(i));
      }
      this.showBuilt();
   }

   /**
    * With On top checked, every window of the shape stays in front of all others. Otherwise, as in the original,
    * only every 10th slice of the circle does; the other shapes do not overlap.
    */
   private boolean onTop(int index) {
      return this.onTopBox.isSelected() || Shapes.CIRCLE.equals(this.builtShape) && (index + 1) % 10 == 0;
   }

   private void showBuilt() {
      if (this.slices.isEmpty()) {
         this.status.setText("Draw on the pad and the windows follow.");
         return;
      }
      if (this.showSteps != null) {
         this.status.setText("The show, " + this.showAt + " of " + this.showSteps.size() + ": " + this.shapeName()
            + ". Stop ends it.");
         return;
      }
      if (this.playTimer.isRunning()) {
         this.status.setText(this.fromFriend ? "Playing a friend's flipbook. Send one back!"
            : "Playing your flipbook, " + this.slices.size() + " windows. Draw to stop.");
         return;
      }
      if (this.spin != null) {
         this.status.setText("Spinning " + this.slices.size() + " windows. Click it to scatter.");
         return;
      }
      String name = this.shapeName();
      if (this.fromFriend) {
         this.status.setText("From a friend: " + (Shapes.DRAW.equals(this.builtShape) ? "a drawing" : name)
            + ". Send one back!");
         return;
      }
      this.status.setText(Character.toUpperCase(name.charAt(0)) + name.substring(1) + ", " + this.slices.size()
         + " windows. Drag it, or click to scatter.");
   }

   /** One frame of building: shows the next few windows. */
   private void buildStep() {
      int perFrame = Math.max(1, (this.pending.size() + BUILD_FRAMES - 1) / BUILD_FRAMES);
      for (int i = 0; i < perFrame && this.built < this.pending.size(); i++, this.built++) {
         this.slices.add(new CircleSliceWindow(this.pending.get(this.built), this.pendingColors.get(this.built),
            this.pendingLight, String.valueOf(this.built + 1), this.onTop(this.built), this.hand));
      }
      if (this.built >= this.pending.size()) {
         this.buildTimer.stop();
         this.showBuilt();
      }
   }

   /**
    * Colors along the shape: the circle's slices by order (they share one center), the others from left to right.
    * A piece of a drawing in a paint is that paint.
    */
   private List<Color> colors(List<Rectangle> pieces, String shape) {
      if (pieces.isEmpty()) {
         return Arrays.asList();
      }
      String scheme = this.scheme;
      Rectangle area = new Rectangle(pieces.get(0));
      for (Rectangle r : pieces) {
         area.add(r);
      }
      boolean byOrder = Shapes.CIRCLE.equals(shape);
      List<Color> colors = new ArrayList<>();
      for (int i = 0; i < pieces.size(); i++) {
         Rectangle r = pieces.get(i);
         float t = byOrder ? i / (float)pieces.size() : (r.x + r.width / 2f - area.x) / Math.max(1, area.width);
         colors.add(r instanceof Shapes.Piece piece && piece.ink > DrawPad.COLORS_INK ? DrawPad.PAINTS[piece.ink]
            : shade(scheme, t));
      }
      return colors;
   }

   /** The chosen colors at t, from 0 (the left, or the circle's first slice) to 1. */
   private Color shade(double t) {
      return shade(this.scheme, t);
   }

   static Color shade(String scheme, double t) {
      if (RAINBOW.equals(scheme)) {
         return Color.getHSBColor(0.85f * (float)t, 0.75f, 1.0f);
      }
      if (SUNSET.equals(scheme)) {
         return new Color(255, (int)(210 - 170 * t), (int)(60 + 90 * t));
      }
      return new Color(0, 0, 255);
   }

   /**
    * Knocks the shape apart: every window flies out from the middle, tumbles to the floor of the screen and,
    * after a moment in a heap, jumps back to its place (see Tumble). Picking a shape meanwhile builds it from the heap.
    */
   private void scatter() {
      if (this.scatterTimer.isRunning() || this.slices.isEmpty()) {
         return;
      }
      if (Boolean.TRUE.equals(Toolkit.getDefaultToolkit().getDesktopProperty("oldjava.reducedMotion"))) {
         this.status.setText("Scatter is off while reduced motion is on.");
         return;
      }
      this.stopPlaying();
      this.stopAll();
      this.pending.clear();
      this.pendingColors.clear();
      List<Rectangle> home = new ArrayList<>();
      for (CircleSliceWindow slice : this.slices) {
         home.add(slice.getBounds());
      }
      Dimension screen = Toolkit.getDefaultToolkit().getScreenSize();
      this.tumble = new Tumble(home, screen.width, screen.height, this.random);
      this.tumbleFrames = 0;
      this.tumbleStart = System.nanoTime() / 1_000_000;
      this.status.setText("Scattered! Watch it pull itself back together.");
      this.scatterTimer.start();
   }

   /**
    * The shape tumbling apart or gathering back into place, timed by the clock: a slow screen (many real windows
    * on the desktop) runs several of the tumble's frames per redraw rather than tumbling in slow motion.
    */
   private void scatterStep() {
      if (this.tumble == null) {
         return;
      }
      long due = (System.nanoTime() / 1_000_000 - this.tumbleStart) / FRAME_MILLIS;
      boolean home = false;
      for (int i = 0; i < 8 && this.tumbleFrames < due && !home; i++, this.tumbleFrames++) {
         home = this.tumble.step();
      }
      for (int i = 0; i < this.slices.size(); i++) {
         CircleSliceWindow slice = this.slices.get(i);
         slice.x = this.tumble.x[i];
         slice.y = this.tumble.y[i];
         slice.setLocation((int)Math.round(slice.x), (int)Math.round(slice.y));
      }
      if (home) {
         this.scatterTimer.stop();
         this.tumble = null;
         this.showBuilt();
      }
   }

   /**
    * Moves the pieces of a new shape to where the shape on screen was carried, kept on the screen if they fit,
    * so morphs, Clock ticks and the flipbook stay where the shape was dropped.
    */
   private void carry(List<Rectangle> pieces, Dimension screen) {
      if (pieces.isEmpty() || this.movedX == 0 && this.movedY == 0) {
         return;
      }
      Rectangle area = new Rectangle(pieces.get(0));
      for (Rectangle r : pieces) {
         area.add(r);
      }
      int dx = clamp(this.movedX, -area.x, screen.width - area.x - area.width);
      int dy = clamp(this.movedY, -area.y, screen.height - area.y - area.height);
      for (Rectangle r : pieces) {
         r.x += dx;
         r.y += dy;
      }
   }

   /** value kept between low and high, or left alone when there is no room between them. */
   private static int clamp(int value, int low, int high) {
      return low > high ? value : Math.max(low, Math.min(high, value));
   }

   /** The pointer pressed on the shape has moved: past DRAG_START it picks the whole shape up. */
   private void drag(int screenX, int screenY) {
      if (!this.dragged) {
         if (Math.hypot(screenX - this.pressX, screenY - this.pressY) < DRAG_START) {
            return;
         }
         this.dragged = true;
         if (this.slices.isEmpty() || this.buildTimer.isRunning() || this.scatterTimer.isRunning()) {
            return;
         }
         // Also catches a shape still gliding from a throw: it is put down where it is, then picked up again.
         this.stopPlaying();
         this.stopAll();
         List<Rectangle> bounds = new ArrayList<>();
         for (CircleSliceWindow slice : this.slices) {
            bounds.add(slice.getBounds());
         }
         Dimension screen = Toolkit.getDefaultToolkit().getScreenSize();
         this.jelly = new Jelly(bounds, this.pressX, this.pressY, screen.width, screen.height,
            Boolean.TRUE.equals(Toolkit.getDefaultToolkit().getDesktopProperty("oldjava.reducedMotion")));
         this.holding = true;
         this.status.setText("Drop it anywhere, or throw it.");
         this.jellyTimer.start();
      }
      if (this.holding) {
         this.jelly.hold(screenX - this.pressX, screenY - this.pressY);
      }
   }

   /** The pointer let go of the shape: a click scatters it, a drag drops (or throws) it. */
   private void letGo() {
      if (this.holding) {
         this.holding = false;
         this.jelly.letGo();
      } else if (!this.dragged) {
         this.scatter();
      }
   }

   /** One frame of the shape being carried or thrown; once it is at rest it stays where it landed. */
   private void jellyStep() {
      if (this.jelly == null) {
         return;
      }
      boolean resting = this.jelly.step();
      this.placeCarried();
      if (resting) {
         this.endJelly();
         this.showBuilt();
      }
   }

   private void placeCarried() {
      for (int i = 0; i < this.slices.size(); i++) {
         CircleSliceWindow slice = this.slices.get(i);
         slice.x = this.jelly.x[i];
         slice.y = this.jelly.y[i];
         slice.setLocation((int)Math.round(slice.x), (int)Math.round(slice.y));
      }
   }

   /** Puts the carried shape down where it has got to, every window in its place in the shape. */
   private void endJelly() {
      if (this.jelly == null) {
         return;
      }
      this.jellyTimer.stop();
      this.holding = false;
      this.jelly.settle();
      this.placeCarried();
      this.movedX += this.jelly.movedX();
      this.movedY += this.jelly.movedY();
      this.jelly = null;
   }

   /** Turns the shape round like a coin until Spin is pressed again or anything else changes it. */
   private void startSpin() {
      if (this.slices.isEmpty() || this.buildTimer.isRunning() || this.scatterTimer.isRunning()) {
         return;
      }
      if (Boolean.TRUE.equals(Toolkit.getDefaultToolkit().getDesktopProperty("oldjava.reducedMotion"))) {
         this.status.setText("Spin is off while reduced motion is on.");
         return;
      }
      this.stopPlaying();
      this.stopAll();
      List<Rectangle> home = new ArrayList<>();
      List<Color> colors = new ArrayList<>();
      for (CircleSliceWindow slice : this.slices) {
         home.add(slice.getBounds());
         colors.add(slice.color());
      }
      this.spin = new Spin(home, colors);
      this.spinStart = System.nanoTime() / 1_000_000;
      if (!this.acting) {
         this.spinButton.setText("Stop");   // the Show's own spin is stopped by the Show's Stop
      }
      this.showBuilt();
      this.spinTimer.start();
   }

   private void spinStep() {
      if (this.spin == null) {
         return;
      }
      double angle = Spin.angle(System.nanoTime() / 1_000_000 - this.spinStart);
      for (int i = 0; i < this.slices.size(); i++) {
         this.slices.get(i).place(this.spin.at(i, angle), this.spin.colorAt(i, angle));
      }
   }

   /** Stops the spin with every window back flat in its place and color. */
   private void endSpin() {
      if (this.spin == null) {
         return;
      }
      this.spinTimer.stop();
      for (int i = 0; i < this.slices.size(); i++) {
         this.slices.get(i).place(this.spin.home(i), this.spin.color(i));
      }
      this.spin = null;
      this.spinButton.setText("Spin");
   }

   /** Knocks a few pieces out of the shape to the floor, to be dragged back into their gaps (see Puzzle). */
   private void startPuzzle() {
      if (this.slices.isEmpty() || this.buildTimer.isRunning() || this.scatterTimer.isRunning()) {
         return;
      }
      this.stopPlaying();
      this.stopAll();
      List<Rectangle> home = new ArrayList<>();
      for (CircleSliceWindow slice : this.slices) {
         home.add(slice.getBounds());
      }
      this.puzzle = new Puzzle(home, this.random);
      List<Rectangle> pieces = new ArrayList<>();
      for (int i : this.puzzle.pieces()) {
         pieces.add(home.get(i));
         this.slices.get(i).setAlwaysOnTop(true);   // over the shape, wherever they are dragged
      }
      Dimension screen = Toolkit.getDefaultToolkit().getScreenSize();
      this.puzzleFall = new Tumble(pieces, screen.width, screen.height, this.random);
      this.puzzleButton.setText("Give up");
      this.status.setText("Drag the " + this.puzzle.total() + " pieces back into the gaps.");
      if (Boolean.TRUE.equals(Toolkit.getDefaultToolkit().getDesktopProperty("oldjava.reducedMotion"))) {
         while (!this.puzzleFall.gathering()) {
            this.puzzleFall.step();
         }
         this.puzzleStep();   // straight to the heap on the floor
      } else {
         this.puzzleTimer.start();
      }
   }

   /** One frame of the puzzle's pieces falling; once they lie on the floor they can be picked up. */
   private void puzzleStep() {
      if (this.puzzleFall == null) {
         return;
      }
      if (!this.puzzleFall.gathering()) {
         this.puzzleFall.step();
      }
      List<Integer> pieces = this.puzzle.pieces();
      for (int k = 0; k < pieces.size(); k++) {
         CircleSliceWindow slice = this.slices.get(pieces.get(k));
         slice.x = this.puzzleFall.x[k];
         slice.y = this.puzzleFall.y[k];
         slice.setLocation((int)Math.round(slice.x), (int)Math.round(slice.y));
      }
      if (this.puzzleFall.gathering()) {
         this.puzzleTimer.stop();
         this.puzzleFall = null;
      }
   }

   /** A press on the shape during a puzzle picks up the piece under it, if it is out of its place. */
   private void grab(MouseEvent e) {
      this.grabbed = -1;
      if (this.puzzle == null || this.puzzleFall != null) {
         return;
      }
      int index = this.slices.indexOf(SwingUtilities.getWindowAncestor(e.getComponent()));
      if (!this.puzzle.loose(index)) {
         return;
      }
      this.grabbed = index;
      CircleSliceWindow slice = this.slices.get(index);
      this.grabX = slice.getX();
      this.grabY = slice.getY();
      slice.toFront();
   }

   private void movePiece(int screenX, int screenY) {
      if (this.grabbed < 0) {
         return;
      }
      CircleSliceWindow slice = this.slices.get(this.grabbed);
      slice.x = this.grabX + screenX - this.pressX;
      slice.y = this.grabY + screenY - this.pressY;
      slice.setLocation((int)slice.x, (int)slice.y);
   }

   /** The piece held is let go: near its gap it snaps in, and the last one in solves the puzzle. */
   private void dropPiece() {
      if (this.grabbed < 0) {
         return;
      }
      int index = this.grabbed;
      this.grabbed = -1;
      CircleSliceWindow slice = this.slices.get(index);
      Rectangle place = this.puzzle.drop(index, slice.getX(), slice.getY());
      if (place == null) {
         // Kept wholly on the screen, so a piece let go at an edge can always be picked up again.
         Dimension screen = Toolkit.getDefaultToolkit().getScreenSize();
         slice.x = clamp(slice.getX(), 0, screen.width - slice.getWidth());
         slice.y = clamp(slice.getY(), 0, screen.height - slice.getHeight());
         slice.setLocation((int)slice.x, (int)slice.y);
         return;
      }
      slice.setLocation(place.x, place.y);
      slice.x = place.x;
      slice.y = place.y;
      slice.setAlwaysOnTop(this.onTop(index));
      for (int i : this.puzzle.pieces()) {
         this.slices.get(i).toFront();   // the piece just placed came to the front when picked up: none hides under it
      }
      int total = this.puzzle.total();
      if (this.puzzle.left() > 0) {
         this.status.setText((total - this.puzzle.left()) + " of " + total + " pieces in place.");
         return;
      }
      long seconds = this.puzzle.seconds();
      this.endPuzzle();
      this.status.setText("Solved in " + seconds + " s! Press Puzzle for another.");
   }

   /** Starts the Show: the windows play through the other shapes, a spin and a scatter, and come back (see Show). */
   private void startShow() {
      this.stopPlaying();
      this.showSteps = Show.steps(this.chosenShape, !Shapes.cleanWord(this.wordField.getText()).isEmpty(),
         Boolean.TRUE.equals(Toolkit.getDefaultToolkit().getDesktopProperty("oldjava.reducedMotion")));
      this.showAt = 0;
      this.showNext = 0;
      this.showButton.setText("Stop");
      this.status.setText("The show: watch, or press Stop.");
      this.showTimer.start();
   }

   /**
    * The Show's next step, once the windows have settled and the step before has been held long enough. A Clock
    * keeps ticking while it is held, so its ticks do not hold it longer.
    */
   private void showStep() {
      if (this.showSteps == null) {
         return;
      }
      long now = System.nanoTime() / 1_000_000;
      if (this.buildTimer.isRunning() || this.morphTimer.isRunning() || this.scatterTimer.isRunning()) {
         if (!Shapes.CLOCK.equals(this.builtShape) || this.scatterTimer.isRunning()) {
            this.showNext = Math.max(this.showNext, now + Show.HOLD_MILLIS);
         }
         return;
      }
      if (now < this.showNext) {
         return;
      }
      if (this.showAt == this.showSteps.size()) {
         this.endShow();
         this.showBuilt();
         return;
      }
      String step = this.showSteps.get(this.showAt++);
      this.acting = true;
      try {
         if (Show.SPIN.equals(step)) {
            this.startSpin();
         } else if (Show.SCATTER.equals(step)) {
            this.scatter();
         } else {
            this.pick(step);
         }
      } finally {
         this.acting = false;
      }
      this.showNext = now + Show.hold(step);
   }

   private void endShow() {
      if (this.showSteps == null) {
         return;
      }
      this.showTimer.stop();
      this.showSteps = null;
      this.showButton.setText("Show");
   }

   /** Ends the puzzle, the pieces left where they are and layered as in a built shape. */
   private void endPuzzle() {
      if (this.puzzle == null) {
         return;
      }
      this.puzzleTimer.stop();
      this.puzzleFall = null;
      this.puzzle = null;
      this.grabbed = -1;
      this.puzzleButton.setText("Puzzle");
      for (int i = 0; i < this.slices.size(); i++) {
         this.slices.get(i).setAlwaysOnTop(this.onTop(i));
      }
   }

   /**
    * Stops building, scattering, morphing, carrying, spinning and the puzzle; a morph's leftover windows close
    * where they are.
    */
   private void stopAll() {
      if (!this.acting && !this.ticking) {
         this.endShow();   // the visitor took over
      }
      this.endPuzzle();
      this.endSpin();
      this.endJelly();
      this.buildTimer.stop();
      this.scatterTimer.stop();
      this.tumble = null;
      this.morphTimer.stop();
      if (this.morph != null) {
         this.morph.finish();
         this.morph = null;
      }
   }

   /** Closes the shape's windows. */
   private void clear() {
      for (CircleSliceWindow slice : this.slices) {
         slice.dispose();
      }
      this.slices.clear();
      this.pending.clear();
      this.pendingColors.clear();
   }
}
