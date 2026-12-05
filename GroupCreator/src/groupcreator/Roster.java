package groupcreator;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.util.ArrayList;
import java.util.List;

/**
 * The class the window remembers between runs: the names as typed, min and max, and every round made so far. It is
 * a small UTF-8 text file:
 *
 * <pre>
 * names=Alice,Bob,Carol,Dave
 * min=2
 * max=3
 * roles=off
 * work=15
 * picked=Carol,Alice
 * away=Dave
 * apart=Alice,Bob
 * round=Alice,Carol|Bob,Dave
 * again=1
 * points=3,0,2
 * topics=Rivers,Volcanoes,Deserts
 * dealt=Deserts|Rivers
 * </pre>
 *
 * with one {@code round=} line per round, oldest first, its groups separated by {@code |}, and a {@code picked=} line
 * (the names the wheel has picked this time around, oldest first) once the wheel has picked someone, an {@code away=}
 * line for the names marked away in the roll call, one {@code apart=} line per keep-apart rule, and {@code roles=off} when
 * the cards hide the roles, {@code work=} for a work time other than 10 minutes, and {@code again=} when the newest
 * round is an earlier round's groups dealt again by Use again (the number of that round; older builds skip the line),
 * {@code points=} for the newest round's team points, in group order, {@code topics=} for the topics as typed (a new
 * class starts with {@link Topics#EXAMPLE}) and {@code dealt=} for the newest round's groups' topics.
 */
public final class Roster {
   static final String EXAMPLE = "Alice,Bob,Carol,Dave,Erin,Frank,Grace,Heidi,Ivan,Judy,Mallory,Niaj";

   private final File file;
   String names = EXAMPLE;
   String min = "2";
   String max = "3";
   /** Whether the cards show each member's role; the file says {@code roles=off} when not. */
   boolean roles = true;
   final WorkTimer work = new WorkTimer();
   final PartnerHistory history = new PartnerHistory();
   final PickBag picks = new PickBag();
   final ClassRules rules = new ClassRules();
   /** The newest round's team points ({@code points=}, older builds skip the line). */
   final TeamPoints points = new TeamPoints();
   /** The topics as typed, and the ones the newest round's groups were dealt ({@code topics=}, {@code dealt=}). */
   String topics = "";
   final Topics dealt = new Topics();
   /** The round whose groups the newest round dealt again (Use again), or 0. */
   int again;

   private Roster(File file) {
      this.file = file;
   }

   /** Reads the file; a missing file gives the example class with no rounds, and unknown lines are skipped. */
   public static Roster load(File file) {
      Roster roster = new Roster(file);
      roster.topics = Topics.EXAMPLE;
      try (BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(file), "utf-8"))) {
         roster.topics = "";   // a class kept before has the topics its file says, or none
         for (String line; (line = reader.readLine()) != null;) {
            int split = line.indexOf('=');
            if (split < 0) {
               continue;
            }
            String key = line.substring(0, split);
            String value = line.substring(split + 1);
            if (key.equals("names")) {
               roster.names = value;
            } else if (key.equals("min")) {
               roster.min = value;
            } else if (key.equals("max")) {
               roster.max = value;
            } else if (key.equals("roles")) {
               roster.roles = !value.equals("off");
            } else if (key.equals("work")) {
               try {
                  roster.work.minutes = Math.max(WorkTimer.MIN, Math.min(WorkTimer.MAX, Integer.parseInt(value.trim())));
               } catch (NumberFormatException e) {
                  // A bad length keeps the 10 minutes.
               }
            } else if (key.equals("again")) {
               try {
                  roster.again = Integer.parseInt(value.trim());
               } catch (NumberFormatException e) {
                  // A bad number: the newest round is read as a plain one.
               }
            } else if (key.equals("topics")) {
               roster.topics = value;
            } else if (key.equals("dealt")) {
               roster.dealt.load(value);
            } else if (key.equals("points")) {
               roster.points.load(value);
            } else if (key.equals("picked")) {
               roster.picks.load(value);
            } else if (key.equals("away")) {
               roster.rules.loadAway(value);
            } else if (key.equals("apart")) {
               roster.rules.loadApart(value);
            } else if (key.equals("round")) {
               List<List<String>> groups = new ArrayList<>();
               for (String group : value.split("\\|")) {
                  List<String> members = GroupMaker.parseNames(group);
                  if (!members.isEmpty()) {
                     groups.add(members);
                  }
               }
               if (!groups.isEmpty()) {
                  roster.history.add(groups);
               }
            }
         }
      } catch (IOException e) {
         // No file yet: the example class.
      }
      if (roster.again < 1 || roster.again >= roster.history.size()) {
         roster.again = 0;
      }
      if (roster.history.isEmpty()) {
         roster.points.clear();   // points (and topics) belong to the newest round
         roster.dealt.clear();
      }
      return roster;
   }

   /** A round that came by link, as a class of its own that is never saved (it must not replace the class kept here). */
   static Roster guest(Handout handout) {
      Roster roster = new Roster(null);
      List<String> names = new ArrayList<>();
      for (List<String> group : handout.groups) {
         names.addAll(group);
      }
      roster.names = String.join(",", names);
      roster.roles = handout.roles;
      roster.history.add(handout.groups);
      return roster;
   }

   public void save() throws IOException {
      if (file == null) {
         return;
      }
      try (Writer writer = new OutputStreamWriter(new FileOutputStream(file), "utf-8")) {
         writer.write(text());
      }
   }

   /** The file's contents. */
   String text() {
      StringBuilder text = new StringBuilder();
      text.append("names=").append(names).append('\n');
      text.append("min=").append(min).append('\n');
      text.append("max=").append(max).append('\n');
      if (!roles) {
         text.append("roles=off\n");
      }
      if (work.minutes != 10) {
         text.append("work=").append(work.minutes).append('\n');
      }
      if (!picks.isEmpty()) {
         text.append("picked=").append(picks.text()).append('\n');
      }
      if (!rules.awayText().isEmpty()) {
         text.append("away=").append(rules.awayText()).append('\n');
      }
      for (String pair : rules.apartText()) {
         text.append("apart=").append(pair).append('\n');
      }
      for (int r = 1; r <= history.size(); r++) {
         List<String> groups = new ArrayList<>();
         for (List<String> group : history.round(r)) {
            groups.add(String.join(",", group));
         }
         text.append("round=").append(String.join("|", groups)).append('\n');
      }
      if (again > 0) {
         text.append("again=").append(again).append('\n');
      }
      if (!points.isEmpty()) {
         text.append("points=").append(points.text()).append('\n');
      }
      if (!topics.trim().isEmpty()) {
         text.append("topics=").append(topics).append('\n');
      }
      if (!dealt.isEmpty()) {
         text.append("dealt=").append(dealt.text()).append('\n');
      }
      return text.toString();
   }
}
