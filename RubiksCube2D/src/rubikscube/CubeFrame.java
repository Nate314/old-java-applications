package rubikscube;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.KeyboardFocusManager;
import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.KeyEvent;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.Timer;

/**
 * The window: the cube (in 3D, or unfolded as the original net), the w/a/s/d buttons, Mix, and the level ladder. Level n is a solved cube mixed by n
 * moves that the player watches happen, then turns back; solving it at par (n moves) wins three stars and unlocks
 * the next level. Hint shows the next move back, Undo takes a move back and Solve plays the way back.
 */
public final class CubeFrame extends JFrame implements ActionListener {
   private static final File RECORDS_FILE = new File(System.getProperty("user.home", "."), ".rubikscube-levels.txt");
   private static final Color HINT_KEY = new Color(80, 220, 80);
   private static final String STAR = "★";
   private static final String NO_STAR = "☆";
   private JButton[][] stickerButtons = new JButton[6][9];
   private JButton[] moveButtons = new JButton[]{new JButton("w"), new JButton("a"), new JButton("s"), new JButton("d")};
   private JButton mixButton = new JButton("Mix");
   private JLabel[] mixLabels = new JLabel[]{new JLabel("Moves:"), new JLabel("Secs:")};
   private JTextField[] mixFields = new JTextField[]{new JTextField("1000"), new JTextField("0.5")};
   private final JButton prevButton = new JButton("< Prev");
   private final JButton nextButton = new JButton("Next >");
   private final JButton retryButton = new JButton("Retry");
   private final JButton undoButton = new JButton("Undo");
   private final JButton hintButton = new JButton("Hint");
   private final JButton solveButton = new JButton("Solve");
   private final JLabel levelLabel = new JLabel();
   private final JLabel goalLabel = new JLabel();
   private final JLabel movesLabel = new JLabel();
   private final JLabel bestLabel = new JLabel();
   private final JLabel totalLabel = new JLabel();
   /** Shapes: a mark on every square by its color, for players who cannot tell red, orange and green apart. */
   private final JCheckBox shapesBox = new JCheckBox("Shapes");
   private final JLabel messageLabel = new JLabel();
   private final JLabel helpLabel = new JLabel(
         // Lines are broken by hand: the browser build's labels do not wrap.
         "<html>Click a square, then<br>press W A S D (or the<br>buttons) to turn its row,<br>column or ring.<br><br>"
               + "Each level mixes the cube<br>one move more while you<br>watch. Turn it back to<br>solved: at par for 3 stars.<br><br>"
               + "Keys: Z undo, H hint,<br>R retry, N next, P prev.<br>T: Teach me. G: patterns.<br>C: your cube. K: timer.</html>");
   private static final String HELP_3D =
         "<html>Drag a square to turn<br>its row, column or ring.<br>Drag around the cube<br>(or arrow keys) to look<br>at other sides, or click<br>a mirror to bring its side<br>"
               + "round. Or click a square,<br>then press W A S D.<br>"
               + "Keys: Z undo, H hint,<br>R retry, N next, P prev.<br>V: flat net. T: Teach me.<br>G: patterns. C: your cube.<br>K: timer. X: mirrors.</html>";
   /** On a phone the help speaks of fingers: there are no keys to press. */
   private static final String HELP_3D_PHONE =
         "<html>Drag a square to turn<br>its row, column or ring.<br>Drag beside the cube to<br>look at its other sides,<br>or tap a mirror to bring<br>its side round.<br><br>"
               + "Stuck? Hint shows the<br>next turn, and Teach me<br>walks you through the<br>whole solve.</html>";
   private static final String HELP_NET_PHONE =
         "<html>Tap a square, then tap<br>w, a, s or d to turn its<br>row, column or ring.<br><br>"
               + "Each level mixes the cube<br>one move more while you<br>watch. Turn it back to<br>solved: at par for 3 stars.</html>";
   private final String helpNet;
   private final JButton viewButton = new JButton();
   private final JButton teachButton = new JButton("Teach me");
   private final CoachPanel coachPanel = new CoachPanel(this::practice);
   private final JButton patternButton = new JButton("Patterns");
   private final PatternPanel patternPanel = new PatternPanel(this::patternClick);
   private final JButton paintButton = new JButton("My cube");
   private final PaintPanel paintPanel = new PaintPanel(this::paintClick);
   private final JButton timerButton = new JButton("Timer");
   private final TimerPanel timerPanel = new TimerPanel(this::timerClick);
   private final SolveTimer solveTimer = new SolveTimer();
   /** Where the Timer card sits, until a phone's big pad takes the controls' room. */
   private Rectangle timerCardBounds;
   /** Repaints the Timer card's time while it is held or running. */
   private final Timer timerTick = new Timer(40, event -> this.timerCard());
   /** The Timer card is up in place of the message and help, with this scramble on the cube. */
   private boolean timing = false;
   private String scramble = "";
   /** My cube is up: clicks paint squares the color picked (the brush) instead of selecting them. */
   private boolean painting = false;
   private int brush = 0;
   /** The stickers before painting began, to put back on Cancel. */
   private final String[] beforePaint = new String[54];
   private String paintStatus = "";
   private boolean paintWrong = false;
   /** The cube was painted to match a real one: there is no recorded way back, so Hint and Solve ask the coach. */
   private boolean painted = false;
   /** The Patterns card is up in place of the message and help (and of Teach me). */
   private boolean patterning = false;
   /** The pattern on the card, or null for the list. */
   private Patterns.Pattern pattern = null;
   /** The pattern last shown or made on the cube, while the cube is still that run's (null after a level or Mix). */
   private Patterns.Pattern onCube = null;
   /** Make it is under way: the stickers after each of the pattern's turns from solved, and how many are made. */
   private boolean making = false;
   private final List<int[]> patternPath = new ArrayList<>();
   private int patternDone = 0;
   /** Turns made off the pattern since it was last on its way, to be turned back (last first). */
   private final List<Integer> offTurns = new ArrayList<>();
   /** The turn Show me is at, or -1 when it is not playing. */
   private int showAt = -1;
   private String patternStatus = "";
   /** Teach me is on: the coach card replaces the message and help, and every move is shown before it is made. */
   private boolean coaching = false;
   /** The coach's steps from the cube as it is (null until worked out again), the step and the turn in it now. */
   private List<Coach.Step> coachSteps = null;
   private int coachStep = 0;
   private int coachTurn = 0;
   /** The step the 3D cube was last turned to show (its yellow side up, its front toward the player), or null. */
   private Coach.Step coachShown = null;
   /** Practice: the step being practiced alone (-1 for none), and whether it has been made (its card shown once). */
   private int practiceStage = -1;
   private boolean practiceDone = false;
   /** The layer turn of the player's last move, to see whether it was the one the coach asked for; -1 for none. */
   private int lastTurn = -1;
   private CubeView3D view = null;
   public int selectedCubie = 0;
   private JPanel panel = new JPanel();
   private int frameWidth = 0;
   private int frameHeight = 0;
   private int cellWidth = 0;
   private int cellHeight = 0;
   /** Screens narrower than this (a phone held upright, in the browser) get the phone layout: as wide as the screen, the cube on top, the controls under it. */
   static final int NARROW = 600;
   /** Width of the level column on the right of the phone layout. */
   private static final int COLUMN = 165;
   /** The phone layout's controls (cube on top, controls under it), on a phone or, beside the cube, when wide. */
   private boolean compact = false;
   /**
    * Landscape screens shorter than this (a laptop's browser) are too short for the 700 px window: the cube fills the
    * height at the left and the phone layout's controls stand in a column at its right, instead of all being scaled down.
    */
   static final int WIDE_BELOW = 740;
   /** Width of the controls column at the right of the wide layout: the phone layout's controls, as on a 400 px phone. */
   static final int CONTROLS = 384;
   /** Screens shorter than this are a phone on its side: the window is the whole screen, the wide layout at its height. */
   static final int SIDE_BELOW = 480;
   /** Height of the phone layout's controls, with a little air under them. */
   private static final int CONTROLS_HEIGHT = 340;
   /** A phone, upright or on its side: the window is the whole screen and the help speaks of fingers. */
   private boolean phone = false;
   /** Where the phone layout's controls start: under the cube on a phone, right of it when wide. */
   private int controlsLeft = 0;
   private int controlsTop = 0;
   /** The 3D cube's width: the window's, less the controls column when wide. */
   private int viewWidth = 0;
   /** The 3D cube's height (with the row of buttons over it); the net is drawn in the same place on a phone. */
   private int viewHeight = 0;
   /** How far right the net starts: centered on a phone, 0 on the desktop. */
   private int netX = 0;
   private int netY = 0;
   protected Cube cube = null;
   private MoveHistory history = null;
   private final LevelRecords records;
   private final Random random = new Random();
   private final Color keyColor;
   private Scrambler scrambler = null;
   /** Plays a level's mix or the Solve moves, one per tick; null when the player has the cube. */
   private Timer playback = null;
   private final Timer clock = new Timer(1000, event -> this.updateStatus());
   private final List<String[]> userMoves = new ArrayList<>();
   private String[] hinted = null;
   /** The level being played (1 to 20), or the one to return to while in free play. */
   private int level = 1;
   private boolean freePlay = false;
   private int par = 0;
   private boolean usedHint = false;
   private boolean complete = false;
   private long startMillis = 0L;
   private long solvedMillis = 0L;
   /** Replay: the cube as the level's mix left it, the move it is at (-1 when not playing) and which moves went round a loop. */
   private String[] mixed = null;
   private int replayAt = -1;
   private boolean[] replayLoops = new boolean[0];
   /** A Replay turn's arrow when the turn went round a loop (later turned back): amber, apart from white for every eye. */
   private static final Color LOOP = new Color(255, 160, 20);
   /** The page's address in the browser (null on the desktop, where Send has no link to make). */
   private String page = null;
   /** The friend's dare being played (Retry mixes it again), or null on a level of one's own. */
   private Challenge friend = null;
   /** The level's mixing moves as played, so Send can give a friend the very same cube. */
   private final List<String[]> mixMoves = new ArrayList<>();
   /** Where Send's words go: the clipboard (the browser's, in the browser). Self-checks catch them instead. */
   java.util.function.Consumer<String> copy = text -> Toolkit.getDefaultToolkit().getSystemClipboard()
         .setContents(new java.awt.datatransfer.StringSelection(text), null);

