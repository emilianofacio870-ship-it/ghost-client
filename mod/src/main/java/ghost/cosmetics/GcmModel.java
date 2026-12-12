package ghost.cosmetics;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** Modelo 3D de un cosmético (formato .gcm.json generado junto con los .bbmodel de Blockbench). Unidades: píxeles de Minecraft (16 = 1 bloque). */
public class GcmModel {
    /** Orden de caras: norte, sur, este, oeste, arriba, abajo. */
    public static final String[] FACES = {"north", "south", "east", "west", "up", "down"};

    public static class Cube { public double[] from, to, o, r; public final double[][] uv = new double[6][]; }
    public static class Group { public String name; public double[] pivot, rot; public final List<Cube> cubes = new ArrayList<>(); public final List<Group> kids = new ArrayList<>(); }
    public static class Anim { public String name, driver; public double len = 1; public boolean loop; public final Map<String, double[][]> rot = new HashMap<>(), pos = new HashMap<>(); }

    public String id, attach, textureFile;
    public int texW = 64, texH = 64, frames = 1;
    public double fps = 6;
    public final List<Group> groups = new ArrayList<>();
    public final List<Anim> anims = new ArrayList<>();

    private static final Map<String, GcmModel> CACHE = new HashMap<>();
    private static final Pattern SAFE = Pattern.compile("[A-Za-z0-9_-]{1,40}");

    /** Devuelve el modelo (o null si no existe o es inválido). Se carga una sola vez. */
    public static GcmModel get(String id) {
        if (id == null || !SAFE.matcher(id).matches()) return null;
        if (CACHE.containsKey(id)) return CACHE.get(id);
        GcmModel m = null;
        try (InputStream in = GcmModel.class.getResourceAsStream("/assets/ghostclient/models/" + id + ".gcm.json")) {
            if (in != null) m = parse(JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject());
        } catch (Exception e) { m = null; }
        CACHE.put(id, m);
        return m;
    }

    public static GcmModel parse(JsonObject o) {
        GcmModel m = new GcmModel();
        m.id = o.get("id").getAsString(); m.attach = o.get("attach").getAsString();
        JsonObject t = o.getAsJsonObject("texture");
        m.textureFile = t.get("file").getAsString();
        if (!SAFE.matcher(m.textureFile).matches()) throw new IllegalArgumentException("textura no válida");
        m.texW = t.get("w").getAsInt(); m.texH = t.get("h").getAsInt(); m.frames = Math.max(1, t.get("frames").getAsInt()); m.fps = t.get("fps").getAsDouble();
        for (JsonElement g : o.getAsJsonArray("groups")) m.groups.add(group(g.getAsJsonObject()));
        for (JsonElement ae : o.getAsJsonArray("animations")) {
            JsonObject a = ae.getAsJsonObject(); Anim an = new Anim();
            an.name = a.get("name").getAsString(); an.driver = a.get("driver").getAsString(); an.len = Math.max(0.01, a.get("len").getAsDouble()); an.loop = a.get("loop").getAsBoolean();
            for (Map.Entry<String, JsonElement> e : a.getAsJsonObject("tracks").entrySet()) {
                JsonObject tr = e.getValue().getAsJsonObject();
                if (tr.has("rot")) an.rot.put(e.getKey(), kf(tr.getAsJsonArray("rot")));
                if (tr.has("pos")) an.pos.put(e.getKey(), kf(tr.getAsJsonArray("pos")));
            }
            m.anims.add(an);
        }
        return m;
    }

