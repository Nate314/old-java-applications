package simplealgorithms;

/**
 * Numbers drawn by hand for the Sorting race: n values from 1 to n, set by dragging across their bars. A stroke
 * joins each point to the one before it, so a fast drag leaves no bar behind.
 */
final class SortDraw {
	int[] values;
	/** The bar and value of the stroke's last point, or -1 between strokes. */
	private int lastIndex = -1;
	private int lastValue;

	SortDraw(int[] values) {
		this.values = values.clone();
	}

	/**
	 * A point of a stroke: sets the bar at index (kept inside the list) to value (kept from 1 to n), and the bars
	 * between it and the stroke's last point to the values on the line between them. Returns the value set.
	 */
	int stroke(int index, int value) {
		int n = values.length;
		index = Math.max(0, Math.min(n - 1, index));
		value = Math.max(1, Math.min(n, value));
		int from = lastIndex < 0 ? index : lastIndex;
		int fromValue = lastIndex < 0 ? value : lastValue;
		for (int i = Math.min(from, index); i <= Math.max(from, index); i++) {
			values[i] = from == index ? value : fromValue + Math.round((float) (value - fromValue) * (i - from) / (index - from));
		}
		lastIndex = index;
		lastValue = value;
		return value;
	}

	/** The stroke ended: the next point starts a new one. */
	void lift() {
		lastIndex = -1;
	}

	/** The same shape on n bars, its heights scaled to run from 1 to n. */
	void resize(int n) {
		int old = values.length;
		int[] resized = new int[n];
		for (int i = 0; i < n; i++) {
			resized[i] = Math.max(1, Math.min(n, (values[i * old / n] * n + old / 2) / old));
		}
		values = resized;
		lift();
	}
}