   public CubeFrame() {
      this(Toolkit.getDefaultToolkit().getScreenSize());
   }

   /** Laid out for a screen of this size (LayoutCheck passes phone sizes). */
   CubeFrame(Dimension screen) {
      boolean side = screen.width >= NARROW && screen.height < SIDE_BELOW;
      boolean wide = side || screen.width >= NARROW && screen.height < WIDE_BELOW && screen.width - CONTROLS >= 360;
      this.compact = screen.width < NARROW || wide;
      this.phone = screen.width < NARROW || side;
      // A phone's window is sized from what it holds plus its real borders (none as an installed app; a phone-sized
      // screen is only met in the browser, where they are known this early), not the desktop's guess of 16 by 40.
      Insets edge = this.getInsets();
      if (side) {
         this.setSize(screen.width + edge.left + edge.right, screen.height + edge.top + edge.bottom);
      } else if (wide) {
         int height = Math.max(480, Math.min(720, screen.height));
         // The cube's place at most a third wider than tall; the mirrors use the room at its sides.
         this.setSize(Math.min(screen.width, 16 + CONTROLS + (height - 40) * 4 / 3), height);
      } else if (this.compact) {
         // The window takes the screen's width instead of being scaled down, and the cube whatever height is left.
         int width = Math.max(360, screen.width);
         // The cube's place at most a quarter taller than wide: past that the window stops short of the screen.
         this.viewHeight = Math.max(300, Math.min(width * 5 / 4, screen.height - CONTROLS_HEIGHT));
         this.setSize(width + edge.left + edge.right, this.viewHeight + CONTROLS_HEIGHT + edge.top + edge.bottom);
      } else {
         this.setSize(550, 700);
      }
      // On a phone the controls are laid out across the content's width (the window's less its borders), not past it.
      this.frameWidth = this.getWidth() - (this.phone ? edge.left + edge.right : this.compact ? 16 : 0);
      this.frameHeight = this.getHeight();
      this.viewWidth = this.frameWidth;
      if (wide) {
         this.viewHeight = side ? screen.height : this.frameHeight - 40;
         this.viewWidth = this.frameWidth - CONTROLS;
         this.controlsLeft = this.viewWidth;
         // The controls (334 px tall) in the middle of the column's height.
         this.controlsTop = (this.viewHeight - 340) / 2;
         this.cellWidth = this.cellHeight = Math.min(this.viewWidth / 11, (this.viewHeight - 46) / 12);
         this.netX = (this.viewWidth - 11 * this.cellWidth) / 2;
         this.netY = 44 - this.cellHeight;
      } else if (this.compact) {
         // Square cells that fit the net (12 rows, starting under the row of buttons) in the cube's place.
         this.cellWidth = this.cellHeight = Math.min(this.frameWidth / 11, (this.viewHeight - 46) / 12);
         this.netX = (this.frameWidth - 11 * this.cellWidth) / 2;
         this.netY = 44 - this.cellHeight;
         this.controlsTop = this.viewHeight;
      } else {
         this.cellWidth = this.frameWidth / 11;
         this.cellHeight = this.frameHeight / 14;
         this.viewHeight = 7 * this.cellHeight + 2;
      }
      this.cube = new Cube(this, this.stickerButtons, this.cellWidth, this.cellHeight);
      this.history = new MoveHistory(this.cube);
      this.records = LevelRecords.load(RECORDS_FILE);
      this.helpNet = this.phone ? HELP_NET_PHONE : this.helpLabel.getText();
      this.view = new CubeView3D(this.cube, this::select, this::applyUserMove);
      this.cube.watcher = this.view;
      this.view.canTurn = () -> !this.busy();
      this.view.across = wide ? 6.6 : 0;
      this.view.onNext = () -> {
         if (this.nextButton.isEnabled()) {
            this.startLevel(this.level + 1);
         }
      };
      this.view.onReplay = this::replay;
      this.setTitle("Rubik's Cube");
      this.setLocationRelativeTo(null);
      this.setDefaultCloseOperation(3);
      this.setResizable(true);
      this.add(this.panel);
      this.panel.setLayout(null);
      this.panel.setBackground(new Color(255, 255, 255));
      KeyboardFocusManager.getCurrentKeyboardFocusManager().addKeyEventDispatcher(new MoveKeyDispatcher(this));
      this.keyColor = this.moveButtons[0].getBackground();
      this.moveButtons[0].addActionListener(this);
      this.moveButtons[1].addActionListener(this);
      this.moveButtons[2].addActionListener(this);
      this.moveButtons[3].addActionListener(this);
      this.panel.add(this.moveButtons[0]);
      this.panel.add(this.moveButtons[1]);
      this.panel.add(this.moveButtons[2]);
      this.panel.add(this.moveButtons[3]);
      this.panel.add(this.mixLabels[0]);
      this.panel.add(this.mixLabels[1]);
      this.panel.add(this.mixFields[0]);
      this.panel.add(this.mixFields[1]);
      this.mixButton.addActionListener(this);
      this.panel.add(this.mixButton);
      this.cube.topFace.panel.setBounds(this.netX + 4 * this.cellWidth, this.netY + this.cellHeight, 3 * this.cellWidth, 3 * this.cellHeight);
      this.cube.frontFace.panel.setBounds(this.netX + 4 * this.cellWidth, this.netY + 4 * this.cellHeight, 3 * this.cellWidth, 3 * this.cellHeight);
      this.cube.rightFace.panel.setBounds(this.netX + 7 * this.cellWidth, this.netY + 4 * this.cellHeight, 3 * this.cellWidth, 3 * this.cellHeight);
      this.cube.bottomFace.panel.setBounds(this.netX + 4 * this.cellWidth, this.netY + 7 * this.cellHeight, 3 * this.cellWidth, 3 * this.cellHeight);
      this.cube.backFace.panel.setBounds(this.netX + 4 * this.cellWidth, this.netY + 10 * this.cellHeight, 3 * this.cellWidth, 3 * this.cellHeight);
      this.cube.leftFace.panel.setBounds(this.netX + this.cellWidth, this.netY + 4 * this.cellHeight, 3 * this.cellWidth, 3 * this.cellHeight);
      for (Face face : this.cube.faces()) {
         face.panel.setBackground(new Color(0, 0, 0));
         this.panel.add(face.panel);
      }
      this.layoutLevelControls();
      this.viewButton.addActionListener(this);
      this.panel.add(this.viewButton);
      this.teachButton.addActionListener(this);
      this.panel.add(this.teachButton);
      this.coachPanel.setVisible(false);
      this.panel.add(this.coachPanel);
      this.patternButton.addActionListener(this);
      this.panel.add(this.patternButton);
      this.patternPanel.setVisible(false);
      this.panel.add(this.patternPanel);
      this.paintButton.addActionListener(this);
      this.panel.add(this.paintButton);
      this.paintPanel.setVisible(false);
      this.panel.add(this.paintPanel);
      this.timerButton.addActionListener(this);
      this.panel.add(this.timerButton);
      this.timerPanel.setVisible(false);
      this.panel.add(this.timerPanel);
      this.timerPanel.phone = this.phone;
      this.coachPanel.phone = this.phone;
      if (this.phone) {
         // Over the level controls, which its big pad covers while a solve is timed.
         this.panel.setComponentZOrder(this.timerPanel, 0);
      }
      // Last, so it lies under every other control.
      this.panel.add(this.view);
      this.view.setMirrors(this.records.mirrors());
      this.showShapes(this.records.shapes());
      this.showView(this.records.netView());
      this.startLevel(this.records.lastLevel());
   }

