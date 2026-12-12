package ghost.modules;

import ghost.core.Module;
import ghost.core.Setting;
import net.minecraft.client.MinecraftClient;

/** Cambia el tamaño de la interfaz de Minecraft (GUI scale) y lo restaura al desactivar. */
public class UiScaling extends Module {
    private final Setting scale = num("GUI scale", 2, 1, 4, 1);
    private int prev = -1, applied = -1;

    public UiScaling() { super("UI Scaling", Category.EXTRAS, "Cambia el tamaño de la interfaz sin entrar a las opciones de video"); }

    private void apply(MinecraftClient mc) {
        applied = scale.i();
        mc.options.getGuiScale().setValue(applied);
        mc.onResolutionChanged();
    }

    @Override public void onEnable() { MinecraftClient mc = MinecraftClient.getInstance(); prev = mc.options.getGuiScale().getValue(); applied = -1; }
    @Override public void onTick(MinecraftClient mc) { if (scale.i() != applied) apply(mc); }
    @Override public void onDisable() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (prev >= 0) { mc.options.getGuiScale().setValue(prev); mc.onResolutionChanged(); }
    }
}
