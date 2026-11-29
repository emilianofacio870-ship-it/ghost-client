package ghost.modules;

import ghost.core.Module;
import net.minecraft.client.MinecraftClient;

public class AutoSprint extends Module {
    public AutoSprint() { super("Auto Sprint", Category.EXTRAS, "Corre automáticamente al avanzar"); }

    @Override public void onTick(MinecraftClient mc) {
        if (mc.options.forwardKey.isPressed() && !mc.player.isSneaking() && !mc.player.horizontalCollision) mc.player.setSprinting(true);
    }
}