    private static Group group(JsonObject o) {
        Group g = new Group(); g.name = o.get("name").getAsString(); g.pivot = d3(o.getAsJsonArray("pivot")); g.rot = d3(o.getAsJsonArray("rot"));
        for (JsonElement ce : o.getAsJsonArray("cubes")) {
            JsonObject c = ce.getAsJsonObject(); Cube cu = new Cube();
            cu.from = d3(c.getAsJsonArray("from")); cu.to = d3(c.getAsJsonArray("to")); cu.o = d3(c.getAsJsonArray("o")); cu.r = d3(c.getAsJsonArray("r"));
            JsonObject uv = c.getAsJsonObject("uv");
            for (int i = 0; i < 6; i++) { JsonArray u = uv.getAsJsonArray(FACES[i]); cu.uv[i] = new double[]{u.get(0).getAsDouble(), u.get(1).getAsDouble(), u.get(2).getAsDouble(), u.get(3).getAsDouble()}; }
            g.cubes.add(cu);
        }
        for (JsonElement k : o.getAsJsonArray("children")) g.kids.add(group(k.getAsJsonObject()));
        return g;
    }

    private static double[] d3(JsonArray a) { return new double[]{a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble()}; }
    private static double[][] kf(JsonArray a) {
        double[][] k = new double[a.size()][4];
        for (int i = 0; i < a.size(); i++) { JsonArray r = a.get(i).getAsJsonArray(); for (int j = 0; j < 4; j++) k[i][j] = r.get(j).getAsDouble(); }
        return k;
    }

    /** Interpola linealmente fotogramas [t, x, y, z] en el tiempo t y deja el resultado en out[0..2]. */
    public static void sample(double[][] k, double t, double[] out) {
        if (k.length == 0) { out[0] = out[1] = out[2] = 0; return; }
        if (t <= k[0][0]) { out[0] = k[0][1]; out[1] = k[0][2]; out[2] = k[0][3]; return; }
        for (int i = 0; i + 1 < k.length; i++) {
            if (t <= k[i + 1][0]) {
                double f = (t - k[i][0]) / Math.max(1e-9, k[i + 1][0] - k[i][0]);
                for (int j = 0; j < 3; j++) out[j] = k[i][j + 1] * (1 - f) + k[i + 1][j + 1] * f;
                return;
            }
        }
        double[] l = k[k.length - 1]; out[0] = l[1]; out[1] = l[2]; out[2] = l[3];
    }

    /** Rota el punto p alrededor de o (orden X, luego Y, luego Z, como en Blockbench). */
    public static void rotate(double[] p, double[] o, double[] r) {
        double ax = Math.toRadians(r[0]), ay = Math.toRadians(r[1]), az = Math.toRadians(r[2]);
        double x = p[0] - o[0], y = p[1] - o[1], z = p[2] - o[2], t;
        t = y * Math.cos(ax) - z * Math.sin(ax); z = y * Math.sin(ax) + z * Math.cos(ax); y = t;
        t = x * Math.cos(ay) + z * Math.sin(ay); z = -x * Math.sin(ay) + z * Math.cos(ay); x = t;
        t = x * Math.cos(az) - y * Math.sin(az); y = x * Math.sin(az) + y * Math.cos(az); x = t;
        p[0] = o[0] + x; p[1] = o[1] + y; p[2] = o[2] + z;
    }

    /** Esquinas de una cara vistas desde fuera: arriba-izq, arriba-der, abajo-der, abajo-izq. */
    public static double[][] corners(double[] f, double[] t, int face) {
        double x1 = f[0], y1 = f[1], z1 = f[2], x2 = t[0], y2 = t[1], z2 = t[2];
        return switch (face) {
            case 0 -> new double[][]{{x2, y2, z1}, {x1, y2, z1}, {x1, y1, z1}, {x2, y1, z1}};
            case 1 -> new double[][]{{x1, y2, z2}, {x2, y2, z2}, {x2, y1, z2}, {x1, y1, z2}};
            case 2 -> new double[][]{{x2, y2, z2}, {x2, y2, z1}, {x2, y1, z1}, {x2, y1, z2}};
            case 3 -> new double[][]{{x1, y2, z1}, {x1, y2, z2}, {x1, y1, z2}, {x1, y1, z1}};
            case 4 -> new double[][]{{x1, y2, z1}, {x2, y2, z1}, {x2, y2, z2}, {x1, y2, z2}};
            default -> new double[][]{{x1, y1, z2}, {x2, y1, z2}, {x2, y1, z1}, {x1, y1, z1}};
        };
    }
}
