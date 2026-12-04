package ghost.modules;

import ghost.core.Module;
import ghost.core.Setting;
import net.minecraft.client.MinecraftClient;

public class FovChanger extends Module {
    private final Setting fov = num("FOV", 90, 30, 110, 1);
    private int saved = -1;

    public FovChanger() { super("FOV Changer", Category.VISUALS, "Campo de visión personalizado"); }

    @Override public void onTick(MinecraftClient mc) {
        if (saved < 0) saved = mc.options.getFov().getValue();
        mc.options.getFov().setValue(fov.i());
    }
    @Override public void onDisable() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (saved >= 0 && mc != null) { mc.options.getFov().setValue(saved); saved = -1; }
    }
}
