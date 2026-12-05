package audiobibledownloader;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/**
 * The reader: an open book on a leather desk. Chapters are set as pages (two side by side when the window is wide
 * enough), and turning past the last page opens the next chapter. A contents view shows which chapters have been
 * read, a plans view follows a reading plan day by day on a calendar, and a save view writes chapters to web pages
 * as the original app did.
 */
public class ReaderPanel extends JPanel implements DownloadManager.Progress {
   private static final long serialVersionUID = 1L;

   // The palette, set by palette(): ink on cream paper by day; by night (D) cream on dark paper, as under a lamp.
   private static Color LEATHER;
   private static Color LEATHER_LIGHT;
   private static Color PAPER;
   static Color PAPER_EDGE;
   /** The darker stripes of the page edges under the book. */
   private static Color EDGE_SHADE;
   /** The gilt page edges of the blocks under the pages, in two stripes. */
   private static Color GILT;
   private static Color GILT_SHADE;
   /** The shadow toward the fold between two pages. */
   private static Color SPINE;
   static Color INK;
   static Color RUBRIC;
   /** Text and marks on a red (or muted) fill. */
   static Color ON_RUBRIC;
   static Color MUTED;
   private static Color MARK;
   static Color HOVER;
   /** A picked row or plan. */
   static Color PICKED;
   /** By heart's stage chips and Show word. */
   static Color CHIP;
   /** By heart's slips. */
   static Color SLIP;
   /** The second translation's words when both share one page. */
   private static Color ALT_INK;
   /** A plan's calendar day that passed unread: its fill, its outline and its number. */
   private static Color MISSED_FILL;
   private static Color MISSED_LINE;
   private static Color MISSED_INK;
   private static final Color BUTTON = new Color(0x4a3828);
   private static final Color BUTTON_HOVER = new Color(0x654b34);
   private static final Color BUTTON_TEXT = new Color(0xf3e7cf);
   static final Color GOLD = new Color(0xd8b45e);
   /** A thumb index tab's label on its gold fill, by day and by night. */
   private static final Color TAB_INK_OVER = new Color(0x2b2118);
   private static final Font TAB = new Font("SansSerif", Font.BOLD, 9);

   static {
      palette(false);
   }

   /** Day pages, or night pages: the same book with its paper dark and its ink light. */
   static void palette(boolean night) {
      LEATHER = new Color(night ? 0x17110c : 0x2f2219);
      LEATHER_LIGHT = new Color(night ? 0x2a1f17 : 0x3d2c20);
      PAPER = new Color(night ? 0x241d16 : 0xfbf5e6);
      PAPER_EDGE = new Color(night ? 0x3b3127 : 0xe3d5b5);
      EDGE_SHADE = new Color(night ? 0x2c241c : 0xcdbd98);
      GILT = new Color(night ? 0x5e4b2a : 0xdcbc6c);
      GILT_SHADE = new Color(night ? 0x4a3b22 : 0xb8954a);
      SPINE = night ? new Color(0, 0, 0) : new Color(120, 90, 50);
      INK = new Color(night ? 0xe9dcc3 : 0x2b2118);
      RUBRIC = new Color(night ? 0xe07a6c : 0x9e2a2b);
      ON_RUBRIC = night ? PAPER : Color.WHITE;
      MUTED = new Color(night ? 0xa39178 : 0x8a7a66);
      MARK = new Color(night ? 0x5c4a1e : 0xf6dc7c);
      HOVER = new Color(night ? 0x352b20 : 0xefe4c6);
      PICKED = new Color(night ? 0x3d3224 : 0xf3e6c4);
      CHIP = new Color(night ? 0x2e261d : 0xf1e8d2);
      SLIP = new Color(night ? 0xf0705e : 0xc0392b);
      ALT_INK = new Color(night ? 0xc7b597 : 0x5e4a36);
      MISSED_FILL = new Color(night ? 0x4d2b26 : 0xe7b9a9);
      MISSED_LINE = new Color(night ? 0x8c4b43 : 0xc98f80);
      MISSED_INK = new Color(night ? 0xd98a7e : 0xb0645a);
   }
   static final Font UI = new Font("SansSerif", Font.BOLD, 13);
   private static final Font UI_SMALL = new Font("SansSerif", Font.PLAIN, 11);
   static final Font HEAD = new Font("SansSerif", Font.BOLD, 10);
   private static final int BAR = 56;
   /** Below this width the book shows one page at a time. */
   private static final int TWO_PAGE_WIDTH = 700;
   /** A screen narrower than this, held upright, is a phone: the reader takes all of it. */
   static final int PHONE_WIDTH = 600;
   /** A single page whose text is at least this tall has room for a second row under the contents. */
   private static final int ROOMY_HEIGHT = 440;
   private static final int GLOW_MS = 2400;
   /** A verse a friend sent glows longer, so it is found on a page opened for the first time. */
   private static final int FRIEND_GLOW_MS = 8000;
   /** How far a dragged page must be turned to go over when let go. */
   static final double TURN_OVER = 0.2;
   /** The leather either side of the book, where the thumb index's tabs stand out from the page edges. */
   private static final int EDGE = 32;
   /** How far a thumb index tab stands out from the page edge, and the least height of one. */
   private static final int TAB_W = 24;
   static final int TAB_H = 22;

   private enum View { READ, BOOKS, CHAPTERS, SAVE, PLAN, LEARN }

   /** A clickable area found while painting. */
   private static final class Hit {
      final Rectangle area;
      final Runnable action;
      /** The verse a word belongs to, or 0. */
      final int verse;

      Hit(Rectangle area, Runnable action, int verse) {
         this.area = area;
         this.action = action;
         this.verse = verse;
      }
   }

   private final Shelf shelf;
   private final List<Hit> hits = new ArrayList<>();
   private View view = View.READ;
   /** The book shown in the chapters and save views. */
   private int pickedBook;

   private Chapter chapter;
   /** The open chapter in the second translation when two are side by side, or null. */
   private Chapter other;
   private String loadError;
   /** Bumped on every request, so a slow answer for a chapter no longer wanted is dropped. */
   private int request;
   /** Open the chapter at its last pages (turning back from the next chapter). */
   private boolean landAtEnd;
   private List<Layout.Page> pages;
   private String pagesKey = "";
   /** The first page shown. */
   private int spread;

   private int mouseX = -1;
   private int mouseY = -1;
   private int hoverVerse;
   private String flash;
   private final Timer flashTimer;

   /** The plan shown in the plans view. */
   private int pickedPlan;
   /** A button waiting for a second click ("stop", or "start:" and a plan id), or null. */
   private String confirm;

   private int saveFrom = 1;
   private int saveTo = 1;
   private boolean saveOneFile = true;
   private boolean saveNumbers = true;
   private boolean saving;
   private int savePercent = 100;
   private String saveStatus = "";

   private final LearnView learn;
   /** The verse just highlighted in the open chapter and not being learned, so L can start learning it; 0 for none. */
   private int justMarked;

   /** Go to (G): the passage being typed, or null while closed. */
   private StringBuilder goTo;
   private int goPick;
   /** The first of Go to's click areas in {@link #hits}. */
   private int goHitsFrom;
   /** Set by the first real key press: until then Go to brings its own keypad, as a phone raises no keyboard. */
   private boolean keyboard;
   /** Places left by Go to, newest first, to go back to. */
   private final List<Passage> goneFrom = new ArrayList<>();
   /** The verse Go to landed on, glowing while its page first shows; 0 for none. */
   private int foundVerse;
   private long foundAt;
   private int glowMs = GLOW_MS;
   /** The page's address in the browser, for SEND's links; null on the desktop, which has no link to make. */
   private String page;
   /** The verse last highlighted in the open chapter, which SEND sends; 0 for none (then the page's first verse). */
   private int picked;
   /** Where SEND's words go: the clipboard (the browser's, in the browser). */
   java.util.function.Consumer<String> copy = text -> Toolkit.getDefaultToolkit().getSystemClipboard()
         .setContents(new java.awt.datatransfer.StringSelection(text), null);
   private final Timer glowTimer;
   private final PageTurn pageTurn = new PageTurn(this);
   /** Where a press on the open book began (it clicks on release unless it drags), or null. */
   private java.awt.Point pressedAt;
   /** The page being dragged over: forward or back, and how far (0 to 1); NaN when none is. */
   private boolean dragForward;
   private double dragged = Double.NaN;
   /** While a dragged page is not yet let go over, the place it turned to is not saved or counted as read. */
   private boolean trying;
   /** The pen (W): a press on the page writes instead of turning it or highlighting a verse. */
   private boolean pen;
   private int penKind;
   /** The stroke being drawn, as panel x, y pairs, or null. */
   private int[] drawing;
   private int drawn;
   /** The words on the open pages a stroke can belong to, as {verse, word, x, top, the page's left and right text edges}, found while painting. */
   private final List<int[]> anchors = new ArrayList<>();
   /** Read on (O): a gold band moves down the lines at the reader's pace and the page turns by itself. */
   private boolean readingOn;
   /** The band's line among {@link Layout#readingLines} of the open pages. */
   private int readLine;
   /** The open pages the band is on (their setting and first page); another resets the band to the top. */
   private String readKey = "";
   private final Timer readTimer;

   public ReaderPanel(Shelf shelf) {
      this.shelf = shelf;
      this.pickedBook = shelf.book;
      palette(shelf.night);
      this.setPreferredSize(new Dimension(900, 600));
      this.setFocusable(true);
      this.flashTimer = new Timer(2600, e -> {
         this.flash = null;
         this.repaint();
      });
      this.flashTimer.setRepeats(false);
      this.glowTimer = new Timer(40, e -> {
         if (System.currentTimeMillis() - this.foundAt > this.glowMs) {
            this.foundVerse = 0;
            ((Timer) e.getSource()).stop();
         }
         this.repaint();
      });
      this.learn = new LearnView(this, shelf);
      this.readTimer = new Timer(1000, e -> this.advance());
      this.readTimer.setRepeats(false);

      MouseAdapter mouse = new MouseAdapter() {
         @Override
         public void mousePressed(MouseEvent e) {
            ReaderPanel.this.requestFocusInWindow();
            ReaderPanel.this.press(e.getX(), e.getY());
         }

         @Override
         public void mouseDragged(MouseEvent e) {
            ReaderPanel.this.drag(e.getX(), e.getY());
            if (Double.isNaN(ReaderPanel.this.dragged)) {
               ReaderPanel.this.hover(e.getX(), e.getY());
            }
         }

         @Override
         public void mouseReleased(MouseEvent e) {
            ReaderPanel.this.release();
         }

         @Override
         public void mouseMoved(MouseEvent e) {
            ReaderPanel.this.hover(e.getX(), e.getY());
         }

         @Override
         public void mouseExited(MouseEvent e) {
            ReaderPanel.this.hover(-1, -1);
         }
      };
      this.addMouseListener(mouse);
      this.addMouseMotionListener(mouse);
      this.addKeyListener(new KeyAdapter() {
         @Override
         public void keyPressed(KeyEvent e) {
            ReaderPanel.this.keyboard = true;
            ReaderPanel.this.key(e.getKeyCode(), e.getKeyChar());
         }
      });
      this.open(shelf.book, shelf.chapter, false);
      this.greet();
   }

   /**
    * The reader's size on a screen: at most 900 x 600 with room left around the window, or all of a phone held
    * upright (in the browser, most of all as an app of its own), where the page is as tall as the screen.
    */
   static Dimension sizeFor(int screenWidth, int screenHeight) {
      if (screenWidth < PHONE_WIDTH && screenHeight > screenWidth) {
         return new Dimension(Math.max(340, screenWidth), Math.max(540, Math.min(screenHeight, screenWidth * 5 / 2)));
      }
      return new Dimension(Math.max(340, Math.min(900, screenWidth - 24)), Math.max(540, Math.min(600, screenHeight - 60)));
   }

   // ---- Reading and turning pages ----

   /** Opens a chapter, fetching it if needed. The page shown is the saved verse's, or the last pages. */
   private void open(int book, int number, boolean atEnd) {
      if (book != this.shelf.book || number != this.shelf.chapter) {
         this.shelf.verse = 1;
      }
      this.shelf.book = book;
      this.shelf.chapter = number;
      this.landAtEnd = atEnd;
      this.justMarked = 0;
      this.picked = 0;
      this.foundVerse = 0;
      this.view = View.READ;
      this.loadError = null;
      int ticket = ++this.request;
      String translation = this.shelf.translation;
      String compare = this.shelf.compare;
      Chapter ready = BibleApi.cached(translation, book, number);
      Chapter readyOther = compare.isEmpty() ? null : BibleApi.cached(compare, book, number);
      if (ready != null && (compare.isEmpty() || readyOther != null)) {
         this.show(ready, readyOther);
         return;
      }
      this.chapter = null;
      this.other = null;
      this.repaint();
      new Thread(() -> {
         Chapter loaded = null;
         Chapter loadedOther = null;
         String error = null;
         try {
            loaded = BibleApi.fetch(translation, book, number);
            loadedOther = compare.isEmpty() ? null : BibleApi.fetch(compare, book, number);
         } catch (IOException e) {
            error = e.getMessage();
         }
         Chapter result = error == null ? loaded : null;
         Chapter resultOther = loadedOther;
         String message = error;
         SwingUtilities.invokeLater(() -> {
            if (ticket != this.request) {
               return;
            }
            if (result != null) {
               this.show(result, resultOther);
            } else {
               this.loadError = message;
               this.repaint();
            }
         });
      }).start();
   }

   private void show(Chapter loaded, Chapter loadedOther) {
      this.chapter = loaded;
      this.other = loadedOther;
      this.pages = null;
      this.pagesKey = "";
      this.spread = -1;
      this.repaint();
      this.prefetch();
   }

   /** Fetches the next chapter in the background, so turning into it is instant. */
   private void prefetch() {
      int ordinal = Books.ordinal(this.shelf.book, this.shelf.chapter) + 1;
      if (ordinal >= Books.TOTAL) {
         return;
      }
      int book = Books.bookOf(ordinal);
      int number = Books.chapterOf(ordinal);
      for (String translation : new String[]{this.shelf.translation, this.shelf.compare}) {
         if (!translation.isEmpty() && BibleApi.cached(translation, book, number) == null) {
            new Thread(() -> {
               try {
                  BibleApi.fetch(translation, book, number);
               } catch (IOException e) {
                  // Fetched again when it is opened.
               }
            }).start();
         }
      }
   }

   private int perView() {
      return this.getWidth() >= TWO_PAGE_WIDTH ? 2 : 1;
   }

   private void next() {
      this.turn(true, this::forward);
   }

   private void previous() {
      this.turn(false, this::backward);
   }

   /** Moves through the book, and turns the page over when both the old and the new pages are set. */
   private void turn(boolean forward, Runnable move) {
      this.turn(forward, move, false);
   }

   /** As {@link #turn(boolean, Runnable)}; held, the page waits for the finger dragging it instead of turning by itself. */
   private void turn(boolean forward, Runnable move, boolean held) {
      this.pageTurn.settle();
      boolean motion = !Boolean.TRUE.equals(Toolkit.getDefaultToolkit().getDesktopProperty("oldjava.reducedMotion"));
      String from = this.shelf.book + ":" + this.shelf.chapter + ":" + this.spread;
      BufferedImage before = motion && this.view == View.READ && this.goTo == null && this.chapterShown() && this.getWidth() > 0 ? this.snapshot() : null;
      move.run();
      if (before != null && this.view == View.READ && this.chapterShown() && !from.equals(this.shelf.book + ":" + this.shelf.chapter + ":" + this.spread)) {
         if (held) {
            this.pageTurn.grab(forward, before, this.snapshot(), this.sheets());
         } else {
            this.pageTurn.start(forward, before, this.snapshot(), this.sheets());
         }
      }
   }

   /** The panel as painted now, without a turn running over it, at {@link PageTurn#SCALE}. */
   private BufferedImage snapshot() {
      BufferedImage image = new BufferedImage(this.getWidth() * PageTurn.SCALE, this.getHeight() * PageTurn.SCALE, BufferedImage.TYPE_INT_RGB);
      Graphics2D g = image.createGraphics();
      g.scale(PageTurn.SCALE, PageTurn.SCALE);
      this.draw(g, false);
      g.dispose();
      return image;
   }

   /** Whether the open chapter is fetched (in both translations when side by side), so its pages can be set. */
   private boolean chapterShown() {
      return this.chapter != null && this.chapter.book == this.shelf.book
         && this.chapter.number == this.shelf.chapter && this.chapter.translation.equals(this.shelf.translation)
         && (this.shelf.compare.isEmpty() || this.other != null && this.other.book == this.chapter.book
            && this.other.number == this.chapter.number && this.other.translation.equals(this.shelf.compare));
   }

