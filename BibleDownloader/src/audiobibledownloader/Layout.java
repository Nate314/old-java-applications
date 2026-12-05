package audiobibledownloader;

import java.awt.FontMetrics;
import java.util.ArrayList;
import java.util.List;

/**
 * Sets a chapter as printed pages: a title on a book's first chapter, a large chapter numeral beside the first two
 * lines, small raised verse numbers, and words wrapped to the page width and justified, as in a printed Bible (a
 * paragraph's last line stays ragged), breaking a word with a hyphen ({@link Hyphen}) where a line would set loose. Pages hold a fixed number of lines.
 */
public final class Layout {
   public static final int WORD = 0;
   public static final int VERSE_NUMBER = 1;
   public static final int TITLE = 2;
   public static final int NUMERAL = 3;
   /** A word of the second translation, set under the first's verse when two share one page. */
   public static final int ALT_WORD = 4;
   /** Lines a book title takes at the top of its first chapter. */
   public static final int TITLE_LINES = 3;
   /** Lines the chapter numeral spans. */
   public static final int NUMERAL_LINES = 2;
   /** The word that ends a poem's line (a verse's lines are kept apart by '\n'). */
   static final String BREAK = "\n";
   /** How far a verse's second and later lines of poetry stand in, so each verse's first line leads. */
   static final String STEP = "   ";
   /** How far a poem's line runs on indented when it is too long for the page. */
   static final String HANG = "      ";

   /** A word, verse number or heading, placed on one line of a page. */
   public static final class Run {
      public final int kind;
      public final String text;
      public final int x;
      public final int line;
      /** The text's width, plus any space justification adds after it (so highlights run on to the next word). */
      public final int width;
      /** The verse the run belongs to (0 for headings). */
      public final int verse;

      Run(int kind, String text, int x, int line, int width, int verse) {
         this.kind = kind;
         this.text = text;
         this.x = x;
         this.line = line;
         this.width = width;
         this.verse = verse;
      }
   }

   public static final class Page {
      public final List<Run> runs = new ArrayList<>();
      /** The first verse that starts or continues on this page. */
      public int firstVerse;
      public int lastVerse;
   }

   private Layout() {
   }

   /**
    * @param body  verse text
    * @param small verse numbers
    * @param numeral the chapter numeral
    * @param width page width in pixels
    * @param lines lines per page (at least 4)
    */
   public static List<Page> paginate(Chapter chapter, FontMetrics body, FontMetrics small, FontMetrics numeral, int width, int lines) {
      lines = Math.max(lines, TITLE_LINES + NUMERAL_LINES + 1);
      List<Page> pages = new ArrayList<>();
      Page page = new Page();
      pages.add(page);
      int line = 0;
      if (chapter.number == 1) {
         page.runs.add(new Run(TITLE, Books.NAMES[chapter.book], 0, 0, width, 0));
         line = TITLE_LINES;
      }
      String digits = String.valueOf(chapter.number);
      int numeralWidth = numeral.stringWidth(digits);
      page.runs.add(new Run(NUMERAL, digits, 0, line, numeralWidth, 0));
      int indentUntil = line + NUMERAL_LINES;
      int indent = numeralWidth + body.stringWidth("  ");
      int space = body.stringWidth(" ");
      int x = indent;
      int lineStart = page.runs.size();
      page.firstVerse = chapter.verseNumbers[0];
      int hang = body.stringWidth(HANG);
      int step = body.stringWidth(STEP);
      boolean wasPoem = false;

      for (int v = 0; v < chapter.verses.length; v++) {
         int verse = chapter.verseNumbers[v];
         String[] words = words(chapter.lines[v]);
         boolean poem = chapter.lines[v].indexOf('\n') >= 0;
         // Verse 1 starts beside the chapter numeral, so it needs no number of its own, as in a printed Bible.
         String label = v == 0 && verse == 1 ? null : String.valueOf(verse);
         for (int w = -1; w < words.length; w++) {
            String text = w < 0 ? label : words[w];
            if (text == null) {
               continue;
            }
            int kind = w < 0 ? VERSE_NUMBER : WORD;
            int textWidth = kind == VERSE_NUMBER ? small.stringWidth(text) + 2 : body.stringWidth(text);
            int left = line < indentUntil ? indent : 0;
            // A verse number stays with the first word of its verse.
            int need = kind == VERSE_NUMBER && words.length > 0 ? textWidth + 1 + body.stringWidth(words[0]) : textWidth;
            // A poem's line ends where its line ends, and a poem starts and leaves off on lines of its own.
            boolean newLine = text.equals(BREAK) || (w == (label == null ? 0 : -1) && (poem || wasPoem) && x > left);
            if (newLine || x > left && x + need > width && (poem || !squeezes(page.runs, lineStart, x + need - width, space))) {
               if (newLine) {
                  narrowLast(page.runs, lineStart, width);
               } else if (!poem) {
                  String[] parts = kind == WORD ? hyphenate(page.runs, lineStart, text, body, width, x, space) : null;
                  if (parts != null) {
                     page.runs.add(new Run(WORD, parts[0], x, line, body.stringWidth(parts[0]), verse));
                     text = parts[1];
                     textWidth = body.stringWidth(text);
                  }
                  justify(page.runs, lineStart, width);
               }
               line++;
               x = line < indentUntil ? indent : 0;
               if (line >= lines) {
                  page = new Page();
                  pages.add(page);
                  page.firstVerse = verse;
                  line = 0;
                  indentUntil = 0;
                  x = 0;
               }
               lineStart = page.runs.size();
               if (text.equals(BREAK)) {
                  x += step;
                  continue;
               }
               // A poem's line too long for the page runs on indented further, as printed Bibles set the Psalms.
               x += poem && !newLine ? hang : 0;
            }
            page.runs.add(new Run(kind, text, x, line, textWidth, verse));
            page.lastVerse = verse;
            x += textWidth + (kind == VERSE_NUMBER ? 1 : space);
         }
         wasPoem = poem;
      }
      narrowLast(page.runs, lineStart, width);
      return pages;
   }

