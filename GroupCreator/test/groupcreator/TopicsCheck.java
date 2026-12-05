package groupcreator;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Self-check for topics: the deal, the class file, and the lines written out and shared. */
public class TopicsCheck {
   public static void main(String[] args) throws Exception {
      Random random = new Random(7);
      List<String> six = GroupMaker.parseNames(Topics.EXAMPLE);
      Topics topics = new Topics();
      check(topics.isEmpty() && topics.of(0) == null, "none dealt at first");
      for (int trial = 0; trial < 200; trial++) {
         // Fewer groups than topics: each group a different topic.
         topics.deal(six, 4, random);
         check(new HashSet<>(topics.all()).size() == 4 && six.containsAll(topics.all()), "four different topics: " + topics.all());
         // More groups than topics: each topic once before any twice, so 5 groups of 2 topics get 3 and 2.
         topics.deal(Arrays.asList("Maps", "Rocks"), 5, random);
         Map<String, Integer> count = new HashMap<>();
         for (String topic : topics.all()) {
            count.merge(topic, 1, Integer::sum);
         }
         check(topics.all().size() == 5 && Math.abs(count.get("Maps") - count.get("Rocks")) == 1, "spread evenly: " + topics.all());
      }
      // Every topic comes first about as often.
      Map<String, Integer> first = new HashMap<>();
      for (int trial = 0; trial < 6000; trial++) {
         topics.deal(six, 1, random);
         first.merge(topics.of(0), 1, Integer::sum);
      }
      check(first.size() == 6 && Collections.min(first.values()) > 850, "an even deal: " + first);
      topics.deal(Collections.<String>emptyList(), 3, random);
      check(topics.isEmpty() && topics.of(0) == null, "no topics typed, none dealt");

      // The class file: a new class has the example topics, a kept one has its own (or none).
      File file = File.createTempFile("groupcreator", ".txt");
      check(file.delete(), "no file yet");
      check(Roster.load(file).topics.equals(Topics.EXAMPLE), "a new class starts with the example topics");
      Files.write(file.toPath(), "names=a,b,c,d\n".getBytes(StandardCharsets.UTF_8));
      file.deleteOnExit();
      Roster roster = Roster.load(file);
      check(roster.topics.isEmpty() && !roster.text().contains("topics=") && !roster.text().contains("dealt="), "a class kept before has none");
      roster.topics = "Maps, Rocks";
      roster.history.add(Arrays.asList(Arrays.asList("a", "b"), Arrays.asList("c", "d")));
      roster.dealt.deal(GroupMaker.parseNames(roster.topics), 2, random);
      roster.save();
      Roster back = Roster.load(file);
      check(back.topics.equals("Maps, Rocks") && back.dealt.all().equals(roster.dealt.all()), "topics round-trip: " + back.text());
      Files.write(file.toPath(), "dealt=Maps|Rocks\n".getBytes(StandardCharsets.UTF_8));
      check(Roster.load(file).dealt.isEmpty(), "no round, no topics dealt");

      // The lines in output.txt and the message to the class name each group's topic.
      List<List<String>> groups = Arrays.asList(Arrays.asList("Alice", "Bob"), Arrays.asList("Carol"));
      topics.deal(Arrays.asList("Rivers"), 2, random);
      check(GroupMaker.describe(groups, true, topics).equals(Arrays.asList("Group 1 (Rivers) --- Alice (Leader), Bob (Scribe)", "Group 2 (Rivers) --- Carol")),
         "output lines: " + GroupMaker.describe(groups, true, topics));
      check(Handout.message(null, 2, groups, false, topics).equals("Round 2\nGroup 1 (Rivers): Alice, Bob\nGroup 2 (Rivers): Carol\n"),
         "message: " + Handout.message(null, 2, groups, false, topics));
      check(GroupMaker.describe(groups, false).get(0).equals("Group 1 --- Alice, Bob"), "no topics, no brackets");
      System.out.println("TopicsCheck: all checks passed");
   }

   private static void check(boolean condition, String message) {
      if (!condition) {
         throw new AssertionError(message);
      }
   }
}