   private void forward() {
      if (this.view != View.READ) {
         return;
      }
      if (this.pages != null && this.spread + this.perView() < this.pages.size()) {
         this.turnTo(this.spread + this.perView());
      } else if (this.chapter != null || this.loadError != null) {
         this.nextChapter();
      }
   }

   private void backward() {
      if (this.view != View.READ) {
         return;
      }
      if (this.pages != null && this.spread > 0) {
         this.turnTo(Math.max(0, this.spread - this.perView()));
      } else {
         this.previousChapter();
      }
   }

   private void nextChapter() {
      int ordinal = Books.ordinal(this.shelf.book, this.shelf.chapter) + 1;
      if (ordinal < Books.TOTAL) {
         this.open(Books.bookOf(ordinal), Books.chapterOf(ordinal), false);
      } else {
         this.say("The end of Revelation, the last book");
      }
   }

   private void previousChapter() {
      int ordinal = Books.ordinal(this.shelf.book, this.shelf.chapter) - 1;
      if (ordinal >= 0) {
         this.open(Books.bookOf(ordinal), Books.chapterOf(ordinal), true);
      } else {
         this.say("Genesis 1 is the first chapter");
      }
   }

   private void turnTo(int page) {
      this.spread = page;
      this.placeChanged();
      this.repaint();
   }

   /** Saves the place; a chapter whose last page is open counts as read. */
   private void placeChanged() {
      if (this.pages == null || this.trying) {
         return;
      }
      this.shelf.verse = this.pages.get(this.spread).firstVerse;
      if (this.spread + this.perView() >= this.pages.size()) {
         boolean first = !this.shelf.isRead(this.shelf.book, this.shelf.chapter);
         if (first) {
            this.shelf.markRead(this.shelf.book, this.shelf.chapter);
         }
         if (this.shelf.notePlanRead(this.shelf.book, this.shelf.chapter)) {
            this.say(this.planReadMessage(), 4000);
         } else if (first) {
            this.say(this.chapter.title() + " read: " + this.shelf.readCount() + " of 1,189 chapters");
         }
      }
      this.shelf.save();
   }

   private void cycleTranslation() {
      int i = (BibleApi.translationIndex(this.shelf.translation) + 1) % BibleApi.TRANSLATIONS.length;
      if (BibleApi.TRANSLATIONS[i].equals(this.shelf.compare)) {
         // The two sides swap rather than show one translation twice.
         this.shelf.compare = this.shelf.translation;
      }
      this.shelf.translation = BibleApi.TRANSLATIONS[i];
      this.shelf.save();
      this.say(BibleApi.TRANSLATION_NAMES[i] + (this.shelf.compare.isEmpty() ? "" : " beside " + this.shelf.compare.toUpperCase()));
      if (this.view == View.READ) {
         this.open(this.shelf.book, this.shelf.chapter, false);
      }
   }

   /** Side by side: off, then each other translation in turn beside the open one, then off again. */
   private void cycleCompare() {
      this.shelf.compare = Shelf.nextCompare(this.shelf.translation, this.shelf.compare);
      this.shelf.save();
      int i = BibleApi.translationIndex(this.shelf.compare);
      this.say(i < 0 ? "Side by side off (C: compare again)" : "Side by side: " + BibleApi.TRANSLATION_NAMES[i] + " (C: the next one)", 3200);
      this.open(this.shelf.book, this.shelf.chapter, false);
   }

   private void resize(int step) {
      int size = Math.max(0, Math.min(Shelf.SIZES.length - 1, this.shelf.size + step));
      if (size != this.shelf.size) {
         this.shelf.size = size;
         this.shelf.save();
         this.pagesKey = "";
         this.repaint();
      }
   }

   private void toggleNight() {
      this.shelf.night = !this.shelf.night;
      palette(this.shelf.night);
      this.shelf.save();
      this.say(this.shelf.night ? "Night pages: light ink on dark paper (D: day)" : "Day pages (D: night)");
   }

   // ---- The pen: writing in the margins ----

   /** Whether a press on the page writes: the pen is out over the open pages. */
   private boolean writing() {
      return this.pen && this.view == View.READ && this.goTo == null;
   }

   /** Whether (x, y) is on a button, a ribbon or a running-head link (anything but a verse's words). */
   private boolean onButton(int x, int y) {
      for (Hit hit : this.hits) {
         if (hit.verse == 0 && hit.area.contains(x, y)) {
            return true;
         }
      }
      return false;
   }

   /** Whether the toolbar has room for the pen beside the place it shows (else the pen is at the foot of the page). */
   private boolean penInBar() {
      return this.getWidth() >= 860;
   }

   private void togglePen() {
      this.pen = !this.pen;
      this.drawing = null;
      if (this.pen) {
         this.view = View.READ;
         this.say("Pen: write on the page, and it stays by its verse", 4000);
      } else {
         this.say("Pen put down: tap a verse to highlight it again");
      }
   }

   private void pickPen(int kind) {
      this.penKind = kind;
      this.say(Ink.PENS[kind] + (kind == 2 ? ": run it over the words" : " pen"));
   }

   /** Keeps the stroke just drawn with the word nearest where it began; a tap that drew nothing is dropped. */
   private void finishStroke() {
      int[] xy = java.util.Arrays.copyOf(this.drawing, this.drawn);
      this.drawing = null;
      int[] anchor = Ink.nearest(this.anchors, xy[0], xy[1], this.lineHeight());
      if (xy.length < 4 || anchor == null) {
         this.repaint();
         return;
      }
      int side = Ink.Stroke.sideOf(xy[0], anchor[4], anchor[5]);
      this.shelf.ink.add(Ink.Stroke.drawn(this.shelf.book, this.shelf.chapter, anchor[0], anchor[1], this.penKind, side, Ink.from(side, anchor), anchor[3], this.lineHeight(), xy));
      this.shelf.save();
      this.repaint();
   }

   /** Rubs out the last stroke written on the open pages. */
   private void undoStroke() {
      for (int i = this.chapterShown() ? this.shelf.ink.size() - 1 : -1; i >= 0; i--) {
         Ink.Stroke s = this.shelf.ink.get(i);
         if (s.book == this.shelf.book && s.chapter == this.shelf.chapter && this.anchorOf(s) != null) {
            this.shelf.ink.remove(i);
            this.shelf.save();
            this.repaint();
            return;
         }
      }
      this.say("Nothing written on these pages");
   }

   /** The anchor a stroke is drawn from on the open pages: its word, or its verse's last word; null when not shown. */
   private int[] anchorOf(Ink.Stroke s) {
      int[] last = null;
      for (int[] a : this.anchors) {
         if (a[0] == s.verse) {
            if (a[1] == s.word) {
               return a;
            }
            last = a[1] < s.word && (last == null || a[1] > last[1]) ? a : last;
         }
      }
      // A word the verse has no longer (another translation) falls back to its last word, if that is on these pages.
      return last != null && s.verse < this.wordsIn.length && last[1] == this.wordsIn[s.verse] - 1 ? last : null;
   }

   /** How many anchor words each verse of the open chapter has, by verse number. */
   private int[] wordsIn = new int[1];

   // ---- Read on: the band glides down the page at your pace, and the page turns by itself ----

   /** The shortest a line is held, so a line of one or two words can still be read. */
   static final int LINE_MIN_MS = 700;
   static final int PACE_STEP = 20;

   /** How long the band rests on a line of this many words at a pace in words a minute. */
   static int lineMillis(int words, int pace) {
      return Math.max(LINE_MIN_MS, words * 60000 / Math.max(1, pace));
   }

   private void toggleReadOn() {
      this.readingOn = !this.readingOn;
      this.readKey = "";
      this.readTimer.stop();
      if (this.readingOn) {
         this.pen = false;
         this.drawing = null;
         this.view = View.READ;
         this.say("Reading on at " + this.shelf.pace + " words a minute: the page turns by itself (O: stop)", 4000);
         this.syncReading();
      } else {
         this.say("Read on stopped (O: read on again)");
      }
   }

   private void pace(int step) {
      this.shelf.pace = Math.max(Shelf.MIN_PACE, Math.min(Shelf.MAX_PACE, this.shelf.pace + step * PACE_STEP));
      this.shelf.save();
      this.say(this.shelf.pace + " words a minute");
   }

   /** Whether the band can move: the open pages are set and showing, with no pen, Go to or other view over them. */
   private boolean readable() {
      return this.readingOn && this.view == View.READ && this.goTo == null && !this.pen && this.chapterShown()
         && this.pages != null && this.spread >= 0 && Double.isNaN(this.dragged);
   }

   /** Puts the band at the top of pages newly open (turned by hand, another chapter, size or window), timing its first line. */
   private void syncReading() {
      if (!this.readable()) {
         // Waiting (a chapter on its way, the pen out, another view): look again shortly.
         this.readTimer.setInitialDelay(500);
         this.readTimer.restart();
         return;
      }
      String key = this.pagesKey + "#" + this.spread + "#" + this.perView();
      if (!key.equals(this.readKey)) {
         this.readKey = key;
         this.readLine = 0;
         this.restartLine();
      }
   }

   private void restartLine() {
      int[][] rows = Layout.readingLines(this.pages, this.spread, this.perView());
      this.readTimer.setInitialDelay(lineMillis(this.readLine < rows.length ? rows[this.readLine][2] : 0, this.shelf.pace));
      this.readTimer.restart();
   }

   /** The band's next line; past the open pages' last, the page turns (into the next chapter too). */
   private void advance() {
      if (!this.readingOn) {
         return;   // a tick queued before stop
      }
      String key = this.readKey;
      this.syncReading();
      if (!this.readable() || !key.equals(this.readKey)) {
         return;
      }
      if (this.readLine + 1 < Layout.readingLines(this.pages, this.spread, this.perView()).length) {
         this.readLine++;
         this.restartLine();
         this.repaint();
         return;
      }
      int ordinal = Books.ordinal(this.shelf.book, this.shelf.chapter);
      int spread = this.spread;
      this.next();
      if (ordinal == Books.ordinal(this.shelf.book, this.shelf.chapter) && spread == this.spread) {
         this.readingOn = false;   // the end of Revelation
         this.repaint();
         return;
      }
      this.syncReading();
   }

   private void toggleMark(int verse) {
      boolean on = this.shelf.toggleMark(this.shelf.book, this.shelf.chapter, verse);
      this.shelf.save();
      String name = Books.NAMES[this.shelf.book] + " " + this.shelf.chapter + ":" + verse;
      boolean learning = this.shelf.memory.find(this.shelf.book, this.shelf.chapter, verse) != null;
      this.justMarked = on && !learning ? verse : 0;
      this.picked = on ? verse : 0;
      String hint = this.page != null ? (learning ? " (SEND: to a friend)" : " (L: by heart, SEND: to a friend)") : learning ? "" : " (L: learn it by heart)";
      this.say(on ? "Highlighted " + name + hint : "Highlight removed: " + name, on ? 3200 : 2600);
      this.repaint();
   }

   /**
    * F, or SEND at the foot of the page (in the browser): copies the verse last highlighted, or else the page's first,
    * in quotes with where it is and a link that opens the book at it for a friend.
    */
   private void send() {
      if (this.page == null || this.view != View.READ || !this.chapterShown()) {
         return;
      }
      int verse = this.picked > 0 ? this.picked : this.shelf.verse;
      int i = 0;
      while (i < this.chapter.verseNumbers.length - 1 && this.chapter.verseNumbers[i] < verse) {
         i++;
      }
      Passage sent = new Passage(this.shelf.book, this.shelf.chapter, this.chapter.verseNumbers[i]);
      try {
         this.copy.accept(sent.message(this.chapter.verses[i], this.chapter.translation, this.page));
         this.say("Link copied: paste it to a friend, and " + sent.name() + " opens for them", 4000);
      } catch (RuntimeException e) {
         this.say("Could not copy the link");   // the clipboard is busy
      }
   }

   /** In the browser: the page's address, for SEND, and a verse a friend sent (?verse=), opened at once and glowing longer. */
   void openLink(String address) {
      this.page = address;
      Passage sent = Passage.fromLink(address);
      if (sent != null) {
         this.goTo(sent);
         this.glowMs = FRIEND_GLOW_MS;
         this.say("From a friend: " + sent.name() + " (Go to ↩ goes back)", 8000);
      }
      this.repaint();
   }

   private void nextMark() {
      int[] mark = this.shelf.nextMark(this.shelf.book, this.shelf.chapter, this.shelf.verse);
      if (mark == null) {
         this.say("No highlights yet: click a verse to highlight it");
         return;
      }
      this.open(mark[0], mark[1], false);
      this.shelf.verse = mark[2];
      this.spread = -1;
      this.say("Highlight: " + Books.NAMES[mark[0]] + " " + mark[1] + ":" + mark[2]);
      this.repaint();
   }

   private void say(String message) {
      this.say(message, 2600);
   }

   void say(String message, int millis) {
      this.flash = message;
      this.flashTimer.setInitialDelay(millis);
      this.flashTimer.restart();
      this.repaint();
   }

   // ---- Input ----

   private void click(int x, int y) {
      // While Go to is open only its own areas answer; a click anywhere else just closes it.
      int from = this.goTo != null ? this.goHitsFrom : 0;
      for (int i = this.hits.size() - 1; i >= from; i--) {
         Hit hit = this.hits.get(i);
         if (hit.area.contains(x, y)) {
            hit.action.run();
            return;
         }
      }
      if (this.goTo != null) {
         this.closeGoTo();
         return;
      }
      int tab = this.edgeBook(x, y);
      if (tab >= 0) {
         this.openFromTab(tab);
         return;
      }
      // Anywhere else on the book: the left half turns back, the right half forward.
      if (this.view == View.READ && y < this.getHeight() - BAR) {
         if (x < this.getWidth() / 2) {
            this.previous();
         } else {
            this.next();
         }
      }
   }

   /** A press on the open book waits to see whether it drags a page; anywhere else it clicks at once. */
   private void press(int x, int y) {
      this.pageTurn.settle();
      if (this.writing() && y < this.getHeight() - BAR && this.chapterShown() && this.edgeBook(x, y) < 0 && !this.onButton(x, y)) {
         this.drawing = new int[]{x, y};
         this.drawn = 2;
         return;
      }
      if (this.view == View.READ && this.goTo == null && y < this.getHeight() - BAR) {
         this.pressedAt = new java.awt.Point(x, y);
      } else {
         this.click(x, y);
      }
   }

   /** Dragging sideways over the book takes hold of a page, which follows the finger until it is let go. */
   private void drag(int x, int y) {
      if (this.drawing != null) {
         int dx = x - this.drawing[this.drawn - 2];
         int dy = y - this.drawing[this.drawn - 1];
         if (dx * dx + dy * dy >= 4 && this.drawn < Ink.MAX_POINTS * 2) {
            if (this.drawn == this.drawing.length) {
               this.drawing = java.util.Arrays.copyOf(this.drawing, this.drawn * 2);
            }
            this.drawing[this.drawn++] = x;
            this.drawing[this.drawn++] = y;
            this.repaint();
         }
         return;
      }
      if (this.pressedAt == null) {
         return;
      }
      if (this.edgeBook(this.pressedAt.x, this.pressedAt.y) >= 0) {
         // Up or down the edge, as a thumb runs down a Bible's tabs: the press follows, and opens the book it is on when let go.
         Rectangle s = this.strip();
         this.pressedAt.y = Math.max(s.y, Math.min(s.y + s.height - 1, y));
         this.repaint();
         return;
      }
      int dx = x - this.pressedAt.x;
      if (Double.isNaN(this.dragged)) {
         if (Math.abs(dx) < 12 || Math.abs(dx) <= Math.abs(y - this.pressedAt.y)) {
            return;
         }
         this.dragForward = dx < 0;
         this.trying = true;
         // The verse under the finger is not tinted on the page lifted, or on the one beneath.
         this.hoverVerse = 0;
         this.turn(this.dragForward, this.dragForward ? this::forward : this::backward, true);
         if (!this.pageTurn.held()) {
            // Nothing to hold (reduced motion, or a chapter still to fetch): the page has simply turned.
            this.trying = false;
            this.placeChanged();
            this.pressedAt = null;
            return;
         }
         this.dragged = 0;
      }
      // Across the whole book is a whole turn, on one page or two.
      this.dragged = Math.max(0, Math.min(1, (this.dragForward ? -dx : dx) / (double) this.bookArea().width));
      this.pageTurn.hold(this.dragged);
      this.repaint();
   }

