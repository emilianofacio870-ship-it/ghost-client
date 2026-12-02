package ghost.cosmetics;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import ghost.modules.Cosmetics;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import java.io.IOException;
import java.lang.reflect.Method;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Sincronización de cosméticos entre usuarios de Ghost Client.
 * La identidad se prueba con el servidor de sesión de Mojang (joinServer / hasJoined): nadie puede hacerse pasar por otro jugador.
 * Si la URL del servidor está vacía (config/ghostclient/server.txt), no se envía ni se recibe nada.
 */
public class CosmeticsSync {
    public static final Map<UUID, Equipment> others = new ConcurrentHashMap<>();
    private static final Set<UUID> ghost = ConcurrentHashMap.newKeySet();
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private static volatile List<String> nearby = List.of();
    private static volatile String myJson = "{}";
    private static volatile String token;
    private static String base = "", published = "";
    private static long lastNearby, lastBeat;

    public static boolean isGhostUser(UUID id) {
        MinecraftClient mc = MinecraftClient.getInstance();
        return (mc.player != null && mc.player.getUuid().equals(id)) || ghost.contains(id);
    }

    public static void start() {
        try {
            Path f = FabricLoader.getInstance().getConfigDir().resolve("ghostclient").resolve("server.txt");
            if (Files.exists(f)) base = Files.readString(f).trim().replaceAll("/+$", "");
        } catch (Exception ignored) {}
        if (base.isEmpty() || !base.startsWith("http")) return;
        Thread t = new Thread(CosmeticsSync::loop, "ghost-sync");
        t.setDaemon(true);
        t.start();
    }

    /** Se llama desde el hilo principal: recoge los jugadores cercanos y el equipamiento propio. */
    public static void tick(MinecraftClient mc) {
        long now = System.currentTimeMillis();
        if (now - lastNearby < 1500 || mc.world == null || mc.player == null) return;
        lastNearby = now;
        List<String> ids = new ArrayList<>();
        for (PlayerEntity p : mc.world.getPlayers()) if (p != mc.player && ids.size() < 80) ids.add(p.getUuid().toString());
        nearby = ids;
        myJson = LocalCosmetics.mine.toJson().toString();
    }

    private static void loop() {
        while (true) {
            try {
                Cosmetics m = Cosmetics.INSTANCE;
                if (m == null || !m.enabled || !m.sync.on || MinecraftClient.getInstance().world == null) { Thread.sleep(3000); continue; }
                if (token == null) auth();
                long now = System.currentTimeMillis();
                if (!myJson.equals(published) || now - lastBeat > 60000) { call("PUT", "/me", myJson); published = myJson; lastBeat = now; }   // también sirve de "sigo conectado"
                List<String> n = nearby;
                if (!n.isEmpty()) poll(n);
                Thread.sleep(6000);
            } catch (InterruptedException e) { return; }
            catch (Exception e) {
                token = null; published = "";
                try { Thread.sleep(15000); } catch (InterruptedException ie) { return; }
            }
        }
    }

    private static void auth() throws Exception {
        String serverId = JsonParser.parseString(call("GET", "/auth/challenge", null)).getAsJsonObject().get("serverId").getAsString();
        MinecraftClient mc = MinecraftClient.getInstance();
        var session = mc.getSession();
        Object svc = mc.getSessionService();
        boolean ok = false;
        for (Method m : svc.getClass().getMethods()) {
            if (m.getName().equals("joinServer") && m.getParameterCount() == 3 && m.getParameterTypes()[0] == UUID.class) {
                m.invoke(svc, session.getUuidOrNull(), session.getAccessToken(), serverId);
                ok = true;
                break;
            }
        }
        if (!ok) throw new IllegalStateException("joinServer no disponible");
        JsonObject body = new JsonObject();
        body.addProperty("name", session.getUsername());
        body.addProperty("serverId", serverId);
        token = JsonParser.parseString(call("POST", "/auth/verify", body.toString())).getAsJsonObject().get("token").getAsString();
    }

    private static void poll(List<String> ids) throws Exception {
        JsonObject body = new JsonObject();
        JsonArray arr = new JsonArray();
        ids.forEach(arr::add);
        body.add("uuids", arr);
        JsonObject players = JsonParser.parseString(call("POST", "/players", body.toString())).getAsJsonObject().getAsJsonObject("players");
        Set<UUID> seen = ConcurrentHashMap.newKeySet();
        for (String k : players.keySet()) {
            try {
                UUID id = UUID.fromString(k);
                seen.add(id); ghost.add(id);
                others.put(id, Equipment.parse(players.getAsJsonObject(k)));
            } catch (Exception ignored) {}
        }
        for (String s : ids) { try { UUID id = UUID.fromString(s); if (!seen.contains(id)) { others.remove(id); ghost.remove(id); } } catch (Exception ignored) {} }
    }

    private static String call(String method, String path, String body) throws Exception {
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(base + path)).timeout(Duration.ofSeconds(8)).header("Content-Type", "application/json");
        if (token != null && !path.startsWith("/auth")) b.header("Authorization", "Bearer " + token);
        b.method(method, body == null ? BodyPublishers.noBody() : BodyPublishers.ofString(body));
        HttpResponse<String> r = HTTP.send(b.build(), BodyHandlers.ofString());
        if (r.statusCode() == 401) { token = null; throw new IOException("401"); }
        if (r.statusCode() >= 300) throw new IOException("HTTP " + r.statusCode());
        return r.body();
    }
}
