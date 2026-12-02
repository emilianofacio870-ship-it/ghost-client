package ghost.cosmetics;

import com.google.gson.JsonObject;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

/** Cosméticos equipados (uno por categoría) con sus ajustes. Se valida todo lo que viene de fuera (launcher/servidor). */
public class Equipment {
    public static final String[] CATS = {"cape", "mask", "head", "wings", "back", "aura", "particles", "pet"};
    private static final Pattern ID = Pattern.compile("[a-z0-9_-]{1,40}");

    public static class Slot {
        public String id = "";
        public int c1 = 0xFFFFFF, c2 = 0x8B5CF6;
        public float speed = 1, size = 1, opacity = 1, glow = 1;
        public boolean anim = true;
    }

    public final Map<String, Slot> slots = new LinkedHashMap<>();

    public boolean isEmpty() { return slots.isEmpty(); }

    public void set(String cat, String id) { Slot s = new Slot(); s.id = id; slots.put(cat, s); }

    private static int color(JsonObject o, String k, int def) {
        try {
            if (!o.has(k)) return def;
            var e = o.get(k);
            String s = e.getAsString();
            if (s.startsWith("#")) return Integer.parseInt(s.substring(1), 16) & 0xFFFFFF;
            return e.getAsInt() & 0xFFFFFF;
        } catch (Exception ex) { return def; }
    }
    private static float num(JsonObject o, String k, float def, float lo, float hi) {
        try { return o.has(k) ? Math.max(lo, Math.min(hi, o.get(k).getAsFloat())) : def; } catch (Exception ex) { return def; }
    }

    public static Equipment parse(JsonObject o) {
        Equipment eq = new Equipment();
        if (o == null) return eq;
        for (String cat : CATS) {
            try {
                if (!o.has(cat) || !o.get(cat).isJsonObject()) continue;
                JsonObject so = o.getAsJsonObject(cat);
                String id = so.has("id") ? so.get("id").getAsString() : "";
                if (!ID.matcher(id).matches()) continue;
                Slot s = new Slot();
                s.id = id;
                s.c1 = color(so, "c1", 0xFFFFFF); s.c2 = color(so, "c2", 0x8B5CF6);
                s.speed = num(so, "speed", 1, 0.2f, 3f); s.size = num(so, "size", 1, 0.5f, 1.7f);
                s.opacity = num(so, "opacity", 1, 0.1f, 1f); s.glow = num(so, "glow", 1, 0.3f, 1.6f);
                s.anim = !so.has("anim") || so.get("anim").getAsBoolean();
                eq.slots.put(cat, s);
            } catch (Exception ignored) {}
        }
        return eq;
    }

    public JsonObject toJson() {
        JsonObject o = new JsonObject();
        for (var e : slots.entrySet()) {
            Slot s = e.getValue();
            JsonObject so = new JsonObject();
            so.addProperty("id", s.id);
            so.addProperty("c1", String.format("#%06X", s.c1)); so.addProperty("c2", String.format("#%06X", s.c2));
            so.addProperty("speed", s.speed); so.addProperty("size", s.size); so.addProperty("opacity", s.opacity); so.addProperty("glow", s.glow);
            so.addProperty("anim", s.anim);
            o.add(e.getKey(), so);
        }
        return o;
    }
}