   /** The level ladder: labels and buttons right of the bottom and back faces, the message and help left of them. */
   private void layoutLevelControls() {
      // On a phone: the level column at the right under the cube, the message (or card) at the left.
      int x = this.compact ? this.frameWidth - 6 - COLUMN : (int)(7.2 * this.cellWidth);
      int y = this.compact ? this.controlsTop + 6 : (int)(7.15 * this.cellHeight);
      int width = this.compact ? COLUMN : (int)(3.3 * this.cellWidth);
      int half = width / 2 - 3;
      this.levelLabel.setFont(new Font("Dialog", Font.BOLD, 16));
      this.levelLabel.setBounds(x, y, width, 24);
      this.goalLabel.setBounds(x, y + 26, width, 18);
      this.movesLabel.setBounds(x, y + 44, width, 18);
      this.bestLabel.setBounds(x, y + 62, width, 18);
      JButton[] buttons = {this.prevButton, this.nextButton, this.retryButton, this.undoButton, this.hintButton, this.solveButton};
      for (int index = 0; index < buttons.length; index++) {
         buttons[index].setBounds(x + index % 2 * (width - half), y + 88 + index / 2 * 36, half, 30);
         buttons[index].addActionListener(this);
         this.panel.add(buttons[index]);
      }
      // Shapes at the right of the stars' line: "Stars: 60 of 60" needs about 90 px.
      this.totalLabel.setBounds(x, y + 196, width - 74, 18);
      this.shapesBox.setFont(new Font("Dialog", Font.BOLD, 11));
      this.shapesBox.setToolTipText("A shape on each color, for color-blind eyes" + (this.phone ? "" : " (L)"));
      this.shapesBox.setOpaque(false);
      // Black like the stars' line beside it: the browser's skins otherwise draw a box's words pale.
      this.shapesBox.setForeground(Color.BLACK);
      this.shapesBox.setBounds(x + width - 72, y + 195, 72, 20);
      this.shapesBox.addActionListener(this);
      this.panel.add(this.shapesBox);
      int left = this.compact ? this.controlsLeft + 6 : (int)(0.3 * this.cellWidth);
      int leftWidth = this.compact ? x - 20 - this.controlsLeft : (int)(3.5 * this.cellWidth);
      this.messageLabel.setFont(new Font("Dialog", Font.BOLD, 14));
      this.messageLabel.setBounds(left, y, leftWidth, 90);
      this.helpLabel.setFont(new Font("Dialog", Font.PLAIN, 12));
      this.helpLabel.setBounds(left, y + 92, leftWidth, 196);
      this.coachPanel.setBounds(left, y - 4, leftWidth + 8, 294);
      this.patternPanel.setBounds(left, y - 4, leftWidth + 8, 294);
      this.paintPanel.setBounds(left, y - 4, leftWidth + 8, 294);
      this.timerCardBounds = new Rectangle(left, y - 4, leftWidth + 8, 294);
      this.timerPanel.setBounds(this.timerCardBounds);
      for (JLabel label : new JLabel[]{this.levelLabel, this.goalLabel, this.movesLabel, this.bestLabel, this.totalLabel, this.messageLabel, this.helpLabel}) {
         this.panel.add(label);
      }
   }

   /**
    * Shows the flat net (the original window) or the 3D cube. The 3D cube takes the top half of the window; the
    * w/a/s/d buttons move under the message and Mix under the level ladder.
    */
   private void showView(boolean net) {
      int w = this.cellWidth;
      int h = this.cellHeight;
      for (Face face : this.cube.faces()) {
         face.panel.setVisible(net);
      }
      this.view.setVisible(!net);
      if (net) {
         this.view.demo(null, 0, null);
      }
      this.view.setBounds(0, 0, this.viewWidth, this.viewHeight);
      this.view.reset();
      this.viewButton.setText(net ? "3D cube" : "Flat net");
      if (this.compact) {
         this.layoutTopButtons();
      } else {
         this.viewButton.setBounds(this.frameWidth - 112, 10, 92, 28);
         this.teachButton.setBounds(12, 10, 116, 28);
         this.patternButton.setBounds(134, 10, 124, 28);
         this.paintButton.setBounds(264, 10, 100, 28);
         this.timerButton.setBounds(368, 10, 68, 28);
      }
      int keyWidth = this.compact ? 44 : (int)(2.75 * w / 3.0);
      int keyHeight = this.compact ? 28 : (int)(2.75 * h / 3.0);
      // On a phone both views keep the keys at the foot of the level column, under Mix.
      int keyX = this.compact ? this.frameWidth - 6 - COLUMN / 2 - keyWidth / 2 : net ? w + keyWidth : (int)(5.5 * w) - keyWidth / 2;
      int keyY = this.compact ? this.controlsTop + 6 + 272 : net ? (int)(1.75 * h) : (int)(9.0 * h);
      this.moveButtons[0].setBounds(keyX, keyY, keyWidth, keyHeight);
      for (int index = 1; index < 4; index++) {
         this.moveButtons[index].setBounds(keyX + (index - 2) * keyWidth, keyY + keyHeight, keyWidth, keyHeight);
      }
      if (net && !this.compact) {
         this.mixLabels[0].setBounds((int)(7.5 * w), h, (int)(1.25 * w), h / 2);
         this.mixLabels[1].setBounds((int)(8.75 * w), h, (int)(1.25 * w), h / 2);
         this.mixFields[0].setBounds((int)(7.5 * w), (int)(1.5 * h), (int)(1.25 * w), h / 2);
         this.mixFields[1].setBounds((int)(8.75 * w), (int)(1.5 * h), (int)(1.25 * w), h / 2);
         this.mixButton.setBounds((int)(7.5 * w), 2 * h, (int)(2.5 * w), (int)(1.5 * h));
      } else {
         int x = this.compact ? this.frameWidth - 6 - COLUMN : (int)(7.2 * w);
         int y = this.compact ? this.controlsTop + 6 + 222 : (int)(11.6 * h);
         this.mixLabels[0].setBounds(x, y, 56, 16);
         this.mixLabels[1].setBounds(x + 60, y, 50, 16);
         this.mixFields[0].setBounds(x, y + 18, 56, 26);
         this.mixFields[1].setBounds(x + 60, y + 18, 46, 26);
         this.mixButton.setBounds(x + 110, y + 18, (this.compact ? COLUMN : (int)(3.3 * w)) - 110, 26);
      }
      this.helpLabel.setText(net ? this.helpNet : this.phone ? HELP_3D_PHONE : HELP_3D);
      if (this.painting) {
         this.paintCard();
      } else if (this.coaching) {
         this.coachShow();
      } else if (this.making) {
         this.patternGuide();
      } else if (this.hinted != null) {
         this.hintMessage();
      }
      this.records.setNetView(net);
      this.panel.repaint();
   }

   /** The row of buttons over the cube on a phone (or wide): as wide as the cube's place, the longer labels given more room. */
   private void layoutTopButtons() {
      JButton[] buttons = {this.teachButton, this.patternButton, this.paintButton, this.timerButton, this.viewButton};
      double[] share = {1.3, 1.3, 1.0, 0.8, 1.0};
      double unit = (this.viewWidth - 12 - 4 * (buttons.length - 1)) / 5.4;
      Font font = new Font("Dialog", Font.BOLD, 11);
      double x = 6;
      for (int index = 0; index < buttons.length; index++) {
         buttons[index].setFont(font);
         buttons[index].setBounds((int) x, 8, (int) (unit * share[index]), 28);
         x += unit * share[index] + 4;
      }
   }

   /** V: the other view. */
   final void toggleView() {
      this.showView(this.view.isVisible());
   }

   /** X: the 3D cube's mirrors of its hidden sides off or on (saved). */
   final void toggleMirrors() {
      if (this.view.isVisible()) {
         this.view.setMirrors(!this.view.mirrors());
         this.records.setMirrors(this.view.mirrors());
      }
   }

   /** L: Shapes off or on (saved). */
   final void toggleShapes() {
      this.showShapes(!this.shapesBox.isSelected());
   }

   /** Marks every square by its color (or not) in both views, the mirrors and My cube's swatches, and saves it. */
   private void showShapes(boolean on) {
      this.shapesBox.setSelected(on);
      this.view.setShapes(on);
      this.cube.shapes = on;
      this.cube.refresh();
      this.paintPanel.shapes = on;
      this.paintPanel.repaint();
      this.records.setShapes(on);
   }

   /** The arrow keys: turn the 3D cube to look at another side. */
   final void orbit(int right, int down) {
      if (this.view.isVisible()) {
         this.view.orbit(right, down);
      }
   }

   /** A click on a square: selects it for the next W/A/S/D. */
   final void select(String faceColor, int cubie) {
      if (this.painting) {
         this.paintSquare(faceColor, cubie);
         return;
      }
      this.cube.selectedFaceColor = faceColor;
      this.selectedCubie = cubie;
      this.markSquare(faceColor, cubie);
   }

   /** Rings one square (or none, for a null face) so the player can see which square W/A/S/D will turn. */
   private void markSquare(String faceColor, int cubie) {
      for (Face face : this.cube.faces()) {
         face.mark(face.colorName().equals(faceColor) ? cubie : 0);
      }
      this.view.mark(faceColor, cubie);
   }

   private boolean busy() {
      return this.scrambler != null || this.playback != null || this.painting;
   }

   /** Applies a W/A/S/D move to the selected square, counts it and checks for a solve. */
   final void applyUserMove(String key) {
      if (this.selectedCubie < 1 || this.selectedCubie > 9 || this.cube.selectedFaceColor.isEmpty() || this.busy()) {
         return;
      }
      String[] move = {this.cube.selectedFaceColor, key, String.valueOf(this.selectedCubie)};
      CubeGeometry.Turn turn = CubeGeometry.turnOf(move[0], key, this.selectedCubie);
      this.lastTurn = turn == null ? -1 : turn.id();
      Scrambler.apply(this.history, move);
      this.userMoves.add(move);
      this.afterUserMove();
   }

   /** Undo (Z): turns the last move back and takes it off the count. */
   final void undo() {
      if (this.busy() || this.userMoves.isEmpty()) {
         return;
      }
      String[] last = this.userMoves.remove(this.userMoves.size() - 1);
      this.lastTurn = -1;
      this.history.apply(last[0], MoveHistory.inverse(last[1]), Integer.parseInt(last[2]));
      this.select(last[0], Integer.parseInt(last[2]));
      this.afterUserMove();
   }

   private void afterUserMove() {
      this.cube.refresh();
      this.clearHint();
      if (this.startMillis == 0L) {
         this.startMillis = System.currentTimeMillis();
         this.clock.start();
      }
      if (!this.complete && this.cube.isSolved()) {
         this.solved();
      } else if (!this.complete) {
         this.messageLabel.setText("");
      }
      this.updateStatus();
      if (this.coaching) {
         this.coachAfterMove();
      }
      if (this.making) {
         this.patternAfterMove();
      }
   }