   /**
    * Sets two translations of a chapter verse by verse, so each verse starts on the same line in both. Side by side,
    * the pages alternate: the first translation's page, then the second's page for the same verses, so a two-page
    * spread is one pair. Stacked (one page at a time), each verse is followed by the second translation's text
    * ({@link #ALT_WORD}, measured with {@code stacked}, its font; null for side by side). A verse missing from one
    * translation leaves a gap there.
    */
   public static List<Page> parallel(Chapter first, Chapter second, FontMetrics body, FontMetrics small, FontMetrics numeral,
         int width, int lines, FontMetrics stacked) {
      lines = Math.max(lines, TITLE_LINES + NUMERAL_LINES + 1);
      java.util.TreeMap<Integer, String[]> verses = new java.util.TreeMap<>();
      Chapter[] both = {first, second};
      for (int t = 0; t < 2; t++) {
         for (int v = 0; v < both[t].verses.length; v++) {
            verses.computeIfAbsent(both[t].verseNumbers[v], k -> new String[]{"", ""})[t] = both[t].lines[v];
         }
      }
      int columns = stacked != null ? 1 : 2;
      List<Page> pages = new ArrayList<>();
      Page[] pair = addPair(pages, columns, verses.firstKey());
      int line = 0;
      if (first.number == 1) {
         for (Page page : pair) {
            page.runs.add(new Run(TITLE, Books.NAMES[first.book], 0, 0, width, 0));
         }
         line = TITLE_LINES;
      }
      String digits = String.valueOf(first.number);
      int indent = numeral.stringWidth(digits) + body.stringWidth("  ");
      for (Page page : pair) {
         page.runs.add(new Run(NUMERAL, digits, 0, line, indent - body.stringWidth("  "), 0));
      }
      int indentUntil = line + NUMERAL_LINES;
      for (java.util.Map.Entry<Integer, String[]> entry : verses.entrySet()) {
         int verse = entry.getKey();
         // Verse 1 beside the chapter numeral needs no number, as in paginate.
         String label = verse == 1 && line < indentUntil ? null : String.valueOf(verse);
         List<List<Run>> blocks = blocks(entry.getValue(), label, verse, stacked, line, indentUntil, indent, body, small, width);
         // A verse that does not fit runs on over the page, unless fewer than 3 lines are left: then it starts the next pages.
         if (line + height(blocks) > lines && line > 0 && lines - line < 3) {
            pair = addPair(pages, columns, verse);
            line = 0;
            indentUntil = 0;
            blocks = blocks(entry.getValue(), String.valueOf(verse), verse, stacked, 0, 0, 0, body, small, width);
         }
         int height = height(blocks);
         for (int row = 0; row < height; row++) {
            if (line >= lines) {
               pair = addPair(pages, columns, verse);
               line = 0;
            }
            for (int c = 0; c < columns; c++) {
               pair[c].lastVerse = verse;
               for (Run r : blocks.get(c)) {
                  if (r.line == row) {
                     pair[c].runs.add(new Run(r.kind, r.text, r.x, line, r.width, verse));
                  }
               }
            }
            line++;
         }
         for (Page page : pair) {
            page.lastVerse = verse;
         }
      }
      return pages;
   }

