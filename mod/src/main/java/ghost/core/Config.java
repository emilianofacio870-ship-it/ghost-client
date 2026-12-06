package ghost.core;

import com.google.gson.*;
import net.fabricmc.loader.api.FabricLoader;
import java.io.IOException;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;

public class Config {
    private static final Path DIR = FabricLoader.getInstance().getConfigDir().resolve("ghostclient");
    private static final Gson G = new GsonBuilder().setPrettyPrinting().create();
    public static String profile = "default";

    private static Path file(String p) { return DIR.resolve("profiles").resolve(p + ".json"); }

    public static void init() {
        try {
            Files.createDirectories(DIR.resolve("profiles"));
            Path a = DIR.resolve("active.txt");
            if (Files.exists(a)) profile = Files.readString(a).trim();
        } catch (IOException e) { e.printStackTrace(); }
        load();
    }

    private static int gi(JsonObject o, String k, int d) { return o.has(k) ? o.get(k).getAsInt() : d; }

    public static void load() {
        Path f = file(profile);
        if (!Files.exists(f)) return;
        try {
            JsonObject root = G.fromJson(Files.readString(f), JsonObject.class);
            Theme.index = Math.floorMod(gi(root, "theme", 0), Theme.NAMES.length);
            JsonObject mods = root.has("modules") ? root.getAsJsonObject("modules") : null;
            if (mods == null) return;
            for (Module m : ModuleManager.all) {
                if (!mods.has(m.name)) continue;
                JsonObject o = mods.getAsJsonObject(m.name);
                if (o.has("enabled")) m.setEnabled(o.get("enabled").getAsBoolean());
                m.key = gi(o, "key", m.key);
                if (o.has("fav")) m.favorite = o.get("fav").getAsBoolean();
                if (m instanceof HudModule h) { h.x = gi(o, "x", h.x); h.y = gi(o, "y", h.y); }
                if (!o.has("settings")) continue;
                JsonObject st = o.getAsJsonObject("settings");
                for (Setting s : m.settings) {
                    if (!st.has(s.name)) continue;
                    switch (s.type) {
                        case BOOL -> s.on = st.get(s.name).getAsBoolean();
                        case NUMBER -> s.num = st.get(s.name).getAsDouble();
                        case COLOR -> s.color = st.get(s.name).getAsInt();
                        case SELECT -> s.idx = Math.max(0, Math.min(Math.max(0, s.options.length - 1), st.get(s.name).getAsInt()));
                        case TEXT -> s.text = st.get(s.name).getAsString();
                    }
                }
            }
        } catch (Exception e) { e.printStackTrace(); }
    }

    public static void save() {
        try {
            JsonObject root = new JsonObject(), mods = new JsonObject();
            root.addProperty("theme", Theme.index);
            for (Module m : ModuleManager.all) {
                JsonObject o = new JsonObject(), st = new JsonObject();
                o.addProperty("enabled", m.enabled);
                o.addProperty("key", m.key);
                o.addProperty("fav", m.favorite);
                if (m instanceof HudModule h) { o.addProperty("x", h.x); o.addProperty("y", h.y); }
                for (Setting s : m.settings) {
                    switch (s.type) {
                        case BOOL -> st.addProperty(s.name, s.on);
                        case NUMBER -> st.addProperty(s.name, s.num);
                        case COLOR -> st.addProperty(s.name, s.color);
                        case SELECT -> st.addProperty(s.name, s.idx);
                        case TEXT -> st.addProperty(s.name, s.text);
                    }
                }
                o.add("settings", st);
                mods.add(m.name, o);
            }
            root.add("modules", mods);
            Files.createDirectories(DIR.resolve("profiles"));
            Files.writeString(file(profile), G.toJson(root));
            Files.writeString(DIR.resolve("active.txt"), profile);
        } catch (IOException e) { e.printStackTrace(); }
    }

    public static List<String> profiles() {
        List<String> out = new ArrayList<>();
        try (Stream<Path> s = Files.list(DIR.resolve("profiles"))) {
            s.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".json")).forEach(n -> out.add(n.substring(0, n.length() - 5)));
        } catch (IOException ignored) {}
        if (!out.contains(profile)) out.add(profile);
        Collections.sort(out);
        return out;
    }

    public static void switchTo(String p) { save(); profile = p; load(); save(); }
    public static void create(String p) { save(); profile = p; save(); }
}
