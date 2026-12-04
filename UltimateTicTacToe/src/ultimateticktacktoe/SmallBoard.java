package ultimateticktacktoe;

import java.awt.Toolkit;
import javax.swing.JPanel;

public final class SmallBoard extends JPanel {
   public CellButton[] cells = new CellButton[9];
   private int cellWidth;
   private int cellHeight;

   public SmallBoard(GameFrame game, int boardIndex) {
      int boardSize = (int)(Toolkit.getDefaultToolkit().getScreenSize().getHeight() / 3.5);
      this.setSize(boardSize, boardSize);
      this.setLayout(null);
      this.setBackground(CellButton.BACKGROUND);

      for (int cell = 0; cell < 9; cell++) {
         this.cells[cell] = new CellButton(game, boardIndex, cell);
         this.add(this.cells[cell]);
      }

      this.layoutCells();
   }

   /** Makes this the close-up, showing board {@code index}: its cells paint and play that board's cells. */
   void closeUp(int index) {
      for (CellButton cell : this.cells) {
         cell.closeUp(index);
      }
      this.repaint();
   }

   /** Three by three cells filling the board; the cells draw their marks to fit. */
   public final void layoutCells() {
      this.cellWidth = this.getWidth() / 3;
      this.cellHeight = this.getHeight() / 3;
      for (int cell = 0; cell < this.cells.length; cell++) {
         this.cells[cell].setBounds(cell % 3 * this.cellWidth, cell / 3 * this.cellHeight, this.cellWidth, this.cellHeight);
      }
   }
}
