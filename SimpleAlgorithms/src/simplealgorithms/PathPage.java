package simplealgorithms;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Pathfinding: draw walls and mud on a grid, drag the start and goal, and watch one of five searches look for the way,
 * cell by cell. A table beside the grid runs all five on the same map every time it changes, so drawing a wall shows
 * at once which searches find the cheapest way and how many cells each had to look at. All five (the sixth choice, and
 * the first view) races the five on small copies of the map, one cell each per tick, and lists them as they reach the
 * goal.
 */
class PathPage extends Page {
	private static final int CELL = 16;
	/** Narrow, the table goes under the grid, with the search's idea beside it. */
	private static final int GX = NARROW ? 8 : 16;
	private static final int GY = NARROW ? 84 : 64;
	private static final int PX = NARROW ? 8 : GX + Grid.COLS * CELL + 16;
	private static final int ROW_TOP = NARROW ? GY + Grid.ROWS * CELL + 30 : GY + 16;
	/** The table's right edge, and where the idea's lines go. */
	private static final int TABLE_RIGHT = NARROW ? PX + 222 : LabPanel.WIDTH - 8;
	private static final int IDEA_X = NARROW ? TABLE_RIGHT + 12 : PX + 4;
	private static final int IDEA_W = LabPanel.WIDTH - 8 - IDEA_X;
	private static final int ROW = 24;
	private static final double[] SPEEDS = { 0.5, 2, 6, 20 };
	private static final int[] PATH_SPEEDS = { 1, 1, 2, 4 };
	private static final String[] SPEED_NAMES = { "Slow", "Normal", "Fast", "Turbo" };
	private static final Color MUD = new Color(170, 128, 84);
	private static final Color MUD_DOT = new Color(120, 86, 52);
	private static final Color LOOKED_NEW = new Color(150, 190, 236, 170);
	private static final Color LOOKED_OLD = new Color(105, 150, 215, 170);
	private static final Color SEEN = new Color(255, 214, 90, 200);
	private static final Color NOW = new Color(232, 146, 40);

	/** The sixth choice of search: all five at once, each on its own small map. */
	private static final int ALL = Paths.NAMES.length;
	private static final int TILE_CELL = 7;
	private static final int TILE_W = Grid.COLS * TILE_CELL;
	private static final int TILE_H = Grid.ROWS * TILE_CELL;
	private static final int TILE_COLS = NARROW ? 2 : 3;
	private static final int TILE_GAP = 20;
	/** A tile's name line above its map, and the space under it. */
	private static final int TILE_LABEL = 18;
	private static final int TILE_ROW = TILE_LABEL + TILE_H + 10;
	private static final int TILE_LEFT = (LabPanel.WIDTH - TILE_COLS * TILE_W - (TILE_COLS - 1) * TILE_GAP) / 2;

	/** What a press on the grid started: moving an end, or painting one kind of cell. */
	private static final int NONE = -1;
	private static final int MOVE_START = -2;
	private static final int MOVE_GOAL = -3;

	private final Random random = new Random();
	private Grid grid;
	private Paths.Search[] searches;
	private int algorithm = ALL;
	private int tool = Grid.WALL;
	private int speed = 1;
	private boolean playing = true;
	/** Cells of the shown search looked at so far, and steps of its way drawn so far. */
	private double shown;
	private int pathShown;

	private int dragging = NONE;
	private int lastCell = -1;
	private boolean edited;
	private int hoverRow = -1;
	/** The big grid's cell under the tap that left the race, and until when a press there is that tap again. */
	private int pickedCell = -1;
	private long pickedUntil;

	private final Button play;
	private final Button algorithmButton;
	private final Button toolButton;
	private final Button speedButton;

	PathPage() {
		super("Pathfinding");
		play = button("Pause", ' ', this::togglePlay);
		algorithmButton = button("", 'a', () -> pick((algorithm + 1) % (ALL + 1)));
		toolButton = button("", 'd', () -> {
			tool = tool == Grid.WALL ? Grid.MUD : Grid.WALL;
			labels();
		});
		button("New maze", 'm', () -> replace(Grid.maze(random)));
		button("Example", 'x', () -> replace(Grid.sample()));
		button("Clear", 'c', this::clear);
		speedButton = button("", 'f', () -> {
			speed = (speed + 1) % SPEEDS.length;
			labels();
		});
		Grid.Saved saved = Grid.Saved.load(Grid.Saved.FILE);
		grid = saved != null ? saved.grid : Grid.sample();
		if (saved != null && saved.search >= 0 && saved.search <= ALL) {
			algorithm = saved.search;
		}
		searches = Paths.all(grid);
		restart();
	}