   /** The player turned the cube back to solved. */
   private void solved() {
      this.complete = true;
      this.solvedMillis = System.currentTimeMillis();
      this.clock.stop();
      this.history.restart();
      this.painted = false;
      int moves = this.userMoves.size();
      boolean still = Boolean.TRUE.equals(Toolkit.getDefaultToolkit().getDesktopProperty("oldjava.reducedMotion"));
      if (this.freePlay) {
         this.message("Solved in " + moves + (moves == 1 ? " move!" : " moves!"));
         this.view.cheer(-1, "Solved!", still);
         return;
      }
      int stars = LevelRecords.starsFor(this.par, moves, this.usedHint);
      if (this.friend != null) {
         // A friend's cube: their count to beat, nothing saved (it is not a level reached here).
         int theirs = this.friend.moves;
         this.view.cheer(stars, moves < theirs ? "You beat them!" : moves == theirs ? "A tie!" : "Solved!", still);
         this.message((moves < theirs ? "You beat your friend:<br>" + count(moves) + " to their " + theirs + "!"
               : moves == theirs ? "A tie: " + count(theirs) + " each."
               : "Your friend took " + theirs + ",<br>you " + moves + ". Retry (R)<br>for the same cube.")
               + (this.page != null ? "<br>Send (F) dares them<br>back." : ""));
         return;
      }
      this.view.cheer(stars, "Level " + this.level + " solved!", still);
      int before = this.records.stars(this.level);
      this.records.record(this.level, stars, moves);
      String text = "Level " + this.level + " solved! " + stars(stars);
      if (stars < 3) {
         text += this.usedHint ? "<br>No hints for 3 stars." : "<br>Par is " + this.par + " for 3 stars.";
      } else if (before == 3) {
         text += "<br>Perfect again.";
      }
      if (this.level < LevelRecords.LEVELS) {
         text += "<br>Next (N): level " + (this.level + 1);
      } else {
         text += "<br>That was the last level!";
      }
      if (this.page != null) {
         text += "<br>Send (F) dares a friend.";
      } else if (this.view.isVisible()) {
         text += "<br>Replay (E) to watch it.";
      }
      this.message(text);
   }

   /** Whether Replay can play now: a level the player solved, in the 3D cube, with nothing else playing. */
   private boolean replayable() {
      return !this.freePlay && this.solvedMillis != 0L && !this.userMoves.isEmpty() && this.mixed != null
            && this.view.isVisible() && !this.busy();
   }

   /**
    * Replay (E, or the round button on the strip): the player's moves played again from the mix (Undo has taken its
    * moves off, so they end on the cube as it is), a turn at a time with its arrow, amber with "Loop" on the strip for
    * a turn that went round a loop (turned back later). Nothing is counted or saved.
    */
   final void replay() {
      if (!this.replayable()) {
         return;
      }
      this.clearHint();
      this.markSquare(null, 0);
      this.setColors(this.mixed);
      List<Integer> turns = new ArrayList<>();
      for (String[] move : this.userMoves) {
         turns.add(CubeGeometry.turnOf(move[0], move[1], Integer.parseInt(move[2])).id());
      }
      this.replayLoops = MoveHistory.loops(this.stickers(), turns);
      this.replayAt = 0;
      this.message("Your solve again.<br>An amber arrow: a<br>turn that went round<br>a loop, undone later.");
      this.playback = new Timer(650, event -> {
         if (this.replayAt < this.userMoves.size()) {
            String[] move = this.userMoves.get(this.replayAt);
            this.view.arcInk(this.replayLoops[this.replayAt++] ? LOOP : null);
            new Move(move[0], move[1], Integer.parseInt(move[2]), this.cube);
            this.cube.refresh();
            this.showStrip();
            return;
         }
         this.stopPlayback();
         this.view.arcInk(null);
         int loops = 0;
         for (boolean loop : this.replayLoops) {
            loops += loop ? 1 : 0;
         }
         int moves = this.userMoves.size();
         this.message(loops > 0 ? loops + " of " + moves + " turns went<br>round a loop and got<br>you nowhere. Retry (R)<br>for a cleaner solve."
               : moves > this.par ? "No loops, but par is " + this.par + ":<br>there was a shorter<br>way back."
               : "Not one turn wasted:<br>straight back to<br>solved.");
         this.updateStatus();
      });
      this.playback.setInitialDelay(700);
      this.playback.start();
      this.updateStatus();
   }

   /**
    * Send (F, or the green button on the strip): copies a dare with a link that gives a friend this level's very
    * mix and the moves to beat. Only in the browser, once the player has turned the level back.
    */
   final void send() {
      if (this.page == null || this.freePlay || this.solvedMillis == 0L || this.userMoves.isEmpty() || this.mixed == null || this.busy()) {
         return;
      }
      Challenge dare = new Challenge(this.level, this.userMoves.size(), new ArrayList<>(this.mixMoves));
      try {
         this.copy.accept(dare.message(this.page));
         this.message("Link copied: paste it<br>to a friend. They get<br>this very cube and<br>your " + count(dare.moves) + " to beat.");
      } catch (RuntimeException e) {
         this.message("Could not copy the<br>link.");   // the clipboard is busy
      }
   }

   /** In the browser: the page's address, and a friend's dare when it carries one (?cube=). */
   final void open(String address) {
      this.page = address;
      this.view.onSend = address == null ? null : this::send;
      Challenge dare = Challenge.from(address);
      if (dare != null) {
         this.startFriend(dare);
      }
   }

   /** A friend's dare: their level's mix played move for move, then their count to beat. */
   final void startFriend(Challenge dare) {
      this.friend = dare;
      this.mixLevel(dare.level, dare.mix);
   }

   /** Puts these 54 colors on the cube (face by face, as {@link #paintColors} reads them) and shows it at once. */
   private void setColors(String[] colors) {
      Face[] faces = this.cube.faces();
      for (int s = 0; s < 54; s++) {
         faces[s / 9].stickers[s % 9] = colors[s];
      }
      this.cube.refresh();
      this.view.reset();
   }

   /** Starts level n: a solved cube mixed with n moves, shown one at a time. */
   final void startLevel(int n) {
      this.friend = null;
      this.mixLevel(n, null);
   }

   /** Level n mixed with random moves, or with {@code given} (a friend's mix) when it is not null. */
   private void mixLevel(int n, List<String[]> given) {
      this.stopAll();
      this.level = Math.max(1, Math.min(LevelRecords.LEVELS, n));
      this.freePlay = false;
      this.par = this.level;
      if (given == null) {
         this.records.setLastLevel(this.level);
      }
      this.closeTimer();
      this.endPatternRun();
      this.resetRun();
      this.cube.reset();
      this.history.restart();
      this.message(given == null ? "Watch the mix..." : "Watch your friend's<br>mix...");
      this.coachAgain();
      this.mixMoves.clear();
      this.mixed = null;
      int interval = Math.max(60, Math.min(350, 2800 / this.par));
      String[][] previous = {null};
      int[] ticks = {0};
      this.playback = new Timer(interval, event -> {
         String[] move = given != null ? (ticks[0] < given.size() ? given.get(ticks[0]) : null)
               : this.history.depth() < this.par || this.cube.isSolved() ? Scrambler.randomMoveAfter(previous[0], this.random) : null;
         if (move != null) {
            Scrambler.apply(this.history, move);
            previous[0] = move;
            this.mixMoves.add(move);
            this.markSquare(move[0], Integer.parseInt(move[2]));
            this.cube.refresh();
            this.showStrip();
            if (++ticks[0] < 20 * this.par + 50) {
               return;
            }
         }
         this.stopPlayback();
         if (given != null && this.cube.isSolved()) {
            this.startLevel(this.level);   // a link whose mix comes back to solved: a level of one's own instead
            return;
         }
         this.par = this.history.depth();
         this.mixed = this.paintColors();
         this.markSquare(null, 0);
         this.message(this.friend != null ? "Your friend's cube:<br>beat their " + count(this.friend.moves) + "."
               : "Your turn:<br>turn it back.");
         this.updateStatus();
         this.coachAgain();
         this.showMeHow();
      });
      this.playback.start();
      this.updateStatus();
   }

   /**
    * Solve: plays the way back to solved one move at a time: back along the moves made, or layer by layer the
    * coach's way when that is shorter (after a long Mix). The level is not counted.
    */
   private void solveForPlayer() {
      if (this.busy() || this.history.depth() == 0 && !this.painted) {
         return;
      }
      List<Integer> layers = this.shorterThanHistory();
      this.endPatternRun();
      this.clearHint();
      this.clock.stop();
      this.complete = true;
      this.practiceDone = true;
      this.message(layers == null ? "Watch the way back..." : "Watch it solved layer<br>by layer (Teach me<br>shows how).");
      int[] next = {0};
      int interval = Math.max(15, Math.min(300, 6000 / (layers == null ? this.history.depth() : layers.size())));
      this.playback = new Timer(interval, event -> {
         String[] move = layers == null ? this.history.hint() : next[0] < layers.size() ? this.appMove(layers.get(next[0]++)) : null;
         if (move != null) {
            Scrambler.apply(this.history, move);
            this.markSquare(move[0], Integer.parseInt(move[2]));
            this.cube.refresh();
            return;
         }
         this.stopPlayback();
         // Solved now, whichever way it went: nothing left to turn back.
         this.history.restart();
         this.painted = false;
         this.markSquare(null, 0);
         this.message("Solved by the computer.<br>Retry (R) to try it<br>yourself.");
         this.updateStatus();
         this.coachAgain();
      });
      this.playback.start();
      this.updateStatus();
      this.coachAgain();
   }

