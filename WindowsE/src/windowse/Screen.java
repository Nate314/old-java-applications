package windowse;

import java.util.ArrayList;
import java.util.List;

/**
 * What the shortcuts do to a screen, from a clear desktop: the File Explorer windows Win+E opens (cascaded, snapped,
 * maximized, minimized or hidden by Win+D) and the Start menu, Run box and task view. It follows the site's pretend
 * Windows, which follows Windows: the arrows move the File Explorer window in front, Left or Right from the other
 * half puts it back, Down puts a snapped or maximized window back and minimizes one that is not.
 */
final class Screen {
   /** As many File Explorer windows as the pretend Windows opens at once. */
   static final int MAX_WINDOWS = 40;

   static final class Window {
      /** Its place in the cascade: the how-many-th window opened. */
      final int slot;
      int z;
      /** "", "left", "right" or "max". */
      String snap = "";
      boolean min;

      Window(int slot) {
         this.slot = slot;
      }
   }

   final List<Window> windows = new ArrayList<>();
   boolean start;
   boolean run;
   boolean tasks;
   /** Whether an arrow was pressed with no File Explorer window to move. */
   boolean missed;
   private final List<Window> peeked = new ArrayList<>();   // hidden by Win+D, to bring back
   private int front;

   /** The screen after pressing these steps on a clear desktop. */
   static Screen after(List<Step> steps) {
      Screen screen = new Screen();
      for (Step step : steps) {
         // past ~2 x 40 presses of one key the screen only flips between two states (the toggles), so keep the parity
         int times = step.times > 200 ? 200 + step.times % 2 : step.times;
         for (int i = 0; i < times; i++) {
            screen.apply(step.shortcut);
         }
      }
      return screen;
   }

   void apply(Shortcut shortcut) {
      switch (shortcut) {
         case START: this.start = !this.start; break;
         case EXPLORER:
            if (this.windows.size() < MAX_WINDOWS) {
               Window w = new Window(this.windows.size());
               this.windows.add(w);
               w.z = ++this.front;
            }
            break;
         case DESKTOP: this.showDesktop(); break;
         case RUN: this.run = true; break;
         case TASKS: this.tasks = !this.tasks; break;
         default: this.snap(shortcut);
      }
   }

   /** The window in front, or null when none shows. */
   Window top() {
      Window best = null;
      for (Window w : this.windows) {
         if (!w.min && (best == null || w.z > best.z)) {
            best = w;
         }
      }
      return best;
   }

   boolean hidden(Window w) {
      return this.peeked.contains(w);
   }

   private void showDesktop() {
      List<Window> up = new ArrayList<>();
      for (Window w : this.windows) {
         if (!w.min) {
            up.add(w);
         }
      }
      if (!up.isEmpty() || this.start || this.run || this.tasks) {
         this.start = this.run = this.tasks = false;
         for (Window w : up) {
            w.min = true;
         }
         this.peeked.addAll(up);
      } else {
         for (Window w : this.peeked) {
            w.min = false;
            w.z = ++this.front;
         }
         this.peeked.clear();
      }
   }

   private void snap(Shortcut shortcut) {
      Window w = this.top();
      if (w == null) {
         this.missed = true;
         return;
      }
      String now = w.snap;
      if (shortcut == Shortcut.DOWN && now.isEmpty()) {
         w.min = true;
         return;
      }
      w.snap = shortcut == Shortcut.DOWN ? "" : shortcut == Shortcut.UP ? "max"
         : now.equals(shortcut == Shortcut.LEFT ? "right" : "left") ? "" : shortcut == Shortcut.LEFT ? "left" : "right";
      w.z = ++this.front;
   }

   /**
    * What it looks like, to tell whether two screens match: the open windows in stacking order, each with its place in
    * the cascade and its snap, then the minimized or hidden ones (with the snap they come back to), and the menus. Whether an arrow missed is not seen.
    */
   String look() {
      List<Window> order = new ArrayList<>(this.windows);
      order.sort((a, b) -> a.min != b.min ? (a.min ? 1 : -1) : a.min ? a.slot - b.slot : a.z - b.z);
      StringBuilder s = new StringBuilder();
      for (Window w : order) {
         s.append(w.slot).append(w.snap).append(this.hidden(w) ? "hid" : w.min ? "min" : "").append(' ');   // a snap comes back with it
      }
      return s.append(this.start).append(this.run).append(this.tasks).toString();
   }

   /** A copy to press on, this one left as it is (whether an arrow missed is not kept). */
   private Screen copy() {
      Screen c = new Screen();
      for (Window w : this.windows) {
         Window v = new Window(w.slot);
         v.z = w.z;
         v.snap = w.snap;
         v.min = w.min;
         c.windows.add(v);
      }
      for (Window w : this.peeked) {
         c.peeked.add(c.windows.get(w.slot));   // a window's slot is its place in the list
      }
      c.start = this.start;
      c.run = this.run;
      c.tasks = this.tasks;
      c.front = this.front;
      return c;
   }

