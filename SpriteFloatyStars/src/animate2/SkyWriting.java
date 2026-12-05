package animate2;

import java.awt.Color;
import java.awt.Graphics2D;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Mode 7, Sky writing: the stars spell a message in a 5 x 7 pixel font, wrapped onto as many lines as make the
 * letters biggest. Every star has a place in one of the letters' dots and glides to it, so typing a letter sends
 * stars swooping into it, and a pull or a fling scatters them until they find their letters again. With no message
 * the stars spread out over the sky. With Draw on, a drag lays a line across the sky, and the stars line up along
 * the lines drawn in place of the message. The picture is kept for the next visit, and Show has the stars take turns
 * between it and the message.
 */
final class SkyWriting {
   static final int MAX_LENGTH = 40;
   static final String FIRST_MESSAGE = "HELLO";
   /** Each step a star closes this share of the way to its place, so it settles in about a second. */
   private static final double EASE_PER_STEP = 0.02;
   /** The message's colors from its left end to its right: gold, orange, rose, violet, sky blue. */
   private static final int[][] COLORS = {{255, 236, 160}, {255, 170, 90}, {240, 100, 140}, {170, 110, 240}, {120, 200, 255}};

   private final StarField field;
   /** Where the message is kept between runs, or null (Star Catcher's sky, the self-check and a sky from a link keep nothing). */
   private File file;
   /** Where the picture is kept between runs (one line of x,y shares per line drawn), or null. */
   private File pictureFile;
   /** Show: the stars turn from the message to the picture and back, this many seconds each. */
   static final double SHOW_SECONDS = 5.0;
   private boolean showing;
   private double showStart;
   private boolean laidPicture;
   private boolean received;
   private String text = FIRST_MESSAGE;
   private boolean writing;
   /** Draw is on: a drag on the field lays down a line instead of pulling the stars. */
   private boolean drawing;
   /** The lines drawn, each a run of points as shares of the field (0 to 1), so they keep their shape in a resized window. */
   private final List<List<double[]>> strokes = new ArrayList<>();
   /** Along a drawn line a place every this many px, and a new point once the pointer has gone as far. */
   private static final double STROKE_STEP = 3.0;
   /** No more points than this in all, so a long scribble stays quick to lay out. */
   static final int MAX_POINTS = 3000;
   private int points;
   /** Goes up with every change to the lines, so the stars are given their places again. */
   private int drawn;
   private int laidDrawn = -1;
   /** Each star's place, by its center (NaN: no place in the message, so it goes to its spot in the sky). */
   private double[] placeX = new double[0];
   private double[] placeY = new double[0];
   /** Each star's spot in the empty sky, its offset inside its dot and its twinkle, all as shares (0 to 1). */
   private double[] skyX = new double[0];
   private double[] skyY = new double[0];
   private double[] wobble = new double[0];
   private String laidOut;
   private int laidWidth;
   private int laidHeight;
   private int laidStars;
   private double dot;
   private double left;
   private double right;
   /** Where the caret goes: just after the last letter, on the last line. */
   private double caretX;
   private double caretY;

   SkyWriting(StarField field, File file, File pictureFile) {
      this.field = field;
      this.file = file;
      this.pictureFile = pictureFile;
      String saved = read(file);
      if (saved != null) {
         this.text = clean(saved);
      }
      String picture = read(pictureFile);
      if (picture != null) {
         this.loadPicture(picture);
      }
   }

   /** The whole of {@code file}, or null when there is none (nothing saved yet). */
   private static String read(File file) {
      if (file == null) {
         return null;
      }
      try (Reader reader = new FileReader(file)) {
         StringBuilder saved = new StringBuilder();
         for (int c; (c = reader.read()) >= 0;) {
            saved.append((char)c);
         }
         return saved.toString();
      } catch (IOException e) {
         return null;
      }
   }

