package ultimateticktacktoe;

import java.util.Random;

/**
 * Win in two: a position from a game the computer plays against itself, X to move, where X cannot win the game at
 * once but has a move after which every answer of O's leaves X a move that wins it. Only one or two moves do that.
 */
final class Puzzle {
   /** Random games tried before settling for a puzzle with more than two forcing moves (the page waits while one is found). */
   private static final int TRIES = 400;

   private Puzzle() {
   }

   /** A new puzzle, as the moves (a FriendLink code) that lead to it. */
   static String make(Random random) {
      String fallback = null;
      for (int game = 0; fallback == null || game < TRIES; game++) {
         GameState state = new GameState();
         StringBuilder code = new StringBuilder();
         while (state.winner == null) {
            // From the twentieth move on, boards are won often enough for the game to be one move from its end.
            if (state.xTurn && code.length() >= 40 && Computer.winningMove(state, state.legalMoves()) < 0) {
               int forcing = firstMoves(state).length;
               if (forcing > 0 && forcing <= 2) {
                  return code.toString();
               }
               if (forcing > 0 && fallback == null) {
                  fallback = code.toString();
               }
            }
            int move = Computer.easyMove(state, random);
            state.play(move / 9, move % 9);
            code.append(FriendLink.moveCode(move));
         }
      }
      return fallback;
   }

   /** The moves of the side to move after which it wins the game whatever the answer. */
   static int[] firstMoves(GameState state) {
      int[] moves = state.legalMoves();
      int count = 0;
      for (int move : moves) {
         GameState after = state.copy();
         after.play(move / 9, move % 9);
         if (forces(after)) {
            moves[count++] = move;
         }
      }
      return java.util.Arrays.copyOf(moves, count);
   }

   /** The game goes on and every answer of the side to move leaves the other side a move that wins the game. */
   static boolean forces(GameState state) {
      if (state.winner != null) {
         return false;
      }
      for (int reply : state.legalMoves()) {
         GameState next = state.copy();
         next.play(reply / 9, reply % 9);
         if (Computer.winningMove(next, next.legalMoves()) < 0) {
            return false;
         }
      }
      return true;
   }
}