	private Paths.Search search() {
		return searches[algorithm];
	}

	private boolean race() {
		return algorithm == ALL;
	}

	/** The race's clock, in cells: each search looks at one cell per unit, then draws its way one cell per unit. */
	private int raceEnd() {
		int end = 0;
		for (Paths.Search search : searches) {
			end = Math.max(end, search.order.length + (search.found() ? search.path.length : 0));
		}
		return end;
	}

	/** The searches that have reached the goal by the race's clock, fewest cells looked at first. */
	private List<Paths.Search> finishers() {
		List<Paths.Search> done = new ArrayList<>();
		for (Paths.Search search : searches) {
			if (search.found() && shown >= search.order.length) {
				done.add(search);
			}
		}
		done.sort((a, b) -> Integer.compare(a.order.length, b.order.length));
		return done;
	}

	private int cheapest() {
		int cheapest = Integer.MAX_VALUE;
		for (Paths.Search search : searches) {
			if (search.found()) {
				cheapest = Math.min(cheapest, search.cost);
			}
		}
		return cheapest;
	}

	private void labels() {
		play.label = playing ? "Pause" : done() ? "Again" : "Play";
		algorithmButton.label = race() ? "All five" : Paths.SHORT_NAMES[algorithm];
		toolButton.label = tool == Grid.WALL ? "Walls" : "Mud";
		speedButton.label = SPEED_NAMES[speed];
	}

	private int pathLength() {
		return search().found() ? search().path.length : 0;
	}

	private boolean done() {
		if (race()) {
			return shown >= raceEnd();
		}
		return shown >= search().order.length && pathShown >= pathLength();
	}

	/** Plays the shown search from its first cell. */
	private void restart() {
		shown = 0;
		pathShown = 0;
		playing = true;
		labels();
	}

	/** Shows the whole of the shown search at once. */
	private void finish() {
		shown = race() ? raceEnd() : search().order.length;
		pathShown = pathLength();
		playing = false;
		labels();
	}

	private void pick(int index) {
		algorithm = index;
		save();
		restart();
	}

	private void togglePlay() {
		if (done()) {
			restart();
			return;
		}
		playing = !playing;
		labels();
	}

	private void step() {
		playing = false;
		if (race()) {
			shown = Math.min(raceEnd(), Math.floor(shown) + 1);
		} else if (shown < search().order.length) {
			shown = Math.floor(shown) + 1;
		} else if (pathShown < pathLength()) {
			pathShown = pathLength();
		}
		labels();
	}

	/** One cell back, paused: a drawn way goes first, then the cells looked at, last one first. */
	private void back() {
		playing = false;
		if (pathShown > 0 && !race()) {
			pathShown = 0;
		} else {
			shown = Math.max(0, Math.ceil(shown) - 1);
		}
		labels();
	}

	private void replace(Grid next) {
		grid = next;
		searches = Paths.all(grid);
		save();
		restart();
	}

	private void clear() {
		Grid empty = grid.copy();
		java.util.Arrays.fill(empty.cells, Grid.OPEN);
		replace(empty);
	}

	private void changed() {
		searches = Paths.all(grid);
		edited = true;
		finish();
	}

	private void save() {
		new Grid.Saved(grid, algorithm).save(Grid.Saved.FILE);
	}

	@Override
	boolean tick() {
		if (!playing) {
			return false;
		}
		if (race() && shown < raceEnd()) {
			shown = Math.min(raceEnd(), shown + SPEEDS[speed]);
		} else if (race()) {
			playing = false;
			labels();
		} else if (shown < search().order.length) {
			shown = Math.min(search().order.length, shown + SPEEDS[speed]);
		} else if (pathShown < pathLength()) {
			pathShown = Math.min(pathLength(), pathShown + PATH_SPEEDS[speed]);
		} else {
			playing = false;
			labels();
		}
		return true;
	}

