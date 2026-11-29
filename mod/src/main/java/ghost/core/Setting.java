package ghost.core;

public class Setting {
    public enum Type { BOOL, NUMBER, COLOR }

    public final String name;
    public final Type type;
    public boolean on;
    public double num, min, max;
    public int color;

    private Setting(String name, Type type) { this.name = name; this.type = type; }

    public static Setting bool(String name, boolean def) { Setting s = new Setting(name, Type.BOOL); s.on = def; return s; }
    public static Setting number(String name, double def, double min, double max) {
        Setting s = new Setting(name, Type.NUMBER); s.num = def; s.min = min; s.max = max; return s;
    }
    public static Setting color(String name, int argb) { Setting s = new Setting(name, Type.COLOR); s.color = argb; return s; }

    public float f() { return (float) num; }
    public int i() { return (int) Math.round(num); }
}
