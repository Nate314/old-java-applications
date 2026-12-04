package tankgame;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Insets;
import java.awt.Toolkit;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.File;
import java.util.Random;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;

@SuppressWarnings("serial")
public class Main extends JFrame
{
    private static final File RECORD_FILE = new File(System.getProperty("user.home", "."), ".tankgame-record.txt");

    public Main(Boolean visibility)
    {
        this.setDefaultCloseOperation(EXIT_ON_CLOSE);
        // 500 px wide, or the screen's width if that is narrower (a phone held upright, in the browser).
        Dimension screen = Toolkit.getDefaultToolkit().getScreenSize();
        int width = Math.min(500, screen.width);
        // A phone held upright (in the browser, most of all as an app of its own): the field takes the screen's height,
        // up to 2.2 times its width, and the tanks start at the bottom and the top (Arena.upright).
        boolean upright = width < 500 && width >= Arena.UPRIGHT_WIDTH && screen.height >= Arena.UPRIGHT_HEIGHT;
        // In the browser a window knows its edges before it shows; this never happens on a desktop's screen.
        Insets edges = getInsets();
        int height = upright ? Math.min(screen.height, width * 11 / 5) : 500 - edges.top - edges.bottom;
        // The upright field is the whole screen, so the window's edges hang past it (the site fits the field to the screen).
        this.setSize(width + (upright ? edges.left + edges.right : 0), height + edges.top + edges.bottom);
        int[][] starts = Arena.starts(width, height);
        this.setTitle("TankGame");
        // Red also follows the mouse or a finger on the field (PointerControls).
        PointerControls pointer = new PointerControls(new KeyControls(this, KeyEvent.VK_W, KeyEvent.VK_A,
                        KeyEvent.VK_S, KeyEvent.VK_D, KeyEvent.VK_Q));
        Tank red = new Tank("Red", new Color(214, 58, 46), pointer, starts[0][0], starts[0][1], starts[0][2]);
        pointer.drive(red);
        Tank green = new Tank("Green", new Color(66, 170, 64), new KeyControls(this, KeyEvent.VK_UP, KeyEvent.VK_LEFT,
                        KeyEvent.VK_DOWN, KeyEvent.VK_RIGHT, KeyEvent.VK_M), starts[1][0], starts[1][1], starts[1][2]);
        // Read after the window exists: in the browser, saved files are restored once the first window is made.
        Record record = Record.load(RECORD_FILE);
        Battle battle = new Battle(red, green, new ComputerControls(new Random()), record);
        battle.setSupplies(record.supplies());
        battle.setField(Arena.cells(record.field()));
        battle.setSounds(Sounds.open(record.sound()));
        GamePanel panel = new GamePanel(battle);
        // C: watch the computer play both tanks (Battle.toggleWatch). X: supply drops on / off. B: build a battlefield. V: sound.
        // P: pause.
        this.addKeyListener(new KeyAdapter()
        {
            @Override
            public void keyPressed(KeyEvent e)
            {
                claimFocus();
                if (e.getKeyCode() == KeyEvent.VK_P) battle.togglePause();
                if (e.getKeyCode() == KeyEvent.VK_C) battle.toggleWatch();
                if (e.getKeyCode() == KeyEvent.VK_X) battle.toggleSupplies();
                if (e.getKeyCode() == KeyEvent.VK_B) battle.toggleBuild();
                if (e.getKeyCode() == KeyEvent.VK_V) battle.toggleSound();
            }
        });
        // A match pauses when the window loses the keyboard (another window, another tab, a click outside the page's game).
        this.addFocusListener(new FocusAdapter()
        {
            @Override
            public void focusLost(FocusEvent e)
            {
                battle.pause(true);
            }
        });
        panel.addMouseListener(new MouseAdapter()
        {
            @Override
            public void mousePressed(MouseEvent e)
            {
                claimFocus();
            }
        });
        this.add(panel);
        this.setVisible(visibility);
        panel.start();
    }

    /**
     * Makes the window its own focus owner once someone plays, so its focus listener hears the keyboard leave. On the
     * desktop it already is; in the browser a game's window has none until asked, and asking at a press never pulls the
     * page's focus away from anything (the press put it here).
     */
    private void claimFocus()
    {
        if (!isFocusOwner()) requestFocusInWindow();
    }

    public static void main(String[] args)
    {
        SwingUtilities.invokeLater(() -> new Main(true));
    }
}