	@Override
	boolean key(KeyEvent event) {
		if (event.getKeyCode() == KeyEvent.VK_RIGHT || Character.toLowerCase(event.getKeyChar()) == 's') {
			step();
			return true;
		}
		if (event.getKeyCode() == KeyEvent.VK_LEFT || Character.toLowerCase(event.getKeyChar()) == 'b') {
			back();
			return true;
		}
		return false;
	}

	private static int cellAt(int x, int y) {
		if (x < GX || y < GY) {
			return -1;
		}
		int cx = (x - GX) / CELL;
		int cy = (y - GY) / CELL;
		return Grid.inside(cx, cy) ? Grid.at(cx, cy) : -1;
	}

	private static int rowAt(int x, int y) {
		if (x < PX || x >= TABLE_RIGHT || y < ROW_TOP) {
			return -1;
		}
		int row = (y - ROW_TOP) / ROW;
		return row <= ALL ? row : -1;
	}

	/** The race's tile (its name line or its map) under a point, or -1. */
	private static int tileAt(int x, int y) {
		for (int i = 0; i < ALL; i++) {
			if (x >= tileX(i) && x < tileX(i) + TILE_W && y >= tileY(i) - TILE_LABEL && y < tileY(i) + TILE_H) {
				return i;
			}
		}
		return -1;
	}

	/** Where a tile's map starts: three across and two down when wide (the sixth place holds the finish), two across narrow. */
	private static int tileX(int i) {
		return TILE_LEFT + i % TILE_COLS * (TILE_W + TILE_GAP);
	}

	private static int tileY(int i) {
		return GY + TILE_LABEL + i / TILE_COLS * TILE_ROW;
	}

	@Override
	void click(int x, int y) {
		if (race()) {
			int tile = tileAt(x, y);
			if (tile >= 0) {
				pick(tile);
				// A finger's tap can reach the lab twice; the second must not draw a wall on the big grid under it.
				pickedCell = cellAt(x, y);
				pickedUntil = System.currentTimeMillis() + 2000;
			}
			return;
		}
		int row = rowAt(x, y);
		if (row >= 0) {
			pick(row);
			return;
		}
		int cell = cellAt(x, y);
		boolean again = cell == pickedCell && System.currentTimeMillis() < pickedUntil;
		pickedCell = -1;
		if (cell < 0 || again) {
			return;
		}
		if (cell == grid.start) {
			dragging = MOVE_START;
		} else if (cell == grid.goal) {
			dragging = MOVE_GOAL;
		} else {
			// Pressing a cell already of the tool's kind rubs out; anything else paints the tool.
			dragging = grid.cells[cell] == tool ? Grid.OPEN : tool;
			grid.cells[cell] = dragging;
			changed();
		}
		lastCell = cell;
	}

