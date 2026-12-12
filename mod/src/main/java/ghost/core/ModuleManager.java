package ghost.core;

import ghost.hud.*;
import ghost.modules.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.math.MathHelper;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

public class ModuleManager {
    public static final List<Module> all = new ArrayList<>();
    private static final Map<Module, Boolean> keyState = new HashMap<>();

    private static <T extends Module> T reg(T m, Item icon, boolean isNew, boolean pvp) {
        m.icon = icon; m.isNew = isNew; m.pvp = pvp; all.add(m); return m;
    }
    public static Module find(String name) {
        for (Module m : all) if (m.name.equals(name)) return m;
        return null;
    }
    private static int latency(MinecraftClient mc) {
        var h = mc.getNetworkHandler();
        var e = h == null || mc.player == null ? null : h.getPlayerListEntry(mc.player.getUuid());
        return e == null ? -1 : e.getLatency();
    }
    private static String f(double v, int dec) { return String.format(Locale.ROOT, "%." + dec + "f", v); }

    public static void init() {
        // ---- PvP / combate (solo singleplayer o servidores autorizados) ----
        reg(new AimAssist(), Items.BOW, false, true).hidden = true;
        reg(new TriggerBot(), Items.CROSSBOW, false, true).hidden = true;
        reg(new AutoTotem(), Items.TOTEM_OF_UNDYING, false, true).hidden = true;

        // ---- Visuals ----
        reg(new Cosmetics(), Items.PHANTOM_MEMBRANE, true, false);
        reg(new Fullbright(), Items.TORCH, false, false);
        reg(new Zoom(), Items.SPYGLASS, true, true);
        reg(new Hitboxes(), Items.SHIELD, false, true);
        reg(new BlockOverlay(), Items.GLASS, true, false);
        reg(new PlayerEsp(), Items.PLAYER_HEAD, false, false).hidden = true;
        reg(new ItemEsp(), Items.GLOW_ITEM_FRAME, false, false).hidden = true;

        // ---- HUD ----
        TextHud fps = new TextHud("FPS", "Fotogramas por segundo", (mc, s) -> {
            int v = mc.getCurrentFps();
            return List.of(switch (s.get("Format").idx) { case 1 -> v + " FPS"; case 2 -> String.valueOf(v); default -> "FPS: " + v; });
        });
        fps.sel("Format", 0, "FPS: 144", "144 FPS", "144"); fps.bool("Color by performance", false);
        fps.colorFn = t -> {
            if (!t.get("Color by performance").on) return null;
            int v = MinecraftClient.getInstance().getCurrentFps();
            return v >= 100 ? 0xFF4ADE80 : v >= 45 ? 0xFFFACC15 : 0xFFF87171;
        };
        reg(fps, Items.REPEATER, false, false);

        reg(new CpsHud(), Items.IRON_SWORD, false, true);

        TextHud ping = new TextHud("Ping", "Latencia al servidor", (mc, s) -> {
            int p = latency(mc); String v = p < 0 ? "-" : String.valueOf(p);
            return List.of(switch (s.get("Format").idx) { case 1 -> v + "ms"; case 2 -> v; default -> "Ping: " + v + " ms"; });
        });
        ping.sel("Format", 0, "Ping: 42 ms", "42ms", "42"); ping.bool("Color by latency", true);
        ping.colorFn = t -> {
            if (!t.get("Color by latency").on) return null;
            int p = latency(MinecraftClient.getInstance());
            return p < 0 ? null : p <= 60 ? 0xFF4ADE80 : p <= 150 ? 0xFFFACC15 : 0xFFF87171;
        };
        reg(ping, Items.ENDER_PEARL, false, false);

        TextHud coords = new TextHud("Coordinates", "Coordenadas XYZ", (mc, s) -> {
            int d = s.get("Decimals").i();
            String a = f(mc.player.getX(), d), b = f(mc.player.getY(), d), c = f(mc.player.getZ(), d);
            List<String> out = new ArrayList<>();
            switch (s.get("Format").idx) {
                case 1 -> out.add(a + ", " + b + ", " + c);
                case 2 -> { out.add("X: " + a); out.add("Y: " + b); out.add("Z: " + c); }
                default -> out.add("XYZ: " + a + " " + b + " " + c);
            }
            if (s.get("Show direction").on) out.add(mc.player.getHorizontalFacing().asString().toUpperCase());
            return out;
        });
        coords.num("Decimals", 1, 0, 3, 1); coords.sel("Format", 0, "XYZ: x y z", "x, y, z", "Three lines"); coords.bool("Show direction", false);
        reg(coords, Items.FILLED_MAP, false, false);

        TextHud dir = new TextHud("Direction", "Dirección hacia la que miras", (mc, s) -> {
            String t = mc.player.getHorizontalFacing().asString().toUpperCase();
            if (s.get("Show degrees").on) t += " (" + Math.round(MathHelper.wrapDegrees(mc.player.getYaw())) + "°)";
            return List.of(t);
        });
        dir.bool("Show degrees", true);
        reg(dir, Items.COMPASS, false, false);

        TextHud biome = new TextHud("Biome", "Bioma actual", (mc, s) -> {
            String b = mc.world.getBiome(mc.player.getBlockPos()).getKey().map(k -> k.getValue().getPath()).orElse("?");
            if (s.get("Pretty name").on) b = b.replace('_', ' ');
            return List.of((s.get("Show label").on ? "Biome: " : "") + b);
        });
        biome.bool("Show label", true); biome.bool("Pretty name", true);
        reg(biome, Items.GRASS_BLOCK, false, false);

        TextHud clock = new TextHud("Clock", "Hora del sistema", (mc, s) -> {
            boolean h24 = s.get("24-hour").on;
            String pat = (h24 ? "HH" : "hh") + ":mm" + (s.get("Show seconds").on ? ":ss" : "") + (h24 ? "" : " a");
            return List.of(LocalTime.now().format(DateTimeFormatter.ofPattern(pat, Locale.ENGLISH)));
        });
        clock.bool("24-hour", true); clock.bool("Show seconds", true);
        reg(clock, Items.CLOCK, false, false);

        TextHud mem = new TextHud("Memory", "Uso de RAM del juego", (mc, s) -> {
            Runtime r = Runtime.getRuntime();
            long used = (r.totalMemory() - r.freeMemory()) / 1048576, max = r.maxMemory() / 1048576;
            return List.of(s.get("Format").idx == 1 ? "RAM: " + (used * 100 / Math.max(1, max)) + "%" : "RAM: " + used + "/" + max + " MB");
        });
        mem.sel("Format", 0, "Used/Max MB", "Percent");
        reg(mem, Items.COMPARATOR, false, false);

        TextHud dur = new TextHud("Durability", "Durabilidad del objeto en mano", (mc, s) -> {
            ItemStack st = mc.player.getMainHandStack();
            if (!st.isDamageable()) return List.<String>of();
            int left = st.getMaxDamage() - st.getDamage(), pct = Math.round(100f * left / st.getMaxDamage());
            return List.of(switch (s.get("Format").idx) { case 1 -> "Dur: " + pct + "%"; case 2 -> "Dur: " + left + "/" + st.getMaxDamage() + " (" + pct + "%)"; default -> "Dur: " + left + "/" + st.getMaxDamage(); });
        });
        dur.sel("Format", 0, "Number", "Percent", "Both");
        reg(dur, Items.ANVIL, false, true);

        TextHud ents = new TextHud("Entity Counter", "Entidades cargadas", (mc, s) -> {
            int n = 0; boolean only = s.get("Only players").on;
            for (Entity e : mc.world.getEntities()) if (!only || e instanceof PlayerEntity) n++;
            return List.of((only ? "Players: " : "Entities: ") + n);
        });
        ents.bool("Only players", false);
        reg(ents, Items.EGG, false, false);

        TextHud srv = new TextHud("Server Info", "Servidor actual", (mc, s) -> {
            ServerInfo si = mc.getCurrentServerEntry();
            List<String> out = new ArrayList<>();
            out.add(si == null ? "Singleplayer" : si.address);
            if (si != null && s.get("Show ping").on) out.add("Ping: " + latency(mc) + " ms");
            return out;
        });
        srv.bool("Show ping", true);
        reg(srv, Items.BEACON, false, false);

        TextHud pot = new TextHud("Potion Effects", "Efectos activos", (mc, s) -> {
            boolean dur2 = s.get("Show duration").on, lvl = s.get("Show level").on;
            return mc.player.getStatusEffects().stream().map(e -> e.getEffectType().value().getName().getString()
                + (lvl ? " " + (e.getAmplifier() + 1) : "") + (dur2 ? "  " + (e.getDuration() / 20) + "s" : "")).toList();
        });
        pot.bool("Show duration", true); pot.bool("Show level", true);
        reg(pot, Items.POTION, false, true);

        TextHud perf = new TextHud("Performance", "FPS promedio, mínimo y máximo de la sesión", (mc, s) -> {
            List<String> out = new ArrayList<>();
            out.add("FPS avg " + Math.round(PerfStats.avg()) + " · min " + PerfStats.min() + " · max " + PerfStats.max());
            if (s.get("Show 1% low").on) out.add("1% low " + PerfStats.low1() + " · stability " + PerfStats.stability() + "%");
            return out;
        });
        perf.bool("Show 1% low", true);
        reg(perf, Items.REDSTONE_TORCH, true, false);

        reg(new Keystrokes(), Items.LEVER, false, true);
        reg(new ArmorHud(), Items.DIAMOND_CHESTPLATE, false, true);
        reg(new CrosshairHud(), Items.TARGET, true, true);

        // ---- Extras ----
        reg(new AutoSprint(), Items.DIAMOND_BOOTS, false, false);
        reg(new ToggleSneak(), Items.LEATHER_BOOTS, true, false);
        reg(new AutoFirework(), Items.FIREWORK_ROCKET, false, false);

        // ---- Más HUD e información ----
        reg(ExtraHuds.speed(), Items.FEATHER, true, false);
        reg(ExtraHuds.itemCounter(), Items.CHEST, true, false);
        reg(ExtraHuds.itemInfo(), Items.NAME_TAG, true, false);
        reg(ExtraHuds.playtime(), Items.CLOCK, true, false);
        reg(ExtraHuds.systemResources(), Items.COMPARATOR, true, false);
        reg(ExtraHuds.stopwatch(), Items.CLOCK, true, false);
        reg(ExtraHuds.combo(), Items.GOLDEN_SWORD, true, true);
        reg(ExtraHuds.reach(), Items.STICK, true, true);
        reg(ExtraHuds.hitIndicator(), Items.REDSTONE, true, true);
        reg(ExtraHuds.packs(), Items.PAINTING, true, false);
        reg(ExtraHuds.saturation(), Items.COOKED_BEEF, true, false);
        reg(ExtraHuds.totem(), Items.TOTEM_OF_UNDYING, true, true);
        reg(ExtraHuds.uhc(), Items.GOLDEN_APPLE, true, true);
        reg(new ExtraHuds.MouseStrokes(), Items.STONE_BUTTON, true, true);
        reg(new ExtraHuds.ArmorBar(), Items.IRON_CHESTPLATE, true, true);
        reg(new ExtraHuds.AttackIndicator(), Items.IRON_SWORD, true, true);
        reg(new ExtraHuds.BlockIndicator(), Items.GRASS_BLOCK, true, false);
        reg(new ExtraHuds.InventoryHud(), Items.ENDER_CHEST, true, false);
        reg(new AutohideHud(), Items.ENDER_EYE, true, false);
        reg(new FovChanger(), Items.SPYGLASS, true, true);
        reg(new AutoPerspective(), Items.ELYTRA, true, false);
        reg(new DropPrevention(), Items.DROPPER, true, false);
        reg(new AutoText(), Items.WRITABLE_BOOK, true, false);
        reg(new AutoGg(), Items.NAME_TAG, true, false);
        reg(new AntiGg(), Items.BARRIER, true, false);
        reg(MoreHuds.tps(), Items.CLOCK, true, false);
        reg(MoreHuds.tntTimer(), Items.TNT, true, false);
        reg(MoreHuds.teamTracker(), Items.PLAYER_HEAD, true, false);
        reg(new MoreHuds.Waypoints(), Items.COMPASS, true, false);
        reg(new Subtitles(), Items.NOTE_BLOCK, true, false);
        reg(new UiScaling(), Items.SPYGLASS, true, false);
        reg(new ToastControl(), Items.BELL, true, false);
        reg(new WeatherChanger(), Items.WATER_BUCKET, true, false);

        // Posiciones iniciales escalonadas (se mueven con el editor de HUD)
        int idx = 0;
        for (Module m : all) if (m instanceof HudModule h) { h.x = 6 + (idx / 12) * 130; h.y = 6 + (idx % 12) * 15; idx++; }
        for (Module m : all) if (m.name.equals("FPS") || m.name.equals("CPS") || m.name.equals("Coordinates") || m.name.equals("Crosshair")) m.enabled = true;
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
                if (m.isAction()) { if (d && !was) m.onKeyPress(mc); }
                else if (m.isHold()) m.setEnabled(d); else if (d && !was) m.toggle();
                keyState.put(m, d);
            }
            if (m.enabled && !m.locked()) m.onTick(mc);
            m.onTickAlways(mc);
        }
    }
}