   /** A kept picture: a line of {@code x,y} shares per line drawn; a pair that is not two numbers is left out. */
   private void loadPicture(String saved) {
      for (String line : saved.split("\n")) {
         List<double[]> stroke = new ArrayList<>();
         for (String pair : line.trim().split(" ")) {
            String[] xy = pair.split(",");
            if (xy.length == 2 && this.points < MAX_POINTS) {
               try {
                  double x = Double.parseDouble(xy[0]);
                  double y = Double.parseDouble(xy[1]);
                  if (x >= 0 && x <= 1 && y >= 0 && y <= 1) {
                     stroke.add(new double[]{x, y});
                     this.points++;
                  }
               } catch (NumberFormatException e) {
                  // Not a point: skipped.
               }
            }
         }
         if (!stroke.isEmpty()) {
            this.strokes.add(stroke);
         }
      }
      this.drawn++;
   }

   /** Keeps the picture for the next visit (no picture: the file goes, so the next visit opens on the message). */
   private void savePicture() {
      if (this.pictureFile == null) {
         return;
      }
      if (this.strokes.isEmpty()) {
         this.pictureFile.delete();
         return;
      }
      StringBuilder out = new StringBuilder();
      for (List<double[]> stroke : this.strokes) {
         for (double[] point : stroke) {
            out.append(String.format(java.util.Locale.ROOT, "%.4f,%.4f ", point[0], point[1]));
         }
         out.append('\n');
      }
      try (Writer writer = new FileWriter(this.pictureFile)) {
         writer.write(out.toString());
      } catch (IOException e) {
         // Could not save: the picture lasts until the window closes.
      }
   }

   String text() {
      return this.text;
   }

   /** A friend's link brought this sky (see {@link #receive}), so nothing is kept. */
   boolean received() {
      return this.received;
   }

   /** The message and picture as they are now, for a link (see {@link SkyLink}). */
   SkyLink sky() {
      return new SkyLink(this.text, this.strokes);
   }

   /**
    * A sky a friend's link brought takes the place of this one, with Show on when it has a picture. It is not kept:
    * the visitor's own kept message and picture stay as they were for their next Sky writing.
    */
   void receive(SkyLink sky) {
      this.received = true;
      this.file = null;
      this.pictureFile = null;
      this.writing = false;
      this.drawing = false;
      this.text = sky.text;
      this.strokes.clear();
      this.strokes.addAll(sky.strokes);
      this.points = 0;
      for (List<double[]> stroke : this.strokes) {
         this.points += stroke.size();
      }
      this.drawn++;
      this.showing = false;
      this.toggleShow();
   }

   boolean writing() {
      return this.writing;
   }

   /** Enter: the keyboard writes the message until Enter (or Esc) again, which keeps it. */
   void startWriting() {
      this.drawing = false;
      this.clearDrawing();
      this.writing = true;
   }

   void stopWriting() {
      this.writing = false;
      if (this.file != null) {
         try (Writer writer = new FileWriter(this.file)) {
            writer.write(this.text);
         } catch (IOException e) {
            // Could not save: the message lasts until the window closes.
         }
      }
   }

   boolean drawing() {
      return this.drawing;
   }

   /** Draw: on, a drag draws a line for the stars; off, it pulls them again and the picture stays. */
   void toggleDrawing() {
      this.drawing = !this.drawing;
      this.showing = false; // the pen draws on the picture, so it stays in view
   }

   /** Show: on, the stars take turns between the message and the picture, starting with the message; off, the picture stays. */
   void toggleShow() {
      this.showing = !this.showing && this.hasDrawing();
      this.showStart = this.field.clock();
   }

   boolean showing() {
      return this.showing && this.hasDrawing() && !this.drawing;
   }

   /** The stars are on the picture now (not the message): there is one, and Show is not on its message's turn. */
   boolean pictureNow() {
      return this.hasDrawing() && (!this.showing() || (int)((this.field.clock() - this.showStart) / SHOW_SECONDS) % 2 == 1);
   }

   boolean hasDrawing() {
      return !this.strokes.isEmpty();
   }

   /** A press with Draw on starts a line at (x, y); a press let go at once leaves a single knot of stars. */
   void startStroke(double x, double y) {
      this.strokes.add(new ArrayList<>());
      this.addPoint(x, y);
   }

   /** The drag is let go: the line is done, and the picture is kept. */
   void endStroke() {
      this.savePicture();
   }

