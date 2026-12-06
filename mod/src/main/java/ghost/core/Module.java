package ghost.core;

import net.minecraft.client.MinecraftClient;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import java.util.ArrayList;
import java.util.List;

public abstract class Module {
    public enum Category { COMBAT, VISUALS, HUD, EXTRAS }

    public final String name, desc;
    public final Category category;
    public boolean enabled, holdMode, isNew, pvp, favorite, hidden;
    public int key = -1;
    public Item icon = Items.PAPER;
    public final List<Setting> settings = new ArrayList<>();

    public Module(String name, Category category, String desc) { this.name = name; this.category = category; this.desc = desc; }

    protected Setting add(Setting s) { settings.add(s); return s; }
    public Setting bool(String n, boolean d) { return add(Setting.bool(n, d)); }
    public Setting num(String n, double d, double a, double b) { return add(Setting.number(n, d, a, b)); }
    public Setting num(String n, double d, double a, double b, double step) { return add(Setting.number(n, d, a, b, step)); }
    public Setting color(String n, int c) { return add(Setting.color(n, c)); }
    public Setting sel(String n, int d, String... o) { return add(Setting.select(n, d, o)); }
    public Setting txt(String n, String d) { return add(Setting.text(n, d)); }
    public Setting get(String n) {
        for (Setting s : settings) if (s.name.equals(n)) return s;
        throw new IllegalArgumentException("Setting no existe: " + n);
    }
    public void resetSettings() { for (Setting s : settings) s.reset(); }

    public boolean isHold() { return holdMode; }
    /** true = la tecla del módulo ejecuta una acción (onKeyPress) en vez de activar/desactivar. */
    public boolean isAction() { return false; }
    public void onKeyPress(MinecraftClient mc) {}
    public void setEnabled(boolean e) {
        if (e == enabled) return;
        enabled = e;
        if (e) onEnable(); else onDisable();
    }
    public void toggle() { setEnabled(!enabled); }

    public void onEnable() {}
    public void onDisable() {}
    public void onTick(MinecraftClient mc) {}
    /** Se llama siempre, esté o no activado (para animaciones de salida). */
    public void onTickAlways(MinecraftClient mc) {}

    /** Los módulos de combate solo funcionan en singleplayer o servidores autorizados. */
    public boolean locked() {
        return category == Category.COMBAT && !Authorized.ok(MinecraftClient.getInstance());
    }
}
