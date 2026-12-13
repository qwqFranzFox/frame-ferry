package dev.a6300.companion.ui;

/**
 * Pure grid math for 图库: three columns on a phone, as many ~190 dp tiles as
 * fit once the window is wider. No Android types, so the tablet sizes are
 * testable on the JVM.
 */
public final class GridView {

    /** Below this the album is a phone album. */
    public static final int MIN_COLUMNS = 3;

    /** Preferred tile edge; columns grow to keep tiles near this size. */
    public static final int TARGET_CELL_DP = 190;

    private GridView() {
    }

    public static int columns(int availablePx, int targetCellPx) {
        return columns(availablePx, targetCellPx, MIN_COLUMNS);
    }

    /** Contact sheets want two columns on a phone, not three. */
    public static int columns(int availablePx, int targetCellPx, int minColumns) {
        int floor = Math.max(1, minColumns);
        if (availablePx <= 0) return floor;
        return Math.max(floor, availablePx / Math.max(1, targetCellPx));
    }

    public static int cellSize(int availablePx, int columns, int gapPx) {
        int n = Math.max(1, columns);
        return Math.max(1, (availablePx - gapPx * (n - 1)) / n);
    }
}
