package ghost.cosmetics;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/** Catálogo de cosméticos: los incluidos en el mod + los que el usuario añade en config/ghostclient/cosmetics (sin recompilar). */
public class Catalog {
    public static class Item {
        public String id, name, cat, tex, rarity, desc, shape, fx, model;
        public int cols = 1, rows = 1;
        public double fps = 8;
        public boolean tint;
        public String c1 = "#FFFFFF", c2 = "#8B5CF6";
        public transient Identifier texture;
        public transient Path external;
    }

    private static final Map<String, Item> MAP = new HashMap<>();
    private static final Pattern SAFE = Pattern.compile("[A-Za-z0-9_-]{1,40}");
    private static final Gson G = new Gson();

    public static void load() {
        MAP.clear();
        try (InputStream in = Catalog.class.getResourceAsStream("/assets/ghostclient/catalog.json")) {
            if (in != null) add(JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)), null);
        } catch (Exception e) { e.printStackTrace(); }
        Path dir = FabricLoader.getInstance().getConfigDir().resolve("ghostclient").resolve("cosmetics");
        if (!Files.isDirectory(dir)) return;
        try (Stream<Path> s = Files.list(dir)) {
            s.filter(p -> p.getFileName().toString().endsWith(".json")).forEach(p -> {
                try { add(JsonParser.parseString(Files.readString(p)), dir); } catch (Exception ignored) {}
            });
        } catch (Exception ignored) {}
    }

    private static void add(JsonElement root, Path externalDir) {
        JsonArray arr = root.isJsonArray() ? root.getAsJsonArray() : new JsonArray();
        if (root.isJsonObject()) arr.add(root);
        for (JsonElement e : arr) {
            try {
                Item it = G.fromJson(e, Item.class);
                if (it == null || it.id == null || it.cat == null || it.tex == null) continue;
                if (!SAFE.matcher(it.id).matches() || !SAFE.matcher(it.tex).matches() || !Arrays.asList(Equipment.CATS).contains(it.cat)) continue;
                it.cols = Math.max(1, Math.min(8, it.cols)); it.rows = Math.max(1, Math.min(8, it.rows)); it.fps = Math.max(1, Math.min(30, it.fps));
                if (externalDir == null) it.texture = Identifier.of("ghostclient", "textures/cosmetics/" + it.tex + ".png");
                else it.external = externalDir.resolve(it.tex + ".png");
                MAP.put(it.cat + ":" + it.id, it);
            } catch (Exception ignored) {}
        }
    }

    public static Item get(String cat, String id) { return MAP.get(cat + ":" + id); }

    /** Textura del cosmético; las externas se cargan la primera vez que se necesitan. */
    public static Identifier texture(Item it) {
        if (it.texture != null) return it.texture;
        if (it.external == null || !Files.exists(it.external)) return null;
        try (InputStream in = Files.newInputStream(it.external)) {
            NativeImage img = NativeImage.read(in);
            Identifier id = Identifier.of("ghostclient", "dyn/" + it.cat + "_" + it.id.toLowerCase());
            MinecraftClient.getInstance().getTextureManager().registerTexture(id, new NativeImageBackedTexture(img));
            it.texture = id;
        } catch (Exception e) { it.external = null; }
        return it.texture;
    }
}
