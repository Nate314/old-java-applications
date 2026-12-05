package dinosaurgameplayer;

import java.util.List;

/**
 * Your best run, kept so you can race it: its course and every key you pressed, by step. A Runner is the same game
 * every time for the same course and keys, so playing the keys back on a new Runner of that course runs the same run,
 * jump for jump, and crashes where it crashed.
 */
final class Ghost {
   final long course;
   final int score;
   private final int[] inputs;
   private Runner runner;
   private int next;

   Ghost(long course, int score, int[] inputs) {
      this.course = course;
      this.score = score;
      this.inputs = inputs;
   }

   /** The run runner just played (call it once the run has crashed). */
   static Ghost of(Runner runner) {
      List<Integer> in = runner.inputs();
      int[] inputs = new int[in.size()];
      for (int i = 0; i < inputs.length; i++) {
         inputs[i] = in.get(i);
      }
      return new Ghost(runner.course(), runner.score(), inputs);
   }

   /**
    * brain's run on course (as an evolving bot plays it), kept as a ghost to race. Past the evolution's finish line it
    * stops playing and runs on into the next obstacle, so every run ends.
    */
   static Ghost ofBot(Brain brain, long course) {
      Evolution.Dino d = new Evolution.Dino(brain, course);
      while (d.running()) {
         d.step();
      }
      while (d.runner.state() == Runner.State.RUNNING) {
         d.runner.step();
      }
      return of(d.runner);
   }

   /** The same run, with a Runner of its own, so playing it does not move this one. */
   Ghost copy() {
      return new Ghost(this.course, this.score, this.inputs);
   }

   /** Back to the start of the run, running. */
   void start() {
      this.runner = new Runner(this.course);
      this.runner.restart();
      this.next = 0;
   }

   /** One step of the run, with the keys pressed before it (nothing once it has crashed). */
   void step() {
      while (this.next < this.inputs.length && this.inputs[this.next] / 4 == this.runner.steps()) {
         this.runner.key(this.inputs[this.next++] % 4);
      }
      this.runner.step();
   }

   /** The run being played back, or null before start. */
   Runner runner() {
      return this.runner;
   }

   String encode() {
      StringBuilder s = new StringBuilder().append(this.course).append(',').append(this.score);
      for (int n : this.inputs) {
         s.append(',').append(n);
      }
      return s.toString();
   }

   /**
    * A link to page that races this run: its encoded form after ?race=, with dots for commas, so it needs no escaping.
    * shortcut: a 2,000 point run makes a link of about 2 KB; pack the steps as differences if links get too long to send.
    */
   String link(String page) {
      return page + "?" + LINK + this.encode().replace(',', '.');
   }

   /** The run a link (or a page's address) carries after race=, or null when it has none or it is damaged. */
   static Ghost fromLink(String address) {
      int at = address.indexOf(LINK);
      if (at < 0 || at > 0 && "?&".indexOf(address.charAt(at - 1)) < 0) {
         return null;
      }
      String code = address.substring(at + LINK.length());
      int end = code.indexOf('&') >= 0 ? code.indexOf('&') : code.indexOf('#');
      return decode((end < 0 ? code : code.substring(0, end)).replace('.', ','));
   }

   private static final String LINK = "race=";

   /** The ghost encode wrote, or null when the text is damaged. */
   static Ghost decode(String text) {
      String[] n = text.trim().split(",");
      if (n.length < 2) {
         return null;
      }
      try {
         int[] inputs = new int[n.length - 2];
         for (int i = 0; i < inputs.length; i++) {
            inputs[i] = Integer.parseInt(n[i + 2].trim());
            if (inputs[i] < 0 || i > 0 && inputs[i] / 4 < inputs[i - 1] / 4) {
               return null;
            }
         }
         int score = Integer.parseInt(n[1].trim());
         return score < 0 ? null : new Ghost(Long.parseLong(n[0].trim()), score, inputs);
      } catch (NumberFormatException e) {
         return null;
      }
   }
}
