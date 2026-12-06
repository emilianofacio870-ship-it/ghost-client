package ghost.core;

public class Setting {
    public enum Type { BOOL, NUMBER, COLOR, SELECT, TEXT }

    public final String name;
    public final Type type;
    public boolean on, defOn;
    public double num, min, max, step, defNum;
    public int color, defColor;
    public String[] options = new String[0];
    public int idx, defIdx;
    public String text = "", defText = "";

    private Setting(String name, Type type) { this.name = name; this.type = type; }

    public static Setting bool(String name, boolean def) { Setting s = new Setting(name, Type.BOOL); s.on = def; s.defOn = def; return s; }
    public static Setting number(String name, double def, double min, double max) { return number(name, def, min, max, 0); }
    public static Setting number(String name, double def, double min, double max, double step) {
        Setting s = new Setting(name, Type.NUMBER); s.num = def; s.defNum = def; s.min = min; s.max = max; s.step = step; return s;
    }
    public static Setting color(String name, int argb) { Setting s = new Setting(name, Type.COLOR); s.color = argb; s.defColor = argb; return s; }
    public static Setting select(String name, int def, String... options) {
        Setting s = new Setting(name, Type.SELECT); s.options = options; s.idx = def; s.defIdx = def; return s;
    }

    public static Setting text(String name, String def) { Setting s = new Setting(name, Type.TEXT); s.text = def; s.defText = def; return s; }

    public void reset() { on = defOn; num = defNum; color = defColor; idx = defIdx; text = defText; }
    public float f() { return (float) num; }
    public int i() { return (int) Math.round(num); }
    public String sel() { return options.length == 0 ? "" : options[Math.max(0, Math.min(idx, options.length - 1))]; }
}