   /**
    * Level 1, until it has been solved once: a fingertip on the 3D cube shows the drag that turns it back (the layer
    * follows it part way and springs back) until the player presses the cube. It is not a hint: stars are not capped.
    * With reduced motion the hint arrow stands still on the square instead.
    */
   private void showMeHow() {
      String[] move = this.history.hint();
      if (this.level != 1 || this.records.stars(1) > 0 || !this.view.isVisible() || this.coaching || this.patterning || move == null) {
         return;
      }
      int cubie = Integer.parseInt(move[2]);
      if (Boolean.TRUE.equals(Toolkit.getDefaultToolkit().getDesktopProperty("oldjava.reducedMotion"))) {
         this.view.hint(move[0], cubie, move[1]);
      } else {
         this.view.demo(move[0], cubie, move[1]);
      }
      this.message("Your turn: drag the<br>square the way the<br>finger shows.");
   }

   /** Hint (H): selects the square of the next move back and lights its key. */
   private void showHint() {
      if (this.busy()) {
         return;
      }
      if (this.coaching) {
         this.coachShow();
         return;
      }
      if (this.making) {
         this.patternGuide();
         return;
      }
      List<Integer> layers = this.shorterThanHistory();
      String[] move = layers == null ? this.history.hint() : this.appMove(layers.get(0));
      if (move == null) {
         this.message(this.cube.isSolved() ? "Already solved." : "No hint here: try<br>Teach me (T).");
         return;
      }
      if (!this.complete) {
         this.usedHint = true;
      }
      this.pointAt(move);
      this.hintMessage();
      this.updateStatus();
   }

   /** Says how to make the hinted move, in the words of the view shown. */
   private void hintMessage() {
      String key = this.hinted[1].toUpperCase();
      if (this.view.isVisible()) {
         this.message("Hint: drag the ringed<br>square along the arrow" + (this.phone ? "." : "<br>(or press " + key + ")."));
      } else {
         this.message(this.phone ? "Hint: tap the ringed<br>square, then " + this.hinted[1] + "."
               : "Hint: press " + key + " on<br>the ringed square.");
      }
   }

   /** How to make the ringed move, in the words of the view shown: on a phone a finger's, with no keys. */
   private String how(String[] move) {
      String key = move[1].toUpperCase();
      if (this.view.isVisible()) {
         return "Drag the ringed square along the arrow" + (this.phone ? "." : ", or press " + key + ".");
      }
      return this.phone ? "Tap the ringed square, then " + move[1] + "." : "Press " + key + " on the ringed square.";
   }

   /** Words as they are, or on a phone with the keys taken out. */
   private String say(String text) {
      return this.phone ? CardPaint.forFingers(text) : text;
   }

   /** Rings the square of a move on the cube, with its arrow in 3D, and lights its key in green. */
   private void pointAt(String[] move) {
      this.clearHint();
      this.hinted = move;
      this.select(move[0], Integer.parseInt(move[2]));
      this.keyButton(move[1]).setBackground(HINT_KEY);
      this.view.hint(move[0], Integer.parseInt(move[2]), move[1]);
   }

   private JButton keyButton(String key) {
      for (JButton button : this.moveButtons) {
         if (button.getText().equals(key)) {
            return button;
         }
      }
      return this.moveButtons[0];
   }

   private void clearHint() {
      this.view.demo(null, 0, null);
      // Also the still arrow Show me how leaves under reduced motion, which is not a hint.
      this.view.hint(null, 0, null);
      if (this.hinted != null) {
         this.keyButton(this.hinted[1]).setBackground(this.keyColor);
         this.hinted = null;
      }
   }

   private void stopPlayback() {
      if (this.playback != null) {
         this.playback.stop();
         this.playback = null;
      }
      this.replayAt = -1;
   }

   private void stopAll() {
      this.stopPaint(true);
      this.stopPlayback();
      if (this.scrambler != null) {
         this.scrambler.stop();
         this.scrambler = null;
      }
      this.clock.stop();
   }

   private void resetRun() {
      this.clearHint();
      this.userMoves.clear();
      this.usedHint = false;
      this.complete = false;
      this.painted = false;
      this.practiceStage = -1;
      this.startMillis = 0L;
      this.solvedMillis = 0L;
      this.selectedCubie = 0;
      this.cube.selectedFaceColor = "";
      this.markSquare(null, 0);
   }

   private void message(String html) {
      this.messageLabel.setText("<html>" + this.say(html) + "</html>");
   }

   /** "1 move", "5 moves". */
   private static String count(int moves) {
      return moves + (moves == 1 ? " move" : " moves");
   }

   private static String stars(int count) {
      StringBuilder text = new StringBuilder();
      for (int index = 0; index < 3; index++) {
         text.append(index < count ? STAR : NO_STAR);
      }
      return text.toString();
   }

   /** Refreshes the level, goal, moves, time and best labels, the buttons and the title. */
   private void updateStatus() {
      int moves = this.userMoves.size();
      long end = this.solvedMillis != 0L ? this.solvedMillis : System.currentTimeMillis();
      long seconds = this.startMillis == 0L ? 0L : (end - this.startMillis) / 1000L;
      String time = seconds / 60 + ":" + (seconds % 60 < 10 ? "0" : "") + seconds % 60;
      this.movesLabel.setText("Moves: " + moves + "    Time: " + time);
      if (this.practiceStage >= 0) {
         this.levelLabel.setText("Practice");
         this.goalLabel.setText("Step " + (this.practiceStage + 1) + ": " + Coach.STAGES[this.practiceStage]);
         this.bestLabel.setText(this.say("Retry (R) for level " + this.level));
      } else if (this.painted) {
         this.levelLabel.setText("Your cube");
         this.goalLabel.setText("Painted: Teach me solves it");
         this.bestLabel.setText(this.say("Retry (R) for level " + this.level));
      } else if (this.onCube != null) {
         this.levelLabel.setText("Pattern");
         this.goalLabel.setText(this.onCube.name + ": " + this.onCube.turns.size() + " turns");
         this.bestLabel.setText(this.say("Retry (R) for level " + this.level));
      } else if (this.freePlay) {
         this.levelLabel.setText("Free play");
         this.goalLabel.setText("Mixed: solve it any way");
         this.bestLabel.setText(this.say("Retry (R) for level " + this.level));
      } else {
         this.levelLabel.setText(this.friend != null ? "Friend's level " + this.level : "Level " + this.level + " of " + LevelRecords.LEVELS);
         this.goalLabel.setText(this.playback != null && !this.complete ? "Mixing " + this.par + (this.par == 1 ? " move" : " moves")
               : "Par: " + this.par + (this.par == 1 ? " move" : " moves"));
         int best = this.records.stars(this.level);
         this.bestLabel.setText(best == 0 ? "Best: not solved yet" : "Best: " + stars(best) + " in " + this.records.moves(this.level));
      }
      this.totalLabel.setText("Stars: " + this.records.totalStars() + " of " + 3 * LevelRecords.LEVELS);
      boolean idle = !this.busy();
      this.prevButton.setEnabled(idle && this.level > 1);
      this.nextButton.setEnabled(idle && this.level < LevelRecords.LEVELS && this.level < this.records.unlocked());
      this.retryButton.setEnabled(idle || this.playback != null);
      this.undoButton.setEnabled(idle && !this.userMoves.isEmpty());
      this.hintButton.setEnabled(idle && (this.history.depth() > 0 || this.painted));
      this.solveButton.setEnabled(idle && (this.history.depth() > 0 || this.painted));
      this.showStrip();
      boolean playerSolved = this.solvedMillis != 0L && moves > 0;
      if (playerSolved && !this.freePlay && !this.usedHint) {
         this.setTitle("Rubik's Cube: level " + this.level + " solved in " + moves + (moves == 1 ? " move!" : " moves!"));
      } else if (playerSolved) {
         this.setTitle("Rubik's Cube: solved in " + moves + (moves == 1 ? " move!" : " moves!"));
      } else {
         this.setTitle("Rubik's Cube: " + (this.painting ? "painting your cube" : this.practiceStage >= 0 ? "practicing step " + (this.practiceStage + 1) : this.painted ? "your cube" : this.onCube != null ? this.onCube.name : this.freePlay ? "free play" : "level " + this.level) + ", " + moves + (moves == 1 ? " move" : " moves"));
      }
   }

   /**
    * The round strip under the 3D cube, on a level only: its mix filling the pips, then the moves made against par
    * and the stars a solve now would win, then Next once the player has solved it. None after Solve.
    */
   private void showStrip() {
      int moves = this.userMoves.size();
      int stars = LevelRecords.starsFor(this.par, moves, this.usedHint);
      if (this.freePlay || this.painted || this.painting || this.onCube != null || this.complete && this.solvedMillis == 0L) {
         this.view.strip(null, 0, 0, -1, false, false);
      } else if (this.replayAt >= 0) {
         boolean loop = this.replayAt > 0 && this.replayLoops[this.replayAt - 1];
         this.view.strip(loop ? "Loop" : "Replay", this.par, this.replayAt, stars, false, false);
      } else if (this.playback != null && !this.complete) {
         this.view.strip("Watch the mix", this.par, this.history.depth(), -1, false, false);
      } else if (this.complete) {
         boolean next = this.level < LevelRecords.LEVELS && this.level < this.records.unlocked();
         this.view.strip(next ? "Next: level " + (this.level + 1) : "Solved", this.par, moves, stars, next, this.replayable());
      } else {
         this.view.strip(this.friend != null ? "Beat " + this.friend.moves : "Your turn", this.par, moves, stars, false, false);
      }
   }

   // ---- Teach me ----