   /** One verse's runs per column, at lines counted from the verse's first line ({@code start} on the page). */
   private static List<List<Run>> blocks(String[] texts, String label, int verse, FontMetrics stacked, int start, int indentUntil,
         int indent, FontMetrics body, FontMetrics small, int width) {
      List<List<Run>> blocks = new ArrayList<>();
      if (stacked != null) {
         List<Run> runs = wrap(texts[0], label, WORD, verse, start, indentUntil, indent, body, small, width);
         int h = height(java.util.Collections.singletonList(runs));
         for (Run r : wrap(texts[1], null, ALT_WORD, verse, start + h, indentUntil, indent, stacked, small, width)) {
            runs.add(new Run(r.kind, r.text, r.x, r.line + h, r.width, verse));
         }
         blocks.add(runs);
      } else {
         for (int t = 0; t < 2; t++) {
            blocks.add(wrap(texts[t], label, WORD, verse, start, indentUntil, indent, body, small, width));
         }
      }
      return blocks;
   }

   private static int height(List<List<Run>> blocks) {
      int height = 0;
      for (List<Run> runs : blocks) {
         height = Math.max(height, runs.isEmpty() ? 0 : runs.get(runs.size() - 1).line + 1);
      }
      return height;
   }

   private static Page[] addPair(List<Page> pages, int columns, int verse) {
      Page[] pair = new Page[columns];
      for (int c = 0; c < columns; c++) {
         pair[c] = new Page();
         pair[c].firstVerse = verse;
         pair[c].lastVerse = verse;
         pages.add(pair[c]);
      }
      return pair;
   }

   /**
    * One verse's words wrapped to the width, at lines counted from 0 (the verse's first line, which is {@code start}
    * on the page, so lines before {@code indentUntil} are indented past the chapter numeral).
    */
   private static List<Run> wrap(String text, String label, int kind, int verse, int start, int indentUntil, int indent,
         FontMetrics body, FontMetrics small, int width) {
      List<Run> runs = new ArrayList<>();
      String[] words = words(text);
      if (words.length == 0) {
         return runs;
      }
      boolean poem = text.indexOf('\n') >= 0;
      int row = 0;
      int rowStart = 0;
      int x = start < indentUntil ? indent : 0;
      int space = body.stringWidth(" ");
      for (int w = -1; w < words.length; w++) {
         String t = w < 0 ? label : words[w];
         if (t == null) {
            continue;
         }
         boolean number = w < 0;
         int tw = number ? small.stringWidth(t) + 2 : body.stringWidth(t);
         int left = start + row < indentUntil ? indent : 0;
         int need = number ? tw + 1 + body.stringWidth(words[0]) : tw;
         boolean newLine = t.equals(BREAK);
         if (newLine || x > left && x + need > width && (poem || !squeezes(runs, rowStart, x + need - width, space))) {
            if (!poem) {
               String[] parts = number ? null : hyphenate(runs, rowStart, t, body, width, x, space);
               if (parts != null) {
                  runs.add(new Run(kind, parts[0], x, row, body.stringWidth(parts[0]), verse));
                  t = parts[1];
                  tw = body.stringWidth(t);
               }
               justify(runs, rowStart, width);
            }
            rowStart = runs.size();
            row++;
            x = start + row < indentUntil ? indent : 0;
            x += poem ? body.stringWidth(newLine ? STEP : HANG) : 0;
            if (newLine) {
               continue;
            }
         }
         runs.add(new Run(number ? VERSE_NUMBER : kind, t, x, row, tw, verse));
         x += tw + (number ? 1 : space);
      }
      narrowLast(runs, rowStart, width);
      return runs;
   }