   /** A press that did not drag clicks; a dragged page let go a fifth of the way or more turns over, else falls back. */
   private void release() {
      if (this.drawing != null) {
         this.finishStroke();
         return;
      }
      java.awt.Point at = this.pressedAt;
      this.pressedAt = null;
      if (at == null) {
         return;
      }
      if (Double.isNaN(this.dragged)) {
         this.click(at.x, at.y);
         return;
      }
      boolean over = this.dragged >= TURN_OVER;
      this.dragged = Double.NaN;
      this.trying = false;
      if (over) {
         this.placeChanged();
      }
      boolean forward = this.dragForward;
      this.pageTurn.let(over, () -> {
         // Back where the press began: the opposite move, without a turn.
         if (forward) {
            this.backward();
         } else {
            this.forward();
         }
         this.repaint();
      });
   }

   private void hover(int x, int y) {
      this.mouseX = x;
      this.mouseY = y;
      int verse = 0;
      boolean onHit = false;
      for (Hit hit : this.hits) {
         if (hit.area.contains(x, y)) {
            onHit = true;
            if (hit.verse > 0) {
               verse = hit.verse;
            }
         }
      }
      onHit |= this.edgeBook(x, y) >= 0;
      boolean writes = this.writing() && y < this.getHeight() - BAR && !this.onButton(x, y) && this.edgeBook(x, y) < 0;
      this.setCursor(Cursor.getPredefinedCursor(writes ? Cursor.CROSSHAIR_CURSOR : onHit ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
      // With the pen out a verse is written on, not highlighted, so it is not tinted either.
      this.hoverVerse = this.writing() ? 0 : verse;
      this.repaint();
   }

   private void key(int code, char c) {
      if (this.goTo != null) {
         this.goToKey(code, c);
         return;
      }
      if (this.view == View.LEARN && this.learn.key(code, c, this.perView() == 1)) {
         return;
      }
      switch (code) {
         case KeyEvent.VK_RIGHT:
         case KeyEvent.VK_PAGE_DOWN:
         case KeyEvent.VK_SPACE:
            this.next();
            return;
         case KeyEvent.VK_LEFT:
         case KeyEvent.VK_PAGE_UP:
         case KeyEvent.VK_BACK_SPACE:
            this.previous();
            return;
         case KeyEvent.VK_HOME:
            if (this.view == View.READ && this.pages != null) {
               this.turnTo(0);
            }
            return;
         case KeyEvent.VK_ESCAPE:
            if (this.writing()) {
               this.togglePen();
            } else if (this.readingOn && this.view == View.READ) {
               this.toggleReadOn();
            } else {
               this.back();
            }
            return;
         case KeyEvent.VK_UP:
         case KeyEvent.VK_DOWN:
            if (this.readingOn) {
               this.pace(code == KeyEvent.VK_UP ? 1 : -1);
            }
            return;
         case KeyEvent.VK_ENTER:
            if (this.view == View.READ && this.loadError != null) {
               this.open(this.shelf.book, this.shelf.chapter, this.landAtEnd);
            }
            return;
         default:
      }
      switch (Character.toLowerCase(c)) {
         case 'b':
            this.showBooks();
            break;
         case 'n':
            this.turn(true, this::nextChapter);
            break;
         case 'p':
            this.turn(false, this::previousChapter);
            break;
         case 't':
            this.cycleTranslation();
            break;
         case 'c':
            this.cycleCompare();
            break;
         case 'm':
            this.nextMark();
            break;
         case 's':
            this.showSave(this.shelf.book);
            break;
         case 'r':
            this.showPlan();
            break;
         case 'l':
            this.showLearn();
            break;
         case 'd':
            this.toggleNight();
            break;
         case '1':
         case '2':
         case '3':
            this.takeRibbon(c - '1');
            break;
         case 'w':
            this.togglePen();
            break;
         case 'f':
            this.send();
            break;
         case 'o':
            this.toggleReadOn();
            break;
         case 'z':
         case 26: // Ctrl+Z
            if (this.writing()) {
               this.undoStroke();
            }
            break;
         case 'g':
         case '/':
            this.openGoTo();
            break;
         case '+':
         case '=':
            this.resize(1);
            break;
         case '-':
            this.resize(-1);
            break;
         default:
      }
   }

   private void back() {
      if (this.view == View.CHAPTERS || this.view == View.SAVE && !this.saving) {
         this.view = this.view == View.SAVE ? View.READ : View.BOOKS;
      } else if (this.view == View.BOOKS || this.view == View.PLAN || this.view == View.LEARN) {
         this.view = View.READ;
      }
      this.repaint();
   }

   private void showBooks() {
      this.view = this.view == View.BOOKS ? View.READ : View.BOOKS;
      this.repaint();
   }

   /** By heart: the verses being learned, and practice. */
   private void showLearn() {
      if (this.view == View.LEARN) {
         this.view = View.READ;
      } else {
         boolean fromReading = this.view == View.READ;
         this.view = View.LEARN;
         this.learn.opened(this.perView() == 1);
         // L right after highlighting a verse starts learning it.
         if (fromReading && this.justMarked > 0 && this.shelf.isMarked(this.shelf.book, this.shelf.chapter, this.justMarked)) {
            this.learn.add(this.shelf.book, this.shelf.chapter, this.justMarked);
         }
      }
      this.justMarked = 0;
      this.repaint();
   }

   private void showChapters(int book) {
      this.pickedBook = book;
      this.view = View.CHAPTERS;
      this.repaint();
   }

   private void showSave(int book) {
      if (!this.saving && book != this.pickedBook || this.view != View.SAVE && !this.saving) {
         this.pickedBook = book;
         this.saveFrom = book == this.shelf.book ? this.shelf.chapter : 1;
         this.saveTo = book == this.shelf.book ? this.shelf.chapter : Books.CHAPTERS[book];
      }
      this.view = View.SAVE;
      this.repaint();
   }

   private void startSave() {
      if (this.saving) {
         return;
      }
      this.saving = true;
      this.savePercent = 0;
      this.saveStatus = "";
      DownloadManager.downloadText(this, this.shelf.translation, this.pickedBook, this.saveFrom, this.saveTo, this.saveOneFile, this.saveNumbers);
      this.repaint();
   }

   @Override
   public void progress(int percent, String status) {
      SwingUtilities.invokeLater(() -> {
         this.savePercent = percent;
         this.saveStatus = status;
         this.repaint();
      });
   }

   @Override
   public void finished(String status) {
      SwingUtilities.invokeLater(() -> {
         this.saving = false;
         this.savePercent = 100;
         this.saveStatus = status;
         this.repaint();
      });
   }

   // ---- Reading plans ----

   private void showPlan() {
      if (this.view == View.PLAN) {
         this.view = View.READ;
      } else {
         this.view = View.PLAN;
         if (this.shelf.plan != null) {
            this.pickedPlan = this.shelf.plan.index();
         }
         this.confirm = null;
      }
      this.repaint();
   }

   private void pickPlan(int index) {
      this.pickedPlan = (index + Plan.ALL.length) % Plan.ALL.length;
      this.confirm = null;
      this.repaint();
   }

   /** On opening, a plan with reading left for today says what it is. */
   private void greet() {
      Plan plan = this.shelf.plan;
      if (plan == null) {
         this.greetReviews();
         return;
      }
      BitSet done = this.shelf.planDone();
      int day = this.shelf.planDay(Plan.today());
      int first = plan.firstUnread(done);
      if (first < 0 || day < 0 || day < plan.days && plan.dayDone(done, day) && plan.behind(done, day) == 0) {
         this.greetReviews();
         return;
      }
      String what = plan.behind(done, day) > 0 ? "catch up at " + chapterName(plan, first) : "today, " + plan.reading(day);
      this.say((day < plan.days ? "Day " + (day + 1) + " of " + plan.days + ": " : plan.name + ": ") + what + " (R: your plan)", 7000);
   }

   /** On opening, verses learned by heart that are due for review today say so. */
   private void greetReviews() {
      int today = Plan.today();
      int due = 0;
      for (Memory.Card card : this.shelf.memory.cards()) {
         due += card.box > 0 && card.due <= today ? 1 : 0;
      }
      if (due > 0) {
         this.say((due == 1 ? "1 verse" : due + " verses") + " to review by heart today (L: practice)", 7000);
      }
   }

   /** Today's reading as a toolbar note, "plan: 1 of 3 read today", or null without a plan day today. */
   private String todayLine() {
      Plan plan = this.shelf.plan;
      int day = plan == null ? -1 : this.shelf.planDay(Plan.today());
      if (day < 0 || day >= plan.days) {
         return null;
      }
      int size = plan.dayStart(day + 1) - plan.dayStart(day);
      int read = plan.readOn(this.shelf.planDone(), day);
      return read == size ? "today's plan reading done" : "plan: " + read + " of " + size + " read today";
   }

   /** What reading a chapter to its end did for the plan. */
   private String planReadMessage() {
      Plan plan = this.shelf.plan;
      BitSet done = this.shelf.planDone();
      if (plan.firstUnread(done) < 0) {
         return plan.name + ": finished, all " + commas(plan.chapters) + " chapters read";
      }
      int day = plan.dayOf(plan.indexOf(this.shelf.book, this.shelf.chapter));
      int size = plan.dayStart(day + 1) - plan.dayStart(day);
      if (plan.dayDone(done, day)) {
         return (day == this.shelf.planDay(Plan.today()) ? "Today's reading done: day " : "Day ") + (day + 1) + " of " + plan.days + (day == this.shelf.planDay(Plan.today()) ? "" : " done");
      }
      return this.chapter.title() + " read: " + plan.readOn(done, day) + " of " + size + " for day " + (day + 1);
   }

   private static String chapterName(Plan plan, int index) {
      return Books.NAMES[plan.bookAt(index)] + " " + plan.chapterAt(index);
   }

   /** Where a plan stands today, in one line. */
   private static String planStatus(Plan plan, BitSet done, int day) {
      int first = plan.firstUnread(done);
      if (first < 0) {
         return "Finished: all " + commas(plan.chapters) + " chapters read";
      }
      int behind = plan.behind(done, day);
      if (behind > 0) {
         return behind + (behind == 1 ? " day" : " days") + " behind: catch up at " + chapterName(plan, first);
      }
      int ahead = plan.ahead(done, day);
      String lead = ahead > 0 ? ", " + ahead + (ahead == 1 ? " day" : " days") + " ahead" : "";
      return (plan.dayDone(done, day) ? "Today's reading done" : "On track") + lead;
   }

   private void startPlan(Plan plan) {
      this.confirm = null;
      this.shelf.startPlan(plan, Plan.today());
      this.shelf.save();
      this.open(plan.bookAt(0), plan.chapterAt(0), false);
      this.say("Day 1 of " + plan.days + ": " + plan.reading(0), 5000);
   }

   private void paintPlans(Graphics2D g, Rectangle[] sheets, Rectangle[] text) {
      g.setFont(HEAD);
      g.setColor(MUTED);
      g.drawString("READING PLANS", text[0].x, sheets[0].y + 24);
      Plan plan = Plan.ALL[this.pickedPlan];
      if (sheets.length == 2) {
         this.planList(g, text[0]);
         this.planDetail(g, plan, text[1]);
         return;
      }
      // One page: arrows in the running head step through the plans.
      Rectangle area = text[0];
      String of = (this.pickedPlan + 1) + " of " + Plan.ALL.length;
      Rectangle next = new Rectangle(area.x + area.width - 30, sheets[0].y + 8, 30, 24);
      Rectangle prev = new Rectangle(next.x - 36, next.y, 30, 24);
      g.drawString(of, prev.x - 8 - g.getFontMetrics().stringWidth(of), sheets[0].y + 24);
      this.pill(g, prev, "‹", PAPER_EDGE, INK);
      this.pill(g, next, "›", PAPER_EDGE, INK);
      this.hits.add(new Hit(prev, () -> this.pickPlan(this.pickedPlan - 1), 0));
      this.hits.add(new Hit(next, () -> this.pickPlan(this.pickedPlan + 1), 0));
      this.planDetail(g, plan, area);
   }

   /** The plans, one row each; the one being followed shows its progress. */
   private void planList(Graphics2D g, Rectangle area) {
      g.setFont(new Font("Serif", Font.BOLD, 26));
      g.setColor(INK);
      g.drawString("Reading plans", area.x, area.y + 26);
      g.setFont(new Font("Serif", Font.ITALIC, 14));
      g.setColor(MUTED);
      int y = this.wrap(g, "A short reading every day. A chapter counts once its last page is open.", area.x, area.y + 50, area.width, 18) + 4;
      int bottom = area.y + area.height - 22;
      int rowH = Math.max(40, Math.min(62, (bottom - y) / Plan.ALL.length));
      for (int i = 0; i < Plan.ALL.length; i++) {
         Plan plan = Plan.ALL[i];
         boolean active = this.shelf.plan == plan;
         Rectangle r = new Rectangle(area.x - 8, y + i * rowH, area.width + 16, rowH - 6);
         boolean over = r.contains(this.mouseX, this.mouseY);
         if (i == this.pickedPlan || over) {
            g.setColor(i == this.pickedPlan ? PICKED : HOVER);
            g.fillRoundRect(r.x, r.y, r.width, r.height, 8, 8);
         }
         if (i == this.pickedPlan) {
            g.setColor(RUBRIC);
            g.fillRect(r.x, r.y + 6, 3, r.height - 12);
         }
         g.setFont(new Font("Serif", Font.BOLD, 16));
         g.setColor(active ? RUBRIC : INK);
         g.drawString(fit(g.getFontMetrics(), plan.name, area.width), area.x, r.y + 20);
         g.setFont(new Font("Serif", Font.ITALIC, 13));
         g.setColor(MUTED);
         String sub;
         if (active) {
            BitSet done = this.shelf.planDone();
            int day = this.shelf.planDay(Plan.today());
            sub = (day < plan.days ? "Your plan: day " + (day + 1) + " of " + plan.days : "Your plan") + ", " + commas(done.cardinality()) + " of " + commas(plan.chapters) + " chapters read";
            int barW = area.width;
            g.setColor(PAPER_EDGE);
            g.fillRect(area.x, r.y + r.height - 7, barW, 3);
            g.setColor(done.cardinality() == plan.chapters ? GOLD : RUBRIC);
            g.fillRect(area.x, r.y + r.height - 7, Math.max(done.isEmpty() ? 0 : 3, barW * done.cardinality() / plan.chapters), 3);
            g.setFont(new Font("Serif", Font.ITALIC, 13));
            g.setColor(MUTED);
         } else {
            sub = plan.days + " days, " + plan.pace();
         }
         g.drawString(fit(g.getFontMetrics(), sub, area.width), area.x, r.y + 37);
         int index = i;
         this.hits.add(new Hit(r, () -> this.pickPlan(index), 0));
      }
      g.setFont(new Font("Serif", Font.ITALIC, 13));
      g.setColor(MUTED);
      g.drawString("R or Esc goes back to reading.", area.x, area.y + area.height - 4);
   }

   /** One plan: where it stands and today's chapters (or what it holds, to start it), above its calendar. */
   private void planDetail(Graphics2D g, Plan plan, Rectangle area) {
      boolean active = this.shelf.plan == plan;
      BitSet done = active ? this.shelf.planDone() : new BitSet();
      int day = active ? Math.max(0, this.shelf.planDay(Plan.today())) : -1;
      g.setFont(new Font("Serif", Font.BOLD, 24));
      g.setColor(INK);
      g.drawString(fit(g.getFontMetrics(), plan.name, area.width), area.x, area.y + 24);
      g.setFont(new Font("Serif", Font.ITALIC, 14));
      g.setColor(MUTED);
      String sub = active
         ? (day < plan.days ? "Day " + (day + 1) + " of " + plan.days : plan.days + " days") + ", started " + Plan.shortDate(this.shelf.planStart)
         : plan.days + " days, " + plan.pace();
      g.drawString(fit(g.getFontMetrics(), sub, area.width), area.x, area.y + 46);
      int y = area.y + 58;
      g.setFont(UI);
      if (active) {
         g.setFont(new Font("Serif", Font.BOLD, 15));
         g.setColor(RUBRIC);
         g.drawString(fit(g.getFontMetrics(), planStatus(plan, done, day), area.width), area.x, y + 14);
         y += 26;
         if (day < plan.days) {
            y = this.todayChips(g, plan, done, day, area, y);
         }
         int first = plan.firstUnread(done);
         g.setFont(UI);
         Rectangle go = null;
         if (first >= 0) {
            String label = (plan.behind(done, day) > 0 ? "Catch up: " : plan.dayDone(done, day) ? "Read ahead: " : "Read today's: ")
               + chapterName(plan, first) + " ›";
            go = new Rectangle(area.x, y, g.getFontMetrics().stringWidth(label) + 30, 32);
            this.pill(g, go, label, RUBRIC, ON_RUBRIC);
            this.hits.add(new Hit(go, () -> this.open(plan.bookAt(first), plan.chapterAt(first), false), 0));
         }
         String stop = first < 0 ? ("restart".equals(this.confirm) ? "Click again to start over" : "Start over")
            : ("stop".equals(this.confirm) ? "Click again to stop" : "Stop plan");
         Rectangle stopButton = new Rectangle(go == null ? area.x : go.x + go.width + 10, y, g.getFontMetrics().stringWidth(stop) + 30, 32);
         if (stopButton.x + stopButton.width > area.x + area.width) {
            stopButton.x = area.x;
            stopButton.y = y + 40;
            y += 40;
         }
         this.pill(g, stopButton, stop, PAPER_EDGE, INK);
         this.hits.add(new Hit(stopButton, () -> {
            if (first < 0) {
               if ("restart".equals(this.confirm)) {
                  this.startPlan(plan);
               } else {
                  this.confirm = "restart";
               }
            } else if ("stop".equals(this.confirm)) {
               this.shelf.stopPlan();
               this.shelf.save();
               this.confirm = null;
               this.say("Plan stopped: pick another, or keep reading as you like");
            } else {
               this.confirm = "stop";
            }
            this.repaint();
         }, 0));
         y += 46;
      } else {
         g.setFont(new Font("Serif", Font.PLAIN, 15));
         g.setColor(INK);
         y = this.wrap(g, plan.blurb, area.x, y + 14, area.width, 19) + 2;
         g.setFont(new Font("Serif", Font.ITALIC, 14));
         g.setColor(MUTED);
         for (int d = 0; d < 3; d++) {
            g.drawString(fit(g.getFontMetrics(), "Day " + (d + 1) + ": " + plan.reading(d), area.width), area.x, y + 4);
            y += 19;
         }
         y += 6;
         Plan current = this.shelf.plan;
         String key = "start:" + plan.id;
         g.setFont(UI);
         String label = current == null ? "Start today ›" : key.equals(this.confirm) ? "Click again to switch" : "Switch to this plan";
         Rectangle start = new Rectangle(area.x, y, g.getFontMetrics().stringWidth(label) + 30, 32);
         this.pill(g, start, label, RUBRIC, ON_RUBRIC);
         this.hits.add(new Hit(start, () -> {
            if (current == null || key.equals(this.confirm)) {
               this.startPlan(plan);
            } else {
               this.confirm = key;
               this.repaint();
            }
         }, 0));
         if (current != null) {
            g.setFont(new Font("Serif", Font.ITALIC, 13));
            g.setColor(MUTED);
            String note = "Ends " + current.name;
            if (start.x + start.width + 12 + g.getFontMetrics().stringWidth(note) <= area.x + area.width) {
               g.drawString(note, start.x + start.width + 12, start.y + 21);
            }
         }
         y += 46;
      }
      this.paintCalendar(g, plan, done, active ? day : -1, new Rectangle(area.x, y, area.width, area.y + area.height - y - 20));
   }

   /** Today's chapters as chips, filled once read; a click opens one. Returns the y below them. */
   private int todayChips(Graphics2D g, Plan plan, BitSet done, int day, Rectangle area, int y) {
      g.setFont(new Font("Serif", Font.ITALIC, 14));
      g.setColor(MUTED);
      g.drawString("Today:", area.x, y + 18);
      int x = area.x + g.getFontMetrics().stringWidth("Today:") + 10;
      g.setFont(new Font("SansSerif", Font.BOLD, 12));
      FontMetrics fm = g.getFontMetrics();
      for (int i = plan.dayStart(day); i < plan.dayStart(day + 1); i++) {
         String label = (done.get(i) ? "✓ " : "") + chapterName(plan, i);
         int w = fm.stringWidth(label) + 20;
         if (x + w > area.x + area.width && x > area.x + 60) {
            x = area.x + 60;
            y += 30;
         }
         Rectangle chip = new Rectangle(x, y + 2, w, 24);
         boolean over = chip.contains(this.mouseX, this.mouseY);
         g.setColor(done.get(i) ? (over ? RUBRIC.brighter() : RUBRIC) : (over ? HOVER : PAPER));
         g.fillRoundRect(chip.x, chip.y, chip.width, chip.height, 24, 24);
         g.setColor(done.get(i) ? RUBRIC : PAPER_EDGE.darker());
         g.drawRoundRect(chip.x, chip.y, chip.width, chip.height, 24, 24);
         g.setColor(done.get(i) ? ON_RUBRIC : INK);
         g.drawString(label, chip.x + 10, chip.y + 17);
         int index = i;
         this.hits.add(new Hit(chip, () -> this.open(plan.bookAt(index), plan.chapterAt(index), false), 0));
         x += w + 6;
      }
      return y + 38;
   }

   /** Every day of a plan as a square: filled when read, part-filled when begun, today ringed in gold. */
   private void paintCalendar(Graphics2D g, Plan plan, BitSet done, int today, Rectangle area) {
      int n = plan.days;
      int cell = 40;
      while (cell > 8) {
         int cols = Math.max(1, area.width / cell);
         if ((n + cols - 1) / cols * cell <= area.height) {
            break;
         }
         cell--;
      }
      int cols = Math.max(1, area.width / cell);
      int gap = cell >= 14 ? 2 : 1;
      g.setFont(new Font("SansSerif", Font.BOLD, Math.max(8, cell / 3)));
      FontMetrics fm = g.getFontMetrics();
      String note = null;
      for (int d = 0; d < n; d++) {
         int x = area.x + (d % cols) * cell;
         int y = area.y + (d / cols) * cell;
         Rectangle r = new Rectangle(x + gap, y + gap, cell - 2 * gap, cell - 2 * gap);
         int size = plan.dayStart(d + 1) - plan.dayStart(d);
         int read = plan.readOn(done, d);
         boolean full = read == size;
         boolean missed = today >= 0 && d < today && !full;
         boolean over = r.contains(this.mouseX, this.mouseY);
         int arc = Math.max(2, cell / 6);
         g.setColor(full ? (over ? RUBRIC.brighter() : RUBRIC) : over ? HOVER : PAPER);
         g.fillRoundRect(r.x, r.y, r.width, r.height, arc, arc);
         if (read > 0 && !full) {
            int h = r.height * read / size;
            g.setColor(MISSED_FILL);
            g.fillRect(r.x + 1, r.y + r.height - h, r.width - 1, h);
         }
         g.setColor(full ? RUBRIC : missed ? MISSED_LINE : PAPER_EDGE.darker());
         g.drawRoundRect(r.x, r.y, r.width, r.height, arc, arc);
         if (d == today) {
            g.setColor(GOLD);
            g.drawRoundRect(r.x - 1, r.y - 1, r.width + 2, r.height + 2, arc + 1, arc + 1);
            g.drawRoundRect(r.x - 2, r.y - 2, r.width + 4, r.height + 4, arc + 2, arc + 2);
         }
         if (cell >= 18) {
            String label = String.valueOf(d + 1);
            g.setColor(full ? ON_RUBRIC : missed ? MISSED_INK : MUTED);
            g.drawString(label, r.x + (r.width - fm.stringWidth(label)) / 2, r.y + (r.height + fm.getAscent() - fm.getDescent()) / 2);
         }
         if (over) {
            note = "Day " + (d + 1) + ": " + plan.reading(d) + (today >= 0 ? (full ? ", read" : read > 0 ? ", " + read + " of " + size + " read" : "") : "");
         }
         if (today >= 0) {
            int target = plan.dayStart(d);
            while (target < plan.dayStart(d + 1) - 1 && done.get(target)) {
               target++;
            }
            int index = target;
            this.hits.add(new Hit(r, () -> this.open(plan.bookAt(index), plan.chapterAt(index), false), 0));
         }
      }
      g.setFont(new Font("Serif", Font.ITALIC, 13));
      g.setColor(MUTED);
      if (note == null) {
         note = today >= 0 ? "Filled: read. Ringed: today. Click a day to read it." : "Each square is a day's reading.";
      }
      int rows = (n + cols - 1) / cols;
      g.drawString(fit(g.getFontMetrics(), note, area.width), area.x, area.y + rows * cell + 16);
   }

   // ---- Painting ----

   private Font body() {
      return new Font("Serif", Font.PLAIN, Shelf.SIZES[this.shelf.size]);
   }

   private int lineHeight() {
      return Math.round(Shelf.SIZES[this.shelf.size] * 1.55f);
   }

   @Override
   protected void paintComponent(Graphics graphics) {
      Graphics2D g = (Graphics2D) graphics;
      this.draw(g, true);
   }

   private Rectangle bookArea() {
      return new Rectangle(EDGE, 16, this.getWidth() - 2 * EDGE, this.getHeight() - BAR - 26);
   }

   // ---- The thumb index: tabs on the page edges, as cut into a printed Bible ----

   /** How many tabs fit down an edge of the given height (each holds one or more books, in Bible order). */
   static int tabs(int strip) {
      return Math.max(1, Math.min(Books.IDS.length, strip / TAB_H));
   }

   /** The first book of tab t of n. */
   static int tabFirst(int t, int n) {
      return t * Books.IDS.length / n;
   }

   /** The book at dy down an edge of the given height: its tab, then its share of the tab's height. */
   static int bookAtEdge(int dy, int strip) {
      int n = tabs(strip);
      int t = Math.max(0, Math.min(n - 1, dy * n / strip));
      int first = tabFirst(t, n);
      int count = tabFirst(t + 1, n) - first;
      int top = t * strip / n;
      int height = Math.max(1, (t + 1) * strip / n - top);
      return first + Math.max(0, Math.min(count - 1, (dy - top) * count / height));
   }

   /** The index's strip: the height of the book less a little at the top and the foot. */
   private Rectangle strip() {
      Rectangle book = this.bookArea();
      return new Rectangle(book.x, book.y + 6, book.width, book.height - 12);
   }

   /** The book whose tab is at (x, y) on either edge while reading, or -1. */
   private int edgeBook(int x, int y) {
      Rectangle s = this.strip();
      if (this.view != View.READ || this.goTo != null || x < 0 || y < s.y || y >= s.y + s.height || (x >= s.x && x < s.x + s.width)) {
         return -1;
      }
      return bookAtEdge(y - s.y, s.height);
   }

   /** Where the pointer points into the index: a press on an edge (dragged up or down it), or the mouse over it; null when neither. */
   private java.awt.Point edgePoint() {
      java.awt.Point p = this.pressedAt != null && this.edgeBook(this.pressedAt.x, this.pressedAt.y) >= 0
         ? this.pressedAt : new java.awt.Point(this.mouseX, this.mouseY);
      return this.edgeBook(p.x, p.y) >= 0 ? p : null;
   }

   /** Opens a book from its tab where its reading goes on; the open book's own tab shows its chapters. */
   private void openFromTab(int book) {
      // The flag goes with the tap; a mouse brings it back when it moves.
      this.mouseX = -1;
      this.mouseY = -1;
      if (book == this.shelf.book) {
         this.showChapters(book);
      } else {
         this.open(book, this.startChapter(book), false);
      }
   }

   /** Where a book's reading goes on: its first chapter not read, or chapter 1 when none or all are read. */
   private int startChapter(int b) {
      int first = 1;
      while (first < Books.CHAPTERS[b] && this.shelf.isRead(b, first)) {
         first++;
      }
      return this.shelf.readCount(b) == Books.CHAPTERS[b] ? 1 : first;
   }

   /** The tabs: books before the open one stand out on the left edge, the open one and those after on the right. */
   private void paintThumbIndex(Graphics2D g, Rectangle book) {
      Rectangle s = this.strip();
      int n = tabs(s.height);
      java.awt.Point at = this.edgePoint();
      int pointed = at == null ? -1 : bookAtEdge(at.y - s.y, s.height);
      int[] stack = this.stack();
      g.setFont(TAB);
      FontMetrics fm = g.getFontMetrics();
      for (int t = 0; t < n; t++) {
         int first = tabFirst(t, n);
         int last = tabFirst(t + 1, n) - 1;
         boolean left = last < this.shelf.book;
         int y = s.y + t * s.height / n + 1;
         int h = s.y + (t + 1) * s.height / n - 1 - y;
         // Tucked 4 px under the page block, whose edges cover the tab's inner end.
         int x = left ? book.x - TAB_W - (stack[0] - 3) : book.x + book.width - 4 + (stack[1] - 3);
         boolean open = this.shelf.book >= first && this.shelf.book <= last;
         boolean over = pointed >= first && pointed <= last;
         g.setColor(over ? GOLD : open ? RUBRIC : t % 2 == 0 ? PAPER_EDGE : EDGE_SHADE);
         g.fillRoundRect(x, y, TAB_W + 4, h, 7, 7);
         String id = Books.IDS[first];
         int k = Character.isDigit(id.charAt(0)) ? 2 : 1;
         String label = id.substring(0, k) + id.substring(k).toLowerCase();
         g.setColor(over ? TAB_INK_OVER : open ? ON_RUBRIC : INK);
         // Centered on what shows past the page block.
         int lx = (left ? x : x + 7) + (TAB_W - 3 - fm.stringWidth(label)) / 2;
         g.drawString(label, lx, y + (h + fm.getAscent() - fm.getDescent()) / 2);
      }
   }

   /** A flag on the page beside the pointed tab, naming the place it opens. */
   private void paintTabFlag(Graphics2D g, Rectangle book) {
      java.awt.Point at = this.edgePoint();
      if (at == null) {
         return;
      }
      Rectangle s = this.strip();
      int b = bookAtEdge(at.y - s.y, s.height);
      String label = b == this.shelf.book ? Books.NAMES[b] + ": chapters" : Books.NAMES[b] + " " + this.startChapter(b) + " \u203a";
      g.setFont(UI);
      int w = g.getFontMetrics().stringWidth(label) + 24;
      int y = Math.max(book.y + 4, Math.min(book.y + book.height - 34, at.y - 15));
      int x = at.x < book.x ? book.x + 6 : book.x + book.width - 6 - w;
      this.pill(g, new Rectangle(x, y, w, 30), label, BUTTON, BUTTON_TEXT);
   }

   private Rectangle[] sheets() {
      Rectangle book = this.bookArea();
      return this.perView() == 2
         ? new Rectangle[]{new Rectangle(book.x, book.y, book.width / 2, book.height), new Rectangle(book.x + book.width / 2, book.y, book.width - book.width / 2, book.height)}
         : new Rectangle[]{book};
   }

   /** Paints the panel, with a page turn running over the book when withTurn is set. */
   private void draw(Graphics2D g, boolean withTurn) {
      g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
      this.hits.clear();
      int w = this.getWidth();
      int h = this.getHeight();
      g.setColor(LEATHER);
      g.fillRect(0, 0, w, h);
      g.setColor(LEATHER_LIGHT);
      g.drawRoundRect(6, 6, w - 13, h - BAR - 4, 14, 14);

      Rectangle book = this.bookArea();
      Rectangle[] sheets = this.sheets();
      if (this.view == View.READ) {
         this.paintThumbIndex(g, book);
      }
      this.paintPaper(g, book, sheets);
      Rectangle[] text = new Rectangle[sheets.length];
      for (int i = 0; i < sheets.length; i++) {
         Rectangle s = sheets[i];
         int outer = sheets.length == 2 ? 38 : 24;
         int inner = sheets.length == 2 ? 30 : 24;
         int left = sheets.length == 2 && i == 1 ? inner : outer;
         int right = sheets.length == 2 && i == 0 ? inner : outer;
         text[i] = new Rectangle(s.x + left, s.y + 40, s.width - left - right, s.height - 40 - 34);
      }
      switch (this.view) {
         case BOOKS:
            this.paintBooks(g, sheets, text);
            break;
         case CHAPTERS:
            this.paintChapters(g, sheets, text);
            break;
         case SAVE:
            this.paintSave(g, sheets, text);
            break;
         case PLAN:
            this.paintPlans(g, sheets, text);
            break;
         case LEARN:
            this.learn.paint(g, sheets, text);
            break;
         default:
            this.paintRead(g, sheets, text);
            this.paintRibbons(g, sheets);
      }
      if (withTurn) {
         this.pageTurn.paint(g, sheets);
         if (this.view == View.READ) {
            this.paintTabFlag(g, book);
         }
      }
      this.paintBar(g, w, h);
   }

   // ---- The book's depth: the pages bow into the spine over gilt-edged blocks as thick as the Bible either side ----

   /** The most leaves a page block shows (one stands for the cover's edge), and how far the pages sag at the spine. */
   static final int STACK = 8;
   static final int SAG = 6;

   /** Leaves in the left and the right page block at a chapter (ordinal 0 to 1,188): thin before Genesis, thick before Revelation. */
   static int[] stack(int ordinal) {
      int left = 1 + Math.round((STACK - 1) * Math.max(0, Math.min(Books.TOTAL - 1, ordinal)) / (float) (Books.TOTAL - 1));
      return new int[]{left, STACK + 1 - left};
   }

   /** How far a page's top and foot dip at x, curving into the fold over the zone beside it (none without a fold). */
   static double sag(double x, int fold, int zone) {
      double d = Math.abs(x - fold);
      if (zone <= 0 || d >= zone) {
         return 0;
      }
      double t = 1 - d / zone;
      return SAG * t * t;
   }

   /** A page's outline, widened by left and right and lowered by down (a leaf further down the block), bowing into the fold. */
   static Path2D leaf(Rectangle s, int left, int right, double down, int fold, int zone) {
      Path2D p = new Path2D.Double();
      double x0 = s.x - left;
      double x1 = s.x + s.width + right;
      p.moveTo(x0, s.y + down + sag(x0, fold, zone));
      for (double x = x0; x < x1; ) {
         x = Math.min(x1, x + 2);
         p.lineTo(x, s.y + down + sag(x, fold, zone));
      }
      for (double x = x1; x > x0; ) {
         p.lineTo(x, s.y + s.height + down + sag(x, fold, zone));
         x = Math.max(x0, x - 2);
      }
      p.lineTo(x0, s.y + s.height + down + sag(x0, fold, zone));
      p.closePath();
      return p;
   }

   /** The leaves either side of the open place, by its chapter. */
   private int[] stack() {
      return stack(Books.ordinal(this.shelf.book, this.shelf.chapter));
   }

   private void paintPaper(Graphics2D g, Rectangle book, Rectangle[] sheets) {
      int[] stack = this.stack();
      boolean two = sheets.length == 2;
      int fold = two ? sheets[1].x : Integer.MIN_VALUE;
      int zone = two ? Math.min(140, book.width / 6) : 0;
      // A soft shadow on the desk under the book.
      for (int i = 4; i >= 1; i--) {
         g.setColor(new Color(0, 0, 0, 34));
         g.fillRoundRect(book.x - stack[0] + i, book.y + i * 2, book.width + stack[0] + stack[1], book.height + SAG, 10, 10);
      }
      // The page blocks: a leaf edge per step, gilt as on a printed Bible, the outermost first.
      for (int i = STACK; i >= 1; i--) {
         g.setColor(i % 2 == 0 ? GILT : GILT_SHADE);
         int left = Math.min(i, stack[0]);
         int right = Math.min(i, stack[1]);
         if (two) {
            if (i <= stack[0]) {
               g.fill(leaf(sheets[0], left, 0, i / 2.0, fold, zone));
            }
            if (i <= stack[1]) {
               g.fill(leaf(sheets[1], 0, right, i / 2.0, fold, zone));
            }
         } else {
            g.fill(leaf(book, left, right, i / 2.0, fold, zone));
         }
      }
      g.setColor(PAPER);
      for (Rectangle sheet : sheets) {
         g.fill(leaf(sheet, 0, 0, 0, fold, zone));
      }
      if (this.shelf.night) {
         // A reading lamp: warm light pooling over each page, brightest in the middle (ovals, as the browser has no gradients).
         for (Rectangle sheet : sheets) {
            for (int i = 0; i < 12; i++) {
               int ow = sheet.width * (12 - i) / 12;
               int oh = sheet.height * (12 - i) / 12;
               g.setColor(new Color(200, 180, 110, 4));
               g.fillOval(sheet.x + (sheet.width - ow) / 2, sheet.y + (sheet.height - oh) / 2, ow, oh);
            }
         }
      }
      // The outer edges curl down a little to the blocks.
      for (int i = 0; i < 8; i++) {
         g.setColor(new Color(SPINE.getRed(), SPINE.getGreen(), SPINE.getBlue(), (8 - i) * 4));
         g.fillRect(book.x + i, book.y, 1, book.height);
         g.fillRect(book.x + book.width - 1 - i, book.y, 1, book.height);
      }
      if (two) {
         // The spine: shading that deepens toward the fold, following the pages' bow.
         for (int i = 0; i < 26; i++) {
            int a = (26 - i) * 3;
            g.setColor(new Color(SPINE.getRed(), SPINE.getGreen(), SPINE.getBlue(), a / 2));
            g.fillRect(fold - i - 1, (int) Math.round(book.y + sag(fold - i - 1, fold, zone)), 1, book.height);
            g.fillRect(fold + i, (int) Math.round(book.y + sag(fold + i, fold, zone)), 1, book.height);
         }
         g.setColor(new Color(SPINE.getRed(), SPINE.getGreen(), SPINE.getBlue(), 110));
         g.drawLine(fold, book.y + SAG, fold, book.y + SAG + book.height - 1);
      }
   }

   private void paintRead(Graphics2D g, Rectangle[] sheets, Rectangle[] text) {
      this.anchors.clear();
      int lh = this.lineHeight();
      int lines = Math.max(1, text[0].height / lh);
      if (!this.chapterShown()) {
         String ref = Books.NAMES[this.shelf.book] + " " + this.shelf.chapter;
         if (this.loadError != null) {
            this.centered(g, text[0], ref, this.loadError, "Try again");
            this.hits.add(new Hit(this.lastButton, () -> this.open(this.shelf.book, this.shelf.chapter, this.landAtEnd), 0));
         } else {
            this.centered(g, text[0], "Turning to " + ref + "...", "from bible-api.com", null);
         }
         return;
      }
      Font body = this.body();
      Font small = new Font("SansSerif", Font.BOLD, Math.max(9, Shelf.SIZES[this.shelf.size] * 6 / 10));
      Font numeral = new Font("Serif", Font.BOLD, Shelf.SIZES[this.shelf.size] * 3);
      Font title = new Font("Serif", Font.BOLD, Shelf.SIZES[this.shelf.size] * 17 / 10);
      FontMetrics bodyMetrics = g.getFontMetrics(body);
      Chapter beside = this.shelf.compare.isEmpty() ? null : this.other;
      String key = this.chapter.title() + "/" + this.chapter.translation + "/" + (beside == null ? "" : beside.translation + "/" + sheets.length)
         + "/" + this.shelf.size + "/" + text[0].width + "/" + lines;
      if (!key.equals(this.pagesKey)) {
         this.pages = beside == null
            ? Layout.paginate(this.chapter, bodyMetrics, g.getFontMetrics(small), g.getFontMetrics(numeral), text[0].width, lines)
            : Layout.parallel(this.chapter, beside, bodyMetrics, g.getFontMetrics(small), g.getFontMetrics(numeral), text[0].width, lines,
               sheets.length == 1 ? g.getFontMetrics(body.deriveFont(Font.ITALIC)) : null);
         if (!this.pagesKey.isEmpty()) {
            // Set again (another size, window or side by side): find the place again by its verse.
            this.spread = -1;
         }
         this.pagesKey = key;
      }
      int per = sheets.length;
      if (this.spread < 0 || this.spread >= this.pages.size()) {
         int page = this.landAtEnd ? this.pages.size() - 1 : Layout.pageOf(this.pages, this.shelf.verse);
         this.spread = page - page % per;
         this.landAtEnd = false;
         this.placeChanged();
      } else if (this.spread % per != 0) {
         this.spread -= this.spread % per;
      }

      if (this.foundVerse > 0 && this.foundAt == 0) {
         // The glow starts when the page shows, not when it was asked for (a fetch can take seconds).
         this.foundAt = System.currentTimeMillis();
         this.glowTimer.start();
      }
      int space = bodyMetrics.stringWidth(" ");
      Font altBody = body.deriveFont(Font.ITALIC);
      this.findAnchors(text, per, beside != null && per == 2, lh);
      int[] band = null;
      if (this.readingOn) {
         this.syncReading();
         int[][] rows = Layout.readingLines(this.pages, this.spread, per);
         band = this.readable() && this.readLine < rows.length ? rows[this.readLine] : null;
      }
      for (int s = 0; s < per; s++) {
         int index = this.spread + s;
         Rectangle area = text[s];
         if (index >= this.pages.size()) {
            this.paintChapterEnd(g, area);
            continue;
         }
         Layout.Page page = this.pages.get(index);
         this.runningHead(g, sheets[s], area, s, per, page);
         if (band != null && band[0] == s) {
            // Read on's band, behind the words of the line being read, with a red mark in the margin beside it.
            int top = area.y + band[1] * lh;
            g.setColor(new Color(GOLD.getRed(), GOLD.getGreen(), GOLD.getBlue(), this.shelf.night ? 60 : 85));
            g.fillRoundRect(area.x - 6, top + 2, area.width + 12, lh, 10, 10);
            g.setColor(RUBRIC);
            int mx = per == 2 && s == 1 ? area.x + area.width + 9 : area.x - 9;
            int dir = per == 2 && s == 1 ? -1 : 1;
            int my = top + 2 + lh / 2;
            g.fillPolygon(new int[]{mx - dir * 5, mx + dir * 2, mx - dir * 5}, new int[]{my - 5, my, my + 5}, 3);
         }
         for (Layout.Run run : page.runs) {
            int top = area.y + run.line * lh;
            int base = top + lh * 3 / 4;
            int x = area.x + run.x;
            switch (run.kind) {
               case Layout.TITLE: {
                  g.setFont(title);
                  g.setColor(INK);
                  int tw = g.getFontMetrics().stringWidth(run.text);
                  int ty = area.y + lh * 2 - lh / 4;
                  g.drawString(run.text, area.x + (area.width - tw) / 2, ty);
                  g.setColor(RUBRIC);
                  int mid = area.x + area.width / 2;
                  g.drawLine(mid - 40, ty + 12, mid - 6, ty + 12);
                  g.fillOval(mid - 3, ty + 9, 6, 6);
                  g.drawLine(mid + 6, ty + 12, mid + 40, ty + 12);
                  break;
               }
               case Layout.NUMERAL:
                  g.setFont(numeral);
                  g.setColor(RUBRIC);
                  g.drawString(run.text, x, top + lh * 2 - lh / 4);
                  break;
               case Layout.VERSE_NUMBER:
                  this.word(g, run, x, top, lh, space);
                  g.setFont(small);
                  g.setColor(RUBRIC);
                  g.drawString(run.text, x, base - Shelf.SIZES[this.shelf.size] * 4 / 10);
                  break;
               case Layout.ALT_WORD:
                  this.word(g, run, x, top, lh, space);
                  g.setFont(altBody);
                  g.setColor(ALT_INK);
                  g.drawString(run.text, x, base);
                  break;
               default:
                  this.word(g, run, x, top, lh, space);
                  g.setFont(body);
                  g.setColor(INK);
                  g.drawString(run.text, x, base);
            }
         }
         if (band != null && s <= band[0]) {
            // The lines already read soften, so the eye stays on the band and what is below it.
            int faded = s < band[0] ? area.height : band[1] * lh + 2;
            g.setColor(new Color(PAPER.getRed(), PAPER.getGreen(), PAPER.getBlue(), 110));
            g.fillRect(area.x - 4, area.y, area.width + 8, faded);
         }
      }
      this.paintInk(g, sheets, lh);
   }

   /**
    * Finds the words on the open pages a stroke can belong to, counting each verse's words (and its number) from the
    * chapter's first page, so a word keeps its place in its verse on any page. Side by side on two pages, only the
    * open translation's pages count.
    */
   private void findAnchors(Rectangle[] text, int per, boolean pairs, int lh) {
      this.anchors.clear();
      int most = 0;
      for (Layout.Page page : this.pages) {
         most = Math.max(most, page.lastVerse);
      }
      this.wordsIn = new int[most + 2];
      for (int p = 0; p < this.pages.size(); p += pairs ? 2 : 1) {
         boolean shown = p >= this.spread && p < this.spread + per;
         for (Layout.Run run : this.pages.get(p).runs) {
            if ((run.kind == Layout.WORD || run.kind == Layout.VERSE_NUMBER) && run.verse > 0 && run.verse < this.wordsIn.length) {
               int word = this.wordsIn[run.verse]++;
               if (shown) {
                  Rectangle area = text[p - this.spread];
                  this.anchors.add(new int[]{run.verse, word, area.x + run.x, area.y + run.line * lh, area.x, area.x + area.width});
               }
            }
         }
      }
   }

   /**
    * The strokes written on the open pages, and the one being drawn, each kept to the page it is on, so a note that
    * its words have moved away from (a larger text size) runs off the page's edge rather than over the desk.
    */
   private void paintInk(Graphics2D g, Rectangle[] sheets, int lh) {
      for (Ink.Stroke s : Ink.of(this.shelf.ink, this.shelf.book, this.shelf.chapter)) {
         int[] a = this.anchorOf(s);
         if (a != null) {
            this.stroke(g, sheets, s.at(Ink.from(s.side, a), a[3], lh), s.points.length, s.pen, lh);
         }
      }
      if (this.drawing != null) {
         this.stroke(g, sheets, this.drawing, this.drawn, this.penKind, lh);
      }
   }

   /** One pen stroke through n coordinates of xy, on the page its first point is on: thin ink, red ink, or a broad see-through marker. */
   private void stroke(Graphics2D g0, Rectangle[] sheets, int[] xy, int n, int pen, int lh) {
      if (n < 4) {
         return;
      }
      Rectangle sheet = sheets[sheets.length == 2 && xy[0] >= sheets[1].x ? 1 : 0];
      Graphics2D g = (Graphics2D) g0.create();
      g.clipRect(sheet.x, sheet.y, sheet.width, sheet.height);
      boolean marker = pen == 2;
      g.setStroke(new java.awt.BasicStroke(marker ? lh * 0.8f : Math.max(2f, lh / 10f), java.awt.BasicStroke.CAP_ROUND, java.awt.BasicStroke.JOIN_ROUND));
      g.setColor(marker ? (this.shelf.night ? new Color(216, 180, 94, 80) : new Color(242, 201, 76, 120)) : pen == 1 ? RUBRIC : INK);
      Path2D path = new Path2D.Double();
      path.moveTo(xy[0], xy[1]);
      for (int i = 2; i < n; i += 2) {
         path.lineTo(xy[i], xy[i + 1]);
      }
      g.draw(path);
      g.dispose();
   }

   /** The highlight or hover tint behind a word, and its click area. */
   private void word(Graphics2D g, Layout.Run run, int x, int top, int lh, int space) {
      boolean marked = this.shelf.isMarked(this.shelf.book, this.shelf.chapter, run.verse);
      if (marked || run.verse == this.hoverVerse) {
         g.setColor(marked ? MARK : HOVER);
         g.fillRect(x - 1, top + 3, run.width + space + 1, lh - 4);
      }
      if (run.verse == this.foundVerse && this.foundAt > 0) {
         float t = Math.min(1f, (System.currentTimeMillis() - this.foundAt) / (float) this.glowMs);
         g.setColor(new Color(GOLD.getRed(), GOLD.getGreen(), GOLD.getBlue(), Math.round(200 * (1 - t * t))));
         g.fillRect(x - 1, top + 3, run.width + space + 1, lh - 4);
      }
      int verse = run.verse;
      this.hits.add(new Hit(new Rectangle(x - 1, top, run.width + space + 1, lh), () -> this.toggleMark(verse), verse));
   }

   private void runningHead(Graphics2D g, Rectangle sheet, Rectangle area, int side, int per, Layout.Page page) {
      g.setFont(HEAD);
      g.setColor(MUTED);
      String ref = Books.NAMES[this.shelf.book].toUpperCase() + " " + this.shelf.chapter + ":" + page.firstVerse
         + (page.lastVerse > page.firstVerse ? "-" + page.lastVerse : "");
      FontMetrics fm = g.getFontMetrics();
      int x = per == 2 && side == 0 ? area.x : area.x + area.width - fm.stringWidth(ref);
      g.drawString(ref, x, sheet.y + 24);
      String folio = (this.spread + side + 1) + " / " + this.pages.size();
      int folioX = area.x + (area.width - fm.stringWidth(folio)) / 2;
      g.drawString(folio, folioX, sheet.y + sheet.height - 14);
      if (!this.penInBar() && side == per - 1) {
         // A toolbar with no room for the pen leaves it at the foot of the last page, left of the page number and clear of the ribbons' ends.
         String label = "✎ PEN";
         int px = folioX - 16 - fm.stringWidth(label);
         if (px >= sheet.x + 66) {
            this.headLink(g, label, px, sheet.y + sheet.height - 14, this::togglePen);
         }
      }
      if (this.page != null && side == per - 1) {
         // SEND sits right of the last page's number, clear of the ribbons' ends; it names the verse highlighted last.
         String label = "SEND" + (this.picked > 0 ? " " + this.shelf.chapter + ":" + this.picked : "") + " ➚";
         int sx = folioX + fm.stringWidth(folio) + 16;
         if (sx + fm.stringWidth(label) <= sheet.x + sheet.width - 66) {
            this.headLink(g, label, sx, sheet.y + sheet.height - 14, this::send);
         }
      }
      String compare = this.shelf.compare.toUpperCase();
      // The head's free stretch for READ ON: on two pages the left page's, right of its place; on one page between its two ends.
      int from = per == 2 ? x + fm.stringWidth(ref) : area.x;
      int to = per == 2 ? area.x + area.width : x;
      if (!compare.isEmpty()) {
         // Side by side, each page names its translation; on one page the second, in italics, follows each verse.
         String tag = per == 2 ? (side == 0 ? this.shelf.translation.toUpperCase() : compare) : this.shelf.translation.toUpperCase() + " + " + compare;
         int tx = per == 2 && side == 0 ? area.x + area.width - fm.stringWidth(tag) : area.x;
         this.headLink(g, tag + " ⇄", tx, sheet.y + 24, this::cycleCompare);
         from = per == 2 ? from : tx + fm.stringWidth(tag + " ⇄");
         to = per == 2 ? tx : to;
      } else if (per == 1 || side == 1) {
         String open = this.shelf.translation.toUpperCase();
         g.drawString(open, area.x, sheet.y + 24);
         int cx = area.x + fm.stringWidth(open + "   ");
         this.headLink(g, "⇄ COMPARE", cx, sheet.y + 24, this::cycleCompare);
         from = cx + fm.stringWidth("⇄ COMPARE");
      }
      if (per == 1) {
         // The open ribbon hangs over the middle of a single page's head: the larger stretch beside it.
         int ribbon = sheet.x + sheet.width / 2;
         if (ribbon - 16 - from >= to - ribbon - 24) {
            to = ribbon - 16;
         } else {
            from = ribbon + 24;
         }
      }
      if (side == 0) {
         // Read on starts from the first open page's head; the short form on a narrow page with a long place.
         for (String label : this.readingOn ? new String[]{"■ STOP", "■"} : new String[]{"▸ READ ON", "▸ READ", "▸"}) {
            int w = fm.stringWidth(label);
            if (to - from - 20 >= w) {
               this.headLink(g, label, (from + to - w) / 2, sheet.y + 24, this::toggleReadOn);
               break;
            }
         }
      }
   }

   /** Red running-head (or foot) text that does what a key does: C sets another translation beside the open one, W takes up the pen. */
   private void headLink(Graphics2D g, String label, int x, int base, Runnable action) {
      FontMetrics fm = g.getFontMetrics();
      Rectangle r = new Rectangle(x - 4, base - fm.getAscent() - 5, fm.stringWidth(label) + 8, fm.getHeight() + 8);
      g.setColor(this.over(r) ? HOVER : PAPER);
      g.fillRoundRect(r.x, r.y, r.width, r.height, 8, 8);
      g.setColor(RUBRIC);
      g.drawString(label, x, base);
      g.setColor(MUTED);
      this.hits.add(new Hit(r, action, 0));
   }

   /** The facing page after a chapter's last page: what comes next. */
   private void paintChapterEnd(Graphics2D g, Rectangle area) {
      int ordinal = Books.ordinal(this.shelf.book, this.shelf.chapter) + 1;
      String next = ordinal < Books.TOTAL ? Books.NAMES[Books.bookOf(ordinal)] + " " + Books.chapterOf(ordinal) : null;
      if (next == null) {
         this.centered(g, area, "The end", "Revelation is the last book", null);
         return;
      }
      Plan plan = this.shelf.plan;
      int index = plan == null ? -1 : plan.indexOf(this.shelf.book, this.shelf.chapter);
      BitSet done = this.shelf.planDone();
      if (index >= 0 && done.get(index) && plan.dayStart(plan.dayOf(index) + 1) - 1 == index && plan.dayDone(done, plan.dayOf(index))) {
         // The last chapter of a plan's day: the day is done, and the next one's reading follows.
         int day = plan.dayOf(index);
         String then = day + 1 < plan.days ? "Day " + (day + 2) + ": " + plan.reading(day + 1) : "That was the plan's last day";
         this.centered(g, area, "Day " + (day + 1) + " of " + plan.days + " done", then, "Next chapter \u203a");
      } else {
         this.centered(g, area, "Next: " + next, "Turn the page to keep reading", "Next chapter \u203a");
      }
      this.hits.add(new Hit(this.lastButton, () -> this.turn(true, this::nextChapter), 0));
   }

   private Rectangle lastButton;

   /** A clickable area for {@link LearnView}. */
   void hit(Rectangle area, Runnable action) {
      this.hits.add(new Hit(area, action, 0));
   }

   boolean over(Rectangle area) {
      return area.contains(this.mouseX, this.mouseY);
   }

   /** A heading and a line centered in an area. */
   void centeredNote(Graphics2D g, Rectangle area, String heading, String line) {
      this.centered(g, area, heading, line, null);
   }

   /** A heading, a line and an optional button, centered in an area; the button's bounds go to lastButton. */
   private void centered(Graphics2D g, Rectangle area, String heading, String line, String button) {
      int cy = area.y + area.height / 2 - 30;
      g.setFont(new Font("Serif", Font.BOLD, 22));
      g.setColor(INK);
      FontMetrics fm = g.getFontMetrics();
      g.drawString(heading, area.x + (area.width - fm.stringWidth(heading)) / 2, cy);
      g.setFont(new Font("Serif", Font.ITALIC, 15));
      g.setColor(MUTED);
      fm = g.getFontMetrics();
      line = fit(fm, line, area.width);
      g.drawString(line, area.x + (area.width - fm.stringWidth(line)) / 2, cy + 28);
      if (button != null) {
         g.setFont(UI);
         int bw = g.getFontMetrics().stringWidth(button) + 28;
         this.lastButton = new Rectangle(area.x + (area.width - bw) / 2, cy + 46, bw, 30);
         this.pill(g, this.lastButton, button, RUBRIC, ON_RUBRIC);
      }
   }

   void pill(Graphics2D g, Rectangle r, String label, Color fill, Color ink) {
      boolean over = r.contains(this.mouseX, this.mouseY);
      g.setColor(over ? fill.brighter() : fill);
      g.fillRoundRect(r.x, r.y, r.width, r.height, r.height, r.height);
      g.setColor(ink);
      g.setFont(UI);
      FontMetrics fm = g.getFontMetrics();
      g.drawString(label, r.x + (r.width - fm.stringWidth(label)) / 2, r.y + (r.height + fm.getAscent() - fm.getDescent()) / 2);
   }

   /** Each ribbon's colour and its sheen, in {@link Shelf#RIBBONS} order. */
   private static final Color[][] RIBBON_COLORS = {
      {new Color(0x7d1d22), new Color(0xa8323a)}, {new Color(0x9a7424), new Color(0xcda24c)}, {new Color(0x24533f), new Color(0x3f7f60)}};

   /**
    * The ribbons: the open one hangs over the top of the page; the others' ends hang out of the page block at the
    * foot, on the left for a place before this one and on the right for one after. Tapping an end opens its place.
    */
   private void paintRibbons(Graphics2D g, Rectangle[] sheets) {
      Rectangle first = sheets[0];
      Rectangle last = sheets[sheets.length - 1];
      int open = this.shelf.ribbon;
      int top = last.x + last.width / 2 - 7;
      this.ribbonStrip(g, open, top, last.y - 4, 36);
      this.hits.add(new Hit(new Rectangle(top - 8, last.y - 4, 30, 44),
         () -> this.say(Shelf.RIBBONS[open] + " ribbon: your place. Tap another ribbon's end to read there", 3600), 0));
      long here = Books.ordinal(this.shelf.book, this.shelf.chapter) * 1000L + this.shelf.verse;
      int foot = first.y + first.height;
      int lefts = 0;
      int rights = 0;
      Rectangle flagAt = null;
      String flag = null;
      for (int r = 0; r < Shelf.RIBBONS.length; r++) {
         if (r == open) {
            continue;
         }
         int[] at = this.shelf.ribbonPlace(r);
         boolean before = Books.ordinal(at[0], at[1]) * 1000L + at[2] < here;
         int x = before ? first.x + 14 + 22 * lefts++ : last.x + last.width - 28 - 22 * rights++;
         // A shadow on the page under the end, as it lies over the foot.
         g.setColor(new Color(0, 0, 0, 40));
         g.fillRect(x + 2, foot - 24, 14, 34);
         this.ribbonStrip(g, r, x, foot - 26, 38);
         Rectangle area = new Rectangle(x - 8, foot - 34, 30, 48);
         int ribbon = r;
         this.hits.add(new Hit(area, () -> this.takeRibbon(ribbon), 0));
         if (this.over(area)) {
            flagAt = area;
            flag = Shelf.RIBBONS[r] + " ribbon: " + new Passage(at[0], at[1], at[2]).name() + " ›";
         }
      }
      if (flag != null) {
         g.setFont(UI);
         int w = g.getFontMetrics().stringWidth(flag) + 24;
         int x = Math.max(first.x + 4, Math.min(last.x + last.width - 4 - w, flagAt.x + flagAt.width / 2 - w / 2));
         this.pill(g, new Rectangle(x, flagAt.y - 32, w, 30), flag, BUTTON, BUTTON_TEXT);
      }
   }

   /** A ribbon of length len hanging down from (x, y), its end cut in a fork. */
   private void ribbonStrip(Graphics2D g, int r, int x, int y, int len) {
      g.setColor(RIBBON_COLORS[r][0]);
      g.fillPolygon(new int[]{x, x + 14, x + 14, x + 7, x}, new int[]{y, y, y + len, y + len - 6, y + len}, 5);
      g.setColor(RIBBON_COLORS[r][1]);
      g.fillRect(x + 2, y, 4, len - 4);
   }

   /** Leaves the open ribbon here and opens another's place, turning toward it when its chapter is already fetched. */
   private void takeRibbon(int r) {
      if (r == this.shelf.ribbon) {
         return;
      }
      String left = Shelf.RIBBONS[this.shelf.ribbon].toLowerCase();
      String place = new Passage(this.shelf.book, this.shelf.chapter, this.shelf.verse).name();
      int[] at = this.shelf.ribbonPlace(r);
      boolean forward = Books.ordinal(at[0], at[1]) * 1000L + at[2] > Books.ordinal(this.shelf.book, this.shelf.chapter) * 1000L + this.shelf.verse;
      this.closeGoTo();
      this.turn(forward, () -> {
         this.shelf.takeRibbon(r);
         this.open(this.shelf.book, this.shelf.chapter, false);
         this.spread = -1;
         this.shelf.save();
      });
      this.say(Shelf.RIBBONS[r] + " ribbon: " + new Passage(at[0], at[1], at[2]).name() + " (" + left + " keeps " + place + ")", 3600);
   }

   private void paintBooks(Graphics2D g, Rectangle[] sheets, Rectangle[] text) {
      int[] ot = range(0, Books.NEW_TESTAMENT);
      int[] nt = range(Books.NEW_TESTAMENT, Books.IDS.length);
      if (sheets.length == 2) {
         this.bookList(g, text[0], "Old Testament", ot, 2);
         this.bookList(g, text[1], "New Testament", nt, 2);
      } else {
         // One page: the toolbar has no room for Plan, so the contents lead to the reading plans.
         boolean roomy = text[0].height >= ROOMY_HEIGHT;
         Rectangle list = new Rectangle(text[0].x, text[0].y, text[0].width, text[0].height - (roomy ? 78 : 40));
         this.bookList(g, list, "Books", range(0, Books.IDS.length), 3);
         g.setFont(UI);
         String label = (this.shelf.plan != null ? "Your reading plan" : "Reading plans") + " \u203a";
         Rectangle plans = new Rectangle(list.x, list.y + list.height + 8, g.getFontMetrics().stringWidth(label) + 30, 30);
         this.pill(g, plans, label, RUBRIC, ON_RUBRIC);
         this.hits.add(new Hit(plans, this::showPlan, 0));
         String heart = "By heart \u203a";
         Rectangle learning = new Rectangle(plans.x + plans.width + 8, plans.y, g.getFontMetrics().stringWidth(heart) + 30, 30);
         this.pill(g, learning, heart, PAPER_EDGE, INK);
         this.hits.add(new Hit(learning, this::showLearn, 0));
         if (roomy) {
            // A phone has no D, - or + key: night pages and the text size get a row of their own.
            int y2 = plans.y + 38;
            String light = this.shelf.night ? "Day pages" : "Night pages";
            Rectangle lamp = new Rectangle(list.x, y2, g.getFontMetrics().stringWidth(light) + 30, 30);
            this.pill(g, lamp, light, PAPER_EDGE, INK);
            this.hits.add(new Hit(lamp, this::toggleNight, 0));
            String[] sizes = {"A−", "A+"};
            int x = lamp.x + lamp.width + 8;
            for (int i = 0; i < 2; i++) {
               int step = i == 0 ? -1 : 1;
               boolean can = this.shelf.size + step >= 0 && this.shelf.size + step < Shelf.SIZES.length;
               Rectangle size = new Rectangle(x, y2, g.getFontMetrics().stringWidth(sizes[i]) + 30, 30);
               this.pill(g, size, sizes[i], can ? PAPER_EDGE : CHIP, can ? INK : MUTED);
               if (can) {
                  this.hits.add(new Hit(size, () -> {
                     this.resize(step);
                     // The contents look the same at every size, so say what changed.
                     this.say("Text size " + (this.shelf.size + 1) + " of " + Shelf.SIZES.length);
                  }, 0));
               }
               x += size.width + 8;
            }
         } else {
            // Night pages too, shortened or left to D when the page is too narrow for it.
            int room = list.x + list.width - (learning.x + learning.width + 8) - 30;
            String light = this.shelf.night ? "Day pages" : "Night pages";
            if (g.getFontMetrics().stringWidth(light) > room) {
               light = this.shelf.night ? "Day" : "Night";
            }
            if (g.getFontMetrics().stringWidth(light) <= room) {
               Rectangle lamp = new Rectangle(learning.x + learning.width + 8, plans.y, g.getFontMetrics().stringWidth(light) + 30, 30);
               this.pill(g, lamp, light, PAPER_EDGE, INK);
               this.hits.add(new Hit(lamp, this::toggleNight, 0));
            }
         }
      }
      g.setFont(HEAD);
      g.setColor(MUTED);
      String total = commas(this.shelf.readCount()) + " OF 1,189 CHAPTERS READ";
      g.drawString(total, text[0].x, sheets[0].y + 24);
      if (this.shelf.markCount() > 0) {
         String marks = this.shelf.markCount() + (this.shelf.markCount() == 1 ? " HIGHLIGHT (M)" : " HIGHLIGHTS (M)");
         Rectangle last = text[text.length - 1];
         g.drawString(marks, last.x + last.width - g.getFontMetrics().stringWidth(marks), sheets[0].y + 24);
      }
   }

   private static int[] range(int from, int to) {
      int[] r = new int[to - from];
      for (int i = 0; i < r.length; i++) {
         r[i] = from + i;
      }
      return r;
   }

   /** Book names in columns, each with a thin bar of how much of it has been read. */
   private void bookList(Graphics2D g, Rectangle area, String heading, int[] books, int columns) {
      g.setFont(new Font("Serif", Font.BOLD, 17));
      g.setColor(RUBRIC);
      g.drawString(heading, area.x, area.y + 14);
      int top = area.y + 28;
      int rows = Math.max(20, (books.length + columns - 1) / columns);
      int rowH = Math.max(14, Math.min(30, (area.y + area.height - top) / rows));
      int colW = area.width / columns;
      Font name = new Font("Serif", Font.PLAIN, Math.min(15, Math.max(11, rowH - 6)));
      for (int i = 0; i < books.length; i++) {
         int b = books[i];
         int x = area.x + (i / rows) * colW;
         int y = top + (i % rows) * rowH;
         Rectangle r = new Rectangle(x - 3, y, colW - 6, rowH);
         boolean over = r.contains(this.mouseX, this.mouseY);
         if (over) {
            g.setColor(HOVER);
            g.fillRect(r.x, r.y, r.width, r.height);
         }
         g.setFont(name);
         // A long name (Song of Solomon, 2 Thessalonians) is set smaller rather than run into the next column.
         while (g.getFont().getSize() > 10 && g.getFontMetrics().stringWidth(Books.NAMES[b]) > colW - 8) {
            g.setFont(name.deriveFont(g.getFont().getSize() - 1f));
         }
         g.setColor(b == this.shelf.book ? RUBRIC : INK);
         g.drawString(Books.NAMES[b], x, y + rowH - 7);
         int read = this.shelf.readCount(b);
         int barW = colW - 16;
         g.setColor(PAPER_EDGE);
         g.fillRect(x, y + rowH - 4, barW, 2);
         if (read > 0) {
            g.setColor(read == Books.CHAPTERS[b] ? GOLD : RUBRIC);
            g.fillRect(x, y + rowH - 4, Math.max(2, barW * read / Books.CHAPTERS[b]), 2);
         }
         this.hits.add(new Hit(r, () -> this.showChapters(b), 0));
      }
   }

   private void paintChapters(Graphics2D g, Rectangle[] sheets, Rectangle[] text) {
      int b = this.pickedBook;
      Rectangle info = text[0];
      Rectangle grid = sheets.length == 2 ? text[1] : new Rectangle(text[0].x, text[0].y + 150, text[0].width, text[0].height - 150);
      g.setFont(HEAD);
      g.setColor(MUTED);
      g.drawString(b < Books.NEW_TESTAMENT ? "OLD TESTAMENT" : "NEW TESTAMENT", info.x, sheets[0].y + 24);
      g.setFont(new Font("Serif", Font.BOLD, 30));
      g.setColor(INK);
      g.drawString(Books.NAMES[b], info.x, info.y + 34);
      int read = this.shelf.readCount(b);
      g.setFont(new Font("Serif", Font.ITALIC, 15));
      g.setColor(MUTED);
      g.drawString(Books.CHAPTERS[b] == 1 ? (read == 1 ? "One chapter, read" : "One chapter") : Books.CHAPTERS[b] + " chapters, " + read + " read", info.x, info.y + 60);
      int start = this.startChapter(b);
      g.setFont(UI);
      String go = (read == 0 || read == Books.CHAPTERS[b] ? "Start reading" : "Continue at " + start) + " \u203a";
      Rectangle goButton = new Rectangle(info.x, info.y + 80, g.getFontMetrics().stringWidth(go) + 30, 32);
      this.pill(g, goButton, go, RUBRIC, ON_RUBRIC);
      this.hits.add(new Hit(goButton, () -> this.open(b, start, false), 0));
      String save = "Save as a web page";
      Rectangle saveButton = new Rectangle(goButton.x + goButton.width + 10, goButton.y, g.getFontMetrics().stringWidth(save) + 30, 32);
      this.pill(g, saveButton, save, PAPER_EDGE, INK);
      this.hits.add(new Hit(saveButton, () -> this.showSave(b), 0));
      if (sheets.length == 2) {
         g.setFont(new Font("Serif", Font.ITALIC, 14));
         g.setColor(MUTED);
         String[] notes = {"Filled squares are chapters you have", "read to their last page. Pick any", "chapter to open it.", "", "Esc goes back to the books."};
         for (int i = 0; i < notes.length; i++) {
            g.drawString(notes[i], info.x, info.y + 150 + i * 20);
         }
      }

      int n = Books.CHAPTERS[b];
      int cell = 46;
      while (cell > 18) {
         int cols = Math.max(1, grid.width / cell);
         if (((n + cols - 1) / cols) * cell <= grid.height) {
            break;
         }
         cell--;
      }
      int cols = Math.max(1, grid.width / cell);
      Font num = new Font("SansSerif", Font.BOLD, Math.max(9, cell / 3));
      g.setFont(num);
      FontMetrics fm = g.getFontMetrics();
      for (int c = 1; c <= n; c++) {
         int x = grid.x + ((c - 1) % cols) * cell;
         int y = grid.y + ((c - 1) / cols) * cell;
         Rectangle r = new Rectangle(x + 2, y + 2, cell - 4, cell - 4);
         boolean isRead = this.shelf.isRead(b, c);
         boolean here = b == this.shelf.book && c == this.shelf.chapter;
         boolean over = r.contains(this.mouseX, this.mouseY);
         g.setColor(isRead ? (over ? RUBRIC.brighter() : RUBRIC) : (over ? HOVER : PAPER));
         g.fillRoundRect(r.x, r.y, r.width, r.height, 6, 6);
         g.setColor(isRead ? RUBRIC : PAPER_EDGE);
         g.drawRoundRect(r.x, r.y, r.width, r.height, 6, 6);
         if (here) {
            g.setColor(GOLD);
            g.drawRoundRect(r.x - 1, r.y - 1, r.width + 2, r.height + 2, 7, 7);
            g.drawRoundRect(r.x - 2, r.y - 2, r.width + 4, r.height + 4, 8, 8);
         }
         String label = String.valueOf(c);
         g.setColor(isRead ? ON_RUBRIC : INK);
         g.drawString(label, r.x + (r.width - fm.stringWidth(label)) / 2, r.y + (r.height + fm.getAscent() - fm.getDescent()) / 2);
         int chosen = c;
         this.hits.add(new Hit(r, () -> this.open(b, chosen, false), 0));
      }
   }

   private void paintSave(Graphics2D g, Rectangle[] sheets, Rectangle[] text) {
      int b = this.pickedBook;
      Rectangle area = text[0];
      g.setFont(HEAD);
      g.setColor(MUTED);
      g.drawString("SAVE AS A WEB PAGE", area.x, sheets[0].y + 24);
      g.setFont(new Font("Serif", Font.BOLD, 26));
      g.setColor(INK);
      g.drawString(Books.NAMES[b], area.x, area.y + 30);
      g.setFont(new Font("Serif", Font.ITALIC, 14));
      g.setColor(MUTED);
      g.drawString(BibleApi.TRANSLATION_NAMES[BibleApi.translationIndex(this.shelf.translation)] + " (T changes it)", area.x, area.y + 52);

      int y = area.y + 78;
      this.stepper(g, area.x, y, "From chapter", this.saveFrom, d -> {
         this.saveFrom = Math.max(1, Math.min(Books.CHAPTERS[b], this.saveFrom + d));
         this.saveTo = Math.max(this.saveTo, this.saveFrom);
      });
      this.stepper(g, area.x, y + 38, "To chapter", this.saveTo, d -> {
         this.saveTo = Math.max(1, Math.min(Books.CHAPTERS[b], this.saveTo + d));
         this.saveFrom = Math.min(this.saveFrom, this.saveTo);
      });
      this.check(g, area.x, y + 86, "One file for all the chapters", this.saveOneFile, () -> this.saveOneFile = !this.saveOneFile);
      this.check(g, area.x, y + 114, "Chapter headings and verse numbers", this.saveNumbers, () -> this.saveNumbers = !this.saveNumbers);

      int count = this.saveTo - this.saveFrom + 1;
      String file = this.saveOneFile || count == 1 ? DownloadManager.stem(b) + (this.saveOneFile ? "" : String.valueOf(this.saveFrom)) + ".html" : count + " files, " + DownloadManager.stem(b) + this.saveFrom + ".html ...";
      g.setFont(UI);
      String label = this.saving ? "Saving..." : "Save " + (count == 1 ? "1 chapter" : count + " chapters");
      Rectangle button = new Rectangle(area.x, y + 146, g.getFontMetrics().stringWidth(label) + 30, 32);
      this.pill(g, button, label, this.saving ? MUTED : RUBRIC, ON_RUBRIC);
      if (!this.saving) {
         this.hits.add(new Hit(button, this::startSave, 0));
      }
      g.setFont(new Font("Serif", Font.ITALIC, 13));
      g.setColor(MUTED);
      g.drawString(file, button.x + button.width + 12, button.y + 21);

      // The original app's progress bar: red, filling green.
      Rectangle bar = new Rectangle(area.x, y + 194, Math.min(area.width, 340), 18);
      g.setColor(new Color(0xc0392b));
      g.fillRoundRect(bar.x, bar.y, bar.width, bar.height, 6, 6);
      g.setColor(new Color(0x2e9e4f));
      g.fillRoundRect(bar.x, bar.y, bar.width * this.savePercent / 100, bar.height, 6, 6);
      g.setColor(Color.WHITE);
      g.setFont(new Font("SansSerif", Font.BOLD, 11));
      g.drawString(this.savePercent + "%", bar.x + 6, bar.y + 13);
      g.setColor(INK);
      g.setFont(new Font("Serif", Font.PLAIN, 13));
      this.wrap(g, this.saveStatus, bar.x, bar.y + 34, area.width, 17);

      Rectangle notes = sheets.length == 2 ? text[1] : new Rectangle(area.x, bar.y + 70, area.width, area.height);
      g.setFont(new Font("Serif", Font.ITALIC, 14));
      g.setColor(MUTED);
      int ny = notes.y + (sheets.length == 2 ? 20 : 0);
      if (this.isBrowser()) {
         ny = this.wrap(g, "Files go to your Downloads folder: the browser saves them for you.", notes.x, ny, notes.width, 20) + 10;
      } else {
         ny = this.wrap(g, "Files go to your Downloads folder:", notes.x, ny, notes.width, 20);
         g.drawString(fitEnd(g.getFontMetrics(), DownloadManager.folder().getPath(), notes.width), notes.x, ny);
         ny += 30;
      }
      ny = this.wrap(g, "Chapters come from bible-api.com, which asks for no more than 15 requests every 30 seconds, so one chapter is fetched every 2 seconds. Luke's 24 chapters take under a minute.", notes.x, ny, notes.width, 20) + 10;
      if (sheets.length == 2) {
         this.wrap(g, "Esc goes back to reading.", notes.x, ny, notes.width, 20);
      }
   }

   private boolean isBrowser() {
      return "/".equals(System.getProperty("user.home"));
   }

   private interface Step {
      void by(int delta);
   }

   private void stepper(Graphics2D g, int x, int y, String label, int value, Step step) {
      g.setFont(new Font("Serif", Font.PLAIN, 15));
      g.setColor(INK);
      g.drawString(label, x, y + 20);
      int bx = x + 112;
      Rectangle minus = new Rectangle(bx, y, 30, 28);
      Rectangle plus = new Rectangle(bx + 86, y, 30, 28);
      this.pill(g, minus, "\u2212", PAPER_EDGE, INK);
      this.pill(g, plus, "+", PAPER_EDGE, INK);
      g.setFont(new Font("Serif", Font.BOLD, 18));
      g.setColor(INK);
      String v = String.valueOf(value);
      g.drawString(v, bx + 58 - g.getFontMetrics().stringWidth(v) / 2, y + 21);
      if (!this.saving) {
         this.hits.add(new Hit(minus, () -> step.by(-1), 0));
         this.hits.add(new Hit(plus, () -> step.by(1), 0));
      }
   }

   private void check(Graphics2D g, int x, int y, String label, boolean on, Runnable toggle) {
      g.setColor(on ? RUBRIC : PAPER);
      g.fillRoundRect(x, y, 18, 18, 4, 4);
      g.setColor(on ? RUBRIC : MUTED);
      g.drawRoundRect(x, y, 18, 18, 4, 4);
      if (on) {
         g.setColor(ON_RUBRIC);
         g.drawLine(x + 4, y + 9, x + 8, y + 13);
         g.drawLine(x + 8, y + 13, x + 14, y + 5);
         g.drawLine(x + 4, y + 10, x + 8, y + 14);
         g.drawLine(x + 8, y + 14, x + 14, y + 6);
      }
      g.setFont(new Font("Serif", Font.PLAIN, 15));
      g.setColor(INK);
      g.drawString(label, x + 28, y + 14);
      if (!this.saving) {
         this.hits.add(new Hit(new Rectangle(x - 2, y - 4, 28 + g.getFontMetrics().stringWidth(label) + 4, 26), toggle, 0));
      }
   }

   /** Draws text wrapped to a width; returns the y below the last line. */
   int wrap(Graphics2D g, String text, int x, int y, int width, int lh) {
      FontMetrics fm = g.getFontMetrics();
      StringBuilder line = new StringBuilder();
      for (String word : text.split(" ")) {
         String tried = line.length() == 0 ? word : line + " " + word;
         if (fm.stringWidth(tried) > width && line.length() > 0) {
            g.drawString(line.toString(), x, y);
            y += lh;
            line = new StringBuilder(word);
         } else {
            line = new StringBuilder(tried);
         }
      }
      if (line.length() > 0) {
         g.drawString(line.toString(), x, y);
         y += lh;
      }
      return y;
   }

   /** The toolbar under the book. */
   private void paintBar(Graphics2D g, int w, int h) {
      int y = h - BAR + 10;
      int bh = 34;
      if (this.writing()) {
         this.paintPenBar(g, w, y, bh);
      } else if (this.readingOn && this.view == View.READ) {
         this.paintReadBar(g, w, y, bh);
      } else {
         this.paintButtons(g, w, y, bh);
      }

      // A passing message floats just above the toolbar.
      if (this.flash != null) {
         g.setFont(new Font("SansSerif", Font.BOLD, 12));
         FontMetrics fm = g.getFontMetrics();
         String text = fit(fm, this.flash, w - 60);
         int tw = fm.stringWidth(text) + 28;
         int ty = h - BAR - 46;
         g.setColor(new Color(43, 33, 24, 230));
         g.fillRoundRect(w / 2 - tw / 2, ty, tw, 26, 26, 26);
         g.setColor(GOLD);
         g.drawString(text, w / 2 - tw / 2 + 14, ty + 17);
      }
      if (this.goTo != null) {
         this.paintGoTo(g, w, h, y, bh);
      }
   }

   /** The pen's toolbar: turn the page, pick a pen, rub out the last stroke, put the pen down. */
   private void paintPenBar(Graphics2D g, int w, int y, int bh) {
      boolean wide = w >= TWO_PAGE_WIDTH;
      int x = this.barButton(g, 14, y, bh, wide ? "‹ Prev" : "‹", this::previous, true);
      Color[] inks = {INK, RUBRIC, new Color(242, 201, 76)};
      for (int k = 0; k < Ink.PENS.length; k++) {
         // Narrower on a phone, so the bar fits a 340 px screen.
         Rectangle r = new Rectangle(x, y, wide ? 40 : 32, bh);
         boolean picked = k == this.penKind;
         g.setColor(picked ? BUTTON_HOVER : BUTTON);
         g.fillRoundRect(r.x, r.y, r.width, r.height, 10, 10);
         if (picked) {
            g.setColor(GOLD);
            g.drawRoundRect(r.x, r.y, r.width - 1, r.height - 1, 10, 10);
         }
         int cx = r.x + r.width / 2;
         int cy = r.y + r.height / 2;
         g.setColor(PAPER);
         g.fillOval(cx - 12, cy - 12, 24, 24);
         g.setColor(inks[k]);
         int d = k == 2 ? 16 : 10;
         g.fillOval(cx - d / 2, cy - d / 2, d, d);
         int kind = k;
         this.hits.add(new Hit(r, () -> this.pickPen(kind), 0));
         x += r.width + (wide ? 6 : 4);
      }
      int right = this.barButtonRight(g, w - 14, y, bh, wide ? "Next ›" : "›", this::next, true);
      right = this.barButtonRight(g, right, y, bh, "Done", this::togglePen, true);
      right = this.barButtonRight(g, right, y, bh, "Undo", this::undoStroke, true);
      this.barMiddle(g, x, right, y, Ink.PENS[this.penKind] + (this.penKind == 2 ? "" : " pen"), "write in the margin");
   }

   /** Read on's toolbar: turn the page by hand, slower and faster, and Done to stop. */
   private void paintReadBar(Graphics2D g, int w, int y, int bh) {
      boolean wide = w >= TWO_PAGE_WIDTH;
      int x = this.barButton(g, 14, y, bh, wide ? "‹ Prev" : "‹", this::previous, true);
      x = this.barButton(g, x, y, bh, wide ? "Slower" : "−", () -> this.pace(-1), this.shelf.pace > Shelf.MIN_PACE);
      int right = this.barButtonRight(g, w - 14, y, bh, wide ? "Next ›" : "›", this::next, true);
      right = this.barButtonRight(g, right, y, bh, "Done", this::toggleReadOn, true);
      right = this.barButtonRight(g, right, y, bh, wide ? "Faster" : "+", () -> this.pace(1), this.shelf.pace < Shelf.MAX_PACE);
      this.barMiddle(g, x, right, y, this.shelf.pace + (wide ? " words a minute" : " a minute"), wide ? "reading on: the page turns by itself" : "reading on");
   }

   /** A toolbar's middle, between its buttons: what is set, and under it what it does (when there is room). */
   private void barMiddle(Graphics2D g, int x, int right, int y, String top, String sub) {
      int room = right - x - 12;
      if (room >= 60) {
         int mid = (x + right) / 2;
         g.setFont(new Font("Serif", Font.BOLD, 16));
         g.setColor(BUTTON_TEXT);
         top = fit(g.getFontMetrics(), top, room);
         g.drawString(top, mid - g.getFontMetrics().stringWidth(top) / 2, y + 15);
         g.setFont(UI_SMALL);
         g.setColor(new Color(0xb9a888));
         sub = fit(g.getFontMetrics(), sub, room);
         g.drawString(sub, mid - g.getFontMetrics().stringWidth(sub) / 2, y + 31);
      }
   }

   /** The toolbar's buttons and, in the middle, where you are (which opens Go to). */
   private void paintButtons(Graphics2D g, int w, int y, int bh) {
      boolean wide = w >= TWO_PAGE_WIDTH;
      boolean reading = this.view == View.READ;
      g.setFont(UI);
      int x = 14;
      x = this.barButton(g, x, y, bh, wide ? "\u2039 Prev" : "\u2039", this::previous, reading);
      x = this.barButton(g, x, y, bh, this.view == View.BOOKS ? "Close" : "Books", this::showBooks, true);
      if (wide) {
         x = this.barButton(g, x, y, bh, this.view == View.PLAN ? "Close" : "Plan", this::showPlan, true);
         x = this.barButton(g, x, y, bh, this.view == View.LEARN ? "Close" : "By heart", this::showLearn, true);
      }
      if (this.penInBar()) {
         x = this.barButton(g, x, y, bh, "✎ Pen", this::togglePen, true);
      }
      int right = w - 14;
      right = this.barButtonRight(g, right, y, bh, wide ? "Next \u203a" : "\u203a", this::next, reading);
      if (wide) {
         right = this.barButtonRight(g, right, y, bh, "Save", () -> this.showSave(this.shelf.book), true);
         right = this.barButtonRight(g, right, y, bh, this.shelf.night ? "Day" : "Night", this::toggleNight, true);
         right = this.barButtonRight(g, right, y, bh, "A+", () -> this.resize(1), this.shelf.size < Shelf.SIZES.length - 1);
         right = this.barButtonRight(g, right, y, bh, "A\u2212", () -> this.resize(-1), this.shelf.size > 0);
      }
      right = this.barButtonRight(g, right, y, bh, this.shelf.translation.toUpperCase(), this::cycleTranslation, true);
      if (!wide) {
         right = this.barButtonRight(g, right, y, bh, "Save", () -> this.showSave(this.shelf.book), true);
      }

      // The middle: where you are.
      int mid = (x + right) / 2;
      int room = right - x - 12;
      g.setFont(new Font("Serif", Font.BOLD, 16));
      g.setColor(BUTTON_TEXT);
      String name = Books.NAMES[this.shelf.book] + " " + this.shelf.chapter;
      // The arrow saying it opens Go to gives way to the name on a narrow toolbar.
      String top = g.getFontMetrics().stringWidth(name + " ▾") <= room ? name + " ▾" : fit(g.getFontMetrics(), name, room);
      int topWidth = g.getFontMetrics().stringWidth(top);
      // The place is also the way to another: click it (or press G) to type a passage.
      Rectangle place = new Rectangle(mid - topWidth / 2 - 8, y - 2, topWidth + 16, bh + 4);
      if (this.over(place)) {
         g.setColor(BUTTON);
         g.fillRoundRect(place.x, place.y, place.width, place.height, 10, 10);
         g.setColor(BUTTON_TEXT);
      }
      this.hits.add(new Hit(place, this::openGoTo, 0));
      g.drawString(top, mid - topWidth / 2, y + 15);
      g.setFont(UI_SMALL);
      g.setColor(new Color(0xb9a888));
      String sub = null;
      for (String option : this.subtitles()) {
         if (sub == null || g.getFontMetrics().stringWidth(sub) > room) {
            sub = option;
         }
      }
      sub = fit(g.getFontMetrics(), sub, room);
      g.drawString(sub, mid - g.getFontMetrics().stringWidth(sub) / 2, y + 31);
   }

   // ---- Go to ----

   private void openGoTo() {
      this.goTo = new StringBuilder();
      this.goPick = 0;
      this.repaint();
   }

   private void closeGoTo() {
      this.goTo = null;
      this.repaint();
   }

   /** What Go to offers: the readings of what is typed, or places to go back to and well known ones. */
   private List<Passage> goOptions() {
      if (!this.goTo.toString().trim().isEmpty()) {
         return Passage.matches(this.goTo.toString(), this.shelf.book, 5);
      }
      List<Passage> options = new ArrayList<>(this.goneFrom.subList(0, this.backCount()));
      for (String famous : Passage.FAMOUS) {
         if (options.size() < 6) {
            options.add(Passage.parse(famous, -1));
         }
      }
      return options;
   }

   /** How many places to go back to Go to offers. */
   private int backCount() {
      return Math.min(3, this.goneFrom.size());
   }

   private void goToKey(int code, char c) {
      List<Passage> options = this.goOptions();
      switch (code) {
         case KeyEvent.VK_ESCAPE:
            this.closeGoTo();
            return;
         case KeyEvent.VK_ENTER:
            if (!options.isEmpty()) {
               this.goTo(options.get(Math.min(this.goPick, options.size() - 1)));
            }
            return;
         case KeyEvent.VK_BACK_SPACE:
            if (this.goTo.length() > 0) {
               this.goTo.setLength(this.goTo.length() - 1);
            }
            break;
         case KeyEvent.VK_UP:
            this.goPick = Math.max(0, this.goPick - 1);
            this.repaint();
            return;
         case KeyEvent.VK_DOWN:
            this.goPick = Math.min(Math.max(0, options.size() - 1), this.goPick + 1);
            this.repaint();
            return;
         default:
            if (!(Character.isLetterOrDigit(c) || c == ' ' || c == ':' || c == '.') || this.goTo.length() >= 40) {
               return;
            }
            this.goTo.append(c);
      }
      this.goPick = 0;
      this.repaint();
   }

   /** Opens a passage at its verse, which glows as its page shows; the place left can be gone back to. */
   private void goTo(Passage passage) {
      Passage here = new Passage(this.shelf.book, this.shelf.chapter, this.shelf.verse);
      this.goneFrom.removeIf(p -> p.name().equals(here.name()) || p.name().equals(passage.name()));
      this.goneFrom.add(0, here);
      this.goTo = null;
      this.open(passage.book, passage.chapter, false);
      this.shelf.verse = Math.max(1, passage.verse);
      this.spread = -1;
      this.foundVerse = passage.verse;
      this.foundAt = 0;
      this.glowMs = GLOW_MS;
      this.shelf.save();
      this.repaint();
   }

   /** The passage field across the toolbar, and its choices above it. */
   private void paintGoTo(Graphics2D g, int w, int h, int y, int bh) {
      this.goHitsFrom = this.hits.size();
      Rectangle field = new Rectangle(14, y, w - 28, bh);
      g.setColor(LEATHER);
      g.fillRect(0, h - BAR, w, BAR);
      g.setColor(PAPER);
      g.fillRoundRect(field.x, field.y, field.width, field.height, 10, 10);
      g.setColor(GOLD);
      g.drawRoundRect(field.x, field.y, field.width - 1, field.height - 1, 10, 10);
      this.hits.add(new Hit(field, () -> { }, 0));
      g.setFont(new Font("Serif", Font.BOLD, 16));
      FontMetrics fm = g.getFontMetrics();
      int base = y + (bh + fm.getAscent() - fm.getDescent()) / 2;
      g.setColor(RUBRIC);
      g.drawString("Go to", field.x + 12, base);
      int tx = field.x + 22 + fm.stringWidth("Go to");
      g.setFont(UI_SMALL);
      String keys = "Enter: go  ·  Esc: close";
      int keysWidth = field.width >= 420 ? g.getFontMetrics().stringWidth(keys) + 12 : 0;
      if (keysWidth > 0) {
         g.setColor(MUTED);
         g.drawString(keys, field.x + field.width - keysWidth, base);
      }
      g.setFont(new Font("Serif", Font.PLAIN, 16));
      fm = g.getFontMetrics();
      int room = field.x + field.width - keysWidth - 12 - tx;
      String typed = this.goTo.toString();
      int caret = tx;
      if (typed.isEmpty()) {
         g.setColor(MUTED);
         g.drawString(fit(fm, "a passage: John 3:16, Ps 23, 1 Cor 13", room), tx + 4, base);
      } else {
         String shown = fitEnd(fm, typed, room - 4);
         g.setColor(INK);
         g.drawString(shown, tx, base);
         caret = tx + fm.stringWidth(shown) + 1;
      }
      g.setColor(INK);
      g.fillRect(caret, y + 8, 2, bh - 16);

      List<Passage> options = this.goOptions();
      boolean blank = typed.trim().isEmpty();
      int rowH = 30;
      int pw = Math.min(field.width, 440);
      int px = field.x + (field.width - pw) / 2;
      int top = y - 10 - (this.keyboard ? 0 : this.paintKeypad(g, px, y - 8, pw, h >= 500 ? 38 : 30, !options.isEmpty()) + 8);
      // Choices that would rise into the top 28 px (an installed app's Menu tab) are left out.
      options = options.subList(0, Math.max(Math.min(1, options.size()), Math.min(options.size(), (top - 30 - 28) / rowH)));
      int rows = Math.max(1, options.size());
      Rectangle panel = new Rectangle(px, top - rows * rowH - 30, pw, rows * rowH + 30);
      g.setColor(new Color(0, 0, 0, 70));
      g.fillRoundRect(panel.x + 2, panel.y + 4, panel.width, panel.height, 14, 14);
      g.setColor(PAPER);
      g.fillRoundRect(panel.x, panel.y, panel.width, panel.height, 14, 14);
      this.hits.add(new Hit(panel, () -> { }, 0));
      g.setFont(HEAD);
      g.setColor(MUTED);
      g.drawString(!blank ? "GO TO" : this.goneFrom.isEmpty() ? "WELL KNOWN PLACES" : "GO BACK, OR TO A WELL KNOWN PLACE", panel.x + 14, panel.y + 20);
      if (options.isEmpty()) {
         g.setFont(UI);
         g.drawString(fit(g.getFontMetrics(), "No book starts like “" + typed.trim() + "”", pw - 28), panel.x + 14, panel.y + 49);
         return;
      }
      int pick = Math.min(this.goPick, options.size() - 1);
      for (int i = 0; i < options.size(); i++) {
         Passage p = options.get(i);
         Rectangle row = new Rectangle(panel.x + 6, panel.y + 28 + i * rowH, pw - 12, rowH - 2);
         boolean back = blank && i < this.backCount();
         if (i == pick || this.over(row)) {
            g.setColor(i == pick ? MARK : HOVER);
            g.fillRoundRect(row.x, row.y, row.width, row.height, 8, 8);
         }
         g.setFont(new Font("Serif", Font.BOLD, 15));
         g.setColor(INK);
         g.drawString((back ? "↩ " : "") + p.name(), row.x + 10, row.y + 20);
         g.setFont(UI_SMALL);
         g.setColor(MUTED);
         int chapters = Books.CHAPTERS[p.book];
         String note = back ? "back" : this.shelf.isRead(p.book, p.chapter) ? "read" : chapters + (chapters == 1 ? " chapter" : " chapters");
         g.drawString(note, row.x + row.width - 10 - g.getFontMetrics().stringWidth(note), row.y + 20);
         this.hits.add(new Hit(row, () -> this.goTo(p), 0));
      }
   }

   /**
    * Go to's keypad, standing on {@code bottom}: digits, letters, the colon, a key that takes a letter back and Go.
    * A key that could no longer spell a passage is dimmed and does nothing, so a tap only ever leads somewhere.
    * Returns its height.
    */
   private int paintKeypad(Graphics2D g, int x, int bottom, int width, int keyH, boolean canGo) {
      String typed = this.goTo.toString();
      int rows = Passage.KEYS.length;
      int height = rows * keyH + 10;
      Rectangle pad = new Rectangle(x, bottom - height, width, height);
      g.setColor(new Color(0, 0, 0, 70));
      g.fillRoundRect(pad.x + 2, pad.y + 4, pad.width, pad.height, 14, 14);
      g.setColor(LEATHER_LIGHT);
      g.fillRoundRect(pad.x, pad.y, pad.width, pad.height, 14, 14);
      this.hits.add(new Hit(pad, () -> { }, 0));
      int keyW = (width - 10) / 10;
      int left = x + (width - keyW * 10) / 2;
      for (int r = 0; r < rows; r++) {
         String row = Passage.KEYS[r];
         for (int k = 0; k < row.length(); k++) {
            char c = row.charAt(k);
            boolean go = c == '>';
            Rectangle key = new Rectangle(left + k * keyW + 2, pad.y + 5 + r * keyH + 2, (go ? 2 : 1) * keyW - 4, keyH - 4);
            boolean live = c == '<' ? !typed.isEmpty() : go ? canGo : Passage.leads(typed, c, this.shelf.book);
            g.setColor(!live ? LEATHER : go ? RUBRIC : this.over(key) ? HOVER : PAPER);
            g.fillRoundRect(key.x, key.y, key.width, key.height, 8, 8);
            String label = go ? "Go" : c == '<' ? "⌫" : String.valueOf(Character.toUpperCase(c));
            g.setFont(UI);
            g.setColor(!live ? MUTED : go ? ON_RUBRIC : INK);
            label = fit(g.getFontMetrics(), label, key.width - 2);
            g.drawString(label, key.x + (key.width - g.getFontMetrics().stringWidth(label)) / 2, key.y + key.height / 2 + 5);
            if (live) {
               int code = go ? KeyEvent.VK_ENTER : c == '<' ? KeyEvent.VK_BACK_SPACE : 0;
               this.hits.add(new Hit(key, () -> this.goToKey(code, c), 0));
            }
         }
      }
      return height;
   }

   /** Toolbar subtitles from longest to shortest; the longest that fits is shown. */
   private String[] subtitles() {
      if (this.view == View.READ && this.pages != null && this.chapter != null && this.loadError == null && this.spread >= 0) {
         int last = Math.min(this.pages.size(), this.spread + this.perView());
         String pageText = last - this.spread > 1 ? "pages " + (this.spread + 1) + "-" + last : "page " + (this.spread + 1);
         String today = this.todayLine();
         String hint = today != null ? today : "click a verse to highlight it";
         return new String[]{pageText + " of " + this.pages.size() + "  \u00b7  " + hint, pageText + " of " + this.pages.size(), last + " / " + this.pages.size()};
      }
      String read = commas(this.shelf.readCount());
      return new String[]{read + " of 1,189 chapters read", read + " of 1,189 read", read + " read"};
   }

   static String commas(int n) {
      String digits = String.valueOf(n);
      return n >= 1000 ? digits.substring(0, digits.length() - 3) + "," + digits.substring(digits.length() - 3) : digits;
   }

   /** Keeps the end of a long path, which says the most. */
   private static String fitEnd(FontMetrics fm, String text, int width) {
      String t = text;
      while (t.length() > 1 && fm.stringWidth("..." + t) > width) {
         t = t.substring(1);
      }
      return t.equals(text) ? text : "..." + t;
   }

   static String fit(FontMetrics fm, String text, int width) {
      if (fm.stringWidth(text) <= width) {
         return text;
      }
      String t = text;
      while (t.length() > 1 && fm.stringWidth(t + "...") > width) {
         t = t.substring(0, t.length() - 1);
      }
      return t + "...";
   }

   private int barButton(Graphics2D g, int x, int y, int h, String label, Runnable action, boolean enabled) {
      int bw = this.drawBarButton(g, x, y, h, label, action, enabled);
      return x + bw + 6;
   }

   private int barButtonRight(Graphics2D g, int right, int y, int h, String label, Runnable action, boolean enabled) {
      g.setFont(UI);
      int bw = g.getFontMetrics().stringWidth(label) + 24;
      this.drawBarButton(g, right - bw, y, h, label, action, enabled);
      return right - bw - 6;
   }

   private int drawBarButton(Graphics2D g, int x, int y, int h, String label, Runnable action, boolean enabled) {
      g.setFont(UI);
      FontMetrics fm = g.getFontMetrics();
      int bw = fm.stringWidth(label) + 24;
      Rectangle r = new Rectangle(x, y, bw, h);
      boolean over = enabled && r.contains(this.mouseX, this.mouseY);
      g.setColor(over ? BUTTON_HOVER : BUTTON);
      g.fillRoundRect(x, y, bw, h, 10, 10);
      g.setColor(enabled ? BUTTON_TEXT : new Color(0x8c7a62));
      g.drawString(label, x + 12, y + (h + fm.getAscent() - fm.getDescent()) / 2);
      if (enabled) {
         this.hits.add(new Hit(r, action, 0));
      }
      return bw;
   }
}
