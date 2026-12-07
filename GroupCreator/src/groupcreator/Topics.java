package groupcreator;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * A topic (a task, a station, a question) for each of the newest round's groups, dealt from the topics typed in the
 * window: shuffled, so each topic goes to one group before any topic goes to a second. Kept with the class as
 * {@code dealt=Rivers|Deserts|Oceans}, in group order.
 */
final class Topics {
   /** The topics a new class starts with, to show what the field is for. */
   static final String EXAMPLE = "Rivers,Volcanoes,Deserts,Forests,Oceans,Mountains";
   private final List<String> dealt = new ArrayList<>();

   /** Group c's topic, or null when it has none. */
   String of(int group) {
      return group >= 0 && group < dealt.size() ? dealt.get(group) : null;
   }

   boolean isEmpty() {
      return dealt.isEmpty();
   }

   void clear() {
      dealt.clear();
   }

   /** Deals the typed topics to {@code count} groups: no topics typed means none dealt. */
   void deal(List<String> typed, int count, Random random) {
      dealt.clear();
      List<String> deck = new ArrayList<>();
      while (!typed.isEmpty() && dealt.size() < count) {
         if (deck.isEmpty()) {
            deck.addAll(typed);
            Collections.shuffle(deck, random);
         }
         dealt.add(deck.remove(deck.size() - 1));
      }
   }

   /** The groups' topics, for the class file. */
   String text() {
      return String.join("|", dealt);
   }

   /** Reads a {@code dealt=} value. */
   void load(String value) {
      dealt.clear();
      for (String topic : value.split("\\|")) {
         if (!topic.trim().isEmpty()) {
            dealt.add(topic.trim());
         }
      }
   }

   /** The topics in group order, for the lines written out (a copy). */
   List<String> all() {
      return new ArrayList<>(dealt);
   }
}
