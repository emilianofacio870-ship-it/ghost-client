package ghost.hud;

import ghost.core.TextHud;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.TntEntity;
import net.minecraft.text.Text;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** HUDs adicionales: TPS, TNT Timer, Team Tracker y Waypoints. */
public class MoreHuds {
    private static String f(double v, int d) { return String.format(Locale.ROOT, "%." + d + "f", v); }

    /** TPS estimado midiendo cuánto avanza el reloj del mundo por segundo real (en un solo jugador pausado marca 0). */
    public static TextHud tps() {
        final long[] st = {0, 0}; final double[] val = {20};
        TextHud t = new TextHud("TPS", "Ticks por segundo estimados del servidor", (mc, s) -> {
            long now = System.nanoTime(), wt = mc.world.getTime();
            if (st[1] == 0 || now - st[1] > 1_000_000_000L) {
                if (st[1] != 0 && wt >= st[0]) val[0] = Math.min(20, (wt - st[0]) * 1e9 / (now - st[1]));
                st[0] = wt; st[1] = now;
            }
            return List.of("TPS: " + f(val[0], 1));
        });
        t.colorFn = self -> val[0] >= 19 ? 0xFF55FF55 : val[0] >= 15 ? 0xFFFFFF55 : 0xFFFF5555;
        return t;
    }

    public static TextHud tntTimer() {
        return new TextHud("TNT Timer", "Cuenta atrás del TNT encendido más cercano", (mc, s) -> {
            TntEntity best = null; double bd = Double.MAX_VALUE;
            for (Entity e : mc.world.getEntities()) {
                if (e instanceof TntEntity t) { double d = t.squaredDistanceTo(mc.player); if (d < bd) { bd = d; best = t; } }
            }
            if (best == null) return List.of();
            return List.of("TNT: " + f(best.getFuse() / 20.0, 1) + "s  (" + (int) Math.sqrt(bd) + "m)");
        });
    }

    public static TextHud teamTracker() {
        TextHud t = new TextHud("Team Tracker", "Compañeros de tu equipo: distancia y vida", (mc, s) -> {
            List<String> out = new ArrayList<>();
            int max = s.get("Max players").i();
            for (var p : mc.world.getPlayers()) {
                if (p == mc.player || !mc.player.isTeammate(p)) continue;
                out.add(p.getName().getString() + "  " + (int) p.distanceTo(mc.player) + "m  " + (int) p.getHealth() + "\u2665");
                if (out.size() >= max) break;
            }
            if (out.isEmpty()) out.add("Sin compañeros de equipo");
            return out;
        });
        t.num("Max players", 5, 1, 10, 1);
        return t;
    }

    /** Marca tu posición con una tecla (asígnala en el engranaje) y muestra los más cercanos con distancia y dirección. */
    public static class Waypoints extends TextHud {
        private static final List<String[]> WP = new ArrayList<>();   // {dimensión, nombre, x, y, z}
        private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("ghostclient").resolve("waypoints.txt");
        static {
            try { if (Files.exists(FILE)) for (String l : Files.readAllLines(FILE)) { String[] p = l.split("\\|"); if (p.length == 5) WP.add(p); } } catch (Exception ignored) {}
        }

        public Waypoints() {
            super("Waypoints", "Marca tu posición con una tecla y muestra distancia y dirección", Waypoints::lines);
            num("Max shown", 3, 1, 8, 1);
            bool("Delete all waypoints", false);
        }

        private static void save() {
            try { Files.createDirectories(FILE.getParent()); List<String> out = new ArrayList<>(); for (String[] p : WP) out.add(String.join("|", p)); Files.write(FILE, out); } catch (Exception ignored) {}
        }

        private static List<String> lines(MinecraftClient mc, TextHud self) {
            String dim = mc.world.getRegistryKey().getValue().toString();
            List<Object[]> near = new ArrayList<>();
            for (String[] p : WP) {
                if (!p[0].equals(dim)) continue;
                double dx = Double.parseDouble(p[2]) - mc.player.getX(), dz = Double.parseDouble(p[4]) - mc.player.getZ();
                near.add(new Object[]{p[1], Math.hypot(dx, dz), dx, dz});
            }
            near.sort(Comparator.comparingDouble(o -> (double) o[1]));
            List<String> out = new ArrayList<>();
            for (Object[] o : near) {
                if (out.size() >= self.get("Max shown").i()) break;
                double rel = Math.toDegrees(Math.atan2(-(double) o[2], (double) o[3])) - mc.player.getYaw();
                rel = ((rel + 180) % 360 + 360) % 360 - 180;
                String dir = Math.abs(rel) < 45 ? "adelante" : Math.abs(rel) > 135 ? "atrás" : rel > 0 ? "derecha" : "izquierda";
                out.add(o[0] + "  " + (int) (double) o[1] + "m  " + dir);
            }
            if (out.isEmpty()) out.add("Sin waypoints (usa tu tecla)");
            return out;
        }

        @Override public boolean isAction() { return true; }

        @Override public void onKeyPress(MinecraftClient mc) {
            if (!enabled || mc.player == null || mc.world == null) return;
            if (WP.size() >= 20) WP.remove(0);
            String name = "WP" + (WP.size() + 1);
            WP.add(new String[]{mc.world.getRegistryKey().getValue().toString(), name, String.valueOf((int) mc.player.getX()), String.valueOf((int) mc.player.getY()), String.valueOf((int) mc.player.getZ())});
            save();
            mc.player.sendMessage(Text.literal("[Ghost Client] Waypoint " + name + " guardado"), false);
        }

        @Override public void onTick(MinecraftClient mc) {
            if (get("Delete all waypoints").on) { WP.clear(); save(); get("Delete all waypoints").on = false; }
        }
    }
}