   /** T: turns Teach me on or off. */
   final void toggleCoach() {
      this.stopPaint(true);
      this.closeTimer();
      if (this.patterning && !this.coaching) {
         // One card at a time.
         this.togglePatterns();
      }
      this.coaching = !this.coaching;
      this.teachButton.setText(this.coaching ? "Stop teaching" : "Teach me");
      this.coachPanel.setVisible(this.coaching);
      this.helpLabel.setVisible(!this.coaching);
      this.messageLabel.setVisible(!this.coaching);
      this.coachSteps = null;
      if (this.coaching) {
         this.coachShow();
      } else {
         this.clearHint();
      }
      this.panel.repaint();
   }

   /**
    * A click on a step of the Teach me card (or 1 to 7 while it is up): a new scramble with the steps before that one
    * already made, so that step can be practiced alone, again and again.
    */
   private void practice(int stage) {
      if (!this.coaching || stage < 0 || stage >= Coach.STAGES.length) {
         return;
      }
      this.stopAll();
      this.endPatternRun();
      this.freePlay = true;
      this.resetRun();
      this.setColors(Coach.practice(stage, this.random));
      this.history.restart();
      // No recorded way back, as for a painted cube: Hint and Solve take the coach's way.
      this.painted = true;
      this.practiceStage = stage;
      this.practiceDone = false;
      this.message("Practice step " + (stage + 1) + ":<br>" + Coach.STAGES[stage] + ".");
      this.coachAgain();
      this.updateStatus();
   }

   /** The cube changed in a way the coach did not ask for: work the steps out again and show them. */
   private void coachAgain() {
      this.coachSteps = null;
      if (this.coaching) {
         this.coachShow();
      }
   }

   /** After a move: on to the next turn if it was the one asked for, otherwise a new plan from where the cube is. */
   private void coachAfterMove() {
      if (this.coachSteps != null && !this.coachSteps.isEmpty()
            && this.lastTurn == this.coachSteps.get(this.coachStep).turns.get(this.coachTurn)) {
         if (++this.coachTurn == this.coachSteps.get(this.coachStep).turns.size()) {
            this.coachTurn = 0;
            if (++this.coachStep == this.coachSteps.size()) {
               this.coachSteps = null;
            }
         }
      } else {
         this.coachSteps = null;
      }
      this.coachShow();
   }

   /** Shows the coach card for where the cube is, and the next turn on the cube (ringed square, arrow, green key). */
   private void coachShow() {
      if (!this.coaching) {
         return;
      }
      if (this.busy()) {
         this.clearHint();
         this.coachPanel.show(-1, this.complete ? "Watch it solved" : "Watch the mix", this.complete
               ? "Solve is turning the cube back. Then Mix (or Retry) and solve one yourself, a layer at a time."
               : "Then I will show you how to solve it the way people learn to: one layer at a time, starting with a"
                     + " white cross.", "");
         return;
      }
      if (this.coachSteps == null) {
         this.coachSteps = this.plan();
         this.coachStep = 0;
         this.coachTurn = 0;
         int back = this.history.depth();
         if (this.coachSteps != null && back > 0 && !this.painted && back < Coach.turns(this.coachSteps).size()) {
            // A short mix (a level): turning it back is far quicker than the whole method.
            this.coachSteps = null;
            this.coachBack(back);
            return;
         }
      }
      if (this.coachSteps == null) {
         this.clearHint();
         this.coachPanel.show(-1, "Teach me", "I cannot work this cube out. Mix it or Retry (R).", "");
         return;
      }
      if (this.practiceStage >= 0 && !this.practiceDone
            && (this.coachSteps.isEmpty() || this.coachSteps.get(this.coachStep).stage > this.practiceStage)) {
         this.practiceDone = true;
         this.clearHint();
         int stage = this.practiceStage;
         String again = this.phone ? "Tap " + (stage + 1) + " above" : "Press " + (stage + 1) + " (or click it above)";
         this.coachPanel.show(stage + 1, "Step " + (stage + 1) + " done!", Coach.STAGES[stage] + " in "
               + count(this.userMoves.size()) + ". " + again + " for a new cube at this step, to make it again"
               + (stage < 6 ? ", or " + (stage + 2) + " to practice the next one." : "."), this.coachSteps.isEmpty()
               ? "That was the last step: the cube is solved." : "Hint (H) or any turn carries on teaching from here.");
         this.updateStatus();
         return;
      }
      if (this.coachSteps.isEmpty()) {
         this.clearHint();
         int moves = this.userMoves.size();
         this.coachPanel.show(7, "Solved!", moves > 0 && this.solvedMillis != 0L
               ? "Solved in " + moves + (moves == 1 ? " move" : " moves") + ". That is the whole method: a white cross,"
                     + " the white corners, the middle layer, then the yellow layer in four steps."
               : "A solved cube. Mix it (or Retry) and I will take you through solving it, one layer at a time, or pick a"
                     + " step above to practice it alone.",
               this.freePlay ? "Mix for another go." : "Retry (R) or Next (N) for another go.");
         return;
      }
      Coach.Step step = this.coachSteps.get(this.coachStep);
      if (step != this.coachShown) {
         // Once per step, so looking around between its turns is left alone.
         this.coachShown = step;
         this.view.stand(step.up, step.front);
      }
      int id = step.turns.get(this.coachTurn);
      String[] move = this.appMove(id);
      if (!this.complete) {
         this.usedHint = true;
      }
      this.pointAt(move);
      List<String> colors = new ArrayList<>();
      List<Boolean> clockwise = new ArrayList<>();
      for (int turn : step.turns) {
         colors.add(this.centerColor(Coach.faceOf(turn)));
         clockwise.add(Coach.clockwise(turn));
      }
      String how = this.how(move);
      this.coachPanel.step(step.stage, step.text, colors, clockwise, this.coachTurn, "Turn " + (this.coachTurn + 1)
            + " of " + step.turns.size() + ": " + this.centerColor(Coach.faceOf(id))
            + (Coach.clockwise(id) ? " clockwise" : " back (counterclockwise)") + ". " + how);
      this.updateStatus();
   }

   /** Teach me on a short mix: the way back along the moves made, one turn at a time. */
   private void coachBack(int back) {
      String[] move = this.history.hint();
      if (!this.complete) {
         this.usedHint = true;
      }
      this.pointAt(move);
      this.coachPanel.show(-1, "Turn the mix back", "This cube is only " + back + (back == 1 ? " turn" : " turns")
            + " from solved, so the quickest way is to undo the mix, one turn at a time. To learn the whole method,"
            + " Mix it (any number of moves) with Teach me on, or pick a step above to practice it alone.", this.how(move));
      this.updateStatus();
   }

   /** The coach's steps from the cube as it is, or null if it cannot solve it (it always should). */
   private List<Coach.Step> plan() {
      String[] colors = new String[54];
      Face[] faces = this.cube.faces();
      for (int s = 0; s < 54; s++) {
         colors[s] = faces[s / 9].stickers[s % 9];
      }
      try {
         return Coach.plan(colors);
      } catch (RuntimeException e) {
         System.out.println("Teach me: " + e.getMessage());
         return null;
      }
   }

   /** The coach's turns, when they are fewer than the way back along the moves made (a long Mix); else null. */
   private List<Integer> shorterThanHistory() {
      if (this.history.depth() <= 20 && !this.painted) {
         return null;
      }
      List<Coach.Step> steps = this.plan();
      List<Integer> turns = steps == null ? null : Coach.turns(steps);
      // A painted cube's recorded path leads back to how it was painted, not to solved: always the coach's way.
      return turns != null && !turns.isEmpty() && (this.painted || turns.size() < this.history.depth()) ? turns : null;
   }

   /** The color of the center facing that way. */
   private String centerColor(int[] normal) {
      int s = CubeGeometry.stickerAt(normal, normal);
      return this.cube.faces()[s / 9].stickers[s % 9];
   }

   /** A layer turn as a W/A/S/D move {face, key, square}: on the square that faces the viewer most squarely. */
   private String[] appMove(int turnId) {
      String[] best = null;
      double bestScore = -10;
      for (int face = 0; face < 6; face++) {
         for (int cubie = 1; cubie <= 9; cubie++) {
            for (String key : CubeGeometry.KEYS) {
               CubeGeometry.Turn turn = CubeGeometry.turnOf(CubeGeometry.FACE_COLORS[face], key, cubie);
               if (turn != null && turn.id() == turnId) {
                  // The middle square of an edge shows the arrow best.
                  double score = this.view.facingOf(face * 9 + cubie - 1) + (cubie % 2 == 0 ? 0.1 : 0);
                  if (score > bestScore) {
                     bestScore = score;
                     best = new String[]{CubeGeometry.FACE_COLORS[face], key, String.valueOf(cubie)};
                  }
               }
            }
         }
      }
      return best;
   }

   // ---- Patterns ----

   /** What the card says before Show me or Make it. */
   private String patternStart() {
      int number = Patterns.ALL.indexOf(this.pattern) + 1;
      return "Show me (or " + number + " again) makes it on a solved cube while you watch. Make it (M): you turn it,"
            + " one turn at a time.";
   }

   /** G: the Patterns card in place of the message and help (closing Teach me), or back. */
   final void togglePatterns() {
      this.view.demo(null, 0, null);
      this.stopPaint(true);
      this.closeTimer();
      if (this.coaching && !this.patterning) {
         this.toggleCoach();
      }
      if (this.patterning) {
         this.stopPatternRun();
      }
      this.patterning = !this.patterning;
      this.patternButton.setText(this.patterning ? "Close patterns" : "Patterns");
      this.patternPanel.setVisible(this.patterning);
      this.helpLabel.setVisible(!this.patterning);
      this.messageLabel.setVisible(!this.patterning);
      this.pattern = null;
      this.patternPanel.list(this.records.patternsMade());
      this.panel.repaint();
   }

