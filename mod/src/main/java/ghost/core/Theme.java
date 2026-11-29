package ghost.core;

public class Theme {
    public static final String[] NAMES = {"Purple", "Blue", "Red", "Green", "AMOLED"};
    private static final int[] ACCENT = {0xFF8B5CF6, 0xFF3B82F6, 0xFFEF4444, 0xFF22C55E, 0xFFA78BFA};
    public static int index = 0;

    public static int accent() { return ACCENT[index]; }
    public static int panel() { return index == 4 ? 0xFF000000 : 0xF0141428; }
    public static int bg() { return index == 4 ? 0xE6000000 : 0xCC07070F; }
}
