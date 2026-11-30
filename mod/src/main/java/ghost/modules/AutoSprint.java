package ghost.modules;

import ghost.core.Module;
import ghost.core.Setting;
import net.minecraft.client.MinecraftClient;

public class AutoSprint extends Module {
    private final Setting water = bool("Sprint in water", false);
    private final Setting sneak = bool("Sprint while sneaking", false);

    public AutoSprint() { super("Auto Sprint", Category.EXTRAS, "Corre automáticamente al avanzar"); }

    @Override public void onTick(MinecraftClient mc) {
        if (!mc.options.forwardKey.isPressed() || mc.player.horizontalCollision) return;
        if (!sneak.on && mc.player.isSneaking()) return;
        if (!water.on && mc.player.isTouchingWater()) return;
        mc.player.setSprinting(true);
    }
}