   /** The drag goes on to (x, y). */
   void drawTo(double x, double y) {
      if (this.strokes.isEmpty()) {
         return;
      }
      List<double[]> stroke = this.strokes.get(this.strokes.size() - 1);
      double[] last = stroke.get(stroke.size() - 1);
      if (Math.hypot(x - last[0] * this.field.fieldWidth(), y - last[1] * this.field.fieldHeight()) >= STROKE_STEP) {
         this.addPoint(x, y);
      }
   }

   private void addPoint(double x, double y) {
      if (this.points < MAX_POINTS) {
         this.strokes.get(this.strokes.size() - 1).add(new double[]{x / Math.max(1, this.field.fieldWidth()), y / Math.max(1, this.field.fieldHeight())});
         this.points++;
         this.drawn++;
      }
   }

   /** Undo: the last line drawn goes; with none left the stars go back to the message. */
   void undo() {
      if (!this.strokes.isEmpty()) {
         this.points -= this.strokes.remove(this.strokes.size() - 1).size();
         this.drawn++;
         this.savePicture();
      }
   }

   private void clearDrawing() {
      this.strokes.clear();
      this.points = 0;
      this.drawn++;
      this.savePicture();
   }

   /** A key typed while writing: a letter the font has goes on the end, Backspace takes the last one off. */
   void type(char c) {
      if (c == '\b') {
         this.text = this.text.isEmpty() ? "" : this.text.substring(0, this.text.length() - 1);
      } else if (this.text.length() < MAX_LENGTH && c >= ' ' && PixelFont.has(c)) {
         this.text = clean(this.text + c);
      }
   }

   /** Upper case, only what the font can draw, no more than MAX_LENGTH, and never two spaces in a row. */
   static String clean(String raw) {
      StringBuilder out = new StringBuilder();
      for (char c : raw.toUpperCase().toCharArray()) {
         boolean doubled = c == ' ' && (out.length() == 0 || out.charAt(out.length() - 1) == ' ');
         if (out.length() < MAX_LENGTH && PixelFont.has(c) && !doubled) {
            out.append(c);
         }
      }
      return out.toString();
   }

   /**
    * The words of {@code text} on lines, the line length picked to make the dots biggest in a width x height field.
    * A trailing space is kept on the last line, so the caret moves on while writing.
    */
   static List<String> wrap(String text, double width, double height) {
      String[] words = text.trim().split(" ");
      int longest = 1;
      for (String word : words) {
         longest = Math.max(longest, word.length());
      }
      List<String> best = null;
      double bestDot = -1;
      for (int limit = longest; limit <= Math.max(longest, text.length()); limit++) {
         List<String> lines = new ArrayList<>();
         String line = "";
         for (String word : words) {
            if (!line.isEmpty() && line.length() + 1 + word.length() > limit) {
               lines.add(line);
               line = word;
            } else {
               line = line.isEmpty() ? word : line + " " + word;
            }
         }
         lines.add(line);
         double size = dotSize(lines, width, height);
         if (size > bestDot) {
            best = lines;
            bestDot = size;
         }
      }
      if (text.endsWith(" ") && !text.trim().isEmpty()) {
         best.set(best.size() - 1, best.get(best.size() - 1) + " ");
      }
      return best;
   }

   /** The dot size that fits these lines into 90% of the width and 70% of the height (a letter and a gap are 6 dots wide, a line 9 tall). */
   static double dotSize(List<String> lines, double width, double height) {
      int columns = 1;
      for (String line : lines) {
         columns = Math.max(columns, line.length() * 6 - 1);
      }
      return Math.min(0.9 * width / columns, 0.7 * height / (lines.size() * 9 - 2));
   }

