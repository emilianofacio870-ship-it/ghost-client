package ghost.core;

import ghost.hud.*;
import ghost.modules.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.MathHelper;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class ModuleManager {
    public static final List<Module> all = new ArrayList<>();
    private static final Map<Module, Boolean> keyState = new HashMap<>();

    public static void init() {
        // Combat (solo singleplayer / servidores autorizados)
        all.add(new AimAssist());
        all.add(new TriggerBot());
        all.add(new AutoTotem());
        // Visuals
        all.add(new Fullbright());
        all.add(new Zoom());
        all.add(new Hitboxes());
        all.add(new PlayerEsp());
        all.add(new ItemEsp());
        // HUD
        all.add(new TextHud("FPS", "Fotogramas por segundo", mc -> List.of("FPS: " + mc.getCurrentFps())));
        all.add(new TextHud("CPS", "Clics por segundo", mc -> List.of("CPS: " + Clicks.left() + " | " + Clicks.right())));
        all.add(new TextHud("Ping", "Latencia al servidor", mc -> {
            var h = mc.getNetworkHandler();
            var e = h == null ? null : h.getPlayerListEntry(mc.player.getUuid());
            return List.of("Ping: " + (e == null ? "-" : e.getLatency() + " ms"));
        }));
        all.add(new TextHud("Coordinates", "Coordenadas XYZ", mc -> List.of(String.format("XYZ: %.1f %.1f %.1f", mc.player.getX(), mc.player.getY(), mc.player.getZ()))));
        all.add(new TextHud("Direction", "Dirección", mc -> List.of(mc.player.getHorizontalFacing().asString().toUpperCase() + " (" + Math.round(MathHelper.wrapDegrees(mc.player.getYaw())) + ")")));
        all.add(new TextHud("Biome", "Bioma actual", mc -> List.of("Biome: " + mc.world.getBiome(mc.player.getBlockPos()).getKey().map(k -> k.getValue().getPath()).orElse("?"))));
        all.add(new TextHud("Clock", "Hora del sistema", mc -> List.of(LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss")))));
        all.add(new TextHud("Memory", "Uso de RAM", mc -> {
            Runtime r = Runtime.getRuntime();
            return List.of("RAM: " + (r.totalMemory() - r.freeMemory()) / 1048576 + "/" + r.maxMemory() / 1048576 + " MB");
        }));
        all.add(new TextHud("Durability", "Durabilidad del item en mano", mc -> {
            ItemStack s = mc.player.getMainHandStack();
            if (!s.isDamageable()) return List.<String>of();
            return List.of("Dur: " + (s.getMaxDamage() - s.getDamage()) + "/" + s.getMaxDamage());
        }));
        all.add(new TextHud("Entity Counter", "Entidades cargadas", mc -> {
            int n = 0;
            for (Entity e : mc.world.getEntities()) n++;
            return List.of("Entities: " + n);
        }));
        all.add(new TextHud("Server Info", "Servidor actual", mc -> {
            ServerInfo s = mc.getCurrentServerEntry();
            return List.of(s == null ? "Singleplayer" : s.address);
        }));
        all.add(new TextHud("Potion Effects", "Efectos activos", mc -> mc.player.getStatusEffects().stream()
            .map(e -> e.getEffectType().value().getName().getString() + " " + (e.getAmplifier() + 1) + " " + (e.getDuration() / 20) + "s").toList()));
        all.add(new TextHud("Performance", "FPS promedio, mínimo, máximo y estabilidad", mc -> List.of(
            "FPS prom " + Math.round(PerfStats.avg()) + " · mín " + PerfStats.min() + " · máx " + PerfStats.max(),
            "1% low " + PerfStats.low1() + " · estab " + PerfStats.stability() + "%")));
        all.add(new Keystrokes());
        all.add(new ArmorHud());
        // Extras
        all.add(new AutoSprint());
        all.add(new AutoFirework());

        // Posiciones iniciales escalonadas (se mueven con el editor de HUD)
        int idx = 0;
        for (Module m : all) {
            if (m instanceof HudModule h) { h.x = 6 + (idx / 12) * 130; h.y = 6 + (idx % 12) * 15; idx++; }
        }
        for (Module m : all) if (m.name.equals("FPS") || m.name.equals("CPS") || m.name.equals("Coordinates")) m.enabled = true;
    }

    public static List<Module> by(Module.Category c) {
        List<Module> out = new ArrayList<>();
        for (Module m : all) if (m.category == c) out.add(m);
        return out;
    }

    public static void tick(MinecraftClient mc) {
        if (mc.player == null || mc.world == null) return;
        long h = mc.getWindow().getHandle();
        for (Module m : all) {
            if (m.key >= 0 && mc.currentScreen == null) {
                boolean d = InputUtil.isKeyPressed(h, m.key);
                boolean was = keyState.getOrDefault(m, false);
                if (m.holdMode) m.setEnabled(d); else if (d && !was) m.toggle();
                keyState.put(m, d);
            }
            if (m.enabled && !m.locked()) m.onTick(mc);
        }
    }
}
