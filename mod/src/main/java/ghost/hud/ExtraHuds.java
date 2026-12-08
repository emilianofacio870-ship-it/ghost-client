package ghost.hud;

import ghost.core.Clicks;
import ghost.core.CombatStats;
import ghost.core.HudModule;
import ghost.core.TextHud;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** HUDs de información adicionales. */
public class ExtraHuds {
    private static final long START = System.currentTimeMillis();
    private static long totalPlayMs;
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("ghostclient").resolve("playtime.txt");
    static { try { if (Files.exists(FILE)) totalPlayMs = Long.parseLong(Files.readString(FILE).trim()); } catch (Exception ignored) {} }

    public static void savePlaytime() {
        try { Files.createDirectories(FILE.getParent()); Files.writeString(FILE, String.valueOf(totalPlayMs + System.currentTimeMillis() - START)); } catch (Exception ignored) {}
    }
    private static String hms(long ms) { long s = Math.max(0, ms) / 1000; return String.format(Locale.ROOT, "%d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60); }
    private static String f(double v, int d) { return String.format(Locale.ROOT, "%." + d + "f", v); }
    private static int count(MinecraftClient mc, Item item) {
        int n = 0; var inv = mc.player.getInventory();
        for (int i = 0; i < inv.size(); i++) { ItemStack s = inv.getStack(i); if (s.isOf(item)) n += s.getCount(); }
        return n;
    }

    public static TextHud speed() {
        TextHud t = new TextHud("Speed Meter", "Velocidad horizontal", (mc, s) -> {
            double bs = Math.hypot(mc.player.getX() - mc.player.prevX, mc.player.getZ() - mc.player.prevZ) * 20;
            boolean kmh = s.get("Unit").idx == 1;
            return List.of("Speed: " + f(kmh ? bs * 3.6 : bs, 1) + (kmh ? " km/h" : " b/s"));
        });
        t.sel("Unit", 0, "Blocks/s", "km/h");
        return t;
    }

    public static TextHud itemCounter() {
        TextHud t = new TextHud("Item Counter", "Cuántos del objeto en mano llevas en total", (mc, s) -> {
            ItemStack h = mc.player.getMainHandStack();
            if (h.isEmpty()) return List.<String>of();
            return List.of((s.get("Show name").on ? h.getName().getString() + ": " : "Count: ") + count(mc, h.getItem()));
        });
        t.bool("Show name", true);
        return t;
    }

    public static TextHud itemInfo() {
        TextHud t = new TextHud("Item Info", "Nombre y durabilidad del objeto en mano", (mc, s) -> {
            ItemStack h = mc.player.getMainHandStack();
            if (h.isEmpty()) return List.<String>of();
            List<String> out = new ArrayList<>();
            out.add(h.getName().getString() + (s.get("Show amount").on && h.getCount() > 1 ? " x" + h.getCount() : ""));
            if (h.isDamageable() && s.get("Show durability").on) out.add("Durability: " + (h.getMaxDamage() - h.getDamage()) + "/" + h.getMaxDamage());
            return out;
        });
        t.bool("Show durability", true); t.bool("Show amount", true);
        return t;
    }

    public static TextHud playtime() {
        TextHud t = new TextHud("Playtime", "Tiempo de juego de la sesión y total", (mc, s) -> {
            long ses = System.currentTimeMillis() - START;
            List<String> out = new ArrayList<>();
            out.add("Session: " + hms(ses));
            if (s.get("Show total").on) out.add("Total: " + hms(totalPlayMs + ses));
            return out;
        });
        t.bool("Show total", true);
        return t;
    }

    public static TextHud systemResources() {
        TextHud t = new TextHud("System Resources", "CPU y RAM", (mc, s) -> {
            List<String> out = new ArrayList<>();
            Runtime r = Runtime.getRuntime();
            out.add("RAM: " + (r.totalMemory() - r.freeMemory()) / 1048576 + "/" + r.maxMemory() / 1048576 + " MB");
            if (s.get("Show CPU").on) {
                String cpu = "n/a";
                try {
                    Object os = ManagementFactory.getOperatingSystemMXBean();
                    double v = (Double) os.getClass().getMethod("getProcessCpuLoad").invoke(os);   // si el runtime no lo trae, se muestra n/a
                    if (v >= 0) cpu = Math.round(v * 100) + "%";
                } catch (Throwable ignored) {}
                out.add("CPU (game): " + cpu);
            }
            return out;
        });
        t.bool("Show CPU", true);
        return t;
    }

    private static final class Holder { long start = System.currentTimeMillis(); }
    public static TextHud stopwatch() {
        // OJO: no llamar "h" a la variable: dentro de la clase interna "h" es el campo de altura (int) heredado de HudModule
        Holder timer = new Holder();
        return new TextHud("Stopwatch", "Cronómetro: se reinicia al activar el módulo", (mc, s) -> List.of(hms(System.currentTimeMillis() - timer.start))) {
            @Override public void onEnable() { timer.start = System.currentTimeMillis(); }
        };
    }

    public static TextHud combo() {
        TextHud t = new TextHud("Combo Display", "Golpes seguidos sin recibir daño", (mc, s) -> CombatStats.combo == 0 && s.get("Hide at zero").on ? List.<String>of() : List.of("Combo: " + CombatStats.combo));
        t.bool("Hide at zero", false);
        return t;
    }

    public static TextHud reach() {
        TextHud t = new TextHud("Reach Display", "Distancia del último golpe (solo información)", (mc, s) ->
            List.of("Reach: " + (CombatStats.lastReach < 0 ? "-" : f(CombatStats.lastReach, s.get("Decimals").i()))));
        t.num("Decimals", 2, 1, 3, 1);
        return t;
    }

    public static TextHud hitIndicator() {
        TextHud t = new TextHud("Hit Indicator", "Destello al conectar un golpe", (mc, s) ->
            System.currentTimeMillis() - CombatStats.lastHitMs < s.get("Duration (ms)").i() ? List.of("HIT") : List.<String>of());
        t.num("Duration (ms)", 350, 100, 1500, 50);
        return t;
    }

    public static TextHud packs() {
        TextHud t = new TextHud("Pack Display", "Packs de recursos activos", (mc, s) -> {
            List<String> out = new ArrayList<>();
            try {
                for (var p : mc.getResourcePackManager().getEnabledProfiles()) {
                    String n = p.getDisplayName().getString();
                    if (!s.get("Hide default packs").on || !(n.equalsIgnoreCase("vanilla") || n.equalsIgnoreCase("Default") || n.toLowerCase().contains("fabric"))) out.add(n);
                    if (out.size() >= 8) break;
                }
            } catch (Throwable ignored) {}
            return out;
        });
        t.bool("Hide default packs", true);
        return t;
    }

    public static TextHud saturation() {
        return new TextHud("Saturation", "Saturación y hambre", (mc, s) -> List.of("Saturation: " + f(mc.player.getHungerManager().getSaturationLevel(), 1) + " | Food: " + mc.player.getHungerManager().getFoodLevel()));
    }

    public static TextHud totem() {
        TextHud t = new TextHud("Totem", "Tótems de la inmortalidad en el inventario", (mc, s) -> List.of("Totems: " + count(mc, Items.TOTEM_OF_UNDYING)));
        t.colorFn = x -> count(MinecraftClient.getInstance(), Items.TOTEM_OF_UNDYING) == 0 ? 0xFFF87171 : null;
        return t;
    }

    public static TextHud uhc() {
        TextHud t = new TextHud("UHC Overlay", "Manzanas doradas y cabezas", (mc, s) -> {
            List<String> out = new ArrayList<>();
            if (s.get("Golden apples").on) out.add("Gapples: " + (count(mc, Items.GOLDEN_APPLE) + count(mc, Items.ENCHANTED_GOLDEN_APPLE)));
            if (s.get("Heads").on) out.add("Heads: " + count(mc, Items.PLAYER_HEAD));
            if (s.get("Health").on) out.add("Health: " + f(mc.player.getHealth() + mc.player.getAbsorptionAmount(), 1));
            return out;
        });
        t.bool("Golden apples", true); t.bool("Heads", true); t.bool("Health", true);
        return t;
    }

    // ---------------- HUDs con dibujo propio ----------------
    public static class MouseStrokes extends HudModule {
        private final ghost.core.Setting cps = bool("Show CPS", true);
        private final ghost.core.Setting pressed = color("Pressed color", 0xFF8B5CF6);
        public MouseStrokes() { super("Mouse Strokes", "Botones del mouse con CPS"); }
        @Override protected void draw(DrawContext ctx, MinecraftClient mc) {
            w = 72; h = 24;
            btn(ctx, mc, 0, cps.on ? "LMB " + Clicks.left() : "LMB", mc.options.attackKey.isPressed());
            btn(ctx, mc, 37, cps.on ? "RMB " + Clicks.right() : "RMB", mc.options.useKey.isPressed());
        }
        private void btn(DrawContext ctx, MinecraftClient mc, int x, String label, boolean down) {
            int a = (int) (bg.num * 255);
            ctx.fill(x, 0, x + 35, 24, down ? pressed.color : ((Math.max(0x30, a) << 24) | (bgColor.color & 0xFFFFFF)));
            ctx.drawText(mc.textRenderer, label, x + (35 - mc.textRenderer.getWidth(label)) / 2, 8, color.color, shadow.on);
        }
    }

    public static class ArmorBar extends HudModule {
        private final ghost.core.Setting showNumber = bool("Show number", true);
        public ArmorBar() { super("Armor Bar", "Puntos de armadura como barra"); }
        @Override protected void draw(DrawContext ctx, MinecraftClient mc) {
            int armor = mc.player.getArmor();
            w = 108; h = 16; box(ctx, w, h);
            for (int i = 0; i < 10; i++) {
                int x = 4 + i * 8, filled = armor - i * 2;
                ctx.fill(x, 4, x + 7, 12, 0xFF2B2B3B);
                if (filled >= 2) ctx.fill(x, 4, x + 7, 12, color.color);
                else if (filled == 1) ctx.fill(x, 4, x + 4, 12, color.color);
            }
            if (showNumber.on) ctx.drawText(mc.textRenderer, String.valueOf(armor), 86, 4, color.color, shadow.on);
        }
    }

    public static class AttackIndicator extends HudModule {
        private final ghost.core.Setting onlyCharging = bool("Only while charging", false);
        private final ghost.core.Setting barColor = color("Bar color", 0xFF8B5CF6);
        public AttackIndicator() { super("Attack Indicator", "Carga del ataque (cooldown)"); }
        @Override protected void draw(DrawContext ctx, MinecraftClient mc) {
            float p = mc.player.getAttackCooldownProgress(0f);
            w = 84; h = 18;
            if (onlyCharging.on && p >= 1f) return;
            box(ctx, w, h);
            ctx.drawItem(new ItemStack(Items.IRON_SWORD), 1, 1);
            ctx.fill(20, 7, 80, 11, 0xFF2B2B3B);
            ctx.fill(20, 7, 20 + Math.round(60 * Math.min(1f, p)), 11, p >= 1f ? barColor.color : 0xFFFACC15);
        }
    }

    public static class BlockIndicator extends HudModule {
        public BlockIndicator() { super("Block Indicator", "Bloque al que apuntas"); }
        @Override protected void draw(DrawContext ctx, MinecraftClient mc) {
            w = 100; h = 22;
            if (mc.crosshairTarget == null || mc.crosshairTarget.getType() != HitResult.Type.BLOCK) return;
            BlockState st = mc.world.getBlockState(((BlockHitResult) mc.crosshairTarget).getBlockPos());
            String name = st.getBlock().getName().getString();
            w = Math.max(60, mc.textRenderer.getWidth(name) + 28); box(ctx, w, h);
            ctx.drawItem(new ItemStack(st.getBlock().asItem()), 2, 3);
            text(ctx, mc, name, 22, 7, color.color);
        }
    }

    public static class InventoryHud extends HudModule {
        public InventoryHud() { super("Inventory", "Mini inventario en pantalla"); }
        @Override protected void draw(DrawContext ctx, MinecraftClient mc) {
            w = 9 * 18 + 4; h = 3 * 18 + 4; box(ctx, w, h);
            var inv = mc.player.getInventory();
            for (int i = 0; i < 27; i++) {
                ItemStack s = inv.getStack(9 + i);
                if (s.isEmpty()) continue;
                int x = 2 + (i % 9) * 18, y = 2 + (i / 9) * 18;
                ctx.drawItem(s, x, y);
                if (s.getCount() > 1) { String c = String.valueOf(s.getCount()); ctx.drawText(mc.textRenderer, c, x + 17 - mc.textRenderer.getWidth(c), y + 9, 0xFFFFFFFF, true); }
            }
        }
    }
}
