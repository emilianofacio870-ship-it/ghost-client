package ghost.core;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Mide FPS reales y los guarda en config/ghostclient/perf.json para que el launcher los muestre (Ghost Boost). */
public class PerfStats {
    private static final Path DIR = FabricLoader.getInstance().getConfigDir().resolve("ghostclient");
    private static final Gson G = new Gson();
    private static final ArrayList<Integer> samples = new ArrayList<>();
    private static long n, lastSample, lastWrite, loadMs = -1;
    private static double sum, sumSq;
    private static int min = Integer.MAX_VALUE, max = 0, last = 0;

    public static void tick(MinecraftClient mc) {
        long now = System.currentTimeMillis();
        if (loadMs < 0) loadMs = now - ManagementFactory.getRuntimeMXBean().getStartTime();
        if (mc.world == null || mc.player == null) return;
        if (now - lastSample >= 1000) {
            lastSample = now;
            int fps = mc.getCurrentFps();
            if (fps > 0) {
                last = fps; n++; sum += fps; sumSq += (double) fps * fps;
                min = Math.min(min, fps); max = Math.max(max, fps);
                samples.add(fps);
                if (samples.size() > 900) samples.remove(0);
            }
        }
        if (now - lastWrite >= 2000) { lastWrite = now; write(mc, now); }
    }

    public static double avg() { return n == 0 ? 0 : sum / n; }
    public static int min() { return n == 0 ? 0 : min; }
    public static int max() { return max; }
    public static int low1() {
        if (samples.isEmpty()) return 0;
        List<Integer> s = new ArrayList<>(samples);
        Collections.sort(s);
        int k = Math.max(1, s.size() / 100);
        double t = 0;
        for (int i = 0; i < k; i++) t += s.get(i);
        return (int) Math.round(t / k);
    }
    public static int stability() {
        if (n < 2) return 100;
        double a = avg(), sd = Math.sqrt(Math.max(0, sumSq / n - a * a));
        return (int) Math.round(100 * Math.max(0, 1 - sd / Math.max(a, 1)));
    }
    private static void reset() { n = 0; sum = 0; sumSq = 0; min = Integer.MAX_VALUE; max = 0; samples.clear(); }

    private static void write(MinecraftClient mc, long now) {
        try {
            Files.createDirectories(DIR);
            Path rf = DIR.resolve("perf.reset");
            if (Files.exists(rf)) { Files.delete(rf); reset(); }
            Runtime r = Runtime.getRuntime();
            JsonObject o = new JsonObject();
            o.addProperty("ts", now);
            o.addProperty("fps", last);
            o.addProperty("avg", Math.round(avg()));
            o.addProperty("min", min());
            o.addProperty("max", max());
            o.addProperty("low1", low1());
            o.addProperty("stability", stability());
            o.addProperty("samples", n);
            o.addProperty("frameMs", last > 0 ? Math.round(10000.0 / last) / 10.0 : 0);
            o.addProperty("ramUsedMB", (r.totalMemory() - r.freeMemory()) / 1048576);
            o.addProperty("ramMaxMB", r.maxMemory() / 1048576);
            o.addProperty("loadSec", Math.round(loadMs / 100.0) / 10.0);
            var h = mc.getNetworkHandler();
            var e = h == null ? null : h.getPlayerListEntry(mc.player.getUuid());
            o.addProperty("ping", e == null ? -1 : e.getLatency());
            Files.writeString(DIR.resolve("perf.json"), G.toJson(o));
        } catch (Exception ignored) {}
    }
}
