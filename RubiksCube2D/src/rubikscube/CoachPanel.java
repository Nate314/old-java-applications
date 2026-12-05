package rubikscube;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

/**
 * The Teach me card: which of the method's seven stages the cube is at, what the step is for, its turns as chips in
 * the color of the face to turn (an arrow for clockwise or back, the one to make now ringed, those made faded) and
 * how to make the next one. Painted by hand so the text wraps the same on the desktop and in the browser. The stage
 * bar is seven numbered tabs: a click on one hands its stage to the listener, to practice that step alone.
 */
final class CoachPanel extends ClickCard {
   private static final int TAB_HEIGHT = 16;
   private int stage = -1;
   private String title = "";
   private String text = "";
   private String footer = "";
   private final List<String> chipColors = new ArrayList<>();
   private final List<Boolean> chipClockwise = new ArrayList<>();
   private int chipNow = 0;
   /** On a phone its words name no keys. */
   boolean phone = false;

   CoachPanel(IntConsumer onPractice) {
      super(onPractice);
   }

   /** A card with no turns: waiting for a mix, or done. Stage -1 lights no tab, 7 fills them all. */
   void show(int stage, String title, String text, String footer) {
      this.stage = stage;
      this.title = title;
      this.text = this.phone ? CardPaint.forFingers(text) : text;
      this.footer = this.phone ? CardPaint.forFingers(footer) : footer;
      this.chipColors.clear();
      this.chipClockwise.clear();
      this.repaint();
   }

   /** A step: its turns as the colors of the faces to turn and their way, with turn {@code now} the next one. */
   void step(int stage, String text, List<String> colors, List<Boolean> clockwise, int now, String footer) {
      this.show(stage, "Step " + (stage + 1) + ": " + Coach.STAGES[stage], text, footer);
      this.chipColors.addAll(colors);
      this.chipClockwise.addAll(clockwise);
      this.chipNow = now;
      this.repaint();
   }

   @Override
   protected void paintComponent(Graphics graphics) {
      Graphics2D g = (Graphics2D) graphics;
      g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      int width = this.getWidth();
      int height = this.getHeight();
      CardPaint.card(g, width, height);
      int x = 9;
      int inner = width - 2 * x;
      g.setFont(new Font("Dialog", Font.BOLD, 10));
      g.setColor(CardPaint.MUTED);
      g.drawString("TEACH ME", x, 16);
      // The longest that fits beside TEACH ME.
      String[] practice = this.phone ? new String[]{"TAP A STEP TO PRACTICE IT", "TAP ONE TO PRACTICE", "PRACTICE ONE"}
            : new String[]{"CLICK A STEP (OR 1-7) TO PRACTICE", "CLICK ONE TO PRACTICE", "PRACTICE ONE"};
      for (String words : practice) {
         int wordsWidth = g.getFontMetrics().stringWidth(words);
         if (wordsWidth <= inner - g.getFontMetrics().stringWidth("TEACH ME") - 10) {
            g.drawString(words, x + inner - wordsWidth, 16);
            break;
         }
      }
      int y = 22;
      int gap = 3;
      int segment = (inner - 6 * gap) / 7;
      this.clearTargets();
      for (int i = 0; i < 7; i++) {
         int tx = x + i * (segment + gap);
         boolean lit = i <= this.stage;
         Color fill = i < this.stage ? CardPaint.DONE : i == this.stage ? CardPaint.NOW : CardPaint.LATER;
         g.setColor(this.hover == i ? fill.darker() : fill);
         g.fillRoundRect(tx, y, segment, TAB_HEIGHT, 6, 6);
         String digit = String.valueOf(i + 1);
         g.setColor(lit || this.hover == i ? Color.WHITE : CardPaint.MUTED);
         g.drawString(digit, tx + (segment - g.getFontMetrics().stringWidth(digit)) / 2, y + 12);
         // Taller than the tab, gaps included, so a fingertip finds it.
         this.target(tx - gap / 2, 0, segment + gap, y + TAB_HEIGHT + 6, i);
      }
      y += TAB_HEIGHT + 3;
      g.setColor(CardPaint.INK);
      g.setFont(new Font("Dialog", Font.BOLD, 13));
      y = CardPaint.wrap(g, this.title, x, y + 15, inner, 16, 3);
      g.setFont(new Font("Dialog", Font.PLAIN, 12));
      g.setColor(CardPaint.INK);
      FontMetrics small = g.getFontMetrics(new Font("Dialog", Font.PLAIN, 11));
      int footerLines = CardPaint.lines(small, this.footer, inner).size();
      int chipRows = CardPaint.chipRows(this.chipColors.size());
      int room = height - y - footerLines * 13 - chipRows * CardPaint.PITCH - 16;
      y = CardPaint.wrap(g, this.text, x, y + 16, inner, 15, Math.max(1, room / 15));
      if (!this.chipColors.isEmpty()) {
         CardPaint.chips(g, x, y + 6, this.chipColors, this.chipClockwise, this.chipNow);
      }
      g.setFont(new Font("Dialog", Font.PLAIN, 11));
      g.setColor(CardPaint.MUTED);
      CardPaint.wrap(g, this.footer, x, height - 8 - (footerLines - 1) * 13, inner, 13, footerLines);
   }
}
