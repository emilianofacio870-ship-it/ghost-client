package ghost.core;

import net.minecraft.client.MinecraftClient;
import java.util.ArrayList;
import java.util.List;

public abstract class Module {
    public enum Category { COMBAT, VISUALS, HUD, EXTRAS }

    public final String name, desc;
    public final Category category;
    public boolean enabled;
    public int key = -1;
    public boolean holdMode;
    public final List<Setting> settings = new ArrayList<>();

    public Module(String name, Category category, String desc) { this.name = name; this.category = category; this.desc = desc; }

    protected Setting add(Setting s) { settings.add(s); return s; }

    public void setEnabled(boolean e) {
        if (e == enabled) return;
        enabled = e;
        if (e) onEnable(); else onDisable();
    }
    public void toggle() { setEnabled(!enabled); }

    public void onEnable() {}
    public void onDisable() {}
    public void onTick(MinecraftClient mc) {}

    /** Los módulos de combate solo funcionan en singleplayer o servidores autorizados. */
    public boolean locked() {
        return category == Category.COMBAT && !Authorized.ok(MinecraftClient.getInstance());
    }
}
