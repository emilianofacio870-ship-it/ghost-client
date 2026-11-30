package ghost.modules;

import ghost.core.Module;
import ghost.core.Setting;
import net.minecraft.client.MinecraftClient;

public class ToggleSneak extends Module {
    private final Setting inScreens = bool("Pause while a menu is open", true);

    public ToggleSneak() { super("Toggle Sneak", Category.EXTRAS, "Mantiene el sigilo activado sin mantener la tecla"); }

    @Override public void onTick(MinecraftClient mc) {
        if (inScreens.on && mc.currentScreen != null) return;
        mc.options.sneakKey.setPressed(true);
    }
    @Override public void onDisable() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc != null) mc.options.sneakKey.setPressed(false);
    }
}