   /** Gives every star a place in the message, again whenever the message, the field or the number of stars changes. */
   private void layOut() {
      int width = this.field.fieldWidth();
      int height = this.field.fieldHeight();
      int stars = this.field.starCount;
      if (this.text.equals(this.laidOut) && width == this.laidWidth && height == this.laidHeight && stars == this.laidStars && this.drawn == this.laidDrawn
         && this.pictureNow() == this.laidPicture) {
         return;
      }
      this.laidDrawn = this.drawn;
      this.laidPicture = this.pictureNow();
      this.laidOut = this.text;
      this.laidWidth = width;
      this.laidHeight = height;
      this.laidStars = stars;
      if (this.skyX.length < stars) {
         int old = this.skyX.length;
         this.skyX = Arrays.copyOf(this.skyX, Math.max(16, stars * 2));
         this.skyY = Arrays.copyOf(this.skyY, this.skyX.length);
         this.wobble = Arrays.copyOf(this.wobble, this.skyX.length);
         for (int star = old; star < this.skyX.length; star++) {
            this.skyX[star] = Math.random();
            this.skyY[star] = Math.random();
            this.wobble[star] = Math.random();
         }
      }
      this.placeX = new double[stars];
      this.placeY = new double[stars];
      Arrays.fill(this.placeX, Double.NaN);
      Arrays.fill(this.placeY, Double.NaN);

      // The lit dots, left to right.
      List<double[]> dots = new ArrayList<>();
      List<String> lines = this.text.isEmpty() ? Arrays.asList("") : wrap(this.text, width, height);
      this.dot = dotSize(this.text.isEmpty() ? Arrays.asList(FIRST_MESSAGE) : lines, width, height);
      // Centered in the top 88% of the field, clear of the help along the bottom.
      double top = (0.88 * height - (lines.size() * 9 - 2) * this.dot) / 2.0;
      this.left = width;
      this.right = 0;
      if (this.laidPicture) {
         // A drawing takes the message's place: a place every few px along each line, as thick as a letter's stroke.
         this.dot = Math.max(8.0, Math.min(width, height) / 45.0);
         for (List<double[]> stroke : this.strokes) {
            double[] from = null;
            for (double[] share : stroke) {
               double[] to = {share[0] * width, share[1] * height};
               int pieces = from == null ? 1 : Math.max(1, (int)(Math.hypot(to[0] - from[0], to[1] - from[1]) / STROKE_STEP));
               for (int piece = 1; piece <= pieces; piece++) {
                  double x = from == null ? to[0] : from[0] + (to[0] - from[0]) * piece / pieces;
                  dots.add(new double[]{x, from == null ? to[1] : from[1] + (to[1] - from[1]) * piece / pieces});
                  this.left = Math.min(this.left, x);
                  this.right = Math.max(this.right, x);
               }
               from = to;
            }
         }
         lines = Arrays.asList(); // no letters under the drawing
      }
      for (int row = 0; row < lines.size(); row++) {
         String line = lines.get(row);
         double lineLeft = (width - Math.max(0, line.trim().length() * 6 - 1) * this.dot) / 2.0;
         double lineTop = top + row * 9 * this.dot;
         for (int i = 0; i < line.length(); i++) {
            for (int dotRow = 0; dotRow < PixelFont.HEIGHT; dotRow++) {
               for (int column = 0; column < PixelFont.WIDTH; column++) {
                  if (PixelFont.lit(line.charAt(i), column, dotRow)) {
                     double x = lineLeft + (i * 6 + column + 0.5) * this.dot;
                     dots.add(new double[]{x, lineTop + (dotRow + 0.5) * this.dot});
                     this.left = Math.min(this.left, x);
                     this.right = Math.max(this.right, x);
                  }
               }
            }
         }
         this.caretX = lineLeft + line.length() * 6 * this.dot;
         this.caretY = lineTop;
      }
      if (dots.isEmpty()) {
         return;
      }
      dots.sort((a, b) -> Double.compare(a[0], b[0]));

      // Stars go to the dots in the order they stand from left to right, so they cross each other's paths as little as
      // they can, and each dot gets its share of the stars.
      Integer[] order = new Integer[stars];
      for (int star = 0; star < stars; star++) {
         order[star] = star;
      }
      Arrays.sort(order, (a, b) -> Double.compare(this.field.centerX(a), this.field.centerX(b)));
      for (int k = 0; k < stars; k++) {
         int star = order[k];
         double[] at = dots.get((int)((long)k * dots.size() / stars));
         double angle = this.wobble[star] * 2.0 * Math.PI * 7.0;
         double reach = 0.42 * this.dot * Math.sqrt((this.wobble[star] * 13.0) % 1.0);
         this.placeX[star] = at[0] + reach * Math.cos(angle);
         this.placeY[star] = at[1] + reach * Math.sin(angle);
      }
   }