	@Override
	void drag(int x, int y) {
		int cell = cellAt(x, y);
		if (dragging == NONE || cell < 0 || cell == lastCell) {
			return;
		}
		if (dragging == MOVE_START || dragging == MOVE_GOAL) {
			if (grid.cells[cell] != Grid.WALL && cell != grid.start && cell != grid.goal) {
				if (dragging == MOVE_START) {
					grid.start = cell;
				} else {
					grid.goal = cell;
				}
				changed();
			}
			lastCell = cell;
			return;
		}
		// Every cell on the line from the last one, so a quick drag leaves no gaps.
		int x0 = lastCell % Grid.COLS;
		int y0 = lastCell / Grid.COLS;
		int x1 = cell % Grid.COLS;
		int y1 = cell / Grid.COLS;
		int n = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0));
		for (int i = 1; i <= n; i++) {
			int c = Grid.at(x0 + Math.round((float) (x1 - x0) * i / n), y0 + Math.round((float) (y1 - y0) * i / n));
			if (c != grid.start && c != grid.goal) {
				grid.cells[c] = dragging;
			}
		}
		lastCell = cell;
		changed();
	}

	@Override
	boolean drags() {
		return true;
	}

	@Override
	void release() {
		dragging = NONE;
		lastCell = -1;
		if (edited) {
			edited = false;
			save();
		}
	}

	@Override
	void hover(int x, int y) {
		hoverRow = race() ? tileAt(x, y) : rowAt(x, y);
	}

	@Override
	void paint(Graphics2D g, int w, int h) {
		text(g, "Pathfinding", TITLE, INK, 20, 32);
		boolean lost = race() ? !searches[0].found() && done() : !search().found() && shown >= search().order.length;
		text(g, status(), BOLD, lost ? RED : INK, w - 20 - width(g, status(), BOLD), 32);
		if (race()) {
			paragraph(g, "All five searches on the same map, one cell each per tick. Click a map to follow it and draw.",
					TEXT, PENCIL, 20, 54, w - 40, 0, 16, 2);
			paintRace(g, w, h);
			return;
		}
		paragraph(g, "Drag on the grid to draw " + (tool == Grid.WALL ? "walls" : "mud") + (NARROW ? "" : " (D switches)")
				+ ", drag S or G to move them. Every search reruns as you draw.", TEXT, PENCIL, 20, 54, w - 40, 0, 16, 2);
		int looked = (int) Math.min(shown, search().order.length);
		paintMap(g, search(), looked, pathShown, GX, GY, CELL);
		paintTable(g);
	}

	/** A search's map at a cell size: its cells looked at up to {@code looked}, and the first {@code drawn} cells of its way. */
	private void paintMap(Graphics2D g, Paths.Search search, int looked, int drawn, int gx, int gy, int size) {
		paintGrid(g, search, looked, gx, gy, size);
		paintPath(g, search.path, drawn, gx, gy, size);
		paintEnd(g, grid.start, GREEN, "S", gx, gy, size);
		paintEnd(g, grid.goal, RED, "G", gx, gy, size);
	}

	/** All five: a small map per search on the race's clock, then the order they reached the goal in. */
	private void paintRace(Graphics2D g, int w, int h) {
		int cheapest = cheapest();
		List<Paths.Search> finishers = finishers();
		String[] places = { "1st", "2nd", "3rd", "4th", "5th" };
		for (int i = 0; i < ALL; i++) {
			Paths.Search search = searches[i];
			int x = tileX(i);
			int y = tileY(i);
			int looked = (int) Math.min(shown, search.order.length);
			int drawn = search.found() ? (int) Math.max(0, Math.min(search.path.length, shown - search.order.length)) : 0;
			paintMap(g, search, looked, drawn, x, y, TILE_CELL);
			if (i == hoverRow) {
				g.setColor(INK);
				g.setStroke(new BasicStroke(3f));
				g.drawRect(x - 1, y - 1, TILE_W + 2, TILE_H + 2);
				g.setStroke(new BasicStroke(1f));
			}
			int place = finishers.indexOf(search);
			String name = (place >= 0 ? places[place] + "  " : "") + Paths.NAMES[i];
			text(g, name, BOLD, INK, x, y - 5);
			String note = looked < search.order.length ? looked + " looked" : !search.found() ? "no way" : looked + " looked, cost " + search.cost;
			boolean best = search.found() && looked == search.order.length && search.cost == cheapest;
			text(g, note, best ? BOLD : SMALL, best ? GREEN : PENCIL, x + TILE_W - width(g, note, best ? BOLD : SMALL), y - 5);
		}
		// The sixth place: the finish, filled in as the searches reach the goal.
		int x = tileX(ALL);
		int y = tileY(ALL) - 5;
		int room = Math.min(TILE_W + 40, w - 8 - x);
		text(g, "Reached the goal", BOLD, INK, x, y);
		y += 20;
		for (int i = 0; i < finishers.size(); i++) {
			Paths.Search search = finishers.get(i);
			text(g, places[i] + "  " + Paths.NAMES[search.algorithm], TEXT, INK, x, y);
			String cells = search.order.length + " cells";
			text(g, cells, SMALL, PENCIL, x + room - width(g, cells, SMALL), y);
			y += 18;
		}
		if (finishers.isEmpty()) {
			text(g, searches[0].found() || !done() ? "Not yet: all still looking" : "None: there is no way through", SMALL, PENCIL, x, y);
			y += 18;
		}
		if (finishers.size() == ALL) {
			List<String> best = new ArrayList<>();
			for (Paths.Search search : searches) {
				if (search.cost == cheapest) {
					best.add(Paths.NAMES[search.algorithm]);
				}
			}
			paragraph(g, "Cheapest way, cost " + cheapest + ": " + String.join(", ", best) + ". The place is the number of cells looked at.",
					SMALL, GREEN, x, y + 4, room, 0, 14, NARROW ? 4 : 3);
		}
	}

	private String status() {
		if (race()) {
			List<Paths.Search> finishers = finishers();
			if (!searches[0].found() && done()) {
				return "No way through: the goal is walled off";
			}
			return finishers.isEmpty() ? "All five are looking: " + (int) shown + " cells" : "First to the goal: " + Paths.NAMES[finishers.get(0).algorithm];
		}
		Paths.Search search = search();
		int looked = (int) Math.min(shown, search.order.length);
		if (looked < search.order.length) {
			return Paths.NAMES[algorithm] + " is looking: " + looked + " cells";
		}
		if (!search.found()) {
			return "No way through: the goal is walled off";
		}
		return Paths.NAMES[algorithm] + ": " + search.steps() + " steps, cost " + search.cost;
	}

	private void paintGrid(Graphics2D g, Paths.Search search, int looked, int gx, int gy, int size) {
		int latest = looked > 0 && looked < search.order.length ? search.order[looked - 1] : -1;
		g.setColor(Color.WHITE);
		g.fillRect(gx, gy, Grid.COLS * size, Grid.ROWS * size);
		for (int cell = 0; cell < grid.cells.length; cell++) {
			int x = gx + cell % Grid.COLS * size;
			int y = gy + cell / Grid.COLS * size;
			int kind = grid.cells[cell];
			if (kind == Grid.WALL) {
				g.setColor(INK);
				g.fillRect(x, y, size, size);
				continue;
			}
			if (kind == Grid.MUD) {
				g.setColor(MUD);
				g.fillRect(x, y, size, size);
			}
			int at = search.lookedAt[cell];
			if (cell == latest) {
				g.setColor(NOW);
				g.fillRect(x, y, size, size);
			} else if (at >= 0 && at < looked) {
				// Cells looked at early are pale, late ones deep, so the order of the search shows.
				g.setColor(blend(LOOKED_NEW, LOOKED_OLD, search.order.length <= 1 ? 0 : (double) at / (search.order.length - 1)));
				g.fillRect(x, y, size, size);
			} else if (search.seenAt[cell] >= 0 && search.seenAt[cell] <= looked && (looked < search.order.length || !search.found())) {
				g.setColor(SEEN);
				g.fillRect(x, y, size, size);
			}
			if (kind == Grid.MUD) {
				// The dots go over the search's colors, so mud still shows where a search has been.
				g.setColor(MUD_DOT);
				g.fillOval(x + size * 3 / 16, y + size / 4, size / 4, size / 4);
				g.fillOval(x + size * 10 / 16, y + size * 9 / 16, size / 4, size / 4);
			}
		}
		g.setColor(new Color(31, 58, 104, 40));
		for (int i = 1; i < Grid.COLS; i++) {
			g.drawLine(gx + i * size, gy, gx + i * size, gy + Grid.ROWS * size);
		}
		for (int i = 1; i < Grid.ROWS; i++) {
			g.drawLine(gx, gy + i * size, gx + Grid.COLS * size, gy + i * size);
		}
		g.setColor(INK);
		g.setStroke(new BasicStroke(1.5f));
		g.drawRect(gx, gy, Grid.COLS * size, Grid.ROWS * size);
		g.setStroke(new BasicStroke(1f));
	}

	private static Color blend(Color a, Color b, double t) {
		return new Color((int) (a.getRed() + (b.getRed() - a.getRed()) * t), (int) (a.getGreen() + (b.getGreen() - a.getGreen()) * t),
				(int) (a.getBlue() + (b.getBlue() - a.getBlue()) * t), a.getAlpha());
	}

	private static void paintPath(Graphics2D g, int[] path, int drawn, int gx, int gy, int size) {
		if (path == null || drawn < 2) {
			return;
		}
		g.setColor(RED);
		g.setStroke(new BasicStroke(size * 3.5f / CELL, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
		for (int i = 1; i < drawn; i++) {
			g.drawLine(centerX(path[i - 1], gx, size), centerY(path[i - 1], gy, size), centerX(path[i], gx, size), centerY(path[i], gy, size));
		}
		g.setStroke(new BasicStroke(1f));
	}

	private static int centerX(int cell, int gx, int size) {
		return gx + cell % Grid.COLS * size + size / 2;
	}

	private static int centerY(int cell, int gy, int size) {
		return gy + cell / Grid.COLS * size + size / 2;
	}

	/** The start or goal: a ring with its letter, or on a small map just the dot. */
	private static void paintEnd(Graphics2D g, int cell, Color color, String label, int gx, int gy, int size) {
		int x = centerX(cell, gx, size);
		int y = centerY(cell, gy, size);
		int r = size / 2;
		g.setColor(color);
		g.fillOval(x - r, y - r, 2 * r, 2 * r);
		g.setColor(Color.WHITE);
		g.setStroke(new BasicStroke(1.5f));
		g.drawOval(x - r, y - r, 2 * r, 2 * r);
		g.setStroke(new BasicStroke(1f));
		if (size >= CELL) {
			centered(g, label, SMALL_BOLD, Color.WHITE, x, y + 4);
		}
	}

	private static final Font SMALL_BOLD = new Font("SansSerif", Font.BOLD, 11);
	private static final int[] COLUMNS = { PX + 122, PX + 160, PX + 196 };

	private void paintTable(Graphics2D g) {
		String[] heads = { "looked", "steps", "cost" };
		for (int i = 0; i < heads.length; i++) {
			text(g, heads[i], SMALL, PENCIL, COLUMNS[i] - width(g, heads[i], SMALL), ROW_TOP - 6);
		}
		int fewestLooked = Integer.MAX_VALUE;
		int fewestSteps = Integer.MAX_VALUE;
		int cheapest = Integer.MAX_VALUE;
		for (Paths.Search search : searches) {
			if (search.found()) {
				fewestLooked = Math.min(fewestLooked, search.order.length);
				fewestSteps = Math.min(fewestSteps, search.steps());
				cheapest = Math.min(cheapest, search.cost);
			}
		}
		for (int i = 0; i < searches.length; i++) {
			Paths.Search search = searches[i];
			int y = ROW_TOP + i * ROW;
			if (i == algorithm || i == hoverRow) {
				g.setColor(i == algorithm ? Color.WHITE : new Color(255, 252, 236));
				g.fillRoundRect(PX, y, TABLE_RIGHT - PX, ROW - 3, 10, 10);
				if (i == algorithm) {
					g.setColor(INK);
					g.setStroke(new BasicStroke(1.5f));
					g.drawRoundRect(PX, y, TABLE_RIGHT - PX, ROW - 3, 10, 10);
					g.setStroke(new BasicStroke(1f));
				}
			}
			text(g, Paths.NAMES[i], BOLD, INK, PX + 8, y + 16);
			String[] cells = { String.valueOf(search.order.length), search.found() ? String.valueOf(search.steps()) : "-",
					search.found() ? String.valueOf(search.cost) : "-" };
			boolean[] best = { search.found() && search.order.length == fewestLooked, search.found() && search.steps() == fewestSteps,
					search.found() && search.cost == cheapest };
			for (int c = 0; c < cells.length; c++) {
				Font font = best[c] ? BOLD : TEXT;
				text(g, cells[c], font, best[c] ? GREEN : INK, COLUMNS[c] - width(g, cells[c], font), y + 16);
			}
		}
		// The sixth row goes back to the race.
		int all = ROW_TOP + ALL * ROW;
		if (hoverRow == ALL) {
			g.setColor(new Color(255, 252, 236));
			g.fillRoundRect(PX, all, TABLE_RIGHT - PX, ROW - 3, 10, 10);
		}
		text(g, "All five at once", BOLD, INK, PX + 8, all + 16);
		text(g, "race", SMALL, PENCIL, COLUMNS[2] - width(g, "race", SMALL), all + 16);
		int y = NARROW ? ROW_TOP + 12 : all + ROW + 14;
		for (String line : wrap(g, Paths.IDEAS[algorithm], TEXT, IDEA_W, 0)) {
			text(g, line, TEXT, INK, IDEA_X, y);
			y += 17;
		}
		y += 4;
		for (String line : wrap(g, "Green: best in its column. A step onto mud costs " + Grid.MUD_COST + ", onto open ground 1.",
				SMALL, IDEA_W, 0)) {
			text(g, line, SMALL, PENCIL, IDEA_X, y);
			y += 14;
		}
	}
}
