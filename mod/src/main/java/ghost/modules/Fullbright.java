package ghost.modules;

import ghost.core.Module;
import ghost.core.Setting;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;

public class Fullbright extends Module {
    private final Setting auto = bool("Auto (only in darkness)", false);
    private final Setting threshold = num("Darkness threshold", 8, 1, 14, 1);

    public Fullbright() { super("Fullbright", Category.VISUALS, "Visión nocturna constante"); }

    @Override public void onTick(MinecraftClient mc) {
        boolean dark = !auto.on || mc.world.getLightLevel(mc.player.getBlockPos()) < threshold.i();
        if (dark) mc.player.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, 400, 0, false, false));
        else mc.player.removeStatusEffect(StatusEffects.NIGHT_VISION);
    }
    @Override public void onDisable() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player != null) mc.player.removeStatusEffect(StatusEffects.NIGHT_VISION);
    }
}
