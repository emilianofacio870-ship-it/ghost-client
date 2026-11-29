package ghost.core;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ServerInfo;
import java.io.IOException;
import java.nio.file.*;
import java.util.HashSet;
import java.util.Set;

/** Lista de servidores donde el usuario autoriza los módulos de combate (propios o con permiso). */
public class Authorized {
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("ghostclient").resolve("authorized_servers.txt");
    private static final Set<String> HOSTS = new HashSet<>(Set.of("localhost", "127.0.0.1"));

    public static void load() {
        try {
            if (Files.exists(FILE)) for (String l : Files.readAllLines(FILE)) if (!l.isBlank()) HOSTS.add(l.trim().toLowerCase());
        } catch (IOException ignored) {}
    }

    public static String current(MinecraftClient mc) {
        ServerInfo s = mc.getCurrentServerEntry();
        if (s == null) return null;
        String a = s.address.toLowerCase();
        int i = a.indexOf(':');
        return i > 0 ? a.substring(0, i) : a;
    }

    public static boolean ok(MinecraftClient mc) {
        if (mc.isInSingleplayer()) return true;
        String c = current(mc);
        return c != null && HOSTS.contains(c);
    }

    public static boolean addCurrent(MinecraftClient mc) {
        String c = current(mc);
        if (c == null) return false;
        HOSTS.add(c);
        try {
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, String.join("\n", HOSTS));
        } catch (IOException ignored) {}
        return true;
    }
}
