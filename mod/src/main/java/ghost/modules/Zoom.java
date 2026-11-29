package ghost.modules;

import ghost.core.Module;
import ghost.core.Setting;
import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;

public class Zoom extends Module {
    private final Setting fov = add(Setting.number("Zoom FOV", 30, 30, 90));
    private boolean zoomed;
    private int saved;

    public Zoom() {
        super("Zoom", Category.VISUALS, "Mantén la tecla (C por defecto) para acercar");
        key = GLFW.GLFW_KEY_C;
        holdMode = true;
    }

    @Override public void onTick(MinecraftClient mc) {
        if (!zoomed) { saved = mc.options.getFov().getValue(); zoomed = true; }
        mc.options.getFov().setValue(fov.i());
    }
    @Override public void onDisable() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (zoomed) { mc.options.getFov().setValue(saved); zoomed = false; }
    }
}