   /** A click on the Patterns card: a pattern in the list, back to the list, Show me (or Stop) or Make it. */
   private void patternClick(int action) {
      if (action >= 0) {
         this.pickPattern(action);
      } else if (action == PatternPanel.BACK) {
         this.stopPatternRun();
         this.pattern = null;
         this.patternPanel.list(this.records.patternsMade());
      } else if (action == PatternPanel.SHOW) {
         if (this.showAt >= 0 || this.making) {
            this.stopPatternRun();
         } else {
            this.showPattern();
         }
      } else if (action == PatternPanel.MAKE) {
         this.makePattern();
      }
   }

   /** 1 to 7: that pattern's card (opening the Patterns card first); with Teach me up, practice that step. */
   final void pickPattern(int index) {
      if (this.painting) {
         this.paintClick(index < 6 ? index : ClickCard.NO_ACTION);
         return;
      }
      if (this.coaching) {
         this.practice(index);
         return;
      }
      if (index < 0 || index >= Patterns.ALL.size() || this.scrambler != null) {
         return;
      }
      if (!this.patterning) {
         this.togglePatterns();
      }
      if (this.pattern == Patterns.ALL.get(index)) {
         // The same number again: Show me (or stop it).
         this.patternClick(PatternPanel.SHOW);
         return;
      }
      this.stopPatternRun();
      this.pattern = Patterns.ALL.get(index);
      this.patternStatus = this.patternStart();
      this.patternCard();
   }

   /** M: Make it, on the pattern whose card is up. */
   final void patternKey(char key) {
      if (this.patterning && this.pattern != null && key == 'm') {
         this.makePattern();
      } else if (this.patterning && this.pattern != null && key == '\b') {
         this.patternClick(PatternPanel.BACK);
      }
   }

   /** Shows the card of the pattern picked: its turns as chips, the next ringed while Show me or Make it runs. */
   private void patternCard() {
      if (this.pattern == null) {
         return;
      }
      List<String> colors = new ArrayList<>();
      List<Boolean> clockwise = new ArrayList<>();
      for (int turn : this.pattern.turns) {
         colors.add(this.centerColor(Coach.faceOf(turn)));
         clockwise.add(Coach.clockwise(turn));
      }
      int now = this.showAt >= 0 ? this.showAt : this.making ? this.patternDone : -1;
      this.patternPanel.card(this.pattern, this.records.patternsMade(), colors, clockwise, now, this.patternStatus,
            this.showAt >= 0, this.making);
   }

   /** A solved cube, out of any level, for the pattern on the card. */
   private void startPatternRun() {
      this.stopAll();
      this.freePlay = true;
      this.resetRun();
      this.cube.reset();
      this.history.restart();
      this.onCube = this.pattern;
      this.making = false;
      this.showAt = -1;
      this.coachSteps = null;
   }

   /** Show me: plays the pattern's turns on a solved cube, then turns the whole cube round to show it off. */
   private void showPattern() {
      if (this.scrambler != null || this.pattern == null) {
         return;
      }
      this.startPatternRun();
      this.showAt = 0;
      this.patternStatus = "Watch: " + this.pattern.turns.size() + " turns from a solved cube...";
      this.playback = new Timer(380, event -> {
         if (this.showAt < this.pattern.turns.size()) {
            String[] move = this.appMove(this.pattern.turns.get(this.showAt++));
            Scrambler.apply(this.history, move);
            this.markSquare(move[0], Integer.parseInt(move[2]));
            this.cube.refresh();
            this.patternCard();
            return;
         }
         this.stopPlayback();
         this.showAt = -1;
         this.markSquare(null, 0);
         this.patternStatus = "That is " + this.pattern.name + ". Now Make it yourself, or Solve to turn it back.";
         this.view.spin();
         this.patternCard();
         this.updateStatus();
      });
      this.playback.start();
      this.patternCard();
      this.updateStatus();
   }

   /** Make it: from a solved cube, the player makes each of the pattern's turns, shown on the cube as for a hint. */
   private void makePattern() {
      if (this.scrambler != null || this.pattern == null) {
         return;
      }
      this.startPatternRun();
      this.making = true;
      this.patternPath.clear();
      int[] stickers = Patterns.solved();
      this.patternPath.add(stickers);
      for (int turn : this.pattern.turns) {
         stickers = Patterns.apply(stickers, Arrays.asList(turn));
         this.patternPath.add(stickers);
      }
      this.patternDone = 0;
      this.offTurns.clear();
      this.patternGuide();
      this.updateStatus();
   }

   /** After a move while making a pattern: how far along it the cube is now, or the turn to take back. */
   private void patternAfterMove() {
      int[] now = this.stickers();
      int along = -1;
      for (int k = this.patternPath.size() - 1; k >= 0 && along < 0; k--) {
         along = Arrays.equals(this.patternPath.get(k), now) ? k : -1;
      }
      if (along >= 0) {
         this.patternDone = along;
         this.offTurns.clear();
      } else if (this.lastTurn >= 0) {
         this.offTurns.add(this.lastTurn);
      } else if (!this.offTurns.isEmpty()) {
         // Undo took back the last turn off the pattern.
         this.offTurns.remove(this.offTurns.size() - 1);
      }
      this.patternGuide();
   }

   /** Points at the next turn of the pattern (or the one that takes a wrong turn back), or celebrates it made. */
   private void patternGuide() {
      if (this.patternDone == this.pattern.turns.size()) {
         this.making = false;
         this.clearHint();
         this.markSquare(null, 0);
         boolean first = !this.records.patternsMade().contains(this.pattern.key);
         this.records.madePattern(this.pattern.key);
         int moves = this.userMoves.size();
         this.patternStatus = "Made it! " + this.pattern.name + " in " + moves + (moves == 1 ? " turn." : " turns.")
               + (first ? " " + this.records.patternsMade().size() + " of " + Patterns.ALL.size() + " made." : "");
         this.view.spin();
         this.patternCard();
         this.updateStatus();
         return;
      }
      boolean off = !this.offTurns.isEmpty();
      int id = off ? Patterns.inverse(this.offTurns.get(this.offTurns.size() - 1)) : this.pattern.turns.get(this.patternDone);
      String[] move = this.appMove(id);
      this.pointAt(move);
      String how = this.how(move);
      this.patternStatus = off ? this.say("That turn is not in the pattern: turn it back (or Undo, Z). ") + how
            : "Turn " + (this.patternDone + 1) + " of " + this.pattern.turns.size() + ": " + this.turnWords(id) + ". " + how;
      this.patternCard();
   }

   /** A quarter turn in words: "red clockwise", or "the middle layer" for one that turns no face. */
   private String turnWords(int id) {
      if (id % 6 / 2 == 1) {
         return "the middle layer";
      }
      return this.centerColor(Coach.faceOf(id)) + (Coach.clockwise(id) ? " clockwise" : " back (counterclockwise)");
   }

   /** Stops Show me or Make it, leaving the cube as it is. */
   private void stopPatternRun() {
      if (this.showAt >= 0) {
         this.stopPlayback();
      }
      boolean running = this.showAt >= 0 || this.making;
      this.showAt = -1;
      this.making = false;
      if (running) {
         this.clearHint();
         this.markSquare(null, 0);
         this.patternStatus = this.patternStart();
         this.patternCard();
         this.updateStatus();
      }
   }

   /** A level, Mix or Solve takes the cube: no pattern run any more. */
   private void endPatternRun() {
      this.stopPatternRun();
      this.onCube = null;
   }

   /** The face index of every sticker's color, as {@link Patterns} counts them. */
   private int[] stickers() {
      int[] state = new int[54];
      Face[] faces = this.cube.faces();
      for (int s = 0; s < 54; s++) {
         state[s] = CubeGeometry.faceIndex(faces[s / 9].stickers[s % 9]);
      }
      return state;
   }

   // ---- My cube ----

   /** C: paint the cube to match a real one (or Cancel). */
   final void togglePaint() {
      this.view.demo(null, 0, null);
      if (this.painting) {
         this.stopPaint(true);
         this.updateStatus();
         return;
      }
      if (this.busy()) {
         return;
      }
      if (this.coaching) {
         this.toggleCoach();
      }
      if (this.patterning) {
         this.togglePatterns();
      }
      this.closeTimer();
      this.endPatternRun();
      this.clock.stop();
      this.resetRun();
      Face[] faces = this.cube.faces();
      for (int s = 0; s < 54; s++) {
         this.beforePaint[s] = faces[s / 9].stickers[s % 9];
         // Centers home too: a middle-layer turn may have carried them off.
         faces[s / 9].stickers[s % 9] = s % 9 == 4 ? CubeGeometry.FACE_COLORS[s / 9] : RealCube.NONE;
      }
      this.painting = true;
      this.brush = 0;
      this.paintStatus = "Every square but the centers starts gray.";
      this.paintWrong = false;
      this.paintButton.setText("Cancel");
      this.paintPanel.setVisible(true);
      this.helpLabel.setVisible(false);
      this.messageLabel.setVisible(false);
      this.paintChanged();
      this.updateStatus();
      this.panel.repaint();
   }

   /** Closes My cube, putting the stickers from before painting back when {@code restore}. */
   private void stopPaint(boolean restore) {
      if (!this.painting) {
         return;
      }
      this.painting = false;
      if (restore) {
         this.setColors(this.beforePaint);
      }
      this.paintButton.setText("My cube");
      this.paintPanel.setVisible(false);
      this.helpLabel.setVisible(true);
      this.messageLabel.setVisible(true);
      this.panel.repaint();
   }

