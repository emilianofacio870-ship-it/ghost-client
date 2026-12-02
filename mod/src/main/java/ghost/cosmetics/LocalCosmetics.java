package ghost.cosmetics;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import ghost.core.Setting;
import ghost.modules.Cosmetics;
import net.fabricmc.loader.api.FabricLoader;
import java.nio.file.Files;
import java.nio.file.Path;

/** Lee config/ghostclient/cosmetics.json (lo escribe el launcher) y recarga si cambia mientras juegas. */
public class LocalCosmetics {
    public static volatile Equipment mine = defaults();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("ghostclient").resolve("cosmetics.json");
    private static long mtime = -1, lastCheck;

    private static Equipment defaults() { Equipment e = new Equipment(); e.set("cape", "ghost"); return e; }

    public static void tick() {
        long now = System.currentTimeMillis();
        if (now - lastCheck < 2000) return;
        lastCheck = now;
        try {
            if (!Files.exists(FILE)) return;
            long mt = Files.getLastModifiedTime(FILE).toMillis();
            if (mt == mtime) return;
            mtime = mt;
            load();
        } catch (Exception ignored) {}
    }

    private static void load() throws Exception {
        JsonObject o = JsonParser.parseString(Files.readString(FILE)).getAsJsonObject();
        Equipment e;
        if (o.has("equipment") && o.get("equipment").isJsonObject()) e = Equipment.parse(o.getAsJsonObject("equipment"));
        else { e = new Equipment(); if (o.has("cape") && o.get("cape").isJsonPrimitive() && "ghost".equals(o.get("cape").getAsString())) e.set("cape", "ghost"); }
        mine = e;
        Cosmetics m = Cosmetics.INSTANCE;
        if (m != null && o.has("options") && o.get("options").isJsonObject()) {
            JsonObject op = o.getAsJsonObject("options");
            apply(op, "showMine", m.showMine); apply(op, "showOthers", m.showOthers); apply(op, "sync", m.sync);
        }
    }

    private static void apply(JsonObject op, String key, Setting s) {
        try { if (op.has(key)) s.on = op.get(key).getAsBoolean(); } catch (Exception ignored) {}
    }
}