   /** Where a star is headed now: its place in the message, swaying a little, or its spot in the sky. */
   private double[] goal(int star) {
      double clock = this.field.clock();
      if (Double.isNaN(this.placeX[star])) {
         return new double[]{this.skyX[star] * this.field.fieldWidth(), this.skyY[star] * this.field.fieldHeight()};
      }
      double sway = 0.12 * this.dot;
      double phase = this.wobble[star] * 40.0;
      return new double[]{this.placeX[star] + sway * Math.cos(clock * 1.3 + phase), this.placeY[star] + sway * Math.sin(clock * 1.7 + phase)};
   }

   /** Moves every star on by {@code steps} toward where it is headed (the pointer's kicks have already moved it). */
   void move(double steps) {
      this.layOut();
      double share = 1.0 - Math.pow(1.0 - EASE_PER_STEP, steps);
      for (int star = 0; star < this.field.starCount; star++) {
         double[] goal = this.goal(star);
         double x = this.field.centerX(star);
         double y = this.field.centerY(star);
         double nextX = x + (goal[0] - x) * share;
         double nextY = y + (goal[1] - y) * share;
         this.field.moveStar(star, nextX, nextY);
         // Star music: a star coming within half a dot of its place rings a note, higher further along the message.
         double near = 0.5 * this.dot;
         if (!Double.isNaN(this.placeX[star]) && Math.hypot(goal[0] - x, goal[1] - y) > near && Math.hypot(goal[0] - nextX, goal[1] - nextY) <= near) {
            this.field.ring((this.placeX[star] - this.left) / Math.max(1.0, this.right - this.left), 0.6, nextX, nextY);
         }
      }
   }

   /** True once every star in the message is within {@code slack} dots of its place. */
   boolean settled(double slack) {
      this.layOut();
      for (int star = 0; star < this.field.starCount; star++) {
         if (!Double.isNaN(this.placeX[star])
            && Math.hypot(this.field.centerX(star) - this.placeX[star], this.field.centerY(star) - this.placeY[star]) > slack * this.dot) {
            return false;
         }
      }
      return true;
   }

   boolean hasPlace(int star) {
      this.layOut();
      return !Double.isNaN(this.placeX[star]);
   }

   double placeX(int star) {
      this.layOut();
      return this.placeX[star];
   }

   double placeY(int star) {
      this.layOut();
      return this.placeY[star];
   }

   /** Stars small enough for their dots, colored along the message from gold to sky blue, each twinkling. */
   void drawStars(Graphics2D g2) {
      this.layOut();
      int size = Math.max(2, Math.min(this.field.starSize(), (int)(this.dot * 0.55)));
      double clock = this.field.clock();
      double span = Math.max(1.0, this.right - this.left);
      for (int star = 0; star < this.field.starCount; star++) {
         double x = this.field.centerX(star);
         double y = this.field.centerY(star);
         double along = Double.isNaN(this.placeX[star]) ? this.skyX[star] : (this.placeX[star] - this.left) / span;
         double at = Math.max(0.0, Math.min(1.0, along)) * (COLORS.length - 1);
         int low = Math.min(COLORS.length - 2, (int)at);
         double t = at - low;
         double glow = 0.7 + 0.3 * Math.sin(clock * 3.0 + this.wobble[star] * 60.0);
         g2.setColor(new Color(
            (int)((COLORS[low][0] + (COLORS[low + 1][0] - COLORS[low][0]) * t) * glow),
            (int)((COLORS[low][1] + (COLORS[low + 1][1] - COLORS[low][1]) * t) * glow),
            (int)((COLORS[low][2] + (COLORS[low + 1][2] - COLORS[low][2]) * t) * glow)));
         g2.fillOval((int)(x - size / 2.0), (int)(y - size / 2.0), size, size);
      }
   }

   /** While writing, a blinking caret after the last letter. */
   void drawCaret(Graphics2D g2) {
      if (this.writing && (int)(this.field.clock() * 2.0) % 2 == 0) {
         this.layOut();
         int width = Math.max(2, (int)(this.dot * 0.6));
         g2.setColor(new Color(255, 255, 255, 200));
         g2.fillRect((int)this.caretX, (int)this.caretY, width, (int)(this.dot * PixelFont.HEIGHT));
      }
   }
}