   /** A verse's words, with {@link #BREAK} standing between a poem's lines. */
   static String[] words(String text) {
      return text.isEmpty() ? new String[0] : text.replace("\n", " " + BREAK + " ").split(" ");
   }

   /** Whether a word {@code over} pixels too long still goes on the line by narrowing its gaps, by a third of a space at most. */
   private static boolean squeezes(List<Run> runs, int from, int over, int space) {
      int gaps = 0;
      for (int i = from; i < runs.size(); i++) {
         gaps += runs.get(i).kind == VERSE_NUMBER ? 0 : 1;
      }
      return over <= gaps * (space / 3);
   }

   /** A last line stays ragged, but one a squeezed word ran past the width is narrowed to fit. */
   private static void narrowLast(List<Run> runs, int from, int width) {
      Run last = runs.isEmpty() ? null : runs.get(runs.size() - 1);
      if (last != null && last.x + last.width > width) {
         justify(runs, from, width);
      }
   }

   /**
    * A word that does not fit at {@code x}, broken with a hyphen when the line would otherwise be spread loosely (its
    * gaps more than half again as wide as a space), as a printed Bible's narrow columns are: the head that ends the line
    * and the rest; null to carry the whole word over.
    */
   private static String[] hyphenate(List<Run> runs, int from, String word, FontMetrics body, int width, int x, int space) {
      int gaps = 0;
      for (int i = from; i < runs.size() - 1; i++) {
         gaps += runs.get(i).kind == VERSE_NUMBER ? 0 : 1;
      }
      Run last = runs.get(runs.size() - 1);
      int slack = width - last.x - last.width;
      return slack * 2 > Math.max(gaps, 1) * space ? Hyphen.split(word, body, width - x) : null;
   }

   /**
    * Spreads a full line's runs (from {@code from} to the end of the list) so its last word ends at the width, or
    * narrows its gaps when a squeezed word runs past it. The space goes between words, never between a verse number and its first word, and is added to the width of the run before
    * it. A loose line is spread all the same, as in a printed book: one left ragged mid-verse reads as a break.
    */
   static void justify(List<Run> runs, int from, int width) {
      int gaps = 0;
      for (int i = from; i < runs.size() - 1; i++) {
         gaps += runs.get(i).kind == VERSE_NUMBER ? 0 : 1;
      }
      Run last = runs.isEmpty() ? null : runs.get(runs.size() - 1);
      int slack = last == null ? 0 : width - last.x - last.width;
      if (gaps == 0 || slack == 0) {
         return;
      }
      int gap = 0;
      int shift = 0;
      for (int i = from; i < runs.size(); i++) {
         Run r = runs.get(i);
         boolean between = i < runs.size() - 1 && r.kind != VERSE_NUMBER;
         int extra = between ? slack * (gap + 1) / gaps - slack * gap / gaps : 0;
         gap += between ? 1 : 0;
         runs.set(i, new Run(r.kind, r.text, r.x + shift, r.line, r.width + extra, r.verse));
         shift += extra;
      }
   }

   /**
    * Read on's lines on the open pages (from page spread, per pages side by side), top to bottom and page by page, as
    * {side, line, words}: only lines with words to read, so a book's title and the space under it are passed over.
    */
   public static int[][] readingLines(List<Page> pages, int spread, int per) {
      List<int[]> rows = new ArrayList<>();
      for (int side = 0; side < per && spread + side < pages.size(); side++) {
         List<Run> runs = pages.get(spread + side).runs;
         int last = 0;
         for (Run run : runs) {
            last = Math.max(last, run.line);
         }
         int[] words = new int[last + 1];
         for (Run run : runs) {
            if (run.kind == WORD || run.kind == ALT_WORD) {
               words[run.line]++;
            }
         }
         for (int line = 0; line <= last; line++) {
            if (words[line] > 0) {
               rows.add(new int[]{side, line, words[line]});
            }
         }
      }
      return rows.toArray(new int[0][]);
   }

   /** The first page that shows this verse (the last page for a verse past the end). */
   public static int pageOf(List<Page> pages, int verse) {
      for (int i = 0; i < pages.size(); i++) {
         if (pages.get(i).lastVerse >= verse) {
            return i;
         }
      }
      return pages.size() - 1;
   }
}