   /** Every press made from here on comes out the same for two screens with the same state: the look and Win+D's order. */
   private String state() {
      StringBuilder s = new StringBuilder(this.look()).append('|');
      for (Window w : this.peeked) {
         s.append(w.slot).append(' ');
      }
      return s.toString();
   }

   /** A search node: a screen, the press that made it from its parent, and how many presses from a clear desktop. */
   private static final class Node {
      final Screen screen;
      final Node parent;
      final Shortcut key;
      final int depth;
      final int bound;

      Node(Screen screen, Node parent, Shortcut key, int depth, int windows) {
         this.screen = screen;
         this.parent = parent;
         this.key = key;
         this.depth = depth;
         this.bound = depth + windows - screen.windows.size();   // each window still to open takes a Win+E
      }
   }

   /**
    * The fewest presses that leave a screen that looks the same as these steps leave, written as a list (a key pressed
    * again in a row is one step, counted), or null when no shorter list does, the screen is a clear desktop, the list
    * would need more than 8 steps, or the search gives up (each screen looked at costs 1 and 1 a window, out of budget). An A* search: a screen
    * can only gain windows, so a screen with fewer windows than the goal needs at least that many more presses.
    */
   static List<Step> fewest(List<Step> steps, int budget) {
      Screen goal = after(steps);
      String look = goal.look();
      int windows = goal.windows.size();
      int beat = 0;
      for (Step step : steps) {
         beat += step.times;
      }
      java.util.PriorityQueue<Node> open = new java.util.PriorityQueue<>((a, b) -> a.bound != b.bound ? a.bound - b.bound : b.depth - a.depth);
      java.util.Set<String> seen = new java.util.HashSet<>();
      open.add(new Node(new Screen(), null, null, 0, windows));
      while (!open.isEmpty() && budget > 0) {
         Node node = open.poll();
         budget -= 1 + node.screen.windows.size();   // a screen of many windows takes longer to copy and compare
         if (node.bound >= beat) {
            return null;   // nothing shorter
         }
         if (node.screen.look().equals(look)) {
            return node.depth == 0 ? null : runs(node);
         }
         if (!seen.add(node.screen.state())) {
            continue;
         }
         for (Shortcut s : Shortcut.values()) {
            Screen next = node.screen.copy();
            next.apply(s);
            if (next.windows.size() <= windows && !lost(next, goal) && !seen.contains(next.state())) {
               open.add(new Node(next, node, s, node.depth + 1, windows));
            }
         }
      }
      return null;
   }

   /** Whether a window is minimized for good (Win+Down; only Win+D's hidden ones come back) where the goal's is not. */
   private static boolean lost(Screen screen, Screen goal) {
      for (Window w : screen.windows) {
         Window g = goal.windows.get(w.slot);
         if (w.min && !screen.hidden(w) && !(g.min && !goal.hidden(g))) {
            return true;
         }
      }
      return false;
   }

   /** The presses that led to node as steps, a key again in a row counted on its step; null past 8 steps. */
   private static List<Step> runs(Node node) {
      List<Shortcut> keys = new ArrayList<>();
      for (Node n = node; n.parent != null; n = n.parent) {
         keys.add(0, n.key);
      }
      List<Step> steps = new ArrayList<>();
      for (Shortcut key : keys) {
         int last = steps.size() - 1;
         if (last >= 0 && steps.get(last).shortcut == key) {
            steps.set(last, new Step(key, steps.get(last).times + 1));
         } else {
            steps.add(new Step(key, 1));
         }
      }
      return steps.size() > WindowsEWindow.MAX_STEPS ? null : steps;
   }

   /** In words: "2 File Explorer windows: 1 on the left half, 1 on the right half." and what else is open. */
   String summary() {
      List<String> parts = new ArrayList<>();
      int n = this.windows.size();
      if (n > 0) {
         int left = 0, right = 0, max = 0, min = 0, hid = 0;
         for (Window w : this.windows) {
            if (this.hidden(w)) {
               hid++;
            } else if (w.min) {
               min++;
            } else if (w.snap.equals("left")) {
               left++;
            } else if (w.snap.equals("right")) {
               right++;
            } else if (w.snap.equals("max")) {
               max++;
            }
         }
         List<String> how = new ArrayList<>();
         count(how, left, "on the left half");
         count(how, right, "on the right half");
         count(how, max, "maximized");
         count(how, min, "minimized");
         count(how, hid, "hidden by Win+D");
         parts.add(n + " File Explorer window" + (n == 1 ? "" : "s") + (how.isEmpty() ? "" : ": " + String.join(", ", how)));
      }
      if (this.start) {
         parts.add("the Start menu open");
      }
      if (this.run) {
         parts.add("the Run box open");
      }
      if (this.tasks) {
         parts.add("task view open");
      }
      String s = parts.isEmpty() ? "Nothing open" : String.join("; ", parts);
      s = Character.toUpperCase(s.charAt(0)) + s.substring(1) + ".";
      return this.missed ? s + " The arrows found no File Explorer window to move." : s;
   }

   private static void count(List<String> how, int n, String what) {
      if (n > 0) {
         how.add(n + " " + what);
      }
   }
}