   /** A click on the My cube card: a color to paint with, Cancel or Teach me. */
   private void paintClick(int action) {
      if (action >= 0 && action < 6) {
         this.brush = action;
         this.paintCard();
      } else if (action == PaintPanel.CANCEL) {
         this.togglePaint();
      } else if (action == PaintPanel.DONE) {
         this.finishPaint();
      }
   }

   /** A click on a square while painting: it takes the color picked (a center keeps its own). */
   private void paintSquare(String faceColor, int cubie) {
      Face face = this.cube.face(faceColor);
      if (face == null || cubie < 1 || cubie > 9) {
         return;
      }
      if (cubie == 5) {
         this.paintStatus = "The centers stay as they are: they tell the faces apart.";
         this.paintWrong = false;
         this.paintCard();
         return;
      }
      face.stickers[cubie - 1] = CubeGeometry.FACE_COLORS[this.brush];
      String problem = RealCube.problem(this.paintColors());
      boolean gray = problem != null && problem.contains("still gray");
      this.paintStatus = problem == null ? "That is a real cube. Teach me shows you how to solve it." : problem;
      this.paintWrong = problem != null && !gray;
      this.paintChanged();
   }

   /** Teach me on the card: if the painting is a real cube, it becomes the cube, and Teach me starts on it. */
   private void finishPaint() {
      String problem = RealCube.problem(this.paintColors());
      if (problem != null) {
         this.paintStatus = problem;
         this.paintWrong = true;
         this.paintCard();
         return;
      }
      this.stopPaint(false);
      this.freePlay = true;
      this.history.restart();
      this.painted = !this.cube.isSolved();
      this.practiceStage = -1;
      this.message(this.painted ? "Your cube. Make each<br>turn on it too, and<br>it will be solved." : "Your cube is solved<br>already.");
      if (!this.coaching) {
         this.toggleCoach();
      }
      this.updateStatus();
   }

   private void paintChanged() {
      this.cube.refresh();
      this.view.reset();
      this.paintCard();
   }

   private void paintCard() {
      this.paintPanel.show(this.paintColors(), this.brush, this.paintStatus, this.paintWrong, !this.view.isVisible());
   }

   private String[] paintColors() {
      String[] colors = new String[54];
      Face[] faces = this.cube.faces();
      for (int s = 0; s < 54; s++) {
         colors[s] = faces[s / 9].stickers[s % 9];
      }
      return colors;
   }

   // ---- Timer ----

   /** K: the Timer card for timing solves of a real cube (closing the other cards), or back. */
   final void toggleTimer() {
      this.view.demo(null, 0, null);
      if (this.timing) {
         this.closeTimer();
         return;
      }
      if (this.coaching) {
         this.toggleCoach();
      }
      if (this.patterning) {
         this.togglePatterns();
      }
      this.stopPaint(true);
      this.timing = true;
      this.timerPanel.setVisible(true);
      this.helpLabel.setVisible(false);
      this.messageLabel.setVisible(false);
      this.newScramble();
      // Off the Timer button: in the browser Space on a focused button presses it natively, past the key dispatcher.
      this.timerPanel.requestFocusInWindow();
      this.panel.repaint();
   }

   private void closeTimer() {
      if (!this.timing) {
         return;
      }
      this.timing = false;
      this.solveTimer.cancel();
      this.timerTick.stop();
      this.timerPanel.setVisible(false);
      this.helpLabel.setVisible(true);
      this.messageLabel.setVisible(true);
      this.panel.repaint();
   }

   /** A new scramble, made on a solved cube on screen so it can be checked against the real one (and solved here). */
   private void newScramble() {
      this.stopAll();
      this.endPatternRun();
      this.freePlay = true;
      this.resetRun();
      this.cube.reset();
      this.history.restart();
      this.view.reset();
      this.scramble = SolveTimer.scramble(this.random);
      for (int turn : Patterns.parse(this.scramble)) {
         Scrambler.apply(this.history, this.appMove(turn));
      }
      this.cube.refresh();
      this.message("Scrambled. Solve it<br>on your real cube, or<br>here any way you like.");
      this.coachSteps = null;
      this.updateStatus();
      this.timerCard();
   }

   /**
    * Space while the Timer card is up (outside the Mix fields): held then let go starts the solve, pressed stops
    * it, and while a solve runs any key stops it. Returns true when the key was the timer's.
    */
   final boolean timerKey(int id, int keyCode) {
      boolean space = keyCode == KeyEvent.VK_SPACE;
      boolean running = this.solveTimer.state() == SolveTimer.State.RUNNING;
      if (!this.timing || !space && !(running && id == KeyEvent.KEY_PRESSED)) {
         return false;
      }
      if (id == KeyEvent.KEY_PRESSED) {
         this.timerPress();
         if (!space) {
            // Its release is not the timer's: let go now so the next Space counts.
            this.solveTimer.release(System.currentTimeMillis());
         }
      } else if (id == KeyEvent.KEY_RELEASED) {
         this.solveTimer.release(System.currentTimeMillis());
         this.timerCard();
      }
      return true;
   }

   private void timerPress() {
      if (this.solveTimer.press(System.currentTimeMillis())) {
         this.records.addTime(this.solveTimer.last());
         this.newScramble();
         return;
      }
      this.timerCard();
   }

   /** A click on the Timer card: the pad (held and let go like Space), New scramble or Delete last. */
   private void timerClick(int action) {
      if (this.solveTimer.state() == SolveTimer.State.RUNNING && action != TimerPanel.LET_GO) {
         // A tap anywhere on the card stops the solve.
         this.timerPress();
      } else if (action == TimerPanel.PAD) {
         this.timerPress();
      } else if (action == TimerPanel.LET_GO) {
         this.solveTimer.release(System.currentTimeMillis());
         this.timerCard();
      } else if (action == TimerPanel.NEW) {
         this.newScramble();
      } else if (action == TimerPanel.DROP) {
         this.records.dropLastTime();
         this.solveTimer.forgetLast();
         this.timerCard();
      }
   }

   /** A phone's big timer pad: all of the controls' room, under the cube upright or beside it on its side. */
   private Rectangle padBounds() {
      return this.controlsLeft > 0 ? new Rectangle(this.controlsLeft, 0, this.frameWidth - this.controlsLeft, this.viewHeight)
            : new Rectangle(0, this.controlsTop, this.frameWidth, CONTROLS_HEIGHT);
   }

   /** Repaints the Timer card, ticking while the time is held or running. */
   private void timerCard() {
      this.timerPanel.show(this.scramble, this.solveTimer, this.records.times());
      this.timerPanel.setBounds(this.timerPanel.big() ? this.padBounds() : this.timerCardBounds);
      if (this.timing && this.solveTimer.state() != SolveTimer.State.IDLE) {
         this.timerTick.start();
      } else {
         this.timerTick.stop();
      }
   }

   /** The level keys: Z undo, H hint, R retry, N next, P previous. */
   final void levelKey(char key) {
      switch (key) {
         case 'z': this.undo(); break;
         case 'h': this.showHint(); break;
         case 'r': this.retry(); break;
         case 'n': if (this.nextButton.isEnabled()) { this.startLevel(this.level + 1); } break;
         case 'p': if (this.prevButton.isEnabled()) { this.startLevel(this.level - 1); } break;
         case 'e': this.replay(); break;
         case 'f': this.send(); break;
         default: break;
      }
   }

   private void retry() {
      if (this.scrambler == null && this.friend != null && !this.freePlay) {
         this.startFriend(this.friend);
      } else if (this.scrambler == null) {
         this.startLevel(this.level);
      }
   }

   @Override
   public final void actionPerformed(ActionEvent event) {
      Object source = event.getSource();
      for (int index = 0; index < this.moveButtons.length; index++) {
         if (source == this.moveButtons[index]) {
            this.applyUserMove(this.moveButtons[index].getText());
         }
      }
      if (source == this.viewButton) {
         this.toggleView();
      } else if (source == this.shapesBox) {
         // The box has already flipped itself.
         this.showShapes(this.shapesBox.isSelected());
      } else if (source == this.teachButton) {
         this.toggleCoach();
      } else if (source == this.patternButton) {
         this.togglePatterns();
      } else if (source == this.paintButton) {
         this.togglePaint();
      } else if (source == this.timerButton) {
         this.toggleTimer();
      } else if (source == this.undoButton) {
         this.levelKey('z');
      } else if (source == this.hintButton) {
         this.levelKey('h');
      } else if (source == this.retryButton) {
         this.levelKey('r');
      } else if (source == this.nextButton) {
         this.levelKey('n');
      } else if (source == this.prevButton) {
         this.levelKey('p');
      } else if (source == this.solveButton) {
         this.solveForPlayer();
      }

      if (source == this.mixButton && !this.busy()) {
         int moves;
         double seconds;
         try {
            moves = Integer.parseInt(this.mixFields[0].getText().trim());
            seconds = Double.parseDouble(this.mixFields[1].getText().trim());
         } catch (NumberFormatException e) {
            this.setTitle("Rubik's Cube: Moves and Secs must be numbers");
            return;
         }
         this.stopAll();
         this.closeTimer();
         this.endPatternRun();
         this.freePlay = true;
         this.resetRun();
         this.message("Mixing...");
         this.scrambler = new Scrambler(Math.max(0, moves), seconds, this.history, this.cube, () -> {
            this.scrambler = null;
            this.message(this.cube.isSolved() ? "Still solved: mix more." : "Mixed. Solve it any<br>way you like, or<br>Teach me (T) how.");
            this.updateStatus();
            this.coachAgain();
         });
         this.setTitle("Rubik's Cube: mixing...");
         this.updateStatus();
         this.scrambler.start();
         this.coachAgain();
      }
   }
}
